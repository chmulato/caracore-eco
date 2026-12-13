// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.comum;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.List;

import org.junit.Test;

import br.com.caracore.eco.atualizacao.AvisoDeNovidade;
import br.com.caracore.eco.dominio.NivelAlerta;

/**
 * A cartilha do cartao de convite da casa.
 *
 * O que ela confere, em linguagem de loja: que o cartao existe e se escreve
 * inteiro sem internet, que ele nao tapa a operacao (nao e modal, comeca recolhido
 * e a pessoa pode abrir e fechar), que as duas frentes da linha CSO sao descritas
 * com as palavras que a casa publica (docs/00, secao 12.8, e as caixas V-39..V-45),
 * que o botao so aponta para os dois enderecos pinados, e que o registro do
 * aparelho nunca mente sobre o que o navegador fez.
 *
 * O que ela nao confere: o pixel. Nenhuma tela roda aqui -- a traducao para
 * widgets esta em `aparelho/CartaoDeConvite.java` e e garantida apenas por
 * compilacao no passo [2/3] de `ferramentas\validar-canal-atualizacao.bat`. A
 * comparacao do cartao com a pagina publicada da vitrine tambem nao passa por
 * aqui: quem le `docs/index.html` e o instrumento do canal (sessao 11), porque um
 * teste de unidade que dependesse do caminho do repositorio quebraria no Gradle.
 */
public class ConviteDaCasaTest {

    private static final ConviteDaCasa.Frente FROTAS = ConviteDaCasa.Frente.FROTAS;
    private static final ConviteDaCasa.Frente TRANSP = ConviteDaCasa.Frente.TRANSPORTES;

    // ---------------------------------------------------------------- o basico

    @Test
    public void oCartaoNaoDependeDeRedeParaRenderizar() {
        assertFalse(ConviteDaCasa.requerInternet());
        assertFalse(ConviteDaCasa.linhasVisiveis(ConviteDaCasa.Estado.ABERTO).isEmpty());
    }

    @Test
    public void oCartaoNuncaEModal() {
        assertFalse(ConviteDaCasa.eModal());
    }

    @Test
    public void nenhumaLinhaDoCartaoPrometeArquivo() {
        assertFalse(ConviteDaCasa.prometeArquivo());
        for (String linha : ConviteDaCasa.linhasVisiveis(ConviteDaCasa.Estado.ABERTO)) {
            assertFalse("o cartao escreve .apk: " + linha, linha.contains(".apk"));
            assertFalse("o cartao manda baixar: " + linha, linha.contains("baixe"));
        }
    }

    @Test
    public void abrirPaginaNaoPedePermissaoNenhuma() {
        assertFalse(ConviteDaCasa.precisaDePermissao());
    }

    @Test
    public void oCartaoAbreRecolhidoParaNaoEmpurrarOPainel() {
        assertEquals(ConviteDaCasa.Estado.RECOLHIDO, ConviteDaCasa.estadoInicial());
    }

    @Test
    public void recolhidoEExatamenteUmaLinha() {
        List<String> linhas = ConviteDaCasa.linhasVisiveis(ConviteDaCasa.Estado.RECOLHIDO);
        assertEquals(1, linhas.size());
        assertEquals(ConviteDaCasa.linhaDoConvite(), linhas.get(0));
    }

    @Test
    public void aLinhaQueSobraAindaConvidaMasNaoDaEndereco() {
        String linha = ConviteDaCasa.linhaDoConvite();
        assertTrue(linha.contains("duas outras frentes"));
        assertTrue(linha.contains("navegador"));
        assertFalse("a linha recolhida carrega endereco: " + linha, linha.contains("http"));
        assertFalse(linha.contains("08/11/2028"));
    }

    @Test
    public void recolhidoNaoOfereceBotaoEAbertoOferece() {
        assertFalse(ConviteDaCasa.ofereceAcao(ConviteDaCasa.Estado.RECOLHIDO));
        assertTrue(ConviteDaCasa.ofereceAcao(ConviteDaCasa.Estado.ABERTO));
    }

    @Test
    public void oCorpoEsvaziaQuandoRecolhido() {
        assertTrue(ConviteDaCasa.linhasDoCorpo(ConviteDaCasa.Estado.RECOLHIDO).isEmpty());
        assertEquals(19, ConviteDaCasa.linhasDoCorpo(ConviteDaCasa.Estado.ABERTO).size());
    }

    @Test
    public void linhasVisiveisSaoSempreALinhaMaisOCorpo() {
        for (ConviteDaCasa.Estado estado : ConviteDaCasa.Estado.values()) {
            assertEquals(ConviteDaCasa.linhasDoCorpo(estado).size() + 1,
                    ConviteDaCasa.linhasVisiveis(estado).size());
        }
    }

