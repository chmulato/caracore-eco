// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;

import org.junit.Test;

/**
 * A cartilha da faixa de novidade: quando ela aparece, quando fica calada, o
 * que o botao abre e o que a tela tem proibido de dizer.
 *
 * O que esta cartilha **nao** e: uma prova de transporte. O que o gateway
 * responde, em soquete real contra 127.0.0.1, e de {@code ClienteDeCanalTest}.
 * Aqui entra o outro lado: dado um {@link ResultadoDaConferencia} que o cliente
 * devolve de fato, o que a interface pode escrever. Os resultados sao montados
 * pelo construtor do pacote, com o {@link ManifestoEco} parseado do payload real
 * -- sem duble de manifesto, sem String inventada no lugar do anuncio.
 *
 * As combinacoes provadas sao as que {@code classificar} e {@code semAnuncio}
 * do cliente produzem. Estado que o cliente nao produz nao entra aqui, para a
 * cartilha nao virar lista de desejos.
 */
public class AvisoDeNovidadeTest {

    private static final String SHA_A =
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private static final String SHA_B =
            "fedcba9876543210fedcba9876543210fedcba9876543210fedcba9876543210";
    private static final String RESUMO_A = "0123456789ab";
    private static final String RESUMO_B = "fedcba987654";

    private static final int CODE_LOCAL = 7;
    private static final int CODE_NOVO = 8;
    private static final String NOME_LOCAL = "1.0.0";
    private static final String NOME_NOVO = "1.1.0";
    private static final String NOME_OUTRO = "0.9.0";
    private static final String PUBLICADO_EM = "2026-11-28T14:00:00Z";

    // ------------------------------------------------------------------ faixa

    @Test
    public void anuncioNovoConferidoAbreFaixaComONumeroAssinado() {
        AvisoDeNovidade aviso = new AvisoDeNovidade(
                viva(ResultadoDaConferencia.Estado.NOVIDADE, ResultadoDaConferencia.Assinatura.CONFERIDA,
                        manifesto(CODE_NOVO, NOME_NOVO, 1, null), false,
                        "anuncio assinado lido do gateway"),
                CODE_LOCAL);
        assertEquals(AvisoDeNovidade.Tipo.NOVIDADE, aviso.tipo());
        assertTrue("a faixa entra na tela", aviso.mostraFaixa());
        assertEquals("Novo CaraCore Eco 1.1.0 disponivel", aviso.titulo());
        assertTrue("o detalhe diz que foi esta consulta que falou: " + aviso.detalhe(),
                aviso.detalhe().startsWith("anuncio assinado pela casa nesta consulta"));
        assertFalse("nenhuma faixa e janela bloqueante", aviso.eModal());
    }

