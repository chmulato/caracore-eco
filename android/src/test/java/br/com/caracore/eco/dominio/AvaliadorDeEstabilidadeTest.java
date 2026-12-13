// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import br.com.caracore.eco.dominio.AvaliadorDeEstabilidade.Estado;
import br.com.caracore.eco.dominio.AvaliadorDeEstabilidade.Passo;
import br.com.caracore.eco.dominio.AvaliadorDeEstabilidade.Veredicto;

import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * O julgamento de estabilidade e permanencia: quando a trilha afirma uma visita, quando desafirma e quando o
 * radio apenas emudeceu.
 *
 * O que esta cartilha segura, em linguagem de conta: as tres cercas continuam as tres -- amostras,
 * permanencia e silencio -- e o degrau de chao do radio nao vota nem de um lado nem do outro. Cada uma delas
 * existe porque um erro diferente aparece na loja: amostra isolada conta fantasma, permanencia curta conta
 * quem so passou na porta, silencio curto corta a visita que ficou parada atras de uma parede, e tratar
 * "-120 dBm" como evidencia de saida fabrica fatura de quem estava no balcao.
 *
 * Por que a cartilha nao depende de aparelho: o avaliador recebe o tempo por parametro e devolve o julgamento
 * de cada instante, entao a mesma trilha que a loja vive as tres da tarde pode ser replayada na bancada as
 * tres da manha. Se a conta morasse na Activity, a bancada aprovaria um numero que o aparelho desmente.
 */
public class AvaliadorDeEstabilidadeTest {

    private static final int ENTRADA = -68;
    private static final int SAIDA = -84;
    private static final int PISO = -95;
    private static final int VOTOS = 3;
    private static final long PERMANENCIA = 6_000L;
    private static final long SILENCIO = 16_000L;
    private static final long PERDA = 45_000L;
    private static final long T0 = 1_700_000_000_000L;

    @Test
    public void asCercasDeOrdemValemNaConstrucao() {
        cerca(SAIDA, ENTRADA, PISO, VOTOS, PERMANENCIA, SILENCIO, PERDA, "banda de histerese invertida");
        cerca(-63, -68, PISO, VOTOS, PERMANENCIA, SILENCIO, PERDA, "estreita demais (5 dB)");
        cerca(ENTRADA, SAIDA, -80, VOTOS, PERMANENCIA, SILENCIO, PERDA, "nao pode ficar acima de rssiSaida");
        cerca(ENTRADA, SAIDA, PISO, 0, PERMANENCIA, SILENCIO, PERDA, "votos minimos precisam ser >= 1");
        cerca(ENTRADA, SAIDA, PISO, VOTOS, -1L, SILENCIO, PERDA, "janelas invalidas");
        cerca(ENTRADA, SAIDA, PISO, VOTOS, PERMANENCIA, 0L, PERDA, "janelas invalidas");
        cerca(ENTRADA, SAIDA, PISO, VOTOS, PERMANENCIA, SILENCIO, SILENCIO, "a perda precisa vir depois");

        assertNotNull("a casa nao pode travar o numero honesto", novo());
    }

    @Test
    public void umaAmostraForteIsoladaNAoAfirmaNinguem() {
        AvaliadorDeEstabilidade aval = novo();

        Passo passo = aval.registrar(-50, T0);

        assertEquals(Veredicto.CANDIDATO, passo.veredicto());
        assertEquals(ClasseSinal.DENTRO, passo.classe());
        assertEquals(1, passo.amostrasFortes());
        assertEquals("a serie recem-comecada ainda nao tem tempo firme", 0L, passo.firmeHaMs());
        assertEquals(Estado.CANDIDATO, aval.estado());
        assertFalse(aval.presente());
        assertEquals(0, aval.entradas());
        assertEquals(1, aval.amostras());
    }

