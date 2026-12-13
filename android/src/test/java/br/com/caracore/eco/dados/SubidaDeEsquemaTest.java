// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dados;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SubidaDeEsquemaTest {

    @Test
    public void semMudancaDeVersaoNaoHaOrdemParaRodar() {
        assertEquals(0, SubidaDeEsquema.ordensPara(1, 1).length);
        assertEquals(0, SubidaDeEsquema.ordensPara(3, 2).length);
    }

    @Test
    public void todaOrdemDaSubidaEDeCriacaoIdempotente() {
        String[] ordens = SubidaDeEsquema.ordensPara(1, 2);
        assertEquals(EsquemaBanco.todasAsOrdens().length, ordens.length);
        for (String ordem : ordens) {
            assertTrue("ordem que nao cria objeto: " + ordem, ordem.startsWith("CREATE "));
            assertTrue("ordem sem IF NOT EXISTS: " + ordem, ordem.contains("IF NOT EXISTS"));
        }
    }

    @Test
    public void aSubidaNaoTemOrdemQueApagaLinha() {
        int escritas = 0;
        for (String ordem : SubidaDeEsquema.ordensPara(1, 9)) {
            String forma = ordem.trim().toUpperCase(java.util.Locale.ROOT);
            assertFalse("ordem que apaga tabela: " + ordem, forma.startsWith("DROP "));
            assertFalse("ordem que apaga linha: " + ordem, forma.startsWith("DELETE "));
            assertFalse("ordem que reescreve dado: " + ordem, forma.startsWith("INSERT "));
            if (!forma.startsWith("CREATE ")) {
                escritas++;
                assertTrue("a unica escrita da subida e o saneamento da janela aberta: " + ordem,
                        forma.startsWith("UPDATE JANELA_RADIO ")
                                && forma.contains("WHERE FIM_EM IS NULL"));
            }
        }
        assertEquals("a subida tem de ter exatamente o passo nomeado", 1, escritas);
    }

    @Test
    public void aTravaUnicaDaJanelaAbertaSobeComGuarda() {
        String trava = SubidaDeEsquema.idempotente(EsquemaBanco.INDICE_JANELA_ABERTA);
        assertTrue("a trava nao virou idempotente: " + trava,
                trava.startsWith("CREATE UNIQUE INDEX IF NOT EXISTS idx_janela_radio_aberta"));
        assertTrue("a trava perdeu a clausula parcial: " + trava,
                trava.endsWith("WHERE fim_em IS NULL"));
        assertEquals("ordem ja guardada nao ganha segunda guarda", trava,
                SubidaDeEsquema.idempotente(trava));
    }

    @Test
    public void aSubidaParaAV3SaneaAntesDeCriarATrava() {
        assertEquals("o lote da trava e uma versao do esquema", 3, EsquemaBanco.VERSAO);
        String[] ordens = SubidaDeEsquema.ordensPara(2, 3);
        assertEquals(EsquemaBanco.todasAsOrdens().length + 1, ordens.length);
        assertEquals("o saneamento entrou uma vez so", 1,
                ocorrencias(ordens, EsquemaBanco.FECHAR_DUPLICATAS_ABERTAS));
        assertEquals("a trava entrou uma vez so", 1,
                ocorrencias(ordens, SubidaDeEsquema.idempotente(EsquemaBanco.INDICE_JANELA_ABERTA)));
        int saneamento = indiceDe(ordens, EsquemaBanco.FECHAR_DUPLICATAS_ABERTAS);
        int trava = indiceDe(ordens, SubidaDeEsquema.idempotente(EsquemaBanco.INDICE_JANELA_ABERTA));
        assertTrue("o saneamento tem de rodar antes da trava: " + saneamento + " vs " + trava,
                saneamento >= 0 && saneamento < trava);
    }

    @Test
    public void oAparelhoDaV1SobeDiretoParaAV3ComATabelaAntesDoSaneamento() {
        String[] ordens = SubidaDeEsquema.ordensPara(1, 3);
        int tabela = indiceDe(ordens, SubidaDeEsquema.idempotente(EsquemaBanco.TABELA_JANELA_RADIO));
        int saneamento = indiceDe(ordens, EsquemaBanco.FECHAR_DUPLICATAS_ABERTAS);
        int trava = indiceDe(ordens, SubidaDeEsquema.idempotente(EsquemaBanco.INDICE_JANELA_ABERTA));
        assertTrue("tabela=" + tabela + " saneamento=" + saneamento + " trava=" + trava,
                tabela >= 0 && tabela < saneamento && saneamento < trava);
    }

    @Test
    public void aVersaoSeguinteNaoRepeteOSaneamento() {
        assertEquals("a v2 nao levava a trava", 0, ocorrencias(SubidaDeEsquema.ordensPara(1, 2),
                EsquemaBanco.FECHAR_DUPLICATAS_ABERTAS));
        assertEquals("a subida depois da v3 nao mexe em janela", 0,
                ocorrencias(SubidaDeEsquema.ordensPara(3, 4), EsquemaBanco.FECHAR_DUPLICATAS_ABERTAS));
    }

    private static int ocorrencias(String[] ordens, String procurada) {
        int total = 0;
        for (String ordem : ordens) {
            if (ordem.equals(procurada)) {
                total++;
            }
        }
        return total;
    }

    private static int indiceDe(String[] ordens, String procurada) {
        for (int i = 0; i < ordens.length; i++) {
            if (ordens[i].equals(procurada)) {
                return i;
            }
        }
        return -1;
    }

    @Test
    public void aVisaoEGatilhoTrocamSoOCabecalho() {
        assertEquals("CREATE VIEW IF NOT EXISTS v_x AS SELECT 1",
                SubidaDeEsquema.idempotente("CREATE VIEW v_x AS SELECT 1"));
        assertTrue(SubidaDeEsquema.idempotente("CREATE TRIGGER t AFTER UPDATE ON sessao BEGIN SELECT 1; END")
                .startsWith("CREATE TRIGGER IF NOT EXISTS t AFTER UPDATE ON sessao"));
        assertEquals("CREATE INDEX IF NOT EXISTS idx ON t(c)",
                SubidaDeEsquema.idempotente("CREATE INDEX idx ON t(c)"));
    }

    @Test
    public void formaDesconhecidaPassaComoEstaParaNaoVirarCicloDeFalha() {
        String alter = "ALTER TABLE sessao ADD COLUMN nova TEXT";
        assertEquals(alter, SubidaDeEsquema.idempotente(alter));
    }

    @Test
    public void aFalhaNomeiaOComecoDaOrdemEOmotivo() {
        String falha = SubidaDeEsquema.descreverFalha("CREATE TABLE muito_longa (a TEXT, b TEXT)",
                new RuntimeException("table ja existe"));
        assertTrue(falha.startsWith("CREATE TABLE muito_longa"));
        assertTrue(falha.contains("table ja existe"));
    }
}
