package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

/**
 * A calibragem dos tres canais de presenca que o radio vivo de fato consulta.
 *
 * O que esta cartilha segura, caso a tela da calibragem exista: nenhum numero sai do
 * padrao da casa por parse generoso, nenhum teto e inventado na tela (a faixa vem
 * daqui), e o que o operador gravou continua sendo o que o observador usa. A regra
 * que decide o desenho: uma chave torta nunca liga radio nem encurta janela de
 * presenca por acidente, porque o preco de um otimismo aqui e o lojista ver na tela
 * uma contagem que a loja nao mediu.
 *
 * As janelas tem de bater com o literal do observador que as consome: se um dos dois
 * lados se mover sozinho, a tela passa a prometer uma janela que o aparelho nao cumpre.
 */
public class CalibragemDosRadiosTest {

    private static Map<String, String> config(String... pares) {
        Map<String, String> mapa = new HashMap<String, String>();
        for (int i = 0; i < pares.length; i += 2) {
            mapa.put(pares[i], pares[i + 1]);
        }
        return mapa;
    }

    @Test
    public void arquivoNovoUsaOsPadroesDaCasaSemNenhumaChave() {
        CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(new HashMap<String, String>());
        assertEquals(ObservadorBluetooth.JANELA_SEM_SINAL_MS,
                calibragem.valorDe(CalibragemDosRadios.Parametro.JANELA_BLUETOOTH));
        assertEquals(ObservadorRedeWifi.JANELA_SEM_SINAL_MS,
                calibragem.valorDe(CalibragemDosRadios.Parametro.JANELA_REDE));
        assertEquals(30_000L, calibragem.valorDe(CalibragemDosRadios.Parametro.AMOSTRAGEM_BLUETOOTH));
        assertEquals(5_000L, calibragem.valorDe(CalibragemDosRadios.Parametro.VARREDURA_WIFI));
        assertEquals(15_000L, calibragem.valorDe(CalibragemDosRadios.Parametro.INTERVALO_DESCOBERTA));
    }

    @Test
    public void descobertaClassicaContinuaLigadaQuemNuncaDecidiu() {
        // Um aparelho que ninguem mexeu faz hoje descoberta classica: desliga-la pela
        // ausencia da chave seria a tela mudando o comportamento da loja sem pedido.
        assertTrue(CalibragemDosRadios.deConfig(new HashMap<String, String>()).descobertaClassicaLigada());
    }

    /** Varredura de mordida: as seis alavancas, cada uma nos dois extremos da sua faixa. */
    @Test
    public void cadaAlavancaGuardaOsDoisExtremosDaSuaFaixa() {
        CalibragemDosRadios.Parametro[] todas = CalibragemDosRadios.Parametro.values();
        assertEquals("a tela percorre a lista inteira, entao ela tem de ser fechada", 6, todas.length);
        for (CalibragemDosRadios.Parametro parametro : todas) {
            assertFalse("chave sem nome em " + parametro, parametro.chave().isEmpty());
            assertTrue("minimo acima do padrao em " + parametro, parametro.minimo() <= parametro.padrao());
            assertTrue("padrao acima do maximo em " + parametro, parametro.padrao() <= parametro.maximo());
            if (!parametro.ehLigado()) {
                // Nos extremos o numero tem de sobreviver intacto: a tela mostra o que gravou.
                Map<String, String> noMinimo = config(parametro.chave(), String.valueOf(parametro.minimo()));
                Map<String, String> noMaximo = config(parametro.chave(), String.valueOf(parametro.maximo()));
                assertEquals("minimo recusado em " + parametro, parametro.minimo(),
                        CalibragemDosRadios.deConfig(noMinimo).valorDe(parametro));
                assertEquals("maximo recusado em " + parametro, parametro.maximo(),
                        CalibragemDosRadios.deConfig(noMaximo).valorDe(parametro));
            }
        }
    }

