// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import br.com.caracore.eco.atualizacao.ChaveDoCanal;
import br.com.caracore.eco.atualizacao.ManifestoEco;
import br.com.caracore.eco.atualizacao.RecusaCanal;
import br.com.caracore.eco.atualizacao.VerificadorDeCanal;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;

/**
 * Assina o manifesto do canal de atualizacao do Eco e grava o latest.json da
 * versao que vai ao ar.
 *
 * O que isto faz, em linguagem de loja: le o .apk da versao, mede tamanho e
 * SHA-256 com as proprias maos (nao confia em numero escrito a mao), monta o
 * payload canonico que o app le ({@link ManifestoEco}), assina esses mesmos
 * bytes com a chave privada do canal e grava o envelope
 * {"payload":"...","signature":"..."} que o gateway devolve. O arquivo so e
 * gravado depois de o proprio verificador do app
 * ({@link VerificadorDeCanal#doApp()}, com a publica embutida em
 * {@link ChaveDoCanal}) dizer que aquele envelope e valido.
 *
 * De onde vem a chave privada, nesta ordem:
 *   1. --chave &lt;caminho&gt;, quando dado na linha de comando;
 *   2. a variavel de ambiente ECO_CHANNEL_KEY_PATH;
 *   3. o caminho padrao do cofre do dono (E:\CC_KEYS\eco\eco-channel.pem).
 *
 * Sem chave disponivel a ferramenta aborta com codigo 2 e nao grava nada: um
 * manifesto sem assinatura valida e recusado pelo app, entao publicar um seria
 * pior do que deixar o canal mudo. O conteudo da chave nunca e impresso, nunca
 * e copiado para a saida e nunca entra no repositorio (.gitignore barra *.pem).
 *
 * O que isto nao faz: nao sobe nada para o GitHub (anexar o arquivo a release e
 * pedido do dono), nao gera chave, nao troca a publica embutida no app e nao
 * aceita chave de outra casa. Antes de assinar de verdade, um desafio fixo e
 * assinado e conferido contra a publica do app: chave errada produziria um
 * manifesto que o aparelho recusaria na tela de atualizacao, e essa recusa e
 * barata aqui e cara la fora.
 *
 * Codigo de saida: 0 = gravou e o app conferiu; 1 = contrato ou conteudo
 * errado; 2 = chave indisponivel, formato nao lido ou uso errado.
 *
 * USO (o .bat ao lado compila o app e roda isto):
 *
 *   ferramentas\assinar-manifesto-do-canal.bat --apk dist\caracore-eco-1.0.6.apk
 *       --version-code 7 --version-name 1.0.6 --tag v1.0.6
 *       --published-at 2026-12-09T21:39:57Z --min-version-code 6
 *       --saida ferramentas\out\canal\latest.json
 */
public final class AssinadorDoCanal {

    /** Variavel de ambiente que aponta a chave privada do canal, quando usada. */
    private static final String VARIAVEL_DA_CHAVE = "ECO_CHANNEL_KEY_PATH";

    /** Caminho do cofre do dono, usado quando nem a variavel nem --chave existem. */
    private static final String CAMINHO_PADRAO_DA_CHAVE = "E:\\CC_KEYS\\eco\\eco-channel.pem";

    /**
     * Mensagem fixa assinada so para conferir "esta chave e a da casa?". E ASCII
     * e nao muda entre rondas: a mesma chave da sempre a mesma resposta, e o
     * resultado nao depende do relogio nem do idioma da maquina.
     */
    private static final byte[] DESAFIO =
            "caracore-eco:desafio-do-assinador-do-canal".getBytes(StandardCharsets.US_ASCII);

    /** Envelope PKCS#8 de uma chave Ed25519 de 32 bytes (o que sai de openssl genpkey). */
    private static final byte[] ENVOLUCRIO_PKCS8 = {
            0x30, 0x2e, 0x02, 0x01, 0x00, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x70,
            0x04, 0x22, 0x04, 0x20};

    /** A identidade da curva Ed25519 dentro do DER. */
    private static final byte[] OID_ED25519 = {0x06, 0x03, 0x2b, 0x65, 0x70};

    private static final String[] CABECALHOS_PEM = {
            "-----BEGIN PRIVATE KEY-----", "-----BEGIN EC PRIVATE KEY-----"};

    private static final String CABECALHO_OPENSSH = "-----BEGIN OPENSSH PRIVATE KEY-----";

