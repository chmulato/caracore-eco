// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** Presenca, fluxo e permanencia da varredura de rede, com a mesma janela de silencio do Bluetooth. */
public class ObservadorRedeWifiTest {

    private static final long JANELA = ObservadorRedeWifi.JANELA_SEM_SINAL_MS;

    @Test
    public void reaparecerDentroDaJanelaEmendaAMesmaVisita() {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        assertTrue(rede.observar("Estacao-A", 1_000L));
        assertEquals(1, rede.amostrar(1_000L).amostra.novasPassagens);

        assertFalse(rede.observar("Estacao-A", 1_000L + JANELA / 2L));
        ObservadorRedeWifi.Amostra amostra = rede.amostrar(1_000L + JANELA / 2L);
        assertEquals(1, amostra.amostra.estacoesVistas);
        assertEquals(0, amostra.amostra.novasPassagens);
        assertTrue(amostra.sessoesEncerradas.isEmpty());
    }

    @Test
    public void sumirPelaJanelaEncerraaSessaoComSaidaNoUltimoSinal() {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        rede.observar("Estacao-A", 1_000L);
        rede.observar("Estacao-A", 5_000L);

        ObservadorRedeWifi.Amostra amostra = rede.amostrar(5_000L + JANELA);
        assertEquals(0, amostra.amostra.estacoesVistas);
        assertEquals(1, amostra.sessoesEncerradas.size());

        SessaoCobertura encerrada = amostra.sessoesEncerradas.get(0);
        assertEquals(1_000L, encerrada.entrada);
        assertEquals(5_000L, encerrada.saida);
        assertEquals(4_000L, encerrada.duracaoMs());
        assertFalse(encerrada.emAndamento);
    }

    @Test
    public void fronteiraDaJanelaEncerraEumaPasagemNovaReabre() {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        assertTrue(rede.observar("Estacao-A", 0L));
        ObservadorRedeWifi.Amostra naFronteira = rede.amostrar(JANELA);
        assertEquals(1, naFronteira.sessoesEncerradas.size());
        assertEquals(0, naFronteira.amostra.estacoesVistas);

        assertTrue(rede.observar("Estacao-A", JANELA + 1L));
        assertEquals(1, rede.amostrar(JANELA + 1L).amostra.novasPassagens);
    }

    @Test
    public void varreduraContaEstacoesNovasEIgnoraLinhasSemIdentidade() {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        List<String> varredura = Arrays.asList("Estacao-A", null, "   ", "Estacao-B", "Estacao-A");

        ObservadorRedeWifi.Amostra amostra = rede.varrer(varredura, 1_000L);

        assertEquals(2, amostra.amostra.estacoesVistas);
        assertEquals(2, amostra.amostra.novasPassagens);
        assertEquals(1_000L, amostra.amostra.instante);
        assertEquals(2, rede.exportarPresencas().size());
    }

    @Test
    public void varreduraNulaProduzAmostraZeroEmVezDeExplosao() {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        ObservadorRedeWifi.Amostra amostra = rede.varrer(null, 2_000L);
        assertEquals(0, amostra.amostra.estacoesVistas);
        assertEquals(0, amostra.amostra.novasPassagens);
    }

    @Test
    public void amostrarZeraOFluxoParaAProximaVarreduraNaoRepetirPasagem() {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        rede.observar("Estacao-A", 1_000L);
        assertEquals(1, rede.amostrar(1_000L).amostra.novasPassagens);
        assertEquals(0, rede.amostrar(2_000L).amostra.novasPassagens);
    }

    @Test
    public void sinalForaDeOrdemNAoRecuaASaidaDaSessao() {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        rede.observar("Estacao-A", 10_000L);
        rede.observar("Estacao-A", 3_000L);

        SessaoCobertura encerrada = rede.amostrar(10_000L + JANELA).sessoesEncerradas.get(0);
        assertEquals(10_000L, encerrada.saida);
    }

    @Test
    public void restaurarEexportarFechamOCicloSemPerderSessaoEmAndamento() {
        ObservadorRedeWifi origem = new ObservadorRedeWifi();
        origem.observar("Estacao-A", 1_000L);
        origem.observar("Estacao-A", 4_000L);
        List<ObservadorBluetooth.PresencaPersistida> exportadas = origem.exportarPresencas();

        ObservadorRedeWifi destino = new ObservadorRedeWifi();
        destino.restaurarPresencas(exportadas);

        List<SessaoCobertura> abertas = destino.sessoesParaRelatorio(5_000L);
        assertEquals(1, abertas.size());
        assertTrue(abertas.get(0).emAndamento);
        assertEquals(1_000L, abertas.get(0).entrada);
        assertEquals(origem.exportarPresencas().get(0).chave, abertas.get(0).chavePersistencia);
        assertEquals(origem.exportarPresencas().get(0).idSessao, abertas.get(0).idSessao);
    }

    @Test
    public void restaurarSobreObservadorComPresencaRecusaSobrescritaSilenciosa() {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        rede.observar("Estacao-A", 1_000L);
        try {
            rede.restaurarPresencas(Collections.singletonList(
                    new ObservadorBluetooth.PresencaPersistida("chave", "sessao", 0L, 0L)));
            fail("restaurar sobre presenca viva deveria recusar");
        } catch (IllegalStateException esperado) {
            assertTrue(esperado.getMessage().contains("ja possui"));
        }
    }

    @Test
    public void estacaoSemNomeOuInstanteNegativoSaoRecusadas() {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        try {
            rede.observar("  ", 1_000L);
            fail("estacao sem nome nao abre sessao");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("estacao"));
        }
        try {
            rede.observar("Estacao-A", -1L);
            fail("instante negativo nao abre sessao");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("instante"));
        }
    }

    @Test
    public void janelaNaoPositivaRecusaONascedorDaObservador() {
        for (long janela : new long[] {0L, -1L}) {
            try {
                new ObservadorRedeWifi(janela);
                fail("janela " + janela + " nao deveria nascer");
            } catch (IllegalArgumentException esperado) {
                assertTrue(esperado.getMessage().contains("positiva"));
            }
        }
    }

    @Test
    public void interromperFechaAContagemSemInventarSaida() {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        rede.observar("Estacao-A", 1_000L);
        rede.interromper();

        assertEquals(0, rede.exportarPresencas().size());
        assertTrue(rede.sessoesParaRelatorio(2_000L).isEmpty());
        assertEquals(0, rede.amostrar(2_000L).amostra.novasPassagens);
    }

    @Test
    public void confirmarEncerradasSoDescartaOQueORegistroAceitou() {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        rede.observar("Estacao-A", 0L);
        List<SessaoCobertura> encerradas = rede.amostrar(JANELA).sessoesEncerradas;
        assertEquals(1, encerradas.size());

        rede.confirmarEncerradas(1);
        assertTrue(rede.sessoesEncerradasPendentes().isEmpty());

        for (int quantidade : new int[] {-1, 2}) {
            try {
                rede.confirmarEncerradas(quantidade);
                fail("quantidade " + quantidade + " nao deveria ser aceita");
            } catch (IllegalArgumentException esperado) {
                assertTrue(esperado.getMessage().contains("sessoes"));
            }
        }
    }
}
