// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

/**
 * O que uma conferia de canal produz, em cinco respostas e um carimbo.
 *
 * Esta classe e o unico lugar por onde a tela de atualizacao enxerga o canal.
 * Ela existe para que "nao houve resposta", "houve resposta e nao confere" e
 * "houve resposta e estou na ultima versao" sejam tres palavras diferentes na
 * interface, e nao tres silencios iguais -- que e como um app de loja vira
 * aquele que nunca mostra nada e ninguem sabe se esta quebrado ou atualizado.
 *
 * Os cinco campos pedidos pelo produto, e o que cada um vale quando nao houve
 * anuncio aproveitado:
 *
 * - {@link #versaoMaisRecente()} -- o texto da versao ("1.1.0"); vazio;
 * - {@link #codigoDeVersao()} -- o inteiro que o Android compara; {@link #SEM_ANUNCIO};
 * - {@link #enderecoOficialDeDownload()} -- a URL assinada do pacote; vazio;
 * - {@link #sha256Esperado()} -- os 64 hexadecimais que o pacote tem de somar; vazio;
 * - {@link #statusDaAssinatura()} -- o que a assinatura da casa disse; SEM_RESPOSTA
 *   quando nao chegou nada para conferir.
 *
 * O sentinela existe de proposito, em vez de zero. Zero em {@code versionCode}
 * leria "a versao do canal e a numero zero" e uma tela apressada mostraria
 * "0.0"; {@code -1} nao confunde porque nenhuma versao de produto existe com
 * esse numero, e {@link #temAnuncio()} e a porta que a tela tem de abrir antes
 * de mostrar qualquer campo.
 *
 * O que este objeto **nao** faz: nao baixa pacote (isso e de quem recebe o
 * endereco), nao decide se instala (isso e do {@link OrdemDeInstalacao} com o
 * toque de uma pessoa), nao marca nada como "ja avisado" (isso e escolha de
 * persistencia da onda das telas) e nao se constroi a mao fora daqui: o
 * construtor e do pacote, e quem quer um resultado precisa ter conferido, do
 * mesmo jeito que {@link PacoteValidado} exige a conferencia.
 */
public final class ResultadoDaConferencia {

    /** Valor de {@link #codigoDeVersao()} quando nao houve anuncio aproveitado. */
    public static final int SEM_ANUNCIO = -1;

    /**
     * O que a tela pode afirmar desta vez. Os quatro primeiros valores dependem
     * do contato, mas {@link #NOVIDADE} e {@link #JA_ATUALIZADO} tambem valem
     * quando quem falou foi a memoria conferida: o que o estado descreve e a
     * frase do lojista, e o contato em si fica em {@link #veioDoCache()} e em
     * {@link #motivo()}, que continua dizendo o que o gateway respondeu.
     */
    public enum Estado {
        /** Ha anuncio mais novo do que o que esta no aparelho, da vez ou da memoria conferida. */
        NOVIDADE,
        /** O anuncio aproveitado e a versao que ja esta no aparelho. */
        JA_ATUALIZADO,
        /** O canal nao respondeu, e nao havia memoria conferida para assumir a frase. */
        SEM_REDE,
        /** A casa ainda nao tem anuncio neste endereco, e nao havia memoria conferida. */
        CANAL_NAO_PUBLICADO,
        /** Chegou um corpo, e ele nao e um manifesto aproveitavel (HTML, corte, portal cativo). */
        RESPOSTA_INVALIDA,
        /** Chegou um corpo, e a assinatura nao confere com a chave da casa. */
        ASSINATURA_RECUSADA
    }

    /** O que a assinatura da casa disse do corpo que chegou. */
    public enum Assinatura {
        /** A assinatura bate com a chave embutida no aplicativo. */
        CONFERIDA,
        /** Bateu erro de assinatura ou o campo que a carrega e inutilizavel: nada aproveitado. */
        RECUSADA,
        /** Chegou um corpo, mas nao e um envelope que se possa levar a assinatura. */
        NAO_CONFERIDA,
        /** Nao chegou corpo nenhum, entao nao houve o que conferir. */
        SEM_RESPOSTA
    }

    private final Estado estado;
    private final Assinatura assinatura;
    private final ManifestoEco manifesto;
    private final boolean veioDoCache;
    private final String motivo;
    private final long tempoDeRespostaMs;

    /** Construtor de pacote: so o {@link ClienteDeCanal} monta um resultado. */
    ResultadoDaConferencia(Estado estado, Assinatura assinatura, ManifestoEco manifesto, boolean veioDoCache,
            String motivo, long tempoDeRespostaMs) {
        this.estado = estado;
        this.assinatura = assinatura;
        this.manifesto = manifesto;
        this.veioDoCache = veioDoCache;
        this.motivo = motivo == null ? "" : motivo;
        this.tempoDeRespostaMs = tempoDeRespostaMs;
    }

    public Estado estado() {
        return estado;
    }

    public Assinatura statusDaAssinatura() {
        return assinatura;
    }

