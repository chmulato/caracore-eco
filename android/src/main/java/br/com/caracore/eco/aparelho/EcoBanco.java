package br.com.caracore.eco.aparelho;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import br.com.caracore.eco.dados.EsquemaBanco;
import br.com.caracore.eco.dados.Executor;

import java.util.ArrayList;
import java.util.List;

/**
 * O SQLite do aparelho, visto pelo resto do app como um Executor.
 *
 * O que este arquivo e: a unica porta do app para o arquivo de banco. Ele
 * implementa a mesma interface que a bancada usa (ferramentas/ExecutorSqlite3),
 * e e isso que faz o ProjetorBanco e o RecompiladorBanco serem o mesmo
 * byte-code no celular e em cima da mesa.
 *
 * Por que a chave estrangeira se liga em onConfigure e nao em onCreate: o
 * SQLite so cobra FOREIGN KEY quando a conexao pede, e o pedido e no-op dentro
 * de transacao. Quem abre a conexao e o proprio framework, entao o lugar certo
 * e antes de qualquer ordem, uma vez por conexao. onOpen seria tarde demais:
 * entre abrir e pedir, uma fila ja poderia ter escrito trecho sem visita.
 *
 * O que deliberadamente nao existe aqui: migracao de versao. Ainda nao ha
 * versao publicada deste app, entao nao ha de onde migrar, e uma subida de
 * esquema escrita antes da primeira versao e um caminho que ninguem nunca
 * andou. Quando a primeira versao sair, o numero deste banco passa a ter um
 * historico, e ai se escreve o passo de subida com prova de dado preservado. Ate
 * la, trocar o esquema com o banco ja criado no celular e o que este metodo
 * recusa em voz alta: apagar e recriar silenciosmente custaria a historia da
 * loja, e historia de loja e o ativo.
 *
 * O que a bancada nao pode provar sobre este arquivo: ele importa Android, e o
 * portao de mesa compila dominio + dados sem android.jar. A prova dele e, por
 * isso, de compilacao, e e o que ferramentas/validar-camada-dados.bat faz quando
 * o SDK esta na maquina. Comportamento so e conferido de verdade no aparelho, na
 * Fase de Validacao Real em Bancada.
 */
public final class EcoBanco extends SQLiteOpenHelper implements Executor {

    /** Nome do arquivo dentro do app. Mudar isto abre um banco novo, vazio e sem historia. */
    public static final String ARQUIVO = "caracore_eco.db";

    /** Primeira versao do esquema. Depois da primeira publicacao, este numero so sobe com migracao. */
    public static final int VERSAO = 1;

    /** Cinco segundos esperando o lock em vez de estourar: radio e operador escrevem juntos. */
    private static final String PRAGMA_BUSY_TIMEOUT = "PRAGMA busy_timeout = 5000;";

    private final SQLiteDatabase escreve;

    public EcoBanco(Context contexto) {
        super(contexto.getApplicationContext(), ARQUIVO, null, VERSAO);
        this.escreve = getWritableDatabase();
    }

    // ------------------------------------------------------------------ abertura

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
        db.enableWriteAheadLogging();
        db.execSQL(PRAGMA_BUSY_TIMEOUT);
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

    @Override
    public void onUpgrade(SQLiteDatabase db, int antigo, int novo) {
        throw new UnsupportedOperationException("nao ha migracao do esquema " + antigo + " para o " + novo
                + ": ainda nao existe versao publicada deste app. Ver o cabecalho desta classe.");
    }

    // ------------------------------------------------------------------ Executor

    @Override
    public void executar(String sql) {
        escreve.execSQL(sql);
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
