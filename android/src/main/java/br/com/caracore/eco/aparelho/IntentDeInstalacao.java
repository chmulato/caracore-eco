// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import br.com.caracore.eco.atualizacao.OrdemDeInstalacao;
import br.com.caracore.eco.atualizacao.PacoteValidado;

/**
 * Traducao da ordem de instalacao para o Intent do Android.
 *
 * Nada aqui decide: as regras (content://, autoridade do provedor, arquivo
 * conferido) vivem em {@link OrdemDeInstalacao}, que e testada na bancada sem
 * aparelho. Este arquivo existe para que a decisao chegue inteira ao
 * instalador do sistema, e compila contra o SDK sem depender de AndroidX.
 *
 * O endereco `content://` e recebido pronto de quem tem a dependencia certa:
 *
 *     Uri uri = FileProvider.getUriForFile(contexto,
 *             OrdemDeInstalacao.AUTORIDADE_DO_PROVEDOR, pacote.arquivo());
 *     contexto.startActivity(IntentDeInstalacao.construir(uri, pacote, contexto));
 *
 * (a linha do `FileProvider` e do pacote `androidx.core:core`, que so entra
 * junto do Gradle; deixar essa construcao dentro deste arquivo quebraria o
 * portao de bancada em toda maquina sem Android SDK).
 *
 * O que o sistema faz depois, e a casa nao interfere:
 *
 * - a tela de instalacao e do instalador do proprio Android, nao do Eco. O
 *   app entrega o arquivo e sai de cena;
 * - se a assinatura do pacote nao for a mesma do Eco instalado, o Android
 *   recusa e nao toca nos dados do app. E por isso que a troca de chave de
 *   liberacao e anunciada antes de qualquer pacote assinado com a nova (BUILD
 *   secao 6), e por isso tambem que aqui nao ha nenhuma tentativa de "instalar
 *   forcando" nem de limpar o banco SQLite para a instalacao passar;
 * - nada neste fluxo pede permissao de escrever em armazenamento externo: o
 *   pacote fica na pasta privada do app e so sai de la pelo provedor.
 *
 * Alternativa nao adotada, registrada para ninguem reabrir a discussao: o
 * `PackageInstaller` em sessao (API 21+) permite copiar e confirmar sem sair
 * do app, mas `Session.commit` com instalacao silenciosa exige privilegio de
 * sistema, e o caminho sem privilegio acaba na mesma tela do instalador. Sem
 * ganho para a loja, mais superficie de codigo: fica para quando houver
 * aparelho gerenciado pela casa.
 */
public final class IntentDeInstalacao {

    private IntentDeInstalacao() {
    }

    /**
     * Monta o pedido de instalacao. Recusa se a ordem nao fechar -- e a recusa
     * chega antes de qualquer Intent existir.
     */
    public static Intent construir(Uri conteudoDoPacote, PacoteValidado pacote, Context contexto) {
        if (conteudoDoPacote == null) {
            throw new br.com.caracore.eco.atualizacao.RecusaCanal(
                    "sem endereco content:// nao ha o que entregar ao instalador", "uri");
        }
        OrdemDeInstalacao ordem = new OrdemDeInstalacao(conteudoDoPacote.toString(), pacote);
        Intent pedido = new Intent(ordem.acao());
        pedido.setDataAndType(conteudoDoPacote, ordem.tipoMime());
        int flags = Intent.FLAG_GRANT_READ_URI_PERMISSION;
        if (contexto != null) {
            // vindo de um servico ou de uma notificacao, sem activity no
            // caminho, o sistema exige a tarefa nova para abrir o instalador.
            flags |= Intent.FLAG_ACTIVITY_NEW_TASK;
        }
        pedido.addFlags(flags);
        return pedido;
    }

    /**
     * Tela do Android que concede ao Eco o direito de instalar pacotes
     * baixados por ele (Android 8 para cima). Em 24 e 25 o modelo antigo nao
     * tem esta etapa, e este metodo devolve null para a camada de tela seguir
     * direto.
     */
    public static Intent pedirPermissaoParaInstalar(String idDoPacote) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return null;
        }
        Intent pedido = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
        pedido.setData(Uri.parse("package:" + idDoPacote));
        pedido.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return pedido;
    }

    /** Verdadeiro quando o Android ja concedeu ao app o direito de instalar. */
    public static boolean podeInstalarPacoteBaixado(Context contexto) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return true;
        }
        return contexto.getPackageManager().canRequestPackageInstalls();
    }
}
