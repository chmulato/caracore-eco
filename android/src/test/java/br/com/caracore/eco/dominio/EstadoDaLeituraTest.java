// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

/**
 * A cartilha do estado da leitura: o que a pilula diz e o que a linha de
 * orientacao nomeia, em cada combinacao de verdade do aparelho.
 *
 * Os casos que deram origem a esta classe sao os do laudo do Eco Validator de
 * 09/12/2026 (rodada 11): D17 (carregando, nunca-iniciado, pausado e bloqueado
 * virando todos "Leitura parada"), D18 (pilula olhando o motor e botao olhando a
 * vontade), D19 (escolher Wi-Fi apagando a vontade gravada) e D20 (recusar
 * permissao gravando "nao quero ler").
 */
public class EstadoDaLeituraTest {

    private static final EstadoDaLeitura.Veredito ATUALIZADO_LIGANDO =
            EstadoDaLeitura.doBluetooth(true, true, false, true, true, true, true);

    @Test
    public void celularRecemAtualizadoDizAguardandoAndroidEParadeRetomar() {
        assertEquals(EstadoDaLeitura.Estado.BLOQUEADO_ACAO_NECESSARIA, ATUALIZADO_LIGANDO.estado);
        assertEquals(EstadoDaLeitura.Motivo.AGUARDANDO_ANDROID, ATUALIZADO_LIGANDO.motivo);
        assertNotEquals(EstadoDaLeitura.Estado.PAUSADO_PELO_OPERADOR, ATUALIZADO_LIGANDO.estado);
    }

    @Test
    public void aparelhoNovoSemPedidoNaoDizPausado() {
        assertEquals(EstadoDaLeitura.Estado.NAO_INICIADO,
                EstadoDaLeitura.doBluetooth(false, false, false, true, true, true, false).estado);
    }

    @Test
    public void pausaPedidaPeloLojistaContinuaPausadaDepoisDeReabrir() {
        EstadoDaLeitura.Veredito pausado =
                EstadoDaLeitura.doBluetooth(false, true, false, true, true, true, false);
        assertEquals(EstadoDaLeitura.Estado.PAUSADO_PELO_OPERADOR, pausado.estado);
        assertEquals(EstadoDaLeitura.Motivo.NENHUM, pausado.motivo);
    }

    @Test
    public void motorVivoEMAtivoMesmoQuandoONaoPediuMais() {
        // O servico ainda esta de pe e mediu: a tela nao pode mentir que parou so porque a
        // vontade gravada acabou de ser desligada (o stop ainda esta a caminho).
        assertEquals(EstadoDaLeitura.Estado.ATIVO,
                EstadoDaLeitura.doBluetooth(false, true, true, true, true, true, false).estado);
    }

    @Test
    public void motorDePeSemAmostraNaoDizLeituraAtiva() {
        // Prova de vida do Bluetooth: o booleano "ativo" so diz que o servico nasceu.
        // O fio de amostragem pode ter morrido numa excecao, e a pilula dizia "Leitura
        // ativa" em cima de um aparelho que nao media nada.
        EstadoDaLeitura.Veredito semAmostra =
                EstadoDaLeitura.doBluetooth(false, true, true, false, true, true, false);
        assertEquals(EstadoDaLeitura.Estado.BLOQUEADO_ACAO_NECESSARIA, semAmostra.estado);
        assertEquals(EstadoDaLeitura.Motivo.MOTOR_SEM_AMOSTRA, semAmostra.motivo);
        assertNotEquals(EstadoDaLeitura.Estado.ATIVO, semAmostra.estado);
        assertNotEquals(EstadoDaLeitura.Estado.PAUSADO_PELO_OPERADOR, semAmostra.estado);
    }

    @Test
    public void provaDeVidaCobreTresAmostrasEParaDepoisDisso() {
        long agora = 1_700_000_000_000L;
        assertTrue(EstadoDaLeitura.provaDeVida(agora, agora - EstadoDaLeitura.ORCAMENTO_PROVA_DE_VIDA_MS));
        assertFalse(EstadoDaLeitura.provaDeVida(agora,
                agora - EstadoDaLeitura.ORCAMENTO_PROVA_DE_VIDA_MS - 1L));
        assertFalse("motor que nunca mediu nao da sinal de vida",
                EstadoDaLeitura.provaDeVida(agora, 0L));
        assertFalse("carimbo a frente do relogio nao e sinal de vida",
                EstadoDaLeitura.provaDeVida(agora, agora + 1L));
        assertEquals(3L, EstadoDaLeitura.ORCAMENTO_PROVA_DE_VIDA_MS / 30_000L);
    }

