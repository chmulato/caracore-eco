// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * Resultado de uma decisao da maquina de histerese.
 *
 * A distincao que importa para a contabilidade:
 * - instanteFato: o melhor palpite de quando a pessoa entrou ou saiu de verdade.
 * - instanteDecisao: quando o app teve coragem de afirmar.
 * A duracao de residencia usa instanteFato. O atraso entre os dois e metrica
 * de qualidade do detector, e o que o operador ve na tela de sintonia.
 */
public final class Transicao {

    private final String chaveSerie;
    private final TipoTransicao tipo;
    private final long instanteFato;
    private final long instanteDecisao;
    private final Confianca confianca;
    private final String motivo;
    private final int amostrasDentro;
    private final int amostrasFora;

    /** A ultima medida de sinal da serie, ou {@code null} quando a serie nunca mediu sinal. */
    private final Integer rssiUltimo;
    private final Tecnologia tecnologia;

    public Transicao(String chaveSerie, TipoTransicao tipo, long instanteFato, long instanteDecisao,
            Confianca confianca, String motivo, int amostrasDentro, int amostrasFora, Integer rssiUltimo,
            Tecnologia tecnologia) {
        this.chaveSerie = chaveSerie;
        this.tipo = tipo;
        this.instanteFato = instanteFato;
        this.instanteDecisao = instanteDecisao;
        this.confianca = confianca;
        this.motivo = motivo;
        this.amostrasDentro = amostrasDentro;
        this.amostrasFora = amostrasFora;
        this.rssiUltimo = rssiUltimo;
        this.tecnologia = tecnologia;
    }

    public static Transicao nenhuma(String chaveSerie, long instante, String motivo) {
        return new Transicao(chaveSerie, TipoTransicao.NENHUMA, instante, instante, Confianca.ESTREITA,
                motivo, 0, 0, null, Tecnologia.BLE);
    }

    /** A maquina so afirma depois de acumular; o fato aconteceu antes. */
    public long atrasoConfirmacaoMs() {
        return instanteDecisao - instanteFato;
    }

    public String chaveSerie() {
        return chaveSerie;
    }

    public TipoTransicao tipo() {
        return tipo;
    }

    public long instanteFato() {
        return instanteFato;
    }

    public long instanteDecisao() {
        return instanteDecisao;
    }

    public Confianca confianca() {
        return confianca;
    }

    public String motivo() {
        return motivo;
    }

    public int amostrasDentro() {
        return amostrasDentro;
    }

    public int amostrasFora() {
        return amostrasFora;
    }

    public Integer rssiUltimo() {
        return rssiUltimo;
    }

    public Tecnologia tecnologia() {
        return tecnologia;
    }

    @Override
    public String toString() {
        return tipo + " " + chaveSerie + " em " + instanteFato + " (dito em " + instanteDecisao
                + ", atraso " + atrasoConfirmacaoMs() + " ms, " + confianca + ", " + motivo + ")";
    }
}