    /** O mesmo teto que o app impoe ao corpo do canal. */
    private static final int TETO_DO_CORPO = VerificadorDeCanal.LIMITE_CORPO_MANIFESTO;

    private AssinadorDoCanal() {
    }

    public static void main(String[] args) {
        int codigo;
        try {
            codigo = executar(args);
        } catch (ErroDeUso uso) {
            codigo = 2;
        } catch (RecusaCanal recusa) {
            System.out.println("[FALHA] " + recusa.getMessage()
                    + (recusa.campo().length() > 0 ? " (campo " + recusa.campo() + ")" : ""));
            codigo = 1;
        } catch (IOException problemas) {
            System.out.println("[FALHA] arquivo: " + problemas.getMessage());
            codigo = 2;
        }
        System.exit(codigo);
    }

    // ------------------------------------------------------------------ passos

    private static int executar(String[] args) throws IOException {
        String apk = null;
        String versionName = null;
        String tag = null;
        String publicadoEm = null;
        String saida = null;
        String notas = "";
        String esperaPayload = null;
        String chaveExplicita = null;
        int versionCode = -1;
        int minVersionCode = -1;

        for (int i = 0; i < args.length; i++) {
            String nome = args[i];
            String valor = i + 1 < args.length ? args[i + 1] : null;
            if (nome.equals("--apk")) {
                apk = exija(valor, nome);
                i++;
            } else if (nome.equals("--version-code")) {
                versionCode = inteiro(exija(valor, nome), nome);
                i++;
            } else if (nome.equals("--version-name")) {
                versionName = exija(valor, nome);
                i++;
            } else if (nome.equals("--tag")) {
                tag = exija(valor, nome);
                i++;
            } else if (nome.equals("--published-at")) {
                publicadoEm = exija(valor, nome);
                i++;
            } else if (nome.equals("--min-version-code")) {
                minVersionCode = inteiro(exija(valor, nome), nome);
                i++;
            } else if (nome.equals("--notas")) {
                notas = exija(valor, nome);
                i++;
            } else if (nome.equals("--saida")) {
                saida = exija(valor, nome);
                i++;
            } else if (nome.equals("--chave")) {
                chaveExplicita = exija(valor, nome);
                i++;
            } else if (nome.equals("--esperar-payload")) {
                esperaPayload = exija(valor, nome);
                i++;
            } else {
                System.out.println("[FALHA] argumento que eu nao conheco: " + nome);
                uso();
                throw new ErroDeUso();
            }
        }
        if (apk == null || versionName == null || tag == null || publicadoEm == null
                || versionCode <= 0) {
            System.out.println("[FALHA] faltou argumento obrigatorio");
            uso();
            throw new ErroDeUso();
        }
        if (saida == null) {
            saida = "latest.json";
        }
        if (minVersionCode <= 0) {
            // Sem minimo declarado o manifesto nao bloqueia downgrade nenhum: e o
            // minimo que nao exige o improvavel de quem instala.
            minVersionCode = versionCode;
            System.out.println("[aviso] --min-version-code nao dado; usando " + minVersionCode
                    + " (o manifesto nao vai bloquear downgrade)");
        }
        if (!tag.equals("v" + versionName)) {
            System.out.println("[aviso] a etiqueta " + tag + " nao e v" + versionName
                    + "; o endereco do pacote sai da etiqueta, confira se e a que vai ao ar");
        }

        Path arquivoApk = Paths.get(apk);
        if (!Files.isRegularFile(arquivoApk)) {
            System.out.println("[FALHA] o pacote nao foi encontrado: " + arquivoApk);
            throw new ErroDeUso();
        }
        byte[] brutoApk = Files.readAllBytes(arquivoApk);
        if (brutoApk.length == 0) {
            System.out.println("[FALHA] o pacote esta vazio (0 bytes)");
            return 1;
        }
        String nomeCanonico = "caracore-eco-" + versionName + ".apk";
        if (!nomeCanonico.equals(arquivoApk.getFileName().toString())) {
            System.out.println("[FALHA] o arquivo lido nao tem o nome canonico do pacote ("
                    + nomeCanonico + "); o endereco do canal nao pode apontar para outro nome");
            return 1;
        }
        String sha = sha256Hex(brutoApk);
        long tamanho = brutoApk.length;
        conferirInstante(publicadoEm);
        if (minVersionCode > versionCode) {
            System.out.println("[FALHA] minVersionCode (" + minVersionCode + ") acima do versionCode ("
                    + versionCode + ") anunciado: o app recusaria o manifesto");
            return 1;
        }
        String apkUrl = "https://github.com/chmulato/caracore-eco/releases/download/"
                + tag + "/" + nomeCanonico;

        System.out.println("[1/4] medindo o pacote");
        System.out.println("  apk            = " + arquivoApk.getFileName());
        System.out.println("  tamanho apk    = " + tamanho + " B");
        System.out.println("  sha256 apk     = " + sha);
        System.out.println("  versionCode    = " + versionCode + " / versionName " + versionName);
        System.out.println("  minVersionCode = " + minVersionCode);
        System.out.println("  publishedAt    = " + publicadoEm);
        System.out.println("  apkUrl         = " + apkUrl);

        System.out.println("[2/4] montando o payload canonico");
        byte[] payload = payload(apkUrl, sha, tamanho, publicadoEm, versionCode, versionName,
                minVersionCode, notas);
        System.out.println("  bytes do payload = " + payload.length);
        if (esperaPayload != null) {
            Path referencia = Paths.get(esperaPayload);
            if (!Files.isRegularFile(referencia)) {
                System.out.println("[FALHA] o arquivo de referencia do payload nao existe: " + referencia);
                throw new ErroDeUso();
            }
            byte[] esperado = Files.readAllBytes(referencia);
            if (!Arrays.equals(esperado, payload)) {
                System.out.println("[FALHA] o payload nao e identico byte a byte a " + referencia
                        + " (esperado " + esperado.length + " B, montado " + payload.length + " B)");
                return 1;
            }
            System.out.println("  [ok] identico byte a byte a " + referencia.getFileName()
                    + " (" + esperado.length + " B)");
        }

        System.out.println("[3/4] assinando com a chave do canal");
        PrivateKey privada = chavePrivada(chaveExplicita);
        byte[] desafioAssinado = assinar(privada, DESAFIO);
        if (!confereComACasa(desafioAssinado, DESAFIO)) {
            System.out.println("[FALHA] a chave fornecida nao e a chave da casa: a assinatura do");
            System.out.println("        desafio nao confere com a publica embutida em");
            System.out.println("        ChaveDoCanal.CHAVE_PUBLICA_BASE64. Um manifesto assinado com");
            System.out.println("        ela seria recusado pelo app, entao nada foi gravado.");
            return 1;
        }
        System.out.println("  [ok] a chave e a da casa (desafio conferido pela publica do app)");
        byte[] assinatura = assinar(privada, payload);
        if (assinatura.length != 64) {
            System.out.println("[FALHA] a assinatura Ed25519 saiu com " + assinatura.length
                    + " bytes, e o contrato do canal espera 64");
            return 1;
        }

        System.out.println("[4/4] montando e conferindo o envelope");
        byte[] corpo = envelope(payload, assinatura);
        if (corpo.length > TETO_DO_CORPO) {
            System.out.println("[FALHA] envelope com " + corpo.length + " bytes, acima do teto do canal ("
                    + TETO_DO_CORPO + ")");
            return 1;
        }
        ManifestoEco manifesto = VerificadorDeCanal.doApp().verificarManifesto(corpo);
        System.out.println("  [ok] o verificador do app aceitou este envelope");
        System.out.println("  produto/canal  = " + manifesto.appId() + "/" + manifesto.canal());
        System.out.println("  versao         = " + manifesto.versionCode() + " / " + manifesto.versionName());
        System.out.println("  pacote         = " + manifesto.sizeBytes() + " B, sha256 " + manifesto.sha256());
        System.out.println("  apkUrl         = " + manifesto.apkUrl());
        System.out.println("  publicado em   = " + manifesto.publicadoEmTexto()
                + ", minVersionCode " + manifesto.minVersionCode());

        Path arquivo = Paths.get(saida);
        if (arquivo.getParent() != null) {
            Files.createDirectories(arquivo.getParent());
        }
        Files.write(arquivo, corpo);
        byte[] relido = Files.readAllBytes(arquivo);
        if (!Arrays.equals(relido, corpo)) {
            System.out.println("[FALHA] o arquivo gravado em " + arquivo.toAbsolutePath()
                    + " nao volta aos bytes que o app conferiu");
            return 1;
        }
        System.out.println("[ok] latest.json gravado em " + arquivo.toAbsolutePath());
        System.out.println("  bytes do envelope = " + corpo.length + " (teto do canal = " + TETO_DO_CORPO + ")");
        System.out.println("  bytes assinados   = " + payload.length);
        System.out.println("  assinatura        = 64 bytes (Ed25519)");
        System.out.println("Proximo passo (dono): anexar este arquivo a release " + tag
                + " e conferir o caminho fixo do app.");
        return 0;
    }

