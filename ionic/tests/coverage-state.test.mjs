// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import assert from 'node:assert/strict';
import { after, test } from 'node:test';
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { pathToFileURL } from 'node:url';
import ts from 'typescript';

// A decisao do cartao de leitura mora em src/services/coverageState.ts, que o App.tsx
// usa. Ela e transpilada aqui (e nao duplicada) para que o teste prove o mesmo codigo
// que sobe para o aparelho, sem precisar de navegador nem de React no servidor.
const directory = await mkdtemp(join(tmpdir(), 'eco-coverage-state-'));
after(() => rm(directory, { recursive: true, force: true }));
await writeFile(join(directory, 'package.json'), '{"type":"module"}');
const source = await readFile(new URL('../src/services/coverageState.ts', import.meta.url), 'utf8');
const { outputText } = ts.transpileModule(source, {
  fileName: 'coverageState.ts',
  compilerOptions: { target: ts.ScriptTarget.ES2015, module: ts.ModuleKind.ESNext }
});
await writeFile(join(directory, 'coverageState.js'), outputText);
const { chartEmptyReason, networkSettleStep, radioNoteKey, readingIndicator,
  stayWithoutContinuousStretch, wifiSwitchNeedsConfirmation, REDE_SETTLE_MS,
  REDE_SETTLE_TENTATIVAS } = await import(
  pathToFileURL(join(directory, 'coverageState.js')));

const catalog = await readFile(new URL('../src/i18n/pt-BR.ts', import.meta.url), 'utf8');
const pagina = await readFile(new URL('../src/App.tsx', import.meta.url), 'utf8');

const dashboard = (over = {}) => ({
  source: 'BLUETOOTH',
  bluetoothActive: false,
  bluetoothDesired: false,
  wifiListening: false,
  amostrasWifi: 0,
  amostrasBluetooth: 0,
  ...over
});

test('the screen waiting for the device never claims a stopped reading', () => {
  assert.deepEqual(readingIndicator(null), {
    active: false,
    badgeKey: 'reading.waiting',
    tone: 'neutral',
    actionKey: 'action.start',
    guidanceKey: null
  });
});

test('a failed load is not the waiting state and its button retries', () => {
  assert.deepEqual(readingIndicator(null, true), {
    active: false,
    badgeKey: 'reading.loadFailed',
    tone: 'blocked',
    actionKey: 'action.retry',
    guidanceKey: 'reading.guidance.loadFailed'
  });
  assert.equal(readingIndicator(undefined, true).badgeKey, 'reading.loadFailed');
  assert.equal(readingIndicator(null, false).badgeKey, 'reading.waiting');
  const catalogo = catalog.match(/'reading\.loadFailed': '([^']*)'/);
  assert.ok(catalogo, 'a pilula da falha precisa de texto no catalogo');
  assert.notEqual(catalogo[1], catalog.match(/'reading\.waiting': '([^']*)'/)[1],
    'esperar e falhar nao podem dizer a mesma coisa');
});

test('each business state gets its own pill, button and colour', () => {
  assert.deepEqual(readingIndicator(dashboard({ readingState: 'NAO_INICIADO' })), {
    active: false,
    badgeKey: 'reading.notStarted',
    tone: 'neutral',
    actionKey: 'action.start',
    guidanceKey: null
  });
  assert.deepEqual(readingIndicator(dashboard({ readingState: 'ATIVO', bluetoothActive: true })), {
    active: true,
    badgeKey: 'reading.active',
    tone: 'active',
    actionKey: 'action.pause',
    guidanceKey: null
  });
  assert.deepEqual(readingIndicator(dashboard({ readingState: 'PAUSADO_PELO_OPERADOR' })), {
    active: false,
    badgeKey: 'reading.pausedByOperator',
    tone: 'neutral',
    actionKey: 'action.resume',
    guidanceKey: null
  });
  const pills = ['NAO_INICIADO', 'ATIVO', 'PAUSADO_PELO_OPERADOR', 'BLOQUEADO_ACAO_NECESSARIA']
    .map((state) => readingIndicator(dashboard({ readingState: state })).badgeKey);
  assert.equal(new Set(pills).size, pills.length, 'estado diferentes nao podem dividir a mesma pilula');
});

