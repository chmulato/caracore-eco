// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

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
  indicesDeAberturaDasSemanas,
  alvosDeToque,
  faixaFutura,
  periodoTodoFuturo,
  recorteDeAgora,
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

/**
 * A bancada: a tela abre no Bluetooth, o operador troca para a rede e as amostras
 * entram uma a uma. A coluna da hora corrente tem de sair do zero quando a primeira
 * escuta ve um aparelho e crescer a cada pico novo, sem a coluna da outra fonte
 * aparecer no lugar dela.
 */
test('a troca para a rede plota a coluna da rede e ela cresce a cada amostra nova', () => {
  // Pico antigo na faixa das 10h mantem o teto do eixo; a hora de agora (14h) e a que
  // as novas amostras mexem.
  const relatorio = (picosNaHoraDeAgora) => [...Array(24)].map((_, indice) => ponto({
    rotulo: `${String(indice).padStart(2, '0')}:00 -0300`,
    picoWifi: indice === 10 ? 5 : indice === 14 ? picosNaHoraDeAgora : 0
  }));

  const colunaDeAgora = (pontos) => geometriaDoGrafico(pontos, 'WIFI').colunas[14].height;
  const antesDaEscuta = colunaDeAgora(relatorio(0));
  const primeiraAmostra = colunaDeAgora(relatorio(1));
  const terceiraAmostra = colunaDeAgora(relatorio(3));

  assert.equal(antesDaEscuta, 0, 'a foto anterior a escuta nao pode desenhar aparelho');
  assert.ok(primeiraAmostra > 0, 'a primeira amostra com aparelho tem de virar coluna');
  assert.ok(terceiraAmostra > primeiraAmostra, 'cada pico novo tem de levantar a mesma coluna');
  assert.equal(geometriaDoGrafico(relatorio(3), 'WIFI').colunas[14].valor, 3);

  // O mesmo pacote na fonte padrao (Bluetooth) nao desenha nada: a coluna de rede nunca
  // e lida como passagem enquanto o operador nao troca a fonte.
  assert.equal(geometriaDoGrafico(relatorio(3), 'BLUETOOTH').colunas[14].height, 0);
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

const DIA_MS = 86_400_000;

/**
 * Balde diario com os campos novos que o aparelho manda: os instantes reais da meia-noite
 * local e a semana-calendario que abraca aquele dia. Dezembro de 2026 abre na terca, entao a
 * primeira faixa do mes comeca em 29/11 -- e esse domingo que a tela tem de devolver ao tocar.
 */
const baldeDeDia = (data) => {
  const inicio = data.getTime();
  return ponto({
    inicio,
    fim: inicio + DIA_MS,
    rotulo: `${String(data.getDate()).padStart(2, '0')}/${String(data.getMonth() + 1).padStart(2, '0')}`,
    inicioDaSemana: inicio - data.getDay() * DIA_MS,
    diaDaSemana: data.getDay(),
    passagens: (data.getDate() % 5) + 1
  });
};

const diasDe = (ano, mes, primeiro, quantidade) => Array.from(
  { length: quantidade }, (_, indice) => baldeDeDia(new Date(ano, mes - 1, primeiro + indice))
);

const mesDeDezembro = diasDe(2026, 12, 1, 31);
/** A semana 29/11 a 05/12: nasce em novembro e fecha em dezembro, como o calendario manda. */
const semanaVazada = diasDe(2026, 11, 29, 7);
const diaDe24Horas = Array.from({ length: 24 }, (_, hora) => {
  const inicio = new Date(2026, 11, 10, hora, 0, 0, 0).getTime();
  return ponto({
    inicio,
    fim: inicio + 3_600_000,
    rotulo: `${String(hora).padStart(2, '0')}:00 -0300`,
    inicioDaSemana: new Date(2026, 11, 6).getTime(),
    diaDaSemana: 5,
    passagens: (hora % 4) + 1
  });
});

/**
 * A vaga de cada balde reconstruida a partir das colunas desenhadas, para o teste conferir a
 * posicao da tecla sem copiar as margens do desenho para dentro dele.
 */
const vagaDasColunas = (colunas) => {
  const largura = colunas[1].x - colunas[0].x;
  return { largura, inicio: colunas[0].x + colunas[0].width / 2 - largura / 2 };
};

/**
 * Comparacao de pixels com tolerancia: a vaga do mes e 280/31, entao a conta em ponto
 * flutuante fecha no ultimo bit e deepEqual acusaria diferenca que nenhum olho veria.
 */
const mesmaLinha = (valores, esperados, motivo) => {
  assert.equal(valores.length, esperados.length, `${motivo}: quantidade`);
  valores.forEach((valor, indice) => assert.ok(Math.abs(valor - esperados[indice]) < 1e-6,
    `${motivo}: ${valor} != ${esperados[indice]}`));
};

test('a faixa do mes abre no domingo que o proprio aparelho carimbou', () => {
  // 01/12/2026 e terca: a primeira faixa so tem os dias 1 a 5, e as seguintes abrem em
  // 06, 13, 20 e 27. Um indice a mais ou a menos mudaria a semana que o toque abre.
  assert.deepEqual(indicesDeAberturaDasSemanas(mesDeDezembro), [0, 5, 12, 19, 26]);
  assert.deepEqual(indicesDeAberturaDasSemanas(diasDe(2026, 3, 1, 31)), [0, 7, 14, 21, 28],
    'marco de 2026 comeca no domingo, entao a primeira faixa e cheia');
  assert.deepEqual(indicesDeAberturaDasSemanas(semanaVazada), [0],
    'sete dias da mesma semana calendario sao uma faixa so');
  assert.deepEqual(indicesDeAberturaDasSemanas([]), []);
});

test('na visao do mes, cada faixa de dias e uma tecla de semana', () => {
  const alvos = alvosDeToque(mesDeDezembro, { nivel: 'MES', corte: Date.now() }, 10);
  assert.deepEqual(alvos.map((alvo) => alvo.nivel), Array(5).fill('SEMANA'));
  // A ancora de cada tecla e a meia-noite do domingo daquela faixa, nao o dia 1 do mes.
  assert.deepEqual(alvos.map((alvo) => alvo.ancora), [
    new Date(2026, 10, 29).getTime(),
    new Date(2026, 11, 6).getTime(),
    new Date(2026, 11, 13).getTime(),
    new Date(2026, 11, 20).getTime(),
    new Date(2026, 11, 27).getTime()
  ]);
  assert.deepEqual(alvos.map((alvo) => [alvo.inicio, alvo.fim]), [
    ['01/12', '05/12'], ['06/12', '12/12'], ['13/12', '19/12'],
    ['20/12', '26/12'], ['27/12', '31/12']
  ]);
  // As teclas cobrem o eixo sem buraco e sem sobrepor: nenhuma semana fica intocavel.
  assert.deepEqual(alvos.map((alvo) => alvo.width), [50, 70, 70, 70, 50]);
  for (let indice = 1; indice < alvos.length; indice += 1) {
    assert.equal(alvos[indice].x, alvos[indice - 1].x + alvos[indice - 1].width,
      'as faixas deixam buraco entre si');
  }
});

test('na visao da semana, cada coluna e uma tecla de dia na meia-noite dele', () => {
  const alvos = alvosDeToque(semanaVazada, { nivel: 'SEMANA', corte: Date.now() }, 40);
  assert.equal(alvos.length, 7);
  assert.deepEqual(alvos.map((alvo) => alvo.nivel), Array(7).fill('DIA'));
  assert.deepEqual(alvos.map((alvo) => alvo.diaDaSemana), [0, 1, 2, 3, 4, 5, 6]);
  assert.deepEqual(alvos.map((alvo) => alvo.ancora),
    semanaVazada.map((pontoDoDia) => pontoDoDia.inicio));
  assert.deepEqual(alvos.map((alvo) => alvo.inicio),
    ['29/11', '30/11', '01/12', '02/12', '03/12', '04/12', '05/12']);
  assert.deepEqual(alvos.map((alvo) => alvo.width), Array(7).fill(40));
});

test('o dia fechado em 24 horas nao oferece degrau abaixo dele', () => {
  assert.deepEqual(alvosDeToque(diaDe24Horas, { nivel: 'DIA', corte: Date.now() }, 10), [],
    'a hora nao e um recorte navegavel');
  // Sem recorte -- a tela de antes desta missao, ou o relatorio que ainda nao respondeu --
  // nao existe tecla nenhuma, e o grafico continua so o grafico.
  assert.deepEqual(alvosDeToque(mesDeDezembro, undefined, 10), []);
});

test('a geometria do mes junta tecla, costura e sombra na mesma caixa fixa', () => {
  const corte = new Date(2026, 11, 10, 15, 0, 0, 0).getTime();
  const geometria = geometriaDoGrafico(mesDeDezembro, 'BLUETOOTH',
    mesDeDezembro.map((_, indice) => (indice === 3 ? 20 : 0)), { nivel: 'MES', corte });
  const vaga = vagaDasColunas(geometria.colunas);
  assert.equal(geometria.alvos.length, 5);
  mesmaLinha(geometria.alvos.map((alvo) => alvo.x),
    [0, 5, 12, 19, 26].map((indice) => vaga.inicio + vaga.largura * indice), 'tecla fora da vaga');
  mesmaLinha(geometria.separadores,
    [5, 12, 19, 26].map((indice) => vaga.inicio + vaga.largura * indice),
    'a costura desenhada e o comeco da faixa seguinte');
  // 11/12 (indice 10) e o primeiro dia que ainda nao comecou depois das 15h do dia 10.
  assert.ok(geometria.faixaFutura, 'o resto do mes ainda nao aconteceu');
  mesmaLinha([geometria.faixaFutura.x], [vaga.inicio + vaga.largura * 10], 'sombra fora da vaga');
  assert.ok(geometria.faixaFutura.x + geometria.faixaFutura.width <= LARGURA_CAIXA,
    'a sombra sai da caixa');
  for (const alvo of geometria.alvos) {
    assert.ok(alvo.x >= 0 && alvo.x + alvo.width <= LARGURA_CAIXA, 'tecla fora da caixa');
  }
  dentroDaCaixa(geometria);
});

test('a sombra futura so cobre o balde cujo tempo ainda nao passou', () => {
  // No Dia, a janela e de 24 horas do calendario: depois das 3h, a tarde inteira ainda nao
  // aconteceu e nao pode virar coluna de zero passagem.
  const tresHoras = new Date(2026, 11, 10, 3, 0, 0, 0).getTime();
  const sombra = faixaFutura(diaDe24Horas, { nivel: 'DIA', corte: tresHoras }, 10);
  assert.ok(sombra);
  assert.equal(sombra.width, 210, 'das 3h a meia-noite sao 21 horas de sombra');
  const onzeHoras = new Date(2026, 11, 10, 11, 0, 0, 0).getTime();
  const maisTarde = faixaFutura(diaDe24Horas, { nivel: 'DIA', corte: onzeHoras }, 10);
  assert.ok(maisTarde);
  assert.equal(maisTarde.x - sombra.x, 80, 'oito horas a mais andam a sombra em oito vagas');
  assert.equal(maisTarde.x + maisTarde.width, sombra.x + sombra.width,
    'a sombra termina sempre na virada do dia');

  assert.equal(faixaFutura(mesDeDezembro, { nivel: 'MES', corte: new Date(2027, 0, 1).getTime() }, 10),
    null, 'mes inteiro passado nao ganha sombra');
  const tudo = faixaFutura(diasDe(2027, 1, 1, 31), { nivel: 'MES', corte: Date.now() }, 8);
  assert.ok(tudo);
  assert.equal(tudo.width, 248, 'recorte inteiro futuro cobre as 31 vagas da janela');
  assert.equal(faixaFutura(mesDeDezembro, undefined, 10), null,
    'sem recorte a tela nao afirma nada sobre o futuro');
});

test('a semana vazada do mes continua com sete teclas e nenhuma coluna a mais', () => {
  const geometria = geometriaDoGrafico(semanaVazada, 'WIFI',
    semanaVazada.map((pontoDoDia) => (pontoDoDia.diaDaSemana === 2 ? 15 : 0)),
    { nivel: 'SEMANA', corte: Date.now() });
  assert.equal(geometria.colunas.length, 7);
  assert.equal(geometria.alvos.length, 7);
  assert.deepEqual(geometria.separadores, [], 'a costura de semana so existe na visao do mes');
  assert.deepEqual(rotulosVisiveis(geometria),
    ['29/11', '30/11', '01/12', '02/12', '03/12', '04/12', '05/12']);
  dentroDaCaixa(geometria);
});

/**
 * O atalho de faixa nomeia a janela de agora ("Hoje", "Esta semana", "Este mes"), entao so
 * pode estar aceso quando o que a tela desenha e essa janela. Descer para um dia ou uma semana
 * tocados e o mesmo nivel do calendario em outra janela: a tecla acesa ali diria uma data que
 * a propria trilha desmente na linha de cima.
 */
test('a faixa de atalho so se acende sobre a janela de agora', () => {
  const agora = new Date(2026, 11, 10, 17, 30).getTime();

  assert.equal(recorteDeAgora(diaDe24Horas, agora), true, 'o dia em curso e hoje');
  assert.equal(recorteDeAgora(diasDe(2026, 12, 6, 7), agora), true, 'a semana que contem agora');
  assert.equal(recorteDeAgora(mesDeDezembro, agora), true, 'o mes que contem agora');

  assert.equal(recorteDeAgora(diasDe(2026, 12, 11, 1), agora), false, '11/12 ainda nao e hoje');
  assert.equal(recorteDeAgora(diasDe(2026, 12, 27, 7), agora), false, '27/12 nao e esta semana');
  assert.equal(recorteDeAgora(diasDe(2026, 11, 29, 7), agora), false, 'a semana passada nao e esta');

  assert.equal(recorteDeAgora([], agora), false, 'sem eixo desenhado nada se afirma');
  assert.equal(recorteDeAgora(diaDe24Horas, undefined), false, 'sem corte nada se afirma');
});

/** As bordas da janela: a meia-noite que abre pertence ao dia, a que fecha ja e o seguinte. */
test('a virada da janela nao pertence a ela', () => {
  const inicio = new Date(2026, 11, 10).getTime();
  assert.equal(recorteDeAgora(diaDe24Horas, inicio), true, 'a meia-noite de abertura e o dia');
  assert.equal(recorteDeAgora(diaDe24Horas, inicio + DIA_MS), false, 'a virada ja e outro dia');
});

/**
 * Baldes de uma janela que ainda nao comecou: o aparelho nao tem o que contar ali, entao as duas
 * medidas vao zeradas. O predicado de futuro olha o calendario e nao o numero, por isso as
 * assercoes de cima usam `diasDe` com contagem e as de desenho usam esta aqui.
 */
const diasSemContagem = (ano, mes, primeiro, quantidade) => diasDe(ano, mes, primeiro, quantidade)
  .map((balde) => ({ ...balde, passagens: 0, picoWifi: 0 }));

/**
 * Periodo futuro nao e falta de leitura. A mesma conta tem de decidir a sombra do desenho, a
 * frase do grafico e a frase do radio, senao a tela promete "ainda nao aconteceu" sobre um eixo
 * onde metade ja passou, ou esconde o futuro atras de um "sem amostra".
 */
test('a janela toda a frente do relogio se distingue de ausencia de amostra', () => {
  const agora = new Date(2026, 11, 10, 17, 30).getTime();
  const semanaFutura = diasDe(2026, 12, 27, 7);

  assert.equal(periodoTodoFuturo(semanaFutura, agora), true, '27/12 a 02/01 ainda nao aconteceu');
  assert.equal(periodoTodoFuturo(diasDe(2027, 1, 1, 31), agora), true, 'janeiro inteiro e futuro');
  assert.equal(periodoTodoFuturo(mesDeDezembro, agora), false, 'o mes atual ja comecou');
  assert.equal(periodoTodoFuturo(diaDe24Horas, agora), false, 'hoje esta em curso');
  assert.equal(periodoTodoFuturo(diasDe(2026, 11, 29, 7), agora), false, 'passado nao e futuro');
  assert.equal(periodoTodoFuturo([], agora), false, 'sem eixo nao ha afirmacao');
  assert.equal(periodoTodoFuturo(semanaFutura, undefined), false, 'sem corte nao ha afirmacao');

  // Acoplamento com o desenho: quando a frase entra, a sombra cobriu o eixo inteiro e nenhuma
  // coluna tem altura -- o olho ve exatamente o que a frase diz.
  const geometria = geometriaDoGrafico(diasSemContagem(2026, 12, 27, 7), 'BLUETOOTH', undefined,
    { nivel: 'SEMANA', corte: agora });
  assert.ok(geometria.faixaFutura, 'a sombra existe');
  assert.equal(geometria.faixaFutura.x, geometria.areaDoDesenho.x, 'a sombra comeca na borda');
  assert.ok(geometria.faixaFutura.width >= geometria.areaDoDesenho.width, 'a cobre o eixo todo');
  assert.ok(geometria.colunas.every((coluna) => coluna.height === 0), 'nenhuma coluna tem altura');
  assert.ok(rotulosVisiveis(geometria).length > 0, 'o eixo continua rotulado');
  dentroDaCaixa(geometria);

  // Uma janela em curso nao pode ganhar a frase inteira: ali metade ja aconteceu.
  const mesEmCurso = geometriaDoGrafico(mesDeDezembro, 'BLUETOOTH', undefined,
    { nivel: 'MES', corte: agora });
  assert.ok(mesEmCurso.faixaFutura, 'o mes atual tem parte futura');
  assert.ok(mesEmCurso.faixaFutura.width < mesEmCurso.areaDoDesenho.width,
    'e a sombra nao cobre o eixo inteiro');
});
