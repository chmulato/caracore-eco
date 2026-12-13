// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * Fonte de tempo do motor. Todo o dominio fala em epoch millis e recebe o
 * relogio por parametro, nunca por System.currentTimeMillis() espalhado.
 *
 * Motivo de existir: as decisoes de entrada/saida precisam ser reproduziveis
 * na bancada com uma trilha gravada, sem depender do relogio do aparelho.
 * Ver ferramentas/ReplayBancada.java.
 */
public interface Relogio {

    long agoraMillis();

    /** Relogio do aparelho. Uso normal do app. */
    final class DoSistema implements Relogio {
        @Override
        public long agoraMillis() {
            return System.currentTimeMillis();
        }
    }

    /** Relogio controlado por teste ou replay. */
    final class Falso implements Relogio {
        private long instante;

        public Falso(long instanteInicial) {
            this.instante = instanteInicial;
        }

        @Override
        public long agoraMillis() {
            return instante;
        }

        public void moverPara(long novoInstante) {
            if (novoInstante < instante) {
                throw new IllegalArgumentException("relogio nao pode voltar: " + novoInstante + " < " + instante);
            }
            instante = novoInstante;
        }

        public void avancar(long deltaMs) {
            instante += deltaMs;
        }
    }
}
