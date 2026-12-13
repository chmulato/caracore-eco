// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * O perfil de calibragem de uma fonte: os numeros que governam como aquela fonte decide se alguem
 * entrou, se esta firme e se saiu -- mais o chao e o teto de cada um deles.
 *
 * O que esta classe e: a dona da faixa e da ordem desses numeros. A tela nao inventa teto, o disco
 * nao guarda numero solto, e quem gravar passa por aqui.
 *
 * O que esta classe **nao** e: a autoridade do que a leitura de hoje usa. A contagem viva sai de
 * {@link ZonaConfig} (limiar e janela por zona, gravados na tabela `zona`) e das seis alavancas de
 * {@link CalibragemDosRadios} (as janelas do observador de cobertura). O perfil e o padrao que uma
 * zona nova recebe e o alvo da sugestao da sonda de ruido; por isso ele confere a mesma ordem que
 * {@code ZonaConfig} exige no construtor (margem minima de dB, piso abaixo da saida, perda depois do
 * silencio) e devolve aviso quando os dois lados do arquivo discordam. Discordar em silencio custaria
 * a loja calibrar um numero que o aparelho nao olha.
 *
 * As chaves vao para a mesma tabela `config` da calibragem de radio, com o prefixo
 * `perfil_<fonte>_`. Nada de tabela nova: o instrumento da casa pina a quantidade de tabelas do
 * arquivo ({@code ferramentas/ProvaCamadaDados.java:206}), e o mecanismo de ida e volta -- INSERT OR
 * REPLACE, transacao unica, tudo-ou-nada por lote -- ja existe e ja tem cartilha.
 *
 * A regra de leitura e a da onda do radio: ausencia de chave e o padrao da casa, e chave torta tambem
 * volta ao padrao com um motivo legivel. A de escrita e a contraria -- recusa e cita a faixa --,
 * porque gravar por baixo do numero digitado deixaria a loja achando que encurtou uma janela que
 * continua do tamanho de sempre.
 */
public final class PerfilDeCalibragem {

    /** A banda fisica de dBm que {@link Leitura} aceita: -120 = radio mudo, 0 = impossivel. */
    public static final int DBM_MIUDO = -120;
    public static final int DBM_GRUDO = 0;

    /** O prefixo de toda chave de perfil no disco. */
    public static final String PREFIXO = "perfil_";

    /**
     * O prefixo da foto da ultima sondagem.
     *
     * A sugestao da sonda e gravada separada do numero vigente de proposito: ela espera a loja decidir, e uma
     * sugestao aplicada sozinha mudaria a contagem da loja antes de alguem ter apertado o botao. Os sufixos sao
     * os mesmos de {@link Chave}, para a foto caber na mesma tela que o perfil.
     */
    public static final String PREFIXO_SONDAGEM = "sondagem_";

    /** A foto da sondagem: quando rodou. */
    public static final String SUFIXO_INSTANTE = "instante_ms";

    /** A foto da sondagem: com que confianca. */
    public static final String SUFIXO_CONFIABILIDADE = "confiabilidade";

    /** A espera maxima de uma chamada serial: acima disso a loja esta parada olhando a tela. */
    public static final long ESPERA_SERIAL_MAXIMA_MS = 15_000L;

    /** Cada numero que um perfil guarda, com a faixa e as fontes onde ele mora. */
    public enum Chave {

