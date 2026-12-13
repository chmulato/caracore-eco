// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.comum;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.Test;

/**
 * A RN-007 em forma de guarda: a contagem e os dados nao dependem de rede, e a unica
 * saida para a internet do codigo principal e o canal opcional de atualizacao.
 *
 * <p>O remedio e o que o proprio inventario da casa nomeia para esta regra: "adicionar
 * uma guarda de arquitetura contra dependencias de rede no fluxo operacional". A prova
 * instrumentada em modo aviao (01/12/2026, AVD) continua sendo a foto do dia; esta
 * guarda roda em toda execucao da cartilha e no Gradle, sem aparelho.
 *
 * <p>Os quatro arquivos abaixo sao os unicos que importam {@code java.net} hoje, medido
 * em 11/12/2026: dois usam so a rede local (escuta mDNS e leitura das interfaces) e dois
 * sao o canal de atualizacao, que e opcional por contrato (RN-008). Qualquer arquivo novo
 * que tocar rede vermelha aqui ate ser declarado nesta lista, com o motivo escrito.
 *
 * <p>A leitura do disco e a mesma funcao que o caso sintetico exercita: a varredura que
 * morde a linha forjada e a que varre a arvore de verdade.
 */
public class GuardaDeRedeDoFluxoLocalTest {

    /** Os unicos arquivos do codigo principal que podem importar java.net, e o que cada um pode. */
    private static final Map<String, Set<String>> PINADOS = new TreeMap<String, Set<String>>();

    static {
        PINADOS.put("br/com/caracore/eco/aparelho/EscutaAnunciosMulticast.java",
                new TreeSet<String>(Arrays.asList("DatagramPacket", "InetAddress", "MulticastSocket",
                        "NetworkInterface", "SocketException", "SocketTimeoutException")));
        PINADOS.put("br/com/caracore/eco/aparelho/LeitorRedeLocal.java",
                new TreeSet<String>(Arrays.asList("InetAddress", "NetworkInterface")));
        PINADOS.put("br/com/caracore/eco/atualizacao/ClienteDeCanal.java",
                new TreeSet<String>(Arrays.asList("HttpURLConnection", "URI", "URISyntaxException",
                        "URL")));
        PINADOS.put("br/com/caracore/eco/atualizacao/ManifestoEco.java",
                new TreeSet<String>(Arrays.asList("URI", "URISyntaxException")));
    }

    @Test
    public void oFluxoDeContagemEDadosNaoImportaRedeNenhuma() {
        Path raiz = raizDoCodigo();
        List<String> sujos = new ArrayList<String>();
        int fontes = 0;
        for (String pacote : Arrays.asList("dominio", "dados")) {
            for (Path arquivo : fontesJava(raiz.resolve("br/com/caracore/eco/" + pacote))) {
                fontes++;
                if (!importacoesDeRede(ler(arquivo)).isEmpty()) {
                    sujos.add(caminhoRelativo(raiz, arquivo));
                }
            }
        }
        assertTrue("a varredura nao achou o nucleo de conta e dados (63 + 6 em 11/12/2026): "
                + fontes, fontes >= 69);
        assertEquals("dominio e dados nao podem importar java.net -- a conta tem de fechar "
                + "sem rede: " + sujos, Collections.emptyList(), sujos);
    }

    @Test
    public void aRedeDoCodigoPrincipalInteiroSaoSoOsQuatroArquivosPinados() {
        Path raiz = raizDoCodigo();
        Map<String, Set<String>> comRede = new TreeMap<String, Set<String>>();
        int total = 0;
        for (Path arquivo : fontesJava(raiz.resolve("br/com/caracore/eco"))) {
            total++;
            Set<String> rede = importacoesDeRede(ler(arquivo));
            if (!rede.isEmpty()) {
                comRede.put(caminhoRelativo(raiz, arquivo), rede);
            }
        }
        assertTrue("censo menor que as 110 fontes medidas em 11/12/2026: " + total, total >= 110);
        assertEquals("so estes quatro arquivos tocam java.net; arquivo novo que importar rede "
                + "tem de ser declarado aqui, com o motivo", PINADOS.keySet(), comRede.keySet());
        for (Map.Entry<String, Set<String>> pinado : PINADOS.entrySet()) {
            assertEquals("imports de rede de " + pinado.getKey(),
                    pinado.getValue(), comRede.get(pinado.getKey()));
        }
    }

