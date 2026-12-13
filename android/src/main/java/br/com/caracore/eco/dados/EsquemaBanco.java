// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dados;

import br.com.caracore.eco.dominio.CatalogoTags;
import br.com.caracore.eco.dominio.PeriodoOperacao;
import br.com.caracore.eco.dominio.PoliticaSessao;
import br.com.caracore.eco.dominio.RegraAlerta;
import br.com.caracore.eco.dominio.ZonaConfig;

import java.util.ArrayList;
import java.util.List;

/**
 * Esquema do banco local do CaraCore Eco. SQLite puro, linguagem de 2026, ainda
 * lida em 2036.
 *
 * Quatro decisões de projeto que precisam continuar visíveis aqui:
 *
 * 1. Append-only no que e prova. `transicao` grava o que o detector afirmou e
 *    quando teve coragem de afirmar; `sessao` guarda a conta fechada. Apagar
 *    um desses dois apaga a capacidade de explicar um numero ao gestor, e e o
 *    que este app existe para fazer.
 * 2. `leitura` e bufê circular com retencao curta (default 30 dias). Radio cru
 *    ocupa espaco, nao conta historia: depois de virar transicao ela nao faz
 *    falta. A retencao e um parametro, nunca um DELETE escondido.
 * 3. Nada de nome de pessoa em lugar nenhum. As chaves sao as do mundo fisico:
 *    tag e o codigo da unidade (mesa, comanda, cartao, objeto). Quem escreve a
 *    `observacao` ve o aviso no proprio DDL.
 * 4. Dia e turno gravados como texto na sessao, e nao derivados por
 *    strftime no momento da consulta. O fuso do celular e decide em que dia a
 *    conta cai, e o fuso muda com horario de verao. Gravar o criterio junto do
 *    fato e o que faz um relatorio de 2027 bater com o de 2026.
 *
 * Esta classe nao importa nada de Android de proposito: assim o mesmo DDL que
 * sobe no aparelho pode ser despejado e validado contra um SQLite de
 * escritorio (ferramentas/validar-esquema.bat).
 */
public final class EsquemaBanco {

    public static final String NOME_ARQUIVO = "caracore_eco.db";

    /**
     * Versionar o esquema e a unica forma de migrar sem perder acervo.
     *
     * v2: a tabela `janela_radio`. v3: a trava unica parcial da janela aberta, com o
     * saneamento que {@link SubidaDeEsquema} roda antes dela.
     */
    public static final int VERSAO = 3;

    // ------------------------------------------------------------------ tabelas

    public static final String TABELA_ZONA = "CREATE TABLE zona ("
            + "  id                     INTEGER PRIMARY KEY AUTOINCREMENT,"
            + "  codigo                 TEXT    NOT NULL UNIQUE,"
            + "  rotulo                 TEXT    NOT NULL,"
            + "  tipo                   TEXT    NOT NULL CHECK (tipo IN ('AREA','PONTO')),"
            + "  rssi_entrada           INTEGER NOT NULL CHECK (rssi_entrada BETWEEN -120 AND 0),"
            + "  rssi_saida             INTEGER NOT NULL CHECK (rssi_saida BETWEEN -120 AND 0),"
            + "  rssi_piso              INTEGER NOT NULL CHECK (rssi_piso BETWEEN -120 AND 0),"
            + "  votos_entrada          INTEGER NOT NULL CHECK (votos_entrada >= 1),"
            + "  janela_entrada_ms      INTEGER NOT NULL CHECK (janela_entrada_ms >= 0),"
            + "  votos_saida            INTEGER NOT NULL CHECK (votos_saida >= 1),"
            + "  janela_saida_ms        INTEGER NOT NULL CHECK (janela_saida_ms > 0),"
            + "  janela_voto_ms         INTEGER NOT NULL CHECK (janela_voto_ms > 0),"
            + "  janela_perda_ms        INTEGER NOT NULL,"
            + "  fechamento_inferido    INTEGER NOT NULL DEFAULT 0 CHECK (fechamento_inferido IN (0,1)),"
            + "  janela_inferido_ms     INTEGER NOT NULL,"
            + "  teto_sessao_ms         INTEGER NOT NULL CHECK (teto_sessao_ms > 0),"
            + "  ativo                  INTEGER NOT NULL DEFAULT 1 CHECK (ativo IN (0,1)),"
            + "  atualizado_em          INTEGER NOT NULL,"
            + "  CHECK (rssi_saida < rssi_entrada),"
            + "  CHECK (rssi_piso <= rssi_saida),"
            + "  CHECK (rssi_entrada - rssi_saida >= 6),"
            + "  CHECK (janela_perda_ms > janela_saida_ms)"
            + ")";

    public static final String TABELA_TAG = "CREATE TABLE tag ("
            + "  id             INTEGER PRIMARY KEY AUTOINCREMENT,"
            + "  codigo         TEXT    NOT NULL UNIQUE,"
            + "  unidade        TEXT    NOT NULL CHECK (unidade IN ('MESA','COMANDA','CARTAO','OBJETO')),"
            + "  codigo_objeto  TEXT,"
            + "  rotulo         TEXT    NOT NULL,"
            + "  ativa          INTEGER NOT NULL DEFAULT 1 CHECK (ativa IN (0,1)),"
            + "  cadastrada_em  INTEGER NOT NULL,"
            + "  observacao     TEXT"
            + ")";

