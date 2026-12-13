// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Cartilha da linha dedicada de "operacao em tempo real" (Onda G, Caminho 1).
 *
 * O que ela segura: a linha so promete o que a {@link AgendaPeriodos} do proprio
 * aparelho ja modela (abertura e fechamento de turno, hoje ou amanha); quando
 * falta insumo ela degrada para "dados indisponiveis" com o motivo junto, nunca
 * para uma frase vazia; e quando pedem uma agenda de transacoes futuras, a recusa
 * tem nome em vez de virar silancio.
 *
 * Nenhum caso abre soquete, toca banco ou muda cor de painel: a classe compositora
 * so recebe agenda e relogio. A amarracao estrutural (zero import de Android e de
 * java.net) e conferida por grep, como nas outras cartilhas da casa, nao por
 * assercao sobre o proprio texto.
 */
public class LinhaDeOperacaoTest {

    private static final long MIN = 60_000L;
    private static final long H = 3_600_000L;

    /** O minuto do dia dado, hoje, no fuso da maquina (convencao do MotorResidenciaBancadaTest). */
    private static long am(int hora, int minuto) {
        return FormatadorTempo.deMinutoDoDia(hora * 60 + minuto, System.currentTimeMillis());
    }

    private static AgendaPeriodos almocoEJantar() {
        return AgendaPeriodos.padraoRestaurante();
    }

    // ------------------------------------------------------------------ A

    @Test
    public void dentroDoAlmoco_aLinhaPrometeOFechamentoDoAlmoco() {
        LinhaDeOperacao linha = LinhaDeOperacao.proximaJanela(almocoEJantar(), am(11, 30));

        assertEquals(LinhaDeOperacao.Tipo.PROXIMA_JANELA, linha.tipo());
        assertEquals("fecha em 180 min (Almoco, ate 14:30)", linha.texto());
        assertEquals("ALMOCO.fim", linha.motivo());
        assertEquals(am(14, 30), linha.momentoMs());
        assertFalse(linha.ehDegradacao());
    }

    // ------------------------------------------------------------------ B

    @Test
    public void faltandoUmaHoraParaAbrir_aLinhaPrometeAAertura() {
        LinhaDeOperacao linha = LinhaDeOperacao.proximaJanela(almocoEJantar(), am(10, 0));

        assertEquals(LinhaDeOperacao.Tipo.PROXIMA_JANELA, linha.tipo());
        assertEquals("abre em 60 min (Almoco, 11:00)", linha.texto());
        assertEquals("ALMOCO.inicio", linha.motivo());
    }

    // ------------------------------------------------------------------ C

    @Test
    public void entreTurnos_aLinhaEscolheOAproximoEINaoOMaisProximoDoDia() {
        LinhaDeOperacao linha = LinhaDeOperacao.proximaJanela(almocoEJantar(), am(16, 0));

        assertEquals("abre em 150 min (Jantar, 18:30)", linha.texto());
        assertEquals("JANTAR.inicio", linha.motivo());
    }

    @Test
    public void depoisDoJantar_aProximaFronteiraEAAberturaDeAmanha() {
        long agora = am(23, 0);
        LinhaDeOperacao linha = LinhaDeOperacao.proximaJanela(almocoEJantar(), agora);

        assertEquals(LinhaDeOperacao.Tipo.PROXIMA_JANELA, linha.tipo());
        assertTrue(linha.texto(), linha.texto().startsWith("abre em "));
        assertTrue(linha.texto(), linha.texto().endsWith("(Almoco, 11:00)"));
        assertEquals("ALMOCO.inicio", linha.motivo());
        assertTrue(linha.momentoMs() > agora);
        assertEquals(11 * 60, FormatadorTempo.minutoDoDia(linha.momentoMs()));
    }

    // ------------------------------------------------------------------ D

    @Test
    public void turnoQueAtravessaAMadrugada_aLinhaNaoEscondeOFimDeHoje() {
        AgendaPeriodos virada = new AgendaPeriodos().adicionar(
                new PeriodoOperacao("VIRADA", "Madrugada", 20 * 60, 60, 60 * MIN, null, 40, true));
        long agora = am(23, 0);

        LinhaDeOperacao linha = LinhaDeOperacao.proximaJanela(virada, agora);

        assertEquals(LinhaDeOperacao.Tipo.PROXIMA_JANELA, linha.tipo());
        assertTrue(linha.texto(), linha.texto().endsWith("(Madrugada, ate 01:00)"));
        assertEquals("VIRADA.fim", linha.motivo());
        assertTrue(linha.momentoMs() > agora);
        assertEquals(60, FormatadorTempo.minutoDoDia(linha.momentoMs()));
        long atrasoMs = linha.momentoMs() - agora;
        assertTrue("atraso medido em ms: " + atrasoMs, atrasoMs >= 100 * MIN && atrasoMs <= 140 * MIN);
    }