test('only an operator pause ever offers to resume', () => {
  // O sintoma do laudo: aparelho recem-atualizado com o motor ligando aparecia como
  // "Leitura parada" + "RETOMAR LEITURA". Nenhum estado que nao seja pausa pedida
  // pode chegar nesse botao.
  for (const state of ['NAO_INICIADO', 'ATIVO', 'BLOQUEADO_ACAO_NECESSARIA']) {
    const reading = readingIndicator(dashboard({ readingState: state }));
    assert.notEqual(reading.actionKey, 'action.resume', state);
    assert.notEqual(reading.badgeKey, 'reading.pausedByOperator', state);
  }
});

test('a blocked reading names the step that is missing', () => {
  const guidance = {
    PERMISSAO_FALTANDO: 'reading.guidance.permission',
    BLUETOOTH_DESLIGADO: 'reading.guidance.bluetoothOff',
    AGUARDANDO_ANDROID: 'reading.guidance.waiting',
    MOTOR_SEM_CONFIRMACAO: 'reading.guidance.engine'
  };
  for (const [reason, key] of Object.entries(guidance)) {
    const reading = readingIndicator(dashboard({
      readingState: 'BLOQUEADO_ACAO_NECESSARIA',
      readingReason: reason
    }));
    assert.equal(reading.badgeKey, 'reading.blocked', reason);
    assert.equal(reading.tone, 'blocked', reason);
    assert.equal(reading.actionKey, 'action.retry', reason);
    assert.equal(reading.guidanceKey, key, reason);
    assert.ok(catalog.includes(`'${key}'`), `orientacao sem texto no catalogo: ${key}`);
  }
  // Sem motivo nao ha o que orientar: a pilula continua dizendo que falta um passo.
  assert.equal(readingIndicator(dashboard({
    readingState: 'BLOQUEADO_ACAO_NECESSARIA',
    readingReason: 'NENHUM'
  })).guidanceKey, null);
});

test('the network badge follows the listening window and keeps its own button', () => {
  assert.deepEqual(readingIndicator(dashboard({
    source: 'WIFI', readingState: 'ATIVO', wifiListening: true
  })), {
    active: true,
    badgeKey: 'reading.networkActive',
    tone: 'active',
    actionKey: 'action.useBluetooth',
    guidanceKey: null
  });
  // Janela terminou e o relogio do turno parou: a leitura nao esta funcionando.
  const clock = readingIndicator(dashboard({
    source: 'WIFI', readingState: 'BLOQUEADO_ACAO_NECESSARIA', readingReason: 'RELOGIO_DO_TURNO_PARADO'
  }));
  assert.equal(clock.badgeKey, 'reading.blocked');
  assert.equal(clock.guidanceKey, 'reading.guidance.clock');
  assert.equal(clock.actionKey, 'action.useBluetooth');
  // Radio desligado ou sem conexao tem nome, e o grafico vazio nao e prova de nada.
  assert.equal(readingIndicator(dashboard({
    source: 'WIFI', readingState: 'BLOQUEADO_ACAO_NECESSARIA', readingReason: 'RADIO_WIFI_DESLIGADO'
  })).guidanceKey, 'reading.guidance.wifiRadio');
  assert.equal(readingIndicator(dashboard({
    source: 'WIFI', readingState: 'BLOQUEADO_ACAO_NECESSARIA', readingReason: 'SEM_CONEXAO_WIFI'
  })).guidanceKey, 'reading.guidance.wifiConnection');
  assert.equal(readingIndicator(dashboard({
    source: 'WIFI', readingState: 'BLOQUEADO_ACAO_NECESSARIA', readingReason: 'ESCUTA_RECUSADA'
  })).guidanceKey, 'reading.guidance.wifiRefused');
  assert.equal(readingIndicator(dashboard({ source: 'WIFI', readingState: 'NAO_INICIADO' })).badgeKey,
    'reading.notStarted');
});

test('an older package without the state field still cannot lie about a running reader', () => {
  // D18: o motor esta de pe e a vontade gravada acabou de ser desligada. Sem o campo
  // novo, a tela ainda tem de dizer "ativa" e oferecer pausar, nunca retomar.
  const running = readingIndicator(dashboard({ bluetoothActive: true, bluetoothDesired: false }));
  assert.equal(running.badgeKey, 'reading.active');
  assert.equal(running.actionKey, 'action.pause');
  // Vontade ligada e motor parado: bloqueado, e nao "retomar" como se fosse pausa.
  const waiting = readingIndicator(dashboard({ bluetoothActive: false, bluetoothDesired: true }));
  assert.equal(waiting.actionKey, 'action.retry');
  assert.equal(waiting.badgeKey, 'reading.blocked');
  // Rede sem janela aberta num pacote velho: nao inventa "nunca iniciado".
  assert.equal(readingIndicator(dashboard({ source: 'WIFI', wifiListening: false })).badgeKey,
    'reading.blocked');
});

