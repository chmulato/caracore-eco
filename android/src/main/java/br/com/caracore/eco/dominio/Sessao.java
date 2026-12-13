// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Uma permanencia: da entrada confirmada na area ate a saida confirmada.
 *
 * Corresponde ao "cliente" do TCC, mas o sujeito registado e um objeto fisso
 * (mesa, comanda, cartao). Os campos de confiança e o total de tempo cego
 * existem para uma razao: o numero que sai na tela precisa dizer do quanto dele
 * foi observado e do quanto foi chutado.
 */
public final class Sessao {

    private static final long SEM_INSTANTE = -1L;

    private final String idLocal;
    private final String codigoTag;
    private final String codigoZona;
    private final UnidadeSessao unidade;
    private final String codigoObjeto;

    private final long entradaEm;
    private final Confianca confiancaEntrada;
    private final String motivoEntrada;

    private long saidaEm = SEM_INSTANTE;
    private Confianca confiancaSaida;
    private String motivoSaida;

    private EstadoSessao estado;
    private Long idPersistida;

    private final List<SegmentoResidencia> segmentos = new ArrayList<SegmentoResidencia>();
    private long ultimoAvistamentoEm;
    private long tempoCegoMs;
    private long tempoEmendaCegoMs;
    private long inicioCegoEm = SEM_INSTANTE;
    private int contadorEmendas;
    private String observacao;

    public Sessao(String idLocal, String codigoTag, String codigoZona, UnidadeSessao unidade, String codigoObjeto,
            long entradaEm, Confianca confiancaEntrada, String motivoEntrada) {
        this.idLocal = idLocal;
        this.codigoTag = codigoTag;
        this.codigoZona = codigoZona;
        this.unidade = unidade;
        this.codigoObjeto = codigoObjeto;
        this.entradaEm = entradaEm;
        this.confiancaEntrada = confiancaEntrada;
        this.motivoEntrada = motivoEntrada;
        this.estado = EstadoSessao.EM_CURSO;
        this.ultimoAvistamentoEm = entradaEm;
    }

    // ------------------------------------------------------------------ ciclo de vida

    public void fechar(long saidaInstante, Confianca confianca, String motivo) {
        long saidaEfetiva = saidaInstante;
        if (saidaInstante < entradaEm) {
            // Relogio virou para tras (ajuste de fuso, Deep Doze, reboot com
            // data errada). Nao se estoura excecao no meio de um turno por
            // isso: o fechamento e ancorado na entrada e a anomalia fica
            // escrita para o operador ver na tela de alertas.
            saidaEfetiva = entradaEm;
            observacao = "inversao de relogio corrigida: saida " + saidaInstante + " antes da entrada "
                    + entradaEm;
        }
        this.saidaEm = saidaEfetiva;
        this.confiancaSaida = confianca;
        this.motivoSaida = motivo;
        this.estado = EstadoSessao.FECHADA;
        fecharSegmentoAtualEm(saidaEfetiva);
        encerrarCegoEm(saidaEfetiva);
    }

    public void reabrirParaEmenda(long agora) {
        if (estado != EstadoSessao.FECHADA) {
            throw new IllegalStateException("so emenda sessao fechada, estava " + estado);
        }
        long saidaRetractada = this.saidaEm;
        this.saidaEm = SEM_INSTANTE;
        this.confiancaSaida = null;
        this.motivoSaida = "emendada: a tag voltou antes de fechar a janela de reentrada";
        this.estado = EstadoSessao.EM_CURSO;
        this.contadorEmendas++;
        contarBuracoDeEmenda(saidaRetractada, agora);
    }

    /**
     * Regua do buraco de emenda, escrita uma vez so para que o caminho ao vivo e o
     * replay do arquivo cheguem ao mesmo numero. Reabrir a visita nao faz existir o
     * tempo entre a saida retractada e a reafirmacao: nenhum sinal afirmou presenca
     * na area nesse trecho, entao ele e cego. Fica marcado a parte porque a maquina
     * mudou de ideia ali, e e isso que a tela de sintonia precisa poder dizer.
     * Procedencia continua sendo `contadorEmendas`; esta conta nao cria nem apaga
     * termo de zona -- termo novo comeca no reavistamento.
     */
    public void contarBuracoDeEmenda(long saidaRetractada, long reafirmacao) {
        if (saidaRetractada < 0L || reafirmacao <= saidaRetractada) {
            return;
        }
        tempoCegoMs += reafirmacao - saidaRetractada;
        tempoEmendaCegoMs += reafirmacao - saidaRetractada;
    }

