// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/** Transicoes que a maquina de histerese pode emitir. */
public enum TipoTransicao {
    /** Abertura de presenca: prova suficiente de que a tag esta na zona. */
    ENTRADA,
    /** Fechamento de presenca: janela de saida cumprida ate o fim. */
    SAIDA,
    /** As amostras pararam de chegar. Nao e saida, e buraco de observacao. */
    PERDA,
    /** O sinal voltou depois de uma perda. A sessao antiga segue a mesma. */
    RECUPERACAO,
    /** O operador resolveu manualmente o que o sinal nao resolveu. */
    AJUSTE_MANUAL,
    /** Nada aconteceu. Existe para o registro dizer "processado, sem efeito". */
    NENHUMA
}
