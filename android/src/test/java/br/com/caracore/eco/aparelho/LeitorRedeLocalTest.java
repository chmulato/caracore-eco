// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

/**
 * A cartilha da escuta de rede local. O que estas linhas travam nao e a matematica do
 * radio -- essa ja esta em {@code ObservadorRedeWifiTest} -- e a fronteira entre os dois
 * fatos que a loja precisa saber separar: "ninguem se anunciou nesta janela" e "eu nao
 * consegui ouvir". Quem troca os dois por zero esta mentindo para o balcao, e e por isso
 * que a janela vazia continua amostra e a recusa continua indisponibilidade.
 *
 * O aparelho nao entra na conta de clientes: sem a exclusao do proprio endereco, uma
 * loja com um unico celular viraria "uma pessoa presente" para sempre.
 */
public class LeitorRedeLocalTest {

    private static final String MEU_ENDERECO = "192.168.0.5";

    private static final class EscutaFalsa implements EscutaDeAnuncios {
        final List<Long> janelasPedidas = new ArrayList<Long>();
        List<String> vistos = new ArrayList<String>();
        IOException falha;
        RuntimeException falhaDePlataforma;

        @Override
        public List<String> anunciar(long janelaMs) throws IOException {
            janelasPedidas.add(Long.valueOf(janelaMs));
            if (falha != null) {
                throw falha;
            }
            if (falhaDePlataforma != null) {
                throw falhaDePlataforma;
            }
            return vistos;
        }
    }

    private static final class EnderecosFalsos implements LeitorRedeLocal.EnderecosProprios {
        Set<String> meus = new LinkedHashSet<String>(Collections.singletonList(MEU_ENDERECO));
        IOException falha;
        RuntimeException falhaDePlataforma;

        @Override
        public Set<String> ler() throws IOException {
            if (falha != null) {
                throw falha;
            }
            if (falhaDePlataforma != null) {
                throw falhaDePlataforma;
            }
            return meus;
        }
    }

    private static LeitorRedeLocal leitor(EscutaFalsa escuta, EnderecosFalsos proprios) {
        return new LeitorRedeLocal(escuta, proprios, 7_000L);
    }

    @Test
    public void aparelhosDistintosVemNaOrdemEmQueSeAnunciaram() {
        EscutaFalsa escuta = new EscutaFalsa();
        escuta.vistos = Arrays.asList("10.0.0.9", "10.0.0.30", "10.0.0.9", " 10.0.0.40 ");

        LeitorRedeLocal.Resultado amostra = leitor(escuta, new EnderecosFalsos()).varrer();

        assertTrue("escuta aconteceu, a amostra vale", amostra.escutou());
        assertEquals(Arrays.asList("10.0.0.9", "10.0.0.30", "10.0.0.40"), amostra.aparelhos());
        assertTrue("a frase precisa dizer quantos: " + amostra.estado(),
                amostra.estado().contains("3 aparelho(s)"));
    }

    @Test
    public void oCelularDaLojaNaoContaComoClienteDaLoja() {
        EscutaFalsa escuta = new EscutaFalsa();
        escuta.vistos = Arrays.asList(MEU_ENDERECO, "10.0.0.9");

        LeitorRedeLocal.Resultado amostra = leitor(escuta, new EnderecosFalsos()).varrer();

        assertEquals("o proprio aparelho fica fora da conta", Arrays.asList("10.0.0.9"),
                amostra.aparelhos());
        assertTrue("e a frase nao pode anunciar dois: " + amostra.estado(),
                amostra.estado().contains("1 aparelho(s)"));
    }

    @Test
    public void linhaSemEnderecoNaoViraAparelho() {
        EscutaFalsa escuta = new EscutaFalsa();
        List<String> vistos = new ArrayList<String>();
        vistos.add(null);
        vistos.add("");
        vistos.add("   ");
        vistos.add("10.0.0.9");
        escuta.vistos = vistos;

        assertEquals(Collections.singletonList("10.0.0.9"),
                leitor(escuta, new EnderecosFalsos()).varrer().aparelhos());
    }

    @Test
    public void janelaConfiguradaChegaInteiraParaAEscuta() {
        EscutaFalsa escuta = new EscutaFalsa();

        leitor(escuta, new EnderecosFalsos()).varrer();

        assertEquals(Collections.singletonList(Long.valueOf(7_000L)), escuta.janelasPedidas);
    }

    @Test
    public void construtorPadraoUsaAJanelaDaCasa() throws Exception {
        EscutaFalsa escuta = new EscutaFalsa();

        new LeitorRedeLocal(escuta).varrer();

        assertEquals(Collections.singletonList(Long.valueOf(LeitorRedeLocal.JANELA_PADRAO_MS)),
                escuta.janelasPedidas);
    }

