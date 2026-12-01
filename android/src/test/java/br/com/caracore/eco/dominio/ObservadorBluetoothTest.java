package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ObservadorBluetoothTest {

    @Test
    public void sinaisRepetidosContamUmaPassagemEIdentificadoresNaoSaemDaAmostra() {
        ObservadorBluetooth observador = new ObservadorBluetooth();

        observador.observar("endereco-temporario", 1_000L);
        observador.observar("endereco-temporario", 2_000L);

        ObservadorBluetooth.Amostra amostra = observador.amostrar(30_000L);
        assertEquals(1, amostra.dispositivosPresentes);
        assertEquals(1, amostra.novasPassagens);
        assertEquals(0, observador.amostrar(60_000L).novasPassagens);
    }

    @Test
    public void ausenciaMaiorQueJanelaFechaObservacaoEReentradaContaNovaPassagem() {
        ObservadorBluetooth observador = new ObservadorBluetooth();

        observador.observar("dispositivo", 0L);
        observador.amostrar(1L);
        observador.observar("dispositivo", ObservadorBluetooth.JANELA_SEM_SINAL_MS + 2L);

        ObservadorBluetooth.Amostra amostra = observador.amostrar(
                ObservadorBluetooth.JANELA_SEM_SINAL_MS + 3L);
        assertEquals(1, amostra.dispositivosPresentes);
        assertEquals(1, amostra.novasPassagens);
    }
}
