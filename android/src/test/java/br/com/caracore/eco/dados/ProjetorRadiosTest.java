package br.com.caracore.eco.dados;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import br.com.caracore.eco.dominio.EstadoDosRadios;

/**
 * A gravacao das janelas de radio: uma linha por janela, a mesma linha que fecha, e o
 * reatamento do arquivo no dia em que o Android matou o processo.
 *
 * Executor falso de proposito, como em {@code ProjetorBancoRetencaoTest}: quando inserir,
 * quando atualizar e quando recusar e conta de mesa, e conta de mesa se prova sem
 * emulador. O SQLite de verdade entra em ferramentas/validar-esquema.bat (as guardas do
 * DDL) e na cartilha de aparelho (EcoBancoInstrumentadoTest), cada um no seu degrau.
 */
public class ProjetorRadiosTest {

    private static final long MINUTO = 60_000L;

    private final Escrivao exec = new Escrivao();
    private final ProjetorRadios projetor = new ProjetorRadios(exec);
    private final EstadoDosRadios radios = new EstadoDosRadios();

    @Test
    public void exigeUmExecutorPorqueSemEleNaoHaOndeGravar() {
        try {
            new ProjetorRadios(null);
            fail("projector sem porta deveria ser recusado");
        } catch (IllegalArgumentException esperado) {
            assertEquals("executor obrigatorio", esperado.getMessage());
        }
    }

