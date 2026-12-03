# Status do projeto Eco para continuidade

Atualizado em 03/12/2026. Este documento resume o estado verificado para quem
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
externa. O banco separado tem a prova escrita para abrir no diretorio do
aplicativo (`getTargetContext()`), com checkpoint transacional, migracao ate a
versao 3 e remocao da linha de presenca quando a sessao encerra. Depois da
correcao do contexto, ainda nao houve reexecucao dessa prova em emulador
isolado; o que se mediu foi a falha anterior - 5 casos, 5 falhas, gravados no
diretorio do pacote de teste (ressalva `R1`, em `Verificacoes mais recentes`).
Faltam a precisao em campo e a morte real do processo, representada na
prova por reabrir banco e observador com alavancas novas. As secoes abaixo sao
historicas onde descrevem a jornada anterior.

## Estado atual

- Branch de trabalho: `master`. Acima de `origin/master` (em `403c069`, medido em
  03/12/2026) estao o lote `d4e9f7d` e um registro so de documentacao que veio depois
  dele, todos locais e nenhum enviado. A contagem de commits acima do remoto e intencional
  aqui: ela se le com `git status -sb` e nao se escreve neste documento, porque cada
  commit de docs envelhece a frase no instante em que nasce.
- O ultimo commit de codigo, medido em 03/12/2026, e `d4e9f7d` (hash completo
  `d4e9f7d5900cb3ba98d837a55726534574585720`): o lote do recinto generico, das fontes
  de deteccao e da prova instrumentada corrigida, com 53 arquivos, 620 linhas somadas
  e 296 removidas. O pai de `d4e9f7d` e `403c069` (== `origin/master`), o commit da
  vitrine que troca "salao de festa/mesa" por recinto. O codigo abaixo de `403c069` nao
  mudou: a arvore de `403c069` so difere de `52484ce` em `docs/index.html` (28 linhas
  somadas, 27 removidas). Sobre `d4e9f7d` esta o registro so de documentacao que ponta a
  `master` local; o hash desse registro se le com `git rev-parse HEAD`, porque este
  documento nao pode registrar o proprio hash.
- A base de cobertura e documentacao da jornada nova foi registrada no commit
  `52484ce` e o registro anterior de status e matriz de regras ficou em `364a872`, os
  dois abaixo do lote de codigo. A distancia de cada um ate a ponta se le com
  `git rev-list --count <hash>..HEAD` e nao se escreve aqui, pelo mesmo motivo da
  contagem acima do remoto.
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
- `EsquemaBanco.VERSAO` (`android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java:42`)
  deve permanecer `1`: e o numero do arquivo da jornada anterior,
  `caracore_eco.db`. A jornada nova nao mexe nele; usa `eco_cobertura.db`,
  aberto por `BancoSessoesCobertura` com versao 3 do `SQLiteOpenHelper`. Os dois
  arquivos coexistem no mesmo diretorio de banco do aplicativo, medido no
  aparelho: `caracore_eco.db` com `PRAGMA user_version` 1 e `eco_cobertura.db`
  com `PRAGMA user_version` 3. `docs/index.html` ficou fora do escopo e nao deve
  ser alterado para esta continuidade.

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

Medidas em 03/12/2026 na arvore congelada dos 53 arquivos do lote, versionada no commit
local `d4e9f7d` (ponta da `master` ate este registro so de documentacao). A correcao da
prova instrumentada ja esta nesse commit, e o placar abaixo e do codigo daquela arvore.
O que continua pendente e a reexecucao da parte instrumentada em emulador isolado ou
aparelho proprio, quando houver dispositivo disponivel: serial dedicado e explicito,
nunca `emulator-5556`.

- Runner JVM da bancada (`ferramentas\rodar-testes-unitarios.bat`):
  **`OK (380 tests)`** em 9,314 s, com `PORTAO VERDE`.
