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
import { geometriaDoGrafico, periodoTodoFuturo, recorteDeAgora, rotuloDoEixo } from './services/chartView';
import type { AlvoDeToque, RecorteDoGrafico } from './services/chartView';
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
 * A frase que acompanha a faixa de radio. As cinco dizem coisas diferentes e nao sao
 * intercambiaveis: recorte todo no futuro nao tem medida nenhuma, sem historia o zero e
 * ignorancia do aparelho, com historia e zero minutos e um resultado medido, e com minutos
 * a tela aponta onde eles aconteceram -- so aponta a marca se o grafico esta desenhado,
 * porque estado vazio nao tem coluna.
 */
function chaveDoRadio(radio: RadioWindows, comMarca: boolean): TranslationKey {
  if (radio.futuro) {
    return 'chart.radio.todoFuturo';
  }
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

/** Nome curto do dia da semana, no indice que o aparelho manda (0 = domingo). */
function nomeDoDia(indice: number, t: Translator): string {
  return t(`weekday.short.${indice}` as TranslationKey);
}

/** dd/mm lidos do relogio do aparelho, no meio do intervalo para noite nao virar outro dia. */
function dataCurta(ms: number): string {
  const dia = new Date(ms);
  const dois = (valor: number) => (valor < 10 ? `0${valor}` : String(valor));
  return `${dois(dia.getDate())}/${dois(dia.getMonth() + 1)}`;
}

function ReportChart({
  points,
  source,
  amostras,
  period,
  radio,
  recorte,
  onAbrir
}: {
  points: CoveragePoint[];
  source: CoverageSource;
  amostras: number;
  period: ReportPeriod;
  radio: RadioWindows;
  recorte: RecorteDoGrafico | null;
  onAbrir: (alvo: AlvoDeToque) => void;
}) {
  const { t } = useTranslation();
  const geometria = geometriaDoGrafico(points, source, radio.porBalde, recorte ?? undefined);
  // Janela inteira a frente do relogio nao e estado vazio: o eixo existe e esta desenhado,
  // so nao ha tempo passado para contar. Acusar a leitura ali esconderia o calendario.
  const todoFuturo = periodoTodoFuturo(points, recorte?.corte);
  const vazio = chartEmptyReason(points, source, amostras);

  if (!todoFuturo && vazio === 'sem-amostras') {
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
  if (!todoFuturo && vazio === 'sem-contagem') {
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

  const pico = geometria.colunas.reduce(
    (maior, coluna) => (coluna.valor > maior ? coluna.valor : maior), 0);
  const abre = (alvo: AlvoDeToque) => () => onAbrir(alvo);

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
        {geometria.faixaFutura && (
          <rect
            className="chart-future"
            x={geometria.faixaFutura.x}
            y={geometria.areaDoDesenho.y}
            width={geometria.faixaFutura.width}
            height={geometria.areaDoDesenho.height}
          />
        )}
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
        {geometria.separadores.map((x) => (
          <line
            className="chart-week-sep"
            key={`sep-${x}`}
            x1={x}
            y1={geometria.linhaGrade.y}
            x2={x}
            y2={geometria.base}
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
        {geometria.alvos.map((alvo) => (
          <rect
            className="chart-hit"
            key={`hit-${alvo.ancora}`}
            x={alvo.x}
            y={geometria.areaDoDesenho.y}
            width={alvo.width}
            height={geometria.areaDoDesenho.height}
            rx={2}
            role="button"
            tabIndex={0}
            aria-label={alvo.nivel === 'SEMANA'
              ? t('chart.abrirSemana', { de: alvo.inicio, ate: alvo.fim })
              : t('chart.abrirDia', { dia: nomeDoDia(alvo.diaDaSemana ?? 0, t), data: alvo.inicio })}
            onClick={abre(alvo)}
            onKeyDown={(event) => {
              if (event.key === 'Enter' || event.key === ' ') {
                event.preventDefault();
                onAbrir(alvo);
              }
            }}
          />
        ))}
      </svg>
      <figcaption className="chart-legend">
        {t('chart.legenda', {
          unidade: t(period === 'DIA' ? 'chart.unidadeHora' : 'chart.unidadeDia'),
          medida: t(source === 'BLUETOOTH' ? 'chart.medidaBluetooth' : 'chart.medidaWifi')
        })}
        {geometria.alvos.length > 0 && (
          <span className="chart-tap-hint">
            {' '}
            {t(period === 'MES' ? 'chart.toqueSemana' : 'chart.toqueDia')}
          </span>
        )}
        {geometria.faixaFutura && (
          <span className="chart-tap-hint">
            {' '}
            {t(todoFuturo ? 'chart.periodoFuturo' : 'chart.futuro')}
          </span>
        )}
      </figcaption>
      <NotaDoRadio radio={radio} comMarca />
    </figure>
  );
}

/**
 * Onde a tela esta e por onde se volta, em uma linha: dezembro - semana - dia. Os nomes saem
 * dos baldes que o aparelho desenhou, e cada degrau devolve o instante que o proprio relatorio
 * deu para aquela janela -- a tela nao monta data nenhuma. O mes vem da escolha registrada ao
 * descer, porque uma semana calendario pode morar em dois meses e a janela visivel nao tem
 * como saber de qual deles o operador veio.
 */
function TrilhaDoRecorte({
  pontos,
  corte,
  nivel,
  mes,
  onAbrir
}: {
  pontos: CoveragePoint[];
  corte: number;
  nivel: ReportPeriod;
  mes: number | undefined;
  onAbrir: (nivel: ReportPeriod, ancora?: number) => void;
}) {
  const { t } = useTranslation();
  if (pontos.length === 0) return null;
  const primeiro = pontos[0];
  const ultimo = pontos[pontos.length - 1];
  const meio = Math.floor((primeiro.inicio + ultimo.fim) / 2);
  // O corte prensado dentro da janela desenhada: e o instante que devolve este mesmo recorte
  // quando o toque sobe para o Dia, incluindo a semana que vaza do mes olhado em dezembro.
  const corteNaJanela = Math.min(Math.max(corte, primeiro.inicio), ultimo.fim - 1);
  const ancoraMes = mes ?? meio;
  const dataMes = new Date(ancoraMes);
  const degraus: { valor: ReportPeriod; texto: string; ancora: number }[] = [{
    valor: 'MES',
    ancora: ancoraMes,
    texto: nivel === 'MES'
      ? t('cut.monthOpen', {
        mes: t(`month.name.${dataMes.getMonth()}` as TranslationKey),
        ano: dataMes.getFullYear(),
        de: rotuloDoEixo(primeiro.rotulo),
        ate: rotuloDoEixo(ultimo.rotulo)
      })
      : t('cut.month', {
        mes: t(`month.name.${dataMes.getMonth()}` as TranslationKey),
        ano: dataMes.getFullYear()
      })
  }];
  if (nivel !== 'MES') {
    degraus.push({
      valor: 'SEMANA',
      ancora: primeiro.inicioDaSemana,
      texto: nivel === 'SEMANA'
        ? t('cut.weekOpen', {
          de: `${nomeDoDia(primeiro.diaDaSemana, t)} ${rotuloDoEixo(primeiro.rotulo)}`,
          ate: `${nomeDoDia(ultimo.diaDaSemana, t)} ${rotuloDoEixo(ultimo.rotulo)}`
        })
        : t('cut.week')
    });
  }
  if (nivel === 'DIA') {
    degraus.push({
      valor: 'DIA',
      ancora: corteNaJanela,
      texto: t('cut.day', { dia: nomeDoDia(primeiro.diaDaSemana, t), data: dataCurta(meio) })
    });
  }
  return (
    <nav className="cut-trail" aria-label={t('cut.trail')}>
      {degraus.map((degrau, indice) => {
        const aberto = indice === degraus.length - 1;
        const rotulo = degrau.texto;
        return (
          <span className="cut-step-wrap" key={degrau.valor}>
            {indice > 0 && <span className="cut-sep" aria-hidden="true">{'\u203A'}</span>}
            {aberto ? (
              <span className="cut-step is-open" aria-current="true">{rotulo}</span>
            ) : (
              <button
                type="button"
                className="cut-step"
                onClick={() => onAbrir(degrau.valor, degrau.ancora)}
              >
                {rotulo}
              </button>
            )}
          </span>
        );
      })}
    </nav>
  );
}

function App() {
  const { t } = useTranslation();
  const nativeAvailable = isAndroidCoverageAvailable();
  const [period, setPeriod] = useState<ReportPeriod>('DIA');
  // A unidade do calendario aberta na tela. Indefinido e a unidade de agora: e assim que a
  // pagina abre (Hoje) e para onde os tres botoes da faixa de periodo levam. O toque no
  // grafico poe uma ancora, que e sempre um instante que o proprio relatorio devolveu.
  const [anchor, setAnchor] = useState<number | undefined>(undefined);
  // O mes de onde a trilha desceu. Guardar a escolha e o unico jeito de o degrau "Mes" dizer a
  // verdade numa semana que mora em dois meses: 29/11 a 05/12 aparece em novembro e em dezembro.
  const [mesDaTrilha, setMesDaTrilha] = useState<number | undefined>(undefined);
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
          const result = await refreshCoverageDashboard(period, anchor);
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
  }, [nativeAvailable, period, anchor, t]);

  const refresh = useCallback(
    (background = false) => requestDashboard(
      () => refreshCoverageDashboard(period, anchor), false, background),
    [period, anchor, requestDashboard]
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

  // Abrir uma unidade do calendario. A faixa de periodo manda na unidade de agora (ancora
  // indefinida) e o toque no grafico manda numa escolha, sempre com o instante que o proprio
  // relatorio devolveu -- a tela nao monta data nenhuma.
  const abrirRecorte = (valor: ReportPeriod, ancora?: number) => {
    if (valor === period && ancora === anchor) return;
    requestSequence.current += 1;
    setDashboard(null);
    setError('');
    setLoading(nativeAvailable);
    // Trocar a faixa do relatorio apaga o painel aberto: ele descreve a fonte que esta
    // valendo, e sem relatorio nao ha fonte declarada para confirmar.
    setFontePendente(null);
    setZeramentoPendente(false);
    // A trilha lembra o mes que estava aberto, no instante concreto que o aparelho devolveu
    // para ele: ao descer da ultima semana de novembro, o degrau de cima continua novembro,
    // mesmo com a janela dominical vazando para dezembro.
    const agoraDoAparelho = dashboard?.referenceMs ?? Date.now();
    if (valor === 'MES') setMesDaTrilha(ancora ?? anchor ?? dashboard?.anchorMs ?? agoraDoAparelho);
    else if (period === 'MES') setMesDaTrilha(anchor ?? dashboard?.anchorMs ?? agoraDoAparelho);
    setPeriod(valor);
    setAnchor(ancora);
  };

  const selectPeriod = (value: ReportPeriod) => abrirRecorte(value);

  // Desce um degrau do calendario: do mes para a semana tocada, da semana para o dia.
  const abrirNivel = (alvo: AlvoDeToque) => abrirRecorte(alvo.nivel, alvo.ancora);

  const selectSource = (source: CoverageSource) => {
    setFontePendente(null);
    return requestDashboard(() => selectCoverageSource(source, period, anchor), true);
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
    return requestDashboard(() => resetCoverageCount(period, anchor), false);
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
    return requestDashboard(
      () => setBluetoothActive(reading.actionKey !== 'action.pause', period, anchor), true);
  };

  const chartPoints = useMemo(() => dashboard?.points ?? [], [dashboard]);
  // Sem relatorio na tela nao ha janela de radio a mostrar, e a frase do grafico nao pode
  // dizer "nunca ficou desligado" sobre um periodo que ainda nem foi lido -- nem sobre a
  // semana do mes que ainda esta por vir, que e o outro lado da janela cheia do calendario.
  const janelasDoRadio = useMemo<RadioWindows>(() => dashboard && chartPoints.length > 0
    ? {
      minutos: dashboard.bluetoothOffWifiOnMinutes,
      porBalde: dashboard.bluetoothOffByBucket,
      desde: dashboard.radioHistorySince,
      futuro: periodoTodoFuturo(chartPoints, dashboard.referenceMs)
    }
    : { minutos: 0, porBalde: [], desde: 0, futuro: false }, [dashboard, chartPoints]);
  // O recorte aberto e dito pelos baldes que o aparelho desenhou: o nivel vem do relatorio,
  // nao de um estado que a tela manteve depois de um pedido recusado.
  const recorteAberto = useMemo<RecorteDoGrafico | null>(() => (dashboard
    ? { nivel: dashboard.period, corte: dashboard.referenceMs }
    : null), [dashboard]);
  // A faixa de atalhos nomeia a janela de agora -- "Hoje", "Esta semana", "Este mes" -- entao
  // so pode se acender sobre ela: descer para o dia de amanha ou para a semana do fim do ano e
  // o mesmo nivel do calendario em outra janela, e a tecla acesa diria uma data que a trilha
  // desmente logo acima. Sem relatorio na tela ainda, vale a escolha de quem pediu, porque ir
  // sem ancora e sempre a unidade de agora.
  const naJanelaDeAgora = dashboard
    ? recorteDeAgora(chartPoints, dashboard.referenceMs)
    : anchor === undefined;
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
              <div className="stage-title">
                <h2 id="report-title"><LocalizedLabel id="report.title" /></h2>
                <TrilhaDoRecorte
                  pontos={chartPoints}
                  corte={dashboard?.referenceMs ?? Date.now()}
                  nivel={dashboard?.period ?? period}
                  mes={mesDaTrilha}
                  onAbrir={abrirRecorte}
                />
              </div>
              <div className="period-switch" role="group" aria-label={t('report.eyebrow')}>
                {periods.map((option) => (
                  <button
                    type="button"
                    className={`period-option${period === option.value && !naJanelaDeAgora
                      ? ' is-outside' : ''}`}
                    key={option.value}
                    aria-pressed={period === option.value && naJanelaDeAgora}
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
              recorte={recorteAberto}
              onAbrir={abrirNivel}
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
