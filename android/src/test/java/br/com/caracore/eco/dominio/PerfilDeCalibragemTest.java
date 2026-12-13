// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import br.com.caracore.eco.dominio.PerfilDeCalibragem.Chave;
import br.com.caracore.eco.dominio.PerfilDeCalibragem.PontoDePerfil;

import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A cerca do perfil de calibragem: a faixa de cada numero, a ordem entre vizinhos e o que o disco
 * devolve quando acha um numero torto.
 *
 * O que esta cartilha segura, em linguagem de conta: os numeros que governam a deteccao nao podem
 * nascer na tela nem no arquivo -- nascem aqui, com chao e teto escritos uma vez so. Se a leitura de
 * um disco torto parasse de funcionar, o aparelho acordaria sem contar ninguem; se a escrita aceitasse
 * uma saida acima da entrada, a loja abriria o app com um detector-oscilador e descobriria o estrago
 * no fechamento do caixa, quando ja nao ha o que fazer com as visitas contadas duas vezes.
 *
 * Por isso cada caso abaixo compara duas coisas: o numero que sai e a frase que sai junto. Numero certo
 * com frase muda nao serve, porque e a frase que o lojista le ao lado do campo.
 */
public class PerfilDeCalibragemTest {

    private static final FonteDeCalibragem BLE = FonteDeCalibragem.BLUETOOTH_BAIXA_ENERGIA;
    private static final FonteDeCalibragem WIFI = FonteDeCalibragem.REDE_LOCAL;
    private static final FonteDeCalibragem CLASSICO = FonteDeCalibragem.BLUETOOTH_CLASSICO;
    private static final FonteDeCalibragem USB = FonteDeCalibragem.USB_SERIAL;

    @Test
    public void oPadraoDaCasaEoMesmoDaZonaDeRecinto() {
        PerfilDeCalibragem ble = PerfilDeCalibragem.padraoDe(BLE);

        assertEquals(-68, ble.rssiEntrada());
        assertEquals(-84, ble.rssiSaida());
        assertEquals(-95, ble.rssiPiso());
        assertEquals(3, ble.votosDeEntrada());
        assertEquals(6_000L, ble.permanenciaMs());
        assertEquals(16_000L, ble.silencioMs());
        assertEquals(45_000L, ble.perdaMs());
        assertEquals(30_000L, ble.janelaDeSondagemMs());
        assertEquals(5, ble.amostrasMinimasDeSondagem());
        assertFalse("o padrao da casa nao pode vir com furo de ordem", ble.temAviso());
        assertFalse(ble.ajustada(Chave.RSSI_ENTRADA));
        assertTrue("a linha nao diz de onde veio o numero: " + ble.motivoDe(Chave.RSSI_ENTRADA),
                ble.motivoDe(Chave.RSSI_ENTRADA).startsWith("padrao da casa"));
    }

    @Test
    public void aPonteSerialNasceDesligada() {
        PerfilDeCalibragem usb = PerfilDeCalibragem.padraoDe(USB);

        assertFalse("a ponte nao pode abrir o conector sem a loja pedir", usb.ponteLigada());
        assertEquals(115_200L, usb.taxaDeBaud());
        assertEquals(800L, usb.prazoSerialMs());
        assertEquals(2, usb.tentativasSerial());
        assertEquals(128, usb.quadroMaximo());
        assertEquals("USB-C / serial nao tem este numero", usb.motivoDe(Chave.RSSI_ENTRADA));
        assertFalse("o bloco do conector nao tem furo de limiar", usb.temAviso());
    }

