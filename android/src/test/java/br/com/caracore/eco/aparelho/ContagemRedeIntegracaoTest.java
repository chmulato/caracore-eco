package br.com.caracore.eco.aparelho;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

import org.junit.Test;

import br.com.caracore.eco.dominio.ObservadorBluetooth;
import br.com.caracore.eco.dominio.ObservadorRedeWifi;
import br.com.caracore.eco.dominio.RelatorioCobertura;
import br.com.caracore.eco.dominio.SessaoCobertura;

/**
 * Varredura, registro, consulta e relatorio na mesma corrente, sem Android. O registro
 * substitui o banco e guarda por chave da fonte como o INSERT OR REPLACE: revarrer a
 * mesma estacao nao pode duplicar linha nem passagem.
 */
public class ContagemRedeIntegracaoTest {

    private static final long JANELA = ObservadorRedeWifi.JANELA_SEM_SINAL_MS;
    private static final String WIFI = RelatorioCobertura.Fonte.WIFI.name();
    private static final TimeZone FUSO = TimeZone.getTimeZone("UTC");

    private static final class RegistroDeMemoria implements FonteClientesWifiDoRegistro.Registro {
        private final Map<String, ObservadorBluetooth.PresencaPersistida> abertas =
                new LinkedHashMap<String, ObservadorBluetooth.PresencaPersistida>();
        private final List<SessaoCobertura> encerradas = new ArrayList<SessaoCobertura>();
        long marco = 0L;

        void sincronizar(String fonte, List<SessaoCobertura> novasEncerradas,
                List<ObservadorBluetooth.PresencaPersistida> presencas) {
            for (SessaoCobertura sessao : novasEncerradas) {
                if (!jaGuardada(sessao)) {
                    encerradas.add(sessao);
                }
            }
            abertas.clear();
            for (ObservadorBluetooth.PresencaPersistida presenca : presencas) {
                abertas.put(fonte + "/" + presenca.chave, presenca);
            }
        }

