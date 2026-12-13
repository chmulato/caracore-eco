// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.security.PublicKey;

public class EstadoDaChaveTest {

    @Test
    public void aChaveOficialDaArvoreEstaPronta() {
        assertEquals(EstadoDaChave.PRONTA, ChaveDoCanal.estado());
        assertTrue(ChaveDoCanal.haChaveEmbutida());
        assertTrue(ChaveDoCanal.estado().permiteConferir());
        PublicKey chave = ChaveDoCanal.chavePublicaDoApp();
        assertNotNull(chave);
        assertEquals(44, chave.getEncoded().length);
    }

    @Test
    public void todoEstadoTemLinhaParaATela() {
        java.util.Set<String> textos = new java.util.HashSet<String>();
        for (EstadoDaChave estado : EstadoDaChave.values()) {
            String linha = estado.paraExibir();
            assertTrue("estado sem linha: " + estado, linha != null && linha.length() > 0);
            assertTrue("linha com acento: " + linha, linha.matches("[\\x20-\\x7E]+"));
            textos.add(linha);
        }
        assertEquals(5, EstadoDaChave.values().length);
        assertEquals("cada estado tem um motivo proprio", 5, textos.size());
    }

    @Test
    public void oPisoDoAparelhoTemNomeProprio() {
        assertEquals("canal parado: este Android nao fala Ed25519 nativo",
                EstadoDaChave.SEM_ED25519.paraExibir());
    }

    @Test
    public void soAProntaAbreOContato() {
        for (EstadoDaChave estado : EstadoDaChave.values()) {
            assertEquals(estado == EstadoDaChave.PRONTA, estado.permiteConferir());
        }
    }
}
