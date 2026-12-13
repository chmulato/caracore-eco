// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Converte a varredura de estacoes de uma fonte autorizada de rede em amostras
 * agregadas e em sessoes de cobertura. A deduplicacao e por janela de silencio:
 * a estacao que reaparece dentro da janela emenda a mesma visita, a que fica fora
 * dela encerra a visita com a saida no ultimo sinal visto.
 *
 * A janela e a mesma do Bluetooth para que a permanencia estimada das duas fontes
 * seja comparavel na mesma medida. Nenhum endereco de estacao e mantido: so o
 * pseudonimo com o nome da fonte identifica a presenca aberta.
 *
 * Esta classe nao cria Leitura de Tecnologia.WIFI, entao a regra do motor de
 * residencia (leitura Wi-Fi nunca abre sessao sozinha) continua intacta: aqui a
 * sessao nasce da varredura, que e evidencia agregada do equipamento de rede.
 */
public final class ObservadorRedeWifi {

    public static final long JANELA_SEM_SINAL_MS = 90_000L;

    private static final String FONTE = RelatorioCobertura.Fonte.WIFI.name();

    /** Amostra do instante varrido junto com as sessoes que ela encerrou. */
    public static final class Amostra {
        public final RelatorioCobertura.AmostraWifi amostra;
        public final List<SessaoCobertura> sessoesEncerradas;

        private Amostra(RelatorioCobertura.AmostraWifi amostra, List<SessaoCobertura> encerradas) {
            this.amostra = amostra;
            this.sessoesEncerradas = Collections.unmodifiableList(encerradas);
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

    public ObservadorRedeWifi() {
        this(JANELA_SEM_SINAL_MS);
    }

    public ObservadorRedeWifi(long janelaSemSinalMs) {
        if (janelaSemSinalMs <= 0) {
            throw new IllegalArgumentException("janela de silencio deve ser positiva");
        }
        this.janelaSemSinalMs = janelaSemSinalMs;
    }

    /**
     * A janela que esta instancia usa para encerrar uma presencia. Quem le o relatorio
     * precisa dela para nao estimar permanencia com um teto que este observador nao
     * prometeu: o orcamento de intervalo e a propria janela, fonte por fonte.
     */
    public long janelaSemSinalMs() {
        return janelaSemSinalMs;
    }

    /**
     * Registra uma estacao da varredura. Devolve true quando ela abre passagem nova.
     * Identificador vazio ou instante negativo sao recusa: sem identidade nao ha
     * sessao a abrir, e a janela de silencio nao pode ser calculada contra o nada.
     */
    public synchronized boolean observar(String estacao, long instante) {
        if (estacao == null || estacao.trim().isEmpty() || instante < 0) {
            throw new IllegalArgumentException("estacao e instante sao obrigatorios na varredura");
        }
        expirar(instante);
        String chave = ChaveDeSessao.pseudonimo(FONTE, estacao.trim());
        Presenca presenca = presencas.get(chave);
        if (presenca == null) {
            novasPassagens++;
            presencas.put(chave, new Presenca(instante));
            return true;
        }
        if (instante >= presenca.ultimoSinal) {
            presenca.ultimoSinal = instante;
        }
        return false;
    }

    /**
     * Varredura completa da fonte. Entradas vazias sao ignoradas, porque a lista vem
     * de um equipamento externo e uma linha sem identidade nao pode abrir sessao.
     */
    public synchronized Amostra varrer(List<String> estacoes, long instante) {
        if (estacoes != null) {
            for (String estacao : estacoes) {
                if (estacao != null && !estacao.trim().isEmpty()) {
                    observar(estacao, instante);
                }
            }
        }
        return amostrar(instante);
    }

    public synchronized Amostra amostrar(long instante) {
        expirar(instante);
        RelatorioCobertura.AmostraWifi amostra = new RelatorioCobertura.AmostraWifi(
                instante, presencas.size(), novasPassagens);
        Amostra resultado = new Amostra(amostra, new ArrayList<SessaoCobertura>(encerradas));
        novasPassagens = 0;
        return resultado;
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
        for (Map.Entry<String, Presenca> entrada : presencas.entrySet()) {
            Presenca presenca = entrada.getValue();
            boolean ativa = instante < presenca.ultimoSinal
                    || instante - presenca.ultimoSinal < janelaSemSinalMs;
            sessoes.add(new SessaoCobertura(presenca.entrada, presenca.ultimoSinal,
                    true, ativa, presenca.idSessao, entrada.getKey()));
        }
        return sessoes;
    }

    public synchronized List<ObservadorBluetooth.PresencaPersistida> exportarPresencas() {
        List<ObservadorBluetooth.PresencaPersistida> resultado =
                new ArrayList<ObservadorBluetooth.PresencaPersistida>();
        for (Map.Entry<String, Presenca> entrada : presencas.entrySet()) {
            Presenca presenca = entrada.getValue();
            resultado.add(new ObservadorBluetooth.PresencaPersistida(entrada.getKey(),
                    presenca.idSessao, presenca.entrada, presenca.ultimoSinal));
        }
        return Collections.unmodifiableList(resultado);
    }

    public synchronized List<SessaoCobertura> sessoesEncerradasPendentes() {
        return Collections.unmodifiableList(new ArrayList<SessaoCobertura>(encerradas));
    }

    public synchronized void restaurarPresencas(List<ObservadorBluetooth.PresencaPersistida> restauradas) {
        if (restauradas == null) {
            throw new IllegalArgumentException("presencas restauradas obrigatorias");
        }
        if (!presencas.isEmpty()) {
            throw new IllegalStateException("observador ja possui presencas");
        }
        for (ObservadorBluetooth.PresencaPersistida restaurada : restauradas) {
            if (presencas.containsKey(restaurada.chave)) {
                throw new IllegalArgumentException("chave de presenca duplicada");
            }
            presencas.put(restaurada.chave, new Presenca(restaurada.entrada, restaurada.idSessao));
            presencas.get(restaurada.chave).ultimoSinal = restaurada.ultimoSinal;
        }
    }

    /** Encerra a contagem da fonte sem gravar saida: o que estava aberto segue aberto no banco. */
    public synchronized void interromper() {
        presencas.clear();
        novasPassagens = 0;
    }

    private void expirar(long instante) {
        Iterator<Map.Entry<String, Presenca>> iterador = presencas.entrySet().iterator();
        while (iterador.hasNext()) {
            Map.Entry<String, Presenca> entrada = iterador.next();
            Presenca presenca = entrada.getValue();
            if (instante >= presenca.ultimoSinal && instante - presenca.ultimoSinal >= janelaSemSinalMs) {
                encerradas.add(new SessaoCobertura(presenca.entrada, presenca.ultimoSinal,
                        true, false, presenca.idSessao, entrada.getKey()));
                iterador.remove();
            }
        }
    }
}
