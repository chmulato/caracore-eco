// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.eco.aparelho;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.util.Log;

import androidx.test.platform.app.InstrumentationRegistry;

import br.com.caracore.eco.dados.EsquemaBanco;
import br.com.caracore.eco.dados.Executor;
import br.com.caracore.eco.dominio.RelatorioCobertura;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.util.List;

/**
 * A cartilha de aparelho dos achados da bancada: E1 (etiqueta cadastrada),
 * E2 (avaliacao de alertas no ciclo), E3 (fuso de instalacao na primeira
 * abertura) e E4 (saida de visita restaurada).
 *
 * Por que ela nao e so a cartilha de mesa: os achados nasceram do fio
 * {@code motor -> projetor -> arquivo -> recompositor} atravessando o
 * {@code SQLiteOpenHelper} do Android, e a {@code EcoBancoInstrumentadoTest} ja
 * mostrou que o SQLite de mesa aceita por qualquer porta o que o aparelho so
 * aceita pelo {@code rawQuery}. Conferir E1/E2/E3 so na mesa deixaria o mesmo
 * buraco que o pacote 1.0.0 deixou: a conta fecha no instrumento e estoura no
 * caixa.
 *
 * O que cada caso cobra, no arquivo de verdade:
 * - E1: o fluxo do caixa inteiro, com a mesma etiqueta: ENTRADA sem cadastro
 *   devolve recusa com nome e remedio e nao escreve nada; CADASTRAR vira linha na
 *   tabela {@code tag}; a ENTRADA seguinte vira linha em {@code sessao} com a
 *   transicao vinculada. O que nao pode acontecer -- e acontecia antes da guarda
 *   na tela -- e a tecla recusada deixar o rastreador da tag em "presente", porque
 *   ai a segunda ENTRADA devolve "ja estava registrado como presente" e a visita
 *   nunca abre. A trilha de radio continua como a bancada prova (cenario L da
 *   camada de dados): tag ouvida fora do catalogo fica como leitura avulsa;
 * - E2: uma visita quatro horas sentada abre os tres niveis da regra de visita
 *   numa passada, a passada seguinte nao abre nenhum, o app reaberto no meio do
 *   turno continua com os tres na memoria sem gravar linha quarta (o
 *   {@code restaurar()}), e fechar a visita encerra os tres em vez de apaga-los;
 * - E3: a primeira abertura de uma casa zerada grava {@code fuso_instalacao} e
 *   anuncia "casinha semeada agora"; a reabertura no mesmo arquivo le a chave em
 *   vez de reescreve-la, e o {@code user_version} continua 1 nos dois caminhos.
 *
 * Cada caso apaga o banco do pacote antes, igual a cartilha do {@code EcoBanco}:
 * {@code OperacaoLocal.abrir} so prova a primeira abertura se a primeira
 * abertura realmente acontece.
 */
public class OperacaoLocalInstrumentadoTest {

    private static final String TAG = "ecoqa-e1e2e3";

    private static final long MINUTO = 60_000L;
    private static final long HORA = 60 * MINUTO;

    private Context contexto;
    private EcoBanco leitura;

    @Before
    public void apagarOArquivo() {
        contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        contexto.deleteDatabase(EcoBanco.ARQUIVO);
        File pasta = contexto.getDatabasePath(EcoBanco.ARQUIVO).getParentFile();
        new File(pasta, EcoBanco.ARQUIVO + "-wal").delete();
        new File(pasta, EcoBanco.ARQUIVO + "-shm").delete();
        leitura = null;
    }

    @After
    public void fechar() {
        if (leitura != null) {
            leitura.close();
        }
    }

    // ------------------------------------------------------------------ E3

