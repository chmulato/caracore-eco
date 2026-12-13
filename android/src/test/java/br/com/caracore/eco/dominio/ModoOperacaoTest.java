// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Collections;

public class ModoOperacaoTest {

    @Test
    public void pausaPersistidaRetomaRelogiosSemReduzirDuracaoCivilDaSessao() {
        Sessao sessao = sessao("S:1", 0L);
        ModoOperacao modo = ModoOperacao.restaurar(null);
        assertTrue(modo.dormir(100L, Collections.singletonList(sessao)));

        ModoOperacao reabertoDuranteSono = ModoOperacao.restaurar(modo.serializar());
        assertTrue(reabertoDuranteSono.estaDormindo());
        assertEquals(400L, reabertoDuranteSono.pausaAlertasDaSessao(sessao.idLocal(), 500L));
        assertTrue(reabertoDuranteSono.acordar(500L, Collections.singletonList(sessao)));

        assertEquals(400L, reabertoDuranteSono.pausaAlertasDaSessao(sessao.idLocal(), 500L));
        assertEquals(400L, reabertoDuranteSono.pausaDesdeUltimoSinal(sessao.idLocal(), 500L));
        assertEquals(100L, sessao.duracaoAlertaMs(500L,
                reabertoDuranteSono.pausaAlertasDaSessao(sessao.idLocal(), 500L)));
        assertEquals(500L, sessao.duracaoMs(500L));
        assertFalse(reabertoDuranteSono.estaDormindo());
    }

    @Test
    public void novoSinalReiniciaSomenteOPausaDoRelogioDeDeteccao() {
        Sessao sessao = sessao("S2", 0L);
        ModoOperacao modo = ModoOperacao.restaurar(null);
        modo.dormir(100L, Collections.singletonList(sessao));
        modo.acordar(500L, Collections.singletonList(sessao));
        modo.sinalVisto(sessao.idLocal(), 600L);

        modo.dormir(700L, Collections.singletonList(sessao));
        modo.acordar(900L, Collections.singletonList(sessao));

        assertEquals(600L, modo.pausaAlertasDaSessao(sessao.idLocal(), 900L));
        assertEquals(200L, modo.pausaDesdeUltimoSinal(sessao.idLocal(), 900L));
    }

    @Test(expected = IllegalArgumentException.class)
    public void estadoPersistidoCorrompidoNaoViraModoAcordadoSilenciosamente() {
        ModoOperacao.restaurar("estado-invalido");
    }

    private static Sessao sessao(String id, long entrada) {
        Sessao sessao = new Sessao(id, "TAG", "SALAO", UnidadeSessao.MESA, "01", entrada,
                Confianca.MANUAL, "teste");
        sessao.mudarParaZona("SALAO", "Salao", entrada);
        return sessao;
    }
}
