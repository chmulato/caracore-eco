// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

/**
 * Cadencia de checagem do canal: quando vale a pena falar com o gateway, e
 * quando nao.
 *
 * O ponto da existencia desta classe e que o app funcione sem internet, entao
 * nenhuma decisao de uso do produto depende de ela estar aqui. Este planejador
 * nunca abre soquete e nunca sabe se ha rede: quem conhece o estado da conectividade
 * e a camada de celular, porque so ela tem a permissao e o evento de mudanca.
 * Aqui entram o relogio e o historico de tentativas, e sai uma resposta curta:
 * `agora e a hora`, ou `ainda nao`. O desfecho de um contato quem conta e o
 * chamador, pela porta {@link #registrarResultado(long, ResultadoDaConferencia)}:
 * ela so escolhe entre os registros que ja existiam, e nao faz esta classe saber
 * se o celular tem antena.
 *
 * Tres regras mandam:
 *
 * - **piso de espacamento** entre duas chamadas a internet, qualquer que seja
 *   o motivo. E o que impede um reinicio em loop de virar martelo no endereco
 *   da casa e consumo de dados do estabelecimento;
 * - **atraso crescente quando nada de novo aparece** (backoff), ate um teto de
 *   um dia: loja que nao muda o pacote nao precisa de checagem a cada quarto de
 *   hora;
 * - **tentativa que nao obteve resposta** tem teto proprio, de uma hora: sem
 *   resposta o aparelho continua sem saber se ha versao nova, e a rede pode
 *   voltar a qualquer minuto;
 * - **pedido da pessoa fura a fila**: se alguem aperta "procurar atualizacao",
 *   a cadencia nao e uma recusa. O piso continua valendo, e ele e curto.
 *
 * Nenhuma contagem de pessoas, identificador de aparelho, numero de serie ou
 * endereco MAC sai daqui, e nem ha para onde enviar: a URL do manifesto e uma
 * string fixa, sem parametros de consulta e sem fragmento. Isso e verificado no
 * instrumento de bancada, porque uma URL montada a partir de dados locais seria
 * justamente o jeito de esse paragrafo virar ficcao.
 */
public final class PlanejadorDeCanal {

    /** Piso entre duas chamadas ao canal, inclusive por pedido manual. */
    public static final long PISO_ENTRE_CHAMADAS_MS = 60 * 1000L;

    /** Primeiro atraso depois de uma conferencia que nao trouxe novidade. */
    public static final long ATRASO_INICIAL_MS = 15 * 60 * 1000L;

    /** Teto do atraso quando nada de novo aparece: um dia. O app continua checando, so que devagar. */
    public static final long ATRASO_MAXIMO_MS = 24 * 60 * 60 * 1000L;

    /**
     * Teto do atraso depois de tentativa que nao obteve resposta: uma hora, e
     * nao um dia. A diferença de proposito entre os dois tetos: conferencia
     * sem novidade nao tem nada para fazer, entao esperar um dia nao custa
     * nada; tentativa sem resposta deixa o aparelho sem saber se ha versao
     * nova, e o custo de perguntar de novo sao algumas centenas de bytes. Sem
     * este teto, uma loja que ficou offline uma semana so descobriria a
     * atualizacao um dia depois de a rede voltar.
     */
    public static final long ATRASO_MAXIMO_FALHA_MS = 60 * 60 * 1000L;

    private long ultimaTentativaMs = Long.MIN_VALUE;
    private long atrasoMs = 0L;
    private int tentativasSemNovidade;

