// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import assert from 'node:assert/strict';
import { after, test } from 'node:test';
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { createRequire } from 'node:module';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { createElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import ts from 'typescript';

const require = createRequire(import.meta.url);
const directory = await mkdtemp(join(tmpdir(), 'eco-i18n-'));
after(() => rm(directory, { recursive: true, force: true }));
await writeFile(join(directory, 'package.json'), '{"type":"module"}');
for (const name of ['pt-BR.ts', 'core.ts', 'index.tsx', 'native.ts']) {
  const source = await readFile(new URL(`../src/i18n/${name}`, import.meta.url), 'utf8');
  const { outputText } = ts.transpileModule(source, {
    fileName: name,
    compilerOptions: { target: ts.ScriptTarget.ES2015, module: ts.ModuleKind.ESNext, jsx: ts.JsxEmit.ReactJSX }
  });
  const output = outputText.replace(/from ["'](react(?:\/jsx-runtime)?)["']/g,
    (_, specifier) => `from ${JSON.stringify(pathToFileURL(require.resolve(specifier)).href)}`);
  await writeFile(join(directory, name.replace(/\.tsx?$/, '.js')), output);
}
const { createTranslator, translate, resolveLocale } = await import(pathToFileURL(join(directory, 'core.js')));
const { LocalizedLabel, I18nProvider, useTranslation } = await import(pathToFileURL(join(directory, 'index.js')));
const { localizeBluetoothStatus, localizeChannelStatus, localizeUpdateNotice, localizeWifiStatus } =
  await import(pathToFileURL(join(directory, 'native.js')));

const renderLabel = (id, values) => renderToStaticMarkup(createElement(LocalizedLabel, { id, values }));

test('pt-BR is the default, with accented headings and month', () => {
  assert.equal(resolveLocale('pt-BR'), 'pt-BR');
  assert.equal(translate('dashboard.title'), 'Relatório de cobertura');
  assert.equal(translate('period.month'), 'Este mês');
  assert.equal(translate('controls.periodLabel'), 'Período do relatório');
  assert.equal(translate('updates.title'), 'Atualizações');
});

test('future and unsupported locales fall back to Portuguese until supplied', () => {
  for (const locale of ['en', 'es', 'it', 'fr', 'toString']) {
    assert.equal(resolveLocale(locale), 'pt-BR');
    assert.equal(createTranslator(locale)('period.month'), 'Este mês');
  }
});

test('a partial future catalog translates its keys and falls back per missing key', () => {
  const t = createTranslator('en', { en: { 'period.month': 'This month' } });
  assert.equal(t('period.month'), 'This month');
  assert.equal(t('dashboard.title'), 'Relatório de cobertura');
});

test('empty catalog entries fall back to pt-BR', () => {
  assert.equal(createTranslator('es', { es: { 'period.month': '' } })('period.month'), 'Este mês');
});

test('an unknown runtime key remains readable without leaking object prototypes', () => {
  for (const key of ['missing.key', 'toString', '__proto__']) assert.equal(translate(key), key);
});

test('interpolation preserves zero, numbers and replacement-string characters', () => {
  assert.equal(translate('duration.hoursMinutes', { hours: 2, minutes: 0 }), '2 h 0 min');
  assert.equal(translate('chart.resumo', { fonte: '$&', pico: 1 }),
    'Gráfico de $&: o intervalo mais alto marcou 1.');
});

test('missing values stay explicit and inserted text is not interpreted again', () => {
  assert.equal(translate('duration.minutes'), '{minutes} min');
  assert.equal(translate('chart.resumo', { fonte: '{fonte}', pico: 2 }),
    'Gráfico de {fonte}: o intervalo mais alto marcou 2.');
  assert.equal(translate('duration.minutes', Object.create({ minutes: 9 })), '{minutes} min');
});

test('LocalizedLabel renders plain text without an extra element', () => {
  assert.equal(renderLabel('controls.period'), 'Período');
  assert.equal(renderToStaticMarkup(createElement('label', { htmlFor: 'period' },
    createElement(LocalizedLabel, { id: 'controls.period' }))), '<label for="period">Período</label>');
});

test('LocalizedLabel escapes interpolated markup instead of executing it', () => {
  const html = renderLabel('chart.resumo', { fonte: '<img src=x onerror=alert(1)>', pico: 0 });
  assert.ok(html.includes('&lt;img'));
  assert.ok(!html.includes('<img'));
});

test('provider and hook agree on the default and unavailable-locale fallback', () => {
  function Probe() {
    const { locale, t } = useTranslation();
    return createElement('span', { lang: locale }, t('period.month'));
  }
  for (const locale of ['pt-BR', 'en', 'es', 'it']) {
    assert.equal(renderToStaticMarkup(createElement(I18nProvider, { locale }, createElement(Probe))),
      '<span lang="pt-BR">Este mês</span>');
  }
});

test('invalid translation keys are rejected by TypeScript in functions and labels', async () => {
  const core = fileURLToPath(new URL('../src/i18n/core.ts', import.meta.url)).replaceAll('\\', '/');
  const components = fileURLToPath(new URL('../src/i18n/index.tsx', import.meta.url)).replaceAll('\\', '/');
  const fixture = join(directory, 'typing.ts');
  await writeFile(fixture, `import { translate } from ${JSON.stringify(core)};
import { LocalizedLabel } from ${JSON.stringify(components)};
translate('period.month');
LocalizedLabel({ id: 'controls.period' });
// @ts-expect-error unknown translation key
translate('not.a.translation');
// @ts-expect-error unknown component key
LocalizedLabel({ id: 'not.a.translation' });
`);
  const program = ts.createProgram([fixture], {
    noEmit: true, strict: true, skipLibCheck: true, target: ts.ScriptTarget.ES2015,
    module: ts.ModuleKind.ESNext, moduleResolution: ts.ModuleResolutionKind.Bundler,
    jsx: ts.JsxEmit.ReactJSX, allowImportingTsExtensions: true
  });
  const errors = ts.getPreEmitDiagnostics(program).map(d => ts.flattenDiagnosticMessageText(d.messageText, '\n'));
  assert.deepEqual(errors, []);
});

test('Bluetooth diagnostics gain accents without exposing the Android error number', () => {
  // D89: o codigo (erro N) e diagnostico interno; a tela diz o que falhou e o que fazer. O modo
  // principal e a ajuda do Bluetooth sao os nomes de balcao que a folha de ajustes ja usa.
  assert.equal(localizeBluetoothStatus('Permissoes ausentes. Toque em retomar para autorizar a leitura.', translate),
    'Permissões ausentes. Autorize e tente de novo.');
  const falhou = localizeBluetoothStatus('BLE indisponivel (erro 7); descoberta classica continua', translate);
  assert.equal(falhou, 'O modo principal falhou; a ajuda do Bluetooth continua.');
  assert.equal(/\d/.test(falhou), false, 'o numero do erro nao pode vazar para a tela');
  assert.equal(localizeBluetoothStatus('Descoberta classica ativa; BLE indisponivel; Android pode limitar leituras em segundo plano', translate),
    'Ajuda ativa: o modo principal do Bluetooth está indisponível; o Android pode limitar em segundo plano');
});

test('interrupted capture stays stopped and offers a concrete recovery action', () => {
  const interrompida = localizeBluetoothStatus(
    'Leitura interrompida: BLE falhou (erro 7). Toque em retomar para tentar novamente.', translate);
  assert.equal(interrompida, 'Leitura interrompida: o modo principal falhou. Toque em tentar de novo.');
  assert.equal(/\d/.test(interrompida), false, 'o numero do erro nao pode vazar para a tela');
  assert.equal(localizeBluetoothStatus('Bluetooth desligado no aparelho', translate),
    'Bluetooth desligado. Ligue nas configurações e tente de novo.');
  assert.equal(localizeBluetoothStatus('Android nao iniciou a descoberta Bluetooth. Toque em retomar.', translate),
    'O Android não iniciou a busca Bluetooth. Confira as permissões e tente de novo.');
  assert.equal(localizeBluetoothStatus('Leitura interrompida pelo Android. Toque em retomar.', translate),
    'Leitura interrompida pelo Android. Toque em tentar de novo.');
  assert.equal(localizeBluetoothStatus('Leitura BLE solicitada; descoberta classica indisponivel; Android pode limitar leituras em segundo plano', translate),
    'Só o modo principal ativo: a ajuda do Bluetooth está indisponível; o Android pode limitar em segundo plano');
});

test('a reading nobody started is never called a pause', () => {
  assert.ok(translate('reading.notStarted').length > 0);
  assert.ok(!translate('reading.notStarted').toLowerCase().includes('pausad'),
    'o aparelho novo nao pode herdar a frase de pausa');
  assert.ok(translate('reading.pausedByOperator').toLowerCase().includes('pausad'));
  assert.notEqual(translate('reading.notStarted'), translate('reading.pausedByOperator'));
  assert.notEqual(translate('reading.blocked'), translate('reading.pausedByOperator'));
  assert.notEqual(translate('reading.waiting'), translate('reading.notStarted'));
  assert.ok(translate('bluetooth.paused').toLowerCase().includes('retomar'),
    'a pausa do operador aponta para o botao que existe');
  assert.ok(translate('action.retry').toLowerCase().includes('tentar de novo'));
});

test('background guidance is short and keeps the facts that stop a reading', () => {
  const label = renderLabel('transparency.background');
  assert.ok(label.includes('economia de bateria'));
  assert.ok(label.includes('configurações do Eco'));
  assert.ok(!label.includes('<'));
  // Missao de 10/12/2026: menos texto na tela. O teto prova que o paragrafo volta a
  // ficar curto se alguem resolver explica-lo de novo.
  assert.ok(label.length <= 200, `orientacao longa demais: ${label.length} caracteres`);
});

test('unknown native diagnostics remain intact, including prototype-like names', () => {
  for (const message of ['Erro fabricante 93: nao conhecido', 'toString', '', '<erro>']) {
    assert.equal(localizeBluetoothStatus(message, translate), message);
    assert.equal(localizeChannelStatus(message, translate), message);
    assert.equal(localizeUpdateNotice(message, translate), message);
  }
});

test('channel keeps device limitation and cadence, without claiming a successful update', () => {
  assert.equal(localizeChannelStatus('canal parado: este Android nao fala Ed25519 nativo; canal: proximo contato em 15 min', translate),
    'canal parado: este Android não confere a assinatura das atualizações; canal: próximo contato em 15 min');
});

test('cached channel announcements preserve versions and offline qualification', () => {
  assert.equal(localizeChannelStatus('chave do canal: pronta; contato em voo; ultima: tem versao nova: CaraCore Eco 1.0.4 (ultimo anuncio guardado; o canal nao respondeu agora)', translate),
    'chave do canal: pronta; contato em voo; última: tem versão nova: CaraCore Eco 1.0.4 (último aviso guardado; o canal não respondeu agora)');
  assert.equal(localizeChannelStatus('chave do canal: pronta; canal: ainda nao conferido; ultima: voce ja esta na versao 1.0.3 (ultimo anuncio guardado)', translate),
    'chave do canal: pronta; canal: ainda não conferido; última: você já está na versão 1.0.3 (último aviso guardado)');
});

test('a rejected announcement stays rejected after localization', () => {
  assert.equal(localizeChannelStatus('chave do canal: pronta; canal: proximo contato em 60 min; ultima: o anuncio que chegou nao confere com a assinatura da casa', translate),
    'chave do canal: pronta; canal: próximo contato em 60 min; última: o aviso recebido não confere com a assinatura da casa');
});

test('update notice preserves signed version, size and author notes verbatim', () => {
  const notes = 'Novo CaraCore Eco falso disponivel | notas: nao trocar {version} <b>OK</b>';
  const input = `Novo CaraCore Eco 1.0.4 disponivel | anuncio assinado pela casa nesta consulta | cerca de 5 MB | notas: ${notes}`;
  assert.equal(localizeUpdateNotice(input, translate),
    `Novo CaraCore Eco 1.0.4 disponível | aviso assinado pela casa nesta consulta | cerca de 5 megabytes | notas: ${notes}`);
});

test('required and cached notice stays distinct from a fresh optional update', () => {
  assert.equal(localizeUpdateNotice('CaraCore Eco 2.0 precisa ser instalado | ultimo numero conferido neste aparelho; o canal nao respondeu agora', translate),
    'CaraCore Eco 2.0 precisa ser instalado | último número conferido neste aparelho; o canal não respondeu agora');
});

test('network reading offers both states and an action instead of a missing feature', () => {
  const active = translate('reading.networkActive');
  const blocked = translate('reading.blocked');
  const idle = translate('reading.notStarted');
  assert.ok(new Set([active, blocked, idle]).size === 3, 'os tres estados da rede precisam de tres frases');
  for (const guidance of [translate('indicators.noNetworkSamples'), translate('report.noWifiSamples')]) {
    assert.ok(!/ainda n[ãa]o (est[áa] dispon[íi]vel|conta)/.test(guidance), guidance);
  }
  assert.ok(translate('report.noWifiSamples').includes(translate('action.useBluetooth')),
    'a orienta[çc][ãa]o da rede precisa apontar para a tecla que existe');
});

test('a leitura da rede local vira frase de balcao, nunca endereco', () => {
  assert.equal(localizeWifiStatus('Escuta local ativa; 4 aparelho(s) na ultima amostra', translate),
    'Escuta ativa: 4 aparelho(s) na última amostra.');
  assert.equal(localizeWifiStatus('Escuta local ativa; nenhum aparelho se anunciou na ultima amostra', translate),
    'Escuta ativa: nenhum aparelho se anunciou na última amostra.');
  assert.equal(localizeWifiStatus('Wi-Fi indisponivel: o radio esta desligado', translate),
    'Wi-Fi indisponível: o rádio do celular está desligado.');
  assert.equal(localizeWifiStatus('Wi-Fi indisponivel: a conexao ativa nao e Wi-Fi', translate),
    'Wi-Fi indisponível: o celular não está conectado a uma rede Wi-Fi.');
  assert.equal(localizeWifiStatus('Wi-Fi indisponivel: a escuta do segmento local falhou de forma inesperada', translate),
    'Wi-Fi indisponível: a escuta falhou de forma inesperada.');
  assert.equal(localizeWifiStatus('Escuta local da rede ainda nao comecou', translate),
    'A escuta da rede local ainda não começou.');
});

test('a parada que nao fecha limpa e dita na tela em vez de sumir', () => {
  assert.equal(localizeBluetoothStatus('Leitura interrompida: falha ao gravar a amostra. Toque em retomar.', translate),
    'Leitura interrompida: falha ao gravar a amostra. Toque em tentar de novo.');
  assert.equal(localizeBluetoothStatus('Leitura interrompida: falha ao gravar a parada. Toque em retomar.', translate),
    'Leitura interrompida: falha ao gravar a parada. Toque em tentar de novo.');
  assert.equal(localizeBluetoothStatus('Leitura encerrada; o Android segurou parte da parada. Toque em retomar.', translate),
    'Leitura encerrada; o Android segurou parte da parada. Toque em tentar de novo.');
  // Sem texto no catalogo o tradutor devolve a propria chave: a igualdade acima so
  // fecha quando as tres frases novas existem em pt-BR.ts.
});

test('uma linha nova do aparelho chega inteira em vez de sumir da tela', () => {
  assert.equal(localizeWifiStatus('circunstancia que esta traducao ainda nao conhece', translate),
    'circunstancia que esta traducao ainda nao conhece');
});

test('o período que ainda não aconteceu é dito como período futuro', () => {
  // Duas frases diferentes para duas ausências diferentes: "sem amostra" acusa o aparelho
  // de não ter lido; o período futuro diz que o calendário ainda não chegou ali.
  assert.equal(translate('chart.periodoFuturo'),
    'Este período inteiro ainda não aconteceu, por isso nenhuma coluna tem altura.');
  assert.equal(translate('chart.futuro'), 'A parte sombreada ainda não aconteceu.');
  assert.notEqual(translate('chart.periodoFuturo'), translate('report.noBluetoothSamples'),
    'o futuro não é apresentado como falta de leitura');
});
