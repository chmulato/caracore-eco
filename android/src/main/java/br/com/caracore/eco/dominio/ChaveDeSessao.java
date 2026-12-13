// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * Pseudonimo deterministico de um identificador de presenca. O valor bruto nao e
 * guardado em lugar nenhum: so a digestao de 64 digitos hexadecimais identifica a
 * sessao aberta no banco de cobertura.
 *
 * A variante com nome da fonte existe porque a mesma estacao pode ser vista por dois
 * caminhos de leitura. Sem o dominio, os dois escreveriam na mesma linha de presenca
 * aberta e um dos dois apagaria o outro.
 */
public final class ChaveDeSessao {

    private ChaveDeSessao() {
    }

    /**
     * Calculo usado desde a versao 3 do banco de cobertura. Nao trocar: as linhas
     * ja gravadas em aparelho instalado apontam para este valor.
     */
    public static String pseudonimo(String identificador) {
        return hexadecimal(identificador.getBytes(StandardCharsets.UTF_8));
    }

    /** Pseudonimo por fonte: Bluetooth e Wi-Fi nunca ocupam a mesma chave. */
    public static String pseudonimo(String fonte, String identificador) {
        return hexadecimal((fonte + "\u0000" + identificador).getBytes(StandardCharsets.UTF_8));
    }

    private static String hexadecimal(byte[] dados) {
        try {
            byte[] valor = MessageDigest.getInstance("SHA-256").digest(dados);
            StringBuilder texto = new StringBuilder(valor.length * 2);
            for (byte digito : valor) {
                texto.append(String.format(Locale.ROOT, "%02x", digito & 0xff));
            }
            return texto.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponivel", e);
        }
    }
}
