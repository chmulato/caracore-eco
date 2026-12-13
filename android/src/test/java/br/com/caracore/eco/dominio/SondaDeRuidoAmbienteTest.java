// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import br.com.caracore.eco.dominio.PerfilDeCalibragem.Chave;
import br.com.caracore.eco.dominio.SugestaoDePerfil.Confiabilidade;

import org.junit.Test;

import java.util.Map;

/**
 * A sonda de ruido ambiente: coleta as duas posicoes da loja e devolve os limiares que aquela sala pediu.
 *
 * O que esta cartilha segura, em linguagem de conta: a sonda so sugere depois de medir de verdade, recusa
 * com frase quando falta medida, e o que ela sugere passa pela mesma cerca que a loja enfrenta ao digitar.
 * As duas folgas que mais machucam se um dia forem afrouxadas sao justamente estas: uma sonda que devolvesse
 * "-120 dBm" por nao ter radio sugeriria um detector que ve o cliente atravessando a parede, e uma sugestao
 * que a escrita recusasse viraria um botao que da erro na cara de quem apertou.
 *
 * Os numeros cobrados abaixo nao sao os que a conta produz: sao os que a sala montada neste teste pediu. Dez
 * amostras de -50 dBm no balcao e dez de -80 dBm na porta tem percentil exato, entao a sugestao tem de sair
 * -50 / -80 com o piso onze dB abaixo da saida. Se alguem mexer na conta, o teste quebra com numero na mao.
 *
 * O relogio entra falso de proposito: "trinta segundos com a unidade no balcao" e o que a loja faz de pe ao
 * lado do leitor, e a cartilha de mesa nao pode depender do relogio do aparelho para julgar a janela.
 */
public class SondaDeRuidoAmbienteTest {

    private static final FonteDeCalibragem BLE = FonteDeCalibragem.BLUETOOTH_BAIXA_ENERGIA;
    private static final long T0 = 1_700_000_000_000L;
    private static final int[] BALCAO = { -50, -50, -50, -50, -50, -50, -50, -50, -50, -50 };
    private static final int[] PORTA = { -80, -80, -80, -80, -80, -80, -80, -80, -80, -80 };

    @Test
    public void abrirRecusaQuemNaoMedeForcaDeSinal() {
        Relogio.Falso relogio = new Relogio.Falso(T0);

        FonteDeCalibragem[] mudas = { FonteDeCalibragem.REDE_LOCAL, FonteDeCalibragem.BLUETOOTH_CLASSICO,
                FonteDeCalibragem.USB_SERIAL };
        for (int i = 0; i < mudas.length; i++) {
            FonteDeCalibragem fonte = mudas[i];
            SondaDeRuidoAmbiente.Abertura abertura = SondaDeRuidoAmbiente.abrir(fonte,
                    PerfilDeCalibragem.padraoDe(fonte), relogio);

            assertFalse(fonte + " nao tem o que sondar", abertura.abriu());
            assertNull("a recusa entregou sonda mesmo assim", abertura.sonda());
            assertTrue(fonte.nomeDeLoja() + ": " + abertura.motivo(),
                    abertura.motivo().contains("nao mede forca de sinal neste app"));
            assertTrue("a recusa nao diz o que a sonda nao tem: " + abertura.motivo(),
                    abertura.motivo().contains("nao tem o que coletar nela"));
        }

        assertTrue(SondaDeRuidoAmbiente.abrir(BLE, PerfilDeCalibragem.padraoDe(BLE), relogio).abriu());
    }

