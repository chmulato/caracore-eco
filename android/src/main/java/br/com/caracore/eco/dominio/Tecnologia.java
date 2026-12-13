// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * De onde veio a leitura. Determina o rigor da histerese: leitura manual do
 * operador dispensa janela de confirmacao, leitura Wi-Fi nunca abre sessao
 * sozinha.
 */
public enum Tecnologia {
    /** Beacon/tag BLE lida pelo receptor local. Fonte primaria. */
    BLE,
    /** Contagem de estacoes da rede local. Só corrobora inventario. */
    WIFI,
    /** Toque do operador na tela. Autoridade maxima, sempre vale. */
    MANUAL
}
