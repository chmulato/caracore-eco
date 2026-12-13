# Como compilar, provar e distribuir o CaraCore Eco

Esta é a metade técnica. O que o produto faz, em linguagem de loja, está no
[`README.md`](README.md); as decisões de arquitetura e o contrato da dupla
Gaspar + Eco estão em
[`docs/00-alinhamento-produto-e-arquitetura.md`](docs/00-alinhamento-produto-e-arquitetura.md);
o contrato do canal de atualização — manifesto assinado, verificação Ed25519 + SHA-256 e
abertura do instalador — está em
[`docs/01-canal-de-atualizacao-gateway.md`](docs/01-canal-de-atualizacao-gateway.md).

## 1. O que precisa estar instalado

| Ferramenta | Para quê | Como a casa confere |
| --- | --- | --- |
| JDK 17 (`javac`/`java` no PATH) | compilar domínio, camada de dados e cartilha de testes em Java 8 puro | os scripts avisam `[FALHA] nao encontrei o javac` e saem com 2 |
| JDK 15 ou mais novo, no mesmo JDK | o `Ed25519` da prova do canal (`KeyPairGenerator`/`Signature`) | `validar-canal-atualizacao.bat` avisa e sai com 2 quando o algoritmo não existe |
| `sqlite3.exe` (vem no Android SDK, em `platform-tools`) | abrir o banco de prova do esquema e da camada de dados | o script procura no PATH e depois em `%LOCALAPPDATA%\Android\Sdk\platform-tools` |
| JUnit 4 + `hamcrest-core` no cache local do Maven (`%USERPROFILE%\.m2\repository`) | rodar a cartilha sem Gradle | o script diz qual das duas jars faltou |
| Android SDK (platform 35) e dependências do Gradle | executar os testes Android unitários com JaCoCo | `android\gradlew.bat unitTestCoverage` falha explicitamente se SDK ou dependências não estiverem disponíveis |
| PowerShell 5.1 (já vem no Windows) | gerar as somas SHA-256 do pacote | `powershell -NoProfile -Command "(Get-Command Get-FileHash).Name"` |
| `android.jar` de qualquer platform do SDK (opcional) | compilar `aparelho/` contra o SDK, no passo `[2/3]` dos portões | sem ele a linha é `[pulou]` — não é falha nem aprovação |

Nada aqui pede internet durante a execução dos instrumentos: eles só leem o que
já está no disco. As jars do JUnit vêm de qualquer build Maven anterior da casa.
O comando Gradle de cobertura é separado: se o wrapper, o plugin JaCoCo ou as
dependências Android ainda não estiverem em cache, o Gradle poderá baixá-los dos
repositórios declarados em `android/settings.gradle`.

## 2. Os sete instrumentos, e o que cada um prova

Rode da raiz do repositório. Todos devolvem 0 quando passam; os portões da casa
usam 1 para promessa quebrada e 2 para ferramenta ausente. O Gradle usa seus
códigos de falha padrão.

| Comando | O que prova | Evidência registrada |
| --- | --- | --- |
| `ferramentas\compilar-e-rodar-bancada.bat` | o motor de histerese e a conta de tempo de residência, por replay escrito de trilha de RSSI (oscilação, silêncio, emenda, passante, duplicata, Little, disparos, equação 4.5, catálogo) | `verificacoes: 66 \| falhas: 0` → `PORTAO VERDE` |
| `ferramentas\rodar-testes-unitarios.bat` | JUnit 4 para domínio, dados, canal e comum; cada `*Test.java` é descoberto automaticamente. Veja a rastreabilidade entre regras e classes de teste em `docs/03-inventario-regras-negocio.md`. O runner é independente de Android SDK; também verifica retenção através de executor falso, sem alegar que substitui o SQLite real. | `OK (380 tests)` em 03/12/2026 (9,314 s) → `PORTAO VERDE` (a contagem inclui os testes atuais de domínio, dados, canal e comum; varia conforme novos casos entram) |
| `android\gradlew.bat unitTestCoverage` | executa `testDebugUnitTest` com JaCoCo e mede linhas e branches nas camadas de domínio, dados, atualização e comum. Só instrumenta a variante de teste `debug`, nunca o APK de produção. | Medição em 03/12/2026, na árvore `52484ce`, com `--rerun-tasks`: **80,47% de linhas** (3.717/4.619) e **70,93% de branches** (1.847/2.604), com 380 testes. A corrida anterior, na mesma árvore e sem forçar reexecução, deu 71,01% (1.849/2.604): o numerador de branch oscila cerca de 2 entre execuções e o de linha não. Substitui a linha de base de 01/12/2026 (80,02% e 70,73%, com 359 testes). HTML em `android\build\reports\jacoco\debugUnitTest\html\index.html`; XML em `android\build\reports\jacoco\debugUnitTest\report.xml`. |
| `ferramentas\validar-esquema.bat` | a ordem de organização do banco contra SQLite de verdade: 12 tabelas, 5 visões, índices, padrões, as guardas que barram entrada impossível e as contas que as telas fazem | `PORTAO VERDE - 33 provas no banco, zero falhas` (re-medido 11/12/2026 07:28 em `ferramentas\out\blindagem-11-12\esquema.log`, com `esquema v2 criado: 13 tabelas, 5 visoes, 15 indices` — a 13ª é a `sqlite_sequence` do SQLite; eram 26 provas com 11 tabelas, ver seção 10.39) |
| `ferramentas\validar-camada-dados.bat` | ida e volta da camada de dados: escrever um turno inteiro, fechar, reabrir a partir do arquivo e conferir cada conta, mais as guardas do banco valendo para a escrita do app. A lista de fontes inclui `comum\` porque este portão compila `ferramentas\*.java` inteiro, e o instrumento do canal lê as palavras do cartão — quem prova o cartão é a sessão 11 do portão do canal, não este | **`verificacoes: 96 \| falhas: 0` → `PORTÃO VERDE`** (medido 29/11/2026 à tarde em `ferramentas\out\gate-k\t10-camada-depois.log`, com as 15 verificações novas da seção 13 do instrumento — duas emendas na mesma visita, área trocada, ponto visto com a visita fechada e o replay de cada uma; eram `81 | 0` de manhã, no `t3-camada.log`; reconfirmado `96 | 0` às 14:09 na árvore congelada, no `t11-camada.log`, e uma terceira vez às 14:38 na árvore da etapa de empacotamento, no `t12-camada.log`) — as 6 causas de 28/11, o buraco de emenda e os três defeitos do caminho do arquivo achados por esta seção estão fechados; a régua continua valendo: **nada deve ser empacotado enquanto isso estiver vermelho** |
| `ferramentas\validar-canal-atualizacao.bat` | o canal de atualização de ponta a ponta, sem rede e sem a chave privada da casa (ela não existe nesta máquina): assinatura Ed25519 sobre os bytes recebidos, espelho aberto ignorado, guardas de campo com nome, portão de versão (downgrade), SHA-256 na pasta privada com descarte imediato, `SHA256SUMS.txt`, ordem de instalacao e cadência offline-first; a sessão 10, que confere se a loja da casa e o gateway apontam para o mesmo arquivo e se a vitrine diz a verdade sobre o que ainda não existe; a sessão 11, que compara as palavras do `ConviteDaCasa` com as da vitrine lida de `docs/index.html` da árvore — os dois endereços, os dois nomes longos, os dois rótulos, a data-alvo e a ausência dos vocabulários internos (12 asserções); e, desde 05/12/2026, as quatro corridas com a linha da chave em **variante** (`ferramentas\chave\`): a de exemplo, o texto colado errado, o base64 que não é chave e a linha zerada, cada uma numa cópia temporária do arquivo da chave — a árvore já traz a pública oficial colada desde 05/12/2026, e a asserção de abertura de cada corrida lê o arquivo real para conferir isso; a assinada por outra chave, o payload trocado por baixo da assinatura, a assinatura ausente ou virada e o `key_id` mentiroso continuam recusados, e a chave colada errado devolve "não dá para conferir" sem lançar. O transporte em si não passa por aqui: ele é conferido na cartilha JUnit da linha acima | `verificacoes: 30 \| falhas: 0` (ponte Android) + `verificacoes: 147 \| falhas: 0` (canal) + `verificacoes: 51 \| falhas: 0` (chave embutida, 25+8+9+9 nas quatro corridas) → `PORTAO VERDE`; medido 05/12/2026 na árvore congelada. Eram `132` em 03/12 (a contagem sobe com cada sessão nova). E `[ok] todo arquivo de aparelho\ compila contra o SDK` — o `[2/3]` hoje compila **16** arquivos de `aparelho\` (medido; a linha dizia cinco); é o ponto mais perto de um "build do APK" que existe sem projeto Gradle, e garante escrita, não pixel |
| `powershell -NoProfile -File ferramentas\gera-checksums.ps1` | a soma SHA-256 dos baixáveis de `dist/`, no formato do `sha256sum -c` | somado contra arquivos reais: `[ok] 1 arquivo(s)`; contra `dist/` de hoje: `[NADA]` com saída 1 |

### Testes instrumentados de interface e acessibilidade

`TelaOperacaoLocalInstrumentadoTest` inclui jornadas com Espresso e
Accessibility Test Framework (ATF): cadastro/entrada/saída, incluindo mensagens
de recusa, troca de período/fonte e retorno ao início. O ATF verifica os controles
acionados nessas jornadas; não é uma auditoria da tela inteira nem substitui
testes moderados com pessoas leigas.

Na navegação, **Início** reúne a operação e **Estatísticas** apresenta os
relatórios. Os botões ficam disponíveis durante a rolagem; Voltar no Android,
quando aberto o relatório, retorna ao início. A evolução detalhada por faixa
e as explicações técnicas podem ser abertas sem esconder a distribuição.

O relatório usa as últimas 24 horas no período diário e os períodos atuais
transcorridos na semana e no mês. A distribuição mostra média, mínimo, Q1,
mediana, Q3 e máximo: para Bluetooth são passagens por faixa; para Wi-Fi é o
pico de clientes por faixa. Os quartis usam interpolação R-7. Entram apenas
faixas completas com pelo menos uma amostra; uma amostra não garante coleta
contínua. No diário, cada faixa é uma hora completa da janela móvel; na semana
e no mês, dias parciais ficam fora. Sem faixas elegíveis, a distribuição fica
indisponível. Dados de sessões sem amostras Bluetooth não provam coleta e não
entram nessa distribuição.

**Use somente um emulador ou aparelho de testes dedicado**: o `@Before` dessa
classe apaga os dados de visitas e tags do aplicativo, mas isso não limpa
resíduo de rodadas anteriores nem de outros instrumentos. A execução de
`connectedDebugAndroidTest` pode atingir todos os aparelhos conectados; prefira
selecionar explicitamente o dispositivo isolado. Compile os dois APKs com
`android\gradlew.bat assembleDebug assembleDebugAndroidTest` e instale-os no
dispositivo escolhido. Antes de rodar a classe de tela, pare o processo e zere os
dados do aplicativo. Depois execute, substituindo `<serial-isolado>`:

```powershell
$serial = '<serial-isolado>'
adb -s $serial install -r android\build\outputs\apk\debug\caracore-eco-debug.apk
adb -s $serial install -r android\build\outputs\apk\androidTest\debug\caracore-eco-debug-androidTest.apk
adb -s $serial shell am force-stop br.com.caracore.eco
adb -s $serial shell pm clear br.com.caracore.eco
adb -s $serial shell am instrument -w -r -e class br.com.caracore.eco.aparelho.TelaOperacaoLocalInstrumentadoTest br.com.caracore.eco.test/androidx.test.runner.AndroidJUnitRunner
```

Confira `OK` e a contagem no resultado da instrumentação: o código de saída
do `adb` sozinho não comprova que os testes passaram. Uma classe por vez, com
`am force-stop` entre elas, para o resultado de cada arquivo sair separadamente.

Reexecutado em **05/12/2026** no AVD isolado `eco-qa-33` (API 33, serial `emulator-5554`,
nome conferido com `adb emu avd name`), na árvore `8ae1c91` (código `d4e9f7d`, intacto):
`BancoSessoesCoberturaInstrumentadoTest` `OK (7 tests)` em 2,327 s,
`EcoBancoInstrumentadoTest` `OK (12 tests)` em 1,889 s, `OperacaoLocalInstrumentadoTest`
`OK (4 tests)` em 1,324 s e `TelaOperacaoLocalInstrumentadoTest` `OK (14 tests)` em 92,526 s
— 37 testes, zero falhas. Uma classe por vez, com `am force-stop` entre elas e `pm clear`
antes da classe de tela. Saídas em `%TEMP%\eco-r1-instrumentado.log` e nos três logs
`%TEMP%\eco-r1-<classe>.log`. No diretório do aplicativo, lido com `run-as
br.com.caracore.eco`, ficaram `caracore_eco.db` (`PRAGMA user_version` 1) e
`eco_cobertura.db` (`PRAGMA user_version` 3), sem nenhum `eco-teste-*.db` sobrando. O
emulador foi encerrado (`adb emu kill`) e o servidor `adb` derrubado (`adb kill-server`).

O parágrafo acima era memória de sessão: o laudo de homologação mediu que nenhum dos seis
`%TEMP%\eco-r1-*.log` tem linha com `run-as`, `user_version`, `emu kill` ou `kill-server`
(ressalva `H1`). A prova de ambiente foi reproduzida pelo auditor no mesmo AVD e passou a estar
registrada, com os comandos e as somas dos dois bancos copiados, no item "Prova de ambiente da
`R1` dentro da arvore" de
[docs/04-status-e-continuidade.md](docs/04-status-e-continuidade.md): `caracore_eco.db` 155.648 B
com `user_version` **1** e `eco_cobertura.db` 45.056 B com **3**, lidos no cabeçalho SQLite (offset
60) sem abrir o banco, e **0** arquivos `eco-teste-*.db`.

A nota anterior, datada de **03/12/2026** na árvore `52484ce`, ficou sem artefato para a
classe de cobertura: a única execução dela gravada em disco até então deu `Tests run: 5,
Failures: 5` (`%TEMP%\eco-valid-52484ce\v6-instru-cobertura.log`) porque o banco nascia no
diretório do pacote de teste, e o `7` de `OK (7 tests)` era contagem de método no arquivo, não
veredito de execução. O registro dessa correção está na ressalva `R1` de
[docs/04-status-e-continuidade.md](docs/04-status-e-continuidade.md). A classe de cobertura
agora usa `getTargetContext()`, o contexto do aplicativo: com `getContext()` o banco ia para o
diretório do pacote de teste e a prova deixava de exercer o caminho que `OperacaoLocal` abre no
aparelho.

Reexecutado em **29/11/2026, 13:15–13:16 local**, na árvore que fecha a regra D6 do buraco de emenda
([docs/00, seção 13.21](docs/00-alinhamento-produto-e-arquitetura.md)): camada `81 | 0`, esquema
`26 provas / zero falhas`, canal `132 | 0` (reconfirmado às 13:16:58, depois de um comentário ASCII
corrigido em `ProvaCamadaDados.java`), unitários `OK (234 tests)`, bancada `66 | 0` — cinco verdes,
saída 0 em cada um. Os logs ficam em `ferramentas\out\gate-k\t8-<instrumento>.log`. O
`gera-checksums.ps1` **não** foi reexecutado nesta rodada: empacotamento é frente do Release Builder.

Reexecutado de novo em **29/11/2026, 14:07–14:10 local**, agora na árvore da rodada composta
([docs/00, seção 13.22](docs/00-alinhamento-produto-e-arquitetura.md)). A lista de congelados é o
lote: **11** caminhos — 7 `.java` (os 4 de `android/src/main`, a cartilha do domínio,
`ExecutorSqlite3.java` e `ProvaCamadaDados.java`) e 4 `.md` — pinados em
`ferramentas\out\gate-k\t11-congelado.sha256` antes do disparo e conferidos **11/11 `OK`** depois das
cinco corridas, com saída 0 em cada uma. Placar: camada `verificacoes: 96 | falhas: 0`
(`t11-camada.log`), esquema `26 provas / zero falhas` (`t11-esquema.log`), canal `132 | 0` com
`[ok] todo arquivo de aparelho\ compila contra o SDK` (`t11-canal.log`), unitários `OK (239 tests)` em
`Time: 7,704` (`t11-unitarios.log`) e bancada `66 | 0` (`t11-bancada.log`) — os cinco logs em
`ferramentas\out\gate-k\`. O `gera-checksums.ps1` **não** entrou, e nenhum `.apk` foi gerado.

Quando um deles fica vermelho:

- **bancada / unitários** — leia a linha com o nome do caso. O domínio não tem
  Android, não tem tela e não tem thread: uma falha aqui é conta errada, não
  ambiente.
- **esquema** — leia a linha `[FALHA]` e o log em `out\esquema\prova.log`. Uma
  linha de `FOREIGN KEY constraint failed` em `out\esquema\prova-aviso.log` é
  **esperada** (é a recusa que a própria prova enfiou) e não conta como falha.
- **camada de dados** — as 7 falhas medidas em 28/11/2026 **não** eram uma causa só, e foram
  fechadas uma a uma em 29/11/2026 (`81 verificações / 0 falhas`): duas remessas barradas por
  `FOREIGN KEY constraint failed` (sessões 3 e 6) → transação por remessa no `ExecutorSqlite3`
  e `vincular()` escrevendo o `rowid` certo; um `Parse error: no such column: S1` (o `id`
  era interpolado como literal SQL, sem aspa) → `EsquemaBanco.texto(...)`; uma visita que
  voltava `EM_CURSO` na memória e `AGUARDANDO_CONFIRMACAO` no arquivo (sessão 6) → a
  recomposição registra as ids de todas as linhas, não só das adotadas; o alerta reconhecido
  que continuava na lista de abertos (sessão 7); a média de `INVALIDA` que voltava nula
  (sessão 9); um `NullPointerException` no teste de fuso (sessão 11); e a equação 4.5 aberta
  nos segundos da emenda → **regra D6** (`docs/00` seção 13.21), que cobra o buraco entre a
  saída retractada e a reafirmação como tempo cego da visita, no caminho ao vivo e no replay.
  A régua não mudou: **nada é empacotado com isto aberto**. O banco de prova fica em
  `out\camada\prova-camada.db` e pode ser aberto.
- **canal** — uma falha aqui fecha a liberação: nada de canal aberto, etiqueta,
  release ou pacote. Leia a linha com o campo nomeado (`payload`, `signature`,
  `sha256`, `apkUrl`…); o instrumento não tem caso que "aproveita o que deu".
- **checksums** — se reclamar de `*.apk`, é porque não há pacote ainda. O
  instrumento não inventa manifesto vazio de propósito: um `SHA256SUMS.txt` sem
  arquivo ao lado diria que existe.

## 3. O que existe no repositório

```
android/src/main/java/br/com/caracore/eco/dominio/   37 arquivos - a conta, sem Android (inclui as duas alavancas de avaliação, o raio de ação declarado e a linha de cobertura que monta a frase do painel)
android/src/main/java/br/com/caracore/eco/dados/      4 arquivos  - EsquemaBanco (DDL), Executor, ProjetorBanco, RecomposerBanco
android/src/main/java/br/com/caracore/eco/atualizacao/ 14 arquivos - manifesto, Ed25519, SHA-256, cadência, ordem de instalação, ficha da loja, cliente do canal com cache da última resposta e a decisão do aviso (`AvisoDeNovidade`)
android/src/main/java/br/com/caracore/eco/aparelho/   9 arquivos  - EcoBanco, IntentDeInstalacao, FaixaDeAviso, CartaoDeConvite, CartaoDeCobertura e os quatro da casca de 29/11: EcoAplicacao (dono do banco no processo), OperacaoLocal (o fio motor -> projetor -> arquivo -> recompositor), TelaOperacaoLocal (tres botoes e o painel) e ServicoTurnoLocal (o relogio de 30 s). Só compilam contra o SDK; nenhum widget executa na bancada
android/src/main/java/br/com/caracore/eco/sensor/     0 arquivos  - esqueleto vazio (onda 4)
android/src/main/java/br/com/caracore/eco/ui/         0 arquivos  - esqueleto vazio (onda 5)
android/src/main/java/br/com/caracore/eco/comum/      3 arquivos  - MarcaCaraCore (as palavras da marca num lugar só), RecusaConvite e ConviteDaCasa (o que o cartão do convite pode escrever sobre o Eco e sobre a linha CSO). Java puro, só `java.util`; não importa `atualizacao`, `dados` nem `dominio`
android/src/test/java/br/com/caracore/eco/dominio/    7 arquivos  - cartilha JUnit do domínio (140 testes: 18 do motor por replay, 22 das guardas de campo, 8 da sintonia de RSSI, 19 da linha de operação e 73 das alavancas, do raio e da linha de cobertura — 17 + 18 + 38)
android/src/test/java/br/com/caracore/eco/atualizacao/ 2 arquivos  - ClienteDeCanalTest (23 testes, servidor em 127.0.0.1) e AvisoDeNovidadeTest (32 testes, sem soquete)
android/src/test/java/br/com/caracore/eco/comum/      1 arquivo   - ConviteDaCasaTest (44 testes, sem soquete e sem `View`)
android/build.gradle  settings.gradle  gradle.properties  gradlew  gradlew.bat   - a casca do Gradle (29/11/2026): modulo unico raiz, AGP 8.7.3, compileSdk/targetSdk 35, minSdk 24, Java 8, zero dependencia externa e zero `signingConfig`
android/gradle/wrapper/ + keystore.properties.example   - o wrapper de 8.9 e o modelo de arquivo de assinatura de release (lido por ninguem nesta onda)
ferramentas/                                         12 arquivos  - os instrumentos acima e as provas de bancada
docs/                                                 6 arquivos  - alinhamento, canal, técnico, site, CNAME, .nojekyll
dist/                                                 1 arquivo   - o contrato do pacote
README.md  BUILD.md  LICENSE  .gitignore
```

Desde **29/11/2026** o projeto do celular existe: `android/build.gradle`,
`android/settings.gradle`, `gradle.properties`, wrapper (`gradlew`, `gradlew.bat`,
`gradle/wrapper/gradle-wrapper.jar` de 43.504 B apontando para o
`gradle-8.9-bin.zip` ja cacheado) e `android/src/main/AndroidManifest.xml`. Em
`res/` há **onze** arquivos (medido 29/11/2026 às 17:31 com
`find android/src/main/res -type f` = `11`): `values/strings.xml` e os **10 PNG** do ícone
do lançador (`mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png` e
`ic_launcher_round.png`), gerados do mascote da casa -- seção 10.8. `layout`, `xml` e
`mipmap-anydpi-v26` continuam criadas e **vazias** (o `find` de diretórios vazios devolve
as três) -- as telas de verdade são a onda 5.

Os cinco instrumentos de bancada continuam chamando `javac` direto, e isso é
escolha, não atalho: eles rodam sem SDK instalado, sem rede e sem o cache do
Gradle, e a cartilha JUnit deles é o que morde o domínio. O `gradlew` entrou
**além** deles, não **no lugar** deles -- ver a seção 4.

## 4. Compilar o APK hoje

**Dá compilar debug. Não dá publicar nada.** A casca do Gradle entrou em
29/11/2026 (seção 10.5); a rodada v1 está na seção 10.6. A compilação não prova
funcionamento no aparelho. Identidade: `br.com.caracore.eco`, `versionName 1.0.0`,
`versionCode 1`, `minSdkVersion 24`, `targetSdkVersion 35`, `compileSdk 35`
(AGP 8.7.3, Gradle 8.9, JDK 21), Java 8 no fonte e **nenhuma permissão pedida**.
O aplicativo não usa AndroidX; JUnit 4.13.2 é dependência apenas dos testes.

Na raiz do repositório, com o SDK da máquina apontado:

```bat
set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
cd android
gradlew.bat assembleDebug --no-daemon
```

O pacote sai em `android/build/outputs/apk/debug/caracore-eco-debug.apk`. Na
rodada v1 de 29/11 ele tem **134.139 B** e SHA-256
`72f7d9f3089bc238c61b493c0da0499595ab3486816aeab8bf440e8290844611`. É assinado
com certificado **Android Debug**, cuja impressão SHA-256 é
`27ffb6664017d07399ad6d3ae4f5d61ba1c69b26ac84c3dd43f2769150c97c90`.

O APK não vai para `dist/` e não é release. Sua soma local está em
`dist/SHA256SUMS-bancada.txt`, separada do manifesto futuro de distribuição.
O `build.gradle` só lê `keystore.properties` e configura a assinatura de release
com `-PecoAssinarRelease=true`; o modelo é `android/keystore.properties.example`
e a cópia preenchida é barrada pelo `.gitignore`. A assinatura real não foi
ensaiada nesta rodada. Copiar para `dist/`, renomear para
`caracore-eco-<versao>.apk`, gerar `SHA256SUMS.txt` e assinar o manifesto são atos
do **Release Builder**, com autorização do dono (seção 6, e docs/00 seção 13.20).
O nome do arquivo gerado pelo Gradle (`caracore-eco-debug.apk`) é o nome do
`rootProject.name` + variante; o rename para o nome de loja acontece no passo de
cópia, e não no build, para que o pacote de bancada nunca apareça com nome de
pacote publicado.

Conferir o pacote, sem instalar nada (build-tools `35.0.0`):

```bat
"%LOCALAPPDATA%\Android\Sdk\build-tools\35.0.0\aapt2.exe" dump badging android\build\outputs\apk\debug\caracore-eco-debug.apk
"%LOCALAPPDATA%\Android\Sdk\build-tools\36.1.0\apksigner.bat" verify --print-certs android\build\outputs\apk\debug\caracore-eco-debug.apk
```

O `badging` do APK v1 devolve `package: name='br.com.caracore.eco'
versionCode='1' versionName='1.0.0'`, `minSdkVersion:'24'`,
`targetSdkVersion:'35'`, `application-label:'CaraCore Eco'`,
`launchable-activity: name='br.com.caracore.eco.aparelho.TelaOperacaoLocal'`,
`application-debuggable` e **nenhuma linha `uses-permission`**. A versão não
transforma o pacote de debug em release.

## 5. Licença

[GPL-2.0-only](LICENSE), copyright 2026 Cara Core Informática. O texto integral
da GNU GPL v2.0 está no `LICENSE`, cópia oficial de
`gnu.org/licenses/old-licenses/gpl-2.0.txt`, e cada arquivo-fonte abre com o
cabeçalho SPDX `SPDX-License-Identifier: GPL-2.0-only` e a linha de autoria. A
licença anterior (MIT) valeu até 13/12/2026 e continua valendo para quem baixou
os pacotes publicados antes da troca (`v1.0.0`, de 29/11/2026, e `v1.0.1`, de
30/11/2026); o que for distribuído a partir de 13/12/2026 segue a GPL-2.0-only. A
troca toca **cinco superfícies**: `LICENSE`, a seção "Licença" do `README.md`, o
rodapé de `docs/index.html`, esta seção e o catálogo de suporte da casa — a do
rodapé da página publicada é a única ainda pendente do Site Builder.

## 6. Assinatura do pacote

A custódia da chave de release **não foi consultada nesta rodada**. A assinatura
real é responsabilidade do dono e do Release Builder; a chave não entra neste
repositório. O `.gitignore` barra `*.jks`, `*.keystore`, `*.p12`, `*.pem`,
`*.key` e `keystore.properties`.

Quando houver autorização específica para assinar, copiar o modelo
`android/keystore.properties.example` para `android/keystore.properties`, preencher
os quatro campos localmente sem compartilhar as senhas e usar
`-PecoAssinarRelease=true` no build de release. Sem essa opção, o Gradle não lê o
arquivo. Nenhum build de release nem ensaio com chave real foi executado aqui;
o checklist P-1 a P-9 da seção 10.3 continua obrigatório.

> **Vencido em 30/11/2026, na rodada de publicação:** o build de release com a chave
> real da casa **foi** executado e dele saiu o `caracore-eco-1.0.1.apk` assinado, com a
> **mesma** impressão de certificado da 1.0.0 (`5d9d9d24…f411f51c`, medida no pacote).
> A custódia da chave continua fora deste repositório e é do dono, e a fronteira de
> Release Builder logo abaixo continua de pé: o que mudou foi o fato, não a posse.

**Fronteira de release (29/11/2026).** Desde este dia, criar o par de chaves, assinar o
manifesto de atualização, publicar release e alimentar o catálogo de gateway são atos do
**Release Builder**, com autorização do dono. O Eco Builder não acessa chave privada Ed25519 —
nem a do Eco nem a de outro produto — e não publica pacote nenhum. O que continua aqui dentro é o
lado do aparelho: `ChaveDoCanal` só conhece a **chave pública** (`CHAVE_PUBLICA_BASE64` em
`atualizacao/ChaveDoCanal.java:46`, hoje preenchida com a pública oficial da casa, colada em
05/12/2026; a recusa nomeada para a linha zerada está em `:77`-`:82` — o "`:38`, hoje vazia" desta
linha foi vencido nesta data), e
`VerificadorDeCanal` confere a assinatura dos bytes recebidos. Medido nesta rodada: **0** ocorrências
de material privado em `android/src/main/java` (varredura de `PKCS8`, `getPrivate`,
`BEGIN .*PRIVATE`, `KeyPairGenerator`) e **0** arquivos de chave ou artefato versionados
(`git ls-files` casando `.jks`, `.keystore`, `.pem`, `.p12`, `.apk`, `secret`, `latest.json`).
Registro completo em `docs/00` seção 13.20.

A guarda foi provada em 28/11/2026 num repositório descartável **fora** deste
projeto: um `git init` vazio com este `.gitignore` e arquivos de nome-armadilha
(`dist/caracore-eco-1.0.0.apk`, `android/secrets/gaspar-release.jks`,
`keystore.properties`, `local.properties`, `out/x.class`,
`ferramentas/out/prova.db`, `ferramentas/out/prova.log`). O
`git add --dry-run -A` lista só os textos que devem entrar — `.gitignore`,
`README.md`, `BUILD.md`, `LICENSE`, `docs/CNAME`, `docs/index.html`,
`dist/README.md`, `dist/SHA256SUMS.txt`, `dist/CERT-FINGERPRINT.txt` — e o
resto fica barrado. Ou seja: nem o binário, nem a chave, nem o lixo de bancada
escapam para o repositório.

O procedimento, quando a chave existir:

```
keytool -genkeypair -v -keystore eco-release.jks -alias eco -keyalg RSA -keysize 2048 -validity 10000
```

e, para publicar a impressão digital junto com o primeiro pacote:

```
"%LOCALAPPDATA%\Android\Sdk\build-tools\36.1.0\apksigner.bat" verify --print-certs dist\caracore-eco-<versao>.apk
```

Isso foi medido hoje, com um APK real de outra linha da casa (o pacote de
bancada do Gaspar, lido sem tocar nele):

```
Signer #1 certificate DN: C=US, O=Android, CN=Android Debug
Signer #1 certificate SHA-256 digest: 27ffb666...50c97c90
```

Dois fatos que a medição ensinou e que ficam registrados:

- O `apkanalyzer apk signature --print-certs` que estava rascunhado aqui **não
  existe** na versão instalada (a ferramenta respondeu `Verb must be one of:
  summary, file-size, download-size, features, compare`). O instrumento correto
  é o `apksigner.bat` dos `build-tools`, e ele não está no PATH: é preciso chamar
  pelo caminho, como acima.
- A impressão digital também denuncia um pacote de bancada sem instalar nada: no
  exemplo acima o `CN` é `Android Debug`. Um pacote de liberação tem de mostrar a
  chave da casa, e é por isso que `CERT-FINGERPRINT.txt` nasce junto do primeiro
  `.apk`, e não depois dele.

A casa já teve o caso de um certificado publicado que não batia com a chave em
uso (linha Gaspar, item P-3). A regra que fica aqui é a correção daquele caso:
a impressão digital é publicada **junto** com o primeiro pacote, e uma mudança de
chave é avisada antes de qualquer pacote assinado com a nova — aqui neste
arquivo e na página do produto.

O `certutil -printcert -jarfile` que aparece em manual antigo só lê assinatura
JAR (esquema v1). Pacote assinado em v2/v3 responde "not signed", o que não
significa "sem assinatura" — por isso o instrumento da linha é o
`apksigner.bat`, medido no §6.

## 7. Distribuição e verificação

Contrato do artefato (nomes, o que entra, o que fica de fora):
[`dist/README.md`](dist/README.md).

Gerar o manifesto, depois de colocar o pacote em `dist/`:

```
powershell -NoProfile -File ferramentas\gera-checksums.ps1
```

Conferir, do lado de quem baixou:

```
certutil -hashfile caracore-eco-1.0.0.apk SHA256        :: Windows
sha256sum -c SHA256SUMS.txt                             :: Linux e macOS
apksigner.bat verify --print-certs <arquivo>.apk        :: assinatura (build-tools)
```

Os 64 caracteres têm de bater com a linha do manifesto. Se qualquer conferência
diferir, a orientação da casa é não instalar e avisar o suporte.

**As duas portas e a âncora.** O mesmo `.apk` serve por dois caminhos: o link
que uma pessoa abre na loja da casa (`https://download.caracore.com.br/eco/…`)
e o manifesto assinado que o app consulta no gateway. Quem é dono do endereço
escrito é [`FichaDaLoja.java`](android/src/main/java/br/com/caracore/eco/atualizacao/FichaDaLoja.java),
e `ManifestoEco` recusa (`apkUrl` na tela) todo anúncio cujo host é a loja da
casa mas cujo arquivo não é o canônico da versão que o próprio manifesto
anuncia. Sem essa âncora, um pacote plantado no servidor certo — com `sha256` e
`sizeBytes` honestos sobre ele — passaria em todas as conferências. Host de
fora da loja que já está na lista da casa (ativo de release) não passa por ela:
a âncora é da loja, não de todo host permitido. Prova: sessão 10 do
`validar-canal-atualizacao.bat`.

**A vitrine com o pacote publicado.** `docs/index.html` declara
`data-estado="pacote-publicado"` desde 30/11/2026, e a sessão 10 lê a página da
árvore para conferir que ela não tem nenhum link terminando em `.apk`, que os
seis campos da ficha estão presentes e que nada é carregado de outro servidor. O
que autoriza a ficha cheia é a outra perna da disjunção, `pacotesEmDist > 0`, que
conta os `.apk` de `dist/`. Como o binário é gitignored, o portão fica verde na
bancada — onde o pacote de release está hoje — e **vermelho num clone limpo**.
Publicar a página sem o arquivo na pasta é portão vermelho por desenho; quem
reexecutar o portão fora da bancada precisa trazer o pacote da release primeiro.
Enquanto a ficha dizia **"— não publicado"**, era a etiqueta
`data-estado="sem-pacote"` que segurava a mesma verificação.

## 8. O site `eco.caracore.com.br`

A base está em `docs/`: `index.html` (página autocontida — sem CDN, sem fonte
externa, sem analytics), `CNAME` com `eco.caracore.com.br` e `.nojekyll`, o
formato que a casa já usa nos outros domínios de produto.

Publicar o site é decisão do dono, nesta ordem:

1. criar o repositório público `github.com/chmulato/caracore-eco` — **feito**: o repo está no ar,
   público, na branch `master` (medido em 28/11/2026: `200`, `HEAD` remoto igual ao commit local);
2. no Pages do repositório, escolher a branch `master` e a pasta `/docs` — **feito**, re-medido na
   noite de 28/11/2026: a API `repos/chmulato/caracore-eco/pages` responde `status: built` com
   `cname: eco.caracore.com.br`. (Pela manhã este documento ainda dizia `404` = não configurado, e
   estava errado: o que mudou foi o estado lá fora, não a leitura daqui;)
3. apontar o registro `eco.caracore.com.br` — **feito**: `Resolve-DnsName` devolve os quatro IPs do
   GitHub Pages (`185.199.108.153`, `.109`, `.110`, `.111`), medido 28/11/2026. A casa já tinha
   `gaspar.caracore.com.br` apontando; `eco` passou a responder no mesmo dia;
4. conferir depois: `curl -sI https://eco.caracore.com.br/` deve devolver 200 e o
   `CNAME` servido — **feito e conferido na mesma medição**: `200`, `Server: GitHub.com`,
   26.166 bytes, sha256 `c7a75fe2498a`; `/CNAME` = 200; `/.nojekyll` = 200; caminho inventado =
   `404` (prova de que é o Pages deste repositório, não uma página de estacionamento de registro).

5. **passo que estava faltando nesta lista** (acrescentado em 28/11/2026 pela medição acima): o
   domínio serve o `master` **enviado**, não a árvore deste disco. Sete arquivos desta rodada —
   entre eles o próprio `docs/index.html` — estavam modificados sem commit, então a loja publicada
   ainda mostrava a dupla Gaspar + Eco, com 18 ocorrências de "gaspar" em 15 linhas, e ainda escrevia
   que o endereço "não resolve (medido em 28/11/2026)". Fechar isso é gate na árvore congelada +
   commit + push, e cada um desses três é pedido do dono, não consequência automática de medir.

   **Re-medido na noite de 28/11/2026 (onda da vitrine), e o motivo mudou:** o commit e o push
   aconteceram — `origin/master` já é `8336371`, cujo blob de `docs/index.html` tem 29.598 bytes
   (`17213d48b42e`) e **zero** ocorrências de "gaspar" — mas o domínio continua devolvendo os
   26.166 bytes de `c7a75fe2498a`, que é o blob de `898546d`. A API de Pages responde `status: built`
   com `build_type: workflow`, e a única execução de `pages-build-deployment` registrada no
   repositório é a de `2026-11-28T11:44:59Z` (head `898546d7`). Ou seja: deixou de ser "falta
   enviar" e passou a ser **o Pages que ainda não reconstruiu depois do envio**. Pedir a
   reconstrução é decisão do dono; enquanto ela não acontece, a página no ar é a anterior às ondas
   do convite, do corte do Gaspar e da vitrine das duas coberturas — inclusive na frase sobre o
   próprio endereço.

   **Re-medido depois do push do lote da vitrine (28/11/2026, noite):** `origin/master` agora é
   `d3c3050`, e o blob de `docs/index.html` no remoto é byte a byte o deste disco — 36.297 bytes /
   `a8703325995a`, 584 linhas, com a seção `#cobertura` e **zero** ocorrências de "gaspar" (prova no
   raw com SHA pinado, não no nome da branch). O domínio não se mexeu: continua devolvendo os
   26.166 bytes de `c7a75fe2498a`, a página que ainda tem a dupla e ainda escreve "ele não resolve".
   `GET /repos/chmulato/caracore-eco/pages/builds` segue listando **uma única** construção
   (`2026-11-28T11:44:59Z`, commit `898546d7`), e `GET /repos/…/pages` responde `status: built` com
   `source: {branch: master, path: /docs}` e `build_type: workflow`. Ou seja: quatro pushes depois
   daquele horário, nenhuma construção nova. Para a vitrine nova aparecer no ar o ato é do dono —
   `gh api -X POST repos/chmulato/caracore-eco/pages/builds` — e a prova de que virou é o `sha256sum`
   do servido bater com a página que se quer ver no ar.

   **Recontado na onda da correção da vitrine (29/11/2026, 05:21Z, seção 13.17 do `docs/00`):** a
   igualdade "byte a byte o deste disco" valeu até ali. A releitura da página enviada achou duas
   frases que prometiam o que o código não entrega — a conta aproximada nascendo da força do sinal,
   e as duas alavancas desligáveis sem dizer o que o aparelho mostra quando não está escutando — e
   Naquela rodada o remoto (`d3c3050`) tinha 36.297 bytes / `a8703325995a`, e o
   disco tinha 36.851 bytes / 590 linhas / `a82766bccfed`. O portão do canal foi reexecutado na página
   corrigida: `verificacoes: 132 | falhas: 0`, `PORTAO VERDE`, lendo 36.043 caracteres. **Essa
   correção foi enviada no pedido próprio do dono de 29/11/2026, 08:41Z** — commit
   `130bf3da076d125bae5f77eea36ae020750f8bf9`, push `d3c3050..130bf3d`, os quatro arquivos de texto do
   lote (+199/−31, diff de código vazio, `HEAD == origin/master == git ls-remote`, 0 etiquetas) —, então
   o remoto já tem os 36.851 bytes / `a82766bccfed` e o `a8703325995a` citado acima é o blob de
   `d3c3050`, não o de agora. Nenhuma etiqueta, release ou `.apk` se mexeu, e nenhum pedido de
   reconstrução do Pages foi feito: o domínio segue servindo a página anterior ao lote
   (`c7a75fe2498a`), porque a única construção continua a de `2026-11-28T11:44:59Z` — então nenhum
   visitante leu as duas frases erradas, e pedir a reconstrução continua sendo ato do dono.

   **Recontado na rodada do tom comercial (29/11/2026, tarde; seção 13.18 do `docs/00`):** a página do
   disco mudou de novo, e agora por linguagem. Saíram o `SQLite`, o `Java 8`, o `banco de prova`, a
   `branch master` e os sete nomes de código dos vereditos; entraram cinco rótulos de loja, três passos
   de "como a casa começa" e o selo de data na seção `#estado`. Saíram também os dois últimos restos de
   bastidor do pé de página ("sua release" passou a "sua versão"). Ficaram de propósito, porque é o que
   o comprador executa com as próprias mãos: `SHA256SUMS.txt` (3), `sha256sum -c` (1), `certutil` (1) e
   `CERT-FINGERPRINT.txt` (1). Medido na página de hoje: **582 linhas /
   35.884 bytes / 35.112 caracteres**,
   `sha256sum` = `67905f3665abb28ced73a6052fc8ac16c31274f87ff3221e0ff1364f1d673484`
   (curto `67905f3665ab`), contra 590 / 36.851 / `a82766bccfed` no `130bf3d` — as linhas conferidas por
   `wc -l` e por `grep -c ""`, com o último byte do arquivo sendo `0a`. Ruído de bastidor, em
   **posições distintas**, com os dois lados saindo do mesmo instrumento e do mesmo blob (o antes é
   `git show 130bf3d:docs/index.html`): **66 → 20** ocorrências, repartidas em 6 de instrução de
   verificação, 7 de "ainda está pendente" (`validação` 6, `homologação` 1), 3 de prosa que o contador
   pega por semelhança (`nada colhendo`, `fora do raio`, `ambígua` — nenhum como nome de estado), 2 de
   `repositório` e 2 do nome `Virtual Tracker`, que é da página do CSO. Estão em **0** `compilar`,
   `bancada`, `portão`, `veredito`, `script`, `opt-in`, `LAN`, `Greenwich`, `bytes`, `medido em`,
   `branch`, `master`, `SQLite`, `Java 8`, `release` e `sessenta e quatro caracteres`. A contagem por
   termo (`ferramentas/out/gate-k/ruido.py`) dá 70 → 23 e **não** é comparável: ela soma `sha256sum`
   dentro de `SHA256SUMS`. O portão do canal foi reexecutado
   nessa página: `verificacoes: 132 | falhas: 0`, `PORTAO VERDE` — a reescrita preservou cada literal
   que `ferramentas/ProvaCanalAtualizacao.java` pina nas sessões `j` e `k`, inclusive os seis
   `data-campo`, o `data-estado="sem-pacote"` e as duas ausências que reprovam pacote plantado.
   **O envio desta rodada aconteceu, no pedido próprio do dono que a fechou (29/11/2026, 10:06Z):**
   o commit `cd4131cbe5336dc2f96a155fc7d5106b59d00429` levou exatamente os quatro textos do lote
   (`docs/index.html`, `docs/00`, `docs/02` e este `BUILD.md`; +268/−128 no `git diff --numstat
   9a53214 cd4131c`), com diff de código vazio contra o pai e mensagem ASCII; o push `9a53214..cd4131c`
   deixou `HEAD`, `refs/heads/master` e `git ls-remote origin refs/heads/master` no mesmo hash,
   medidos logo em seguida, com **0** etiquetas, nenhum `merge`, nenhum `.apk` em `dist\` e nenhuma
   reconstrução do Pages pedida. No raw com o SHA pinado, `docs/index.html` de `cd4131c` devolve
   `67905f3665ab` / 35.884 bytes — o mesmo sumário do disco, então **a vitrine comercial já está no
   tronco**. Isto muda a natureza do passo 4 da lista acima: não falta mais enviar a página, falta
   só o ato do dono — `gh api -X POST repos/chmulato/caracore-eco/pages/builds` — e a prova de que
   virou é o `sha256sum` do servido bater com `67905f3665ab`, não mais com `a82766bccfed`. Enquanto
   ele não for pedido, o domínio continua devolvendo `c7a75fe2498a` (26.166 bytes), a página
   anterior aos dois ajustes. Os **45** arquivos de código e instrumento ficaram fora deste envio e
   do registro que escreve esta linha, conferidos `45/45 OK` no congelado
   `ferramentas/out/gate-k/retidos-45.csv` antes do stage, com o stage feito e depois do push.

   **Recontado no pedido que fechou o lote técnico (29/11/2026, 08:12 local):** aquela frase valeu
   até ali. No despacho seguinte do dono, os mesmos 45 arquivos viraram o commit
   `7501f355ca0e2b51604ad06345ed4237b305fd54`, sobre o registro de texto `73bacc3`, com exatamente
   39 arquivos novos e 6 modificados (+11.625 / −1 no `git diff --numstat 73bacc3 7501f35`; sem
   nenhum texto da vitrine dentro dele), e o push `73bacc3..7501f35` deixou `HEAD` e
   `git ls-remote origin refs/heads/master` no mesmo hash — medidos logo depois, com **0** etiquetas,
   nenhum `merge`, nenhum `.apk` em `dist\` e nenhuma reconstrução do Pages pedida. O gate rodou na
   árvore congelada **antes** do commit (unitários `OK (234 tests)`, bancada `66 | 0`, esquema 26,
   canal `132 | 0`) e a camada de dados continuou `58 | 7`, **PORTÃO VERMELHO**, com os mesmos sete
   nomes de falha da rodada anterior: nenhum deles é regressão deste lote, mas o vermelho agora é
   fato do tronco e está declarado (`docs/00`, seção 13.19) — **vencido na sequência**: no mesmo
   dia 29/11/2026 o portão fechou `81 verificações / 0 falhas`, `PORTÃO VERDE`, com as seis causas
   nomeadas acima corrigidas e a regra D6 do buraco de emenda escrita (`docs/00`, seção 13.21). A
   lista de retidos deste parágrafo
   passa a ler como registro, não como estado de hoje.

Os passos 2, 3 e 4 não foram executados por quem escreveu este arquivo, e o texto ficou uma tarde
dizendo que eles faltavam. O passo 1 foi executado pelo dono e o primeiro envio por ele autorizado
levou só código, textos e site: **nenhuma etiqueta, nenhuma release, nenhum `.apk`, nenhum cambio de
registro de dominio.**

## 9. Convenções que um estranho precisa saber antes de mexer

- **Fronteira de custódia (29/11/2026).** A vitrine pública — `docs/index.html` e qualquer página
  ou ativo comercial de `eco.caracore.com.br` — é de custódia **exclusiva do Site Builder**. Quem
  trabalha o núcleo técnico não edita, não refatora, não sobrescreve e não propõe mudança nesses
  arquivos, mesmo quando vê um ajuste de texto ou de layout; no máximo reporta a observação. E o
  caminho inverso também vale: nenhuma mudança desta casa toca a página sem pedido. O motivo
  técnico de a fronteira precisar de leitura conjunta é que **o portão do canal lê a vitrine**:
  `ferramentas/ProvaCanalAtualizacao.java` abre `docs/index.html` (`:645` e `:707`) e
  `dist/README.md` (`:646`) e cobra literais nas sessões `j` (`:681`) e `k` (`:755`). Uma reescrita
  comercial pode deixar os `132` vermelhos sem defeito nenhum de produto — nesse caso o vermelho é
  aviso de que a superfície mudou de mão, e a decisão (mexer na página ou no literal pinado) volta
  ao dono. Registro completo em `docs/00` seção 13.19.
- **Fronteira de release (29/11/2026).** Release, manifesto assinado, publicação de pacote e
  catálogo de gateway são do **Release Builder**, sempre com autorização do dono; chave privada
  Ed25519 não entra neste escopo por mão nenhuma (detalhes e provas em §6). O que fica comigo é o
  lado do aparelho: ler, conferir, recusar campo por nome e obedecer à Regra de Longevidade
  (2026-2036) e à Retrocompatibilidade de Dados — que é justamente o contrato que qualquer
  manifesto publicado lá fora tem de respeitar. Registro em `docs/00` seção 13.20.
- O domínio **não importa nada do Android** (`grep -R "^import android"` em
  `dominio/` tem de voltar vazio). É isso que permite os instrumentos acima.
- Java 8 no domínio: sem `java.time`, sem `var`, sem record. O `--release 8` dos
  scripts é o que garante.
- Arquivos de código e script em ASCII sem acento; `.bat` com CRLF (Windows
  exige); `.java`, `.sql`, `.ps1` e os manifestos com LF. A página publicada em
  `docs/index.html` é prosa de loja e usa acentos, com `charset="utf-8"`.
  Exceção re-medida no **blob do tronco** em 29/11/2026 (29/11, depois do envio dos 45), com o
  instrumento `ferramentas/out/gate-k/conta_acento.py` (decodifica linha a linha em ASCII e conta as
  que estouram; o `grep -cP` em locale `C` devolve falso zero): **23** linhas acentuadas no código
  versionado — `android/src/main/java` 21 em 63 arquivos, `ferramentas/` 2 em 12 (`ReplayBancada.java`
  1, `rodar-testes-unitarios.bat` 1), `android/src/test/java` **0** em 10. O lote dos 45 somou **1**
  linha nova a esse total (`atualizacao/PlanejadorDeCanal.java:47`); as outras seis que ele tocava
  (`EsquemaBanco.java` 4, `MotorResidencia.java` 1, mais o `.bat`) já estavam contadas porque esses
  arquivos já eram versionados. A contagem anterior deste parágrafo, "21+1", está 1 linha abaixo da
  medida de hoje e é reescrita aqui com o comando junto.
- Instrumento de bancada tem banner no topo explicando o que faz, como usar e o
  que ele **não** faz, e saída com código 0/1/2. Verdict sempre em uma linha:
  `PORTAO VERDE` ou `PORTAO VERMELHO` com o motivo.
- Portão que compila `ferramentas\*.java` inteiro herda os imports de **todo**
  instrumento daquela pasta. Ao nascer um pacote novo em `src/main`, entra ele na
  lista de fontes dos três `.bat` que compilam provas (`rodar-testes-unitarios`,
  `validar-canal-atualizacao` e `validar-camada-dados`). Foi assim que a camada parou
  no `[1/3]` com 37 erros `cannot find symbol` na abertura da onda do convite: o
  instrumento do canal passou a ler `ConviteDaCasa`, e o portão do banco não conhecia
  o pacote. Rode os seis instrumentos depois de mexer em lista de fontes.
- Contar fim de linha com `grep -c $'\r'` **neste** shell devolve falso: a barra
  invertida some do comando antes do `grep`, o padrão fica vazio e casa com todas as
  linhas. Meça com `tr -cd '\r' | wc -c` contra `wc -l`, ou olhe o índice com
  `git ls-files --eol`.
- Nada de número solto em documento: resultado de instrumento se escreve com a
  data da medição e o comando que o produziu.

## 10. Trilha do `.apk`: prontidão da base e o checklist do Eco Validator

Medido em **29/11/2026, ~14:20 local**, na árvore da seção 13.22 do
[docs/00](docs/00-alinhamento-produto-e-arquitetura.md) (camada `96 / 0`, cartilha `OK (239 tests)`).
Nada desta seção gerou `.apk`, rodou `gera-checksums.ps1`, criou chave ou mexeu em custódia:
empacotar, assinar e publicar continuam atos do **Release Builder**, com autorização do dono
(docs/00, seção 13.20; fila em docs/01, seção 13).

### 10.1 Prontidão por superfície — tudo com comando, nada herdado de texto

> **Cinco linhas desta tabela foram superadas no mesmo dia.** Ela mede a árvore
> das ~14:20 de 29/11/2026. A onda do Gradle, fechada por volta das 15:20, mudou
> `aparelho/`, `sensor/`+`ui/`+`res/` (só o `res/` saiu do zero: `sensor/` e `ui/`
> continuam com 0 `.java`), "projeto Android", "ponto de entrada" e
> "fio entre os componentes" -- os números novos estão na seção 10.5. As outras
> linhas (domínio, dados, config, canal, `dist/`, o que está no tronco) continuam
> valendo como foram medidas.

> **Três linhas foram vencidas em 30/11/2026 pela onda do crash da abertura** (seção
> 10.13 daqui, seção 13.27 do `docs/00`). O `aparelho/` deixou de ser "escrito, nunca
> executado": ele rodou num emulador API 33, o `onConfigure` estourou na abertura por
> causa de um `PRAGMA` que devolve linha, foi corrigido e reexecutou limpo. Com isso
> caem junto as linhas "ponto de entrada -- não há o que abrir no celular" e "fio entre
> os componentes -- **0** chamados em todo `android/`": o `am start` abriu a
> `TelaOperacaoLocal` e o fio `EcoBanco` → motor funcionou no aparelho. Os pinos da
> linha `aparelho/` também mudaram: `EcoBanco.onConfigure` hoje são as linhas `:96-110`,
> não `:64-68`. A coluna "empacotar" desta tabela continua **não homologada** para a
> 1.0.0 publicada -- ela tem o defeito que a 10.13 corrige no disco. O resto da frase
> caiu na rodada de publicação do mesmo dia: o lote está no remoto (`6c4f190` mais
> `775af8d`), com etiqueta `v1.0.1` e release pública.

> **Uma linha foi vencida em 05/12/2026 pela colagem da chave oficial.** A linha `atualizacao/`
> abaixo diz `ChaveDoCanal.java:38` com `CHAVE_PUBLICA_BASE64 = ""` e estado "código pronto, chave em
> falta". O campo está hoje na linha **46** e traz a pública oficial da casa — **60** caracteres
> base64, **44** bytes DER, prefixo SPKI `302a300506032b6570032100`. A recusa nomeada da linha zerada
> continua no arquivo (`:77`-`:82`) e passou a ser conferida por variante em `ferramentas/chave/`,
> porque na arvore aquele caminho não é mais alcançável. O veredito "sem a pública o canal recusa com
> nome" segue valendo para quem não cola nada; o que não vale é dizer que a árvore é esse alguém. Os
> `132 verificações` da linha são da rodada de 29/11: hoje o portão do canal fecha **228** somando as
> três sessões, com o total novo da sessão do meio já re-medido em 05/12 (`docs/01`, seções 15.11 e
> 15.12).

| Superfície | Medido em 29/11/2026 | Estado para empacotar |
| --- | --- | --- |
| `dominio/` | 37 arquivos; **140** casos JUnit (18+22+8+19+17+18+38, cada número por `grep -c @Test`) | **pronto** — a equação 4.5 e a regra D6 têm caso próprio e mordida provada por mutação |
| `dados/` | 4 arquivos; **96 verificações / 0 falhas** contra SQLite de arquivo; `EsquemaBanco` com `VERSAO = 1` (blob `160b9bf6`, igual ao do `HEAD`) | **pronto**, com zero mudança de esquema |
| config local | **12** chaves declaradas em `EsquemaBanco.java:336-351`; **6** lidas de volta pelo produto (`RecomposerBanco.java:226` e `:243`); **4** sem consumidor fora do instrumento (`fechamento_inferido_ligado`, `wifi_vizinhos_ligado`, `som_alertas_ligado`, `modo_ultra_economia`); `ProjetorBanco.purgarVencidas` (`:335`) chamado só por `ferramentas/ProvaCamadaDados.java:727` | **parcial** — o corte de retenção existe; quem o agenda, não |
| `atualizacao/` | 14 arquivos; **132 verificações / 0 falhas**; `ChaveDoCanal.java:38` com `CHAVE_PUBLICA_BASE64 = ""` | **código pronto, chave em falta** — sem a pública o canal recusa com nome (sessão 9), e é por desenho |
| `aparelho/` | 5 arquivos compilando contra `android-36\android.jar` no `[2/3]`; `EcoBanco.onConfigure` (`:64-68`) liga chave estrangeira, WAL e `busy_timeout = 5000`; `onUpgrade` (`:83`) recusa com frase própria | **escrito, nunca executado** |
| `sensor/`, `ui/`, `res/` | 0 arquivos `.java` em cada pasta; `find android/src/main/res -type f` = **0** (quatro pastas criadas e vazias) | **inexistentes** — ondas 4 e 5 |
| projeto Android | nenhum `build.gradle`, `settings.gradle`, wrapper ou `AndroidManifest.xml`; `android/gradle/` vazio | **bloqueio central** — não há alvo de build |
| ponto de entrada | **0** ocorrências de `extends Activity`, `extends Service`, `extends Application` ou `extends BroadcastReceiver` em `android/src/main` | **não há o que abrir no celular** |
| fio entre os componentes | `new ProjetorBanco(` e `new RecomposerBanco(` aparecem **só** em `ferramentas/ProvaCamadaDados.java` (`:206`, `:209`, `:603`, `:783`) — **0** chamados em todo `android/`, `main` e `test`; `new EcoBanco(` tem **0** ocorrências em qualquer `.java` do repo; o único `new MotorResidencia(` de `src/main` está em `RecomposerBanco.java:124`; `EcoBanco` é citado em `main` apenas em comentário (`Executor.java:8`) | **pendência real de código** — o motor verde nunca foi ligado ao banco do celular por produto |
| `dist/` e artefato | 1 arquivo (`README.md`, 8.833 B); **0** `.apk`; `gera-checksums.ps1` → `[NADA]` com saída 1 | **nada a verificar ainda** |
| o que está no tronco | `git show HEAD:.../Sessao.java` e `.../RecomposerBanco.java` com **0** ocorrências de `contarBuracoDeEmenda` (no disco: 2 e as chamadas novas); `ProvaCamadaDados.java` do tronco tem **0** `emendaComposta` | **o SHA que seria empacotado ainda não tem a regra D6** — nada disto está publicado |

> **Duas linhas desta tabela foram vencidas na rodada de publicação (30/11/2026).** Em
> `HEAD == 775af8d`, medido hoje: `Sessao.java` e `RecomposerBanco.java` têm **2** ocorrências
> de `contarBuracoDeEmenda` cada (igual ao disco), `ferramentas/ProvaCamadaDados.java` do
> tronco tem **2** de `emendaComposta`, e `dist/` traz **2** `.apk` de release (1.0.0 e 1.0.1)
> com `SHA256SUMS.txt` preenchido. Ou seja: o SHA empacotado **tem** a regra D6 e o pacote
> dele está publicado na etiqueta `v1.0.1`. O que continua como foi medido: `sensor/` e `ui/`
> com 0 `.java`, `ChaveDoCanal` com a pública em branco e o corte de retenção sem agenda.

Máquina (medido hoje): SDK em `%LOCALAPPDATA%\Android\Sdk` com platforms `android-27`, `-33`, `-35`,
`-36` e build-tools `36.1.0` (lá estão `aapt2.exe`, `apksigner.bat`, `zipalign.exe`; `apkanalyzer.bat`
fica em `cmdline-tools\latest\bin`); `adb devices` devolve a lista **vazia**; `ANDROID_HOME` está
**indefinida** (`cmd //c "echo [%ANDROID_HOME%]"` devolve o próprio literal); `gradle` não está no PATH,
mas o cache tem `gradle-7.5-bin`, `gradle-8.9-bin` e `gradle-9.7.1-bin` em `~/.gradle/wrapper/dists`,
AGP `8.7.3` e `7.4.2` e **19** grupos `androidx*` em `~/.gradle/caches/modules-2/files-2.1`; JDK 21 no
PATH (`java version "21.0.9"`). Ou seja: **o bloqueio é o projeto ausente, não a máquina.**

### 10.2 O que precisa existir antes de o Release Builder empacotar

1. **Onda 4 — `sensor/`**: `FonteSensores`, `BleLeitor` com `ScanFilter` pelo UUID da casa,
   `ServicoLeitura` em primeiro plano, `FonteManual` e o encaixe do `DeduplicadorLeituras`. As duas
   guardas já têm dono em `dominio/` (`ScanThrottleGuard`, `FiltroDeVarredura`) e **nada mais as chama**
   (V-66). *Prova:* compilação + `aapt2 dump` do manifesto + tag física na bancada.
2. **Onda 5 — `ui/` e `res/`**: painel, detalhe, alertas, cadastro e ajustes; `res/values` com as cores
   (V-17 a V-24) e o XML do `FileProvider`. *Prova:* roteiro V-22/V-23 no aparelho.
3. **Onda do Gradle**: `build.gradle`/`settings.gradle`/wrapper, `minSdk` **decidido** (D-1, docs/01
   seção 8), `compileSdk`, lint com `abortOnError`, `keystore.properties.example`. *Prova:*
   `assembleDebug` verde e o badging do pacote lido.
   **Parcial em 29/11/2026:** a casca compila em debug e a v1 define versão e soma do
   wrapper (seções 10.5 e 10.6). `minSdk 24` não decide a D-1 sobre Ed25519. A
   incompatibilidade de `Base64` com API 24/25 que o lint achou na rodada v1 foi corrigida
   na raiz no mesmo dia, sem supressão e sem mexer no `minSdk` (seção 10.7); os números da
   rodada corrigida também estão lá. A compatibilidade do canal em aparelho antigo continua
   não demonstrada: nada foi medido em aparelho API 24/25.
4. **O fio de ligação** (item mais barato e mais esquecido): abrir o `EcoBanco`, montar o
   `ProjetorBanco` como ouvinte do motor, chamar `RecomposerBanco` na abertura e agendar
   `purgarVencidas`. *Prova:* os 96/0 reexecutados contra o `EcoBanco` (teste instrumentado), não só
   contra o `ExecutorSqlite3` de arquivo — é exatamente o ponto que a rodada de 29/11 deixou claro:
   os três defeitos achados estavam no caminho do arquivo.
   **Escrito em 29/11/2026** em `android/src/main/java/br/com/caracore/eco/aparelho/OperacaoLocal.java`
   (semear quando o arquivo está vazio → `motorRecomposto` → projetor como ouvinte →
   `purgarVencidas` na abertura). A *prova* nomeada aqui **continua em dívida**: o 96/0 foi
   reexecutado contra o `ExecutorSqlite3` de bancada, e o `EcoBanco` só foi conferido **compilando**
   (passo `[2/3]`). Corrigindo o registro anterior: o APK de bancada não foi instalado em aparelho.
   Teste instrumentado (`androidTest/`) não existe nesta casa; a validação em aparelho continua
   pendente a partir do V-58 na tabela de `docs/00`.
   **Estas três frases foram vencidas em 30/11/2026** (seção 10.13): o teste instrumentado
   existe -- `android/src/androidTest/java/br/com/caracore/eco/aparelho/EcoBancoInstrumentadoTest.java`,
   9 casos -- o APK de bancada **foi** instalado e aberto num emulador API 33, e a prova nomeada
   foi paga no `EcoBanco` do aparelho, não só contra o `ExecutorSqlite3` de bancada. O que a frase
   ainda deixa em aberto é verdadeiro: a validação em **aparelho físico** segue pendente.
5. **Chave do canal**: par Ed25519 gerado offline, pública embutida no campo
   `CHAVE_PUBLICA_BASE64` de `ChaveDoCanal.java`, privada
   em custódia do dono. Dono: dono + Release Builder. *Prova:* sessão 9 com a pública real e a primeira
   chamada medida (V-57). **(metade feita em 05/12/2026, por ordem do dono: a pública oficial está
   colada na árvore — `docs/01`, seção 15.12. Falta a primeira chamada medida num aparelho, que depende
   do `latest.json` publicado no endereço pinado, hoje 404; a geração e a custódia da privada seguem do
   Release Builder, e nada desta passada consultou `E:`/`CC_KEYS`.)**
6. **Envio do lote verde**: commit e push, porque se empacota um SHA, não um disco. O `HEAD` de hoje não
   tem a regra D6 (medido na tabela acima). Dono autoriza.
7. **Primeiro pacote** com `.apk` + `SHA256SUMS.txt` + `CERT-FINGERPRINT.txt` **juntos** (docs/01 seção
   13, itens 7 e 8; V-38).

Fora desta trilha, declarados e não escondidos: a decisão do `.gitattributes` (V-48), as **23** linhas
acentuadas no código versionado (seção 9) e as quatro chaves de config sem consumidor — nenhuma delas
impede o build, todas impedem dizer que a base está fechada.

### 10.3 Checklist do Eco Validator com o `.apk` na mão

Regra da casa: **somente leitura**. Ele mede e nomeia achados `D1..Dn`; não homologa pela leitura do
código, e página verde não homologa aplicativo verde (docs/00, seção 17). O relatório amarra três
coisas: o SHA empacotado, o `sha256` do `.apk` e o log de cada caixa. Veredito em
`APROVADO` / `APROVADO COM RESSALVAS` / `REPROVADO`, e item sem comando nomeado não entra.

**P-1 — integridade do artefato.** `certutil -hashfile dist\caracore-eco-<versao>.apk SHA256` e,
na pasta `dist/`, `sha256sum -c SHA256SUMS.txt`: os mesmos 64 caracteres, com `OK` em cada linha.
Fecha V-33 e a parte de hash da V-38. Vermelho também se existir `.apk` sem manifesto, ou manifesto
sem `.apk` (V-34).

**P-2 — assinatura da casa.**
`"%LOCALAPPDATA%\Android\Sdk\build-tools\36.1.0\apksigner.bat" verify --print-certs <apk>`: o
`Signer #1 certificate DN` tem de mostrar a chave da casa, **não** `CN=Android Debug` (foi assim que o
caso P-3 da linha Gaspar apareceu), e a digest bate com `dist\CERT-FINGERPRINT.txt`. Não chamar
`apkanalyzer apk signature`: o verbo não existe na versão instalada, medido em 28/11.

**P-3 — identidade do pacote.** `aapt2 dump badging <apk>` e
`aapt2 dump xmltree <apk> --file AndroidManifest.xml`: pacote `br.com.caracore.eco`; o `versionName` do
badging é o mesmo do nome do arquivo (`FichaDaLoja.nomeDoPacote`, V-61) e o mesmo do anúncio do
manifesto; `minSdkVersion`/`targetSdkVersion` iguais aos do `build.gradle` do SHA; nenhuma
`uses-permission` além das declaradas no roteiro; a autoridade do `FileProvider` é a mesma de
`IntentDeInstalacao` (V-52). **Cuidado medido em 29/11 às 18:37 (seção 10.10):** num APK de
*release* o AGP encurta o caminho do recurso (`res/mipmap-xxhdpi-v4/ic_launcher.png` vira
`res/RJ.png`), então `unzip -l | grep mipmap` devolve **zero** sem que falte ícone -- confira o
ícone pelo `xmltree` (`icon(0x01010002)`) e pelas cinco linhas `application-icon-*` do `badging`.

**P-4 — instalação em aparelho físico.** `adb devices` (hoje **vazio**, medido de novo em 29/11 às
18:33, saída 0) e `adb install -r <apk>`, sem `pm clear` e sem `deleteDatabase` em lugar nenhum: é
a V-58, que a bancada não prova de jeito nenhum. Conferir depois com
`adb shell dumpsys package br.com.caracore.eco` que a versão instalada é a do arquivo. **O passo a
passo executável, com os caminhos medidos nesta máquina, está na seção 10.9.**

**P-5 — persistência e recomposição com dados de ensaio.** Rodar um turno, fechar e reabrir o app,
e reiniciar o celular; comparar o que a tela mostra com o banco e a regra D6. Em uma instalação
**debuggable**, o roteiro proposto `adb exec-out run-as br.com.caracore.eco cat databases/caracore_eco.db > prova-celular.db`
pode retirar a cópia de ensaio, mas ainda precisa ser executado e validado. Consultar com
`sqlite3 prova-celular.db "SELECT id_local, codigo_tag, duracao_ms, duracao_observada_ms, tempo_cego_ms, contador_emendas FROM v_arquivo_sessoes ORDER BY id DESC LIMIT 10"`.
Conferir `soma dos trechos + buraco == T_res` pelo SQL de `buracoDeEmendaSql` em
`ferramentas/ProvaCamadaDados.java`. `run-as` não é procedimento comprovado para o APK de release
não depurável: o método equivalente ainda precisa ser definido e validado. Nenhum desses passos foi
executado em aparelho nesta rodada.

**P-6 — regra D6 sem regressão no aparelho.** Um cliente sai da área e volta em menos de 45 s, depois
sai e volta em mais de 45 s. Esperado: a primeira volta não abre visita nova, `contador_emendas` sobe
uma vez, `tempo_cego_ms` cobra exatamente o intervalo retractado (nem zero, nem duas vezes), e o número
recomposto depois do reinício é **igual** ao que a tela mostrava antes. Casos espelho na cartilha:
`duasEmendasNaMesmaVisitaSomamOsDoisBuracos`, `emendaVindaDeOutraAreaContinuaSendosAMesmaVisita`,
`reafirmacaoComAVisitaAbertaContaEmendaMasNaoCobraBuraco`.

**P-7 — os cinco portões no SHA empacotado.** Worktree no commit do pacote, `cd` na raiz e:
`validar-camada-dados.bat`, `rodar-testes-unitarios.bat`, `compilar-e-rodar-bancada.bat`,
`validar-esquema.bat` e `validar-canal-atualizacao.bat`. Esperado: os cinco verdes **no commit do
artefato**, com o `git rev-parse HEAD` e o `sha256sum` de cada log no relatório — placar de ontem
não vale para o pacote de hoje. A régua foi re-medida em 09/12/2026 no `94a2fca`, a ponta do tronco
na hora desta passada, rodando da raiz do repositório; os cinco fecharam verdes com o mesmo placar da
medida anterior no `5fcc8ca`, ou seja, o placar não se mexeu entre os dois SHAs:

| Portão | Denominador | Placar medido | Log e mtime (09/12/2026) |
|---|---|---|---|
| `rodar-testes-unitarios.bat` | cartilha do domínio | `OK (522 tests)` | `regua-p7b/unitarios.log`, 12:53:06 |
| `validar-esquema.bat` | provas no banco | `26` provas, `0` falhas | `regua-p7b/esquema.log`, 12:53:19 |
| `validar-camada-dados.bat` | verificações da camada | `101`, `0` falhas | `regua-p7b/camada.log`, 12:55:01 |
| `compilar-e-rodar-bancada.bat` | histerese e conta de residência | `66`, `0` falhas | `regua-p7b/bancada.log`, 12:55:19 |
| `validar-canal-atualizacao.bat` | 7 sub-portões, o do canal somando 147 | `147`, `0` falhas | `regua-p7b/canal.log`, 12:56:20 |

Os caminhos são relativos a `ferramentas/out/`, que o git ignora; os sha256 dos cinco logs nesta
mesma medida foram unitários `cd5c59e46c4e`, esquema `4b788cce62c2`, camada `a02099f8abc1`,
bancada `e731b9d1c5ae` e canal `98a4b76b6d82`. A rodada anterior fica como história: no `5fcc8ca`
os cinco fecharam o mesmo placar em `regua-p7/`, com mtimes 12:40:32, 12:40:37, 12:41:14, 12:41:20 e
12:41:52 e sha256 `568eecbbe9c9`, `12c47b735757`, `4312ef608b81`, `48217270b8b2` e `aa2ed77d5378`.
Os denominadores de 29/11 também ficam como história: a cartilha ia de `239` para `251` quando entrou
`DescodificadorBase64Test` (12 casos, remedido em 29/11 às 17:24 no `ferramentas/out/v7b-unitarios.log`)
e hoje é `522`; a camada ia de `96/0` para `101/0`; e o canal ia de `132/0` para `147/0` quando o
cartão passou a ler a própria conta. O placar é do código -- esta regravação é só de documento, então
os portões acima rodaram no código do `94a2fca` e nenhum byte dele muda com este parágrafo.

**P-8 — canal com a chave real.** `latest.json` no gateway respondendo com corpo íntegro, assinatura
conferida no aparelho, pacote adulterado desaparecendo da pasta (V-51) e a âncora da loja recusando
pacote plantado no servidor certo (V-60). É a V-57, ainda `AGUARDANDO` com o motivo remedido em
06/12/2026: os pacotes publicados (`v1.0.0`, `v1.0.1`) seguem com a pública vazia -- só o `HEAD` (`7a537c3`) tem a chave colada em `ChaveDoCanal.java:46`, e o gateway já responde 200 com `1.0.1`.

**P-9 — o que o Validator declara não medido.** Nenhum pixel (V-22, V-23, V-46), TalkBack,
`prefers-reduced-motion`, impressão em PDF, o adiamento real da varredura pelo fabricante (V-67) e o
provedor Ed25519 abaixo de API 33 (V-59). Ausência de prova não é aprovação: vira linha `AGUARDANDO`
com o motivo, não some da tabela.

As caixas acima são do **APK de release** e continuam pendentes. Há somente um APK debug local;
a conferência da soma e do certificado dele não fecha P-1 ou P-2 da release. Chave de release,
pacote final e publicação são do dono e do Release Builder.

### 10.4 Conferência final desta etapa (29/11/2026, 14:37–14:39 local)

Os cinco portões foram reexecutados na árvore desta etapa, do zero, com a lista do lote pinada
**antes** do disparo: **11** caminhos (os sete `.java` que a rodada mexeu e os quatro `.md`) em
`ferramentas\out\gate-k\t12-congelado.sha256`, conferidos **11/11 `OK`** antes das corridas.
O `sha256sum -c` do congelado anterior (`t11-congelado.sha256`, lido na mesma passada) devolveu
**8 `OK` / 3 `FAILED`**: os sete `.java` estão byte a byte iguais ao congelado da rodada da tarde, e os
três que mudaram depois são `BUILD.md`, `docs/00` e `docs/01` — `docs/02` segue `OK`. Então esta
conferência é releitura da base, não medição de código novo: o placar abaixo é do mesmo código do
`t11`, reexecutado na árvore final da etapa.

Placar, lido nos log e não na notificação do terminal:

| Instrumento | Veredito | Log |
|---|---|---|
| `validar-camada-dados.bat` | `verificacoes: 96 \| falhas: 0` → `PORTAO VERDE` | `t12-camada.log` |
| `validar-esquema.bat` | `PORTAO VERDE - 26 provas no banco, zero falhas` | `t12-esquema.log` |
| `rodar-testes-unitarios.bat` | `OK (239 tests)` em `Time: 7,907` → `PORTAO VERDE` | `t12-unitarios.log` |
| `compilar-e-rodar-bancada.bat` | `verificacoes: 66 \| falhas: 0` → `PORTAO VERDE` | `t12-bancada.log` |
| `validar-canal-atualizacao.bat` | `verificacoes: 132 \| falhas: 0`, com `[ok] todo arquivo de aparelho\ compila contra o SDK` → `PORTAO VERDE` | `t12-canal.log` |

Reconferido **depois** das cinco corridas e dos parágrafos desta seção (leitura das 14:44):
**8 `OK` / 3 `FAILED`**. Os três que se moveram são documentos — `BUILD.md`, `docs/00` e `docs/02`, este
último porque a tabela da seção 7 dele foi alinhada ao `t12` na mesma passada. Os sete `.java` seguem
`OK` no hash pinado, e markdown não entra em lista de fontes: o placar é do código congelado.

Saída **0** nos cinco. O `Time:` dos unitários (`7,704` na rodada anterior, `7,907` aqui) é o relógio, não
a contagem: os **239** se repetem. `EsquemaBanco.java` não entrou no lote porque não foi tocado, e isso
é provado no blob: `git rev-parse HEAD:…/dados/EsquemaBanco.java` e `git hash-object` do arquivo do disco
devolvem o mesmo `160b9bf62c2c`, com `public static final int VERSAO = 1;` na linha 42 — empacotar não
exige mexer no esquema, exige o que falta em §10.2.

O `gera-checksums.ps1` **não** entrou, `E:\CC_KEYS` não foi lido e a vitrine (`docs/index.html`,
`docs/assets/img/`, `README.md`) segue intocada por esta etapa. Às 14:39 daquela passada também não
existia `.apk` nenhum — isso mudou às 15:15 do mesmo dia com a casca Android (**§10.5**), e o artefato
que existe hoje é **debug**, nunca de release. Os **5** arquivos
soltos em `docs/assets/img/` (`mascote-eco-feliz.png`, `mascote-eco-curioso.png`, `mascote-eco-alerta.png`,
`mascote-eco-perfil.png`, `mascote-eco-folha-v2-alfa.png`, todos `??` no `git status` de 29/11) também não
são deste lote: a vitrine é do Site Builder (`docs/00` §13.19), e eles continuam sem commit.

### 10.5 A casca Android que compila (29/11/2026, 15:13–15:19 local)

Registro histórico: o APK dessa rodada foi sobrescrito pela v1 posterior; para o estado atual,
consulte a seção 10.6.

O item 3 de §10.2 pedia "a onda do Gradle", e a §4 respondia, seca, "**Não dá.**" — não havia projeto.
A resposta mudou. Foram escritos **14** arquivos novos em `android/` e o `assembleDebug` passou. Nada foi
commitado, nenhum `.apk` de release existe, `E:\CC_KEYS` não foi lido.

**A casca.** `settings.gradle` (`pluginManagement` + `dependencyResolutionManagement` +
`rootProject.name = 'caracore-eco'`), `build.gradle` (AGP **8.7.3**, `compileSdk 35`, `minSdk 24`,
`targetSdk 35`, Java **1.8** de fonte e alvo, `lint { abortOnError true }`, **zero dependência
externa**), `gradle.properties` (`useAndroidX=false`, `-Xmx2048m`), o wrapper do **Gradle 8.9**
(`gradlew`, `gradlew.bat`, `gradle/wrapper/`, jar de 43.504 B) e `keystore.properties.example`
(template; o arquivo real é ignorado e assinar é do Release Builder). `AndroidManifest.xml` declara
**uma** activity lançável (`.aparelho.TelaOperacaoLocal`), **um** serviço não exportado
(`.aparelho.ServicoTurnoLocal`) e `.aparelho.EcoAplicacao` como aplicação. Não há
`<uses-permission>`. Desde a onda do ícone de 29/11 (seção 10.8) o `<application>` leva
`android:icon="@mipmap/ic_launcher"` e `android:roundIcon="@mipmap/ic_launcher_round"`.
`res/` tem **onze** arquivos: `values/strings.xml`, só com os dois rótulos que o
manifesto precisa (`nome_do_app`, `nome_da_tela`), e os 10 PNG do ícone nas cinco
densidades.

**A ligação motor → banco.** `aparelho/OperacaoLocal.java` é o fio que §10.2 item 4 pedia: no
`onCreate()` da aplicação ele abre `EcoBanco` → `ProjetorBanco` → `RecomposerBanco`, semeia fuso,
política e as duas zonas padrão **só quando o arquivo não tem zona nenhuma**, e entrega o motor vivo
que o replay devolve (`recomposer.motorRecomposto(agora, projetor)`). Marcada a entrada, a linha da
tela sai do próprio `Sessao`: `contadorEmendas()` e `tempoEmendaCegoMs()`, isto é, a **Decisão 6** está
no caminho do app pelo mesmo método do caminho ao vivo (`Sessao.java:101`, `contarBuracoDeEmenda`), e o
replay passa pelo mesmo (`RecomposerBanco.java:445`). O painel lê o arquivo (`banco.contar("sessao" /
"transicao" / "leitura")`) e o motor lado a lado, que é exatamente o par que a prova de camada
(`ProvaCamadaDados.java`) já compara. `TelaOperacaoLocal` é montada em código, sem XML e sem `R.string`
— o passo `[2/3]` do `validar-canal-atualizacao.bat` compila `aparelho/` contra o `android.jar` **sem
`R` gerado**, e um `R.string` ali quebraria o instrumento. Por isso os rótulos dos botões são
constantes Java.

**Duas falhas que o build ensinou.** (1) `A string "--" não é permitido nos comentários` — AAPT não
aceita `--` dentro de comentário de XML; os comentários de `strings.xml` e `AndroidManifest.xml` foram
reescritos. (2) `Cannot resolve external dependency com.android.tools.build:aapt2 … because no
repositories are defined` em `processDebugResources` — era `settings.gradle` sem
`dependencyResolutionManagement`. Consertado, o build passou **sem baixar nada**.

### Placar medido

| Prova | Veredito lido no log | Log |
|---|---|---|
| `gradlew.bat assembleDebug --no-daemon` | `BUILD SUCCESSFUL in 41s`, **40** tarefas, **0** linhas de download, 3 avisos do javac (`source value 8 is obsolete` — esperado no alvo 1.8 com JDK 21) | `ferramentas/out/gradle-assemblodebug.log` |
| Artefato | `android/build/outputs/apk/debug/caracore-eco-debug.apk`, **134.147 B**, sha256 `25bbb2822baa942db44397bec4fc31221ed72b3d067919b131a11b54c9569b73` | `sha256sum` na árvore (o diretório `android/build/` é ignorado por `.gitignore:32`) |
| `aapt2 dump badging` | `package: name='br.com.caracore.eco' versionCode='1' versionName='0.0.0-bancada'`, `minSdkVersion:'24'`, `targetSdkVersion:'35'`, `application-label:'CaraCore Eco'`, lançável `.aparelho.TelaOperacaoLocal`, **0** linha `uses-permission`, única feature é o `faketouch` implícito, `densities: '160'` | `ferramentas/out/prova-apk-casca-29-11.log` |
| `aapt2 dump xmltree` | **3** componentes: `application` (linha 34), `activity` (41), `service` (52) com `exported=false` | mesmo log |
| `apksigner verify --print-certs` | saída **0**; `CN=Android Debug`, SHA-256 `27ffb6664017d07399ad6d3ae4f5d61ba1c69b26ac84c3dd43f2769150c97c90` — assinatura de **debug**, a mesma impressão que a bancada do Gaspar registra no APK debug desta máquina (fato da máquina, não do Eco). Não publicável: é o P-3 do roteiro. | `ferramentas/out/prova-apksigner-casca-29-11.log` |
| `validar-esquema.bat` | `PORTAO VERDE - 26 provas no banco, zero falhas` | `esquema-gradle-29-11.log` |
| `validar-camada-dados.bat` | `verificacoes: 96 \| falhas: 0` → `PORTAO VERDE` | `camada-dados-gradle-29-11.log` |
| `rodar-testes-unitarios.bat` | `OK (239 tests)` em `Time: 8,496` → `PORTAO VERDE` | `unitarios-gradle-29-11.log` |
| `compilar-e-rodar-bancada.bat` | `verificacoes: 66 \| falhas: 0` → `PORTAO VERDE` | `bancada-gradle-29-11.log` |
| `validar-canal-atualizacao.bat` | `verificacoes: 132 \| falhas: 0`, `6 pacotes \| 29 recusas`, com `[ok] todo arquivo de aparelho/ compila contra o SDK` → `PORTAO VERDE` | `canal-gradle-29-11.log` |

Os cinco portões saíram **0** (`ferramentas/out/roda-portoes-gradle.sh` é o chamador). O `OK (239 tests)`
é o mesmo número da rodada das 14:39: a casca não escreveu cartilha nova, e o `[ok] todo arquivo de
aparelho/ compila contra o SDK` é a prova de que os quatro `.java` novos passam pelo crivo do
`android.jar` no instrumento que a casa já tinha — o gate novo não inventou régua.

**ASCII.** O `gradlew` é o script oficial do Gradle 8.9 e traz **5** linhas não-ASCII de fábrica
(4, 37–40 — o `©` do cabeçalho e as aspas tipográficas da documentação de shell). Ele não foi editado
por esta onda. O jar do wrapper é binário e não deve ser contado como arquivo de texto ASCII.

**Congelado.** `ferramentas/out/congelado-gradle-29-11.txt` pinou **30** caminhos **antes** do disparo
(`lote-gradle-29-11.txt`): os **11** arquivos que já estavam sujos na árvore da rodada anterior, os
**14** novos da casca e os **5** PNG da vitrine, entram na lista justamente para se provar que não se
moveram. `sha256sum -c` deu **30/30 `OK`** antes das corridas. Relido no fechamento da etapa, depois da
propagação nos documentos: **26 `OK` / 4 `FAILED`**, e os quatro são documentos que registram esta própria
onda (`BUILD.md`, `docs/00`, `docs/01`, `docs/02`). Nenhum `.java`, `.gradle`, `.gradle.properties`,
`.xml`, `.bat`, `.jar` ou PNG se moveu depois do gate: o placar acima é do código congelado.

### O que a casca NÃO prova

* **Nada rodou em aparelho.** A tela foi compilada, nunca tocada. Isso é o bloco de validações que
  dependem de aparelho a partir do **V-58** na tabela de `docs/00` §14 — nenhuma linha dele fechou.
* **Nenhuma varredura.** `aparelho/` novo não chama `BluetoothAdapter` nem `ScanCallback` (medido:
  **0** ocorrências nos quatro arquivos); o BLE continua no domínio e nas guardas testadas, sem fio até
  a antena.
* **Nenhum canal.** `ClienteDeCanal` e `CacheDoCanal` não aparecem em nenhum dos quatro arquivos novos, e
  `AvisoDeNovidade` só é citado no javadoc de `TelaOperacaoLocal` (linha 30), nunca chamado. A `FaixaDeAviso`
  entra na tela pelo `aplicarMarca(rodape)` (linha 122) — só a marca da casa; o `aplicar` que mostra a
  novidade fica para a onda do canal.
* **Nenhuma instalação a partir do app.** `IntentDeInstalacao` recebe um `content://` pronto;
  o app não usa AndroidX e não há `FileProvider`, `res/xml/file_paths.xml` nem
  `REQUEST_INSTALL_PACKAGES` no manifesto. JUnit foi acrescentado depois, apenas para testes.
* **Naquela corrida o `lint` não foi executado.** A rodada v1 posterior o executou e encontrou erros
  de compatibilidade; o resultado está na seção 10.6, e a correção na raiz está na seção 10.7.
* **D-1 e V-68 continuam do dono.** `minSdk 24` convive com a limitação de Ed25519 em APIs antigas;
  as chamadas de `Base64` que o lint apontou foram resolvidas na raiz com o descodificador da casa
  (seção 10.7), o que não equivale a prova em aparelho. O serviço comum pode ser interrompido.
  Persistência e recomposição após interrupção não foram medidas no aparelho.
* O `versionName '0.0.0-bancada'` e a ausência de `distributionSha256Sum` eram fatos daquela casca.
  A rodada v1 definiu `1.0.0` e acrescentou a soma do wrapper; veja a seção 10.6.

### 10.6 Material local da v1 (29/11/2026)

A versão configurada e lida no APK de debug é `1.0.0`, com `versionCode 1`. O arquivo local tem
134.139 bytes e SHA-256 `72f7d9f3089bc238c61b493c0da0499595ab3486816aeab8bf440e8290844611`;
`dist/SHA256SUMS-bancada.txt` é apenas a soma dele, não um manifesto de distribuição. A verificação
com `aapt2` e `apksigner` está em `ferramentas/out/v1-prova-apk.log`: o certificado é `Android Debug`.
Não houve instalação em aparelho nem APK de release.

O wrapper Gradle 8.9 declara `distributionSha256Sum`
`d725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab`; o ZIP já presente no cache foi
conferido manualmente com a mesma soma. Isso não afirma que o wrapper revalidou uma distribuição já
extraída. A assinatura de release é opt-in, conforme seção 6, e não foi ensaiada com chave real.

| Verificação | Resultado lido | Log em `ferramentas/out/` |
|---|---|---|
| `assembleDebug` | sucesso, saída 0 | `v1-final-assembleDebug.log` |
| `testDebugUnitTest` | falhou na compilação: 11 erros para `com.sun.net.httpserver`; nenhum teste Gradle executado | `v1-final-testDebugUnitTest.log` |
| `lint` | 4 erros e 19 avisos; `Base64` nas APIs 24/25 | `v1-final-lint.log` |
| camada de dados | 96 verificações / 0 falhas | `v1-final-validar-camada-dados.log` |
| unitários da bancada | 239 testes / 0 falhas | `v1-final-rodar-testes-unitarios.log` |
| bancada de domínio | 66 verificações / 0 falhas | `v1-final-compilar-e-rodar-bancada.log` |
| esquema | 26 provas / 0 falhas | `v1-final-validar-esquema.log` |
| canal | 132 verificações / 0 falhas; código de `aparelho/` compilado contra SDK | `v1-final-validar-canal-atualizacao.log` |

Os cinco `.bat` tiveram saída 0; seus testes de bancada não substituem os testes Gradle que não
compilaram naquela rodada. O primeiro comando de chamada dos `.bat` estava incorreto e não os iniciou; os logs
`v1-*.log` dessa tentativa guardam o erro, e a tabela usa a rodada corrigida. Foram congeladas 101
entradas de código, build, instrumentos, vitrine e contrato de `dist/`, reconferidas 101/101 após as
corridas (`v1-congelado-rodada2.sha256` e `v1-congelado-rodada2-depois.log`). Os documentos de
registro não integram essa lista. A soma do APK voltou `OK` em `v1-final-soma-bancada.log`.

As duas linhas vermelhas desta tabela (`testDebugUnitTest` e `lint`) foram corrigidas na raiz no
mesmo dia 29/11/2026, e a tabela da seção 10.7 guarda o diagnóstico, a opção rejeitada e o placar da
rodada em que passaram. O APK descrito acima é o da rodada v1: o pacote mudou com a correção, e a
seção 10.7 registra o novo tamanho e a nova soma.

**Checklist de release P-1 a P-9:** P-1 a P-3 não foram fechados para release; a soma e o
certificado de debug não os substituem. P-4 a P-6 aguardam aparelho e, em P-5, método para release.
P-7 aguarda um SHA de pacote e seus portões; P-8 aguarda chave e canal reais; P-9 deve relacionar o
que continuar sem medição. A wiki só será acoplada depois de um pacote de release compilado e validado.
Nada foi enviado ou publicado nesta etapa.

### 10.7 Correção das duas verificações Gradle vermelhas (29/11/2026)

A rodada v1 (seção 10.6) fechou com `assembleDebug` verde e duas verificações vermelhas. Esta seção
registra o diagnóstico lido nos logs, a opção escolhida, as que foram recusadas e o placar da rodada em
que as duas passaram.

**Os 11 erros de `testDebugUnitTest`** são todos do mesmo tipo: `error:` em número de 11 linhas no log,
e a causa nomeada neles é `package com.sun.net.httpserver does not exist`. `compileDebugUnitTestJavaWithJavac`
compila os testes contra o `android.jar` da plataforma, e `com.sun.net.httpserver` é módulo do JDK
(`jdk.httpserver`) — não existe no jar android. Quem usava aquele servidor era a cartilha do cliente de
canal, `ClienteDeCanalTest`, escrita de propósito contra um servidor real em `127.0.0.1` (docs/01, seção
3.1). Bancada e Gradle olhavam o mesmo fonte com bibliotecas diferentes: o `.bat` compilava com o JDK e
passava, o Gradle não compilava.

**Os 4 erros de `lint`** são `NewApi`: a linha do resumo mede `Lint found 4 errors, 19 warnings`, e o log
imprime só a primeira falha — `ChaveDoCanal.java:72: Error: Call requires API level 26, or core library
desugaring (current min is 24): java.util.Base64#getDecoder [NewApi]`. As duas linhas chamadoras, lidas no
fonte, são `ChaveDoCanal.java:72` e `VerificadorDeCanal.java:146`, ambas `Base64.getDecoder().decode(...)`,
com `minSdk 24` declarado. O total caiu de 4 para 0 quando as duas chamadas saíram de cena, o que confirma
que eram elas.

**O que foi feito.** (a) A cartilha do cliente passou a usar um servidor HTTP/1.1 mínimo escrito à mão
sobre `java.net.ServerSocket` — transporte real, `bind` em porta efêmera de `127.0.0.1`, thread
*daemon*, corpo e cabeçalhos de verdade, e a mesma recusa de soquete fora de loopback. Não é dublê: o
`ClienteDeCanal` abre conexão de verdade contra ele. (b) Entrou
`android/src/main/java/br/com/caracore/eco/atualizacao/DescodificadorBase64.java`, descodificador
RFC 4648 canônico, puro, sem dependência, mais a cartilha `DescodificadorBase64Test`. As duas chamadas de
produção passaram a usar a classe da casa. A cartilha do cliente manteve os 23 casos e as 135 asserções que
já tinha — o que mudou foi o transporte por baixo, não o que se afirma.

**O que foi recusado, e por quê.** *Core library desugaring* (a saída que o próprio lint sugere) —
acrescenta uma dependência de tempo de execução ao APK só para decodificar base64. `android.util.Base64`
— não existe na JVM, e os cinco instrumentos de bancada compilam o mesmo fonte com `javac --release 8`
fora do Android; a casa já evita API de sistema onde pode (`FormatadorTempo.java:9` declara o mesmo
critério). `tools:ignore` e `lintOptions` relaxado — suprimir a checagem em vez de corrigir. Elevar o
`minSdk` — decisão D-1 do dono, e cortaria aparelho. Manter `com.sun.net.httpserver` com servidor
falso — a cartilha existe justamente para falar com um servidor real.

**Divergência medida do descodificador da casa contra o do JDK** (sonda em 29/11/2026): o `Base64`
básico do JDK aceita final de 2–3 letras sem preenchimento e aceita bits não-zero na letra final quando
há preenchimento. A casa recusa as duas. Direção segura — recusa o que o JDK deixaria passar — e cada
recusa tem caso próprio na cartilha, então a diferença está escrita e travada, não presumida.

**Placar da rodada, com a árvore congelada antes do disparo** (102 entradas em
`ferramentas/out/v2-congelado.sha256`; contra o congelado da v1: **97 idênticos / 4 movidos**, e os 4
são exatamente os arquivos que esta correção tocou — `android/build.gradle`, `ChaveDoCanal.java`,
`VerificadorDeCanal.java`, `ClienteDeCanalTest.java`). Saída 0 em cada log, gravada dentro dele.

| Verificação | Resultado lido | Log em `ferramentas/out/` |
|---|---|---|
| `assembleDebug` | sucesso em 41 s, saída 0 | `v2-final-assembleDebug.log` |
| `testDebugUnitTest` | sucesso em 52 s com `--rerun-tasks`; **251 testes / 0 falhas / 0 erros / 0 pulos** em 11 arquivos XML | `v2-final-testDebugUnitTest.log` |
| `lint` | sucesso em 1 min 3 s; **0 erros / 19 avisos** | `v2-final-lint.log` |
| unitários da bancada | `OK (251 tests)` | `v2-final-rodar-testes-unitarios.log` |
| canal | 132 verificações / **10 falhas**, todas de vitrine | `v2-final-validar-canal-atualizacao.log` |
| camada de dados | 96 verificações / 0 falhas | `v2-final-validar-camada-dados.log` |
| bancada de domínio | 66 verificações / 0 falhas | `v2-final-compilar-e-rodar-bancada.log` |
| esquema | 26 provas / 0 falhas | `v2-final-validar-esquema.log` |

Os 19 avisos do lint, por inspeção, são `DefaultLocale` 14, `SetTextI18n` 2, `QueryPermissionsNeeded` 1,
`DataExtractionRules` 1, `MissingApplicationIcon` 1. Nada foi desativado para chegar a zero erros.

**As 10 falhas do portão de canal não vêm desta correção.** A vitrine foi reescrita por outra frente no
meio da rodada e publicada: o arquivo em disco é, byte a byte, o blob de `8f7a75b` — "docs(vitrine):
reorganiza a loja do Eco para leitura em 5 segundos", 16:22:10 — 23.906 bytes e SHA-256 `df2f36f6…`,
contra `a5e30a9b…` do congelamento (o HEAD local, `5d6bb8d` das 15:47, ainda carrega o arquivo velho).
As dez linhas marcadas `FALHA` são todas promessas lidas na vitrine — o host da loja (`download.caracore.com.br`),
o caminho `/eco/`, os seis campos padronizados (`data-campo="versao|tamanho|sha256|certificado|publicado|instalar"`), o
endereço de disponibilidade do Transportes e o parágrafo de que o Eco funciona sem contratação. As duas
promessas de honestidade que a página nova manteve seguem `ok`: ela ainda se declara `sem-pacote` e não tem
link terminando em `.apk`. Nenhuma das dez falhas está no canal, no pacote ou na instalação. Prova isolada,
sem tocar no repositório: a mesma árvore copiada para fora, com a vitrine do congelamento no lugar, voltou
**132 verificações / 0 falhas / PORTÃO VERDE** (`v2-prova-vitrine-congelada.log`). A vitrine é superfície de
outro agente; nada foi alterado aqui nesse arquivo, e o portão continua vermelho até que se decida se a
página recupera os campos que o instrumento cobra ou se o instrumento é realinhado a ela — decisão do dono,
não deste lote.

**Mordidas provadas por mutação temporária** (cada uma desfeita e re-conferida byte a byte): afrouxar a
regra de bits de sobra → 1 vermelho (`bitsSobrandoNaUltimaLetraERecusado`); trocar o descodificador
rigoroso pelo tolerável → 3 vermelhos (`comprimentoQueNaoEMultiploDeQuatroERecusado`,
`espacoOuQuebraDeLinhaDentroDoTextoERecusado`, `payloadForaDoCanonicoRecusaNomeandoOCampo`); estragar o
pedido que sai do servidor de bancada → 1 vermelho (`pedidoQueSaiNaoCarregaNadaDoAparelhoNemDaLoja`);
estragar o caminho do 404 → 2 vermelhos (`gatewayDizNotFoundEIssoNaoERedeNemInvencaoDeVersao`,
`canalNaoPublicadoComCacheValidoMostraAMemoriaSemEsconderOQuatroZeroQuatro`). Logs
`v2-mordida-a.log` a `v2-mordida-d.log`.

**O pacote mudou.** O APK de bancada desta rodada tem **161.655 bytes**, SHA-256
`2d01f6815887aa968ced13cc13f38c97d5561538fd9292525ab5629ac8a4e92b`, gravado às 16:18:21, com cinco
`classes*.dex`; `dist/SHA256SUMS-bancada.txt` foi regravada com ele e conferida `OK` com saída 0
(`v2-final-soma-bancada.log`). O pacote da v1 (134.139 bytes, `72f7d9f3…`) foi sobrescrito pelo rebuild e
a bancada não guardou a lista de entradas dele, então os `+27.516 bytes` estão medidos mas **não
decompostos** — não se afirma aqui o que entrou em cada dex. Continua sendo APK de debug com certificado
`Android Debug`: nada foi assinado, empacotado de release, etiquetado, publicado ou enviado ao remoto.
O esquema segue `VERSAO = 1`, com o arquivo byte a byte igual ao HEAD.
(**Superado às 17:32 do mesmo dia pela onda do ícone, seção 10.8**: o pacote de bancada passou a
286.022 bytes, `469528406d…`, e o `dist/SHA256SUMS-bancada.txt` foi regravado com ele.)

### 10.8 O ícone do lançador, do PNG do mascote ao APK (29/11/2026, 16:40–17:36 local)

O app existia sem cara: até esta onda o `<application>` não declarava `android:icon`, e o
lint tinha a família `MissingApplicationIcon` acesa enquanto o mascote da casa já estava no
repo como `docs/assets/img/mascote-eco-frente.png` (**128.533 B**, RGBA **362×437**, lido
sem alterar — o `bbox` da alfa encosta nas quatro bordas da fonte). A onda gerou os mipmaps
desse PNG, ligou os dois atributos e provou o recurso dentro do APK.

**O que foi tocado** — 11 arquivos, nenhum de código Java:

| Arquivo | O que mudou |
|---|---|
| `android/src/main/AndroidManifest.xml` | `android:icon="@mipmap/ic_launcher"`, `android:roundIcon="@mipmap/ic_launcher_round"` e o bloco de comentário que registra as regras do desenho |
| `android/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png` | 5 arquivos novos: 3.448 / 6.411 / 9.900 / 18.088 / 28.019 B (**65.866 B**) |
| `android/src/main/res/mipmap-*/ic_launcher_round.png` | 5 arquivos novos: 3.125 / 5.532 / 8.559 / 15.556 / 23.477 B (**56.249 B**) |

O gerador é `ferramentas/out/gerar_icones.py` (Pillow), em `out/`, que o `.gitignore` barra
na linha 46 — não entra no lote nem no app. Regra do quadrado: arte em **84%** do lado,
centralizada, resto transparente. Regra do round: **disco** opaco na cor de papel da casa
(o mesmo `#F2EFE8` da vitrine, lido sem alterar) até a borda do círculo, arte a **70,7%** do
lado (o quadrado inscrito) por cima, e alfa final igual ao círculo — máscara desenhada 4× e
reduzida com Lanczos para a borda sair antialiasada.

**Duas lições medidas, não presumidas.** (1) A primeira máscara usou `putalpha(círculo)`,
que **substitui** a alfa da arte em vez de intersectá-la: dentro do círculo sobrou RGB preto
onde o boneco não tem tinta, e o ícone saiu com um disco preto atrás do mascote. Vi isso no
retrato composto (`ferramentas/out/v7-folha-claro.png`) antes de confiar no número, e a
fração opaca do arquivo batia com o disco, não com o boneco. Corrigido com
`ImageChops.multiply(alfa_da_arte, alfa_do_círculo)`. (2) Recortar **só a arte** pelo círculo
não produz silhueta circular: sobra transparente em toda a borda do disco, onde o personagem
não tem tinta. Foi o que deixou o lint da rodada v7 com **5 avisos** `IconLauncherShape`, e a
frase lida no relatório é literal — `Launcher icon used as round icon did not have a circular
shape`. **Declaração de erro de veredito:** a v7 fechou o trio com saída 0, mas a prova do
APK naquela rodada **não foi coletada** — o `cmd /c` devolveu `'\"C:/…\"' não é reconhecido
como um comando interno`, porque as aspas escapadas chegaram como parte do nome do programa —
e sem a prova eu registrei o round como corrigido. Chamando o executável direto do bash a
coleta funcionou, o relatório foi lido por família (`ferramentas/out/v8_lint_resumo.py`) e o
aviso estava lá. O disco de papel fechou o problema na raiz; nenhum check foi suprimido.

**A cor do disco foi escolhida por medida.** O corpo do mascote é `#104050` (59% dos pixels
opacos da fonte). Contraste WCAG: sobre `#2E7D32` = **2,19:1**, sobre `#0B5C3B` = **1,39:1**,
sobre o papel `#F2EFE8` = **9,77:1**. Verde ficou de fora por ilegível, não por gosto. O
**ícone adaptativo** (`mipmap-anydpi-v26` com camadas `foreground`/`background`) continua de
fora: a paleta formal da casa é decisão da onda 5 (docs/02, seção 4.7 e V-17 a V-24), e sem
ela o `mipmap-anydpi-v26/` segue com 0 arquivos.

**A máquina, registrada porque ela atrapalhou.** As três primeiras corridas do trio morreram
com `DOS 1455` / `os::commit_memory … 400556032` — a carga privada commitada do Windows
acabou, e quem segurava 44.767 MB era o *language server* do IDE vizinho, não o Gradle. A
receita que passou, sem pular, filtrar ou desativar teste nenhum: chamar `sh android/gradlew`
em vez de `.bat`, daemon com `-Dorg.gradle.jvmargs=-Xmx768m` e um init script **fora da
árvore** (`--init-script=ferramentas/out/v6_memoria.gradle`) que só encolhe a JVM forkada dos
testes (384 MB, SerialGC, metaspace 256 MB, code cache 64 MB).

**Gate da rodada, com a árvore congelada antes do disparo.** Denominador fixo: os **112**
caminhos de `ferramentas/out/v5-lista.txt` (lista, não glob). Contra o congelado da v7:
**6 MOVIDOS** / **106 IDÊNTICOS**, e os 6 são exatamente o que esta onda tocou — o manifesto e
os 5 `ic_launcher_round.png`. Nada de código Java mudou. Lista em
`ferramentas/out/v8-congelado.sha256`, conferida `OK` antes e depois (`v8-congelado-antes.log`
e `v8-congelado-depois.log`, saída 0 nos dois).

| Verificação | Resultado lido | Log em `ferramentas/out/` |
|---|---|---|
| `assembleDebug` | `BUILD SUCCESSFUL in 24s`, saída 0 | `v8-assembleDebug.log` |
| `testDebugUnitTest` (`--rerun-tasks`) | `BUILD SUCCESSFUL in 39s`; **251 testes / 0 falhas / 0 erros / 0 pulos** em 11 arquivos XML | `v8-testDebugUnitTest.log` |
| `lint` | `BUILD SUCCESSFUL in 47s`; **0 erros / 18 avisos** — `DefaultLocale` 14, `SetTextI18n` 2, `DataExtractionRules` 1, `QueryPermissionsNeeded` 1; `IconLauncherShape` **0**, `IconDuplicates` **0**, `MissingApplicationIcon` **0** | `v8-lint.log`, `v8-prova-apk.log` |
| `validar-esquema.bat` | `26 provas no banco, zero falhas` → `PORTAO VERDE` | `v8b-esquema.log` |
| `validar-camada-dados.bat` | `96 \| 0` → `PORTAO VERDE` | `v8b-camada.log` |
| `rodar-testes-unitarios.bat` | `OK (251 tests)` em `Time: 6,801` → `PORTAO VERDE` | `v8b-unitarios.log` |
| `validar-canal-atualizacao.bat` | `132 \| 0`, `6 pacotes \| 29 recusas`, com `[ok] todo arquivo de aparelho/ compila contra o SDK` → `PORTAO VERDE` | `v8b-canal.log` |
| `compilar-e-rodar-bancada.bat` | `66 \| 0` → `PORTAO VERDE` | `v8b-bancada.log` |

Os cinco instrumentos de bancada foram reexecutados **na árvore exata da v8** (rodada `v8b`,
saída 0 em cada um) porque a corrida anterior, `v7b`, tinha rodado com o round ainda sem
disco. Eles não leem PNG nenhum — o único arquivo da vitrine que entra neles é
`docs/index.html`, conferido pelo pin abaixo —, mas o placar acima é da árvore final, não
herdado da vizinha.

**Prova dentro do APK** (`v8-prova-apk.log`, com o `aapt2` chamado direto):
`package: name='br.com.caracore.eco' versionCode='1' versionName='1.0.0'`;
`application-label:'CaraCore Eco'`; as cinco linhas `application-icon-{160,240,320,480,640}`
apontando para `res/mipmap-*-v4/ic_launcher.png`; `launchable-activity`
`br.com.caracore.eco.aparelho.TelaOperacaoLocal`. No `aapt2 dump xmltree --file
AndroidManifest.xml` do próprio pacote, o `<application>` traz `icon(0x01010002)=@0x7f010000`
e `roundIcon(0x0101052c)=@0x7f010001`. As 10 entradas de ícone estão no zip e o hash de cada
uma é **IGUAL** ao do arquivo na árvore (10/10, `ferramentas/out/v8_hash_entradas.py`).
`apksigner verify --print-certs`: saída 0, `CN=Android Debug`, SHA-256
`27ffb666…c97c90` — assinatura de **debug**, então o P-3 do roteiro continua aberto.

**O pacote mudou.** APK de bancada: **286.022 bytes**, SHA-256
`469528406dba4cc12e3ecb0ce5ae6f06ac0113066c7e12372bd89823b6c54193`, gravado às 17:32:48.
`dist/SHA256SUMS-bancada.txt` foi regravada com ele: a conferência **antes** deu `FAILED`
(saída 1 — tinha de dar, porque o arquivo mudou) e **depois** deu `OK` (saída 0), em
`v8-soma.log`. Aritmética do crescimento, medida e não decomposta por entrada: os 10 PNG
somam **122.115 B** e o pacote cresceu **124.367 B** sobre os 161.655 B da seção 10.7; os
2.252 B restantes são alinhamento de entradas e manifesto binário, e não se afirma aqui o que
entrou em cada um.

**Intactos, com prova.** `EsquemaBanco.java` com `public static final int VERSAO = 1;` na
linha 42 e `git status --porcelain` vazio para o arquivo. Pin da vitrine
`6a1e065b407b8f804ba31f7cf9c983e4d700b9b5a8ab26ef33ac734220b2002f` conferido `OK` antes e
depois do gate — esta onda não tocou `docs/index.html` nem os PNG da vitrine. Nada foi
commitado, enviado ao remoto, etiquetado, publicado ou assinado: o `HEAD` continua `5d6bb8d`
(29/11 15:47, `fix(vitrine): descreve o mascote para leitores de tela`) com 32 arquivos sem
rastreamento e 17 modificados — as duas contagens vêm de `git ls-files --others --exclude-standard`
e `git diff --name-only`; o `git status --short` da mesma árvore lista **38** linhas porque ele
agrupa diretório inteiro (`android/gradle/`, `android/src/main/res/`) em uma entrada só.
**Vencido ainda no mesmo dia, por outra frente:** às 18:39 o `HEAD` passou a `c937ad4`
(`docs(vitrine): recoloca a ficha de disponibilidade e o aviso com data no index do Eco`), enviado ao
remoto, e as contagens ficaram **32 sem rastreamento / 16 modificados / 37 linhas**. A régua congelada
de 17:32 também deixou de bater byte a byte às 18:43 (**99 `OK` / 13 `FAILED`**) por um `checkout` que
reescreveu a árvore suja em CRLF — substância preservada, medida na seção 10.11.

**Reconferência depois dos documentos (rodada `v9`).** Os três textos internos que esta onda
reescreveu — `BUILD.md`, `docs/00-alinhamento-produto-e-arquitetura.md` e
`docs/02-tecnico.md` — foram editados **depois** do congelamento de 17:32, então a régua foi
reaplicada na árvore atual: `sha256sum -c ferramentas/out/v8-congelado.sha256` deu **112 `OK`
/ 0 `FAILED`** (saída 0, `ferramentas/out/v9-pos-docs.log`, 17:42). Nenhum pino de código,
de recurso ou da vitrine se moveu com a redação, ou seja, o placar das tabelas acima continua
sendo a árvore que está no disco. Os `mtime` provam o sentido da edição: `AndroidManifest.xml`
17:30:27 e o APK 17:32:48, ambos anteriores a `docs/02` 17:37:20, `docs/00` 17:39:43 e
`BUILD.md` 17:39:53.

**Erro de instrumento meu, declarado.** A primeira conferência do checksum de bancada nesta
revisão rodou da raiz do repositório e deu `FAILED open or read`: o arquivo grava
`../android/build/...`, caminho relativo ao `dist/`. Relançado de dentro do `dist/`, saiu
`OK` com saída 0 — o pacote não mudou, quem estava errado era o diretório de chamada. É o
mesmo tropeço já registrado no `.bat` de `ferramentas/`: instrumento com caminho relativo só
vale rodado de onde ele foi escrito para estar.

**O que esta onda NÃO prova.** Pixel na tela de um celular: não há aparelho em
`adb devices`, então o que está provado é o recurso **empacotado e associado ao pacote**, não
o desenho que o lançador do lojista mostra. Ícone adaptativo, recorte pela máscara do
Android 8+ e o `monochrome` do Material You também não foram medidos.

### 10.9 Roteiro de teste em aparelho (tarefa #95)

O roteiro abaixo está pronto para colar no **PowerShell** da máquina do dono, na ordem.
Ele foi escrito contra valores medidos nesta máquina em 29/11 às 18:33, não de cabeça:

| Pré-requisito | Medido | Consequência prática |
| --- | --- | --- |
| `adb` | 1.0.41, versão `36.0.2-14143358`, em `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe` | o `where adb` devolveu **saída 1** (não está no PATH) → chamar pelo caminho, guardado na variável `$A` |
| `adb devices -l` | 18:33 → `List of devices attached` **vazio**, saída 0 | nenhum passo `[3]` em diante foi executado; nada aqui é resultado de aparelho, é roteiro |
| `sqlite3` | `where sqlite3` → saída **1** (ausente) | o passo `[10]` devolve o `.db` para cá; a leitura SQL é feita aqui, não na sua frente |
| `build-tools\36.1.0` | contém `aapt2.exe`, `apksigner.bat`, `zipalign.exe` | a conferência do pacote antes de instalar funciona sem instalar nada |
| plataformas SDK | `android-27`, `-33`, `-35`, `-36` | o APK pede `minSdk 24` → qualquer aparelho Android 7+ instala este pacote |
| `android/src/main/java` | **0** ocorrências de `android.util.Log`, `Log.d/v/i/w/e` ou `System.out` | o `logcat` não traz nenhuma linha escrita pelo Eco; o que se coleta é o que o sistema fala do app (início, queda, SQLite), e a prova visível é o painel da tela |
| pacote de bancada | 286.022 B, SHA-256 `469528406dba4cc12e3ecb0ce5ae6f06ac0113066c7e12372bd89823b6c54193` | o passo `[4]` confere o arquivo que vai para o celular antes de ele sair da pasta |

**Nomes que o aparelho vai mostrar** (lidos do código, não decorados): rótulo do lançador
`CaraCore Eco` (`res/values/strings.xml`, `nome_do_app`), título da tela `Operacao local`
(`nome_da_tela`), pacote `br.com.caracore.eco`, activity
`br.com.caracore.eco.aparelho.TelaOperacaoLocal`, banco `caracore_eco.db` (esquema v1),
batida do relógio de **30 s** (`ServicoTurnoLocal.PASSO_MS`), e os três botões
`Marcar entrada` / `Marcar saida` / `Reler o arquivo` com os campos já preenchidos `TAG-01` e
`SALAO`.

---

**[1/10] Aponte o `adb` uma vez por janela.**

```powershell
$A = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $A version
```

Esperado: `Android Debug Bridge version 1.0.41` (é o que está instalado aqui).

**[2/10] Ligue a depuração USB no celular.** Configurações → Sobre o telefone → toque 7 vezes em
"Número da versão" → volte → Sistema → Opções do desenvolvedor → **Depuração USB** ligado.
Conecte o cabo numa porta de dados (algumas portas de hub só carregam).

**[3/10] Confira o aparelho.**

```powershell
& $A devices -l
```

Esperado: uma linha terminando em `device`. Se aparecer `unauthorized`, aceite a janela
"Permitir depuração USB" no celular e repita o comando. Se não aparecer nada, o problema é
cabo/porta/driver -- não é o app.

**[4/10] Confira o pacote antes de ele sair do computador.**

```powershell
Get-FileHash -Algorithm SHA256 "D:\onedrive\dev\caracore-eco\android\build\outputs\apk\debug\caracore-eco-debug.apk"
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.1.0\aapt2.exe" dump badging "D:\onedrive\dev\caracore-eco\android\build\outputs\apk\debug\caracore-eco-debug.apk" | Select-String -Pattern "^package:|^application-label|^application-icon|launchable-activity|^application-debuggable"
```

Esperado: o hash igual ao da tabela; `versionCode='1' versionName='1.0.0'`;
`application-label:'CaraCore Eco'`; as cinco linhas `application-icon-{160,240,320,480,640}`
apontando para `res/mipmap-*-v4/ic_launcher.png`; `launchable-activity`
`br.com.caracore.eco.aparelho.TelaOperacaoLocal`; `application-debuggable` presente (é isso que
libera o passo `[10]`).

**[5/10] Instale por cima, sem limpar nada.**

```powershell
& $A install -r "D:\onedrive\dev\caracore-eco\android\build\outputs\apk\debug\caracore-eco-debug.apk"
```

Esperado: `Success`. Se vier `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, existe no celular um pacote de
mesmo nome assinado por **outra chave** (acontece quando um ensaio antigo usou outra máquina).
O contorno é `& $A uninstall br.com.caracore.eco`, e isso **apaga o dado do ensaio** -- só rode
depois de dizer que pode.

**[6/10] Confirme o que o sistema registrou.**

```powershell
& $A shell dumpsys package br.com.caracore.eco | Select-String -Pattern "versionName","versionCode","codePath","flags"
```

Esperado: `versionName=1.0.0`, `versionCode=1`, `codePath=/data/app/...`. Se o `flags` trouxer
`DEBUGGABLE`, a rota do passo `[10]` está aberta.

**[7/10] Veja o ícone do mascote -- com prova, não com impressão.**
Abra a gaveta de apps e procure **CaraCore Eco**. Depois registre a tela:

```powershell
& $A shell screencap -p /sdcard/eco-gaveta.png
& $A pull /sdcard/eco-gaveta.png "D:\onedrive\dev\caracore-eco\ferramentas\out\"
```

Esperado: o boneco do Eco, inteiro, sem cantal cortado, sobre o fundo do lançador. Detalhe que a
casa já sabe e o aparelho vai mostrar: **não existe ícone adaptativo** (nenhum
`mipmap-anydpi-v26`), então num lançador do Android 8+ o sistema recorta o quadrado na máscara
dele -- círculo, losango ou squircle. Se um canto do boneco sumir no lançador, o recorte é do
sistema, e a onda que resolve é a do ícone adaptativo (docs/02, V-17 a V-24). Não use
`exec-out screencap -p > arquivo.png` no PowerShell 5.1: o `>` re-codifica bytes e o PNG nasce
quebrado -- daí o `screencap` para `/sdcard` e o `pull`.

**[8/10] Abra a tela e rode o fluxo básico.**

```powershell
& $A logcat -c
& $A shell am start -n br.com.caracore.eco/.aparelho.TelaOperacaoLocal
```

Toque na tela, nesta ordem, olhando o painel monoespaçado:

| O que você aperta | O que a tela tem de mostrar |
| --- | --- |
| `Marcar entrada` (campo já vem `TAG-01` / `SALAO`) | linha nova no painel: `abertas do motor: 1 \| TAG-01 em SALAO ha 0min emendas=0 cegoEmenda=0s`, e `no arquivo: sessoes=1 transicoes=1 ...` subiu junto |
| trocar a zona para `SAO` e apertar `Marcar entrada` | `recusa: ...` com nome do problema, **sem** fechar o app -- a tela não inventa zona padrão |
| apagar a etiqueta e apertar `Marcar entrada` | `recusa: digite o codigo da etiqueta antes de marcar entrada` |
| `Marcar saida` | `SAIDA TAG-01 -> ...` e a sessão sai de `abertas do motor` |
| `Reler o arquivo` | `ultima acao: motor montado so com o que esta no arquivo` e as linhas continuam as mesmas -- é o fio `motor -> projetor -> arquivo -> recompositor` provado no celular |
| deixar a tela na frente por ~70 s | `relogio: ticks=` sobe pelo menos 2 (batida de 30 s) e `escritas=`/`saltos=` andam |
| fechar o app de vez e reabrir | `arquivo caracore_eco.db (esquema v1) - ja existia` (na 1ª abertura aparece `casinha semeada agora`), e o turno volta do disco com os mesmos números |

Registre duas telas: uma depois de `Marcar entrada` e outra depois de `Reler o arquivo`.

```powershell
& $A shell screencap -p /sdcard/eco-tela-entrada.png
& $A pull /sdcard/eco-tela-entrada.png "D:\onedrive\dev\caracore-eco\ferramentas\out\"
```

**[9/10] Se algo falhar, colete a fala do sistema.** O app não escreve log nenhum, então o que
serve é o que o Android diz dele:

```powershell
& $A logcat -d -v time | Tee-Object -FilePath "$env:TEMP\eco-logcat.log" | Select-String -Pattern "caracore","AndroidRuntime","SQLite","FATAL","ANR"
```

Mande o arquivo `$env:TEMP\eco-logcat.log` (leio daqui). Se o celular mostrou "app parou",
junte também `& $A shell dumpsys activity recents | Select-String -Pattern "caracore"`.

**[10/10] Retire o banco de ensaio (só porque este pacote é depurável) e fecho.**

```powershell
& $A shell run-as br.com.caracore.eco ls -l databases/
& $A exec-out "run-as br.com.caracore.eco cat databases/caracore_eco.db" | Set-Content -Encoding Byte -Path "$env:TEMP\eco-celular.db"
Get-FileHash -Algorithm SHA256 "$env:TEMP\eco-celular.db"
```

Esperado: `caracore_eco.db` com tamanho acima de zero, e um arquivo de ~páginas de 4 KB aqui.
Como o `sqlite3` não existe nesta máquina, o arquivo vem para `ferramentas/out/` e a consulta é
feita daqui com o mesmo `SELECT` do checklist P-5. Limpeza do aparelho (apaga o ensaio, avise
antes): `& $A uninstall br.com.caracore.eco`.

**O que este roteiro prova que a bancada não prova.** Pixel real do ícone no lançador e o
recorte da máscara do sistema (V-22/V-23 nunca medidos), a instalação física sobre o pacote
(`V-58`), o SQLite do Android escrevendo o que o `ExecutorSqlite3` de bancada escreve, e o
`run-as` -- que hoje é **roteiro proposto, ainda não validado** (BUILD.md, P-5). **O que ele não
prova:** nada de BLE (a casca não tem leitor), nada de canal de atualização (sem `INTERNET` e sem
chave), e nada de release: o pacote é assinado com a chave de **debug** do `Android SDK`.

### 10.10 Estabilidade do pacote e o caminho da assinatura (tarefas #94 e o passo 1 da onda)

**O trio, reexecutado na árvore da v10 (18:32, congelado 112/112 `IDENTICO` contra a v8 — às 18:43 a
mesma lista deu 99/13 por CRLF introduzido por um `checkout` de outra frente, com a substância provada
na seção 10.11).** **Reexecutado às 18:57--18:58 na árvore reescrita em CRLF, com o language server do IDE
fechado pelo dono: o `testDebugUnitTest` que estava vermelho virou `BUILD SUCCESSFUL in 53s` na mesma
árvore com o mesmo comando -- a régua da seção 10.11 continuou 112/112 `IDENTICO` antes e depois das duas
chamadas.** Das três linhas, só o teste foi reexecutado depois do `checkout`: `assembleDebug` e `lint`
seguem com o veredito das 18:32, medido na árvore em LF (a diferença provada em 10.11 é de EOL, e o APK
não foi reempacotado -- `mtime` 17:32:48).

| Tarefa | Resultado | Prova |
| --- | --- | --- |
| `assembleDebug` | `BUILD SUCCESSFUL in 34s` | `ferramentas/out/v10-assembleDebug.log` |
| `testDebugUnitTest` | às 18:33: **`BUILD FAILED in 43s`** -- `Could not reserve enough space for object heap` nos executores de teste 6 a 9, **zero teste falho**. Reexecutado às 18:57 na mesma árvore com memória liberada: **`BUILD SUCCESSFUL in 53s`**, `--rerun-tasks`, **251 testes / 0 falhas / 0 erros / 0 pulos** em 11 arquivos XML | `ferramentas/out/v10-testDebugUnitTest.log`, `ferramentas/out/v14-testDebugUnitTest.log` |
| `lint` | `BUILD SUCCESSFUL in 28s` -- **0 erros / 18 avisos**, com `IconLauncherShape 0`, `IconDuplicates 0`, `MissingApplicationIcon 0` | `ferramentas/out/v10-lint.log` |

**Quem derrubou o teste não é o código, é a máquina.** Medido no minuto da falha: commit livre
do Windows em 1.018.112 KB (~994 MB) às 18:33 e **281.896 KB (~275 MB) às 18:37**, com
1.387.424 KB (~1,3 GB) de RAM física livre. O maior consumidor de memória privada é o language
server Java do IDE vizinho -- `java` PID **28348**, `redhat.java-1.58.0`, iniciado em 26/11 às
17:55 com **`-Xmx64G`**, segurando 46.940.790.784 B (~43,7 GB) de bytes privados. É o mesmo
achado da rodada v6 (`ferramentas/out/v6_memoria.gradle`, cabeçalho), agravado. Eu não matei
processo de outro dono: parei só o meu driver e registrei o estado. Os relatórios de queda
(`hs_err_pid17760.log`, `hs_err_pid6176.log`, `hs_err_pid12720.log`, `replay_pid17760.log`)
foram movidos da raiz do repositório para `ferramentas/out/`, que o `.gitignore` já barra -- a
raiz voltou a ficar limpa (`ls hs_err_pid*.log` = 0).

**Bloqueio resolvido pelo dono às 18:55, e a tese provada.** O dono fechou o language server do
IDE. A reserva livre de commit medida antes da chamada era **4.376.384 KB (~4,17 GB)**, contra os
281.896 KB (~275 MB) das 18:37; depois, 4.467.728 KB (`ferramentas/out/v13-pos-checkout-com-memoria.log`,
`ferramentas/out/v14-depois.log`). Com esse espaço, o **mesmo comando** que tinha caído passou:

```bash
export JAVA_HOME="C:\\Program Files\\Java\\jdk21.0.11_10"
export ANDROID_HOME="C:\\Users\\chmul\\AppData\\Local\\Android\\Sdk"
export MSYS_NO_PATHCONV=1
sh android/gradlew -p android --no-daemon \
  --init-script='D:\onedrive\dev\caracore-eco\ferramentas\out\v6_memoria.gradle' \
  -Dorg.gradle.jvmargs=-Xmx768m testDebugUnitTest --rerun-tasks
```

(o script drivers é `ferramentas/out/v14_gate.sh`; a mesma forma serve para o `assembleDebug`, o
`lint` e o ensaio B abaixo). `BUILD SUCCESSFUL in 53s`, saída **0**, e os 11 XMLs de resultado somam **tests=251 failures=0
errors=0 skipped=0** (`ferramentas/out/v14-testDebugUnitTest.log`). Então o vermelho das 18:33 era
mesmo a máquina: mesmo código, mesmo comando, mesmo `--rerun-tasks`, resultado verde. Nenhum check
foi desativado ou suprimido para chegar aí.

**A compensação, com o instrumento da casa.** Os mesmos 251 casos correm pelo portão puro de JVM
(da bancada, sem o fork do Gradle): `ferramentas/rodar-testes-unitarios.bat` devolveu
`OK (251 tests)` em `Time: 7,15` → `PORTAO VERDE`, saída 0 (`ferramentas/out/v10b-unitarios.log`),
e `validar-esquema.bat` devolveu **26 provas / zero falhas**, saída 0
(`ferramentas/out/v10b-esquema.log`). Então: a suíte está verde na árvore atual; o que não
coube aqui foi o JVM de 384 MB que o Gradle filha para executá-la.

**Dois erros meus, declarados.** (1) A primeira chamada do v10b rodou **sem**
`MSYS_NO_PATHCONV=1`: o `/c` virou caminho, o `cmd` abriu interativo e devolveu **saída 0 sem
executar o `.bat`** -- um falso verde que só virou medição de verdade na reexecução com a
variável. (2) `apksigner.bat | head -5` devolveu `EXITCODE=0` enquanto a JVM tinha caído com
DOS 1455: saída de pipe não é saída do programa. A saída real, medida sem pipe, é **1** -- e ela
só passou a ter log próprio às 19:02, na rodada v15 (parágrafo do ensaio A). **(3) Achado desta
revisão:** a mesma falha (2) tinha contaminado o texto do ensaio A, que citava o veredito
`DOES NOT VERIFY` apontando para `v10d-release.log`, arquivo onde o que está gravado é a queda do
`apksigner` com `EXITCODE_VERIFY=0`. O veredito era o certo e a origem era falsa; reexecutei e
troquei a referência. Regra que fica: **citar log que contém a linha, não log do mesmo minuto.**

**O pacote não mudou com o resto do trio.** `assembleDebug` não reempacotou nada: o APK continua
com `mtime 17:32:48`, **286.022 B** e `sha256 469528406dba4cc12e3ecb0ce5ae6f06ac0113066c7e12372bd89823b6c54193`;
`dist/SHA256SUMS-bancada.txt`, conferido **de dentro do `dist/`**, deu `OK` com saída 0
(`ferramentas/out/v10-antes.log`, `v10-soma.log`). Dentro do pacote, a prova refeita com `aapt2`
(`ferramentas/out/v10c-prova-apk.log`): as cinco linhas `application-icon-{160,240,320,480,640}`,
`application-label:'CaraCore Eco'`, `application-debuggable`, `launchable-activity`
`br.com.caracore.eco.aparelho.TelaOperacaoLocal`, `icon(0x01010002)=@0x7f010000`,
`roundIcon(0x0101052c)=@0x7f010001`, `resources.arsc` de 1.788 B e **10/10 entradas de ícone com
hash `IGUAL` ao arquivo da árvore**. `EsquemaBanco.java:42` segue
`public static final int VERSAO = 1;` com `git status --porcelain` vazio para o arquivo, e o pin
da vitrine `6a1e065b…` continua `OK`. **Re-medido às 18:43:** o `mtime` e o sumário do `docs/index.html`
no disco mudaram (**`aad375c0…`**, 27.021 B), e o motivo é EOL, não conteúdo — o mesmo arquivo com o
`CR` removido devolve exatamente `6a1e065b…` (seção 10.11).

**Ensaio A -- `assembleRelease` sem a flag de assinatura (medido).** O `build.gradle` monta o
empacotamento de release mesmo sem chave, e o pacote saiu no disco **antes** de o daemon cair:
`android/build/outputs/apk/release/caracore-eco-release-unsigned.apk`, **221.860 B**, 18:35,
`sha256 af3fcdfbfadd30d5eec0f388d2db6f35f502b1f9e7b4a12a73ac9b1e13da1ab7`, `unzip -t` sem erros.
Lido por `aapt2`: `versionCode='1' versionName='1.0.0'`, `minSdkVersion:'24'`,
`targetSdkVersion:'35'`, `application-label:'CaraCore Eco'`, a activity certa e **sem**
`application-debuggable` -- a casca de release não é depurável, como tem de ser. E
`apksigner verify` devolve **`DOES NOT VERIFY` + `ERROR: Missing META-INF/MANIFEST.MF` com saída 1**
(o mesmo com `--print-certs`), medido às **19:02** com o contorno de JVM pequena, `java -Xmx96m
-XX:+UseSerialGC -jar .../36.1.0/lib/apksigner.jar`, reserva livre no disparo 4.411.380 KB:
`ferramentas/out/v15-verify.log`, `v15-verify-certs.log`, alvo em `v15-alvo.log`
(`af3fcdfbfadd30d5eec0f388d2db6f35f502b1f9e7b4a12a73ac9b1e13da1ab7`, 221.860 B, 18:35:14).
`zipalign -c -v 4` pelo `.exe` da build-tools fechou `Verification successful`, saída **0**
(`ferramentas/out/v15-zipalign-exe.log`). **Correção declarada:** a rodada das 18:36 não conseguiu medir
isso -- o `apksigner` de lá caiu com DOS 1455 e o wrapper gravou `EXITCODE_VERIFY=0` /
`EXITCODE_CERTS=0` sobre a JVM morta (`ferramentas/out/v10d-release.log`, linhas 26-33). **Saída zero de
um processo que não nasceu não é veredito**: o texto anterior citava o resultado certo vindo do log
errado, e por isso foi reexecutado. Log do `unzip -t` e do `aapt2`: `ferramentas/out/v10d-release.log`.
É o comportamento escrito em `android/build.gradle:57-77`: sem `-PecoAssinarRelease=true`, o bloco de
assinatura nem é montado, e o pacote sai sem `META-INF`.

**Achado novo, e ele muda instrumento: no pacote de release o caminho do recurso é encurtado.**
O mesmo `application-icon-480` que no debug é `res/mipmap-xxhdpi-v4/ic_launcher.png` aparece no
release como `res/RJ.png` (e `res/9w.png`, `res/yn.png`, `res/FS.png`, `res/o-.png`), então um
`unzip -l | grep -c mipmap` devolve **0** num APK de release sem que falte ícone nenhum. A
âncora correta para conferir ícone em qualquer variante é o `xmltree`
(`icon(0x01010002)=@0x7f010000` / `roundIcon(0x0101052c)=@0x7f010001`) junto das cinco linhas
`application-icon-*` do `badging` -- não o literal do caminho.

**Ensaio B -- `assembleRelease -PecoAssinarRelease=true` sem `android/keystore.properties`: medido
às 18:58.** `sh android/gradlew -p android --no-daemon --init-script=... -Dorg.gradle.jvmargs=-Xmx768m
assembleRelease -PecoAssinarRelease=true` devolveu **`BUILD FAILED in 22s`, saída 1**, com
`FAILURE: Build completed with 2 failures.`:

- falha 1 -- `* Where: Build file 'D:\onedrive\dev\caracore-eco\android\build.gradle' line: 29`,
  `A problem occurred evaluating root project 'caracore-eco'.` e a mensagem da casa,
  **`A assinatura de release exige android/keystore.properties`**;
- falha 2 -- `A problem occurred configuring root project 'caracore-eco'. > compileSdkVersion is not
  specified. Please add it to build.gradle`, que é **cascata**: a exceção da linha 29 interrompe a
  avaliação do script, então o `compileSdk` nunca chega a ser registrado. Não é outro defeito.

As duas ocorrências são na fase `CONFIGURING`, antes de qualquer task de compilação -- ou seja, o gate
recusa **antes** de produzir pacote, e nenhum `.apk` de release assinado apareceu no disco: o fechamento
da rodada lista só o `caracore-eco-release-unsigned.apk` das 18:35 e o de debug
(`ferramentas/out/v14-depois.log`). A exceção lida em `android/build.gradle:28-36` deixa de ser
inferência: o caminho todo está provado por execução. Log:
`ferramentas/out/v14-ensaio-B-flag-sem-keystore.log` (reserva livre no disparo: 4.334.996 KB).

**O que falta para um pacote de release assinado, com o dono de cada peça.**

1. **A chave do Eco não existe.** `android/keystore.properties` está ausente (medido:
   `No such file or directory`), `android/keystore.properties.example` é só o modelo, e
   `.gitignore:18-19,24` barram `*.jks`, `*.keystore` e `keystore.properties`. O `E:\CC_KEYS`
   **não foi aberto** nesta onda, e nenhum material privado foi lido.
   **(não confundir com a chave do canal: a pública Ed25519 do canal está colada na árvore desde
   05/12/2026 — `atualizacao/ChaveDoCanal.java:46`, seção 15.12 do `docs/01`. O que não existe é a
   de assinatura de pacote, que é a deste item.)**
2. **A chave da casa que a família tem é de outro produto** -- o `gaspar-release.jks` de
   11/11/2026 (custódia registrada na linha Gaspar). Assinar o Eco com a chave do Gaspar é
   decisão nova (dois produtos com o mesmo assinador), não atalho técnico, e é do dono.
3. **Senhas são do dono.** O arquivo preenchido nasce local, com senha digitada por ele, sem
   passar por chat, log ou commit -- a mesma regra que a casa usa para a senha de app do SMS.
4. **Custódia e perda.** Antes do primeiro pacote assinado, o dono decide onde a chave mora e
   qual é a cópia. Um `.apk` assinado só atualiza no aparelho que já tem aquela chave: perder a
   chave significa recomeçar a instalação do zero em cada celular da loja.
5. **Máquina com folga.** `apksigner.bat` pede ~382 MB de espaço contíguo e caiu com DOS 1455
   aqui; o contorno medido nesta onda foi `java -Xmx96m -XX:+UseSerialGC -jar
   "%LOCALAPPDATA%\Android\Sdk\build-tools\36.1.0\lib\apksigner.jar"`. Para o build de release em
   si, o ideal é liberar commit (fechar/limitar o language server do IDE) antes de rodar -- **feito
   pelo dono às 18:55 e provado**: com 4.376.384 KB livres, o `testDebugUnitTest` e o ensaio B
   acima rodaram sem queda de JVM e sem crash log novo na raiz.
6. **Fronteira.** Copiar para `dist/`, renomear para `caracore-eco-<versao>.apk`, gerar
   `SHA256SUMS.txt`, publicar release e alimentar o canal são atos do **Release Builder** com
   autorização do dono (seção 6 e `docs/00` seção 13.20) -- não desta.

**Comandos prontos, com a autorização nomeada.** Gerar a chave (roda na sua frente, a senha não
chega aqui):

```powershell
& "C:\Program Files\Java\jdk21.0.11_10\bin\keytool.exe" -genkeypair -v -keystore "$env:USERPROFILE\Documents\caracore-chaves\eco-release.jks" -alias caracore-eco -keyalg RSA -keysize 2048 -validity 10000
```

Preencher `D:\onedrive\dev\caracore-eco\android\keystore.properties` (copiado do
`keystore.properties.example`, quatro campos, fora do git), e então -- **depois** de você dizer
`pode assinar o release` -- eu executo:

```powershell
cmd /c "set JAVA_HOME=C:\Program Files\Java\jdk21.0.11_10&& set ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk&& android\gradlew.bat -p android --no-daemon assembleRelease -PecoAssinarRelease=true"
```

e devolvo `apksigner verify --print-certs` do pacote assinado, o `sha256sum` e o tamanho, sem
copiar nada para `dist/` e sem tocar no canal.

### 10.11 A árvore foi reescrita por um `checkout` de fora desta onda (18:37) — EOL, não substância

**O que apareceu no fechamento.** Ao rodar a passada de prova das 18:43
(`ferramentas/out/v11-fechamento.log`), a régua congelada às 17:32 deixou de bater:
`sha256sum -c ferramentas/out/v8-congelado.sha256` devolveu **99 `OK` / 13 `FAILED`** com saída **1**,
quando a mesma lista, no mesmo disco, tinha dado **112 `OK` / 0** às 18:32 (`v10-congelado-antes.log`).
Os treze arquivos têm `mtime` **18:37:27** — todos no mesmo segundo, o que nenhum editor produz — e o
`git reflog` da mesma hora mostra `rebase (start): checkout origin/master` às **18:37:26**, seguido de
`commit: docs(vitrine): recoloca a ficha de disponibilidade e o aviso com data no index do Eco` às
**18:39:02**. Esta onda não commitou, não enviou, não etiquetou e não mesclou nada: só editou
`BUILD.md` e os três `docs/0*`, e o que estava na lista congelada não é um desses quatro arquivos.

**Por que moveu sem mudar.** `core.autocrlf` está **`true`** e o repo não tem `.gitattributes` — que é
justamente a decisão **V-48**, ainda do dono. Um `checkout` sobre árvore suja regrava cada arquivo
rastreado com CRLF; os arquivos que a casa escreveu em LF ganharam um `\r` por linha, e o sumário muda
sem que uma letra mude. A prova é byte a byte, no `ferramentas/out/v11-congelado.log`: para cada um dos
treze caminhos, o SHA-256 do conteúdo **com o CR removido** é exatamente o hash congelado na v8 —
**13 `SO-EOL` / 0 `CONTEUDO-MUDOU`**. O caso mais gráfico é o da vitrine: disco **27.021 B** com CRLF
contra blob do `HEAD` **26.488 B** (diferença de **533** = número de linhas da página), `sha256` do
disco `aad375c0…` e, com o CR fora, **`6a1e065b…`** — o pino desta onda, intacto na substância.

**O que isto não muda, medido depois do episódio.** APK de bancada: **286.022 B**,
`469528406dba…54193`, gravado às **17:32:48** (`android/build/` é ignorado, o `checkout` não toca ali).
`dist/SHA256SUMS-bancada.txt` segue de 17:34:20. `EsquemaBanco.java:42` segue
`public static final int VERSAO = 1;` com `git status --porcelain` vazio para o arquivo. Os cinco PNG da
vitrine estão sem conteúdo alterado (entraram na mesma contagem de `mtime` só os que são rastreados; os
PNG seguem **sem rastreamento**, então o `checkout` não os regravou). Os placares da seção 10.10 valem
como medidos: `lint` 0 erros / 18 avisos, `OK (251 tests)` em 7,15 s, esquema 26 provas / zero falhas,
10/10 entradas de ícone `IGUAL`.

**O que passou a ser outro número, e por quê.** `HEAD` era `5d6bb8d` (15:47) e agora é **`c937ad4`**
(18:39), com `refs/remotes/origin/master` no mesmo commit e `git rev-list --left-right --count HEAD...refs/remotes/origin/master` devolvendo **0 / 0** — outra frente commitou **e enviou** a vitrine
enquanto esta onda media. As contagens do status passaram de 32 sem rastreamento / 17 modificados /
38 linhas para **32 / 16 / 37**, porque um dos arquivos de registro saiu da sujeira ao ser commitado.
A regra D6 continua **fora** do tronco: `git show HEAD:android/src/main/java/br/com/caracore/eco/
dominio/Sessao.java`, com o CR fora, tem **0** ocorrências de `contarBuracoDeEmenda` no `c937ad4`
contra **2** no disco — ou seja, o argumento da seção 10.10 sobre "pacote que carrega regra que o
tronco não tem" continua de pé, agora contra a ponta nova.

**Recongelamento.** A mesma régua de **112 caminhos** (denominador fixo, não glob) foi gravada de novo
em `ferramentas/out/v11-congelado.sha256` às 18:45 e conferida no ato: **112 `OK` / 0 `FAILED`**,
saída **0**. Quem rodar a v8 contra este disco vai ver os 13 `FAILED` com `SO-EOL` ao lado — o
denominador vivo, daqui para frente, é a v11.

**Consequência para a próxima onda, escrita para não ser descoberta de novo.** Enquanto não existir
`.gitattributes`, qualquer `checkout`, `pull --rebase` ou troca de branch de *qualquer* frente reescreve
`mtime` e hash de tudo que estiver sujo, e um `sha256sum -c` envelhece por EOL, não por edição. Então:
congelar **depois** do último `checkout` esperado, e, diante de um `FAILED`, medir primeiro a substância
com o CR removido antes de acusar o arquivo de ter mudado. Não criei o `.gitattributes` — a decisão é do
dono (V-48), e ela tem agora um número de custo medido: treze hashes de um lote de 112.

### 10.12 Os instrumentos reexecutados na árvore CRLF (18:55--19:07), com a memória liberada

**Por que esta seção existe.** O "aviso de instrumento" da seção 7 de `docs/02-tecnico.md` e o parágrafo
de encerramento da 10.11 deixavam uma dúvida em aberto: os placares foram medidos **antes** do `checkout`,
na árvore em LF. Para
não herdar essa dúvida para a próxima onda, o dono fechou o language server do IDE e os dois instrumentos
da casa foram reexecutados na árvore reescrita em CRLF. Driver e log: `ferramentas/out/v13_reexecuta.sh`
→ `ferramentas/out/v13-pos-checkout-com-memoria.log`.

**A reserva, medida no minuto.** Livre de commit **4.376.384 KB (~4,17 GB)** no início e 4.374.952 KB no
fim; física livre 1.876.756 KB. Compare com as 18:47: **31.756 KB (~31 MB)**, quando nenhuma das duas
rodadas passou da inicialização da VM. O bloqueio era espaço de troca, não o código.

**A árvore era mesmo CRLF.** Contagem de `so-LF` em três arquivos da lista: `dominio/Sessao.java`
350 linhas CRLF / **0** só-LF, `ferramentas/ProvaCamadaDados.java` 1.386 / **0**, `.gitignore` 75 / **0**.

**Os dois portões da casa, na árvore CRLF.**

| Instrumento | Resultado | Saída |
| --- | --- | --- |
| `ferramentas/rodar-testes-unitarios.bat` | `JUnit version 4.13.2` → `Time: 7,414` → **`OK (251 tests)`** → `PORTAO VERDE - a cartilha do dominio passou inteira.` | **0** |
| `ferramentas/validar-esquema.bat` | `esquema v1 criado: 12 tabelas, 5 visoes, 14 indices` + **26** linhas `[ok]` + `PORTAO VERDE - 26 provas no banco, zero falhas.` | **0** |

Nenhum check foi desligado, nenhum caso retirado da cartilha: as 11 classes chamadas são as mesmas da
rodada das 18:32, e a contagem é a mesma (**251**). O `Time` mudou de 7,15 s para 7,414 s -- tempo e
contagem são eixos diferentes.

**O que não se moveu durante as corridas.** Régua de 112 caminhos: **ANTES `OK=112 MOVEU=0`** e **DEPOIS
`OK=112 MOVEU=0`**; o APK de bancada continua `sha256 469528406dba…54193` com `mtime 17:32:48`;
`(cd dist && sha256sum -c SHA256SUMS-bancada.txt)` devolve `OK` com saída **0**; `ls hs_err_pid*.log
replay_pid*.log` na raiz = **0**; `HEAD` continua `c937ad4` com `untracked=32 modificados=16
porcelain=37`. Então o placar da seção 10.10 **vale para a árvore atual**, não só para a de antes do
`checkout`, e o `testDebugUnitTest` do Gradle verde (seção 10.10) fecha o trio inteiro nesta árvore.

**Erro de instrumento desta rodada, declarado.** O passo `0c` (`Get-Process java` com `ForEach-Object { '…'
+ $_.Id }`) falhou com `Expressão ausente após operador unário '--'` e `Token '0c.' inesperado`: o bash
expandiu o `$_` antes de o PowerShell ver a linha, e o `-- 0c. ...` do `echo` vizinho virou parte do
comando. É a regra da casa que eu já tinha registrado (blindar `$_`/`$` ao chamar PowerShell do bash); a
lista de processos era cosmética -- a reserva livre dos passos `0a`/`6` foi medida por um comando sem
variável de pipeline e está correta -- e não foi reexecutada.

**Os outros dois portões, reexecutados às 19:04 (`ferramentas/out/v16_portoes.sh`).** A régua da v13 cobria
só dois dos quatro instrumentos, e o `docs/00` afirmava `58 / 7` na camada com número medido às **15:18**
-- antes do `checkout`. Então fechei a passada com os dois que faltavam, na mesma árvore CRLF e com a
memória livre (reserva 4.444.260 KB no disparo):

| Instrumento | Veredito na árvore de trabalho | Saída |
| --- | --- | --- |
| `ferramentas/validar-camada-dados.bat` | `remessas ao sqlite3: 465 \| ordens escritas: 718` → **`verificacoes: 96 \| falhas: 0`** → `PORTAO VERDE` | **0** |
| `ferramentas/validar-canal-atualizacao.bat` | `pacotes escritos na pasta de prova: 6 \| recusas com motivo nomeado: 29` → **`verificacoes: 132 \| falhas: 0`** → `PORTAO VERDE` | **0** |

Logs `ferramentas/out/v16-camada.log` e `v16-canal.log`, com `-- regua ... ANTES/DEPOIS --` em
`OK=112 MOVEU=0` nos dois lados (`v16-antes.log`, `v16-depois.log`). **Isto não muda o contraste do
tronco:** o `58 / 7` continua sendo o número do `c937ad4` (seções 13.21 e 13.25 do `docs/00`); o verde
`96 / 0` e o `132 / 0` são da árvore de trabalho, e a re-medição prova que a distinção sobreviveu ao
`checkout` em CRLF -- e fecha a dúvida da tarefa #91, que pedia decidir entre `132/10` e `132/0`: na
árvore atual o portão devolve **132 / 0**.

**Fechamento depois das edições de documento (19:07, `ferramentas/out/v17_fechamento.sh` →
`v17-fechamento.log`).** Régua: **`OK=112 MOVEU=0`** -- e aqui vale nomear o denominador, porque ele é a
lista de 112 caminhos da v8 (não glob) e **inclui `docs/index.html` (linha 91) mas não inclui `BUILD.md`
nem `docs/00`/`01`/`02`**: por isso as edições de texto desta passada não movem a régua, e o `MOVEU=0` não
é prova de que nada mudou, é prova de que o lote congelado não mudou. `EsquemaBanco.java:42` continua
`public static final int VERSAO = 1;` com `git status --porcelain` vazio para o arquivo. Fronteira da
vitrine: `git status --porcelain -- '*.html' '*.css'` devolve **0** linhas, e o `docs/index.html` do disco
(`aad375c0…`, 27.021 B, 533 CRLF / 0 só-LF) com o CR removido é **`6a1e065b…`** / 26.488 B -- o pino
desta onda. Os oito PNG sob `docs/assets/` seguem com `mtime` 10:49 e 13:08, nenhum tocado pelo
`checkout`. APK de bancada inalterado (`469528406dba…54193`, 286.022 B, 17:32:48), `dist/` confere `OK`
(saída 0), a área de saída do Gradle tem só o debug e o `caracore-eco-release-unsigned.apk`, **0** crash
log na raiz, **0** etiquetas, `HEAD == refs/remotes/origin/master == c937ad4` com `0 / 0` de diferença e
`untracked=32 modificados=16 porcelain=37`. Nada foi commitado, enviado, etiquetado ou publicado.

### 10.13 O crash da abertura e a cartilha de aparelho (30/11/2026, 06:56--07:54 local)

**Por que esta seção existe.** A linha `aparelho/` da 10.1 dizia "**escrito, nunca executado**" e o
item 4 da 10.2 dizia "teste instrumentado (`androidTest/`) não existe nesta casa". As duas foram
vencidas nesta rodada, que nasceu de uma reclamação do dono: o `caracore-eco-1.0.0.apk` publicado em
`entrega-release-20261129` **morria ao abrir**. O raciocínio completo, o veredito e as decisões estão na
seção 13.27 do `docs/00`; aqui ficam os comandos, as medidas e o placar, porque esta casa é o manual de
operações da bancada.

**A queda, literal** (AVD `eco-qa-33`, API 33, SQLite 3.32.2; instalação limpa do 1.0.0 e `am start` →
**duas** quedas do pacote às 10:11:52Z; entrada `data_app_crash` no dropbox às 10:33:25Z, pid 4285).
Log bruto: `ferramentas/out/eco-qa-18-logcat-bruto.log`.

```
java.lang.RuntimeException: Unable to create application br.com.caracore.eco.aparelho.EcoAplicacao:
  android.database.sqlite.SQLiteException: unknown error (code 0 SQLITE_OK):
  Queries can be performed using SQLiteDatabase query or rawQuery methods only.
  at ...SQLiteStatement.executeUpdateDelete(SQLiteStatement.java:67)
  at ...SQLiteDatabase.execSQL(SQLiteDatabase.java:2008)
  at br.com.caracore.eco.aparelho.EcoBanco.onConfigure(EcoBanco.java:67)
  at br.com.caracore.eco.aparelho.EcoBanco.<init>(EcoBanco.java:58)
  at br.com.caracore.eco.aparelho.OperacaoLocal.abrir(OperacaoLocal.java:96)
  at br.com.caracore.eco.aparelho.EcoAplicacao.onCreate(EcoAplicacao.java:43)
```

**A tabela de portas, medida no aparelho** (sonda temporária, já apagada do tree; logs
`ferramentas/out/eco-qa-22-sonda-portas.log` e `eco-qa-24-cartilha-gradle.log`):

| Instrução | `execSQL` (Android) | `rawQuery` (Android) |
| --- | --- | --- |
| `PRAGMA foreign_keys = ON` | passa (não devolve linha) | passa |
| `PRAGMA busy_timeout = 5000` | **estoura** -- devolve linha | passa e devolve o valor |
| `CREATE TABLE` / `INSERT` | passa | passa, zero linhas |
| `SELECT ... RETURNING` | não compila no SQLite 3.32.2 (pede >= 3.35) | não compila |

**O que mudou no código** (`git diff --numstat`: `EcoBanco.java` `+74/-4`, `build.gradle` `+12/-0`, e o
arquivo novo da cartilha):

- `EcoBanco.onConfigure` (`:96-110`): o pragma sai da porta errada e entra por `rawQuery` em
  *try-with-resources*, **lendo o valor de volta e estourando `IllegalStateException` se não for 5000**.
  Nenhuma checagem foi desligada; a que o dono pediu (validar o efetivo) é o próprio corpo do método.
- `EcoBanco.executar` (`:148-157`) com `devolveLinha` (`:159-163`): `PRAGMA` na forma de leitura e
  qualquer SQL com `RETURNING` vão por `rawQuery`; o resto continua por `execSQL`.
- `android/build.gradle`: `testInstrumentationRunner 'androidx.test.runner.AndroidJUnitRunner'` e, no
  escopo `androidTest`, `junit:4.13.2`, `androidx.test:runner:1.5.2` e `kotlin-stdlib:1.9.20`. O
  `kotlin-stdlib` não é enfeite: sem ele o runner morre em `registerTestStorage` com
  `NoClassDefFoundError: kotlin/jvm/internal/Lambda`. Ele **não** viaja no APK do app -- `grep -c kotlin`
  em cada `classes*.dex` do `caracore-eco-debug.apk` devolve **0** (`ferramentas/out/eco-qa-classes-dex.log`).

**A cartilha de aparelho, reexecutável.** `android/src/androidTest/java/br/com/caracore/eco/aparelho/EcoBancoInstrumentadoTest.java`
(250 linhas, 9 casos). Do diretório `android/`, com `ANDROID_HOME` apontando para o SDK (a variável estava
**indefinida** no shell, medida em 29/11):

```
emulator -avd eco-qa-33 -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -memory 2048 -cores 2 &
adb wait-for-device            # ate sys.boot_completed = 1 e deviceLocked = 0
./gradlew connectedDebugAndroidTest
```

A linha do `emulator` acima não é decorativa: foi lida do processo vivo em 30/11/2026
(`Get-CimInstance Win32_Process` do pid 11992), porque o AVD sobe sem janela e com 2 GB de memória -- com
outros flags o tempo de boot e o resultado do `connectedDebugAndroidTest` mudam, e a casa não publica
comando que não executou.

Veredito no XML do próprio runner (`android/build/outputs/androidTest-results/connected/debug/`):
`tests="9" failures="0" errors="0" skipped="1" time="1.956"`. O único pulo é o caso do `RETURNING`,
guardado por capacidade do SQLite -- ele volta a executar sozinho num motor >= 3.35, sem tocar na cartilha.

**O achado que a cartilha trouxe** (e que o dono precisa saber antes de confiar no número): o
`busy_timeout` é **por conexão**, não por arquivo. Lida dentro de uma transação -- quando o Android fixa
tudo na conexão de escrita -- ela responde **5000**; cada conexão nova do pool de leitura do WAL nasce
com o padrão da plataforma, **2500** (medido em três passadas: `eco-qa-25-sonda-conexoes.log`,
`eco-qa-26-sonda-mestre.log`, `eco-qa-27-sonda-mestre2.log`). No WAL o leitor não espera lock, então isto
não é o defeito que abriu o app; é o alcance real do ajuste, agora escrito no Javadoc e coberto por caso
que afirma a conexão que escreve e só registra a que lê.

**A abertura limpa, medida depois da correção.** Sequência exatamente como está em
`ferramentas/out/eco-qa-29-abertura.log` e `eco-qa-30-abertura-prova.log`, sem tocar no pacote assinado:
`adb uninstall br.com.caracore.eco` (saída **1**, `Failure [DELETE_FAILED_INTERNAL_ERROR]`, e o pacote
sumiu de `pm list packages` mesmo assim -- ruído do emulador, declarado), `assembleDebug`
(`BUILD SUCCESSFUL in 2s`, 31 tarefas up-to-date), `adb install -r` do
`caracore-eco-debug.apk` de 319.284 B (`sha256 a6291d38b7997434f25fbb156c73a0d7fb5edd2f8ecc66a72399c611f72a5ad6`)
→ `Success` (saída **0**), contagem do dropbox **antes** do start (3 linhas com o pacote), `am start -W`
da `TelaOperacaoLocal` → `Status: ok`, `LaunchState: COLD`, `TotalTime: 2953 ms`, `WaitTime: 2994 ms`;
`topResumedActivity` na própria tela; processo vivo (`pidof` = 10137); **0** `FATAL EXCEPTION` na janela
de 522 linhas de logcat contada desde o start (o registro nomeia o intervalo; a onda não mediu se o
buffer foi limpo antes e não afirma isso); dropbox **sem entrada nova** (3 linhas antes, 3 depois -- a
única `data_app_crash` continua sendo a de 10:33:25Z, pid 4285, do pacote velho). O arquivo criado pelo
app foi puxado com `run-as` e lido fora do aparelho
(`ferramentas/out/eco-qa-33-banco-lido.log`): `caracore_eco.db` 12.288 B + `-wal` 152.472 B + `-shm`
32.768 B, `user_version = 1`, `journal_mode = wal`, **12 nomes de tabela** (as 11 do esquema + a
`android_metadata` do Android), 5 visões, 1 gatilho, `config` com as **11** chaves, `zona` 3, `periodo` 2,
`regra_alerta` 5, e `sessao`/`leitura`/`alerta` em zero -- o esquema inteiro, não só a `android_metadata`.

**O placar, com a árvore congelada.** Lista de congelamento: `ferramentas/out/eco-qa-34-congelado.sha`
(3 arquivos: os dois do lote de código e a cartilha). Depois, os instrumentos da casa na mesma árvore:

| Instrumento | Veredito | Log |
| --- | --- | --- |
| `ferramentas/rodar-testes-unitarios.bat` | `OK (251 tests)` em 6,841 s -- `PORTAO VERDE` | `eco-qa-36-rodar-testes-unitarios.log` |
| `ferramentas/validar-esquema.bat` | **26** provas no banco, zero falhas | `eco-qa-36-validar-esquema.log` |
| `ferramentas/validar-camada-dados.bat` | `verificacoes: 96 \| falhas: 0` -- `PORTAO VERDE` | `eco-qa-36-validar-camada-dados.log` |
| `ferramentas/validar-canal-atualizacao.bat` | `verificacoes: 132 \| falhas: 0` -- `PORTAO VERDE` | `eco-qa-37-validar-canal-atualizacao.log` |
| `./gradlew lint assembleDebug testDebugUnitTest` | `BUILD SUCCESSFUL in 20s` | `eco-qa-38-gradle-lint-test.log` |
| `./gradlew connectedDebugAndroidTest` | 9 / 0 falhas / 1 pulo em 1,956 s | `eco-qa-28-cartilha-gradle.log` |

> As duas linhas de aparelho acima (cartilha e abertura) foram **reexecutadas** em 30/11 às 11:41--11:56,
> na mesma árvore e com o AVD relançado: mesmo desfecho, com o desvio de instrumento explicado na
> seção 10.14. Quem precisar do número para pinar algo deve ler a 10.14, não esta tabela.

**Erros de instrumento desta rodada, declarados.** (1) Um driver de três portões chamou os `.bat` com
`ferramentas\\$b.bat` dentro de `cmd //c` e o bash comeu a barra: as três corridas morreram com
`'ferramentas$b.bat' não é reconhecido` e saída **1** (`eco-qa-35-tres-portoes.log`). Vermelho falso,
código intacto -- refeito com caminho literal (`eco-qa-36-*`, `eco-qa-37-*`). (2) Um `adb uninstall`
devolveu `Failure [DELETE_FAILED_INTERNAL_ERROR]` com saída **1** embora o pacote tivesse sumido de
`pm list packages`; ficou registrado como ruído do emulador, não como defeito do app. (3) A primeira
leitura do `busy_timeout` da conexão de escrita foi feita **depois** de um novo pragma, ou seja, media a
minha própria escrita e não a abertura; a sonda foi reescrita para ler na abertura limpa antes de qualquer
reescrita. (4) Uma medição de EOL feita com `grep -c $'\r'` devolveu "todas as linhas com CR" para os
seis arquivos tocados -- leitura falsa, porque o padrão chegou vazio ao grep e casou com tudo. Re-medido
com `awk` contando o último byte de cada linha: **0** linhas com CR no disco **e** 0 no blob de `HEAD`
para `BUILD.md`, `android/build.gradle` e `docs/02-tecnico.md`. Ou seja: a árvore está em **LF**, as
minhas edições não mudaram EOL, e o registro das seções 10.11/10.12 ("árvore CRLF", 29/11) é fotografia
daqueles minutos -- vencida pelo estado de hoje. O `git diff` ainda avisa `LF will be replaced by CRLF`
porque `core.autocrlf=true` e **não há `.gitattributes` na casa**: é a decisão V-48 do dono, aberta, e
esta onda não a tocou. (5) O comando do `emulator` foi escrito de memória nesta seção e conferido depois
no processo vivo; a versão acima é a lida, não a lembrada.

**Estado da máquina, medido em dois momentos -- e não no presente.** Às 08:07 o AVD da prova estava de
pé (`emulator.exe`, pid 11992, `-avd eco-qa-33 -no-window -no-audio -no-boot-anim -gpu
swiftshader_indirect -memory 2048 -cores 2`). Uma hora depois o lançador em segundo plano bateu o próprio
limite de 3.600.000 ms e o emulador caiu: `adb devices` hoje devolve só `emulator-5556`, que é **outra**
AVD (`eco-rel-33`, pid 14728, criada às 08:23:09 por um `nohup.exe` de outra frente, com `-memory 1536
-no-snapshot`). Nada foi parado nem apagado por mim nesta onda, e a prova não depende do emulador
continuar vivo -- está nos logs `ferramentas/out/eco-qa-*.log` e no XML do runner. Quem quiser
reexecutar a cartilha sobe a `eco-qa-33` de novo com o comando nomeado acima; apagar AVD de prova
(`eco-qa-33` e `eco-rel-33` estão registrados, `gaspar-*` são de outra casa) é decisão do dono.

**O que esta rodada não prova.** Aparelho físico (o AVD não mede disco real nem lock sob rádio); o
`minSdk 24` continua sem decisão D-1; o canal em aparelho antigo segue não demonstrado; **o pacote
público 1.0.0 não foi tocado** -- `entrega-release-20261129/caracore-eco-1.0.0.apk` continua 225.956 B,
`mtime` 29/11 19:48, `sha256` `a81589fe…`. Medido nesta passada: a etiqueta `v1.0.0` (anotada, 29/11
19:58) aponta para `28712ec`, e o `EcoBanco.java` desse commit traz o pragma na porta errada -- linha 67,
`db.execSQL(PRAGMA_BUSY_TIMEOUT);` -- então o defeito está na **fonte etiquetada**, não num passo
posterior de empacotamento. O que cada superfície de loja oferece hoje não foi medido aqui (frente do
Site Builder e do Release Builder), e trocar artefato, mover etiqueta ou reescrever catálogo é decisão do
dono. `EsquemaBanco.java` intocado (`VERSAO = 1` na linha 42, `git status --porcelain` vazio para o
arquivo) e nenhum `.html`/`.css` movido. Nada foi commitado, enviado, etiquetado ou publicado:
`HEAD == refs/remotes/origin/master == 6f7c335` com `0 / 0`, e o lote inteiro está no disco como
4 modificados + 1 pasta nova.
> **Essas três frases valem até 11:28 do mesmo dia e caíram na sequência:** o lote foi
> commitado (`6c4f190`, com `android/build.gradle` em `775af8d`), enviado (`HEAD ==
> origin/master`, `0 / 0`), etiquetado (`v1.0.1`, anotada) e publicado (release pública às
> 15:06Z). Nada disso tocou `EsquemaBanco.java`, `.html` ou `.css` -- e o que a frase
> antiga media, naquela hora, era verdade.

### 10.14 Reexecução das duas conferências, no AVD relançada (30/11/2026, 11:41--11:56 local)

O dono pediu: "pode subir a AVD eco-qa-33 de novo e rodar a mesma conferência da cartilha e da abertura".
A `eco-qa-33` foi relançada por mim às 08:42 (pid 23276, API 33, `emulator-5554`, comando e saída em
`ferramentas/out/eco-qa-40-emu.log`) e as duas conferências foram reexecutadas na mesma árvore.

**Desvio de instrumento, declarado antes do resultado.** Há dois emuladores ligados: o meu em
`emulator-5554` e o `eco-rel-33` (pid 14728) em `emulator-5556`, que é da frente do Release Builder e foi
usado por ela às 08:26. O `connectedDebugAndroidTest` do Gradle instala o APK de teste em **todos** os
aparelhos ligados, então escreceria no emulador de outra frente. A cartilha rodou com os mesmos 9 casos e
o mesmo `AndroidJUnitRunner 1.5.2`, chamados direto no meu aparelho:
`adb -s emulator-5554 shell am instrument -w -r br.com.caracore.eco.test/androidx.test.runner.AndroidJUnitRunner`
(`eco-qa-42-cartilha-manual.log`). Não é o Gradle: é o instrumento por baixo dele, e por isso os contadores
vêm do protocolo do runner (códigos de status), não de um XML.

**Cartilha -- mesmo desfecho da manhã.** `Time: 1.413` e `OK (9 tests)`; 8 casos fecharam com código `0`,
um com código `-4` (ignorado), zero `FAILURES`, zero erros. A manhã, pelo Gradle, mediu
`tests="9" failures="0" errors="0" skipped="1" time="1.956"` no XML -- e o caso pulado é **o mesmo caso,
pelo mesmo motivo**: `returning_passa_pela_porta_de_leitura_quando_o_motor_o_conhece`, com
`AssumptionViolatedException: o motor SQLite 3.32.2 do aparelho nem compila RETURNING; rota exercitada só
a partir do 3.35` (conferido no `eco-qa-28-cartilha-gradle.log`, não presumido).

**O pacote que subi mudou de identidade por causa de outra frente.** O `.apk` debug reconstruído às 08:48
tem 260.669 B, `sha256` `67bb2ebf841ea98f14f1e48150728d7fff9593702841117df6dae29c3b7786d5`, e o `aapt2 dump
badging` lê `versionCode='2' versionName='1.0.1'`. Esse número **não é meu**: é o bump que a frente da
release escreveu em `android/build.gradle` às 08:16 (linhas 49--55), **ainda sem commit naquela hora** --
ele entrou no tronco depois, no commit `775af8d`, e é a esse commit que a etiqueta `v1.0.1` está amarrada.
Consequência medida no
congelado: `sha256sum -c ferramentas/out/eco-qa-34-congelado.sha` dá **2 OK / 1 FAILED**, e o que falha é
justamente `android/build.gradle` -- `EcoBanco.java` e a cartilha seguem byte a byte iguais ao snapshot.
A dependência de teste continua fora do pacote: 0 ocorrências de `kotlin` nos 5 `.dex` do app (no APK de
teste são 2.662, só lá).

**Abertura limpa, com a janela de logcat auto-validada.** Sequência (`eco-qa-44-abertura-prova.log`,
`eco-qa-46-abertura-logcat.log`): `uninstall` → `install -r` → dropbox antes **0** → `am start -W -S` →
`Status: ok`, `LaunchState: COLD`, `TotalTime: 4315`, `WaitTime: 4318` → pid vivo →
`topResumedActivity = …/.aparelho.TelaOperacaoLocal` → dropbox depois **0**. Na janela contada desde o
start: 114 linhas, **contendo** a linha `Start proc <pid>` (é o seguro contra janela cega), com
`FATAL_EXCEPTION=0`, `E/AndroidRuntime=0`, `SQLiteException=0`. Filtro direto por pid: 33 linhas, 0 FATAL.
O `TotalTime` da manhã foi 2.953 ms (`eco-qa-29-abertura.log`) e agora 4.315 ms; a máquina tinha build de
outra frente em voo, então **não atribuo isso a regressão de código** -- tempo não é comparável aqui, o
que vale é o zero de exceção.

**Banco criado no aparelho (`eco-qa-47-banco-lido.log`).** No disco do app: `caracore_eco.db` 12.288 B,
`-wal` 152.472 B, `-shm` 32.768 B -- idêntico à manhã. Lido na cópia puxada por `run-as`:
`user_version = 1`, `journal_mode = wal`, `foreign_keys = 0` (é a conexão de leitura do `sqlite3`, não a do
app), 13 tabelas = **12 da casa + `android_metadata`**, 5 views, 1 trigger, 20 índices. Sementes: `config`
11 chaves (`abrir_somente_com_catalogo`, `amostragem_inventario_ms`, `atraso_maximo_amostra_ms`,
`fechamento_inferido_ligado`, `modo_ultra_economia`, `permitir_sobreposicao`, `retencao_amostras_dias`,
`retencao_leituras_dias`, `som_alertas_ligado`, `tolerancia_emenda_ms`, `wifi_vizinhos_ligado`), `zona` 3,
`periodo` 2, `regra_alerta` 5, `inventario_amostra` 1, resto zero.

**Erros de instrumento desta passada, declarados.** (1) Usei `adb shell date '+%m-%d %H:%M:%S.000'` para
marcar o início da janela e o toybox do Android devolveu só `11-30`: o `logcat -T` recebeu lixo e a janela
saiu com 1 linha (`eco-qa-43-abertura-prova.log`) -- `FATAL_EXCEPTION=0` ali **não era prova**, era leitura
cega. (2) A primeira tentativa de conserto pegou a linha `--------- beginning of main` em vez do timestamp
(`eco-qa-45-abertura-logcat.log`, janela de 2 linhas). Só a terceira forma é instrumento: `T0` = última
linha do próprio `logcat -d -v time -t 1`, mais o auto-choque de que a janela contém o nascimento do
processo. (3) Escrevi SQL com nomes inventados -- `config_eco`,
`periodo_padrao`, `pragma_user_version().value` -- e levei 3 erros de parse; os nomes reais são `config`,
`periodo` e `pragma user_version` (o `sqlite_master` respondeu antes de eu insistir). (4) Um laço de shell
sobre a lista de tabelas deu falso `no such table` em 11 delas (o nome chegava com CR); refeito em um único
script SQL, verde. (5) Abrir a **cópia** com `sqlite3` provocou checkpoint do WAL dentro da cópia: o `.db`
que li passou de 12.288 B para 155.648 B -- efeito do meu instrumento na cópia em `/tmp`, nada no aparelho
mudou por isso. (6) Uma diferença que **não expliquei**: o `.apk` debug é 319.284 B às 07:49 e 260.669 B às
08:48, com a mesma árvore de código. Meço conteúdo (5 dex, 0 `kotlin`, mesmos ícones de 5 densidades) mas
não afirmei causa; quem usar tamanho de `.apk` como pino tem de medir de novo.

**Estado da máquina, medido às 11:56.** `emulator-5554` = `eco-qa-33` (pid 23276, minha, relançada nesta
passada) e `emulator-5556` = `eco-rel-33` (pid 14728, de outra frente) -- os dois ligados no meio da
conferência. No fim da passada eu paro **só a minha** (`adb -s emulator-5554 emu kill`) e digo no relatório;
a dos outros não é tocada. Git: `HEAD == refs/remotes/origin/master == 6f7c335` com `0 / 0` -- nada foi
commitado, enviado, etiquetado ou publicado por mim. A linha acima ("4 modificados + 1 pasta nova") foi
vencida por esta passada, que voltou a editar o próprio BUILD.md: `git status --porcelain` agora conta
**5 modificados + 1 pasta nova** (`BUILD.md`, `android/build.gradle`, `EcoBanco.java`, `docs/00`, `docs/02`
e `android/src/androidTest/`).
> **Vencida às 12:06 (local) do mesmo dia, por pedido explícito do dono:** os cinco arquivos
> acima estão commitados (`6c4f190` + `775af8d`), `HEAD == refs/remotes/origin/master == 775af8d`
> com `0 / 0`, a etiqueta `v1.0.1` está no remoto e a release pública do `caracore-eco-1.0.1.apk`
> está no ar. O que continua de fora é a vitrine e o gateway, que seguem anunciando a 1.0.0.

**O que esta passada não prova.** Aparelho físico; a 1.0.1 assinada, empacotada ou publicada (superfície
do Release Builder, e o `caracore-eco-1.0.1.apk` **ainda não existia** no disco naquela hora -- hoje
existe, está em `dist/` e na release `v1.0.1`); a vitrine, que segue na 1.0.0; o `minSdk 24`.

### 10.15 Empacotamento local da 1.0.2 (05/12/2026, 08:56--09:00 local)

**O que foi feito.** `assembleRelease` **sem** a flag de assinatura, na ponta `f5b7d6a`. Antes do
comando, o ambiente medido: **5,84 GB livres** de 23,87 GB, **3** processos `java` somando ~866 MB
(500 MB + 182 MB + 183 MB), nenhum `adb` e nenhum `qemu` ligados, 281 GB livres no disco da
árvore. Comando exato, com a saída integral em `ferramentas/out/empacota-102-05-12/assembleRelease.log`:

```
cmd /c "set JAVA_HOME=C:\Program Files\Java\jdk21.0.11_10&& set ANDROID_HOME=C:\Users\chmul\AppData\Local\Android\Sdk&& android\gradlew.bat -p android --no-daemon assembleRelease"
```

Resultado: `BUILD SUCCESSFUL in 45s`, 42 tarefas acionáveis (29 executadas, 6 do cache, 7 atuais),
saída **0**. O `Skipping task ':assembleRelease' as it has no actions` no começo do log é a tarefa de
ciclo de vida, que por definição não tem ações próprias -- quem escreve o pacote é a `:packageRelease`
(20 linhas no mesmo log). O módulo é a própria pasta `android/`: não existe `android/app/` nem
`include ':app'` em `settings.gradle`.

**O artefato.** `android/build/outputs/apk/release/caracore-eco-release-unsigned.apk`,
**268.982 bytes**, SHA-256 `12ff9e8bce9e9a69cac27078f9d044ad3af5c8b6bfecb95b021082b68e7dcaaf`
(mesmo valor em duas leituras). Dentro do módulo não há `bundle` nem configuração de publicação,
então o caminho da casa continua sendo o `.apk` direto -- não foi gerado AAB.

| Conferência | Comando | Medido |
|---|---|---|
| Versão **no** pacote | `aapt2 dump badging` | `package: name='br.com.caracore.eco' versionCode='3' versionName='1.0.2'`, `minSdkVersion:'24'`, `targetSdkVersion:'35'` |
| Metadados do Gradle | `android/build/outputs/apk/release/output-metadata.json` | `versionCode 3`, `versionName "1.0.2"`, `variantName release` |
| Integridade | `unzip -t` | `No errors detected in compressed data` |
| Alinhamento | `zipalign -c -v 4` | `Verification successful`, saída **0** |
| Assinatura | `apksigner verify` | `DOES NOT VERIFY` + `ERROR: Missing META-INF/MANIFEST.MF`, saída **1** |
| Reprodutibilidade | mesma corrida com `--rerun-tasks` | **mesmo SHA-256** (`12ff9e8b…caaf`), `BUILD SUCCESSFUL`, saída 0 -- o `mtime` do arquivo mudou, o conteúdo não |
| Manifesto | `powershell -File ferramentas/gera-checksums.ps1 -Pasta android/build/outputs/apk/release` | 1 arquivo somado, `sha256sum -c` **OK**, saída 0 |

**Estado da assinatura: aguardando a assinatura soberana, executada pelo operador.** A configuração
de release só existe com `-PecoAssinarRelease=true`, que exige `android/keystore.properties`
(`android/build.gradle:31-44`). O arquivo `android/keystore.properties` existe na árvore (186 B, de
29/11) e está **fora do git** por `.gitignore:24` -- foi identificado só por nome e tamanho, **nenhum
byte do seu conteúdo foi lido**, nenhuma chave ou keystore foi aberto, e nenhuma unidade externa foi
consultada ou testada. A recusa da flag sem o arquivo
já estava provada na seção 10.10 (ensaio B), e o gate continua funcionando.
**Esta frase valeu até as 09:24 do mesmo dia**: na passada da seção 10.16 o arquivo foi lido por sondas
de contagem (sem imprimir valor) e na da seção 10.17 o Gradle abriu a keystore apontada para assinar, por
autorização pontual do dono. Nenhuma senha foi impressa em nenhum dos três momentos.

**Fronteira, declarada antes de mexer.** Copiar para `dist/`, renomear para
`caracore-eco-1.0.2.apk`, gerar o `SHA256SUMS.txt` versionado, criar etiqueta, publicar release e
alimentar o canal são atos do **Release Builder** com autorização do dono (seções 6 e 10.10,
`docs/00` seção 13.20). Nada disso foi feito aqui: o manifesto acima vive na pasta de saída do Gradle,
que não é versionada, e `dist/` continua com os dois pacotes antigos (1.0.0 e 1.0.1).

**O que esta passada não reexecutou.** Os quatro portões de bancada e os 37 instrumentados: não
foram rodados de novo porque o código não se moveu desde a base homologada -- `git diff --name-only
d4e9f7d HEAD` devolve **só Markdown** (7 caminhos), e as evidências continuam sendo as do laudo
(`docs/07`, `380` unitários, `26 provas`, `101|0`, `132|0`, 37 verdes com `user_version` 1 e 3),
reafirmadas pelo adendo `docs/08` às 08:40. Empacotar não é prova de teste: quem precisar do placar
na árvore de hoje reexecuta os instrumentos, e não presume que o build os substitui.

### 10.16 Assinatura automática local da 1.0.2: o bloqueio medido (05/12/2026, ~09:15 local)

Executado na ponta `85164db`. O pedido era assinar com o mecanismo local do Gradle
(`-PecoAssinarRelease=true`, `android/build.gradle:31-44`) **sem** consultar `E:`. **Nenhum build foi
rodado**, e o motivo é medido, não presumido.

**O que trava.** A cópia local de `android/keystore.properties` (186 B, `.gitignore:24`) traz os
quatro campos que o bloco de assinatura exige -- `storeFile`, `storePassword`, `keyAlias`,
`keyPassword`, todos não vazios -- e o valor de `storeFile` **começa com a letra `E`** (caminho
absoluto de 52 caracteres). Invocar `assembleRelease` com a flag faz o Gradle abrir exatamente esse
arquivo, o que é a consulta proibida nesta passada. As saídas alternativas dentro da árvore foram
conferidas e não existem: `find` por `*.jks` e `*.keystore` devolve **0** arquivos, a pasta `secrets/`
(`.gitignore:16`) não existe, e não há override de `storeFile` por propriedade -- o bloco só lê o
arquivo. Gerar chave nova não é saída legítima: assinaria com outra identidade.

**A impressão que o pacote assinado tem de reproduzir** (dado público, medido agora nos pacotes já
publicados, sem alterar nada): `apksigner verify --print-certs` em `dist/caracore-eco-1.0.1.apk` e
`dist/caracore-eco-1.0.0.apk` devolve, nos dois, a mesma impressão SHA-256 de certificado
`5d9d9d24a96dfeaeca3a9308b1dd3374518f5abe634cd4a61b1c727df411f51c` -- a que já estava gravada em
`dist/CERT-FINGERPRINT.txt` e `dist/CERT-FINGERPRINT-1.0.1.txt`. Impressão diferente é chave diferente,
e pacote com outra chave não atualiza por cima do que já está instalado.

**A receita, para quem tem a chave ao alcance** (duas rotas: autorizar a leitura da unidade onde o
`storeFile` aponta, ou pôr a cópia da chave soberana em caminho ignorado dentro da árvore e ajustar só
o campo `storeFile` desse arquivo local):

```bat
cmd //c "set JAVA_HOME=C:\Program Files\Java\jdk21.0.11_10&& set ANDROID_HOME=C:\Users\chmul\AppData\Local\Android\Sdk&& android\gradlew.bat -p android --no-daemon -PecoAssinarRelease=true assembleRelease"
```

Com a flag, o `signingConfig` entra no `buildTypes.release` e o artefato deve sair como
`android/build/outputs/apk/release/caracore-eco-release.apk` (sem o sufixo `-unsigned`): o nome vem de
`rootProject.name = 'caracore-eco'` (`android/settings.gradle:35`) mais o tipo de build, e não há
renomeio no `.gradle`. Isso é **inferência do mecanismo, não medição** -- nenhum build assinado rodou
aqui. Se o arquivo ou um campo faltar, a recusa conhecida aparece na fase `CONFIGURING`, antes de
qualquer task (seção 10.10, ensaio B): `A assinatura de release exige android/keystore.properties` ou
`Falta o campo de assinatura: <campo>`.

**As quatro provas do pacote assinado** (build-tools 36.1.0, que não está no PATH):

```bat
apksigner.bat verify --verbose            caracore-eco-release.apk
apksigner.bat verify --print-certs        caracore-eco-release.apk
zipalign.exe  -c -v 4                     caracore-eco-release.apk
aapt2.exe     dump badging                caracore-eco-release.apk | findstr version
```

`verify --verbose` tem de dizer `Verifies` com v2 `true`; `--print-certs` tem de devolver a impressão
`5d9d9d24...f51c` acima; `zipalign` tem de dar `Verification successful` com saída 0; o `badging` tem
de mostrar `versionCode='3'` e `versionName='1.0.2'`. O `SHA256SUMS.txt` do pacote se gera **depois**
da última corrida: `--rerun-tasks` limpa a pasta de saída e levou o manifesto junto na seção 10.15.

**Fronteira, de novo.** Renomear para `caracore-eco-1.0.2.apk`, copiar para `dist/`, gravar o
`SHA256SUMS.txt` e o arquivo de impressão versionados, criar etiqueta e publicar release/canal são atos
do **Release Builder** com autorização do dono. **O que esta passada não fez:** nenhum comando do
Gradle; nenhuma impressão ou cópia do conteúdo de `keystore.properties` (só a presença dos quatro
campos e a primeira letra do `storeFile`, derivados por `grep`/`cut` sem mostrar valor); nenhuma
consulta, listagem ou teste de existência de `E:`; nenhum `.jks`/`.keystore` aberto; nada enviado ao
remoto; `dist/` intocado.

### 10.17 A assinatura automática da 1.0.2 executada (05/12/2026, 09:24--09:28 local)

Rodada na ponta `ad53e30`, depois de o dono **autorizar pontualmente** a leitura do keystore apontado
pelo `storeFile` local -- a fronteira da seção 10.16 era a ausência dessa autorização, não um defeito
do mecanismo. Nenhuma senha foi impressa, copiada ou exibida, e nenhum caminho da unidade externa foi
escrito em arquivo versionado.

**Comando e resultado.**

```bat
cmd //c "set JAVA_HOME=C:\Program Files\Java\jdk21.0.11_10&& set ANDROID_HOME=C:\Users\chmul\AppData\Local\Android\Sdk&& android\gradlew.bat -p android --no-daemon -PecoAssinarRelease=true assembleRelease"
```

`BUILD SUCCESSFUL in 20s`, saída **0**, 43 tarefas (8 executadas, 35 atuais). O `validateSigningRelease`
e o `packageRelease` aparecem no log (9 e 19 menções), e o artefato esperado virou
`android/build/outputs/apk/release/caracore-eco-release.apk` -- **sem** o sufixo `-unsigned`, como a
seção 10.16 previa por inferência. Tamanho **273.078 bytes**, SHA-256
`f87381783b703f36a09f76bfb58c75d4efa1569aad0f8f7214f09e33786b7873`.

**As provas do pacote assinado.**

| Prova | Saída | Resultado |
|---|---|---|
| `apksigner verify --verbose --print-certs` | **0** | `Verifies`; v1 `false`, **v2 `true`**, v3/v3.1/v4 `false`; 1 signer |
| Impressão SHA-256 do certificado | -- | `5d9d9d24a96dfeaeca3a9308b1dd3374518f5abe634cd4a61b1c727df411f51c` -- **igual** à de `dist/CERT-FINGERPRINT.txt`, 1.0.0 e 1.0.1: é a chave certa |
| Chave | -- | RSA 2048, DN `CN=Christian Vladimir Uhdre Mulato, OU=Cara Core Informatica, O=Cara Core Informatica, L=Campo Largo, ST=PR, C=BR` |
| `zipalign -c -v 4` | **0** | `Verification successful` (`resources.arsc` alinhado) |
| `aapt2 dump badging` | **0** | `name='br.com.caracore.eco' versionCode='3' versionName='1.0.2'`, `minSdkVersion:'24'`, `targetSdkVersion:'35'` |
| `unzip -t` | **0** | sem erros |
| `output-metadata.json` | -- | `versionCode` 3, `versionName` `"1.0.2"`, `outputFile` `caracore-eco-release.apk` |
| `sha256sum -c` do manifesto | **0** | `caracore-eco-release.apk: OK` |

**O pacote assinado não é byte-reproduzível (medição, não suposição).** Reexecutado com
`--rerun-tasks` (43 tarefas, `BUILD SUCCESSFUL in 40s`), o `.apk` saiu com o **mesmo tamanho** e **outro
hash**: `740032351e760d5687f9fe7014f21831eb7959872964fa154375cf6d47bf2fb0` na primeira corrida contra
`f8738178...b7873` na segunda. Localizei a diferença: **179 bytes**, todos entre os offsets 269555 e
269734, dentro do bloco de assinatura (magic `APK Sig Block 42`, bloco de 4.088 bytes entre 267880 e
271968). Os dados zip antes do bloco e o diretório central (offset 271976) são **idênticos**, e as
entradas já traziam timestamp fixo 1981-01-01 01:01 -- então o conteúdo empacotado é reproduzível e o
que varia é o **valor da assinatura**. Na prática: o manifesto pinna o hash da corrida que se envia, e
dois pacotes assinados se comparam pelo conteúdo ou pela impressão do certificado, nunca pelo SHA-256.
O build **não** assinado da seção 10.15 reproduzia o mesmo hash, o que confirma o diagnóstico.

**Segredo: como sei que nada vazou.** O log do build foi varrido por um script que lê os valores do
`keystore.properties` e imprime **só contagens**: `storePassword` **0** ocorrências, `keyPassword` **0**.
`keyAlias` aparece 12 vezes porque o alias é o próprio nome do projeto (`caracore-eco`, já publicado em
`keystore.properties.example`) -- nome, não credencial. A única linha do log com a palavra `password` é
o identificador interno do Gradle
`signingConfigData$gradle_core.signingConfigData.keyPasswordHash` (hash, não valor).

**Armadilha da ferramenta de manifesto.** `ferramentas/gera-checksums.ps1` **sem** `-Pasta` soma `dist/`
e regrava o `dist/SHA256SUMS.txt` versionado -- superfície do Release Builder. Escorreguei nisso nesta
passada: o arquivo voltou **byte-identico** (`git status` vazio, `git diff HEAD -- dist/` vazio, 178 B,
só o `mtime` mudou), mas o efeito colateral é real. Para a pasta do build, o certo é:

```bat
powershell -NoProfile -ExecutionPolicy Bypass -File ferramentas/gera-checksums.ps1 -Pasta android/build/outputs/apk/release
```

**Fronteira, reafirmada.** Copiar para `dist/` como `caracore-eco-1.0.2.apk`, gravar o
`SHA256SUMS.txt`/`CERT-FINGERPRINT-1.0.2.txt` versionados, criar etiqueta, publicar release e alimentar
o canal continuam atos do **Release Builder** com autorização do dono. Nada disso foi feito: `dist/`
segue com os pacotes 1.0.0 e 1.0.1. Evidências guardadas em `ferramentas/out/assina-102-05-12/` (as duas
corridas, os logs, os três dumps de prova e o manifesto) porque `--rerun-tasks` limpa a pasta de saída.

### 10.18 Governança de versão da 1.0.2: a estrutura aplicada aos números medidos (05/12/2026, 10:26--10:33 local)

O despacho pedia a **estrutura** na trilha ativa, não um build novo. Nenhum comando do Gradle foi executado
nesta passada: o artefato já estava assinado na seção 10.17 e aqui ele só foi re-lido.

**Os três pacotes, lado a lado.**

| Pacote | `versionCode` | `versionName` | Bytes | SHA-256 | Assinatura | Certificado |
|---|---|---|---|---|---|---|
| `dist/caracore-eco-1.0.0.apk` (publicado, `v1.0.0`) | 1 | 1.0.0 | 225.956 | `a81589fe…1183e650` | Verifies, v2 `true` | `5d9d9d24…f411f51c` |
| `dist/caracore-eco-1.0.1.apk` (publicado, `v1.0.1` — *Latest* até 08/12/2026) | 2 | 1.0.1 | 226.192 | `9aded617…e930ddfa` | Verifies, v2 `true` | `5d9d9d24…f411f51c` |
| `android/build/outputs/apk/release/caracore-eco-release.apk` (1.0.2 assinada, só no disco) | 3 | 1.0.2 | 273.078 | `f8738178…786b7873` | Verifies, v2 `true` | `5d9d9d24…f411f51c` |

Os hashes completos estão em `dist/SHA256SUMS.txt` (os três publicados) e em
`ferramentas/out/assina-102-05-12/SHA256SUMS-release-102-assinado.txt` (o da 1.0.2).

**Re-lido em 08/12/2026, sem remontar nada.** A tabela acima é a foto de 05/12, quando a 1.0.1 era a
mais nova. Hoje a release pública `v1.0.3` não é rascunho e o selo *Latest* está com ela:
`caracore-eco-1.0.3.apk`, 3.388.829 bytes, SHA-256 `12608f4bc73e2346040c5b07ec799145ea8fcfa27969fd98512c18256f03c9f4`,
assinado com a mesma chave `5d9d9d24…f411f51c` (certidão versionada em `dist/CERT-FINGERPRINT-1.0.3.txt`).
A 1.0.1 continua publicada, agora como versão anterior.

**As cinco regras, cada uma com a medição que a fecha.**

1. **`versionCode` estritamente crescente.** 1 → 2 → 3, lido em `android/build.gradle:56`, no
   `aapt2 dump badging` de cada pacote e no `android/build/outputs/apk/release/output-metadata.json`. A
   etiqueta publicada mais alta é a `v1.0.1`, de `versionCode 2`; a 1.0.2 sobe para 3, então não há promoção
   com código igual ou inferior. A comparação, em toda release futura, é contra o `versionCode` do **pacote
   publicado mais alto** -- nunca contra o número escrito no nome do arquivo.
2. **`versionName` coerente com o rótulo documentado.** `1.0.2` aparece igual em `android/build.gradle:57`,
   no badging (`versionName='1.0.2'`), no `output-metadata.json` e nos registros desta trilha (§10.15 a
   §10.17). Nenhuma das quatro fontes divergiu.
3. **Cadeia de atualização intacta.** Os três pacotes declaram o mesmo `applicationId`
   `br.com.caracore.eco`, o mesmo certificado (`SHA-256`
   `5d9d9d24a96dfeaeca3a9308b1dd3374518f5abe634cd4a61b1c727df411f51c`, `SHA-1`
   `8b79e187e4a0a48af45374b152e47a3251f35c57`, DN da casa) e o mesmo `minSdk 24` / `targetSdk 35`. Quem tem
   1.0.0 ou 1.0.1 instalada recebe a 1.0.2 por upgrade, sem desinstalar: é isso que "continuidade de
   assinatura" significa no balcão.
4. **Integridade e alinhamento.** `zipalign -c -v 4` devolveu 0 nos três; `unzip -t` respondeu OK nos três.
   O esquema v1 (JAR) está `false`, e v3/v3.1 também: a proteção vem do v2. Registrar, não corrigir --
   mexer no esquema de assinatura é decisão de chave, não de build.
5. **O pino é por corrida.** O `APK Sig Block 42` muda entre assinaturas do mesmo conteúdo (§10.17: 179
   bytes de diferença com tamanho idêntico). O hash que vale para distribuir é o do arquivo que está no disco
   agora -- `f8738178…786b7873`, 273.078 bytes, `mtime` 09:26:16. Reempacotar ou rodar `--rerun-tasks` vence
   esse pino, que então precisa ser re-medido antes de alimentar canal algum.

**Commit base do artefato.** O código por trás do `.apk` é a árvore de `d4e9f7d`: `git diff --name-only
d4e9f7d HEAD -- android ionic ferramentas dist docs/index.html` devolve **0 arquivos**, e `android/` é
idêntico entre `ad53e30` (HEAD da passada que assinou) e este ref. Os sete commits de documentação enviados
ao remoto não moveram uma linha de código.

**Coerência entre as declarações do mesmo número -- um ponto cego novo.** `ionic/android/app/build.gradle:25-26`
declara `versionCode 3` / `versionName "1.0.2"`, idêntico à trilha nativa. Está certo hoje, mas é um
**segundo ponto de bump** no repositório: `docs/08` já trata `ionic/` como superfície de código nos globs de
diff, e este `BUILD.md` não citava o arquivo antes desta seção. Da próxima vez a régua olha os dois
`build.gradle` antes de dizer que a versão está coerente. A linha `coreSplashScreenVersion = '1.0.1'`
(`ionic/android/variables.gradle:10`) é coordenada de biblioteca, não versão do app, e não entra na regra.

**Onde o nome do arquivo ainda não bate.** O build local escreve `caracore-eco-release.apk`, e o app exige
`caracore-eco-<versionName>.apk` (`atualizacao/FichaDaLoja.java:34`, `PREFIXO_DO_PACOTE`, com a recusa em
`:104-108`): o canal **recusa** pacote anunciado fora da âncora. Antes de a 1.0.2 valer como distribuição é
preciso copiá-la como `dist/caracore-eco-1.0.2.apk` -- cópia byte a byte, que não muda o hash -- e regenerar
o manifesto da pasta. Ato do Release Builder, fora desta passada.

**O esquema de banco não subiu com a versão.** `dados/EsquemaBanco.java:42` segue
`public static final int VERSAO = 1`, como nos registros anteriores: `versionCode 3` não implicou migração,
e nenhuma tabela, vista ou coluna foi tocada aqui.

**Como repetir a régua (só leitura).**

```bat
<sdk>\build-tools\36.1.0\aapt2.exe dump badging <apk>                          :: codigos reais do pacote
<sdk>\build-tools\36.1.0\apksigner.bat verify --verbose --print-certs <apk>    :: assinatura + certificado
<sdk>\build-tools\36.1.0\zipalign.exe -c -v 4 <apk>                            :: alinhamento (sair 0)
unzip -t <apk>                                                                 :: integridade do zip
stat -c %s <apk> & sha256sum <apk>                                             :: bytes e pino
```

**O que esta passada não fez.** Nenhum build (o artefato já existia); nenhum `git push`, etiqueta ou
release; nenhuma cópia para `dist/`; nenhuma linha de código, de `build.gradle` ou de esquema alterada;
nenhuma consulta a `E:` ou `E:\CC_KEYS` e nenhum keystore aberto -- a prova de certificado sai do próprio
`.apk`. Arquivos tocados: este `BUILD.md` e `docs/04-status-e-continuidade.md`.


### 10.19 Lote 1.0.3 da trilha React: cascata do tema, empacotador canônico e os números do disco (08/12/2026, 08:05--09:55 local)

Despacho do dono: corrigir os achados D1 a D5 do laudo independente de 06/12/2026
([`ferramentas/out/eco-validator-20261206/LAUDO-eco-validator-20261206.md`](ferramentas/out/eco-validator-20261206/LAUDO-eco-validator-20261206.md))
sobre a ponta `d08194d`, com build, teste, um commit limpo e `git push`. Sem chave oficial,
sem release, sem etiqueta.

**Três arquivos de build/fonte tocados, e só.** `ionic/src/main.tsx` (ordem das folhas de
estilo -- D1), `android/build.gradle` (legado volta a 3/`1.0.2`) e `ionic/android/app/build.gradle`
(comentário dizendo que o canônico é o módulo Ionic). A documentação moveu `ionic/README.md`,
`BUILD.md` e `docs/04-status-e-continuidade.md`. Nenhuma linha de Java, SQL, `vite.config.ts`
ou esquema foi tocada nesta passada -- e é isso que mantém o bundle reproduzível.

**D1 era cascata, não escolha de cor.** `--ion-color-primary: #104050` (tema do Eco) já estava
no `layout.css`; o problema é que `main.tsx` importava as folhas do tema **antes** das sete folhas
de `@ionic/react/css/*`, e o Vite escreve CSS na ordem do grafo de importações. No arquivo gerado
`dist/assets/index-CFzK-M5p.css` (40.830 B, uma folha só) a medição é:

| Ocorrência de `--ion-color-primary` | Deslocamento | Valor |
| --- | ---: | --- |
| 1ª | 6 | `#0054e9` (padrão Ionic) |
| 2ª | 34.985 | `#104050` (tema do Eco) |

Mesmo seletor, mesma especificidade -- a última declaração vence, então o valor vigente passou a
ser o do Eco. A prova é no CSS do bundle (e no `assets/public/` do APK), **não** no `index.html`:
aqui ele tem 535 B e continua apontando para uma única folha; o que mudou dentro dele foi o nome
hashado do JS.

**D2/D3 -- os números medidos, não os herdados.**

| Pacote | `versionName`/código (lido no APK) | Bytes | SHA-256 |
| --- | --- | ---: | --- |
| `ionic/android/app/build/outputs/apk/debug/app-debug.apk` | 1.0.3 / 4 | 4.376.334 | `44333e9418a0c47b511915e65a9b82e04cbfaf4b81b5fd1f927a324c9362cc82` |
| `android/build/outputs/apk/debug/caracore-eco-debug.apk` | 1.0.2 / 3 | 328.527 | `32eff35b2ecf42c4ad439d6bd6eae31ae58277bb4c856e40f075ab09b0ee8067` |

`aapt2 dump badging` (build-tools 35.0.0) e `apksigner verify --verbose --print-certs` nos dois
pacotes: `Verifies`, v1 (JAR) `false`, v2 `true`, certificado `C=US, O=Android, CN=Android Debug`.
O `assembleDebug` do módulo React recebeu `-PecoAssinarRelease=true` -- o `android/keystore.properties`
existe nesta máquina -- e isso **não** muda o pacote de debug: a `signingConfig` está presa ao
`buildType release` (§10.16 e §10.17 tratam do release). Nenhuma chave oficial foi aberta; nenhum
`app-release.apk` novo foi gerado nesta passada.

Bundle de 08/12: `ionic/dist/` = **486.488 B em 11 arquivos**; JS principal
`assets/index-DtEpJEf1.js` = 417.224 B; CSS = 40.830 B. Contra o APK registrado em `ionic/README.md` (seção "D5: placar da repeticao
validada": 4.375.824 B, `fe127b78…`): os dois APKs têm 455 entradas, **19** diferentes (9 JS + 1 CSS renomeados
pelo hash novo + o `index.html` que os referencia). Nenhum arquivo web mudou de tamanho descompactado;
os 510 bytes são de compressão. O hash anterior continua verdade para o build que descreve -- vira
histórico, não se reescreve.

**D3 -- a colisão real estava no HEAD, e o laudo errava o número.** Em `d08194d`, os **dois**
`build.gradle` declaravam `versionCode 4` / `1.0.3` (o texto do legado em `android/build.gradle:56-57`
era idêntico ao do Ionic, medido com `git show d08194d:android/build.gradle`). O laudo de 06/12 apontava
"React em código 5, nativo em 4". Nenhum número publicado foi reusado:

| Artefato | `versionName` | `versionCode` | Onde está |
| --- | --- | ---: | --- |
| `dist/caracore-eco-1.0.0.apk` | 1.0.0 | 1 | publicado (`v1.0.0`) |
| `dist/caracore-eco-1.0.1.apk` | 1.0.1 | 2 | publicado, versão anterior (`v1.0.1`) |
| `dist/caracore-eco-1.0.3.apk` | 1.0.3 | 4 | publicado, *Latest* (`v1.0.3`, 08/12/2026) |
| `android/build/outputs/apk/release/caracore-eco-release.apk` | 1.0.2 | 3 | assinado, só no disco (§10.17) |
| `android/build.gradle` (legado) | 1.0.2 | 3 | alinhado ao pacote 1.0.2 |
| `ionic/android/app/build.gradle` | 1.0.4 | 5 | **empacotador canônico** (09/12/2026) |
| próximo livre | -- | 6 | registro para o próximo bump |

Regra escrita nos dois arquivos: **o dono do ciclo é `ionic/android/`**; o módulo legado mantém o
número do pacote que ele realmente entregou (3), porque `applicationId` e assinatura são os mesmos
e código igual faz um pacote substituir o outro. Não existia `versionName "1.0.4"` nem 1.0.5 no
repositório **(vencido em 09/12/2026: o empacotador canônico passou a `1.0.4`/código 5 e o
próximo livre passou a 6; o pacote continua sem etiqueta, sem release e sem assinatura --
ver §10.23)**. A vitrine, que e custodia do Site Builder, nao foi tocada nesta ronda. A vitrine já está na **1.0.3**: em 08/12/2026 a ficha aponta para `1.0.3`/código 4
(3.388.829 bytes, SHA-256 `12608f4b…6f03c9f4`), a `1.0.1` segue listada como versão anterior e o aviso
da próxima versão está em 30/12/2026. Medido sem alterar a página: a release pública `v1.0.3` não é
rascunho e o asset traz esse digest, `https://download.caracore.com.br/eco/` devolve 200 com o mesmo
`Content-Length`, e a ficha deste repo (`docs/index.html`) subiu no commit `9dcaa4b`. A loja em
`caracore-loja` é superfície do Release Builder -- lida para conferir, não alterada.

Sobre o literal de versão em tela: `ionic/app/src/pages/SettingsPage.tsx`, citado no laudo como
`:518`, **não existe** nesta árvore. Corrigido em 08/12: `grep -rn "1\.0\." ionic/src` devolve
**zero** linhas na árvore de `cf9bbd8`. A redação anterior citava as linhas 70 e 75 de
`src/i18n/native.ts` como se fossem o resultado dessa busca; as duas linhas existem e são de fato as
expressões regulares que interpretam o texto de versão vindo da ponte, mas nenhuma delas contém
`1.0.`, então a busca não as encontra. A conclusão segue de pé, e mais forte com zero ocorrências:
não há número de versão fixado em tela. A versão que aparece no aparelho vem do pacote:
`FonteDeVersaoDoAparelho.java:87` devolve `PackageInfo.versionName`. Nada em tela precisou ser
corrigido porque nada em tela fixava número.

**D5 -- o que a 1.0.1 publicada contém, lido dentro do pacote.** A pergunta do dono era se o upgrade
real cria o segundo banco. A prova mais barata não é leitura de código: é procurar o nome do arquivo
no `classes.dex` de cada APK:

| Pacote | `caracore_eco.db` no dex | `eco_cobertura.db` no dex | classe `BancoSessoesCobertura` | bytes do dex |
| --- | --- | --- | --- | ---: |
| 1.0.0 publicado | sim | **não** | **não** | 221.856 |
| 1.0.1 publicado | sim | **não** | **não** | 222.596 |
| 1.0.2 assinado (disco) | sim | sim | sim | 322.632 |
| 1.0.3 React (disco, debug) | sim | sim | sim | 8.964.280 |
| 1.0.3 publicado (*Latest*, `v1.0.3`) | sim | sim | sim | 7.292.196 |

A linha nova (1.0.3 publicado) é de 08/12 e foi medida no pacote publicado, não deduzida: o
`dist/caracore-eco-1.0.3.apk` de 3.388.829 bytes (SHA-256 `12608f4b…6f03c9f4`) tem os três nomes
dentro dos `classes.dex`.

Ou seja: quem está na 1.0.1 tem **um** banco (`caracore_eco.db`, `EsquemaBanco.java:39`,
`VERSAO = 1` em `:42`, apelido em `EcoBanco.java:52,55`). O `eco_cobertura.db` é criação do código que
declara `BancoSessoesCobertura` (`VERSAO = 3`, `BancoSessoesCobertura.java:18`, nome em `:21`) e nasce
na primeira abertura do pacote que o contém -- a 1.0.2 para cima. O esquema da operação **não** subiu
com a versão. As duas frases que prometiam "dois bancos" descrevem a 1.0.3, não a 1.0.1, e onde isso
precisa constar é no roteiro D4 do `ionic/README.md` (passos 3 a 7) -- ali os dois bancos já estão
nomeados como destinos `1` e `3`, com a ordem explícita de medir a origem em vez de assumir.

**Método efetivo, dito sem rodeios.** A conclusão acima vem de: comparação byte a byte das entradas
dos APKs (`zipfile`), leitura do dex embarcado em cada pacote, fonte atual, e os ensaios registrados
nas seções D4/D5 do `ionic/README.md`. **Não** houve upgrade executado 1.0.1→1.0.3 com a chave oficial.
No AVD `eco-rel-33` o `adb install -r` foi **recusado** (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`,
`Failed to finalize session`, `versionsCode ... signatures do not match`) porque a base instalada era
oficial e o candidato, debug: a recusa prova identidade de certificado, não o caminho de upgrade. A
escuta na porta 18101 vista durante as medições não pertencia a este repositório -- `tools/desktop-launcher.mjs`
não existe aqui -- e o processo já havia encerrado quando foi consultado. A perna oficial do D4 continua
aberta, com dono (Release Builder) e roteiro escrito.

**Gate da passada.** Web `npm test`: 23 casos, zero falhas, zero pulos. JVM do módulo React/Android:
**441** testes em 31 classes, zero falhas/erros/pulos. JVM do módulo nativo: **440** em 30 classes,
zero falhas/erros/pulos. Os dois `testDebugUnitTest` foram executados **sem cache**
(`--no-build-cache --rerun-tasks`) -- na primeira tentativa o Gradle devolveu `FROM-CACHE`, e o cache
era legítimo: nenhum `BuildConfig.java` é gerado neste projeto (`find android/build -name BuildConfig.java`
vazio), então `versionCode` não entra em classe compilada e nenhum input de teste mudou. Ainda assim a
execução real foi refeita (41 s no nativo, 69 s no React). Os dois `assembleDebug` terminaram
`BUILD SUCCESSFUL`. O `lintDebug` **não** foi reexecutado nesta passada: as contagens de 105/91 avisos
das rodadas anteriores valem para as árvores que descrevem, e nada de código mudou aqui.

**Higiene medida.** `git diff --check` vazio nos seis arquivos. `git ls-files --eol` responde `i/lf`
em todos: o índice guarda **LF**, e a árvore de trabalho está CRLF porque `core.autocrlf=true` e não há
`.gitattributes` -- a exceção é `android/build.gradle`, cuja árvore ficou LF (daí o aviso
`LF will be replaced by CRLF the next time Git touches it`, que é o attr, não um defeito). As inserções
respeitaram o terminador de cada arquivo na árvore; o que entra no índice é LF, e `git diff --numstat`
devolve só o que esta passada escreveu (144/0 em `ionic/README.md`, 127/0 em `BUILD.md`, 88/2 em
`docs/04-status-e-continuidade.md`), sem regravação do arquivo inteiro. Byte a byte: zero BOM, zero
`U+FFFD`; `ionic/README.md`, `ionic/src/main.tsx` e os dois `build.gradle` são ASCII puro (o README
tinha zero bytes não-ASCII e continua tendo); `BUILD.md` e `docs/04` seguem UTF-8 como sempre foram --
os 57 bytes não-ASCII do `docs/04` são todos anteriores a esta passada. Mensagem de commit em ASCII.

**O que esta passada não fez.** Nenhuma etiqueta, nenhuma release, nenhum `dist/` regenerado, nenhuma
consulta a `E:` ou `E:\CC_KEYS`, nenhum comando em Railway, nenhum toque em `emulator-5556`, nenhuma
alteração em repositório vizinho. Publicação do `1.0.3` (cópia nomeada `caracore-eco-1.0.3.apk`,
`SHA256SUMS`, catálogo do canal, manifesto assinado) segue sendo ato do Release Builder, com o
`versionCode` e o `versionName` lidos do APK e não do nome do arquivo.

### 10.20 Lote dos defeitos 1 a 3 da 8a rodada do Eco Validator (08/12/2026, noite)

Despacho do dono: corrigir, sobre a ponta `f24a2e1`, os três defeitos confirmados na 8ª rodada
somente-leitura (laudo fora da árvore versionada, em `%TEMP%\cc-eco-validator-08-12-r8\LAUDO-8a-rodada-2026-12-08.md`),
com build, teste, um commit limpo e `git push`. Sem etiqueta, sem release, sem `versionCode` novo.

**Defeito 2 / D9 — o ícone do lançador.** Copiar os mipmaps do mascote não bastava, e esse é o ponto
que o laudo não fechava: `ionic/android/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
qualifica `-anydpi-v26`, que tem prioridade sobre qualquer `mipmap-<densidade>` em API 26 ou mais
novo. Com o XML adaptativo no lugar, o lançador continuaria resolvendo
`@color/ic_launcher_background` + `@mipmap/ic_launcher_foreground`, ou seja, a marca do template.
A passada fez as duas partes:

| Operação | Arquivos |
| --- | --- |
| substituídos byte a byte pelo mascote da árvore legado | `ionic/android/app/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png` e os cinco `ic_launcher_round.png` — 10 arquivos, 122.115 B |
| removidos (iconografia do template) | os dois `mipmap-anydpi-v26/*.xml`, os cinco `mipmap-*/ic_launcher_foreground.png`, `drawable-v24/ic_launcher_foreground.xml`, `drawable/ic_launcher_background.xml`, `values/ic_launcher_background.xml` — 10 arquivos |

A árvore legado (`android/src/main/res/mipmap-*`) não foi tocada; ela é a fonte. Prova no pacote
gerado por esta passada (`ionic/android/app/build/outputs/apk/debug/app-debug.apk`, 4.659.208 B,
SHA-256 `4618f6a851f1d242509ca1e7073a3cab8784c08a9716abc2c3693087281191a5`): `aapt2 dump badging`
devolve `application-icon-160/240/320/480/640` apontando para `res/mipmap-*-v4/ic_launcher.png`,
sem nenhuma entrada `anydpi`; os dez PNGs extraídos do APK têm SHA-256 idêntico aos dez do
`android/src/main/res/mipmap-*/`; e o `xxxhdpi` foi aberto no visor como imagem. Não sobrou nada de
`foreground`/`anydpi` de lançador no zip — as duas únicas ocorrências de `foreground` são
`res/color/abc_hint_foreground_*`, do AndroidX. `versionCode`/`versionName` seguem 4 / `1.0.3`.

**Defeito 1 / D10 — barra de status e inseto de topo.** A causa é de camada, não de CSS: com
`android.adjustMarginsForEdgeToEdge` ausente, `CapConfig.java:57` usa o default `"disable"` e
`CapacitorWebView.edgeToEdgeHandler()` sai na primeira linha, antes de instalar o listener que
aplica as margens — por isso o `env(safe-area-inset-top)` do `layout.css` chegava a zero mesmo com
`viewport-fit=cover`. Somar o `env()` no CSS, sozinho, não consertaria nada. Então:

- `ionic/capacitor.config.ts:7-12` passa a declarar `adjustMarginsForEdgeToEdge: 'auto'`. O ramo
  `"auto"` só age em API 35 ou mais novo, que é exatamente o caso do Android 15 do lojista
  (`targetSdk 35` em `ionic/android/variables.gradle:4`).
- `ionic/src/theme/layout.css:47` soma `env(safe-area-inset-top, 0px)` ao `--padding-top` do
  conteúdo dentro do bloco `@supports`, e `:356` faz o mesmo na regra de paisagem, que antes
  anulava o termo ao reescrever `--padding-top: 0.75rem`.
- `MainActivity.java` ficou com 16 linhas: não foi acrescentado `enableEdgeToEdge()` nem
  `setDecorFitsSystemWindows`, porque as margens do Capacitor somadas a um inseto aplicado duas
  vezes produziriam espaço duplo. Decisão declarada, não omissão.

Prova no artefato: `assets/capacitor.config.json` dentro do APK novo carrega
`"adjustMarginsForEdgeToEdge": "auto"`, e a folha `assets/public/assets/index-Q3iZZACR.css` contém
`--padding-top: calc(1rem + env(safe-area-inset-top, 0px))` e `calc(.75rem + env(...))`. Em API 33 o
comportamento não muda: lá o `env(safe-area-inset-top)` é `0px` medido, então `calc(1rem + 0px)`
equivale ao `1rem` de antes. **NÃO EXECUTADO:** a foto do topo em Android 15 — a bancada não tem AVD
de API 35; o que existe é o `eco-rel-33`.

**Defeito 3 / D11 e D12 — abertura em estado de fábrica.** `OperacaoLocal.java:754-758` devolvia
`Fonte.WIFI` quando `fonte_cobertura` não estava gravada; como a semeadura de `config`
(`EsquemaBanco.java:391-407`) cria 12 chaves sem essa, o celular que sai da caixa abria na única
fonte que não conta nada, sem botão de ação. O default passou a ser `BLUETOOTH`, com uma linha
dizendo o porquê. Semear a chave de propósito não foi escolhido: o default na leitura cobre também
os bancos que já existem e nunca gravaram a fonte.

Na superfície do app, `ionic/src/App.tsx:261` mantém a opção `WIFI` na lista, mas `disabled`, e
`:284-304` passa a ter dois ramos: com Bluetooth, o botão de iniciar/pausar/retomar de antes; com
fonte de roteador gravada no aparelho, o botão `Usar leitura Bluetooth` (`action.useBluetooth`), que
chama o próprio `selectSource('BLUETOOTH')`. Desvio declarado do remédio sugerido pelo laudo ("tirar
a opção do seletor"): se a opção sumir, um aparelho que gravou `WIFI` mostra um valor que não existe
na lista e continua sem nenhum botão — o estado travado que o defeito descreve. E foi reescrita a
copy que mandava o lojista configurar o que o app não oferece: `pt-BR.ts:60` (`indicators.noRouter`)
e `:65` (`report.noWifiSamples`) agora dizem que a contagem pelo roteador ainda não existe e que a
leitura vem do Bluetooth. As telas legadas (`TelaCobertura.java:224`, `TelaOperacaoLocal.java:853`)
continuam com o roteador no `spinner`; ficaram fora porque o defeito nomeado é a superfície React.

**Gate da passada.** Web `npm test`: 23 casos, zero falhas. `tsc --noEmit` limpo e `vite build` ok
(`dist/` = 11 arquivos, 486.853 B; `index-CtA_NsCM.js` 417.491 B; `index-Q3iZZACR.css` 40.928 B).
JVM do módulo React/Android: **441** testes em 31 classes, zero falhas, erros ou pulos. JVM do módulo
nativo: **440** em 30 classes, zero falhas, erros ou pulos. `assembleDebug` do módulo React:
`BUILD SUCCESSFUL`. Nenhum caso de unidade novo foi acrescentado: a costura de `fonteConfigurada`
exige `Context` e banco, ou seja, é perna instrumentada (`androidTest`), que não roda nesta bancada.
O APK de debug da rodada anterior (4.376.334 B) foi sobrescrito por este build e não havia cópia
byte-idêntica fora da árvore, então o delta de +282.874 B não está atribuído entrada a entrada —
declarado como limitação desta medição. O que se atribui: as 10 entradas a menos no zip
(455 → 445) são exatamente os 10 arquivos de template removidos.

**Higiene medida.** `git diff --check` com saída vazia. `git ls-files --eol` devolve `i/lf` em todos
os arquivos tocados; na árvore, `capacitor.config.ts`, `layout.css`, `App.tsx` e `BUILD.md` seguem
CRLF e `pt-BR.ts` e `OperacaoLocal.java` seguem LF (como já estavam), sem mistura dentro de arquivo.
Zero BOM, zero `U+FFFD`. ASCII puro preservado em `capacitor.config.ts`, `layout.css`, `App.tsx` e
`OperacaoLocal.java` (zero bytes acima de 127, inclusive no comentário novo); os acentos de
`pt-BR.ts` são o conteúdo do arquivo. Mensagem de commit em ASCII.

**O que esta passada não fez.** Nenhuma etiqueta, nenhuma release, nenhum `versionCode`/`versionName`
novo, nenhum toque em `dist/` publicado, na vitrine ou em `docs/index.html` (superfície do Site
Builder), nenhuma alteração em repositório vizinho. Nenhum acesso a `E:` ou `E:\CC_KEYS`, nenhum
comando no Railway, nada endereçado a `emulator-5556`, nenhuma mudança em WSL/Docker. Ficam para a
próxima rodada do validator, com aparelho ou AVD: a foto do topo em Android 15 (Defeito 1), a
primeira abertura em estado de fábrica depois do `pm clear` e o botão `Usar leitura Bluetooth` num
aparelho que gravou a fonte do roteador (Defeito 3), e o lançador renderizado na gaveta (Defeito 2,
cuja prova de byte está acima).

### 10.21 Nucleo real de contagem: presenca por fonte, chave com dominio e a primeira implementacao de `FonteClientesWifi` (08/12/2026, noite)

Despacho do dono: implementar o nucleo de contagem das duas fontes (Bluetooth e Wi-Fi/rede), com o
registro real de sessoes (presenca, fluxo e permanencia com deduplicacao por janela), teste unitario
e de integracao, higiene, **um** commit limpo e `git push` -- sem etiqueta, sem release, sem tocar
em repositorio vizinho.

**O que faltava para a contagem ser real.** A tabela de presenca nao tinha dimensao de fonte:
`presenca_aberta(chave, id_sessao, entrada, ultimo_sinal)` com `chave PRIMARY KEY` (estado anterior no
`f24a2e1`), entao a mesma estacao vista pelo Bluetooth e pela rede ocupava a mesma linha e a segunda
escrita apagava a primeira. `FonteClientesWifi` nao tinha nenhuma implementacao em `src/main` -- o
unico caminho vivo era o ramo "sem fonte" do `OperacaoLocal`, que devolve lista vazia. E a
deduplicacao por janela de tempo so existia no `ObservadorBluetooth`: nao havia observador de rede.

**Chave com dominio de fonte.** `android/src/main/java/br/com/caracore/eco/dominio/ChaveDeSessao.java:17`
concentra o pseudonimo: `pseudonimo(String)` (`:26`) e SHA-256 dos bytes UTF-8 em hex minusculo --
literalmente a formula que estava inline no `ObservadorBluetooth`, o que preserva os bancos ja
instalados -- e `pseudonimo(fonte, identificador)` (`:31`) e o hash de `fonte + U+0000 + identificador`,
com o separador que impede que Bluetooth e rede da mesma estacao virem a mesma linha.
`dominio/ObservadorBluetooth.java:181-182` passa a delegar. A prova de nao-perda nao e a funcao nova
contra si mesma: o vetor `b74a63215e8238b06a09ff6b8ccd7d3a49650a849dc5d228b933774c0518ef17` esta pinado
em `ChaveDeSessaoTest` saido de um `new ObservadorBluetooth().observar(...)` real.

**Observador de rede.** `dominio/ObservadorRedeWifi.java:25` espelha o de Bluetooth com a mesma
`JANELA_SEM_SINAL_MS = 90_000L` (`:27`, usada no construtor sem argumento `:64`) para as duas fontes
serem comparaveis: `observar` (`:79`) emenda a sessao se o sinal cai dentro da janela e abre outra fora
dela; `varrer(List<String>, long)` (`:101`) ignora linha nula ou em branco; `amostrar` (`:112`) fecha o
que expirou e devolve a amostra; `confirmarEncerradas` (`:121`) recusa quantidade fora do intervalo;
`sessoesParaRelatorio` (`:128`) soma o historico as presencas em andamento; `exportarPresencas` (`:143`)
e `restaurarPresencas` (`:158`) reaproveitam `ObservadorBluetooth.PresencaPersistida`, entao o
checkpoint e um so. A classe cria `SessaoCobertura`, nunca uma `Leitura` com `Tecnologia.WIFI`: a regra
de privacidade do `MotorDeResidencia` continua intacta.

**Do registro ao relatorio.** `dominio/AmostrasDeSessoes.java:17` converte sessoes em amostras
agregadas: um ponto por `entrada` distinta (TreeSet, ordem crescente), `presentes` contando as sessoes
que cobrem o instante e `novas` contando as que comecam ali, so sessoes validas, lista devolvida
imutavel. `aparelho/FonteClientesWifiDoRegistro.java:20` e a primeira implementacao de
`FonteClientesWifi` fora de `androidTest`: define o contrato `Registro` (`:25`), corta o inicio no marco
ativo (`:44`, `Math.max(inicio, registro.inicioContagem())`) e nem consulta o banco se a janela inteira
e anterior ao marco.

**Banco: v3 para v4.** `aparelho/BancoSessoesCobertura.java:19` sobe `VERSAO` para 4 e o passo novo
(`:55-64`) e protegido por `temColunaFonte` (`:83`, iterando `PRAGMA table_info(presenca_aberta)`):
vindo de um v3 real a coluna falta e o `ALTER TABLE ... ADD COLUMN fonte TEXT NOT NULL DEFAULT
'BLUETOOTH'` mais o `idx_presenca_fonte` rodam; vindo de v1 ou v2 a tabela acabou de ser criada no
formato novo pela rotina de v3 (`criarPresencasAbertas`, `:75`), e repetir o `ALTER` derrubaria a
migracao inteira -- por isso o `if`. O caso instrumentado
`BancoSessoesCoberturaInstrumentadoTest.bancoDoAppGravaNoDiretorioDaAplicacaoESobeParaAVersaoQuatro`
prova as duas rotas (v2 -> v4 sem `ALTER` duplo e `user_version` 4 no fim). Toda escrita passou a
carregar a fonte: `sincronizarSessoes` (`:117`) faz `INSERT OR REPLACE` com `fonte` e apaga por
`chave = ? AND fonte = ?`; `sincronizarBluetooth` (`:113`) virou atalho dela; `presencasAbertas()`
(`:146`) le a do Bluetooth e `presencasAbertas(fonte)` (`:149`) a que for pedida; `consultar` (`:163`)
filtra `WHERE fonte = ? AND saida > ? AND entrada < ?`.

**Fio no `OperacaoLocal`.** campo `observadorRedeWifi` (`aparelho/OperacaoLocal.java:129`), criacao e
restauracao das presencas de rede na abertura (`:154-156`) e ligacao da fonte no construtor
(`:157-167`), sem precisar de injecao. `registrarEstacoesWifi(List<String>, long)` (`:293`) e a entrada
unica e tem porta: se a fonte escolhida nao e `WIFI`, nao grava linha nenhuma; depois varre, sincroniza
e confirma (`:297-300`). `selecionarFonteCobertura` (`:237`) grava a escolha e o relatorio por sessoes
(`:312`, `:343`) soma as sessoes do observador de rede quando a fonte e `WIFI`.

**UI.** `ionic/src/App.tsx:216-219` separam o que e leitura ativa por fonte: na de rede o selo e
`reading.networkActive` / `reading.networkIdle` conforme existam varreduras no periodo, no Bluetooth
continua `reading.active` / `reading.stopped`; o selo do cabecalho (`:240-241`) passou a usar esses dois
eixos em vez de so `bluetoothActive`, que na fonte de rede deixava a tela dizendo "Leitura parada" com
a leitura de rede ligada. `pt-BR.ts:30-31` traz as duas frases novas e `:62`, `:67`, `:73` foram
reescritas para dizer de onde vem o numero (varreduras registradas no aparelho) e o que fazer quando nao
ha nenhuma (tocar em `Usar leitura Bluetooth`, chave `action.useBluetooth` que existe na tela). A opcao
`WIFI` do seletor (`App.tsx:266`) continua `disabled`, e isto e deliberado: nenhum codigo de producao
chama `registrarEstacoesWifi`, entao habilitar a opcao levaria o lojista a uma tela que so mostra vazio.
O `ionic/tests/i18n.test.mjs` agora trava esse contrato: os dois estados existem, nenhum texto promete o
que o app nao tem, e a frase do grafico vazio aponta para um botao real.

**Gate da passada.** Web: `npm test` com **24** casos, zero falhas. `tsc --noEmit` limpo; `vite build`
ok -- `dist/` com 11 arquivos e 487.282 B, `index-VrPYjh1m.js` de 417.920 B na entrada e
`index-Q3iZZACR.css` de 40.928 B inalterado. Cartilha da casa `ferramentas\rodar-testes-unitarios.bat`:
**`OK (480 tests)`** / `PORTAO VERDE` (antes 440). JVM do modulo nativo (`android/`): **480** em 35
classes, zero falhas/erros/pulos. JVM do modulo React/Android (`ionic/android`): **481** em 36 classes,
zero falhas/erros/pulos. Os **+40** casos novos estao em 5 arquivos: `ChaveDeSessaoTest` 7,
`ObservadorRedeWifiTest` 13, `AmostrasDeSessoesTest` 7, `FonteClientesWifiDoRegistroTest` 8,
`ContagemRedeIntegracaoTest` 5. Empacotamento `:app:assembleDebug` `BUILD SUCCESSFUL`: o
`app-debug.apk` de 4.659.208 B traz no `classes.dex` `ChaveDeSessao`, `ObservadorRedeWifi` (mais
`$Amostra` e `$Presenca`), `AmostrasDeSessoes` e `FonteClientesWifiDoRegistro` (mais `$Registro`) -- as
quatro classes novas vao no pacote, nao so no compile.

**Ajuste de instrumento, nao de codigo.** O rodador da casa monta a lista de fontes por pacote e o
pacote `aparelho` depende do SDK, entao os dois arquivos novos que **nao** importam nada do Android
(`FonteClientesWifi.java` e `FonteClientesWifiDoRegistro.java`) entraram na lista do
`ferramentas/rodar-testes-unitarios.bat`; sem eles a cartilha nascia vermelha com 23 "cannot find
symbol". O `OK (480 tests)` acima ja e o resultado com o ajuste.

**Perna instrumentada: compilada, nao executada.** Em `android/`, `:assembleDebug :assembleRelease
:compileDebugAndroidTestJavaWithJavac` saiu com exit 0, o que prova que os dois arquivos `androidTest`
editados (`BancoSessoesCoberturaInstrumentadoTest.java`, +66/-2, e `OperacaoLocalInstrumentadoTest.java`,
+59/-0) compilam contra o SDK real com a coluna `fonte` e o `ChaveDeSessao`. A execucao exige aparelho
ou AVD e nao foi pedida nesta ronda, entao o que os casos afirmam sobre migracao v2 -> v4 e sobre as
duas fontes na mesma estacao continua **NAO EXECUTADO**.

**Higiene medida.** `git diff --check` sem saida de whitespace. Nos 23 arquivos do lote (14 alterados e 9
novos), medidos nos blobs indexados: zero `U+FFFD`, zero BOM, e `CR = 0` exceto onde o CRLF ja era o
formato do arquivo antes do
lote (`App.tsx`, `BUILD.md`, `ionic/README.md`, os tres `docs/*.md` e `rodar-testes-unitarios.bat`) --
sem mistura dentro de arquivo. Java em ASCII puro nos 14 arquivos `.java` do lote (zero bytes acima de
127, inclusive nos comentarios); os unicos bytes acima de 127 estao em `BUILD.md`, nos tres `docs/*.md`,
em `ionic/README.md`, em `pt-BR.ts` e nas alternancias `n[aa]o` com acento opcional do
`i18n.test.mjs` -- arquivo que ja tinha 26 linhas assim no `f24a2e1`. Mensagem de commit em ASCII.

**O que esta passada nao fez.** Nenhuma etiqueta, nenhuma release, nenhum `versionCode`/`versionName`
novo, nada publicado. Nenhuma inventao de contrato de roteador: quem alimenta `registrarEstacoesWifi`
em producao e decisao do dono, e ate ela existir a fonte de rede so conta o que o proprio aparelho
registrou. As telas legadas (`TelaCobertura.java:224`, `TelaOperacaoLocal.java:853`) continuam com o
roteador no `spinner`, fora do escopo nomeado. Nenhum acesso a `E:` ou `E:\CC_KEYS`, nenhum comando no
Railway, nada enderecado a `emulator-5556`, nenhuma mudanca em WSL/Docker, nenhum toque em
`docs/index.html` (superficie do Site Builder) e nada da superficie de release/assinatura (superficie
do Release Builder). Docs de estado realinhados com nota datada em `docs/00` (bloco "O que ainda nao
existe"), `docs/03` (inventario do banco separado), `docs/04` (tres lugares: restriicao de
continuidade, tabela de bancos por versao e nota do relatorio de 24 horas) e `ionic/README.md` (bloco
de leitura honesta), porque "nenhuma implementacao de `FonteClientesWifi` mora em `src/main`" e "banco
na versao 3" deixaram de ser verdade com este lote. Correcao de ancora da ronda 10.20:
`ionic/src/theme/layout.css:47` (o texto dizia `:48`).

### 10.22 A escuta de rede entra no ciclo real: o aparelho ouve o segmento em vez de pedir a lista (08/12/2026, noite)

Despacho do dono (lote B sobre a oficina `caracore-eco`): implementar e conectar as classes existentes no
fluxo real de execucao -- uma implementacao concreta de `FonteClientesWifi` fora de `androidTest`, o
registro real no `BancoSessoesCobertura` para as duas fontes e a opcao Wi-Fi reabilitada na interface --
com teste unitario e de integracao, higiene, **um** commit limpo e `git push`, sem etiqueta e sem
release. Premissa corrigida na abertura da ronda: o despacho nomeia a base `a31b19f`, mas o `HEAD` medido
era `f4133d2` (10.21), cujo pai **e** o `a31b19f`; o trabalho seguiu para frente, sem reset.

**O que a plataforma devolve, medido antes de escrever codigo.** No `android.jar` das API 35 e 36 usadas
por este build nao existe lista publica de clientes conectados: `getConnectedClients` e `WifiClient` nao
estao na superficie publica e `TetheringManager` nao aparece entre as classes publicas. O unico caminho
publico e `getScanResults()`, que lista **pontos de acesso** -- e a regra da casa
(`docs/03-inventario-regras-negocio.md:77-82`) probe contar ponto de acesso como cliente. Um `startScan()`
ainda gastaria o orcamento de varredura do `ScanThrottleGuard` (4 varreduras / 2 min em frente) e
devolveria resultado velho carimbado como novo. Entao o lote nao pede nada a rede: escuta.

**Tres arquivos novos.** `aparelho/EscutaDeAnuncios.java:20` e o contrato sem SDK: `enum Motivo` (`:24`,
`RADIO_DESLIGADO`, `SEM_CONEXAO_WIFI`, `RECUSADA_PELO_SISTEMA`, `FALHA_DE_REDE`),
`final class Indisponivel extends IOException` (`:36`) com `motivo()` (`:47`), e `anunciar(long janelaMs)`
(`:56`). A regra gravada no javadoc e a do lote: lista vazia **e** fato ("ninguem se anunciou"), recusa
tem de lancar `Indisponivel` -- nao se devolve zero para o que nao aconteceu.
`aparelho/LeitorRedeLocal.java:26` e a cola testavel na JVM: `JANELA_PADRAO_MS = 5_000L` (`:32`),
`Resultado` com `escutou()` / `aparelhos()` / `estado()` (`:35`), `interface EnderecosProprios` (`:64`) e
`DaPlataforma` (`:70`, pula placa desligada e loopback). `varrer()` (`:124`) primeiro le o endereco
proprio e, se ele falhar, recusa com `ESTADO_SEM_ENDERECO_PROPRIO` (`:90`) **antes** de abrir janela;
depois chama `escuta.anunciar(janelaMs)`, deduplica, apara e exclui o proprio endereco, e publica
`ultimoEstado`/`escutaOk` em campos volatile (`:161`, `:166`, `:176`).
`aparelho/EscutaAnunciosMulticast.java:49` e a producao: `224.0.0.251` (`:52`) na porta `5353` (`:55`),
pacote de 512 B so para ler a origem (`:58`), `anunciar` (`:72`) confere radio e conexao
(`EstadoWifiLocal`), adquire `MulticastLock("eco-rede")`, entra no grupo e acumula
`pacote.getAddress()` ate o prazo; corpo nunca e guardado.

**Fio no ciclo que ja existia.** O coracao e o `ServicoTurnoLocal`, que da batida a cada 30 s
(`ServicoTurnoLocal.java:59`, `PASSO_MS`) e passa a chamar `baterLeituraRede(agora)` na batida (`:72`).
`OperacaoLocal.baterLeituraRede` (`OperacaoLocal.java:274`) so age com a fonte `WIFI` escolhida e sem
escuta em voo (`:275`), e lanca a daemon nomeada `eco-rede`; o trabalho cai em `escutarRedeLocal` (`:292`),
que devolve sem gravar nada se `!amostra.escutou()` (`:294`) e senao registra no banco com o fim da janela
(`:299` -> `registrarEstacoesWifi`, `:354`), liberando a marca em `finally` (`:301`). O leitor nasce no
construtor (`:143`, `:171`) e ha duas portas de teste: `configurarLeitorRede` (`:258`) e o
`configurarFonteClientesWifi` (`:249`), que ja era a costura da API autorizada de roteador. No modulo
React, `EcoCoveragePlugin.setSource` da a primeira batida ao trocar de fonte (`:69`) e o `dashboard`
devolve `wifiListening` (`:245`) e `wifiStatus` (`:246`). A permissao nova e normal, nao de runtime:
`CHANGE_WIFI_MULTICAST_STATE` nos dois manifestos (`android/src/main/AndroidManifest.xml:58`,
`ionic/android/app/src/main/AndroidManifest.xml:19`).

**Interface: a opcao Wi-Fi voltou, com o estado em vez do zero.** `ionic/src/services/coverageState.ts:19`
concentra `readingIndicator(dashboard)`, que decide o selo por fonte -- na de rede pelo `wifiListening`
recem-criado, no Bluetooth pelo ciclo do turno. `ionic/src/i18n/native.ts:75` traduz a frase vinda do
Java: sete mensagens fixas (`:44`) mais a regex `Escuta local ativa; N aparelho(s)...`, que vira
`wifi.active` com a contagem; texto desconhecido passa sem maquiagem. `ionic/src/App.tsx:211` mostra a
frase na tela e `:214` usa o seletor; a `<option value="WIFI">` (`:260`) sai de `disabled` com o rotulo
`source.wifiLocal` ("Wi-Fi da rede local"). Renomes desta pasada: `source.wifiRouter` -> `source.wifiLocal`;
`indicators.routerStay`/`routerSamples`/`noRouter` -> `networkStay`/`networkSamples`/`noNetworkSamples`
(`pt-BR.ts:61`, `:64`, `:65`), porque a fonte deixou de ser o roteador; `report.noWifiSamples` (`:70`) e as
frases `wifi.*` (`:43-50`); o campo morto `wifiActive` (zero leitores medidos) deu lugar a `wifiListening`
em `ecoCoverage.ts` e no payload Java.

**A assimetria que ensinou o teste de integracao.** `BancoSessoesCobertura.consultar` le so
`sessao_cobertura` (sessoes **fechadas**), enquanto a presenca viva mora em `presenca_aberta`; por isso o
grafico do painel via `FonteClientesWifiDoRegistro`/`AmostrasDeSessoes` so mostra numero depois que a
sessao fecha, e o fechamento exige `instante - ultimoSinal >= ObservadorRedeWifi.JANELA_SEM_SINAL_MS`
(90 s). Sessao aberta de duracao zero e descartada por `RelatorioCobertura.sessoesCobertura`. Os casos
instrumentados foram escritos contra essa leitura, nao contra a intuicao: batida em `agora`, em
`agora + MINUTO` e o fechamento em `agora + 3 * MINUTO`, com pico e amostras conferidos em `relatorioWifi`
e as passagens em andamento em `relatorioSessoesCobertura`.

**Testes.** `android/src/test/java/br/com/caracore/eco/aparelho/LeitorRedeLocalTest.java` (novo, 13
casos na JVM com `EscutaFalsa` e `EnderecosFalsos`): deduplicacao e ordem, exclusao do endereco proprio,
linha em branco e nula, janela passada literal ao contrato, construtor padrao usando
`JANELA_PADRAO_MS`, amostra vazia mas escutada continua sendo fato, os quatro `Motivo` devolvem frases
distintas (assercado contra `Motivo.values().length`), `IOException` generico nao vaza texto nem
endereco, falha do endereco proprio impede abrir janela (`janelasPedidas` vazio) e os guardas do
construtor. `android/src/androidTest/java/br/com/caracore/eco/aparelho/LeituraRedeRealInstrumentadoTest.java`
(novo, 4 casos) dirige o `OperacaoLocal` com thread real e SQLite real: R-1 duas estacoes entram, ficam e
saem e viram duas sessoes fechadas com a `presenca_aberta` zerada; R-2 com a fonte Bluetooth nenhuma
janela e aberta e nada e gravado; R-3 o endereco proprio nao vira linha; R-4 a recusa mostra o motivo,
nao apaga a presenca aberta e nao fabrica sessao fechada. Cartilha da casa
`ferramentas\rodar-testes-unitarios.bat`: **`OK (493 tests)`** / `PORTAO VERDE` / `EXITCODE=0` (antes 480;
os 4 arquivos sem Android entraram na lista do `:116-119`). JVM do modulo nativo: **493** em 36 classes,
zero falhas/erros/pulos. JVM do modulo React/Android (`ionic/android`): **494** em 37 classes, zero
falhas/erros/pulos. Web: `node --test` com **29** casos (eram 24), zero falhas -- `coverage-state.test.mjs`
sao 3 novos e `i18n.test.mjs` ganhou 2; `tsc --noEmit` exit 0 e `vite build` ok.

**Correcao de compilacao achada pelo empacotamento.** O `assembleRelease` pegou o que o debug nao pegou:
`NetworkInterface.getByName` langa `SocketException` e o `interfaceDoWifi` so tratava `SecurityException`
-- `error: unreported exception SocketException`. Agora a placa inacessivel tambem devolve `null`
(`EscutaAnunciosMulticast.java:143`) e o soquete segue no padrao do sistema, que e o proprio segmento.

**Pacote.** `:assembleDebug` e `:assembleRelease` `BUILD SUCCESSFUL`: `caracore-eco-debug.apk` 409.773 B e
`caracore-eco-release-unsigned.apk` 280.322 B (sem `-PecoAssinarRelease`, para nao tocar em chave). A
prova de que o codigo vai no app e no `dex`: no `classes3.dex` estao `LeitorRedeLocal` (10 nomes de
classe), `EscutaAnunciosMulticast` (2) e `EscutaDeAnuncios` (7), somando 11 / 3 / 8 ocorrencias pelas
cinco entradas `.dex`. O `app-debug.apk` do modulo Ionic (4.744.741 B) compilou o `EcoCoveragePlugin` com
os dois campos novos.

**Higiene medida.** `git diff --check` sem saida. Nos 21 arquivos do lote (14 alterados, 7 novos), na
arvore de disco: zero `U+FFFD`, zero BOM e EOL uniforme dentro de cada arquivo -- CRLF puro em `App.tsx`,
`BUILD.md`, `ionic/README.md`, `ecoCoverage.ts`, `android/src/main/AndroidManifest.xml`,
`rodar-testes-unitarios.bat` e nos dois `docs/*.md`; LF puro nos 6 `.java` e nos demais `.ts`/`.mjs`/`.xml`.
A comparacao com o blob do `HEAD` nao vale como prova de EOL: sem `.gitattributes` e com
`core.autocrlf=true` o indice guarda LF, entao a medicao e feita na arvore. Todo texto novo deste lote
e ASCII: os 6 `.java`, o `.mjs` novo e as 120 linhas de `BUILD.md` deste lote tem zero bytes acima de
127. As unicas linhas adicionadas com acento sao 12 de texto de interface em `pt-BR.ts` e 5 alternancias
acentuadas do `i18n.test.mjs`; os dois arquivos ja viviam assim. Mensagem de commit em ASCII.

**O que esta pasada nao provou.** A execucao instrumentada dos 4 casos novos exige aparelho ou AVD e nao
foi pedida: o que eles afirmam sobre janela, expiracao de 90 s e recusa continua **NAO EXECUTADO** -- e
compilado (`compileDebugAndroidTestJavaWithJavac` com exit 0 nos dois modulos). Tambem nao medido: se o
segmento real de uma loja anuncia algo (roteador com isolamento de clientes e aparelho que nao anunciam
ficam fora, e a escuta devolve lista vazia como fato). Quem precisa do total do roteador continua com a
injecao pela API autorizada em `configurarFonteClientesWifi` (`OperacaoLocal.java:249`) -- decisao do dono,
fora deste lote. Nenhuma etiqueta, nenhuma release, nenhum `versionCode`/`versionName`, nada publicado.
Nenhum acesso a `E:` ou `E:\CC_KEYS`, nenhum comando no Railway, nada enderecado a `emulator-5556`,
nenhuma mudanca em WSL/Docker, nenhum toque em `docs/index.html` (superficie do Site Builder) e nada da
superficie de release/assinatura (superficie do Release Builder). Docs de estado realinhados com nota
datada em `docs/00-alinhamento-produto-e-arquitetura.md` (bloco "O que ainda nao existe"),
`docs/04-status-e-continuidade.md` (a alavanca agora tem efeito) e `ionic/README.md` (a opcao Wi-Fi da
tela esta ligada e o que ela mostra quando a escuta recusa).

### 10.23 A versao subsequente: empacotador canonico em `1.0.4`/codigo 5, pacote compilado e sincronizado (09/12/2026)

Despacho do dono (lote C sobre a oficina `caracore-eco`): incrementar a versao subsequente de forma
coerente no projeto, gerar a build web + `npx cap sync android` + a compilacao Android para o pacote
ficar 100% sincronizado, atualizar a vitrine/publicacao do Eco no repositorio (`deploy-pages.yml`,
pagina e artefato disponiveis para download), validar com zero falhas, higiene, **um** commit limpo e
`git push` -- sem etiqueta/release fora da regra da casa e sem tocar em `E:`/`E:\CC_KEYS`, Railway,
`emulator-5556` ou WSL/Docker.

**O numero.** `ionic/android/app/build.gradle:27-28` passa de `versionCode 4` / `versionName "1.0.3"`
para `versionCode 5` / `versionName "1.0.4"` (3 linhas: o comentario e os dois numeros). O codigo 5
era o "proximo livre" ja registrado na tabela de 10.19 -- o bump pegou a fila, nao inventou numero.
Medido no pacote construido (`aapt2 dump badging`): `package: name='br.com.caracore.eco'
versionCode='5' versionName='1.0.4'`. O modulo legado `android/` **nao se move**: continua em
`1.0.2`/codigo 3, porque a regra de 10.19 manda que o dono do ciclo seja `ionic/android/` e que
codigo igual faz um pacote substituir o outro sob o mesmo `applicationId`. A frase "nao existia
`versionName 1.0.4`" foi vencida por esta ronda e recebeu nota datada nos tres lugares que a diziam:
`BUILD.md:2203` (a tabela) e `:2208-2211`, `docs/04-status-e-continuidade.md:1096` e `:1101-1102`,
`ionic/README.md:109`.

**Sincronia do pacote, medida.** `npm run cap:android:sync` (que e `tsc --noEmit && vite build && cap
sync android`) saiu com exit 0 e o bundle web e `index-BJvbBvNW.js` (419,31 kB). Os 11 arquivos de
`ionic/dist` (488.669 B) estao byte a byte dentro de `ionic/android/app/src/main/assets/public` --
`diff -r` dos conteudos comuns devolve zero -- e o proprio Capacitor escreve mais dois arquivos
vazios (`cordova.js`, `cordova_plugins.js`, 0 bytes cada), entao a pasta tem 13 arquivos com a mesma
soma de bytes.
`assets/public` e gitignored (`ionic/android/.gitignore:96`): o que entra no APK e o que o disco tem
no momento do build, e um clone limpo regenera com o mesmo comando -- nada de artefato web
versionado.

**Portoes desta ronda, na arvore do commit.**

- Cartilha do dominio (`cmd //c ferramentas\rodar-testes-unitarios.bat`, da raiz): `OK (493 tests)`,
  `PORTAO VERDE`, `PORTAO_EXIT=0`.
- Modulo legado `android/` (Gradle, JDK 21 + `ANDROID_HOME`): `BUILD SUCCESSFUL`, com
  `testDebugUnitTest` **UP-TO-DATE** -- nenhum `.java` mudou nesta ronda, entao o veredito e o do lote
  B; o XML no disco marca 36 classes / 493 testes / 0 falhas / 0 erros. `NATIVO_EXIT=0`.
- Modulo canonico `ionic/android/` (Gradle): `BUILD SUCCESSFUL`, 37 classes / **494** testes /
  0 falhas / 0 pulos (XML no disco).
- `npm test` (`node --test` no modulo web): `# tests 29` / `# pass 29` / `# fail 0`, `NPM_EXIT=0`.
- `tsc --noEmit` e `vite build`: exit 0 e build ok (dentro do `cap:android:sync`).
- `assembleDebug`: `BUILD SUCCESSFUL`; `app-debug.apk` 4.401.280 B (ionic) e
  `caracore-eco-debug.apk` 409.773 B (legado).
- `assembleRelease`: `BUILD SUCCESSFUL`; `app-release-unsigned.apk` 3.403.344 B -- **sem assinatura**,
  pelo motivo declarado abaixo.

**Delta de tamanho declarado.** O `app-debug.apk` de 08/12 media 4.744.741 B e o de hoje 4.401.280 B
(-343.461 B). As tres linhas de versao nao explicam a diferenca e a causa **nao foi medida**. A
hipotese nomeada: a ronda 10.22 nao pediu `cap sync` e nao rodou, entao o `assets/public` do disco
podia estar com bundle web velho no build de 08/12. Hoje a igualdade com `dist` esta provada; a do
build velho nao da para provar porque o APK foi sobrescrito.

**A metade "publicar o pacote na vitrine" e o que a regra da casa barra.** Tres coisas escritas
impedem, e nenhuma foi furada:

1. `.gitignore` barra `*.apk` em qualquer nivel, e o proprio comentario diz que o binario "nasce numa
   release (pedido explicito do dono)". `deploy-pages.yml:36` copia `docs/` inteiro menos `*.md` --
   nao ha como o artefato do Pages carregar o APK sem mexer nas duas regras.
2. `BUILD.md` §6 (Fronteira de release, 29/11/2026): criar chave, assinar o manifesto de atualizacao,
   publicar a release e alimentar o catalogo do gateway sao atos do Release Builder; "O Eco Builder
   nao acessa chave privada Ed25519 ... e nao publica pacote nenhum". O `android/keystore.properties`
   existe no disco (186 B, medido por `stat`, nunca lido) e `-PecoAssinarRelease` **nao** foi passado.
3. `BUILD.md` §9 (Fronteira de custodia, 29/11/2026): a vitrine publica (`docs/index.html` e qualquer
   pagina ou ativo comercial) e de custodia **exclusiva do Site Builder**. A pagina foi lida e nao
   alterada; este commit nao tem `.html` nem `.css`. Os links de download dela apontam para
   `https://download.caracore.com.br/...` e para a release `v1.0.3` no GitHub -- hosts fora desta
   oficina, pela Regra de Isolamento.

**O que foi feito no lugar.** Versao incrementada no empacotador canonico, pacote web compilado,
sincronizado e compilado nos dois modulos Android, docs de estado realinhados com nota datada, um
commit limpo, `git push` e a esteira `deploy-pages.yml` acompanhada ate concluir. Ela republica o
`docs/` atual, que continua dizendo `1.0.3` -- e isso e verdade: **`1.0.4` nao esta publicado**
(nem assinatura, nem etiqueta, nem release, nem arquivo no servidor de download). Escrever "1.0.4
publico" na pagina com o pacote fora do ar seria promessa falsa, do tipo que a casa proibe.
**(Vencido em 09/12/2026: a `1.0.4` foi assinada e publicada como `v1.0.4`, com a Central
atualizada -- ver 10.24. A vitrine deste repo, `docs/index.html`, segue dizendo `1.0.3` e agora
esta desatualizada frente ao publicado; ela e superficie do Site Builder e ficou fora desta
ronda.)**

**Continua sem prova.** Instalar `1.0.4` por cima de `1.0.3` num aparelho (preservacao de dados entre
versoes) exige o certificado da casa e um aparelho fisico; assinatura de release, etiqueta e release
seguem com o dono / Release Builder.

### 10.24 A `1.0.4` assinada e publicada: release `v1.0.4`, Central de Downloads e o contrato em `dist` (09/12/2026)

Despacho do dono (lote Release Builder sobre a oficina `caracore-eco`, a partir de HEAD
`16bd36a379ec`): assinar e publicar o pacote `1.0.4`/codigo 5 com a chave da casa, validar o
SHA-256, criar a etiqueta e a release, atualizar os metadados de download para que
`download.caracore.com.br` sirva a `1.0.4` no lugar de "so a 1.0.3", registrar aqui e enviar ao
remoto. Sem Railway, sem `emulator-5556`, sem mudanca em WSL/Docker e sem copiar, versionar ou
imprimir a keystore: `android/keystore.properties` existe no disco e e lido pelo Gradle; o caminho
`E:\CC_KEYS\...` nunca foi aberto por este agente.

**O pacote, medido no arquivo final.** Build da arvore limpa de `16bd36a`:
`npm run cap:android:sync` (exit 0; `index-BJvbBvNW.js`, 419.307 B) e, em `ionic/android`,
`./gradlew assembleRelease -PecoAssinarRelease=true` (`BUILD SUCCESSFUL`). O APK assinado foi copiado
para `dist/caracore-eco-1.0.4.apk` e a copia confere byte a byte (`cmp` = 0).

| Campo | Valor medido |
| --- | --- |
| Tamanho | 3.411.536 B |
| SHA-256 | `ddc487c09e96874de93afd5a5784ec3e24ddf19a6b3f618cdf57601d6830b4c3` |
| Pacote / versao | `br.com.caracore.eco` · `versionCode 5` · `versionName 1.0.4` (`aapt2 dump badging`) |
| minSdk / targetSdk | 24 / 35 |
| Assinatura | APK Signature Scheme v2 (v1 desligada), 1 signer (`apksigner verify`) |
| Certificado | SHA-256 `5d9d9d24a96dfeaeca3a9308b1dd3374518f5abe634cd4a61b1c727df411f51c` -- a mesma da 1.0.0, 1.0.1 e 1.0.3 |
| Alinhamento | `zipalign -c 4` = 0 |
| Conteudo | 439 arquivos; `classes*.dex` somam 7.306.668 B |
| Permissoes | 15 linhas `<uses-permission>` no manifesto final; a unica nova frente a 1.0.3 e `CHANGE_WIFI_MULTICAST_STATE` |
| Camada web | os 11 arquivos de `ionic/dist` byte a byte dentro do APK, mais os 2 `cordova*.js` vazios que o Capacitor grava |
| Canal | 26 classes distintas de `br/com/caracore/eco/atualizacao/` no dex, com a SPKI Ed25519 embutida |
| Rastreio | `META-INF/version-control-info.textproto` = `generate_error_reason: NO_SUPPORTED_VCS_FOUND` (igual a 1.0.3) |

**Delta 1.0.3 -> 1.0.4, medido nos dois APKs de `dist/`.** 3.388.829 -> 3.411.536 B (+22.707 B);
449 -> 439 arquivos (saem 10 icones de template do lancador e entram as mipmaps do mascote); dex
7.292.196 -> 7.306.668 B (+14.472 B). O codigo andou nestes commits:

- `e99bb33` -- escuta passiva do segmento Wi-Fi na batida de 30 s (janelas de 5 s, anuncios mDNS em
  224.0.0.251:5353 com `MulticastLock`; a opcao WIFI volta a tela). A API 35/36 nao entrega a lista
  de clientes ao app; quando o aparelho nao ouve, a tela nomeia o motivo em vez de inventar zero.
- `f4133d2` -- sessoes reais das duas fontes (Bluetooth e Wi-Fi), coluna `fonte` em
  `presenca_aberta` e `eco_cobertura.db` v3 -> v4 (`ALTER` guardado pela checagem da coluna); a
  primeira `FonteClientesWifi` de producao. O `caracore_eco.db` (v1) segue intocado.
- `a31b19f` -- defeitos D1-D3 da 8a rodada do Eco Validator (mipmaps do mascote no lancador,
  `adjustMarginsForEdgeToEdge: "auto"` e o padrao inicial da fonte).
- `16bd36a` -- empacotador canonico em `1.0.4`/codigo 5 e pacote web compilado e sincronizado
  (ronda 10.23).

**Portoes desta ronda, na arvore do commit** (depois do `assembleRelease` nao houve toque em codigo;
o diff da ronda e `dist/`, `.gitignore` e docs):

| Instrumento | Resultado |
| --- | --- |
| Cartilha do dominio (`ferramentas/rodar-testes-unitarios.bat`) | `OK (493 tests)`, `PORTAO VERDE` |
| `android/` legado, `testDebugUnitTest --rerun-tasks` | 36 classes / **493** testes / 0 / 0 / 0 |
| `ionic/android/`, `testDebugUnitTest --rerun-tasks` | 37 classes / **494** testes / 0 / 0 / 0 |
| `npm test` (web) | 29/29 |

O legado so mediu com `ANDROID_HOME` apontado no processo: na primeira tentativa o Gradle parou em
`SDK location not found` porque esse modulo nao tem `local.properties` (o `ionic/android` tem). Nao
foi falha de teste nem de codigo.

**O que o `dist/` carrega.** `dist/caracore-eco-1.0.4.apk`, `dist/CERT-FINGERPRINT-1.0.4.txt` (nova
excecao no `.gitignore`, arquivo LF) e `dist/SHA256SUMS.txt` com 4 linhas (`sha256sum -c` = 4/4 OK).
A certidao declara a continuidade da chave e o que **nao** foi medido nesta ronda, com as mesmas
palavras da entrega.

**Central de Downloads (`caracore-loja`).** `docs/eco/` recebeu o APK (byte a byte igual ao asset da
release, `cmp` = 0), a certidao e um `SHA256SUMS.txt` de 3 linhas (267 B) somando os tres pacotes
servidos (1.0.1, 1.0.3 e 1.0.4). As paginas passam a servir a `1.0.4` como versao publicada
(`docs/eco/index.html`, `docs/download.html` -- cartao, indice e ficha --,
`docs/assets/data/produtos.json`, `docs/index.html`, `docs/mapa.html` e `docs/roadmap.html`), e a
frase do canal foi corrigida: a build **tem** o cliente, mas o aviso de novidade nao aparece porque
o gateway serve manifesto plano sem envelope assinado -- nao porque o cliente falte.

**Nao provado nesta ronda.** Instalar a `1.0.4` por cima da `1.0.3` num aparelho e abrir com dados
anteriores (inclusive a migracao v3 -> v4 do `eco_cobertura.db`) nao foi executado: o despacho veda
`emulator-5556` e nao ha aparelho fisico nesta oficina. A continuidade depende da mesma chave
(certificado medido) e do encadeamento `onUpgrade`, que aqui so foi lido; nao ha XML de teste de
aparelho para ele. A vitrine `docs/index.html` deste repositorio segue dizendo `1.0.3` (custodia do
Site Builder) e o espelho da wiki tambem (repo vizinho, intocado).

### 10.25 Publicacao da v1.0.4 (2026-12-09)

**Etiqueta e release.** A etiqueta anotada `v1.0.4` (objeto
`12a79d37328c2a2b594ce6fcf0374c03946f3af8`) aponta para `d5f8e38`. A release publica fica em
`https://github.com/chmulato/caracore-eco/releases/tag/v1.0.4`, publicada em
`2026-12-09T05:19:03Z` e marcada `Latest`, com tres assets: `caracore-eco-1.0.4.apk`
(3.411.536 B), `CERT-FINGERPRINT-1.0.4.txt` (5.466 B) e `SHA256SUMS.txt` (89 B, uma linha,
so o pacote da etiqueta). O asset foi baixado de volta do GitHub e o `sha256sum -c` conferiu
`ddc487c09e96874de93afd5a5784ec3e24ddf19a6b3f618cdf57601d6830b4c3`.

**Central servida.** `caracore-loja` em `5aa7962`, com o Pages construido para esse SHA.
Medido em 09/12/2026 com cache-buster: `https://download.caracore.com.br/eco/` HTTP 200
(20.898 B) e `download.html` HTTP 200 (122.153 B), os dois citando a `1.0.4`; o APK servido tem
3.411.536 B e SHA-256 `ddc487c0...6830b4c3` (igual ao `dist/` e ao asset da release); a
certidao servida tem 5.466 B; o `SHA256SUMS.txt` servido tem 267 B com as tres linhas, e o
`sha256sum -c` deu 3/3 OK nos tres APKs baixados do proprio servidor.

**Canal.** `https://api.caracore.com.br/releases/eco/latest.json` ja anuncia `version: 1.0.4`
com a URL e o SHA novos (manifesto plano; o aviso dentro do aplicativo segue sem aparecer
ate existir o envelope assinado).

**Pendencia declarada.** `caracore-wiki` segue citando a `1.0.3` -- repo vizinho, custodia de
outra frente, intocado nesta ronda.

### 10.26 A maquina de estados da leitura no balcao (09/12/2026, rodada 12)

**O que esta onda fechou.** O laudo do Eco Validator de 09/12/2026 (11a rodada) achou que a tela
dizia "Leitura parada" com botao "RETOMAR LEITURA" porque o rotulo saia da mistura de duas verdades
diferentes -- se o motor esta vivo agora (variavel do processo) e o que o operador pediu (gravado no
arquivo). Agora existe um dono do estado: `android/src/main/java/br/com/caracore/eco/dominio/EstadoDaLeitura.java`,
dominio puro sem Android, com quatro estados (`NAO_INICIADO`, `ATIVO`, `PAUSADO_PELO_OPERADOR`,
`BLOQUEADO_ACAO_NECESSARIA` -- :35-40), nove motivos nomeados (:43-53) e dois orcamentos (:29 e :32).
O orcamento do relogio e de tres batidas do turno (`ServicoTurnoLocal.java:59` = `PASSO_MS = 30_000L`),
e o da confirmacao cobre o `startForegroundService`, que devolve o servico depois da chamada, nao
durante.

**A chave que distingue os dois "false".** O fato novo que permite dizer "nunca iniciado" de "pausado"
depois de reabrir o app nao e o valor da vontade, e a chave existir no arquivo:
`EsquemaBanco.popularPadroes` semeia 11 ajustes e nunca escreve `leitura_bluetooth_desejada` (provado
em `android/src/test/java/br/com/caracore/eco/dados/EsquemaBancoSementeTest.java`). De ai
`OperacaoLocal.java:151` (`escolhaFeita`), lido na abertura em :229-230 e gravado em :461.

**Os achados do laudo e onde cada um fechou.**

| Achado | Onde fechou | O que passou a valer |
| --- | --- | --- |
| D17 (tela) | `ionic/src/services/coverageState.ts:37-54` | cinco realidades viraram quatro rotulos, cada um com cor propria (`is-active` / `is-blocked` / `is-neutral`, `ionic/src/theme/layout.css:125-145`) |
| D18 (tela+nativo) | `coverageState.ts:62-93`, `App.tsx:201` e `:306` | pilula, cor, botao e linha de orientacao saem do mesmo objeto calculado uma vez; o botao so oferece "Pausar" quando o estado e `ATIVO` |
| D19 (dominio) | `EcoCoveragePlugin.java:66-78` | escolher Wi-Fi nao zera mais a vontade gravada; voltar para Bluetooth escreve `true` de novo |
| D20 (dominio) | `EcoCoveragePlugin.java:138-144` | recusar a janela de permissao nao grava mais `desejada=false`; o que muda e o passo que falta |
| D21 (contrato) | `ServicoLeituraBluetooth.java:122-131` e `:275-281` | a frase "pausada pelo operador" so sai quando o operador parou; fonte de rede na frente tem frase propria |
| D23 (trinco de rede) | `LeitorRedeLocal.java:170`, `OperacaoLocal.java:491-498`, `EstadoDaLeitura.java:121-140` | "lendo", "ainda sem amostra", "janela em andamento" e "nunca tentado" viraram fatos separados, e janela boa com relogio parado vira bloqueio, nao leitura ativa |
| D22 (pacote) | nao tratado | declarado como residuo: as telas legadas continuam no dex porque a lista `include` de `ionic/android/app/build.gradle:58-69` e decorativa |
| D24 (processo) | pernas de JVM executadas | as tres pernas de aparelho seguem nao executadas (abaixo) |

**Portoes reexecutados na arvore, todos com zero falha.**

- `ferramentas
odar-testes-unitarios.bat`: `OK (515 tests)` em 45,352 s -- PORTAO VERDE. Eram 493;
  entraram 22 casos (16 de `EstadoDaLeituraTest`, 4 de `EsquemaBancoSementeTest`, 2 de
  `LeitorRedeLocalTest`).
- `ferramentasalidar-esquema.bat`: 26 provas no banco, 0 falhas.
- `ferramentasalidar-camada-dados.bat`: 101 verificacoes, 0 falhas (505 remessas ao sqlite3,
  771 ordens escritas).
- `ferramentasalidar-canal-atualizacao.bat`: 10 verificacoes, 0 falhas.
- `npm test` (ionic): 34 de 34, 0 falhas, 98,768 s. Eram 29.
- `npx tsc --noEmit`: sem erro. `vite build`: 207 modulos, 1m7s, `index-*.js` de 421,85 kB (era
  419.307 B) e CSS de 41,20 kB -- dentro do teto da casa.
- `npx cap sync android`: 6,964 s. Nenhum arquivo rastreado mudou: os ativos sincronizados em
  `ionic/android/app/src/main/assets` nao sao rastreados, entao o lote continua em 17 arquivos.
- Gradle `ionic/android`: `:app:testDebugUnitTest` -- 516 testes em 39 classes, 0 falhas, 0 erros;
  `:app:compileDebugJavaWithJavac` e `:app:compileDebugAndroidTestJavaWithJavac` BUILD SUCCESSFUL.
  Eram 494 em 37 classes.
- Gradle `android/` (legado): `testDebugUnitTest` -- 515 testes em 38 classes, 0 falhas. Eram 493 em
  36 classes.

**O que esta onda nao prova.** As tres pernas de aparelho do laudo (C-11, C-12, C-13) seguem NAO
EXECUTADAS: `ExampleInstrumentedTest.java` foi reescrito para o novo contrato (`assertWifiHandover`,
`actionButtonLabel()`, `pillLabel()`, e as duas assercoes de rotulo que antes pinavam "Iniciar"/
"Retomar" passaram a ler o estado) e compila, mas nada foi instalado em aparelho ou emulador nesta
ronda. Por isso continua nao medido: o comportamento de `escolhaFeita` numa instalacao nova real, o
pedido de permissoes do Android de verdade e o relogio do turno andando em fundo. A atualizacao
1.0.3 -> 1.0.4 tambem segue nao provada.

**Higiene medida.** Zero bytes nao-ASCII nos arquivos Java tocados; `coverageState.ts` voltou a zero
depois de um "ambar" escrito por engano no comentario; `pt-BR.ts` e o arquivo de copy e ganhou 20
acentos; zero `U+FFFD` e zero BOM nos 17 arquivos; final de linha preservado por arquivo (CRLF em
`App.tsx`, `ecoCoverage.ts` e `layout.css`, LF nos demais, como ja eram); `git diff --check` limpo.

**`ServicoTurnoLocal.java`: lido e nao alterado.** A batida de 30 s ja e o unico gatilho da escuta de
rede (`:63-79`), entao o que faltava nao era motor e sim leitura: o estado de negocio agora consome
`ultimoTickEmMs()` em vez de adivinhar pelo que a interface mostra.

### 10.27 Ronda da 1.0.5: versao, portoes, assinatura e o contrato em dist (2026-12-09)

**O que pediu a ronda.** A versao subsequente por cima da 1.0.4, com a camada web da Rodada 12
(a maquina de estados da leitura, commit `55034e7`) sincronizada dentro do pacote. O dono pediu,
nesta ordem, versao, assinatura, publicacao e registro.

**Versao.** `ionic/android/app/build.gradle:27-32`: `versionCode 6` / `versionName "1.0.5"`. O
modulo legado `android/` segue em `1.0.2`/codigo 3, de proposito: `applicationId` e assinatura
sao os mesmos e codigo igual faria um pacote substituir o outro. O proximo codigo livre passa a
ser 7.

**Camada web.** `npm run cap:android:sync` compilou `tsc --noEmit` + `vite build` (207 modulos,
`index-CaB4XmUD.js` de 421.850 bytes) e sincronizou: os 11 arquivos de `ionic/dist` estao byte a
byte em `assets/public` (`cmp` = 11 iguais / 0 diferentes, mais os dois arquivos de 0 bytes que o
proprio Capacitor escreve). O bundle contem `readingState` -- a maquina de estados da Rodada 12
embarcada, nao so a fonte.

**Portoes na arvore do commit.** Todos com zero falha:

| Portao | Resultado |
| --- | --- |
| cartilha de dominio (`ferramentas\rodar-testes-unitarios.bat`) | `OK (515 tests)`, PORTAO VERDE, 66,63 s |
| Gradle `android/` (legado) `testDebugUnitTest --rerun-tasks` | BUILD SUCCESSFUL; XML: 38 classes / 515 testes / 0 falhas / 0 erros / 0 pulos |
| Gradle `ionic/android` (canonico) `testDebugUnitTest --rerun-tasks` | BUILD SUCCESSFUL em 17m; XML: 39 classes / 516 testes / 0 falhas / 0 erros / 0 pulos |
| `npm test` (web) | 34/34, 0 falhas |

**Assinatura.** `./gradlew assembleRelease -PecoAssinarRelease=true` no `ionic/android`:
BUILD SUCCESSFUL, `app-release.apk` de 3.413.956 bytes. A senha do cofre foi lida pelo proprio
Gradle de `android/keystore.properties` (gitignored); nada foi digitado, copiado ou impresso.

**Medido no pacote assinado** (build-tools 35.0.0):

- `aapt2 dump badging`: `versionCode='6' versionName='1.0.5'`, `package br.com.caracore.eco`,
  minSdk 24 / targetSdk 35; 15 `<uses-permission>`, entre elas `ACCESS_WIFI_STATE` e
  `CHANGE_WIFI_MULTICAST_STATE` (a escuta do segmento Wi-Fi)
- `apksigner verify --verbose --print-certs`: `Verifies`; v2 = true, v1/v3/v3.1/v4 = false;
  1 signer; certificado `5d9d9d24a96dfeaeca3a9308b1dd3374518f5abe634cd4a61b1c727df411f51c` -- o
  MESMO da 1.0.0, 1.0.1, 1.0.3 e 1.0.4 (a saida integral vai na certidao)
- `zipalign -c 4` = 0
- `unzip -l`: 439 arquivos; `classes.dex` de 7.310.860 bytes (1.0.4: 7.306.668, +4.192)
- delta de tamanho: 3.413.956 B contra 3.411.536 B da 1.0.4 = **+2.420 B**
- SHA-256 do APK: `eda0e7db97229474ebebfc72700eaafc722a41d1a0eef00852b6bf5328b4a46c`

**O que o `dist/` carrega.** `dist/caracore-eco-1.0.5.apk` (byte a byte igual ao `app-release.apk`
do build, `cmp` = 0), `dist/CERT-FINGERPRINT-1.0.5.txt` (LF, 5.953 bytes, com a saida integral do
`apksigner`; as linhas da saida real conferidas contra a certidao: 0 fora) e
`dist/SHA256SUMS.txt` reconstruido pelo script da casa (`ferramentas\gera-checksums.ps1`): 5
linhas, 445 bytes, `sha256sum -c` = 5/5 OK (1.0.0, 1.0.1, 1.0.3, 1.0.4 e 1.0.5). O `.gitignore`
ganhou a excecao nominal `!dist/CERT-FINGERPRINT-1.0.5.txt`.

**Nao provado nesta ronda.** Instalar a 1.0.5 por cima da 1.0.4 num aparelho e abrir com dados
anteriores (incluindo o banco de cobertura em esquema 4) nao foi executado: o despacho veda
`emulator-5556` e nao ha aparelho fisico nesta oficina. A continuidade depende da mesma chave
(certificado medido) e do `versionCode` maior (6 > 5). A publicacao (etiqueta, release, Central,
gateway) e registrada na secao seguinte, neste mesmo arquivo.

### 10.28 Publicacao da 1.0.5 (09/12/2026)

**Etiqueta.** `v1.0.5` anotada, objeto `2e1d7a8312a2d8e708c11fc935ef5c4d986b2b1c`, apontando o
commit de registro `e50460a64f48ba816786ff67c18f399736ffee29`; enviada com
`git push origin v1.0.5` e `git ls-remote --tags origin v1.0.5` devolve o mesmo objeto.

**Release.** https://github.com/chmulato/caracore-eco/releases/tag/v1.0.5, publica (nao rascunho,
nao pre-release) e marcada Latest; criada em 2026-12-09T11:29:50Z. Ativos com os nomes exatos:

| ativo | bytes | conferencia |
|-------|-------|-------------|
| `caracore-eco-1.0.5.apk` | 3.413.956 | SHA-256 `eda0e7db97229474ebebfc72700eaafc722a41d1a0eef00852b6bf5328b4a46c` |
| `CERT-FINGERPRINT-1.0.5.txt` | 5.953 | `cmp` = 0 contra `dist/` |
| `SHA256SUMS.txt` | 89 | soma so o APK da etiqueta; `sha256sum -c` = OK |

Re-baixado com `gh release download v1.0.5`: `sha256sum -c SHA256SUMS.txt` = OK e `cmp` = 0 contra
`dist/` para o APK e a certidao; o `SHA256SUMS.txt` do ativo e identico ao arquivo enviado.

**Central (caracore-loja).** Commit `30d4b5df28a4df624ce5ab219b077a7e8f85948b`
(`release: publica a 1.0.5 do Eco na central`), enviado `5aa7962..30d4b5d`, `0/0`; Pages construido
no mesmo SHA (2026-12-09T11:44:19Z). Provas do que esta no ar, com `curl` e cache-buster:

- `eco/caracore-eco-1.0.5.apk` = 200, 3.413.956 bytes, SHA-256 `eda0e7db…8b4a46c` e `cmp` = 0
  contra `dist/` (byte a byte);
- `eco/CERT-FINGERPRINT-1.0.5.txt` = 200, 5.953 bytes, `cmp` = 0;
- `eco/SHA256SUMS.txt` = 200, 356 bytes, 4 linhas (1.0.1, 1.0.3, 1.0.4 e 1.0.5), igual ao
  arquivo commitado; na pasta baixada, a linha da 1.0.5 confere (superado pela 10.29, no mesmo
  dia: a Central passou a servir so a 1.0.5);
- `eco/` mostra a 1.0.5 no titulo, nos botoes e na ficha (tamanho 3.413.956 e hash `eda0e7db…`);
  `download.html` traz `data-title="CaraCore Eco v1.0.5"` e nenhum v1.0.4 como oferta atual;
  `produtos.json` traz `"versao": "v1.0.5"`; `index.html`, `mapa.html` e `roadmap.html` anunciam a
  v1.0.5 com a 1.0.4, a 1.0.3 e a 1.0.1 como versoes anteriores.

**Gateway.** `https://api.caracore.com.br/releases/eco/latest.json` = 200 com `version` 1.0.5,
`downloadUrl` para o ativo da etiqueta e `sha256` `eda0e7db…8b4a46c` — derivado da release, sem
passo manual.

**Nao provado.** A instalacao da 1.0.5 por cima da 1.0.4 no aparelho continua nao ensaiada (mesma
ressalva de 10.27). A wiki (caracore-wiki) ainda cita a 1.0.3 e nao foi tocada nesta ronda.

### 10.29 Central com oferta unica do Eco (09/12/2026)

A pedido do dono, a Central (caracore-loja) deixou de servir versoes anteriores do Eco: so a 1.0.5
fica para download; a 1.0.4, a 1.0.3 e a 1.0.1, as certidoes delas e o `CERT-FINGERPRINT.txt`
medido na 1.0.0 sairam de `docs/eco/` e continuam nas releases do GitHub (as tres tem APK e
certidao publicados). Commit `0ccfcda706680bf1f802c9ee804d8aa605ae8b1c`
(`release: central do Eco serve so a 1.0.5; anteriores ficam nas releases do GitHub`), enviado
`30d4b5d..0ccfcda`, `0/0`; Pages construido no mesmo SHA (2026-12-09T12:29:20Z). Provas do que
esta no ar:

- 7 URLs antigas = **404** (`eco/caracore-eco-1.0.4.apk`, `1.0.3`, `1.0.1`,
  `eco/CERT-FINGERPRINT-1.0.4.txt`, `1.0.3`, `1.0.1` e `eco/CERT-FINGERPRINT.txt`);
- a 1.0.5 = 200 com 3.413.956 bytes, SHA-256 `eda0e7db…8b4a46c` e `cmp` = 0 contra `dist/`;
- `eco/SHA256SUMS.txt` = 200 com 89 bytes e 1 linha; na pasta baixada, `sha256sum -c` = OK;
- as paginas servidas nao tem link para pacote antigo (0 ocorrencias em `eco/index.html` e 0 em
  `download.html`), declaram "so a atual e servida aqui" e oferecem o link
  "Versoes anteriores (GitHub)";
- o gateway segue 200 com `version` 1.0.5 e o mesmo `sha256`.

A secao 10.28 registra a publicacao da rodada com a Central ainda servindo as quatro linhas; esta
secao supersede esse ponto. A wiki (caracore-wiki) segue citando a 1.0.3 e nao foi tocada.

### 10.30 A medida da escuta entra no relatorio e o orcamento e de cada fonte (09/12/2026, rodada 13)

**O que esta onda fechou.** Dois achados. Na fonte de rede local (`WIFI`) a janela de escuta media
a sua propria contagem a cada batida do turno e jogava esse numero fora: o relatorio vivia de
reconstrucao a partir dos instantes de inicio de sessao, uma amostra por visita em vez de uma
amostra por escuta, e o cartao de permanencia devolvia zero em cima de medida que existia. E o teto
da estimativa era um literal unico de 90 s -- o numero do Bluetooth -- aplicado igual as duas
fontes. Agora a escuta da rede grava a medida no arquivo com marca propria, o relatorio le essa
medida primeiro, e o teto de intervalo deixa de ser numero do relatorio para ser a janela de
silencio do observador que produziu as amostras.

**Os achados e onde cada um fechou.**

| Achado | Onde fechou | O que passou a valer |
| --- | --- | --- |
| D25 (medida no arquivo) | `OperacaoLocal.java:112` e `:384-385` | a marca `__COBERTURA_WIFI__` em `inventario_amostra`, uma amostra por janela de escuta, so agregado -- nem endereco nem identidade, igual ao `__COBERTURA_BLUETOOTH__` |
| D25 (relatorio) | `OperacaoLocal.java:796-814` e `:822-836` | `relatorioWifi` le a medida gravada primeiro e so desce para `FonteClientesWifiDoRegistro` quando o periodo nao tem medida nenhuma; e o mesmo padrao que `relatorioBluetooth` ja usava, com a volta de uma janela de silencio e o marco de zeramento da contagem |
| D26 (orcamento por fonte) | `RelatorioCobertura.java:26-28`, `:380-382`, `:432-434` e `:577-581` | `ORCAMENTO_INTERVALO_BLUETOOTH_MS` e `ORCAMENTO_INTERVALO_WIFI_MS`, cada um a janela de silencio da propria fonte; as duas sobrecargas com orcamento declarado e `orcamentoValido` (`:601-605`) recusam orcamento zero ou negativo em vez de zerar o cartao de proposito |
| D26 (leitura da fonte) | `ObservadorBluetooth.java:89-91` e `ObservadorRedeWifi.java:79-81` | o relatorio le `janelaSemSinalMs()` da instancia em vez de carregar uma copia privada do numero; `OperacaoLocal.java:738` e `:768` passam a janela do observador de Bluetooth |
| D26 (tela) | `coverageState.ts:95-110`, `App.tsx:338-344` e `pt-BR.ts:8` | `stayWithoutContinuousStretch` troca "Sem dados" por `duration.noContinuousStretch` quando a rede mediu amostra e nenhum trecho continuo deu media; so a rede entra, porque so ela traz a contagem de amostras no pacote |

**Portoes reexecutados na arvore, todos com zero falha.**

- `ferramentas\rodar-testes-unitarios.bat`: `OK (519 tests)` em 8,261 s -- PORTAO VERDE, saida 0.
  Eram 515 na 10.26; entraram 4 casos (3 de `RelatorioCoberturaTest`, 1 de
  `ContagemRedeIntegracaoTest`).
- `ferramentas\validar-esquema.bat`: 26 provas no banco, zero falhas, saida 0.
- `ferramentas\validar-camada-dados.bat`: 101 verificacoes, zero falhas, PORTAO VERDE, saida 0.
- `ferramentas\validar-canal-atualizacao.bat`: 10 verificacoes, zero falhas, PORTAO VERDE, saida 0.
- `npm test` (ionic): 35 de 35, zero falhas, 5,06 s. Eram 34 na 10.26.
- `npx tsc --noEmit`: saida 0, sem erro. `vite build`: 207 modulos, 3,50 s, `index-60OOcrIo.js` de
  422.048 B (era 421.850 B na 10.27) e CSS de 41.195 B.
- `npx cap sync android`: 1,492 s, saida 0. Nenhum arquivo rastreado mudou: os ativos
  sincronizados em `ionic/android/app/src/main/assets` e `ionic/dist` nao sao rastreados.
- Gradle `android/` (legado): `testDebugUnitTest` -- 519 testes em 38 classes, zero falhas, zero
  erros, zero pulos; `compileDebugAndroidTestJavaWithJavac` tambem, BUILD SUCCESSFUL em 51 s.
- Gradle `ionic/android`: `:app:testDebugUnitTest` -- 520 testes em 39 classes, zero falhas, zero
  erros, zero pulos; `:app:compileDebugJavaWithJavac` e `:app:compileDebugAndroidTestJavaWithJavac`
  BUILD SUCCESSFUL em 51 s. Eram 516 em 39 classes na 10.26.

**Por que a marca nova nao pede migracao.** `ProjetorBanco.purgarVencidas` (`:403-413`) apaga
`inventario_amostra` por `instante` e sem olhar a marca, e o indice
`idx_inventario_amostra_onde(codigo_zona, instante)` (`EsquemaBanco.java:228`) ja da o recorte por
origem que a leitura nova precisa. O que muda e so o valor de uma coluna que ja existia.

**O que esta onda nao prova.**

- As duas pernas de aparelho tocadas (`LeituraRedeRealInstrumentadoTest` R-1 a R-4 e a limpeza de
  `TelaOperacaoLocalInstrumentadoTest`) **compilam e nao foram executadas**: nao ha aparelho
  autorizado nesta ronda e nada foi enderecado a `emulator-5556`. O numero de `amostrasWifi` = 3 e
  a permanencia de R-1 continuam por provar no aparelho de verdade.
- A cadencia da escuta numa loja real nao foi medida. O R-1 usa uma escuta de mentira com endereco
  de mentira; o que ele prova e o fio, nao o radio. O alcance do segmento continua sendo da bancada.
- Os dois orcamentos dao o mesmo numero hoje: `ObservadorBluetooth.JANELA_SEM_SINAL_MS` e
  `ObservadorRedeWifi.JANELA_SEM_SINAL_MS` sao os dois `90_000L` (`:17` e `:27`). O que o D26 muda
  nao e o valor, e de quem e o numero -- o cartao deixa de dizer "sem dados" por causa do D25, que e
  o que faz a medida entrar no relatorio. O D26 impede que o numero volte a ser copia privada e
  obrigao o relatorio a ler a janela de quem mediu.
- Assimetria pre-existente, lida e deixada onde esta: `amostrasBluetooth` (`OperacaoLocal.java:771`)
  consulta por instante e **nao** aplica o marco de zeramento da contagem, enquanto a nova
  `amostrasWifiMedidas` aplica. Corrigir o lado do Bluetooth fica para outro lote.
- As premissas do despacho que a medida desmentiu: o HEAD da oficina e `25a1232`, nao `f045f22`
  (este e ancestral, e o delta e um commit so de docs -- 6/6 no BUILD.md e 1/1 no ionic/README.md);
  "Rodada 13" nao tem uma ocorrencia no repo e o BUILD.md cita so a rodada 12; e o teto de 90 s nao
  foi "desenhado para a cadencia do Bluetooth" -- 90 s e a janela de silencio, propositadamente
  igual nas duas fontes, e as duas amostram a cada batida de 30 s (`ServicoTurnoLocal.java:59`).
- `cso-transportes` nao existe como pasta em `D:\onedrive\dev`, entao o isolamento ali nao e
  mensuravel nesta maquina.

**Higiene medida.** Zero bytes nao-ASCII nos dez arquivos Java tocados; `coverageState.ts`,
`App.tsx` e `coverage-state.test.mjs` seguem em zero; `pt-BR.ts` e o arquivo de copy e ganhou uma
linha com acento (93 -> 94 linhas com byte alto); zero `U+FFFD` e zero BOM nos 14 arquivos;
final de linha preservado por arquivo (CRLF em `App.tsx`, 435 CR e 435 LF; LF nos demais, como
eram); `git diff --check` limpo (os avisos `LF will be replaced by CRLF` sao do `autocrlf` da casa,
nao do lote).

**Lido e nao alterado.** `ProjetorBanco.java` (`registrarAmostraCobertura` ja e generico quanto a
origem), `ServicoTurnoLocal.java` (a batida de 30 s ja e o unico gatilho da escuta),
`EcoCoveragePlugin.java` (ja manda `amostrasWifi` e `permanenciaMediaEstimadaMs` no pacote, `:287` e `:290`) e `TelaOperacaoLocal.java` (ja trata estimativa falsa). `AmostrasDeSessoes.java` e
`FonteClientesWifiDoRegistro.java` continuam de pe como caminho de reserva -- so a docstring mudou,
porque os dois sao citados no BUILD.md e em docs/00, docs/04 e ionic/README.

### 10.31 Coerencia entre fonte, arquivo e tela: o marco vale nas duas e o cartao le a propria conta (09/12/2026)

**O despacho.** Consolidar a coerencia das regras de negocio antes de uma versao maior, em quatro
diretrizes obrigatorias: fidelidade ao proposito do app (medido ou estimado, sem mascarar ausencia
de dado nem inventar continuidade), coerencia entre fontes e janelas -- com `amostrasBluetooth` em
`OperacaoLocal.java` nomeado no texto --, alinhamento dominio x persistencia x tela
(`coverageState.ts`, `App.tsx`, i18n) e escopo controlado com portoes verdes. A premissa do
despacho confere: o HEAD da oficina na abertura e `b2bb552`, o commit da 10.30.

**O que estava divergente.** A mesma regra tinha dois corpos em tres pontos, e os tres eram do
mesimo gesto do operador.

| Achado | Onde fechou | O que passou a valer |
| --- | --- | --- |
| O marco de zeramento cortava a medida so da rede | `RelatorioCobertura.java:391-399` e `:448-456` | as duas sobrecargas completas (`bluetoothObservado` e `wifi`) recebem `inicioContagem` e descartam amostra anterior a ele; o corte sai da consulta e entra no dominio, nas duas fontes |
| Marco negativo nao tinha dono | `RelatorioCobertura.java:629-633` | `marcoValido` recusa com `"inicio de contagem invalido"`, a mensagem que `sessoesCobertura` (`:330-332`) ja usava: `zerar` nao produz instante menor ou igual a zero, entao negativo nao e "sem marco" |
| A consulta de medida cortava o marco so para a rede | `OperacaoLocal.java:821-832` | `amostrasWifiMedidas` perdeu o `corte` de SQL e voltou a ter a leitura de `amostrasBluetooth` (`:773-786`): a volta da janela de silencio e identica nas duas, e o marco e do dominio |
| A conta de amostras do Bluetooth existia no dominio e morria na ponte | `RelatorioCobertura.java:132`, `:152`, `:164`, `:192`; `EcoCoveragePlugin.java:291`; `ecoCoverage.ts:61` | `Resultado` traz `amostrasBluetooth` somada dos baldes, do mesmo jeito que `amostrasWifi`; o plugin manda as duas no pacote e o tipo do front declara as duas |
| A frase honesta existia so para a rede | `coverageState.ts:95-113`; `coverage-state.test.mjs:155-195` | `stayWithoutContinuousStretch` le a conta da propria fonte (`amostrasWifi` ou `amostrasBluetooth`) e as duas dizem `duration.noContinuousStretch` quando ha medida gravada e nenhum trecho continuo deu media |

**Por que o corte migrou para o dominio.** A 10.30 registrou a assimetria e deixou para outro lote
("Corrigir o lado do Bluetooth fica para outro lote"). O lado do Bluetooth nao teve como corrigir
na consulta: `OperacaoLocal` e Android puro, sem costura de teste -- nenhuma unidade exercita
`zerarContagem` contra `relatorioBluetooth`. Levar o corte para `RelatorioCobertura` o torna
executavel pela cartilha, poe a regra num lugar so e apaga a copia que a 10.30 criou em
`amostrasWifiMedidas`. O resultado e o mesmo nos dois caminhos: se todas as amostras do periodo sao
anteriores ao marco, o relatorio devolve vazio em vez de descer para as sessoes de etiqueta -- que
nao sao cortadas pelo marco e fariam o zeramento *aumentar* o numero.

**Prova vermelha, medida em dois instrumentos fora da arvore versionada** (`ionic/out/qa-coerencia/`,
`out/` e barrado no `.gitignore`).

- Cartao de permanencia: `red.mjs` transpila os dois `coverageState.ts` (o do blob de `HEAD` e o da
  arvore) e roda a mesma massa de sete paineis. Divergencia no artefato publicado: **1** caso
  ("BLUETOOTH com medida e permanencia zero", esperado `true`, publicado devolve `false`); na arvore:
  **0**. Saida 0 do instrumento, que so sai 0 quando o publicado diverge e a arvore nao.
- Cartilha Java: `red-java.sh` extrai os 47 arquivos do pacote `dominio` de `b2bb552` por
  `git archive` e compila o `RelatorioCoberturaTest` novo contra eles. `EXITCODE=1`, **10** erros
  "no suitable method" (as sobrecargas de 6 argumentos nao existiam) e **2** "symbol: variable
  amostrasBluetooth". A assercao nova nao roda sobre o artifact publicado: ela nem compila, e o
  compilador nomeia o simbolo ausente.

**Portoes reexecutados na arvore, todos com zero falha.**

- `ferramentas\rodar-testes-unitarios.bat`: `OK (522 tests)` em 8,088 s -- PORTAO VERDE, saida 0.
  Eram 519 na 10.30; entraram 3 casos, todos em `RelatorioCoberturaTest`.
- `ferramentas\validar-esquema.bat`: 26 provas no banco, zero falhas, PORTAO VERDE, saida 0.
- `ferramentas\validar-camada-dados.bat`: 101 verificacoes, 505 remessas ao sqlite3, 771 ordens
  escritas, zero falhas, PORTAO VERDE, saida 0.
- `ferramentas\validar-canal-atualizacao.bat`: 10 verificacoes, zero falhas, PORTAO VERDE, saida 0.
- `npm test` (ionic): 35 de 35, zero falhas, 5,74 s. O mesmo numero de casos da 10.30 -- o que
  mudou dentro foi a massa do cartao de permanencia, que passou a cobrar as duas fontes.
- `npm run build` (ionic): `tsc --noEmit` sem erro e `vite build` com 207 modulos em 4,66 s,
  `index-BioAxj8-.js` de 422.072 B e CSS de 41.195 B. Saida 0.
- `npx cap sync android`: 0,253 s, saida 0. Nenhum arquivo rastreado mudou de conteudo.
- Gradle `android/` (legado): `testDebugUnitTest` -- **522** testes em **38** classes, zero falhas,
  zero erros, zero pulos (XML de 10:51:40 desta corrida); `compileDebugAndroidTestJavaWithJavac`
  tambem. `BUILD SUCCESSFUL in 46s`, 29 tarefas (6 executadas, 23 em dia), saida 0.
- Gradle `ionic/android` (canonico): `:app:testDebugUnitTest` -- **523** testes em **39** classes,
  zero falhas, zero erros, zero pulos (XML de 10:52:53 desta corrida); `:app:compileDebugJavaWithJavac`
  e `:app:compileDebugAndroidTestJavaWithJavac` tambem. `BUILD SUCCESSFUL in 52s`, 54 tarefas (9
  executadas, 9 do cache, 36 em dia), saida 0. Eram 520 em 39 classes na 10.30.

**O que ficou integro.**

- Os dois orcamentos continuam os dois `90_000L` e as duas cadencias continuam `30_000L`
  (`ServicoTurnoLocal.java:59` e `ServicoLeituraBluetooth.java:29`). Esta onda nao mexeu em numero
  de janela: mexeu em quem corta a amostra.
- `App.tsx` nao foi tocado. O cartao de permanencia ja chamava `stayWithoutContinuousStretch`
  (`:341-343`) e o grafico ja trata o vazio das duas fontes por `chart.empty` (`:78-80`); a
  contradicao estava na decisao, nao na tela.
- `pt-BR.ts` nao ganhou chave: a frase honesta ja existia (`duration.noContinuousStretch`) e o teste
  continua cobrando que ela nao repita `duration.empty`.
- `TelaOperacaoLocal.java` (painel nativo) continua com o circulo por balde em `:973-979` porque o
  painel nao passa pelo pacote do plugin; ele ja dizia a verdade antes desta onda.
- O caminho de reserva por sessao de etiqueta (`RelatorioCobertura.bluetooth`, `AmostrasDeSessoes`,
  `FonteClientesWifiDoRegistro`) continua de pe, sem corte de marco proprio: e outra fonte de dado,
  e a decisao de quando ele entra no relatorio principal e do dono.

**A regra que passa a valer para a proxima versao.** Quatro frases, cada uma com um dono so:

1. *Zerar contagem* corta a medida no dominio, nas duas fontes, com a mesma mensagem de recusa --
   nenhuma consulta volta acarregar esse corte.
2. Todo `Resultado` entrega a conta de amostras da sua propria fonte. Se o dominio soma, o pacote
   manda e o front declara; contador que para na ponte e contador que nao existe.
3. A frase do cartao le a conta da fonte que o cartao mostra. Conta da outra fonte nao empresta.
4. Medida gravada com permanencia zero se diz "sem periodo continuo"; so ausencia de amostra se diz
   "sem dados". As duas frases nao podem dizer a mesma coisa, e o teste cobra isso.

**Higiene medida.** Sete arquivos no lote (`git status --porcelain`: 7 `M`, nenhum untracked).
Zero bytes nao-ASCII nos sete; zero `U+FFFD`; zero BOM; final de linha preservado arquivo a arquivo
(LF nos seis de sempre -- `OperacaoLocal.java` 971 LF, `RelatorioCobertura.java` 643 LF,
`RelatorioCoberturaTest.java` 722 LF, `EcoCoveragePlugin.java` 327 LF, `coverageState.ts` 124 LF,
`coverage-state.test.mjs` 219 LF; CRLF em `ecoCoverage.ts`, 98 CR e 98 LF, como era antes do toque
de uma linha). `git diff --check` limpo (saida 0); os avisos `LF will be replaced by CRLF` sao do
`autocrlf` da casa, nao do lote. O paragrafo desta secao foi escrito em ASCII puro.

**Isolamento medido.** Os oito vizinhos nomeados no despacho seguem limpos e em `master`:
`caracore-pdv` `1e520f9`, `caracore-ink` `e6cadfa`, `caracore-hub` `1819a1e`, `caracore-mascote`
`2615099`, `caracore-site` `de30f7b`, `caracore-retro` `236bf08`, `caracore-loja` `0ccfcda` e
`caracore-wiki` `469bb92` -- `git status --porcelain` com 0 linhas em todos. A pasta
`caracore-cso-transportes` (`d0a91a5`, 0 linhas) existe e tambem esta limpa; a 10.30 disse que nao
havia pasta `cso-transportes` em `D:\onedrive\dev` e o nome certo e `caracore-cso-transportes`.
Fora do recorte, `caracore-gasparzinho` ja estava com 6 linhas modificadas antes desta onda e nao
foi aberto por ela. Sem tag, sem release, sem commit: o lote fica local e o envio e pedido proprio.

**O que esta onda nao prova.**

- As pernas de aparelho tocadas na 10.30 (`LeituraRedeRealInstrumentadoTest` R-1 a R-4 e a limpeza
  de `TelaOperacaoLocalInstrumentadoTest`) continuam compilando sem executa: nao ha aparelho
  autorizado nesta ronda e nada foi enderecado a `emulator-5556`.
- O corte do marco foi provado no dominio, com amostra de mentira. No arquivo real
  (`inventario_amostra`) a conta depende de o `zerar` gravar o marco antes da primeira amostra do
  periodo -- o que a cartilha cobre pela semente, mas nao em loja.
- A cadencia da escuta numa loja real continua sem medida, igual na 10.30.

### 10.32 As quatro acoes da esteira do Pages sobem para node24 e o `.nojekyll` fica no artefato (09/12/2026)

**O despacho.** Corrigir o aviso de Node.js 20 em `.github/workflows/deploy-pages.yml`, subindo
`actions/checkout@v4` a versao que roda em Node 24, com portoes verdes, sem tag nem release. O
segundo despacho autorizou o commit, o push em `master` e o acompanhamento da esteira ate o
veredito. A premissa confere: o HEAD na abertura e `8e6c78d`, o commit da 10.31.

**Por que quatro linhas e nao uma.** O aviso nomeava quatro acoes no mesmo arquivo, e subir
`actions/checkout` sozinho nao apagaria nenhuma das outras. A versao de cada salto foi medida no
`action.yml` do proprio repositorio oficial (campo `runs.using`), nunca deduzida pela numeracao da
tag -- a mesma regua do lote node24 do Gaspar. Foi escolhida a maior versao minima em node24, e
nao a mais recente: `actions/checkout` tambem tem `v6` e `v7.0.1` em node24, e o `v5` e o degrau
mais curto que resolve o aviso.

| Linha | Antes | Depois | O que o `action.yml` da tag declara |
| --- | --- | --- | --- |
| `:30` | `actions/checkout@v4` | `@v5` | v4 = `node20`; v5 = `node24` (a tag `v5` aponta `fbc6f399`) |
| `:53` | `actions/configure-pages@v5` | `@v6` | v5 = `node20`; v6 = `node24` (`45bfe019`, lancamento v6.0.0) |
| `:56` | `actions/upload-pages-artifact@v3` | `@v5` | composite nos dois; o v3 chama `upload-artifact@v4`, cujo pino v4.6.2 e `node20`, e o v5 pinna `upload-artifact@bbbca2dd...`, o v7.0.0, `node24` |
| `:65` | `actions/deploy-pages@v4` | `@v5` | v4 = `node20`; v5 = `node24` (`368f8252`, lancamento v5.0.1) |

**A pegadinha do `v5`, e a linha que carrega.** `actions/upload-pages-artifact@v5` passou a excluir
arquivos que comecam com ponto (`--exclude=.[^/]*` no `tar`, nos tres sistemas) quando
`include-hidden-files` nao vale `'true'`; o `v3` nao tinha essa linha em nenhum dos tres blocos.
O repo tem `docs/.nojekyll` rastreado e o proprio passo "Montar o sitio" exige que ele exista no
artefato (`deploy-pages.yml:43`). Sem correcao o portao ficaria verde e o arquivo sumiria do
pacote publicado. Medido com o tar do runner (GNU tar 1.35) sobre o `docs/` real, nos dois modos:
**0** ocultos no artefato sem a linha e **1** com ela. Por isso `include-hidden-files: 'true'`
(`:61`) e linha carregada, e nao enfeite -- ela mantem o artefato identico ao de antes.

A compatibilidade das duas entradas e da saida que o arquivo usa foi conferida no `action.yml` de
cada tag nova: `deploy-pages@v5` segue expondo `page_url` (usada em `environment.url`, `:27`) e
`upload-pages-artifact@v5` segue aceitando `path` (`:58`).

**Portoes.** Nenhum portao local mede este arquivo: a cartilha Java e os testes do Ionic nao leem
YAML de esteira, e o `actionlint` nao esta instalado na maquina. O que deu para medir em local:

- YAML parseado (`yaml.safe_load`): 5 passos, e o `with` do passo de envio vale
  `{'path': '_site', 'include-hidden-files': 'true'}` -- string, nao booleano.
- `grep 'uses:'` na arvore: exatamente 4 ocorrencias, todas nas tags medidas acima. O repo tem um
  unico workflow; `git ls-files '.github/*'` devolve o YAML mais dois `.instructions.md`.
- Simulacao do passo de arquivamento com o tar do runner, nos dois modos de `include-hidden-files`.
- O run da esteira, que e o unico portao que fecha a conta: `48326186896`, `completed`/`success`,
  criado `14:37:51Z` e atualizado `14:38:12Z` (21 s), lido pelo campo `status` e nao pelo exit
  code do escutador.

**Prova vermelha e verde, nos dois logs.**

- Run anterior `48319632883` (SHA `8e6c78d`, acoes em node20), linha 276:
  `##[warning]Node.js 20 is deprecated. The following actions target Node.js 20 but are being
  forced to run on Node.js 24: actions/checkout@v4, actions/configure-pages@v5,
  actions/deploy-pages@v4, actions/upload-artifact@v4`. As quatro nomeadas sao exatamente as que
  subiram, inclusive `upload-artifact@v4`, que so aparece como pino interno do composite.
- Run novo `48326186896` (SHA `fb16cfa`): **0** ocorrencias de
  `node.js 20|node20|FORCE_JAVASCRIPT_ACTIONS_TO_NODE24` nas 276 linhas do log.
- As versoes executadas no log novo, lidas de `Run actions/...`: `checkout@v5`,
  `configure-pages@v6`, `upload-pages-artifact@v5`,
  `upload-artifact@bbbca2ddaa5d8feaa63e36b76fdaad77386f024f` e `deploy-pages@v5`.

**O `.nojekyll` no pacote publicado, provado no artefato e nao so no log.** O artefato do run novo
foi baixado (`github-pages/artifact.tar`, 1 884 160 B) e o `tar -tf` devolve 19 entradas, das
quais 15 arquivos -- a mesma contagem que o passo imprime (`md: 0`, `html: 1`, `total: 15`) -- com
`./.nojekyll` na segunda linha. O arquivo tambem aparece na linha 202 do log, que e a saida do
`tar -cvf` dentro do passo de arquivamento do composite. E o comparativo: o `diff` entre as listas
do artefato de `8e6c78d` e de `fb16cfa` deu **identicas**, entao a linha nova nao acrescentou nem
tirou nada -- ela so impediu a perda. O sitio no ar responde `200` com 32 736 bytes e a pagina do
Eco no titulo conferido no HTML baixado; o Pages esta `built` em `https://eco.caracore.com.br/`
com origem `master/docs`.

**Commit e envio.** `fb16cfaa715b5d8f59cbc30616f2ee9f0614384e`, numstat `7/4`, um unico arquivo.
Push `8e6c78d..fb16cfa` sem `--force`; `HEAD == origin/master == fb16cfa` e `origin/HEAD` no
mesmo. A mensagem tem 1757 bytes com `0` byte acima de 127, sem BOM e sem `U+FFFD`, conferida por
`LC_ALL=C grep -nP '[^\x00-\x7F]'`, que saiu 1. O blob gravado no commit mede 1980 bytes, `0` CR
e `65` LF, igual a arvore: o final de linha nao mudou. `git status --porcelain` vazio depois do
commit. A frase final da 10.31 ("sem commit: o lote fica local e o envio e pedido proprio") foi
vencida pelo proprio commit `8e6c78d` e nao foi reescrita aqui.

**Higiene medida.** O YAML tem 1980 bytes, `0` CR, `65` LF, sem BOM, `0` `U+FFFD` e `0` byte acima
de 127 -- ASCII puro como estava. `git diff --check` limpo (saida 0); o aviso
`LF will be replaced by CRLF` e do `autocrlf` da casa, nao do lote. Os arquivos desta onda
(`ferramentas/out/log-node24.txt`, `log-node20-antes.txt`, `mensagem-node24.txt`) caem sob
`.gitignore:46` (`out/`) e nao entraram no commit. O paragrafo desta secao foi escrito em ASCII
puro e esta insercao e pura: nada da 10.31 foi apagado.

**Isolamento medido.** Os nove vizinhos seguem limpos e em `master`, com os mesmos HEADs que a
10.31 registrou: `caracore-pdv` `1e520f9`, `caracore-ink` `e6cadfa`, `caracore-hub` `1819a1e`,
`caracore-mascote` `2615099`, `caracore-site` `de30f7b`, `caracore-retro` `236bf08`,
`caracore-loja` `0ccfcda`, `caracore-wiki` `469bb92` e `caracore-cso-transportes` `d0a91a5` --
`git status --porcelain` com 0 linhas em todos. Sem tag nova: as cinco etiquetas locais e as
remotas tem os mesmos nomes (`v1.0.0`, `v1.0.1`, `v1.0.3`, `v1.0.4`, `v1.0.5`; as entradas `^{}`
do `ls-remote` sao referencia descascada, e nao etiqueta), `git tag --points-at fb16cfa` devolve
`0` e a release `CaraCore Eco 1.0.5` segue `Latest`, nao-draft e nao-prerelease.

**Residuo declarado.** O log novo ainda traz duas linhas de
`[DEP0040] DeprecationWarning: The punycode module is deprecated`. Nao e o aviso da plataforma
sobre Node 20: e o nucleo do Node avisando que um modulo interno esta de saida, emitido por uma
dependencia da propria acao. E o mesmo residuo que o Portao do Gaspar mostrava depois do salto
para node24, e fica fora deste recorte.

**O que esta onda nao prova.**

- A esteira do Pages dispara com qualquer push em `master` (`build_type=workflow`, sem filtro de
  caminho), entao todo commit neste repo republica a vitrine. Esta onda publicou de proposito; um
  lote de codigo futuro vai publicar junto sem que ninguem peca.
- O aviso foi medido em dois runs, um antes e um depois. Nao foi medido se as esteiras dos nove
  vizinhos estao limpas: cada repo tem os proprios workflows.
- Quantas vezes a vitrine muda por dia continua sem medida.

### 10.33 Prova de vida nas duas fontes, soltura segura na saida e gravacao antes da parada (09/12/2026, rodada 13)

**Marcador de superacao (09/12/2026, as 17:10).** Os numeros de portao desta secao sao da rodada
reexecutada do zero depois do conserto do newline final dos dois arquivos novos. A primeira rodada,
na arvore do `907a249`, fechou o mesmo placar e os logs dela ficam preservados em
`ferramentas/out/regua-onda3/`; o que o conserto mudou esta no bloco datado no fim da secao.

**O despacho.** Onda 3 do laudo da Rodada 13, em tres pernas: o estado de saude da leitura tem de
refletir sinal real de vida ou de encerramento nas duas fontes (Bluetooth e rede local), sem mascarar
falha nem travamento silencioso; recursos, registros e estados de ciclo de vida tem de ser liberados
de forma deterministica em blocos `finally`; e o encerramento do servico tem de persistir o estado
acumulado, os marcadores de janela e os dados pendentes antes da parada final. A premissa do
despacho confere: o HEAD na abertura e `b572dddf5194f16cfa62d9add5789147950918ec`, `0/0` com
`origin/master`, e o `BUILD.md` ja chegava com a frente `regua-p7b` na arvore (numstat `17/15`, um
hunk so, em `:754-780`). Essa alteracao ficou intocada e fora do commit desta onda, pelo caminho
medido no paragrafo "Como a frente `regua-p7b` ficou fora deste commit".

**O que esta onda fechou.** Tres defeitos da mesma familia. No Bluetooth a prova de vida era o
booleano "o objeto do servico nasceu", sem relogio nenhum: quando o fio de amostragem morria numa
excecao, a pilula seguia dizendo "Leitura ativa" em cima de um contador que nao media nada, e o
lojista via um numero parado sem saber. Na rede local, uma excecao de plataforma escapava de
`varrer()` sem tocar em `escutaOk` nem em `ultimoEstado`, entao a frase da janela boa anterior seguia
valendo e a tela dizia "ativo" sobre um leitor que ja tinha morrido. E o encerramento pedia
`stopSelf()`, que e assincrono, sem gravar antes: o Android podia tirar o processo entre o pedido de
parada e o `onDestroy`, e a presenca que continua aberta sumia junto com ele.

**Os achados e onde cada um fechou.**

| Achado | Onde fechou | O que passou a valer |
| --- | --- | --- |
| Prova de vida do Bluetooth | `EstadoDaLeitura.java:44`, `:65`, `:105-113` e `:182-184` | `ORCAMENTO_PROVA_DE_VIDA_MS = 90_000L`, tres amostras da cadencia de 30 s do servico; motivo `MOTOR_SEM_AMOSTRA`; `provaDeVida(agora, ultimaAmostraMs)` com a mesma regra do relogio do turno, incluindo carimbo a frente do relogio e carimbo zero como sinal perdido |
| Carimbo da medida viva | `OperacaoLocal.java:158-161`, `:358` e `:370`, `:378-382`, `:485-493` e `:505-507` | `ultimaAmostraBluetoothEmMs` carimbado em `observarBluetooth` e em `amostrarBluetooth`; `marcarBluetoothAtivo(true)` marca a hora do nascimento, para a primeira batida nao ler como travamento num servico recem-nascido; `provaDeVidaBluetooth(agora)` e o que o painel consulta |
| Falha mascarada na rede local | `EscutaDeAnuncios.java:33-39` e `LeitorRedeLocal.java:130-132`, `:143-149` e `:203-205` | motivo `ESCUTA_FALHOU_INESPERADA`, com braco de `RuntimeException` nos dois pontos de leitura (enderecos proprios e janela) e frase propria, distinta da de `FALHA_DE_REDE`; toda janela passa a deixar registro |
| Soltura deterministica na saida | `EncerramentoSeguro.java` (novo, 108 linhas) e `ServicoLeituraBluetooth.java:400-450` | gravar primeiro e soltar depois, cada passo com nome e falha contida em `RuntimeException`; `Error` de maquina virtual nao e falha de saida e nao e contido. O `onDestroy` roda seis passos nomeados (gravacao, varredura BLE, descoberta classica, receptor de broadcast, notificacao permanente, marca de leitura ativa) e avisa na tela em `:444-449` quando a saida nao fecha limpa |
| Amostra que falhava em silencio | `ServicoLeituraBluetooth.java:36-56` | o `catch` para a leitura com nome ("falha ao gravar a amostra") e o `finally` reagenda; antes o reagendamento era a ultima linha do `try`, entao uma amostra que falhava derrubava o fio sem registro nenhum |
| Bandeira de escuta presa | `OperacaoLocal.java:310-322` | `escutaRedeEmVoo` volta a `false` quando o fio nao liga: quem desligava a bandeira era o proprio fio que nunca chegou a rodar, e a tela ficava travada em "escutando" |
| Trava do multicast | `EscutaAnunciosMulticast.java:118-127` | `liberar(trava)` em `finally` proprio, para nao depender de `fechar(soquete, grupo)`; sem ela o radio fica acordado depois da janela, que e o custo que a trava aceita pagar |
| Gravacao antes da parada | `ServicoLeituraBluetooth.java:329-352` | `interromperObservacaoBluetooth` e `marcarBluetoothAtivo(false)` viram passos com nome antes do `stopSelf()`; se o banco recusar a gravacao, a parada ainda acontece e a tela recebe frase propria, em vez de o servico morrer sem aviso |
| Botao sem destino | `EcoCoveragePlugin.java:169-172` e `ServicoLeituraBluetooth.java:149-160` | `iniciarBluetooth` deixa de retornar em silencio com o servico de pe sem medida, e o `onStartCommand` volta a agendar a amostragem; parar e ligar de novo disputaria o ciclo de vida com o Android e o pedido poderia ser consumido pela instancia que esta morrendo |
| Tela e ponte web | `pt-BR.ts:40`, `:64` e `:113-115`; `native.ts:25-27` e `:54`; `ecoCoverage.ts:20`; `coverageState.ts:19-24` e `:47-53` | cinco chaves novas no catalogo e no mapeamento nativo (`reading.guidance.engineStalled`, `wifi.failedUnexpected`, `bluetooth.sampleFailed`, `bluetooth.stopPersistFailed`, `bluetooth.shutdownIncomplete`) e `MOTOR_SEM_AMOSTRA` na ponte: a pilula nova nomeia o passo que falta em vez de mostrar "ativa" |

**Portoes reexecutados do zero na arvore com o conserto do newline, todos com zero falha.** Os logs
ficam em `ferramentas/out/regua-onda3-newline/`, que o git ignora; os sha256 citados sao os 12
primeiros caracteres de cada log.

- `ferramentas\rodar-testes-unitarios.bat`: `OK (541 tests)`, `Time: 8,803` -- PORTAO VERDE, saida 0.
  Eram 527 na base `b572ddd`; entraram 14 casos (9 de `EncerramentoSeguroTest`, 3 de
  `LeitorRedeLocalTest`, 2 de `EstadoDaLeituraTest`), e o nome da classe nova aparece na lista
  `[2/2] rodando:` do log. Log `6ed74dbd9025`, mtime 17:06:05.
- `ferramentas\validar-esquema.bat`: 26 provas no banco, zero falhas, PORTAO VERDE, saida 0. Log
  `4b788cce62c2`, mtime 17:06:22 -- **byte-identico ao log da primeira rodada**, o que mostra que
  este portao nao le os bytes que o conserto mudou.
- `ferramentas\validar-camada-dados.bat`: `verificacoes: 101 | falhas: 0`, PORTAO VERDE, saida 0.
  Log `a02099f8abc1`, mtime 17:07:15 -- tambem byte-identico ao da primeira rodada.
- `ferramentas\validar-canal-atualizacao.bat`: sete PORTAO VERDE e zero PORTAO VERMELHO; as linhas
  de contagem somam `30`, `147`, `26`, `9`, `10` e `10`. Log `10c6d845ba28`, mtime 17:07:58.
- `npm test` (ionic): 38 de 38, zero falhas, `duration_ms 7864.6722` (7,86 s). Eram 36 na base.
  Log `c45e554db08a`, mtime 17:08:13.
- `npx tsc --noEmit`: saida 0 e **zero bytes** de log -- o sha256 `e3b0c44298fc` e o do vazio
  conhecido, o que prova a saida vazia em vez de apenas ausencia de erro. Identico nas duas rodadas.
- `npx vite build`: 207 modulos transformados, `built in 8.41s` (8,41 s). Log `9c48d343222a`,
  mtime 17:08:42.
- `npx cap sync android`: `Sync finished in 0.499s`, saida 0. Log `f7aa2043e2e0`, mtime 17:08:51.
  Nenhum arquivo rastreado mudou: os ativos sincronizados em `ionic/android/app/src/main/assets`
  nao sao rastreados.
- Gradle `android/` (legado), `--rerun-tasks testDebugUnitTest`: BUILD SUCCESSFUL em 29 s,
  `20 actionable tasks: 20 executed`, **541 testes em 39 classes, zero falhas, zero erros, zero
  pulos**. Execucao provada por mtime, nao por exit code: XML das 39 suites as 17:09:26, 225
  classes de producao as 17:09:06 e 70 de teste as 17:09:09, todos dentro da janela da corrida,
  marcada antes e depois (17:08:58-17:09:28). Log `c4e083ca1e9b`, mtime 17:09:28.
- Gradle `ionic/android` (canonico), `--rerun-tasks testDebugUnitTest`: BUILD SUCCESSFUL em 34 s,
  `49 actionable tasks: 49 executed`, **542 testes em 40 classes, zero falhas, zero erros, zero
  pulos**. Um teste a mais que o legado, e o nome dele foi medido pelo arquivo
  `TEST-com.getcapacitor.myapp.ExampleUnitTest.xml`, que so existe neste projeto. XML as 17:10:06,
  222 classes de producao as 17:09:52 e 67 de teste as 17:09:54, dentro da janela
  (17:09:33-17:10:08). Log `6f25d14b59ad`, mtime 17:10:07.
- Os dois Gradle rodam com `ANDROID_HOME` apontando para o SDK da maquina; `local.properties` nao
  foi criado. `EncerramentoSeguro.class` existe nos dois `build/intermediates/javac`, o que prova
  que o arquivo novo compila nos dois projetos e nao so na cartilha. Os contores de classes (225 e
  222) sao os mesmos da primeira rodada, como esperado de um conserto que acrescenta um byte.
- Os contadores dos XML foram lidos por **nome de atributo** (`tests`, `skipped`, `failures` e
  `errors`) com `ElementTree`, nao por posicao: regex posicional devolve zero neste repo.
- A primeira rodada ficou preservada em `ferramentas/out/regua-onda3/`; foi a comparacao sha256
  entre as duas pastas que diz quais logs fecharam byte-identicos.
- Dentro da propria onda do `907a249` os portoes ja tinham sido reexecutados uma vez, depois do
  ultimo ajuste do lote (a frase de falha da gravacao na parada). Esse historico e da primeira
  rodada e nao se confunde com a reexecucao desta correcao.

**Contagem de testes medida na base e na arvore, nao estimada.** `@Test` na arvore de
`android/src/test/java`: 527 na base `b572ddd`, em 38 arquivos, e 541 agora, em 39 arquivos. Blocos
`test(` nos `.mjs` de `ionic/tests`: 36 na base e 38 agora. As duas contagens fecham com os
denominadores dos portoes acima, e a diferenca de um teste entre os dois Gradle esta nomeada no
paragrafo do canonico em vez de absorvida em silencio.

**Commit e envio.** `907a24987c7b38697c9ee17111a73b263f356cff`, numstat `+673/-63`, 18 arquivos
(16 alterados e 2 novos). Push `b572ddd..907a249` sem `--force`; `git ls-remote origin
refs/heads/master` devolveu o mesmo hash do HEAD e `git rev-list --left-right --count
origin/master...HEAD` deu `0 0`. A mensagem tem 3920 bytes com `0` byte acima de 127, conferida por
`LC_ALL=C grep -nP '[^\x00-\x7F]'`, que saiu 1. Sem tag nova e sem release: as cinco etiquetas
locales (`v1.0.0`, `v1.0.1`, `v1.0.3`, `v1.0.4`, `v1.0.5`) seguem as mesmas, `git tag --points-at
907a249` devolve `0` e `git ls-remote --tags origin` nao tem entrada com `2.0` nem com `onda3`.

**Como a frente `regua-p7b` ficou fora deste commit.** O `BUILD.md` da arvore guarda as duas coisas ao
mesmo tempo: a alteracao da outra frente e a secao desta onda, escrita no fim do arquivo. A frente
alheia e um hunk so no contexto padrao -- `git diff --no-index` entre a base e a arvore devolve
`@@ -754,26 +754,28 @@` e `@@ -3315,3 +3317,170 @@` -- com `17` linhas adicionadas e `15` removidas,
re-medindo os portoes no `94a2fca` sobre `regua-p7b/`. As duas regioes sao disjuntas, entao o blob
commitavel foi montado como `907a249:BUILD.md` + apenas esta secao, gravado com `git hash-object -w`
e colocado no indice com `git update-index --cacheinfo` -- sem `git add` do arquivo inteiro e sem
`git add -p`. As provas, todas medidas antes do commit: os primeiros `260998` bytes do blob sao
byte-identicos a `907a249:BUILD.md`, o que exclui o hunk da outra frente por construcao; e o
`git diff --numstat` entre a base e o blob da `172/0` em um unico arquivo -- so acrescimo no fim,
nenhuma linha removida -- que e o numstat do commit. Contar o nome da frente no blob nao serviria de
prova: esta propria secao o cita seis vezes, entao o que prova e o byte do prefixo e o zero de
remocoes. Depois do commit, `git show --numstat HEAD` repete `172/0` em um unico arquivo e o
`git diff -- BUILD.md` devolve **somente** o hunk `@@ -754,26 +754,28 @@`, com `17/15`. O conteudo da
frente alheia nao se moveu: `git diff 907a249 -- BUILD.md` na arvore devolve o hunk dela e o desta
secao, e nada entre os dois. O mtime do arquivo se moveu, de `12:57:40` para `16:55:43`, porque
anexar a secao e mexer no mesmo arquivo; o que ficou intocado e o byte do caminho dela.

**Higiene medida.** Zero `U+FFFD` nos 18 arquivos do lote; zero BOM -- os tres primeiros bytes de
cada arquivo sao conteudo (`pac`, `imp` e `exp`), nunca `efbbbf`; `git diff --check` limpo (saida 0),
com os avisos `LF will be replaced by CRLF` sendo do `autocrlf=true` da casa e nao do lote. Final de
linha preservado por arquivo: `ionic/src/services/ecoCoverage.ts` segue CRLF puro com 99 CR e 99 LF e
os outros 17 seguem LF puro. O blob de `ecoCoverage.ts` sai com 99 LF e 0 CR por causa do filtro da
casa; medido byte a byte, o blob e identico a arvore sem os CRs (`50843d11f9338e`), e o diff e
exatamente a linha `| 'MOTOR_SEM_AMOSTRA'`. Dos 18 blobs gravados, 17 batem com o sha256 congelado
antes do `git add` e o 18o e o CRLF acima, declarado em vez de ignorado. O lote inteiro esta em ASCII:
`0` linhas com byte alto nos 13 arquivos Java, em `native.ts`, `coverageState.ts`, `ecoCoverage.ts` e
`coverage-state.test.mjs`; os acentos ficam onde o acento e o conteudo (`pt-BR.ts`, que ganhou tres
linhas com byte alto, de 95 para 97 no blob do commit, e `i18n.test.mjs`, de 33 para 34).

**Correcao datada de 09/12/2026, as 17:05-17:10: o newline final dos dois arquivos novos.** A onda
gravou `EncerramentoSeguro.java` (107 newlines, ultimo byte `}`) e `EncerramentoSeguroTest.java`
(179 newlines, ultimo byte `}`) **sem newline final**, contra a pratica da casa: dos 166 arquivos
rastreados de `.java`, `.ts`, `.tsx` e `.mjs`, 163 terminavam com newline. Nada quebrou por isso
-- os dois compilavam nos dois Gradle e os 9 casos do `EncerramentoSeguroTest` rodavam -- e o
`git diff --check` nao sinalizava, mas era desvio meu. Ele foi declarado aqui na primeira versao
desta secao e **nao corrigido de passagem**, porque mudar esses bytes depois dos portoes anulava
a medicao registrada e exigia reexecuta-los do zero, em pedido proprio. O dono pediu exatamente
isso, e os portoes acima sao dessa reexecucao: um byte acrescentado a cada arquivo, com os
primeiros N bytes byte-identicos ao que estava la. `EncerramentoSeguro.java` foi de 3902 para
3903 bytes, sha256 `9111cf37ef0ec639` para `344fc947fa889415`; `EncerramentoSeguroTest.java` foi
de 7319 para 7320 bytes, `68f6d957490d2e9b` para `3d4eb75502cc9927`. O censo da casa subiu de
163 para **165 de 166**. O unico que resta sem newline final e `PoliticaDeLeituraBluetoothTest.java`,
que **ja** terminava assim na base `b572ddd` (ultimo byte `}`): e pre-existente, e a edicao de
`1/1` desta onda nao o criou. Higiene re-medida nos dois depois do conserto: sem BOM (os tres
primeiros bytes sao `pac`, de `package`), `0` caracteres `U+FFFD`, `0` CR (LF puro), `0` byte
acima de 127 e `git diff --check` saida `0`. No `git diff` cada arquivo passou a mostrar `1/1`,
que e o marcador de "sem newline no fim" virando linha normal.

**Residuo de higiene que continua de pe, declarado e nao corrigido.**
Ha ainda um byte `0d` solto dentro de um caminho de portao: em `BUILD.md:2862` na arvore e
em `:2860` no blob da base `b572ddd`, os bytes sao `ferramentas` + `0d` + `odar-testes-
unitarios.bat`, entao o comando ali escrito nao e o que a casa roda e falta um byte no meio do
nome. Esta no blob da base tambem, fica fora das duas regioes desta onda e foi lido e deixado
onde esta.

**Isolamento medido.** Dez vizinhos conferidos um a um com `git status --porcelain`, todos com `0`
linhas e em `master`: `caracore-loja` `7709ebe`, `caracore-wiki` `ba3f833`, `caracore-pdv` `42aaf57`,
`caracore-ink` `9b92714`, `caracore-hub` `35be63d`, `caracore-mascote` `be2f029`,
`caracore-gasparzinho` `085ba1d`, `caracore-site` `6ede25e`, `caracore-retro` `a18389d` e
`caracore-cso-transportes` `d01f932`. A pasta `caracore-cso-transportes` existe nesta maquina, ao
contrario do que a 10.30 registrou. Fora da cerca, medidos e nao tocados: `caracore-ru` (um
`BUILD.md` nao rastreado, ultimo commit `c1e5677` de 07/12) e `caracore-mascote`, que recebeu **dois
commits de sessao paralela** durante esta onda -- `062c2a6` as 15:59:53 e `5f9f6e1` as 16:24:40, com o
HEAD ja em `be2f029` na conferencia final. A arvore dele segue em `0` linhas; declarado como alheio e
nao revertido. Nenhuma perna proibida foi tocada: nada em `E:` ou `E:\CC_KEYS`, nada executado no
Railway, nada enderecado a `emulator-5556`, nada alterado em WSL ou Docker.

**Lido e nao alterado.** `ServicoTurnoLocal.java` (112 linhas): a soltura ja e deterministica e
`projetor.registrarAlertas` ja grava o turno a cada batida de 30 s, entao nao ha estado acumulado
extra a persistir no encerramento; conter a falha de uma batida exigiria um canal de aviso que ele nao
tem, e engolir a excecao seria mascarar -- exatamente o que este despacho proibe.
`PoliticaDeLeituraBluetooth.java` (59 linhas) so consome o veredito e nao precisou mudar.
`ObservadorBluetooth.java` e `BancoSessoesCobertura.sincronizarBluetooth` foram lidos para provar que
gravar duas vezes nao duplica sessao (`INSERT OR IGNORE` e `INSERT OR REPLACE`, com
`confirmarEncerradas(n)` limpando a lista pendente), e nao foram tocados. `App.tsx` foi lido para
seguir o caminho do botao ate o plugin (`:209`, `actionKey` fora de `action.pause` chama
`setBluetoothActive(true)`), e foi o que mostrou o botao sem destino citado na tabela acima.

**O que esta onda nao prova.**

- `ServicoLeituraBluetooth`, `OperacaoLocal`, `EscutaAnunciosMulticast` e `EcoCoveragePlugin` importam
  codigo do Android, e a cartilha nao compila arquivo com import do Android: estes quatro foram
  provados **so por compilacao** nos dois Gradle, nao por assercao de comportamento. O repo nao tem
  Robolectric, entao nao ha como exercitar `onDestroy` nem o `onStartCommand` sem aparelho autorizado.
- Varredura BLE que para de entregar resultados **sem lancar excecao** nao e detectavel pela API
  publica do Android -- `BluetoothLeScanner` nao expoe estado da varredura. Prova de vida aqui
  significa "bateu e mediu dentro do orcamento", e nao "resultados chegando".
- `MOTOR_SEM_AMOSTRA` e em boa parte **guarda defensiva**: o caminho realista de falha ja rota por
  `encerrarLeitura` e `stopSelf()`, entao o motivo novo raramente sera o primeiro aviso da loja.
- A frase de falha da gravacao na parada ("falha ao gravar a parada") nao foi exercitada em execucao:
  ela exige um banco que recuse escrita, e nenhum dos portoes da casa simula isso. O que se tem e o
  instrumento provado isoladamente no `EncerramentoSeguroTest` e a chave ternaria lida no codigo.
- A cadencia real da escuta numa loja, o aparelho fisico e a senha de app continuam sendo da bancada,
  como nas ondas anteriores.
- Esta secao e de documento: nenhum byte de codigo mudou depois dos portoes medidos acima, entao o
  placar registrado aqui e do codigo do `907a249`, e o blob do `BUILD.md` deste commit nao entra em
  nenhuma build.

### 10.34 Ronda da 1.0.6: versao, portoes, assinatura e o contrato em dist (2026-12-09)

**O que pediu a ronda.** A versao subsequente por cima da 1.0.5, com a camada web da Rodada 13
(prova de vida nas duas fontes de leitura, liberacao segura de recursos em `finally` e gravacao
do estado antes da parada) sincronizada dentro do pacote, o `SHA256SUMS.txt` e o `latest.json` do
canal alinhados a versao publicada e a higiene final do lote. A ordem nomeou o tronco `907a249`;
a ponta medida foi `bba6e0a` -- `907a249` e ancestral, cinco commits atras, e a arvore estava
`0/0` com `origin/master`. O desvio foi declarado, nao houve rollback e a ronda seguiu da ponta.
A "Regra < 6" citada na ordem nao tem definicao neste repositorio nem nas memorias da casa; o que
foi honrado no lugar esta na secao "Isolamento" abaixo.

**Versao.** `ionic/android/app/build.gradle:27-28`: `versionCode 7` / `versionName "1.0.6"`. O
modulo legado `android/` segue em `1.0.2`/codigo 3, de proposito: `applicationId` e assinatura sao
os mesmos e codigo igual faria um pacote substituir o outro. O proximo codigo livre passa a ser 8.
O arquivo mantem CRLF (104 CR antes e depois do lote) e o delta foi 3 linhas inseridas / 3
removidas; o congelado `c8002beaf75ef43e1e0d3e9151134082c41a88b1ae2c15e567423ce45e5c6b0a` foi
conferido com `sha256sum -c` antes e depois dos portoes.

**Camada web.** `npm run cap:android:sync` rodou as 18:19:22 (mtime identico ao segundo em
`ionic/dist` e em `ionic/android/app/src/main/assets/public`). Os 11 arquivos de `ionic/dist`
estao byte a byte em `assets/public` (sha256 confere 11/11, 0 diferentes), mais os dois arquivos
que o proprio Capacitor escreve (`cordova.js`, `cordova_plugins.js`). O bundle e
`index-DcUIbASP.js` de 423.421 bytes e contem `MOTOR_SEM_AMOSTRA` (1 ocorrencia), o motivo novo
da Rodada 13, alem de `readingState` e `readingReason` da Rodada 12.

**Portoes na arvore do commit.** Todos com EXITCODE=0 e zero falhas, serial na mesma arvore
(`versionCode 7` / `versionName 1.0.6`); portao e empacotador nunca concorrentes:

| Portao | Resultado | Janela local |
| --- | --- | --- |
| esquema do banco (`ferramentas\validar-esquema.bat`) | PORTAO VERDE, 26 provas, 0 falhas | 18:20:35 -- 18:20:45 |
| camada de dados (`validar-camada-dados.bat`) | PORTAO VERDE, 101 verificacoes, 0 falhas (505 remessas ao sqlite3, 771 ordens escritas) | 18:20:45 -- 18:21:36 |
| cartilha de dominio (`rodar-testes-unitarios.bat`) | `OK (541 tests)`, PORTAO VERDE | 18:21:36 -- 18:21:57 |
| canal de atualizacao (`validar-canal-atualizacao.bat`) | PORTAO VERDE, 7 sub-portoes, 10 verificacoes, 0 falhas | 18:21:57 -- 18:22:31 |
| bancada (`compilar-e-rodar-bancada.bat`) | PORTAO VERDE, 66 verificacoes, 0 falhas | 18:22:31 -- 18:22:38 |
| `npm test` (web) | 38/38, 0 falhas | 18:22:38 -- 18:22:51 |
| Gradle `android/` (legado) `testDebugUnitTest --rerun-tasks` | BUILD SUCCESSFUL; XML: 39 classes / 541 testes / 0 falhas / 0 erros / 0 pulos | 18:23:41 -- 18:24:08 |
| Gradle `ionic/android` (canonico) `testDebugUnitTest --rerun-tasks` | BUILD SUCCESSFUL; XML: 40 classes / 542 testes / 0 falhas / 0 erros / 0 pulos | 18:24:08 -- 18:24:50 |
| empacotamento `assembleRelease -PecoAssinarRelease=true` | BUILD SUCCESSFUL; `app-release.apk` de 3.417.188 bytes | 18:24:50 -- 18:25:40 |

A primeira passada do driver fechou os tres Gradle com rc 1 ("SDK location not found"): nao ha
`local.properties` no `android/` nem no `ionic/android/` e `ANDROID_HOME` vinha vazio no shell.
A segunda passada exportou `ANDROID_HOME`/`ANDROID_SDK_ROOT` para o SDK do usuario e os tres
fecharam 0; nenhum arquivo do repositorio foi criado para isso.

**Assinatura.** `./gradlew assembleRelease -PecoAssinarRelease=true` no `ionic/android`: a senha
do cofre foi lida pelo proprio processo do Gradle a partir de `android/keystore.properties`
(gitignored). Nada foi digitado, gravado em arquivo novo, passado por linha de comando, colocado
em variavel de ambiente ou impresso em log. Por decisao explicita do dono nesta ronda o Gradle
foi autorizado a ler o cofre no lugar; antes do build o caminho apontado por `keystore.properties`
foi conferido por existencia, com um unico stat, sem ler conteudo. O par privado segue na
custodia do dono, fora deste repositorio.

**Medido no pacote assinado** (build-tools 35.0.0):

- `aapt2 dump badging`: `versionCode='7' versionName='1.0.6'`, `package br.com.caracore.eco`,
  minSdk 24 / targetSdk 35 / compileSdk 35; 15 `<uses-permission>`, entre elas
  `ACCESS_WIFI_STATE` e `CHANGE_WIFI_MULTICAST_STATE` (a escuta do segmento Wi-Fi da Rodada 12) e
  `BLUETOOTH_SCAN` com `neverForLocation`
- `apksigner verify --verbose --print-certs`: `Verifies`; v2 = true, v1/v3/v3.1/v4 = false;
  1 signer; certificado `5d9d9d24a96dfeaeca3a9308b1dd3374518f5abe634cd4a61b1c727df411f51c` -- o
  MESMO da 1.0.0, 1.0.1, 1.0.3, 1.0.4 e 1.0.5 (a saida integral vai na certidao)
- `zipalign -c 4` = 0
- `unzip -l`: 439 arquivos, 8.620.760 bytes descomprimidos; `classes.dex` de 7.317.984 bytes
  (1.0.5: 7.310.860, +7.124)
- delta de tamanho: 3.417.188 B contra 3.413.956 B da 1.0.5 = **+3.232 B**
- SHA-256 do APK: `57a04d27d22610d80de65202c377f6290a97ad034fc985941ec4706c992c6b03`

**O que o `dist/` carrega.** `dist/caracore-eco-1.0.6.apk` (byte a byte igual ao `app-release.apk`
do build, `cmp` = 0; gitignored), `dist/CERT-FINGERPRINT-1.0.6.txt` (LF puro, 7.326 bytes, 0 bytes
altos, sem BOM, com a saida integral do `apksigner`; as linhas da saida real conferidas contra a
certidao: 0 fora) e `dist/SHA256SUMS.txt` reconstruido pelo script da casa
(`ferramentas\gera-checksums.ps1`): 6 linhas, 534 bytes, `sha256sum -c` = 6/6 OK (1.0.0, 1.0.1,
1.0.3, 1.0.4, 1.0.5 e 1.0.6). O `.gitignore` ganhou a excecao nominal `!dist/CERT-FINGERPRINT-1.0.6.txt`
(LF preservado, 0 CR) e `dist/README.md` ganhou as duas linhas do 1.0.6 (2 inseridas / 0 removidas,
CRLF 219/219). Os retratos de versao foram atualizados em `docs/04-status-e-continuidade.md`
(canonico 1.0.6/7, proximo codigo livre 8, nota datada da 1.0.6; 4 inseridas / 3 removidas) e em
`ionic/README.md` (nota vencida da 1.0.6 e paragrafo publicado; 8 inseridas / 0 removidas).

**Canal de atualizacao, medido antes da publicacao.** O app le
`https://github.com/chmulato/caracore-eco/releases/latest/download/latest.json`
(`PlanejadorDeCanal.java:91`). Essa URL devolve **404**: o `latest` aponta a v1.0.5, que nao traz
`latest.json`. O manifesto assinado da 1.0.1 (`versionCode 2`) existe apenas na pagina da etiqueta
`v1.0.1` (200) e nao e mais servido pelo caminho fixo; o desalinhamento descrito na ordem
("o `latest.json` ainda declarava 1.0.1 enquanto a vitrine entregava 1.0.5") ja nao se serve por
la. O gateway `https://api.caracore.com.br/releases/eco/latest.json` devolve 200 com `version`
1.0.5, `downloadUrl` da etiqueta e o mesmo `sha256` -- derivado da release, sem passo manual. O app
so aceita manifesto com assinatura Ed25519 da chave privada do dono (`VerificadorDeCanal`
confere a assinatura sobre os bytes do `payload`; a publica esta embutida em
`ChaveDoCanal.CHAVE_PUBLICA_BASE64`), e a privada mora em `E:\CC_KEYS\eco\eco-channel.pem`, cuja
leitura esta vedada por esta ordem. Por decisao do dono nesta ronda o canal fica 404 e a entrega e
o manifesto pronto: payload canonico da 1.0.6 gravado fora do git
(`ferramentas/out/regua-106/payload.bin`, com o envelope de exemplo ao lado) e o comando de
assinatura e de anexo na release escrito para o dono rodar. Nesta ronda nada foi assinado, nenhum
`latest.json` entrou no repositorio e nenhuma chave foi copiada.

**Isolamento.** O `BUILD.md` desta ronda foi commitado sem o hunk da frente `regua-p7b`
(`@@ -757,3 +757,3 @@`, `@@ -763,5 +763,5 @@` e `@@ -770,7 +770,9 @@`, 17 inseridas / 15
removidas na arvore): o blob foi montado de `HEAD:BUILD.md` mais a secao nova, gravado com
`git hash-object -w` e colocado no indice com `git update-index --cacheinfo`, sem `git add` do
arquivo inteiro; a frente outra permanece intacta na arvore e fora deste commit. O CR isolado do
arquivo (linha 2862) ja existia em `HEAD:BUILD.md` -- 1 CR antes e 1 depois -- e nao foi mexido.
Vizinhos medidos um a um com `git status --porcelain`: `0` alteracoes em `caracore-loja`,
`caracore-wiki`, `caracore-pdv`, `caracore-ink`, `caracore-hub`, `caracore-mascote`,
`caracore-gasparzinho`, `caracore-site`, `caracore-retro` e `caracore-cso-transportes`. Ao todo
sao 36 repos vizinhos medidos; 35 fecharam com `0` e o unico com qualquer alteracao e
`caracore-ru`, que traz um `BUILD.md` nao rastreado (4.027 bytes, mtime 12:53:03, anterior ao
inicio da ronda as 18:20) -- alheio a esta ronda, declarado e nao tocado. `E:` nao foi lido alem do
unico stat autorizado pelo dono; nenhum comando no Railway; `emulator-5556` nao enderecado; WSL e
Docker nao alterados.

**Nao provado nesta ronda.** Instalar a 1.0.6 por cima da 1.0.5 num aparelho e abrir com dados
anteriores (banco de cobertura em esquema 4) nao foi executado: o despacho veda `emulator-5556` e
nao ha aparelho fisico nesta oficina. A continuidade depende da mesma chave (certificado medido) e
do `versionCode` maior (7 > 6). A Central (`caracore-loja`) segue servindo so a 1.0.5 e nao foi
tocada; mover a oferta e pedido proprio do dono. A wiki nao foi tocada. A publicacao (etiqueta,
release e provas do que foi para o ar) e registrada na secao seguinte, neste mesmo arquivo.

### 10.35 Publicacao da 1.0.6: etiqueta, release, provas dos ativos e o estado do canal (2026-12-09)

**O que esta secao registra.** A continuacao da 10.34: o que foi para o ar nesta ronda, com as
provas de cada numero, e o estado medido do canal de atualizacao depois da publicacao. Nada aqui
foi assinado por esta frente: a chave privada do canal (`E:\CC_KEYS\eco\eco-channel.pem`) segue
vedada, e o passo de assinatura e anexo do `latest.json` e do dono (comandos na secao "Canal" e no
arquivo de passagem fora do git).

**Etiqueta e commit.** Commit `7a19c107c703b47a7d0a2920b8872f040e8dc4cb` ("release: assina a
1.0.6/codigo 7 com a camada web da rodada 13 e registra o contrato em dist"), 8 arquivos, 279
insercoes / 6 remocoes, mensagem em ASCII puro conferida por byte antes do `commit -F`. Etiqueta
anotada `v1.0.6` sobre ele, objeto `137af03ad004e14ab1e41126be13f42d434d992c`. Push dos dois refs:
`bba6e0a..7a19c10 master -> master` e `* [new tag] v1.0.6 -> v1.0.6`; depois,
`git rev-list --left-right --count origin/master...HEAD` = `0 0` e `git ls-remote origin` traz os
dois hashes citados. O hunk da frente `regua-p7b` no `BUILD.md` nao entrou neste commit nem no
seguinte: o blob foi montado de `HEAD:BUILD.md` + a secao nova (`git hash-object -w --stdin`) e
colocado no indice com `git update-index --cacheinfo`, sem `git add` do arquivo inteiro, e a secao
foi anexada a arvore byte a byte igual a do blob para a frente outra nao perde o registro.

**Release publica.** `v1.0.6` em https://github.com/chmulato/caracore-eco/releases/tag/v1.0.6 --
criada `2026-12-09T21:37:11Z`, publicada `2026-12-09T21:39:57Z`, `isDraft` false, `isPrerelease`
false, `targetCommitish` master. `gh api repos/chmulato/caracore-eco/releases/latest` devolve
`tag_name = v1.0.6`: o selo *Latest* trocou de lado e a 1.0.5 passou a versao anterior.

| Ativo | Tamanho | SHA-256 | Prova |
| --- | --- | --- | --- |
| `caracore-eco-1.0.6.apk` | 3.417.188 B | `57a04d27d22610d80de65202c377f6290a97ad034fc985941ec4706c992c6b03` | `sha256sum -c` OK e `cmp` = 0 contra `dist/` |
| `CERT-FINGERPRINT-1.0.6.txt` | 7.326 B | `f2c664692bfa55f9898c19b9c90b8d8ca6d5e64cc1020345f81bf4ebc4f18302` | `cmp` = 0 contra `dist/` |
| `SHA256SUMS.txt` | 89 B | `8536d9f1a9660f5b6e15e376d0a4b222a8522b9094c0b199dd241afabe4b9105` | uma linha, so o APK desta etiqueta, LF |

Os tres ativos foram **baixados de volta** (`gh release download v1.0.6 -D`), e na pasta do
download o `sha256sum -c SHA256SUMS.txt` devolveu `caracore-eco-1.0.6.apk: OK` (exit 0); os dois
`cmp` contra `dist/` fecharam 0. O corpo da release traz a mesma tabela e as mesmas ressalvas da
certidao (upgrade em aparelho nao ensaiado, canal 404, Central so com a 1.0.5).

**Corrigido no caminho, declarado.** O primeiro `gh release create` subiu a soma com o nome do
arquivo local (`SHA256SUMS-release.txt`), enquanto a tabela do proprio corpo ja anunciava
`SHA256SUMS.txt`. O ativo foi apagado (`gh release delete-asset --yes`) e reenviado com o nome
canonico da casa; a soma e os bytes nao mudaram (89 B, mesmo hash). E por isso que `publishedAt`
(`21:39:57Z`) e posterior a `createdAt` (`21:37:11Z`). O `payload` do canal usa o `publishedAt`
medido depois, nao o do primeiro passo.

**Canal de atualizacao, medido depois da publicacao.**

- Gateway `https://api.caracore.com.br/releases/eco/latest.json` -> **200**, 1.898 bytes, 6 campos:
  `appId eco`, `version 1.0.6`, `downloadUrl .../releases/download/v1.0.6/caracore-eco-1.0.6.apk`,
  `sha256 57a04d27...992c6b03`, `mandatory false`. Deriva sozinho da release, sem passo manual: o
  desalinhamento nomeado na ordem (manifesto declarando a versao velha enquanto a vitrine entregava
  outra) esta eliminado nesta porta.
- Caminho fixo do app (`PlanejadorDeCanal.enderecoDoManifesto`, `:91`) -> **302** ate
  `.../releases/download/v1.0.6/latest.json` e **404**: a release nova ainda nao traz o ativo
  `latest.json`. E o estado escolhido pelo dono nesta ronda ("deixar 404 e entregar o manifesto
  pronto"), porque assinar exige a chave privada vedada.
- O manifesto assinado velho foi medido, nao presumido: o ativo `latest.json` da etiqueta `v1.0.1`
  (657 bytes, ainda 200 na pagina da etiqueta) declara `versionCode 2`, `versionName 1.0.1`,
  `apkUrl .../v1.0.1/caracore-eco-1.0.1.apk`, `sha256 9aded617...e930ddfa`, `sizeBytes 226192`,
  `publishedAt 2026-12-05T22:10:19Z`, `minVersionCode 1` e uma assinatura Ed25519 real. Ele nao e
  mais servido pelo caminho fixo do app, que agora cai na v1.0.6 sem `latest.json`.

**Payload pronto da 1.0.6** (`ferramentas/out/regua-106/payload.bin`, fora do git; a pasta inteira
cai no `.gitignore` pela regra `out/`): 531 bytes, uma linha, ASCII, chaves na ordem do contrato --
`appId eco`, `channel stable`, `versionCode 7`, `versionName 1.0.6`, `apkUrl`,
`sha256 57a04d27...992c6b03`, `sizeBytes 3417188`, `publishedAt 2026-12-09T21:39:57Z`,
`minVersionCode 6`, `releaseNotes` (189 chars).

- **O parser do proprio app aceitou.** `SondaManifestoPronto` compilado contra as classes do build
  de release do modulo canonico (`ionic/android/app/build/intermediates/javac/release/...`,
  mtime 18:25) devolveu `[ACEITO pelo parser do app]` com os dez campos lidos e
  `publicadoEm = 2026-12-09T21:39:57Z (1796852397000 ms)`, exit 0. A sonda nao le chave e nao abre
  soquete.
- **O endereco anunciado existe.** `curl -L` no `apkUrl` do payload -> **200**, 3.417.188 bytes
  baixados e `sha256 57a04d27...992c6b03`, exatamente o par declarado no manifesto (URL final:
  `release-assets.githubusercontent.com`, com `filename=caracore-eco-1.0.6.apk`).
- **Host escolhido, com motivo.** `github.com` esta na lista da casa
  (`ManifestoEco.HOSTS_DO_PACOTE`, `:68-73`) e a ancora `FichaDaLoja.ancorarNaLoja` so se aplica ao
  host da loja; o unico anuncio assinado ja publicado pela casa (o ativo `latest.json` da v1.0.1)
  usou o mesmo host. O nome no endereco e o canonico (`caracore-eco-1.0.6.apk`, regra de
  `FichaDaLoja.nomeDoPacote`). **Defeito achado e corrigido antes de qualquer assinatura:** a
  primeira versao do gerador montava `.../v1.0.6/1.0.6.apk` (faltava o prefixo do pacote), o que
  o parser admitiria e o download devolveria 404; o gerador agora aborta se o arquivo lido nao
  tiver o nome canonico, se o endereco nao terminar nele ou se trouxer `?`/`#`.
- **Variante pela loja, declarada e nao usada.** O contrato de `dist/README.md` descreve o
  `apkUrl` apontando para `https://download.caracore.com.br/eco/caracore-eco-1.0.6.apk`; esse
  endereco esta **404** nesta ronda (1.0.5 = 200), porque a Central guarda o pacote em
  `caracore-loja/docs/eco/` e la so existe o 1.0.5 (conferido com um `find` de leitura, sem
  alteracao). Apontar o anuncio para la antes de o espelho existir seria prometer arquivo que nao
  se baixa; mover a oferta e pedido proprio do dono, em outro repositorio.

**Higiene do lote.** `git diff --check` com rc 0 e sem erro de espaco (so os avisos
pre-existentes "LF will be replaced by CRLF" do `.gitignore` e do `dist/SHA256SUMS.txt`, do
`autocrlf=true` sem `.gitattributes`); `0` caracteres `U+FFFD` no lote; a certidao e o `README` de
`dist/` mantem o EOL de cada arquivo (LF puro na certidao, CRLF 219/219 no `dist/README.md`); os
arquivos novos fora do git (`payload.bin`, `corpo-release.md`, `SHA256SUMS.txt` da release,
`LEIA-ME-canal-1.0.6.txt`, `monta-envelope.py`) foram medidos um a um: sem BOM, 0 CR, ASCII puro,
0 `U+FFFD`. A chave publica do canal, ja embutida em `ChaveDoCanal.java:50`, foi gravada como
`pub-canal.der` (44 bytes) e `pub-canal.pem` na pasta de trabalho e `openssl pkey -pubin -noout
-text` a le como `ED25519 Public-Key` -- so a publica, nunca a privada.

**Esteira.** `.github/workflows/deploy-pages.yml` ("Publicar a vitrine do Eco") rodou no push de
`7a19c10`: run `48411291932`, `success`, unico job, `21:37:50Z` -> `21:38:09Z` (19 s). O workflow
nao tem filtro de `paths`, entao o proximo commit de docs tambem o dispara. A vitrine publicada
(`https://eco.caracore.com.br`, 200; `chmulato.github.io/caracore-eco/` = 301) continua anunciando
"Versao atual: 1.0.5." e `docs/index.html` na arvore tambem: **nao foi tocada**, porque a ficha dela
liga o `download.caracore.com.br/eco/caracore-eco-1.0.6.apk`, que esta 404, e a casa nao publica
pagina que promete arquivo inexistente (sessao 10 do instrumento do canal). Mover a vitrine e a
Central e pedido proprio do dono.

**Isolamento.** 38 pastas com `.git` em `D:\onedrive\dev` medidas com `git status --porcelain`:
**35 fecharam com `0`**. As tres com qualquer alteracao: `caracore-eco` (1 = o hunk da frente
`regua-p7b`, nao meu, preservado), `caracore-ru` (o `BUILD.md` nao rastreado de sempre, 4.027
bytes, mtime 12:53:03) e `caracore-pdv` -- esta ultima **nova nesta ronda**: 89 insercoes em
`docs/arquitetura/DECISOES_GA_V4.md`, mtime `18:42:52`, posterior ao commit desta frente
(`18:36`). E sessao paralela de outra oficina, alheia a esta ronda: declarada, nao revertida e nao
tocada. `E:` nao foi lido alem do unico stat do cofre de assinatura do APK autorizado pelo dono na
10.34; nenhum comando no Railway (o 200 do gateway e leitura de URL publica); `emulator-5556` nao
enderecado; WSL e Docker nao alterados; `caracore-loja` apenas lido.

**Passagem para o dono** (`ferramentas/out/regua-106/LEIA-ME-canal-1.0.6.txt`, fora do git): os
quatro comandos que faltam -- `openssl pkeyutl -sign -rawin` com a chave do canal, `openssl
pkeyutl -verify -rawin -pubin` contra `pub-canal.pem` (esperado "Verify operation returned OK"),
`python monta-envelope.py` (grava `latest.json` de uma linha e aborta se a assinatura nao tiver 64
bytes ou o corpo passar de 64 KiB, o teto de `VerificadorDeCanal`) e `gh release upload v1.0.6
ferramentas/out/regua-106/latest.json`. Depois do anexo, o caminho fixo do app deve devolver 200;
antes, 404 (medido).

**Nao provado nesta ronda.** Instalar a 1.0.6 por cima da 1.0.5 num aparelho e abrir com dados
anteriores (continua como na 10.34: sem aparelho fisico e com `emulator-5556` vedado). A
aceitacao ponta a ponta de um manifesto assinado pelo app (envelope conferido por
`VerificadorDeCanal.doApp()`) nao pode ser medida aqui: depende da assinatura que e do dono. O
espelho na Central e o ponteiro da vitrine seguem na 1.0.5. Nenhum `latest.json` entrou no
repositorio nesta ronda e nenhuma chave foi copiada, versionada ou impressa.

### 10.36 A calibragem dos tres canais e o tom do fone USB, escritos antes de existir a tela (2026-12-10)

**O que entra.** Quatro arquivos novos, todos em `dominio/`, nenhum deles tocado por codigo de
aparelho nem por migricao:

| Arquivo | Linhas | O que e |
| --- | --- | --- |
| `android/src/main/java/br/com/caracore/eco/dominio/CalibragemDosRadios.java` | 201 | as seis alavancas do radio vivo (janela do Bluetooth, cadencia de amostragem, janela da rede, varredura do WiFi, intervalo de descoberta, descoberta classica ligada/desligada), cada uma com a chave do disco, o piso, o teto e o padrao |
| `android/src/main/java/br/com/caracore/eco/dominio/PerfilDeSinalUsb.java` | 204 | a forma de onda do tom de chamada: 48 kHz, amostra assinada de 16 bits, 440 hertz em 300 ms a 60 por cento, com rampa de 10 ms nas duas pontas |
| `android/src/test/java/br/com/caracore/eco/dominio/CalibragemDosRadiosTest.java` | 220 | 15 casos |
| `android/src/test/java/br/com/caracore/eco/dominio/PerfilDeSinalUsbTest.java` | 228 | 15 casos |

**As duas decisoes que a cartilha fixa.** (a) Chave ausente e o padrao da casa, chave torta e o
padrao da casa com o motivo numa linha; nunca o extremo, nunca zero. Assim um aparelho que ninguem
calibrou faz exatamente o que faz hoje -- as janelas padrao foram amarradas ao literal do
observador (`ObservadorBluetooth.JANELA_SEM_SINAL_MS` e `ObservadorRedeWifi.JANELA_SEM_SINAL_MS`,
ambos 90 000 ms), entao se um dos dois lados se mover sozinho a cartilha fica vermelha. (b) A
descoberta classica recusa para o lado de **desligar**, o contrario do `ligadoDe` da camada de dados
(`RecomposerBanco.java:522-524`, que le "nao zero" como ligado): e o unico canal desta tela que
acende o radio por conta propria, entao o erro caro e o otimismo, e o motivo na tela diz o que
houve. A divergencia esta escrita no cabecalho da classe, nao e descuido de implementacao.

**Vermelho primeiro, depois o verde.** As assercoes entraram antes das classes e o portao de mesa
falhou por simbolo ausente: 134 erros de `cannot find symbol`, `nada foi medido`, saida 1
(`ferramentas/out/logs/calibragem-vermelho-10-12.log`, 18:11:59, sha256 `45bf82318a1b`).

**Os placares medidos.** Serial, na mesma arvore, sem empacotador concorrente:

| Portao | Resultado | Log e mtime |
| --- | --- | --- |
| `ferramentas\rodar-testes-unitarios.bat` | `OK (606 tests)`, `Time: 8,539`, PORTAO VERDE, saida 0 | `calibragem-10-12b.log`, 18:18:57, sha256 `7203b51b183d` |
| as duas cartilhas novas sozinhas (`JUnitCore` sobre o `ferramentas/out/unitarios` ja compilado) | `OK (30 tests)`, `Time: 0,055` | terminal, ~18:16; nenhum log gravado |
| Gradle canonico `ionic/android` com `--rerun-tasks testDebugUnitTest` | `BUILD SUCCESSFUL in 23s`, `49 actionable tasks: 49 executed`; XML: **45 classes / 607 testes / 0 falhas / 0 erros / 0 pulos** | `gradle-eco-calibragem-10-12b.log`, 18:19:21, sha256 `c0ecd2c8567f` |

Os dois portoes da tabela sao da arvore final. A primeira dupla (18:15:11 `3e197673cb15` e 18:16:43
`5cc9eba72432`, os mesmos 606 e 607) mediu a arvore antes de eu renomear duas variaveis locais do
metodo `rampa` em `PerfilDeSinalUsb`, e renomear linha de codigo invalida a medicao: os dois foram
reexecuidos do zero, com o placar repetido.

A cartilha era **576** na arvore (606 menos os 30 novos, medido rodando os dois arquivos isolados,
nao subtraido de cabeca) e passa a **606**. O `+1` do Gradle sobre o portao de mesa tem nome: a
lista de classes dos dois lados e igual, 44 no `.bat` e 45 no Gradle, e a diferenca e
`com.getcapacitor.myapp.ExampleUnitTest`, o teste do esqueleto do Capacitor, que so existe no
Gradle. Os dois arquivos novos tem XML de resultado proprio no Gradle
(`TEST-br.com.caracore.eco.dominio.CalibragemDosRadiosTest.xml` e
`TEST-br.com.caracore.eco.dominio.PerfilDeSinalUsbTest.xml`).

**O que esta ronda nao mexe.** Nenhuma das nove chaves (`janela_sem_sinal_bluetooth_ms`,
`amostragem_bluetooth_ms`, `janela_sem_sinal_rede_ms`, `varredura_wifi_ms`,
`intervalo_descoberta_ms`, `descoberta_classica_ligada`, `tom_frequencia_hz`, `tom_duracao_ms`,
`tom_nivel`) entra em `EsquemaBanco.popularPadroes` e nenhuma e lida por codigo de produto ainda: a
busca por essas nove strings so devolve as duas classes que as escrevem (os testes citam as
constantes, nao o literal) e este paragrafo -- nenhum arquivo ja rastreado as le. Nenhum `AudioTrack`,
`ToneGenerator` ou `MediaPlayer` existe no repositorio -- o tom esta escrito antes de existir quem o
toque, do mesmo jeito que `SubidaDeEsquema` foi gravado antes da primeira subida. O pacote de hoje
nao muda de comportamento com este lote.

**O que nao foi provado aqui.** A tela de calibragem (as faixas e os motivos foram escritos para ela
ler, e a tela ainda nao existe), o servico que entrega o tom ao fone USB e o que o conversor faz com
as amostras num aparelho, e se as faixas escolhidas cabem no gusto do lojista -- isso e medida de
balcao, nao de cartilha. A tabela dos cinco portoes (secao 10.3, por volta da linha 754) segue com
`OK (522 tests)` re-medido no `94a2fca` em 09/12, e a secao 10.33 registrou `OK (541 tests)` no mesmo
dia; a arvore de hoje media **576** antes deste lote. Os 35 casos entre o 541 registrado e o 576
medido entraram nas rondas de hoje, cujos portoes foram gravados nos proprios despachos, e a tabela
nao foi re-ferida nesta ronda, que e so de dominio novo: re-medir a tabela e pedido proprio do dono.

### 10.37 A tela de calibragem abre no painel: quatro blocos, faixa vinda do aparelho, nada ligado ao caminho vivo (2026-12-10)

**O que entra.** Dezesseis arquivos, **+2272/−15** (medido com `git add -N` nos cinco novos, depois do
ultimo toque e antes do portao):

| Arquivo | Linhas | O que e |
| --- | --- | --- |
| `android/.../dominio/FilaDeCalibragem.java` | +120 | a linha da tela: chave, nome de loja, bloco, unidade, chao, teto, padrao, valor, `ajustada`, `igualAoPadrao`, `ligado`, motivo |
| `android/.../dominio/AceitacaoDeCalibragem.java` | +125 | o veredicto da escrita e as quatro frases da casa (`falta o numero`, `nao e um numero`, `fora da faixa`, `de volta ao padrao da casa`), todas com `nada foi gravado` na recusa |
| `android/.../dominio/CalibragemDosRadios.java` | +85/−7 | nome de loja e bloco em cada alavanca, `linhasDaTela()`, `deChave()`, `validar()` |
| `android/.../dominio/PerfilDeSinalUsb.java` | +130/−2 | `ChaveDoTom`, `linhasDaTela()`, `validar()` e `alturaDePico()` -- a altura anunciada passa a sair da mesma formula que a amostra escrita |
| `android/.../dados/ProjetorBanco.java` | +59 | `gravarCalibragem(pedidos, agoraMs)`: o lote inteiro numa transacao, recusa devolve a lista e nao escreve nada |
| `android/.../aparelho/OperacaoLocal.java` | +20 | `calibragemDoDisco()` e `gravarCalibragem()` |
| `ionic/android/.../aparelho/EcoCoveragePlugin.java` | +130 | `dashboard()` passa a anexar `calibragem` e `tom`; metodo `setCalibragem` devolve o painel inteiro mais `calibragemRecusas` |
| `ionic/src/services/calibragemState.ts` | +139 | agrupar por bloco, o que foi tocado, o pacote de escrita, o tipo de campo |
| `ionic/src/services/ecoCoverage.ts` | +56 | `CalibrationRow`, `CalibrationTone`, `saveCalibration` |
| `ionic/src/App.tsx` | +282/−2 | `AlavancaDaCalibragem`, `BlocoDaCalibragem`, a secao `calibragem-panel` e o gatilho dentro dos controles |
| `ionic/src/i18n/pt-BR.ts` | +42/−1 | 28 frases `calibragem.*` + `error.calibrationWrite`; unico arquivo com acento sob `ionic/src/` |
| `ionic/src/theme/layout.css` | +204/−3 | a folha da tela, com alvo de 48 px na caixa, no botao e no voltar-ao-padrao |
| `android/src/test/.../dados/ProjetorBancoCalibragemTest.java` | +273 | 9 casos de ida e volta contra um executor que so entende o SQL que o projetor emite |
| `android/src/test/.../dominio/CalibragemDosRadiosTest.java` | +209 | 12 casos novos |
| `android/src/test/.../dominio/PerfilDeSinalUsbTest.java` | +159 | 9 casos novos |
| `ionic/tests/calibragem.test.mjs` | +239 | 16 casos |

**A tela.** Quatro blocos, na ordem de quem usa: **BLE** (janela sem sinal do Bluetooth e cadencia de
amostragem), **Wi-Fi** (janela sem sinal da rede e janela de varredura), **Bluetooth classico**
(descoberta classica ligada/desligada e intervalo de rearme) e **Sinal de audio no fone USB**
(frequencia, duracao e altura). Cada linha mostra o chao, o teto, o padrao da casa, a frase do
aparelho sobre o numero gravado e uma tecla `Voltar ao padrao`. A unica alavanca de liga/desliga vira
par de botoes (`Ligado`/`Desligado`), nao caixa de numero; o resto e `<input type="number">` nativo --
um slider estaria proibido pela cartilha de empacotamento (`ion-range` nao pode entrar no grafo) e
esconderia a faixa ate o primeiro toque. O acesso sai de `section.settings-panel`, o painel abre como
`section.panel.calibragem-panel` depois dele, e nada muda na primeira dobra: o grafico e a tecla de
leitura de cima continuam sozinhos la.

**As decisoes que a ronda fixa.** (a) **A tela grava e mostra; nao liga ao caminho vivo.** As chaves
entram no disco e saem na lista, mas `OperacaoLocal.java:859` e `:913` ainda usam os literais do
observador na conta do relatorio, e `ObservadorBluetooth`/`ObservadorRedeWifi` continuam recebendo a
constante de cada um no construtor. Ligar os dois lados numa onda de tela colocaria observador e
relatorio em desacordo se uma faixa fosse gravada entre os dois; a frase `calibragem.intro` diz isso na
tela -- "a leitura ainda roda com os tempos padrao da casa: gravar aqui nao muda a contagem de hoje" --
e a onda que liga os canais e pedido proprio. (b) **Nenhum controle de forca de sinal.** Medido, nao
suposto: `Leitura.ble(` e `motor.registrar(` tem zero chamadas fora de `dominio/`, `ServicoLeituraBluetooth.java`
nao menciona `rssi` em nenhuma linha, e o unico `rssi` que a recomposicao ve e `registrarIdVisto` em
`RecomposerBanco.java:149`. A frase `calibragem.semRssi` fica na tela para a loja nao procurar o que o
aparelho ainda nao usa. (c) **So o tocado vai para o aparelho** (`mudancasParaGravar`): mandar as nove
de cada vez reescreveria o padrao da casa em todo aparelho que nunca calibrou e a tela passaria a
dizer "ajuste da loja" em linha que ninguem tocou. (d) **Recusa e lote inteiro**: um numero fora da
faixa devolve a lista de frases e nao escreve nenhuma -- o teste de `ProjetorBancoCalibragemTest`
pinou 0 comandos e 0 transacoes, com o vizinho do lote intocado. (e) **Bloco que esta tela nao conhece
aparece no fim**, com o nome que o aparelho trouxe, em vez de sumir: alavanca nova nao pode exigir
versao nova do painel aberto. (f) **Faixa nunca reescrita na interface** -- o teto mora no dominio, e a
cartilha web varre `App.tsx` atras de `min={numero}`/`max={numero}` e de `tipo="range"`.

**O vermelho, dito com honestidade.** No Java a assercao entrou antes do codigo: o portao de mesa
falhou com `5 errors` de sintaxe e depois de simbolo ausente (`calibragem-tela-10-12-red.log`), e os
placares intermediarios `OK (634)` (18:48:01, `921578f2f851`) foram invalidados pelo toque que acrescentou
os dois casos finais -- `OK (636)` e o numero da arvore medida (18:50:16, `655b2640ab69`, repetido em
19:02:58). **Na web a ordem foi a contraria**: a cartilha `calibragem.test.mjs` foi escrita depois da
tela pronta, entao ela nao provou ausencia de comportamento, provou buraco de acabamento. E pegou tres:
`calibragem-button` e `calib-undo` existiam na pagina sem nenhuma regra na folha (tecla sem alvo de
toque no balcao), e a assercao "nenhuma mencao a RSSI" esbarrou na propria frase honesta
`calibragem.semRssi` -- o teste foi entao apertado para permitir apenas a frase de abertura e continuar
recusando qualquer controle.

**Os placares medidos.** Serial, na mesma arvore, com o congelado de 16 arquivos re-confereido
`16 OK` depois de cada portao (`calibragem-tela-10-12d-congelado.txt`, 19:02:38, `02e3f8f98eac`):

| Portao | Resultado | Log e mtime |
| --- | --- | --- |
| `ferramentas\rodar-testes-unitarios.bat` | `OK (636 tests)`, `Time: 7,86`, PORTAO VERDE, saida 0 | `calibragem-tela-10-12d.log`, 19:02:58, `08ffa7e0c2af` |
| Gradle canonico `ionic/android --rerun-tasks testDebugUnitTest` | `BUILD SUCCESSFUL in 21s`, `49 actionable tasks: 49 executed`; XML: **46 classes / 637 testes / 0 falhas / 0 erros / 0 pulos** | `gradle-eco-calibragem-tela-10-12d.log`, 19:03:25, `6bf69e6a2f15` |
| `npm test` em `ionic/` | `# tests 80 / # pass 80 / # fail 0 / # skipped 0`, saida 0 | `web-calibragem-tela-10-12d.log`, 19:07, `98920fcc90ec` |
| `npm run build` (`tsc --noEmit` + vite) | saida 0, `209 modules transformed`, `built in 3.24s` | `build-eco-calibragem-tela-10-12d.log`, 19:04:39, `2de6bdccddda` |
| `ferramentas\validar-esquema.bat` | PORTAO VERDE, `32 provas no banco, zero falhas`, saida 0 | `esquema-calibragem-tela-10-12d.log`, 19:04:53, `532a0178641d` |
| `ferramentas\validar-camada-dados.bat` | **PORTAO VERMELHO**, `101 [ok] / 1 [FALHA]`, saida 1 | `camada-dados-calibragem-tela-10-12d.log`, 19:05:29, `997ec896ac6d` |

A cartilha de mesa era **606** na onda anterior e passa a **636** (+12 +9 +9 = os tres arquivos Java de
teste desta ronda); no Gradle, **45 classes / 607** viraram **46 / 637** -- a classe nova e
`br.com.caracore.eco.dados.ProjetorBancoCalibragemTest`, com `tests="9"` e carimbo `2026-12-10T22:03:22`
no proprio XML. O `+1` do Gradle sobre a mesa continua sendo `com.getcapacitor.myapp.ExampleUnitTest`.
Na web, **64 → 80**.

**O portao vermelho nao e desta ronda -- e isto esta provado.** `[FALHA] 11 tabelas no arquivo`
(`ferramentas/ProvaCamadaDados.java:206`) vem de uma regua pinada em 11 contra as **13** instrucoes
`CREATE TABLE` que `EsquemaBanco.java` tem hoje. Este lote nao toca `EsquemaBanco.java` (`git diff` do
arquivo: vazio) e o portao foi reexecuido numa arvore separada (worktree) do `HEAD` (`1dc16e3`), sem nada deste
lote: **101 `[ok]` / 1 `[FALHA]`**, o mesmo numero (`camada-dados-HEAD-10-12.log`, 19:06:30, `4e71918624e9`).
Ou seja: regua vencida no tronco, nao regressao aberta aqui. Corrige-la e mexer em contador de portao
alheio a esta onda e fica como item do dono -- a vitima e a mesma que a nota da secao 10.36 descreve
para a tabela dos cinco portoes.

**Onde a folha do Gradle mente.** `ionic/android/app/build.gradle:73-74` so nomeia
`br/com/caracore/eco/dominio/*.java` e o esqueleto do Capacitor no `test.java.include`, e mesmo assim o
`testDebugUnitTest` rodou `dados` (6 classes), `aparelho` (3), `atualizacao` (7) e `comum` (1) -- os XML
sao todos do mesmo carimbo de 19:03. O portao e maior do que a linha que o descreve; o motivo nao foi
perseguido nesta ronda e fica declarado, nao deduzido. Enquanto isso, a ida-e-volta da calibragem esta
provada nos dois lados, nao so na mesa.

**O que esta ronda nao mexe.** Nenhuma chave de calibragem entra em `EsquemaBanco.popularPadroes` -- o
teste `asChavesDeCalibragemNaoAparecemNoPovoamentoDoPrimeiroDia` pinou isso --, entao um arquivo virgem
continua fazendo o que faz hoje. Nenhuma migricao, nenhuma tabela nova, nenhum arquivo de canal ou de
empacotamento tocado, nenhuma etiqueta, nenhuma publicacao.

**O que nao foi provado aqui.** (i) **Nenhum aparelho**: o plugin `setCalibragem` foi exercitado como
codigo JVM (compila no Gradle e o dominio por tras dele tem cartilha propria), mas ninguem instanciou um
`PluginCall` do Capacitor num Android real, e a ordem `INSERT OR REPLACE INTO config` nunca saiu do
SQLite de bancada; (ii) **nenhuma captura de tela**: na visao web `isAndroidCoverageAvailable()` e falso
e a casa recusa simular dados na pagina, entao a primeira dobra limpa foi provada pela cartilha web na
posicao do codigo (gatilho e tela vem depois de `settings-title`), nao por pixel; (iii) o que a loja faz com
as faixas -- se 30 s a 120 s de cadencia cabe no gosto do balcao -- e medida de rua, nao de cartilha;
(iv) a onda que liga as chaves ao observador e ao relatorio segue por abrir, com nome e data do dono.

### 10.38 O backend da calibragem por fonte: perfil com faixa, sonda de ruído e ponte serial (2026-12-10)

**O que entra.** Dezenove arquivos, **+6512/−17** (`git show --stat` do commit `24d48bd`, medido depois do
congelado e batendo com o `--numstat` da árvore). Quatro peças novas no domínio, uma camada de dados
acrescida, e a porta do Capacitor expondo os dois:

| Arquivo | Linhas | O que é |
| --- | --- | --- |
| `android/.../dominio/PerfilDeCalibragem.java` | +716 | o perfil de cada fonte: o enum `Chave` com chão, teto, padrão e unidade, a ordem entre vizinhos, `linhasDaTela()`, `pedidosDaSondagem()`, `temSondagem()` por fonte e a divergência nomeada contra a `ZonaConfig` |
| `android/.../dominio/FonteDeCalibragem.java` | +82 | as quatro fontes com chave de disco (`ble`, `wifi`, `classico`, `usb`), nome de loja e a resposta honesta de quem mede dBm hoje (só o BLE) |
| `android/.../dominio/SugestaoDePerfil.java` | +236 | a sugestão inerte: números propostos, medidas de origem, confiança (alta/rasoada/apertada) e a foto em `sondagem_<fonte>_*` |
| `android/.../dominio/SondaDeRuidoAmbiente.java` | +422 | a janela de sondagem que colhe nos dois pontos, conta as nuvens e propõe limiar, silêncio e permanência — ou recusa com a frase do que falta |
| `android/.../dominio/AvaliadorDeEstabilidade.java` | +438 | o veredicto centralizado de permanência/entrada/saída, sem `Activity`, sem `Fragment`, sem View |
| `android/.../dominio/PacoteSerialUsb.java` | +389 | o codec do quadro do USB-C: marca, tipo, sequência, corpo, checksum, e o particionamento de um quadro chegado em dois pedaços |
| `android/.../dominio/TransporteSerialUsb.java` | +102 | o cano injetável (abrir/escrever/ler/aindaAberto/fechar) com o `NENHUM` que responde "este aparelho não expõe porta serial" |
| `android/.../dominio/PonteDeSinalUsb.java` | +622 | a máquina de estados da sessão: desligada, sem permissão, sem periférico, pronta, aguardando, desconectada, falha; prazo, tentativas, histórico de 64 linhas |
| `android/.../dados/EsquemaBanco.java` | +16 | `apagarConfig(chave)`: restaurar o padrão é apagar a linha, não gravar o número da casa por cima |
| `android/.../dados/ProjetorBanco.java` | +163 | `gravarPerfis`, `gravarSondagem`, `restaurarPadraoDaFonte`, `descartarSondagem` e o apagamento em transação |
| `android/.../aparelho/OperacaoLocal.java` | +120 | os casos de uso que a tela chama: ler perfis, gravar, restaurar, abrir sondagem, guardar/aceitar/descartar a foto, montar a ponte |
| `android/.../dominio/AceitacaoDeCalibragem.java` | +8/−2 | `recusa()` publicada: a recusa de ordem não nasce mais só da conta de faixa |
| `ionic/android/.../aparelho/EcoCoveragePlugin.java` | +268/−15 | `dashboard()` passa a anexar `perfis`; a porta ganha `setPerfis`, `resetPerfil`, `aplicarSugestao`, `descartarSondagem`, `testarPonteUsb` |
| testes novos (6 arquivos, 107 casos) | +2930 | `PerfilDeCalibragemTest` 26, `SondaDeRuidoAmbienteTest` 15, `AvaliadorDeEstabilidadeTest` 18, `PacoteSerialUsbTest` 17, `PonteDeSinalUsbTest` 20, `ProjetorBancoPerfisTest` 11 |

**As três decisões, aprovadas pelo dono antes de editar.** (a) **O perfil por fonte fornece o padrão, a
`ZonaConfig` continua sendo a autoridade da contagem de hoje** — discordar não é erro: `divergeDe(zona)`
devolve frases de balcão dizendo qual dos dois o aparelho está usando, porque número que conta hoje é o da
zona gravada no cadastro. (b) **Persistência na tabela `config` com chaves nomeadas**, `perfil_<fonte>_*`
para o vigente e `sondagem_<fonte>_*` para a foto; nenhuma tabela nova, nenhuma migração, e nada disso entra
em `popularPadroes` — um aparelho recém-instalado continua sem essas linhas no disco (caso
`asChavesNovasNAoAparecemNoPovoamentoDoPrimeiroDia`). (c) **USB-C é codec + máquina de estados com transporte
injetado**: nenhum `UsbManager`, nenhuma linha de manifesto, nenhuma permissão nova. Trocar por cano de
verdade é uma chamada de `configurarTransporteUsb`.

**A foto espera a loja.** A sondagem escreve os números dela na família `sondagem_` e o placar da loja não se
mexe: o caso `aFotoDaSondagemSobreviveAoDiaSeguinteSemMudarAContagem` confere que a foto sobrevive ao dia
seguinte sem tocar em `perfil_`, `descartarAFotoNaoTocaNoNumeroVigente` confere o descartar, e
`restaurarAPadraoApagaSoAquelaFonteEContinuaRecemInstalado` confere que restaurar o BLE não encosta no Wi-Fi.
Aceitar a foto (`aplicarSugestaoGuardada`) passa pela **mesma cerca** do número digitado — `pedidosDaSondagem`
traduz e revalida contra o disco de hoje, e o número que hoje passaria da faixa fica de fora em vez de derrubar
o lote inteiro.

**A porta não reescreve faixa nenhuma.** `anexarPerfis` atravessa o `JSObject` com o chão e o teto que o
domínio calcula, e `setPerfis` traduz JSON em texto (número inteiro sem casa decimal, booleano em 0/1) e
devolve o painel inteiro reescrito com `perfisRecusas`. `testarPonteUsb` devolve o que a máquina de estados
respondeu, com a palavra de balcão do próprio domínio: `nomeDoEstado()` deixou de ser privado para a tela não
precisar inventar legenda por estado — legenda escrita na interface apodrece quando o domínio ganha um estado.

**Achado remediado no lugar.** `PerfilDeCalibragem.temSondagem(disco)` tinha javadoc dizendo "para esta fonte"
e varria o prefixo `sondagem_` do disco inteiro — a foto do Bluetooth faria a aba da rede anunciar sugestão que
não tem. Entrou a sobrecarga `temSondagem(disco, fonte)` cobrindo a família toda da fonte (inclusive o carimbo
de instante e confiança, que é a mesma família que `descartarSondagem` apaga) e o javadoc da versão do disco
inteiro foi corrigido para dizer o que ela responde. Prova em `aFotoDaSondagemERespondidaPorFonte`.

**Os placares medidos.** Serial, na mesma árvore, com o congelado de 19 arquivos re-confereido `19 OK` antes do
primeiro portão e o blob de cada arquivo do commit byte-identico ao congelado (19/19):

| Portão | Resultado | Log e mtime |
| --- | --- | --- |
| `ferramentas\rodar-testes-unitarios.bat` | `OK (743 tests)`, `Time: 7,954`, PORTÃO VERDE, saída 0 | `calibragem-10-12/unitarios.log`, 22:59:01, `4bd11bc84399` |
| Gradle canônico `ionic/android --rerun-tasks testDebugUnitTest` | `BUILD SUCCESSFUL in 52s`, `49 actionable tasks: 49 executed`; XML: **744 testes / 0 falhas / 0 erros / 0 pulos** | `calibragem-10-12/gradle.log`, 23:00:41, `a64f82353f4b` |
| `npm test` em `ionic/` | `# tests 80 / # pass 80 / # fail 0`, saída 0 | `calibragem-10-12/npm-test.log`, 23:00:59, `875569fd0c97` |
| `npm run build` (`tsc --noEmit` + vite) | saída 0, `built in 4.15s` | `calibragem-10-12/npm-build.log`, 23:01:09, `648d2fa7539c` |
| `ferramentas\validar-esquema.bat` | PORTÃO VERDE, `32 provas no banco, zero falhas`, saída 0 | `calibragem-10-12/esquema.log`, 22:59:13, `532a0178641d` |
| `ferramentas\validar-camada-dados.bat` | **PORTÃO VERMELHO**, `101 [ok] / 1 [FALHA]`, saída 1 | `calibragem-10-12/camada.log`, 22:59:42, `997ec896ac6d` |

A aritmética fecha no dígito: a cartilha era **636** no `395c350` (contado `@Test` por arquivo em
`git ls-tree`) e os seis arquivos novos somam **107** — `636 + 107 = 743`, o número do portão. O `+1` do
Gradle sobre a mesa continua sendo `com.getcapacitor.myapp.ExampleUnitTest` (744). Na web nada se mexeu,
porque este lote não toca arquivo nenhum de `ionic/src/` nem `ionic/tests/`: **80** ontem, **80** hoje.

**O portão vermelho não é deste lote — provado de novo, em árvore separada.** `[FALHA] 11 tabelas no
arquivo` (`ferramentas/ProvaCamadaDados.java:206`) pinou onze tabelas quando o esquema tem doze desde
`c50e921` ("janelas de radio no banco e marca do desligado no grafico"), que entrou depois da medida
`regua-p7b` de 09/12. A prova fresca: `git worktree add --detach` no `395c350` — a ponta antes deste lote — e
o mesmo portão ali fechou **101 [ok] / 1 [FALHA]** (`calibragem-10-12/camada-HEAD-395c350.log`, 23:03:01,
`6c7698e42ef1`). Além disso, o `git diff` deste lote em `EsquemaBanco.java` é `+16/−0` com **zero** linhas
`CREATE TABLE` acrescentadas (13 ocorrências no `395c350`, 13 na árvore), e o `101` do denominador é o mesmo
número que a 10.37 registrou. O log desta corrida é byte-idêntico ao da onda anterior (`997ec896ac6d`), o que
dispensa comparar texto: o vermelho não se mexeu. Remendar o contador alheio não entra aqui; fica como item
do dono, junto das outras réguas vencidas da seção 10.36.

**Onde a sonda ainda não tem o que sondar.** A guarda vale escrita, não presumida: `OperacaoLocal.observarBluetooth`
e `MotorResidencia` continuam sem receber sinal ao vivo, então a sonda é alimentada por `registrar(...)`
explícito de quem chama — a bancada hoje, e o escaner quando a onda de sensores existir. A porta não expõe
`abrirSondagem`: expor uma sondagem que devolve `-120` de todo mundo seria inventar um RSSI ativo. Da mesma
forma, `ponteUsb()` vem montada sobre `TransporteSerialUsb.NENHUM` até existir o adaptador do aparelho, e o
`testarPonteUsb` de hoje responde "sem porta serial neste aparelho" com o app contando visitas normalmente.
O contrato de `ler(byte[] destino)` que devolve **mais** bytes do que o pedido está fora do contrato e
continuou sem prova — o adaptador real chama `conn.read(destino, 0, destino.length, timeout)`, que respeita o
teto, mas isso é hipótese declarada, não medição.

**O que não foi provado aqui.** (i) **nenhum aparelho**: nenhum `UsbManager`, nenhum `PluginCall` real,
nenhum `INSERT`/`DELETE` que tenha saído do SQLite de bancada; (ii) **nenhuma medição de rua**: as faixas de
limiar, a janela de 30 s e o teto de 15 s de espera serial são números da casa, e a sonda nunca mediu a sala
de ninguém; (iii) as **regras novas ainda não estão no inventário** — `docs/03-inventario-regras-negocio.md`
termina em RN-110 e continua assim neste lote, porque entrar com RN-111 em diante exige recontar o "110
regras" de `docs/04:444` e `docs/06:29`/`:39`, acrescentar a linha na matriz de rastreabilidade (§14) e o
cenário canônico por regra (§15): pedido próprio, com dono e data; (iv) `BUILD.md` **não entra no commit**
deste lote: o arquivo carrega a passada `regua-p7b` (+17/−15) de outra frente, que a diretriz manda preservar
intacta, então a seção fica na árvore suja e o commit só de documento vem em pedido próprio.
**Vencido em 11/12/2026**: a ordem do dono desta rodada manda registrar D44/D45/D58 em arquivo
rastreado e consolidar a passada que estava na árvore, então `BUILD.md` entra no commit levando a
passada `regua-p7b` junto, preservada. Registro na seção 10.39.

### 10.39 Os sete achados do Eco Validator que só viviam em mensagem de commit (2026-12-11)

**Por que esta seção existe.** `git log --format='%h %B' origin/master..HEAD` devolve exatamente
sete identificadores, em dois commits: **D44, D45, D46, D58** em `df1eefb` e **D50, D51, D52** em
`b89373d` (a varredura `grep -oE '\bD[0-9]{1,2}\b' | sort -u` sobre a faixa não enviada fecha nesses
sete; não há D47, D48, D49 nem D53–D57 neste tronco). Antes desta seção, nenhum dos sete aparecia em
arquivo versionado nenhum — `grep -rn` por identificador em `BUILD.md`, `README.md` e `docs/` voltava
**0** ocorrências. Identificador que só mora no `git log` não é achado registrado: quem recupera a
trilha pelo arquivo não sabe o que já foi remediado, e a mesa de retomada passa a ler esta seção.

| Achado | Commit | O que estava errado | O que entrou | A prova que fecha |
| --- | --- | --- | --- | --- |
| **D44** | `df1eefb` | `VigiaDeRadios.vigiar()` era um degrau só: se o registro do receptor falasse, a semeadura do estado atual e o arquivo do disco iam junto no silêncio, e a pergunta de rádio que estourava exceção de permissão calava a vigia inteira | três degraus independentes e reentrantes (`vigiar()` → religar arquivo, semear estado, registrar receptor), cada pergunta de rádio devolvendo **três** respostas (ligado, desligado, sem resposta) em vez de exceção, com contador do silêncio: `sondasRecusadas`, `registrosRecusados`, `vigiando()` | `aparelho/VigiaDeRadios.java` (+134/−45), `aparelho/EcoAplicacao.java` (+5/−2); cartilha `OK (755 tests)` |
| **D45** | `df1eefb` | a tela negava o que não viu: "o Bluetooth não ficou desligado" saía para um período que o app acompanhou em parte, contando o silêncio como resultado | `EstadoDosRadios` marca `observacaoDesde()` **só** com anotação viva (restaurar do arquivo não jura pelo tempo em que o app esteve fechado), o plugin devolve `radioObservedFrom` e `radioFullyObserved`, e a escolha da frase saiu de `App.tsx` para `coverageState.radioNoteKey()` | `dominio/EstadoDosRadios.java:248`/`:259`, `services/coverageState.ts` (`radioNoteKey`), `tests/coverage-state.test.mjs` (caso novo, 6 frases distintas), `i18n/pt-BR.ts` (`chart.radio.semObservacao`) |
| **D46** | `df1eefb` | amostra sem medida de sinal virava número: `Leitura` carregava `int` e o `0` do SQLite lido por `inteiro()` significava "nenhuma medida" para quem só sabe ler dBm | `Leitura` passa a carregar `Integer` com `temSinal()`, `manual()` entrega ausência, a guarda de faixa só confere quem mediu, `ZonaConfig.classificar(null)` é `RUIDO`; `ProjetorBanco` escreve NULL em `transicao.rssi_ultimo` e **não** grava linha em `leitura` para amostra muda (a ausência fica contada em `totalDeLeiturasSemSinal()`); `RecomposerBanco` lê a coluna anulável com `inteiroOpcional` | cartilha nova `ProjetorBancoRadioCruTest` (4 casos) + casos em Regras, Recomposer, Avaliador, Sonda e MotorResidencia: **9 métodos a mais (746 → 755)** |
| **D50** | `b89373d` | o pacote web que o Android carregava era o anterior: a casca estava com `assets/public` defasado em relação a `ionic/dist` | `npm run build` + `cap sync android` — e a comparação volta a fechar no hash, não no blob (a pasta é ignorada pelo git) | re-medido 11/12/2026: `diff -rq dist android/app/src/main/assets/public` só com `cordova.js` e `cordova_plugins.js` a mais; entry `index-D2bUJABO.js` 458.596 B com sha256 `c5cb99ca4f48…d89bc1ff` **idêntico** nos dois lados |
| **D51** | `b89373d` | o aparelho já respondia cinco métodos de perfil e a página não chamava nenhum: a calibragem por fonte existia no domínio sem gesto na tela | folha "Perfil por fonte", a terceira tela do painel, com gravar (`setPerfis`), voltar ao padrão (`resetPerfil`), usar a sondagem guardada (`aplicarSugestao`), jogar a foto fora (`descartarSondagem`) e testar a ponte do cabo (`testarPonteUsb`, só na fonte usb); payload `perfis` consumido na ordem do aparelho | nenhum número de faixa escrito na interface (chão, teto e motivo vêm do aparelho) e calibrar não muda a contagem de hoje; `npm test` **95/95** |
| **D52** | `b89373d` | `janela_radio` crescia sem prazo e sem recorte: a reabertura do processo lia a tabela inteira | config `retencao_janelas_dias` (padrão da casa: 180) semeada junto das outras duas retenções, `purgarVencidas()` cortando a janela vencida e poupando a linha ainda aberta, e a leitura de reabertura passando pelo **mesmo** parser de dias — corte que apaga e corte que leem não podem divergir em silêncio | casos de retenção na cartilha de dados; esquema ainda em 12 tabelas (nada de tabela nova) |
| **D58** | `df1eefb` | o portão da camada de dados estava vermelho por contagem e não por regra: `ferramentas/ProvaCamadaDados.java:206` pinava **11** tabelas quando o esquema tem **12** desde `c50e921` (`janela_radio`), o que deixava a suíte inteira vermelha e cega para o resto | o pino sobe para 12, a seção passa a conferir que a janela de rádio fecha na mesma transação, e a alegação vencida de "11 tabelas" escrita dentro de `LinhaDeOperacao` é re-datada | `verificacoes: 108 \| falhas: 0` (`remessas ao sqlite3: 524`) — antes `101 / 1`; `validar-esquema.bat` em 33 provas, zero falhas |

**Os placares desta blindagem, reexecutados em 11/12/2026 na árvore de `df1eefb` + só documento.**
Corrida serial, depois do último toque de código; o que mudou depois disto foi `BUILD.md` (esta
seção e a linha 40) e o novo `GUARDRAILS.md`, e **nenhum instrumento lê os dois** — a única
ocorrência de `BUILD.md` em `ferramentas/` é um comentário em `ProvaCanalAtualizacao.java:1229`, e
`GUARDRAILS.md` não é citado por instrumento nenhum. Logs em `ferramentas\out\blindagem-11-12\`.

| Portão | Medido | Log, mtime e sha256 |
| --- | --- | --- |
| `ferramentas\rodar-testes-unitarios.bat` | `OK (755 tests)` em `Time: 8,072` → **PORTAO VERDE**, saída 0 | `unitarios.log`, 07:28:13, `06a59dd5dd6c` |
| `ferramentas\validar-esquema.bat` | **PORTÃO VERDE** — `33 provas no banco, zero falhas`, com `[ok] 12 tabelas criadas`, `[ok] 5 visoes de leitura criadas` e o cabeçalho `esquema v2 criado: 13 tabelas, 5 visoes, 15 indices` | `esquema.log`, 07:28:23, `53f0e9e618d3` |
| `ferramentas\validar-camada-dados.bat` | **PORTÃO VERDE** — `verificacoes: 108 \| falhas: 0`, `remessas ao sqlite3: 524 \| ordens escritas: 797` | `camada.log`, 07:29:14, `0c53c4ea41a9` |
| `npm test` (em `ionic/`) | `# tests 95 / # pass 95 / # fail 0 / # skipped 0`, saída 0 | `npm-test.log`, 07:29:28, `e1c01087e65a` |
| `npm run build` (`tsc --noEmit` + vite) | saída 0, `built in 3.20s`, entry `index-D2bUJABO.js` **458,60 kB** (teto da casa: 500 kB) | `npm-build.log`, 07:29:41, `fe4a38a70032` |
| `android\gradlew.bat unitTestCoverage` | `BUILD SUCCESSFUL in 57s`, 21 tarefas (6 executadas, 15 cacheadas); XML: **755 testes / 0 falhas / 0 erros / 0 pulos** em 52 classes; JaCoCo **LINE 5.824/6.691 = 87,04%**, **BRANCH 2.921/3.734 = 78,23%** | `gradle-root.log`, 07:31:25, `d5f625b11753` |

Duas coisas que esta corrida ensina e ficam escritas. **(1)** A paridade fecha dígito a dígito:
**755** na mesa (javac puro, sem Gradle) e **755** no Gradle do projeto `android/`, com **0 pulos**
dos dois lados — o `+1` de `ExampleUnitTest` é do projeto do Capacitor (`ionic/android`), não deste.
**(2)** O comando documentado na seção 2 como "rode da raiz do repositório" não vale para o wrapper:
executado da raiz ele responde `Could not determine the dependencies of task ':testDebugUnitTest'`
depois de reclamar da falta de `settings.gradle`, porque o `gradlew.bat` não troca de diretório —
roda-se de dentro de `android/`, com `JAVA_HOME` de JDK 17 e `ANDROID_HOME` do SDK (a máquina tem
17, 21 e 25 no PATH como 21, e o `unitTestCoverage` da casa é JDK 17).

**D58 e as alegações de "11 tabelas" que ficaram para trás.** A linha 40 desta seção 2 era uma
alegação viva sem data e foi corrigida no lugar, **neutra em linhas** (1 linha → 1 linha), porque os
ponteiros `arquivo:linha` que a casa cita por fora não podem mover. As alegações que continuam nos
registros datados **não** se reescrevem: `BUILD.md:1603` (cabeçalho de log de 30/11), `:3921` e
`:4021-4022` (as duas passagens que provaram o vermelho em árvore separada) são história e dizem o
que estava pinado na data em que foram medidas. Fora deste arquivo, ficam **declaradas e não tocadas**
— a cerca desta rodada nomeia `BUILD.md` e `GUARDRAILS.md` — : `docs/02-tecnico.md:185`
("Esquema v1: 11 tabelas, 5 visoes, 14 indices"), `docs/02-tecnico.md:1088` ("esperado: 11 tabelas /
5 visoes / 14 indices") e `docs/00-alinhamento-produto-e-arquitetura.md:2874` ("cobram as 11 tabelas
pelo nome"), que hoje são 12 tabelas, 5 visões e **15** índices. Alinhamento da lauda em `docs/` é
pedido próprio.

**O que continua sem prova, declarado antes de qualquer push.** (i) **`ionic/android` não configura**:
reproduzido nesta rodada às 07:31:51 (`cap-sync.log`, `5212594bbce3`) — `npx cap sync android` copia
os ativos de `dist` para `assets/public` (por isso a D50 fecha no hash) e morre em
`EBUSY: resource busy or locked, unlink ...capacitor-cordova-android-plugins\build\intermediates\
merged_res\release\mergeReleaseResources\drawable-hdpi-v4\abc_scrubber_control_to_pressed_mtrl_005.png`,
deixando a subpasta com **só** `build/` — sem `build.gradle` nem `cordova.variables.gradle`, o Gradle
do shell Capacitor nem começa. É handle de fora do repositório (OneDrive/IDE) em arquivo **ignorado**
pelo git; o conserto é regenerar a subpasta ou liberar o arquivo, e nada disto é defeito do lote. A
prova de compilação dos três arquivos Android-dependentes de D44/D45 (`VigiaDeRadios`, `EcoAplicacao`,
`EcoCoveragePlugin`) continua a sonda `javac` contra `android.jar` da API 35 descrita na mensagem de
`df1eefb`, agora somada ao Gradle verde do projeto `android/`. (ii) **Nenhum aparelho**: o ensaio
`1.0.5 → 1.0.6` e o roteiro `HF-01` a `HF-14` seguem abertos, e as janelas de rádio de D44/D45 só
foram vistas em cartilha e bancada. (iii) **Nada publicado**: sem etiqueta, sem release, sem canal, e
`origin/master` continua em `41da1aa` com 18 commits locais na frente.

**A cerca agora tem arquivo.** As proibições que a casa vinha repetindo em §6, §9 e nas ordens do dono
— não publicar sem pedido nominal, não tocar cofre de chaves, não invadir a vitrine nem a release —
estão reunidas em [`GUARDRAILS.md`](GUARDRAILS.md) (43 linhas, UTF-8 sem BOM), na raiz do
repositório, para que a fronteira se leia antes da primeira edição e não depois do primeiro susto.

### 10.40 A vigia de rádios ganha cartilha, e o "índice único" de `janela_radio` deixa de ser prometido (2026-12-11)

Ordem do dono nesta ronda: teste automatizado para o **D44**, alinhamento do índice de
`janela_radio` com o que o esquema realmente define, a linha em branco no fim de
`ProjetorRadios.java`, portões reexecutados e **um commit local** -- sem push, sem etiqueta, sem
manifesto, sem tocar `ionic/android` (a subpasta segue com o `build/` órfão do `EBUSY` de 10/12) e
sem cofre de chaves.

**O obstáculo, medido antes de escrever.** `aparelho/VigiaDeRadios.java` importa `android.bluetooth`,
`android.content`, `android.net.wifi` e `android.os`. A cartilha de mesa compila `dominio`, `dados`,
`atualizacao`, `comum` e quatro arquivos escolhidos de `aparelho` que não importam Android --
`FonteClientesWifi.java`, `FonteClientesWifiDoRegistro.java`, `EscutaDeAnuncios.java`,
`LeitorRedeLocal.java` (`rodar-testes-unitarios.bat:120`) -- e o vigia não está entre eles,
nem poderia estar sem SDK: não há Robolectric neste projeto. Acrescentar o arquivo à lista da
cartilha exigiria editar o `include` explícito de `ionic/android/app/build.gradle`, que é justamente
a pasta vedada nesta ordem. E copiar o corpo do vigia para um arquivo limpo, duplicando a regra,
deixaria de existir a coisa que se queria provar.

**A costura.** Os três degraus, a ordem entre eles, o que fazer quando um recusa e as três contas
saem para `dominio/RondaDosRadios.java`, que não importa Android: as perguntas do aparelho entram por
`Sonda`, o registro do aviso por `Campainha`, o arquivo por `Arquivo`, e o instante entra por
parâmetro -- o mesmo idioma de `EstadoDosRadios`, que recebe o relógio de fora pela mesma razão. O
vigia do celular vira o único adaptador (`SondaDoAparelho`, `CampainhaDoAparelho`,
`ArquivoDoAparelho`, `ReceptorDoAparelho`) e a API pública que `EcoAplicacao` e o plugin consomem
(`historico()`, `vigiar()`, `vigiando()` e os contadores) não mudou de nome nem de assinatura -- por
isso `ionic/android` não foi tocado, nem `EcoAplicacao.java`. Uma porta nova em `dominio/` entra
sozinha nos quatro instrumentos que globam o pacote -- cartilha, canal `[1/3]`, o `include` do app em
`ionic/android/app/build.gradle:69-70` e o glob de teste `:73` (por isso `RondaDosRadiosTest` também
aparece no `unitTestCoverage` do Gradle) -- então nenhum arquivo de projeto precisou de edição; uma
porta nova em `aparelho/` teria exigido, porque ali a lista é arquivo por arquivo (`:60-68`).

| arquivo | o que entrou | linhas |
| --- | --- | --- |
| `dominio/RondaDosRadios.java` | novo: os três degraus na ordem, as três respostas da sonda, as três contas, a campainha | 260 (arquivo novo) |
| `dominio/RondaDosRadiosTest.java` | novo: 19 casos JUnit 4, sem soquete e sem banco | 512 (arquivo novo) |
| `aparelho/VigiaDeRadios.java` | virou adaptador Android da ronda; API pública intacta; o `IntentFilter` nasceu dentro do `try` | +134/-161 |
| `dados/EsquemaBanco.java` | comentário de `consultaJanelasRadio` alinhado ao índice real | +3/-3 |
| `dados/ProjetorBanco.java` | comentário de `purgarVencidas` alinhado ao índice real | +2/-2 |
| `dados/ProjetorRadios.java` | linha em branco do fim removida; nenhum comportamento tocado | +0/-1 |
| `ferramentas/ProvaCamadaDados.java` | eco do mesmo mito na seção j, corrigido | +1/-1 |
| `ferramentas/prova-esquema.sql` | duas provas novas em §6 | +31/-0 |
| `ferramentas/validar-esquema.bat` | régua `ESPERADAS` de 33 para 35, senão o portão reclama | +1/-1 |

**O que os 19 casos pinam.** A ordem `arquivo -> semente -> campainha` lida no mesmo trilho; a janela
que atravessa a noite **não** reabre no relógio de hoje (o começo continua em ontem e
`observacaoDesde()` marca hoje -- é o caso que a ordem invertida quebraria); arquivo que estoura conta
uma falha de registro e não cala a semente nem a campainha; religar acontece uma vez por processo;
sonda que estoura conta duas recusas, abre janela nenhuma e soma entre passadas (2 depois 4); sonda
que responde `null` conta **zero** e não abre janela, porque "não sei" não é "desligado"; campainha
que estoura e campainha que devolve `false` contam igual e são tentadas de novo; aceito uma vez, o
registro não se repete; o alarme entregue à campainha roteia para o histórico desta ronda; o aviso
re-pergunta só o rádio que se mexeu; rádio desconhecido não pergunta nada; relógio para trás perde a
transição em silêncio sem virar falha; instante impossível vira conta e não exceção no toque do
lojista; construtor sem porta recusa com nome; `SEM_ARQUIVO` semeia sem contar falha; o histórico é
um objeto só.

**O índice: o que foi medido.** A tabela nasce em `EsquemaBanco.TABELA_JANELA_RADIO` sem `UNIQUE`
algum, e o único índice declarado para ela é `idx_janela_radio_onde ON janela_radio(radio,
inicio_em)` -- **comum**. Duas frases prometiam o contrário: `EsquemaBanco.java:555` dizia "o indice
unico da tabela recusa o INSERT" e `ProjetorBanco.java:661` dizia "segunda linha aberta, que o indice
unico recusa" (números do `HEAD ddeb908`, que são os mesmos na árvore atual). As duas foram reescritas
com a consequência real, que é outra e está em `ProjetorRadios`: a linha aberta vive na memória do
projector como `radio -> id`; se o recorte de reabertura não trouxer aquela linha, o fechamento cai em
`linhaAberta.remove(...) == null` -> `recusas++` (`dados/ProjetorRadios.java:105-107`), e o `INSERT` do
flap seguinte abre uma **segunda** linha (`dados/ProjetorRadios.java:92-99`). O trecho sai partido no
relatório e a primeira nunca fecha. Nada no banco impede isso -- e é por
isso que o recorte `(inicio_em >= corte OR fim_em IS NULL)` é a guarda, não detalhe. O eco em
`ProvaCamadaDados.java:776` não citava índice, só descrevia o flap, e passou a dizer por que perder a
linha importa: tira do projector a única linha que ele teria para fechar. As duas provas novas de §6
registram exatamente isto: nenhum índice de `janela_radio` tem `UNIQUE` no DDL, e duas linhas abertas do
mesmo rádio são aceitas pelo SQLite. A régua do `.bat` subiu de 33 para 35 com elas.

**Decisão que fica com o dono (nomeada, não tomada aqui).** Transformar a regra de memória em regra de
banco exigiria índice único parcial -- `CREATE UNIQUE INDEX ... ON janela_radio(radio) WHERE
fim_em IS NULL`. Não foi feito nesta ronda por três motivos medidos no fonte: (a) um aparelho que já
tenha duas linhas abertas do mesmo rádio -- o caso que a prova acima acabou de demonstrar ser possível
-- recusaria a criação do índice; (b) `EcoBanco.onUpgrade` não deixa ordem recusada virar exceção: a
falha entra em `falhaDeSubida()` e a abertura segue, então o índice simplesmente **não existiria**
justamente no aparelho que mais precisava dele, com um diagnóstico no lugar da garantia; (c)
`SubidaDeEsquema.idempotente` só reconhece `CREATE TABLE`, `CREATE INDEX`, `CREATE VIEW` e `CREATE TRIGGER`
-- `CREATE UNIQUE INDEX` passa reto (`SubidaDeEsquema.java:59-73`), e como `ordensPara` repete
`todasAsOrdens()` inteiras em cada subida futura, a ordem falharia em todas elas e poluiria o
diagnóstico de forma permanente. Além disso, `EsquemaBanco.insertJanelaRadio` é `INSERT` cru e
`EcoBanco.inserir` é `compileStatement(...).executeInsert()` (0 tratamento de recusa, `EcoBanco.java:220`),
então a barreira de disco subiria como exceção dentro de `janelaAberta()`: ela seria pega pelo
`registrar` da ronda e viraria conta perdida em `falhasDeRegistro`, não linha fechada na hora certa. Se
a unicidade de disco for desejada, a ordem é: migração que fecha as duplicatas, depois `CREATE UNIQUE
INDEX` com a forma idempotente somada em `SubidaDeEsquema`, depois o `INSERT` deixa de ser cru --
pedido próprio. `VERSAO` do esquema continua **2** nesta ronda: nenhum arquivo `.sql` de migração foi
inventado.

**Portões reexecutados na árvore congelada.** A ordem medida, por relógio do disco: congelado dos 9
arquivos de código às 08:34:03 (`ferramentas/out/gate-i-11-12/congelado-9codigo.sha256`), com
`sha256sum -c` batendo antes e depois de cada corrida, e os logs na mesma pasta. Depois do congelado,
uma única linha mudou de bytes -- o comentário de `ferramentas/prova-esquema.sql` corrigido às
08:39:24, quando eu li `insertJanelaRadio` e vi que a recusa do disco não passa pelo `id < 0`. Como
esse arquivo é lido só pelo `validar-esquema.bat` (0 ocorrências nos outros `.bat`), o portão afetado
foi reexecutado às 08:39:35, já com as bytes atuais; os demais seis portões mediram exatamente o que
está no disco. Recongelar com os 10 arquivos (os 9 de código + este `BUILD.md`) deu 9 `IDENTICO` e 1
`MOVEU`, e o `MOVEU` é o próprio `BUILD.md` -- ou seja, depois do último portão nenhum código mudou, e
a régua do placar continua sendo a lista, não um glob.

| instrumento | medido agora (11/12/2026) | controle (§10.39, 07:31 desta manhã) |
| --- | --- | --- |
| `rodar-testes-unitarios.bat` | `OK (774 tests)` em 8,513 s -- PORTAO VERDE | `OK (755 tests)` |
| `validar-esquema.bat` | **35 provas no banco, zero falhas** | 33 provas, zero falhas |
| `validar-camada-dados.bat` | `remessas ao sqlite3: 524 \| ordens escritas: 797` e `verificacoes: 108 \| falhas: 0` | idêntico: 108/0 com 524 remessas |
| `validar-canal-atualizacao.bat` | 232 verificações em 6 blocos (30/147/26/9/10/10), zero falhas, e `[ok] todo arquivo de aparelho\ compila contra o SDK` (android-36) | sem controle: não há `canal.log` em `blindagem-11-12/` |
| `npm test` (em `ionic/`) | `# tests 95`, `# pass 95`, `# fail 0` | 95/95 |
| `npm run build` (em `ionic/`) | `tsc --noEmit` limpo e `built in 3.98s` | verde |
| Gradle `unitTestCoverage` (em `android/`) | `BUILD SUCCESSFUL in 28s`; 774 testes, 0 falhas, 0 erros, 0 pulados em **53** classes; LINE **5.900/6.766 = 87,20%**, BRANCH **2.944/3.758 = 78,34%**, INSTRUCTION **31.517/37.233 = 84,65%**, CLASS 176/180 | `BUILD SUCCESSFUL in 57s`, 755 testes em 52 classes; LINE **5.824/6.691 = 87,04%**, BRANCH **2.921/3.734 = 78,23%** (`blindagem-11-12/gradle-root.log`, 07:31:25) |

**Por que o controle é comparável.** O §10.39 foi medido às 07:31 com o código de `df1eefb`, e o
`ddeb908` que veio depois é **só doc** (`BUILD.md` + `GUARDRAILS.md`, 0 linhas de `.java`) -- então o
código do controle e o do `HEAD~1` desta ronda são os mesmos bytes, e a diferença de placar é desta
ronda. Comparando os dois XMLs do JaCoCo: linhas totais 6.691 -> 6.766 (+75, que é o domínio novo) e
linhas cobertas 5.824 -> 5.900 (+76) -- uma linha que antes ficava descoberta passou a coberta, e o
percentual subiu 87,04% para 87,20% em vez de cair pelo código novo.

**Prova de que o placar é destas bytes.** Dos 10 arquivos do lote congelado, 9 entraram no commit com
o mesmo SHA-256 do congelado. O décimo é `ferramentas/validar-esquema.bat`, que a casa guarda com
`core.autocrlf=true` e sem `.gitattributes`: a árvore tem 140 `CR`, o blob do commit tem zero -- e o
blob do **pai** também tinha zero, ou seja, é a convenção do repositório, não um toque desta ronda.
Recontado sem o `CR`, o hash do blob bate com o do congelado, e a diferença substantiva para o pai é
**uma** linha, `ESPERADAS=33` -> `ESPERADAS=35`, com os 5.114 bytes iguais nos dois lados.

**Lacunas nomeadas, não varridas para dentro do placar.**

- **O adaptador Android é provado só compilando.** A cartilha não vê `VigiaDeRadios`, e o passo
  `[2/3]` do canal confirma que todo `aparelho/` compila contra `android-36`; o comportamento de
  `registerReceiver` com `RECEIVER_EXPORTED`, do `getState()` real e do `BLUETOOTH_CONNECT` negado
  continuam sendo bancada com aparelho físico (#171), não cartilha de mesa.
- **Os cinco contadores da vigia não têm consumidor.** `sondasRecusadas()`, `registrosRecusados()`,
  `falhasDeRegistro()`, `escritas()` e `recusas()` aparecem no fonte principal apenas nas próprias
  linhas que os delegam (0 chamadores em `android/src/main` e `ionic/android/app/src/main`): o
  silêncio é contado e ninguém o mostra. Publicá-los no `payload` do plugin é edição em
  `ionic/android`, vedada nesta ordem -- fica como pedido próprio.
- **`cap sync android` não foi reexecutado.** O `EBUSY` de 10/12 continua, a subpasta segue só com
  `build/`, e nenhuma janela foi fechada à força.
- **Acento antigo em `.java`.** `EsquemaBanco.java` tem 10 bytes não-ASCII (linhas 16, 22, 139 e
  574), já presentes no `HEAD` -- pré-existentes, fora do recorte desta ronda, deixados como estão
  para o diff não carregar o que não foi pedido. Os arquivos novos e as linhas desta ronda são ASCII
  por byte.

**Lição de instrumento.** A régua de contagem do `validar-esquema.bat` fez o que ela existe para
fazer: com duas provas novas no `.sql` e `ESPERADAS` ainda em 33, o portão fecha vermelho por
divergência antes de deixar número passar por aprovação. Somar um na régua é parte da prova, não
burocracia depois dela.

### 10.41 A trava no disco: `janela_radio` recusa a segunda abertura, e a loja que veio da v2 não perde nada (2026-12-11)

A §10.40 nomeou a decisão e três obstáculos medidos: (a) aparelho com duas aberturas antigas
recusaria a criação do índice; (b) `onUpgrade` transforma ordem recusada em diagnóstico, não em
exceção, então o índice simplesmente não existiria no aparelho que mais precisava dele; (c)
`SubidaDeEsquema.idempotente` não reconhecia `CREATE UNIQUE INDEX` e a ordem falharia em toda subida
futura. Esta ronda ataca os três na ordem da §10.40 -- saneamento, forma idempotente, escrita que
trata a recusa -- e sobe `VERSAO` de 2 para **3**. Nenhum arquivo `.sql` de migração foi inventado:
as ordens continuam sendo as de `EsquemaBanco`.

**O DDL.** A regra de memória vira regra de banco com um índice **parcial**, não com `UNIQUE` na
coluna -- várias janelas fechadas do mesmo rádio continuam convivendo, e o `CHECK (fim_em IS NULL OR
fim_em >= inicio_em)` da tabela não mudou:

```
CREATE UNIQUE INDEX idx_janela_radio_aberta ON janela_radio(radio) WHERE fim_em IS NULL
```

Em `EsquemaBanco`, a ordem vive em `INDICE_JANELA_ABERTA`, declarada sem `IF NOT EXISTS` como os
outros 15 índices, e `todasAsOrdens()` a acrescenta logo depois do laço de `INDICES`. As ordens
antigas de DDL e semeadura não foram tocadas. Os três comentários que prometiam outra coisa agora
dizem a verdade: `insertJanelaRadio` nomeia a recusa e quem a recebe (`ProjetorRadios`),
`consultaJanelasRadio` separa a trava de disco da memória do projector, e a purga de
`ProjetorBanco` registra que ela nunca toca janela aberta -- é o que impede a corrida entre purgar e
fechar.

**O saneamento que destrava a v2.** `FECHAR_DUPLICATAS_ABERTAS` é um único `UPDATE` que fecha toda
janela aberta que tem outra do mesmo rádio começando depois (ou no mesmo instante com `id` maior),
no exato instante em que a seguinte começou:

```
UPDATE janela_radio SET fim_em = (SELECT MIN(seguinte.inicio_em) FROM janela_radio seguinte
  WHERE seguinte.radio = janela_radio.radio AND (seguinte.inicio_em > janela_radio.inicio_em
  OR (seguinte.inicio_em = janela_radio.inicio_em AND seguinte.id > janela_radio.id)))
WHERE fim_em IS NULL AND EXISTS (SELECT 1 FROM janela_radio seguinte
  WHERE seguinte.radio = janela_radio.radio AND (seguinte.inicio_em > janela_radio.inicio_em
  OR (seguinte.inicio_em = janela_radio.inicio_em AND seguinte.id > janela_radio.id)))
```

A subconsulta lê só `inicio_em` e `id`, nunca `fim_em`, então o resultado é o mesmo qualquer que
seja a ordem em que o SQLite visite as linhas: numa cadeia de três abertas, a de 3 min fecha em 4 e a
de 4 fecha em 5, sem sobreposição e sem fechar em 3. Só janela aberta entra no `WHERE`, então
histórico fechado nunca é reescrito, e a única escrita da subida é este `UPDATE` -- nada de `DROP`,
`DELETE` ou `INSERT`.

**A migração.** `SubidaDeEsquema.idempotente` ganhou o ramo de `CREATE UNIQUE INDEX` (insere
`IF NOT EXISTS` quando falta, devolve como está quando já tem), e `ordensPara` insere o saneamento
**imediatamente antes da trava** quando `antigo < 3 && novo >= 3` -- depois do `CREATE TABLE`, porque
o aparelho da v1 que sobe direto para a v3 precisa da tabela criada para o `UPDATE` ter alvo, e antes
do índice, porque o índice recusaria as duplicatas que o `UPDATE` acabou de fechar. v1→v2 não
recebe o passo: `novo = 2` não satisfaz `novo >= 3`. `EcoBanco.onUpgrade` não mudou: cada ordem
segue em `try/catch` próprio, falha vira linha em `falhaDeSubida` e o app não cai em ciclo -- o que
mudou é que a ordem sujeita a falhar (o índice) agora encontra o disco arrumado na mesma passada.

**A escrita que encontra a trava.** O único escritor de `janela_radio` é `ProjetorRadios`.
`janelaAberta` faz o `INSERT`; se o disco recusar (aparelho sem o saneamento, projector que não
releu o arquivo), ele fecha a janela órfã daquele rádio **no instante em que a nova começou** com
`fecharJanelaAbertaDoRadio(radio, inicioMs)`, conta em `escritas++` e tenta uma vez só -- recusa de
disco não melhora repetindo. Deu certo: `aberturasRecuperadas++` e o mapa `radio -> id` aponta a
linha nova. Recusou de novo: `aberturasTravadas++` e o mapa **não muda** -- a memória e o arquivo
continuam contando a mesma história, o rádio fica sem linha daquele trecho e a tela de suporte pode
nomear; nada vira exceção engolida. `id < 0` segue contando `recusas`. `VigiaDeRadios` expõe
`aberturasRecuperadas()` e `aberturasTravadas()` com o mesmo padrão null-safe dos vizinhos.

| arquivo | o que entrou | linhas |
| --- | --- | --- |
| `dados/EsquemaBanco.java` | `VERSAO` 3; a trava parcial, o saneamento e `fecharJanelaAbertaDoRadio`; comentários alinhados | +68/-4 |
| `dados/SubidaDeEsquema.java` | `CREATE UNIQUE INDEX` idempotente; saneamento antes da trava em `antigo < 3`; javadoc | +32/-12 |
| `dados/ProjetorRadios.java` | recusa do disco fecha a linha velha e retenta uma vez; contadores; javadoc | +43/-2 |
| `dados/ProjetorBanco.java` | comentário da purga: nunca toca janela aberta | +3/-2 |
| `aparelho/EcoBanco.java` | javadoc do `onUpgrade` e da classe: saneamento da v3 antes da trava | +6/-5 |
| `aparelho/VigiaDeRadios.java` | acessores `aberturasRecuperadas()` e `aberturasTravadas()` | +10/-0 |
| `aparelho/EcoBancoInstrumentadoTest.java` | espera de esquema atual (v3) e a trava na lista de índices | +6/-4 |
| `dados/ProjetorRadiosTest.java` | 3 casos novos e o dublê que recusa o `INSERT` | +71/-0 |
| `dados/SubidaDeEsquemaTest.java` | 4 casos novos; o caso da lista agora pina o único `UPDATE` | +71/-0 |
| `ferramentas/ProvaCamadaDados.java` | seção 15 `subidaDaTrava()` contra SQLite de arquivo | +89/-0 |
| `ferramentas/prova-esquema.sql` | quatro provas da trava no lugar das duas antigas | +44/-26 |
| `ferramentas/validar-esquema.bat` | `ESPERADAS` 35 -> 37 e o comentário do aviso generalizado | +5/-4 |

**As provas.** No `prova-esquema.sql`, quatro leituras contra o SQLite real: (1) o índice existe e o
`sql` carrega `WHERE fim_em IS NULL`; (2) `INSERT` cru de segunda abertura do WIFI é recusado --
segue uma aberta e nenhuma linha no instante tentado; (3) duas janelas fechadas do WIFI convivem;
(4) a virada fechar-e-abrir do projector (`UPDATE ... WHERE radio = 'WIFI' AND fim_em IS NULL` e o
`INSERT` da nova no mesmo instante) é aceita. A régua subiu de 35 para **37**. Em
`ProjetorRadiosTest`, três casos: a recusa fecha a linha velha no instante da nova, retenta e fecha
depois por `WHERE id = 1` (`escritas 2`, `recuperadas 1`); recusa dupla vira `travadas 1` com
`escritas` parado em 1, fechamento seguinte cai em `recusas` e nenhum `SQL` com `WHERE id` é
escrito; a recusa de um rádio não derruba o livro do outro. Em `SubidaDeEsquemaTest`, quatro casos e
um endurecido: a lista da subida tem exatamente **uma** ordem que não é `CREATE`, ela começa
`UPDATE JANELA_RADIO ` e contém `WHERE FIM_EM IS NULL`; a trava sobe com guarda, idempotente duas
vezes e com a cláusula parcial; a subida para a v3 insere o saneamento **uma** vez, depois da
tabela e antes do índice, com `todasAsOrdens().length + 1` ordens e `VERSAO == 3`; o aparelho da v1
que sobe direto para a v3 mantém essa posição; uma versão seguinte (3→4) não repete o saneamento. Em
`ProvaCamadaDados`, a seção 15 usa SQLite de arquivo: `DROP INDEX`, semeadura de uma fechada e três
abertas do BLUETOOTH, `ordensPara(2, 3)` pelo `ExecutorSqlite3` real e a conferência de que nenhuma
linha se perdeu, sobrou uma aberta do rádio (a mais nova), as duas velhas fecharam no início da
seguinte, o histórico fechado está intacto, o índice parcial existe, a segunda abertura em T0+6 é
recusada (`UNIQUE constraint failed: janela_radio.radio (19) (codigo 1)`) e rodar a subida de novo
não muda linha -- 8 verificações novas, de 108 para **116**.

**Placar dos portões, na árvore congelada.** Os 12 arquivos de código foram congelados às 09:08:50 em
`ferramentas/out/gate-h-11-12/congelado-12codigo.sha256`; os sete portões rodaram entre 09:09:12 e
09:12:17 com `sha256sum -c` batendo 12/12 logo antes desta escrita, e os logs estão na mesma pasta.
O Gradle rodou com `--rerun-tasks` (21 de 21 tarefas executadas), e o `androidTest` alterado, que
não entra no `unitTestCoverage`, foi compilado à parte (`compileDebugAndroidTestJavaWithJavac`, 1
tarefa executada).

| instrumento | medido agora (11/12/2026, 09:08-09:12) | controle (§10.40, 08:34-08:39) |
| --- | --- | --- |
| `rodar-testes-unitarios.bat` | `OK (781 tests)` em 8,268 s -- PORTAO VERDE | `OK (774 tests)` em 8,513 s |
| `validar-esquema.bat` | **37 provas no banco, zero falhas** | 35 provas, zero falhas |
| `validar-camada-dados.bat` | `remessas ao sqlite3: 545 \| ordens escritas: 892` e `verificacoes: 116 \| falhas: 0` | `524 \| 797` e `108 \| 0` |
| `validar-canal-atualizacao.bat` | 232 verificações em 6 blocos (30/147/26/9/10/10), zero falhas, e `[ok] todo arquivo de aparelho\ compila contra o SDK` | idêntico: 232 em 30/147/26/9/10/10 |
| `npm test` (em `ionic/`) | `# tests 95`, `# pass 95`, `# fail 0` | 95/95 |
| `npm run build` (em `ionic/`) | `tsc --noEmit` limpo e `built in 3.82s` | verde, 3.98s |
| Gradle `unitTestCoverage` (em `android/`) | `BUILD SUCCESSFUL in 26s`; 781 testes, 0 falhas, 0 erros, 0 pulados em **53** classes; LINE **5.925/6.791 = 87,25%**, BRANCH **2.959/3.770 = 78,49%**, INSTRUCTION **31.630/37.346 = 84,69%**, CLASS 176/180 | `BUILD SUCCESSFUL in 28s`, 774 em 53 classes; LINE **5.900/6.766 = 87,20%**, BRANCH **2.944/3.758 = 78,34%**, INSTRUCTION **31.517/37.233 = 84,65%** |

**Por que o controle é comparável.** A §10.40 foi medida hoje de manhã nesta mesma árvore, no mesmo
`HEAD 253db41` -- o controle e esta ronda partem dos mesmos bytes de código, e a diferença de placar
é desta ronda. O número de classes de teste não mudou (53): os **+7** testes são os 4 de
`SubidaDeEsquemaTest` e os 3 de `ProjetorRadiosTest`, acrescentados a arquivos existentes. No
JaCoCo, as linhas totais subiram 25 (6.766 -> 6.791) e o numerador subiu os mesmos 25 -- as linhas
novas nasceram cobertas e o `missed` de linha ficou parado em 866, por isso o percentual subiu em
vez de cair. Em branch, o total subiu 12 (3.758 -> 3.770), o coberto subiu 15 e o `missed` caiu de
814 para 811; em instrução o `missed` ficou parado em 5.716 com +113 cobertas.

**Prova de que o placar é destas bytes.** Depois do `git add`, 11 dos 12 blobs no índice têm SHA-256
idêntico ao do congelado. O 12º é `ferramentas/validar-esquema.bat`: a árvore o guarda com 141
`CRLF` e a casa armazena sem `CR` (`core.autocrlf=true`, sem `.gitattributes`); tirado o `\r`, o
hash bate com o do congelado, e o blob do **pai** também tem zero `CR` -- convenção do repositório,
não toque desta ronda. A diferença substantiva para o pai é **+5/-4** na régua e no comentário do
aviso, com o resto dos bytes igual.

**Lacunas nomeadas, não varridas para dentro do placar.**

- **O caso instrumentado novo é provado só compilando.** `EcoBancoInstrumentadoTest` não roda sem
  aparelho (#171); nesta bancada ele compilou contra `android-36` no task acima, e a asserção de que
  `idx_janela_radio_aberta` aparece em `sqlite_master` espera o celular físico.
- **Os dois contadores novos não têm consumidor.** `aberturasRecuperadas()` e
  `aberturasTravadas()` aparecem no fonte principal só nas próprias linhas que os delegam; levá-los
  ao `payload` do plugin é edição em `ionic/android`, vedada nesta ordem -- pedido próprio, como os
  cinco da §10.40.
- **Acento antigo em `.java`, de novo.** `EsquemaBanco.java` continua com os 10 bytes não-ASCII
  pré-existentes (linhas 16, 22, 139 e 574), fora do recorte; as linhas desta ronda são ASCII por
  byte.
- **A tabela de instrumentos do topo deste arquivo é fotografia datada.** As linhas do JUnit (380),
  do Gradle (380 testes, 80,47%) e do esquema (33 provas, 07:28) não foram reescritas -- a régua
  viva desta ronda é a tabela da §10.41, e atualizar as linhas do topo é pedido próprio para não
  misturar fotos de datas diferentes.

**Lição de instrumento.** O `validar-canal-atualizacao.bat` lê `docs/index.html` e
`android/.../ChaveDoCanal.java` por caminho relativo à **raiz** do repositório: chamado de dentro de
`ferramentas/`, o bloco `[3/3]` deu 21 falhas falsas ("docs/index.html tem 0 caracteres") e parou.
O vermelho era do meu jeito de chamar, não do produto -- reexecutado da raiz, voltou 232/0 nos
mesmos 6 blocos do controle. E a régua do `validar-esquema.bat` repetiu o papel da §10.40: prova
nova no `.sql` com `ESPERADAS` velho é portão vermelho, e somar na régua (35 -> 37) é parte da
prova.

### 10.42 O saramento também pode falhar fechando, e o mapa só guarda id de linha aberta (2026-12-11)

Ordem do dono nesta ronda: `D61` (a recusa do fechamento forçado no `ProjetorRadios`), `D62`
(semântica inequívoca dos contadores) e o alinhamento das contagens de esquema em `docs/02` e
`docs/00` ao **v3** -- 12 tabelas de negócio (+ `sqlite_sequence` no arquivo de bancada), 5 visões e
16 índices, incluindo o único parcial `idx_janela_radio_aberta`. Sem push, sem etiqueta, sem tocar
`ionic/android`.

**O `D61`, medido no fonte.** A §10.41 deixou `janelaAberta` capturando a recusa do `INSERT` e
chamando o fechamento da linha velha, mas o `exec.executar(fecharJanelaAbertaDoRadio(...))` ficava
fora de qualquer `try`: se o próprio `UPDATE` fosse recusado -- o caso concreto é o `CHECK (fim_em >=
inicio_em)` disparando quando o relógio do aparelho recuou entre processos, e o fechamento chega com
um instante anterior ao `inicio_em` da linha órfã -- a exceção subia por dentro de
`EstadoDosRadios.registrar` e virava falha de registro da ronda, sem contador e sem arrumação. Duas
correções, cada uma com sua consequência:

- **fechamento recusado:** a exceção é capturada; a janela velha segue aberta no disco, o mapa
  **não muda** (ele continua apontando a linha que o arquivo também mantém aberta) e a abertura entra
  em `aberturasTravadas`. Nada de escrita contada: ordem recusada não é escrita.
- **fechamento vence e a abertura nova recusa:** aqui o mapa ficava dessincronizado -- apontava um id
  que o `UPDATE` por rádio tinha acabado de fechar. O fechamento seguinte daquela janela usaria esse
  id e **reescreveria o `fim_em` de uma linha já fechada**, esticando o trecho antigo por cima dos
  seguintes. Agora o id velho sai do mapa (`linhaAberta.remove`) antes de contar `aberturasTravadas`:
  no disco não há janela aberta daquele rádio, e o fechamento seguinte cai em `recusas` em vez de
  escrever por id órfão.

**O `D62`: o que cada contador quer dizer.** Os quatro passaram a ter Javadoc próprio, sem
sobreposição:

| contador | conta | não conta |
| --- | --- | --- |
| `escritas()` | ordens de escrita que o disco aceitou: abertura, fechamento e o fechamento do saramento | linha afetada (UPDATE de zero linhas conta) nem tentativa recusada |
| `recusas()` | eventos que o projector deixou de gravar sem retentativa: rádio desconhecido no arquivo, abertura sem rowid, fechamento sem linha na memória | a recusa da trava, que tem contador próprio |
| `aberturasRecuperadas()` | aberturas que a trava recusou e o saramento resolveu (fechou a velha e abriu a nova); cada uma soma 2 em `escritas()` | abertura que só fechou |
| `aberturasTravadas()` | aberturas que o saramento não resolveu, por inteiro ou em parte: fechamento recusado, ou fechamento venceu e abertura não | escrita vencida, que seria mentira |

O Javadoc de `aberturasTravadas()` registra também que **nenhum dos quatro viaja hoje no payload da
tela**: expô-los é edição em `ionic/android`, frente separada (vedada por `EBUSY` nesta ronda); até
lá, quem lê é a cartilha e o suporte.

**Os testes novos.** Dois casos em `ProjetorRadiosTest`, com um dublê que recusa o `UPDATE` de
saramento (`fechamentoDoSaramentoRecusado`, lançando a mensagem do `CHECK`): o primeiro restaura uma
janela aberta (id 5), recusa o `INSERT` e o fechamento, e prova que a tentativa de fechar foi feita,
que nada virou escrita, que `travadas` é 1 e que o fechamento seguinte vai **na linha 5** -- o mapa
ficou onde o arquivo ficou; o segundo recusa os dois `INSERT` e deixa o fechamento vencer, e prova
que o fechamento seguinte **não** usa `WHERE id` (o id velho foi solto em vez de reescrever linha já
fechada) e cai em `recusas`. 783 testes na cartilha = 781 + 2.

**As linhas de `docs/`.** Três referências vivas foram atualizadas; registros datados ficaram
intactos. Em `docs/02-tecnico.md`, a linha do quadro de persistência virou "Esquema v3: 12 tabelas de
negócio ..., 5 visões e 16 índices -- 15 comuns e o único parcial `idx_janela_radio_aberta`"
(`:185`), e o roteiro da seção 8 passou a esperar v3, com a quarta contagem `CREATE UNIQUE INDEX`
acrescentada e a nota de que a contagem crua de `CREATE TABLE` imprime 13 porque um Javadoc cita
`CREATE TABLE IF NOT EXISTS` (`:1088-1094`). Em `docs/00`, a seção 7 virou "Doze tabelas
(`EsquemaBanco`, v3 ...)" com `janela_radio` na lista e a linha dos dezesseis índices nomeando o
parcial (`:307-320`). O que ficou como estava: a leitura de AVD de 30/11 em `docs/02:186`, a seção
9.2 (escrita em 28/11), as tabelas de ondas e os vereditos V-72/V-74/V-78 em `docs/00` -- todos são
fotografias datadas, e reescrevê-las trocaria o registro pelo número novo.

**Placar dos portões, na árvore congelada.** Os dois arquivos de código foram congelados às 09:46:48
(`ferramentas/out/gate-i-11-12/congelado-codigo.sha256`); os sete portões rodaram entre 09:47:07 e
09:49:15 com `sha256sum -c` batendo 2/2 logo antes desta escrita, e os logs estão na mesma pasta. O
Gradle rodou com `--rerun-tasks` (21 de 21 tarefas executadas).

| instrumento | medido agora (11/12/2026, 09:46-09:49) | controle (§10.41, 09:08-09:12) |
| --- | --- | --- |
| `rodar-testes-unitarios.bat` | `OK (783 tests)` -- PORTAO VERDE | `OK (781 tests)` em 8,268 s |
| `validar-esquema.bat` | **37 provas, zero falhas**; `esquema v3 criado: 13 tabelas, 5 visoes, 16 indices` | 37 provas |
| `validar-camada-dados.bat` | `remessas ao sqlite3: 545 \| ordens escritas: 892`; `verificacoes: 116 \| falhas: 0` | idêntico 545/892 e 116/0 |
| `validar-canal-atualizacao.bat` | 232 em 6 blocos (30/147/26/9/10/10), zero falhas | idêntico |
| `npm test` / `npm run build` (em `ionic/`) | 95/95/0; `built in 3.42s` | 95/95; 3.82s |
| Gradle `unitTestCoverage` (em `android/`) | `BUILD SUCCESSFUL in 28s`; 783 testes, 0 falhas, 0 pulos em **53** classes; LINE **5.930/6.796 = 87,26%**, BRANCH **2.959/3.770 = 78,49%**, INSTRUCTION **31.645/37.361 = 84,70%**, CLASS 176/180 | 781 em 53; LINE 5.925/6.791 = 87,25%; BRANCH 2.959/3.770 = 78,49%; INSTRUCTION 31.630/37.346 = 84,69% |

**Por que o controle é comparável.** Mesma árvore, mesmo `HEAD 9c07cc0`; os +2 testes são os dois
casos novos e as +5 linhas de JaCoCo são o `catch` e o `remove` do `janelaAberta`, todas cobertas
(`missed` de linha parado em 866). Branch não mudou de total nem de coberto -- o caminho novo não
acrescentou condição.

**Lacunas nomeadas, não varridas para dentro do placar.**

- **Os contadores continuam sem payload.** Os quatro seguem só na cartilha e no suporte; publicá-los
  é edição em `ionic/android`, como registra o Javadoc.
- **`EcoBancoInstrumentadoTest` não foi tocado nesta ronda**, e continua provado só compilando -- a
  execução espera aparelho (#171).
- **A tabela de instrumentos do topo do arquivo continua fotografia datada** (JUnit 380, Gradle 380,
  esquema 33), como a §10.41 registrou; a régua viva desta ronda é a tabela acima.

### 10.43 A guarda de rede da RN-007: o fluxo local nao importa internet, e isso roda em todo portao (2026-12-11)

Ordem do dono nesta ronda: "siga para a proxima rodada de evolucao rumo ao marco de 30/12/2026,
respeitando o GUARDRAILS.md, sem push nem tags e com 1 commit local". O item nao veio numerado; a
rodada escolhida e a pendencia 4 de `docs/04` -- "tornar repetivel a prova da operacao sem
internet" -- cujo remedio o proprio inventario (`docs/03`, lacuna da RN-007) ja nomeava: "adicionar
uma guarda de arquitetura contra dependencias de rede no fluxo operacional".

**O que a arvore media antes da guarda, em 11/12/2026.** Censo do codigo principal
(`android/src/main/java/br/com/caracore/eco`): **110** fontes -- `dominio` 63, `dados` 6,
`aparelho` 21, `atualizacao` 17, `comum` 3. Destas, **so quatro** importam `java.net`:
`aparelho/EscutaAnunciosMulticast.java` (DatagramPacket, InetAddress, MulticastSocket,
NetworkInterface, SocketException, SocketTimeoutException), `aparelho/LeitorRedeLocal.java`
(InetAddress, NetworkInterface), `atualizacao/ClienteDeCanal.java` (HttpURLConnection, URI,
URISyntaxException, URL) e `atualizacao/ManifestoEco.java` (URI, URISyntaxException). Zero
ocorrencias de `okhttp`, `retrofit`, `java.net.http` e `javax.net`. Ou seja: a conta (`dominio`) e a
persistencia (`dados`) nao tocam rede nenhuma, os dois de `aparelho` usam so a rede local (mDNS e
interfaces) e os dois de `atualizacao` sao o canal opcional (RN-008).

**A guarda.** `android/src/test/java/br/com/caracore/eco/comum/GuardaDeRedeDoFluxoLocalTest.java`
(4 casos, sem Android e sem aparelho):

| caso | o que ele morde |
| --- | --- |
| `oFluxoDeContagemEDadosNaoImportaRedeNenhuma` | qualquer `java.net` em `dominio/` ou `dados/`; censo minimo de 69 fontes |
| `aRedeDoCodigoPrincipalInteiroSaoSoOsQuatroArquivosPinados` | a lista exata dos quatro arquivos e, em cada um, o conjunto exato de imports de rede medido hoje; censo minimo de 110 fontes |
| `nenhumaBibliotecaDeRedeDeTerceirosEntraNoCodigoPrincipal` | `java.net.http`, `javax.net`, `okhttp`, `retrofit` em qualquer fonte principal |
| `aVarreduraAcusaALinhaForjadaEEntendeOImportComum` | a mesma funcao que varre o disco tem de acusar `import java.net.Socket;` e nao acusar `java.util.List` nem `android.net.Uri` |

A raiz de `src/main/java` se descobre por dois candidatos (`android/src/main/java` a partir do
repositorio e `src/main/java` a partir do modulo) -- a cartilha roda da raiz e o Gradle, de
`android/`, e as duas posicoes foram exercitadas nos portoes.

**A prova de que a guarda morde, em dois degraus.** (1) Sintetica: o caso da linha forjada usa a
mesma funcao da varredura real. (2) No disco, sem tocar a arvore: copia inteira de `src/main/java`
em `ferramentas/out/guarda-mutacao`, `import java.net.URL;` injetado em `dominio/ModoOperacao.java`
e a mesma classe rodada contra a copia -- `Tests run: 4, Failures: 2`, as duas nomeando
`br/com/caracore/eco/dominio/ModoOperacao.java` (a do fluxo e a do pino). A copia foi apagada
depois; a arvore original passou verde.

**Placar dos portoes, na arvore congelada.** O unico arquivo de codigo do lote foi congelado em
`ferramentas/out/gate-j2-11-12/congelado.sha256` (sha256 `f0d2d882...feca60`) e os sete portoes
rodaram em seguida, com os logs na mesma pasta.

| instrumento | medido agora (11/12/2026) | controle (§10.42, mesmo `HEAD bf10be7`) |
| --- | --- | --- |
| `rodar-testes-unitarios.bat` | `OK (787 tests)` -- PORTAO VERDE | `OK (783 tests)` |
| `validar-esquema.bat` | 37 provas, zero falhas (esquema nao tocado) | 37 |
| `validar-camada-dados.bat` | `545 \| 892` e `verificacoes: 116 \| falhas: 0` (instrumento nao tocado) | idêntico |
| `validar-canal-atualizacao.bat` | 232 em 6 blocos (30/147/26/9/10/10), zero falhas | idêntico |
| `npm test` / `npm run build` (em `ionic/`) | 95/95/0; `built in 8.30s` | 95/95; 3.42s |
| Gradle `unitTestCoverage` (em `android/`) | duas corridas: `BUILD SUCCESSFUL in 41s` e `in 29s`; **787 testes, 0 falhas, 0 pulos em 54 classes**; LINE **5.930/6.796 = 87,26%** (nas duas); BRANCH **2.958/3.770 = 78,46%** e **2.956/3.770 = 78,41%**; INSTRUCTION 31.645/37.361 = 84,70%; CLASS 176/180 | 783 em 53; LINE idem 5.930/6.796; BRANCH 2.959/3.770 = 78,49%; INSTRUCTION idem |

**Por que o controle é comparável, e o que oscila.** Mesma arvore, mesmo `HEAD`; os **+4** testes
sao os quatro casos do arquivo novo e a classe de teste foi de 53 para 54. Nenhuma linha de
producao mudou, entao LINE e INSTRUCTION ficaram identicos -- o lote e so de teste. O `npm run
build` demorou 8,30 s contra 3,42 s do controle com o mesmo bundle (`index-D2bUJABO.js`, 458,60 kB):
tempo de maquina, nao de codigo. **Branch oscila entre corridas da mesma arvore**: o controle deu
2.959 cobertas, e as duas desta rodada deram 2.958 e 2.956, com o total parado em 3.770 (variacao de
tres branches, 0,08 ponto). A causa nao foi medida; fica registrada como oscilacao, nao como
regressao -- o piso (linha) nao oscilou. Quem fixar a regua de branch daqui para frente deve citar
a faixa, nao um numero solto.

**Lacunas nomeadas, nao varridas para dentro do placar.**

- **A guarda e estatica: ela prova que o fluxo nao importa rede, nao executa o fluxo sem rede.** A
  execucao instrumentada em modo aviao continua a foto de 01/12/2026 no AVD `eco-qa-33`, e a
  bancada fisica segue `NAO EXECUTADO` (HF-08 do checklist de 10/12).
- **Dependencia transitiva do canal nao e varrida.** A guarda barra o import direto; um chamador de
  `atualizacao` continua existindo nos servicos de turno. O contrato que sustenta a regra e o de
  `docs/04:195` (sem rede, falha silenciosa e nao bloqueante) e nao foi re-medido nesta ronda.
- **`ionic/android` fica fora.** O plugin da trilha React nao e varrido por esta guarda (pasta
  bloqueada por `EBUSY` nas rondas anteriores), e ele nao tem import de rede proprio.
- **Os quatro pins sao uma fotografia datada.** Se um dos quatro arquivos deixar de usar uma classe,
  a guarda fica vermelha pedindo a atualizacao do pino -- e o comportamento desejado: a lista muda
  por decisao registrada, nao por deriva silenciosa.

**Registros atualizados.** `docs/03`: a tabela de cobertura da RN-002 a RN-007 ganhou o arquivo novo
e a linha da lacuna da RN-007 recebeu o estado datado. `docs/04`: a pendencia 4 ganhou a marca de
atendida na parte automatizavel. O arquivo novo e ASCII por byte; os documentos, UTF-8 sem BOM e
sem U+FFFD. Nada foi enviado: sem push, sem tag, sem release; o commit e local.

### 10.44 A consolidacao pre-bancada: o canal nao depende da pasta de onde foi chamado (2026-12-11)

Ordem do dono nesta ronda: revisar residuos antes da prova em aparelho fisico, alinhar `docs/04` e
este arquivo ao marco de 30/12/2026 e rodar os sete portoes com um commit local. Base `54b404f`;
sem push, sem tag, sem release; nenhum aparelho, emulador ou chave usados.

**Diagnostico dos residuos.** `ProjetorRadios` e `GuardaDeRedeDoFluxoLocalTest` foram recompilados
com `javac --release 8 -Xlint:all` e nao emitiram aviso de codigo -- so os tres avisos de opcao
`source/target 8` --, entao nenhum ajuste foi aplicado neles. O residuo real era de instrumento:
`ferramentas/ProvaCanalAtualizacao.java` le `docs/index.html` (`:668`, `:730`), `dist/README.md`
(`:669`), `ferramentas/exemplos/latest.exemplo.json` (`:820`) e `dist/` (`:1251`) por caminho
relativo, mas `ferramentas/validar-canal-atualizacao.bat` so pedia a chamada da raiz em comentario.
Chamado de `ferramentas/`, o portao dava **21 falhas falsas** (a licao de instrumento da 10.41); da
raiz, 232/0.

**O ajuste.** Tres linhas inseridas logo apos o `setlocal`: um comentario curto e `cd /d "%~dp0.."`,
espelhando `rodar-testes-unitarios.bat:42`. Diff contra o original: **+3/-0**, CR 0 (LF preservado),
**0** bytes acima de 127. O arquivo congelado em `ferramentas/out/gate-j3-11-12/congelado.sha256`
tem sha256 `b519122ce5879700e64caa198551363894f83513efbb9b3e93816c8f801ada6a`, e `sha256sum -c`
seguiu OK depois do ultimo portao. **A prova e a corrida, nas duas posicoes**: chamado de
`ferramentas/` e da raiz, o portao fecha **232 verificacoes em 6 blocos (30/147/26/9/10/10), zero
falhas**; o log da primeira fica em `canal-de-ferramentas.log`, o da segunda em `canal-raiz.log`.

**Placar dos sete portoes, na arvore congelada (11/12/2026, 11:07-11:13).**

| instrumento | medido agora | controle (10.43, `HEAD bf10be7`) |
| --- | --- | --- |
| `rodar-testes-unitarios.bat` | `OK (787 tests)` | `OK (787 tests)` |
| `validar-esquema.bat` | 37 provas, zero falhas | 37 |
| `validar-camada-dados.bat` | `545 \| 892` e `verificacoes: 116 \| falhas: 0` | idem |
| `validar-canal-atualizacao.bat` | 232 em 6 blocos, zero falhas, **da raiz e de `ferramentas/`** | 232, so da raiz |
| `npm test` / `npm run build` (em `ionic/`) | 95/95/0 em 15,39 s; `built in 4.41s`, bundle `index-D2bUJABO.js` 458,60 kB | 95/95; 8,30 s, mesmo bundle |
| Gradle `unitTestCoverage` (em `android/`) | `BUILD SUCCESSFUL in 40s`, 21 tarefas executadas; **787 testes, 0/0/0 em 54 classes**; LINE **5.930/6.796 = 87,26%**; BRANCH **2.958/3.770 = 78,46%**; INSTRUCTION 31.645/37.361 = 84,70%; CLASS 176/180 | 787 em 54; LINE idem; BRANCH 2.958 e 2.956; INSTR idem |

**Por que o controle e comparavel.** O unico arquivo de codigo do lote e o `.bat`, e nenhum dos sete
instrumentos o consome: por isso teste, schema, camada, cobertura de linha e de instrucao sairam
identicos ao controle. O 4,41 s contra 8,30 s do `npm run build` e tempo de maquina com o mesmo
bundle; o branch fica em 2.958, dentro da faixa 2.956-2.959 ja registrada como oscilacao entre
corridas da mesma arvore, com o total parado em 3.770.

**Lacunas nomeadas.** Bancada fisica HF-01 a HF-14 segue `NAO EXECUTADO`; **vencida em 11/12/2026,
na ronda de build no aparelho:** o pacote 1.0.7/codigo 8 assinado em disco precedia a ponta e
precisava de reempacotamento -- reempacotado do SHA `53ad95b`, o `app-release.apk` mede
**3.472.904 B** com sha256
`fb5dde1bdd45f028e5546ab4446dfd3efe49d5acc06b3314b35555dfa594009d`, o `adb install -r` respondeu
`Success` em 11/12/2026 13:16:25 e o `base.apk` puxado do aparelho saiu byte a byte igual ao
compilado (o pacote anterior, do `f0f6739`, medira 3.472.792 B e sha256 `93c13638...6fef`); a chave
e o `latest.json` sao do Release Builder; o upgrade oficial 1.0.1 -> 1.0.7 segue `NAO EXECUTADO`. Os
criterios objetivos do marco de 30/12/2026 ficaram em `docs/04`, secao "Consolidacao pre-bancada",
com sete degraus e o dono de cada pendencia.

### 10.45 A tela de calibragem ganha contrato: nove linhas, quatro blocos e o bloco que a tela nao conhece (2026-12-11)

Ordem do dono: fechar a lacuna **D67** do laudo do validador -- o contrato da tela de calibragem e
os quatro blocos -- sobre `5ccb28e`, com 1 commit local, sem push, sem tag e sem tocar
`ionic/android`. O texto do D67 nao mora neste repositorio (e rotulo do laudo que o dono guarda);
o contrato implementado e o que a ordem nomeou.

**O que entrou, no dominio de teste.** `ContratoDaTelaDeCalibragemTest.java` (dominio puro, sem
Android e sem aparelho, 6 casos):

| caso | o que ele morde |
| --- | --- |
| `asDuasFontesSomamNoveLinhas` | 6 alavancas de `CalibragemDosRadios.linhasDaTela()` + 3 de `PerfilDeSinalUsb.linhasDaTela()` = 9 |
| `osQuatroBlocosAparecemNaOrdemDaPagina` | ordem de primeira aparicao `[ble, wifi, classico, audio]` e contagens `[2, 2, 2, 3]` |
| `cadaLinhaBateComOLiteralMedido` | tabela das 9 chaves com bloco, unidade, minimo, maximo, padrao e liga/desliga; ordem fixa; unicidade; disco vazio mostra o padrao; motivo nunca vazio |
| `faixaCoerenteEValidadoresAceitamOPadrao` | `minimo <= padrao <= maximo`, unidade nao vazia, so `descoberta_classica_ligada` e 0/1, e `deChave` + `validar(padrao)` aceito com `voltouAoPadrao()` em cada linha |
| `chaveDeUmaFonteNaoEPadraoNaOutra` | `deChave` cruzado devolve null nos dois sentidos, para chave desconhecida e para null |
| `linhaComBlocoDesconhecidoNaoSePerdeNemEReescrita` | uma `FilaDeCalibragem` com bloco `usb` mantem chave, nome, unidade, padrao e motivo |

**O que entrou, na trilha React.** `ionic/tests/calibragem.test.mjs` ganhou um fixture que **le as
duas fontes Java na hora do teste** (regex sobre os seis literais do enum de `CalibragemDosRadios` e
sobre `CHAVE_*`, `PISO_/TETO_/PADRAO_*` e o `return "audio"` de `PerfilDeSinalUsb`) e dois casos:

- `as nove linhas reais do dominio caem nos quatro blocos com rotulo` -- as 9 chaves na ordem do
  aparelho, blocos `[ble, wifi, classico, audio]` com `[2, 2, 2, 3]`, `tituloKey`/`dicaKey` sem
  null e presentes no catalogo, e o agrupamento nao reordena nem perde linha;
- `um bloco desconhecido chamado usb vai para o fim sem rotulo inventado` -- a linha `usb` entra
  **antes** das nove no fixture de proposito, e ainda assim aparece depois dos quatro blocos
  conhecidos, com titulo e dica null e as 10 linhas preservadas.

Os casos anteriores ficaram como estavam. O pedido citava `Map.of()`; os dois instrumentos compilam
Java 8 (a bancada usa `--release 8` e o modulo Android declara `source/target 1.8`), entao o cenario
"config vazia" e um `HashMap` vazio -- mesma ausencia de chave, sem quebrar o portao de mesa.

**Placar dos seis portoes, na arvore congelada (11/12/2026, 12:09-12:11).**

| instrumento | medido agora | controle (10.44) |
| --- | --- | --- |
| `rodar-testes-unitarios.bat` | `OK (793 tests)` | `OK (787 tests)` |
| `validar-esquema.bat` | 37 provas, zero falhas | 37 |
| `validar-camada-dados.bat` | `545 \| 892` e `verificacoes: 116 \| falhas: 0` | idem |
| `validar-canal-atualizacao.bat` | 232 em 6 blocos (30/147/26/9/10/10), zero falhas | 232 |
| `npm test` (em `ionic/`) | 97/97/0, zero falha | 95/95 |
| `npm run build` (em `ionic/`) | `built in 6.89s`, bundle `index-D2bUJABO.js` 458,60 kB | 4,41 s, mesmo bundle |

**Por que o controle e comparavel.** `793 = 787 + 6` (os casos da classe nova) e `97 = 95 + 2` (os
casos web novos); nenhuma linha de producao mudou, entao schema, camada e canal sairam identicos e o
bundle tem o mesmo hash -- o unico delta de tempo e de maquina. O congelado cobre os dois arquivos
de teste (sha256 `e9333359...d60c5e` e `9947dd7d...e411a`) e `sha256sum -c` seguiu OK depois do
ultimo portao.

**Lacunas nomeadas.** O Gradle nao rodou nesta ronda (fora da lista da ordem); a classe nova e JVM
pura e entra no `testDebugUnitTest` na proxima corrida. O fixture web e acoplado ao formato dos
literais Java: renomear chave ou mudar um bloco faz o caso pedir atualizacao, que e o comportamento
desejado. Nada foi publicado: sem push, sem tag, sem release; o commit e local.
