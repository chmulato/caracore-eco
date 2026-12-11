# Status do projeto Eco para continuidade

Atualizado em 08/12/2026. Este documento resume o estado verificado para quem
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
versao 3 e remocao da linha de presenca quando a sessao encerra. Essa prova foi
executada e passou em 05/12/2026 no emulador isolado `eco-qa-33` (API 33):
`OK (7 tests)`, com `caracore_eco.db` na versao 1 e `eco_cobertura.db` na versao
3 no mesmo diretorio do aplicativo. A ressalva `R1`, que registrava a ausencia
dessa execucao, esta fechada; o que ela descrevia era a falha anterior - 5 casos,
5 falhas, gravados no diretorio do pacote de teste.
Faltam a precisao em campo e a morte real do processo, representada na
prova por reabrir banco e observador com alavancas novas. As secoes abaixo sao
historicas onde descrevem a jornada anterior.

## Estado atual

- Branch de trabalho: `master`. Medido em 06/12/2026, `master` e `origin/master` apontavam
  para o mesmo commit `13ed9e1` (0 a frente, 0 atras), entao o lote de codigo `84675e1` e a
  diretriz do Eco Validator acima dele ja estavam no remoto naquela hora. O registro que
  segue entra por cima, so de documentacao (`docs/04`): a distancia se confere com
  `git status -sb` e `git rev-list --left-right --count origin/master...HEAD`, e nao se escreve
  aqui, porque cada commit de docs envelhece a frase no instante em que nasce.
- O ultimo commit de codigo e `84675e1` (hash completo
  `84675e1779071524b9065d4a55b9bda90922fd0f`, medido em 06/12/2026 com
  `git log -n 1 --format=%H -- ':!**/*.md'`): o lote dos achados D2 a D6 do laudo do Eco
  Validator de 06/12/2026, com 19 arquivos, 643 linhas somadas e 45 removidas. O pai e
  `1d031fe`, a ponta que aquele laudo mediu. Por cima do lote so ha documentacao e
  instrucao: `13ed9e1` (a diretriz permanente do Eco Validator, em
  `.github/instructions/`) e este registro. O placar medido dessa arvore esta na secao
  "Verificacoes mais recentes". O hash da ponta se le com `git rev-parse HEAD`,
  porque este documento nao pode registrar o proprio hash. O registro anterior desta
  linhagem fica como historico: `d4e9f7d` (53 arquivos, 620 somadas, 296 removidas) tinha
  pai `403c069`, cuja arvore so diferia de `52484ce` em `docs/index.html` (28 somadas,
  27 removidas).
- A base de cobertura e documentacao da jornada nova foi registrada no commit
  `52484ce` e o registro anterior de status e matriz de regras ficou em `364a872`, os
  dois abaixo do lote de codigo. A distancia de cada um ate a ponta se le com
  `git rev-list --count <hash>..HEAD` e nao se escreve aqui, pelo mesmo motivo da
  contagem acima do remoto.
