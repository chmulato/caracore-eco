// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import type { CalibrationRow, CoverageDashboard } from './ecoCoverage';

/**
 * O que a tela de calibragem mostra e o que ela manda gravar.
 *
 * A faixa de cada numero mora no aparelho (CalibragemDosRadios.java, PerfilDeSinalUsb.java),
 * e este arquivo so organiza o que veio na resposta: agrupa por bloco, sabe qual campo ja foi
 * mexido e monta o pacote de escrita. Nada aqui escreve um teto nem um chao, porque uma faixa
 * reescada na interface seria a loja gravando um numero que o radio nao aguenta -- e a
 * cartilha de mesa, que so ve o dominio, continuaria verde.
 *
 * Os blocos que a pagina conhece sao quatro. Um bloco novo que o aparelho venha a mandar nao
 * desaparece da tela: ele aparece no fim, com o nome que o proprio aparelho trouxe, para a
 * calibragem ganhar uma alavanca sem exigir uma versao nova do painel aberto.
 */

export type KnownCalibrationBlock = 'ble' | 'wifi' | 'classico' | 'audio';

export type BlockTitleKey =
  | 'calibragem.bloco.ble'
  | 'calibragem.bloco.wifi'
  | 'calibragem.bloco.classico'
  | 'calibragem.bloco.audio';

export type BlockHintKey =
  | 'calibragem.dica.ble'
  | 'calibragem.dica.wifi'
  | 'calibragem.dica.classico'
  | 'calibragem.dica.audio';

export interface CalibrationBlock {
  chave: string;
  /** Null quando o bloco veio de um aparelho mais novo que esta tela: o titulo e o nome local. */
  tituloKey: BlockTitleKey | null;
  dicaKey: BlockHintKey | null;
  linhas: CalibrationRow[];
}

/** A ordem de leitura da pagina: a leitura principal, a rede, o que so ajuda, o que e extra. */
const ORDEM_DOS_BLOCOS: KnownCalibrationBlock[] = ['ble', 'wifi', 'classico', 'audio'];

const TITULOS: Record<KnownCalibrationBlock, BlockTitleKey> = {
  ble: 'calibragem.bloco.ble',
  wifi: 'calibragem.bloco.wifi',
  classico: 'calibragem.bloco.classico',
  audio: 'calibragem.bloco.audio'
};

const DICAS: Record<KnownCalibrationBlock, BlockHintKey> = {
  ble: 'calibragem.dica.ble',
  wifi: 'calibragem.dica.wifi',
  classico: 'calibragem.dica.classico',
  audio: 'calibragem.dica.audio'
};

export type CalibrationEdits = Readonly<Record<string, string>>;

function knownBlock(chave: string): chave is KnownCalibrationBlock {
  return (ORDEM_DOS_BLOCOS as string[]).indexOf(chave) >= 0;
}

/** Agrupa as linhas que o aparelho mandou, na ordem da pagina, sem perder nenhuma. */
export function blocosDaCalibragem(linhas: CalibrationRow[] | undefined): CalibrationBlock[] {
  const grupos: { chave: string; linhas: CalibrationRow[] }[] = [];
  for (const linha of linhas || []) {
    let grupo: { chave: string; linhas: CalibrationRow[] } | undefined;
    for (const candidato of grupos) {
      if (candidato.chave === linha.bloco) grupo = candidato;
    }
    if (!grupo) {
      grupo = { chave: linha.bloco, linhas: [] };
      grupos.push(grupo);
    }
    grupo.linhas.push(linha);
  }
  const blocos: CalibrationBlock[] = [];
  for (const ordem of ORDEM_DOS_BLOCOS) {
    const grupo = grupos.find((candidato) => candidato.chave === ordem);
    if (grupo) blocos.push({ chave: ordem, tituloKey: TITULOS[ordem], dicaKey: DICAS[ordem], linhas: grupo.linhas });
  }
  for (const grupo of grupos) {
    if (!knownBlock(grupo.chave)) {
      blocos.push({ chave: grupo.chave, tituloKey: null, dicaKey: null, linhas: grupo.linhas });
    }
  }
  return blocos;
}

/** O que esta escrito na caixa: o numero do disco, ou o que a loja digitou por cima. */
export function textoNaCaixa(linha: CalibrationRow, edits: CalibrationEdits): string {
  const editado = edits[linha.chave];
  return editado === undefined ? String(linha.valor) : editado;
}

/** Linha a linha: o que foi tocado de fato, ignorando quem reabriu o mesmo numero. */
export function estaAlterado(linha: CalibrationRow, edits: CalibrationEdits): boolean {
  const editado = edits[linha.chave];
  return editado !== undefined && editado.trim() !== String(linha.valor);
}

export function temAlteracao(linhas: CalibrationRow[], edits: CalibrationEdits): boolean {
  for (const linha of linhas) {
    if (estaAlterado(linha, edits)) return true;
  }
  return false;
}

/**
 * O pacote de escrita: so o que mudou, sempre como texto.
 *
 * Um campo intocado nao entra no lote. Mandar os nove de cada vez reescreveria no disco o
 * padrao da casa em cada aparelho que nunca calibrou, e a tela passaria a dizer "ajuste da
 * loja" numa linha que ninguem tocou.
 */
export function mudancasParaGravar(linhas: CalibrationRow[], edits: CalibrationEdits): Record<string, string> {
  const pedidos: Record<string, string> = {};
  for (const linha of linhas) {
    if (estaAlterado(linha, edits)) pedidos[linha.chave] = (edits[linha.chave] || '').trim();
  }
  return pedidos;
}

/** "Voltar ao padrao" grava o numero da casa: a linha continua no disco, com a loja atras dela. */
export function padraoDaLinha(linha: CalibrationRow): string {
  return String(linha.padrao);
}

/** Campo numerico para tempo, frequencia e altura; botao para o unico liga/desliga. */
export function tipoDeCampo(linha: CalibrationRow): 'numero' | 'botao' {
  return linha.ligado ? 'botao' : 'numero';
}

/**
 * A tela so tem o que mostrar quando o aparelho manda as linhas. Um APK mais velho devolve o
 * painel sem `calibragem`, e a pagina diz isso em vez de abrir nove campos vazios.
 */
export function painelPronto(dashboard: CoverageDashboard | null): boolean {
  return !!dashboard && Array.isArray(dashboard.calibragem) && dashboard.calibragem.length > 0;
}