    @Test
    public void aEntradaSoVemDepoisDasAmostrasEDoTempo() {
        AvaliadorDeEstabilidade aval = novo();

        assertEquals(Veredicto.CANDIDATO, aval.registrar(-50, T0).veredicto());
        assertEquals(Veredicto.CANDIDATO, aval.registrar(-52, T0 + 3_000L).veredicto());
        assertEquals("duas amostras nao chegam aos tres votos", 2, aval.trilhas().get(1).amostrasFortes());
        assertEquals(3_000L, aval.trilhas().get(1).firmeHaMs());

        Passo terceiro = aval.registrar(-49, T0 + PERMANENCIA);

        assertEquals("tres amostras e seis segundos firmes: agora vale", Veredicto.ENTRADA, terceiro.veredicto());
        assertEquals(PERMANENCIA, terceiro.firmeHaMs());
        assertEquals(Estado.DENTRO, aval.estado());
        assertTrue(aval.presente());
        assertEquals(1, aval.entradas());
        assertEquals(T0 + PERMANENCIA, aval.entradaAfirmadaEmMs());

        assertEquals(Veredicto.FIRME, aval.registrar(-51, T0 + 7_000L).veredicto());
        assertEquals("continuar dentro nao e entrar de novo", 1, aval.entradas());
    }

    @Test
    public void chegarTresVezesEmMeiaSegundaNAoEVisita() {
        AvaliadorDeEstabilidade aval = novo();

        aval.registrar(-50, T0);
        aval.registrar(-49, T0 + 100L);
        Passo rapida = aval.registrar(-51, T0 + 200L);

        assertEquals("o dwell nao pode ser atropelado pela contagem de votos", Veredicto.CANDIDATO,
                rapida.veredicto());
        assertEquals(3, rapida.amostrasFortes());
        assertEquals(200L, rapida.firmeHaMs());
        assertEquals(0, aval.entradas());
        assertFalse(aval.presente());
        assertEquals(Estado.CANDIDATO, aval.estado());
    }

    @Test
    public void umaAmostraNaBandaMortaDesarmaOCandidato() {
        AvaliadorDeEstabilidade aval = novo();
        aval.registrar(-50, T0);
        aval.registrar(-50, T0 + 1_000L);

        Passo naBanda = aval.registrar(-80, T0 + 2_000L);

        assertEquals("a faixa morta nao decide nada", Veredicto.FAIXA, naBanda.veredicto());
        assertEquals(ClasseSinal.FAIXA, naBanda.classe());
        assertEquals("a serie do candidato tinha de quebrar", 0, naBanda.amostrasFortes());
        assertEquals(Estado.FORA, aval.estado());
        assertFalse(aval.presente());

        Passo rearmado = aval.registrar(-50, T0 + 3_000L);
        assertEquals(Veredicto.CANDIDATO, rearmado.veredicto());
        assertEquals("o rearmeco comecou do zero", 1, rearmado.amostrasFortes());
        assertEquals("a serie nova conta do instante novo", 0L, rearmado.firmeHaMs());
    }

    @Test
    public void oChaoDeRadioNaoVotaNemSustentaAusencia() {
        AvaliadorDeEstabilidade aval = novo();
        afirmarVisita(aval);
        long dentro = aval.entradaAfirmadaEmMs();

        assertEquals("a pilha devolve -120 quando nao mediu nada", Veredicto.RUIDO,
                aval.registrar(-120, dentro + 1_000L).veredicto());
        assertEquals(Veredicto.RUIDO, aval.registrar(-120, dentro + 9_000L).veredicto());
        assertEquals(Veredicto.RUIDO, aval.registrar(-120, dentro + 17_000L).veredicto());

        assertTrue("radio mudo nao pode expulsar quem esta no balcao", aval.presente());
        assertEquals(Estado.DENTRO, aval.estado());
        assertEquals("silencio de medidor virou saida", 0, aval.saidas());
        assertEquals(1, aval.entradas());

        Passo depois = aval.registrar(-90, dentro + 18_000L);
        assertEquals("a primeira leitura de verdade depois do chao encerra a visita", Veredicto.SAIDA,
                depois.veredicto());
        assertEquals(1, aval.saidas());
        assertFalse(aval.presente());
        assertFalse("buraco de chao nao e perda de rastro", aval.perdeuORastro());
    }

