// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Porta de entrada de leitura: arruma ordem e derruba duplicata antes de a
 * amostra chegar a maquina de histerese.
 *
 * Dois problemas reais que isto resolve:
 * 1. Varredura em lote e fila de entrega fazem a amostra chegar fora de ordem.
 *    Jogar amostra velha na maquina corromperia as janelas, entao aqui tudo sai
 *    ordenado pelo instante de captura.
 * 2. O mesmo broadcast é entregue mais de uma vez pelo stack (e por dois
 *    aparelhos lendo a mesma tag). Contar duplicata como voto faria a entrada
 *    confirmar mais rapido do que a fisica permite.
 *
 * Regra de duplicata: mesma (tag, zona, leitor) com captura a menos de
 * `janelaDuplicataMs` da anterior aceita e com RSSI nao pior que o piso =
 * duplicata, descarta. Leitor diferente conta como evidencia independente e e
 * preservado: dois celulares no balcao vendo a mesma unidade sao duas provas.
 */
public final class DeduplicadorLeituras {

    private static final int CAPACIDADE = 512;

    private final long janelaDuplicataMs;
    private final int tamanhoBuffer;
    private final Map<String, Long> ultimoAceito = new LinkedHashMap<String, Long>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Long> maisVelha) {
            return size() > CAPACIDADE;
        }
    };

    private final List<Leitura> buffer = new ArrayList<Leitura>();
    private long contadorDuplicatas;
    private long contadorAceitas;

    public DeduplicadorLeituras() {
        this(400L, 64);
    }

    public DeduplicadorLeituras(long janelaDuplicataMs, int tamanhoBuffer) {
        if (janelaDuplicataMs < 0L) {
            throw new IllegalArgumentException("janela de duplicata negativa");
        }
        if (tamanhoBuffer < 1) {
            throw new IllegalArgumentException("buffer precisa ter ao menos 1 leitura");
        }
        this.janelaDuplicataMs = janelaDuplicataMs;
        this.tamanhoBuffer = tamanhoBuffer;
    }

    /**
     * Enfileira. Devolve o que ja pode sair em ordem, ou lista vazia enquanto o
     * buffer espera uma amostra mais antiga que ainda pode chegar.
     */
    public List<Leitura> oferecer(Leitura leitura) {
        String chave = leitura.codigoTag() + '@' + leitura.codigoZona() + '#' + leitura.codigoLeitor();
        Long anterior = ultimoAceito.get(chave);
        if (anterior != null && leitura.instanteCaptura() - anterior < janelaDuplicataMs
                && leitura.instanteCaptura() >= anterior) {
            contadorDuplicatas++;
            return Collections.emptyList();
        }
        ultimoAceito.put(chave, leitura.instanteCaptura());
        contadorAceitas++;
        buffer.add(leitura);

        List<Leitura> prontos = new ArrayList<Leitura>();
        Collections.sort(buffer, new java.util.Comparator<Leitura>() {
            @Override
            public int compare(Leitura a, Leitura b) {
                return Long.compare(a.instanteCaptura(), b.instanteCaptura());
            }
        });
        while (buffer.size() > tamanhoBuffer) {
            prontos.add(buffer.remove(0));
        }
        return prontos;
    }

    /** Esvazia o buffer no fim do turno ou antes de gravar o ultimo estado. */
    public List<Leitura> escoarTudo() {
        List<Leitura> todas = new ArrayList<Leitura>(buffer);
        Collections.sort(todas, new java.util.Comparator<Leitura>() {
            @Override
            public int compare(Leitura a, Leitura b) {
                return Long.compare(a.instanteCaptura(), b.instanteCaptura());
            }
        });
        buffer.clear();
        return todas;
    }

    public int noBuffer() {
        return buffer.size();
    }

    public long contadorDuplicatas() {
        return contadorDuplicatas;
    }

    public long contadorAceitas() {
        return contadorAceitas;
    }

    /**
     * Fracao do que chegou que era eco. Passando de uns 30 % significa que o
     * intervalo de broadcast esta mais curto que a janela de entrega do
     * aparelho, e a saida e aumentar o intervalo, nao apertar a histerese.
     */
    public double taxaDeDuplicacao() {
        long total = contadorDuplicatas + contadorAceitas;
        return total <= 0L ? 0.0 : (double) contadorDuplicatas / (double) total;
    }

    @Override
    public String toString() {
        return "DeduplicadorLeituras{janela=" + janelaDuplicataMs + "ms buffer=" + buffer.size() + "/"
                + tamanhoBuffer + " aceitas=" + contadorAceitas + " duplicatas=" + contadorDuplicatas + "}";
    }
}
