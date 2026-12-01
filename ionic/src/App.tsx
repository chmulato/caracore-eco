import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  IonButton,
  IonCard,
  IonCardContent,
  IonCardHeader,
  IonCardSubtitle,
  IonCardTitle,
  IonContent,
  IonHeader,
  IonItem,
  IonLabel,
  IonPage,
  IonSelect,
  IonSelectOption,
  IonTitle,
  IonToolbar
} from '@ionic/react';
import {
  isAndroidCoverageAvailable,
  refreshCoverageDashboard,
  selectCoverageSource,
  setBluetoothActive
} from './services/ecoCoverage';
import type { CoverageDashboard, CoveragePoint, CoverageSource, ReportPeriod } from './services/ecoCoverage';

const periods: { value: ReportPeriod; label: string }[] = [
  { value: 'DIA', label: 'Hoje' },
  { value: 'SEMANA', label: 'Esta semana' },
  { value: 'MES', label: 'Este mes' }
];

function formatDuration(milliseconds: number): string {
  if (milliseconds <= 0) return 'Sem dados';
  const totalMinutes = Math.round(milliseconds / 60_000);
  if (totalMinutes < 1) return 'Menos de 1 min';
  const hours = Math.floor(totalMinutes / 60);
  const minutes = totalMinutes % 60;
  if (hours === 0) return `${minutes} min`;
  return minutes === 0 ? `${hours} h` : `${hours} h ${minutes} min`;
}

function errorMessage(error: unknown): string {
  return error instanceof Error ? error.message : 'Falha inesperada na leitura local.';
}

function ReportChart({
  points,
  source
}: {
  points: CoveragePoint[];
  source: CoverageSource;
}) {
  const values = points.map((point) => (
    source === 'BLUETOOTH' ? point.passagens : point.picoWifi
  ));
  const maximum = Math.max(1, ...values);

  if (points.length === 0 || values.every((value) => value === 0)) {
    return <p className="empty-chart" role="status">Sem amostras nesta faixa do relatorio.</p>;
  }

  return (
    <ol className="report-chart" aria-label="Grafico de cobertura por intervalo">
      {points.map((point, index) => {
        const value = values[index];
        const accessibleLabel = source === 'BLUETOOTH'
          ? `${point.rotulo}: ${value} novas deteccoes`
          : `${point.rotulo}: pico de ${value} clientes Wi-Fi`;
        return (
          <li className="chart-row" key={`${point.inicio}-${point.fim}`}>
            <span className="chart-label" aria-hidden="true">{point.rotulo}</span>
            <span
              className="chart-track"
              role="img"
              aria-label={accessibleLabel}
              title={accessibleLabel}
            >
              <span className="chart-bar" style={{ width: `${(value / maximum) * 100}%` }} />
            </span>
            <span className="chart-value" aria-hidden="true">{value}</span>
          </li>
        );
      })}
    </ol>
  );
}