- Runner JVM do Gradle (`android\gradlew.bat unitTestCoverage`, reexecutado com
  `--rerun-tasks`): **380 testes** em 26 suites da variante `debug`, 0 falhas,
  0 erros, 0 pulados. A variante `release` executa 292 testes em 15 suites; o
  placar de cobertura e sempre o da variante `debug`.
- JaCoCo na mesma execucao: **80,47% de linhas** (3.717/4.619) e **70,93% de
  branches** (1.847/2.604). A corrida anterior, na mesma arvore e sem forcar
  reexecucao, deu **71,01%** (1.849/2.604). O numerador de branch oscila cerca de
  2 de uma execucao para outra e o de linha nao; o repo nao tem `Math.random` nem
  `new Random`, e as 8 leituras de relogio em `android/src/test` sao a
  explicacao plausivel, ainda nao provada. A linha de base de 01/12/2026
  (80,02% e 70,73%, com 359 testes) fica superada por esta medicao.
- `assembleDebugAndroidTest` e `gradlew lint`: passaram. Lint na variante
  `debug`: **0 erros, 87 avisos**; na `release`: **0 erros, 18 avisos**. Os dois
  APKs foram regerados nesta rodada (versao `1.0.2`, codigo `3`).
- A parte instrumentada desta rodada **nao tem execucao em dispositivo**. Ressalva
  `R1`, com a historia conferida no `git`: o veredito **`OK (7 tests)`** de
  `BancoSessoesCoberturaInstrumentadoTest` foi **registrado por engano no commit
  `d4e9f7d`** e **retirado no registro so de documentacao que veio depois dele**, sem
  suporte de nenhuma execucao anterior em emulador ou aparelho. As tres provas, medidas hoje: (1) os blobs de `docs/04` em
  `52484ce` e `403c069` tem **0** ocorrencias de `OK (7 tests)` e a frase inteira entra
  marcada como `+` no diff de `d4e9f7d`, entao nao foi herdada de ninguem; (2) a unica
  execucao de dispositivo dessa classe registrada em disco e a rodada de validacao de
  03/12/2026 na arvore `52484ce`, que deu **`Tests run: 5, Failures: 5`**
  (`%TEMP%\eco-valid-52484ce\v6-instru-cobertura.log` e os cinco `v6-cobertura-*.log`,
  cada um com o mesmo `Tests run: 5, Failures: 5`, enquanto a pasta temporaria nao for
  limpa)
  porque o arquivo nascia em `br.com.caracore.eco.test/databases`, nao no diretorio do
  aplicativo; (3) a classe tinha **5** casos em `52484ce` e passou a **7** em `d4e9f7d`,
  entao o `7` era contagem de metodo no arquivo, nunca veredito de execucao. Corrigido o
  contexto (`getTargetContext()`), a classe segue **AGUARDANDO DISPOSITIVO**: falta ver
  passar o checkpoint visivel depois de reabrir banco e observador, a migracao ate
  `user_version` 3, a remocao da linha de presenca quando a sessao encerra e a ausencia
  do identificador cru nos bytes do arquivo. Execucao so em emulador isolado proprio
  (AVD `eco-qa-33`, API 33; roteiro em [BUILD.md](../BUILD.md)) ou aparelho dedicado,
  com serial explicito, `OK (N tests)` lido na saida e nunca
  `emulator-5556`.
