// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * Um disparo de alerta, com a conta que o gerou. Guarda o limite e o observado
 * em vez de so a fracao, porque a discussao depois e sempre "por que essa unidade
 * apitou", e a resposta tem de sair do banco, nao da memoria de alguem.
 */
public final class Alerta {

    /** O que limiteMs/observadoMs significam: tempo, ou contagem de lugares. */
    public static final String UNIDADE_TEMPO = "tempo";
    public static final String UNIDADE_LUGARES = "lugares";

    private final String codigoRegra;
    private final String rotuloRegra;
    private final NivelAlerta nivel;
    private final String identificadorAlvo;
    private final String rotuloAlvo;
    private final long limiteMs;
    private final long observadoMs;
    private final double fracao;
    private final long disparadoEm;
    private final boolean som;
    private final boolean vibracao;
    private final String unidade;

    private long reconhecidoEm = -1L;
    private String reconhecidoPor;
    private long resolvidoEm = -1L;

    public Alerta(String codigoRegra, String rotuloRegra, NivelAlerta nivel, String identificadorAlvo,
            String rotuloAlvo, long limiteMs, long observadoMs, long disparadoEm, boolean som, boolean vibracao) {
        this(codigoRegra, rotuloRegra, nivel, identificadorAlvo, rotuloAlvo, limiteMs, observadoMs, disparadoEm,
                som, vibracao, UNIDADE_TEMPO);
    }

    public Alerta(String codigoRegra, String rotuloRegra, NivelAlerta nivel, String identificadorAlvo,
            String rotuloAlvo, long limiteMs, long observadoMs, long disparadoEm, boolean som, boolean vibracao,
            String unidade) {
        this.codigoRegra = codigoRegra;
        this.rotuloRegra = rotuloRegra;
        this.nivel = nivel;
        this.identificadorAlvo = identificadorAlvo;
        this.rotuloAlvo = rotuloAlvo;
        this.limiteMs = limiteMs;
        this.observadoMs = observadoMs;
        this.fracao = limiteMs > 0L ? (double) observadoMs / (double) limiteMs : 0.0;
        this.disparadoEm = disparadoEm;
        this.som = som;
        this.vibracao = vibracao;
        this.unidade = unidade == null ? UNIDADE_TEMPO : unidade;
    }

    public void reconhecer(long agora, String quem) {
        reconhecidoEm = agora;
        reconhecidoPor = quem;
    }

    /** A unidade foi liberada, o operador fechou, o sinal voltou: o alerta morre aqui. */
    public void resolver(long agora) {
        resolvidoEm = agora;
    }

    public boolean estaAberto() {
        return resolvidoEm < 0L;
    }

    public boolean foiReconhecido() {
        return reconhecidoEm >= 0L;
    }

    public String codigoRegra() {
        return codigoRegra;
    }

    public String rotuloRegra() {
        return rotuloRegra;
    }

    public NivelAlerta nivel() {
        return nivel;
    }

    public String identificadorAlvo() {
        return identificadorAlvo;
    }

    public String rotuloAlvo() {
        return rotuloAlvo;
    }

    public long limiteMs() {
        return limiteMs;
    }

    public long observadoMs() {
        return observadoMs;
    }

    public double fracao() {
        return fracao;
    }

    public long disparadoEm() {
        return disparadoEm;
    }

    public long reconhecidoEm() {
        return reconhecidoEm;
    }

    public String reconhecidoPor() {
        return reconhecidoPor;
    }

    public long resolvidoEm() {
        return resolvidoEm;
    }

    public String unidade() {
        return unidade;
    }

    public boolean tocaSom() {
        return som && nivel.pedeSom();
    }

    /** O que a regra pedia de vibracao no momento do disparo, sem filtro de nivel. */
    public boolean vibracao() {
        return vibracao;
    }

    public String textoCurto() {
        if (nivel == NivelAlerta.REVISAO) {
            return rotuloAlvo + ": sem sinal ha " + FormatadorTempo.deMs(observadoMs) + ", confirmar saida";
        }
        if (UNIDADE_LUGARES.equals(unidade)) {
            return rotuloAlvo + " com " + observadoMs + " de " + limiteMs + " lugares ("
                    + Math.round(fracao * 100.0) + "%)";
        }
        return rotuloAlvo + " ha " + FormatadorTempo.deMs(observadoMs) + " (limite "
                + FormatadorTempo.deMs(limiteMs) + ", " + Math.round(fracao * 100.0) + "%)";
    }

    @Override
    public String toString() {
        return "Alerta{" + codigoRegra + " " + nivel + " alvo=" + identificadorAlvo + " " + textoCurto()
                + (resolvidoEm >= 0L ? " resolvido" : "") + "}";
    }
}
