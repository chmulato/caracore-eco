// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * O quadro que a ponte do USB-C troca com o periferico: cabecalho, payload e soma de verificacao.
 *
 * Formato (todos os inteiros big-endian, o mesmo em qualquer placa):
 *
 * <pre>
 *   0     0x45 'E'   marca de abertura
 *   1     0x43 'C'   marca de abertura
 *   2     versao    hoje 1
 *   3     tipo      o que o quadro pede ou responde
 *   4-5   sequencia 0..65535, contando de um em um por envio
 *   6-7   comprimento do payload
 *   8..   payload
 *   +2    soma      soma dos bytes do cabecalho e do payload, modulo 65536
 * </pre>
 *
 * Por que um codec separado da ponte: a ponte cuida de prazo, tentativa e permissao, e o quadro cuida de
 * bytes. Juntos, nenhum dos dois pode ser julgado -- e o caso que mais machuca na bancada e justamente o
 * quadro cortado ao meio pelo cabo, que precisa virar "espera mais" ou "isso e lixo", nunca uma excecao no
 * loop de leitura.
 *
 * O que a soma pega e o que ela nao pega, escrito para ninguem descobrir isso numa visita mal contada: ela
 * pega byte virado, truncamento e deslocamento de leitura. Ela nao autentica ninguem -- soma nao e
 * assinatura. Um periferico que manda um limiar falsificado passa pela soma igual que um legitimo. Se um
 * dia a casa precisar de identidade no barramento, isso e uma chave por estacao, nao uma soma de dois
 * bytes, e seria outra camada -- aqui so se organiza o que vai e volta.
 */
public final class PacoteSerialUsb {

    /** Os dois bytes que abrem todo quadro: "EC", de CaraCore Eco. */
    public static final int MARCA_1 = 0x45;
    public static final int MARCA_2 = 0x43;

    /** Versao do formato que esta classe escreve. */
    public static final int VERSAO_ATUAL = 1;
    /** A unica versao lida hoje: aceitar versao antiga seria inventar compatibilidade que nao existe. */
    public static final int VERSAO_SUPORTADA = 1;

    public static final int CABECALHO_BYTES = 8;
    public static final int TRAILER_BYTES = 2;

    /** O que o quadro pede ou responde. */
    public enum Tipo {
        /** "Esta ai?" -- o ping de prontidao da ponte. */
        SONDA(0x01, false),
        RESPOSTA_SONDA(0x81, true),
        /** "Use estes limiares": calibracao escrita no periferico. */
        CALIBRAR(0x02, false),
        RESPOSTA_CALIBRAR(0x82, true),
        /** "Quais limiares voce esta usando?" */
        LER_LIMIAR(0x03, false),
        RESPOSTA_LER_LIMIAR(0x83, true),
        /** Estado do periferico, para a tela mostrar sem adivinhar. */
        STATUS(0x04, false),
        RESPOSTA_STATUS(0x84, true),
        /** O periferico disse que nao deu. */
        ERRO(0xFF, true);

        private final int codigo;
        private final boolean resposta;

        Tipo(int codigo, boolean resposta) {
            this.codigo = codigo;
            this.resposta = resposta;
        }

        /** O byte que vai no campo `tipo`. */
        public int codigo() {
            return codigo;
        }

        /** Quadro que vem do periferico, em vez de ir para ele. */
        public boolean ehResposta() {
            return resposta;
        }

        /** A resposta que este pedido espera; null quando o tipo ja e resposta. */
        public Tipo respostaEsperada() {
            switch (this) {
                case SONDA:
                    return RESPOSTA_SONDA;
                case CALIBRAR:
                    return RESPOSTA_CALIBRAR;
                case LER_LIMIAR:
                    return RESPOSTA_LER_LIMIAR;
                case STATUS:
                    return RESPOSTA_STATUS;
                default:
                    return null;
                }
        }

        /** O tipo deste codigo; null quando a placa falou uma coisa que a casa nao conhece. */
        public static Tipo deCodigo(int codigo) {
            for (Tipo tipo : values()) {
                if (tipo.codigo == codigo) {
                    return tipo;
                }
            }
            return null;
        }
    }

    private final int versao;
    private final Tipo tipo;
    private final int sequencia;
    private final byte[] payload;

    private PacoteSerialUsb(int versao, Tipo tipo, int sequencia, byte[] payload) {
        this.versao = versao;
        this.tipo = tipo;
        this.sequencia = sequencia;
        this.payload = payload == null ? new byte[0] : payload.clone();
    }

    /** O resultado de tentar ler bytes: pode ser um quadro, a espera de mais, ou lixo descartado. */
    public enum Sorte {
        /** Um quadro inteiro e honesto. */
        QUADRO,
        /** Faltam bytes: devolva o resto do buffer depois, sem descartar nada. */
        INCOMPLETO,
        /** Estes bytes nao viram quadro nenhum: descarte {@link Decodificacao#descartar()} e tente de novo. */
        DESCARTAR
    }

