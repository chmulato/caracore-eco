// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;

import org.junit.Test;

/** Cartilha do retrato de visitas, zonas e alertas do painel de gestao. */
public class PainelDeGestaoTest {

    private static final long MIN = 60_000L;
    private static final long HORA = 60 * MIN;
    private static final long AGORA = 12 * HORA;
    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");
    private static final ZonaConfig SALAO = ZonaConfig.padraoRecinto("SALAO", "Salao");
    private static final ZonaConfig BAR = ZonaConfig.padraoRecinto("BAR", "Bar");
    private static final ZonaConfig JARDIM = ZonaConfig.padraoRecinto("JARDIM", "Jardim");
    private static final List<ZonaConfig> ZONAS = Arrays.asList(SALAO, BAR, JARDIM);

    private static Sessao aberta(String id, String zona, long entrada) {
        return new Sessao(id, "TAG-" + id, zona, UnidadeSessao.MESA, id,
                entrada, Confianca.ALTA, "entrada");
    }

    private static Sessao fechada(String id, String zona, long entrada, long saida) {
        Sessao sessao = aberta(id, zona, entrada);
        sessao.fechar(saida, Confianca.ALTA, "saida");
        return sessao;
    }

    private static Alerta alerta(NivelAlerta nivel, String alvo) {
        return new Alerta("regra", "Regra", nivel, alvo, alvo, HORA, HORA, AGORA, false, false);
    }

    private static Set<String> alvos(String... valores) {
        return new HashSet<String>(Arrays.asList(valores));
    }

    private static PainelDeGestao painel(List<Sessao> visitas, List<Alerta> alertas,
            Set<String> alvosComAlerta) {
        return PainelDeGestao.montar(visitas, null, ZONAS, alertas, alvosComAlerta,
                PainelDeGestao.TODAS_AS_ZONAS, UTC, AGORA, 0L, 0L);
    }

    private static PainelDeGestao.Pessoa pessoa(List<PainelDeGestao.Pessoa> pessoas, String codigoTag) {
        for (PainelDeGestao.Pessoa pessoa : pessoas) {
            if (codigoTag.equals(pessoa.codigoTag)) {
                return pessoa;
            }
        }
        throw new AssertionError("pessoa nao encontrada: " + codigoTag);
    }

    @Test
    public void montarSemDadosConstroiPainelVazioSemInventarMedia() {
        PainelDeGestao p = PainelDeGestao.montar(null, null, null, null, null,
                PainelDeGestao.TODAS_AS_ZONAS, UTC, AGORA, 0L, 0L);

        assertNotNull(p);
        assertEquals(0, p.presentesAgora());
        assertEquals(0, p.pessoasAtendidas());
        assertEquals(0, p.alertasAtivos());
        assertEquals("sem visita fechada", p.tempoMedio());
        assertTrue(p.presentes().isEmpty());
        assertTrue(p.historico().isEmpty());
        assertTrue(p.zonas().isEmpty());
        assertFalse(p.temAvisoDeSobra());
    }

    @Test
    public void quatroIndicadoresContamVisitasEAlertasAbertosECalculamMediaDeFechadas() {
        Sessao a = aberta("A", "SALAO", AGORA - HORA);
        Sessao b = aberta("B", "BAR", AGORA - 20 * MIN);
        Sessao c = fechada("C", "SALAO", AGORA - 200 * MIN, AGORA - 180 * MIN);
        Sessao d = fechada("D", "BAR", AGORA - 120 * MIN, AGORA - 80 * MIN);
        Sessao e = fechada("E", "BAR", AGORA - 70 * MIN, AGORA - 10 * MIN);
        Alerta reconhecido = alerta(NivelAlerta.REVISAO, "revisao:B");
        reconhecido.reconhecer(AGORA, "operador");
        Alerta resolvido = alerta(NivelAlerta.CRITICO, "sessao:C");
        resolvido.resolver(AGORA);

        PainelDeGestao p = painel(Arrays.asList(c, b, null, e, a, d),
                Arrays.asList(alerta(NivelAlerta.AVISO, "sessao:A"), reconhecido,
                        alerta(NivelAlerta.AVISO, "ocupacao:SALAO"), resolvido, null), null);

        assertEquals(2, p.presentesAgora());
        assertEquals(5, p.pessoasAtendidas());
        assertEquals(3, p.alertasAtivos());
        assertEquals("40 min", p.tempoMedio());
        assertEquals("40 min", PainelDeGestao.tempoMedioDe(Arrays.asList(c, d, e, a), AGORA));
    }

