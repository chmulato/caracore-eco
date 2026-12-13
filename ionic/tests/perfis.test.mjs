// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import assert from 'node:assert/strict';
import { after, test } from 'node:test';
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import ts from 'typescript';

// A organizacao da folha de perfil mora em src/services/perfisState.ts, que o App.tsx usa, e ela
// reusa a régua de "o que foi tocado" da calibragem. Os dois sao transpilados aqui (e nao
// duplicados) para que o teste prove o mesmo codigo que sobe para o aparelho, sem navegador.
const directory = await mkdtemp(join(tmpdir(), 'eco-perfis-'));
after(() => rm(directory, { recursive: true, force: true }));
await writeFile(join(directory, 'package.json'), '{"type":"module"}');
for (const nome of ['calibragemState', 'perfisState']) {
  const fonteTs = await readFile(new URL(`../src/services/${nome}.ts`, import.meta.url), 'utf8');
  const { outputText } = ts.transpileModule(fonteTs, {
    fileName: `${nome}.ts`,
    compilerOptions: { target: ts.ScriptTarget.ES2015, module: ts.ModuleKind.ESNext }
  });
  // O transpilador nao escreve extensao, e o Node de modulo exige: sem isto o teste importaria uma
  // folha que nao existe em vez do codigo que subiu para a prova.
  await writeFile(join(directory, `${nome}.js`),
    outputText.replace(/from ['"]\.\/calibragemState['"]/g, "from './calibragemState.js'"));
}
const { temAlteracao } = await import(pathToFileURL(join(directory, 'calibragemState.js')));
const {
  fonteTemAjuste,
  mudancasDoPerfil,
  perfilDaTela,
  perfisNaTela,
  sondagemSuperada,
  sondagemUsavel,
  temAlteracaoNoPerfil
} = await import(pathToFileURL(join(directory, 'perfisState.js')));

const catalogo = await readFile(new URL('../src/i18n/pt-BR.ts', import.meta.url), 'utf8');
const pagina = await readFile(new URL('../src/App.tsx', import.meta.url), 'utf8');
const servico = await readFile(new URL('../src/services/ecoCoverage.ts', import.meta.url), 'utf8');

const linha = (over = {}) => ({
  chave: 'perfil_zona_nova_raio_cm',
  nome: 'raio para contar zona nova',
  bloco: 'ble',
  unidade: 'cm',
  minimo: 50,
  maximo: 900,
  padrao: 180,
  valor: 180,
  ajustada: false,
  igualAoPadrao: true,
  ligado: false,
  motivo: 'padrao da casa em raio para contar zona nova: 180 cm',
  ...over
});

const foto = (over = {}) => ({
  guardada: true,
  aplicavel: true,
  instanteMs: 1_700_000_000_000,
  confiabilidade: '0,82',
  pedidos: { perfil_zona_nova_raio_cm: '150' },
  ...over
});

// As chaves de perfil carregam a fonte no nome (PerfilDeCalibragem.chaveDeDisco), entao uma aba
// nunca empresta numero para a outra.
const fonte = (chave, over = {}) => ({
  fonte: chave,
  nome: { ble: 'Bluetooth', wifi: 'Wi-Fi', classico: 'Bluetooth clasico', usb: 'Cabo USB-C' }[chave] || chave,
  medeForcaDeSinal: chave !== 'usb',
  linhas: [linha({ chave: `${chave}_raio_cm` }), linha({ chave: `${chave}_silencio_ms`, unidade: 'ms', padrao: 4_000, valor: 4_000 })],
  avisos: [],
  sondagem: foto(),
  ...over
});

const asQuatro = [fonte('ble'), fonte('wifi'), fonte('classico'), fonte('usb')];

test('as fontes aparecem na ordem do aparelho e nenhuma se perde', () => {
  assert.deepEqual(perfisNaTela(asQuatro).map((perfil) => perfil.fonte), ['ble', 'wifi', 'classico', 'usb']);
  assert.deepEqual(perfisNaTela([]), []);
  // Um APK mais velho devolve o painel sem `perfis`: a tela diz isso, ela nao enumera quatro.
  assert.deepEqual(perfisNaTela(undefined), []);
  assert.equal(perfisNaTela({}).length, 0, 'o payload do aparelho nao e confiavel como lista');
  const nova = [...asQuatro, fonte('bluetooth_le_audio', { nome: 'Audio novo' })];
  assert.deepEqual(perfisNaTela(nova).map((perfil) => perfil.fonte).slice(-1)[0], 'bluetooth_le_audio',
    'fonte nova nao pode sumir porque a interface a enumera mal');
});

test('a aba aberta e sempre uma fonte que o disco ainda tem', () => {
  assert.equal(perfilDaTela(asQuatro, 'usb').fonte, 'usb');
  assert.equal(perfilDaTela(asQuatro, '').fonte, 'ble', 'nenhuma aba escolhida abre a primeira');
  assert.equal(perfilDaTela(asQuatro, 'sumiu').fonte, 'ble',
    'fonte que saiu do painel cai na primeira em vez de abrir uma aba vazia');
  assert.equal(perfilDaTela([], 'ble'), undefined);
});

test('o lote de escrita so leva o que a loja tocou nesta fonte', () => {
  const edits = { wifi_raio_cm: '240', ble_raio_cm: '150' };
  assert.deepEqual(Object.keys(mudancasDoPerfil(asQuatro, 'wifi', edits)), ['wifi_raio_cm'],
    'o numero digitado em Bluetooth nao desce na porta do Wi-Fi');
  assert.equal(mudancasDoPerfil(asQuatro, 'wifi', edits).wifi_raio_cm, '240');
  assert.deepEqual(mudancasDoPerfil(asQuatro, 'ble', { ble_raio_cm: ' 150 ' }), { ble_raio_cm: '150' });
  assert.deepEqual(mudancasDoPerfil(asQuatro, 'ble', { ble_raio_cm: '180' }), {},
    'reabrir o numero do disco nao e um ajuste da loja');
  assert.deepEqual(mudancasDoPerfil(asQuatro, 'ble', { chave_inventada: '1' }), {},
    'chave que o aparelho nao mandou nao tem porta');
  assert.deepEqual(mudancasDoPerfil(asQuatro, 'sumiu', edits), {},
    'fonte que nao esta no painel nao recebe pedido nenhum');
});

test('o restaurar da fonte so acende quando ha ajuste gravado para apagar', () => {
  assert.equal(fonteTemAjuste(asQuatro[0]), false,
    'fonte recem-saida de fabrica nao tem o que restaurar');
  assert.equal(fonteTemAjuste(undefined), false);
  assert.equal(fonteTemAjuste(fonte('ble', {
    linhas: [linha({ chave: 'ble_raio_cm', ajustada: true, valor: 240, igualAoPadrao: false })]
  })), true);
  assert.equal(fonteTemAjuste(fonte('ble', {
    linhas: [linha({ chave: 'ble_raio_cm', ajustada: true, valor: 180, igualAoPadrao: true })]
  })), true,
    'chave gravada pela loja continua sendo ajuste a apagar, mesmo com o numero do padrao');
  assert.match(pagina, /disabled=\{loading \|\| !nativeAvailable \|\| !ajusteNaFonte\}/,
    'a tecla ficaria viva numa fonte que nunca foi ajustada');
});

test('as teclas da aba obedecem a esta aba, nao ao lote inteiro', () => {
  assert.equal(temAlteracaoNoPerfil(asQuatro, 'wifi', { ble_raio_cm: '150' }), false,
    'gravar na aba do Wi-Fi estaria apagado se um numero do Bluetooth contasse aqui');
  assert.equal(temAlteracaoNoPerfil(asQuatro, 'wifi', { wifi_raio_cm: '240' }), true);
  assert.equal(temAlteracaoNoPerfil(asQuatro, 'usb', {}), false);
  // A mesma régua da calibragem, compartilhada e nao copiada: o que uma folha chama de "mudou" vale
  // na outra, senão a tecla de gravar obedeceria a duas contas diferentes.
  const soOMesmoNumero = { ble_raio_cm: '180' };
  assert.equal(temAlteracao(asQuatro[0].linhas, soOMesmoNumero),
    temAlteracaoNoPerfil(asQuatro, 'ble', soOMesmoNumero),
    'reabrir o numero do disco nao acende gravar numa folha nem apaga na outra');
});

test('a folha promete o cabo ao leitor do cabo e guarda o resto sem mexer na contagem', () => {
  assert.match(catalogo,
    /'perfil\.intro':[\s\S]{0,260}?leitor do cabo[\s\S]{0,200}?guardado no aparelho[\s\S]{0,120}?não muda a contagem de hoje/,
    'a promessa por fonte precisa separar o cabo das leituras sem leitor ativo');
  assert.match(catalogo, /'perfil\.scope':[\s\S]{0,140}?não reescreve visitas já contadas/,
    'a folha precisa dizer que nada aqui reescreve o que ja foi contado');
  assert.match(pagina, /<LocalizedLabel id="perfil\.intro" \/>/);
  assert.match(pagina, /<LocalizedLabel id="perfil\.scope" \/>/);
});

test('a foto da sondagem tem tres estados e a tela nao os troca', () => {
  assert.equal(sondagemUsavel(foto()), true);
  assert.equal(sondagemSuperada(foto()), false);
  assert.equal(sondagemUsavel(foto({ aplicavel: false })), false,
    'vizinho mudou depois da sonda: o usar nao tem o que usar');
  assert.equal(sondagemSuperada(foto({ aplicavel: false })), true);
  assert.equal(sondagemUsavel(foto({ guardada: false })), false);
  assert.equal(sondagemSuperada(foto({ guardada: false })), false,
    'sem foto nao ha "sondagem superada" a dizer: a folha fica quieta');
  assert.equal(sondagemUsavel(undefined), false);
  assert.equal(sondagemSuperada(undefined), false);
});

test('as cinco portas da ponte tem chamada na pagina', () => {
  // O pacote web so esta conectado quando cada metodo do aparelho e invocado de um gesto da tela.
  for (const nome of ['saveProfiles', 'resetProfileSource', 'applySurveySuggestion', 'discardSurvey', 'testUsbBridge']) {
    assert.match(pagina, new RegExp(`^\\s*${nome},?$`, 'm'), `${nome} nao importa`);
    assert.match(pagina, new RegExp(`await ${nome}\\(`), `${nome} nao chega ao aparelho`);
  }
  for (const par of [
    ['setPerfis', 'saveProfiles'],
    ['resetPerfil', 'resetProfileSource'],
    ['aplicarSugestao', 'applySurveySuggestion'],
    ['descartarSondagem', 'discardSurvey'],
    ['testarPonteUsb', 'testUsbBridge']
  ]) {
    assert.match(servico, new RegExp(`EcoCoverage\\.${par[0]}\\(`), `${par[0]} sem chamada na ponte`);
  }
});

test('a ponte continua local: nenhuma porta nova sai para a rede', () => {
  // Local-first e o contrato da folha inteira. Um fetch aqui seria o painel pedindo perfil para um
  // servidor que a loja nunca autorizou.
  assert.equal(/fetch\(|XMLHttpRequest|https?:\/\/[a-z0-9.-]+\.[a-z]{2,}/i.test(servico), false,
    'servico de cobertura passou a falar com a rede');
  assert.match(pagina, /perfisDaTela[\s\S]{0,120}dashboard\?\.perfis|dashboard\?\.perfis/,
    'as fontes vem do painel que o aparelho devolveu, nunca de adivinhacao da tela');
});

test('cada recusa e cada contador da resposta tem uso na pagina', () => {
  assert.match(pagina, /resultado\.perfisRecusas \?\? \[\]/);
  assert.match(pagina, /perfilRecusas\.map/);
  assert.match(pagina, /resultado\.perfilChavesApagadas \?\? 0/);
  assert.match(pagina, /resultado\.sondagemChavesApagadas \?\? 0/);
  assert.match(pagina, /resultado\.limpezaFonte \?\? ''/,
    'a volta ao padrao so se anuncia quando o aparelho diz que atendeu esta fonte');
  assert.match(catalogo, /'perfil\.refused': '[^']*Nada deste lote foi gravado/i);
  assert.match(catalogo, /'perfil\.resetDoFeito':/);
});

test('a folha de perfil e a terceira tela e nao compete com a calibragem', () => {
  const controles = pagina.indexOf('id="settings-title"');
  const gatilhoCalibragem = pagina.indexOf('calibragem.open');
  const telaCalibragem = pagina.indexOf('calibragem-panel');
  const gatilhoPerfil = pagina.indexOf('perfil.open');
  const telaPerfil = pagina.indexOf('perfil-panel');
  assert.ok(controles > 0 && gatilhoCalibragem > 0 && gatilhoPerfil > gatilhoCalibragem,
    'os acessos moram no menu sanduiche, calibragem antes do perfil');
  assert.ok(telaCalibragem > controles && telaPerfil > telaCalibragem,
    'as folhas vem depois do card e da calibragem, nunca na primeira dobra');
  assert.match(pagina, /\{perfilAberta && \(/);
  assert.match(pagina, /disabled=\{!nativeAvailable \|\| perfilAberta\}/);
  // Os dois lotes vivem separados: misturar as duas folhas num pedido so faria uma recusa desfazer
  // a outra, porque o aparelho recusa o lote inteiro.
  assert.match(pagina, /const \[perfilEdits, setPerfilEdits\]/);
  assert.match(pagina, /mudancasDoPerfil\(perfisDaTela, fonteAlvo, perfilEdits\)/);
  assert.match(pagina, /mudancasParaGravar\(linhasDaCalibragem, calibragemEdits\)/);
});

test('apagar o perfil de uma fonte pede um toque a mais', () => {
  assert.match(pagina, /setPerfilPendente\(perfilAberto\.fonte\)/);
  assert.match(pagina, /perfilPendente === perfilAberto\.fonte &&/);
  for (const chave of ['perfil.resetTitle', 'perfil.resetFato1', 'perfil.resetFato2', 'perfil.resetFato3', 'confirm.accept', 'confirm.cancel']) {
    assert.match(pagina, new RegExp(chave.replace(/\./g, '\\.')), `${chave} nao aparece na tela`);
  }
  assert.match(catalogo, /'perfil\.resetFato2': '[^']*Visitas[^']*ficam onde est[ãa]o/i,
    'a folha precisa dizer que zerar o perfil nao apaga a contagem');
});

test('a fonte troca de nome acentuado e as abas nao sao pastilhas ovais', async () => {
  // O aparelho manda "Bluetooth classico" em ASCII; a tela mostra o rotulo da casa com acento
  // e mantem o nome do aparelho quando a fonte e desconhecida.
  assert.match(catalogo, /'perfil\.fonte\.classico': 'Bluetooth clássico'/);
  assert.match(catalogo, /'perfil\.fonte\.ble': 'Bluetooth'/);
  assert.match(pagina, /rotuloDaFonte\(perfil\.fonte, perfil\.nome, t\)/);
  assert.match(pagina, /rotulo === chave \? nome : rotulo/,
    'fonte que o catalogo nao conhece nao pode perder o nome que o aparelho mandou');
  const css = await readFile(new URL('../src/theme/layout.css', import.meta.url), 'utf8');
  const blocos = [...css.replace(/\/\*[\s\S]*?\*\//g, '').matchAll(/([^{}]+)\{([^{}]*)\}/g)]
    .map((achado) => ({ seletores: achado[1].split(',').map((um) => um.trim()), corpo: achado[2] }));
  const abas = blocos.find((bloco) => bloco.seletores.includes('.perfil-tabs'));
  assert.ok(abas, 'a faixa das fontes perdeu a regra');
  assert.equal(/999px/.test(abas.corpo), false,
    'a escolha da fonte voltou a ser uma pastilha oval espremida');
  assert.match(abas.corpo, /grid-template-columns/,
    'as fontes precisam de colunas proprias, com margem para o dedo');
  const aba = blocos.find((bloco) => bloco.seletores.includes('.perfil-tab'));
  assert.match(aba.corpo, /border-radius:\s*0\.5rem/);
});

test('a ponte do cabo so aparece na fonte que tem cabo', () => {
  assert.match(pagina, /perfilAberto\.fonte === 'usb' && \(/);
  assert.match(pagina, /PainelDaPonteUsb/);
  // A resposta nao passa pelo pedido que troca o painel: ela e de outra porta.
  assert.match(pagina, /setPonteResultado\(await testUsbBridge\(\)\)/);
  assert.match(pagina, /disabled=\{travado \|\| ocupada\}/);
});

test('cada chave que a folha pede existe no catalogo', () => {
  const usadas = [...pagina.matchAll(/["'](perfil\.[A-Za-z.]+)["']/g)].map((achado) => achado[1]);
  assert.ok(usadas.length >= 14, `a folha perdeu as suas frases: ${usadas.length}`);
  const novas = new Set(usadas);
  assert.ok(novas.size >= 14, `a folha repete menos frases do que mostra: ${novas.size}`);
  for (const chave of novas) {
    assert.match(catalogo, new RegExp(`'${chave.replace(/\./g, '\\.')}':`), `${chave} sem texto`);
  }
  for (const par of [
    ['PROFILE_WRITE_FAILED', 'error.profileWrite'],
    ['PROFILE_RESET_FAILED', 'error.profileReset'],
    ['PROFILE_SOURCE_REQUIRED', 'error.profileSource'],
    ['SUGGESTION_APPLY_FAILED', 'error.suggestionApply'],
    ['SURVEY_DISCARD_FAILED', 'error.surveyDiscard'],
    ['USB_BRIDGE_FAILED', 'error.usbBridge']
  ]) {
    assert.match(pagina, new RegExp(`${par[0]}: '${par[1].replace(/\./g, '\\.')}'`), `${par[0]} sem frase`);
    assert.match(catalogo, new RegExp(`'${par[1].replace(/\./g, '\\.')}':`), `${par[1]} sem entrada`);
  }
});

test('toda classe da folha tem regras na pagina de estilo', async () => {
  const css = await readFile(new URL('../src/theme/layout.css', import.meta.url), 'utf8');
  const classes = new Set([...pagina.matchAll(/className="([^"]*(?:perf|perfil)[^"]*)"/g)]
    .flatMap((achado) => achado[1].split(/\s+/))
    .filter((nome) => nome.startsWith('perf')));
  assert.ok(classes.size >= 12, `a folha perdeu as suas classes: ${classes.size}`);
  // As pastilhas de fonte trocam de classe no ternario, entao entram a mão: uma aba sem hoja seria
  // a loja apertando texto solto no meio do painel.
  classes.add('perfil-tab');
  // A folha comenta cada bloco, e virgula mora dentro de comentario: sem tira-los, o seletor de uma
  // regra chegaria ao corte acompanhado da frase inteira que a antecede.
  const blocos = [...css.replace(/\/\*[\s\S]*?\*\//g, '').matchAll(/([^{}]+)\{([^{}]*)\}/g)]
    .map((achado) => ({ seletores: achado[1].split(',').map((um) => um.trim()), corpo: achado[2] }));
  for (const nome of classes) {
    assert.ok(blocos.some((bloco) => bloco.seletores.includes(`.${nome}`)), `${nome} sem regra na folha`);
  }
  // 48px e o alvo de polegar da casa. Vale a regra que nomeia a classe, sozinha ou em grupo: a
  // folha agrupa as teclas de contorno de proposito, e excluir o grupo leria "sem alvo".
  for (const nome of ['.perfil-tab', '.perfil-reset', '.perf-apply', '.perf-discard',
    '.perf-save', '.perf-undo', '.perf-close', '.perf-bridge-test']) {
    const bloco = blocos.find((candidato) => candidato.seletores.includes(nome));
    assert.ok(bloco, `${nome} sem regra propria na folha`);
    assert.match(bloco.corpo, /--eco-touch-target/, `${nome} sem alvo de toque`);
  }
});

test('a folha de perfil sobe para o aparelho no pacote de producao', async () => {
  // Literais sobrevivem ao minificador: provam que a tela que a loja abre e a que foi escrita.
  const { build } = await import('vite');
  const result = await build({
    root: fileURLToPath(new URL('../', import.meta.url)),
    logLevel: 'silent',
    build: { write: false }
  });
  const code = result.output.filter((saida) => saida.type === 'chunk')
    .map((chunk) => chunk.code)
    .join('');
  for (const literal of ['perfil-panel', 'perfil-tab', 'perf-survey', 'perf-bridge-answer',
    'perfil.usarSondagem', 'perfil.ponteContagem', 'perfil.resetFato2', 'perfil.sondagemSemNumero']) {
    assert.ok(code.includes(literal), `${literal} ficou fora do pacote`);
  }
});
