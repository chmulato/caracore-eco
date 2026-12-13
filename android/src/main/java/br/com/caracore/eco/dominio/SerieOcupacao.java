// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Serie de ocupacao N(t) reconstruida a partir dos intervalos de sessao, sem
 * amostragem periodica. Como a contagem so muda em evento de entrada ou saida,
 * a funcao e degrau e a integral e exata: nao existe erro de discretizacao para
 * discutir depois.
 *
 * E daqui que sai o inventario medio (holdup/WIP) do turno, o pico de ocupacao
 * do grafico e a conferencia da lei dos pequenos processos, N = vazao x tempo
 * de residencia, que e o triangulo citado no TCC (throughput, holdup e residence
 * time) escrito em numero.
 */
public final class SerieOcupacao {

    public static final class Ponto {
        public final long em;
        public final int presentes;

        Ponto(long em, int presentes) {
            this.em = em;
            this.presentes = presentes;
        }

        @Override
        public String toString() {
            return em + "=" + presentes;
        }
    }

    private final long inicio;
    private final long fim;
    private final long[] limites;
    private final int[] contagens;
    private final long integralPessoaMs;

    private SerieOcupacao(long inicio, long fim, long[] limites, int[] contagens, long integralPessoaMs) {
        this.inicio = inicio;
        this.fim = fim;
        this.limites = limites;
        this.contagens = contagens;
        this.integralPessoaMs = integralPessoaMs;
    }

    /**
     * Sessoes abertas contam ate o fim da janela; invalidas nunca entram; as
     * demais usam o intervalo real de permanencia.
     */
    public static SerieOcupacao de(List<Sessao> sessoes, long inicio, long fim) {
        if (fim <= inicio) {
            throw new IllegalArgumentException("janela vazia: " + inicio + ".." + fim);
        }
        List<long[]> intervalos = new ArrayList<long[]>();
        List<Long> marcos = new ArrayList<Long>();
        marcos.add(inicio);
        marcos.add(fim);
        for (Sessao s : sessoes) {
            if (s.estado() == EstadoSessao.INVALIDA) {
                continue;
            }
            long comeco = Math.max(inicio, s.entradaEm());
            long termino = s.estaFechada() ? Math.min(fim, s.saidaEm()) : fim;
            if (termino <= comeco) {
                continue;
            }
            intervalos.add(new long[] { comeco, termino });
            marcos.add(comeco);
            marcos.add(termino);
        }
        Collections.sort(marcos);
        List<Long> unicos = new ArrayList<Long>();
        for (Long m : marcos) {
            if (unicos.isEmpty() || !unicos.get(unicos.size() - 1).equals(m)) {
                unicos.add(m);
            }
        }
        long[] limites = new long[unicos.size()];
        for (int i = 0; i < unicos.size(); i++) {
            limites[i] = unicos.get(i);
        }
        int[] contagens = new int[Math.max(0, limites.length - 1)];
        long integral = 0L;
        for (int i = 0; i < contagens.length; i++) {
            long meio = limites[i] + (limites[i + 1] - limites[i]) / 2L;
            int n = 0;
            for (long[] intervalo : intervalos) {
                if (intervalo[0] <= meio && meio < intervalo[1]) {
                    n++;
                }
            }
            contagens[i] = n;
            integral += (long) n * (limites[i + 1] - limites[i]);
        }
        return new SerieOcupacao(inicio, fim, limites, contagens, integral);
    }

    /** Inventario medio do periodo (holdup/WIP). */
    public double media() {
        long duracao = fim - inicio;
        return duracao <= 0L ? 0.0 : (double) integralPessoaMs / (double) duracao;
    }

    /** Pessoa·minuto atendidos no periodo: a area sob a curva. */
    public long integralPessoaMs() {
        return integralPessoaMs;
    }

    public int pico() {
        int max = 0;
        for (int n : contagens) {
            max = Math.max(max, n);
        }
        return max;
    }

    public long inicio() {
        return inicio;
    }

    public long fim() {
        return fim;
    }

    /** Numero de degraus da serie. E a quantidade de eventos que mudaram a sala. */
    public int degraus() {
        return contagens.length;
    }

    /**
     * Devolve no maximo `maxPontos` amostras equiespacadas para plotar sem
     * encher a tela de degrau. A media e a integral continuam as exatas.
     */
    public List<Ponto> paraPlotar(int maxPontos) {
        List<Ponto> pontos = new ArrayList<Ponto>();
        if (contagens.length == 0 || maxPontos <= 0) {
            return pontos;
        }
        if (contagens.length <= maxPontos) {
            for (int i = 0; i < contagens.length; i++) {
                pontos.add(new Ponto(limites[i], contagens[i]));
            }
            pontos.add(new Ponto(limites[limites.length - 1], contagens[contagens.length - 1]));
            return pontos;
        }
        for (int i = 0; i <= maxPontos; i++) {
            long instante = inicio + (fim - inicio) * i / maxPontos;
            pontos.add(new Ponto(instante, contagemEm(instante)));
        }
        return pontos;
    }

    public int contagemEm(long instante) {
        if (instante < inicio || instante >= fim) {
            return 0;
        }
        for (int i = 0; i < contagens.length; i++) {
            if (instante >= limites[i] && instante < limites[i + 1]) {
                return contagens[i];
            }
        }
        return 0;
    }

    @Override
    public String toString() {
        return "SerieOcupacao{" + inicio + ".." + fim + " degraus=" + contagens.length + " media="
                + String.format("%.2f", media()) + " pico=" + pico() + "}";
    }
}