    @Test
    public void cardIncluiFechadasInferidasMasResumoDoTurnoAsExcluiDoDenominador() {
        Sessao observada = fechada("A", "SALAO", AGORA - 200 * MIN, AGORA - 180 * MIN);
        Sessao inferida = aberta("B", "SALAO", AGORA - HORA);
        inferida.fechar(AGORA, Confianca.INFERIDA, "fechamento inferido");
        List<Sessao> visitas = Arrays.asList(observada, inferida);

        assertEquals("card: 2 visitas fechadas, incluindo a inferida", "40 min",
                painel(visitas, null, null).tempoMedio());

        ResumoTurno resumo = EstatisticaResidencia.resumo(visitas, AGORA - 4 * HORA, AGORA + MIN, 60);
        assertEquals("resumo: somente a visita observada entra no denominador", 1, resumo.visitas());
        assertEquals(20 * MIN, resumo.mediaMs(), 0.0);
        assertEquals(1, resumo.excluidasInferidas());
    }

    @Test
    public void presentesSaoOrdenadosPorPermanenciaENaoPeloTexto() {
        Sessao curta = aberta("A", "SALAO", AGORA - 58 * MIN);
        Sessao intermediaria = aberta("B", "BAR", AGORA - 72 * MIN);
        Sessao longa = aberta("C", "SALAO", AGORA - 2 * HORA);
        CatalogoTags catalogo = new CatalogoTags();
        catalogo.registrar("tag-c", UnidadeSessao.MESA, "C", "  Mesa especial  ");

        PainelDeGestao p = PainelDeGestao.montar(Arrays.asList(curta, longa, intermediaria),
                catalogo, ZONAS, null, null, PainelDeGestao.TODAS_AS_ZONAS, UTC, AGORA, 0L, 0L);

        assertEquals(3, p.presentes().size());
        assertEquals("TAG-C", p.presentes().get(0).codigoTag);
        assertEquals("TAG-B", p.presentes().get(1).codigoTag);
        assertEquals("TAG-A", p.presentes().get(2).codigoTag);
        assertEquals("2 h", p.presentes().get(0).decorrido);
        assertEquals("1h12", p.presentes().get(1).decorrido);
        assertEquals("58 min", p.presentes().get(2).decorrido);
        assertEquals("Mesa especial", p.presentes().get(0).rotulo);
        assertEquals("Salao / mesa C", p.presentes().get(0).onde);
        assertEquals("Mesa especial (Salao / mesa C) normal", p.presentes().get(0).toString());
        assertEquals("B", p.presentes().get(1).rotulo);
        assertTrue(p.presentes().get(0).aberta);
        assertNull(p.presentes().get(0).horaSaida);
        assertEquals("entrou 10:00 | 2 h", p.presentes().get(0).detalhe());
        assertTrue(p.historico().isEmpty());
    }

