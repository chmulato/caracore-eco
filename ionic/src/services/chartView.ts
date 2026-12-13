// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import type { CoveragePoint, CoverageSource, ReportPeriod } from './ecoCoverage';

/**
 * As decisoes do grafico, separadas do desenho.
 *
 * A tela antiga desenhava cada balde como uma linha de lista com rolagem propria:
 * o Dia com 24 baldes virava 24 linhas para rolar. Aqui o mesmo dado vira colunas
 * desenhadas dentro de uma caixa fixa, entao as duas regras que impedem corte e
 * overflow sao decisoes deste arquivo e nao do CSS: a geometria nunca sai da caixa
 * e a altura de cada coluna cabe no topo do eixo.
 */

/** Caixa fixa do desenho: a tela escala o svg pela largura, nunca corta. */
export const LARGURA_CAIXA = 320;
export const ALTURA_CAIXA = 180;

const MARGEM_ESQUERDA = 34;
const MARGEM_DIREITA = 6;
const MARGEM_TOPO = 12;
const MARGEM_INFERIOR = 24;

const LARGURA_DESENHO = LARGURA_CAIXA - MARGEM_ESQUERDA - MARGEM_DIREITA;
const ALTURA_DESENHO = ALTURA_CAIXA - MARGEM_TOPO - MARGEM_INFERIOR;
const BASE = MARGEM_TOPO + ALTURA_DESENHO;
const LARGURA_MAXIMA_DA_COLUNA = 34;
/** Coluna de valor zero nao desenha barra: a linha de base ja marca o nivel zero. */
const ALTURA_MINIMA_DA_COLUNA = 2;
const ALTURA_DO_ROTULO = BASE + 14;
/**
 * A faixa de radio e um talapego colado na linha de base, dentro da caixa: uma faixa por
 * balde, nunca uma linha nova de lista. Ela nao acrescenta altura ao desenho, nao empurra
 * os rotulos do eixo e nao cria rolagem -- e aparece ate no balde em que nenhuma passagem
 * foi desenhada, que e justamente o balde em que o radio ficou desligado.
 */
const ALTURA_DA_FAIXA = 5;
const TOPO_DA_FAIXA = BASE - ALTURA_DA_FAIXA;
const X_DA_MARCA = MARGEM_ESQUERDA - 6;
/** Tamanho da letra do eixo em unidades do desenho, para o texto acompanhar a caixa. */
const FONTE_DO_ROTULO = 12;
/** Estimativa de largura por caractere: serve para o rotulo nunca sair da caixa. */
const LARGURA_DO_CHAR = FONTE_DO_ROTULO * 0.55;
const BORDEDA_SEGURA = 2;

export type AncoragemDoRotulo = 'start' | 'middle' | 'end';

export interface ColunaDoGrafico {
  x: number;
  y: number;
  width: number;
  height: number;
  valor: number;
  /** Rotulo curto do eixo x; vazio quando o rotulo nao cabe sem entulhar. */
  rotulo: string;
  /** Onde o texto do rotulo se ancora, sempre dentro da caixa. */
  xRotulo: number;
  ancoraRotulo: AncoragemDoRotulo;
}

export interface MarcaDoEixo {
  x: number;
  y: number;
  valor: number;
}

/** O talapego de um balde em que o Bluetooth ficou desligado enquanto a rede media. */
export interface FaixaDeRadio {
  x: number;
  width: number;
  y: number;
  height: number;
  minutos: number;
}

/**
 * Alvo de toque do nivel de cima: a banda de uma semana (no Mes) ou a coluna de um dia
 * (na Semana). Leva a ancora que o aparelho precisa para desenhar o nivel pedido, que e
 * sempre um instante vindo do proprio relatorio -- nunca uma data montada na tela.
 */
export interface AlvoDeToque {
  x: number;
  width: number;
  /** O nivel que o toque abre: a semana de uma banda do mes, ou o dia de uma coluna. */
  nivel: ReportPeriod;
  /** Instante dentro da unidade que o toque abre (domingo da semana ou meia-noite do dia). */
  ancora: number;
  /** Rotulo do primeiro balde do alvo, para o nome acessivel e o indicador do recorte. */
  inicio: string;
  /** Rotulo do ultimo balde do alvo; igual a `inicio` quando o alvo e um dia so. */
  fim: string;
  /** 0 = domingo, ... 6 = sabado. So vem quando o alvo e um dia. */
  diaDaSemana?: number;
}

