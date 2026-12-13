// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package android.os;

/**
 * DUBLE de API, nao e Android.
 *
 * So existe por causa de uma linha da ponte:
 * {@code Build.VERSION.SDK_INT}, a unica forma de saber em que Android o codigo
 * esta rodando. No SDK real o campo e {@code public static final int} e o
 * {@code javap -c} da ponte mostra {@code getstatic} -- ou seja, o numero e lido
 * na hora, nao embutido no {@code .class}. E isso que permite virar 34 num caso e
 * 27 no seguinte e obrigar a ponte a passar pelos dois bracos.
 *
 * Aqui o campo **nao** e {@code final}, de proposito: {@code final} com valor
 * viraria constante de compilacao e o javac o colaria em quem le. A bancada escreve
 * nele entre um caso e outro, sempre com um caso por vez e sem fio rodando no meio
 * (os unicos fios criados aqui sao os que a propria ponte abre, e cada caso espera
 * o dele acabar).
 *
 * Os dois nomes de {@code VERSION_CODES} que a ponte compara foram conferidos no
 * SDK: {@code P = 28} (Android 9, o codigo de 64 bits) e {@code TIRAMISU = 33}
 * (Android 13, o caminho das flags). Sao constantes de compilacao, entao ja valem
 * colados no {@code .class} da ponte -- listar aqui e so para quem ler o duble.
 */
public final class Build {

    private Build() {
    }

    public static final class VERSION {

        /** A API do "aparelho" desta pasada. Escrita pela bancada, caso a caso. */
        public static int SDK_INT;

        private VERSION() {
        }
    }

    public static final class VERSION_CODES {

        public static final int P = 28;
        public static final int TIRAMISU = 33;

        private VERSION_CODES() {
        }
    }
}
