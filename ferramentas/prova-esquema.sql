-- SPDX-License-Identifier: GPL-2.0-only
-- Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

-- ============================================================================================
--  CaraCore Eco - prova do esquema contra SQLite de verdade
--  Roda sobre um banco criado pelo DerramarEsquema. Cada SELECT abaixo imprime uma linha
--  [ok] ou [FALHA]; o script .bat procura a palavra FALHA para decidir o portao.
--  Isto nao e um teste de codigo de Android: e a garantia de que a conta que as telas fazem
--  sobre o banco fecha, e de que as guardas escritas no DDL realmente barbam entrada errada.
-- ============================================================================================

-- O SQLite so cobra chaves estrangeiras se a conexao pedir, e o pedido e no-op
-- dentro de transacao. No app e o EcoBanco.onConfigure que liga isso, uma vez
-- por conexao. Aqui, a primeira linha do arquivo de prova faz o mesmo papel.
PRAGMA foreign_keys = ON;

-- 1. Inventario do esquema ------------------------------------------------
SELECT CASE WHEN (SELECT COUNT(*) FROM sqlite_master WHERE type='table'
                   AND name NOT LIKE 'sqlite_%') = 12
            THEN '  [ok]   12 tabelas criadas'
            ELSE '  [FALHA] tabelas: '
               || (SELECT COUNT(*) FROM sqlite_master WHERE type='table'
                     AND name NOT LIKE 'sqlite_%') || ' esperado 12' END;

SELECT CASE WHEN (SELECT COUNT(*) FROM sqlite_master WHERE type='view') = 5
            THEN '  [ok]   5 visoes de leitura criadas'
            ELSE '  [FALHA] visoes: ' || (SELECT COUNT(*) FROM sqlite_master WHERE type='view') END;

SELECT CASE WHEN (SELECT COUNT(*) FROM sqlite_master WHERE type='index' AND sql IS NOT NULL) >= 14
            THEN '  [ok]   indices de consulta criados'
            ELSE '  [FALHA] indices com sql: '
               || (SELECT COUNT(*) FROM sqlite_master WHERE type='index' AND sql IS NOT NULL) END;

-- 2. O que a loja encontra no primeiro dia -------------------------------
SELECT CASE WHEN (SELECT COUNT(*) FROM zona) = 3 AND (SELECT COUNT(*) FROM periodo) = 2
             AND (SELECT COUNT(*) FROM regra_alerta) = 5
            THEN '  [ok]   padroes gravados: 3 zonas, 2 turnos, 5 regras de alerta'
            ELSE '  [FALHA] zonas=' || (SELECT COUNT(*) FROM zona)
               || ' periodos=' || (SELECT COUNT(*) FROM periodo)
               || ' regras=' || (SELECT COUNT(*) FROM regra_alerta) END;

SELECT CASE WHEN (SELECT COUNT(*) FROM config) >= 7
             AND (SELECT valor FROM config WHERE chave='fechamento_inferido_ligado') = '0'
             AND (SELECT valor FROM config WHERE chave='wifi_vizinhos_ligado') = '0'
            THEN '  [ok]   chute por inferencia e telemetria Wi-Fi nascem desligados'
            ELSE '  [FALHA] config: ' || (SELECT COUNT(*) FROM config) END;

-- 3. As guardas do DDL barbam configuracao impossivel --------------------
INSERT OR IGNORE INTO zona (codigo, rotulo, tipo, rssi_entrada, rssi_saida, rssi_piso, votos_entrada,
    janela_entrada_ms, votos_saida, janela_saida_ms, janela_voto_ms, janela_perda_ms,
    fechamento_inferido, janela_inferido_ms, teto_sessao_ms, atualizado_em)
    VALUES ('TESTE_INVERTIDA', 'Entrada mais fraca que saida', 'AREA', -90, -70, -95, 3, 6000, 2, 16000,
    20000, 45000, 0, 600000, 10800000, 1795876200000);

SELECT CASE WHEN (SELECT COUNT(*) FROM zona WHERE codigo='TESTE_INVERTIDA') = 0
            THEN '  [ok]   histerese invertida recusada pelo banco, nao so pelo app'
            ELSE '  [FALHA] banda invertida passou' END;

