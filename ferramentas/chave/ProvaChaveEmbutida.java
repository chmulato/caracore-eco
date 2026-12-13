// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
import br.com.caracore.eco.atualizacao.ChaveDoCanal;
import br.com.caracore.eco.atualizacao.ClienteDeCanal;
import br.com.caracore.eco.atualizacao.EstadoDaChave;
import br.com.caracore.eco.atualizacao.FichaDaLoja;
import br.com.caracore.eco.atualizacao.ManifestoEco;
import br.com.caracore.eco.atualizacao.RecusaCanal;
import br.com.caracore.eco.atualizacao.VersaoDoApp;
import br.com.caracore.eco.atualizacao.VerificadorDeCanal;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Arrays;
import java.util.Base64;

/**
 * Prova do canal com a linha da chave publica preenchida, executada na bancada.
 *
 * O que isto faz, em linguagem de loja: o celular so aceita um anuncio de versao
 * nova se a casa assinar esse anuncio com a chave que esta colada dentro do
 * aplicativo. A arvore da casa ja tem a publica oficial colada (05/12/2026), entao o
 * caminho "chave configurada" e o caminho de sempre. Esta ferramenta roda o codigo
 * de sempre contra copias do arquivo da chave em que a linha tem outro valor -- uma
 * chave de exemplo gerada agora, um texto colado errado, um base64 que nao e chave, e
 * a linha zerada -- todas numa pasta temporaria, jogadas fora no fim. O repositorio
 * nao e tocado: uma das assercoes le o arquivo real e confere que a linha traz a
 * publica oficial.
 *
 * Quatro corridas, todas com este mesmo arquivo:
 *   valida -- chave de exemplo no lugar certo: o anuncio assinado entra, o que nao
 *            confere e recusado com o nome do campo;
 *   ruim   -- texto colado que nao e base64 (alguem colou errado): a guarda diz
 *            "nao ha chave", sem lancar, e a recusa diz o que esta errado;
 *   b64    -- base64 correto que nao e uma chave Ed25519: o mesmo fim, com outro
 *            motivo;
 *   vazia  -- a linha zerada, como variante: o estado em que a casa ficou ate
 *            04/12/2026, que ainda tem de recusar com nome e sem abrir soquete.
 *
 * O que esta prova NAO faz: nao abre soquete nenhum (nenhum caso chama
 * {@code conferir}, e o unico contato que existe nesta maquina e a leitura de um
 * arquivo da arvore); nao executa tela nem View; nao usa chave privada da casa,
 * que nao existe neste repositorio -- o que circula aqui e publica de exemplo e a
 * publica oficial ja colada; nao roda no celular; e nao confere o transporte -- a
 * rota com servidor em 127.0.0.1 pertence a cartilha JUnit de
 * {@code android/src/test/.../atualizacao/ClienteDeCanalTest.java}, que roda sob
 * Gradle, fora deste portao.
 *
 * A consequencia no relogio do turno e composta, e cada metade tem prova propria:
 * aqui fica que a guarda consultada a cada batida devolve falso sem lancar quando a
 * chave colada nao presta, e na prova da ponte (ferramentas/ponte) fica que com a
 * guarda fechada -- hoje pelo relogio ou pelo contato em voo, porque a linha da
 * arvore esta preenchida -- a batida nao cria fio nem toca na pasta privada.
 */
public final class ProvaChaveEmbutida {

    private static final String ARQUIVO_DA_CHAVE =
            "android/src/main/java/br/com/caracore/eco/atualizacao/ChaveDoCanal.java";

    /** O comeco da linha da chave, lido sem assumir o valor que esta depois do "=". */
    private static final String LINHA_DA_CHAVE =
            "public static final String CHAVE_PUBLICA_BASE64 = ";

    /** A publica oficial da casa, colada na arvore em 05/12/2026 por pedido do dono. */
    private static final String CHAVE_OFICIAL =
            "MCowBQYDK2VwAyEAv68HAImJisMxehn8H9phSPxXa9GZ1cfp0TfDkiqwXMY=";

    private static final String URL_BOA = FichaDaLoja.urlOficial("1.1.0");
    private static final String HEX_64 = repetido('a', 64);
    private static final String PUBLICADO_BOA = "2026-12-01T14:00:00Z";
    private static final byte[] PAYLOAD_BOA = payload(2, "1.1.0", URL_BOA, HEX_64, 2048576L, 1);

    private static int total;
    private static int falhas;

