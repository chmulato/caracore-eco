// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.WifiManager;
import android.os.Build;

import br.com.caracore.eco.dados.ProjetorRadios;
import br.com.caracore.eco.dominio.EstadoDosRadios;
import br.com.caracore.eco.dominio.RondaDosRadios;

/**
 * As janelas de energia dos dois radios do aparelho, anotadas enquanto o processo do
 * Eco existe -- e gravadas no arquivo quando ha um projector na mao.
 *
 * Este arquivo e a unica ponta Android da vigia. A sequencia dos tres degraus, o que fazer
 * quando o adaptador nao responde e as contas de recusa moram em {@link RondaDosRadios}, que
 * nao importa nada do SDK e por isso e provada na cartilha de mesa
 * (ferramentas/rodar-testes-unitarios.bat) sem aparelho, sem permissao pendente e sem banco.
 * Aqui fica apenas a traducao: o adaptador vira sonda, o {@code registerReceiver} vira
 * campainha e o {@code ProjetorRadios} vira arquivo.
 *
 * Por que a vigia mora no processo e nao no servico de leitura: o servico do Bluetooth so
 * ouve o radio enquanto a cobertura esta ligada, e o trecho que o lojista quer ler no
 * relatorio e justamente o tempo em que o Bluetooth ficou desligado -- ou seja, quando o
 * servico nao esta rodando. Um radio que ouve o processo inteiro nao depende de qual motor
 * esta ligado, e o historico nao comeca do zero a cada ida e volta a tela.
 *
 * Aqui entra so o extremo definitivo de cada aviso. O Android avisa
 * {@code STATE_TURNING_ON}/{@code STATE_TURNING_OFF} antes de chegar em
 * {@code STATE_ON}/{@code STATE_OFF}, e {@code ENABLING}/{@code DISABLING} antes de
 * {@code ENABLED}/{@code DISABLED}: pisca de estado intermediario nao e transicao, entao
 * estes viram {@code null} na sonda e o {@link EstadoDosRadios} decide o resto.
 *
 * Nada aqui varre rede nem consome bateria: os dois avisos saem do sistema quando o
 * lojista mexe no radio, e nao ha polling. O Bluetooth classico nao tem energia propria
 * -- a descoberta anda em cima do mesmo adaptador -- entao {@code BLUETOOTH} cobre o
 * classico e o BLE com uma so historia.
 */
public final class VigiaDeRadios {

    private final Context contexto;
    private final RondaDosRadios ronda;
    private final ProjetorRadios projetor;
    private BroadcastReceiver receptor;

    /**
     * @param projetor quem grava as janelas no arquivo; {@code null} deixa a vigia em
     *                 memoria, que e o caso do aparelho sem banco aberto e o da cartilha
     */
    public VigiaDeRadios(Context contexto, ProjetorRadios projetor) {
        this.contexto = contexto.getApplicationContext();
        this.projetor = projetor;
        this.ronda = new RondaDosRadios(new SondaDoAparelho(), new CampainhaDoAparelho(),
                projetor == null ? RondaDosRadios.SEM_ARQUIVO : new ArquivoDoAparelho());
    }

    /** O historico que a tela e o relatorio de cobertura leem. */
    public EstadoDosRadios historico() {
        return ronda.historico();
    }

    /**
     * Comeca a ouvir os dois radios, e tenta de novo o que uma chamada anterior nao conseguiu.
     *
     * A ordem dos degraus -- arquivo, semente, campainha -- e escrita na ronda, junto das contas
     * que ela faz quando um deles recusa.
     */
    public void vigiar() {
        ronda.vigiar(System.currentTimeMillis());
    }

    /**
     * A vigia esta de fato ouvindo? {@code false} e o caso do aparelho sem permissao concedida e
     * o do registro recusado: ali o relatorio so tem o que a semente viu, e dizer "o Bluetooth nao
     * desligou neste periodo" seria afirmar sobre um tempo que ninguem observou.
     */
    public boolean vigiando() {
        return ronda.vigiando();
    }

    /** Contas de gravacao: quantas janelas foram escritas e quantas o arquivo recusou. */
    public long escritas() {
        return projetor == null ? 0L : projetor.escritas();
    }

    public long recusas() {
        return projetor == null ? 0L : projetor.recusas();
    }

    /** Aberturas que a trava do arquivo recusou e o projector sarou fechando a linha velha. */
    public long aberturasRecuperadas() {
        return projetor == null ? 0L : projetor.aberturasRecuperadas();
    }

    /** Aberturas que nem o saramento salvou: o radio ficou sem linha e a contagem nomeia. */
    public long aberturasTravadas() {
        return projetor == null ? 0L : projetor.aberturasTravadas();
    }

    /**
     * Avisos que chegaram mas nao viraram janela por culpa do arquivo (disco cheio, banco
     * fechado). Diferente de recusa: a recusa e o projector sem linha para fechar, aqui e a
     * escrita que estourou, e o historico segue vivo em memoria.
     */
    public long falhasDeRegistro() {
        return ronda.falhasDeRegistro();
    }

    /**
     * Perguntas de estado que o sistema nao respondeu -- no Android 12+, ler o adaptador sem
     * {@code BLUETOOTH_CONNECT} estoura aqui. Contadas porque a ausencia de resposta nao e
     * "desligado": quem le o relatorio precisa poder dizer que houve um tempo em que a vigia
     * nao sabe nada.
     */
    public long sondasRecusadas() {
        return ronda.sondasRecusadas();
    }

    /** Tentativas de registro do receptor que o sistema recusou. Cada uma delas e um periodo mudo. */
    public long registrosRecusados() {
        return ronda.registrosRecusados();
    }

