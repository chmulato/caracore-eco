// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

/**
 * A porta da rua: onde o pacote oficial da Cara Core mora na loja.
 *
 * Esta classe existe porque o mesmo arquivo e oferecido por duas portas. A loja
 * (`download.caracore.com.br`, com a pagina do produto em `docs/index.html` e o
 * contrato de `dist/`) mostra o nome, o tamanho, a soma e a impressao digital.
 * O gateway (`api.caracore.com.br/releases/eco/latest.json`; desde 05/12/2026 o
 * ativo `latest.json` da release, ver `PlanejadorDeCanal.enderecoDoManifesto`)
 * assina a promessa de que aquele arquivo e a versao nova. Se as duas portas
 * escreverem o endereco cada uma do seu jeito, a diferenca aparece na frente do
 * cliente, num aparelho que baixou uma coisa e conferiu outra. Entao o endereco
 * mora aqui, uma vez.
 *
 * O que isto **nao** e: uma lista de hosts permitidos (isso e `ManifestoEco`),
 * nem um cliente de rede (nada aqui abre soquete), nem a donade do nome do
 * arquivo no celular (a pasta privada e do `ConferenciaDePacote`).
 *
 * A regra que da dentes a esta classe e a `ancorarNaLoja`: se o anuncio assinado
 * diz que o pacote esta na loja da casa, ele tem de dizer o nome canonico
 * (`caracore-eco-<versao>.apk`) no caminho canonico (`/eco/`). Um `apkUrl` de
 * outro nome no mesmo host e recusado, porque e exatamente assim que um arquivo
 * plantado no servidor certo se passaria pelo pacote oficial -- e a assinatura
 * nao pega isso, porque o plantador assina o que quiser se a chave escapar.
 */
public final class FichaDaLoja {

    /** Host da loja da casa, de onde o Eco aceita baixar o pacote. */
    public static final String HOST_DA_LOJA = "download.caracore.com.br";

    /** Pasta da linha Eco dentro da loja. Outro produto e outra linha, outro caminho. */
    public static final String CAMINHO_DA_LOJA = "/eco/";

    /** Nome do arquivo na loja: `caracore-eco-1.1.0.apk`. */
    public static final String PREFIXO_DO_PACOTE = "caracore-eco-";

    /** Sufixo do pacote Android. Nada mais na loja e instalavel. */
    public static final String SUFIXO_DO_PACOTE = ".apk";

    /** Arquivo que publica a soma SHA-256 dos baixaveis, na mesma pasta do pacote. */
    public static final String ARQUIVO_DE_SOMAS = "SHA256SUMS.txt";

    /** Arquivo que publica a impressao digital do certificado que assina o pacote. */
    public static final String ARQUIVO_DE_CERTIFICADO = "CERT-FINGERPRINT.txt";

    /** Limite do nome de versao escrito no arquivo: 40 caracteres, e sobra folga. */
    static final int MAXIMO_VERSION_NAME = 40;

    private static final String BASE_DA_LOJA = "https://" + HOST_DA_LOJA + CAMINHO_DA_LOJA;

    private FichaDaLoja() {
    }

    /**
     * O nome canonico do pacote para a versao anunciada. Recusa nome de versao
     * que nao pode virar arquivo: vazio, com barra, com `..`, com espaco ou com
     * caractere de controle. O campo na recusa e `versionName`, porque e ele que
     * esta errado -- nao o endereco, que ainda nem foi montado.
     */
    public static String nomeDoPacote(String versionName) {
        if (versionName == null || versionName.length() == 0) {
            throw new RecusaCanal("versionName vazio nao gera nome de pacote", "versionName");
        }
        if (versionName.length() > MAXIMO_VERSION_NAME) {
            throw new RecusaCanal("versionName grande demais para virar nome de arquivo ("
                    + versionName.length() + " caracteres, limite " + MAXIMO_VERSION_NAME + ")",
                    "versionName");
        }
        for (int i = 0; i < versionName.length(); i++) {
            char c = versionName.charAt(i);
            if (c <= 0x20 || c == '/' || c == '\\' || c == ':' || c == '*' || c == '?'
                    || c == '<' || c == '>' || c == '|') {
                throw new RecusaCanal("versionName com caractere que nao pode virar nome de arquivo",
                        "versionName");
            }
        }
        if (versionName.indexOf("..") >= 0) {
            throw new RecusaCanal("versionName com salto de pasta nao gera nome de pacote",
                    "versionName");
        }
        return PREFIXO_DO_PACOTE + versionName + SUFIXO_DO_PACOTE;
    }

    /** O endereco canonico do pacote na loja, para a versao anunciada. */
    public static String urlOficial(String versionName) {
        return BASE_DA_LOJA + nomeDoPacote(versionName);
    }

    /** Verdadeiro quando o host do anuncio e a loja da casa. */
    public static boolean ehHostDaLoja(String host) {
        return HOST_DA_LOJA.equals(host);
    }

    /**
     * A ancora loja <-> gateway. Host de fora da loja passa como esta (o
     * `ManifestoEco` ja decidiu que ele e da casa). Host da loja so passa com o
     * endereco canonico: caminho da linha Eco e o nome do arquivo desta versao.
     * A recusa diz o esperado, porque quem publica precisa saber o que corrigir
     * no gateway, e nao o que o aparelho acha.
     */
    public static String ancorarNaLoja(String host, String apkUrl, String versionName) {
        if (!ehHostDaLoja(host)) {
            return apkUrl;
        }
        String esperado = urlOficial(versionName);
        if (!esperado.equals(apkUrl)) {
            throw new RecusaCanal("o pacote anunciado na loja da casa nao e o arquivo canonico da versao; "
                    + "esperado " + esperado, "apkUrl");
        }
        return apkUrl;
    }
}
