// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.eco.aparelho;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.util.Log;

import androidx.test.platform.app.InstrumentationRegistry;

import br.com.caracore.eco.dominio.ObservadorBluetooth;
import br.com.caracore.eco.dominio.RelatorioCobertura;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * A escuta de rede dentro do ciclo de operacao, no arquivo de verdade.
 *
 * A cartilha de mesa (LeitorRedeLocalTest) ja fecha a regra da janela: o que se viu, o
 * que se descartou e o que e recusa. O que so o aparelho prova e a ponte que o despacho
 * pediu: a batida do turno chama a escuta, a escuta entrega os aparelhos a
 * {@link OperacaoLocal#registrarEstacoesWifi} e o que cai em {@code eco_cobertura.db}
 * vira numero nos dois relatorios da fonte -- o das sessoes e o que o painel le.
 *
 * A escuta de multicast entra pela mesma porta do {@link EscutaDeAnuncios} e e trocada
 * aqui por uma escuta de mentira com endereco de mentira: o que se mede e o fio, nao o
 * radio. O alcance do segmento numa loja de verdade continua sendo da bancada.
 *
 * Duas coisas mandaram no desenho dos casos:
 * - a sessao aberta mora em {@code presenca_aberta} e so a encerrada vira linha de
 *   {@code sessao_cobertura}, que e a tabela que o relatorio do painel amostra. Por isso
 *   os casos com numero no painel dao tres batidas (chegou, ficou um minuto, saiu) em
 *   vez de contar numa so;
 * - a batida devolve na hora e quem grava e o fio "eco-rede", entao cada proxima batida
 *   so acontece depois de a anterior ter fechado por completo. Bater em cima de uma
 *   escuta em voo e recusa de agenda, nao falha do codigo.
 *
 * Cada caso apaga o banco de cobertura antes: presenca aberta de um caso anterior
 * entraria na conta do caso seguinte como se fosse visita nova.
 */
public class LeituraRedeRealInstrumentadoTest {

    private static final String TAG = "ecoqa-rede";
    private static final String ARQUIVO_DE_COBERTURA = "eco_cobertura.db";
    private static final String WIFI = RelatorioCobertura.Fonte.WIFI.name();
    private static final long MINUTO = 60_000L;
    private static final String MEU_ENDERECO = "192.168.0.5";

    private Context contexto;
    private BancoSessoesCobertura banco;

    private static final class EscutaFalsa implements EscutaDeAnuncios {
        final List<Long> janelas = Collections.synchronizedList(new ArrayList<Long>());
        final CountDownLatch abriuJanela = new CountDownLatch(1);
        volatile List<String> vistos = new ArrayList<String>();
        volatile IOException falha;

        @Override
        public List<String> anunciar(long janelaMs) throws IOException {
            janelas.add(Long.valueOf(janelaMs));
            abriuJanela.countDown();
            if (falha != null) {
                throw falha;
            }
            return vistos;
        }
    }

    private static final class PropriosFalsos implements LeitorRedeLocal.EnderecosProprios {
        @Override
        public Set<String> ler() {
            return new LinkedHashSet<String>(Arrays.asList(MEU_ENDERECO));
        }
    }

    /** Condicao que o fio "eco-rede" tem de cumprir dentro do prazo. */
    private interface AteQue {
        boolean vale();
    }

    @Before
    public void apagarOsArquivos() {
        contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        contexto.deleteDatabase(EcoBanco.ARQUIVO);
        contexto.deleteDatabase(ARQUIVO_DE_COBERTURA);
        File pasta = contexto.getDatabasePath(ARQUIVO_DE_COBERTURA).getParentFile();
        new File(pasta, ARQUIVO_DE_COBERTURA + "-wal").delete();
        new File(pasta, ARQUIVO_DE_COBERTURA + "-shm").delete();
        banco = new BancoSessoesCobertura(contexto);
    }

    @After
    public void fecharOBanco() {
        banco.close();
    }

    /**
     * R-1: a batida com a fonte de rede escolhida atravessa o fio, enche o arquivo e
     * devolve numero nos dois relatorios. Duas estacoes que chegam e saem viram duas
     * sessoes de um minuto, com pico duas e uma amostra por janela de escuta na serie
     * do painel -- a medida da escuta, nao a reconstrucao dos inicios de sessao.
     */
    @Test
    public void r1_a_batida_de_rede_grava_no_arquivo_e_os_dois_relatorios_leem_o_mesmo_numero()
            throws Exception {
        long agora = System.currentTimeMillis();
        EscutaFalsa escuta = new EscutaFalsa();
        escuta.vistos = Arrays.asList("10.0.0.20", "10.0.0.21");
        OperacaoLocal operacao = abrirComEscutaFalsa(escuta);
        operacao.selecionarFonteCobertura(RelatorioCobertura.Fonte.WIFI, agora);

        baterAte(operacao, escuta, agora, 1);
        esperar(presencasAbertasEm(2));
        assertEquals("o celular da loja nao esta na conta", 2, banco.presencasAbertas(WIFI).size());
        assertTrue("a frase da tela conta duas: " + operacao.estadoLeituraRede(),
                operacao.estadoLeituraRede().contains("2 aparelho(s)"));
        assertFalse("a tela nao pode carregar endereco: " + operacao.estadoLeituraRede(),
                operacao.estadoLeituraRede().contains("10.0.0."));
        assertTrue(operacao.escutaRedeAtiva());

        baterAte(operacao, escuta, agora + MINUTO, 2);
        esperar(ultimoSinalEm(2, agora + MINUTO));

        escuta.vistos = new ArrayList<String>();
        baterAte(operacao, escuta, agora + 3 * MINUTO, 3);
        esperar(presencasAbertasEm(0));

        assertEquals("as duas visitas fecham em linha propria", 2,
                banco.consultar(WIFI, agora - MINUTO, agora + 4 * MINUTO).size());
        assertTrue("a tela diz que a ultima janela nao viu ninguem: " + operacao.estadoLeituraRede(),
                operacao.estadoLeituraRede().contains("nenhum aparelho"));

        RelatorioCobertura.Resultado dasSessoes = operacao.relatorioSessoesCobertura(
                RelatorioCobertura.Fonte.WIFI, RelatorioCobertura.Periodo.DIA, agora + 3 * MINUTO);
        assertEquals(2, dasSessoes.totalPassagens);
        assertEquals(0, dasSessoes.sessoesEmAndamento);
        assertEquals(MINUTO, dasSessoes.tempoMedioMs);

        RelatorioCobertura.Resultado doPainel = operacao.relatorioWifi(
                RelatorioCobertura.Periodo.DIA, agora + 3 * MINUTO);
        assertEquals("o painel le o mesmo arquivo", 2, doPainel.picoEstacoesWifi);
        assertEquals(2, doPainel.totalPassagens);
        assertEquals("uma amostra por janela de escuta, nao uma por inicio de sessao",
                3, doPainel.amostrasWifi);
        assertTrue("a permanencia sai da medida da escuta e nao de reconstrucao",
                doPainel.temPermanenciaMediaEstimada());

        Log.i(TAG, "r1 sessoes=" + dasSessoes.totalPassagens + " pico=" + doPainel.picoEstacoesWifi
                + " amostras=" + doPainel.amostrasWifi);
    }

    /**
     * R-2: com o Bluetooth na frente, a batida de rede nem abre janela. O operador troca
     * de fonte, o segmento fica quieto: nada de linha nova no arquivo e nada de "estou
     * escutando" na tela.
     */
    @Test
    public void r2_com_o_bluetooth_na_frente_a_batida_de_rede_nao_abre_janela() throws Exception {
        long agora = System.currentTimeMillis();
        EscutaFalsa escuta = new EscutaFalsa();
        escuta.vistos = Arrays.asList("10.0.0.20", "10.0.0.21");
        OperacaoLocal operacao = abrirComEscutaFalsa(escuta);
        assertEquals(RelatorioCobertura.Fonte.BLUETOOTH, operacao.fonteCobertura());

        operacao.baterLeituraRede(agora);

        assertFalse("com a fonte Bluetooth a escuta de rede nao pode comecar",
                escuta.abriuJanela.await(500L, TimeUnit.MILLISECONDS));
        assertEquals(0, banco.presencasAbertas(WIFI).size());
        assertFalse("a tela nao pode se anunciar como escutando", operacao.escutaRedeAtiva());
        assertEquals("nada comecou, nada foi gravado", 0,
                banco.consultar(WIFI, agora - MINUTO, agora + MINUTO).size());

        Log.i(TAG, "r2 janelas=" + escuta.janelas.size());
    }

    /**
     * R-3: o celular da loja fica fora da conta, inclusive no arquivo. Uma janela que
     * devolve o proprio endereco mais um cliente fecha como uma visita de um minuto, nao
     * de duas -- sem essa exclusao, uma loja com um unico aparelho estaria sempre ocupada.
     */
    @Test
    public void r3_o_aparelho_da_loja_nao_vira_cliente_da_loja() throws Exception {
        long agora = System.currentTimeMillis();
        EscutaFalsa escuta = new EscutaFalsa();
        escuta.vistos = Arrays.asList(MEU_ENDERECO, "10.0.0.30");
        OperacaoLocal operacao = abrirComEscutaFalsa(escuta);
        operacao.selecionarFonteCobertura(RelatorioCobertura.Fonte.WIFI, agora);

        baterAte(operacao, escuta, agora, 1);
        esperar(presencasAbertasEm(1));
        assertTrue("a frase da tela conta um: " + operacao.estadoLeituraRede(),
                operacao.estadoLeituraRede().contains("1 aparelho(s)"));

        escuta.vistos = Collections.singletonList("10.0.0.30");
        baterAte(operacao, escuta, agora + MINUTO, 2);
        esperar(ultimoSinalEm(1, agora + MINUTO));

        escuta.vistos = new ArrayList<String>();
        baterAte(operacao, escuta, agora + 3 * MINUTO, 3);
        esperar(presencasAbertasEm(0));

        assertEquals("o endereco proprio nunca virou linha", 1,
                banco.consultar(WIFI, agora - MINUTO, agora + 4 * MINUTO).size());
        assertEquals(1, operacao.relatorioWifi(RelatorioCobertura.Periodo.DIA, agora + 3 * MINUTO)
                .picoEstacoesWifi);

        Log.i(TAG, "r3 linhas=" + banco.consultar(WIFI, agora - MINUTO, agora + 4 * MINUTO).size());
    }

    /**
     * R-4: recusa do radio nao e loja vazia. A batida que nao conseguiu ouvir nao escreve
     * linha, nao fecha nem apaga a visita que ja estava aberta, e devolve frase com
     * motivo -- porque um zero depois de uma recusa seria uma contagem inventada.
     */
    @Test
    public void r4_quem_nao_conseguiu_ouvir_nao_escreve_zero_nem_apaga_o_que_ja_havia()
            throws Exception {
        long agora = System.currentTimeMillis();
        EscutaFalsa escuta = new EscutaFalsa();
        escuta.vistos = Collections.singletonList("10.0.0.40");
        OperacaoLocal operacao = abrirComEscutaFalsa(escuta);
        operacao.selecionarFonteCobertura(RelatorioCobertura.Fonte.WIFI, agora);

        baterAte(operacao, escuta, agora, 1);
        esperar(presencasAbertasEm(1));
        baterAte(operacao, escuta, agora + MINUTO, 2);
        esperar(ultimoSinalEm(1, agora + MINUTO));
        assertTrue(operacao.escutaRedeAtiva());

        escuta.falha = new EscutaDeAnuncios.Indisponivel(EscutaDeAnuncios.Motivo.RADIO_DESLIGADO);
        baterAte(operacao, escuta, agora + 2 * MINUTO, 3);
        esperar(naoEstaEscutando(operacao));

        assertTrue("a tela tem de dizer por que nao contou: " + operacao.estadoLeituraRede(),
                operacao.estadoLeituraRede().contains("radio"));
        assertFalse("e nao pode se anunciar como escuta ativa", operacao.escutaRedeAtiva());
        assertEquals("a recusa nao apaga a visita que estava aberta", 1,
                banco.presencasAbertas(WIFI).size());
        assertEquals("nem inventa linha encerrada", 0,
                banco.consultar(WIFI, agora - MINUTO, agora + 3 * MINUTO).size());

        RelatorioCobertura.Resultado depoisDaRecusa = operacao.relatorioSessoesCobertura(
                RelatorioCobertura.Fonte.WIFI, RelatorioCobertura.Periodo.DIA, agora + 2 * MINUTO);
        assertEquals("a conta que ja estava de pe continua de pe", 1, depoisDaRecusa.totalPassagens);
        assertEquals(1, depoisDaRecusa.sessoesEmAndamento);

        Log.i(TAG, "r4 estado=" + operacao.estadoLeituraRede());
    }

    // ------------------------------------------------------------------ instrumentos

    private OperacaoLocal abrirComEscutaFalsa(EscutaFalsa escuta) {
        OperacaoLocal operacao = OperacaoLocal.abrir(contexto);
        operacao.configurarLeitorRede(new LeitorRedeLocal(escuta, new PropriosFalsos(), 10L));
        return operacao;
    }

    /** Devolve assim que o fio "eco-rede" cumpre a condicao; o prazo e do aparelho, nao do radio. */
    private void esperar(AteQue condicao) throws InterruptedException {
        for (int tentativa = 0; tentativa < 250; tentativa++) {
            if (condicao.vale()) {
                return;
            }
            Thread.sleep(20L);
        }
        assertTrue("o fio da escuta nao chegou ao estado esperado em cinco segundos",
                condicao.vale());
    }

    private AteQue presencasAbertasEm(final int esperadas) {
        return new AteQue() {
            @Override
            public boolean vale() {
                return banco.presencasAbertas(WIFI).size() == esperadas;
            }
        };
    }

    private AteQue ultimoSinalEm(final int esperadas, final long instante) {
        return new AteQue() {
            @Override
            public boolean vale() {
                List<ObservadorBluetooth.PresencaPersistida> abertas = banco.presencasAbertas(WIFI);
                if (abertas.size() != esperadas) {
                    return false;
                }
                for (ObservadorBluetooth.PresencaPersistida presenca : abertas) {
                    if (presenca.ultimoSinal != instante) {
                        return false;
                    }
                }
                return true;
            }
        };
    }

    /**
     * Bate ate a escuta comecar. A agenda so tolera uma janela por vez e devolve a
     * proxima batida na volta do relogio, igual ao turno de verdade; sem essa volta,
     * uma batida disparada em cima da anterior seria perdida e o caso esperaria por um
     * estado que ningueum pediu.
     */
    private void baterAte(OperacaoLocal operacao, EscutaFalsa escuta, long agora, int pedidas)
            throws InterruptedException {
        for (int tentativa = 0; tentativa < 25 && escuta.janelas.size() < pedidas; tentativa++) {
            operacao.baterLeituraRede(agora);
            Thread.sleep(20L);
        }
        assertTrue("a batida nao abriu a janela de escuta", escuta.janelas.size() >= pedidas);
    }

    private AteQue naoEstaEscutando(final OperacaoLocal operacao) {
        return new AteQue() {
            @Override
            public boolean vale() {
                return !operacao.escutaRedeAtiva();
            }
        };
    }
}
