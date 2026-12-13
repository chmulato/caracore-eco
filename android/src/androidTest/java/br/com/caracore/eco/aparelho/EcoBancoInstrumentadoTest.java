// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.eco.aparelho;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;
import android.util.Log;

import androidx.test.platform.app.InstrumentationRegistry;

import br.com.caracore.eco.dados.EsquemaBanco;
import br.com.caracore.eco.dados.Executor;
import br.com.caracore.eco.dados.ProjetorBanco;
import br.com.caracore.eco.dominio.RegraAlerta;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A cartilha de aparelho do EcoBanco: o que o portao de mesa nao pode ver.
 *
 * Por que ela existe: as cinco cartilhas de `ferramentas/` e as onze de
 * `src/test/` exercitam dominio e dados com SQLite de mesa, e o SQLite de mesa
 * aceita `PRAGMA busy_timeout = 5000;` por qualquer porta. O Android nao. Foi o
 * `execSQL` desse pragma que derrubou `EcoAplicacao.onCreate` no pacote 1.0.0
 * publicado, e nada na casa avisou -- o crash so existia no aparelho. Esta
 * cartilha roda no aparelho, com o `SQLiteOpenHelper` e o `SQLiteDatabase`
 * verdadeiros, e cobra a abertura inteira.
 *
 * O que ela espera, tudo medido nesta rodada (AVD eco-qa-33, API 33, SQLite
 * 3.32.2, 30/11/2026): o pragma com assignment devolve uma linha e por isso so
 * passa pelo `rawQuery`; CREATE e INSERT passam pelo `rawQuery` com zero linhas;
 * `RETURNING` nem compila no motor do API 33, nas duas portas; e o
 * `busy_timeout` e por conexao -- a conexao que escreve fica nos cinco segundos
 * que o `onConfigure` pede, mas cada conexao nova da piscina de leitura do WAL
 * nasce com o default da plataforma (2500 aqui). Por isso os numeros de pragma
 * se cobram dentro de transacao, que e a unica porta que o Android cola na
 * conexao que escreve.
 *
 * O que ela apaga antes de cada caso: o banco do pacote. O `Application` do alvo
 * ja abriu o seu arquivo quando o runner subiu o processo, entao cada caso parte
 * de um arquivo zero para que `onCreate` seja realmente um `onCreate` -- a
 * conexao do Application fica no inode antigo e nao interfere nas contas daqui.
 */
public class EcoBancoInstrumentadoTest {

    private static final String TAG = "ecoqa-cartilha";

    /** As tabelas do EsquemaBanco, na ordem em que ele as declara. */
    private static final String[] TABELAS = {
        "zona", "tag", "sessao", "segmento", "transicao", "leitura", "alerta",
        "regra_alerta", "periodo", "inventario_amostra", "config", "janela_radio",
    };

    private static final String[] VISOES = {
        "v_ocupacao_atual", "v_resumo_turno", "v_arquivo_sessoes", "v_segmentos", "v_revisao",
    };

    private static final String GATILHO = "trg_sessao_updated_at";

    private EcoBanco banco;

    private Context contexto;

    @Before
    public void abrirDoZero() {
        contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        contexto.deleteDatabase(EcoBanco.ARQUIVO);
        File pasta = contexto.getDatabasePath(EcoBanco.ARQUIVO).getParentFile();
        new File(pasta, EcoBanco.ARQUIVO + "-wal").delete();
        new File(pasta, EcoBanco.ARQUIVO + "-shm").delete();
        banco = new EcoBanco(contexto);
    }

    @After
    public void fechar() {
        if (banco != null) {
            banco.close();
        }
    }

    // ------------------------------------------------------------------ abertura

