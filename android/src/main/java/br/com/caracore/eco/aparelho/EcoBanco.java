// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import br.com.caracore.eco.dados.EsquemaBanco;
import br.com.caracore.eco.dados.Executor;
import br.com.caracore.eco.dados.SubidaDeEsquema;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * O SQLite do aparelho, visto pelo resto do app como um Executor.
 *
 * O que este arquivo e: a unica porta do app para o arquivo de banco. Ele
 * implementa a mesma interface que a bancada usa (ferramentas/ExecutorSqlite3),
 * e e isso que faz o ProjetorBanco e o RecompiladorBanco serem o mesmo
 * byte-code no celular e na bancada.
 *
 * Por que a chave estrangeira se liga em onConfigure e nao em onCreate: o
 * SQLite so cobra FOREIGN KEY quando a conexao pede, e o pedido e no-op dentro
 * de transacao. Quem abre a conexao e o proprio framework, entao o lugar certo
 * e antes de qualquer ordem, uma vez por conexao. onOpen seria tarde demais:
 * entre abrir e pedir, uma fila ja poderia ter escrito trecho sem visita.
 *
 * O que deliberadamente nao existe aqui: uma copia do numero do esquema e um
 * passo de subida que derruba o app. O numero mora em um lugar so,
 * {@link EsquemaBanco#VERSAO} -- esta classe apenas o entrega ao
 * {@code SQLiteOpenHelper}. A subida, quando a primeira versao pos-publicacao
 * mudar o esquema, roda ordens idempotentes de {@link SubidaDeEsquema} e
 * registra cada falha no diagnostico em vez de lancar: subir de versao nao pode
 * virar ciclo de abertura e fechamento, e o arquivo da loja nao pode ser
 * apagado para "consertar". O pacote publicado de hoje ainda e o esquema 1, entao
 * nenhuma subida rodou em aparelho ainda -- o primeiro aparelho a instalar o pacote
 * do esquema atual sobe direto de 1 para a versao de {@link EsquemaBanco#VERSAO},
 * com o saneamento da v3 antes da trava, e e a cartilha de aparelho que cobre o caminho.
 *
 * O que a bancada nao pode provar sobre este arquivo: ele importa Android, e o
 * portao de bancada compila dominio + dados sem android.jar. A prova dele e, por
 * isso, de compilacao, e e o que ferramentas/validar-camada-dados.bat faz quando
 * o SDK esta na maquina. Comportamento so se confere no aparelho, e a cartilha
 * que faz isso e src/androidTest/java/br/com/caracore/eco/aparelho/
 * EcoBancoInstrumentadoTest.java: ela abre este banco num AVD e cobra o esquema
 * inteiro. Foi a falta dela que deixou o 1.0.0 publicado morrer na abertura; o
 * motivo esta no cabecalho de onConfigure.
 */
public final class EcoBanco extends SQLiteOpenHelper implements Executor {

    /** Nome do arquivo dentro do app. A fonte e o {@link EsquemaBanco}; mudar la abre outro arquivo. */
    public static final String ARQUIVO = EsquemaBanco.NOME_ARQUIVO;

    /** A versao do esquema tem um dono so: {@link EsquemaBanco#VERSAO}. Esta linha e o apelido do aparelho. */
    public static final int VERSAO = EsquemaBanco.VERSAO;

    /**
     * A ultima subida que teve ordem recusada, ou {@code null}. Lida pela tela
     * de suporte: e o unico lugar em que a falha de subida aparece, porque o
     * app nao pode morrer para contar que nao conseguiu subir.
     */
    private static volatile String falhaDeSubida;

    static String falhaDeSubida() {
        return falhaDeSubida;
    }

    /** Cinco segundos esperando o lock em vez de estourar: radio e operador escrevem juntos. */
    static final int BUSY_TIMEOUT_MS = 5000;

    /**
     * A ordem de abertura, na porta que ela aceita. Sem ponto e virgula: um statement
     * por chamada. Ver o cabecalho de {@link #onConfigure} para o por que do rawQuery.
     */
    private static final String PRAGMA_BUSY_TIMEOUT = "PRAGMA busy_timeout = " + BUSY_TIMEOUT_MS;

    private final SQLiteDatabase escreve;

    public EcoBanco(Context contexto) {
        super(contexto.getApplicationContext(), ARQUIVO, null, VERSAO);
        this.escreve = getWritableDatabase();
    }

    // ------------------------------------------------------------------ abertura

    /**
     * Ordem de abertura de cada conexao.
     *
     * O `busy_timeout` nao vai por `execSQL` porque esse pragma devolve uma linha,
     * e o Android recusa statement com linha de saida na porta de escrita: medido no
     * aparelho (API 33, 30/11/2026) contra o pacote 1.0.0 publicado, o `execSQL`
     * derrubava `SQLiteOpenHelper.getWritableDatabase`, que derrubava
     * {@code EcoAplicacao.onCreate}, e o app morria antes de desenhar a primeira
     * tela com
     * "SQLiteException: unknown error (code 0 SQLITE_OK): Queries can be performed
     * using SQLiteDatabase query or rawQuery methods only.". A porta de quem devolve
     * linha e `rawQuery`, e o numero que volta dela e a prova de que os 5 s entraram
     * na conexao -- nao se confia em pragma escrito.
     *
     * O alcance desse numero, medido no mesmo aparelho: `busy_timeout` e por conexao,
     * nao por arquivo. A conexao que escreve fica nos 5 s; cada conexao nova da piscina
     * de leitura do WAL nasce com o default da plataforma (2500 lido em 30/11/2026),
     * e o pragma escrito numa nao alcanca as outras. Nada ai esta fora do que se quer:
     * no WAL o leitor nao espera lock, quem espera e a que escreve -- radio e operador
     * escrevendo juntos -- e e ela que este pragma condi. Cobrar o numero pela porta de
     * leitura e a cartilha que explica, caso os_cinco_segundos_de_lock_entraram_na_conexao_de_escrita.
     */
    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
        db.enableWriteAheadLogging();
        try (Cursor cursor = db.rawQuery(PRAGMA_BUSY_TIMEOUT, null)) {
            if (!cursor.moveToFirst()) {
                throw new IllegalStateException("o pragma de abertura nao devolveu linha: "
                        + PRAGMA_BUSY_TIMEOUT);
            }
            int efetivo = cursor.getInt(0);
            if (efetivo != BUSY_TIMEOUT_MS) {
                throw new IllegalStateException("busy_timeout efetivo de " + efetivo
                        + " ms, esperado " + BUSY_TIMEOUT_MS + " ms");
            }
        }
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String[] ordens = EsquemaBanco.todasAsOrdens();
        for (int i = 0; i < ordens.length; i++) {
            db.execSQL(ordens[i]);
        }
        String[] padroes = EsquemaBanco.popularPadroes(System.currentTimeMillis());
        for (int i = 0; i < padroes.length; i++) {
            db.execSQL(padroes[i]);
        }
    }

    /**
     * A subida do esquema, sem derrubar o app e sem apagar nada.
     *
     * Cada ordem vem de {@link SubidaDeEsquema}: criacao idempotente -- tabela, indice, visao
     * ou gatilho que ja existe passa reto -- e, na subida para a v3, o saneamento nomeado das
     * janelas abertas duplicadas antes da trava. Uma ordem recusada nao vira excecao -- ela entra em
     * {@link #falhaDeSubida()} e a abertura segue, porque a alternativa seria o
     * ciclo "abriu, subiu, estourou, fechou" que o pacote 1.0.0 publicado ja
     * mostrou uma vez. O arquivo fica como estava em tudo o que a ordem nao
     * alcancou, e o diagnostico diz o que ficou de fora.
     */
    @Override
    public void onUpgrade(SQLiteDatabase db, int antigo, int novo) {
        StringBuilder falhas = new StringBuilder();
        for (String ordem : SubidaDeEsquema.ordensPara(antigo, novo)) {
            try {
                db.execSQL(ordem);
            } catch (RuntimeException recusada) {
                if (falhas.length() > 0) {
                    falhas.append(" | ");
                }
                falhas.append(SubidaDeEsquema.descreverFalha(ordem, recusada));
            }
        }
        falhaDeSubida = falhas.length() == 0 ? null : falhas.toString();
    }

    /**
     * Banco mais novo que o app: o lojista instalou um pacote anterior por cima
     * do atual. O padrao do Android lanca e o app nao abre. Aqui nao se apaga
     * nada e nao se lanca: o esquema e aditivo, entao o app antigo le o que ja
     * conhece, e a tela de suporte nomeia o caso. Voltar de versao sem perder o
     * historico e o que interessa; "consertar" apagando o arquivo custaria a
     * historia da loja.
     */
    @Override
    public void onDowngrade(SQLiteDatabase db, int antigo, int novo) {
        falhaDeSubida = "banco mais novo que o app (v" + antigo + " > v" + novo
                + "): dados preservados; instale o pacote atual para voltar a subir";
    }

    // ------------------------------------------------------------------ Executor

    /**
     * Ordem sem resultado, pela porta que o Android manda.
     *
     * A tabela de rotas foi medida no aparelho (API 33, SQLite 3.32.2, sonda de
     * 30/11/2026): `execSQL` recusa statement que devolve linha, e `rawQuery`
     * aceita ate o que escreve (CREATE e INSERT passam por ela com zero linhas).
     * Entao o que tem cara de linha sai pelo `rawQuery`, com o Cursor consumido e
     * fechado aqui dentro, e o resto fica no `execSQL`, que e a porta que reclama
     * alto quando a ordem nao vale.
     *
     * O `RETURNING` entra na lista por medida, nao por medo: no motor do API 33 ele
     * nem compila (syntax error nas duas portas), e nos motores 3.35+ ele devolve
     * linha, que e o caso que derruba o `execSQL`. Quem precisa do numero devolvido
     * usa `consultar`, que devolve linhas de proposito.
     */
    @Override
    public void executar(String sql) {
        if (devolveLinha(sql)) {
            try (Cursor cursor = escreve.rawQuery(sql, null)) {
                // getCount() e o que da a passada: sem ler, o pragma nao vale nada.
                cursor.getCount();
            }
            return;
        }
        escreve.execSQL(sql);
    }

    /** A forma do statement, nao o conteudo do dado: pragma e RETURNING sao os dois casos medidos. */
    private static boolean devolveLinha(String sql) {
        String forma = sql.trim().toUpperCase(Locale.ROOT);
        return forma.startsWith("PRAGMA") || forma.contains("RETURNING");
    }

    /**
     * O rowid da linha que acabou de nascer, sem reler nada. Pela porta
     * execSQL nao ha resultado de volta, entao o caminho e a statement
     * compilada: mesma SQL, outra saida.
     */
    @Override
    public long inserir(String sql) {
        return escreve.compileStatement(sql).executeInsert();
    }

    /**
     * Leitura por posicao, como na bancada. Android devolve Cursor, nao lista de
     * linhas: cada consulta abre um Cursor e ele e fechado aqui, dentro do
     * mesmo ciclo de vida da chamada, porque Cursor aberto e conexao presa.
     */
    @Override
    public List<Fila> consultar(String sql) {
        Cursor cursor = escreve.rawQuery(sql, null);
        List<Fila> linhas = new ArrayList<Fila>();
        try {
            int colunas = cursor.getColumnCount();
            while (cursor.moveToNext()) {
                String[] valores = new String[colunas];
                for (int i = 0; i < colunas; i++) {
                    valores[i] = cursor.isNull(i) ? null : cursor.getString(i);
                }
                linhas.add(new Fila(valores));
            }
        } finally {
            cursor.close();
        }
        return linhas;
    }

    /**
     * Transacao de verdade no aparelho: ou tudo, ou nada. Na bancada o mesmo
     * metodo apenas ordena, e a diferenca esta escrita no cabecalho de
     * ferramentas/ExecutorSqlite3.
     */
    @Override
    public void emTransacao(Runnable trabalho) {
        escreve.beginTransaction();
        try {
            trabalho.run();
            escreve.setTransactionSuccessful();
        } finally {
            escreve.endTransaction();
        }
    }
}
