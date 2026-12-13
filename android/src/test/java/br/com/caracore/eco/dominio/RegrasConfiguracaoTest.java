// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class RegrasConfiguracaoTest {

    private static final long MINUTO = 60_000L;

    @Test
    public void catalogoNormalizaChavesEConsultaSomenteTagsAtivas() {
        CatalogoTags catalogo = new CatalogoTags();
        catalogo.registrar(" tag-1 ", UnidadeSessao.MESA, " 7 ", "Mesa 7");
        catalogo.registrar(new CatalogoTags.Registro("TAG-2", UnidadeSessao.COMANDA, "8", "Comanda 8", false));

        assertEquals("Mesa 7", catalogo.buscar(" tag-1 ").rotulo);
        assertEquals(" tag-1 ", catalogo.buscar("TAG-1").codigoTag);
        assertNull(catalogo.buscarAtiva("tag-2"));
        assertEquals("8", catalogo.unidadeDaTag(" tag-2 "));
        assertNull(catalogo.unidadeDaTag("tag-3"));
    }

    @Test
    public void unidadeDesconhecidaNaoEInterpretadaComoValorNovo() {
        assertEquals(UnidadeSessao.MESA, UnidadeSessao.de(null));
        assertEquals(UnidadeSessao.MESA, UnidadeSessao.de("invalida"));
        assertEquals(UnidadeSessao.CARTAO, UnidadeSessao.de(" cartao "));
    }

    @Test
    public void leituraValidaFaixaDeRssiEOrdemDosInstantes() {
        assertEquals(Integer.valueOf(-120), Leitura.ble("T1", "Z", -120, 10L, "L1").rssi());
        assertEquals(Integer.valueOf(0), Leitura.ble("T2", "Z", 0, 10L, "L1").rssi());
        assertEquals(5L, new Leitura("T3", "Z", -70, 10L, 15L, "L1", Tecnologia.BLE)
                .atrasoEntregaMs());
    }

    /**
     * A amostra que o radio entregou sem medida vale pela ausencia dela: zero passaria na guarda de
     * faixa e classificar como presenca dentro do raio, e -120 chutado contaria como saida.
     */
    @Test
    public void leituraSemMedidaDeSinalNaoInventaNumero() {
        Leitura muda = Leitura.ble("T4", "Z", null, 10L, "L1");
        assertNull(muda.rssi());
        assertFalse(muda.temSinal());
        assertFalse(Leitura.manual("T6", "Z", 10L).temSinal());
        assertTrue(Leitura.ble("T5", "Z", -70, 10L, "L1").temSinal());
    }

    @Test(expected = IllegalArgumentException.class)
    public void leituraRecusaRssiAcimaDaFaixaFisica() {
        Leitura.ble("T1", "Z", 1, 10L, "L1");
    }

    @Test(expected = IllegalArgumentException.class)
    public void leituraRecusaCapturaDepoisDoRecebimento() {
        new Leitura("T1", "Z", -70, 11L, 10L, "L1", Tecnologia.BLE);
    }

    @Test
    public void politicasPadraoEValidacoesDeJanelaSaoEstaveis() {
        PoliticaSessao padrao = PoliticaSessao.padrao();
        assertEquals(45_000L, padrao.toleranciaEmendaMs());
        assertTrue(padrao.abrirSomenteComCatalogo());
        assertFalse(padrao.permitirSobreposicao());
        assertEquals(30_000L, padrao.intervaloAmostragemInventarioMs());
        assertEquals(120_000L, padrao.atrasoMaximoAceitoDeAmostraMs());
        assertEquals(0L, PoliticaSessao.semEmenda().toleranciaEmendaMs());
    }

    @Test(expected = IllegalArgumentException.class)
    public void politicaRecusaAmostragemAbaixoDeUmSegundo() {
        new PoliticaSessao(0L, true, false, 999L, 0L);
    }

    @Test
    public void zonaPadraoEClassificacaoRSSIRespeitamHisterese() {
        ZonaConfig sala = ZonaConfig.padraoRecinto("salao", "Salao");
        assertEquals(-68, sala.rssiEntrada());
        assertEquals(-84, sala.rssiSaida());
        assertEquals(-95, sala.rssiPiso());
        assertEquals(16, sala.larguraBandaDb());
        assertTrue(sala.ehArea());
        assertEquals(ClasseSinal.DENTRO, sala.classificar(-68));
        assertEquals(ClasseSinal.FAIXA, sala.classificar(-84));
        assertEquals(ClasseSinal.FORA, sala.classificar(-90));
        assertEquals(ClasseSinal.RUIDO, sala.classificar(-96));
        assertEquals(ClasseSinal.RUIDO, sala.classificar(null));

        ZonaConfig ponto = ZonaConfig.padraoPonto("caixa", "Caixa");
        assertFalse(ponto.ehArea());
        assertEquals(ZonaConfig.TIPO_PONTO, ponto.tipo());
    }

    @Test(expected = IllegalArgumentException.class)
    public void zonaRecusaHistereseInvertida() {
        zona(-84, -84, -95, 3, 6_000L, 2, 16_000L, 45_000L, false, 600_000L);
    }

    @Test(expected = IllegalArgumentException.class)
    public void zonaRecusaMargemMenorQueSeisDb() {
        zona(-68, -73, -95, 3, 6_000L, 2, 16_000L, 45_000L, false, 600_000L);
    }

    @Test(expected = IllegalArgumentException.class)
    public void zonaRecusaPisoAcimaDoLimiarDeSaida() {
        zona(-68, -84, -80, 3, 6_000L, 2, 16_000L, 45_000L, false, 600_000L);
    }

    @Test(expected = IllegalArgumentException.class)
    public void zonaRecusaEntradaOuSaidaSemVotos() {
        zona(-68, -84, -95, 0, 6_000L, 2, 16_000L, 45_000L, false, 600_000L);
    }

    @Test(expected = IllegalArgumentException.class)
    public void zonaRecusaPerdaAntesDaConfirmacaoDeSaida() {
        zona(-68, -84, -95, 3, 6_000L, 2, 16_000L, 16_000L, false, 600_000L);
    }

    @Test(expected = IllegalArgumentException.class)
    public void zonaRecusaFechamentoInferidoAnteriorAJanelaDePerda() {
        zona(-68, -84, -95, 3, 6_000L, 2, 16_000L, 45_000L, true, 45_000L);
    }

    @Test
    public void periodoUsaJanelaInicioInclusivoEFimExclusivo() {
        PeriodoOperacao periodo = new PeriodoOperacao("ALMOCO", "Almoco", 11 * 60, 14 * 60,
                45 * MINUTO, null, 60, true);
        long inicio = FormatadorTempo.deMinutoDoDia(11 * 60, System.currentTimeMillis());
        long fim = FormatadorTempo.deMinutoDoDia(14 * 60, inicio);

        assertTrue(periodo.contem(inicio));
        assertFalse(periodo.contem(fim));
        assertEquals(45 * MINUTO, periodo.limiteResidenciaMs());
    }

    @Test
    public void periodoDeMadrugadaRetornaJanelaQueComecaNoDiaAnterior() {
        PeriodoOperacao periodo = new PeriodoOperacao("NOITE", "Noite", 20 * 60, 60,
                60 * MINUTO, null, 40, true);
        long depoisDaMeiaNoite = FormatadorTempo.deMinutoDoDia(30, System.currentTimeMillis());
        long[] janela = periodo.janelaEm(depoisDaMeiaNoite);

        assertTrue(periodo.contem(depoisDaMeiaNoite));
        assertTrue(janela[0] < depoisDaMeiaNoite);
        assertTrue(janela[1] > depoisDaMeiaNoite);
        assertEquals(5 * 60 * MINUTO, janela[1] - janela[0]);
    }

    @Test(expected = IllegalArgumentException.class)
    public void periodoRecusaInicioIgualAoFim() {
        new PeriodoOperacao("DIA", "Dia", 600, 600, MINUTO, null, 1, true);
    }

    @Test
    public void agendaEscolhePrimeiroPeriodoSobrepostoEListaConflito() {
        PeriodoOperacao primeiro = new PeriodoOperacao("A", "Primeiro", 600, 900,
                45 * MINUTO, null, 20, true);
        PeriodoOperacao segundo = new PeriodoOperacao("B", "Segundo", 720, 960,
                75 * MINUTO, null, 30, true);
        AgendaPeriodos agenda = new AgendaPeriodos().adicionar(primeiro).adicionar(segundo);
        long meioDia = FormatadorTempo.deMinutoDoDia(12 * 60, System.currentTimeMillis());

        assertSame(primeiro, agenda.vigenteEm(meioDia));
        assertEquals(1, agenda.sobreposicoes().size());
        assertTrue(agenda.sobreposicoes().get(0).contains("vale Primeiro"));
        AgendaPeriodos agendaDaZona = new AgendaPeriodos().adicionar(new PeriodoOperacao(
                "Z", "Salao", 600, 900, 45 * MINUTO, "SALAO", 20, true));
        assertNull(agendaDaZona.vigenteEm(meioDia, "OUTRA_ZONA"));
    }

    @Test
    public void inventarioSeparaPendentesMasIncluiNoTotalPresente() {
        Sessao emCurso = sessao("S1", 0L);
        Sessao pendente = sessao("S2", 0L);
        pendente.suspenderPorPerdaDeSinal(1_000L);
        Inventario inventario = new Inventario(2_000L, "SALAO", 1, 1, Arrays.asList(emCurso, pendente));

        assertEquals(2, inventario.presentes());
        assertEquals(1, inventario.emCurso());
        assertEquals(1, inventario.pendentesDeConfirmacao());
        assertEquals(0.5, inventario.ocupacaoFracao(4), 0.0);
        assertEquals(0, Inventario.vazio(0L, "SALAO").acimaDe(0L));
    }

    @Test
    public void sessaoDistingueDuracaoCivilObservadaEEstadoSuspeito() {
        Sessao sessao = sessao("S1", 1_000L);
        sessao.suspenderPorPerdaDeSinal(2_000L);
        sessao.retomar(5_000L);

        assertEquals(4_000L, sessao.duracaoMs(5_000L));
        assertEquals(3_000L, sessao.tempoCegoMs());
        assertEquals(1_000L, sessao.duracaoObservadaMs(5_000L));
        assertTrue(sessao.estaSuspeita(5_000L));
    }

    private static ZonaConfig zona(int entrada, int saida, int piso, int votosEntrada,
            long janelaEntrada, int votosSaida, long janelaSaida, long janelaPerda,
            boolean inferido, long janelaInferida) {
        return new ZonaConfig("Z", "Zona", ZonaConfig.TIPO_AREA, entrada, saida, piso, votosEntrada,
                janelaEntrada, votosSaida, janelaSaida, 20_000L, janelaPerda, inferido, janelaInferida,
                3 * 60 * MINUTO);
    }

    private static Sessao sessao(String id, long entrada) {
        return new Sessao(id, id, "SALAO", UnidadeSessao.MESA, id, entrada,
                Confianca.ESTREITA, "teste");
    }
}
