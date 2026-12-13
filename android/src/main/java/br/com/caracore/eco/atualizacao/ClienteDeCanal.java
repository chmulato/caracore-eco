// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * O cliente que pergunta ao gateway da casa se existe versao nova do Eco.
 *
 * Este e o unico codigo do repositorio que abre soquete. Todo o resto do pacote
 * {@code atualizacao} trabalha com bytes que ja chegaram: o {@link VerificadorDeCanal}
 * confere assinatura, o {@link ManifestoEco} le campos, o {@link PlanejadorDeCanal}
 * decide a hora, o {@link ConferenciaDePacote} soma o arquivo. Aqui entra a
 * pergunta pela rede e sai uma {@link ResultadoDaConferencia} -- nunca uma
 * excecao de transporte.
 *
 * As quatro regras que definem esta classe, e o motivo de cada uma:
 *
 * 1. **Nada do transporte vira falha do aplicativo.** Timeout, conexao recusada,
 *    DNS, queda no meio, 502 de proxy e 404 de canal nao publicado viram estado, com motivo nomeado. Loja sem internet nao pode ver erro nenhum por
 *    causa do canal, e o produto nao depende desta chamada para funcionar.
 * 2. **Prazo curto e medido.** 4 s para conectar, 6 s para ler. A thread que
 *    chama nunca e a da interface -- e Android pune rede na main thread -- mas o
 *    prazo existe para o servico em segundo plano nao ficar pendurado num
 *    endpoint que nao responde, e o numero volta em
 *    {@link ResultadoDaConferencia#tempoDeRespostaMs()} para a tela de suporte.
 * 3. **O que nao e anuncio nao entra.** O corpo e lido com teto de
 *    {@link CacheDoCanal#TETO_BYTES} e entregue cru ao verificador. Pagina de
 *    portal cativo, HTML, JSON cortado e campo recusado saem como
 *    {@link ResultadoDaConferencia.Estado#RESPOSTA_INVALIDA} com o campo nomeado.
 * 4. **A ultima resposta valida assume onde nao houve anuncio; nao assume onde
 *    houve recusa.** Sem resposta (rede) e canal nao publicado (404) sao ausencias:
 *    a tela merece saber o que a casa anunciou por ultimo. Ja um corpo que
 *    chegou e nao confere e um *evento* -- e engolir evento atras de uma memoria
 *    local seria exatamente o jeito de esconder um manifesto plantado.
 *    Quando a memoria assume, o {@code Estado} passa a ser o que a tela pode
 *    afirmar ({@code NOVIDADE} ou {@code JA_ATUALIZADO}), e a verdade do contato
 *    fica em dois lugares que a cartilha confere: {@code veioDoCache()}, para a
 *    maquina, e {@code motivo()}, que continua dizendo "o gateway respondeu 404"
 *    ou "o canal nao respondeu" antes da frase da memoria. Nao ha estado novo
 *    para inventar: haveria dois eixos onde o lojista so precisa de uma frase.
 *
 * O contrato medido no gateway em 28/11/2026 (docs/01, secao 3.1):
 * {@code GET https://api.caracore.com.br/releases/eco/latest.json} devolve hoje
 * <b>404</b> com {@code {"error":"not_found"}} -- a linha Eco ainda nao tem
 * anuncio publicado; a raiz devolve 200 com {@code {"service":"Cara Core API"}};
 * os vizinhos publicados devolvem 200, uns com envelope assinado e outros com o
 * espelho aberto apenas. O espelho aberto **nao** e lido por aqui, e a secao 3.1
 * de docs/01 diz por que isso nao e um problema: o que manda e o payload
 * assinado, e os campos abertos que o gateway espelha para pagina estatica usam
 * nomes de outros produtos ({@code version}, {@code downloadUrl}).
 *
 * Nota (05/12/2026): o endereco desta conversa mudou de dono de arquivo, nao de
 * regra. {@link PlanejadorDeCanal#enderecoDoManifesto()} passou a apontar para o
 * ativo {@code latest.json} da release no GitHub, medido em 05/12/2026 como 404
 * de 9 bytes ate que o ativo seja anexado (docs/01, secao 15.2 e 15.3). O paragrafo
 * acima fica pelo valor historico do contrato conferido na rua, e nada aqui dentro
 * depende de qual dos dois endereco esta no ar: o que abre e fecha o canal e a
 * assinatura. Nas frases de motivo abaixo, "gateway" quer dizer "o canal do outro
 * lado do soquete", seja ele o gateway da casa ou o servidor de release.
 *
 * O que este arquivo **nao** faz: nao baixa o pacote (o endereco sai para a tela
 * pedir), nao instala, nao escolhe hora de ligar (isso e {@link PlanejadorDeCanal}
 * com o relogio do celular), nao inventa URL a partir de nada do aparelho, nao
 * aceita http fora de 127.0.0.1, e nao envia identificador nenhum -- o pedido
 * que sai e o mesmo que qualquer pessoa veria no navegador.
 */
public final class ClienteDeCanal {

    /** Teto de espera pela conexao. */
    public static final int PRAZO_CONEXAO_MS = 4_000;

    /** Teto de espera por cada leitura do corpo, depois de conectado. */
    public static final int PRAZO_LEITURA_MS = 6_000;

    /**
     * O User-Agent enviado. String fixa, sem numero da casa, sem modelo do
     * aparelho, sem versao do app: o gateway serve um arquivo estatico e nao
     * precisa de nada disso, e cada campo que sai aqui e um campo que alguem
     * pode somar para reconhecer a loja. O valor e conferido na cartilha
     * olhando o pedido que chegou de verdade ao servidor.
     */
    public static final String PEDIDO_USER_AGENT = "CaraCore Eco";

    /** Cabecalho Aceito, fixo, sem parametros. */
    private static final String PEDIDO_ACEITO = "application/json";

    private final String endereco;
    private final VerificadorDeCanal verificador;
    private final CacheDoCanal cache;

    /**
     * @param endereco  URL absoluta do manifesto. Em producao vem de
     *                  {@link PlanejadorDeCanal#enderecoDoManifesto()}, que e https.
     *                  http so e aceito em endereco de volta-para-si-mesmo
     *                  (127.0.0.1, localhost, ::1), que e como a bancada e a
     *                  cartilha conferem este codigo sem sair da maquina. A
     *                  guarda de origem nao e a guarda de confianca: essa e a
     *                  assinatura, que nao depende de para onde se apontou.
     */
    public ClienteDeCanal(String endereco, VerificadorDeCanal verificador, CacheDoCanal cache) {
        if (verificador == null) {
            throw new IllegalArgumentException("o verificador do canal nao pode ser nulo");
        }
        if (cache == null) {
            throw new IllegalArgumentException("o cache do canal nao pode ser nulo");
        }
        if (!enderecoPermitida(endereco)) {
            throw new RecusaCanal("o endereco do manifesto nao e permitido: cifrado (https), ou"
                    + " volta-para-si-mesmo em http para a bancada; sem consulta, sem fragmento,"
                    + " sem usuario na URL");
        }
        this.endereco = endereco;
        this.verificador = verificador;
        this.cache = cache;
    }

    /**
     * O cliente do aplicativo: endereco fixo da casa, chave embutida no pacote e
     * cache na pasta privada. Montar isto nao abre soquete nenhum: o contato so
     * acontece em {@link #perguntar}, e a partir da batida do relogio do turno.
     * Se a linha da chave estiver vazia ou colada de um jeito que nao da para
     * conferir, isto recusa com nome **antes** de abrir soquete -- nao ha motivo
     * para gastar dados da loja numa conversa que nao tem com quem falar. Desde
     * 05/12/2026 a arvore da casa carrega a publica oficial, entao o caminho
     * normal e nascer; o da recusa continua de pe e e conferido na bancada com a
     * variante {@code vazia} de ferramentas/chave/.
     */
    public static ClienteDeCanal doApp(File pastaPrivada) {
        return new ClienteDeCanal(PlanejadorDeCanal.enderecoDoManifesto(), VerificadorDeCanal.doApp(),
                new CacheDoCanal(pastaPrivada));
    }

    /** O mesmo endereco que a tela mostra em "onde o app procura novidade". */
    public String endereco() {
        return endereco;
    }

    /** Linha da tela de suporte, sem segredo e sem chave. */
    public String paraExibir() {
        return "canal: " + endereco + " | " + cache.paraExibir() + " | prazos " + PRAZO_CONEXAO_MS + "/"
                + PRAZO_LEITURA_MS + " ms";
    }

    /**
     * Pergunta ao canal e responde com valor, nunca com excecao de transporte.
     *
     * @param versionCodeLocal o {@code versionCode} do APK instalado, para o
     *                         estado dizer se ha novidade ou se ja esta igual.
     */
    public ResultadoDaConferencia conferir(int versionCodeLocal) {
        return conferir(new Leitura(versionCodeLocal));
    }

    /**
     * A mesma pergunta, com a leitura do aparelho em vez de um numero solto.
     *
     * Esta e a porta de quem chama do celular, porque o {@code versionCode}
     * instalado e um {@code long} a partir do API 28 e esmagado para caber em
     * {@code int} viraria um numero menor -- e a faixa ofereceria de novo um
     * pacote que ja esta instalado. A assinatura continua sendo obrigatoria nos
     * dois caminhos: nenhuma das duas portas devolve anuncio sem o
     * {@link VerificadorDeCanal} conferir.
     *
     * Sem leitura ({@link VersaoDoApp#NADA}, ou {@code null}) o contato acontece e
     * os campos assinados valem, mas a comparacao nao: o estado sai como
     * {@link ResultadoDaConferencia.Estado#JA_ATUALIZADO} e o
     * {@code motivo()} diz que nao houve o que comparar. Isso e deliberado e tem
     * um preco declarado: nenhum aviso aparece ({@code AvisoDeNovidade} responde
     * {@code NADA} nos dois eixos), e a frase de "ja estou na ultima versao" da
     * tela de suporte nao deve ser mostrada nesse caso -- hoje nenhuma tela mostra
     * nada alem da marca, e a decisao de dar um nome proprio a esse estado fica com
     * o dono junto da onda da faixa.
     */
    public ResultadoDaConferencia conferir(VersaoDoApp instalada) {
        return conferir(new Leitura(instalada == null ? VersaoDoApp.NADA : instalada));
    }

    private ResultadoDaConferencia conferir(Leitura local) {
        long inicio = System.currentTimeMillis();
        HttpURLConnection conexao = null;
        try {
            conexao = abrir();
            int status = conexao.getResponseCode();
            if (status == 404 || status == 410) {
                return semAnuncio(ResultadoDaConferencia.Estado.CANAL_NAO_PUBLICADO, local, inicio,
                        "o gateway respondeu " + status + descreverErroDaGateway(conexao));
            }
            if (status < 200 || status >= 300) {
                return semAnuncio(ResultadoDaConferencia.Estado.SEM_REDE, local, inicio,
                        "o gateway respondeu " + status + " sem entregar anuncio"
                                + descreverErroDaGateway(conexao));
            }
            byte[] corpo;
            try {
                corpo = lerTetado(conexao.getInputStream(), CacheDoCanal.TETO_BYTES);
            } catch (CorpoGrandeDemais e) {
                return new ResultadoDaConferencia(ResultadoDaConferencia.Estado.RESPOSTA_INVALIDA,
                        ResultadoDaConferencia.Assinatura.NAO_CONFERIDA, null, false,
                        "o corpo veio maior que o teto de " + CacheDoCanal.TETO_BYTES + " bytes"
                                + " (por volta de " + e.bytesLidos + "), entao nada foi lido",
                        decorrido(inicio));
            }
            if (corpo.length == 0) {
                return new ResultadoDaConferencia(ResultadoDaConferencia.Estado.RESPOSTA_INVALIDA,
                        ResultadoDaConferencia.Assinatura.NAO_CONFERIDA, null, false,
                        "o gateway respondeu " + status + " sem corpo nenhum", decorrido(inicio));
            }
            return classificar(corpo, local, inicio);
        } catch (IOException e) {
            return semAnuncio(ResultadoDaConferencia.Estado.SEM_REDE, local, inicio,
                    "o canal nao respondeu (" + e.getClass().getSimpleName() + ")");
        } finally {
            if (conexao != null) {
                conexao.disconnect();
            }
        }
    }

    // ------------------------------------------------------------------ interno

    /** Corpo que chegou: confere assinatura, grava cache e responde o estado. */
    private ResultadoDaConferencia classificar(byte[] corpo, Leitura local, long inicio) {
        ManifestoEco manifesto;
        try {
            manifesto = verificador.verificarManifesto(corpo);
        } catch (RecusaCanal e) {
            ResultadoDaConferencia.Assinatura assinatura = assinaturaDaRecusa(e);
            boolean problemaDeAssinatura = assinatura == ResultadoDaConferencia.Assinatura.RECUSADA;
            ResultadoDaConferencia.Estado estado = problemaDeAssinatura
                    ? ResultadoDaConferencia.Estado.ASSINATURA_RECUSADA
                    : ResultadoDaConferencia.Estado.RESPOSTA_INVALIDA;
            String motivo = problemaDeAssinatura ? e.getMessage()
                    : "o anuncio que chegou nao e aproveitavel: " + e;
            return new ResultadoDaConferencia(estado, assinatura, null, false, motivo, decorrido(inicio));
        }
        boolean novidade = local.novidade(manifesto);
        cache.gravar(corpo);
        return new ResultadoDaConferencia(
                novidade ? ResultadoDaConferencia.Estado.NOVIDADE : ResultadoDaConferencia.Estado.JA_ATUALIZADO,
                ResultadoDaConferencia.Assinatura.CONFERIDA, manifesto, false,
                novidade ? "anuncio assinado lido do gateway" : local.fraseSemNovidade(manifesto),
                decorrido(inicio));
    }

    /**
     * Em que pe a recusa aconteceu. A regra e fechada, e nao e adivinhacao:
     * so ha tres palavras possiveis, e cada uma tem de sair de um fato.
     *
     * - campo {@code signature}: a assinatura nao bate, ou a base64 que a
     *   carrega e inutilizavel. E a unica recusa atras da qual a memoria local
     *   seria perigosa, porque esconderia um manifesto plantado;
     * - campo no schema assinado ({@link #CAMPOS_DO_MANIFESTO}): o corpo virou
     *   envelope, a assinatura bateu, e o que a casa publicou esta errado.
     *   Conferir e possivel porque {@link ManifestoEco} so chega a existir
     *   depois da conferencia;
     * - qualquer outra recusa (corpo que nao e JSON, {@code payload} ausente ou
     *   ilegivel, campo vazio, chave que nao existe): nada chegou a virar
     *   anuncio conferido, entao {@link ResultadoDaConferencia.Assinatura#NAO_CONFERIDA}.
     *
     * O {@link LeitorJson} usa o campo da recusa para devolver o pedaco de
     * texto onde ele parou (um {@code <} de um portal cativo, um {@code 0x1b}
     * de um byte de controle), e nao um nome de campo. Listar os nomes do
     * schema, em vez de "qualquer campo diz que conferiu", e o que impede uma
     * pagina de login de hotel de aparecer na tela como anuncio confirado.
     */
    private static ResultadoDaConferencia.Assinatura assinaturaDaRecusa(RecusaCanal e) {
        String campo = e.campo();
        if ("signature".equals(campo)) {
            return ResultadoDaConferencia.Assinatura.RECUSADA;
        }
        for (int i = 0; i < CAMPOS_DO_MANIFESTO.length; i++) {
            if (CAMPOS_DO_MANIFESTO[i].equals(campo)) {
                return ResultadoDaConferencia.Assinatura.CONFERIDA;
            }
        }
        return ResultadoDaConferencia.Assinatura.NAO_CONFERIDA;
    }

    /**
     * O schema assinado da secao 2 de docs/01, na ordem em que ele e lido.
     * Lista e nao reflexao: se o {@link ManifestoEco} ganhar campo, esta linha
     * ganha junto, e a cartilha do cliente confere a recusa desse campo novo.
     */
    private static final String[] CAMPOS_DO_MANIFESTO = {
            "appId", "channel", "versionCode", "versionName", "apkUrl", "sha256", "sizeBytes",
            "publishedAt", "minVersionCode", "releaseNotes"
    };

    /**
     * Ausencia de anuncio: se existe uma resposta valida guardada, ela assume o
     * lugar dos campos. A memoria e re-conferida antes de virar tela: um arquivo
     * de cache trocado a mao recusa, e nao aparece como versao nova.
     */
    private ResultadoDaConferencia semAnuncio(ResultadoDaConferencia.Estado estado, Leitura local,
            long inicio, String motivo) {
        byte[] guardado = cache.ler();
        if (guardado == null) {
            return new ResultadoDaConferencia(estado, ResultadoDaConferencia.Assinatura.SEM_RESPOSTA, null,
                    false, motivo, decorrido(inicio));
        }
        ManifestoEco manifesto;
        try {
            manifesto = verificador.verificarManifesto(guardado);
        } catch (RecusaCanal e) {
            return new ResultadoDaConferencia(estado, assinaturaDaRecusa(e), null,
                    false, motivo + "; e o anuncio guardado neste aparelho tambem nao conferiu",
                    decorrido(inicio));
        }
        return new ResultadoDaConferencia(
                local.novidade(manifesto) ? ResultadoDaConferencia.Estado.NOVIDADE
                        : ResultadoDaConferencia.Estado.JA_ATUALIZADO,
                ResultadoDaConferencia.Assinatura.CONFERIDA, manifesto, true,
                motivo + "; mostrados aqui sao o ultimo anuncio conferido neste aparelho", decorrido(inicio));
    }

    /**
     * O que ja esta no aparelho, nas duas moedas em que o codigo fala: um numero
     * solto (a porta de {@code int}, que a cartilha inteira usa) ou a leitura feita
     * do pacote ({@link VersaoDoApp}, que sabe se a leitura aconteceu). A conta em
     * si mora no {@link ManifestoEco}; esta classe so escolhe qual porta dele usar,
     * para nao existir dois jeitos de responder a mesma pergunta.
     *
     * Nota (05/12/2026): o estado devolvido pelas duas portas nao mudou; o que
     * mudou foi a linha de suporte de quem nao viu novidade, que ate entao dizia
     * "a versao que ja esta aqui" tambem quando o anuncio era mais antigo do que o
     * instalado. Comparacao igual e comparacao para tras seguem dando o mesmo
     * {@link ResultadoDaConferencia.Estado}, e agora dao frases diferentes.
     */
    private static final class Leitura {

        private final int codigo;
        private final VersaoDoApp instalada;

        Leitura(int codigo) {
            this.codigo = codigo;
            this.instalada = null;
        }

        Leitura(VersaoDoApp instalada) {
            this.codigo = 0;
            this.instalada = instalada;
        }

        /** Novidade na moeda de quem perguntou, sempre a regra do manifesto. */
        boolean novidade(ManifestoEco manifesto) {
            return instalada == null ? manifesto.eMaisNovaQue(codigo) : manifesto.eMaisNovaQue(instalada);
        }

        /**
         * A frase de quem nao viu novidade, dita com o manifesto na mao para nao
         * prometer o que a conta nao mostrou. Tres casos, cada um um fato
         * diferente para quem le a tela de suporte:
         *
         * - leitura ausente: nao houve o que comparar, e dizer "esta em dia"
         *   seria o pior dos tres;
         * - anuncio mais antigo que o aparelho: o canal atras do instalado, o
         *   que nao e a mesma coisa que estar em dia;
         * - anuncio igual: a versao que ja esta aqui.
         *
         * Na porta de {@code int} a conta do "igual" vem de
         * {@link ManifestoEco#eAVersaoQueJaExiste(int)}, e o resto e o espelho:
         * sem novidade e sem igualdade, o anuncio so pode ser mais antigo.
         */
        String fraseSemNovidade(ManifestoEco manifesto) {
            if (instalada != null) {
                if (!instalada.estaPresente()) {
                    return "o anuncio conferido nao foi comparado: a versao deste aparelho nao foi lida";
                }
                return manifesto.anunciaVersaoMaisAntigaQue(instalada)
                        ? "o gateway anuncia uma versao mais antiga do que a que esta instalada"
                        : "o gateway anuncia a versao que ja esta aqui";
            }
            return manifesto.eAVersaoQueJaExiste(codigo)
                    ? "o gateway anuncia a versao que ja esta aqui"
                    : "o gateway anuncia uma versao mais antiga do que a que esta instalada";
        }
    }

    private HttpURLConnection abrir() throws IOException {
        HttpURLConnection conexao = (HttpURLConnection) new URL(endereco).openConnection();
        conexao.setRequestMethod("GET");
        conexao.setConnectTimeout(PRAZO_CONEXAO_MS);
        conexao.setReadTimeout(PRAZO_LEITURA_MS);
        conexao.setUseCaches(false);
        conexao.setRequestProperty("User-Agent", PEDIDO_USER_AGENT);
        conexao.setRequestProperty("Accept", PEDIDO_ACEITO);
        return conexao;
    }

    /** Le no maximo {@code teto + 1} bytes e diz quando estourou, sem guardar o excesso. */
    private static byte[] lerTetado(InputStream entrada, int teto) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream(4096);
        byte[] pedaco = new byte[8192];
        int total = 0;
        int lido;
        while (total <= teto && (lido = entrada.read(pedaco)) > 0) {
            buffer.write(pedaco, 0, lido);
            total += lido;
        }
        if (total > teto) {
            int restantes = 0;
            while ((lido = entrada.read(pedaco)) > 0) {
                restantes += lido;
                if (restantes > 1_048_576L) {
                    break;
                }
            }
            throw new CorpoGrandeDemais(total + restantes);
        }
        return buffer.toByteArray();
    }

    /**
     * So o suficiente para nomear a recusa: procura no corpo de erro as duas
     * palavras que o gateway desta casa devolve de fato ({@code not_found},
     * {@code no_release}) e nao ecoa nada alem delas.
     */
    private static String descreverErroDaGateway(HttpURLConnection conexao) {
        String nome = "";
        try {
            InputStream erro = conexao.getErrorStream();
            if (erro == null) {
                return "";
            }
            String corpo = new String(lerTetado(erro, 2048), StandardCharsets.UTF_8);
            if (corpo.indexOf("not_found") >= 0) {
                nome = " com not_found";
            } else if (corpo.indexOf("no_release") >= 0) {
                nome = " com no_release";
            }
        } catch (IOException e) {
            return "";
        }
        return nome;
    }

    private static long decorrido(long inicio) {
        long delta = System.currentTimeMillis() - inicio;
        return delta < 0L ? 0L : delta;
    }

    /** https sempre; http apenas em volta-para-si-mesmo; nunca consulta, fragmento ou usuario. */
    private static boolean enderecoPermitida(String endereco) {
        if (endereco == null || endereco.length() == 0) {
            return false;
        }
        URI uri;
        try {
            uri = new URI(endereco);
        } catch (URISyntaxException e) {
            return false;
        }
        if (!uri.isAbsolute() || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null) {
            return false;
        }
        String esquema = uri.getScheme().toLowerCase(java.util.Locale.ROOT);
        if ("https".equals(esquema)) {
            return true;
        }
        return "http".equals(esquema) && uri.getHost().indexOf("127.") == 0
                || "http".equals(esquema) && ("localhost".equals(uri.getHost()) || "::1".equals(uri.getHost()));
    }

    /** Sinal interno de corpo estourado: nunca sai desta classe como excecao de transporte. */
    private static final class CorpoGrandeDemais extends IOException {

        private static final long serialVersionUID = 1L;

        private final long bytesLidos;

        CorpoGrandeDemais(long bytesLidos) {
            this.bytesLidos = bytesLidos;
        }
    }
}