INSERT OR IGNORE INTO zona (codigo, rotulo, tipo, rssi_entrada, rssi_saida, rssi_piso, votos_entrada,
    janela_entrada_ms, votos_saida, janela_saida_ms, janela_voto_ms, janela_perda_ms,
    fechamento_inferido, janela_inferido_ms, teto_sessao_ms, atualizado_em)
    VALUES ('TESTE_ESTREITA', 'Banda de 5 dB', 'AREA', -70, -75, -95, 3, 6000, 2, 16000, 20000, 45000,
    0, 600000, 10800000, 1795876200000);

SELECT CASE WHEN (SELECT COUNT(*) FROM zona WHERE codigo='TESTE_ESTREITA') = 0
            THEN '  [ok]   banda mais estreita que 6 dB recusada (o ruido venceria)'
            ELSE '  [FALHA] banda de 5 dB passou' END;

INSERT OR IGNORE INTO zona (codigo, rotulo, tipo, rssi_entrada, rssi_saida, rssi_piso, votos_entrada,
    janela_entrada_ms, votos_saida, janela_saida_ms, janela_voto_ms, janela_perda_ms,
    fechamento_inferido, janela_inferido_ms, teto_sessao_ms, atualizado_em)
    VALUES ('TESTE_PERDA', 'Perda antes da saida', 'AREA', -68, -84, -95, 3, 6000, 2, 16000, 20000,
    10000, 0, 600000, 10800000, 1795876200000);

SELECT CASE WHEN (SELECT COUNT(*) FROM zona WHERE codigo='TESTE_PERDA') = 0
            THEN '  [ok]   janela de perda menor que a de saida recusada (diria perda antes de saida)'
            ELSE '  [FALHA] perda antes da saida passou' END;

INSERT OR IGNORE INTO zona (codigo, rotulo, tipo, rssi_entrada, rssi_saida, rssi_piso, votos_entrada,
    janela_entrada_ms, votos_saida, janela_saida_ms, janela_voto_ms, janela_perda_ms,
    fechamento_inferido, janela_inferido_ms, teto_sessao_ms, atualizado_em)
    VALUES ('TESTE_RSSI', 'RSSI fora do mundo', 'AREA', -200, -84, -95, 3, 6000, 2, 16000, 20000, 45000,
    0, 600000, 10800000, 1795876200000);

SELECT CASE WHEN (SELECT COUNT(*) FROM zona WHERE codigo='TESTE_RSSI') = 0
            THEN '  [ok]   RSSI de -200 dBm recusado (numero inventado nao entra)'
            ELSE '  [FALHA] RSSI impossivel passou' END;

INSERT OR IGNORE INTO tag (codigo, unidade, codigo_objeto, rotulo, cadastrada_em)
    VALUES ('TESTE_PESSOA', 'PESSOA', '1', 'Nome de alguem', 1795876200000);

SELECT CASE WHEN (SELECT COUNT(*) FROM tag WHERE codigo='TESTE_PESSOA') = 0
            THEN '  [ok]   LGPD no DDL: a tabela de tags so aceita objeto fisico (mesa, comanda, cartao)'
            ELSE '  [FALHA] unidade PESSOA foi aceita' END;

INSERT OR IGNORE INTO sessao (id, id_local, codigo_tag, codigo_zona, unidade, entrada_em,
    confianca_entrada, estado, created_at, updated_at, dia_local, minuto_entrada, saida_em)
    VALUES (900, 'S900', 'MESA01', 'SALAO', 'MESA', 1795876200000, 'ALTA', 'FECHADA',
    1795876200000, 1795876200000, '2026-11-28', 720, 1795876100000);

SELECT CASE WHEN (SELECT COUNT(*) FROM sessao WHERE id=900) = 0
            THEN '  [ok]   saida antes da entrada recusada (relogio virado nao vira conta negativa)'
            ELSE '  [FALHA] sessao com saida anterior a entrada passou' END;