        RSSI_ENTRADA("rssi_entrada", "limiar de entrada", "dBm", -101L, -40L, -68L, false,
                FonteDeCalibragem.BLUETOOTH_BAIXA_ENERGIA),
        RSSI_SAIDA("rssi_saida", "limiar de saida", "dBm", -110L, -50L, -84L, false,
                FonteDeCalibragem.BLUETOOTH_BAIXA_ENERGIA),
        RSSI_PISO("rssi_piso", "piso de ruido", "dBm", -120L, -80L, -95L, false,
                FonteDeCalibragem.BLUETOOTH_BAIXA_ENERGIA),
        VOTOS_ENTRADA("votos_entrada", "amostras antes de contar", "amostras", 1L, 8L, 3L, false,
                FonteDeCalibragem.BLUETOOTH_BAIXA_ENERGIA, FonteDeCalibragem.REDE_LOCAL,
                FonteDeCalibragem.BLUETOOTH_CLASSICO),
        PERMANENCIA_MS("permanencia_ms", "tempo firme antes de contar", "ms", 1_000L, 120_000L, 6_000L, false,
                FonteDeCalibragem.BLUETOOTH_BAIXA_ENERGIA, FonteDeCalibragem.REDE_LOCAL,
                FonteDeCalibragem.BLUETOOTH_CLASSICO),
        SILENCIO_MS("silencio_ms", "tempo sem sinal ate virar saida", "ms", 2_000L, 300_000L, 16_000L, false,
                FonteDeCalibragem.BLUETOOTH_BAIXA_ENERGIA, FonteDeCalibragem.REDE_LOCAL,
                FonteDeCalibragem.BLUETOOTH_CLASSICO),
        PERDA_MS("perda_ms", "tempo sem nenhuma resposta", "ms", 5_000L, 600_000L, 45_000L, false,
                FonteDeCalibragem.BLUETOOTH_BAIXA_ENERGIA, FonteDeCalibragem.REDE_LOCAL,
                FonteDeCalibragem.BLUETOOTH_CLASSICO),
        SONDAGEM_JANELA_MS("sondagem_janela_ms", "janela da medicao de ruido", "ms", 1_000L, 300_000L, 30_000L,
                false, FonteDeCalibragem.BLUETOOTH_BAIXA_ENERGIA, FonteDeCalibragem.REDE_LOCAL,
                FonteDeCalibragem.BLUETOOTH_CLASSICO),
        SONDAGEM_AMOSTRAS("sondagem_amostras", "amostras antes de sugerir", "amostras", 5L, 200L, 5L, false,
                FonteDeCalibragem.BLUETOOTH_BAIXA_ENERGIA, FonteDeCalibragem.REDE_LOCAL,
                FonteDeCalibragem.BLUETOOTH_CLASSICO),
        PONTE_LIGADA("ponte_ligada", "ponte serial do USB-C", "ligado ou desligado", 0L, 1L, 0L, true,
                FonteDeCalibragem.USB_SERIAL),
        TAXA_BAUD("taxa_baud", "velocidade do barramento", "bits por segundo", 9_600L, 921_600L, 115_200L, false,
                FonteDeCalibragem.USB_SERIAL),
        PRAZO_SERIAL_MS("prazo_serial_ms", "espera maxima por resposta", "ms", 50L, 5_000L, 800L, false,
                FonteDeCalibragem.USB_SERIAL),
        TENTATIVAS("tentativas", "repeticoes antes de desistir", "tentativas", 0L, 5L, 2L, false,
                FonteDeCalibragem.USB_SERIAL),
        QUADRO_MAXIMO("quadro_maximo", "tamanho maximo do quadro", "bytes", 16L, 512L, 128L, false,
                FonteDeCalibragem.USB_SERIAL);

        private final String sufixo;
        private final String nome;
        private final String unidade;
        private final long minimo;
        private final long maximo;
        private final long padrao;
        private final boolean ligado;
        private final Set<FonteDeCalibragem> fontes;

        Chave(String sufixo, String nome, String unidade, long minimo, long maximo, long padrao, boolean ligado,
                FonteDeCalibragem... donas) {
            this.sufixo = sufixo;
            this.nome = nome;
            this.unidade = unidade;
            this.minimo = minimo;
            this.maximo = maximo;
            this.padrao = padrao;
            this.ligado = ligado;
            this.fontes = EnumSet.copyOf(Arrays.asList(donas));
        }

        /** A palavra que vem depois de `perfil_<fonte>_` no disco. */
        public String sufixo() {
            return sufixo;
        }

