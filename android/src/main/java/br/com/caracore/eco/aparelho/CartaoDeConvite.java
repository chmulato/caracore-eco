// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.view.View;
import android.widget.TextView;

import java.util.List;

import br.com.caracore.eco.comum.ConviteDaCasa;
import br.com.caracore.eco.comum.MarcaCaraCore;

/**
 * Traducao do cartao de convite para os widgets da tela operacional.
 *
 * Nada aqui decide, do mesmo jeito que {@link FaixaDeAviso} nao decide: o que o
 * cartao escreve, quando ele cabe na tela, para onde o botao aponta e o que dizer
 * quando o toque nao virou pagina vivem em {@link ConviteDaCasa} e sao provados na
 * cartilha JUnit, sem aparelho. Este arquivo compila contra o `android.jar` de
 * plataforma sem AndroidX -- por isso e conferido no passo [2/3] de
 * `ferramentas\validar-canal-atualizacao.bat` e nao executado na bancada: as
 * classes do `android.jar` sao stubs que lancam em tempo de execucao, e nenhuma
 * bancada roda tela. O [2/3] garante escrita, nao pixel.
 *
 * O contrato com quem escrever o layout (a onda do Gradle):
 *
 * - quatro widgets na tela que ja existe: um `TextView` de linha do convite, um
 *   `TextView` de corpo, um `View` de botao e um `View` de controle "ocultar /
 *   mostrar". Nada de dialog, nada de `AlertDialog`, nada de overlay:
 *   {@link ConviteDaCasa#eModal()} e false por construcao, e {@link #aplicar} so
 *   mexe nos widgets que recebeu;
 * - o corpo vira `GONE` (e nao `INVISIBLE`) quando o convite esta recolhido: as
 *   linhas saem do layout e a leitura local ocupa o espaco de volta;
 * - a linha do convite nunca e `GONE`: ela e o que continua dizendo que a casa tem
 *   outras frentes, e por isso {@link ConviteDaCasa#estadoInicial()} abre recolhido
 *   e nao escondido;
 * - o rodape da tela segue usando {@link FaixaDeAviso#aplicarMarca}, que escreve a
 *   mesma {@link MarcaCaraCore#assinatura()} deste cartao: a marca nao e copiada
 *   duas vezes.
 *
 * O toque no botao abre o endereco oficial com `ACTION_VIEW`, no navegador que ja
 * esta no aparelho. Abrir no navegador, e nao buscar a pagina por dentro, tem tres
 * motivos: a pessoa ve de onde saiu o clique, o Eco nao pede permissao de internet
 * nem de navegador (docs/00, caixa V-41), e o conteudo da pagina do CSO nao passa
 * pelo codigo do Eco -- o que nao passa por aqui nao pode ser copiado errado.
 *
 * Sobre {@link #temNavegador}: a consulta usa `queryIntentActivities` com um intent
 * implicito de abrir `http`, porque e o unico jeito de avisar "sem navegador" antes
 * do toque. O aviso nao e portao: em alguns aparelhos a lista vem vazia mesmo com
 * navegador instalado (perfil de trabalho, navegador desativado pelo administrador),
 * entao o toque e tentado de qualquer forma e a {@code ActivityNotFoundException}
 * continua sendo a resposta que vale. Usar a sobrecarga antiga, sem
 * `ResolveInfoFlags`, e deliberada: ela existe desde o API 1 e nao empurra o
 * `minSdk` ainda aberto (caixa D-1).
 */
public final class CartaoDeConvite {

    private CartaoDeConvite() {
    }

    /**
     * Estado visivel do cartao, guardado por quem segura a tela. A unica
     * transicao possivel e a de {@link ConviteDaCasa#alternar}, e o ponto de
     * partida e dela tambem: nada aqui inventa um terceiro estado nem lembra de
     * uma preferencia que ainda nao tem dono no armazenamento.
     */
    public static final class Controle {

        private ConviteDaCasa.Estado estado = ConviteDaCasa.estadoInicial();

        public ConviteDaCasa.Estado estado() {
            return estado;
        }

        public ConviteDaCasa.Estado alternar() {
            estado = ConviteDaCasa.alternar(estado);
            return estado;
        }
    }

    /**
     * Escreve o cartao nos widgets recebidos, no estado pedido. A linha do convite
     * fica sempre visivel; corpo e botao so aparecem com o cartao aberto; o rotulo
     * do controle e o da casa, nao o deste arquivo.
     */
    public static void aplicar(TextView linha, TextView corpo, View botao, View controle,
            ConviteDaCasa.Estado estado) {
        if (linha != null) {
            linha.setVisibility(View.VISIBLE);
            linha.setText(ConviteDaCasa.linhaDoConvite());
        }
        boolean aberto = estado == ConviteDaCasa.Estado.ABERTO;
        if (corpo != null) {
            corpo.setVisibility(aberto ? View.VISIBLE : View.GONE);
            corpo.setText(textoDoCorpo(estado));
        }
        if (botao != null) {
            botao.setVisibility(ConviteDaCasa.ofereceAcao(estado) ? View.VISIBLE : View.GONE);
            botao.setEnabled(ConviteDaCasa.ofereceAcao(estado));
        }
        if (controle != null) {
            controle.setVisibility(View.VISIBLE);
            if (controle instanceof TextView) {
                ((TextView) controle).setText(ConviteDaCasa.rotuloDoRecolher(estado));
            }
        }
    }