INSERT OR IGNORE INTO segmento (sessao_id, codigo_zona, rotulo_zona, inicio_em)
    VALUES (99999, 'SALAO', 'Salao', 1795876200000);

SELECT CASE WHEN (SELECT COUNT(*) FROM segmento WHERE sessao_id=99999) = 0
            THEN '  [ok]   segmento orfo recusado: todo trecho aponta para uma visita que existe'
            ELSE '  [FALHA] segmento sem sessao passou' END;

-- 4. As contas que as telas fazem ----------------------------------------
INSERT INTO sessao (id, id_local, codigo_tag, codigo_zona, unidade, codigo_objeto, entrada_em,
    confianca_entrada, estado, tempo_cego_ms, contador_emendas, ultimo_avistamento_em, created_at,
    updated_at, dia_local, minuto_entrada)
    VALUES (901, 'S901', 'MESA01', 'SALAO', 'MESA', '01', 1795876200000, 'ALTA', 'EM_CURSO', 0, 0,
    1795876260000, 1795876200000, 1795876200000, '2026-11-28', 720);

INSERT INTO sessao (id, id_local, codigo_tag, codigo_zona, unidade, codigo_objeto, entrada_em,
    confianca_entrada, estado, tempo_cego_ms, created_at, updated_at, dia_local, minuto_entrada)
    VALUES (902, 'S902', 'MESA02', 'SALAO', 'MESA', '02', 1795876210000, 'ESTREITA',
    'AGUARDANDO_CONFIRMACAO', 50000, 1795876210000, 1795876210000, '2026-11-28', 720);

INSERT INTO sessao (id, id_local, codigo_tag, codigo_zona, unidade, codigo_objeto, entrada_em,
    confianca_entrada, estado, saida_em, confianca_saida, motivo_saida, tempo_cego_ms, created_at,
    updated_at, dia_local, minuto_entrada)
    VALUES (903, 'S903', 'MESA03', 'SALAO', 'MESA', '03', 1795876220000, 'ESTREITA', 'FECHADA',
    1795876920000, 'INFERIDA', 'fechamento inferido', 680000, 1795876220000, 1795876220000,
    '2026-11-28', 720);

INSERT INTO sessao (id, id_local, codigo_tag, codigo_zona, unidade, codigo_objeto, entrada_em,
    confianca_entrada, estado, saida_em, confianca_saida, tempo_cego_ms, created_at, updated_at,
    dia_local, minuto_entrada)
    VALUES (904, 'S904', 'MESA04', 'SALAO', 'MESA', '04', 1795876230000, 'ALTA', 'FECHADA',
    1795876230000 + 100000, 'ESTREITA', 0, 1795876230000, 1795876230000, '2026-11-28', 720);

INSERT INTO sessao (id, id_local, codigo_tag, codigo_zona, unidade, codigo_objeto, entrada_em,
    confianca_entrada, estado, saida_em, confianca_saida, observacao, created_at, updated_at,
    dia_local, minuto_entrada)
    VALUES (905, 'S905', 'MESA05', 'SALAO', 'MESA', '05', 1795876240000, 'ALTA', 'INVALIDA',
    1795876240000 + 60000, 'MANUAL', 'mesa reservada errada', 1795876240000, 1795876240000,
    '2026-11-28', 720);

INSERT INTO segmento (sessao_id, codigo_zona, rotulo_zona, inicio_em, fim_em) VALUES
    (904, 'SALAO',  'Salao',  1795876230000,            1795876230000 + 20000),
    (904, 'BUFFET', 'Buffet', 1795876230000 + 20000,    1795876230000 + 40000),
    (904, 'SALAO',  'Salao',  1795876230000 + 40000,    1795876230000 + 100000);

SELECT CASE WHEN (SELECT COUNT(*) FROM v_ocupacao_atual) = 2
            THEN '  [ok]   v_ocupacao_atual mostra as 2 mesas do salao agora (1 certa + 1 a confirmar)'
            ELSE '  [FALHA] ocupacao atual: ' || (SELECT COUNT(*) FROM v_ocupacao_atual) END;

