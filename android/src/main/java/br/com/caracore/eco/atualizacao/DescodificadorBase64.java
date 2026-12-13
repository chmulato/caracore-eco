// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

/**
 * Le base64 canonico (RFC 4648, com preenchimento) sem pedir nada a caixa de
 * seguranca do aparelho.
 *
 * Por que esta casa tem um descodificador proprio, em vez de chamar
 * {@code java.util.Base64}: o {@code Base64} do Android so existe a partir da
 * API 26, e o pacote do Eco declara {@code minSdk 24} (docs/01, secao 8). As
 * outras tres saidas foram pesadas e recusadas por escrito:
 *
 * - desligar a checagem do lint (supressao, {@code tools:ignore}, {@code
 *   abortOnError false}): deixaria o app instalar num 24 ou 25 prometendo conferir
 *   assinatura e caindo com {@code NoClassDefFoundError} no primeiro anuncio -- o
 *   pior jeito de errar, porque o silencio se parece com sucesso;
 * - {@code android.util.Base64}: existe desde a API 1 no aparelho, mas nao existe
 *   na JVM da bancada, onde os instrumentos e a cartilha compilam e rodam este
 *   mesmo pacote com {@code javac --release 8}; a prova do canal deixaria de
 *   existir;
 * - o "core library desugaring", que e a sugestao impressa no proprio relatorio
 *   do lint: traz uma dependencia de execucao para um aplicativo que hoje nao tem
 *   nenhuma, e empacota uma copia de lib para fazer o que umas poucas linhas de
 *   aritmetica fazem sem sair do padrao.
 *
 * O que ele aceita, e o que isso devolve: so passa base64 canonico -- alfabeto
 * restrito, comprimento multiplo de 4, {@code =} apenas no fim e no maximo dois,
 * e nenhum bit sobrando na ultima letra. Um manifesto reescrito por outra
 * ferramenta, cortado no meio, ou com lixo grudado, vira recusa com nome no
 * {@link VerificadorDeCanal} e no {@link ChaveDoCanal}, nunca bytes que
 * "parecem" uma assinatura.
 *
 * Duas diferencas deliberadas do descodificador basico do JDK, ambas no sentido de
 * recusar mais (medidas caso a caso nesta maquina em 29/11/2026): o JDK aceita o
 * final sem preenchimento ("RWE" por "RWE=") e aceita bits sobrando na ultima
 * letra ("aGVsbG9="). Nada que a casa publica passa por esses dois portoes --
 * o {@code base64.b64encode} do gateway, o {@code openssl base64} da chave e o
 * codificador do Android escrevem canonico, com preenchimento e bits de sobra
 * zerados -- entao a diferenca so aparece diante de corpo adulterado, que e
 * justamente onde o app tem de recusar. As duas recusas estao pinadas na
 * cartilha {@code DescodificadorBase64Test}.
 */
public final class DescodificadorBase64 {

    private static final String ALFABETO =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";

    /** -1 onde o caractere nao faz parte do alfabeto. */
    private static final int[] VALOR = new int[128];

    static {
        for (int i = 0; i < VALOR.length; i++) {
            VALOR[i] = -1;
        }
        for (int i = 0; i < ALFABETO.length(); i++) {
            VALOR[ALFABETO.charAt(i)] = i;
        }
    }

    private DescodificadorBase64() {
    }

    /**
     * Texto base64 para bytes. {@code IllegalArgumentException} em qualquer desvio
     * -- os dois chamadores deste pacote traduzem a excecao em {@link RecusaCanal}
     * com o nome do campo, que e como a recusa chega a tela.
     */
    public static byte[] decodificar(String texto) {
        if (texto == null) {
            throw new IllegalArgumentException("base64 inexistente");
        }
        int n = texto.length();
        if (n == 0) {
            return new byte[0];
        }
        if (n % 4 != 0) {
            throw new IllegalArgumentException("base64 sem preenchimento: " + n + " caracteres");
        }
        int grupos = n / 4;
        int enchimento = 0;
        if (texto.charAt(n - 1) == '=') {
            enchimento = texto.charAt(n - 2) == '=' ? 2 : 1;
        }
        byte[] saida = new byte[grupos * 3 - enchimento];
        int p = 0;
        for (int g = 0; g < grupos; g++) {
            int i = g * 4;
            int c0 = valor(letra(texto, i));
            int c1 = valor(letra(texto, i + 1));
            saida[p++] = (byte) ((c0 << 2) | (c1 >> 4));
            if (g == grupos - 1 && enchimento == 2) {
                exigirBitsDeSobraZero(c1, 4, texto, i + 1);
                return saida;
            }
            int c2 = valor(letra(texto, i + 2));
            saida[p++] = (byte) (((c1 & 0x0F) << 4) | (c2 >> 2));
            if (g == grupos - 1 && enchimento == 1) {
                exigirBitsDeSobraZero(c2, 2, texto, i + 2);
                return saida;
            }
            int c3 = valor(letra(texto, i + 3));
            saida[p++] = (byte) (((c2 & 0x03) << 6) | c3);
        }
        return saida;
    }

    /** O {@code =} so e lido no fim; em qualquer outro lugar do grupo e recusa. */
    private static char letra(String texto, int indice) {
        char c = texto.charAt(indice);
        if (c == '=') {
            throw new IllegalArgumentException("caractere de preenchimento no meio do base64");
        }
        return c;
    }

    private static int valor(char c) {
        if (c >= VALOR.length || VALOR[c] < 0) {
            throw new IllegalArgumentException("caractere que nao e base64: 0x"
                    + Integer.toHexString(c));
        }
        return VALOR[c];
    }

    /** Base64 canonico nao esconde nada nos bits que a ultima letra nao usa. */
    private static void exigirBitsDeSobraZero(int valorDaUltimaLetra, int bitsQueSobram,
            String texto, int indice) {
        if ((valorDaUltimaLetra & ((1 << bitsQueSobram) - 1)) != 0) {
            throw new IllegalArgumentException("bits sobrando na ultima letra do base64: 0x"
                    + Integer.toHexString(texto.charAt(indice)));
        }
    }
}