    @Test
    public void abrirRecusaPerfilDeOutraFonteEFaltas() {
        Relogio.Falso relogio = new Relogio.Falso(T0);

        SondaDeRuidoAmbiente.Abertura trocada = SondaDeRuidoAmbiente.abrir(FonteDeCalibragem.REDE_LOCAL,
                PerfilDeCalibragem.padraoDe(BLE), relogio);

        assertFalse("a sonda aceitou o perfil de outra fonte", trocada.abriu());
        assertTrue("a recusa nao nomeia as duas fontes: " + trocada.motivo(),
                trocada.motivo().contains("Bluetooth de baixa energia")
                        && trocada.motivo().contains("Rede local (Wi-Fi)"));
        assertTrue("a recusa nao devolve o que nao foi medido: " + trocada.motivo(),
                trocada.motivo().endsWith("nada foi medido"));

        SondaDeRuidoAmbiente.Abertura semFonte = SondaDeRuidoAmbiente.abrir(null, PerfilDeCalibragem.padraoDe(BLE),
                relogio);
        assertFalse(semFonte.abriu());
        assertTrue("a recusa nao diz o que falta: " + semFonte.motivo(),
                semFonte.motivo().contains("falta fonte, perfil ou relogio"));
        assertFalse(SondaDeRuidoAmbiente.abrir(BLE, null, relogio).abriu());
        assertFalse(SondaDeRuidoAmbiente.abrir(BLE, PerfilDeCalibragem.padraoDe(BLE), null).abriu());
    }

    @Test
    public void aSondaAbreComAJanelaDaCasa() {
        Relogio.Falso relogio = new Relogio.Falso(T0);

        SondaDeRuidoAmbiente.Abertura abertura = SondaDeRuidoAmbiente.abrir(BLE, PerfilDeCalibragem.padraoDe(BLE),
                relogio);
        SondaDeRuidoAmbiente sonda = abertura.sonda();

        assertNotNull(sonda);
        assertTrue("a frase de abertura nao ensina o rito: " + abertura.motivo(),
                abertura.motivo().contains("leve a unidade aos dois pontos"));
        assertSame(BLE, sonda.fonte());
        assertEquals(30_000L, sonda.janelaMs());
        assertEquals(5, sonda.minimoDeAmostras());
        assertEquals(SondaDeRuidoAmbiente.Fase.VAZIA, sonda.fase());
        assertEquals(0, sonda.amostrasDentro());
        assertEquals(0, sonda.amostrasFora());
        assertEquals(30_000L, sonda.faltaDeJanelaMs());
        assertFalse(sonda.janelaCumprida());
        assertFalse(sonda.temAmostraSuficiente());
        assertFalse(sonda.nuvensCruzadas());
        assertTrue("a lista de espera nao fala com a loja: " + sonda.oQueFalta(),
                sonda.oQueFalta().startsWith("a sondagem nao acabou: faltam 5 amostras"));
        assertTrue("a falta nao cita o segundo marcador: " + sonda.oQueFalta(),
                sonda.oQueFalta().contains("ponto de saida"));
        assertTrue("a janela recem-aberta tem de aparecer na falta: " + sonda.oQueFalta(),
                sonda.oQueFalta().endsWith("Nada foi sugerido"));
    }

    @Test
    public void amostraForaDaBandaELeituraAusenteNaoContam() {
        SondaDeRuidoAmbiente sonda = abrirSonda(new Relogio.Falso(T0));

        String embaixo = sonda.registrar(-121, true);
        assertNotNull("-121 dBm nao e uma medida", embaixo);
        assertTrue("a recusa nao cita a banda que o app le: " + embaixo,
                embaixo.contains("[-121]") && embaixo.contains("-120 a 0"));
        assertTrue("a recusa deu a impressao de ter contado: " + embaixo,
                embaixo.contains("nenhuma amostra foi contada"));
        assertNotNull(sonda.registrar(3, false));
        assertEquals(0, sonda.amostrasDentro());
        assertEquals(0, sonda.amostrasFora());

        assertNull("-120 dBm e o chao da banda e entra", sonda.registrar(-120, true));
        assertNull("0 dBm e o teto da banda e entra", sonda.registrar(0, false));
        assertEquals(1, sonda.amostrasDentro());
        assertEquals(1, sonda.amostrasFora());

        String semLeitura = sonda.registrar((Leitura) null, true);
        assertNotNull("leitura ausente tem de ser recusada com frase", semLeitura);
        assertTrue(semLeitura.contains("nenhuma leitura chegou"));
    }

