// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VersaoDoAppTest {

    private static VersaoDoApp leitura(final VersaoDoApp.Bruto bruto) {
        return VersaoDoApp.ler(new VersaoDoApp.Fonte() {
            @Override
            public VersaoDoApp.Bruto ler() {
                return bruto;
            }
        });
    }

    @Test
    public void leituraCompletaDevolveOCodigoEONomeInstalados() {
        VersaoDoApp instalada = leitura(new VersaoDoApp.Bruto(3, 3L, "1.0.2"));

        assertTrue(instalada.estaPresente());
        assertEquals(3L, instalada.codigo());
        assertEquals("1.0.2", instalada.nome());
    }

    @Test
    public void codigoLongoMandaQuandoOAparelhoOLeu() {
        // O de 32 bits ficou para tras (2), o de 64 diz a verdade (5): 5 e o instalado.
        VersaoDoApp instalada = leitura(new VersaoDoApp.Bruto(2, 5L, "1.1"));

        assertEquals(5L, instalada.codigo());
    }

    @Test
    public void semCodigoLongoValeODosTrintaEDoisBits() {
        VersaoDoApp instalada = leitura(
                new VersaoDoApp.Bruto(3, VersaoDoApp.SEM_CODIGO_LONGO, "1.0.2"));

        assertTrue(instalada.estaPresente());
        assertEquals(3L, instalada.codigo());
    }

    @Test
    public void codigoLongoNegativoNaoEContaComoNumero() {
        VersaoDoApp instalada = leitura(new VersaoDoApp.Bruto(7, -9L, "1.2"));

        assertEquals(7L, instalada.codigo());
    }

    @Test
    public void maiorInteiroDeTrintaEDoisBitsNaoEstouraNaLeitura() {
        VersaoDoApp instalada = leitura(
                new VersaoDoApp.Bruto(Integer.MAX_VALUE, VersaoDoApp.SEM_CODIGO_LONGO, "9.9"));

        assertEquals(2147483647L, instalada.codigo());
        assertTrue(instalada.codigo() > 0L);
    }

    @Test
    public void fonteQueLancaViraNadaEENaoUmaExcecaoParaATela() {
        VersaoDoApp instalada = VersaoDoApp.ler(new VersaoDoApp.Fonte() {
            @Override
            public VersaoDoApp.Bruto ler() throws Exception {
                throw new IllegalStateException("pacote proprio nao encontrado");
            }
        });

        assertSame(VersaoDoApp.NADA, instalada);
        assertFalse(instalada.estaPresente());
        assertEquals(0L, instalada.codigo());
    }

    @Test
    public void fonteQueDevolveNuloViraNada() {
        assertSame(VersaoDoApp.NADA, leitura(null));
    }

    @Test
    public void fonteAusenteViraNadaSemEstalar() {
        assertSame(VersaoDoApp.NADA, VersaoDoApp.ler(null));
    }

    @Test
    public void falhaDeExecucaoSemChecacaoTambemFicaContida() {
        VersaoDoApp instalada = VersaoDoApp.ler(new VersaoDoApp.Fonte() {
            @Override
            public VersaoDoApp.Bruto ler() {
                throw new ArithmeticException("divisao por zero");
            }
        });

        assertSame(VersaoDoApp.NADA, instalada);
    }

    @Test
    public void nomeAusenteNaoInvalidaUmCodigoValido() {
        VersaoDoApp instalada = leitura(new VersaoDoApp.Bruto(4, VersaoDoApp.SEM_CODIGO_LONGO, null));

        assertTrue(instalada.estaPresente());
        assertEquals(4L, instalada.codigo());
        assertEquals("", instalada.nome());
    }

    @Test
    public void codigoZeroOuNegativoNaoELeituraDeVersao() {
        assertSame(VersaoDoApp.NADA, leitura(new VersaoDoApp.Bruto(0, 0L, "1.0")));
        assertSame(VersaoDoApp.NADA, leitura(new VersaoDoApp.Bruto(-5, VersaoDoApp.SEM_CODIGO_LONGO, "1.0")));
    }

    @Test
    public void nadaNaoInventaNumeroNemNome() {
        assertFalse(VersaoDoApp.NADA.estaPresente());
        assertEquals(0L, VersaoDoApp.NADA.codigo());
        assertEquals("", VersaoDoApp.NADA.nome());
        assertEquals("VersaoDoApp{NADA}", VersaoDoApp.NADA.toString());
    }

    @Test
    public void textoDizONumeroEONomeSemEsconderNada() {
        assertEquals("VersaoDoApp{3/1.0.2}", leitura(new VersaoDoApp.Bruto(3, 3L, "1.0.2")).toString());
    }
}
