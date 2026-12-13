// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Leitor de JSON pequeno e exigente, so para o manifesto do canal.
 *
 * Por que existe em vez de virar dependencia de terceiros: o pacote do Eco ainda
 * nao tem Gradle, e um parser externo entraria no caminho critico de seguranca
 * -- e o que ele le e o arquivo que diz qual binario instalar. Aqui o codigo e
 * curto, roda na bancada com o mesmo bytecode do aparelho e cada regra de recusa
 * pode ser provada. Nada de reflection, nada de "aceita e a tela ve".
 *
 * O que ele exige, e por que cada exigencia esta aqui:
 * - profundidade e numero de nos limitados: um corpo montado para esgotar
 *   memoria nao chega perto do que um manifesto legitimo ocupa;
 * - chave repetida e recusada: dois "versionCode" no mesmo objeto sao duas
 *   promessas diferentes, e "o ultimo ganha" e exatamente a regra em que um
 *   ataque de reescrita conta;
 * - numero e guardado como o texto que veio, nao como double: versionCode e
 *   sizeBytes sao inteiros exatos, e passa-los por double abriria porta para um
 *   valor grande virar outro sem ninguem reclamar;
 * - caractere de controle dentro de texto e escape invalido sao recusados: o que
 *   nao e JSON valido nao pode virar string com caracter invisivel;
 * - o que sobrar depois do valor e recusado: dois documentos colados nao sao um
 *   manifesto.
 *
 * Nao e um parser de uso geral e nao pretende ser: le o formato que o documento
 * docs/01 descreve, e o instrumento da bancada prova as recusas.
 */
public final class LeitorJson {

    /** Profundidade maxima de objeto dentro de objeto. */
    public static final int PROFUNDIDADE_MAXIMA = 8;

    /** Numero maximo de nos do documento inteiro. */
    public static final int NOS_MAXIMOS = 4096;

    /**
     * Um numero, guardado como veio. {@link #comoInteiro()} e o unico caminho
     * para inteiro: fracao, expoente ou estouro viram recusa nomeada.
     */
    public static final class Numero {

        private final String token;
        private final boolean temFracao;
        private final boolean temExpoente;

        Numero(String token, boolean temFracao, boolean temExpoente) {
            this.token = token;
            this.temFracao = temFracao;
            this.temExpoente = temExpoente;
        }

        public String texto() {
            return token;
        }

        /** Long exato, ou recusa. Nunca arredonda, nunca corta. */
        public long comoInteiro() {
            if (temFracao || temExpoente) {
                throw new RecusaCanal("numero com fracao ou expoente onde se esperava inteiro", token);
            }
            try {
                return Long.parseLong(token);
            } catch (NumberFormatException e) {
                throw new RecusaCanal("inteiro fora do intervalo que o Eco guarda", token);
            }
        }

        /** Inteiro pequeno (codigo de versao), com a mesma exigencia de exatidao. */
        public int comoCodigo() {
            long valor = comoInteiro();
            if (valor < 0L || valor > Integer.MAX_VALUE) {
                throw new RecusaCanal("codigo de versao fora do intervalo que o Android aceita", token);
            }
            return (int) valor;
        }

        @Override
        public String toString() {
            return token;
        }
    }

    private final String texto;
    private int pos;
    private int nos;

    private LeitorJson(String texto) {
        this.texto = texto;
    }

    /** Le o documento e devolve mapa, lista, String, Boolean, null ou {@link Numero}. */
    public static Object ler(String corpo) {
        if (corpo == null) {
            throw new RecusaCanal("corpo vazio");
        }
        LeitorJson leitor = new LeitorJson(corpo);
        Object valor = leitor.valor(0);
        leitor.espirar();
        if (leitor.pos < leitor.texto.length()) {
            throw new RecusaCanal("sobrou texto depois do documento JSON",
                    leitor.texto.substring(leitor.pos, Math.min(leitor.texto.length(), leitor.pos + 12)));
        }
        return valor;
    }

    // ------------------------------------------------------------------ interno

    private Object valor(int profundidade) {
        if (profundidade > PROFUNDIDADE_MAXIMA) {
            throw new RecusaCanal("documento mais profundo do que o manifesto do canal permite");
        }
        if (++nos > NOS_MAXIMOS) {
            throw new RecusaCanal("documento com mais nos do que o manifesto do canal permite");
        }
        espirar();
        char c = atual();
        switch (c) {
            case '{':
                return objeto(profundidade);
            case '[':
                return array(profundidade);
            case '"':
                return cadena();
            case 't':
                return literal("true", Boolean.TRUE);
            case 'f':
                return literal("false", Boolean.FALSE);
            case 'n':
                return literal("null", null);
            default:
                if (c == '-' || (c >= '0' && c <= '9')) {
                    return numero();
                }
                throw new RecusaCanal("comeco de valor que nao e JSON", String.valueOf(c));
        }
    }