    /** O que a decodificacao achou. */
    public static final class Decodificacao {
        private final Sorte sorte;
        private final PacoteSerialUsb pacote;
        private final int consumidos;
        private final String motivo;

        private Decodificacao(Sorte sorte, PacoteSerialUsb pacote, int consumidos, String motivo) {
            this.sorte = sorte;
            this.pacote = pacote;
            this.consumidos = consumidos;
            this.motivo = motivo;
        }

        static Decodificacao quadro(PacoteSerialUsb pacote, int consumidos) {
            return new Decodificacao(Sorte.QUADRO, pacote, consumidos, null);
        }

        static Decodificacao incompleto(long faltam) {
            return new Decodificacao(Sorte.INCOMPLETO, null, 0, "faltam " + faltam + " bytes do quadro");
        }

        static Decodificacao descartar(int bytes, String motivo) {
            return new Decodificacao(Sorte.DESCARTAR, null, bytes, motivo);
        }

        public Sorte sorte() {
            return sorte;
        }

        /** O quadro lido; null quando nao havia quadro. */
        public PacoteSerialUsb pacote() {
            return pacote;
        }

        /** Quantos bytes de quem chama foram usados (espera) ou devem ser jogados fora (lixo). */
        public int consumir() {
            return consumidos;
        }

        /** O motivo da espera ou do descarte; null quando o quadro veio certo. */
        public String motivo() {
            return motivo;
        }

        @Override
        public String toString() {
            return sorte == Sorte.QUADRO ? "Decodificacao{quadro " + pacote + "}"
                    : "Decodificacao{" + sorte + " consome=" + consumidos + " " + motivo + "}";
        }
    }

    /** O resultado de montar um quadro para enviar. */
    public static final class Codificacao {
        private final byte[] bytes;
        private final String motivo;

        private Codificacao(byte[] bytes, String motivo) {
            this.bytes = bytes;
            this.motivo = motivo;
        }

        static Codificacao ok(byte[] bytes) {
            return new Codificacao(bytes, null);
        }

        static Codificacao recusa(String motivo) {
            return new Codificacao(null, motivo);
        }

        public byte[] bytes() {
            return bytes == null ? null : bytes.clone();
        }

        public boolean ok() {
            return bytes != null;
        }

        public int tamanho() {
            return bytes == null ? 0 : bytes.length;
        }

        /** Por que nao deu para montar; null quando deu. */
        public String motivo() {
            return motivo;
        }

        @Override
        public String toString() {
            return ok() ? "Codificacao{ok " + bytes.length + " bytes}" : "Codificacao{recusa " + motivo + "}";
        }
    }

    /**
     * Monta o quadro em bytes, ja com a soma.
     *
     * @param quadroMaximo o teto do perfil da fonte: um payload maior que o combinado e recusado antes de
     *                     sair pela porta, porque a placa do outro lado alocaria o que nao tem
     */
    public static Codificacao codificar(Tipo tipo, int sequencia, byte[] payload, int quadroMaximo) {
        if (tipo == null) {
            return Codificacao.recusa("sem tipo nao ha o que enviar");
        }
        if (sequencia < 0 || sequencia > 0xFFFF) {
            return Codificacao.recusa("sequencia " + sequencia + " fora de 0 a 65535");
        }
        int comprimento = payload == null ? 0 : payload.length;
        if (comprimento > 0xFFFF) {
            return Codificacao.recusa("payload de " + comprimento + " bytes nao cabe no campo de comprimento");
        }
        int total = CABECALHO_BYTES + comprimento + TRAILER_BYTES;
        if (quadroMaximo <= 0 || total > quadroMaximo) {
            return Codificacao.recusa("o quadro sairia com " + total + " bytes e a ponte aceita no maximo "
                    + quadroMaximo + ": nada foi escrito no barramento");
        }
        byte[] quadro = new byte[total];
        quadro[0] = (byte) MARCA_1;
        quadro[1] = (byte) MARCA_2;
        quadro[2] = (byte) VERSAO_ATUAL;
        quadro[3] = (byte) tipo.codigo;
        quadro[4] = (byte) (sequencia >>> 8);
        quadro[5] = (byte) sequencia;
        quadro[6] = (byte) (comprimento >>> 8);
        quadro[7] = (byte) comprimento;
        if (comprimento > 0) {
            System.arraycopy(payload, 0, quadro, CABECALHO_BYTES, comprimento);
        }
        int soma = soma(quadro, total - TRAILER_BYTES);
        quadro[total - 2] = (byte) (soma >>> 8);
        quadro[total - 1] = (byte) soma;
        return Codificacao.ok(quadro);
    }

