// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import br.com.caracore.eco.dados.Executor;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Executor de bancada: SQLite de escritorio, sem Android e sem Gradle.
 *
 * Por que este arquivo existe: a promessa de que a conta do banco fecha tem de
 * ser conferida em cima do SQLite verdadeiro, mas nao em cima de um emulador. O
 * mesmo ProjetorBanco e o mesmo RecompiladorBanco rodam aqui e no aparelho, e o
 * que muda e so esta porta. Se a prova dependesse do SQLite do Android, a
 * unica maneira de conferir seria empacotar um APK e abrir num celular, que e o
 * caminho mais lento e o pior lugar para cacar erro de conta.
 *
 * Como funciona uma remessa: as ordens vao para um arquivo temporario, o
 * sqlite3 de linha de comando le esse arquivo na entrada padrao, e a saida e
 * lida por posicao, com o separador e o marcador de nulo pedidos na linha de
 * comando. Nada passa pelo cmd.exe, entao aspa e acento do SQL nao viram risco
 * de shell aqui.
 *
 * O que esta porta NAO simula, declarado para ninguem vender o que ela nao e:
 * - unidade de bloco: cada remessa e uma conexao, e uma transacao nao sobrevive
 *   ao fim do processo. Toda remessa sai embrulhada em BEGIN/COMMIT (com -bail,
 *   ordem que falha desfaz o que a mesma remessa ja tinha escrito), mas um
 *   bloco de emTransacao() que pede o id de um INSERT no meio e dividido em
 *   varias remessas, porque o id so existe depois que o processo responde. No
 *   aparelho quem da a unidade inteira e o EcoBanco, com SQLiteOpenHelper;
 * - WAL e ocupacao de disco do celular;
 * - os limites de arquivo que o Android impoe ao app.
 *
 * Codigo de saida do processo diferente de zero, ou qualquer texto no stderr,
 * vira excecao: prova que falhou silenciosamente e prova que nao provou nada.
 */
public final class ExecutorSqlite3 implements Executor {

    /** Separador de colunas, escolhido por nao aparecer em rotulo nem em motivo de loja. */
    private static final String SEP = "|~|";

    /** Marcador de celula nula devolvido pelo sqlite3 em modo list. */
    private static final String NULO = "@NULL@";

    /**
     * Ajustes de saida em comando de ponto, nao em flag de linha de comando: o
     * sqlite3 do SDK chama "-nullvalue" o que o site oficial chama "-null", e a
     * diferenca custaria uma remessa cortada no meio. O ponto existe nos dois.
     */
    private static final String CONFIG = ".headers off\n.mode list\n.separator \"" + SEP + "\"\n"
            + ".nullvalue \"" + NULO + "\"\n";

    /** O pragma que da dente as guardas de chave estrangeira; sem ele CASCADE e SET NULL nao valem. */
    private static final String ABERTURA = "PRAGMA foreign_keys = ON;";

    private final String exe;
    private final String banco;
    private final List<String> buffer = new ArrayList<String>();
    private final File temporario;

    private long remessas;
    private long ordens;

    /** Blocos emTransacao() abertos e ainda nao fechados; so o de fora fecha a remessa. */
    private int profundidade;

    public ExecutorSqlite3(String caminhoDoSqlite3, String caminhoDoBanco) throws IOException {
        this.exe = caminhoDoSqlite3;
        this.banco = caminhoDoBanco;
        this.temporario = File.createTempFile("eco-remessa", ".sql");
        this.temporario.deleteOnExit();
    }

    @Override
    public void executar(String sql) {
        guardar(sql);
    }

    @Override
    public long inserir(String sql) {
        guardar(sql);
        buffer.add("SELECT last_insert_rowid();");
        List<Fila> linhas = flush();
        if (linhas.isEmpty()) {
            throw new IllegalStateException("o INSERT nao devolveu rowid: " + sql);
        }
        return Long.parseLong(linhas.get(linhas.size() - 1).texto(0).trim());
    }

    @Override
    public List<Fila> consultar(String sql) {
        guardar(sql);
        return flush();
    }

    /**
     * Fecha o bloco numa unica remessa, e a remessa e uma transacao: ver o
     * cabecalho deste arquivo. O bloco que pede id de INSERT no meio e dividido,
     * porque a resposta so chega quando o processo termina. Se o trabalho estourar
     * antes do fim, o que ele ja tinha acumulado e jogado fora de proposito: uma
     * metade de bloco solta no buffer envenenaria a remessa seguinte, que e
     * justamente o jeito de o erro aparecer longe da causa.
     */
    @Override
    public void emTransacao(Runnable trabalho) {
        profundidade++;
        try {
            trabalho.run();
        } catch (RuntimeException e) {
            buffer.clear();
            throw e;
        } finally {
            profundidade--;
        }
        if (profundidade == 0) {
            flush();
        }
    }

    /** Quantas vezes o processo sqlite3 foi chamado, para o rodape dizer quanto custou a prova. */
    public long totalDeRemessas() {
        return remessas;
    }

    public long totalDeOrdens() {
        return ordens;
    }

