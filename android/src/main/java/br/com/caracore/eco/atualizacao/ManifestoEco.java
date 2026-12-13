// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * O manifesto de atualizacao do Eco: o que o canal promete, campo por campo.
 *
 * Este objeto so existe se todos os campos obrigatorios vieram certos e se a
 * assinatura bateu (quem confere a assinatura e o {@link VerificadorDeCanal}).
 * Nao existe construtor "meio preenchido": um manifesto pela metade nao pode
 * virar numero de tela, e e assim que a casa evita o classico "apareceu 0.0".
 *
 * Formato assinado (docs/01, secoes 2 e 3):
 * <pre>
 * {
 *   "appId": "eco",
 *   "channel": "stable",
 *   "versionCode": 1,
 *   "versionName": "1.0.0",
 *   "apkUrl": "https://download.caracore.com.br/eco/caracore-eco-1.0.0.apk",
 *   "sha256": "64 caracteres hexadecimais minusculos",
 *   "sizeBytes": 2048576,
 *   "publishedAt": "2026-12-01T14:00:00Z",
 *   "minVersionCode": 1,
 *   "releaseNotes": "opcional"
 * }
 * </pre>
 *
 * Regras que viraram codigo, com o motivo de cada uma:
 * - {@code apkUrl} e https, sem "?" e sem "#", e o host esta na lista da casa.
 *   A URL e o unico caminho para um binario: um query string seria o veiculo
 *   perfeito para um identificador do aparelho viajar sem ninguem querer, e um
 *   fragmento nao deveria existir em endereco de arquivo;
 * - {@code sha256} sao 64 digitos hexadecimais minusculos, nem mais nem menos.
 *   Hex maiusculo ou sem tamanho exato e sinal de arquivo adulterado ou de
 *   copia mal-colada, entao recusa em vez de "normaliza";
 * - {@code minVersionCode} nunca e maior que {@code versionCode}: um manifesto
 *   que exige mais do que ele mesmo anuncia nao pode ser atendido por ninguem,
 *   e essa situacao existe no mundo (relancio com campo trocado);
 * - {@code publishedAt} exige o "Z" de Greenwich. Sem isso, o mesmo instante
 *   viraria dia diferente conforme o relogio do servidor ou do aparelho;
 * - campos que faltam e campos de outro produto recusam com o nome do campo,
 *   porque "manifesto invalido" sem dizer onde nao se conserta.
 */
public final class ManifestoEco {

    /** O que este aplicativo aceita como "ele e sobre mim". */
    public static final String APP_ID = "eco";

    /** Canal unico nesta etapa: ainda nao ha beta nem testador interno. */
    public static final String CANAL = "stable";

    /**
     * Unicos hosts de onde o Eco aceita baixar pacote. Ampliar e decisao
     * documentada (docs/01 secao 8, D-3). O primeiro deles e a loja da casa, e
     * ele nao e escrito aqui: quem define o endereco da loja e `FichaDaLoja`,
     * para que o gateway, a pagina do produto e este codigo nao possam prometer
     * tres arquivos diferentes.
     */
    private static final String[] HOSTS_DO_PACOTE = {
            FichaDaLoja.HOST_DA_LOJA,
            "api.caracore.com.br",
            "github.com",
            "objects.githubusercontent.com"
    };

    private static final String HEX = "0123456789abcdef";
    private static final int DIGITOS_SHA256 = 64;

    private final String appId;
    private final String canal;
    private final int versionCode;
    private final String versionName;
    private final String apkUrl;
    private final String sha256;
    private final long sizeBytes;
    private final String publicadoEmTexto;
    private final long publicadoEmMs;
    private final int minVersionCode;
    private final String releaseNotes;