    @Test
    public void cadaFonteMostraSoAsSuasLinhas() {
        Map<String, String> vazio = new HashMap<String, String>();

        assertEquals(9, PerfilDeCalibragem.deChaves(BLE, vazio).linhasDaTela().size());
        assertEquals(6, PerfilDeCalibragem.deChaves(WIFI, vazio).linhasDaTela().size());
        assertEquals(6, PerfilDeCalibragem.deChaves(CLASSICO, vazio).linhasDaTela().size());
        assertEquals(5, PerfilDeCalibragem.deChaves(USB, vazio).linhasDaTela().size());
        assertEquals("alguma chave ficou sem dono na tela", 26, PerfilDeCalibragem.linhasDeTodas(vazio).size());

        FilaDeCalibragem primeira = PerfilDeCalibragem.deChaves(BLE, vazio).linhasDaTela().get(0);
        assertEquals("perfil_ble_rssi_entrada", primeira.chave());
        assertEquals("ble", primeira.bloco());
        assertEquals("dBm", primeira.unidade());
        assertEquals(-101L, primeira.minimo());
        assertEquals(-40L, primeira.maximo());
        assertEquals(-68L, primeira.padrao());
        assertEquals(-68L, primeira.valor());
        assertFalse(primeira.ajustada());
        assertFalse(primeira.ehLigado());
        assertTrue(primeira.ehIgualAoPadrao());

        List<FilaDeCalibragem> doUsb = PerfilDeCalibragem.deChaves(USB, vazio).linhasDaTela();
        assertEquals("perfil_usb_ponte_ligada", doUsb.get(0).chave());
        assertTrue("o liga/desliga da ponte nao chegou marcado como tal", doUsb.get(0).ehLigado());
        assertEquals("perfil_usb_quadro_maximo", doUsb.get(doUsb.size() - 1).chave());
        assertEquals("usb", doUsb.get(doUsb.size() - 1).bloco());
    }

    @Test
    public void aChaveDeDiscoNomeiaADonaDoNumero() {
        PontoDePerfil achada = PerfilDeCalibragem.deChaveDeDisco("perfil_ble_rssi_saida");
        assertEquals(BLE, achada.fonte());
        assertEquals(Chave.RSSI_SAIDA, achada.chave());

        PontoDePerfil espacada = PerfilDeCalibragem.deChaveDeDisco("  perfil_classico_permanencia_ms  ");
        assertEquals(CLASSICO, espacada.fonte());
        assertEquals(Chave.PERMANENCIA_MS, espacada.chave());

        assertNull("o Wi-Fi nao mede dBm, entao esta chave nao existe",
                PerfilDeCalibragem.deChaveDeDisco("perfil_wifi_rssi_saida"));
        assertNull("votos nao e numero do barramento", PerfilDeCalibragem.deChaveDeDisco("perfil_usb_votos_entrada"));
        assertNull("alavanca do radio nao e perfil", PerfilDeCalibragem.deChaveDeDisco("varredura_wifi_ms"));
        assertNull("foto de sondagem nao e numero vigente",
                PerfilDeCalibragem.deChaveDeDisco("sondagem_ble_rssi_saida"));
        assertNull(PerfilDeCalibragem.deChaveDeDisco("perfil_ble_"));
        assertNull(PerfilDeCalibragem.deChaveDeDisco("perfil_bluetooth_rssi_saida"));
        assertNull(PerfilDeCalibragem.deChaveDeDisco(null));
    }

    @Test
    public void numeroTortoVoltaAoPadraoComFraseQueExplica() {
        PerfilDeCalibragem letrinhas = PerfilDeCalibragem.deChaves(BLE,
                chaves(chave(BLE, Chave.PERMANENCIA_MS), "abc"));

        assertEquals("a leitura nao pode parar por chave torta", 6_000L, letrinhas.permanenciaMs());
        assertTrue("a frase nao nomeia o que achou: " + letrinhas.motivoDe(Chave.PERMANENCIA_MS),
                letrinhas.motivoDe(Chave.PERMANENCIA_MS).contains("[abc] nao e um numero"));
        assertTrue("a frase nao devolve o numero da casa: " + letrinhas.motivoDe(Chave.PERMANENCIA_MS),
                letrinhas.motivoDe(Chave.PERMANENCIA_MS).contains("6000"));
        assertTrue("linha escrita no disco conta como ajuste da loja, mesmo torta",
                letrinhas.ajustada(Chave.PERMANENCIA_MS));

        PerfilDeCalibragem emBranco = PerfilDeCalibragem.deChaves(BLE, chaves(chave(BLE, Chave.VOTOS_ENTRADA), "  "));
        assertEquals(3, emBranco.votosDeEntrada());
        assertTrue("a frase nao diz que o disco estava vazio: " + emBranco.motivoDe(Chave.VOTOS_ENTRADA),
                emBranco.motivoDe(Chave.VOTOS_ENTRADA).contains("valor vazio no disco"));
    }