    @Test
    public void alternarVaiEVoltaSemPularUmEstado() {
        ConviteDaCasa.Estado aberto = ConviteDaCasa.Estado.ABERTO;
        assertEquals(ConviteDaCasa.Estado.RECOLHIDO, ConviteDaCasa.alternar(aberto));
        assertEquals(aberto, ConviteDaCasa.alternar(ConviteDaCasa.Estado.RECOLHIDO));
        assertEquals(aberto, ConviteDaCasa.alternar(ConviteDaCasa.alternar(aberto)));
    }

    @Test
    public void oRotuloDoControleMudaComOEstado() {
        assertEquals(ConviteDaCasa.ROTULO_PARA_OCULTAR,
                ConviteDaCasa.rotuloDoRecolher(ConviteDaCasa.Estado.ABERTO));
        assertEquals(ConviteDaCasa.ROTULO_PARA_MOSTRAR,
                ConviteDaCasa.rotuloDoRecolher(ConviteDaCasa.Estado.RECOLHIDO));
    }

    @Test
    public void estadoNuloERecusadoComONomeDoCampo() {
        recusarEstadoNulo(new Runnable() {
            public void run() {
                ConviteDaCasa.linhasVisiveis(null);
            }
        });
        recusarEstadoNulo(new Runnable() {
            public void run() {
                ConviteDaCasa.linhasDoCorpo(null);
            }
        });
        recusarEstadoNulo(new Runnable() {
            public void run() {
                ConviteDaCasa.alternar(null);
            }
        });
        recusarEstadoNulo(new Runnable() {
            public void run() {
                ConviteDaCasa.rotuloDoRecolher(null);
            }
        });
    }

    @Test
    public void asLinhasDoCartaoNaoSaoEditaveisPorQuemRecebe() {
        tentarPlantar(ConviteDaCasa.linhasVisiveis(ConviteDaCasa.Estado.ABERTO));
        tentarPlantar(ConviteDaCasa.oQueOEcoFaz());
        tentarPlantar(ConviteDaCasa.painelDeCores());
        tentarPlantar(ConviteDaCasa.frentes());
        tentarPlantar(ConviteDaCasa.blocoDa(FROTAS));
    }

    // ------------------------------------------------- o que o Eco permite

    @Test
    public void tresLinhasDizemOQueOEcoFazNaTela() {
        List<String> linhas = ConviteDaCasa.oQueOEcoFaz();
        assertEquals(3, linhas.size());
        assertTrue(linhas.get(0).contains("sem depender de internet"));
        assertTrue(linhas.get(1).contains("tempo de residencia"));
        assertTrue(linhas.get(2).contains("painel de quatro cores"));
    }

    @Test
    public void nenhumaLinhaDoEcoPrometeOHistoricoQueAindaEstaVermelho() {
        // validar-camada-dados.bat mediu 58 verificacoes com 7 falhas em
        // 28/11/2026. Enquanto ele estiver vermelho, a tela nao escreve
        // "historico": a vitrine nao promete o que o banco de prova recusa.
        for (String linha : ConviteDaCasa.oQueOEcoFaz()) {
            assertFalse("promessa de historico sem portao verde: " + linha,
                    linha.toLowerCase().contains("historico"));
        }
    }

    @Test
    public void aLimitacaoDeAparelhoEAssumidaAntesDeQualquerCor() {
        String frase = ConviteDaCasa.limitacaoDeAparelho();
        assertTrue(frase.contains("bloqueado"));
        assertTrue(frase.contains("standby"));
        assertTrue(frase.contains("permissao negada"));
        assertTrue(frase.contains("economia extrema de bateria"));
        assertTrue(frase.contains("cinza"));
    }

    @Test
    public void oPainelTemQuatroCoresNaOrdemQueATabelaDaCasa() {
        List<String> nomes = ConviteDaCasa.nomesDasCores();
        assertEquals(4, nomes.size());
        assertEquals("Verde", nomes.get(0));
        assertEquals("Amarelo", nomes.get(1));
        assertEquals("Vermelho", nomes.get(2));
        assertEquals("Cinza", nomes.get(3));
    }

    @Test
    public void cadaLegendaComecaComONomeDaSuaCor() {
        List<String> nomes = ConviteDaCasa.nomesDasCores();
        List<String> painel = ConviteDaCasa.painelDeCores();
        assertEquals(nomes.size(), painel.size());
        for (int i = 0; i < nomes.size(); i++) {
            assertTrue(painel.get(i), painel.get(i).startsWith(nomes.get(i) + ":"));
        }
    }