    @Test
    public void aJanelaDeTempoEOMarcadorDecidemAFase() {
        Relogio.Falso relogio = new Relogio.Falso(T0);
        SondaDeRuidoAmbiente sonda = abrirSonda(relogio);

        colher(sonda, relogio, BALCAO, PORTA, 1_000L);

        assertEquals("medida demais, janela de menos", SondaDeRuidoAmbiente.Fase.MEDINDO, sonda.fase());
        assertFalse(sonda.janelaCumprida());
        assertTrue(sonda.temAmostraSuficiente());
        assertEquals(10, sonda.amostrasDentro());
        assertEquals(10, sonda.amostrasFora());
        assertEquals("a janela fechou antes da hora", 10_000L, sonda.faltaDeJanelaMs());
        assertTrue("a falta nao diz quanto tempo falta: " + sonda.oQueFalta(),
                sonda.oQueFalta().contains("10000 ms pela frente"));

        relogio.avancar(10_000L);

        assertEquals(SondaDeRuidoAmbiente.Fase.PRONTA, sonda.fase());
        assertEquals(0L, sonda.faltaDeJanelaMs());
        assertEquals("", sonda.oQueFalta());
    }

    @Test
    public void sugerirAntesDoFimDevolveOFaltaEJoseOsNumeros() {
        Relogio.Falso relogio = new Relogio.Falso(T0);
        SondaDeRuidoAmbiente sonda = abrirSonda(relogio);
        colher(sonda, relogio, BALCAO, PORTA, 1_000L);

        SugestaoDePerfil sugestao = sonda.sugerir();

        assertFalse("a sonda sugeriu com a janela ainda aberta", sugestao.utilizavel());
        assertEquals(Confiabilidade.RECUSADA, sugestao.confiabilidade());
        assertTrue("a recusa nao diz que a sondagem nao acabou: " + sugestao.motivo(),
                sugestao.motivo().startsWith("a sondagem nao acabou"));
        assertTrue(sugestao.motivo().endsWith("Nada foi sugerido"));
        assertTrue("recusa nao pode carregar numero", sugestao.proposta().isEmpty());
        assertTrue(sugestao.paraChaves().isEmpty());
        assertTrue(sugestao.paraChavesDeSondagem(T0).isEmpty());
        assertNull("sem conta de histerese feita nao ha margem a mostrar", sugestao.medicoes());
        assertEquals("a sonda nao chegou a sugerir", sugestao.confiancaDeBalcao());
        assertSame(BLE, sugestao.fonte());
    }

