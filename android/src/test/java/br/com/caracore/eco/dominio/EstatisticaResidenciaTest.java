// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;

import org.junit.Test;

public class EstatisticaResidenciaTest {

    private static final long HORA = 3_600_000L;

    @Test
    public void resumoMantemDenominadoresDeConfirmadasInferidasAnuladasEEmCurso() {
        Sessao confirmada = sessao("S1", 0L);
        confirmada.suspenderPorPerdaDeSinal(200_000L);
        confirmada.retomar(300_000L);
        confirmada.contarEmendaDeReafirmacao();
        confirmada.contarEmendaDeReafirmacao();
        confirmada.fechar(600_000L, Confianca.ESTREITA, "saida");

        Sessao inferida = sessao("S2", 700_000L);
        inferida.fechar(1_900_000L, Confianca.INFERIDA, "sem sinal");

        Sessao anulada = sessao("S3", 1_300_000L);
        anulada.invalidar("nao houve visita");

        Sessao aguardando = sessao("S4", 1_500_000L);
        aguardando.suspenderPorPerdaDeSinal(1_600_000L);

        ResumoTurno resumo = EstatisticaResidencia.resumo(
                Arrays.asList(confirmada, inferida, anulada, aguardando), 0L, HORA, 60);

        assertEquals(1, resumo.visitas());
        assertEquals(600_000.0, resumo.mediaMs(), 0.0);
        assertEquals(500_000.0, resumo.mediaObservadaMs(), 0.0);
        assertEquals(600_000L, resumo.minimoMs());
        assertEquals(600_000L, resumo.maximoMs());
        assertEquals(600_000.0, resumo.p50Ms(), 0.0);
        assertEquals(600_000.0, resumo.p85Ms(), 0.0);
        assertEquals(600_000.0, resumo.p95Ms(), 0.0);
        assertEquals(1.0, resumo.vazaoPorHora(), 0.0);
        assertEquals(1, resumo.excluidasInferidas());
        assertEquals(1, resumo.invalidas());
        assertEquals(1, resumo.abertasNoFim());
        assertEquals(2, resumo.emendas());
        assertEquals(2_100_000.0, resumo.esperaConfirmacaoMs(), 0.0);

        ResumoTurno incluindoInferidas = EstatisticaResidencia.resumoInclusiveInferidas(
                Arrays.asList(confirmada, inferida, anulada, aguardando), 0L, HORA, 60);

        assertEquals(2, incluindoInferidas.visitas());
        assertEquals(900_000.0, incluindoInferidas.mediaMs(), 0.0);
        assertEquals(0, incluindoInferidas.excluidasInferidas());
        assertEquals(1, incluindoInferidas.invalidas());
    }

    private static Sessao sessao(String id, long entrada) {
        return new Sessao(id, id, "SALAO", UnidadeSessao.MESA, id, entrada,
                Confianca.ALTA, "entrada");
    }
}
