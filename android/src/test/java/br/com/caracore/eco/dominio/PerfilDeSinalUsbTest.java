package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.HashMap;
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
}
