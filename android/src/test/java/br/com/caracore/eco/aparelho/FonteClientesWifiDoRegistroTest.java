// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import br.com.caracore.eco.dominio.RelatorioCobertura;
import br.com.caracore.eco.dominio.SessaoCobertura;

/** A fonte Wi-Fi que le o registro local, sem depender de equipamento externo. */
public class FonteClientesWifiDoRegistroTest {

    private static final String WIFI = RelatorioCobertura.Fonte.WIFI.name();

    private static final class RegistroFalso implements FonteClientesWifiDoRegistro.Registro {
        final List<SessaoCobertura> sessoesWifi = new ArrayList<SessaoCobertura>();
        final List<SessaoCobertura> sessoesBluetooth = new ArrayList<SessaoCobertura>();
        final List<String> fontesPedidas = new ArrayList<String>();
        final List<String> fontesDoMarco = new ArrayList<String>();
        final List<Long> iniciosPedidos = new ArrayList<Long>();
        long marco = 0L;
        long marcoBluetooth = 0L;
        RuntimeException falha;

        RegistroFalso() {
            sessoesBluetooth.add(new SessaoCobertura(1_000L, 30_000L, true, false, "sessao-bt", null));
        }

        @Override
        public List<SessaoCobertura> consultar(String fonte, long inicio, long fim) {
            fontesPedidas.add(fonte);
            iniciosPedidos.add(Long.valueOf(inicio));
            if (falha != null) {
                throw falha;
            }
            List<SessaoCobertura> candidatas = WIFI.equals(fonte) ? sessoesWifi : sessoesBluetooth;
            List<SessaoCobertura> recorte = new ArrayList<SessaoCobertura>();
            for (SessaoCobertura sessao : candidatas) {
                if (sessao.saida > inicio && sessao.entrada < fim) {
                    recorte.add(sessao);
                }
            }
            return recorte;
        }

        @Override
        public long inicioContagem(String fonte) {
            fontesDoMarco.add(fonte);
            return WIFI.equals(fonte) ? marco : marcoBluetooth;
        }
    }

    private static SessaoCobertura estacaoAberta(long entrada, long saida) {
        return new SessaoCobertura(entrada, saida, true, false, "sessao-" + entrada, null);
    }

    @Test
    public void pedeSomenteAsSessoesDaFonteWifi() throws Exception {
        RegistroFalso registro = new RegistroFalso();
        List<RelatorioCobertura.AmostraWifi> amostras =
                new FonteClientesWifiDoRegistro(registro).consultarAmostras(0L, 10_000L);

        assertEquals(Arrays.asList(WIFI), registro.fontesPedidas);
        assertTrue("sessao de bluetooth nao entra na contagem wifi: " + amostras.size(),
                amostras.isEmpty());
    }

    @Test
    public void marcoDeZeramentoCortaInicioDaConsulta() throws Exception {
        RegistroFalso registro = new RegistroFalso();
        registro.marco = 6_000L;

        new FonteClientesWifiDoRegistro(registro).consultarAmostras(0L, 10_000L);

        assertEquals(Arrays.asList(Long.valueOf(6_000L)), registro.iniciosPedidos);
    }

    @Test
    public void zerarAContagemDeUmaFonteNaoMoveOMarcoDaOutra() throws Exception {
        RegistroFalso registro = new RegistroFalso();
        registro.marcoBluetooth = 50_000L;

        new FonteClientesWifiDoRegistro(registro).consultarAmostras(0L, 30_000L);

        assertEquals("a fonte da rede pede o marco da rede, nunca o do bluetooth",
                Arrays.asList(WIFI), registro.fontesDoMarco);
        assertEquals("o corte do bluetooth nao pode recortar a janela da rede",
                Arrays.asList(Long.valueOf(0L)), registro.iniciosPedidos);
    }

    @Test
    public void janelaTodaAntesDoMarcoNaoChegaAConsultar() throws Exception {
        RegistroFalso registro = new RegistroFalso();
        registro.marco = 9_000L;
        FonteClientesWifiDoRegistro fonte = new FonteClientesWifiDoRegistro(registro);

        assertTrue(fonte.consultarAmostras(0L, 9_000L).isEmpty());
        assertTrue(fonte.consultarAmostras(0L, 1_000L).isEmpty());
        assertEquals(0, registro.fontesPedidas.size());
    }

    @Test
    public void sessaoEncerradaAntesDoMarcoNaoVoltaAContar() throws Exception {
        RegistroFalso registro = new RegistroFalso();
        registro.marco = 20_000L;
        registro.sessoesWifi.add(estacaoAberta(1_000L, 5_000L));
        FonteClientesWifiDoRegistro fonte = new FonteClientesWifiDoRegistro(registro);

        assertTrue("sessao morta antes do marco nao renasce no relatorio",
                fonte.consultarAmostras(0L, 30_000L).isEmpty());

        registro.sessoesWifi.add(estacaoAberta(10_000L, 30_000L));
        List<RelatorioCobertura.AmostraWifi> amostras = fonte.consultarAmostras(0L, 30_000L);

        assertEquals(1, amostras.size());
        assertEquals(10_000L, amostras.get(0).instante);
        assertEquals(Long.valueOf(20_000L), registro.iniciosPedidos.get(0));
    }

    @Test
    public void registroSemSessoesWifiDevolveAmostraVaziaSemRomperRelatorio() throws Exception {
        FonteClientesWifiDoRegistro fonte = new FonteClientesWifiDoRegistro(new RegistroFalso());
        assertTrue(fonte.consultarAmostras(0L, 60_000L).isEmpty());
    }

    @Test
    public void duasEstacoesDoRegistroViramPicoCrescente() throws Exception {
        RegistroFalso registro = new RegistroFalso();
        registro.sessoesWifi.add(estacaoAberta(1_000L, 30_000L));
        registro.sessoesWifi.add(estacaoAberta(2_000L, 30_000L));

        List<RelatorioCobertura.AmostraWifi> amostras =
                new FonteClientesWifiDoRegistro(registro).consultarAmostras(0L, 30_000L);

        assertEquals(2, amostras.size());
        assertEquals(1, amostras.get(0).estacoesVistas);
        assertEquals(2, amostras.get(1).estacoesVistas);
        assertEquals(1, amostras.get(1).novasPassagens);
    }

    @Test
    public void registroNuloRecusaONascedor() {
        try {
            new FonteClientesWifiDoRegistro(null);
            fail("fonte sem registro nao deveria nascer");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("registro"));
        }
    }

    @Test
    public void falhaDoRegistroSobeParaOChamador() throws Exception {
        RegistroFalso registro = new RegistroFalso();
        registro.falha = new IllegalStateException("banco indisponivel");
        try {
            new FonteClientesWifiDoRegistro(registro).consultarAmostras(0L, 1_000L);
            fail("a falha do registro deveria subir");
        } catch (IllegalStateException esperado) {
            assertTrue(esperado.getMessage().contains("banco"));
        }
    }
}