    @Test
    public void nenhumaBibliotecaDeRedeDeTerceirosEntraNoCodigoPrincipal() {
        Path raiz = raizDoCodigo();
        List<String> achadas = new ArrayList<String>();
        for (Path arquivo : fontesJava(raiz.resolve("br/com/caracore/eco"))) {
            for (String linha : importacoesProibidas(ler(arquivo))) {
                achadas.add(caminhoRelativo(raiz, arquivo) + ": " + linha);
            }
        }
        assertEquals("java.net.http, javax.net, okhttp e retrofit nao moram no codigo principal: "
                + achadas, Collections.emptyList(), achadas);
    }

    /**
     * A prova de que a guarda morde: a mesma funcao que varre o disco acusa a linha
     * forjada. Sem este caso, a varredura poderia passar vazia para sempre.
     */
    @Test
    public void aVarreduraAcusaALinhaForjadaEEntendeOImportComum() {
        assertEquals("a guarda tem de morder a importacao de rede", new TreeSet<String>(
                Arrays.asList("Socket", "URL")),
                importacoesDeRede("import java.net.Socket;\n  import java.net.URL;\n"));
        assertTrue("import comum nao e rede", importacoesDeRede("import java.util.List;").isEmpty());
        assertTrue("android.net.Uri e endereco de recurso, nao dependencia de internet",
                importacoesProibidas("import android.net.Uri;").isEmpty());
        assertEquals("a guarda tem de morder a biblioteca de terceiros", 1,
                importacoesProibidas("import okhttp3.OkHttpClient;").size());
        assertEquals("java.net.http tambem e rede", 1,
                importacoesProibidas("import java.net.http.HttpClient;").size());
        assertTrue("java.net sozinho nao e terceiro: quem responde por ele e o pino dos quatro",
                importacoesProibidas("import java.net.URL;").isEmpty());
    }

    // ------------------------------------------------------------------ instrumentos

    /** As classes de java.net que o texto importa; a mesma funcao serve disco e caso forjado. */
    static Set<String> importacoesDeRede(String texto) {
        Set<String> classes = new TreeSet<String>();
        for (String linha : texto.split("\r?\n")) {
            String limpa = linha.trim();
            if (!limpa.startsWith("import java.net.")) {
                continue;
            }
            String resto = limpa.substring("import java.net.".length());
            int fim = resto.indexOf(';');
            classes.add(fim >= 0 ? resto.substring(0, fim) : resto);
        }
        return classes;
    }

    /** Importacoes de rede de terceiros ou de pilha de biblioteca; vazio e o esperado. */
    static List<String> importacoesProibidas(String texto) {
        List<String> achadas = new ArrayList<String>();
        String[] proibidos = { "import java.net.http.", "import javax.net.", "import okhttp",
                "import retrofit" };
        for (String linha : texto.split("\r?\n")) {
            String limpa = linha.trim();
            for (String prefixo : proibidos) {
                if (limpa.startsWith(prefixo)) {
                    achadas.add(limpa);
                    break;
                }
            }
        }
        return achadas;
    }

    /**
     * A raiz de {@code src/main/java}: a cartilha roda da raiz do repositorio e o Gradle,
     * do modulo {@code android/}; as duas posicoes sao aceitas, e nada e presumido.
     */
    static Path raizDoCodigo() {
        Path inicio = Paths.get("").toAbsolutePath();
        for (Path pasta = inicio; pasta != null; pasta = pasta.getParent()) {
            for (Path candidata : Arrays.asList(
                    pasta.resolve("android").resolve("src").resolve("main").resolve("java"),
                    pasta.resolve("src").resolve("main").resolve("java"))) {
                if (Files.isDirectory(candidata.resolve("br/com/caracore/eco"))) {
                    return candidata;
                }
            }
        }
        fail("nao encontrei src/main/java a partir de " + inicio);
        return null;
    }

    private static List<Path> fontesJava(final Path raizDoPacote) {
        final List<Path> fontes = new ArrayList<Path>();
        if (!Files.isDirectory(raizDoPacote)) {
            return fontes;
        }
        try {
            Files.walkFileTree(raizDoPacote, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path arquivo, BasicFileAttributes atributos) {
                    if (arquivo.getFileName().toString().endsWith(".java")) {
                        fontes.add(arquivo);
                    }
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            throw new AssertionError("nao consegui varrer " + raizDoPacote + ": " + e.getMessage());
        }
        Collections.sort(fontes);
        return fontes;
    }

    private static String ler(Path arquivo) {
        try {
            return new String(Files.readAllBytes(arquivo), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new AssertionError("nao consegui ler " + arquivo + ": " + e.getMessage());
        }
    }

    private static String caminhoRelativo(Path raiz, Path arquivo) {
        return raiz.relativize(arquivo).toString().replace('\\', '/');
    }
}
