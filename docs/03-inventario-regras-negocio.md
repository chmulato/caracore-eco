# Inventario das regras de negocio

## Direcao de produto atualizada em 02/12/2026

O objetivo do Eco Android (Echo) e medir localmente tempo de residencia e
fluxo/presenca de aparelhos na area de cobertura de lojas, pontos comerciais
ou eventos, sem cadastro previo, para apoiar decisoes operacionais. Nao e um
sistema de seguranca patrimonial, catraca ou identificacao individual.
O produto deve usar uma fonte por vez: Wi-Fi ambiental e preferencial;
se estiver indisponivel, informar o motivo e permitir a escolha manual de
Bluetooth, sem troca automatica. A contagem e a permanencia sao estimativas,
nao contagens de pessoas. Identificadores observados sao temporarios e podem
mudar ou deixar de ser vistos.

### Premissas aprovadas para a evolucao

- Contagem continua a partir do ponto inicial (24h, 48h, 7 dias e ciclo
  mensal), sem teto artificial de 3 horas ou outro limite de duracao.
- Estatisticas de residencia por periodo, incluindo media, mediana e
  distribuicao; zeramento solicitado com historico e backup local restauravel,
  sem perda dos dados coletados.
- Nao reabrir perguntas genericas sobre comercio versus eventos, finalidade,
  privacidade/consentimento generico ou corte artificial de duracao. Isso nao
  substitui decisoes tecnicas ainda necessarias para o comportamento concreto.

Essas premissas definem o objetivo, nao uma prova de desempenho em campo.
A implementacao local e suas limitacoes estao detalhadas abaixo.

O fluxo principal nao exige cadastro de etiquetas nem entradas e saidas
manuais; o fluxo anterior e seus dados permanecem preservados. O metodo atual
agrupa sinais Bluetooth em sessoes estimadas; o endereco bruto nao e gravado,
mas uma chave SHA-256 temporaria e mantida enquanto a sessao esta aberta.
Sua precisao em campo e a politica dos dados existentes ainda precisam de
validacao; o esquema anterior permanece na versao 1.

**A tabela abaixo e um inventario historico da implementacao, nao o contrato
atual do produto.** Em particular, RN-002 e RN-004 a RN-006 nao podem ser
aplicadas ao novo fluxo de cobertura, que nao exige catalogo ou servico BLE
proprio. RN-003 descreve o filtro e o motor de etiquetas; a cobertura Bluetooth
existente usa enderecos temporariamente em memoria, sem grava-los em texto
claro. RN-009 a
RN-013, RN-035 a RN-038 e RN-050 descrevem o fluxo de etiquetas ou intervencao
manual a ser retirado, nao requisitos da nova jornada. As demais regras
dependentes de etiquetas, sessoes e zonas tambem precisam ser reavaliadas;
nenhuma deve ser eliminada do codigo ou marcada como atendida apenas por este
aviso. A matriz e os cenarios historicos continuam como evidencias do sistema
antigo, nao como validacao do novo objetivo.

### Comportamento atualmente implementado e suas limitacoes

- Periodos: ultimas 24 horas no diario; semana e mes atuais transcorridos,
  conforme escolha anterior. Exibir periodo, fonte e estado da observacao.
- Na cobertura Bluetooth, agrupar sinais pelo identificador temporario em
  memoria; encerrar apos 90 segundos sem sinal, com saida no ultimo sinal.
  Essa saida e estimada, nao uma saida fisica confirmada. Sessoes abertas sao
  checkpoints transacionais; o banco guarda apenas o hash SHA-256 do
  identificador enquanto a sessao esta aberta e remove essa chave ao fechar.
  Reinicio com lacuna maior que o timeout fecha a sessao no ultimo sinal salvo;
  o checkpoint mais recente pode atrasar ate um ciclo de amostragem.
- Cada sessao valida contribui uma vez ao total de cada periodo em que tenha
  duracao observada positiva; media e mediana usam somente a intersecao da
  sessao com o periodo. Cada faixa grafica recebe sua propria intersecao.
  Sessoes abertas usam ate o ultimo sinal, nao ate o instante da consulta;
  anuladas e duracao zero ficam fora da contagem e do denominador. A media
  historica de etiquetas mantem seus filtros anteriores.
- `Zerar contagem` salva um marco no banco e recorta a contagem a partir desse
  instante; restaurar volta ao marco anterior sem apagar sessoes posteriores.
  Os marcos sao empilhados, e nao ocorre virada automatica mensal. Esse ponto
  restauravel usa o mesmo banco e nao e copia de seguranca externa; dados
  anteriormente apagados nao podem ser recuperados.
- O banco local separado `eco_cobertura.db` guarda sessoes encerradas e marcos
  sem identificadores de aparelho. Sua migracao propria para a versao 3 (e para a
  4 desde 08/12/2026, que da uma linha de presenca por fonte; ver BUILD.md 10.21) inclui
  checkpoints de sessoes abertas; o `EsquemaBanco.VERSAO` do banco anterior
  permanece 1. O antigo
  comando de limpeza irreversivel de sessoes foi retirado da jornada.