    /**
     * A sessao nunca chegou a fechar, mas o detector afirmou uma entrada nova
     * dela. Contabilidade apenas: cada reafirmacao e uma janela de saida que
     * precisou de revisao na tela de sintonia.
     */
    public void contarEmendaDeReafirmacao() {
        contadorEmendas++;
    }

    public void suspenderPorPerdaDeSinal(long agora) {
        if (!estado.estaAberta()) {
            return;
        }
        estado = EstadoSessao.AGUARDANDO_CONFIRMACAO;
        if (inicioCegoEm == SEM_INSTANTE) {
            inicioCegoEm = agora;
        }
    }

    public void retomar(long agora) {
        if (estado != EstadoSessao.AGUARDANDO_CONFIRMACAO) {
            return;
        }
        estado = EstadoSessao.EM_CURSO;
        encerrarCegoEm(agora);
    }

    /**
     * A saida que o proprio radio registrou tambem encerra a espera cega: foi
     * assim ao vivo, onde `fechar()` fecha o buraco antes de a emenda reabrir a
     * conta. Aqui so se move a conta do cego -- estado, saida e confianca
     * continuam sendo de `fechar()`. Sem este passo, a recomposicao de uma visita
     * emendada cobra como buraco de sinal o tempo que a maquina ja passou como
     * ausencia, e a coluna gravada nunca bate com o replay.
     */
    public void encerrarCegoNaSaidaRegistrada(long instante) {
        if (estado.estaAberta()) {
            encerrarCegoEm(instante);
        }
    }

    /**
     * O operador declarou que nao houve visita. O fim e ancorado no ultimo
     * avistamento para fechar a contabilidade, mas nao representa uma transicao
     * de saida e nao deve ser anunciada ao ouvidor.
     */
    public void invalidar(String motivo) {
        estado = EstadoSessao.INVALIDA;
        observacao = motivo;
        if (saidaEm == SEM_INSTANTE) {
            saidaEm = ultimoAvistamentoEm;
            confiancaSaida = Confianca.INFERIDA;
            motivoSaida = "invalidada: " + motivo;
        }
        fecharSegmentoAtualEm(saidaEm);
        encerrarCegoEm(ultimoAvistamentoEm);
    }

        // ------------------------------------------------------------------ segmentos (equacao 4.5)

    /** Abre um trecho de zona, fechando o anterior. Zonas de tipo PONTO. */
    public void mudarParaZona(String codigoZonaPonto, String rotulo, long agora) {
        SegmentoResidencia aberto = segmentoAberto();
        if (aberto != null && aberto.codigoZona().equals(codigoZonaPonto)) {
            return;
        }
        if (aberto != null) {
            fecharSegmentoAtualEm(agora);
        }
        segmentos.add(new SegmentoResidencia(codigoZonaPonto, rotulo, Math.max(agora, entradaEm)));
    }

    public SegmentoResidencia segmentoAberto() {
        for (SegmentoResidencia s : segmentos) {
            if (s.estaAberto()) {
                return s;
            }
        }
        return null;
    }

    /**
     * Fecho do trecho atual sem fechar a sessao: a unidade saiu de um ponto e seguiu
     * no recinto. Chamar com a sessao ja fechada nao faz nada.
     */
    public void fecharSegmentoAtualEm(long instante) {
        SegmentoResidencia aberto = segmentoAberto();
        if (aberto != null) {
            // A evidencia de saida de um ponto pode nascer mais velha que a
            // evidencia de entrada do proprio ponto (janelas independentes).
            // Ancorar no inicio do segmento evita estourar no meio do turno.
            aberto.fecharEm(Math.max(instante, aberto.inicioEm()));
        }
    }

    public List<SegmentoResidencia> segmentos() {
        return Collections.unmodifiableList(segmentos);
    }

