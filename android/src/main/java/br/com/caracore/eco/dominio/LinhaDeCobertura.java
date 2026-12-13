// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * A linha de cobertura que o console escreve por item e por zona.
 *
 * A pergunta que esta classe responde na tela e uma so: **"o que o Eco pode afirmar desta unidade
 * / comanda / cartao agora, com as alavancas que o lojista ligou e com o raio que alguem
 * declarou?"**. Ela e compositora, nao decisora: o veredito de presenca vem de
 * {@link RastreadorPresenca} ({@link EstadoPresenca}), a faixa de sinal vem de
 * {@link ZonaConfig}, o teto de cada fonte vem de {@link AlavancaDeAvaliacao} e o metro vem de
 * {@link RaioDeAcao}. O que esta classe acrescenta e a frase, o motivo e a categoria de
 * incerteza - que e justamente o que o dono pediu em 28/11/2026: leitura ambigua ou alem do
 * raio esperado aparece como **nao confirmado**, nunca como presenca.
 *
 * As sete saidas possiveis, e por que nenhuma delas e silencio:
 *
 * - {@link Veredito#CONFIRMADA} - o motor esta em PRESENTE e a fonte que sustenta o fato tem
 *   teto para isso (Bluetooth dentro do raio declarado, ou o toque do operador).
 * - {@link Veredito#CORROBORADA} - o motor esta em PRESENTE, mas a unica prova disponivel e a
 *   contagem agregada do Wi-Fi, ou a zona nao tem raio declarado: afirma-se o fato, nao o
 *   alcance.
 * - {@link Veredito#AGUARDANDO} - candidato a entrada ou a saida, ou perda de sinal: a casa
 *   espera votos ou o operador, e a tela diz isso.
 * - {@link Veredito#FORA_DO_RAIO} - a amostra diz "alem da fronteira calibrada". Aqui mora o
 *   falso positivo que o dono pediu para nao existir: uma leitura fraca longe da zona nao vira
 *   "presente em lugar nenhum" nem "ausencia confirmada por uma amostra so".
 * - {@link Veredito#AMBIGUA} - banda morta de histerese, chao de radio (-120), ou amostra que
 *   chegou por uma fonte que a alavanca desligou.
 * - {@link Veredito#NADA_COLHENDO} - as duas alavancas de radio desligadas e nenhuma amostra: a
 *   linha existe para o lojista nao ler tela vazia como "nao ha ninguem no recinto".
 * - {@link Veredito#ITEM_NAO_CADASTRADO} - recusa com nome. E a guarda da regra mais antiga da
 *   casa: o Eco monitora objeto cadastrado (mesa, comanda, cartao, objeto), nunca pessoa. Uma
 *   tag que nao esta no catalogo nao ganha linha de presenca; ganha a recusa.
 *
 * Cor nao passa por aqui, pelo mesmo motivo declarado em {@link LinhaDeOperacao}: a cor da casa
 * vem das secoes 9 e 9.3 de `docs/00` e tem sua propria anti-piscada. {@link #ehIncerto()} e o
 * gancho que a tela usa para escolher entre "afirmar" e "avisar".
 *
 * O que esta classe **nao** faz: nao le banco, nao chama radio, nao abre soquete, nao conta
 * tabelas na frase de tela (numero de esquema envelhece mudo na primeira migracao - a prova
 * numerada fica nos docs) e nao inventa o veredito que o motor nao deu.
 */
public final class LinhaDeCobertura {

    public enum Veredito {
        CONFIRMADA, CORROBORADA, AGUARDANDO, FORA_DO_RAIO, AMBIGUA, NADA_COLHENDO, ITEM_NAO_CADASTRADO
    }

    private final Veredito veredito;
    private final String texto;
    private final String motivo;

    private LinhaDeCobertura(Veredito veredito, String texto, String motivo) {
        this.veredito = veredito;
        this.texto = texto;
        this.motivo = motivo;
    }

    /**
     * Monta a linha de um item. Os parametros sao as quatro decisoes separadas da casa, mais a
     * ultima amostra vista para aquela serie - que pode ser nula quando o radio ainda nao
     * entregou nada, caso em que a linha degrada em vez de calcular.
     *
     * @param item        registro do {@link CatalogoTags}; null ou inativo cai em recusa nomeada
     * @param zona        a zona que da a faixa calibrada; null cai em AMBIGUA com motivo
     * @param alavancas   o par de alavancas explicitas do console
     * @param raio        o raio declarado (ou nao) da zona
     * @param estado      o que o motor de histerese decidiu, nao o que esta classe acha
     * @param ultima      a amostra mais recente da serie, ou null
     */
    public static LinhaDeCobertura deItem(CatalogoTags.Registro item, ZonaConfig zona, AlavancaDeAvaliacao alavancas,
            RaioDeAcao raio, EstadoPresenca estado, Leitura ultima) {
        if (alavancas == null) {
            alavancas = AlavancaDeAvaliacao.padraoDaCasa();
        }
        if (item == null) {
            return recusa("-(sem codigo)", "nenhum registro entregue ao console");
        }
        if (zona == null) {
            return new LinhaDeCobertura(Veredito.AMBIGUA,
                    rotuloDoItem(item) + ": nao confirmado (zona nao informada)",
                    "sem faixa calibrada nao ha como dizer dentro ou alem do raio");
        }
        if (raio == null) {
            raio = RaioDeAcao.naoDeclarado(zona);
        }
        if (item.unidade == null) {
            return recusa(rotuloDoItem(item), "a tag nao tem unidade cadastrada: nao ha o que contar");
        }
        if (!item.ativo) {
            return recusa(rotuloDoItem(item), "o cadastro desta tag esta desativado");
        }

        String quem = rotuloDoItem(item);
        String onde = zona.rotulo();

        if (ultima == null) {
            if (alavancas.nadaColhendoDeRadio()) {
                return new LinhaDeCobertura(Veredito.NADA_COLHENDO,
                        quem + " em " + onde + ": nenhum radio colhendo (" + raio.paraConsole() + ")",
                        "as duas alavancas de radio estao desligadas; so o toque do operador pode escrever a linha");
            }
            return new LinhaDeCobertura(Veredito.AGUARDANDO,
                    quem + " em " + onde + ": aguardando a primeira amostra (" + raio.paraConsole() + ")",
                    "o motor ainda nao recebeu leitura desta serie");
        }

        ClasseSinal classe = zona.classificar(ultima.rssi());
        RaioDeAcao.Compatibilidade compat = raio.compatibilidadeDe(classe);
        String fonte = AlavancaDeAvaliacao.nomeDe(alavancaDa(ultima.tecnologia()));

        if (ultima.tecnologia() != Tecnologia.MANUAL
                && alavancas.estado(alavancaDa(ultima.tecnologia())) == AlavancaDeAvaliacao.Estado.DESLIGADA) {
            return new LinhaDeCobertura(Veredito.AMBIGUA,
                    quem + ": nao confirmado (amostra de " + fonte + " com a alavanca desligada)",
                    alavancas.recusaDeAutoridade(alavancaDa(ultima.tecnologia()), "usar esta amostra"));
        }

        if (estado == EstadoPresenca.PRESENTE) {
            if (ultima.tecnologia() == Tecnologia.MANUAL) {
                return new LinhaDeCobertura(Veredito.CONFIRMADA,
                        quem + " em " + onde + ": confirmado pelo operador (" + raio.paraConsole() + ")",
                        "toque do operador vale como fato, com confianca MANUAL no rastro");
            }
            if (ultima.tecnologia() == Tecnologia.WIFI) {
                return new LinhaDeCobertura(Veredito.CORROBORADA,
                        quem + " em " + onde + ": corroborado pela contagem da rede (" + raio.paraConsole() + ")",
                        alavancas.recusaDeAutoridade(AlavancaDeAvaliacao.Alavanca.WIFI_DO_LOCAL, "firmar esta presenca"));
            }
            if (compat == RaioDeAcao.Compatibilidade.RAIO_NAO_DECLARADO) {
                return new LinhaDeCobertura(Veredito.CORROBORADA,
                        quem + " em " + onde + ": confirmado pela histerese, raio nao declarado",
                        "o fato existe, a legenda de alcance nao: " + raio.motivo());
            }
            if (compat == RaioDeAcao.Compatibilidade.DENTRO_DO_RAIO) {
                return new LinhaDeCobertura(Veredito.CONFIRMADA,
                        quem + " em " + onde + ": confirmado por Bluetooth (" + compatParaTexto(compat, raio) + ")",
                        "motor em PRESENTE com amostra dentro da faixa calibrada da zona");
            }
            if (compat == RaioDeAcao.Compatibilidade.ALEM_DO_RAIO) {
                return new LinhaDeCobertura(Veredito.FORA_DO_RAIO,
                        quem + " em " + onde + ": nao confirmado (" + compatParaTexto(compat, raio) + ")",
                        "a amostra mais recente esta alem da fronteira calibrada, o que nao contradiz o motor e "
                                + "nao sustenta alcance");
            }
            return new LinhaDeCobertura(Veredito.AMBIGUA,
                    quem + " em " + onde + ": nao confirmado (" + compatParaTexto(compat, raio) + ")",
                    RaioDeAcao.palavrasDeCompatibilidade(compat) + " na banda da zona " + zona.codigo());
        }

        if (estado == EstadoPresenca.AUSENTE && compat == RaioDeAcao.Compatibilidade.ALEM_DO_RAIO) {
            return new LinhaDeCobertura(Veredito.FORA_DO_RAIO,
                    quem + " em " + onde + ": fora do raio esperado (" + compatParaTexto(compat, raio) + ")",
                    "ausente e compativel com estar alem do raio: nao e presenca em outro lugar");
        }

        if (estado == EstadoPresenca.PERDIDO) {
            return new LinhaDeCobertura(Veredito.AGUARDANDO,
                    quem + " em " + onde + ": sinal perdido, o operador decide (" + compatParaTexto(compat, raio) + ")",
                    "ausencia de amostra nao prova saida");
        }

        if (estado == EstadoPresenca.CANDIDATO_ENTRADA || estado == EstadoPresenca.CANDIDATO_SAIDA) {
            return new LinhaDeCobertura(Veredito.AGUARDANDO,
                    quem + " em " + onde + ": " + (estado == EstadoPresenca.CANDIDATO_ENTRADA ? "candidato a entrada"
                            : "candidato a saida") + " (" + compatParaTexto(compat, raio) + ")",
                    "a janela da zona ainda nao fechou os votos");
        }

        return new LinhaDeCobertura(Veredito.AMBIGUA,
                quem + " em " + onde + ": nao confirmado (" + compatParaTexto(compat, raio) + ")",
                "motor em " + estado + " com amostra " + classe + "; nada aqui decide histerese");
    }

    /** A recusa por nome, que tambem e publica para quem ja sabe que o item nao esta no catalogo. */
    public static LinhaDeCobertura recusa(String quem, String porque) {
        return new LinhaDeCobertura(Veredito.ITEM_NAO_CADASTRADO,
                quem + ": nao monitorado (" + porque + ")",
                "o Eco so monitora objeto cadastrado - mesa, comanda, cartao, objeto - e nunca pessoa");
    }

    /**
     * A linha para a fonte agregada do Wi-Fi: sem tag, sem sessao, sem nome de ninguem. Devolve
     * NADA_COLHENDO quando a alavanca esta desligada, para o console nao mostrar zero como se
     * fosse medida.
     */
    public static LinhaDeCobertura deContagemWifi(AlavancaDeAvaliacao alavancas, int estacoesVistas) {
        if (alavancas == null) {
            alavancas = AlavancaDeAvaliacao.padraoDaCasa();
        }
        if (alavancas.estado(AlavancaDeAvaliacao.Alavanca.WIFI_DO_LOCAL) == AlavancaDeAvaliacao.Estado.DESLIGADA) {
            return new LinhaDeCobertura(Veredito.NADA_COLHENDO,
                    "contagem da rede local: desligada na alavanca",
                    "a semente do esquema diz 0 e nada colhe ate o lojista ligar");
        }
        if (estacoesVistas < 0) {
            return new LinhaDeCobertura(Veredito.AMBIGUA,
                    "contagem da rede local: nao informada (veio " + estacoesVistas + ")",
                    "numero negativo nao e contagem de pontos de acesso");
        }
        return new LinhaDeCobertura(Veredito.CORROBORADA,
                "contagem da rede local: " + estacoesVistas + " estacoes, sem identidade",
                alavancas.recusaDeAutoridade(AlavancaDeAvaliacao.Alavanca.WIFI_DO_LOCAL, "virar presenca de unidade"));
    }

    private static AlavancaDeAvaliacao.Alavanca alavancaDa(Tecnologia tecnologia) {
        if (tecnologia == Tecnologia.WIFI) {
            return AlavancaDeAvaliacao.Alavanca.WIFI_DO_LOCAL;
        }
        if (tecnologia == Tecnologia.MANUAL) {
            return AlavancaDeAvaliacao.Alavanca.MANUAL_DO_OPERADOR;
        }
        return AlavancaDeAvaliacao.Alavanca.BLUETOOTH_DA_ZONA;
    }

    private static String rotuloDoItem(CatalogoTags.Registro item) {
        String oQue = item.unidade == null ? "item" : item.unidade.rotulo();
        String qual = item.rotulo != null && !item.rotulo.trim().isEmpty() ? item.rotulo.trim() : item.codigoTag;
        return oQue + " " + qual;
    }

    private static String compatParaTexto(RaioDeAcao.Compatibilidade compat, RaioDeAcao raio) {
        String base = RaioDeAcao.palavrasDeCompatibilidade(compat);
        if (compat == RaioDeAcao.Compatibilidade.DENTRO_DO_RAIO
                || compat == RaioDeAcao.Compatibilidade.ALEM_DO_RAIO) {
            return base + " de " + raio.metros() + " m";
        }
        return base;
    }

    public Veredito veredito() {
        return veredito;
    }

    /** A frase que o console escreve. Nunca null, nunca vazia. */
    public String texto() {
        return texto;
    }

    /** O que houve, em uma linha, para o rodape e para o rastro. */
    public String motivo() {
        return motivo;
    }

    /**
     * O que a tela pode afirmar. So {@link Veredito#CONFIRMADA} firma; ate
     * {@link Veredito#CORROBORADA} e "ha um fato, mas o alcance nao esta sustentado", e por
     * isso ela tambem e incerta aqui.
     */
    public boolean ehIncerto() {
        return veredito != Veredito.CONFIRMADA;
    }

    /** A linha que o console deve pintar de amarelo-conferir, nao de ausente nem de presente. */
    public boolean pedeAtencaoDoOperador() {
        return veredito == Veredito.AGUARDANDO || veredito == Veredito.NADA_COLHENDO
                || veredito == Veredito.ITEM_NAO_CADASTRADO;
    }

    @Override
    public String toString() {
        return "LinhaDeCobertura{" + veredito + " \"" + texto + "\"}";
    }
}
