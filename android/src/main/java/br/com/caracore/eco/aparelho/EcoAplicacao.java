// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.app.Application;

import br.com.caracore.eco.dados.ProjetorRadios;

/**
 * Dono do banco enquanto o processo do Eco existe.
 *
 * A {@link OperacaoLocal} mora aqui, e nao na Activity, por tres motivos que a
 * camada de dados ja cobrou em outra parte do sistema:
 *
 * - um arquivo, um abridor. {@link EcoBanco} estende `SQLiteOpenHelper`, e o
 *   `SQLiteOpenHelper` faz o seu trabalho bem enquanto houver um por arquivo.
 *   Dois abridores no mesmo processo significam duas piscinas de conexao e o
 *   `PRAGMA busy_timeout = 5000` do {@link EcoBanco} virando a unica coisa entre
 *   o radio e o caixa;
 * - o turno nao pode morrer com a tela. A Activity e destruida ao girar o
 *   aparelho; o motor com as sessoes abertas e o contador de emendas precisa
 *   sobreviver a isso. Quem sobrevive ao giro e o processo, e o processo tem um
 *   {@code Application};
 * - {@link ServicoTurnoLocal} e a tela precisam do MESMO motor. Se cada um
 *   abrisse o seu, a batida do relogio escreveria num projeto e o painel leria
 *   outro, e a divergencia so apareceria no relatorio do dia seguinte.
 *
 * `onCreate` do Application roda antes de qualquer Activity e antes de
 * {@link ServicoTurnoLocal#onCreate()}, entao {@link #operacao()} esta pronto
 * para os dois. O banco abre aqui, no fio principal: criar
 * {@code caracore_eco.db} e rodar o {@code EsquemaBanco} numa instalacao nova e
 * alguns milissegundos de tabela vazia, e a onda 5 e que vai trazer historico e
 * exportacao capazes de justificar um fio de trabalho.
 *
 * O processo nunca fecha "por dentro": quem decide o fim dele e o Android. Na
 * reabertura, este metodo roda de novo, {@link OperacaoLocal#abrir(android.content.Context)}
 * le o arquivo e o turno volta -- que e exatamente o que a Fase de Validacao
 * Real em Bancada vai apertar no aparelho fisico.
 */
public final class EcoAplicacao extends Application {

    private OperacaoLocal operacao;

    private VigiaDeRadios radios;

    private ConferenciaDoCanal conferenciaDoCanal;

    @Override
    public void onCreate() {
        super.onCreate();
        this.operacao = OperacaoLocal.abrir(this);
        this.radios = new VigiaDeRadios(this, new ProjetorRadios(this.operacao.portaDoBanco()));
        try {
            this.radios.vigiar();
        } catch (RuntimeException falhaNaVigia) {
            // Ouvir os radios e acessorio do relatorio de cobertura, nao o caminho que o
            // lojista atravessa para medir a loja. A vigia ja nao deixa nenhuma das tres
            // perguntas subir (arquivo, semente, registro), entao isto aqui e a rede por
            // baixo: se ainda assim este aparelho recusar o inicio, o app abre sem as janelas
            // de radio, e a proxima leitura do relatorio tenta de novo -- `vigiar()` refaz
            // apenas o degrau que faltou.
        }
    }

    /**
     * O fio motor-banco-recomposicao deste processo. Nao devolve null: quem
     * chega aqui ja esta com o {@code Application} criado.
     */
    public OperacaoLocal operacao() {
        return operacao;
    }

    /**
     * As janelas de energia dos dois radios deste processo. Nascem antes de qualquer
     * Activity, porque o trecho que o relatorio precisa ler e o tempo em que o radio
     * ficou desligado -- que pode ter comecado antes de o lojista abrir o app.
     */
    public VigiaDeRadios radios() {
        return radios;
    }

    /**
     * A cadencia do canal de atualizacao deste processo, criada na primeira
     * batida que perguntar. Mora aqui, e nao no {@link ServicoTurnoLocal}, pelo
     * mesmo motivo do banco: o servico morre e renasce conforme a tela vai e vem,
     * e um relogio de cadencia que nasce a cada renascimento comeca sem historico
     * -- e o piso de um minuto entre contato e contato deixaria de valer na
     * terceira ida a frente do aparelho. Um arquivo, um abridor; uma cadencia, um
     * dono.
     *
     * Criado sob demanda e nunca no {@code onCreate}: abrir o canal nao pode
     * acrescentar um passo ao inicio do app, que e o unico momento em que o
     * lojista espera.
     */
    public ConferenciaDoCanal conferenciaDoCanal() {
        if (conferenciaDoCanal == null) {
            conferenciaDoCanal = new ConferenciaDoCanal(this);
        }
        return conferenciaDoCanal;
    }
}
