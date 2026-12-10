package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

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
        long inicio = instante(2026, Calendar.MARCH, 4, 0, 0);
        RelatorioCobertura.Resultado resultado = RelatorioCobertura.bluetoothObservado(Arrays.asList(
                new RelatorioCobertura.AmostraBluetooth(inicio + HORA, 0, 0),
                new RelatorioCobertura.AmostraBluetooth(inicio + 2 * HORA, 2, 2),
                new RelatorioCobertura.AmostraBluetooth(inicio + 3 * HORA, 4, 4),
                new RelatorioCobertura.AmostraBluetooth(inicio + 4 * HORA, 10, 10)),
                RelatorioCobertura.Periodo.DIA, referencia, UTC);

        RelatorioCobertura.DistribuicaoFaixas distribuicao = resultado.distribuicao(UTC);
        assertEquals("o dia do calendario tem tantas faixas quantas horas ja passaram", 12,
                distribuicao.faixasTotais);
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
            assertEquals("a semana abriu no domingo 1/3 e o mes no dia 1; o dia em curso e a "
                    + "quinta coluna parcial nos dois", 5, distribuicao.faixasTotais);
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
    public void periodoNoInicioDaJanelaRetornaIntervaloVazioSemFalha() {
        RelatorioCobertura.Periodo[] periodos = {
                RelatorioCobertura.Periodo.DIA, RelatorioCobertura.Periodo.SEMANA,
                RelatorioCobertura.Periodo.MES
        };
        // Cada referencia e o primeiro instante da propria janela do calendario: meia-noite
        // de quarta, domingo 00:00 da semana e dia 1 as 00:00 do mes.
        long[] referencias = {instante(2026, Calendar.MARCH, 4, 0, 0),
                instante(2026, Calendar.MARCH, 1, 0, 0), instante(2026, Calendar.APRIL, 1, 0, 0)};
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

        assertEquals(15, resultado.pontos.size());
        assertEquals(inicio + 15 * HORA, resultado.fim);
        assertEquals("o recorte do dia comeca na meia-noite local", inicio, resultado.inicio);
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
    public void semanaComecaDomingoEMediaERecalculadaSobreTodasAsVisitas() {
        long segunda = instante(2026, Calendar.MARCH, 2, 0, 0);
        Sessao segundaCurta = sessao("a", segunda + HORA, segunda + 2 * HORA,
                EstadoSessao.FECHADA, Confianca.ALTA);
        Sessao tercaLonga = sessao("b", segunda + 25 * HORA, segunda + 29 * HORA,
                EstadoSessao.FECHADA, Confianca.ESTREITA);
        Sessao domingoDaSemanaSeguinte = sessao("c", segunda + 7 * 24 * HORA, segunda + 8 * 24 * HORA,
                EstadoSessao.FECHADA, Confianca.ALTA);

        RelatorioCobertura.Resultado resultado = RelatorioCobertura.bluetooth(
                Arrays.asList(segundaCurta, tercaLonga, domingoDaSemanaSeguinte),
                fontes(segundaCurta, tercaLonga, domingoDaSemanaSeguinte),
                RelatorioCobertura.Periodo.SEMANA, segunda + 2 * 24 * HORA + 2 * HORA, UTC);

        // A semana que contem a quinta 4/3 abre no domingo 1/3: a coluna de domingo existe e
        // fica zerada, e o sabado seguinte so entra quando o relogio chegar nele.
        assertEquals(4, resultado.pontos.size());
        assertEquals(segunda + 2 * 24 * HORA + 2 * HORA, resultado.fim);
        assertEquals(2, resultado.totalPassagens);
        assertEquals(2, resultado.visitasNaMedia);
        assertEquals(2 * HORA + HORA / 2, resultado.tempoMedioMs);
        assertEquals("01/03", resultado.pontos.get(0).rotulo);
        assertEquals(0, resultado.pontos.get(0).passagens);
        assertEquals(1, resultado.pontos.get(1).passagens);
        assertEquals(1, resultado.pontos.get(2).passagens);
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
    public void mediaAgregadaUsaSomaDasContagensEDeteccoesEmCadaPeriodo() {
        long referencia = instante(2026, Calendar.MARCH, 4, 12, 0);
        long inicio = referencia - 4 * MEIO_MINUTO;
        List<RelatorioCobertura.AmostraBluetooth> amostras = Arrays.asList(
                new RelatorioCobertura.AmostraBluetooth(inicio, 1, 1),
                new RelatorioCobertura.AmostraBluetooth(inicio + MEIO_MINUTO, 3, 2),
                new RelatorioCobertura.AmostraBluetooth(inicio + 2 * MEIO_MINUTO, 3, 0),
                new RelatorioCobertura.AmostraBluetooth(inicio + 3 * MEIO_MINUTO, 0, 0));
        for (RelatorioCobertura.Periodo periodo : RelatorioCobertura.Periodo.values()) {
            RelatorioCobertura.Resultado resultado = RelatorioCobertura.bluetoothObservado(
                    amostras, periodo, referencia, UTC);
            assertEquals(3, resultado.totalPassagens);
            assertTrue(resultado.temPermanenciaMediaEstimada());
            assertEquals(7 * MEIO_MINUTO / 3, resultado.permanenciaMediaEstimadaMs);
            assertEquals(0, resultado.visitasNaMedia);
        }
    }

    @Test
    public void mediaAgregadaSemNovasDeteccoesNaoInventadaMesmoComPresenca() {
        long referencia = instante(2026, Calendar.MARCH, 4, 12, 0);
        List<RelatorioCobertura.AmostraBluetooth> amostras = Arrays.asList(
                new RelatorioCobertura.AmostraBluetooth(referencia - 2 * MEIO_MINUTO, 2, 0),
                new RelatorioCobertura.AmostraBluetooth(referencia - MEIO_MINUTO, 2, 0));
        for (RelatorioCobertura.Periodo periodo : RelatorioCobertura.Periodo.values()) {
            RelatorioCobertura.Resultado resultado = RelatorioCobertura.bluetoothObservado(
                    amostras, periodo, referencia, UTC);
            assertEquals(0, resultado.totalPassagens);
            assertFalse(resultado.temPermanenciaMediaEstimada());
        }
    }

    @Test
    public void sessoesFechadasCalculamMediaMedianaEQuartisNosTresPeriodos() {
        long referencia = instante(2026, Calendar.MARCH, 4, 12, 0);
        long saida = referencia - 2 * HORA;
        List<SessaoCobertura> sessoes = Arrays.asList(
                new SessaoCobertura(saida - 60_000L, saida, true),
                new SessaoCobertura(saida - 120_000L, saida, true),
                new SessaoCobertura(saida - 300_000L, saida, true),
                new SessaoCobertura(saida - 900_000L, saida, false),
                new SessaoCobertura(saida, saida, true));
        for (RelatorioCobertura.Periodo periodo : RelatorioCobertura.Periodo.values()) {
            RelatorioCobertura.Resultado resultado = RelatorioCobertura.sessoesCobertura(
                    sessoes, RelatorioCobertura.Fonte.BLUETOOTH, periodo, referencia, UTC);
            assertEquals(3, resultado.visitasNaMedia);
            assertEquals(3, resultado.totalPassagens);
            assertEquals(160_000L, resultado.tempoMedioMs);
            assertEquals(120_000.0, resultado.medianaMs, 0.001);
            assertEquals(90_000.0, resultado.distribuicaoResidencia().primeiroQuartil, 0.001);
            assertEquals(210_000.0, resultado.distribuicaoResidencia().terceiroQuartil, 0.001);
        }
    }

    @Test
    public void sessoesLongasEEmAndamentoSaoRecortadasUmaVezPorPeriodo() {
        // Quarta 25/3 ao meio-dia: o dia civil vai da meia-noite (12 h), a semana comeca no
        // domingo 22/3 (3 dias e meio) e o mes no dia 1, onde a sessao de 8 dias cabe inteira.
        long referencia = instante(2026, Calendar.MARCH, 25, 12, 0);
        long entrada = referencia - 8 * 24 * HORA;
        List<SessaoCobertura> sessoes = Arrays.asList(
                new SessaoCobertura(entrada, referencia, true, true),
                new SessaoCobertura(referencia - HORA, referencia, true),
                new SessaoCobertura(entrada, referencia, false),
                new SessaoCobertura(referencia, referencia, true));
        for (RelatorioCobertura.Periodo periodo : RelatorioCobertura.Periodo.values()) {
            RelatorioCobertura.Resultado resultado = RelatorioCobertura.sessoesCobertura(
                    sessoes, RelatorioCobertura.Fonte.BLUETOOTH, periodo, referencia, UTC);
            long duracaoLonga = periodo == RelatorioCobertura.Periodo.DIA ? 12 * HORA
                    : periodo == RelatorioCobertura.Periodo.SEMANA ? 84 * HORA : 192 * HORA;
            assertEquals(2, resultado.totalPassagens);
            assertEquals(1, resultado.sessoesEmAndamento);
            assertEquals(2, resultado.visitasNaMedia);
            assertEquals((duracaoLonga + HORA) / 2, resultado.tempoMedioMs);
            assertEquals((duracaoLonga + HORA) / 2.0, resultado.medianaMs, 0.001);
            assertEquals(duracaoLonga, resultado.distribuicaoResidencia().maximo);
        }
    }

    @Test
    public void zerarRecortaSessaoAtivaERestaurarRecuperaHistoricoEEventosNovos() {
        long referencia = instante(2026, Calendar.MARCH, 4, 12, 0);
        long marco = referencia - 2 * HORA;
        List<SessaoCobertura> sessoes = Arrays.asList(
                new SessaoCobertura(referencia - 6 * HORA, referencia, true, true),
                new SessaoCobertura(referencia - HORA, referencia, true));
        RelatorioCobertura.Resultado zerada = RelatorioCobertura.sessoesCobertura(sessoes,
                RelatorioCobertura.Fonte.BLUETOOTH, RelatorioCobertura.Periodo.DIA, referencia, UTC, marco);
        assertEquals(2, zerada.totalPassagens);
        assertEquals(3 * HORA / 2, zerada.tempoMedioMs);
        assertEquals(marco, zerada.inicio);
        RelatorioCobertura.Resultado restaurada = RelatorioCobertura.sessoesCobertura(sessoes,
                RelatorioCobertura.Fonte.BLUETOOTH, RelatorioCobertura.Periodo.DIA, referencia, UTC, 0L);
        assertEquals(2, restaurada.totalPassagens);
        assertEquals(7 * HORA / 2, restaurada.tempoMedioMs);
        RelatorioCobertura.Resultado recemZerada = RelatorioCobertura.sessoesCobertura(sessoes,
                RelatorioCobertura.Fonte.BLUETOOTH, RelatorioCobertura.Periodo.DIA,
                referencia, UTC, referencia);
        assertEquals(0, recemZerada.totalPassagens);
        assertFalse(recemZerada.temTempoMedio());
    }

    @Test
    public void sessaoAtravesDeFaixasContaUmaVezNoPeriodoERecortaCadaFaixa() {
        long referencia = instante(2026, Calendar.MARCH, 4, 12, 0);
        SessaoCobertura sessao = new SessaoCobertura(referencia - 2 * HORA - HORA / 2,
                referencia - HORA / 2, true);
        RelatorioCobertura.Resultado resultado = RelatorioCobertura.sessoesCobertura(
                Arrays.asList(sessao), RelatorioCobertura.Fonte.BLUETOOTH,
                RelatorioCobertura.Periodo.DIA, referencia, UTC);
        assertEquals(1, resultado.totalPassagens);
        assertEquals(2 * HORA, resultado.tempoMedioMs);
        assertEquals(HORA / 2, pontoNoInstante(resultado, referencia - 2 * HORA - 1).tempoMedioMs);
        assertEquals(HORA, pontoNoInstante(resultado, referencia - HORA - 1).tempoMedioMs);
        assertEquals(HORA / 2, pontoNoInstante(resultado, referencia - 1).tempoMedioMs);
    }

    @Test
    public void sessoesForaDoRecorteEAnuladasNaoEntramNoDenominador() {
        long referencia = instante(2026, Calendar.MARCH, 4, 12, 0);
        long inicio = referencia - 24 * HORA;
        RelatorioCobertura.Resultado resultado = RelatorioCobertura.sessoesCobertura(Arrays.asList(
                new SessaoCobertura(inicio - HORA, inicio - 1, true),
                new SessaoCobertura(referencia, referencia + HORA, true),
                new SessaoCobertura(inicio, inicio + HORA, false),
                new SessaoCobertura(inicio, inicio, true)),
                RelatorioCobertura.Fonte.BLUETOOTH, RelatorioCobertura.Periodo.DIA, referencia, UTC);
        assertEquals(0, resultado.visitasNaMedia);
        assertEquals(0, resultado.tempoMedioMs);
        assertFalse(resultado.temTempoMedio());
        assertFalse(resultado.distribuicaoResidencia().temDados());
    }

    @Test
    public void mediaGlobalPonderaCadaSessaoENaoAsMediasDasFaixas() {
        long referencia = instante(2026, Calendar.MARCH, 4, 12, 0);
        long umaHoraAntes = referencia - HORA;
        long duasHorasAntes = referencia - 2 * HORA;
        RelatorioCobertura.Resultado resultado = RelatorioCobertura.sessoesCobertura(Arrays.asList(
                new SessaoCobertura(duasHorasAntes - 10_000L, duasHorasAntes, true),
                new SessaoCobertura(duasHorasAntes - 20_000L, duasHorasAntes, true),
                new SessaoCobertura(umaHoraAntes - 90_000L, umaHoraAntes, true)),
                RelatorioCobertura.Fonte.BLUETOOTH, RelatorioCobertura.Periodo.DIA, referencia, UTC);
        assertEquals(3, resultado.visitasNaMedia);
        assertEquals(40_000L, resultado.tempoMedioMs);
        assertEquals(20_000.0, resultado.medianaMs, 0.001);
    }

    @Test
    public void semanaEMesRespeitamInicioInclusivoEFimExclusivo() {
        long referencia = instante(2026, Calendar.MARCH, 4, 12, 0);
        for (RelatorioCobertura.Periodo periodo : Arrays.asList(
                RelatorioCobertura.Periodo.SEMANA, RelatorioCobertura.Periodo.MES)) {
            long inicio = RelatorioCobertura.intervalo(periodo, referencia, UTC)[0];
            RelatorioCobertura.Resultado resultado = RelatorioCobertura.sessoesCobertura(Arrays.asList(
                    new SessaoCobertura(inicio - 60_000L, inicio, true),
                    new SessaoCobertura(inicio - 60_001L, inicio - 1L, true),
                    new SessaoCobertura(referencia - 60_000L, referencia, true)),
                    RelatorioCobertura.Fonte.BLUETOOTH, periodo, referencia, UTC);
            assertEquals(1, resultado.visitasNaMedia);
            assertEquals(60_000L, resultado.tempoMedioMs);
            assertEquals(inicio, resultado.inicio);
            assertEquals(referencia, resultado.fim);
        }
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

    /**
     * D26: o teto da estimativa e a janela de silencio da propria fonte, declarada por
     * quem le. Uma lacuna que a janela da rede segura nao pode ser cortada pelo numero
     * do Bluetooth -- e era assim que a escuta da loja gravava amostra e o cartao de
     * permanencia devolvia zero.
     */
    @Test
    public void orcamentoDaRedeLocalSegueAJanelaDoObservadorDeRede() {
        long inicio = instante(2026, Calendar.MARCH, 3, 0, 0);
        long lacuna = 120_000L;
        List<RelatorioCobertura.AmostraWifi> amostras = Arrays.asList(
                new RelatorioCobertura.AmostraWifi(inicio, 1, 1),
                new RelatorioCobertura.AmostraWifi(inicio + lacuna, 0, 0));

        RelatorioCobertura.Resultado dentroDaJanela = RelatorioCobertura.wifi(amostras,
                RelatorioCobertura.Periodo.DIA, inicio + lacuna, UTC,
                ObservadorRedeWifi.JANELA_SEM_SINAL_MS + 60_000L, 0L);
        RelatorioCobertura.Resultado foraDaJanela = RelatorioCobertura.wifi(amostras,
                RelatorioCobertura.Periodo.DIA, inicio + lacuna, UTC,
                RelatorioCobertura.ORCAMENTO_INTERVALO_BLUETOOTH_MS, 0L);

        assertEquals(lacuna, dentroDaJanela.permanenciaMediaEstimadaMs);
        assertEquals(0L, foraDaJanela.permanenciaMediaEstimadaMs);
        assertFalse(foraDaJanela.temPermanenciaMediaEstimada());
        assertEquals(1, foraDaJanela.totalPassagens);
    }

    /** A sobrecarga sem orcamento declarado continua usando a janela da rede local. */
    @Test
    public void wifiSemOrcamentoDeclaradoCortaNaJanelaDaRedeLocal() {
        long inicio = instante(2026, Calendar.MARCH, 3, 0, 0);
        RelatorioCobertura.Resultado limite = RelatorioCobertura.wifi(Arrays.asList(
                new RelatorioCobertura.AmostraWifi(inicio, 1, 1),
                new RelatorioCobertura.AmostraWifi(
                        inicio + ObservadorRedeWifi.JANELA_SEM_SINAL_MS, 0, 0)),
                RelatorioCobertura.Periodo.DIA,
                inicio + ObservadorRedeWifi.JANELA_SEM_SINAL_MS, UTC);
        RelatorioCobertura.Resultado acima = RelatorioCobertura.wifi(Arrays.asList(
                new RelatorioCobertura.AmostraWifi(inicio, 1, 1),
                new RelatorioCobertura.AmostraWifi(
                        inicio + ObservadorRedeWifi.JANELA_SEM_SINAL_MS + 1L, 0, 0)),
                RelatorioCobertura.Periodo.DIA,
                inicio + ObservadorRedeWifi.JANELA_SEM_SINAL_MS + 1L, UTC);

        assertEquals(ObservadorRedeWifi.JANELA_SEM_SINAL_MS, limite.permanenciaMediaEstimadaMs);
        assertEquals(0L, acima.permanenciaMediaEstimadaMs);
    }

    /** Orcamento zero nao e estimativa apertada: e o cartao zerado de proposito. Recusa. */
    @Test
    public void orcamentoDeIntervaloNaoPositivoERecusadoNasDuasFontes() {
        long inicio = instante(2026, Calendar.MARCH, 3, 0, 0);
        List<RelatorioCobertura.AmostraWifi> wifi = Arrays.asList(
                new RelatorioCobertura.AmostraWifi(inicio, 1, 1));
        List<RelatorioCobertura.AmostraBluetooth> bluetooth = Arrays.asList(
                new RelatorioCobertura.AmostraBluetooth(inicio, 1, 1));

        for (long orcamento : new long[] { 0L, -1L }) {
            try {
                RelatorioCobertura.wifi(wifi, RelatorioCobertura.Periodo.DIA, inicio, UTC,
                        orcamento, 0L);
                fail("a rede local nao pode estimar com orcamento " + orcamento);
            } catch (IllegalArgumentException esperado) {
                assertEquals("orcamento de intervalo deve ser positivo", esperado.getMessage());
            }
            try {
                RelatorioCobertura.bluetoothObservado(bluetooth,
                        RelatorioCobertura.Periodo.DIA, inicio, UTC, orcamento, 0L);
                fail("o Bluetooth nao pode estimar com orcamento " + orcamento);
            } catch (IllegalArgumentException esperado) {
                assertEquals("orcamento de intervalo deve ser positivo", esperado.getMessage());
            }
        }
    }

    /**
     * O gesto do operador tem uma regra so nas duas fontes: zerar a contagem corta a
     * medida gravada antes do marco. Antes so a rede local obedecia -- o relatorio da
     * rede cortava a leitura no arquivo e o do Bluetooth continuava somando o que
     * estava la, com o mesmo periodo e o mesmo arquivo.
     *
     * O corte vale tambem para a estimativa: emendar a area sob a curva de uma amostra
     * anterior ao zeramento com uma posterior inventaria continuidade que o operador
     * mandou embora.
     */
    @Test
    public void marcoDeZeramentoCortaAMedidaNasDuasFontes() {
        long inicio = instante(2026, Calendar.MARCH, 3, 0, 0);
        long marco = inicio + 10 * MEIO_MINUTO;
        List<RelatorioCobertura.AmostraWifi> wifi = Arrays.asList(
                new RelatorioCobertura.AmostraWifi(marco - MEIO_MINUTO, 2, 1),
                new RelatorioCobertura.AmostraWifi(marco, 3, 1));
        List<RelatorioCobertura.AmostraBluetooth> bluetooth = Arrays.asList(
                new RelatorioCobertura.AmostraBluetooth(marco - MEIO_MINUTO, 2, 1),
                new RelatorioCobertura.AmostraBluetooth(marco, 3, 1));

        RelatorioCobertura.Resultado redeSemMarco = RelatorioCobertura.wifi(wifi,
                RelatorioCobertura.Periodo.DIA, inicio + HORA, UTC,
                ObservadorRedeWifi.JANELA_SEM_SINAL_MS, 0L);
        RelatorioCobertura.Resultado redeZerada = RelatorioCobertura.wifi(wifi,
                RelatorioCobertura.Periodo.DIA, inicio + HORA, UTC,
                ObservadorRedeWifi.JANELA_SEM_SINAL_MS, marco);
        RelatorioCobertura.Resultado bluetoothZerada = RelatorioCobertura.bluetoothObservado(
                bluetooth, RelatorioCobertura.Periodo.DIA, inicio + HORA, UTC,
                ObservadorBluetooth.JANELA_SEM_SINAL_MS, marco);

        assertEquals(2, redeSemMarco.totalPassagens);
        assertEquals(2, redeSemMarco.amostrasWifi);
        assertTrue("sem marco a area sob a curva e creditada",
                redeSemMarco.temPermanenciaMediaEstimada());
        assertEquals(1, redeZerada.totalPassagens);
        assertEquals(1, redeZerada.amostrasWifi);
        assertFalse(redeZerada.temPermanenciaMediaEstimada());
        assertEquals(0L, redeZerada.permanenciaMediaEstimadaMs);
        assertEquals(1, bluetoothZerada.totalPassagens);
        assertEquals(1, bluetoothZerada.amostrasBluetooth);
        assertFalse(bluetoothZerada.temPermanenciaMediaEstimada());
    }

    /**
     * As duas fontes entregam a sua contagem de amostras no resultado. O cartao do
     * Bluetooth precisava dela para nao dizer "Sem dados" em cima de medida gravada: o
     * dominio ja contava por faixa e so nao somava no resultado, e o pacote do
     * aparelho nao tinha o que mandar para a tela.
     */
    @Test
    public void asDuasFontesEntregamAContagemDasAmostrasNoResultado() {
        long inicio = instante(2026, Calendar.MARCH, 3, 0, 0);
        RelatorioCobertura.Resultado resultado = RelatorioCobertura.bluetoothObservado(Arrays.asList(
                new RelatorioCobertura.AmostraBluetooth(inicio, 2, 0),
                new RelatorioCobertura.AmostraBluetooth(inicio + MEIO_MINUTO, 3, 0),
                new RelatorioCobertura.AmostraBluetooth(inicio + 2 * MEIO_MINUTO, 0, 0)),
                RelatorioCobertura.Periodo.DIA, inicio + HORA, UTC,
                ObservadorBluetooth.JANELA_SEM_SINAL_MS, 0L);

        assertEquals(3, resultado.amostrasBluetooth);
        assertEquals("sem nova deteccao nao ha passagem para dividir a area",
                0, resultado.totalPassagens);
        assertFalse(resultado.temPermanenciaMediaEstimada());
        assertEquals(0, resultado.amostrasWifi);
    }

    /** Marco negativo nao e "sem marco": e um instante que nenhum zeramento produz. */
    @Test
    public void marcoDeZeramentoNegativoERecusadoNasDuasFontes() {
        long inicio = instante(2026, Calendar.MARCH, 3, 0, 0);
        try {
            RelatorioCobertura.wifi(Arrays.asList(new RelatorioCobertura.AmostraWifi(inicio, 1, 1)),
                    RelatorioCobertura.Periodo.DIA, inicio, UTC,
                    ObservadorRedeWifi.JANELA_SEM_SINAL_MS, -1L);
            fail("a rede local nao pode contar com marco negativo");
        } catch (IllegalArgumentException esperado) {
            assertEquals("inicio de contagem invalido", esperado.getMessage());
        }
        try {
            RelatorioCobertura.bluetoothObservado(
                    Arrays.asList(new RelatorioCobertura.AmostraBluetooth(inicio, 1, 1)),
                    RelatorioCobertura.Periodo.DIA, inicio, UTC,
                    ObservadorBluetooth.JANELA_SEM_SINAL_MS, -1L);
            fail("o Bluetooth nao pode contar com marco negativo");
        } catch (IllegalArgumentException esperado) {
            assertEquals("inicio de contagem invalido", esperado.getMessage());
        }
    }

    @Test
    public void diaMostraAsHorasDoDiaCivilAteAReferencia() {
        long meiaNoite = instante(2026, Calendar.MARCH, 4, 0, 0);
        long referencia = instante(2026, Calendar.MARCH, 4, 17, 30);

        RelatorioCobertura.Resultado resultado = RelatorioCobertura.bluetooth(null, null,
                RelatorioCobertura.Periodo.DIA, referencia, UTC);

        assertEquals(meiaNoite, resultado.inicio);
        assertEquals(referencia, resultado.fim);
        assertEquals("uma coluna por hora ja vivida do dia", 18, resultado.pontos.size());
        assertEquals(0, resultado.totalPassagens);
        assertFalse(resultado.temTempoMedio());
        assertTrue(resultado.pontos.get(0).rotulo.startsWith("00:00"));
        assertEquals(HORA, resultado.pontos.get(0).fim - resultado.pontos.get(0).inicio);
        RelatorioCobertura.Ponto emCurso = resultado.pontos.get(resultado.pontos.size() - 1);
        assertEquals("a hora que ainda nao acabou fecha na referencia", HORA / 2,
                emCurso.fim - emCurso.inicio);
    }

    @Test
    public void diaDoCalendarioNoDiaDeVeraoNaoInventaAHoraQueNaoExistiu() {
        TimeZone novaYork = TimeZone.getTimeZone("America/New_York");
        Calendar referenciaDia = Calendar.getInstance(novaYork, Locale.ROOT);
        referenciaDia.clear();
        // 08/03/2026: o relogio adianta das 02h para as 03h, entao o dia civil dura 23 h reais.
        referenciaDia.set(2026, Calendar.MARCH, 8, 23, 59);
        long referencia = referenciaDia.getTimeInMillis();
        Calendar meiaNoite = Calendar.getInstance(novaYork, Locale.ROOT);
        meiaNoite.clear();
        meiaNoite.set(2026, Calendar.MARCH, 8, 0, 0);

        RelatorioCobertura.Resultado resultado = RelatorioCobertura.wifi(null,
                RelatorioCobertura.Periodo.DIA, referencia, novaYork);

        assertEquals(meiaNoite.getTimeInMillis(), resultado.inicio);
        assertEquals(23, resultado.pontos.size());
        assertTrue(resultado.pontos.get(0).rotulo.startsWith("00:00"));
        assertTrue(resultado.pontos.get(2).rotulo.startsWith("03:00"));
        for (RelatorioCobertura.Ponto ponto : resultado.pontos) {
            assertFalse("a hora pulada nao vira coluna", ponto.rotulo.startsWith("02:00"));
        }
        for (int i = 0; i < resultado.pontos.size() - 1; i++) {
            RelatorioCobertura.Ponto ponto = resultado.pontos.get(i);
            assertEquals(HORA, ponto.fim - ponto.inicio);
        }
        RelatorioCobertura.Ponto emCurso = resultado.pontos.get(resultado.pontos.size() - 1);
        assertEquals(59 * 60_000L, emCurso.fim - emCurso.inicio);
    }

    @Test
    public void semanaEMesLimitamBaldeAtualAoInstanteDaReferencia() {
        long referencia = instante(2026, Calendar.MARCH, 4, 17, 30);

        RelatorioCobertura.Resultado semana = RelatorioCobertura.wifi(null,
                RelatorioCobertura.Periodo.SEMANA, referencia, UTC);
        RelatorioCobertura.Resultado mes = RelatorioCobertura.wifi(null,
                RelatorioCobertura.Periodo.MES, referencia, UTC);

        assertEquals("domingo 1/3 ate quarta 4/3", 4, semana.pontos.size());
        assertEquals(referencia, semana.fim);
        assertEquals(4, mes.pontos.size());
        assertEquals(referencia, mes.fim);
    }

    @Test(expected = IllegalArgumentException.class)
    public void amostraWifiNaoAceitaContagemNegativa() {
        new RelatorioCobertura.AmostraWifi(0L, -1);
    }

    // ------------------------------------------------------- janelas do calendario local

    /**
     * O Dia e o dia do calendario: a serie abre na meia-noite local e a coluna em curso
     * para no instante da referencia, porque hora que ainda nao aconteceu nao e dado.
     */
    @Test
    public void diaDoCalendarioAncoraNaMeiaNoiteLocal() {
        long meiaNoite = instante(2026, Calendar.MARCH, 4, 0, 0);
        long referencia = meiaNoite + 12 * HORA + 30 * MEIO_MINUTO;
        long[] intervalo = RelatorioCobertura.intervalo(RelatorioCobertura.Periodo.DIA, referencia, UTC);
        assertEquals(meiaNoite, intervalo[0]);
        assertEquals(referencia, intervalo[1]);

        RelatorioCobertura.Resultado resultado = RelatorioCobertura.bluetoothObservado(Arrays.asList(
                new RelatorioCobertura.AmostraBluetooth(meiaNoite + HORA, 1, 1)),
                RelatorioCobertura.Periodo.DIA, referencia, UTC);
        assertEquals("a serie comeca na meia-noite, nao 24 h antes da referencia", meiaNoite,
                resultado.inicio);
        assertEquals(13, resultado.pontos.size());
        assertEquals("00:00 +0000", resultado.pontos.get(0).rotulo);
        assertEquals(referencia, resultado.pontos.get(12).fim);
    }

    /**
     * A semana da loja e a do calendario: domingo 00:00 ate a virada para o domingo
     * seguinte. As colunas e o talapego de radio do periodo usam o mesmo par de limites.
     */
    @Test
    public void semanaCivilComecaNoDomingoZeroHora() {
        long domingo = instante(2026, Calendar.MARCH, 1, 0, 0);
        long quintaMadrugada = instante(2026, Calendar.MARCH, 5, 1, 0);
        long[] aberta = RelatorioCobertura.intervalo(RelatorioCobertura.Periodo.SEMANA, quintaMadrugada, UTC);
        assertEquals(domingo, aberta[0]);
        assertEquals(quintaMadrugada, aberta[1]);

        // Sabado 23:59 e o ultimo instante da semana: as sete colunas existem, de 1/3 a 7/3,
        // e o recorte que a tela usa para os minutos de radio e o mesmo par de limites.
        long sabadoNoite = instante(2026, Calendar.MARCH, 7, 23, 59);
        long[] inteira = RelatorioCobertura.intervalo(RelatorioCobertura.Periodo.SEMANA, sabadoNoite, UTC);
        assertEquals(domingo, inteira[0]);
        assertEquals(sabadoNoite, inteira[1]);

        RelatorioCobertura.Resultado semana = RelatorioCobertura.bluetoothObservado(Arrays.asList(
                new RelatorioCobertura.AmostraBluetooth(domingo + HORA, 1, 1)),
                RelatorioCobertura.Periodo.SEMANA, sabadoNoite, UTC);
        assertEquals(7, semana.pontos.size());
        assertEquals("01/03", semana.pontos.get(0).rotulo);
        assertEquals("07/03", semana.pontos.get(6).rotulo);
        assertEquals(inteira[0], semana.pontos.get(0).inicio);
        assertEquals(inteira[1], semana.pontos.get(6).fim);
    }

    /** O Mes e o mes do calendario: dia 1 as 00:00, com uma coluna por dia do mes corrente. */
    @Test
    public void mesCivilComecaNoDiaUmZeroHora() {
        long primeiroDeMarco = instante(2026, Calendar.MARCH, 1, 0, 0);
        long ultimoDiaDeMarco = instante(2026, Calendar.MARCH, 31, 23, 59);
        long[] intervalo = RelatorioCobertura.intervalo(RelatorioCobertura.Periodo.MES, ultimoDiaDeMarco, UTC);
        assertEquals(primeiroDeMarco, intervalo[0]);
        assertEquals(ultimoDiaDeMarco, intervalo[1]);

        RelatorioCobertura.Resultado marco = RelatorioCobertura.wifi(Arrays.asList(
                new RelatorioCobertura.AmostraWifi(primeiroDeMarco + 20 * 24 * HORA + 8 * HORA, 3)),
                RelatorioCobertura.Periodo.MES, ultimoDiaDeMarco, UTC);
        assertEquals(31, marco.pontos.size());
        assertEquals("01/03", marco.pontos.get(0).rotulo);
        assertEquals("31/03", marco.pontos.get(30).rotulo);
        assertEquals(intervalo[1], marco.pontos.get(30).fim);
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
