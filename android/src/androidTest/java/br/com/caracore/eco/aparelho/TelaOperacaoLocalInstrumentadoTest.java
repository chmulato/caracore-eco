// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.eco.aparelho;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import static androidx.test.espresso.Espresso.closeSoftKeyboard;
import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isPlatformPopup;
import static androidx.test.espresso.matcher.ViewMatchers.withTagValue;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.espresso.accessibility.AccessibilityChecks;

import br.com.caracore.eco.dados.Executor;
import br.com.caracore.eco.dados.EsquemaBanco;
import br.com.caracore.eco.dominio.PainelDeGestao;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * A cartilha da tela de gestao no aparelho: os quatro cartoes do topo, as duas
 * listas, o seletor de zona, o aviso de sobra, o cadastro com apelido e a gaveta
 * de diagnostico.
 *
 * Ela nao repete a cartilha de mesa. {@code PainelDeGestaoTest} morde a conta, e
 * {@code OperacaoLocalInstrumentadoTest} morde o fio {@code motor -> arquivo ->
 * recompositor} achado a achado (E1 a E4). O que so existe aqui e a costura: se
 * a Activity ligou o cartao certo no campo certo, se a tecla que parece de saida
 * e a tecla de saida, e se o que a loja ve vem do arquivo ou de memoria que o
 * arquivo nao conhece. Uma tela verde com numero errado e pior que uma tela sem
 * numero, e foi assim que o 1.0.0 abriu em branco.
 *
 * Como se procura um bloco da tela: por marca, em {@code View.getTag()}, e nao
 * por {@code R.id} nem por indice. {@code R} nao existe no classpath dos
 * instrumentos de bancada que compilam {@code aparelho/} contra o
 * {@code android.jar}, e indice de layout muda quando alguem inverte a ordem de
 * duas linhas. As marcas sao texto, entao a cartilha e leitura de tela, nao de
 * codigo.
 *
 * O relogio do {@code ServicoTurnoLocal} (batida de 30 s) e parado logo apos
 * abrir a tela. A primeira batida acontece ao subir o {@code onResume}, e depois
 * dela nada nesta cartilha depende do tempo: o que se quer atribuir a cada tecla
 * e a propria tecla. A batida em si e provada na serie E e nos instrumentos de
 * bancada.
 *
 * O arquivo e esvaziado por {@code DELETE}, e nao por {@code deleteDatabase},
 * porque neste processo o {@code EcoAplicacao} ja abriu o banco no
 * {@code onCreate} da Application: apagar o arquivo deixaria o motor do app
 * escrevendo num inode que nao esta mais no caminho, e a tela mostraria zero para
 * sempre. Tirar as linhas mantem o mesmo arquivo vivo para os dois lados.
 *
 * Limitacao medida, em vez de assercao bonita: cadastrar uma etiqueta nao
 * revincula a leitura avulsa ja gravada -- o cadastro olha para a frente. Por
 * isso o caso da faixa de sobra confere que o contador continua 1 depois do
 * cadastro e que a proxima entrada, essa sim, nasce vinculada.
 */
public class TelaOperacaoLocalInstrumentadoTest {

    private static final String TAG = "ecoqa-tela";

    private static final long MINUTO = 60_000L;

    private Context contexto;
    private Activity tela;
    private EcoBanco arquivo;

    @Before
    public void limparOMesmoArquivoQueOTelaUsa() {
        contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        pararRelogio();
        OperacaoLocal operacaoAtual = ((EcoAplicacao) contexto.getApplicationContext()).operacao();
        contexto.stopService(new Intent(contexto, ServicoLeituraBluetooth.class));
        operacaoAtual.marcarBluetoothAtivo(false);
        if (operacaoAtual.estaDormindo()) {
            operacaoAtual.acordar(System.currentTimeMillis());
        }
        operacaoAtual.selecionarFonteCobertura(
                br.com.caracore.eco.dominio.RelatorioCobertura.Fonte.BLUETOOTH,
                System.currentTimeMillis());
        arquivo = new EcoBanco(contexto);
        arquivo.emTransacao(new Runnable() {
            @Override
            public void run() {
                String[] ordem = {"alerta", "transicao", "segmento", "leitura", "sessao", "tag"};
                for (int i = 0; i < ordem.length; i++) {
                    arquivo.executar("DELETE FROM " + ordem[i]);
                }
                arquivo.executar("DELETE FROM inventario_amostra WHERE codigo_zona = "
                        + EsquemaBanco.texto(OperacaoLocal.AMOSTRA_BLUETOOTH));
                // A rede local passou a gravar amostra na mesma tabela, com marca propria.
                // Sem isto a medida de um caso anterior sobra para o caso seguinte.
                arquivo.executar("DELETE FROM inventario_amostra WHERE codigo_zona = "
                        + EsquemaBanco.texto(OperacaoLocal.AMOSTRA_WIFI));
                arquivo.executar("DELETE FROM config WHERE chave = "
                        + EsquemaBanco.texto(EsquemaBanco.CHAVE_MODO_SONO));
            }
        });
        operacaoAtual.recomporDoArquivo(System.currentTimeMillis());
    }