SELECT CASE WHEN (SELECT COUNT(*) FROM v_ocupacao_atual WHERE estado='AGUARDANDO_CONFIRMACAO') = 1
            THEN '  [ok]   a mesa que precisa de decisao humana aparece separada'
            ELSE '  [FALHA] pendentes de confirmacao nao apareceram' END;

-- S906: fechada por histerese apertada, 40 s de um total de 100 s sem sinal.
-- Nao e chute nem anulacao, entao entra na media; e cega demais, entao chama o
-- operador. As duas coisas ao mesmo tempo, porque a vida real e assim.
INSERT INTO sessao (id, id_local, codigo_tag, codigo_zona, unidade, codigo_objeto, entrada_em,
    confianca_entrada, estado, saida_em, confianca_saida, tempo_cego_ms, created_at, updated_at,
    dia_local, minuto_entrada)
    VALUES (906, 'S906', 'MESA06', 'SALAO', 'MESA', '06', 1795876250000, 'ESTREITA', 'FECHADA',
    1795876250000 + 100000, 'ESTREITA', 40000, 1795876250000, 1795876250000, '2026-11-28', 720);

SELECT CASE WHEN (SELECT visitas FROM v_resumo_turno WHERE codigo_zona='SALAO' AND turno='ALMOCO') = 2
            THEN '  [ok]   v_resumo_turno conta as 2 medidas e exclui a chute INFERIDA e a INVALIDA'
            ELSE '  [FALHA] visitas no almoco: '
               || (SELECT IFNULL(visitas,-1) FROM v_resumo_turno WHERE turno='ALMOCO') END;

SELECT CASE WHEN (SELECT media_ms FROM v_resumo_turno WHERE codigo_zona='SALAO' AND turno='ALMOCO') = 100000
            THEN '  [ok]   a media do turno sai exatamente a residencia medida (100 s)'
            ELSE '  [FALHA] media_ms: '
               || (SELECT IFNULL(media_ms,-1) FROM v_resumo_turno WHERE turno='ALMOCO') END;

SELECT CASE WHEN (SELECT duracao_ms FROM v_arquivo_sessoes WHERE id_local='S903') = 700000
             AND (SELECT duracao_observada_ms FROM v_arquivo_sessoes WHERE id_local='S903') = 20000
            THEN '  [ok]   v_arquivo_sessoes devolve o total e o que foi de fato observado (20 s de 700 s)'
            ELSE '  [FALHA] observada: '
               || (SELECT IFNULL(duracao_observada_ms,-1) FROM v_arquivo_sessoes WHERE id_local='S903') END;

SELECT CASE WHEN NOT EXISTS (SELECT 1 FROM v_arquivo_sessoes WHERE duracao_observada_ms < 0)
            THEN '  [ok]   nenhuma visita aparece com tempo observado negativo'
            ELSE '  [FALHA] tempo observado negativo no arquivo' END;

SELECT CASE WHEN (SELECT COUNT(*) FROM v_segmentos WHERE id_local='S904') = 3
             AND (SELECT SUM(duracao_ms) FROM v_segmentos WHERE id_local='S904')
                 = (SELECT duracao_ms FROM v_arquivo_sessoes WHERE id_local='S904')
            THEN '  [ok]   equacao 4.5 fechada no SQL: soma dos termos de etapa = T_res (100 s)'
            ELSE '  [FALHA] soma segmentos: '
               || (SELECT IFNULL(SUM(duracao_ms),-1) FROM v_segmentos WHERE id_local='S904') END;

SELECT CASE WHEN (SELECT COUNT(*) FROM v_revisao) = 3
            THEN '  [ok]   v_revisao chama o operador para as 3 contas que nao provam nada sozinhas'
                 || ' (pendente, chutada e 97% cega)'
            ELSE '  [FALHA] revisao: ' || (SELECT COUNT(*) FROM v_revisao) || ' linhas' END;

-- 5. Integridade de escrita ----------------------------------------------
UPDATE sessao SET updated_at = 111, observacao = 'virada de mesa' WHERE id = 901;

