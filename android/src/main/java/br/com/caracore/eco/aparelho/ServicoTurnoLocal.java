// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.app.Activity;
import android.app.KeyguardManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.IBinder;
import android.os.PowerManager;

import br.com.caracore.eco.dominio.PoliticaDeInicioDoTurno;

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
 *
 * Desde 05/12/2026 esta batida tambem e o relogio do canal de atualizacao:
 * {@link ConferenciaDoCanal#bater(long)} pergunta ao {@code PlanejadorDeCanal} se
 * a janela chegou, e so nesse caso existe um fio de contato. E a escolha da ficha
 * 2 desenhada em docs/01 (secao 15.3, item 3) com a decisao D-7 do mesmo documento
 * resolvida "dentro do processo": nao ha `WorkManager`, `AlarmManager` nem
 * `JobScheduler` novo, e o custo aceito e o mesmo do turno -- com a tela fora de
 * cena e o servico parado pelo API 26+, a checagem para. Ela nunca perde dado: o
 * que se adia e uma pergunta, e ela e refeita na proxima vez que alguem abre o Eco
 * (ainda nao existe botao de "procurar atualizacao" na tela; o
 * {@code pedidoManualLibera} do planejador esta pronto para a onda que o criar).
 */
public final class ServicoTurnoLocal extends Service {

    /** Mesma cadencia da amostragem de inventario da politica de fabrica. */
    static final long PASSO_MS = 30_000L;

    /**
     * Liga o relogio do turno somente quando o app esta mesmo na frente. Em API
     * 31+ o Android recusa, com BackgroundServiceStartNotAllowedException, um
     * servico comum pedido com o app em segundo plano, e a recusa derruba o
     * processo no meio do resume (medido em 10/12/2026 no moto g(50) 5G). Adiar
     * custa uma batida de relogio, nunca dado: o turno mora no arquivo e a
     * proxima vez que a tela volta para a frente religa o relogio.
     */
    public static void ligarSePermitido(Context contexto, Activity atividade) {
        if (contexto == null) {
            return;
        }
        PowerManager power = (PowerManager) contexto.getSystemService(Context.POWER_SERVICE);
        KeyguardManager keyguard = (KeyguardManager) contexto.getSystemService(Context.KEYGUARD_SERVICE);
        boolean telaAcesa = power != null && power.isInteractive();
        boolean chaveTrancada = keyguard == null || keyguard.isKeyguardLocked();
        boolean atividadeViva = atividade != null && !atividade.isFinishing();
        if (PoliticaDeInicioDoTurno.decidir(telaAcesa, chaveTrancada, atividadeViva)
                != PoliticaDeInicioDoTurno.Decisao.LIGAR) {
            return;
        }
        try {
            contexto.startService(new Intent(contexto, ServicoTurnoLocal.class));
        } catch (RuntimeException e) {
            // Corrida entre o resume e a troca de frente: a politica viu frente e o
            // sistema ja tinha largado o app. O proximo resume religa o relogio.
        }
    }

    private Handler relogio;

    private final Runnable batida = new Runnable() {
        @Override
        public void run() {
            long agora = System.currentTimeMillis();
            EcoAplicacao aplicacao = (EcoAplicacao) getApplication();
            aplicacao.operacao().inspecionarTempo(agora);
            // Fonte de rede selecionada: a mesma batida manda ouvir o segmento local.
            // Devolve em milissegundos -- quem espera a janela de escuta e o fio
            // "eco-rede", nunca este relogio.
            aplicacao.operacao().baterLeituraRede(agora);
            // Ficha 2 do canal: a mesma batida pergunta se chegou a janela de
            // conferir versao nova. Devolve em milissegundos -- quem fala com a
            // rede e o fio do contato, nunca este relogio.
            aplicacao.conferenciaDoCanal().bater(agora);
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
