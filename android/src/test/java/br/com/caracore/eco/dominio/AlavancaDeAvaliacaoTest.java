// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Cartilha das duas alavancas explicitas de avaliacao (Onda H).
 *
 * O que ela segura, na ordem em que o dono pediu: o Wi-Fi do local e o Bluetooth da zona sao
 * controles que se leem e se alternam; **ligar nao compra autoridade**, porque o teto de cada
 * fonte nao e funcao do estado; o Wi-Fi nunca firma presenca sozinho; o toque do operador nao
 * tem alavanca para desligar; e o que o disco guarda como semente (`wifi_vizinhos_ligado = 0`)
 * e respeitado em vez de ser contrariado por otimismo.
 *
 * Nenhum caso abre soquete, toca banco ou decide cor. A amarracao estrutural (zero import de
 * Android e de `java.net`) e conferida por grep, como nas outras cartilhas da casa.
 */
public class AlavancaDeAvaliacaoTest {

    private static final AlavancaDeAvaliacao.Alavanca WIFI = AlavancaDeAvaliacao.Alavanca.WIFI_DO_LOCAL;
    private static final AlavancaDeAvaliacao.Alavanca BLE = AlavancaDeAvaliacao.Alavanca.BLUETOOTH_DA_ZONA;
    private static final AlavancaDeAvaliacao.Alavanca MANUAL = AlavancaDeAvaliacao.Alavanca.MANUAL_DO_OPERADOR;

    // ------------------------------------------------------------------ A

    @Test
    public void oPadraoDaCasaTemBluetoothLigadoEWiFiDesligado() {
        AlavancaDeAvaliacao a = AlavancaDeAvaliacao.padraoDaCasa();

        assertEquals(AlavancaDeAvaliacao.Estado.LIGADA, a.estado(BLE));
        assertEquals(AlavancaDeAvaliacao.Estado.DESLIGADA, a.estado(WIFI));
        assertEquals(1, a.radiosColhendo());
        assertFalse(a.nadaColhendoDeRadio());
    }

    @Test
    public void oEstadoDesligadoDoWifiExplicaDeOndeVeioENaoDeixaDuvida() {
        String motivo = AlavancaDeAvaliacao.padraoDaCasa().motivo(WIFI);

        assertTrue("o motivo tem que citar a chave e o valor medidos: " + motivo,
                motivo.contains("wifi_vizinhos_ligado") && motivo.contains("0"));
    }

    // ------------------------------------------------------------------ B

    @Test
    public void ligarOWiFiNaoCompraAutoridadeDeAbrirSessao() {
        AlavancaDeAvaliacao ligada = AlavancaDeAvaliacao.padraoDaCasa().comAlavanca(WIFI, true);

        assertEquals(AlavancaDeAvaliacao.Estado.LIGADA, ligada.estado(WIFI));
        assertEquals(AlavancaDeAvaliacao.Autoridade.CORROBORAR, ligada.autoridade(WIFI));
        assertFalse("nenhum degrau de Wi-Fi firma presenca sem janela", ligada.firmaSemJanela(WIFI));
    }

    @Test
    public void oTetoDeCadaFonteNaoDependeDoEstadoDaAlavanca() {
        assertEquals(AlavancaDeAvaliacao.tetoDe(WIFI),
                AlavancaDeAvaliacao.padraoDaCasa().comAlavanca(WIFI, true).autoridade(WIFI));
        assertEquals(AlavancaDeAvaliacao.tetoDe(BLE), AlavancaDeAvaliacao.padraoDaCasa().autoridade(BLE));
        assertEquals(AlavancaDeAvaliacao.Autoridade.NADA,
                AlavancaDeAvaliacao.padraoDaCasa().comAlavanca(BLE, false).autoridade(BLE));
        assertEquals(AlavancaDeAvaliacao.Autoridade.DECIDIR, AlavancaDeAvaliacao.tetoDe(MANUAL));
    }

    @Test
    public void nenhumCaminhoDaEscadaDaOWiFiODegrauDeDecidir() {
        for (boolean ligada : new boolean[] { true, false }) {
            AlavancaDeAvaliacao a = AlavancaDeAvaliacao.padraoDaCasa().comAlavanca(WIFI, ligada);
            assertTrue("Wi-Fi so pode NADA ou CORROBORAR, veio " + a.autoridade(WIFI),
                    a.autoridade(WIFI) == AlavancaDeAvaliacao.Autoridade.NADA
                            || a.autoridade(WIFI) == AlavancaDeAvaliacao.Autoridade.CORROBORAR);
        }
    }

    // ------------------------------------------------------------------ C

    @Test
    public void bluetoothLigadoAlimentaHistereseMasNaoFirmaSemVotos() {
        AlavancaDeAvaliacao a = AlavancaDeAvaliacao.padraoDaCasa();

        assertEquals(AlavancaDeAvaliacao.Autoridade.ALIMENTAR_HISTERESE, a.autoridade(BLE));
        assertFalse(a.firmaSemJanela(BLE));
    }

    // ------------------------------------------------------------------ D

    @Test
    public void oToqueDoOperadorNaoTemAlavancaParaDesligar() {
        AlavancaDeAvaliacao a = AlavancaDeAvaliacao.padraoDaCasa();
        AlavancaDeAvaliacao tentativa = a.comAlavanca(MANUAL, false);

        assertSame("desligar o manual e no-op, nao estado novo", a, tentativa);
        assertEquals(AlavancaDeAvaliacao.Estado.LIGADA, tentativa.estado(MANUAL));
        assertTrue(tentativa.firmaSemJanela(MANUAL));
        assertTrue(tentativa.motivo(MANUAL).contains("fallback manual"));
    }

