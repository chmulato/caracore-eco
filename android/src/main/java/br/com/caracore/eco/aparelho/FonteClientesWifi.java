// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import java.io.IOException;
import java.util.List;

import br.com.caracore.eco.dominio.RelatorioCobertura;

/**
 * Contrato opcional para um controlador/roteador autorizado. A implementacao
 * devolve apenas contagens agregadas e pode estar ausente sem impedir a operacao.
 */
public interface FonteClientesWifi {

    List<RelatorioCobertura.AmostraWifi> consultarAmostras(long inicio, long fim) throws IOException;
}