test('the stay card does not say "sem dados" when the reader did measure', () => {
  // D26 e coerencia entre fontes: as duas gravam uma amostra por batida e estimam a
  // permanencia pela mesma regra. Quando a medida sai zero, "Sem dados" diria que nada
  // foi medido -- e foi. A tela troca a frase nas duas fontes, sem inventar numero.
  assert.equal(stayWithoutContinuousStretch(dashboard({
    source: 'WIFI', amostrasWifi: 3, permanenciaMediaEstimadaMs: 0
  })), true);
  assert.equal(stayWithoutContinuousStretch(dashboard({
    source: 'BLUETOOTH', amostrasBluetooth: 3, permanenciaMediaEstimadaMs: 0
  })), true);

  assert.equal(stayWithoutContinuousStretch(dashboard({
    source: 'WIFI', amostrasWifi: 3, permanenciaMediaEstimadaMs: 60_000
  })), false);
  assert.equal(stayWithoutContinuousStretch(dashboard({
    source: 'BLUETOOTH', amostrasBluetooth: 3, permanenciaMediaEstimadaMs: 60_000
  })), false);

  // Sem amostra nenhuma o "Sem dados" continua sendo a frase certa: nada foi medido.
  assert.equal(stayWithoutContinuousStretch(dashboard({
    source: 'WIFI', amostrasWifi: 0, permanenciaMediaEstimadaMs: 0
  })), false);
  assert.equal(stayWithoutContinuousStretch(dashboard({
    source: 'BLUETOOTH', amostrasBluetooth: 0, permanenciaMediaEstimadaMs: 0
  })), false);
  // A conta da outra fonte nao empresta: cada cartao le a sua propria contagem.
  assert.equal(stayWithoutContinuousStretch(dashboard({
    source: 'WIFI', amostrasWifi: 0, amostrasBluetooth: 4, permanenciaMediaEstimadaMs: 0
  })), false);
  assert.equal(stayWithoutContinuousStretch(dashboard({
    source: 'BLUETOOTH', amostrasWifi: 4, amostrasBluetooth: 0, permanenciaMediaEstimadaMs: 0
  })), false);
  assert.equal(stayWithoutContinuousStretch(null), false);
  assert.equal(stayWithoutContinuousStretch(undefined), false);

  assert.ok(catalog.includes("'duration.noContinuousStretch'"),
    'a frase nova precisa de texto no catalogo');
  assert.notEqual(catalog.match(/'duration\.noContinuousStretch': '([^']*)'/)[1],
    catalog.match(/'duration\.empty': '([^']*)'/)[1],
    'as duas frases nao podem dizer a mesma coisa');
});

test('a motor that stopped measuring is named instead of shown as active', () => {
  const semAmostra = readingIndicator(dashboard({
    readingState: 'BLOQUEADO_ACAO_NECESSARIA',
    readingReason: 'MOTOR_SEM_AMOSTRA',
    bluetoothActive: true
  }));
  assert.equal(semAmostra.active, false);
  assert.equal(semAmostra.badgeKey, 'reading.blocked');
  assert.equal(semAmostra.tone, 'blocked');
  assert.equal(semAmostra.actionKey, 'action.retry');
  assert.equal(semAmostra.guidanceKey, 'reading.guidance.engineStalled');
  const frase = catalog.match(/'reading\.guidance\.engineStalled': '([^']*)'/);
  assert.ok(frase, 'a prova de vida parada precisa de texto no catalogo');
  assert.notEqual(frase[1], catalog.match(/'reading\.guidance\.engine': '([^']*)'/)[1],
    'motor sem confirmacao e motor sem amostra nao podem dizer a mesma coisa');
  // A orientacao so pode apontar para a tecla que existe nesta pilula: "Tentar de novo".
  const tecla = catalog.match(/'action\.retry': '([^']*)'/)[1].toLowerCase();
  assert.ok(frase[1].toLowerCase().includes(tecla),
    'a orientacao precisa nomear o passo que o botao faz');
});

