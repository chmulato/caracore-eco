// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * O que a tag representa. E a escolha que mantém o app dentro da LGPD: o
 * identificador que circula no sistema e um objeto fisico (mesa, comanda,
 * cartao), nunca um nome de pessoa.
 */
public enum UnidadeSessao {
    /** Tag fixa em uma mesa. Uma sessao = essa mesa ocupada. */
    MESA("mesa"),
    /** Tag/pulseira/cartao entregue junto com a comanda numerada. */
    COMANDA("comanda"),
    /**
     * Cartao emprestado e devolvido na portaria. Continua anonimo enquanto o
     * app nao tiver nenhuma tabela ligando o codigo a um cliente.
     */
    CARTAO("cartao"),
    /** Uso generico de area tecnica (corredor, estoque). Nao vira sessao de cliente. */
    OBJETO("objeto");

    private final String rotulo;

    UnidadeSessao(String rotulo) {
        this.rotulo = rotulo;
    }

    public String rotulo() {
        return rotulo;
    }

    public static UnidadeSessao de(String valor) {
        if (valor == null) {
            return MESA;
        }
        for (UnidadeSessao u : values()) {
            if (u.name().equalsIgnoreCase(valor.trim())) {
                return u;
            }
        }
        return MESA;
    }
}