    /**
     * Manda o buffer ao SQLite como uma unica transacao e devolve as linhas que
     * ele imprimiu. O BEGIN e o COMMIT vao no mesmo arquivo de ordens porque o
     * processo morre no fim da remessa: com -bail, a ordem que falha encerra o
     * processo antes do COMMIT, e o que aquela remessa ja tinha escrito e desfeito
     * pelo proprio SQLite ao fechar a conexao. Sem o embrulho, uma remessa com tres
     * ordens deixava duas valendo no arquivo, e a prova acusava um numero errado
     * longe da ordem culpada.
     */
    public List<Fila> flush() {
        if (buffer.isEmpty()) {
            return new ArrayList<Fila>();
        }
        StringBuilder script = new StringBuilder(CONFIG);
        script.append(ABERTURA);
        script.append("\nBEGIN;");
        for (int i = 0; i < buffer.size(); i++) {
            script.append('\n').append(buffer.get(i));
        }
        script.append("\nCOMMIT;");
        ordens += buffer.size();
        buffer.clear();
        escrever(script.toString());
        String saida = rodar();
        List<Fila> linhas = new ArrayList<Fila>();
        int inicio = 0;
        while (inicio < saida.length()) {
            int fim = saida.indexOf('\n', inicio);
            if (fim < 0) {
                fim = saida.length();
            }
            if (fim > inicio) {
                String linha = saida.substring(inicio, fim);
                if (linha.charAt(linha.length() - 1) == '\r') {
                    linha = linha.substring(0, linha.length() - 1);
                }
                linhas.add(new Fila(dividir(linha)));
            }
            inicio = fim + 1;
        }
        remessas++;
        return linhas;
    }

    // ------------------------------------------------------------------ interno

    /**
     * O separador e o marcador tem de ser unicos: se um rotulo de loja contiver
     * "|~|", uma celula vira duas e a prova leria numero errado sem reclamar.
     * Custa uma comparacao por ordem e devolve a garantia de que a tabela que a
     * bancada le e a tabela que o SQLite escreveu.
     */
    private void guardar(String sql) {
        if (sql.contains(SEP) || sql.contains(NULO)) {
            throw new IllegalArgumentException("o separador da bancada apareceu dentro do SQL;"
                    + " escolha outro marcador em ExecutorSqlite3: " + sql);
        }
        String ordem = sql.trim();
        if (!ordem.endsWith(";")) {
            // O EsquemaBanco devolve a ordem sem ponto e virgula (quem despeja
            // o SQL acrescenta). Sem terminator o shell emenda uma ordem na
            // outra e o parse error que sai nao e o da ordem culpada.
            ordem = ordem + ";";
        }
        buffer.add(ordem);
    }

    private String[] dividir(String linha) {
        List<String> partes = new ArrayList<String>();
        int inicio = 0;
        while (true) {
            int i = linha.indexOf(SEP, inicio);
            if (i < 0) {
                partes.add(marca(linha.substring(inicio)));
                break;
            }
            partes.add(marca(linha.substring(inicio, i)));
            inicio = i + SEP.length();
        }
        return partes.toArray(new String[partes.size()]);
    }

    private static String marca(String valor) {
        return NULO.equals(valor) ? null : valor;
    }

    private void escrever(String script) {
        FileOutputStream arquivo = null;
        try {
            arquivo = new FileOutputStream(temporario);
            arquivo.write(script.getBytes("UTF-8"));
        } catch (IOException e) {
            throw new IllegalStateException("nao deu para escrever a remessa: " + e.getMessage(), e);
        } finally {
            if (arquivo != null) {
                try {
                    arquivo.close();
                } catch (IOException ignorada) {
                    // o que importa e o que ja foi escrito no arquivo
                }
            }
        }
    }

    private String rodar() {
        List<String> comando = new ArrayList<String>();
        comando.add(exe);
        comando.add("-bail");
        comando.add(banco);
        ProcessBuilder pb = new ProcessBuilder(comando);
        pb.redirectInput(temporario);
        String saidaPadrao = "";
        String saidaErro = "";
        int codigo = -1;
        try {
            Process processo = pb.start();
            saidaPadrao = ler(processo.getInputStream());
            saidaErro = ler(processo.getErrorStream());
            codigo = processo.waitFor();
        } catch (Exception e) {
            throw new IllegalStateException("o sqlite3 nao rodou (" + e.getClass().getSimpleName() + ": "
                    + e.getMessage() + "). Comando: " + comando, e);
        }
        if (saidaErro.trim().length() > 0) {
            throw new IllegalStateException("SQLite recusou a remessa: " + saidaErro.trim() + " (codigo "
                    + codigo + ")");
        }
        if (codigo != 0) {
            throw new IllegalStateException("sqlite3 saiu com codigo " + codigo + " sem aviso na stderr");
        }
        return saidaPadrao;
    }

    private static String ler(InputStream entrada) throws IOException {
        ByteArrayOutputStream acumulo = new ByteArrayOutputStream();
        byte[] bloco = new byte[8192];
        int n;
        while ((n = entrada.read(bloco)) > 0) {
            acumulo.write(bloco, 0, n);
        }
        entrada.close();
        return new String(acumulo.toByteArray(), "UTF-8");
    }
}
