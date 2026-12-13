// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Estado global de pausa operacional. O sono para relogios de presenca e de
 * alertas temporais, mas nao altera a duracao civil das sessoes.
 */
public final class ModoOperacao {

    private static final String VERSAO = "1";
    private static final String ACORDADO = "A";
    private static final String DORMINDO = "D";

    private static final class PausaSessao {
        long acumuladaMs;
        long acumuladaNoUltimoSinalMs;

        PausaSessao(long acumuladaMs, long acumuladaNoUltimoSinalMs) {
            this.acumuladaMs = acumuladaMs;
            this.acumuladaNoUltimoSinalMs = acumuladaNoUltimoSinalMs;
        }
    }

    private final Map<String, PausaSessao> pausasPorSessao = new LinkedHashMap<String, PausaSessao>();
    private boolean dormindo;
    private long dormindoDesde = -1L;

    public static ModoOperacao restaurar(String estadoSerializado) {
        ModoOperacao modo = new ModoOperacao();
        if (estadoSerializado == null || estadoSerializado.length() == 0) {
            return modo;
        }

        String[] cabecalho = estadoSerializado.split("\\|", 4);
        if (cabecalho.length != 4 || !VERSAO.equals(cabecalho[0])) {
            throw new IllegalArgumentException("estado de operacao persistido invalido");
        }
        long inicio = parseLong(cabecalho[2], "inicio do sono");
        if (DORMINDO.equals(cabecalho[1])) {
            if (inicio < 0L) {
                throw new IllegalArgumentException("inicio do sono persistido invalido");
            }
            modo.dormindo = true;
            modo.dormindoDesde = inicio;
        } else if (!ACORDADO.equals(cabecalho[1]) || inicio != -1L) {
            throw new IllegalArgumentException("estado de operacao persistido desconhecido");
        }

        int cursor = 0;
        String registros = cabecalho[3];
        while (cursor < registros.length()) {
            int separadorTamanho = registros.indexOf(':', cursor);
            if (separadorTamanho < 0) {
                throw new IllegalArgumentException("registro de pausa persistido incompleto");
            }
            int tamanhoId = inteiro(registros.substring(cursor, separadorTamanho), "tamanho do id");
            int inicioId = separadorTamanho + 1;
            if (tamanhoId <= 0 || tamanhoId > registros.length() - inicioId) {
                throw new IllegalArgumentException("id de sessao persistido invalido");
            }
            int fimId = inicioId + tamanhoId;
            if (fimId >= registros.length() || registros.charAt(fimId) != ':') {
                throw new IllegalArgumentException("id de sessao persistido invalido");
            }
            String id = registros.substring(inicioId, fimId);
            int separadorTotal = registros.indexOf(':', fimId + 1);
            int fimRegistro = registros.indexOf(';', separadorTotal + 1);
            if (separadorTotal < 0 || fimRegistro < 0) {
                throw new IllegalArgumentException("registro de pausa persistido incompleto");
            }
            long acumulada = parseLong(registros.substring(fimId + 1, separadorTotal), "pausa acumulada");
            long noUltimoSinal = parseLong(registros.substring(separadorTotal + 1, fimRegistro),
                    "pausa no ultimo sinal");
            if (acumulada < 0L || noUltimoSinal < 0L || noUltimoSinal > acumulada
                    || modo.pausasPorSessao.containsKey(id)) {
                throw new IllegalArgumentException("valores de pausa persistidos invalidos");
            }
            modo.pausasPorSessao.put(id, new PausaSessao(acumulada, noUltimoSinal));
            cursor = fimRegistro + 1;
        }
        return modo;
    }

    public boolean dormir(long agora, Iterable<Sessao> sessoesAbertas) {
        if (dormindo) {
            return false;
        }
        if (agora < 0L) {
            throw new IllegalArgumentException("instante do sono invalido");
        }
        for (Sessao sessao : sessoesAbertas) {
            obterPausaDaSessao(sessao.idLocal());
        }
        dormindo = true;
        dormindoDesde = agora;
        return true;
    }

