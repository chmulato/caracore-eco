// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Maquina de histerese de uma serie (tag dentro de zona). E o unico lugar do
 * projeto que decide "chegou" e "saiu".
 *
 * Quatro relogios, cada um com um trabalho:
 *
 * 1. janela de voto (janelaVotoMs): so entram na contagem as amostras dos
 *    ultimos 20 s. Amostra velha nao vota.
 * 2. janela de confirmacao de entrada: exige N amostras DENTRO e que a corrida
 *    ja dure um tempo minimo, para um cliente passando pelo recinto nao abrir
 *    sessao.
 * 3. janela de confirmacao de saida: exige M amostras FORA e ausencia de sinal
 *    forte por um tempo. E o degrau de histerese que impede a saida falsa por
 *    oscilacao momentanea.
 * 4. janela de deriva e janela de perda: a primeira fecha uma sessao que so
 *    mostra sinal fraco ha muito tempo; a segunda marca que paramos de ver, sem
 *    afirmar saida.
 *
 * Dois relogios diferentes de proposito:
 * - o relogio FISICO (instanteCaptura) governa as janelas de voto, porque
 *   descreve o que aconteceu no recinto;
 * - o relogio de OBSERVACAO (instanteRecebimento) governa a perda de sinal,
 *   porque descreve ate quando nos estivemos cegos. Varredura em lote no
 *   Android entrega amostras com atraso, e medir silencio pelo relogio errado
 *   fabricaria perdas que nao existiram.
 */
public final class RastreadorPresenca {

    private static final class Amostra {
        final long instanteCaptura;
        final ClasseSinal classe;
        final String leitor;

        Amostra(long instanteCaptura, ClasseSinal classe, String leitor) {
            this.instanteCaptura = instanteCaptura;
            this.classe = classe;
            this.leitor = leitor;
        }
    }

    private static final int SEM_INSTANTE = -1;

    private final ZonaConfig zona;
    private final String codigoTag;
    private final String chaveSerie;

    private final List<Amostra> janela = new ArrayList<Amostra>();

    private EstadoPresenca estado = EstadoPresenca.AUSENTE;
    private long ultimoForteEm = SEM_INSTANTE;
    private long ultimoObservadoEm = SEM_INSTANTE;
    private long inicioCorridaDentroEm = SEM_INSTANTE;
    private long inicioCorridaForaEm = SEM_INSTANTE;
    private int votosForaCorrida;

    /** A ultima medida de sinal desta serie, ou {@code null} enquanto nenhuma chegou. */
    private Integer rssiUltimo;
    private long cursorCaptura = Long.MIN_VALUE;
    private boolean perdaEmitida;

    private int contadorLeiturasForaDeOrdem;
    private int contadorEntradas;
    private int contadorSaidas;
    private int contadorPerdas;
    private int contadorRecuperacoes;

    public RastreadorPresenca(String codigoTag, ZonaConfig zona) {
        this.codigoTag = codigoTag;
        this.zona = zona;
        this.chaveSerie = codigoTag + '@' + zona.codigo();
    }

    // ------------------------------------------------------------------ entrada de dados

    /**
     * Alimenta uma amostra de radio. Leitura MANUAL nao passa por aqui: ela é
     * uma decisao do operador, tem metodo proprio.
     */
    public List<Transicao> registrar(Leitura leitura) {
        if (leitura.tecnologia() == Tecnologia.MANUAL) {
            throw new IllegalArgumentException("leitura manual usa marcarEntradaManual/marcarSaidaManual: "
                    + leitura);
        }
        long t = leitura.instanteCaptura();
        if (t < cursorCaptura) {
            contadorLeiturasForaDeOrdem++;
            return Collections.emptyList();
        }
        cursorCaptura = t;

        ClasseSinal classe = zona.classificar(leitura.rssi());
        janela.add(new Amostra(t, classe, leitura.codigoLeitor()));
        podar(t);

        rssiUltimo = leitura.rssi();
        ultimoObservadoEm = leitura.instanteRecebimento();
        perdaEmitida = false;

        switch (estado) {
            case AUSENTE:
            case CANDIDATO_ENTRADA:
                return enquantoAusente(classe, t, leitura);
            case PRESENTE:
            case CANDIDATO_SAIDA:
                return enquantoPresente(classe, t, leitura);
            case PERDIDO:
                return enquantoPerdido(classe, t, leitura);
            default:
                return Collections.emptyList();
        }
    }