export interface RecorteDoGrafico {
  /** Nivel aberto: define o que o toque faz e como o eixo e rotulado. */
  nivel: ReportPeriod;
  /** Ate onde o tempo ja passou; balde depois disso ainda nao aconteceu. */
  corte: number;
}

export interface GeometriaDoGrafico {
  largura: number;
  altura: number;
  base: number;
  /** Linha de base do eixo x, das margens do desenho. */
  linhaBase: { x1: number; x2: number; y: number };
  /** Grade do topo do eixo, com o numero que diz a escala. */
  linhaGrade: { x1: number; x2: number; y: number };
  marcaDoTopo: MarcaDoEixo;
  /** Altura da linha de texto do eixo x, abaixo da base. */
  linhaRotulo: number;
  /** A area limpa do desenho, entre as margens: onde banda futura e alvo de toque vivem. */
  areaDoDesenho: { x: number; y: number; width: number; height: number };
  colunas: ColunaDoGrafico[];
  /** Baldes em que o radio ficou desligado; vazia quando o aparelho nao trouxe essa leitura. */
  faixasRadio: FaixaDeRadio[];
  /**
   * Alvos de toque do nivel de cima: bandas de semana no Mes, colunas de dia na Semana,
   * nada no Dia. Vazia quando o aparelho ainda nao manda a semana de cada balde.
   */
  alvos: AlvoDeToque[];
  /** Coordenada x de cada muda de semana dentro do eixo, para o divisor da banda. */
  separadores: number[];
  /** Regiao do eixo cujo tempo ainda nao passou; nula quando o recorte ja aconteceu todo. */
  faixaFutura: { x: number; width: number } | null;
}

/**
 * A medida de cada fonte, uma por vez. O ponto do aparelho so traz a contagem da
 * fonte que foi pedida, entao somar as duas aqui seria inventar numero.
 */
export function valorDaFonte(ponto: CoveragePoint, fonte: CoverageSource): number {
  return fonte === 'BLUETOOTH' ? ponto.passagens : ponto.picoWifi;
}

/**
 * Topo do eixo arredondado para cima ate um passo legivel. O teto nunca fica
 * abaixo do maior valor, para a coluna mais alta caber no desenho.
 */
export function tetoDoEixo(valores: number[]): number {
  const maior = valores.reduce((acumulador, valor) => (valor > acumulador ? valor : acumulador), 0);
  if (maior <= 0) return 1;
  const ordem = Math.pow(10, Math.floor(Math.log10(maior)));
  const normalizado = maior / ordem;
  const passo = normalizado <= 1 ? 1 : normalizado <= 2 ? 2 : normalizado <= 5 ? 5 : 10;
  return passo * ordem;
}

/** Quantos baldes entre um rotulo de eixo e outro, para o eixo nao entulhar. */
export function passoDeRotulos(total: number): number {
  if (total <= 8) return 1;
  if (total <= 16) return 2;
  if (total <= 26) return 4;
  return 5;
}

/**
 * Rotulo curto do eixo x. O aparelho manda o Dia como "09:00 -0300" e o
 * Semana/Mes como "05/12": em ambos o que cabe no eixo e a parte antes do
 * primeiro espaco, e o fuso sai do desenho em vez de ocupar largura.
 */
export function rotuloDoEixo(rotulo: string): string {
  return rotulo.trim().split(' ')[0];
}

/**
 * Geometria das colunas dentro da caixa fixa. Nenhuma coluna sai da caixa: a
 * largura se reparte pela quantidade de baldes e a altura se limita ao teto do
 * eixo, entao o desenho cabe em qualquer largura de tela sem corte e sem rolagem.
 *
 * `desligadoPorBalde` e a leitura de radio na MESMA ordem de `pontos`, minuto cheio por
 * minuto de relatorio. Balde sem numero (array curto, ausente, ou aparelho que ainda nao
 * grava janela de radio) nao ganha faixa: ausencia de dado nao vira afirmacao de que o
 * radio ficou ligado a hora toda.
 *
 * `recorte` diz qual nivel do calendario esta aberto e ate onde o tempo ja passou. Sem ele
 * o grafico e o de sempre: colunas rotuladas pelo passo, nenhum alvo de toque.
 */