        /** Como o numero se chama na frase de balcao, em uma linha e sem acento. */
        public String nome() {
            return nome;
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

        /** Liga/desliga em vez de numero: vira par de botoes na tela. */
        public boolean ehLigado() {
            return ligado;
        }

        /** As fontes que tem este numero; fonte que nao tem nao mostra a linha. */
        public Set<FonteDeCalibragem> fontes() {
            return Collections.unmodifiableSet(fontes);
        }

        /** Esta fonte guarda este numero? */
        public boolean pertence(FonteDeCalibragem fonte) {
            return fontes.contains(fonte);
        }
    }

    private final FonteDeCalibragem fonte;
    private final Map<Chave, Long> valores;
    private final Map<Chave, String> motivos;
    private final Set<Chave> ajustadas;
    private final List<String> avisos;

    private PerfilDeCalibragem(FonteDeCalibragem fonte, Map<Chave, Long> valores, Map<Chave, String> motivos,
            Set<Chave> ajustadas, List<String> avisos) {
        this.fonte = fonte;
        this.valores = valores;
        this.motivos = motivos;
        this.ajustadas = ajustadas;
        this.avisos = avisos;
    }

    /** A chave do disco para um numero de uma fonte. */
    public static String chaveDeDisco(FonteDeCalibragem fonte, Chave chave) {
        return PREFIXO + fonte.chave() + "_" + chave.sufixo;
    }

    /**
     * Quem e o numero desta chave do disco; null quando a chave nao e de perfil nenhum.
     *
     * Null e a resposta certa porque a escrita recebe o mapa inteiro da tela e tem de separar o que e
     * perfil do que e alavanca de radio sem lancar excecao no caminho normal.
     */
    public static PontoDePerfil deChaveDeDisco(String chave) {
        if (chave == null) {
            return null;
        }
        String limpa = chave.trim();
        if (!limpa.startsWith(PREFIXO)) {
            return null;
        }
        for (FonteDeCalibragem fonte : FonteDeCalibragem.values()) {
            String prefixo = PREFIXO + fonte.chave() + "_";
            if (!limpa.startsWith(prefixo)) {
                continue;
            }
            String sufixo = limpa.substring(prefixo.length());
            for (Chave candidata : Chave.values()) {
                if (candidata.sufixo.equals(sufixo) && candidata.pertence(fonte)) {
                    return new PontoDePerfil(fonte, candidata);
                }
            }
            return null;
        }
        return null;
    }

    /** O perfil inteiro no padrao da casa, sem nada gravado. */
    public static PerfilDeCalibragem padraoDe(FonteDeCalibragem fonte) {
        return deChaves(fonte, Collections.<String, String>emptyMap());
    }

    /**
     * A leitura do que o disco guarda para esta fonte.
     *
     * O mapa e espelhado de proposito, igual a onda do radio: a instancia aberta na tela nao pode
     * mudar de ideia quando a camada de dados reutiliza o mapa que devolve.
     */
    public static PerfilDeCalibragem deChaves(FonteDeCalibragem fonte, Map<String, String> disco) {
        Map<String, String> espelho = disco == null ? new HashMap<String, String>()
                : new HashMap<String, String>(disco);
        Map<Chave, Long> valores = new EnumMap<Chave, Long>(Chave.class);
        Map<Chave, String> motivos = new EnumMap<Chave, String>(Chave.class);
        Set<Chave> ajustadas = EnumSet.noneOf(Chave.class);
        for (Chave chave : Chave.values()) {
            if (!chave.pertence(fonte)) {
                continue;
            }
            String crua = espelho.get(chaveDeDisco(fonte, chave));
            if (crua != null) {
                ajustadas.add(chave);
            }
            if (chave.ehLigado()) {
                valores.put(chave, Long.valueOf(leLigado(fonte, chave, crua, motivos)));
            } else {
                valores.put(chave, Long.valueOf(leNumero(fonte, chave, crua, motivos)));
            }
        }
        return new PerfilDeCalibragem(fonte, valores, motivos, ajustadas, ordenar(fonte, valores));
    }

    public FonteDeCalibragem fonte() {
        return fonte;
    }

    /** O numero vigente desta chave, depois da faixa e da ordem conferidas. */
    public long valorDe(Chave chave) {
        Long lido = valores.get(chave);
        return lido == null ? chave.padrao : lido.longValue();
    }