function App() {
  const nativeAvailable = isAndroidCoverageAvailable();
  const [period, setPeriod] = useState<ReportPeriod>('DIA');
  const [dashboard, setDashboard] = useState<CoverageDashboard | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const refresh = useCallback(async () => {
    if (!nativeAvailable) return;
    setLoading(true);
    try {
      setDashboard(await refreshCoverageDashboard(period));
      setError('');
    } catch (reason) {
      setError(errorMessage(reason));
    } finally {
      setLoading(false);
    }
  }, [nativeAvailable, period]);

  useEffect(() => {
    if (!nativeAvailable) return undefined;
    void refresh();
    const timer = window.setInterval(() => void refresh(), 30_000);
    return () => window.clearInterval(timer);
  }, [nativeAvailable, period, refresh]);

  const selectSource = async (source: CoverageSource) => {
    setLoading(true);
    setError('');
    try {
      setDashboard(await selectCoverageSource(source));
    } catch (reason) {
      try {
        setDashboard(await refreshCoverageDashboard(period));
        setError(errorMessage(reason));
      } catch (refreshError) {
        setError(`${errorMessage(reason)} Atualizacao tambem falhou: ${errorMessage(refreshError)}`);
      }
    } finally {
      setLoading(false);
    }
  };

  const toggleBluetooth = async () => {
    if (!dashboard) return;
    setLoading(true);
    setError('');
    try {
      setDashboard(await setBluetoothActive(!dashboard.bluetoothActive));
    } catch (reason) {
      try {
        setDashboard(await refreshCoverageDashboard(period));
        setError(errorMessage(reason));
      } catch (refreshError) {
        setError(`${errorMessage(reason)} Atualizacao tambem falhou: ${errorMessage(refreshError)}`);
      }
    } finally {
      setLoading(false);
    }
  };

  const chartPoints = useMemo(() => dashboard?.points ?? [], [dashboard]);
  const isBluetooth = dashboard?.source !== 'WIFI';
  const passageLabel = isBluetooth ? 'Passagens observadas' : 'Pico de clientes Wi-Fi';
  const passageValue = dashboard
    ? isBluetooth ? dashboard.totalPassagens : dashboard.picoWifi
    : null;
  const averageLabel = isBluetooth ? 'Permanencia estimada' : 'Permanencia estimada (roteador)';
  const averageValue = dashboard?.permanenciaMediaEstimadaMs ?? 0;
  const sourceState = dashboard
    ? dashboard.source === 'BLUETOOTH'
      ? dashboard.bluetoothActive ? dashboard.bluetoothStatus : 'Leitura Bluetooth pausada'
      : `Wi-Fi do aparelho ${dashboard.wifiRadioEnabled ? 'ligado' : 'desligado'}; ${
        dashboard.wifiConnected ? 'conectado' : 'sem conexao'
      }`
    : 'Carregando estado da fonte';
  const wifiWithoutSamples = dashboard?.source === 'WIFI' && dashboard.amostrasWifi === 0;

  return (
    <IonPage>
      <IonHeader className="eco-header">
        <IonToolbar>
          <IonTitle>CaraCore Eco</IonTitle>
        </IonToolbar>
      </IonHeader>

      <IonContent fullscreen className="eco-content">
        <main className="dashboard" aria-labelledby="dashboard-title">
          <header className="dashboard-heading">
            <div>
              <p className="eyebrow">Operacao local</p>
              <h1 id="dashboard-title">Relatorio de cobertura</h1>
              <p className="intro">
                Contagens de sinais observados e permanencia estimada. O app nao identifica pessoas.
              </p>
            </div>
            <span className={`setup-badge ${dashboard?.bluetoothActive ? 'is-active' : ''}`} role="status">
              {dashboard?.bluetoothActive ? 'Leitura ativa' : 'Leitura parada'}
            </span>
          </header>

          {!nativeAvailable && (
            <p className="notice" role="status">
              A leitura real esta disponivel no aplicativo Android. Esta visualizacao web nao simula dados.
            </p>
          )}
          {error && <p className="error-notice" role="alert">{error}</p>}

          <section className="control-panel" aria-label="Controles do relatorio">
            <IonItem className="control-item">
              <IonLabel>Fonte</IonLabel>
              <IonSelect
                aria-label="Fonte de cobertura"
                value={dashboard?.source ?? 'BLUETOOTH'}
                disabled={!nativeAvailable || loading}
                onIonChange={(event) => {
                  const source = event.detail.value;
                  if (source === 'BLUETOOTH' || source === 'WIFI') void selectSource(source);
                }}
              >
                <IonSelectOption value="BLUETOOTH">Bluetooth</IonSelectOption>
                <IonSelectOption value="WIFI">Wi-Fi do roteador</IonSelectOption>
              </IonSelect>
            </IonItem>

            <IonItem className="control-item">
              <IonLabel>Periodo</IonLabel>
              <IonSelect
                aria-label="Periodo do relatorio"
                value={period}
                disabled={loading}
                onIonChange={(event) => {
                  const value = event.detail.value;
                  if (value === 'DIA' || value === 'SEMANA' || value === 'MES') setPeriod(value);
                }}
              >
                {periods.map((option) => (
                  <IonSelectOption key={option.value} value={option.value}>
                    {option.label}
                  </IonSelectOption>
                ))}
              </IonSelect>
            </IonItem>

            {isBluetooth && (
              <IonButton
                className="action-button"
                expand="block"
                disabled={loading || !nativeAvailable}
                onClick={() => void toggleBluetooth()}
              >
                {dashboard?.bluetoothActive ? 'Pausar leitura' : 'Iniciar leitura Bluetooth'}
              </IonButton>
            )}
          </section>

          <section className="indicator-grid" aria-label="Indicadores do periodo">
            <IonCard className="indicator-card">
              <IonCardHeader>
                <IonCardSubtitle>{passageLabel}</IonCardSubtitle>
                <IonCardTitle>{passageValue === null ? '--' : passageValue}</IonCardTitle>
              </IonCardHeader>
              <IonCardContent>
                {isBluetooth
                  ? 'Novas deteccoes observadas; sinais podem nao identificar um celular de forma persistente.'
                  : dashboard?.amostrasWifi
                    ? `${dashboard.amostrasWifi} amostras agregadas do roteador.`
                    : 'Sem contagem de clientes da loja ate configurar uma fonte autorizada do roteador.'}
              </IonCardContent>
            </IonCard>

            <IonCard className="indicator-card">
              <IonCardHeader>
                <IonCardSubtitle>{averageLabel}</IonCardSubtitle>
                <IonCardTitle>{formatDuration(averageValue)}</IonCardTitle>
              </IonCardHeader>
              <IonCardContent>
                A estimativa usa amostras disponiveis e nao substitui a media de visitas confirmadas.
              </IonCardContent>
            </IonCard>

            <IonCard className="indicator-card">
              <IonCardHeader>
                <IonCardSubtitle>Fonte e estado</IonCardSubtitle>
                <IonCardTitle>{dashboard?.source === 'WIFI' ? 'Wi-Fi' : 'Bluetooth'}</IonCardTitle>
              </IonCardHeader>
              <IonCardContent>{sourceState}</IonCardContent>
            </IonCard>
          </section>

          <div className="detail-grid">
            <section className="panel" aria-labelledby="report-title">
              <p className="eyebrow">Serie do periodo</p>
              <h2 id="report-title">Movimento observado</h2>
              {wifiWithoutSamples ? (
                <p className="empty-chart" role="status">
                  O estado Wi-Fi deste telefone nao representa os clientes da loja. Configure a API do roteador.
                </p>
              ) : (
                <ReportChart points={chartPoints} source={dashboard?.source ?? 'BLUETOOTH'} />
              )}
            </section>

            <aside className="panel source-panel" aria-labelledby="source-title">
              <p className="eyebrow">Transparencia da medicao</p>
              <h2 id="source-title">O que este numero significa</h2>
              {isBluetooth ? (
                <>
                  <p>{sourceState}</p>
                  <p>
                    Android so expoe anuncios e dispositivos descobriveis. Enderecos aleatorios e
                    interrupcoes de sinal podem dividir ou perder uma observacao.
                  </p>
                  {dashboard && dashboard.saidasInferidas > 0 && (
                    <p>{dashboard.saidasInferidas} saidas inferidas ficam fora da media confirmada.</p>
                  )}
                </>
              ) : (
                <>
                  <p>{sourceState}</p>
                  <p>
                    O telefone informa apenas a propria conexao. Clientes, passagens e permanencia
                    da loja exigem dados agregados fornecidos pelo roteador.
                  </p>
                </>
              )}
              <IonButton
                fill="clear"
                className="refresh-button"
                disabled={!nativeAvailable || loading}
                onClick={() => void refresh()}
              >
                {loading ? 'Atualizando...' : 'Atualizar dados'}
              </IonButton>
            </aside>
          </div>
        </main>
      </IonContent>
    </IonPage>
  );
}

export default App;