    @Test
    public void historicoTrazSomenteFechadasPorSaidaRecenteEConservaAvisosAntigos() {
        Sessao antiga = fechada("A", "SALAO", 9 * HORA, 9 * HORA + 30 * MIN);
        Sessao recente = fechada("B", "BAR", 10 * HORA, 11 * HORA);
        Sessao revisada = fechada("C", "SALAO", 8 * HORA, 10 * HORA);
        Sessao presente = aberta("D", "SALAO", 11 * HORA);
        Alerta resolvido = alerta(NivelAlerta.AVISO, "sessao:A");
        resolvido.resolver(AGORA);

        PainelDeGestao p = painel(Arrays.asList(antiga, presente, revisada, recente),
                Arrays.asList(resolvido), alvos("sessao:A", "revisao:C", "sessao:D"));

        assertEquals(1, p.presentes().size());
        assertEquals(3, p.historico().size());
        assertEquals("TAG-B", p.historico().get(0).codigoTag);
        assertEquals("TAG-C", p.historico().get(1).codigoTag);
        assertEquals("TAG-A", p.historico().get(2).codigoTag);
        assertFalse(p.historico().get(0).aberta);
        assertEquals("10:00", p.historico().get(0).horaEntrada);
        assertEquals("11:00", p.historico().get(0).horaSaida);
        assertFalse(p.historico().get(0).comAlerta);
        assertEquals("entrou 10:00 | saiu 11:00 | 1 h", p.historico().get(0).detalhe());
        assertTrue(p.historico().get(1).comAlerta);
        assertTrue(p.historico().get(1).detalhe().endsWith(" | teve aviso"));
        assertTrue(p.historico().get(2).comAlerta);
        assertEquals("entrou 09:00 | saiu 09:30 | 30 min | teve aviso",
                p.historico().get(2).detalhe());
        assertFalse("aviso antigo nao e aviso ativo da visita aberta", p.presentes().get(0).comAlerta);
        assertEquals(0, p.alertasAtivos());
    }

    @Test
    public void emendaApareceNaVisitaReabertaETambemDepoisDeFechada() {
        Sessao sessao = fechada("A", "SALAO", 10 * HORA, 11 * HORA);
        sessao.reabrirParaEmenda(11 * HORA + 5 * MIN);

        PainelDeGestao aberto = painel(Arrays.asList(sessao), null, alvos("sessao:A"));
        PainelDeGestao.Pessoa presente = aberto.presentes().get(0);
        assertEquals(1, presente.emendas);
        assertEquals("entrou 10:00 | 2 h | 1 emenda(s)", presente.detalhe());
        assertFalse(presente.comAlerta);

        sessao.fechar(11 * HORA + 45 * MIN, Confianca.ALTA, "saida definitiva");
        PainelDeGestao fechado = painel(Arrays.asList(sessao), null, alvos("sessao:A"));
        PainelDeGestao.Pessoa historico = fechado.historico().get(0);
        assertEquals(1, historico.emendas);
        assertEquals("entrou 10:00 | saiu 11:45 | 1h45 | 1 emenda(s) | teve aviso",
                historico.detalhe());
        assertEquals(1, aberto.presentesAgora());
        assertEquals(0, fechado.presentesAgora());
    }

    @Test
    public void fusoInformadoMudaRelogiosInclusiveNaViradaDoDiaMasNaoDuracoes() {
        Sessao presente = aberta("A", "SALAO", 75 * MIN);
        Sessao encerrada = fechada("B", "SALAO", 75 * MIN, 165 * MIN);
        List<Sessao> visitas = Arrays.asList(presente, encerrada);
        TimeZone menosTres = TimeZone.getTimeZone("GMT-03:00");
        TimeZone maisCincoEMeia = TimeZone.getTimeZone("GMT+05:30");

        PainelDeGestao oeste = PainelDeGestao.montar(visitas, null, ZONAS, null, null,
                null, menosTres, 180 * MIN, 0L, 0L);
        PainelDeGestao leste = PainelDeGestao.montar(visitas, null, ZONAS, null, null,
                null, maisCincoEMeia, 180 * MIN, 0L, 0L);

        assertEquals("22:15", oeste.presentes().get(0).horaEntrada);
        assertEquals("22:15", oeste.historico().get(0).horaEntrada);
        assertEquals("23:45", oeste.historico().get(0).horaSaida);
        assertEquals("06:45", leste.presentes().get(0).horaEntrada);
        assertEquals("06:45", leste.historico().get(0).horaEntrada);
        assertEquals("08:15", leste.historico().get(0).horaSaida);
        assertEquals("1h45", oeste.presentes().get(0).decorrido);
        assertEquals(oeste.presentes().get(0).decorrido, leste.presentes().get(0).decorrido);
        assertEquals("1h30", oeste.tempoMedio());
        assertEquals(oeste.tempoMedio(), leste.tempoMedio());
    }