/**
 * Ir para a rede e o unico gesto da tela que liga a escuta do Wi-Fi e para o
 * Bluetooth, entao ele e o unico que pede confirmacao. A confirmacao tem de dizer os
 * tres fatos que a troca muda: o radio que se liga, o que sobra do Bluetooth e quem
 * passa a contar. Um fato sem texto no catalogo e a troca virando promessa vazia.
 */
test('switching to the network asks first and says the three facts', () => {
  assert.equal(wifiSwitchNeedsConfirmation('BLUETOOTH', 'WIFI'), true);
  // Sem painel na mao a confirmacao tambem vale: o seletor mostra Bluetooth e o
  // aparelho pode estar contando pela rede sem a tela saber.
  assert.equal(wifiSwitchNeedsConfirmation(undefined, 'WIFI'), true);
  assert.equal(wifiSwitchNeedsConfirmation('WIFI', 'WIFI'), false);
  assert.equal(wifiSwitchNeedsConfirmation('BLUETOOTH', 'BLUETOOTH'), false);
  // Voltar nao desliga nada que o operador ligou: sai direto, sem painel.
  assert.equal(wifiSwitchNeedsConfirmation('WIFI', 'BLUETOOTH'), false);

  const fatos = {
    radio: catalog.match(/'confirm\.wifiRadio': '([^']*)'/),
    aside: catalog.match(/'confirm\.wifiAside': '([^']*)'/),
    contagem: catalog.match(/'confirm\.wifiCounting': '([^']*)'/)
  };
  for (const [nome, fato] of Object.entries(fatos)) {
    assert.ok(fato, `fato da troca sem texto no catalogo: confirm.wifi${nome}`);
    assert.notEqual(fato[1], '', `fato da troca sem texto: confirm.wifi${nome}`);
  }
  assert.ok(fatos.radio[1].toLowerCase().includes('wi-fi'),
    'a confirmacao tem de dizer que o wi-fi sera ativado');
  assert.ok(fatos.aside[1].toLowerCase().includes('bluetooth'),
    'a confirmacao tem de dizer o que fica guardado a parte do bluetooth');
  assert.ok(fatos.contagem[1].toLowerCase().includes('wi-fi'),
    'a confirmacao tem de dizer quem passa a contar');
});

/**
 * A espera curta da rede e um laco fechado: arma na troca para a rede e na abertura
 * direto nela, confere o painel a cada seis segundos e para sozinha quando a janela
 * entrega o resultado, quando o aparelho bloqueia ou pausa, ou quando o teto de
 * tentativas acaba. A sequencia inteira (espera, rele, para de esperar) e o que este
 * teste percorre, passo a passo.
 */
