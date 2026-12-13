// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;

/** Estado do radio e da conexao Wi-Fi deste aparelho; nao representa clientes do roteador. */
public final class EstadoWifiLocal {

    public final boolean radioLigado;
    public final boolean conectado;

    private EstadoWifiLocal(boolean radioLigado, boolean conectado) {
        this.radioLigado = radioLigado;
        this.conectado = conectado;
    }

    public static EstadoWifiLocal consultar(Context contexto) {
        Context aplicativo = contexto.getApplicationContext();
        WifiManager wifi = (WifiManager) aplicativo.getSystemService(Context.WIFI_SERVICE);
        ConnectivityManager conectividade = (ConnectivityManager)
                aplicativo.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (wifi == null || conectividade == null) {
            throw new IllegalStateException("servicos de Wi-Fi do Android indisponiveis");
        }
        Network rede = conectividade.getActiveNetwork();
        NetworkCapabilities capacidades = rede == null ? null : conectividade.getNetworkCapabilities(rede);
        boolean conectado = capacidades != null
                && capacidades.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        return new EstadoWifiLocal(wifi.isWifiEnabled(), conectado);
    }
}