    private static String caso = "valida";
    private static KeyPair parDaCasaDeExemplo;
    private static KeyPair parEstranho;

    private ProvaChaveEmbutida() {
    }

    public static void main(String[] args) {
        caso = args.length > 0 ? args[0] : "valida";
        System.out.println("== CaraCore Eco - prova da linha da chave em variante (caso " + caso + ") ==");
        try {
            parDaCasaDeExemplo = ParDeExemplo.par();
            parEstranho = KeyPairGenerator.getInstance(ChaveDoCanal.ALGORITMO).generateKeyPair();
        } catch (Exception e) {
            System.out.println("[FALHA] nao deu para montar os pares de Ed25519 (JDK 15 ou mais novo): " + e);
            System.exit(2);
            return;
        }
        System.out.println("        quem assina nesta corrida e um par de exemplo gerado agora; a 'outra chave' e um"
                + " segundo par, que nunca assina nada que a casa liberaria. Nada aqui e chave da casa.");
        System.out.println();

        try {
            premissas();
            if ("valida".equals(caso)) {
                comChaveValida();
            } else if ("ruim".equals(caso)) {
                comTextoForaDoBase64();
            } else if ("b64".equals(caso)) {
                comBase64QueNaoEChave();
            } else if ("vazia".equals(caso)) {
                semChaveEmbutida();
            } else {
                verificar("caso conhecido na linha de comando", false, "caso=" + caso);
            }
        } catch (Throwable t) {
            verificar("a corrida " + caso + " nao estourou no meio", false,
                    t.getClass().getName() + ": " + t.getMessage());
        }

        System.out.println("verificacoes: " + total + " | falhas: " + falhas);
        System.out.println(falhas == 0 ? "PORTAO VERDE" : "PORTAO VERMELHO");
        System.exit(falhas == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------------ premissas

    private static void premissas() throws Exception {
        secao("0 o que tem de ser verdade antes de qualquer caso");
        String doDisco = new String(Files.readAllBytes(new File(ARQUIVO_DA_CHAVE).toPath()),
                StandardCharsets.UTF_8);
        String naArvore = valorDaLinha(doDisco);
        verificar("a linha da chave da arvore aparece uma vez so e traz a publica oficial",
                conta(doDisco, LINHA_DA_CHAVE) == 1 && CHAVE_OFICIAL.equals(naArvore),
                "tam=" + (naArvore == null ? "sem aspas" : naArvore.length()) + " em " + ARQUIVO_DA_CHAVE);
        String carregada = embutida();
        String esperada = esperadaDoCaso();
        verificar("a classe carregada nesta corrida e a variante pedida",
                esperada.equals(carregada), "caso=" + caso + ", tamanho=" + carregada.length());
        verificar("o algoritmo das duas pontas continua Ed25519",
                "Ed25519".equals(ChaveDoCanal.ALGORITMO), ChaveDoCanal.ALGORITMO);
    }

    private static void comChaveValida() throws Exception {
        secao("1 a guarda do canal abre quando a chave da casa esta colada");
        verificar("com a chave de exemplo colada, haChaveEmbutida() e verdadeiro",
                ChaveDoCanal.haChaveEmbutida(), null);
        verificar("o diagnostico nomeia a chave pronta", ChaveDoCanal.estado() == EstadoDaChave.PRONTA,
                ChaveDoCanal.estado().paraExibir());
        PublicKey embutida = null;
        try {
            embutida = ChaveDoCanal.chavePublicaDoApp();
        } catch (Throwable t) {
            verificar("chavePublicaDoApp() devolve a chave, nao uma excecao", false,
                    t.getClass().getSimpleName() + ": " + t.getMessage());
        }
        verificar("a chave embutida e a mesma do par de exemplo, byte a byte",
                embutida != null
                        && Arrays.equals(embutida.getEncoded(), ParDeExemplo.decode(ParDeExemplo.PUBLICA)),
                embutida == null ? "null" : embutida.getAlgorithm() + "/" + embutida.getFormat());

        secao("2 o anuncio assinado pela chave embutida entra por inteiro");
        VerificadorDeCanal doApp = null;
        try {
            doApp = VerificadorDeCanal.doApp();
            verificar("VerificadorDeCanal.doApp() nasce (sem chave embutida ele recusava)", true, null);
        } catch (Throwable t) {
            verificar("VerificadorDeCanal.doApp() nasce (sem chave embutida ele recusava)", false,
                    t.getClass().getSimpleName() + ": " + t.getMessage());
        }
        byte[] corpo = envelope(parDaCasaDeExemplo, PAYLOAD_BOA, "");
        ManifestoEco manifesto = null;
        try {
            manifesto = doApp.verificarManifesto(corpo);
            verificar("o corpo assinado pela chave embutida virou manifesto", true, null);
        } catch (Throwable t) {
            verificar("o corpo assinado pela chave embutida virou manifesto", false,
                    t.getClass().getSimpleName() + ": " + t.getMessage());
        }
        verificar("os campos que a tela mostra vem do payload assinado",
                manifesto != null && manifesto.versionCode() == 2
                        && "1.1.0".equals(manifesto.versionName())
                        && manifesto.minVersionCode() == 1
                        && manifesto.sizeBytes() == 2048576L,
                manifesto == null ? "null" : "code=" + manifesto.versionCode());
        verificar("com a chave certa a novidade e novidade",
                manifesto != null && manifesto.eMaisNovaQue(instalada(1)), null);
        verificar("a mesma versao que ja esta no aparelho nao e novidade",
                manifesto != null && !manifesto.eMaisNovaQue(instalada(2)), null);
        verificar("abaixo do minimo o aparelho e empurrado para atualizar",
                manifesto != null && manifesto.estaAbaixoDoMinimo(0), null);
        verificar("sem leitura do aparelho nenhum alarme de minimo",
                manifesto != null && !manifesto.estaAbaixoDoMinimo(instalada(0)), null);
        verificar("o endereco do pacote que a casa assinou e o da loja",
                manifesto != null && URL_BOA.equals(manifesto.apkUrl()), manifesto == null
                ? "null" : manifesto.apkUrl());

        secao("3 com a chave configurada, o que nao confere continua recusado");
        recusaSignature(doApp, envelope(parEstranho, PAYLOAD_BOA, ""), "assinado por outra chave");
        recusaSignature(doApp, payloadTrocadoMantendoAAssinatura(), "payload trocado por baixo da assinatura");
        recusaSignature(doApp, envelopeComAssinatura(payload(9, "9.9.9", URL_BOA, HEX_64, 1L, 1), "AAAA"),
                "assinatura de placeholder");
        String depois = recusaOuaceito(doApp, corpo);
        verificar("o mesmo corpo honesto continua aceito depois das mutacoes",
                depois.startsWith("aceito"), depois);
        recusaSignature(doApp, envelopeComAssinatura(PAYLOAD_BOA, ""), "assinatura ausente");
        recusaSignature(doApp, trocaByte(corpo, corpo.length - 12), "assinatura com um byte virado");
        String mentiroso = recusaOuaceito(doApp,
                envelope(parEstranho, PAYLOAD_BOA, "\"key_id\":\"eco-2026-11\""));
        verificar("key_id mentiroso nao escolhe com qual chave conferir",
                mentiroso.contains("signature"), mentiroso);
        ManifestoEco ignorandoOMirror = null;
        try {
            ignorandoOMirror = doApp.verificarManifesto(
                    envelope(parDaCasaDeExemplo, PAYLOAD_BOA, "\"versionCode\":999,\"versionName\":\"9.9.9\""));
        } catch (Throwable t) {
            verificar("o espelho aberto nao estraga o que esta assinado", false,
                    t.getClass().getSimpleName() + ": " + t.getMessage());
        }
        verificar("o espelho aberto nao manda no que a tela mostra",
                ignorandoOMirror != null && ignorandoOMirror.versionCode() == 2
                        && "1.1.0".equals(ignorandoOMirror.versionName()),
                ignorandoOMirror == null ? "null" : "code=" + ignorandoOMirror.versionCode());

        secao("4 o contato do aplicativo existe, e nada aqui fala com a rede");
        File pasta = new File(System.getProperty("java.io.tmpdir"), "eco-chave-" + System.currentTimeMillis());
        ClienteDeCanal cliente = null;
        try {
            cliente = ClienteDeCanal.doApp(pasta);
            verificar("ClienteDeCanal.doApp(pasta) nasce agora que a chave existe", true, null);
        } catch (Throwable t) {
            verificar("ClienteDeCanal.doApp(pasta) nasce agora que a chave existe", false,
                    t.getClass().getSimpleName() + ": " + t.getMessage());
        }
        verificar("o endereco que o cliente usa e o da casa, fixo",
                cliente != null && cliente.endereco().contains("caracore-eco/releases/latest"),
                cliente == null ? "null" : cliente.endereco());
        String linha = cliente == null ? "null" : cliente.paraExibir();
        verificar("a linha de suporte nao expoe a chave nem o caminho da pasta privada",
                cliente != null && !linha.contains("BEGIN") && !linha.contains(ParDeExemplo.PUBLICA)
                        && !linha.contains(ParDeExemplo.PRIVADA)
                        && !linha.contains(System.getProperty("java.io.tmpdir")), linha);
        String[] oQueAparelhou = pasta.list();
        verificar("nenhuma pasta foi tocada: sem contato, nada e escrito no disco",
                cliente != null && (oQueAparelhou == null || oQueAparelhou.length == 0),
                pasta.getAbsolutePath());
    }

    private static void comTextoForaDoBase64() throws Exception {
        secao("1 chave colada com caractere que nao e base64");
        boolean lancou = false;
        String motivo = "";
        boolean embutida = false;
        try {
            embutida = ChaveDoCanal.haChaveEmbutida();
        } catch (Throwable t) {
            lancou = true;
            motivo = t.getClass().getSimpleName() + ": " + t.getMessage();
        }
        verificar("a guarda do relogio do turno devolve falso, sem lancar",
                !lancou && !embutida, lancou ? motivo : "haChaveEmbutida()=" + embutida);
        verificar("o diagnostico nomeia o texto fora do base64",
                ChaveDoCanal.estado() == EstadoDaChave.FORA_DO_BASE64,
                ChaveDoCanal.estado().paraExibir());
        String recusa = recusaDaChave();
        verificar("a recusa diz o que esta colado errado, nao que falta a chave",
                recusa.contains("base64") && !recusa.contains("ainda nao tem"), recusa);
        String doVerificador = recusaDoVerificador();
        verificar("o verificador do aplicativo nao nasce com a chave quebrada",
                doVerificador.contains("base64"), doVerificador);
        String doCliente = recusaDoCliente(new File(System.getProperty("java.io.tmpdir"), "eco-chave-ruim"));
        verificar("o cliente do canal tambem para antes de qualquer contato",
                doCliente.contains("base64"), doCliente);
        verificar("a variante existe so na bancada: o texto colado nao e uma chave",
                ParDeExemplo.RUIM.equals(embutida()), "tam=" + embutida().length());
    }

    private static void comBase64QueNaoEChave() throws Exception {
        secao("1 base64 correto que nao e uma chave Ed25519");
        boolean lancou = false;
        boolean embutida = false;
        try {
            embutida = ChaveDoCanal.haChaveEmbutida();
        } catch (Throwable t) {
            lancou = true;
        }
        verificar("a guarda devolve falso sem lancar, mesmo com texto no lugar",
                !lancou && !embutida, "lancou=" + lancou + " embutida=" + embutida);
        verificar("o diagnostico nomeia o base64 que nao e chave Ed25519",
                ChaveDoCanal.estado() == EstadoDaChave.INVALIDA,
                ChaveDoCanal.estado().paraExibir());
        String recusa = recusaDaChave();
        verificar("a recusa nomeia a chave que nao e Ed25519",
                recusa.contains("Ed25519") || recusa.contains("EdDSA"), recusa);
        verificar("a recusa nao mente dizendo que ainda nao ha chave",
                !recusa.contains("ainda nao tem"), recusa);
        String doVerificador = recusaDoVerificador();
        verificar("sem chave que confira, o verificador do aplicativo nao nasce",
                !doVerificador.equals("null"), doVerificador);
        String doCliente = recusaDoCliente(new File(System.getProperty("java.io.tmpdir"), "eco-chave-b64"));
        verificar("o cliente do canal para antes de abrir soquete", !doCliente.equals("null"), doCliente);
        String aceitoComAChaveCerta = recusaOuaceito(novoCom(parDaCasaDeExemplo.getPublic()),
                envelope(parDaCasaDeExemplo, PAYLOAD_BOA, ""));
        verificar("a chave de exemplo confere quando passada por parametro: o que nao confere e a colada",
                aceitoComAChaveCerta.startsWith("aceito"), aceitoComAChaveCerta);
    }

    private static void semChaveEmbutida() throws Exception {
        secao("1 a variante de linha zerada: o estado em que a casa ficou ate 04/12/2026");
        verificar("com a linha zerada, haChaveEmbutida() e falso", !ChaveDoCanal.haChaveEmbutida(), null);
        verificar("o diagnostico nomeia o pacote que nasceu sem chave",
                ChaveDoCanal.estado() == EstadoDaChave.AUSENTE,
                ChaveDoCanal.estado().paraExibir());
        String recusa = recusaDaChave();
        verificar("a recusa diz que ainda nao ha chave e de quem e o pedido",
                recusa.contains("ainda nao tem chave publica embutida")
                        && recusa.contains("pedido do dono"), recusa);
        String doVerificador = recusaDoVerificador();
        verificar("o verificador do aplicativo recusa pelo mesmo motivo",
                doVerificador.contains("chave publica"), doVerificador);
        String doCliente = recusaDoCliente(new File(System.getProperty("java.io.tmpdir"), "eco-chave-vazia"));
        verificar("o cliente do canal recusa antes de abrir soquete",
                doCliente.contains("chave publica"), doCliente);
        String aceitoComAChaveCerta = recusaOuaceito(novoCom(parDaCasaDeExemplo.getPublic()),
                envelope(parDaCasaDeExemplo, PAYLOAD_BOA, ""));
        verificar("o par de exemplo assina e confere fora do aplicativo",
                aceitoComAChaveCerta.startsWith("aceito"), aceitoComAChaveCerta);
        String naArvore = valorDaLinha(new String(Files.readAllBytes(new File(ARQUIVO_DA_CHAVE).toPath()),
                StandardCharsets.UTF_8));
        verificar("a variante esta zerada e a arvore segue com a oficial: o repositorio nao foi tocado",
                embutida().length() == 0 && CHAVE_OFICIAL.equals(naArvore),
                "variante tam=" + embutida().length() + ", arvore tam="
                        + (naArvore == null ? "sem aspas" : naArvore.length()));
    }

    // ------------------------------------------------------------------ interno

    private static String esperadaDoCaso() {
        if ("valida".equals(caso)) {
            return ParDeExemplo.PUBLICA;
        }
        if ("ruim".equals(caso)) {
            return ParDeExemplo.RUIM;
        }
        if ("b64".equals(caso)) {
            return ParDeExemplo.B64_SEM_SER_CHAVE;
        }
        return "";
    }

    /** O valor da constante na classe carregada, lido por reflexao (evita o valor colado no .class). */
    private static String embutida() throws Exception {
        Field campo = ChaveDoCanal.class.getDeclaredField("CHAVE_PUBLICA_BASE64");
        campo.setAccessible(true);
        Object valor = campo.get(null);
        return valor == null ? "" : String.valueOf(valor);
    }

    private static VerificadorDeCanal novoCom(PublicKey chave) {
        return new VerificadorDeCanal(chave);
    }

    private static VersaoDoApp instalada(int codigoCurto) {
        return VersaoDoApp.de(new VersaoDoApp.Bruto(codigoCurto, VersaoDoApp.SEM_CODIGO_LONGO, "1.0.0"));
    }

    private static void recusaSignature(VerificadorDeCanal verificador, byte[] corpo, String nome) {
        String saida = recusaOuaceito(verificador, corpo);
        verificar(nome + " e recusado com o campo da assinatura",
                saida.contains("signature"), saida);
    }

    /** Devolve o campo e o motivo da recusa, ou texto vazio quando o corpo foi aceito. */
    private static String recusaOuaceito(VerificadorDeCanal verificador, byte[] corpo) {
        try {
            ManifestoEco manifesto = verificador.verificarManifesto(corpo);
            return "aceito code=" + manifesto.versionCode();
        } catch (RecusaCanal e) {
            return "recusa[" + e.campo() + "]: " + e.getMessage();
        } catch (Throwable t) {
            return t.getClass().getSimpleName() + ": " + t.getMessage();
        }
    }

    /** O que {@code ChaveDoCanal.chavePublicaDoApp()} devolve quando nao devolve a chave. */
    private static String recusaDaChave() {
        try {
            ChaveDoCanal.chavePublicaDoApp();
            return "null";
        } catch (Throwable t) {
            return nomeEMotivo(t);
        }
    }

    private static String recusaDoVerificador() {
        try {
            VerificadorDeCanal.doApp();
            return "null";
        } catch (Throwable t) {
            return nomeEMotivo(t);
        }
    }

    private static String recusaDoCliente(File pasta) {
        try {
            ClienteDeCanal.doApp(pasta);
            return "null";
        } catch (Throwable t) {
            return nomeEMotivo(t);
        }
    }

    private static String nomeEMotivo(Throwable t) {
        return t.getClass().getSimpleName() + ": " + t.getMessage();
    }

    private static byte[] envelope(KeyPair par, byte[] payload, String espelhoAberto) throws Exception {
        Signature assinatura = Signature.getInstance(ChaveDoCanal.ALGORITMO);
        assinatura.initSign(par.getPrivate());
        assinatura.update(payload);
        StringBuilder sb = new StringBuilder(2048);
        sb.append("{\"payload\":\"").append(base64(payload))
                .append("\",\"signature\":\"").append(base64(assinatura.sign())).append('"');
        if (espelhoAberto.length() > 0) {
            sb.append(',').append(espelhoAberto);
        }
        sb.append('}');
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Envelope com a assinatura trocada por outro texto, mantendo o payload. */
    private static byte[] envelopeComAssinatura(byte[] payload, String assinaturaBase64) {
        return ("{\"payload\":\"" + base64(payload) + "\",\"signature\":\"" + assinaturaBase64
                + "\",\"key_id\":\"eco-2026-11\"}").getBytes(StandardCharsets.UTF_8);
    }

    /**
     * O golpe da vitrine: o arquivo servido anuncia uma versao e a assinatura
     * que o acompanha e valida -- para outra versao. O payload assinado e o de
     * sempre; o que o canal devolve no campo payload e outro. Sem conferir os
     * bytes que chegaram, o aplicativo leria o que nao foi assinado.
     */
    private static byte[] payloadTrocadoMantendoAAssinatura() throws Exception {
        Signature assinatura = Signature.getInstance(ChaveDoCanal.ALGORITMO);
        assinatura.initSign(parDaCasaDeExemplo.getPrivate());
        assinatura.update(PAYLOAD_BOA);
        return ("{\"payload\":\"" + base64(payload(3, "1.3.0", URL_BOA, HEX_64, 2048576L, 1))
                + "\",\"signature\":\"" + base64(assinatura.sign()) + "\"}").getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] payload(int versionCode, String versionName, String apkUrl, String sha256,
            long sizeBytes, int minVersionCode) {
        StringBuilder sb = new StringBuilder(512);
        sb.append('{');
        sb.append("\"appId\":\"eco\",");
        sb.append("\"channel\":\"stable\",");
        sb.append("\"versionCode\":").append(versionCode).append(',');
        sb.append("\"versionName\":\"").append(versionName).append("\",");
        sb.append("\"apkUrl\":\"").append(apkUrl).append("\",");
        sb.append("\"sha256\":\"").append(sha256).append("\",");
        sb.append("\"sizeBytes\":").append(sizeBytes).append(',');
        sb.append("\"publishedAt\":\"").append(PUBLICADO_BOA).append("\",");
        sb.append("\"minVersionCode\":").append(minVersionCode);
        sb.append('}');
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] trocaByte(byte[] corpo, int posicao) {
        byte[] copia = Arrays.copyOf(corpo, corpo.length);
        int i = posicao < 0 ? 0 : (posicao >= copia.length ? copia.length - 1 : posicao);
        copia[i] = copia[i] == 'a' ? (byte) 'b' : (byte) 'a';
        return copia;
    }

    private static String base64(byte[] dados) {
        return Base64.getEncoder().encodeToString(dados);
    }

    private static String repetido(char c, int n) {
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) {
            sb.append(c);
        }
        return sb.toString();
    }

    /** O valor entre aspas da linha da chave num texto de arquivo, ou null se a linha nao tem a forma. */
    private static String valorDaLinha(String texto) {
        int inicio = texto.indexOf(LINHA_DA_CHAVE);
        if (inicio < 0) {
            return null;
        }
        int abre = texto.indexOf('"', inicio + LINHA_DA_CHAVE.length());
        int fecha = abre < 0 ? -1 : texto.indexOf('"', abre + 1);
        return (abre < 0 || fecha < 0) ? null : texto.substring(abre + 1, fecha);
    }

    private static int conta(String texto, String agulha) {
        int n = 0;
        int i = texto.indexOf(agulha);
        while (i >= 0) {
            n++;
            i = texto.indexOf(agulha, i + agulha.length());
        }
        return n;
    }

    private static void secao(String titulo) {
        System.out.println("-- " + titulo);
    }

    private static void verificar(String nome, boolean ok, String detalhe) {
        total++;
        if (!ok) {
            falhas++;
        }
        System.out.println((ok ? "  [ok]   " : "  [FALHA]") + " " + nome
                + (detalhe == null || detalhe.length() == 0 ? "" : "  (" + detalhe + ")"));
    }
}
