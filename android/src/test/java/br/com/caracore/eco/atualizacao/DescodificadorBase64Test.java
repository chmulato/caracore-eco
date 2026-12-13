// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Arrays;
import java.util.Base64;

import org.junit.Test;

/**
 * Cartilha do {@link DescodificadorBase64} -- a base que o canal inteiro pisa.
 *
 * O {@link VerificadorDeCanal} so sabe se um manifesto e da casa depois de ler dois
 * base64: o do payload assinado e o da assinatura. Se essa leitura for frouxa, a
 * recusa mais importante do produto passa a depender de humor: corpo cortado,
 * reescrito por outra ferramenta ou com lixo grudado poderia virar bytes "iguais o
 * suficiente". Entao o que esta cartilha trava e a risca do formato. Os vetores
 * pinados sao os da RFC 4648, escritos a mao, e quem gera o texto canonico e o
 * codificador da propria JVM -- que escreve como o {@code base64.b64encode} do
 * gateway, e nao o descodificador sob teste.
 *
 * Os casos "comprimento que nao e bloco de quatro" e "bits sobrando na ultima
 * letra" pinam as duas unicas diferencas medidas entre este descodificador e o
 * {@code java.util.Base64.getDecoder()}: o do JDK aceita os dois, este recusa os
 * dois. Recusar e o lado seguro -- nada canonico deixa de passar por aqui, e o que
 * passa a nao passar e familia do corpo adulterado (medidas de 29/11/2026; a
 * escolha esta registrada no BUILD.md, secao 10.6, e na secao 8 de docs/01).
 *
 * Onde isto roda: na JVM, na bancada de {@code javac} e no {@code
 * testDebugUnitTest} do Gradle -- os dois, porque a razao de este pacote ter um
 * descodificador proprio e o {@code minSdk 24} do aplicativo.
 */
public class DescodificadorBase64Test {

    /** Bytes que nao dependem de um padrao so: cada posicao troca de valor. */
    private static byte[] bytesDe(int n) {
        byte[] b = new byte[n];
        for (int i = 0; i < n; i++) {
            b[i] = (byte) (i * 7 + 3);
        }
        return b;
    }

    /** O codificador da JVM no lugar do {@code b64encode} do gateway. */
    private static String canonico(byte[] dados) {
        return Base64.getEncoder().encodeToString(dados);
    }

    private static byte[] bytes(String texto) {
        return texto.getBytes(StandardCharsets.UTF_8);
    }

    private static void recusa(String texto, String esperadoNaRecusa) {
        try {
            DescodificadorBase64.decodificar(texto);
            fail("passou como base64 o que nao e: [" + texto + "]");
        } catch (IllegalArgumentException e) {
            assertTrue("a recusa devia dizer [" + esperadoNaRecusa + "]: " + e.getMessage(),
                    e.getMessage().contains(esperadoNaRecusa));
        }
    }

    // ------------------------------------------------------------------ 1. o que o formato promete

    @Test
    public void vetoresDaRfc4648DecodificamComoEscritosNaRfc() {
        assertEquals(0, DescodificadorBase64.decodificar("").length);
        assertArrayEquals(bytes("f"), DescodificadorBase64.decodificar("Zg=="));
        assertArrayEquals(bytes("fo"), DescodificadorBase64.decodificar("Zm8="));
        assertArrayEquals(bytes("foo"), DescodificadorBase64.decodificar("Zm9v"));
        assertArrayEquals(bytes("foob"), DescodificadorBase64.decodificar("Zm9vYg=="));
        assertArrayEquals(bytes("fooba"), DescodificadorBase64.decodificar("Zm9vYmE="));
        assertArrayEquals(bytes("foobar"), DescodificadorBase64.decodificar("Zm9vYmFy"));
    }

    @Test
    public void padraoDeBitsDoAlfabetoConfereComARfc() {
        assertArrayEquals(new byte[] { 0, 16, (byte) 131 }, DescodificadorBase64.decodificar("ABCD"));
        assertEquals(48, DescodificadorBase64.decodificar(
                "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/").length);
    }

    @Test
    public void textoNuloOuVazioTemFimConhecido() {
        assertEquals("texto vazio sao zero bytes, nao uma recusa", 0,
                DescodificadorBase64.decodificar("").length);
        try {
            DescodificadorBase64.decodificar(null);
            fail("nulo passou como base64");
        } catch (IllegalArgumentException e) {
            assertTrue("a recusa do nulo tem nome: " + e.getMessage(),
                    e.getMessage().contains("inexistente"));
        }
    }

    @Test
    public void todoByteDeZeroAVinteECincoFazRoundTrip() {
        for (int v = 0; v < 256; v++) {
            byte[] um = new byte[] { (byte) v };
            assertArrayEquals("byte " + v, um, DescodificadorBase64.decodificar(canonico(um)));
        }
    }

    /** Os tres restos de comprimento (0, 1 e 2 bytes sobrando) tem enchimento diferente. */
    @Test
    public void todaQuantidadeDeBytesAteSessentaQuatroVoltaIgual() {
        for (int n = 0; n <= 64; n++) {
            byte[] original = bytesDe(n);
            String texto = canonico(original);
            assertEquals("n=" + n + " em " + texto, n, DescodificadorBase64.decodificar(texto).length);
            assertArrayEquals("n=" + n, original, DescodificadorBase64.decodificar(texto));
        }
    }

    // ------------------------------------------------------------------ 2. o que o formato recusa

    @Test
    public void caractereForaDoAlfabetoERecusadoUmPorUm() {
        char[] intrusos = { ' ', '\t', '\n', '\r', '-', '_', '.', '*', '%', '!', 0x00, 0x01, 0x7F,
                '\u00e9', '\u00e7', 0x20AC };
        for (int i = 0; i < intrusos.length; i++) {
            recusa("Zm9" + intrusos[i], "nao e base64");
        }
    }