    @Test
    public void aSaidaSoVemDepoisDoSilencioInteiro() {
        AvaliadorDeEstabilidade aval = novo();
        afirmarVisita(aval);
        long dentro = aval.entradaAfirmadaEmMs();

        assertEquals("uma amostra fraca isolada ainda e parede, nao saida", Veredicto.FAIXA,
                aval.registrar(-80, dentro + 1_000L).veredicto());
        assertEquals(Estado.DENTRO, aval.estado());
        assertEquals(Veredicto.FAIXA, aval.registrar(-82, dentro + SILENCIO - 1L).veredicto());
        assertEquals("o silencio ainda nao se cumpriu", 0, aval.saidas());

        Passo saida = aval.registrar(-90, dentro + SILENCIO);
        assertEquals(Veredicto.SAIDA, saida.veredicto());
        assertEquals(Estado.FORA, aval.estado());
        assertEquals(1, aval.saidas());
        assertEquals("a saida precisa de relogio para a fatura", dentro + SILENCIO, aval.saidaAfirmadaEmMs());
        assertFalse(aval.perdeuORastro());
        assertFalse(aval.rastroPerdidoAgora());

        assertEquals("depois da saida, fraqueza continua sendo ausencia", Veredicto.AUSENTE,
                aval.registrar(-90, dentro + SILENCIO + 1_000L).veredicto());
        assertEquals(1, aval.saidas());
    }

    @Test
    public void silencioCompridoDemaisNaoEiSaidaDeNinguem() {
        AvaliadorDeEstabilidade aval = novo();
        afirmarVisita(aval);
        long dentro = aval.entradaAfirmadaEmMs();

        Passo perda = aval.registrar(-90, dentro + 50_000L);

        assertEquals("buraco maior que a janela de perda nao e saida", Veredicto.PERDA, perda.veredicto());
        assertEquals(ClasseSinal.FORA, perda.classe());
        assertEquals(Estado.PERDIDO, aval.estado());
        assertTrue(aval.perdeuORastro());
        assertTrue(aval.rastroPerdidoAgora());
        assertEquals("a loja nao pode cobrar saida de quem nao saiu", 0, aval.saidas());
        assertFalse(aval.presente());
        assertTrue("o relatorio nao diz que o rastro se perdeu: " + aval.relatorio(),
                aval.relatorio().contains("o radio emudeceu por mais de " + PERDA + " ms"));

        Passo depois = aval.registrar(-50, dentro + 51_000L);
        assertEquals(Veredicto.CANDIDATO, depois.veredicto());
        assertEquals("depois da perda a serie recomeca do zero", 1, depois.amostrasFortes());
        assertEquals("a foto da trilha nao pode mudar por fora", 5, aval.trilhas().size());
        try {
            aval.trilhas().add(depois);
            fail("a trilha entregue ao observador tem de ser so de leitura");
        } catch (UnsupportedOperationException esperado) {
            assertEquals(5, aval.trilhas().size());
        }
    }

    @Test
    public void saidaDesmentidaDepressaEContadaNaCaraDaLoja() {
        AvaliadorDeEstabilidade aval = novo();
        afirmarVisita(aval);
        long dentro = aval.entradaAfirmadaEmMs();
        assertEquals(Veredicto.SAIDA, aval.registrar(-90, dentro + SILENCIO).veredicto());

        aval.registrar(-50, dentro + SILENCIO + 1_000L);
        aval.registrar(-50, dentro + SILENCIO + 4_000L);
        Passo reentrada = aval.registrar(-50, dentro + SILENCIO + 7_000L);

        assertEquals(Veredicto.ENTRADA, reentrada.veredicto());
        assertEquals("cada uma dessas e uma visita contada duas vezes", 1, aval.oscilacoes());
        assertFalse(aval.estavel());
        assertEquals(2, aval.entradas());
        assertTrue("o relatorio esconde a instabilidade: " + aval.relatorio(),
                aval.relatorio().contains("INSTAVEL: a banda de 16 dB nao segura o ruido do recinto"));
        assertTrue(aval.relatorio().contains("1 oscilacao(es)"));
    }