- Os vereditos `OK (14 tests)`, `OK (12 tests)` e `OK (4 tests)` das outras tres classes
  seguem **memoria de sessao**: nenhuma execucao gravada em disco registrou esses tres
  numeros. A varredura de 03/12/2026 achou, fora da arvore, duas execucoes de dispositivo
  de 30/11/2026 em pasta temporaria (valem enquanto ela nao for limpa), com outros recortes:
  `%TEMP%\cc-eco-validacao\instrumentado.txt` (17:22), `am instrument` com
  `EcoBancoInstrumentadoTest` (9 casos) e `OperacaoLocalInstrumentadoTest` (3 casos) na
  mesma passada, **`FAILURES!!!` com `Tests run: 12, Failures: 1`** - falha no caso
  `e2_o_aviso_apita_uma_vez_e_reabrir_o_app_nao_o_faz_apitar_de_novo`, com
  `fechar a visita encerra os tres avisos expected:<0> but was:<3>`; e
  `%TEMP%\eco-gradle-3011\build\outputs\androidTest-results\connected\debug\eco-qa-33(AVD) - 13\testlog\test-results.log`
  (15:43), so `EcoBancoInstrumentadoTest`, **`OK (9 tests)`**, no qual o log imprime a
  premissa `o motor SQLite 3.32.2 do aparelho nem compila RETURNING; rota exercitada so a
  partir do 3.35` no caso `returning_passa_pela_porta_de_leitura_quando_o_motor_o_conhece`.
  O caminho do log das 15:43 nomeia o aparelho: `eco-qa-33(AVD) - 13`, a emulacao isolada
  propria do [BUILD.md](../BUILD.md). O relatorio de 01/12/2026 20:36 continua o unico
  guardado dentro da arvore (`android/build/reports/androidTests/connected/debug`, de uma
  arvore anterior) e segue **vermelho** no conjunto - somario de 23 testes com 5 falhas, e
  `TelaOperacaoLocalInstrumentadoTest` com 7 testes e 5 falhas.
- **Nenhum dos tres artefatos menciona `BancoSessoesCoberturaInstrumentadoTest`** (0
  ocorrencias em cada arquivo, medido em 03/12/2026), entao a ressalva `R1` nao se move: a
  prova de cobertura em banco continua **AGUARDANDO DISPOSITIVO** ate execucao em emulador
  isolado proprio ou aparelho dedicado, com serial explicito e nunca `emulator-5556`.
  Nenhuma das quatro classes instrumentadas foi reexecutada na arvore desta rodada, entao o
  bloco instrumentado inteiro esta **AGUARDANDO DISPOSITIVO**, e o que continua valendo como
  prova e a bancada JVM (380 testes) e os quatro scripts de portao. As jornadas de tela usam
  Espresso e Accessibility Test Framework nos controles acionados e conferem contraste e
  estados da navegacao no tema claro. Isso nao prova usabilidade percebida por pessoas
  leigas, nem substitui aparelho fisico.
- A prova da cobertura nova agora usa o contexto do **aplicativo**
  (`getTargetContext()`), e nao o da instrumentacao: com o contexto de teste o
  arquivo nascia no diretorio do pacote de teste (o `applicationId` com sufixo
  `.test`) e nunca no caminho que a producao abre em `OperacaoLocal.java:141`.
  O cenario de fechamento e reabertura
  de processo confere, no mesmo diretorio de banco do app, o `PRAGMA
  user_version` 3 apos migrar de v2, o checkpoint visivel depois de reabrir banco
  e observador, a remocao da linha de presenca quando a sessao encerra e a
  ausencia do identificador cru nos bytes do arquivo. Essa e a assercao escrita no
  teste; quem ainda nao a viu passar em dispositivo e a ressalva `R1` do item anterior.
  Um teste nao
  mata o proprio
  processo: reabrir com alavancas novas e o equivalente executavel dessa morte, e
  a morte real continua por provar em aparelho.
- A verificacao de texto encontrou **0 U+FFFD** em `android/src`.

Comandos de regressao JVM e cobertura/lint estao documentados em
[BUILD.md](../BUILD.md). Execute tarefas Gradle em sequencia, sem sobrepor
processos Gradle, e confira antes se ja existe daemon/construcao em andamento e
quanta memoria livre sobra se for subir emulador. A classe de interface apaga
visitas e tags e so vale com estado limpo: rode `am force-stop` e `pm clear
br.com.caracore.eco` antes dela, senao o resultado reflete residuo de rodadas
anteriores. Use somente dispositivo dedicado e serial explicito, nunca um serial
de outro projeto. Confira `OK (N tests)` na saida instrumentada, pois
`adb shell am instrument` pode retornar codigo zero mesmo com falhas. O emulador
temporario usado nesta rodada foi encerrado; nenhum dispositivo ficou conectado.