    @Test
    public void aSalaLimpaSugereOsNumerosQueOMedidorPediu() {
        Relogio.Falso relogio = new Relogio.Falso(T0);
        SondaDeRuidoAmbiente sonda = abrirSonda(relogio);
        colher(sonda, relogio, BALCAO, PORTA, 1_000L);
        relogio.avancar(10_000L);

        SugestaoDePerfil sugestao = sonda.sugerir();

        assertTrue(sugestao.motivo(), sugestao.utilizavel());
        assertEquals(String.valueOf(sugestao.proposta()), 6, sugestao.proposta().size());
        assertEquals(Long.valueOf(-50), sugestao.proposta().get(Chave.RSSI_ENTRADA));
        assertEquals(Long.valueOf(-80), sugestao.proposta().get(Chave.RSSI_SAIDA));
        assertEquals("o piso nao ficou onze dB abaixo da saida", Long.valueOf(-91),
                sugestao.proposta().get(Chave.RSSI_PISO));
        assertEquals("a permanencia nao cobriu tres vezes o maior buraco: " + sugestao.proposta(),
                Long.valueOf(3_000), sugestao.proposta().get(Chave.PERMANENCIA_MS));
        assertEquals("os votos nao sairam do ritmo de chegada", Long.valueOf(3),
                sugestao.proposta().get(Chave.VOTOS_ENTRADA));
        assertEquals(Long.valueOf(9_000), sugestao.proposta().get(Chave.SILENCIO_MS));
        assertFalse("a sonda nao desliga a etiqueta, entao nao pode sugerir a perda",
                sugestao.proposta().containsKey(Chave.PERDA_MS));
        assertEquals(Confiabilidade.ALTA, sugestao.confiabilidade());
        assertEquals("folga de sobra entre os dois pontos", sugestao.confiancaDeBalcao());
        assertTrue("a frase nao conta de onde saiu cada numero: " + sugestao.motivo(),
                sugestao.motivo().contains("entram em -50 dBm, saem em -80 dBm, com 30 dB de folga"));
        assertFalse(sonda.nuvensCruzadas());

        SugestaoDePerfil.Medicoes medidas = sugestao.medicoes();
        assertEquals(10, medidas.amostrasDentro());
        assertEquals(10, medidas.amostrasFora());
        assertEquals(30_000L, medidas.janelaMs());
        assertEquals(1_000L, medidas.intervaloMedioMs());
        assertEquals(1_000L, medidas.maiorIntervaloDentroMs());
        assertEquals(30, medidas.margemDb());
        assertEquals(6, sugestao.medidasComoTexto().size());
        assertEquals("1000", sugestao.medidasComoTexto().get("maiorIntervaloMs"));
        assertEquals("-50", sugestao.paraChaves().get("perfil_ble_rssi_entrada"));
        assertFalse("a proposta nao pode escrever no numero vigente sem a loja decidir",
                sugestao.paraChaves().containsKey("perfil_ble_perda_ms"));
    }

    @Test
    public void aFotoGuardadaUsaOFamiliaDaSondagemEPassaPelaCerca() {
        Relogio.Falso relogio = new Relogio.Falso(T0);
        SondaDeRuidoAmbiente sonda = abrirSonda(relogio);
        colher(sonda, relogio, BALCAO, PORTA, 1_000L);
        relogio.avancar(10_000L);

        Map<String, String> foto = sonda.sugerir().paraChavesDeSondagem(T0 + 500L);

        assertEquals(String.valueOf(foto.keySet()), 8, foto.size());
        assertEquals("-50", foto.get("sondagem_ble_rssi_entrada"));
        assertEquals("-80", foto.get("sondagem_ble_rssi_saida"));
        assertEquals("9000", foto.get("sondagem_ble_silencio_ms"));
        assertEquals(String.valueOf(T0 + 500L), foto.get("sondagem_ble_instante_ms"));
        assertEquals("ALTA", foto.get("sondagem_ble_confiabilidade"));
        for (String chave : foto.keySet()) {
            assertTrue("a foto vazou para a familia do numero vigente: " + chave,
                    chave.startsWith("sondagem_ble_"));
        }
        assertTrue("guardar a foto nao pode parecer um ajuste da loja",
                PerfilDeCalibragem.temSondagem(foto));

        PerfilDeCalibragem comAFoto = PerfilDeCalibragem.deChaves(BLE, foto);
        assertEquals(-68, comAFoto.rssiEntrada());
        assertFalse("a foto mudou o numero vigente sem a loja decidir", comAFoto.ajustada(Chave.RSSI_ENTRADA));
        assertEquals("aceitar depois nao pode reaproveitar numero que a escrita recusaria",
                6, PerfilDeCalibragem.pedidosDaSondagem(foto, BLE).size());
    }

