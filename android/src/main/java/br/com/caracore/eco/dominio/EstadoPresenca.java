// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * Estado em que a maquina de histerese coloca uma tag dentro de uma zona.
 *
 * AUSENTE ----------- CANDIDATO_ENTRADA --------- PRESENTE
 *   (nada visto)        (amostras DENTRO se       (dentro, contando
 *                       acumulando, ainda nao      o relogio de residencia)
 *                       virou entrada)                   |
 *                                                        | amostras FORA
 *                                                        v
 *   AUSENTE <---- SAIDA confirmada <------------- CANDIDATO_SAIDA
 *                                                        ^
 *                                                        |
 *   PERDIDO (sem amostra alguma por um tempo) ----------+
 *
 * PERDIDO e o estado honesto: o sinal parou de chegar, e ausencia de amostra
 * nao prova saida. A sessao continua aberta e o operador e chamado a decidir.
 */
public enum EstadoPresenca {
    AUSENTE,
    CANDIDATO_ENTRADA,
    PRESENTE,
    CANDIDATO_SAIDA,
    PERDIDO;

    /** Contabiliza no inventario atual da area? */
    public boolean contaComoPresente() {
        return this == PRESENTE || this == CANDIDATO_SAIDA || this == PERDIDO;
    }

    public boolean estaEsperandoOperador() {
        return this == PERDIDO;
    }
}
