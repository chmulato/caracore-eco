package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import org.junit.Test;

public class RelatorioCoberturaTest {

    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");
    private static final long HORA = 3_600_000L;
    private static final long MEIO_MINUTO = 30_000L;

    @Test
    public void distribuicaoDiariaUsaPassagensPorHoraComAmostraIncluindoZero() {
        long referencia = instante(2026, Calendar.MARCH, 4, 12, 0);
        long inicio = referencia - 24 * HORA;
        RelatorioCobertura.Resultado resultado = RelatorioCobertura.bluetoothObservado(Arrays.asList(
                new RelatorioCobertura.AmostraBluetooth(inicio + HORA, 0, 0),
                new RelatorioCobertura.AmostraBluetooth(inicio + 2 * HORA, 2, 2),
                new RelatorioCobertura.AmostraBluetooth(inicio + 3 * HORA, 4, 4),
                new RelatorioCobertura.AmostraBluetooth(inicio + 4 * HORA, 10, 10)),
                RelatorioCobertura.Periodo.DIA, referencia, UTC);

        RelatorioCobertura.DistribuicaoFaixas distribuicao = resultado.distribuicao(UTC);
        assertEquals(24, distribuicao.faixasTotais);
        assertEquals(4, distribuicao.faixasUsadas);
        assertEquals(0, distribuicao.minimo);
        assertEquals(1.5, distribuicao.primeiroQuartil, 0.0001);
        assertEquals(3.0, distribuicao.mediana, 0.0001);
        assertEquals(5.5, distribuicao.terceiroQuartil, 0.0001);
        assertEquals(10, distribuicao.maximo);
        assertEquals(4.0, distribuicao.media, 0.0001);
    }

    @Test
    public void distribuicaoSemanalEMensalExcluiDiaParcialESemAmostra() {
        long segunda = instante(2026, Calendar.MARCH, 2, 0, 0);
        long referencia = segunda + 3 * 24 * HORA + HORA;
        List<RelatorioCobertura.AmostraWifi> amostras = Arrays.asList(
                new RelatorioCobertura.AmostraWifi(segunda + HORA, 2, 20),
                new RelatorioCobertura.AmostraWifi(segunda + 2 * 24 * HORA + HORA, 8, 30),
                new RelatorioCobertura.AmostraWifi(segunda + 3 * 24 * HORA, 100, 40));
        for (RelatorioCobertura.Periodo periodo : Arrays.asList(
                RelatorioCobertura.Periodo.SEMANA, RelatorioCobertura.Periodo.MES)) {
            RelatorioCobertura.DistribuicaoFaixas distribuicao =
                    RelatorioCobertura.wifi(amostras, periodo, referencia, UTC).distribuicao(UTC);
            assertEquals(periodo == RelatorioCobertura.Periodo.SEMANA ? 4 : 5, distribuicao.faixasTotais);
            assertEquals(2, distribuicao.faixasUsadas);
            assertEquals(2, distribuicao.minimo);
            assertEquals(3.5, distribuicao.primeiroQuartil, 0.0001);
            assertEquals(5.0, distribuicao.mediana, 0.0001);
            assertEquals(6.5, distribuicao.terceiroQuartil, 0.0001);
            assertEquals(8, distribuicao.maximo);
            assertEquals(5.0, distribuicao.media, 0.0001);
        }
    }

    @Test
    public void distribuicaoReconheceDiaCompletoComHorarioDeVerao() {
        TimeZone fuso = TimeZone.getTimeZone("America/New_York");
        Calendar calendario = Calendar.getInstance(fuso, Locale.ROOT);
        calendario.clear();
        calendario.set(2026, Calendar.MARCH, 8, 1, 0);
        long amostra = calendario.getTimeInMillis();
        calendario.set(2026, Calendar.MARCH, 9, 12, 0);
        RelatorioCobertura.Resultado resultado = RelatorioCobertura.wifi(Arrays.asList(
                new RelatorioCobertura.AmostraWifi(amostra, 7)),
                RelatorioCobertura.Periodo.MES, calendario.getTimeInMillis(), fuso);

        RelatorioCobertura.DistribuicaoFaixas distribuicao = resultado.distribuicao(fuso);
        assertEquals(1, distribuicao.faixasUsadas);
        assertEquals(7, distribuicao.minimo);
        assertEquals(7.0, distribuicao.mediana, 0.0001);
        assertEquals(7, distribuicao.maximo);
    }