    /**
     * Endereco fixo do manifesto do Eco: o ativo `latest.json` anexado na release
     * mais recente, lido pelo caminho estavel de download. O caminho nao contem
     * numero nem etiqueta de versao, entao continua valendo enquanto a casa
     * publicar release, sem ninguem editar esta linha.
     *
     * Medido em 05/12/2026: este endereco devolve **404** com 9 bytes porque o
     * ativo ainda nao foi anexado a release, e o redirecionamento ja resolve para
     * `.../releases/download/v1.0.1/latest.json` -- o caminho estavel funciona sem
     * conhecer a versao. Ate o ativo existir, o contato cai em
     * {@link ResultadoDaConferencia.Estado#CANAL_NAO_PUBLICADO}, que e ausencia, nao erro.
     *
     * O app **nao** usa `api.github.com`, e este e o motivo medido: sem token o
     * limite e de 60 requisicoes por hora por IP (uma loja com varios aparelhos
     * atras do mesmo NAT esgota isso antes do segundo turno), e a resposta da API
     * e um JSON de 13.895 bytes para uma decisao de um numero. Aqui desce o mesmo
     * envelope assinado do gateway, em um arquivo estatico.
     *
     * Nota de historia (05/12/2026): ate esta onda a linha devolvia
     * `https://api.caracore.com.br/releases/eco/latest.json`. A fonte passou a ser
     * a release porque o pacote ja esta la (`docs/01`, secao 15.2 e 15.3); a
     * confianca nao mudou de dono -- continua sendo a assinatura da casa, que e o
     * que {@link VerificadorDeCanal} confere, seja qual for o endereco.
     *
     * Sem parametros de consulta e sem fragmento: quem serve ve o mesmo caminho que
     * qualquer pessoa veria no navegador, e nada do aparelho viaja junto.
     */
    public static String enderecoDoManifesto() {
        return "https://github.com/chmulato/caracore-eco/releases/latest/download/latest.json";
    }

    /** Caminho do pacote anunciado: o host ja foi validado por {@link ManifestoEco}. */
    public static String enderecoDoPacote(ManifestoEco manifesto) {
        return manifesto.apkUrl();
    }

    /** Decide se a cadencia autoriza uma chamada automatica agora. */
    public boolean horaDeConferir(long agoraMs) {
        if (ultimaTentativaMs == Long.MIN_VALUE) {
            return true;
        }
        if (agoraMs < ultimaTentativaMs) {
            // relogio do aparelho voltou atras (fuso, sincronizacao, bateria
            // fraca): tratar como "nao esperei nada" e mais honesto do que
            // ficar dias sem conferir porque a subtracao deu negativo.
            return true;
        }
        return agoraMs - ultimaTentativaMs >= Math.max(PISO_ENTRE_CHAMADAS_MS, atrasoMs);
    }

    /**
     * Quanto ainda falta, em milissegundos, para a proxima conferia automatica
     * ser liberada. Zero quando ja e a hora. Serve para a tela de suporte
     * explicar por que o app nao esta esquentando a rede.
     */
    public long faltaParaConferirMs(long agoraMs) {
        if (ultimaTentativaMs == Long.MIN_VALUE || agoraMs < ultimaTentativaMs) {
            return 0L;
        }
        long decorrido = agoraMs - ultimaTentativaMs;
        long alvo = Math.max(PISO_ENTRE_CHAMADAS_MS, atrasoMs);
        return decorrido >= alvo ? 0L : alvo - decorrido;
    }

    /**
     * Registra uma conferencia terminada. `veioNovidade` e verdadeiro quando o
     * manifesto assinado apontou para um pacote diferente do que ja esta no
     * aparelho -- inclusive quando o anuncio foi recusado por coerencia, porque
     * a recusa de um anuncio e um evento que a casa precisa enxergar rapido.
     */
    public void registrarConferencia(long agoraMs, boolean veioNovidade) {
        ultimaTentativaMs = agoraMs;
        if (veioNovidade) {
            tentativasSemNovidade = 0;
            atrasoMs = ATRASO_INICIAL_MS;
            return;
        }
        tentativasSemNovidade++;
        if (tentativasSemNovidade == 1) {
            atrasoMs = ATRASO_INICIAL_MS;
            return;
        }
        atrasoMs = limita(atrasoMs <= 0 ? ATRASO_INICIAL_MS : atrasoMs * 2, ATRASO_MAXIMO_MS);
    }

