// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import type { ProfileSurvey, SourceProfile } from './ecoCoverage';
import { estaAlterado } from './calibragemState';
import type { CalibrationEdits } from './calibragemState';

/**
 * O que a tela de perfil por fonte mostra e o que ela manda gravar.
 *
 * Vale o que esta escrito em calibragemState.ts e nao se repete aqui: chao, teto e motivo de cada
 * numero chegam do aparelho (PerfilDeCalibragem.java), e este arquivo so organiza a resposta. Uma
 * faixa reescada na interface deixaria a loja gravar um numero que a ponte serial nao aguenta
 * enquanto a cartilha de mesa, que so ve o dominio, continuaria verde.
 *
 * O lote vai por fonte de proposito. O aparelho recusa um numero fora da faixa devolvendo a lista
 * inteira sem tocar no disco, entao misturar duas fontes num pedido so faria uma escolha errada em
 * uma desfazer a outra -- e "restaurar o padrao", "usar a sondagem" e "jogar fora" ja sao pedidos
 * de uma fonte so na porta do aparelho.
 */

/**
 * As fontes que a tela mostra, na ordem que o aparelho as trouxe.
 *
 * Um APK mais velho devolve o painel sem `perfis`; a pagina diz isso em vez de abrir uma aba
 * vazia. Fonte nova aparece com o nome que o proprio aparelho escreveu -- a tela nao enumera
 * quatro palavras porque senao perfil novo sumiria da loja por causa de uma lista velha.
 */
export function perfisNaTela(perfis: SourceProfile[] | undefined): SourceProfile[] {
  return Array.isArray(perfis) ? perfis : [];
}

/** A aba aberta que ainda existe no painel: fonte que sumiu do disco cai na primeira da lista. */
export function perfilDaTela(perfis: SourceProfile[], aberta: string): SourceProfile | undefined {
  for (const perfil of perfis) {
    if (perfil.fonte === aberta) return perfil;
  }
  return perfis.length > 0 ? perfis[0] : undefined;
}

/**
 * O pacote de escrita desta fonte: so o que a loja tocou.
 *
 * Chave de outra fonte, de calibragem de radio ou inventada pela pagina nao entra por aqui: ela
 * desceria na porta do perfil e o dominio a recusaria, levando o lote inteiro junto.
 */
export function mudancasDoPerfil(
  perfis: SourceProfile[],
  fonte: string,
  edits: CalibrationEdits
): Record<string, string> {
  const pedidos: Record<string, string> = {};
  const perfil = perfilDaTela(perfis, fonte);
  if (!perfil || perfil.fonte !== fonte) return pedidos;
  for (const linha of perfil.linhas) {
    if (estaAlterado(linha, edits)) pedidos[linha.chave] = (edits[linha.chave] || '').trim();
  }
  return pedidos;
}

/** Ha o que gravar nesta fonte? Os botoes da aba obedecem a esta resposta, nao a outra. */
export function temAlteracaoNoPerfil(
  perfis: SourceProfile[],
  fonte: string,
  edits: CalibrationEdits
): boolean {
  return Object.keys(mudancasDoPerfil(perfis, fonte, edits)).length > 0;
}

/**
 * Ha nesta fonte ajuste gravado pela loja? O restaurar da folha inteira so acende com esta
 * resposta: numa fonte recem-saida de fabrica o pedido nao teria chave nenhuma para apagar e a
 * tela so diria "Nada foi apagado" depois de uma ida ao aparelho. E a mesma pergunta que a
 * calibragem faz linha a linha antes de acender a tecla de voltar ao padrao.
 */
export function fonteTemAjuste(perfil: SourceProfile | undefined): boolean {
  return !!perfil && perfil.linhas.some((linha) => linha.ajustada);
}

/** Ha foto e os numeros dela ainda conferem com o disco de hoje: o "usar" tem o que usar. */
export function sondagemUsavel(foto: ProfileSurvey | undefined): boolean {
  return !!foto && foto.guardada && foto.aplicavel;
}

/**
 * Existe foto, mas algum vizinho mudou desde que a sonda rodou. A tecla fica apagada com esta
 * palavra ao lado: sem ela a loja le "nao ha sondagem" onde houve uma, e a diferenca e o que
 * decide apertar de novo ou nao.
 */
export function sondagemSuperada(foto: ProfileSurvey | undefined): boolean {
  return !!foto && foto.guardada && !foto.aplicavel;
}
