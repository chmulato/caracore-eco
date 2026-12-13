// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * As janelas de ligar e desligar dos radios que o aparelho mede, e a conta de balcao
 * que elas precisam responder.
 *
 * Por que esta classe existe: o servico do Bluetooth ja sabia que o radio apagou -- o
 * receptor de ACTION_STATE_CHANGED chama encerrarLeitura("Bluetooth desligado no
 * aparelho") e para ai. O fato que falta para o lojista e o trecho do dia em que o
 * Bluetooth ficou desligado enquanto a loja media pela rede local. Sem o trecho
 * gravado a tela so sabe dizer o estado de agora, e nunca "das 9 as 11 a loja ficou
 * sem Bluetooth e mediu pela rede local".
 *
 * As duas verdades que o Android entrega viram uma so:
 * - BluetoothAdapter.ACTION_STATE_CHANGED passa por STATE_TURNING_ON e
 *   STATE_TURNING_OFF antes de chegar em STATE_ON/STATE_OFF;
 * - WifiManager.WIFI_STATE_CHANGED_ACTION passa por ENABLING e DISABLING antes de
 *   ENABLED/DISABLED.
 * Quem colapsa os estados intermediarios em ligado/desligado e esta classe, para que
 * um radio que pisque nao abra uma janela por pisca.
 *
 * Nada aqui importa Android: os instantes entram por parametro, entao a cartilha
 * (ferramentas/rodar-testes-unitarios.bat) prova cada janela sem aparelho na mao. O
 * Bluetooth classico nao tem energia propria: a descoberta (ACTION_FOUND) anda em
 * cima do mesmo adaptador, entao BLUETOOTH cobre as duas.
 */
public final class EstadoDosRadios {

    /** Os dois radios cuja energia o aparelho acompanha. */
    public enum Radio { BLUETOOTH, WIFI }

    /**
     * Quem quer saber das janelas no momento em que elas acontecem, para gravar.
     *
     * O dominio nao abre banco nem importa Android: ele so anuncia. E o mesmo
     * arranjo do motor de visita, que anunciava e esperava alguem anotar -- assim a
     * conta de janelas continua provavel na cartilha de mesa, com um ouvinte falso,
     * enquanto a linha de banco vive na camada de dados.
     */
    public interface OuvidorDeRadios {

        /** Uma janela que acabou de fechar: `fimMs` ja tem valor. */
        void janelaFechada(Janela janela);

        /** Uma janela que acabou de abrir: `fimMs` e zero, o radio segue neste estado. */
        void janelaAberta(Janela janela);
    }

    private static final long MINUTO_MS = 60_000L;

    /** Um trecho continuo em que o radio ficou ligado ou desligado. */
    public static final class Janela {

        public final Radio radio;
        public final boolean ligado;
        public final long inicioMs;

        /** Zero enquanto a janela nao fechou: o radio segue neste estado ate agora. */
        public final long fimMs;

        public Janela(Radio radio, boolean ligado, long inicioMs, long fimMs) {
            this.radio = radio;
            this.ligado = ligado;
            this.inicioMs = inicioMs;
            this.fimMs = fimMs;
        }

        public boolean emAndamento() {
            return fimMs == 0L;
        }

        /** Quantos ms a janela durou; uma em andamento dura ate o limite pedido. */
        public long duracaoAte(long limiteMs) {
            long ate = emAndamento() ? limiteMs : fimMs;
            return ate > inicioMs ? ate - inicioMs : 0L;
        }

        @Override
        public String toString() {
            return radio + "/" + (ligado ? "ligado" : "desligado") + "/" + inicioMs + "-" + fimMs;
        }
    }

    private final Map<Radio, Long> ultimoInstante = new EnumMap<Radio, Long>(Radio.class);
    private final Map<Radio, Janela> emAndamento = new EnumMap<Radio, Janela>(Radio.class);
    private final List<Janela> fechadas = new ArrayList<Janela>();
    private OuvidorDeRadios ouvidor;

    /**
     * O instante da primeira anotacao viva deste processo; zero enquanto ela nao aconteceu.
     *
     * {@link #restaurar} nao mexe aqui de proposito: a janela que vem do arquivo diz como o
     * radio estava quando o app morreu, e nao o que ele fez enquanto o app esteve fechado. Uma
     * janela que atravessa o morte do processo continua aberta no arquivo -- o radio nao parou de
     * existir -- mas o tempo dela la dentro ninguem observou, e contar aquilo como medida seria
     * afirmar sobre um trecho que a vigia nao viu.
     */
    private long observacaoDesdeMs;

    /** Quem anota as janelas no arquivo. Nulo ate la: o dominio funciona sozinho na cartilha. */
    public synchronized void definirOuvidor(OuvidorDeRadios ouvidor) {
        this.ouvidor = ouvidor;
    }

    /**
     * Anota uma mudanca de energia. Repetir o estado atual nao e transicao: o Android
     * reentrega o mesmo estado e uma janela nova a cada entrega contaminaria a soma do
     * dia.
     *
     * Instante anterior ao ultimo anotado do mesmo radio e recusado em silencio, pela
     * mesma razao do relogio em {@code EstadoDaLeitura.relogioVivo}: um trecho com
     * duracao negativa envenenaria todas as somas seguintes. Quem ajusta o relogio do
     * aparelho para tras perde a transicao ate o relogio voltar a andar, e a entrega
     * real seguinte resolve em segundos.
     */
    public synchronized void registrar(Radio radio, boolean ligado, long instanteMs) {
        if (radio == null) {
            throw new IllegalArgumentException("radio obrigatorio");
        }
        if (instanteMs < 0L) {
            throw new IllegalArgumentException("instante negativo");
        }
        Long anterior = ultimoInstante.get(radio);
        if (anterior != null && instanteMs < anterior.longValue()) {
            return;
        }
        if (observacaoDesdeMs == 0L) {
            observacaoDesdeMs = instanteMs;
        }
        ultimoInstante.put(radio, Long.valueOf(instanteMs));
        Janela aberta = emAndamento.get(radio);
        Janela recemFechada = null;
        if (aberta != null) {
            if (aberta.ligado == ligado) {
                return;
            }
            recemFechada = new Janela(radio, aberta.ligado, aberta.inicioMs, instanteMs);
            fechadas.add(recemFechada);
        }
        Janela recemAberta = new Janela(radio, ligado, instanteMs, 0L);
        emAndamento.put(radio, recemAberta);
        if (ouvidor != null) {
            if (recemFechada != null) {
                ouvidor.janelaFechada(recemFechada);
            }
            ouvidor.janelaAberta(recemAberta);
        }
    }

    /**
     * Reabre o historico que ja esta gravado, sem avisar o ouvidor: quem restaura nao
     * reescreve o que acabou de ler. A lista vem do banco em (radio, inicio) e com a
     * janela aberta do radio por ultimo, com {@code fimMs} zero. Radio sem linha fica
     * sem historia, que e o mesmo "nunca vi este radio" de antes -- e nao "estava
     * desligado o dia todo".
     *
     * Chamado uma vez, antes de qualquer evento do processo: restaurar duas vezes
     * duplicaria as linhas fechadas.
     */
    public synchronized void restaurar(List<Janela> janelas) {
        if (janelas == null) {
            throw new IllegalArgumentException("janelas obrigatorias");
        }
        for (Janela janela : janelas) {
            if (janela == null || janela.radio == null) {
                throw new IllegalArgumentException("janela sem radio");
            }
            if (janela.inicioMs < 0L || janela.fimMs < 0L) {
                throw new IllegalArgumentException("instante negativo");
            }
            if (!janela.emAndamento()) {
                fechadas.add(janela);
                marcarInstante(janela.radio, janela.fimMs);
                continue;
            }
            emAndamento.put(janela.radio, janela);
            marcarInstante(janela.radio, janela.inicioMs);
        }
    }

    /** O relogio mais avancado ja visto do radio, que e o que recusa o instante de atras. */
    private void marcarInstante(Radio radio, long instanteMs) {
        Long anterior = ultimoInstante.get(radio);
        if (anterior == null || instanteMs > anterior.longValue()) {
            ultimoInstante.put(radio, Long.valueOf(instanteMs));
        }
    }

    /** A janela aberta neste momento, ou null quando o radio nunca teve evento. */
    public synchronized Janela janelaEmAndamento(Radio radio) {
        return emAndamento.get(radio);
    }

    /**
     * O estado do radio num instante do historico. Null quando o instante e anterior
     * ao primeiro evento anotado: "antes da historia" nao e desligado.
     */
    public synchronized Boolean estadoEm(Radio radio, long instanteMs) {
        if (radio == null) {
            throw new IllegalArgumentException("radio obrigatorio");
        }
        Janela anterior = null;
        for (Janela janela : fechadas) {
            if (janela.radio == radio && janela.inicioMs <= instanteMs) {
                anterior = janela;
            }
        }
        Janela aberta = emAndamento.get(radio);
        if (aberta != null && aberta.inicioMs <= instanteMs) {
            return Boolean.valueOf(aberta.ligado);
        }
        return anterior == null ? null : Boolean.valueOf(anterior.ligado);
    }

    /**
     * O instante mais antigo que o historico conhece em qualquer um dos dois radios, ou
     * zero quando ele ainda nao viu nada. Serve para a tela dizer "nunca ficou desligado"
     * sem fazer quem olha acreditar que o radio ficou ligado desde sempre: antes deste
     * instante o app nao observou nada, e zero minutos ali e falta de historia, nao
     * resultado.
     */
    public synchronized long primeiroInstanteVisto() {
        long maisAntigo = 0L;
        for (Janela janela : fechadas) {
            if (maisAntigo == 0L || janela.inicioMs < maisAntigo) {
                maisAntigo = janela.inicioMs;
            }
        }
        for (Janela janela : emAndamento.values()) {
            if (maisAntigo == 0L || janela.inicioMs < maisAntigo) {
                maisAntigo = janela.inicioMs;
            }
        }
        return maisAntigo;
    }

    /**
     * Desde quando este processo esta de fato olhando os radios; zero quando ele nunca olhou.
     * Diferente de {@link #primeiroInstanteVisto()}, que conhece a janela antiga vinda do arquivo.
     */
    public synchronized long observacaoDesde() {
        return observacaoDesdeMs;
    }

    /**
     * A vigia via o radio desde o instante pedido?
     *
     * E a cerca de quem vai dizer "neste periodo o Bluetooth nao desligou": a frase so e
     * verdadeira sobre o tempo que o app acompanhou. Um periodo que comeca antes da primeira
     * anotacao viva -- app fechado, permissao recusada, processo que acabou de nascer -- nao
     * tem o que negar, e responder "nao desligou" ali seria contar o silencio como resultado.
     */
    public synchronized boolean observavaDesde(long deMs) {
        return observacaoDesdeMs > 0L && deMs >= observacaoDesdeMs;
    }

    /**
     * As janelas de um radio que estavam no estado pedido dentro do periodo, ja cortadas
     * nas bordas do periodo. A janela em andamento fecha no fim do periodo, que e o
     * "agora" de quem pede o relatorio.
     */
    public synchronized List<Janela> janelasNoPeriodo(Radio radio, boolean ligado, long deMs, long ateMs) {
        validarPeriodo(deMs, ateMs);
        List<Janela> resultado = new ArrayList<Janela>();
        for (Janela janela : doRadio(radio)) {
            if (janela.ligado != ligado) {
                continue;
            }
            long inicio = Math.max(janela.inicioMs, deMs);
            long fim = janela.emAndamento() ? ateMs : Math.min(janela.fimMs, ateMs);
            if (fim > inicio) {
                resultado.add(new Janela(radio, ligado, inicio, fim));
            }
        }
        return Collections.unmodifiableList(resultado);
    }

    /**
     * Minutos inteiros em que o radio A ficou no estado pedido enquanto o radio B
     * estava no estado pedido, dentro do periodo. E a conta do balcao: "das 9 as 11 a
     * loja ficou sem Bluetooth e mediu pela rede local".
     *
     * Radio sem historico no periodo nao entra na conta: "nunca vi este radio" nao e
     * "ele estava desligado o dia todo", entao a resposta honesta e menos.
     *
     * O minuto parcial fica de fora: a soma e de minutos cheios, para o numero na tela
     * nunca prometer mais tempo do que foi medido.
     */
    public synchronized long minutosNoPeriodo(Radio radioA, boolean estadoA, Radio radioB, boolean estadoB,
            long deMs, long ateMs) {
        validarPeriodo(deMs, ateMs);
        List<Janela> deA = janelasNoPeriodo(radioA, estadoA, deMs, ateMs);
        List<Janela> deB = janelasNoPeriodo(radioB, estadoB, deMs, ateMs);
        long sobreposicaoMs = 0L;
        int i = 0;
        int j = 0;
        while (i < deA.size() && j < deB.size()) {
            Janela a = deA.get(i);
            Janela b = deB.get(j);
            long inicio = Math.max(a.inicioMs, b.inicioMs);
            long fim = Math.min(a.fimMs, b.fimMs);
            if (fim > inicio) {
                sobreposicaoMs += fim - inicio;
            }
            if (a.fimMs <= b.fimMs) {
                i++;
            } else {
                j++;
            }
        }
        return sobreposicaoMs / MINUTO_MS;
    }

    /** Minutos de Bluetooth desligado com a rede local ligada dentro do periodo. */
    public synchronized long minutosBluetoothDesligadoComWifiLigado(long deMs, long ateMs) {
        return minutosNoPeriodo(Radio.BLUETOOTH, false, Radio.WIFI, true, deMs, ateMs);
    }

    /** Janelas fechadas e em andamento de um radio, na ordem em que aconteceram. */
    private List<Janela> doRadio(Radio radio) {
        List<Janela> resultado = new ArrayList<Janela>();
        for (Janela janela : fechadas) {
            if (janela.radio == radio) {
                resultado.add(janela);
            }
        }
        Janela aberta = emAndamento.get(radio);
        if (aberta != null) {
            resultado.add(aberta);
        }
        return resultado;
    }

    private static void validarPeriodo(long deMs, long ateMs) {
        if (deMs < 0L || ateMs <= deMs) {
            throw new IllegalArgumentException("periodo invalido");
        }
    }
}