    @Test
    public void numeroAbaixoDoPisoVoltaAoPadraoComOPisoEscrito() {
        // O piso e uma trava de entrada, nao conselho: janela de um segundo encerraria
        // presenca a cada intervalo de anuncio, e a loja leria isso como saida de gente.
        CalibragemDosRadios.Parametro janela = CalibragemDosRadios.Parametro.JANELA_BLUETOOTH;
        CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(config(janela.chave(), "1000"));
        assertEquals(janela.padrao(), calibragem.valorDe(janela));
        String motivo = calibragem.motivoDe(janela);
        assertTrue("o motivo nao cita o numero recusado: " + motivo, motivo.contains("1000"));
        assertTrue("o motivo nao cita o piso: " + motivo, motivo.contains(String.valueOf(janela.minimo())));
    }

    @Test
    public void numeroAcimaDoTetoVoltaAoPadraoComOTetoEscrito() {
        CalibragemDosRadios.Parametro janela = CalibragemDosRadios.Parametro.JANELA_REDE;
        CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(
                config(janela.chave(), "999999999999"));
        assertEquals(janela.padrao(), calibragem.valorDe(janela));
        assertTrue("o motivo nao cita o teto: " + calibragem.motivoDe(janela),
                calibragem.motivoDe(janela).contains(String.valueOf(janela.maximo())));
    }

    @Test
    public void textoQueNaoENumeroNaoViraOtimismo() {
        CalibragemDosRadios.Parametro amostragem = CalibragemDosRadios.Parametro.AMOSTRAGEM_BLUETOOTH;
        for (String torto : new String[] {"abc", "3000.5", "30s", "  ", "+-3000"}) {
            CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(config(amostragem.chave(), torto));
            assertEquals("tratamento divergente para [" + torto + "]", amostragem.padrao(),
                    calibragem.valorDe(amostragem));
            String esperado = torto.trim().isEmpty() ? "vazio" : torto;
            assertTrue("o motivo engoliu o valor cru [" + torto + "]: " + calibragem.motivoDe(amostragem),
                    calibragem.motivoDe(amostragem).contains(esperado));
        }
    }

    @Test
    public void descobertaClassicaTortaDesligaEMostraOValorCru() {
        // Aqui o lado conservador e desligar: descoberta classica e o unico canal desta
        // tela que acende o radio por conta propria, entao um parse generoso custaria
        // bateria na loja inteira ate o proximo carregamento. Divergir do ligadoDe da
        // camada de dados e decisao registrada, nao descuido.
        String chave = CalibragemDosRadios.Parametro.DESCOBERTA_CLASSICA_LIGADA.chave();
        for (String torto : new String[] {"sim", "ligado", "", "2", "-1"}) {
            CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(config(chave, torto));
            assertFalse("[" + torto + "] ligou a descoberta classica", calibragem.descobertaClassicaLigada());
            assertFalse("motivo vazio para [" + torto + "]",
                    calibragem.motivoDe(CalibragemDosRadios.Parametro.DESCOBERTA_CLASSICA_LIGADA).isEmpty());
        }
    }

    @Test
    public void somenteZeroUmMovemADescobertaClassica() {
        String chave = CalibragemDosRadios.Parametro.DESCOBERTA_CLASSICA_LIGADA.chave();
        assertTrue(CalibragemDosRadios.deConfig(config(chave, "1")).descobertaClassicaLigada());
        assertFalse(CalibragemDosRadios.deConfig(config(chave, "0")).descobertaClassicaLigada());
        // O espaco em volta do digito e o que o campo de texto devolve: continua sendo a escolha.
        assertTrue(CalibragemDosRadios.deConfig(config(chave, " 1 ")).descobertaClassicaLigada());
    }

    @Test
    public void nenhumaAlavancaDizQueFoiAjustadaSemNinguemTerGravado() {
        CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(new HashMap<String, String>());
        for (CalibragemDosRadios.Parametro parametro : CalibragemDosRadios.Parametro.values()) {
            assertFalse(parametro + " apareceu como ajuste do operador", calibragem.ajustada(parametro));
        }
    }

    @Test
    public void ajustadaSoParaAChaveQueODiscoGuarda() {
        String chave = CalibragemDosRadios.Parametro.VARREDURA_WIFI.chave();
        CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(config(chave, "8000"));
        assertTrue(calibragem.ajustada(CalibragemDosRadios.Parametro.VARREDURA_WIFI));
        assertFalse(calibragem.ajustada(CalibragemDosRadios.Parametro.JANELA_BLUETOOTH));
        assertEquals(8_000L, calibragem.valorDe(CalibragemDosRadios.Parametro.VARREDURA_WIFI));
    }