    @Test
    public void relogioUsaDeslocamentoDoFusoNoInstanteInclusiveHorarioDeVerao() {
        TimeZone novaYork = TimeZone.getTimeZone("America/New_York");
        long janeiroAoMeioDiaUtc = 1_704_110_400_000L;
        long julhoAoMeioDiaUtc = 1_719_835_200_000L;

        assertEquals("07:00", PainelDeGestao.relogioNoFuso(janeiroAoMeioDiaUtc, novaYork));
        assertEquals("08:00", PainelDeGestao.relogioNoFuso(julhoAoMeioDiaUtc, novaYork));
        assertEquals(PainelDeGestao.relogioNoFuso(janeiroAoMeioDiaUtc, TimeZone.getDefault()),
                PainelDeGestao.relogioNoFuso(janeiroAoMeioDiaUtc, null));
    }

    @Test
    public void resumosPorZonaContamAbertasEFechadasEMediaApenasDasFechadas() {
        List<Sessao> visitas = Arrays.asList(
                aberta("S1", "SALAO", AGORA - 80 * MIN),
                fechada("S2", "SALAO", AGORA - 120 * MIN, AGORA - 100 * MIN),
                fechada("S3", "SALAO", AGORA - 80 * MIN, AGORA - 20 * MIN),
                aberta("B1", "BAR", AGORA - 50 * MIN),
                aberta("B2", "BAR", AGORA - 5 * MIN),
                fechada("B3", "BAR", AGORA - 40 * MIN, AGORA - 10 * MIN));

        PainelDeGestao p = painel(visitas, null, null);

        assertEquals(3, p.presentesAgora());
        assertEquals(6, p.pessoasAtendidas());
        assertEquals("36 min", p.tempoMedio());
        assertEquals(3, p.zonas().size());
        PainelDeGestao.ResumoZona salao = p.zonas().get(0);
        assertEquals("SALAO", salao.codigo);
        assertEquals("Salao", salao.rotulo);
        assertEquals(1, salao.presentes);
        assertEquals(3, salao.visitas);
        assertEquals("40 min", salao.tempoMedio);
        assertEquals("Salao: 1 agora | 3 visita(s) | media 40 min", salao.linha());
        PainelDeGestao.ResumoZona bar = p.zonas().get(1);
        assertEquals("BAR", bar.codigo);
        assertEquals(2, bar.presentes);
        assertEquals(3, bar.visitas);
        assertEquals("30 min", bar.tempoMedio);
        assertEquals("Bar: 2 agora | 3 visita(s) | media 30 min", bar.linha());
        PainelDeGestao.ResumoZona jardim = p.zonas().get(2);
        assertEquals("JARDIM", jardim.codigo);
        assertEquals(0, jardim.presentes);
        assertEquals(0, jardim.visitas);
        assertEquals(PainelDeGestao.SEM_MEDIO, jardim.tempoMedio);
    }

    @Test
    public void filtroDeZonaUsaVisitasDoRecorteEContaSoAlertasDaZonaOuDasVisitas() {
        Sessao presente = aberta("S1", "SALAO", AGORA - HORA);
        Sessao fechada = fechada("S2", "SALAO", AGORA - 2 * HORA, AGORA - HORA);
        Alerta resolvido = alerta(NivelAlerta.CRITICO, "sessao:S1");
        resolvido.resolver(AGORA);
        List<Alerta> alertas = Arrays.asList(
                alerta(NivelAlerta.AVISO, "sessao:S1"),
                alerta(NivelAlerta.REVISAO, "revisao:S2"),
                alerta(NivelAlerta.AVISO, "ocupacao:SALAO"),
                alerta(NivelAlerta.CRITICO, "ocupacao:BAR"),
                alerta(NivelAlerta.CRITICO, "sessao:B1"),
                alerta(NivelAlerta.REVISAO, "revisao:B1"), resolvido);

        // Como no chamador, as visitas ja chegam filtradas; os alertas chegam da casa inteira.
        PainelDeGestao p = PainelDeGestao.montar(Arrays.asList(presente, fechada), null,
                ZONAS, alertas, null, "SALAO", UTC, AGORA, 0L, 0L);

        assertEquals(1, p.zonas().size());
        assertEquals("SALAO", p.zonas().get(0).codigo);
        assertEquals(1, p.presentesAgora());
        assertEquals(2, p.pessoasAtendidas());
        assertEquals("1 h", p.tempoMedio());
        assertEquals(3, p.alertasAtivos());
        assertEquals(PainelDeGestao.ESTADO_ATENCAO, p.presentes().get(0).estado);
        assertEquals("entrou 11:00 | 1 h | aviso ativo", p.presentes().get(0).detalhe());

        PainelDeGestao semZona = PainelDeGestao.montar(Collections.<Sessao>emptyList(), null,
                ZONAS, alertas, null, "INEXISTENTE", UTC, AGORA, 0L, 0L);
        assertTrue(semZona.zonas().isEmpty());
        assertEquals(0, semZona.alertasAtivos());
        assertEquals(PainelDeGestao.SEM_MEDIO, semZona.tempoMedio());
    }