    @Test
    public void naMadrugadaDoTurnoQueAtravessou_aLinhaAindaMostraOFimQueFalta() {
        AgendaPeriodos virada = new AgendaPeriodos().adicionar(
                new PeriodoOperacao("VIRADA", "Madrugada", 20 * 60, 60, 60 * MIN, null, 40, true));

        LinhaDeOperacao linha = LinhaDeOperacao.proximaJanela(virada, am(0, 30));

        assertTrue(linha.texto(), linha.texto().startsWith("fecha em 30 min"));
        assertEquals("VIRADA.fim", linha.motivo());
    }

    // ------------------------------------------------------------------ E

    @Test
    public void agendaSemNenhumPeriodoAtivo_dizQueNaoHaJanelaFuturaEMPrometeHoraNenhuma() {
        AgendaPeriodos desligada = new AgendaPeriodos()
                .adicionar(new PeriodoOperacao("ALMOCO", "Almoco", 11 * 60, 14 * 60 + 30, 45 * MIN, null, 60, false))
                .adicionar(new PeriodoOperacao("JANTAR", "Jantar", 18 * 60 + 30, 22 * 60 + 30, 75 * MIN, null, 60,
                        false));

        LinhaDeOperacao linha = LinhaDeOperacao.proximaJanela(desligada, am(9, 0));

        assertEquals(LinhaDeOperacao.Tipo.NENHUMA_JANELA, linha.tipo());
        assertEquals("nenhuma janela futura agendada", linha.texto());
        assertEquals(LinhaDeOperacao.SEM_MOMENTO, linha.momentoMs());
        assertTrue(linha.ehDegradacao());
    }

    // ------------------------------------------------------------------ F

    @Test
    public void agendaAusente_degraParaDadosIndisponiveisEExplicaOQueFaltou() {
        LinhaDeOperacao nula = LinhaDeOperacao.proximaJanela(null, am(12, 0));

        assertEquals(LinhaDeOperacao.Tipo.DADOS_INDISPONIVEIS, nula.tipo());
        assertEquals("dados indisponiveis (nenhuma agenda de periodos entregue ao painel)", nula.texto());
        assertEquals(LinhaDeOperacao.SEM_MOMENTO, nula.momentoMs());
    }

    @Test
    public void agendaCadastradaSemPeriodo_naoEConfundidaComNenhumaJanela() {
        LinhaDeOperacao vazia = LinhaDeOperacao.proximaJanela(new AgendaPeriodos(), am(12, 0));

        assertEquals(LinhaDeOperacao.Tipo.DADOS_INDISPONIVEIS, vazia.tipo());
        assertEquals("dados indisponiveis (a agenda nao tem nenhum periodo cadastrado)", vazia.texto());
    }

    @Test
    public void relogioQueNaoChegou_degradaEmVezDeCalcularTurno() {
        assertEquals("dados indisponiveis (o relogio do aparelho nao chegou (instante 0))",
                LinhaDeOperacao.proximaJanela(almocoEJantar(), 0L).texto());
        assertEquals(LinhaDeOperacao.Tipo.DADOS_INDISPONIVEIS,
                LinhaDeOperacao.proximaJanela(almocoEJantar(), -5L).tipo());
    }

    // ------------------------------------------------------------------ G

    @Test
    public void leituraQuebradaDeFora_viraAvisoComOMotivoDaqueleCaso() {
        LinhaDeOperacao linha = LinhaDeOperacao.dadosIndisponiveis("o agregador nao devolveu inventario");

        assertEquals(LinhaDeOperacao.Tipo.DADOS_INDISPONIVEIS, linha.tipo());
        assertEquals("dados indisponiveis (o agregador nao devolveu inventario)", linha.texto());
        assertEquals("o agregador nao devolveu inventario", linha.motivo());
    }

    @Test
    public void motivoVazioNuncaDeixaOLojistaSemFrase() {
        String texto = LinhaDeOperacao.dadosIndisponiveis("   ").texto();

        assertEquals("dados indisponiveis (motivo nao informado)", texto);
        assertTrue(LinhaDeOperacao.dadosIndisponiveis(null).texto().contains("motivo nao informado"));
    }

    // ------------------------------------------------------------------ H

