// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * Pedaco do tempo de residencia passado dentro de uma zona.
 *
 * Aplicacao direta da equacao geral do TCC (secao 4.5): o tempo de residencia
 * do cliente e a soma dos tempos gastos em cada etapa do processo. O simulador
 * sorteia esses tempos; o Eco os mede. Cada zona de tipo PONTO (fila do balcao,
 * balanca, caixa, atendimento) vira um termo da equacao, e a soma dos segmentos tem de
 * bater com T_res = saida - entrada.
 */
public final class SegmentoResidencia {

    private final String codigoZona;
    private final String rotuloZona;
    private long inicioEm;
    private long fimEm;

    public SegmentoResidencia(String codigoZona, String rotuloZona, long inicioEm) {
        this.codigoZona = codigoZona;
        this.rotuloZona = rotuloZona;
        this.inicioEm = inicioEm;
        this.fimEm = -1;
    }

    public void fecharEm(long instante) {
        if (instante < inicioEm) {
            throw new IllegalArgumentException("segmento fechado antes de abrir: " + instante + " < " + inicioEm);
        }
        fimEm = instante;
    }

    public boolean estaAberto() {
        return fimEm < 0;
    }

    public long duracaoMs(long agora) {
        long fim = fimEm < 0 ? agora : fimEm;
        return Math.max(0L, fim - inicioEm);
    }

    public String codigoZona() {
        return codigoZona;
    }

    public String rotuloZona() {
        return rotuloZona;
    }

    public long inicioEm() {
        return inicioEm;
    }

    public long fimEm() {
        return fimEm;
    }

    @Override
    public String toString() {
        return rotuloZona + "[" + inicioEm + ".." + (fimEm < 0 ? "aberto" : String.valueOf(fimEm)) + "]";
    }
}