    public static final String TABELA_SESSAO = "CREATE TABLE sessao ("
            + "  id                INTEGER PRIMARY KEY AUTOINCREMENT,"
            + "  id_local          TEXT    NOT NULL UNIQUE,"
            + "  codigo_tag        TEXT    NOT NULL,"
            + "  codigo_zona       TEXT    NOT NULL,"
            + "  unidade           TEXT    NOT NULL,"
            + "  codigo_objeto     TEXT,"
            + "  entrada_em        INTEGER NOT NULL,"
            + "  confianca_entrada TEXT    NOT NULL,"
            + "  motivo_entrada    TEXT,"
            + "  saida_em          INTEGER,"
            + "  confianca_saida   TEXT,"
            + "  motivo_saida      TEXT,"
            + "  estado            TEXT    NOT NULL CHECK (estado IN"
            + "                            ('EM_CURSO','AGUARDANDO_CONFIRMACAO','FECHADA','INVALIDA')),"
            + "  tempo_cego_ms     INTEGER NOT NULL DEFAULT 0,"
            + "  contador_emendas  INTEGER NOT NULL DEFAULT 0,"
            + "  ultimo_avistamento_em INTEGER,"
            + "  observacao        TEXT,"
            + "  dia_local         TEXT    NOT NULL,"
            + "  minuto_entrada    INTEGER NOT NULL,"
            + "  created_at        INTEGER NOT NULL,"
            + "  updated_at        INTEGER NOT NULL,"
            + "  CHECK (saida_em IS NULL OR saida_em >= entrada_em)"
            + ")";

    /** Um trecho de zona: os termos da equacao 4.5 do TCC, um por linha. */
    public static final String TABELA_SEGMENTO = "CREATE TABLE segmento ("
            + "  id          INTEGER PRIMARY KEY AUTOINCREMENT,"
            + "  sessao_id   INTEGER NOT NULL REFERENCES sessao(id) ON DELETE CASCADE,"
            + "  codigo_zona TEXT    NOT NULL,"
            + "  rotulo_zona TEXT    NOT NULL,"
            + "  inicio_em   INTEGER NOT NULL,"
            + "  fim_em      INTEGER,"
            + "  CHECK (fim_em IS NULL OR fim_em >= inicio_em)"
            + ")";

    public static final String TABELA_TRANSICAO = "CREATE TABLE transicao ("
            + "  id                INTEGER PRIMARY KEY AUTOINCREMENT,"
            + "  chave_serie       TEXT    NOT NULL,"
            + "  codigo_tag        TEXT    NOT NULL,"
            + "  codigo_zona       TEXT    NOT NULL,"
            + "  tipo              TEXT    NOT NULL CHECK (tipo IN"
            + "                             ('ENTRADA','SAIDA','PERDA','RECUPERACAO','AJUSTE_MANUAL',"
            + "                              'NENHUMA')),"
            + "  instante_fato     INTEGER NOT NULL,"
            + "  instante_decisao  INTEGER NOT NULL,"
            + "  confianca         TEXT    NOT NULL,"
            + "  motivo            TEXT,"
            + "  votos_dentro      INTEGER,"
            + "  votos_fora        INTEGER,"
            + "  rssi_ultimo       INTEGER,"
            + "  tecnologia        TEXT    NOT NULL,"
            + "  sessao_id         INTEGER REFERENCES sessao(id) ON DELETE SET NULL,"
            + "  gravada_em        INTEGER NOT NULL"
            + ")";

    /** Bufê circular de radio cru. A unica tabela que a retencao apaga. */
    public static final String TABELA_LEITURA = "CREATE TABLE leitura ("
            + "  id                   INTEGER PRIMARY KEY AUTOINCREMENT,"
            + "  codigo_tag           TEXT    NOT NULL,"
            + "  codigo_zona          TEXT    NOT NULL,"
            + "  leitor               TEXT    NOT NULL,"
            + "  rssi                 INTEGER NOT NULL CHECK (rssi BETWEEN -120 AND 0),"
            + "  instante_captura     INTEGER NOT NULL,"
            + "  instante_recebimento INTEGER NOT NULL,"
            + "  tecnologia           TEXT    NOT NULL,"
            + "  CHECK (instante_recebimento >= instante_captura)"
            + ")";

    public static final String TABELA_ALERTA = "CREATE TABLE alerta ("
            + "  id                 INTEGER PRIMARY KEY AUTOINCREMENT,"
            + "  codigo_regra       TEXT    NOT NULL,"
            + "  rotulo_regra       TEXT    NOT NULL,"
            + "  nivel              TEXT    NOT NULL,"
            + "  identificador_alvo TEXT    NOT NULL,"
            + "  rotulo_alvo        TEXT    NOT NULL,"
            + "  limite_ms          INTEGER NOT NULL,"
            + "  observado_ms       INTEGER NOT NULL,"
            + "  unidade            TEXT    NOT NULL,"
            + "  disparado_em       INTEGER NOT NULL,"
            + "  som                INTEGER NOT NULL DEFAULT 0 CHECK (som IN (0,1)),"
            + "  vibracao           INTEGER NOT NULL DEFAULT 0 CHECK (vibracao IN (0,1)),"
            + "  reconhecido_em     INTEGER,"
            + "  reconhecido_por    TEXT,"
            + "  resolvido_em       INTEGER"
            + ")";