export function geometriaDoGrafico(
  pontos: CoveragePoint[],
  fonte: CoverageSource,
  desligadoPorBalde?: number[],
  recorte?: RecorteDoGrafico
): GeometriaDoGrafico {
  const valores = pontos.map((ponto) => valorDaFonte(ponto, fonte));
  const teto = tetoDoEixo(valores);
  const total = pontos.length;
  const larguraDaVaga = total > 0 ? LARGURA_DESENHO / total : LARGURA_DESENHO;
  const larguraDaColuna = Math.min(larguraDaVaga * 0.72, LARGURA_MAXIMA_DA_COLUNA);
  const passo = passoDeRotulos(total);
  // No Mes o eixo fala a lingua da loja: em vez de um rotulo a cada N colunas, o rotulo
  // abre cada semana, porque a primeira dobra do mes e contada em semanas.
  const bandas = recorte && recorte.nivel === 'MES' ? indicesDeAberturaDasSemanas(pontos) : [];
  const mostraRotulo = (indice: number): boolean => (bandas.length > 0
    ? bandas.indexOf(indice) >= 0
    : indice % passo === 0);

  const colunas = pontos.map((ponto, indice) => {
    const valor = valores[indice];
    const altura = valor > 0 ? Math.max(ALTURA_MINIMA_DA_COLUNA, (valor / teto) * ALTURA_DESENHO) : 0;
    const centro = MARGEM_ESQUERDA + larguraDaVaga * indice + larguraDaVaga / 2;
    const rotulo = mostraRotulo(indice) ? rotuloDoEixo(ponto.rotulo) : '';
    const metadeDoRotulo = (rotulo.length * LARGURA_DO_CHAR) / 2;
    let xRotulo = centro;
    let ancoraRotulo: AncoragemDoRotulo = 'middle';
    if (rotulo !== '' && centro + metadeDoRotulo > LARGURA_CAIXA - BORDEDA_SEGURA) {
      xRotulo = LARGURA_CAIXA - BORDEDA_SEGURA;
      ancoraRotulo = 'end';
    } else if (rotulo !== '' && centro - metadeDoRotulo < BORDEDA_SEGURA) {
      xRotulo = BORDEDA_SEGURA;
      ancoraRotulo = 'start';
    }
    return {
      x: centro - larguraDaColuna / 2,
      y: BASE - altura,
      width: larguraDaColuna,
      height: altura,
      valor,
      rotulo,
      xRotulo,
      ancoraRotulo
    };
  });

  return {
    largura: LARGURA_CAIXA,
    altura: ALTURA_CAIXA,
    base: BASE,
    linhaBase: { x1: MARGEM_ESQUERDA, y: BASE, x2: LARGURA_CAIXA - MARGEM_DIREITA },
    linhaGrade: { x1: MARGEM_ESQUERDA, y: MARGEM_TOPO, x2: LARGURA_CAIXA - MARGEM_DIREITA },
    marcaDoTopo: { x: X_DA_MARCA, y: MARGEM_TOPO + 4, valor: teto },
    linhaRotulo: ALTURA_DO_ROTULO,
    areaDoDesenho: { x: MARGEM_ESQUERDA, y: MARGEM_TOPO, width: LARGURA_DESENHO, height: ALTURA_DESENHO },
    colunas,
    faixasRadio: faixasRadio(colunas, desligadoPorBalde),
    alvos: alvosDeToque(pontos, recorte, larguraDaVaga),
    separadores: bandas.slice(1).map((indice) => MARGEM_ESQUERDA + larguraDaVaga * indice),
    faixaFutura: faixaFutura(pontos, recorte, larguraDaVaga)
  };
}

/** Indices que abrem uma semana calendario dentro do eixo: o primeiro dia de cada banda. */
export function indicesDeAberturaDasSemanas(pontos: CoveragePoint[]): number[] {
  const aberturas: number[] = [];
  pontos.forEach((ponto, indice) => {
    const anterior = indice > 0 ? pontos[indice - 1].inicioDaSemana : undefined;
    if (anterior === undefined || ponto.inicioDaSemana !== anterior) aberturas.push(indice);
  });
  return aberturas;
}

/**
 * O que um toque no grafico abre. No Mes, a banda inteira da semana (os baldes do mesmo
 * domingo) e um alvo so; na Semana, cada dia e um alvo; no Dia nao ha para onde descer.
 * A ancora entregue e o proprio domingo ou a propria meia-noite vindos do relatorio, entao
 * a tela nunca inventa uma data para pedir ao aparelho.
 */
