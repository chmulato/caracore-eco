// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * Quando a leitura Bluetooth deve voltar sozinha, e quando nao deve.
 *
 * O problema que motivou esta classe: "ligado" era so uma variavel do
 * processo. O Android encerra o processo com o app em segundo plano, a variavel
 * morre, e na volta a tela oferecia "Ativar leitura Bluetooth" como se o
 * lojista nunca tivesse ligado -- ou, antes desta regra, ligava de novo mesmo
 * quando o operador tinha pausado de proposito. A vontade do operador passa a
 * ficar gravada no arquivo (config), e esta classe decide, sem tocar em
 * Android, o que fazer em cada abertura:
 *
 * - fonte Wi-Fi escolhida: leitura parada; se o servico estiver de pe, para;
 * - vontade desligada: nao liga; pausa pedida pelo operador continua valendo;
 * - vontade ligada, permissoes de pe e radio do adaptador ligado: liga;
 * - vontade ligada com o radio desligado: nao liga e devolve RADIO_DESLIGADO,
 *   para que a tela nomeie o passo que falta em vez de ficar em silencio. O
 *   adaptador desligado e o mesmo fato que o estado da leitura ja consulta
 *   ({@link EstadoDaLeitura#doBluetooth}) e que o servico confere antes de
 *   coletar ({@code ServicoLeituraBluetooth.validarLeitura}). Se a politica
 *   mandasse ligar aqui, o app comecaria a leitura e a encerraria em seguida
 *   com diagnostico diferente: comando e estado responderiam "deve estar
 *   lendo" com conjuntos de fatos distintos. Quem para um servico que ja esta
 *   de pe continua sendo o proprio servico, com o nome certo do motivo.
 * - vontade ligada e permissao revogada pelo sistema: nao liga nem pede a
 *   permissao sozinha -- a tela nomeia o motivo e o botao pede, porque pedido
 *   de permissao sem toque do lojista e o jeito mais rapido de a loja odiar o
 *   app.
 */
public final class PoliticaDeLeituraBluetooth {

    /** O que a tela (ou o servico) deve fazer naquela abertura. */
    public enum Decisao {
        NADA,
        INICIAR,
        PARAR,
        AGUARDAR_PERMISSAO,
        RADIO_DESLIGADO
    }

    private PoliticaDeLeituraBluetooth() {
    }

    public static Decisao decidir(boolean fonteBluetooth, boolean desejada, boolean ativo,
            boolean permissoes, boolean radioLigado) {
        if (!fonteBluetooth || !desejada) {
            return ativo ? Decisao.PARAR : Decisao.NADA;
        }
        if (!permissoes) {
            return ativo ? Decisao.PARAR : Decisao.AGUARDAR_PERMISSAO;
        }
        // Ja esta de pe: quem encerra o que nao pode ler e o proprio servico.
        if (ativo) {
            return Decisao.NADA;
        }
        return radioLigado ? Decisao.INICIAR : Decisao.RADIO_DESLIGADO;
    }
}
