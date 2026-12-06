package br.com.caracore.eco.dominio;

/**
 * Quando a leitura Bluetooth deve voltar sozinha, e quando nao deve.
 *
 * O problema que motivou esta classe: "ligado" era so uma variavel do
 * processo. O Android encerra o processo com o app em segundo plano, a variavel
 * morre, e na volta a tela oferecia "Ativar leitura Bluetooth" como se o
 * lojista nunca tivesse ligado -- ou, antes desta regra, ligava de novo mesmo
 * quando o operador tinha pausado de proposito. A vontade do operador passa a
 * ficar gravada no arquivo (config), e esta classe decide, sem tocar em
 * Android, o que fazer em cada abertura:
 *
 * - fonte Wi-Fi escolhida: leitura parada; se o servico estiver de pe, para;
 * - vontade desligada: nao liga; pausa pedida pelo operador continua valendo;
 * - vontade ligada e permissoes de pe: liga;
 * - vontade ligada e permissao revogada pelo sistema: nao liga nem pede a
 *   permissao sozinha -- a tela nomeia o motivo e o botao pede, porque pedido
 *   de permissao sem toque do lojista e o jeito mais rapido de a loja odiar o
 *   app.
 */
public final class PoliticaDeLeituraBluetooth {

    /** O que a tela (ou o servico) deve fazer naquela abertura. */
    public enum Decisao {
        NADA,
        INICIAR,
        PARAR,
        AGUARDAR_PERMISSAO
    }

    private PoliticaDeLeituraBluetooth() {
    }

    public static Decisao decidir(boolean fonteBluetooth, boolean desejada, boolean ativo,
            boolean permissoes) {
        if (!fonteBluetooth) {
            return ativo ? Decisao.PARAR : Decisao.NADA;
        }
        if (ativo) {
            return Decisao.NADA;
        }
        if (!desejada) {
            return Decisao.NADA;
        }
        return permissoes ? Decisao.INICIAR : Decisao.AGUARDAR_PERMISSAO;
    }
}
