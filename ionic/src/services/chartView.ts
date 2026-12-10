import type { CoveragePoint, CoverageSource } from './ecoCoverage';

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
  colunas: ColunaDoGrafico[];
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
 */
export function geometriaDoGrafico(
  pontos: CoveragePoint[],
  fonte: CoverageSource
): GeometriaDoGrafico {
  const valores = pontos.map((ponto) => valorDaFonte(ponto, fonte));
  const teto = tetoDoEixo(valores);
  const total = pontos.length;
  const larguraDaVaga = total > 0 ? LARGURA_DESENHO / total : LARGURA_DESENHO;
  const larguraDaColuna = Math.min(larguraDaVaga * 0.72, LARGURA_MAXIMA_DA_COLUNA);
  const passo = passoDeRotulos(total);

  const colunas = pontos.map((ponto, indice) => {
    const valor = valores[indice];
    const altura = valor > 0 ? Math.max(ALTURA_MINIMA_DA_COLUNA, (valor / teto) * ALTURA_DESENHO) : 0;
    const centro = MARGEM_ESQUERDA + larguraDaVaga * indice + larguraDaVaga / 2;
    const rotulo = indice % passo === 0 ? rotuloDoEixo(ponto.rotulo) : '';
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
    colunas
  };
}