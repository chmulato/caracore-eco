// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dados;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class ProjetorBancoRetencaoTest {

    private static final long DIA = 86_400_000L;

    @Test
    public void retencaoPadraoApagaSomenteLeituraCruaEInventarioVencido() {
        ExecutorFalso banco = new ExecutorFalso();
        banco.leituras.addAll(Arrays.asList(169L * DIA, 170L * DIA, 171L * DIA));
        banco.amostras.addAll(Arrays.asList(19L * DIA, 20L * DIA, 21L * DIA));
        banco.janelas.addAll(Arrays.asList(new long[] { 19L * DIA, 21L * DIA },
                new long[] { 21L * DIA, 22L * DIA }, new long[] { 199L * DIA, -1L }));
        long agora = 200L * DIA;

        long[] purga = new ProjetorBanco(banco).purgarVencidas(agora);

        assertEquals(1L, purga[0]);
        assertEquals(1L, purga[1]);
        assertEquals(agora - 30L * DIA, purga[2]);
        assertEquals(agora - 180L * DIA, purga[3]);
        assertEquals(1L, purga[4]);
        assertEquals(agora - 180L * DIA, purga[5]);
        assertEquals(3, banco.comandos.size());
        assertTrue(banco.comandos.get(0).startsWith("DELETE FROM leitura "));
        assertTrue(banco.comandos.get(1).startsWith("DELETE FROM inventario_amostra "));
        assertTrue("a janela vencida fica no arquivo: " + banco.comandos.get(2),
                banco.comandos.get(2).startsWith("DELETE FROM janela_radio WHERE inicio_em < "));
    }

    /**
     * A janela que ainda nao fechou nao sai com o prazo. Se saisse, o proximo flap do radio
     * nasceria uma segunda linha aberta para o mesmo radio -- o indice unico da tabela recusa o
     * INSERT, e o trecho em andamento ficaria sem comeco gravado nenhum.
     */
    @Test
    public void aJanelaAindaAbertaSobreviveAoCorteDeJanelas() {
        ExecutorFalso banco = new ExecutorFalso();
        long agora = 400L * DIA;
        banco.janelas.add(new long[] { 10L * DIA, -1L });
        banco.janelas.add(new long[] { 11L * DIA, 12L * DIA });

        long[] purga = new ProjetorBanco(banco).purgarVencidas(agora);

        assertEquals("so a fechada antiga saiu: " + banco.comandos.get(2), 1L, purga[4]);
        assertEquals("a aberta de dez dias de idade ainda e a janela atual", 1, banco.janelas.size());
        assertEquals(10L * DIA, banco.janelas.get(0)[0]);
    }

    @Test
    public void valoresConfiguradosSubstituemOsPrazosPadraoDeRetencao() {
        ExecutorFalso banco = new ExecutorFalso();
        banco.config.put(EsquemaBanco.CHAVE_RETENCAO_LEITURAS_DIAS, "2");
        banco.config.put(EsquemaBanco.CHAVE_RETENCAO_AMOSTRAS_DIAS, "7");
        long agora = 20L * DIA;

        long[] purga = new ProjetorBanco(banco).purgarVencidas(agora);

        assertEquals(agora - 2L * DIA, purga[2]);
        assertEquals(agora - 7L * DIA, purga[3]);
    }

    @Test
    public void configuracaoCorrompidaUsaRetencaoPadrao() {
        ExecutorFalso banco = new ExecutorFalso();
        banco.config.put(EsquemaBanco.CHAVE_RETENCAO_LEITURAS_DIAS, "trinta");
        long agora = 200L * DIA;

        long[] purga = new ProjetorBanco(banco).purgarVencidas(agora);

        assertEquals(agora - 30L * DIA, purga[2]);
        assertEquals(agora - 180L * DIA, purga[3]);
    }

    private static final class ExecutorFalso implements Executor {
        final Map<String, String> config = new HashMap<String, String>();
        final List<Long> leituras = new ArrayList<Long>();
        final List<Long> amostras = new ArrayList<Long>();
        /** Uma janela por linha: {inicio_em, fim_em}, com fim negativo querendo dizer NULL. */
        final List<long[]> janelas = new ArrayList<long[]>();
        final List<String> comandos = new ArrayList<String>();

        @Override
        public void executar(String sql) {
            comandos.add(sql);
            if (sql.startsWith("DELETE FROM leitura WHERE instante_captura < ")) {
                removerAntes(leituras, limite(sql));
            } else if (sql.startsWith("DELETE FROM inventario_amostra WHERE instante < ")) {
                removerAntes(amostras, limite(sql));
            } else if (sql.startsWith("DELETE FROM janela_radio WHERE inicio_em < ")) {
                removerJanelaVencida(sql);
            }
        }

        @Override
        public long inserir(String sql) {
            throw new UnsupportedOperationException(sql);
        }

        @Override
        public List<Fila> consultar(String sql) {
            if (sql.startsWith("SELECT valor FROM config WHERE chave = ")) {
                String chave = sql.substring(sql.indexOf('\'') + 1, sql.lastIndexOf('\''));
                String valor = config.get(chave);
                return valor == null ? new ArrayList<Fila>()
                        : Arrays.asList(new Fila(new String[] { valor }));
            }
            if (sql.equals("SELECT COUNT(*) FROM leitura")) {
                return Arrays.asList(new Fila(new String[] { String.valueOf(leituras.size()) }));
            }
            if (sql.equals("SELECT COUNT(*) FROM inventario_amostra")) {
                return Arrays.asList(new Fila(new String[] { String.valueOf(amostras.size()) }));
            }
            if (sql.equals("SELECT COUNT(*) FROM janela_radio")) {
                return Arrays.asList(new Fila(new String[] { String.valueOf(janelas.size()) }));
            }
            throw new UnsupportedOperationException(sql);
        }

        @Override
        public void emTransacao(Runnable trabalho) {
            trabalho.run();
        }

        private static long limite(String sql) {
            return Long.parseLong(sql.substring(sql.lastIndexOf(' ') + 1));
        }

        /**
         * Apaga como o SQLite apagaria, e nao pelo caminho mais facil: o corte vem do meio da
         * ordem, porque a frase continua com a guarda da linha aberta. Sem a guarda no SQL, o
         * falso deixa de parecer o banco e a prova de cima passaria sem nada provar.
         */
        private void removerJanelaVencida(String sql) {
            assertTrue("o corte de janelas tem de deixar a linha aberta fora: " + sql,
                    sql.endsWith(" AND fim_em IS NOT NULL"));
            String resto = sql.substring(sql.indexOf("inicio_em < ") + "inicio_em < ".length());
            long corte = Long.parseLong(resto.substring(0, resto.indexOf(' ')));
            Iterator<long[]> iterador = janelas.iterator();
            while (iterador.hasNext()) {
                long[] janela = iterador.next();
                if (janela[0] < corte && janela[1] >= 0L) {
                    iterador.remove();
                }
            }
        }

        private static void removerAntes(List<Long> instantes, long limite) {
            Iterator<Long> iterador = instantes.iterator();
            while (iterador.hasNext()) {
                if (iterador.next().longValue() < limite) {
                    iterador.remove();
                }
            }
        }
    }
}