    public boolean acordar(long agora, Iterable<Sessao> sessoesAbertas) {
        if (!dormindo) {
            return false;
        }
        long duracao = duracaoSono(agora);
        for (Sessao sessao : sessoesAbertas) {
            PausaSessao pausa = obterPausaDaSessao(sessao.idLocal());
            pausa.acumuladaMs = somar(pausa.acumuladaMs, duracao);
        }
        dormindo = false;
        dormindoDesde = -1L;
        return true;
    }

    public boolean estaDormindo() {
        return dormindo;
    }

    public long duracaoSono(long agora) {
        return dormindo ? Math.max(0L, agora - dormindoDesde) : 0L;
    }

    public long pausaAlertasDaSessao(String idSessao, long agora) {
        PausaSessao pausa = pausasPorSessao.get(idSessao);
        long acumulada = pausa == null ? 0L : pausa.acumuladaMs;
        if (dormindo && agora > dormindoDesde) {
            acumulada = somar(acumulada, agora - dormindoDesde);
        }
        return acumulada;
    }

    public long pausaDesdeUltimoSinal(String idSessao, long agora) {
        PausaSessao pausa = pausasPorSessao.get(idSessao);
        long total = pausaAlertasDaSessao(idSessao, agora);
        long desdeSinal = pausa == null ? 0L : pausa.acumuladaNoUltimoSinalMs;
        return Math.max(0L, total - desdeSinal);
    }

    public void sinalVisto(String idSessao, long agora) {
        PausaSessao pausa = obterPausaDaSessao(idSessao);
        pausa.acumuladaNoUltimoSinalMs = pausaAlertasDaSessao(idSessao, agora);
    }

    public boolean removerSessao(String idSessao) {
        return pausasPorSessao.remove(idSessao) != null;
    }

    public void reterSessoes(Set<String> idsValidos) {
        pausasPorSessao.keySet().retainAll(idsValidos);
    }

    public Map<String, Long> pausasAlertas(long agora, Iterable<Sessao> sessoes) {
        Map<String, Long> pausas = new LinkedHashMap<String, Long>();
        for (Sessao sessao : sessoes) {
            pausas.put(sessao.idLocal(), Long.valueOf(pausaAlertasDaSessao(sessao.idLocal(), agora)));
        }
        return Collections.unmodifiableMap(pausas);
    }

    public Map<String, Long> pausasDesdeUltimoSinal(long agora, Iterable<Sessao> sessoes) {
        Map<String, Long> pausas = new LinkedHashMap<String, Long>();
        for (Sessao sessao : sessoes) {
            pausas.put(sessao.idLocal(), Long.valueOf(pausaDesdeUltimoSinal(sessao.idLocal(), agora)));
        }
        return Collections.unmodifiableMap(pausas);
    }

    public String serializar() {
        StringBuilder estado = new StringBuilder();
        estado.append(VERSAO).append('|').append(dormindo ? DORMINDO : ACORDADO).append('|')
                .append(dormindo ? dormindoDesde : -1L).append('|');
        for (Map.Entry<String, PausaSessao> entrada : pausasPorSessao.entrySet()) {
            String id = entrada.getKey();
            PausaSessao pausa = entrada.getValue();
            estado.append(id.length()).append(':').append(id).append(':').append(pausa.acumuladaMs).append(':')
                    .append(pausa.acumuladaNoUltimoSinalMs).append(';');
        }
        return estado.toString();
    }

    void registrarSessao(String idSessao) {
        obterPausaDaSessao(idSessao);
    }

    private PausaSessao obterPausaDaSessao(String idSessao) {
        PausaSessao pausa = pausasPorSessao.get(idSessao);
        if (pausa == null) {
            pausa = new PausaSessao(0L, 0L);
            pausasPorSessao.put(idSessao, pausa);
        }
        return pausa;
    }

    private static int inteiro(String valor, String campo) {
        try {
            return Integer.parseInt(valor);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(campo + " persistido invalido", e);
        }
    }

    private static long parseLong(String valor, String campo) {
        try {
            return Long.parseLong(valor);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(campo + " persistido invalido", e);
        }
    }

    private static long somar(long primeiro, long segundo) {
        if (segundo > 0L && primeiro > Long.MAX_VALUE - segundo) {
            return Long.MAX_VALUE;
        }
        return primeiro + segundo;
    }
}
