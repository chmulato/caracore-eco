// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

import java.io.File;

/**
 * A prova de que um arquivo da pasta privada foi conferido.
 *
 * So existe se a {@link ConferenciaDePacote} deixou existir: o construtor e do
 * pacote, e nao ha como montar um destes a mao a partir de um nome de arquivo.
 * Isso troca um combinado de codigo ("chame conferir antes de instalar") por
 * um tipo que nao deixa chamar sem ter conferido -- que e o tipo de guarda que
 * continua valendo quando outra pessoa escrever a tela de atualizacao daqui a
 * dois anos.
 *
 * O que ele carrega, alem do arquivo: a soma e o tamanho que o canal prometeu,
 * lidos do payload assinado. Se a tela precisar dizer "baixei o pacote tal e a
 * soma bateu", ela tem de onde dizer, sem ter de olhar o banco nem recomputar.
 */
public final class PacoteValidado {

    private final File arquivo;
    private final String sha256Prometido;
    private final long tamanhoPrometido;
    private final String versaoAnunciada;

    /** Construtor de pacote: quem esta fora deste pacote nao forja uma validacao. */
    PacoteValidado(File arquivo, String sha256Prometido, long tamanhoPrometido, String versaoAnunciada) {
        this.arquivo = arquivo;
        this.sha256Prometido = sha256Prometido;
        this.tamanhoPrometido = tamanhoPrometido;
        this.versaoAnunciada = versaoAnunciada;
    }

    public File arquivo() {
        return arquivo;
    }

    public String sha256() {
        return sha256Prometido;
    }

    public long tamanho() {
        return tamanhoPrometido;
    }

    public String versao() {
        return versaoAnunciada;
    }

    @Override
    public String toString() {
        return "PacoteValidado{" + arquivo.getName() + " " + versaoAnunciada + " sha="
                + sha256Prometido.substring(0, 8) + "...}";
    }
}