    @Test
    public void aTrilhaQueSustemONumeroNAoDeixaRastroDeOscilacao() {
        AvaliadorDeEstabilidade aval = novo();
        int[] trilha = { -50, -49, -51, -50, -48, -50, -52, -50 };

        List<Passo> passos = aval.avaliar(trilha, 3_000L, T0);

        assertEquals(trilha.length, passos.size());
        assertTrue(aval.estavel());
        assertEquals(0, aval.oscilacoes());
        assertEquals(1, aval.entradas());
        assertEquals(0, aval.saidas());
        assertEquals("a trilha inteira ficou dentro", Veredicto.FIRME, passos.get(passos.size() - 1).veredicto());
        assertEquals("os cinco passos firmes depois da afirmacao", 15_000L, aval.tempoFirmeMs());
        for (int i = 0; i < passos.size(); i++) {
            assertEquals(T0 + (long) i * 3_000L, passos.get(i).instanteMs());
            assertEquals(trilha[i], passos.get(i).rssi());
        }
        assertFalse(aval.relatorio().contains("INSTAVEL"));
        assertFalse(aval.relatorio().contains("emudeceu"));
    }

    @Test
    public void oTempoFirmeSomaSoOMeleeiroDeDentro() {
        AvaliadorDeEstabilidade aval = novo();
        afirmarVisita(aval);
        long dentro = aval.entradaAfirmadaEmMs();

        assertEquals("o tempo do candidato nao e visita contada", 0L, aval.tempoFirmeMs());
        aval.registrar(-50, dentro + 1_000L);
        aval.registrar(-51, dentro + 2_500L);
        assertEquals(2_500L, aval.tempoFirmeMs());

        assertEquals(Veredicto.SAIDA, aval.registrar(-90, dentro + SILENCIO + 2_500L).veredicto());
        assertEquals("fora nao acumula tempo de visita", 2_500L, aval.tempoFirmeMs());

        for (int i = 0; i < 3; i++) {
            aval.registrar(-90, dentro + SILENCIO + 4_500L + (long) i * 1_000L);
        }
        assertEquals(2_500L, aval.tempoFirmeMs());
        assertEquals(1, aval.saidas());
    }

    @Test
    public void aTrilhaNAoPodeVoltarNoTempo() {
        AvaliadorDeEstabilidade aval = novo();
        aval.registrar(-50, T0 + 5_000L);

        try {
            aval.registrar(-50, T0 + 4_000L);
            fail("dwell medido com relogio que anda para tras nao e dwell");
        } catch (IllegalArgumentException esperado) {
            assertTrue("a frase nao mostra os dois instantes: " + esperado.getMessage(),
                    esperado.getMessage().contains("a trilha voltou no tempo")
                            && esperado.getMessage().contains(String.valueOf(T0 + 4_000L)));
        }
        assertEquals("a amostra ruim tem de ficar de fora da serie", 1, aval.amostras());
    }

