// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/**
 * A cartilha da saida de um ciclo de vida do aparelho.
 *
 * O que estas linhas travam e a ordem que importa quando o Android chama o
 * encerramento do servico de leitura -- inclusive quando esta matando o processo:
 * gravar o que ficou aberto primeiro, e soltar o radio, o receptor e a notificacao
 * sempre, mesmo quando gravar falhou. Escrito em linha reta, uma falha na gravacao
 * impedia todas as solturas; aqui cada passo e conferido separadamente.
 *
 * O que nao e provado aqui: que o servico chame isto nesta ordem. Quem chama e
 * {@code ServicoLeituraBluetooth.onDestroy}, que so o Gradle compila neste repo
 * (nao ha Robolectric na casa). O que a cartilha prova e a garantia em si.
 */
public class EncerramentoSeguroTest {

    private static final class Ordem {
        final List<String> passos = new ArrayList<String>();
    }

    private static EncerramentoSeguro.Passo passo(final Ordem ordem, final String nome,
            final RuntimeException falha) {
        return new EncerramentoSeguro.Passo(nome, new Runnable() {
            @Override
            public void run() {
                ordem.passos.add(nome);
                if (falha != null) {
                    throw falha;
                }
            }
        });
    }

    @Test
    public void gravaPrimeiroESoltaDepoisEfechaLimpo() {
        Ordem ordem = new Ordem();
        EncerramentoSeguro.Relatorio relatorio = EncerramentoSeguro.executar(
                passo(ordem, "gravacao", null),
                passo(ordem, "varredura", null),
                passo(ordem, "receptor", null));

        assertTrue("saida limpa nao deixa nada pendente", relatorio.limpo());
        assertTrue(relatorio.falhas().isEmpty());
        assertEquals(Arrays.asList("gravacao", "varredura", "receptor"), ordem.passos);
    }

    @Test
    public void solturaAconteceMesmoQuandoGravarFalha() {
        // O caso que deixava recurso solto: gravar lancou, e a linha reta nao chega na
        // soltura. O radio ficaria acordado e a notificacao permanente na bandeja.
        Ordem ordem = new Ordem();
        EncerramentoSeguro.Relatorio relatorio = EncerramentoSeguro.executar(
                passo(ordem, "gravacao", new IllegalStateException("banco fechado")),
                passo(ordem, "varredura", null),
                passo(ordem, "receptor", null),
                passo(ordem, "notificacao", null));

        assertEquals(Arrays.asList("gravacao", "varredura", "receptor", "notificacao"), ordem.passos);
        assertFalse("a falha da gravacao tem de aparecer", relatorio.limpo());
        assertEquals(Collections.singletonList("gravacao"), relatorio.falhas());
    }

    @Test
    public void cadaSolturaRodaMesmoQuandoOutraFalha() {
        Ordem ordem = new Ordem();
        EncerramentoSeguro.Relatorio relatorio = EncerramentoSeguro.executar(
                passo(ordem, "gravacao", null),
                passo(ordem, "varredura", new SecurityException("permissao retirada")),
                passo(ordem, "receptor", null),
                passo(ordem, "notificacao", new IllegalStateException("janela do servico ja foi")));

        assertEquals(Arrays.asList("gravacao", "varredura", "receptor", "notificacao"), ordem.passos);
        assertEquals(Arrays.asList("varredura", "notificacao"), relatorio.falhas());
    }

    @Test
    public void oRelatorioDevolveONomeDoPassoENuncaOMensagemCrua() {
        Ordem ordem = new Ordem();
        EncerramentoSeguro.Relatorio relatorio = EncerramentoSeguro.executar(
                passo(ordem, "gravacao", new IllegalStateException("sqlite_disk_io_full em /data")));

        assertEquals(Collections.singletonList("gravacao"), relatorio.falhas());
        for (String falha : relatorio.falhas()) {
            assertFalse("o nome do passo nao pode virar texto do sistema: " + falha,
                    falha.contains("sqlite"));
        }
    }

    @Test
    public void passoAusenteEMaisDeUmNaoQuebrAMaisDeUmaSaida() {
        Ordem ordem = new Ordem();
        EncerramentoSeguro.Relatorio relatorio = EncerramentoSeguro.executar(
                passo(ordem, "gravacao", null), (EncerramentoSeguro.Passo) null,
                passo(ordem, "varredura", null));

        assertEquals(Arrays.asList("gravacao", "varredura"), ordem.passos);
        assertTrue(relatorio.limpo());
    }

    @Test
    public void erroDeMaquinaVirtualNaoEContidoComoFalhaDeSaida() {
        final Ordem ordem = new Ordem();
        try {
            EncerramentoSeguro.executar(passo(ordem, "gravacao", null),
                    new EncerramentoSeguro.Passo("varredura", new Runnable() {
                        @Override
                        public void run() {
                            ordem.passos.add("varredura");
                            throw new OutOfMemoryError("memoria do aparelho");
                        }
                    }));
            fail("erro de maquina virtual nao pode virar passo falho no relatorio");
        } catch (OutOfMemoryError esperado) {
            // Engolir um Error deixaria o aparelho de pe com estado meio solto; o
            // caminho certo e o sistema ver a falha e agir.
            assertEquals(Arrays.asList("gravacao", "varredura"), ordem.passos);
        }
    }

    @Test
    public void relatorioProntoNaoMudaDepoisDeEntregue() {
        Ordem ordem = new Ordem();
        EncerramentoSeguro.Relatorio relatorio = EncerramentoSeguro.executar(passo(ordem, "gravacao", null));
        try {
            relatorio.falhas().add("varredura");
            fail("o relatorio entregue nao pode ser mexido por quem o recebe");
        } catch (UnsupportedOperationException esperado) {
            assertTrue(relatorio.limpo());
        }
    }

    @Test
    public void recusasDeMontagem() {
        Ordem ordem = new Ordem();
        try {
            EncerramentoSeguro.executar(null);
            fail("saida sem gravacao nao deveria nascer");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("gravacao"));
        }
        try {
            new EncerramentoSeguro.Passo("  ", new Runnable() {
                @Override
                public void run() {
                }
            });
            fail("passo sem nome nao pode ser contado depois");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("nome"));
        }
        try {
            new EncerramentoSeguro.Passo("varredura", null);
            fail("passo sem acao nao deveria nascer");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("acao"));
        }
    }

    @Test
    public void nomeDoPassoChegaApareadoSemEspacoSobra() {
        assertEquals("varredura", new EncerramentoSeguro.Passo("  varredura  ", new Runnable() {
            @Override
            public void run() {
            }
        }).nome());
    }
}