    /**
     * Soma dos segmentos vs. T_res total. Divergir e sinal de que faltou zona
     * no caminho, nao de erro de conta: a area inteira sem pontos intermediarios
     * da um unico segmento igual ao total.
     */
    public long somaSegmentosMs(long agora) {
        long total = 0L;
        for (SegmentoResidencia s : segmentos) {
            total += s.duracaoMs(agora);
        }
        return total;
    }

    // ------------------------------------------------------------------ contabilidade

    private void encerrarCegoEm(long agora) {
        if (inicioCegoEm != SEM_INSTANTE && agora > inicioCegoEm) {
            tempoCegoMs += agora - inicioCegoEm;
        }
        inicioCegoEm = SEM_INSTANTE;
    }

    public long duracaoMs(long agora) {
        long fim = saidaEm == SEM_INSTANTE ? agora : saidaEm;
        return Math.max(0L, fim - entradaEm);
    }

    /**
     * Tempo ativo para limiares operacionais. A duracao da visita continua
     * sendo tempo civil e nunca usa esta subtracao.
     */
    public long duracaoAlertaMs(long agora, long pausaAlertasMs) {
        return Math.max(0L, duracaoMs(agora) - Math.max(0L, pausaAlertasMs));
    }

    /**
     * Tempo efetivamente observado. E o que o gestor deve comparar com a media
     * configurada: uma sessao com 40 % de tempo cego nao e prova de nada.
     */
    public long duracaoObservadaMs(long agora) {
        return Math.max(0L, duracaoMs(agora) - tempoCegoMs);
    }

    public double fracaoCega(long agora) {
        long total = duracaoMs(agora);
        if (total <= 0L) {
            return 0.0;
        }
        return (double) tempoCegoMs / (double) total;
    }

    /** Sessao que nao deve entrar em decisao sem o olhar do operador. */
    public boolean estaSuspeita(long agora) {
        return confiancaSaida == Confianca.INFERIDA || fracaoCega(agora) > 0.30;
    }

    public boolean estaFechada() {
        return saidaEm != SEM_INSTANTE;
    }

    public void avistadoEm(long instanteCaptura) {
        if (instanteCaptura > ultimoAvistamentoEm) {
            ultimoAvistamentoEm = instanteCaptura;
        }
    }

    // ------------------------------------------------------------------ acesso

    public String idLocal() {
        return idLocal;
    }

    public String codigoTag() {
        return codigoTag;
    }

    public String codigoZona() {
        return codigoZona;
    }

    public UnidadeSessao unidade() {
        return unidade;
    }

    public String codigoObjeto() {
        return codigoObjeto;
    }

    public long entradaEm() {
        return entradaEm;
    }

    public long saidaEm() {
        return saidaEm;
    }

    public Confianca confiancaEntrada() {
        return confiancaEntrada;
    }

    public Confianca confiancaSaida() {
        return confiancaSaida;
    }

    public String motivoEntrada() {
        return motivoEntrada;
    }

    public String motivoSaida() {
        return motivoSaida;
    }

    public EstadoSessao estado() {
        return estado;
    }

    public Long idPersistida() {
        return idPersistida;
    }

    public void marcarPersistidaEm(Long id) {
        idPersistida = id;
    }

    public long tempoCegoMs() {
        return tempoCegoMs;
    }

    /** Dos segundos cegos, quantos vieram de uma saida que a emenda retractou. */
    public long tempoEmendaCegoMs() {
        return tempoEmendaCegoMs;
    }

    public int contadorEmendas() {
        return contadorEmendas;
    }

    public long ultimoAvistamentoEm() {
        return ultimoAvistamentoEm;
    }

    public String observacao() {
        return observacao;
    }

    public void setObservacao(String texto) {
        observacao = texto;
    }

    @Override
    public String toString() {
        return "Sessao{" + idLocal + " " + unidade + " tag=" + codigoTag + " zona=" + codigoZona
                + " entrada=" + entradaEm + " saida=" + saidaEm + " " + estado
                + " cego=" + tempoCegoMs + "ms emendas=" + contadorEmendas + "}";
    }
}
