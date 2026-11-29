package br.com.caracore.eco.aparelho;

import android.app.Application;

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

    @Override
    public void onCreate() {
        super.onCreate();
        this.operacao = OperacaoLocal.abrir(this);
    }

    /**
     * O fio motor-banco-recomposicao deste processo. Nao devolve null: quem
     * chega aqui ja esta com o {@code Application} criado.
     */
    public OperacaoLocal operacao() {
        return operacao;
    }
}
