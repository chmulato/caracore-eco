// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class CatalogoTagsTest {

    @Test
    public void cadastrarItemFisicoNaoExigeNomeDePessoa() {
        CatalogoTags catalogo = new CatalogoTags();

        catalogo.registrar("TAG-MESA-12", UnidadeSessao.MESA, "12", null);

        CatalogoTags.Registro registro = catalogo.buscarAtiva("TAG-MESA-12");
        assertNotNull(registro);
        assertEquals(UnidadeSessao.MESA, registro.unidade);
        assertEquals("12", registro.codigoObjeto);
        assertNull(registro.rotulo);
    }
}