- A API Wi-Fi comum do Android lista pontos de acesso, nao todos os aparelhos
  proximos ([documentacao Android](https://developer.android.com/develop/connectivity/wifi/wifi-scan)).
  Nao contar pontos de acesso como clientes. Na ausencia de fonte ambiental
  comprovada, informar Wi-Fi indisponivel e oferecer selecao manual de
  Bluetooth. Dados de clientes conectados ao roteador nao substituem
  automaticamente a cobertura ambiental escolhida.
- Para validar o metodo, comparar suas estimativas com permanencias conhecidas
  em cenario controlado, incluindo visitas anteriores ao periodo, visitas em
  andamento, perda de sinal, mudanca de identificador e intervalos sem
  amostras. Registrar metodologia, amostras, erro e limites; definir com
  produto criterios de aceitacao antes de afirmar precisao.

Este documento consolida as regras confirmadas no codigo da aplicacao em
01/12/2026, antes da mudanca de direcao acima. Cada regra historica possui
identificador proprio, objetivo, origem e estado de implementacao naquela data.

## Convencoes

- **Implementada**: existe no dominio ou no banco e possui uso no fluxo atual.
- **Configuravel**: existe como parametro ou politica e pode variar por loja.
- **Pendente de superficie**: existe no codigo, mas ainda pode nao ter tela ou
  integracao completa.
- **Incompleta**: depende de configuracao externa ou ainda possui valor vazio.

## 1. Escopo, privacidade e identidade

| ID | Regra | Condicao/resultado | Estado | Evidencia |
|---|---|---|---|---|
| RN-001 | O Eco mede objetos e movimento, nao pessoas. Tags representam mesa, comanda, cartao ou objeto generico. | Nunca exigir nome de pessoa no cadastro ou registro. | Implementada | [CatalogoTags.java](../android/src/main/java/br/com/caracore/eco/dominio/CatalogoTags.java), [UnidadeSessao.java](../android/src/main/java/br/com/caracore/eco/dominio/UnidadeSessao.java) |
| RN-002 | Nao rastrear aparelhos alheios nem dispositivos sem vinculo com o catalogo. | O filtro usa exclusivamente o servico proprio da casa. | Implementada | [FiltroDeVarredura.java](../android/src/main/java/br/com/caracore/eco/dominio/FiltroDeVarredura.java) |
| RN-003 | Nunca usar MAC/endereco fisico como identidade. | Endereco do aparelho nao entra em filtro, criterio ou chave de sessao. | Implementada | [FiltroDeVarredura.java](../android/src/main/java/br/com/caracore/eco/dominio/FiltroDeVarredura.java) |
| RN-004 | Somente UUID proprio de 128 bits e canonico podem compor o filtro BLE. | UUID vazio, nulo, 16 bits, endereco MAC ou formato invalido deve ser recusado. | Implementada | [FiltroDeVarredura.java](../android/src/main/java/br/com/caracore/eco/dominio/FiltroDeVarredura.java), [ScanThrottleGuard.java](../android/src/main/java/br/com/caracore/eco/dominio/ScanThrottleGuard.java) |
| RN-005 | Tags fora do catalogo nao podem abrir visita. | A leitura vira leitura avulsa e nao entra em media. | Implementada | [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java) |
| RN-006 | Uma loja sem tags ativas nao deve varrer. | A varredura fica muda para evitar bateria e coleta inutil. | Implementada | [FiltroDeVarredura.java](../android/src/main/java/br/com/caracore/eco/dominio/FiltroDeVarredura.java) |
| RN-007 | A operacao pode funcionar sem internet ou servidor externo. | Dados de operacao ficam no aparelho. | Implementada no produto; validar infraestrutura em uso | [README.md](../README.md) |
| RN-008 | Atualizar o Eco nao depende de outro produto da Cara Core. | A integracao de atualizacao e autonoma. | Implementada | [README.md](../README.md) |

## 2. Catalogo de tags e unidades

| ID | Regra | Condicao/resultado | Estado | Evidencia |
|---|---|---|---|---|
| RN-009 | A chave de busca da tag e normalizada em maiusculas e sem espacos laterais. | Registro original e mantido, mas consultas tratam variacoes de caixa/espaco como a mesma chave. | Implementada | [CatalogoTags.java](../android/src/main/java/br/com/caracore/eco/dominio/CatalogoTags.java) |
| RN-010 | Tag pode ser MESA, COMANDA, CARTAO ou OBJETO. | Valores fora dessa lista nao podem ser persistidos. | Implementada no banco | [EsquemaBanco.java](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java), [UnidadeSessao.java](../android/src/main/java/br/com/caracore/eco/dominio/UnidadeSessao.java) |
| RN-011 | Tag inativa nao abre sessao. | A entrada so ocorre se `buscarAtiva()` encontrar o registro. | Implementada | [CatalogoTags.java](../android/src/main/java/br/com/caracore/eco/dominio/CatalogoTags.java), [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java) |
| RN-012 | Codigo da tag tem de ser unico no banco. | Registro duplicado nao gera outra identidade. | Implementada | [EsquemaBanco.java](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java) |
| RN-013 | Para a tela, a unidade pode ser encontrada pelo codigo da tag ou pelo objeto cadastrado. | Se nao houver objeto, a tag vira referencia visual. | Implementada | [CatalogoTags.java](../android/src/main/java/br/com/caracore/eco/dominio/CatalogoTags.java) |

## 3. Zonas e histerese BLE

| ID | Regra | Condicao/resultado | Estado | Evidencia |
|---|---|---|---|---|
| RN-014 | Existem dois tipos de zona: AREA e PONTO. | AREA abre/fecha sessoes; PONTO fatia a permanencia em segmentos. | Implementada | [ZonaConfig.java](../android/src/main/java/br/com/caracore/eco/dominio/ZonaConfig.java), [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java) |
| RN-015 | A entrada e mais forte que a saida. | `rssiEntrada > rssiSaida`. | Configuravel | [ZonaConfig.java](../android/src/main/java/br/com/caracore/eco/dominio/ZonaConfig.java) |
| RN-016 | A banda de histerese nao pode ser menor que 6 dB. | Margens menores sao recusadas. | Implementada | [ZonaConfig.java](../android/src/main/java/br/com/caracore/eco/dominio/ZonaConfig.java), [SintoniaRssi.java](../android/src/main/java/br/com/caracore/eco/dominio/SintoniaRssi.java) |
| RN-017 | O piso RSSI nao pode ficar acima do limiar de saida. | Amostras abaixo do piso ficam no estado RUIDO e nao decidem entrada ou saida. | Implementada | [ZonaConfig.java](../android/src/main/java/br/com/caracore/eco/dominio/ZonaConfig.java) |
| RN-018 | Configuracao de zona exige pelo menos 1 voto de entrada e 1 voto de saida. | Entradas/saidas sem votos sao invalidas. | Implementada | [ZonaConfig.java](../android/src/main/java/br/com/caracore/eco/dominio/ZonaConfig.java) |
| RN-019 | A janela de perda deve ser maior que a janela de confirmacao de saida. | Evita que a perda atropela a histerese de saida. | Implementada | [ZonaConfig.java](../android/src/main/java/br/com/caracore/eco/dominio/ZonaConfig.java) |
| RN-020 | Fechamento inferido, quando habilitado, so pode ocorrer depois da perda de sinal. | Fechamento prolongado nao antecede a perda observada. | Configuravel | [ZonaConfig.java](../android/src/main/java/br/com/caracore/eco/dominio/ZonaConfig.java) |
| RN-021 | O valor padrao de sala usa -68 dBm de entrada e -84 dBm de saida. | Entrada exige 3 votos em 6 s; saida exige 2 votos e 16 s sem sinal forte. | Configuravel/padrao | [ZonaConfig.java](../android/src/main/java/br/com/caracore/eco/dominio/ZonaConfig.java) |
| RN-022 | O padrao de ponto usa -70 dBm de entrada e -86 dBm de saida. | Entrada exige 2 votos em 4 s; saida exige 1 voto em 12 s. | Configuravel/padrao | [ZonaConfig.java](../android/src/main/java/br/com/caracore/eco/dominio/ZonaConfig.java) |
| RN-023 | No reconfigurar uma zona em operacao, suas maquinas de histerese sao reiniciadas. | As sessoes abertas continuam existindo, mas novas decisoes usam a nova parametrizacao. | Implementada | [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java) |
| RN-024 | A sintonia precisa de pelo menos 5 amostras dentro e 5 fora. | Menos amostras produz sugestao inutilizavel. | Implementada | [SintoniaRssi.java](../android/src/main/java/br/com/caracore/eco/dominio/SintoniaRssi.java) |
| RN-025 | A sintonia calcula entrada no percentil 10 interno e saida no percentil 90 externo. | Margem abaixo de 6 dB torna a configuracao inutilizavel. | Implementada | [SintoniaRssi.java](../android/src/main/java/br/com/caracore/eco/dominio/SintoniaRssi.java) |

## 4. Entrada, permanencia e saida

| ID | Regra | Condicao/resultado | Estado | Evidencia |
|---|---|---|---|---|
| RN-026 | Entrada so confirma quando votos suficientes coincidem com o tempo minimo de confirmacao. | Sem isso, a tag fica candidata e nao abre sessao. | Implementada | [RastreadorPresenca.java](../android/src/main/java/br/com/caracore/eco/dominio/RastreadorPresenca.java) |
| RN-027 | Saida exige votos de fora e tempo sem sinal forte. | Uma oscilacao momentanea nao fecha a sessao. | Implementada | [RastreadorPresenca.java](../android/src/main/java/br/com/caracore/eco/dominio/RastreadorPresenca.java) |
| RN-028 | Amostras da banda neutra nao entram como voto nem fecham diretamente. | Mantem o estado atual e pode iniciar candidato a saida. | Implementada | [RastreadorPresenca.java](../android/src/main/java/br/com/caracore/eco/dominio/RastreadorPresenca.java) |
| RN-029 | Falta de amostra nao significa saida. | A maquina entra em PERDIDO e a sessao fica aguardando confirmacao. | Implementada | [RastreadorPresenca.java](../android/src/main/java/br/com/caracore/eco/dominio/RastreadorPresenca.java) |
| RN-030 | A recuperacao do sinal nao cria nova sessao. | A sessao anterior continua a mesma. | Implementada | [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java), [RastreadorPresenca.java](../android/src/main/java/br/com/caracore/eco/dominio/RastreadorPresenca.java) |
| RN-031 | Sinal forte reaparecendo cancela uma corrida de saida. | O estado volta a PRESENTE sem gerar entrada ou saida. | Implementada | [RastreadorPresenca.java](../android/src/main/java/br/com/caracore/eco/dominio/RastreadorPresenca.java) |
| RN-032 | Deriva prolongada pode fechar sessao com confianca BAIXA. | A zona calcula uma janela de deriva com base na perda e na confirmacao de saida. | Implementada | [ZonaConfig.java](../android/src/main/java/br/com/caracore/eco/dominio/ZonaConfig.java), [RastreadorPresenca.java](../android/src/main/java/br/com/caracore/eco/dominio/RastreadorPresenca.java) |
| RN-033 | Fechamento inferido exige politica explicitamente ligada. | Quando ligado, so ocorre apos o teto configurado sem amostras. | Configuravel | [RastreadorPresenca.java](../android/src/main/java/br/com/caracore/eco/dominio/RastreadorPresenca.java), [ZonaConfig.java](../android/src/main/java/br/com/caracore/eco/dominio/ZonaConfig.java) |
| RN-034 | Sessao fechada com relogio invertido ancorada a entrada. | Saida anterior a entrada vira entrada e observacao registra correcao de relogio. | Implementada | [Sessao.java](../android/src/main/java/br/com/caracore/eco/dominio/Sessao.java) |
| RN-035 | O operador pode registrar entrada manual. | Entrada manual tem prioridade sobre o radio e usa confianca MANUAL. | Implementada | [RastreadorPresenca.java](../android/src/main/java/br/com/caracore/eco/dominio/RastreadorPresenca.java), [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java) |
| RN-036 | O operador pode fechar uma sessao manualmente. | Saida manual fecha no instante do toque e usa confianca MANUAL. | Implementada | [RastreadorPresenca.java](../android/src/main/java/br/com/caracore/eco/dominio/RastreadorPresenca.java), [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java) |
| RN-037 | O operador pode fechar todas as sessoes de uma unidade por um atalho. | Todas as sessoes abertas ligadas ao mesmo codigo de unidade sao fechadas. | Implementada | [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java) |
| RN-038 | O operador pode invalidar uma sessao. | A sessao sai da contabilidade, fecha no ultimo avistamento e registra motivo. | Implementada | [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java), [Sessao.java](../android/src/main/java/br/com/caracore/eco/dominio/Sessao.java) |

## 5. Emendas, pontos e tempo cego

| ID | Regra | Condicao/resultado | Estado | Evidencia |
|---|---|---|---|---|
| RN-039 | Reentrada dentro da tolerancia reabre a sessao fechada. | A sessao antiga continua; nao cria visita nova. | Configuravel | [PoliticaSessao.java](../android/src/main/java/br/com/caracore/eco/dominio/PoliticaSessao.java), [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java) |
| RN-040 | A tolerancia padrao de emenda e 45 s. | Reaparecimento em ate 45 s reabre a sessao. | Configuravel/padrao | [PoliticaSessao.java](../android/src/main/java/br/com/caracore/eco/dominio/PoliticaSessao.java) |
| RN-041 | Sobreposicao esta desativada por padrao. | Entrada dupla nao cria duas sessoes simultaneas; registra emenda. | Configuravel/padrao | [PoliticaSessao.java](../android/src/main/java/br/com/caracore/eco/dominio/PoliticaSessao.java), [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java) |
| RN-042 | Emenda cria um buraco de tempo cego entre saida retractada e reafirmacao. | Esse intervalo nao vira permanencia observada. | Implementada | [Sessao.java](../android/src/main/java/br/com/caracore/eco/dominio/Sessao.java) |
| RN-043 | A confirmacao manual reaparecendo incrementa o contador de emendas. | O contador serve como termometro de janela curta ou reentrada duplicada. | Implementada | [Sessao.java](../android/src/main/java/br/com/caracore/eco/dominio/Sessao.java) |
| RN-044 | Zonas PONTO nao fazem entrada/saida da residencia. | A entrada altera o segmento atual; a volta reabre o segmento da AREA pai. | Implementada | [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java) |
| RN-045 | Os segmentos somados devem explicar o tempo total de residencia. | A AREA principal abre um segmento na entrada e os PONTOS fatiam o caminho. | Implementada | [Sessao.java](../android/src/main/java/br/com/caracore/eco/dominio/Sessao.java) |
| RN-046 | Sessao suspeita quando a saida foi inferida ou mais de 30% do tempo esta cego. | Entrada em revisao/estatistica conforme a politica. | Implementada | [Sessao.java](../android/src/main/java/br/com/caracore/eco/dominio/Sessao.java) |
| RN-047 | Tempo civil e tempo observado sao contas separadas. | Alertas usam duracao ativa; estatisticas distinguem duracao civil e observada. | Implementada | [Sessao.java](../android/src/main/java/br/com/caracore/eco/dominio/Sessao.java) |

## 6. Politica temporal e modo dormir

| ID | Regra | Condicao/resultado | Estado | Evidencia |
|---|---|---|---|---|
| RN-048 | Leituras entregues com atraso acima de 2 min sao rejeitadas por padrao. | Protege contra Deep Doze reescrever o passado. | Configuravel/padrao | [PoliticaSessao.java](../android/src/main/java/br/com/caracore/eco/dominio/PoliticaSessao.java), [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java) |
| RN-049 | O inventario amostra a cada 30 s por padrao. | Intervalo menor que 1 s e recusado. | Configuravel/padrao | [PoliticaSessao.java](../android/src/main/java/br/com/caracore/eco/dominio/PoliticaSessao.java) |
| RN-050 | Leitura manual pode ser registrada mesmo fora do catalogo. | Entrada manual vale como decisao do operador. | Implementada | [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java) |
| RN-051 | O modo dormir congela relogios de presenca e alertas temporais. | Nao fecha sessoes nem muda duracao civil de modo automatico. | Implementada | [ModoOperacao.java](../android/src/main/java/br/com/caracore/eco/dominio/ModoOperacao.java), [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java) |
| RN-052 | Ao acordar, o periodo de sono e deslocado nos rastreadores. | Os sinais nao acumulam silencio artificial durante o sono. | Implementada | [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java), [RastreadorPresenca.java](../android/src/main/java/br/com/caracore/eco/dominio/RastreadorPresenca.java) |
| RN-053 | O estado de modo sono pode ser restaurado apos reinicio. | IDs de sessao invalidos sao removidos da memoria de pausa. | Implementada | [ModoOperacao.java](../android/src/main/java/br/com/caracore/eco/dominio/ModoOperacao.java) |

## 7. Periodos, limites e ocupacao

| ID | Regra | Condicao/resultado | Estado | Evidencia |
|---|---|---|---|---|
| RN-054 | Periodos sao janelas no formato [inicio, fim). | As extremidades finais nao pertencem ao periodo. | Implementada | [PeriodoOperacao.java](../android/src/main/java/br/com/caracore/eco/dominio/PeriodoOperacao.java) |
| RN-055 | Periodos podem atravessar meia-noite. | O inicio pode ser do dia anterior e o fim do dia seguinte. | Implementada | [PeriodoOperacao.java](../android/src/main/java/br/com/caracore/eco/dominio/PeriodoOperacao.java), [AgendaPeriodos.java](../android/src/main/java/br/com/caracore/eco/dominio/AgendaPeriodos.java) |
| RN-056 | Inicio igual ao fim e recusado. | Nao pode representar 24 horas por periodo vazio. | Implementada | [PeriodoOperacao.java](../android/src/main/java/br/com/caracore/eco/dominio/PeriodoOperacao.java) |
| RN-057 | Almoco padrao: 11:00-14:30, limite de 45 min e capacidade 60. | E aplicado quando o turno esta vigente. | Configuravel/padrao | [PeriodoOperacao.java](../android/src/main/java/br/com/caracore/eco/dominio/PeriodoOperacao.java) |
| RN-058 | Jantar padrao: 18:30-22:30, limite de 75 min e capacidade 60. | E aplicado quando o turno esta vigente. | Configuravel/padrao | [PeriodoOperacao.java](../android/src/main/java/br/com/caracore/eco/dominio/PeriodoOperacao.java) |
| RN-059 | Fora de turno, o limite usa o teto da zona limitado a 30 min por padrao. | Sessao sem turno nao herda limite ausente indefinidamente. | Configuravel/padrao | [AvaliadorAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/AvaliadorAlerta.java) |
| RN-060 | Periodos sobrepostos usam o primeiro cadastro que corresponde. | A agenda registra sobreposicao para a tela de limites. | Implementada | [AgendaPeriodos.java](../android/src/main/java/br/com/caracore/eco/dominio/AgendaPeriodos.java) |
| RN-061 | O inventario conta presentes, em curso e pendentes de confirmacao separadamente. | `presentes = emCurso + pendentes`; pendentes nao sao mascarados como confirmados. | Implementada | [Inventario.java](../android/src/main/java/br/com/caracore/eco/dominio/Inventario.java) |

## 8. Alertas

| ID | Regra | Condicao/resultado | Estado | Evidencia |
|---|---|---|---|---|
| RN-062 | Niveis: OK, AVISO, CRITICO, EXTREMO e REVISAO. | Cada nivel muda severidade e representacao visual/sonora. | Implementada | [NivelAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/NivelAlerta.java) |
| RN-063 | AVISO ocorre a partir de 80% do limite. | Sem som por padrao. | Configuravel/padrao | [NivelAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/NivelAlerta.java), [RegraAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/RegraAlerta.java) |
| RN-064 | CRITICO ocorre a partir de 100% do limite. | Som e vibracao ligados por padrao. | Configuravel/padrao | [NivelAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/NivelAlerta.java), [RegraAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/RegraAlerta.java) |
| RN-065 | EXTREMO ocorre a partir de 130% do limite. | Som e vibracao ligados por padrao. | Configuravel/padrao | [NivelAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/NivelAlerta.java), [RegraAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/RegraAlerta.java) |
| RN-066 | REVISAO ocorre apos 2 min sem sinal em sessao aguardando confirmacao. | O alerta pede decisao humana e pode vibrar, mas nao significa demora do cliente. | Configuravel/padrao | [RegraAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/RegraAlerta.java), [AvaliadorAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/AvaliadorAlerta.java) |
| RN-067 | Uma regra dispara apenas uma vez por nivel por alvo. | Aumentar para nivel mais severo gera novo disparo; repetir o mesmo nivel nao. | Implementada | [AvaliadorAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/AvaliadorAlerta.java) |
| RN-068 | O disparo respeita silencio minimo apos notificacao. | AVISO 5 min, CRITICO 3 min, EXTREMO 10 min e REVISAO 10 min por padrao. | Configuravel/padrao | [RegraAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/RegraAlerta.java) |
| RN-069 | Ocupacao so dispara depois do minimo de visitas configurado. | A regra padrao exige pelo menos 4 pessoas presentes. | Configuravel/padrao | [RegraAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/RegraAlerta.java) |
| RN-070 | Alerta resolvido sai da memoria ativa e fica no banco como prova. | Resolucao registra horario sem apagar o historico. | Implementada | [AvaliadorAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/AvaliadorAlerta.java), [ProjetorBanco.java](../android/src/main/java/br/com/caracore/eco/dados/ProjetorBanco.java) |
| RN-071 | Reconhecimento pelo operador marca quem reconheceu e quando. | O alerta continua registrado/resolvido conforme o ciclo. | Implementada | [AvaliadorAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/AvaliadorAlerta.java) |
| RN-072 | Alerta sem alvo presente vira resolvido automaticamente. | Fecha alertas orfaos na avaliacao seguinte. | Implementada | [AvaliadorAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/AvaliadorAlerta.java) |
| RN-073 | Verde/amarelo nao possuem alarde sonoro por padrao. | Som/vibracao pertencem as regras sonoras configuradas. | Configuravel/padrao | [README.md](../README.md), [RegraAlerta.java](../android/src/main/java/br/com/caracore/eco/dominio/RegraAlerta.java) |

## 9. Relatorios e estatisticas

| ID | Regra | Condicao/resultado | Estado | Evidencia |
|---|---|---|---|---|
| RN-074 | Relatorios suportam DIA, SEMANA e MES. | Os limites do recorte sao locais ao fuso configurado. | Implementada | [RelatorioCobertura.java](../android/src/main/java/br/com/caracore/eco/dominio/RelatorioCobertura.java) |
| RN-075 | Cobertura Bluetooth conta uma passagem por entrada Bluetooth valida. | Sessoes abertas ou inferidas nao entram na media de permanencia. | Implementada | [RelatorioCobertura.java](../android/src/main/java/br/com/caracore/eco/dominio/RelatorioCobertura.java) |
| RN-076 | Cobertura Wi-Fi agrega contagens anonimas de estacoes. | O pico exibido e por amostra, nao identidade. | Implementada | [RelatorioCobertura.java](../android/src/main/java/br/com/caracore/eco/dominio/RelatorioCobertura.java) |
| RN-077 | Permanencia estimada usa apenas intervalos menores ou iguais a 90 s. | Intervalos maiores nao sao estimados como permanencia. | Implementada | [RelatorioCobertura.java](../android/src/main/java/br/com/caracore/eco/dominio/RelatorioCobertura.java) |
| RN-078 | Sessao INFERIDA nao entra na media do turno. | O resumo separa inferidas das visitas confiaveis. | Implementada | [EstatisticaResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/EstatisticaResidencia.java) |
| RN-079 | Sessao INVALIDA nao entra em estatistica. | Fica no historico como prova de ajuste, nao como fato. | Implementada | [EstadoSessao.java](../android/src/main/java/br/com/caracore/eco/dominio/EstadoSessao.java) |
| RN-080 | Vazao e calculada por visitas por hora na janela do turno. | Percentis usam metodo R-7 com interpolacao linear. | Implementada | [EstatisticaResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/EstatisticaResidencia.java) |
| RN-081 | Histograma padrao usa bins de 5 min. | A largura pode ser configurada no metodo. | Implementada | [EstatisticaResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/EstatisticaResidencia.java) |

## 10. Dados, deduplicacao e retencao

| ID | Regra | Condicao/resultado | Estado | Evidencia |
|---|---|---|---|---|
| RN-082 | Cada amostra possui tag, zona, leitor, RSSI e instantes de captura/recebimento. | RSSI e limitado a [-120, 0]. | Implementada no banco | [EsquemaBanco.java](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java) |
| RN-083 | O recebimento nao pode ocorrer antes da captura. | A integridade temporal e validada no banco. | Implementada | [EsquemaBanco.java](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java) |
| RN-084 | Leitura duplicada do mesmo (tag, zona, leitor) em menos de 400 ms e descartada. | Dois leitores diferentes preservam evidencias independentes. | Implementada | [DeduplicadorLeituras.java](../android/src/main/java/br/com/caracore/eco/dominio/DeduplicadorLeituras.java) |
| RN-085 | O deduplicador ordena leituras pelo instante de captura em buffer. | Nao entrega leitura fora de ordem ao motor. | Implementada | [DeduplicadorLeituras.java](../android/src/main/java/br/com/caracore/eco/dominio/DeduplicadorLeituras.java) |
| RN-086 | O buffer do deduplicador possui capacidade de 64 leituras. | Acima desse limite, as mais antigas sao liberadas em ordem. | Implementada | [DeduplicadorLeituras.java](../android/src/main/java/br/com/caracore/eco/dominio/DeduplicadorLeituras.java) |
| RN-087 | O banco usa SQLite privado do app e busy timeout de 5 s. | Concorrencia espera ate 5 s antes de falhar. | Implementada | [EcoBanco.java](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java) |
| RN-088 | Leituras cruas vencidas sao apagadas apos 30 dias por padrao. | Retencao configuravel por chave. | Configuravel/padrao | [EsquemaBanco.java](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java), [ProjetorBanco.java](../android/src/main/java/br/com/caracore/eco/dados/ProjetorBanco.java) |
| RN-089 | Amostras de inventario vencidas sao apagadas apos 180 dias por padrao. | Retencao configuravel por chave. | Configuravel/padrao | [EsquemaBanco.java](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java), [ProjetorBanco.java](../android/src/main/java/br/com/caracore/eco/dados/ProjetorBanco.java) |
| RN-090 | Purga apaga somente leitura e inventario_amostra. | Sessao, transicao, segmento, alerta e configuracao nao sao removidos por essa operacao. | Implementada | [ProjetorBanco.java](../android/src/main/java/br/com/caracore/eco/dados/ProjetorBanco.java) |
| RN-091 | Chaves e id's locais nao podem repetir visitas ja persistidas. | O motor avanca o proximo ID local com base em visitas recompostas. | Implementada | [MotorResidencia.java](../android/src/main/java/br/com/caracore/eco/dominio/MotorResidencia.java) |

## 11. Atualizacao segura

| ID | Regra | Condicao/resultado | Estado | Evidencia |
|---|---|---|---|---|
| RN-092 | Pedido de manifesto aceita somente HTTPS ou HTTP em localhost/127.0.0.1/::1 para bancada. | HTTP externo e recusado. | Implementada | [ClienteDeCanal.java](../android/src/main/java/br/com/caracore/eco/atualizacao/ClienteDeCanal.java) |
| RN-093 | O endereco de producao e fixo em `github.com/chmulato/caracore-eco/releases/latest/download/latest.json` (ativo estavel da release). Nao envia consulta, fragmento, identificador nem token, e nao pergunta a `api.github.com`. **(Trocado em 05/12/2026; ate as 13:05 locais a regra apontava para `api.caracore.com.br/releases/eco/latest.json` -- `docs/01` secao 15.8.)** | Nao envia consulta, fragmento, identificador ou token. | Implementada | [PlanejadorDeCanal.java](../android/src/main/java/br/com/caracore/eco/atualizacao/PlanejadorDeCanal.java), [ClienteDeCanal.java](../android/src/main/java/br/com/caracore/eco/atualizacao/ClienteDeCanal.java) |
| RN-094 | O User-Agent da conferencia e apenas "CaraCore Eco". | Nao envia modelo, versao, casa ou identificador da maquina. | Implementada | [ClienteDeCanal.java](../android/src/main/java/br/com/caracore/eco/atualizacao/ClienteDeCanal.java) |
| RN-095 | O corpo do manifesto tem teto de 64 KiB. | Resposta maior e recusada sem leitura integral. | Implementada | [VerificadorDeCanal.java](../android/src/main/java/br/com/caracore/eco/atualizacao/VerificadorDeCanal.java) |
| RN-096 | A assinatura Ed25519 e conferida sobre os bytes crus do payload. | Espelho aberto no JSON e campos informativos nao alteram o manifesto. | Implementada | [VerificadorDeCanal.java](../android/src/main/java/br/com/caracore/eco/atualizacao/VerificadorDeCanal.java) |
| RN-097 | `key_id` nao seleciona chave. | Somente chave publica embutida no app verifica a assinatura. | Implementada | [VerificadorDeCanal.java](../android/src/main/java/br/com/caracore/eco/atualizacao/VerificadorDeCanal.java) |
| RN-098 | Somente appId `eco` e canal `stable` sao aceitos. | Manifesto de outro produto ou canal e recusado. | Implementada | [ManifestoEco.java](../android/src/main/java/br/com/caracore/eco/atualizacao/ManifestoEco.java) |
| RN-099 | Um manifesto exige `minVersionCode <= versionCode`. | Versao minima superior a versao anunciada e recusada. | Implementada | [ManifestoEco.java](../android/src/main/java/br/com/caracore/eco/atualizacao/ManifestoEco.java) |
| RN-100 | O pacote somente pode vir de hosts permitidos da casa. | download, api, GitHub e objects do GitHub sao aceitos conforme whitelist. | Implementada | [ManifestoEco.java](../android/src/main/java/br/com/caracore/eco/atualizacao/ManifestoEco.java) |
| RN-101 | URL do pacote nao pode ter consulta, fragmento ou credencial de usuario. | URL incompleta ou com componentes extra e recusada. | Implementada | [ManifestoEco.java](../android/src/main/java/br/com/caracore/eco/atualizacao/ManifestoEco.java) |
| RN-102 | URL da loja deve apontar exatamente ao APK canonico da versao. | O nome precisa ser `caracore-eco-<versionName>.apk` no caminho `/eco/`. | Implementada | [ManifestoEco.java](../android/src/main/java/br/com/caracore/eco/atualizacao/ManifestoEco.java), [FichaDaLoja.java](../android/src/main/java/br/com/caracore/eco/atualizacao/FichaDaLoja.java) |
| RN-103 | SHA-256 anunciado deve ter exatamente 64 hexadecimais minusculos. | Outro formato e recusado. | Implementada | [ManifestoEco.java](../android/src/main/java/br/com/caracore/eco/atualizacao/ManifestoEco.java), [ConferenciaDePacote.java](../android/src/main/java/br/com/caracore/eco/atualizacao/ConferenciaDePacote.java) |
| RN-104 | O APK baixado deve ter tamanho e SHA-256 iguais ao manifesto. | Divergencia descarta o arquivo da pasta privada. | Implementada | [ConferenciaDePacote.java](../android/src/main/java/br/com/caracore/eco/atualizacao/ConferenciaDePacote.java) |
| RN-105 | A instalacao requer pacote validado e URI segura do FileProvider. | URI `file://`, autoridade incorreta ou caminho fora do pacote validado e recusada. | Implementada | [OrdemDeInstalacao.java](../android/src/main/java/br/com/caracore/eco/atualizacao/OrdemDeInstalacao.java) |
| RN-106 | Conferencias automaticas tem piso de 1 min entre chamadas. | Mesmo com atraso crescendo, chamadas repetidas nao martelam o canal. | Implementada | [PlanejadorDeCanal.java](../android/src/main/java/br/com/caracore/eco/atualizacao/PlanejadorDeCanal.java) |
| RN-107 | Depois da primeira conferencia sem novidade, o atraso inicial e 15 min. | Sem novidade, tenta dobrou ate o teto de 24 h. | Implementada | [PlanejadorDeCanal.java](../android/src/main/java/br/com/caracore/eco/atualizacao/PlanejadorDeCanal.java) |
| RN-108 | Falha de transporte usa backoff proprio ate 1 h. | O app nao continua martelando o servidor fora da rede. | Implementada | [PlanejadorDeCanal.java](../android/src/main/java/br/com/caracore/eco/atualizacao/PlanejadorDeCanal.java) |
| RN-109 | Pedido manual nao respeita o backoff, mas mantem piso de 1 min. | Usuario pode procurar atualizacao por vontade propria sem toc-toc acelerado. | Implementada | [PlanejadorDeCanal.java](../android/src/main/java/br/com/caracore/eco/atualizacao/PlanejadorDeCanal.java) |
| RN-110 | Relogio do aparelho voltando para tras libera nova conferencia. | Nao deixar o app ficar dias sem checar por subtracao negativa. | Implementada | [PlanejadorDeCanal.java](../android/src/main/java/br/com/caracore/eco/atualizacao/PlanejadorDeCanal.java) |

## 12. Lacunas e pendencias conhecidas

| Tema | Situacao atual | Impacto no inventario |
|---|---|---|
| Chave publica Ed25519 embutida | Colada no `HEAD` desde 05/12/2026 (campo na linha 46 de `ChaveDoCanal.java`, medido 06/12). As duas etiquetas publicadas (`v1.0.0`, `v1.0.1`) seguem com a linha vazia. | Atualizacao real recusada por todo pacote ja instalado, ate o proximo corte levar a chave. |
| Publicacao do pacote | A vitrine declara que ainda nao existe pacote para instalar. | RN-092 a RN-110 representam o canal implementado, nao disponibilidade comercial. |
| Tela de configuracao | Muitas politicas existem no dominio/banco, mas algumas ainda nao possuem editor completo. | A regra deve ser tratada como configuravel, nao necessariamente editavel hoje pela interface. |
| Reconfiguracao em voo | Algumas politicas sao objetos imutaveis ou reconfiguradas por metodos pontuais. | Persistencia e UX devem ser validadas em integracao antes de declarar fluxo completo. |

## 13. Ordem recomendada para manutencao

1. Alterar uma regra no objeto de dominio correspondente.
2. Atualizar o constraint ou a configuracao no banco, quando aplicavel.
3. Cobrir o limite, transicao e caso oposto em teste unitario.
4. Atualizar painel, relatorio e visualizacao que dependem da regra.
5. Registrar a regra neste documento com evidencias e estado.

## 14. Rastreabilidade de testes de regressao

Os testes JUnit existentes e os adicionados nesta rodada cobrem as regras puras
do dominio, as decisoes do canal e a logica da camada de dados. As regras que
dependem de SQLite real, Android ou validacao operacional estao identificadas
abaixo como integracao ou pendencia, nao como cobertura unitária.

| IDs RN | Cobertura automatizada |
|---|---|
| RN-001 | [CatalogoTagsTest.java](../android/src/test/java/br/com/caracore/eco/dominio/CatalogoTagsTest.java) |
| RN-002 a RN-007 | [ResilienciaVarreduraTest.java](../android/src/test/java/br/com/caracore/eco/dominio/ResilienciaVarreduraTest.java), [MotorResidenciaBancadaTest.java](../android/src/test/java/br/com/caracore/eco/dominio/MotorResidenciaBancadaTest.java), [LinhaDeCoberturaTest.java](../android/src/test/java/br/com/caracore/eco/dominio/LinhaDeCoberturaTest.java); a fronteira de rede da RN-007 ganhou guarda propria em 11/12/2026: [GuardaDeRedeDoFluxoLocalTest.java](../android/src/test/java/br/com/caracore/eco/comum/GuardaDeRedeDoFluxoLocalTest.java) |
| RN-008 | [ClienteDeCanalTest.java](../android/src/test/java/br/com/caracore/eco/atualizacao/ClienteDeCanalTest.java) |
| RN-009 a RN-025 | [RegrasConfiguracaoTest.java](../android/src/test/java/br/com/caracore/eco/dominio/RegrasConfiguracaoTest.java), [ResilienciaVarreduraTest.java](../android/src/test/java/br/com/caracore/eco/dominio/ResilienciaVarreduraTest.java), [SintoniaRssiTest.java](../android/src/test/java/br/com/caracore/eco/dominio/SintoniaRssiTest.java) |
| RN-026 a RN-053 | [MotorResidenciaBancadaTest.java](../android/src/test/java/br/com/caracore/eco/dominio/MotorResidenciaBancadaTest.java), [ModoOperacaoTest.java](../android/src/test/java/br/com/caracore/eco/dominio/ModoOperacaoTest.java) |
| RN-054 a RN-061 | [RegrasConfiguracaoTest.java](../android/src/test/java/br/com/caracore/eco/dominio/RegrasConfiguracaoTest.java), [LinhaDeOperacaoTest.java](../android/src/test/java/br/com/caracore/eco/dominio/LinhaDeOperacaoTest.java), [AvaliadorAlertaTest.java](../android/src/test/java/br/com/caracore/eco/dominio/AvaliadorAlertaTest.java) |
| RN-062 a RN-073 | [AvaliadorAlertaTest.java](../android/src/test/java/br/com/caracore/eco/dominio/AvaliadorAlertaTest.java), [MotorResidenciaBancadaTest.java](../android/src/test/java/br/com/caracore/eco/dominio/MotorResidenciaBancadaTest.java), [PainelDeGestaoTest.java](../android/src/test/java/br/com/caracore/eco/dominio/PainelDeGestaoTest.java) |
| RN-074 a RN-081 | [RelatorioCoberturaTest.java](../android/src/test/java/br/com/caracore/eco/dominio/RelatorioCoberturaTest.java), [EstatisticaResidenciaTest.java](../android/src/test/java/br/com/caracore/eco/dominio/EstatisticaResidenciaTest.java), [ResumoTurnoTest.java](../android/src/test/java/br/com/caracore/eco/dominio/ResumoTurnoTest.java), [SerieOcupacaoTest.java](../android/src/test/java/br/com/caracore/eco/dominio/SerieOcupacaoTest.java), [PainelDeGestaoTest.java](../android/src/test/java/br/com/caracore/eco/dominio/PainelDeGestaoTest.java), [MotorResidenciaBancadaTest.java](../android/src/test/java/br/com/caracore/eco/dominio/MotorResidenciaBancadaTest.java) |
| RN-082 a RN-086 | [RegrasConfiguracaoTest.java](../android/src/test/java/br/com/caracore/eco/dominio/RegrasConfiguracaoTest.java), [DeduplicadorLeiturasTest.java](../android/src/test/java/br/com/caracore/eco/dominio/DeduplicadorLeiturasTest.java) |
| RN-087 | [EcoBancoInstrumentadoTest.java](../android/src/androidTest/java/br/com/caracore/eco/aparelho/EcoBancoInstrumentadoTest.java) |
| RN-088 a RN-090 | [ProjetorBancoRetencaoTest.java](../android/src/test/java/br/com/caracore/eco/dados/ProjetorBancoRetencaoTest.java), [EcoBancoInstrumentadoTest.java](../android/src/androidTest/java/br/com/caracore/eco/aparelho/EcoBancoInstrumentadoTest.java) |
| RN-091 | [RecomposerBancoTest.java](../android/src/test/java/br/com/caracore/eco/dados/RecomposerBancoTest.java), [MotorResidenciaBancadaTest.java](../android/src/test/java/br/com/caracore/eco/dominio/MotorResidenciaBancadaTest.java) |
| RN-092 a RN-110 | [ClienteDeCanalTest.java](../android/src/test/java/br/com/caracore/eco/atualizacao/ClienteDeCanalTest.java), [AvisoDeNovidadeTest.java](../android/src/test/java/br/com/caracore/eco/atualizacao/AvisoDeNovidadeTest.java), [DescodificadorBase64Test.java](../android/src/test/java/br/com/caracore/eco/atualizacao/DescodificadorBase64Test.java), [PlanejadorDeCanalTest.java](../android/src/test/java/br/com/caracore/eco/atualizacao/PlanejadorDeCanalTest.java), [ConferenciaDePacoteTest.java](../android/src/test/java/br/com/caracore/eco/atualizacao/ConferenciaDePacoteTest.java) |

### Lacunas de cobertura que permanecem

| IDs RN | O que falta provar | Tipo de teste indicado |
|---|---|---|
| RN-001 | O teste garante que cadastrar uma tag nao exige nome de pessoa. Como `rotulo` e texto livre, ainda nao existe criterio seguro para detectar nomes inseridos nesse campo. | Definir uma politica verificavel para o uso de `rotulo`; nao inferir nomes automaticamente. |
| RN-007 | `OperacaoLocalInstrumentadoTest` passou (4/4) em 01/12/2026 no AVD `eco-qa-33`, API 33, com modo aviao ligado. Ainda nao ha automacao que force modo offline em toda execucao futura. **Em 11/12/2026 a segunda alternativa da manutencao foi implementada:** `GuardaDeRedeDoFluxoLocalTest` (4 casos) roda em toda execucao da cartilha e do Gradle e falha se `dominio/` ou `dados/` importarem `java.net`, se a rede do codigo principal sair dos quatro arquivos pinados (dois de rede local e dois do canal opcional) ou se biblioteca de rede de terceiros entrar. A execucao em modo aviao continua sendo a de 01/12/2026, e a bancada fisica segue `NAO EXECUTADO`. | Configurar a esteira instrumentada para executar o fluxo local sem conectividade ou adicionar uma guarda de arquitetura contra dependencias de rede no fluxo operacional. A guarda foi a via escolhida; a esteira em modo aviao continua opcional e nao bloqueia a regra. |

### Regras com prova de integracao, nao unitaria

| IDs RN | Prova existente | Manutencao |
|---|---|---|
| RN-010 e RN-012 | Casos de unidade invalida e codigo duplicado passaram no SQLite Android real (01/12/2026, `eco-qa-33`, API 33). | Preservar `EcoBancoInstrumentadoTest`; nao substituir por mock JVM. |
| RN-088 a RN-090 | O teste real de expurgo passou no Android (01/12/2026, `eco-qa-33`, API 33), cobrindo cortes e preservacao de sessoes, segmentos, transicoes, alertas e configuracoes. | Preservar `EcoBancoInstrumentadoTest`; testes unitarios simulados sao complemento. |

O runner JVM e [ferramentas/rodar-testes-unitarios.bat](../ferramentas/rodar-testes-unitarios.bat).
Ele descobre automaticamente cada `*Test.java`, compila dominio, dados, canal e
comum em Java 8 e nao precisa do Android SDK. O Gradle `testDebugUnitTest` continua
sendo uma segunda porta; exige um Android SDK configurado.

## 15. Catalogo consolidado de cenarios unicos

Ha um cenario canonico por regra de negocio: C-RN001 a C-RN110. Portanto,
nenhum cenario e dono de mais de uma RN e nenhuma RN depende de cenarios
duplicados para contar como coberta. Limites, casos positivos/negativos e
variacoes abaixo sao vetores do mesmo cenario e da mesma decisao, nao cenarios
adicionais. Eles podem ser metodos JUnit separados por legibilidade, mas devem
continuar ligados ao mesmo ID e nunca ser somados como regras/cenarios distintos.

Para evitar sobreposicao entre regras vizinhas, mantenha constantes as demais
condicoes e observe somente o oraculo da RN indicada. Um teste ponta a ponta
pode verificar varias camadas, mas e prova complementar: nao substitui os
cenarios canonicos nem atribui a si a cobertura exclusiva de varias RNs. Esta
matriz e um contrato de planejamento, nao afirma que todos os cenarios ja
estejam automatizados. A secao 14 continua sendo a rastreabilidade dos testes
existentes por classe; ela deve ser refinada para apontar o metodo exato.

### Escopo, catalogo e zonas (RN-001 a RN-025)

| Cenario canonico | Variacoes do mesmo caso | Oraculo exclusivo |
|---|---|---|
| C-RN001 | Cadastrar item fisico sem nome de pessoa, com `rotulo` ausente e vazio. | Cadastro e operacao nao exigem nome; nao define heuristica para detectar nomes em texto livre. |
| C-RN002 | Anunciar UUID do servico proprio e UUID alheio, mantendo a tag fixa. | Filtro admite somente o servico proprio; nao decide se a tag abre sessao. |
| C-RN003 | Reapresentar a mesma tag com endereco de radio diferente. | Identidade da visita continua sendo a tag, nunca MAC/endereco. |
| C-RN004 | UUID proprio canonico de 128 bits versus nulo, vazio, curto, MAC ou malformado. | Somente UUID proprio canonico e aceito pelo filtro. |
| C-RN005 | Entregar ao motor leitura valida de tag ativa versus tag fora do catalogo. | Somente tag ativa pode abrir visita; fora do catalogo pode ser avulsa, mas nao abre sessao nem entra na media. O filtro de servico fica fora deste caso. |
| C-RN006 | Pedir varredura sem tags ativas e com ao menos uma ativa. | Guarda bloqueia o primeiro pedido e permite o segundo; nao testa filtro nem sessao. |
| C-RN007 | Abrir e manter operacao local sem internet, incluindo perda de conectividade durante o uso. | Cadastro, leitura local e relatorio continuam disponiveis sem servidor. |
| C-RN008 | Atualizar o Eco sem disponibilidade de outro produto Cara Core. | Atualizacao do Eco permanece independente de outro produto. |
| C-RN009 | Registrar chave com caixa/espacos, consultar pela forma normalizada e ler/listar o registro. | Consulta encontra a mesma chave e nao reescreve o valor original. |
| C-RN010 | Persistir cada unidade permitida e uma unidade fora da enumeracao. | MESA/COMANDA/CARTAO/OBJETO passam; unidade invalida e recusada pelo banco. |
| C-RN011 | Tentar entrada com tag inativa e ativa, mantendo o sinal elegivel. | Inativa nao abre sessao; ativa pode abrir. |
| C-RN012 | Inserir duas tags com o mesmo codigo no SQLite real. | Segunda identidade e recusada; nao surge duplicata. |
| C-RN013 | Buscar unidade com objeto cadastrado e sem objeto cadastrado. | Retorna codigo do objeto quando presente; caso contrario, codigo da tag. |
| C-RN014 | Construir uma zona AREA e uma PONTO, sem enviar transicoes. | Classificacao de tipo esta correta; efeito de fluxo e isolado em C-RN044. |
| C-RN015 | Limiar de entrada mais forte que saida versus limiares iguais/invertidos, com margem >= 6 dB no caso valido. | Ordem entrada/saida e aceita ou recusada; margem menor que 6 dB pertence somente a C-RN016. |
| C-RN016 | Margem exatamente 6 dB versus margem positiva abaixo de 6 dB, mantendo ordem valida. | Limite 6 dB e aceito; margem menor e recusada. |
| C-RN017 | Piso abaixo, igual e acima do limiar de saida; com zona valida, amostra abaixo do piso. | Piso acima e recusado; piso igual/abaixo e aceito; amostra abaixo vira RUIDO sem decidir. |
| C-RN018 | Configurar votos de entrada/saida ambos positivos e omitir cada um separadamente. | Exige ao menos um voto para cada direcao. |
| C-RN019 | Janela de perda maior, igual ou menor que confirmacao de saida. | Somente janela de perda maior e aceita. |
| C-RN020 | Habilitar inferencia; comparar ausencia antes da perda, apos perda mas antes do atraso e apos o atraso. | Fechamento inferido exige perda e atraso configurado. |
| C-RN021 | Criar AREA padrao e inspecionar todos os parametros de limiar/voto/janela. | Valores padrao da AREA sao -68/-84 dBm, 3 votos/6 s e 2 votos/16 s sem sinal forte. |
| C-RN022 | Criar PONTO padrao e inspecionar todos os parametros de limiar/voto/janela. | Valores padrao do PONTO sao -70/-86 dBm, 2 votos/4 s e 1 voto/12 s. |
| C-RN023 | Reconfigurar zona com candidato e sessao aberta; depois enviar nova amostra. | Candidato antigo reinicia, sessao aberta permanece e decisao nova usa parametros novos. |
| C-RN024 | Sintonia com menos de 5 amostras de qualquer grupo e com pelo menos 5 de cada. | Amostras insuficientes tornam resultado inutilizavel; com minimo suficiente pode calcular se demais condicoes forem validas. |
| C-RN025 | Valores conhecidos para percentis e margem resultante exatamente 6 dB ou abaixo. | Entrada usa P10 interno, saida P90 externo; abaixo de 6 dB invalida e exatamente 6 dB e utilizavel. |

### Presenca, sessoes e tempo (RN-026 a RN-053)

| Cenario canonico | Variacoes do mesmo caso | Oraculo exclusivo |
|---|---|---|
| C-RN026 | Entrada antes e depois de completar votos e tempo minimo. | Antes nao abre; ao completar ambos abre uma sessao. |
| C-RN027 | Saida antes e depois de completar votos externos e tempo sem sinal forte. | Antes mantem sessao aberta; ao completar fecha. |
| C-RN028 | Amostra neutra durante presenca e durante candidato de saida. | Neutra nao vota nem fecha diretamente; pode iniciar candidato sem contar como voto externo. |
| C-RN029 | Sessao aberta seguida de silencio sem qualquer amostra nova. | Estado vira PERDIDO/aguardando; silencio sozinho nao fecha visita. |
| C-RN030 | Recuperar sinal depois de PERDIDO e antes de fechar. | Mantem a mesma sessao, sem nova entrada. |
| C-RN031 | Sinal forte reaparece enquanto ainda ha corrida de saida, sem PERDIDO. | Cancela corrida sem entrada/saida adicional; nao e o caso de recuperacao apos PERDIDO (C-RN030). |
| C-RN032 | Fechar por deriva prolongada conforme janela configurada. | Confianca da saida e BAIXA; suspeicao estatistica e C-RN046. |
| C-RN033 | Exceder teto com inferencia desligada e ligada. | Desligada nao fecha; ligada pode fechar; precondicao temporal perda/atraso e C-RN020. |
| C-RN034 | Fechar com saida anterior a entrada. | Saida ancora na entrada e observacao registra correcao do relogio. |
| C-RN035 | Tag ativa com entrada candidata por radio e decisao manual do operador. | Entrada manual prevalece e recebe confianca MANUAL; elegibilidade sem cadastro e C-RN050. |
| C-RN036 | Fechar sessao manualmente em instante conhecido. | Saida usa instante do comando e confianca MANUAL. |
| C-RN037 | Fechar em lote uma unidade com varias sessoes e manter sessao de outra unidade. | Fecha todas e somente as sessoes ligadas a unidade alvo. |
| C-RN038 | Invalidar sessao aberta com motivo e ultimo avistamento conhecido. | Sai da contabilidade, fecha no ultimo avistamento e preserva motivo. |
| C-RN039 | Tolerancia customizada; reaparecer antes, no limite e depois dele. | Antes/no limite reabre a mesma sessao; depois nao reabre a antiga. |
| C-RN040 | Politica padrao de 45 s; reaparecer exatamente no limite e logo depois. | No limite emenda; acima do limite nao emenda. |
| C-RN041 | Repetir entrada da mesma tag com sobreposicao desligada e ligada. | Desligada preserva sessao existente e conta emenda; ligada abre sobreposicao. |
| C-RN042 | Retractar saida e reafirmar presenca apos intervalo cego conhecido. | Intervalo cego nao e somado ao tempo observado. |
| C-RN043 | Confirmar manualmente uma reentrada/emenda. | Contador de emendas incrementa uma vez por confirmacao. |
| C-RN044 | Com AREA aberta, atravessar/sair de PONTO e retornar a AREA. | PONTO muda segmentos, sem criar/fechar residencia. |
| C-RN045 | Fechar visita com termos de AREA e PONTO. | Soma de segmentos explica residencia sem duplicar tempo. |
| C-RN046 | Avaliar uma saida inferida e percentuais de tempo cego exatamente 30% e acima de 30%. | Inferida ou cego >30% marca suspeita conforme politica; exatamente 30% nao ultrapassa o criterio percentual. |
| C-RN047 | Para a mesma sessao, comparar duracao ativa, civil e observada em alerta e estatistica. | Alerta usa duracao ativa; estatistica distingue civil de observada. |
| C-RN048 | Entregar amostra com atraso exatamente 2 min e acima do limite padrao. | No limite aceita; acima rejeita. Lacuna entre amostras para estimativa e C-RN077. |
| C-RN049 | Consultar padrao 30 s e configurar abaixo de 1 s, exatamente 1 s e acima. | Padrao e 30 s; abaixo de 1 s recusa; minimo e aceito. |
| C-RN050 | Registrar entrada manual para tag sem cadastro. | Decisao manual e aceita apesar da ausencia no catalogo; prioridade com radio e C-RN035. |
| C-RN051 | Entrar em dormir com sessao e alertas temporais ativos e avancar relogio. | Relogios congelam; sessao nao fecha nem altera duracao civil automaticamente. |
| C-RN052 | Dormir por intervalo conhecido e acordar. | Temporizadores sao deslocados pelo sono, sem acumular silencio artificial. |
| C-RN053 | Reiniciar com sono persistido e IDs de sessao validos/inexistentes. | Estado restaura; IDs sem sessao correspondente sao descartados. |

### Periodos, alertas e relatorios (RN-054 a RN-081)

| Cenario canonico | Variacoes do mesmo caso | Oraculo exclusivo |
|---|---|---|
| C-RN054 | Consultar inicio, interior e fim da janela. | Janela e [inicio,fim): inicio pertence e fim nao. |
| C-RN055 | Consultar periodo que atravessa meia-noite antes e depois da virada. | Ambos os trechos pertencem ao mesmo periodo. |
| C-RN056 | Configurar inicio igual e diferente do fim. | Igual e recusado; diferente e valido. |
| C-RN057 | Consultar almoco padrao. | 11:00-14:30, limite 45 min e capacidade 60. |
| C-RN058 | Consultar jantar padrao. | 18:30-22:30, limite 75 min e capacidade 60. |
| C-RN059 | Fora de turno, comparar teto de zona abaixo, igual e acima de 30 min. | Limite segue teto da zona, limitado ao padrao de 30 min. |
| C-RN060 | Periodos sobrepostos cadastrados em ordem conhecida. | Primeiro correspondente e escolhido e sobreposicao registrada. |
| C-RN061 | Inventario com confirmados e pendentes conhecidos. | Pendentes e confirmados permanecem separados; presentes e sua soma. |
| C-RN062 | Representar valores conhecidos dos cinco niveis. | Cada nivel tem severidade/representacao correta; limiares numericos sao C-RN063 a C-RN066. |
| C-RN063 | Duracao imediatamente abaixo e em 80% do limite. | Transicao para AVISO ocorre no limiar; som padrao e C-RN073. |
| C-RN064 | Duracao imediatamente abaixo e em 100% do limite. | Transicao para CRITICO ocorre no limiar; som/vibracao padrao sao C-RN073. |
| C-RN065 | Duracao imediatamente abaixo e em 130% do limite. | Transicao para EXTREMO ocorre no limiar; som/vibracao padrao sao C-RN073. |
| C-RN066 | Sessao aguardando confirmacao com ausencia abaixo e em 2 min. | REVISAO so pode surgir no limite; mensagem nao atribui demora ao cliente. |
| C-RN067 | Reavaliar mesmo nivel do mesmo alvo e depois um nivel mais severo. | Mesmo nivel nao duplica; nivel mais severo gera novo disparo. |
| C-RN068 | Repetir notificacao antes e no fim do silencio padrao por nivel. | Respeita 5/3/10/10 min para AVISO/CRITICO/EXTREMO/REVISAO. |
| C-RN069 | Ocupacao abaixo e no minimo padrao de 4 visitas. | Abaixo nao dispara; no minimo pode disparar. |
| C-RN070 | Resolver explicitamente alerta ativo e recarregar historico. | Sai da memoria ativa, permanece no banco com horario de resolucao; orfao automatico e C-RN072. |
| C-RN071 | Reconhecer alerta com operador e instante conhecidos. | Preserva autor e horario do reconhecimento. |
| C-RN072 | Remover alvo com alerta aberto e avaliar novamente sem resolver manualmente. | Alerta orfao e resolvido automaticamente. |
| C-RN073 | Verificar som/vibracao dos niveis verde/amarelo por padrao e uma regra explicitamente configurada. | Padrao nao alarma; configuracao sonora explicita e respeitada, sem testar limiares de nivel. |
| C-RN074 | Gerar DIA, SEMANA e MES no fuso configurado. | Limites e granularidade correspondem ao periodo local selecionado. |
| C-RN075 | Relatorio Bluetooth com entradas validas distintas e sessoes confirmadas, abertas e inferidas. | Conta passagens por entrada valida; media inclui somente sessoes fechadas confirmadas. Deduplicacao crua e C-RN084; resumo de turno e C-RN078. |
| C-RN076 | Agregar contagens anonimas Wi-Fi de varias amostras. | Pico e por amostra; nenhuma identidade de estacao e criada. |
| C-RN077 | Estimar lacunas entre amostras de 90 s e maiores que 90 s. | Ate 90 s estima; acima nao interpola. Atraso de recebimento e C-RN048. |
| C-RN078 | Resumo de turno com sessoes confirmadas, inferidas, anuladas e em curso. | Denominador/media exclui inferidas; contagens permanecem separadas. A media de cobertura e C-RN075. |
| C-RN079 | Estatistica com sessoes validas e INVALIDAS. | INVALIDAS nao entram na estatistica, mas ficam no historico. |
| C-RN080 | Calcular visitas/hora e percentis de conjunto conhecido na janela do turno. | Vazao usa janela do turno e percentis usam R-7 com interpolacao linear. |
| C-RN081 | Histograma sem configuracao e com largura configurada. | Padrao e bins de 5 min; largura configurada altera somente a granularidade dos bins. |

### Persistencia, deduplicacao e atualizacao (RN-082 a RN-110)

| Cenario canonico | Variacoes do mesmo caso | Oraculo exclusivo |
|---|---|---|
| C-RN082 | Persistir leitura completa com RSSI -120, 0, abaixo e acima da faixa. | Campos obrigatorios e limites inclusivos [-120,0] respeitados; fora recusado. |
| C-RN083 | Captura igual ao recebimento e recebimento anterior a captura. | Igual e aceito; recebimento anterior e recusado. |
| C-RN084 | Duplicar (tag,zona,leitor) abaixo, no limite e acima de 400 ms; repetir por outro leitor. | Duplicata do mesmo leitor abaixo e descartada; limite/acima e leitor diferente preservam evidencia. |
| C-RN085 | Entregar leituras fora de ordem sem exceder capacidade. | Buffer entrega em ordem de instante de captura. |
| C-RN086 | Inserir 65 leituras ja ordenadas no buffer de capacidade 64. | Buffer mantem teto e libera a mais antiga; ordenacao isolada e C-RN085. |
| C-RN087 | Consultar privacidade do arquivo e manter transacao concorrente abaixo/acima de 5 s. | Banco e privado; lock espera ate timeout de 5 s e so falha ao excede-lo. |
| C-RN088 | Leitura crua anterior, no corte e posterior a 30 dias; variar chave de retencao. | Prazo segue configuracao/padrao; apaga apenas instante `< corte`. |
| C-RN089 | Amostra de inventario anterior, no corte e posterior a 180 dias; variar chave. | Prazo segue configuracao/padrao; apaga apenas instante `< corte`. |
| C-RN090 | Executar purga com dados vencidos nas tabelas alvo e dados presentes nas demais. | Purga remove somente leitura e inventario_amostra vencidos; sessoes, transicoes, segmentos, alertas e config permanecem. |
| C-RN091 | Recompor visita persistida ate S41 e abrir nova visita. | Novo ID e S42; nenhum ID local persistido e reutilizado. |
| C-RN092 | Solicitar manifesto por HTTPS, HTTP loopback e HTTP externo. | HTTPS e loopback permitido; HTTP externo recusado. |
| C-RN093 | Inspecionar pedido para endereco de producao. | Host/caminho fixos, sem consulta/token/identificador da casa. |
| C-RN094 | Inspecionar User-Agent e cabecalhos da conferencia. | User-Agent somente "CaraCore Eco"; sem modelo, versao, casa ou identificador. |
| C-RN095 | Corpo do manifesto exatamente 64 KiB e acima do teto. | Tamanho no limite e aceito; excesso recusado sem leitura integral. |
| C-RN096 | Verificar bytes originais assinados e alterar um byte sem atualizar assinatura. | Original valida; alteracao e recusada. |
| C-RN097 | Variar `key_id` com assinatura da chave embutida e tentar chave externa. | `key_id` nao seleciona chave; somente chave embutida verifica. |
| C-RN098 | Manifesto com appId/canal `eco`/`stable` e valores diferentes. | Somente produto e canal permitidos sao aceitos. |
| C-RN099 | `minVersionCode` menor, igual e maior que `versionCode`. | Menor/igual aceitos; maior recusado. |
| C-RN100 | HTTPS e caminho validos fixos; variar apenas host entre whitelist e externo. | Hosts permitidos passam; host externo e recusado. |
| C-RN101 | Esquema, host e caminho validos; variar query, fragmento e credencial. | Componentes proibidos levam a recusa; host e caminho pertencem a C-RN100/C-RN102. |
| C-RN102 | Host permitido e sem componentes opcionais; variar apenas caminho/nome de APK. | Somente `/eco/caracore-eco-<versao>.apk` canonico e aceito. |
| C-RN103 | SHA-256 correto de 64 hex minusculos versus tamanho, caixa ou caractere invalido. | Somente 64 hex minusculos sao aceitos. |
| C-RN104 | Pacote com tamanho/hash corretos, tamanho divergente e hash divergente. | Correspondencia exata aceita; divergencia descarta arquivo privado. |
| C-RN105 | Dado pacote validado, URI segura FileProvider versus `file://`, autoridade/caminho invalidos. | Somente URI segura do pacote validado e aceita; validacao do pacote e C-RN104. |
| C-RN106 | Conferencia automatica antes e no piso de 1 min desde chamada anterior. | Antes nao chama; no piso pode chamar; pedido manual e C-RN109. |
| C-RN107 | Sequencia sem novidade desde primeira tentativa ate o teto. | Atraso inicia em 15 min, dobra e limita em 24 h. |
| C-RN108 | Sequencia de falhas de transporte. | Backoff proprio cresce ate 1 h e evita chamadas repetidas. |
| C-RN109 | Pedido manual durante backoff antes e no piso de 1 min. | Ignora backoff automatico, mas respeita piso minimo. |
| C-RN110 | Recuar relogio do aparelho entre conferencias. | Relogio regressivo libera nova conferencia em vez de bloquear por dias. |

## 16. Monitoramento quantitativo

O comando `android\gradlew.bat unitTestCoverage` executa os testes unitarios
Android `debug` com JaCoCo e gera relatorios HTML e XML para as camadas de
dominio, dados, atualizacao e comum. A instrumentacao e exclusiva dos testes:
nao adiciona codigo de cobertura ao APK `release`, nem coleta dados de operacao
da loja. Os arquivos ficam em `android/build/`, coberto pelo `.gitignore`, e nao
sao enviados a nenhum servidor; so sao baixadas dependencias de build dos
repositorios Gradle declarados quando faltam no cache local.

Medicao em 03/12/2026, apos 380 testes unitarios: **80,47% das linhas**
(3.717/4.619) e **70,93% dos branches** (1.847/2.604) nas quatro camadas
incluidas. A corrida anterior, na mesma arvore e sem forcar reexecucao, deu
71,01% (1.849/2.604): o numerador de branch oscila mais ou menos 2 entre
execucoes e o de linha nao. A medicao de 01/12/2026, com 359 testes (80,02% e
70,73%), fica superada. A meta de linhas acima de 80% foi atingida por margem
pequena; a
porcentagem JaCoCo e cobertura estrutural de codigo, nao prova por si so que
cada RN tem teste. Para isso, usar a matriz de rastreabilidade acima e manter
as provas de integracao onde SQLite/Android real sao parte da regra. Os numeros
completos de cada execucao estao no XML local.
