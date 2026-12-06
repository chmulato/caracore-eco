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
        for (String ordem : SubidaDeEsquema.ordensPara(1, 9)) {
            String forma = ordem.trim().toUpperCase(java.util.Locale.ROOT);
            assertFalse("ordem que apaga tabela: " + ordem, forma.startsWith("DROP "));
            assertFalse("ordem que apaga linha: " + ordem, forma.startsWith("DELETE "));
            assertFalse("ordem que reescreve dado: " + ordem, forma.startsWith("INSERT "));
        }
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
