package br.com.caracore.eco.aparelho;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

import br.com.caracore.eco.dominio.SessaoCobertura;
import br.com.caracore.eco.dominio.ObservadorBluetooth;

/** Banco independente: nao altera o esquema v1 da operacao anterior. */
final class BancoSessoesCobertura extends SQLiteOpenHelper {

    /** Versao deste arquivo (eco_cobertura.db), separada da versao do esquema v1 da operacao. */
    static final int VERSAO = 3;

    BancoSessoesCobertura(Context contexto) {
        this(contexto, "eco_cobertura.db");
    }

    BancoSessoesCobertura(Context contexto, String nome) {
        super(contexto, nome, null, VERSAO);
    }

    @Override
    public void onCreate(SQLiteDatabase banco) {
        banco.execSQL("CREATE TABLE sessao_cobertura ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, fonte TEXT NOT NULL,"
                + "entrada INTEGER NOT NULL, saida INTEGER NOT NULL,"
                + "valida INTEGER NOT NULL CHECK (valida IN (0,1)), id_sessao TEXT UNIQUE,"
                + "CHECK (saida >= entrada))");
        banco.execSQL("CREATE INDEX idx_cobertura_fonte_saida ON sessao_cobertura(fonte, saida)");
        criarMarcos(banco);
        criarPresencasAbertas(banco);
    }

    @Override
    public void onUpgrade(SQLiteDatabase banco, int anterior, int nova) {
        int versao = anterior;
        if (versao < 2 && nova >= 2) {
            criarMarcos(banco);
            versao = 2;
        }
        if (versao < 3 && nova >= 3) {
            banco.execSQL("ALTER TABLE sessao_cobertura ADD COLUMN id_sessao TEXT");
            banco.execSQL("CREATE UNIQUE INDEX idx_cobertura_id_sessao"
                    + " ON sessao_cobertura(id_sessao)");
            criarPresencasAbertas(banco);
            versao = 3;
        }
        if (versao != nova) {
            throw new IllegalStateException("migracao de cobertura nao implementada: " + anterior + " -> " + nova);
        }
    }

    private static void criarMarcos(SQLiteDatabase banco) {
        banco.execSQL("CREATE TABLE marco_contagem (id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " inicio INTEGER NOT NULL CHECK (inicio >= 0))");
    }

    private static void criarPresencasAbertas(SQLiteDatabase banco) {
        banco.execSQL("CREATE TABLE presenca_aberta ("
                + "chave TEXT PRIMARY KEY, id_sessao TEXT NOT NULL UNIQUE,"
                + "entrada INTEGER NOT NULL, ultimo_sinal INTEGER NOT NULL,"
                + "CHECK (ultimo_sinal >= entrada))");
    }

    void registrar(String fonte, List<SessaoCobertura> sessoes) {
        SQLiteDatabase banco = getWritableDatabase();
        banco.beginTransaction();
        try {
            for (SessaoCobertura sessao : sessoes) {
                banco.execSQL("INSERT OR IGNORE INTO sessao_cobertura"
                                + " (fonte, entrada, saida, valida, id_sessao) VALUES (?, ?, ?, ?, ?)",
                        new Object[] {fonte, sessao.entrada, sessao.saida,
                                sessao.valida ? 1 : 0, sessao.idSessao});
            }
            banco.setTransactionSuccessful();
        } finally {
            banco.endTransaction();
        }
    }

    void sincronizarBluetooth(List<SessaoCobertura> encerradas,
            List<ObservadorBluetooth.PresencaPersistida> abertas) {
        SQLiteDatabase banco = getWritableDatabase();
        banco.beginTransaction();
        try {
            for (SessaoCobertura sessao : encerradas) {
                banco.execSQL("INSERT OR IGNORE INTO sessao_cobertura"
                                + " (fonte, entrada, saida, valida, id_sessao)"
                                + " VALUES ('BLUETOOTH', ?, ?, ?, ?)",
                        new Object[] {sessao.entrada, sessao.saida,
                                sessao.valida ? 1 : 0, sessao.idSessao});
                if (sessao.chavePersistencia != null) {
                    banco.delete("presenca_aberta", "chave = ?",
                            new String[] {sessao.chavePersistencia});
                }
            }
            for (ObservadorBluetooth.PresencaPersistida presenca : abertas) {
                banco.execSQL("INSERT OR REPLACE INTO presenca_aberta"
                                + " (chave, id_sessao, entrada, ultimo_sinal) VALUES (?, ?, ?, ?)",
                        new Object[] {presenca.chave, presenca.idSessao,
                                presenca.entrada, presenca.ultimoSinal});
            }
            banco.setTransactionSuccessful();
        } finally {
            banco.endTransaction();
        }
    }

    List<ObservadorBluetooth.PresencaPersistida> presencasAbertas() {
        List<ObservadorBluetooth.PresencaPersistida> presencas =
                new ArrayList<ObservadorBluetooth.PresencaPersistida>();
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT chave, id_sessao, entrada, ultimo_sinal FROM presenca_aberta", null)) {
            while (cursor.moveToNext()) {
                presencas.add(new ObservadorBluetooth.PresencaPersistida(
                        cursor.getString(0), cursor.getString(1), cursor.getLong(2), cursor.getLong(3)));
            }
        }
        return presencas;
    }

    List<SessaoCobertura> consultar(String fonte, long inicio, long fim) {
        List<SessaoCobertura> sessoes = new ArrayList<SessaoCobertura>();
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT entrada, saida, valida, id_sessao FROM sessao_cobertura"
                        + " WHERE fonte = ? AND saida > ? AND entrada < ? ORDER BY saida",
                new String[] {fonte, String.valueOf(inicio), String.valueOf(fim)})) {
            while (cursor.moveToNext()) {
                sessoes.add(new SessaoCobertura(cursor.getLong(0), cursor.getLong(1),
                        cursor.getInt(2) == 1, false, cursor.getString(3), null));
            }
        }
        return sessoes;
    }

    synchronized long inicioContagem() {
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT inicio FROM marco_contagem ORDER BY id DESC LIMIT 1", null)) {
            return cursor.moveToFirst() ? cursor.getLong(0) : 0L;
        }
    }

    synchronized void zerar(long instante) {
        if (instante <= 0L || instante < inicioContagem()) {
            throw new IllegalArgumentException("instante de zeramento invalido");
        }
        getWritableDatabase().execSQL("INSERT INTO marco_contagem (inicio) VALUES (?)",
                new Object[] {Long.valueOf(instante)});
    }

    synchronized boolean restaurar() {
        return getWritableDatabase().delete("marco_contagem",
                "id = (SELECT id FROM marco_contagem ORDER BY id DESC LIMIT 1)", null) == 1;
    }
}
