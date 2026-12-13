// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * O tom de chamada do fone USB, em amostras assinadas de 16 bits a 48 kHz.
 *
 * Escrito antes de existir quem o toca: nao ha servico de audio no aparelho ainda (nenhum
 * `AudioTrack`, nenhum `ToneGenerator` no repo), e a onda que ligar a chamada vai ler
 * daqui em vez de carregar a formula junto do soquete. e o mesmo desenho de
 * {@code SubidaDeEsquema}, gravada antes da primeira subida: a regra se escreve e se
 * confere na mesa quando ela ainda e so conta, nao no aparelho depois do susto.
 *
 * Por que a forma de onda mora no dominio e nao no servico: a decisao -- que frequencia,
 * quanto tempo, com que rampa -- e a mesma em qualquer motor de audio, e a bancada nao tem
 * fone nenhum. Guardando a formula aqui, a cartilha de mesa ouve o mesmo som que o aparelho
 * vai tocar, e o que a tela de calibragem mostra e a conta, nao uma descricao dela.
 *
 * A rampa de entrada e saida nao e enfeite: o sinal comeca e termina em zero de
 * proposito, porque um degrau no inicio de uma chamada e o estalo que o lojista ouve
 * no balcao com fila. Dez milissegundos e o tempo que a orelha nao confunde com o tom.
 *
 * A recusa segue a calibragem dos canais de presenca: ausencia da chave e o padrao da
 * casa, valor fora da faixa volta ao padrao com o limite escrito no motivo. Um teto
 * generoso aqui custaria ao aparelho pedir ao motor de audio uma cadencia que a porta
 * USB recusa, e a chamada nao sairia.
 */
public final class PerfilDeSinalUsb {

    /** As tres chaves que a tela de calibragem escreve para o tom. */
    public static final String CHAVE_FREQUENCIA = "tom_frequencia_hz";
    public static final String CHAVE_DURACAO = "tom_duracao_ms";
    public static final String CHAVE_NIVEL = "tom_nivel";

    /** A cadencia que o aparelho fala com o conversor: nao e escolha do lojista. */
    public static final int TAXA_POR_SEGUNDO = 48_000;

    /** Altura maxima de uma amostra assinada de 16 bits, antes do corte. */
    public static final int TOPO_DA_AMOSTRA = 32_767;

    public static final int PISO_FREQUENCIA_HZ = 100;
    public static final int TETO_FREQUENCIA_HZ = 4_000;
    public static final long PISO_DURACAO_MS = 50L;
    public static final long TETO_DURACAO_MS = 3_000L;
    public static final int PISO_NIVEL = 0;
    public static final int TETO_NIVEL = 100;

    private static final int PADRAO_FREQUENCIA_HZ = 440;
    private static final long PADRAO_DURACAO_MS = 300L;
    private static final int PADRAO_NIVEL = 60;

    /**
     * As tres chaves do tom, na ordem em que a tela as mostra: o que se ouve, por quanto
     * tempo, com que altura. A ordem e fixa porque a calibragem se le de cima para baixo e o
     * nivel no meio da pagina faria a loja procurar o volume depois de ja ter ouvido o tom.
     */
    public enum ChaveDoTom {
        FREQUENCIA(CHAVE_FREQUENCIA, "frequencia do tom", "hz", PISO_FREQUENCIA_HZ, TETO_FREQUENCIA_HZ,
                PADRAO_FREQUENCIA_HZ),
        DURACAO(CHAVE_DURACAO, "duracao do toque", "ms", PISO_DURACAO_MS, TETO_DURACAO_MS, PADRAO_DURACAO_MS),
        NIVEL(CHAVE_NIVEL, "altura do som", "por cento", PISO_NIVEL, TETO_NIVEL, PADRAO_NIVEL);

        private final String chave;
        private final String nome;
        private final String unidade;
        private final long minimo;
        private final long maximo;
        private final long padrao;

        ChaveDoTom(String chave, String nome, String unidade, long minimo, long maximo, long padrao) {
            this.chave = chave;
            this.nome = nome;
            this.unidade = unidade;
            this.minimo = minimo;
            this.maximo = maximo;
            this.padrao = padrao;
        }

        public String chave() {
            return chave;
        }

        public String nome() {
            return nome;
        }

        /** Os tres ajustes do tom moram no bloco de audio da tela. */
        public String bloco() {
            return "audio";
        }

        public String unidade() {
            return unidade;
        }

        public long minimo() {
            return minimo;
        }

        public long maximo() {
            return maximo;
        }

