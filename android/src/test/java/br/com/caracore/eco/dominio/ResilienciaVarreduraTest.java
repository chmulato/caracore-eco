// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

/**
 * Cartilha da resiliencia de campo. O que estas linhas travam nao e a matematica do
 * radio, e sim a promessa de que uma configuracao salva na loja pode ser cumprida pelo
 * aparelho onde ela vai rodar.
 *
 * O risco que a casa corre aqui tem duas caras. Na primeira, o Android adia uma
 * varredura e o silencio vira saida ou perda que nao aconteceu. Na segunda, alguem
 * cadastra uma cadencia mais rapida que o orcamento da plataforma e o painel fica
 * cinza para sempre, com a loja culpando o radio da pulseira. As duas sao erros de
 * politica do sistema operacional disfarcados de defeito do produto, e as duas morrem
 * antes de salvar se estas assersoes continuarem verdes.
 *
 * Numeros de orcamento nao sao opiniao da casa: estao transcritos com as URLs na
 * documentacao tecnica (docs/02-tecnico.md, secao 4.7), lidos na documentacao oficial
 * da plataforma em 28/11/2026.
 */
public class ResilienciaVarreduraTest {

    /** Servico proprio de 128 bits, no formato que a casa aceita. */
    private static final String UUID_DA_CASA = "B4E9C3F7-1A22-4D6E-9F30-0C1A2B3C4D5E";

    // ------------------------------------------------------------------ orcamento Wi-Fi

    @Test
    public void primeiroPlanoNoAndroidModernoCabeNoOrcamentoDeQuatroPorDoisMinutos() {
        ScanThrottleGuard.Plano p = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.WIFI, 34,
                ScanThrottleGuard.Atividade.PRIMEIRO_PLANO, 30_000L, false);