    @Test
    public void nuvensQueSeCruzamSaoSaidaLentaNaoConfiancaPlena() {
        Relogio.Falso relogio = new Relogio.Falso(T0);
        SondaDeRuidoAmbiente sonda = abrirSonda(relogio);
        int[] comUmVazio = { -70, -50, -50, -50, -50, -50, -50, -50, -50, -50 };
        int[] comUmEstranho = { -80, -80, -80, -80, -80, -80, -80, -80, -80, -68 };

        colher(sonda, relogio, comUmVazio, comUmEstranho, 1_000L);
        relogio.avancar(10_000L);

        SugestaoDePerfil sugestao = sonda.sugerir();

        assertTrue("as nuvens se cruzam e a sonda nao viu", sonda.nuvensCruzadas());
        assertTrue(sugestao.motivo(), sugestao.utilizavel());
        assertEquals(Confiabilidade.APERTADA, sugestao.confiabilidade());
        assertEquals("os dois pontos se cruzam: as saidas vao demorar", sugestao.confiancaDeBalcao());
        assertEquals("o teto nao saiu do pior sinal de dentro", Long.valueOf(-69),
                sugestao.proposta().get(Chave.RSSI_ENTRADA));
        assertEquals(Long.valueOf(-79), sugestao.proposta().get(Chave.RSSI_SAIDA));
        assertEquals(Long.valueOf(-90), sugestao.proposta().get(Chave.RSSI_PISO));
        assertTrue("a frase da histerese se perdeu: " + sugestao.motivo(),
                sugestao.motivo().contains("nuvens se cruzam"));
    }

    @Test
    public void semFolgaEntreOsPontosNaoHaSugestao() {
        Relogio.Falso relogio = new Relogio.Falso(T0);
        SondaDeRuidoAmbiente sonda = abrirSonda(relogio);
        int[] balcao = { -60, -60, -60, -60, -60 };
        int[] junto = { -58, -58, -58, -58, -58 };

        colher(sonda, relogio, balcao, junto, 1_000L);
        relogio.avancar(25_000L);

        SugestaoDePerfil sugestao = sonda.sugerir();

        assertFalse("a loja tem dois pontos que medem a mesma coisa", sugestao.utilizavel());
        assertEquals(Confiabilidade.RECUSADA, sugestao.confiabilidade());
        assertTrue("a recusa nao nomeia a fonte: " + sugestao.motivo(),
                sugestao.motivo().contains("Bluetooth de baixa energia nao sobrou margem para sugerir"));
        assertNotNull("aqui a conta rodou, so deu zero na folga", sugestao.medicoes());
        assertEquals(-2, sugestao.medicoes().margemDb());
        assertEquals("-2", sugestao.medidasComoTexto().get("margemDb"));
        assertTrue(sugestao.paraChaves().isEmpty());
    }

    @Test
    public void sugestaoQueAEscritaRecusariaNaoSaiPelaPorta() {
        Relogio.Falso relogio = new Relogio.Falso(T0);
        SondaDeRuidoAmbiente sonda = abrirSonda(relogio);
        int[] balcao = { -55, -55, -55, -55, -55 };
        int[] saidaAlta = { -68, -68, -68, -68, -68 };

        colher(sonda, relogio, balcao, saidaAlta, 1_000L);
        relogio.avancar(25_000L);

        SugestaoDePerfil sugestao = sonda.sugerir();

        assertFalse("o piso pedido (-79 dBm) esta fora da faixa que a casa le", sugestao.utilizavel());
        assertTrue("a sonda escondeu o furo da escrita: " + sugestao.motivo(),
                sugestao.motivo().startsWith("a conta fechou, mas a escrita recusaria:"));
        assertTrue(sugestao.motivo().contains("[-79] fora da faixa"));
        assertTrue(sugestao.motivo().contains("-120 e -80"));
        assertEquals(Confiabilidade.RECUSADA, sugestao.confiabilidade());
        assertTrue(sugestao.proposta().isEmpty());
        assertEquals(13, sugestao.medicoes().margemDb());
    }

