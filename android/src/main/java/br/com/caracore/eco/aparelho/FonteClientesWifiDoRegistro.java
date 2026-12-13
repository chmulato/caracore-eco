// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import br.com.caracore.eco.dominio.AmostrasDeSessoes;
import br.com.caracore.eco.dominio.RelatorioCobertura;
import br.com.caracore.eco.dominio.SessaoCobertura;

/**
 * Fonte Wi-Fi de verdade dentro do proprio aparelho: em vez de depender de uma API
 * externa, ela agrega as sessoes que a varredura autorizada ja registrou no banco
 * local. Assim o relatorio mostra contagem e permanencia reais quando existe registro,
 * e zero quando nao existe, sem inventar leitura.
 *
 * E o caminho de reserva da rede local, nao mais o unico: a medida que a propria
 * escuta grava em {@code inventario_amostra} tem preferencia no relatorio
 * ({@link OperacaoLocal#relatorioWifi}). Esta fonte continua existindo porque e ela
 * que le o registro por sessao quando o periodo ainda nao tem medida gravada, e porque
 * e a porta de entrada da API autorizada do roteador, que o aparelho nao tem.
 *
 * O recorte obedece o marco de zeramento da propria fonte: sessao anterior ao marco
 * nao volta a contar so porque o periodo do relatorio e mais largo. O marco pedido e
 * sempre o da rede, nunca o do Bluetooth -- zerar a contagem de uma nao recorta a outra.
 */
public final class FonteClientesWifiDoRegistro implements FonteClientesWifi {

    private static final String FONTE = RelatorioCobertura.Fonte.WIFI.name();

    /** Leitura do registro de sessoes; no aparelho quem implementa e o banco de cobertura. */
    public interface Registro {

        List<SessaoCobertura> consultar(String fonte, long inicio, long fim);

        long inicioContagem(String fonte);
    }

    private final Registro registro;

    public FonteClientesWifiDoRegistro(Registro registro) {
        if (registro == null) {
            throw new IllegalArgumentException("registro de sessoes obrigatorio");
        }
        this.registro = registro;
    }

    @Override
    public List<RelatorioCobertura.AmostraWifi> consultarAmostras(long inicio, long fim)
            throws IOException {
        long corte = Math.max(inicio, registro.inicioContagem(FONTE));
        if (corte >= fim) {
            return new ArrayList<RelatorioCobertura.AmostraWifi>();
        }
        return AmostrasDeSessoes.deSessoes(registro.consultar(FONTE, corte, fim));
    }
}
