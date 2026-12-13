// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

public class PlanejadorDeCanalTest {

    @Test
    public void primeiraConferenciaEImediataERespostaSemNovidadeIniciaEmQuinzeMinutos() {
        PlanejadorDeCanal planejador = new PlanejadorDeCanal();
        assertTrue(planejador.horaDeConferir(0L));
        assertEquals(0L, planejador.faltaParaConferirMs(0L));

        planejador.registrarConferencia(0L, false);
        assertEquals(PlanejadorDeCanal.ATRASO_INICIAL_MS, planejador.atrasoAtualMs());
        assertFalse(planejador.horaDeConferir(PlanejadorDeCanal.PISO_ENTRE_CHAMADAS_MS));
        assertTrue(planejador.horaDeConferir(PlanejadorDeCanal.ATRASO_INICIAL_MS));
    }

    @Test
    public void ausenciaDeNovidadeDobraAteUmDiaEUmaNovidadeReiniciaBackoff() {
        PlanejadorDeCanal planejador = new PlanejadorDeCanal();
        long agora = 0L;
        for (int i = 0; i < 12; i++) {
            planejador.registrarConferencia(agora, false);
            agora += Math.max(PlanejadorDeCanal.PISO_ENTRE_CHAMADAS_MS,
                    planejador.atrasoAtualMs());
        }

        assertEquals(PlanejadorDeCanal.ATRASO_MAXIMO_MS, planejador.atrasoAtualMs());
        assertTrue(planejador.estaNoTetoDeAtraso());
        planejador.registrarConferencia(agora, true);
        assertEquals(0, planejador.tentativasSemNovidade());
        assertEquals(PlanejadorDeCanal.ATRASO_INICIAL_MS, planejador.atrasoAtualMs());
    }

    @Test
    public void falhaDeRedeTemTetoDeUmaHoraDiferenteDoTetoSemNovidade() {
        PlanejadorDeCanal planejador = new PlanejadorDeCanal();
        long agora = 0L;
        for (int i = 0; i < 10; i++) {
            planejador.registrarTentativaSemResposta(agora);
            agora += Math.max(PlanejadorDeCanal.PISO_ENTRE_CHAMADAS_MS,
                    planejador.atrasoAtualMs());
        }

        assertEquals(PlanejadorDeCanal.ATRASO_MAXIMO_FALHA_MS, planejador.atrasoAtualMs());
        assertTrue(planejador.atrasoAtualMs() < PlanejadorDeCanal.ATRASO_MAXIMO_MS);
    }

    @Test
    public void pedidoManualFuraBackoffMasRespeitaPisoDeUmMinuto() {
        PlanejadorDeCanal planejador = new PlanejadorDeCanal();
        planejador.registrarConferencia(10_000L, false);

        assertFalse(planejador.pedidoManualLibera(10_000L + 59_999L));
        assertTrue(planejador.pedidoManualLibera(10_000L + 60_000L));
        assertTrue(planejador.pedidoManualLibera(9_000L));
    }

    @Test
    public void relogioQueVoltaParaTrasLiberaConferenciaEEstadoExplicaAtraso() {
        PlanejadorDeCanal planejador = new PlanejadorDeCanal();
        planejador.registrarConferencia(100_000L, false);

        assertTrue(planejador.horaDeConferir(99_000L));
        assertEquals(0L, planejador.faltaParaConferirMs(99_000L));
        assertTrue(planejador.paraExibir().contains("proximo contato em 15 min"));
    }

    // ------------------------------------------------- a janela do canal, e o desfecho do contato

    @Test
    public void enderecoEAtivoEstavelDaReleaseEALeApiDoGithubNaoAparece() {
        String url = PlanejadorDeCanal.enderecoDoManifesto();

        assertEquals("https://github.com/chmulato/caracore-eco/releases/latest/download/latest.json", url);
        assertTrue("so cifrado: " + url, url.startsWith("https://"));
        assertFalse("consulta no endereco seria veiculo de identificador: " + url, url.contains("?"));
        assertFalse("fragmento nao viaja: " + url, url.contains("#"));
        assertFalse("a API limita 60 pedidos por hora por IP: " + url, url.contains("api.github.com"));
        String baixo = url.toLowerCase(java.util.Locale.ROOT);
        assertFalse("nada do aparelho no caminho: " + url,
                baixo.contains("imei") || baixo.contains("token") || baixo.contains("serial"));
        assertEquals("o caminho estavel nao contem versao: " + url, -1, baixo.indexOf("1.0."));
    }

