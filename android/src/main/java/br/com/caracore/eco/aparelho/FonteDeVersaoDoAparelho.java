// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import br.com.caracore.eco.atualizacao.VersaoDoApp;

/**
 * Ponte entre o {@link VersaoDoApp} e o Android: entrega os dois numeros que o
 * sistema sabe sobre o proprio pacote.
 *
 * Nada aqui decide. As quatro regras (o que e leitura segura, qual dos dois
 * codigos manda, nome ausente e numero nao positivo) vivem em
 * {@link VersaoDoApp}, que e testada na bancada sem aparelho e sem SDK. Este
 * arquivo existe porque so o pacote {@code aparelho} pode importar
 * {@code Context}, {@code PackageManager} e {@code Build}: colocar essas tres
 * linhas dentro de {@code atualizacao} quebraria o portao de bancada em toda
 * maquina sem Android SDK, do mesmo jeito que a nota do
 * {@link IntentDeInstalacao} registra para o {@code FileProvider}.
 *
 * Os dois desvios de versao do sistema, ambos por numero e nao por suposicao:
 *
 * - {@code getPackageInfo(String, int)} deixou de ser o caminho recomendado no
 *   Android 13 (API 33), onde a rota nova pede {@code PackageInfoFlags}. O modulo
 *   tem {@code minSdk 24} e {@code compileSdk 35} ({@code android/build.gradle}),
 *   entao os dois bracos existem e a escolha e pelo {@code SDK_INT} do aparelho.
 *   Tentar o caminho novo em aparelho velho daria {@code NoSuchMethodError}, que
 *   e exatamente o tipo de falha que o {@link VersaoDoApp} nao deixa chegar na
 *   tela -- mas aqui ela nem chega a ser tentada;
 * - {@code longVersionCode} so existe a partir do Android 9 (API 28). Abaixo
 *   disso o campo nao e lido, e vai o sentinela {@link VersaoDoApp#SEM_CODIGO_LONGO},
 *   que conta para a regra como "o longo nao veio".
 *
 * O que nao ha aqui, de proposito: nenhum agendamento, nenhuma rede, nenhuma
 * escolha de quando checar (isso e do {@code PlanejadorDeCanal} e da Ficha 2 do
 * desenho, {@code docs/01} secao 15.3). Nesta etapa a leitura esta pronta e
 * provada; quem a chama e a onda que liga o aviso na tela, e ela ainda nao existe.
 */
public final class FonteDeVersaoDoAparelho implements VersaoDoApp.Fonte {

    private final Context contexto;

    public FonteDeVersaoDoAparelho(Context contexto) {
        this.contexto = contexto;
    }

    /**
     * A leitura como a tela conhece: devolve {@link VersaoDoApp#NADA} se o
     * contexto nao veio, se o pacote nao respondeu ou se a leitura virou qualquer
     * excecao. Uma excecao nunca sai daqui. O que nao e capturado, de proposito, e
     * um erro de ligacao do sistema ({@code NoSuchMethodError}): os dois desvios
     * por {@code SDK_INT} acima existem para que ele nao seja nem tentado.
     */
    public static VersaoDoApp ler(Context contexto) {
        if (contexto == null) {
            return VersaoDoApp.NADA;
        }
        return VersaoDoApp.ler(new FonteDeVersaoDoAparelho(contexto));
    }

    @Override
    public VersaoDoApp.Bruto ler() throws Exception {
        PackageManager gerenciador = contexto.getPackageManager();
        String pacote = contexto.getPackageName();
        PackageInfo informacao = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ? gerenciador.getPackageInfo(pacote, PackageManager.PackageInfoFlags.of(0L))
                : gerenciador.getPackageInfo(pacote, 0);
        if (informacao == null) {
            return null;
        }
        final long codigoLongo;
        final int codigoCurto;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Android 9 para cima: o numero verdadeiro e o de 64 bits. O de 32
            // nao e nem lido -- ele e o campo depreciado, e a regra do
            // VersaoDoApp ja escolhe o longo quando ele veio.
            codigoLongo = informacao.getLongVersionCode();
            codigoCurto = 0;
        } else {
            // Android 8.1 para baixo: so existe o de 32 bits, e o longo vai como
            // sentinela para dizer "este aparelho nao tem esse campo".
            codigoLongo = VersaoDoApp.SEM_CODIGO_LONGO;
            codigoCurto = informacao.versionCode;
        }
        return new VersaoDoApp.Bruto(codigoCurto, codigoLongo, informacao.versionName);
    }
}