    /** A linha que a tela mostra ao lado do numero: de onde ele veio. Nunca vazia. */
    public String motivoDe(Chave chave) {
        String lido = motivos.get(chave);
        return lido == null ? fonte.nomeDeLoja() + " nao tem este numero" : lido;
    }

    /** Alguem gravou esta chave? Distingue o padrao da casa do ajuste da loja. */
    public boolean ajustada(Chave chave) {
        return ajustadas.contains(chave);
    }

    /**
     * Os furos de ordem que o disco tem hoje, em frases de balcao. Lista vazia nao e "nada medido":
     * e que os numeros gravados podem ser lidos por {@code ZonaConfig} sem que o construtor dela
     * recuse.
     */
    public List<String> avisos() {
        return Collections.unmodifiableList(avisos);
    }

    public boolean temAviso() {
        return !avisos.isEmpty();
    }

    public int votosDeEntrada() {
        return (int) valorDe(Chave.VOTOS_ENTRADA);
    }

    public long permanenciaMs() {
        return valorDe(Chave.PERMANENCIA_MS);
    }

    public long silencioMs() {
        return valorDe(Chave.SILENCIO_MS);
    }

    public long perdaMs() {
        return valorDe(Chave.PERDA_MS);
    }

    public int rssiEntrada() {
        return (int) valorDe(Chave.RSSI_ENTRADA);
    }

    public int rssiSaida() {
        return (int) valorDe(Chave.RSSI_SAIDA);
    }

    public int rssiPiso() {
        return (int) valorDe(Chave.RSSI_PISO);
    }

    public long janelaDeSondagemMs() {
        return valorDe(Chave.SONDAGEM_JANELA_MS);
    }

    public int amostrasMinimasDeSondagem() {
        return (int) valorDe(Chave.SONDAGEM_AMOSTRAS);
    }

    /** A ponte serial do USB-C pode ser aberta: desligada ate existir quem mexa no conector. */
    public boolean ponteLigada() {
        return valorDe(Chave.PONTE_LIGADA) == 1L;
    }

    public long prazoSerialMs() {
        return valorDe(Chave.PRAZO_SERIAL_MS);
    }

    public int tentativasSerial() {
        return (int) valorDe(Chave.TENTATIVAS);
    }

    public int quadroMaximo() {
        return (int) valorDe(Chave.QUADRO_MAXIMO);
    }

    public long taxaDeBaud() {
        return valorDe(Chave.TAXA_BAUD);
    }

    /**
     * Os numeros desta fonte na ordem em que a tela os escreve, cada um com faixa, numero vigente,
     * origem e motivo. A ordem e a do enum de proposito: limiar antes de janela, janela antes de
     * sonda, e o liga/desliga da ponte antes dos numeros do barramento.
     */
    public List<FilaDeCalibragem> linhasDaTela() {
        List<FilaDeCalibragem> linhas = new ArrayList<FilaDeCalibragem>();
        for (Chave chave : Chave.values()) {
            if (!chave.pertence(fonte)) {
                continue;
            }
            linhas.add(new FilaDeCalibragem(chaveDeDisco(fonte, chave), chave.nome, fonte.chave(), chave.unidade,
                    chave.minimo, chave.maximo, chave.padrao, valorDe(chave), ajustada(chave), chave.ehLigado(),
                    motivoDe(chave)));
        }
        return linhas;
    }

    /** O que o perfil tem gravado hoje, em texto, pronto para voltar ao disco. */
    public Map<String, String> paraChaves() {
        Map<String, String> chaves = new LinkedHashMap<String, String>();
        for (Chave chave : Chave.values()) {
            if (!chave.pertence(fonte)) {
                continue;
            }
            chaves.put(chaveDeDisco(fonte, chave), String.valueOf(valorDe(chave)));
        }
        return chaves;
    }

    /** As chaves e os numeros do padrao da casa: e isto que "restaurar" apaga do disco. */
    public static Map<String, String> pedidosDePadrao(FonteDeCalibragem fonte) {
        return padraoDe(fonte).paraChaves();
    }

