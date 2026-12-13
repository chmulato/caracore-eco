// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * Conferencia local do pacote baixado: tamanho, SHA-256 e descarte imediato.
 *
 * Onde roda: dentro da pasta privada do aplicativo (cacheDir ou filesDir,
 * decididos pela camada de aparelho). A conferencia comeca pelo caminho, nao
 * pelo hash, e a regra e estreita de proposito:
 *
 * - o nome recebido nao pode conter barra nem "..": um arquivo de fora da pasta
 *   privada jamais e aberto nem apagado por aqui. Sem essa guarda, "descartar o
 *   pacote suspeito" viraria o melhor caminho para apagar o que o usuario nao
 *   pediu -- e o mesmo objeto leria a base SQLite da loja;
 * - o caminho resolvido (canonical) tem de continuar dentro da pasta privada,
 *   o que cobre link e coincidencia de nome;
 * - tamanho divergente do anunciado recusa antes de ler o arquivo inteiro:
 *   baixar ate o teto e perceber depois e desperdicar a rede do estabelecimento;
 * - a soma e comparada em bytes, com {@link MessageDigest#isEqual}, que compara
 *   em tempo constante. Comparar texto com {@code equals} nao e um erro
 *   funcional, mas e o jeito habitual de transformar uma verificacao criptografica
 *   em uma que vaza, bit a bit, quanto do chuto estava certo;
 * - falhou qualquer uma das duas, o arquivo sai da pasta imediatamente e a
 *   recusa diz qual regra falhou. Um {@link PacoteValidado} so nasce no caminho
 *   verde, entao nao existe chamada possivel para "instalar o que nao passou".
 *
 * A terceira perna da cadeia -- a impressao digital do certificado
 * (CERT-FINGERPRINT.txt) -- nao e conferida por este codigo: quem confere o
 * certificado e o proprio Android na hora de instalar por cima. Se a assinatura
 * do pacote for de outra chave, o sistema recusa e a base SQLite fica intacta
 * (docs/01, secoes 6 e 7). O que a casa garante aqui e o par arquivo e soma.
 */
public final class ConferenciaDePacote {

    private static final String HEX = "0123456789abcdef";
    private static final int BLOCO = 8192;

    private final File pastaPrivada;

    public ConferenciaDePacote(File pastaPrivada) {
        if (pastaPrivada == null) {
            throw new IllegalArgumentException("diga a pasta privada onde o pacote e conferido");
        }
        this.pastaPrivada = pastaPrivada;
    }

    /**
     * Confere o arquivo contra o que o payload assinado prometeu. Devolve a
     * prova, ou descarta e recusa.
     */
    public PacoteValidado conferirEOuDescartar(String nomeDoArquivo, ManifestoEco manifesto) {
        File arquivo = abrirDentroDaPasta(nomeDoArquivo);
        if (!arquivo.isFile()) {
            throw new RecusaCanal("o pacote anunciado nao esta na pasta privada do aplicativo",
                    nomeDoArquivo);
        }
        long tamanhoReal = arquivo.length();
        if (tamanhoReal != manifesto.sizeBytes()) {
            descartar(arquivo);
            throw new RecusaCanal("o pacote tem " + tamanhoReal + " bytes e o canal prometeu "
                    + manifesto.sizeBytes(), "sizeBytes");
        }
        byte[] obtido = somar(arquivo);
        byte[] esperado = hexParaBytes(manifesto.sha256(), "sha256");
        if (!MessageDigest.isEqual(obtido, esperado)) {
            descartar(arquivo);
            throw new RecusaCanal("a soma do pacote nao e a que o manifesto assinado anunciou;"
                    + " o arquivo foi descartado", "sha256");
        }
        return new PacoteValidado(arquivo, manifesto.sha256(), manifesto.sizeBytes(),
                manifesto.versionName());
    }

    /**
     * Confere o arquivo contra uma linha de `SHA256SUMS.txt`, o manifesto que a
     * casa publica junto do pacote. E a mesma conta que uma pessoa faz com
     * `sha256sum -c` ou `certutil`, daqui do aparelho: se a linha do arquivo de
     * somas e a promessa assinada do canal apontam para o mesmo pacote, os dois
     * caminhos tem de bater.
     */
    public boolean conferirContraLinhaDeSomas(String nomeDoArquivo, LinhaDeSoma linha) {
        if (!nomeDoArquivo.equals(linha.nome())) {
            return false;
        }
        File arquivo = abrirDentroDaPasta(nomeDoArquivo);
        if (!arquivo.isFile()) {
            return false;
        }
        return MessageDigest.isEqual(somar(arquivo),
                hexParaBytes(linha.sha256(), FichaDaLoja.ARQUIVO_DE_SOMAS));
    }

    /** A pasta que esta instancia protege: para a tela de suporte repetir onde olhou. */
    public File pasta() {
        return pastaPrivada;
    }

    // ------------------------------------------------------------------ linhas

    /** Uma linha de `SHA256SUMS.txt`: a soma de 64 digitos e o nome do arquivo. */
    public static final class LinhaDeSoma {

        private final String sha256;
        private final String nome;

        LinhaDeSoma(String sha256, String nome) {
            this.sha256 = sha256;
            this.nome = nome;
        }

        public String sha256() {
            return sha256;
        }

        public String nome() {
            return nome;
        }

        @Override
        public String toString() {
            return sha256 + "  " + nome;
        }
    }

    /**
     * Le o formato que o `sha256sum -c` do mundo le: a soma, um separador e o
     * nome. A casa escreve dois espacos (modo texto do GNU, que e o padrao); o
     * asterisco de modo binario tambem aparece no mundo e e aceito. Nome com
     * caminho e recusado: uma linha que aponta para fora da pasta nao e uma
     * soma, e um pedido.
     */
    public static LinhaDeSoma lerLinhaDeSoma(String linha) {
        if (linha == null) {
            throw new RecusaCanal("linha de soma ausente");
        }
        String s = linha.trim();
        int espaco = s.indexOf(' ');
        if (espaco < 0) {
            throw new RecusaCanal("linha de soma sem o separador do formato sha256sum", s);
        }
        String hex = s.substring(0, espaco);
        String nome = s.substring(espaco + 1).trim();
        if (nome.startsWith("*")) {
            nome = nome.substring(1).trim();
        }
        if (nome.length() == 0 || nome.indexOf('/') >= 0 || nome.indexOf('\\') >= 0) {
            throw new RecusaCanal("linha de soma com nome de arquivo que nao e um nome", nome);
        }
        hexParaBytes(hex.toLowerCase(java.util.Locale.ROOT), FichaDaLoja.ARQUIVO_DE_SOMAS);
        return new LinhaDeSoma(hex.toLowerCase(java.util.Locale.ROOT), nome);
    }

    /** As linhas de somas que batem com o nome dado (o mundo publica uma por arquivo). */
    public static List<LinhaDeSoma> lerArquivoDeSomas(String conteudo) {
        List<LinhaDeSoma> linhas = new ArrayList<LinhaDeSoma>();
        if (conteudo == null) {
            return linhas;
        }
        String[] partes = conteudo.split("\n", -1);
        for (int i = 0; i < partes.length; i++) {
            String linha = partes[i].trim();
            if (linha.length() == 0 || linha.startsWith("#")) {
                continue;
            }
            linhas.add(lerLinhaDeSoma(linha));
        }
        return linhas;
    }

    // ------------------------------------------------------------------ interno

    /** Nome limpo + caminho resolvido dentro da pasta privada, ou recusa. */
    private File abrirDentroDaPasta(String nomeDoArquivo) {
        if (nomeDoArquivo == null || nomeDoArquivo.length() == 0) {
            throw new RecusaCanal("nome de arquivo vazio");
        }
        if (nomeDoArquivo.indexOf('/') >= 0 || nomeDoArquivo.indexOf('\\') >= 0
                || nomeDoArquivo.indexOf(":\\") >= 0 || nomeDoArquivo.contains("..")) {
            throw new RecusaCanal("o nome recebido nao e um nome simples de arquivo", nomeDoArquivo);
        }
        File arquivo = new File(pastaPrivada, nomeDoArquivo);
        try {
            String raiz = pastaPrivada.getCanonicalPath();
            String resolv = arquivo.getCanonicalPath();
            if (!resolv.startsWith(raiz + File.separator)) {
                throw new RecusaCanal("o arquivo apontaria para fora da pasta privada", nomeDoArquivo);
            }
        } catch (IOException e) {
            throw new RecusaCanal("nao deu para resolver o caminho do pacote (" + e.getMessage() + ")",
                    nomeDoArquivo);
        }
        return arquivo;
    }

    private void descartar(File arquivo) {
        if (arquivo.delete()) {
            return;
        }
        // Sem exclusao, nao hoveita: quem chama recebe a recusa e nao ha objeto
        // que permita instalar. O arquivo fica para o sistema limpar, e o
        // motivo aparece na tela.
        throw new RecusaCanal("a conferencia falhou e ainda nao deu para apagar o arquivo da pasta"
                + " privada; nada sera instalado enquanto ele estiver ai");
    }

    private static byte[] somar(File arquivo) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new RecusaCanal("este android nao tem SHA-256 na caixa de seguranca", "sha256");
        }
        InputStream entrada = null;
        try {
            entrada = new FileInputStream(arquivo);
            byte[] bloco = new byte[BLOCO];
            int lidos;
            while ((lidos = entrada.read(bloco)) > 0) {
                digest.update(bloco, 0, lidos);
            }
            return digest.digest();
        } catch (IOException e) {
            throw new RecusaCanal("nao deu para ler o pacote baixado (" + e.getMessage() + ")",
                    arquivo.getName());
        } finally {
            if (entrada != null) {
                try {
                    entrada.close();
                } catch (IOException ignorada) {
                    // a soma ja saiu do arquivo; o que importa e o que foi lido
                }
            }
        }
    }

    /** Hex minusculo de 64 digitos em bytes; o unico formato que o canal aceita. */
    private static byte[] hexParaBytes(String hex, String campo) {
        if (hex == null || hex.length() != 64) {
            throw new RecusaCanal(campo + " precisa ter exatamente 64 caracteres", campo);
        }
        byte[] saida = new byte[32];
        for (int i = 0; i < 32; i++) {
            int alto = HEX.indexOf(hex.charAt(i * 2));
            int baixo = HEX.indexOf(hex.charAt(i * 2 + 1));
            if (alto < 0 || baixo < 0) {
                throw new RecusaCanal(campo + " com caractere que nao e hexadecimal minusculo", campo);
            }
            saida[i] = (byte) ((alto << 4) | baixo);
        }
        return saida;
    }

    /** Para o instrumento e para a tela de suporte: bytes em hex minusculo. */
    public static String paraHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (int i = 0; i < bytes.length; i++) {
            sb.append(HEX.charAt((bytes[i] >> 4) & 0x0F)).append(HEX.charAt(bytes[i] & 0x0F));
        }
        return sb.toString();
    }
}
