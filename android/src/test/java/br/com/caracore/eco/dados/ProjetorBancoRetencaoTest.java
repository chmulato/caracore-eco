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
        long agora = 200L * DIA;

        long[] purga = new ProjetorBanco(banco).purgarVencidas(agora);

        assertEquals(1L, purga[0]);
        assertEquals(1L, purga[1]);
        assertEquals(agora - 30L * DIA, purga[2]);
        assertEquals(agora - 180L * DIA, purga[3]);
        assertEquals(2, banco.comandos.size());
        assertTrue(banco.comandos.get(0).startsWith("DELETE FROM leitura "));
        assertTrue(banco.comandos.get(1).startsWith("DELETE FROM inventario_amostra "));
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
        final List<String> comandos = new ArrayList<String>();

        @Override
        public void executar(String sql) {
            comandos.add(sql);
            if (sql.startsWith("DELETE FROM leitura WHERE instante_captura < ")) {
                removerAntes(leituras, limite(sql));
            } else if (sql.startsWith("DELETE FROM inventario_amostra WHERE instante < ")) {
                removerAntes(amostras, limite(sql));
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
            throw new UnsupportedOperationException(sql);
        }

        @Override
        public void emTransacao(Runnable trabalho) {
            trabalho.run();
        }

        private static long limite(String sql) {
            return Long.parseLong(sql.substring(sql.lastIndexOf(' ') + 1));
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
