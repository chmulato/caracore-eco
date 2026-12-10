import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  IonButton,
  IonButtons,
  IonCard,
  IonCardContent,
  IonCardHeader,
  IonCardSubtitle,
  IonCardTitle,
  IonContent,
  IonHeader,
  IonPage,
  IonTitle,
  IonToolbar
} from '@ionic/react';
import {
  isAndroidCoverageAvailable,
  refreshCoverageDashboard,
  resetCoverageCount,
  selectCoverageSource,
  setBluetoothActive
} from './services/ecoCoverage';
import type { CoverageDashboard, CoveragePoint, CoverageSource, RadioWindows, ReportPeriod } from './services/ecoCoverage';
import {
  chartEmptyReason,
  readingIndicator,
  stayWithoutContinuousStretch,
  wifiSwitchNeedsConfirmation
} from './services/coverageState';
import { geometriaDoGrafico } from './services/chartView';
import { LocalizedLabel, useTranslation } from './i18n';
import type { TranslationKey, Translator } from './i18n/core';
import { localizeBluetoothStatus, localizeChannelStatus, localizeUpdateNotice, localizeWifiStatus } from './i18n/native';

const periods: { value: ReportPeriod; label: TranslationKey }[] = [
  { value: 'DIA', label: 'period.day' },
  { value: 'SEMANA', label: 'period.week' },
  { value: 'MES', label: 'period.month' }
];

const bridgeErrorKeys: Record<string, TranslationKey> = {
  SOURCE_REQUIRED: 'error.sourceRequired',
  SOURCE_CHANGE_FAILED: 'error.sourceChange',
  ACTIVE_REQUIRED: 'error.activeRequired',
  BLUETOOTH_STATE_FAILED: 'error.bluetoothState',
  PERMISSION_DENIED: 'error.permissionDenied',
  BLUETOOTH_START_FAILED: 'error.bluetoothStart',
  REPORT_UNAVAILABLE: 'error.reportUnavailable',
  RESET_FAILED: 'error.reset'
};

function formatDuration(milliseconds: number, t: Translator): string {
  if (milliseconds <= 0) return t('duration.empty');
  const totalMinutes = Math.round(milliseconds / 60_000);
  if (totalMinutes < 1) return t('duration.lessThanMinute');
  const hours = Math.floor(totalMinutes / 60);
  const minutes = totalMinutes % 60;
  if (hours === 0) return t('duration.minutes', { minutes });
  return minutes === 0
    ? t('duration.hours', { hours })
    : t('duration.hoursMinutes', { hours, minutes });
}

function errorMessage(error: unknown, t: Translator): string {
  const code = typeof error === 'object' && error !== null && 'code' in error
    ? error.code
    : undefined;
  const key = typeof code === 'string' && Object.prototype.hasOwnProperty.call(bridgeErrorKeys, code)
    ? bridgeErrorKeys[code]
    : undefined;
  return t(key ?? 'error.unexpected');
}

/**
 * A frase que acompanha a faixa de radio. As quatro dizem coisas diferentes e nao sao
 * intercambiaveis: sem historia o zero e ignorancia do aparelho, com historia e zero
 * minutos e um resultado medido, e com minutos a tela aponta onde eles aconteceram --
 * so aponta a marca se o grafico esta desenhado, porque estado vazio nao tem coluna.
 */
function chaveDoRadio(radio: RadioWindows, comMarca: boolean): TranslationKey {
  if (radio.desde === 0) {
    return 'chart.radio.semHistorico';
  }
  if (radio.minutos === 0) {
    return 'chart.radio.nunca';
  }
  return comMarca ? 'chart.radio.desligado' : 'chart.radio.desligadoSemMarca';
}

/**
 * Uma linha so, sem lista: a mesma frase serve ao grafico desenhado e ao estado vazio,
 * porque balde zerado nao apaga o fato de o radio ter ficado desligado com a rede ligada.
 */
function NotaDoRadio({ radio, comMarca }: { radio: RadioWindows; comMarca: boolean }) {
  return (
    <p className="chart-radio-note" role="status">
      <LocalizedLabel id={chaveDoRadio(radio, comMarca)} values={{ count: radio.minutos }} />
    </p>
  );
}

