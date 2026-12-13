// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dados;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import br.com.caracore.eco.dominio.Confianca;
import br.com.caracore.eco.dominio.Leitura;
import br.com.caracore.eco.dominio.Tecnologia;
import br.com.caracore.eco.dominio.TipoTransicao;
import br.com.caracore.eco.dominio.Transicao;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * O que o projector escreve quando o radio nao mediu nada.
 *
 * As duas colunas de sinal tem donos diferentes, e a casa mentia nas duas. `leitura.rssi` e NOT NULL
 * com guarda de faixa: gravar zero para nao perder a linha escrevia no arquivo a presenca mais forte
 * possivel -- 0 dBm passa na guarda e classifica como dentro do raio. `transicao.rssi_ultimo` e
 * anulavel, entao ali a ausencia tem de virar NULL, e nao um numero herdado da ultima amostra.
 */
public class ProjetorBancoRadioCruTest {

    @Test
    public void amostraSemMedidaNaoViraLinhaNoRadioCru() {
        Falso banco = new Falso();
        ProjetorBanco projetor = new ProjetorBanco(banco);

        projetor.gravarLeitura(Leitura.ble("T1", "SALAO", null, 1_000L, "sonda"));

        assertEquals("ausencia de medida nao e amostra: " + banco.execucoes, 0, banco.execucoes.size());
        assertEquals("e ela fica contada, nao silenciosa", 1L, projetor.totalDeLeiturasSemSinal());
    }

    @Test
    public void amostraComMedidaEscreveONumeroQueOLeitorEntregou() {
        Falso banco = new Falso();
        ProjetorBanco projetor = new ProjetorBanco(banco);

        projetor.gravarLeitura(Leitura.ble("T1", "SALAO", Integer.valueOf(-67), 1_000L, "sonda"));

        assertEquals(1, banco.execucoes.size());
        assertEquals("-67", coluna(banco.execucoes.get(0), "rssi"));
        assertEquals("a medida de verdade nao e uma ausencia contada", 0L,
                projetor.totalDeLeiturasSemSinal());
    }

    @Test
    public void decisaoSemMedidaEscreveNullNaColunaDeSinal() {
        Falso banco = new Falso();

        new ProjetorBanco(banco).transicao(Transicao.nenhuma("T1@SALAO", 1_000L, "radio mudo, nada medido"));

        assertEquals(1, banco.insercoes.size());
        assertEquals("NULL", coluna(banco.insercoes.get(0), "rssi_ultimo"));
    }

    @Test
    public void decisaoComMedidaEscreveODbmmDaUltimaAmostraDaSerie() {
        Falso banco = new Falso();
        Transicao medida = new Transicao("T1@SALAO", TipoTransicao.ENTRADA, 1_000L, 1_200L, Confianca.ALTA,
                "tres votos fortes", 3, 0, Integer.valueOf(-71), Tecnologia.BLE);

        new ProjetorBanco(banco).transicao(medida);

        assertEquals("-71", coluna(banco.insercoes.get(0), "rssi_ultimo"));
    }

    /**
     * A coluna pedida pelo nome, lida na posicao que o proprio INSERT declarou.
     *
     * Buscar {@code "NULL"} ou {@code "-71"} na frase inteira daria verde para o motivo em texto, que
     * tambem e coluna da mesma tabela -- e a prova deixaria de ser sobre o numero gravado no sinal.
     */
    private static String coluna(String sql, String nome) {
        int valores = sql.indexOf("VALUES");
        assertTrue("o SQL nao e um INSERT com VALUES: " + sql, valores >= 0);
        String[] colunas = separar(sql.substring(sql.indexOf('(') + 1, sql.indexOf(')')));
        String[] escritos = separar(sql.substring(sql.indexOf('(', valores) + 1, sql.lastIndexOf(')')));
        assertTrue("o INSERT tem " + escritos.length + " valores para " + colunas.length + " colunas: "
                + sql, escritos.length == colunas.length);
        for (int i = 0; i < colunas.length; i++) {
            if (colunas[i].trim().equals(nome)) {
                return escritos[i].trim();
            }
        }
        throw new AssertionError("a coluna " + nome + " nao esta na lista: " + sql);
    }

    /** Virgula de lista nao e virgula de texto: o que esta entre aspas simples conta como uma pea. */
    private static String[] separar(String trecho) {
        List<String> partes = new ArrayList<String>();
        StringBuilder atual = new StringBuilder();
        boolean dentro = false;
        for (int i = 0; i < trecho.length(); i++) {
            char c = trecho.charAt(i);
            if (c == '\'') {
                dentro = !dentro;
            }
            if (c == ',' && !dentro) {
                partes.add(atual.toString());
                atual.setLength(0);
            } else {
                atual.append(c);
            }
        }
        partes.add(atual.toString());
        return partes.toArray(new String[partes.size()]);
    }

    private static final class Falso implements Executor {
        final List<String> execucoes = new ArrayList<String>();
        final List<String> insercoes = new ArrayList<String>();

        @Override
        public void executar(String sql) {
            execucoes.add(sql);
        }

        @Override
        public long inserir(String sql) {
            insercoes.add(sql);
            return insercoes.size();
        }

        @Override
        public List<Fila> consultar(String sql) {
            throw new UnsupportedOperationException(sql);
        }

        @Override
        public void emTransacao(Runnable trabalho) {
            trabalho.run();
        }
    }
}
