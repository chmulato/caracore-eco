// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class SerieOcupacaoTest {

    @Test
    public void serieRecortaSessoesNoPeriodoEIgnoraInvalidas() {
        Sessao comecoAnterior = fechada("S1", 50L, 200L);
        Sessao aberta = new Sessao("S2", "T2", "Z", UnidadeSessao.MESA, "2", 150L,
                Confianca.ALTA, "entrada");
        Sessao invalida = new Sessao("S3", "T3", "Z", UnidadeSessao.MESA, "3", 120L,
                Confianca.ALTA, "entrada");
        invalida.invalidar("nao houve visita");
        Sessao terminaNoInicio = fechada("S4", 90L, 100L);
        Sessao iniciaNoFim = fechada("S5", 300L, 350L);

        SerieOcupacao serie = SerieOcupacao.de(
                Arrays.asList(comecoAnterior, aberta, invalida, terminaNoInicio, iniciaNoFim), 100L, 300L);

        assertEquals(250L, serie.integralPessoaMs());
        assertEquals(1.25, serie.media(), 0.0);
        assertEquals(2, serie.pico());
        assertEquals(1, serie.contagemEm(100L));
        assertEquals(2, serie.contagemEm(150L));
        assertEquals(1, serie.contagemEm(200L));
        assertEquals(0, serie.contagemEm(300L));
        assertEquals(0, serie.contagemEm(99L));
        assertEquals(3, serie.degraus());
    }

    @Test
    public void plotReduzDegrausSemAlterarOsLimitesDaJanela() {
        SerieOcupacao serie = SerieOcupacao.de(Arrays.asList(
                fechada("S1", 100L, 150L),
                fechada("S2", 150L, 200L),
                fechada("S3", 200L, 250L)), 100L, 300L);

        List<SerieOcupacao.Ponto> pontos = serie.paraPlotar(1);

        assertEquals(2, pontos.size());
        assertEquals(100L, pontos.get(0).em);
        assertEquals(300L, pontos.get(1).em);
        assertTrue(serie.paraPlotar(0).isEmpty());
    }

    @Test(expected = IllegalArgumentException.class)
    public void serieRecusaJanelaVazia() {
        SerieOcupacao.de(java.util.Collections.<Sessao>emptyList(), 100L, 100L);
    }

    private static Sessao fechada(String id, long entrada, long saida) {
        Sessao sessao = new Sessao(id, id, "Z", UnidadeSessao.MESA, id, entrada,
                Confianca.ALTA, "entrada");
        sessao.fechar(saida, Confianca.ALTA, "saida");
        return sessao;
    }
}
