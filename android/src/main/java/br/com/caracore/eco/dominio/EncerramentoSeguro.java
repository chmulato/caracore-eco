// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A saida de um ciclo de vida do aparelho: gravar o que ficou aberto antes de soltar
 * o radio, o receptor e a notificacao -- e soltar mesmo quando gravar falhou.
 *
 * Por que isto existe fora do servico, em linguagem de balcao: o Android chama o
 * encerramento do servico de leitura tambem quando mata o processo, e ali a ordem
 * que importa e esta -- gravar as sessoes que continuam abertas no arquivo, depois
 * soltar a varredura, a descoberta, o receptor de broadcast e a notificacao. Escrito
 * em linha reta, uma falha na gravacao impedia todas as solturas: o radio ficava
 * acordado, o receptor continuava registrado e a notificacao permanente ficava na
 * bandeja, sem o lojista ver nada. Aqui cada passo e conferido separadamente, e o
 * que falhou volta nomeado para quem chamou dizer na tela em vez de engolir a falha.
 *
 * Nada aqui importa Android: os passos entram por parametro, entao a cartilha
 * (ferramentas/rodar-testes-unitarios.bat) prova a ordem e a garantia sem aparelho
 * na mao e sem SDK.
 */
public final class EncerramentoSeguro {

    /** Um passo da saida. O nome existe para a falha poder ser contada sem texto cru. */
    public static final class Passo {

        private final String nome;
        private final Runnable acao;

        public Passo(String nome, Runnable acao) {
            if (nome == null || nome.trim().isEmpty()) {
                throw new IllegalArgumentException("o passo da saida precisa de nome");
            }
            if (acao == null) {
                throw new IllegalArgumentException("o passo da saida precisa de uma acao");
            }
            this.nome = nome.trim();
            this.acao = acao;
        }

        /** Como a falha aparece no relatorio: o nome do passo, nunca a mensagem crua. */
        public String nome() {
            return nome;
        }

        void executar() {
            acao.run();
        }
    }

    /** O que sobrou de pe depois da saida: os nomes dos passos que falharam. */
    public static final class Relatorio {

        private final List<String> falhas;

        Relatorio(List<String> falhas) {
            this.falhas = Collections.unmodifiableList(falhas);
        }

        /** true quando gravou e soltou tudo: nada ficou pendente deste ciclo. */
        public boolean limpo() {
            return falhas.isEmpty();
        }

        /** Vazia quando a saida fecha limpa; um nome por passo que falhou, na ordem. */
        public List<String> falhas() {
            return falhas;
        }
    }

    private EncerramentoSeguro() {
    }

    /**
     * Grava primeiro e solta depois. Soltar acontece sempre -- inclusive quando
     * gravar lancou -- e cada passo de soltura e conferido separadamente, para que
     * um passo que falhe nao leve os demais junto. So {@link RuntimeException} e
     * contida aqui: erro de maquina virtual nao e falha de saida, e engolir um nao
     * deixaria o aparelho de pe.
     */
    public static Relatorio executar(Passo gravar, Passo... soltar) {
        if (gravar == null) {
            throw new IllegalArgumentException("a gravacao do estado aberto e obrigatoria");
        }
        List<String> falhas = new ArrayList<String>();
        try {
            gravar.executar();
        } catch (RuntimeException falhaNaGravacao) {
            falhas.add(gravar.nome());
        }
        if (soltar == null) {
            return new Relatorio(falhas);
        }
        for (Passo passo : soltar) {
            if (passo == null) {
                continue;
            }
            try {
                passo.executar();
            } catch (RuntimeException falhaAoSoltar) {
                falhas.add(passo.nome());
            }
        }
        return new Relatorio(falhas);
    }
}