    @Test
    public void distribuicaoSemAmostraOuSomenteDiaParcialFicaIndisponivel() {
        long segunda = instante(2026, Calendar.MARCH, 2, 0, 0);
        RelatorioCobertura.Resultado parcial = RelatorioCobertura.bluetoothObservado(Arrays.asList(
                new RelatorioCobertura.AmostraBluetooth(segunda + HORA, 1, 1)),
                RelatorioCobertura.Periodo.SEMANA, segunda + 2 * HORA, UTC);
        assertFalse(parcial.distribuicao(UTC).temDados());
        RelatorioCobertura.Resultado semAmostras = RelatorioCobertura.bluetooth(null, null,
                RelatorioCobertura.Periodo.DIA, segunda + 2 * HORA, UTC);
        assertFalse(semAmostras.distribuicao(UTC).temDados());
    }

    @Test
    public void semanaEMesNoInicioDoPeriodoRetornamIntervaloVazioSemFalha() {
        long segunda = instante(2026, Calendar.MARCH, 2, 0, 0);
        long inicioDoMes = instante(2026, Calendar.MARCH, 1, 0, 0);
        RelatorioCobertura.Periodo[] periodos = {
                RelatorioCobertura.Periodo.SEMANA, RelatorioCobertura.Periodo.MES
        };
        long[] referencias = {segunda, inicioDoMes};
        for (int i = 0; i < periodos.length; i++) {
            RelatorioCobertura.Resultado[] resultados = {
                    RelatorioCobertura.bluetooth(null, null, periodos[i], referencias[i], UTC),
                    RelatorioCobertura.bluetoothObservado(null, periodos[i], referencias[i], UTC),
                    RelatorioCobertura.wifi(null, periodos[i], referencias[i], UTC)
            };
            for (RelatorioCobertura.Resultado resultado : resultados) {
                assertEquals(referencias[i], resultado.inicio);
                assertEquals(referencias[i], resultado.fim);
                assertTrue(resultado.pontos.isEmpty());
                assertEquals(0, resultado.totalPassagens);
            }
        }
    }

    @Test
    public void diaContaEntradasBluetoothEMediaSoFechadasConfirmadas() {
        long inicio = instante(2026, Calendar.MARCH, 3, 0, 0);
        Sessao confirmada = sessao("ble-1", inicio + 9 * HORA, inicio + 10 * HORA,
                EstadoSessao.FECHADA, Confianca.ALTA);
        Sessao inferida = sessao("ble-2", inicio + 10 * HORA, inicio + 12 * HORA,
                EstadoSessao.FECHADA, Confianca.INFERIDA);
        Sessao aberta = sessao("ble-3", inicio + 11 * HORA, -1L,
                EstadoSessao.EM_CURSO, null);
        Sessao invalida = sessao("ble-4", inicio + 12 * HORA, inicio + 13 * HORA,
                EstadoSessao.INVALIDA, Confianca.ALTA);
        Map<String, Tecnologia> fontes = fontes(confirmada, inferida, aberta, invalida);

        RelatorioCobertura.Resultado resultado = RelatorioCobertura.bluetooth(
                Arrays.asList(confirmada, inferida, aberta, invalida), fontes,
                RelatorioCobertura.Periodo.DIA, inicio + 15 * HORA, UTC);

        assertEquals(24, resultado.pontos.size());
        assertEquals(inicio + 15 * HORA, resultado.fim);
        assertEquals(inicio - 9 * HORA, resultado.inicio);
        assertEquals(3, resultado.totalPassagens);
        assertEquals(1, resultado.visitasNaMedia);
        assertEquals(1, resultado.saidasInferidas);
        assertEquals(HORA, resultado.tempoMedioMs);
        assertEquals(1, pontoNoInstante(resultado, inicio + 9 * HORA).passagens);
        assertEquals(1, pontoNoInstante(resultado, inicio + 9 * HORA).visitasNaMedia);
        assertEquals(1, pontoNoInstante(resultado, inicio + 10 * HORA).saidasInferidas);
        assertEquals(1, pontoNoInstante(resultado, inicio + 11 * HORA).passagens);
        assertFalse(pontoNoInstante(resultado, inicio + 11 * HORA).temTempoMedio());
    }

