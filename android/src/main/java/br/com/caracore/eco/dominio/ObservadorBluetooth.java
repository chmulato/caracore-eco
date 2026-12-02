package br.com.caracore.eco.dominio;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Converte sinais vistos pelo aparelho em amostras agregadas. O identificador
 * bruto nao e mantido; somente seu hash temporario identifica uma sessao aberta.
 */
public final class ObservadorBluetooth {

    public static final long JANELA_SEM_SINAL_MS = 90_000L;

    public static final class Amostra {
        public final long instante;
        public final int dispositivosPresentes;
        public final int novasPassagens;
        public final List<SessaoCobertura> sessoesEncerradas;

        private Amostra(long instante, int dispositivosPresentes, int novasPassagens,
                List<SessaoCobertura> sessoesEncerradas) {
            this.instante = instante;
            this.dispositivosPresentes = dispositivosPresentes;
            this.novasPassagens = novasPassagens;
            this.sessoesEncerradas = Collections.unmodifiableList(sessoesEncerradas);
        }
    }

    public static final class PresencaPersistida {
        public final String chave;
        public final String idSessao;
        public final long entrada;
        public final long ultimoSinal;

        public PresencaPersistida(String chave, String idSessao, long entrada, long ultimoSinal) {
            if (chave == null || chave.trim().isEmpty() || idSessao == null
                    || idSessao.trim().isEmpty() || entrada < 0 || ultimoSinal < entrada) {
                throw new IllegalArgumentException("estado de presenca invalido");
            }
            this.chave = chave;
            this.idSessao = idSessao;
            this.entrada = entrada;
            this.ultimoSinal = ultimoSinal;
        }
    }

    private static final class Presenca {
        final long entrada;
        final String idSessao;
        long ultimoSinal;

        Presenca(long instante) {
            this(instante, UUID.randomUUID().toString());
        }

        Presenca(long instante, String idSessao) {
            entrada = instante;
            ultimoSinal = instante;
            this.idSessao = idSessao;
        }
    }

    private final long janelaSemSinalMs;
    private final Map<String, Presenca> presencas = new HashMap<String, Presenca>();
    private final List<SessaoCobertura> encerradas = new ArrayList<SessaoCobertura>();
    private int novasPassagens;

    public ObservadorBluetooth() {
        this(JANELA_SEM_SINAL_MS);
    }

    public ObservadorBluetooth(long janelaSemSinalMs) {
        if (janelaSemSinalMs <= 0) {
            throw new IllegalArgumentException("janela de silencio deve ser positiva");
        }
        this.janelaSemSinalMs = janelaSemSinalMs;
    }

    public synchronized boolean observar(String identificadorEfemero, long instante) {
        if (identificadorEfemero == null || identificadorEfemero.trim().length() == 0 || instante < 0) {
            throw new IllegalArgumentException("identificador efemero obrigatorio");
        }
        expirar(instante);
        String chave = hashIdentificador(identificadorEfemero.trim());
        Presenca presenca = presencas.get(chave);
        if (presenca == null) {
            novasPassagens++;
            presencas.put(chave, new Presenca(instante));
            return true;
        } else if (instante >= presenca.ultimoSinal) {
            presenca.ultimoSinal = instante;
        }
        return false;
    }

    public synchronized Amostra amostrar(long instante) {
        expirar(instante);
        Amostra amostra = new Amostra(instante, presencas.size(), novasPassagens,
                new ArrayList<SessaoCobertura>(encerradas));
        novasPassagens = 0;
        return amostra;
    }

    public synchronized void confirmarEncerradas(int quantidade) {
        if (quantidade < 0 || quantidade > encerradas.size()) {
            throw new IllegalArgumentException("quantidade de sessoes invalida");
        }
        encerradas.subList(0, quantidade).clear();
    }

    public synchronized List<SessaoCobertura> sessoesParaRelatorio(long instante) {
        if (instante < 0) {
            throw new IllegalArgumentException("instante invalido");
        }
        List<SessaoCobertura> sessoes = new ArrayList<SessaoCobertura>(encerradas);
        for (Map.Entry<String, Presenca> entry : presencas.entrySet()) {
            Presenca presenca = entry.getValue();
            boolean ativa = instante < presenca.ultimoSinal
                    || instante - presenca.ultimoSinal < janelaSemSinalMs;
            sessoes.add(new SessaoCobertura(presenca.entrada, presenca.ultimoSinal,
                    true, ativa, presenca.idSessao, entry.getKey()));
        }
        return sessoes;
    }

    public synchronized List<PresencaPersistida> exportarPresencas() {
        List<PresencaPersistida> resultado = new ArrayList<PresencaPersistida>();
        for (Map.Entry<String, Presenca> entry : presencas.entrySet()) {
            Presenca presenca = entry.getValue();
            resultado.add(new PresencaPersistida(entry.getKey(), presenca.idSessao,
                    presenca.entrada, presenca.ultimoSinal));
        }
        return Collections.unmodifiableList(resultado);
    }

    public synchronized List<SessaoCobertura> sessoesEncerradasPendentes() {
        return Collections.unmodifiableList(new ArrayList<SessaoCobertura>(encerradas));
    }

    public synchronized void restaurarPresencas(List<PresencaPersistida> restauradas) {
        if (restauradas == null) {
            throw new IllegalArgumentException("presencas restauradas obrigatorias");
        }
        if (!presencas.isEmpty()) {
            throw new IllegalStateException("observador ja possui presencas");
        }
        for (PresencaPersistida restaurada : restauradas) {
            if (presencas.containsKey(restaurada.chave)) {
                throw new IllegalArgumentException("chave de presenca duplicada");
            }
            presencas.put(restaurada.chave,
                    new Presenca(restaurada.entrada, restaurada.idSessao));
            presencas.get(restaurada.chave).ultimoSinal = restaurada.ultimoSinal;
        }
    }

    public synchronized void interromper() {
        presencas.clear();
        novasPassagens = 0;
    }

    private void expirar(long instante) {
        Iterator<Map.Entry<String, Presenca>> iterador = presencas.entrySet().iterator();
        while (iterador.hasNext()) {
            Map.Entry<String, Presenca> entry = iterador.next();
            Presenca presenca = entry.getValue();
            if (instante >= presenca.ultimoSinal && instante - presenca.ultimoSinal >= janelaSemSinalMs) {
                encerradas.add(new SessaoCobertura(presenca.entrada, presenca.ultimoSinal,
                        true, false, presenca.idSessao, entry.getKey()));
                iterador.remove();
            }
        }

    }

    private static String hashIdentificador(String identificador) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(identificador.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hexadecimal = new StringBuilder(digest.length * 2);
            for (byte valor : digest) {
                hexadecimal.append(String.format(java.util.Locale.ROOT, "%02x", valor & 0xff));
            }
            return hexadecimal.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponivel", e);
        }
    }
}
