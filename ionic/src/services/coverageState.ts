import type { CoverageDashboard, ReadingReason, ReadingState } from './ecoCoverage';

export type ReadingPillKey =
  | 'reading.waiting'
  | 'reading.notStarted'
  | 'reading.active'
  | 'reading.networkActive'
  | 'reading.pausedByOperator'
  | 'reading.blocked';

export type ReadingActionKey =
  | 'action.start'
  | 'action.pause'
  | 'action.resume'
  | 'action.retry'
  | 'action.useBluetooth';

export type ReadingGuidanceKey =
  | 'reading.guidance.permission'
  | 'reading.guidance.bluetoothOff'
  | 'reading.guidance.waiting'
  | 'reading.guidance.engine'
  | 'reading.guidance.clock'
  | 'reading.guidance.wifiRadio'
  | 'reading.guidance.wifiConnection'
  | 'reading.guidance.wifiRefused';

export interface ReadingIndicator {
  active: boolean;
  badgeKey: ReadingPillKey;
  /** Cor da pilula: verde lendo, ambar precisa de um passo, neutra sem leitura pedida. */
  tone: 'active' | 'blocked' | 'neutral';
  actionKey: ReadingActionKey;
  guidanceKey: ReadingGuidanceKey | null;
}

const pillByState: Record<ReadingState, ReadingPillKey> = {
  NAO_INICIADO: 'reading.notStarted',
  ATIVO: 'reading.active',
  PAUSADO_PELO_OPERADOR: 'reading.pausedByOperator',
  BLOQUEADO_ACAO_NECESSARIA: 'reading.blocked'
};

const guidanceByReason: Record<ReadingReason, ReadingGuidanceKey | null> = {
  NENHUM: null,
  PERMISSAO_FALTANDO: 'reading.guidance.permission',
  BLUETOOTH_DESLIGADO: 'reading.guidance.bluetoothOff',
  AGUARDANDO_ANDROID: 'reading.guidance.waiting',
  MOTOR_SEM_CONFIRMACAO: 'reading.guidance.engine',
  RELOGIO_DO_TURNO_PARADO: 'reading.guidance.clock',
  RADIO_WIFI_DESLIGADO: 'reading.guidance.wifiRadio',
  SEM_CONEXAO_WIFI: 'reading.guidance.wifiConnection',
  ESCUTA_RECUSADA: 'reading.guidance.wifiRefused'
};

/**
 * The one place that decides what the badge and the main button say. The native side
 * owns the business state (EstadoDaLeitura.java) and sends it with the reason that
 * explains it; this file only turns those two names into catalog keys, so the pill,
 * the button and the guidance line can never disagree with each other.
 */
export function readingIndicator(
  dashboard: CoverageDashboard | null | undefined
): ReadingIndicator {
  if (!dashboard) {
    return {
      active: false,
      badgeKey: 'reading.waiting',
      tone: 'neutral',
      actionKey: 'action.start',
      guidanceKey: null
    };
  }
  const state: ReadingState = dashboard.readingState ?? stateWithoutNativeField(dashboard);
  const reason: ReadingReason = dashboard.readingReason ?? 'NENHUM';
  const active = state === 'ATIVO';
  const blocked = state === 'BLOQUEADO_ACAO_NECESSARIA';
  return {
    active,
    badgeKey: active && dashboard.source === 'WIFI' ? 'reading.networkActive' : pillByState[state],
    tone: active ? 'active' : blocked ? 'blocked' : 'neutral',
    actionKey: actionKey(state, dashboard.source),
    guidanceKey: blocked ? guidanceByReason[reason] : null
  };
}

function actionKey(state: ReadingState, source: CoverageDashboard['source']): ReadingActionKey {
  if (source === 'WIFI') return 'action.useBluetooth';
  if (state === 'ATIVO') return 'action.pause';
  if (state === 'PAUSADO_PELO_OPERADOR') return 'action.resume';
  if (state === 'NAO_INICIADO') return 'action.start';
  return 'action.retry';
}

/**
 * A rede local mediu amostras e nenhum trecho continuo deu media de permanencia.
 * "Sem dados" leria como "nada foi medido", enquanto o corpo do cartao conta as
 * amostras da escuta; as duas frases juntas se contradizem.
 *
 * So a rede local entra aqui porque so ela tem a contagem de amostras no pacote que o
 * aparelho devolve (`amostrasWifi`); o cartao do Bluetooth nao tem essa parelha e
 * continua dizendo "Sem dados" quando nao ha estimativa. Fica aqui, e nao na tela,
 * para que o cartao de permanencia nao diga o contrario do cartao de amostras.
 */
export function stayWithoutContinuousStretch(
  dashboard: CoverageDashboard | null | undefined
): boolean {
  if (!dashboard || dashboard.source !== 'WIFI') return false;
  return dashboard.amostrasWifi > 0 && dashboard.permanenciaMediaEstimadaMs <= 0;
}

/**
 * Fallback for a payload without the state field, which only an older package can
 * produce: it keeps the pill honest about the engine, but cannot tell an untouched
 * device from a paused one, so it never says "not started".
 */
function stateWithoutNativeField(dashboard: CoverageDashboard): ReadingState {
  if (dashboard.source === 'WIFI') return dashboard.wifiListening ? 'ATIVO' : 'BLOQUEADO_ACAO_NECESSARIA';
  if (dashboard.bluetoothActive) return 'ATIVO';
  return dashboard.bluetoothDesired ? 'BLOQUEADO_ACAO_NECESSARIA' : 'PAUSADO_PELO_OPERADOR';
}
