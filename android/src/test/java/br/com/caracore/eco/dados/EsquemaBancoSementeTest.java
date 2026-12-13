// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dados;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * A semente do arquivo novo: o que existe antes de qualquer toque no balcao.
 *
 * E daqui que sai a prova de que um aparelho recem-instalado nao tem escolha de
 * leitura registrada. Sem essa distincao, a tela dele diria "leitura pausada" e
 * oferecera "retomar" para alguem que nunca tocou no app.
 */
public class EsquemaBancoSementeTest {

    @Test
    public void arquivoNovoNaoRegraEscolhaDeLeituraBluetooth() {
        for (String ordem : EsquemaBanco.popularPadroes(1_700_000_000_000L)) {
            assertFalse("a semente escreveu a vontade do operador: " + ordem,
                    ordem.contains(EsquemaBanco.CHAVE_LEITURA_BLUETOOTH_DESEJADA));
        }
    }

    @Test
    public void arquivoNovoNaoRegraFonteDeCoberturaEscolhida() {
        for (String ordem : EsquemaBanco.popularPadroes(1_700_000_000_000L)) {
            assertFalse("a semente escolheu uma fonte pelo operador: " + ordem,
                    ordem.contains(EsquemaBanco.CHAVE_FONTE_COBERTURA));
        }
    }

    @Test
    public void chaveDaVontadeSoApareceQuemEscreveEOFechamentoDeEscolha() {
        // Sem esta linha as duas varreduras acima seriam vazias por acidente: a chave
        // existe e e escrevivel, mas somente por quem registrou uma escolha.
        String ordem = EsquemaBanco.insertConfig(EsquemaBanco.CHAVE_LEITURA_BLUETOOTH_DESEJADA, "1",
                1_700_000_000_000L);
        assertTrue(ordem.contains(EsquemaBanco.CHAVE_LEITURA_BLUETOOTH_DESEJADA));
        assertTrue(ordem.contains("INTO config"));
    }

    @Test
    public void sementeContinuaEscrevindoOQueOPeradorNaoDecidiu() {
        String[] ordens = EsquemaBanco.popularPadroes(1_700_000_000_000L);
        assertTrue("a semente encolheu: " + ordens.length, ordens.length > 10);
        int configs = 0;
        for (String ordem : ordens) {
            if (ordem.contains("INTO config")) {
                configs++;
            }
        }
        assertEquals("doze ajustes de politica nascem com o arquivo", 12, configs);
    }
}
