// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dados;

import java.util.List;

/**
 * A unica porta entre o codigo do app e o SQLite.
 *
 * Por que uma interface e nao chamadas diretas ao banco: o ProjetorBanco e o
 * RecomposerBanco tem de rodar no celular (SQLite do Android, pelo EcoBanco)
 * e na bancada (SQLite de escritorio, pelo ferramentas/ExecutorSqlite3) com o
 * mesmo byte-code. Sem essa porta, a unica prova do projector seria dentro de
 * um emulador, e emulador e o lugar mais caro e mais mentiroso para provar
 * conta de banco.
 *
 * O contrato e em SQL puro, nao em "prepare e bind": o sqlite3 de linha de
 * comando e o Cursor do Android entendem SQL, e os literais ja sao montados e
 * escapados por EsquemaBanco.texto(). Trocar por prepared statements custaria
 * manter dois mapeamentos objeto-coluna, um por lado, e e justamente a conta
 * que este arquivo existe para nao deixar crescer.
 *
 * Quem implementa tem de garantir, em toda conexao que abrir:
 *   PRAGMA foreign_keys = ON;
 * Sem isso as guardas de segmento (CASCADE) e transicao (SET NULL) do DDL nao
 * cobram nada, e o banco passa a aceitar trecho de visita que nao e de visita
 * nenhuma. No app quem liga isso e EcoBanco.onConfigure, uma vez por conexao.
 */
public interface Executor {

    /**
     * Uma linha devolvida por consultar(). Os valores vem na ordem exata em que
     * o SELECT os escreveu, e sao lidos por posicao. Isso e deliberado: o
     * sqlite3 de bancada e o Cursor do Android tambem devolvem posicoes, e um
     * mapeamento por nome aqui teria de ser mantido igual nos dois lados para
     * valer alguma coisa.
     */
    public static final class Fila {

        private final String[] valores;

        public Fila(String[] valores) {
            this.valores = valores.clone();
        }

        public int colunas() {
            return valores.length;
        }

        public boolean nulo(int i) {
            return valores[i] == null;
        }

        /** Texto cru; NULL vira null, e quem consulta decide se aquilo era obrigatorio. */
        public String texto(int i) {
            return valores[i];
        }

        public long longo(int i) {
            return valores[i] == null ? 0L : Long.parseLong(valores[i].trim());
        }

        public Long longoOpcional(int i) {
            return valores[i] == null ? null : Long.valueOf(valores[i].trim());
        }

        public int inteiro(int i) {
            return valores[i] == null ? 0 : (int) Long.parseLong(valores[i].trim());
        }

        public Integer inteiroOpcional(int i) {
            return valores[i] == null ? null : Integer.valueOf(valores[i].trim());
        }

        /** O SQLite guarda booleano como 0/1; qualquer outra coisa e false. */
        public boolean booleano(int i) {
            return valores[i] != null && !"0".equals(valores[i].trim());
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder("Fila{");
            for (int i = 0; i < valores.length; i++) {
                sb.append(i == 0 ? "" : ", ").append(valores[i]);
            }
            return sb.append('}').toString();
        }
    }

    /** Ordem sem resultado: DDL, UPDATE, DELETE. */
    void executar(String sql);

    /** INSERT, devolvendo o id da linha que acabou de nascer. */
    long inserir(String sql);

    /** SELECT de leitura. Lista vazia quando o resultado e vazio. */
    List<Fila> consultar(String sql);

    /**
     * Agrupa escrevitios numa unidade. No aparelho isso e atomico de verdade;
     * na bancada e ordenacao (ver ferramentas/ExecutorSqlite3, que abre uma
     * conexao por remessa e por isso nao consegue segurar transacao aberta).
     */
    void emTransacao(Runnable trabalho);

    // ------------------------------------------------------------------ conveniencias

    /** Primeira celula como numero, para as contagens que as provas fazem. */
    default long primeiroLongo(String sql, long valorSeNada) {
        List<Fila> linhas = consultar(sql);
        if (linhas.isEmpty()) {
            return valorSeNada;
        }
        return linhas.get(0).longo(0);
    }

    default String primeiroTexto(String sql) {
        List<Fila> linhas = consultar(sql);
        if (linhas.isEmpty()) {
            return null;
        }
        return linhas.get(0).texto(0);
    }

    default long contar(String tabela) {
        return primeiroLongo("SELECT COUNT(*) FROM " + tabela, -1L);
    }
}
