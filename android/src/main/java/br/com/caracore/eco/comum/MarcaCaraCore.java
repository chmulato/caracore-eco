// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.comum;

/**
 * As palavras da casa, escritas uma vez.
 *
 * A marca aparece em tres lugares validados por gente diferente: a faixa de
 * novidade da tela operacional, o rodape dessa mesma tela e o cartao de convite
 * da linha Cara Core. Se cada um escrever "Cara Core" do seu jeito, a
 * divergencia nao e estetica: quem abre o aplicativo le um nome, quem abre a
 * pagina da loja le outro, e o suporte passa a responder por dois produtos. Este
 * arquivo e o unico lugar do codigo de producao onde esses nomes sao digitados;
 * as classes de tela copiam daqui.
 *
 * O que isto **nao** e: uma lista de hosts (no canal isso e {@code FichaDaLoja},
 * no convite e {@link ConviteDaCasa}), nem um dono de endereco de internet, nem
 * um catalogo de produtos. Os nomes longos das duas frentes da linha CSO estao
 * aqui porque a decisao medida da casa (docs/00, secao 12.8, decisao 2 de
 * 28/11/2026) fixou essa grafia, e nao porque esta classe conheca o CSO: nenhuma
 * frase daqui afirma o que o CSO faz, entrega ou custa.
 *
 * Grafia: arquivo de codigo em ASCII, sem acento (convencao da casa, BUILD.md
 * secao 9). A vitrine publicada em `docs/index.html`, que e prosa de loja, escreve
 * "Gestao" com til; este arquivo escreve "Gestao" sem. A cartilha do convite
 * confere as duas frentes ignorando a diferenca de acento, para que o cartao do
 * aplicativo nao invente marca nem perca o nome que o visitante ve no clique.
 */
public final class MarcaCaraCore {

    /** Razao social como o lojista le no rodape. Pinada pela cartilha do aviso. */
    public static final String RAZAO_SOCIAL = "Cara Core Informatica";

    /** Nome curto do produto que esta rodando neste aparelho. */
    public static final String PRODUTO_ECO = "CaraCore Eco";

    /** A linha a que o convite pertence, sem prometer nenhuma contratacao. */
    public static final String LINHA_CSO = "CaraCore CSO";

    /** Nome longo da primeira frente, como a pagina de disponibilidade se apresenta. */
    public static final String CSO_FROTAS = "CaraCore CSO Gestao de Frotas";

    /** Nome longo da segunda frente. */
    public static final String CSO_TRANSPORTES = "CaraCore CSO Gestao de Transportes";

    /**
     * Como a casa se assina na tela: marca e produto no travessao simples que o
     * rodape ja usava. Devolver a string pronta e o que impede cada widget de
     * inventar a ordem dos dois nomes.
     */
    public static String assinatura() {
        return RAZAO_SOCIAL + " - " + PRODUTO_ECO;
    }

    /**
     * Verdadeiro quando o texto comeca com um dos nomes da casa. Serve para a
     * tela conferir que quem escreveu o rotulo foi este codigo, e nao um texto
     * colado de fora: marca nao e campo editavel.
     */
    public static boolean comecaComNomeDaCasa(String texto) {
        if (texto == null) {
            return false;
        }
        return texto.startsWith(RAZAO_SOCIAL)
                || texto.startsWith(PRODUTO_ECO)
                || texto.startsWith(LINHA_CSO);
    }

    private MarcaCaraCore() {
    }
}