    @Test
    public void janelaVaziaSemAnuncioAindaEAmostraDeVerdade() {
        EscutaFalsa escuta = new EscutaFalsa();
        LeitorRedeLocal leitor = leitor(escuta, new EnderecosFalsos());

        LeitorRedeLocal.Resultado amostra = leitor.varrer();

        assertTrue("ninguem se anunciar nao e a mesma coisa que nao ouvir", amostra.escutou());
        assertTrue(amostra.aparelhos().isEmpty());
        assertTrue("a tela precisa dizer que a escuta esta de pe: " + amostra.estado(),
                amostra.estado().contains("nenhum aparelho"));
        assertTrue(leitor.escutaAtiva());
    }

    @Test
    public void cadaMotivoDeRecusaTemFrasePropria() {
        Set<String> frases = new LinkedHashSet<String>();
        for (EscutaDeAnuncios.Motivo motivo : EscutaDeAnuncios.Motivo.values()) {
            EscutaFalsa escuta = new EscutaFalsa();
            escuta.falha = new EscutaDeAnuncios.Indisponivel(motivo);

            LeitorRedeLocal.Resultado amostra = leitor(escuta, new EnderecosFalsos()).varrer();

            assertFalse("recusa nunca e amostra: " + motivo, amostra.escutou());
            assertTrue("e nao sobra lista pela metade: " + motivo, amostra.aparelhos().isEmpty());
            assertTrue("a frase tem de nomear a indisponibilidade: " + amostra.estado(),
                    amostra.estado().contains("indisponivel"));
            frases.add(amostra.estado());
        }
        assertEquals("motivo diferente nao pode gerar frase igual",
                EscutaDeAnuncios.Motivo.values().length, frases.size());
    }

    @Test
    public void falhaGenericaNaoVazaTextoTecnicoParaATela() {
        EscutaFalsa escuta = new EscutaFalsa();
        escuta.falha = new IOException("connect failed: 10.0.0.9/5353 detalhe do sistema");

        LeitorRedeLocal.Resultado amostra = leitor(escuta, new EnderecosFalsos()).varrer();

        assertFalse(amostra.escutou());
        assertEquals(LeitorRedeLocal.estadoDoMotivo(EscutaDeAnuncios.Motivo.FALHA_DE_REDE),
                amostra.estado());
        assertFalse("o estado nao pode carregar endereco nem texto cru: " + amostra.estado(),
                amostra.estado().contains("10.0.0.9"));
    }

    @Test
    public void excecaoDePlataformaNaEscutaNaoEAmostraDeLojaVazia() {
        // Prova de vida da fonte de rede: sem este braco a excecao escapava sem tocar
        // em escutaOk nem em ultimoEstado, e a pilula continuava em "ativo" em cima de
        // um leitor que ja tinha morrido.
        EscutaFalsa escuta = new EscutaFalsa();
        escuta.falhaDePlataforma = new IllegalStateException("o sistema parou de responder");
        LeitorRedeLocal leitor = leitor(escuta, new EnderecosFalsos());

        LeitorRedeLocal.Resultado amostra = leitor.varrer();

        assertFalse("excecao de plataforma nao e loja vazia", amostra.escutou());
        assertTrue("e nao sobra lista pela metade", amostra.aparelhos().isEmpty());
        assertFalse("a frase nao pode dizer que a escuta esta de pe: " + amostra.estado(),
                amostra.estado().contains("ativa"));
        assertTrue("a frase tem de nomear a indisponibilidade: " + amostra.estado(),
                amostra.estado().contains("indisponivel"));
        assertNotEquals("e nao pode repetir a frase da falha de rede",
                LeitorRedeLocal.estadoDoMotivo(EscutaDeAnuncios.Motivo.FALHA_DE_REDE), amostra.estado());
        assertFalse("a escuta nao segue ativa", leitor.escutaAtiva());
        assertTrue("a tentativa ficou registrada", leitor.algumaJanelaExecutada());
        assertFalse("o texto cru do sistema nao pode aparecer na tela",
                amostra.estado().contains("sistema"));
    }

    @Test
    public void excecaoDePlataformaNosEnderecosPropriosNaoAbreAJanela() {
        EscutaFalsa escuta = new EscutaFalsa();
        EnderecosFalsos proprios = new EnderecosFalsos();
        proprios.falhaDePlataforma = new NullPointerException("placa ausente");

        LeitorRedeLocal.Resultado amostra = leitor(escuta, proprios).varrer();

        assertFalse(amostra.escutou());
        assertTrue("a frase tem de nomear a indisponibilidade: " + amostra.estado(),
                amostra.estado().contains("indisponivel"));
        assertTrue("e a janela nem chega a ser aberta: " + escuta.janelasPedidas,
                escuta.janelasPedidas.isEmpty());
        assertFalse("a frase nao pode carregar texto cru", amostra.estado().contains("placa"));
    }

