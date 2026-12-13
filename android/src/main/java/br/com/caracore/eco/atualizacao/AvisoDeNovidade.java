// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

import br.com.caracore.eco.comum.MarcaCaraCore;

/**
 * A decisao da tela: o que o lojista ve, e o que a tela pode oferecer, depois de
 * uma consulta ao canal.
 *
 * Esta classe existe para que a frase da interface nao seja escrita dentro de um
 * `TextView` daqui a dois anos. {@link ResultadoDaConferencia} diz o que aconteceu
 * na consulta; quem traduz aquilo para a pessoa que esta no caixa e daqui, e por
 * isso as tres regras que doem ficam provaveis sem aparelho:
 *
 * 1. a faixa aparece so quando ha novidade conferida. {@code SEM_REDE},
 *    {@code CANAL_NAO_PUBLICADO} e as duas recusas de corpo nunca viram aviso na
 *    tela, porque o eco funciona sem internet e um popup a cada consulta perdida
 *    ensinaria o lojista a fechar janela sem ler;
 *   a recusa, porem, nao desaparece: ela vai nomeada para a linha do painel de
 *    estados, que e o lugar de onde o suporte le, e nunca atras do silencio;
 * 2. so ha botao de acao quando ha anuncio assinado e aproveitado, e o endereco
 *    que a acao abre e exatamente o {@code apkUrl} assinado -- nao um endereco
 *    remontado a partir do nome da versao. A ancora loja x gateway ja foi paga
 *    em {@link FichaDaLoja} e em {@link ManifestoEco}, e a tela nao tem o direito
 *    de refaze-la mais fraca;
 * 3. nada aqui e modal. {@link #eModal()} devolve false por construcao, e a
 *    faixa e uma linha a mais na tela que ja existe: a leitura local e o painel
 *    seguem tocaveis com o aviso no ar.
 *
 * O SHA-256 do pacote nao e recontado aqui -- isso e da
 * {@link ConferenciaDePacote}, que soma o arquivo e descarta quando nao bate. O
 * que esta classe faz e a guarda que a tela so consegue escrever: nenhum
 * {@link PacoteValidado} vira "pode instalar" se a soma dele nao for a soma que
 * o anuncio desta vez prometeu. Sem essa comparacao, um pacote conferido contra a
 * resposta anterior seria oferecido como se fosse o novo.
 *
 * O que esta classe **nao** faz: nao abre soquete (quem fala com o gateway e o
 * {@link ClienteDeCanal}), nao baixa nem instala nada, nao decide cadencia
 * ({@link PlanejadorDeCanal}), nao marca "ja avisado" (isso e escolha de
 * persistencia da onda das telas) e nao conhece Android: nem {@code View}, nem
 * {@code Intent}, nem {@code R}. A traducao para widgets fica em
 * {@code br.com.caracore.eco.aparelho.FaixaDeAviso}, que nao decide nada.
 */
public final class AvisoDeNovidade {

    /** A marca como ela aparece na tela. Pinada pela cartilha, palavra por palavra. */
    public static final String MARCA = MarcaCaraCore.RAZAO_SOCIAL;

    /** Nome do produto na tela. O literal mora em {@code comum/MarcaCaraCore}, e aqui so se copia. */
    public static final String PRODUTO = MarcaCaraCore.PRODUTO_ECO;

    /** Rotulo unico do botao. Se a tela escrever outro, nao e mais esta acao. */
    public static final String ROTULO_DA_ACAO = "Ver na loja oficial";

    /** Cortesia com as notas do manifesto: o que passa daqui vira reticencias. */
    static final int MAXIMO_CARACTERES_DAS_NOTAS = 160;

    /** Quantos hexadecimais a tela mostra. O resto dos 64 e ruido para quem esta no caixa. */
    static final int DIGITOS_VISIVEIS_DO_SHA = 12;

    /** As tres palavras que a faixa sabe dizer. */
    public enum Tipo {
        /** Nada a anunciar: sem faixa, sem botao, sem toque interrompido. */
        NADA,
        /** Ha versao nova assinada, e o aparelho continua usando a que tem. */
        NOVIDADE,
        /** Ha versao nova assinada, e o canal informou que a versao daqui ficou velha demais. */
        NOVIDADE_ACIMA_DO_MINIMO
    }

    private final ResultadoDaConferencia resultado;
    private final Tipo tipo;

    /**
     * @param resultado        o que a consulta devolveu, viva ou vinda da memoria conferida
     * @param versionCodeLocal o {@code versionCode} do APK instalado, para o caso de minimo
     */
    public AvisoDeNovidade(ResultadoDaConferencia resultado, int versionCodeLocal) {
        if (resultado == null) {
            throw new RecusaCanal("aviso montado sem resultado da conferencia", "resultado");
        }
        this.resultado = resultado;
        this.tipo = decidir(resultado, versionCodeLocal);
    }

