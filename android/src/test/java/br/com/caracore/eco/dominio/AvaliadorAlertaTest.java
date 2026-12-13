// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AvaliadorAlertaTest {

    private static final long MINUTO = 60_000L;

    @Test
    public void limitesDisparamEmOitentaCemECentoETrintaPorCentoUmaVezPorNivel() {
        List<RegraAlerta> regras = Arrays.asList(
                regra("AVISO", NivelAlerta.AVISO, false, false, 0L, 0),
                regra("CRITICO", NivelAlerta.CRITICO, true, true, 0L, 0),
                regra("EXTREMO", NivelAlerta.EXTREMO, true, true, 0L, 0));
        AvaliadorAlerta avaliador = new AvaliadorAlerta(regras, new AgendaPeriodos(), 30 * MINUTO);
        Sessao sessao = novaSessao("S1", 0L);
        Map<String, Long> tetos = Collections.singletonMap("SALAO", Long.valueOf(1_000L));

        assertTrue(avaliar(avaliador, sessao, 799L, tetos).disparados.isEmpty());
        assertEquals("AVISO", avaliar(avaliador, sessao, 800L, tetos).disparados.get(0).codigoRegra());
        assertTrue(avaliar(avaliador, sessao, 900L, tetos).disparados.isEmpty());
        assertEquals("CRITICO", avaliar(avaliador, sessao, 1_000L, tetos).disparados.get(0).codigoRegra());
        assertEquals("EXTREMO", avaliar(avaliador, sessao, 1_300L, tetos).disparados.get(0).codigoRegra());

        AvaliadorAlerta.Resultado encerrados = avaliador.avaliar(
                Inventario.vazio(1_301L, "SALAO"), 1_301L, tetos);
        assertEquals(3, encerrados.resolvidos.size());
        assertTrue(avaliador.abertos().isEmpty());
    }

    @Test
    public void somSoEDevolvidoQuandoRegraPedeEONivelPermite() {
        AvaliadorAlerta avaliador = new AvaliadorAlerta(
                Collections.singletonList(regra("AVISO", NivelAlerta.AVISO, true, true, 0L, 0)),
                new AgendaPeriodos(), 30 * MINUTO);
        Sessao sessao = novaSessao("S1", 0L);
        AvaliadorAlerta.Resultado resultado = avaliar(avaliador, sessao, 800L,
                Collections.singletonMap("SALAO", Long.valueOf(1_000L)));

        assertTrue(resultado.precisaDeAtencao());
        assertTrue(resultado.comSom().isEmpty());
        assertTrue(resultado.disparados.get(0).vibracao());
    }

    @Test
    public void ocupacaoExigeMinimoDeVisitasECapacidadeDoPeriodo() {
        long agora = FormatadorTempo.deMinutoDoDia(12 * 60, System.currentTimeMillis());
        AgendaPeriodos agenda = new AgendaPeriodos().adicionar(new PeriodoOperacao(
                "ALMOCO", "Almoco", 11 * 60, 14 * 60, 45 * MINUTO, null, 4, true));
        RegraAlerta regra = new RegraAlerta("CHEIO", "Cheio", RegraAlerta.ALVO_OCUPACAO, null,
                NivelAlerta.CRITICO, 0L, false, false, 0L, 4, true);
        AvaliadorAlerta avaliador = new AvaliadorAlerta(Collections.singletonList(regra), agenda, 30 * MINUTO);
        Inventario tres = new Inventario(agora, "SALAO", 3, 0, Collections.<Sessao>emptyList());
        Inventario quatro = new Inventario(agora, "SALAO", 4, 0, Collections.<Sessao>emptyList());

        assertTrue(avaliador.avaliar(tres, agora, Collections.<String, Long>emptyMap()).disparados.isEmpty());
        AvaliadorAlerta.Resultado disparo = avaliador.avaliar(
                quatro, agora, Collections.<String, Long>emptyMap());
        assertEquals(1, disparo.disparados.size());
        assertEquals(Alerta.UNIDADE_LUGARES, disparo.disparados.get(0).unidade());
        assertEquals(4L, disparo.disparados.get(0).limiteMs());
    }

    @Test
    public void alertaDeRevisaoSoApareceDepoisDoLimiteSemSinal() {
        RegraAlerta regra = new RegraAlerta("REVISAO", "Revisar", RegraAlerta.ALVO_DETECTACAO, null,
                NivelAlerta.REVISAO, 120_000L, false, true, 0L, 0, true);
        AvaliadorAlerta avaliador = new AvaliadorAlerta(Collections.singletonList(regra),
                new AgendaPeriodos(), 30 * MINUTO);
        Sessao sessao = novaSessao("S1", 0L);
        sessao.suspenderPorPerdaDeSinal(1L);
        Map<String, Long> tetos = Collections.<String, Long>emptyMap();

        assertTrue(avaliar(avaliador, sessao, 119_999L, tetos).disparados.isEmpty());
        AvaliadorAlerta.Resultado resultado = avaliar(avaliador, sessao, 120_000L, tetos);
        assertEquals(1, resultado.disparados.size());
        assertEquals(NivelAlerta.REVISAO, resultado.disparados.get(0).nivel());
        assertTrue(resultado.disparados.get(0).vibracao());
    }

    @Test
    public void reconhecimentoMarcaAutorEFechamentoDoAlvoResolveAlertaAberto() {
        AvaliadorAlerta avaliador = new AvaliadorAlerta(
                Collections.singletonList(regra("AVISO", NivelAlerta.AVISO, false, false, 0L, 0)),
                new AgendaPeriodos(), 30 * MINUTO);
        Sessao sessao = novaSessao("S1", 0L);
        avaliar(avaliador, sessao, 800L,
                Collections.singletonMap("SALAO", Long.valueOf(1_000L)));

        assertTrue(avaliador.reconhecer("sessao:S1", 850L, "operador-1"));
        assertTrue(avaliador.abertos().get(0).foiReconhecido());
        assertEquals("operador-1", avaliador.abertos().get(0).reconhecidoPor());
        AvaliadorAlerta.Resultado encerrados = avaliador.avaliar(
                Inventario.vazio(900L, "SALAO"), 900L, Collections.<String, Long>emptyMap());
        assertEquals(1, encerrados.resolvidos.size());
        assertFalse(encerrados.resolvidos.get(0).estaAberto());
    }

    @Test
    public void regrasPadraoMantemLimiaresSilenciosEminimoDeOcupacao() {
        List<RegraAlerta> regras = RegraAlerta.padrao();
        assertEquals(5, regras.size());
        assertEquals(NivelAlerta.AVISO, regras.get(0).nivel());
        assertEquals(300_000L, regras.get(0).silencioAposDisparoMs());
        assertEquals(NivelAlerta.CRITICO, regras.get(1).nivel());
        assertTrue(regras.get(1).som());
        assertTrue(regras.get(1).vibracao());
        assertEquals(NivelAlerta.EXTREMO, regras.get(2).nivel());
        assertEquals(4, regras.get(3).minimoVisitasParaOcupacao());
        assertEquals(120_000L, regras.get(4).limiteOverrideMs());
    }

    @Test(expected = IllegalArgumentException.class)
    public void regraRecusaSilencioNegativo() {
        regra("INVALIDA", NivelAlerta.AVISO, false, false, -1L, 0);
    }

    private static RegraAlerta regra(String codigo, NivelAlerta nivel, boolean som,
            boolean vibracao, long silencio, int minimo) {
        return new RegraAlerta(codigo, codigo, RegraAlerta.ALVO_SESSAO, null, nivel,
                0L, som, vibracao, silencio, minimo, true);
    }

    private static Sessao novaSessao(String id, long entrada) {
        return new Sessao(id, id, "SALAO", UnidadeSessao.MESA, id, entrada,
                Confianca.ESTREITA, "teste");
    }

    private static AvaliadorAlerta.Resultado avaliar(AvaliadorAlerta avaliador, Sessao sessao,
            long agora, Map<String, Long> tetos) {
        Inventario inventario = new Inventario(agora, "SALAO", 1, 0, Collections.singletonList(sessao));
        return avaliador.avaliar(inventario, agora, tetos);
    }
}
