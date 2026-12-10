import assert from 'node:assert/strict';
import { after, test } from 'node:test';
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { pathToFileURL } from 'node:url';
import ts from 'typescript';

// A geometria do grafico mora em src/services/chartView.ts, que o App.tsx usa. Ela e
// transpilada aqui (e nao duplicada) para que o teste prove o mesmo codigo que sobe
// para o aparelho: se uma coluna saisse da caixa, o corte apareceria na tela do lojista.
const directory = await mkdtemp(join(tmpdir(), 'eco-chart-view-'));
after(() => rm(directory, { recursive: true, force: true }));
await writeFile(join(directory, 'package.json'), '{"type":"module"}');
const source = await readFile(new URL('../src/services/chartView.ts', import.meta.url), 'utf8');
const { outputText } = ts.transpileModule(source, {
  fileName: 'chartView.ts',
  compilerOptions: { target: ts.ScriptTarget.ES2015, module: ts.ModuleKind.ESNext }
});
await writeFile(join(directory, 'chartView.js'), outputText);
const {
  ALTURA_CAIXA,
  LARGURA_CAIXA,
  geometriaDoGrafico,
  passoDeRotulos,
  rotuloDoEixo,
  tetoDoEixo,
  valorDaFonte
} = await import(pathToFileURL(join(directory, 'chartView.js')));

const ponto = (over = {}) => ({
  inicio: 0,
  fim: 0,
  rotulo: '09:00 -0300',
  passagens: 0,
  visitasNaMedia: 0,
  saidasInferidas: 0,
  tempoMedioMs: 0,
  picoBluetooth: 0,
  picoWifi: 0,
  permanenciaMediaEstimadaMs: 0,
  ...over
});

/** Os 24 baldes horarios que o aparelho manda no periodo Dia. */
const baldesDoDia = (valores) => valores.map((valor, indice) => ponto({
  rotulo: `${String(indice).padStart(2, '0')}:00 -0300`,
  passagens: valor,
  picoWifi: 0
}));

const rotulosVisiveis = (geometria) => geometria.colunas
  .map((coluna) => coluna.rotulo)
  .filter((rotulo) => rotulo !== '');

/**
 * Checagem independente da geometria: usa uma estimativa propria de largura de
 * caractere (7 unidades por caractere, mais larga que a do desenho) para provar que
 * nenhum rotulo sai da caixa, qualquer que seja a quantidade de baldes.
 */
const rotulosForaDaCaixa = (geometria) => geometria.colunas
  .filter((coluna) => coluna.rotulo !== '')
  .filter((coluna) => {
    const metade = (coluna.rotulo.length * 7) / 2;
    const esquerda = coluna.ancoraRotulo === 'start'
      ? coluna.xRotulo
      : coluna.xRotulo - metade;
    const direita = coluna.ancoraRotulo === 'end'
      ? coluna.xRotulo
      : coluna.xRotulo + metade;
    return esquerda < 0 || direita > LARGURA_CAIXA;
  })
  .map((coluna) => coluna.rotulo);

/** Nada do desenho pode sair da caixa: e a regra que segura o corte e o overflow. */
const dentroDaCaixa = (geometria) => {
  for (const coluna of geometria.colunas) {
    assert.ok(coluna.x >= 0 && coluna.x + coluna.width <= LARGURA_CAIXA, 'coluna fora da largura');
    assert.ok(coluna.y >= 0 && coluna.y + coluna.height <= ALTURA_CAIXA, 'coluna fora da altura');
    assert.ok(coluna.y + coluna.height <= geometria.base + 0.001, 'coluna passa da linha de base');
  }
  assert.deepEqual(rotulosForaDaCaixa(geometria), [], 'rotulo do eixo fora da caixa');
  assert.ok(geometria.linhaBase.x1 >= 0 && geometria.linhaBase.x2 <= LARGURA_CAIXA);
  assert.ok(geometria.linhaBase.x2 > geometria.linhaBase.x1);
  assert.ok(geometria.linhaRotulo > geometria.base && geometria.linhaRotulo <= ALTURA_CAIXA);
  assert.ok(geometria.linhaGrade.y < geometria.linhaBase.y, 'a grade do topo fica acima da base');
  assert.ok(geometria.marcaDoTopo.x >= 0 && geometria.marcaDoTopo.x <= LARGURA_CAIXA);
  for (const faixa of geometria.faixasRadio) {
    assert.ok(faixa.x >= 0 && faixa.x + faixa.width <= LARGURA_CAIXA, 'faixa de radio fora da largura');
    assert.ok(faixa.y >= 0 && faixa.y + faixa.height <= geometria.base + 0.001,
      'a faixa de radio sai da caixa ou passa da linha de base');
  }
};

