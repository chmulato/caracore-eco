# Status do projeto Eco para continuidade

Atualizado em 02/12/2026. Este documento resume o estado verificado para quem
retomar o trabalho; a especificacao das regras continua em
[03-inventario-regras-negocio.md](03-inventario-regras-negocio.md).
O [plano de fechamento](06-plano-fechamento.md) organiza as pendencias,
dependencias e criterios de conclusao para as proximas etapas.

## Mudanca de objetivo: implementacao local em andamento

Em 02/12/2026 o usuario definiu o objetivo como tempo medio de residencia de
aparelhos na cobertura, sem cadastro, por dia, semana e mes. Prefere Wi-Fi
ambiental; quando indisponivel, a mudanca para Bluetooth sera manual. O usuario
decidiu retirar a operacao por etiquetas da jornada principal. O contrato de
transicao e as limitacoes estao no
inicio do [inventario](03-inventario-regras-negocio.md).

**A jornada principal local usa sessoes Bluetooth por 90 segundos de silencio**:
saida no ultimo sinal, estatisticas por 24 horas, semana e mes. A API Wi-Fi
comum lista pontos de acesso, nao aparelhos proximos; a tela explicita a
indisponibilidade ambiental e oferece selecao manual de Bluetooth. Checkpoints
transacionais persistem sessoes abertas com hash temporario do identificador,
removido ao fechar; a recuperacao respeita timeout e ultimo sinal salvo.
Os relatorios recortam sessoes abertas e longas pelo periodo e marco ativo.
Zerar empilha um marco restauravel sem apagar sessoes, mas nao cria copia
externa. Banco e jornada ainda precisam de prova em aparelho isolado e a
precisao nao foi validada em campo.
O banco separado e a jornada ainda precisam de prova em aparelho isolado;
a precisao nao foi validada em campo. As secoes abaixo sao
historicas onde descrevem a jornada anterior.

## Estado atual

- Branch de trabalho: `master`, acompanhando `origin/master`.
- A base de cobertura e documentacao foi registrada no commit `364a872`.
- Proxima versao em desenvolvimento: `1.0.2`, com `versionCode 3`; isso nao
  significa que um pacote de release tenha sido publicado.
- A interface usa tema claro discreto inspirado no mascote: azul-petroleo,
  verde e fundo claro. A area atual tambem e identificada por texto, sem depender
  apenas da cor. Essa paleta de identidade nao implementa os estados semanticos
  de fluxo ou saude do radio planejados em `docs/00`.
- O inventario descreve 110 regras de negocio e agora define exatamente um
  cenario canonico por regra, `C-RN001` a `C-RN110`. Os cenarios sao contrato de
  teste, nao afirmacao de que todos os 110 ja estejam automatizados.
- A rastreabilidade da secao 14 ainda agrupa regras por classes de teste; falta
  apontar cada cenario canonico para o metodo de teste especifico e classificar
  a evidência como unitária, instrumentada ou manual.
- `EsquemaBanco.VERSAO` deve permanecer `1`. `docs/index.html` ficou fora do
  escopo e nao deve ser alterado para esta continuidade.

## Interface e relatorios

- Inicio e estatisticas sao areas de uma mesma Activity, com navegacao fixa.
  O botao Voltar do Android retorna das estatisticas ao inicio. As telas de
  configuracao ficaram fora do escopo desta etapa; nao se deve declarar todas
  as interfaces completas.
- O diario apresenta as ultimas 24 horas; semana e mes mostram o periodo atual
  transcorrido. A distribuicao das **contagens por faixa**, nao dos tempos
  individuais, apresenta minimo, Q1, mediana, Q3, maximo e media; quartis usam
  interpolacao R-7. Inclui apenas faixas completas com pelo menos uma amostra:
  no diario, horas completas da janela movel; na semana e no mes, dias civis
  completos. Uma amostra nao comprova coleta continua. Sem faixas elegiveis,
  a distribuicao e indisponivel.
