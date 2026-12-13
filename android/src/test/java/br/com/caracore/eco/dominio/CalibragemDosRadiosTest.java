// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.List;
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

    // ------------------------------------------------------- a superficie que a tela consome

    @Test
    public void asSeisAlavancasAparecemNaTelaComFaixaNomeEMotivo() {
        CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(new HashMap<String, String>());
        List<FilaDeCalibragem> linhas = calibragem.linhasDaTela();
        assertEquals("a tela lista uma linha por alavanca", CalibragemDosRadios.Parametro.values().length,
                linhas.size());
        for (int i = 0; i < linhas.size(); i++) {
            FilaDeCalibragem fila = linhas.get(i);
            CalibragemDosRadios.Parametro parametro = CalibragemDosRadios.Parametro.values()[i];
            assertEquals("a ordem da tela mudou", parametro.chave(), fila.chave());
            assertEquals(parametro + " perdeu o piso", parametro.minimo(), fila.minimo());
            assertEquals(parametro + " perdeu o teto", parametro.maximo(), fila.maximo());
            assertEquals(parametro + " perdeu o padrao", parametro.padrao(), fila.padrao());
            assertEquals(parametro + " nao comeca no padrao", parametro.padrao(), fila.valor());
            assertTrue(parametro + " sem nome para a tela", fila.nome().length() > 0);
            assertFalse(parametro + " veio ajustada do arquivo virgem", fila.ajustada());
            assertTrue(parametro + " nao esta de volta ao padrao", fila.ehIgualAoPadrao());
            String motivo = fila.motivo();
            assertTrue(parametro + " chegou sem motivo", motivo != null && motivo.length() > 0);
            assertFalse(parametro + " com motivo de varias linhas: " + motivo, motivo.contains("\n"));
        }
    }

    @Test
    public void aTelaMostraONumeroGravadoEQuemOMudou() {
        CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(config(
                CalibragemDosRadios.Parametro.JANELA_BLUETOOTH.chave(), "120000",
                CalibragemDosRadios.Parametro.DESCOBERTA_CLASSICA_LIGADA.chave(), "0"));
        FilaDeCalibragem janela = linha(calibragem, CalibragemDosRadios.Parametro.JANELA_BLUETOOTH);
        assertEquals(120_000L, janela.valor());
        assertTrue("o ajuste da loja sumiu da linha", janela.ajustada());
        assertFalse("numero gravado apareceu como padrao", janela.ehIgualAoPadrao());
        assertTrue("o motivo nao diz que foi a loja: " + janela.motivo(),
                janela.motivo().contains("loja") && janela.motivo().contains("120000"));
        FilaDeCalibragem descoberta = linha(calibragem, CalibragemDosRadios.Parametro.DESCOBERTA_CLASSICA_LIGADA);
        assertEquals(0L, descoberta.valor());
        assertTrue("desligar por escolha apareceu como padrao", descoberta.ajustada());
        assertEquals(1L, descoberta.padrao());
        assertFalse("desligado e justamente o que nao e o padrao", descoberta.ehIgualAoPadrao());
        // A alavanca que ninguem tocou continua dizendo a verdade: padrao, nao ajustada.
        FilaDeCalibragem varredura = linha(calibragem, CalibragemDosRadios.Parametro.VARREDURA_WIFI);
        assertFalse(varredura.ajustada());
        assertTrue(varredura.ehIgualAoPadrao());
    }

    @Test
    public void aTelaNaoEscondeONumeroTortoQueODiscoGuarda() {
        CalibragemDosRadios calibragem = CalibragemDosRadios.deConfig(config(
                CalibragemDosRadios.Parametro.VARREDURA_WIFI.chave(), "999999"));
        FilaDeCalibragem varredura = linha(calibragem, CalibragemDosRadios.Parametro.VARREDURA_WIFI);
        assertEquals("a tela mostrou o numero torto como se valesse",
                CalibragemDosRadios.Parametro.VARREDURA_WIFI.padrao(), varredura.valor());
        assertTrue("alguem gravou isto, a tela tem de dizer", varredura.ajustada());
        assertTrue("o motivo nao confessa o teto: " + varredura.motivo(),
                varredura.motivo().contains("999999")
                        && varredura.motivo().contains(String.valueOf(
                                CalibragemDosRadios.Parametro.VARREDURA_WIFI.maximo())));
    }

    @Test
    public void validarRecusaAbaixoDoPisoEDeixaOLimiteEscrito() {
        CalibragemDosRadios.Parametro janela = CalibragemDosRadios.Parametro.JANELA_BLUETOOTH;
        AceitacaoDeCalibragem aceite = CalibragemDosRadios.validar(janela, "600");
        assertFalse("[600] passou como janela de ausencia", aceite.aceita());
        assertEquals("recusa nao pode devolver numero para gravar", 0L, aceite.valor());
        assertFalse(aceite.voltouAoPadrao());
        assertTrue("a recusa nao cita o piso: " + aceite.motivo(),
                aceite.motivo().contains(String.valueOf(janela.minimo())) && aceite.motivo().contains("600"));
        assertTrue("a recusa nao diz que nada foi gravado: " + aceite.motivo(),
                aceite.motivo().contains("nada foi gravado"));
    }

    @Test
    public void validarRecusaAcimaDoTetoEmCadaAlavancaDeNumero() {
        for (CalibragemDosRadios.Parametro parametro : CalibragemDosRadios.Parametro.values()) {
            if (parametro.ehLigado()) {
                continue;
            }
            String acima = String.valueOf(parametro.maximo() + 1L);
            AceitacaoDeCalibragem aceite = CalibragemDosRadios.validar(parametro, acima);
            assertFalse(parametro + " aceitou " + acima, aceite.aceita());
            assertTrue(parametro + " nao citou o teto em " + aceite.motivo(),
                    aceite.motivo().contains(String.valueOf(parametro.maximo())));
        }
    }

    @Test
    public void validarRecusaTextoQueNaoENumeroEValorVazio() {
        CalibragemDosRadios.Parametro amostragem = CalibragemDosRadios.Parametro.AMOSTRAGEM_BLUETOOTH;
        for (String cru : new String[] {"duas horas", "30.5", "30 000", "", "   ", "-45000"}) {
            AceitacaoDeCalibragem aceite = CalibragemDosRadios.validar(amostragem, cru);
            assertFalse("[" + cru + "] passou como cadencia", aceite.aceita());
            assertTrue("[" + cru + "] sem nome da alavanca na recusa: " + aceite.motivo(),
                    aceite.motivo().contains(amostragem.nome()));
        }
    }

    @Test
    public void validarAceitaOPisoEOTetoDeCadaAlavancaDeNumero() {
        for (CalibragemDosRadios.Parametro parametro : CalibragemDosRadios.Parametro.values()) {
            if (parametro.ehLigado()) {
                continue;
            }
            long[] bordas = { parametro.minimo(), parametro.maximo() };
            for (int i = 0; i < bordas.length; i++) {
                String cru = String.valueOf(bordas[i]);
                AceitacaoDeCalibragem aceite = CalibragemDosRadios.validar(parametro, cru);
                assertTrue(parametro + " recusou a propria borda " + cru + ": " + aceite.motivo(),
                        aceite.aceita());
                assertEquals(parametro + " gravou outro numero alem de " + cru, bordas[i], aceite.valor());
                assertFalse(parametro + " chamou a borda de padrao", aceite.voltouAoPadrao());
            }
        }
    }

    @Test
    public void validarNumeroIgualAoPadraoAnunciaAVolta() {
        CalibragemDosRadios.Parametro rede = CalibragemDosRadios.Parametro.JANELA_REDE;
        AceitacaoDeCalibragem aceite = CalibragemDosRadios.validar(rede,
                "  " + rede.padrao() + " ");
        assertTrue("o padrao digitado foi recusado: " + aceite.motivo(), aceite.aceita());
        assertEquals(rede.padrao(), aceite.valor());
        assertTrue("gravar o padrao nao se anunciou como volta: " + aceite.motivo(),
                aceite.voltouAoPadrao() && aceite.motivo().contains("padrao da casa"));
    }

    @Test
    public void validarDoLigadoSoAceitaZeroUMesmoEscrito() {
        CalibragemDosRadios.Parametro descoberta = CalibragemDosRadios.Parametro.DESCOBERTA_CLASSICA_LIGADA;
        AceitacaoDeCalibragem ligado = CalibragemDosRadios.validar(descoberta, " 1 ");
        assertTrue(ligado.motivo(), ligado.aceita());
        assertEquals(1L, ligado.valor());
        assertTrue("o padrao reescrito nao se anunciou como volta: " + ligado.motivo(),
                ligado.voltouAoPadrao());
        AceitacaoDeCalibragem desligado = CalibragemDosRadios.validar(descoberta, "0");
        assertTrue(desligado.motivo(), desligado.aceita());
        assertEquals(0L, desligado.valor());
        assertFalse("desligar a descoberta e um ajuste da loja", desligado.voltouAoPadrao());
        for (String cru : new String[] {"sim", "ligado", "2", "-1", "", "  "}) {
            AceitacaoDeCalibragem aceite = CalibragemDosRadios.validar(descoberta, cru);
            assertFalse("[" + cru + "] acendeu o radio", aceite.aceita());
            assertTrue("[" + cru + "] sem dizer a opcao possivel: " + aceite.motivo(),
                    aceite.motivo().contains("ligado ou desligado"));
        }
    }

    @Test
    public void chaveDeForaNaoTemDonoNestaCalibragem() {
        for (CalibragemDosRadios.Parametro parametro : CalibragemDosRadios.Parametro.values()) {
            assertEquals("a chave " + parametro.chave() + " nao voltou para a propria alavanca",
                    parametro, CalibragemDosRadios.deChave(parametro.chave()));
        }
        assertEquals("wifi vizinho nao e desta tela", null, CalibragemDosRadios.deChave("wifi_vizinhos_ligado"));
        assertEquals(null, CalibragemDosRadios.deChave(null));
        assertEquals("a chave do tom nao e das alavancas de radio", null,
                CalibragemDosRadios.deChave(PerfilDeSinalUsb.CHAVE_FREQUENCIA));
    }

    @Test
    public void todoTextoQueATelaRecebeEAsciiDeUmaLinhaSo() {
        String[] crus = { "", "   ", "abc", "-5", "0", "1", "45000", "999999999999" };
        for (CalibragemDosRadios.Parametro parametro : CalibragemDosRadios.Parametro.values()) {
            semAcento(parametro.nome(), parametro.chave());
            semAcento(parametro.unidade(), parametro.chave());
            for (int i = 0; i < crus.length; i++) {
                semAcento(CalibragemDosRadios.validar(parametro, crus[i]).motivo(),
                        parametro.chave() + " <- [" + crus[i] + "]");
            }
            List<FilaDeCalibragem> linhas = CalibragemDosRadios.deConfig(config(parametro.chave(), "45000"))
                    .linhasDaTela();
            assertEquals("a tela perdeu uma linha", CalibragemDosRadios.Parametro.values().length, linhas.size());
            semAcento(linhas.get(parametro.ordinal()).motivo(), parametro.chave());
            semAcento(linhas.get(parametro.ordinal()).nome(), parametro.chave());
        }
    }

    @Test
    public void asAlavancasSabemEmQueBlocoDaTelaMoram() {
        Map<String, Integer> porBloco = new HashMap<String, Integer>();
        for (FilaDeCalibragem fila : CalibragemDosRadios.deConfig(new HashMap<String, String>()).linhasDaTela()) {
            String bloco = fila.bloco();
            semAcento(bloco, fila.chave());
            Integer vistas = porBloco.get(bloco);
            porBloco.put(bloco, Integer.valueOf(vistas == null ? 1 : vistas.intValue() + 1));
        }
        assertEquals("duas alavancas de leitura principal", Integer.valueOf(2), porBloco.get("ble"));
        assertEquals("duas alavancas de rede", Integer.valueOf(2), porBloco.get("wifi"));
        assertEquals("duas alavancas de descoberta complementar", Integer.valueOf(2), porBloco.get("classico"));
        assertEquals("as seis alavancas estao em tres blocos", 3, porBloco.size());
    }

    private static void semAcento(String texto, String deOnde) {
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            assertTrue(deOnde + " trouxe o byte " + (int) c + " em [" + texto + "]", c >= 32 && c < 127);
        }
    }

    private static FilaDeCalibragem linha(CalibragemDosRadios calibragem,
            CalibragemDosRadios.Parametro parametro) {
        List<FilaDeCalibragem> linhas = calibragem.linhasDaTela();
        assertEquals("a lista da tela nao tem seis linhas", CalibragemDosRadios.Parametro.values().length,
                linhas.size());
        return linhas.get(parametro.ordinal());
    }
}