    public static final String TABELA_REGRA_ALERTA = "CREATE TABLE regra_alerta ("
            + "  id                     INTEGER PRIMARY KEY AUTOINCREMENT,"
            + "  codigo                 TEXT    NOT NULL UNIQUE,"
            + "  rotulo                 TEXT    NOT NULL,"
            + "  alvo                   TEXT    NOT NULL CHECK (alvo IN ('SESSAO','OCUPACAO','DETECTACAO')),"
            + "  codigo_zona            TEXT,"
            + "  nivel                  TEXT    NOT NULL,"
            + "  limite_override_ms     INTEGER NOT NULL DEFAULT 0,"
            + "  som                    INTEGER NOT NULL DEFAULT 0 CHECK (som IN (0,1)),"
            + "  vibracao               INTEGER NOT NULL DEFAULT 0 CHECK (vibracao IN (0,1)),"
            + "  silencio_ms            INTEGER NOT NULL DEFAULT 0,"
            + "  minimo_visitas_ocupacao INTEGER NOT NULL DEFAULT 0,"
            + "  ativo                  INTEGER NOT NULL DEFAULT 1 CHECK (ativo IN (0,1))"
            + ")";

    public static final String TABELA_PERIODO = "CREATE TABLE periodo ("
            + "  id              INTEGER PRIMARY KEY AUTOINCREMENT,"
            + "  codigo          TEXT    NOT NULL UNIQUE,"
            + "  rotulo          TEXT    NOT NULL,"
            + "  minuto_inicio   INTEGER NOT NULL CHECK (minuto_inicio BETWEEN 0 AND 1439),"
            + "  minuto_fim      INTEGER NOT NULL CHECK (minuto_fim BETWEEN 0 AND 1439),"
            + "  limite_ms       INTEGER NOT NULL CHECK (limite_ms > 0),"
            + "  codigo_zona     TEXT,"
            + "  capacidade      INTEGER NOT NULL DEFAULT 0,"
            + "  ativo           INTEGER NOT NULL DEFAULT 1 CHECK (ativo IN (0,1))"
            + ")";

    public static final String TABELA_INVENTARIO_AMOSTRA = "CREATE TABLE inventario_amostra ("
            + "  id          INTEGER PRIMARY KEY AUTOINCREMENT,"
            + "  instante    INTEGER NOT NULL,"
            + "  codigo_zona TEXT    NOT NULL,"
            + "  em_curso    INTEGER NOT NULL,"
            + "  pendentes   INTEGER NOT NULL"
            + ")";

    /** Chave-valor de ajuste fino: o que muda por loja sem tocar em codigo. */
    public static final String TABELA_CONFIG = "CREATE TABLE config ("
            + "  chave         TEXT PRIMARY KEY,"
            + "  valor         TEXT    NOT NULL,"
            + "  atualizado_em INTEGER NOT NULL"
            + ")";

    /**
     * O passo da v2: uma linha por janela de energia de radio.
     *
     * Tabela nova e nao coluna acrescentada, porque `CREATE TABLE IF NOT EXISTS`
     * ja fecha a subida sozinha -- {@link SubidaDeEsquema} devolve as mesmas
     * ordens idempotentes e nada do que a loja ja mediu e tocado. Um `ALTER`
     * precisaria de guarda contra coluna existente, que e o passo que aquela
     * classe ainda nao tem.
     *
     * `fim_em` NULL e a janela ainda aberta, do mesmo jeito que `sessao` usa
     * `saida_em` NULL: a linha nasce quando o radio muda e morre quando o
     * historico fecha o trecho, entao um aparelho que perde energia no meio de
     * um Bluetooth desligado nao perde o comeco da historia.
     */
    public static final String TABELA_JANELA_RADIO = "CREATE TABLE janela_radio ("
            + "  id         INTEGER PRIMARY KEY AUTOINCREMENT,"
            + "  radio      TEXT    NOT NULL CHECK (radio IN ('BLUETOOTH','WIFI')),"
            + "  ligado     INTEGER NOT NULL CHECK (ligado IN (0,1)),"
            + "  inicio_em  INTEGER NOT NULL,"
            + "  fim_em     INTEGER,"
            + "  gravada_em INTEGER NOT NULL,"
            + "  CHECK (fim_em IS NULL OR fim_em >= inicio_em)"
            + ")";

    // ------------------------------------------------------------------ indices