    private Map<String, Object> objeto(int profundidade) {
        LinkedHashMap<String, Object> mapa = new LinkedHashMap<String, Object>();
        pos++;
        espirar();
        if (atual() == '}') {
            pos++;
            return mapa;
        }
        while (true) {
            espirar();
            if (atual() != '"') {
                throw new RecusaCanal("nome de campo sem aspas", String.valueOf(atual()));
            }
            String chave = cadena();
            espirar();
            if (atual() != ':') {
                throw new RecusaCanal("campo sem dois-pontos", chave);
            }
            pos++;
            if (mapa.containsKey(chave)) {
                throw new RecusaCanal("campo repetido no mesmo objeto", chave);
            }
            mapa.put(chave, valor(profundidade + 1));
            espirar();
            char depois = atual();
            if (depois == ',') {
                pos++;
                continue;
            }
            if (depois == '}') {
                pos++;
                return mapa;
            }
            throw new RecusaCanal("objeto sem virgula nem chave de fechamento", String.valueOf(depois));
        }
    }

    private List<Object> array(int profundidade) {
        ArrayList<Object> lista = new ArrayList<Object>();
        pos++;
        espirar();
        if (atual() == ']') {
            pos++;
            return lista;
        }
        while (true) {
            lista.add(valor(profundidade + 1));
            espirar();
            char depois = atual();
            if (depois == ',') {
                pos++;
                continue;
            }
            if (depois == ']') {
                pos++;
                return lista;
            }
            throw new RecusaCanal("lista sem virgula nem fechamento", String.valueOf(depois));
        }
    }

    private String cadena() {
        StringBuilder sb = new StringBuilder();
        pos++;
        while (true) {
            if (pos >= texto.length()) {
                throw new RecusaCanal("texto sem aspas de fechamento");
            }
            char c = texto.charAt(pos++);
            if (c == '"') {
                return sb.toString();
            }
            if (c < 0x20) {
                throw new RecusaCanal("caractere de controle dentro de texto", "0x"
                        + Integer.toHexString(c));
            }
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            if (pos >= texto.length()) {
                throw new RecusaCanal("escape no fim do documento");
            }
            char e = texto.charAt(pos++);
            switch (e) {
                case '"':
                    sb.append('"');
                    break;
                case '\\':
                    sb.append('\\');
                    break;
                case '/':
                    sb.append('/');
                    break;
                case 'b':
                    sb.append('\b');
                    break;
                case 'f':
                    sb.append('\f');
                    break;
                case 'n':
                    sb.append('\n');
                    break;
                case 'r':
                    sb.append('\r');
                    break;
                case 't':
                    sb.append('\t');
                    break;
                case 'u':
                    sb.append(unicode());
                    break;
                default:
                    throw new RecusaCanal("escape que nao existe em JSON", String.valueOf(e));
            }
        }
    }

    private char unicode() {
        if (pos + 4 > texto.length()) {
            throw new RecusaCanal("escape unicode cortado");
        }
        int valor = 0;
        for (int i = 0; i < 4; i++) {
            int d = Character.digit(texto.charAt(pos + i), 16);
            if (d < 0) {
                throw new RecusaCanal("escape unicode com letra que nao e hexadecimal",
                        texto.substring(pos, pos + 4));
            }
            valor = valor * 16 + d;
        }
        pos += 4;
        return (char) valor;
    }

    private Object literal(String esperado, Object valor) {
        if (!texto.startsWith(esperado, pos)) {
            throw new RecusaCanal("palavra reservada escrita errado", esperado);
        }
        pos += esperado.length();
        return valor;
    }

    private Object numero() {
        int inicio = pos;
        if (atual() == '-') {
            pos++;
        }
        if (atual() == '0') {
            pos++;
            if (pos < texto.length() && Character.isDigit(texto.charAt(pos))) {
                throw new RecusaCanal("numero com zero a esquerda", texto.substring(inicio, pos + 1));
            }
        } else {
            digitos();
        }
        boolean fracao = false;
        boolean expoente = false;
        if (pos < texto.length() && texto.charAt(pos) == '.') {
            fracao = true;
            pos++;
            digitos();
        }
        if (pos < texto.length() && (texto.charAt(pos) == 'e' || texto.charAt(pos) == 'E')) {
            expoente = true;
            pos++;
            if (pos < texto.length() && (texto.charAt(pos) == '+' || texto.charAt(pos) == '-')) {
                pos++;
            }
            digitos();
        }
        return new Numero(texto.substring(inicio, pos), fracao, expoente);
    }

    private void digitos() {
        int inicio = pos;
        while (pos < texto.length() && Character.isDigit(texto.charAt(pos))) {
            pos++;
        }
        if (pos == inicio) {
            throw new RecusaCanal("numero sem digito", texto.substring(inicio, Math.min(texto.length(),
                    inicio + 8)));
        }
    }

    private void espirar() {
        while (pos < texto.length()) {
            char c = texto.charAt(pos);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                pos++;
                continue;
            }
            if (c < 0x20) {
                throw new RecusaCanal("caractere de controle fora de texto", "0x" + Integer.toHexString(c));
            }
            return;
        }
    }

    private char atual() {
        if (pos >= texto.length()) {
            fim();
        }
        return texto.charAt(pos);
    }

    private void fim() {
        throw new RecusaCanal("documento cortado no meio");
    }
}
