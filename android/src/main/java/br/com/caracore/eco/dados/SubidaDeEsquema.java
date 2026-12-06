package br.com.caracore.eco.dados;

import java.util.ArrayList;
import java.util.List;

/**
 * O passo de subida do esquema, escrito antes de existir a primeira subida.
 *
 * A regra que esta classe materializa: subir a versao do banco nunca apaga
 * linha da loja e nunca derruba o app em ciclo. Por isso a subida e composta
 * apenas de ordens idempotentes -- as mesmas de {@link EsquemaBanco}, com
 * `IF NOT EXISTS` -- e nao repete a semeadura de padroes, que escreveria de
 * novo o que a loja ja editou.
 *
 * O que a subida ainda NAO faz, e precisa ganhar no dia em que uma versao nova
 * mudar coluna de tabela existente: `ALTER TABLE ... ADD COLUMN` com guarda
 * contra a coluna ja presente. `CREATE TABLE IF NOT EXISTS` nao acrescenta
 * coluna a tabela que ja existe, entao quem escrever a v2 precisa somar esse
 * passo aqui, com o numero da versao de origem. Ate hoje o esquema publicado e
 * o 1, entao nao ha passo de versao a escrever: a lista abaixo e o mesmo
 * esquema, idempotente.
 *
 * Sem Android de proposito: esta classe e conferida no portao de mesa.
 */
public final class SubidaDeEsquema {

    private static final String[] NADA = new String[0];

    private SubidaDeEsquema() {
    }

    /**
     * As ordens para sair da versao {@code antigo} e chegar na {@code novo}.
     * Sem subida (novo menor ou igual ao antigo) devolve lista vazia. O
     * resultado nunca contem ordem que apaga dado: DROP, DELETE, UPDATE e
     * INSERT ficam de fora por construcao.
     */
    public static String[] ordensPara(int antigo, int novo) {
        if (novo <= antigo) {
            return NADA;
        }
        List<String> ordens = new ArrayList<String>();
        // A partir da v2, cada versao acrescenta o seu passo guardado aqui.
        for (String ordem : EsquemaBanco.todasAsOrdens()) {
            ordens.add(idempotente(ordem));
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
