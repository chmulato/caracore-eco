// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dados;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import br.com.caracore.eco.dominio.AceitacaoDeCalibragem;
import br.com.caracore.eco.dominio.CalibragemDosRadios;
import br.com.caracore.eco.dominio.PerfilDeSinalUsb;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Gravar a calibragem da tela no arquivo que o aparelho reabre no ligamento seguinte.
 *
 * O que esta cartilha segura: uma calibragem torta nao entra meia no disco (ou entra tudo,
 * ou nao entra nada), nenhuma chave de fora da calibragem e escrita, e o numero que a tela
 * gravou e o numero que o leitor devolve dias depois. A ultima parte e a que importa: se a
 * prova olhasse so o SQL emitido, ela continuaria verde depois de alguem trocar a ordem das
 * colunas de `config` ou o formatador do numero, e a loja veria na tela um ajuste que o
 * radio nao esta fazendo.
 *
 * O executor falso guarda `config` de verdade -- recebe o INSERT OR REPLACE e responde o
 * SELECT -- porque so assim o ida e volta acontece na cartilha de mesa, sem SQLite e sem
 * emulador.
 */
public class ProjetorBancoCalibragemTest {

    private static final long AGORA = 1_700_000_000_000L;

    @Test
    public void calibragemAceitaEscreveUmaLinhaPorChaveNumaTransacaoSo() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();

        List<String> recusas = new ProjetorBanco(banco).gravarCalibragem(pedidos(
                "janela_sem_sinal_bluetooth_ms", "240000", "tom_nivel", "25"), AGORA);