    public static final String[] INDICES = {
        "CREATE INDEX idx_sessao_estado_em ON sessao(estado, entrada_em)",
        "CREATE INDEX idx_sessao_saida ON sessao(saida_em)",
        "CREATE INDEX idx_sessao_dia_turno ON sessao(dia_local, codigo_zona)",
        "CREATE INDEX idx_sessao_objeto ON sessao(codigo_objeto, entrada_em)",
        "CREATE INDEX idx_sessao_tag ON sessao(codigo_tag, entrada_em)",
        "CREATE INDEX idx_segmento_sessao ON segmento(sessao_id, inicio_em)",
        "CREATE INDEX idx_transicao_fato ON transicao(codigo_tag, instante_fato)",
        "CREATE INDEX idx_transicao_tipo ON transicao(tipo, instante_decisao)",
        "CREATE INDEX idx_transicao_sessao ON transicao(sessao_id)",
        "CREATE INDEX idx_leitura_captura ON leitura(instante_captura)",
        "CREATE INDEX idx_leitura_serie ON leitura(codigo_tag, codigo_zona, instante_captura)",
        "CREATE INDEX idx_alerta_aberto ON alerta(resolvido_em, disparado_em)",
        "CREATE INDEX idx_alerta_alvo ON alerta(identificador_alvo, disparado_em)",
        "CREATE INDEX idx_inventario_amostra_onde ON inventario_amostra(codigo_zona, instante)",
        "CREATE INDEX idx_janela_radio_onde ON janela_radio(radio, inicio_em)",
    };

    /**
     * A trava da v3: no maximo uma janela aberta por radio, cobrada pelo disco.
     *
     * `fim_em IS NULL` e a janela em andamento, e ela e a unica que o projector precisa
     * fechar. Duas abertas do mesmo radio significam dois comecos para um fechamento so:
     * o trecho que fica de fora some da conta sem ninguem perceber. Indice parcial, e nao
     * UNIQUE na coluna: janela fechada se repete quantas vezes o radio piscar no dia.
     *
     * Escrito sem `IF NOT EXISTS`, como os indices de cima; quem cria a versao guardada e
     * {@link SubidaDeEsquema}.
     */
    public static final String INDICE_JANELA_ABERTA = "CREATE UNIQUE INDEX"
            + " idx_janela_radio_aberta ON janela_radio(radio) WHERE fim_em IS NULL";

    /**
     * O saneamento da v3, rodado pela subida antes de a trava nascer.
     *
     * Fecha cada janela aberta que tem outra do mesmo radio comecada depois, no instante
     * em que a seguinte comecou: o trecho antigo continua contando ate a virada, em vez de
     * ser apagado (perder linha) ou ficar aberto para sempre (perder o fechamento). A mais
     * nova de cada radio fica aberta, e a unica que um projector restaurado sabe fechar.
     *
     * A subconsulta le so `inicio_em` e `id`, nunca `fim_em`, entao o resultado nao depende
     * da ordem em que o SQLite visita as linhas. Linha ja fechada nao entra no WHERE:
     * historico fechado e prova e nao se reescreve.
     */
    public static final String FECHAR_DUPLICATAS_ABERTAS = "UPDATE janela_radio SET fim_em ="
            + " (SELECT MIN(seguinte.inicio_em) FROM janela_radio seguinte"
            + "   WHERE seguinte.radio = janela_radio.radio"
            + "     AND (seguinte.inicio_em > janela_radio.inicio_em"
            + "          OR (seguinte.inicio_em = janela_radio.inicio_em"
            + "              AND seguinte.id > janela_radio.id)))"
            + " WHERE fim_em IS NULL"
            + "   AND EXISTS (SELECT 1 FROM janela_radio seguinte"
            + "   WHERE seguinte.radio = janela_radio.radio"
            + "     AND (seguinte.inicio_em > janela_radio.inicio_em"
            + "          OR (seguinte.inicio_em = janela_radio.inicio_em"
            + "              AND seguinte.id > janela_radio.id)))";

    // ------------------------------------------------------------------ visoes

    /** O painel: o que esta na area agora, com o relogio correndo por fora. */
    public static final String VISAO_OCUPACAO_ATUAL = "CREATE VIEW v_ocupacao_atual AS"
            + " SELECT s.id, s.id_local, s.codigo_tag, s.codigo_zona, s.unidade, s.codigo_objeto,"
            + "        s.entrada_em, s.estado, s.tempo_cego_ms, s.contador_emendas, s.observacao,"
            + "        z.rotulo AS rotulo_zona"
            + "   FROM sessao s LEFT JOIN zona z ON z.codigo = s.codigo_zona"
            + "  WHERE s.estado IN ('EM_CURSO','AGUARDANDO_CONFIRMACAO')";

    /**
     * O resumo que as telas de historico leem. Uma linha por dia e turno:
     * visitas contadas, media, desvio aproximado, e o numero de chutes que
     * ficaram de fora. INFERIDA e INVALIDA nunca entram na media.
     */
    public static final String VISAO_RESUMO_TURNO = "CREATE VIEW v_resumo_turno AS"
            + " SELECT dia_local,"
            + "        codigo_zona,"
            + "        CASE WHEN minuto_entrada >= 630 AND minuto_entrada < 900 THEN 'ALMOCO'"
            + "             WHEN minuto_entrada >= 1080 AND minuto_entrada < 1380 THEN 'JANTAR'"
            + "             WHEN minuto_entrada >= 0 AND minuto_entrada < 630 THEN 'MADRUGADA'"
            + "             ELSE 'OUTRO' END AS turno,"
            + "        COUNT(*) AS visitas,"
            + "        AVG(saida_em - entrada_em) AS media_ms,"
            + "        MIN(saida_em - entrada_em) AS minima_ms,"
            + "        MAX(saida_em - entrada_em) AS maxima_ms,"
            + "        AVG(tempo_cego_ms) AS cego_medio_ms,"
            + "        SUM(contador_emendas) AS emendas"
            + "   FROM sessao"
            + "  WHERE saida_em IS NOT NULL"
            + "    AND estado = 'FECHADA'"
            + "    AND confianca_saida <> 'INFERIDA'"
            + "  GROUP BY dia_local, codigo_zona, turno";

