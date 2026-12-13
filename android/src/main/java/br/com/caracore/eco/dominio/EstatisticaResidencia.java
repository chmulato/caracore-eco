// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Estatistica do turno. Mesma linguagem do capitulo 4 do TCC, so que do lado da
 * medicao: em vez de sortear tempos de uma distribuicao, o app estima a
 * distribuicao a partir dos tempos medidos.
 *
 * Decisoes registradas aqui, para nao virar lenda urbana:
 * - percentil por interpolacao linear entre postos (R-7, o PERCENTILE.INC do
 *   Excel). O gestor compara com planilha e bate.
 * - desvio padrao amostral (n-1).
 * - sessao atribuida ao turno pelo instante da SAIDA: quem sentou as 14:29 e
 *   levantou as 14:51 foi servido no almoco, e o almoco que da a conta.
 * - sessoes fechadas por inferencia ficam fora da media por padrao, e o
 *   resumo devolve quantas foram excluidas. Se a exclusao muda o numero, o
 *   detector precisa de ajuste, nao a planilha.
 */
public final class EstatisticaResidencia {

    private EstatisticaResidencia() {
    }

    public static ResumoTurno resumo(List<Sessao> sessoes, long inicioTurno, long fimTurno, int capacidade) {
        return medir(sessoes, inicioTurno, fimTurno, capacidade, false);
    }

    public static ResumoTurno resumoInclusiveInferidas(List<Sessao> sessoes, long inicioTurno, long fimTurno,
            int capacidade) {
        return medir(sessoes, inicioTurno, fimTurno, capacidade, true);
    }

    private static ResumoTurno medir(List<Sessao> sessoes, long inicioTurno, long fimTurno, int capacidade,
            boolean incluirInferidas) {
        if (fimTurno <= inicioTurno) {
            throw new IllegalArgumentException("turno vazio: " + inicioTurno + ".." + fimTurno);
        }
        List<Long> duracoes = new ArrayList<Long>();
        List<Long> duracoesObservadas = new ArrayList<Long>();
        List<Long> esperasDeConfirmacao = new ArrayList<Long>();
        int abertasNoFim = 0;
        int excluidasPorInferencia = 0;
        int invalidas = 0;
        int emendas = 0;
        int suspeitas = 0;

        for (Sessao s : sessoes) {
            emendas += s.contadorEmendas();
            if (s.estado() == EstadoSessao.INVALIDA) {
                invalidas++;
                continue;
            }
            if (s.estado() == EstadoSessao.AGUARDANDO_CONFIRMACAO) {
                esperasDeConfirmacao.add(s.duracaoMs(fimTurno));
            }
            if (!s.estaFechada()) {
                if (s.entradaEm() >= inicioTurno && s.entradaEm() < fimTurno) {
                    abertasNoFim++;
                }
                continue;
            }
            if (s.saidaEm() < inicioTurno || s.saidaEm() >= fimTurno) {
                continue;
            }
            if (!incluirInferidas && s.confiancaSaida() == Confianca.INFERIDA) {
                excluidasPorInferencia++;
                continue;
            }
            long duracao = s.duracaoMs(fimTurno);
            if (duracao <= 0L) {
                continue;
            }
            duracoes.add(duracao);
            duracoesObservadas.add(s.duracaoObservadaMs(fimTurno));
            if (s.estaSuspeita(fimTurno)) {
                suspeitas++;
            }
        }

        SerieOcupacao serie = SerieOcupacao.de(sessoes, inicioTurno, fimTurno);
        double horasJanela = (fimTurno - inicioTurno) / 3_600_000.0;
        double vazao = duracoes.size() / horasJanela;
        double mediaMs = media(duracoes);
        double nBarra = serie.media();
        double littleEsperado = vazao * (mediaMs / 3_600_000.0);
        double fatorLittle = littleEsperado <= 0.0 ? 0.0 : nBarra / littleEsperado;

        return new ResumoTurno(duracoes.size(), mediaMs, desvioAmostra(duracoes), minimo(duracoes),
                maximo(duracoes), percentil(duracoes, 0.50), percentil(duracoes, 0.85),
                percentil(duracoes, 0.95), vazao, nBarra, serie.pico(), fatorLittle, capacidade,
                abertasNoFim, excluidasPorInferencia, invalidas, emendas, suspeitas,
                media(duracoesObservadas), media(esperasDeConfirmacao), serie);
    }

    // ------------------------------------------------------------------ operadores estatisticos

    public static double media(List<Long> valores) {
        if (valores.isEmpty()) {
            return 0.0;
        }
        long soma = 0L;
        for (Long v : valores) {
            soma += v;
        }
        return (double) soma / (double) valores.size();
    }

    public static double desvioAmostra(List<Long> valores) {
        int n = valores.size();
        if (n < 2) {
            return 0.0;
        }
        double m = media(valores);
        double soma = 0.0;
        for (Long v : valores) {
            double d = v - m;
            soma += d * d;
        }
        return Math.sqrt(soma / (double) (n - 1));
    }

    public static long minimo(List<Long> valores) {
        long min = Long.MAX_VALUE;
        for (Long v : valores) {
            min = Math.min(min, v);
        }
        return valores.isEmpty() ? 0L : min;
    }

    public static long maximo(List<Long> valores) {
        long max = Long.MIN_VALUE;
        for (Long v : valores) {
            max = Math.max(max, v);
        }
        return valores.isEmpty() ? 0L : max;
    }

    /** Percentil R-7 (interpolacao linear entre postos), em ms. */
    public static double percentil(List<Long> valores, double p) {
        if (valores.isEmpty()) {
            return 0.0;
        }
        if (valores.size() == 1) {
            return valores.get(0);
        }
        long[] ordenado = new long[valores.size()];
        for (int i = 0; i < valores.size(); i++) {
            ordenado[i] = valores.get(i);
        }
        Arrays.sort(ordenado);
        double posto = (ordenado.length - 1) * clamp(p);
        int inferior = (int) Math.floor(posto);
        int superior = Math.min(inferior + 1, ordenado.length - 1);
        double fracao = posto - inferior;
        return ordenado[inferior] + fracao * (ordenado[superior] - ordenado[inferior]);
    }

    /** Histograma em faixa de 5 min, para o grafico da tela de resumo. */
    public static List<int[]> histograma(List<Long> valores, long larguraBinarioMs) {
        if (valores.isEmpty() || larguraBinarioMs <= 0L) {
            return Collections.emptyList();
        }
        long min = minimo(valores);
        long max = maximo(valores);
        int casas = (int) Math.max(1L, (max - min) / larguraBinarioMs + 1L);
        int[] contagem = new int[casas];
        for (Long v : valores) {
            int casa = (int) Math.min(casas - 1L, (v - min) / larguraBinarioMs);
            contagem[casa]++;
        }
        List<int[]> binarios = new ArrayList<int[]>();
        for (int i = 0; i < casas; i++) {
            binarios.add(new int[] { (int) (min / larguraBinarioMs) + i, contagem[i] });
        }
        return binarios;
    }

    private static double clamp(double p) {
        return p < 0.0 ? 0.0 : (p > 1.0 ? 1.0 : p);
    }
}