    @Test
    public void osLimiaresDaLegendaSaoOsDoDominio() {
        int aviso = (int) Math.round(NivelAlerta.AVISO.fracaoDoLimite() * 100);
        int critico = (int) Math.round(NivelAlerta.CRITICO.fracaoDoLimite() * 100);
        int extremo = (int) Math.round(NivelAlerta.EXTREMO.fracaoDoLimite() * 100);
        assertEquals(80, aviso);
        assertEquals(100, critico);
        assertEquals(130, extremo);
        List<String> painel = ConviteDaCasa.painelDeCores();
        assertTrue(painel.get(0), painel.get(0).contains(aviso + " %"));
        assertTrue(painel.get(1),
                painel.get(1).contains(aviso + " %") && painel.get(1).contains(critico + " %"));
        assertTrue(painel.get(2),
                painel.get(2).contains(critico + " %") && painel.get(2).contains(extremo + " %"));
    }

    @Test
    public void oCinzaNuncaEChamadoDeVermelhoNemDeVerde() {
        String cinza = ConviteDaCasa.painelDeCores().get(3);
        assertTrue(cinza, cinza.contains("Nao e vermelho"));
        assertTrue(cinza, cinza.contains("nunca aparece como verde"));
    }

    @Test
    public void aFraseDeIndependenciaFalaDeContaEDeContratacao() {
        String frase = ConviteDaCasa.linhaDeIndependencia();
        assertTrue(frase, frase.contains("nao exige conta"));
        assertTrue(frase, frase.contains("contratacao da linha CSO"));
        assertTrue(frase, frase.contains(MarcaCaraCore.PRODUTO_ECO));
    }

    // ------------------------------------------------------ as duas frentes

    @Test
    public void asFrentesVemNaOrdemDoQueJaEstaNoAr() {
        List<ConviteDaCasa.Frente> frentes = ConviteDaCasa.frentes();
        assertEquals(2, frentes.size());
        assertEquals(FROTAS, frentes.get(0));
        assertEquals(TRANSP, frentes.get(1));
    }

    @Test
    public void osNomesLongosSaoOsDaPaginaDeDisponibilidade() {
        assertEquals("CaraCore CSO Gestao de Frotas", ConviteDaCasa.nomeDa(FROTAS));
        assertEquals("CaraCore CSO Gestao de Transportes", ConviteDaCasa.nomeDa(TRANSP));
        assertTrue(MarcaCaraCore.comecaComNomeDaCasa(ConviteDaCasa.nomeDa(FROTAS)));
    }

    @Test
    public void oSeloDaFrotasECopiadoDaPaginaPublicada() {
        assertEquals("Disponivel - em producao", ConviteDaCasa.seloDa(FROTAS));
    }

    @Test
    public void oSeloDoTransportesTemODiaAlvoSemPrometerEntrega() {
        String selo = ConviteDaCasa.seloDa(TRANSP);
        assertEquals("Em desenvolvimento - alvo 08/11/2028", selo);
        assertTrue(selo.contains("08/11/2028"));
        assertFalse("vocabulario interno de canal na tela", selo.contains("Release Candidate"));
    }

    @Test
    public void aFrotasDizONaoFazComAsPalavrasDaPagina() {
        String ressalva = ConviteDaCasa.ressalvaDa(FROTAS);
        assertTrue(ressalva, ressalva.contains("nao emite nota fiscal"));
        assertTrue(ressalva, ressalva.contains("nao e rastreador"));
        assertTrue(ressalva, ressalva.contains("no navegador"));
    }

    @Test
    public void oTransportesDizQueNaoHaArquivoPublicoAgora() {
        String ressalva = ConviteDaCasa.ressalvaDa(TRANSP);
        assertTrue(ressalva, ressalva.contains("nao ha arquivo publico agora"));
        assertTrue(ressalva, ressalva.contains("a data nao libera a entrega "));
        assertTrue(ressalva, ressalva.contains("Virtual Tracker"));
    }

    @Test
    public void nenhumaCopyDaLinhaUsaOTermoLancamentoFinal() {
        for (ConviteDaCasa.Frente frente : ConviteDaCasa.frentes()) {
            String tudo = ConviteDaCasa.nomeDa(frente) + ConviteDaCasa.seloDa(frente)
                    + ConviteDaCasa.ressalvaDa(frente);
            assertFalse(tudo.contains("lancamento final"));
            assertFalse(tudo.contains("Release Candidate"));
        }
    }