test('a espera da rede espera, rele e para de esperar sem laco aberto', () => {
  const fotoDaRede = (over = {}) => dashboard({ source: 'WIFI', ...over });

  // Espera: foto da rede sem a janela entregue, com a contagem descendo a cada passo.
  assert.equal(REDE_SETTLE_MS, 6_000);
  assert.ok(REDE_SETTLE_TENTATIVAS >= 1);
  assert.deepEqual(networkSettleStep(fotoDaRede({ readingState: 'ATIVO' }),
    REDE_SETTLE_TENTATIVAS),
  { esperarMs: REDE_SETTLE_MS, restantes: REDE_SETTLE_TENTATIVAS - 1 });
  assert.deepEqual(networkSettleStep(fotoDaRede({ readingState: 'NAO_INICIADO' }), 3),
    { esperarMs: REDE_SETTLE_MS, restantes: 2 });

  // A sequencia inteira sobre a foto que nunca entrega termina no teto, nunca antes.
  const passos = [];
  let restantes = REDE_SETTLE_TENTATIVAS;
  for (;;) {
    const passo = networkSettleStep(fotoDaRede({ readingState: 'ATIVO' }), restantes);
    passos.push(passo);
    if (passo.esperarMs === null) break;
    restantes = passo.restantes;
  }
  assert.equal(passos.length, REDE_SETTLE_TENTATIVAS + 1, 'a espera tem de encerrar no teto');
  assert.ok(passos.slice(0, -1).every((passo) => passo.esperarMs === 6_000),
    'cada conferida ate o teto espera o tempo da janela');
  assert.deepEqual(passos.at(-1), { esperarMs: null, restantes: 0 },
    'o passo depois da ultima conferida para de esperar');

  // Encerramento por entrega: a janela aconteceu, mesmo sem aparelho algum.
  assert.deepEqual(networkSettleStep(fotoDaRede({ readingState: 'ATIVO', wifiListening: true }), 4),
    { esperarMs: null, restantes: 0 });
  // Encerramento por bloqueio e por pausa: sem o operador nao ha janela nova.
  assert.deepEqual(networkSettleStep(fotoDaRede({ readingState: 'BLOQUEADO_ACAO_NECESSARIA' }), 4),
    { esperarMs: null, restantes: 0 });
  assert.deepEqual(networkSettleStep(fotoDaRede({ readingState: 'PAUSADO_PELO_OPERADOR' }), 4),
    { esperarMs: null, restantes: 0 });
  // Ultima conferida permitida e depois dela o silencio, com ou sem foto.
  assert.deepEqual(networkSettleStep(fotoDaRede({ readingState: 'ATIVO' }), 1),
    { esperarMs: REDE_SETTLE_MS, restantes: 0 });
  assert.deepEqual(networkSettleStep(fotoDaRede({ readingState: 'ATIVO' }), 0),
    { esperarMs: null, restantes: 0 });
  // Pacote antigo sem o estado: a espera segue, limitada pelo mesmo teto.
  assert.deepEqual(networkSettleStep(fotoDaRede(), 2), { esperarMs: REDE_SETTLE_MS, restantes: 1 });
  // Fora da rede (padrao Bluetooth ou sem foto) nada e esperado nem armado.
  assert.deepEqual(networkSettleStep(null, 4), { esperarMs: null, restantes: 0 });
  assert.deepEqual(networkSettleStep(dashboard(), 4), { esperarMs: null, restantes: 0 });

  // A fiacao da tela: a troca arma a espera depois da resposta, a abertura direto na
  // rede arma uma vez, e cada passo rele em segundo plano sem tela de carregamento.
  assert.match(pagina, /const \[redeSettle, setRedeSettle\] = useState\(0\)/,
    'a espera precisa de estado, nao de um marco de troca');
  assert.match(pagina, /void pedido\.then\(\(\) => setRedeSettle\(REDE_SETTLE_TENTATIVAS\)\)/,
    'a troca para a rede arma a espera depois que a fonte nova responde');
  assert.match(pagina, /if \(dashboard\.source === 'WIFI'\) setRedeSettle\(REDE_SETTLE_TENTATIVAS\)/,
    'abrir direto na rede arma a mesma espera, uma vez por abertura');
  assert.match(pagina, /const passo = networkSettleStep\(dashboard, redeSettle\)/,
    'a tela precisa consultar a decisao da espera');
  assert.match(pagina, /setRedeSettle\(passo\.restantes\);\s*void refresh\(true\);/,
    'cada conferida rele o painel em segundo plano e conta a tentativa');
  assert.match(pagina, /source=\{dashboard\?\.source \?\? 'BLUETOOTH'\}/,
    'o grafico le a fonte que o aparelho devolveu, nunca o seletor');
  assert.match(pagina, /amostras=\{amostrasDaFonte\}/,
    'o estado vazio do grafico conta as amostras da fonte que esta valendo');
});

/**
 * Grafico vazio nao e um estado so: sem amostra a frase e a de sempre; com amostra
 * gravada e contagem zero, dizer "sem amostras nesta faixa" seria mentira, porque a
 * escuta mediu e nao contou nada. Cada fonte le a sua propria coluna e a sua propria
 * contagem de amostras.
 */
