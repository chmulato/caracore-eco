import type { CoverageDashboard, CoveragePoint, CoverageSource, ReadingReason, ReadingState } from './ecoCoverage';

export type ReadingPillKey =
  | 'reading.waiting'
  | 'reading.notStarted'
  | 'reading.active'
  | 'reading.networkActive'
  | 'reading.pausedByOperator'
  | 'reading.blocked'
  | 'reading.loadFailed';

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
  | 'reading.guidance.engineStalled'
  | 'reading.guidance.clock'
  | 'reading.guidance.wifiRadio'
  | 'reading.guidance.wifiConnection'
  | 'reading.guidance.wifiRefused'
  | 'reading.guidance.loadFailed';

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
  MOTOR_SEM_AMOSTRA: 'reading.guidance.engineStalled',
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
 *
 * `falhaAoCarregar` is the load-failure fact. Without a dashboard and without an
 * error the screen is waiting; with an error the request already failed, so the
 * pill names the failure and the button becomes the retry instead of an
 * "iniciar leitura" that has nothing to start.
 */
export function readingIndicator(
  dashboard: CoverageDashboard | null | undefined,
  falhaAoCarregar = false
): ReadingIndicator {
  if (!dashboard) {
    if (falhaAoCarregar) {
      return {
        active: false,
        badgeKey: 'reading.loadFailed',
        tone: 'blocked',
        actionKey: 'action.retry',
        guidanceKey: 'reading.guidance.loadFailed'
      };
    }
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
 * Medida gravada sem trecho continuo nao e "sem dados": o corpo do cartao conta as
 * amostras, e as duas frases precisam concordar.
 *
 * Vale para as duas fontes porque as duas entregam a sua contagem de amostras no
 * pacote do aparelho (`amostrasWifi` e `amostrasBluetooth`) e estimam permanencia pela
 * mesma regra de area sob a curva. Antes so a rede local entrava aqui, e o cartao do
 * Bluetooth dizia "Sem dados" em cima de medida que estava no arquivo, enquanto o
 * cartao de passagens da mesma fonte contava o que foi observado.
 */
export function stayWithoutContinuousStretch(
  dashboard: CoverageDashboard | null | undefined
): boolean {
  if (!dashboard) return false;
  const amostras = dashboard.source === 'WIFI'
    ? dashboard.amostrasWifi
    : dashboard.amostrasBluetooth;
  return amostras > 0 && dashboard.permanenciaMediaEstimadaMs <= 0;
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

/**
 * Trocar para a rede e a unica troca de fonte que muda o que o aparelho mede: ela
 * liga a escuta do Wi-Fi e para o Bluetooth. Voltar para o Bluetooth nao desliga
 * nada que o operador tenha ligado, entao nao pede confirmacao. Sem painel na mao
 * (`fonteAtual` ausente) a confirmacao tambem vale: o seletor mostra Bluetooth, e
 * o aparelho pode estar contando pela rede sem a tela saber.
 */
export function wifiSwitchNeedsConfirmation(
  fonteAtual: CoverageSource | undefined,
  fonteNova: CoverageSource
): boolean {
  return fonteNova === 'WIFI' && fonteAtual !== 'WIFI';
}

/** A janela de escuta da rede leva cinco segundos; seis cobrem a primeira foto. */
export const REDE_SETTLE_MS = 6_000;

/**
 * Quanto esperar para reler depois que a fonte da rede entra em cena.
 *
 * O aparelho troca para a rede e ja devolve a foto tirada ANTES da janela de escuta
 * que ele mesmo disparou; o ciclo da tela so rele no proximo meio minuto. Nesse vao o
 * grafico mostra o retrato velho enquanto a contagem de amostras ja avancou, e o
 * operador le "nao atualiza". A troca feita na tela pede uma conferida unica assim que
 * a janela termina; e a leitura ativa sem a primeira janela entregue (aparelho aberto
 * direto na rede) pede a mesma conferida, que se repetiria so enquanto a escuta nao
 * terminasse nem bloqueasse, entao o laco se encerra sozinho.
 */
export function networkSettleDelay(
  dashboard: CoverageDashboard | null | undefined,
  trocouParaRede: boolean
): number | null {
  if (trocouParaRede) return REDE_SETTLE_MS;
  if (!dashboard || dashboard.source !== 'WIFI') return null;
  return dashboard.readingState === 'ATIVO' && !dashboard.wifiListening ? REDE_SETTLE_MS : null;
}

export type ChartEmptyReason = 'sem-amostras' | 'sem-contagem' | null;

/**
 * Grafico vazio nao e um estado so. Sem amostra nenhuma a frase certa e a de sempre;
 * com amostra gravada e contagem zero a frase tem de dizer as duas coisas, porque
 * "sem amostras nesta faixa" ali seria mentira: a escuta mediu e nao contou passagem.
 * A fonte decide qual campo do ponto se desenha, e a contagem de amostras dela propria
 * decide se ha o que dizer.
 */
export function chartEmptyReason(
  pontos: CoveragePoint[],
  fonte: CoverageSource,
  amostrasDaFonte: number
): ChartEmptyReason {
  if (pontos.length === 0) return 'sem-amostras';
  const contagem = pontos.some((ponto) => (
    fonte === 'BLUETOOTH' ? ponto.passagens > 0 : ponto.picoWifi > 0
  ));
  if (contagem) return null;
  return amostrasDaFonte > 0 ? 'sem-contagem' : 'sem-amostras';
}

export type RadioNoteKey =
  | 'chart.radio.todoFuturo'
  | 'chart.radio.semHistorico'
  | 'chart.radio.semObservacao'
  | 'chart.radio.nunca'
  | 'chart.radio.desligado'
  | 'chart.radio.desligadoSemMarca';

/** O que a faixa de radio sabe de si, nas mesmas palavras que o aparelho entrega. */
export interface RadioNoteInput {
  futuro: boolean;
  desde: number;
  minutos: number;
  observado: boolean;
}

/**
 * A frase que acompanha a faixa de radio. As seis dizem coisas diferentes e nao sao
 * intercambiaveis: recorte todo no futuro nao tem medida nenhuma, sem historia o zero e
 * ignorancia do aparelho, com minutos a tela aponta onde eles aconteceram -- so aponta a
 * marca se o grafico esta desenhado, porque estado vazio nao tem coluna.
 *
 * A ordem das duas ultimas importa. Minutos maiores que zero sao prova de existencia: uma
 * janela desligada aconteceu e foi vista, e nenhum buraco de observacao desfaz isso. Zero
 * minutos e uma negacao, e negar so vale sobre o tempo que o Eco acompanhou -- app aberto
 * desde o comeco do periodo e vigia de radio registrada. Sem essa segunda condicao, o
 * silencio do aplicativo estaria sendo lido como "o Bluetooth nao desligou".
 */
export function radioNoteKey(radio: RadioNoteInput, comMarca: boolean): RadioNoteKey {
  if (radio.futuro) return 'chart.radio.todoFuturo';
  if (radio.desde === 0) return 'chart.radio.semHistorico';
  if (radio.minutos > 0) return comMarca ? 'chart.radio.desligado' : 'chart.radio.desligadoSemMarca';
  return radio.observado ? 'chart.radio.nunca' : 'chart.radio.semObservacao';
}