    /**
     * Le o primeiro quadro do que chegou.
     *
     * Nunca lanca: buffer curto e quadro mentiroso sao a vida normal de um cabo sendo mexido, e o preco de
     * lancar aqui e o loop de leitura parar com a loja no meio de uma contagem.
     *
     * @param dados   os bytes acumulados
     * @param tamanho quantos bytes desses dados valem
     */
    public static Decodificacao decodificar(byte[] dados, int tamanho, int quadroMaximo) {
        if (dados == null || tamanho <= 0) {
            return Decodificacao.incompleto(CABECALHO_BYTES);
        }
        int ate = Math.min(tamanho, dados.length);
        if (unsigned(dados[0]) != MARCA_1) {
            return Decodificacao.descartar(1, "o primeiro byte nao e a marca do quadro (" + unsigned(dados[0])
                    + "): um byte foi jogado fora para procurar a marca");
        }
        if (ate == 1) {
            return Decodificacao.incompleto(CABECALHO_BYTES - ate);
        }
        if (unsigned(dados[1]) != MARCA_2) {
            return Decodificacao.descartar(1, "os bytes que chegaram nao comecam com a marca do quadro ("
                    + unsigned(dados[0]) + " " + unsigned(dados[1]) + "): um byte foi jogado fora para procurar a "
                    + "marca");
        }
        if (ate < CABECALHO_BYTES) {
            return Decodificacao.incompleto(CABECALHO_BYTES - ate);
        }
        int versao = unsigned(dados[2]);
        if (versao != VERSAO_SUPORTADA) {
            return Decodificacao.descartar(1, "a placa falou na versao " + versao + " do quadro, e este app so le "
                    + VERSAO_SUPORTADA + ": um byte foi jogado fora para procurar a marca");
        }
        int codigoTipo = unsigned(dados[3]);
        Tipo tipo = Tipo.deCodigo(codigoTipo);
        if (tipo == null) {
            return Decodificacao.descartar(1, "a placa respondeu um tipo que a casa nao conhece (" + codigoTipo
                    + "): um byte foi jogado fora para procurar a marca");
        }
        int sequencia = (unsigned(dados[4]) << 8) | unsigned(dados[5]);
        int comprimento = (unsigned(dados[6]) << 8) | unsigned(dados[7]);
        int total = CABECALHO_BYTES + comprimento + TRAILER_BYTES;
        if (quadroMaximo > 0 && total > quadroMaximo) {
            return Decodificacao.descartar(1, "a placa anunciou um quadro de " + total + " bytes, acima do teto de "
                    + quadroMaximo + " da ponte: um byte foi jogado fora para procurar a marca");
        }
        if (ate < total) {
            return Decodificacao.incompleto(total - ate);
        }
        int somaAnunciada = (unsigned(dados[total - 2]) << 8) | unsigned(dados[total - 1]);
        int somaReal = soma(dados, total - TRAILER_BYTES);
        if (somaAnunciada != somaReal) {
            return Decodificacao.descartar(total, "a soma do quadro nao bate (anunciada " + somaAnunciada
                    + ", calculada " + somaReal + "): o quadro inteiro foi jogado fora, nao somente um byte");
        }
        byte[] payload = new byte[comprimento];
        if (comprimento > 0) {
            System.arraycopy(dados, CABECALHO_BYTES, payload, 0, comprimento);
        }
        return Decodificacao.quadro(new PacoteSerialUsb(versao, tipo, sequencia, payload), total);
    }

    public int versao() {
        return versao;
    }

    public Tipo tipo() {
        return tipo;
    }

    public int sequencia() {
        return sequencia;
    }

    public byte[] payload() {
        return payload.clone();
    }

    public int payloadBytes() {
        return payload.length;
    }

    /** A resposta que este pedido esperava? Serve para a ponte nao aceitar resposta de outra pergunta. */
    public boolean respondeA(Tipo pedido) {
        Tipo esperada = pedido == null ? null : pedido.respostaEsperada();
        return esperada != null && esperada == tipo;
    }

    /**
     * O payload como palavra legivel, ou null quando a placa mandou bytes que nao sao texto.
     *
     * Feito byte a byte, sem charset: depender da codificacao padrao da maquina daria uma palavra diferente
     * na bancada e no aparelho, e a frase de erro do periferico e justamente o que a loja le.
     */
    public String payloadComoTexto() {
        if (payload.length == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder(payload.length);
        for (byte b : payload) {
            int c = unsigned(b);
            if (c < 32 || c > 126) {
                return null;
            }
            sb.append((char) c);
        }
        return sb.toString();
    }

    /** A soma de verificacao dos primeiros {@code bytes} de um buffer. */
    static int soma(byte[] dados, int bytes) {
        int total = 0;
        for (int i = 0; i < bytes; i++) {
            total = (total + unsigned(dados[i])) & 0xFFFF;
        }
        return total;
    }

    private static int unsigned(byte valor) {
        return valor & 0xFF;
    }

    @Override
    public String toString() {
        return "PacoteSerialUsb{v" + versao + " " + tipo + " seq=" + sequencia + " payload=" + payload.length
                + "B}";
    }
}