    /** Diferenca medida 1, pinada: o JDK aceita "Zm9vYmE" sem "="; aqui e recusa. */
    @Test
    public void comprimentoQueNaoEMultiploDeQuatroERecusado() {
        recusa("Q", "sem preenchimento");
        recusa("RQ", "sem preenchimento");
        recusa("RWE", "sem preenchimento");
        recusa("aGVsbG8", "sem preenchimento");
        recusa("QQQQQ", "sem preenchimento");
        assertArrayEquals("o mesmo dado com o enchimento canonico passa", bytes("hello"),
                DescodificadorBase64.decodificar("aGVsbG8="));
    }

    /** Diferenca medida 2, pinada: o JDK descarta os bits que a ultima letra nao usa. */
    @Test
    public void bitsSobrandoNaUltimaLetraERecusado() {
        recusa("aGVsbG9=", "bits sobrando");
        recusa("RWF=", "bits sobrando");
        recusa("RR==", "bits sobrando");
        assertArrayEquals(bytes("hello"), DescodificadorBase64.decodificar("aGVsbG8="));
        assertArrayEquals(bytes("he"), DescodificadorBase64.decodificar("aGU="));
    }

    @Test
    public void enchimentoNoMeioDoTextoERecusado() {
        recusa("QQ=Q", "preenchimento no meio");
        recusa("Q==Q", "preenchimento no meio");
        recusa("AB=C", "preenchimento no meio");
        recusa("=AAA", "preenchimento no meio");
        recusa("AAAA=AAA", "preenchimento no meio");
        recusa("====", "preenchimento no meio");
        recusa("Q===", "preenchimento no meio");
    }

    @Test
    public void espacoOuQuebraDeLinhaDentroDoTextoERecusado() {
        recusa("Zm9 vYmF", "nao e base64");
        recusa("Zm9v YmF", "nao e base64");
        recusa("Zm9v\nYmF", "nao e base64");
        // Fora de um bloco de quatro, o que derruba primeiro e o comprimento: nada
        // com sobra e lido letra por letra.
        recusa("Zm9 v", "sem preenchimento");
    }

    // ------------------------------------------------------------------ 3. o uso que o produto faz disto

    /**
     * O que o dono cola em {@code ChaveDoCanal.CHAVE_PUBLICA_BASE64} -- a publica
     * oficial entrou na arvore em 05/12/2026: uma
     * publica Ed25519 em X.509, com e sem as cercas do PEM. Se o base64 desta casa
     * nao ler de volta a chave que a casa embute, o canal nao abre em aparelho
     * nenhum -- e e isto que este caso segura.
     */
    @Test
    public void chavePublicaRealDeEd25519VoltaPelaChaveDoCanal() throws Exception {
        KeyPair par = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        byte[] der = par.getPublic().getEncoded();
        String texto = canonico(der);
        assertArrayEquals("o base64 desta casa le de volta o DER que a casa embute", der,
                DescodificadorBase64.decodificar(texto));
        assertNotNull("e o ChaveDoCanal monta a chave a partir dela", ChaveDoCanal.deBase64(texto));
        assertTrue("a chave lida e a mesma chave", Arrays.equals(der,
                ChaveDoCanal.deBase64(texto).getEncoded()));
        String pem = "-----BEGIN PUBLIC KEY-----\n" + quebraEmLinhas(texto)
                + "\n-----END PUBLIC KEY-----";
        assertNotNull("com as cercas do PEM coladas do openssl tambem", ChaveDoCanal.deBase64(pem));
    }

    /**
     * A mesma recusa chegando pelo caminho do envelope: um payload sem o enchimento
     * canonico -- que o descodificador do JDK engoliria -- tem de sair como recusa
     * com o nome do campo, porque e assim que a tela diz "o que chegou nao e o que
     * foi assinado" em vez de montar bytes por conta propria.
     */
    @Test
    public void payloadForaDoCanonicoRecusaNomeandoOCampo() throws Exception {
        KeyPair par = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        String payload = "{\"appId\":\"eco\",\"versionCode\":2}";
        String semEnchimento = canonico(bytes(payload)).replace("=", "");
        assertTrue("o vetor desta assercao precisa ser um dos que o JDK aceitaria e este nao: "
                + semEnchimento, semEnchimento.length() % 4 != 0 || semEnchimento.indexOf('=') >= 0);
        String envelope = "{\"payload\":\"" + semEnchimento + "\",\"signature\":\""
                + canonico(assinaturaDe(par, payload)) + "\"}";
        VerificadorDeCanal verificador = new VerificadorDeCanal(par.getPublic());
        try {
            verificador.verificarManifesto(bytes(envelope));
            fail("payload fora do canonico virou manifesto");
        } catch (RecusaCanal e) {
            assertEquals("a recusa nomeia o campo: " + e.getMessage(), "payload", e.campo());
            assertTrue("e diz o que nao e: " + e.getMessage(), e.getMessage().contains("nao e base64"));
        }
    }

    // ------------------------------------------------------------------ ferramentas da cartilha

    private static String quebraEmLinhas(String texto) {
        StringBuilder sb = new StringBuilder(texto.length() + 16);
        for (int i = 0; i < texto.length(); i += 64) {
            if (i > 0) {
                sb.append('\n');
            }
            sb.append(texto.substring(i, Math.min(texto.length(), i + 64)));
        }
        return sb.toString();
    }

    private static byte[] assinaturaDe(KeyPair par, String texto) throws Exception {
        Signature s = Signature.getInstance("Ed25519");
        s.initSign(par.getPrivate());
        s.update(bytes(texto));
        return s.sign();
    }
}
