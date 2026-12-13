// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * O estado da leitura que a tela do lojista mostra, e o motivo que o explica.
 *
 * Por que esta classe existe: a tela dizia o que mostrar misturando duas verdades
 * diferentes -- se o motor esta vivo agora (variavel do processo) e o que o
 * operador pediu (gravado no arquivo). Num celular que acabou de atualizar, o
 * pedido continua no arquivo e o motor ainda nao acordou, entao a tela mostrava
 * "Leitura parada" com botao "Retomar leitura" sem dizer que estava ligando ou que
 * faltava permissao. Aqui o estado de negocio e unico e sai de fatos nomeados;
 * a tela so traduz.
 *
 * Os quatro estados, na lingua do balcao:
 * - NAO_INICIADO: ninguem pediu a leitura neste aparelho ainda;
 * - ATIVO: o motor esta de pe e mediu dentro do orcamento, ou aguarda sinais dentro
 *   da janela de escuta;
 * - PAUSADO_PELO_OPERADOR: o lojista mandou parar e a escolha continua valendo;
 * - BLOQUEADO_ACAO_NECESSARIA: o lojista quer ler e algo fora do app impede.
 *
 * Nada aqui importa Android: as verdades entram por parametro, entao a cartilha
 * (ferramentas/rodar-testes-unitarios.bat) prova cada transicao sem aparelho na
 * mao. O orcamento do relogio segue o passo do turno
 * ({@code ServicoTurnoLocal.PASSO_MS = 30 s}), e o da confirmacao cobre o
 * startForegroundService: o Android devolve o servico depois, nao na chamada.
 */
public final class EstadoDaLeitura {

    /** Quantas batidas do relogio do turno a tela aceita como prova de vida. */
    public static final long ORCAMENTO_RELOGIO_MS = 90_000L;

    /**
     * Quanto tempo a tela aceita dizer "ativo" sem que o motor do Bluetooth tenha
     * medido nada. Cobre tres amostras da cadencia do servico
     * ({@code ServicoLeituraBluetooth.INTERVALO_AMOSTRA_MS = 30 s}): uma amostra
     * perdida nao e prova de nada, tres seguidas sao.
     *
     * Sem este orcamento "ativo" para o Bluetooth significava "o objeto do servico
     * disse que comecou", e o mesmo booleano continuava valendo quando o fio de
     * amostragem morria numa excecao -- a pilula dizia "Leitura ativa" em cima de
     * um aparelho que nao media nada. A fonte de rede ja tem a sua prova (a janela
     * de escuta carimba por passada); o Bluetooth passa a ter a sua.
     */
    public static final long ORCAMENTO_PROVA_DE_VIDA_MS = 90_000L;

    /** Quanto tempo a tela pode dizer "o Android ainda esta confirmando". */
    public static final long ORCAMENTO_CONFIRMACAO_MS = 15_000L;

    /** O que o lojista ve na pilula de estado. */
    public enum Estado {
        NAO_INICIADO,
        ATIVO,
        PAUSADO_PELO_OPERADOR,
        BLOQUEADO_ACAO_NECESSARIA
    }

    /** Por que a leitura nao esta coletando; e o que a linha de orientacao nomeia. */
    public enum Motivo {
        NENHUM,
        PERMISSAO_FALTANDO,
        BLUETOOTH_DESLIGADO,
        AGUARDANDO_ANDROID,
        MOTOR_SEM_CONFIRMACAO,
        /** O servico disse que esta de pe, mas o fio de amostragem parou de medir. */
        MOTOR_SEM_AMOSTRA,
        RADIO_WIFI_DESLIGADO,
        SEM_CONEXAO_WIFI,
        RELOGIO_DO_TURNO_PARADO,
        ESCUTA_RECUSADA
    }

    /** Estado + motivo, sempre juntos: motivo sem estado nao existe na tela. */
    public static final class Veredito {

        public final Estado estado;
        public final Motivo motivo;

        Veredito(Estado estado, Motivo motivo) {
            this.estado = estado;
            this.motivo = motivo;
        }

        @Override
        public String toString() {
            return estado.name() + "/" + motivo.name();
        }
    }

    private EstadoDaLeitura() {
    }

