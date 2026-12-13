// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dados;

import java.util.ArrayList;
import java.util.List;

/**
 * O passo de subida do esquema, escrito antes de existir a primeira subida.
 *
 * A regra que esta classe materializa: subir a versao do banco nunca apaga
 * linha da loja e nunca derruba o app em ciclo. Por isso a subida e composta
 * de ordens idempotentes -- as mesmas de {@link EsquemaBanco}, com
 * `IF NOT EXISTS` -- e de um unico passo nomeado: o saneamento da v3, um
 * `UPDATE` que so olha janela ainda aberta. Ela nao repete a semeadura de
 * padroes, que escreveria de novo o que a loja ja editou.
 *
 * O que a subida ainda NAO faz, e precisa ganhar no dia em que uma versao nova
 * mudar coluna de tabela existente: `ALTER TABLE ... ADD COLUMN` com guarda
 * contra a coluna ja presente. `CREATE TABLE IF NOT EXISTS` nao acrescenta
 * coluna a tabela que ja existe, entao quem escrever essa versao precisa somar
 * esse passo aqui, com o numero da versao de origem.
 *
 * A v2 acrescentou a tabela `janela_radio` e nenhuma coluna de tabela alheia: o
 * laco cobre a subida inteira. A v3 acrescentou a trava unica parcial da janela
 * aberta, e trava sobre historia precisa de historia arrumada antes: o passo
 * nomeado fecha as duplicatas que a v2 deixou passar e mora entre a criacao da
 * tabela e a criacao do indice, entao o aparelho da v1 que sobe direto para a v3
 * tambem acerta.
 *
 * Sem Android de proposito: esta classe e conferida no portao de mesa.
 */
public final class SubidaDeEsquema {

    private static final String[] NADA = new String[0];

    private SubidaDeEsquema() {
    }

    /**
     * As ordens para sair da versao {@code antigo} e chegar na {@code novo}.
     * Sem subida (novo menor ou igual ao antigo) devolve lista vazia.
     *
     * O resultado nunca contem ordem que apaga dado: DROP, DELETE e INSERT ficam
     * de fora. A unica escrita e o saneamento da v3, um `UPDATE` que so toca
     * janela ainda aberta (`WHERE fim_em IS NULL`) e por isso nunca reescreve
     * historico fechado.
     */
    public static String[] ordensPara(int antigo, int novo) {
        if (novo <= antigo) {
            return NADA;
        }
        List<String> ordens = new ArrayList<String>();
        boolean sanea = antigo < 3 && novo >= 3;
        String trava = idempotente(EsquemaBanco.INDICE_JANELA_ABERTA);
        for (String ordem : EsquemaBanco.todasAsOrdens()) {
            String pronta = idempotente(ordem);
            if (sanea && pronta.equals(trava)) {
                // Antes da trava e depois da tabela: o aparelho da v1 que sobe direto
                // para a v3 precisa da tabela criada para o UPDATE ter alvo.
                ordens.add(EsquemaBanco.FECHAR_DUPLICATAS_ABERTAS);
            }
            ordens.add(pronta);
        }
        return ordens.toArray(new String[ordens.size()]);
    }

    /**
     * A mesma ordem, sem falhar quando o objeto ja existe. Forma desconhecida
     * passa como esta: quem acrescentar um `ALTER` escreve o passo da versao e
     * a guarda da coluna, porque rodar o mesmo ALTER duas vezes falha alto e
     * virar isso em excecao seria o ciclo de falha que a subida evita.
     */
    static String idempotente(String ordem) {
        String limpa = ordem.trim();
        if (limpa.startsWith("CREATE TABLE ")) {
            return "CREATE TABLE IF NOT EXISTS " + limpa.substring("CREATE TABLE ".length());
        }
        if (limpa.startsWith("CREATE UNIQUE INDEX ")) {
            if (limpa.contains("IF NOT EXISTS")) {
                return limpa;
            }
            return "CREATE UNIQUE INDEX IF NOT EXISTS "
                    + limpa.substring("CREATE UNIQUE INDEX ".length());
        }
        if (limpa.startsWith("CREATE INDEX ")) {
            return "CREATE INDEX IF NOT EXISTS " + limpa.substring("CREATE INDEX ".length());
        }
        if (limpa.startsWith("CREATE VIEW ")) {
            return "CREATE VIEW IF NOT EXISTS " + limpa.substring("CREATE VIEW ".length());
        }
        if (limpa.startsWith("CREATE TRIGGER ")) {
            return "CREATE TRIGGER IF NOT EXISTS " + limpa.substring("CREATE TRIGGER ".length());
        }
        return limpa;
    }

    /** Uma linha de diagnostico por ordem que falhou, com o comeco da ordem e o motivo. */
    public static String descreverFalha(String ordem, RuntimeException falha) {
        String curta = ordem.length() <= 60 ? ordem : ordem.substring(0, 60) + "...";
        String motivo = falha.getMessage() == null ? falha.getClass().getSimpleName() : falha.getMessage();
        return curta + " -> " + motivo;
    }
}
