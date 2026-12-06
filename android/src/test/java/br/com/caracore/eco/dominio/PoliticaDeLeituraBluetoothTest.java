package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PoliticaDeLeituraBluetoothTest {

    @Test
    public void fonteWifiParaOServicoQueEstiverDePe() {
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.PARAR,
                PoliticaDeLeituraBluetooth.decidir(false, true, true, true));
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.NADA,
                PoliticaDeLeituraBluetooth.decidir(false, true, false, true));
    }

    @Test
    public void leituraAtivaNaoSeLigaNemSeParaSozinha() {
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.NADA,
                PoliticaDeLeituraBluetooth.decidir(true, true, true, true));
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.NADA,
                PoliticaDeLeituraBluetooth.decidir(true, false, true, false));
    }

    @Test
    public void pausaDoOperadorContinuaValendoNaProximaAbertura() {
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.NADA,
                PoliticaDeLeituraBluetooth.decidir(true, false, false, true));
    }

    @Test
    public void vontadeLigadaEPermissaoDePeRetomaSemToque() {
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.INICIAR,
                PoliticaDeLeituraBluetooth.decidir(true, true, false, true));
    }

    @Test
    public void permissaoRevogadaPedeNomeEDeixaOToque() {
        assertEquals(PoliticaDeLeituraBluetooth.Decisao.AGUARDAR_PERMISSAO,
                PoliticaDeLeituraBluetooth.decidir(true, true, false, false));
    }
}
