// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A sonda de ruido ambiente: coleta as amostras de sinal que a fonte entrega nos dois pontos de
 * referencia da loja (a unidade no lugar de presenca e a unidade no ponto de saida) durante uma janela
 * de tempo configuravel e devolve os limiares que aquela sala pediu.
 *
 * O que ela resolve: ninguem em balcao sabe dizer se "-68 dBm e bom para o meu recinto". A casa tem um
 * padrao medido ({@link ZonaConfig#padraoRecinto}) que serve para uma loja com um celular no balcao e
 * nao serve para um salao com paredes de alvenaria e quatro geladeiras ligadas. Antes da sonda, a loja
 * tinha de adivinhar o numero, gravar, esperar uma tarde de clientes e conferir se a contagem saiu
 * errada.
 *
 * Duas coisas ela deliberadamente nao faz:
 *
 * 1. **Nao abre radio nenhum.** Quem entrega amostra e quem chama {@link #registrar}: hoje isso e a
 *    bancada e a cartilha de mesa, porque o escaner da casa entrega identificador e nao medida de dBm
 *    (ver {@link FonteDeCalibragem#medeForcaDeSinal()}). Ligar a sonda no vivo e o passo seguinte, e ela
 *    nao pode ser contada como pronta enquanto o caminho do sinal nao existir -- uma sonda que
 *    devolvesse zero por falta de radio sugeriria "-120 dBm", e a loja gravaria um detector que ve o
 *    cliente atravessando a parede.
 *
 * 2. **Nao inventa numero que nao mediu.** A margem de histerese e o que as duas nuvens deram, e nao o
 *    que precisaria para a conta fechar; a janela de perda fica de fora porque a sonda nao desliga a
 *    etiqueta. E a mesma recusa de {@link SintoniaRssi}: fabricar margem esconderia uma instalacao ruim
 *    atras de um numero bonito.
 *
 * A janela e de tempo de relogio injetado ({@link Relogio}), nunca de contagem de amostras: "trinta
 * segundos com a unidade no balcao" e o que a loja consegue fazer de pe ao lado do leitor, e e o que a
 * bancada reproduz sem depender do relogio do aparelho.
 */
public final class SondaDeRuidoAmbiente {

    /** A que ponto da coleta a sonda esta. */
    public enum Fase {
        /** Nenhuma amostra ainda. */
        VAZIA,
        /** Amostrando: falta tempo de janela, falta amostra de algum marcador, ou os dois. */
        MEDINDO,
        /** Janela cumprida e amostra suficiente nos dois marcadores: a conta pode ser feita. */
        PRONTA
    }

    /** A distancia fixa entre o limiar de saida e o piso de ruido -- a mesma do padrao da casa. */
    public static final int PISO_ABAIXO_DA_SAIDA_DB = 11;

    /** Quantas vezes o maior buraco de silencio a janela de permanencia precisa cobrir. */
    public static final int FATOR_DE_COBERTURA = 3;

    /** Tetos de memoria: uma janela de cinco minutos a um hertz nao chega perto disto. */
    static final int AMOSTRAS_MAXIMAS_POR_MARCADOR = 4096;

    private final FonteDeCalibragem fonte;
    private final PerfilDeCalibragem perfil;
    private final Relogio relogio;
    private final long aberturaMs;
    private final long janelaMs;
    private final int minimoDeAmostras;
    private final List<Integer> dentro = new ArrayList<Integer>();
    private final List<Long> dentroMs = new ArrayList<Long>();
    private final List<Integer> fora = new ArrayList<Integer>();
    private boolean estourouOEspaco;

    private SondaDeRuidoAmbiente(FonteDeCalibragem fonte, PerfilDeCalibragem perfil, Relogio relogio) {
        this.fonte = fonte;
        this.perfil = perfil;
        this.relogio = relogio;
        this.aberturaMs = relogio.agoraMillis();
        this.janelaMs = perfil.janelaDeSondagemMs();
        this.minimoDeAmostras = perfil.amostrasMinimasDeSondagem();
    }

    /**
     * Abre uma sondagem.
     *
     * So fonte que enxerga intensidade de sinal tem o que sondar: para Wi-Fi, classico e USB-C a
     * resposta e uma recusa honesta, em vez de uma sonda que aceitaria amostras e sugeriria limiares
     * inventados.
     */
    public static Abertura abrir(FonteDeCalibragem fonte, PerfilDeCalibragem perfil, Relogio relogio) {
        if (fonte == null || perfil == null || relogio == null) {
            return Abertura.recusa("falta fonte, perfil ou relogio para a sonda abrir");
        }
        if (perfil.fonte() != fonte) {
            return Abertura.recusa("o perfil aberto e da " + perfil.fonte().nomeDeLoja() + ", e a sonda foi pedida "
                    + "para a " + fonte.nomeDeLoja() + ": nada foi medido");
        }
        if (!fonte.medeForcaDeSinal()) {
            return Abertura.recusa("a " + fonte.nomeDeLoja() + " nao mede forca de sinal neste app, entao a sonda de "
                    + "ruido nao tem o que coletar nela");
        }
        return Abertura.ok(new SondaDeRuidoAmbiente(fonte, perfil, relogio));
    }

    public FonteDeCalibragem fonte() {
        return fonte;
    }

    /** A janela pedida ao perfil, em milissegundos. */
    public long janelaMs() {
        return janelaMs;
    }

    public int minimoDeAmostras() {
        return minimoDeAmostras;
    }

    /**
     * Registra uma amostra medida.
     *
     * @param rssi     a intensidade em dBm, tal como o radio entregou
     * @param presente se a unidade estava no ponto de presenca (true) ou no ponto de saida (false)
     * @return o motivo da recusa, ou null quando a amostra entrou
     */
    public String registrar(int rssi, boolean presente) {
        if (rssi < PerfilDeCalibragem.DBM_MIUDO || rssi > PerfilDeCalibragem.DBM_GRUDO) {
            return "[" + rssi + "] dBm esta fora da banda que o app le (" + PerfilDeCalibragem.DBM_MIUDO + " a "
                    + PerfilDeCalibragem.DBM_GRUDO + "): nenhuma amostra foi contada";
        }
        List<Integer> destino = presente ? dentro : fora;
        if (destino.size() >= AMOSTRAS_MAXIMAS_POR_MARCADOR) {
            estourouOEspaco = true;
            return "a sonda ja tem " + AMOSTRAS_MAXIMAS_POR_MARCADOR + " amostras nesse marcador e parou de contar";
        }
        destino.add(Integer.valueOf(rssi));
        if (presente) {
            dentroMs.add(Long.valueOf(relogio.agoraMillis()));
        }
        return null;
    }

    /** A amostra de um {@link Leitura}, com o marcador escolhido por quem chama. */
    public String registrar(Leitura leitura, boolean presente) {
        if (leitura == null) {
            return "nenhuma leitura chegou: a sonda nao contou nada";
        }
        if (!leitura.temSinal()) {
            // A sonda mede o chao de radio. Um numero inventado no lugar da ausencia viraria
            // piso de zona, e o piso errado decide entrada e saida para sempre.
            return "leitura sem medida de sinal: a sonda nao contou nada";
        }
        return registrar(leitura.rssi(), presente);
    }

    public int amostrasDentro() {
        return dentro.size();
    }

    public int amostrasFora() {
        return fora.size();
    }

    /** Quanto tempo de janela ainda falta; zero quando ela ja se cumpriu. */
    public long faltaDeJanelaMs() {
        long decorrido = relogio.agoraMillis() - aberturaMs;
        return decorrido >= janelaMs ? 0L : janelaMs - decorrido;
    }

    public boolean janelaCumprida() {
        return faltaDeJanelaMs() == 0L;
    }

    public boolean temAmostraSuficiente() {
        return dentro.size() >= minimoDeAmostras && fora.size() >= minimoDeAmostras;
    }

    public Fase fase() {
        if (dentro.isEmpty() && fora.isEmpty()) {
            return Fase.VAZIA;
        }
        return janelaCumprida() && temAmostraSuficiente() ? Fase.PRONTA : Fase.MEDINDO;
    }

    /**
     * O que ainda falta, em uma frase de balcao. Vazio quando a sonda esta pronta: quem chama mostra os
     * numeros, nao a lista de espera.
     */
    public String oQueFalta() {
        if (fase() == Fase.PRONTA) {
            return "";
        }
        List<String> faltas = new ArrayList<String>();
        if (dentro.size() < minimoDeAmostras) {
            faltas.add("faltam " + (minimoDeAmostras - dentro.size()) + " amostras com a unidade no ponto de "
                    + "presenca");
        }
        if (fora.size() < minimoDeAmostras) {
            faltas.add("faltam " + (minimoDeAmostras - fora.size()) + " amostras com a unidade no ponto de saida");
        }
        if (faltaDeJanelaMs() > 0L) {
            faltas.add("a janela de medicao ainda tem " + faltaDeJanelaMs() + " ms pela frente");
        }
        StringBuilder sb = new StringBuilder("a sondagem nao acabou: ");
        for (int i = 0; i < faltas.size(); i++) {
            sb.append(i == 0 ? "" : ", ").append(faltas.get(i));
        }
        return sb.append(". Nada foi sugerido").toString();
    }

    /** De quanto em quanto tempo a fonte respondeu no ponto de presenca; zero com menos de duas amostras. */
    public long intervaloMedioDentroMs() {
        if (dentroMs.size() < 2) {
            return 0L;
        }
        long primeiro = dentroMs.get(0).longValue();
        long ultimo = dentroMs.get(dentroMs.size() - 1).longValue();
        return Math.max(0L, (ultimo - primeiro) / (dentroMs.size() - 1));
    }

    /** O maior buraco de silencio ja visto com a unidade presente: e ele que a janela precisa cobrir. */
    public long maiorIntervaloDentroMs() {
        long maior = 0L;
        for (int i = 1; i < dentroMs.size(); i++) {
            long buraco = dentroMs.get(i).longValue() - dentroMs.get(i - 1).longValue();
            if (buraco > maior) {
                maior = buraco;
            }
        }
        return maior;
    }

    /**
     * As duas nuvens se cruzam? Quando a pior amostra de fora e mais forte que a pior de dentro, a
     * histerese funciona nos percentis mas alguma visita legitima vai demorar a sair.
     */
    public boolean nuvensCruzadas() {
        if (dentro.isEmpty() || fora.isEmpty()) {
            return false;
        }
        return maximo(fora) >= minimo(dentro);
    }

    /**
     * A conta dos limiares, ou a recusa com o que falta.
     *
     * Os limiares de entrada e saida saem de {@link SintoniaRssi} -- a mesma conta da cartilha de mesa,
     * para a bancada nao aprovar um numero que o lancador depois desmente. O piso fica a uma distancia
     * fixa abaixo da saida (a mesma do padrao da casa), a permanencia cobre o maior buraco de silencio
     * medido vezes {@link #FATOR_DE_COBERTURA}, o silencio cobre a permanencia vezes o mesmo fator, e os
     * votos saem do ritmo de chegada. A janela de perda nao sai daqui: a sonda nao desliga a etiqueta,
     * entao nao tem como saber quando o silencio virou ausencia de verdade.
     *
     * Antes de devolver, cada numero passa por {@link PerfilDeCalibragem#validar} contra os vizinhos
     * propostos -- a mesma cerca da escrita --, porque sugestao que a escrita recusaria nao e sugestao,
     * e um botao que da erro.
     */
    public SugestaoDePerfil sugerir() {
        if (fase() != Fase.PRONTA) {
            return SugestaoDePerfil.recusada(fonte, oQueFalta(), null);
        }
        SintoniaRssi.Sugestao histerese = SintoniaRssi.sugerir(vetor(dentro), vetor(fora));
        if (!histerese.utilizavel) {
            return SugestaoDePerfil.recusada(fonte, "a " + fonte.nomeDeLoja() + " nao sobrou margem para sugerir: "
                    + histerese.motivo, medicoes(histerese.margemDb));
        }
        long intervalo = intervaloMedioDentroMs();
        long buraco = maiorIntervaloDentroMs();
        long permanencia = limitar(buraco * FATOR_DE_COBERTURA, PerfilDeCalibragem.Chave.PERMANENCIA_MS);
        int votos = intervalo <= 0L ? perfil.votosDeEntrada()
                : limitarArredondado(permanencia / intervalo, PerfilDeCalibragem.Chave.VOTOS_ENTRADA);
        long silencio = limitar(permanencia * FATOR_DE_COBERTURA, PerfilDeCalibragem.Chave.SILENCIO_MS);
        int piso = histerese.rssiSaida - PISO_ABAIXO_DA_SAIDA_DB;

        Map<PerfilDeCalibragem.Chave, Long> proposta = new TreeMap<PerfilDeCalibragem.Chave, Long>();
        proposta.put(PerfilDeCalibragem.Chave.RSSI_ENTRADA, Long.valueOf(histerese.rssiEntrada));
        proposta.put(PerfilDeCalibragem.Chave.RSSI_SAIDA, Long.valueOf(histerese.rssiSaida));
        proposta.put(PerfilDeCalibragem.Chave.RSSI_PISO, Long.valueOf((long) piso));
        proposta.put(PerfilDeCalibragem.Chave.PERMANENCIA_MS, Long.valueOf(permanencia));
        proposta.put(PerfilDeCalibragem.Chave.VOTOS_ENTRADA, Long.valueOf((long) votos));
        proposta.put(PerfilDeCalibragem.Chave.SILENCIO_MS, Long.valueOf(silencio));

        String furo = primeiroFuro(proposta);
        if (furo != null) {
            return SugestaoDePerfil.recusada(fonte, "a conta fechou, mas a escrita recusaria: " + furo,
                    medicoes(histerese.margemDb));
        }

        SugestaoDePerfil.Confiabilidade confianca = confiabilidade(histerese.margemDb, nuvensCruzadas());
        String motivo = "a " + fonte.nomeDeLoja() + " mediu " + dentro.size() + " amostras no ponto de presenca e "
                + fora.size() + " no de saida em " + (relogio.agoraMillis() - aberturaMs) + " ms: entram em "
                + histerese.rssiEntrada + " dBm, saem em " + histerese.rssiSaida + " dBm, com "
                + histerese.margemDb + " dB de folga. " + histerese.motivo
                + (estourouOEspaco ? " A sonda bateu no teto de amostras por marcador." : "");
        return SugestaoDePerfil.de(fonte, confianca, proposta, medicoes(histerese.margemDb), motivo);
    }

    /** As medidas num objeto so, para a tela mostrar de onde cada numero veio. */
    public SugestaoDePerfil.Medicoes medicoes(int margemDb) {
        long media = intervaloMedioDentroMs();
        long buraco = maiorIntervaloDentroMs();
        return SugestaoDePerfil.medir(dentro.size(), fora.size(), relogio.agoraMillis() - aberturaMs,
                media > 0L ? media : buraco, buraco, margemDb);
    }

    /** A conta que a sonda fez, sem o desenho de nenhum botao: serve para a tela e para a bancada. */
    public String resumo() {
        return "sonda " + fonte.chave() + " " + fase() + " dentro=" + dentro.size() + " fora=" + fora.size()
                + " janela=" + (relogio.agoraMillis() - aberturaMs) + "/" + janelaMs + "ms";
    }

    @Override
    public String toString() {
        return resumo();
    }

    // ------------------------------------------------------------------- a cerca da sugestao

    /**
     * O primeiro numero que a escrita recusaria, ou null quando a sugestao inteira passaria.
     *
     * O disco candidato e o perfil vigente por cima do qual as propostas vao entrando, para a ordem ser
     * conferida contra os vizinhos que a loja tem hoje -- e nao contra um arquivo imaginario.
     */
    private String primeiroFuro(Map<PerfilDeCalibragem.Chave, Long> proposta) {
        Map<String, String> candidato = perfil.paraChaves();
        for (Map.Entry<PerfilDeCalibragem.Chave, Long> entrada : proposta.entrySet()) {
            candidato.put(PerfilDeCalibragem.chaveDeDisco(fonte, entrada.getKey()),
                    String.valueOf(entrada.getValue().longValue()));
        }
        for (Map.Entry<PerfilDeCalibragem.Chave, Long> entrada : proposta.entrySet()) {
            AceitacaoDeCalibragem aceite = PerfilDeCalibragem.validar(fonte, entrada.getKey(), candidato,
                    String.valueOf(entrada.getValue().longValue()));
            if (!aceite.aceita()) {
                return aceite.motivo();
            }
        }
        return null;
    }

    private SugestaoDePerfil.Confiabilidade confiabilidade(int margemDb, boolean nuvensSeCruzam) {
        if (margemDb < SintoniaRssi.MARGEM_MINIMA_DB) {
            return SugestaoDePerfil.Confiabilidade.RECUSADA;
        }
        if (nuvensSeCruzam) {
            return SugestaoDePerfil.Confiabilidade.APERTADA;
        }
        boolean amostrasDeSobra = dentro.size() >= 2 * minimoDeAmostras && fora.size() >= 2 * minimoDeAmostras;
        if (margemDb >= SintoniaRssi.MARGEM_CONFORTAVEL_DB && amostrasDeSobra) {
            return SugestaoDePerfil.Confiabilidade.ALTA;
        }
        return SugestaoDePerfil.Confiabilidade.RASOADA;
    }

    private static long limitar(long valor, PerfilDeCalibragem.Chave chave) {
        if (valor < chave.minimo()) {
            return chave.minimo();
        }
        return valor > chave.maximo() ? chave.maximo() : valor;
    }

    private static int limitarArredondado(long valor, PerfilDeCalibragem.Chave chave) {
        long arredondado = Math.round((double) valor);
        return (int) limitar(arredondado < chave.minimo() ? chave.minimo() : arredondado, chave);
    }

    private static int[] vetor(List<Integer> valores) {
        int[] saida = new int[valores.size()];
        for (int i = 0; i < saida.length; i++) {
            saida[i] = valores.get(i).intValue();
        }
        return saida;
    }

    private static int maximo(List<Integer> valores) {
        int maior = valores.get(0).intValue();
        for (int i = 1; i < valores.size(); i++) {
            int v = valores.get(i).intValue();
            if (v > maior) {
                maior = v;
            }
        }
        return maior;
    }

    private static int minimo(List<Integer> valores) {
        int menor = valores.get(0).intValue();
        for (int i = 1; i < valores.size(); i++) {
            int v = valores.get(i).intValue();
            if (v < menor) {
                menor = v;
            }
        }
        return menor;
    }

    /** O resultado de abrir uma sondagem: a sonda, ou a frase que diz por que nao ha sonda. */
    public static final class Abertura {
        private final SondaDeRuidoAmbiente sonda;
        private final String motivo;

        private Abertura(SondaDeRuidoAmbiente sonda, String motivo) {
            this.sonda = sonda;
            this.motivo = motivo;
        }

        static Abertura ok(SondaDeRuidoAmbiente sonda) {
            return new Abertura(sonda, null);
        }

        static Abertura recusa(String motivo) {
            return new Abertura(null, motivo);
        }

        /** A sonda aberta; null quando a fonte nao tem o que sondar. */
        public SondaDeRuidoAmbiente sonda() {
            return sonda;
        }

        public boolean abriu() {
            return sonda != null;
        }

        public String motivo() {
            return abriu() ? "sondagem aberta: leve a unidade aos dois pontos e espere a janela" : motivo;
        }

        @Override
        public String toString() {
            return abriu() ? "Abertura{ok " + sonda.resumo() + "}" : "Abertura{recusa " + motivo + "}";
        }
    }
}
