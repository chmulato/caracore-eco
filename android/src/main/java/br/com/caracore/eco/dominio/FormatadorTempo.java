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
