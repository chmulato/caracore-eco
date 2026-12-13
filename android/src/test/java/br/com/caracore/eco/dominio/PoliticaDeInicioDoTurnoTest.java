// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PoliticaDeInicioDoTurnoTest {

    @Test
    public void telaAcesaSemBloqueioLigaORelogio() {
        assertEquals(PoliticaDeInicioDoTurno.Decisao.LIGAR,
                PoliticaDeInicioDoTurno.decidir(true, false, true));
    }

    @Test
    public void telaApagadaAdiaMesmoComAtividadeViva() {
        assertEquals(PoliticaDeInicioDoTurno.Decisao.ADIAR,
                PoliticaDeInicioDoTurno.decidir(false, false, true));
        assertEquals(PoliticaDeInicioDoTurno.Decisao.ADIAR,
                PoliticaDeInicioDoTurno.decidir(false, true, true));
    }

    @Test
    public void bloqueioTrancadoAdiaMesmoComTelaAcesa() {
        assertEquals(PoliticaDeInicioDoTurno.Decisao.ADIAR,
                PoliticaDeInicioDoTurno.decidir(true, true, true));
    }

    @Test
    public void atividadeMortaAdiaMesmoComTelaAcesaSemBloqueio() {
        assertEquals(PoliticaDeInicioDoTurno.Decisao.ADIAR,
                PoliticaDeInicioDoTurno.decidir(true, false, false));
    }

    @Test
    public void osTresFatosRuinsJuntosTambemAdiam() {
        assertEquals(PoliticaDeInicioDoTurno.Decisao.ADIAR,
                PoliticaDeInicioDoTurno.decidir(false, true, false));
    }
}