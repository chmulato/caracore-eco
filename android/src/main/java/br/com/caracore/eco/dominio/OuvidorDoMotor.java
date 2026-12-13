// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.Collections;
import java.util.List;

/**
 * Ouve as decisoes do motor. Implementado pela camada de dados para gravar em
 * SQLite e pela bancada para conferir conta. O dominio nao sabe o que tem
 * depois dele: e o que permite testar o motor inteiro sem aparelho.
 *
 * Metodos com default vazio: quem só quer logar saidas nao e obrigado a
 * implementar nove assinaturas.
 */
public interface OuvidorDoMotor {

    /** Toda transicao emitida, antes de qualquer efeito. E o registro auditavel. */
    default void transicao(Transicao t) {
    }

    default void sessaoAberta(Sessao sessao, Transicao causa) {
    }

    /** O detector tinha fechado e a tag voltou dentro da tolerancia: emenda, nao visita nova. */
    default void sessaoEmendada(Sessao sessao, Transicao causa) {
    }

    default void sessaoFechada(Sessao sessao, Transicao causa) {
    }

    default void sessaoSuspensa(Sessao sessao, Transicao causa) {
    }

    default void sessaoRetomada(Sessao sessao, Transicao causa) {
    }

    /**
     * Visita que voltou do arquivo na abertura do app, e nao uma visita nova: o
     * que ela traz em memoria ja esta no arquivo, linha por linha. Quem escreve
     * precisa saber disso, senao re-insere o trecho de residencia que nao viu
     * nascer. Medido no aparelho no caso E4 da cartilha de bancada: o trecho
     * restaurado entrava uma segunda vez, ja fechado, e o original ficava aberto
     * para sempre no arquivo.
     */
    default void sessaoRestaurada(Sessao sessao) {
    }

    /** Passou do teto fisico de permanencia da zona: revisao humana, nao saida automatica. */
    default void sessaoAcimaDoTeto(Sessao sessao, long agora) {
    }

    default void leituraRejeitada(Leitura leitura, String motivo) {
    }

    /** Leitura valida de tag desconhecida ou de ponto sem sessao aberta. */
    default void leituraAvulsa(Leitura leitura, String motivo) {
    }

    /** Saída afirmada sem sessao aberta correspondente: divergencia entre maquina e contabilidade. */
    default void saidaSemSessao(Transicao causa) {
    }

    /** Amostra periodica do inventario, para a serie de ocupacao. */
    default void inventarioAmostrado(Inventario inventario) {
    }

    /** Chamado no fim de cada rodada de tick, com o que o motor tem aberto. */
    default void cicloProcessado(long agora, List<Transicao> transicoes) {
    }

    /** Estado global de sono e relogios pausados, para persistir sem migrar o esquema. */
    default void modoSonoAlterado(String estadoSerializado, long agora) {
    }

    /** Ouvidor que nao faz nada. Util em teste de isolacao. */
    OuvidorDoMotor NADA = new OuvidorDoMotor() {
        @Override
        public void transicao(Transicao t) {
        }
    };

    /** Ouvidor que guarda tudo, para asserao em teste e no replay de bancada. */
    final class Memoria implements OuvidorDoMotor {
        private final List<Transicao> transicoes = new java.util.ArrayList<Transicao>();
        private final List<Sessao> abertas = new java.util.ArrayList<Sessao>();
        private final List<Sessao> fechadas = new java.util.ArrayList<Sessao>();
        private final List<Sessao> emendadas = new java.util.ArrayList<Sessao>();
        private final List<Inventario> amostras = new java.util.ArrayList<Inventario>();
        private final List<String> avisos = new java.util.ArrayList<String>();
        private final List<String> estadosDeSono = new java.util.ArrayList<String>();

        @Override
        public void transicao(Transicao t) {
            transicoes.add(t);
        }

        @Override
        public void sessaoAberta(Sessao sessao, Transicao causa) {
            abertas.add(sessao);
        }

        @Override
        public void sessaoEmendada(Sessao sessao, Transicao causa) {
            emendadas.add(sessao);
        }

        @Override
        public void sessaoFechada(Sessao sessao, Transicao causa) {
            fechadas.add(sessao);
        }

        @Override
        public void leituraRejeitada(Leitura leitura, String motivo) {
            avisos.add("rejeitada " + leitura + ": " + motivo);
        }

        @Override
        public void leituraAvulsa(Leitura leitura, String motivo) {
            avisos.add("avulsa " + leitura + ": " + motivo);
        }

        @Override
        public void saidaSemSessao(Transicao causa) {
            avisos.add("saida sem sessao: " + causa);
        }

        @Override
        public void inventarioAmostrado(Inventario inventario) {
            amostras.add(inventario);
        }

        @Override
        public void modoSonoAlterado(String estadoSerializado, long agora) {
            estadosDeSono.add(estadoSerializado);
        }

        public List<Transicao> transicoes() {
            return Collections.unmodifiableList(transicoes);
        }

        public List<Sessao> abertas() {
            return Collections.unmodifiableList(abertas);
        }

        public List<Sessao> fechadas() {
            return Collections.unmodifiableList(fechadas);
        }

        public List<Sessao> emendadas() {
            return Collections.unmodifiableList(emendadas);
        }

        public List<Inventario> amostras() {
            return Collections.unmodifiableList(amostras);
        }

        public List<String> avisos() {
            return Collections.unmodifiableList(avisos);
        }

        public List<String> estadosDeSono() {
            return Collections.unmodifiableList(estadosDeSono);
        }
    }
}
