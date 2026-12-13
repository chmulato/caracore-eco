// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

public class ResumoTurnoTest {

    @Test
    public void vereditoLittleDistingueAusenciaDeVisitasLimiteEAsDuasDivergencias() {
        assertEquals("sem visitas fechadas: nada a conferir", resumo(0, 1.0, 0, 0, 0.0).vereditoLittle());
        assertTrue(resumo(1, 0.0, 0, 0, 0.0).vereditoLittle().startsWith("inconsistente:"));
        assertTrue(resumo(1, 0.9, 0, 0, 0.0).vereditoLittle().startsWith("consistente (desvio "));
        assertTrue(resumo(1, 1.11, 0, 0, 0.0).vereditoLittle()
                .startsWith("divergente: sobra gente dentro"));
        assertTrue(resumo(1, 0.89, 0, 0, 0.0).vereditoLittle()
                .startsWith("divergente: sobra vazao"));
    }

    @Test
    public void ocupacaoEFracaoInferidaTratamCapacidadeEPeriodoSemVisitas() {
        ResumoTurno resumo = resumo(8, 1.0, 2, 20, 15.0);
        assertEquals(0.75, resumo.ocupacaoMediaFracao(), 0.0);
        assertEquals(0.2, resumo.fracaoInferida(), 0.0);
        assertEquals(0.0, resumo(0, 0.0, 0, 20, 0.0).fracaoInferida(), 0.0);
        assertEquals(0.0, resumo(8, 1.0, 2, 0, 15.0).ocupacaoMediaFracao(), 0.0);
    }

    @Test
    public void textoDoResumoExplicaQualidadeESoExibeOcupacaoComCapacidade() {
        String comCapacidade = resumo(8, 1.0, 2, 20, 15.0).paraTexto();
        String semCapacidade = resumo(8, 1.0, 2, 0, 15.0).paraTexto();

        assertTrue(comCapacidade.contains("Ocupacao media sobre capacidade:"));
        assertTrue(comCapacidade.contains("2 fechadas por inferencia"));
        assertTrue(comCapacidade.contains("Tempo medio observado"));
        assertFalse(semCapacidade.contains("Ocupacao media sobre capacidade:"));
    }

    private static ResumoTurno resumo(int visitas, double fatorLittle, int inferidas, int capacidade,
            double inventarioMedio) {
        return new ResumoTurno(visitas, 1_000.0, 0.0, 0L, 1_000L, 1_000.0, 1_000.0, 1_000.0,
                1.0, inventarioMedio, 1, fatorLittle, capacidade, 0, inferidas, 0, 0, 0, 0.0, 0.0,
                SerieOcupacao.de(Collections.<Sessao>emptyList(), 0L, 1L));
    }
}