    @Test
    public void a_primeira_abertura_sobe_o_esquema_inteiro() {
        List<String> tabelas = nomes("table");
        assertTrue("so o android_metadata nao e esquema: " + tabelas, tabelas.size() > 1);
        assertFalse("o esquema nao subiu: sobrou apenas android_metadata",
                tabelas.size() == 1 && "android_metadata".equals(tabelas.get(0)));
        Set<String> vistas = new HashSet<String>(tabelas);
        List<String> faltando = new ArrayList<String>();
        for (String tabela : TABELAS) {
            if (!vistas.contains(tabela)) {
                faltando.add(tabela);
            }
        }
        assertEquals("tabelas que o onCreate nao criou", "[]", faltando.toString());
        assertEquals("tabela demais no arquivo (" + TABELAS.length + " do esquema + android_metadata)",
                TABELAS.length + 1, tabelas.size());
        assertEquals("visoes do esquema", VISOES.length, nomes("view").size());
        assertEquals("gatilhos do esquema", 1, nomes("trigger").size());
        assertTrue("o gatilho de updated_at nao existe: " + nomes("trigger"),
                nomes("trigger").contains(GATILHO));
        for (String visao : VISOES) {
            assertTrue("visao ausente: " + visao, nomes("view").contains(visao));
        }
    }

    @Test
    public void o_numero_do_esquema_entrara_no_arquivo() {
        assertEquals("user_version depois de um onCreate verdadeiro",
                String.valueOf(EcoBanco.VERSAO), valor("PRAGMA user_version"));
    }

    @Test
    public void a_subida_de_versao_cria_o_que_falta_sem_apagar_dado() {
        // A subida real da loja: o arquivo que ja tem acervo no esquema 1 encontra o
        // app do esquema atual (v3). Como `ordensPara(1, VERSAO)` devolve as mesmas ordens
        // idempotentes de `todasAsOrdens()`, com o saneamento da janela aberta antes da
        // trava, retirar a tabela nova e o dado velho da outra tabela fotografam os dois
        // lados do contrato -- o que falta nasce, e o que existe fica onde estava.
        banco.executar(EsquemaBanco.insertConfig("sonda_subida", "guardado", 1L));
        banco.executar("DROP TABLE janela_radio");
        assertTrue("a sonda precisa comecar com a tabela do esquema 1 faltando",
                !nomes("table").contains("janela_radio"));
        int tabelasAntes = nomes("table").size();
        banco.onUpgrade(banco.getWritableDatabase(), 1, EcoBanco.VERSAO);
        assertEquals("a subida nao recriou o que faltava", tabelasAntes + 1, nomes("table").size());
        assertTrue("a subida recriou a tabela sem o indice",
                nomes("index").contains("idx_janela_radio_onde"));
        assertTrue("a subida recriou a tabela sem a trava da janela aberta",
                nomes("index").contains("idx_janela_radio_aberta"));
        assertEquals("o dado sumiu na subida", "guardado",
                valor("SELECT valor FROM config WHERE chave = 'sonda_subida'"));
        assertNull("a subida idempotente nao pode deixar falha: " + EcoBanco.falhaDeSubida(),
                EcoBanco.falhaDeSubida());
    }

    @Test
    public void a_descida_de_versao_nao_derruba_nem_perde_dado() {
        // Caminho real: o app antigo encontra o arquivo escrito por um app mais
        // novo (`user_version` acima de VERSAO) e reabre o banco. O numero e derivado
        // da constantes porque a v2 mudou o valor de referencia deste caso.
        banco.executar(EsquemaBanco.insertConfig("sonda_descida", "guardado", 1L));
        banco.executar("PRAGMA user_version = " + (EcoBanco.VERSAO + 1));
        banco.close();
        banco = new EcoBanco(contexto);
        assertEquals("o dado gravado pelo banco mais novo sumiu", "guardado",
                valor("SELECT valor FROM config WHERE chave = 'sonda_descida'"));
        assertTrue("a descida precisa nomear o motivo: " + EcoBanco.falhaDeSubida(),
                EcoBanco.falhaDeSubida() != null
                        && EcoBanco.falhaDeSubida().contains("banco mais novo"));
    }