    @Test
    public void oTetoDeAmostrasNAoEstouraAMemoria() {
        Relogio.Falso relogio = new Relogio.Falso(T0);
        SondaDeRuidoAmbiente sonda = abrirSonda(relogio);
        int aceitas = 0;
        String recusa = null;

        for (int i = 0; i < SondaDeRuidoAmbiente.AMOSTRAS_MAXIMAS_POR_MARCADOR + 4; i++) {
            String motivo = sonda.registrar(-50, true);
            if (motivo == null) {
                aceitas++;
            } else {
                recusa = motivo;
            }
        }

        assertEquals(SondaDeRuidoAmbiente.AMOSTRAS_MAXIMAS_POR_MARCADOR, aceitas);
        assertEquals(SondaDeRuidoAmbiente.AMOSTRAS_MAXIMAS_POR_MARCADOR, sonda.amostrasDentro());
        assertTrue("a recusa nao cita o teto: " + recusa, recusa.contains("4096 amostras"));
        assertTrue("a recusa nao diz que parou: " + recusa, recusa.contains("parou de contar"));

        colher(sonda, relogio, new int[0], PORTA, 1L);
        relogio.moverPara(T0 + 40_000L);

        SugestaoDePerfil sugestao = sonda.sugerir();

        assertTrue("a sonda lotada deixou de sugerir: " + sugestao.motivo(), sugestao.utilizavel());
        assertTrue("o espaco estourado nao foi dito a loja: " + sugestao.motivo(),
                sugestao.motivo().contains("A sonda bateu no teto de amostras por marcador."));
        assertEquals(1_000L, sugestao.proposta().get(Chave.PERMANENCIA_MS).longValue());
        assertEquals("o ritmo inexistente nao pode virar voto inventado", 3,
                sugestao.proposta().get(Chave.VOTOS_ENTRADA).intValue());
    }

    @Test
    public void oResumoFalaONomeDaFonteEOPontoDaColeta() {
        Relogio.Falso relogio = new Relogio.Falso(T0);
        SondaDeRuidoAmbiente sonda = abrirSonda(relogio);

        assertTrue("o resumo nao nomeia a fonte: " + sonda.resumo(), sonda.resumo().contains("sonda ble"));
        assertTrue(sonda.resumo().contains("VAZIA"));
        assertTrue(sonda.resumo().contains("dentro=0 fora=0"));
        assertTrue("o resumo nao mostra a janela: " + sonda.resumo(), sonda.resumo().contains("0/30000ms"));
        assertEquals(sonda.resumo(), sonda.toString());

        sonda.registrar(-50, true);
        relogio.avancar(250L);
        assertTrue("o resumo nao acompanhou a coleta: " + sonda.resumo(), sonda.resumo().contains("dentro=1"));
        assertTrue(sonda.resumo().contains("MEDINDO"));
        assertTrue(sonda.resumo().contains("250/30000ms"));
    }

    @Test
    public void aLeituraEntraPeloMesmoCaminhoDaAmostra() {
        Relogio.Falso relogio = new Relogio.Falso(T0);
        SondaDeRuidoAmbiente sonda = abrirSonda(relogio);
        ZonaConfig zona = ZonaConfig.padraoRecinto("SALA", "Sala");

        assertNull(sonda.registrar(Leitura.ble("TAG1", zona.codigo(), -55, relogio.agoraMillis(), "bancada"),
                true));
        relogio.avancar(1_000L);
        assertNull(sonda.registrar(Leitura.ble("TAG1", zona.codigo(), -58, relogio.agoraMillis(), "bancada"),
                true));
        relogio.avancar(1_000L);
        assertNull(sonda.registrar(Leitura.ble("TAG1", zona.codigo(), -85, relogio.agoraMillis(), "bancada"),
                false));

        assertEquals(2, sonda.amostrasDentro());
        assertEquals(1, sonda.amostrasFora());
        assertEquals(SondaDeRuidoAmbiente.Fase.MEDINDO, sonda.fase());
        assertEquals("o relogio da leitura nao virou medida", 1_000L, sonda.maiorIntervaloDentroMs());
        assertEquals(1_000L, sonda.intervaloMedioDentroMs());
    }

