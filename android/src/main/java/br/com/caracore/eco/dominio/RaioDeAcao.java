// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * O raio de acao inicial de um local ou de uma zona, e o que uma leitura tem a ver com ele.
 *
 * O numero em metros **nao nasce de formula**. Medido em 28/11/2026: a tabela `zona` de
 * {@code EsquemaBanco} tem 19 colunas e nenhuma delas e distancia - as tres de sinal sao
 * `rssi_entrada`, `rssi_saida`, `rssi_piso` - e nao existe no repo constante de potencia
 * transmitida (`txPower`) nem de indice de perdas do ambiente. Convertir dBm em metros sem
 * esses dois numeros e chute com cara de medida, entao esta classe recusa a conversao por
 * nome ({@link #conversaoRecusada(ZonaConfig)}) em vez de devolver um metro que ninguem
 * mediu.
 *
 * De onde vem o metro, entao: da declaracao de quem conhece o chao. O exemplo que abriu esta
 * onda veio do dono, em 28/11/2026: "mesa compartilhada a ~8 m em meio a multidao/celulares".
 * Isso e uma escolha de projeto, nao uma medida do repo, e por isso entra por
 * {@link #declarado(ZonaConfig, int)} com {@link Origem#DECLARADO_PELO_OPERADOR} - e o
 * {@link #naoDeclarado(ZonaConfig)} continua sendo o estado honesto de toda zona criada hoje,
 * porque nao ha onde guardar o numero: a camada de dados esta fora de escopo e a chave de
 * configuracao correspondente ainda nao existe.
 *
 * Para que serve o raio declarado, se ele nao vira conta de fisica: para a tela dizer ao
 * lojista **o que aquela zona promete alcancar**, e para o console tratar como incerto o que
 * a banda calibrada da zona nao sustenta. A fronteira real continua sendo a que
 * {@link ZonaConfig} e {@link SintoniaRssi} calibram em dBm; o metro e a legenda.
 *
 * O que esta classe **nao** faz: nao le banco, nao chama radio, nao decide histerese e nao
 * inventa o raio de uma zona que ninguem declarou. Tambem nao decide cor: quem mostra o
 * veredito e {@link LinhaDeCobertura}, e a regra de cor da casa esta em docs/00 secoes 9 e 9.3.
 */
public final class RaioDeAcao {

    /** Nenhuma distancia conhecida: o valor que a tela deve ler como "nao informado". */
    public static final int SEM_METROS = -1;

    /**
     * Trava de entrada, nao lei da fisica: um numero absurdo digitado no console nao pode
     * virar legenda de zona. A casa nao mediu propagacao neste aparelho, entao o teto e o
     * ponto em que "a unidade desta zona" deixa de ser uma frase com sentido num recinto.
     */
    public static final int METROS_MAXIMOS = 300;

    /** Origem do numero, para a tela nunca apresentar chute como medida. */
    public enum Origem {
        /** Quem conhece o chao declarou os metros. */
        DECLARADO_PELO_OPERADOR,
        /** Ninguem declarou nada, e nao ha onde guardar a declaracao ainda. */
        NAO_DECLARADO,
        /** Pediram metros a partir de dBm sem as constantes medidas: recusa com nome. */
        CONVERSAO_RECUSADA
    }

    /** O que uma amostra de sinal diz contra o raio declarado. */
    public enum Compatibilidade {
        /** Acima do limiar de entrada da zona: compativel com estar dentro do raio. */
        DENTRO_DO_RAIO,
        /** Na banda morta de histerese: nao afirma nem nega nada. */
        AMBIGUA,
        /** Abaixo do limiar de saida: compativel com estar alem do raio. */
        ALEM_DO_RAIO,
        /** Abaixo do piso do receptor: o radio nao respondeu, o que nao e ausencia. */
        RADIO_SEM_RESPOSTA,
        /** Sem raio declarado: a frase de tela tem de dizer isso, e nao "fora do raio". */
        RAIO_NAO_DECLARADO
    }

    private final int metros;
    private final Origem origem;
    private final String motivo;
    private final int rssiEntrada;
    private final int rssiSaida;
    private final int rssiPiso;
    private final String codigoZona;

    private RaioDeAcao(int metros, Origem origem, String motivo, int rssiEntrada, int rssiSaida, int rssiPiso,
            String codigoZona) {
        this.metros = metros;
        this.origem = origem;
        this.motivo = motivo;
        this.rssiEntrada = rssiEntrada;
        this.rssiSaida = rssiSaida;
        this.rssiPiso = rssiPiso;
        this.codigoZona = codigoZona;
    }

    private static int[] limiaresDe(ZonaConfig zona) {
        if (zona == null) {
            throw new IllegalArgumentException(
                    "raio sem zona nao existe: a faixa calibrada de dBm e o que da sentido aos metros");
        }
        return new int[] { zona.rssiEntrada(), zona.rssiSaida(), zona.rssiPiso() };
    }

    /**
     * Zona com metros declarados. A zona e obrigatoria porque, sem a faixa calibrada dela, o
     * metro nao tem com o que ser conferido - e ai a tela estaria mostrando uma legenda solta.
     */
    public static RaioDeAcao declarado(ZonaConfig zona, int metrosDeclarados) {
        int[] l = limiaresDe(zona);
        if (metrosDeclarados <= 0) {
            throw new IllegalArgumentException("metros declarados precisam ser > 0 (veio " + metrosDeclarados
                    + "); para o caso de ausencia de declaracao use naoDeclarado(zona)");
        }
        if (metrosDeclarados > METROS_MAXIMOS) {
            throw new IllegalArgumentException("metros declarados acima da trava de entrada (" + metrosDeclarados
                    + " > " + METROS_MAXIMOS + ")");
        }
        return new RaioDeAcao(metrosDeclarados, Origem.DECLARADO_PELO_OPERADOR,
                "declarado pelo operador para a zona " + zona.codigo(), l[0], l[1], l[2], zona.codigo());
    }

    /** O estado real de toda zona cadastrada hoje: sem declaracao e sem onde guarda-la. */
    public static RaioDeAcao naoDeclarado(ZonaConfig zona) {
        int[] l = limiaresDe(zona);
        return new RaioDeAcao(SEM_METROS, Origem.NAO_DECLARADO,
                "nenhum numero declarado e nenhuma coluna de distancia no esquema", l[0], l[1], l[2],
                zona.codigo());
    }

    /**
     * A recusa por nome, para quando pedirem "quantos metros e este sinal?". Ela devolve um
     * raio nao declarado com o motivo da recusa escrito, porque a tela continua precisando de
     * uma frase, e nao de uma excecao.
     */
    public static RaioDeAcao conversaoRecusada(ZonaConfig zona) {
        int[] l = limiaresDe(zona);
        return new RaioDeAcao(SEM_METROS, Origem.CONVERSAO_RECUSADA,
                "falta a constante de propagacao medida neste aparelho: dBm vira fronteira calibrada, nao metro",
                l[0], l[1], l[2], zona.codigo());
    }

    public int metros() {
        return metros;
    }

    public Origem origem() {
        return origem;
    }

    public String motivo() {
        return motivo;
    }

    public String codigoZona() {
        return codigoZona;
    }

    /** So a declaracao de quem conhece o chao pode virar numero de raio na tela. */
    public boolean temNumero() {
        return metros != SEM_METROS;
    }

    /**
     * O que a amostra diz contra o raio. A ordem e a da casa: sem raio declarado a resposta e a
     * recusa, nao uma classificacao generosa; depois o chao de radio vem antes da ausencia,
     * porque -120 dBm nao e "o objeto saiu", e "o receptor nao mediu".
     */
    public Compatibilidade compatibilidadeDe(ClasseSinal classe) {
        if (!temNumero()) {
            return Compatibilidade.RAIO_NAO_DECLARADO;
        }
        if (classe == null) {
            return Compatibilidade.AMBIGUA;
        }
        switch (classe) {
            case DENTRO:
                return Compatibilidade.DENTRO_DO_RAIO;
            case FORA:
                return Compatibilidade.ALEM_DO_RAIO;
            case RUIDO:
                return Compatibilidade.RADIO_SEM_RESPOSTA;
            case FAIXA:
            default:
                return Compatibilidade.AMBIGUA;
        }
    }

    /**
     * Um caso de teste, nao um atalho: classifica a partir do RSSI bruto com a faixa desta
     * propria zona, para a cartilha provar que a legenda e a calibracao batem sem ninguem
     * precisar montar {@link ClasseSinal} na mao.
     */
    public Compatibilidade compatibilidadeDeRssi(int rssi) {
        if (!temNumero()) {
            return Compatibilidade.RAIO_NAO_DECLARADO;
        }
        if (rssi < rssiPiso) {
            return Compatibilidade.RADIO_SEM_RESPOSTA;
        }
        return compatibilidadeDe(ClasseSinal.de(rssi, rssiEntrada, rssiSaida));
    }

    /**
     * Estado incerto e a palavra da casa para tudo que nao pode virar falso positivo: banda
     * morta, chao de radio, estar alem do raio declarado e - o caso mais frequente hoje -
     * zona sem raio nenhum.
     */
    public static boolean exigeEstadoIncerto(Compatibilidade compatibilidade) {
        return compatibilidade != Compatibilidade.DENTRO_DO_RAIO;
    }

    /** A faixa de sinal que da sentido ao metro declarado, em uma linha. */
    public String faixaDeSinal() {
        return "dentro ate " + rssiEntrada + " dBm, duvida ate " + rssiSaida + " dBm, chao abaixo de " + rssiPiso
                + " dBm";
    }

    /** O que a tela escreve sobre o raio, por item ou por zona. */
    public String paraConsole() {
        if (origem == Origem.DECLARADO_PELO_OPERADOR) {
            return "raio inicial: " + metros + " m (declarado pelo operador; " + faixaDeSinal() + ")";
        }
        if (origem == Origem.CONVERSAO_RECUSADA) {
            return "raio inicial: nao informado (" + motivo + ")";
        }
        return "raio inicial: nao declarado (" + faixaDeSinal() + ")";
    }

    /** Frase curta do veredito de compatibilidade, para nao expor o nome da constante. */
    public static String palavrasDeCompatibilidade(Compatibilidade compatibilidade) {
        switch (compatibilidade) {
            case DENTRO_DO_RAIO:
                return "dentro do raio";
            case ALEM_DO_RAIO:
                return "alem do raio";
            case RADIO_SEM_RESPOSTA:
                return "o radio nao respondeu";
            case RAIO_NAO_DECLARADO:
                return "raio nao declarado";
            case AMBIGUA:
            default:
                return "sinal na banda morta";
        }
    }

    @Override
    public String toString() {
        return "RaioDeAcao{" + codigoZona + " metros=" + metros + " origem=" + origem + "}";
    }
}