    @Test
    public void os_cinco_segundos_de_lock_entraram_na_conexao_de_escrita() {
        // `busy_timeout` e por conexao, nao por arquivo (medido no API 33, 30/11/2026).
        // Lido pelo `consultar`, sem transacao, ele responde 2500: cada conexao nova da
        // piscina de leitura do WAL nasce com o default da plataforma, e o pragma
        // escrito numa conexao nao alcanca as outras. O que disputa lock de escrita e a
        // conexao que escreve, e dentro de transacao o Android cola toda ordem nela -- por
        // isso a cobra e pela transacao, nunca pela porta de leitura.
        final String[] naEscrita = new String[1];
        banco.emTransacao(new Runnable() {
            @Override
            public void run() {
                naEscrita[0] = valor("PRAGMA busy_timeout");
            }
        });
        Log.i(TAG, "leitura sem transacao (piscina do WAL): " + valor("PRAGMA busy_timeout"));
        assertEquals("busy_timeout efetivo na conexao que escreve",
                String.valueOf(EcoBanco.BUSY_TIMEOUT_MS), naEscrita[0]);
    }

    @Test
    public void chave_estrangeira_e_wal_continam_ligados() {
        assertEquals("foreign_keys", "1", valor("PRAGMA foreign_keys"));
        assertEquals("journal_mode", "wal", valor("PRAGMA journal_mode"));
    }

    // ------------------------------------------------------------------ primeira abertura da loja

    @Test
    public void a_loja_encontra_os_padroes_na_primeira_abertura() {
        assertEquals("zonas padrao", 3, contar("zona"));
        assertEquals("periodos padrao", 2, contar("periodo"));
        assertEquals("chaves de config padrao", 11, contar("config"));
        assertEquals("regras de alerta padrao", RegraAlerta.padrao().size(), contar("regra_alerta"));
    }

    @Test
    public void unidadeDeTagForaDoCatalogoERecusadaPeloSqlite() {
        try {
            banco.executar("INSERT INTO tag (codigo, unidade, rotulo, cadastrada_em) "
                    + "VALUES ('TAG-INVALIDA', 'PESSOA', '12', 1)");
            fail("unidade que nao representa objeto fisico foi aceita");
        } catch (SQLiteConstraintException esperada) {
            assertEquals(0, contar("tag"));
        }
    }

    @Test
    public void codigoDeTagDuplicadoERecusadoPeloSqlite() {
        banco.executar("INSERT INTO tag (codigo, unidade, codigo_objeto, rotulo, cadastrada_em) "
                + "VALUES ('TAG-UNICA', 'MESA', '12', 'Mesa 12', 1)");

        try {
            banco.executar("INSERT INTO tag (codigo, unidade, codigo_objeto, rotulo, cadastrada_em) "
                    + "VALUES ('TAG-UNICA', 'COMANDA', '44', 'Comanda 44', 2)");
            fail("codigo duplicado foi aceito");
        } catch (SQLiteConstraintException esperada) {
            assertEquals(1, contar("tag"));
        }
    }