    /** Uma chave recusada nao contamina as vizinhas: cada alavanca decide sozinha. */
    @Test
    public void umaChaveTortaDeixaAsVizinhasIntactas() {
        Map<String, String> disco = config(
                CalibragemDosRadios.Parametro.JANELA_BLUETOOTH.chave(), "torta",
                CalibragemDosRadios.Parametro.JANELA_REDE.chave(), "120000",
                CalibragemDosRadios.Parametro.INTERVALO_DESCOBERTA.chave(), "20000");
        CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(disco);
        assertEquals(CalibragemDosRadios.Parametro.JANELA_BLUETOOTH.padrao(),
                calibragem.valorDe(CalibragemDosRadios.Parametro.JANELA_BLUETOOTH));
        assertEquals(120_000L, calibragem.valorDe(CalibragemDosRadios.Parametro.JANELA_REDE));
        assertEquals(20_000L, calibragem.valorDe(CalibragemDosRadios.Parametro.INTERVALO_DESCOBERTA));
    }

    @Test
    public void nenhumMotivoSaiVazioNuloOuComCorDeEsquema() {
        CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(
                config(CalibragemDosRadios.Parametro.JANELA_REDE.chave(), "45000"));
        for (CalibragemDosRadios.Parametro parametro : CalibragemDosRadios.Parametro.values()) {
            String motivo = calibragem.motivoDe(parametro);
            assertTrue(parametro + " sem motivo", motivo != null && !motivo.trim().isEmpty());
            assertFalse(parametro + " vazou null no texto: " + motivo, motivo.contains("null"));
            assertFalse(parametro + " vazou o nome da tabela: " + motivo, motivo.contains("config"));
        }
    }

    /**
     * A guarda compara estado depois do toque, nao o mapa aplicado consigo mesmo: duas
     * telas abertas na mesma instancia nao podem escrever uma sobre a outra.
     */
    @Test
    public void aLeituraNaoMudaDepoisDeOMapaTerSidoEditado() {
        String chave = CalibragemDosRadios.Parametro.JANELA_BLUETOOTH.chave();
        Map<String, String> disco = config(chave, "120000");
        CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(disco);
        long lidaAntes = calibragem.valorDe(CalibragemDosRadios.Parametro.JANELA_BLUETOOTH);
        disco.put(chave, "600000");
        disco.put(CalibragemDosRadios.Parametro.JANELA_REDE.chave(), "600000");
        assertEquals("a instancia seguiu o mapa mutavel", lidaAntes,
                calibragem.valorDe(CalibragemDosRadios.Parametro.JANELA_BLUETOOTH));
        assertEquals("a janela de rede entrou por tras numa instancia aberta",
                CalibragemDosRadios.Parametro.JANELA_REDE.padrao(),
                calibragem.valorDe(CalibragemDosRadios.Parametro.JANELA_REDE));
    }

    @Test
    public void zeroNegativoENuloSaoRecusadosNasJanelas() {
        for (CalibragemDosRadios.Parametro parametro : CalibragemDosRadios.Parametro.values()) {
            if (parametro.ehLigado()) {
                continue;
            }
            for (String cru : new String[] {"0", "-1", "-90000"}) {
                CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(
                        config(parametro.chave(), cru));
                assertNotEquals(parametro + " aceitou [" + cru + "] como janela",
                        Long.parseLong(cru), calibragem.valorDe(parametro));
            }
        }
    }

    @Test
    public void oMotivoDizDeOndeVeioONumeroEmUmaLinha() {
        CalibragemDosRadios.Parametro amostragem = CalibragemDosRadios.Parametro.AMOSTRAGEM_BLUETOOTH;
        CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(config(amostragem.chave(), "45000"));
        String motivo = calibragem.motivoDe(amostragem);
        assertTrue("motivo multilineas nao cabe na tela: " + motivo, !motivo.contains("\n"));
        assertTrue("o ajuste gravado nao aparece no motivo: " + motivo, motivo.contains("45000"));
    }
}