    @Test
    public void e3_a_primeira_abertura_anota_o_fuso_e_a_reabertura_le_em_vezes_de_reescrever() {
        long agora = System.currentTimeMillis();
        OperacaoLocal operacao = OperacaoLocal.abrir(contexto);
        abrirLeitura();

        assertEquals("VERSAO do esquema no arquivo", String.valueOf(EcoBanco.VERSAO),
                valor("PRAGMA user_version"));
        assertEquals("as 11 chaves do padrao mais o fuso da instalacao", 12, contar("config"));

        String fuso = valor("SELECT valor FROM config WHERE chave = '"
                + EsquemaBanco.CHAVE_FUSO_INSTALACAO + "'");
        assertTrue("fuso de instalacao nao chegou ao arquivo: [" + fuso + "]", fuso != null && fuso.length() > 0);

        String painel = operacao.painel(agora);
        assertTrue("a casa recem-criada nao pode se anunciar como 'ja existia': " + painel,
                painel.contains("casinha semeada agora"));
        assertFalse("o painel ainda diz 'ja existia': " + painel, painel.contains("ja existia"));
        assertTrue("o painel nao mostra o fuso anotado nesta abertura: " + painel,
                painel.contains("fuso de instalacao: " + fuso + " (anotado nesta abertura)"));

        OperacaoLocal reaberta = OperacaoLocal.abrir(contexto);
        assertEquals("reabrir nao pode trocar a chave de fuso do arquivo", fuso,
                valor("SELECT valor FROM config WHERE chave = '" + EsquemaBanco.CHAVE_FUSO_INSTALACAO + "'"));
        assertEquals("reabrir nao pode escrever uma chave nova", 12, contar("config"));
        assertTrue("a segunda abertura tem de dizer que o fuso ja estava la: " + reaberta.painel(agora),
                reaberta.painel(agora).contains("(ja estava no arquivo)"));

        Log.i(TAG, "e3 fuso=" + fuso + " config=" + contar("config"));
    }

    // ------------------------------------------------------------------ E1

    @Test
    public void e1_cadastrar_etiqueta_e_o_degrau_entre_a_tecla_e_a_visita() {
        long agora = System.currentTimeMillis();
        OperacaoLocal operacao = OperacaoLocal.abrir(contexto);
        abrirLeitura();

        assertEquals("casa nova nao tem etiqueta", 0, contar("tag"));

        String recusa = operacao.marcarEntrada("TAG-QA1", OperacaoLocal.ZONA_RECINTO, agora);
        assertTrue("a recusa tem de nomear o motivo: " + recusa,
                recusa.contains("sem cadastro ativo no catalogo"));
        assertTrue("e o remedio, que e a tecla de cadastro: " + recusa, recusa.contains("CADASTRAR"));
        assertEquals("etiqueta desconhecida nao abre visita", 0, contar("sessao"));
        assertEquals("e a tecla recusada nao escreve transicao solta", 0, contar("transicao"));

        String cadastro = operacao.cadastrarEtiqueta("TAG-QA1", "", "", agora);
        assertTrue("cadastro novo tem de dizer que a linha e nova: " + cadastro,
                cadastro.contains("- linha nova"));
        assertEquals("uma linha na tabela tag", 1, contar("tag"));
        assertEquals("objeto fisico, nunca nome de pessoa", "MESA",
                valor("SELECT unidade FROM tag WHERE codigo = 'TAG-QA1'"));
        assertEquals("sem objeto digitado, a etiqueta e o proprio objeto", "TAG-QA1",
                valor("SELECT codigo_objeto FROM tag WHERE codigo = 'TAG-QA1'"));

        String entrada = operacao.marcarEntrada("TAG-QA1", OperacaoLocal.ZONA_RECINTO, agora);
        assertTrue("a entrada depois do cadastro mostra a visita: " + entrada,
                entrada.contains("TAG-QA1 em " + OperacaoLocal.ZONA_RECINTO + " ha 0min"));
        assertEquals("uma visita aberta no arquivo", 1, contar("sessao"));
        assertEquals("da etiqueta certa", "TAG-QA1", valor("SELECT codigo_tag FROM sessao"));
        assertEquals("com a transicao vinculada a ela", 1, contar("transicao WHERE sessao_id IS NOT NULL"));
        assertEquals("e sem nada sobrado da tecla recusada", 0, contar("transicao WHERE sessao_id IS NULL"));
        assertEquals("e sem visita duplicada", 1, contar("sessao"));
        String retoque = operacao.cadastrarEtiqueta("TAG-QA1", "", "Mesa do fundo", agora);
        assertTrue("re-cadastro tem de dizer que atualizou: " + retoque,
                retoque.contains("linha ja existia, atualizada"));
        assertEquals("sem segunda linha (tag.codigo e UNIQUE)", 1, contar("tag"));
        assertEquals("com o rotulo novo gravado", "Mesa do fundo",
                valor("SELECT rotulo FROM tag WHERE codigo = 'TAG-QA1'"));

        Log.i(TAG, "e1 tags=" + contar("tag") + " sessoes=" + contar("sessao") + " entrada=" + entrada);
    }

