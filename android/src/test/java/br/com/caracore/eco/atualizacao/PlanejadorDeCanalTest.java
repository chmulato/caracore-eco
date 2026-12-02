package br.com.caracore.eco.atualizacao;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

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
}
