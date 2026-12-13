// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * Parametros de uma zona monitorada: os dois limiares de RSSI e as janelas de
 * confirmacao. E aqui, e so aqui, que se ajusta a sensibilidade do detector.
 *
 * Regra de ouro que a validacao abaixo exige: rssiSaida tem de ser mais baixo
 * que rssiEntrada. Se os dois forem iguais, o disparador vira oscilador e cada
 * respiracao do canal de radio marca uma saida falsa.
 */
public final class ZonaConfig {

    /** AREA delimita o espaco monitorado (abre e fecha sessao). */
    public static final String TIPO_AREA = "AREA";
    /** PONTO e etapa intermediaria (buffet, caixa): so fatia o tempo de residencia. */
    public static final String TIPO_PONTO = "PONTO";

    private final String codigo;
    private final String rotulo;
    private final String tipo;

    private final int rssiEntrada;
    private final int rssiSaida;
    private final int rssiPiso;

    private final int votosEntrada;
    private final long janelaConfirmacaoEntradaMs;
    private final int votosSaida;
    private final long janelaConfirmacaoSaidaMs;
    private final long janelaVotoMs;
    private final long janelaPerdaMs;
    private final boolean fechamentoInferido;
    private final long janelaFechamentoInferidoMs;
    private final long tetoSessaoMs;

    public ZonaConfig(String codigo, String rotulo, String tipo, int rssiEntrada, int rssiSaida, int rssiPiso,
            int votosEntrada, long janelaConfirmacaoEntradaMs, int votosSaida, long janelaConfirmacaoSaidaMs,
            long janelaVotoMs, long janelaPerdaMs, boolean fechamentoInferido, long janelaFechamentoInferidoMs,
            long tetoSessaoMs) {
        this.codigo = exigeTexto(codigo, "codigo");
        this.rotulo = rotulo == null || rotulo.trim().isEmpty() ? this.codigo : rotulo.trim();
        this.tipo = TIPO_PONTO.equals(tipo) ? TIPO_PONTO : TIPO_AREA;
        if (rssiEntrada <= rssiSaida) {
            throw new IllegalArgumentException("banda de histerese invertida: entrada (" + rssiEntrada
                    + ") precisa ser maior que saida (" + rssiSaida + ")");
        }
        if (rssiEntrada - rssiSaida < 6) {
            throw new IllegalArgumentException("banda de histerese estreita demais ("
                    + (rssiEntrada - rssiSaida) + " dB): abaixo de 6 dB o ruido vira saida falsa");
        }
        if (rssiPiso > rssiSaida) {
            throw new IllegalArgumentException("rssiPiso (" + rssiPiso + ") nao pode ficar acima de rssiSaida ("
                    + rssiSaida + "), senao amostra de ruido vira evidencia de ausencia");
        }
        if (votosEntrada < 1 || votosSaida < 1) {
            throw new IllegalArgumentException("votos minimos precisam ser >= 1");
        }
        if (janelaConfirmacaoEntradaMs < 0 || janelaConfirmacaoSaidaMs < 0 || janelaVotoMs <= 0
                || janelaPerdaMs <= 0) {
            throw new IllegalArgumentException("janelas invalidas");
        }
        if (janelaPerdaMs <= janelaConfirmacaoSaidaMs) {
            throw new IllegalArgumentException("janelaPerda (" + janelaPerdaMs
                    + ") precisa ser maior que janelaConfirmacaoSaida (" + janelaConfirmacaoSaidaMs
                    + "), senao a perda atropela a histerese de saida");
        }
        if (fechamentoInferido && janelaFechamentoInferidoMs <= janelaPerdaMs) {
            throw new IllegalArgumentException("fechamento inferido precisa vir depois da perda de sinal");
        }
        if (tetoSessaoMs <= 0) {
            throw new IllegalArgumentException("tetoSessaoMs precisa ser positivo");
        }
        this.rssiEntrada = rssiEntrada;
        this.rssiSaida = rssiSaida;
        this.rssiPiso = rssiPiso;
        this.votosEntrada = votosEntrada;
        this.janelaConfirmacaoEntradaMs = janelaConfirmacaoEntradaMs;
        this.votosSaida = votosSaida;
        this.janelaConfirmacaoSaidaMs = janelaConfirmacaoSaidaMs;
        this.janelaVotoMs = janelaVotoMs;
        this.janelaPerdaMs = janelaPerdaMs;
        this.fechamentoInferido = fechamentoInferido;
        this.janelaFechamentoInferidoMs = janelaFechamentoInferidoMs;
        this.tetoSessaoMs = tetoSessaoMs;
    }

    /**
     * Ponto de partida medido para um recinto com um celular no balcao e a tag
     * na unidade: 3 amostras fortes em 6 s para entrar, 16 s sem sinal forte para
     * sair, 45 s de silencio viram perda observada, nunca saida.
     *
     * O `codigo` vem de quem chama, e a semente do app usa o codigo antigo de
     * proposito: as visitas ja gravadas apontam para ele, entao troca-lo e
     * migracao de dado, nao renomeacao.
     */
    public static ZonaConfig padraoRecinto(String codigo, String rotulo) {
        return new ZonaConfig(codigo, rotulo, TIPO_AREA, -68, -84, -95,
                3, 6_000L, 2, 16_000L, 20_000L, 45_000L, false, 600_000L, 3 * 60 * 60 * 1000L);
    }

