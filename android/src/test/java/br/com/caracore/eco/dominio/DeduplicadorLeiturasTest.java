// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class DeduplicadorLeiturasTest {

    @Test
    public void leituraRepetidaDoMesmoLeitorDentroDaJanelaEDescartada() {
        DeduplicadorLeituras deduplicador = new DeduplicadorLeituras();
        assertTrue(deduplicador.oferecer(leitura("T1", "BLE-A", 1_000L)).isEmpty());
        assertTrue(deduplicador.oferecer(leitura("T1", "BLE-A", 1_399L)).isEmpty());

        assertEquals(1L, deduplicador.contadorAceitas());
        assertEquals(1L, deduplicador.contadorDuplicatas());
    }

    @Test
    public void bufferPadraoSoLiberaQuandoUltrapassaSessentaEQuatroLeituras() {
        DeduplicadorLeituras deduplicador = new DeduplicadorLeituras();
        for (int i = 0; i < 64; i++) {
            assertTrue(deduplicador.oferecer(leitura("T" + i, "BLE-A", 1_000L + i * 500L)).isEmpty());
        }

        List<Leitura> primeira = deduplicador.oferecer(leitura("T64", "BLE-A", 33_000L));
        assertEquals(1, primeira.size());
        assertEquals(1_000L, primeira.get(0).instanteCaptura());
        assertEquals(64, deduplicador.noBuffer());
    }

    @Test
    public void fronteiraDaJanelaEOutroLeitorSaoEvidenciaIndependente() {
        DeduplicadorLeituras deduplicador = new DeduplicadorLeituras(400L, 1);
        deduplicador.oferecer(leitura("T1", "BLE-A", 1_000L));
        List<Leitura> fronteira = deduplicador.oferecer(leitura("T1", "BLE-A", 1_400L));

        assertEquals(1, fronteira.size());
        assertEquals("BLE-A", fronteira.get(0).codigoLeitor());
        List<Leitura> outroLeitor = deduplicador.oferecer(leitura("T1", "BLE-B", 1_401L));
        assertEquals(1, outroLeitor.size());
        assertEquals(3L, deduplicador.contadorAceitas());
        assertEquals(0L, deduplicador.contadorDuplicatas());
    }

    @Test
    public void bufferEntregaPorInstanteDeCapturaEEscoaEmOrdem() {
        DeduplicadorLeituras deduplicador = new DeduplicadorLeituras(0L, 2);
        assertTrue(deduplicador.oferecer(leitura("T1", "A", 3_000L)).isEmpty());
        assertTrue(deduplicador.oferecer(leitura("T2", "A", 1_000L)).isEmpty());
        List<Leitura> liberada = deduplicador.oferecer(leitura("T3", "A", 2_000L));

        assertEquals(1, liberada.size());
        assertEquals(1_000L, liberada.get(0).instanteCaptura());
        List<Leitura> restante = deduplicador.escoarTudo();
        assertEquals(2, restante.size());
        assertEquals(2_000L, restante.get(0).instanteCaptura());
        assertEquals(3_000L, restante.get(1).instanteCaptura());
        assertEquals(0, deduplicador.noBuffer());
    }

    @Test(expected = IllegalArgumentException.class)
    public void janelaDeDuplicataNegativaERecusada() {
        new DeduplicadorLeituras(-1L, 2);
    }

    @Test(expected = IllegalArgumentException.class)
    public void bufferVazioERecusado() {
        new DeduplicadorLeituras(0L, 0);
    }

    private static Leitura leitura(String tag, String leitor, long instante) {
        return Leitura.ble(tag, "SALAO", -70, instante, leitor);
    }
}