test('an empty chart names which of the two empties it is in', () => {
  const ponto = (over = {}) => ({
    inicio: 0, fim: 1, rotulo: '09h', passagens: 0, visitasNaMedia: 0, saidasInferidas: 0,
    tempoMedioMs: 0, picoBluetooth: 0, picoWifi: 0, permanenciaMediaEstimadaMs: 0, ...over
  });

  assert.equal(chartEmptyReason([], 'BLUETOOTH', 0), 'sem-amostras');
  assert.equal(chartEmptyReason([], 'WIFI', 0), 'sem-amostras');
  assert.equal(chartEmptyReason([ponto()], 'BLUETOOTH', 4), 'sem-contagem');
  assert.equal(chartEmptyReason([ponto()], 'WIFI', 4), 'sem-contagem');

  // Contagem dentro do ponto: ha o que desenhar e nenhuma frase de vazio.
  assert.equal(chartEmptyReason([ponto(), ponto({ passagens: 2 })], 'BLUETOOTH', 4), null);
  assert.equal(chartEmptyReason([ponto(), ponto({ picoWifi: 3 })], 'WIFI', 4), null);

  // A coluna da outra fonte nao desenha o grafico desta.
  assert.equal(chartEmptyReason([ponto({ picoWifi: 3 })], 'BLUETOOTH', 4), 'sem-contagem');
  assert.equal(chartEmptyReason([ponto({ passagens: 2 })], 'WIFI', 4), 'sem-contagem');
  // Sem amostra gravada na fonte a frase volta a ser a de sempre.
  assert.equal(chartEmptyReason([ponto()], 'BLUETOOTH', 0), 'sem-amostras');
  assert.equal(chartEmptyReason([ponto()], 'WIFI', 0), 'sem-amostras');

  const fraseBluetooth = catalog.match(/'chart\.zeroCountBluetooth': '([^']*)'/);
  const fraseWifi = catalog.match(/'chart\.zeroCountWifi': '([^']*)'/);
  assert.ok(fraseBluetooth, 'a frase de grafico vazio do bluetooth precisa de texto no catalogo');
  assert.ok(fraseWifi, 'a frase de grafico vazio da rede precisa de texto no catalogo');
  assert.ok(fraseBluetooth[1].includes('{count}') && fraseWifi[1].includes('{count}'),
    'cada frase precisa mostrar a medida que foi gravada no aparelho');
  assert.notEqual(fraseBluetooth[1], fraseWifi[1],
    'as duas fontes medem coisas diferentes e nao podem dizer a mesma frase');

  // A fonte que nao mediu nada tem frase propria: "sem amostra" nao e "ninguem passou".
  const semAmostraBluetooth = catalog.match(/'report\.noBluetoothSamples': '([^']*)'/);
  const semAmostraWifi = catalog.match(/'report\.noWifiSamples': '([^']*)'/);
  assert.ok(semAmostraBluetooth, 'a frase de fonte sem amostra do bluetooth precisa de texto');
  assert.ok(semAmostraWifi, 'a frase de fonte sem amostra da rede precisa de texto');
  assert.notEqual(semAmostraBluetooth[1], semAmostraWifi[1],
    'as duas fontes nao podem dizer a mesma frase de vazio');

  // A legenda do grafico tambem nomeia a medida, para a coluna nao ser lida como a
  // outra fonte, e nomeia a unidade que o periodo pede (hora no Dia, dia no Semana/Mes).
  const legenda = catalog.match(/'chart\.legenda': '([^']*)'/);
  const medidaBluetooth = catalog.match(/'chart\.medidaBluetooth': '([^']*)'/);
  const medidaWifi = catalog.match(/'chart\.medidaWifi': '([^']*)'/);
  const unidadeHora = catalog.match(/'chart\.unidadeHora': '([^']*)'/);
  const unidadeDia = catalog.match(/'chart\.unidadeDia': '([^']*)'/);
  assert.ok(legenda, 'a legenda do grafico precisa de texto no catalogo');
  assert.ok(medidaBluetooth && medidaWifi && unidadeHora && unidadeDia,
    'a legenda precisa das quatro palavras que ela encaixa');
  assert.ok(legenda[1].includes('{unidade}') && legenda[1].includes('{medida}'),
    'a legenda precisa dizer a unidade da coluna e a medida da altura');
  assert.notEqual(medidaBluetooth[1], medidaWifi[1], 'as duas medidas nao podem dizer a mesma frase');
  assert.notEqual(unidadeHora[1], unidadeDia[1], 'a coluna do Dia nao e a coluna do Mes');
  // A legenda nao repete o artigo, entao a unidade leva o seu: "uma hora" e "um dia".
  // Sem isso a legenda do Semana/Mes compunha "uma dia".
  assert.match(unidadeHora[1], /^(uma|um) /, 'a unidade da hora precisa levar o artigo');
  assert.match(unidadeDia[1], /^(uma|um) /, 'a unidade do dia precisa levar o artigo');
  assert.ok(!legenda[1].includes('uma {unidade}') && !legenda[1].includes('um {unidade}'),
    'a legenda nao pode carregar artigo antes da unidade');
});