    /** Arquivo vivo: toda sessao com seu total observado, para exportar e auditar. */
    public static final String VISAO_ARQUIVO_SESSOES = "CREATE VIEW v_arquivo_sessoes AS"
            + " SELECT s.id_local, s.dia_local, s.codigo_zona, z.rotulo AS rotulo_zona, s.unidade,"
            + "        s.codigo_objeto, s.codigo_tag, s.entrada_em, s.saida_em,"
            + "        (s.saida_em - s.entrada_em) AS duracao_ms,"
            + "        CASE WHEN s.saida_em IS NULL THEN NULL"
            + "             ELSE (s.saida_em - s.entrada_em) - s.tempo_cego_ms END AS duracao_observada_ms,"
            + "        s.confianca_entrada, s.confianca_saida, s.motivo_saida, s.estado,"
            + "        s.tempo_cego_ms, s.contador_emendas, s.observacao"
            + "   FROM sessao s LEFT JOIN zona z ON z.codigo = s.codigo_zona";

    /** Equacao 4.5 em forma de tabela: cada termo da etapa, com seu tempo. */
    public static final String VISAO_SEGMENTOS = "CREATE VIEW v_segmentos AS"
            + " SELECT g.sessao_id, s.id_local, s.dia_local, g.codigo_zona, g.rotulo_zona,"
            + "        g.inicio_em, g.fim_em,"
            + "        CASE WHEN g.fim_em IS NULL THEN NULL ELSE (g.fim_em - g.inicio_em) END AS duracao_ms"
            + "   FROM segmento g JOIN sessao s ON s.id = g.sessao_id";

    /** O que pediria o olhar de um operador hoje: suspeitas acumuladas. */
    public static final String VISAO_REVISAO = "CREATE VIEW v_revisao AS"
            + " SELECT id_local, codigo_zona, codigo_objeto, estado, confianca_saida, tempo_cego_ms,"
            + "        contador_emendas, observacao"
            + "   FROM sessao"
            + "  WHERE estado = 'AGUARDANDO_CONFIRMACAO'"
            + "     OR confianca_saida = 'INFERIDA'"
            + "     OR (saida_em IS NOT NULL AND (saida_em - entrada_em) > 0"
            + "         AND CAST(tempo_cego_ms AS REAL) / (saida_em - entrada_em) > 0.30)";

    public static final String[] VISOES = {
        VISAO_OCUPACAO_ATUAL, VISAO_RESUMO_TURNO, VISAO_ARQUIVO_SESSOES, VISAO_SEGMENTOS, VISAO_REVISAO,
    };

    /**
     * O relogio de escrita fica no proprio banco: quem atualizar uma sessao nao
     * precisa lembrar de calcular updated_at, e um relatorio com data errada e
     * pior do que um relatorio sem data.
     */
    public static final String[] GATILHOS = {
        "CREATE TRIGGER trg_sessao_updated_at AFTER UPDATE ON sessao BEGIN"
                + "  UPDATE sessao SET updated_at = CAST(strftime('%s','now') AS INTEGER) * 1000"
                + "   WHERE id = NEW.id;"
                + " END",
    };

    public static String[] todasAsOrdens() {
        List<String> ordens = new ArrayList<String>();
        ordens.add(TABELA_ZONA);
        ordens.add(TABELA_TAG);
        ordens.add(TABELA_SESSAO);
        ordens.add(TABELA_SEGMENTO);
        ordens.add(TABELA_TRANSICAO);
        ordens.add(TABELA_LEITURA);
        ordens.add(TABELA_ALERTA);
        ordens.add(TABELA_REGRA_ALERTA);
        ordens.add(TABELA_PERIODO);
        ordens.add(TABELA_INVENTARIO_AMOSTRA);
        ordens.add(TABELA_CONFIG);
        ordens.add(TABELA_JANELA_RADIO);
        for (String indice : INDICES) {
            ordens.add(indice);
        }
        ordens.add(INDICE_JANELA_ABERTA);
        for (String visao : VISOES) {
            ordens.add(visao);
        }
        for (String gatilho : GATILHOS) {
            ordens.add(gatilho);
        }
        return ordens.toArray(new String[ordens.size()]);
    }

    // ------------------------------------------------------------------ chaves de config