        private boolean jaGuardada(SessaoCobertura sessao) {
            for (SessaoCobertura guardada : encerradas) {
                if (sessao.idSessao.equals(guardada.idSessao)) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public List<SessaoCobertura> consultar(String fonte, long inicio, long fim) {
            List<SessaoCobertura> resposta = new ArrayList<SessaoCobertura>();
            for (SessaoCobertura sessao : encerradas) {
                if (sessao.saida > inicio && sessao.entrada < fim) {
                    resposta.add(sessao);
                }
            }
            for (Map.Entry<String, ObservadorBluetooth.PresencaPersistida> linha : abertas.entrySet()) {
                if (!linha.getKey().startsWith(fonte + "/")) {
                    continue;
                }
                ObservadorBluetooth.PresencaPersistida presenca = linha.getValue();
                if (presenca.ultimoSinal > inicio && presenca.entrada < fim) {
                    resposta.add(new SessaoCobertura(presenca.entrada, presenca.ultimoSinal,
                            true, true, presenca.idSessao, presenca.chave));
                }
            }
            return resposta;
        }

        @Override
        public long inicioContagem() {
            return marco;
        }
    }

    @Test
    public void varredurasSucessivasViramUmaPassagemSo() throws Exception {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        RegistroDeMemoria registro = new RegistroDeMemoria();
        long abrir = 10L * JANELA;

        registrar(rede, registro, Arrays.asList("Estacao-A"), abrir);
        registrar(rede, registro, Arrays.asList("Estacao-A"), abrir + 1_000L);
        registrar(rede, registro, Arrays.<String>asList(), abrir + 3_000L);

        List<SessaoCobertura> gravadas = registro.consultar(WIFI, abrir, abrir + 3_000L);
        assertEquals(1, gravadas.size());
        assertEquals(1_000L, gravadas.get(0).duracaoMs());
        assertTrue(gravadas.get(0).emAndamento);

        List<RelatorioCobertura.AmostraWifi> amostras =
                new FonteClientesWifiDoRegistro(registro).consultarAmostras(abrir, abrir + 3_000L);
        assertEquals(1, amostras.size());
        assertEquals(1, amostras.get(0).estacoesVistas);
        assertEquals(1, amostras.get(0).novasPassagens);
    }

    @Test
    public void estacaoQueSaiPelaJanelaViraLinhaUnicaEncerrada() throws Exception {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        RegistroDeMemoria registro = new RegistroDeMemoria();
        long abrir = 10L * JANELA;

        registrar(rede, registro, Arrays.asList("Estacao-A"), abrir);
        registrar(rede, registro, Arrays.asList("Estacao-A"), abrir + 1_000L);
        registrar(rede, registro, Arrays.<String>asList(), abrir + JANELA + 1_000L);

        assertEquals(1, registro.encerradas.size());
        assertTrue(registro.abertas.isEmpty());
        assertEquals(abrir + 1_000L, registro.encerradas.get(0).saida);
        assertEquals(1, new FonteClientesWifiDoRegistro(registro)
                .consultarAmostras(abrir, abrir + JANELA + 1_000L).size());
    }

    @Test
    public void revarrerAlistaNaoDuplicaPassagemNemLinha() throws Exception {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        RegistroDeMemoria registro = new RegistroDeMemoria();
        long abrir = 10L * JANELA;
        List<String> duas = Arrays.asList("Estacao-A", "Estacao-B");

        registrar(rede, registro, duas, abrir);
        registrar(rede, registro, duas, abrir + 2_000L);
        registrar(rede, registro, duas, abrir + 4_000L);

        List<RelatorioCobertura.AmostraWifi> amostras =
                new FonteClientesWifiDoRegistro(registro).consultarAmostras(abrir, abrir + 4_000L);

        assertEquals(1, amostras.size());
        assertEquals(2, amostras.get(0).novasPassagens);
        assertEquals(2, registro.abertas.size());
        assertTrue(registro.encerradas.isEmpty());
    }

    @Test
    public void relatorioSomaPassagensEConstrroiOPicoDaFonteWifi() throws Exception {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        RegistroDeMemoria registro = new RegistroDeMemoria();
        long fechamento = fechamentoDeUmDiaRedondo();
        long abrir = fechamento - 2L * JANELA;

        registrar(rede, registro, Arrays.asList("Estacao-A"), abrir);
        registrar(rede, registro, Arrays.asList("Estacao-A", "Estacao-B"), abrir + 60_000L);

        RelatorioCobertura.Resultado resultado = RelatorioCobertura.wifi(
                new FonteClientesWifiDoRegistro(registro)
                        .consultarAmostras(fechamento - 86_400_000L, fechamento),
                RelatorioCobertura.Periodo.DIA, fechamento, FUSO);

        assertEquals(RelatorioCobertura.Fonte.WIFI, resultado.fonte);
        assertEquals(2, resultado.totalPassagens);
        assertEquals(2, resultado.picoEstacoesWifi);
        assertEquals(2, resultado.amostrasWifi);
    }

    @Test
    public void marcoDeZeramentoEscondeOQueFoiRegistradoAntes() throws Exception {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        RegistroDeMemoria registro = new RegistroDeMemoria();
        long abrir = 10L * JANELA;
        registrar(rede, registro, Arrays.asList("Estacao-A"), abrir);
        FonteClientesWifi fonte = new FonteClientesWifiDoRegistro(registro);

        assertEquals(1, fonte.consultarAmostras(abrir - 1_000L, abrir + 1_000L).size());

        registro.marco = abrir + 5_000L;

        assertTrue(fonte.consultarAmostras(abrir - 1_000L, abrir + 5_000L).isEmpty());
    }

    private static void registrar(ObservadorRedeWifi rede, RegistroDeMemoria registro,
            List<String> estacoes, long instante) {
        ObservadorRedeWifi.Amostra amostra = rede.varrer(estacoes, instante);
        registro.sincronizar(WIFI, amostra.sessoesEncerradas, rede.exportarPresencas());
        rede.confirmarEncerradas(amostra.sessoesEncerradas.size());
    }

    private static long fechamentoDeUmDiaRedondo() {
        java.util.Calendar calendario = java.util.Calendar.getInstance(FUSO);
        calendario.setTimeInMillis(0L);
        calendario.set(java.util.Calendar.HOUR_OF_DAY, 9);
        calendario.set(java.util.Calendar.MINUTE, 0);
        calendario.set(java.util.Calendar.SECOND, 0);
        calendario.set(java.util.Calendar.MILLISECOND, 0);
        return calendario.getTimeInMillis();
    }
}
