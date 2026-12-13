// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Espelho em JUnit das promessas provadas na bancada (ferramentas/
 * ReplayBancada.java). O replay roda sem Android e sem Gradle; esta classe roda
 * na esteira a cada push, para que ninguem amoleca uma janela de histerese sem
 * quebrar um teste.
 *
 * Casos espelhados: A (oscilacao), B (saida real), C (silencio), D (inferencia),
 * E (emenda), F (passante), H (lei de Little), I (alertas), J (equacao 4.5),
 * K (operador), L (catalogo).
 */
public class MotorResidenciaBancadaTest {

    private static final int FORTE = -58;
    private static final int FRACO = -92;
    private static final long S = 1_000L;
    private static final long MIN = 60_000L;

    /** Hoje as 11:30 no fuso da maquina: dentro do turno de almoco. */
    private static final long BASE = FormatadorTempo.deMinutoDoDia(11 * 60 + 30, System.currentTimeMillis());

    // ------------------------------------------------------------------ A

    @Test
    public void oscilacaoMomentaneaNaoMarcaSaida() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("MESA01", 0, 20_000L);
        b.amostra("MESA01", "SALAO", FRACO, 22_000L);
        b.forte("MESA01", 24_000L, 40_000L);

        assertEquals(1, b.contar(TipoTransicao.ENTRADA));
        assertEquals("saida falsa em oscilacao de 2 s", 0, b.contar(TipoTransicao.SAIDA));
        assertEquals(1, b.motor.abertas().size());
        assertEquals(EstadoPresenca.PRESENTE, b.rastreador("MESA01", "SALAO").estado());
    }

    // ------------------------------------------------------------------ B

    @Test
    public void saidaRealUsaOUltimoAvistamentoForteComoInstante() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("MESA01", 0, 30_000L);
        for (long t = 32_000L; t <= 48_000L; t += 2_000L) {
            b.amostra("MESA01", "SALAO", FRACO, t);
        }

        Transicao saida = b.ultima("MESA01", "SALAO", TipoTransicao.SAIDA);
        assertNotNull(saida);
        assertEquals(BASE + 30_000L, saida.instanteFato());
        assertEquals(16_000L, saida.atrasoConfirmacaoMs());
        assertEquals(Confianca.ESTREITA, saida.confianca());
        assertEquals(30_000L, b.fechada("MESA01").duracaoMs(BASE + 60_000L));
    }

    // ------------------------------------------------------------------ C

    @Test
    public void silencioNuncaInventaSaida() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("MESA01", 0, 20_000L);
        b.silencioAte(70_000L);

        assertEquals(1, b.contar(TipoTransicao.PERDA));
        assertEquals("silencio nao e prova de saida", 0, b.contar(TipoTransicao.SAIDA));
        assertEquals(EstadoSessao.AGUARDANDO_CONFIRMACAO, b.motor.sessaoDaTag("MESA01").estado());
        Inventario inv = b.motor.inventarioAtual(BASE + 70_000L, "SALAO");
        assertEquals(1, inv.presentes());
        assertEquals(0, inv.emCurso());
        assertEquals(1, inv.pendentesDeConfirmacao());
    }

    // ------------------------------------------------------------------ D

    @Test
    public void fechamentoInferidoSoExisteQuandoLigadoEFicaForaDaMedia() {
        Bancada desligado = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        desligado.forte("MESA01", 0, 20_000L);
        desligado.silencioAte(700_000L);
        assertEquals("com a politica desligada o app nao chuta", 0, desligado.contar(TipoTransicao.SAIDA));
        assertTrue("a sessao continua pedindo o operador", desligado.motor.abertas().size() == 1);

        Bancada ligado = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao")
                .comFechamentoInferido(true, 600_000L));
        ligado.forte("MESA01", 0, 20_000L);
        ligado.silencioAte(700_000L);

        assertEquals(1, ligado.contar(TipoTransicao.SAIDA));
        Sessao chutada = ligado.fechada("MESA01");
        assertEquals(Confianca.INFERIDA, chutada.confiancaSaida());
        assertTrue(chutada.estaSuspeita(BASE + 1_200_000L));
        assertEquals(0, EstatisticaResidencia.resumo(ligado.ouvidor.fechadas(), BASE, BASE + 1_200_000L, 60)
                .visitas());
        assertEquals(1, EstatisticaResidencia.resumoInclusiveInferidas(ligado.ouvidor.fechadas(), BASE,
                BASE + 1_200_000L, 60).visitas());
        assertEquals(1, EstatisticaResidencia.resumo(ligado.ouvidor.fechadas(), BASE, BASE + 1_200_000L, 60)
                .excluidasInferidas());
    }

    // ------------------------------------------------------------------ E

    @Test
    public void reentradaRapidaEmendaEUnaUmaUnicaVisita() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("MESA01", 0, 30_000L);
        for (long t = 32_000L; t <= 46_000L; t += 2_000L) {
            b.amostra("MESA01", "SALAO", FRACO, t);
        }
        assertEquals(1, b.contar(TipoTransicao.SAIDA));
        b.forte("MESA01", 50_000L, 60_000L);

        Sessao atual = b.motor.sessaoDaTag("MESA01");
        assertEquals(1, b.motor.abertas().size());
        assertSame("a visita emendada e a mesma visita, nao uma segunda pessoa",
                b.ouvidor.fechadas().get(0), atual);
        assertEquals(1, b.motor.contadorEmendas());
        assertEquals(1, b.ouvidor.abertas().size());
        assertEquals(1, b.ouvidor.emendadas().size());
        assertEquals(1, atual.contadorEmendas());
        assertEquals(EstadoSessao.EM_CURSO, atual.estado());
        long buraco = atual.tempoEmendaCegoMs();
        assertTrue("a emenda cobra o trecho entre a saida retractada e a reafirmacao", buraco > 0L);
        assertEquals("regra D6: a saida retractada (BASE+30s) e a reafirmacao (BASE+50s) deixam 20 s",
                20_000L, buraco);
        assertEquals("regra D6: o buraco de emenda e tempo cego, nao tempo observado", buraco,
                atual.tempoCegoMs());
        assertEquals("regra D6: o unico segundo fora dos termos e o buraco que a maquina declarou",
                buraco, atual.duracaoMs(BASE + 60_000L) - atual.somaSegmentosMs(BASE + 60_000L));
    }

    // ------------------------------------------------------------------ F

    @Test
    public void passanteNaoAbreSessao() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"), 1_000L);
        for (long t = 0; t <= 3_000L; t += 1_000L) {
            b.amostra("PASSANTE", "SALAO", FORTE, t);
        }
        for (long t = 4_000L; t <= 6_000L; t += 1_000L) {
            b.amostra("PASSANTE", "SALAO", FRACO, t);
        }

        assertEquals(0, b.contar(TipoTransicao.ENTRADA));
        assertEquals(0, b.motor.abertas().size());
        assertEquals(EstadoPresenca.AUSENTE, b.rastreador("PASSANTE", "SALAO").estado());
    }

    @Test
    public void amostraComMaisDeDoisMinutosDeAtrasoERejeitadaMasNaFronteiraEProcessada() {
        Bancada atrasada = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        Leitura velha = new Leitura("MESA01", "SALAO", FORTE, BASE, BASE + 120_001L,
                "balcao", Tecnologia.BLE);

        assertTrue(atrasada.motor.registrar(velha).isEmpty());
        assertEquals(1L, atrasada.motor.contadorRejeitadas());
        assertTrue(atrasada.motor.abertas().isEmpty());

        Bancada noLimite = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        Leitura limite = new Leitura("MESA01", "SALAO", FORTE, BASE, BASE + 120_000L,
                "balcao", Tecnologia.BLE);
        assertTrue(noLimite.motor.registrar(limite).isEmpty());
        assertEquals(0L, noLimite.motor.contadorRejeitadas());
        assertEquals(1L, noLimite.motor.contadorLeituras());
    }

    @Test
    public void proximoIdLocalNaoRepeteVisitasJaRecompostas() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.motor.registrarIdVisto("S41");

        b.motor.marcarEntradaManual("MESA01", "SALAO", BASE);

        assertEquals("S42", b.motor.sessaoDaTag("MESA01").idLocal());
    }

    // ------------------------------------------------------------------ H

    @Test
    public void leiDeLittleFechaComONumeroMedido() {
        List<Sessao> sessoes = new ArrayList<Sessao>();
        for (int i = 0; i < 40; i++) {
            long entrada = BASE + i * 3 * MIN;
            Sessao s = new Sessao("H" + i, "H" + i, "SALAO", UnidadeSessao.MESA, "H" + i, entrada,
                    Confianca.ESTREITA, "teste");
            s.mudarParaZona("SALAO", "Salao", entrada);
            s.fechar(entrada + 30 * MIN, Confianca.ESTREITA, "teste");
            sessoes.add(s);
        }

        ResumoTurno r = EstatisticaResidencia.resumo(sessoes, BASE + 40 * MIN, BASE + 100 * MIN, 60);
        assertEquals(20.0, r.vazaoPorHora(), 0.01);
        assertEquals(30 * MIN, r.mediaMs(), 1_000.0);
        assertEquals(10.0, r.serie().media(), 1e-9);
        assertEquals(10, r.serie().pico());
        assertEquals(1.0, r.fatorLittle(), 1e-9);
        assertTrue(r.vereditoLittle(), r.vereditoLittle().startsWith("consistente"));
    }

    @Test
    public void serieDeOcupacaoNaoInventaMesa() {
        Sessao s = new Sessao("X", "X", "SALAO", UnidadeSessao.MESA, "X", BASE, Confianca.ALTA, "teste");
        s.fechar(BASE + 10 * MIN, Confianca.ALTA, "teste");
        SerieOcupacao serie = SerieOcupacao.de(java.util.Collections.singletonList(s), BASE - 5 * MIN,
                BASE + 15 * MIN);
        assertEquals(1, serie.pico());
        assertEquals(0, serie.contagemEm(BASE - 5 * MIN));
        assertEquals(1, serie.contagemEm(BASE + 5 * MIN));
        assertEquals(0, serie.contagemEm(BASE + 15 * MIN));
        assertEquals(10 * MIN, serie.integralPessoaMs());
    }

    // ------------------------------------------------------------------ I

    @Test
    public void alertaDisparaUmaVezPorNivelESeResolveQuandoAMesaVira() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("MESA01", 0, 20_000L);

        AgendaPeriodos agenda = new AgendaPeriodos().adicionar(PeriodoOperacao.almocoPadrao());
        AvaliadorAlerta avaliador = new AvaliadorAlerta(RegraAlerta.padrao(), agenda, 30 * MIN);
        Map<String, Long> tetos = new LinkedHashMap<String, Long>();
        tetos.put("SALAO", 3 * MIN * 60L);

        List<String> codigos = new ArrayList<String>();
        for (long t = 22_000L; t <= 3 * 60 * MIN; t += 30_000L) {
            b.amostra("MESA01", "SALAO", FORTE, t);
            for (Alerta a : avaliador.avaliar(b.motor.inventarioAtual(BASE + t, "SALAO"), BASE + t, tetos)
                    .disparados) {
                codigos.add(a.codigoRegra());
            }
        }

        assertEquals(codigos.toString(), 3, codigos.size());
        assertEquals(1, contagem(codigos, "AVISO_MESA"));
        assertEquals(1, contagem(codigos, "CRITICO_MESA"));
        assertEquals(1, contagem(codigos, "EXTREMO_MESA"));
        assertEquals(3, avaliador.abertos().size());

        b.silencioAte(3 * 60 * MIN + 5_000L);
        b.marcarSaidaManual("MESA01", 3 * 60 * MIN + 10_000L);
        long depois = BASE + 3 * 60 * MIN + 40_000L;
        assertEquals(3, avaliador
                .avaliar(b.motor.inventarioAtual(depois, "SALAO"), depois, tetos).resolvidos.size());
    }

    @Test
    public void alertaDeSessaoRetomaDoRelogioPausadoEnquantoDuracaoCivilContinua() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.motor.marcarEntradaManual("MESA01", "SALAO", BASE);
        Sessao sessao = b.motor.sessaoDaTag("MESA01");
        RegraAlerta aviso = new RegraAlerta("AVISO_TESTE", "Aviso", RegraAlerta.ALVO_SESSAO, null,
                NivelAlerta.AVISO, 0L, false, false, 0L, 0, true);
        AvaliadorAlerta avaliador = new AvaliadorAlerta(Collections.singletonList(aviso),
                new AgendaPeriodos(), 30 * MIN);
        Map<String, Long> tetos = new LinkedHashMap<String, Long>();
        tetos.put("SALAO", Long.valueOf(100_000L));

        assertTrue(avaliador.avaliar(b.motor.inventarioAtual(BASE + 60_000L, null), BASE + 60_000L, tetos,
                b.motor.pausasAlertas(BASE + 60_000L), b.motor.pausasDesdeUltimoSinal(BASE + 60_000L))
                .disparados.isEmpty());
        assertTrue(b.motor.dormir(BASE + 60_000L));
        long duranteSono = BASE + 110_000L;
        AvaliadorAlerta.Resultado durante = avaliador.avaliar(b.motor.inventarioAtual(duranteSono, null),
                duranteSono, tetos, b.motor.pausasAlertas(duranteSono), b.motor.pausasDesdeUltimoSinal(duranteSono));
        assertTrue("o sono nao deve adiantar o limiar temporal", durante.disparados.isEmpty());
        assertTrue(b.motor.acordar(duranteSono));

        long antesDoLimiar = BASE + 129_999L;
        assertTrue(avaliador.avaliar(b.motor.inventarioAtual(antesDoLimiar, null), antesDoLimiar, tetos,
                b.motor.pausasAlertas(antesDoLimiar), b.motor.pausasDesdeUltimoSinal(antesDoLimiar))
                .disparados.isEmpty());
        long noLimiar = BASE + 130_000L;
        AvaliadorAlerta.Resultado retomado = avaliador.avaliar(b.motor.inventarioAtual(noLimiar, null), noLimiar,
                tetos, b.motor.pausasAlertas(noLimiar), b.motor.pausasDesdeUltimoSinal(noLimiar));

        assertEquals(1, retomado.disparados.size());
        assertEquals(80_000L, retomado.disparados.get(0).observadoMs());
        assertEquals("a visita continua contando todo o tempo civil, inclusive o sono",
                130_000L, sessao.duracaoMs(noLimiar));
    }

    @Test
    public void dormirMantemPresencaBloqueiaAcoesEReabreRelogiosAoAcordar() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.motor.marcarEntradaManual("MESA01", "SALAO", BASE);
        Sessao sessao = b.motor.sessaoDaTag("MESA01");
        long inicioSono = BASE + S;
        long acordarEm = BASE + 5 * MIN;

        assertTrue(b.motor.dormir(inicioSono));
        assertTrue(b.motor.estaDormindo());
        assertTrue(b.motor.inspecionarTempo(acordarEm).isEmpty());
        assertTrue(b.motor.registrar(Leitura.ble("MESA01", "SALAO", FORTE, BASE + 2 * MIN, "balcao")).isEmpty());
        assertEquals(EstadoSessao.EM_CURSO, sessao.estado());
        assertEquals(1, b.motor.inventarioAtual(acordarEm, "SALAO").presentes());
        assertEquals(5 * MIN, sessao.duracaoMs(acordarEm));
        assertEquals(1, b.ouvidor.transicoes().size());

        boolean saidaBloqueada = false;
        try {
            b.motor.marcarSaidaManual("MESA01", acordarEm);
        } catch (IllegalStateException e) {
            saidaBloqueada = e.getMessage().contains("modo dormir");
        }
        assertTrue("a unica transicao do operador permitida e acordar", saidaBloqueada);
        assertTrue(b.motor.acordar(acordarEm));
        assertFalse(b.motor.estaDormindo());
        assertTrue(b.motor.inspecionarTempo(acordarEm).isEmpty());
        assertEquals("o relogio de presenca retoma sem converter o sono em perda",
                EstadoPresenca.PRESENTE, b.rastreador("MESA01", "SALAO").estado());
        assertEquals("a visita pode ser fechada depois de acordar",
                TipoTransicao.SAIDA, b.motor.marcarSaidaManual("MESA01", acordarEm + S).tipo());
    }

    private static int contagem(List<String> lista, String agulha) {
        int n = 0;
        for (String s : lista) {
            if (agulha.equals(s)) {
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ J

    @Test
    public void somaDosSegmentosEExatamenteOTempoDeResidencia() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"), 2_000L,
                ZonaConfig.padraoPonto("BUFFET", "Buffet"));
        for (long t = 0; t <= 100_000L; t += 2_000L) {
            b.amostra("MESA01", "SALAO", FORTE, t);
            if (t >= 20_000L && t <= 40_000L) {
                b.amostra("MESA01", "BUFFET", FORTE, t);
            }
            if (t > 40_000L && t <= 52_000L) {
                b.amostra("MESA01", "BUFFET", FRACO, t);
            }
        }
        for (long t = 102_000L; t <= 116_000L; t += 2_000L) {
            b.amostra("MESA01", "SALAO", FRACO, t);
        }

        Sessao s = b.fechada("MESA01");
        assertNotNull(s);
        long agora = BASE + 200_000L;
        assertEquals(3, s.segmentos().size());
        assertEquals("equacao 4.5: T_res = soma dos termos de etapa", s.duracaoMs(agora),
                s.somaSegmentosMs(agora));
        assertEquals(20_000L, duracaoDe(s, "BUFFET", agora));
        assertEquals(80_000L, duracaoDe(s, "SALAO", agora));
        assertEquals(BASE + 20_000L, s.segmentos().get(1).inicioEm());
    }

    private static long duracaoDe(Sessao s, String codigoZona, long agora) {
        long totalMs = 0L;
        for (SegmentoResidencia seg : s.segmentos()) {
            if (seg.codigoZona().equals(codigoZona)) {
                totalMs += seg.duracaoMs(agora);
            }
        }
        return totalMs;
    }

    // ------------------------------------------------------------------ K

    @Test
    public void operadorFechaOQueODetectorNaoFechou() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("MESA01", 0, 20_000L);
        b.silencioAte(70_000L);
        b.marcarSaidaManual("MESA01", 80_000L);

        Sessao s = b.fechada("MESA01");
        assertEquals(Confianca.MANUAL, s.confiancaSaida());
        assertEquals(BASE + 80_000L, s.saidaEm());
        assertTrue("tempo observado e menor que o total quando houve buraco",
                s.duracaoObservadaMs(BASE + 80_000L) < s.duracaoMs(BASE + 80_000L));
        assertTrue(s.tempoCegoMs() > 0L);
    }

    // ------------------------------------------------------------------ E4: saida depois da recomposicao

    @Test
    public void saidaManualFechaSessaoReAdotadaSemInventarEntradaOuAvistamento() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        Sessao s = new Sessao("S42", "MESA01", "SALAO", UnidadeSessao.MESA, "01", BASE,
                Confianca.ESTREITA, "entrada anterior");
        s.marcarPersistidaEm(Long.valueOf(42L));
        s.mudarParaZona("SALAO", "Salao", BASE);
        s.avistadoEm(BASE + 10 * S);
        b.motor.reAdotar(s, BASE + 20 * S);

        assertNull(b.motor.rastreador("MESA01", "SALAO"));
        assertEquals(0, b.ouvidor.transicoes().size());
        assertEquals(BASE + 10 * S, s.ultimoAvistamentoEm());
        Transicao saida = b.motor.marcarSaidaManual("MESA01", BASE + 30 * S);

        assertEquals(TipoTransicao.SAIDA, saida.tipo());
        assertEquals("MESA01@SALAO", saida.chaveSerie());
        assertEquals(Confianca.MANUAL, saida.confianca());
        assertEquals(Tecnologia.MANUAL, saida.tecnologia());
        assertEquals(BASE + 30 * S, saida.instanteFato());
        assertEquals(BASE + 30 * S, saida.instanteDecisao());
        assertEquals(EstadoSessao.FECHADA, s.estado());
        assertEquals(BASE + 30 * S, s.saidaEm());
        assertEquals(Confianca.MANUAL, s.confiancaSaida());
        assertEquals(BASE + 10 * S, s.ultimoAvistamentoEm());
        assertEquals(Long.valueOf(42L), s.idPersistida());
        assertEquals(30 * S, s.somaSegmentosMs(BASE + 40 * S));
        assertNull(s.segmentoAberto());
        assertEquals(0, b.motor.inventarioAtual(BASE + 30 * S, "SALAO").presentes());
        assertSame(s, b.motor.historicoFechado().get(0));
        assertSame(s, b.ouvidor.fechadas().get(0));
        assertEquals(1, b.ouvidor.transicoes().size());
        assertEquals(0, b.ouvidor.abertas().size());
        assertEquals(EstadoPresenca.AUSENTE, b.rastreador("MESA01", "SALAO").estado());
        assertEquals(1, b.rastreador("MESA01", "SALAO").contadorSaidas());
        assertEquals(TipoTransicao.NENHUMA, b.motor.marcarSaidaManual("MESA01", BASE + 31 * S).tipo());
        assertEquals(1, b.ouvidor.transicoes().size());
        assertEquals(1, b.ouvidor.fechadas().size());
        assertEquals(0, b.motor.contadorDivergencias());
    }

    @Test
    public void saidaReAdotadaPendenteEncerraOTempoCegoSemApagarEstadoAnterior() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        Sessao s = new Sessao("S43", "MESA01", "SALAO", UnidadeSessao.MESA, "01", BASE,
                Confianca.ALTA, "entrada anterior");
        s.mudarParaZona("SALAO", "Salao", BASE);
        s.avistadoEm(BASE + 10 * S);
        s.suspenderPorPerdaDeSinal(BASE + 10 * S);
        s.setObservacao("aguarda revisao");
        b.motor.reAdotar(s, BASE + 20 * S);

        assertTrue(b.motor.inspecionarTempo(BASE + 25 * S).isEmpty());
        assertEquals(EstadoSessao.AGUARDANDO_CONFIRMACAO, s.estado());
        assertEquals(BASE + 10 * S, s.ultimoAvistamentoEm());
        assertEquals(1, b.motor.inventarioAtual(BASE + 25 * S, "SALAO").pendentesDeConfirmacao());
        assertEquals(TipoTransicao.SAIDA, b.motor.marcarSaidaManual("MESA01", BASE + 30 * S).tipo());

        assertEquals(EstadoSessao.FECHADA, s.estado());
        assertEquals(20 * S, s.tempoCegoMs());
        assertEquals(10 * S, s.duracaoObservadaMs(BASE + 30 * S));
        assertEquals(30 * S, s.somaSegmentosMs(BASE + 30 * S));
        assertEquals("aguarda revisao", s.observacao());
        assertEquals(Confianca.ALTA, s.confiancaEntrada());
        assertEquals(Confianca.MANUAL, s.confiancaSaida());
        assertEquals(1, b.ouvidor.transicoes().size());
    }

    @Test
    public void saidaReAdotadaLimpaVotosParciaisEPermiteEmendaComNovasAmostras() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        Sessao s = new Sessao("S44", "MESA01", "SALAO", UnidadeSessao.MESA, "01", BASE,
                Confianca.ESTREITA, "entrada anterior");
        s.mudarParaZona("SALAO", "Salao", BASE);
        b.motor.reAdotar(s, BASE + 20 * S);
        b.motor.registrar(Leitura.ble("MESA01", "SALAO", FORTE, BASE + 30 * S, "balcao"));
        RastreadorPresenca r = b.rastreador("MESA01", "SALAO");
        assertEquals(EstadoPresenca.CANDIDATO_ENTRADA, r.estado());
        assertEquals(1, r.votosDentroNaJanela());

        Transicao saida = b.motor.marcarSaidaManual("MESA01", BASE + 31 * S);
        assertEquals(TipoTransicao.SAIDA, saida.tipo());
        assertEquals(1, saida.amostrasDentro());
        assertEquals(EstadoPresenca.AUSENTE, r.estado());
        assertEquals(0, r.votosDentroNaJanela());
        assertEquals(0, r.contadorEntradas());
        assertTrue(b.motor.registrar(Leitura.ble("MESA01", "SALAO", FORTE,
                BASE + 30 * S + 500L, "balcao")).isEmpty());
        assertEquals(1, r.leiturasForaDeOrdem());

        assertTrue(b.motor.registrar(Leitura.ble("MESA01", "SALAO", FORTE, BASE + 32 * S, "balcao")).isEmpty());
        assertTrue(b.motor.registrar(Leitura.ble("MESA01", "SALAO", FORTE, BASE + 35 * S, "balcao")).isEmpty());
        List<Transicao> entrada = b.motor.registrar(Leitura.ble("MESA01", "SALAO", FORTE,
                BASE + 38 * S, "balcao"));
        assertEquals(1, entrada.size());
        assertEquals(TipoTransicao.ENTRADA, entrada.get(0).tipo());
        assertSame(s, b.motor.sessaoDaTag("MESA01"));
        assertEquals(1, s.contadorEmendas());
        assertEquals(S, s.tempoEmendaCegoMs());
        assertEquals(2, s.segmentos().size());
        assertEquals(1, b.ouvidor.emendadas().size());
        assertEquals(2, b.ouvidor.transicoes().size());
    }

    @Test
    public void saidaManualContinuaValendoDepoisDeReconfigurarAZona() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.motor.marcarEntradaManual("MESA01", "SALAO", BASE);
        Sessao s = b.motor.sessaoDaTag("MESA01");
        b.motor.reconfigurarZona(b.area.comLimiares(-67, -85));
        assertNull(b.motor.rastreador("MESA01", "SALAO"));

        assertEquals(TipoTransicao.SAIDA, b.motor.marcarSaidaManual("MESA01", BASE + 10 * S).tipo());
        assertSame(s, b.ouvidor.fechadas().get(0));
        assertEquals(BASE + 10 * S, s.saidaEm());
        assertEquals(0, b.motor.abertas().size());
        assertEquals(0, b.motor.contadorDivergencias());
    }

    @Test
    public void saidaPorMesaFechaReAdotadasSemAfetarOutraMesa() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        Sessao primeira = new Sessao("S50", "MESA01", "SALAO", UnidadeSessao.MESA, "01", BASE,
                Confianca.MANUAL, "entrada");
        Sessao segunda = new Sessao("S51", "MESA02", "SALAO", UnidadeSessao.MESA, "01", BASE,
                Confianca.MANUAL, "entrada");
        Sessao outra = new Sessao("S52", "PASSANTE", "SALAO", UnidadeSessao.MESA, "02", BASE,
                Confianca.MANUAL, "entrada");
        b.motor.reAdotar(primeira, BASE + S);
        b.motor.reAdotar(segunda, BASE + S);
        b.motor.reAdotar(outra, BASE + S);

        List<Transicao> saidas = b.motor.marcarSaidaPorUnidade("01", BASE + 10 * S);
        assertEquals(2, saidas.size());
        assertEquals(TipoTransicao.SAIDA, saidas.get(0).tipo());
        assertEquals(TipoTransicao.SAIDA, saidas.get(1).tipo());
        assertEquals(EstadoSessao.FECHADA, primeira.estado());
        assertEquals(EstadoSessao.FECHADA, segunda.estado());
        assertSame(outra, b.motor.sessaoDaTag("PASSANTE"));
        assertEquals(1, b.motor.abertas().size());
        assertEquals(2, b.ouvidor.transicoes().size());
        assertEquals(0, b.motor.contadorDivergencias());
        assertTrue(b.motor.marcarSaidaPorUnidade("01", BASE + 11 * S).isEmpty());
    }

    @Test
    public void saidaReAdotadaResolveSoOsAlertasDaVisitaEncerrada() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        Sessao primeira = new Sessao("S70", "MESA01", "SALAO", UnidadeSessao.MESA, "01", BASE,
                Confianca.MANUAL, "entrada");
        Sessao segunda = new Sessao("S71", "MESA02", "SALAO", UnidadeSessao.MESA, "02", BASE,
                Confianca.MANUAL, "entrada");
        b.motor.reAdotar(primeira, BASE + S);
        b.motor.reAdotar(segunda, BASE + S);
        Map<String, Long> tetos = new LinkedHashMap<String, Long>();
        tetos.put("SALAO", 3 * 60 * MIN);
        long agora = BASE + 4 * 60 * MIN;
        AvaliadorAlerta anterior = new AvaliadorAlerta(RegraAlerta.padrao(), new AgendaPeriodos(), 30 * MIN);
        assertEquals(6, anterior.avaliar(b.motor.inventarioAtual(agora, null), agora, tetos).disparados.size());
        AvaliadorAlerta restaurado = new AvaliadorAlerta(RegraAlerta.padrao(), new AgendaPeriodos(), 30 * MIN);
        restaurado.restaurar(anterior.abertos());
        assertEquals(0, restaurado.avaliar(b.motor.inventarioAtual(agora, null), agora, tetos).disparados.size());
        assertEquals(6, restaurado.abertos().size());

        assertEquals(TipoTransicao.SAIDA, b.motor.marcarSaidaManual("MESA01", agora + S).tipo());
        AvaliadorAlerta.Resultado resultado = restaurado.avaliar(
                b.motor.inventarioAtual(agora + S, null), agora + S, tetos);
        assertEquals(0, resultado.disparados.size());
        assertEquals(3, resultado.resolvidos.size());
        for (Alerta alerta : resultado.resolvidos) {
            assertEquals("sessao:S70", alerta.identificadorAlvo());
            assertEquals(agora + S, alerta.resolvidoEm());
        }
        assertEquals(3, restaurado.abertos().size());
        for (Alerta alerta : restaurado.abertos()) {
            assertEquals("sessao:S71", alerta.identificadorAlvo());
            assertTrue(alerta.estaAberto());
        }
    }

    /**
     * O que o radio nunca mediu nao pode sair do rastreador como numero. Antes de D46 o campo valia 0,
     * e 0 dBm e a leitura mais forte do mundo: ia para o arquivo como prova de presenca.
     */
    @Test
    public void rastreadorQueNuncaMediuNaoHerdaSinalDeAmostraAusente() {
        ZonaConfig zona = ZonaConfig.padraoRecinto("SALAO", "Salao");
        RastreadorPresenca r = new RastreadorPresenca("MESA01", zona);
        Transicao recusada = r.marcarSaidaManual(BASE);

        assertNull("o rastreador nasceu com um numero: " + recusada.rssiUltimo(), recusada.rssiUltimo());
        assertEquals(TipoTransicao.NENHUMA, recusada.tipo());

        r.registrar(Leitura.ble("MESA01", "SALAO", FORTE, BASE + S, "balcao"));
        assertEquals(Integer.valueOf(FORTE), r.rssiUltimo());

        r.registrar(Leitura.ble("MESA01", "SALAO", null, BASE + 2 * S, "balcao"));
        assertNull("anuncio sem medida nao pode carregar o numero da amostra de antes", r.rssiUltimo());
    }

    @Test
    public void rastreadorSemSessaoEVisitaFechadaReAdotadaNaoInventamSaida() {
        ZonaConfig zona = ZonaConfig.padraoRecinto("SALAO", "Salao");
        RastreadorPresenca r = new RastreadorPresenca("MESA01", zona);
        assertEquals(TipoTransicao.NENHUMA, r.marcarSaidaManual(BASE).tipo());
        r.registrar(Leitura.ble("MESA01", "SALAO", FORTE, BASE + S, "balcao"));
        assertEquals(EstadoPresenca.CANDIDATO_ENTRADA, r.estado());
        assertEquals(TipoTransicao.NENHUMA, r.marcarSaidaManual(BASE + 2 * S).tipo());
        assertEquals(EstadoPresenca.CANDIDATO_ENTRADA, r.estado());
        assertEquals(0, r.contadorSaidas());

        Bancada b = new Bancada(zona);
        Sessao fechada = new Sessao("S60", "MESA01", "SALAO", UnidadeSessao.MESA, "01", BASE,
                Confianca.MANUAL, "entrada");
        fechada.fechar(BASE + S, Confianca.MANUAL, "saida anterior");
        b.motor.reAdotar(fechada, BASE + 2 * S);
        assertEquals(TipoTransicao.NENHUMA, b.motor.marcarSaidaManual("MESA01", BASE + 3 * S).tipo());
        assertNull(b.motor.rastreador("MESA01", "SALAO"));
        assertEquals(0, b.ouvidor.transicoes().size());
        assertEquals(0, b.ouvidor.fechadas().size());
    }

    // ------------------------------------------------------------------ L

    @Test
    public void tagForaDoCatalogoNaoViraVisita() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("TAGSOLTA", 0, 60_000L);

        assertEquals("o radio afirmou presenca", 1, b.contar(TipoTransicao.ENTRADA));
        assertEquals("mas o catalogo barrou: nenhuma visita nasceu", 0, b.ouvidor.abertas().size());
        assertEquals(0, b.motor.abertas().size());
        assertEquals(1, b.motor.contadorAvulsas());
        assertNull(b.motor.sessaoDaTag("TAGSOLTA"));
    }

    @Test
    public void mesaInvalidadaSaiDaMediaMasFicaProvada() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("MESA01", 0, 60_000L);
        Sessao s = b.motor.sessaoDaTag("MESA01");
        long ultimoAvistamento = s.ultimoAvistamentoEm();
        int transicoesAntes = b.ouvidor.transicoes().size();
        assertTrue(b.motor.anularSessao(s.idLocal(), "mesa reservada errada"));

        assertEquals(EstadoSessao.INVALIDA, s.estado());
        assertNotNull(s.observacao());
        assertTrue(s.estaFechada());
        assertEquals(ultimoAvistamento, s.saidaEm());
        assertEquals(Confianca.INFERIDA, s.confiancaSaida());
        assertEquals(s.duracaoMs(BASE + 30 * MIN), s.somaSegmentosMs(BASE + 30 * MIN));
        assertNull(s.segmentoAberto());
        assertFalse(s.estado().contaParaEstatistica());
        assertEquals(0, b.motor.abertas().size());
        assertEquals("anulacao nao inventa transicao de saida", transicoesAntes,
                b.ouvidor.transicoes().size());
        assertEquals("anulacao nao anuncia uma visita fechada", 0, b.ouvidor.fechadas().size());
        ResumoTurno r = EstatisticaResidencia.resumo(java.util.Collections.singletonList(s), BASE,
                BASE + 30 * MIN, 60);
        assertEquals(0, r.visitas());
        assertEquals(1, r.invalidas());
    }

    // ------------------------------------------------------------------ M

    @Test
    public void duasEmendasNaMesmaVisitaSomamOsDoisBuracos() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("MESA01", 0, 30_000L);
        b.fracas("MESA01", "SALAO", 32_000L, 46_000L);
        b.forte("MESA01", 50_000L, 60_000L);
        b.fracas("MESA01", "SALAO", 62_000L, 76_000L);
        b.forte("MESA01", 80_000L, 90_000L);
        Sessao s = b.motor.sessaoDaTag("MESA01");
        b.marcarSaidaManual("MESA01", 100_000L);

        assertEquals(2, b.motor.contadorEmendas());
        assertEquals(2, s.contadorEmendas());
        assertEquals("buraco 1: 50s-30s, buraco 2: 80s-60s", 40_000L, s.tempoEmendaCegoMs());
        assertEquals("as duas emendas sao o unico tempo cego desta visita", 40_000L, s.tempoCegoMs());
        assertEquals(3, s.segmentos().size());
        assertEquals("equacao 4.5 com duas emendas: T_res - termos = buracos",
                s.duracaoMs(BASE + 130_000L) - 40_000L, s.somaSegmentosMs(BASE + 130_000L));
    }

    @Test
    public void emendaVindaDeOutraAreaContinuaSendosAMesmaVisita() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        ZonaConfig varanda = ZonaConfig.padraoRecinto("VARANDA", "Varanda");
        b.motor.adicionarZona(varanda);
        b.forte("MESA01", 0, 30_000L);
        b.fracas("MESA01", "SALAO", 32_000L, 46_000L);
        for (long t = 50_000L; t <= 60_000L; t += 2_000L) {
            b.amostra("MESA01", "VARANDA", FORTE, t);
        }
        for (long t = 62_000L; t <= 76_000L; t += 2_000L) {
            b.amostra("MESA01", "VARANDA", FRACO, t);
        }

        Sessao s = b.fechada("MESA01");
        assertNotNull(s);
        assertEquals("a maquina emenda por tag, nao por zona: a varanda emenda o salao", 1,
                s.contadorEmendas());
        assertEquals(20_000L, s.tempoEmendaCegoMs());
        assertEquals(20_000L, s.tempoCegoMs());
        assertEquals("VARANDA", s.segmentos().get(1).codigoZona());
        assertEquals(BASE + 60_000L, s.saidaEm());
        assertEquals("equacao 4.5 fechada na outra area", 20_000L,
                s.duracaoMs(BASE + 200_000L) - s.somaSegmentosMs(BASE + 200_000L));
    }

    @Test
    public void reafirmacaoComAVisitaAbertaContaEmendaMasNaoCobraBuraco() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.motor.adicionarZona(ZonaConfig.padraoRecinto("VARANDA", "Varanda"));
        b.forte("MESA01", 0, 30_000L);
        for (long t = 32_000L; t <= 42_000L; t += 2_000L) {
            b.amostra("MESA01", "VARANDA", FORTE, t);
        }
        Sessao s = b.motor.sessaoDaTag("MESA01");
        b.marcarSaidaManual("MESA01", 60_000L);

        assertEquals("a segunda afirmacao e contada como emenda", 1, s.contadorEmendas());
        assertEquals("mas nao houve saida entre as duas, entao nao ha buraco", 0L,
                s.tempoEmendaCegoMs());
        assertEquals(0L, s.tempoCegoMs());
        assertEquals("e o termo da area aberta continua sendo o mesmo", 1, s.segmentos().size());
        assertEquals("equacao 4.5 fecha sem sobra", s.duracaoMs(BASE + 60_000L),
                s.somaSegmentosMs(BASE + 60_000L));
    }

    @Test
    public void buracoDeEmendaMisturadoComPerdaRealNaoSomaDuasVezes() {
        Bancada b = new Bancada(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("MESA01", 0, 20_000L);
        b.silencioAte(70_000L);
        b.forte("MESA01", 78_000L, 90_000L);
        b.fracas("MESA01", "SALAO", 92_000L, 106_000L);
        b.forte("MESA01", 110_000L, 120_000L);
        Sessao s = b.motor.sessaoDaTag("MESA01");
        b.marcarSaidaManual("MESA01", 130_000L);

        assertEquals("a saida retractada e a reafirmacao deixam 20 s", 20_000L, s.tempoEmendaCegoMs());
        assertEquals("o buraco de sinal comeca no ultimo avistamento (20 s), nao na decisao (65 s)",
                78_000L, s.tempoCegoMs());
        assertTrue("o buraco de emenda mora dentro do cego, sem se somar a ele duas vezes",
                s.tempoEmendaCegoMs() < s.tempoCegoMs());
        assertEquals(1, s.contadorEmendas());
        assertEquals(2, s.segmentos().size());
        assertEquals("equacao 4.5: a perda fica dentro do termo, so a emenda fica de fora",
                s.duracaoMs(BASE + 130_000L) - s.tempoEmendaCegoMs(),
                s.somaSegmentosMs(BASE + 130_000L));
        assertEquals(20_000L + 58_000L, s.duracaoMs(BASE + 130_000L) - s.duracaoObservadaMs(BASE
                + 130_000L));
        assertTrue(s.estaSuspeita(BASE + 130_000L));
    }

    @Test
    public void relogioViradoParaTrasNaoCobraBuracoNegativo() {
        Sessao s = new Sessao("SINV", "MESA01", "SALAO", UnidadeSessao.MESA, "01", 10_000L,
                Confianca.ESTREITA, "visita para a borda do relogio");
        s.contarBuracoDeEmenda(-1L, 50_000L);
        s.contarBuracoDeEmenda(40_000L, 40_000L);
        s.contarBuracoDeEmenda(50_000L, 40_000L);
        assertEquals("saida inexistente, saida igual e relogio para tras nao abrem buraco", 0L,
                s.tempoEmendaCegoMs());
        assertEquals(0L, s.tempoCegoMs());
        s.contarBuracoDeEmenda(40_000L, 44_500L);
        assertEquals(4_500L, s.tempoEmendaCegoMs());
        assertEquals(4_500L, s.tempoCegoMs());
    }

    // ------------------------------------------------------------------ mundo do teste

    private static final class Bancada {
        final MotorResidencia motor;
        final OuvidorDoMotor.Memoria ouvidor = new OuvidorDoMotor.Memoria();
        final ZonaConfig area;
        final long passoMs;
        long relogio;

        Bancada(ZonaConfig area) {
            this(area, 2_000L);
        }

        Bancada(ZonaConfig area, long passoMs, ZonaConfig... pontos) {
            this.area = area;
            this.passoMs = passoMs;
            this.motor = new MotorResidencia(catalogo(), PoliticaSessao.padrao(), ouvidor);
            motor.adicionarZona(area);
            for (ZonaConfig p : pontos) {
                motor.adicionarZona(p);
            }
            relogio = BASE;
        }

        private static CatalogoTags catalogo() {
            CatalogoTags c = new CatalogoTags();
            c.registrar("MESA01", UnidadeSessao.MESA, "01", "Mesa 01");
            c.registrar("MESA02", UnidadeSessao.MESA, "02", "Mesa 02");
            c.registrar("PASSANTE", UnidadeSessao.COMANDA, "C-9", "Comanda C-9");
            return c;
        }

        void forte(String tag, long desdeDelta, long ateDelta) {
            for (long t = desdeDelta; t <= ateDelta; t += passoMs) {
                amostra(tag, area.codigo(), FORTE, t);
            }
        }

        void fracas(String tag, String zona, long desdeDelta, long ateDelta) {
            for (long t = desdeDelta; t <= ateDelta; t += passoMs) {
                amostra(tag, zona, FRACO, t);
            }
        }

        void amostra(String tag, String zona, int rssi, long deltaMs) {
            long instante = Math.max(relogio, BASE + deltaMs);
            relogio = instante;
            motor.registrar(Leitura.ble(tag, zona, rssi, instante, "balcao"));
            motor.inspecionarTempo(instante);
        }

        void silencioAte(long deltaMs) {
            long alvo = BASE + deltaMs;
            for (long t = relogio + passoMs; t <= alvo; t += passoMs) {
                relogio = t;
                motor.inspecionarTempo(t);
            }
            relogio = Math.max(relogio, alvo);
            motor.inspecionarTempo(relogio);
        }

        void marcarSaidaManual(String tag, long deltaMs) {
            motor.marcarSaidaManual(tag, BASE + deltaMs);
        }

        int contar(TipoTransicao tipo) {
            int n = 0;
            for (Transicao t : ouvidor.transicoes()) {
                if (t.tipo() == tipo) {
                    n++;
                }
            }
            return n;
        }

        Transicao ultima(String tag, String zona, TipoTransicao tipo) {
            Transicao ultima = null;
            for (Transicao t : ouvidor.transicoes()) {
                if (t.tipo() == tipo && t.chaveSerie().equals(tag + "@" + zona)) {
                    ultima = t;
                }
            }
            return ultima;
        }

        RastreadorPresenca rastreador(String tag, String zona) {
            return motor.rastreador(tag, zona);
        }

        Sessao fechada(String tag) {
            for (Sessao s : ouvidor.fechadas()) {
                if (s.codigoTag().equals(tag)) {
                    return s;
                }
            }
            return null;
        }
    }
}
