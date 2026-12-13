// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * Regra de alerta cadastravel. Uma regra diz: contra qual limite medir, em qual
 * fracao disparar, se faz barulho e por quanto tempo fica em silencio depois de
 * disparar.
 *
 * O campo que evita o alarme chato: `silencioAposDisparoMs`. Uma unidade que
 * atravessa o limite nao deve apitar a cada segundo; ela apita uma vez por
 * nivel, e o operador ve o relogio correndo na tela.
 */
public final class RegraAlerta {

    public static final String ALVO_SESSAO = "SESSAO";
    public static final String ALVO_OCUPACAO = "OCUPACAO";
    public static final String ALVO_DETECTACAO = "DETECTACAO";

    private final String codigo;
    private final String rotulo;
    private final String alvo;
    private final String codigoZona;
    private final NivelAlerta nivel;
    private final long limiteOverrideMs;
    private final boolean som;
    private final boolean vibracao;
    private final long silencioAposDisparoMs;
    private final int minimoVisitasParaOcupacao;
    private final boolean ativo;

    public RegraAlerta(String codigo, String rotulo, String alvo, String codigoZona, NivelAlerta nivel,
            long limiteOverrideMs, boolean som, boolean vibracao, long silencioAposDisparoMs,
            int minimoVisitasParaOcupacao, boolean ativo) {
        if (silencioAposDisparoMs < 0L) {
            throw new IllegalArgumentException("silencio apos disparo negativo");
        }
        this.codigo = codigo;
        this.rotulo = rotulo;
        this.alvo = alvo == null ? ALVO_SESSAO : alvo;
        this.codigoZona = codigoZona == null || codigoZona.trim().isEmpty() ? null : codigoZona.trim();
        this.nivel = nivel;
        this.limiteOverrideMs = limiteOverrideMs;
        this.som = som;
        this.vibracao = vibracao;
        this.silencioAposDisparoMs = silencioAposDisparoMs;
        this.minimoVisitasParaOcupacao = minimoVisitasParaOcupacao;
        this.ativo = ativo;
    }

    /**
     * Conjunto padrao de um dia com dois turnos: aviso em 80 %, critico
     * em 100 % com som, extremo em 130 %, e a regra de deteccao (sessao pedindo
     * confirmacao humana ha mais de 2 min).
     */
    public static java.util.List<RegraAlerta> padrao() {
        java.util.List<RegraAlerta> regras = new java.util.ArrayList<RegraAlerta>();
        regras.add(new RegraAlerta("AVISO_MESA", "Aproximando do limite", ALVO_SESSAO, null, NivelAlerta.AVISO,
                0L, false, false, 300_000L, 0, true));
        regras.add(new RegraAlerta("CRITICO_MESA", "Tempo excedido", ALVO_SESSAO, null, NivelAlerta.CRITICO,
                0L, true, true, 180_000L, 0, true));
        regras.add(new RegraAlerta("EXTREMO_MESA", "Muito acima do limite", ALVO_SESSAO, null,
                NivelAlerta.EXTREMO, 0L, true, true, 600_000L, 0, true));
        regras.add(new RegraAlerta("SALAO_CHEIO", "Ocupacao acima da capacidade", ALVO_OCUPACAO, null,
                NivelAlerta.CRITICO, 0L, false, false, 900_000L, 4, true));
        regras.add(new RegraAlerta("REVISAO_DETECTACAO", "Sessao esperando confirmacao", ALVO_DETECTACAO, null,
                NivelAlerta.REVISAO, 120_000L, false, true, 600_000L, 0, true));
        return regras;
    }

    public boolean seAplicaA(String zona) {
        return ativo && (codigoZona == null || codigoZona.equals(zona));
    }

    /** Chave de memoria do disparo: uma regra por nivel por sessao (ou por zona). */
    public String chaveMemoria(String identificadorAlvo) {
        return codigo + '|' + identificadorAlvo + '|' + nivel.name();
    }

    public String codigo() {
        return codigo;
    }

    public String rotulo() {
        return rotulo;
    }

    public String alvo() {
        return alvo;
    }

    public String codigoZona() {
        return codigoZona;
    }

    public NivelAlerta nivel() {
        return nivel;
    }

    public long limiteOverrideMs() {
        return limiteOverrideMs;
    }

    public boolean temLimiteProprio() {
        return limiteOverrideMs > 0L;
    }

    public boolean som() {
        return som;
    }

    public boolean vibracao() {
        return vibracao;
    }

    public long silencioAposDisparoMs() {
        return silencioAposDisparoMs;
    }

    public int minimoVisitasParaOcupacao() {
        return minimoVisitasParaOcupacao;
    }

    public boolean ativo() {
        return ativo;
    }

    public RegraAlerta comAtivo(boolean novoAtivo) {
        return new RegraAlerta(codigo, rotulo, alvo, codigoZona, nivel, limiteOverrideMs, som, vibracao,
                silencioAposDisparoMs, minimoVisitasParaOcupacao, novoAtivo);
    }

    public RegraAlerta comNivel(NivelAlerta novoNivel) {
        return new RegraAlerta(codigo, rotulo, alvo, codigoZona, novoNivel, limiteOverrideMs, som, vibracao,
                silencioAposDisparoMs, minimoVisitasParaOcupacao, ativo);
    }

    @Override
    public String toString() {
        return "RegraAlerta{" + codigo + " " + nivel + " alvo=" + alvo + (codigoZona == null ? "" : " zona="
                + codigoZona) + (ativo ? "" : " INATIVA") + "}";
    }
}
