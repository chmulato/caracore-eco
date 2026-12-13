// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** A amostra que o grafico usa, reconstruida a partir de sessoes ja gravadas. */
public class AmostrasDeSessoesTest {

    @Test
    public void cadaInstanteDeEntradaGeraUmaAmostraComOPresenteDAqueleMomento() {
        List<SessaoCobertura> sessoes = Arrays.asList(
                new SessaoCobertura(0L, 10_000L, true),
                new SessaoCobertura(1_000L, 10_000L, true));

        List<RelatorioCobertura.AmostraWifi> amostras = AmostrasDeSessoes.deSessoes(sessoes);

        assertEquals(2, amostras.size());
        assertEquals(0L, amostras.get(0).instante);
        assertEquals(1, amostras.get(0).estacoesVistas);
        assertEquals(1, amostras.get(0).novasPassagens);
        assertEquals(1_000L, amostras.get(1).instante);
        assertEquals(2, amostras.get(1).estacoesVistas);
        assertEquals(1, amostras.get(1).novasPassagens);
    }

    @Test
    public void duasEstacoesQueEntramJuntasContamDuasPasagensNumaAmostraSo() {
        List<SessaoCobertura> sessoes = Arrays.asList(
                new SessaoCobertura(5_000L, 9_000L, true),
                new SessaoCobertura(5_000L, 7_000L, true));

        List<RelatorioCobertura.AmostraWifi> amostras = AmostrasDeSessoes.deSessoes(sessoes);

        assertEquals(1, amostras.size());
        assertEquals(2, amostras.get(0).estacoesVistas);
        assertEquals(2, amostras.get(0).novasPassagens);
    }

    @Test
    public void sessaoQueJaSaiuAntesNAoInchaOPicoDeUmaEntradaPosterior() {
        List<SessaoCobertura> sessoes = Arrays.asList(
                new SessaoCobertura(0L, 1_000L, true),
                new SessaoCobertura(5_000L, 6_000L, true));

        List<RelatorioCobertura.AmostraWifi> amostras = AmostrasDeSessoes.deSessoes(sessoes);

        assertEquals(2, amostras.size());
        assertEquals(1, amostras.get(1).estacoesVistas);
    }

    @Test
    public void sessaoInvalidaOuCadaNaoViraAmostra() {
        List<SessaoCobertura> sessoes = new ArrayList<SessaoCobertura>();
        sessoes.add(new SessaoCobertura(0L, 1_000L, false));
        sessoes.add(null);
        sessoes.add(new SessaoCobertura(2_000L, 3_000L, true));

        List<RelatorioCobertura.AmostraWifi> amostras = AmostrasDeSessoes.deSessoes(sessoes);

        assertEquals(1, amostras.size());
        assertEquals(2_000L, amostras.get(0).instante);
        assertEquals(1, amostras.get(0).estacoesVistas);
    }

    @Test
    public void listaVaziaOuNulaDevolveAmostraVaziaEmVezDeExplodir() {
        assertTrue(AmostrasDeSessoes.deSessoes(new ArrayList<SessaoCobertura>()).isEmpty());
        assertTrue(AmostrasDeSessoes.deSessoes(null).isEmpty());
    }

    @Test
    public void resultadoVemCrescenteEOLlamadorNaoConsegueAlteralo() {
        List<SessaoCobertura> sessoes = new ArrayList<SessaoCobertura>();
        sessoes.add(new SessaoCobertura(9_000L, 9_500L, true));
        sessoes.add(new SessaoCobertura(1_000L, 9_500L, true));
        sessoes.add(new SessaoCobertura(4_000L, 4_500L, true));

        List<RelatorioCobertura.AmostraWifi> amostras = AmostrasDeSessoes.deSessoes(sessoes);

        assertEquals(Arrays.asList(1_000L, 4_000L, 9_000L), instants(amostras));
        try {
            amostras.add(new RelatorioCobertura.AmostraWifi(0L, 0));
            fail("a lista devolvida nao deveria ser mutavel");
        } catch (UnsupportedOperationException esperado) {
            assertEquals(3, amostras.size());
        }
    }

    @Test
    public void semSessoesNaoHaContagemParaOMotorDeResidencia() {
        assertEquals(Collections.emptyList(),
                AmostrasDeSessoes.deSessoes(new ArrayList<SessaoCobertura>()));
    }

    private static List<Long> instants(List<RelatorioCobertura.AmostraWifi> amostras) {
        List<Long> valores = new ArrayList<Long>();
        for (RelatorioCobertura.AmostraWifi amostra : amostras) {
            valores.add(Long.valueOf(amostra.instante));
        }
        return valores;
    }
}
