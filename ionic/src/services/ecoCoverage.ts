// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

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
  /**
   * O Eco viu o periodo inteiro de olhos abertos? Vem do aparelho (`radioFullyObserved`), que e
   * quem sabe quando a vigia comecou e se o registro do receptor pegou. Sem isto, zero minutos
   * no grafico e a soma de "nao desligou" com "ninguem estava olhando".
   */
  observado: boolean;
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

/**
 * A foto que a sondagem de uma fonte deixou guardada no disco.
 *
 * `pedidos` vem mais curto que a foto quando algum vizinho mudou desde que a sonda rodou: e o
 * aparelho que confere, nao a tela. Por isso ele pode vir vazio com `guardada` true -- nesse caso
 * o "usar estes numeros" nao tem o que usar, e a frase diz por que.
 */
export interface ProfileSurvey {
  guardada: boolean;
  aplicavel: boolean;
  /** Epoch ms da foto; zero quando ela nao existe ou o disco guarda texto que nao e numero. */
  instanteMs: number;
  confiabilidade: string;
  pedidos: Record<string, string>;
}

/**
 * Um dos perfis por fonte que o aparelho monta em PerfilDeCalibragem.java.
 *
 * `fonte` fica como texto e nao como lista fechada de quatro palavras: fonte nova que esta tela
 * ainda nao conhece tem de aparecer com o nome que o aparelho trouxe, e nao sumir porque a
 * interface a enumera mal. O mesmo vale para `linhas`.
 */
export interface SourceProfile {
  fonte: string;
  nome: string;
  medeForcaDeSinal: boolean;
  linhas: CalibrationRow[];
  avisos: string[];
  sondagem: ProfileSurvey;
}

/** A resposta do teste de um clique na ponte do USB-C: o estado da maquina, palavra por palavra. */
export interface UsbBridgeTest {
  aceito: boolean;
  estado: string;
  /** A palavra de balcao que o proprio dominio escreve para o estado. */
  estadoDeBalcao: string;
  motivo: string;
  esperandoResposta: boolean;
  tentativasUsadas: number;
  sequenciaEnviada: number;
  respostasForaDaEspera: number;
  bytesSemQuadro: number;
  prazoLimiteMs: number;
  historico: string[];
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
  /**
   * Epoch ms da primeira anotacao viva deste processo; 0 = a vigia ainda nao olhou. Diferente de
   * `radioHistorySince`, que conhece a janela antiga vinda do arquivo e, portanto, nao jura pelo
   * tempo em que o aplicativo esteve fechado.
   */
  radioObservedFrom: number;
  /** O periodo inteiro do relatorio ficou sob os olhos do aparelho? Sem isto, zero minutos nao e medida. */
  radioFullyObserved: boolean;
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
  /**
   * Os quatro perfis por fonte, na ordem da tela. Veio separado de `calibragem` de proposito: as
   * alavancas do bloco radio governam a contagem de hoje, os numeros de perfil governam zona nova,
   * sondagem e barramento serial.
   */
  perfis?: SourceProfile[];
  /** As recusas do ultimo lote de perfil, so na resposta de `setPerfis` e de `aplicarSugestao`. */
  perfisRecusas?: string[];
  /** Quantas ordens de apagamento sairam na volta ao padrao; o executor nao devolve linhas tocadas. */
  perfilChavesApagadas?: number;
  /** O mesmo par, para o jogar-fora da foto da sondagem. */
  sondagemChavesApagadas?: number;
  /** A fonte que a limpeza desta chamada atendeu, na palavra do disco: ble, wifi, classico ou usb. */
  limpezaFonte?: string;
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
  setPerfis(options: {
    valores: Record<string, string>;
    period: ReportPeriod;
    anchor?: number;
  }): Promise<CoverageDashboard>;
  resetPerfil(options: { fonte: string; period: ReportPeriod; anchor?: number }):
    Promise<CoverageDashboard>;
  aplicarSugestao(options: { fonte: string; period: ReportPeriod; anchor?: number }):
    Promise<CoverageDashboard>;
  descartarSondagem(options: { fonte: string; period: ReportPeriod; anchor?: number }):
    Promise<CoverageDashboard>;
  testarPonteUsb(options: Record<string, never>): Promise<UsbBridgeTest>;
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

/**
 * Grava os numeros que a loja escreveu no perfil de uma fonte. Mesma regra da calibragem: texto
 * para o dominio, painel inteiro de volta. O lote vai por fonte porque a recusa e do lote todo --
 * misturar duas fontes num pedido so faria uma escolha errada em uma desfazer a outra.
 */
export async function saveProfiles(
  valores: Record<string, string>,
  period: ReportPeriod,
  anchor?: number
): Promise<CoverageDashboard> {
  return EcoCoverage.setPerfis({ valores, period, anchor });
}

/**
 * Volta o perfil de uma fonte ao padrao da casa. Visita, sessao e alerta ficam onde estao: a
 * porta apaga chaves de perfil, nada de contagem.
 */
export async function resetProfileSource(
  fonte: string,
  period: ReportPeriod,
  anchor?: number
): Promise<CoverageDashboard> {
  return EcoCoverage.resetPerfil({ fonte, period, anchor });
}

/** Aceita a foto que a sondagem deixou guardada. O "usar" passa pela mesma cerca do numero digitado. */
export async function applySurveySuggestion(
  fonte: string,
  period: ReportPeriod,
  anchor?: number
): Promise<CoverageDashboard> {
  return EcoCoverage.aplicarSugestao({ fonte, period, anchor });
}

/** Joga fora a foto da sondagem de uma fonte. O numero vigente da fonte nao e tocado. */
export async function discardSurvey(
  fonte: string,
  period: ReportPeriod,
  anchor?: number
): Promise<CoverageDashboard> {
  return EcoCoverage.descartarSondagem({ fonte, period, anchor });
}

/**
 * O teste de um clique da ponte do USB-C. Nao devolve o painel: devolve a resposta da maquina de
 * estados, com a palavra do dominio e o historico do barramento. Sem adaptador no aparelho, a ponte
 * vem sobre o transporte que nao ha, e a frase que chega e a que o proprio dominio escreveu.
 */
export async function testUsbBridge(): Promise<UsbBridgeTest> {
  return EcoCoverage.testarPonteUsb({});
}