    @Test
    public void semanaComecaSegundaEMediaERecalculadaSobreTodasAsVisitas() {
        long segunda = instante(2026, Calendar.MARCH, 2, 0, 0);
        Sessao segundaCurta = sessao("a", segunda + HORA, segunda + 2 * HORA,
                EstadoSessao.FECHADA, Confianca.ALTA);
        Sessao tercaLonga = sessao("b", segunda + 25 * HORA, segunda + 29 * HORA,
                EstadoSessao.FECHADA, Confianca.ESTREITA);
        Sessao domingoFora = sessao("c", segunda + 7 * 24 * HORA, segunda + 8 * 24 * HORA,
                EstadoSessao.FECHADA, Confianca.ALTA);

        RelatorioCobertura.Resultado resultado = RelatorioCobertura.bluetooth(
                Arrays.asList(segundaCurta, tercaLonga, domingoFora), fontes(segundaCurta, tercaLonga, domingoFora),
                RelatorioCobertura.Periodo.SEMANA, segunda + 2 * 24 * HORA + 2 * HORA, UTC);

        assertEquals(3, resultado.pontos.size());
        assertEquals(segunda + 2 * 24 * HORA + 2 * HORA, resultado.fim);
        assertEquals(2, resultado.totalPassagens);
        assertEquals(2, resultado.visitasNaMedia);
        assertEquals(2 * HORA + HORA / 2, resultado.tempoMedioMs);
        assertEquals("02/03", resultado.pontos.get(0).rotulo);
        assertEquals(1, resultado.pontos.get(0).passagens);
        assertEquals(1, resultado.pontos.get(1).passagens);
    }

    @Test
    public void mesUsaQuantidadeRealDeDiasEExcluiOutrasFontes() {
        long inicio = instante(2026, Calendar.FEBRUARY, 1, 0, 0);
        Sessao ble = sessao("ble", inicio + 5 * HORA, inicio + 6 * HORA,
                EstadoSessao.FECHADA, Confianca.ALTA);
        Sessao manual = sessao("manual", inicio + 6 * HORA, inicio + 8 * HORA,
                EstadoSessao.FECHADA, Confianca.MANUAL);
        Map<String, Tecnologia> fontes = new HashMap<String, Tecnologia>();
        fontes.put("ble", Tecnologia.BLE);
        fontes.put("manual", Tecnologia.MANUAL);

        RelatorioCobertura.Resultado resultado = RelatorioCobertura.bluetooth(
                Arrays.asList(ble, manual), fontes, RelatorioCobertura.Periodo.MES,
                inicio + 27 * 24 * HORA + 23 * HORA, UTC);

        assertEquals(28, resultado.pontos.size());
        assertEquals(1, resultado.totalPassagens);
        assertEquals(1, resultado.visitasNaMedia);
    }

    @Test
    public void wifiMostraPicoDeEstacoesPorBaldeSemMediaDePermanencia() {
        long inicio = instante(2026, Calendar.MARCH, 3, 0, 0);
        List<RelatorioCobertura.AmostraWifi> amostras = Arrays.asList(
                new RelatorioCobertura.AmostraWifi(inicio + 9 * HORA, 4),
                new RelatorioCobertura.AmostraWifi(inicio + 9 * HORA + 10 * 60_000L, 7),
                new RelatorioCobertura.AmostraWifi(inicio + 10 * HORA, 2));

        RelatorioCobertura.Resultado resultado = RelatorioCobertura.wifi(amostras,
                RelatorioCobertura.Periodo.DIA, inicio + 12 * HORA, UTC);

        assertEquals(7, resultado.picoEstacoesWifi);
        assertEquals(3, resultado.amostrasWifi);
        assertEquals(7, pontoNoInstante(resultado, inicio + 9 * HORA).picoEstacoesWifi);
        assertEquals(2, pontoNoInstante(resultado, inicio + 10 * HORA).picoEstacoesWifi);
        assertFalse(resultado.temTempoMedio());
        assertEquals(0, resultado.totalPassagens);
    }

