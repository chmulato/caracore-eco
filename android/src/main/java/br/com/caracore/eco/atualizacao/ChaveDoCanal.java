// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

import java.security.KeyFactory;
import java.security.NoSuchAlgorithmException;
import java.security.PublicKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.X509EncodedKeySpec;

/**
 * A chave publica do canal, embutida no aplicativo.
 *
 * O que ela serve para: conferir a assinatura Ed25519 do manifesto antes de o
 * Eco aceitar que existe versao nova. Ela nao serve para assinar nada, e nao ha
 * nela segredo nenhum -- o que precisa ficar guardado e a chave privada, que
 * mora fora deste repositorio (docs/01, secao 5).
 *
 * Por que uma constante em Java e nao um arquivo de chave no pacote: o
 * `.gitignore` desta casa barra `*.pem` (a guarda foi provada com nomes
 * isca), entao uma chave em arquivo seria barrada por engano ou exigiria uma
 * excecao nominal; e um recurso que o empacotador pode cortar ou trocar sem que
 * ninguem leia. Compilada no codigo, a ausente da chave e uma falha de build
 * visivel, nao um arquivo que sumiu do APK.
 *
 * O que esta aqui hoje e a publica oficial da casa, colada em 05/12/2026 por
 * pedido do dono. A outra forma de chegar a esta classe -- a linha vazia --
 * continua com a porta fechada: {@link #chavePublicaDoApp()} recusa com nome e
 * sobra, entao um pacote que nascer sem esta linha nao baixa nada, em vez de
 * confiar em qualquer endereco que apareca na rede. E o que se confere na
 * bancada com a variante {@code vazia} de ferramentas/chave/.
 *
 * Ha quatro formas de nao ter chave utilizavel, e elas terminam no mesmo lugar:
 * a linha vazia, o texto colado que nao da para conferir (um caractere fora do
 * base64, um resto de PEM), a chave que nao e Ed25519 e o aparelho cujo
 * {@code KeyFactory} nao conhece o algoritmo. A segunda nao e hipotetica: e o
 * que acontece quando alguem cola a chave errada. A quarta tambem nao: foi
 * medida no AVD API 33 do validador em 06/12/2026. {@link #estado()} nomeia
 * cada uma, e e o que a tela mostra; {@link #haChaveEmbutida()} e so a
 * pergunta booleana que a batida do relogio faz. As duas nunca lancam -- quem
 * chama e o relogio do turno, na thread da tela, e uma excecao ali pararia a
 * amostragem toda.
 */
public final class ChaveDoCanal {

    /**
     * Chave publica Ed25519 no formato SubjectPublicKeyInfo (X.509), em base64,
     * com ou sem as linhas PEM. E a publica oficial do Eco, colada em
     * 05/12/2026; a privada correspondente nao existe neste repositorio nem
     * nesta maquina, e trocar esta linha e pedido do dono.
     */
    public static final String CHAVE_PUBLICA_BASE64 = "MCowBQYDK2VwAyEAv68HAImJisMxehn8H9phSPxXa9GZ1cfp0TfDkiqwXMY=";

    /** Algoritmo usado nas duas pontas (app e ferramenta que assina). */
    public static final String ALGORITMO = "Ed25519";

    private ChaveDoCanal() {
    }

    /**
     * Se ha chave embutida e com ela da para conferir: sem isso, o resto do fluxo
     * nem chega a comecar. Devolve {@code false} tambem quando ha texto colado mas
     * inutilizavel, e nunca lanca -- esta pergunta e feita a cada batida do relogio
     * do turno, na thread da tela. Quem precisa do motivo usa {@link #estado()}.
     */
    public static boolean haChaveEmbutida() {
        return estado() == EstadoDaChave.PRONTA;
    }

