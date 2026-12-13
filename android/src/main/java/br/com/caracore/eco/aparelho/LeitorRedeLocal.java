// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import java.io.IOException;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A escuta de rede dentro do ciclo de operacao do app.
 *
 * Em linguagem de balcao: a cada amostra o aparelho da loja fica um pouco de orelha
 * no barracao Wi-Fi e anota quais enderecos se anunciaram sozinhos. O celular da loja
 * nunca aparece na propria conta, e o que ele nao conseguiu ouvir nao vira zero no
 * relatorio - vira uma frase dizendo que a escuta nao aconteceu.
 *
 * Este arquivo nao importa nada do Android de proposito: a janela de escuta e o
 * endereco proprio entram por {@link EscutaDeAnuncios} e {@link EnderecosProprios},
 * entao a cartilha do aparelho (ferramentas/rodar-testes-unitarios.bat) consegue
 * provar a contagem sem radio e sem aparelho na mao.
 */
public final class LeitorRedeLocal {

    /**
     * Janela de escuta por amostra. Cinco segundos cobrem o intervalo tipico de
     * anuncio periodico do mDNS sem segurar o radio acordado mais do que o necessario
     * entre uma amostra e outra da batida do turno.
     */
    public static final long JANELA_PADRAO_MS = 5_000L;

    /** O que uma passada devolve: se a escuta houve, e o que ela viu. */
    public static final class Resultado {

        private final boolean escutou;
        private final List<String> aparelhos;
        private final String estado;

        private Resultado(boolean escutou, List<String> aparelhos, String estado) {
            this.escutou = escutou;
            this.aparelhos = aparelhos;
            this.estado = estado;
        }

        /** false significa "a escuta nao aconteceu", e jamais "a loja estava vazia". */
        public boolean escutou() {
            return escutou;
        }

        /** Enderecos distintos, sem o do proprio aparelho; vazia quando nada se anunciou. */
        public List<String> aparelhos() {
            return aparelhos;
        }

        /** Linha pronta para a tela: o que a escuta viu, ou por que ela nao viu. */
        public String estado() {
            return estado;
        }
    }

    /** Leitura dos enderecos da propria maquina; entra por parametro para o teste ser deterministico. */
    public interface EnderecosProprios {

        Set<String> ler() throws IOException;
    }

    /** Os enderecos do aparelho pela API padrao do Java: nada specifico do Android aqui. */
    public static final class DaPlataforma implements EnderecosProprios {

        @Override
        public Set<String> ler() throws IOException {
            Set<String> meus = new LinkedHashSet<String>();
            for (NetworkInterface placa : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (placa == null || !placa.isUp() || placa.isLoopback()) {
                    continue;
                }
                for (InetAddress endereco : Collections.list(placa.getInetAddresses())) {
                    if (endereco != null && !endereco.isLoopbackAddress()) {
                        meus.add(endereco.getHostAddress());
                    }
                }
            }
            return meus;
        }
    }

    static final String ESTADO_INICIAL = "Escuta local da rede ainda nao comecou";
    static final String ESTADO_SEM_ENDERECO_PROPRIO =
            "Wi-Fi indisponivel: o Android nao revelou o endereco do proprio aparelho";

    private final EscutaDeAnuncios escuta;
    private final EnderecosProprios proprios;
    private final long janelaMs;

    private volatile String ultimoEstado = ESTADO_INICIAL;
    private volatile boolean escutaOk;

    public LeitorRedeLocal(EscutaDeAnuncios escuta) {
        this(escuta, new DaPlataforma(), JANELA_PADRAO_MS);
    }

    public LeitorRedeLocal(EscutaDeAnuncios escuta, EnderecosProprios proprios, long janelaMs) {
        if (escuta == null) {
            throw new IllegalArgumentException("a escuta de anuncios e obrigatoria");
        }
        if (proprios == null) {
            throw new IllegalArgumentException("a leitura dos enderecos proprios e obrigatoria");
        }
        if (janelaMs <= 0L) {
            throw new IllegalArgumentException("a janela de escuta deve ser positiva");
        }
        this.escuta = escuta;
        this.proprios = proprios;
        this.janelaMs = janelaMs;
    }

