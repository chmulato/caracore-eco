// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

/**
 * A ordem de instalacao, escrita em linguagem de texto, antes de virar Intent.
 *
 * Por que esta classe existe separada do Android: a decisao de seguranca que
 * ela contem -- "so um pacote que passou na conferencia pode virar pedido de
 * instalacao, e o pedido so pode sair pelo provedor de arquivos do proprio
 * app" -- precisa ser testada na bancada, num JVM de bancada, sem emulador. Se a
 * decisao morasse dentro do codigo que importa `android.content.Intent`, ela
 * so seria conferida no aparelho, e a onda inteira estaria dependendo de algo
 * que ainda nao existe. O que fica do lado do celular (em
 * `br.com.caracore.eco.aparelho.IntentDeInstalacao`) e a traducao mecanica dos
 * nomes desta classe para as constantes da plataforma.
 *
 * A regra dura desta classe e o tipo do argumento: construir uma ordem de
 * instalacao exige um {@link PacoteValidado}, e esse objeto so nasce dentro de
 * {@link ConferenciaDePacote}, no unico caminho em que a soma conferiu. Nao ha
 * construtor publico, nem parametro booleano do tipo "ja conferiu" que alguem
 * possa acender por engano. Quem tenta pular a etapa nao erra em tempo de
 * execucao: erra na compilacao.
 *
 * Os dois detalhes que a casa nao pode esquecer:
 *
 * - o endereco precisa ser `content://`. Desde o Android 7 um `file://`
 *   entregue a outro aplicativo e barrado pelo proprio sistema
 *   (FileUriExposure), e a tentativa ainda mostra a tela de erro para o
 *   usuario. Por isso o `file://` aparece aqui como recusa nomeada, nao como
 *   opcao;
 * - a autoridade tem de ser a do FileProvider do Eco. Uma autoridade de outro
 *   app significa que o pedido nao saiu daqui, e instalar algo que este processo
 *   nao montou e justamente o que a cadeia de verificacao existe para impedir.
 */
public final class OrdemDeInstalacao {

    /** Acao que o Android abre na tela do instalador nativo. */
    public static final String ACAO_INSTALAR = "android.intent.action.VIEW";

    /** Tipo MIME do pacote de instalacao. */
    public static final String TIPO_PACOTE = "application/vnd.android.package-archive";

    /** Nome da concessao temporaria de leitura, para o instalador ver o arquivo. */
    public static final String CONCESSAO_DE_LEITURA = "FLAG_GRANT_READ_URI_PERMISSION";

    /** Nome da flag que permite abrir o instalador a partir de um servico em segundo plano. */
    public static final String NOVA_TAREFA = "FLAG_ACTIVITY_NEW_TASK";

    /** Autoridade do provedor de arquivos do Eco (mesma string do XML e do Gradle). */
    public static final String AUTORIDADE_DO_PROVEDOR = "br.com.caracore.eco.fileprovider";

    private final String uri;
    private final String versaoAnunciada;

    /**
     * Monta a ordem a partir do pacote ja validado e do endereco `content://`
     * que o provedor do app devolveu para esse arquivo.
     */
    public OrdemDeInstalacao(String uri, PacoteValidado pacote) {
        if (pacote == null) {
            throw new RecusaCanal("a ordem de instalacao precisa de um pacote validado", "pacote");
        }
        if (uri == null || uri.length() == 0) {
            throw new RecusaCanal("o provedor de arquivos nao devolveu um endereco", "uri");
        }
        if (uri.regionMatches(true, 0, "file:", 0, 5)) {
            throw new RecusaCanal("o endereco de um arquivo privado nao pode ser file://"
                    + "; o Android recusa entregar isso a outro app", "uri");
        }
        if (!uri.regionMatches(true, 0, "content://", 0, 10)) {
            throw new RecusaCanal("so um endereco content:// pode abrir o instalador", "uri");
        }
        String autoridade = autoridadeDo(uri);
        if (!AUTORIDADE_DO_PROVEDOR.equals(autoridade)) {
            throw new RecusaCanal("a autoridade do endereco nao e o provedor do Eco: " + autoridade,
                    "uri");
        }
        String nome = pacote.arquivo().getName();
        if (!uri.contains(nome)) {
            throw new RecusaCanal("o endereco nao aponta para o arquivo que foi conferido", "uri");
        }
        this.uri = uri;
        this.versaoAnunciada = pacote.versao();
    }

    public String acao() {
        return ACAO_INSTALAR;
    }

    public String uri() {
        return uri;
    }

    public String tipoMime() {
        return TIPO_PACOTE;
    }

    /** As duas concessoes que a camada do celular transforma em flags de Intent. */
    public String[] flagsDeConcessao() {
        return new String[] {CONCESSAO_DE_LEITURA, NOVA_TAREFA};
    }

    public String versaoParaConfirmacao() {
        return versaoAnunciada;
    }

    /**
     * Linha de confirmacao para a pessoa ler antes do toque: so a versao. Sem
     * hash, sem caminho, sem URL -- quem esta na frente da tela nao decide nada
     * com base nesses dados, e uma tela que exibe um numero de 64 digitos
     * ensina a pessoa a apertar "instalar" sem ler.
     */
    public String paraExibir() {
        return "instalar a versao " + versaoAnunciada;
    }

    /** Autoridade de um `content://...`: o trecho depois do `//` ate o proximo `/`. */
    static String autoridadeDo(String uri) {
        int inicio = uri.indexOf("//") + 2;
        int fim = uri.indexOf('/', inicio);
        if (inicio < 2 || fim < 0) {
            return uri.substring(Math.min(inicio, uri.length()));
        }
        return uri.substring(inicio, fim);
    }
}