    /**
     * O adaptador e o gestor de rede vistos como as duas perguntas de tres respostas que a ronda faz.
     *
     * Radio ausente devolve {@code null} sem contar recusa: aparelho sem Bluetooth nao e recusa do
     * sistema, e a conta de sondas recusadas serve para dizer "perguntei e nao me responderam", nao
     * "este aparelho nao tem radio". Responder {@code false} em qualquer um dos dois casos abriria no
     * arquivo um desligamento que alguem nunca viu.
     */
    private final class SondaDoAparelho implements RondaDosRadios.Sonda {

        private BluetoothAdapter adaptador;
        private WifiManager rede;

        @Override
        public Boolean bluetoothLigado() {
            BluetoothAdapter bluetooth = bluetooth();
            if (bluetooth == null) {
                return null;
            }
            int estado = bluetooth.getState();
            if (estado == BluetoothAdapter.STATE_ON) {
                return Boolean.TRUE;
            }
            return estado == BluetoothAdapter.STATE_OFF ? Boolean.FALSE : null;
        }

        @Override
        public Boolean wifiLigado() {
            WifiManager wifi = wifi();
            return wifi == null ? null : Boolean.valueOf(wifi.isWifiEnabled());
        }

        private BluetoothAdapter bluetooth() {
            if (adaptador == null) {
                Object gerente = contexto.getSystemService(Context.BLUETOOTH_SERVICE);
                adaptador = gerente instanceof BluetoothManager
                        ? ((BluetoothManager) gerente).getAdapter() : null;
            }
            return adaptador;
        }

        private WifiManager wifi() {
            if (rede == null) {
                Object servico = contexto.getSystemService(Context.WIFI_SERVICE);
                rede = servico instanceof WifiManager ? (WifiManager) servico : null;
            }
            return rede;
        }
    }

    /**
     * O registro do aviso, visto como uma pergunta que admite recusa.
     *
     * Devolver {@code false} em vez de deixar a excecao subir e o que faz a conta existir nos dois
     * jeitos que o sistema recusa -- lancar por contexto sem fila de broadcast e devolver nulo por
     * permissao negada -- sem a ronda precisar conhecer o SDK.
     */
    private final class CampainhaDoAparelho implements RondaDosRadios.Campainha {

        @Override
        public boolean anexar(RondaDosRadios.Alarme alarme) {
            BroadcastReceiver novoReceptor = null;
            try {
                // O filtro nasce dentro do try: um deles estoura se a plataforma nao conhece a acao,
                // e deixar a construcao do lado de fora derrubava o app antes de qualquer conta.
                IntentFilter filtro = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
                filtro.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
                novoReceptor = new ReceptorDoAparelho(alarme);
                if (Build.VERSION.SDK_INT >= 33) {
                    // EXPORTED e o que a casa ja usa no receptor do scanner (ServicoLeituraBluetooth
                    // :252) pela mesma razao: estes broadcasts sao protegidos e saem do UID do
                    // sistema, nao do UID do app, entao um registro NOT_EXPORTED no Android 13+ do
                    // moto g(50) deixa de entregar o aviso -- a janela simplesmente nao aparece.
                    // Ficar exposto abriria a porta para estado inventado por outro aplicativo, e
                    // isso se neutraliza na sonda: o aviso so toca a campainha, o valor gravado e o
                    // que o adaptador responde quando a campainha toca.
                    contexto.registerReceiver(novoReceptor, filtro, Context.RECEIVER_EXPORTED);
                } else {
                    contexto.registerReceiver(novoReceptor, filtro);
                }
            } catch (RuntimeException registroRecusado) {
                return false;
            }
            // Guardar o receptor so depois que o sistema aceitou: guardar antes faria um
            // `unregisterReceiver` futuro estourar por algo que nunca foi registrado.
            receptor = novoReceptor;
            return true;
        }
    }

    /** O arquivo das janelas: e o projector da camada de dados, visto pela ronda. */
    private final class ArquivoDoAparelho implements RondaDosRadios.Arquivo {

        @Override
        public void religar(EstadoDosRadios historico) {
            // Banco ilegivel no instante de abrir nao pode calar a vigia: a ronda conta a falha,
            // as janelas desta sessao continuam no historico em memoria e o relatorio sai -- so
            // nao atravessa a morte do processo.
            projetor.conectar(historico);
        }
    }

    /**
     * O aviso que chega do sistema. Uma unica linha de substancia: traduz a acao em radio e
     * bate na campainha da ronda, que entao re-pergunta ao adaptador e anota o extremo.
     *
     * Nada aqui sobe para a fila do sistema: um lanca-fogo dentro de {@code onReceive} derruba
     * o processo inteiro no toque do lojista em ligar o radio.
     */
    private static final class ReceptorDoAparelho extends BroadcastReceiver {

        private final RondaDosRadios.Alarme alarme;

        private ReceptorDoAparelho(RondaDosRadios.Alarme alarme) {
            this.alarme = alarme;
        }

        @Override
        public void onReceive(Context contexto, Intent intent) {
            EstadoDosRadios.Radio radio = radioDe(intent == null ? null : intent.getAction());
            if (radio == null) {
                return;
            }
            alarme.radioAvisou(radio, System.currentTimeMillis());
        }

        /** A acao protegida que chegou virou qual dos dois radios? Desconhecida devolve null. */
        private static EstadoDosRadios.Radio radioDe(String acao) {
            if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(acao)) {
                return EstadoDosRadios.Radio.BLUETOOTH;
            }
            if (WifiManager.WIFI_STATE_CHANGED_ACTION.equals(acao)) {
                return EstadoDosRadios.Radio.WIFI;
            }
            return null;
        }
    }
}