SELECT CASE WHEN (SELECT updated_at FROM sessao WHERE id=901) > 1000000000000
            THEN '  [ok]   o gatilho do banco reescreveu updated_at sozinho'
            ELSE '  [FALHA] updated_at ficou em ' || (SELECT updated_at FROM sessao WHERE id=901) END;

INSERT INTO leitura (codigo_tag, codigo_zona, leitor, rssi, instante_captura, instante_recebimento,
    tecnologia) VALUES
    ('MESA01','SALAO','balcao',-58,1795800000000,1795800000000,'BLE'),
    ('MESA01','SALAO','balcao',-58,1795876000000,1795876005000,'BLE'),
    ('MESA02','SALAO','tablet',-61,1795876100000,1795876100000,'BLE');

SELECT CASE WHEN (SELECT COUNT(*) FROM leitura) = 3
            THEN '  [ok]   leituras gravadas com os dois relogios (captura e recebimento)'
            ELSE '  [FALHA] leituras: ' || (SELECT COUNT(*) FROM leitura) END;

DELETE FROM leitura WHERE instante_captura < 1795876000000 - 30 * 86400000;

SELECT CASE WHEN (SELECT COUNT(*) FROM leitura) = 3
            THEN '  [ok]   retencao de 30 dias nao apaga o que e novo'
            ELSE '  [FALHA] retencao apagou ' || (3 - (SELECT COUNT(*) FROM leitura)) || ' leitura(s) viva' END;

DELETE FROM leitura WHERE instante_captura < 1795876000000 + 30 * 86400000;

SELECT CASE WHEN (SELECT COUNT(*) FROM leitura) = 0
            THEN '  [ok]   e apaga o que venceu, quando venceu'
            ELSE '  [FALHA] retencao nao cumpriu o corte' END;

INSERT INTO transicao (chave_serie, codigo_tag, codigo_zona, tipo, instante_fato, instante_decisao,
    confianca, motivo, votos_dentro, votos_fora, rssi_ultimo, tecnologia, sessao_id, gravada_em)
    VALUES ('MESA04@SALAO', 'MESA04', 'SALAO', 'ENTRADA', 1795876230000, 1795876236000, 'ALTA',
    '3 votos dentro em 6 s', 3, 0, -58, 'BLE', 904, 1795876236000);

DELETE FROM sessao WHERE id = 904;

SELECT CASE WHEN (SELECT COUNT(*) FROM segmento WHERE sessao_id = 904) = 0
            THEN '  [ok]   apagar a visita leva os trechos junto (ON DELETE CASCADE), sem resto solto'
            ELSE '  [FALHA] sobraram ' || (SELECT COUNT(*) FROM segmento WHERE sessao_id=904)
               || ' segmentos orfos' END;

SELECT CASE WHEN (SELECT COUNT(*) FROM transicao WHERE chave_serie='MESA04@SALAO') = 1
             AND (SELECT sessao_id FROM transicao WHERE chave_serie='MESA04@SALAO') IS NULL
            THEN '  [ok]   a prova de radio sobrevive a visita (SET NULL): o fato fica, a chave sai'
            ELSE '  [FALHA] transicao da prova: '
               || (SELECT COUNT(*) FROM transicao WHERE chave_serie='MESA04@SALAO')
               || ' linha(s), sessao_id='
               || (SELECT IFNULL(CAST(sessao_id AS TEXT),'NULL') FROM transicao
                    WHERE chave_serie='MESA04@SALAO') END;

-- 6. A janela de radio atravessa a morte do processo ----------------------
-- Espelho do que o ProjetorRadios faz no aparelho: a janela nasce linha com `fim_em`
-- NULL e e a MESMA linha que fecha. Se fechar criasse linha nova, um Bluetooth apagado
-- as 21h de ontem e continuado apagado depois de o Android matar o processo viraria dois
-- trechos, e o relatorio do dia leria dois intervalos menores que a verdade.
INSERT INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)
    VALUES ('BLUETOOTH', 0, 1000, NULL, 1000);

UPDATE janela_radio SET fim_em = 1600 WHERE id = last_insert_rowid();

