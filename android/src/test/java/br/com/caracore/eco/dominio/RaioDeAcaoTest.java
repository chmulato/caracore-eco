// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Cartilha do raio de acao inicial (Onda H).
 *
 * O que ela segura: o metro so existe quando alguem que conhece o chao declara, e a zona que
 * declara e a mesma que empresta a faixa calibrada em dBm; sem declaracao a tela diz "nao
 * declarado" em vez de escolher um numero por conta; a conversao direta de sinal em distancia e
 * recusada por nome, porque as duas constantes que ela precisaria (potencia do radio e indice
 * de perdas) nao estao medidas em lugar nenhum deste repo; e tudo que nao e "dentro" vira
 * estado incerto, que e a outra metade do pedido do dono em 28/11/2026.
 *
 * Os limiares desta cartilha sao os de {@link ZonaConfig#padraoRecinto(String, String)} medidos no
 * codigo: entrada -68, saida -84, chao -95. O exemplo de 8 m e a mesa compartilhada citada na
 * mensagem do dono, nao uma medida da casa.
 */
public class RaioDeAcaoTest {

    private static ZonaConfig salao() {
        return ZonaConfig.padraoRecinto("SALAO", "Salao");
    }

    private static RaioDeAcao oitoMetros() {
        return RaioDeAcao.declarado(salao(), 8);
    }

    // ------------------------------------------------------------------ A

    @Test
    public void oMetroDeclaradoVemComAFaixaCalibradaDaPropriaZona() {
        RaioDeAcao raio = oitoMetros();

        assertEquals(8, raio.metros());
        assertEquals(RaioDeAcao.Origem.DECLARADO_PELO_OPERADOR, raio.origem());
        assertEquals("SALAO", raio.codigoZona());
        assertTrue("a legenda tem que trazer os limiares: " + raio.paraConsole(),
                raio.paraConsole().contains("raio inicial: 8 m") && raio.paraConsole().contains("-68 dBm")
                        && raio.paraConsole().contains("-84 dBm"));
    }

    @Test
    public void osLimiaresCitadosNaCartilhaSaoOsDoCodigoEINaoOsDeTexto() {
        ZonaConfig z = salao();

        assertEquals(-68, z.rssiEntrada());
        assertEquals(-84, z.rssiSaida());
        assertEquals(-95, z.rssiPiso());
    }

    // ------------------------------------------------------------------ B

    @Test
    public void semDeclaracaoONumeroNaoExisteEaNaoViraZeroOuChute() {
        RaioDeAcao raio = RaioDeAcao.naoDeclarado(salao());

        assertEquals(RaioDeAcao.SEM_METROS, raio.metros());
        assertFalse(raio.temNumero());
        assertEquals(RaioDeAcao.Origem.NAO_DECLARADO, raio.origem());
        assertTrue("veio: " + raio.paraConsole(), raio.paraConsole().contains("raio inicial: nao declarado"));
        assertTrue(raio.motivo().contains("nenhuma coluna de distancia no esquema"));
    }

    @Test
    public void amostraForteEmZonaSemRaioNaoPodeDizerDentroDoRaio() {
        RaioDeAcao raio = RaioDeAcao.naoDeclarado(salao());

        assertEquals(RaioDeAcao.Compatibilidade.RAIO_NAO_DECLARADO,
                raio.compatibilidadeDeRssi(-60));
        assertEquals(RaioDeAcao.Compatibilidade.RAIO_NAO_DECLARADO,
                raio.compatibilidadeDe(ClasseSinal.DENTRO));
    }

    // ------------------------------------------------------------------ C

    @Test
    public void asQuatroClassesDeSinalViramQuatroCompatibilidadesDiferentes() {
        RaioDeAcao raio = oitoMetros();

        assertEquals(RaioDeAcao.Compatibilidade.DENTRO_DO_RAIO, raio.compatibilidadeDeRssi(-60));
        assertEquals(RaioDeAcao.Compatibilidade.AMBIGUA, raio.compatibilidadeDeRssi(-75));
        assertEquals(RaioDeAcao.Compatibilidade.ALEM_DO_RAIO, raio.compatibilidadeDeRssi(-90));
        assertEquals(RaioDeAcao.Compatibilidade.RADIO_SEM_RESPOSTA, raio.compatibilidadeDeRssi(-120));
    }

    @Test
    public void osTresPontosDaFronteiraDecidemComoNoCodigoDaZona() {
        RaioDeAcao raio = oitoMetros();

        assertEquals(RaioDeAcao.Compatibilidade.DENTRO_DO_RAIO, raio.compatibilidadeDeRssi(-68));
        assertEquals(RaioDeAcao.Compatibilidade.AMBIGUA, raio.compatibilidadeDeRssi(-84));
        assertEquals(RaioDeAcao.Compatibilidade.ALEM_DO_RAIO, raio.compatibilidadeDeRssi(-85));
        assertEquals(RaioDeAcao.Compatibilidade.RADIO_SEM_RESPOSTA, raio.compatibilidadeDeRssi(-96));
    }

    @Test
    public void chaoDeRadioNaoContaComoAusencia() {
        assertEquals(RaioDeAcao.Compatibilidade.RADIO_SEM_RESPOSTA,
                oitoMetros().compatibilidadeDe(ClasseSinal.RUIDO));
        assertFalse("o chao nao pode virar ALEM_DO_RAIO",
                oitoMetros().compatibilidadeDe(ClasseSinal.RUIDO) == RaioDeAcao.Compatibilidade.ALEM_DO_RAIO);
    }

    @Test
    public void classeNulaEAmbiguaENaoDentro() {
        assertEquals(RaioDeAcao.Compatibilidade.AMBIGUA, oitoMetros().compatibilidadeDe(null));
    }

    // ------------------------------------------------------------------ D

    @Test
    public void tudoQueNaoEDentroExigeEstadoIncerto() {
        for (RaioDeAcao.Compatibilidade c : RaioDeAcao.Compatibilidade.values()) {
            assertEquals("compatibilidade " + c, c != RaioDeAcao.Compatibilidade.DENTRO_DO_RAIO,
                    RaioDeAcao.exigeEstadoIncerto(c));
        }
    }

    @Test
    public void aPalavraDeLojaNuncaEONomeDaConstante() {
        for (RaioDeAcao.Compatibilidade c : RaioDeAcao.Compatibilidade.values()) {
            String palavras = RaioDeAcao.palavrasDeCompatibilidade(c);
            assertTrue("veio: " + palavras, palavras.length() > 0 && !palavras.contains("_"));
            assertFalse(palavras.equals(c.name()));
        }
    }

    // ------------------------------------------------------------------ E

    @Test
    public void metroInvalidoRecusadoNaConstrucaoENaoNaTela() {
        try {
            RaioDeAcao.declarado(salao(), 0);
            throw new AssertionError("metros zero deveriam ser recusados na porta de entrada");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("use naoDeclarado"));
        }
        try {
            RaioDeAcao.declarado(salao(), -3);
            throw new AssertionError("metros negativos deveriam ser recusados");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("> 0"));
        }
    }

    @Test
    public void aTravaDeEntradaTemNomeEONumeroNaRecusa() {
        try {
            RaioDeAcao.declarado(salao(), RaioDeAcao.METROS_MAXIMOS + 1);
            throw new AssertionError("acima da trava deveriam ser recusados");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("trava de entrada"));
            assertTrue(esperado.getMessage().contains(String.valueOf(RaioDeAcao.METROS_MAXIMOS)));
        }
        assertEquals(RaioDeAcao.METROS_MAXIMOS, RaioDeAcao.declarado(salao(), RaioDeAcao.METROS_MAXIMOS).metros());
        assertEquals(1, RaioDeAcao.declarado(salao(), 1).metros());
    }

    @Test
    public void raioSemZonaNaoExistePorqueAFaixaDaSentidoAOMetro() {
        try {
            RaioDeAcao.declarado(null, 8);
            throw new AssertionError("raio sem zona deveria ser recusado");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("faixa calibrada"));
        }
        try {
            RaioDeAcao.naoDeclarado(null);
            throw new AssertionError("nao declarar sobre zona nula tambem deveria ser recusado");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("faixa calibrada"));
        }
    }

    // ------------------------------------------------------------------ F

    @Test
    public void pedirMetrosAPartirDeSinalDevolveRecusaComNomeEComOMotivo() {
        RaioDeAcao raio = RaioDeAcao.conversaoRecusada(salao());

        assertEquals(RaioDeAcao.Origem.CONVERSAO_RECUSADA, raio.origem());
        assertEquals(RaioDeAcao.SEM_METROS, raio.metros());
        assertTrue("veio: " + raio.motivo(), raio.motivo().contains("propagacao"));
        assertTrue("a tela tem que dizer que nao informou: " + raio.paraConsole(),
                raio.paraConsole().contains("raio inicial: nao informado"));
        assertEquals(RaioDeAcao.Compatibilidade.RAIO_NAO_DECLARADO, raio.compatibilidadeDeRssi(-60));
    }

    @Test
    public void zonaDePontoEZonaDeAreaRecebemRaioDoMesmoJeito() {
        ZonaConfig ponto = ZonaConfig.padraoPonto("BUFFET", "Buffet");

        assertEquals(3, RaioDeAcao.declarado(ponto, 3).metros());
        assertTrue(RaioDeAcao.declarado(ponto, 3).paraConsole().contains("-70 dBm"));
        assertEquals(RaioDeAcao.Compatibilidade.DENTRO_DO_RAIO,
                RaioDeAcao.declarado(ponto, 3).compatibilidadeDeRssi(-65));
    }

    // ------------------------------------------------------------------ G

    @Test
    public void nenhumaOrigemEscreveFraseVaziaOuNull() {
        RaioDeAcao[] todos = new RaioDeAcao[] { oitoMetros(), RaioDeAcao.naoDeclarado(salao()),
                RaioDeAcao.conversaoRecusada(salao()) };
        for (RaioDeAcao raio : todos) {
            assertTrue("console de " + raio.origem(), raio.paraConsole() != null
                    && !raio.paraConsole().trim().isEmpty());
            assertFalse("vazou null em " + raio.origem(), raio.paraConsole().contains("null"));
            assertTrue("motivo de " + raio.origem(), raio.motivo() != null && !raio.motivo().trim().isEmpty());
        }
    }

    @Test
    public void asDuasConferenciasDoMesmoRaioDevolvemAMesmaPalavra() {
        RaioDeAcao primeira = oitoMetros();
        RaioDeAcao segunda = oitoMetros();

        assertEquals(primeira.metros(), segunda.metros());
        assertEquals(primeira.paraConsole(), segunda.paraConsole());
        assertEquals(primeira.compatibilidadeDeRssi(-75), segunda.compatibilidadeDeRssi(-75));
    }

    @Test
    public void nenhumaFraseDeTelaCarregaContagemDeEsquema() {
        for (RaioDeAcao raio : new RaioDeAcao[] { oitoMetros(), RaioDeAcao.naoDeclarado(salao()),
                RaioDeAcao.conversaoRecusada(salao()) }) {
            String tudo = raio.paraConsole() + " | " + raio.motivo();
            assertFalse("contagem de tabelas nao e frase de tela: " + tudo, tudo.contains("tabelas"));
            assertFalse("contagem de colunas envelhece na primeira migracao: " + tudo,
                    tudo.contains("colunas"));
        }
    }
}
