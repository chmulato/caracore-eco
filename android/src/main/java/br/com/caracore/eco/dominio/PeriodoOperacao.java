// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * Um periodo de operacao (almoco, jantar) com o limite de residencia dele.
 *
 * O limite mora aqui, e nao na zona, porque a mesma unidade no mesmo recinto tem
 * expectativa diferente as 12h e as 20h: o TCC modela tempo de refeicao como
 * distribuicao por contexto, e o alerta precisa acompanhar o contexto.
 *
 * Turno que atravessa a meia-noite (jantar ate 01:00) e tratado sem truque: se
 * o fim e numericamente menor que o inicio, a janela fecha no dia seguinte.
 */
public final class PeriodoOperacao {

    private final String codigo;
    private final String rotulo;
    private final int minutoInicio;
    private final int minutoFim;
    private final long limiteResidenciaMs;
    private final String codigoZona;
    private final int capacidadeDeLugares;
    private final boolean ativo;

    public PeriodoOperacao(String codigo, String rotulo, int minutoInicio, int minutoFim, long limiteResidenciaMs,
            String codigoZona, int capacidadeDeLugares, boolean ativo) {
        if (minutoInicio < 0 || minutoInicio > 1439 || minutoFim < 0 || minutoFim > 1439) {
            throw new IllegalArgumentException("turno fora do dia: " + rotulo);
        }
        if (minutoInicio == minutoFim) {
            throw new IllegalArgumentException("turno com inicio igual ao fim (" + rotulo
                    + ") cobriria o dia inteiro; use dois turnos");
        }
        if (limiteResidenciaMs <= 0L) {
            throw new IllegalArgumentException("limite de residencia precisa ser positivo: " + limiteResidenciaMs);
        }
        this.codigo = codigo;
        this.rotulo = rotulo;
        this.minutoInicio = minutoInicio;
        this.minutoFim = minutoFim;
        this.limiteResidenciaMs = limiteResidenciaMs;
        this.codigoZona = codigoZona == null || codigoZona.trim().isEmpty() ? null : codigoZona.trim();
        this.capacidadeDeLugares = capacidadeDeLugares;
        this.ativo = ativo;
    }

    /** Almoco classico: 11:00 as 14:30, 45 min de teto por unidade no recinto. */
    public static PeriodoOperacao almocoPadrao() {
        return new PeriodoOperacao("ALMOCO", "Almoco", 11 * 60, 14 * 60 + 30, 45 * 60_000L, null, 60, true);
    }

    /** Jantar: 18:30 as 22:30, 75 min. O turno da noite segura mais tempo por projeto. */
    public static PeriodoOperacao jantarPadrao() {
        return new PeriodoOperacao("JANTAR", "Jantar", 18 * 60 + 30, 22 * 60 + 30, 75 * 60_000L, null, 60, true);
    }

    public boolean atravessaMeiaNoite() {
        return minutoFim <= minutoInicio;
    }

    public boolean contem(long instante) {
        if (!ativo) {
            return false;
        }
        int minuto = FormatadorTempo.minutoDoDia(instante);
        if (atravessaMeiaNoite()) {
            return minuto >= minutoInicio || minuto < minutoFim;
        }
        return minuto >= minutoInicio && minuto < minutoFim;
    }

    /**
     * Janela [inicio, fim) em epoch ms do periodo que contem o instante. Para o
     * turno que atravessa a madrugada, o inicio e do dia anterior.
     */
    public long[] janelaEm(long instante) {
        long inicioDoDia = FormatadorTempo.deMinutoDoDia(0, instante);
        long inicio = inicioDoDia + minutoInicio * 60_000L;
        long fim = inicioDoDia + minutoFim * 60_000L;
        if (atravessaMeiaNoite()) {
            int minuto = FormatadorTempo.minutoDoDia(instante);
            if (minuto >= minutoInicio) {
                fim = inicioDoDia + 24L * 60L * 60_000L + minutoFim * 60_000L;
            } else {
                inicio = inicioDoDia - 24L * 60L * 60_000L + minutoInicio * 60_000L;
            }
        }
        return new long[] { inicio, fim };
    }

    /** O periodo vale para esta zona? Zona nula significa "todas as areas". */
    public boolean seAplicaA(String zonaDaSessao) {
        return codigoZona == null || codigoZona.equals(zonaDaSessao);
    }

    public String codigo() {
        return codigo;
    }

    public String rotulo() {
        return rotulo;
    }

    public int minutoInicio() {
        return minutoInicio;
    }

    public int minutoFim() {
        return minutoFim;
    }

    public long limiteResidenciaMs() {
        return limiteResidenciaMs;
    }

    public String codigoZona() {
        return codigoZona;
    }

    public int capacidadeDeLugares() {
        return capacidadeDeLugares;
    }

    public boolean ativo() {
        return ativo;
    }

    public String horarioTexto() {
        return FormatadorTempo.rotuloDeMinuto(minutoInicio) + "-" + FormatadorTempo.rotuloDeMinuto(minutoFim);
    }

    @Override
    public String toString() {
        return "PeriodoOperacao{" + codigo + " " + horarioTexto() + " limite="
                + FormatadorTempo.deMs(limiteResidenciaMs) + " zona=" + (codigoZona == null ? "todas" : codigoZona)
                + (ativo ? "" : " INATIVO") + "}";
    }
}