    private static void uso() {
        System.out.println("uso: AssinadorDoCanal --apk <arquivo.apk> --version-code <n>");
        System.out.println("     --version-name <x.y.z> --tag <vX.Y.Z> --published-at <AAAA-MM-DDTHH:MM:SSZ>");
        System.out.println("     [--min-version-code <n>] [--notas <texto>] [--saida <arquivo>]");
        System.out.println("     [--chave <caminho-da-privada>] [--esperar-payload <arquivo-de-referencia>]");
        System.out.println("     a chave sai de --chave, de ECO_CHANNEL_KEY_PATH ou do caminho padrao do cofre");
    }

    // ------------------------------------------------------------------ payload

    /**
     * O payload na ordem de chaves e na forma compacta que o canal ja usou (a
     * mesma do latest.json da v1.0.1). A ordem nao e estetica: o app confere a
     * assinatura sobre estes bytes exatos, e duas formas diferentes do mesmo
     * conteudo sao duas assinaturas diferentes.
     */
    private static byte[] payload(String apkUrl, String sha, long tamanho, String publicadoEm,
            int versionCode, String versionName, int minVersionCode, String notas) {
        StringBuilder json = new StringBuilder();
        json.append('{');
        campoTexto(json, "appId", "eco");
        json.append(',');
        campoTexto(json, "channel", "stable");
        json.append(',');
        json.append("\"versionCode\":").append(versionCode).append(',');
        campoTexto(json, "versionName", versionName);
        json.append(',');
        campoTexto(json, "apkUrl", apkUrl);
        json.append(',');
        campoTexto(json, "sha256", sha);
        json.append(',');
        json.append("\"sizeBytes\":").append(tamanho).append(',');
        campoTexto(json, "publishedAt", publicadoEm);
        json.append(',');
        json.append("\"minVersionCode\":").append(minVersionCode);
        if (notas.length() > 0) {
            json.append(',');
            campoTexto(json, "releaseNotes", notas);
        }
        json.append('}');
        byte[] bruto = json.toString().getBytes(StandardCharsets.UTF_8);
        if (bruto.length == 0 || bruto[0] != '{') {
            throw new IllegalStateException("payload montado fora do formato de objeto JSON");
        }
        for (int i = 0; i < bruto.length; i++) {
            if (bruto[i] == '\n' || bruto[i] == '\r') {
                throw new IllegalStateException("payload com quebra de linha: o canal espera uma linha");
            }
        }
        return bruto;
    }

