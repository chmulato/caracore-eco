// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Avaliador de alertas. Roda no tique do motor, nunca na leitura de radio, para
 * que o disparo dependa do relogio de residencia e nao da cadencia do beacon.
 *
 * Duas regras de educacao que precisam ficar escritas:
 * - cada alvo so dispara uma vez por nivel. A unidade avisa em 80 %, apita em
 *   100 % e grita em 130 %, e nao faz barulho a cada 5 s dentro do mesmo nivel;
 * - alerta resolvido (unidade liberada, voltou o sinal, o operador invalidou)
 *   morre na listagem e fica no banco como prova do que aconteceu.
 */
public final class AvaliadorAlerta {

    /** Resultado de uma passada: o que nasceu, o que morreu. */
    public static final class Resultado {
        public final List<Alerta> disparados;
        public final List<Alerta> resolvidos;

        Resultado(List<Alerta> disparados, List<Alerta> resolvidos) {
            this.disparados = Collections.unmodifiableList(disparados);
            this.resolvidos = Collections.unmodifiableList(resolvidos);
        }

        public boolean precisaDeAtencao() {
            return !disparados.isEmpty();
        }

        public List<Alerta> comSom() {
            List<Alerta> comSom = new ArrayList<Alerta>();
            for (Alerta a : disparados) {
                if (a.tocaSom()) {
                    comSom.add(a);
                }
            }
            return comSom;
        }
    }

    private final List<RegraAlerta> regras;
    private final AgendaPeriodos agenda;
    private final long limiteForaDeTurnoMs;

    private final Map<String, NivelAlerta> maiorNivelPorAlvo = new LinkedHashMap<String, NivelAlerta>();
    private final Map<String, Long> ultimoDisparoPorRegra = new LinkedHashMap<String, Long>();
    private final Map<String, Alerta> abertos = new LinkedHashMap<String, Alerta>();
    private final List<Alerta> historia = new ArrayList<Alerta>();

    public AvaliadorAlerta(List<RegraAlerta> regras, AgendaPeriodos agenda, long limiteForaDeTurnoMs) {
        this.regras = new ArrayList<RegraAlerta>(regras);
        this.agenda = agenda;
        this.limiteForaDeTurnoMs = limiteForaDeTurnoMs;
    }

    public static AvaliadorAlerta padrao() {
        return new AvaliadorAlerta(RegraAlerta.padrao(), AgendaPeriodos.padraoRestaurante(), 30 * 60_000L);
    }

    /**
     * Devolve para a memoria do avaliador o alerta que ja estava aberto no
     * arquivo. Duas coisas dependem desta chamada, e nenhuma das duas aparece
     * se ela nao for feita:
     *
     * - a loja nao ve o mesmo aviso duas vezes. Sem a lista, a primeira passada
     *   depois do reinicio trataria como novo um alerta que ja esta gravado; no
     *   banco isso nao duplica (ProjetorBanco procura a linha aberta antes de
     *   inserir), mas na tela e na conta de `abertos()` duplica;
     * - o aviso de uma visita que morreu com o processo morre junto. Uma passada
     *   com o inventario reconstituido nao ve o alvo daquele alerta, e
     *   `fecharAlertasOrfaos` encerra a linha em vez de deixa-la aberta para
     *   sempre num app que so liga de manha.
     *
     * Nao mexe em `historia()`: historia e o que este processo disparou, e o que
     * voltou do arquivo nao foi disparado por ele.
     */
    public void restaurar(List<Alerta> jaAbertos) {
        if (jaAbertos == null) {
            return;
        }
        for (int i = 0; i < jaAbertos.size(); i++) {
            Alerta a = jaAbertos.get(i);
            if (a == null || !a.estaAberto()) {
                continue;
            }
            abertos.put(alertaChave(a), a);
            maiorNivelPorAlvo.put(a.identificadorAlvo(), a.nivel());
            ultimoDisparoPorRegra.put(a.codigoRegra() + '|' + a.identificadorAlvo(),
                    Long.valueOf(a.disparadoEm()));
        }
    }

    /**
     * Percorre o inventario e devolve o que mudou. `tetoZonaMs` e o limite de
     * reserva quando o relogio esta fora de qualquer turno cadastrado.
     */
    public Resultado avaliar(Inventario inventario, long agora, Map<String, Long> tetoPorZonaMs) {
        return avaliar(inventario, agora, tetoPorZonaMs, Collections.<String, Long>emptyMap(),
                Collections.<String, Long>emptyMap());
    }