export function alvosDeToque(
  pontos: CoveragePoint[],
  recorte: RecorteDoGrafico | undefined,
  larguraDaVaga: number
): AlvoDeToque[] {
  if (!recorte || recorte.nivel === 'DIA') return [];
  if (recorte.nivel === 'SEMANA') {
    return pontos.map((ponto, indice) => ({
      x: MARGEM_ESQUERDA + larguraDaVaga * indice,
      width: larguraDaVaga,
      nivel: 'DIA' as ReportPeriod,
      ancora: ponto.inicio,
      inicio: rotuloDoEixo(ponto.rotulo),
      fim: rotuloDoEixo(ponto.rotulo),
      diaDaSemana: ponto.diaDaSemana
    }));
  }
  return indicesDeAberturaDasSemanas(pontos).map((abertura, ordem, aberturas) => {
    const fimDaBanda = (aberturas[ordem + 1] ?? pontos.length) - 1;
    return {
      x: MARGEM_ESQUERDA + larguraDaVaga * abertura,
      width: larguraDaVaga * (fimDaBanda - abertura + 1),
      nivel: 'SEMANA' as ReportPeriod,
      ancora: pontos[abertura].inicioDaSemana,
      inicio: rotuloDoEixo(pontos[abertura].rotulo),
      fim: rotuloDoEixo(pontos[fimDaBanda].rotulo)
    };
  });
}

/** O pedaco do eixo cujo tempo ainda nao passou: coluna sem barra porque ainda nao houve dia. */
export function faixaFutura(
  pontos: CoveragePoint[],
  recorte: RecorteDoGrafico | undefined,
  larguraDaVaga: number
): { x: number; width: number } | null {
  if (!recorte) return null;
  const primeiro = pontos.findIndex((ponto) => ponto.inicio >= recorte.corte);
  if (primeiro < 0) return null;
  const x = MARGEM_ESQUERDA + larguraDaVaga * primeiro;
  const fim = MARGEM_ESQUERDA + larguraDaVaga * pontos.length;
  return { x, width: Math.min(fim, LARGURA_CAIXA - MARGEM_DIREITA) - x };
}

/**
 * Nenhum balde do eixo comecou ainda: a janela inteira esta a frente do instante que o
 * aparelho usou como corte. A mesma conta decide a sombra, a frase do grafico e a frase do
 * radio, para as tres dizerem a mesma coisa -- e para "sem amostra", que acusa a leitura, nunca
 * ser a resposta de um periodo que o calendario ainda nao entregou.
 */
export function periodoTodoFuturo(pontos: CoveragePoint[], corte: number | undefined): boolean {
  if (corte === undefined || pontos.length === 0) return false;
  return pontos.every((ponto) => ponto.inicio >= corte);
}

/**
 * A janela desenhada e a janela de agora do seu nivel? Compara o instante de referencia que o
 * proprio relatorio devolve com as bordas do eixo: a meia-noite de abertura pertence ao dia, a
 * de fechamento ja e o dia seguinte, e nenhuma data se monta na tela.
 */
export function recorteDeAgora(pontos: CoveragePoint[], corte: number | undefined): boolean {
  if (corte === undefined || pontos.length === 0) return false;
  return pontos[0].inicio <= corte && corte < pontos[pontos.length - 1].fim;
}

/**
 * O talapego do relogio de radio, balde a balde. A faixa herda o x e a largura da coluna
 * correspondente -- e a unica forma de amarrar o Trecho desligado ao numero de cima sem
 * inventar uma segunda escala horizontal -- e nunca sai da caixa porque fica colada na
 * linha de base, dentro da area de desenho.
 */
export function faixasRadio(colunas: ColunaDoGrafico[], desligadoPorBalde?: number[]): FaixaDeRadio[] {
  const faixas: FaixaDeRadio[] = [];
  if (!desligadoPorBalde || desligadoPorBalde.length === 0) {
    return faixas;
  }
  colunas.forEach((coluna, indice) => {
    const minutos = desligadoPorBalde[indice];
    if (typeof minutos === 'number' && minutos > 0) {
      faixas.push({
        x: coluna.x,
        width: coluna.width,
        y: TOPO_DA_FAIXA,
        height: ALTURA_DA_FAIXA,
        minutos
      });
    }
  });
  return faixas;
}