    public static ZonaConfig padraoPonto(String codigo, String rotulo) {
        return new ZonaConfig(codigo, rotulo, TIPO_PONTO, -70, -86, -95,
                2, 4_000L, 1, 12_000L, 20_000L, 45_000L, false, 600_000L, 30 * 60 * 1000L);
    }

    private static String exigeTexto(String valor, String nome) {
        if (valor == null || valor.trim().isEmpty()) {
            throw new IllegalArgumentException(nome + " vazio");
        }
        return valor.trim();
    }

    public String codigo() {
        return codigo;
    }

    public String rotulo() {
        return rotulo;
    }

    public String tipo() {
        return tipo;
    }

    public boolean ehArea() {
        return TIPO_AREA.equals(tipo);
    }

    public int rssiEntrada() {
        return rssiEntrada;
    }

    public int rssiSaida() {
        return rssiSaida;
    }

    public int rssiPiso() {
        return rssiPiso;
    }

    public int votosEntrada() {
        return votosEntrada;
    }

    public long janelaConfirmacaoEntradaMs() {
        return janelaConfirmacaoEntradaMs;
    }

    public int votosSaida() {
        return votosSaida;
    }

    public long janelaConfirmacaoSaidaMs() {
        return janelaConfirmacaoSaidaMs;
    }

    public long janelaVotoMs() {
        return janelaVotoMs;
    }

    public long janelaPerdaMs() {
        return janelaPerdaMs;
    }

    public boolean fechamentoInferido() {
        return fechamentoInferido;
    }

    public long janelaFechamentoInferidoMs() {
        return janelaFechamentoInferidoMs;
    }

    public long tetoSessaoMs() {
        return tetoSessaoMs;
    }

    public int larguraBandaDb() {
        return rssiEntrada - rssiSaida;
    }

    /**
     * Classe da amostra contra os limiares da zona. Sem numero e o mesmo caso do chao de
     * radio: nada que conte entrada, saida ou deriva, e {@code RUIDO} e a classe que a casa
     * ja traduz como "radio sem resposta".
     */
    public ClasseSinal classificar(Integer rssi) {
        if (rssi == null) {
            return ClasseSinal.RUIDO;
        }
        if (rssi.intValue() < rssiPiso) {
            // Amostra de chao de radio: nao decide entrada, saida, nem deriva.
            return ClasseSinal.RUIDO;
        }
        return ClasseSinal.de(rssi, rssiEntrada, rssiSaida);
    }

    /**
     * Janela de deriva: se a tag para de dar sinal forte mas continua aparecendo
     * fraca na faixa morta por mais que isso, a sessao fecha com confianca BAIXA.
     * Sem essa regra, uma tag esquecida em uma unidade parada ficaria "presente" para
     * sempre; com ela, o desvio vira saida registrada como desvio, nao como fato.
     */
    public long janelaDerivaMs() {
        return Math.max(janelaPerdaMs * 3L, janelaConfirmacaoSaidaMs * 2L);
    }

    /** Copia com limiares trocados, para a tela de sintonia ajustar sem perder o resto. */
    public ZonaConfig comLimiares(int novoEntrada, int novoSaida) {
        return new ZonaConfig(codigo, rotulo, tipo, novoEntrada, novoSaida, rssiPiso, votosEntrada,
                janelaConfirmacaoEntradaMs, votosSaida, janelaConfirmacaoSaidaMs, janelaVotoMs, janelaPerdaMs,
                fechamentoInferido, janelaFechamentoInferidoMs, tetoSessaoMs);
    }

    public ZonaConfig comJanelas(int novosVotosEntrada, long novaJanelaEntrada, int novosVotosSaida,
            long novaJanelaSaida, long novaJanelaPerda) {
        return new ZonaConfig(codigo, rotulo, tipo, rssiEntrada, rssiSaida, rssiPiso, novosVotosEntrada,
                novaJanelaEntrada, novosVotosSaida, novaJanelaSaida, janelaVotoMs, novaJanelaPerda,
                fechamentoInferido, janelaFechamentoInferidoMs, tetoSessaoMs);
    }

    public ZonaConfig comFechamentoInferido(boolean ligado, long novaJanela) {
        return new ZonaConfig(codigo, rotulo, tipo, rssiEntrada, rssiSaida, rssiPiso, votosEntrada,
                janelaConfirmacaoEntradaMs, votosSaida, janelaConfirmacaoSaidaMs, janelaVotoMs, janelaPerdaMs,
                ligado, novaJanela, tetoSessaoMs);
    }

    @Override
    public String toString() {
        return "ZonaConfig{" + codigo + " " + tipo + " in=" + rssiEntrada + " out=" + rssiSaida
                + " banda=" + larguraBandaDb() + "dB entrada=" + votosEntrada + "@<"
                + janelaConfirmacaoEntradaMs + "ms saida=" + votosSaida + "/<" + janelaConfirmacaoSaidaMs
                + "ms perda=" + janelaPerdaMs + "ms inferido=" + fechamentoInferido + "}";
    }
}