    /**
     * Chamado pelo motor no tique do relogio, mesmo quando nenhuma amostra
     * chegou. E o que permite afirmar perda de sinal e saida por deriva: o
     * silencio nao gera leitura, entao precisa de um relogio que batida.
     */
    public List<Transicao> inspecionarTempo(long agora) {
        List<Transicao> saidas = new ArrayList<Transicao>();
        if (estado.contaComoPresente()) {
            Transicao deriva = avaliaDeriva(agora);
            if (deriva != null) {
                saidas.add(deriva);
            } else if (!perdaEmitida && ultimoObservadoEm != SEM_INSTANTE
                    && agora - ultimoObservadoEm >= zona.janelaPerdaMs()) {
                estado = EstadoPresenca.PERDIDO;
                perdaEmitida = true;
                contadorPerdas++;
                saidas.add(nova(TipoTransicao.PERDA, ultimoObservadoEm, agora, Confianca.ESTREITA,
                        "sem amostra ha " + (agora - ultimoObservadoEm) + " ms"));
            } else if (estado == EstadoPresenca.PERDIDO) {
                Transicao inferido = avaliaFechamentoInferido(agora);
                if (inferido != null) {
                    saidas.add(inferido);
                }
            }
        }
        if (estado == EstadoPresenca.AUSENTE || estado == EstadoPresenca.CANDIDATO_ENTRADA) {
            // So podar: nao ha estado que dependa do tempo do outro lado.
            podar(agora);
        }
        return saidas;
    }

    /**
     * Congela as janelas temporais da presenca pelo periodo operacional parado.
     * A evidenca ja coletada conserva a idade que tinha ao entrar em sono.
     */
    public void deslocarRelogioPausado(long pausaMs) {
        if (pausaMs <= 0L) {
            return;
        }
        for (int i = 0; i < janela.size(); i++) {
            Amostra amostra = janela.get(i);
            janela.set(i, new Amostra(deslocar(amostra.instanteCaptura, pausaMs), amostra.classe, amostra.leitor));
        }
        ultimoForteEm = deslocar(ultimoForteEm, pausaMs);
        ultimoObservadoEm = deslocar(ultimoObservadoEm, pausaMs);
        inicioCorridaDentroEm = deslocar(inicioCorridaDentroEm, pausaMs);
        inicioCorridaForaEm = deslocar(inicioCorridaForaEm, pausaMs);
        if (cursorCaptura != Long.MIN_VALUE) {
            cursorCaptura = deslocar(cursorCaptura, pausaMs);
        }
    }

    // ------------------------------------------------------------------ decisao manual

    /** O operador viu a pessoa chegar. Vale mais que qualquer radio. */
    public Transicao marcarEntradaManual(long agora) {
        if (estado.contaComoPresente()) {
            return new Transicao(chaveSerie, TipoTransicao.NENHUMA, agora, agora, Confianca.MANUAL,
                    "ja estava registrado como presente", 0, 0, rssiUltimo, Tecnologia.MANUAL);
        }
        limparaJanelaDeVoto();
        estado = EstadoPresenca.PRESENTE;
        ultimoForteEm = agora;
        ultimoObservadoEm = agora;
        inicioCorridaDentroEm = SEM_INSTANTE;
        inicioCorridaForaEm = SEM_INSTANTE;
        votosForaCorrida = 0;
        perdaEmitida = false;
        cursorCaptura = Math.max(cursorCaptura, agora);
        contadorEntradas++;
        return new Transicao(chaveSerie, TipoTransicao.ENTRADA, agora, agora, Confianca.MANUAL,
                "operador marcou entrada", 0, 0, rssiUltimo, Tecnologia.MANUAL);
    }

    /** O operador viu a pessoa sair. Fecha o relogio de residencia naquele toque. */
    public Transicao marcarSaidaManual(long agora) {
        return marcarSaidaManual(agora, false);
    }

    /** O motor ja confirmou uma sessao aberta, mesmo sem presenca reafirmada pelo radio. */
    Transicao marcarSaidaManualComSessaoAberta(long agora) {
        return marcarSaidaManual(agora, true);
    }

