package br.com.caracore.eco.dominio;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Converte sinais vistos pelo aparelho em amostras agregadas, sem reter
 * identificadores depois da sessao do processo.
 */
public final class ObservadorBluetooth {

    public static final long JANELA_SEM_SINAL_MS = 90_000L;

    public static final class Amostra {
        public final long instante;
        public final int dispositivosPresentes;
        public final int novasPassagens;

        private Amostra(long instante, int dispositivosPresentes, int novasPassagens) {
            this.instante = instante;
            this.dispositivosPresentes = dispositivosPresentes;
            this.novasPassagens = novasPassagens;
        }
    }

    private final Map<String, Long> ultimoSinalPorDispositivo = new HashMap<String, Long>();
    private int novasPassagens;

    public synchronized void observar(String identificadorEfemero, long instante) {
        if (identificadorEfemero == null || identificadorEfemero.trim().length() == 0) {
            throw new IllegalArgumentException("identificador efemero obrigatorio");
        }
        expirar(instante);
        String chave = identificadorEfemero.trim();
        if (!ultimoSinalPorDispositivo.containsKey(chave)) {
            novasPassagens++;
        }
        ultimoSinalPorDispositivo.put(chave, Long.valueOf(instante));
    }

    public synchronized Amostra amostrar(long instante) {
        expirar(instante);
        Amostra amostra = new Amostra(instante, ultimoSinalPorDispositivo.size(), novasPassagens);
        novasPassagens = 0;
        return amostra;
    }

    private void expirar(long instante) {
        Iterator<Map.Entry<String, Long>> iterador = ultimoSinalPorDispositivo.entrySet().iterator();
        while (iterador.hasNext()) {
            Map.Entry<String, Long> entrada = iterador.next();
            long ultimoSinal = entrada.getValue().longValue();
            if (instante >= ultimoSinal && instante - ultimoSinal > JANELA_SEM_SINAL_MS) {
                iterador.remove();
            }
        }
    }
}
