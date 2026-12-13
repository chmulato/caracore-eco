// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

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
  applySurveySuggestion,
  discardSurvey,
  isAndroidCoverageAvailable,
  refreshCoverageDashboard,
  resetCoverageCount,
  resetProfileSource,
  saveCalibration,
  saveProfiles,
  selectCoverageSource,
  setBluetoothActive,
  testUsbBridge
} from './services/ecoCoverage';
import type {
  CalibrationRow,
  CoverageDashboard,
  CoveragePoint,
  CoverageSource,
  ProfileSurvey,
  RadioWindows,
  ReportPeriod,
  SourceProfile,
  UsbBridgeTest
} from './services/ecoCoverage';
import {
  blocosDaCalibragem,
  estaAlterado,
  mudancasParaGravar,
  padraoDaLinha,
  painelPronto,
  temAlteracao,
  textoNaCaixa,
  tipoDeCampo
} from './services/calibragemState';
import type { CalibrationBlock, CalibrationEdits } from './services/calibragemState';
import {
  fonteTemAjuste,
  mudancasDoPerfil,
  perfilDaTela,
  perfisNaTela,
  sondagemSuperada,
  sondagemUsavel,
  temAlteracaoNoPerfil
} from './services/perfisState';
import {
  chartEmptyReason,
  networkSettleStep,
  radioNoteKey,
  readingIndicator,
  REDE_SETTLE_TENTATIVAS,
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
  RESET_FAILED: 'error.reset',
  CALIBRATION_WRITE_FAILED: 'error.calibrationWrite',
  PROFILE_WRITE_FAILED: 'error.profileWrite',
  PROFILE_RESET_FAILED: 'error.profileReset',
  PROFILE_SOURCE_REQUIRED: 'error.profileSource',
  SUGGESTION_APPLY_FAILED: 'error.suggestionApply',
  SURVEY_DISCARD_FAILED: 'error.surveyDiscard',
  USB_BRIDGE_FAILED: 'error.usbBridge'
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
 * Uma linha so, sem lista: a mesma frase serve ao grafico desenhado e ao estado vazio,
 * porque balde zerado nao apaga o fato de o radio ter ficado desligado com a rede ligada.
 * A escolha da frase mora em `radioNoteKey`, junto das outras decisoes da tela.
 */
function NotaDoRadio({ radio, comMarca }: { radio: RadioWindows; comMarca: boolean }) {
  return (
    <p className="chart-radio-note" role="status">
      <LocalizedLabel id={radioNoteKey(radio, comMarca)} values={{ count: radio.minutos }} />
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

// O aparelho manda o nome da fonte em ASCII ("Bluetooth classico"): a tela mostra o rotulo
// acentuado da casa quando conhece a fonte e mantem o nome do aparelho quando nao conhece.
function rotuloDaFonte(fonte: string, nome: string, t: Translator): string {
  const chave = `perfil.fonte.${fonte}` as TranslationKey;
  const rotulo = t(chave);
  return rotulo === chave ? nome : rotulo;
}

/**
 * Uma alavanca da calibragem. O numero, a faixa e a frase do motivo vem do aparelho
 * (CalibragemDosRadios.java e PerfilDeSinalUsb.java); a tela so decide o controle: caixa para
 * tempo, frequencia e altura, dois botoes para o unico liga/desliga. Um slider seria a loja
 * escrevendo com o polegar um numero que o radio nao aguenta, e a faixa apareceria so depois.
 */
function AlavancaDaCalibragem({
  linha,
  edits,
  travado,
  onEscrever
}: {
  linha: CalibrationRow;
  edits: CalibrationEdits;
  travado: boolean;
  onEscrever: (chave: string, valor: string) => void;
}) {
  const { t } = useTranslation();
  const chaveDeCampo = `calib-campo-${linha.chave}`;
  const rotuloDe = `calib-nome-${linha.chave}`;
  const botao = tipoDeCampo(linha) === 'botao';
  const alterada = estaAlterado(linha, edits);
  const valorNaCaixa = textoNaCaixa(linha, edits);
  // O padrao que a tecla de restaurar devolve, dito por extenso: numero com unidade ou a
  // palavra do liga/desliga. O selo abaixo nunca deixa a loja adivinhar qual era o original.
  const valorPadrao = botao
    ? (linha.padrao === 1 ? t('calibragem.ligado') : t('calibragem.desligado'))
    : `${linha.padrao} ${linha.unidade}`;
  return (
    <div className={alterada ? 'calib-row is-edited' : 'calib-row'}>
      {botao ? (
        <span className="calib-name" id={rotuloDe}>{linha.nome}</span>
      ) : (
        <label className="calib-name" id={rotuloDe} htmlFor={chaveDeCampo}>{linha.nome}</label>
      )}
      {linha.ajustada && (
        <span className="calib-badge"><LocalizedLabel id="calibragem.ajustada" /></span>
      )}
      {botao ? (
        <div className="calib-switch" role="group" aria-labelledby={rotuloDe}>
          {['1', '0'].map((valor) => (
            <button
              key={valor}
              type="button"
              className={valorNaCaixa === valor ? 'calib-choice is-on' : 'calib-choice'}
              aria-pressed={valorNaCaixa === valor}
              disabled={travado}
              onClick={() => onEscrever(linha.chave, valor)}
            >
              <LocalizedLabel id={valor === '1' ? 'calibragem.ligado' : 'calibragem.desligado'} />
            </button>
          ))}
        </div>
      ) : (
        <input
          id={chaveDeCampo}
          className="calib-number"
          type="number"
          inputMode="numeric"
          min={linha.minimo}
          max={linha.maximo}
          step={1}
          value={valorNaCaixa}
          disabled={travado}
          onChange={(event) => onEscrever(linha.chave, event.currentTarget.value)}
        />
      )}
      <span className="calib-default">
        <LocalizedLabel id="calibragem.padraoValor" values={{ valor: valorPadrao }} />
      </span>
      <p className="calib-range">
        {botao
          ? (linha.padrao === 1
            ? <LocalizedLabel id="calibragem.comecaLigado" />
            : <LocalizedLabel id="calibragem.comecaDesligado" />)
          : t('calibragem.faixa', {
            minimo: linha.minimo,
            maximo: linha.maximo,
            unidade: linha.unidade
          })}
      </p>
      <p className="calib-reason" role={alterada ? 'status' : undefined}>
        {alterada ? t('calibragem.pendente') : linha.motivo}
      </p>
      <button
        type="button"
        className="calib-back"
        disabled={travado || (!alterada && linha.igualAoPadrao)}
        onClick={() => onEscrever(linha.chave, padraoDaLinha(linha))}
      >
        <LocalizedLabel id="calibragem.padrao" />
      </button>
    </div>
  );
}

/**
 * Um bloco da tela. O titulo e a dica de um bloco que este painel ainda nao conhece saem do
 * nome que o aparelho trouxe: alavanca nova nao pode sumir da loja porque a interface nao a
 * enumera, e a pagina seguinte a nomeia direito quando existir.
 */
function BlocoDaCalibragem({
  bloco,
  edits,
  travado,
  onEscrever
}: {
  bloco: CalibrationBlock;
  edits: CalibrationEdits;
  travado: boolean;
  onEscrever: (chave: string, valor: string) => void;
}) {
  const { t } = useTranslation();
  return (
    <section className="calib-block" aria-labelledby={`calib-bloco-${bloco.chave}`}>
      <h3 id={`calib-bloco-${bloco.chave}`}>
        {bloco.tituloKey ? t(bloco.tituloKey) : bloco.chave}
      </h3>
      {bloco.dicaKey && <p className="calib-hint"><LocalizedLabel id={bloco.dicaKey} /></p>}
      {bloco.linhas.map((linha) => (
        <AlavancaDaCalibragem
          key={linha.chave}
          linha={linha}
          edits={edits}
          travado={travado}
          onEscrever={onEscrever}
        />
      ))}
    </section>
  );
}

/**
 * A foto que a sondagem de uma fonte deixou no disco.
 *
 * As duas saidas sao diferentes e a tela nao as troca: "usar" escreve os numeros propostos,
 * "jogar fora" apaga a foto sem tocar no numero vigente. Quando o aparelho diz que a foto nao
 * confere mais com o disco -- um vizinho mudou depois -- a primeira tecla fica apagada com a
 * palavra do porque ao lado, e nao escondida: a loja precisa saber que houve uma sondagem.
 */
function CartaoDaSondagem({
  nome,
  foto,
  travado,
  onUsar,
  onJogarFora
}: {
  nome: string;
  foto: ProfileSurvey | undefined;
  travado: boolean;
  onUsar: () => void;
  onJogarFora: () => void;
}) {
  const { t } = useTranslation();
  if (!foto || !foto.guardada) return null;
  const usavel = sondagemUsavel(foto);
  const propostas = Object.keys(foto.pedidos).sort();
  return (
    <div className="perf-survey">
      <p className="perf-survey-title"><LocalizedLabel id="perfil.sondagem" values={{ nome }} /></p>
      {propostas.length > 0 && (
        <ul className="perf-survey-list">
          {propostas.map((chave) => (
            <li key={chave}>{t('perfil.sondagemItem', { chave, valor: foto.pedidos[chave] })}</li>
          ))}
        </ul>
      )}
      {foto.confiabilidade && (
        <p className="perf-survey-note">
          {t('perfil.confiabilidade', { valor: foto.confiabilidade })}
        </p>
      )}
      {sondagemSuperada(foto) && (
        <p className="perf-survey-note"><LocalizedLabel id="perfil.sondagemSuperada" /></p>
      )}
      {usavel && propostas.length === 0 && (
        <p className="perf-survey-note"><LocalizedLabel id="perfil.sondagemSemNumero" /></p>
      )}
      <div className="perf-actions">
        <IonButton
          className="perf-apply"
          expand="block"
          disabled={travado || !usavel}
          onClick={onUsar}
        >
          <LocalizedLabel id="perfil.usarSondagem" />
        </IonButton>
        <IonButton
          className="perf-discard"
          expand="block"
          fill="outline"
          disabled={travado}
          onClick={onJogarFora}
        >
          <LocalizedLabel id="perfil.descartar" />
        </IonButton>
      </div>
    </div>
  );
}

/**
 * O teste de um clique da ponte do USB-C. A tela nao deduz nada do conector: mostra a palavra que
 * o dominio escolheu para o estado, os contadores da maquina e o historico do barramento como ele
 * veio. Sem adaptador no aparelho, e isso que aparece -- e honesto justamente por nao estar vazio.
 */
function PainelDaPonteUsb({
  resultado,
  ocupada,
  travado,
  erro,
  onTestar
}: {
  resultado: UsbBridgeTest | null;
  ocupada: boolean;
  travado: boolean;
  erro: string;
  onTestar: () => void;
}) {
  const { t } = useTranslation();
  return (
    <div className="perf-bridge">
      <p className="perf-bridge-intro"><LocalizedLabel id="perfil.ponteIntro" /></p>
      <IonButton
        className="perf-bridge-test"
        expand="block"
        disabled={travado || ocupada}
        onClick={onTestar}
      >
        <LocalizedLabel id={ocupada ? 'perfil.ponteTestando' : 'perfil.testarPonte'} />
      </IonButton>
      {erro && <p className="perf-bridge-error" role="alert">{erro}</p>}
      {resultado && (
        <div className="perf-bridge-answer" role="status">
          <p className="perf-bridge-state">{resultado.estadoDeBalcao}</p>
          {resultado.motivo && <p className="perf-bridge-note">{resultado.motivo}</p>}
          <p className="perf-bridge-count">
            {t('perfil.ponteContagem', {
              tentativas: resultado.tentativasUsadas,
              sequencia: resultado.sequenciaEnviada,
              fora: resultado.respostasForaDaEspera,
              bytes: resultado.bytesSemQuadro
            })}
          </p>
          {resultado.historico.length > 0 && (
            <ul className="perf-bridge-log">
              {resultado.historico.map((linha) => <li key={linha}>{linha}</li>)}
            </ul>
          )}
        </div>
      )}
    </div>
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
  // A fonte da rede devolve a foto anterior a janela de escuta que ela mesma disparou:
  // esta espera conta quantas conferidas curtas ainda cabem (zero = desligada).
  const [redeSettle, setRedeSettle] = useState(0);
  const abriuNaRede = useRef(false);
  // As duas trocas que mudam o que o aparelho mede ou recomecam a contagem so saem
  // depois de um toque a mais. O painel aberto segura o seletor na fonte que ja esta
  // valendo, para a tela nunca mostrar Wi-Fi enquanto a troca esta por confirmar.
  const [fontePendente, setFontePendente] = useState<CoverageSource | null>(null);
  const [zeramentoPendente, setZeramentoPendente] = useState(false);
  // A calibragem e a segunda tela do painel: abre a partir dos controles e fica fora da primeira
  // dobra. O que a loja digitou mora aqui, nunca no estado que o aparelho devolve, porque uma
  // tecla em cima do numero do disco faria a tela mentir sobre o que ja foi gravado.
  const [calibragemAberta, setCalibragemAberta] = useState(false);
  const [calibragemEdits, setCalibragemEdits] = useState<CalibrationEdits>({});
  const [calibragemRecusas, setCalibragemRecusas] = useState<string[]>([]);
  const [calibragemAviso, setCalibragemAviso] = useState('');
  // O perfil por fonte e uma tela apartada da calibragem dos radios, e nao mais um bloco dela: os
  // numeros governam coisas diferentes (a contagem de hoje de um, zona nova e ponte serial do
  // outro) e vao por portas diferentes. O que a loja digitou fica separado de proposito, porque um
  // lote misturado o aparelho recusa inteiro.
  const [perfilAberta, setPerfilAberta] = useState(false);
  const [perfilEdits, setPerfilEdits] = useState<CalibrationEdits>({});
  const [perfilRecusas, setPerfilRecusas] = useState<string[]>([]);
  const [perfilAviso, setPerfilAviso] = useState('');
  const [perfilPendente, setPerfilPendente] = useState('');
  const [fonteDoPerfil, setFonteDoPerfil] = useState('');
  const [ponteResultado, setPonteResultado] = useState<UsbBridgeTest | null>(null);
  const [ponteOcupada, setPonteOcupada] = useState(false);
  const [ponteErro, setPonteErro] = useState('');
  // O menu sanduiche guarda os ajustes de segundo plano (fonte, tempos e perfil): o corpo da
  // tela fica com a leitura e o zerar, e a gaveta fecha pelo botao, pelo fundo escurecido ou
  // pelo Esc, devolvendo o foco ao botao da barra.
  const [menuAberto, setMenuAberto] = useState(false);
  const menuToggleRef = useRef<HTMLButtonElement | null>(null);
  const menuCloseRef = useRef<HTMLButtonElement | null>(null);
  const menuDrawerRef = useRef<HTMLElement | null>(null);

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

  // Abrir a tela direto na rede (a fonte persiste entre aberturas) arma a mesma espera
  // da troca, uma vez por abertura: a primeira foto chega antes de a janela terminar.
  useEffect(() => {
    if (!dashboard || abriuNaRede.current) return;
    abriuNaRede.current = true;
    if (dashboard.source === 'WIFI') setRedeSettle(REDE_SETTLE_TENTATIVAS);
  }, [dashboard]);

  // A espera curta da rede, em passos: cada passo confere o painel em segundo plano e
  // conta uma tentativa. A decisao de esperar ou parar mora em networkSettleStep, e o
  // teto impede releitura eterna de um aparelho que nao entrega janela nenhuma.
  useEffect(() => {
    const passo = networkSettleStep(dashboard, redeSettle);
    if (passo.esperarMs === null) {
      if (passo.restantes !== redeSettle) setRedeSettle(passo.restantes);
      return undefined;
    }
    const timer = window.setTimeout(() => {
      setRedeSettle(passo.restantes);
      void refresh(true);
    }, passo.esperarMs);
    return () => window.clearTimeout(timer);
  }, [dashboard, redeSettle, refresh]);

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
    if (source !== 'WIFI') setRedeSettle(0);
    const pedido = requestDashboard(() => selectCoverageSource(source, period, anchor), true);
    if (source === 'WIFI') {
      // A espera arma depois da resposta: a foto que volta ja e a da fonte nova, e as
      // conferidas nao sao gastas julgando o retrato antigo do Bluetooth.
      void pedido.then(() => setRedeSettle(REDE_SETTLE_TENTATIVAS));
    }
    return pedido;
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

  const abrirMenu = () => setMenuAberto(true);
  // Fechar a gaveta tambem descarta a troca de fonte que esperava confirmacao: ela nunca saiu
  // da tela, entao nada foi pedido ao aparelho.
  const fecharMenu = () => {
    setMenuAberto(false);
    setFontePendente(null);
    menuToggleRef.current?.focus();
  };

  // Com a gaveta aberta, o foco vai para o fechar, o Esc sai de qualquer ponto dela e o Tab
  // circula dentro dela. Sem a armadilha, o teclado atravessava para o relatorio atras do fundo
  // escurecido, que a loja enxerga como uma tela so.
  useEffect(() => {
    if (!menuAberto) return undefined;
    menuCloseRef.current?.focus();
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        fecharMenu();
        return;
      }
      if (event.key !== 'Tab') return;
      const gaveta = menuDrawerRef.current;
      if (!gaveta) return;
      const focaveis = Array.from(gaveta.querySelectorAll<HTMLElement>(
        'button:not([disabled]), select:not([disabled]), a[href], input:not([disabled]), [tabindex]:not([tabindex="-1"])'
      ));
      if (focaveis.length === 0) return;
      const primeiro = focaveis[0];
      const ultimo = focaveis[focaveis.length - 1];
      const ativo = document.activeElement;
      const fora = !ativo || !gaveta.contains(ativo);
      if (event.shiftKey && (fora || ativo === primeiro)) {
        event.preventDefault();
        ultimo.focus();
      } else if (!event.shiftKey && (fora || ativo === ultimo)) {
        event.preventDefault();
        primeiro.focus();
      }
    };
    document.addEventListener('keydown', onKeyDown);
    return () => document.removeEventListener('keydown', onKeyDown);
  }, [menuAberto]);

  // A folha aberta pelo menu nasce abaixo da dobra: rolar ate o titulo dela e o que mostra
  // que o toque fez alguma coisa. So a abertura dispara, nunca a digitacao.
  useEffect(() => {
    if (!calibragemAberta) return;
    document.getElementById('calibragem-title')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }, [calibragemAberta]);

  useEffect(() => {
    if (!perfilAberta) return;
    document.getElementById('perfil-title')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }, [perfilAberta]);

  // As alavancas que a tela mostra: sempre as que o aparelho mandou, nunca uma faixa escrita aqui.
  const linhasDaCalibragem = useMemo<CalibrationRow[]>(() => dashboard?.calibragem ?? [], [dashboard]);
  const blocosNaTela = useMemo(() => blocosDaCalibragem(linhasDaCalibragem), [linhasDaCalibragem]);
  // As fontes que o aparelho trouxe, na ordem dele: a tela nao reenumera quatro palavras.
  const perfisDaTela = useMemo<SourceProfile[]>(() => perfisNaTela(dashboard?.perfis), [dashboard]);
  const perfilAberto = useMemo(() => perfilDaTela(perfisDaTela, fonteDoPerfil), [perfisDaTela, fonteDoPerfil]);
  // Numa fonte recem-saida de fabrica nao ha chave para apagar: o restaurar fica apagado em vez de
  // prometer uma limpeza que o aparelho devolveria com "Nada foi apagado".
  const ajusteNaFonte = fonteTemAjuste(perfilAberto);

  const abrirCalibragem = () => {
    setCalibragemEdits({});
    setCalibragemRecusas([]);
    setCalibragemAviso('');
    setCalibragemAberta(true);
  };

  // Fechar descarta o que foi digitado e nao gravado: o numero torto que morreu na caixa nao tem
  // de reaparecer meio-dia depois como se a loja ainda o quisesse.
  const fecharCalibragem = () => {
    setCalibragemAberta(false);
    setCalibragemEdits({});
    setCalibragemRecusas([]);
    setCalibragemAviso('');
  };

  const escreverCalibragem = (chave: string, valor: string) => {
    setCalibragemAviso('');
    setCalibragemEdits((atual) => {
      const proximo: Record<string, string> = { ...atual };
      proximo[chave] = valor;
      return proximo;
    });
  };

  // A gravacao e uma so para o lote todo: o aparelho recusa um numero fora da faixa devolvendo a
  // lista inteira sem tocar no disco, entao a tela nao pode fingir que gravou os vizinhos.
  const gravarCalibragem = () => {
    const pedidos = mudancasParaGravar(linhasDaCalibragem, calibragemEdits);
    setCalibragemRecusas([]);
    setCalibragemAviso('');
    return requestDashboard(async () => {
      const resultado = await saveCalibration(pedidos, period, anchor);
      const recusas = resultado.calibragemRecusas ?? [];
      setCalibragemRecusas(recusas);
      setCalibragemAviso(recusas.length === 0 ? t('calibragem.saved') : '');
      // Recusado, o que foi digitado fica na caixa para a loja corrigir; gravado, a caixa passa a
      // mostrar o numero que o proprio aparelho le de volta do disco.
      if (recusas.length === 0) setCalibragemEdits({});
      return resultado;
    }, true);
  };

  // A aba aberta e a que o painel tem: fonte que sumiu do disco cai na primeira da lista, e todo
  // pedido sai com a fonte resolvida pelo aparelho, nunca com a palavra que a tela guardou.
  const fonteAlvo = perfilAberto?.fonte ?? '';

  const abrirPerfis = () => {
    setPerfilEdits({});
    setPerfilRecusas([]);
    setPerfilAviso('');
    setPerfilPendente('');
    setFonteDoPerfil('');
    setPonteResultado(null);
    setPonteErro('');
    setPerfilAberta(true);
  };

  const fecharPerfis = () => {
    setPerfilAberta(false);
    setPerfilEdits({});
    setPerfilRecusas([]);
    setPerfilAviso('');
    setPerfilPendente('');
    setPonteResultado(null);
    setPonteErro('');
  };

  // Uma caixa por chave do disco, e as chaves de perfil carregam a fonte no nome
  // (PerfilDeCalibragem.chaveDeDisco), entao o mapa serve as abas sem uma escolha vazar para a
  // outra: trocar de aba nao apaga o que foi digitado, porque nada ali pertence a outra fonte.
  const escreverPerfil = (chave: string, valor: string) => {
    setPerfilAviso('');
    setPerfilEdits((atual) => {
      const proximo: Record<string, string> = { ...atual };
      proximo[chave] = valor;
      return proximo;
    });
  };

  const trocarFonteDoPerfil = (fonte: string) => {
    setFonteDoPerfil(fonte);
    setPerfilRecusas([]);
    setPerfilAviso('');
    setPerfilPendente('');
  };

  const gravarPerfil = () => {
    const pedidos = mudancasDoPerfil(perfisDaTela, fonteAlvo, perfilEdits);
    setPerfilRecusas([]);
    setPerfilAviso('');
    return requestDashboard(async () => {
      const resultado = await saveProfiles(pedidos, period, anchor);
      const recusas = resultado.perfisRecusas ?? [];
      setPerfilRecusas(recusas);
      setPerfilAviso(recusas.length === 0 ? t('perfil.saved') : '');
      if (recusas.length === 0) setPerfilEdits({});
      return resultado;
    }, true);
  };

  // "Voltar ao padrao" e o unico gesto desta folha que apaga alguma coisa, entao ele pede um toque
  // a mais e diz quantas ordens o aparelho pretende tirar do disco. O contador vem na resposta: a
  // tela nao sabe, e nao pode inventar, quantos ajustes a loja tinha escrito naquela fonte.
  const confirmarRestaurarPerfil = () => {
    const fonte = fonteAlvo;
    const nome = perfilAberto ? rotuloDaFonte(perfilAberto.fonte, perfilAberto.nome, t) : fonte;
    setPerfilPendente('');
    setPerfilRecusas([]);
    setPerfilAviso('');
    return requestDashboard(async () => {
      const resultado = await resetProfileSource(fonte, period, anchor);
      if ((resultado.limpezaFonte ?? '') !== fonte) {
        setPerfilAviso(t('perfil.resetDoFeito'));
        return resultado;
      }
      setPerfilEdits({});
      setPerfilAviso(t('perfil.resetOk', {
        nome,
        count: resultado.perfilChavesApagadas ?? 0
      }));
      return resultado;
    }, true);
  };

  const aplicarSugestaoDaFonte = () => {
    const fonte = fonteAlvo;
    const nome = perfilAberto ? rotuloDaFonte(perfilAberto.fonte, perfilAberto.nome, t) : fonte;
    setPerfilRecusas([]);
    setPerfilAviso('');
    return requestDashboard(async () => {
      const resultado = await applySurveySuggestion(fonte, period, anchor);
      const recusas = resultado.perfisRecusas ?? [];
      setPerfilRecusas(recusas);
      if (recusas.length === 0) setPerfilEdits({});
      setPerfilAviso(recusas.length === 0 ? t('perfil.aplicado', { nome }) : '');
      return resultado;
    }, true);
  };

  const descartarSondagemDaFonte = () => {
    const fonte = fonteAlvo;
    const nome = perfilAberto ? rotuloDaFonte(perfilAberto.fonte, perfilAberto.nome, t) : fonte;
    setPerfilAviso('');
    return requestDashboard(async () => {
      const resultado = await discardSurvey(fonte, period, anchor);
      setPerfilAviso(t('perfil.descartado', {
        nome,
        count: resultado.sondagemChavesApagadas ?? 0
      }));
      return resultado;
    }, true);
  };

  // A ponte nao devolve painel, devolve a maquina de estados do cabo: por isso ela nao passa pelo
  // pedido que troca o dashboard, que jogaria fora a resposta de uma porta que nao e a dela.
  const testarPonte = async () => {
    if (!nativeAvailable || ponteOcupada) return;
    setPonteOcupada(true);
    setPonteErro('');
    try {
      setPonteResultado(await testUsbBridge());
    } catch (reason) {
      setPonteResultado(null);
      setPonteErro(errorMessage(reason, t));
    } finally {
      setPonteOcupada(false);
    }
  };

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
      futuro: periodoTodoFuturo(chartPoints, dashboard.referenceMs),
      observado: dashboard.radioFullyObserved
    }
    : { minutos: 0, porBalde: [], desde: 0, futuro: false, observado: false }, [dashboard, chartPoints]);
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
  // O nome da fonte que esta valendo, na palavra do cartao: a confirmacao de zerar e o titulo
  // do cartao dizem o mesmo nome, senao a loja confirma uma fonte e le outra.
  const nomeDaFonte = t(dashboard?.source === 'WIFI' ? 'source.wifi' : 'source.bluetooth');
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
          {/* O menu sanduiche abre a gaveta dos ajustes: fonte, tempos e perfil saem do meio
              da tela e ficam a um toque da barra, sem competir com o grafico. */}
          <IonButtons slot="start">
            <button
              ref={menuToggleRef}
              type="button"
              className="menu-toggle"
              aria-label={t('menu.open')}
              aria-haspopup="dialog"
              aria-expanded={menuAberto}
              aria-controls={menuAberto ? 'app-menu' : undefined}
              onClick={abrirMenu}
            >
              <span aria-hidden="true">{'\u2630'}</span>
            </button>
          </IonButtons>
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
                <IonCardTitle>{nomeDaFonte}</IonCardTitle>
              </IonCardHeader>
              <IonCardContent>{sourceState}</IonCardContent>
            </IonCard>
          </section>

          {/* O corpo guarda um gesto so: zerar a contagem, com a confirmacao que ele pede
              antes de o aparelho receber o pedido. Fonte, tempos e perfil moram no menu
              sanduiche da barra de cima, fora da primeira dobra. */}
          <section className="panel settings-panel" aria-labelledby="settings-title">
            <h2 id="settings-title"><LocalizedLabel id="controls.label" /></h2>

            <IonButton
              className="reset-button"
              expand="block"
              fill="outline"
              disabled={loading || !nativeAvailable}
              onClick={() => setZeramentoPendente(true)}
            >
              <LocalizedLabel id="action.reset" />
            </IonButton>

            {zeramentoPendente && (
              <section className="confirm-panel" aria-labelledby="confirm-reset-title">
                <h2 id="confirm-reset-title" className="confirm-title">
                  <LocalizedLabel id="confirm.resetTitle" values={{ nome: nomeDaFonte }} />
                </h2>
                <ul className="confirm-facts">
                  <li><LocalizedLabel id="confirm.resetBody" values={{ nome: nomeDaFonte }} /></li>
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

          {/* A segunda tela. Ela nao compete com o grafico: so existe quando a loja abre, fica
              abaixo dos controles e nao tira nada da primeira dobra. */}
          {calibragemAberta && (
            <section className="panel calibragem-panel" aria-labelledby="calibragem-title">
              <h2 id="calibragem-title"><LocalizedLabel id="calibragem.title" /></h2>
              <p className="calib-intro"><LocalizedLabel id="calibragem.intro" /></p>
              <p className="calib-scope"><LocalizedLabel id="calibragem.semRssi" /></p>
              {painelPronto(dashboard) ? (
                blocosNaTela.map((bloco) => (
                  <BlocoDaCalibragem
                    key={bloco.chave}
                    bloco={bloco}
                    edits={calibragemEdits}
                    travado={loading || !nativeAvailable}
                    onEscrever={escreverCalibragem}
                  />
                ))
              ) : (
                <p className="calib-empty" role="status">
                  <LocalizedLabel id={!nativeAvailable || loading || !dashboard ? 'source.loading' : 'calibragem.empty'} />
                </p>
              )}
              {dashboard?.tom && painelPronto(dashboard) && (
                <div className="calib-tone">
                  <p>{t('calibragem.tom', { formato: dashboard.tom.formato })}</p>
                  <p>{t('calibragem.tomPico', { pico: dashboard.tom.pico })}</p>
                </div>
              )}
              {calibragemRecusas.length > 0 && (
                <div className="calib-refusals" role="alert">
                  <p><LocalizedLabel id="calibragem.refused" /></p>
                  <ul>
                    {calibragemRecusas.map((recusa) => <li key={recusa}>{recusa}</li>)}
                  </ul>
                </div>
              )}
              {calibragemAviso && <p className="calib-saved" role="status">{calibragemAviso}</p>}
              <div className="calib-actions">
                <IonButton
                  className="calib-save"
                  expand="block"
                  disabled={loading || !nativeAvailable || !temAlteracao(linhasDaCalibragem, calibragemEdits)}
                  onClick={() => void gravarCalibragem()}
                >
                  <LocalizedLabel id="calibragem.save" />
                </IonButton>
                <IonButton
                  className="calib-undo"
                  expand="block"
                  fill="outline"
                  disabled={!nativeAvailable || !temAlteracao(linhasDaCalibragem, calibragemEdits)}
                  onClick={() => {
                    setCalibragemEdits({});
                    setCalibragemAviso('');
                  }}
                >
                  <LocalizedLabel id="calibragem.clear" />
                </IonButton>
                <IonButton
                  className="calib-close"
                  expand="block"
                  fill="outline"
                  onClick={fecharCalibragem}
                >
                  <LocalizedLabel id="calibragem.close" />
                </IonButton>
              </div>
            </section>
          )}

          {/* A terceira folha. Ela nao compete com o grafico nem com a calibragem: so existe quando
              a loja abre, e cada pedido sai por uma fonte so. */}
          {perfilAberta && (
            <section className="panel perfil-panel" aria-labelledby="perfil-title">
              <h2 id="perfil-title"><LocalizedLabel id="perfil.title" /></h2>
              <p className="perfil-intro"><LocalizedLabel id="perfil.intro" /></p>
              <p className="perfil-scope"><LocalizedLabel id="perfil.scope" /></p>
              {perfisDaTela.length > 0 ? (
                <>
                  <nav className="perfil-tabs" aria-label={t('perfil.fontes')}>
                    {perfisDaTela.map((perfil) => (
                      <button
                        key={perfil.fonte}
                        type="button"
                        className={perfil.fonte === fonteAlvo ? 'perfil-tab is-on' : 'perfil-tab'}
                        aria-pressed={perfil.fonte === fonteAlvo}
                        onClick={() => trocarFonteDoPerfil(perfil.fonte)}
                      >
                        {rotuloDaFonte(perfil.fonte, perfil.nome, t)}
                      </button>
                    ))}
                  </nav>
                  {perfilAberto && (
                    <div className="perfil-body">
                      {!perfilAberto.medeForcaDeSinal && (
                        <p className="perf-strength-note"><LocalizedLabel id="perfil.semForca" /></p>
                      )}
                      {perfilAberto.avisos.length > 0 && (
                        <div className="perf-avisos" role="status">
                          <p><LocalizedLabel id="perfil.aviso" /></p>
                          <ul>
                            {perfilAberto.avisos.map((aviso) => <li key={aviso}>{aviso}</li>)}
                          </ul>
                        </div>
                      )}
                      {perfilAberto.linhas.map((linha) => (
                        <AlavancaDaCalibragem
                          key={linha.chave}
                          linha={linha}
                          edits={perfilEdits}
                          travado={loading || !nativeAvailable}
                          onEscrever={escreverPerfil}
                        />
                      ))}
                      <CartaoDaSondagem
                        nome={rotuloDaFonte(perfilAberto.fonte, perfilAberto.nome, t)}
                        foto={perfilAberto.sondagem}
                        travado={loading || !nativeAvailable}
                        onUsar={() => void aplicarSugestaoDaFonte()}
                        onJogarFora={() => void descartarSondagemDaFonte()}
                      />
                      {perfilAberto.fonte === 'usb' && (
                        <PainelDaPonteUsb
                          resultado={ponteResultado}
                          ocupada={ponteOcupada}
                          travado={!nativeAvailable}
                          erro={ponteErro}
                          onTestar={() => void testarPonte()}
                        />
                      )}
                      <IonButton
                        className="perfil-reset"
                        expand="block"
                        fill="outline"
                        disabled={loading || !nativeAvailable || !ajusteNaFonte}
                        onClick={() => setPerfilPendente(perfilAberto.fonte)}
                      >
                        <LocalizedLabel id="perfil.reset" />
                      </IonButton>
                      {perfilPendente === perfilAberto.fonte && (
                        <section className="confirm-panel" aria-labelledby="perfil-reset-title">
                          <h3 id="perfil-reset-title" className="confirm-title">
                            <LocalizedLabel id="perfil.resetTitle"
                              values={{ nome: rotuloDaFonte(perfilAberto.fonte, perfilAberto.nome, t) }} />
                          </h3>
                          <ul className="confirm-facts">
                            <li><LocalizedLabel id="perfil.resetFato1" /></li>
                            <li><LocalizedLabel id="perfil.resetFato2" /></li>
                            <li><LocalizedLabel id="perfil.resetFato3" /></li>
                          </ul>
                          <div className="confirm-actions">
                            <IonButton
                              className="confirm-action"
                              expand="block"
                              disabled={loading}
                              onClick={() => void confirmarRestaurarPerfil()}
                            >
                              <LocalizedLabel id="confirm.accept" />
                            </IonButton>
                            <IonButton
                              className="confirm-action confirm-action-cancel"
                              expand="block"
                              fill="outline"
                              disabled={loading}
                              onClick={() => setPerfilPendente('')}
                            >
                              <LocalizedLabel id="confirm.cancel" />
                            </IonButton>
                          </div>
                        </section>
                      )}
                    </div>
                  )}
                  {perfilRecusas.length > 0 && (
                    <div className="perf-refusals" role="alert">
                      <p><LocalizedLabel id="perfil.refused" /></p>
                      <ul>
                        {perfilRecusas.map((recusa) => <li key={recusa}>{recusa}</li>)}
                      </ul>
                    </div>
                  )}
                  {perfilAviso && <p className="perf-saved" role="status">{perfilAviso}</p>}
                  <div className="perfil-foot">
                    <IonButton
                      className="perf-save"
                      expand="block"
                      disabled={loading || !nativeAvailable || !temAlteracaoNoPerfil(perfisDaTela, fonteAlvo, perfilEdits)}
                      onClick={() => void gravarPerfil()}
                    >
                      <LocalizedLabel id="perfil.save" />
                    </IonButton>
                    <IonButton
                      className="perf-undo"
                      expand="block"
                      fill="outline"
                      disabled={!nativeAvailable || !temAlteracaoNoPerfil(perfisDaTela, fonteAlvo, perfilEdits)}
                      onClick={() => {
                        setPerfilEdits({});
                        setPerfilAviso('');
                      }}
                    >
                      <LocalizedLabel id="perfil.undo" />
                    </IonButton>
                    <IonButton
                      className="perf-close"
                      expand="block"
                      fill="outline"
                      onClick={fecharPerfis}
                    >
                      <LocalizedLabel id="perfil.close" />
                    </IonButton>
                  </div>
                </>
              ) : (
                <p className="perf-empty" role="status">
                  <LocalizedLabel id={!nativeAvailable || loading || !dashboard ? 'source.loading' : 'perfil.empty'} />
                </p>
              )}
            </section>
          )}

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

      {/* A gaveta dos ajustes. O fundo escurecido, o botao de fechar e o Esc dizem como sair;
          fora da gaveta, o corpo da tela continua sendo o relatorio. */}
      {menuAberto && (
        <>
          <div className="menu-scrim" aria-hidden="true" onClick={fecharMenu} />
          <aside
            id="app-menu"
            ref={menuDrawerRef}
            className="menu-drawer"
            role="dialog"
            aria-modal="true"
            aria-labelledby="menu-title"
          >
            <div className="menu-head">
              <h2 id="menu-title"><LocalizedLabel id="menu.title" /></h2>
              <button ref={menuCloseRef} type="button" className="menu-close" onClick={fecharMenu}>
                <LocalizedLabel id="menu.close" />
              </button>
            </div>

            <div className="menu-source">
              <label htmlFor="coverage-source"><LocalizedLabel id="menu.source" /></label>
              <select
                id="coverage-source"
                value={dashboard?.source ?? 'BLUETOOTH'}
                disabled={!nativeAvailable || loading}
                onChange={(event) => {
                  const source = event.currentTarget.value;
                  if (source !== 'BLUETOOTH' && source !== 'WIFI') return;
                  const precisaConfirmar = wifiSwitchNeedsConfirmation(dashboard?.source, source);
                  pedirFonte(source, event.currentTarget);
                  if (!precisaConfirmar) fecharMenu();
                }}
              >
                <option value="BLUETOOTH"><LocalizedLabel id="source.bluetooth" /></option>
                <option value="WIFI"><LocalizedLabel id="source.wifiLocal" /></option>
              </select>
            </div>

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
                    onClick={() => {
                      void confirmarFonte();
                      fecharMenu();
                    }}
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

            <button
              type="button"
              className="menu-item"
              disabled={!nativeAvailable || calibragemAberta}
              onClick={() => {
                fecharMenu();
                abrirCalibragem();
              }}
            >
              <LocalizedLabel id="calibragem.open" />
            </button>

            <button
              type="button"
              className="menu-item"
              disabled={!nativeAvailable || perfilAberta}
              onClick={() => {
                fecharMenu();
                abrirPerfis();
              }}
            >
              <LocalizedLabel id="perfil.open" />
            </button>
          </aside>
        </>
      )}
    </IonPage>
  );
}

export default App;