        public long padrao() {
            return padrao;
        }
    }

    /** Dez milissegundos de rampa em cada ponta: o bastante para o degrau nao estalar. */
    private static final int RAMPA_MS = 10;

    private final int frequenciaHz;
    private final long duracaoMs;
    private final int nivel;
    private final Map<String, String> motivos;
    private final Set<String> ajustadas;

    private PerfilDeSinalUsb(int frequenciaHz, long duracaoMs, int nivel, Map<String, String> motivos,
            Set<String> ajustadas) {
        this.frequenciaHz = frequenciaHz;
        this.duracaoMs = duracaoMs;
        this.nivel = nivel;
        this.motivos = motivos;
        this.ajustadas = ajustadas;
    }

    /** Copia o mapa de proposito: o perfil aberto nao segue o disco que o reutilizou. */
    public static PerfilDeSinalUsb deConfig(Map<String, String> config) {
        Map<String, String> disco = new HashMap<String, String>(config);
        Map<String, String> motivos = new HashMap<String, String>();
        Set<String> ajustadas = new HashSet<String>();
        if (disco.containsKey(CHAVE_FREQUENCIA)) {
            ajustadas.add(CHAVE_FREQUENCIA);
        }
        if (disco.containsKey(CHAVE_DURACAO)) {
            ajustadas.add(CHAVE_DURACAO);
        }
        if (disco.containsKey(CHAVE_NIVEL)) {
            ajustadas.add(CHAVE_NIVEL);
        }
        long frequencia = leInteiro(disco, CHAVE_FREQUENCIA, PISO_FREQUENCIA_HZ, TETO_FREQUENCIA_HZ,
                PADRAO_FREQUENCIA_HZ, "hz", motivos);
        long duracao = leInteiro(disco, CHAVE_DURACAO, PISO_DURACAO_MS, TETO_DURACAO_MS,
                PADRAO_DURACAO_MS, "ms", motivos);
        long nivel = leInteiro(disco, CHAVE_NIVEL, PISO_NIVEL, TETO_NIVEL, PADRAO_NIVEL, "por cento", motivos);
        return new PerfilDeSinalUsb((int) frequencia, duracao, (int) nivel, motivos, ajustadas);
    }

    public int frequenciaHz() {
        return frequenciaHz;
    }

    public long duracaoMs() {
        return duracaoMs;
    }

    /** A altura do som em por cento da amostra cheia: zero e silencio escolhido, nao recusa. */
    public int nivel() {
        return nivel;
    }

    public long amostras() {
        return duracaoMs * TAXA_POR_SEGUNDO / 1000L;
    }

    /** Quantas amostras cabem em um ciclo do tom: a conta que a cartilha confere. */
    public double periodoEmAmostras() {
        return (double) TAXA_POR_SEGUNDO / (double) frequenciaHz;
    }

    /**
     * O formato como o lojista e o motorista de audio o leem, numa linha so. A taxa e
     * fixa porque quem escolhe a cadencia e o conversor do aparelho, nao a tela.
     */
    public String formatoAberto() {
        return TAXA_POR_SEGUNDO + " Hz, s16le, mono, " + duracaoMs + " ms, tom de " + frequenciaHz + " hz";
    }

    /**
     * A amostra assinada na posicao {@code indice}, ja com a rampa aplicada.
     *
     * O indice fora do som lanca nomeando o indice e o total: quem chama isto num laco
     * de escrita USB precisa saber se errou o laco ou errou o perfil.
     */
    public int amostra(int indice) {
        int total = (int) amostras();
        if (indice < 0 || indice >= total) {
            throw new IndexOutOfBoundsException("amostra " + indice + " fora do som de " + total + " amostras");
        }
        if (nivel == 0) {
            return 0;
        }
        return (int) Math.round(alturaDePico() * rampa(indice, total)
                * Math.sin(2.0 * Math.PI * frequenciaHz * indice / (double) TAXA_POR_SEGUNDO));
    }

    /**
     * O envelope de 0 a 1 nas duas pontas. Num som mais curto que o dobro da rampa, a
     * rampa encolhe junto: melhor um degrau suave em meio periodo do que um som que
     * nunca chega a tocar, e a cartilha cobra o pico justamente no padrao de 300 ms.
     */
    private static double rampa(int indice, int total) {
        int rampa = Math.min(RAMPA_MS * TAXA_POR_SEGUNDO / 1000, (total - 1) / 2);
        if (rampa <= 0) {
            return 1.0;
        }
        int entrada = indice;
        int saida = total - 1 - indice;
        return (double) Math.min(Math.min(entrada, saida), rampa) / (double) rampa;
    }

