// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Cartilha da linha que o console escreve por item e por zona.
 *
 * O que ela prende, na ordem em que o dono pediu:
 *
 * - A regra mais antiga da casa: tag que nao esta no cadastro (ou nao tem unidade,
 *   ou esta desativada) nao ganha linha de presenca. Ganha recusa com nome, e o
 *   motivo da recusa e a propria regra escrita.
 * - Falso positivo nao existe: so {@link LinhaDeCobertura.Veredito#CONFIRMADA}
 *   aparece quando o motor disse PRESENTE, e ainda assim so com Bluetooth dentro
 *   da faixa calibrada ou com o toque do operador.
 * - Alavanca desligada nao apaga a amostra: ela vira estado incerto com o nome de
 *   quem foi recusado, para o lojista entender por que a linha nao afirma.
 * - O raio inicial aparece na linha do item, declarado ou nao declarado, e nunca
 *   como zero inventado.
 * - Cor nao passa por aqui, e numero de esquema tambem nao.
 */
public class LinhaDeCoberturaTest {

    private static final ZonaConfig SALAO = ZonaConfig.padraoRecinto("SALAO", "Salao");
    private static final RaioDeAcao OITO_M = RaioDeAcao.declarado(SALAO, 8);
    private static final long T = 1_000L;

    private static CatalogoTags.Registro mesa7() {
        return new CatalogoTags.Registro("TAG-7", UnidadeSessao.MESA, "MESA-7", "7", true);
    }

    private static Leitura ble(int rssi) {
        return Leitura.ble("TAG-7", "SALAO", rssi, T, "leitor-1");
    }

    private static Leitura wifi(int rssi) {
        return new Leitura("TAG-7", "SALAO", rssi, T, T, "contagem", Tecnologia.WIFI);
    }

    private static Leitura amostraDe(Tecnologia tecnologia, int rssi) {
        if (tecnologia == Tecnologia.MANUAL) {
            return Leitura.manual("TAG-7", "SALAO", T);
        }
        if (tecnologia == Tecnologia.WIFI) {
            return wifi(rssi);
        }
        return ble(rssi);
    }

    private static AlavancaDeAvaliacao soBluetooth() {
        return AlavancaDeAvaliacao.padraoDaCasa();
    }

    private static AlavancaDeAvaliacao bluetoothEWifi() {
        return AlavancaDeAvaliacao.padraoDaCasa()
                .comAlavanca(AlavancaDeAvaliacao.Alavanca.WIFI_DO_LOCAL, true);
    }

    private static AlavancaDeAvaliacao nenhumRadio() {
        return AlavancaDeAvaliacao.padraoDaCasa()
                .comAlavanca(AlavancaDeAvaliacao.Alavanca.BLUETOOTH_DA_ZONA, false)
                .comAlavanca(AlavancaDeAvaliacao.Alavanca.WIFI_DO_LOCAL, false);
    }

    private static LinhaDeCobertura linha(AlavancaDeAvaliacao alavancas, EstadoPresenca estado, Leitura ultima) {
        return LinhaDeCobertura.deItem(mesa7(), SALAO, alavancas, OITO_M, estado, ultima);
    }

    // ------------------------------------------------------------------ A
    // A regra de nunca vigiar pessoa: o que nao e objeto cadastrado nao vira linha.

    @Test
    public void itemNuloViraRecusaComNomeENaoLinhaEmBranco() {
        LinhaDeCobertura l = LinhaDeCobertura.deItem(null, SALAO, soBluetooth(), OITO_M,
                EstadoPresenca.PRESENTE, ble(-60));

        assertEquals(LinhaDeCobertura.Veredito.ITEM_NAO_CADASTRADO, l.veredito());
        assertTrue(l.texto(), l.texto().startsWith("-(sem codigo): nao monitorado"));
        assertTrue(l.texto(), l.motivo().contains("nunca pessoa"));
        assertTrue("a recusa tem de explicar a regra da casa", l.motivo().contains("objeto cadastrado"));
    }

    @Test
    public void tagSemUnidadeCadastradaNaoGanhaLinhaDePresenca() {
        CatalogoTags.Registro semUnidade = new CatalogoTags.Registro("TAG-9", null, null, "9", true);

        LinhaDeCobertura l = LinhaDeCobertura.deItem(semUnidade, SALAO, soBluetooth(), OITO_M,
                EstadoPresenca.PRESENTE, ble(-60));

        assertEquals(LinhaDeCobertura.Veredito.ITEM_NAO_CADASTRADO, l.veredito());
        assertTrue(l.texto(), l.texto().contains("nao tem unidade cadastrada"));
    }

    @Test
    public void tagDesativadaRecusaComNomeDoCadastro() {
        CatalogoTags.Registro inativa = new CatalogoTags.Registro("TAG-7", UnidadeSessao.MESA, "MESA-7", "7", false);

        LinhaDeCobertura l = LinhaDeCobertura.deItem(inativa, SALAO, soBluetooth(), OITO_M,
                EstadoPresenca.PRESENTE, ble(-60));

        assertEquals(LinhaDeCobertura.Veredito.ITEM_NAO_CADASTRADO, l.veredito());
        assertTrue(l.texto(), l.texto().contains("esta desativado"));
    }

    @Test
    public void aRecusaNaoEscreveZonaNemRaio() {
        LinhaDeCobertura l = LinhaDeCobertura.recusa("mesa 9", "nao esta no catalogo");

        assertFalse(l.texto(), l.texto().contains("Salao"));
        assertFalse(l.texto(), l.texto().contains("raio inicial"));
        assertTrue(l.texto(), l.texto().startsWith("mesa 9: nao monitorado (nao esta no catalogo"));
        assertTrue("a recusa publica tambem carrega a regra", l.motivo().contains("nunca pessoa"));
    }

    // ------------------------------------------------------------------ B
    // Zona e raio ausentes degradam a linha, nao a excecao.

    @Test
    public void zonaNaoInformadaDevolveIncertaoComMotivo() {
        LinhaDeCobertura l = LinhaDeCobertura.deItem(mesa7(), null, soBluetooth(), OITO_M,
                EstadoPresenca.PRESENTE, ble(-60));

        assertEquals(LinhaDeCobertura.Veredito.AMBIGUA, l.veredito());
        assertTrue(l.texto(), l.texto().contains("zona nao informada"));
        assertTrue("sem faixa calibrada nao ha dentro nem alem", l.motivo().contains("sem faixa calibrada"));
    }

    @Test
    public void raioNuloNaChamadaNaoEstouraEAindaEscreveLinha() {
        LinhaDeCobertura l = LinhaDeCobertura.deItem(mesa7(), SALAO, soBluetooth(), null,
                EstadoPresenca.PRESENTE, ble(-60));

        assertEquals(LinhaDeCobertura.Veredito.CORROBORADA, l.veredito());
        assertTrue(l.texto(), l.texto().contains("raio nao declarado"));
    }

    @Test
    public void raioNaoDeclaradoApareceComoRecusaENaoComoZero() {
        LinhaDeCobertura l = LinhaDeCobertura.deItem(mesa7(), SALAO, soBluetooth(),
                RaioDeAcao.naoDeclarado(SALAO), EstadoPresenca.PRESENTE, ble(-60));

        assertTrue(l.texto(), l.texto().contains("raio nao declarado"));
        assertTrue("a lacuna de esquema volta com nome", l.motivo().contains("nenhum numero declarado"));
        assertFalse("metros inventados nao existem", l.texto().contains(" 0 m"));
    }

    @Test
    public void antesDaPrimeiraAmostraALegendaDoRaioNaoDeclaradoTambemAparece() {
        LinhaDeCobertura l = LinhaDeCobertura.deItem(mesa7(), SALAO, soBluetooth(),
                RaioDeAcao.naoDeclarado(SALAO), EstadoPresenca.AUSENTE, null);

        assertTrue(l.texto(), l.texto().contains("raio inicial: nao declarado (dentro ate -68 dBm"));
        assertEquals(LinhaDeCobertura.Veredito.AGUARDANDO, l.veredito());
    }

    // ------------------------------------------------------------------ C
    // Antes da primeira amostra: a linha existe para nao virar tela vazia.

    @Test
    public void semAmostraComAlavancasDaCasaDizAguardandoETrazORaio() {
        LinhaDeCobertura l = linha(soBluetooth(), EstadoPresenca.AUSENTE, null);

        assertEquals(LinhaDeCobertura.Veredito.AGUARDANDO, l.veredito());
        assertTrue(l.texto(), l.texto().contains("mesa 7 em Salao: aguardando a primeira amostra"));
        assertTrue("o raio aparece por item mesmo sem amostra", l.texto().contains("raio inicial: 8 m"));
        assertTrue(l.pedeAtencaoDoOperador());
    }

    @Test
    public void semAmostraComNenhumRadioDizNadaColhendoENaoAusencia() {
        LinhaDeCobertura l = linha(nenhumRadio(), EstadoPresenca.AUSENTE, null);

        assertEquals(LinhaDeCobertura.Veredito.NADA_COLHENDO, l.veredito());
        assertTrue(l.texto(), l.texto().contains("nenhum radio colhendo"));
        assertTrue("o rodape tem de dizer o que o lojista pode fazer",
                l.motivo().contains("toque do operador"));
        assertTrue(l.pedeAtencaoDoOperador());
    }

    // ------------------------------------------------------------------ D
    // A alavanca governa a autoridade da amostra, sem apagar a amostra.

    @Test
    public void amostraDeAlavancaDesligadaViraIncertaComNomeDeQuemFoiRecusado() {
        LinhaDeCobertura l = linha(soBluetooth(), EstadoPresenca.PRESENTE, wifi(-60));

        assertEquals(LinhaDeCobertura.Veredito.AMBIGUA, l.veredito());
        assertTrue(l.texto(), l.texto().contains("amostra de Wi-Fi do local com a alavanca desligada"));
        assertTrue(l.motivo(), l.motivo().contains("usar esta amostra"));
        assertTrue("a recusa diz o que o Wi-Fi nunca faz", l.motivo().contains("nunca abre nem fecha sessao"));
    }

    @Test
    public void ligarAAlavancaDeixaAMesmaAmostraSairDaRecusa() {
        LinhaDeCobertura l = linha(bluetoothEWifi(), EstadoPresenca.PRESENTE, wifi(-60));

        assertFalse(l.texto(), l.texto().contains("alavanca desligada"));
        assertEquals(LinhaDeCobertura.Veredito.CORROBORADA, l.veredito());
    }

    @Test
    public void bluetoothDesligadoComAmostraDentroTambemEIncerto() {
        AlavancaDeAvaliacao soWifi = AlavancaDeAvaliacao.padraoDaCasa()
                .comAlavanca(AlavancaDeAvaliacao.Alavanca.BLUETOOTH_DA_ZONA, false)
                .comAlavanca(AlavancaDeAvaliacao.Alavanca.WIFI_DO_LOCAL, true);

        LinhaDeCobertura l = linha(soWifi, EstadoPresenca.PRESENTE, ble(-60));

        assertEquals(LinhaDeCobertura.Veredito.AMBIGUA, l.veredito());
        assertTrue(l.texto(), l.texto().contains("Bluetooth da zona com a alavanca desligada"));
    }

    // ------------------------------------------------------------------ E
    // PRESENTE do motor: quem sustenta o fato decide se a tela afirma.

    @Test
    public void toqueDoOperadorEoSoloQueConfirmaSemJanela() {
        LinhaDeCobertura l = linha(soBluetooth(), EstadoPresenca.PRESENTE, Leitura.manual("TAG-7", "SALAO", T));

        assertEquals(LinhaDeCobertura.Veredito.CONFIRMADA, l.veredito());
        assertFalse(l.ehIncerto());
        assertTrue(l.texto(), l.texto().contains("confirmado pelo operador"));
        assertTrue("a confianca do rastro e dita na linha", l.motivo().contains("MANUAL"));
    }

    @Test
    public void bluetoothDentroDaFaixaConfirmaEOTetoAparece() {
        LinhaDeCobertura l = linha(soBluetooth(), EstadoPresenca.PRESENTE, ble(-60));

        assertEquals(LinhaDeCobertura.Veredito.CONFIRMADA, l.veredito());
        assertTrue(l.texto(), l.texto().contains("confirmado por Bluetooth (dentro do raio de 8 m)"));
    }

    @Test
    public void wifiPresenteCorroboraMasNuncaAfirmaOAlcance() {
        LinhaDeCobertura l = linha(bluetoothEWifi(), EstadoPresenca.PRESENTE, wifi(-60));

        assertEquals(LinhaDeCobertura.Veredito.CORROBORADA, l.veredito());
        assertTrue("a casa afirma o fato, nao o alcance", l.texto().contains("corroborado pela contagem da rede"));
        assertTrue(l.ehIncerto());
        assertTrue(l.motivo(), l.motivo().contains("firmar esta presenca"));
    }

    @Test
    public void amostraAlemDoRaioComMotorPresenteNaoViraPresencaConfirmada() {
        LinhaDeCobertura l = linha(soBluetooth(), EstadoPresenca.PRESENTE, ble(-90));

        assertEquals(LinhaDeCobertura.Veredito.FORA_DO_RAIO, l.veredito());
        assertTrue(l.texto(), l.texto().contains("nao confirmado (alem do raio de 8 m)"));
        assertTrue("leitura fraca longe da zona nao e ausencia em outro lugar",
                l.motivo().contains("nao contradiz o motor"));
    }

    @Test
    public void amostraNaBandaMortaEIncertaNaoConfirmadaENaoAusente() {
        LinhaDeCobertura l = linha(soBluetooth(), EstadoPresenca.PRESENTE, ble(-75));

        assertEquals(LinhaDeCobertura.Veredito.AMBIGUA, l.veredito());
        assertTrue(l.texto(), l.texto().contains("sinal na banda morta"));
        assertTrue(l.motivo(), l.motivo().contains("SALAO"));
    }

    @Test
    public void chaoDeRadioComMotorPresenteNaoContaComoAlcance() {
        LinhaDeCobertura l = linha(soBluetooth(), EstadoPresenca.PRESENTE, ble(-120));

        assertEquals(LinhaDeCobertura.Veredito.AMBIGUA, l.veredito());
        assertTrue(l.texto(), l.texto().contains("o radio nao respondeu"));
    }

    @Test
    public void chaoDeRadioComMotorAusenteNaoViraSaida() {
        LinhaDeCobertura l = linha(soBluetooth(), EstadoPresenca.AUSENTE, ble(-120));

        assertEquals("ruido nao e evidencia de ausencia", LinhaDeCobertura.Veredito.AMBIGUA, l.veredito());
        assertTrue(l.motivo(), l.motivo().contains("RUIDO"));
    }

    // ------------------------------------------------------------------ F
    // Os demais estados do motor, cada um com sua frase de espera.

    @Test
    public void ausenteForaDaFronteiraDizForaDoRaioEsperado() {
        LinhaDeCobertura l = linha(soBluetooth(), EstadoPresenca.AUSENTE, ble(-90));

        assertEquals(LinhaDeCobertura.Veredito.FORA_DO_RAIO, l.veredito());
        assertTrue(l.texto(), l.texto().contains("fora do raio esperado"));
        assertFalse("isto nao e presenca", l.texto().contains("confirmado por"));
    }

    @Test
    public void sinalPerdidoChamaOOperadorENaoProvaSaida() {
        LinhaDeCobertura l = linha(soBluetooth(), EstadoPresenca.PERDIDO, ble(-60));

        assertEquals(LinhaDeCobertura.Veredito.AGUARDANDO, l.veredito());
        assertTrue(l.texto(), l.texto().contains("sinal perdido, o operador decide"));
        assertTrue("ausencia de amostra nao prova saida", l.motivo().contains("nao prova saida"));
        assertTrue(l.pedeAtencaoDoOperador());
    }

    @Test
    public void candidatosEsperamOsVotosDaJanela() {
        LinhaDeCobertura entrada = linha(soBluetooth(), EstadoPresenca.CANDIDATO_ENTRADA, ble(-60));
        LinhaDeCobertura saida = linha(soBluetooth(), EstadoPresenca.CANDIDATO_SAIDA, ble(-90));

        assertEquals(LinhaDeCobertura.Veredito.AGUARDANDO, entrada.veredito());
        assertTrue(entrada.texto(), entrada.texto().contains("candidato a entrada"));
        assertEquals(LinhaDeCobertura.Veredito.AGUARDANDO, saida.veredito());
        assertTrue(saida.texto(), saida.texto().contains("candidato a saida"));
        assertTrue("a janela ainda nao fechou", entrada.motivo().contains("nao fechou os votos"));
    }

    @Test
    public void motorAusenteComAmostraForteNaoEConfirmado() {
        LinhaDeCobertura l = linha(soBluetooth(), EstadoPresenca.AUSENTE, ble(-60));

        assertEquals("a amostra forte nao atropela o motor", LinhaDeCobertura.Veredito.AMBIGUA, l.veredito());
        assertTrue(l.motivo(), l.motivo().contains("nada aqui decide histerese"));
    }

    // ------------------------------------------------------------------ G
    // A linha agregada do Wi-Fi: sem tag, sem sessao, sem nome de ninguem.

    @Test
    public void contagemDaRedeDesligadaNaoApareceComoZeroMedido() {
        assertContagemDaRedeDesligada(AlavancaDeAvaliacao.padraoDaCasa());
        assertContagemDaRedeDesligada(nenhumRadio());
    }

    private static void assertContagemDaRedeDesligada(AlavancaDeAvaliacao alavancas) {
        LinhaDeCobertura l = LinhaDeCobertura.deContagemWifi(alavancas, 12);

        assertEquals(LinhaDeCobertura.Veredito.NADA_COLHENDO, l.veredito());
        assertTrue(l.texto(), l.texto().contains("desligada na alavanca"));
        assertFalse("nada colhendo nao mostra contagem", l.texto().contains("12"));
    }

    @Test
    public void contagemDaRedeLigadaDizEstacoesSemIdentidade() {
        LinhaDeCobertura l = LinhaDeCobertura.deContagemWifi(bluetoothEWifi(), 12);

        assertEquals(LinhaDeCobertura.Veredito.CORROBORADA, l.veredito());
        assertTrue(l.texto(), l.texto().contains("12 estacoes, sem identidade"));
        assertTrue("a recusa de virar unidade acompanha a linha", l.motivo().contains("virar presenca de unidade"));
    }

    @Test
    public void contagemNegativaEIncertaComONumeroVisivel() {
        LinhaDeCobertura l = LinhaDeCobertura.deContagemWifi(bluetoothEWifi(), -3);

        assertEquals(LinhaDeCobertura.Veredito.AMBIGUA, l.veredito());
        assertTrue(l.texto(), l.texto().contains("nao informada (veio -3)"));
        assertTrue(l.motivo(), l.motivo().contains("nao e contagem de pontos de acesso"));
    }

    @Test
    public void contagemDaRedeNuncaCarregaCodigoDeTag() {
        LinhaDeCobertura l = LinhaDeCobertura.deContagemWifi(bluetoothEWifi(), 0);

        assertEquals("zero lido com a alavanca ligada e medida, nao tela vazia",
                LinhaDeCobertura.Veredito.CORROBORADA, l.veredito());
        assertTrue(l.texto(), l.texto().contains("0 estacoes"));
        assertFalse(l.texto(), l.texto().contains("TAG-7"));
        assertFalse(l.texto(), l.texto().contains("mesa"));
    }

    // ------------------------------------------------------------------ H
    // Contratos transversais: nenhuma frase em branco, nenhuma cor, nenhum numero de esquema.

    @Test
    public void nenhumaCombinacaoDevolveFraseVazia() {
        AlavancaDeAvaliacao[] alavancas = { soBluetooth(), bluetoothEWifi(), nenhumRadio() };
        java.util.EnumSet<LinhaDeCobertura.Veredito> vistos =
                java.util.EnumSet.noneOf(LinhaDeCobertura.Veredito.class);

        for (AlavancaDeAvaliacao alavanca : alavancas) {
            for (EstadoPresenca estado : EstadoPresenca.values()) {
                for (Tecnologia tecnologia : Tecnologia.values()) {
                    LinhaDeCobertura l = LinhaDeCobertura.deItem(mesa7(), SALAO, alavanca, OITO_M, estado,
                            amostraDe(tecnologia, -60));
                    assertNotNull(l);
                    assertNotNull(l.texto());
                    assertNotNull(l.motivo());
                    assertFalse("veredito sem frase nao existe", l.texto().trim().isEmpty());
                    assertFalse("veredito sem motivo nao existe", l.motivo().trim().isEmpty());
                    assertFalse(l.texto(), l.texto().contains("null"));
                    assertFalse(l.toString().contains("null"));
                    vistos.add(l.veredito());
                    if (alavanca.radiosColhendo() == 0 && tecnologia != Tecnologia.MANUAL) {
                        assertEquals("radio desligado nao apaga a amostra, declara incerteza",
                                LinhaDeCobertura.Veredito.AMBIGUA, l.veredito());
                    }
                }
            }
        }

        assertTrue("a varredura alcanca o que a tela firma", vistos.contains(
                LinhaDeCobertura.Veredito.CONFIRMADA));
        assertTrue("e o que ela espera", vistos.contains(LinhaDeCobertura.Veredito.AGUARDANDO));
        assertTrue("e o que ela so corrobora", vistos.contains(LinhaDeCobertura.Veredito.CORROBORADA));
        assertTrue("e o que ela degrada", vistos.contains(LinhaDeCobertura.Veredito.AMBIGUA));
        assertFalse("amostra dentro do raio nao escreve fora do raio",
                vistos.contains(LinhaDeCobertura.Veredito.FORA_DO_RAIO));
        assertFalse("linha com amostra nunca vira silencio",
                vistos.contains(LinhaDeCobertura.Veredito.NADA_COLHENDO));
    }

    @Test
    public void somenteAConfirmadaEFirmadaPelaTelaEASOutrasSeisNao() {
        LinhaDeCobertura[] firmadas = {
                linha(soBluetooth(), EstadoPresenca.PRESENTE, ble(-60)),
                linha(soBluetooth(), EstadoPresenca.PRESENTE, Leitura.manual("TAG-7", "SALAO", T)),
        };
        LinhaDeCobertura[] incertas = {
                linha(bluetoothEWifi(), EstadoPresenca.PRESENTE, wifi(-60)),
                linha(soBluetooth(), EstadoPresenca.PRESENTE, ble(-75)),
                linha(soBluetooth(), EstadoPresenca.AUSENTE, ble(-90)),
                linha(soBluetooth(), EstadoPresenca.PERDIDO, ble(-60)),
                linha(nenhumRadio(), EstadoPresenca.AUSENTE, null),
                LinhaDeCobertura.recusa("mesa 7", "fora do catalogo"),
        };

        for (LinhaDeCobertura l : firmadas) {
            assertEquals(LinhaDeCobertura.Veredito.CONFIRMADA, l.veredito());
            assertFalse(l.texto(), l.ehIncerto());
        }
        for (LinhaDeCobertura l : incertas) {
            assertTrue(l.texto(), l.ehIncerto());
        }

        java.util.EnumSet<LinhaDeCobertura.Veredito> cobertos =
                java.util.EnumSet.noneOf(LinhaDeCobertura.Veredito.class);
        for (LinhaDeCobertura l : firmadas) {
            cobertos.add(l.veredito());
        }
        for (LinhaDeCobertura l : incertas) {
            cobertos.add(l.veredito());
        }
        assertEquals("as sete saidas tem de estar na cartilha",
                LinhaDeCobertura.Veredito.values().length, cobertos.size());
    }

    @Test
    public void nenhumaLinhaAfirmaPresencaSemOMotorDizerPresente() {
        AlavancaDeAvaliacao[] alavancas = { soBluetooth(), bluetoothEWifi(), nenhumRadio() };
        int[] rssi = { -50, -60, -75, -90, -120 };

        for (AlavancaDeAvaliacao alavanca : alavancas) {
            for (EstadoPresenca estado : EstadoPresenca.values()) {
                for (int sinal : rssi) {
                    for (Tecnologia tecnologia : Tecnologia.values()) {
                        if (tecnologia == Tecnologia.MANUAL) {
                            continue;
                        }
                        LinhaDeCobertura l = LinhaDeCobertura.deItem(mesa7(), SALAO, alavanca, OITO_M, estado,
                                amostraDe(tecnologia, sinal));
                        if (l.veredito() == LinhaDeCobertura.Veredito.CONFIRMADA) {
                            assertEquals("so o motor em PRESENTE pode firmar", EstadoPresenca.PRESENTE, estado);
                        }
                    }
                }
            }
        }
    }

    @Test
    public void aLinhaDeLojaNaoExpoeONomeDaConstanteDoMotor() {
        LinhaDeCobertura[] amostra = {
                linha(soBluetooth(), EstadoPresenca.PRESENTE, ble(-60)),
                linha(soBluetooth(), EstadoPresenca.PRESENTE, ble(-90)),
                linha(bluetoothEWifi(), EstadoPresenca.PRESENTE, wifi(-60)),
                linha(soBluetooth(), EstadoPresenca.PERDIDO, ble(-60)),
                linha(soBluetooth(), EstadoPresenca.CANDIDATO_SAIDA, ble(-75)),
                linha(nenhumRadio(), EstadoPresenca.AUSENTE, null),
        };

        for (LinhaDeCobertura l : amostra) {
            String t = l.texto();
            for (String vazada : new String[] { "PRESENTE", "AUSENTE", "PERDIDO", "CANDIDATO", "DENTRO_DO_RAIO",
                    "ALEM_DO_RAIO", "WIFI", "RUIDO", "DESLIGADA", "LIGADA" }) {
                assertFalse("a frase " + t + " vazou " + vazada, t.contains(vazada));
            }
        }
    }

    @Test
    public void nenhumaCorEscolhidaOuPintadaPorEstaClasse() {
        LinhaDeCobertura[] todas = {
                linha(soBluetooth(), EstadoPresenca.PRESENTE, ble(-60)),
                linha(soBluetooth(), EstadoPresenca.AUSENTE, ble(-90)),
                linha(soBluetooth(), EstadoPresenca.PERDIDO, ble(-60)),
                linha(nenhumRadio(), EstadoPresenca.AUSENTE, null),
                LinhaDeCobertura.deContagemWifi(bluetoothEWifi(), 7),
        };
        String[] cores = { "verde", "vermelho", "amarelo", "azul", "cinza" };

        for (LinhaDeCobertura l : todas) {
            String frase = (l.texto() + " " + l.motivo()).toLowerCase();
            for (String cor : cores) {
                assertFalse("a linha " + l.texto() + " escolheu uma cor", frase.contains(cor));
            }
        }
    }

    @Test
    public void pedeAtencaoSoExisteNasSaidasQueEsperam() {
        assertFalse(linha(soBluetooth(), EstadoPresenca.PRESENTE, ble(-60)).pedeAtencaoDoOperador());
        assertTrue(linha(soBluetooth(), EstadoPresenca.PERDIDO, ble(-60)).pedeAtencaoDoOperador());
        assertTrue(linha(nenhumRadio(), EstadoPresenca.AUSENTE, null).pedeAtencaoDoOperador());
        assertTrue(LinhaDeCobertura.recusa("mesa 7", "fora do catalogo").pedeAtencaoDoOperador());
        assertFalse(linha(bluetoothEWifi(), EstadoPresenca.PRESENTE, wifi(-60)).pedeAtencaoDoOperador());
        assertFalse(linha(soBluetooth(), EstadoPresenca.PRESENTE, ble(-90)).pedeAtencaoDoOperador());
    }

    @Test
    public void linhaNaoCarregaNumeroDeTabela() {
        LinhaDeCobertura[] todas = {
                linha(soBluetooth(), EstadoPresenca.PRESENTE, ble(-60)),
                linha(nenhumRadio(), EstadoPresenca.AUSENTE, null),
                LinhaDeCobertura.deContagemWifi(bluetoothEWifi(), 4),
                LinhaDeCobertura.recusa("mesa 7", "fora do catalogo"),
        };

        for (LinhaDeCobertura l : todas) {
            assertFalse(l.texto(), l.texto().toLowerCase().contains("tabela"));
            assertFalse(l.texto(), l.texto().toLowerCase().contains("coluna"));
            assertFalse(l.motivo(), l.motivo().toLowerCase().contains("esquema"));
        }
    }

    @Test
    public void asDuasChamadasIguaisEscrevemAMesmaLinha() {
        LinhaDeCobertura uma = linha(bluetoothEWifi(), EstadoPresenca.PRESENTE, ble(-75));
        LinhaDeCobertura outra = linha(bluetoothEWifi(), EstadoPresenca.PRESENTE, ble(-75));

        assertEquals(uma.veredito(), outra.veredito());
        assertEquals(uma.texto(), outra.texto());
        assertEquals(uma.motivo(), outra.motivo());
    }

    @Test
    public void linhaSemAlavancasNaoEstouraEUsaOPadraoDaCasa() {
        LinhaDeCobertura l = LinhaDeCobertura.deItem(mesa7(), SALAO, null, OITO_M, EstadoPresenca.PRESENTE, ble(-60));

        assertEquals(LinhaDeCobertura.Veredito.CONFIRMADA, l.veredito());
    }

    @Test
    public void rotuloVazioDoCadastroCaiNoCodigoDaTag() {
        CatalogoTags.Registro semRotulo = new CatalogoTags.Registro("TAG-3", UnidadeSessao.COMANDA, "MESA-3", "   ",
                true);

        LinhaDeCobertura l = LinhaDeCobertura.deItem(semRotulo, SALAO, soBluetooth(), OITO_M,
                EstadoPresenca.AUSENTE, null);

        assertTrue(l.texto(), l.texto().startsWith("comanda TAG-3 em Salao: aguardando"));
    }
}
