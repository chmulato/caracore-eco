// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.comum;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * O cartao de convite da casa: o que ele pode escrever, quando ele cabe na tela e
 * para onde o botao aponta.
 *
 * Esta classe existe pela mesma razao da {@code AvisoDeNovidade}: a frase que o
 * lojista le nao pode nascer dentro de um `TextView` daqui a dois anos. O convite
 * tem de cumprir tres promessas que se contrariam, e nenhuma delas e visivel num
 * layout:
 *
 * 1. **apresentar o Eco** sem prometer o que a bancada ainda nao assinou. As tres
 *    linhas de {@link #oQueOEcoFaz()} sao o contrato visual ja medido no
 *    instrumento de histerese (motor verde na bancada). O historico persistido nao
 *    entra aqui enquanto {@code validar-camada-dados.bat} estiver vermelho: a tela
 *    nao pode escrever o que o instrumento ainda recusa;
 * 2. **divulgar a linha CSO com as palavras da pagina do CSO**, e nao com as
 *    palavras que a diretriz de trabalho usou por dentro. Selos, ressalvas e a
 *    data alvo vem da leitura medida das superficies publicas
 *    (`disponibilidade.html` e as duas raizes), registrada em docs/00 secao 12.8 e
 *    amarrada as caixas V-39..V-45. {@link #prometeArquivo()} e false por
 *    construcao: o cartao nao diz "baixe", nao diz "instale" e nao transforma a
 *    data em entrega;
 * 3. **nao obstruir a operacao em tempo real**: {@link #eModal()} e false, o
 *    cartao e um bloco dentro da tela que ja existe, e {@link #alternar(Estado)}
 *    devolve um estado em que so a linha do convite resta, sem endereco e sem
 *    botao. Recolhido nao e desligado: a pessoa continua vendo que a casa tem
 *    outras frentes, e a leitura local ocupa o espaco de volta.
 *
 * Independencia e regra de codigo, nao de boa vontade (docs/00 secao 8, caixa
 * V-41): esta classe nao importa nada de {@code atualizacao}, {@code dados},
 * {@code dominio} nem de nenhum outro produto da casa, nao abre soquete e nao le
 * configuracao. Por isso {@link #requerInternet()} e false: o cartao renderiza
 * inteiro com o aviao em modo airplane, e a unica maneira de descobrir que nao ha
 * rede e a pessoa tocar no botao e o navegador nao voltar nada. O contorno desse
 * caso esta em {@link #textoDaFalha(Falha)} e e o mesmo caso do aparelho sem
 * navegador instalado: a casa nao instala nada por cima, nao mostra erro
 * assustador e nao perde a leitura local.
 *
 * O que esta classe **nao** faz: nao calcula cor de setor (a tabela de
 * {@link #painelDeCores()} e legenda, e a conta que escolhe a cor e outra onda,
 * registrada como {@code CorEco} em docs/00 secao 9.1); nao persiste o estado
 * recolhido (decisao de armazenamento e da onda das telas, e nenhuma chave de
 * {@code config} e inventada aqui); nao conhece Android (nem {@code View}, nem
 * {@code Intent}, nem {@code PackageManager}); e nao consulta, autentica ou fala
 * de preco do CSO.
 */
public final class ConviteDaCasa {

    /** As duas frentes que o cartao apresenta. Uma terceira entrada e decisao nova. */
    public enum Frente {
        FROTAS, TRANSPORTES
    }

    /** Estado visivel do cartao. RECOLHIDO conserva a linha do convite. */
    public enum Estado {
        ABERTO, RECOLHIDO
    }

    /**
     * O que o toque pode devolver. So o que o codigo de verdade observa: o
     * Android lanca {@code ActivityNotFoundException} quando nao ha navegador.
     * "Sem internet" nao esta aqui porque esta classe nao sabe se ha rede, e o
     * cartao nao depende dela para existir: um status de rede inventado aqui
     * viraria spinners e mensagens que ninguem conferiu.
     */
    public enum Falha {
        NENHUMA, SEM_NAVEGADOR
    }

    /** Nome curto do Eco na linha do convite, copiado da marca. */
    private static final String ECO = MarcaCaraCore.PRODUTO_ECO;

    /** Rotulo unico dos dois botoes. Um rotulo por frente seria duas acoes diferentes. */
    public static final String ROTULO_DO_BOTAO = "Abrir no navegador";

    /** Rotulo do controle de recolhimento quando o cartao esta aberto. */
    public static final String ROTULO_PARA_OCULTAR = "Ocultar convite";

    /** Rotulo do controle de recolhimento quando o cartao esta recolhido. */
    public static final String ROTULO_PARA_MOSTRAR = "Mostrar convite";

    /**
     * Unico endereco que o cartao escreve para a Frotas: a pagina publicada da
     * linha, medida 200 em 28/11/2026 (docs/00, V-39).
     */
    static final String ENDERECO_FROTAS = "https://cso.caracore.com.br/";

    /**
     * Unico endereco que o cartao escreve para o Transportes. E a pagina de
     * disponibilidade, e nao a raiz do produto, porque e ela quem da a palavra
     * sobre o que ja existe e sobre o que ainda nao ha arquivo.
     */
    static final String ENDERECO_TRANSPORTES =
            "https://cso-transp.caracore.com.br/disponibilidade.html";

    private ConviteDaCasa() {
    }

    /** Titulo do bloco do Eco. Toda frase daqui comeca pelo que a pessoa pode fazer. */
    public static String titulo() {
        return "O que o " + ECO + " permite no aparelho";
    }

    /** Titulo do bloco da linha CSO, com o nome longo da linha. */
    public static String tituloDaLinha() {
        return "As outras frentes da casa: " + MarcaCaraCore.LINHA_CSO;
    }

    /**
     * A linha que sobra quando o cartao esta recolhido, e a primeira linha quando
     * esta aberto. Nao tem endereco, nao tem numero e nao tem promessa: e o
     * convite, nao o panfleto.
     */
    public static String linhaDoConvite() {
        return ECO + " roda no aparelho da casa, e a casa tem duas outras frentes no navegador: "
                + "gestao de frotas e gestao de transportes.";
    }

    /**
     * O que o Eco permite na tela, em tres linhas, na ordem em que a pessoa usa.
     * A lista e o contrato do painel operacional medido na bancada: leitura local
     * de fluxo e presenca, residencia contra o limite do turno, e o painel de
     * quatro cores sem popup.
     */
    public static List<String> oQueOEcoFaz() {
        List<String> linhas = new ArrayList<String>();
        linhas.add("Le o fluxo e a presenca no recinto sem depender de internet.");
        linhas.add("Compara o tempo de residencia de cada setor com o limite do turno.");
        linhas.add("Mostra o painel de quatro cores na propria tela de operacao.");
        return Collections.unmodifiableList(linhas);
    }

    /**
     * A ressalva que a casa assume em voz alta, na frente do lojista, antes de
     * qualquer cor aparecer: aparelho bloqueado ou em standby, radio sem amostra,
     * permissao negada e servico em economia extrema de bateria viram o quarto
     * estado do painel, e nao um numero. Frase-amarra da regra 4 de docs/00.
     */
    public static String limitacaoDeAparelho() {
        return "Aparelho bloqueado ou em standby, radio sem amostra, permissao negada ou "
                + "economia extrema de bateria nao sao problema do caixa: a tela fica cinza "
                + "e pede confirmacao, em vez de inventar um numero.";
    }

    /** Os quatro nomes do painel, na ordem em que aparecem na legenda. */
    public static List<String> nomesDasCores() {
        List<String> nomes = new ArrayList<String>();
        nomes.add("Verde");
        nomes.add("Amarelo");
        nomes.add("Vermelho");
        nomes.add("Cinza");
        return Collections.unmodifiableList(nomes);
    }

    /**
     * A legenda fixa das quatro cores, na mesma ordem de {@link #nomesDasCores()}.
     * Os tres numeros (80, 100, 130) sao os limiares de {@code NivelAlerta}
     * (AVISO, CRITICO, EXTREMO) escritos como texto, e a cartilha confere os tres
     * um por um contra o enum: se o limiar mudar no dominio, a legenda do cartao
     * fica vermelha antes de virar tela.
     *
     * A quarta linha carrega as duas guardas da casa: o neutro de qualidade
     * **nao e vermelho** (docs/00 secao 9.2) e **nunca aparece como verde**.
     */
    public static List<String> painelDeCores() {
        List<String> linhas = new ArrayList<String>();
        linhas.add("Verde: fluxo e residencia abaixo de 80 % do limite do turno.");
        linhas.add("Amarelo: pre-alarme entre 80 % e 100 % do limite. Liberar unidade, abrir fila, "
                + "liberar saida lateral.");
        linhas.add("Vermelho: limite do turno excedido (100 % ou mais). Acima de 130 % e o mesmo "
                + "vermelho, muito acima do limite.");
        linhas.add("Cinza: o numero ainda nao esta pronto para ser lido. Nao e vermelho, "
                + "e nunca aparece como verde.");
        return Collections.unmodifiableList(linhas);
    }

    /** A frase que amarra a independencia do Eco, medida na vitrine (V-41). */
    public static String linhaDeIndependencia() {
        return ECO + " nao exige conta, chave de servico nem contratacao da linha CSO para operar. "
                + "Usar o CSO hoje nao inclui " + ECO + ", e " + ECO + " nao inclui o CSO.";
    }

    /** As duas frentes na ordem do cartao: primeiro o que ja esta no ar. */
    public static List<Frente> frentes() {
        List<Frente> lista = new ArrayList<Frente>();
        lista.add(Frente.FROTAS);
        lista.add(Frente.TRANSPORTES);
        return Collections.unmodifiableList(lista);
    }

    /** Chave curta para o registro do aparelho: nunca o nome longo com espaco. */
    public static String chaveDa(Frente frente) {
        if (frente == null) {
            throw new RecusaConvite("frente nula nao tem chave", "frente");
        }
        return frente == Frente.FROTAS ? "frotas" : "transportes";
    }

    /** Nome longo da frente, como a pagina de disponibilidade do CSO se apresenta. */
    public static String nomeDa(Frente frente) {
        if (frente == null) {
            throw new RecusaConvite("frente nula nao tem nome", "frente");
        }
        return frente == Frente.FROTAS ? MarcaCaraCore.CSO_FROTAS : MarcaCaraCore.CSO_TRANSPORTES;
    }

    /**
     * O selo de status, copiado do rotulo que a casa publica. "Lancamento final"
     * nao e vocabulario da linha: a pagina escreve "em desenvolvimento" com alvo
     * em 08/11/2028, e a decisao do dono (docs/00 secao 12.8, item 1) e seguir a
     * superficie publicada, nao o termo interno de canal.
     */
    public static String seloDa(Frente frente) {
        if (frente == null) {
            throw new RecusaConvite("frente nula nao tem selo", "frente");
        }
        return frente == Frente.FROTAS
                ? "Disponivel - em producao"
                : "Em desenvolvimento - alvo 08/11/2028";
    }

    /**
     * O que a frente **nao** faz, com as palavras da pagina do CSO (V-40). Escrever
     * so o lado bom transformaria o convite em propaganda, e o lojista descobriria
     * a ausencia de nota fiscal, de rastreador e de arquivo no balcao.
     */
    public static String ressalvaDa(Frente frente) {
        if (frente == null) {
            throw new RecusaConvite("frente nula nao tem ressalva", "frente");
        }
        return frente == Frente.FROTAS
                ? "Inventario de veiculos, abastecimento, manutencao e qualidade operacional, "
                        + "no navegador, sem instalar nada. A pagina da casa diz o que ele nao faz: "
                        + "nao emite nota fiscal e nao e rastreador."
                : "Operacao de transportes, com localizacao pelo celular do motorista (a casa "
                        + "chama isso de Virtual Tracker). A pagina de disponibilidade do CSO e "
                        + "literal: nao ha arquivo publico agora, e a data nao libera a entrega "
                        + "sozinha.";
    }

    /** O endereco oficial da frente. Lista fechada: nao ha endereco vindo de configuracao. */
    public static String enderecoOficial(Frente frente) {
        if (frente == null) {
            throw new RecusaConvite("frente nula nao tem endereco", "frente");
        }
        return frente == Frente.FROTAS ? ENDERECO_FROTAS : ENDERECO_TRANSPORTES;
    }

    /** Verdadeiro quando o endereco e um dos dois que esta classe pinou, letra por letra. */
    public static boolean ehEnderecoDaCasa(String url) {
        return ENDERECO_FROTAS.equals(url) || ENDERECO_TRANSPORTES.equals(url);
    }

    /**
     * Guarda do endereco que a tela vai abrir. So os dois enderecos pinados passam,
     * e a recusa diz o esperado, porque quem publica precisa saber o que corrigir.
     *
     * Esta guarda existe por um caso concreto: o host que comeca com o nome da casa
     * e termina em outra coisa (`cso.caracore.com.br.promo.example`) passa em
     * qualquer leitura de "comeca com", e um `http` no lugar do `https` abre a
     * pagina certa pela janela errada. Comparar a string inteira e o unico teste
     * que os dois nao passam. A regra e da {@code FichaDaLoja} do canal, aplicada
     * ao convite.
     */
    public static String ancorarNaCasa(String url) {
        if (url == null || url.length() == 0) {
            throw new RecusaConvite("endereco vazio nao e aberto no navegador", "url");
        }
        if (!ehEnderecoDaCasa(url)) {
            throw new RecusaConvite("endereco fora dos dois da casa; esperado "
                    + ENDERECO_FROTAS + " ou " + ENDERECO_TRANSPORTES, "url");
        }
        return url;
    }

    /** As quatro linhas de uma frente, na ordem em que a tela as escreve. */
    public static List<String> blocoDa(Frente frente) {
        List<String> bloco = new ArrayList<String>();
        bloco.add(nomeDa(frente));
        bloco.add(seloDa(frente));
        bloco.add(ressalvaDa(frente));
        bloco.add(enderecoOficial(frente));
        return Collections.unmodifiableList(bloco);
    }

    /**
     * O corpo do cartao: tudo o que aparece abaixo da linha do convite. Recolhido
     * e uma lista vazia, e e por isso que o widget pode ir a `GONE` sem que a tela
     * perca a unica frase que continua comunicando.
     */
    public static List<String> linhasDoCorpo(Estado estado) {
        if (estado == null) {
            throw new RecusaConvite("estado nulo nao tem corpo", "estado");
        }
        List<String> corpo = new ArrayList<String>();
        if (estado == Estado.RECOLHIDO) {
            return Collections.unmodifiableList(corpo);
        }
        corpo.add(titulo());
        corpo.addAll(oQueOEcoFaz());
        corpo.add(limitacaoDeAparelho());
        corpo.addAll(painelDeCores());
        corpo.add(tituloDaLinha());
        corpo.add(linhaDeIndependencia());
        for (Frente frente : frentes()) {
            corpo.addAll(blocoDa(frente));
        }
        return Collections.unmodifiableList(corpo);
    }

    /**
     * O que a tela mostra, no estado pedido: a linha do convite e, abaixo dela, o
     * {@link #linhasDoCorpo(Estado)}. Recolhido e exatamente uma linha; aberto e
     * ela mais o bloco do Eco, a limitacao do aparelho, o painel de cores, a frase
     * de independencia e os dois blocos da linha CSO.
     */
    public static List<String> linhasVisiveis(Estado estado) {
        List<String> linhas = new ArrayList<String>();
        linhas.add(linhaDoConvite());
        linhas.addAll(linhasDoCorpo(estado));
        return Collections.unmodifiableList(linhas);
    }

    /** Abrir vira recolher, recolher vira abrir. Duas vezes o mesmo toque nao anda dois passos. */
    public static Estado alternar(Estado estado) {
        if (estado == null) {
            throw new RecusaConvite("estado nulo nao alterna", "estado");
        }
        return estado == Estado.ABERTO ? Estado.RECOLHIDO : Estado.ABERTO;
    }

    /**
     * Estado na primeira vez que a tela abre: recolhido. Decisao registrada em
     * 28/11/2026 porque a tela do Eco e operacional, e um cartao aberto por padrao
     * empurraria o painel de cores para baixo no aparelho de 5 polegadas do caixa.
     * A linha do convite continua la, entao recolher nao e esconder: e deixar a
     * pessoa escolher a hora de ler. Persistir a escolha nao e deste codigo (a
     * onda das telas decide onde o estado mora, e nenhuma chave de {@code config}
     * e inventada aqui).
     */
    public static Estado estadoInicial() {
        return Estado.RECOLHIDO;
    }

    /** So ha botao com o cartao aberto: recolhido nao deixa a pessoa tocar no que nao ve. */
    public static boolean ofereceAcao(Estado estado) {
        return estado == Estado.ABERTO;
    }

    /** Rotulo do controle de recolhimento no estado pedido. */
    public static String rotuloDoRecolher(Estado estado) {
        if (estado == null) {
            throw new RecusaConvite("estado nulo nao tem rotulo", "estado");
        }
        return estado == Estado.ABERTO ? ROTULO_PARA_OCULTAR : ROTULO_PARA_MOSTRAR;
    }

    /**
     * O aviso de tela quando o toque nao virou pagina. Em linguagem de loja, com a
     * acao ao alcance da pessoa, e sem culpar quem nao instalou navegador: o
     * convite continua valido e o endereco fica dito.
     */
    public static String textoDaFalha(Falha falha) {
        if (falha == null) {
            return "";
        }
        if (falha == Falha.SEM_NAVEGADOR) {
            return "Sem navegador neste aparelho, o convite continua valido: abra o endereco da "
                    + "casa em outro aparelho ou no computador. Nada da sua operacao foi perdido.";
        }
        return "";
    }

    /**
     * Linha do registro do aparelho. Nunca afirma que a pagina abriu, carregou ou
     * baixou alguma coisa: o que este codigo sabe e que o pedido foi entregue ao
     * sistema, ou que o sistema nao tinha navegador. Registrar "aberto" seria
     * mentir sobre a janela de outra pessoa.
     */
    public static String paraLog(Frente frente, Falha falha) {
        if (frente == null) {
            throw new RecusaConvite("frente nula nao vai para o log", "frente");
        }
        String chave = chaveDa(frente);
        if (falha == Falha.SEM_NAVEGADOR) {
            return "convite[" + chave + "] pedido de abertura devolvido: sem navegador instalado";
        }
        return "convite[" + chave + "] pedido de abertura entregue ao sistema";
    }

    /** O convite nunca e modal: por construcao, e a primeira guarda testada. */
    public static boolean eModal() {
        return false;
    }

    /** Nada do cartao depende de rede para renderizar, e o cartao nao consulta nada. */
    public static boolean requerInternet() {
        return false;
    }

    /** Nenhuma linha do cartao promete arquivo, download ou instalacao das frentes. */
    public static boolean prometeArquivo() {
        return false;
    }

    /**
     * Abrir uma pagina no navegador do aparelho nao pede permissao nenhuma no
     * Android (o `ACTION_VIEW` e intent normal), e por isso o convite entra agora,
     * antes de qualquer decisao de privacidade da onda das telas.
     */
    public static boolean precisaDePermissao() {
        return false;
    }
}