function ReportChart({
  points,
  source,
  amostras,
  period,
  radio
}: {
  points: CoveragePoint[];
  source: CoverageSource;
  amostras: number;
  period: ReportPeriod;
  radio: RadioWindows;
}) {
  const { t } = useTranslation();
  const vazio = chartEmptyReason(points, source, amostras);

  if (vazio === 'sem-amostras') {
    // A fonte que nao mediu diz que nao mediu. Zero aqui nao e "ninguem passou", e o
    // texto nao empresta a medida da outra fonte para preencher o espaco.
    const chave = source === 'BLUETOOTH' ? 'report.noBluetoothSamples' : 'report.noWifiSamples';
    return (
      <>
        <p className="empty-chart" role="status"><LocalizedLabel id={chave} /></p>
        {radio.minutos > 0 && <NotaDoRadio radio={radio} comMarca={false} />}
      </>
    );
  }
  if (vazio === 'sem-contagem') {
    // Cada fonte nomeia a sua propria medida: a de Bluetooth conta passagem observada e
    // a da rede conta aparelho visto na escuta. Uma frase unica diria mentira em uma delas.
    const chave = source === 'BLUETOOTH' ? 'chart.zeroCountBluetooth' : 'chart.zeroCountWifi';
    return (
      <>
        <p className="empty-chart" role="status">
          <LocalizedLabel id={chave} values={{ count: amostras }} />
        </p>
        {radio.minutos > 0 && <NotaDoRadio radio={radio} comMarca={false} />}
      </>
    );
  }

  const geometria = geometriaDoGrafico(points, source, radio.porBalde);
  const pico = geometria.colunas.reduce(
    (maior, coluna) => (coluna.valor > maior ? coluna.valor : maior), 0);

  return (
    <figure className="chart-figure">
      <svg
        className="chart-svg"
        viewBox={`0 0 ${geometria.largura} ${geometria.altura}`}
        role="img"
        aria-label={t('chart.resumo', {
          fonte: t(source === 'BLUETOOTH' ? 'source.bluetooth' : 'source.wifi'),
          pico
        })}
      >
        <line
          className="chart-grid"
          x1={geometria.linhaGrade.x1}
          y1={geometria.linhaGrade.y}
          x2={geometria.linhaGrade.x2}
          y2={geometria.linhaGrade.y}
        />
        <text
          className="chart-scale"
          x={geometria.marcaDoTopo.x}
          y={geometria.marcaDoTopo.y}
          textAnchor="end"
        >
          {geometria.marcaDoTopo.valor}
        </text>
        {geometria.colunas.filter((coluna) => coluna.height > 0).map((coluna) => (
          <rect
            className="chart-bar"
            key={coluna.x}
            x={coluna.x}
            y={coluna.y}
            width={coluna.width}
            height={coluna.height}
            rx={2}
          />
        ))}
        {geometria.faixasRadio.map((faixa) => (
          <rect
            className="chart-radio-band"
            key={`radio-${faixa.x}`}
            x={faixa.x}
            y={faixa.y}
            width={faixa.width}
            height={faixa.height}
            rx={1}
          />
        ))}
        <line
          className="chart-axis"
          x1={geometria.linhaBase.x1}
          y1={geometria.linhaBase.y}
          x2={geometria.linhaBase.x2}
          y2={geometria.linhaBase.y}
        />
        {geometria.colunas.filter((coluna) => coluna.rotulo !== '').map((coluna) => (
          <text
            className="chart-tick"
            key={coluna.x}
            x={coluna.xRotulo}
            y={geometria.linhaRotulo}
            textAnchor={coluna.ancoraRotulo}
          >
            {coluna.rotulo}
          </text>
        ))}
      </svg>
      <figcaption className="chart-legend">
        {t('chart.legenda', {
          unidade: t(period === 'DIA' ? 'chart.unidadeHora' : 'chart.unidadeDia'),
          medida: t(source === 'BLUETOOTH' ? 'chart.medidaBluetooth' : 'chart.medidaWifi')
        })}
      </figcaption>
      <NotaDoRadio radio={radio} comMarca />
    </figure>
  );
}

