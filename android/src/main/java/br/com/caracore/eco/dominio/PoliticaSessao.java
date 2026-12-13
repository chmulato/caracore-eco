// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * Politicas que nao dependem de radio: emenda de sessao, teto, tag desconhecida
 * e cadencia de amostragem do inventario. Tudo aqui e decisao de negocio
 * registravel, e o que a tela de configuracao de limites edita.
 */
public final class PoliticaSessao {

    private final long toleranciaEmendaMs;
    private final boolean abrirSomenteComCatalogo;
    private final boolean permitirSobreposicao;
    private final long intervaloAmostragemInventarioMs;
    private final long atrasoMaximoAceitoDeAmostraMs;

    public PoliticaSessao(long toleranciaEmendaMs, boolean abrirSomenteComCatalogo, boolean permitirSobreposicao,
            long intervaloAmostragemInventarioMs, long atrasoMaximoAceitoDeAmostraMs) {
        if (toleranciaEmendaMs < 0) {
            throw new IllegalArgumentException("toleranciaEmendaMs negativo");
        }
        if (intervaloAmostragemInventarioMs < 1000L) {
            throw new IllegalArgumentException("amostragem do inventario abaixo de 1 s nao agrega nada");
        }
        if (atrasoMaximoAceitoDeAmostraMs < 0) {
            throw new IllegalArgumentException("atraso maximo negativo");
        }
        this.toleranciaEmendaMs = toleranciaEmendaMs;
        this.abrirSomenteComCatalogo = abrirSomenteComCatalogo;
        this.permitirSobreposicao = permitirSobreposicao;
        this.intervaloAmostragemInventarioMs = intervaloAmostragemInventarioMs;
        this.atrasoMaximoAceitoDeAmostraMs = atrasoMaximoAceitoDeAmostraMs;
    }

    /**
     * Padrao de recinto: emenda ate 45 s (o tempo de uma ida ao balcao com o
     * celular no bolso), tag fora do catalogo nao abre sessao, amostra do
     * inventario a cada 30 s e leitura entregue com mais de 2 min de atraso e
     * rejeitada (Doze profundo nao pode reescrever o passado).
     */
    public static PoliticaSessao padrao() {
        return new PoliticaSessao(45_000L, true, false, 30_000L, 120_000L);
    }

    /** Emenda desligada: cada reaparecimento vira visita nova (medi o efeito antes). */
    public static PoliticaSessao semEmenda() {
        return new PoliticaSessao(0L, true, false, 30_000L, 120_000L);
    }

    public long toleranciaEmendaMs() {
        return toleranciaEmendaMs;
    }

    public boolean abrirSomenteComCatalogo() {
        return abrirSomenteComCatalogo;
    }

    public boolean permitirSobreposicao() {
        return permitirSobreposicao;
    }

    public long intervaloAmostragemInventarioMs() {
        return intervaloAmostragemInventarioMs;
    }

    public long atrasoMaximoAceitoDeAmostraMs() {
        return atrasoMaximoAceitoDeAmostraMs;
    }

    public PoliticaSessao comToleranciaEmenda(long ms) {
        return new PoliticaSessao(ms, abrirSomenteComCatalogo, permitirSobreposicao,
                intervaloAmostragemInventarioMs, atrasoMaximoAceitoDeAmostraMs);
    }

    public PoliticaSessao comAmostragemInventario(long ms) {
        return new PoliticaSessao(toleranciaEmendaMs, abrirSomenteComCatalogo, permitirSobreposicao, ms,
                atrasoMaximoAceitoDeAmostraMs);
    }

    @Override
    public String toString() {
        return "PoliticaSessao{emenda=" + toleranciaEmendaMs + "ms catalogoObrigatorio=" + abrirSomenteComCatalogo
                + " sobreposicao=" + permitirSobreposicao + " amostra=" + intervaloAmostragemInventarioMs
                + "ms atrasoMax=" + atrasoMaximoAceitoDeAmostraMs + "ms}";
    }
}
