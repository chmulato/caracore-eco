// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dados;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import br.com.caracore.eco.dominio.Confianca;
import br.com.caracore.eco.dominio.EstadoSessao;
import br.com.caracore.eco.dominio.MotorResidencia;
import br.com.caracore.eco.dominio.OuvidorDoMotor;
import br.com.caracore.eco.dominio.PoliticaSessao;
import br.com.caracore.eco.dominio.Sessao;
import br.com.caracore.eco.dominio.UnidadeSessao;
import br.com.caracore.eco.dominio.ZonaConfig;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class RecomposerBancoTest {

    private static final long ENTRADA = 1_000L;
    private static final long HORIZONTE = 2_000L;

    @Test
    public void recomporRestauraConfiguracaoPersistidaECatalogoAtivo() {
        ExecutorFalso exec = new ExecutorFalso();
        exec.zonas = Collections.singletonList(fila(
                "SALAO", "Salao", "AREA", "-68", "-84", "-95", "3", "6000", "2", "16000",
                "20000", "45000", "0", "600000", "10800000"));
        exec.periodos = Collections.singletonList(fila(
                "ALMOCO", "Almoco", "660", "870", "2700000", null, "60", "1"));
        exec.regras = Collections.singletonList(fila(
                "AVISO", "Proximo do limite", "SESSAO", "SALAO", "AVISO",
                "0", "0", "0", "300000", "0", "1"));
        exec.tags = Arrays.asList(
                fila("T1", "MESA", "7", "Mesa 7", "1"),
                fila("T2", "COMANDA", "8", "Comanda 8", "0"));
        exec.alertas = Collections.singletonList(fila(
                "REVISAO", "Confirmar saida", "REVISAO", "T1", "Mesa 7", "120000",
                "130000", "tempo", "1800", "0", "1", "1900", "gestor"));
        exec.config = Arrays.asList(
                fila(EsquemaBanco.CHAVE_TOLERANCIA_EMENDA_MS, "25000"),
                fila(EsquemaBanco.CHAVE_AMOSTRAGEM_INVENTARIO_MS, "15000"),
                fila(EsquemaBanco.CHAVE_ATRASO_MAXIMO_AMOSTRA_MS, "60000"),
                fila(EsquemaBanco.CHAVE_EXIGIR_CATALOGO, "0"),
                fila(EsquemaBanco.CHAVE_PERMITIR_SOBREPOSICAO, "1"));

        RecomposerBanco.Acervo acervo = new RecomposerBanco(exec).recompor(HORIZONTE);

        assertEquals(1, acervo.zonas.size());
        assertEquals("SALAO", acervo.zonas.get(0).codigo());
        assertEquals(1, acervo.periodos.size());
        assertEquals(2_700_000L, acervo.periodos.get(0).limiteResidenciaMs());
        assertEquals(1, acervo.regras.size());
        assertEquals("AVISO", acervo.regras.get(0).nivel().name());
        assertEquals(2, acervo.catalogo.tamanho());
        assertNotNull(acervo.catalogo.buscarAtiva("T1"));
        assertNull(acervo.catalogo.buscarAtiva("T2"));
        assertEquals(1, acervo.alertasAbertos.size());
        assertTrue(acervo.alertasAbertos.get(0).foiReconhecido());
        assertEquals("gestor", acervo.alertasAbertos.get(0).reconhecidoPor());
        assertEquals(25_000L, acervo.politica.toleranciaEmendaMs());
        assertEquals(15_000L, acervo.politica.intervaloAmostragemInventarioMs());
        assertEquals(60_000L, acervo.politica.atrasoMaximoAceitoDeAmostraMs());
        assertFalse(acervo.politica.abrirSomenteComCatalogo());
        assertTrue(acervo.politica.permitirSobreposicao());
    }

    @Test
    public void politicaUsaPadroesParaConfiguracaoAusenteOuInvalida() {
        Map<String, String> config = new HashMap<String, String>();
        config.put(EsquemaBanco.CHAVE_TOLERANCIA_EMENDA_MS, "invalida");
        config.put(EsquemaBanco.CHAVE_ATRASO_MAXIMO_AMOSTRA_MS, " ");
        config.put(EsquemaBanco.CHAVE_PERMITIR_SOBREPOSICAO, "0");

        PoliticaSessao politica = new RecomposerBanco(new ExecutorFalso()).politicaDeConfig(config);
        PoliticaSessao padrao = PoliticaSessao.padrao();

        assertEquals(padrao.toleranciaEmendaMs(), politica.toleranciaEmendaMs());
        assertEquals(padrao.atrasoMaximoAceitoDeAmostraMs(), politica.atrasoMaximoAceitoDeAmostraMs());
        assertEquals(padrao.intervaloAmostragemInventarioMs(), politica.intervaloAmostragemInventarioMs());
        assertTrue(politica.abrirSomenteComCatalogo());
        assertFalse(politica.permitirSobreposicao());
    }

    @Test
    public void sessaoRecompostaReaplicaPerdaERecuperacaoDeSinal() {
        ExecutorFalso exec = new ExecutorFalso();
        exec.sessoes = Collections.singletonList(sessao("S8", "EM_CURSO", null, 1_900L, null));
        exec.segmentos = Collections.singletonList(fila("SALAO", "Salao", String.valueOf(ENTRADA), null));
        exec.transicoes = Arrays.asList(
                fila("PERDA", "1400", "AREA"),
                fila("RECUPERACAO", "1600", "AREA"));

        Sessao sessao = new RecomposerBanco(exec).sessaoPorIdLocal("S8", HORIZONTE);

        assertNotNull(sessao);
        assertEquals(EstadoSessao.EM_CURSO, sessao.estado());
        assertEquals(1_000L, sessao.duracaoMs(HORIZONTE));
        assertEquals(200L, sessao.tempoCegoMs());
        assertEquals(800L, sessao.duracaoObservadaMs(HORIZONTE));
        assertEquals(1_000L, sessao.somaSegmentosMs(HORIZONTE));
        assertNotNull(sessao.segmentoAberto());
    }

    @Test
    public void sessaoInvalidadaRecompostaContinuaForaDaContabilidade() {
        ExecutorFalso exec = new ExecutorFalso();
        exec.sessoes = Collections.singletonList(sessao("S9", "INVALIDA", null, 1_800L, "ajuste manual"));
        exec.segmentos = Collections.singletonList(fila("SALAO", "Salao", String.valueOf(ENTRADA), null));

        Sessao sessao = new RecomposerBanco(exec).sessaoPorIdLocal("S9", HORIZONTE);

        assertNotNull(sessao);
        assertEquals(EstadoSessao.INVALIDA, sessao.estado());
        assertEquals(1_800L, sessao.saidaEm());
        assertEquals(Confianca.INFERIDA, sessao.confiancaSaida());
        assertEquals(800L, sessao.somaSegmentosMs(HORIZONTE));
        assertFalse(sessao.estado().contaParaEstatistica());
        assertEquals("ajuste manual", sessao.observacao());
    }

    @Test
    public void replayDeEmendaReaplicaBuracoCegoEContadorSemUsarColunaDerivada() {
        ExecutorFalso exec = new ExecutorFalso();
        exec.sessoes = Collections.singletonList(sessao("S10", "EM_CURSO", null, 1_900L, null));
        exec.segmentos = Collections.singletonList(fila("SALAO", "Salao", String.valueOf(ENTRADA), null));
        exec.transicoes = Arrays.asList(
                fila("SAIDA", "1500", "AREA"),
                fila("ENTRADA", "1800", "AREA"));
        exec.quantidadeEntradas = 2L;

        Sessao sessao = new RecomposerBanco(exec).sessaoPorIdLocal("S10", HORIZONTE);

        assertEquals(1, sessao.contadorEmendas());
        assertEquals(300L, sessao.tempoEmendaCegoMs());
        assertEquals(300L, sessao.tempoCegoMs());
    }

    @Test
    public void transicoesAvulsasPreservamOInstanteEAFonteDaEvidencia() {
        ExecutorFalso exec = new ExecutorFalso();
        exec.transicoes = Collections.singletonList(fila(
                "T1@SALAO", "ENTRADA", "1000", "1100", "ALTA", "entrada", "3", "0", "-65", "BLE"));

        List<br.com.caracore.eco.dominio.Transicao> transicoes =
                new RecomposerBanco(exec).transicoesAvulsas();

        assertEquals(1, transicoes.size());
        assertEquals(1_000L, transicoes.get(0).instanteFato());
        assertEquals(1_100L, transicoes.get(0).instanteDecisao());
        assertEquals("BLE", transicoes.get(0).tecnologia().name());
    }

    /**
     * Lida com {@code inteiro}, um NULL da coluna de sinal viria 0 dBm: a leitura mais forte que
     * existe, que passa na guarda de faixa e contaria como prova de presenca dentro do raio.
     */
    @Test
    public void transicaoSemMedidaDeSinalNaoViraZeroDbm() {
        ExecutorFalso exec = new ExecutorFalso();
        exec.transicoes = Collections.singletonList(fila(
                "T1@SALAO", "ENTRADA", "1000", "1100", "ALTA", "entrada", "3", "0", null, "BLE"));

        List<br.com.caracore.eco.dominio.Transicao> transicoes =
                new RecomposerBanco(exec).transicoesAvulsas();

        assertEquals(1, transicoes.size());
        assertNull(transicoes.get(0).rssiUltimo());
    }

    @Test
    public void fusoDoRelatorioVoltaDaConfiguracaoDaInstalacao() {
        RecomposerBanco recomposer = new RecomposerBanco(new ExecutorFalso());
        Map<String, String> config = new HashMap<String, String>();
        config.put(EsquemaBanco.CHAVE_FUSO_INSTALACAO, " America/Sao_Paulo ");

        assertEquals("America/Sao_Paulo", recomposer.fusoDeInstalacao(config).getID());
        config.put(EsquemaBanco.CHAVE_FUSO_INSTALACAO, "  ");
        assertEquals(java.util.TimeZone.getDefault(), recomposer.fusoDeInstalacao(config));
    }

    @Test
    public void motorRecompostoNaoReciclaIdDeSessaoFechadaForaDaJanela() {
        ExecutorFalso exec = new ExecutorFalso();
        exec.zonas = Collections.singletonList(fila(
                "SALAO", "Salao", "AREA", "-68", "-84", "-95", "3", "6000", "2", "16000",
                "20000", "45000", "0", "600000", "10800000"));
        exec.tags = Collections.singletonList(fila("NOVA", "MESA", "9", "Mesa 9", "1"));
        exec.abertas = Collections.singletonList(sessao("S12", "EM_CURSO", null, 1_900L, null));
        exec.segmentos = Collections.singletonList(fila("SALAO", "Salao", String.valueOf(ENTRADA), null));
        exec.idsPersistidos = Arrays.asList(fila("S12"), fila("S41"));

        MotorResidencia motor = new RecomposerBanco(exec).motorRecomposto(HORIZONTE, OuvidorDoMotor.NADA);
        Sessao restaurada = motor.sessaoDaTag("T1");

        assertNotNull(restaurada);
        assertEquals(1, motor.abertas().size());
        motor.marcarEntradaManual("NOVA", "SALAO", HORIZONTE);
        assertEquals("S42", motor.sessaoDaTag("NOVA").idLocal());
        assertEquals(2, motor.abertas().size());
    }

    private static Executor.Fila sessao(String id, String estado, String saida, long ultimoAvistamento,
            String observacao) {
        return fila("1", id, "T1", "SALAO", "MESA", "7", String.valueOf(ENTRADA), "ALTA", "entrada",
                estado, saida, String.valueOf(ultimoAvistamento), null, null, observacao);
    }

    private static Executor.Fila fila(String... valores) {
        return new Executor.Fila(valores);
    }

    private static final class ExecutorFalso implements Executor {
        private List<Fila> zonas = Collections.emptyList();
        private List<Fila> periodos = Collections.emptyList();
        private List<Fila> regras = Collections.emptyList();
        private List<Fila> tags = Collections.emptyList();
        private List<Fila> config = Collections.emptyList();
        private List<Fila> alertas = Collections.emptyList();
        private List<Fila> sessoes = Collections.emptyList();
        private List<Fila> abertas = Collections.emptyList();
        private List<Fila> segmentos = Collections.emptyList();
        private List<Fila> transicoes = Collections.emptyList();
        private List<Fila> idsPersistidos = Collections.emptyList();
        private long quantidadeEntradas = 1L;

        @Override
        public void executar(String sql) {
        }

        @Override
        public long inserir(String sql) {
            return 1L;
        }

        @Override
        public List<Fila> consultar(String sql) {
            if (sql.startsWith("SELECT id_local FROM sessao")) {
                return idsPersistidos;
            }
            if (sql.contains("FROM sessao") && sql.contains("estado IN")) {
                return abertas;
            }
            if (sql.contains("FROM sessao")) {
                return sessoes;
            }
            if (sql.contains("FROM segmento")) {
                return segmentos;
            }
            if (sql.contains("COUNT(*) FROM transicao")) {
                return Collections.singletonList(fila(String.valueOf(quantidadeEntradas)));
            }
            if (sql.contains("FROM transicao")) {
                return transicoes;
            }
            if (sql.contains("FROM periodo")) {
                return periodos;
            }
            if (sql.contains("FROM regra_alerta")) {
                return regras;
            }
            if (sql.contains("FROM alerta")) {
                return alertas;
            }
            if (sql.contains("FROM zona")) {
                return zonas;
            }
            if (sql.contains("FROM tag")) {
                return tags;
            }
            if (sql.contains("FROM config")) {
                return config;
            }
            return new ArrayList<Fila>();
        }

        @Override
        public void emTransacao(Runnable trabalho) {
            trabalho.run();
        }
    }
}