    @Test
    public void mesmaVersaoDoAparelhoNaoAbreFaixaMasOPainelDizIsso() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.JA_ATUALIZADO,
                ResultadoDaConferencia.Assinatura.CONFERIDA,
                manifesto(CODE_LOCAL, NOME_LOCAL, 1, null), false,
                "o gateway anuncia a versao que ja esta aqui");
        AvisoDeNovidade aviso = new AvisoDeNovidade(r, CODE_LOCAL);
        assertEquals(AvisoDeNovidade.Tipo.NADA, aviso.tipo());
        assertFalse("nao ha o que anunciar, nao ha faixa", aviso.mostraFaixa());
        assertEquals("", aviso.titulo());
        assertEquals("voce ja esta na versao 1.0.0 | o gateway anuncia a versao que ja esta aqui",
                aviso.linhaDoPainel());
    }

    @Test
    public void quedaDeRedeSemMemoriaNaoAbreFaixaENaoOfereceAcao() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.SEM_REDE,
                ResultadoDaConferencia.Assinatura.SEM_RESPOSTA, null, false,
                "o canal nao respondeu (SocketTimeoutException)");
        AvisoDeNovidade aviso = new AvisoDeNovidade(r, CODE_LOCAL);
        assertFalse(aviso.mostraFaixa());
        assertFalse("sem anuncio, sem botao", aviso.ofereceAcao());
        assertEquals("", aviso.enderecoDaAcao());
        assertTrue("a frase diz que o local nao muda: " + aviso.linhaDoPainel(),
                aviso.linhaDoPainel().contains("nada do funcionamento local muda por isso"));
    }

    @Test
    public void canalSemAnuncioPublicadoNaoAbreFaixa() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.CANAL_NAO_PUBLICADO,
                ResultadoDaConferencia.Assinatura.SEM_RESPOSTA, null, false,
                "o gateway respondeu 404 com not_found");
        AvisoDeNovidade aviso = new AvisoDeNovidade(r, CODE_LOCAL);
        assertEquals(AvisoDeNovidade.Tipo.NADA, aviso.tipo());
        assertTrue("o painel guarda o numero que o gateway deu: " + aviso.linhaDoPainel(),
                aviso.linhaDoPainel().contains("404"));
        assertFalse(aviso.ofereceAcao());
    }

    @Test
    public void respostaInvalidaNaoAbreFaixaMasLevaONomeDoProblemaAoPainel() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.RESPOSTA_INVALIDA,
                ResultadoDaConferencia.Assinatura.NAO_CONFERIDA, null, false,
                "o anuncio que chegou nao e aproveitavel: corpo que nao e JSON");
        AvisoDeNovidade aviso = new AvisoDeNovidade(r, CODE_LOCAL);
        assertFalse("resposta torta nao vira aviso na cara do lojista", aviso.mostraFaixa());
        assertTrue("o painel nomeia o que chegou: " + aviso.linhaDoPainel(),
                aviso.linhaDoPainel().contains("corpo que nao e JSON"));
        assertEquals("", aviso.rotuloDaAcao());
    }

    @Test
    public void assinaturaRecusadaNaoAbreFaixaEOfereceMenosAindaUmDownload() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.ASSINATURA_RECUSADA,
                ResultadoDaConferencia.Assinatura.RECUSADA, null, false,
                "a assinatura nao bate com a chave embutida no aplicativo");
        AvisoDeNovidade aviso = new AvisoDeNovidade(r, CODE_LOCAL);
        assertFalse(aviso.mostraFaixa());
        assertFalse("a recusa mais grave e a que nao pode virar botao", aviso.ofereceAcao());
        assertEquals("", aviso.enderecoDaAcao());
        assertTrue(aviso.linhaDoPainel().contains("chave embutida"));
    }

    @Test
    public void memoriaConferidaAbreFaixaEAvisaQueFoiAMemoria() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.NOVIDADE,
                ResultadoDaConferencia.Assinatura.CONFERIDA,
                manifesto(CODE_NOVO, NOME_NOVO, 1, null), true,
                "o canal nao respondeu (ConnectException); mostrados aqui sao o ultimo anuncio"
                        + " conferido neste aparelho");
        AvisoDeNovidade aviso = new AvisoDeNovidade(r, CODE_LOCAL);
        assertTrue("a memoria conferida anuncia igual", aviso.mostraFaixa());
        assertTrue("a faixa diz de onde veio o numero: " + aviso.detalhe(),
                aviso.detalhe().startsWith("ultimo numero conferido neste aparelho;"
                        + " o canal nao respondeu agora"));
        assertTrue("o contato perdido continua escrito no painel: " + aviso.linhaDoPainel(),
                aviso.linhaDoPainel().contains("ConnectException"));
    }

    @Test
    public void aparelhoAbaixoDoMinimoMudaOTituloSemTravarNada() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.NOVIDADE,
                ResultadoDaConferencia.Assinatura.CONFERIDA,
                manifesto(CODE_NOVO, NOME_NOVO, CODE_LOCAL, null), false,
                "anuncio assinado lido do gateway");
        AvisoDeNovidade aviso = new AvisoDeNovidade(r, CODE_LOCAL - 1);
        assertEquals(AvisoDeNovidade.Tipo.NOVIDADE_ACIMA_DO_MINIMO, aviso.tipo());
        assertEquals("CaraCore Eco 1.1.0 precisa ser instalado", aviso.titulo());
        assertFalse("nem a obrigatoria toma o toque", aviso.eModal());
        assertTrue("o botao continua sendo o mesmo", aviso.ofereceAcao());
    }

    @Test
    public void nenhumaDecisaoDoAvisoEUMaJanelaModal() {
        assertFalse("a faixa e uma linha a mais, nunca uma janela na frente",
                avisoDeNovidade().eModal());
    }

    @Test
    public void avisoSemResultadoRecusaNomeandoADependencia() {
        try {
            new AvisoDeNovidade(null, CODE_LOCAL);
            fail("o aviso aceitou nascer sem consulta nenhuma");
        } catch (RecusaCanal e) {
            assertEquals("resultado", e.campo());
        }
    }

    // ------------------------------------------------------------------- acao

    @Test
    public void acaoAbreExatamenteOEnderecoAssinado() {
        ManifestoEco m = manifesto(CODE_NOVO, NOME_NOVO, 1, null);
        AvisoDeNovidade aviso = new AvisoDeNovidade(
                viva(ResultadoDaConferencia.Estado.NOVIDADE, ResultadoDaConferencia.Assinatura.CONFERIDA,
                        m, false, ""),
                CODE_LOCAL);
        assertEquals("a acao nao remonta o nome do arquivo", m.apkUrl(), aviso.enderecoDaAcao());
        assertEquals(FichaDaLoja.urlOficial(NOME_NOVO), aviso.enderecoDaAcao());
    }

    @Test
    public void recusasNuncaDevolvemEnderecoDeAcao() {
        ResultadoDaConferencia.Estado[] estados = {ResultadoDaConferencia.Estado.SEM_REDE,
                ResultadoDaConferencia.Estado.CANAL_NAO_PUBLICADO,
                ResultadoDaConferencia.Estado.RESPOSTA_INVALIDA,
                ResultadoDaConferencia.Estado.ASSINATURA_RECUSADA,
                ResultadoDaConferencia.Estado.JA_ATUALIZADO};
        for (int i = 0; i < estados.length; i++) {
            ResultadoDaConferencia r = viva(estados[i], ResultadoDaConferencia.Assinatura.CONFERIDA,
                    estados[i] == ResultadoDaConferencia.Estado.JA_ATUALIZADO
                            ? manifesto(CODE_LOCAL, NOME_LOCAL, 1, null) : null,
                    false, "motivo");
            assertEquals("nenhum destes estados abre download: " + estados[i],
                    "", new AvisoDeNovidade(r, CODE_LOCAL).enderecoDaAcao());
        }
    }

    @Test
    public void rotuloDoBotaoEUnicoEDesapareceSemAcao() {
        assertEquals("Ver na loja oficial", avisoDeNovidade().rotuloDaAcao());
        assertEquals(AvisoDeNovidade.ROTULO_DA_ACAO, avisoDeNovidade().rotuloDaAcao());
        AvisoDeNovidade sem = new AvisoDeNovidade(
                viva(ResultadoDaConferencia.Estado.SEM_REDE,
                        ResultadoDaConferencia.Assinatura.SEM_RESPOSTA, null, false, ""),
                CODE_LOCAL);
        assertEquals("sem acao, sem rotulo escrito na tela", "", sem.rotuloDaAcao());
    }

    @Test
    public void hostDeForaDaGuardaDaCasaRecusaAntesDeVirarAviso() {
        try {
            manifestoComUrl(CODE_NOVO, NOME_NOVO, "https://outro-servidor.example.com/x.apk", SHA_A);
            fail("um host de fora passou pela guarda do manifesto");
        } catch (RecusaCanal e) {
            assertEquals("apkUrl", e.campo());
        }
    }

    @Test
    public void nomeDeArquivoForaDoCanonicoDaLojaRecusaAntesDeVirarAviso() {
        try {
            manifestoComUrl(CODE_NOVO, NOME_NOVO,
                    "https://download.caracore.com.br/eco/eco-latest.apk", SHA_A);
            fail("a ancora loja x gateway nao pegou o pacote plantado");
        } catch (RecusaCanal e) {
            assertEquals("apkUrl", e.campo());
            assertTrue("a recusa diz o esperado: " + e.getMessage(),
                    e.getMessage().contains(FichaDaLoja.urlOficial(NOME_NOVO)));
        }
    }

    // --------------------------------------------------- marca e integridade

    @Test
    public void faixaSempreCarregaONomeDoProduto() {
        AvisoDeNovidade aviso = avisoDeNovidade();
        assertTrue(aviso.titulo().contains(AvisoDeNovidade.PRODUTO));
        assertTrue(aviso.linhaDaMarca().contains(AvisoDeNovidade.PRODUTO));
    }

    @Test
    public void linhaDaMarcaEAsDuasPalavrasRegistradas() {
        assertEquals("Cara Core Informatica - CaraCore Eco", avisoDeNovidade().linhaDaMarca());
        assertEquals("Cara Core Informatica", AvisoDeNovidade.MARCA);
        assertEquals("CaraCore Eco", AvisoDeNovidade.PRODUTO);
    }

    @Test
    public void memoriaLocalTambemMostraAMarca() {
        AvisoDeNovidade aviso = new AvisoDeNovidade(
                viva(ResultadoDaConferencia.Estado.NOVIDADE,
                        ResultadoDaConferencia.Assinatura.CONFERIDA,
                        manifesto(CODE_NOVO, NOME_NOVO, 1, null), true, "motivo"),
                CODE_LOCAL);
        assertEquals("AvisoDeNovidade{NOVIDADE 1.1.0 cache}", aviso.toString());
        assertTrue(aviso.linhaDaMarca().startsWith(AvisoDeNovidade.MARCA));
    }

    @Test
    public void resumoDeIntegridadeMostraDozeDigitosEAOrigemDaAssinatura() {
        assertEquals("SHA-256 do pacote anunciado: " + RESUMO_A
                + "... - assinatura conferida com a chave da casa",
                avisoDeNovidade().resumoDeIntegridade());
    }

    @Test
    public void resumoDeIntegridadeDizQuandoFoiAMemoriaQueConferiu() {
        AvisoDeNovidade aviso = new AvisoDeNovidade(
                viva(ResultadoDaConferencia.Estado.NOVIDADE,
                        ResultadoDaConferencia.Assinatura.CONFERIDA,
                        manifesto(CODE_NOVO, NOME_NOVO, 1, null), true, "motivo"),
                CODE_LOCAL);
        assertTrue("a frase da assinatura nao pode esconder a memoria: " + aviso.resumoDeIntegridade(),
                aviso.resumoDeIntegridade().endsWith("guardada neste aparelho"));
    }

    @Test
    public void semFaixaNaoExisteResumoDeIntegridade() {
        assertEquals("", new AvisoDeNovidade(
                viva(ResultadoDaConferencia.Estado.SEM_REDE,
                        ResultadoDaConferencia.Assinatura.SEM_RESPOSTA, null, false, ""),
                CODE_LOCAL).resumoDeIntegridade());
    }

    @Test
    public void notasLongasSaoCortadasComReticencias() {
        StringBuilder notas = new StringBuilder();
        for (int i = 0; i < 40; i++) {
            notas.append("leitura de presenca no caixa. ");
        }
        String detalhe = avisoComNotas(notas.toString()).detalhe();
        assertTrue("as notas entram na faixa: " + detalhe, detalhe.contains("| notas: "));
        assertTrue("o corte termina em reticencias: " + detalhe, detalhe.endsWith("..."));
        assertTrue("a faixa nao cresce alem do limite: " + detalhe.length(),
                detalhe.length() < AvisoDeNovidade.MAXIMO_CARACTERES_DAS_NOTAS + 120);
    }

    @Test
    public void notasComQuebrasEControlesViramUmaLinhaSo() {
        String detalhe = avisoComNotas("caixa 1\\ncaixa 2\\u0007caixa 3").detalhe();
        assertTrue("as quebras viram espaco: " + detalhe, detalhe.contains("notas: caixa 1 caixa 2 caixa 3"));
        assertEquals("nenhum controle escapa para a faixa", -1, detalhe.indexOf((int) '\n'));
    }

    @Test
    public void manifestoSemNotasNaoEscreveAPalavraNotas() {
        assertFalse("a faixa nao inventa a linha de notas: " + avisoDeNovidade().detalhe(),
                avisoDeNovidade().detalhe().contains("notas"));
    }

    @Test
    public void tamanhoAnunciadoViraMegabytesParaCima() {
        assertTrue("o tamanho aparece arredondado para cima: " + avisoDeNovidade().detalhe(),
                avisoDeNovidade().detalhe().contains("cerca de 8 MB"));
    }

    @Test
    public void logDoAvisoNaoCarregaCaminhoNemControle() {
        String linha = avisoDeNovidade().paraLog();
        assertEquals("uma linha so: " + linha, -1, linha.indexOf((int) '\n'));
        assertFalse("nem um caminho de arquivo escapa: " + linha, linha.contains("\\"));
        assertTrue("o resumo, nao os 64 digitos: " + linha, linha.contains(RESUMO_A + "..."));
    }

    @Test
    public void logMostraOResumoEJaOsSessentaQuatroDigitos() {
        String linha = avisoDeNovidade().paraLog();
        assertNotEquals(SHA_A, linha);
        assertTrue(linha.contains("aviso=NOVIDADE"));
        assertTrue("o tempo da consulta esta no log: " + linha, linha.contains("tempo=42ms"));
    }

    // ----------------------------------------------------------------- painel

    @Test
    public void painelComFaixaDizOEstadoSemRepetirOTituloDaFaixa() {
        AvisoDeNovidade aviso = avisoDeNovidade();
        assertEquals("tem versao nova: CaraCore Eco 1.1.0 | anuncio assinado lido do gateway",
                aviso.linhaDoPainel());
        assertNotEquals("o painel e o registro, a faixa e o chamado: " + aviso.linhaDoPainel(),
                aviso.titulo(), aviso.linhaDoPainel());
    }

    // ------------------------------------------------- pacote conferido x anuncio

    @Test
    public void pacoteConferidoContraEsteAnuncioPermiteOferecerInstalacao() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.NOVIDADE,
                ResultadoDaConferencia.Assinatura.CONFERIDA,
                manifesto(CODE_NOVO, NOME_NOVO, 1, null), false, "motivo");
        PacoteValidado pacote = pacote(SHA_A, 8L * 1024L * 1024L, NOME_NOVO);
        assertTrue(AvisoDeNovidade.podeOferecerInstalacao(pacote, r));
        assertTrue("a frase diz o que a tela pode fazer: "
                + AvisoDeNovidade.fraseDoPacote(pacote, r),
                AvisoDeNovidade.fraseDoPacote(pacote, r).contains("instalador pode abrir"));
    }

    @Test
    public void pacoteConferidoContraOutroAnuncioNaoPermiteOferecerInstalacao() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.NOVIDADE,
                ResultadoDaConferencia.Assinatura.CONFERIDA,
                manifesto(CODE_NOVO, NOME_NOVO, 1, null), false, "motivo");
        PacoteValidado velho = pacote(SHA_B, 8L * 1024L * 1024L, NOME_OUTRO);
        assertFalse("um pacote de outro anuncio nao passa pela guarda da soma",
                AvisoDeNovidade.podeOferecerInstalacao(velho, r));
        assertTrue("a frase fecha a porta: " + AvisoDeNovidade.fraseDoPacote(velho, r),
                AvisoDeNovidade.fraseDoPacote(velho, r).contains("nada sera instalado"));
    }

    @Test
    public void semPacoteBaixadoAFraseDizQualSomaEsperada() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.NOVIDADE,
                ResultadoDaConferencia.Assinatura.CONFERIDA,
                manifesto(CODE_NOVO, NOME_NOVO, 1, null), false, "motivo");
        assertFalse(AvisoDeNovidade.podeOferecerInstalacao(null, r));
        assertEquals("nenhum pacote baixado ainda; a soma que ele tera de somar e " + RESUMO_A + "...",
                AvisoDeNovidade.fraseDoPacote(null, r));
    }

    @Test
    public void semAnuncioConferidoAFraseNaoAfirmaNadaSobreOAquivo() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.ASSINATURA_RECUSADA,
                ResultadoDaConferencia.Assinatura.RECUSADA, null, false,
                "a assinatura nao bate com a chave embutida no aplicativo");
        assertFalse("sem anuncio nao ha com o que comparar",
                AvisoDeNovidade.podeOferecerInstalacao(pacote(SHA_A, 8L * 1024L * 1024L, NOME_NOVO), r));
        assertEquals("ainda nao ha anuncio conferido neste aparelho, entao nao ha pacote o que conferir",
                AvisoDeNovidade.fraseDoPacote(pacote(SHA_A, 8L * 1024L * 1024L, NOME_NOVO), r));
    }

    // ------------------------------------- comparacao pela leitura da versao instalada

    /**
     * Os casos da porta que fala com {@link VersaoDoApp}. O que se prova aqui e a
     * estrita: mais nova avanca, igual e menor calam a faixa, e a leitura que nao
     * aconteceu ({@code NADA}, {@code null}, dados incompletos) nao vira oferta de
     * upgrade nem alarme de minimo. O numero de {@code int} que as outras provas
     * usam e o outro lado da mesma moeda: ele pressupoe uma leitura que ja houve.
     */
    @Test
    public void leituraMaisAntigaQueOAnuncioAbreFaixaPelaPortaDaLeitura() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.NOVIDADE,
                ResultadoDaConferencia.Assinatura.CONFERIDA,
                manifesto(CODE_NOVO, NOME_NOVO, 1, null), false, "anuncio assinado lido do gateway");
        AvisoDeNovidade aviso = new AvisoDeNovidade(r, instalada(CODE_LOCAL));
        assertEquals(AvisoDeNovidade.Tipo.NOVIDADE, aviso.tipo());
        assertTrue("a faixa entra na tela pela leitura, nao por um numero solto", aviso.mostraFaixa());
        assertEquals("Novo CaraCore Eco 1.1.0 disponivel", aviso.titulo());
    }

    @Test
    public void leituraIgualAoAnuncioNaoAbreFaixa() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.NOVIDADE,
                ResultadoDaConferencia.Assinatura.CONFERIDA,
                manifesto(CODE_NOVO, NOME_NOVO, 1, null), false, "anuncio assinado lido do gateway");
        assertEquals("a mesma versao nao e novidade", AvisoDeNovidade.Tipo.NADA,
                new AvisoDeNovidade(r, instalada(CODE_NOVO)).tipo());
    }

    @Test
    public void leituraMaisNovaQueOAnuncioNaoOfereceDowngrade() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.NOVIDADE,
                ResultadoDaConferencia.Assinatura.CONFERIDA,
                manifesto(CODE_NOVO, NOME_NOVO, 1, null), false, "anuncio assinado lido do gateway");
        AvisoDeNovidade aviso = new AvisoDeNovidade(r, instalada(CODE_NOVO + 1));
        assertEquals("anuncio mais velho que o aparelho nao e oferta",
                AvisoDeNovidade.Tipo.NADA, aviso.tipo());
        assertFalse("sem faixa nao ha botao", aviso.ofereceAcao());
    }

    @Test
    public void leituraAusenteNadaNaoAbreFaixaNemOFiltroDeMinimo() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.NOVIDADE,
                ResultadoDaConferencia.Assinatura.CONFERIDA,
                manifesto(CODE_NOVO, NOME_NOVO, CODE_NOVO, null), false,
                "anuncio assinado lido do gateway");
        AvisoDeNovidade aviso = new AvisoDeNovidade(r, VersaoDoApp.NADA);
        assertEquals("zero de leitura nao e versao antiga", AvisoDeNovidade.Tipo.NADA, aviso.tipo());
        assertFalse("a faixa fica calada", aviso.mostraFaixa());
        assertFalse("e o alarme de minimo tambem fica calado",
                r.exigeAtualizacaoAcimaDoMinimo(VersaoDoApp.NADA));
    }

    @Test
    public void leituraValidaNulaTambemFicaCalada() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.NOVIDADE,
                ResultadoDaConferencia.Assinatura.CONFERIDA,
                manifesto(CODE_NOVO, NOME_NOVO, CODE_NOVO, null), false, "anuncio assinado lido do gateway");
        assertEquals("uma leitura que nunca foi feita nao virou oferta", AvisoDeNovidade.Tipo.NADA,
                new AvisoDeNovidade(r, (VersaoDoApp) null).tipo());
    }

    @Test
    public void memoriaConferidaContraVersaoMaisAntigaNaoReabreFaixa() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.NOVIDADE,
                ResultadoDaConferencia.Assinatura.CONFERIDA,
                manifesto(CODE_NOVO, NOME_NOVO, 1, null), true,
                "o ultimo anuncio guardado, conferido agora");
        assertEquals("o aparelho ja foi atualizado depois daquele guardado", AvisoDeNovidade.Tipo.NADA,
                new AvisoDeNovidade(r, instalada(CODE_NOVO)).tipo());
    }

    @Test
    public void leituraAbaixoDoMinimoAvancaParaAcimaDoMinimo() {
        ResultadoDaConferencia r = viva(ResultadoDaConferencia.Estado.NOVIDADE,
                ResultadoDaConferencia.Assinatura.CONFERIDA,
                manifesto(CODE_NOVO, NOME_NOVO, CODE_LOCAL, null), false,
                "anuncio assinado lido do gateway");
        AvisoDeNovidade aviso = new AvisoDeNovidade(r, instalada(CODE_LOCAL - 1));
        assertEquals(AvisoDeNovidade.Tipo.NOVIDADE_ACIMA_DO_MINIMO, aviso.tipo());
        assertEquals("CaraCore Eco 1.1.0 precisa ser instalado", aviso.titulo());
        assertFalse("nem a obrigatoria toma o toque", aviso.eModal());
    }

    @Test
    public void avisoSemResultadoComLeituraRecusaNomeandoADependencia() {
        try {
            new AvisoDeNovidade(null, VersaoDoApp.NADA);
            fail("o aviso aceitou nascer sem consulta nenhuma");
        } catch (RecusaCanal e) {
            assertEquals("resultado", e.campo());
        }
    }

    // --------------------------------------------------------------- espaco do long

    @Test
    public void codigoInstaladoAcimaDoLimiteDoIntNaoEsmagadoParaCabirNoManifesto() {
        ManifestoEco m = manifesto(Integer.MAX_VALUE, NOME_NOVO, 1, null);
        assertFalse("se o codigo instalado virasse int daria negativo e a faixa mentiria",
                m.eMaisNovaQue(instaladaLonga((long) Integer.MAX_VALUE + 1L)));
        assertTrue("um a menos, e o anuncio ainda e o mais novo",
                m.eMaisNovaQue(instaladaLonga((long) Integer.MAX_VALUE - 1L)));
    }

    @Test
    public void comparacaoEstritaRespondeSemRedeESemAparelho() {
        ManifestoEco m = manifesto(CODE_NOVO, NOME_NOVO, CODE_LOCAL, null);
        assertTrue("remoto maior avanca na avaliacao", m.eMaisNovaQue(instalada(CODE_LOCAL)));
        assertFalse("remoto igual nao", m.eMaisNovaQue(instalada(CODE_NOVO)));
        assertFalse("remoto menor nunca", m.eMaisNovaQue(instalada(CODE_NOVO + 1)));
        assertTrue("a leitura ficou abaixo do minimo assinado",
                m.estaAbaixoDoMinimo(instalada(CODE_LOCAL - 1)));
        assertFalse("com a leitura em dia, nenhum alarme", m.estaAbaixoDoMinimo(instalada(CODE_NOVO)));
    }

    @Test
    public void asPortasDeLeituraDoResultadoNaoInventamNadaComOManifestoAusente() {
        ResultadoDaConferencia semAnuncio = viva(ResultadoDaConferencia.Estado.CANAL_NAO_PUBLICADO,
                ResultadoDaConferencia.Assinatura.CONFERIDA, null, false, "o canal ainda nao publicou");
        assertFalse("sem manifesto nao ha o que comparar",
                semAnuncio.anuncioMaisNovoQue(instalada(CODE_LOCAL)));
        assertFalse("e nao ha minimo que alarme",
                semAnuncio.exigeAtualizacaoAcimaDoMinimo(instalada(CODE_LOCAL)));
    }

    // ------------------------------------------------------------------ helpers

    /**
     * A leitura do aparelho como o API 28+ entrega: um {@code longVersionCode} de
     * 64 bits e o nome do pacote. O {@code codigoCurto} fica em zero porque o
     * caminho dele nao e lido quando o longo existe.
     */
    private static VersaoDoApp instaladaLonga(long codigo) {
        return VersaoDoApp.de(new VersaoDoApp.Bruto(0, codigo, NOME_LOCAL));
    }

    /** A leitura como o aparelho anterior ao API 28 entrega: so o codigo de 32 bits. */
    private static VersaoDoApp instalada(int codigo) {
        return VersaoDoApp.de(new VersaoDoApp.Bruto(codigo, VersaoDoApp.SEM_CODIGO_LONGO, NOME_LOCAL));
    }

    /** O resultado como o {@code ClienteDeCanal} o monta: construtor do pacote, tempo fixo. */
    private static ResultadoDaConferencia viva(ResultadoDaConferencia.Estado estado,
            ResultadoDaConferencia.Assinatura assinatura, ManifestoEco manifesto, boolean cache,
            String motivo) {
        return new ResultadoDaConferencia(estado, assinatura, manifesto, cache, motivo, 42L);
    }

    private static ManifestoEco manifesto(int versionCode, String versionName, int minVersionCode,
            String notas) {
        return manifestoDe(FichaDaLoja.urlOficial(versionName), versionCode, versionName,
                minVersionCode, notas, SHA_A, 8L * 1024L * 1024L);
    }

    private static ManifestoEco manifestoComUrl(int versionCode, String versionName, String url,
            String sha256) {
        return manifestoDe(url, versionCode, versionName, 1, null, sha256, 8L * 1024L * 1024L);
    }

    private static ManifestoEco manifestoDe(String url, int versionCode, String versionName,
            int minVersionCode, String notas, String sha256, long sizeBytes) {
        return ManifestoEco.dePayloadAssinado(payload(url, versionCode, versionName, minVersionCode,
                notas, sha256, sizeBytes));
    }

    /** O payload do schema de docs/01 secao 2, em bytes crus, como o gateway assina. */
    private static byte[] payload(String url, int versionCode, String versionName, int minVersionCode,
            String notas, String sha256, long sizeBytes) {
        StringBuilder sb = new StringBuilder(512);
        sb.append('{');
        sb.append("\"appId\":\"eco\",");
        sb.append("\"channel\":\"stable\",");
        sb.append("\"versionCode\":").append(versionCode).append(',');
        sb.append("\"versionName\":\"").append(versionName).append("\",");
        sb.append("\"apkUrl\":\"").append(url).append("\",");
        sb.append("\"sha256\":\"").append(sha256).append("\",");
        sb.append("\"sizeBytes\":").append(sizeBytes).append(',');
        sb.append("\"publishedAt\":\"").append(PUBLICADO_EM).append("\",");
        sb.append("\"minVersionCode\":").append(minVersionCode);
        if (notas != null) {
            sb.append(",\"releaseNotes\":\"").append(notas).append('"');
        }
        sb.append('}');
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** A novidade padrao das assercoes: anuncio assinado mais novo, lido agora, com notas ausentes. */
    private static AvisoDeNovidade avisoDeNovidade() {
        return new AvisoDeNovidade(viva(ResultadoDaConferencia.Estado.NOVIDADE,
                ResultadoDaConferencia.Assinatura.CONFERIDA,
                manifesto(CODE_NOVO, NOME_NOVO, 1, null), false,
                "anuncio assinado lido do gateway"), CODE_LOCAL);
    }

    private static AvisoDeNovidade avisoComNotas(String notas) {
        return new AvisoDeNovidade(viva(ResultadoDaConferencia.Estado.NOVIDADE,
                ResultadoDaConferencia.Assinatura.CONFERIDA,
                manifesto(CODE_NOVO, NOME_NOVO, 1, notas), false, ""), CODE_LOCAL);
    }

    /** A prova de conferencia como a {@code ConferenciaDePacote} a entrega: construtor do pacote. */
    private static PacoteValidado pacote(String sha256, long tamanho, String versao) {
        return new PacoteValidado(new File("caracore-eco-" + versao + ".apk"), sha256, tamanho, versao);
    }
}