    @Test
    public void aJanelaAbertaEaMesmaLinhaQueFecha() {
        projetor.conectar(radios);

        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, true, 0L);
        assertEquals("abrir o radio e uma linha so", 1, exec.escritas.size());
        String primeira = exec.escritas.get(0);
        assertTrue("fora da tabela de janelas: " + primeira, primeira.startsWith("INSERT INTO janela_radio"));
        assertTrue("a janela aberta nao pode nascer com fim: " + primeira,
                primeira.contains("VALUES ('BLUETOOTH', 1, 0, NULL, "));
        assertEquals(1L, projetor.escritas());
        assertEquals(0L, projetor.recusas());

        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, false, 5 * MINUTO);
        assertEquals("fechar e UPDATE na linha que abriu, nao INSERT de uma segunda janela",
                Arrays.asList("UPDATE janela_radio SET fim_em = " + (5 * MINUTO) + " WHERE id = 1",
                        "INSERT"),
                duasUltimas());
        assertEquals("a transicao conta duas escritas: o fechar da de antes e o abrir da nova",
                3L, projetor.escritas());
        assertTrue("a janela que abre depois do desligar comeca no instante da transicao: "
                + exec.escritas.get(2), exec.escritas.get(2)
                .contains("VALUES ('BLUETOOTH', 0, " + (5 * MINUTO) + ", NULL, "));
    }

    @Test
    public void relerOArquivoReligaAJanelaSemReescrever() {
        exec.janelas.add(linha(1L, "BLUETOOTH", false, 3 * MINUTO, null));
        exec.janelas.add(linha(7L, "WIFI", true, MINUTO, 2 * MINUTO));

        projetor.conectar(radios);

        assertTrue("restaurar nao escreve: " + exec.escritas, exec.escritas.isEmpty());
        assertEquals("leitura nao e recusa", 0L, projetor.recusas());
        assertEquals("a janela aberta de ontem continua a mesma linha", 3 * MINUTO,
                radios.janelaEmAndamento(EstadoDosRadios.Radio.BLUETOOTH).inicioMs);
        assertEquals("o trecho fechado do Wi-Fi voltou como estava", Boolean.TRUE,
                radios.estadoEm(EstadoDosRadios.Radio.WIFI, MINUTO + 1L));
        assertEquals(1, radios.janelasNoPeriodo(EstadoDosRadios.Radio.WIFI, true, 0L, 10 * MINUTO).size());

        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, true, 10 * MINUTO);

        assertEquals("o fechamento vai na linha lida do arquivo",
                "UPDATE janela_radio SET fim_em = " + (10 * MINUTO) + " WHERE id = 1",
                exec.escritas.get(0));
        assertEquals("e so depois dele nasce a linha do estado novo", 2, exec.escritas.size());
    }

    @Test
    public void radioNovoNoArquivoNaoDerrubaALeituraDosOutros() {
        exec.janelas.add(linha(1L, "GPS", true, MINUTO, null));
        exec.janelas.add(linha(2L, "WIFI", false, MINUTO, null));

        projetor.conectar(radios);

        assertEquals("o radio que o dominio nao conhece fica de fora", 1L, projetor.recusas());
        assertNull(radios.janelaEmAndamento(EstadoDosRadios.Radio.BLUETOOTH));
        assertEquals(MINUTO, radios.janelaEmAndamento(EstadoDosRadios.Radio.WIFI).inicioMs);
        assertTrue("a linha desconhecida nao virou escrita", exec.escritas.isEmpty());
    }

    @Test
    public void fechamentoSemLinhaAbertaERecusadoEmVezDeJanelaInventada() {
        projetor.conectar(radios);

        projetor.janelaFechada(new EstadoDosRadios.Janela(EstadoDosRadios.Radio.WIFI, true, 0L, MINUTO));

        assertTrue("fechar o que nao foi aberto nao pode escrever: " + exec.escritas, exec.escritas.isEmpty());
        assertEquals(1L, projetor.recusas());
        assertEquals(0L, projetor.escritas());
    }

    @Test
    public void inserirSemRowidViraRecusaENaoUmIdPerdido() {
        exec.rowidRecusado = true;
        projetor.conectar(radios);

        radios.registrar(EstadoDosRadios.Radio.WIFI, true, 0L);

        assertEquals("um INSERT que nao devolve rowid nao pode ser guardado como janela aberta",
                1L, projetor.recusas());
        assertEquals(0L, projetor.escritas());

        radios.registrar(EstadoDosRadios.Radio.WIFI, false, MINUTO);
        assertEquals("o fechamento cai em recusa porque nao ha id, e a reabertura que nao veio "
                + "de rowid conta a sua propria", 3L, projetor.recusas());
        assertEquals("nada foi contado como escrito", 0L, projetor.escritas());
        for (String sql : exec.escritas) {
            assertTrue("UPDATE de id que o banco nunca criou: " + sql, !sql.startsWith("UPDATE "));
        }
    }

    // ------------------------------------------------------------------ instrumentos

    /** As duas ordens do ultimo par abrir-fecha, com o INSERT abreviado: so a forma importa. */
    private List<String> duasUltimas() {
        String update = exec.escritas.get(1);
        String insert = exec.escritas.get(2).startsWith("INSERT INTO janela_radio") ? "INSERT" : exec.escritas.get(2);
        return Arrays.asList(update, insert);
    }

    private static Executor.Fila linha(long id, String radio, boolean ligado, long inicio, Long fim) {
        return new Executor.Fila(new String[] {
            String.valueOf(id), radio, ligado ? "1" : "0", String.valueOf(inicio),
            fim == null ? null : String.valueOf(fim.longValue())
        });
    }

    /** Grava tudo que recebe e devolve o que o arquivo de janelas contem. */
    private static final class Escrivao implements Executor {
        final List<String> escritas = new ArrayList<String>();
        final List<Executor.Fila> janelas = new ArrayList<Executor.Fila>();
        boolean rowidRecusado;
        private long ultimoRowid;

        @Override
        public void executar(String sql) {
            escritas.add(sql);
        }

        @Override
        public long inserir(String sql) {
            escritas.add(sql);
            if (rowidRecusado) {
                return -1L;
            }
            return ++ultimoRowid;
        }

        @Override
        public List<Executor.Fila> consultar(String sql) {
            assertTrue("so a consulta das janelas de radio e esperada aqui: " + sql,
                    EsquemaBanco.CONSULTA_JANELAS_RADIO.equals(sql));
            return new ArrayList<Executor.Fila>(janelas);
        }

        @Override
        public void emTransacao(Runnable trabalho) {
            trabalho.run();
        }
    }
}