    private Transicao marcarSaidaManual(long agora, boolean sessaoAberta) {
        if (!sessaoAberta && !estado.contaComoPresente()) {
            return new Transicao(chaveSerie, TipoTransicao.NENHUMA, agora, agora, Confianca.MANUAL,
                    "ja estava registrado como ausente", 0, 0, rssiUltimo, Tecnologia.MANUAL);
        }
        Transicao t = new Transicao(chaveSerie, TipoTransicao.SAIDA, agora, agora, Confianca.MANUAL,
                "operador marcou saida", votosDentroNaJanela(), 0, rssiUltimo, Tecnologia.MANUAL);
        limparaJanelaDeVoto();
        estado = EstadoPresenca.AUSENTE;
        ultimoForteEm = SEM_INSTANTE;
        inicioCorridaDentroEm = SEM_INSTANTE;
        inicioCorridaForaEm = SEM_INSTANTE;
        votosForaCorrida = 0;
        perdaEmitida = false;
        ultimoObservadoEm = agora;
        cursorCaptura = Math.max(cursorCaptura, agora);
        contadorSaidas++;
        return t;
    }

    // ------------------------------------------------------------------ ramo ausente

    private List<Transicao> enquantoAusente(ClasseSinal classe, long t, Leitura leitura) {
        if (classe == ClasseSinal.DENTRO) {
            if (inicioCorridaDentroEm == SEM_INSTANTE) {
                inicioCorridaDentroEm = t;
            }
            alinharInicioCorrida(t);
            int votos = votosDentroNaJanela();
            if (votos >= zona.votosEntrada() && t - inicioCorridaDentroEm >= zona.janelaConfirmacaoEntradaMs()) {
                Transicao entrada = nova(TipoTransicao.ENTRADA, inicioCorridaDentroEm, t,
                        confiancaEntrada(votos), "dentre=" + votos + " em " + (t - inicioCorridaDentroEm)
                                + " ms, rssi=" + rssiDe(leitura.rssi()));
                estado = EstadoPresenca.PRESENTE;
                ultimoForteEm = t;
                inicioCorridaDentroEm = SEM_INSTANTE;
                inicioCorridaForaEm = SEM_INSTANTE;
                votosForaCorrida = 0;
                contadorEntradas++;
                return Collections.singletonList(entrada);
            }
            estado = EstadoPresenca.CANDIDATO_ENTRADA;
            return Collections.emptyList();
        }
        if (classe == ClasseSinal.FORA) {
            // Empurrao de ruido na saida: a corrida de entrada comeca do zero.
            inicioCorridaDentroEm = SEM_INSTANTE;
            estado = EstadoPresenca.AUSENTE;
        }
        return Collections.emptyList();
    }

    // ------------------------------------------------------------------ ramo presente

    private List<Transicao> enquantoPresente(ClasseSinal classe, long t, Leitura leitura) {
        if (classe == ClasseSinal.DENTRO) {
            if (estado == EstadoPresenca.CANDIDATO_SAIDA) {
                // Estava de saida, voltou: histerese funcionando, nada a registrar.
                estado = EstadoPresenca.PRESENTE;
            }
            inicioCorridaForaEm = SEM_INSTANTE;
            votosForaCorrida = 0;
            ultimoForteEm = t;
            return Collections.emptyList();
        }
        if (classe == ClasseSinal.FORA) {
            if (inicioCorridaForaEm == SEM_INSTANTE) {
                inicioCorridaForaEm = t;
            }
            votosForaCorrida++;
            estado = EstadoPresenca.CANDIDATO_SAIDA;
            boolean votosSuficientes = votosForaCorrida >= zona.votosSaida();
            long semForteHa = ultimoForteEm == SEM_INSTANTE ? t : t - ultimoForteEm;
            boolean tempoSuficiente = semForteHa >= zona.janelaConfirmacaoSaidaMs();
            if (votosSuficientes && tempoSuficiente) {
                Transicao saida = nova(TipoTransicao.SAIDA, ultimoForteEm, t,
                        confiancaSaida(semForteHa), "fora=" + votosForaCorrida + " sem forte ha "
                                + semForteHa + " ms, rssi=" + rssiDe(leitura.rssi()));
                fecharComoAusente();
                return Collections.singletonList(saida);
            }
            return Collections.emptyList();
        }
        // FAIXA ou RUIDO: banda de histerese. Mantem o estado e mantem a corrida
        // de fora contada, mas nao aumenta. E o que faz uma queda momentanea de
        // sinal nao virar saida.
        if (estado == EstadoPresenca.PRESENTE && inicioCorridaForaEm != SEM_INSTANTE) {
            estado = EstadoPresenca.CANDIDATO_SAIDA;
        }
        return Collections.emptyList();
    }