    private ManifestoEco(Map<String, Object> campos) {
        this.appId = texto(campos, "appId", true);
        this.canal = texto(campos, "channel", true);
        this.versionCode = inteiro(campos, "versionCode");
        this.versionName = texto(campos, "versionName", true);
        this.apkUrl = urlDoPacote(campos, this.versionName);
        this.sha256 = hashDoPacote(campos);
        this.sizeBytes = tamanhoDoPacote(campos);
        this.publicadoEmTexto = texto(campos, "publishedAt", true);
        this.publicadoEmMs = instanteUtc(publicadoEmTexto);
        this.minVersionCode = inteiro(campos, "minVersionCode");
        String notas = textoOpcional(campos, "releaseNotes");
        this.releaseNotes = notas;
        conferirProduto();
        conferirCoerencia();
    }

    /**
     * Le o payload assinado, em bytes crus. Aqui os bytes vem da assinatura
     * conferida: regravar o JSON antes de assinar de novo produziria outro
     * documento, e foi para nao cair nessa que o canal devolve o payload em
     * base64 e o verificador confere exatamente esses bytes.
     */
    public static ManifestoEco dePayloadAssinado(byte[] payload) {
        Object raiz;
        try {
            raiz = LeitorJson.ler(new String(payload, StandardCharsets.UTF_8));
        } catch (RecusaCanal e) {
            throw new RecusaCanal("payload do manifesto ilegivel: " + e.getMessage(), e.campo());
        }
        if (!(raiz instanceof Map)) {
            throw new RecusaCanal("payload do manifesto nao e um objeto JSON");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> campos = (Map<String, Object>) raiz;
        return new ManifestoEco(campos);
    }

    // ------------------------------------------------------------------ regras

    private void conferirProduto() {
        if (!APP_ID.equals(appId)) {
            throw new RecusaCanal("o manifesto e de outro produto, nao do Eco", "appId");
        }
        if (!CANAL.equals(canal)) {
            throw new RecusaCanal("o manifesto e de outro canal", "channel");
        }
    }

    /**
     * Coerencia entre campos: cada um pode estar sozinho dentro da regra e o
     * conjunto ser absurdo. E esse o tipo de manifesto que um reescalonamento
     * de release publica sem querer, e o app que so olha campo por campo instala
     * um pacote que nao existe ou exige uma versao que ele nunca tera.
     */
    private void conferirCoerencia() {
        if (minVersionCode > versionCode) {
            throw new RecusaCanal("o manifesto exige uma versao mais nova do que a que ele anuncia",
                    "minVersionCode");
        }
    }

    /** true quando o manifesto traz mais do que o aparelho ja tem. */
    public boolean eMaisNovaQue(int versionCodeLocal) {
        return versionCode > versionCodeLocal;
    }

    /**
     * A mesma novidade, agora falada com a leitura do aparelho em vez de um
     * numero solto. A comparacao acontece no espaco do {@code long}: o codigo
     * instalado de 64 bits nao se esmaga para caber no {@code int} do manifesto,
     * porque esmagado ele viraria um numero menor e a faixa mentiria.
     *
     * Sem leitura ({@link VersaoDoApp#NADA}) a resposta e {@code false}. Um zero
     * que significa "nao consegui ler" nao e uma versao antiga: trata-lo como tal
     * ofereceria atualizacao justamente quando o aparelho nao sabe o que tem.
     */
    public boolean eMaisNovaQue(VersaoDoApp instalada) {
        return instalada != null && instalada.estaPresente() && instalada.codigo() < versionCode;
    }

    /**
     * O bloqueio de downgrade: abaixo de {@code minVersionCode} o aparelho nao
     * deve continuar na versao antiga. Note que isto nunca e "instalo sozinho":
     * quem decide o instalar e o dono do aparelho, na tela.
     */
    public boolean estaAbaixoDoMinimo(int versionCodeLocal) {
        return versionCodeLocal < minVersionCode;
    }

    /** O mesmo bloqueio, com a leitura instalada por objeto: sem leitura, nenhum alarme. */
    public boolean estaAbaixoDoMinimo(VersaoDoApp instalada) {
        return instalada != null && instalada.estaPresente() && instalada.codigo() < minVersionCode;
    }

    /** Mesma versao anunciada: nada a fazer, e a tela diz isso em vez de sumir. */
    public boolean eAVersaoQueJaExiste(int versionCodeLocal) {
        return versionCode == versionCodeLocal;
    }

    /**
     * O anuncio traz menos do que este aparelho ja tem. E o espelho de
     * {@link #eMaisNovaQue(VersaoDoApp)} e existe por uma razao de verdade na
     * tela, nao de decide: as duas portas de {@code ClienteDeCanal} chegam ao
     * mesmo estado ({@code JA_ATUALIZADO}) quando nao ha novidade, e sem esta
     * conta a linha de suporte afirmaria "a versao que ja esta aqui" tambem para
     * um canal que anunciou uma versao mais antiga.
     *
     * Sem leitura ({@link VersaoDoApp#NADA}) a resposta e {@code false}, pela
     * mesma regra da comparacao de novidade: um zero que significa "nao consegui
     * ler" nao pode fundamentar nenhuma frase sobre o que esta instalado.
     */
    public boolean anunciaVersaoMaisAntigaQue(VersaoDoApp instalada) {
        return instalada != null && instalada.estaPresente() && instalada.codigo() > versionCode;
    }

    // ------------------------------------------------------------------ getters

    public String appId() {
        return appId;
    }

    public String canal() {
        return canal;
    }

    public int versionCode() {
        return versionCode;
    }

    public String versionName() {
        return versionName;
    }

    public String apkUrl() {
        return apkUrl;
    }

    public String sha256() {
        return sha256;
    }

    public long sizeBytes() {
        return sizeBytes;
    }

    /** Instante do anuncio, em milissegundos desde 1970 (GMT). */
    public long publicadoEmMs() {
        return publicadoEmMs;
    }

    /** O texto que veio no manifesto, para a tela mostrar o que foi assinado. */
    public String publicadoEmTexto() {
        return publicadoEmTexto;
    }

    public int minVersionCode() {
        return minVersionCode;
    }

    public String releaseNotes() {
        return releaseNotes;
    }

    /**
     * So o que a tela pode mostrar: versao e quando foi publicado. O hash e o
     * endereco do binario ficam de proposito fora daqui -- nao por segredo (os
     * dois sao publicos), mas porque um numero de 64 digitos na tela do lojista
     * e ruido, e quem confere baixa os arquivos do canal.
     */
    public String paraExibir() {
        return "CaraCore Eco " + versionName + ", anunciado em " + publicadoEmTexto;
    }

    @Override
    public String toString() {
        return "ManifestoEco{" + versionCode + "/" + versionName + " min=" + minVersionCode + "}";
    }

    // ------------------------------------------------------------------ campos

    private static String texto(Map<String, Object> campos, String nome, boolean obrigatorio) {
        Object valor = campos.get(nome);
        if (valor == null) {
            if (obrigatorio) {
                throw new RecusaCanal("campo obrigatorio ausente no manifesto", nome);
            }
            return "";
        }
        if (!(valor instanceof String)) {
            throw new RecusaCanal("campo do manifesto nao e texto", nome);
        }
        String s = ((String) valor).trim();
        if (obrigatorio && s.length() == 0) {
            throw new RecusaCanal("campo obrigatorio vazio no manifesto", nome);
        }
        return s;
    }

    private static String textoOpcional(Map<String, Object> campos, String nome) {
        Object valor = campos.get(nome);
        if (valor == null) {
            return "";
        }
        if (!(valor instanceof String)) {
            throw new RecusaCanal("campo opcional do manifesto nao e texto", nome);
        }
        return (String) valor;
    }

    private static int inteiro(Map<String, Object> campos, String nome) {
        Object valor = campos.get(nome);
        if (valor == null) {
            throw new RecusaCanal("campo obrigatorio ausente no manifesto", nome);
        }
        if (!(valor instanceof LeitorJson.Numero)) {
            throw new RecusaCanal("campo do manifesto nao e numero inteiro", nome);
        }
        int n;
        try {
            n = ((LeitorJson.Numero) valor).comoCodigo();
        } catch (RecusaCanal e) {
            // o leitor sabe o formato do numero, mas quem tem de aparecer na
            // tela e o campo: "versionCode" e nao "2.5".
            throw new RecusaCanal("campo do manifesto com numero que o Eco nao guarda ("
                    + e.getMessage() + ")", nome);
        }
        if (n <= 0) {
            throw new RecusaCanal("campo do manifesto precisa ser maior que zero", nome);
        }
        return n;
    }

    private static long tamanhoDoPacote(Map<String, Object> campos) {
        Object valor = campos.get("sizeBytes");
        if (valor == null) {
            throw new RecusaCanal("campo obrigatorio ausente no manifesto", "sizeBytes");
        }
        if (!(valor instanceof LeitorJson.Numero)) {
            throw new RecusaCanal("campo do manifesto nao e numero inteiro", "sizeBytes");
        }
        long n;
        try {
            n = ((LeitorJson.Numero) valor).comoInteiro();
        } catch (RecusaCanal e) {
            throw new RecusaCanal("campo do manifesto com numero que o Eco nao guarda ("
                    + e.getMessage() + ")", "sizeBytes");
        }
        if (n <= 0L) {
            throw new RecusaCanal("tamanho do pacote precisa ser maior que zero", "sizeBytes");
        }
        return n;
    }

    private static String hashDoPacote(Map<String, Object> campos) {
        String valor = texto(campos, "sha256", true);
        if (valor.length() != DIGITOS_SHA256) {
            throw new RecusaCanal("sha256 precisa ter exatamente 64 caracteres", "sha256");
        }
        for (int i = 0; i < valor.length(); i++) {
            if (HEX.indexOf(valor.charAt(i)) < 0) {
                throw new RecusaCanal("sha256 com caractere que nao e hexadecimal minusculo", "sha256");
            }
        }
        return valor;
    }

    /**
     * A URL do binario, com as quatro guardas: http nao serve, "?" e "#" nao
     * servem, host fora da lista da casa nao serve e -- se o host e a loja da
     * casa -- o arquivo tem de ser o canonico daquela versao. A excecao diz qual
     * delas falhou, porque o sintoma de cada uma e um diferente na tela.
     */
    private static String urlDoPacote(Map<String, Object> campos, String versionName) {
        String valor = texto(campos, "apkUrl", true);
        if (valor.indexOf('?') >= 0 || valor.indexOf('#') >= 0) {
            throw new RecusaCanal("o endereco do pacote nao pode trazer consulta nem fragmento", "apkUrl");
        }
        URI uri;
        try {
            uri = new URI(valor);
        } catch (URISyntaxException e) {
            throw new RecusaCanal("o endereco do pacote nao e uma URL valida", "apkUrl");
        }
        String esquema = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"https".equals(esquema)) {
            throw new RecusaCanal("o pacote so pode vir por endereco cifrado (https)", "apkUrl");
        }
        if (uri.getHost() == null || uri.getUserInfo() != null) {
            throw new RecusaCanal("o endereco do pacote esta incompleto", "apkUrl");
        }
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        for (int i = 0; i < HOSTS_DO_PACOTE.length; i++) {
            if (host.equals(HOSTS_DO_PACOTE[i])) {
                return FichaDaLoja.ancorarNaLoja(host, valor, versionName);
            }
        }
        throw new RecusaCanal("o pacote viria de um endereco que nao e da casa", "apkUrl");
    }

    /**
     * "2026-12-01T14:00:00Z" em milissegundos. O Z e exigido no texto antes de
     * parsear: sem ele, o mesmo manifesto lido em Sao Paulo e em Greenwich
     * daria duas horas diferentes para a mesma promessa, e a cadencia do canal
     * passaria a depender do relogio do celular.
     */
    private static long instanteUtc(String texto) {
        if (texto.length() != 20 || texto.charAt(19) != 'Z' || texto.charAt(10) != 'T') {
            throw new RecusaCanal("publishedAt precisa ter o formato 2026-12-01T14:00:00Z", "publishedAt");
        }
        SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT);
        formato.setTimeZone(TimeZone.getTimeZone("UTC"));
        formato.setLenient(false);
        try {
            Date d = formato.parse(texto);
            return d.getTime();
        } catch (ParseException e) {
            throw new RecusaCanal("publishedAt nao e um instante valido", "publishedAt");
        }
    }
}