    @Test
    public void wifiRoteadorCalculaMediaEstimadaQuandoAPIForneceEntradasAgregadas() {
        long inicio = instante(2026, Calendar.MARCH, 3, 0, 0);
        List<RelatorioCobertura.AmostraWifi> amostras = Arrays.asList(
                new RelatorioCobertura.AmostraWifi(inicio, 2, 2),
                new RelatorioCobertura.AmostraWifi(inicio + MEIO_MINUTO, 2, 0),
                new RelatorioCobertura.AmostraWifi(inicio + 2 * MEIO_MINUTO, 0, 0));

        RelatorioCobertura.Resultado resultado = RelatorioCobertura.wifi(
                amostras, RelatorioCobertura.Periodo.DIA, inicio + 2 * MEIO_MINUTO, UTC);

        assertEquals(2, resultado.totalPassagens);
        assertEquals(2, resultado.picoEstacoesWifi);
        assertEquals(0, resultado.visitasNaMedia);
        assertFalse(resultado.temTempoMedio());
        assertTrue(resultado.temPermanenciaMediaEstimada());
        assertEquals(2 * MEIO_MINUTO, resultado.permanenciaMediaEstimadaMs);
    }

    @Test
    public void wifiSemFonteExternaDevolveRelatorioVazioSemBloquearOperacao() {
        long referencia = instante(2026, Calendar.MARCH, 3, 10, 0);

        RelatorioCobertura.Resultado resultado = RelatorioCobertura.wifi(
                null, RelatorioCobertura.Periodo.DIA, referencia, UTC);

        assertTrue("a serie horaria continua disponivel para a interface", resultado.pontos.size() > 0);
        assertEquals(0, resultado.totalPassagens);
        assertEquals(0, resultado.amostrasWifi);
        assertFalse(resultado.temTempoMedio());
        assertFalse(resultado.temPermanenciaMediaEstimada());
    }

    @Test
    public void bluetoothObservadoEstimaPermanenciaSemAlterarMediaDeSessoesConfirmadas() {
        long inicio = instante(2026, Calendar.MARCH, 3, 0, 0);
        List<RelatorioCobertura.AmostraBluetooth> amostras = Arrays.asList(
                new RelatorioCobertura.AmostraBluetooth(inicio, 2, 2),
                new RelatorioCobertura.AmostraBluetooth(inicio + MEIO_MINUTO, 2, 0),
                new RelatorioCobertura.AmostraBluetooth(inicio + 2 * MEIO_MINUTO, 0, 0));

        RelatorioCobertura.Resultado resultado = RelatorioCobertura.bluetoothObservado(
                amostras, RelatorioCobertura.Periodo.DIA, inicio + 2 * MEIO_MINUTO, UTC);

        assertEquals(2, resultado.totalPassagens);
        assertEquals(0, resultado.visitasNaMedia);
        assertFalse(resultado.temTempoMedio());
        assertTrue(resultado.temPermanenciaMediaEstimada());
        assertEquals(2 * MEIO_MINUTO, resultado.permanenciaMediaEstimadaMs);
    }

    @Test
    public void bluetoothObservadoNaoEstimaResidenciaAtravessandoLacunaLonga() {
        long inicio = instante(2026, Calendar.MARCH, 3, 0, 0);
        List<RelatorioCobertura.AmostraBluetooth> amostras = Arrays.asList(
                new RelatorioCobertura.AmostraBluetooth(inicio, 1, 1),
                new RelatorioCobertura.AmostraBluetooth(
                        inicio + ObservadorBluetooth.JANELA_SEM_SINAL_MS + 1L, 0, 0));

        RelatorioCobertura.Resultado resultado = RelatorioCobertura.bluetoothObservado(
                amostras, RelatorioCobertura.Periodo.DIA, inicio + HORA, UTC);

        assertEquals(1, resultado.totalPassagens);
        assertFalse(resultado.temPermanenciaMediaEstimada());
    }

    @Test
    public void estimativaBluetoothAceitaLacunaDeNoventaSegundosMasNaoMaior() {
        long inicio = instante(2026, Calendar.MARCH, 3, 0, 0);
        RelatorioCobertura.Resultado limite = RelatorioCobertura.bluetoothObservado(Arrays.asList(
                new RelatorioCobertura.AmostraBluetooth(inicio, 1, 1),
                new RelatorioCobertura.AmostraBluetooth(inicio + 90_000L, 0, 0)),
                RelatorioCobertura.Periodo.DIA, inicio + 90_000L, UTC);
        RelatorioCobertura.Resultado acima = RelatorioCobertura.bluetoothObservado(Arrays.asList(
                new RelatorioCobertura.AmostraBluetooth(inicio, 1, 1),
                new RelatorioCobertura.AmostraBluetooth(inicio + 90_001L, 0, 0)),
                RelatorioCobertura.Periodo.DIA, inicio + 90_001L, UTC);

        assertEquals(90_000L, limite.permanenciaMediaEstimadaMs);
        assertEquals(0L, acima.permanenciaMediaEstimadaMs);
    }