    /**
     * A mesma faixa, montada a partir da leitura da versao instalada.
     *
     * @param resultado o que a consulta devolveu, viva ou vinda da memoria conferida
     * @param instalada o que {@link VersaoDoApp} leu do APK; {@link VersaoDoApp#NADA} cala a faixa
     */
    public AvisoDeNovidade(ResultadoDaConferencia resultado, VersaoDoApp instalada) {
        if (resultado == null) {
            throw new RecusaCanal("aviso montado sem resultado da conferencia", "resultado");
        }
        this.resultado = resultado;
        this.tipo = decidir(resultado, instalada);
    }

    private static Tipo decidir(ResultadoDaConferencia r, int versionCodeLocal) {
        if (semFaixa(r)) {
            return Tipo.NADA;
        }
        return r.exigeAtualizacaoAcimaDoMinimo(versionCodeLocal) ? Tipo.NOVIDADE_ACIMA_DO_MINIMO : Tipo.NOVIDADE;
    }

    /**
     * Aqui a faixa se reconfere contra o que o aparelho tem agora. Um
     * {@code NOVIDADE} vindo da memoria pode ter sido conferido contra uma versao
     * mais antiga, e oferecer o pacote que ja esta instalado e o unico jeito deste
     * codigo mentir para o dono da loja. Sem leitura, os dois caminhos abaixo
     * respondem {@code false} e a faixa fica calada.
     */
    private static Tipo decidir(ResultadoDaConferencia r, VersaoDoApp instalada) {
        if (semFaixa(r) || !r.anuncioMaisNovoQue(instalada)) {
            return Tipo.NADA;
        }
        return r.exigeAtualizacaoAcimaDoMinimo(instalada) ? Tipo.NOVIDADE_ACIMA_DO_MINIMO : Tipo.NOVIDADE;
    }

    /** Os dois silencios que valem para qualquer porta: o estado da vez e a integridade do anuncio. */
    private static boolean semFaixa(ResultadoDaConferencia r) {
        return r.estado() != ResultadoDaConferencia.Estado.NOVIDADE
                || r.statusDaAssinatura() != ResultadoDaConferencia.Assinatura.CONFERIDA
                || !r.temAnuncio();
    }

    // ------------------------------------------------------------------ faixa

    public Tipo tipo() {
        return tipo;
    }

    /** Verdadeiro somente quando a faixa entra na tela. */
    public boolean mostraFaixa() {
        return tipo != Tipo.NADA;
    }

    /** False por construcao: a faixa nunca toma o toque nem fecha a leitura local. */
    public boolean eModal() {
        return false;
    }

    /** Primeira linha da faixa. Vazio quando nao ha faixa. */
    public String titulo() {
        if (!mostraFaixa()) {
            return "";
        }
        String versao = resultado.versaoMaisRecente();
        return tipo == Tipo.NOVIDADE_ACIMA_DO_MINIMO
                ? PRODUTO + " " + versao + " precisa ser instalado"
                : "Novo " + PRODUTO + " " + versao + " disponivel";
    }

