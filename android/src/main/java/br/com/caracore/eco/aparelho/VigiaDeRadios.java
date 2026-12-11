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
    private long sondasRecusadas;
    private long registrosRecusados;
    private boolean arquivoReligado;
    private boolean vigiando;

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
     * Comeca a ouvir os dois radios, e tenta de novo o que uma chamada anterior nao conseguiu.
     *
     * A ordem dos degraus importa: primeiro o projector le o arquivo e religa a janela que estava
     * aberta quando o processo morreu, depois a semente diz em que estado os radios estao agora, e
     * so entao o receptor entra. Deixar a semente antes da leitura abriria uma janela nova em cima
     * da que ja tinha comecado ontem, e o trecho que atravessou a noite sairia do relatorio em
     * pedacos.
     *
     * Os tres degraus falham sozinhos, e cada um que falha deixa os outros acontecerem: sem
     * {@code BLUETOOTH_CONNECT} o adaptador recusa a pergunta, sem registro o aparelho fica mudo
     * ate a proxima chamada, e sem arquivo a sessao nao atravessa a morte do processo. Subir a
     * excecao do primeiro deles custava o ultimo -- que e o que faz a vigia existir. Por isso o
     * metodo e idempotente: quem chega depois de conceder a permissao pode chamar de novo e so o
     * que faltou e refeito.
     */
    public void vigiar() {
        religarArquivo();
        semearEstadoAtual();
        registrarReceptor();
    }

    /**
     * A vigia esta de fato ouvindo? {@code false} e o caso do aparelho sem permissao concedida e
     * o do registro recusado: ali o relatorio so tem o que a semente viu, e dizer "o Bluetooth nao
     * desligou neste periodo" seria afirmar sobre um tempo que ninguem observou.
     */
    public boolean vigiando() {
        return vigiando;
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

    /**
     * Perguntas de estado que o sistema nao respondeu, seja por permissao faltando (no Android
     * 12+, ler o adaptador sem {@code BLUETOOTH_CONNECT} estoura aqui) seja por radio ausente.
     * Contadas porque a ausencia de resposta nao e "desligado": quem le o relatorio precisa
     * poder dizer que houve um tempo em que a vigia nao sabe nada.
     */
    public long sondasRecusadas() {
        return sondasRecusadas;
    }

    /** Tentativas de registro do receptor que o sistema recusou. Cada uma delas e um periodo mudo. */
    public long registrosRecusados() {
        return registrosRecusados;
    }

    private void religarArquivo() {
        if (projetor == null || arquivoReligado) {
            return;
        }
        try {
            projetor.conectar(historico);
            arquivoReligado = true;
        } catch (RuntimeException arquivoRecusado) {
            // Banco ilegivel no instante de abrir nao pode calar a vigia: sem o
            // projector religado, as janelas desta sessao continuam no historico em
            // memoria e o relatorio sai, so nao atravessa a morte do processo.
            falhasDeRegistro++;
        }
    }

    private void semearEstadoAtual() {
        long agora = System.currentTimeMillis();
        Boolean estadoBlue = bluetoothLigado();
        if (estadoBlue != null) {
            registrar(EstadoDosRadios.Radio.BLUETOOTH, estadoBlue.booleanValue(), agora);
        }
        Boolean estadoRede = redeLigada();
        if (estadoRede != null) {
            registrar(EstadoDosRadios.Radio.WIFI, estadoRede.booleanValue(), agora);
        }
    }

    private void registrarReceptor() {
        if (vigiando) {
            return;
        }
        IntentFilter filtro = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        filtro.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
        final BroadcastReceiver novoReceptor = new BroadcastReceiver() {
            @Override
            public void onReceive(Context contexto, Intent intent) {
                anotar(intent.getAction());
            }
        };
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                // EXPORTED e o que a casa ja usa no receptor do scanner (ServicoLeituraBluetooth
                // :252) pela mesma razao: estes broadcasts sao protegidos e saem do UID do
                // sistema, nao do UID do app, entao um registro NOT_EXPORTED no Android 13+ do
                // moto g(50) deixa de entregar o aviso -- a janela simplesmente nao aparece.
                // Ficar exposto abriria a porta para estado inventado por outro aplicativo, e
                // isso se neutraliza la embaixo: o aviso so toca a campainha, o valor gravado
                // e o que o adaptador responde quando a campainha toca.
                contexto.registerReceiver(novoReceptor, filtro, Context.RECEIVER_EXPORTED);
            } else {
                contexto.registerReceiver(novoReceptor, filtro);
            }
            receptor = novoReceptor;
            vigiando = true;
        } catch (RuntimeException registroRecusado) {
            // Contexto sem fila de broadcast, ou registro negado pela plataforma: a vigia
            // continua com a semente que ja tem e tenta de novo na proxima chamada. Guardar o
            // receptor antes da hora faria um `unregisterReceiver` futuro estourar por algo
            // que nunca foi registrado.
            registrosRecusados++;
        }
    }

    /**
     * O extremo que o adaptador mostra, ou {@code null} para "ele nao respondeu".
     *
     * {@code null} cobre os tres casos que a vigia nao pode confundir com desligado: a pergunta
     * que o sistema recusa por permissao, o aparelho sem Bluetooth e o aviso que chegou no meio do
     * caminho ({@code STATE_TURNING_ON}/{@code STATE_TURNING_OFF}). Responder {@code false} em
     * qualquer um deles abriria no arquivo um desligamento que alguem nunca viu.
     */
    private Boolean bluetoothLigado() {
        try {
            BluetoothAdapter bluetooth = bluetooth();
            if (bluetooth == null) {
                return null;
            }
            int estado = bluetooth.getState();
            if (estado == BluetoothAdapter.STATE_ON) {
                return Boolean.TRUE;
            }
            return estado == BluetoothAdapter.STATE_OFF ? Boolean.FALSE : null;
        } catch (RuntimeException consultaRecusada) {
            sondasRecusadas++;
            return null;
        }
    }

    /** O mesmo tres-valores da leitura do Bluetooth para a rede: sem resposta, nao ha janela. */
    private Boolean redeLigada() {
        try {
            WifiManager wifi = wifi();
            return wifi == null ? null : Boolean.valueOf(wifi.isWifiEnabled());
        } catch (RuntimeException consultaRecusada) {
            sondasRecusadas++;
            return null;
        }
    }

    /**
     * Anota o extremo que o adaptador mostra agora, nao o extra do aviso. Um
     * {@code ACTION_STATE_CHANGED} fora de ordem, repetido ou enviado por outro
     * aplicativo no maximo faz uma passada de leitura no adaptador; o que entra no
     * historico passa pelos dois unicos valores que ele aceita como transicao.
     *
     * Nada aqui sobe para a fila do sistema: um lanca-fogo dentro de
     * {@code onReceive} derruba o processo inteiro no toque do lojista em ligar o radio.
     */
    private void anotar(String acao) {
        long agora = System.currentTimeMillis();
        if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(acao)) {
            Boolean estadoBlue = bluetoothLigado();
            if (estadoBlue != null) {
                registrar(EstadoDosRadios.Radio.BLUETOOTH, estadoBlue.booleanValue(), agora);
            }
            return;
        }
        if (WifiManager.WIFI_STATE_CHANGED_ACTION.equals(acao)) {
            Boolean estadoRede = redeLigada();
            if (estadoRede != null) {
                registrar(EstadoDosRadios.Radio.WIFI, estadoRede.booleanValue(), agora);
            }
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