    @Test
    public void numeroForaDaFaixaNaoEntraPelaLeitura() {
        PerfilDeCalibragem perf = PerfilDeCalibragem.deChaves(BLE, chaves(chave(BLE, Chave.RSSI_ENTRADA), "-30"));

        assertEquals("-30 dBm passa do teto da banda: tinha de ficar o padrao", -68, perf.rssiEntrada());
        assertTrue("a frase de leitura nao cita a faixa: " + perf.motivoDe(Chave.RSSI_ENTRADA),
                perf.motivoDe(Chave.RSSI_ENTRADA).contains("fora da faixa de -101 a -40"));
    }

    @Test
    public void ligaODesligaSoAceitaZeroEUM() {
        PerfilDeCalibragem dois = PerfilDeCalibragem.deChaves(USB, chaves(chave(USB, Chave.PONTE_LIGADA), "2"));
        assertFalse("\"2\" nao liga radio nenhum", dois.ponteLigada());
        assertTrue("a frase nao diz que voltou ao padrao: " + dois.motivoDe(Chave.PONTE_LIGADA),
                dois.motivoDe(Chave.PONTE_LIGADA).startsWith("voltou ao padrao"));

        PerfilDeCalibragem palavra = PerfilDeCalibragem.deChaves(USB,
                chaves(chave(USB, Chave.PONTE_LIGADA), "ligado"));
        assertFalse("sinonimo nao liga a ponte", palavra.ponteLigada());

        PerfilDeCalibragem ligada = PerfilDeCalibragem.deChaves(USB, chaves(chave(USB, Chave.PONTE_LIGADA), "1"));
        assertTrue(ligada.ponteLigada());
        assertTrue(ligada.motivoDe(Chave.PONTE_LIGADA).contains("ligado"));
    }

    @Test
    public void aEscritaRecusaAFaixaCitandoONumeroEOsLimites() {
        AceitacaoDeCalibragem embaixo = PerfilDeCalibragem.validar(BLE, Chave.PERMANENCIA_MS,
                new HashMap<String, String>(), "999");

        assertFalse(embaixo.aceita());
        assertTrue("a recusa nao cita o numero digitado: " + embaixo.motivo(), embaixo.motivo().contains("999"));
        assertTrue("a recusa nao cita o chao: " + embaixo.motivo(), embaixo.motivo().contains("1000"));
        assertTrue("a recusa nao cita o teto: " + embaixo.motivo(), embaixo.motivo().contains("120000"));
        assertEquals("recusa nao pode trazer numero", 0L, embaixo.valor());

        AceitacaoDeCalibragem emcima = PerfilDeCalibragem.validar(BLE, Chave.PERMANENCIA_MS,
                new HashMap<String, String>(), "120001");
        assertFalse(emcima.aceita());
        assertTrue(emcima.motivo().contains("[120001]"));

        AceitacaoDeCalibragem naoNumero = PerfilDeCalibragem.validar(BLE, Chave.PERMANENCIA_MS,
                new HashMap<String, String>(), "uma tarde");
        assertFalse(naoNumero.aceita());
        assertTrue("a escrita engoliria texto se copiasse a leitura: " + naoNumero.motivo(),
                naoNumero.motivo().contains("nao e um numero"));

        AceitacaoDeCalibragem vazia = PerfilDeCalibragem.validar(BLE, Chave.PERMANENCIA_MS,
                new HashMap<String, String>(), "");
        assertFalse("apagar o campo nao grava zero", vazia.aceita());
        assertTrue(vazia.motivo().startsWith("falta o numero"));
    }

