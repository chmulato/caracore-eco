// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Map;

/**
 * Confere o envelope do canal e devolve o manifesto -- ou nada.
 *
 * O envelope e o que o gateway devolve:
 * <pre>
 * { "payload": "&lt;base64 dos bytes assinados&gt;",
 *   "signature": "&lt;base64 da assinatura Ed25519&gt;",
 *   "key_id": "opcional",
 *   + um espelho aberto dos campos, para quem quer exibir sem verificar }
 * </pre>
 *
 * Tres regras que sustentam a seguranca soberana desta casa, cada uma com o
 * motivo pelo qual ela existe em codigo e nao so no texto:
 *
 * 1. A assinatura e conferida sobre os bytes que chegaram, e o manifesto e lido
 *    desses mesmos bytes. Remontar o JSON e assinar a remontagem nunca: o
 *    formato do Gaspar (mesma ferramenta da casa) usa `separators=(",", ":")`
 *    sem reordenar chaves, entao qualquer "padronizacao" do lado do aparelho
 *    daria assinatura diferente para o mesmo conteudo.
 * 2. O espelho aberto do envelope e ignorado. Ele existe para uma pagina estatica
 *    mostrar versao sem rodar verificacao; se o app lesse dele, um arquivo
 *    adulterado mandaria no que a tela mostra e ate no que se baixa, sem que a
 *    assinatura tivesse sido tocada. O instrumento de bancada prova isso
 *    trocando o espelho e exigindo que o manifesto conferido nao mude.
 * 3. `key_id` e informativo. A chave que confere e a embutida no app; um campo
 *    nao assinado jamais escolhe com qual chave verificar, porque escolher a
 *    chave pela mensagem e a mesma coisa que nao escolher nenhuma.
 *
 * Limites: corpo ate 64 KiB (o mesmo teto do canal do Gaspar). Um manifesto
 * legitimo ocupa algumas centenas de bytes, e o teto transforma um ataque de
 * memoria em uma recusa com nome.
 */
public final class VerificadorDeCanal {

    /** Teto do corpo que o canal devolve, em bytes. */
    public static final int LIMITE_CORPO_MANIFESTO = 64 * 1024;

    private final PublicKey chave;

    public VerificadorDeCanal(PublicKey chave) {
        if (chave == null) {
            throw new IllegalArgumentException("a chave publica do canal nao pode ser nula");
        }
        this.chave = chave;
    }

    /** O verificador do aplicativo, com a chave que esta embutida no pacote. */
    public static VerificadorDeCanal doApp() {
        return new VerificadorDeCanal(ChaveDoCanal.chavePublicaDoApp());
    }

    /**
     * Byte cru do canal para manifesto conferido. Qualquer falha aqui e
     * {@link RecusaCanal} com motivo legivel: o chamador nao deve tentar
     * "aproveitar o que deu".
     */
    public ManifestoEco verificarManifesto(byte[] corpo) {
        if (corpo == null || corpo.length == 0) {
            throw new RecusaCanal("o canal nao devolveu nada");
        }
        if (corpo.length > LIMITE_CORPO_MANIFESTO) {
            throw new RecusaCanal("o manifesto veio grande demais (" + corpo.length
                    + " bytes, teto " + LIMITE_CORPO_MANIFESTO + ")");
        }
        Object raiz;
        try {
            raiz = LeitorJson.ler(new String(corpo, StandardCharsets.UTF_8));
        } catch (RecusaCanal e) {
            throw new RecusaCanal("o que o canal devolveu nao e JSON: " + e.getMessage(), e.campo());
        }
        if (!(raiz instanceof Map)) {
            throw new RecusaCanal("o envelope do canal nao e um objeto JSON");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> envelope = (Map<String, Object>) raiz;
        byte[] payload = base64(exigirTexto(envelope, "payload"), "payload");
        byte[] assinatura = base64(exigirTexto(envelope, "signature"), "signature");
        if (!confere(assinatura, payload)) {
            throw new RecusaCanal("a assinatura do manifesto nao confere com a chave da casa", "signature");
        }
        return ManifestoEco.dePayloadAssinado(payload);
    }

    /**
     * A identificacao da chave, para a tela de suporte ("qual chave assinou
     * isso?"). Nao participa da verificacao: ver o comentario de classe,
     * regra 3.
     */
    public String chaveIdDoEnvelope(byte[] corpo) {
        try {
            Object raiz = LeitorJson.ler(new String(corpo, StandardCharsets.UTF_8));
            if (raiz instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> envelope = (Map<String, Object>) raiz;
                Object valor = envelope.get("key_id");
                return valor instanceof String ? (String) valor : "";
            }
        } catch (RecusaCanal e) {
            return "";
        }
        return "";
    }

    // ------------------------------------------------------------------ interno

    private boolean confere(byte[] assinatura, byte[] payload) {
        try {
            Signature verificacao = Signature.getInstance(ChaveDoCanal.ALGORITMO);
            verificacao.initVerify(chave);
            verificacao.update(payload);
            return verificacao.verify(assinatura);
        } catch (GeneralSecurityException e) {
            // NoSuchAlgorithmException (aparelho sem Ed25519) e SignatureException
            // (assinatura com tamanho errado) dao o mesmo fim: nada aproveitado.
            throw new RecusaCanal("nao deu para conferir a assinatura (" + e.getClass().getSimpleName()
                    + ": " + e.getMessage() + ")", "signature");
        }
    }

    private static String exigirTexto(Map<String, Object> mapa, String nome) {
        Object valor = mapa.get(nome);
        if (valor == null) {
            throw new RecusaCanal("envelope sem o campo que carrega a promessa", nome);
        }
        if (!(valor instanceof String)) {
            throw new RecusaCanal("envelope com campo esperado em texto", nome);
        }
        return ((String) valor).trim();
    }

    /**
     * Base64 rigoroso: caractere fora do alfabeto, ou resto no fim, e recusa. A
     * leitura e do {@link DescodificadorBase64} desta casa, nao do
     * {@code java.util.Base64}, que so existe da API 26 para cima.
     */
    private static byte[] base64(String valor, String campo) {
        if (valor.length() == 0) {
            throw new RecusaCanal("campo vazio no envelope", campo);
        }
        try {
            return DescodificadorBase64.decodificar(valor);
        } catch (IllegalArgumentException e) {
            throw new RecusaCanal("campo do envelope nao e base64", campo);
        }
    }
}
