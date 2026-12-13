// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Fotografia do "quantos estao aqui agora". E o holdup/WIP do TCC aplicado ao
 * recinto: inventario em processo, medido no instante.
 *
 * O campo que nao aparece em nenhum concorrente: pendentesDeConfirmacao. Um
 * inventario que conta como presente algo que o detector parou de ver e uma
 * mentira com numero bonito, entao a tela mostra os dois separados.
 */
public final class Inventario {

    private final long instante;
    private final String codigoZona;
    private final int emCurso;
    private final int pendentesDeConfirmacao;
    private final List<Sessao> abertas;

    public Inventario(long instante, String codigoZona, int emCurso, int pendentesDeConfirmacao,
            List<Sessao> abertas) {
        this.instante = instante;
        this.codigoZona = codigoZona;
        this.emCurso = emCurso;
        this.pendentesDeConfirmacao = pendentesDeConfirmacao;
        this.abertas = Collections.unmodifiableList(new ArrayList<Sessao>(abertas));
    }

    public static Inventario vazio(long instante, String codigoZona) {
        return new Inventario(instante, codigoZona, 0, 0, Collections.<Sessao>emptyList());
    }

    /**
     * Total presente. Inclui quem estamos com duvida, porque a pessoa esta la
     * ate prova em contrario; quem precisa de decisao humana esta no outro
     * numero, e a soma dos dois e o que ocupa a area.
     */
    public int presentes() {
        return emCurso + pendentesDeConfirmacao;
    }

    public int emCurso() {
        return emCurso;
    }

    public int pendentesDeConfirmacao() {
        return pendentesDeConfirmacao;
    }

    public List<Sessao> abertas() {
        return abertas;
    }

    public long instante() {
        return instante;
    }

    public String codigoZona() {
        return codigoZona;
    }

    /** Fracao de ocupacao contra a capacidade fisica, para o painel. */
    public double ocupacaoFracao(int capacidadeDeLugares) {
        if (capacidadeDeLugares <= 0) {
            return 0.0;
        }
        return (double) presentes() / (double) capacidadeDeLugares;
    }

    public Sessao maisLonga() {
        Sessao maior = null;
        for (Sessao s : abertas) {
            if (maior == null || s.duracaoMs(instante) > maior.duracaoMs(instante)) {
                maior = s;
            }
        }
        return maior;
    }

    /** Quantas sessoes abertas ja estao acima de um tempo dado. Serve ao alerta. */
    public int acimaDe(long limiteMs) {
        int n = 0;
        for (Sessao s : abertas) {
            if (s.duracaoMs(instante) > limiteMs) {
                n++;
            }
        }
        return n;
    }

    @Override
    public String toString() {
        return "Inventario{" + codigoZona + " t=" + instante + " presentes=" + presentes() + " (sendo "
                + pendentesDeConfirmacao + " a confirmar)}";
    }
}