    @Test
    public void purgaRealRespeitaLimitesEPreservaHistoricoEConfiguracao() {
        final long dia = 86_400_000L;
        long agora = 200L * dia;
        long corteLeituras = agora - 30L * dia;
        long corteAmostras = agora - 180L * dia;
        long[] deslocamentos = { -1L, 0L, 1L };
        for (long deslocamento : deslocamentos) {
            inserirLeitura(corteLeituras + deslocamento);
            inserirAmostra(corteAmostras + deslocamento);
        }

        long sessaoId = banco.inserir("INSERT INTO sessao (id_local, codigo_tag, codigo_zona, unidade,"
                + " entrada_em, confianca_entrada, estado, dia_local, minuto_entrada, created_at, updated_at)"
                + " VALUES ('preservar', 'TAG-1', 'SALAO', 'MESA', 1, 'ALTA', 'EM_CURSO',"
                + " '1970-01-01', 0, 1, 1)");
        banco.executar("INSERT INTO segmento (sessao_id, codigo_zona, rotulo_zona, inicio_em) VALUES ("
                + sessaoId + ", 'SALAO', 'Salao', 1)");
        banco.executar("INSERT INTO transicao (chave_serie, codigo_tag, codigo_zona, tipo, instante_fato,"
                + " instante_decisao, confianca, tecnologia, sessao_id, gravada_em) VALUES "
                + "('serie-1', 'TAG-1', 'SALAO', 'ENTRADA', 1, 1, 'ALTA', 'BLE', "
                + sessaoId + ", 1)");
        banco.executar("INSERT INTO alerta (codigo_regra, rotulo_regra, nivel, identificador_alvo, "
                + "rotulo_alvo, limite_ms, observado_ms, unidade, disparado_em) VALUES "
                + "('regra-1', 'Regra', 'AVISO', 'TAG-1', 'Mesa 1', 100, 100, 'MESA', 1)");
        banco.executar("INSERT INTO config (chave, valor, atualizado_em) "
                + "VALUES ('preservar_purga', 'sim', 1)");
        int configuracoesAntes = contar("config");

        long[] purga = new ProjetorBanco(banco).purgarVencidas(agora);

        assertEquals(1L, purga[0]);
        assertEquals(1L, purga[1]);
        assertEquals(corteLeituras, purga[2]);
        assertEquals(corteAmostras, purga[3]);
        assertEquals("o instante exatamente no corte ainda e retido", 2, contar("leitura"));
        assertEquals("a amostra exatamente no corte ainda e retida", 2, contar("inventario_amostra"));
        assertEquals("a sessao historica nao foi removida", 1, contar("sessao"));
        assertEquals("o segmento da sessao nao foi removido", 1, contar("segmento"));
        assertEquals("a transicao historica nao foi removida", 1, contar("transicao"));
        assertEquals("o alerta nao foi removido", 1, contar("alerta"));
        assertEquals("as configuracoes nao foram removidas", configuracoesAntes, contar("config"));
    }

    // ------------------------------------------------------------------ portas do Android

    @Test
    public void ordem_de_escrita_sem_linha_passa_sem_estourar() {
        banco.executar("CREATE TABLE sonda_rota (id INTEGER PRIMARY KEY, nota TEXT)");
        banco.executar("INSERT INTO sonda_rota (nota) VALUES ('uma')");
        banco.executar("UPDATE sonda_rota SET nota = 'duas' WHERE nota = 'uma'");
        assertEquals("a ordem de escrita chegou na tabela", 1, contar("sonda_rota"));
        assertEquals("e o UPDATE valeu", "duas", valor("SELECT nota FROM sonda_rota"));
        banco.executar("DROP TABLE sonda_rota");
    }

    @Test
    public void pragma_que_devolve_linha_nao_estoura_a_abertura() {
        // Este caso e o crash do 1.0.0 em miniatura: pelo execSQL ele morre com
        // "Queries can be performed using SQLiteDatabase query or rawQuery methods only.".
        // O numero se cobra dentro de transacao de proposito: fora dela a ordem cai na
        // piscina de leitura do WAL, e o que ela responde e o default da plataforma
        // (ver os_cinco_segundos_de_lock_entraram_na_conexao_de_escrita).
        final String[] trinta = new String[1];
        final String[] cinco = new String[1];
        banco.emTransacao(new Runnable() {
            @Override
            public void run() {
                banco.executar("PRAGMA busy_timeout = 3000");
                trinta[0] = valor("PRAGMA busy_timeout");
                banco.executar("PRAGMA busy_timeout = 5000");
                cinco[0] = valor("PRAGMA busy_timeout");
            }
        });
        assertEquals("pragma de escrita lido de volta na conexao que escreve", "3000", trinta[0]);
        assertEquals("e a volta para os cinco segundos", "5000", cinco[0]);
        banco.executar("PRAGMA foreign_keys");
        assertEquals("o pragma de leitura nao desligou a chave", "1", valor("PRAGMA foreign_keys"));
    }