    /**
     * Registra a tentativa de conferencia, com ou sem resposta: o que importa
     * para a cadencia e que o aparelho falou com o mundo naquele instante.
     * Uma falha de rede tambem precisa de espacamento, senao o app sem
     * internet vira um relogio de chamadas perdidas -- mas com teto de uma
     * hora, porque a falha nao respondeu nada.
     */
    public void registrarTentativaSemResposta(long agoraMs) {
        ultimaTentativaMs = agoraMs;
        atrasoMs = limita(atrasoMs <= 0 ? ATRASO_INICIAL_MS : atrasoMs * 2, ATRASO_MAXIMO_FALHA_MS);
    }

    /**
     * Registra o desfecho de um contato com o canal, escolhendo qual das duas
     * portas acima o resultado pede. Porta, nao criterio: nenhum teto novo nasce
     * aqui, e a regra de cada um continua morando nos metodos de sempre.
     *
     * - {@link ResultadoDaConferencia.Estado#SEM_REDE}: nao respondeu nada, entao
     *   vale o teto de uma hora;
     * - {@link ResultadoDaConferencia.Estado#NOVIDADE} e as duas recusas
     *   ({@code RESPOSTA_INVALIDA}, {@code ASSINATURA_RECUSADA}): existe um evento
     *   para a casa enxergar rapido, entao o atraso volta ao curto;
     * - {@code JA_ATUALIZADO} e {@code CANAL_NAO_PUBLICADO}: nao ha o que fazer, e
     *   o atraso pode dobrar ate o dia.
     *
     * Resultado nulo e recusa nomeada, nao silencio: quem chama esta porta tem um
     * resultado em maos ou nao tem contato nenhum para registrar.
     */
    public void registrarResultado(long agoraMs, ResultadoDaConferencia resultado) {
        if (resultado == null) {
            throw new RecusaCanal("nada ha o que registrar na cadencia sem um resultado de conferencia",
                    "resultado");
        }
        ResultadoDaConferencia.Estado estado = resultado.estado();
        if (estado == ResultadoDaConferencia.Estado.SEM_REDE) {
            registrarTentativaSemResposta(agoraMs);
            return;
        }
        registrarConferencia(agoraMs, estado != ResultadoDaConferencia.Estado.JA_ATUALIZADO
                && estado != ResultadoDaConferencia.Estado.CANAL_NAO_PUBLICADO);
    }

    /**
     * Pedido da pessoa ("procurar atualizacao" na tela): fura o atraso
     * crescente, porque quem esta na frente do aparelho tem o direito de
     * perguntar quando quiser. O piso de um minuto continua valendo, e ele e a
     * unica guarda contra um toque repetido virar martelo no endereco da casa.
     */
    public boolean pedidoManualLibera(long agoraMs) {
        if (ultimaTentativaMs == Long.MIN_VALUE || agoraMs < ultimaTentativaMs) {
            return true;
        }
        return agoraMs - ultimaTentativaMs >= PISO_ENTRE_CHAMADAS_MS;
    }

    private static long limita(long valor, long teto) {
        if (valor <= 0 || valor > teto) {
            return teto;
        }
        return valor;
    }

    /** Verdadeiro quando a cadencia esta no teto (um dia sem novidade). */
    public boolean estaNoTetoDeAtraso() {
        return atrasoMs >= ATRASO_MAXIMO_MS;
    }

    public long atrasoAtualMs() {
        return atrasoMs;
    }

    public int tentativasSemNovidade() {
        return tentativasSemNovidade;
    }

    /** Linha de estado para a tela de suporte: sem caminho, sem hash, sem chave. */
    public String paraExibir() {
        return "canal: " + (atrasoMs <= 0 ? "ainda nao conferido"
                : "proximo contato em " + (atrasoMs / 60000L) + " min");
    }
}
