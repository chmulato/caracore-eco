// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * A sintonia e a unica tela que decide se uma instalacao pode ser salva. O
 * risco que ela precisa impedir e o numero bonito fabricado: empurrar o limiar
 * de saida para baixo ate a margem parecer adequada. Este teste trava isso.
 */
public class SintoniaRssiTest {

    private static final int[] DENTRO = { -55, -58, -60, -62, -64, -66, -68, -63 };
    private static final int[] FORA = { -88, -91, -94, -96, -99, -101, -90 };

    @Test
    public void sugereLimiarDentroDaNuvemMedidaEComMargemReal() {
        SintoniaRssi.Sugestao s = SintoniaRssi.sugerir(DENTRO, FORA);

        assertTrue(s.motivo, s.utilizavel);
        assertEquals(-89, s.rssiSaida);
        assertEquals(22, s.margemDb);
        assertTrue(s.rssiEntrada >= -70 && s.rssiEntrada <= -55);
        assertTrue(s.margemDb >= SintoniaRssi.MARGEM_CONFORTAVEL_DB);
    }

    @Test
    public void recusaQuandosAsPosicoesTemOMesmoSinal() {
        int[] dentro = { -55, -56, -58, -57, -56, -57 };
        int[] fora = { -59, -60, -61, -60, -59, -62 };

        SintoniaRssi.Sugestao s = SintoniaRssi.sugerir(dentro, fora);

        assertFalse("margem medida de 2 dB nao pode virar 6 dB por decreto", s.utilizavel);
        assertEquals(2, s.margemDb);
        assertTrue(s.motivo, s.motivo.contains("mesmo sinal"));
    }

    @Test
    public void recusaQuandoAHistereseSaiInvertida() {
        int[] dentro = { -80, -82, -81, -83, -80, -84 };
        int[] fora = { -60, -58, -62, -59, -61, -57 };

        SintoniaRssi.Sugestao s = SintoniaRssi.sugerir(dentro, fora);

        assertFalse("o ponto de saida medindo mais forte que o de entrada e erro de marcacao", s.utilizavel);
        assertTrue(s.motivo, s.motivo.contains("invertida"));
    }

    @Test
    public void recusaComPoucasAmostras() {
        assertFalse(SintoniaRssi.sugerir(new int[] { -58, -60 }, FORA).utilizavel);
        assertFalse(SintoniaRssi.sugerir(DENTRO, new int[] { -90 }).utilizavel);
    }

    @Test
    public void sugestaoAprovadaPodeSerSalvaNaZonaSemEstourar() {
        SintoniaRssi.Sugestao s = SintoniaRssi.sugerir(DENTRO, FORA);
        ZonaConfig zona = ZonaConfig.padraoRecinto("SALAO", "Salao").comLimiares(s.rssiEntrada, s.rssiSaida);

        assertEquals(s.rssiEntrada, zona.rssiEntrada());
        assertEquals(s.rssiSaida, zona.rssiSaida());
        assertEquals(s.margemDb, zona.larguraBandaDb());
    }

    @Test
    public void buracoCurtoDeSinalNaoGeraSaidaNaTrilha() {
        int[] trilha = { -58, -58, -58, -92, -58, -58, -58, -58, -92, -92, -58, -58, -58, -58 };
        String relatorio = SintoniaRssi.relatorioDeTrilha(trilha, 4_000,
                ZonaConfig.padraoRecinto("SALAO", "Salao"));

        assertEquals(0, ocorrencias(relatorio, "SAIDA"));
        assertEquals(1, ocorrencias(relatorio, "ENTRADA"));
    }

    @Test
    public void sumicoDeVerdadeGeraUmaUNicaSaidaNaTrilha() {
        int[] trilha = { -58, -58, -58, -92, -92, -92, -92, -92, -92, -92, -92, -92, -92, -92 };
        String relatorio = SintoniaRssi.relatorioDeTrilha(trilha, 4_000,
                ZonaConfig.padraoRecinto("SALAO", "Salao"));

        assertEquals(1, ocorrencias(relatorio, "ENTRADA"));
        assertEquals(1, ocorrencias(relatorio, "SAIDA"));
    }

    @Test
    public void contaAsAmostrasDeDentroQueCairiamNaBandaMorta() {
        int[] medido = { -70, -72, -75, -90, -95 };

        assertEquals(3, SintoniaRssi.amostrasNaBandaMorta(medido, -68, -80));
        assertEquals(5, SintoniaRssi.amostrasNaBandaMorta(medido, -68, -100));
        assertEquals(0, SintoniaRssi.amostrasNaBandaMorta(medido, -98, -100));
    }

    private static int ocorrencias(String texto, String agulha) {
        int n = 0;
        int i = 0;
        while ((i = texto.indexOf(agulha, i)) >= 0) {
            n++;
            i += agulha.length();
        }
        return n;
    }
}
