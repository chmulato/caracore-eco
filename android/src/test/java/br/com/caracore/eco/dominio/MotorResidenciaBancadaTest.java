package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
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
        Bancada b = new Bancada(ZonaConfig.padraoSalao("SALAO", "Salao"));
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
        Bancada b = new Bancada(ZonaConfig.padraoSalao("SALAO", "Salao"));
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
        Bancada b = new Bancada(ZonaConfig.padraoSalao("SALAO", "Salao"));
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
        Bancada desligado = new Bancada(ZonaConfig.padraoSalao("SALAO", "Salao"));
        desligado.forte("MESA01", 0, 20_000L);
        desligado.silencioAte(700_000L);
        assertEquals("com a politica desligada o app nao chuta", 0, desligado.contar(TipoTransicao.SAIDA));
        assertTrue("a sessao continua pedindo o operador", desligado.motor.abertas().size() == 1);

        Bancada ligado = new Bancada(ZonaConfig.padraoSalao("SALAO", "Salao")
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
        Bancada b = new Bancada(ZonaConfig.padraoSalao("SALAO", "Salao"));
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
        Bancada b = new Bancada(ZonaConfig.padraoSalao("SALAO", "Salao"), 1_000L);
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
        Bancada b = new Bancada(ZonaConfig.padraoSalao("SALAO", "Salao"));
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
        Bancada b = new Bancada(ZonaConfig.padraoSalao("SALAO", "Salao"), 2_000L,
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
        Bancada b = new Bancada(ZonaConfig.padraoSalao("SALAO", "Salao"));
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

    // ------------------------------------------------------------------ L

    @Test
    public void tagForaDoCatalogoNaoViraVisita() {
        Bancada b = new Bancada(ZonaConfig.padraoSalao("SALAO", "Salao"));
        b.forte("TAGSOLTA", 0, 60_000L);

        assertEquals("o radio afirmou presenca", 1, b.contar(TipoTransicao.ENTRADA));
        assertEquals("mas o catalogo barrou: nenhuma visita nasceu", 0, b.ouvidor.abertas().size());
        assertEquals(0, b.motor.abertas().size());
        assertEquals(1, b.motor.contadorAvulsas());
        assertNull(b.motor.sessaoDaTag("TAGSOLTA"));
    }

    @Test
    public void mesaInvalidadaSaiDaMediaMasFicaProvada() {
        Bancada b = new Bancada(ZonaConfig.padraoSalao("SALAO", "Salao"));
        b.forte("MESA01", 0, 60_000L);
        Sessao s = b.motor.sessaoDaTag("MESA01");
        assertTrue(b.motor.anularSessao(s.idLocal(), "mesa reservada errada"));

        assertEquals(EstadoSessao.INVALIDA, s.estado());
        assertNotNull(s.observacao());
        assertFalse(s.estado().contaParaEstatistica());
        assertEquals(0, b.motor.abertas().size());
        ResumoTurno r = EstatisticaResidencia.resumo(java.util.Collections.singletonList(s), BASE,
                BASE + 30 * MIN, 60);
        assertEquals(0, r.visitas());
        assertEquals(1, r.invalidas());
    }

    // ------------------------------------------------------------------ M

    @Test
    public void duasEmendasNaMesmaVisitaSomamOsDoisBuracos() {
        Bancada b = new Bancada(ZonaConfig.padraoSalao("SALAO", "Salao"));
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
        Bancada b = new Bancada(ZonaConfig.padraoSalao("SALAO", "Salao"));
        ZonaConfig varanda = ZonaConfig.padraoSalao("VARANDA", "Varanda");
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
        Bancada b = new Bancada(ZonaConfig.padraoSalao("SALAO", "Salao"));
        b.motor.adicionarZona(ZonaConfig.padraoSalao("VARANDA", "Varanda"));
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
        Bancada b = new Bancada(ZonaConfig.padraoSalao("SALAO", "Salao"));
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
