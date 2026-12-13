// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * O avaliador de estabilidade e permanencia: dado um conjunto de limiares e uma trilha de amostras de
 * sinal, diz em cada instante se a unidade esta dentro, se ainda e cedo para afirmar, se saiu, ou se o
 * radio simplesmente emudeceu.
 *
 * Por que uma classe so e nao a conta repetida em cada lugar: a mesma trilha tem de dar a mesma resposta
 * na tela de sintonia, na cartilha de mesa e no lancador. Quando a conta de dwell fica espalhada, a
 * bancada aprova um numero que o aparelho depois desmente, e a loja descobre a diferenca contando cliente
 * que nunca entrou. {@link RastreadorPresenca} continua sendo quem governa a contagem viva do app; esta
 * classe e a mesma regra em forma de julgamento, aberta a replay deterministico, sem depender de Activity,
 * Fragment, View, contexto ou relogio do aparelho -- o tempo entra por parametro em epoch millis, como no
 * resto do dominio.
 *
 * As tres cercas, na ordem em que a casa sempre as colocou:
 *
 * - **amostras** ({@code votos}): uma leitura forte isolada nao afirma ninguem;
 * - **permanencia** ({@code dwell}): o sinal forte tem de se sustentar por um tempo, e nao apenas chegar
 *   duas vezes seguidas em meia segunda;
 * - **silencio**: sair exige o tempo todo sem sinal forte, porque uma parede que segura o anuncio por tres
 *   segundos nao e uma saida.
 *
 * O degrau abaixo do piso nao vota nem sustenta ausencia: {@link ClasseSinal#RUIDO} existe porque a pilha
 * de radio devolve -120 quando nao mediu nada, e tratar isso como evidencia de saida fabricaria fatura. O
 * degrau acima da perda tambem nao vira saida: silencio comprido demais e radio mudo, e o honesto e dizer
 * que o rastro se perdeu.
 */
public final class AvaliadorDeEstabilidade {

    /** O que o avaliador afirmou naquele instante. */
    public enum Veredicto {
        /** Amostra de chao de radio: nao conta para nada. */
        RUIDO,
        /** Sinal forte chegando, mas sem amostras ou permanencia bastantes para afirmar. */
        CANDIDATO,
        /** Faixa morta: o estado de antes continua valendo. */
        FAIXA,
        /** Presenca afirmada e de pe. */
        FIRME,
        /** Continua fora: nao havia presenca a encerrar. */
        AUSENTE,
        /** O instante em que a presenca passou a valer. */
        ENTRADA,
        /** O instante em que a saida passou a valer. */
        SAIDA,
        /** Silencio comprido demais: o rastro se perdeu, e isso nao e saida de ninguem. */
        PERDA
    }

    /** O estado entre uma afirmacao e outra. */
    public enum Estado {
        /** Ninguem dentro. */
        FORA,
        /** Sinal forte, afirmacao ainda madura. */
        CANDIDATO,
        /** Alguem dentro, com a janela cumprida. */
        DENTRO,
        /** O radio parou de responder antes de afirmar uma saida. */
        PERDIDO
    }

    /** Uma amostra julgada, com o que o avaliador viu dela. */
    public static final class Passo {
        private final long instanteMs;
        private final int rssi;
        private final ClasseSinal classe;
        private final Veredicto veredicto;
        private final int amostrasFortes;
        private final long firmeHaMs;

        Passo(long instanteMs, int rssi, ClasseSinal classe, Veredicto veredicto, int amostrasFortes,
                long firmeHaMs) {
            this.instanteMs = instanteMs;
            this.rssi = rssi;
            this.classe = classe;
            this.veredicto = veredicto;
            this.amostrasFortes = amostrasFortes;
            this.firmeHaMs = firmeHaMs;
        }

        public long instanteMs() {
            return instanteMs;
        }

        public int rssi() {
            return rssi;
        }

        public ClasseSinal classe() {
            return classe;
        }

        public Veredicto veredicto() {
            return veredicto;
        }

        /** Quantas amostras fortes a serie tem neste instante. */
        public int amostrasFortes() {
            return amostrasFortes;
        }

        /** Ha quanto tempo o forte vem sem quebra; zero antes de existir serie. */
        public long firmeHaMs() {
            return firmeHaMs;
        }

        @Override
        public String toString() {
            return "+" + instanteMs + " " + rssi + "dBm " + classe + " -> " + veredicto + " (" + amostrasFortes
                    + " fortes, " + firmeHaMs + " ms firmes)";
        }
    }

    private final int rssiEntrada;
    private final int rssiSaida;
    private final int rssiPiso;
    private final int votos;
    private final long permanenciaMs;
    private final long silencioMs;
    private final long perdaMs;
    private final List<Passo> passos = new ArrayList<Passo>();

    private Estado estado = Estado.FORA;
    private int amostrasFortes;
    private long primeiroForteMs = -1L;
    private long ultimoForteMs = -1L;
    private long ultimoVistoMs = -1L;
    private long ultimoPassoMs = -1L;
    private long entradaAfirmadaMs = -1L;
    private long saidaAfirmadaMs = -1L;
    private int entradas;
    private int saidas;
    private int oscilacoes;
    private boolean rastroPerdidoAlgumaVez;
    private long tempoFirmeMs;

    /**
     * @param rssiEntrada   dBm a partir do qual uma amostra e forte
     * @param rssiSaida     dBm abaixo do qual uma amostra e evidencia de ausencia
     * @param rssiPiso      dBm abaixo do qual a amostra e chao de radio e nao decide nada
     * @param votos         amostras fortes necessarias antes de afirmar
     * @param permanenciaMs tempo que o forte precisa sustentar antes de afirmar
     * @param silencioMs    tempo sem sinal forte necessario para afirmar a saida
     * @param perdaMs       silencio acima do qual o rastro esta perdido, e nao houve saida
     */
    public AvaliadorDeEstabilidade(int rssiEntrada, int rssiSaida, int rssiPiso, int votos, long permanenciaMs,
            long silencioMs, long perdaMs) {
        if (rssiEntrada <= rssiSaida) {
            throw new IllegalArgumentException("banda de histerese invertida: entrada (" + rssiEntrada
                    + ") precisa ser maior que saida (" + rssiSaida + ")");
        }
        if (rssiEntrada - rssiSaida < SintoniaRssi.MARGEM_MINIMA_DB) {
            throw new IllegalArgumentException("banda de histerese estreita demais (" + (rssiEntrada - rssiSaida)
                    + " dB): abaixo de " + SintoniaRssi.MARGEM_MINIMA_DB + " dB o ruido vira saida falsa");
        }
        if (rssiPiso > rssiSaida) {
            throw new IllegalArgumentException("rssiPiso (" + rssiPiso + ") nao pode ficar acima de rssiSaida ("
                    + rssiSaida + ")");
        }
        if (votos < 1) {
            throw new IllegalArgumentException("votos minimos precisam ser >= 1");
        }
        if (permanenciaMs < 0L || silencioMs <= 0L || perdaMs <= silencioMs) {
            throw new IllegalArgumentException("janelas invalidas: permanencia " + permanenciaMs + ", silencio "
                    + silencioMs + ", perda " + perdaMs + " (a perda precisa vir depois do silencio)");
        }
        this.rssiEntrada = rssiEntrada;
        this.rssiSaida = rssiSaida;
        this.rssiPiso = rssiPiso;
        this.votos = votos;
        this.permanenciaMs = permanenciaMs;
        this.silencioMs = silencioMs;
        this.perdaMs = perdaMs;
    }

    /** Os numeros do perfil de uma fonte, sem que quem chama precise copiar sete argumentos. */
    public static AvaliadorDeEstabilidade doPerfil(PerfilDeCalibragem perfil) {
        if (perfil == null) {
            throw new IllegalArgumentException("sem perfil nao ha o que avaliar");
        }
        return new AvaliadorDeEstabilidade(perfil.rssiEntrada(), perfil.rssiSaida(), perfil.rssiPiso(),
                perfil.votosDeEntrada(), perfil.permanenciaMs(), perfil.silencioMs(), perfil.perdaMs());
    }

    /** Os numeros de uma zona ja cadastrada: a mesma cerca, outra fonte de verdade. */
    public static AvaliadorDeEstabilidade daZona(ZonaConfig zona) {
        if (zona == null) {
            throw new IllegalArgumentException("sem zona nao ha o que avaliar");
        }
        return new AvaliadorDeEstabilidade(zona.rssiEntrada(), zona.rssiSaida(), zona.rssiPiso(),
                zona.votosEntrada(), zona.janelaConfirmacaoEntradaMs(), zona.janelaConfirmacaoSaidaMs(),
                zona.janelaPerdaMs());
    }

    /**
     * Alimenta uma amostra e devolve o julgamento daquele instante.
     *
     * @throws IllegalArgumentException quando o tempo volta atras -- dwell medido com relogio que anda para
     *                                  tras nao e dwell, e a casa prefere o erro na cara de quem chama a
     *                                  uma saida inventada
     */
    public Passo registrar(int rssi, long instanteMs) {
        if (ultimoPassoMs >= 0L && instanteMs < ultimoPassoMs) {
            throw new IllegalArgumentException("a trilha voltou no tempo: " + instanteMs + " < " + ultimoPassoMs);
        }
        Estado antes = estado;
        long ganhoMs = antes == Estado.DENTRO && ultimoPassoMs >= 0L ? instanteMs - ultimoPassoMs : 0L;
        ClasseSinal classe = rssi < rssiPiso ? ClasseSinal.RUIDO : ClasseSinal.de(rssi, rssiEntrada, rssiSaida);
        Veredicto veredicto = julgar(classe, instanteMs);
        if (antes == Estado.DENTRO && estado == Estado.DENTRO) {
            tempoFirmeMs += ganhoMs;
        }
        Passo passo = new Passo(instanteMs, rssi, classe, veredicto, amostrasFortes, firmeHaMs(instanteMs));
        passos.add(passo);
        ultimoPassoMs = instanteMs;
        if (classe != ClasseSinal.RUIDO) {
            ultimoVistoMs = instanteMs;
        }
        return passo;
    }

    /** A amostra de um {@link Leitura}, pelo instante em que ela foi capturada. */
    public Passo registrar(Leitura leitura) {
        if (leitura == null) {
            throw new IllegalArgumentException("nenhuma leitura para avaliar");
        }
        if (!leitura.temSinal()) {
            // Estabilidade e conta de numero contra numero. Sem medida nao ha trilha: inventar
            // um dBm aqui transformaria ausencia em "estavel" ou em "oscilante".
            throw new IllegalArgumentException("leitura sem medida de sinal: " + leitura);
        }
        return registrar(leitura.rssi(), leitura.instanteCaptura());
    }

    /**
     * A trilha inteira, no ritmo pedido. Devolve os passos na ordem, para a tela desenhar e para a
     * cartilha de mesa conferir a conta sem depender de relogio nenhum.
     */
    public List<Passo> avaliar(int[] trilha, long intervaloMs, long inicioMs) {
        if (trilha == null) {
            throw new IllegalArgumentException("sem trilha nao ha o que avaliar");
        }
        if (intervaloMs <= 0L) {
            throw new IllegalArgumentException("o intervalo entre amostras precisa ser positivo: " + intervaloMs);
        }
        for (int i = 0; i < trilha.length; i++) {
            registrar(trilha[i], inicioMs + (long) i * intervaloMs);
        }
        return trilhas();
    }

    public List<Passo> trilhas() {
        return Collections.unmodifiableList(new ArrayList<Passo>(passos));
    }

    public Estado estado() {
        return estado;
    }

    /** Alguem esta dentro agora, com a afirmacao madura. */
    public boolean presente() {
        return estado == Estado.DENTRO;
    }

    public int amostras() {
        return passos.size();
    }

    public int entradas() {
        return entradas;
    }

    public int saidas() {
        return saidas;
    }

    /**
     * Saidas logo desmentidas por uma entrada: o numero que a loja teme, porque cada uma delas e uma
     * visita contada duas vezes. O avaliador nao esconde a contagem quando a banda e apertada -- a
     * sintonia existe para a loja ver o custo antes de gravar.
     */
    public int oscilacoes() {
        return oscilacoes;
    }

    /** A trilha e estavel: nenhuma saida foi desmentida por uma entrada em seguida. */
    public boolean estavel() {
        return oscilacoes == 0;
    }

    /** Tempo total em que a afirmacao de presenca ficou de pe. */
    public long tempoFirmeMs() {
        return tempoFirmeMs;
    }

    public long entradaAfirmadaEmMs() {
        return entradaAfirmadaMs;
    }

    public long saidaAfirmadaEmMs() {
        return saidaAfirmadaMs;
    }

    /** Houve silencio comprido demais em algum ponto da trilha? Entao se perdeu o rastro, nao se saiu. */
    public boolean perdeuORastro() {
        return rastroPerdidoAlgumaVez;
    }

    /** O radio esta mudo agora: a ultima coisa dita foi que o rastro se perdeu. */
    public boolean rastroPerdidoAgora() {
        return estado == Estado.PERDIDO;
    }

    /** Recomeca a julgar uma trilha nova, esquecendo o que esta classe viu. */
    public void reiniciar() {
        passos.clear();
        estado = Estado.FORA;
        amostrasFortes = 0;
        primeiroForteMs = -1L;
        ultimoForteMs = -1L;
        ultimoVistoMs = -1L;
        ultimoPassoMs = -1L;
        entradaAfirmadaMs = -1L;
        saidaAfirmadaMs = -1L;
        entradas = 0;
        saidas = 0;
        oscilacoes = 0;
        rastroPerdidoAlgumaVez = false;
        tempoFirmeMs = 0L;
    }

    // ------------------------------------------------------------------- a conta

    private Veredicto julgar(ClasseSinal classe, long instanteMs) {
        if (classe == ClasseSinal.RUIDO) {
            // Chao de radio: nao vota, nao rearma, nao sustenta ausencia. O estado de antes continua.
            return Veredicto.RUIDO;
        }
        if (silencioPassouDaPerda(instanteMs)) {
            estado = Estado.PERDIDO;
            rastroPerdidoAlgumaVez = true;
            amostrasFortes = 0;
            primeiroForteMs = -1L;
            return Veredicto.PERDA;
        }
        if (classe == ClasseSinal.DENTRO) {
            if (estado == Estado.DENTRO) {
                ultimoForteMs = instanteMs;
                return Veredicto.FIRME;
            }
            if (quebrouASerie(instanteMs)) {
                amostrasFortes = 0;
                primeiroForteMs = -1L;
            }
            if (amostrasFortes == 0) {
                primeiroForteMs = instanteMs;
            }
            amostrasFortes++;
            ultimoForteMs = instanteMs;
            if (maduraParaEntrar(instanteMs)) {
                estado = Estado.DENTRO;
                entradaAfirmadaMs = instanteMs;
                entradas++;
                if (saidaDesmentidaDepressa(instanteMs)) {
                    oscilacoes++;
                }
                return Veredicto.ENTRADA;
            }
            estado = Estado.CANDIDATO;
            return Veredicto.CANDIDATO;
        }
        if (estado == Estado.DENTRO) {
            if (instanteMs - ultimoForteMs >= silencioMs) {
                estado = Estado.FORA;
                saidaAfirmadaMs = instanteMs;
                saidas++;
                amostrasFortes = 0;
                primeiroForteMs = -1L;
                return Veredicto.SAIDA;
            }
            return Veredicto.FAIXA;
        }
        amostrasFortes = 0;
        primeiroForteMs = -1L;
        if (estado == Estado.CANDIDATO || estado == Estado.PERDIDO) {
            estado = Estado.FORA;
        }
        return classe == ClasseSinal.FAIXA ? Veredicto.FAIXA : Veredicto.AUSENTE;
    }

    /** Uma serie que ficou mais tempo sem amostra do que o silencio permite comeca do zero. */
    private boolean quebrouASerie(long instanteMs) {
        return ultimoForteMs >= 0L && instanteMs - ultimoForteMs > silencioMs;
    }

    private boolean maduraParaEntrar(long instanteMs) {
        return amostrasFortes >= votos && instanteMs - primeiroForteMs >= permanenciaMs;
    }

    /** O buraco desde a ultima amostra que o radio de fato mediu passou da janela de perda. */
    private boolean silencioPassouDaPerda(long instanteMs) {
        return ultimoVistoMs >= 0L && instanteMs - ultimoVistoMs >= perdaMs;
    }

    private boolean saidaDesmentidaDepressa(long instanteMs) {
        return saidaAfirmadaMs >= 0L && instanteMs - saidaAfirmadaMs <= silencioMs;
    }

    private long firmeHaMs(long instanteMs) {
        if (primeiroForteMs < 0L || (estado != Estado.DENTRO && estado != Estado.CANDIDATO)) {
            return 0L;
        }
        return Math.max(0L, instanteMs - primeiroForteMs);
    }

    /** O resumo da trilha, em uma frase que a tela de sintonia mostra sem contar nada de novo. */
    public String relatorio() {
        StringBuilder sb = new StringBuilder();
        sb.append("avaliador: ").append(amostras()).append(" amostras, ").append(entradas).append(" entrada(s), ")
                .append(saidas).append(" saida(s), ").append(oscilacoes).append(" oscilacao(es), ")
                .append(tempoFirmeMs).append(" ms firmes, estado ").append(estado);
        if (rastroPerdidoAlgumaVez) {
            sb.append(" (o radio emudeceu por mais de ").append(perdaMs).append(" ms em algum ponto)");
        }
        if (oscilacoes > 0) {
            sb.append(" -- INSTAVEL: a banda de ").append(rssiEntrada - rssiSaida)
                    .append(" dB nao segura o ruido do recinto");
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        return "AvaliadorDeEstabilidade{" + rssiEntrada + "/" + rssiSaida + "/" + rssiPiso + " votos=" + votos
                + " permanencia=" + permanenciaMs + "ms silencio=" + silencioMs + "ms perda=" + perdaMs + "ms"
                + " estado=" + estado + "}";
    }
}