    /**
     * Segunda e terceira linhas, separadas por " | ": de onde veio o numero, o
     * tamanho anunciado e o que a casa escreveu nas notas. A marca fecha a
     * faixa, para o aviso nao parecer recado de terceiros.
     */
    public String detalhe() {
        if (!mostraFaixa()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(resultado.veioDoCache()
                ? "ultimo numero conferido neste aparelho; o canal nao respondeu agora"
                : "anuncio assinado pela casa nesta consulta");
        long bytes = resultado.tamanhoAnunciadoBytes();
        if (bytes > 0) {
            sb.append(" | cerca de ").append((bytes + 1048575L) / 1048576L).append(" MB");
        }
        String notas = notasParaTela();
        if (notas.length() > 0) {
            sb.append(" | notas: ").append(notas);
        }
        return sb.toString();
    }

    /** Linha da marca, sempre com as duas palavras registradas na casa. */
    public String linhaDaMarca() {
        return MarcaCaraCore.assinatura();
    }

    /**
     * O que a faixa diz sobre integridade, para o painel "ver detalhes". Nada de
     * "verificado" aqui: quem valida o arquivo e a {@link ConferenciaDePacote}.
     */
    public String resumoDeIntegridade() {
        if (!mostraFaixa()) {
            return "";
        }
        return "SHA-256 do pacote anunciado: " + resumoDoHash(resultado.sha256Esperado())
                + " - " + resultado.avisoDeAssinatura();
    }

    // ------------------------------------------------------------------ acao

    public boolean ofereceAcao() {
        return enderecoDaAcao().length() > 0;
    }

    /** Rotulo do botao, ou vazio quando nao ha botao. */
    public String rotuloDaAcao() {
        return ofereceAcao() ? ROTULO_DA_ACAO : "";
    }

    /**
     * O endereco que o botao abre: o {@code apkUrl} assinado, copiado sem tocar.
     * Vazio em todo outro caso, inclusive nas recusas -- a tela nao oferece
     * download de um anuncio que nao conferiu.
     */
    public String enderecoDaAcao() {
        return mostraFaixa() ? resultado.enderecoOficialDeDownload() : "";
    }

    // ------------------------------------------------------------------ painel

    /**
     * A linha fixa do painel de estados, que existe em todo caso. Ela nunca e a
     * faixa: diz o que o canal respondeu desta vez e, quando respondeu nada,
     * nomeia o motivo -- para o silencio nunca virar adivinhacao. O numero da
     * versao aparece aqui tambem, mas na frase do estado, nao copiada do titulo.
     */
    public String linhaDoPainel() {
        String base = resultado.paraExibir();
        String motivo = resultado.motivo();
        return motivo.length() == 0 ? base : base + " | " + motivo;
    }

    /** Uma linha para o log do aparelho: nem caminho de arquivo, nem numero do aparelho. */
    public String paraLog() {
        return "aviso=" + tipo + " estado=" + resultado.estado()
                + " assinatura=" + resultado.statusDaAssinatura()
                + " cache=" + resultado.veioDoCache()
                + " versao=" + resultado.versaoMaisRecente()
                + " sha=" + resumoDoHash(resultado.sha256Esperado())
                + " tempo=" + resultado.tempoDeRespostaMs() + "ms";
    }

    // ------------------------------------------------------- pacote x anuncio

    /**
     * Guarda da tela de instalacao: so ha "pode instalar" quando existe um
     * pacote conferido E a soma dele e a soma que este anuncio assinado
     * prometeu. A segunda metade e o que impede um {@link PacoteValidado} de uma
     * resposta anterior, ou de outro anuncio, de ser oferecido como novidade.
     */
    public static boolean podeOferecerInstalacao(PacoteValidado pacote, ResultadoDaConferencia anuncio) {
        return pacote != null && anuncio != null
                && anuncio.statusDaAssinatura() == ResultadoDaConferencia.Assinatura.CONFERIDA
                && anuncio.temAnuncio()
                && pacote.sha256().equalsIgnoreCase(anuncio.sha256Esperado());
    }

    /**
     * A frase da tela sobre o arquivo baixado, nos tres estados que ela precisa
     * distinguir em linguagem de loja: nada baixado, soma igual, soma diferente.
     */
    public static String fraseDoPacote(PacoteValidado pacote, ResultadoDaConferencia anuncio) {
        if (anuncio == null || !anuncio.temAnuncio()) {
            return "ainda nao ha anuncio conferido neste aparelho, entao nao ha pacote o que conferir";
        }
        String esperado = resumoDoHash(anuncio.sha256Esperado());
        if (pacote == null) {
            return "nenhum pacote baixado ainda; a soma que ele tera de somar e " + esperado;
        }
        if (podeOferecerInstalacao(pacote, anuncio)) {
            return "o pacote baixado soma " + esperado + ", igual ao anuncio assinado; a tela do instalador pode abrir";
        }
        return "o arquivo baixado nao soma " + esperado + ", o que o anuncio assinado promete; nada sera instalado";
    }

    // ------------------------------------------------------------------ interno

    /** As notas do manifesto em uma linha, cortadas com reticencias. */
    private String notasParaTela() {
        String notas = resultado.anuncio().releaseNotes();
        if (notas == null || notas.length() == 0) {
            return "";
        }
        StringBuilder limpa = new StringBuilder(notas.length());
        boolean ultimoEraEspaco = false;
        for (int i = 0; i < notas.length(); i++) {
            char c = notas.charAt(i);
            boolean espaco = c == ' ' || c == '\t' || c == '\n' || c == '\r';
            if (espaco) {
                if (!ultimoEraEspaco && limpa.length() > 0) {
                    limpa.append(' ');
                }
                ultimoEraEspaco = true;
            } else if (c < 0x20) {
                // caractere de controle nao vai para a tela; vira espaco
                if (!ultimoEraEspaco && limpa.length() > 0) {
                    limpa.append(' ');
                }
                ultimoEraEspaco = true;
            } else {
                limpa.append(c);
                ultimoEraEspaco = false;
            }
        }
        String texto = limpa.toString().trim();
        if (texto.length() <= MAXIMO_CARACTERES_DAS_NOTAS) {
            return texto;
        }
        return texto.substring(0, MAXIMO_CARACTERES_DAS_NOTAS).trim() + "...";
    }

    /** Os primeiros {@link #DIGITOS_VISIVEIS_DO_SHA} hexadecimais, com reticencias. */
    private static String resumoDoHash(String sha256) {
        if (sha256 == null || sha256.length() == 0) {
            return "sem soma anunciada";
        }
        if (sha256.length() <= DIGITOS_VISIVEIS_DO_SHA) {
            return sha256.toLowerCase();
        }
        return sha256.substring(0, DIGITOS_VISIVEIS_DO_SHA).toLowerCase() + "...";
    }

    @Override
    public String toString() {
        return "AvisoDeNovidade{" + tipo + (mostraFaixa() ? " " + resultado.versaoMaisRecente()
                + (resultado.veioDoCache() ? " cache" : " ao vivo") : "") + "}";
    }
}
