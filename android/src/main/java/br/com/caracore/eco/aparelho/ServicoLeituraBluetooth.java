package br.com.caracore.eco.aparelho;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import br.com.caracore.eco.dominio.RelatorioCobertura;

/** Varredura BLE continua e descoberta classica limitada ao tempo permitido pelo Android. */
public final class ServicoLeituraBluetooth extends Service {

    static final long INTERVALO_AMOSTRA_MS = 30_000L;
    private static final long INTERVALO_DESCOBERTA_MS = 15_000L;
    private static final int ID_NOTIFICACAO = 7301;
    private static final String CANAL_NOTIFICACAO = "eco-cobertura-bluetooth";

    private final Handler agendador = new Handler(Looper.getMainLooper());
    private final Runnable amostrar = new Runnable() {
        @Override
        public void run() {
            if (validarLeitura()) {
                ((EcoAplicacao) getApplication()).operacao().amostrarBluetooth(System.currentTimeMillis());
                agendador.postDelayed(this, INTERVALO_AMOSTRA_MS);
            }
        }
    };
    private final Runnable iniciarDescoberta = new Runnable() {
        @Override
        public void run() {
            iniciarDescobertaClassica();
        }
    };

    private BluetoothAdapter adaptador;
    private BluetoothLeScanner leitorBle;
    private boolean receptorRegistrado;
    private boolean leituraIniciada;
    private boolean encerrando;

    private final ScanCallback retornoBle = new ScanCallback() {
        @Override
        public void onScanResult(int callbackType, ScanResult resultado) {
            observar(resultado == null ? null : resultado.getDevice());
        }

        @Override
        public void onBatchScanResults(java.util.List<ScanResult> resultados) {
            if (resultados == null) {
                return;
            }
            for (ScanResult resultado : resultados) {
                observar(resultado == null ? null : resultado.getDevice());
            }
        }

        @Override
        public void onScanFailed(int erro) {
            if (validarLeitura()) {
                encerrarLeitura("Leitura interrompida: BLE falhou (erro " + erro
                        + "). Toque em retomar para tentar novamente.");
            }
        }
    };

