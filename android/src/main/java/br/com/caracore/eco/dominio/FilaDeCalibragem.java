// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * Uma linha da tela de calibragem: o numero que vale hoje e a faixa que a cerca.
 *
 * Por que a linha nasce no dominio: a tela nao pode inventar teto. Se o chao e o topo
 * forem escritos no arquivo de interface, a loja consegue gravar um numero que o radio
 * nao aguenta e descobre isso ouvindo saida onde houve anuncio, ou lendo chamada que o
 * fone nunca tocou. Aqui a faixa vem do mesmo lugar que ja valida a escrita, entao o que
 * a tela mostra e o que o aparelho aceita -- mexer num dos dois lados sem o outro quebra
 * a cartilha de mesa, nao a loja.
 *
 * A linha carrega tres coisas que a tela mostra juntas de proposito: o valor vigente, o
 * padrao da casa e o motivo de onde o valor veio. Uma calibragem que so mostra o numero
 * faz o lojista acreditar que foi ele quem escolheu aquele valor, quando foi o disco que
 * devolveu o padrao depois de recusar o que estava gravado.
 *
 * Nada aqui e texto com acento: a linha passa pelo lancador do Android e pela ponte de
 * navegador, e a casa e ASCII por byte nestes arquivos. A copia bonita em portugues com
 * acento mora em `src/i18n/pt-BR.ts`, que e o unico lugar da casa onde o acento e escrito.
 */
public final class FilaDeCalibragem {

    private final String chave;
    private final String nome;
    private final String bloco;
    private final String unidade;
    private final String motivo;
    private final long minimo;
    private final long maximo;
    private final long padrao;
    private final long valor;
    private final boolean ajustada;
    private final boolean ligado;

    public FilaDeCalibragem(String chave, String nome, String bloco, String unidade, long minimo, long maximo,
            long padrao, long valor, boolean ajustada, boolean ligado, String motivo) {
        this.chave = chave;
        this.nome = nome;
        this.bloco = bloco;
        this.unidade = unidade;
        this.minimo = minimo;
        this.maximo = maximo;
        this.padrao = padrao;
        this.valor = valor;
        this.ajustada = ajustada;
        this.ligado = ligado;
        this.motivo = motivo;
    }

    /** O nome da coluna no disco: e o que a tela devolve quando pede para gravar. */
    public String chave() {
        return chave;
    }

    /** Como a alavanca se chama em uma linha, para a frase de recusa nao sair muda. */
    public String nome() {
        return nome;
    }

    /** O bloco da tela: "ble", "wifi", "classico" ou "audio". */
    public String bloco() {
        return bloco;
    }

    public String unidade() {
        return unidade;
    }

    public long minimo() {
        return minimo;
    }

    public long maximo() {
        return maximo;
    }

    public long padrao() {
        return padrao;
    }

    /** O numero que o aparelho esta usando agora -- nao o que a loja digitou por ultimo. */
    public long valor() {
        return valor;
    }

    /** Alguem gravou esta chave? Distingue o padrao da casa do ajuste da loja. */
    public boolean ajustada() {
        return ajustada;
    }

    /** Linha de liga/desliga, em vez de milissegundos: a tela mostra botao, nao campo. */
    public boolean ehLigado() {
        return ligado;
    }

    /**
     * O valor vigente coincide com o padrao da casa. Deliberadamente diferente de
     * {@link #ajustada()}: a loja pode ter gravado exatamente o numero da casa, e nesse
     * caso a tela diz que o valor e o padrao sem dizer que ninguem mexeu.
     */
    public boolean ehIgualAoPadrao() {
        return valor == padrao;
    }

    /** De onde veio o numero, em uma linha. Nunca vazio: "padrao" tambem e resposta. */
    public String motivo() {
        return motivo;
    }

    /** O valor como o campo numerico o recebe: sem separador, sem unidade. */
    public String valorComoTexto() {
        return String.valueOf(valor);
    }

    @Override
    public String toString() {
        return chave + "=" + valor + " " + unidade;
    }
}
