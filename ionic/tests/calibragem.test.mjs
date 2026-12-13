// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import assert from 'node:assert/strict';
import { after, test } from 'node:test';
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import ts from 'typescript';

// A organizacao da tela de calibragem mora em src/services/calibragemState.ts, que o App.tsx usa.
// Ela e transpilada aqui (e nao duplicada) para que o teste prove o mesmo codigo que sobe para o
// aparelho, sem navegador e sem Android.
const directory = await mkdtemp(join(tmpdir(), 'eco-calibragem-'));
after(() => rm(directory, { recursive: true, force: true }));
await writeFile(join(directory, 'package.json'), '{"type":"module"}');
const fonte = await readFile(new URL('../src/services/calibragemState.ts', import.meta.url), 'utf8');
const { outputText } = ts.transpileModule(fonte, {
  fileName: 'calibragemState.ts',
  compilerOptions: { target: ts.ScriptTarget.ES2015, module: ts.ModuleKind.ESNext }
});
await writeFile(join(directory, 'calibragemState.js'), outputText);
const {
  blocosDaCalibragem,
  estaAlterado,
  mudancasParaGravar,
  padraoDaLinha,
  painelPronto,
  temAlteracao,
  textoNaCaixa,
  tipoDeCampo
} = await import(pathToFileURL(join(directory, 'calibragemState.js')));

const catalogo = await readFile(new URL('../src/i18n/pt-BR.ts', import.meta.url), 'utf8');
const pagina = await readFile(new URL('../src/App.tsx', import.meta.url), 'utf8');

const linha = (over = {}) => ({
  chave: 'janela_sem_sinal_bluetooth_ms',
  nome: 'janela sem sinal do Bluetooth',
  bloco: 'ble',
  unidade: 'ms',
  minimo: 30000,
  maximo: 600000,
  padrao: 90000,
  valor: 90000,
  ajustada: false,
  igualAoPadrao: true,
  ligado: false,
  motivo: 'padrao da casa em janela sem sinal do Bluetooth: 90000 ms',
  ...over
});

const asNove = [
  linha(),
  linha({ chave: 'amostragem_bluetooth_ms', nome: 'cadencia de amostragem do Bluetooth', minimo: 5000, maximo: 120000, padrao: 30000, valor: 30000 }),
  linha({ chave: 'janela_sem_sinal_rede_ms', nome: 'janela sem sinal da rede', bloco: 'wifi', padrao: 90000, valor: 90000 }),
  linha({ chave: 'varredura_wifi_ms', nome: 'janela de varredura do Wi-Fi', bloco: 'wifi', minimo: 2000, maximo: 60000, padrao: 5000, valor: 5000 }),
  linha({ chave: 'intervalo_descoberta_ms', nome: 'intervalo de rearme da descoberta', bloco: 'classico', minimo: 5000, maximo: 300000, padrao: 15000, valor: 15000 }),
  linha({
    chave: 'descoberta_classica_ligada',
    nome: 'descoberta classica',
    bloco: 'classico',
    unidade: 'ligado ou desligado',
    minimo: 0,
    maximo: 1,
    padrao: 1,
    valor: 1,
    ligado: true
  }),
  linha({ chave: 'tom_frequencia_hz', nome: 'frequencia do tom', bloco: 'audio', unidade: 'hz', minimo: 100, maximo: 4000, padrao: 440, valor: 440 }),
  linha({ chave: 'tom_duracao_ms', nome: 'duracao do toque', bloco: 'audio', minimo: 50, maximo: 3000, padrao: 300, valor: 300 }),
  linha({ chave: 'tom_nivel', nome: 'altura do som', bloco: 'audio', unidade: 'por cento', minimo: 0, maximo: 100, padrao: 60, valor: 60 })
];

// As nove linhas reais, lidas das duas fontes Java na hora do teste: se o dominio ganhar uma
// chave, mudar um bloco ou perder uma linha, o caso abaixo acusa antes de o painel abrir outra
// tela. O dominio nao e copiado para o teste -- e lido dele, como o pedaco de contrato que e.
const fonteRadios = await readFile(
  new URL('../../android/src/main/java/br/com/caracore/eco/dominio/CalibragemDosRadios.java', import.meta.url),
  'utf8'
);
const fonteTom = await readFile(
  new URL('../../android/src/main/java/br/com/caracore/eco/dominio/PerfilDeSinalUsb.java', import.meta.url),
  'utf8'
);

