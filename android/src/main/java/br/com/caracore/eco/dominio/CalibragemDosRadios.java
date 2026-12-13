// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Os tres canais de presenca vistos pela calibragem: janela de silencio do Bluetooth,
 * do WiFi e do registro de clientes, cadencia de amostragem e descoberta classica.
 *
 * O que esta classe e: a dona da faixa de cada numero. A tela nao inventa teto nem
 * piso -- ela pergunta daqui -- porque o preco de um numero fora do razoavel nao e uma
 * excecao na janela do programador, e a loja lendo saida onde houve apenas um anuncio
 * atrasado. Cada chave guarda o valor que o observador consome hoje, e a faixa existe
 * para o operador poder se afastar dela sem sair do que o radio aguenta.
 *
 * A regra de recusa, que a cartilha cobra: ausencia de chave e o padrao da casa (um
 * aparelho que ninguem calibrou faz o que faz hoje), e chave torta tambem volta ao
 * padrao -- nunca ao extremos, nunca a zero. O motivo de cada volta e uma linha para o
 * lojista, com o numero cru que ele gravou. Silencio aqui seria a tela mostrando um
 * numero que o aparelho nao esta usando.
 *
 * Por que o {@link Parametro#DESCOBERTA_CLASSICA_LIGADA} recusa para o lado de
 * desligar, ao contrario do `ligadoDe` da camada de dados, que le "nao zero" como
 * ligado: descoberta classica e a unica alavanca desta tela que acende o radio por
 * conta propria, entao o erro caro e o otimismo. Um parse generoso custaria bateria em
 * toda a loja ate o proximo carregamento; desligar por engano so custa um cliente nao
 * contado, e o proprio motivo na tela diz o que aconteceu.
 *
 * Quem consome isto: a tela de calibragem (o que cada faixa vale, o que foi recusado) e
 * o caminho de leitura que hoje usa os literais do observador. Estas chaves ainda nao
 * entram em `popularPadroes`, entao num arquivo virgem a calibragem devolve exatamente
 * o que o aparelho ja faz -- e por isso a onda que liga a tela nao muda medida nenhuma.
 */
public final class CalibragemDosRadios {

    /** As seis alavancas, com a chave do disco e a faixa que a tela mostra. */
    public enum Parametro {
        JANELA_BLUETOOTH("janela_sem_sinal_bluetooth_ms", 30_000L, 600_000L, 90_000L, false,
                "janela sem sinal do Bluetooth", "ble"),
        AMOSTRAGEM_BLUETOOTH("amostragem_bluetooth_ms", 5_000L, 120_000L, 30_000L, false,
                "cadencia de amostragem do Bluetooth", "ble"),
        JANELA_REDE("janela_sem_sinal_rede_ms", 30_000L, 600_000L, 90_000L, false,
                "janela sem sinal da rede", "wifi"),
        VARREDURA_WIFI("varredura_wifi_ms", 2_000L, 60_000L, 5_000L, false, "janela de varredura do Wi-Fi", "wifi"),
        INTERVALO_DESCOBERTA("intervalo_descoberta_ms", 5_000L, 300_000L, 15_000L, false,
                "intervalo de rearme da descoberta", "classico"),
        DESCOBERTA_CLASSICA_LIGADA("descoberta_classica_ligada", 0L, 1L, 1L, true, "descoberta classica", "classico");

        private final String chave;
        private final long minimo;
        private final long maximo;
        private final long padrao;
        private final boolean ligado;
        private final String nome;
        private final String bloco;

        Parametro(String chave, long minimo, long maximo, long padrao, boolean ligado, String nome,
                String bloco) {
            this.chave = chave;
            this.minimo = minimo;
            this.maximo = maximo;
            this.padrao = padrao;
            this.ligado = ligado;
            this.nome = nome;
            this.bloco = bloco;
        }

        /** O nome da linha na tabela de ajustes. */
        public String chave() {
            return chave;
        }

        /**
         * O bloco da tela onde esta alavanca mora: "ble", "wifi" ou "classico". A agrupacao
         * vem daqui e nao da interface para que reordenar a pagina nao crie uma segunda
         * opiniao sobre o que e leitura principal e o que e descoberta complementar.
         */
        public String bloco() {
            return bloco;
        }

        /** Como a alavanca se chama na frase que o lojista le, em uma linha e sem acento. */
        public String nome() {
            return nome;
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

        /** Ligado/desligado, em vez de numero em milissegundos. */
        public boolean ehLigado() {
            return ligado;
        }

        /** A unidade que a tela escreve depois do numero. */
        public String unidade() {
            return ligado ? "ligado ou desligado" : "ms";
        }
    }

    private final Map<Parametro, Long> valores;
    private final Map<Parametro, String> motivos;
    private final Map<Parametro, Boolean> ajustadas;

    private CalibragemDosRadios(Map<Parametro, Long> valores, Map<Parametro, String> motivos,
            Map<Parametro, Boolean> ajustadas) {
        this.valores = valores;
        this.motivos = motivos;
        this.ajustadas = ajustadas;
    }

    /**
     * A leitura do que o disco guarda. O mapa e copiado de proposito: a mesma instancia
     * aberta em duas telas nao pode mudar de ideia quando a camada de dados reutiliza o
     * mapa que ela devolve, e uma conta de presenca nao se recalcula no meio da pasada.
     */
    public static CalibragemDosRadios deConfig(Map<String, String> config) {
        Map<String, String> espelho = new HashMap<String, String>(config);
        Map<Parametro, Long> valores = new EnumMap<Parametro, Long>(Parametro.class);
        Map<Parametro, String> motivos = new EnumMap<Parametro, String>(Parametro.class);
        Map<Parametro, Boolean> ajustadas = new EnumMap<Parametro, Boolean>(Parametro.class);
        for (Parametro parametro : Parametro.values()) {
            String crua = espelho.get(parametro.chave());
            ajustadas.put(parametro, Boolean.valueOf(crua != null));
            if (parametro.ehLigado()) {
                long lido = leLigado(parametro, crua, motivos);
                valores.put(parametro, Long.valueOf(lido));
            } else {
                valores.put(parametro, Long.valueOf(leNumero(parametro, crua, motivos)));
            }
        }
        return new CalibragemDosRadios(valores, motivos, ajustadas);
    }

    /** O numero em milissegundos, ou 0 e 1 no caso de ligado/desligado. */
    public long valorDe(Parametro parametro) {
        return valores.get(parametro).longValue();
    }

    /** A descoberta classica ativa: o unico canal desta tela que acende o radio sozinho. */
    public boolean descobertaClassicaLigada() {
        return valorDe(Parametro.DESCOBERTA_CLASSICA_LIGADA) == 1L;
    }

    /**
     * A linha que a tela mostra ao lado do numero: de onde ele veio. Nunca vazia, porque
     * "padrao" tambem e uma resposta que o lojista tem direito de ler.
     */
    public String motivoDe(Parametro parametro) {
        return motivos.get(parametro);
    }

    /** Alguem gravou esta chave? Distingue o padrao da casa do ajuste que a loja fez. */
    public boolean ajustada(Parametro parametro) {
        return ajustadas.get(parametro).booleanValue();
    }

    // ---------------------------------------------------------------- a tela

    /**
     * As seis alavancas na ordem em que a tela as escreve, cada uma com a faixa, o numero
     * vigente e o motivo. A ordem e a do enum de proposito: assim o bloco de Bluetooth vem
     * antes do de rede, e o rearme da descoberta antes da propria descoberta, que e a ordem
     * em que o radio acorda nelas.
     */
    public List<FilaDeCalibragem> linhasDaTela() {
        List<FilaDeCalibragem> linhas = new ArrayList<FilaDeCalibragem>(Parametro.values().length);
        for (Parametro parametro : Parametro.values()) {
            linhas.add(new FilaDeCalibragem(parametro.chave(), parametro.nome(), parametro.bloco(),
                    parametro.unidade(), parametro.minimo(), parametro.maximo(), parametro.padrao(),
                    valorDe(parametro), ajustada(parametro), parametro.ehLigado(), motivoDe(parametro)));
        }
        return linhas;
    }

    /**
     * Quem e a alavanca desta chave do disco; null quando a chave nao e desta tela.
     *
     * Null e a resposta certa porque a camada de dados tem de poder perguntar "isto e seu?"
     * para as nove chaves da calibragem sem excecao no caminho: uma chave de fora e o
     * caminho normal, nao um erro de programacao.
     */
    public static Parametro deChave(String chave) {
        if (chave == null) {
            return null;
        }
        for (Parametro parametro : Parametro.values()) {
            if (parametro.chave().equals(chave)) {
                return parametro;
            }
        }
        return null;
    }

    /**
     * O teste do numero que a loja digitou, antes de qualquer escrita.
     *
     * Ler e escrever nao tem a mesma regra de erro: a leitura de um disco torto volta ao
     * padrao da casa para o aparelho continuar contando cliente, e a escrita recusa para que
     * a tela diga em voz alta o que aconteceu. Uma escrita generosa gravaria o padrao por
     * baixo do numero digitado, e a loja sairia da calibragem acreditando que encurtou a
     * janela quando ela continua do tamanho de sempre.
     */
    public static AceitacaoDeCalibragem validar(Parametro parametro, String crua) {
        return parametro.ehLigado()
                ? AceitacaoDeCalibragem.lerLigado(parametro.nome(), crua, parametro.padrao())
                : AceitacaoDeCalibragem.lerNumero(parametro.nome(), parametro.unidade(), crua,
                        parametro.minimo(), parametro.maximo(), parametro.padrao());
    }

    // ------------------------------------------------------------------ leitura

    private static long leNumero(Parametro parametro, String crua, Map<Parametro, String> motivos) {
        if (crua == null) {
            motivos.put(parametro, "padrao da casa: o disco nao tem esta chave");
            return parametro.padrao();
        }
        String limpa = crua.trim();
        if (limpa.isEmpty()) {
            motivos.put(parametro, "valor vazio no disco: ficou o padrao da casa " + parametro.padrao()
                    + " " + parametro.unidade());
            return parametro.padrao();
        }
        long lido;
        try {
            lido = Long.parseLong(limpa);
        } catch (NumberFormatException naoNumero) {
            motivos.put(parametro, "[" + limpa + "] nao e um numero: ficou o padrao da casa "
                    + parametro.padrao() + " " + parametro.unidade());
            return parametro.padrao();
        }
        if (lido < parametro.minimo()) {
            motivos.put(parametro, "[" + limpa + "] abaixo do piso de " + parametro.minimo() + " "
                    + parametro.unidade() + ": ficou o padrao da casa " + parametro.padrao());
            return parametro.padrao();
        }
        if (lido > parametro.maximo()) {
            motivos.put(parametro, "[" + limpa + "] acima do teto de " + parametro.maximo() + " "
                    + parametro.unidade() + ": ficou o padrao da casa " + parametro.padrao());
            return parametro.padrao();
        }
        motivos.put(parametro, "ajuste da loja: " + limpa + " " + parametro.unidade());
        return lido;
    }

    private static long leLigado(Parametro parametro, String crua, Map<Parametro, String> motivos) {
        if (crua == null) {
            motivos.put(parametro, "padrao da casa: ligado, como era antes de existir esta tela");
            return 1L;
        }
        String limpa = crua.trim();
        if ("1".equals(limpa)) {
            motivos.put(parametro, "ajuste da loja: ligado");
            return 1L;
        }
        if ("0".equals(limpa)) {
            motivos.put(parametro, "ajuste da loja: desligado");
            return 0L;
        }
        // O lado conservador e desligar, e o cabecalho da classe diz por que isto nao
        // segue o "nao zero" generoso da camada de dados.
        String valor = limpa.isEmpty() ? "vazio" : "[" + limpa + "]";
        motivos.put(parametro, "descoberta classica desligada: " + valor
                + " nao e 0 nem 1, e radio extra nao liga por interpretacao");
        return 0L;
    }
}