    @After
    public void fecharATelaEPararORelogio() {
        ((EcoAplicacao) contexto.getApplicationContext()).operacao().configurarFonteClientesWifi(null);
        final Activity atual = tela;
        if (atual != null) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(new Runnable() {
                @Override
                public void run() {
                    atual.finish();
                }
            });
            tela = null;
        }
        pararRelogio();
        contexto.stopService(new Intent(contexto, ServicoLeituraBluetooth.class));
        if (arquivo != null) {
            arquivo.close();
            arquivo = null;
        }
    }

    // ------------------------------------------------------------------ cartoes

    @Test
    public void cobertura_principal_nao_exige_etiqueta_e_mostra_os_tres_periodos() {
        OperacaoLocal operacao = ((EcoAplicacao) contexto.getApplicationContext()).operacao();
        long agora = System.currentTimeMillis();
        int sessoesAntes = operacao.relatorioSessoesCobertura(
                br.com.caracore.eco.dominio.RelatorioCobertura.Fonte.BLUETOOTH,
                br.com.caracore.eco.dominio.RelatorioCobertura.Periodo.DIA, agora).totalPassagens;
        operacao.cadastrarEtiqueta("TAG-ANTIGA", "", "", agora);
        operacao.marcarEntrada("TAG-ANTIGA", OperacaoLocal.ZONA_RECINTO, agora);
        operacao.selecionarFonteCobertura(
                br.com.caracore.eco.dominio.RelatorioCobertura.Fonte.WIFI, agora);
        Intent intencao = new Intent(contexto, TelaCobertura.class);
        intencao.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        tela = InstrumentationRegistry.getInstrumentation().startActivitySync(intencao);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();

        assertEquals(null, primeira("eco:campo:etiqueta"));
        assertEquals(null, primeira("eco:botao:entrada"));
        assertEquals(null, primeira("eco:botao:cadastrar"));
        assertTrue(texto("eco:cobertura:estado").contains("Observacao ambiental indisponivel"));
        assertTrue(texto("eco:cobertura:media:dia").contains("Indisponivel"));
        assertTrue(texto("eco:cobertura:media:semana").contains("Indisponivel"));
        assertTrue(texto("eco:cobertura:media:mes").contains("Indisponivel"));
        assertEquals(1, contar("tag WHERE codigo = 'TAG-ANTIGA'"));

        escolherSpinner("eco:relatorio:fonte", 1);
        assertEquals(br.com.caracore.eco.dominio.RelatorioCobertura.Fonte.BLUETOOTH,
                operacao.fonteCobertura());
        assertEquals("visitas antigas nao viram cobertura observada", sessoesAntes,
                operacao.relatorioSessoesCobertura(
                        br.com.caracore.eco.dominio.RelatorioCobertura.Fonte.BLUETOOTH,
                        br.com.caracore.eco.dominio.RelatorioCobertura.Periodo.DIA, agora).totalPassagens);
        assertTrue(primeira("eco:relatorio:ativar-bluetooth").isShown());
    }

    @Test
    public void a_tela_abre_com_quatro_cartoes_e_nenhum_numero_inventado() {
        abrirTela();

        assertNotNull(primeira("eco:card:presentes"));
        assertNotNull(primeira("eco:card:alertas"));
        assertNotNull(primeira("eco:card:atendidas"));
        assertNotNull(primeira("eco:card:medio"));
        assertEquals("0", texto("eco:valor:presentes"));
        assertEquals("0", texto("eco:valor:alertas"));
        assertEquals("0", texto("eco:valor:atendidas"));
        assertEquals("casa zerada nao pode ter media: " + texto("eco:valor:medio"),
                PainelDeGestao.SEM_MEDIO, texto("eco:valor:medio"));
        assertEquals("as duas listas dizem vazio em vez de sumirem", 2, todas("eco:linha:vazia").size());
        assertEquals(View.GONE, visibilidade("eco:aviso:sobra"));
        assertEquals("a gaveta tecnica comeca fechada", View.GONE, visibilidade("eco:gaveta:corpo"));
        assertTrue("a tela nao tem resumo por zona", todas("eco:linha:zona").size() >= 1);
        assertTrue("o cabecalho do fluxo sumiu: " + texto("eco:fluxo"),
                texto("eco:fluxo").contains("Tempo contado"));
    }

    @Test
    public void tema_mantem_contraste_e_indica_a_area_selecionada() {
        abrirTela();
        final Button inicio = (Button) primeira("eco:navegacao:operacao");
        final Button estatisticas = (Button) primeira("eco:navegacao:estatisticas");
        final TextView valor = (TextView) primeira("eco:valor:presentes");
        final Button entrada = (Button) primeira("eco:botao:entrada");
        final int[] cores = new int[2];
        naTela(new Runnable() {
            @Override
            public void run() {
                TypedValue fundo = new TypedValue();
                assertTrue(tela.getTheme().resolveAttribute(android.R.attr.windowBackground, fundo, true));
                int corFundo = tela.getColor(fundo.resourceId);
                assertContraste(valor.getCurrentTextColor(), corFundo);
                assertNotNull(inicio.getBackgroundTintList());
                assertNotNull(estatisticas.getBackgroundTintList());
                cores[0] = corDoBotao(inicio);
                cores[1] = corDoBotao(estatisticas);
                assertTrue("area atual deve ter cor distinta", cores[0] != cores[1]);
                assertContraste(inicio.getCurrentTextColor(), cores[0]);
                assertContraste(estatisticas.getCurrentTextColor(), cores[1]);
            }
        });
        apertar("eco:navegacao:estatisticas");
        naTela(new Runnable() {
            @Override
            public void run() {
                assertEquals(cores[1], corDoBotao(inicio));
                assertEquals(cores[0], corDoBotao(estatisticas));
                TextView resumo = (TextView) procurar(tela.getWindow().getDecorView(),
                        "eco:relatorio:distribuicao:resumo");
                TypedValue fundo = new TypedValue();
                assertTrue(tela.getTheme().resolveAttribute(android.R.attr.windowBackground, fundo, true));
                assertContraste(resumo.getCurrentTextColor(), tela.getColor(fundo.resourceId));
            }
        });
        apertar("eco:navegacao:operacao");
        apertar("eco:botao:sono");
        naTela(new Runnable() {
            @Override
            public void run() {
                assertFalse(entrada.isEnabled());
                assertContraste(entrada.getCurrentTextColor(), corDoBotao(entrada));
            }
        });
    }

    private static int corDoBotao(Button botao) {
        return botao.getBackgroundTintList().getColorForState(
                botao.getDrawableState(), botao.getBackgroundTintList().getDefaultColor());
    }

    private static void assertContraste(int texto, int fundo) {
        assertEquals("texto precisa ser opaco para medir contraste", 255, Color.alpha(texto));
        assertEquals("fundo precisa ser opaco para medir contraste", 255, Color.alpha(fundo));
        double claro = Math.max(Color.luminance(texto), Color.luminance(fundo));
        double escuro = Math.min(Color.luminance(texto), Color.luminance(fundo));
        assertTrue("contraste de texto deve ser pelo menos 4,5:1",
                (claro + 0.05) / (escuro + 0.05) >= 4.5);
    }

    @Test
    public void relatorio_muda_a_granularidade_e_nao_inventa_media_wifi() {
        abrirTela();
        apertar("eco:navegacao:estatisticas");

        assertEquals("Sem dados de passagens", texto("eco:relatorio:destaque"));
        int horasDoDia = linhasDoRelatorio("eco:relatorio:linha:passagens");
        assertEquals("dia sempre cobre 24 horas", 24, horasDoDia);
        assertEquals(horasDoDia, linhasDoRelatorio("eco:relatorio:linha:permanencia"));
        assertTrue("a origem Bluetooth explica limites da deteccao",
                texto("eco:relatorio:estado").contains("Enderecos aleatorios"));

        escolherSpinner("eco:relatorio:periodo", 1);
        int diasDaSemana = linhasDoRelatorio("eco:relatorio:linha:passagens");
        assertTrue("semana mostra os dias ja transcorridos", diasDaSemana >= 1 && diasDaSemana <= 7);
        escolherSpinner("eco:relatorio:periodo", 2);
        int diasNoMes = linhasDoRelatorio("eco:relatorio:linha:passagens");
        assertTrue("mes mostra dias transcorridos", diasNoMes >= 1 && diasNoMes <= 31);

        escolherSpinner("eco:relatorio:fonte", 1);
        assertTrue(texto("eco:relatorio:estado").contains("Wi-Fi"));
        assertTrue(texto("eco:relatorio:sem-media").contains("nao disponivel"));
        assertTrue(texto("eco:relatorio:sem-wifi").contains("Sem amostras"));
        assertEquals(br.com.caracore.eco.dominio.RelatorioCobertura.Fonte.WIFI,
                ((EcoAplicacao) contexto.getApplicationContext()).operacao().fonteCobertura());
        assertFalse("a coleta Bluetooth nao fica ativa no modo Wi-Fi",
                ((EcoAplicacao) contexto.getApplicationContext()).operacao().bluetoothAtivo());
    }

    @Test
    public void pessoa_seleciona_periodos_e_entende_quando_wifi_nao_tem_media() {
        AccessibilityChecks.enable().setRunChecksFromRootView(false);
        abrirTela();
        onView(withTagValue(is((Object) "eco:navegacao:estatisticas"))).perform(click());

        onView(withTagValue(is((Object) "eco:relatorio:periodo"))).perform(scrollTo(), click());
        onData(is((Object) "Semana")).inRoot(isPlatformPopup()).perform(click());
        assertTrue(texto("eco:relatorio:intervalo").startsWith("Semana atual: "));
        assertTrue(linhasDoRelatorio("eco:relatorio:linha:passagens") >= 1);
        assertTrue(linhasDoRelatorio("eco:relatorio:linha:passagens") <= 7);

        onView(withTagValue(is((Object) "eco:relatorio:periodo"))).perform(scrollTo(), click());
        onData(is((Object) "Mes")).inRoot(isPlatformPopup()).perform(click());
        assertTrue(texto("eco:relatorio:intervalo").startsWith("Mes atual: "));
        assertTrue(linhasDoRelatorio("eco:relatorio:linha:passagens") >= 1);
        assertTrue(linhasDoRelatorio("eco:relatorio:linha:passagens") <= 31);

        onView(withTagValue(is((Object) "eco:relatorio:periodo"))).perform(scrollTo(), click());
        onData(is((Object) "Dia")).inRoot(isPlatformPopup()).perform(click());
        assertTrue(texto("eco:relatorio:intervalo").startsWith("Ultimas 24 horas: "));
        assertEquals(24, linhasDoRelatorio("eco:relatorio:linha:passagens"));

        onView(withTagValue(is((Object) "eco:relatorio:fonte"))).perform(scrollTo(), click());
        onData(is((Object) "Wi-Fi (roteador)")).inRoot(isPlatformPopup()).perform(click());
        onView(withTagValue(is((Object) "eco:relatorio:destaque")))
                .check(matches(withText("Sem dados do roteador")));
        onView(withTagValue(is((Object) "eco:relatorio:estado")))
                .check(matches(withText(containsString("Wi-Fi"))));
        onView(withTagValue(is((Object) "eco:relatorio:evolucao"))).perform(scrollTo(), click());
        onView(withTagValue(is((Object) "eco:relatorio:sem-media")))
                .perform(scrollTo()).check(matches(isDisplayed()))
                .check(matches(withText(containsString("nao disponivel"))));
    }

    @Test
    public void distribuicao_diaria_mostra_quartis_e_media_de_faixas_com_amostras() {
        OperacaoLocal operacao = ((EcoAplicacao) contexto.getApplicationContext()).operacao();
        operacao.configurarFonteClientesWifi(new FonteClientesWifi() {
            @Override
            public List<br.com.caracore.eco.dominio.RelatorioCobertura.AmostraWifi> consultarAmostras(
                    long inicio, long fim) {
                long hora = 60 * MINUTO;
                return Arrays.asList(
                        new br.com.caracore.eco.dominio.RelatorioCobertura.AmostraWifi(fim - 4 * hora, 0),
                        new br.com.caracore.eco.dominio.RelatorioCobertura.AmostraWifi(fim - 3 * hora, 2),
                        new br.com.caracore.eco.dominio.RelatorioCobertura.AmostraWifi(fim - 2 * hora, 4),
                        new br.com.caracore.eco.dominio.RelatorioCobertura.AmostraWifi(fim - hora, 10));
            }
        });
        abrirTela();
        apertar("eco:navegacao:estatisticas");
        escolherSpinner("eco:relatorio:fonte", 1);
        assertEquals("Distribuicao do pico de clientes por hora",
                texto("eco:relatorio:distribuicao:titulo"));
        String resumo = texto("eco:relatorio:distribuicao:resumo");
        assertTrue(resumo.contains("Faixas completas com amostras: 4/24"));
        assertTrue(resumo.contains("Minimo 0 | Q1 1,50 | Mediana 3,00 | Q3 5,50 | Maximo 10 | Media 4,00"));
        assertEquals("10 clientes no pico", texto("eco:relatorio:destaque"));
        assertEquals(1, ((ViewGroup) primeira("eco:relatorio:distribuicao:grafico")).getChildCount());
        assertEquals(View.GONE, visibilidade("eco:relatorio:grafico:passagens"));
        apertar("eco:relatorio:evolucao");
        assertEquals(View.VISIBLE, visibilidade("eco:relatorio:grafico:passagens"));
        apertar("eco:relatorio:evolucao");
        assertEquals(View.GONE, visibilidade("eco:relatorio:grafico:passagens"));

        escolherSpinner("eco:relatorio:periodo", 1);
        assertEquals("Distribuicao do pico de clientes por dia",
                texto("eco:relatorio:distribuicao:titulo"));
        escolherSpinner("eco:relatorio:periodo", 2);
        assertTrue(texto("eco:relatorio:distribuicao:resumo").contains("Faixas completas com amostras:"));
    }

    @Test
    public void relatorio_wifi_exibe_pico_e_estimativa_em_cada_periodo_e_limpa_dados_antigos() {
        OperacaoLocal operacao = ((EcoAplicacao) contexto.getApplicationContext()).operacao();
        operacao.configurarFonteClientesWifi(new FonteClientesWifi() {
            @Override
            public List<br.com.caracore.eco.dominio.RelatorioCobertura.AmostraWifi> consultarAmostras(
                    long inicio, long fim) {
                long primeiro = fim - Math.min(60_000L, (fim - inicio) / 2);
                long segundo = primeiro + Math.min(30_000L, (fim - primeiro) / 2);
                return Arrays.asList(
                        new br.com.caracore.eco.dominio.RelatorioCobertura.AmostraWifi(primeiro, 3, 2),
                        new br.com.caracore.eco.dominio.RelatorioCobertura.AmostraWifi(segundo, 2, 0));
            }
        });
        abrirTela();
        apertar("eco:navegacao:estatisticas");
        escolherSpinner("eco:relatorio:fonte", 1);
        for (int periodo = 0; periodo < 3; periodo++) {
            escolherSpinner("eco:relatorio:periodo", periodo);
            assertEquals("Pico de clientes conectados", texto("eco:relatorio:titulo:passagens"));
            assertEquals("Permanencia estimada (roteador)", texto("eco:relatorio:titulo:permanencia"));
            assertEquals("3 clientes no pico", texto("eco:relatorio:destaque"));
            assertTrue(texto("eco:relatorio:resumo").contains("Novas conexoes: 2"));
            assertTrue(linhasDoRelatorio("eco:relatorio:linha:permanencia") > 0);
            assertFalse(textos("eco:relatorio:valor:permanencia").stream().allMatch("-"::equals));
            assertEquals(0, todas("eco:relatorio:sem-media").size());
        }

        operacao.configurarFonteClientesWifi(new FonteClientesWifi() {
            @Override
            public List<br.com.caracore.eco.dominio.RelatorioCobertura.AmostraWifi> consultarAmostras(
                    long inicio, long fim) {
                return Collections.emptyList();
            }
        });
        escolherSpinner("eco:relatorio:periodo", 0);
        assertEquals(0, linhasDoRelatorio("eco:relatorio:linha:permanencia"));
        assertTrue(texto("eco:relatorio:sem-media").contains("nao disponivel"));
        assertTrue(texto("eco:relatorio:sem-wifi").contains("Sem amostras"));
        operacao.selecionarFonteCobertura(
                br.com.caracore.eco.dominio.RelatorioCobertura.Fonte.BLUETOOTH, System.currentTimeMillis());
        escolherSpinner("eco:relatorio:fonte", 0);
        assertEquals("Passagens detectadas", texto("eco:relatorio:titulo:passagens"));
    }

    @Test
    public void pessoa_alterna_entre_operacao_e_estatisticas_sem_perder_periodo() {
        AccessibilityChecks.enable().setRunChecksFromRootView(false);
        abrirTela();
        assertEquals(View.VISIBLE, visibilidade("eco:area:operacao"));
        assertEquals(View.GONE, visibilidade("eco:area:estatisticas"));
        onView(withTagValue(is((Object) "eco:navegacao:estatisticas"))).perform(click());
        onView(withTagValue(is((Object) "eco:relatorio:periodo"))).check(matches(isDisplayed()))
                .perform(click());
        onData(is((Object) "Semana")).inRoot(isPlatformPopup()).perform(click());
        assertTrue(texto("eco:relatorio:intervalo").startsWith("Semana atual: "));
        onView(withTagValue(is((Object) "eco:navegacao:operacao"))).perform(click());
        assertEquals(View.VISIBLE, visibilidade("eco:area:operacao"));
        assertEquals(View.GONE, visibilidade("eco:area:estatisticas"));
        onView(withTagValue(is((Object) "eco:navegacao:estatisticas"))).perform(click());
        assertTrue(texto("eco:relatorio:intervalo").startsWith("Semana atual: "));
        pressBack();
        assertEquals(View.VISIBLE, visibilidade("eco:area:operacao"));
        assertEquals(View.GONE, visibilidade("eco:area:estatisticas"));
        onView(withTagValue(is((Object) "eco:navegacao:estatisticas"))).perform(click());
        assertTrue(texto("eco:relatorio:intervalo").startsWith("Semana atual: "));
    }

    @Test
    public void pessoa_cadastra_etiqueta_e_registra_entrada_e_saida_pela_tela() {
        AccessibilityChecks.enable().setRunChecksFromRootView(false);
        abrirTela();

        onView(withTagValue(is((Object) "eco:campo:etiqueta")))
                .perform(scrollTo(), replaceText("TAG-UX1"));
        onView(withTagValue(is((Object) "eco:campo:apelido")))
                .perform(scrollTo(), replaceText("Mesa da janela"));
        closeSoftKeyboard();

        onView(withTagValue(is((Object) "eco:botao:entrada"))).perform(scrollTo(), click());
        onView(withTagValue(is((Object) "eco:linha:acao")))
                .check(matches(withText(containsString("escolha a zona"))));
        assertEquals(0, contar("sessao"));

        onView(withTagValue(is((Object) "eco:seletor:zona"))).perform(scrollTo(), click());
        onData(containsString("SALAO")).inRoot(isPlatformPopup()).perform(click());
        onView(withTagValue(is((Object) "eco:botao:entrada"))).perform(scrollTo(), click());
        onView(withTagValue(is((Object) "eco:linha:acao")))
                .check(matches(withText(containsString("CADASTRAR"))));
        assertEquals(0, contar("sessao"));

        onView(withTagValue(is((Object) "eco:botao:cadastrar"))).perform(scrollTo(), click());
        assertEquals(1, contar("tag WHERE codigo = 'TAG-UX1'"));

        onView(withTagValue(is((Object) "eco:botao:entrada"))).perform(scrollTo(), click());
        onView(withTagValue(is((Object) "eco:valor:presentes"))).check(matches(withText("1")));
        assertTrue(textos("eco:linha:pessoa").get(0).contains("Mesa da janela"));

        onView(withTagValue(is((Object) "eco:botao:saida-linha"))).perform(scrollTo(), click());
        onView(withTagValue(is((Object) "eco:valor:presentes"))).check(matches(withText("0")));
        onView(withTagValue(is((Object) "eco:valor:atendidas"))).check(matches(withText("1")));
        assertEquals(1, contar("sessao WHERE codigo_tag = 'TAG-UX1' AND saida_em IS NOT NULL"));
    }

    // ------------------------------------------------------------------ cadastro e entrada

    @Test
    public void o_apelido_amigavel_vem_do_cadastro_e_a_linha_de_saida_fecha_a_visita() {
        abrirTela();
        escrever("eco:campo:etiqueta", "TAG-UI1");
        escrever("eco:campo:apelido", "Mesa do fundo");

        escolherZona(0);
        apertar("eco:botao:entrada");
        assertTrue("com filtro Todas a tecla recusa em vez de chutar uma zona: " + texto("eco:linha:acao"),
                texto("eco:linha:acao").contains("recusa: escolha a zona"));
        assertEquals("e nao escreve nada", 0, contar("sessao"));

        escolherZona(1);
        apertar("eco:botao:entrada");
        assertTrue("entrada de etiqueta desconhecida nomeia o remedio: " + texto("eco:linha:acao"),
                texto("eco:linha:acao").contains("CADASTRAR"));
        assertEquals("a tecla recusada nao deixa visita nem transicao solta", 0, contar("sessao"));
        assertEquals(0, contar("transicao"));

        apertar("eco:botao:cadastrar");
        assertEquals("uma linha na tabela tag", 1, contar("tag"));
        assertEquals("com o apelido que o caixa digitou", "Mesa do fundo", valor("SELECT rotulo FROM tag"));

        apertar("eco:botao:entrada");
        assertEquals("o cartao conta a visita pelo arquivo", "1", texto("eco:valor:presentes"));
        assertEquals("quem esta sentado", 1, todas("eco:linha:pessoa").size());
        assertTrue("a lista mostra o apelido, nao so a etiqueta: " + textos("eco:linha:pessoa"),
                textos("eco:linha:pessoa").get(0).contains("Mesa do fundo"));
        assertEquals("e a linha tem o proprio botao de saida", 1, todas("eco:botao:saida-linha").size());
        assertEquals("o tempo medio continua sem visita fechada",
                PainelDeGestao.SEM_MEDIO, texto("eco:valor:medio"));

        apertar("eco:botao:saida-linha");
        assertEquals("a visita saiu da lista de presentes", "0", texto("eco:valor:presentes"));
        assertEquals("e entrou na de atendidas", "1", texto("eco:valor:atendidas"));
        assertEquals("a media do dia agora existe: " + texto("eco:valor:medio"),
                "< 1 s", texto("eco:valor:medio"));
        assertEquals(1, todas("eco:linha:pessoa").size());
        assertTrue("o historico traz a saida: " + textos("eco:linha:pessoa"),
                textos("eco:linha:pessoa").get(0).contains("| saiu "));
        assertEquals(1, contar("sessao WHERE saida_em IS NOT NULL"));

        Log.i(TAG, "tela t2 acao=" + texto("eco:linha:acao"));
    }

    @Test
    public void modo_dormir_mantem_presenca_bloqueia_operacao_e_persiste_ate_acordar() {
        abrirTela();
        assertEquals("Operacao acordada", texto("eco:estado:operacao"));

        apertar("eco:botao:sono");
        assertTrue(texto("eco:estado:operacao").contains("Operacao dormindo"));
        assertEquals("Acordar operacao", texto("eco:botao:sono"));
        assertFalse(habilitada("eco:botao:entrada"));
        assertFalse(habilitada("eco:botao:cadastrar"));
        assertFalse(habilitada("eco:campo:etiqueta"));
        assertEquals(0, contar("sessao"));
        assertTrue(valor("SELECT valor FROM config WHERE chave = "
                + EsquemaBanco.texto(EsquemaBanco.CHAVE_MODO_SONO)).startsWith("1|D|"));
        assertTrue("o modo persiste e volta ativo mesmo em nova instancia",
                OperacaoLocal.abrir(contexto).estaDormindo());

        apertar("eco:botao:sono");
        assertEquals("Operacao acordada", texto("eco:estado:operacao"));
        assertEquals("Dormir operacao", texto("eco:botao:sono"));
        assertTrue(habilitada("eco:botao:entrada"));
        assertTrue(valor("SELECT valor FROM config WHERE chave = "
                + EsquemaBanco.texto(EsquemaBanco.CHAVE_MODO_SONO)).startsWith("1|A|-1|"));
    }

    // ------------------------------------------------------------------ E4 pela tela

    @Test
    public void a_tecla_de_saida_fecha_a_visita_que_volta_do_arquivo_sem_recriar_nada() {
        long agora = System.currentTimeMillis();
        OperacaoLocal semeia = OperacaoLocal.abrir(contexto);
        semeia.cadastrarEtiqueta("TAG-UI2", "", "Mesa da janela", agora);
        semeia.marcarEntrada("TAG-UI2", OperacaoLocal.ZONA_RECINTO, agora - 5 * MINUTO);
        assertEquals("a fixture abriu uma visita no arquivo", 1, contar("sessao WHERE saida_em IS NULL"));
        String idAntes = valor("SELECT id_local FROM sessao");

        abrirTela();
        assertEquals("o cartao le o arquivo, nao a memoria do app", "1", texto("eco:valor:presentes"));
        apertar("eco:botao:atualizar");
        assertTrue("reler o arquivo devolve a visita ao motor: " + texto("eco:linha:acao"),
                texto("eco:linha:acao").contains("motor montado so com o que esta no arquivo"));

        apertar("eco:botao:saida-linha");
        assertTrue("a saida do caixa fecha o que voltou do arquivo: " + texto("eco:linha:acao"),
                texto("eco:linha:acao").contains("-> SAIDA"));
        assertEquals("nenhuma visita fica aberta", 0, contar("sessao WHERE saida_em IS NULL"));
        assertEquals("a mesma linha, nao uma segunda", 1, contar("sessao"));
        assertEquals("a mesma visita, nao uma nova conta", idAntes, valor("SELECT id_local FROM sessao"));
        assertEquals("FECHADA", valor("SELECT estado FROM sessao"));
        assertEquals("MANUAL", valor("SELECT confianca_saida FROM sessao"));
        assertEquals("a saida manual esta vinculada a visita", 1,
                contar("transicao WHERE tipo = 'SAIDA' AND confianca = 'MANUAL'"
                        + " AND sessao_id IS NOT NULL"));
        assertEquals("nada sobrou sem visita", 0, contar("transicao WHERE sessao_id IS NULL"));
        assertEquals("os zero avisos de cinco minutos de mesa", 0,
                contar("alerta WHERE resolvido_em IS NULL"));
        assertEquals("0", texto("eco:valor:presentes"));
        assertEquals("1", texto("eco:valor:atendidas"));
        assertTrue("o historico traz o apelido: " + textos("eco:linha:pessoa"),
                textos("eco:linha:pessoa").get(0).contains("Mesa da janela"));
        assertEquals("o esquema continua no 1", "1", valor("PRAGMA user_version"));

        Log.i(TAG, "tela t4 idAntes=" + idAntes + " transicoes=" + contar("transicao"));
    }

    // ------------------------------------------------------------------ sobra

    @Test
    public void a_faixa_de_sobra_acende_com_leitura_avulsa_e_entrega_a_etiqueta_ao_campo() {
        long agora = System.currentTimeMillis();
        abrirTela();
        arquivo.executar("INSERT INTO transicao (chave_serie, codigo_tag, codigo_zona, tipo, instante_fato,"
                + " instante_decisao, confianca, motivo, votos_dentro, votos_fora, rssi_ultimo, tecnologia,"
                + " sessao_id, gravada_em) VALUES ('S-UI/TAG-UI3', 'TAG-UI3', 'SALAO', 'ENTRADA', " + agora
                + ", " + agora + ", 'BAIXA', 'etiqueta fora do catalogo', 1, 0, -70, 'BLE', NULL, " + agora + ")");
        apertar("eco:botao:atualizar");

        assertEquals(View.VISIBLE, visibilidade("eco:aviso:sobra"));
        assertTrue("a faixa precisa contar: " + texto("eco:aviso:texto"),
                texto("eco:aviso:texto").contains("Registros sem visita no arquivo: 1"));

        apertar("eco:aviso:avulsa");
        assertEquals("a etiqueta avulsa vem para o campo", "TAG-UI3", texto("eco:campo:etiqueta"));
        apertar("eco:botao:cadastrar");
        assertEquals("ela vira catalogo", 1, contar("tag"));
        assertEquals("e a leitura antiga continua onde estava: cadastro olha para a frente",
                1, contar("transicao WHERE sessao_id IS NULL"));

        escolherZona(1);
        apertar("eco:botao:entrada");
        assertEquals("a proxima leitura, essa sim, nasce vinculada",
                1, contar("transicao WHERE sessao_id IS NOT NULL"));
        assertEquals("1", texto("eco:valor:presentes"));
        assertEquals("a faixa nao desliga enquanto houver a avulsa de antes",
                View.VISIBLE, visibilidade("eco:aviso:sobra"));
    }

    // ------------------------------------------------------------------ gaveta

    @Test
    public void a_gaveta_tecnica_so_monta_o_dump_quem_a_pede() {
        abrirTela();
        assertEquals(View.GONE, visibilidade("eco:gaveta:corpo"));
        assertTrue("o botao diz como abrir: " + texto("eco:gaveta:botao"),
                texto("eco:gaveta:botao").contains("aperte para abrir"));

        apertar("eco:gaveta:botao");
        assertEquals(View.VISIBLE, visibilidade("eco:gaveta:corpo"));
        assertTrue("aberta, a gaveta tem de dizer como fechar: " + texto("eco:gaveta:botao"),
                texto("eco:gaveta:botao").contains("aperte para fechar"));
        String dump = texto("eco:gaveta:corpo");
        assertTrue("o dump perdeu a conta do arquivo: " + dump, dump.contains("no arquivo: sessoes="));
        assertTrue("o dump perdeu o fuso: " + dump, dump.contains("fuso de instalacao: "));
        assertTrue(dump.contains("esquema v" + EcoBanco.VERSAO));

        apertar("eco:gaveta:botao");
        assertEquals(View.GONE, visibilidade("eco:gaveta:corpo"));
        assertTrue("fechada, a gaveta volta a dizer como abrir: " + texto("eco:gaveta:botao"),
                texto("eco:gaveta:botao").contains("aperte para abrir"));
    }

    // ------------------------------------------------------------------ instrumentos

    private void abrirTela() {
        Intent intencao = new Intent(contexto, TelaOperacaoLocal.class);
        intencao.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        tela = InstrumentationRegistry.getInstrumentation().startActivitySync(intencao);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        pararRelogio();
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }

    private void pararRelogio() {
        contexto.stopService(new Intent(contexto, ServicoTurnoLocal.class));
        contexto.stopService(new Intent(contexto, ServicoLeituraBluetooth.class));
    }

    private void escolherZona(final int posicao) {
        naTela(new Runnable() {
            @Override
            public void run() {
                ((Spinner) procurar(tela.getWindow().getDecorView(), "eco:seletor:zona")).setSelection(posicao);
            }
        });
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }

    private void escolherSpinner(final String marca, final int posicao) {
        naTela(new Runnable() {
            @Override
            public void run() {
                ((Spinner) procurar(tela.getWindow().getDecorView(), marca)).setSelection(posicao);
            }
        });
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }

    private int linhasDoRelatorio(final String marca) {
        final int[] valor = new int[1];
        naTela(new Runnable() {
            @Override
            public void run() {
                List<View> linhas = new ArrayList<View>();
                procurarTudo(tela.getWindow().getDecorView(), marca, linhas);
                valor[0] = linhas.size();
            }
        });
        return valor[0];
    }

    private void escrever(final String marca, final String valor) {
        final String alvo = marca;
        final String conteudo = valor;
        naTela(new Runnable() {
            @Override
            public void run() {
                View campo = procurar(tela.getWindow().getDecorView(), alvo);
                assertNotNull("campo sem marca: " + alvo, campo);
                ((EditText) campo).setText(conteudo);
            }
        });
    }

    private void apertar(final String marca) {
        final String alvo = marca;
        naTela(new Runnable() {
            @Override
            public void run() {
                View vista = procurar(tela.getWindow().getDecorView(), alvo);
                assertNotNull("vista sem marca: " + alvo, vista);
                assertTrue("vista desabilitada: " + alvo, vista.isEnabled());
                vista.performClick();
            }
        });
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }

    private View primeira(final String marca) {
        final View[] achado = new View[1];
        naTela(new Runnable() {
            @Override
            public void run() {
                achado[0] = procurar(tela.getWindow().getDecorView(), marca);
            }
        });
        return achado[0];
    }

    private List<View> todas(final String marca) {
        final List<View> achados = new ArrayList<View>();
        final String alvo = marca;
        naTela(new Runnable() {
            @Override
            public void run() {
                procurarTudo(tela.getWindow().getDecorView(), alvo, achados);
            }
        });
        return achados;
    }

    private int visibilidade(final String marca) {
        final int[] valor = new int[1];
        final String alvo = marca;
        naTela(new Runnable() {
            @Override
            public void run() {
                View vista = procurar(tela.getWindow().getDecorView(), alvo);
                assertNotNull("vista sem marca: " + alvo, vista);
                valor[0] = vista.getVisibility();
            }
        });
        return valor[0];
    }

    private boolean habilitada(final String marca) {
        final boolean[] valor = new boolean[1];
        naTela(new Runnable() {
            @Override
            public void run() {
                View vista = procurar(tela.getWindow().getDecorView(), marca);
                assertNotNull("vista sem marca: " + marca, vista);
                valor[0] = vista.isEnabled();
            }
        });
        return valor[0];
    }

    /** O texto de um TextView (ou Button, que tambem e TextView) marcado. */
    private String texto(final String marca) {
        final String[] valor = new String[1];
        final String alvo = marca;
        naTela(new Runnable() {
            @Override
            public void run() {
                View vista = procurar(tela.getWindow().getDecorView(), alvo);
                assertNotNull("vista sem marca: " + alvo, vista);
                valor[0] = ((TextView) vista).getText().toString();
            }
        });
        return valor[0];
    }

    private List<String> textos(final String marca) {
        final List<String> saida = new ArrayList<String>();
        final String alvo = marca;
        naTela(new Runnable() {
            @Override
            public void run() {
                List<View> achados = new ArrayList<View>();
                procurarTudo(tela.getWindow().getDecorView(), alvo, achados);
                for (View vista : achados) {
                    saida.add(((TextView) vista).getText().toString());
                }
            }
        });
        return saida;
    }

    /** Toda leitura de vista acontece no fio da tela. */
    private void naTela(Runnable trabalho) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(trabalho);
    }

    private static View procurar(View raiz, String marca) {
        if (marca.equals(raiz.getTag())) {
            return raiz;
        }
        if (raiz instanceof ViewGroup) {
            ViewGroup grupo = (ViewGroup) raiz;
            for (int i = 0; i < grupo.getChildCount(); i++) {
                View achado = procurar(grupo.getChildAt(i), marca);
                if (achado != null) {
                    return achado;
                }
            }
        }
        return null;
    }

    private static void procurarTudo(View raiz, String marca, List<View> acumulador) {
        if (marca.equals(raiz.getTag())) {
            acumulador.add(raiz);
        }
        if (raiz instanceof ViewGroup) {
            ViewGroup grupo = (ViewGroup) raiz;
            for (int i = 0; i < grupo.getChildCount(); i++) {
                procurarTudo(grupo.getChildAt(i), marca, acumulador);
            }
        }
    }

    private String valor(String sql) {
        List<Executor.Fila> linhas = arquivo.consultar(sql);
        assertTrue("consulta sem linha: " + sql, linhas.size() > 0);
        return linhas.get(0).texto(0);
    }

    /** `contar("alerta WHERE resolvido_em IS NULL")` vale: o complemento vai colado no FROM. */
    private int contar(String deOnde) {
        return Integer.parseInt(valor("SELECT COUNT(*) FROM " + deOnde).trim());
    }
}
