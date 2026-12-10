package br.com.caracore.eco.aparelho;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.WifiManager;
import android.os.Build;

import br.com.caracore.eco.dominio.EstadoDosRadios;

/**
 * As janelas de energia dos dois radios do aparelho, anotadas enquanto o processo do
 * Eco existe.
 *
 * Por que mora no processo e nao no servico de leitura: o servico do Bluetooth so ouve o
 * radio enquanto a cobertura esta ligada, e o trecho que o lojista quer ler no relatorio
 * e justamente o tempo em que o Bluetooth ficou desligado -- ou seja, quando o servico
 * nao esta rodando. Um radio que ouve o processo inteiro nao depende de qual motor esta
 * ligado, e o historico nao comeca do zero a cada ida e volta a tela.
 *
 * Aqui entra so o extremo definitivo de cada aviso. O Android avisa
 * {@code STATE_TURNING_ON}/{@code STATE_TURNING_OFF} antes de chegar em
 * {@code STATE_ON}/{@code STATE_OFF}, e {@code ENABLING}/{@code DISABLING} antes de
 * {@code ENABLED}/{@code DISABLED}: pisca de estado intermediario nao e transicao, entao
 * estes sao ignorados e o {@link EstadoDosRadios} decide o resto.
 *
 * Nada aqui varre rede nem consome bateria: os dois avisos saem do sistema quando o
 * lojista mexe no radio, e nao ha polling. O Bluetooth classico nao tem energia propria
 * -- a descoberta anda em cima do mesmo adaptador -- entao {@code BLUETOOTH} cobre o
 * classico e o BLE com uma so historia.
 */
public final class VigiaDeRadios {

    private final Context contexto;
    private final EstadoDosRadios historico = new EstadoDosRadios();
    private BroadcastReceiver receptor;

    public VigiaDeRadios(Context contexto) {
        this.contexto = contexto.getApplicationContext();
    }

    /** O historico que a tela e o relatorio de cobertura leem. */
    public EstadoDosRadios historico() {
        return historico;
    }

    /**
     * Comeca a ouvir os dois radios. Grava o estado de agora como primeira janela antes
     * de registrar o receptor: sem a semente, um Bluetooth desligado desde a noite so
     * ganha comeco no proximo pisca depois de o app abrir.
     */
    public void vigiar() {
        semearEstadoAtual();
        registrarReceptor();
    }

    private void semearEstadoAtual() {
        long agora = System.currentTimeMillis();
        BluetoothManager gerente = (BluetoothManager) contexto.getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adaptador = gerente == null ? null : gerente.getAdapter();
        if (adaptador != null) {
            historico.registrar(EstadoDosRadios.Radio.BLUETOOTH,
                    adaptador.getState() == BluetoothAdapter.STATE_ON, agora);
        }
        WifiManager wifi = (WifiManager) contexto.getSystemService(Context.WIFI_SERVICE);
        if (wifi != null) {
            historico.registrar(EstadoDosRadios.Radio.WIFI, wifi.isWifiEnabled(), agora);
        }
    }

    private void registrarReceptor() {
        IntentFilter filtro = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        filtro.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
        receptor = new BroadcastReceiver() {
            @Override
            public void onReceive(Context contexto, Intent intent) {
                anotar(intent);
            }
        };
        if (Build.VERSION.SDK_INT >= 33) {
            // Os dois avisos sao broadcasts protegidos que saem do sistema. Nenhum outro
            // aplicativo precisa alimentar o historico, entao o receptor nao fica exposto
            // a entrada de estado que o aparelho nao entregou.
            contexto.registerReceiver(receptor, filtro, Context.RECEIVER_NOT_EXPORTED);
        } else {
            contexto.registerReceiver(receptor, filtro);
        }
    }

    private void anotar(Intent intent) {
        long agora = System.currentTimeMillis();
        String acao = intent.getAction();
        if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(acao)) {
            int estado = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR);
            if (estado == BluetoothAdapter.STATE_ON || estado == BluetoothAdapter.STATE_OFF) {
                historico.registrar(EstadoDosRadios.Radio.BLUETOOTH,
                        estado == BluetoothAdapter.STATE_ON, agora);
            }
            return;
        }
        if (WifiManager.WIFI_STATE_CHANGED_ACTION.equals(acao)) {
            int estado = intent.getIntExtra(WifiManager.EXTRA_WIFI_STATE, WifiManager.WIFI_STATE_DISABLED);
            if (estado == WifiManager.WIFI_STATE_ENABLED || estado == WifiManager.WIFI_STATE_DISABLED) {
                historico.registrar(EstadoDosRadios.Radio.WIFI,
                        estado == WifiManager.WIFI_STATE_ENABLED, agora);
            }
        }
    }
}
