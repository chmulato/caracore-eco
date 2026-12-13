// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

/**
 * A versao que esta instalada neste aparelho, lida uma vez por checagem.
 *
 * Esta classe existe porque o app inteiro nao sabia a propria versao: medido em
 * 05/12/2026, `getPackageInfo` aparecia zero vezes no codigo de produto e zero
 * vezes na cartilha, e os treze usos de `PackageManager` eram so de permissao.
 * Sem esse numero nao tem como responder a unica pergunta que importa na faixa de
 * aviso -- "essa novidade eu ja tenho?" -- e o lojista receberia o convite para
 * instalar o pacote que ja esta no celular.
 *
 * Quatro regras mandam aqui:
 *
 * - **`NADA` e o resultado seguro.** Leitura que falhou, contexto que nao veio ou
 *   pacote que o sistema nao responde devolvem {@link #NADA}, e nunca uma
 *   excecao. O Eco funciona sem internet e funciona sem saber a propria versao:
 *   quem chama esta leitura tem que poder continuar sem ela;
 * - **o numero de 64 bits manda quando ele existe.** O `versionCode` e um `int`
 *   ate o API 28 e um `long` a partir dali. Quem sabe em que API o aparelho esta
 *   e o pacote {@code aparelho}, porque so la existe {@code Build}; daqui entra o
 *   par bruto, e um {@link #SEM_CODIGO_LONGO} diz que o longo nao foi lido. Quando
 *   ele foi, ele ganha;
 * - **nome ausente nao invalida a leitura.** A decisao de novidade e so do numero
 *   ({@link ManifestoEco#eMaisNovaQue(int)}), entao {@code versionName} nulo vira
 *   string vazia e o codigo continua valendo -- seria jogar fora uma leitura boa
 *   por causa de um rotulo;
 * - **numero que nao e positivo nao e leitura.** Zero e negativo sao o aspecto do
 *   pacote que nao respondeu, e viram {@link #NADA} em vez de uma versao fantasma
 *   mais nova que tudo.
 *
 * Uma conta que ainda nao fecha, escrita aqui para nao virar surpresa: o
 * {@link ManifestoEco} guarda `versionCode` em `int`. Enquanto os codigos da casa
 * sao 1, 2 e 3 (medido nos tres pacotes publicados), a comparacao e exata. Um
 * codigo acima de dois elevado a 31 so sera comparavel quando o manifesto mudar de
 * tipo, e isso e decisao de contrato, nao desta classe.
 *
 * O que esta classe **nao** faz: nao abre soquete, nao le o manifesto, nao decide
 * cadencia ({@link PlanejadorDeCanal}), nao compara com a versao remota e nao
 * conhece Android -- nem {@code Context}, nem {@code PackageManager}, nem
 * {@code Build}. A ponte com o sistema esta em
 * {@code br.com.caracore.eco.aparelho.FonteDeVersaoDoAparelho}, que nao decide
 * nada: ela so entrega os dois numeros que o aparelho tem. Manter a decisao longe
 * do Android e o que permite provar as quatro regras acima na cartilha de bancada,
 * que compila este pacote sem SDK nenhum.
 */
public final class VersaoDoApp {

    /**
     * O resultado de uma leitura que nao aconteceu. Nao e erro: e o estado em que
     * o app continua funcionando, sem faixa, sem popup e sem pedido de rede.
     */
    public static final VersaoDoApp NADA = new VersaoDoApp(0L, "", false);

    /** Marca "este sistema nao tem o codigo de 64 bits", ou seja, e anterior ao API 28. */
    public static final long SEM_CODIGO_LONGO = -1L;

    private final long codigo;
    private final String nome;
    private final boolean presente;

    private VersaoDoApp(long codigo, String nome, boolean presente) {
        this.codigo = codigo;
        this.nome = nome;
        this.presente = presente;
    }

    /**
     * O par de numeros como o Android entrega, antes de qualquer decisao.
     *
     * Os campos sao publicos de proposito: isto e um registro de leitura, nao uma
     * abstracao. {@code codigoCurto} e o {@code versionCode} de sempre,
     * {@code codigoLongo} e o {@code longVersionCode} -- ou
     * {@link #SEM_CODIGO_LONGO} quando o aparelho nao tem esse campo -- e
     * {@code nome} e o {@code versionName}, que pode vir nulo.
     */
    public static final class Bruto {

        public final int codigoCurto;
        public final long codigoLongo;
        public final String nome;

        public Bruto(int codigoCurto, long codigoLongo, String nome) {
            this.codigoCurto = codigoCurto;
            this.codigoLongo = codigoLongo;
            this.nome = nome;
        }
    }

    /**
     * O unico ponto de contato entre esta classe e o celular. Quem implementa e o
     * pacote {@code aparelho}; a cartilha implementa uma copia falsa, para provar as
     * regras sem SDK.
     */
    public interface Fonte {

        /** Devolve a leitura bruta, {@code null} quando o pacote nao respondeu. */
        Bruto ler() throws Exception;
    }

    /**
     * Le pela fonte e aplica as quatro regras. Nenhuma excecao sai daqui: o que a
     * fonte lancar, ou nao responder, vira {@link #NADA}.
     */
    public static VersaoDoApp ler(Fonte fonte) {
        if (fonte == null) {
            return NADA;
        }
        Bruto bruto;
        try {
            bruto = fonte.ler();
        } catch (Exception falha) {
            return NADA;
        }
        return de(bruto);
    }

    /** Decide a partir do par bruto, sem passar por nenhuma fonte. */
    public static VersaoDoApp de(Bruto bruto) {
        if (bruto == null) {
            return NADA;
        }
        long codigo = bruto.codigoLongo >= 0L ? bruto.codigoLongo : (long) bruto.codigoCurto;
        if (codigo <= 0L) {
            return NADA;
        }
        return new VersaoDoApp(codigo, bruto.nome == null ? "" : bruto.nome, true);
    }

    /** True quando houve leitura. {@link #NADA} devolve false, e e o unico caso. */
    public boolean estaPresente() {
        return presente;
    }

    /** O {@code versionCode} instalado. Zero quando nao houve leitura. */
    public long codigo() {
        return codigo;
    }

    /** O {@code versionName} instalado, ou string vazia. Nunca nulo. */
    public String nome() {
        return nome;
    }

    @Override
    public String toString() {
        return presente ? "VersaoDoApp{" + codigo + "/" + nome + "}" : "VersaoDoApp{NADA}";
    }
}