    @Test
    public void aEscritaAceitaOLimiteDaFaixaERecusaOFora() {
        Map<String, String> vazio = new HashMap<String, String>();

        assertTrue(PerfilDeCalibragem.validar(BLE, Chave.PERMANENCIA_MS, vazio, "1000").aceita());
        assertTrue(PerfilDeCalibragem.validar(BLE, Chave.PERMANENCIA_MS, vazio, "120000").aceita());

        Map<String, String> cercaFolgada = chaves(chave(BLE, Chave.RSSI_SAIDA), "-110",
                chave(BLE, Chave.RSSI_PISO), "-120");
        assertTrue("o chao da faixa e aceito: " + PerfilDeCalibragem.validar(BLE, Chave.RSSI_ENTRADA, cercaFolgada,
                "-101").motivo(),
                PerfilDeCalibragem.validar(BLE, Chave.RSSI_ENTRADA, cercaFolgada, "-101").aceita());
        AceitacaoDeCalibragem abaixo = PerfilDeCalibragem.validar(BLE, Chave.RSSI_ENTRADA, cercaFolgada, "-102");
        assertFalse(abaixo.aceita());
        assertTrue("recusa de chao tem de citar a faixa, nao a ordem: " + abaixo.motivo(),
                abaixo.motivo().contains("entre -101 e -40"));

        assertTrue("o teto da faixa e aceito: " + PerfilDeCalibragem.validar(BLE, Chave.RSSI_ENTRADA, vazio, "-40")
                .motivo(), PerfilDeCalibragem.validar(BLE, Chave.RSSI_ENTRADA, vazio, "-40").aceita());
        assertFalse(PerfilDeCalibragem.validar(BLE, Chave.RSSI_ENTRADA, vazio, "-39").aceita());

        AceitacaoDeCalibragem igualAoPadrao = PerfilDeCalibragem.validar(BLE, Chave.PERMANENCIA_MS, vazio, "6000");
        assertTrue(igualAoPadrao.motivo(), igualAoPadrao.aceita());
        assertTrue("escrever o numero da casa tem de se anunciar como volta ao padrao: " + igualAoPadrao.motivo(),
                igualAoPadrao.voltouAoPadrao());
    }

    @Test
    public void saidaAcimaDaEntradaNaoEntra() {
        Map<String, String> disco = chaves(chave(BLE, Chave.RSSI_ENTRADA), "-68");

        AceitacaoDeCalibragem aceite = PerfilDeCalibragem.validar(BLE, Chave.RSSI_SAIDA, disco, "-60");

        assertFalse(aceite.aceita());
        assertTrue("a frase nao explica o que aconteceria: " + aceite.motivo(),
                aceite.motivo().contains("detector viraria oscilador"));
        assertTrue("a recusa tem de dizer que nada foi gravado: " + aceite.motivo(),
                aceite.motivo().endsWith("nada foi gravado"));
    }

    @Test
    public void bandaEstreitaDemaisERecusada() {
        Map<String, String> disco = chaves(chave(BLE, Chave.RSSI_ENTRADA), "-68");

        AceitacaoDeCalibragem tres = PerfilDeCalibragem.validar(BLE, Chave.RSSI_SAIDA, disco, "-71");

        assertFalse(tres.aceita());
        assertTrue("a frase nao diz quanta margem sobrou: " + tres.motivo(), tres.motivo().contains("sobram 3 dB"));
        assertTrue("a frase nao cita a exigencia da casa: " + tres.motivo(),
                tres.motivo().contains(String.valueOf(SintoniaRssi.MARGEM_MINIMA_DB)));

        AceitacaoDeCalibragem seis = PerfilDeCalibragem.validar(BLE, Chave.RSSI_SAIDA, disco, "-74");
        assertTrue("a margem minima e o chao, nao o teto: " + seis.motivo(), seis.aceita());
    }

    @Test
    public void pisoAcimaDaSaidaNaoEntra() {
        Map<String, String> disco = chaves(chave(BLE, Chave.RSSI_ENTRADA), "-68", chave(BLE, Chave.RSSI_SAIDA),
                "-84");

        AceitacaoDeCalibragem aceite = PerfilDeCalibragem.validar(BLE, Chave.RSSI_PISO, disco, "-80");

        assertFalse(aceite.aceita());
        assertTrue("a frase nao explica o custo do piso alto: " + aceite.motivo(),
                aceite.motivo().contains("amostra de ruido passaria a votar"));
        assertTrue(PerfilDeCalibragem.validar(BLE, Chave.RSSI_PISO, disco, "-84").aceita());
    }

    @Test
    public void aPerdaNaoPodeVirAntesDoSilencio() {
        Map<String, String> disco = chaves(chave(BLE, Chave.SILENCIO_MS), "16000");

        assertFalse(PerfilDeCalibragem.validar(BLE, Chave.PERDA_MS, disco, "16000").aceita());
        assertFalse(PerfilDeCalibragem.validar(BLE, Chave.PERDA_MS, disco, "15000").aceita());
        AceitacaoDeCalibragem depois = PerfilDeCalibragem.validar(BLE, Chave.PERDA_MS, disco, "17000");
        assertTrue(depois.motivo(), depois.aceita());

        AceitacaoDeCalibragem apertandoOSilencio = PerfilDeCalibragem.validar(BLE, Chave.SILENCIO_MS,
                chaves(chave(BLE, Chave.PERDA_MS), "45000"), "45000");
        assertFalse("a cerca tem de valer dos dois lados", apertandoOSilencio.aceita());
        assertTrue(apertandoOSilencio.motivo().contains("atropela a histerese de saida"));
    }