    // ------------------------------------------------------------------- a foto da sondagem

    /** A chave de disco onde a foto da sondagem guarda este numero. */
    public static String chaveDeSondagem(FonteDeCalibragem fonte, Chave chave) {
        return PREFIXO_SONDAGEM + fonte.chave() + "_" + chave.sufixo;
    }

    /** A chave de disco de um dado da foto que nao e numero de perfil (instante, confianca). */
    public static String chaveDeSondagem(FonteDeCalibragem fonte, String sufixo) {
        return PREFIXO_SONDAGEM + fonte.chave() + "_" + sufixo;
    }

    /** As chaves de perfil desta fonte, para quem precisa limpar sem adivinhar nomes. */
    public static List<String> chavesDePerfilDe(FonteDeCalibragem fonte) {
        List<String> chaves = new ArrayList<String>();
        for (Chave chave : Chave.values()) {
            if (chave.pertence(fonte)) {
                chaves.add(chaveDeDisco(fonte, chave));
            }
        }
        return chaves;
    }

    /** Os sufixos que a foto da sondagem pode ocupar: os numeros da fonte mais quando e com que folga. */
    public static List<String> chavesDeSondagemDe(FonteDeCalibragem fonte) {
        List<String> chaves = new ArrayList<String>();
        for (Chave chave : Chave.values()) {
            if (chave.pertence(fonte)) {
                chaves.add(chaveDeSondagem(fonte, chave));
            }
        }
        chaves.add(chaveDeSondagem(fonte, SUFIXO_INSTANTE));
        chaves.add(chaveDeSondagem(fonte, SUFIXO_CONFIABILIDADE));
        return chaves;
    }

