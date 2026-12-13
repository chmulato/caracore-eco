// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.content.Context;

import br.com.caracore.eco.atualizacao.ChaveDoCanal;
import br.com.caracore.eco.atualizacao.ClienteDeCanal;
import br.com.caracore.eco.atualizacao.PlanejadorDeCanal;
import br.com.caracore.eco.atualizacao.ResultadoDaConferencia;

/**
 * Ficha 2 ligada: a batida do relogio que ja existe pergunta ao canal.
 *
 * Esta classe e o unico lugar do produto que abre soquete, e o unico que cria um
 * fio. Ela **nao** agenda nada: o relogio e o {@link ServicoTurnoLocal}, que ja
 * tinha um {@code Handler} no {@code Looper} principal, e a regra de quando ainda
 * nao e a hora mora inteira em {@link PlanejadorDeCanal}. Nao nasceu
 * `WorkManager`, `AlarmManager`, `JobScheduler` nem um segundo relogio -- e o
 * modulo continua sem AndroidX de proposito.
 *
 * As tres escolhas que dao forma a estas linhas:
 *
 * - **o contato sai do fio que chama.** Android recusa rede no fio principal com
 *   {@code NetworkOnMainThreadException}, e essa excecao e {@code RuntimeException}:
 *   o {@link ClienteDeCanal} nao a converte em estado porque nem a ve. Entao a
 *   batida so da a partida, e o pedido acontece num fio de vida curta. O prazo do
 *   proprio cliente (4 s de conexao, 6 s de leitura) e o que limita a vida dele;
 * - **uma janela em voo por vez.** O piso de {@link PlanejadorDeCanal#PISO_ENTRE_CHAMADAS_MS}
 *   e maior que a batida, entao a cadencia ja segura a fila. O guarda {@code emVoo}
 *   existe para o caso em que o registro ainda nao aconteceu: duas batidas seguidas
 *   nao podem abrir dois soquetes para a mesma pergunta;
 * - **canal fechado nao gasta bateria.** Com {@link ChaveDoCanal#haChaveEmbutida()}
 *   falso -- o estado de um pacote montado sem a linha da chave, ou com um texto
 *   colado que nao da para conferir -- a batida devolve antes de criar fio, e
 *   devolve sem lancar: esta pergunta acontece na thread da tela, no relogio de
 *   30 s. Sem essa linha, cada ciclo acordaria um fio para levar uma recusa
 *   nomeada a parte nenhuma, e um caractere errado na chave pararia a amostragem
 *   inteira. Desde 05/12/2026 a arvore da casa traz a publica oficial colada,
 *   entao quem segura a batida no dia a dia e o relogio do
 *   {@link PlanejadorDeCanal} junto com a janela em voo, nao esta guarda. A
 *   guarda nao e fonte de confianca: o que abre qualquer aviso e a assinatura
 *   conferida, e isso fica no {@code VerificadorDeCanal}.
 *
 * O que esta classe **nao** faz: nao pinta faixa de novidade (a onda da faixa e
 * pedido do dono), nao baixa pacote, nao instala, nao grava nada alem do cache
 * que o proprio cliente guarda na pasta privada, e nao registra nada no log --
 * nenhum {@code Log.} aparece aqui, como ja nao aparece no caminho do
 * {@code ClienteDeCanal}. Falha de rede, prazo estourado, JSON torto ou leitura
 * de versao que nao aconteceu terminam em silencio, e o aparelho segue usando o
 * que tem. O silencio deixou de ser mudo em 06/12/2026: {@link #paraExibir()} le
 * o {@link EstadoDaChave} e a ultima conferencia, e a tela de cobertura mostra a
 * linha -- incluindo "este Android nao fala Ed25519 nativo", que e o piso de
 * aparelho medido pelo validador e nao erro de configuracao da loja.
 */
public final class ConferenciaDoCanal {

    private final Context contexto;
    private final PlanejadorDeCanal planejador = new PlanejadorDeCanal();

    /**
     * Verdadeiro enquanto existe um contato em voo. Escrito e lido so pelo fio
     * principal, porque quem chama e o {@code Handler} do {@link ServicoTurnoLocal};
     * volatile porque quem devolve a janela e o fio do contato.
     */
    private volatile boolean emVoo;

    /** O ultimo contato que chegou ate o fim, seja qual for o estado dele. */
    private volatile ResultadoDaConferencia ultimo;

    /**
     * @param contexto qualquer contexto do processo; o que fica guardado e o
     *                 contexto da aplicacao, para nenhum fio segurar uma Activity
     *                 depois de a tela girar ou fechar.
     */
    public ConferenciaDoCanal(Context contexto) {
        if (contexto == null) {
            throw new IllegalArgumentException("o contexto da conferencia do canal nao pode ser nulo");
        }
        // O contexto da aplicacao e o unico que pode sobreviver a tela que o criou:
        // guardar uma Activity significaria vazar a tela inteira pelo fio do canal.
        this.contexto = contexto.getApplicationContext();
    }

    /**
     * A pergunta da batida: chegou a janela de falar com o canal? Devolve em
     * milissegundos, sempre -- o relogio do turno nunca espera a rede.
     */
    public void bater(long agoraMs) {
        if (emVoo || !ChaveDoCanal.haChaveEmbutida() || !planejador.horaDeConferir(agoraMs)) {
            return;
        }
        emVoo = true;
        final long inicio = agoraMs;
        Thread fio = new Thread(new Runnable() {
            @Override
            public void run() {
                conferir(inicio);
            }
        }, "eco-canal");
        fio.setDaemon(true);
        fio.start();
    }

    /** O ultimo contato terminado, ou {@code null} quando ainda nao aconteceu nenhum. */
    public ResultadoDaConferencia ultima() {
        return ultimo;
    }

    /** Quantas faltam, em milissegundos, para a proxima janela. Zero quando ja e a hora. */
    public long faltaParaConferirMs(long agoraMs) {
        return planejador.faltaParaConferirMs(agoraMs);
    }

    /**
     * Linha da tela de suporte: o estado nomeado da chave (pronta, vazia, fora
     * do base64, invalida ou aparelho sem Ed25519), a cadencia e o desfecho da
     * ultima conferencia. Sem endereco de arquivo nem pedaco de chave.
     */
    public String paraExibir() {
        StringBuilder linha = new StringBuilder(ChaveDoCanal.estado().paraExibir());
        linha.append("; ").append(emVoo ? "contato em voo" : planejador.paraExibir());
        ResultadoDaConferencia resultado = ultimo;
        if (resultado != null) {
            linha.append("; ultima: ").append(resultado.paraExibir());
        }
        return linha.toString();
    }

    // ------------------------------------------------------------------ interno

    /** Roda no fio do contato: pergunta, registra o desfecho na cadencia e devolve a janela. */
    private void conferir(long inicio) {
        try {
            ResultadoDaConferencia resultado = ClienteDeCanal.doApp(contexto.getFilesDir())
                    .conferir(FonteDeVersaoDoAparelho.ler(contexto));
            ultimo = resultado;
            planejador.registrarResultado(inicio, resultado);
        } catch (RuntimeException falha) {
            // Silencio deliberado: uma excecao solta aqui mataria o processo na
            // frente do lojista, e nada do Eco depende deste contato para funcionar.
            // Conta como tentativa sem resposta, para o relogio nao martelar o mesmo
            // erro a cada batida (o teto desse caso e de uma hora).
            planejador.registrarTentativaSemResposta(inicio);
        } finally {
            emVoo = false;
        }
    }
}
