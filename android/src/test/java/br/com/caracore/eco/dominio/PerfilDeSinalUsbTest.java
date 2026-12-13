// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/**
 * O tom que o aparelho toca pelo fone USB quando o operador chama o cliente.
 *
 * A matematica mora aqui, e nao no servico do Android, por dois motivos que a
 * cartilha de mesa cobra: o aparelho e o computador tem de ouvir o mesmo som (a
 * bancada nao tem USB, mas tem a mesma formula), e o desenho da rampa e o que
 * decide se o lojista escuta um estalo ao ligar o fone. Estalo e algo que se ouve
 * no balcao com fila, nao em revisao de codigo.
 *
 * O que se recusa aqui se recusa com o limite escrito: a tela de calibragem mostra
 * a faixa, e uma faixa inventada na tela seria o operador gravando um numero que o
 * servico de audio depois nao consegue tocar.
 */
public class PerfilDeSinalUsbTest {

    private static Map<String, String> config(String... pares) {
        Map<String, String> mapa = new HashMap<String, String>();
        for (int i = 0; i < pares.length; i += 2) {
            mapa.put(pares[i], pares[i + 1]);
        }
        return mapa;
    }

    private static PerfilDeSinalUsb padrao() {
        return PerfilDeSinalUsb.deConfig(new HashMap<String, String>());
    }

    private static String[] chaves() {
        return new String[] {
                PerfilDeSinalUsb.CHAVE_FREQUENCIA, PerfilDeSinalUsb.CHAVE_DURACAO, PerfilDeSinalUsb.CHAVE_NIVEL };
    }

    @Test
    public void padraoTocaQuatroCentosQuarentaHzEmTrezentosMs() {
        PerfilDeSinalUsb tom = padrao();
        assertEquals(440, tom.frequenciaHz());
        assertEquals(300L, tom.duracaoMs());
        assertEquals(60, tom.nivel());
    }

    @Test
    public void oFormatoAbertoNomeiaTaxaEOrgaoQueLe() {
        String aberto = padrao().formatoAberto();
        assertTrue("a taxa nao aparece no formato: " + aberto, aberto.contains("48000"));
        assertTrue("a amostragem assinada nao aparece no formato: " + aberto, aberto.contains("s16le"));
        assertTrue("formato em varias linhas nao cabe na tela: " + aberto, !aberto.contains("\n"));
    }

    @Test
    public void oNumeroDeAmostrasEADuracaoVezesATaxa() {
        assertEquals(300L * 48L, padrao().amostras());
        PerfilDeSinalUsb longa = PerfilDeSinalUsb.deConfig(config(PerfilDeSinalUsb.CHAVE_DURACAO, "2000"));
        assertEquals(2000L * 48L, longa.amostras());
    }

    @Test
    public void oPeriodoEmAmostrasBateComAFormula() {
        assertEquals(48000.0 / 440.0, padrao().periodoEmAmostras(), 1e-9);
    }

    @Test
    public void frequenciaForaDaFaixaRecusaComOLimiteEscrito() {
        for (String cru : new String[] {"10", "50", "25000", "90000"}) {
            PerfilDeSinalUsb tom = PerfilDeSinalUsb.deConfig(config(PerfilDeSinalUsb.CHAVE_FREQUENCIA, cru));
            assertEquals("[" + cru + "] virou tom do aparelho", 440, tom.frequenciaHz());
            String motivo = tom.motivoDe(PerfilDeSinalUsb.CHAVE_FREQUENCIA);
            assertTrue("o motivo nao devolveu o numero cru [" + cru + "]: " + motivo, motivo.contains(cru));
            assertTrue("o motivo nao devolveu nenhum dos limites: " + motivo,
                    motivo.contains(String.valueOf(PerfilDeSinalUsb.PISO_FREQUENCIA_HZ))
                            || motivo.contains(String.valueOf(PerfilDeSinalUsb.TETO_FREQUENCIA_HZ)));
        }
    }