    @Test
    public void o_inserir_devolve_o_rowid_da_linha_nova() {
        banco.executar("CREATE TABLE sonda_rowid (id INTEGER PRIMARY KEY, nota TEXT)");
        long rowid = banco.inserir("INSERT INTO sonda_rowid (nota) VALUES ('nova')");
        assertTrue("inserir() nao devolveu rowid: " + rowid, rowid > 0);
        assertEquals("a linha do rowid devolvido existe", 1,
                contar("sonda_rowid WHERE id = " + rowid));
        banco.executar("DROP TABLE sonda_rowid");
    }

    @Test
    public void returning_passa_pela_porta_de_leitura_quando_o_motor_o_conhece() {
        String versao = valor("SELECT sqlite_version()");
        Assume.assumeTrue("o motor SQLite " + versao + " do aparelho nem compila RETURNING; "
                + "rota exercitada so a partir do 3.35", motorCompilaReturning(versao));
        banco.executar("CREATE TABLE sonda_returning (id INTEGER PRIMARY KEY, nota TEXT)");
        banco.executar("INSERT INTO sonda_returning (nota) VALUES ('r') RETURNING id");
        assertEquals("o RETURNING escreveu pela porta de leitura", 1, contar("sonda_returning"));
        banco.executar("DROP TABLE sonda_returning");
    }

    // ------------------------------------------------------------------ instrumentos da cartilha

    /** Primeira coluna da primeira linha, como texto cru do SQLite do aparelho. */
    private String valor(String sql) {
        List<Executor.Fila> linhas = banco.consultar(sql);
        assertTrue("consulta sem linha: " + sql, linhas.size() > 0);
        return linhas.get(0).texto(0);
    }

    /** `contar("sonda_rota WHERE id = 3")` vale: o complemento vai colado no FROM. */
    private int contar(String deOnde) {
        return Integer.parseInt(valor("SELECT COUNT(*) FROM " + deOnde).trim());
    }

    private void inserirLeitura(long instante) {
        banco.executar("INSERT INTO leitura (codigo_tag, codigo_zona, leitor, rssi, instante_captura,"
                + " instante_recebimento, tecnologia) VALUES ('TAG-1', 'SALAO', 'LEITOR-1', -50, "
                + instante + ", " + instante + ", 'BLE')");
    }

    private void inserirAmostra(long instante) {
        banco.executar("INSERT INTO inventario_amostra (instante, codigo_zona, em_curso, pendentes) VALUES ("
                + instante + ", 'SALAO', 1, 0)");
    }

    private List<String> nomes(String tipo) {
        List<Executor.Fila> linhas = banco.consultar("SELECT name FROM sqlite_master WHERE type='"
                + tipo + "' AND name NOT LIKE 'sqlite_%' ORDER BY name");
        List<String> nomes = new ArrayList<String>();
        for (Executor.Fila linha : linhas) {
            nomes.add(linha.texto(0));
        }
        if ("table".equals(tipo)) {
            Log.i(TAG, "tabelas: " + nomes);
        }
        return nomes;
    }

    /** SQLite 3.35 e o primeiro com RETURNING (medido: o 3.32.2 do API 33 recusa o comando). */
    private static boolean motorCompilaReturning(String versao) {
        String[] partes = versao.split("\\.");
        if (partes.length < 2) {
            return false;
        }
        int maior = Integer.parseInt(partes[0].trim());
        int menor = Integer.parseInt(partes[1].trim());
        return maior > 3 || (maior == 3 && menor >= 35);
    }
}
