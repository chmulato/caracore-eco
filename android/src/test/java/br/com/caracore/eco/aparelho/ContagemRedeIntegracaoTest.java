// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
    /**
     * A batida do turno. Nao vem de ServicoTurnoLocal.PASSO_MS porque essa classe e um
     * Service e a cartilha de mesa (rodar-testes-unitarios.bat) compila so os arquivos
     * do pacote "aparelho" que nao importam nada do Android.
     */
    private static final long PASSO_TURNO_MS = 30_000L;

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
        public long inicioContagem(String fonte) {
            return WIFI.equals(fonte) ? marco : 0L;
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

    /**
     * D25: a escuta mede uma amostra por janela e e essa medida que vai para o
     * relatorio. Tres janelas na cadencia do turno dao area sob a contagem e, portanto,
     * permanencia; a reconstrucao dos inicios de sessao tem uma amostra so e devolve
     * zero -- e era dela que o cartao da loja dizia "sem dados" com medida no arquivo.
     * As duas correntes leem a mesma varredura, para a diferenca ser a cadencia e nao
     * a estacao.
     */
    @Test
    public void medidaDaEscutaDaPermanenciaENaReconstrucaoNaoDa() throws Exception {
        ObservadorRedeWifi rede = new ObservadorRedeWifi();
        RegistroDeMemoria registro = new RegistroDeMemoria();
        long abertura = fechamentoDeUmDiaRedondo() - 3L * PASSO_TURNO_MS;
        List<RelatorioCobertura.AmostraWifi> medidas =
                new ArrayList<RelatorioCobertura.AmostraWifi>();

        for (int volta = 0; volta < 3; volta++) {
            ObservadorRedeWifi.Amostra varredura =
                    rede.varrer(Arrays.asList("Estacao-A"), abertura + volta * PASSO_TURNO_MS);
            registro.sincronizar(WIFI, varredura.sessoesEncerradas, rede.exportarPresencas());
            rede.confirmarEncerradas(varredura.sessoesEncerradas.size());
            medidas.add(varredura.amostra);
        }

        long fechamento = abertura + 3L * PASSO_TURNO_MS;
        RelatorioCobertura.Resultado daMedida = RelatorioCobertura.wifi(medidas,
                RelatorioCobertura.Periodo.DIA, fechamento, FUSO);
        RelatorioCobertura.Resultado daReconstrucao = RelatorioCobertura.wifi(
                new FonteClientesWifiDoRegistro(registro)
                        .consultarAmostras(abertura - 86_400_000L, fechamento),
                RelatorioCobertura.Periodo.DIA, fechamento, FUSO);

        assertEquals(3, daMedida.amostrasWifi);
        assertEquals(1, daMedida.totalPassagens);
        assertTrue("a medida da escuta da numero no cartao", daMedida.temPermanenciaMediaEstimada());
        assertEquals(2L * PASSO_TURNO_MS, daMedida.permanenciaMediaEstimadaMs);
        assertEquals(1, daReconstrucao.amostrasWifi);
        assertFalse("a reconstrucao dos inicios de sessao nao da numero",
                daReconstrucao.temPermanenciaMediaEstimada());
        assertEquals(0L, daReconstrucao.permanenciaMediaEstimadaMs);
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