    // ------------------------------------------------------------------ E2

    @Test
    public void e2_o_aviso_apita_uma_vez_e_reabrir_o_app_nao_o_faz_apitar_de_novo() {
        long agora = System.currentTimeMillis();
        OperacaoLocal operacao = OperacaoLocal.abrir(contexto);
        abrirLeitura();

        operacao.cadastrarEtiqueta("TAG-QA2", "", "", agora);
        long entradaEm = agora - 4 * HORA;
        operacao.marcarEntrada("TAG-QA2", OperacaoLocal.ZONA_RECINTO, entradaEm);
        assertEquals("a visita abriu", 1, contar("sessao"));
        assertEquals("recem-entrada nao viola regra de tempo", 0, contar("alerta"));

        int disparados = operacao.avaliarAlertas(agora);
        assertEquals("quatro horas de mesa sentada abre os tres niveis da regra de visita", 3,
                disparados);
        assertEquals("e as tres linhas vao para o arquivo", 3, contar("alerta"));
        assertEquals("todas abertas", 3, contar("alerta WHERE resolvido_em IS NULL"));
        assertTrue("o painel tem de contar os avisos abertos: " + operacao.painel(agora),
                operacao.painel(agora).contains("avisos abertos do avaliador: 3"));

        assertEquals("a passada seguinte nao re-dispara o mesmo nivel", 0,
                operacao.avaliarAlertas(agora + MINUTO));
        assertEquals("nem escreve linha de aviso repetido", 3, contar("alerta"));

        OperacaoLocal reaberto = OperacaoLocal.abrir(contexto);
        assertEquals("reabrir o app no meio do turno nao duplica o aviso gravado", 3, contar("alerta"));
        assertTrue("nem esquece o que ja estava aberto: " + reaberto.painel(agora + 2 * MINUTO),
                reaberto.painel(agora + 2 * MINUTO).contains("avisos abertos do avaliador: 3"));
        assertEquals("a reabertura nao gravou nada", 3, contar("alerta"));

        String saida = operacao.marcarSaida("TAG-QA2", agora + 3 * MINUTO);
        assertTrue("a tecla do caixa fecha a visita ao vivo: " + saida, saida.contains("-> SAIDA"));
        assertEquals("fechar a visita encerra os tres avisos", 0, contar("alerta WHERE resolvido_em IS NULL"));
        assertEquals("sem apagar a prova do que aconteceu", 3, contar("alerta"));

        Log.i(TAG, "e2 alertas=" + contar("alerta") + " abertos="
                + contar("alerta WHERE resolvido_em IS NULL"));
    }

