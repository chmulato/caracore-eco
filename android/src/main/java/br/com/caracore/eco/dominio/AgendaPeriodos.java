// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Lista de periodos de operacao do dia, com a busca do periodo vigente.
 *
 * Rega registrada: quando dois turnos se sobrepoem na agenda (almoco que vira
 * jantar sem intervalo, por exemplo), o app usa o primeiro que casa, na ordem em
 * que foram cadastrados, e a tela de limites avisa que existe sobreposicao.
 * Sem esse criterio explicito, o alerta mudaria de lado conforme o cadastro.
 */
public final class AgendaPeriodos {

    private final List<PeriodoOperacao> periodos = new ArrayList<PeriodoOperacao>();

    public AgendaPeriodos adicionar(PeriodoOperacao periodo) {
        periodos.add(periodo);
        return this;
    }

    public static AgendaPeriodos padraoRestaurante() {
        return new AgendaPeriodos().adicionar(PeriodoOperacao.almocoPadrao())
                .adicionar(PeriodoOperacao.jantarPadrao());
    }

    /** Periodo vigente no instante, ou null quando o recinto esta fora de turno. */
    public PeriodoOperacao vigenteEm(long instante) {
        return vigenteEm(instante, null);
    }

    public PeriodoOperacao vigenteEm(long instante, String codigoZona) {
        for (PeriodoOperacao p : periodos) {
            if (p.contem(instante) && (codigoZona == null || p.seAplicaA(codigoZona))) {
                return p;
            }
        }
        return null;
    }

    /** Limite valido para uma sessao: o do periodo, e na ausencia dele o teto da zona. */
    public long limitePara(Sessao sessao, long instante, long tetoAlternativoMs) {
        PeriodoOperacao p = vigenteEm(instante, sessao.codigoZona());
        return p != null ? p.limiteResidenciaMs() : tetoAlternativoMs;
    }

    public List<PeriodoOperacao> listar() {
        return Collections.unmodifiableList(periodos);
    }

    /** Pares de periodos que se chocam no horario. Vira aviso na tela de limites. */
    public List<String> sobreposicoes() {
        List<String> choques = new ArrayList<String>();
        for (int i = 0; i < periodos.size(); i++) {
            for (int j = i + 1; j < periodos.size(); j++) {
                PeriodoOperacao a = periodos.get(i);
                PeriodoOperacao b = periodos.get(j);
                if (a.ativo() && b.ativo() && a.seAplicaA(b.codigoZona()) && horariosSeSobrepem(a, b)) {
                    choques.add(a.rotulo() + " e " + b.rotulo() + " cobrem o mesmo horario; vale "
                            + a.rotulo() + " por ordem de cadastro");
                }
            }
        }
        return choques;
    }

    private static boolean horariosSeSobrepem(PeriodoOperacao a, PeriodoOperacao b) {
        long[] ja = new long[] { a.minutoInicio(), a.minutoFim() };
        long[] jb = new long[] { b.minutoInicio(), b.minutoFim() };
        if (a.atravessaMeiaNoite() || b.atravessaMeiaNoite()) {
            // Com virada de madrugada, compara pelo mesmo referencial de meia-noite.
            return true;
        }
        return ja[0] < jb[1] && jb[0] < ja[1];
    }

    @Override
    public String toString() {
        return "AgendaPeriodos" + periodos;
    }
}
