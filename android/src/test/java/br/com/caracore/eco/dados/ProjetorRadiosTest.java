// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dados;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
    public void aberturaRecusadaPelaTravaFechaALinhaVelhaETentaDeNovo() {
        exec.insertsRecusados = 1;
        radios.definirOuvidor(projetor);

        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, true, 10 * MINUTO);

        assertTrue("a primeira tentativa e o INSERT recusado: " + exec.escritas.get(0),
                exec.escritas.get(0).startsWith("INSERT INTO janela_radio"));
        assertEquals("o saramento fecha a linha velha onde a nova comeca",
                "UPDATE janela_radio SET fim_em = " + (10 * MINUTO) + " WHERE radio = 'BLUETOOTH'"
                        + " AND fim_em IS NULL",
                exec.escritas.get(1));
        assertTrue("e tenta o INSERT de novo: " + exec.escritas.get(2),
                exec.escritas.get(2).startsWith("INSERT INTO janela_radio"));
        assertEquals("fechar a velha e abrir a nova contam duas escritas", 2L, projetor.escritas());
        assertEquals(1L, projetor.aberturasRecuperadas());
        assertEquals(0L, projetor.aberturasTravadas());
        assertEquals(0L, projetor.recusas());

        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, false, 12 * MINUTO);
        assertEquals("a janela que valeu e a que foi fechada pela propria id",
                "UPDATE janela_radio SET fim_em = " + (12 * MINUTO) + " WHERE id = 1",
                exec.escritas.get(3));
    }

    @Test
    public void aRecusaQueNemOSaramentoCedeViraContadorSemMentirParaAMemoria() {
        exec.insertsRecusados = 99;
        radios.definirOuvidor(projetor);

        radios.registrar(EstadoDosRadios.Radio.WIFI, true, 0L);

        assertEquals("fechar a linha velha ainda e uma escrita no disco", 1L, projetor.escritas());
        assertEquals("a abertura que nao valeu fica contada, e nao engolida", 1L,
                projetor.aberturasTravadas());
        assertEquals(0L, projetor.aberturasRecuperadas());
        assertEquals(0L, projetor.recusas());

        radios.registrar(EstadoDosRadios.Radio.WIFI, false, MINUTO);
        assertEquals("fechar o que nao tem linha continua sendo recusa contada", 1L, projetor.recusas());
        for (String sql : exec.escritas) {
            assertTrue("fechamento de id que o banco nunca criou: " + sql, !sql.contains("WHERE id = "));
        }
    }

    @Test
    public void aRecusaDeUmRadioNaoDerrubaOLivroDoOutro() {
        projetor.conectar(radios);
        radios.registrar(EstadoDosRadios.Radio.WIFI, true, 0L);

        exec.insertsRecusados = 99;
        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, true, MINUTO);
        assertEquals(1L, projetor.aberturasTravadas());

        exec.insertsRecusados = 0;
        radios.registrar(EstadoDosRadios.Radio.WIFI, false, 2 * MINUTO);
        assertTrue("a janela do WIFI que ja estava na memoria fecha pela propria id: " + exec.escritas,
                exec.escritas.contains("UPDATE janela_radio SET fim_em = " + (2 * MINUTO)
                        + " WHERE id = 1"));
        assertEquals("a recusa do outro radio nao virou recusa do WIFI", 1L,
                projetor.aberturasTravadas());
    }

    @Test
    public void recusaNoFechamentoDoSaramentoViraTravadaSemMexerNoMapa() {
        exec.janelas.add(linha(5L, "BLUETOOTH", false, 3 * MINUTO, null));
        projetor.conectar(radios);

        exec.insertsRecusados = 1;
        exec.fechamentoDoSaramentoRecusado = true;
        projetor.janelaAberta(new EstadoDosRadios.Janela(EstadoDosRadios.Radio.BLUETOOTH,
                true, 10 * MINUTO, 0L));

        assertEquals("o saramento tentou fechar a linha velha onde a nova comecaria",
                "UPDATE janela_radio SET fim_em = " + (10 * MINUTO) + " WHERE radio = 'BLUETOOTH'"
                        + " AND fim_em IS NULL",
                exec.escritas.get(1));
        assertEquals("ordem recusada nao conta como escrita", 0L, projetor.escritas());
        assertEquals("a abertura que nao passou fica contada", 1L, projetor.aberturasTravadas());
        assertEquals(0L, projetor.aberturasRecuperadas());
        assertEquals(0L, projetor.recusas());

        projetor.janelaFechada(new EstadoDosRadios.Janela(EstadoDosRadios.Radio.BLUETOOTH,
                true, 10 * MINUTO, 12 * MINUTO));
        assertTrue("o mapa continua na linha que o arquivo tambem manteve aberta: " + exec.escritas,
                exec.escritas.contains("UPDATE janela_radio SET fim_em = " + (12 * MINUTO)
                        + " WHERE id = 5"));
        assertEquals(1L, projetor.escritas());
    }

    @Test
    public void aberturaNovaRecusadaDepoisDoFechamentoSoltaOIdVelhoDoMapa() {
        exec.janelas.add(linha(5L, "BLUETOOTH", false, 3 * MINUTO, null));
        projetor.conectar(radios);

        exec.insertsRecusados = 2;
        projetor.janelaAberta(new EstadoDosRadios.Janela(EstadoDosRadios.Radio.BLUETOOTH,
                true, 10 * MINUTO, 0L));

        assertEquals("so o fechamento da linha velha venceu", 1L, projetor.escritas());
        assertEquals(1L, projetor.aberturasTravadas());
        assertEquals(0L, projetor.aberturasRecuperadas());

        projetor.janelaFechada(new EstadoDosRadios.Janela(EstadoDosRadios.Radio.BLUETOOTH,
                true, 10 * MINUTO, 12 * MINUTO));
        assertEquals("sem linha aberta no mapa, o fechamento e recusado em vez de inventar",
                1L, projetor.recusas());
        for (String sql : exec.escritas) {
            assertTrue("UPDATE por id de linha que ja fechou: " + sql, !sql.contains("WHERE id = "));
        }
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

    /**
     * O prazo que recorta a reabertura e o que a loja escreveu na config, nao um numero que esta
     * arquivo carrega. Sem esta prova, o corte de ProjetoBancoRetencaoTest e o recorte desta leitura
     * poderiam divergir em silencio: a tela mostraria menos minutos do que o arquivo guarda.
     */
    @Test
    public void aReaberturaPedeORecorteQueAPadraoDaCasaMarca() {
        long antes = System.currentTimeMillis();
        projetor.conectar(radios);
        long depois = System.currentTimeMillis();

        long corte = corteLido();
        long dia = 86_400_000L;
        assertTrue("o recorte veio de outro prazo: " + corte,
                corte >= antes - EsquemaBanco.RETENCAO_JANELAS_PADRAO_DIAS * dia
                        && corte <= depois - EsquemaBanco.RETENCAO_JANELAS_PADRAO_DIAS * dia);
    }

    @Test
    public void oRecorteDaReaberturaObedeceAPrazoCurtoDaLoja() {
        exec.config.put(EsquemaBanco.CHAVE_RETENCAO_JANELAS_DIAS, "7");
        long antes = System.currentTimeMillis();
        projetor.conectar(radios);
        long depois = System.currentTimeMillis();

        long dia = 86_400_000L;
        assertTrue("a config de sete dias nao governou a leitura: " + corteLido(),
                corteLido() >= antes - 7L * dia && corteLido() <= depois - 7L * dia);
    }

    private long corteLido() {
        String sql = exec.ultimaConsultaDeJanelas;
        assertTrue("o projector nao reler o arquivo na abertura: " + sql, sql != null);
        String resto = sql.substring(sql.indexOf("inicio_em >= ") + "inicio_em >= ".length());
        return Long.parseLong(resto.substring(0, resto.indexOf(' ')));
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
        final Map<String, String> config = new HashMap<String, String>();
        /** A ultima SELECT de janelas recebida, para a prova do prazo ler o corte pedido. */
        String ultimaConsultaDeJanelas;
        boolean rowidRecusado;
        /** Quantos INSERT ainda recusam com a mensagem da trava, para a prova do saramento. */
        int insertsRecusados;
        /** Recusa o UPDATE de fechamento do saramento, como o CHECK faria com o relogio recuado. */
        boolean fechamentoDoSaramentoRecusado;
        private long ultimoRowid;

        @Override
        public void executar(String sql) {
            escritas.add(sql);
            if (fechamentoDoSaramentoRecusado && sql.contains(" WHERE radio = '")
                    && sql.endsWith(" AND fim_em IS NULL")) {
                throw new IllegalStateException(
                        "CHECK constraint failed: fim_em >= inicio_em (codigo 1)");
            }
        }

        @Override
        public long inserir(String sql) {
            escritas.add(sql);
            if (rowidRecusado) {
                return -1L;
            }
            if (insertsRecusados > 0) {
                insertsRecusados--;
                throw new IllegalStateException(
                        "UNIQUE constraint failed: index 'idx_janela_radio_aberta'");
            }
            return ++ultimoRowid;
        }

        @Override
        public List<Executor.Fila> consultar(String sql) {
            if (sql.startsWith("SELECT valor FROM config WHERE chave = ")) {
                String valor = config.get(sql.substring(sql.indexOf('\'') + 1, sql.lastIndexOf('\'')));
                return valor == null ? new ArrayList<Executor.Fila>()
                        : Arrays.asList(new Executor.Fila(new String[] { valor }));
            }
            assertTrue("so a consulta das janelas de radio e esperada aqui: " + sql,
                    sql.startsWith("SELECT id, radio, ligado, inicio_em, fim_em FROM janela_radio"
                            + " WHERE (inicio_em >= "));
            assertTrue("a reabertura tem de chamar a janela em andamento seja ela mais velha que o prazo: "
                    + sql, sql.contains("OR fim_em IS NULL) ORDER BY radio, inicio_em"));
            ultimaConsultaDeJanelas = sql;
            return new ArrayList<Executor.Fila>(janelas);
        }

        @Override
        public void emTransacao(Runnable trabalho) {
            trabalho.run();
        }
    }
}
