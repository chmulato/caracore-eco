// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * Nivel de alerta, definido como fracao do limite do turno, nao como minuto
 * absoluto. Assim o mesmo conjunto de regras vale para almoco (45 min) e jantar
 * (75 min) sem duplicar cadastro.
 */
public enum NivelAlerta {
    /** Dentro do esperado. */
    OK(0.0, "normal", false),
    /** 80 % do limite: da tempo de liberar a unidade sem constrangimento. */
    AVISO(0.80, "aviso", false),
    /** 100 % do limite: passou do combinado. Som e vibracao ligados por padrao. */
    CRITICO(1.00, "excedido", true),
    /** 130 % do limite: algo esta errado (unidade esquecida, tag em outro lugar). */
    EXTREMO(1.30, "muito acima", true),
    /**
     * O detector parou de ver e a sessao esta aberta por decisao pendente. Nao e
     * demora do cliente: e buraco de observacao, e quem decide e gente.
     */
    REVISAO(Double.NaN, "a confirmar", true);

    private final double fracaoDoLimite;
    private final String rotulo;
    private final boolean sonoro;

    NivelAlerta(double fracaoDoLimite, String rotulo, boolean sonoro) {
        this.fracaoDoLimite = fracaoDoLimite;
        this.rotulo = rotulo;
        this.sonoro = sonoro;
    }

    public double fracaoDoLimite() {
        return fracaoDoLimite;
    }

    public String rotulo() {
        return rotulo;
    }

    public boolean pedeSom() {
        return sonoro;
    }

    /** Nivel correspondente a uma razao entre observado e limite. */
    public static NivelAlerta de(double fracao) {
        if (fracao >= EXTREMO.fracaoDoLimite) {
            return EXTREMO;
        }
        if (fracao >= CRITICO.fracaoDoLimite) {
            return CRITICO;
        }
        if (fracao >= AVISO.fracaoDoLimite) {
            return AVISO;
        }
        return OK;
    }

    /** Comparacao por severidade: CRITICO acima de AVISO, REVISAO acima de EXTREMO. */
    public boolean maisSeveroQue(NivelAlerta outro) {
        return ordenacao() > outro.ordenacao();
    }

    public int ordenacao() {
        switch (this) {
            case OK:
                return 0;
            case AVISO:
                return 1;
            case CRITICO:
                return 2;
            case EXTREMO:
                return 3;
            default:
                return 4;
        }
    }
}