    @Test
    public void janelaBoaSeguidaDeExcecaoNaoDeixaAFraseVelhaDePe() {
        EscutaFalsa escuta = new EscutaFalsa();
        LeitorRedeLocal leitor = leitor(escuta, new EnderecosFalsos());
        leitor.varrer();
        assertTrue("a primeira janela foi boa", leitor.escutaAtiva());

        escuta.falhaDePlataforma = new IllegalStateException("recuso do sistema");
        LeitorRedeLocal.Resultado segunda = leitor.varrer();

        assertFalse("a segunda janela nao herda o sinal de vida da primeira", leitor.escutaAtiva());
        assertFalse(segunda.escutou());
        assertFalse("a frase da janela boa anterior nao pode continuar valendo",
                leitor.estadoParaExibir().contains("ativa"));
    }

    @Test
    public void semOEndererecoProprioAEscutaNemComeca() {
        EscutaFalsa escuta = new EscutaFalsa();
        EnderecosFalsos proprios = new EnderecosFalsos();
        proprios.falha = new IOException("o android nao revelou as placas");

        LeitorRedeLocal.Resultado amostra = leitor(escuta, proprios).varrer();

        assertFalse("contar sem saber quem sou e contar a mim mesmo", amostra.escutou());
        assertEquals(LeitorRedeLocal.ESTADO_SEM_ENDERECO_PROPRIO, amostra.estado());
        assertTrue("e a janela nem chega a ser aberta: " + escuta.janelasPedidas,
                escuta.janelasPedidas.isEmpty());
    }

    @Test
    public void algumaJanelaExecutadaSoExisteDepoisDaPrimeiraTentativa() {
        EscutaFalsa escuta = new EscutaFalsa();
        LeitorRedeLocal leitor = leitor(escuta, new EnderecosFalsos());

        assertFalse("aparelho onde ninguem abriu a fonte de rede nao pode ser chamado de falha",
                leitor.algumaJanelaExecutada());

        // Uma janela vazia ja conta: ela foi tentada, e o balcao passou de "nunca
        // iniciado" para "esta escutando".
        escuta.vistos = Collections.<String>emptyList();
        leitor.varrer();
        assertTrue("janela vazia ainda foi uma janela", leitor.algumaJanelaExecutada());
    }

    @Test
    public void janelaRecusadaTambemContaComoTentada() {
        EscutaFalsa escuta = new EscutaFalsa();
        escuta.falha = new IOException("radio desligado");

        LeitorRedeLocal leitor = leitor(escuta, new EnderecosFalsos());
        assertFalse(leitor.algumaJanelaExecutada());
        assertFalse("escuta recusada nao e amostra", leitor.varrer().escutou());

        // Depois da recusa a tela ja tem do que acusar falta: nao e mais "nunca iniciado".
        assertTrue("recusa foi uma tentativa", leitor.algumaJanelaExecutada());
        assertFalse("a recusa nao reabre a conta de clientes", leitor.escutaAtiva());
    }

    @Test
    public void estadoAntesDaPrimeiraVarreduraNaoPrometeNada() {
        LeitorRedeLocal leitor = leitor(new EscutaFalsa(), new EnderecosFalsos());

        assertEquals(LeitorRedeLocal.ESTADO_INICIAL, leitor.estadoParaExibir());
        assertFalse("antes da primeira janela nao ha escuta ativa", leitor.escutaAtiva());
    }

    @Test
    public void oEstadoExibidoRefleteAUltimaJanela() {
        EscutaFalsa escuta = new EscutaFalsa();
        LeitorRedeLocal leitor = leitor(escuta, new EnderecosFalsos());
        leitor.varrer();

        escuta.falha = new EscutaDeAnuncios.Indisponivel(EscutaDeAnuncios.Motivo.RADIO_DESLIGADO);
        leitor.varrer();

        assertNotEquals(LeitorRedeLocal.ESTADO_INICIAL, leitor.estadoParaExibir());
        assertTrue(leitor.estadoParaExibir().contains("radio"));
        assertFalse(leitor.escutaAtiva());
    }

    @Test
    public void osEnderecosDaPlataformaNaoIncluemOMacacoDeLoopback() throws Exception {
        Set<String> meus = new LeitorRedeLocal.DaPlataforma().ler();

        assertFalse("127.0.0.1 nao e endereco de placa: " + meus, meus.contains("127.0.0.1"));
        for (String endereco : meus) {
            assertFalse("endereco de loopback na lista: " + endereco,
                    InetAddress.getByName(endereco).isLoopbackAddress());
        }
    }

    @Test
    public void recusasDeMontagem() {
        try {
            new LeitorRedeLocal(null, new EnderecosFalsos(), 1_000L);
            fail("leitor sem escuta nao deveria nascer");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("escuta"));
        }
        try {
            new LeitorRedeLocal(new EscutaFalsa(), null, 1_000L);
            fail("leitor sem leitura do endereco proprio nao deveria nascer");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("endereco"));
        }
        try {
            new LeitorRedeLocal(new EscutaFalsa(), new EnderecosFalsos(), 0L);
            fail("janela zero nao e janela");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("janela"));
        }
    }
}
