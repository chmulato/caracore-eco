// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * O resumo de um periodo. E o numero que o gestor ve, com o ruído ao lado: nao
 * adianta entregar "34 min de media" se 6 das 41 visitas fecharam por chute e 3
 * passaram o turno inteiro sem sinal.
 *
 * A conferencia de Little (inventario medio ~= vazao x tempo de residencia)
 * existe porque e a unica conta que pega erro de deteccao sozinho: se o
 * detector inventa saida, a vazao sobe e a media cai, e o triangulo desanda
 * antes de qualquer planilha.
 */
public final class ResumoTurno {

    /** Tolerancia de leitura operacional: ate 10 % de desvio e coerencia de medida. */
    public static final double TOLERANCIA_LITTLE = 0.10;

    private final int visitas;
    private final double mediaMs;
    private final double desvioMs;
    private final long minimoMs;
    private final long maximoMs;
    private final double p50Ms;
    private final double p85Ms;
    private final double p95Ms;
    private final double vazaoPorHora;
    private final double inventarioMedio;
    private final int picoOcupacao;
    private final double fatorLittle;
    private final int capacidade;
    private final int abertasNoFim;
    private final int excluidasInferidas;
    private final int invalidas;
    private final int emendas;
    private final int suspeitas;
    private final double mediaObservadaMs;
    private final double esperaConfirmacaoMs;
    private final SerieOcupacao serie;

    public ResumoTurno(int visitas, double mediaMs, double desvioMs, long minimoMs, long maximoMs, double p50Ms,
            double p85Ms, double p95Ms, double vazaoPorHora, double inventarioMedio, int picoOcupacao,
            double fatorLittle, int capacidade, int abertasNoFim, int excluidasInferidas, int invalidas,
            int emendas, int suspeitas, double mediaObservadaMs, double esperaConfirmacaoMs, SerieOcupacao serie) {
        this.visitas = visitas;
        this.mediaMs = mediaMs;
        this.desvioMs = desvioMs;
        this.minimoMs = minimoMs;
        this.maximoMs = maximoMs;
        this.p50Ms = p50Ms;
        this.p85Ms = p85Ms;
        this.p95Ms = p95Ms;
        this.vazaoPorHora = vazaoPorHora;
        this.inventarioMedio = inventarioMedio;
        this.picoOcupacao = picoOcupacao;
        this.fatorLittle = fatorLittle;
        this.capacidade = capacidade;
        this.abertasNoFim = abertasNoFim;
        this.excluidasInferidas = excluidasInferidas;
        this.invalidas = invalidas;
        this.emendas = emendas;
        this.suspeitas = suspeitas;
        this.mediaObservadaMs = mediaObservadaMs;
        this.esperaConfirmacaoMs = esperaConfirmacaoMs;
        this.serie = serie;
    }

    public int visitas() {
        return visitas;
    }

    public double mediaMs() {
        return mediaMs;
    }

    public double desvioMs() {
        return desvioMs;
    }

    public long minimoMs() {
        return minimoMs;
    }

    public long maximoMs() {
        return maximoMs;
    }

    public double p50Ms() {
        return p50Ms;
    }

    public double p85Ms() {
        return p85Ms;
    }

    public double p95Ms() {
        return p95Ms;
    }

    public double vazaoPorHora() {
        return vazaoPorHora;
    }

    public double inventarioMedio() {
        return inventarioMedio;
    }

    public int picoOcupacao() {
        return picoOcupacao;
    }

    public double fatorLittle() {
        return fatorLittle;
    }

    public int capacidade() {
        return capacidade;
    }

    public int abertasNoFim() {
        return abertasNoFim;
    }

    public int excluidasInferidas() {
        return excluidasInferidas;
    }

    public int invalidas() {
        return invalidas;
    }

    public int emendas() {
        return emendas;
    }

    public int suspeitas() {
        return suspeitas;
    }

    public double mediaObservadaMs() {
        return mediaObservadaMs;
    }

    public double esperaConfirmacaoMs() {
        return esperaConfirmacaoMs;
    }

    public SerieOcupacao serie() {
        return serie;
    }

    public double ocupacaoMediaFracao() {
        return capacidade <= 0 ? 0.0 : inventarioMedio / (double) capacidade;
    }

    /** Percentual do total que o detector nao conseguiu afirmar por radio. */
    public double fracaoInferida() {
        int total = visitas + excluidasInferidas;
        return total <= 0 ? 0.0 : (double) excluidasInferidas / (double) total;
    }

    public String vereditoLittle() {
        if (visitas == 0) {
            return "sem visitas fechadas: nada a conferir";
        }
        if (fatorLittle <= 0.0) {
            return "inconsistente: inventario medio zero com visitas abertas (detector cego)";
        }
        double desvio = Math.abs(fatorLittle - 1.0);
        if (desvio <= TOLERANCIA_LITTLE) {
            return "consistente (desvio " + porcento(desvio) + ")";
        }
        if (fatorLittle > 1.0) {
            return "divergente: sobra gente dentro (provavel saida nao detectada)";
        }
        return "divergente: sobra vazao (provavel saida duplicada ou entrada falsa)";
    }

    private static String porcento(double fracao) {
        return String.format("%.1f%%", fracao * 100.0);
    }

    /** Texto da tela de resumo. Uma linha por numero, na ordem de leitura do gestor. */
    public String paraTexto() {
        StringBuilder sb = new StringBuilder();
        sb.append("Visitas fechadas: ").append(visitas).append('\n');
        sb.append("Tempo medio de residencia: ").append(FormatadorTempo.deMs((long) mediaMs))
                .append(" (dp ").append(FormatadorTempo.deMs((long) desvioMs)).append(")\n");
        sb.append("Mediana p50: ").append(FormatadorTempo.deMs((long) p50Ms)).append('\n');
        sb.append("p85: ").append(FormatadorTempo.deMs((long) p85Ms))
                .append("  p95: ").append(FormatadorTempo.deMs((long) p95Ms)).append('\n');
        sb.append("Min: ").append(FormatadorTempo.deMs(minimoMs)).append("  Max: ")
                .append(FormatadorTempo.deMs(maximoMs)).append('\n');
        sb.append("Vazao: ").append(String.format("%.1f", vazaoPorHora)).append(" visitas/h\n");
        sb.append("Inventario medio: ").append(String.format("%.2f", inventarioMedio))
                .append("  pico: ").append(picoOcupacao).append('\n');
        sb.append("Conferencia N = vazao x residencia: ").append(String.format("%.2f", fatorLittle))
                .append(" -> ").append(vereditoLittle()).append('\n');
        if (capacidade > 0) {
            sb.append("Ocupacao media sobre capacidade: ").append(porcento(ocupacaoMediaFracao())).append('\n');
        }
        sb.append("Qualidade: ").append(excluidasInferidas).append(" fechadas por inferencia, ")
                .append(invalidas).append(" invalidadas, ").append(emendas).append(" emendas, ")
                .append(suspeitas).append(" suspeitas, ").append(abertasNoFim)
                .append(" ainda abertas no fim do periodo\n");
        sb.append("Tempo medio observado (sem buraco de sinal): ")
                .append(FormatadorTempo.deMs((long) mediaObservadaMs)).append('\n');
        return sb.toString();
    }

    @Override
    public String toString() {
        return "ResumoTurno{visitas=" + visitas + " media=" + (long) mediaMs + "ms vazao="
                + String.format("%.2f", vazaoPorHora) + " N=" + String.format("%.2f", inventarioMedio)
                + " little=" + String.format("%.2f", fatorLittle) + " inferidas=" + excluidasInferidas + "}";
    }
}
