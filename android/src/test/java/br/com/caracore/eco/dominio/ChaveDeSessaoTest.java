// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** O pseudonimo e o que sobrevive no banco: ele nao pode mudar sem trocar as linhas ja gravadas. */
public class ChaveDeSessaoTest {

    private static final String ESTACAO = "Estacao-A";
    private static final String VETOR_BLUETOOTH =
            "b74a63215e8238b06a09ff6b8ccd7d3a49650a849dc5d228b933774c0518ef17";

    @Test
    public void pseudonimoSemFonteEcalculadoUmaUnicaVezESomenteHexadecimal() {
        String primeira = ChaveDeSessao.pseudonimo(ESTACAO);
        assertEquals(64, primeira.length());
        assertTrue(primeira.matches("[0-9a-f]{64}"));
        assertEquals(primeira, ChaveDeSessao.pseudonimo(ESTACAO));
    }

    @Test
    public void vetorConhecidoConfirmaQueAFormulaAntigaFoiPreservada() {
        assertEquals(VETOR_BLUETOOTH, ChaveDeSessao.pseudonimo(ESTACAO));
    }

    @Test
    public void identificadorBrutoNaoApareceNoPseudonimo() {
        assertFalse(ChaveDeSessao.pseudonimo(ESTACAO).contains(ESTACAO));
        assertFalse(ChaveDeSessao.pseudonimo("B").equals("B"));
    }

    @Test
    public void dominioDaFonteSeparaAsDuasLeiturasDaMesmaEstacao() {
        String semFonte = ChaveDeSessao.pseudonimo(ESTACAO);
        String wifi = ChaveDeSessao.pseudonimo("WIFI", ESTACAO);
        String bluetooth = ChaveDeSessao.pseudonimo("BLUETOOTH", ESTACAO);
        assertNotEquals(semFonte, wifi);
        assertNotEquals(wifi, bluetooth);
        assertEquals(64, wifi.length());
    }

    @Test
    public void observadorBluetoothContinuaGravandoAChaveSemDominio() {
        ObservadorBluetooth bluetooth = new ObservadorBluetooth();
        bluetooth.observar(ESTACAO, 1_000L);
        List<ObservadorBluetooth.PresencaPersistida> abertas = bluetooth.exportarPresencas();
        assertEquals(1, abertas.size());
        assertEquals(VETOR_BLUETOOTH, abertas.get(0).chave);
    }

    @Test
    public void asDuasFontesNaoDisputamAChaveDaMesmaEstacao() {
        ObservadorBluetooth bluetooth = new ObservadorBluetooth();
        bluetooth.observar(ESTACAO, 1_000L);
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        rede.varrer(Collections.singletonList(ESTACAO), 1_000L);

        String chaveBluetooth = bluetooth.exportarPresencas().get(0).chave;
        String chaveRede = rede.exportarPresencas().get(0).chave;
        assertNotEquals(chaveBluetooth, chaveRede);
        assertEquals(VETOR_BLUETOOTH, chaveBluetooth);
    }

    @Test
    public void whitespaceDoIdentificadorNAoAbrePassagemNova() {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        assertTrue(rede.observar(ESTACAO, 1_000L));
        assertFalse(rede.observar("  " + ESTACAO + "  ", 2_000L));
        assertEquals(1, rede.exportarPresencas().size());
    }
}
