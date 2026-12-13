// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import br.com.caracore.eco.dados.EsquemaBanco;

/**
 * Despeja o esquema do CaraCore Eco em SQL puro na saida padrao.
 *
 * Serve para duas coisas: validar o DDL contra um SQLite de escritorio (sem
 * celular, sem emulador, sem Gradle) e permitir que qualquer um abra o banco
 * da loja num cliente SQL e confira com os proprios olhos o que o app gravou.
 *
 * Uso:
 *   java -cp out DerramarEsquema > esquema.sql
 *   sqlite3 caracore_eco.db ".read esquema.sql"
 */
public final class DerramarEsquema {

    public static void main(String[] args) {
        long agora = System.currentTimeMillis();
        System.out.println("-- CaraCore Eco - esquema v" + EsquemaBanco.VERSAO
                + " despejado por DerramarEsquema em " + new java.util.Date(agora));
        System.out.println("PRAGMA foreign_keys = ON;");
        System.out.println("-- O SQLite cobra chave estrangeira por conexao, e o PRAGMA e no-op");
        System.out.println("-- dentro de transacao. No celular quem liga a guarda e o EcoBanco.onConfigure.");
        System.out.println("BEGIN;");
        for (String ordem : EsquemaBanco.todasAsOrdens()) {
            System.out.println(ordem + ";");
        }
        for (String ordem : EsquemaBanco.popularPadroes(agora)) {
            System.out.println(ordem + ";");
        }
        System.out.println("COMMIT;");
        System.out.println("SELECT 'esquema v" + EsquemaBanco.VERSAO + " criado: ' ||"
                + " (SELECT COUNT(*) FROM sqlite_master WHERE type='table') || ' tabelas, ' ||"
                + " (SELECT COUNT(*) FROM sqlite_master WHERE type='view') || ' visoes, ' ||"
                + " (SELECT COUNT(*) FROM sqlite_master WHERE type='index' AND sql IS NOT NULL)"
                + " || ' indices;'");
    }

    private DerramarEsquema() {
    }
}