    @Test
    public void aTrilhaInteiraExigeRitmoEPossoRecomecar() {
        AvaliadorDeEstabilidade aval = novo();

        try {
            aval.avaliar(new int[] { -50 }, 0L, T0);
            fail("sem ritmo nao ha trilha");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("o intervalo entre amostras precisa ser positivo"));
        }
        try {
            aval.avaliar(null, 1_000L, T0);
            fail("sem trilha nao ha o que avaliar");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("sem trilha nao ha o que avaliar"));
        }

        afirmarVisita(aval);
        assertTrue(aval.presente());
        aval.reiniciar();

        assertEquals(Estado.FORA, aval.estado());
        assertFalse(aval.presente());
        assertEquals(0, aval.amostras());
        assertTrue(aval.trilhas().isEmpty());
        assertEquals(0, aval.entradas());
        assertEquals(0, aval.saidas());
        assertEquals(0L, aval.tempoFirmeMs());
        assertEquals(-1L, aval.entradaAfirmadaEmMs());
        assertEquals(-1L, aval.saidaAfirmadaEmMs());
        assertFalse(aval.perdeuORastro());

        afirmarVisita(aval);
        assertEquals("o reinicio tem de deixar a trilha nova afirmar de novo", 1, aval.entradas());
        assertEquals(T0 + PERMANENCIA, aval.entradaAfirmadaEmMs());
    }

    @Test
    public void aLeituraEntraPeloMesmoPortoQueONumero() {
        AvaliadorDeEstabilidade aval = novo();
        ZonaConfig zona = ZonaConfig.padraoRecinto("SALA", "Sala");

        Passo passo = aval.registrar(Leitura.ble("TAG1", zona.codigo(), -50, T0, "bancada"));

        assertEquals("vale o instante em que a leitura foi capturada", T0, passo.instanteMs());
        assertEquals(-50, passo.rssi());
        assertEquals(Veredicto.CANDIDATO, passo.veredicto());
        assertEquals(1, aval.trilhas().get(0).amostrasFortes());

        try {
            aval.registrar((Leitura) null);
            fail("leitura ausente tem de dizer isso, nao virar zero dBm");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("nenhuma leitura para avaliar"));
        }

        try {
            aval.registrar(Leitura.ble("TAG2", zona.codigo(), null, T0 + 1_000L, "bancada"));
            fail("sem medida nao ha trilha: um dBm inventado diria estavel o que o radio nunca respondeu");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("leitura sem medida de sinal"));
        }
        assertEquals("a recusa nao virou passo da trilha", 1, aval.amostras());
    }

    @Test
    public void perfilEZoneDAMesmaTrilhaOMesmoJulgamento() {
        int[] trilha = { -50, -55, -60, -70, -80, -90, -90, -50, -50, -50, -50, -50, -50 };

        AvaliadorDeEstabilidade peloPerfil = AvaliadorDeEstabilidade
                .doPerfil(PerfilDeCalibragem.padraoDe(FonteDeCalibragem.BLUETOOTH_BAIXA_ENERGIA));
        AvaliadorDeEstabilidade pelaZona = AvaliadorDeEstabilidade
                .daZona(ZonaConfig.padraoRecinto("SALA", "Sala"));

        List<Passo> doPerfil = peloPerfil.avaliar(trilha, 3_000L, T0);
        List<Passo> daZona = pelaZona.avaliar(trilha, 3_000L, T0);

        assertEquals(doPerfil.size(), daZona.size());
        assertEquals("a trilha desenhada deveria afirmar uma visita", 1, contando(doPerfil, Veredicto.ENTRADA));
        assertEquals(1, peloPerfil.entradas());
        assertEquals(1, pelaZona.entradas());
        for (int i = 0; i < doPerfil.size(); i++) {
            assertEquals("instante " + i + " divergiu", doPerfil.get(i).instanteMs(),
                    daZona.get(i).instanteMs());
            assertEquals("veredicto " + i + " divergiu: " + doPerfil.get(i) + " / " + daZona.get(i),
                    doPerfil.get(i).veredicto(), daZona.get(i).veredicto());
        }
        assertEquals(peloPerfil.relatorio(), pelaZona.relatorio());
    }

    @Test
    public void osNumerosVemDoPerfilSemQuemChamaCopiarSeteArgumentos() {
        PerfilDeCalibragem perfil = PerfilDeCalibragem.deChaves(FonteDeCalibragem.BLUETOOTH_BAIXA_ENERGIA,
                chaves("perfil_ble_rssi_entrada", "-60", "perfil_ble_rssi_saida", "-80", "perfil_ble_rssi_piso",
                        "-90", "perfil_ble_votos_entrada", "2", "perfil_ble_permanencia_ms", "4000",
                        "perfil_ble_silencio_ms", "10000", "perfil_ble_perda_ms", "30000"));

        AvaliadorDeEstabilidade aval = AvaliadorDeEstabilidade.doPerfil(perfil);

        assertEquals(Veredicto.CANDIDATO, aval.registrar(-50, T0).veredicto());
        assertEquals("os quatro mil ms do perfil tem de valer, nao os seis mil da casa", Veredicto.ENTRADA,
                aval.registrar(-50, T0 + 4_000L).veredicto());
        assertEquals("o silencio de dez mil ms do perfil tambem vale", Veredicto.SAIDA,
                aval.registrar(-90, T0 + 15_000L).veredicto());
        assertEquals("a perda de trinta mil ms do perfil tambem vale", Veredicto.PERDA,
                aval.registrar(-90, T0 + 46_000L).veredicto());
        assertTrue(aval.perdeuORastro());
        assertEquals("perda nao soma saida", 1, aval.saidas());

        try {
            AvaliadorDeEstabilidade.doPerfil(null);
            fail("sem perfil nao ha o que avaliar");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("sem perfil nao ha o que avaliar"));
        }
        try {
            AvaliadorDeEstabilidade.daZona(null);
            fail("sem zona nao ha o que avaliar");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("sem zona nao ha o que avaliar"));
        }
    }

    @Test
    public void amostraFracaAcimaDoPisoEiAusenciaNaoRuido() {
        AvaliadorDeEstabilidade aval = novo();

        Passo fraca = aval.registrar(-90, T0);

        assertEquals(ClasseSinal.FORA, fraca.classe());
        assertEquals(Veredicto.AUSENTE, fraca.veredicto());
        assertEquals("evidencia de ausencia nao pode votar em presenca", 0, fraca.amostrasFortes());
        assertEquals(0L, fraca.firmeHaMs());
        assertEquals(Estado.FORA, aval.estado());

        assertEquals("so o degrau abaixo do piso e chao de radio", Veredicto.RUIDO,
                aval.registrar(-96, T0 + 1_000L).veredicto());
        assertEquals(ClasseSinal.RUIDO, aval.trilhas().get(1).classe());
    }

    @Test
    public void oPassoEORelatorioSeContamParaATela() {
        AvaliadorDeEstabilidade aval = novo();
        Passo primeiro = aval.registrar(-50, T0);

        assertTrue("o passo nao se descreve para a tela de sintonia: " + primeiro,
                primeiro.toString().contains("-50dBm") && primeiro.toString().contains("CANDIDATO")
                        && primeiro.toString().contains("1 fortes"));
        assertTrue(aval.toString().contains("AvaliadorDeEstabilidade{-68/-84/-95 votos=3"));
        assertTrue(aval.toString().contains("permanencia=6000ms silencio=16000ms perda=45000ms"));
        assertTrue("o relatorio nao conta a trilha: " + aval.relatorio(),
                aval.relatorio().contains("1 amostras, 0 entrada(s), 0 saida(s), 0 oscilacao(es)"));
        assertTrue(aval.relatorio().contains("0 ms firmes, estado CANDIDATO"));
    }

    private static AvaliadorDeEstabilidade novo() {
        return new AvaliadorDeEstabilidade(ENTRADA, SAIDA, PISO, VOTOS, PERMANENCIA, SILENCIO, PERDA);
    }

    /** A trilha mais comum da loja: sinal forte chegando ate a afirmacao. */
    private static void afirmarVisita(AvaliadorDeEstabilidade aval) {
        aval.registrar(-50, T0);
        aval.registrar(-50, T0 + 3_000L);
        aval.registrar(-50, T0 + PERMANENCIA);
        assertTrue(aval.presente());
    }

    private static int contando(List<Passo> passos, Veredicto procurado) {
        int achados = 0;
        for (Passo passo : passos) {
            if (passo.veredicto() == procurado) {
                achados++;
            }
        }
        return achados;
    }

    private static void cerca(int entrada, int saida, int piso, int votos, long permanencia, long silencio,
            long perda, String frase) {
        try {
            new AvaliadorDeEstabilidade(entrada, saida, piso, votos, permanencia, silencio, perda);
            fail("a casa deixou passar: " + frase);
        } catch (IllegalArgumentException esperado) {
            assertTrue("a cerca mudou de frase: " + esperado.getMessage(),
                    esperado.getMessage().contains(frase));
        }
    }

    private static Map<String, String> chaves(String... pares) {
        Map<String, String> mapa = new HashMap<String, String>();
        for (int i = 0; i < pares.length; i += 2) {
            mapa.put(pares[i], pares[i + 1]);
        }
        return mapa;
    }
}