    @Test
    public void aEsperaTotalDaPonteTemTeto() {
        AceitacaoDeCalibragem noLimite = PerfilDeCalibragem.validar(USB, Chave.PRAZO_SERIAL_MS,
                new HashMap<String, String>(), "5000");
        assertTrue("5000 ms x 3 envios = 15000 ms e o teto exato: " + noLimite.motivo(), noLimite.aceita());

        AceitacaoDeCalibragem passou = PerfilDeCalibragem.validar(USB, Chave.TENTATIVAS,
                chaves(chave(USB, Chave.PRAZO_SERIAL_MS), "5000"), "3");

        assertFalse(passou.aceita());
        assertTrue("a frase nao mostra a conta da espera: " + passou.motivo(), passou.motivo().contains("20000 ms"));
        assertTrue("a frase nao cita o teto da casa: " + passou.motivo(),
                passou.motivo().contains(String.valueOf(PerfilDeCalibragem.ESPERA_SERIAL_MAXIMA_MS)));
    }

    @Test
    public void chaveQueNaoEDaquelaFonteNaoPassa() {
        AceitacaoDeCalibragem wifiRssi = PerfilDeCalibragem.validar(WIFI, Chave.RSSI_ENTRADA,
                new HashMap<String, String>(), "-68");

        assertFalse(wifiRssi.aceita());
        assertTrue("a recusa nao nomeia o motivo: " + wifiRssi.motivo(),
                wifiRssi.motivo().contains("chave que nao e de perfil"));

        assertFalse(PerfilDeCalibragem.validar(USB, Chave.VOTOS_ENTRADA, new HashMap<String, String>(), "3")
                .aceita());
        assertFalse(PerfilDeCalibragem.validar(CLASSICO, Chave.RSSI_PISO, new HashMap<String, String>(), "-95")
                .aceita());
        assertFalse(PerfilDeCalibragem.validar(null, Chave.PERMANENCIA_MS, new HashMap<String, String>(), "6000")
                .aceita());
        assertFalse(PerfilDeCalibragem.validar(BLE, null, new HashMap<String, String>(), "6000").aceita());
    }

    @Test
    public void oNumeroCertoComOVizinhoTortoTambemRecusa() {
        Map<String, String> disco = chaves(chave(BLE, Chave.RSSI_SAIDA), "-84");

        AceitacaoDeCalibragem aceite = PerfilDeCalibragem.validar(BLE, Chave.RSSI_ENTRADA, disco, "-86");

        assertFalse("-86 dBm esta dentro da faixa da entrada, mas a saida -84 ficaria acima", aceite.aceita());
        assertTrue("a frase falou so da faixa e escondeu a ordem: " + aceite.motivo(),
                aceite.motivo().contains("oscilador"));
    }

    @Test
    public void pedidosDePadraoSaoAsChavesDaFonteComOsNumerosDaCasa() {
        Map<String, String> pedidos = PerfilDeCalibragem.pedidosDePadrao(BLE);

        assertEquals(9, pedidos.size());
        assertEquals("-68", pedidos.get(chave(BLE, Chave.RSSI_ENTRADA)));
        assertEquals("6000", pedidos.get(chave(BLE, Chave.PERMANENCIA_MS)));
        assertEquals("45000", pedidos.get(chave(BLE, Chave.PERDA_MS)));
        for (String chave : pedidos.keySet()) {
            assertTrue("chave fora da familia do perfil: " + chave, chave.startsWith("perfil_ble_"));
        }
        assertEquals(5, PerfilDeCalibragem.pedidosDePadrao(USB).size());
        assertEquals("0", PerfilDeCalibragem.pedidosDePadrao(USB).get(chave(USB, Chave.PONTE_LIGADA)));
    }