/**
 * O zeramento recomeca a contagem da fonte que esta valendo e preserva o que ja foi
 * gravado no aparelho. As duas frases do painel sao a prova em texto dessa promessa,
 * entao cada uma tem de dizer a sua parte: o que sai do zero e o que continua valendo.
 */
test('the reset button asks before restarting the count and says what survives', () => {
  for (const key of ['action.reset', 'confirm.accept', 'confirm.cancel', 'confirm.resetTitle',
    'confirm.resetBody', 'confirm.resetHistory', 'error.reset']) {
    assert.ok(catalog.includes(`'${key}'`), `chave do zeramento sem texto no catalogo: ${key}`);
  }
  const titulo = catalog.match(/'confirm\.resetTitle': '([^']*)'/)[1];
  assert.ok(titulo.includes('{nome}'),
    'D78: o titulo da confirmacao precisa nomear a fonte afetada');
  const corpo = catalog.match(/'confirm\.resetBody': '([^']*)'/)[1].toLowerCase();
  assert.ok(corpo.includes('{nome}'),
    'D78: o corpo da confirmacao repete a fonte que recomeca');
  assert.ok(corpo.includes('a partir de agora'),
    'D77: o painel tem de dizer que o recomeco vale de agora em diante');
  assert.ok(corpo.includes('desfazer'),
    'D77: o painel tem de dizer que a tela nao desfaz o recomeco');
  assert.match(pagina, /const nomeDaFonte = t\(dashboard\?\.source === 'WIFI' \? 'source\.wifi' : 'source\.bluetooth'\)/,
    'o nome da fonte nao sai da fonte que esta valendo');
  assert.match(pagina, /confirm\.resetTitle" values=\{\{ nome: nomeDaFonte \}\}/,
    'o titulo da tela nao recebe o nome da fonte');
  assert.match(pagina, /confirm\.resetBody" values=\{\{ nome: nomeDaFonte \}\}/,
    'o corpo da tela nao recebe o nome da fonte');
  const sobra = catalog.match(/'confirm\.resetHistory': '([^']*)'/)[1].toLowerCase();
  assert.ok(sobra.includes('permanece'),
    'o painel tem de dizer o que continua guardado no aparelho');
  const tecla = catalog.match(/'action\.reset': '([^']*)'/)[1].toLowerCase();
  assert.ok(catalog.match(/'error\.reset': '([^']*)'/)[1].toLowerCase().includes(tecla),
    'a falha precisa apontar para a tecla que tenta de novo');
});

/**
 * A faixa de radio nao pode negar um desligamento sobre o tempo em que o aplicativo
 * esteve fechado: zero minutos sem vigia registrada e ausencia de testemunha, nao uma
 * medida de zero. As seis frases dizem coisas diferentes, e a que afirma a existencia de
 * uma janela desligada continua valendo mesmo com buraco de observacao depois dela.
 */