    @Test
    public void estadosTraduzemCadaNivelDeAlertaAtivo() {
        NivelAlerta[] niveis = { NivelAlerta.OK, NivelAlerta.AVISO, NivelAlerta.REVISAO,
                NivelAlerta.CRITICO, NivelAlerta.EXTREMO };
        String[] estados = { PainelDeGestao.ESTADO_NORMAL, PainelDeGestao.ESTADO_ATENCAO,
                PainelDeGestao.ESTADO_ATENCAO, PainelDeGestao.ESTADO_EXCEDIDO,
                PainelDeGestao.ESTADO_EXCEDIDO };
        for (int i = 0; i < niveis.length; i++) {
            Sessao sessao = aberta("A", "SALAO", AGORA - HORA);
            String prefixo = niveis[i] == NivelAlerta.REVISAO ? "revisao:" : "sessao:";
            PainelDeGestao p = painel(Arrays.asList(sessao),
                    Arrays.asList(alerta(niveis[i], prefixo + "A")), null);

            assertEquals("nivel " + niveis[i], estados[i], p.presentes().get(0).estado);
            assertTrue("nivel " + niveis[i], p.presentes().get(0).comAlerta);
            assertTrue(p.presentes().get(0).detalhe().endsWith(" | aviso ativo"));
        }
    }

    @Test
    public void semAlertaFicaNormalOuEmAtencaoQuandoEsperaConfirmacao() {
        Sessao normal = aberta("A", "SALAO", AGORA - HORA);
        Sessao aguardando = aberta("B", "BAR", AGORA - 30 * MIN);
        aguardando.suspenderPorPerdaDeSinal(AGORA - 5 * MIN);
        Alerta resolvido = alerta(NivelAlerta.CRITICO, "sessao:A");
        resolvido.resolver(AGORA);

        PainelDeGestao p = painel(Arrays.asList(normal, aguardando),
                Arrays.asList(resolvido, alerta(NivelAlerta.CRITICO, "sessao:OUTRA")), null);

        assertEquals(PainelDeGestao.ESTADO_NORMAL, pessoa(p.presentes(), "TAG-A").estado);
        assertEquals(PainelDeGestao.ESTADO_ATENCAO, pessoa(p.presentes(), "TAG-B").estado);
        assertFalse(pessoa(p.presentes(), "TAG-A").comAlerta);
        assertFalse(pessoa(p.presentes(), "TAG-B").comAlerta);
    }

    @Test
    public void alertaCriticoPrevaleceSobreAvisoOuRevisaoEmQualquerOrdem() {
        Sessao sessao = aberta("A", "SALAO", AGORA - HORA);
        Alerta aviso = alerta(NivelAlerta.AVISO, "sessao:A");
        Alerta revisao = alerta(NivelAlerta.REVISAO, "revisao:A");
        Alerta critico = alerta(NivelAlerta.CRITICO, "sessao:A");

        PainelDeGestao primeiro = painel(Arrays.asList(sessao), Arrays.asList(aviso, revisao, critico), null);
        PainelDeGestao segundo = painel(Arrays.asList(sessao), Arrays.asList(critico, aviso, revisao), null);

        assertEquals(PainelDeGestao.ESTADO_EXCEDIDO, primeiro.presentes().get(0).estado);
        assertEquals(PainelDeGestao.ESTADO_EXCEDIDO, segundo.presentes().get(0).estado);
        assertTrue(primeiro.presentes().get(0).comAlerta);
    }

