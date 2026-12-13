// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;

/**
 * Ferramenta de bancada: escreve variantes do arquivo da chave, fora do repositorio.
 *
 * O que isto faz, em linguagem de loja: o celular so confia no anuncio da casa
 * quando uma chave publica esta colada dentro do aplicativo. A arvore ja tem a
 * publica oficial da casa, colada em 05/12/2026, e a privada nao existe nesta
 * maquina. Para conseguir provar os outros estados -- linha vazia, texto colado
 * errado, base64 que nao e chave -- sem escrever nada no repositorio, esta ferramenta
 * copia o arquivo real para uma pasta temporaria, troca apenas a linha da chave por
 * um valor de exemplo, e escreve ao lado um arquivo com o par correspondente. O que
 * o produto executa depois e o codigo de sempre, so que com a linha diferente.
 *
 * Quatro variantes, todas a partir do MESMO arquivo da arvore:
 *   valida  -- chave Ed25519 de exemplo, colada direito (diferente da da casa);
 *   ruim    -- texto que nao e base64 (o que acontece quando alguem cola errado);
 *   b64     -- base64 correto que nao e uma chave Ed25519 (resto de outro arquivo);
 *   vazia   -- linha zerada: o estado em que a casa ficou ate 04/12/2026.
 *
 * O que esta ferramenta NAO faz: nao toca em nenhum arquivo do repositorio (so le
 * o da chave), nao gera nem usa chave da casa, nao escreve chave privada em lugar
 * que sobreviva a prova (a pasta temporaria e apagada junto com o resto da bancada)
 * e nao abre soquete nenhum.
 *
 * Como usar (de dentro da raiz do repositorio, e assim que o .bat chama):
 *   java -cp "%OUT%\chave;%OUT%" GerarVarianteChave "%OUT%\chave"
 *
 * Saidas: "%OUT%\chave\src-<caso>\br\com\caracore\eco\atualizacao\ChaveDoCanal.java"
 * para cada caso, e "%OUT%\chave\ParDeExemplo.java" com o par correspondente.
 */
public final class GerarVarianteChave {

    /**
     * O comeco da linha da chave no arquivo da arvore. O valor depois do "=" nao e
     * assumido: esta ferramenta le o que esta la, conta quantas caracteres tem, e
     * troca so essa linha. Assim a prova continua de pe tanto com a linha vazia
     * (como estava ate 04/12/2026) quanto com a publica oficial colada (depois de
     * 05/12/2026).
     */
    private static final String LINHA_DA_CHAVE =
            "public static final String CHAVE_PUBLICA_BASE64 = ";

    /** O valor que a variante "vazia" escreve: a linha zerada, para o caso de recusa. */
    private static final String LINHA_ZERADA = "";

    private static final String FONTE =
            "android/src/main/java/br/com/caracore/eco/atualizacao/ChaveDoCanal.java";

    private static final String PACOTE = "br/com/caracore/eco/atualizacao";

    /** O texto colado por engano: caracteres que o base64 da casa nao aceita. */
    private static final String CHAVE_RUIM = "chave colada da loja!!!";

    /** Base64 bem formado que nao e uma chave: um byte zero vestido de chave. */
    private static final String CHAVE_B64_SEM_SER_CHAVE = "AAAA";

    private static int falhas;

    private GerarVarianteChave() {
    }