    /** Frase da tela, em linguagem de loja, sobre a assinatura. */
    public String avisoDeAssinatura() {
        if (assinatura == Assinatura.CONFERIDA) {
            return veioDoCache ? "assinatura conferida na ultima resposta guardada neste aparelho"
                    : "assinatura conferida com a chave da casa";
        }
        if (assinatura == Assinatura.RECUSADA) {
            return "a assinatura nao confere com a chave da casa: nada deste anuncio foi aproveitado";
        }
        if (assinatura == Assinatura.NAO_CONFERIDA) {
            return "chegou uma resposta do canal, mas nao era um anuncio que desse para conferir";
        }
        return "o canal nao respondeu, entao nao houve o que conferir";
    }

    /** Verdadeiro quando existe anuncio aproveitado por traz dos campos. */
    public boolean temAnuncio() {
        return manifesto != null;
    }

    public String versaoMaisRecente() {
        return manifesto == null ? "" : manifesto.versionName();
    }

    public int codigoDeVersao() {
        return manifesto == null ? SEM_ANUNCIO : manifesto.versionCode();
    }

    public String enderecoOficialDeDownload() {
        return manifesto == null ? "" : manifesto.apkUrl();
    }

    public String sha256Esperado() {
        return manifesto == null ? "" : manifesto.sha256();
    }

    public long tamanhoAnunciadoBytes() {
        return manifesto == null ? SEM_ANUNCIO : manifesto.sizeBytes();
    }

    /** O anuncio do manifesto, para quem vai pedir o download. Nulo quando nao houve. */
    public ManifestoEco anuncio() {
        return manifesto;
    }

    /**
     * Os campos acima vieram do arquivo guardado, e nao de uma resposta da vez.
     * Serve para a tela dizer "ultimo anuncio conhecido" em vez de "acabei de
     * conferir", e para a cadencia nao contar memoria local como novidade nova.
     */
    public boolean veioDoCache() {
        return veioDoCache;
    }

    /** O motivo tecnico-legivel da vez. Nunca traz segredo, chave nem numero do aparelho. */
    public String motivo() {
        return motivo;
    }

    /** Quanto o contato levou, em milissegundos. E o numero que prova o prazo curto, nao uma sensacao. */
    public long tempoDeRespostaMs() {
        return tempoDeRespostaMs;
    }

    /** true quando o anuncio assinado exige versao acima da que esta no aparelho. */
    public boolean exigeAtualizacaoAcimaDoMinimo(int versionCodeLocal) {
        return manifesto != null && manifesto.estaAbaixoDoMinimo(versionCodeLocal);
    }

    /** true quando o anuncio assinado e mais novo do que o que esta no aparelho. */
    public boolean anuncioMaisNovoQue(int versionCodeLocal) {
        return manifesto != null && manifesto.eMaisNovaQue(versionCodeLocal);
    }

    /**
     * As duas perguntas acima faladas com a leitura instalada, em vez de um numero
     * solto. A regra mora no {@link ManifestoEco}; aqui e so a porta, para que a
     * tela e o agendamento possam perguntar sem converter {@code long} em
     * {@code int}. {@link VersaoDoApp#NADA} responde {@code false} nos dois casos:
     * sem saber o que esta instalado, nada aqui vira faixa nem alarme.
     */
    public boolean anuncioMaisNovoQue(VersaoDoApp instalada) {
        return manifesto != null && manifesto.eMaisNovaQue(instalada);
    }

    /** true quando a leitura instalada ficou abaixo do minimo assinado; sem leitura, false. */
    public boolean exigeAtualizacaoAcimaDoMinimo(VersaoDoApp instalada) {
        return manifesto != null && manifesto.estaAbaixoDoMinimo(instalada);
    }

    /** Uma linha, para a tela e para o log do aparelho. Nenhum endereco de arquivo aparece aqui. */
    public String paraExibir() {
        if (estado == Estado.NOVIDADE) {
            return "tem versao nova: CaraCore Eco " + versaoMaisRecente()
                    + (veioDoCache ? " (ultimo anuncio guardado; o canal nao respondeu agora)" : "");
        }
        if (estado == Estado.JA_ATUALIZADO) {
            return "voce ja esta na versao " + versaoMaisRecente()
                    + (veioDoCache ? " (ultimo anuncio guardado)" : "");
        }
        if (estado == Estado.SEM_REDE) {
            return "sem contato com o canal agora; nada do funcionamento local muda por isso";
        }
        if (estado == Estado.CANAL_NAO_PUBLICADO) {
            return "a casa ainda nao publicou anuncio para o Eco neste endereco";
        }
        if (estado == Estado.RESPOSTA_INVALIDA) {
            return "o canal respondeu com algo que nao e um anuncio valido";
        }
        return "o anuncio que chegou nao confere com a assinatura da casa";
    }

    @Override
    public String toString() {
        return "ResultadoDaConferencia{" + estado + " " + assinatura + (manifesto == null ? " sem-anuncio"
                : " " + manifesto.versionCode() + "/" + manifesto.versionName()) + (veioDoCache ? " cache" : "")
                + " em " + tempoDeRespostaMs + "ms}";
    }
}