    @Test
    public void duracaoForaDaFaixaVoltaAoPadrao() {
        PerfilDeSinalUsb curta = PerfilDeSinalUsb.deConfig(config(PerfilDeSinalUsb.CHAVE_DURACAO, "5"));
        assertEquals(300L, curta.duracaoMs());
        assertTrue("a duracao recusada nao deixou rastro",
                curta.motivoDe(PerfilDeSinalUsb.CHAVE_DURACAO).contains("5"));
        assertEquals(300L, PerfilDeSinalUsb.deConfig(
                config(PerfilDeSinalUsb.CHAVE_DURACAO, "6000")).duracaoMs());
    }

    @Test
    public void nivelZeroValeONivelAcimaDeCemNao() {
        PerfilDeSinalUsb mudo = PerfilDeSinalUsb.deConfig(config(PerfilDeSinalUsb.CHAVE_NIVEL, "0"));
        assertEquals("silencio e uma escolha do lojista, nao uma recusa", 0, mudo.nivel());
        assertTrue(mudo.ajustada(PerfilDeSinalUsb.CHAVE_NIVEL));
        PerfilDeSinalUsb estourado = PerfilDeSinalUsb.deConfig(config(PerfilDeSinalUsb.CHAVE_NIVEL, "101"));
        assertEquals(60, estourado.nivel());
        assertTrue("o estouro nao deixou rastro: " + estourado.motivoDe(PerfilDeSinalUsb.CHAVE_NIVEL),
                estourado.motivoDe(PerfilDeSinalUsb.CHAVE_NIVEL).contains("101"));
    }

    @Test
    public void valoresTortosViramPadraoComOMotivoNaLinha() {
        int[] padroes = new int[] { 440, 300, 60 };
        for (int c = 0; c < 3; c++) {
            String chave = chaves()[c];
            for (String cru : new String[] {"abc", "440.5", "", "   ", "-7"}) {
                PerfilDeSinalUsb tom = PerfilDeSinalUsb.deConfig(config(chave, cru));
                assertFalse(chave + " ficou mudo sem dizer por que", tom.motivoDe(chave).isEmpty());
            }
            PerfilDeSinalUsb torto = PerfilDeSinalUsb.deConfig(config(chave, "abc"));
            if (chave.equals(PerfilDeSinalUsb.CHAVE_FREQUENCIA)) {
                assertEquals(padroes[0], torto.frequenciaHz());
            } else if (chave.equals(PerfilDeSinalUsb.CHAVE_DURACAO)) {
                assertEquals(padroes[1], torto.duracaoMs());
            } else {
                assertEquals(padroes[2], torto.nivel());
            }
        }
    }

    @Test
    public void aPrimeiraAmostraSobeDoZeroEaNultimaVoltaAoZero() {
        PerfilDeSinalUsb tom = padrao();
        int total = (int) tom.amostras();
        assertEquals("o som comeca com um degrau", 0, tom.amostra(0));
        assertEquals("o som termina com um degrau", 0, tom.amostra(total - 1));
        boolean houveSom = false;
        for (int i = 1; i < total - 1 && !houveSom; i++) {
            houveSom = tom.amostra(i) != 0;
        }
        assertTrue("o perfil padrao nao toca nada", houveSom);
        // A rampa tem de ser curta perto do som inteiro: senao o chamada vira fade, nao beep.
        assertTrue("a rampa come o tom inteiro", algumDegrauLongeDasPontas(tom, total / 4));
    }

    @Test
    public void oPicoNaoPassaDaAmplitudeDoNivel() {
        PerfilDeSinalUsb tom = padrao();
        int teto = (int) Math.round(32767.0 * tom.nivel() / 100.0);
        int maior = picoDe(tom);
        assertTrue("pico de " + maior + " acima da amplitude " + teto, maior <= teto);
        assertTrue("o tom esta praticamente mudo no nivel " + tom.nivel() + ": pico " + maior, maior > teto / 2);
    }

    @Test
    public void nivelMenorReduzOPicoSemMudarOFunario() {
        PerfilDeSinalUsb forte = PerfilDeSinalUsb.deConfig(config(PerfilDeSinalUsb.CHAVE_NIVEL, "100"));
        PerfilDeSinalUsb baixo = PerfilDeSinalUsb.deConfig(config(PerfilDeSinalUsb.CHAVE_NIVEL, "20"));
        assertEquals(440, forte.frequenciaHz());
        assertEquals(440, baixo.frequenciaHz());
        assertTrue("o nivel nao mudou a altura do som", picoDe(baixo) < picoDe(forte));
    }