    public static final String CHAVE_RETENCAO_LEITURAS_DIAS = "retencao_leituras_dias";
    public static final String CHAVE_RETENCAO_AMOSTRAS_DIAS = "retencao_amostras_dias";
    /**
     * A janela de radio entra na mesma fila das outras duas porque ela e a terceira tabela que
     * so cresce: quem le e o {@code ProjetorRadios} na abertura do processo, e a leitura empurra
     * cada linha para dentro da memoria do celular. Morar na config, e nao num numero dentro do
     * projector, e o que faz "retencao e parametro" valer para ela tambem.
     */
    public static final String CHAVE_RETENCAO_JANELAS_DIAS = "retencao_janelas_dias";
    public static final String CHAVE_POLITICA_INFERIDO = "fechamento_inferido_ligado";
    public static final String CHAVE_TOLERANCIA_EMENDA_MS = "tolerancia_emenda_ms";
    public static final String CHAVE_AMOSTRAGEM_INVENTARIO_MS = "amostragem_inventario_ms";
    public static final String CHAVE_WIFI_VIZINHOS_LIGADO = "wifi_vizinhos_ligado";
    public static final String CHAVE_SOM_ALERTAS_LIGADO = "som_alertas_ligado";
    public static final String CHAVE_ULTRA_BAHIA = "modo_ultra_economia";
    public static final String CHAVE_FUSO_INSTALACAO = "fuso_instalacao";
    /** Acima deste atraso de entrega, a amostra e rejeitada pelo motor ( PoliticaSessao ). */
    public static final String CHAVE_ATRASO_MAXIMO_AMOSTRA_MS = "atraso_maximo_amostra_ms";
    /** Tag fora do catalogo abre visita ou nao. Vem de PoliticaSessao.abrirSomenteComCatalogo(). */
    public static final String CHAVE_EXIGIR_CATALOGO = "abrir_somente_com_catalogo";
    /** Reentrada sem saida conta como emenda (0) ou abre visita nova (1). */
    public static final String CHAVE_PERMITIR_SOBREPOSICAO = "permitir_sobreposicao";
    /** Estado operacional e pausas de alertas, guardados sem alterar o DDL do esquema v1. */
    public static final String CHAVE_MODO_SONO = "modo_sono";
    /** Fonte unica de observacao da cobertura, guardada sem alterar o DDL do esquema v1. */
    public static final String CHAVE_FONTE_COBERTURA = "fonte_cobertura";
    /**
     * A vontade do operador de manter a leitura Bluetooth ligada. Diferente de
     * `bluetoothAtivo`, que morre com o processo: esta linha sobrevive ao
     * encerramento e permite retomar a leitura quando o app reabre, sem o
     * lojista precisar lembrar que apertou o botao ontem.
     */
    public static final String CHAVE_LEITURA_BLUETOOTH_DESEJADA = "leitura_bluetooth_desejada";

    public static final int RETENCAO_LEITURAS_PADRAO_DIAS = 30;
    public static final int RETENCAO_AMOSTRAS_PADRAO_DIAS = 180;
    /**
     * Meio ano de janelas de radio: a linha e estreita (cinco colunas) e o radio muda poucas
     * vezes por dia, entao o prazo segue o do inventario para que a tela de suporte consiga
     * responder "quando o Bluetooth ficou apagado" no periodo mais longo que o relatorio desenha.
     */
    public static final int RETENCAO_JANELAS_PADRAO_DIAS = 180;

    private EsquemaBanco() {
    }

    // ------------------------------------------------------------------ primeira abertura

    /**
     * O que a loja encontra no primeiro dia: as tres zonas de abertura (a area
     * de cobertura e dois pontos), os dois turnos, as cinco regras de alerta e
     * os padroes de politica. Nada disso e opinion de programador escondida em codigo: tudo
     * vira linha editavel na tela de configuracao, e a loja muda sem a gente.
     */
    public static String[] popularPadroes(long agoraMs) {
        List<String> ordens = new ArrayList<String>();
        ordens.add(insertZona(ZonaConfig.padraoRecinto("SALAO", "Recinto"), agoraMs));
        ordens.add(insertZona(ZonaConfig.padraoPonto("BUFFET", "Buffet"), agoraMs));
        ordens.add(insertZona(ZonaConfig.padraoPonto("CAIXA", "Caixa"), agoraMs));

        ordens.add(insertPeriodo(PeriodoOperacao.almocoPadrao()));
        ordens.add(insertPeriodo(PeriodoOperacao.jantarPadrao()));

        for (RegraAlerta regra : RegraAlerta.padrao()) {
            ordens.add(insertRegra(regra));
        }

        PoliticaSessao politica = PoliticaSessao.padrao();
        ordens.add(insertConfig(CHAVE_TOLERANCIA_EMENDA_MS,
                String.valueOf(politica.toleranciaEmendaMs()), agoraMs));
        ordens.add(insertConfig(CHAVE_AMOSTRAGEM_INVENTARIO_MS,
                String.valueOf(politica.intervaloAmostragemInventarioMs()), agoraMs));
        ordens.add(insertConfig(CHAVE_ATRASO_MAXIMO_AMOSTRA_MS,
                String.valueOf(politica.atrasoMaximoAceitoDeAmostraMs()), agoraMs));
        ordens.add(insertConfig(CHAVE_EXIGIR_CATALOGO, politica.abrirSomenteComCatalogo() ? "1" : "0", agoraMs));
        ordens.add(insertConfig(CHAVE_PERMITIR_SOBREPOSICAO, politica.permitirSobreposicao() ? "1" : "0",
                agoraMs));
        ordens.add(insertConfig(CHAVE_RETENCAO_LEITURAS_DIAS,
                String.valueOf(RETENCAO_LEITURAS_PADRAO_DIAS), agoraMs));
        ordens.add(insertConfig(CHAVE_RETENCAO_AMOSTRAS_DIAS,
                String.valueOf(RETENCAO_AMOSTRAS_PADRAO_DIAS), agoraMs));
        ordens.add(insertConfig(CHAVE_RETENCAO_JANELAS_DIAS,
                String.valueOf(RETENCAO_JANELAS_PADRAO_DIAS), agoraMs));
        ordens.add(insertConfig(CHAVE_POLITICA_INFERIDO, "0", agoraMs));
        ordens.add(insertConfig(CHAVE_WIFI_VIZINHOS_LIGADO, "0", agoraMs));
        ordens.add(insertConfig(CHAVE_SOM_ALERTAS_LIGADO, "1", agoraMs));
        ordens.add(insertConfig(CHAVE_ULTRA_BAHIA, "0", agoraMs));
        return ordens.toArray(new String[ordens.size()]);
    }