    /**
     * Avalia limiares com o tempo de sono removido somente dos relogios
     * temporais. Ocupacao e contagem instantanea e continua sendo avaliada.
     */
    public Resultado avaliar(Inventario inventario, long agora, Map<String, Long> tetoPorZonaMs,
            Map<String, Long> pausaPorSessaoMs, Map<String, Long> pausaDesdeSinalMs) {
        List<Alerta> disparados = new ArrayList<Alerta>();
        List<String> alvosVistos = new ArrayList<String>();

        for (RegraAlerta regra : regras) {
            if (!regra.ativo()) {
                continue;
            }
            if (RegraAlerta.ALVO_SESSAO.equals(regra.alvo())) {
                disparados.addAll(avaliarSessoes(regra, inventario, agora, tetoPorZonaMs, alvosVistos,
                        pausaPorSessaoMs));
            } else if (RegraAlerta.ALVO_OCUPACAO.equals(regra.alvo())) {
                disparados.addAll(avaliarOcupacao(regra, inventario, agora, alvosVistos));
            } else if (RegraAlerta.ALVO_DETECTACAO.equals(regra.alvo())) {
                disparados.addAll(avaliarDeteccao(regra, inventario, agora, alvosVistos, pausaDesdeSinalMs));
            }
        }

        List<Alerta> resolvidos = fecharAlertasOrfaos(alvosVistos, agora);
        return new Resultado(disparados, resolvidos);
    }

    // ------------------------------------------------------------------ por sessao

    private List<Alerta> avaliarSessoes(RegraAlerta regra, Inventario inventario, long agora,
            Map<String, Long> tetoPorZonaMs, List<String> alvosVistos, Map<String, Long> pausaPorSessaoMs) {
        List<Alerta> novos = new ArrayList<Alerta>();
        for (Sessao s : inventario.abertas()) {
            if (!regra.seAplicaA(s.codigoZona())) {
                continue;
            }
            long limite = limiteVigente(s, agora, tetoPorZonaMs);
            if (limite <= 0L) {
                continue;
            }
            long duracaoAtiva = s.duracaoAlertaMs(agora, valorDe(pausaPorSessaoMs, s.idLocal()));
            double fracao = (double) duracaoAtiva / (double) limite;
            NivelAlerta nivelCalculado = NivelAlerta.de(fracao);
            String alvo = "sessao:" + s.idLocal();
            alvosVistos.add(chaveDisparo(alvo));
            if (deveDisparar(regra, alvo, nivelCalculado, agora)) {
                novos.add(registrar(regra, alvo, rotuloDaSessao(s), limite, duracaoAtiva, agora,
                        Alerta.UNIDADE_TEMPO));
            }
        }
        return novos;
    }

    private long limiteVigente(Sessao s, long agora, Map<String, Long> tetoPorZonaMs) {
        PeriodoOperacao periodo = agenda.vigenteEm(agora, s.codigoZona());
        if (periodo != null) {
            return periodo.limiteResidenciaMs();
        }
        Long teto = tetoPorZonaMs == null ? null : tetoPorZonaMs.get(s.codigoZona());
        return teto != null ? Math.min(teto, limiteForaDeTurnoMs) : limiteForaDeTurnoMs;
    }

    // ------------------------------------------------------------------ por ocupacao

    private List<Alerta> avaliarOcupacao(RegraAlerta regra, Inventario inventario, long agora,
            List<String> alvosVistos) {
        List<Alerta> novos = new ArrayList<Alerta>();
        if (inventario.presentes() < regra.minimoVisitasParaOcupacao()) {
            return novos;
        }
        PeriodoOperacao periodo = agenda.vigenteEm(agora, inventario.codigoZona());
        int capacidade = periodo != null && periodo.capacidadeDeLugares() > 0 ? periodo.capacidadeDeLugares() : 0;
        if (capacidade <= 0) {
            return novos;
        }
        String alvo = "ocupacao:" + inventario.codigoZona();
        alvosVistos.add(chaveDisparo(alvo));
        NivelAlerta nivel = NivelAlerta.de(inventario.ocupacaoFracao(capacidade));
        if (deveDisparar(regra, alvo, nivel, agora)) {
            novos.add(registrar(regra, alvo, "Area " + inventario.codigoZona(), capacidade,
                    inventario.presentes(), agora, Alerta.UNIDADE_LUGARES));
        }
        return novos;
    }

    // ------------------------------------------------------------------ por deteccao

