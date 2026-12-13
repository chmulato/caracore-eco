// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A maquina de estados da ponte de sinal do USB-C: quem decide quando falar com o periferico, quanto tempo
 * esperar, quantas vezes tentar e o que dizer quando a resposta nao vem.
 *
 * O desenho que a casa escolheu, e por que:
 *
 * - **Nada bloqueia.** A ponte nao dorme nem espera dentro de si: quem chama {@link #abrir()},
 *   {@link #enviar} ou {@link #inspecionar} na thread da tela recebe resposta na hora, e a resposta pode ser
 *   "ainda esperando". Um `read()` que trava dentro do app e a loja com o telefone na mao olhando uma tela
 *   morta -- e e justamente o que a missao pede para nao acontecer.
 * - **Nada vira excecao no caminho de quem chama.** O transporte e {@link PacoteSerialUsb} sao chamados por
 *   dentro de um abraco que converte qualquer surpresa em {@link Estado#FALHA} com frase. Driver de USB lanca
 *   de jeitos que ninguem previu, e o app que esta contando cliente no balcao nao pode cair por causa de um
 *   cabo.
 * - **O relogio entra por fora.** Todo prazo se mede contra {@link Relogio}, entao timeout, desconexao no meio
 *   da escrita e tentativa esgotada tem teste de bancada deterministico, sem dormir de verdade.
 * - **A loja manda.** Com a ponte desligada no perfil ({@link PerfilDeCalibragem#ponteLigada()}), nenhum metodo
 *   deste arquivo toca no transporte: nem {@code abrir()} e chamado. Isso e provado em teste, porque a casa nao
 *   pede permissao de USB para algo que a loja nao pediu.
 *
 * Esta classe nao conhece {@code UsbManager}, permissao, `Activity` nem View -- quem conhece o cano e
 * {@link TransporteSerialUsb}, injetado. O adaptador do aparelho vem na proxima onda, e enquanto ele nao existe
 * a ponte funciona igual contra a simulacao de bancada.
 */
public final class PonteDeSinalUsb {

    /** Por onde a ponte esta. */
    public enum Estado {
        /** Ainda nao tentou abrir, ou fechou por pedido. */
        FECHADA,
        /** A loja nao ligou a ponte: nada foi tocado no conector. */
        DESATIVADA,
        /** Tem periferico, falta permissao de USB. */
        SEM_PERMISSAO,
        /** Nada no conector, ou um acessorio que nao e o periferico esperado. */
        SEM_PERIFERICO,
        /** O aparelho nao expoe porta serial pelo USB-C. */
        SEM_PORTA,
        /** Cano aberto, sem chamada pendente. */
        PRONTA,
        /** Um quadro foi escrito e a resposta ainda nao chegou. */
        AGUARDANDO,
        /** O cano se fechou no meio do caminho. */
        DESCONECTADA,
        /** Deu errado e nao ha mais tentativa: a frase diz o que. */
        FALHA
    }

    /** O resultado de um pedido, com a frase para a tela. */
    public static final class Resultado {
        private final boolean aceito;
        private final Estado estado;
        private final String motivo;

        Resultado(boolean aceito, Estado estado, String motivo) {
            this.aceito = aceito;
            this.estado = estado;
            this.motivo = motivo;
        }

        /** A ponte fez o que foi pedido, sem susto? */
        public boolean aceito() {
            return aceito;
        }

        public Estado estado() {
            return estado;
        }

        /** O que aconteceu, em uma linha. Nunca vazio. */
        public String motivo() {
            return motivo;
        }

        @Override
        public String toString() {
            return "Resultado{" + (aceito ? "aceito " : "recusa ") + estado + " -- " + motivo + "}";
        }
    }

    /** O que a placa respondeu, guardado para a tela mostrar depois. */
    public static final class Resposta {
        private final PacoteSerialUsb.Tipo tipo;
        private final int sequencia;
        private final String texto;
        private final byte[] corpo;
        private final long chegadaMs;

        Resposta(PacoteSerialUsb pacote, long chegadaMs) {
            this.tipo = pacote.tipo();
            this.sequencia = pacote.sequencia();
            this.texto = pacote.payloadComoTexto();
            this.corpo = pacote.payload();
            this.chegadaMs = chegadaMs;
        }

        public PacoteSerialUsb.Tipo tipo() {
            return tipo;
        }

        public int sequencia() {
            return sequencia;
        }

        /** O corpo como palavra, quando a placa mandou texto; null quando mandou bytes. */
        public String texto() {
            return texto;
        }

        /** O corpo cru, para quem precisa ler numero. */
        public byte[] corpo() {
            return corpo.clone();
        }

        public long chegadaMs() {
            return chegadaMs;
        }

        @Override
        public String toString() {
            return "Resposta{" + tipo + " seq=" + sequencia + " " + (texto == null ? corpo.length + "B" : "\""
                    + texto + "\"") + "}";
        }
    }

    private final TransporteSerialUsb transporte;
    private final PerfilDeCalibragem perfil;
    private final Relogio relogio;
    private final int quadroMaximo;
    private final long prazoMs;
    private final int tentativas;
    private final byte[] acumulador;
    private final List<String> historico = new ArrayList<String>();

    private Estado estado = Estado.FECHADA;
    private String motivo = "a ponte ainda nao foi aberta";
    private int sequencia;
    private PacoteSerialUsb.Tipo pedidoPendente;
    private byte[] payloadPendente = new byte[0];
    private int sequenciaPendente;
    private long prazoLimiteMs = -1L;
    private int tentativasUsadas;
    private int bytesPendentes;
    private Resposta ultimaResposta;
    private int foraDaEspera;

    private PonteDeSinalUsb(TransporteSerialUsb transporte, PerfilDeCalibragem perfil, Relogio relogio) {
        this.transporte = transporte;
        this.perfil = perfil;
        this.relogio = relogio;
        this.quadroMaximo = perfil.quadroMaximo();
        this.prazoMs = perfil.prazoSerialMs();
        this.tentativas = perfil.tentativasSerial();
        this.acumulador = new byte[quadroMaximo];
    }

    /** A ponte sobre o cano que quem chama escolher. Nada aqui abre USB sozinho. */
    public static PonteDeSinalUsb montar(TransporteSerialUsb transporte, PerfilDeCalibragem perfil,
            Relogio relogio) {
        if (transporte == null || perfil == null || relogio == null) {
            throw new IllegalArgumentException("a ponte precisa de transporte, perfil e relogio");
        }
        if (perfil.fonte() != FonteDeCalibragem.USB_SERIAL) {
            throw new IllegalArgumentException("a ponte do USB-C so usa o perfil da fonte usb, e veio o da "
                    + perfil.fonte().nomeDeLoja());
        }
        return new PonteDeSinalUsb(transporte, perfil, relogio);
    }

    /**
     * Tenta abrir o cano.
     *
     * O unico caminho que nao chega ao transporte e a ponte desligada no perfil: a loja nao pediu, o periferico
     * nao e tocado e a permissao de USB nao e pedida.
     */
    public Resultado abrir() {
        if (!perfil.ponteLigada()) {
            estado = Estado.DESATIVADA;
            return registrar(false, "a ponte do USB-C esta desligada no perfil: nada foi aberto no conector, e "
                    + "nenhuma permissao foi pedida");
        }
        try {
            TransporteSerialUsb.Abertura abertura = transporte.abrir();
            if (abertura == null) {
                estado = Estado.FALHA;
                return registrar(false, "o transporte devolveu uma abertura que nao existe: a ponte ficou parada");
            }
            switch (abertura) {
                case PRONTO:
                    estado = Estado.PRONTA;
                    sequencia = 0;
                    bytesPendentes = 0;
                    if (pedidoPendente != null) {
                        // Cano novo nao deve resposta ao pedido de uma sessao que acabou. Sem isso, o pedido
                        // ficaria em voo para sempre: o prazo so e cobrado enquanto a ponte esta AGUARDANDO.
                        String abandonado = "o cano foi aberto de novo com a " + pedidoPendente + " (seq "
                                + sequenciaPendente + ") em voo: o pedido foi descartado e nada foi gravado";
                        limparPedidoEmVoo();
                        return registrar(false, abandonado);
                    }
                    return registrar(true, "ponte aberta: o cano esta pronto para trocar quadros");
                case DESATIVADA_PELA_LOJA:
                    estado = Estado.DESATIVADA;
                    return registrar(false, "o transporte diz que a loja nao ligou a ponte");
                case SEM_PERMISSAO:
                    estado = Estado.SEM_PERMISSAO;
                    return registrar(false, "falta a permissao de USB neste aparelho: o periferico esta no "
                            + "conector, mas o app ainda nao pode falar com ele");
                case SEM_PERIFERICO:
                    estado = Estado.SEM_PERIFERICO;
                    return registrar(false, "nao ha periferico no conector USB-C");
                case PORTA_OCUPADA:
                    estado = Estado.FALHA;
                    return registrar(false, "outra janela ou outro app esta segurando a porta serial");
                case NAO_SUPORTADO_PELO_APARELHO:
                default:
                    estado = Estado.SEM_PORTA;
                    return registrar(false, "este aparelho nao expoe porta serial pelo USB-C, entao a ponte nao "
                            + "tem para onde falar");
            }
        } catch (RuntimeException inesperado) {
            return falhaDoTransporte("abrir", inesperado);
        }
    }

    /**
     * Escreve um quadro de pedido e marca o prazo.
     *
     * Se a ponte ainda nao abriu, ela abre sozinha nesta chamada -- e recusa com a frase do motivo quando nao
     * da. Nao ha pilha de pedido: uma chamada por vez, porque duas respostas cruzadas virariam uma calibracao
     * gravada pela metade.
     *
     * @param tipo    o que se pede
     * @param payload os bytes do pedido; null equivale a pedir sem corpo
     */
    public Resultado enviar(PacoteSerialUsb.Tipo tipo, byte[] payload) {
        if (pedidoPendente != null) {
            return registrar(false, "ja existe uma chamada esperando resposta (seq " + sequenciaPendente + " de "
                    + pedidoPendente + "): a ponte nao empilha pedido");
        }
        if (estado != Estado.PRONTA) {
            Resultado abertura = abrir();
            if (!abertura.aceito()) {
                return abertura;
            }
        }
        if (tipo == null) {
            return registrar(false, "sem tipo nao ha o que enviar");
        }
        if (tipo.ehResposta()) {
            return registrar(false, "o tipo " + tipo + " e o que a placa responde, nao o que se pede dela");
        }
        int proxima = (sequencia + 1) & 0xFFFF;
        byte[] corpo = payload == null ? new byte[0] : payload.clone();
        PacoteSerialUsb.Codificacao quadro = PacoteSerialUsb.codificar(tipo, proxima, corpo, quadroMaximo);
        if (!quadro.ok()) {
            return registrar(false, quadro.motivo());
        }
        tentativasUsadas = 0;
        return escrever(tipo, proxima, corpo, quadro.bytes(), true);
    }

    /**
     * Drena o que chegou e confere o prazo. Chame tantas vezes quantas quiser: sem tempo decorrido nada muda, e
     * nenhuma chamada daqui espera alguma coisa.
     */
    public Resultado inspecionar() {
        try {
            lerODisponivel();
            Processamento processamento = processarBuffer();
            if (processamento.respondida != null) {
                return registrar(true, processamento.motivo);
            }
            if (processamento.descartado != null) {
                return registrar(false, processamento.descartado);
            }
            if (estado == Estado.AGUARDANDO) {
                if (relogio.agoraMillis() >= prazoLimiteMs) {
                    return expirou();
                }
                return registrar(true, "a " + pedidoPendente + " (seq " + sequenciaPendente + ") ainda espera: "
                        + "faltam " + Math.max(0L, prazoLimiteMs - relogio.agoraMillis()) + " ms de prazo");
            }
            if (estado == Estado.PRONTA) {
                return registrar(true, "nada pendente: a ponte esta pronta");
            }
            return registrar(false, nomeDoEstado() + ": " + motivo);
        } catch (RuntimeException inesperado) {
            return falhaDoTransporte("inspecionar", inesperado);
        }
    }

    /** Um teste de um clique: pede "esta ai?" e devolve o que a ponte respondeu ate o prazo. */
    public Resultado testarPonte() {
        Resultado enviado = enviar(PacoteSerialUsb.Tipo.SONDA, null);
        if (!enviado.aceito()) {
            return enviado;
        }
        return inspecionar();
    }

    /** Solta o periferico. Sempre aceita: fechar o que nao esta aberto nao e um erro. */
    public Resultado fechar() {
        try {
            transporte.fechar();
        } catch (RuntimeException inesperado) {
            return falhaDoTransporte("fechar", inesperado);
        }
        pedidoPendente = null;
        payloadPendente = new byte[0];
        sequenciaPendente = 0;
        prazoLimiteMs = -1L;
        bytesPendentes = 0;
        tentativasUsadas = 0;
        estado = Estado.FECHADA;
        return registrar(true, "a ponte fechou o cano: o periferico foi liberado");
    }

    public Estado estado() {
        return estado;
    }

    public String motivo() {
        return motivo;
    }

    /** Ha um pedido escrito a espera de resposta? */
    public boolean esperandoResposta() {
        return pedidoPendente != null;
    }

    /** A ultima resposta aceita por inteiro; null quando nenhuma chegou. */
    public Resposta ultimaResposta() {
        return ultimaResposta;
    }

    /**
     * Respostas que chegaram sem serem pedidas (sequencia ou tipo trocados), contadas e ignoradas.
     *
     * Ignorar e a resposta certa: uma resposta atrasada de um pedido ja enterrado nao pode valer como a resposta
     * da chamada em voo, ou a tela mostraria um limiar que a placa nunca confirmou.
     */
    public int respostasForaDaEspera() {
        return foraDaEspera;
    }

    public int tentativasUsadas() {
        return tentativasUsadas;
    }

    public int sequenciaEnviada() {
        return sequencia;
    }

    /** O quadro que sera reenviado em tentativa, se houver. */
    public byte[] payloadPendente() {
        return payloadPendente.clone();
    }

    /** O que a ponte foi dizendo, na ordem e ate 64 linhas. */
    public List<String> historico() {
        return Collections.unmodifiableList(new ArrayList<String>(historico));
    }

    /** Quantos bytes de resposta ficaram na fila sem virar quadro. */
    public int bytesSemQuadro() {
        return bytesPendentes;
    }

    /** O prazo que vence para a chamada em voo; -1 quando nao ha chamada. */
    public long prazoLimiteMs() {
        return prazoLimiteMs;
    }

    // ------------------------------------------------------------------- a maquina

    /**
     * Escreve o quadro. As repeticoes sao imediatas e contadas: a escrita nunca dorme, e o limite de
     * tentativas do perfil e o que impede o laco de girar sozinho.
     */
    private Resultado escrever(PacoteSerialUsb.Tipo tipo, int novaSequencia, byte[] corpo, byte[] quadro,
            boolean primeiraVez) {
        for (; ; ) {
            if (!transporte.aindaAberto()) {
                pedidoPendente = null;
                payloadPendente = new byte[0];
                estado = Estado.DESCONECTADA;
                return registrar(false, "o cano se fechou antes de escrever: nada foi enviado, e a loja pode "
                        + "tentar de novo quando reconectar");
            }
            int escritos;
            try {
                escritos = transporte.escrever(quadro);
            } catch (RuntimeException inesperado) {
                return falhaDoTransporte("escrever", inesperado);
            }
            if (escritos == quadro.length) {
                sequencia = novaSequencia;
                pedidoPendente = tipo;
                payloadPendente = corpo;
                sequenciaPendente = novaSequencia;
                if (primeiraVez) {
                    tentativasUsadas = 0;
                }
                prazoLimiteMs = relogio.agoraMillis() + prazoMs;
                estado = Estado.AGUARDANDO;
                return registrar(true, "pedido " + tipo + " enviado (seq " + novaSequencia + "): a ponte espera a "
                        + "resposta em ate " + prazoMs + " ms");
            }
            if (escritos < 0) {
                pedidoPendente = null;
                payloadPendente = new byte[0];
                estado = Estado.DESCONECTADA;
                return registrar(false, "o cano caiu no meio da escrita: o periferico nao recebeu o pedido "
                        + tipo);
            }
            tentativasUsadas++;
            if (tentativasUsadas > tentativas) {
                pedidoPendente = null;
                payloadPendente = new byte[0];
                estado = Estado.FALHA;
                return registrar(false, "a escrita falhou " + tentativasUsadas + " vezes (o cano aceitou "
                        + escritos + " de " + quadro.length + " bytes) e as " + tentativas + " tentativas do "
                        + "perfil acabaram: nada foi enviado");
            }
            if (!transporte.aindaAberto()) {
                Resultado reabertura = abrir();
                if (!reabertura.aceito()) {
                    return reabertura;
                }
            }
        }
    }

    /** O prazo venceu: repete o mesmo pedido, com sequencia nova, ate o limite do perfil. */
    private Resultado expirou() {
        PacoteSerialUsb.Tipo tipo = pedidoPendente;
        byte[] corpo = payloadPendente;
        int novaSequencia = (sequencia + 1) & 0xFFFF;
        PacoteSerialUsb.Codificacao quadro = PacoteSerialUsb.codificar(tipo, novaSequencia, corpo, quadroMaximo);
        tentativasUsadas++;
        if (tentativasUsadas > tentativas) {
            pedidoPendente = null;
            payloadPendente = new byte[0];
            estado = Estado.FALHA;
            return registrar(false, "a placa nao respondeu " + tipo + " em " + prazoMs + " ms, e as " + tentativas
                    + " tentativas do perfil acabaram: o pedido foi abandonado e nada foi gravado");
        }
        if (!quadro.ok()) {
            pedidoPendente = null;
            payloadPendente = new byte[0];
            estado = Estado.FALHA;
            return registrar(false, "nao deu para remontar o pedido que expirou: " + quadro.motivo());
        }
        Resultado tentativa = escrever(tipo, novaSequencia, corpo, quadro.bytes(), false);
        if (!tentativa.aceito()) {
            return tentativa;
        }
        return registrar(true, "sem resposta de " + tipo + " em " + prazoMs + " ms: tentativa " + tentativasUsadas
                + " de " + tentativas + " enviada (seq " + novaSequencia + ")");
    }

    /** Puxa o que o cano tem pronto, sem esperar. */
    private void lerODisponivel() {
        if (estado != Estado.AGUARDANDO && estado != Estado.PRONTA) {
            return;
        }
        for (; ; ) {
            int espaco = acumulador.length - bytesPendentes;
            if (espaco <= 0) {
                bytesPendentes = 0;
                foraDaEspera++;
                registrar(false, "a fila de bytes da ponte encheu (" + acumulador.length + " bytes) sem virar "
                        + "quadro: o lixo acumulado foi descartado");
                return;
            }
            byte[] pedaco = new byte[Math.min(espaco, PacoteSerialUsb.CABECALHO_BYTES)];
            int lidos;
            try {
                lidos = transporte.ler(pedaco);
            } catch (RuntimeException inesperado) {
                falhaDoTransporte("ler", inesperado);
                return;
            }
            if (lidos <= 0) {
                return;
            }
            int copiar = Math.min(lidos, pedaco.length);
            System.arraycopy(pedaco, 0, acumulador, bytesPendentes, copiar);
            bytesPendentes += copiar;
            if (copiar < pedaco.length) {
                return;
            }
        }
    }

    /**
     * Come do buffer quantos quadros inteiros houver.
     *
     * Um quadro que chega sem ser pedido e contado e ignorado; um lixo no meio faz a ponte desandar byte a byte
     * ate achar a marca de novo.
     */
    private Processamento processarBuffer() {
        Processamento saida = new Processamento();
        while (bytesPendentes > 0 && (estado == Estado.AGUARDANDO || estado == Estado.PRONTA)) {
            PacoteSerialUsb.Decodificacao dec = PacoteSerialUsb.decodificar(acumulador, bytesPendentes,
                    quadroMaximo);
            if (dec.sorte() == PacoteSerialUsb.Sorte.INCOMPLETO) {
                return saida;
            }
            int consumo = dec.consumir();
            if (dec.sorte() == PacoteSerialUsb.Sorte.DESCARTAR) {
                saida.descartado = dec.motivo();
                descartar(consumo);
                continue;
            }
            PacoteSerialUsb pacote = dec.pacote();
            descartar(consumo);
            if (pacote.respondeA(pedidoPendente) && pacote.sequencia() == sequenciaPendente) {
                ultimaResposta = new Resposta(pacote, relogio.agoraMillis());
                saida.respondida = pacote.tipo();
                saida.motivo = "a placa respondeu " + pacote.tipo() + " (seq " + pacote.sequencia() + "): "
                        + (ultimaResposta.texto() == null ? pacote.payloadBytes() + " bytes de corpo"
                                : "\"" + ultimaResposta.texto() + "\"");
                pedidoPendente = null;
                payloadPendente = new byte[0];
                sequenciaPendente = 0;
                prazoLimiteMs = -1L;
                tentativasUsadas = 0;
                estado = Estado.PRONTA;
                return saida;
            }
            foraDaEspera++;
        }
        return saida;
    }

    /** Tira os primeiros {@code n} bytes do buffer, conservando o resto. */
    private void descartar(int n) {
        int corte = Math.min(Math.max(n, 0), bytesPendentes);
        int resto = bytesPendentes - corte;
        if (resto > 0) {
            System.arraycopy(acumulador, corte, acumulador, 0, resto);
        }
        bytesPendentes = resto;
    }

    /** Desapesta o pedido que estava em voo: a sessao que o escreveu acabou. */
    private void limparPedidoEmVoo() {
        pedidoPendente = null;
        payloadPendente = new byte[0];
        sequenciaPendente = 0;
        prazoLimiteMs = -1L;
        tentativasUsadas = 0;
    }

    private Resultado falhaDoTransporte(String oQue, RuntimeException inesperado) {
        pedidoPendente = null;
        payloadPendente = new byte[0];
        prazoLimiteMs = -1L;
        estado = Estado.FALHA;
        return registrar(false, "o transporte do USB-C falhou ao " + oQue + " (" + inesperado.getClass()
                .getSimpleName() + "): a ponte parou, mas o app continua contando as visitas");
    }

    private Resultado registrar(boolean aceito, String frase) {
        motivo = frase;
        if (historico.size() < 64) {
            historico.add(nomeDoEstado() + ": " + frase);
        }
        return new Resultado(aceito, estado, frase);
    }

    /**
     * A palavra de balcao do estado atual.
     *
     * Publica de proposito: a ponte de navegador devolve esta frase junto com o nome tecnico, para a tela
     * mostrar o que a casa diz em vez de reescrever uma legenda por estado -- legenda escrita na interface
     * apodrece quando o dominio ganha um estado novo.
     */
    public String nomeDoEstado() {
        switch (estado) {
            case FECHADA:
                return "fechada";
            case DESATIVADA:
                return "desativada pela loja";
            case SEM_PERMISSAO:
                return "sem permissao de USB";
            case SEM_PERIFERICO:
                return "sem periferico no conector";
            case SEM_PORTA:
                return "sem porta serial neste aparelho";
            case PRONTA:
                return "pronta";
            case AGUARDANDO:
                return "esperando a placa";
            case DESCONECTADA:
                return "desconectada no meio do caminho";
            default:
                return "com falha";
        }
    }

    /** Um retorno do laco de decodificacao. */
    private static final class Processamento {
        private PacoteSerialUsb.Tipo respondida;
        private String descartado;
        private String motivo;
    }

    @Override
    public String toString() {
        return "PonteDeSinalUsb{" + nomeDoEstado() + " seq=" + sequencia + " pendente=" + pedidoPendente
                + " tentativas=" + tentativasUsadas + "/" + tentativas + " prazo=" + prazoMs + "ms}";
    }
}
