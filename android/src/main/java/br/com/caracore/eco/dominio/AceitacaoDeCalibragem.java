// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * O que acontece quando a loja aperta gravar: o numero aceito, ou a frase de recusa.
 *
 * Esta classe existe para a leitura e a escrita dizerem coisas diferentes sem que ninguem
 * precise lembrar disso de cabeca. A leitura de um disco torto volta ao padrao da casa e
 * segue em frente, porque um aparelho que acorda com uma chave mal escrita tem de continuar
 * contando cliente. A escrita recusa e nao grava nada, porque ali o numero esta diante dos
 * olhos de quem digitou: gravar por baixo um padrao que a pessoa nao pediu seria a tela
 * mostrando uma coisa e o radio fazendo outra.
 *
 * As frases saem daqui, e nao da interface, por dois motivos. Primeiro: a mesma conta de
 * faixa precisa gerar a mesma resposta na cartilha de mesa e no lancador, senao a bancada
 * aprova uma tela que o aparelho depois desmente. Segundo: a recusa tem de nomear o chao e
 * o topo em numero, e um texto escrito na interface pode ser reescado por engano enquanto a
 * faixa continua a mesma -- ai a loja le um teto que o produto nunca teve.
 *
 * O motivo e ASCII por byte, em uma linha so: ele atravessa a ponte de navegador e cabe ao
 * lado do campo.
 */
public final class AceitacaoDeCalibragem {

    private final boolean aceita;
    private final long valor;
    private final boolean padrao;
    private final String motivo;

    private AceitacaoDeCalibragem(boolean aceita, long valor, boolean padrao, String motivo) {
        this.aceita = aceita;
        this.valor = valor;
        this.padrao = padrao;
        this.motivo = motivo;
    }

    private static AceitacaoDeCalibragem aceita(long valor, boolean padrao, String motivo) {
        return new AceitacaoDeCalibragem(true, valor, padrao, motivo);
    }

    /**
     * Recusa nunca traz numero: {@link #valor()} vale zero para que nada seja gravado.
     *
     * Publica porque a faixa de um numero nao e a unica razao de recusa: o perfil de calibragem
     * ({@link PerfilDeCalibragem#validar}) tambem recusa quando o numero digitado esta certo e a
     * ordem com os vizinhos esta errada, e essa frase nao nasce da conta de faixa.
     */
    public static AceitacaoDeCalibragem recusa(String motivo) {
        return new AceitacaoDeCalibragem(false, 0L, false, motivo);
    }

    /**
     * O numero que a loja escreveu para uma alavanca de milissegundos, hertz ou por cento.
     *
     * A faixa e fechada nos dois lados, e a recusa cita os dois limites mesmo quando so um
     * deles foi furado: quem digitou um numero torto precisa saber onde a porta esta, nao
     * apenas em qual lado errou.
     */
    public static AceitacaoDeCalibragem lerNumero(String nome, String unidade, String crua, long minimo,
            long maximo, long padrao) {
        String faixa = "escreva entre " + minimo + " e " + maximo + " " + unidade + " em " + nome;
        if (crua == null || crua.trim().isEmpty()) {
            return recusa("falta o numero: " + faixa + ", nada foi gravado");
        }
        String limpa = crua.trim();
        long lido;
        try {
            lido = Long.parseLong(limpa);
        } catch (NumberFormatException naoNumero) {
            return recusa("[" + limpa + "] nao e um numero: " + faixa + ", nada foi gravado");
        }
        if (lido < minimo || lido > maximo) {
            return recusa("[" + limpa + "] fora da faixa: " + faixa + ", nada foi gravado");
        }
        if (lido == padrao) {
            return aceita(lido, true, "de volta ao padrao da casa em " + nome + ": " + padrao + " " + unidade);
        }
        return aceita(lido, false, "ajuste da loja em " + nome + ": " + limpa + " " + unidade);
    }

    /**
     * O numero que a loja escreveu para uma alavanca de liga/desliga.
     *
     * So "0" e "1" passam, e o texto "ligado" nao passa: a ponte de navegador e o disco ja
     * guardam 0 e 1, e aceitar sinonimos criaria duas maneiras de escrever a mesma escolha
     * num arquivo que alguem vai ter de ler a mano uma vez que a loja chamar suporte.
     */
    public static AceitacaoDeCalibragem lerLigado(String nome, String crua, long padrao) {
        String limpa = crua == null ? "" : crua.trim();
        if ("1".equals(limpa)) {
            return aceita(1L, padrao == 1L, escolha(nome, "ligado", padrao == 1L));
        }
        if ("0".equals(limpa)) {
            return aceita(0L, padrao == 0L, escolha(nome, "desligado", padrao == 0L));
        }
        return recusa("escolha ligado ou desligado em " + nome + ", nada foi gravado");
    }

    private static String escolha(String nome, String texto, boolean igualAoPadrao) {
        return igualAoPadrao
                ? "de volta ao padrao da casa em " + nome + ": " + texto
                : "ajuste da loja em " + nome + ": " + texto;
    }

    public boolean aceita() {
        return aceita;
    }

    /** O numero a gravar. Zero numa recusa -- e zero nao se grava, se descarta. */
    public long valor() {
        return valor;
    }

    /** A loja pediu exatamente o numero da casa: a tela diz "de volta ao padrao". */
    public boolean voltouAoPadrao() {
        return aceita && padrao;
    }

    public String motivo() {
        return motivo;
    }

    /** O valor como a coluna `valor` de config o recebe. */
    public String valorComoTexto() {
        return String.valueOf(valor);
    }

    @Override
    public String toString() {
        return (aceita ? "aceito " : "recusa ") + motivo;
    }
}