test('cada fonte desenha a sua propria medida, nunca a mistura das duas', () => {
  const pontoMisto = ponto({ passagens: 5, picoWifi: 9, picoBluetooth: 3 });
  assert.equal(valorDaFonte(pontoMisto, 'BLUETOOTH'), 5);
  assert.equal(valorDaFonte(pontoMisto, 'WIFI'), 9);

  // Num relatorio Bluetooth o aparelho manda picoWifi zero rigido: a tela nao pode
  // transformar esse zero em "a rede local contou nove".
  const soBluetooth = ponto({ passagens: 2, picoWifi: 0 });
  assert.equal(valorDaFonte(soBluetooth, 'WIFI'), 0);
});

test('o teto do eixo nunca fica abaixo do maior valor e sobe em passo legivel', () => {
  assert.equal(tetoDoEixo([]), 1);
  assert.equal(tetoDoEixo([0, 0, 0]), 1);
  assert.equal(tetoDoEixo([1]), 1);
  assert.equal(tetoDoEixo([7]), 10);
  assert.equal(tetoDoEixo([12]), 20);
  assert.equal(tetoDoEixo([48]), 50);
  assert.equal(tetoDoEixo([130]), 200);
  for (const maior of [1, 3, 7, 24, 61, 130, 900]) {
    assert.ok(tetoDoEixo([maior]) >= maior, `teto abaixo de ${maior}`);
  }
});

test('o eixo x destila os rotulos em vez de entulhar o desenho', () => {
  assert.equal(passoDeRotulos(7), 1);
  assert.equal(passoDeRotulos(14), 2);
  assert.equal(passoDeRotulos(24), 4);
  assert.equal(passoDeRotulos(31), 5);
});

test('o rotulo do eixo perde o fuso que o aparelho cola atras do horario', () => {
  assert.equal(rotuloDoEixo('09:00 -0300'), '09:00');
  assert.equal(rotuloDoEixo('05/12'), '05/12');
  assert.equal(rotuloDoEixo(''), '');
  assert.equal(rotuloDoEixo('   '), '');
});

test('o Dia desenha as 24 horas dentro da caixa', () => {
  const geometria = geometriaDoGrafico(baldesDoDia([0, 1, 0, 3, 0, 0, 7, 0, 2, 0, 0, 4,
    0, 0, 1, 0, 6, 0, 0, 2, 0, 0, 3, 0]), 'BLUETOOTH');
  assert.equal(geometria.colunas.length, 24);
  assert.equal(geometria.largura, LARGURA_CAIXA);
  assert.equal(geometria.altura, ALTURA_CAIXA);
  assert.equal(geometria.marcaDoTopo.valor, 10);
  assert.deepEqual(rotulosVisiveis(geometria), ['00:00', '04:00', '08:00', '12:00', '16:00', '20:00']);
  dentroDaCaixa(geometria);
});

test('balde zero nao vira barra e balde pequeno ainda ganha altura visivel', () => {
  const geometria = geometriaDoGrafico(baldesDoDia([0, 1, 900]), 'BLUETOOTH');
  assert.equal(geometria.marcaDoTopo.valor, 1000);
  assert.equal(geometria.colunas[0].height, 0);
  assert.equal(geometria.colunas[0].valor, 0);
  assert.equal(geometria.colunas[1].height, 2, 'um em mil ainda precisa aparecer no desenho');
  assert.ok(geometria.colunas[2].height > 100);
  dentroDaCaixa(geometria);
});