    // ------------------------------------------------------------------ ramo perdido

    private List<Transicao> enquantoPerdido(ClasseSinal classe, long t, Leitura leitura) {
        if (classe == ClasseSinal.DENTRO || classe == ClasseSinal.FAIXA) {
            Transicao recuperacao = nova(TipoTransicao.RECUPERACAO, t, t, Confianca.ESTREITA,
                    "sinal voltou depois de " + (t - ultimoObservadoEm) + " ms de silencio");
            estado = EstadoPresenca.PRESENTE;
            perdaEmitida = false;
            if (classe == ClasseSinal.DENTRO) {
                ultimoForteEm = t;
            }
            inicioCorridaForaEm = SEM_INSTANTE;
            votosForaCorrida = 0;
            contadorRecuperacoes++;
            return Collections.singletonList(recuperacao);
        }
        if (classe == ClasseSinal.FORA) {
            votosForaCorrida++;
            long semForteHa = ultimoForteEm == SEM_INSTANTE ? t : t - ultimoForteEm;
            if (votosForaCorrida >= zona.votosSaida() && semForteHa >= zona.janelaConfirmacaoSaidaMs()) {
                Transicao saida = nova(TipoTransicao.SAIDA, ultimoObservadoEm, t, Confianca.BAIXA,
                        "tag sumiu e voltou longe: saida entre a ultima amostra e agora");
                fecharComoAusente();
                return Collections.singletonList(saida);
            }
        }
        return Collections.emptyList();
    }

    // ------------------------------------------------------------------ avaliadores de tempo

    private Transicao avaliaDeriva(long agora) {
        if (ultimoForteEm == SEM_INSTANTE) {
            return null;
        }
        long semForteHa = agora - ultimoForteEm;
        if (semForteHa < zona.janelaDerivaMs()) {
            return null;
        }
        if (contarCorroboraAusenciaDesde(ultimoForteEm) < zona.votosSaida()) {
            return null;
        }
        Transicao saida = nova(TipoTransicao.SAIDA, ultimoForteEm, agora, Confianca.BAIXA,
                "deriva: sem sinal forte ha " + semForteHa + " ms, so faixa fraca no caminho");
        fecharComoAusente();
        return saida;
    }

    private Transicao avaliaFechamentoInferido(long agora) {
        if (!zona.fechamentoInferido() || ultimoObservadoEm == SEM_INSTANTE) {
            return null;
        }
        long semVerHa = agora - ultimoObservadoEm;
        if (semVerHa < zona.janelaFechamentoInferidoMs()) {
            return null;
        }
        Transicao saida = nova(TipoTransicao.SAIDA, ultimoObservadoEm, agora, Confianca.INFERIDA,
                "fechamento inferido apos " + semVerHa + " ms sem nenhuma amostra");
        fecharComoAusente();
        return saida;
    }

    private void fecharComoAusente() {
        estado = EstadoPresenca.AUSENTE;
        ultimoForteEm = SEM_INSTANTE;
        inicioCorridaDentroEm = SEM_INSTANTE;
        inicioCorridaForaEm = SEM_INSTANTE;
        votosForaCorrida = 0;
        perdaEmitida = false;
        contadorSaidas++;
        podar(cursorCaptura);
    }

    // ------------------------------------------------------------------ janela de voto

    /**
     * Descarta amostras mais velhas que a janela de voto. O corte é sempre pelo
     * instante de captura: voto velho não elege nada.
     */
    private void podar(long limiteCaptura) {
        long corte = limiteCaptura - zona.janelaVotoMs();
        while (!janela.isEmpty() && janela.get(0).instanteCaptura < corte) {
            janela.remove(0);
        }
    }