    @Test
    public void osDoisEnderecosSaoOsPinadosLetraPorLetra() {
        assertEquals("https://cso.caracore.com.br/", ConviteDaCasa.enderecoOficial(FROTAS));
        assertEquals("https://cso-transp.caracore.com.br/disponibilidade.html",
                ConviteDaCasa.enderecoOficial(TRANSP));
    }

    @Test
    public void ancorarNaCasaPassaOsDoisEnderecosDaCasa() {
        assertEquals(ConviteDaCasa.enderecoOficial(FROTAS),
                ConviteDaCasa.ancorarNaCasa(ConviteDaCasa.enderecoOficial(FROTAS)));
        assertEquals(ConviteDaCasa.enderecoOficial(TRANSP),
                ConviteDaCasa.ancorarNaCasa(ConviteDaCasa.enderecoOficial(TRANSP)));
    }

    @Test
    public void hostQueComecaComoDaCasaMasTerminaEmOutraCoisaERecusado() {
        recusarUrl("https://cso.caracore.com.br.promo.example/");
        assertFalse(ConviteDaCasa.ehEnderecoDaCasa("https://cso.caracore.com.br.promo.example/"));
    }

    @Test
    public void httpSemTlsNoLugarDoEnderecoErrecusado() {
        recusarUrl("http://cso.caracore.com.br/");
    }

    @Test
    public void outroCaminhoNoHostDaCasaTambemERecusado() {
        // Deliberado: o cartao escreve dois enderecos, nao "o site do CSO". Um
        // caminho novo e decisao nova, e a vitrine e o app tem de mudar juntos.
        recusarUrl("https://cso.caracore.com.br/precos.html");
        recusarUrl("https://cso-transp.caracore.com.br/");
    }

    @Test
    public void enderecoVazioOuNuloNuncaViraClique() {
        recusarUrlSemEsperanca("");
        recusarUrlSemEsperanca(null);
    }

    @Test
    public void frenteNulaERecusadaEmTodasAsLeiturasDaFrente() {
        final ConviteDaCasa.Frente nula = null;
        recusarFrenteNula(new ChamadaDeFrente() {
            public String chamar() {
                return ConviteDaCasa.nomeDa(nula);
            }
        });
        recusarFrenteNula(new ChamadaDeFrente() {
            public String chamar() {
                return ConviteDaCasa.seloDa(nula);
            }
        });
        recusarFrenteNula(new ChamadaDeFrente() {
            public String chamar() {
                return ConviteDaCasa.ressalvaDa(nula);
            }
        });
        recusarFrenteNula(new ChamadaDeFrente() {
            public String chamar() {
                return ConviteDaCasa.enderecoOficial(nula);
            }
        });
        recusarFrenteNula(new ChamadaDeFrente() {
            public String chamar() {
                return ConviteDaCasa.chaveDa(nula);
            }
        });
        recusarFrenteNula(new ChamadaDeFrente() {
            public String chamar() {
                return ConviteDaCasa.paraLog(nula, ConviteDaCasa.Falha.NENHUMA);
            }
        });
    }

    // ------------------------------------------------------ falha e registro

    @Test
    public void semNavegadorAFraseDaCasaTemAcaoEAcusaOMotivo() {
        String frase = ConviteDaCasa.textoDaFalha(ConviteDaCasa.Falha.SEM_NAVEGADOR);
        assertTrue(frase, frase.contains("Sem navegador neste aparelho"));
        assertTrue(frase, frase.contains("outro aparelho"));
        assertTrue(frase, frase.contains("Nada da sua operacao foi perdido"));
    }

    @Test
    public void semFalhaOFraseDaFalhaEVazia() {
        assertEquals("", ConviteDaCasa.textoDaFalha(ConviteDaCasa.Falha.NENHUMA));
        assertEquals("", ConviteDaCasa.textoDaFalha(null));
    }

    @Test
    public void oLogNuncaAfirmaQueAPaginaAbriu() {
        String[] proibidas = new String[] { "abriu", "carregou", "baixou", "instalou", "online" };
        for (ConviteDaCasa.Frente frente : ConviteDaCasa.frentes()) {
            for (ConviteDaCasa.Falha falha : ConviteDaCasa.Falha.values()) {
                String linha = ConviteDaCasa.paraLog(frente, falha);
                for (int i = 0; i < proibidas.length; i++) {
                    assertFalse(frente + "/" + falha + ": " + linha,
                            linha.toLowerCase().contains(proibidas[i]));
                }
            }
        }
    }

