// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package android.content;

import android.content.pm.PackageManager;

import java.io.File;

/**
 * DUBLE de API, nao e Android.
 *
 * Isto nao e, e nao quer ser, o {@code android.content.Context} do aparelho. E o
 * osso que a ponte {@code aparelho/FonteDeVersaoDoAparelho} e o chamador
 * {@code aparelho/ConferenciaDoCanal} precisam para serem executados numa JVM de
 * bancada, sem emulador: os quatro metodos que as duas classes chamam, com as
 * mesmas assinaturas que o SDK devolve (medidas com
 * {@code javap -cp android.jar android.content.Context} em 05/12/2026).
 *
 * Por que isto mora em {@code ferramentas/ponte/} e nao em {@code android/src}:
 * aqui dentro o Gradle nao enxerga, entao nenhum duble chega ao APK nem ao
 * pacote de teste. E por que a ponte nao perde a prova de aparelho: o
 * {@code .class} conferido por esta bancada e o mesmo que o passo
 * {@code aparelho\} compila contra o {@code android.jar} real. Se um duble
 * mentir sobre uma assinatura, a ponte estoura aqui em {@code NoSuchMethodError}
 * -- e isto e falha da bancada, nao do celular.
 *
 * Diferente do SDK de verdade: aqui os metodos tem corpo que devolve algo em vez
 * de estourar {@code RuntimeException("Stub!")}, porque o que a bancada procura e
 * o comportamento das DUAS classes do produto, nao o do Android.
 */
public class Context {

    public Context getApplicationContext() {
        return this;
    }

    public PackageManager getPackageManager() {
        throw new UnsupportedOperationException("duble: sobrescreva getPackageManager");
    }

    public String getPackageName() {
        throw new UnsupportedOperationException("duble: sobrescreva getPackageName");
    }

    public File getFilesDir() {
        throw new UnsupportedOperationException("duble: sobrescreva getFilesDir");
    }
}