    /**
     * Se a primeira amostra DENTRO da corrida saiu da janela de voto, a corrida
     * recomeca de la. Evita confirmar entrada somando voto de dez minutos atras
     * com o de agora.
     */
    private void alinharInicioCorrida(long agora) {
        for (Amostra a : janela) {
            if (a.classe == ClasseSinal.DENTRO) {
                inicioCorridaDentroEm = a.instanteCaptura;
                return;
            }
        }
        inicioCorridaDentroEm = agora;
    }

    public int votosDentroNaJanela() {
        int n = 0;
        for (Amostra a : janela) {
            if (a.classe == ClasseSinal.DENTRO) {
                n++;
            }
        }
        return n;
    }

    private int contarCorroboraAusenciaDesde(long desdeInstanteCaptura) {
        int n = 0;
        for (Amostra a : janela) {
            if (a.instanteCaptura > desdeInstanteCaptura && a.classe.corroboraAusencia()) {
                n++;
            }
        }
        return n;
    }

    private int leitoresDistintosNaJanela() {
        Set<String> leitores = new HashSet<String>();
        for (Amostra a : janela) {
            if (a.classe == ClasseSinal.DENTRO) {
                leitores.add(a.leitor);
            }
        }
        return leitores.size();
    }

    private void limparaJanelaDeVoto() {
        janela.clear();
    }

    private static long deslocar(long instante, long pausaMs) {
        if (instante == SEM_INSTANTE) {
            return instante;
        }
        return instante > Long.MAX_VALUE - pausaMs ? Long.MAX_VALUE : instante + pausaMs;
    }

    // ------------------------------------------------------------------ confianca

    private Confianca confiancaEntrada(int votos) {
        if (leitoresDistintosNaJanela() >= 2 || votos >= zona.votosEntrada() * 2) {
            return Confianca.ALTA;
        }
        int ruido = 0;
        for (Amostra a : janela) {
            if (a.classe == ClasseSinal.RUIDO) {
                ruido++;
            }
        }
        return ruido >= 2 ? Confianca.BAIXA : Confianca.ESTREITA;
    }

    private Confianca confiancaSaida(long semForteHa) {
        if (semForteHa >= zona.janelaConfirmacaoSaidaMs() * 2L) {
            return Confianca.ALTA;
        }
        return Confianca.ESTREITA;
    }

    /**
     * A palavra da casa para o sinal que nao existe: o motivo gravado na transicao e lido por
     * quem audita o arquivo, e a palavra {@code null} la dentro seria lida como dado.
     */
    private static String rssiDe(Integer valor) {
        return valor == null ? "sem sinal" : valor.toString();
    }

    private Transicao nova(TipoTransicao tipo, long fato, long decisao, Confianca confianca, String motivo) {
        return new Transicao(chaveSerie, tipo, fato, decisao, confianca, motivo, votosDentroNaJanela(),
                votosForaCorrida, rssiUltimo, Tecnologia.BLE);
    }

    // ------------------------------------------------------------------ leitura de estado (telas)

    public String chaveSerie() {
        return chaveSerie;
    }

    public String codigoTag() {
        return codigoTag;
    }

    public ZonaConfig zona() {
        return zona;
    }

    public EstadoPresenca estado() {
        return estado;
    }

    public long ultimoForteEm() {
        return ultimoForteEm;
    }

    public long ultimoObservadoEm() {
        return ultimoObservadoEm;
    }

    public Integer rssiUltimo() {
        return rssiUltimo;
    }

    public int votosForaCorrida() {
        return votosForaCorrida;
    }

    public int leiturasForaDeOrdem() {
        return contadorLeiturasForaDeOrdem;
    }

    public int contadorEntradas() {
        return contadorEntradas;
    }

    public int contadorSaidas() {
        return contadorSaidas;
    }

    public int contadorPerdas() {
        return contadorPerdas;
    }

    public int contadorRecuperacoes() {
        return contadorRecuperacoes;
    }

    /** Amostra mais antiga ainda dentro da janela de voto, para a tela de sintonia. */
    public long idadeJanelaVotoMs(long agora) {
        if (janela.isEmpty()) {
            return 0;
        }
        return agora - janela.get(0).instanteCaptura;
    }

    @Override
    public String toString() {
        return chaveSerie + "=" + estado + " rssi=" + rssiDe(rssiUltimo)
                + " dentro=" + votosDentroNaJanela()
                + " fora=" + votosForaCorrida;
    }
}
