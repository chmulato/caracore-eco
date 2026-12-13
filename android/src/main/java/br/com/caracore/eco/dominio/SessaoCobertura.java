// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/** Sessao encerrada de cobertura, sem identificador do aparelho. */
public final class SessaoCobertura {
    public final long entrada;
    public final long saida;
    public final boolean valida;
    public final boolean emAndamento;
    public final String idSessao;
    public final String chavePersistencia;

    public SessaoCobertura(long entrada, long saida, boolean valida) {
        this(entrada, saida, valida, false, null, null);
    }

    public SessaoCobertura(long entrada, long saida, boolean valida, boolean emAndamento) {
        this(entrada, saida, valida, emAndamento, null, null);
    }

    public SessaoCobertura(long entrada, long saida, boolean valida, boolean emAndamento,
            String idSessao, String chavePersistencia) {
        if (entrada < 0 || saida < entrada) {
            throw new IllegalArgumentException("intervalo de sessao invalido");
        }
        this.entrada = entrada;
        this.saida = saida;
        this.valida = valida;
        this.emAndamento = emAndamento;
        this.idSessao = idSessao;
        this.chavePersistencia = chavePersistencia;
    }

    public long duracaoMs() {
        return saida - entrada;
    }
}
