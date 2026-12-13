// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/** Estado contabil de uma sessao de permanencia. */
public enum EstadoSessao {
    /** Dentro da area, relogio correndo. */
    EM_CURSO(true),
    /**
     * Paramos de ver a tag e a sessao continua aberta. E o estado honesto do
     * detector: buraco de observacao nao e saida. A tela mostra em amarelo e
     * pede um toque do operador.
     */
    AGUARDANDO_CONFIRMACAO(true),
    /** Entradas e saidas provadas. Entra na estatistica. */
    FECHADA(false),
    /**
     * Fechada mas excluida do calculo: o operador reconheceu que foi ruido do
     * detector (tag lida na prateleira, por exemplo). Fica no banco como prova
     * do ajuste, nunca como fato.
     */
    INVALIDA(false);

    private final boolean aberta;

    EstadoSessao(boolean aberta) {
        this.aberta = aberta;
    }

    public boolean estaAberta() {
        return aberta;
    }

    /** Conta no inventario atual da area? */
    public boolean contaComoPresente() {
        return aberta;
    }

    /** Entra na media e nos percentis do turno? */
    public boolean contaParaEstatistica() {
        return this == FECHADA;
    }
}
