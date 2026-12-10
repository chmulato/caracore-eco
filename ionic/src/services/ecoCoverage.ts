import { Capacitor, registerPlugin } from '@capacitor/core';

export type CoverageSource = 'BLUETOOTH' | 'WIFI';
export type ReportPeriod = 'DIA' | 'SEMANA' | 'MES';

/** O estado de negocio que o proprio aparelho calcula em EstadoDaLeitura.java. */
export type ReadingState =
  | 'NAO_INICIADO'
  | 'ATIVO'
  | 'PAUSADO_PELO_OPERADOR'
  | 'BLOQUEADO_ACAO_NECESSARIA';

/** O passo que falta quando a leitura nao esta andando. NENHUM acompanha os demais estados. */
export type ReadingReason =
  | 'NENHUM'
  | 'PERMISSAO_FALTANDO'
  | 'BLUETOOTH_DESLIGADO'
  | 'AGUARDANDO_ANDROID'
  | 'MOTOR_SEM_CONFIRMACAO'
  | 'MOTOR_SEM_AMOSTRA'
  | 'RADIO_WIFI_DESLIGADO'
  | 'SEM_CONEXAO_WIFI'
  | 'RELOGIO_DO_TURNO_PARADO'
  | 'ESCUTA_RECUSADA';

export interface CoveragePoint {
  inicio: number;
  fim: number;
  rotulo: string;
  passagens: number;
  visitasNaMedia: number;
  saidasInferidas: number;
  tempoMedioMs: number;
  picoBluetooth: number;
  picoWifi: number;
  permanenciaMediaEstimadaMs: number;
}

/** As janelas de radio que a tela do grafico consume, ja no formato que ela pinta. */
export interface RadioWindows {
  minutos: number;
  porBalde: number[];
  desde: number;
}

export interface CoverageDashboard {
  source: CoverageSource;
  period: ReportPeriod;
  bluetoothActive: boolean;
  bluetoothDesired: boolean;
  bluetoothStatus: string;
  readingState?: ReadingState;
  readingReason?: ReadingReason;
  channelStatus: string;
  updateNotice: string;
  updateUrl: string | null;
  wifiRadioEnabled: boolean;
  wifiConnected: boolean;
  wifiListening: boolean;
  wifiStatus: string;
  totalPassagens: number;
  visitasNaMedia: number;
  saidasInferidas: number;
  mediaSessoesMs: number;
  permanenciaMediaEstimadaMs: number;
  picoBluetooth: number;
  picoWifi: number;
  amostrasWifi: number;
  amostrasBluetooth: number;
  /**
   * Minutos cheios de Bluetooth desligado enquanto a rede local estava ligada, no periodo
   * inteiro do relatorio. Zero minutos so significa "desligou nada" depois de
   * radioHistorySince; antes disso o aparelho ainda nao tinha historia para contar.
   */
  bluetoothOffWifiOnMinutes: number;
  /** Os mesmos minutos, um por balde e na mesma ordem de `points`. */
  bluetoothOffByBucket: number[];
  /** Epoch ms do instante mais antigo que o aparelho viu os radios mudarem; 0 = nunca viu. */
  radioHistorySince: number;
  points: CoveragePoint[];
}

interface EcoCoveragePlugin {
  getDashboard(options: { period: ReportPeriod }): Promise<CoverageDashboard>;
  refresh(options: { period: ReportPeriod }): Promise<CoverageDashboard>;
  setSource(options: { source: CoverageSource; period: ReportPeriod }): Promise<CoverageDashboard>;
  setBluetoothActive(options: { active: boolean; period: ReportPeriod }): Promise<CoverageDashboard>;
  resetCount(options: { period: ReportPeriod }): Promise<CoverageDashboard>;
}

const EcoCoverage = registerPlugin<EcoCoveragePlugin>('EcoCoverage');

export function isAndroidCoverageAvailable(): boolean {
  return Capacitor.isNativePlatform() && Capacitor.getPlatform() === 'android';
}

export async function loadCoverageDashboard(period: ReportPeriod): Promise<CoverageDashboard> {
  return EcoCoverage.getDashboard({ period });
}

export async function refreshCoverageDashboard(period: ReportPeriod): Promise<CoverageDashboard> {
  return EcoCoverage.refresh({ period });
}

export async function selectCoverageSource(
  source: CoverageSource,
  period: ReportPeriod
): Promise<CoverageDashboard> {
  return EcoCoverage.setSource({ source, period });
}

export async function setBluetoothActive(
  active: boolean,
  period: ReportPeriod
): Promise<CoverageDashboard> {
  return EcoCoverage.setBluetoothActive({ active, period });
}

/**
 * Recomeca a contagem do zero na fonte selecionada. O que ja foi gravado no aparelho
 * permanece no banco: o gesto so move o marco de comecar a contar, nao apaga sessao.
 */
export async function resetCoverageCount(period: ReportPeriod): Promise<CoverageDashboard> {
  return EcoCoverage.resetCount({ period });
}
