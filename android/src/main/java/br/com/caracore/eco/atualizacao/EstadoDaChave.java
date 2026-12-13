// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

/**
 * Por que o canal esta parado -- ou se ele esta pronto para conferir.
 *
 * Existe porque "sem chave" tinha quatro causas diferentes e todas
 * terminavam no mesmo silencio: linha vazia, texto que nao e base64, chave
 * que nao e Ed25519 e o aparelho cujo {@code KeyFactory} nao conhece o
 * algoritmo. A ultima nao e erro de digitacao de ninguem: e o piso do
 * aparelho, medido no AVD API 33 do validador em 06/12/2026, onde
 * {@code KeyFactory.getInstance("Ed25519")} lanca
 * {@code NoSuchAlgorithmException} com quatro provedores carregados. Sem nome,
 * o lojista e o suporte veem um canal que nunca fala e nao tem onde ler o
 * porque.
 *
 * O texto e o que a tela pode mostrar: curto, sem endereco de arquivo, sem
 * pedaco de chave e sem promessa de conserto.
 */
public enum EstadoDaChave {

    PRONTA("chave do canal: pronta"),
    AUSENTE("canal parado: este pacote nasceu sem chave publica"),
    FORA_DO_BASE64("canal parado: a chave publica colada nao e base64"),
    SEM_ED25519("canal parado: este Android nao fala Ed25519 nativo"),
    INVALIDA("canal parado: a chave publica colada nao e uma chave Ed25519 valida");

    private final String texto;

    EstadoDaChave(String texto) {
        this.texto = texto;
    }

    /** A linha que a tela de cobertura mostra. */
    public String paraExibir() {
        return texto;
    }

    /** A unica condicao em que a batida do canal pode abrir soquete. */
    public boolean permiteConferir() {
        return this == PRONTA;
    }
}