- Bluetooth usa passagens por faixa; Wi-Fi usa pico de clientes por faixa.
  A fonte Wi-Fi usada nos testes e injetada e nao comprova integracao real com
  roteador. A leitura de radio e a contagem Wi-Fi agregada nao filtram zonas,
  mesmo quando uma zona esta selecionada.
- A contagem ou a ausencia de dados e destacada; evolucao detalhada e
  explicacoes sao expansiveis. O grafico de distribuicao possui resumo textual.
  O tema claro foi inspecionado visualmente no inicio e nas estatisticas vazias,
  sem que isso constitua validacao de usabilidade.

## Verificacoes mais recentes

- Runner JVM: **364 testes aprovados**.
- Linha de base anterior do Gradle JaCoCo, com 359 testes: **80,02% de linhas**
  (3.560/4.449) e **70,73% de branches** (1.771/2.504). A cobertura nao foi
  remedida depois das mudancas de interface e distribuicao.
- `assembleDebug`, `assembleDebugAndroidTest` e `gradlew lint`: passaram.
  O APK de depuracao foi inspecionado com versao `1.0.2`, codigo `3`.
- Testes instrumentados de `EcoBanco` e `OperacaoLocal` foram executados
  anteriormente em Android/SQLite real. A classe de interface
  `TelaOperacaoLocalInstrumentadoTest` passou com 13 testes em um emulador
  isolado API 33, incluindo jornadas Espresso com ATF nos controles acionados
  e verificacao de contraste e estados da navegacao no tema claro. Isso nao
  prova a suíte instrumentada completa nem a usabilidade percebida por pessoas
  leigas.
- A verificacao de texto encontrou **0 U+FFFD** em `android/src`.

Comandos de regressao JVM e cobertura/lint estao documentados em
[BUILD.md](../BUILD.md). Execute tarefas Gradle em sequencia, sem sobrepor
processos Gradle. A classe de interface apaga visitas e tags: use somente
dispositivo dedicado e serial explicito. Confira `OK (13 tests)` no resultado
instrumentado, pois `adb shell am instrument` pode retornar codigo zero mesmo
com falhas. O emulador temporario usado nesta rodada foi encerrado e removido.

## Pendencias para a proxima IA

1. Transformar a matriz da secao 14 em rastreabilidade por ID `C-RN`, indicando
   o nome exato do metodo e se a prova e unitária, instrumentada ou manual.
2. Separar cenarios implementados, parcialmente cobertos e sem prova; cobertura
   JaCoCo global nao equivale a cobertura de regras.
3. RN-001: o teste prova que nome de pessoa nao e obrigatorio; `rotulo` continua
   texto livre. Nao inventar detector de nomes nem política de privacidade sem
   criterio de produto.
4. RN-007: tornar repetivel a prova da operacao sem internet. O historico tem
   execucao instrumentada em modo aviao, mas ainda falta uma garantia automatica
   para execucoes futuras. Diferenciar operacao local de atualizacao opcional.
5. Considerar a margem da meta: 80,02% de linhas e apenas 0,02 ponto percentual
   acima de 80%; continuar melhorando cobertura sem sacrificar o foco nas regras.
6. Executar testes moderados com pessoas leigas e ampliar a avaliacao de
   acessibilidade a outros controles, dispositivos, leitores de tela e tamanhos
   de fonte. O [roteiro de cenarios assistido por IA](05-avaliacao-cenarios-usabilidade.md)
   organiza a coleta de evidencias, mas nao comprova usabilidade. Os testes da
   tela apagam visitas e tags: usar dispositivo isolado.
7. Validar integracao Wi-Fi com uma fonte de roteador autorizada antes de
   afirmar que ha coleta real. Avaliar as telas de configuracao separadamente
   quando forem incluidas no escopo.

## Restrições de continuidade

- Preservar o esquema SQLite v1.
- Nao editar `docs/index.html`.
- Nao acessar `E:\\CC_KEYS` nem interagir com `emulator-5556`.
- Nao substituir provas com SQLite Android real por mocks JVM.
- Nao publicar pacote, criar release, commitar ou enviar alteracoes sem pedido
  explicito para a respectiva acao.
