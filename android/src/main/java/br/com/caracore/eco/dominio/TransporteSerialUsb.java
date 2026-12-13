// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * O cano por onde a ponte de sinal do USB-C fala com o periferico.
 *
 * Esta interface existe para o dominio poder ser julgado sem conector. {@link PonteDeSinalUsb} cuida de
 * abertura, prazo, tentativa, sequencia e quadro malformado -- tudo o que da trabalho acertar -- e
 * ninguem consegue testar isso com um cabo na mao: a bancada precisa de um transporte que responda
 * atrasado, que suma no meio de uma escrita, que devolva lixo e que recuse a permissao. Com o cano
 * injetado, cada um desses casos e uma linha de teste.
 *
 * Quem implementa no aparelho e a camada de infraestrutura (o adaptador sobre {@code UsbManager}), que
 * nao mora neste lote. As promessas abaixo sao o contrato desse adaptador:
 *
 * - **Nunca bloqueia.** {@link #ler(byte[])} devolve zero quando ainda nao chegou nada. Um cano que
 *   espera dentro de si congela a thread que o chama, e a loja fica olhando uma tela morta com o
 *   telefone na mao.
 * - **Nunca lanca.** Falta de permissao, ausencia de periferico e cabo arrancado viram
 *   {@link Abertura} ou o retorno negativo de {@link #escrever(byte[])}. Excecao de driver USB no
 *   caminho de leitura derrubaria o app que esta contando cliente no balcao.
 * - **Seguro para chamar de novo.** {@link #abrir()} sobre um cano ja aberto e {@link #fechar()} sobre
 *   um cano fechado nao fazem nada de errado: a ponte tenta de novo quando a loja aperta o botao.
 *
 * Os metodos falam em bytes crus de proposito: o formato do quadro e negociado em
 * {@link PacoteSerialUsb}, e um transporte que conhecesse o protocolo nao poderia ser trocado por uma
 * simulacao de bancada.
 */
public interface TransporteSerialUsb {

    /** O que aconteceu quando a ponte pediu o cano. */
    enum Abertura {
        /** O cano esta aberto e pode receber quadros. */
        PRONTO,
        /** A loja nao ligou a ponte nas preferencias: nada foi tocado no conector. */
        DESATIVADA_PELA_LOJA,
        /** O aparelho tem o periferico, mas a loja ainda nao deu permissao de USB. */
        SEM_PERMISSAO,
        /** Sem nada no conector, ou com um acessorio que nao e o periferico esperado. */
        SEM_PERIFERICO,
        /** Outro app, ou outra janela desta mesma tela, esta segurando a porta. */
        PORTA_OCUPADA,
        /** Este aparelho nao expoe porta serial pelo USB-C (sem host mode). */
        NAO_SUPORTADO_PELO_APARELHO
    }

    /** Abre o cano. Nao lanca: o resultado diz o que falta. */
    Abertura abrir();

    /**
     * Tenta escrever um quadro inteiro.
     *
     * @return os bytes aceitos pelo cano, ou -1 quando o cano se fechou no meio da escrita
     */
    int escrever(byte[] dados);

    /**
     * Copia o que ja chegou, sem esperar.
     *
     * @param destino o espaco livre
     * @return quantos bytes foram copiados; zero quando nao ha nada pronto
     */
    int ler(byte[] destino);

    /** O cano continua aberto? A ponte confere antes de tentar de novo. */
    boolean aindaAberto();

    /** Solta o periferico. Idempotente. */
    void fechar();

    /** O transporte de verdade ainda nao existe neste lote: a ponte nasce sem cano e recusa com frase. */
    TransporteSerialUsb NENHUM = new TransporteSerialUsb() {
        @Override
        public Abertura abrir() {
            return Abertura.NAO_SUPORTADO_PELO_APARELHO;
        }

        @Override
        public int escrever(byte[] dados) {
            return -1;
        }

        @Override
        public int ler(byte[] destino) {
            return 0;
        }

        @Override
        public boolean aindaAberto() {
            return false;
        }

        @Override
        public void fechar() {
            // nada a soltar
        }

        @Override
        public String toString() {
            return "TransporteSerialUsb{nenhum}";
        }
    };
}