    // ------------------------------------------------------------------ E

    @Test
    public void alternarNaoMudaAInstanciaAnterior() {
        AlavancaDeAvaliacao antes = AlavancaDeAvaliacao.padraoDaCasa();
        AlavancaDeAvaliacao depois = antes.comAlavanca(WIFI, true);

        assertNotSame(antes, depois);
        assertEquals(AlavancaDeAvaliacao.Estado.DESLIGADA, antes.estado(WIFI));
        assertEquals(AlavancaDeAvaliacao.Estado.LIGADA, depois.estado(WIFI));
        assertEquals(2, depois.radiosColhendo());
    }

    @Test
    public void asDuasAlavancasDeRadioDesligadasSaoUmEstadoENaoUmaTelaVazia() {
        AlavancaDeAvaliacao a = AlavancaDeAvaliacao.padraoDaCasa().comAlavanca(BLE, false);

        assertTrue(a.nadaColhendoDeRadio());
        assertEquals(0, a.radiosColhendo());
        assertEquals(AlavancaDeAvaliacao.Estado.LIGADA, a.estado(MANUAL));
    }

    // ------------------------------------------------------------------ F

    @Test
    public void aChaveLigadaDoDiscoAcendeAAlavancaQueEFalsaNaoAcendeNada() {
        assertEquals(AlavancaDeAvaliacao.Estado.LIGADA,
                AlavancaDeAvaliacao.deChaveWifi("1").estado(WIFI));
        assertEquals(AlavancaDeAvaliacao.Estado.DESLIGADA,
                AlavancaDeAvaliacao.deChaveWifi("0").estado(WIFI));
    }

    @Test
    public void valorNaoReconhecidoNaChaveDegradaParaDesligadaComOMotivoEscrito() {
        AlavancaDeAvaliacao a = AlavancaDeAvaliacao.deChaveWifi("SIM");

        assertEquals(AlavancaDeAvaliacao.Estado.DESLIGADA, a.estado(WIFI));
        assertTrue("tem que dizer o que veio: " + a.motivo(WIFI),
                a.motivo(WIFI).contains("nao reconhecido") && a.motivo(WIFI).contains("SIM"));
        assertTrue(AlavancaDeAvaliacao.deChaveWifi(null).motivo(WIFI).contains("vazio"));
        assertTrue(AlavancaDeAvaliacao.deChaveWifi("  ").motivo(WIFI).contains("vazio"));
    }

    @Test
    public void lerAChaveNuncaApagaOPadraoDoBluetooth() {
        assertEquals(AlavancaDeAvaliacao.Estado.LIGADA, AlavancaDeAvaliacao.deChaveWifi("1").estado(BLE));
        assertEquals(AlavancaDeAvaliacao.Estado.LIGADA, AlavancaDeAvaliacao.deChaveWifi("x").estado(BLE));
    }

    // ------------------------------------------------------------------ G

    @Test
    public void oPedidoAcimaDoTetoDevolveFraseComONomeDoPedido() {
        AlavancaDeAvaliacao a = AlavancaDeAvaliacao.padraoDaCasa();

        String recusaWifi = a.recusaDeAutoridade(WIFI, "abrir a sessao da mesa 12");
        assertTrue(recusaWifi.contains("abrir a sessao da mesa 12"));
        assertTrue("a recusa tem que dizer o que o Wi-Fi pode: " + recusaWifi, recusaWifi.contains("corrobora"));
        assertTrue(a.recusaDeAutoridade(BLE, "marcar saida agora").contains("histerese"));
        assertTrue(a.recusaDeAutoridade(MANUAL, "fechar por mim").contains("MANUAL"));
    }

    @Test
    public void pedidoSemNomeNaoDeixaRecusaSemTexto() {
        String r = AlavancaDeAvaliacao.padraoDaCasa().recusaDeAutoridade(WIFI, "   ");

        assertTrue("veio: " + r, r.contains("o pedido nao foi dito"));
        assertFalse("a frase de tela nao pode conter null", r.contains("null"));
    }

    // ------------------------------------------------------------------ H

    @Test
    public void aLinhaDoConsoleDizNomeEstadoEscadaEMotivo() {
        String texto = AlavancaDeAvaliacao.padraoDaCasa().textoParaOConsole(WIFI);

        assertTrue("veio: " + texto, texto.startsWith("Wi-Fi do local: desligada"));
        assertTrue(texto.contains("so soma prova, nunca vira sessao"));
        assertTrue(texto.contains("wifi_vizinhos_ligado"));
    }

    @Test
    public void oNomeDeLojaNuncaExpoONomeDaConstante() {
        for (AlavancaDeAvaliacao.Alavanca a : AlavancaDeAvaliacao.Alavanca.values()) {
            String nome = AlavancaDeAvaliacao.nomeDe(a);
            assertTrue("veio: " + nome, !nome.contains("_") && nome.length() > 0);
            assertFalse("a tela nao pode expor a constante", nome.equals(a.name()));
        }
    }

    @Test
    public void nenhumaAlavancaEscreveFraseVaziaOuComNull() {
        AlavancaDeAvaliacao a = AlavancaDeAvaliacao.padraoDaCasa().comAlavanca(WIFI, true);
        for (AlavancaDeAvaliacao.Alavanca cada : AlavancaDeAvaliacao.Alavanca.values()) {
            String texto = a.textoParaOConsole(cada);
            assertTrue("frase de " + cada, texto != null && !texto.trim().isEmpty());
            assertFalse("vazou null na frase de " + cada, texto.contains("null"));
            assertTrue("motivo de " + cada, a.motivo(cada) != null && !a.motivo(cada).trim().isEmpty());
        }
    }
}