    @Test
    public void aFotoDaSondagemMoraEmOutraFamiliaDeChaves() {
        assertEquals("sondagem_ble_permanencia_ms", PerfilDeCalibragem.chaveDeSondagem(BLE, Chave.PERMANENCIA_MS));
        assertEquals("sondagem_ble_instante_ms",
                PerfilDeCalibragem.chaveDeSondagem(BLE, PerfilDeCalibragem.SUFIXO_INSTANTE));
        assertEquals("sondagem_classico_confiabilidade",
                PerfilDeCalibragem.chaveDeSondagem(CLASSICO, PerfilDeCalibragem.SUFIXO_CONFIABILIDADE));

        assertEquals(11, PerfilDeCalibragem.chavesDeSondagemDe(BLE).size());
        assertEquals(7, PerfilDeCalibragem.chavesDeSondagemDe(USB).size());
        assertEquals(9, PerfilDeCalibragem.chavesDePerfilDe(BLE).size());
        assertFalse("a foto nao pode ocupar a chave do numero vigente",
                PerfilDeCalibragem.chavesDeSondagemDe(BLE).contains("perfil_ble_rssi_saida"));
        assertTrue("a limpeza da foto nao acharia o proprio numero",
                PerfilDeCalibragem.chavesDeSondagemDe(BLE).contains("sondagem_ble_rssi_saida"));
        assertNull("confiabilidade nao e numero de perfil",
                PerfilDeCalibragem.deChaveDeDisco("sondagem_ble_confiabilidade"));

        assertFalse(PerfilDeCalibragem.temSondagem(new HashMap<String, String>()));
        assertFalse(PerfilDeCalibragem.temSondagem(null));
        assertFalse("perfil gravado nao e sondagem",
                PerfilDeCalibragem.temSondagem(chaves(chave(BLE, Chave.RSSI_SAIDA), "-90")));
        assertTrue(PerfilDeCalibragem.temSondagem(chaves("sondagem_usb_instante_ms", "1700000000000")));
    }

    @Test
    public void aFotoDaSondagemERespondidaPorFonte() {
        assertFalse("disco vazio nao tem foto de fonte nenhuma",
                PerfilDeCalibragem.temSondagem(new HashMap<String, String>(), BLE));
        assertFalse(PerfilDeCalibragem.temSondagem(null, BLE));
        assertFalse("fonte que nao existe nao pode ter foto",
                PerfilDeCalibragem.temSondagem(chaves("sondagem_ble_instante_ms", "1700000000000"), null));

        Map<String, String> soBle = chaves("sondagem_ble_rssi_saida", "-88");
        assertTrue(PerfilDeCalibragem.temSondagem(soBle, BLE));
        assertFalse("a foto do Bluetooth nao pode aparecer como sugestao na aba da rede local",
                PerfilDeCalibragem.temSondagem(soBle, WIFI));
        assertTrue("a pergunta do disco inteiro continua valendo", PerfilDeCalibragem.temSondagem(soBle));

        // O carimbo sozinho tambem e decisao pendente: e a mesma familia que a camada de dados apaga quando
        // a loja descarta, entao a pergunta tem de cobrir o que a resposta cobre.
        Map<String, String> soCarimbo = chaves("sondagem_classico_confiabilidade",
                SugestaoDePerfil.Confiabilidade.RASOADA.name());
        assertTrue("foto sem numero sumiria da tela sem que ninguem a tivesse descartado",
                PerfilDeCalibragem.temSondagem(soCarimbo, CLASSICO));
        assertFalse(PerfilDeCalibragem.temSondagem(soCarimbo, BLE));

        assertFalse("numero vigente nao e foto de sondagem",
                PerfilDeCalibragem.temSondagem(chaves("perfil_ble_rssi_saida", "-90"), BLE));
        assertFalse("a foto do BLE nao mora na familia do USB-C",
                PerfilDeCalibragem.temSondagem(chaves("sondagem_ble_instante_ms", "1700000000000"), USB));
    }