    @Test
    public void permissaoRecusadaNaoApagaAVontadeEITransformadaEmBloqueio() {
        // D20: a recusa da janela do Android nao e o lojista mandando pausar.
        EstadoDaLeitura.Veredito semPermissao =
                EstadoDaLeitura.doBluetooth(true, true, false, true, false, true, false);
        assertEquals(EstadoDaLeitura.Estado.BLOQUEADO_ACAO_NECESSARIA, semPermissao.estado);
        assertEquals(EstadoDaLeitura.Motivo.PERMISSAO_FALTANDO, semPermissao.motivo);
    }

    @Test
    public void bluetoothDesligadoNoAparelhoTemNomeProprio() {
        assertEquals(EstadoDaLeitura.Motivo.BLUETOOTH_DESLIGADO,
                EstadoDaLeitura.doBluetooth(true, true, false, true, true, false, true).motivo);
    }

    @Test
    public void semConfirmacaoNaoInventaQueOTurnoEstaVivo() {
        assertEquals(EstadoDaLeitura.Motivo.MOTOR_SEM_CONFIRMACAO,
                EstadoDaLeitura.doBluetooth(true, true, false, true, true, true, false).motivo);
    }

    @Test
    public void bloqueioApontaPrimeiroOAQueFalta() {
        // Permissao falta antes do radio e antes da espera: e o unico passo que o
        // lojista consegue dar sem sair do app e voltar depois.
        assertEquals(EstadoDaLeitura.Motivo.PERMISSAO_FALTANDO,
                EstadoDaLeitura.doBluetooth(true, true, false, true, false, false, true).motivo);
        assertEquals(EstadoDaLeitura.Motivo.BLUETOOTH_DESLIGADO,
                EstadoDaLeitura.doBluetooth(true, true, false, true, true, false, true).motivo);
        assertEquals(EstadoDaLeitura.Motivo.AGUARDANDO_ANDROID,
                EstadoDaLeitura.doBluetooth(true, true, false, true, true, true, true).motivo);
    }

    @Test
    public void janelaAbertaDaRedeContaComoLeituraFuncionando() {
        assertEquals(EstadoDaLeitura.Estado.ATIVO,
                EstadoDaLeitura.daRedeLocal(false, true, true, true, true, true).estado);
    }

    @Test
    public void escutaBoaComRelogioParadoECorrecaoNecessaria() {
        EstadoDaLeitura.Veredito semRelogio = EstadoDaLeitura.daRedeLocal(true, false, true, false, true, true);
        assertEquals(EstadoDaLeitura.Estado.BLOQUEADO_ACAO_NECESSARIA, semRelogio.estado);
        assertEquals(EstadoDaLeitura.Motivo.RELOGIO_DO_TURNO_PARADO, semRelogio.motivo);
    }

    @Test
    public void redeAindaSemJanelaNaoDizFalha() {
        assertEquals(EstadoDaLeitura.Estado.NAO_INICIADO,
                EstadoDaLeitura.daRedeLocal(false, false, false, false, false, false).estado);
    }

    @Test
    public void cadaMotivoDaRedeTemSeuNome() {
        assertEquals(EstadoDaLeitura.Motivo.RADIO_WIFI_DESLIGADO,
                EstadoDaLeitura.daRedeLocal(false, false, true, true, false, false).motivo);
        assertEquals(EstadoDaLeitura.Motivo.SEM_CONEXAO_WIFI,
                EstadoDaLeitura.daRedeLocal(false, false, true, true, true, false).motivo);
        assertEquals(EstadoDaLeitura.Motivo.ESCUTA_RECUSADA,
                EstadoDaLeitura.daRedeLocal(false, false, true, true, true, true).motivo);
    }

