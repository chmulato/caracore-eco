// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.view.View;
import android.widget.TextView;

import br.com.caracore.eco.dominio.AlavancaDeAvaliacao;
import br.com.caracore.eco.dominio.LinhaDeCobertura;
import br.com.caracore.eco.dominio.RaioDeAcao;

/**
 * Traducao das alavancas, do raio e da linha de cobertura para os widgets do console.
 *
 * Nada aqui decide, do mesmo jeito que {@link FaixaDeAviso} nao decide: a escada de autoridade
 * mora em {@link AlavancaDeAvaliacao}, a recusa de converter dBm em metro mora em
 * {@link RaioDeAcao} e as sete saidas da linha moram em {@link LinhaDeCobertura}, todas
 * provadas na cartilha JUnit sem aparelho. Este arquivo existe para que a decisao chegue
 * inteira ao Android, e compila contra o `android.jar` sem AndroidX -- por isso e conferido no
 * passo [2/3] de {@code ferramentas\validar-canal-atualizacao.bat} e nunca executado na bancada:
 * as classes do `android.jar` de plataforma sao stubs que lanecam em tempo de execucao.
 *
 * O contrato com quem escreve o layout (a onda do Gradle):
 *
 * - quatro widgets na tela que ja existe: um {@code TextView} de linha do item, um
 *   {@code TextView} de raio, e dois {@code View} de alavanca (Wi-Fi e Bluetooth). O toque do
 *   operador e um terceiro texto, nao um terceiro botao: {@link AlavancaDeAvaliacao} nao tem
 *   alavanca fisica para o manual;
 * - {@link #aplicar} so escreve texto e visibilidade. Ele nao liga nem desliga nada: o estado
 *   novo chega por {@link AoAlternar}, decidido fora daqui;
 * - sem alavanca ligada, os dois textos de estado continuam visiveis com a frase
 *   "desligada (...)": uma alavanca que so existe quando esta ligada nao e um controle
 *   explicito, e o pedido do dono em 28/11/2026 foi justamente o contrario;
 * - o raio aparece **por item**, junto da linha, porque a unidade do fundo e a unidade da porta nao
 *   tem o mesmo alcance, e o console nao pode mostrar um numero unico para o recinto inteiro.
 *
 * Alternativa nao adotada, registrada: um {@code SwitchMaterial} por alavanca. Ela continuaria
 * mais bonita e traz a animacao de graca, mas puxa AndroidX -- que nenhuma classe desta casa
 * usa hoje -- e o estado visual de um Switch nao carrega o motivo ("semente do esquema diz 0"),
 * que e a parte que o lojista precisa ler antes de confiar no desenho. Fica para a onda do
 * Gradle, com o motivo escrito embaixo.
 */
public final class CartaoDeCobertura {

    /** Quem recebe o estado novo depois de um toque na alavanca. */
    public interface AoAlternar {
        void alavancaAlternada(AlavancaDeAvaliacao nova, AlavancaDeAvaliacao.Alavanca alavanca);
    }

    private CartaoDeCobertura() {
    }

    /**
     * Escreve a linha do item, o raio declarado e o estado das duas alavancas. Widget ausente
     * e ignorado sem excecao, porque o console pode estar montado com tres ou com cinco views.
     */
    public static void aplicar(TextView linhaDoItem, TextView textoDoRaio, TextView estadoWifi,
            TextView estadoBluetooth, LinhaDeCobertura linha, AlavancaDeAvaliacao alavancas, RaioDeAcao raio) {
        if (linhaDoItem != null && linha != null) {
            linhaDoItem.setVisibility(View.VISIBLE);
            linhaDoItem.setText(linha.texto());
        }
        if (textoDoRaio != null && raio != null) {
            textoDoRaio.setVisibility(View.VISIBLE);
            textoDoRaio.setText(raio.paraConsole());
        }
        if (estadoWifi != null && alavancas != null) {
            estadoWifi.setVisibility(View.VISIBLE);
            estadoWifi.setText(alavancas.textoParaOConsole(AlavancaDeAvaliacao.Alavanca.WIFI_DO_LOCAL));
        }
        if (estadoBluetooth != null && alavancas != null) {
            estadoBluetooth.setVisibility(View.VISIBLE);
            estadoBluetooth.setText(alavancas.textoParaOConsole(AlavancaDeAvaliacao.Alavanca.BLUETOOTH_DA_ZONA));
        }
    }

    /**
     * Liga o toque de uma alavanca ao dono do estado. O widget entrega apenas **qual** alavanca
     * foi tocada; o estado novo e montado por quem atende o callback, com
     * {@link AlavancaDeAvaliacao#comAlavanca}. Nao ha leitura de valor aqui de proposito: um
     * controle que guarda estado em view e o tipo de linha que se descola do disco na primeira
     * rotacao de tela.
     */
    public static void aoTocarEm(View botao, final AlavancaDeAvaliacao.Alavanca alavanca,
            final AlavancaDeAvaliacao atual, final AoAlternar ouvinte) {
        if (botao == null || alavanca == null || atual == null || ouvinte == null) {
            return;
        }
        botao.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                boolean ligada = atual.estado(alavanca) == AlavancaDeAvaliacao.Estado.LIGADA;
                ouvinte.alavancaAlternada(atual.comAlavanca(alavanca, !ligada), alavanca);
            }
        });
    }

    /**
     * Texto unico do cartao, para quem tem so um {@code TextView} na tela ou para o leitor de
     * tela. Ordem fixa: o item, o raio, as alavancas -- o lojista le primeiro o que a unidade
     * significa e so depois o porque tecnico.
     */
    public static String textoDoCartao(LinhaDeCobertura linha, RaioDeAcao raio, AlavancaDeAvaliacao alavancas) {
        StringBuilder sb = new StringBuilder();
        if (linha != null) {
            sb.append(linha.texto());
        }
        if (raio != null) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(raio.paraConsole());
        }
        if (alavancas != null) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(alavancas.textoParaOConsole(AlavancaDeAvaliacao.Alavanca.WIFI_DO_LOCAL)).append('\n')
                    .append(alavancas.textoParaOConsole(AlavancaDeAvaliacao.Alavanca.BLUETOOTH_DA_ZONA));
        }
        return sb.toString();
    }
}