    @Test
    public void aFotoAceitaMaisTardePassaPelaMesmaCerca() {
        Map<String, String> disco = chaves("sondagem_ble_rssi_entrada", "-60", "sondagem_ble_rssi_saida", "-80",
                "sondagem_ble_rssi_piso", "-91", "sondagem_ble_permanencia_ms", "9000",
                "sondagem_ble_votos_entrada", "4", "sondagem_ble_silencio_ms", "27000",
                "sondagem_ble_instante_ms", "1700000000000", "sondagem_ble_confiabilidade",
                SugestaoDePerfil.Confiabilidade.ALTA.name());

        Map<String, String> pedidos = PerfilDeCalibragem.pedidosDaSondagem(disco, BLE);

        assertEquals("a foto inteira era honesta: " + pedidos, 6, pedidos.size());
        assertEquals("-60", pedidos.get(chave(BLE, Chave.RSSI_ENTRADA)));
        assertEquals("27000", pedidos.get(chave(BLE, Chave.SILENCIO_MS)));
        assertFalse("a sonda nao mede ausencia, entao a perda nao sai da foto",
                pedidos.containsKey(chave(BLE, Chave.PERDA_MS)));
        assertFalse("a foto nao escreve na familia perfil_ por si so",
                pedidos.containsKey("sondagem_ble_rssi_saida"));
        assertTrue("a foto de uma fonte vazou para outra",
                PerfilDeCalibragem.pedidosDaSondagem(disco, USB).isEmpty());
        assertTrue(PerfilDeCalibragem.pedidosDaSondagem(null, BLE).isEmpty());
        assertTrue(PerfilDeCalibragem.pedidosDaSondagem(disco, null).isEmpty());
    }

    @Test
    public void numeroDaFotoQueHojePassariaDaCercaFicaDeFora() {
        Map<String, String> disco = chaves("sondagem_ble_rssi_saida", "-70", "sondagem_ble_rssi_piso", "-95");

        Map<String, String> pedidos = PerfilDeCalibragem.pedidosDaSondagem(disco, BLE);

        assertEquals("a entrada vigente (-68) nao deixa a saida -70 entrar: " + pedidos, 1, pedidos.size());
        assertFalse(pedidos.containsKey(chave(BLE, Chave.RSSI_SAIDA)));
        assertEquals("-95", pedidos.get(chave(BLE, Chave.RSSI_PISO)));
    }

    @Test
    public void aLeituraAvisaOFuroDeOrdemSemPararDeFuncionar() {
        Map<String, String> disco = chaves(chave(BLE, Chave.RSSI_ENTRADA), "-100", chave(BLE, Chave.RSSI_SAIDA),
                "-95", chave(BLE, Chave.RSSI_PISO), "-80");

        PerfilDeCalibragem ble = PerfilDeCalibragem.deChaves(BLE, disco);

        assertTrue("disco torto passou sem aviso", ble.temAviso());
        assertEquals(String.valueOf(ble.avisos()), 2, ble.avisos().size());
        assertTrue("o aviso nao nomeia a fonte: " + ble.avisos().get(0),
                ble.avisos().get(0).contains(BLE.nomeDeLoja()));
        assertTrue("o aviso nao cita a ordem furada: " + ble.avisos().get(0),
                ble.avisos().get(0).contains("oscilador"));
        assertTrue("o segundo aviso nao e o do piso: " + ble.avisos().get(1),
                ble.avisos().get(1).contains("piso de ruido"));
        assertEquals("o numero gravado nao pode sumir da leitura por causa do vizinho", -100, ble.rssiEntrada());
        assertEquals(-95, ble.rssiSaida());
        assertEquals(-80, ble.rssiPiso());
        assertEquals("a leitura inventou um ajuste que ninguem gravou", 6_000L, ble.permanenciaMs());
        assertFalse("a leitura inventou uma janela de silencio", ble.avisos().get(1).contains("silencio"));
    }

    @Test
    public void aDivergenciaDaZonaDizQuemConta() {
        PerfilDeCalibragem ble = PerfilDeCalibragem.padraoDe(BLE);
        assertTrue("o padrao da casa tem de bater com o da zona de recinto: "
                + ble.divergeDe(ZonaConfig.padraoRecinto("BALCAO", "Balcao")),
                ble.divergeDe(ZonaConfig.padraoRecinto("BALCAO", "Balcao")).isEmpty());

        ZonaConfig outra = new ZonaConfig("Z1", "Zona 1", ZonaConfig.TIPO_AREA, -70, -90, -100, 3, 8_000L, 2,
                16_000L, 20_000L, 45_000L, false, 600_000L, 10_800_000L);
        List<String> linhas = ble.divergeDe(outra);

        assertEquals(String.valueOf(linhas), 4, linhas.size());
        for (int i = 0; i < linhas.size(); i++) {
            assertTrue("a linha nao devolve quem governa: " + linhas.get(i),
                    linhas.get(i).contains("quem conta e a zona"));
            assertTrue("a linha nao nomeia a zona: " + linhas.get(i), linhas.get(i).contains("Z1"));
        }
        assertTrue("o numero da zona nao apareceu na frase: " + linhas.get(0), linhas.get(0).contains("-70"));
        assertTrue("o numero do perfil nao apareceu na frase: " + linhas.get(0), linhas.get(0).contains("-68"));
        assertTrue("a janela de permanencia tem de entrar na conta: " + linhas.get(3),
                linhas.get(3).contains("8000 ms firmes"));

        assertTrue("o bloco do conector nao tem zona a julgar",
                PerfilDeCalibragem.padraoDe(USB).divergeDe(outra).isEmpty());
        assertTrue(ble.divergeDe(null).isEmpty());
    }