    private static void campoTexto(StringBuilder json, String nome, String valor) {
        json.append('"').append(nome).append("\":\"").append(fugir(valor)).append('"');
    }

    /**
     * Fuga de JSON com ensure_ascii: todo caractere fora do ASCII vira a forma de
     * escape Unicode -- uma barra, a letra u e quatro digitos hexadecimais. O motivo
     * de ser assim e o mesmo do gerador que ja produziu o payload da 1.0.6: o mesmo
     * conteudo tem de sair com os mesmos bytes, ou a assinatura de uma ronda nao vale
     * para a outra.
     */
    private static String fugir(String valor) {
        StringBuilder saida = new StringBuilder();
        for (int i = 0; i < valor.length(); i++) {
            char c = valor.charAt(i);
            if (c == '"') {
                saida.append("\\\"");
            } else if (c == '\\') {
                saida.append("\\\\");
            } else if (c == '\n') {
                saida.append("\\n");
            } else if (c == '\r') {
                saida.append("\\r");
            } else if (c == '\t') {
                saida.append("\\t");
            } else if (c < 0x20 || c >= 0x80) {
                saida.append("\\u").append(quatroDigitos(c));
            } else {
                saida.append(c);
            }
        }
        return saida.toString();
    }

    private static String quatroDigitos(char c) {
        String hex = Integer.toHexString(c);
        while (hex.length() < 4) {
            hex = "0" + hex;
        }
        return hex;
    }

    private static void conferirInstante(String texto) {
        if (texto.length() != 20 || texto.charAt(10) != 'T' || texto.charAt(19) != 'Z') {
            throw new RecusaCanal("publishedAt precisa ter o formato 2026-12-09T21:39:57Z", "publishedAt");
        }
    }

