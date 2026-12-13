// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

import br.com.caracore.eco.dominio.ObservadorBluetooth;
import br.com.caracore.eco.dominio.RelatorioCobertura;
import br.com.caracore.eco.dominio.SessaoCobertura;

/** Banco independente: nao altera o esquema v1 da operacao anterior. */
final class BancoSessoesCobertura extends SQLiteOpenHelper {

    /** Versao deste arquivo (eco_cobertura.db), separada da versao do esquema v1 da operacao. */
    static final int VERSAO = 5;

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
        if (versao < 4 && nova >= 4) {
            // Vindo de um v3 de verdade a tabela ja existe sem a coluna; vindo de v1 ou v2 ela
            // acabou de ser criada no formato novo, e repetir o ALTER derrubaria a migracao.
            if (!temColunaFonte(banco, "presenca_aberta")) {
                banco.execSQL("ALTER TABLE presenca_aberta ADD COLUMN fonte TEXT NOT NULL"
                        + " DEFAULT 'BLUETOOTH'");
                banco.execSQL("CREATE INDEX idx_presenca_fonte ON presenca_aberta(fonte)");
            }
            versao = 4;
        }
        if (versao < 5 && nova >= 5) {
            // O marco de zeramento passa a ser por fonte. O marco global gravado antes desta
            // versao vira o marco do Bluetooth, porque era o Bluetooth que ele contava. A rede
            // comeca sem marco: conta desde o primeiro registro em vez de herdar o corte alheio.
            if (!temColunaFonte(banco, "marco_contagem")) {
                banco.execSQL("ALTER TABLE marco_contagem ADD COLUMN fonte TEXT NOT NULL"
                        + " DEFAULT 'BLUETOOTH'");
                banco.execSQL("CREATE INDEX idx_marco_fonte ON marco_contagem(fonte)");
            }
            versao = 5;
        }
        if (versao != nova) {
            throw new IllegalStateException("migracao de cobertura nao implementada: " + anterior + " -> " + nova);
        }
    }

    private static void criarMarcos(SQLiteDatabase banco) {
        banco.execSQL("CREATE TABLE marco_contagem (id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " inicio INTEGER NOT NULL CHECK (inicio >= 0), fonte TEXT NOT NULL"
                + " DEFAULT 'BLUETOOTH')");
        banco.execSQL("CREATE INDEX idx_marco_fonte ON marco_contagem(fonte)");
    }

    private static void criarPresencasAbertas(SQLiteDatabase banco) {
        banco.execSQL("CREATE TABLE presenca_aberta ("
                + "chave TEXT PRIMARY KEY, id_sessao TEXT NOT NULL UNIQUE, fonte TEXT NOT NULL"
                + " DEFAULT 'BLUETOOTH', entrada INTEGER NOT NULL, ultimo_sinal INTEGER NOT NULL,"
                + "CHECK (ultimo_sinal >= entrada))");
        banco.execSQL("CREATE INDEX idx_presenca_fonte ON presenca_aberta(fonte)");
    }

    /** Pergunta ao proprio arquivo se a coluna ja existe, para nao repetir um ALTER. */
    private static boolean temColunaFonte(SQLiteDatabase banco, String tabela) {
        try (Cursor cursor = banco.rawQuery("PRAGMA table_info(" + tabela + ")", null)) {
            int coluna = cursor.getColumnIndex("name");
            while (coluna >= 0 && cursor.moveToNext()) {
                if ("fonte".equals(cursor.getString(coluna))) {
                    return true;
                }
            }
        }
        return false;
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
        sincronizarSessoes(RelatorioCobertura.Fonte.BLUETOOTH.name(), encerradas, abertas);
    }

    /** Grava o estado de uma fonte: as sessoes encerradas e as presencas que seguem abertas. */
    void sincronizarSessoes(String fonte, List<SessaoCobertura> encerradas,
            List<ObservadorBluetooth.PresencaPersistida> abertas) {
        SQLiteDatabase banco = getWritableDatabase();
        banco.beginTransaction();
        try {
            for (SessaoCobertura sessao : encerradas) {
                banco.execSQL("INSERT OR IGNORE INTO sessao_cobertura"
                                + " (fonte, entrada, saida, valida, id_sessao)"
                                + " VALUES (?, ?, ?, ?, ?)",
                        new Object[] {fonte, sessao.entrada, sessao.saida,
                                sessao.valida ? 1 : 0, sessao.idSessao});
                if (sessao.chavePersistencia != null) {
                    banco.delete("presenca_aberta", "chave = ? AND fonte = ?",
                            new String[] {sessao.chavePersistencia, fonte});
                }
            }
            for (ObservadorBluetooth.PresencaPersistida presenca : abertas) {
                banco.execSQL("INSERT OR REPLACE INTO presenca_aberta"
                                + " (chave, id_sessao, fonte, entrada, ultimo_sinal) VALUES (?, ?, ?, ?, ?)",
                        new Object[] {presenca.chave, presenca.idSessao, fonte,
                                presenca.entrada, presenca.ultimoSinal});
            }
            banco.setTransactionSuccessful();
        } finally {
            banco.endTransaction();
        }
    }

    List<ObservadorBluetooth.PresencaPersistida> presencasAbertas() {
        return presencasAbertas(RelatorioCobertura.Fonte.BLUETOOTH.name());
    }

    List<ObservadorBluetooth.PresencaPersistida> presencasAbertas(String fonte) {
        List<ObservadorBluetooth.PresencaPersistida> presencas =
                new ArrayList<ObservadorBluetooth.PresencaPersistida>();
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT chave, id_sessao, entrada, ultimo_sinal FROM presenca_aberta"
                        + " WHERE fonte = ?", new String[] {fonte})) {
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

    /**
     * Marco de comecar a contar de UMA fonte. As duas nao compartilham marcador: zerar a
     * contagem da rede nao move o corte do Bluetooth. Sem marco a resposta e zero, que e
     * "conta desde o primeiro registro".
     */
    synchronized long inicioContagem(String fonte) {
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT inicio FROM marco_contagem WHERE fonte = ? ORDER BY id DESC LIMIT 1",
                new String[] {fonte})) {
            return cursor.moveToFirst() ? cursor.getLong(0) : 0L;
        }
    }

    synchronized void zerar(String fonte, long instante) {
        if (instante <= 0L || instante < inicioContagem(fonte)) {
            throw new IllegalArgumentException("instante de zeramento invalido");
        }
        getWritableDatabase().execSQL("INSERT INTO marco_contagem (fonte, inicio) VALUES (?, ?)",
                new Object[] {fonte, Long.valueOf(instante)});
    }

    /** Devolve a fonte ao marco anterior, sem tocar no marco da outra fonte. */
    synchronized boolean restaurar(String fonte) {
        return getWritableDatabase().delete("marco_contagem",
                "id = (SELECT id FROM marco_contagem WHERE fonte = ? ORDER BY id DESC LIMIT 1)",
                new String[] {fonte}) == 1;
    }
}
