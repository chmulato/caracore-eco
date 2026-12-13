// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A sugestao que a sonda de ruido ambiente devolve para uma fonte: os numeros propostos, de onde cada
 * um saiu e o grau de confianca neles.
 *
 * Isto e um objeto inerte de proposito. Ele nao grava, nao avisa ninguem e nao tem botao -- quem
 * decide e a loja, que aceita, ajusta ou descarta. A sonda calcula, esta classe guarda, e a camada de
 * dados escreve quando a loja apertar "usar estes numeros". Se a sugestao ja viesse gravada, a tela
 * nao teria o que descartar.
 *
 * Cada numero vem acompanhado da medida que o gerou ({@link Medicoes}) porque um limiar sem origem e
 * a mesma coisa que um chute bem formatado: a loja nao tem como saber se a casa estava vazia quando a
 * sonda olhou, e aceitaria um teto de ruido medido as onze da noite numa rua deserta.
 *
 * A recusa tambem e uma sugestao com resposta: {@link #utilizavel()} falso e {@link #motivo()} uma
 * frase de balcao dizendo o que falta. Assim a tela tem uma coisa so para mostrar nos dois casos, em
 * vez de adivinhar se lista vazia significa "ruido baixo" ou "sonda mal iniciada".
 */
public final class SugestaoDePerfil {

    /** O quanto a casa confia nos numeros propostos. */
    public enum Confiabilidade {
        /** Margem confortavel, amostras de sobra: pode usar sem medo. */
        ALTA,
        /** Passa, mas com folga apertada: a loja deveria medir de novo depois de um dia de movimento. */
        RASOADA,
        /** Cruza as nuvens ou tem pouca amostra: funciona mal, vale conferir o posicionamento. */
        APERTADA,
        /** A sonda nao tem como sugerir: nada aqui pode ser gravado. */
        RECUSADA
    }

    /** O que foi medido antes de calcular qualquer limiar. */
    public static final class Medicoes {
        private final int amostrasDentro;
        private final int amostrasFora;
        private final long janelaMs;
        private final long intervaloMedioMs;
        private final long maiorIntervaloDentroMs;
        private final int margemDb;

        Medicoes(int amostrasDentro, int amostrasFora, long janelaMs, long intervaloMedioMs,
                long maiorIntervaloDentroMs, int margemDb) {
            this.amostrasDentro = amostrasDentro;
            this.amostrasFora = amostrasFora;
            this.janelaMs = janelaMs;
            this.intervaloMedioMs = intervaloMedioMs;
            this.maiorIntervaloDentroMs = maiorIntervaloDentroMs;
            this.margemDb = margemDb;
        }

        /** Amostras colhidas com a unidade no ponto de presenca. */
        public int amostrasDentro() {
            return amostrasDentro;
        }

        /** Amostras colhidas com a unidade fora, no ponto de saida. */
        public int amostrasFora() {
            return amostrasFora;
        }

        /** Quanto tempo a janela de sondagem ficou aberta de verdade. */
        public long janelaMs() {
            return janelaMs;
        }

        /** De quanto em quanto tempo a fonte respondeu no ponto de presenca. */
        public long intervaloMedioMs() {
            return intervaloMedioMs;
        }

        /** O maior buraco de silencio ja visto com a unidade presente: e ele que a janela precisa cobrir. */
        public long maiorIntervaloDentroMs() {
            return maiorIntervaloDentroMs;
        }

        /** Folga entre as duas nuvens, em dB. */
        public int margemDb() {
            return margemDb;
        }

        @Override
        public String toString() {
            return "Medicoes{dentro=" + amostrasDentro + " fora=" + amostrasFora + " janela=" + janelaMs
                    + "ms medio=" + intervaloMedioMs + "ms buraco=" + maiorIntervaloDentroMs + "ms margem="
                    + margemDb + "dB}";
        }
    }

    private final FonteDeCalibragem fonte;
    private final Confiabilidade confiabilidade;
    private final Map<PerfilDeCalibragem.Chave, Long> proposta;
    private final Medicoes medicoes;
    private final String motivo;

    private SugestaoDePerfil(FonteDeCalibragem fonte, Confiabilidade confiabilidade,
            Map<PerfilDeCalibragem.Chave, Long> proposta, Medicoes medicoes, String motivo) {
        this.fonte = fonte;
        this.confiabilidade = confiabilidade;
        this.proposta = Collections.unmodifiableMap(new LinkedHashMap<PerfilDeCalibragem.Chave, Long>(proposta));
        this.medicoes = medicoes;
        this.motivo = motivo;
    }

    /**
     * A sonda nao tem como sugerir: nada de numero, apenas a frase que diz o que falta.
     *
     * @param medicoes o que foi coletado ate aqui; null quando nem a janela abriu
     */
    public static SugestaoDePerfil recusada(FonteDeCalibragem fonte, String motivo, Medicoes medicoes) {
        return new SugestaoDePerfil(fonte, Confiabilidade.RECUSADA,
                Collections.<PerfilDeCalibragem.Chave, Long>emptyMap(), medicoes, motivo);
    }

    /**
     * A sugestao completa, ja com os numeros que passaram pela mesma conferencia de ordem que a
     * escrita passa.
     */
    public static SugestaoDePerfil de(FonteDeCalibragem fonte, Confiabilidade confiabilidade,
            Map<PerfilDeCalibragem.Chave, Long> proposta, Medicoes medicoes, String motivo) {
        return new SugestaoDePerfil(fonte, confiabilidade, proposta, medicoes, motivo);
    }

    /** Monta as medidas num lugar so, para a sonda nao repetir seis argumentos. */
    public static Medicoes medir(int amostrasDentro, int amostrasFora, long janelaMs, long intervaloMedioMs,
            long maiorIntervaloDentroMs, int margemDb) {
        return new Medicoes(amostrasDentro, amostrasFora, janelaMs, intervaloMedioMs, maiorIntervaloDentroMs,
                margemDb);
    }

    public FonteDeCalibragem fonte() {
        return fonte;
    }

    public Confiabilidade confiabilidade() {
        return confiabilidade;
    }

    /** Os numeros propostos, na ordem em que a tela os mostra. Vazio numa recusa. */
    public Map<PerfilDeCalibragem.Chave, Long> proposta() {
        return proposta;
    }

    /**
     * As medidas que geraram a conta. Null quando a conta de histerese nunca rodou: sem margem medida,
     * nao ha o que mostrar, e inventar zeros faria a tela anunciar uma sondagem que nao aconteceu.
     */
    public Medicoes medicoes() {
        return medicoes;
    }

    /** Por que estes numeros, ou por que nao ha numeros. Nunca vazio. */
    public String motivo() {
        return motivo;
    }

    /** A loja pode usar? Recusa nao e sugestao timida, e ausencia de sugestao. */
    public boolean utilizavel() {
        return confiabilidade != Confiabilidade.RECUSADA;
    }

    /** A confianca em palavras que a loja le, para o rotulo do cartao. */
    public String confiancaDeBalcao() {
        switch (confiabilidade) {
            case ALTA:
                return "folga de sobra entre os dois pontos";
            case RASOADA:
                return "funciona, mas sem folga para o ruido do recinto";
            case APERTADA:
                return "os dois pontos se cruzam: as saidas vao demorar";
            default:
                return "a sonda nao chegou a sugerir";
        }
    }

    /**
     * As chaves de disco com os numeros propostos, prontas para o mesmo caminho que a alavanca manual
     * usa. So as chaves que a fonte tem: recusa nao escreve nada.
     */
    public Map<String, String> paraChaves() {
        Map<String, String> chaves = new LinkedHashMap<String, String>();
        for (Map.Entry<PerfilDeCalibragem.Chave, Long> entrada : proposta.entrySet()) {
            chaves.put(PerfilDeCalibragem.chaveDeDisco(fonte, entrada.getKey()),
                    String.valueOf(entrada.getValue().longValue()));
        }
        return chaves;
    }

    /**
     * A foto da sondagem: os mesmos numeros sob o prefixo de sondagem, mais quando rodou e com que confianca.
     *
     * Guardar a foto e o que permite a loja fechar a tela com a sugestao de pe e voltar no dia seguinte para
     * aceitar, ajustar ou descartar. Ela nunca muda a contagem sozinha -- o numero vigente mora em
     * {@code perfil_}, e quem escreve la e a decisao da loja.
     */
    public Map<String, String> paraChavesDeSondagem(long instanteMs) {
        Map<String, String> chaves = new LinkedHashMap<String, String>();
        if (confiabilidade == Confiabilidade.RECUSADA) {
            return chaves;
        }
        for (Map.Entry<PerfilDeCalibragem.Chave, Long> entrada : proposta.entrySet()) {
            chaves.put(PerfilDeCalibragem.chaveDeSondagem(fonte, entrada.getKey()),
                    String.valueOf(entrada.getValue().longValue()));
        }
        chaves.put(PerfilDeCalibragem.chaveDeSondagem(fonte, PerfilDeCalibragem.SUFIXO_INSTANTE),
                String.valueOf(instanteMs));
        chaves.put(PerfilDeCalibragem.chaveDeSondagem(fonte, PerfilDeCalibragem.SUFIXO_CONFIABILIDADE),
                confiabilidade.name());
        return chaves;
    }

    /** Os dias da foto: quantas amostras, quanta janela e quanta folga a sonda viu. */
    public Map<String, String> medidasComoTexto() {
        Map<String, String> texto = new LinkedHashMap<String, String>();
        if (medicoes == null) {
            return texto;
        }
        texto.put("dentro", String.valueOf(medicoes.amostrasDentro()));
        texto.put("fora", String.valueOf(medicoes.amostrasFora()));
        texto.put("janelaMs", String.valueOf(medicoes.janelaMs()));
        texto.put("intervaloMedioMs", String.valueOf(medicoes.intervaloMedioMs()));
        texto.put("maiorIntervaloMs", String.valueOf(medicoes.maiorIntervaloDentroMs()));
        texto.put("margemDb", String.valueOf(medicoes.margemDb()));
        return texto;
    }

    @Override
    public String toString() {
        return "SugestaoDePerfil{" + fonte.chave() + " " + confiabilidade + " " + proposta + " -- " + motivo + "}";
    }
}