    // ------------------------------------------------------------------ envelope

    private static byte[] envelope(byte[] payload, byte[] assinatura) {
        String corpo = "{\"payload\":\"" + Base64.getEncoder().encodeToString(payload)
                + "\",\"signature\":\"" + Base64.getEncoder().encodeToString(assinatura) + "\"}";
        return corpo.getBytes(StandardCharsets.US_ASCII);
    }

    // ------------------------------------------------------------------ chave

    /**
     * Le a chave privada do caminho autorizado e devolve a chave Ed25519. O
     * conteudo do arquivo nunca aparece em mensagem: o que se imprime e o
     * caminho, a origem (argumento, variavel ou padrao) e o formato lido.
     */
    private static PrivateKey chavePrivada(String chaveExplicita) throws IOException {
        String caminho;
        String origem;
        if (chaveExplicita != null) {
            caminho = chaveExplicita;
            origem = "argumento --chave";
        } else {
            String daVariavel = System.getenv(VARIAVEL_DA_CHAVE);
            if (daVariavel != null && daVariavel.trim().length() > 0) {
                caminho = daVariavel.trim();
                origem = "variavel " + VARIAVEL_DA_CHAVE;
            } else {
                caminho = CAMINHO_PADRAO_DA_CHAVE;
                origem = "caminho padrao do cofre do dono";
            }
        }
        Path arquivo = Paths.get(caminho);
        if (!Files.isRegularFile(arquivo)) {
            System.out.println("[FALHA] chave do canal nao esta disponivel (" + origem + "): " + caminho);
            System.out.println("        nada foi assinado e nenhum latest.json foi gravado; o canal");
            System.out.println("        segue sem anuncio ate a chave existir.");
            System.out.println("        Aponte " + VARIAVEL_DA_CHAVE + " para a privada do canal ou");
            System.out.println("        restaure o arquivo no caminho padrao do cofre do dono.");
            throw new ErroDeUso();
        }
        byte[] conteudo = Files.readAllBytes(arquivo);
        byte[] semente = sementeDaChave(conteudo);
        try {
            return KeyFactory.getInstance(ChaveDoCanal.ALGORITMO)
                    .generatePrivate(new PKCS8EncodedKeySpec(enveloprar(semente)));
        } catch (GeneralSecurityException falhaNaChave) {
            // O nome da classe basta: a mensagem de um KeyFactory pode trazer
            // trecho do material da chave, e isto nao pode imprimir chave.
            System.out.println("[FALHA] a chave do canal nao virou chave Ed25519 utilizavel ("
                    + falhaNaChave.getClass().getSimpleName() + "); o conteudo dela nao e impresso");
            throw new ErroDeUso();
        }
    }

    /**
     * Tira a semente de 32 bytes do arquivo da chave. Aceita os formatos que a
     * casa encontra na pratica: PKCS#8 ("BEGIN PRIVATE KEY", o que sai de
     * openssl genpkey), SEC1 ("BEGIN EC PRIVATE KEY") e a semente crua. O formato
     * OpenSSH nao e aceito: ele traz cabecalho proprio e pode trazer senha, e ler
     * isso aqui seria abrir cofre com ferramenta de caixa de texto.
     */
    private static byte[] sementeDaChave(byte[] conteudo) throws IOException {
        String texto = new String(conteudo, StandardCharsets.US_ASCII);
        String cabecalho = null;
        for (int i = 0; i < CABECALHOS_PEM.length; i++) {
            if (texto.contains(CABECALHOS_PEM[i])) {
                cabecalho = CABECALHOS_PEM[i];
                break;
            }
        }
        if (cabecalho == null) {
            if (texto.contains(CABECALHO_OPENSSH)) {
                throw new IOException("a chave do canal esta no formato OpenSSH, que esta ferramenta nao le;"
                        + " converta com openssl pkey -in <chave> -out <saida> antes de assinar");
            }
            throw new IOException("a chave do canal nao e um PEM de chave privada (sem linha BEGIN de chave)");
        }
        int inicio = texto.indexOf(cabecalho) + cabecalho.length();
        int fim = texto.indexOf("-----END", inicio);
        if (fim < 0) {
            throw new IOException("o PEM da chave do canal nao tem a linha END correspondente");
        }
        String base64 = texto.substring(inicio, fim).replaceAll("\\s", "");
        byte[] der;
        try {
            der = Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException naoEBase64) {
            throw new IOException("o corpo do PEM da chave do canal nao e base64");
        }
        if (der.length == 32) {
            return der;
        }
        if (der.length == 48 && comecaCom(der, ENVOLUCRIO_PKCS8)) {
            return fatia(der, 16, 32);
        }
        int oid = procura(der, OID_ED25519);
        if (oid >= 0 && der.length == oid + 9 + 32 && der[oid + 5] == 0x04 && der[oid + 6] == 0x22
                && der[oid + 7] == 0x04 && der[oid + 8] == 0x20) {
            return fatia(der, oid + 9, 32);
        }
        throw new IOException("a chave do canal nao esta num formato que esta ferramenta le"
                + " (espera PEM PKCS#8 de 48 bytes, PEM SEC1 ou 32 bytes crus)");
    }