    @Test
    public void contatoQueNaoRespondeUsaOTetoDeUmaHoraDaFalha() {
        PlanejadorDeCanal planejador = new PlanejadorDeCanal();
        long agora = 0L;
        for (int i = 0; i < 10; i++) {
            planejador.registrarResultado(agora, resultado(
                    ResultadoDaConferencia.Estado.SEM_REDE, ResultadoDaConferencia.Assinatura.SEM_RESPOSTA,
                    "o canal nao respondeu (SocketTimeoutException)"));
            agora += Math.max(PlanejadorDeCanal.PISO_ENTRE_CHAMADAS_MS, planejador.atrasoAtualMs());
        }

        assertEquals(PlanejadorDeCanal.ATRASO_MAXIMO_FALHA_MS, planejador.atrasoAtualMs());
        assertTrue("o teto da falha nao e o do dia inteiro",
                planejador.atrasoAtualMs() < PlanejadorDeCanal.ATRASO_MAXIMO_MS);
    }

    @Test
    public void canalSemAnuncioEAparelhoEmDiaDobramAteODia() {
        PlanejadorDeCanal semAnuncio = new PlanejadorDeCanal();
        PlanejadorDeCanal emDia = new PlanejadorDeCanal();
        long agora = 0L;
        for (int i = 0; i < 12; i++) {
            semAnuncio.registrarResultado(agora, resultado(
                    ResultadoDaConferencia.Estado.CANAL_NAO_PUBLICADO,
                    ResultadoDaConferencia.Assinatura.SEM_RESPOSTA, "o gateway respondeu 404"));
            emDia.registrarResultado(agora, resultado(
                    ResultadoDaConferencia.Estado.JA_ATUALIZADO,
                    ResultadoDaConferencia.Assinatura.CONFERIDA, "o gateway anuncia a versao que ja esta aqui"));
            agora += Math.max(PlanejadorDeCanal.PISO_ENTRE_CHAMADAS_MS, semAnuncio.atrasoAtualMs());
        }

        assertEquals(PlanejadorDeCanal.ATRASO_MAXIMO_MS, semAnuncio.atrasoAtualMs());
        assertTrue(semAnuncio.estaNoTetoDeAtraso());
        assertEquals(PlanejadorDeCanal.ATRASO_MAXIMO_MS, emDia.atrasoAtualMs());
    }

    @Test
    public void novidadeEAnuncioRecusadoVoltamAoAtrasoCurtoPorqueSaoEvento() {
        for (int i = 0; i < 2; i++) {
            boolean recusado = i == 1;
            PlanejadorDeCanal planejador = new PlanejadorDeCanal();
            for (int j = 0; j < 8; j++) {
                planejador.registrarResultado(j * PlanejadorDeCanal.ATRASO_MAXIMO_MS, resultado(
                        ResultadoDaConferencia.Estado.CANAL_NAO_PUBLICADO,
                        ResultadoDaConferencia.Assinatura.SEM_RESPOSTA, "silencio do canal"));
            }
            assertTrue("a cadencia tinha chegado ao teto antes do evento", planejador.estaNoTetoDeAtraso());

            planejador.registrarResultado(0L, recusado
                    ? resultado(ResultadoDaConferencia.Estado.RESPOSTA_INVALIDA,
                            ResultadoDaConferencia.Assinatura.NAO_CONFERIDA, "o anuncio nao e aproveitavel")
                    : resultado(ResultadoDaConferencia.Estado.NOVIDADE,
                            ResultadoDaConferencia.Assinatura.CONFERIDA, "anuncio assinado lido do gateway"));

            assertEquals("evento devolve o atraso ao curto",
                    PlanejadorDeCanal.ATRASO_INICIAL_MS, planejador.atrasoAtualMs());
            assertFalse("o evento tirou a cadencia do teto", planejador.estaNoTetoDeAtraso());
        }
    }

    @Test
    public void registrarResultadoSemResultadoRecusaNomeandoOQueFalta() {
        PlanejadorDeCanal planejador = new PlanejadorDeCanal();
        try {
            planejador.registrarResultado(0L, null);
            fail("registrar um contato que nao aconteceu tem de recusar com nome");
        } catch (RecusaCanal e) {
            assertTrue("a recusa nomeia a dependencia: " + e.getMessage(),
                    e.getMessage().contains("resultado de conferencia"));
            assertEquals("resultado", e.campo());
        }
        assertEquals("a recusa nao mexeu na cadencia", 0L, planejador.atrasoAtualMs());
    }

    /**
     * Montar resultado de conferencia e de pacote: so o {@link ClienteDeCanal} faz
     * isso no produto, e aqui o que interessa e o estado, nao os campos.
     */
    private static ResultadoDaConferencia resultado(ResultadoDaConferencia.Estado estado,
            ResultadoDaConferencia.Assinatura assinatura, String motivo) {
        return new ResultadoDaConferencia(estado, assinatura, null, false, motivo, 0L);
    }
}
