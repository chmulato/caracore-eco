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
  /** Meia-noite de domingo que abre a semana calendario deste balde. */
  inicioDaSemana: number;
  /** 0 = domingo ... 6 = sabado, no fuso do aparelho. */
  diaDaSemana: number;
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
  /** O recorte inteiro esta a frente do relogio: zero minutos aqui ainda nao e uma medida. */
  futuro: boolean;
}

/**
 * Uma alavanca da tela de calibragem. A faixa vem inteira do aparelho (CalibragemDosRadios.java
 * e PerfilDeSinalUsb.java): a interface nao escreve teto nenhum, porque um teto reescado aqui
 * seria a loja gravando um numero que o radio nao aguenta.
 */
export interface CalibrationRow {
  chave: string;
  nome: string;
  bloco: string;
  unidade: string;
  minimo: number;
  maximo: number;
  padrao: number;
  valor: number;
  ajustada: boolean;
  igualAoPadrao: boolean;
  ligado: boolean;
  motivo: string;
}

/** O tom do fone USB como o motor de audio o receberia, sem periferico conectado. */
export interface CalibrationTone {
  formato: string;
  amostras: number;
  periodoEmAmostras: number;
  pico: number;
  taxa: number;
}

export interface CoverageDashboard {
  source: CoverageSource;
  period: ReportPeriod;
  /**
   * Instante (epoch ms) da unidade do calendario que o aparelho desenhou: volta igual ao
   * `anchor` pedido, ou ao relogio do aparelho quando a tela nao escolheu nenhuma.
   */
  anchorMs: number;
  /** Instante (epoch ms) da leitura: o balde que comeca depois dele ainda nao aconteceu. */
  referenceMs: number;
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
  /** As nove alavancas da calibragem, na ordem em que o aparelho as guarda. */
  calibragem?: CalibrationRow[];
  tom?: CalibrationTone;
  /**
   * As frases da ultima tentativa de gravar, quando o aparelho recusou alguma. Vem so na
   * resposta de `setCalibragem`: o painel aberto nao tem de repetir uma recusa de ha meia
   * hora, e o que o disco guarda ja esta nas linhas.
   */
  calibragemRecusas?: string[];
}

interface EcoCoveragePlugin {
  getDashboard(options: { period: ReportPeriod; anchor?: number }): Promise<CoverageDashboard>;
  refresh(options: { period: ReportPeriod; anchor?: number }): Promise<CoverageDashboard>;
  setSource(options: { source: CoverageSource; period: ReportPeriod; anchor?: number }):
    Promise<CoverageDashboard>;
  setBluetoothActive(options: { active: boolean; period: ReportPeriod; anchor?: number }):
    Promise<CoverageDashboard>;
  resetCount(options: { period: ReportPeriod; anchor?: number }): Promise<CoverageDashboard>;
  setCalibragem(options: {
    valores: Record<string, string>;
    period: ReportPeriod;
    anchor?: number;
  }): Promise<CoverageDashboard>;
}

const EcoCoverage = registerPlugin<EcoCoveragePlugin>('EcoCoverage');

export function isAndroidCoverageAvailable(): boolean {
  return Capacitor.isNativePlatform() && Capacitor.getPlatform() === 'android';
}

export async function loadCoverageDashboard(
  period: ReportPeriod,
  anchor?: number
): Promise<CoverageDashboard> {
  return EcoCoverage.getDashboard({ period, anchor });
}

export async function refreshCoverageDashboard(
  period: ReportPeriod,
  anchor?: number
): Promise<CoverageDashboard> {
  return EcoCoverage.refresh({ period, anchor });
}

export async function selectCoverageSource(
  source: CoverageSource,
  period: ReportPeriod,
  anchor?: number
): Promise<CoverageDashboard> {
  return EcoCoverage.setSource({ source, period, anchor });
}

export async function setBluetoothActive(
  active: boolean,
  period: ReportPeriod,
  anchor?: number
): Promise<CoverageDashboard> {
  return EcoCoverage.setBluetoothActive({ active, period, anchor });
}

/**
 * Grava a calibragem escrita na tela. Os valores vao como texto porque o dominio e o unico
 * que decide faixa, e a devolutiva e o painel inteiro: depois de uma recusa a tela reabre com
 * os numeros que o disco aceitou, nao com os que a loja digitou.
 */
export async function saveCalibration(
  valores: Record<string, string>,
  period: ReportPeriod,
  anchor?: number
): Promise<CoverageDashboard> {
  return EcoCoverage.setCalibragem({ valores, period, anchor });
}

/**
 * Recomeca a contagem do zero na fonte selecionada. O que ja foi gravado no aparelho
 * permanece no banco: o gesto so move o marco de comecar a contar, nao apaga sessao.
 */
export async function resetCoverageCount(
  period: ReportPeriod,
  anchor?: number
): Promise<CoverageDashboard> {
  return EcoCoverage.resetCount({ period, anchor });
}
