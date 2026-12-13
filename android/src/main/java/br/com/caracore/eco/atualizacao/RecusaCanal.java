// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

/**
 * Toda recusa do canal de atualizacao sai por aqui, com o motivo em linguagem
 * de loja.
 *
 * Por que uma excecao propria: o codigo que mostra a tela precisa poder dizer
 * "o aviso de versao nova nao veio certo" sem confundir com "o aparelho nao tem
 * rede" e sem forcar o chamador a tratar dez casos um por um. Uma excecao
 * nomeada tambem e o que permite ao instrumento de bancada conferir a frase, e
 * nao apenas o fato de que algo falhou: recusa generica esconde bug de parsing.
 *
 * O texto nunca traz segredo, chave, caminho de arquivo ou conteudo integral do
 * manifesto: traz o campo e o motivo. Ele pode parar na tela do lojista e no
 * registro do aparelho sem virar vazamento.
 */
public class RecusaCanal extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** O campo do manifesto que falhou, para a tela apontar onde doeu. */
    private final String campo;

    public RecusaCanal(String motivo) {
        this(motivo, "");
    }

    public RecusaCanal(String motivo, String campo) {
        super(motivo);
        this.campo = campo == null ? "" : campo;
    }

    public String campo() {
        return campo;
    }

    @Override
    public String toString() {
        return campo.length() > 0 ? "recusa[" + campo + "]: " + getMessage() : "recusa: " + getMessage();
    }
}