    @Test
    public void oLogNomeiaAFrenteEoMotivo() {
        assertEquals("convite[frotas] pedido de abertura entregue ao sistema",
                ConviteDaCasa.paraLog(FROTAS, ConviteDaCasa.Falha.NENHUMA));
        assertEquals("convite[transportes] pedido de abertura devolvido: sem navegador instalado",
                ConviteDaCasa.paraLog(TRANSP, ConviteDaCasa.Falha.SEM_NAVEGADOR));
    }

    @Test
    public void aChaveDoLogECurtaMinusculaESemEspaco() {
        for (ConviteDaCasa.Frente frente : ConviteDaCasa.frentes()) {
            String chave = ConviteDaCasa.chaveDa(frente);
            assertFalse(chave.contains(" "));
            assertEquals(chave.toLowerCase(), chave);
            assertTrue(ConviteDaCasa.paraLog(frente, ConviteDaCasa.Falha.NENHUMA)
                    .contains("[" + chave + "]"));
        }
    }

    // ----------------------------------------------------------- a marca

    @Test
    public void aAssinaturaDaCasaEAJuncaoDasDuasPalavrasDoAviso() {
        // O que a faixa escreve no rodape esta pinado, letra por letra, em
        // AvisoDeNovidadeTest#linhaDaMarcaEAsDuasPalavrasRegistradas. Aqui entra a
        // outra metade: as duas palavras que a faixa usa sao as mesmas desta casa,
        // e a junta nao existe em nenhum outro arquivo de producao.
        assertEquals(MarcaCaraCore.RAZAO_SOCIAL, AvisoDeNovidade.MARCA);
        assertEquals(MarcaCaraCore.PRODUTO_ECO, AvisoDeNovidade.PRODUTO);
        assertEquals("Cara Core Informatica - CaraCore Eco", MarcaCaraCore.assinatura());
        assertEquals(AvisoDeNovidade.MARCA + " - " + AvisoDeNovidade.PRODUTO,
                MarcaCaraCore.assinatura());
    }

    @Test
    public void textoColadoDeForaNaoPassaPorNomeDaCasa() {
        assertFalse(MarcaCaraCore.comecaComNomeDaCasa(null));
        assertFalse(MarcaCaraCore.comecaComNomeDaCasa(""));
        assertFalse(MarcaCaraCore.comecaComNomeDaCasa("Oportunidade imperdivel de Parceiro"));
        assertTrue(MarcaCaraCore.comecaComNomeDaCasa(MarcaCaraCore.PRODUTO_ECO + " 1.0"));
        assertTrue(MarcaCaraCore.comecaComNomeDaCasa(MarcaCaraCore.LINHA_CSO));
    }

    @Test
    public void oCartaoInteiroEASCIIVisivelSemControle() {
        for (String linha : ConviteDaCasa.linhasVisiveis(ConviteDaCasa.Estado.ABERTO)) {
            for (int i = 0; i < linha.length(); i++) {
                char c = linha.charAt(i);
                assertTrue("char " + (int) c + " na posicao " + i + " de: " + linha,
                        c >= 0x20 && c < 0x7F);
            }
        }
    }

    // ------------------------------------------------------------- ajuda

    private interface ChamadaDeFrente {
        String chamar();
    }

    private static void recusarFrenteNula(ChamadaDeFrente chamada) {
        try {
            chamada.chamar();
            fail("frente nula deveria recusar");
        } catch (RecusaConvite esperada) {
            assertEquals("frente", esperada.campo());
        }
    }

    private static void recusarEstadoNulo(Runnable acao) {
        try {
            acao.run();
            fail("estado nulo deveria recusar");
        } catch (RecusaConvite esperada) {
            assertEquals("estado", esperada.campo());
        }
    }

    private static void recusarUrl(String url) {
        try {
            ConviteDaCasa.ancorarNaCasa(url);
            fail("endereco deveria recusar: " + url);
        } catch (RecusaConvite esperada) {
            assertEquals("url", esperada.campo());
            assertTrue(esperada.getMessage(), esperada.getMessage().contains("esperado"));
        }
    }

    private static void recusarUrlSemEsperanca(String url) {
        try {
            ConviteDaCasa.ancorarNaCasa(url);
            fail("endereco deveria recusar: " + url);
        } catch (RecusaConvite esperada) {
            assertEquals("url", esperada.campo());
        }
    }

    private static void tentarPlantar(java.util.Collection<?> linhas) {
        try {
            linhas.clear();
            fail("o cartao devolveu lista modificavel");
        } catch (UnsupportedOperationException esperada) {
            assertEquals(esperada.getClass(), UnsupportedOperationException.class);
        }
    }
}
