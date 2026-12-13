// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.MulticastSocket;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Escuta passiva do mDNS do segmento Wi-Fi onde o aparelho da loja esta plugado.
 *
 * O que este arquivo faz: abre um receptor UDP no grupo 224.0.0.251 na porta 5353,
 * fica acordado pela janela pedida e anota de quem sao os pacotes que ja estariam no
 * ar de qualquer jeito. Um anuncio de impressora, de Chromecast, de TV ou de celular
 * e o proprio aparelho dizendo "estou aqui" para a rede dele.
 *
 * O que este arquivo deliberadamente nao faz:
 *
 * - nao pede varredura (`startScan`): por isso nao gasta o orcamento de scan que
 *   {@code ScanThrottleGuard} controla, e nao recebe resultado velho carimbado como novo;
 * - nao lista ponto de acesso: `getScanResults()` fica fora, porque a regra da casa
 *   (docs/03) nao permite contar ponto de acesso como cliente;
 * - nao bate porta nem faz ping de varredura: nada aqui decide sondar endereco alheio;
 * - nao tenta a lista de clientes do Android: medido no `android.jar` das API 35 e 36
 *   usadas por este build, `WifiManager` nao tem metodo publico de clientes conectados,
 *   e `TetheringManager` nao esta na lista de classes publicas. Pedir isso seria codigo
 *   que so existe num aparelho rooteado.
 *
 * O alcance da escuta e o alcance do proprio segmento: um roteador com isolamento de
 * clientes, ou um aparelho que nao anuncia nada, ficam fora. Por isso o resultado
 * honesto e "o que a escuta ouviu", e a loja que precisa do total do roteador injeta a
 * API autorizada do equipamento por {@code OperacaoLocal#configurarFonteClientesWifi}.
 *
 * A trava de multicast e opcional por desenho: sem ela a escuta continua valida com a
 * tela na frente, e o Android so esta avisando que nao vai segurar o radio acordado.
 */
public final class EscutaAnunciosMulticast implements EscutaDeAnuncios {

    /** Grupo mDNS reservado ao segmento local (faixa 224.0.0.x): roteador nao encaminha. */
    static final String GRUPO_MDNS = "224.0.0.251";

    /** Porta do mDNS; e a porta de destino dos anuncios, entao o receptor precisa estar nela. */
    static final int PORTA_MDNS = 5353;

    /** So o cabecalho importa para saber quem falou: o corpo do pacote nunca e guardado. */
    private static final int TAMANHO_DO_PACOTE = 512;

    private static final String TRAVA = "eco-rede";

    private final Context contexto;

    public EscutaAnunciosMulticast(Context contexto) {
        if (contexto == null) {
            throw new IllegalArgumentException("o contexto da escuta multicast nao pode ser nulo");
        }
        this.contexto = contexto.getApplicationContext();
    }

    @Override
    public List<String> anunciar(long janelaMs) throws IOException {
        if (janelaMs <= 0L) {
            throw new IllegalArgumentException("a janela de escuta deve ser positiva");
        }
        EstadoWifiLocal estado;
        try {
            estado = EstadoWifiLocal.consultar(contexto);
        } catch (IllegalStateException semServico) {
            throw new Indisponivel(EscutaDeAnuncios.Motivo.FALHA_DE_REDE);
        }
        if (!estado.radioLigado) {
            throw new Indisponivel(EscutaDeAnuncios.Motivo.RADIO_DESLIGADO);
        }
        if (!estado.conectado) {
            throw new Indisponivel(EscutaDeAnuncios.Motivo.SEM_CONEXAO_WIFI);
        }
        WifiManager.MulticastLock trava = adquirirTrava();
        MulticastSocket soquete = null;
        InetAddress grupo = null;
        try {
            soquete = new MulticastSocket(PORTA_MDNS);
            grupo = InetAddress.getByName(GRUPO_MDNS);
            NetworkInterface placa = interfaceDoWifi();
            if (placa != null) {
                soquete.setNetworkInterface(placa);
            }
            soquete.joinGroup(grupo);
            soquete.setSoTimeout((int) Math.min(janelaMs, Integer.MAX_VALUE - 1L));
            long prazo = System.currentTimeMillis() + janelaMs;
            Set<String> vistos = new LinkedHashSet<String>();
            byte[] corpo = new byte[TAMANHO_DO_PACOTE];
            while (System.currentTimeMillis() < prazo) {
                DatagramPacket pacote = new DatagramPacket(corpo, corpo.length);
                try {
                    soquete.receive(pacote);
                } catch (SocketTimeoutException janelaFechada) {
                    break;
                }
                InetAddress origem = pacote.getAddress();
                if (origem != null && origem.getHostAddress() != null) {
                    vistos.add(origem.getHostAddress());
                }
            }
            return new ArrayList<String>(vistos);
        } catch (SecurityException recusa) {
            throw new Indisponivel(EscutaDeAnuncios.Motivo.RECUSADA_PELO_SISTEMA);
        } finally {
            // Soltar um nao pode depender do outro. Se fechar o receptor falhar, a
            // trava do multicast ainda precisa sair: sem ela o radio fica acordado
            // depois da janela, que e justamente o custo que a trava aceita pagar.
            try {
                fechar(soquete, grupo);
            } finally {
                liberar(trava);
            }
        }
    }

    /** A placa Wi-Fi, quando a plataforma a revela; null deixa o soquete no padrao do sistema. */
    private NetworkInterface interfaceDoWifi() {
        try {
            ConnectivityManager conectividade = (ConnectivityManager)
                    contexto.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (conectividade == null) {
                return null;
            }
            Network rede = conectividade.getActiveNetwork();
            NetworkCapabilities capacidades = rede == null ? null : conectividade.getNetworkCapabilities(rede);
            if (rede == null || capacidades == null
                    || !capacidades.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                return null;
            }
            String nome = conectividade.getLinkProperties(rede) == null
                    ? null : conectividade.getLinkProperties(rede).getInterfaceName();
            return nome == null ? null : NetworkInterface.getByName(nome);
        } catch (SecurityException recusa) {
            return null;
        } catch (SocketException placaInacessivel) {
            // A plataforma nao revela a interface por tras do nome: o soquete segue no padrao
            // do sistema, que e o proprio segmento local onde a escuta acontece.
            return null;
        }
    }

    private WifiManager.MulticastLock adquirirTrava() {
        try {
            WifiManager wifi = (WifiManager) contexto.getSystemService(Context.WIFI_SERVICE);
            if (wifi == null) {
                return null;
            }
            WifiManager.MulticastLock trava = wifi.createMulticastLock(TRAVA);
            if (trava != null) {
                trava.acquire();
            }
            return trava;
        } catch (SecurityException recusa) {
            return null;
        }
    }

    private static void liberar(WifiManager.MulticastLock trava) {
        if (trava != null && trava.isHeld()) {
            trava.release();
        }
    }

    /** Sair do grupo e fechar o receptor: janela encerrada sem deixar porta nem trava abertas. */
    private static void fechar(MulticastSocket soquete, InetAddress grupo) {
        if (soquete == null) {
            return;
        }
        try {
            if (grupo != null) {
                soquete.leaveGroup(grupo);
            }
        } catch (IOException saidaSemEfeito) {
            // O close abaixo ja derruba o receptor; nao ha o que corrigir na saida do grupo.
        }
        soquete.close();
    }
}