    private final BroadcastReceiver receptorClassico = new BroadcastReceiver() {
        @Override
        public void onReceive(Context contexto, Intent intent) {
            if (!validarLeitura()) {
                return;
            }
            String acao = intent.getAction();
            if (BluetoothDevice.ACTION_FOUND.equals(acao)) {
                BluetoothDevice dispositivo;
                if (Build.VERSION.SDK_INT >= 33) {
                    dispositivo = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class);
                } else {
                    dispositivo = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                }
                observar(dispositivo);
            } else if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(acao)) {
                int estado = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR);
                if (estado == BluetoothAdapter.STATE_OFF || estado == BluetoothAdapter.STATE_TURNING_OFF) {
                    encerrarLeitura("Bluetooth desligado no aparelho");
                }
            } else if (!encerrando && BluetoothAdapter.ACTION_DISCOVERY_FINISHED.equals(acao)) {
                agendador.removeCallbacks(iniciarDescoberta);
                agendador.postDelayed(iniciarDescoberta, INTERVALO_DESCOBERTA_MS);
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        criarCanal();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        OperacaoLocal operacao = ((EcoAplicacao) getApplication()).operacao();
        if (encerrando) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (operacao.fonteCobertura() != RelatorioCobertura.Fonte.BLUETOOTH) {
            // Fonte de rede na frente nao e o operador mandando pausar: e a fila que
            // mudou. A vontade gravada continua de pe e volta com o Bluetooth.
            encerrarLeitura("Leitura Bluetooth pausada: fonte Wi-Fi selecionada");
            return START_NOT_STICKY;
        }
        if (!operacao.leituraBluetoothDesejada()) {
            encerrarLeitura("Leitura Bluetooth pausada pelo operador");
            return START_NOT_STICKY;
        }
        if (!temPermissoes()) {
            encerrarLeitura("Bluetooth pausado: permissao de leitura indisponivel");
            return START_NOT_STICKY;
        }
        if (leituraIniciada) {
            return validarLeitura() ? START_STICKY : START_NOT_STICKY;
        }
        try {
            iniciarEmPrimeiroPlano();
            if (!iniciarVarredura(operacao)) {
                encerrarLeitura(operacao.estadoBluetooth());
                return START_NOT_STICKY;
            }
        } catch (IllegalStateException | SecurityException e) {
            encerrarLeitura("Android nao permitiu iniciar. Toque em retomar para tentar novamente.");
            return START_NOT_STICKY;
        }
        leituraIniciada = true;
        operacao.marcarBluetoothAtivo(true);
        agendador.removeCallbacks(amostrar);
        agendador.post(amostrar);
        return START_STICKY;
    }

    private boolean temPermissoes() {
        if (Build.VERSION.SDK_INT >= 31) {
            return checkSelfPermission(android.Manifest.permission.BLUETOOTH_SCAN)
                            == android.content.pm.PackageManager.PERMISSION_GRANTED
                    && checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)
                            == android.content.pm.PackageManager.PERMISSION_GRANTED
                    && checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
                            == android.content.pm.PackageManager.PERMISSION_GRANTED;
        }
        return checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    private void iniciarEmPrimeiroPlano() {
        Notification.Builder construtor = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CANAL_NOTIFICACAO)
                : new Notification.Builder(this);
        Notification notificacao = construtor
                .setSmallIcon(android.R.drawable.ic_menu_search)
                .setContentTitle("CaraCore Eco: leitura Bluetooth")
                .setContentText("Observacao aproximada; enderecos nao sao gravados")
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(ID_NOTIFICACAO, notificacao,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        } else {
            startForeground(ID_NOTIFICACAO, notificacao);
        }
    }

    private boolean iniciarVarredura(OperacaoLocal operacao) {
        BluetoothManager gerente = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
        adaptador = gerente == null ? null : gerente.getAdapter();
        if (adaptador == null) {
            operacao.informarEstadoBluetooth("Bluetooth nao disponivel neste aparelho");
            return false;
        }
        try {
            if (!adaptador.isEnabled()) {
                operacao.informarEstadoBluetooth("Bluetooth desligado no aparelho");
                return false;
            }
            registrarReceptor();
            leitorBle = adaptador.getBluetoothLeScanner();
            if (leitorBle != null) {
                ScanSettings configuracao = new ScanSettings.Builder()
                        .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                        .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
                        .setMatchMode(ScanSettings.MATCH_MODE_AGGRESSIVE)
                        .setNumOfMatches(ScanSettings.MATCH_NUM_MAX_ADVERTISEMENT)
                        .build();
                leitorBle.startScan(null, configuracao, retornoBle);
            }
            boolean classica = adaptador.isDiscovering() || adaptador.startDiscovery();
            if (leitorBle == null && !classica) {
                operacao.informarEstadoBluetooth("Android nao iniciou a descoberta Bluetooth. Toque em retomar.");
                return false;
            }
            agendador.postDelayed(iniciarDescoberta, INTERVALO_DESCOBERTA_MS);
            informarEstadoDaVarredura(classica);
            return true;
        } catch (SecurityException e) {
            operacao.informarEstadoBluetooth("Bluetooth pausado: permissao de leitura indisponivel");
            return false;
        }
    }

    private void registrarReceptor() {
        IntentFilter filtro = new IntentFilter(BluetoothDevice.ACTION_FOUND);
        filtro.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);
        filtro.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        if (Build.VERSION.SDK_INT >= 33) {
            // Os broadcasts protegidos do Bluetooth podem vir de um UID diferente do sistema.
            registerReceiver(receptorClassico, filtro, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(receptorClassico, filtro);
        }
        receptorRegistrado = true;
    }

    private void iniciarDescobertaClassica() {
        if (!validarLeitura()) {
            return;
        }
        try {
            boolean classica = adaptador.isDiscovering() || adaptador.startDiscovery();
            if (!classica && leitorBle == null) {
                encerrarLeitura("Android nao iniciou a descoberta Bluetooth. Toque em retomar.");
                return;
            }
            informarEstadoDaVarredura(classica);
            agendador.removeCallbacks(iniciarDescoberta);
            agendador.postDelayed(iniciarDescoberta, INTERVALO_DESCOBERTA_MS);
        } catch (SecurityException e) {
            encerrarLeitura("Bluetooth pausado: permissao de leitura indisponivel");
        }
    }

    private void informarEstadoDaVarredura(boolean classica) {
        String estado = leitorBle == null
                ? "Descoberta classica ativa; BLE indisponivel"
                : classica
                        ? "BLE e descoberta classica ativos; estimativas sujeitas a anuncios e enderecos aleatorios"
                        : "Leitura BLE solicitada; descoberta classica indisponivel";
        if (Build.VERSION.SDK_INT >= 29
                && checkSelfPermission(android.Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            estado += "; Android pode limitar leituras em segundo plano";
        }
        informarEstado(estado);
    }

    private boolean validarLeitura() {
        if (encerrando || !leituraIniciada) {
            return false;
        }
        OperacaoLocal operacao = ((EcoAplicacao) getApplication()).operacao();
        if (operacao.fonteCobertura() != RelatorioCobertura.Fonte.BLUETOOTH) {
            encerrarLeitura("Leitura Bluetooth pausada: fonte Wi-Fi selecionada");
            return false;
        }
        if (!operacao.leituraBluetoothDesejada()) {
            encerrarLeitura("Leitura Bluetooth pausada pelo operador");
            return false;
        }
        if (!temPermissoes()) {
            encerrarLeitura("Bluetooth pausado: permissao de leitura indisponivel");
            return false;
        }
        try {
            if (adaptador == null || !adaptador.isEnabled()) {
                encerrarLeitura("Bluetooth desligado no aparelho");
                return false;
            }
        } catch (SecurityException e) {
            encerrarLeitura("Bluetooth pausado: permissao de leitura indisponivel");
            return false;
        }
        return true;
    }

    private void encerrarLeitura(String motivo) {
        if (encerrando) {
            return;
        }
        encerrando = true;
        leituraIniciada = false;
        agendador.removeCallbacks(amostrar);
        agendador.removeCallbacks(iniciarDescoberta);
        ((EcoAplicacao) getApplication()).operacao().marcarBluetoothAtivo(false);
        informarEstado(motivo);
        stopSelf();
    }

    private void observar(BluetoothDevice dispositivo) {
        if (dispositivo == null || !validarLeitura()) {
            return;
        }
        try {
            String endereco = dispositivo.getAddress();
            if (endereco != null && endereco.length() > 0) {
                ((EcoAplicacao) getApplication()).operacao()
                        .observarBluetooth(endereco, System.currentTimeMillis());
            }
        } catch (SecurityException e) {
            encerrarLeitura("Bluetooth pausado: permissao de leitura indisponivel");
        }
    }

    private void informarEstado(String estado) {
        ((EcoAplicacao) getApplication()).operacao().informarEstadoBluetooth(estado);
    }

    private void criarCanal() {
        if (Build.VERSION.SDK_INT < 26) {
            return;
        }
        NotificationChannel canal = new NotificationChannel(CANAL_NOTIFICACAO,
                "Observacao de cobertura Bluetooth", NotificationManager.IMPORTANCE_LOW);
        canal.setDescription("Indica quando a leitura local de Bluetooth esta ativa");
        NotificationManager gerente = getSystemService(NotificationManager.class);
        if (gerente != null) {
            gerente.createNotificationChannel(canal);
        }
    }

    @Override
    public void onDestroy() {
        agendador.removeCallbacks(amostrar);
        agendador.removeCallbacks(iniciarDescoberta);
        OperacaoLocal operacao = ((EcoAplicacao) getApplication()).operacao();
        if (!encerrando && operacao.bluetoothAtivo()) {
            informarEstado("Leitura interrompida pelo Android. Toque em retomar.");
        }
        encerrando = true;
        leituraIniciada = false;
        operacao.interromperObservacaoBluetooth();
        operacao.marcarBluetoothAtivo(false);
        if (leitorBle != null) {
            try {
                leitorBle.stopScan(retornoBle);
            } catch (IllegalStateException | SecurityException e) {
                // Radio desligado ou permissao retirada nao devem ocultar o motivo da parada.
            }
        }
        if (adaptador != null) {
            try {
                if (adaptador.isDiscovering()) {
                    adaptador.cancelDiscovery();
                }
            } catch (SecurityException e) {
                // A limpeza preserva o diagnostico que orienta a retomada.
            }
        }
        if (receptorRegistrado) {
            unregisterReceiver(receptorClassico);
            receptorRegistrado = false;
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
