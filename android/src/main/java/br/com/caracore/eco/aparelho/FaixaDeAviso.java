// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.TextView;

import br.com.caracore.eco.atualizacao.AvisoDeNovidade;
import br.com.caracore.eco.comum.MarcaCaraCore;

/**
 * Traducao do aviso de novidade para os widgets da tela operacional.
 *
 * Nada aqui decide, do mesmo jeito que {@link IntentDeInstalacao} nao decide:
 * as tres regras (quando a faixa aparece, quando existe botao, quando o
 * endereco e aberto) vivem em {@link AvisoDeNovidade} e sao provadas na
 * cartilha JUnit sem aparelho. Este arquivo existe para que a decisao chegue
 * inteira ao Android, e compila contra o `android.jar` sem AndroidX -- por
 * isso ele e conferido no passo [2/3] de `ferramentas\validar-canal-atualizacao.bat`
 * e nao executado aqui: as classes do `android.jar` de plataforma sao stubs
 * que lanecam em tempo de execucao, e nenhuma bancada roda tela.
 *
 * O contrato com quem escreve o layout (a onda do Gradle):
 *
 * - tres IDs na tela que ja existe: um `TextView` de titulo, um `TextView` de
 *   detalhe e um `View` de botao. Nada de dialog, nada de `AlertDialog`, nada
 *   de overlay: {@link AvisoDeNovidade#eModal()} e false por construcao, e
 *   `aplicar` so mexe nos tres widgets que recebeu;
 * - quando nao ha faixa, os tres ficam `GONE`, e nao `INVISIBLE`: a linha some
 *   do layout e a leitura local ocupa o espaco de volta;
 * - o rodape da tela chama {@link #aplicarMarca} uma vez no `onCreate`, e nao
 *   depende do canal: a identificacao da casa ({@link MarcaCaraCore#assinatura()})
 *   nao pode estar atrelada a uma resposta de internet para aparecer.
 *
 * O toque no botao abre o canal oficial com `ACTION_VIEW` no endereco assinado
 * que a propria faixa carrega. Abrir no navegador do aparelho, e nao baixar
 * escondido, tem dois motivos: o lojista ve de onde esta saindo o download, e a
 * casa nao precisa de permissao de escrita em armazenamento externo -- o pacote
 * cai no caminho de download do proprio sistema, de onde {@code ConferenciaDePacote}
 * o confere antes de qualquer instalacao.
 *
 * Alternativa nao adotada, registrada: uma notificacao de `NotificationChannel`
 * com `setOnlyAlertOnce`. Ela continuaria valendo com o app fechado, o que e
 * bom, mas exigiria `POST_NOTIFICATIONS` (API 33+) e uma decisao de privacidade
 * que o Eco ainda nao tomou; a faixa na tela operacional nao pede permissao
 * nenhuma e por isso entra agora. A notificacao fica para a onda do Gradle, com
 * o cadenciamento que ja existe em {@code PlanejadorDeCanal}.
 */
public final class FaixaDeAviso {

    private FaixaDeAviso() {
    }

    /**
     * Aplica o aviso nos tres widgets da faixa. Sem novidade, sem faixa: os tres
     * viram `GONE` e a tela segue igual.
     */
    public static void aplicar(TextView titulo, TextView detalhe, View botao, AvisoDeNovidade aviso) {
        if (titulo != null) {
            titulo.setVisibility(aviso.mostraFaixa() ? View.VISIBLE : View.GONE);
            titulo.setText(aviso.titulo());
        }
        if (detalhe != null) {
            boolean temDetalhe = aviso.mostraFaixa() && aviso.detalhe().length() > 0;
            detalhe.setVisibility(temDetalhe ? View.VISIBLE : View.GONE);
            detalhe.setText(aviso.detalhe());
        }
        if (botao != null) {
            botao.setVisibility(aviso.ofereceAcao() ? View.VISIBLE : View.GONE);
            botao.setEnabled(aviso.ofereceAcao());
        }
    }

    /**
     * Liga o clique do botao no canal oficial. Se a faixa nao oferece acao, o
     * clique fica sem efeito nenhum -- e por isso a faixa tambem nao deveria
     * estar visivel, o que quem garante e o {@link #aplicar} acima.
     */
    public static void aoTocarEm(View botao, final Context contexto, final AvisoDeNovidade aviso) {
        if (botao == null) {
            return;
        }
        botao.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                abrirCanalOficial(contexto, aviso);
            }
        });
    }

    /**
     * O `Intent` que abre o canal oficial, ou `null` quando nao ha acao a
     * oferecer. O endereco e o que o anuncio assinado trouxe, copiado sem
     * remontado: a ancora loja x gateway ja foi paga em {@code FichaDaLoja}.
     */
    public static Intent intentoDoCanalOficial(AvisoDeNovidade aviso) {
        String endereco = aviso.enderecoDaAcao();
        if (endereco.length() == 0) {
            return null;
        }
        Intent abrir = new Intent(Intent.ACTION_VIEW);
        abrir.setData(Uri.parse(endereco));
        return abrir;
    }

    /**
     * Abre o canal oficial. Sem navegador instalado, o Android lanca
     * {@code ActivityNotFoundException}: a casa nao instala nada por cima, nao
     * mostra erro assustador e nao perde a leitura local.
     */
    public static boolean abrirCanalOficial(Context contexto, AvisoDeNovidade aviso) {
        if (contexto == null) {
            return false;
        }
        Intent abrir = intentoDoCanalOficial(aviso);
        if (abrir == null) {
            return false;
        }
        try {
            contexto.startActivity(abrir);
            return true;
        } catch (ActivityNotFoundException e) {
            return false;
        }
    }

    /**
     * Texto unico da faixa, para quem tem so um `TextView` na tela ou para o
     * leitor de tela. As tres linhas na ordem em que aparecem.
     */
    public static String textoDaFaixa(AvisoDeNovidade aviso) {
        StringBuilder sb = new StringBuilder();
        sb.append(aviso.titulo()).append('\n');
        if (aviso.detalhe().length() > 0) {
            sb.append(aviso.detalhe()).append('\n');
        }
        sb.append(aviso.linhaDaMarca());
        if (aviso.resumoDeIntegridade().length() > 0) {
            sb.append('\n').append(aviso.resumoDeIntegridade());
        }
        return sb.toString();
    }

    /**
     * Rodape fixo da tela operacional: a marca, sempre, com canal ou sem canal.
     * Devolve a string para quem preferir escrever no `strings.xml` da onda do
     * Gradle em vez de chamar aqui.
     */
    public static void aplicarMarca(TextView rodape) {
        if (rodape != null) {
            rodape.setText(MarcaCaraCore.assinatura());
        }
    }
}
