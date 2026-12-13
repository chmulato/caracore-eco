// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Formatacao de tempo para a tela. Sem java.time de proposito: java.time pede
 * API 26 ou desugaring no build, e o projeto quer minSdk 24 com uma esteira que
 * funcione sem baixar nada da internet. Calendar/SimpleDateFormat estao aqui
 * desde o Android 1 e vao estar la em 2036.
 */
public final class FormatadorTempo {

    private static final long SEGUNDO = 1000L;
    private static final long MINUTO = 60L * SEGUNDO;
    private static final long HORA = 60L * MINUTO;
    private static final long DIA_MS = 24L * HORA;

    private FormatadorTempo() {
    }

    /** Duracao legivel: "1h12", "45 min", "12 s", "< 1 s". */
    public static String deMs(long ms) {
        if (ms < 0) {
            return "-" + deMs(-ms);
        }
        if (ms < SEGUNDO) {
            return "< 1 s";
        }
        if (ms < MINUTO) {
            return (ms / SEGUNDO) + " s";
        }
        if (ms < HORA) {
            return (ms / MINUTO) + " min";
        }
        long horas = ms / HORA;
        long minutos = (ms % HORA) / MINUTO;
        if (minutos == 0L) {
            return horas + " h";
        }
        return horas + "h" + String.format(Locale.US, "%02d", minutos);
    }

    /** Relogio corrido de uma sessao em curso: "0:42:17". */
    public static String relogioDe(long ms) {
        long total = Math.max(0L, ms);
        long horas = total / HORA;
        long minutos = (total % HORA) / MINUTO;
        long segundos = (total % MINUTO) / SEGUNDO;
        if (horas > 0L) {
            return String.format(Locale.US, "%d:%02d:%02d", horas, minutos, segundos);
        }
        return String.format(Locale.US, "%02d:%02d", minutos, segundos);
    }

    /** Instante para as listas e para o CSV exportado. */
    public static String deInstante(long epochMs) {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.US).format(new Date(epochMs));
    }

    public static String deHora(long epochMs) {
        return new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date(epochMs));
    }

    public static String deDataHoraCurta(long epochMs) {
        return new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(epochMs));
    }

    /** Minuto do dia (0..1439) no fuso do aparelho. Usado pelos turnos. */
    public static int minutoDoDia(long epochMs) {
        long deslocamentoMs = java.util.TimeZone.getDefault().getOffset(epochMs);
        long local = epochMs + deslocamentoMs;
        int minuto = (int) Math.floorMod(local / MINUTO, 1440L);
        return minuto;
    }

    /**
     * Minuto do dia com o deslocamento dado em minutos, sem perguntar nada ao
     * fuso de quem executa. E a sobrecarga que o projector usa para gravar
     * `minuto_entrada` e a que a prova de bancada usa para escrever o numero a
     * mao: um valor que so pode ser conferido rodando o codigo nao e prova.
     */
    public static int minutoDoDia(long epochMs, int deslocamentoMinutos) {
        return (int) Math.floorMod(epochMs / MINUTO + (long) deslocamentoMinutos, 1440L);
    }

    /** Data local (aaaa-mm-dd) no fuso do aparelho. */
    public static String diaLocal(long epochMs) {
        return diaLocal(epochMs, (int) (java.util.TimeZone.getDefault().getOffset(epochMs) / MINUTO));
    }

    /**
     * Data local (aaaa-mm-dd) com o deslocamento dado em minutos. A conta e
     * inteira, sobre a contagem de dias desde 1970, sem Calendar e sem
     * SimpleDateFormat: os dois dependem do fuso do ambiente, e o mesmo
     * instante virar dois dias diferentes numa bancada com --user.timezone
     * trocado seria justo o erro que esta coluna existe para evitar.
     */
    public static String diaLocal(long epochMs, int deslocamentoMinutos) {
        long dias = Math.floorDiv(epochMs + (long) deslocamentoMinutos * MINUTO, DIA_MS);
        int z = (int) (dias + 719_468L);
        int era = (z >= 0 ? z : z - 146_096) / 146_097;
        int doe = z - era * 146_097;
        int yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365;
        int y = yoe + era * 400;
        int doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
        int mp = (5 * doy + 14) / 153;
        int dia = doy - (153 * mp + 2) / 5 + 1;
        int mes = mp < 10 ? mp + 3 : mp - 9;
        return String.format(Locale.US, "%04d-%02d-%02d", mes <= 2 ? y + 1 : y, mes, dia);
    }

    public static long deMinutoDoDia(int minutoDoDia, long epochReferencia) {
        long deslocamentoMs = java.util.TimeZone.getDefault().getOffset(epochReferencia);
        long local = epochReferencia + deslocamentoMs;
        long inicioDoDiaLocal = local - Math.floorMod(local, MINUTO * 1440L);
        return inicioDoDiaLocal - deslocamentoMs + minutoDoDia * MINUTO;
    }

    public static String rotuloDeMinuto(int minutoDoDia) {
        return String.format(Locale.US, "%02d:%02d", minutoDoDia / 60, minutoDoDia % 60);
    }
}