    @Test
    public void oMesmoPerfilDevolveAsMesmasAmostras() {
        PerfilDeSinalUsb uma = PerfilDeSinalUsb.deConfig(
                config(PerfilDeSinalUsb.CHAVE_FREQUENCIA, "660", PerfilDeSinalUsb.CHAVE_DURACAO, "500"));
        PerfilDeSinalUsb outra = PerfilDeSinalUsb.deConfig(
                config(PerfilDeSinalUsb.CHAVE_FREQUENCIA, "660", PerfilDeSinalUsb.CHAVE_DURACAO, "500"));
        assertEquals(uma.amostras(), outra.amostras());
        for (int i = 0; i < uma.amostras(); i += 37) {
            assertEquals("o mesmo ajuste tocou diferente na segunda vez", uma.amostra(i), outra.amostra(i));
        }
    }

    @Test
    public void indiceForaDoSomLancaNomeandoOIndice() {
        PerfilDeSinalUsb tom = padrao();
        for (int indice : new int[] { -1, (int) tom.amostras() }) {
            try {
                tom.amostra(indice);
                fail("indice " + indice + " passou como se fosse uma amostra");
            } catch (IndexOutOfBoundsException fora) {
                assertTrue("a excecao nao nomeou o indice " + indice + ": " + fora.getMessage(),
                        String.valueOf(fora.getMessage()).contains(String.valueOf(indice)));
            }
        }
    }

    @Test
    public void aLeituraNaoMudaDepoisDeOMapaTerSidoEditado() {
        Map<String, String> disco = config(PerfilDeSinalUsb.CHAVE_DURACAO, "800");
        PerfilDeSinalUsb tom = PerfilDeSinalUsb.deConfig(disco);
        long lidaAntes = tom.duracaoMs();
        disco.put(PerfilDeSinalUsb.CHAVE_DURACAO, "1200");
        disco.put(PerfilDeSinalUsb.CHAVE_FREQUENCIA, "880");
        assertEquals("a instancia seguiu o mapa mutavel", lidaAntes, tom.duracaoMs());
        assertEquals("a frequencia entrou por tras num perfil ja aberto", 440, tom.frequenciaHz());
    }

    @Test
    public void nenhumMotivoDevolveNuloOuNomeiaTabela() {
        PerfilDeSinalUsb tom = padrao();
        for (String chave : chaves()) {
            String motivo = tom.motivoDe(chave);
            assertTrue(chave + " sem motivo", motivo != null && !motivo.trim().isEmpty());
            assertFalse(chave + " vazou null: " + motivo, motivo.contains("null"));
            assertFalse(chave + " vazou o nome da tabela: " + motivo, motivo.contains("config"));
        }
        assertFalse("o arquivo virgem apareceu como ajuste da loja", tom.ajustada(chaves()[0]));
    }

    private static int picoDe(PerfilDeSinalUsb tom) {
        int maior = 0;
        for (int i = 0; i < tom.amostras(); i++) {
            maior = Math.max(maior, Math.abs(tom.amostra(i)));
        }
        return maior;
    }