    /**
     * Uma passada da escuta. Nao grava nada e nao decide sessao: devolve os aparelhos
     * vistos e a frase do estado, e quem converte isso em presenca, fluxo e permanencia
     * e {@link OperacaoLocal#registrarEstacoesWifi(List, long)} pelo observador de rede.
     */
    public Resultado varrer() {
        Set<String> meus;
        try {
            meus = proprios.ler();
        } catch (IOException recusa) {
            return indisponivel(ESTADO_SEM_ENDERECO_PROPRIO);
        } catch (RuntimeException falhaNaPlataforma) {
            return indisponivel(estadoDoMotivo(EscutaDeAnuncios.Motivo.ESCUTA_FALHOU_INESPERADA));
        }
        if (meus == null) {
            return indisponivel(ESTADO_SEM_ENDERECO_PROPRIO);
        }
        List<String> vistos;
        try {
            vistos = escuta.anunciar(janelaMs);
        } catch (EscutaDeAnuncios.Indisponivel recusa) {
            return indisponivel(estadoDoMotivo(recusa.motivo()));
        } catch (IOException recusa) {
            return indisponivel(estadoDoMotivo(EscutaDeAnuncios.Motivo.FALHA_DE_REDE));
        } catch (RuntimeException falhaNaoEsperada) {
            // Toda janela tem de deixar registro. Sem este braco, uma excecao de
            // plataforma escapava sem tocar em escutaOk nem em ultimoEstado: a frase
            // da janela boa anterior seguia valendo e a tela dizia "ativo" em cima de
            // um leitor que ja tinha morrido.
            return indisponivel(estadoDoMotivo(EscutaDeAnuncios.Motivo.ESCUTA_FALHOU_INESPERADA));
        }
        Set<String> aparelhos = new LinkedHashSet<String>();
        if (vistos != null) {
            for (String origem : vistos) {
                if (origem == null || origem.trim().isEmpty() || meus.contains(origem.trim())) {
                    continue;
                }
                aparelhos.add(origem.trim());
            }
        }
        List<String> ordem = new ArrayList<String>(aparelhos);
        String estado = ordem.isEmpty()
                ? "Escuta local ativa; nenhum aparelho se anunciou na ultima amostra"
                : "Escuta local ativa; " + ordem.size() + " aparelho(s) na ultima amostra";
        ultimoEstado = estado;
        escutaOk = true;
        return new Resultado(true, ordem, estado);
    }

    /** true quando a ultima janela pedida de escuta aconteceu, mesmo sem aparelho algum. */
    public boolean escutaAtiva() {
        return escutaOk;
    }

    /**
     * true quando pelo menos uma janela ja foi tentada desde a abertura. Serve para a
     * tela nao chamar de "falha" o aparelho onde ninguem abriu a fonte de rede ainda:
     * sem janela tentada nao ha o que ter recusado.
     */
    public boolean algumaJanelaExecutada() {
        return !ESTADO_INICIAL.equals(ultimoEstado);
    }

    /** A ultima frase da escuta, para a tela ler sem bloquear o fio do radio. */
    public String estadoParaExibir() {
        return ultimoEstado;
    }

    private Resultado indisponivel(String estado) {
        ultimoEstado = estado;
        escutaOk = false;
        return new Resultado(false, new ArrayList<String>(), estado);
    }

    static String estadoDoMotivo(EscutaDeAnuncios.Motivo motivo) {
        if (motivo == EscutaDeAnuncios.Motivo.RADIO_DESLIGADO) {
            return "Wi-Fi indisponivel: o radio esta desligado";
        }
        if (motivo == EscutaDeAnuncios.Motivo.SEM_CONEXAO_WIFI) {
            return "Wi-Fi indisponivel: a conexao ativa nao e Wi-Fi";
        }
        if (motivo == EscutaDeAnuncios.Motivo.RECUSADA_PELO_SISTEMA) {
            return "Wi-Fi indisponivel: o Android recusou a escuta do segmento local";
        }
        if (motivo == EscutaDeAnuncios.Motivo.ESCUTA_FALHOU_INESPERADA) {
            return "Wi-Fi indisponivel: a escuta do segmento local falhou de forma inesperada";
        }
        return "Wi-Fi indisponivel: a escuta do segmento local falhou";
    }
}