    @Test
    public void somenteAbertasNaoFabricamMediaMasFechadaDeDuracaoZeroTemMedida() {
        Sessao a = aberta("A", "SALAO", AGORA - HORA);
        Sessao b = aberta("B", "BAR", AGORA - 10 * MIN);
        PainelDeGestao abertas = painel(Arrays.asList(a, b), null, null);

        assertEquals(PainelDeGestao.SEM_MEDIO, abertas.tempoMedio());
        assertEquals(PainelDeGestao.SEM_MEDIO, abertas.zonas().get(0).tempoMedio);
        assertEquals(PainelDeGestao.SEM_MEDIO, abertas.zonas().get(1).tempoMedio);
        assertEquals(PainelDeGestao.SEM_MEDIO, PainelDeGestao.tempoMedioDe(null, AGORA));

        Sessao zero = fechada("C", "SALAO", AGORA, AGORA);
        PainelDeGestao comFechada = painel(Arrays.asList(a, b, zero), null, null);
        assertEquals("< 1 s", comFechada.tempoMedio());
        assertEquals("< 1 s", comFechada.zonas().get(0).tempoMedio);
    }

    @Test
    public void avisoDeAvulsasEDivergenciasSoEExibidoQuandoHaContagemPositiva() {
        PainelDeGestao limpo = PainelDeGestao.montar(null, null, null, null, null,
                null, UTC, AGORA, 0L, 0L);
        PainelDeGestao soAvulsas = PainelDeGestao.montar(null, null, null, null, null,
                null, UTC, AGORA, 2L, 0L);
        PainelDeGestao soDivergencias = PainelDeGestao.montar(null, null, null, null, null,
                null, UTC, AGORA, 0L, 3L);
        PainelDeGestao ambas = PainelDeGestao.montar(null, null, null, null, null,
                null, UTC, AGORA, 2L, 3L);

        assertFalse(limpo.temAvisoDeSobra());
        assertTrue(soAvulsas.temAvisoDeSobra());
        assertTrue(soDivergencias.temAvisoDeSobra());
        assertTrue(ambas.temAvisoDeSobra());
        assertEquals(2L, soAvulsas.avulsas());
        assertEquals(0L, soAvulsas.divergencias());
        assertEquals(0L, soDivergencias.avulsas());
        assertEquals(3L, soDivergencias.divergencias());
        assertEquals("Registros sem visita no arquivo: 2 | divergencias nesta abertura: 0 | Confira a etiqueta.",
                soAvulsas.avisoDeSobra());
        assertEquals("Registros sem visita no arquivo: 0 | divergencias nesta abertura: 3 | Confira a etiqueta.",
                soDivergencias.avisoDeSobra());
        assertEquals("Registros sem visita no arquivo: 2 | divergencias nesta abertura: 3 | Confira a etiqueta.",
                ambas.avisoDeSobra());
    }

    @Test
    public void linhaDeBalcaoTrazORostoEmCimaEONumeroEmbaixoSemRepetirORelogio() {
        Sessao sentada = aberta("A", "SALAO", AGORA - 75 * MIN);
        Sessao encerrada = fechada("B", "BAR", AGORA - 90 * MIN, AGORA - 30 * MIN);

        PainelDeGestao p = painel(Arrays.asList(sentada, encerrada), null, null);

        PainelDeGestao.Pessoa aberta = p.presentes().get(0);
        assertEquals("A (Salao / mesa A) normal", aberta.toString());
        assertFalse("o rosto nao repete o relogio que ja vem no detalhe: " + aberta.toString(),
                aberta.toString().contains("1h15"));
        assertEquals("A (Salao / mesa A) normal" + System.lineSeparator() + "entrou 10:45 | 1h15",
                aberta.toString() + System.lineSeparator() + aberta.detalhe());

        PainelDeGestao.Pessoa fechada = p.historico().get(0);
        assertEquals("B (Bar / mesa B) normal", fechada.toString());
        assertEquals("B (Bar / mesa B) normal" + System.lineSeparator()
                + "entrou 10:30 | saiu 11:30 | 1 h",
                fechada.toString() + System.lineSeparator() + fechada.detalhe());
    }
}