    public static void main(String[] args) {
        System.out.println("== CaraCore Eco - variantes de chave embutida, geradas fora do repositorio ==");
        if (args.length < 1) {
            System.out.println("[FALHA] falta a pasta de saida da bancada.");
            System.exit(2);
        }
        File base = new File(args[0]);
        String texto;
        try {
            byte[] crus = Files.readAllBytes(new File(FONTE).toPath());
            texto = new String(crus, StandardCharsets.UTF_8);
        } catch (Exception e) {
            System.out.println("[FALHA] nao consegui ler " + FONTE + " (" + e + ")");
            System.out.println("        o portao roda da raiz do repositorio; rode de la.");
            System.exit(2);
            return;
        }
        int ocorrencias = contagemDe(texto, LINHA_DA_CHAVE);
        confere(ocorrencias == 1, "o arquivo real tem uma linha de chave sozinha, sem atalho",
                "ocorrencias=" + ocorrencias + " em " + FONTE);
        String naArvore = valorDaLinha(texto);
        confere(naArvore != null, "a linha da chave da arvore e legivel como texto entre aspas",
                "tam=" + (naArvore == null ? -1 : naArvore.length()));
        System.out.println("        a arvore traz a linha da chave com " + naArvore.length()
                + " caracteres (vazia = nenhum, 60 = a publica oficial da casa)");

        KeyPair par;
        try {
            par = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            System.out.println("[FALHA] este JDK nao tem Ed25519 (precisa de JDK 15 ou mais novo): "
                    + e.getMessage());
            System.exit(2);
            return;
        }
        String publica = base64(par.getPublic().getEncoded());
        String privada = base64(par.getPrivate().getEncoded());
        System.out.println("        par de exemplo gerado agora: publico " + par.getPublic().getEncoded().length
                + " bytes, algoritmo " + par.getPublic().getAlgorithm() + " (jogado fora no fim)");
        confere(!publica.equals(naArvore),
                "a chave de exemplo nao e a chave da arvore: as variantes mudam o comportamento",
                "exemplo=" + publica.length() + " caracteres, arvore=" + naArvore.length());

        escreve(base, "valida", texto, publica, "chave de exemplo colada no lugar certo");
        escreve(base, "ruim", texto, CHAVE_RUIM, "texto que nao e base64 (colagem errada)");
        escreve(base, "b64", texto, CHAVE_B64_SEM_SER_CHAVE, "base64 que nao e uma chave Ed25519");
        escreve(base, "vazia", texto, LINHA_ZERADA, "linha zerada: o estado anterior da casa");

        File parFile = new File(base, "ParDeExemplo.java");
        escreveArquivo(parFile,
                "/**\n"
                + " * Par Ed25519 de exemplo, escrito por GerarVarianteChave na pasta temporaria da\n"
                + " * bancada. NAO e a chave da casa: a da casa esta colada em ChaveDoCanal, e a\n"
                + " * privada correspondente nao existe nesta maquina. Nada aqui sai daqui. Serve\n"
                + " * so para a prova poder assinar um anuncio e conferir o que o aplicativo faz com\n"
                + " * cada linha da chave.\n"
                + " */\n"
                + "final class ParDeExemplo {\n"
                + "    static final String PUBLICA = \"" + publica + "\";\n"
                + "    static final String PRIVADA = \"" + privada + "\";\n"
                + "    static final String RUIM = \"" + CHAVE_RUIM + "\";\n"
                + "    static final String B64_SEM_SER_CHAVE = \"" + CHAVE_B64_SEM_SER_CHAVE + "\";\n"
                + "\n"
                + "    private ParDeExemplo() {\n"
                + "    }\n"
                + "\n"
                + "    /** O par reconstruido a partir dos dois base64 acima, sem gerar nada de novo. */\n"
                + "    static java.security.KeyPair par() throws Exception {\n"
                + "        java.security.KeyFactory kf = java.security.KeyFactory\n"
                + "                .getInstance(br.com.caracore.eco.atualizacao.ChaveDoCanal.ALGORITMO);\n"
                + "        java.security.PublicKey p = kf.generatePublic(\n"
                + "                new java.security.spec.X509EncodedKeySpec(decode(PUBLICA)));\n"
                + "        java.security.PrivateKey s = kf.generatePrivate(\n"
                + "                new java.security.spec.PKCS8EncodedKeySpec(decode(PRIVADA)));\n"
                + "        return new java.security.KeyPair(p, s);\n"
                + "    }\n"
                + "\n"
                + "    static byte[] decode(String texto) {\n"
                + "        return java.util.Base64.getDecoder().decode(texto);\n"
                + "    }\n"
                + "\n"
                + "    static String base64(byte[] dados) {\n"
                + "        return java.util.Base64.getEncoder().encodeToString(dados);\n"
                + "    }\n"
                + "}\n");
        confere(parFile.isFile(), "o arquivo do par de exemplo foi escrito", parFile.getName());

        System.out.println(falhas == 0 ? "PORTAO VERDE" : "PORTAO VERMELHO");
        System.exit(falhas == 0 ? 0 : 1);
    }

