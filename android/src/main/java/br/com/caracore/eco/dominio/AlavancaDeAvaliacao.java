// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * As duas alavancas de avaliacao do console, escritas em puro Java.
 *
 * O dono pediu, em 28/11/2026, que a avaliacao por **Wi-Fi existente** (cobertura ampla do
 * local) e a avaliacao por **Bluetooth** (zona curta calibrada, exemplo declarado: unidade
 * compartilhada a ~8 m em meio a multidao) aparecam no console como controles explicitos,
 * e nao como comportamento escondido do app. Aqui uma alavanca e um estado que se pode ler,
 * alternar e explicar; o que ela pode causar fica travado na escada de {@link Autoridade},
 * que nao depende do estado: ligar o Wi-Fi **nao** compra autoridade de abrir sessao, porque
 * o degrau dele e fixo em {@link Autoridade#CORROBORAR}.
 *
 * O que estava medido antes desta classe nascer (docs/02 secao 9.1): a chave
 * `wifi_vizinhos_ligado` existia no esquema com semente `"0"` e **nao tinha nenhum
 * consumidor no dominio** - nem decisao de radio, nem desenho obedecia a ela. Esta classe e o
 * consumidor nomeado dessa chave. Para o Bluetooth aconteceu o contrario: **nao existe chave
 * nenhuma** no esquema (`grep` de 28/11/2026 sobre as 12 chaves de `EsquemaBanco` devolve
 * `wifi_vizinhos_ligado` e nada parecido com `bluetooth`), entao o padrao LIGADA do Bluetooth
 * aqui nao vem de disco nenhum - vem da promessa da secao 6 de `docs/00` ("tag BLE por
 * objeto ... a ancora de AREA e o que da o estar no recinto"). Criar chave nova sem este
 * consumidor existir era exatamente o tipo de linha que a casa recusa; agora existe.
 *
 * A terceira alavanca, {@link Alavanca#MANUAL_DO_OPERADOR}, nao e recheio: a secao 6 promete
 * "fallback manual sempre disponivel", e uma classe que expoe alavancas sem dizer qual delas
 * nao pode ser desligada estaria mentindo por omission. Ela devolve sempre
 * {@link Estado#LIGADA} e ignorar o pedido de desliga-la e a regra, nao um efeito colateral.
 *
 * O que esta classe **nao** faz: nao chama Android, nao le `dados/`, nao decide cadencia
 * (isso e {@link ScanThrottleGuard}), nao decide filtro de escuta (isso e
 * {@link FiltroDeVarredura}) e nao escreve cor. Ela tambem nao inventa metros: raio e
 * {@link RaioDeAcao}.
 */
public final class AlavancaDeAvaliacao {

    /** Uma das fontes que o console pode ligar ou desligar. */
    public enum Alavanca {
        /** A rede Wi-Fi que ja existe no local: perimetro, cobertura ampla, contagem agregada. */
        WIFI_DO_LOCAL,
        /** O Bluetooth do aparelho contra a tag cadastrada: zona curta, fronteira calibrada. */
        BLUETOOTH_DA_ZONA,
        /** O toque do operador na tela. Sempre disponivel, nunca retira autoridade alheia. */
        MANUAL_DO_OPERADOR
    }

    public enum Estado {
        LIGADA, DESLIGADA
    }

    /**
     * O teto de cada fonte, independente de estar ligada. A ordem e o contrato: cada degrau
     * vale menos que o de baixo, e subir de degrau nao e escolha de quem liga a alavanca.
     */
    public enum Autoridade {
        /** Alavanca desligada: nao colhe nada, nao corrobora nada. */
        NADA,
        /** Somente soma de prova: entra no inventario agregado, jamais abre ou fecha sessao. */
        CORROBORAR,
        /** Entrega amostra para a histerese da zona, que ainda precisa de votos e de janela. */
        ALIMENTAR_HISTERESE,
        /** Vira fato na hora, sem janela: so o operador tem esse degrau. */
        DECIDIR
    }

    /** Valor da semente medida em `EsquemaBanco` para `wifi_vizinhos_ligado`. */
    public static final String VALOR_WIFI_SEMENTE = "0";

    /** O que a casa aceita como "ligado" na chave, no mesmo formato do restante do esquema. */
    public static final String VALOR_LIGADO = "1";
    /** O que a casa aceita como "desligado" na chave. */
    public static final String VALOR_DESLIGADO = "0";

    private final boolean wifiLigado;
    private final boolean bleLigado;
    private final String motivoWifi;
    private final String motivoBle;

    private AlavancaDeAvaliacao(boolean wifiLigado, String motivoWifi, boolean bleLigado, String motivoBle) {
        this.wifiLigado = wifiLigado;
        this.bleLigado = bleLigado;
        this.motivoWifi = motivoWifi;
        this.motivoBle = motivoBle;
    }

    /**
     * O ponto de partida da casa: Bluetooth ligado porque ele e a fonte primaria do produto,
     * Wi-Fi desligado porque a semente do esquema diz `"0"` e a secao 6 de `docs/00` grava
     * "vizinhos desligado por padrao". Nada aqui abre soquete nem toca banco.
     */
    public static AlavancaDeAvaliacao padraoDaCasa() {
        return new AlavancaDeAvaliacao(false, "semente do esquema: wifi_vizinhos_ligado = 0",
                true, "fonte primaria do produto, sem chave propria no esquema");
    }

    /**
     * Reconstrui o par a partir do que o disco guarda, sem importar nada de `dados/`: quem
     * chama entrega o valor bruto da chave. O formato e o do esquema (`"0"` / `"1"`); o que
     * nao se reconhece **nao** vira ligado por otimismo - vira desligado com o motivo escrito,
     * porque uma alavanca de radio ligada por um `parse` generoso e o caminho mais curto para
     * o app fazer o que o lojista nunca escolheu.
     */
    public static AlavancaDeAvaliacao deChaveWifi(String valorDaChave) {
        String bruto = valorDaChave == null ? "" : valorDaChave.trim();
        if (VALOR_LIGADO.equals(bruto)) {
            return new AlavancaDeAvaliacao(true, "chave wifi_vizinhos_ligado = 1", true,
                    "fonte primaria do produto, sem chave propria no esquema");
        }
        if (VALOR_DESLIGADO.equals(bruto)) {
            return padraoDaCasa();
        }
        return new AlavancaDeAvaliacao(false,
                "valor nao reconhecido na chave wifi_vizinhos_ligado (" + (bruto.isEmpty() ? "vazio" : bruto)
                        + "): trata como desligada",
                true, "fonte primaria do produto, sem chave propria no esquema");
    }

    /**
     * Copia com uma alavanca movida. A instancia original nao muda, entao duas telas abertas
     * nao podem escrever uma na outra.
     *
     * {@link Alavanca#MANUAL_DO_OPERADOR} nao tem alavanca fisica: o pedido volta sem efeito,
     * com o motivo no lugar, em vez de lancar excecao - o console le estados, nao erros.
     */
    public AlavancaDeAvaliacao comAlavanca(Alavanca alavanca, boolean ligada) {
        if (alavanca == Alavanca.MANUAL_DO_OPERADOR) {
            return this;
        }
        String porque = "alternada nesta sessao pelo operador";
        if (alavanca == Alavanca.WIFI_DO_LOCAL) {
            return new AlavancaDeAvaliacao(ligada, porque, bleLigado, motivoBle);
        }
        return new AlavancaDeAvaliacao(wifiLigado, motivoWifi, ligada, porque);
    }

    public Estado estado(Alavanca alavanca) {
        if (alavanca == Alavanca.MANUAL_DO_OPERADOR) {
            return Estado.LIGADA;
        }
        boolean ligada = alavanca == Alavanca.WIFI_DO_LOCAL ? wifiLigado : bleLigado;
        return ligada ? Estado.LIGADA : Estado.DESLIGADA;
    }

    /** De onde veio o estado atual, em uma linha, para o console poder explicar sem adivinhar. */
    public String motivo(Alavanca alavanca) {
        if (alavanca == Alavanca.MANUAL_DO_OPERADOR) {
            return "o fallback manual da secao 6 de docs/00 nao tem chave para desligar";
        }
        return alavanca == Alavanca.WIFI_DO_LOCAL ? motivoWifi : motivoBle;
    }

    /**
     * O teto da fonte. Desligada, qualquer uma vale {@link Autoridade#NADA}; ligada, o Wi-Fi
     * para em {@link Autoridade#CORROBORAR} e o Bluetooth em
     * {@link Autoridade#ALIMENTAR_HISTERESE}. Nenhum caminho deste metodo devolve
     * {@link Autoridade#DECIDIR} para um radio: isso nao e convencao de texto, e a ausencia de
     * ramo no codigo.
     */
    public Autoridade autoridade(Alavanca alavanca) {
        if (estado(alavanca) == Estado.DESLIGADA) {
            return Autoridade.NADA;
        }
        return tetoDe(alavanca);
    }

    /**
     * O teto da fonte, sem depender do estado: e este metodo que torna impossivel o pedido
     * "liga o Wi-Fi para ele abrir a sessao". Ligar nao compra degrau, porque o degrau nao e
     * uma funcao do estado.
     */
    public static Autoridade tetoDe(Alavanca alavanca) {
        if (alavanca == Alavanca.WIFI_DO_LOCAL) {
            return Autoridade.CORROBORAR;
        }
        if (alavanca == Alavanca.BLUETOOTH_DA_ZONA) {
            return Autoridade.ALIMENTAR_HISTERESE;
        }
        return Autoridade.DECIDIR;
    }

    /** So o toque do operador firma presenca sem janela de confirmacao, ligado ou desligado. */
    public boolean firmaSemJanela(Alavanca alavanca) {
        return tetoDe(alavanca) == Autoridade.DECIDIR;
    }

    /**
     * A recusa com nome, para quando o pedido acima da escada chegar por engano (ou por
     * pressa). Devolve frase, nao excecao: quem mostra o console nao pode depender de try/catch
     * para dizer "isso nao vai acontecer".
     */
    public String recusaDeAutoridade(Alavanca alavanca, String pedido) {
        String porque = pedido == null || pedido.trim().isEmpty() ? "o pedido nao foi dito" : pedido.trim();
        if (alavanca == Alavanca.WIFI_DO_LOCAL) {
            return "o Wi-Fi do local nao faz isso (" + porque + "): ele corrobora a contagem agregada e nunca "
                    + "abre nem fecha sessao";
        }
        if (alavanca == Alavanca.BLUETOOTH_DA_ZONA) {
            return "o Bluetooth da zona nao decide sozinho (" + porque + "): ele alimenta a histerese, que ainda "
                    + "precisa de votos dentro da janela da zona";
        }
        return "o toque do operador (" + porque + ") vale como fato, e por isso aparece no rastro com "
                + "confianca MANUAL";
    }

    /** Quantos radios o lojista esta colhendo agora, para o rodape do console. */
    public int radiosColhendo() {
        return (wifiLigado ? 1 : 0) + (bleLigado ? 1 : 0);
    }

    /**
     * Nenhum radio colhendo: a leitura que a tela mostrar nesta condicao so pode ter vindo do
     * operador, e {@code LinhaDeCobertura} escreve isso em vez de deixar a linha silenciosa.
     */
    public boolean nadaColhendoDeRadio() {
        return !wifiLigado && !bleLigado;
    }

    /** A linha curta do console para uma alavanca: nome, estado, autoridade e de onde veio. */
    public String textoParaOConsole(Alavanca alavanca) {
        return nomeDe(alavanca) + ": " + (estado(alavanca) == Estado.LIGADA ? "ligada" : "desligada")
                + " (" + palavrasDeLoja(alavanca) + "; " + motivo(alavanca) + ")";
    }

    /** Nome em linguagem de loja, para a tela nao expor o nome da constante. */
    public static String nomeDe(Alavanca alavanca) {
        if (alavanca == Alavanca.WIFI_DO_LOCAL) {
            return "Wi-Fi do local";
        }
        if (alavanca == Alavanca.BLUETOOTH_DA_ZONA) {
            return "Bluetooth da zona";
        }
        return "Toque do operador";
    }

    private static String palavrasDeLoja(Alavanca alavanca) {
        switch (tetoDe(alavanca)) {
            case DECIDIR:
                return "firma o fato na hora";
            case CORROBORAR:
                return "so soma prova, nunca vira sessao";
            case ALIMENTAR_HISTERESE:
                return "entrega amostra, ainda precisa de votos";
            default:
                return "sem teto conhecido";
        }
    }

    @Override
    public String toString() {
        return "AlavancaDeAvaliacao{wifi=" + (wifiLigado ? "ligada" : "desligada") + " bluetooth="
                + (bleLigado ? "ligada" : "desligada") + " operado=sempre ligada}";
    }
}