## Recinto generico: o que virou nome e o que ficou no dado (03/12/2026)

O pedido foi ler o Eco como medidor de tempo de residencia e presenca na **area de
cobertura do recinto**, sem assumir salao de festa nem mesa. A onda mudou discurso,
identificador e texto de tela; onde o nome era dado gravado, ficou como estava e isto
foi decidido, nao esquecido.

Renomeado (prova: nenhum teste nem instrumento pinava o nome velho, salvo os dois
arquivos ajustados junto):

- `ZonaConfig.padraoSalao` → `ZonaConfig.padraoRecinto(codigo, rotulo)`
  (`dominio/ZonaConfig.java:96`), com os mesmos valores de limiar e janela.
- `OperacaoLocal.ZONA_SALAO` → `OperacaoLocal.ZONA_RECINTO` (:97). O **valor**
  continua `"SALAO"`: e chave das visitas ja gravadas.
- rotulo da zona semeada: `"Salao"` → `"Recinto"` (`dados/EsquemaBanco.java:372` e
  `aparelho/OperacaoLocal.java:182`). So a instalacao nova ve "Recinto": a semente roda
  no `EcoBanco.onCreate` (:112-121) e a criacao de zona em `OperacaoLocal.abrir` esta
  atras de `banco.contar("zona") == 0` (:180). Instalacao antiga mantem o rotulo velho
  ate a pessoa editar na tela de configuracao, e renomear la nao mexe em visita nenhuma.
- `Sessao.codigoMesa()` → `codigoObjeto()`; a coluna do banco sempre foi
  `codigo_objeto`, quem dizia mesa era so o Java.
- `marcarSaidaPorMesa` → `marcarSaidaPorUnidade`, `mesaDaTag` → `unidadeDaTag`,
  comparador `porMaisTempoSentada` → `porMaisTempoNaArea` e a local `sentadas` →
  `naArea` (`dominio/PainelDeGestao.java`).
- texto visivel: `FLUXO` "Pessoa  ->  Unidade ocupada  ->  Tempo contado" (:99), secao "Quem
  esta na area" (:104), vazio "ninguem na area escolhida" (:107) e campo "Apelido da
  unidade (opcional)" (:110), todos em `aparelho/TelaOperacaoLocal.java`; a recusa "escolha
  a zona do recinto antes de marcar entrada" em `aparelho/OperacaoLocal.java:394`; e o
  rotulo de alerta que saida como "Salao <codigo>" agora e "Area <codigo>"
  (`dominio/AvaliadorAlerta.java:186`).
- `dominio/LinhaDeCobertura.java:203` pedia autoridade para "virar presenca de mesa" e
  passou a pedir para "virar presenca de unidade"; a assercao que pinava o literal velho
  em `android/src/test/.../LinhaDeCoberturaTest.java:349` mudou junto.

Intencionalmente nao tocado:

- `CHECK (unidade IN ('MESA','COMANDA','CARTAO','OBJETO'))` (`dados/EsquemaBanco.java:74`)
  e os rotulos do enum `UnidadeSessao` (`dominio/UnidadeSessao.java:10-19`): mesa,
  comanda, cartao e objeto seguem sendo os tipos de unidade que a loja escolhe. Corta-los
  e mudar contrato de dado, nao mudar o discurso.
- codigos gravados: `"SALAO"` (semente de zona) e `AVISO_MESA` / `CRITICO_MESA` /
  `EXTREMO_MESA` / `SALAO_CHEIO` (`dominio/RegraAlerta.java:56-62`). As instalacoes de
  1.0.0 e 1.0.1 ja tem essas linhas escritas, entao trocar codigo e migracao.