    /** Escreve uma variante com a linha da chave trocada, e nada mais no arquivo trocado. */
    private static void escreve(File base, String caso, String original, String valor, String descricao) {
        String variante = trocarLinha(original, valor);
        File destino = new File(new File(new File(base, "src-" + caso), PACOTE), "ChaveDoCanal.java");
        escreveArquivo(destino, variante);
        String gravado = lia(destino);
        confere(destino.isFile() && valor.equals(valorDaLinha(gravado)),
                "variante " + caso + " tem a linha da chave trocada", descricao);
        confere(contagemDe(gravado, "\n") == contagemDe(original, "\n"),
                "variante " + caso + " tem o mesmo numero de linhas do arquivo real",
                "linhas=" + (contagemDe(gravado, "\n") + 1) + ", delta "
                        + (gravado.length() - original.length()) + " caracteres");
        confere(trocarLinha(gravado, valorDaLinha(original)).equals(original),
                "variante " + caso + " so difere do arquivo real pela linha da chave",
                "tirando a linha da chave, os dois textos sao byte identicos");
    }

    /** O valor entre aspas da linha da chave, ou null se a linha nao tem a forma esperada. */
    private static String valorDaLinha(String texto) {
        int inicio = texto.indexOf(LINHA_DA_CHAVE);
        if (inicio < 0) {
            return null;
        }
        int abre = texto.indexOf('"', inicio + LINHA_DA_CHAVE.length());
        int fecha = abre < 0 ? -1 : texto.indexOf('"', abre + 1);
        if (abre < 0 || fecha < 0) {
            return null;
        }
        return texto.substring(abre + 1, fecha);
    }

    /** Troca o valor da linha da chave, preservando ate a ultima linha do arquivo. */
    private static String trocarLinha(String texto, String valor) {
        int inicio = texto.indexOf(LINHA_DA_CHAVE);
        if (inicio < 0) {
            confere(false, "linha da chave encontrada para troca", "ausente");
            return texto;
        }
        int quebra = texto.indexOf('\n', inicio);
        int fim = quebra < 0 ? texto.length() : quebra;
        String linha = texto.substring(inicio, fim);
        int pontoEVirgula = linha.lastIndexOf(";");
        if (pontoEVirgula < 0) {
            confere(false, "linha da chave termina com ponto e virgula", linha);
            return texto;
        }
        return texto.substring(0, inicio) + LINHA_DA_CHAVE + "\"" + valor + "\""
                + linha.substring(pontoEVirgula) + texto.substring(fim);
    }

    private static String lia(File arquivo) {
        try {
            return new String(Files.readAllBytes(arquivo.toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            confere(false, "variante legivel de novo: " + arquivo.getName(), String.valueOf(e));
            return "";
        }
    }

    private static void escreveArquivo(File destino, String texto) {
        File pai = destino.getParentFile();
        if (!pai.isDirectory() && !pai.mkdirs()) {
            confere(false, "pasta criada para " + destino.getName(), String.valueOf(pai));
            return;
        }
        Writer saida = null;
        try {
            saida = new OutputStreamWriter(new FileOutputStream(destino), StandardCharsets.UTF_8);
            saida.write(texto);
        } catch (Exception e) {
            confere(false, "arquivo escrito: " + destino.getName(), String.valueOf(e));
        } finally {
            if (saida != null) {
                try {
                    saida.close();
                } catch (Exception ignorada) {
                    // o que importa ja foi conferido no disco
                }
            }
        }
    }

    private static String base64(byte[] dados) {
        return java.util.Base64.getEncoder().encodeToString(dados);
    }

    private static int contagemDe(String texto, String agulha) {
        int n = 0;
        int i = texto.indexOf(agulha);
        while (i >= 0) {
            n++;
            i = texto.indexOf(agulha, i + agulha.length());
        }
        return n;
    }

    private static void confere(boolean ok, String nome, String detalhe) {
        System.out.println((ok ? "  [ok]   " : "  [FALHA]") + " " + nome
                + (detalhe == null || detalhe.length() == 0 ? "" : "  (" + detalhe + ")"));
        if (!ok) {
            falhas++;
        }
    }
}