- Proxima versao em desenvolvimento: `1.0.2`, com `versionCode 3`; isso nao
  significa que um pacote de release tenha sido publicado (vencido em 08/12/2026: a linha
  de desenvolvimento e `1.0.3`/codigo 4 no modulo Ionic; ver a secao "Lote 1.0.3
  (08/12/2026)" abaixo).
- **Empacotamento local da `1.0.2` executado em 05/12/2026, 08:56-09:00 local**, na ponta `f5b7d6a`
  (codigo `d4e9f7d`, intacto: `git diff --name-only d4e9f7d HEAD` devolve sete caminhos de Markdown
  -- `BUILD.md` e seis arquivos de `docs/` -- e nenhum de codigo).
  `assembleRelease` **sem** a flag de assinatura gerou
  `android/build/outputs/apk/release/caracore-eco-release-unsigned.apk` de **268.982 bytes**, sha256
  `12ff9e8bce9e9a69cac27078f9d044ad3af5c8b6bfecb95b021082b68e7dcaaf`. Provas no proprio artefato:
  `aapt2 dump badging` devolve `versionCode='3'`, `versionName='1.0.2'`, `minSdkVersion:'24'` e
  `targetSdkVersion:'35'`; `unzip -t` integra; `zipalign -c -v 4` da `Verification successful` (saida
  0); `apksigner verify` da `DOES NOT VERIFY` com `ERROR: Missing META-INF/MANIFEST.MF` (saida **1**),
  ou seja **o pacote esta pronto para assinar, mas aguarda a assinatura soberana executada pelo
  operador** (vencido em 05/12 09:24 pela assinatura local com a chave certa -- entrada seguinte).
  `android/keystore.properties` (gitignored, `.gitignore:24`) foi apenas identificado por
  nome e tamanho na propria arvore: nenhum conteudo foi impresso ou copiado. Duas frases desta entrada
  envelheceram na propria passada: as 09:15 o arquivo foi lido por sondas de contagem (entrada sobre a
  parada antes do build) e as 09:24 o Gradle abriu a keystore apontada para assinar, por autorizacao
  pontual do dono (entrada da assinatura). Nenhum valor de senha foi impresso em nenhum dos dois
  momentos.
  Reexecutado com `--rerun-tasks` na mesma arvore, **deu o mesmo hash** (o `mtime` do arquivo mudou, o
  conteudo nao). O manifesto local saiu do instrumento da casa (`ferramentas/gera-checksums.ps1`) para
  a mesma pasta de saida do Gradle, que nao e versionada: `SHA256SUMS.txt` com a linha do pacote e
  `sha256sum -c` **OK**. Nada foi copiado para `dist/`, nenhuma etiqueta ou release foi criada, nada
  foi enviado ao remoto; o `caracore-eco-1.0.2.apk` da loja continua inexistente ate o pedido do dono
  (superficie do Release Builder). Logs em `ferramentas/out/empacota-102-05-12/`.
- **Assinatura automatica da `1.0.2` parada antes do build (05/12/2026, ponta `85164db`).** A ordem
  pedia o mecanismo local do Gradle (`-PecoAssinarRelease=true`) **sem** consultar `E:`. Medido na
  configuracao, sem imprimir nenhum valor: `android/keystore.properties` traz os quatro campos que o
  `android/build.gradle:31-44` exige (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`, todos
  nao vazios) e o `storeFile` comeca com a letra `E` (caminho absoluto, 52 caracteres). Executar o
  build abriria exatamente esse arquivo, entao **nenhum comando do Gradle foi rodado nesta passada**.
  As saidas alternativas dentro da arvore foram conferidas e nao existem: `find` por `*.jks` e
  `*.keystore` devolve **0** arquivos, a pasta `secrets/` (barrada em `.gitignore:16`) nao existe, e
  nao ha override de `storeFile` por propriedade do Gradle -- o bloco de assinatura so le o arquivo.
  Gerar uma chave nova nao e opcao legitima: assinaria com outra identidade e quebraria a
  atualizacao de quem ja tem o aplicativo instalado.
- **A impressao que o pacote assinado tem de reproduzir** (dado publico, lido nos pacotes ja
  publicados, nada alterado): `apksigner verify --print-certs` do `dist/caracore-eco-1.0.1.apk`
  (226.192 B, sha256 `9aded61768708183dc1b8c087036e0a7370617fccebd00da8b183248e930ddfa`) e do
  `dist/caracore-eco-1.0.0.apk` (225.956 B, sha256
  `a81589fe94c51f16f8c681bd84fb09cf0943d30a731ae3af65f402471183e650`) devolvem a **mesma** impressao
  SHA-256 de certificado
  `5d9d9d24a96dfeaeca3a9308b1dd3374518f5abe634cd4a61b1c727df411f51c`, ja gravada em
  `dist/CERT-FINGERPRINT.txt` e em `dist/CERT-FINGERPRINT-1.0.1.txt`. Chave que produza outra
  impressao e a chave errada. O pacote desta arvore continua o mesmo nao assinado da entrada
  anterior, re-hashed nesta passada: 268.982 B com
  `12ff9e8bce9e9a69cac27078f9d044ad3af5c8b6bfecb95b021082b68e7dcaaf`.
- **Duas rotas para fechar a assinatura, cada uma em pedido proprio do dono**: autorizar uma passada
  que leia a unidade onde a chave esta apontada hoje, ou colocar a copia da chave soberana em caminho
  ignorado dentro da arvore (`secrets/` ou junto de `android/`, ambos barrados no `.gitignore`) e
  ajustar so o campo `storeFile` desse arquivo local -- sem commit, sem segredo na arvore versionada.
  A receita com os comandos de prova esta em `BUILD.md`, secao 10.16.
- **Assinatura da `1.0.2` executada em 05/12/2026, 09:24-09:28 local, na ponta `ad53e30`, pela rota
  (a) acima: o dono autorizou pontualmente a leitura do keystore apontado pelo `storeFile`.** O comando
  foi `android\gradlew.bat -p android --no-daemon -PecoAssinarRelease=true assembleRelease`, com
  `BUILD SUCCESSFUL in 20s` (8 tarefas executadas, 35 atuais). O artefato passou a
  `android/build/outputs/apk/release/caracore-eco-release.apk` (sem o sufixo `-unsigned`, como previsto
  na secao 10.16): **273.078 bytes**, sha256
  `f87381783b703f36a09f76bfb58c75d4efa1569aad0f8f7214f09e33786b7873`. Provas no pacote:
  `apksigner verify --verbose --print-certs` da `Verifies` com v1 `false`, **v2 `true`**, 1 signer e
  impressao SHA-256 de certificado
  `5d9d9d24a96dfeaeca3a9308b1dd3374518f5abe634cd4a61b1c727df411f51c` -- a mesma dos pacotes 1.0.0 e
  1.0.1 ja publicados, logo e a chave certa e o aplicativo instalado atualiza por cima; `zipalign -c -v
  4` da `Verification successful` (saida 0); `aapt2 dump badging` da `br.com.caracore.eco`,
  `versionCode='3'`, `versionName='1.0.2'`, `minSdkVersion:'24'`, `targetSdkVersion:'35'`; `unzip -t`
  integra. O `keyAlias` e o proprio nome do projeto (`caracore-eco`, ja publicado no
  `keystore.properties.example`), entao ele aparece no log sem revelar segredo: a varredura do log com
  os valores lidos do arquivo, feita por script que so devolve contagens, da **0** ocorrencias de
  `storePassword` e **0** de `keyPassword`.
- **O pacote assinado nao e byte-reproduzivel, e isso esta medido.** Reexecutado com `--rerun-tasks` na
  mesma arvore (43 tarefas, `BUILD SUCCESSFUL in 40s`), o `.apk` tem o **mesmo tamanho** (273.078 B) e
  **outro hash** (`740032351e760d5687f9fe7014f21831eb7959872964fa154375cf6d47bf2fb0` na primeira
  corrida, `f8738178...b7873` na segunda). A diferenca e de **179 bytes**, todos entre os offsets 269555
  e 269734, dentro do bloco de assinatura (magic `APK Sig Block 42`, bloco de 4.088 B entre 267880 e
  271968); os dados zip antes do bloco e o diretorio central (offset 271976) sao **identicos**, e as
  entradas ja vinham com timestamp fixo 1981-01-01 01:01. Ou seja: o conteudo empacotado e
  reproduzivel, o que muda de corrida para corrida e o **valor da assinatura**. Consequencia pratica
  para quem confere loja e canais: o manifesto pinna o hash da corrida que se envia, e comparar dois
  pacotes assinados se faz pelo conteudo ou pela impressao do certificado, nao pelo sha256. O build nao
  assinado da secao anterior reproduzia o mesmo hash, o que fecha o diagnostico na assinatura.
- **Manifesto e guarda de evidencia**: `ferramentas/gera-checksums.ps1 -Pasta
  android/build/outputs/apk/release` gravou o `SHA256SUMS.txt` na pasta de saida do build (1 linha,
  `sha256sum -c` **OK**), que nao e versionada. **Armadilha achada no caminho**: a mesma ferramenta
  **sem** `-Pasta` soma `dist/` e regrava o `dist/SHA256SUMS.txt` versionado, que e superficie do
  Release Builder; nesta passada o arquivo voltou **byte-identico** (`git status` vazio e `git diff
  HEAD -- dist/` vazio, 178 B, so o `mtime` mudou), mas o efeito colateral existe e a receita passa a
  nomear o parametro. Copias das duas corridas e das provas ficaram em
  `ferramentas/out/assina-102-05-12/` porque `--rerun-tasks` limpa a pasta de saida.
- **O que esta passada nao fez**: nada em `dist/` (o `caracore-eco-1.0.2.apk` da loja continua
  inexistente), nenhuma etiqueta, nenhuma release, nenhum `git push`, nenhum canal. Nenhum `adb`/`qemu`
  foi usado e nenhum `emulator-5556` foi enderecado; os tres `java` vivos sao de antes (inicios 20:31,
  20:33 e 07:43, nenhum na janela 09:24-09:28).
- **Estrutura de governanca de versao aplicada a `1.0.2` em 05/12/2026, 10:26-10:33 local**, sem
  build novo: o artefato da entrada anterior foi re-lido. Cadeia medida nos tres pacotes --
  `versionCode` 1 (`dist/caracore-eco-1.0.0.apk`, 225.956 B, `a81589fe...1183e650`), 2
  (`dist/caracore-eco-1.0.1.apk`, 226.192 B, `9aded617...e930ddfa`) e 3 (a 1.0.2 assinada, 273.078 B,
  `f8738178...786b7873`). Os tres dao `Verifies` com v2 `true` e a mesma impressao de certificado
  `5d9d9d24...f411f51c`, o mesmo `applicationId` `br.com.caracore.eco` e o mesmo
  `minSdk 24`/`targetSdk 35`: upgrade sem desinstalar sobre 1.0.0 e 1.0.1. `zipalign -c -v 4` = 0 e
  `unzip -t` = OK nos tres. O codigo por tras do pacote e a arvore de `d4e9f7d`
  (`git diff --name-only d4e9f7d HEAD -- android ionic ferramentas dist docs/index.html` = 0 arquivos,
  com `android/` identico entre `ad53e30` e a ponta) e `EsquemaBanco.VERSAO` segue 1: nenhum
  `versionCode` novo implicou migracao. A etiqueta publicada mais alta e `v1.0.1`, de `versionCode 2`,
  entao a 1.0.2 nao promove codigo igual ou inferior. Dois achados de coerencia, registrados e nao
  corrigidos: (a) `ionic/android/app/build.gradle:25-26` declara o mesmo par
  `versionCode 3`/`versionName "1.0.2"` e e um segundo ponto de bump que o `BUILD.md` nao citava ate a
  secao 10.18; (b) o build local escreve `caracore-eco-release.apk`, enquanto `FichaDaLoja.java:36`
  exige `caracore-eco-<versionName>.apk` e recusa nome fora da ancora (`:106-109`) -- o pacote so vale
  para distribuicao depois de copiado como `dist/caracore-eco-1.0.2.apk`, copia byte a byte que nao
  muda o hash. A regua completa esta no `BUILD.md`, secao 10.18. Nada foi empurrado ao remoto, nenhuma
  etiqueta ou release criada, nenhum `E:`/`CC_KEYS` consultado e nenhum `emulator-5556` enderecado.
- **Mapa e desenho da checagem de versao nova com APK no GitHub em 05/12/2026, 10:40-11:05
  local**, sem alterar codigo: diagnostico medido e passo a passo estao na secao 15 de
  `docs/01-canal-de-atualizacao-gateway.md`. O estado atual e mais pronto do que parecia: a
  maquina de aviso existe inteira em `android/src/main/java/br/com/caracore/eco/atualizacao/` (15
  arquivos, 2.955 linhas, 78 casos de teste -- re-medido na onda seguinte: 16 arquivos, 3.104
  linhas e 91 casos, porque a Ficha 1 foi escrita), com cliente de teto de corpo, estados
  `SEM_REDE` e `CANAL_NAO_PUBLICADO`, cadencia no `PlanejadorDeCanal` e ancora de nome no
  `FichaDaLoja`. O buraco medido e outro: **nada hoje le o `versionCode`/`versionName` instalado**
  -- `getPackageInfo` aparece 0 vezes no codigo de produto e 0 nos testes, e os 13 usos de
  `PackageManager` sao so de permissao. Somado a isso o canal esta fechado por constructo:
  `ChaveDoCanal.CHAVE_PUBLICA_BASE64` era string vazia naquela hora -- colada no mesmo dia, campo hoje na linha 46; as etiquetas publicadas seguem sem ela. O desenho proposto troca a fonte, nao a
  maquina: `latest.json` como ativo anexado a release lido de
  `github.com/chmulato/caracore-eco/releases/latest/download/latest.json` (nunca raspagem de HTML,
  e nunca `api.github.com` do celular pelo limite medido de 60 pedidos por hora por IP), leitura
  local com `getPackageInfo` e o desvio de `longVersionCode` por `SDK_INT` porque
  `useAndroidX=false` deixa `PackageInfoCompat` fora, comparacao estrita `eMaisNovaQue` com saida
  `JA_ATUALIZADO` quando o remoto nao sobe e `NOVIDADE_ACIMA_DO_MINIMO` quando passa a barra,
  Ed25519 como unica raiz de confianca com o `digest` do GitHub como segunda opiniao de
  publicacao, e a mesma assinatura soberana `5d9d9d24...f411f51c` como condicao de upgrade sem
  desinstalar. O contrato offline esta preservado: sem rede, falha silenciosa e nao bloqueante,
  com o uso local do Eco intacto. Duas decisoes novas vao para o dono, D-6 (estender a ancora de
  nome ao caminho de download do GitHub -- os ativos ja publicados bateram na medida) e D-7
  (agendar dentro do processo ou com `androidx.work`), ao lado das D-2/D-3 vivas. Nada foi
  empurrado ao remoto, nenhuma etiqueta ou release criada, nenhum codigo ou esquema alterado
  (`EsquemaBanco.VERSAO` segue 1), nenhum `E:`/`CC_KEYS` consultado e nenhum `emulator-5556`
  enderecado.
- **Ficha 1 do desenho ligada em 05/12/2026, 11:38-11:43 local, com o portao medido**: tres
  arquivos novos e nada mais. `atualizacao/VersaoDoApp.java` (149 linhas, zero import do Android)
  guarda a decisao: `NADA` como resultado seguro, o par bruto `(versionCode, longVersionCode,
  versionName)` e a regra de qual numero vale. `aparelho/FonteDeVersaoDoAparelho.java` (89 linhas)
  e a ponte, e ali moram as unicas chamadas de `getPackageInfo` do app, com os dois desvios
  pedidos: `SDK_INT >= TIRAMISU` usa `PackageInfoFlags.of(0L)` e abaixo disso o `int` de sempre, e
  `SDK_INT >= P` le `getLongVersionCode()` porque abaixo do 28 o campo nao existe. A separacao nao
  foi escolha de estilo: o portao `ferramentas/rodar-testes-unitarios.bat` compila `dominio`,
  `dados`, `atualizacao` e `comum` com `javac --release 8` sem `android.jar` no caminho, e antes
  da onda esses quatro pacotes importavam zero classes do Android -- so `aparelho` importa.
  `test/.../VersaoDoAppTest.java` traz 13 casos que provam, sem SDK, que fonte que lanca excecao,
  fonte que devolve nulo, fonte ausente e falha de execucao viram todos `NADA` sem subir para a
  tela, que o codigo longo ganha quando veio, que nome nulo nao invalida leitura boa e que zero ou
  negativo nao sao versao. Placar: **380 testes** na arvore limpa de `306012f` (base, 7,5 s) e
  **393 testes, OK, 7,7 s** depois -- delta 13, exatamente os casos novos, nenhum perdido. A ponte
  foi compilada em separado contra o `android.jar` do API 35 (sonda fora do repositorio): exit 0,
  quatro `.class`, e um unico aviso de depreciacao na linha do campo de 32 bits do braco antigo.
  Nada de rede foi agendado: a Ficha 2 (quem chama) nao existe ainda, `EsquemaBanco.VERSAO` segue
  1, nenhuma permissao nova no manifesto, nenhum build Gradle e nenhum `lint` rodado (H2 continua
  aberta). Nada foi empurrado ao remoto, nenhuma etiqueta ou release criada, nenhum `E:`/`CC_KEYS`
  consultado e nenhum `emulator-5556` enderecado.
- **Auditoria e re-execucao da Ficha 1 (05/12/2026, medido no HEAD `f04dfa9`)**: nada foi reescrito,
  porque os quatro requisitos ja estavam no HEAD -- o que se fez aqui foi medir de novo e dizer onde a
  ordem pedia uma forma diferente do que existe. `ferramentas/rodar-testes-unitarios.bat` voltou
  **`OK (393 tests)`** com `Time: 7,517` e exit **0** (o bullet acima gravou 393 / 7,7 s: mesmo numero de
  casos, tempo re-medido nesta maquina), e o `atualizacao` continua compilando sem `android.jar` no
  caminho, que e o que torna a prova independente de SDK. A ponte foi conferida pelo instrumento
  versionado da casa, nao por sonda solta: `ferramentas/validar-camada-dados.bat`, passo `[2/3]`, compilou
  `aparelho\` contra o `android.jar` da maquina -- aqui caiu em **android-36**, e devolveu
  `[ok] todo arquivo de aparelho\ compila contra o SDK` com a corrida inteira em `verificacoes: 101 |
  falhas: 0` e `PORTAO VERDE`, exit **0**. A diferenca de API contra o registro de cima (35) e do SDK
  instalado, nao do codigo; refeita fora do repositorio a sonda minima dos dois arquivos
  (`VersaoDoApp.java` + `FonteDeVersaoDoAparelho.java`) contra `android-35/android.jar`, o resultado foi o
  mesmo narrado: exit **0**, **4** `.class` e **1** aviso de depreciacao, na linha 85, o
  `informacao.versionCode` do braco pre-28 -- os outros 3 avisos sao do alvo Java 8 obsoleto (`-source 8 -target 8`).
  Conferencias no disco: `getPackageInfo` de verdade em **2** pontos, ambos na ponte
  (`FonteDeVersaoDoAparelho.java:68` e `:69`); **0** ocorrencias de `PackageInfoCompat` em `android/src`,
  coerente com `android.useAndroidX=false` (`android/gradle.properties:11`); desvio por API nos dois eixos
  (`TIRAMISU` para o `PackageInfoFlags.of(0L)` e `P`/28 para `getLongVersionCode()`, com
  `SEM_CODIGO_LONGO` abaixo); `atualizacao` com **16** arquivos e **3.104** linhas; `EsquemaBanco.VERSAO`
  = **1** na linha 42; **13** `<uses-permission>` no manifesto (linhas 48-60), e o `f04dfa9` nao tocou o manifesto.
  Duas divergencias de forma, declaradas: (a) o `PackageManager` e o `Build.VERSION.SDK_INT` **nao**
  estao dentro de `VersaoDoApp`, estao na ponte `aparelho/FonteDeVersaoDoAparelho`, de proposito, porque
  o portao de bancada compila `atualizacao` sem SDK; (b) a ponte **nao** tem caso unitario -- sem
  Robolectric e sem AndroidX ela nao e instanciavel na cartilha JVM --, entao a prova dela e a compilacao
  acima, e uma execuacao real da leitura continua pedindo aparelho. Nao medido, declarado: nenhum
  aparelho, nenhum APK, nenhum `gradle`, nenhum `lint`, nenhuma chamada de rede; `emulator-5556` nao foi
  enderecado e nenhuma consulta a `E:`/`CC_KEYS` foi feita. Um commit local so-de-docs nesta passada,
  sem push, sem etiqueta, sem release, sem `reset --hard` nem `git clean -fd`.
- **Comparacao de novidade apoiada na leitura instalada (05/12/2026, 12:10--12:35 local)**: a
  ordem nomeava `f04dfa9` como base, e o HEAD ja era `4833441` -- um commit **so-de-docs** (+28/0
  em `docs/04-status-e-continuidade.md`), com codigo byte-identico a `f04dfa9` (o `git diff
  --numstat f04dfa9 4833441` devolve apenas o arquivo de doc). Nada foi rebobinado; o trabalho
  subiu sobre a ponta real. Esta passada abriu a porta `VersaoDoApp` na comparacao estrita de
  novidade, sem fechar a porta de `int` que a cartilha ja usa: **4 arquivos, +210/-3, nenhum
  arquivo novo**. `ManifestoEco.java` ganha `eMaisNovaQue(VersaoDoApp)` (linha 167) e
  `estaAbaixoDoMinimo(VersaoDoApp)` (linha 181); `ResultadoDaConferencia.java` ganha as duas
  perguntas que a tela faz (linhas 181 e 186) como delegacao pura; `AvisoDeNovidade.java` ganha o
  construtor que recebe a leitura (linha 91) e um `decidir` (linha 113) que reconfere a estrita
  contra o aparelho de agora -- um `NOVIDADE` vindo da memoria pode ter sido conferido contra uma
  versao mais antiga, e sem esse reconfere a faixa reabria sozinha depois de uma atualizacao feita
  a mao. A armadilha nomeada na secao 15.6 ficou fechada aqui: pela porta antiga, um zero de "nao
  consegui ler" batia `0 < minVersionCode` e virava `NOVIDADE_ACIMA_DO_MINIMO`, a faixa mais alta
  da casa levantada por uma leitura que nao aconteceu. Com `VersaoDoApp.NADA`, `null` ou dados
  incompletos as seis portas respondem `false`, e a faixa fica calada: sem oferta, sem alarme, sem
  rede. A comparacao anda em `long` de ponta a ponta, e o caso `Integer.MAX_VALUE` do manifesto
  contra 2.147.483.648 instalado prova que o numero nao se esmaga. O unico corpo reescrito foi o
  `decidir(r, int)`, que passou a consultar o mesmo `semFaixa(r)` da porta nova, sem mudanca de
  comportamento. Cartilha: **11 casos novos** em `AvisoDeNovidadeTest.java` (**32 → 43**),
  cobrindo remoto mais novo (avanca), igual (nao abre faixa), menor (nao oferece rebaixamento),
  `NADA` (nao abre faixa nem minimo), leitura `null`, minimo pela leitura, memoria conferida
  contra versao mais antiga, o espaco do `long` e as portas sem manifesto. Portao medido na arvore
  congelada: `ferramentas/rodar-testes-unitarios.bat` deu **`OK (404 tests)`** em `Time: 7,323`,
  exit **0**, 26 classes, contra **`OK (393 tests)`** / `7,517` na base -- o delta e exatamente os
  11 casos novos, nenhuma prova da casa perdida; `sha256sum -c` dos 5 arquivos (os 4 tocados +
  `VersaoDoApp.java`, que nao mudou) devolveu **5 OK** depois da corrida. Nao medido, declarado:
  nenhuma linha de produto chama as portas novas (a Ficha 2, o chamador e o agendamento, continua
  por escrever -- **nada agenda rede**), o `ClienteDeCanal` segue classificando pelo `int` que
  recebe, nenhum `gradle`, nenhum `lint` (H2 aberta), nenhum aparelho ou emulador;
  `EsquemaBanco.VERSAO` continua **1** (linha 42) e nenhuma permissao nova no
  `AndroidManifest.xml` (as mesmas **13** `uses-permission` das linhas 48-60, arquivo intacto),
  `emulator-5556` nao foi enderecado e nenhuma consulta a
  `E:`/`CC_KEYS` foi feita. Um commit local nesta passada, sem push, sem etiqueta, sem release,
  sem `reset --hard` nem `git clean -fd`.

- **Leitura do manifesto pelo ativo da release + Ficha 2 ligada ao `Handler` do turno (05/12/2026,
  13:05--14:10 local, a partir do HEAD `578c9f1`)**: a onda executa os itens 1 e 3 do desenho de
  `docs/01` secao 15.3. **(a) Endereco** -- `atualizacao/PlanejadorDeCanal.java:91` devolve agora
  `https://github.com/chmulato/caracore-eco/releases/latest/download/latest.json` no lugar de
  `api.caracore.com.br/releases/eco/latest.json`: caminho estavel, sem versao escrita, sem
  `api.github.com` (60 pedidos/h por IP e 13.895 bytes para responder um numero, medidos na secao 15.2).
  Medido nesta passada: o endereco novo responde **404 em 9 bytes**, resolvido em
  `.../releases/download/v1.0.1/latest.json`, porque o `latest.json` ainda nao foi anexado a release
  nenhuma -- anexar e do Release Builder, e o 404 cai no estado `CANAL_NAO_PUBLICADO` que ja era coberto.
  **(b) Chamador** -- arquivo novo `aparelho/ConferenciaDoCanal.java` (128 linhas), criado no
  `EcoAplicacao` (dono do processo, para o piso de 1 min nao morrer com o servico) e perguntado pela
  batida de 30 s que ja existia em `ServicoTurnoLocal`. **Nenhum agendador novo**: sem `WorkManager`,
  sem `AlarmManager`, sem `JobScheduler`, sem segundo `Handler`, sem AndroidX; a decisao D-7 foi
  resolvida "dentro do processo". `bater()` devolve em milissegundos e so abre fio quando a janela
  chegou **e** a chave existe; o contato em si vai para um fio daemon de vida curta (`eco-canal`)
  porque `NetworkOnMainThreadException` e `RuntimeException` e o `ClienteDeCanal` nao a ve. **(c) Porta
  da leitura** -- `ClienteDeCanal.conferir(VersaoDoApp)` ao lado do `conferir(int)` (a de `int` nao
  mudou uma letra no que decide, e as provas antigas passaram como estavam) -- **(vencido em 05/12/2026
  pela passada abaixo: a conta da porta de `int` segue a mesma, a frase de quem nao viu novidade agora
  distingue anuncio igual de anuncio mais antigo)**; a decisao passa a ser
  `manifesto.eMaisNovaQue(instalada)` em `long`, `null` entra como `VersaoDoApp.NADA` e nunca como
  versao zero. **(d) Cadencia** -- `PlanejadorDeCanal.registrarResultado(agora, resultado)` virou a
  porta unica por onde o chamador conta o desfecho, e a regra do desempate mora la, no puro sem
  Android: `SEM_REDE` no teto de 1 h, `CANAL_NAO_PUBLICADO`/`JA_ATUALIZADO` dobrando ate 24 h,
  `NOVIDADE`/`RESPOSTA_INVALIDA` voltando ao atraso curto, `null` recusando com campo `resultado`.
  **(e) Inercia provada** -- com `ChaveDoCanal.CHAVE_PUBLICA_BASE64` vazio, `haChaveEmbutida()` e falso
  e a batida devolve antes de criar fio: ligar o chamador nao poe nenhum pedido na rua.
  Cartilha: **16 casos novos** -- `ClienteDeCanalTest` +11 (secao 8, a porta da leitura refaz os
  contatos: novidade, igual, mais nova sem rebaixamento, `NADA` nomeando a comparacao ausente, `null`,
  2^31 em `long` contra o mesmo contato esmagado em `int`, 404, memoria, portal cativo, assinatura de
  outra chave, sem rede) e `PlanejadorDeCanalTest` +5 (endereco pinado, teto da falha, dobrar ate o
  dia, evento voltando ao curto, recusa nomeada). Portao medido na arvore congelada:
  `ferramentas/rodar-testes-unitarios.bat` → **`OK (420 tests)`** em `Time: 7,661`, exit **0** (delta
  exatamente os 16 casos, nenhuma prova perdida); `ferramentas/validar-camada-dados.bat` → `[ok] todo
  arquivo de aparelho\ compila contra o SDK` + `verificacoes: 101 | falhas: 0` + `PORTAO VERDE`;
  `ferramentas/validar-canal-atualizacao.bat` → **133 verificacoes / 0 falhas** + `PORTAO VERDE` (era
  132; o +1 recusa `api.github.com` no endereco). **Erro meu na passada, medido e nao escondido:** o
  primeiro `[2/3]` devolveu **3 erros** `cannot find symbol` porque escrevi o lazy do
  `conferenciaDoCanal()` sem declarar o campo no `EcoAplicacao`; e o `.bat` devolveu saida **0** ao
  chamador mesmo com `[FALHA]` impresso -- quem le exit code em vez de log aprovaria uma arvore
  vermelha. Nao medido, declarado: nenhuma faixa pintada (nenhuma tela mostra o resultado hoje),
  nenhum botao "procurar atualizacao" (`pedidoManualLibera` espera a onda que o criar), nenhum pacote
  baixado ou instalado, nenhuma chamada real de dentro do app, nenhum `gradle` nem `lint` (H2 aberta),
  nenhum aparelho ou emulador; `EsquemaBanco.VERSAO` continua **1** (linha 42) e nenhuma permissao nova
  no `AndroidManifest.xml` (as mesmas **13** `uses-permission` das linhas 48-60, arquivo intacto);
  `emulator-5556` nao foi enderecado e nenhuma consulta a `E:`/`CC_KEYS` foi feita; os repositorios
  vizinhos nao foram abertos. Superficie vencida reescrita no lugar: `docs/01` secoes 2, 7.1, 11, 12,
  13 (itens 6, 10 e 11), 15.1 e 15.3 mais a secao nova 15.8; `docs/02-tecnico.md` (tabela das portas);
  `docs/03-inventario-regras-negocio.md` (RN-093); `docs/00` (V-53 e a ressalva da publicacao).
  **Residuo declarado, nao editado:** `dist/README.md:28`, `:57` e `:206` nomeiam o caminho antigo do
  gateway e sao superficie do Release Builder. Um commit local nesta passada -- o hash fica no
  `git log`, nao aqui --, sem push, sem etiqueta, sem release, sem `reset --hard` nem `git clean -fd`.

- **Validacao do manifesto conferida campo a campo e a linha de quem nao viu novidade (05/12/2026,
  a partir do HEAD `0f482d4`)**: a passada comecou por leitura, nao por codigo. Medido na arvore: o
  parse e a validacao estrutural ja moravam inteiros em `atualizacao/ManifestoEco.java` (o schema
  assinado de dez campos, cada um com recusa que aponta o proprio nome; o https obrigatorio, o teto
  de 64 KiB em `VerificadorDeCanal.java:44`), a vinculacao
  assinatura-conteudo em `VerificadorDeCanal.verificarManifesto` (confere os bytes recebidos e so
  depois monta o manifesto; o espelho aberto do envelope e ignorado) e a comparacao estrita em
  `ClienteDeCanal.conferir(VersaoDoApp)` com as duas portas. Falha de manifesto, de assinatura, de
  rede e de versao igual ou superior ja terminavam em estado, nunca em excecao, e
  `aparelho/ConferenciaDoCanal.java:118` come o `RuntimeException` em silencio com
  `registrarTentativaSemResposta`. O que a leitura achou de errado e uma frase.
  **(a) O defeito** -- `fraseSemNovidade()` afirmava "o gateway anuncia a versao que ja esta aqui"
  tambem quando o anuncio era *mais antigo* do que o instalado: mesmo estado (`JA_ATUALIZADO`), mesmo
  aviso (`NADA`), e uma linha de suporte que a propria conta desmentia.
  **(b) O remedio** -- porta nova `ManifestoEco.anunciaVersaoMaisAntigaQue(VersaoDoApp)`
  (`ManifestoEco.java:202`; sem leitura, `false`, pela mesma regra da comparacao de novidade) e, na
  porta de `int`, `eAVersaoQueJaExiste(int)` -- que so existia na bancada
  (`ferramentas/ProvaCanalAtualizacao.java:323`) e passou a ter chamada de produto. A decisao em
  `ClienteDeCanal.java:366` virou tres frases: leitura ausente (texto intacto), anuncio atrasado
  (texto novo), anuncio igual (texto intacto, palavra por palavra). Nada mais saiu do lugar: o
  estado, o tipo de aviso, o cache, a cadencia (que ve estado, nao frase) e o transporte seguem
  identicos; nenhuma tela mostra essa linha hoje.
  **(c) A frase da porta de `int`** -- a nota da onda anterior dizia que aquela porta "nao mudou uma
  letra". Vale para a decisao, nao para a frase: superado em 05/12/2026, a porta de `int` agora diz
  "mais antiga" quando o anuncio esta atras e mantem a frase velha quando esta igual.
  Cartilha: **3 casos novos** em `ClienteDeCanalTest` (secoes 4 e 8), somados aos +16 da onda
  anterior -- `anuncioMaisAntigoQueALeituraNaoSeChamaDeUltimaVersao` (as duas portas, com a
  igualdade preservada na assercao), `envelopeSemAssinaturaCaiNoMesmoLugarDeUmaAssinaturaQuebrada`
  (payload no envelope, campo `signature` ausente --> `ASSINATURA_RECUSADA`/`RECUSADA`, memoria
  intocada) e `envelopeCortadoNoMeioERecusadoSemTocarAMemoria` (corpo truncado -->
  `RESPOSTA_INVALIDA`/`NAO_CONFERIDA`, frase `texto sem aspas de fechamento` do `LeitorJson.java:210`).
  As outras familias pedidas no despacho ja tinham prova nomeada e nao foram duplicadas: versao
  maior (`anuncioAssinadoMaisNovoDevolveOsCincoCamposEGuardaOsBytes`,
  `leituraMaisAntigaQueOAnuncioAbreNovidadePelaPortaDaLeitura`), igual (`mesmaVersaoAnunciadaDevolveJaAtualizadoSemQualquerAviso`),
  JSON invalido (`portalCativoHtmlERecusadoEMesmoComCacheNaoAssumeONada`, `duzentosSemCorpo...`,
  `corpoMaiorQueOTetoERecusadoSemVirarManifesto`), assinatura invalida (`assinaturaDeOutraChave...`
  nas duas portas, `arquivoDeCacheTrocadoAMaoNaoViraAnuncio`).
  Metodo declarado: a assercao do corpo truncado foi escrita a partir da leitura de
  `LeitorJson.java:210`, nao do log; a corrida confirmou o literal.
  Portao medido na arvore congelada do lote de codigo (3 arquivos, +136/-12; os 3 documentos do
  registro entram no mesmo commit depois desta medicao, com diff de codigo vazio):
  `ferramentas/rodar-testes-unitarios.bat`
  --> **`OK (423 tests)`**, exit **0**, com o tempo da suite entre **8,2 s e 8,7 s** nas corridas
  desta passada na mesma arvore de codigo (as quatro primeiras: 8,687 / 8,444 / 8,199 / 8,258; a
  maquina ociosa fecha em ~7,5 s) -- delta exatamente os 3 casos, nenhuma
  prova perdida e nenhuma assercao antiga reescrita; `ferramentas/validar-camada-dados.bat` --> `[ok] todo
  arquivo de aparelho\ compila contra o SDK` + `verificacoes: 101 | falhas: 0` + `PORTAO VERDE`
  (inalterado: nenhum codigo de aparelho foi tocado); `ferramentas/validar-canal-atualizacao.bat` -->
  **133 verificacoes / 0 falhas** + `PORTAO VERDE` (inalterado; a porta nova nao foi pinada na
  bancada porque os tres comportamentos ja tem prova de soquete real).
  Nao medido, declarado: nenhum `gradle` nem `lint` (H2 continua aberta); nenhum aparelho ou
  emulador; nenhuma faixa pintada; nenhum botao de procura manual; nenhuma chamada real de dentro do
  app (a chave do canal segue vazia, entao o canal esta inerte por decisao) **(vencido em 05/12/2026
  pela publica oficial colada — item da chave abaixo: o campo nao esta mais vazio; o canal segue
  inerte, mas agora porque o anuncio do endereco pinado ainda e 404, nao por decisao de deixar a
  linha em branco)**; nenhum pacote anexado a
  release -- o `latest.json` no endereco pinado ainda da **404**, e anexar e do Release Builder.
  `EsquemaBanco.VERSAO` continua **1** (`dados/EsquemaBanco.java:42`, arquivo nao tocado) e o
  `AndroidManifest.xml` nao foi aberto: as mesmas **13** `uses-permission` das linhas 48--60. Zero
  consulta a `E:`/`CC_KEYS`, `emulator-5556` nao foi enderecado, repositorios vizinhos nao foram
  abertos. Um commit local nesta passada -- o hash fica no `git log`, nao aqui --, sem push, sem
  etiqueta, sem release, sem `reset --hard` nem `git clean -fd`. -- **(vencido em 05/12/2026 pela
  passada abaixo: o lote foi enviado por ordem do dono, e `1db4998` e a ponta do remoto.)**

- **Modelo de `latest.json` na arvore e a ponta enviada ao remoto (05/12/2026, a partir do tronco
  `1db4998`)**: duas metades, na ordem em que foram pedidas.
  **(a) Sincronizar** -- `git push origin master` levou `f23e6fd..1db4998`; `HEAD`,
  `git rev-parse origin/master` e `git ls-remote origin refs/heads/master` dao o mesmo
  `1db4998b6e49bcfc1380753516008f50a22adef4`, e `git rev-list --left-right --count origin/master...HEAD`
  devolve **0 / 0**. Nenhum `--force`, nenhuma etiqueta criada (`git tag --points-at HEAD` = 0), nenhuma
  release aberta. O push enfileirou o run da vitrine (`deploy-pages.yml`, run `47544818775`), e o que ele
  publica nao muda de letra: o intervalo toca **0** arquivo que nao seja `.md` dentro de `docs/`. As
  ocorrecoes "sem push" de `docs/04:246`, `:280` e `:334` sao registros datados das ondas em que foram
  escritas; o que elas dizem do envio foi alcancado por esta passada, e fica dito aqui em vez de reescrito
  la.
  **(b) O modelo do ativo** -- `ferramentas/exemplos/latest.exemplo.json` (novo: 5 linhas, 650 bytes, LF,
  ASCII por byte) e o envelope cru que o verificador le: `payload` em base64 com os dez campos na ordem
  canonica da secao 2 de `docs/01`, `signature` de teste (os 64 bytes zeros) e `key_id`
  `"eco-2026-11-exemplo"`, que se anuncia como exemplo para ninguem confundir com anuncio. Nenhum segredo
  entra no arquivo, e `E:` / `E:\CC_KEYS` nao foram consultados nem para teste de existencia. A secao 12 de
  `ferramentas/ProvaCanalAtualizacao.java` (+123/-0) prova em dois tempos, porque um so tempo enganaria:
  com o arquivo cru o app recusa no campo `signature` com a frase "a assinatura do manifesto nao confere
  com a chave da casa" -- e a recusa cair ai ja diz que JSON, base64 e envelope estao inteiros; como a
  assinatura e conferida **antes** de abrir o payload, os mesmos bytes reassinados com o par descartavel da
  bancada passam pelo verificador real e so entao os dez campos sao conferidos um a um, inclusive a ancora
  `FichaDaLoja.urlOficial("1.1.0")` sobre a `apkUrl`. O que falta ao ativo publicado e somente a assinatura
  feita com a chave da casa, e embutir essa chave continua sendo pedido do dono (secoes 5 e 9).
  Portao medido na arvore congelada (2 arquivos desta onda + os 2 documentos do registro):
  `validar-canal-atualizacao.bat` --> **147 verificacoes / 0 falhas** + `PORTAO VERDE` (era 133; os +14
  sao a secao 12), com recusas de motivo nomeado em **30** (eram 29) e os mesmos 6 pacotes na pasta de
  prova; `rodar-testes-unitarios.bat` --> `OK (423 tests)`, exit **0**, sem mudanca de numero porque nenhuma
  cartilha JUnit foi tocada; `validar-camada-dados.bat` --> `verificacoes: 101 | falhas: 0` +
  `PORTAO VERDE`. `EsquemaBanco.VERSAO` continua **1** (`dados/EsquemaBanco.java:42`, arquivo nao tocado)
  e o `AndroidManifest.xml` nao foi aberto: as mesmas **13** `uses-permission` das linhas 48--60. Zero
  caractere `U+FFFD` nos arquivos tocados, `git diff --check` limpo, `emulator-5556` nao foi enderecado,
  repositorios vizinhos nao foram abertos. Nenhum `latest.json` foi anexado a release, publicado ou
  baixado; nenhum `gradle` nem `lint`; nenhuma rede aberta pela bancada. Um commit local nesta passada,
  enviado em seguida com `git push origin master` -- o hash fica no `git log`, nao aqui --, sem etiqueta e
  sem release.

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
  aberto por `BancoSessoesCobertura` com versao 3 do `SQLiteOpenHelper` (superado
  em 08/12/2026: `VERSAO = 4`, que acrescenta a coluna `fonte` em `presenca_aberta`
  para as duas fontes nao disputarem a mesma linha; ver BUILD.md 10.21). Os dois
  arquivos coexistem no mesmo diretorio de banco do aplicativo, medido no emulador isolado
  em 05/12/2026 com `run-as br.com.caracore.eco`: `caracore_eco.db` com `PRAGMA user_version`
  1 e `eco_cobertura.db` com `PRAGMA user_version` 3. `docs/index.html` ficou fora do escopo e nao deve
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

**Linha viva medida em 06/12/2026, na arvore do lote `84675e1`** (o codigo dos achados
D2 a D6; `13ed9e1` e so de instrucao): `ferramentas\rodar-testes-unitarios.bat` -->
**`OK (438 tests)`** + `PORTAO VERDE` (eram 423; os +15 sao tres cartilhas novas --
`SubidaDeEsquemaTest`, `PoliticaDeLeituraBluetoothTest` e `EstadoDaChaveTest`);
`ferramentas\validar-camada-dados.bat` --> `[ok] todo arquivo de aparelho\ compila contra o
SDK` + `verificacoes: 101 | falhas: 0` + `PORTAO VERDE`; `ferramentas\validar-canal-atualizacao.bat`
--> **`30 | 0`**, **`147 | 0`** e as quatro variantes de chave em **`26/9/10/10`**, todas com
`PORTAO VERDE`. Os dois casos novos da cartilha de aparelho (subida idempotente sem perder dado
e descida nomeada) compilam pelo Gradle (`compileDebugAndroidTestJavaWithJavac`, exit **0**),
mas **nao foram executados em emulador nesta rodada**: perna declarada, nao medida em aparelho.
O paragrafo seguinte e a medicao anterior (03/12 a 05/12) e fica como historico.

**(Medicao historica, 03/12 a 05/12; superada pela linha de 06/12 acima.)** Medidas em
03/12/2026 na arvore congelada dos 53 arquivos do lote, versionada no commit
`d4e9f7d`. A correcao da prova instrumentada ja esta nesse commit, e o placar de JVM,
cobertura e lint abaixo e do codigo daquela arvore, que nao mudou desde entao (os registros
posteriores sao so de documentacao). A parte instrumentada, que estava pendente, foi
executada em 05/12/2026 no emulador isolado `eco-qa-33` (API 33): as quatro classes
instrumentadas passaram, 37 testes, zero falhas, com serial dedicado e explicito, nunca
`emulator-5556`. O que continua pendente e a morte real do processo e a precisao em campo.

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
- Ressalva `R1` **fechada em 05/12/2026**: `BancoSessoesCoberturaInstrumentadoTest` foi
  executada no emulador isolado proprio (AVD `eco-qa-33`, API 33, serial `emulator-5554`,
  nome conferido com `adb emu avd name`) na arvore `8ae1c91` (codigo `d4e9f7d`, intacto desde
  a rodada anterior): **`OK (7 tests)`** em **2,327 s**, com
  a saida de cada classe em `%TEMP%\eco-r1-instrumentado.log` (cobertura),
  `%TEMP%\eco-r1-EcoBancoInstrumentadoTest.log`, `%TEMP%\eco-r1-OperacaoLocalInstrumentadoTest.log`
  e `%TEMP%\eco-r1-TelaOperacaoLocalInstrumentadoTest.log` (valem enquanto a pasta temporaria
  nao for limpa). Antes da
  execucao, `am force-stop` e `pm clear br.com.caracore.eco`. Antes de subir o emulador, o
  ambiente medido: **7,32 GB livres** de 23,87 GB, 3 processos `java` ociosos do daemon do
  Gradle (956 MB somados) e nenhum emulador ou `adb` ativo; o AVD foi ligado sem janela. O estado provado no diretorio do
  aplicativo, lido com `run-as br.com.caracore.eco`: `caracore_eco.db` com `PRAGMA
  user_version` **1** e `eco_cobertura.db` com **3**, os dois no mesmo caminho, e **0**
  arquivos `eco-teste-*.db` sobrando depois da corrida. O que a ressalva descrevia era a falha
  anterior, nao esta execucao: o veredito **`OK (7 tests)`** tinha sido **gravado por engano
  no commit `d4e9f7d`** e **retirado no registro so de documentacao que veio depois dele**,
  sem suporte de execucao alguma. As tres provas daquele engano, medidas em 03/12/2026 e
  preservadas aqui como historico: (1) os blobs de `docs/04` em `52484ce` e `403c069` tem **0**
  ocorrencias de `OK (7 tests)` e a frase inteira entra marcada como `+` no diff de `d4e9f7d`,
  entao nao foi herdada de ninguem; (2) a unica execucao dessa classe gravada em disco ate
  entao era a rodada de 03/12/2026 na arvore `52484ce`, que deu **`Tests run: 5, Failures: 5`**
  (`%TEMP%\eco-valid-52484ce\v6-instru-cobertura.log` e os cinco `v6-cobertura-*.log`) porque
  o arquivo nascia em `br.com.caracore.eco.test/databases`, nao no diretorio do aplicativo;
  (3) a classe tinha **5** casos em `52484ce` e passou a **7** em `d4e9f7d`, entao o `7` era
  contagem de metodo no arquivo, nunca veredito de execucao. As outras tres classes foram
  reexecutadas na mesma arvore, uma por vez, com `am force-stop` entre elas:
  `EcoBancoInstrumentadoTest` **`OK (12 tests)`** em 1,889 s, `OperacaoLocalInstrumentadoTest`
  **`OK (4 tests)`** em 1,324 s, `TelaOperacaoLocalInstrumentadoTest` **`OK (14 tests)`** em
  92,526 s - **37 testes, zero falhas**. Instalados nesta passada: APK `debug` sha256
  `8c7a8df0fe4d1c254f962246f9511b2e333679d6fb87b640a654bce8e1f75ff1` (455.825 B) e APK de
  teste sha256 `e0552708590a3c3375a3f23c0c73ebd70defcdd7363dd863aba3623f60e81a0b`
  (5.481.246 B), `versionName` instalado `1.0.2`. O APK de teste e o mesmo binario da rodada
  de 03/12/2026 (o Gradle marcou `assembleDebugAndroidTest` como atualizada pelo hash das
  entradas); o `debug` foi regerado as 07:44 de 05/12/2026. O `mtime` do arquivo se provou
  enganoso nesse ponto e nao decide qual binario esta no aparelho - decidem os sha256 acima.
  O emulador foi encerrado (`adb emu kill`) e
  o servidor `adb` derrubado (`adb kill-server`) ao final. **Continua em aberto**: a
  interrupcao abrupta real do processo (morte ou queda de energia), que o teste nao exercita,
  e a precisao de campo.
- **Prova de ambiente da `R1` dentro da arvore (`H1`, aberta pelo laudo
  [07-laudo-homologacao-2026-12-05.md](07-laudo-homologacao-2026-12-05.md) e registrada aqui em
  05/12/2026).** O laudo mediu que as quatro frases de ambiente do item anterior nao tinham linha
  gravada em log nenhum: `grep -il -e run-as -e user_version -e "emu kill" -e kill-server` sobre os
  seis `%TEMP%\eco-r1-*.log` da minha rodada devolve **0** arquivos (reconfirmado nesta passada).
  Ficam aqui, em texto versionado, os comandos e os valores que a reproducao independente mediu, para
  que a evidencia nao dependa so de pasta temporaria:
  - Bancos do aplicativo, listados dentro da conta do app com
    `adb -s emulator-5554 shell "run-as br.com.caracore.eco ls -l databases"`: **2** arquivos,
    `caracore_eco.db` e `eco_cobertura.db`, e **0** `eco-teste-*.db`. O `run-as` so aceita o comando
    remoto inteiro entre aspas do shell; sem aspas, da `Error: incomplete input`.
  - `user_version` lido no cabecalho SQLite (offset 60, 4 bytes big-endian), sem abrir o banco:
    `caracore_eco.db` = **1** e `eco_cobertura.db` = **3**. Conferivel fora do aparelho nas copias
    gravadas na pasta de prova com `od -An -tu1 -j60 -N4 <arquivo>`.
  - Copias dos dois bancos, com o tamanho e a soma de cada uma (as duas somas dao o mesmo valor
    relidas nesta data): `caracore_eco.db` 155.648 B sha256
    `2e02c8a632dc7736ab851bfd265314a41c9978ec848f3a418bbc29b7ef2748df` e `eco_cobertura.db`
    45.056 B sha256 `ebd4507d68f8beee2a4af1e5406406da4b72f41a5dce7652ed72840ac734096f`.
  - Encerramento: `adb -s emulator-5554 emu kill` (saida `OK: killing emulator, bye bye`),
    `adb kill-server` e `tasklist` sem processo `qemu-system`. A arvore seguiu limpa depois disso.
  - Logs da reproducao do auditor, em `%TEMP%\eco-homolog-3de7672\`: `instru-BancoSessoesCobertura.log`
    (`OK (7 tests)`, `Time: 2.709`), `instru-EcoBanco.log` (`OK (12 tests)`, `Time: 2.016`),
    `instru-OperacaoLocal.log` (`OK (4 tests)`, `Time: 1.109`), `instru-Tela.log` (`OK (14 tests)`,
    `Time: 113.963`), `emulator.log` e `db/` com os dois bancos acima. Os tempos diferem da minha
    corrida (2,327 s / 1,889 s / 1,324 s / 92,526 s) porque sao execucoes distintas no mesmo AVD; os
    vereditos e as contagens batem.
  - O que ainda nao existe, e fica como recomendacao do laudo: gravar a saida do `run-as` e a linha
    do `user_version` dentro de um log de instrumentacao. Enquanto isso nao e feito, o registro
    rastreavel desta prova e este item mais a arvore do laudo (`65eaa5c`), nao um `*.log`.
- Ate 04/12/2026 os vereditos `OK (14 tests)`, `OK (12 tests)` e `OK (4 tests)` das outras
  tres classes eram **memoria de sessao**: nenhuma execucao gravada em disco registrou esses
  tres numeros. A varredura de 03/12/2026 achou, fora da arvore, duas execucoes de dispositivo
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
  ocorrencias em cada arquivo, medido em 03/12/2026). Eles registram as rodadas antigas e
  ficam como historico: a prova que fecha `R1` nao veio deles, e sim da execucao de
  05/12/2026 do item acima, gravada fora da arvore (`%TEMP%\eco-r1-instrumentado.log`). As
  quatro classes instrumentadas foram reexecutadas na arvore desta rodada e passaram, entao
  o bloco instrumentado **nao** esta mais **AGUARDANDO DISPOSITIVO**; continuam valendo como
  prova a bancada JVM (380 testes) e os quatro scripts de portao. As jornadas de tela usam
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
  ausencia do identificador cru nos bytes do arquivo. Essa e a assercao escrita no teste, e
  ela passou no emulador isolado em 05/12/2026 (`OK (7 tests)`, item `R1` acima). Um teste nao
  mata o proprio processo: reabrir com alavancas novas e o equivalente executavel dessa morte,
  e a morte real continua por provar em aparelho.
- A verificacao de texto encontrou **0 U+FFFD** em `android/src`.

- **Ponte Android executada na bancada (05/12/2026,
  a partir do HEAD `3bce1e8`)**: as duas classes de `aparelho/` que falam com o pacote do celular
  deixaram de ter so a prova de compilacao registrada na rodada "Auditoria e re-execucao da Ficha 1"
  ("a prova dela e a compilacao"). Nome dado no pedido, medido aqui: o laudo `docs/07` e o adendo
  `docs/08` usam `R1`, `H1--H4` e `A1--A3`, e nenhuma dessas etiquetas nomeia a ponte -- entao o
  fechamento se referencia por essa frase de `docs/04`, nao por um item do laudo. **(a) Instrumento
  novo** -- `ferramentas/ponte/`
  (`ProvaPonteAndroid.java`, 431 linhas, mais quatro dubles de API em `ponte/android/`:
  `content/Context.java` 46, `content/pm/PackageManager.java` 88, `content/pm/PackageInfo.java`
  36, `os/Build.java` 46), chamado dentro do passo `aparelho` de
  `ferramentas/validar-canal-atualizacao.bat` (+29/-1), que ja compilava `aparelho\` contra o
  `android.jar` real. A ponte roda a partir dos `.class` **gerados contra o SDK** -- o `Context`
  carregado e o do produto, e os dubles so respondem as perguntas que a ponte faz; se um duble
  mentir sobre nome, tipo ou numero de parametro, o desfecho e `NoSuchMethodError` na bancada, nao
  numa tela da loja. Nada entra no APK: `ferramentas/` nao e source set do Gradle, e a cartilha JVM
  seguiu com os mesmos **`OK (423 tests)`** de antes. **(b) `FonteDeVersaoDoAparelho`, 11
  verificacoes** -- leitura boa em API 34 devolve o codigo de 64 bits **e anda so o caminho das
  flags**; em API 27 devolve o de 32 bits, anda so o caminho antigo e **nao toca** o accessor
  longo, que no duble lancar `NoSuchMethodError` se for chamado; contexto nulo, `PackageManager`
  nulo, `PackageInfo` nulo, fonte que lanca e `versionCode` zero devolvem todos
  `VersaoDoApp.NADA`, sem excecao na tela. Os dois bracos sao forcados porque o bytecode le
  `getstatic Build$VERSION.SDK_INT`: o duble expoe o campo sem `final`, de proposito, porque com
  `static final int` o javac colaria o valor e o caso viraria decoracao. **(c)
  `ConferenciaDoCanal`, 17 verificacoes** -- construtor recusa contexto nulo com nome; com a chave
  vazia (premissa conferida no mesmo instrumento: `CHAVE_PUBLICA_BASE64=""` e
  `haChaveEmbutida()` falso) a batida nao cria fio `eco-canal` (censo por `Thread`), nao gasta
  janela do relogio, nao deixa resultado pendurado e a linha de suporte nao expoe endereco
  **(vencido em 05/12/2026, no item da chave abaixo: com a publica oficial colada, quem fecha a
  batida e o relogio do `PlanejadorDeCanal`, o bloco virou `batidaComJanelaNegada`, e o caminho da
  linha zerada passou a ser conferido por variante)**; com
  uma janela declarada em voo a tela diz `canal: contato em voo` e nenhuma batida abre segundo
  contato; o `PlanejadorDeCanal` da propria instancia e o da cartilha, e uma tentativa sem resposta
  move a instancia para 900.000 ms; e o transporte que falha nao solta `RuntimeException`, devolve
  a janela em voo no `finally`, nao registra resultado e nao deixa fio de pe. **(d) Reflexao,
  declarada**: `emVoo`, `planejador` e `conferir(long)` sao alcancaveis so por reflexao enquanto a
  chave publica estiver vazia -- que e o estado escolhido pelo dono **(vencido em 05/12/2026: o dono
  escolheu colar a publica oficial, e o estado vazio so existe hoje em variante)**. Como limitacao honesta, a
  ordem das duas guardas de `bater()` (chave, depois fio em voo) nao e visivel de fora nesse
  estado: a prova registra o efeito de estar bloqueado, nao a prioridade entre elas. Nenhum
  arquivo de produto foi alterado nesta passada. **(e) Tres controles de mutacao**, em copia na
  maquina, arvore intacta: `TIRAMISU` trocado por `999` na ponte da `verificacoes: 30 | falhas: 2`
  (saida 1); `PackageInfoFlags.of(long)` virando `of(int)` num duble faz a ponte parar de linkar
  com `NoSuchMethodError` (saida 1); apagar a guarda da chave em `bater()` da
  `verificacoes: 30 | falhas: 2`, com um fio `eco-canal` vivo contado na janela (saida 1). **(f)
  Portoes na arvore congelada**: `rodar-testes-unitarios.bat` `OK (423 tests)` / exit 0;
  `validar-camada-dados.bat` `verificacoes: 101 | falhas: 0` / exit 0; `validar-canal-atualizacao.bat`
  ponte `verificacoes: 30 | falhas: 0` e canal `verificacoes: 147 | falhas: 0` / exit 0. **(g) O
  que nao foi medido, declarado**: nenhuma View instanciada, nenhum `Handler` do
  `ServicoTurnoLocal` disparado de verdade, nenhum soquete aberto (a unica porta que chamaria rede
  morre antes, no construtor do cache, e os controles confirmam que nenhum fio de contato fica
  vivo); nenhum `gradle`, nenhum `lint` (H2 segue aberta), nenhum emulator ou aparelho --
  `emulator-5556` nao foi enderecado; o `am instrument` de `android/src/androidTest` (4 classes,
  37 casos) continua a unica prova do `getPackageInfo` no sistema real; nenhuma consulta a
  `E:`/`CC_KEYS`, nem de existencia. `EsquemaBanco.VERSAO` continua **1**
  (`dados/EsquemaBanco.java:42`), `ChaveDoCanal.CHAVE_PUBLICA_BASE64` continua `""`
  **(vencido em 05/12/2026 pela colagem da publica oficial — item da chave abaixo)**
  (o campo, que estava na linha 37 de `atualizacao/ChaveDoCanal.java`, esta hoje na **46** -- movido
  pelas ondas da chave de 05/12, que somaram duas linhas de comentario; o conteudo deixou de ser
  `""` na segunda delas) e o `AndroidManifest.xml` nao foi tocado (as mesmas **13**
  `uses-permission` das linhas 48-60). Um commit local nesta passada, ~~sem push~~ **(enviado: a
  passada que sincronizou o lote com `origin/master` levou `b816dd1`, por ordem do dono)**, sem
  etiqueta, sem
  release, sem `reset --hard` nem `git clean -fd`; repositorios vizinhos intocados. A conta para
  quem escrever a faixa segue valendo: `ManifestoEco` compara em `int` (`:80` e `:153`) e o numero
  instalado e `long`.

- **Canal com a linha da chave preenchida, executado na bancada (05/12/2026, a partir do HEAD
  `d657359`)**: o caminho "chave configurada" nunca tinha rodado -- nem na cartilha JVM, nem na
  ponte, nem no portao do canal -- porque a linha do codigo esta vazia de proposito. **(a) Achado
  durante a leitura**: em `ServicoTurnoLocal`, a chamada de `ConferenciaDoCanal.bater(agora)` vem
  uma linha **antes** do `postDelayed` da propria batida e sem `try`; a guarda de `bater()` consultava
  `ChaveDoCanal.haChaveEmbutida()`, entao `normalizar(CHAVE_PUBLICA_BASE64).length() > 0`, e
  `normalizar` lanca ao achar caractere fora do base64. Colar a chave errado parava o relogio do
  turno na thread da tela; colar um base64 que nao e chave acendia um fio `eco-canal` condenado a
  recusar no construtor do verificador, com a cadencia martelando o mesmo erro ate o teto de uma hora.
  **(b) Correcao** em `atualizacao/ChaveDoCanal.java` (+36/-4): `haChaveEmbutida()` passou a
  perguntar se **da para conferir** (recusa vira `false`) e nunca lanca; a pergunta "tem algo colado"
  virou `haTextoColado()` e ficou em `chavePublicaDoApp()`, para "ainda nao tem chave" continuar
  sendo a frase dita quando a linha esta vazia e outra frase, com o nome do que esta errado, valer
  quando a colagem falhou. `aparelho/ConferenciaDoCanal.java` so ganhou uma clausula no comentario
  de classe (+7/-4, javadoc) que diz que a guarda devolve sem lancar. Nenhum outro arquivo de produto
  foi tocado. **(c) Instrumento novo**, `ferramentas/chave/` (212 + 483 linhas), chamado dentro de
  `[3/3]` de `ferramentas/validar-canal-atualizacao.bat` (+57/-3): `GerarVarianteChave` le o arquivo
  real, confere que a linha da chave aparece uma vez so, gera um par Ed25519 descartavel e escreve na
  pasta temporaria tres copias do mesmo arquivo com so essa linha trocada, mais o par; a prova roda o
  codigo da arvore com a variante na frente do classpath, e a primeira assercao de cada corrida rele o
  arquivo real para conferir que a linha continua `""`. Os rotulos `[1/3]`, `[2/3]`, `[3/3]` seguem
  os mesmos porque cinco arquivos e o BUILD.md os pinam. **(d) Quatro corridas, 51 verificacoes, 0
  falhas**: `valida` 25 (guarda abre, chave embutida identica a do par, manifesto assinado entra com
  os campos do payload, e seguem recusados com o campo `signature` o assinado por outra chave, o
  payload trocado por baixo de uma assinatura valida para outro texto, a assinatura de placeholder, a
  assinatura ausente, a assinatura com um byte virado e o `key_id` mentiroso; o espelho aberto nao
  manda na tela; o corpo honesto continua aceito depois das mutacoes), `ruim` 8 (guarda devolve falso
  **sem lancar** e a recusa nomeia o base64), `b64` 9 (idem, com a recusa de chave que nao e Ed25519;
  a de exemplo continua conferindo quando passada por parametro), `vazia` 9 (o estado publicado esta
  intacto, frase da recusa incluida). Com ponte (30) e canal (147), o portao fecha **228**
  verificacoes. **(e) Controle de mutacao**: reescrever a guarda velha numa copia temporaria faz
  `ruim` sair `verificacoes: 8 | falhas: 1` e `b64` sair `verificacoes: 9 | falhas: 1`, ambos com
  saida 1 -- a linha que falha e a da guarda, nao uma vizinha. **(f) Portoes na arvore
  congelada**: `rodar-testes-unitarios.bat` `OK (423 tests)` saida 0; `validar-camada-dados.bat`
  `verificacoes: 101 | falhas: 0` saida 0; `validar-canal-atualizacao.bat` `30 | 0`, `147 | 0` e
  `51 | 0`, saida 0. **(g) O que nao foi medido, declarado**: nenhum soquete (nenhum caso chama
  `conferir()`; a rota com servidor local e da cartilha JUnit sob Gradle), nenhuma View, nenhum
  `Handler` disparado, nenhum aparelho ou emulador -- `emulator-5556` nao foi enderecado, nenhuma
  consulta a `E:`/`CC_KEYS` nem de existencia, nenhum `gradle` nem `lint`. A frase sobre o relogio do
  turno e uma prova **composta**: aqui a guarda devolve falso sem lancar, e na ponte (item anterior)
  com a guarda falsa a batida nao cria fio nem toca a pasta privada. **(h) O que vence com a chave
  real**: o caso `clienteDoAppRecusaNomeandoAChaveEnquantoNaoHaChaveEmbutida` de `ClienteDeCanalTest`
  e a assercao "ainda nao ha chave publica embutida no app" de `ProvaCanalAtualizacao` afirmam o estado
  de hoje no nome e tem de ser reescritos na onda em que o dono colar a chave, nao antes. **(este era
  o dia: os dois foram reescritos no item da chave abaixo, na mesma passada da colagem.)**
  `EsquemaBanco.VERSAO` continua **1**, `ChaveDoCanal.CHAVE_PUBLICA_BASE64` continua `""`
  **(vencido em 05/12/2026 pela publica oficial colada — item abaixo)**, o
  `AndroidManifest.xml` nao foi tocado; um commit local na `master`, ~~sem push~~ **(enviado na
  passada da sincronizacao com `origin/master`, que levou `b816dd1`)**, sem etiqueta, sem
  release, sem `reset --hard` nem `git clean -fd`; repositorios vizinhos intocados.

- **Chave publica oficial embutida, e os quatro estados virados em variante (05/12/2026, a partir do
  HEAD `b816dd1`, ponta de `origin/master`)**: `atualizacao/ChaveDoCanal.java` (+10/-8) passou a trazer
  a publica Ed25519 da casa colada -- **60** caracteres base64, **44** bytes DER, prefixo SPKI
  `302a300506032b6570032100`, medidos no `base64` da maquina. O campo sai da linha 44 e vai para a
  **46** porque o comentario de classe cresceu duas linhas; o conteudo da linha e a unica mudanca de
  comportamento nesta passada. A privada correspondente nao existe no repositorio nem nesta maquina.
  **(a) O que o app faz com a linha preenchida**: `haChaveEmbutida()` devolve verdadeiro sem lancar e
  `chavePublicaDoApp()` devolve a chave de 44 bytes (o rotulo do algoritmo neste JDK e `EdDSA`, nome
  do provedor, nao escolha da casa; a assercao aceita `EdDSA` ou `Ed25519`). O contato continua sem
  utilidade pratico: o `latest.json` do endereco pinado devolve **404** com **9** bytes de corpo
  (medido com `curl -L` nesta passada), entao o estado do canal e `CANAL_NAO_PUBLICADO`, sem faixa,
  sem janela de erro e sem trafego alem de um pedido por janela. Offline e assinatura invalida terminam
  do mesmo jeito, e esses tres estados ja tem prova em `ClienteDeCanalTest` (quatro casos servem `404`
  no servidor local) e na ponte.
  **(b) O que teve de mudar de forma**: com a linha preenchida, os estados de linha zerada, texto
  colado errado e base64 que nao e chave deixaram de ser alcancaveis pelo codigo da arvore.
  `ferramentas/chave/GerarVarianteChave.java` (+82/-29) localiza a linha pelo comeco do anuncio, nao
  por um marcador fixo, e escreve **quatro** variantes (`valida`, `ruim`, `b64` e a nova `vazia`);
  `ferramentas/chave/ProvaChaveEmbutida.java` (+46/-22) confere na abertura que o arquivo da arvore traz
  a oficial, roda a `vazia` contra a variante compilada e fecha com a assercao dupla "a variante esta
  zerada **e** a arvore segue com a oficial"; `ferramentas/validar-canal-atualizacao.bat` (+20/-20)
  compila as quatro e roda as quatro com o mesmo classpath, sem o ramo que usava a classe da arvore.
  **(c) Ponte**: a secao 3 virou `batidaComJanelaNegada` -- gasta a janela com
  `registrarTentativaSemResposta(agora)` antes do `bater()`, porque com a chave colada a guarda da chave
  nao fecha mais nada e abrir a janela significaria falar com o endereco publicado da casa a partir de
  uma bancada que promete nao abrir soquete. A assercao do relogio foi reescrita para o que e medivel
  (`faltaParaConferirMs` identico antes e depois, `tentativasSemNovidade()` em `0`,
  `horaDeConferir(agora)` em `false`); o disparo de janela e um `nota()`, nao uma verificacao, entao a
  sessao fecha os mesmos `30`. As premissas conferem a chave carregada por reflexao. **(d) Canal**: a
  secao 9 de `ferramentas/ProvaCanalAtualizacao.java` (+36/-18) mudou de titulo ("a chave publica
  oficial da casa esta colada no app") e reescreveu quatro assercoes, e o utilitario `podeConferirSemChave`
  passou a `appAceitaCorpoDeOutraChave` -- o que ele mede e que a chave colada nao aprova por padrao:
  corpo assinado por outra chave continua recusando com o campo `signature`. Sessao fecha `147`.
  **(e) Cartilha JVM**: `clienteDoAppRecusaNomeandoAChaveEnquantoNaoHaChaveEmbutida` virou
  `clienteDoAppNasceComAChaveDaCasaSemAbrirSoquete` (+10/-8); um metodo sai, outro entra, e a contagem
  segue **423**. Comentarios de `ConferenciaDoCanal` (+10/-7), `OperacaoLocal` (+5/-2),
  `ClienteDeCanal` (+8/-3) e `DescodificadorBase64Test` (+2/-1) realinham o texto que dizia que a chave
  nao existia. **(f) Portoes**: `rodar-testes-unitarios.bat` `OK (423 tests)`
  saida 0; `validar-camada-dados.bat` `verificacoes: 101 | falhas: 0` saida 0;
  `validar-canal-atualizacao.bat` `30 | 0`, `147 | 0` e `25 | 0` / `8 | 0` / `9 | 0` / `9 | 0`, saida 0
  -- **228** verificacoes, os mesmos totais da passada anterior. Os **11** arquivos de codigo (`.java`
  e `.bat`) foram congelados por `sha256` as 19:22:24Z UTC antes do disparo e reconfere `OK` nos 11
  depois, entao nada do que os instrumentos executam mudou entre o congelamento e o resultado; as
  edicoes seguintes sao de documento (`BUILD.md` e os `.md` desta lista de registro), que nenhum
  instrumento executa. **(g) Nao medido, declarado**: o
  anuncio assinado por esta chave ainda nao existe, entao nenhum aviso de novidade foi conferido de
  ponta a ponta; a faixa de tela segue pedido do dono; nenhum `gradle` nem `lint`; nenhum aparelho ou
  emulador -- `emulator-5556` nao foi enderecado; nenhuma consulta a `E:`/`CC_KEYS`, nem de existencia.
  `EsquemaBanco.VERSAO` continua **1** e o `AndroidManifest.xml` nao foi aberto (mesmas **13**
  `uses-permission`). Um commit local na `master`, sem push, sem etiqueta, sem release, sem
  `reset --hard` nem `git clean -fd`; repositorios vizinhos intocados.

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
sozinho) esta em `docs/00-alinhamento-produto-e-arquitetura.md`, secao 6.2. **Nota de 08/12/2026
(BUILD.md 10.21):** a fonte de rede deixou de ser ausente por padrao -- `OperacaoLocal` nasce com
`FonteClientesWifiDoRegistro`, que le as sessoes do proprio banco de cobertura. A alavanca continua
sem efeito na tela enquanto nao houver quem registre a varredura das estacoes em producao.
**Superado em 08/12/2026, segunda passada (BUILD.md 10.22):** passou a existir quem registre -- a
batida do turno (`ServicoTurnoLocal`) chama `baterLeituraRede` do `OperacaoLocal`, que ouve os
anuncios do segmento local numa janela curta num fio proprio ("eco-rede") e entrega o que ouviu a
`registrarEstacoesWifi`. A opcao Wi-Fi da tela deixou de estar desligada. Continua valido, e agora
nomeado na tela: o que se conta e o que o segmento anunciou, porque o Android nao expoe a lista de
clientes da rede a app comum (medido no `android.jar` das APIs 35 e 36); quando a escuta nao
acontece, a tela diz o motivo em vez de mostrar zero.

## Lote D2 a D6 do laudo e diretriz do Eco Validator (06/12/2026)

Origem: o laudo do Eco Validator de 06/12/2026
(`ferramentas/out/eco-validator-20261206/LAUDO-eco-validator-20261206.md`) deu
**BLOQUEADO** com achados D1 a D6. O D1 (pacote 1.0.0 publicado que nao abre) e
superficie do Release Builder e ficou fora; os outros cinco entraram no lote
`84675e1` (19 arquivos, +643/-45, pai `1d031fe`). `EsquemaBanco.VERSAO`
continua **1** e o `AndroidManifest.xml` nao foi tocado: as mesmas **13**
`uses-permission`.

- **D3** -- a tela de operacao (`exported=false`) nao tinha chamador de produto.
  A `TelaCobertura` ganhou o botao "Operacao do caixa" (marcador
  `eco:navegacao:operacao`) por intent interno; a navegacao vale nos dois
  sentidos. Efeito colateral do laudo fecha junto: o `ServicoTurnoLocal`, que
  faz a batida do canal, so era iniciado pelo `onResume` daquela tela e volta a
  ter quem o inicie.
- **D6/D4** -- a versao do esquema passou a ter fonte unica: `EcoBanco` delega
  nome e numero a `EsquemaBanco`, e o banco separado (`eco_cobertura.db`) nomeia
  a propria `VERSAO = 3`. A subida (`SubidaDeEsquema`) aplica apenas ordens
  idempotentes, nunca lanca e deixa o diagnostico em `EcoBanco.falhaDeSubida()`,
  que o painel mostra; a descida preserva os dados e nomeia o motivo em vez de
  derrubar o app em ciclo. A mina do E12 do laudo (subir sem migracao = FATAL em
  toda abertura) deixa de existir por construcao.
- **D2** -- no AVD API 33 o `KeyFactory` nao conhece Ed25519 e o canal morria
  mudo. `ChaveDoCanal.estado()` nomeia os cinco estados (pronta, ausente, fora do
  base64, invalida, aparelho sem Ed25519 nativo) e a linha
  `eco:cobertura:canal` mostra o motivo. A escolha de `minSdk`, Conscrypt, Tink
  ou piso declarado continua do dono, registrada em
  [01-canal-de-atualizacao-gateway.md](01-canal-de-atualizacao-gateway.md), com
  bloco datado: nada disso entrou nesta onda.
- **D5** -- "ligado" era so variavel de processo. A vontade do operador virou
  linha de `config` (`leitura_bluetooth_desejada`) e `PoliticaDeLeituraBluetooth`
  decide nas duas telas: iniciar, parar, ou aguardar o toque quando a permissao
  foi revogada pela plataforma. Pausa pedida continua valendo; sem permissao o
  app nao pede sozinho.

Provas do lote na arvore congelada: os tres instrumentos de bancada com a linha
viva registrada na secao "Verificacoes mais recentes" (`438` testes, `101 | 0`,
`30 | 0`, `147 | 0` e variantes `26/9/10/10`), os dois casos novos da cartilha de
aparelho compilados pelo Gradle (exit 0, sem execucao em emulador nesta rodada),
higiene conferida nos 19 arquivos (CR=0, sem BOM, sem U+FFFD, Java so ASCII,
`git diff --check` limpo) e isolamento mantido: vizinhos com `git status`
vazio, nada em `E:`, `emulator-5556` nao enderecado, Railway/WSL/Docker
intocados. O lote e a diretriz ja estavam no remoto quando este registro foi
medido (`0 / 0`); este registro sobe num commit so de docs.

Diretriz permanente em `13ed9e1`: `.github/instructions/eco-validator.instructions.md`
novo (premissa E2E somente leitura, fluxo obrigatorio de loja a limpeza e
vereditos) e ponteiro de quatro linhas em
`.github/instructions/eco.instructions.md`. O repo nao tem `AGENTS.md`; o
diretorio de instrucoes e a superficie de referencia da oficina.

Residuos declarados: a cartilha de aparelho nao foi executada em emulador nesta
rodada; o D1 segue com o Release Builder; e o ponteiro que este documento
carregava (`8ae1c91` e `423 testes`) e fechado por esta secao, sem reescrever os
registros datados anteriores.

## Trilha React (ionic/) e meta de 30/12/2026

Em 06/12/2026 o usuario registrou como meta desta oficina preparar e evoluir a
distribuicao do CaraCore Eco com React (`ionic/`) ate 30/12/2026, mantendo o
produto como codigo aberto e ferramenta promocional da Cara Core Informatica,
sem misturar conta pessoal e sem colidir o `versionCode` com o app Java `1.0.2`
(codigo 3). Este bloco e registro e plano: nenhum pacote foi gerado, nada foi
publicado e nenhum arquivo de codigo, `dist/` ou assinatura foi alterado nesta
rodada. O [plano de fechamento](06-plano-fechamento.md) continua sendo o da
jornada local; esta trilha e a distribuicao da interface React.

### Mapa medido (somente leitura, arvore de `65d3445`)

- **Pilha** -- `ionic/` usa Vite 6, React 18.3.1, Ionic React 8 e Capacitor 7,
  com Node >= 20. Scripts: `dev` (porta 8100), `build` (`tsc --noEmit` mais
  `vite build`) e `cap:android:sync` (build mais `cap sync android`).
- **Identidade** -- `capacitor.config.ts` e `ionic/android/app/build.gradle`
  usam `appId` e `applicationId` `br.com.caracore.eco`, o mesmo do app Java
  (`android/build.gradle:51`). Os dois pacotes nao convivem no aparelho:
  instalar um substitui o outro, e a atualizacao so e limpa quando a assinatura
  e a mesma. Hoje os dois declaram `versionCode 3` e `versionName "1.0.2"`; o
  release React precisa de codigo >= 4, e o `ionic/README.md:53` ainda afirma
  "acima da versao publicada 1.0.1", frase que sobe junto com o bump.
- **Assinatura** -- `ionic/android/app/build.gradle` le
  `../../android/keystore.properties` somente com `-PecoAssinarRelease=true` e
  recusa campo vazio. Nenhuma chave foi lida nem tocada nesta rodada; a
  custodia continua com o Release Builder.
- **Motor compartilhado** -- o modulo React aponta
  `sourceSets.main.java.srcDir ../../android/src/main/java` com uma lista de
  `include` (MainActivity, parte de `aparelho/`, `dados/*`, `dominio/*`).
  Medido: `compileDebugJavaWithJavac --offline` saiu 0 e gerou 190 classes,
  incluindo `TelaCobertura`, `TelaOperacaoLocal`, `ServicoTurnoLocal`,
  `BancoSessoesCobertura` e `ConferenciaDoCanal`, que nao estao no `include`.
  O `-sourcepath` do Gradle deixa o `javac` compilar por referencia: a lista
  limita a entrada, nao o que compila. Consequencia pratica: o APK React carrega
  tambem as telas e servicos Java que o manifesto dele nao declara.
- **Testes** -- `testDebugUnitTest --offline` saiu 0: `BUILD SUCCESSFUL` em
  35 s, 439 testes em 31 classes, zero falha e zero pulo. Desses, 252 sao das
  classes de `dominio/` e 1 e o `ExampleUnitTest` gerado pelo Capacitor; o
  restante vem de `atualizacao/`, `dados/` e `comum/`, que tambem entram por
  referencia. O ambiente nao exporta `ANDROID_HOME`; a tarefa precisa de
  `ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"`, como no app Java.
- **Manifesto** -- as 13 permissoes sao identicas as do app Java (conferidas por
  bloco, porque `BLUETOOTH_SCAN` ocupa duas linhas) e os SDKs batem (24/35/35).
  A diferenca esta nos componentes: o Java declara `TelaCobertura` (LAUNCHER),
  `TelaOperacaoLocal` e `ServicoTurnoLocal`; o React declara apenas
  `MainActivity` (BridgeActivity, `singleTask`), `ServicoLeituraBluetooth`
  (`connectedDevice`) e o FileProvider. O canal de atualizacao nao roda na
  trilha React: `ServicoTurnoLocal` e quem chama
  `EcoAplicacao.conferenciaDoCanal()`, e sem ele a cadencia e o estado da chave
  (D2) nao tem superficie. O fluxo de instalacao (`IntentDeInstalacao`) tambem
  nao esta exposto.
- **Tela** -- `App.tsx` e uma tela so: fonte Bluetooth/Wi-Fi, periodo
  DIA/SEMANA/MES, iniciar/pausar leitura Bluetooth, tres cartoes de indicadores,
  serie do periodo, painel de transparencia e atualizacao a cada 30 s. O plugin
  `EcoCoverage` expoe `getDashboard`, `refresh`, `setSource` e
  `setBluetoothActive` sobre `OperacaoLocal`, sem copiar calculo de dominio.
  No navegador a tela declara que a leitura real so existe no aplicativo
  Android e nao simula dados.
- **Bundle** -- `ionic/dist/` e `ionic/android/app/src/main/assets/public/` sao
  ignorados pelo git (`ionic/.gitignore:2`, `ionic/android/.gitignore:96`) e
  nascem do `cap sync`. Medido: os oito arquivos de `assets/` sao byte-identicos
  entre os dois lados (sha256 iguais, `index.html` tambem), entao o bundle
  embarcado acompanha o `dist` do build de 03/12/2026. O APK debug existente
  (`ionic/android/app/build/outputs/apk/debug/app-debug.apk`, 4.655.162 B,
  30/11/2026 22:35) e anterior ao lote D2 a D6 e nao foi reconstruido.

### O que falta para empacotar e validar o React

1. Decisoes do dono: (a) `versionCode` e `versionName` do primeiro pacote React
   (>= 4) e se ele atualiza o Java 1.0.2 na mesma assinatura ou estreia com
   `applicationId` proprio; (b) se o canal de atualizacao entra na trilha React
   (declarar `ServicoTurnoLocal` e dar superficie ao estado da chave) ou se a
   trilha sai sem canal, com a limitacao escrita; (c) se a tela secundaria Java
   de operacao continua existindo fora da tela unica do React.
2. Lote de codigo, depois das decisoes: bump de versao nos dois lados, ajuste do
   `ionic/README.md:53`, manifesto conforme (b) e remocao ou declaracao das
   classes que o `-sourcepath` embarca sem manifesto.
3. Pacote: `npm run cap:android:sync`,
   `assembleRelease -PecoAssinarRelease=true`, conferencia de certificado,
   `versionCode`, SHA-256 e tamanho; `install -r` sobre o Java 1.0.2 quando (a)
   mandar atualizar em vez de coexistir.
4. Validacao em aparelho: WebView (fontes, `env(safe-area-inset-*)`), permissao
   Bluetooth antes e depois da API 31, iniciar/pausar/retomar com persistencia
   depois de `force-stop`, leitura de cobertura comparada com a tela Java,
   telas compacta/media/tablet em retrato e paisagem, escala de fonte, bateria
   e segundo plano. Wi-Fi ambiental continua sem fonte autorizada, como no app
   Java.
5. Inspecao ponta a ponta: a trilha React entra no fluxo do Eco Validator quando
   existir pacote assinado; ate la o fluxo so cobre o app Java.

### Proposta de sequencia ate 30/12/2026

Sujeita ao dono; cada passo e pedido proprio, sem publicacao automatica:

1. 08/12 a 12/12: decisoes (a) a (c) e lote de versao/manifesto/README.
2. 15/12 a 22/12: `cap sync`, release local assinado e `install -r` em aparelho
   dedicado, com certificado e SHA-256 medidos.
3. 23/12 a 30/12: matriz de telas e de leitura, correcoes que ela apontar e o
   veredito do Eco Validator sobre o pacote React. Publicacao continua exigindo
   pedido explicito, como na restricao de continuidade.

Residuos: nada foi escrito em `dist/`, `assets/public` ou
`android/keystore.properties`; nenhum emulador ou aparelho foi usado; o build
desta rodada foi so de compilacao e testes de JVM. As medicoes acima sao da
arvore de `65d3445`, e este registro entra so em `docs/04`.

## Lote 1.0.3 (08/12/2026): cascata do tema, empacotador canonico e bancos por versao

Ponta anterior `d08194d`, sobre os achados D1 a D5 do laudo independente de
06/12/2026 (`ferramentas/out/eco-validator-20261206/LAUDO-eco-validator-20261206.md`).
Tres arquivos de build/fonte tocados: `ionic/src/main.tsx:18-19` (ordem das
folhas de estilo), `android/build.gradle:56-58` (legado volta a 3/`1.0.2`) e
`ionic/android/app/build.gradle:25-28` (comentario do canonico). Documentacao:
`ionic/README.md`, `BUILD.md` (secao 10.19) e esta. Nenhuma linha de Java, SQL
ou `vite.config.ts` mudou, nenhum release assinado foi gerado, nenhuma chave
oficial foi lida.

**O que se mediu, com numero.** `npm test` web 23/23 sem pulo. `testDebugUnitTest`
executado sem cache (`--no-build-cache --rerun-tasks`): 441 testes em 31 classes no
modulo React/Android e 440 em 30 classes no nativo, zero falhas/erros/pulos. Os dois
`assembleDebug` verdes. Bundle `ionic/dist/` = 486.488 B em 11 arquivos (JS principal
`assets/index-DtEpJEf1.js` 417.224 B, CSS `assets/index-CFzK-M5p.css` 40.830 B). APK
React em disco: 4.376.334 B, SHA-256
`44333e9418a0c47b511915e65a9b82e04cbfaf4b81b5fd1f927a324c9362cc82`, `aapt2` le
`1.0.3`/codigo 4, `apksigner` da `Verifies` com v2 `true`, v1 `false` e certificado
`Android Debug`. APK nativo em disco: 328.527 B, SHA-256
`32eff35b2ecf42c4ad439d6bd6eae31ae58277bb4c856e40f075ab09b0ee8067`, `1.0.2`/codigo 3.
Contra o pacote registrado na secao D5 do `ionic/README.md` (4.375.824 B, `fe127b78...`):
455 entradas nos dois, 19 diferentes, todas renomeio de hash de asset mais o
`index.html` que os aponta; os 510 bytes de diferenca sao de compressao, nao de
codigo. Os hashes antigos continuam validos para os builds que descrevem.

**Cascata (D1).** Ate aqui o tema era importado antes das sete folhas do Ionic, e o
Vite escreve CSS na ordem do grafo de importacoes: no arquivo gerado,
`--ion-color-primary: #0054e9` aparecia no deslocamento 6 e o `#104050` do Eco depois,
portanto o azul do framework vencia. Com a ordem invertida, as duas declaracoes seguem
no mesmo seletor `:root` e a do Eco e a ultima, entao e a que o navegador aplica. A
prova fica no CSS do bundle, nao no `index.html` (535 B, uma folha so).

**Empacotador canonico (D3).** Em `d08194d` os dois `build.gradle` declaravam codigo 4:
a colisao era real, mas o numero do laudo (React em 5) nao era o da arvore. Ficou assim,
lido nos proprios pacotes:

| Artefato | `versionName` | `versionCode` | Estado |
| --- | --- | ---: | --- |
| `dist/caracore-eco-1.0.0.apk` | 1.0.0 | 1 | publicado |
| `dist/caracore-eco-1.0.1.apk` | 1.0.1 | 2 | publicado, versao anterior |
| `dist/caracore-eco-1.0.3.apk` | 1.0.3 | 4 | publicado, Latest (`v1.0.3`, 08/12/2026) |
| `android/build/outputs/apk/release/caracore-eco-release.apk` | 1.0.2 | 3 | assinado, so no disco |
| `android/build.gradle` (legado) | 1.0.2 | 3 | igual ao pacote 1.0.2 |
| `dist/caracore-eco-1.0.4.apk` | 1.0.4 | 5 | publicado, versao anterior (`v1.0.4`, 09/12/2026) |
| `dist/caracore-eco-1.0.5.apk` | 1.0.5 | 6 | publicado, versao anterior (`v1.0.5`, 09/12/2026) |
| `ionic/android/app/build.gradle` | 1.0.6 | 7 | **canonico do ciclo** (09/12/2026) |
| proximo codigo livre | -- | 8 | -- |

Regra: o dono do ciclo e `ionic/android/`; o modulo legado mantem o numero do pacote que
entregou, porque `applicationId` e assinatura sao os mesmos e codigo igual faz um pacote
substituir o outro. `versionName "1.0.4"` ou 1.0.5 nao existia no repositorio
**(vencido em 09/12/2026: o modulo React passou a `1.0.4`/codigo 5 e o proximo codigo livre
a 6; o pacote nao esta publicado -- ver BUILD.md 10.23; e foi publicado no mesmo dia como
`v1.0.4`, 3.411.536 bytes e SHA-256 `ddc487c0…0b4c3` -- ver BUILD.md 10.24)** **(Vencido no mesmo dia: o modulo React passou a `1.0.5`/codigo 6; o pacote foi assinado e publicado como `v1.0.5`, 3.413.956 bytes e SHA-256 `eda0e7db…8b4a46c` -- ver BUILD.md 10.26; a Central passou a servir a 1.0.5.)** **(Vencido no mesmo dia, segunda vez: o modulo React passou a `1.0.6`/codigo 7; o pacote foi assinado e publicado como `v1.0.6`, 3.417.188 bytes e SHA-256 `57a04d27...992c6b03` -- ver BUILD.md 10.34; a Central segue servindo a 1.0.5 e o canal `latest.json` segue 404 nesta rodada, com o payload pronto fora do git.)**. A vitrine nao foi tocada. A vitrine ja esta
na **1.0.3**: em 08/12 a ficha aponta para `1.0.3`/codigo 4 (3.388.829 bytes, SHA-256
`12608f4bc73e2346040c5b07ec799145ea8fcfa27969fd98512c18256f03c9f4`), a `1.0.1` segue listada
como versao anterior e o aviso da proxima versao esta em 30/12/2026. Medido sem alterar pagina
nenhuma: a release publica `v1.0.3` nao e rascunho e o asset traz esse digest;
`https://download.caracore.com.br/eco/` devolve 200 com o mesmo `Content-Length`; a ficha deste
repo (`docs/index.html`) subiu no commit `9dcaa4b`. A loja em `caracore-loja` e superficie do
Release Builder: lida para conferir, nao alterada. O
`ionic/app/src/pages/SettingsPage.tsx:518` citado no laudo
**nao existe** nesta arvore, e nao ha literal de versao em tela. Corrigido em 08/12:
`grep -rn "1\.0\." ionic/src` devolve **zero** linhas na arvore de `cf9bbd8`; a redacao
anterior citava `src/i18n/native.ts:70,75` como resultado dessa busca. As duas linhas
existem e sao as expressoes que interpretam o texto de versao vindo da ponte, mas nenhuma
delas contem `1.0.`, entao a busca nao as encontra. Zero ocorrencias e o que sustenta a
conclusao do paragrafo. A versao exibida no aparelho vem do pacote
(`FonteDeVersaoDoAparelho.java:87`, `PackageInfo.versionName`).

**Bancos por versao (D5), lido dentro do pacote.** Procura do nome do arquivo no
`classes.dex` de cada APK, nao leitura de codigo:

| Pacote | `caracore_eco.db` | `eco_cobertura.db` | `BancoSessoesCobertura` |
| --- | --- | --- | --- |
| 1.0.0 publicado | sim | nao | nao |
| 1.0.1 publicada | sim | nao | nao |
| 1.0.2 assinada (disco) | sim | sim | sim |
| 1.0.3 React (disco, debug) | sim | sim | sim |
| 1.0.3 publicada (Latest, `v1.0.3`) | sim | sim | sim |

Quem tem a 1.0.1 instalada tem **um** banco (`caracore_eco.db`, `EsquemaBanco.java:39`,
`VERSAO = 1` em `:42`, apelido em `EcoBanco.java:52,55`). O `eco_cobertura.db` nasce com
o codigo que declara `BancoSessoesCobertura` (`VERSAO = 3` ate 07/12/2026, em
`BancoSessoesCobertura.java:18`; `VERSAO = 4` em `:19` desde 08/12/2026, BUILD.md 10.21,
nome em `:21` no codigo antigo e em `:22` no de hoje) na primeira abertura do pacote que o
contem. A expectativa de "dois bancos"
vale da 1.0.2 para cima, nao para a 1.0.1; os destinos 1 e 3 continuam sendo os medidos no
roteiro D4 do `ionic/README.md` (passos 3 a 7), onde a ordem e medir a origem em vez de
presumir. A ultima linha da tabela e de 08/12 e foi medida no pacote publicado, nao deduzida:
`dist/caracore-eco-1.0.3.apk` tem 3.388.829 bytes e os tres nomes acima aparecem nos
`classes.dex` dele (7.292.196 bytes somados).

**Metodo efetivo (o que o dono perguntou).** Comparacao das entradas e dos dex dos APKs
no disco, fonte atual e os ensaios ja registrados em `ionic/README.md`. **Nao** houve
upgrade executado 1.0.1 -> 1.0.3 com a chave oficial: no AVD `eco-rel-33` o
`adb install -r` foi recusado (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`, `Failed to finalize
session`, `versionsCode ... signatures do not match`) porque a base era oficial e o
candidato, debug. A escuta na porta 18101 vista durante as medicoes nao pertencia a este
repositorio (`tools/desktop-launcher.mjs` nao existe aqui) e o processo ja tinha encerrado
quando foi consultado. A perna oficial do upgrade continua `NAO EXECUTADO`, com roteiro no
D4 do `ionic/README.md` e dono (Release Builder).

## Consolidacao pre-bancada (11/12/2026): o fechado, o que espera bancada e a regua de 30/12

Ordem do dono: revisar residuos antes da prova em aparelho fisico, alinhar este
status e o `BUILD.md` ao marco de 30/12/2026 e rodar os sete portoes com um
commit local. Codigo de referencia: `54b404f`, pai do commit que carrega este
registro. Nada foi publicado, nenhuma etiqueta foi criada e nenhum aparelho,
emulador ou chave foi usado nesta rodada.

### Residuos medidos

- `ProjetorRadios` e `GuardaDeRedeDoFluxoLocalTest` compilam com
  `javac --release 8 -Xlint:all` sem aviso de codigo (so os avisos de opcao
  `source/target 8`); nenhum ajuste neles.
- O residuo real era de instrumento: `ferramentas/ProvaCanalAtualizacao.java` le
  `docs/index.html`, `dist/README.md`,
  `ferramentas/exemplos/latest.exemplo.json` e `dist/` por caminho relativo,
  mas `ferramentas/validar-canal-atualizacao.bat` so mandava chamar da raiz em
  comentario. Chamado de `ferramentas/`, o portao dava 21 falhas falsas
  (BUILD.md secao 10.41). O script agora faz `cd /d "%~dp0.."` logo apos o
  `setlocal` -- insercao pura de 3 linhas, LF e ASCII preservados, sha256
  `b519122c...ada6a` -- e a prova foi feita nas duas posicoes: 232 verificacoes
  em 6 blocos, zero falhas, chamado de `ferramentas/` e da raiz.

### Placar dos sete portoes, na arvore do lote (11/12/2026, 11:07-11:13)

| instrumento | resultado |
| --- | --- |
| `rodar-testes-unitarios.bat` | `OK (787 tests)` |
| `validar-esquema.bat` | 37 provas, zero falhas |
| `validar-camada-dados.bat` | `545 \| 892` remessas/ordens e `116 \| 0` verificacoes |
| `validar-canal-atualizacao.bat` | 232 em 6 blocos (30/147/26/9/10/10), zero falhas, da raiz e de `ferramentas/` |
| `npm test` | 95 de 95, zero falha |
| `npm run build` | `built in 4.41s`, bundle `index-D2bUJABO.js` 458,60 kB |
| Gradle `unitTestCoverage` (`--rerun-tasks`) | `BUILD SUCCESSFUL in 40s`, 787 testes em 54 classes, zero falha/erro/pulo; LINE 5.930/6.796 = 87,26%; BRANCH 2.958/3.770 = 78,46% (dentro da faixa 2.956-2.959); INSTRUCTION 84,70%; CLASS 176/180 |

Os numeros de teste, linha e instrucao sao identicos aos do controle de 10.43:
o unico arquivo de codigo do lote e o `.bat`, que nenhum desses instrumentos
consome. Os logs estao em `ferramentas/out/gate-j3-11-12/`, e o congelado
(`sha256sum -c`) seguia OK depois do ultimo portao.

### O que ja esta fechado no codigo

- A guarda de rede da RN-007 (BUILD.md 10.43) roda em toda cartilha e em todo
  Gradle.
- O portao do canal funciona de qualquer diretorio, provado nas duas posicoes.
- Os sete instrumentos acima fecham verdes na arvore deste registro.
- Os 37 testes instrumentados passaram em 05/12/2026 no emulador isolado
  `eco-qa-33` (API 33), como registra o
  [checklist de homologacao](09-checklist-homologacao-2026-12-10.md).

### O que depende de bancada fisica, aparelho e assinatura sob custodia

- HF-01 a HF-14 do [checklist](09-checklist-homologacao-2026-12-10.md) seguem
  `NAO EXECUTADO`: exigem aparelho.
- O unico pacote 1.0.7/codigo 8 assinado em disco precede a ponta atual (o
  checklist media tres commits de atraso em 10/12); reempacotar do SHA que sera
  homologado.
- A chave de assinatura e o `latest.json` sao do Release Builder/dono; o upgrade
  oficial 1.0.1 -> 1.0.7 segue `NAO EXECUTADO`.
- Testes instrumentados em aparelho real e Wi-Fi com fonte autorizada continuam
  pendentes (pendencias 6 e 7 acima).

### Criterios objetivos do marco de 30/12/2026 (trilha React)

O marco esta cumprido quando, nesta ordem e com cada passo como pedido proprio:

1. **Decisoes (a) a (c)** fechadas pelo dono. A (a) ja esta no codigo:
   `ionic/android/app/build.gradle:27-28` declara `versionCode 8`/`1.0.7`
   (commit `e86e17f`). A (b), canal na trilha React, e a (c), telas Java
   secundarias, seguem abertas.
2. **Lote de codigo** depois das decisoes: manifesto conforme a (b), ajuste de
   `ionic/README.md:53` e destino declarado das classes que o `-sourcepath`
   embarca sem manifesto.
3. **Pacote local assinado** a partir de SHA medido: `cap:android:sync`,
   `assembleRelease -PecoAssinarRelease=true`, com certificado, `versionName`,
   `versionCode`, SHA-256 e tamanho medidos e `apksigner` dizendo `Verifies`.
4. **`install -r`** provado no aparelho dedicado, ou registrado `NAO EXECUTADO`
   com o motivo.
5. **HF-01 a HF-14** executados com veredito por caso, nao com impressao geral.
6. **Sete portoes verdes no SHA do pacote** -- os mesmos sete instrumentos, na
   arvore exata de onde o pacote saiu.
7. **O que sobrar nomeado com dono**, sem ser varrido para dentro do placar.

Publicacao, `latest.json` e release continuam exigindo pedido explicito, como
nas restricoes de continuidade; o marco nao publica nada por si.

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
   **Atendida em 11/12/2026 na parte automatizavel:** a guarda de arquitetura
   `GuardaDeRedeDoFluxoLocalTest` roda em toda execucao da cartilha e do Gradle e
   pina a fronteira de rede (ver BUILD.md secao 10.43); a execucao instrumentada em
   modo aviao continua historica (01/12/2026, AVD `eco-qa-33`) e a bancada fisica
   segue `NAO EXECUTADO`.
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
8. Em 10/12/2026 a linha 1.0.6/1.0.7 foi auditada de ponta a ponta e o resultado
   esta em [09-checklist-homologacao-2026-12-10.md](09-checklist-homologacao-2026-12-10.md):
   placar das sete portas locais, o que o eixo pt-BR ja cobre em navegacao/grafico/
   persistencia, os 14 casos HF para a sessao com aparelho e as cinco sondas de
   falha segura do assinador. A lauda se anota ali; o veredito volta aqui com data
   e SHA do pacote ensaiado.

## Restrições de continuidade

- Preservar o esquema v1 do `caracore_eco.db` (`EsquemaBanco.VERSAO = 1`) e nao
  migrar o arquivo da jornada anterior por engano; a jornada nova vive sozinha em
  `eco_cobertura.db`, versao 3 do `SQLiteOpenHelper` ate 07/12/2026 e versao 4 desde
  08/12/2026 (coluna `fonte` em `presenca_aberta`; BUILD.md 10.21).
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
