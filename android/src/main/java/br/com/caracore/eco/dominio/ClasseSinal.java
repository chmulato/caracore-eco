// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * Classificacao de uma amostra de RSSI contra os dois limiares da zona.
 *
 * O ponto central do modulo: entre o limiar de entrada e o de saida existe uma
 * faixa morta (banda de histerese). Enquanto o sinal estiver nela, o estado nao
 * muda. E isso que impede uma oscilacao momentanea de virar saida falsa.
 */
public enum ClasseSinal {
    /** RSSI >= limiar de entrada. Evidencia de presenca. */
    DENTRO,
    /** limiar de saida <= RSSI < limiar de entrada. Nao decide nada. */
    FAIXA,
    /** RSSI < limiar de saida. Evidencia de ausencia. */
    FORA,
    /**
     * RSSI abaixo do piso do receptor. Pilha de radio devolve -120 quando nao
     * mediu nada de verdade, e isso nao pode virar evidencia de ausencia:
     * nem conta, nem sustenta a deriva de saida.
     */
    RUIDO;

    /** Conta como evidencia de que a tag nao esta mais aqui. */
    public boolean corroboraAusencia() {
        return this == FORA || this == FAIXA;
    }

    /**
     * Classifica a amostra. Limiares em dBm (negativos): rssiEntrada tipicamente
     * -68, rssiSaida tipicamente -84. A saida precisa ser mais baixa que a
     * entrada, senao o disparador vira oscilador.
     */
    public static ClasseSinal de(int rssi, int rssiEntrada, int rssiSaida) {
        if (rssi >= rssiEntrada) {
            return DENTRO;
        }
        if (rssi < rssiSaida) {
            return FORA;
        }
        return FAIXA;
    }
}