    private List<Alerta> avaliarDeteccao(RegraAlerta regra, Inventario inventario, long agora,
            List<String> alvosVistos, Map<String, Long> pausaDesdeSinalMs) {
        List<Alerta> novos = new ArrayList<Alerta>();
        for (Sessao s : inventario.abertas()) {
            if (s.estado() != EstadoSessao.AGUARDANDO_CONFIRMACAO || !regra.seAplicaA(s.codigoZona())) {
                continue;
            }
            long semSinalHa = Math.max(0L, agora - s.ultimoAvistamentoEm()
                    - valorDe(pausaDesdeSinalMs, s.idLocal()));
            String alvo = "revisao:" + s.idLocal();
            alvosVistos.add(chaveDisparo(alvo));
            if (semSinalHa >= regra.limiteOverrideMs() && deveDisparar(regra, alvo, NivelAlerta.REVISAO, agora)) {
                novos.add(registrar(regra, alvo, rotuloDaSessao(s), regra.limiteOverrideMs(), semSinalHa, agora,
                        Alerta.UNIDADE_TEMPO));
            }
        }
        return novos;
    }

    // ------------------------------------------------------------------ memoria de disparo

    /**
     * Dispara quando o nivel medido alcanga o nivel da regra, e uma unica vez
     * por nivel por alvo, respeitando o silencio minimo da regra.
     */
    private boolean deveDisparar(RegraAlerta regra, String alvo, NivelAlerta nivelMedido, long agora) {
        if (nivelMedido == NivelAlerta.OK) {
            return false;
        }
        NivelAlerta efetivo = regra.nivel();
        if (nivelMedido.ordenacao() < efetivo.ordenacao()) {
            return false;
        }
        String chave = chaveDisparo(alvo);
        NivelAlerta ultimo = maiorNivelPorAlvo.get(chave);
        if (ultimo != null && ultimo.ordenacao() >= efetivo.ordenacao()) {
            return false;
        }
        Long anterior = ultimoDisparoPorRegra.get(regra.codigo() + '|' + chave);
        if (anterior != null && agora - anterior < regra.silencioAposDisparoMs()) {
            return false;
        }
        maiorNivelPorAlvo.put(chave, efetivo);
        ultimoDisparoPorRegra.put(regra.codigo() + '|' + chave, agora);
        return true;
    }

    private Alerta registrar(RegraAlerta regra, String alvo, String rotuloAlvo, long limiteMs, long observadoMs,
            long agora, String unidade) {
        Alerta alerta = new Alerta(regra.codigo(), regra.rotulo(), regra.nivel(), alvo, rotuloAlvo, limiteMs,
                observadoMs, agora, regra.som(), regra.vibracao(), unidade);
        String chave = alertaChave(alerta);
        abertos.put(chave, alerta);
        historia.add(alerta);
        return alerta;
    }

    private List<Alerta> fecharAlertasOrfaos(List<String> alvosVistos, long agora) {
        List<Alerta> resolvidos = new ArrayList<Alerta>();
        List<String> paraFechar = new ArrayList<String>();
        for (Map.Entry<String, Alerta> e : abertos.entrySet()) {
            if (!alvosVistos.contains(e.getValue().identificadorAlvo())) {
                paraFechar.add(e.getKey());
            }
        }
        for (String chave : paraFechar) {
            Alerta a = abertos.remove(chave);
            a.resolver(agora);
            resolvidos.add(a);
            maiorNivelPorAlvo.remove(a.identificadorAlvo());
            ultimoDisparoPorRegra.remove(a.codigoRegra() + '|' + a.identificadorAlvo());
        }
        return resolvidos;
    }

    /** O operador deu o "ok" na tela: o alarme cala, o registro fica. */
    public boolean reconhecer(String identificadorAlvo, long agora, String quem) {
        boolean algum = false;
        for (Map.Entry<String, Alerta> e : abertos.entrySet()) {
            if (e.getValue().identificadorAlvo().equals(identificadorAlvo) && !e.getValue().foiReconhecido()) {
                e.getValue().reconhecer(agora, quem);
                algum = true;
            }
        }
        return algum;
    }

    public List<Alerta> abertos() {
        return Collections.unmodifiableList(new ArrayList<Alerta>(abertos.values()));
    }

    public List<Alerta> historia() {
        return Collections.unmodifiableList(historia);
    }

    private static String chaveDisparo(String alvo) {
        return alvo;
    }

    private static String alertaChave(Alerta a) {
        return a.codigoRegra() + '|' + a.identificadorAlvo();
    }

    private static String rotuloDaSessao(Sessao s) {
        String codigo = s.codigoObjeto() != null ? s.codigoObjeto() : s.codigoTag();
        return s.unidade().rotulo() + " " + codigo;
    }

    private static long valorDe(Map<String, Long> valores, String idSessao) {
        Long valor = valores == null ? null : valores.get(idSessao);
        return valor == null ? 0L : Math.max(0L, valor.longValue());
    }
}