SELECT CASE WHEN (SELECT COUNT(*) FROM janela_radio WHERE radio='BLUETOOTH' AND inicio_em=1000) = 1
             AND (SELECT fim_em FROM janela_radio WHERE radio='BLUETOOTH' AND inicio_em=1000) = 1600
            THEN '  [ok]   janela de radio fecha na mesma linha em que abriu (1600-1000 = 600 ms)'
            ELSE '  [FALHA] fechamento: '
               || (SELECT COUNT(*) FROM janela_radio WHERE radio='BLUETOOTH' AND inicio_em=1000)
               || ' linha(s), fim='
               || (SELECT IFNULL(CAST(fim_em AS TEXT),'NULL') FROM janela_radio
                    WHERE radio='BLUETOOTH' AND inicio_em=1000) END;

-- Aberto o trecho desligado, o app volta a ligar o radio e passa a vigiar o Wi-Fi: os
-- dois radios tem janela aberta no mesmo instante, cada um contando a propria historia.
INSERT INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)
    VALUES ('BLUETOOTH', 1, 2000, NULL, 2000);
INSERT INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)
    VALUES ('WIFI', 1, 2000, NULL, 2000);

SELECT CASE WHEN (SELECT COUNT(*) FROM janela_radio WHERE fim_em IS NULL AND radio='BLUETOOTH') = 1
             AND (SELECT COUNT(*) FROM janela_radio WHERE fim_em IS NULL AND radio='WIFI') = 1
            THEN '  [ok]   os dois radios tem janela aberta ao mesmo tempo, sem um expulsar o outro'
            ELSE '  [FALHA] abertas: ' || (SELECT COUNT(*) FROM janela_radio WHERE fim_em IS NULL) END;

INSERT OR IGNORE INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)
    VALUES ('GPS', 1, 3000, NULL, 3000);

SELECT CASE WHEN (SELECT COUNT(*) FROM janela_radio WHERE radio='GPS') = 0
            THEN '  [ok]   radio que o app nao vigia recusado pelo banco, nao so pelo codigo'
            ELSE '  [FALHA] radio inventado foi aceito' END;

INSERT OR IGNORE INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)
    VALUES ('WIFI', 2, 4000, NULL, 4000);

SELECT CASE WHEN (SELECT COUNT(*) FROM janela_radio WHERE inicio_em=4000) = 0
            THEN '  [ok]   `ligado` que nao e 0 nem 1 recusado (meio estado nao e janela)'
            ELSE '  [FALHA] ligado=2 passou' END;

INSERT OR IGNORE INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)
    VALUES ('WIFI', 1, 5000, 4999, 5000);

SELECT CASE WHEN (SELECT COUNT(*) FROM janela_radio WHERE inicio_em=5000) = 0
            THEN '  [ok]   janela que acaba antes de comecar recusada (relogio virado nao vira conta negativa)'
            ELSE '  [FALHA] fim antes do inicio passou' END;

SELECT CASE WHEN EXISTS (SELECT 1 FROM sqlite_master WHERE type='index'
                           AND name='idx_janela_radio_onde')
            THEN '  [ok]   indice (radio, inicio_em) criado: a leitura do historico nao varre a tabela toda'
            ELSE '  [FALHA] idx_janela_radio_onde ausente' END;

-- A reabertura do historico nao le a tabela toda: o recorte e o prazo de retencao, e a
-- janela que ainda esta aberta entra nele qualquer que seja a idade. Sem a segunda metade
-- da clausula, um Bluetooth desligado ha oito meses perderia o comeco do proprio trecho,
-- porque o projector nao teria id para fechar e o proximo flap nasceria como outra linha.
INSERT INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)
    VALUES ('BLUETOOTH', 1, 2500, 2600, 2600);

SELECT CASE WHEN (SELECT COUNT(*) FROM janela_radio
                  WHERE (inicio_em >= 3000 OR fim_em IS NULL)) = 2
             AND (SELECT COUNT(*) FROM janela_radio
                  WHERE (inicio_em >= 3000 OR fim_em IS NULL) AND fim_em IS NOT NULL) = 0
            THEN '  [ok]   recorte de reabertura: janela vencida e fechada fica fora, aberta fica dentro'
            ELSE '  [FALHA] recorte: ' || (SELECT COUNT(*) FROM janela_radio
                 WHERE (inicio_em >= 3000 OR fim_em IS NULL)) || ' linha(s) no recorte' END;

