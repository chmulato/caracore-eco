// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ObservadorBluetoothTest {

    @Test
    public void sinaisRepetidosContamUmaPassagemEIdentificadoresNaoSaemDaAmostra() {
        ObservadorBluetooth observador = new ObservadorBluetooth();

        observador.observar("endereco-temporario", 1_000L);
        observador.observar("endereco-temporario", 2_000L);

        ObservadorBluetooth.Amostra amostra = observador.amostrar(30_000L);
        assertEquals(1, amostra.dispositivosPresentes);
        assertEquals(1, amostra.novasPassagens);
        assertEquals(0, observador.amostrar(60_000L).novasPassagens);
    }

    @Test
    public void ausenciaMaiorQueJanelaFechaObservacaoEReentradaContaNovaPassagem() {
        ObservadorBluetooth observador = new ObservadorBluetooth();

        observador.observar("dispositivo", 0L);
        observador.amostrar(1L);
        observador.observar("dispositivo", ObservadorBluetooth.JANELA_SEM_SINAL_MS + 2L);

        ObservadorBluetooth.Amostra amostra = observador.amostrar(
                ObservadorBluetooth.JANELA_SEM_SINAL_MS + 3L);
        assertEquals(1, amostra.dispositivosPresentes);
        assertEquals(1, amostra.novasPassagens);
    }

    @Test
    public void sessaoFechaNoUltimoSinalQuandoTimeoutConfiguradoTermina() {
        ObservadorBluetooth observador = new ObservadorBluetooth(60_000L);
        observador.observar("um", 1_000L);
        observador.observar("um", 31_000L);
        assertTrue(observador.amostrar(90_999L).sessoesEncerradas.isEmpty());

        ObservadorBluetooth.Amostra fechada = observador.amostrar(91_000L);
        assertEquals(1, fechada.sessoesEncerradas.size());
        assertEquals(1_000L, fechada.sessoesEncerradas.get(0).entrada);
        assertEquals(31_000L, fechada.sessoesEncerradas.get(0).saida);
        assertEquals(30_000L, fechada.sessoesEncerradas.get(0).duracaoMs());
        assertEquals(1, observador.amostrar(92_000L).sessoesEncerradas.size());
        observador.confirmarEncerradas(1);
        assertTrue(observador.amostrar(93_000L).sessoesEncerradas.isEmpty());
    }

    @Test
    public void interrupcaoNaoInventaSaidaEReentradaCriaNovaSessao() {
        ObservadorBluetooth observador = new ObservadorBluetooth(10L);
        observador.observar("um", 1L);
        observador.observar("um", 4L);
        observador.interromper();
        assertTrue(observador.amostrar(30L).sessoesEncerradas.isEmpty());
        observador.observar("um", 31L);
        observador.observar("um", 35L);
        ObservadorBluetooth.Amostra amostra = observador.amostrar(45L);
        assertEquals(1, amostra.sessoesEncerradas.size());
        assertEquals(31L, amostra.sessoesEncerradas.get(0).entrada);
        assertEquals(35L, amostra.sessoesEncerradas.get(0).saida);
    }

    @Test
    public void multiplosAparelhosEReentradaAposSilencioSaoIndependentes() {
        ObservadorBluetooth observador = new ObservadorBluetooth(10L);
        observador.observar("um", 1L);
        observador.observar("dois", 2L);
        observador.observar("um", 5L);
        observador.observar("dois", 8L);
        observador.observar("um", 15L);
        ObservadorBluetooth.Amostra primeira = observador.amostrar(15L);
        assertEquals(2, primeira.dispositivosPresentes);
        assertEquals(1, primeira.sessoesEncerradas.size());
        assertEquals(1L, primeira.sessoesEncerradas.get(0).entrada);
        assertEquals(5L, primeira.sessoesEncerradas.get(0).saida);
        observador.confirmarEncerradas(1);
        ObservadorBluetooth.Amostra restantes = observador.amostrar(25L);
        assertEquals(2, restantes.sessoesEncerradas.size());
    }

    @Test
    public void sinaisContinuosPorUmaSemanaPermanecemNaMesmaSessao() {
        ObservadorBluetooth observador = new ObservadorBluetooth();
        long semana = 7L * 24 * 60 * 60 * 1000;
        for (long instante = 0; instante <= semana; instante += 60_000L) {
            observador.observar("um", instante);
        }
        SessaoCobertura ativa = observador.sessoesParaRelatorio(semana + 1L).get(0);
        assertEquals(0L, ativa.entrada);
        assertEquals(semana, ativa.saida);
        assertTrue(ativa.emAndamento);
        assertEquals(1, observador.amostrar(semana + 90_000L).sessoesEncerradas.size());
        assertEquals(semana, observador.sessoesParaRelatorio(semana + 90_001L).get(0).duracaoMs());
    }

    @Test
    public void relatorioNaoAcrescentaSilencioNemConsomeAmostrasPendentes() {
        ObservadorBluetooth observador = new ObservadorBluetooth(100L);
        observador.observar("um", 10L);
        observador.observar("um", 20L);
        SessaoCobertura ativa = observador.sessoesParaRelatorio(119L).get(0);
        assertTrue(ativa.emAndamento);
        assertEquals(10L, ativa.duracaoMs());
        assertEquals(1, observador.amostrar(119L).novasPassagens);
        SessaoCobertura vencida = observador.sessoesParaRelatorio(120L).get(0);
        assertEquals(false, vencida.emAndamento);
        assertEquals(10L, vencida.duracaoMs());
    }

    @Test
    public void estadoPersistidoRestauraSessaoEContinuaSemGuardarEndereco() {
        ObservadorBluetooth original = new ObservadorBluetooth();
        original.observar("AA:BB:CC:DD:EE:FF", 1_000L);
        original.observar("AA:BB:CC:DD:EE:FF", 31_000L);
        ObservadorBluetooth.PresencaPersistida salva = original.exportarPresencas().get(0);
        assertTrue(!salva.chave.contains("AA:BB:CC:DD:EE:FF"));
        assertEquals(64, salva.chave.length());

        ObservadorBluetooth restaurado = new ObservadorBluetooth();
        restaurado.restaurarPresencas(java.util.Collections.singletonList(salva));
        restaurado.observar("AA:BB:CC:DD:EE:FF", 61_000L);
        SessaoCobertura emCurso = restaurado.sessoesParaRelatorio(61_000L).get(0);
        assertEquals(1_000L, emCurso.entrada);
        assertEquals(61_000L, emCurso.saida);
        assertTrue(emCurso.emAndamento);
        assertEquals(salva.idSessao, emCurso.idSessao);

        ObservadorBluetooth.Amostra fechada = restaurado.amostrar(151_000L);
        assertEquals(1, fechada.sessoesEncerradas.size());
        assertEquals(salva.idSessao, fechada.sessoesEncerradas.get(0).idSessao);
        assertEquals(61_000L, fechada.sessoesEncerradas.get(0).saida);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejeitaTimeoutSemDuracaoPositiva() {
        new ObservadorBluetooth(0);
    }
}
