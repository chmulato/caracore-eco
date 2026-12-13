// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * O conteudo do filtro de varredura que o celular vai registrar, escrito sem
 * nenhuma classe do Android.
 *
 * A decisao que este arquivo trava: o Eco so escuta anuncio do **servico proprio da
 * casa**, e a identidade que importa e o codigo da tag que vai dentro do anuncio --
 * nunca o endereco fisico do aparelho. Em {@code docs/00} isso esta escrito em prosa
 * (secao 6: "servico UUID propio, sem MAC de pessoa no caminho"); aqui vira tipo: nao
 * existe caminho no codigo para construir um criterio por endereco, entao nem escuta
 * geral nem filtro por MAC sao "proibidos por convencao" -- sao inexpressaveis. E o
 * mesmo truque de {@code OrdemDeInstalacao} e {@code PacoteValidado} no canal de
 * atualizacao: o que nao cabe no tipo nao acontece por distracao.
 *
 * O numero curto de 16 bits tambem e recusado: ele pertence a um registro publico
 * compartilhado de servicos, entao casa com qualquer anuncio daquele tipo e nao prova
 * que a pulseira e da loja. Servico proprio e de 128 bits.
 *
 * Sobre girar endereco, a transcricao esta na documentacao da plataforma lida em
 * 28/11/2026 (pagina "Bluetooth LE background operation",
 * https://developer.android.com/develop/connectivity/bluetooth/ble/background): o
 * CompanionDeviceManager tem "no support for non-bonded rotating MAC addresses", e para
 * tag que usa endereco privado rotativo (RPA) "you must bond with the device". Uma
 * pulseira de comanda nao se pareia, entao o unico identificador que sobrevive a rotacao
 * e o codigo que vai dentro do anuncio -- que e justamente a ancora da tabela `tag`. A
 * transcricao completa, com todas as URLs, esta em docs/02-tecnico.md, secao 4.7.
 *
 * O que este arquivo **nao** faz: nao chama a plataforma, nao decide cadencia (isso e
 * {@link ScanThrottleGuard}), nao deduplica leitura (isso e {@link DeduplicadorLeituras})
 * e nao abre sessao. O chamador planejado e o leitor BLE da onda 4; enquanto ele nao
 * existe, quem exercita esta guarda e a cartilha de testes.
 */
public final class FiltroDeVarredura {

    private static final String HEX = "0123456789ABCDEF";
    private static final String UUID_NULO = "00000000-0000-0000-0000-000000000000";

    /** Um criterio de varredura: o servico cujo anuncio vale ser colhido. */
    public static final class Criterio {

        public final String uuidServico;

        private Criterio(String uuidServico) {
            this.uuidServico = uuidServico;
        }

        @Override
        public String toString() {
            return "servico=" + uuidServico;
        }
    }

    private final List<Criterio> criterios;
    private final CatalogoTags catalogo;

    private FiltroDeVarredura(List<Criterio> criterios, CatalogoTags catalogo) {
        this.criterios = Collections.unmodifiableList(criterios);
        this.catalogo = catalogo;
    }

    /**
     * O filtro da casa: um servico proprio, e o catalogo de tags que da nome ao que
     * aparece. O catalogo pode estar vazio de proposito (loja que ainda nao cadastrou
     * nenhuma pulseira); nesse caso o filtro existe e manda ficar mudo.
     */
    public static FiltroDeVarredura porServicoProprio(String uuidServico, CatalogoTags catalogo) {
        if (catalogo == null) {
            throw new IllegalArgumentException("catalogo ausente: sem catalogo nao ha o que procurar,"
                    + " e escuta geral e justamente o que a casa recusou");
        }
        List<Criterio> lista = new ArrayList<Criterio>();
        lista.add(new Criterio(normalizarUuid(uuidServico)));
        return new FiltroDeVarredura(lista, catalogo);
    }

    /**
     * Aceita apenas o UUID de 128 bits na forma canonica 8-4-4-4-12, devolvido em
     * maiusculas. Recusa com motivo nomeado o UUID vazio, o nulo, o numero curto e
     * qualquer coisa com formato de endereco de aparelho.
     */
    public static String normalizarUuid(String bruto) {
        if (bruto == null || bruto.trim().isEmpty()) {
            throw new IllegalArgumentException("uuidServico vazio: sem servico proprio o filtro vira"
                    + " escuta geral de tudo que anuncia no recinto");
        }
        String limpo = bruto.trim().toUpperCase();
        if (limpo.indexOf(':') >= 0 || limpo.length() == 12 && soHexadecimal(limpo)) {
            throw new IllegalArgumentException("\"" + bruto.trim() + "\" tem formato de endereco de"
                    + " aparelho. " + ScanThrottleGuard.motivoParaNaoFiltrarPorEndereco());
        }
        if (UUID_NULO.equals(limpo)) {
            throw new IllegalArgumentException("\"" + bruto.trim() + "\" e o UUID nulo: alguem colou zero"
                    + " no lugar do servico da casa, e o filtro casaria com nada");
        }
        if (limpo.length() == 4 && soHexadecimal(limpo)) {
            throw new IllegalArgumentException("\"" + bruto.trim() + "\" e numero curto de 16 bits, que"
                    + " pertence ao registro publico compartilhado de servicos; o servico proprio da"
                    + " casa e de 128 bits");
        }
        if (!ehUuid128(limpo)) {
            throw new IllegalArgumentException("\"" + bruto.trim() + "\" nao e um UUID de 128 bits na forma"
                    + " canonica 8-4-4-4-12: forma errada nao casa com anuncio nenhum, e a tela fica"
                    + " cinza sem ninguem explicar o motivo");
        }
        return limpo;
    }

    private static boolean soHexadecimal(String v) {
        for (int i = 0; i < v.length(); i++) {
            if (HEX.indexOf(v.charAt(i)) < 0) {
                return false;
            }
        }
        return true;
    }

    private static boolean ehUuid128(String v) {
        if (v.length() != 36) {
            return false;
        }
        int[] grupos = { 8, 4, 4, 4, 12 };
        int cursor = 0;
        for (int g = 0; g < grupos.length; g++) {
            if (g > 0) {
                if (v.charAt(cursor) != '-') {
                    return false;
                }
                cursor++;
            }
            for (int i = 0; i < grupos[g]; i++) {
                if (HEX.indexOf(v.charAt(cursor + i)) < 0) {
                    return false;
                }
            }
            cursor += grupos[g];
        }
        return cursor == v.length();
    }

    /** Os criterios que iriam para a plataforma: hoje, sempre um so. */
    public List<Criterio> criterios() {
        return criterios;
    }

    public String uuidServico() {
        return criterios.get(0).uuidServico;
    }

    public int tamanho() {
        return criterios.size();
    }

    /** Quantas tags ativas o catalogo tem para dar nome ao que aparecer. */
    public int tagsProcuradas() {
        int ativas = 0;
        for (CatalogoTags.Registro r : catalogo.listar()) {
            if (r.ativo) {
                ativas++;
            }
        }
        return ativas;
    }

    /**
     * Loja sem nenhuma tag ativa cadastrada: o certo e nao escutar. Varredura sem nada
     * para procurar e bateria gasta a toa, e a casa ja decidiu que tag fora do catalogo
     * nao vira visita.
     */
    public boolean deveFicarMudo() {
        return tagsProcuradas() == 0;
    }

    /**
     * Sempre falso, e assim por construcao: nao existe criterio de endereco neste tipo.
     * A tela e a auditoria conferem isto sem ler uma linha de codigo de plataforma.
     */
    public boolean dependeDeEnderecoFisico() {
        return false;
    }

    /** Linha curta para log e para a tela de diagnostico. */
    public String resumo() {
        return "varre so o servico " + uuidServico() + " e da nome pelas " + tagsProcuradas()
                + " tag(s) ativa(s) do catalogo"
                + (deveFicarMudo() ? " -- sem tag ativa, o Eco fica mudo de proposito" : "");
    }
}