    @Test
    public void pediremAgendaDeTransacoes_aRecusaTemNomeENaoSilancio() {
        LinhaDeOperacao linha = LinhaDeOperacao.semAgendaDeTransacoes();

        assertEquals(LinhaDeOperacao.Tipo.TRANSACAO_NAO_MODELIZADA, linha.tipo());
        assertEquals("o Eco nao modela transacoes agendadas", linha.texto());
        assertTrue("a recusa tem que dizer o que se procurou: " + linha.motivo(),
                linha.motivo().contains("transacao") && linha.motivo().contains("reserva")
                        && linha.motivo().contains("evento"));
        assertFalse("contagem de tabelas nao e frase de tela: envelhece na primeira migracao",
                linha.motivo().matches(".*\\d.*"));
        assertEquals(LinhaDeOperacao.SEM_MOMENTO, linha.momentoMs());
        assertTrue(linha.ehDegradacao());
    }

    // ------------------------------------------------------------------ I

    @Test
    public void nenhumEstadoEscreveTextoVazioNouNull() {
        LinhaDeOperacao[] todos = new LinhaDeOperacao[] {
                LinhaDeOperacao.proximaJanela(almocoEJantar(), am(11, 30)),
                LinhaDeOperacao.proximaJanela(new AgendaPeriodos(), am(11, 30)),
                LinhaDeOperacao.proximaJanela(null, am(11, 30)),
                LinhaDeOperacao.proximaJanela(almocoEJantar(), 0L),
                LinhaDeOperacao.dadosIndisponiveis("x"),
                LinhaDeOperacao.semAgendaDeTransacoes(),
        };
        for (LinhaDeOperacao linha : todos) {
            assertTrue("texto de " + linha.tipo(), linha.texto() != null && !linha.texto().trim().isEmpty());
            assertTrue("motivo de " + linha.tipo(), linha.motivo() != null && !linha.motivo().trim().isEmpty());
            assertFalse("a frase de " + linha.tipo() + " vazou null", linha.texto().contains("null"));
        }
    }

    @Test
    public void aLinhaNaoMudaNemDeCorNemDeContagemEntreDuasChamadas() {
        long agora = am(12, 0);
        LinhaDeOperacao primeira = LinhaDeOperacao.proximaJanela(almocoEJantar(), agora);
        LinhaDeOperacao segunda = LinhaDeOperacao.proximaJanela(almocoEJantar(), agora);

        assertNotSame(primeira, segunda);
        assertEquals(primeira.texto(), segunda.texto());
        assertEquals(primeira.motivo(), segunda.motivo());
        assertEquals(primeira.momentoMs(), segunda.momentoMs());
    }

    // ------------------------------------------------------------------ J

    @Test
    public void faltandoUmSegundoParaAbrir_aLinhaNuncaDizZeroMinutos() {
        long umSegundoAntes = am(11, 0) - 1_000L;
        LinhaDeOperacao linha = LinhaDeOperacao.proximaJanela(almocoEJantar(), umSegundoAntes);

        assertEquals("abre em 1 min (Almoco, 11:00)", linha.texto());
    }

    // ------------------------------------------------------------------ K

    @Test
    public void doisTurnosNaMesmaFronteiraVenceOCadastradoPrimeiro() {
        AgendaPeriodos mesmaFronteira = new AgendaPeriodos()
                .adicionar(new PeriodoOperacao("ABRE_A", "Turma A", 12 * 60, 15 * 60, 45 * MIN, null, 20, true))
                .adicionar(new PeriodoOperacao("ABRE_B", "Turma B", 12 * 60, 16 * 60, 45 * MIN, null, 20, true));

        LinhaDeOperacao linha = LinhaDeOperacao.proximaJanela(mesmaFronteira, am(11, 0));

        assertEquals("ABRE_A.inicio", linha.motivo());
        assertEquals("abre em 60 min (Turma A, 12:00)", linha.texto());
    }

    // ------------------------------------------------------------------ L

    @Test
    public void turnoDeUmaZonaSoEntraNaLinhaGlobalEIssoEumaLimitacaoDeclarada() {
        AgendaPeriodos comZona = new AgendaPeriodos().adicionar(
                new PeriodoOperacao("SALAO_TARDE", "Tarde no salao", 15 * 60, 17 * 60, 45 * MIN, "SALAO", 30, true));

        LinhaDeOperacao linha = LinhaDeOperacao.proximaJanela(comZona, am(14, 0));

        assertEquals("SALAO_TARDE.inicio", linha.motivo());
        assertEquals("abre em 60 min (Tarde no salao, 15:00)", linha.texto());
    }

    // ------------------------------------------------------------------ M

    @Test
    public void linhaSoPrometeNoMaximoAmanhaPorqueAAgendaEDoDia() {
        long agora = am(3, 0);
        LinhaDeOperacao linha = LinhaDeOperacao.proximaJanela(almocoEJantar(), agora);

        assertEquals("abre em 480 min (Almoco, 11:00)", linha.texto());
        assertTrue("janela alem de amanha: " + (linha.momentoMs() - agora),
                linha.momentoMs() - agora <= 25 * H);
    }
}