        assertTrue(p.motivo, p.aprovado);
        assertEquals(4, p.varredurasPorJanela);
        assertEquals(120_000L, p.janelaMs);
        assertEquals(30_000L, p.intervaloMinimoDaPlataformaMs());
        assertEquals(30_000L, p.intervaloEfetivoMs);
        assertTrue(p.gastaOrcamento);
    }

    @Test
    public void cadenciaMaisRapidaQueQuatroPorDoisMinutosSaiCorrigidaERecusada() {
        ScanThrottleGuard.Plano p = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.WIFI, 34,
                ScanThrottleGuard.Atividade.PRIMEIRO_PLANO, 10_000L, false);

        assertFalse("10 s por varredura sao 12 por janela de 2 min, e o teto publicado e 4", p.aprovado);
        assertEquals(30_000L, p.intervaloEfetivoMs);
        assertEquals(30_000L, p.intervaloMinimoDaPlataformaMs());
        assertTrue(p.motivo, p.motivo.contains("nao cabe no orcamento"));
    }

    @Test
    public void servicoEmPrimeiroPlanoNaoCompraOrcamentoDePrimeiroPlano() {
        ScanThrottleGuard.Plano frente = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.WIFI, 34,
                ScanThrottleGuard.Atividade.PRIMEIRO_PLANO, 30_000L, false);
        ScanThrottleGuard.Plano servico = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.WIFI, 34,
                ScanThrottleGuard.Atividade.SEGUNDO_PLANO_COM_SERVICO, 30_000L, false);

        assertEquals(1_800_000L, servico.intervaloMinimoDaPlataformaMs());
        assertEquals(1_800_000L, servico.intervaloEfetivoMs);
        assertEquals(1, servico.varredurasPorJanela);
        assertEquals(1_800_000L, servico.janelaMs);
        assertFalse("com servico ligado o app ainda e segundo plano para a varredura Wi-Fi", servico.aprovado);
        assertTrue(servico.motivo, servico.motivo.contains("nao compra orcamento"));
        assertTrue("o mesmo pedido passa na tela aberta e nao passa com a tela fechada",
                frente.aprovado && !servico.aprovado);
    }

    @Test
    public void escutaPassivaNaoGastaOrcamentoMasSoExisteDoAndroid10Frente() {
        ScanThrottleGuard.Plano novo = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.WIFI, 29,
                ScanThrottleGuard.Atividade.SEGUNDO_PLANO_COM_SERVICO, 30_000L, true);
        assertTrue(novo.motivo, novo.aprovado);
        assertFalse(novo.gastaOrcamento);
        assertEquals(30_000L, novo.intervaloEfetivoMs);

        ScanThrottleGuard.Plano velho = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.WIFI, 28,
                ScanThrottleGuard.Atividade.SEGUNDO_PLANO_COM_SERVICO, 30_000L, true);
        assertFalse("antes do Android 10 a broadcast de varredura alheia nao existe", velho.aprovado);
        assertTrue(velho.motivo, velho.motivo.contains("Android 29"));
    }

    @Test
    public void apiSemNumeroPublicadoEPlanejadaSemInventarLimite() {
        ScanThrottleGuard.Plano velho = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.WIFI, 25,
                ScanThrottleGuard.Atividade.PRIMEIRO_PLANO, 5_000L, false);
        assertTrue("API antiga nao pode virar dependencia de comportamento", velho.aprovado);
        assertEquals(ScanThrottleGuard.SEM_LIMITE_PUBLICADO, velho.varredurasPorJanela);
        assertEquals(5_000L, velho.intervaloEfetivoMs);

        ScanThrottleGuard.Plano meio = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.WIFI, 27,
                ScanThrottleGuard.Atividade.PRIMEIRO_PLANO, 5_000L, false);
        assertTrue(meio.motivo, meio.aprovado);
        assertEquals(ScanThrottleGuard.SEM_LIMITE_PUBLICADO, meio.varredurasPorJanela);
        assertEquals(0L, meio.intervaloMinimoDaPlataformaMs());
    }

    @Test
    public void segundoPlanoNoAndroid80E81DaNumeroPorApp() {
        // A pagina das API 26 e 27 publica um numero so, e ele e POR APP: 1 varredura a cada
        // 30 minutos para cada app em segundo plano. Do Android 9 para frente o mesmo 1 por
        // 30 minutos vira a conta SOMADA entre todos os apps do aparelho. Sao dois
        // comportamentos com o mesmo numero, e a diferenca morava so no texto do motivo:
        // sem este caso, alguem refazendo o ramo do if poderia apagar a distincao sem que
        // nada ficasse vermelho.
        ScanThrottleGuard.Plano oitoUm = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.WIFI, 27,
                ScanThrottleGuard.Atividade.SEGUNDO_PLANO_SEM_SERVICO, 30_000L, false);
        assertEquals(1, oitoUm.varredurasPorJanela);
        assertEquals(1_800_000L, oitoUm.janelaMs);
        assertEquals("o teto desta API e 1 varredura por 30 minutos", 1_800_000L, oitoUm.intervaloEfetivoMs);
        assertTrue(oitoUm.motivo, oitoUm.motivo.contains("cada app em segundo plano"));
        assertTrue("o motivo tem de dizer que o numero e por app, nao somado",
                oitoUm.motivo.contains("estas API e por app"));
        assertFalse("30 s pedido contra 1 por 30 minutos: a plataforma corrige o ritmo", oitoUm.aprovado);
        assertTrue(oitoUm.gastaOrcamento);

        ScanThrottleGuard.Plano seis = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.WIFI, 26,
                ScanThrottleGuard.Atividade.SEGUNDO_PLANO_COM_SERVICO, 30_000L, false);
        assertEquals(1, seis.varredurasPorJanela);
        assertTrue(seis.motivo, seis.motivo.contains("estas API e por app"));
    }

    // ------------------------------------------------------------------ orcamento BLE

    @Test
    public void bleNaoPublicaNumeroESeSeguraNoPisoDaCasa() {
        ScanThrottleGuard.Plano p = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.BLE, 34,
                ScanThrottleGuard.Atividade.PRIMEIRO_PLANO, 2_000L, false);

        assertTrue(p.motivo, p.aprovado);
        assertEquals(ScanThrottleGuard.SEM_LIMITE_PUBLICADO, p.varredurasPorJanela);
        assertEquals(0L, p.intervaloMinimoDaPlataformaMs());
        assertEquals(2_000L, p.intervaloEfetivoMs);
        assertTrue(p.motivo, p.motivo.contains("nao publica numero"));
    }

    @Test
    public void recusaCadenciaAbaixoDoPisoDaCasa() {
        ScanThrottleGuard.Plano p = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.BLE, 34,
                ScanThrottleGuard.Atividade.PRIMEIRO_PLANO, 500L, false);

        assertFalse("1 s e o mesmo piso que a PoliticaSessao ja exige para o inventario", p.aprovado);
        assertTrue(p.motivo, p.motivo.contains("piso da casa"));
        assertEquals(500L, p.intervaloPedidoMs);
    }

    @Test
    public void segundoPlanoSemServicoERecusadoPorqueOEloPodeMorrer() {
        ScanThrottleGuard.Plano p = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.BLE, 34,
                ScanThrottleGuard.Atividade.SEGUNDO_PLANO_SEM_SERVICO, 30_000L, false);

        assertFalse("sem servico declarado o processo pode morrer no meio da varredura", p.aprovado);
        assertTrue(p.motivo, p.motivo.contains("PendingIntent"));
        assertTrue(p.motivo, p.motivo.contains("desaconselhado"));
    }

    @Test
    public void bandeiraDeEscutaPassivaNaoMudaNadaEmBle() {
        // planejar() promete no comentario que em BLE a bandeira de escuta passiva e
        // ignorada, porque no Bluetooth nao existe colher a varredura de outro: aquilo e
        // caminho do Wi-Fi. Promessa de comentario sem caso na cartilha e justamente o que
        // muda de mao quando alguem reaproveita o parametro nos dois ramos.
        ScanThrottleGuard.Plano comBandeira = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.BLE, 34,
                ScanThrottleGuard.Atividade.PRIMEIRO_PLANO, 30_000L, true);
        ScanThrottleGuard.Plano semBandeira = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.BLE, 34,
                ScanThrottleGuard.Atividade.PRIMEIRO_PLANO, 30_000L, false);

        assertEquals("em BLE a bandeira nao pode trocar nem o plano nem o motivo",
                semBandeira.motivo, comBandeira.motivo);
        assertEquals(30_000L, comBandeira.intervaloEfetivoMs);
        assertEquals(ScanThrottleGuard.SEM_LIMITE_PUBLICADO, comBandeira.varredurasPorJanela);
        assertEquals(0L, comBandeira.intervaloMinimoDaPlataformaMs());
        assertTrue("a bandeira nao transfere o app para o orcamento do Wi-Fi", comBandeira.gastaOrcamento);
        assertTrue(comBandeira.aprovado);
    }

    @Test
    public void planoRejeitaEntradaSemSentidoEmVezDeDevolverContaBonita() {
        try {
            ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.BLE, 0,
                    ScanThrottleGuard.Atividade.PRIMEIRO_PLANO, 30_000L, false);
            fail("apiNivel 0 nao existe e nao pode virar um plano aprovado");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage(), esperado.getMessage().contains("apiNivel"));
        }
        try {
            ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.WIFI, 34,
                    ScanThrottleGuard.Atividade.PRIMEIRO_PLANO, -1L, false);
            fail("intervalo negativo nao e cadencia, e digitacao com sinal trocado");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage(), esperado.getMessage().contains("negativo"));
        }
        // Sem radio, sem atividade, sem zona e sem plano nao ha o que conferir. Devolver
        // uma conta bonita para entrada vazia seria o pior resultado possivel: a tela de
        // limites mostraria um orcamento inventado para uma situacao que nao existe.
        try {
            ScanThrottleGuard.planejar(null, 34, ScanThrottleGuard.Atividade.PRIMEIRO_PLANO, 30_000L, false);
            fail("radio vazio: a conta depende de saber de onde vem a amostra");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage(), esperado.getMessage().contains("radio"));
        }
        try {
            ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.WIFI, 34, null, 30_000L, false);
            fail("atividade vazia: primeiro plano e segundo plano tem orcamentos diferentes");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage(), esperado.getMessage().contains("atividade"));
        }
        try {
            ScanThrottleGuard.intervaloMaximoDeChegada(null);
            fail("zona vazia: o teto de chegada e uma conta sobre as janelas daquela zona");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage(), esperado.getMessage().contains("zona"));
        }
        try {
            ScanThrottleGuard.conflitoDeJanela(ZonaConfig.padraoRecinto("SALAO", "Salao"), null);
            fail("plano vazio: sem o intervalo que o radio entrega nao ha conflito com o que conferir");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage(), esperado.getMessage().contains("plano"));
        }
    }

    // ------------------------------------------------------------------ janelas x cadencia

    @Test
    public void tetoDeChegadaDaZonaDeSalaoETresSegundos() {
        ZonaConfig salao = ZonaConfig.padraoRecinto("SALAO", "Salao");

        assertEquals(3_000L, ScanThrottleGuard.intervaloMaximoDeChegada(salao));
        assertEquals("o ponto pede 2 votos em 4 s e 1 voto na saida", 4_000L,
                ScanThrottleGuard.intervaloMaximoDeChegada(ZonaConfig.padraoPonto("BUFFET", "Buffet")));
    }

    @Test
    public void umaAmostraSoNaoTravaCadencia() {
        ZonaConfig umVoto = ZonaConfig.padraoPonto("PORTA", "Porta")
                .comJanelas(1, 1_000L, 1, 12_000L, 45_000L);

        assertEquals(Long.MAX_VALUE, ScanThrottleGuard.intervaloMaximoDeChegada(umVoto));
        ScanThrottleGuard.Plano lentissimo = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.WIFI, 34,
                ScanThrottleGuard.Atividade.SEGUNDO_PLANO_COM_SERVICO, 1L, false);
        assertNull("sem votos encadeados, a cadencia nao tem o que atrasar",
                ScanThrottleGuard.conflitoDeJanela(umVoto, lentissimo));
    }

    @Test
    public void cadenciaRealDaPlataformaConflitaComAZoneDeSalaoEmSegundoPlano() {
        ZonaConfig salao = ZonaConfig.padraoRecinto("SALAO", "Salao");
        ScanThrottleGuard.Plano fundo = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.WIFI, 34,
                ScanThrottleGuard.Atividade.SEGUNDO_PLANO_COM_SERVICO, 30_000L, false);

        String conflito = ScanThrottleGuard.conflitoDeJanela(salao, fundo);
        assertNotNull("1 varredura por 30 min nunca da 3 amostras em 6 s", conflito);
        assertTrue(conflito, conflito.contains("SALAO"));
        assertTrue(conflito, conflito.contains("cinza por falta de leitura"));
    }

    @Test
    public void zonaCompativelNaoGeraConflito() {
        ZonaConfig salao = ZonaConfig.padraoRecinto("SALAO", "Salao");
        ScanThrottleGuard.Plano ble = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.BLE, 34,
                ScanThrottleGuard.Atividade.SEGUNDO_PLANO_COM_SERVICO, 3_000L, false);

        assertNull(ScanThrottleGuard.conflitoDeJanela(salao, ble));
        assertTrue(ble.motivo, ble.aprovado);
    }

    @Test
    public void passoLentoDentroDoPisoAindaConflitaComZonaDeSalao() {
        ZonaConfig salao = ZonaConfig.padraoRecinto("SALAO", "Salao");
        ScanThrottleGuard.Plano bleLento = ScanThrottleGuard.planejar(ScanThrottleGuard.Radio.BLE, 34,
                ScanThrottleGuard.Atividade.PRIMEIRO_PLANO, 8_000L, false);

        String conflito = ScanThrottleGuard.conflitoDeJanela(salao, bleLento);
        assertNotNull("8 s entre amostras: 3 votos jamais caberiam na janela de 6 s", conflito);
        assertTrue(conflito, conflito.contains("8000"));
        assertTrue(conflito, conflito.contains("3000"));
    }

    // ------------------------------------------------------------------ filtro por credencial

    @Test
    public void filtroSoExisteComServicoProprioFormatado() {
        CatalogoTags catalogo = catalogoComDuasTagsAtivas();
        FiltroDeVarredura filtro = FiltroDeVarredura.porServicoProprio(
                "b4e9c3f7-1a22-4d6e-9f30-0c1a2b3c4d5e", catalogo);

        assertEquals(1, filtro.tamanho());
        assertEquals(UUID_DA_CASA, filtro.uuidServico());
        assertFalse(filtro.dependeDeEnderecoFisico());
        assertEquals(2, filtro.tagsProcuradas());
        assertFalse("com tag ativa, o Eco escuta", filtro.deveFicarMudo());
        assertTrue(filtro.resumo(), filtro.resumo().contains(UUID_DA_CASA));
    }

    @Test
    public void enderecoDeAparelhoNuncaEntraNoFiltro() {
        CatalogoTags catalogo = catalogoComDuasTagsAtivas();
        String[] formasDeEndereco = { "AA:BB:CC:DD:EE:FF", "aa-bb-cc-dd-ee-ff".replace('-', ':'),
                "AABBCCDDEEFF" };

        for (String bruto : formasDeEndereco) {
            try {
                FiltroDeVarredura.porServicoProprio(bruto, catalogo);
                fail("endereco de aparelho tem de ser inexpressavel no filtro: " + bruto);
            } catch (IllegalArgumentException esperado) {
                assertTrue(esperado.getMessage(), esperado.getMessage().contains("rotaciona"));
            }
        }
    }

    @Test
    public void recusaNumeroCurtoENuloEFormaTrocada() {
        CatalogoTags catalogo = catalogoComDuasTagsAtivas();

        try {
            FiltroDeVarredura.normalizarUuid("180A");
            fail("numero curto e do registro compartilhado, nao prova que a pulseira e da loja");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage(), esperado.getMessage().contains("16 bits"));
        }
        try {
            FiltroDeVarredura.normalizarUuid("00000000-0000-0000-0000-000000000000");
            fail("UUID nulo e copia com zero no lugar do servico");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage(), esperado.getMessage().contains("UUID nulo"));
        }
        try {
            FiltroDeVarredura.normalizarUuid("B4E9C3F7-1A22-4D6E-9F30-0C1A2B3C4D5F-EXTRA");
            fail("36 caracteres com travessia certa e tudo que o filtro aceita");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage(), esperado.getMessage().contains("8-4-4-4-12"));
        }
        try {
            FiltroDeVarredura.normalizarUuid("  ");
            fail("sem servico o filtro vira escuta geral");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage(), esperado.getMessage().contains("escuta geral"));
        }
    }

    @Test
    public void catalogoSemTagAtivaMandaFicarMudo() {
        CatalogoTags vazio = new CatalogoTags();
        FiltroDeVarredura filtro = FiltroDeVarredura.porServicoProprio(UUID_DA_CASA, vazio);
        assertTrue("loja sem pulseira cadastrada nao tem o que escutar", filtro.deveFicarMudo());
        assertTrue(filtro.resumo(), filtro.resumo().contains("mudo de proposito"));

        vazio.registrar(new CatalogoTags.Registro("T-9", UnidadeSessao.COMANDA, "C-9", "comanda 9", false));
        assertTrue("tag inativa nao reabre a varredura", filtro.deveFicarMudo());

        vazio.registrar("T-10", UnidadeSessao.COMANDA, "C-10", "comanda 10");
        assertFalse(filtro.deveFicarMudo());
        assertEquals(1, filtro.tagsProcuradas());
    }

    @Test
    public void filtroSemCatalogoERecusado() {
        try {
            FiltroDeVarredura.porServicoProprio(UUID_DA_CASA, null);
            fail("escuta sem catalogo e o que a casa recusou, e nao pode compilar por descuido");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage(), esperado.getMessage().contains("catalogo"));
        }
    }

    @Test
    public void criteriosDoFiltroNaoSaoEditaveisPorFora() {
        FiltroDeVarredura filtro = FiltroDeVarredura.porServicoProprio(UUID_DA_CASA,
                catalogoComDuasTagsAtivas());
        try {
            filtro.criterios().clear();
            fail("a lista de criterios e imutavel: ninguem encaixa um filtro de escuta geral depois");
        } catch (UnsupportedOperationException esperado) {
            assertEquals(1, filtro.tamanho());
        }
    }

    private static CatalogoTags catalogoComDuasTagsAtivas() {
        CatalogoTags catalogo = new CatalogoTags();
        catalogo.registrar("T-1", UnidadeSessao.MESA, "M-1", "mesa 1");
        catalogo.registrar("T-2", UnidadeSessao.COMANDA, "C-2", "comanda 2");
        return catalogo;
    }
}