-- A trava da v3, medida no proprio arquivo: o indice parcial existe e so vale para a
-- linha aberta. UNIQUE na coluna inteira proibiria o radio de piscar de novo; o WHERE
-- e o que deixa varias janelas fechadas do mesmo radio conviverem.
SELECT CASE WHEN EXISTS (SELECT 1 FROM sqlite_master WHERE type='index'
                           AND name='idx_janela_radio_aberta'
                           AND upper(sql) LIKE '%WHERE FIM_EM IS NULL%')
            THEN '  [ok]   trava unica parcial da janela aberta criada no esquema (radio + fim_em NULL)'
            ELSE '  [FALHA] idx_janela_radio_aberta ausente ou sem a clausula parcial' END;

-- O WIFI ja esta aberto desde 2000: a segunda abertura do mesmo radio e recusada pelo
-- banco mesmo com o INSERT cru. Quem trata a recusa e o ProjetorRadios; o esquema e que
-- nao deixa a duplicata nascer. O aviso do SQLite vai para prova-aviso.log, como os da
-- chave estrangeira.
INSERT INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)
    VALUES ('WIFI', 0, 9000, NULL, 9000);

SELECT CASE WHEN (SELECT COUNT(*) FROM janela_radio WHERE radio='WIFI' AND fim_em IS NULL) = 1
             AND (SELECT COUNT(*) FROM janela_radio WHERE inicio_em = 9000) = 0
            THEN '  [ok]   segunda janela aberta do mesmo radio recusada pelo SQLite'
            ELSE '  [FALHA] a segunda janela aberta passou: abertas do WIFI='
               || (SELECT COUNT(*) FROM janela_radio WHERE radio='WIFI' AND fim_em IS NULL) END;

-- Janela fechada nao entra na trava: o mesmo radio pode ter quantas fechadas o dia tiver.
INSERT INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)
    VALUES ('WIFI', 0, 9000, 9500, 9500);
INSERT INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)
    VALUES ('WIFI', 1, 9600, 9700, 9700);

SELECT CASE WHEN (SELECT COUNT(*) FROM janela_radio WHERE radio='WIFI'
                  AND inicio_em IN (9000, 9600) AND fim_em IS NOT NULL) = 2
            THEN '  [ok]   varias janelas fechadas do mesmo radio convivem sem a trava reclamar'
            ELSE '  [FALHA] janelas fechadas do WIFI: '
               || (SELECT COUNT(*) FROM janela_radio WHERE radio='WIFI'
                    AND inicio_em IN (9000, 9600)) END;

-- Fechar a aberta libera a proxima: e a sequencia que o ProjetorRadios faz quando o radio
-- muda (fecha a linha velha e abre a nova no mesmo instante).
UPDATE janela_radio SET fim_em = 9800 WHERE radio='WIFI' AND fim_em IS NULL;

INSERT INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)
    VALUES ('WIFI', 0, 9800, NULL, 9800);

SELECT CASE WHEN (SELECT COUNT(*) FROM janela_radio WHERE radio='WIFI' AND fim_em IS NULL) = 1
             AND (SELECT COUNT(*) FROM janela_radio
                  WHERE inicio_em = 9800 AND fim_em IS NULL) = 1
            THEN '  [ok]   fechar a janela aberta libera a proxima do mesmo radio no mesmo instante'
            ELSE '  [FALHA] abertas do WIFI apos a virada: '
               || (SELECT COUNT(*) FROM janela_radio WHERE radio='WIFI' AND fim_em IS NULL) END;

-- Marcador de fim de corrida: se as linhas acima pararem antes desta, o
-- script foi cortado no meio (erro de sintaxe) e a contagem do .bat denuncia.
SELECT '  [fim] prova encerrada';