    // ------------------------------------------------------------------ construtores de INSERT

    public static String insertZona(ZonaConfig z, long agoraMs) {
        return "INSERT INTO zona (codigo, rotulo, tipo, rssi_entrada, rssi_saida, rssi_piso,"
                + " votos_entrada, janela_entrada_ms, votos_saida, janela_saida_ms, janela_voto_ms,"
                + " janela_perda_ms, fechamento_inferido, janela_inferido_ms, teto_sessao_ms, ativo,"
                + " atualizado_em) VALUES ("
                + texto(z.codigo()) + ", " + texto(z.rotulo()) + ", " + texto(z.tipo()) + ", "
                + z.rssiEntrada() + ", " + z.rssiSaida() + ", " + z.rssiPiso() + ", "
                + z.votosEntrada() + ", " + z.janelaConfirmacaoEntradaMs() + ", " + z.votosSaida() + ", "
                + z.janelaConfirmacaoSaidaMs() + ", " + z.janelaVotoMs() + ", " + z.janelaPerdaMs() + ", "
                + (z.fechamentoInferido() ? 1 : 0) + ", " + z.janelaFechamentoInferidoMs() + ", "
                + z.tetoSessaoMs() + ", 1, " + agoraMs + ")";
    }

    public static String insertPeriodo(PeriodoOperacao p) {
        return "INSERT INTO periodo (codigo, rotulo, minuto_inicio, minuto_fim, limite_ms, codigo_zona,"
                + " capacidade, ativo) VALUES ("
                + texto(p.codigo()) + ", " + texto(p.rotulo()) + ", " + p.minutoInicio() + ", "
                + p.minutoFim() + ", " + p.limiteResidenciaMs() + ", " + textoOpcional(p.codigoZona())
                + ", " + p.capacidadeDeLugares() + ", " + (p.ativo() ? 1 : 0) + ")";
    }

    public static String insertRegra(RegraAlerta r) {
        return "INSERT INTO regra_alerta (codigo, rotulo, alvo, codigo_zona, nivel, limite_override_ms,"
                + " som, vibracao, silencio_ms, minimo_visitas_ocupacao, ativo) VALUES ("
                + texto(r.codigo()) + ", " + texto(r.rotulo()) + ", " + texto(r.alvo()) + ", "
                + textoOpcional(r.codigoZona()) + ", " + texto(r.nivel().name()) + ", "
                + r.limiteOverrideMs() + ", " + (r.som() ? 1 : 0) + ", " + (r.vibracao() ? 1 : 0) + ", "
                + r.silencioAposDisparoMs() + ", " + r.minimoVisitasParaOcupacao() + ", "
                + (r.ativo() ? 1 : 0) + ")";
    }

    public static String insertTag(String codigo, String unidade, String codigoObjeto, String rotulo,
            long agoraMs) {
        return "INSERT INTO tag (codigo, unidade, codigo_objeto, rotulo, ativa, cadastrada_em) VALUES ("
                + texto(codigo) + ", " + texto(unidade) + ", " + textoOpcional(codigoObjeto) + ", "
                + texto(rotulo) + ", 1, " + agoraMs + ")";
    }

    /**
     * Re-cadastro da mesma etiqueta. `cadastrada_em` fica onde estava -- inicio de
     * cadastro e fato, e reescreve-lo a cada retoque seria apagar a data em que a
     * unidade entrou na loja. `ativa = 1` e deliberado: quem aperta a tecla de
     * cadastro numa unidade que estava desligada esta mandando ativa-la de novo, e a
     * linha devolvida pelo projector diz que a linha ja existia.
     */
    public static String atualizarTag(String codigo, String unidade, String codigoObjeto, String rotulo) {
        return "UPDATE tag SET unidade = " + texto(unidade) + ", codigo_objeto = "
                + textoOpcional(codigoObjeto) + ", rotulo = " + texto(rotulo) + ", ativa = 1 WHERE codigo = "
                + texto(codigo);
    }

    public static String insertConfig(String chave, String valor, long agoraMs) {
        return "INSERT OR REPLACE INTO config (chave, valor, atualizado_em) VALUES ("
                + texto(chave) + ", " + texto(valor) + ", " + agoraMs + ")";
    }

