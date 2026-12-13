// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * A linha dedicada de "operacao em tempo real" do painel local.
 *
 * O que o Eco pode prometer: a proxima janela de operacao que ja esta modelada,
 * isto e, o proximo inicio ou fim de turno que sai da {@link AgendaPeriodos} do
 * proprio aparelho. Nao sai nada de rede, nao sai nada de tabela nova, e a cor do
 * painel nao passa por aqui: esta classe so escreve uma frase e diz de onde ela
 * vem.
 *
 * O que o Eco nao pode prometer: uma agenda de transacoes futuras (pagamento,
 * pedido, reserva, evento). Medido em 11/12/2026, o modelo tem 12 tabelas e 5
 * views e nenhuma delas e uma transacao de negocio; a palavra "transacao" em
 * {@code src/main} existe em tres arquivos e em seis linhas, todas no sentido de
 * transacao SQLite. {@link #semAgendaDeTransacoes()} devolve a recusa com nome,
 * em vez de devolver uma linha vazia que o lojista leria como "nao ha nada hoje".
 *
 * Degradacao e estado, nao excecao: quando falta agenda, falta relogio ou a
 * leitura de fora chegou quebrada, a linha diz "dados indisponiveis" e o
 * {@link #motivo()} diz o que faltou. {@link #momentoMs()} devolve
 * {@link #SEM_MOMENTO} nesses casos, para a tela nao ordenar por um instante que
 * nao existe.
 */
public final class LinhaDeOperacao {

    /** Instante ausente: usado por {@link #momentoMs()} quando a linha nao promete hora nenhuma. */
    public static final long SEM_MOMENTO = -1L;

    public enum Tipo {
        /** Ha uma proxima janela de operacao, e ela vem da agenda do aparelho. */
        PROXIMA_JANELA,
        /** A agenda esta cadastrada, mas nao ha janela futura: todos os periodos inativos. */
        NENHUMA_JANELA,
        /** Falta insumo (agenda, relogio) ou o que chegou de fora veio inconsistente. */
        DADOS_INDISPONIVEIS,
        /** Pediram uma agenda de transacoes: isso nao existe no modelo do Eco. */
        TRANSACAO_NAO_MODELIZADA
    }

    private final Tipo tipo;
    private final String texto;
    private final String motivo;
    private final long momentoMs;

    private LinhaDeOperacao(Tipo tipo, String texto, String motivo, long momentoMs) {
        this.tipo = tipo;
        this.texto = texto;
        this.motivo = motivo;
        this.momentoMs = momentoMs;
    }

    /**
     * A proxima fronteira de turno (abertura ou fechamento) depois de {@code agoraMs},
     * escolhida hoje e amanha, porque a agenda do Eco e do dia e nao de calendario:
     * a linha promete no maximo amanha, e e por isso que ela nunca precisa inventar
     * "daqui a seis dias".
     *
     * @param agenda a agenda cadastrada no aparelho; null e agenda sem periodo caem em
     *               {@link Tipo#DADOS_INDISPONIVEIS}, nao em "nenhuma janela"
     * @param agoraMs  o relogio do aparelho em epoch ms
     */
    public static LinhaDeOperacao proximaJanela(AgendaPeriodos agenda, long agoraMs) {
        if (agenda == null) {
            return dadosIndisponiveis("nenhuma agenda de periodos entregue ao painel");
        }
        if (agenda.listar().isEmpty()) {
            return dadosIndisponiveis("a agenda nao tem nenhum periodo cadastrado");
        }
        if (agoraMs <= 0L) {
            return dadosIndisponiveis("o relogio do aparelho nao chegou (instante " + agoraMs + ")");
        }

        long melhor = Long.MAX_VALUE;
        PeriodoOperacao escolhido = null;
        boolean ehAbertura = false;
        long amanha = agoraMs + 86_400_000L;

        for (PeriodoOperacao p : agenda.listar()) {
            if (!p.ativo()) {
                continue;
            }
            long[] minutos = new long[] { p.minutoInicio(), p.minutoFim() };
            long[] referencias = new long[] { agoraMs, amanha };
            for (int i = 0; i < 2; i++) {
                for (int r = 0; r < 2; r++) {
                    long instante = FormatadorTempo.deMinutoDoDia((int) minutos[i], referencias[r]);
                    if (instante > agoraMs && instante < melhor) {
                        melhor = instante;
                        escolhido = p;
                        ehAbertura = (i == 0);
                    }
                }
            }
        }

        if (escolhido == null) {
            return new LinhaDeOperacao(Tipo.NENHUMA_JANELA,
                    "nenhuma janela futura agendada",
                    "a agenda tem periodos, mas todos estao inativos",
                    SEM_MOMENTO);
        }

        long atrasoMs = melhor - agoraMs;
        long atrasoMin = Math.max(1L, (atrasoMs + 59_999L) / 60_000L);
        String horario = FormatadorTempo.rotuloDeMinuto(ehAbertura ? escolhido.minutoInicio()
                : escolhido.minutoFim());
        String frase = (ehAbertura ? "abre em " : "fecha em ") + atrasoMin + " min (" + escolhido.rotulo()
                + (ehAbertura ? ", " : ", ate ") + horario + ")";
        return new LinhaDeOperacao(Tipo.PROXIMA_JANELA, frase,
                escolhido.codigo() + (ehAbertura ? ".inicio" : ".fim"), melhor);
    }

    /**
     * O que a tela mostra quando a leitura de fora (banco, agregador) falhou ou
     * veio inconsistente. O motivo e sempre junto: "dados indisponiveis" sozinho
     * nao diz ao lojista o que procurar.
     */
    public static LinhaDeOperacao dadosIndisponiveis(String motivo) {
        String porque = motivo == null || motivo.trim().isEmpty() ? "motivo nao informado" : motivo.trim();
        return new LinhaDeOperacao(Tipo.DADOS_INDISPONIVEIS, "dados indisponiveis (" + porque + ")", porque,
                SEM_MOMENTO);
    }

    /**
     * Pediram transacoes futuras: nao ha entidade para ler, e isso tem nome. O
     * texto nao cita a contagem de tabelas do esquema - dominio nao le `dados/`,
     * entao um numero aqui envelheceria mudo na primeira migracao. A contagem
     * provada fica nos docs (docs/00 secao 13.14), nao na frase da tela.
     */
    public static LinhaDeOperacao semAgendaDeTransacoes() {
        return new LinhaDeOperacao(Tipo.TRANSACAO_NAO_MODELIZADA,
                "o Eco nao modela transacoes agendadas",
                "nenhuma tabela de transacao, pedido, reserva ou evento no esquema local",
                SEM_MOMENTO);
    }

    /** A frase que a linha escreve na tela. Nunca null, nunca vazia. */
    public String texto() {
        return texto;
    }

    /** O que houve, em uma linha, para o rodape da tela e para o rastro. */
    public String motivo() {
        return motivo;
    }

    public Tipo tipo() {
        return tipo;
    }

    /** O instante prometido, ou {@link #SEM_MOMENTO} quando a linha nao promete nada. */
    public long momentoMs() {
        return momentoMs;
    }

    /** So {@link Tipo#PROXIMA_JANELA} promete; o resto e degradacao assumida. */
    public boolean ehDegradacao() {
        return tipo != Tipo.PROXIMA_JANELA;
    }

    @Override
    public String toString() {
        return "LinhaDeOperacao{" + tipo + " \"" + texto + "\" momento="
                + (momentoMs == SEM_MOMENTO ? "-" : FormatadorTempo.deDataHoraCurta(momentoMs)) + "}";
    }
}