    /** Existe amostra cheia no miolo: a rampa nao pode ocupar o som todo. */
    private static boolean algumDegrauLongeDasPontas(PerfilDeSinalUsb tom, int comeco) {
        int total = (int) tom.amostras();
        int cheio = (int) Math.round(32767.0 * tom.nivel() / 100.0 * 0.9);
        for (int i = comeco; i < total - comeco; i++) {
            if (Math.abs(tom.amostra(i)) >= cheio) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------- a superficie que a tela consome

    @Test
    public void asTresChavesDoTomAparecemNaTelaComFaixaNomeEMotivo() {
        PerfilDeSinalUsb tom = padrao();
        List<FilaDeCalibragem> linhas = tom.linhasDaTela();
        assertEquals("uma linha por ajuste do tom", chaves().length, linhas.size());
        for (int i = 0; i < linhas.size(); i++) {
            FilaDeCalibragem fila = linhas.get(i);
            assertEquals("a ordem da tela mudou", chaves()[i], fila.chave());
            assertTrue(fila.chave() + " sem nome", fila.nome().length() > 0);
            assertEquals(fila.chave() + " nao comeca no padrao", fila.padrao(), fila.valor());
            assertTrue(fila.chave() + " nao esta de volta ao padrao", fila.ehIgualAoPadrao());
            assertFalse(fila.chave() + " nasceu ajustada", fila.ajustada());
            assertFalse("o tom virou chave de liga/desliga", fila.ehLigado());
            assertTrue(fila.chave() + " sem unidade para a tela", fila.unidade().length() > 0);
            assertTrue(fila.chave() + " com faixa invertida", fila.minimo() <= fila.maximo());
            assertTrue(fila.chave() + " sem motivo: " + fila.motivo(), fila.motivo().length() > 0);
        }
    }

    @Test
    public void aTelaDoTomMostraOAjusteDaLojaSemInventarFaixa() {
        PerfilDeSinalUsb tom = PerfilDeSinalUsb.deConfig(config(
                PerfilDeSinalUsb.CHAVE_FREQUENCIA, "880", PerfilDeSinalUsb.CHAVE_NIVEL, "20"));
        FilaDeCalibragem freq = linhaDaTela(tom, PerfilDeSinalUsb.CHAVE_FREQUENCIA);
        assertEquals(880L, freq.valor());
        assertTrue(freq.ajustada());
        assertFalse(freq.ehIgualAoPadrao());
        assertEquals(PerfilDeSinalUsb.TETO_FREQUENCIA_HZ, freq.maximo());
        assertEquals(100L, freq.minimo());
        FilaDeCalibragem nivel = linhaDaTela(tom, PerfilDeSinalUsb.CHAVE_NIVEL);
        assertEquals(20L, nivel.valor());
        assertEquals(PerfilDeSinalUsb.TETO_NIVEL, nivel.maximo());
        FilaDeCalibragem duracao = linhaDaTela(tom, PerfilDeSinalUsb.CHAVE_DURACAO);
        assertEquals(300L, duracao.valor());
        assertFalse(duracao.ajustada());
    }

    @Test
    public void validarDoTomRecusaForaDaFaixaCitandoOpisoEOteto() {
        String[][] fora = {
                { PerfilDeSinalUsb.CHAVE_FREQUENCIA, "99", "4001" },
                { PerfilDeSinalUsb.CHAVE_DURACAO, "49", "3001" },
                { PerfilDeSinalUsb.CHAVE_NIVEL, "-1", "101" },
        };
        for (int i = 0; i < fora.length; i++) {
            String chave = fora[i][0];
            for (int j = 1; j <= 2; j++) {
                AceitacaoDeCalibragem aceite = PerfilDeSinalUsb.validar(chave, fora[i][j]);
                assertFalse(chave + " aceitou " + fora[i][j], aceite.aceita());
                assertEquals(0L, aceite.valor());
                FilaDeCalibragem faixa = linhaPadraoDaTela(chave);
                assertTrue(chave + " nao citou a faixa em " + aceite.motivo(),
                        aceite.motivo().contains(String.valueOf(faixa.minimo()))
                                && aceite.motivo().contains(String.valueOf(faixa.maximo())));
                assertTrue(chave + " nao confessou a recusa: " + aceite.motivo(),
                        aceite.motivo().contains("nada foi gravado"));
            }
        }
    }

    @Test
    public void validarDoTomAceitaAsBordasEOSilencioEscolhido() {
        String[][] bordas = {
                { PerfilDeSinalUsb.CHAVE_FREQUENCIA, "100", "4000" },
                { PerfilDeSinalUsb.CHAVE_DURACAO, "50", "3000" },
                { PerfilDeSinalUsb.CHAVE_NIVEL, "0", "100" },
        };
        for (int i = 0; i < bordas.length; i++) {
            for (int j = 1; j <= 2; j++) {
                AceitacaoDeCalibragem aceite = PerfilDeSinalUsb.validar(bordas[i][0], bordas[i][j]);
                assertTrue(bordas[i][0] + " recusou " + bordas[i][j] + ": " + aceite.motivo(), aceite.aceita());
                assertEquals(Long.parseLong(bordas[i][j]), aceite.valor());
            }
        }
        AceitacaoDeCalibragem mudo = PerfilDeSinalUsb.validar(PerfilDeSinalUsb.CHAVE_NIVEL, "0");
        assertTrue("o silencio escolhido virou recusa: " + mudo.motivo(), mudo.aceita());
        assertFalse(mudo.voltouAoPadrao());
    }

    @Test
    public void validarDoTomAnunciaAVoltaQuandoONumeroEEOPadrao() {
        AceitacaoDeCalibragem aceite = PerfilDeSinalUsb.validar(PerfilDeSinalUsb.CHAVE_FREQUENCIA, " 440 ");
        assertTrue(aceite.motivo(), aceite.aceita());
        assertEquals(440L, aceite.valor());
        assertTrue("gravar o padrao nao se anunciou como volta: " + aceite.motivo(),
                aceite.voltouAoPadrao() && aceite.motivo().contains("padrao da casa"));
    }

    @Test
    public void validarDoTomNaoReivindicaChaveDeOutroDono() {
        assertEquals("chave que nao e do tom nao deveria ser aceita", null,
                PerfilDeSinalUsb.validar("tom_que_nao_existe", "10"));
        assertEquals("o tom quis a janela do bluetooth", null,
                PerfilDeSinalUsb.validar("janela_sem_sinal_bluetooth_ms", "90000"));
        assertEquals(null, PerfilDeSinalUsb.validar((String) null, "440"));
    }

    @Test
    public void aAlturaDoPicoEEqueOMotorVaiEscrever() {
        assertEquals("o padrao de 60% toca 19660 de 32767", 19_660, padrao().alturaDePico());
        assertEquals("nivel zero nao e silencio", 0, PerfilDeSinalUsb.deConfig(
                config(PerfilDeSinalUsb.CHAVE_NIVEL, "0")).alturaDePico());
        PerfilDeSinalUsb cheio = PerfilDeSinalUsb.deConfig(config(PerfilDeSinalUsb.CHAVE_NIVEL, "100"));
        assertEquals(PerfilDeSinalUsb.TOPO_DA_AMOSTRA, cheio.alturaDePico());
        assertTrue("o pico anunciado estoura a amostra de 16 bits",
                cheio.alturaDePico() <= PerfilDeSinalUsb.TOPO_DA_AMOSTRA);
        PerfilDeSinalUsb tom = padrao();
        int ouvido = picoDe(tom);
        assertTrue("o som passou do pico anunciado: " + ouvido + " > " + tom.alturaDePico(),
                ouvido <= tom.alturaDePico());
        assertTrue("o pico anunciado nunca acontece no som: " + ouvido + " de " + tom.alturaDePico(),
                ouvido >= 0.9 * tom.alturaDePico());
    }

    @Test
    public void todoTextoDoTomQueATelaRecebeEAsciiDeUmaLinhaSo() {
        String[] crus = { "", "   ", "abc", "-1", "440", "999999999999" };
        for (int i = 0; i < chaves().length; i++) {
            String chave = chaves()[i];
            for (int j = 0; j < crus.length; j++) {
                semAcento(PerfilDeSinalUsb.validar(chave, crus[j]).motivo(), chave + " <- [" + crus[j] + "]");
            }
            semAcento(linhaPadraoDaTela(chave).nome(), chave);
            semAcento(linhaPadraoDaTela(chave).unidade(), chave);
            semAcento(linhaDaTela(PerfilDeSinalUsb.deConfig(config(chave, "abc")), chave).motivo(), chave);
        }
        semAcento(padrao().formatoAberto(), "formato aberto");
    }

    @Test
    public void osTresAjustesDoTomMoramNoBlocoDeAudio() {
        for (FilaDeCalibragem fila : padrao().linhasDaTela()) {
            assertEquals(fila.chave() + " nao e do bloco de audio", "audio", fila.bloco());
        }
    }

    private static void semAcento(String texto, String deOnde) {
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            assertTrue(deOnde + " trouxe o byte " + (int) c + " em [" + texto + "]", c >= 32 && c < 127);
        }
    }

    private static FilaDeCalibragem linhaDaTela(PerfilDeSinalUsb tom, String chave) {
        for (FilaDeCalibragem fila : tom.linhasDaTela()) {
            if (fila.chave().equals(chave)) {
                return fila;
            }
        }
        throw new AssertionError("a tela perdeu o ajuste " + chave);
    }

    private static FilaDeCalibragem linhaPadraoDaTela(String chave) {
        return linhaDaTela(padrao(), chave);
    }
}