- citacoes: a fala datada do dono em `dominio/RaioDeAcao.java:15` ("mesa compartilhada a
  ~8 m em meio a multidao", 28/11/2026) e o que a vitrine escreve, citado em
  `docs/02-tecnico.md:1176`. Reescrever citacao e falsificar a fonte.
- fixtures de cartilha que criam zona propria com rotulo "Salao" (por exemplo
  `android/src/test/java/br/com/caracore/eco/dominio/PainelDeGestaoTest.java:25`): e dado
  de teste, nao texto de produto.
- `docs/index.html`, que nao contem nenhuma ocorrencia de "mesa" nem de "salao" (medido
  com grep case-insensitive nesta data).

Medido na arvore versionada em `d4e9f7d` (03/12/2026): runner de bancada `OK (380 tests)`,
Gradle `testDebugUnitTest` com 380 testes em 26 suites (0 falhas, 0 erros, 0 pulados),
lint `0 erros / 87 avisos` na `debug` e `0 erros / 18 avisos` na `release`, e os quatro
scripts de bancada verdes (esquema com 26 provas, camada de dados, canal com 6 pacotes e
29 recusas nomeadas, replay). As linhas novas de `.java` tem zero caractere fora do ASCII
e `git diff --check` saiu limpo; `0` ocorrencias de U+FFFD nos 53 arquivos com conteudo
alterado.

Relatorio das ultimas 24 horas, semana e mes, sessao aberta com checkpoint, "Zerar
contagem" com marco restauravel e o par hash/privacidade nao foram tocados por esta onda.
O que a onda documentou sobre as fontes de deteccao (Bluetooth com descoberta classica para
aparelhos antigos, `FonteClientesWifi` injetada e ausente por padrao, `EstadoWifiLocal`
sozinho) esta em `docs/00-alinhamento-produto-e-arquitetura.md`, secao 6.2.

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
5. Considerar a margem da meta: 80,47% de linhas sao 0,47 ponto percentual acima
   de 80% (e 0,45 ponto acima dos 80,02% medidos em 01/12/2026); continuar
   melhorando cobertura sem sacrificar o foco nas regras. A margem e estreita o
   bastante para uma unica onda mal coberta derrubar o portao.
6. Executar testes moderados com pessoas leigas e ampliar a avaliacao de
   acessibilidade a outros controles, dispositivos, leitores de tela e tamanhos
   de fonte. O [roteiro de cenarios assistido por IA](05-avaliacao-cenarios-usabilidade.md)
   organiza a coleta de evidencias, mas nao comprova usabilidade. Os testes da
   tela apagam visitas e tags: usar dispositivo isolado.
7. Validar integracao Wi-Fi com uma fonte de roteador autorizada antes de
   afirmar que ha coleta real. Avaliar as telas de configuracao separadamente
   quando forem incluidas no escopo.

## Restrições de continuidade

- Preservar o esquema v1 do `caracore_eco.db` (`EsquemaBanco.VERSAO = 1`) e nao
  migrar o arquivo da jornada anterior por engano; a jornada nova vive sozinha em
  `eco_cobertura.db`, versao 3 do `SQLiteOpenHelper`.
- Prova instrumentada de banco usa `getInstrumentation().getTargetContext()`.
  Com `getContext()` o arquivo vai para o pacote de teste e o teste deixa de
  exercer o caminho real do aplicativo.
- Instrumentos de tela apagam dados: `am force-stop` e `pm clear` no aplicativo
  antes de `TelaOperacaoLocalInstrumentadoTest`, em serial dedicado.
- Nao editar `docs/index.html`.
- Nao acessar `E:\\CC_KEYS` nem interagir com `emulator-5556`.
- Nao substituir provas com SQLite Android real por mocks JVM.
- Nao publicar pacote, criar release, commitar ou enviar alteracoes sem pedido
  explicito para a respectiva acao.