    @Test
    public void osQuatroPerfisSaiemDeUmaLeituraSoNaOrdemDaTela() {
        Map<String, String> disco = chaves(chave(WIFI, Chave.PERMANENCIA_MS), "9000",
                chave(USB, Chave.PRAZO_SERIAL_MS), "1200");

        Map<FonteDeCalibragem, PerfilDeCalibragem> perfis = PerfilDeCalibragem.todos(disco);

        assertEquals(4, perfis.size());
        assertEquals(PerfilDeCalibragem.fontesNaOrdemDaTela().size(), perfis.size());
        FonteDeCalibragem[] ordem = perfis.keySet().toArray(new FonteDeCalibragem[0]);
        assertSame(BLE, ordem[0]);
        assertSame(WIFI, ordem[1]);
        assertSame(CLASSICO, ordem[2]);
        assertSame(USB, ordem[3]);
        assertEquals(9_000L, perfis.get(WIFI).permanenciaMs());
        assertEquals(1_200L, perfis.get(USB).prazoSerialMs());
        assertEquals("o numero do Wi-Fi nao pode valer para o classico", 6_000L,
                perfis.get(CLASSICO).permanenciaMs());
        assertSame(WIFI, perfis.get(WIFI).fonte());
    }

    @Test
    public void osNumerosVoltamParaODiscoPeloMesmoNomeQueSairam() {
        PerfilDeCalibragem ble = PerfilDeCalibragem.deChaves(BLE, chaves(chave(BLE, Chave.RSSI_SAIDA), "-90"));

        Map<String, String> gravadas = ble.paraChaves();

        assertEquals(9, gravadas.size());
        assertEquals("-90", gravadas.get("perfil_ble_rssi_saida"));
        assertEquals(-90, Integer.parseInt(gravadas.get("perfil_ble_rssi_saida")));
        assertEquals("o round-trip nao pode criar furo: " + ble.avisos(), 0, ble.avisos().size());
        assertEquals(-90, PerfilDeCalibragem.deChaves(BLE, gravadas).rssiSaida());
    }

    @Test
    public void fonteTemNomeDeLojaEChaveDeDisco() {
        assertEquals("ble", BLE.chave());
        assertEquals("wifi", WIFI.chave());
        assertEquals("classico", CLASSICO.chave());
        assertEquals("usb", USB.chave());
        assertEquals("Bluetooth de baixa energia", BLE.nomeDeLoja());
        assertEquals("USB-C / serial", USB.nomeDeLoja());

        assertSame(BLE, FonteDeCalibragem.deChave("ble"));
        assertSame(USB, FonteDeCalibragem.deChave("  usb "));
        assertNull("o disco escreve minusculo: maiusculo nao e fonte", FonteDeCalibragem.deChave("BLE"));
        assertNull("audio e o tom do fone, nao uma fonte de contagem", FonteDeCalibragem.deChave("audio"));
        assertNull(FonteDeCalibragem.deChave(null));
        assertTrue("so o BLE enxerga dBm hoje", BLE.medeForcaDeSinal());
        assertFalse(WIFI.medeForcaDeSinal());
        assertFalse(CLASSICO.medeForcaDeSinal());
        assertFalse(USB.medeForcaDeSinal());
    }

    private static Map<String, String> chaves(String... pares) {
        Map<String, String> mapa = new HashMap<String, String>();
        for (int i = 0; i < pares.length; i += 2) {
            mapa.put(pares[i], pares[i + 1]);
        }
        return mapa;
    }

    private static String chave(FonteDeCalibragem fonte, Chave chave) {
        return PerfilDeCalibragem.chaveDeDisco(fonte, chave);
    }
}