    /** A linha que a tela mostra ao lado do numero: de onde ele veio. */
    public String motivoDe(String chave) {
        String motivo = motivos.get(chave);
        return motivo == null ? "padrao da casa: o disco nao tem esta chave" : motivo;
    }

    public boolean ajustada(String chave) {
        return ajustadas.contains(chave);
    }

    // ------------------------------------------------------------------ a tela

    /**
     * Os tres ajustes do tom, cada um com a faixa que o motor de audio aguenta, o numero
     * vigente e o motivo de onde ele veio.
     */
    public List<FilaDeCalibragem> linhasDaTela() {
        List<FilaDeCalibragem> linhas = new ArrayList<FilaDeCalibragem>(ChaveDoTom.values().length);
        for (ChaveDoTom chave : ChaveDoTom.values()) {
            linhas.add(new FilaDeCalibragem(chave.chave(), chave.nome(), chave.bloco(), chave.unidade(),
                    chave.minimo(), chave.maximo(), chave.padrao(), valorDe(chave), ajustada(chave.chave()),
                    false, motivoDe(chave.chave())));
        }
        return linhas;
    }

    /** A chave do disco e de qual ajuste do tom; null quando a tela nao e daqui. */
    public static ChaveDoTom deChave(String chave) {
        if (chave == null) {
            return null;
        }
        for (ChaveDoTom candidata : ChaveDoTom.values()) {
            if (candidata.chave().equals(chave)) {
                return candidata;
            }
        }
        return null;
    }

    /**
     * O numero que a loja digitou para um ajuste do tom, julgado antes de gravar.
     *
     * Chave que nao e do tom devolve null: quem chama decide quem e o dono, e uma excecao
     * aqui seria o app inteiro parando por um nome escrito errado num campo de tela.
     */
    public static AceitacaoDeCalibragem validar(String chave, String crua) {
        ChaveDoTom doTom = deChave(chave);
        return doTom == null ? null : validar(doTom, crua);
    }

    public static AceitacaoDeCalibragem validar(ChaveDoTom chave, String crua) {
        return AceitacaoDeCalibragem.lerNumero(chave.nome(), chave.unidade(), crua, chave.minimo(),
                chave.maximo(), chave.padrao());
    }

    /**
     * A altura que o motor de audio vai escrever no pico, em amostras assinadas.
     *
     * A tela mostra este numero ao lado do controle de altura para a loja entender o que
     * "80 por cento" quer dizer em termos do que o conversor ve, e para a cartilha conferir
     * que nenhuma escolha possivel estoura os 32.767 de uma amostra de 16 bits.
     */
    public int alturaDePico() {
        if (nivel == 0) {
            return 0;
        }
        return (int) Math.round(TOPO_DA_AMOSTRA * (double) nivel / 100.0);
    }

    /** O numero vigente de um ajuste do tom, lido pela tela. */
    private long valorDe(ChaveDoTom chave) {
        if (chave == ChaveDoTom.FREQUENCIA) {
            return frequenciaHz;
        }
        if (chave == ChaveDoTom.DURACAO) {
            return duracaoMs;
        }
        return nivel;
    }

    // ------------------------------------------------------------------ leitura

    private static long leInteiro(Map<String, String> disco, String chave, long piso, long teto, long padrao,
            String unidade, Map<String, String> motivos) {
        String crua = disco.get(chave);
        if (crua == null) {
            motivos.put(chave, "padrao da casa: o disco nao tem esta chave");
            return padrao;
        }
        String limpa = crua.trim();
        if (limpa.isEmpty()) {
            motivos.put(chave, "valor vazio no disco: ficou o padrao da casa " + padrao + " " + unidade);
            return padrao;
        }
        long lido;
        try {
            lido = Long.parseLong(limpa);
        } catch (NumberFormatException naoNumero) {
            motivos.put(chave, "[" + limpa + "] nao e um numero: ficou o padrao da casa " + padrao + " "
                    + unidade);
            return padrao;
        }
        if (lido < piso) {
            motivos.put(chave, "[" + limpa + "] abaixo do piso de " + piso + " " + unidade
                    + ": ficou o padrao da casa " + padrao);
            return padrao;
        }
        if (lido > teto) {
            motivos.put(chave, "[" + limpa + "] acima do teto de " + teto + " " + unidade
                    + ": ficou o padrao da casa " + padrao);
            return padrao;
        }
        motivos.put(chave, "ajuste da loja: " + limpa + " " + unidade);
        return lido;
    }
}
