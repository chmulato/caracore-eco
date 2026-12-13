// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * Quando o relogio do turno pode ser ligado, e quando tem de esperar.
 *
 * O problema que motivou esta classe, medido em 10/12/2026 no moto g(50) 5G: o
 * plugin ligava o ServicoTurnoLocal em todo handleOnResume sem conferir se o app
 * estava mesmo na frente. Com a tela apagada ou trancada o Android (API 31+)
 * recusa um servico comum pedido em segundo plano com
 * BackgroundServiceStartNotAllowedException, e a recusa derruba o processo no
 * meio do resume -- o app abria e morria.
 *
 * O custo de adiar e uma batida de relogio, nunca um dado: o turno mora no
 * arquivo e {@code OperacaoLocal.abrir} recompoe o que falta na reabertura. Quem
 * religa o relogio e a proxima vez que a tela volta para a frente, que chama de
 * novo o handleOnResume.
 */
public final class PoliticaDeInicioDoTurno {

    /** O que a casca deve fazer neste instante do resume. */
    public enum Decisao {
        LIGAR,
        ADIAR
    }

    private PoliticaDeInicioDoTurno() {
    }

    /**
     * @param telaAcesa     true quando a tela esta interativa ({@code PowerManager}).
     * @param chaveTrancada true quando o bloqueio pede autenticacao ({@code KeyguardManager}).
     * @param atividadeViva true quando ha uma atividade viva na frente.
     */
    public static Decisao decidir(boolean telaAcesa, boolean chaveTrancada, boolean atividadeViva) {
        if (!atividadeViva || !telaAcesa || chaveTrancada) {
            return Decisao.ADIAR;
        }
        return Decisao.LIGAR;
    }
}