function App() {
  const { t } = useTranslation();
  const nativeAvailable = isAndroidCoverageAvailable();
  const [period, setPeriod] = useState<ReportPeriod>('DIA');
  const [dashboard, setDashboard] = useState<CoverageDashboard | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const requestSequence = useRef(0);
  const requestInFlight = useRef(false);
  // As duas trocas que mudam o que o aparelho mede ou recomecam a contagem so saem
  // depois de um toque a mais. O painel aberto segura o seletor na fonte que ja esta
  // valendo, para a tela nunca mostrar Wi-Fi enquanto a troca esta por confirmar.
  const [fontePendente, setFontePendente] = useState<CoverageSource | null>(null);
  const [zeramentoPendente, setZeramentoPendente] = useState(false);

  const requestDashboard = useCallback(async (
    request: () => Promise<CoverageDashboard>,
    recoverOnError = false,
    background = false
  ) => {
    if (!nativeAvailable || (background && requestInFlight.current)) return;
    const sequence = ++requestSequence.current;
    requestInFlight.current = true;
    if (!background) setLoading(true);
    setError('');
    try {
      const result = await request();
      if (sequence === requestSequence.current) setDashboard(result);
    } catch (reason) {
      if (sequence !== requestSequence.current) return;
      if (recoverOnError) {
        try {
          const result = await refreshCoverageDashboard(period);
          if (sequence !== requestSequence.current) return;
          setDashboard(result);
        } catch (refreshError) {
          if (sequence === requestSequence.current) {
            setError(t('error.refreshAlsoFailed', {
              reason: errorMessage(reason, t),
              refreshError: errorMessage(refreshError, t)
            }));
          }
          return;
        }
      }
      if (sequence === requestSequence.current) setError(errorMessage(reason, t));
    } finally {
      if (sequence === requestSequence.current) {
        requestInFlight.current = false;
        setLoading(false);
      }
    }
  }, [nativeAvailable, period, t]);

  const refresh = useCallback(
    (background = false) => requestDashboard(() => refreshCoverageDashboard(period), false, background),
    [period, requestDashboard]
  );

  useEffect(() => {
    const invalidate = () => { requestSequence.current += 1; };
    if (!nativeAvailable) return invalidate;
    void refresh();
    const timer = window.setInterval(() => void refresh(true), 30_000);
    const onVisibilityChange = () => {
      if (document.visibilityState === 'visible') void refresh();
    };
    document.addEventListener('visibilitychange', onVisibilityChange);
    return () => {
      invalidate();
      window.clearInterval(timer);
      document.removeEventListener('visibilitychange', onVisibilityChange);
    };
  }, [nativeAvailable, refresh]);

  // Pedido de leitura enviado e o celular ainda nao respondeu: a tela confere de novo
  // em segundos, sem deixar o operador preso ao proximo ciclo de trinta segundos.
  useEffect(() => {
    if (dashboard?.readingReason !== 'AGUARDANDO_ANDROID') return undefined;
    const timer = window.setTimeout(() => void refresh(true), 2_500);
    return () => window.clearTimeout(timer);
  }, [dashboard, refresh]);

  const selectPeriod = (value: ReportPeriod) => {
    if (value === period) return;
    requestSequence.current += 1;
    setDashboard(null);
    setError('');
    setLoading(nativeAvailable);
    // Trocar a faixa do relatorio apaga o painel aberto: ele descreve a fonte que esta
    // valendo, e sem relatorio nao ha fonte declarada para confirmar.
    setFontePendente(null);
    setZeramentoPendente(false);
    setPeriod(value);
  };

  const selectSource = (source: CoverageSource) => {
    setFontePendente(null);
    return requestDashboard(() => selectCoverageSource(source, period), true);
  };

  // Ir para a rede e o unico passo da tela que liga a escuta do Wi-Fi e para o
  // Bluetooth, entao ele abre o painel com os tres fatos antes de mexer no aparelho.
  // Voltar para o Bluetooth nao desliga nada que o operador ligou, e sai direto. O
  // seletor e devolvido a fonte que ja esta valendo: o controle so muda quando o
  // aparelho confirma a troca.
  const pedirFonte = (source: CoverageSource, seletor: HTMLSelectElement) => {
    if (wifiSwitchNeedsConfirmation(dashboard?.source, source)) {
      seletor.value = dashboard?.source ?? 'BLUETOOTH';
      setFontePendente(source);
      return;
    }
    void selectSource(source);
  };

  const confirmarZeramento = () => {
    setZeramentoPendente(false);
    return requestDashboard(() => resetCoverageCount(period), false);
  };

  // O painel so existe enquanto a troca esta por confirmar: aceitar fecha o painel e
  // dispara a troca, cancelar fecha sem tocar no aparelho.
  const confirmarFonte = () => (fontePendente ? selectSource(fontePendente) : undefined);

  // Pilula, botao e linha de orientacao saem do mesmo estado, calculado uma vez.
  const reading = readingIndicator(dashboard, Boolean(error) && !dashboard);

  const toggleBluetooth = () => {
    // Sem relatorio nao ha leitura para pausar nem para iniciar: o botao vira a
    // nova tentativa, porque o pedido que falhou e o unico passo disponivel.
    if (!dashboard) return refresh();
    // Pausar so quando a leitura esta de pe. Em qualquer outro estado o botao pede
    // para ler, e o nativo decide o passo que falta (permissao, radio, reabrir).
    return requestDashboard(() => setBluetoothActive(reading.actionKey !== 'action.pause', period), true);
  };

  const chartPoints = useMemo(() => dashboard?.points ?? [], [dashboard]);
  // Sem relatorio na tela nao ha janela de radio a mostrar, e a frase do grafico nao pode
  // dizer "nunca ficou desligado" sobre um periodo que ainda nem foi lido.
  const janelasDoRadio = useMemo<RadioWindows>(() => dashboard
    ? {
      minutos: dashboard.bluetoothOffWifiOnMinutes,
      porBalde: dashboard.bluetoothOffByBucket,
      desde: dashboard.radioHistorySince
    }
    : { minutos: 0, porBalde: [], desde: 0 }, [dashboard]);
  const isBluetooth = dashboard?.source !== 'WIFI';
  const passageLabel = t(isBluetooth ? 'indicators.passages' : 'indicators.wifiPeak');
  const passageValue = dashboard
    ? isBluetooth ? dashboard.totalPassagens : dashboard.picoWifi
    : null;
  const averageLabel = t(isBluetooth ? 'indicators.stay' : 'indicators.networkStay');
  const averageValue = dashboard?.permanenciaMediaEstimadaMs ?? 0;
  const sourceState = !nativeAvailable
    ? t('source.androidOnly')
    : dashboard
      ? dashboard.source === 'BLUETOOTH'
        ? localizeBluetoothStatus(dashboard.bluetoothStatus, t)
        : localizeWifiStatus(dashboard.wifiStatus, t)
      : t('source.loading');
  // Cada cartao e cada frase do grafico leem a contagem da fonte que esta valendo: a
  // rede nao empresta o numero do Bluetooth e vice-versa.
  const amostrasDaFonte = dashboard
    ? dashboard.source === 'WIFI' ? dashboard.amostrasWifi : dashboard.amostrasBluetooth
    : 0;

  return (
    <IonPage>
      <IonHeader className="eco-header">
        <IonToolbar className="eco-toolbar">
          <IonTitle><LocalizedLabel id="app.name" /></IonTitle>
          {/* A tecla de leitura mora na barra: ela e o ponto de partida da tela, entao
              fica no mesmo canto antes de qualquer rolagem e nao desaparece quando o
              radio esta desligado. O que muda e a palavra, e a palavra sai do mesmo
              estado que pinta a pilula, porque a barra nunca promete um passo dado. */}
          <IonButtons slot="end">
            <IonButton
              className="head-cta"
              fill={reading.active ? 'outline' : 'solid'}
              disabled={loading || !nativeAvailable}
              onClick={() => (isBluetooth ? void toggleBluetooth() : void selectSource('BLUETOOTH'))}
            >
              {t(reading.actionKey)}
            </IonButton>
          </IonButtons>
        </IonToolbar>
      </IonHeader>

      <IonContent fullscreen className="eco-content">
        <main className="dashboard" aria-labelledby="dashboard-title">
          {/* Cabecalho em uma faixa: titulo e pilula do lado do titulo. A frase de
              orientacao nao mora mais aqui porque ela explica a tecla, nao o titulo. */}
          <header className="screen-head">
            <div>
              <p className="eyebrow"><LocalizedLabel id="dashboard.eyebrow" /></p>
              <h1 id="dashboard-title"><LocalizedLabel id="dashboard.title" /></h1>
            </div>
            <span className={`setup-badge is-${reading.tone}`} role="status">
              {t(reading.badgeKey)}
            </span>
          </header>

          {!nativeAvailable && (
            <p className="notice" role="status">
              <LocalizedLabel id="reading.androidOnly" />
            </p>
          )}
          {error && <p className="error-notice" role="alert">{error}</p>}

          {/* O grafico e o objetivo da tela, entao ele abre a pagina inteiro e o periodo
              que ele desenha se troca na mesma faixa do titulo: sem rolagem interna e
              sem segunda lista de numeros competindo com a leitura. */}
          <section className="chart-stage" aria-labelledby="report-title">
            <div className="stage-head">
              <h2 id="report-title"><LocalizedLabel id="report.title" /></h2>
              <div className="period-switch" role="group" aria-label={t('report.eyebrow')}>
                {periods.map((option) => (
                  <button
                    type="button"
                    className="period-option"
                    key={option.value}
                    aria-pressed={period === option.value}
                    onClick={() => selectPeriod(option.value)}
                  >
                    <LocalizedLabel id={option.label} />
                  </button>
                ))}
              </div>
            </div>
            <ReportChart
              points={chartPoints}
              source={dashboard?.source ?? 'BLUETOOTH'}
              amostras={amostrasDaFonte}
              period={period}
              radio={janelasDoRadio}
            />
          </section>

          {/* A linha que explica o estado fica colada no grafico, porque e ela que diz
              por que o numero parado. A tecla que resolve essa linha esta no canto de
              cima da barra, sempre no mesmo lugar da tela. */}
          {reading.guidanceKey && (
            <p className="cta-reason" role="status">{t(reading.guidanceKey)}</p>
          )}

          <section className="indicator-grid" aria-label={t('indicators.label')}>
            <IonCard className="indicator-card">
              <IonCardHeader>
                <IonCardSubtitle>{passageLabel}</IonCardSubtitle>
                <IonCardTitle>{passageValue === null ? t('indicators.missing') : passageValue}</IonCardTitle>
              </IonCardHeader>
              <IonCardContent>
                {isBluetooth
                  ? t('indicators.bluetoothNotice')
                  : dashboard?.amostrasWifi
                    ? t('indicators.networkSamples', { count: dashboard.amostrasWifi })
                    : t('indicators.noNetworkSamples')}
              </IonCardContent>
            </IonCard>

            <IonCard className="indicator-card">
              <IonCardHeader>
                <IonCardSubtitle>{averageLabel}</IonCardSubtitle>
                {/* Medida gravada sem trecho continuo nao e "sem dados": o corpo do
                    cartao conta as amostras, e as duas frases precisam concordar. */}
                <IonCardTitle>
                  {stayWithoutContinuousStretch(dashboard)
                    ? t('duration.noContinuousStretch')
                    : formatDuration(averageValue, t)}
                </IonCardTitle>
              </IonCardHeader>
              <IonCardContent>
                <LocalizedLabel id="indicators.estimateNotice" />
              </IonCardContent>
            </IonCard>

            <IonCard className="indicator-card">
              <IonCardHeader>
                <IonCardSubtitle><LocalizedLabel id="indicators.sourceState" /></IonCardSubtitle>
                <IonCardTitle>{t(dashboard?.source === 'WIFI' ? 'source.wifi' : 'source.bluetooth')}</IonCardTitle>
              </IonCardHeader>
              <IonCardContent>{sourceState}</IonCardContent>
            </IonCard>
          </section>

          {/* Os gestos que mudam o que a tela conta saem do fluxo principal: trocar de
              fonte e zerar continuam aqui, cada um com o painel que pergunta antes de o
              aparelho receber o pedido. */}
          <section className="panel settings-panel" aria-labelledby="settings-title">
            <h2 id="settings-title"><LocalizedLabel id="controls.label" /></h2>
            <div className="control-item">
              <label htmlFor="coverage-source"><LocalizedLabel id="controls.source" /></label>
              <select
                id="coverage-source"
                aria-label={t('controls.sourceLabel')}
                value={dashboard?.source ?? 'BLUETOOTH'}
                disabled={!nativeAvailable || loading}
                onChange={(event) => {
                  const source = event.currentTarget.value;
                  if (source === 'BLUETOOTH' || source === 'WIFI') pedirFonte(source, event.currentTarget);
                }}
              >
                <option value="BLUETOOTH"><LocalizedLabel id="source.bluetooth" /></option>
                <option value="WIFI"><LocalizedLabel id="source.wifiLocal" /></option>
              </select>
            </div>

            <IonButton
              className="reset-button"
              expand="block"
              fill="outline"
              disabled={loading || !nativeAvailable}
              onClick={() => setZeramentoPendente(true)}
            >
              <LocalizedLabel id="action.reset" />
            </IonButton>

            {fontePendente === 'WIFI' && (
              <section className="confirm-panel" aria-labelledby="confirm-wifi-title">
                <h2 id="confirm-wifi-title" className="confirm-title">
                  <LocalizedLabel id="confirm.wifiTitle" />
                </h2>
                <ul className="confirm-facts">
                  <li><LocalizedLabel id="confirm.wifiRadio" /></li>
                  <li><LocalizedLabel id="confirm.wifiAside" /></li>
                  <li><LocalizedLabel id="confirm.wifiCounting" /></li>
                </ul>
                <div className="confirm-actions">
                  <IonButton
                    className="confirm-action"
                    expand="block"
                    disabled={loading}
                    onClick={() => void confirmarFonte()}
                  >
                    <LocalizedLabel id="confirm.accept" />
                  </IonButton>
                  <IonButton
                    className="confirm-action confirm-action-cancel"
                    expand="block"
                    fill="outline"
                    disabled={loading}
                    onClick={() => setFontePendente(null)}
                  >
                    <LocalizedLabel id="confirm.cancel" />
                  </IonButton>
                </div>
              </section>
            )}

            {zeramentoPendente && (
              <section className="confirm-panel" aria-labelledby="confirm-reset-title">
                <h2 id="confirm-reset-title" className="confirm-title">
                  <LocalizedLabel id="confirm.resetTitle" />
                </h2>
                <ul className="confirm-facts">
                  <li><LocalizedLabel id="confirm.resetBody" /></li>
                  <li><LocalizedLabel id="confirm.resetHistory" /></li>
                </ul>
                <div className="confirm-actions">
                  <IonButton
                    className="confirm-action"
                    expand="block"
                    disabled={loading}
                    onClick={() => void confirmarZeramento()}
                  >
                    <LocalizedLabel id="confirm.accept" />
                  </IonButton>
                  <IonButton
                    className="confirm-action confirm-action-cancel"
                    expand="block"
                    fill="outline"
                    disabled={loading}
                    onClick={() => setZeramentoPendente(false)}
                  >
                    <LocalizedLabel id="confirm.cancel" />
                  </IonButton>
                </div>
              </section>
            )}
          </section>

          <div className="detail-grid">
            <aside className="panel source-panel" aria-labelledby="source-title">
              <p className="eyebrow"><LocalizedLabel id="transparency.eyebrow" /></p>
              <h2 id="source-title"><LocalizedLabel id="transparency.title" /></h2>
              {/* A frase que diz o que o app nao faz fica com a explicacao da medida,
                  fora da primeira dobra: ela acalma, nao pede nenhum passo. */}
              <p><LocalizedLabel id="dashboard.intro" /></p>
              {isBluetooth ? (
                <>
                  <p role="status">{sourceState}</p>
                  <p>
                    <LocalizedLabel id="transparency.bluetooth" />
                  </p>
                  <p>
                    <LocalizedLabel id="transparency.background" />
                  </p>
                  {dashboard && dashboard.saidasInferidas > 0 && (
                    <p><LocalizedLabel id="transparency.inferredExits" values={{ count: dashboard.saidasInferidas }} /></p>
                  )}
                </>
              ) : (
                <>
                  <p>{sourceState}</p>
                  <p>
                    <LocalizedLabel id="transparency.wifi" />
                  </p>
                </>
              )}
            </aside>

            <section className="panel updates-panel" aria-labelledby="updates-title">
              <h2 id="updates-title"><LocalizedLabel id="updates.title" /></h2>
              {nativeAvailable ? (
                <>
                  <p role="status">{dashboard ? localizeChannelStatus(dashboard.channelStatus, t) : t('updates.waiting')}</p>
                  {dashboard?.updateNotice && <p>{localizeUpdateNotice(dashboard.updateNotice, t)}</p>}
                  {dashboard?.updateUrl != null && (
                    <a
                      className="update-link"
                      href={dashboard.updateUrl}
                      target="_blank"
                      rel="noopener noreferrer"
                    >
                      <LocalizedLabel id="updates.open" />
                    </a>
                  )}
                </>
              ) : (
                <p><LocalizedLabel id="updates.androidOnly" /></p>
              )}
            </section>
          </div>
        </main>
      </IonContent>
    </IonPage>
  );
}

export default App;
