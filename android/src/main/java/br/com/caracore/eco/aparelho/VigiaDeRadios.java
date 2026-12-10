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

/**
 * As janelas de energia dos dois radios do aparelho, anotadas enquanto o processo do
 * Eco existe -- e gravadas no arquivo quando ha um projector na mao.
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
    private final ProjetorRadios projetor;
    private BroadcastReceiver receptor;
    private BluetoothAdapter adaptador;
    private WifiManager rede;
    private long falhasDeRegistro;

    /**
     * @param projetor quem grava as janelas no arquivo; {@code null} deixa a vigia em
     *                 memoria, que e o caso do aparelho sem banco aberto e o da cartilha
     */
    public VigiaDeRadios(Context contexto, ProjetorRadios projetor) {
        this.contexto = contexto.getApplicationContext();
        this.projetor = projetor;
    }

    /** O historico que a tela e o relatorio de cobertura leem. */
    public EstadoDosRadios historico() {
        return historico;
    }

    /**
     * Comeca a ouvir os dois radios. A ordem importa: primeiro o projector le o arquivo e
     * religa a janela que estava aberta quando o processo morreu, depois a semente diz em
     * que estado os radios estao agora, e so entao o receptor entra. Deixar a semente
     * antes da leitura abriria uma janela nova em cima da que ja tinha comeco ontem, e o
     * trecho que atravessou a noite sairia do relatorio em pedacos.
     */
    public void vigiar() {
        if (projetor != null) {
            try {
                projetor.conectar(historico);
            } catch (RuntimeException arquivoRecusado) {
                // Banco ilegivel no instante de abrir nao pode calar a vigia: sem o
                // projector religado, as janelas desta sessao continuam no historico em
                // memoria e o relatorio sai, so nao atravessa a morte do processo.
                falhasDeRegistro++;
            }
        }
        semearEstadoAtual();
        registrarReceptor();
    }

    /** Contas de gravacao: quantas janelas foram escritas e quantas o arquivo recusou. */
    public long escritas() {
        return projetor == null ? 0L : projetor.escritas();
    }

    public long recusas() {
        return projetor == null ? 0L : projetor.recusas();
    }

    /**
     * Avisos que chegaram mas nao viraram janela por culpa do arquivo (disco cheio,
     * banco fechado). Diferente de recusa: a recusa e o projector sem linha para fechar,
     * aqui e a escrita que estourou, e o historico segue vivo em memoria.
     */
    public long falhasDeRegistro() {
        return falhasDeRegistro;
    }

    private void semearEstadoAtual() {
        long agora = System.currentTimeMillis();
        BluetoothAdapter bluetooth = bluetooth();
        if (bluetooth != null) {
            registrar(EstadoDosRadios.Radio.BLUETOOTH,
                    bluetooth.getState() == BluetoothAdapter.STATE_ON, agora);
        }
        WifiManager wifi = wifi();
        if (wifi != null) {
            registrar(EstadoDosRadios.Radio.WIFI, wifi.isWifiEnabled(), agora);
        }
    }

    private void registrarReceptor() {
        IntentFilter filtro = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        filtro.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
        receptor = new BroadcastReceiver() {
            @Override
            public void onReceive(Context contexto, Intent intent) {
                anotar(intent.getAction());
            }
        };
        if (Build.VERSION.SDK_INT >= 33) {
            // EXPORTED e o que a casa ja usa no receptor do scanner (ServicoLeituraBluetooth
            // :252) pela mesma razao: estes broadcasts sao protegidos e saem do UID do
            // sistema, nao do UID do app, entao um registro NOT_EXPORTED no Android 13+ do
            // moto g(50) deixa de entregar o aviso -- a janela simplesmente nao aparece.
            // Ficar exposto abriria a porta para estado inventado por outro aplicativo, e
            // isso se neutraliza la embaixo: o aviso so toca a campainha, o valor gravado
            // e o que o adaptador responde quando a campainha toca.
            contexto.registerReceiver(receptor, filtro, Context.RECEIVER_EXPORTED);
        } else {
            contexto.registerReceiver(receptor, filtro);
        }
    }

    /**
     * Anota o extremo que o adaptador mostra agora, nao o extra do aviso. Um
     * {@code ACTION_STATE_CHANGED} fora de ordem, repetido ou enviado por outro
     * aplicativo no maximo faz uma passada de leitura no adaptador; o que entra no
     * historico passa pelos dois unicos valores que ele aceita como transicao.
     */
    private void anotar(String acao) {
        long agora = System.currentTimeMillis();
        if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(acao)) {
            BluetoothAdapter bluetooth = bluetooth();
            if (bluetooth == null) {
                return;
            }
            int estado = bluetooth.getState();
            if (estado == BluetoothAdapter.STATE_ON || estado == BluetoothAdapter.STATE_OFF) {
                registrar(EstadoDosRadios.Radio.BLUETOOTH, estado == BluetoothAdapter.STATE_ON, agora);
            }
            return;
        }
        if (WifiManager.WIFI_STATE_CHANGED_ACTION.equals(acao)) {
            WifiManager wifi = wifi();
            if (wifi == null) {
                return;
            }
            registrar(EstadoDosRadios.Radio.WIFI, wifi.isWifiEnabled(), agora);
        }
    }

    /**
     * Registrar no dominio e a unica escrita que a vigia faz, entao o try nao protege
     * conta de janela: protege o processo. O gravador roda aqui dentro e pode estourar por
     * disco cheio ou banco fechado; deixar a excecao subir fecharia o app no toque do
     * lojista em ligar o Bluetooth, que e justamente o caminho que ele usa na loja.
     */
    private void registrar(EstadoDosRadios.Radio radio, boolean ligado, long instanteMs) {
        try {
            historico.registrar(radio, ligado, instanteMs);
        } catch (RuntimeException gravacaoRecusada) {
            falhasDeRegistro++;
        }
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