test('a semana e o mes cabem na mesma caixa, com rotulos destilados', () => {
  const semana = geometriaDoGrafico([
    ponto({ rotulo: '08/12', picoWifi: 2 }),
    ponto({ rotulo: '09/12', picoWifi: 5 }),
    ponto({ rotulo: '10/12', picoWifi: 0 }),
    ponto({ rotulo: '11/12', picoWifi: 3 })
  ], 'WIFI');
  assert.equal(semana.colunas.length, 4);
  assert.deepEqual(rotulosVisiveis(semana), ['08/12', '09/12', '10/12', '11/12']);
  dentroDaCaixa(semana);

  const mes = geometriaDoGrafico(
    Array.from({ length: 31 }, (_, indice) => ponto({
      rotulo: `${String(indice + 1).padStart(2, '0')}/11`,
      passagens: indice % 5
    })),
    'BLUETOOTH'
  );
  assert.equal(mes.colunas.length, 31);
  assert.deepEqual(rotulosVisiveis(mes),
    ['01/11', '06/11', '11/11', '16/11', '21/11', '26/11', '31/11']);
  assert.equal(mes.colunas[30].ancoraRotulo, 'end', 'o ultimo rotulo do mes se ancora na borda');
  assert.equal(mes.colunas[0].ancoraRotulo, 'middle');
  dentroDaCaixa(mes);
});

test('a faixa de radio marca so o balde em que o radio ficou desligado', () => {
  const geometria = geometriaDoGrafico(baldesDoDia([1, 4, 0, 2]), 'BLUETOOTH', [12, 0, 30, 3]);
  assert.deepEqual(geometria.faixasRadio.map((faixa) => faixa.minutos), [12, 30, 3],
    'balde com zero minutos nao pode ganhar marca');
  assert.deepEqual(geometria.faixasRadio.map((faixa) => faixa.x),
    [geometria.colunas[0].x, geometria.colunas[2].x, geometria.colunas[3].x],
    'a faixa herda o centro da coluna que ela explica');
  assert.deepEqual(geometria.faixasRadio.map((faixa) => faixa.width),
    [geometria.colunas[0].width, geometria.colunas[2].width, geometria.colunas[3].width]);
  dentroDaCaixa(geometria);
});

test('a faixa fica colada na linha de base e nao empurra a caixa', () => {
  const comRadio = geometriaDoGrafico(baldesDoDia([3, 1]), 'BLUETOOTH', [20, 20]);
  const semRadio = geometriaDoGrafico(baldesDoDia([3, 1]), 'BLUETOOTH');
  assert.equal(comRadio.altura, semRadio.altura, 'a faixa nao acrescenta altura ao desenho');
  assert.equal(comRadio.base, semRadio.base);
  assert.equal(semRadio.faixasRadio.length, 0);
  for (const faixa of comRadio.faixasRadio) {
    assert.equal(faixa.y + faixa.height, comRadio.base, 'o talapego fecha na linha de base');
    assert.ok(faixa.height <= 6, 'a faixa e um marcador, nao uma segunda barra');
  }
});

test('leitura de radio ausente ou curta demais nao vira balde desligado', () => {
  // App velho sem a janela de radio, ou o periodo em que o aparelho ainda nao via nada:
  // ausencia de numero tem de ficar sem marca, porque "nao medi" nao e "ficou ligado".
  const baldes = baldesDoDia([2, 2, 2]);
  assert.deepEqual(geometriaDoGrafico(baldes, 'BLUETOOTH').faixasRadio, []);
  assert.deepEqual(geometriaDoGrafico(baldes, 'BLUETOOTH', []).faixasRadio, []);
  assert.deepEqual(geometriaDoGrafico(baldes, 'BLUETOOTH', [7]).faixasRadio
    .map((faixa) => faixa.minutos), [7]);
  assert.deepEqual(geometriaDoGrafico(baldes, 'BLUETOOTH', [undefined, 5, null]).faixasRadio
    .map((faixa) => faixa.minutos), [5]);
});

test('um balde sozinho nao estica ate a borda do painel', () => {
  const geometria = geometriaDoGrafico([ponto({ rotulo: '12/12', passagens: 3 })], 'BLUETOOTH');
  const coluna = geometria.colunas[0];
  assert.ok(coluna.width <= 34);
  assert.ok(coluna.x > 0);
  assert.equal(rotulosVisiveis(geometria).length, 1);
  dentroDaCaixa(geometria);
});