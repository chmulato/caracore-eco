// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * Qualidade de um registro de entrada ou saida. Vai escrito no banco e é o
 * filtro que separa "o que eu vi" de "o que eu chutei".
 */
public enum Confianca {
    /** Operador marcou na tela. Não entra em estatistica como estimativa: é fato. */
    MANUAL("marcado pelo operador"),
    /** Muitas amostras dentro da janela, varios leitores de acordo. */
    ALTA("confirmado por varias amostras"),
    /** Só o minimo exigido pela janela. O fato mais comum em regime normal. */
    ESTREITA("confirmado no minimo da janela"),
    /** Janela cumprida, mas com banda de sinal neutra no meio do caminho. */
    BAIXA("confirmado com sinal oscilando"),
    /**
     * Fechamento por inferencia depois de perda de sinal prolongada. So existe
     * se a politica de fechamento inferido estiver ligada, e por padrao o
     * gestor de turno exclui esses registros da media.
     */
    INFERIDA("estimado apos perda de sinal");

    private final String descricao;

    Confianca(String descricao) {
        this.descricao = descricao;
    }

    public String descricao() {
        return descricao;
    }

    /** Entra na media do turno? Inferida é suspeita por construcao. */
    public boolean contaParaEstatistica() {
        return this != INFERIDA;
    }
}