    @Test
    public void varreduraDoBluetoothNuncaMisturaEstadoComMotivo() {
        for (boolean desejada : new boolean[] {false, true}) {
            for (boolean registrada : new boolean[] {false, true}) {
                for (boolean ativa : new boolean[] {false, true}) {
                    for (boolean provaDeVida : new boolean[] {false, true}) {
                        for (boolean permissoes : new boolean[] {false, true}) {
                            for (boolean radio : new boolean[] {false, true}) {
                                for (boolean aguardando : new boolean[] {false, true}) {
                                    confereInvariantes(EstadoDaLeitura.doBluetooth(
                                            desejada, registrada, ativa, provaDeVida, permissoes,
                                            radio, aguardando), ativa, provaDeVida, desejada, registrada);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    public void varreduraDaRedeNuncaMisturaEstadoComMotivo() {
        for (boolean escutou : new boolean[] {false, true}) {
            for (boolean emAndamento : new boolean[] {false, true}) {
                for (boolean tentou : new boolean[] {false, true}) {
                    for (boolean relogio : new boolean[] {false, true}) {
                        for (boolean radio : new boolean[] {false, true}) {
                            for (boolean conectado : new boolean[] {false, true}) {
                                EstadoDaLeitura.Veredito veredito = EstadoDaLeitura.daRedeLocal(
                                        escutou, emAndamento, tentou, relogio, radio, conectado);
                                String entrada = "escutou=" + escutou + " emAndamento=" + emAndamento
                                        + " tentou=" + tentou + " relogio=" + relogio + " radio=" + radio
                                        + " conectado=" + conectado;
                                assertEquals(entrada, (escutou && relogio) || (!escutou && emAndamento),
                                        veredito.estado == EstadoDaLeitura.Estado.ATIVO);
                                assertEquals(entrada, !escutou && !emAndamento && !tentou,
                                        veredito.estado == EstadoDaLeitura.Estado.NAO_INICIADO);
                                assertNotEquals("fonte de rede nao tem pausa de operador: " + entrada,
                                        EstadoDaLeitura.Estado.PAUSADO_PELO_OPERADOR, veredito.estado);
                                assertEquals(entrada,
                                        veredito.estado == EstadoDaLeitura.Estado.BLOQUEADO_ACAO_NECESSARIA,
                                        veredito.motivo != EstadoDaLeitura.Motivo.NENHUM);
                            }
                        }
                    }
                }
            }
        }
    }

    private static void confereInvariantes(EstadoDaLeitura.Veredito veredito, boolean ativa,
            boolean provaDeVida, boolean desejada, boolean registrada) {
        if (ativa) {
            // Motor de pe so e "ativo" com medida dentro do orcamento: sem isso a
            // varredura deixaria passar a pilula que mentia sobre o fio de amostragem.
            assertEquals(provaDeVida
                    ? EstadoDaLeitura.Estado.ATIVO
                    : EstadoDaLeitura.Estado.BLOQUEADO_ACAO_NECESSARIA, veredito.estado);
        } else if (desejada) {
            assertEquals(EstadoDaLeitura.Estado.BLOQUEADO_ACAO_NECESSARIA, veredito.estado);
        } else if (registrada) {
            assertEquals(EstadoDaLeitura.Estado.PAUSADO_PELO_OPERADOR, veredito.estado);
        } else {
            assertEquals(EstadoDaLeitura.Estado.NAO_INICIADO, veredito.estado);
        }
        boolean bloqueado = veredito.estado == EstadoDaLeitura.Estado.BLOQUEADO_ACAO_NECESSARIA;
        if (bloqueado == (veredito.motivo == EstadoDaLeitura.Motivo.NENHUM)) {
            fail("estado e motivo nao fecham juntos: " + veredito);
        }
    }

    @Test
    public void orcamentoDoRelogioCobreTresBatidasEParaDepoisDisso() {
        long agora = 1_700_000_000_000L;
        assertTrue(EstadoDaLeitura.relogioVivo(agora, agora - EstadoDaLeitura.ORCAMENTO_RELOGIO_MS));
        assertFalse(EstadoDaLeitura.relogioVivo(agora, agora - EstadoDaLeitura.ORCAMENTO_RELOGIO_MS - 1L));
        assertFalse("relogio que nunca bateu nao da sinal de vida", EstadoDaLeitura.relogioVivo(agora, 0L));
        // Relogio do aparelho ajustado para tras: carimbo a frente nao e vida, e a
        // proxima batida real volta a contar em segundos.
        assertFalse("carimbo a frente do relogio nao e sinal de vida",
                EstadoDaLeitura.relogioVivo(agora, agora + 1L));
        assertEquals(3L, EstadoDaLeitura.ORCAMENTO_RELOGIO_MS / 30_000L);
    }

    @Test
    public void esperaDaConfirmacaoTemFimCurtoEAcaba() {
        long agora = 1_700_000_000_000L;
        assertTrue(EstadoDaLeitura.aindaAguardando(agora, agora - EstadoDaLeitura.ORCAMENTO_CONFIRMACAO_MS));
        assertFalse(EstadoDaLeitura.aindaAguardando(agora, agora - EstadoDaLeitura.ORCAMENTO_CONFIRMACAO_MS - 1L));
        assertFalse("pedido que nunca saiu nao pode segurar a tela", EstadoDaLeitura.aindaAguardando(agora, 0L));
        assertFalse("carimbo a frente do relogio nao pode segurar a tela",
                EstadoDaLeitura.aindaAguardando(agora, agora + 1L));
    }
}