    /**
     * Bluetooth. A vontade do operador sobrevive ao processo, mas "ativo" nao:
     * por isso os dois entram separados, junto do registro de que alguem ja
     * escolheu alguma vez (a chave existe no arquivo).
     *
     * @param desejada a vontade gravada
     * @param escolhaRegistrada true quando o operador ja marcou uma escolha neste aparelho
     * @param ativa o motor do ServicoLeituraBluetooth esta de pe
     * @param provaDeVida o motor mediu alguma coisa dentro do orcamento
     * @param permissoes as permissoes de leitura estao de pe
     * @param radioLigado o adaptador Bluetooth existe e esta ligado
     * @param aguardandoConfirmacao o pedido de inicio saiu e o Android ainda nao respondeu
     */
    public static Veredito doBluetooth(boolean desejada, boolean escolhaRegistrada, boolean ativa,
            boolean provaDeVida, boolean permissoes, boolean radioLigado, boolean aguardandoConfirmacao) {
        if (ativa) {
            // Motor de pe sem amostra nao e leitura funcionando: e o fio de amostragem
            // que parou, e o lojista precisa saber em vez de ver um numero parado.
            return provaDeVida
                    ? new Veredito(Estado.ATIVO, Motivo.NENHUM)
                    : new Veredito(Estado.BLOQUEADO_ACAO_NECESSARIA, Motivo.MOTOR_SEM_AMOSTRA);
        }
        if (!desejada) {
            return new Veredito(escolhaRegistrada
                    ? Estado.PAUSADO_PELO_OPERADOR : Estado.NAO_INICIADO, Motivo.NENHUM);
        }
        if (!permissoes) {
            return new Veredito(Estado.BLOQUEADO_ACAO_NECESSARIA, Motivo.PERMISSAO_FALTANDO);
        }
        if (!radioLigado) {
            return new Veredito(Estado.BLOQUEADO_ACAO_NECESSARIA, Motivo.BLUETOOTH_DESLIGADO);
        }
        if (aguardandoConfirmacao) {
            return new Veredito(Estado.BLOQUEADO_ACAO_NECESSARIA, Motivo.AGUARDANDO_ANDROID);
        }
        return new Veredito(Estado.BLOQUEADO_ACAO_NECESSARIA, Motivo.MOTOR_SEM_CONFIRMACAO);
    }

    /**
     * Wi-Fi da rede local. Aqui o motor e a janela de escuta, entao "ativo" quer
     * dizer uma janela que terminou bem, ou uma que esta aberta agora. O relogio do
     * turno entra junto porque ele e a unica batida que dispara a escuta: janela boa
     * com relogio parado nao e leitura funcionando, e o lojista precisa saber.
     *
     * @param escutou a ultima janela de escuta aconteceu
     * @param janelaEmAndamento uma janela esta aberta neste momento
     * @param janelaJaTentada pelo menos uma janela foi tentada desde a abertura
     * @param relogioVivo a ultima batida do turno esta dentro do orcamento
     * @param radioLigado o radio Wi-Fi esta ligado
     * @param conectadoWifi a conexao ativa e Wi-Fi
     */
    public static Veredito daRedeLocal(boolean escutou, boolean janelaEmAndamento, boolean janelaJaTentada,
            boolean relogioVivo, boolean radioLigado, boolean conectadoWifi) {
        if (escutou) {
            return new Veredito(relogioVivo ? Estado.ATIVO : Estado.BLOQUEADO_ACAO_NECESSARIA,
                    relogioVivo ? Motivo.NENHUM : Motivo.RELOGIO_DO_TURNO_PARADO);
        }
        if (janelaEmAndamento) {
            return new Veredito(Estado.ATIVO, Motivo.NENHUM);
        }
        if (!janelaJaTentada) {
            return new Veredito(Estado.NAO_INICIADO, Motivo.NENHUM);
        }
        if (!radioLigado) {
            return new Veredito(Estado.BLOQUEADO_ACAO_NECESSARIA, Motivo.RADIO_WIFI_DESLIGADO);
        }
        if (!conectadoWifi) {
            return new Veredito(Estado.BLOQUEADO_ACAO_NECESSARIA, Motivo.SEM_CONEXAO_WIFI);
        }
        return new Veredito(Estado.BLOQUEADO_ACAO_NECESSARIA, Motivo.ESCUTA_RECUSADA);
    }

    /**
     * O relogio do turno ainda da sinal: batida conhecida e dentro do orcamento.
     *
     * Um carimbo a frente do relogio de agora conta como sinal perdido, nao como
     * sinal de vida: isso so aparece quando o relogio do aparelho foi ajustado para
     * tras, e segurar a tela em "ativo" ate o relogio alcancar o carimbo velho
     * esconderia uma leitura morta. A proxima batida real resolve em segundos.
     */
    public static boolean relogioVivo(long agora, long ultimaBatidaMs) {
        return dentroDoOrcamento(agora, ultimaBatidaMs, ORCAMENTO_RELOGIO_MS);
    }

    /**
     * A mesma regra do relogio aplicada a amostra do Bluetooth: o motor so segue
     * dando sinal de vida enquanto a ultima medida esta dentro do orcamento. Carimbo
     * a frente do relogio de agora conta como sinal perdido pelo mesmo motivo de
     * {@link #relogioVivo}, e a proxima amostra real volta a contar em segundos.
     */
    public static boolean provaDeVida(long agora, long ultimaAmostraMs) {
        return dentroDoOrcamento(agora, ultimaAmostraMs, ORCAMENTO_PROVA_DE_VIDA_MS);
    }

    /** O pedido de inicio ainda pode estar esperando o Android responder. */
    public static boolean aindaAguardando(long agora, long pedidoEmMs) {
        return dentroDoOrcamento(agora, pedidoEmMs, ORCAMENTO_CONFIRMACAO_MS);
    }

    private static boolean dentroDoOrcamento(long agora, long carimboMs, long orcamentoMs) {
        if (carimboMs <= 0L) return false;
        long decorrido = agora - carimboMs;
        return decorrido >= 0L && decorrido <= orcamentoMs;
    }
}