    /**
     * Apaga uma chave de `config` para que a leitura volte ao padrao da casa.
     *
     * Existe porque "restaurar o padrao" e uma coisa e "gravar o numero do padrao" e outra.
     * Gravando o numero, a linha passa a existir no disco e a tela passa a dizer que a loja
     * ajustou aquilo -- que e exatamente a mentira que {@code FilaDeCalibragem} carrega o
     * campo `ajustada` para nao contar. Apagando, a chave volta ao estado de aparelho recem
     * instalado: quem le devolve o padrao com o motivo "o disco nao tem esta chave".
     *
     * So se aponta para chave de calibragem da tela, nunca para ajuste de outro dono: a
     * purga de dados por tempo continua sendo parametro de retencao e nao DELETE escondido.
     */
    public static String apagarConfig(String chave) {
        return "DELETE FROM config WHERE chave = " + texto(chave);
    }

    /**
     * A janela que acabou de abrir. `fim_em` nasce NULL e so ganha valor quando o
     * radio muda: a linha existe desde o primeiro instante do trecho, entao um
     * aparelho que morre no meio de um Bluetooth desligado nao perde o comeco.
     *
     * Abrir a segunda janela do mesmo radio sem fechar a anterior e recusado pelo
     * indice `idx_janela_radio_aberta`. Quem recebe a recusa e o {@code ProjetorRadios},
     * que sara a linha velha e conta o caso em vez de engolir.
     */
    public static String insertJanelaRadio(String radio, boolean ligado, long inicioMs, long agoraMs) {
        return "INSERT INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em) VALUES ("
                + texto(radio) + ", " + (ligado ? 1 : 0) + ", " + inicioMs + ", NULL, " + agoraMs + ")";
    }

    /**
     * Fecha a linha que `insertJanelaRadio` abriu. O id vem do `Executor.inserir()`
     * que criou a janela, e nao de reler a tabela: dois radios mudando juntos nao
     * podem fechar a janela um do outro.
     */
    public static String fecharJanelaRadio(long id, long fimMs) {
        return "UPDATE janela_radio SET fim_em = " + fimMs + " WHERE id = " + id;
    }

    /**
     * Fecha a janela aberta do radio quando o id dela se perdeu -- o saramento do
     * {@code ProjetorRadios} para a recusa do indice unico.
     *
     * Fecha no instante em que a janela nova comecou, e nao agora: o trecho antigo
     * termina exatamente onde o novo comeca, sem buraco e sem sobreposicao. Com a trava
     * no lugar existe no maximo uma linha aberta por radio; sem ela, o UPDATE fecha
     * todas, que e o estado que o saneamento da v3 deixa.
     */
    public static String fecharJanelaAbertaDoRadio(String radio, long fimMs) {
        return "UPDATE janela_radio SET fim_em = " + fimMs + " WHERE radio = " + texto(radio)
                + " AND fim_em IS NULL";
    }

    /**
     * A historia de energia dentro da janela de retencao, na ordem em que aconteceu.
     *
     * A janela entra na consulta porque ela e lida em toda abertura de processo e cada linha vira
     * objeto vivo em {@code EstadoDosRadios}: sem recorte, o arquivo cresce e a memoria do celular
     * cresce junto. Um LIMIT nao resolveria -- com {@code ORDER BY radio, inicio_em} ele seguraria
     * as janelas mais velhas de cada radio, que sao justamente as que o corte manda para fora do disco.
     *
     * A linha ainda aberta (fim_em NULL) escapa do recorte de proposito. Ela pode ser mais velha
     * que a janela num aparelho que passou meses ligado: sem ela o projector nao tem a linha para
     * fechar, o fechamento vira recusa e o proximo flap abriria outra. Quem garante que existe no
     * maximo uma e o `idx_janela_radio_aberta` no disco; a memoria do projector e o caminho para
     * fechar, nao a trava.
     */
    public static String consultaJanelasRadio(long corteEm) {
        return "SELECT id, radio, ligado, inicio_em, fim_em FROM janela_radio"
                + " WHERE (inicio_em >= " + corteEm + " OR fim_em IS NULL) ORDER BY radio, inicio_em";
    }

    /** Espelho do catalogo em memoria, para a loja operar sem reler o banco. */
    public static String[] popularTags(CatalogoTags catalogo, long agoraMs) {
        List<String> ordens = new ArrayList<String>();
        for (CatalogoTags.Registro r : catalogo.listar()) {
            ordens.add(insertTag(r.codigoTag, r.unidade.name(), r.codigoObjeto, r.rotulo, agoraMs));
        }
        return ordens.toArray(new String[ordens.size()]);
    }

    // ------------------------------------------------------------------ util

    /** Literal SQL entre aspas simples, com o apóstrofo dobrado. Sem isso, "Mesinha d'alva" quebra a ordem. */
    public static String texto(String valor) {
        if (valor == null) {
            return "NULL";
        }
        return "'" + valor.replace("'", "''") + "'";
    }

    public static String textoOpcional(String valor) {
        return valor == null || valor.isEmpty() ? "NULL" : texto(valor);
    }

    public static String numero(Long valor) {
        return valor == null ? "NULL" : String.valueOf(valor.longValue());
    }

    /**
     * O mesmo do {@code numero} para a coluna anulavel que guarda medida de sinal: sem numero
     * escreve NULL, e nao zero. Zero em coluna de dBm e uma leitura de verdade, e a mais
     * otimista que existe.
     */
    public static String numeroOpcional(Integer valor) {
        return valor == null ? "NULL" : String.valueOf(valor.intValue());
    }
}