    /**
     * A sonda desenha o chao de radio do recinto. Um numero chutado no lugar da ausencia viraria piso
     * de zona, e o piso errado decide entrada e saida para sempre -- por isso a recusa e o resultado.
     */
    @Test
    public void aLeituraSemMedidaNaoViraAmostraDaSonda() {
        Relogio.Falso relogio = new Relogio.Falso(T0);
        SondaDeRuidoAmbiente sonda = abrirSonda(relogio);
        ZonaConfig zona = ZonaConfig.padraoRecinto("SALA", "Sala");

        String recusa = sonda.registrar(Leitura.ble("TAG1", zona.codigo(), null, relogio.agoraMillis(),
                "bancada"), true);

        assertNotNull("a sonda tinha de dizer que nao contou", recusa);
        assertTrue("a frase nao nomeia a ausencia: " + recusa, recusa.contains("sem medida de sinal"));
        assertEquals(0, sonda.amostrasDentro());
        assertEquals(SondaDeRuidoAmbiente.Fase.VAZIA, sonda.fase());
    }

    @Test
    public void oRitmoInexistenteNAoInventaVotosNemDeixaOCaboSemJanela() {
        Relogio.Falso relogio = new Relogio.Falso(T0);
        SondaDeRuidoAmbiente sonda = abrirSonda(relogio);

        sonda.registrar(-50, true);
        assertEquals("com uma amostra nao existe buraco nenhum", 0L, sonda.maiorIntervaloDentroMs());
        assertEquals("com uma amostra nao existe ritmo nenhum", 0L, sonda.intervaloMedioDentroMs());

        sonda.registrar(-50, true);
        sonda.registrar(-50, true);
        relogio.avancar(2_000L);
        sonda.registrar(-50, true);
        sonda.registrar(-50, true);
        colher(sonda, relogio, new int[0], new int[] { -80, -80, -80, -80, -80 }, 0L);
        relogio.moverPara(T0 + 40_000L);

        SugestaoDePerfil sugestao = sonda.sugerir();

        assertTrue("a sala mediu folga de 30 dB: " + sugestao.motivo(), sugestao.utilizavel());
        assertEquals(String.valueOf(sugestao.proposta()), 6, sugestao.proposta().size());
        assertEquals("o buraco medido tem de governar a permanencia", 6_000L,
                sugestao.proposta().get(Chave.PERMANENCIA_MS).longValue());
        assertEquals("os votos tem de parar no teto da faixa", 8,
                sugestao.proposta().get(Chave.VOTOS_ENTRADA).intValue());
        assertEquals(18_000L, sugestao.proposta().get(Chave.SILENCIO_MS).longValue());
        assertEquals("poucas amostras nao podem prometer confianca", Confiabilidade.RASOADA,
                sugestao.confiabilidade());
        assertEquals("funciona, mas sem folga para o ruido do recinto", sugestao.confiancaDeBalcao());
        assertEquals(2_000L, sugestao.medicoes().maiorIntervaloDentroMs());
        assertEquals(500L, sugestao.medicoes().intervaloMedioMs());
    }

    private static SondaDeRuidoAmbiente abrirSonda(Relogio.Falso relogio) {
        SondaDeRuidoAmbiente.Abertura abertura = SondaDeRuidoAmbiente.abrir(BLE, PerfilDeCalibragem.padraoDe(BLE),
                relogio);
        assertTrue("a sonda do BLE deveria abrir: " + abertura.motivo(), abertura.abriu());
        return abertura.sonda();
    }

    /** Colhe as duas nuvens no ritmo pedido, avancando o relogio entre amostras. */
    private static void colher(SondaDeRuidoAmbiente sonda, Relogio.Falso relogio, int[] dentro, int[] fora,
            long passoMs) {
        for (int i = 0; i < dentro.length; i++) {
            assertNull("amostra de presenca recusada: " + dentro[i], sonda.registrar(dentro[i], true));
            relogio.avancar(passoMs);
        }
        for (int i = 0; i < fora.length; i++) {
            assertNull("amostra de saida recusada: " + fora[i], sonda.registrar(fora[i], false));
            relogio.avancar(passoMs);
        }
    }
}
