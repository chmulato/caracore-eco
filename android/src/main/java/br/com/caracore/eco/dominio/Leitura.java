package br.com.caracore.eco.dominio;

/**
 * Uma amostra de sinal, ja normalizada, vinda de qualquer fonte (BLE, Wi-Fi ou
 * toque do operador).
 *
 * Imutavel. Guarda o instante em que o sinal foi efetivamente captado
 * (instanteCaptura) separado do instante em que o app ficou sabendo
 * (instanteRecebimento), porque varredura em lote do Android entrega amostras
 * velhas e isso precisa aparecer na decisao.
 */
public final class Leitura {

    private final String codigoTag;
    private final String codigoZona;
    private final int rssi;
    private final long instanteCaptura;
    private final long instanteRecebimento;
    private final String codigoLeitor;
    private final Tecnologia tecnologia;

    public Leitura(String codigoTag, String codigoZona, int rssi, long instanteCaptura,
            long instanteRecebimento, String codigoLeitor, Tecnologia tecnologia) {
        this.codigoTag = exige(codigoTag, "codigoTag");
        this.codigoZona = exige(codigoZona, "codigoZona");
        this.codigoLeitor = exige(codigoLeitor, "codigoLeitor");
        this.tecnologia = tecnologia == null ? Tecnologia.BLE : tecnologia;
        if (rssi > 0 || rssi < -120) {
            throw new IllegalArgumentException("rssi fora do intervalo fisico plausivel: " + rssi);
        }
        if (instanteCaptura > instanteRecebimento) {
            throw new IllegalArgumentException("captura depois do recebimento: " + instanteCaptura
                    + " > " + instanteRecebimento);
        }
        this.rssi = rssi;
        this.instanteCaptura = instanteCaptura;
        this.instanteRecebimento = instanteRecebimento;
    }

    /** Leitura BLE comum, capturada e recebida no mesmo instante. */
    public static Leitura ble(String tag, String zona, int rssi, long instante, String leitor) {
        return new Leitura(tag, zona, rssi, instante, instante, leitor, Tecnologia.BLE);
    }

    /** Leitura manual: sem RSSI, sem janela; vale pelo que o operador viu. */
    public static Leitura manual(String tag, String zona, long instante) {
        return new Leitura(tag, zona, -50, instante, instante, "operador", Tecnologia.MANUAL);
    }

    private static String exige(String valor, String nome) {
        if (valor == null || valor.trim().isEmpty()) {
            throw new IllegalArgumentException(nome + " vazio");
        }
        return valor.trim();
    }

    public String codigoTag() {
        return codigoTag;
    }

    public String codigoZona() {
        return codigoZona;
    }

    public int rssi() {
        return rssi;
    }

    public long instanteCaptura() {
        return instanteCaptura;
    }

    public long instanteRecebimento() {
        return instanteRecebimento;
    }

    public String codigoLeitor() {
        return codigoLeitor;
    }

    public Tecnologia tecnologia() {
        return tecnologia;
    }

    /** Chave da serie que a maquina acompanha: uma tag dentro de uma zona. */
    public String chaveSerie() {
        return codigoTag + '@' + codigoZona;
    }

    /** O quanto o canal de leitura atrasou a amostra (lote, fila, background). */
    public long atrasoEntregaMs() {
        return instanteRecebimento - instanteCaptura;
    }

    @Override
    public String toString() {
        return codigoTag + '@' + codigoZona + " rssi=" + rssi + " t=" + instanteCaptura
                + " leitor=" + codigoLeitor + " via=" + tecnologia;
    }
}