        assertEquals(String.valueOf(recusas), 0, recusas.size());
        assertEquals("a calibragem abriu transacao por linha", 1, banco.transacoes);
        assertEquals(2, banco.comandos.size());
        for (int i = 0; i < banco.comandos.size(); i++) {
            String sql = banco.comandos.get(i);
            assertTrue("fora da tabela de ajustes: " + sql,
                    sql.startsWith("INSERT OR REPLACE INTO config (chave, valor, atualizado_em) VALUES ("));
            assertTrue("sem relogio da escrita: " + sql, sql.endsWith(AGORA + ")"));
        }
        assertEquals("240000", banco.config.get("janela_sem_sinal_bluetooth_ms"));
        assertEquals("25", banco.config.get("tom_nivel"));
    }

    @Test
    public void umValorForaDaFaixaSeguraOTodoEForaDoDisco() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();
        banco.config.put("janela_sem_sinal_rede_ms", "90000");

        List<String> recusas = new ProjetorBanco(banco).gravarCalibragem(pedidos(
                "janela_sem_sinal_bluetooth_ms", "120000", "janela_sem_sinal_rede_ms", "601000"), AGORA);

        assertEquals("so uma chave saiu da faixa", 1, recusas.size());
        assertTrue("a recusa nao cita o teto: " + recusas, recusas.get(0).contains("600000"));
        assertTrue("a recusa nao cita o numero torto: " + recusas, recusas.get(0).contains("601000"));
        assertEquals("meia calibragem entrou no disco", 0, banco.comandos.size());
        assertEquals("a transacao abriu para nao gravar nada", 0, banco.transacoes);
        assertEquals("90000", banco.config.get("janela_sem_sinal_rede_ms"));
        assertFalse("a chave aceita vazou num lote recusado",
                banco.config.containsKey("janela_sem_sinal_bluetooth_ms"));
    }

    @Test
    public void chaveDeForaDaCalibragemNaoEGravadaPorEstaTela() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();
        banco.config.put(EsquemaBanco.CHAVE_SOM_ALERTAS_LIGADO, "1");

        List<String> recusas = new ProjetorBanco(banco).gravarCalibragem(pedidos(
                EsquemaBanco.CHAVE_SOM_ALERTAS_LIGADO, "0"), AGORA);

        assertEquals(1, recusas.size());
        assertTrue("a recusa nao nomeia a chave: " + recusas,
                recusas.get(0).contains(EsquemaBanco.CHAVE_SOM_ALERTAS_LIGADO));
        assertEquals(0, banco.comandos.size());
        assertEquals("1", banco.config.get(EsquemaBanco.CHAVE_SOM_ALERTAS_LIGADO));
    }

    @Test
    public void loteVazioOuNuloNAoEscreveNemAbreTransacao() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();
        ProjetorBanco projetor = new ProjetorBanco(banco);

        assertEquals(0, projetor.gravarCalibragem(new TreeMap<String, String>(), AGORA).size());
        assertEquals(0, projetor.gravarCalibragem(null, AGORA).size());
        assertEquals("pedir para gravar nada gravou alguma coisa", 0, banco.comandos.size());
        assertEquals(0, banco.transacoes);
    }

    @Test
    public void valorGravadoVoltaPeloLeitorEAsDuasBaseesOEntendem() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();

        new ProjetorBanco(banco).gravarCalibragem(pedidos(
                "janela_sem_sinal_bluetooth_ms", "240000", "descoberta_classica_ligada", "0",
                "tom_frequencia_hz", "880", "tom_duracao_ms", "1200", "tom_nivel", "25"), AGORA);

        Map<String, String> disco = new RecomposerBanco(banco).carregarConfig();
        assertEquals("a leitura perdeu linha", 5, disco.size());

        CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(disco);
        assertEquals(240_000L, calibragem.valorDe(CalibragemDosRadios.Parametro.JANELA_BLUETOOTH));
        assertTrue(calibragem.ajustada(CalibragemDosRadios.Parametro.JANELA_BLUETOOTH));
        assertTrue("o motivo se perdeu no ida e volta: "
                + calibragem.motivoDe(CalibragemDosRadios.Parametro.JANELA_BLUETOOTH),
                calibragem.motivoDe(CalibragemDosRadios.Parametro.JANELA_BLUETOOTH).contains("240000"));
        assertFalse("a descoberta voltou ligada do disco", calibragem.descobertaClassicaLigada());
        assertEquals(CalibragemDosRadios.Parametro.JANELA_REDE.padrao(),
                calibragem.valorDe(CalibragemDosRadios.Parametro.JANELA_REDE));
        assertFalse("o que a tela nao tocou apareceu ajustado",
                calibragem.ajustada(CalibragemDosRadios.Parametro.JANELA_REDE));

        PerfilDeSinalUsb tom = PerfilDeSinalUsb.deConfig(disco);
        assertEquals(880, tom.frequenciaHz());
        assertEquals(1_200L, tom.duracaoMs());
        assertEquals(25, tom.nivel());
        assertEquals("48000 Hz, s16le, mono, 1200 ms, tom de 880 hz", tom.formatoAberto());
        assertTrue("a altura anunciada nao caiu com o nivel", tom.alturaDePico() < 19_660);
        assertEquals(1_200L * 48L, tom.amostras());
    }

    @Test
    public void voltarAoPadraoGravaONumeroDaCasaEContinuaAjusteDaLoja() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();
        ProjetorBanco projetor = new ProjetorBanco(banco);
        CalibragemDosRadios.Parametro varredura = CalibragemDosRadios.Parametro.VARREDURA_WIFI;
        projetor.gravarCalibragem(pedidos(varredura.chave(), "40000"), AGORA);
        assertEquals("40000", banco.config.get(varredura.chave()));

        AceitacaoDeCalibragem volta = CalibragemDosRadios.validar(varredura, String.valueOf(varredura.padrao()));
        assertTrue(volta.motivo(), volta.aceita());
        assertTrue("o padrao nao se anunciou como volta: " + volta.motivo(), volta.voltouAoPadrao());
        projetor.gravarCalibragem(pedidos(varredura.chave(), String.valueOf(volta.valor())), AGORA + 1L);

        assertEquals("5000", banco.config.get(varredura.chave()));
        CalibragemDosRadios reaberta = CalibragemDosRadios.deConfig(new RecomposerBanco(banco).carregarConfig());
        assertEquals(5_000L, reaberta.valorDe(varredura));
        assertTrue("de volta ao padrao apagou a linha e perdeu a assinatura do ajuste",
                reaberta.ajustada(varredura));
    }

    @Test
    public void calibragemNaoPisaNasChavesQueODiscoJaTinha() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();
        banco.config.put(EsquemaBanco.CHAVE_RETENCAO_LEITURAS_DIAS, "45");
        banco.config.put(EsquemaBanco.CHAVE_FONTE_COBERTURA, "bluetooth");

        new ProjetorBanco(banco).gravarCalibragem(pedidos("varredura_wifi_ms", "8000"), AGORA);

        Map<String, String> disco = new RecomposerBanco(banco).carregarConfig();
        assertEquals("a calibragem mexeu em linha alheia", 3, disco.size());
        assertEquals("45", disco.get(EsquemaBanco.CHAVE_RETENCAO_LEITURAS_DIAS));
        assertEquals("bluetooth", disco.get(EsquemaBanco.CHAVE_FONTE_COBERTURA));
        assertEquals("8000", disco.get("varredura_wifi_ms"));
    }

    @Test
    public void asNoveChavesDaTelaVoltamTodasPeloLeitor() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();
        Map<String, String> pedidos = new TreeMap<String, String>();
        for (CalibragemDosRadios.Parametro parametro : CalibragemDosRadios.Parametro.values()) {
            pedidos.put(parametro.chave(), String.valueOf(parametro.ehLigado() ? 0L : parametro.minimo()));
        }
        String[] tons = { PerfilDeSinalUsb.CHAVE_FREQUENCIA, PerfilDeSinalUsb.CHAVE_DURACAO,
                PerfilDeSinalUsb.CHAVE_NIVEL };
        String[] valores = { "100", "50", "100" };
        for (int i = 0; i < tons.length; i++) {
            pedidos.put(tons[i], valores[i]);
        }

        List<String> recusas = new ProjetorBanco(banco).gravarCalibragem(pedidos, AGORA);

        assertEquals(String.valueOf(recusas), 0, recusas.size());
        assertEquals(9, banco.comandos.size());
        Map<String, String> disco = new RecomposerBanco(banco).carregarConfig();
        assertEquals(9, disco.size());
        CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(disco);
        for (CalibragemDosRadios.Parametro parametro : CalibragemDosRadios.Parametro.values()) {
            assertEquals(parametro + " nao voltou o minimo gravado", parametro.minimo(),
                    calibragem.valorDe(parametro));
        }
        assertFalse(calibragem.descobertaClassicaLigada());
        PerfilDeSinalUsb tom = PerfilDeSinalUsb.deConfig(disco);
        assertEquals(100, tom.frequenciaHz());
        assertEquals(50L, tom.duracaoMs());
        assertEquals(100, tom.nivel());
        assertEquals("48000 Hz, s16le, mono, 50 ms, tom de 100 hz", tom.formatoAberto());
        assertEquals(50L * 48L, tom.amostras());
    }

    @Test
    public void asChavesDeCalibragemNaoAparecemNoPovoamentoDoPrimeiroDia() {
        String semear = String.join(" ", EsquemaBanco.popularPadroes(AGORA));
        for (CalibragemDosRadios.Parametro parametro : CalibragemDosRadios.Parametro.values()) {
            assertFalse("o primeiro dia ja escrevia " + parametro.chave(),
                    semear.contains("'" + parametro.chave() + "'"));
        }
        String[] tons = { PerfilDeSinalUsb.CHAVE_FREQUENCIA, PerfilDeSinalUsb.CHAVE_DURACAO,
                PerfilDeSinalUsb.CHAVE_NIVEL };
        for (int i = 0; i < tons.length; i++) {
            assertFalse("o primeiro dia ja escrevia " + tons[i], semear.contains("'" + tons[i] + "'"));
        }
    }

    private static Map<String, String> pedidos(String... pares) {
        Map<String, String> mapa = new TreeMap<String, String>();
        for (int i = 0; i < pares.length; i += 2) {
            mapa.put(pares[i], pares[i + 1]);
        }
        return mapa;
    }

    /**
     * Um `config` que existe de verdade: recebe o INSERT OR REPLACE que o projector emite e
     * devolve no SELECT, para o ida e volta acontecer na cartilha de mesa.
     */
    private static final class ExecutorGravandoConfig implements Executor {
        final Map<String, String> config = new TreeMap<String, String>();
        final List<String> comandos = new ArrayList<String>();
        int transacoes;

        @Override
        public void executar(String sql) {
            comandos.add(sql);
            if (sql.startsWith("INSERT OR REPLACE INTO config")) {
                String[] pares = chaveEValor(sql);
                config.put(pares[0], pares[1]);
            }
        }

        @Override
        public long inserir(String sql) {
            throw new UnsupportedOperationException(sql);
        }

        @Override
        public List<Fila> consultar(String sql) {
            if (sql.equals("SELECT chave, valor FROM config ORDER BY chave")) {
                List<Fila> linhas = new ArrayList<Fila>();
                for (Map.Entry<String, String> entrada : config.entrySet()) {
                    linhas.add(new Fila(new String[] { entrada.getKey(), entrada.getValue() }));
                }
                return linhas;
            }
            throw new UnsupportedOperationException(sql);
        }

        @Override
        public void emTransacao(Runnable trabalho) {
            transacoes++;
            trabalho.run();
        }

        private static String[] chaveEValor(String sql) {
            int a = sql.indexOf('\'');
            int b = sql.indexOf('\'', a + 1);
            int c = sql.indexOf('\'', b + 1);
            int d = sql.indexOf('\'', c + 1);
            assertTrue("ordem de config sem as duas chaves: " + sql, a >= 0 && b > a && c > b && d > c);
            return new String[] { sql.substring(a + 1, b), sql.substring(c + 1, d) };
        }
    }
}
