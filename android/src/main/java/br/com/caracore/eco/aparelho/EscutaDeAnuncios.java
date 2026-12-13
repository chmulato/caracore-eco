// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import java.io.IOException;
import java.util.List;

/**
 * Escuta passiva do segmento local: quem implementa ouve os anuncios que os proprios
 * aparelhos da rede ja emitem e devolve os enderecos de origem vistos, sem pedir
 * varredura, sem escanear porta e sem listar ponto de acesso.
 *
 * Por que nao a lista de clientes do Android: medido no `android.jar` das duas API
 * usadas pelo build (35 e 36), `WifiManager` nao expoe nenhum metodo publico de
 * clientes conectados, e `TetheringManager` nem sequer esta na lista de classes
 * publicas. Restaria `getScanResults()`, que e lista de pontos de acesso - e a regra
 * da casa (docs/03) nao permite contar ponto de acesso como cliente.
 *
 * A lista vazia e um fato medido ("ninguem se anunciou nesta janela"), e nao uma
 * recusa. Quando a escuta nao aconteceu, o caminho e lancar {@link Indisponivel} com
 * o motivo: a tela precisa dizer "nao consegui ouvir", e nunca "0 aparelhos".
 */
public interface EscutaDeAnuncios {

    /** Motivos nomeados de indisponibilidade; sem eles a loja so veria zero. */
    enum Motivo {
        /** O radio Wi-Fi esta desligado no aparelho da loja. */
        RADIO_DESLIGADO,
        /** O aparelho esta ligado a outra rede que nao a Wi-Fi. */
        SEM_CONEXAO_WIFI,
        /** O sistema negou ao app a abertura do receptor multicast. */
        RECUSADA_PELO_SISTEMA,
        /** O receptor abriu e falhou no meio da janela, sem motivo nomeavel. */
        FALHA_DE_REDE,
        /**
         * A implementacao falhou de um jeito que nao e recusa nomeada: excecao de
         * plataforma ou estado inesperado do sistema. Sem este motivo o leitor
         * guardava a frase da janela boa anterior e a tela continuava dizendo
         * "ativo" em cima de um leitor morto -- falha mascarada em vez de contada.
         */
        ESCUTA_FALHOU_INESPERADA
    }

    /** A escuta nao aconteceu. O motivo vira estado exibido; nunca vira contagem. */
    final class Indisponivel extends IOException {

        private static final long serialVersionUID = 1L;

        private final Motivo motivo;

        public Indisponivel(Motivo motivo) {
            super("escuta local indisponivel: " + (motivo == null ? "SEM_MOTIVO" : motivo.name()));
            this.motivo = motivo;
        }

        public Motivo motivo() {
            return motivo;
        }
    }

    /**
     * Ouve por ate {@code janelaMs} e devolve, na ordem em que apareceram, os enderecos
     * de origem distintos. Janela nula ou negativa e recusa de programacao, nao de rede.
     */
    List<String> anunciar(long janelaMs) throws IOException;
}
