// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

public class PoliticaDeLeituraBluetoothTest {

    @Test
    public void fonteWifiParaOServicoQueEstiverDePe() {
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.PARAR,
                PoliticaDeLeituraBluetooth.decidir(false, true, true, true, true));
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.NADA,
                PoliticaDeLeituraBluetooth.decidir(false, true, false, true, true));
    }

    @Test
    public void leituraAtivaNaoSeLigaNemSeParaSozinha() {
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.NADA,
                PoliticaDeLeituraBluetooth.decidir(true, true, true, true, true));
    }

    @Test
    public void pausaGravadaParaLeituraQueAindaSeDizAtiva() {
        for (boolean permissoes : new boolean[] {false, true}) {
            assertEquals(PoliticaDeLeituraBluetooth.Decisao.PARAR,
                    PoliticaDeLeituraBluetooth.decidir(true, false, true, permissoes, true));
        }
    }

    @Test
    public void permissaoPerdidaParaLeituraSemApagarAVontadeDeRetomar() {
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.PARAR,
                PoliticaDeLeituraBluetooth.decidir(true, true, true, false, true));
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.AGUARDAR_PERMISSAO,
                PoliticaDeLeituraBluetooth.decidir(true, true, false, false, true));
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.INICIAR,
                PoliticaDeLeituraBluetooth.decidir(true, true, false, true, true));
    }

    @Test
    public void pausaDoOperadorContinuaValendoNaProximaAbertura() {
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.NADA,
                PoliticaDeLeituraBluetooth.decidir(true, false, false, true, true));
    }

    @Test
    public void vontadeLigadaEPermissaoDePeRetomaSemToque() {
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.INICIAR,
                PoliticaDeLeituraBluetooth.decidir(true, true, false, true, true));
    }

    @Test
    public void permissaoRevogadaPedeNomeEDeixaOToque() {
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.AGUARDAR_PERMISSAO,
                PoliticaDeLeituraBluetooth.decidir(true, true, false, false, true));
    }

    @Test
    public void radioDesligadoNaoLigaEMNomeOPassoQueFalta() {
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.RADIO_DESLIGADO,
                PoliticaDeLeituraBluetooth.decidir(true, true, false, true, false));
    }

    @Test
    public void radioDesligadoComLeituraDePeFicaComOServico() {
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.NADA,
                PoliticaDeLeituraBluetooth.decidir(true, true, true, true, false));
    }

    @Test
    public void radioDesligadoNaoTemVezNaFonteWifi() {
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.PARAR,
                PoliticaDeLeituraBluetooth.decidir(false, true, true, true, false));
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.NADA,
                PoliticaDeLeituraBluetooth.decidir(false, true, false, true, false));
    }

    @Test
    public void permissaoFaltandoTemPrioridadeSobreORadio() {
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.AGUARDAR_PERMISSAO,
                PoliticaDeLeituraBluetooth.decidir(true, true, false, false, false));
    }

    /** Se a politica manda ligar, o diagnostico nao pode dizer permissao nem radio desligado. */
    @Test
    public void comandoNuncaLigaSobreUmDiagnosticoDeBloqueio() {
        for (boolean desejada : new boolean[] {false, true}) {
            for (boolean ativo : new boolean[] {false, true}) {
                for (boolean permissoes : new boolean[] {false, true}) {
                    for (boolean radio : new boolean[] {false, true}) {
                        if (PoliticaDeLeituraBluetooth.decidir(true, desejada, ativo, permissoes, radio)
                                != PoliticaDeLeituraBluetooth.Decisao.INICIAR) {
                            continue;
                        }
                        EstadoDaLeitura.Motivo motivo = EstadoDaLeitura
                                .doBluetooth(desejada, true, ativo, true, permissoes, radio, false).motivo;
                        assertFalse(motivo == EstadoDaLeitura.Motivo.PERMISSAO_FALTANDO
                                || motivo == EstadoDaLeitura.Motivo.BLUETOOTH_DESLIGADO);
                    }
                }
            }
        }
    }
}