    /**
     * Existe foto de sondagem guardada em alguma fonte do disco?
     *
     * Resposta do disco inteiro: quem precisa saber de uma fonte so -- e a tela sempre precisa, porque
     * mostra um cartao de sondagem por aba -- usa {@link #temSondagem(Map, FonteDeCalibragem)}.
     */
    public static boolean temSondagem(Map<String, String> disco) {
        if (disco == null || disco.isEmpty()) {
            return false;
        }
        for (String chave : disco.keySet()) {
            if (chave != null && chave.startsWith(PREFIXO_SONDAGEM)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Existe foto de sondagem guardada para esta fonte?
     *
     * Vale qualquer chave da familia da fonte, e nao so os numeros: uma foto gravada com a confianca e o
     * instante e uma decisao que a loja ainda tem pela frente, entao a tela tem de oferece-la. E a mesma
     * familia que {@code ProjetorBanco.descartarSondagem} manda embora, o que mantem a pergunta e o apagar
     * falando do mesmo conjunto.
     */
    public static boolean temSondagem(Map<String, String> disco, FonteDeCalibragem fonte) {
        if (disco == null || disco.isEmpty() || fonte == null) {
            return false;
        }
        for (String chave : chavesDeSondagemDe(fonte)) {
            if (disco.get(chave) != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * Os numeros guardados na foto da sondagem, traduzidos para as chaves de perfil.
     *
     * E o caminho do "aceitar depois": a loja fecha a tela com a sugestao na memoria, volta no dia seguinte e
     * aperta usar. O que sai daqui vai para {@link #validar} como se a loja tivesse digitado cada numero, o que
     * e exatamente o que ela esta fazendo ao aceitar.
     *
     * Chave de foto cujo numero hoje nao passaria na cerca (a loja mexeu num vizinho depois) fica de fora, e
     * quem chama ve a lista mais curta: melhor aplicar metade com aviso na tela do que o lote inteiro recusado
     * por um numero que a sonda ja nao proporia.
     */
    public static Map<String, String> pedidosDaSondagem(Map<String, String> disco, FonteDeCalibragem fonte) {
        Map<String, String> pedidos = new LinkedHashMap<String, String>();
        if (disco == null || fonte == null) {
            return pedidos;
        }
        Map<String, String> candidato = new HashMap<String, String>(disco);
        for (Chave chave : Chave.values()) {
            if (!chave.pertence(fonte)) {
                continue;
            }
            String crua = disco.get(chaveDeSondagem(fonte, chave));
            if (crua == null) {
                continue;
            }
            candidato.put(chaveDeDisco(fonte, chave), crua.trim());
            if (validar(fonte, chave, candidato, crua).aceita()) {
                pedidos.put(chaveDeDisco(fonte, chave), crua.trim());
            } else {
                candidato.remove(chaveDeDisco(fonte, chave));
            }
        }
        return pedidos;
    }

    /**
     * O teste do numero que a loja escreveu, antes de qualquer escrita.
     *
     * Dois degraus na mesma chamada: a faixa do numero sozinho -- o que {@link AceitacaoDeCalibragem}
     * ja faz para o radio -- e a ordem em relacao aos outros numeros da fonte. Conferir so o primeiro
     * deixaria a loja gravar uma saida acima da entrada e abrir o app com um detector-oscilador, que e
     * o que {@code ZonaConfig:43-66} recusa no construtor.
     *
     * @param disco o que o arquivo guarda hoje, para a ordem ser conferida contra os vizinhos
     */
    public static AceitacaoDeCalibragem validar(FonteDeCalibragem fonte, Chave chave, Map<String, String> disco,
            String crua) {
        if (fonte == null || chave == null || !chave.pertence(fonte)) {
            return AceitacaoDeCalibragem.recusa("chave que nao e de perfil: nada foi gravado");
        }
        AceitacaoDeCalibragem numero = chave.ehLigado()
                ? AceitacaoDeCalibragem.lerLigado(chave.nome, crua, chave.padrao)
                : AceitacaoDeCalibragem.lerNumero(chave.nome, chave.unidade, crua, chave.minimo, chave.maximo,
                        chave.padrao);
        if (!numero.aceita()) {
            return numero;
        }
        Map<String, String> candidato = new HashMap<String, String>();
        if (disco != null) {
            candidato.putAll(disco);
        }
        candidato.put(chaveDeDisco(fonte, chave), numero.valorComoTexto());
        List<String> furos = ordenar(fonte, numerosDe(fonte, candidato));
        if (!furos.isEmpty()) {
            return AceitacaoDeCalibragem.recusa(furos.get(0) + ", nada foi gravado");
        }
        return numero;
    }

    /** O ponto que uma chave de disco nomeia: a fonte e o numero. */
    public static final class PontoDePerfil {
        private final FonteDeCalibragem fonte;
        private final Chave chave;

        PontoDePerfil(FonteDeCalibragem fonte, Chave chave) {
            this.fonte = fonte;
            this.chave = chave;
        }

        public FonteDeCalibragem fonte() {
            return fonte;
        }

        public Chave chave() {
            return chave;
        }

        @Override
        public String toString() {
            return fonte.chave() + "/" + chave.sufixo;
        }
    }

    /**
     * Onde o perfil e a zona gravada no arquivo discordam, em frases que a loja pode ler.
     *
     * Discordar nao e erro de programacao: a loja pode ter apertado a zona pelo cadastro antigo e o
     * perfil pelo novo. A tela precisa dizer qual dos dois o aparelho esta usando hoje, porque numero
     * que governa a contagem e o da zona -- o perfil so entra em zona nova e na sonda.
     */
    public List<String> divergeDe(ZonaConfig zona) {
        if (zona == null || !Chave.RSSI_ENTRADA.pertence(fonte)) {
            return Collections.emptyList();
        }
        List<String> linhas = new ArrayList<String>();
        if (zona.rssiEntrada() != rssiEntrada()) {
            linhas.add("a zona " + zona.codigo() + " entra a " + zona.rssiEntrada() + " dBm e o perfil da "
                    + fonte.nomeDeLoja() + " diz " + rssiEntrada() + " dBm: quem conta e a zona");
        }
        if (zona.rssiSaida() != rssiSaida()) {
            linhas.add("a zona " + zona.codigo() + " sai a " + zona.rssiSaida() + " dBm e o perfil diz "
                    + rssiSaida() + " dBm: quem conta e a zona");
        }
        if (zona.rssiPiso() != rssiPiso()) {
            linhas.add("a zona " + zona.codigo() + " tem piso em " + zona.rssiPiso() + " dBm e o perfil em "
                    + rssiPiso() + " dBm: quem conta e a zona");
        }
        if (zona.janelaConfirmacaoEntradaMs() != permanenciaMs()) {
            linhas.add("a zona " + zona.codigo() + " espera " + zona.janelaConfirmacaoEntradaMs()
                    + " ms firmes para contar e o perfil espera " + permanenciaMs() + " ms: quem conta e a zona");
        }
        return Collections.unmodifiableList(linhas);
    }

    /** As quatro fontes, na ordem em que a tela as mostra. */
    public static List<FonteDeCalibragem> fontesNaOrdemDaTela() {
        return Collections.unmodifiableList(Arrays.asList(FonteDeCalibragem.values()));
    }

    /** Os quatro perfis de uma vez, para a tela nao reler o disco quatro vezes. */
    public static Map<FonteDeCalibragem, PerfilDeCalibragem> todos(Map<String, String> disco) {
        Map<FonteDeCalibragem, PerfilDeCalibragem> perfis =
                new EnumMap<FonteDeCalibragem, PerfilDeCalibragem>(FonteDeCalibragem.class);
        for (FonteDeCalibragem fonte : FonteDeCalibragem.values()) {
            perfis.put(fonte, deChaves(fonte, disco));
        }
        return Collections.unmodifiableMap(perfis);
    }

    /** As linhas das quatro fontes juntas: primeiro por fonte, depois pela ordem das chaves. */
    public static List<FilaDeCalibragem> linhasDeTodas(Map<String, String> disco) {
        List<FilaDeCalibragem> linhas = new ArrayList<FilaDeCalibragem>();
        for (PerfilDeCalibragem perfil : todos(disco).values()) {
            linhas.addAll(perfil.linhasDaTela());
        }
        return linhas;
    }

    // ------------------------------------------------------------------- a ordem

    /**
     * Os furos de ordem de um conjunto de numeros ja resolvidos.
     *
     * As tres primeiras regras sao as que {@code ZonaConfig:43-66} cobra no construtor e o banco trava
     * no CHECK da tabela `zona`: entrada mais forte que saida com margem minima, piso nao acima da
     * saida, e a janela de perda depois da de silencio. A quarta e desta casa para o serial -- a espera
     * total da ponte (prazo vezes tentativas) nao pode passar de quinze segundos, porque e tempo que a
     * loja passa olhando a tela.
     */
    private static List<String> ordenar(FonteDeCalibragem fonte, Map<Chave, Long> valores) {
        List<String> furos = new ArrayList<String>();
        if (Chave.RSSI_ENTRADA.pertence(fonte)) {
            int entrada = valores.get(Chave.RSSI_ENTRADA).intValue();
            int saida = valores.get(Chave.RSSI_SAIDA).intValue();
            int piso = valores.get(Chave.RSSI_PISO).intValue();
            if (saida >= entrada) {
                furos.add("na " + fonte.nomeDeLoja() + " o limiar de saida (" + saida + " dBm) nao pode ficar "
                        + "acima do de entrada (" + entrada + " dBm): o detector viraria oscilador");
            } else if (entrada - saida < SintoniaRssi.MARGEM_MINIMA_DB) {
                furos.add("na " + fonte.nomeDeLoja() + " sobram " + (entrada - saida) + " dB entre entrada ("
                        + entrada + ") e saida (" + saida + "): a casa exige pelo menos "
                        + SintoniaRssi.MARGEM_MINIMA_DB + " dB para o ruido nao virar saida falsa");
            }
            if (piso > saida) {
                furos.add("na " + fonte.nomeDeLoja() + " o piso de ruido (" + piso + " dBm) nao pode ficar acima "
                        + "do limiar de saida (" + saida + " dBm): amostra de ruido passaria a votar");
            }
        }
        if (Chave.PERDA_MS.pertence(fonte)) {
            long perda = valores.get(Chave.PERDA_MS).longValue();
            long silencio = valores.get(Chave.SILENCIO_MS).longValue();
            if (perda <= silencio) {
                furos.add("na " + fonte.nomeDeLoja() + " a janela de perda (" + perda + " ms) precisa vir depois "
                        + "do silencio (" + silencio + " ms), senao a perda atropela a histerese de saida");
            }
        }
        if (Chave.PRAZO_SERIAL_MS.pertence(fonte)) {
            long prazo = valores.get(Chave.PRAZO_SERIAL_MS).longValue();
            long tentativas = valores.get(Chave.TENTATIVAS).longValue();
            long espera = prazo * (tentativas + 1L);
            if (espera > ESPERA_SERIAL_MAXIMA_MS) {
                furos.add("na ponte do USB-C a espera total chegaria a " + espera + " ms (" + prazo + " ms x "
                        + (tentativas + 1L) + " tentativas): a casa limita a " + ESPERA_SERIAL_MAXIMA_MS
                        + " ms para a loja nao ficar olhando a tela");
            }
        }
        return furos;
    }

    /** Os numeros da fonte ja resolvidos do disco, com o padrao da casa preenchendo o que falta. */
    private static Map<Chave, Long> numerosDe(FonteDeCalibragem fonte, Map<String, String> disco) {
        PerfilDeCalibragem lido = deChaves(fonte, disco);
        Map<Chave, Long> valores = new EnumMap<Chave, Long>(Chave.class);
        for (Chave chave : Chave.values()) {
            if (chave.pertence(fonte)) {
                valores.put(chave, Long.valueOf(lido.valorDe(chave)));
            }
        }
        return valores;
    }

    // ------------------------------------------------------------------- a leitura

    private static long leNumero(FonteDeCalibragem fonte, Chave chave, String crua, Map<Chave, String> motivos) {
        if (crua == null) {
            motivos.put(chave, "padrao da casa: o disco nao tem esta chave");
            return chave.padrao;
        }
        String limpa = crua.trim();
        if (limpa.isEmpty()) {
            motivos.put(chave, "valor vazio no disco: ficou o padrao da casa " + chave.padrao + " " + chave.unidade);
            return chave.padrao;
        }
        long lido;
        try {
            lido = Long.parseLong(limpa);
        } catch (NumberFormatException naoNumero) {
            motivos.put(chave, "[" + limpa + "] nao e um numero: ficou o padrao da casa " + chave.padrao + " "
                    + chave.unidade);
            return chave.padrao;
        }
        if (lido < chave.minimo || lido > chave.maximo) {
            motivos.put(chave, "[" + limpa + "] fora da faixa de " + chave.minimo + " a " + chave.maximo + " "
                    + chave.unidade + ": ficou o padrao da casa " + chave.padrao);
            return chave.padrao;
        }
        if (lido == chave.padrao) {
            motivos.put(chave, "de volta ao padrao da casa em " + chave.nome + ": " + chave.padrao + " "
                    + chave.unidade);
            return lido;
        }
        motivos.put(chave, "ajuste da loja em " + fonte.nomeDeLoja() + ": " + limpa + " " + chave.unidade);
        return lido;
    }

    private static long leLigado(FonteDeCalibragem fonte, Chave chave, String crua, Map<Chave, String> motivos) {
        if (crua == null) {
            motivos.put(chave, "padrao da casa: " + (chave.padrao == 1L ? "ligado" : "desligado")
                    + ", como era antes de existir esta chave");
            return chave.padrao;
        }
        String limpa = crua.trim();
        if ("1".equals(limpa)) {
            motivos.put(chave, "ajuste da loja em " + fonte.nomeDeLoja() + ": ligado");
            return 1L;
        }
        if ("0".equals(limpa)) {
            motivos.put(chave, "ajuste da loja em " + fonte.nomeDeLoja() + ": desligado");
            return 0L;
        }
        String valor = limpa.isEmpty() ? "vazio" : "[" + limpa + "]";
        motivos.put(chave, "voltou ao padrao: " + valor + " nao e 0 nem 1, e nada de radio ou de barramento "
                + "liga por interpretacao");
        return chave.padrao;
    }
}