    /**
     * O diagnostico nomeado da chave: pronto, vazio, fora do base64, chave
     * invalida ou aparelho sem Ed25519. A ordem dos testes e a mesma de
     * {@link #deBase64(String)}, entao o estado responde exatamente a pergunta
     * que a batida do canal faz -- e a tela pode dizer o motivo em vez de
     * mostrar um canal mudo. Nao lanca, pela mesma razao de
     * {@link #haChaveEmbutida()}: quem pergunta e a thread da tela.
     */
    public static EstadoDaChave estado() {
        String limpo;
        try {
            limpo = normalizar(CHAVE_PUBLICA_BASE64);
        } catch (RecusaCanal caractereForaDoBase64) {
            return EstadoDaChave.FORA_DO_BASE64;
        }
        if (limpo.length() == 0) {
            return EstadoDaChave.AUSENTE;
        }
        byte[] der;
        try {
            der = DescodificadorBase64.decodificar(limpo);
        } catch (IllegalArgumentException foraDoBase64) {
            return EstadoDaChave.FORA_DO_BASE64;
        }
        try {
            KeyFactory.getInstance(ALGORITMO).generatePublic(new X509EncodedKeySpec(der));
        } catch (NoSuchAlgorithmException semEd25519) {
            return EstadoDaChave.SEM_ED25519;
        } catch (InvalidKeySpecException chaveInvalida) {
            return EstadoDaChave.INVALIDA;
        }
        return EstadoDaChave.PRONTA;
    }

    /**
     * A chave do aplicativo. Recusa nomeada quando o campo esta vazio, para a
     * tela dizer "o canal ainda nao tem chave desta casa" em vez de um erro de
     * cifragem solto. Quando o campo tem texto que nao e uma chave, a recusa e a
     * do passo que falhou ("chave publica nao e base64", "nao e uma chave
     * Ed25519 valida"), que e um problema diferente de o dono ainda nao ter
     * colado nada.
     */
    public static PublicKey chavePublicaDoApp() {
        if (!haTextoColado()) {
            throw new RecusaCanal("o canal de atualizacao do Eco ainda nao tem chave publica embutida;"
                    + " criar a chave e publicar a publica e pedido do dono");
        }
        return deBase64(CHAVE_PUBLICA_BASE64);
    }

    /**
     * Se existe algo colado, mesmo que seja um texto que nao vira chave. Serve
     * so para nao chamar de "ainda nao tem chave" um erro de digitacao do dono.
     */
    private static boolean haTextoColado() {
        try {
            return normalizar(CHAVE_PUBLICA_BASE64).length() > 0;
        } catch (RecusaCanal caractereForaDoBase64) {
            return true;
        }
    }

    /**
     * Le uma chave publica Ed25519 em base64 (aceita as cercas de PEM). O texto e
     * lido pelo {@link DescodificadorBase64} desta casa: o {@code java.util.Base64}
     * so existe da API 26 para cima, e o pacote instala do 24 para cima.
     */
    public static PublicKey deBase64(String chave) {
        String limpo = normalizar(chave);
        if (limpo.length() == 0) {
            throw new RecusaCanal("chave publica vazia");
        }
        byte[] der;
        try {
            der = DescodificadorBase64.decodificar(limpo);
        } catch (IllegalArgumentException e) {
            throw new RecusaCanal("chave publica nao e base64", "chave");
        }
        try {
            return KeyFactory.getInstance(ALGORITMO).generatePublic(new X509EncodedKeySpec(der));
        } catch (NoSuchAlgorithmException e) {
            throw new RecusaCanal("este android ainda nao fala Ed25519 na caixa de seguranca;"
                    + " veja docs/01, secao 8", ALGORITMO);
        } catch (InvalidKeySpecException e) {
            throw new RecusaCanal("chave publica nao e uma chave Ed25519 valida", "chave");
        }
    }

    /**
     * Tira as cercas de PEM, os espacos e as quebras de linha, sem aceitar
     * outra coisa. A cerca e dropada linha a linha porque o texto que o dono
     * cola aqui vem de um `openssl ed25519 -pubout`, que imprime as linhas de
     * cabecalho e rodape: tirar so os tracos deixaria "BEGINPUBLICKEY" dentro
     * do base64, e a chave seria lida como lixo.
     */
    private static String normalizar(String chave) {
        if (chave == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(chave.length());
        int i = 0;
        while (i < chave.length()) {
            int fim = chave.indexOf('\n', i);
            if (fim < 0) {
                fim = chave.length();
            }
            String linha = chave.substring(i, fim).trim();
            i = fim + 1;
            if (linha.startsWith("-----")) {
                continue;
            }
            for (int p = 0; p < linha.length(); p++) {
                char c = linha.charAt(p);
                if (c == '-' || c == ':' || Character.isWhitespace(c)) {
                    continue;
                }
                if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                        || c == '+' || c == '/' || c == '=') {
                    sb.append(c);
                    continue;
                }
                throw new RecusaCanal("chave publica com caractere que nao e base64", "chave");
            }
        }
        return sb.toString();
    }
}
