// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.comum;

/**
 * Toda recusa do cartao de convite sai por aqui, com o motivo em linguagem de
 * loja e o campo que doeu.
 *
 * Por que uma excecao propria, se o cartao nao baixa nada nem abre soquete: o
 * unico perigo real de um convite e o endereco. Um texto colado de fora, um host
 * com o nome da casa grudado em outra coisa (`cso.caracore.com.br.alguem.com`) ou
 * um `http` do lado errado da rede chegam a tela pela mesma maquina de escrever
 * que os enderecos legitimos. Recusa nomeada e o que permite a cartilha morder o
 * caso em vez de so registrar que "algo falhou".
 *
 * O texto nunca traz conteudo de pagina, caminho de arquivo nem segredo: traz o
 * campo e o esperado. Ele pode parar na tela do lojista e no registro do aparelho
 * sem virar vazamento.
 */
public class RecusaConvite extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** O campo do convite que falhou, para a tela apontar onde doeu. */
    private final String campo;

    public RecusaConvite(String motivo) {
        this(motivo, "");
    }

    public RecusaConvite(String motivo, String campo) {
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
