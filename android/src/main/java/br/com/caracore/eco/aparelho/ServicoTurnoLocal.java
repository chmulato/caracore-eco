package br.com.caracore.eco.aparelho;

import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.IBinder;

/**
 * O relogio do turno: batida atras de batida, chamando
 * {@link OperacaoLocal#inspecionarTempo(long)}.
 *
 * Para que ele serve, em linguagem de balcao: o tempo de residencia nao para
 * quando o lojista fecha a tela. Sessao acima do teto de 3 h precisa virar
 * alerta, e a amostra de inventario precisa existir para a media do setor nao
 * sair de uma foto aleatoria. Quem faz isso enquanto ninguem esta olhando e o
 * relogio, nao o dedo no vidro.
 *
 * O que este servico DELIBERADAMENTE nao e: servico em primeiro plano. Ele nao
 * tem `startForeground`, nao tem notificacao e nao tem tipo de servico no
 * manifesto, por tres razoes:
 *
 * - o tipo que a casa usaria (`connectedDevice`) e da onda 4, junto com o
 *   leitor BLE que o justifica; sem leitor, declarar tipo seria pedir acesso que
 *   nada usa;
 * - notificacao permanente na bandeja e a decisao V-68 (docs/02, secao 4.7),
 *   que e do dono: ele escolhe se o celular da loja fica com um icono do Eco o
 *   turno inteiro;
 * - em API 26+, servico comum iniciado sem primeiro plano e parado pelo sistema
 *   pouco depois de o app sair da frente. Isto e aceito aqui, e nao por
 *   esquecimento: o que se perde e o relogio, nunca o dado -- o turno mora no
 *   arquivo, e {@link OperacaoLocal#abrir(android.content.Context)} recompoe
 *   tudo na reabertura, inclusive as sessoes que passaram do teto enquanto o
 *   processo estava morto.
 *
 * `START_NOT_STICKY` segue do mesmo raciocinio: o sistema recriar o servico sem
 * o processo e sem o banco aberto nao recria turno nenhum, e um relogio
 * reiniciando sozinho daria a impressao de continuidade onde so houve espera.
 * A tela, ao voltar para a frente, e quem religa o relogio.
 *
 * A batida e de 30 s porque {@code PoliticaSessao.padrao()} amostra o inventario
 * a cada 30 s: o relogio nao acorda o aparelho mais vezes do que o dominio pede
 * para ser acordado.
 */
public final class ServicoTurnoLocal extends Service {

    /** Mesma cadencia da amostragem de inventario da politica de fabrica. */
    static final long PASSO_MS = 30_000L;

    private Handler relogio;

    private final Runnable batida = new Runnable() {
        @Override
        public void run() {
            OperacaoLocal operacao = ((EcoAplicacao) getApplication()).operacao();
            operacao.inspecionarTempo(System.currentTimeMillis());
            relogio.postDelayed(this, PASSO_MS);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        relogio = new Handler(Looper.getMainLooper());
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // Uma unica fila de batidas, nao uma por startService: a tela pode
        // voltar para a frente muitas vezes, e duas filas escreveriam a mesma
        // amostra duas vezes no arquivo.
        relogio.removeCallbacks(batida);
        relogio.post(batida);
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        relogio.removeCallbacks(batida);
        super.onDestroy();
    }

    /**
     * Sem ligacao: quem manda neste servico e a propria tela, por
     * {@code startService}. Retornar null e o contrato de um servico que nunca e
     * vinculado, e nao um descuido -- Android exige o metodo.
     */
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