    /**
     * E4: a saida manual de uma visita restaurada fecha a linha original e
     * resolve os alertas restaurados, sem recriar entrada nem perder a prova.
     * A histerese de radio continua dependendo de novas amostras.
     *
     * O que a reexecucao no aparelho achou, e o caso agora pinha: a visita
     * restaurada tem de acabar com UM trecho de residencia, o mesmo que ja estava
     * no arquivo. Sem o aviso de restauracao no ouvidor, a saida reinseria o
     * trecho restaurado ja fechado e deixava o original aberto para sempre, e a
     * mesma pessoa aparecia duas vezes no relatorio de trechos.
     */
    @Test
    public void e4_a_tecla_saida_fecha_visita_e_alertas_restaurados_do_arquivo() {
        long agora = System.currentTimeMillis();
        long entradaEm = agora - 4 * HORA;
        OperacaoLocal operacao = OperacaoLocal.abrir(contexto);
        abrirLeitura();

        operacao.cadastrarEtiqueta("TAG-QA3", "", "", agora);
        operacao.marcarEntrada("TAG-QA3", OperacaoLocal.ZONA_RECINTO, entradaEm);
        assertEquals(1, contar("sessao WHERE saida_em IS NULL"));
        assertEquals(3, operacao.avaliarAlertas(agora));
        assertEquals(3, contar("alerta WHERE resolvido_em IS NULL"));
        String idLocal = valor("SELECT id_local FROM sessao");

        OperacaoLocal reaberto = OperacaoLocal.abrir(contexto);
        assertEquals("a restauracao nao reanuncia entrada", 1, contar("transicao"));
        assertEquals("nem duplica alertas", 3, contar("alerta"));
        assertEquals(3, contar("alerta WHERE resolvido_em IS NULL"));
        String saidaDepoisDoReinicio = reaberto.marcarSaida("TAG-QA3", agora);
        assertTrue("o motor restaurado deve reconhecer a saida: " + saidaDepoisDoReinicio,
                saidaDepoisDoReinicio.contains("-> SAIDA (operador marcou saida)"));
        assertEquals("nao nasce uma segunda visita", 1, contar("sessao"));
        assertEquals(idLocal, valor("SELECT id_local FROM sessao"));
        assertEquals("FECHADA", valor("SELECT estado FROM sessao"));
        assertEquals(String.valueOf(entradaEm), valor("SELECT entrada_em FROM sessao"));
        assertEquals(String.valueOf(agora), valor("SELECT saida_em FROM sessao"));
        assertEquals("MANUAL", valor("SELECT confianca_saida FROM sessao"));
        assertEquals(String.valueOf(entradaEm), valor("SELECT ultimo_avistamento_em FROM sessao"));
        assertEquals("entrada e saida, sem fato inventado", 2, contar("transicao"));
        assertEquals("a saida manual esta vinculada a mesma visita", 1,
                contar("transicao t JOIN sessao s ON t.sessao_id = s.id"
                        + " WHERE t.tipo = 'SAIDA' AND t.tecnologia = 'MANUAL'"
                        + " AND t.confianca = 'MANUAL' AND t.instante_fato = " + agora));
        assertEquals(0, contar("transicao WHERE sessao_id IS NULL"));
        assertEquals("os tres avisos ficam preservados", 3, contar("alerta"));
        assertEquals("e resolvidos no toque", 3, contar("alerta WHERE resolvido_em = " + agora));
        assertEquals(0, contar("alerta WHERE resolvido_em IS NULL"));
        assertEquals("1", valor("PRAGMA user_version"));

        String saidaRepetida = reaberto.marcarSaida("TAG-QA3", agora + MINUTO);
        assertTrue("uma segunda saida nao deve criar fato: " + saidaRepetida,
                saidaRepetida.contains("-> NENHUMA"));
        OperacaoLocal reabertoDeNovo = OperacaoLocal.abrir(contexto);
        assertEquals(0, reabertoDeNovo.motor().abertas().size());
        assertEquals(2, contar("transicao"));
        assertEquals(3, contar("alerta"));
        assertEquals(0, contar("alerta WHERE resolvido_em IS NULL"));
        assertEquals("1", valor("PRAGMA user_version"));
        assertEquals("a visita conserva seu unico segmento", 1, contar("segmento"));
        assertEquals("o segmento original fecha junto com a visita", 1,
                contar("segmento WHERE fim_em = " + agora));
        assertEquals("nao sobra segmento aberto", 0, contar("segmento WHERE fim_em IS NULL"));

        Log.i(TAG, "e4 transicoes=" + contar("transicao") + " semSaida="
                + contar("sessao WHERE saida_em IS NULL"));
    }