const numero = (texto) => Number(texto.replace(/_/g, ''));
const radiosReais = [...fonteRadios.matchAll(
  /\("([a-z_]+)",\s*(\d[\d_]*)L,\s*(\d[\d_]*)L,\s*(\d[\d_]*)L,\s*(true|false),\s*"([^"]+)",\s*"([a-z]+)"\)/g
)].map((achado) => ({
  chave: achado[1],
  nome: achado[6],
  bloco: achado[7],
  unidade: achado[5] === 'true' ? 'ligado ou desligado' : 'ms',
  minimo: numero(achado[2]),
  maximo: numero(achado[3]),
  padrao: numero(achado[4]),
  ligado: achado[5] === 'true'
}));

const nomeDaConstante = { FREQUENCIA: 'FREQUENCIA_HZ', DURACAO: 'DURACAO_MS', NIVEL: 'NIVEL' };
const constantesDoTom = Object.fromEntries([...fonteTom.matchAll(
  /(?:public|private) static final (?:int|long) (PISO|TETO|PADRAO)_([A-Z_]+) = (\d[\d_]*)L?;/g
)].map((achado) => [`${achado[1]}_${achado[2]}`, numero(achado[3])]));
const blocoDoTom = fonteTom.match(/public String bloco\(\) \{\s*return "([a-z]+)";/)[1];
const tomReais = [...fonteTom.matchAll(
  /(FREQUENCIA|DURACAO|NIVEL)\(CHAVE_\w+,\s*"([^"]+)",\s*"([^"]+)"/g
)].map((achado) => ({
  chave: fonteTom.match(new RegExp(`CHAVE_${achado[1]} = "([^"]+)"`))[1],
  nome: achado[2],
  unidade: achado[3],
  bloco: blocoDoTom,
  minimo: constantesDoTom[`PISO_${nomeDaConstante[achado[1]]}`],
  maximo: constantesDoTom[`TETO_${nomeDaConstante[achado[1]]}`],
  padrao: constantesDoTom[`PADRAO_${nomeDaConstante[achado[1]]}`],
  ligado: false
}));
const linhasReais = [...radiosReais, ...tomReais].map((real) => linha({ ...real, valor: real.padrao }));

test('os quatro blocos aparecem na ordem da pagina, cada um com as suas alavancas', () => {
  const blocos = blocosDaCalibragem(asNove);
  assert.deepEqual(blocos.map((bloco) => bloco.chave), ['ble', 'wifi', 'classico', 'audio']);
  assert.deepEqual(blocos.map((bloco) => bloco.linhas.length), [2, 2, 2, 3]);
  for (const bloco of blocos) {
    assert.ok(bloco.tituloKey, `o bloco ${bloco.chave} precisa de titulo no catalogo`);
    assert.ok(bloco.dicaKey, `o bloco ${bloco.chave} precisa de uma frase de balcao`);
    assert.match(catalogo, new RegExp(`'${bloco.tituloKey}':`), bloco.tituloKey);
    assert.match(catalogo, new RegExp(`'${bloco.dicaKey}':`), bloco.dicaKey);
  }
});

test('as nove linhas reais do dominio caem nos quatro blocos com rotulo', () => {
  assert.equal(radiosReais.length, 6, 'a fonte dos radios deixou de entregar seis alavancas');
  assert.equal(tomReais.length, 3, 'a fonte do tom deixou de entregar tres ajustes');
  assert.deepEqual(linhasReais.map((uma) => uma.chave), [
    'janela_sem_sinal_bluetooth_ms', 'amostragem_bluetooth_ms',
    'janela_sem_sinal_rede_ms', 'varredura_wifi_ms',
    'intervalo_descoberta_ms', 'descoberta_classica_ligada',
    'tom_frequencia_hz', 'tom_duracao_ms', 'tom_nivel'
  ], 'a ordem do aparelho mudou sem a tela saber');
  const blocos = blocosDaCalibragem(linhasReais);
  assert.deepEqual(blocos.map((bloco) => bloco.chave), ['ble', 'wifi', 'classico', 'audio']);
  assert.deepEqual(blocos.map((bloco) => bloco.linhas.length), [2, 2, 2, 3]);
  for (const bloco of blocos) {
    assert.ok(bloco.tituloKey, `o bloco real ${bloco.chave} ficou sem titulo`);
    assert.ok(bloco.dicaKey, `o bloco real ${bloco.chave} ficou sem dica`);
    assert.match(catalogo, new RegExp(`'${bloco.tituloKey}':`), bloco.tituloKey);
    assert.match(catalogo, new RegExp(`'${bloco.dicaKey}':`), bloco.dicaKey);
  }
  assert.deepEqual(blocos.flatMap((bloco) => bloco.linhas.map((uma) => uma.chave)),
    linhasReais.map((uma) => uma.chave), 'agrupar nao pode reordenar nem perder linha');
});

test('um bloco desconhecido chamado usb vai para o fim sem rotulo inventado', () => {
  const comUsb = [
    linha({ chave: 'usb_faixa_hz', nome: 'faixa do usb', bloco: 'usb', minimo: 1, maximo: 20, padrao: 10, valor: 10 }),
    ...linhasReais
  ];
  const blocos = blocosDaCalibragem(comUsb);
  assert.deepEqual(blocos.map((bloco) => bloco.chave), ['ble', 'wifi', 'classico', 'audio', 'usb'],
    'bloco novo entra depois dos conhecidos, mesmo tendo chegado antes deles');
  const usb = blocos[4];
  assert.equal(usb.tituloKey, null, 'a tela nao pode inventar titulo para bloco que nao conhece');
  assert.equal(usb.dicaKey, null);
  assert.deepEqual(usb.linhas.map((uma) => uma.chave), ['usb_faixa_hz']);
  assert.equal(blocos.reduce((total, bloco) => total + bloco.linhas.length, 0), 10,
    'a linha de bloco desconhecido nao pode sumir');
});

test('a ordem do aparelho nao muda a ordem da tela', () => {
  const embaralhadas = [asNove[6], asNove[2], asNove[0], asNove[5], asNove[3], asNove[7], asNove[1], asNove[4], asNove[8]];
  assert.deepEqual(blocosDaCalibragem(embaralhadas).map((bloco) => bloco.chave),
    ['ble', 'wifi', 'classico', 'audio']);
});

test('um bloco novo que esta tela ainda nao conhece aparece no fim em vez de sumir', () => {
  const blocos = blocosDaCalibragem([...asNove, linha({ chave: 'janela_nova_ms', bloco: 'ufc', nome: 'janela nova' })]);
  const ultimo = blocos[blocos.length - 1];
  assert.equal(blocos.length, 5);
  assert.equal(ultimo.chave, 'ufc');
  assert.equal(ultimo.tituloKey, null, 'a tela nao pode inventar titulo para o que nao conhece');
  assert.equal(ultimo.dicaKey, null);
  assert.deepEqual(ultimo.linhas.map((uma) => uma.chave), ['janela_nova_ms']);
  assert.equal(blocosDaCalibragem(undefined).length, 0);
});

test('a caixa mostra o numero do disco ate a loja tocar', () => {
  assert.equal(textoNaCaixa(asNove[0], {}), '90000');
  assert.equal(textoNaCaixa(asNove[0], { janela_sem_sinal_bluetooth_ms: '120000' }), '120000');
  assert.equal(estaAlterado(asNove[0], {}), false);
  assert.equal(estaAlterado(asNove[0], { janela_sem_sinal_bluetooth_ms: '90000' }), false,
    'reabrir o mesmo numero nao e um ajuste da loja');
  assert.equal(estaAlterado(asNove[0], { janela_sem_sinal_bluetooth_ms: ' 90000 ' }), false,
    'espaco de mais nao cria um ajuste');
  assert.equal(estaAlterado(asNove[0], { janela_sem_sinal_bluetooth_ms: '' }), true,
    'apagar a caixa e uma intencao que precisa chegar ao aparelho como recusa');
  assert.equal(temAlteracao(asNove, {}), false);
  assert.equal(temAlteracao(asNove, { varredura_wifi_ms: '4000' }), true);
});

test('so o que foi tocado vai para o aparelho', () => {
  const pedidos = mudancasParaGravar(asNove, { varredura_wifi_ms: ' 4000 ', tom_nivel: '20' });
  assert.deepEqual(Object.keys(pedidos).sort(), ['tom_nivel', 'varredura_wifi_ms'],
    'mandar as nove reescreveria o padrao da casa em quem nunca calibrou');
  assert.equal(pedidos.varredura_wifi_ms, '4000');
  assert.deepEqual(mudancasParaGravar(asNove, {}), {});
});

test('voltar ao padrão devolve o número que o aparelho chamou de padrão', () => {
  const ajustada = linha({ valor: 120000, ajustada: true, igualAoPadrao: false });
  assert.equal(padraoDaLinha(ajustada), '90000');
  assert.equal(estaAlterado(ajustada, { [ajustada.chave]: padraoDaLinha(ajustada) }), true,
    'a volta ao padrao e uma mudanca: ela tem de ser gravada, nao só apagada da caixa');
});

test('liga/desliga e botao, o resto e caixa de numero', () => {
  assert.equal(tipoDeCampo(asNove[5]), 'botao');
  for (const chave of ['janela_sem_sinal_bluetooth_ms', 'tom_frequencia_hz', 'tom_nivel']) {
    const uma = asNove.find((candidata) => candidata.chave === chave);
    assert.equal(tipoDeCampo(uma), 'numero', `${chave} nao e um liga/desliga`);
  }
});

test('a tela so tem o que mostrar quando o aparelho manda as linhas', () => {
  assert.equal(painelPronto(null), false);
  assert.equal(painelPronto({ calibragem: [] }), false);
  assert.equal(painelPronto({}), false, 'um APK mais velho devolve o painel sem a lista');
  assert.equal(painelPronto({ calibragem: [linha()] }), true);
});

test('a frase honesta do alcance fica na tela', () => {
  // Sem esta linha, gravar nove numeros pareceria ter mudado a contagem de hoje.
  assert.match(catalogo, /'calibragem\.intro': '[^']*ainda[\s\S]{0,220}?n[ãa]o muda a contagem de hoje/i);
  assert.match(pagina, /calibragem\.intro/);
  assert.match(catalogo, /'calibragem\.semRssi':/);
  assert.match(pagina, /calibragem\.semRssi/);
});

test('a tela nao simula leitura de forca de sinal', () => {
  // Unica mencao permitida: a frase que diz que a forca do sinal nao e ajustavel aqui. Um
  // controle de RSSI na tela seria a loja mudando o que o aparelho nem olha ainda.
  const vizinhancas = [...pagina.matchAll(/.{0,26}rssi.{0,10}/gi)]
    .map((achado) => achado[0])
    .filter((linha) => !linha.includes('calibragem.semRssi'));
  assert.deepEqual(vizinhancas, [], 'a pagina oferece RSSI como se ele governasse a leitura');
  assert.equal(/rssi/i.test(fonte), false);
});

test('o valor padrao fica em selo proprio e a tecla devolve ele por extenso', () => {
  // O selo existe para a loja ver o numero original sem precisar restaurar para descobrir: a
  // frase carrega o valor (com unidade) e a tecla ao lado devolve exatamente esse numero.
  assert.match(pagina, /className="calib-default"/);
  assert.match(pagina, /calibragem\.padraoValor/);
  assert.match(catalogo, /'calibragem\.padraoValor': 'Padrão: \{valor\}'/);
  assert.match(pagina, /values=\{\{ valor: valorPadrao \}\}/);
  assert.match(pagina, /const valorPadrao = botao[\s\S]{0,220}calibragem\.ligado/,
    'o padrao do liga/desliga e dito por palavra, nao por 1 e 0');
});

test('a tela nao escreve faixa nenhuma: o chao e o teto vem do aparelho', () => {
  assert.match(pagina, /min=\{linha\.minimo\}[\s\S]{0,40}max=\{linha\.maximo\}/);
  assert.equal(/min=\{\d+\}|max=\{\d+\}/.test(pagina), false,
    'um limite reescado na interface deixa de ser o limite que o radio aguenta');
  assert.equal(/tipo="range"/.test(pagina), false, 'slider escrito na tela nao mostra a faixa antes do toque');
});

test('a calibragem e a segunda tela: abre do menu e nao toca a primeira dobra', () => {
  const controles = pagina.indexOf('id="settings-title"');
  const menu = pagina.indexOf('id="app-menu"');
  const gatilho = pagina.indexOf('calibragem.open');
  const tela = pagina.indexOf('calibragem-panel');
  assert.ok(controles > 0 && menu > 0 && gatilho > menu,
    'o acesso precisa morar no menu sanduiche');
  assert.ok(tela > controles, 'a tela vem depois do card, nao acima do grafico');
  assert.match(pagina, /\{calibragemAberta && \(/, 'a tela so existe quando a loja abre');
  assert.match(pagina, /disabled=\{!nativeAvailable \|\| calibragemAberta\}/);
});

test('a recusa do aparelho chega inteira e o lote inteiro e mostrado como nao gravado', () => {
  assert.match(pagina, /resultado\.calibragemRecusas \?\? \[\]/);
  assert.match(pagina, /calibragemRecusas\.map/);
  assert.match(catalogo, /'calibragem\.refused': '[^']*Nada deste lote foi gravado/i);
  assert.match(pagina, /if \(recusas\.length === 0\) setCalibragemEdits\(\{\}\)/,
    'recusado, o que a loja digitou fica na caixa para ser corrigido');
});

test('toda classe da tela tem folha: nada chega nu na loja', async () => {
  const css = await readFile(new URL('../src/theme/layout.css', import.meta.url), 'utf8');
  const classes = new Set([...pagina.matchAll(/className="([^"]*calib[^"]*)"/g)]
    .flatMap((achado) => achado[1].split(/\s+/))
    .filter((nome) => nome.startsWith('calib')));
  assert.ok(classes.size >= 8, `a tela perdeu as suas classes: ${classes.size}`);
  for (const nome of classes) {
    assert.ok(css.includes(`.${nome}`), `${nome} sem regra na folha`);
  }
  // 48px e o alvo de polegar da casa: a caixa, o botao e a tecla de voltar ao padrao obedecem.
  // A regra base, nao o estado -- por isso o seletor e casado com a chave aberta logo depois.
  for (const nome of ['.calib-number', '.calib-choice', '.calib-back']) {
    const regra = css.match(new RegExp(`(^|[\\s,])${nome.replace('.', '\\.')}\\s*\\{([^}]*)\\}`));
    assert.ok(regra, `${nome} sem regra propria na folha`);
    assert.match(regra[2], /--eco-touch-target/, `${nome} sem alvo de toque`);
  }
});

test('a tela de calibragem sobe para o aparelho no pacote de producao', async () => {
  // Literais sobrevivem ao minificador: eles provam que a tela que a loja abre e a que foi
  // escrita, e nao codigo morto que o empacotador cortaria por ninguem usar.
  const { build } = await import('vite');
  const result = await build({
    root: fileURLToPath(new URL('../', import.meta.url)),
    logLevel: 'silent',
    build: { write: false }
  });
  const code = result.output.filter((saida) => saida.type === 'chunk')
    .map((chunk) => chunk.code)
    .join('');
  for (const literal of ['calibragem-panel', 'calib-row', 'calib-badge', 'calib-default',
    'calib-refusals', 'calibragem.semRssi', 'calibragem.comecaLigado', 'calibragem.pendente',
    'calibragem.padraoValor']) {
    assert.ok(code.includes(literal), `${literal} ficou fora do pacote`);
  }
});

test('cada chave que a tela pede existe no catalogo', () => {
  // A pagina pede id="calibragem.x" no LocalizedLabel e t('calibragem.x') na frase parametrizada:
  // as duas formas contam, porque uma chave escrita so em um dos caminhos tambem quebra a tela.
  const usadas = [...pagina.matchAll(/["'](calibragem\.[A-Za-z.]+)["']/g)].map((achado) => achado[1]);
  assert.ok(usadas.length >= 12, `a tela perdeu as suas frases: ${usadas.length}`);
  const novas = new Set(usadas);
  assert.ok(novas.size >= 12, `a tela repete menos frases do que mostra: ${novas.size}`);
  for (const chave of novas) {
    assert.match(catalogo, new RegExp(`'${chave.replace(/\./g, '\\.')}':`), `${chave} sem texto`);
  }
  assert.ok(usadas.includes('calibragem.save') && usadas.includes('calibragem.padrao'),
    'gravar e voltar ao padrão precisam de tecla');
  assert.match(catalogo, /'error\.calibrationWrite':/, 'a falha de escrita precisa de frase');
  assert.match(pagina, /CALIBRATION_WRITE_FAILED: 'error\.calibrationWrite'/);
});
