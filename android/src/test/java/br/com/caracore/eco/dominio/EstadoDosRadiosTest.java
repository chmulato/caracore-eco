// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/** Janelas de energia dos radios: colapso de estado, corte de periodo e a conta do balcao. */
public class EstadoDosRadiosTest {

    private static final long MINUTO = 60_000L;
    private static final long HORA = 3_600_000L;

    @Test
    public void primeiroEventoAbreJanelaEEoQueVemAntesNaoTemResposta() {
        EstadoDosRadios radios = new EstadoDosRadios();
        assertNull("antes do primeiro evento nao ha historia", radios.estadoEm(EstadoDosRadios.Radio.BLUETOOTH, 4_999L));

        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, false, 5_000L);

        assertEquals(Boolean.FALSE, radios.estadoEm(EstadoDosRadios.Radio.BLUETOOTH, 5_000L));
        EstadoDosRadios.Janela aberta = radios.janelaEmAndamento(EstadoDosRadios.Radio.BLUETOOTH);
        assertTrue("a janela recem-nascida esta em andamento", aberta.emAndamento());
        assertEquals(5_000L, aberta.inicioMs);
    }

    @Test
    public void mesmoEstadoReentregueNaoAbreJanelaNova() {
        EstadoDosRadios radios = new EstadoDosRadios();
        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, true, 0L);
        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, true, 1_000L);

        List<EstadoDosRadios.Janela> ligadas =
                radios.janelasNoPeriodo(EstadoDosRadios.Radio.BLUETOOTH, true, 0L, 2_000L);
        assertEquals("o pisca do Android e uma janela so", 1, ligadas.size());
        assertEquals(0L, ligadas.get(0).inicioMs);
        assertEquals(2_000L, ligadas.get(0).fimMs);
    }

    @Test
    public void transicaoFechaAJanelaAnteriorEAbreANovaNoMesmoInstante() {
        EstadoDosRadios radios = new EstadoDosRadios();
        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, true, 0L);
        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, false, MINUTO);

        List<EstadoDosRadios.Janela> ligadas =
                radios.janelasNoPeriodo(EstadoDosRadios.Radio.BLUETOOTH, true, 0L, 2 * MINUTO);
        assertEquals(1, ligadas.size());
        assertEquals(0L, ligadas.get(0).inicioMs);
        assertEquals(MINUTO, ligadas.get(0).fimMs);

        List<EstadoDosRadios.Janela> desligadas =
                radios.janelasNoPeriodo(EstadoDosRadios.Radio.BLUETOOTH, false, MINUTO, 2 * MINUTO);
        assertEquals(1, desligadas.size());
        assertEquals(MINUTO, desligadas.get(0).inicioMs);
        assertEquals(MINUTO + " e o fim do periodo", 2 * MINUTO, desligadas.get(0).fimMs);
    }

    @Test
    public void relogioQueVoltaAtrasNaoEnvenenaASomaSeguinte() {
        EstadoDosRadios radios = new EstadoDosRadios();
        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, true, MINUTO);
        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, false, 30_000L);

        assertEquals("a transicao para tras foi recusada", Boolean.TRUE,
                radios.estadoEm(EstadoDosRadios.Radio.BLUETOOTH, MINUTO));
        assertEquals(MINUTO, radios.janelaEmAndamento(EstadoDosRadios.Radio.BLUETOOTH).inicioMs);

        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, false, 2 * MINUTO);
        List<EstadoDosRadios.Janela> ligadas =
                radios.janelasNoPeriodo(EstadoDosRadios.Radio.BLUETOOTH, true, 0L, 3 * MINUTO);
        assertEquals(1, ligadas.size());
        assertEquals(MINUTO, ligadas.get(0).inicioMs);
        assertEquals(2 * MINUTO, ligadas.get(0).fimMs);
    }

    @Test
    public void cadaRadioTemAHistoriaSeparada() {
        EstadoDosRadios radios = new EstadoDosRadios();
        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, true, 0L);
        radios.registrar(EstadoDosRadios.Radio.WIFI, false, MINUTO);

        assertEquals(Boolean.TRUE, radios.estadoEm(EstadoDosRadios.Radio.BLUETOOTH, 500L));
        assertNull(radios.estadoEm(EstadoDosRadios.Radio.WIFI, 500L));
        assertEquals(Boolean.FALSE, radios.estadoEm(EstadoDosRadios.Radio.WIFI, MINUTO));
    }

    @Test
    public void janelaCortadaNasBordasDoPeriodoNaoVazaParaForaDele() {
        EstadoDosRadios radios = new EstadoDosRadios();
        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, true, 0L);
        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, false, 5 * MINUTO);

        List<EstadoDosRadios.Janela> dentro =
                radios.janelasNoPeriodo(EstadoDosRadios.Radio.BLUETOOTH, true, MINUTO, 2 * MINUTO);
        assertEquals(1, dentro.size());
        assertEquals(MINUTO, dentro.get(0).inicioMs);
        assertEquals(2 * MINUTO, dentro.get(0).fimMs);

        assertTrue("o radio ja estava desligado antes do periodo pedido",
                radios.janelasNoPeriodo(EstadoDosRadios.Radio.BLUETOOTH, false, MINUTO, 2 * MINUTO).isEmpty());
    }

    @Test
    public void radioSemHistoricoNaoContaComoDesligadoOPeriodoInteiro() {
        EstadoDosRadios radios = new EstadoDosRadios();
        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, false, 0L);

        assertEquals(0L, radios.minutosBluetoothDesligadoComWifiLigado(0L, HORA));
        assertTrue(radios.janelasNoPeriodo(EstadoDosRadios.Radio.WIFI, true, 0L, HORA).isEmpty());
    }

    @Test
    public void contaMinutosCheiosDeBluetoothDesligadoEnquantoARedeMedia() {
        EstadoDosRadios radios = new EstadoDosRadios();
        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, true, 0L);
        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, false, HORA);
        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, true, 2 * HORA);
        radios.registrar(EstadoDosRadios.Radio.WIFI, true, 30 * MINUTO);
        radios.registrar(EstadoDosRadios.Radio.WIFI, false, 90 * MINUTO);

        // Bluetooth desligado das 1h as 2h; rede ligada das 30min aos 90min.
        // A sobreposicao e das 1h aos 90min: meia hora cheia.
        assertEquals(30L, radios.minutosBluetoothDesligadoComWifiLigado(0L, 3 * HORA));
    }

    @Test
    public void minutoParcialFicaForaDaConta() {
        EstadoDosRadios radios = new EstadoDosRadios();
        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, false, 0L);
        radios.registrar(EstadoDosRadios.Radio.WIFI, true, 0L);
        radios.registrar(EstadoDosRadios.Radio.WIFI, false, 90_000L);

        assertEquals("90 s e um minuto e meio, e a tela so mostra minuto cheio",
                1L, radios.minutosBluetoothDesligadoComWifiLigado(0L, HORA));
    }

    @Test
    public void listaDeJanelasDevolvidaNaoPodeSerAlteradaPorQuemLe() {
        EstadoDosRadios radios = new EstadoDosRadios();
        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, false, 0L);
        List<EstadoDosRadios.Janela> janelas =
                radios.janelasNoPeriodo(EstadoDosRadios.Radio.BLUETOOTH, false, 0L, HORA);
        assertEquals(1, janelas.size());
        try {
            janelas.add(null);
            fail("a lista devolvida e de leitura");
        } catch (UnsupportedOperationException esperado) {
            assertEquals(1, janelas.size());
        }
    }

    @Test
    public void entradaSemRadioSemInstanteEPeriodoValidoSaoRecusadas() {
        EstadoDosRadios radios = new EstadoDosRadios();
        recusar("radio ausente", new Runnable() {
            public void run() {
                radios.registrar(null, true, 0L);
            }
        });
        recusar("instante negativo", new Runnable() {
            public void run() {
                radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, true, -1L);
            }
        });
        recusar("periodo invertido", new Runnable() {
            public void run() {
                radios.minutosBluetoothDesligadoComWifiLigado(2 * MINUTO, MINUTO);
            }
        });
        recusar("periodo nulo", new Runnable() {
            public void run() {
                radios.minutosBluetoothDesligadoComWifiLigado(-1L, MINUTO);
            }
        });
        recusar("radio ausente na consulta", new Runnable() {
            public void run() {
                radios.estadoEm(null, MINUTO);
            }
        });
    }

    @Test
    public void oOuvidorSoRecebeOsExtremosQueOHistoricoViunovamente() {
        EstadoDosRadios radios = new EstadoDosRadios();
        Colher colher = new Colher();
        radios.definirOuvidor(colher);

        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, true, 0L);
        assertEquals("abriu, e so isso", "[aberta BLUETOOTH/ligado/0-0]", colher.eventos.toString());

        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, true, MINUTO);
        assertEquals("reentrega do mesmo estado nao escreve nada",
                "[aberta BLUETOOTH/ligado/0-0]", colher.eventos.toString());

        radios.registrar(EstadoDosRadios.Radio.BLUETOOTH, false, 2 * MINUTO);
        assertEquals("a transicao fecha a de antes no mesmo instante em que abre a nova",
                "[aberta BLUETOOTH/ligado/0-0, fechada BLUETOOTH/ligado/0-120000,"
                        + " aberta BLUETOOTH/desligado/120000-0]", colher.eventos.toString());
    }

    @Test
    public void ouvidorColocadoDepoisNaoReescreveOHistoricoQueJaPassou() {
        EstadoDosRadios radios = new EstadoDosRadios();
        radios.registrar(EstadoDosRadios.Radio.WIFI, false, 0L);
        radios.registrar(EstadoDosRadios.Radio.WIFI, true, MINUTO);

        Colher colher = new Colher();
        radios.definirOuvidor(colher);

        assertEquals("quem chega tarde ao historico nao recebe o que ja era", "[]", colher.eventos.toString());
        radios.registrar(EstadoDosRadios.Radio.WIFI, false, 2 * MINUTO);
        assertEquals("a transicao atras do registro announce os dois lados, e so isso",
                2, colher.eventos.size());
    }

    @Test
    public void restaurarDevolveAJanelaQueTravessouAMorteDoProcesso() {
        EstadoDosRadios radios = new EstadoDosRadios();
        List<EstadoDosRadios.Janela> doArquivo = new ArrayList<EstadoDosRadios.Janela>();
        doArquivo.add(new EstadoDosRadios.Janela(EstadoDosRadios.Radio.BLUETOOTH, false, 0L, 3 * MINUTO));
        doArquivo.add(new EstadoDosRadios.Janela(EstadoDosRadios.Radio.BLUETOOTH, true, 3 * MINUTO, 0L));
        radios.restaurar(doArquivo);

        assertEquals("a janela aberta de ontem e a mesma linha de hoje", 3 * MINUTO,
                radios.janelaEmAndamento(EstadoDosRadios.Radio.BLUETOOTH).inicioMs);
        assertEquals("o trecho fechado conserva o fim que teve", Boolean.FALSE,
                radios.estadoEm(EstadoDosRadios.Radio.BLUETOOTH, MINUTO));
        assertEquals(Boolean.TRUE, radios.estadoEm(EstadoDosRadios.Radio.BLUETOOTH, 4 * MINUTO));

        List<EstadoDosRadios.Janela> desligadas =
                radios.janelasNoPeriodo(EstadoDosRadios.Radio.BLUETOOTH, false, 0L, 10 * MINUTO);
        assertEquals("o trecho de ontem nao se estendeu ate hoje", 1, desligadas.size());
        assertEquals(3 * MINUTO, desligadas.get(0).fimMs);
    }

    @Test
    public void semearDepoisDeRestaurarNaoAbreJanelaDeUmRadioQueJaEstavaNaqueleEstado() {
        EstadoDosRadios radios = new EstadoDosRadios();
        List<EstadoDosRadios.Janela> doArquivo = new ArrayList<EstadoDosRadios.Janela>();
        doArquivo.add(new EstadoDosRadios.Janela(EstadoDosRadios.Radio.WIFI, true, 5 * MINUTO, 0L));
        radios.restaurar(doArquivo);

        // O que a vigia faz ao abrir o app: le o arquivo, depois pergunta ao adaptador.
        radios.registrar(EstadoDosRadios.Radio.WIFI, true, 20 * MINUTO);

        assertEquals("redeclarar o estado lido do adaptador nao reabre a janela", 5 * MINUTO,
                radios.janelaEmAndamento(EstadoDosRadios.Radio.WIFI).inicioMs);
        assertEquals(1, radios.janelasNoPeriodo(EstadoDosRadios.Radio.WIFI, true, 0L, 20 * MINUTO).size());
    }

    /**
     * A janela que veio do arquivo continua valendo como historia, mas o tempo em que o app ficou
     * fechado nao tem testemunha. E a diferenca entre "o radio estava ligado quando o app morreu"
     * e "o radio ficou ligado o periodo inteiro" -- e so a segunda permite a frase da tela.
     */
    @Test
    public void restaurarJanelaNaoFazOHistoricoParecerObservado() {
        EstadoDosRadios radios = new EstadoDosRadios();
        List<EstadoDosRadios.Janela> doArquivo = new ArrayList<EstadoDosRadios.Janela>();
        doArquivo.add(new EstadoDosRadios.Janela(EstadoDosRadios.Radio.WIFI, true, MINUTO, 0L));
        radios.restaurar(doArquivo);

        assertEquals("restaurar nao e olhar", 0L, radios.observacaoDesde());
        assertFalse("o periodo anterior a primeira anotacao viva nao foi observado",
                radios.observavaDesde(MINUTO));

        radios.registrar(EstadoDosRadios.Radio.WIFI, true, 20 * MINUTO);

        assertEquals(20 * MINUTO, radios.observacaoDesde());
        assertTrue("da primeira anotacao viva para frente a vigia responde pelo radio",
                radios.observavaDesde(20 * MINUTO));
        assertFalse("o trecho de antes continua sem quem o tenha visto", radios.observavaDesde(19 * MINUTO));
    }

    @Test
    public void restaurarRecusaJanelaSemRadioEInstanteImpossivel() {
        final EstadoDosRadios radios = new EstadoDosRadios();
        recusar("lista nula", new Runnable() {
            public void run() {
                radios.restaurar(null);
            }
        });
        recusar("janela sem radio", new Runnable() {
            public void run() {
                radios.restaurar(java.util.Arrays.asList((EstadoDosRadios.Janela) null));
            }
        });
        recusar("janela sem radio dentro do objeto", new Runnable() {
            public void run() {
                radios.restaurar(java.util.Arrays.asList(
                        new EstadoDosRadios.Janela(null, true, 0L, 0L)));
            }
        });
        recusar("instante negativo", new Runnable() {
            public void run() {
                radios.restaurar(java.util.Arrays.asList(
                        new EstadoDosRadios.Janela(EstadoDosRadios.Radio.WIFI, true, -1L, 0L)));
            }
        });
    }

    /** Anota o que o dominio anunciou, na ordem em que anunciou. */
    private static final class Colher implements EstadoDosRadios.OuvidorDeRadios {
        final List<String> eventos = new ArrayList<String>();

        public void janelaAberta(EstadoDosRadios.Janela janela) {
            eventos.add("aberta " + janela);
        }

        public void janelaFechada(EstadoDosRadios.Janela janela) {
            eventos.add("fechada " + janela);
        }
    }

    private static void recusar(String rotulo, Runnable acao) {
        try {
            acao.run();
            fail(rotulo + " deveria ser recusada");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage() != null && !esperado.getMessage().isEmpty());
        }
    }
}