    /** Coloca a semente de volta no envelope PKCS#8 que o KeyFactory entende. */
    private static byte[] enveloprar(byte[] semente) {
        byte[] der = new byte[ENVOLUCRIO_PKCS8.length + semente.length];
        System.arraycopy(ENVOLUCRIO_PKCS8, 0, der, 0, ENVOLUCRIO_PKCS8.length);
        System.arraycopy(semente, 0, der, ENVOLUCRIO_PKCS8.length, semente.length);
        return der;
    }

    // ------------------------------------------------------------------ cifragem

    private static byte[] assinar(PrivateKey privada, byte[] mensagem) {
        try {
            Signature assinatura = Signature.getInstance(ChaveDoCanal.ALGORITMO);
            assinatura.initSign(privada);
            assinatura.update(mensagem);
            return assinatura.sign();
        } catch (GeneralSecurityException falha) {
            System.out.println("[FALHA] nao deu para assinar (" + falha.getClass().getSimpleName()
                    + "); confira se o JDK desta maquina fala Ed25519 (15 ou mais novo)");
            throw new RecusaCanal("assinatura do canal falhou", "signature");
        }
    }

    private static boolean confereComACasa(byte[] assinatura, byte[] mensagem) {
        try {
            Signature verificacao = Signature.getInstance(ChaveDoCanal.ALGORITMO);
            verificacao.initVerify(ChaveDoCanal.chavePublicaDoApp());
            verificacao.update(mensagem);
            return verificacao.verify(assinatura);
        } catch (GeneralSecurityException | RecusaCanal naoDeu) {
            return false;
        }
    }

    private static String sha256Hex(byte[] bruto) {
        try {
            byte[] digesto = MessageDigest.getInstance("SHA-256").digest(bruto);
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < digesto.length; i++) {
                hex.append(quatroDigitosHex(digesto[i]));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException impossivel) {
            throw new IllegalStateException("SHA-256 indisponivel nesta JVM", impossivel);
        }
    }

    private static String quatroDigitosHex(byte b) {
        String hex = Integer.toHexString(b & 0xff);
        return hex.length() < 2 ? "0" + hex : hex;
    }

    // ------------------------------------------------------------------ utilidades

    private static String exija(String valor, String nome) {
        if (valor == null || valor.trim().length() == 0) {
            System.out.println("[FALHA] o argumento " + nome + " precisa de valor");
            uso();
            throw new ErroDeUso();
        }
        return valor;
    }

    private static int inteiro(String valor, String nome) {
        try {
            return Integer.parseInt(valor.trim());
        } catch (NumberFormatException naoEInteiro) {
            System.out.println("[FALHA] " + nome + " precisa ser um numero inteiro (" + valor + ")");
            uso();
            throw new ErroDeUso();
        }
    }

    private static boolean comecaCom(byte[] der, byte[] prefixo) {
        if (der.length < prefixo.length) {
            return false;
        }
        for (int i = 0; i < prefixo.length; i++) {
            if (der[i] != prefixo[i]) {
                return false;
            }
        }
        return true;
    }

    private static int procura(byte[] der, byte[] agulha) {
        for (int i = 0; i <= der.length - agulha.length; i++) {
            int j = 0;
            for (; j < agulha.length; j++) {
                if (der[i + j] != agulha[j]) {
                    break;
                }
            }
            if (j == agulha.length) {
                return i;
            }
        }
        return -1;
    }

    private static byte[] fatia(byte[] der, int desde, int quantidade) {
        return Arrays.copyOfRange(der, desde, desde + quantidade);
    }

    /** Erro de uso: a ferramenta para e volta com codigo 2, sem ter gravado nada. */
    private static final class ErroDeUso extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}