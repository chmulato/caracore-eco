// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package android.content.pm;

/**
 * DUBLE de API, nao e Android.
 *
 * Os tres campos que a ponte {@code aparelho/FonteDeVersaoDoAparelho} le, com os
 * tipos que o SDK devolve (medidos com
 * {@code javap -cp android.jar android.content.pm.PackageInfo} em 05/12/2026):
 * o {@code int} curto, o {@code String} do rotulo e o accessor de 64 bits. O
 * duble nao implementa {@code android.os.Parcelable} porque nenhuma das duas
 * classes do produto toca nesse contrato -- so os membros chamados importam.
 */
public class PackageInfo {

    public int versionCode;

    public String versionName;

    /**
     * O que o duble devolve quando alguem pergunta o codigo de 64 bits. No SDK
     * real nao existe campo: o {@code long} vem do manifest. Aqui ele e escrito
     * pelo caso de bancada, para que os dois numeros possam divergir de proposito
     * -- que e o unico jeito de conferir qual deles a ponte escolhe.
     */
    public long codigoLongoDeProva;

    /**
     * No SDK real este accessor so existe a partir do API 28. Abaixo disso a ponte
     * nem chama: ela escolhe pelo {@code Build.VERSION.SDK_INT}. Nos dubles de
     * bancada ele existe sempre, e um dos casos abaixo o faz lancar de proposito
     * para provar que a escolha nao e enfeite.
     */
    public long getLongVersionCode() {
        return codigoLongoDeProva;
    }
}
