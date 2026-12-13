// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package android.content.pm;

/**
 * DUBLE de API, nao e Android.
 *
 * A ponte {@code aparelho/FonteDeVersaoDoAparelho} escolhe um de dois caminhos
 * para perguntar o pacote ao sistema, pelo numero da API do aparelho. No bytecode
 * da ponte, isso sao duas chamadas diferentes (medido com {@code javap -c} em
 * 05/12/2026):
 *
 * - {@code getPackageInfo(String, PackageInfoFlags)} -- o caminho novo, do API 33
 *   para cima, passando por {@code PackageInfoFlags.of(long)};
 * - {@code getPackageInfo(String, int)} -- o caminho de sempre, abaixo dali.
 *
 * Este duble existe para que a bancada veja **qual dos dois foi andado**: cada um
 * conta a propria passagem em {@link #chamadasFlags} e {@link #chamadasCurto}. Sem
 * essa contagem, um caso "leu a versao" nao distinguiria a ponte certa da ponte
 * que so parece certa porque o duble respondeu a qualquer pergunta.
 *
 * Assinaturas conferidas contra o SDK real (
 * {@code javap -cp android.jar android.content.pm.PackageManager}): o metodo de
 * {@code int} e abstrato e lancar {@code NameNotFoundException}; o de flags e
 * concreto e lanca o mesmo. Aqui os dois sao concretos e os dois registram --
 * abstrato ou concreto nao muda nada na ligacao do {@code .class} da ponte.
 */
public class PackageManager {

    /** O que o pacote devolve quando a pergunta chega. {@code null} e o pacote mudo. */
    public PackageInfo informacao;

    /** Quando nao e {@code null}, os dois caminhos lancarao isto em vez de responder. */
    public RuntimeException falha;

    /** Quantas vezes o caminho novo (API 33+) foi andado. */
    public int chamadasFlags;

    /** Quantas vezes o caminho de {@code int} foi andado. */
    public int chamadasCurto;

    /** Caminho novo. Existe no duble para a ponte poder ligar; o caso confere se ele foi chamado. */
    public PackageInfo getPackageInfo(String pacote, PackageInfoFlags flags) {
        chamadasFlags++;
        return responder();
    }

    /** Caminho antigo, o unico que existia antes do API 33. */
    public PackageInfo getPackageInfo(String pacote, int flags) {
        chamadasCurto++;
        return responder();
    }

    private PackageInfo responder() {
        if (falha != null) {
            throw falha;
        }
        return informacao;
    }

    /**
     * O involucro das flags, como o SDK: classe final com o fabrica estatico
     * {@code of(long)} -- e exatamente essa assinatura que a ponte chama.
     */
    public static final class PackageInfoFlags {

        private final long maskara;

        private PackageInfoFlags(long maskara) {
            this.maskara = maskara;
        }

        public static PackageInfoFlags of(long maskara) {
            return new PackageInfoFlags(maskara);
        }

        /** So para o duble nao ter campo morto: a ponte passa 0 e nada mais le. */
        public long getMaskaraParaProvaDeBancada() {
            return maskara;
        }
    }

    /** Nome igual ao do SDK, para um duble de pacote poder lancar a recusa conhecida. */
    public static class NameNotFoundException extends Exception {

        public NameNotFoundException(String mensagem) {
            super(mensagem);
        }
    }
}