    @Test
    public void diaMostraJanelaCompletaDeVinteQuatroHorasAteAReferencia() {
        long referencia = instante(2026, Calendar.MARCH, 4, 17, 30);

        RelatorioCobertura.Resultado resultado = RelatorioCobertura.bluetooth(null, null,
                RelatorioCobertura.Periodo.DIA, referencia, UTC);

        assertEquals(referencia - 24 * HORA, resultado.inicio);
        assertEquals(referencia, resultado.fim);
        assertEquals(24, resultado.pontos.size());
        assertEquals(0, resultado.totalPassagens);
        assertFalse(resultado.temTempoMedio());
        assertTrue(resultado.pontos.get(0).rotulo.startsWith("17:30"));
        assertEquals(HORA, resultado.pontos.get(0).fim - resultado.pontos.get(0).inicio);
        assertEquals(HORA,
                resultado.pontos.get(resultado.pontos.size() - 1).fim
                        - resultado.pontos.get(resultado.pontos.size() - 1).inicio);
    }

    @Test
    public void diaMantemVinteQuatroHorasDuranteMudancaDeHorarioDeVerao() {
        TimeZone novaYork = TimeZone.getTimeZone("America/New_York");
        Calendar calendario = Calendar.getInstance(novaYork, Locale.ROOT);
        calendario.clear();
        calendario.set(2026, Calendar.MARCH, 9, 12, 0);
        long referencia = calendario.getTimeInMillis();

        RelatorioCobertura.Resultado resultado = RelatorioCobertura.wifi(null,
                RelatorioCobertura.Periodo.DIA, referencia, novaYork);

        assertEquals(24 * HORA, resultado.fim - resultado.inicio);
        assertEquals(24, resultado.pontos.size());
        for (RelatorioCobertura.Ponto ponto : resultado.pontos) {
            assertEquals(HORA, ponto.fim - ponto.inicio);
        }
    }

    @Test
    public void semanaEMesLimitamBaldeAtualAoInstanteDaReferencia() {
        long referencia = instante(2026, Calendar.MARCH, 4, 17, 30);

        RelatorioCobertura.Resultado semana = RelatorioCobertura.wifi(null,
                RelatorioCobertura.Periodo.SEMANA, referencia, UTC);
        RelatorioCobertura.Resultado mes = RelatorioCobertura.wifi(null,
                RelatorioCobertura.Periodo.MES, referencia, UTC);

        assertEquals(3, semana.pontos.size());
        assertEquals(referencia, semana.fim);
        assertEquals(4, mes.pontos.size());
        assertEquals(referencia, mes.fim);
    }

    @Test(expected = IllegalArgumentException.class)
    public void amostraWifiNaoAceitaContagemNegativa() {
        new RelatorioCobertura.AmostraWifi(0L, -1);
    }

    private static Sessao sessao(String id, long entrada, long saida, EstadoSessao estado,
            Confianca confiancaSaida) {
        Sessao sessao = new Sessao(id, id, "COBERTURA", UnidadeSessao.CARTAO, id,
                entrada, Confianca.ALTA, "entrada confirmada");
        if (estado == EstadoSessao.INVALIDA) {
            sessao.invalidar("nao houve passagem");
        } else if (estado == EstadoSessao.FECHADA) {
            sessao.fechar(saida, confiancaSaida, "saida");
        }
        return sessao;
    }

    private static Map<String, Tecnologia> fontes(Sessao... sessoes) {
        Map<String, Tecnologia> fontes = new HashMap<String, Tecnologia>();
        for (Sessao sessao : sessoes) {
            fontes.put(sessao.idLocal(), Tecnologia.BLE);
        }
        return fontes;
    }

    private static RelatorioCobertura.Ponto pontoNoInstante(
            RelatorioCobertura.Resultado resultado, long instante) {
        for (RelatorioCobertura.Ponto ponto : resultado.pontos) {
            if (instante >= ponto.inicio && instante < ponto.fim) {
                return ponto;
            }
        }
        throw new AssertionError("nenhum balde contem o instante " + instante);
    }

    private static long instante(int ano, int mes, int dia, int hora, int minuto) {
        Calendar calendario = Calendar.getInstance(UTC, Locale.ROOT);
        calendario.clear();
        calendario.set(ano, mes, dia, hora, minuto);
        return calendario.getTimeInMillis();
    }
}