    /**
     * E5: o fio da rede so grava quando o operador escolheu a rede. A varredura
     * chamada com a fonte Bluetooth ligada nao pode escrever linha nenhuma, e a
     * mesma estacao registrada pela rede abre uma unica linha de presenca aberta,
     * sem tocar na do Bluetooth.
     */
    @Test
    public void e5_a_fonte_de_rede_grava_so_quando_o_fio_escolhido() {
        long agora = System.currentTimeMillis();
        apagarOBancoDeCobertura();
        OperacaoLocal operacao = OperacaoLocal.abrir(contexto);
        BancoSessoesCobertura banco = new BancoSessoesCobertura(contexto);
        try {
            operacao.registrarEstacoesWifi(java.util.Arrays.asList("ESTACAO-QA-1"), agora);
            assertEquals("com a fonte Bluetooth escolhida a rede nao abre sessao", 0,
                    banco.presencasAbertas("WIFI").size());
            assertEquals(0, banco.consultar("WIFI", agora - HORA, agora + HORA).size());

            operacao.selecionarFonteCobertura(RelatorioCobertura.Fonte.WIFI, agora);
            operacao.registrarEstacoesWifi(java.util.Arrays.asList("ESTACAO-QA-1"), agora);
            assertEquals("a varredura precisa virar presenca aberta", 1,
                    banco.presencasAbertas("WIFI").size());
            assertEquals("e nao pode encostar na linha do Bluetooth", 0,
                    banco.presencasAbertas().size());

            operacao.registrarEstacoesWifi(java.util.Arrays.asList("ESTACAO-QA-1"), agora + MINUTO);
            assertEquals("revarrer emenda a visita em vez de abrir outra linha", 1,
                    banco.presencasAbertas("WIFI").size());

            RelatorioCobertura.Resultado relatorio = operacao.relatorioSessoesCobertura(
                    RelatorioCobertura.Fonte.WIFI, RelatorioCobertura.Periodo.DIA, agora + MINUTO);
            assertEquals(RelatorioCobertura.Fonte.WIFI, relatorio.fonte);
            assertEquals(1, relatorio.totalPassagens);
            assertEquals(1, relatorio.sessoesEmAndamento);
            assertEquals(MINUTO, relatorio.tempoMedioMs);

            OperacaoLocal reaberto = OperacaoLocal.abrir(contexto);
            reaberto.selecionarFonteCobertura(RelatorioCobertura.Fonte.WIFI, agora + 2 * MINUTO);
            assertEquals("a reabertura reencontra a visita aberta da rede", 1,
                    reaberto.relatorioSessoesCobertura(RelatorioCobertura.Fonte.WIFI,
                            RelatorioCobertura.Periodo.DIA, agora + 2 * MINUTO).totalPassagens);

            Log.i(TAG, "e5 passagens=" + relatorio.totalPassagens + " emAndamento="
                    + relatorio.sessoesEmAndamento);
        } finally {
            banco.close();
        }
    }

    // ------------------------------------------------------------------ instrumentos

    /** O fio de rede so prova alguma coisa com o arquivo de cobertura comecando zerado. */
    private void apagarOBancoDeCobertura() {
        String nome = "eco_cobertura.db";
        contexto.deleteDatabase(nome);
        File pasta = contexto.getDatabasePath(nome).getParentFile();
        new File(pasta, nome + "-wal").delete();
        new File(pasta, nome + "-shm").delete();
    }

    /** A leitura do arquivo se faz por uma conexao propria, depois de o motor ter escrito. */
    private void abrirLeitura() {
        leitura = new EcoBanco(contexto);
    }

    /** Primeira coluna da primeira linha, como texto cru do SQLite do aparelho. */
    private String valor(String sql) {
        List<Executor.Fila> linhas = leitura.consultar(sql);
        assertTrue("consulta sem linha: " + sql, linhas.size() > 0);
        return linhas.get(0).texto(0);
    }

    /** `contar("alerta WHERE resolvido_em IS NULL")` vale: o complemento vai colado no FROM. */
    private int contar(String deOnde) {
        return Integer.parseInt(valor("SELECT COUNT(*) FROM " + deOnde).trim());
    }
}
