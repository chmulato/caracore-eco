// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Sintonia de limiares a partir de amostras reais etiquetadas. E a resposta para
 * a pergunta que todo instalador faz: "-68 dBm e bom pro meu ponto de leitura?".
 *
 * Metodo: o operador encosta a tag no leitor (marco DENTRO) e a leva para o
 * corredor de saida (marco FORA). O app entao propoe:
 * - limiar de entrada = percentil 10 das amostras de dentro, nunca acima de 1 dB
 *   do pior sample de dentro, para nao cortar presenca legitima;
 * - limiar de saida = percentil 90 das amostras de fora, exatamente como medido;
 * - margem = distancia entre as duas nuvens. Margem abaixo de 6 dB e o que a
 *   casa recusa, porque o disparador passa a oscilar com o proprio ruido.
 */
public final class SintoniaRssi {

    public static final int MARGEM_MINIMA_DB = 6;
    public static final int MARGEM_CONFORTAVEL_DB = 12;

    public static final class Sugestao {
        public final int rssiEntrada;
        public final int rssiSaida;
        public final int margemDb;
        public final int amostrasDentro;
        public final int amostrasFora;
        public final boolean utilizavel;
        public final String motivo;

        Sugestao(int rssiEntrada, int rssiSaida, int margemDb, int amostrasDentro, int amostrasFora,
                boolean utilizavel, String motivo) {
            this.rssiEntrada = rssiEntrada;
            this.rssiSaida = rssiSaida;
            this.margemDb = margemDb;
            this.amostrasDentro = amostrasDentro;
            this.amostrasFora = amostrasFora;
            this.utilizavel = utilizavel;
            this.motivo = motivo;
        }

        @Override
        public String toString() {
            return "Sugestao{entrada=" + rssiEntrada + " saida=" + rssiSaida + " margem=" + margemDb
                    + "dB dentro=" + amostrasDentro + " fora=" + amostrasFora + (utilizavel ? " ok"
                            : " REPROVADA: " + motivo) + "}";
        }
    }

    private SintoniaRssi() {
    }

    /**
     * @param dentro amostras medidas com a tag no lugar de presenca
     * @param fora   amostras medidas no ponto de saida (corredor/porta)
     */
    public static Sugestao sugerir(int[] dentro, int[] fora) {
        if (dentro == null || dentro.length < 5 || fora == null || fora.length < 5) {
            return new Sugestao(0, 0, 0, dentro == null ? 0 : dentro.length, fora == null ? 0 : fora.length, false,
                    "menos de 5 amostras em algum dos marcadores; rode a sintonia de novo");
        }
        List<Integer> ordenadosDentro = ordenar(dentro);
        List<Integer> ordenadosFora = ordenar(fora);
        int p10Dentro = (int) Math.round(percentil(ordenadosDentro, 0.10));
        int p90Fora = (int) Math.round(percentil(ordenadosFora, 0.90));
        int teto = Collections.min(ordenadosDentro) + 1;
        int rssiEntrada = Math.min(p10Dentro, teto);
        // O limiar de saida e o que foi medido, nao o que precisaria para a conta
        // fechar. Fabricar margem empurrando o limiar para baixo esconderia uma
        // instalacao ruim atras de um numero bonito, e a tela de sintonia existe
        // justamente para nao deixar salvar uma instalacao ruim.
        int rssiSaida = p90Fora;
        int margem = rssiEntrada - rssiSaida;

        boolean invertida = rssiSaida >= rssiEntrada;
        boolean sobreposicao = Collections.max(ordenadosFora) >= Collections.min(ordenadosDentro);
        String motivo = "";
        if (invertida) {
            motivo = "histerese invertida: o ponto de saida mede mais forte (" + rssiSaida + " dBm) que o de "
                    + "entrada (" + rssiEntrada + " dBm). Confira qual dos dois marcadores e qual";
        } else if (margem < MARGEM_MINIMA_DB) {
            motivo = "as duas posicoes tem o mesmo sinal (" + margem + " dB de margem): nem histerese que "
                    + "segure. Aumente a distancia do marcador FORA ou troque o ponto de leitura";
        } else if (sobreposicao) {
            motivo = "nuvens se cruzam (" + margem + " dB de margem): funciona, mas com saidas lentas";
        } else if (margem < MARGEM_CONFORTAVEL_DB) {
            motivo = "margem apertada (" + margem + " dB): funciona, mas sem folga para o ruido do recinto";
        }
        boolean utilizavel = margem >= MARGEM_MINIMA_DB;
        return new Sugestao(rssiEntrada, rssiSaida, margem, dentro.length, fora.length, utilizavel, motivo);
    }

    /** Quantas amostras de dentro cairiam na banda morta: o custo da banda escolhida. */
    public static int amostrasNaBandaMorta(int[] dentro, int rssiEntrada, int rssiSaida) {
        int n = 0;
        for (int rssi : dentro) {
            if (rssi < rssiEntrada && rssi >= rssiSaida) {
                n++;
            }
        }
        return n;
    }

    /**
     * Simula a decisao de histerese sobre uma trilha real de RSSI. Serve para
     * responder "com esses limiares, essa trilha daria uma saida falsa?" antes
     * de posicionar a unidade no recinto.
     */
    public static String relatorioDeTrilha(int[] trilha, int intervaloMs, ZonaConfig zona) {
        RastreadorPresenca r = new RastreadorPresenca("TRILHA", zona);
        long base = 1_700_000_000_000L;
        List<Transicao> geradas = new ArrayList<Transicao>();
        for (int i = 0; i < trilha.length; i++) {
            long instante = base + (long) i * intervaloMs;
            geradas.addAll(r.registrar(Leitura.ble("TRILHA", zona.codigo(), trilha[i], instante, "bancada")));
            geradas.addAll(r.inspecionarTempo(instante));
        }
        StringBuilder sb = new StringBuilder();
        sb.append("trilha: ").append(trilha.length).append(" amostras de ").append(intervaloMs)
                .append(" ms, zona ").append(zona.codigo()).append('\n');
        if (geradas.isEmpty()) {
            sb.append("nenhuma transicao: o detector ficou quieto\n");
        }
        for (Transicao t : geradas) {
            sb.append("  ").append(FormatadorTempo.deHora(t.instanteDecisao())).append(" ").append(t).append('\n');
        }
        return sb.toString();
    }

    private static List<Integer> ordenar(int[] valores) {
        int[] copia = valores.clone();
        Arrays.sort(copia);
        List<Integer> lista = new ArrayList<Integer>(copia.length);
        for (int v : copia) {
            lista.add(v);
        }
        return lista;
    }

    private static double percentil(List<Integer> ordenado, double p) {
        if (ordenado.size() == 1) {
            return ordenado.get(0);
        }
        double posto = (ordenado.size() - 1) * p;
        int inferior = (int) Math.floor(posto);
        int superior = Math.min(inferior + 1, ordenado.size() - 1);
        return ordenado.get(inferior) + (posto - inferior) * (ordenado.get(superior) - ordenado.get(inferior));
    }
}