test('the radio note only denies what the device actually watched', () => {
  const radio = (over = {}) => ({
    futuro: false, desde: 1_000, minutos: 0, observado: true, ...over
  });

  // Recorte inteiro a frente do relogio: nenhuma janela aconteceu ali ainda.
  assert.equal(radioNoteKey(radio({ futuro: true, desde: 0 })), 'chart.radio.todoFuturo');
  // Sem historia o zero e ignorancia do aparelho, e nao resultado medido.
  assert.equal(radioNoteKey(radio({ desde: 0 })), 'chart.radio.semHistorico');
  // Minutos contados sao prova de existencia: a marca so sai quando ha coluna.
  assert.equal(radioNoteKey(radio({ minutos: 12 }), true), 'chart.radio.desligado');
  assert.equal(radioNoteKey(radio({ minutos: 12 }), false), 'chart.radio.desligadoSemMarca');
  assert.equal(radioNoteKey(radio({ minutos: 12, observado: false }), true), 'chart.radio.desligado',
    'a janela ja vista nao deixa de existir porque a vigia parou depois');
  // Zero minutos com a vigia de olhos abertos desde o inicio e o unico caso da negativa.
  assert.equal(radioNoteKey(radio()), 'chart.radio.nunca');
  // Zero minutos sem observacao continua nao e medida: e falta de testemunha.
  assert.equal(radioNoteKey(radio({ observado: false })), 'chart.radio.semObservacao');
  // Pacote velho sem o campo: a tela nao jura o que nao viu, cai na frase honesta.
  assert.equal(radioNoteKey({ futuro: false, desde: 1_000, minutos: 0 }), 'chart.radio.semObservacao');

  const chaves = ['chart.radio.todoFuturo', 'chart.radio.semHistorico', 'chart.radio.semObservacao',
    'chart.radio.nunca', 'chart.radio.desligado', 'chart.radio.desligadoSemMarca'];
  const frases = {};
  // O arquivo pode vir com final de linha de Windows: a busca do fim da entrada e por linha.
  const textoDoCatalogo = catalog.replace(/\r\n/g, '\n');
  for (const key of chaves) {
    const inicio = textoDoCatalogo.indexOf(`'${key}':`);
    assert.ok(inicio >= 0, `frase da faixa de radio sem texto no catalogo: ${key}`);
    const entrada = textoDoCatalogo.slice(inicio, textoDoCatalogo.indexOf(',\n', inicio) + 1);
    // A frase pode ser escrita em pedacos concatenados: a prova e sobre o texto inteiro.
    const texto = [...entrada.matchAll(/'([^']*)'/g)].slice(1).map((pedaco) => pedaco[1]).join('');
    assert.notEqual(texto, '', `frase da faixa de radio vazia: ${key}`);
    frases[key] = texto;
  }
  assert.equal(new Set(Object.values(frases)).size, chaves.length,
    'as seis frases dizem coisas diferentes e nao podem repetir texto');

  // A frase nova nega a capacidade de responder, nunca o que o radio fez. A comparacao
  // remove o acento para que o arquivo de prova continue ASCII por byte: a prova e sobre a
  // palavra dita, nao sobre o byte em que ela foi escrita.
  const despido = (frase) => frase.toLowerCase().normalize('NFD').replace(/\p{M}/gu, '');
  const semObservacao = despido(frases['chart.radio.semObservacao']);
  assert.ok(!semObservacao.includes('nao ficou desligado'),
    'sem observacao nao pode afirmar que o bluetooth nao desligou');
  assert.ok(!semObservacao.includes('ficou ligado'),
    'sem observacao nao pode afirmar que o bluetooth ficou ligado');
  assert.ok(/nao acompanhou|nao tem como/.test(semObservacao),
    'a frase precisa nomear a ausencia de observacao');
  assert.ok(semObservacao.includes('bluetooth'),
    'a frase precisa dizer de quem ela nao pode falar');
  assert.ok(despido(frases['chart.radio.nunca']).includes('nao ficou desligado'),
    'a negativa continua sendo a frase do periodo acompanhado de ponta a ponta');
});

test('every key the interface can emit exists in the catalog', async () => {
  const states = ['NAO_INICIADO', 'ATIVO', 'PAUSADO_PELO_OPERADOR', 'BLOQUEADO_ACAO_NECESSARIA'];
  const reasons = ['NENHUM', 'PERMISSAO_FALTANDO', 'BLUETOOTH_DESLIGADO', 'AGUARDANDO_ANDROID',
    'MOTOR_SEM_CONFIRMACAO', 'MOTOR_SEM_AMOSTRA', 'RADIO_WIFI_DESLIGADO', 'SEM_CONEXAO_WIFI',
    'RELOGIO_DO_TURNO_PARADO', 'ESCUTA_RECUSADA'];
  const emitted = new Set(['reading.waiting']);
  const falha = readingIndicator(null, true);
  emitted.add(falha.badgeKey);
  emitted.add(falha.actionKey);
  emitted.add(falha.guidanceKey);
  for (const state of states) {
    for (const reason of reasons) {
      for (const src of ['BLUETOOTH', 'WIFI']) {
        const reading = readingIndicator(dashboard({
          source: src, readingState: state, readingReason: reason
        }));
        emitted.add(reading.badgeKey);
        emitted.add(reading.actionKey);
        if (reading.guidanceKey) emitted.add(reading.guidanceKey);
      }
    }
  }
  assert.ok(emitted.size >= 15, `a tela emite poucas chaves: ${emitted.size}`);
  for (const key of emitted) {
    assert.ok(catalog.includes(`'${key}'`), `chave sem texto no catalogo: ${key}`);
  }
});