    /** Texto do corpo, na ordem da {@link ConviteDaCasa#linhasDoCorpo}. Recolhido devolve vazio. */
    public static String textoDoCorpo(ConviteDaCasa.Estado estado) {
        StringBuilder sb = new StringBuilder();
        for (String linha : ConviteDaCasa.linhasDoCorpo(estado)) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(linha);
        }
        return sb.toString();
    }

    /**
     * Texto completo do cartao -- linha do convite mais corpo -- para quem tem um
     * `TextView` so ou para o leitor de tela. Vale nos dois estados: recolhido e a
     * propria linha.
     */
    public static String textoDoCartao(ConviteDaCasa.Estado estado) {
        StringBuilder sb = new StringBuilder();
        for (String linha : ConviteDaCasa.linhasVisiveis(estado)) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(linha);
        }
        return sb.toString();
    }

    /**
     * O `Intent` que abre a frente pedida. O endereco passa pela guarda de
     * {@link ConviteDaCasa#ancorarNaCasa}, que so aceita os dois enderecos pinados
     * da casa: um cartao que apontar para fora lanca {@code RecusaConvite} aqui, e
     * nao no
     * navegador de outra pessoa.
     */
    public static Intent intentoDeAbertura(ConviteDaCasa.Frente frente) {
        String endereco = ConviteDaCasa.ancorarNaCasa(ConviteDaCasa.enderecoOficial(frente));
        Intent abrir = new Intent(Intent.ACTION_VIEW);
        abrir.setData(Uri.parse(endereco));
        return abrir;
    }

    /**
     * Tem navegador para receber o clique? Aviso, nao portao: ver o javadoc da
     * classe. Sem {@code Context}, a resposta honesta e false.
     */
    public static boolean temNavegador(Context contexto) {
        if (contexto == null) {
            return false;
        }
        Intent navegar = new Intent(Intent.ACTION_VIEW);
        navegar.setData(Uri.parse("http://caracore.com.br/"));
        navegar.addCategory(Intent.CATEGORY_BROWSABLE);
        PackageManager gerenciador = contexto.getPackageManager();
        if (gerenciador == null) {
            return false;
        }
        List<ResolveInfo> resolvidos = gerenciador.queryIntentActivities(navegar, 0);
        return resolvidos != null && !resolvidos.isEmpty();
    }

    /**
     * Abre a frente pedida e devolve a {@link ConviteDaCasa.Falha} que a tela vai
     * escrever, ou {@code NENHUMA} quando o pedido saiu. Nunca devolve "a pagina
     * carregou": este codigo nao sabe o que o navegador fez depois.
     */
    public static ConviteDaCasa.Falha abrirConvite(Context contexto, ConviteDaCasa.Frente frente) {
        if (contexto == null) {
            return ConviteDaCasa.Falha.SEM_NAVEGADOR;
        }
        try {
            contexto.startActivity(intentoDeAbertura(frente));
            return ConviteDaCasa.Falha.NENHUMA;
        } catch (ActivityNotFoundException semNavegador) {
            return ConviteDaCasa.Falha.SEM_NAVEGADOR;
        }
    }

    /**
     * Liga o toque do botao: tenta abrir e, se nao deu, escreve o contorno no
     * `TextView` que a tela ja tem para isso. Sem navegador, a frase da casa diz o
     * que fazer, porque e o que a pessoa precisa para abrir em outro aparelho.
     */
    public static void aoTocarNoBotao(View botao, final Context contexto,
            final ConviteDaCasa.Frente frente, final TextView aviso) {
        if (botao == null) {
            return;
        }
        botao.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                ConviteDaCasa.Falha falha = abrirConvite(contexto, frente);
                if (aviso != null) {
                    aviso.setText(ConviteDaCasa.textoDaFalha(falha));
                    aviso.setVisibility(falha == ConviteDaCasa.Falha.NENHUMA
                            ? View.GONE : View.VISIBLE);
                }
            }
        });
    }

    /**
     * Liga o toque do controle de recolhimento e reescreve o cartao no estado novo.
     * O estado mora no {@link Controle} que a propria tela criou; aqui so ha a
     * traducao para os tres widgets.
     */
    public static void aoTocarNoControle(View controle, final Controle dono, final TextView linha,
            final TextView corpo, final View botao) {
        if (controle == null || dono == null) {
            return;
        }
        controle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                aplicar(linha, corpo, botao, null, dono.alternar());
            }
        });
    }
}
