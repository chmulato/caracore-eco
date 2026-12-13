// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * Orcamento de varredura que a plataforma Android impoe a quem escuta radio, e a
 * conta de quanto tempo o radio pode demorar a chegar sem invalidar as janelas de
 * confirmacao de uma zona.
 *
 * Por que isto existe fora do celular. As janelas de {@link ZonaConfig} ("3 amostras
 * fortes em 6 s para entrar") sao promessas sobre a *chegada* das amostras. Quem
 * decide essa chegada no aparelho e o Android, nao a casa: a plataforma limita
 * quantas varreduras um app pode comecar por janela de tempo e pode adiar uma delas
 * sem avisar. Sem esta guarda, a loja cadastra uma cadencia que o sistema nao cumpre,
 * o radio entrega buracos, e o painel mostra PERDA e depois RECUPERACAO por um motivo
 * que e politica do sistema operacional. O falso alerta que a histerese existe para
 * impedir volta pela porta da configuracao.
 *
 * De onde veio cada numero (lido na documentacao oficial da plataforma em
 * 28/11/2026 e transcrito com as URLs em docs/02-tecnico.md, secao 4.7):
 *
 * - Wi-Fi: o Android 8.0 (API 26) introduziu as restricoes de frequencia de varredura;
 *   o Android 9 (API 28) as apertou. Em 8.0 e 8.1 a pagina publica um unico numero: cada
 *   app em segundo plano pode varrer 1 vez em 30 minutos. Do Android 9 em diante, app em
 *   primeiro plano pode varrer 4 vezes em cada janela de 2 minutos, e **todos** os apps em
 *   segundo plano juntos podem varrer 1 vez em cada janela de 30 minutos. Do Android 10
 *   (API 29) para frente os limites sao os mesmos do 9, com opcao de desenvolvedor para
 *   desliga-los localmente.
 * - Wi-Fi: a chamada que pede varredura pode simplesmente falhar ("throttled because of
 *   too many scans in a short time", "device is idle and scanning is disabled"), e os
 *   resultados lidos depois sao os **mais recentes que existem**, podendo ser de uma
 *   varredura anterior. Radio que devolve resultado velho carimbado como novo e o segundo
 *   motivo desta guarda existir.
 * - Wi-Fi: tambem a partir do Android 10 (API 29), a broadcast de resultado de varredura
 *   sai para qualquer varredura completa feita no aparelho, por quem quer que seja.
 *   Quem apenas escuta essa broadcast nao gasta o proprio orcamento.
 * - BLE: a pagina lida nao publica numero de varreduras por janela. Ela da regras ("pare
 *   de varrer assim que encontrar o dispositivo", "nunca varra em laco, e sempre de tempo
 *   limitado") e diz que em segundo plano as APIs funcionam sem limitacao publicada,
 *   **mas precisam do processo do app vivo**; com o processo morto, o caminho indicado e a
 *   varredura que acorda o app por PendingIntent, e a propria documentacao desaconselha
 *   agendar varreduras periodicas para achar dispositivo.
 *
 * O que este arquivo **nao** faz: nao varre nada, nao abre Bluetooth, nao importa classe
 * do Android, nao decide politica de bateria e nao inventa limite onde a plataforma nao
 * publicou. O chamador planejado e a tela de limites (onda 5) e o leitor de radio (onda
 * 4); enquanto nenhum dos dois existe, quem chama esta guarda e a cartilha de testes.
 */
public final class ScanThrottleGuard {

    /** De onde se quer tirar a amostra. */
    public enum Radio {
        /** Tag BLE do objeto credenciado. Fonte primaria da casa. */
        BLE,
        /** Rede local: pontos de acesso proprios ou contagem agregada de vizinhos. */
        WIFI
    }

    /** O que o sistema leva em conta para cobrar orcamento e para manter o processo vivo. */
    public enum Atividade {
        /** A tela do Eco esta na frente, visivel para quem esta no balcao. */
        PRIMEIRO_PLANO,
        /** Tela fechada, mas o servico em primeiro plano declarado esta de pe. */
        SEGUNDO_PLANO_COM_SERVICO,
        /** Tela fechada sem servico: o processo pode morrer a qualquer momento. */
        SEGUNDO_PLANO_SEM_SERVICO
    }

    // ------------------------------------------------------------------ fatos da plataforma

    /** Android 8.0: comeca a restringir a frequencia de varredura Wi-Fi. */
    public static final int API_LIMITE_WIFI_DES_DE = 26;
    /** Android 9: limites apertados; continuam valendo do 10 para frente. */
    public static final int API_LIMITE_WIFI_APERTADO_DES_DE = 28;
    /** Android 10: da para colher a varredura alheia pela broadcast, sem gastar orcamento. */
    public static final int API_ESCUTA_PASSIVA_WIFI_DES_DE = 29;

    /** 4 varreduras por janela de 2 minutos, app em primeiro plano (API 28+). */
    public static final int WIFI_VARREDURAS_POR_2MIN_PRIMEIRO_PLANO = 4;
    /** 1 varredura por janela de 30 minutos, para todos os apps em segundo plano juntos. */
    public static final int WIFI_VARREDURAS_POR_30MIN_SEGUNDO_PLANO = 1;

    public static final long JANELA_2_MIN_MS = 120_000L;
    public static final long JANELA_30_MIN_MS = 1_800_000L;

    /**
     * Piso da casa, nao da plataforma: abaixo de 1 s por amostra o radio nao agrega
     * nada. E o mesmo piso que {@link PoliticaSessao} ja exige para a amostragem do
     * inventario; aqui fica explicito para a varredura de radio.
     */
    public static final long PISO_CASA_INTERVALO_MS = 1_000L;

    /** Sentinela: a plataforma nao publicou numero para esta combinacao. */
    public static final int SEM_LIMITE_PUBLICADO = -1;
    /** Sentinela: nao ha janela em que conferir. */
    public static final long SEM_JANELA_PUBLICADA = -1L;

    /**
     * O plano de varredura com a conta feita. {@code intervaloEfetivoMs} e o que o radio
     * realmente entrega quando a plataforma adia; {@code aprovado} e falso quando o
     * pedido nao pode ser cumprido como foi escrito.
     */
    public static final class Plano {

        public final Radio radio;
        public final int apiNivel;
        public final Atividade atividade;
        public final long intervaloPedidoMs;
        public final long intervaloEfetivoMs;
        public final int varredurasPorJanela;
        public final long janelaMs;
        public final boolean gastaOrcamento;
        public final boolean aprovado;
        public final String motivo;

        private Plano(Radio radio, int apiNivel, Atividade atividade, long intervaloPedidoMs,
                long intervaloEfetivoMs, int varredurasPorJanela, long janelaMs, boolean gastaOrcamento,
                boolean aprovado, String motivo) {
            this.radio = radio;
            this.apiNivel = apiNivel;
            this.atividade = atividade;
            this.intervaloPedidoMs = intervaloPedidoMs;
            this.intervaloEfetivoMs = intervaloEfetivoMs;
            this.varredurasPorJanela = varredurasPorJanela;
            this.janelaMs = janelaMs;
            this.gastaOrcamento = gastaOrcamento;
            this.aprovado = aprovado;
            this.motivo = motivo;
        }

        /** O minimo que a plataforma exige entre duas varreduras; 0 quando nao publicou. */
        public long intervaloMinimoDaPlataformaMs() {
            return varredurasPorJanela == SEM_LIMITE_PUBLICADO || janelaMs == SEM_JANELA_PUBLICADA ? 0L
                    : janelaMs / varredurasPorJanela;
        }

        @Override
        public String toString() {
            return "Plano{" + radio + " api=" + apiNivel + " " + atividade + " pedido=" + intervaloPedidoMs
                    + "ms efetivo=" + intervaloEfetivoMs + "ms orcamento=" + (gastaOrcamento ? "gasta" : "nao gasta")
                    + " aprovado=" + aprovado + ": " + motivo + "}";
        }
    }

    private ScanThrottleGuard() {
    }

    /**
     * Conta o pedido de varredura contra o orcamento da plataforma.
     *
     * @param usaEscutaPassiva Wi-Fi: {@code true} quando o leitor se apoia na broadcast
     *            de varredura alheia (API 29+) em vez de chamar a varredura ele mesmo.
     *            Em BLE o parametro e ignorado: la nao existe escuta passiva.
     */
    public static Plano planejar(Radio radio, int apiNivel, Atividade atividade, long intervaloPedidoMs,
            boolean usaEscutaPassiva) {
        if (radio == null) {
            throw new IllegalArgumentException("radio vazio");
        }
        if (atividade == null) {
            throw new IllegalArgumentException("atividade vazia");
        }
        if (apiNivel < 1) {
            throw new IllegalArgumentException("apiNivel precisa ser >= 1, veio " + apiNivel);
        }
        if (intervaloPedidoMs < 0) {
            throw new IllegalArgumentException("intervaloPedidoMs negativo: " + intervaloPedidoMs);
        }
        return radio == Radio.BLE ? planejarBle(apiNivel, atividade, intervaloPedidoMs)
                : planejarWifi(apiNivel, atividade, intervaloPedidoMs, usaEscutaPassiva);
    }

    private static Plano planejarBle(int api, Atividade atividade, long pedido) {
        if (pedido < PISO_CASA_INTERVALO_MS) {
            return new Plano(Radio.BLE, api, atividade, pedido, pedido, SEM_LIMITE_PUBLICADO,
                    SEM_JANELA_PUBLICADA, true, false, "abaixo do piso da casa de " + PISO_CASA_INTERVALO_MS
                            + " ms por amostra: o radio nao agrega nada nesse ritmo,"
                            + " e a plataforma ainda assim pode adiar a varredura");
        }
        if (atividade == Atividade.SEGUNDO_PLANO_SEM_SERVICO) {
            return new Plano(Radio.BLE, api, atividade, pedido, pedido, SEM_LIMITE_PUBLICADO,
                    SEM_JANELA_PUBLICADA, true, false,
                    "em segundo plano sem servico declarado o processo pode morrer no meio da varredura;"
                            + " ou se declara o servico em primeiro plano, ou se deixa que uma varredura"
                            + " com PendingIntent acorde o app - agendar varredura periodica e desaconselhado");
        }
        return new Plano(Radio.BLE, api, atividade, pedido, pedido, SEM_LIMITE_PUBLICADO, SEM_JANELA_PUBLICADA,
                true, true,
                "a documentacao lida nao publica numero de varreduras BLE por janela; a casa se segura"
                        + " no proprio piso e nas duas regras da plataforma: nunca varrer em laco e"
                        + " sempre dar tempo limitado a varredura");
    }

    private static Plano planejarWifi(int api, Atividade atividade, long pedido, boolean escutaPassiva) {
        if (escutaPassiva) {
            if (api < API_ESCUTA_PASSIVA_WIFI_DES_DE) {
                return new Plano(Radio.WIFI, api, atividade, pedido, pedido, SEM_LIMITE_PUBLICADO,
                        SEM_JANELA_PUBLICADA, true, false,
                        "colher a varredura alheia pela broadcast so existe do Android "
                                + API_ESCUTA_PASSIVA_WIFI_DES_DE + " para frente; a API informada e " + api);
            }
            return new Plano(Radio.WIFI, api, atividade, pedido, pedido, SEM_LIMITE_PUBLICADO,
                    SEM_JANELA_PUBLICADA, false, true,
                    "nao gasta orcamento proprio: o app aproveita as varreduras que o sistema ou outro"
                            + " app ja rodaram no aparelho");
        }
        if (api < API_LIMITE_WIFI_DES_DE) {
            return new Plano(Radio.WIFI, api, atividade, pedido, pedido, SEM_LIMITE_PUBLICADO,
                    SEM_JANELA_PUBLICADA, true, true,
                    "sem limite publicado para a API informada (" + api + "); a casa planeja como se"
                            + " o aparelho fosse dos que tem restricao, porque um celular velho no recinto"
                            + " nao pode virar dependencia de comportamento");
        }

        boolean primeiroPlano = atividade == Atividade.PRIMEIRO_PLANO;
        int varreduras;
        long janela;
        String nota;
        if (primeiroPlano && api >= API_LIMITE_WIFI_APERTADO_DES_DE) {
            varreduras = WIFI_VARREDURAS_POR_2MIN_PRIMEIRO_PLANO;
            janela = JANELA_2_MIN_MS;
            nota = "4 varreduras por janela de 2 minutos, que e o orcamento publicado para app em primeiro plano";
        } else if (primeiroPlano) {
            varreduras = SEM_LIMITE_PUBLICADO;
            janela = SEM_JANELA_PUBLICADA;
            nota = "a pagina lida publica o numero de segundo plano para as API 26 e 27 e nao da"
                    + " um teto para primeiro plano nelas; a casa nao inventa o numero";
        } else if (api < API_LIMITE_WIFI_APERTADO_DES_DE) {
            varreduras = WIFI_VARREDURAS_POR_30MIN_SEGUNDO_PLANO;
            janela = JANELA_30_MIN_MS;
            nota = "Android 8.0 e 8.1: cada app em segundo plano pode varrer 1 vez em cada janela de"
                    + " 30 minutos - o numero publicado para estas API e por app, nao somado entre apps";
        } else {
            varreduras = WIFI_VARREDURAS_POR_30MIN_SEGUNDO_PLANO;
            janela = JANELA_30_MIN_MS;
            nota = "servico em primeiro plano nao compra orcamento de primeiro plano:"
                    + " para a varredura Wi-Fi o app continua sendo segundo plano, e todos os apps"
                    + " em segundo plano juntos tem 1 varredura por 30 minutos";
        }

        long minimo = varreduras == SEM_LIMITE_PUBLICADO ? 0L : janela / varreduras;
        long efetivo = Math.max(pedido, minimo);
        boolean aprovado = efetivo == pedido;
        String motivo = aprovado ? nota
                : nota + "; o pedido de " + pedido + " ms nao cabe no orcamento, a plataforma cobra no minimo "
                        + minimo + " ms entre varreduras, e o silencio que ela causa pode ser lido como"
                        + " ausencia onde nao houve ausencia";
        return new Plano(Radio.WIFI, api, atividade, pedido, efetivo, varreduras, janela, true, aprovado, motivo);
    }

    /**
     * Maior intervalo de chegada de amostra com que as janelas de confirmacao desta
     * zona ainda conseguem votar. Com {@code votosEntrada = 3} em janela de 6 s, tres
     * amostras so cabem na janela se a proxima chegar em no maximo 3 s. Devolve
     * {@link Long#MAX_VALUE} quando a zona pede uma amostra so, pois ai a cadencia nao
     * trava a confirmacao.
     */
    public static long intervaloMaximoDeChegada(ZonaConfig zona) {
        if (zona == null) {
            throw new IllegalArgumentException("zona vazia");
        }
        return Math.min(tetoParaConfirmar(zona.janelaConfirmacaoEntradaMs(), zona.votosEntrada()),
                tetoParaConfirmar(zona.janelaConfirmacaoSaidaMs(), zona.votosSaida()));
    }

    private static long tetoParaConfirmar(long janelaMs, int votos) {
        return votos <= 1 ? Long.MAX_VALUE : janelaMs / (votos - 1);
    }

    /**
     * Recusa nomeada quando a cadencia real do radio nao da para confirmar entrada nem
     * saida na zona como ela foi cadastrada. Devolve {@code null} quando da. E a conta
     * que impede a loja de salvar um limite que o celular, sozinho, nunca vai cumprir.
     */
    public static String conflitoDeJanela(ZonaConfig zona, Plano plano) {
        if (plano == null) {
            throw new IllegalArgumentException("plano vazio");
        }
        long teto = intervaloMaximoDeChegada(zona);
        if (teto == Long.MAX_VALUE || plano.intervaloEfetivoMs <= teto) {
            return null;
        }
        return "a zona " + zona.codigo() + " exige " + zona.votosEntrada() + " amostras dentro de "
                + zona.janelaConfirmacaoEntradaMs() + " ms e o radio entrega a cada " + plano.intervaloEfetivoMs
                + " ms: o teto seria " + teto + " ms. Nenhuma entrada seria confirmada nesse arranjo,"
                        + " e o painel apareceria cinza por falta de leitura, nao por lotacao";
    }

    /**
     * Frase que a tela de configuracao mostra quando alguem pergunta por que o filtro
     * de varredura nao usa o endereco do aparelho. Nao e sabor de implementacao: e a
     * decisao de privacidade da casa, e o Android moderno gira o endereco (RPA) do
     * proprio aparelho, entao filtrar por endereco nao identifica quem chegou.
     */
    public static String motivoParaNaoFiltrarPorEndereco() {
        return "a casa nao guarda endereco fisico de nada: a ancora e o codigo da tag que vai dentro"
                + " do anuncio. O Android moderno rotaciona o endereco do aparelho, entao um filtro"
                + " por endereco so diria que alguem mudou de estrategia de privacidade";
    }
}
