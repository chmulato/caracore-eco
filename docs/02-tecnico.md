# CaraCore Eco — documento tecnico do repositorio

Documento aberto, para desenvolvedor, auditor e usuario tecnico. Atualizado em
**30/11/2026** (o texto do dia anterior fica abaixo, datado). A medicao do cabecalho anterior, de 28/11 ("tronco local `d3c3050`, `0` commits
de distancia para `origin/master`, nenhuma etiqueta, depois de o lote da vitrine ter sido enviado"),
valeu ate as manhas de 29/11: o tronco ainda recebeu `130bf3d` (a pagina sem os dois buracos), `9a53214`
(o registro daquele envio nos textos internos) e `cd4131c` (a pagina em tom comercial) — os tres em
29/11/2026. O que nao mudou e o resto da frase: **nenhuma etiqueta**, e a pagina, o `BUILD.md` e os
documentos de projeto estao no tronco.
Seguem **no disco da bancada, nao versionadas** as ondas do canal, do aviso da
faixa, do convite da casa, das alavancas e do raio: **39** arquivos novos sem rastreamento
(34 em `android/src`, 5 em `ferramentas/`) mais **6** modificados — 5 de codigo e o
`rodar-testes-unitarios.bat` —, medidos em `git status --porcelain -uall`. A vitrine publicada
descreve, entao, um comportamento cuja metade de codigo ainda nao esta no remoto; o envio dessa
metade e pedido proprio do dono. **Somado a isso, 29/11/2026:** a pagina do remoto tinha dois
buracos de promessa que a releitura da secao 13.17 do `docs/00` achou; a correcao
(`docs/index.html` em `a82766bccfed`, 590 linhas / 36.851 bytes, contra `a8703325995a` /
584 / 36.297 no `d3c3050`) **foi enviada no pedido proprio do dono de 29/11/2026 as 08:41Z**, no
commit `130bf3da076d125bae5f77eea36ae020750f8bf9` (`d3c3050..130bf3d`, quatro arquivos de texto,
+199 / −31, diff de codigo vazio, `HEAD == origin/master`, 0 etiquetas), entao o remoto ja tem a
pagina corrigida. Nenhuma das duas paginas esta no ar: o dominio segue servindo o blob anterior ao
lote porque o Pages nao reconstruiu desde `2026-11-28T11:44:59Z`, e pedir a reconstrucao e ato do
dono. **Segunda rodada do mesmo 29/11/2026:** a vitrine passou por uma reescrita de tom — fala com
o dono da loja na pagina, e o bastidor tecnico ficou aqui dentro e no `docs/00` (secao 13.18, com a
tabela de nao-perda linha a linha do que saiu da pagina). A pagina reescrita e
`67905f3665ab`, 582 linhas / 35.884 bytes / 35.112 caracteres, contra `a82766bccfed` / 590 /
36.851 no `130bf3d`, **e ela esta no tronco**: o pedido proprio do dono que fechou aquela rodada
levou o commit `cd4131cbe5336dc2f96a155fc7d5106b59d00429` (push `9a53214..cd4131c`, os quatro textos
do lote, +268 / −128, diff de codigo vazio, **0** etiquetas), e o blob da pagina naquele commit tem o
mesmo sumario do disco, conferido tambem no raw com o SHA pinado. Este paragrafo nasceu num commit de
registro, um a mais na ponta, entao a unica conta que nao envelhece aqui e a ancestralidade:
`cd4131c` e ancestral de `master`. Continua fora, declarado: os **45** arquivos de codigo e
instrumento (39 em `android/src`, 6 em `ferramentas/`) que a vitrine descreve sem que o remoto os
tenha, e a reconstrucao do Pages — o dominio segue `c7a75fe2498a` / 26.166 bytes porque a unica
construcao continua a de `2026-11-28T11:44:59Z`, e pedi-la e ato do dono. O portao do canal foi
rodado na pagina nova e ficou verde (`132 verificacoes / 0 falhas`), porque a reescrita preservou
cada literal que o instrumento pina; ele le `docs/index.html` e o `dist/README.md`, entao os tres
textos deste registro nao entram na conta dele.

> **Cabecalho reatualizado em 30/11/2026, depois da publicacao da 1.0.1.** Tres frases do texto acima
> estao vencidas e ficam como foram medidas, com a data delas: **(a)** "nenhuma etiqueta" — ha duas,
> `v1.0.0` e `v1.0.1` (esta anotada, objeto `c789316` sobre o commit `775af8d`), cada uma com release
> publica, e o selo *Latest* passou para a 1.0.1; **(b)** "continuam fora os 45 arquivos de codigo e
> instrumento" — eles estao no tronco: `git status --porcelain -uall` conta **0** arquivos sem
> rastreamento, `android/src` tem **80** `.java` versionados e `ferramentas/` tem **5**, com
> `HEAD == origin/master == 775af8d` e `0 / 0`; **(c)** "a vitrine descreve um comportamento cuja metade
> de codigo ainda nao esta no remoto" — a metade esta la, foi compilada, assinada e aberta no aparelho.
> O que continua exatamente como escrito: a vitrine e o gateway anunciam a **1.0.0** (mover ponteiro e
> pedido proprio), o canal nao esta aberto (`CHAVE_PUBLICA_BASE64 = ""`, `latest.json` = 404) e a
> reconstrucao do Pages e ato do dono. Medicao completa na secao 13.28 do `docs/00`.

Este documento **nao inventa fato novo**: ele organiza o que ja esta na arvore,
diz onde cada coisa mora em `arquivo:linha`, e marca o que ainda e plano. O que
faz um repositorio aberto ser auditavel nao e a promessa de que o codigo e limpo,
e a possibilidade de qualquer pessoa conferir com o proprio comando. A secao 8 da
os comandos, e a secao 9 lista nominalmente o que nao existe.

## 0. Como ler as tres etiquetas

Cada afirmacao tecnica deste arquivo carrega uma delas. Sem etiqueta, a frase nao
aparece.

| Etiqueta | O que significa | Como se confere |
|---|---|---|
| **[codigo]** | existe um arquivo nesta arvore que faz isso hoje | `arquivo:linha` citado na frase |
| **[especificacao]** | decidido e escrito em `docs/00`/`docs/01`, mas **nenhum codigo executa ainda** | ler a secao citada e procurar o arquivo da secao 9 |
| **[nao existe]** | nao ha arquivo, campo, endpoint, permissao nem comando para isso | secao 9, lista fechada |

Um fato **[especificacao]** nunca e escrito aqui no tom de fato feito. Essa e a
regra que separa documentacao tecnica de material de venda.

## 1. Publicos: quem le o que

| Leitor | Arquivo | O que encontra |
|---|---|---|
| Dono de casa, produtor, coordenador | [`README.md`](../README.md) | linguagem de loja, sem ruido tecnico |
| Quem compila e testa | [`BUILD.md`](../BUILD.md) | pre-requisitos, os seis instrumentos, o que fazer quando um fica vermelho |
| Quem mexe no produto | [`docs/00-alinhamento-produto-e-arquitetura.md`](00-alinhamento-produto-e-arquitetura.md) | decisoes de arquitetura, histerese, cores, telas, validacao |
| Quem opera o canal | [`docs/01-canal-de-atualizacao-gateway.md`](01-canal-de-atualizacao-gateway.md) | manifesto, envelope, assinatura, instalacao, decisoes abertas |
| Quem baixa o pacote | [`dist/README.md`](../dist/README.md) | contrato do artefato e como conferir soma e certificado |
| Visitante da vitrine | [`index.html`](index.html) | `eco.caracore.com.br`, prosa de loja, sem terceiros |
| **Auditor e tecnico** | **este arquivo** | mapa do que existe, limites reais e como reproduzir cada prova |

Nenhuma dessas paginas repete numero de outra por memoria: onde este arquivo cita
um resultado, ele aponta o instrumento que o produziu.

## 2. O que existe de fato na arvore

Contagem medida em 28/11/2026, por pasta, com o comando abaixo (ele soma o que esta
rastreado com o que esta no disco e ainda nao foi enviado, e descarta o lixo de
bancada que o `.gitignore` cobre):

```bash
git ls-files --cached --others --exclude-standard android/src/main/java/br/com/caracore/eco/dominio | wc -l
```

Nota que importa ao auditor: `find ferramentas -type f` devolve **129** nesta maquina
em 28/11/2026, e o numero **cresce a cada execucao** porque a pasta guarda o lixo
descartavel de `ferramentas/out/` (barrado pelo `.gitignore`). O numero da tabela e o
que o repositorio carrega, nao o que a bancada deixa no disco.

| Caminho | Arquivos | Papel |
|---|---|---|
| `android/src/main/java/br/com/caracore/eco/dominio/` | 37 | a conta: histerese, residencia, alertas, estatistica, as duas guardas de campo (`ScanThrottleGuard`, `FiltroDeVarredura`), a linha de operacao (`LinhaDeOperacao`, Onda G) e as tres classes da Onda H, todas de 28/11: `AlavancaDeAvaliacao` (o par Wi-Fi do local / Bluetooth da zona e a escada de autoridade), `RaioDeAcao` (o metro declarado, com a conversao de sinal recusada por nome) e `LinhaDeCobertura` (a frase do console por item). **Sem Android, sem thread, sem tela** |
| `.../eco/dados/` | 4 | `EsquemaBanco` (DDL como texto), `Executor` (interface), `ProjetorBanco`, `RecomposerBanco` |
| `.../eco/atualizacao/` | 15 | manifesto, Ed25519, SHA-256, cadencia, ordem de instalacao, ficha da loja, e desde 28/11 o cliente de consulta (`ClienteDeCanal`), a memoria do canal (`CacheDoCanal`), o modelo de resposta (`ResultadoDaConferencia`) e a decisao da tela (`AvisoDeNovidade`). **Os 14 estao no tronco desde `7501f35` (29/11 08:12)**; a frase anterior, que os declarava só no disco, foi vencida por esse commit. O 15o e `DescodificadorBase64.java`, que entrou na rodada v2 de 29/11 no lugar do `java.util.Base64` (`BUILD.md` secao 10.7) e esta **no disco sem commit** |
| `.../eco/aparelho/` | 9 | `EcoBanco`, `IntentDeInstalacao`, `FaixaDeAviso`, `CartaoDeConvite`, `CartaoDeCobertura` e, desde a casca Android de 29/11, `EcoAplicacao`, `OperacaoLocal`, `TelaOperacaoLocal`, `ServicoTurnoLocal` — os unicos que importam `android.*`. Os nove sao conferidos **somente compilando** contra `android.jar` no passo `[2/3]` dos portoes; nenhum deles roda na bancada. Dos nove, **cinco estao no tronco** e **quatro estao no disco sem commit** |
| `.../eco/sensor/` | **0** | esqueleto vazio: onda 4 ([nao existe] leitor BLE/Wi-Fi). A casca de 29/11 nao ligou antena nenhuma: `BluetoothAdapter` e `ScanCallback` tem **0** ocorrencias nos quatro arquivos novos |
| `.../eco/ui/` | **0** | segue vazio, mas o motivo mudou em 29/11: **ha** `AndroidManifest.xml` e Gradle, e a unica `Activity` do app e `aparelho/TelaOperacaoLocal`, montada em codigo e sem layout XML. A decisao do aviso mora em `atualizacao/AvisoDeNovidade` (testavel sem aparelho) e a traducao para widgets em `aparelho/FaixaDeAviso` (somente compilada) — ver secao 3.5 e `BUILD.md` secao 10.5 |
| `.../eco/comum/` | 3 | `MarcaCaraCore` (as palavras da marca num unico lugar), `RecusaConvite` e `ConviteDaCasa` (o que o cartao pode escrever sobre o Eco e sobre a linha CSO). Java puro: importa somente `java.util` — e **nao** importa `atualizacao`, `dados` nem `dominio`; ver secao 3.6 |
| `android/src/main/res/` (values + as cinco pastas `mipmap-*`) | **11** | `values/strings.xml`, escrito na casca de 29/11 so com os dois rotulos que o manifesto le, mais os **10 PNG** do icone do lancador (`ic_launcher.png` e `ic_launcher_round.png` em `mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}`), gerados do mascote da casa na onda de 29/11 17:32 -- `BUILD.md` secao 10.8. `layout/`, `xml/` e `mipmap-anydpi-v26/` seguem **vazios** (medido com `find android/src/main/res -type f` = `11` as 17:31 de 29/11; era `1` as 15:26 do mesmo dia) |
| `android/src/test/java/.../dominio/` | 7 | cartilha JUnit 4 da conta (140 dos 251 testes da corrida, recontados as 17:24 de 29/11 no `ferramentas/out/v7b-unitarios.log`; a linha anterior dizia 135 de 234 e foi vencida pela entrada do `DescodificadorBase64Test`): o motor por replay, as guardas de campo, a sintonia de RSSI, `LinhaDeOperacaoTest` (Onda G) e as tres cartilhas da Onda H — `AlavancaDeAvaliacaoTest` (17), `RaioDeAcaoTest` (18) e `LinhaDeCoberturaTest` (38) |
| `android/src/test/java/.../atualizacao/` | 6 | `ClienteDeCanalTest` (34 casos, servidor em 127.0.0.1 -- recontado em 05/12/2026 com a secao 8 da porta `VersaoDoApp`; a linha dizia 23), `AvisoDeNovidadeTest` (43 casos da faixa, sem soquete; a linha dizia 32) -- os dois **no tronco desde `7501f35`** --, `PlanejadorDeCanalTest` (10 casos de cadencia e endereco, 5 deles abertos em 05/12/2026), `VersaoDoAppTest` (13), `ConferenciaDePacoteTest` (6) e `DescodificadorBase64Test` (12 casos do descodificador da casa, **no tronco desde `28712ec`** -- a linha antiga dizia "no disco sem commit" e foi vencida pelo lote que empacotou a 1.0.0, `BUILD.md` secao 10.7). Contagem dos 6 arquivos e dos casos por arquivo refeita no disco em 05/12/2026 (`grep -c @Test`) |
| `android/src/test/java/.../comum/` | 1 | `ConviteDaCasaTest`, 44 casos do cartao, sem soquete e sem `View` — **no tronco desde `7501f35`** |
| `ferramentas/` | 12 | os seis instrumentos e as provas de bancada |
| `docs/` | 6 | os dois documentos de projeto, este arquivo, a vitrine, `CNAME`, `.nojekyll` |
| `dist/` | 7 no disco / **5** no tronco | `README.md` (o contrato), `SHA256SUMS.txt`, `CERT-FINGERPRINT.txt`, `CERT-FINGERPRINT-1.0.1.txt` e `SHA256SUMS-bancada.txt` estao versionados; os dois `.apk` (`caracore-eco-1.0.0.apk`, `caracore-eco-1.0.1.apk`) existem **so no disco**, barrados pelo `.gitignore`, e sao os ativos das duas releases publicas. A linha antiga dizia "2 arquivos, nenhum `.apk` ali" e foi vencida pela rodada de publicacao de 30/11/2026. O `SHA256SUMS-bancada.txt` **nao** e artefato de loja |

**Detalhe que so aparece ao clonar**: os diretorios de esqueleto acima existem no
disco de quem escreve, mas Git nao rastreia diretorio vazio. Uma clonagem limpa
recebe os `.java` e **nao** recebe `sensor/` nem `ui/`, porque estao vazios, e
**nao** recebe `res/values/strings.xml`, nem os 10 PNG do icone, nem o `layout/`, `xml/` e
`mipmap-anydpi-v26/`, porque a casca de 29/11 e a onda do icone do mesmo dia ainda estao
fora do tronco. Recontado em `git status --porcelain -uall` as 17:31 de 29/11: **32**
arquivos sem rastreamento e **17** modificados (as 15:26 eram 19 e 11; os 13 novos sao os
**10** PNG de `android/src/main/res/mipmap-*/`, `dist/SHA256SUMS-bancada.txt`,
`atualizacao/DescodificadorBase64.java` e `atualizacao/DescodificadorBase64Test.java`, os
tres ultimos da rodada v2 de `BUILD.md` secao 10.7). Os 32 sao os **14** da casca
(`build.gradle`, `settings.gradle`, `gradle.properties`, `gradlew`, `gradlew.bat`,
`gradle/wrapper/` com 2 arquivos, `keystore.properties.example`, `AndroidManifest.xml`, os
4 `.java` novos de `aparelho/` e `res/values/strings.xml`) mais os **5** PNG de
`docs/assets/img/`, que sao da frente da vitrine e continuam sem destino decidido. O que
este paragrafo listava antes — os 14
de `atualizacao/`, os 5 de `aparelho/`, os 3 de `comum/` e as 6 cartilhas de teste —
**ja esta no tronco** desde `7501f35` (29/11 08:12, "as ondas locais do app e da bancada
vao ao tronco"). Quem for avaliar o projeto pelo que chega no clone deve esperar isso, e a secao 9
confirma que nao ha codigo perdido ali.

Tambem [nao existe]: qualquer `.kt` (medido: `find android -name "*.kt"` = **0**).
Ja **existe**, desde 29/11: `AndroidManifest.xml`, `build.gradle`, `settings.gradle`,
`gradle.properties` e o wrapper do Gradle 8.9 — todos no disco, nenhum no tronco.
O `javac` direto com `--release 8` continua sendo o caminho dos instrumentos
([`BUILD.md`](../BUILD.md), secoes 2 e 4): ele roda sem Android Studio e sem baixar
dependencia, e o `gradlew` entrou como prova de que o projeto empacota, nao como
substituto da bancada.

## 3. Arquitetura local-first / offline-first

### 3.1 O principio, em uma frase

Nenhuma decisao de uso do produto depende da rede. **[codigo]**
[`PlanejadorDeCanal.java:7-12`](../android/src/main/java/br/com/caracore/eco/atualizacao/PlanejadorDeCanal.java)
documenta essa intencao. Existe um cliente HTTP para o canal, mas ele nao esta
ligado a casca atual, cujo manifesto nao pede a permissao de internet.

A divisao de trabalho e rigida:

- `dominio/` — so aritmetica de tempo e de sinal. Nao conhece SQLite, nao conhece
  Android, nao conhece rede. Java 8 puro (`--release 8` nos scripts), sem
  `java.time`, sem `var`, sem record.
- `dados/` — escreve e recompoem no banco, por uma interface `Executor`
  ([`dados/Executor.java`](../android/src/main/java/br/com/caracore/eco/dados/Executor.java))
  implementada duas vezes: `ExecutorSqlite3` na bancada e `EcoBanco` no
  celular. Mesmo byte-code dos projetores nos dois lados.
- `atualizacao/` — o canal. Decide, assina, confere, e desde 28/11 **abre exatamente um
  soquete**: o de [`ClienteDeCanal.java`](../android/src/main/java/br/com/caracore/eco/atualizacao/ClienteDeCanal.java),
  que e o unico arquivo do `src/main` com `openConnection` (medido: 1). O resto do pacote
  continua trabalhando com bytes que ja chegaram, e nada aqui dentro decide hora de ligar.
  A frase da interface tambem nasceu aqui: `AvisoDeNovidade` traduz o resultado da
  conferencia em faixa, botao e painel, sem saber o que e um `View` (secao 3.5).
- `aparelho/` — a traducao mecanica para a plataforma. Os nove arquivos (contados
  com `ls`, todos com `import android`) so compilam contra `android.jar`; o
  comportamento deles so e conferido de verdade no aparelho, e e o que faz a
  cartilha
  `android/src/androidTest/java/br/com/caracore/eco/aparelho/EcoBancoInstrumentadoTest.java`:
  no AVD `eco-qa-33` (API 33, SQLite 3.32.2) ela rodou em 30/11/2026 **9 casos,
  0 falhas, 1 pulo** — o pulo e o `RETURNING`, que o motor do API 33 nem compila
  ([`EcoBanco.java:38-45`](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java)).

### 3.2 Persistencia local em SQLite

| Fato | Onde | Etiqueta |
|---|---|---|
| Nome do arquivo de banco: `caracore_eco.db`, na pasta privada do app | [`EcoBanco.java:50`](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java) | [codigo] |
| Esquema v3: 12 tabelas de negócio (`sqlite_sequence` aparece à parte no arquivo de bancada), 5 visões e 16 índices — 15 comuns e o único parcial `idx_janela_radio_aberta`, que deixa no máximo uma janela aberta por rádio (contados com `grep -c` em 11/12/2026) | [`EsquemaBanco.java`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java) | [codigo] |
| As 11 tabelas da casa sobem de fato no celular: aparecem como **12** em `sqlite_master`, porque o Android acrescenta a `android_metadata`, junto com 5 visoes e 1 gatilho. Leitura do arquivo criado pelo app, em AVD API 33, 30/11/2026 (`user_version = 1`, `journal_mode = wal`, 3 zonas / 2 periodos / 11 chaves de config / 5 regras; `sessao`, `leitura` e `alerta` em zero). A mesma leitura marca `foreign_keys = 0` porque o pragma e por conexao e o leitor de mesa nao o liga — nao e contradicao com a linha de baixo, e o mesmo alcance medido do `busy_timeout` | [`EcoBancoInstrumentadoTest.java`](../android/src/androidTest/java/br/com/caracore/eco/aparelho/EcoBancoInstrumentadoTest.java) e `ferramentas/out/eco-qa-33-banco-lido.log` | [medido em aparelho] |
| `PRAGMA foreign_keys` ligado **por conexao**, em `onConfigure` (nao no meio do `onCreate`, onde seria no-op dentro de transacao) | [`EcoBanco.java:97`](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java) | [codigo] |
| **WAL** ligado (`enableWriteAheadLogging()`) | [`EcoBanco.java:98`](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java) | [codigo] |
| `PRAGMA busy_timeout = 5000` — radio e operador escrevem juntos; 5 s esperando o lock em vez de estourar. O numero e **por conexao, nao por arquivo**: medido no API 33 em 30/11/2026, a conexao que escreve fica nos 5 s e cada conexao nova da piscina de leitura do WAL nasce com o default da plataforma (2500 lido). No WAL o leitor nao espera lock, entao o que importa e a que escreve | [`EcoBanco.java:56`](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java), [`:96-110`](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java) e o caso `os_cinco_segundos_de_lock_entraram_na_conexao_de_escrita` | [codigo] + [fato de plataforma] |
| Ordem que devolve linha (`PRAGMA` de escrita, `RETURNING`) sai pelo `rawQuery` com o `Cursor` fechado na hora; o resto fica no `execSQL`, que e a porta que reclama quando a ordem nao vale. Foi um pragma de escrita no `execSQL` que derrubou o `EcoAplicacao.onCreate` do pacote 1.0.0 publicado | [`EcoBanco.java:148-163`](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java) | [codigo] + [medido em aparelho] |
| Transacao real no aparelho (ou tudo, ou nada) | [`EcoBanco.java:204-213`](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java) | [codigo] |
| Retencao: leituras cruas 30 dias, amostras 180 dias — parametro editavel, nunca `DELETE` escondido | [`EsquemaBanco.java:352-353`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java) | [codigo] |
| `onUpgrade` **recusa** em voz alta: `EsquemaBanco.VERSAO` e `EcoBanco.VERSAO` seguem em `1`, entao nao ha de onde migrar — nem com duas releases no ar (30/11/2026). A frase que ele lanca ("ainda nao existe versao publicada deste app") ficou desatualizada, e o efeito nao mudou: com `user_version = 1`, o metodo nunca e chamado | [`EcoBanco.java:125-128`](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java) | [codigo] |
| A guarda do banco espelha a guarda do codigo: `CHECK (rssi_saida < rssi_entrada)`, `CHECK (rssi_piso <= rssi_saida)`, `CHECK (rssi_entrada - rssi_saida >= 6)` | [`EsquemaBanco.java:65-67`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java) | [codigo] |

Sobre a linha do WAL, uma honestidade obrigatoria: a bancada usa outro executor, e
ele diz no proprio cabecalho que **nao cobre WAL nem ocupacao de disco do celular**
([`ferramentas/ExecutorSqlite3.java:31`](../ferramentas/ExecutorSqlite3.java)).
O que mudou desde que essa frase foi escrita: em 30/11/2026 a cartilha de aparelho
abriu o `EcoBanco` num AVD API 33 e leu `journal_mode = wal` na conexao aberta, e o
APK debug criado do zero escreveu o esquema inteiro no arquivo do app (os 12 nomes de
tabela, as 5 visoes e o gatilho, conferidos no `.db` puxado de `run-as`). O que ainda
falta: **aparelho fisico** — o AVD nao mede disco real, nem lock sob radio pesado,
nem o WAL checkpoint de uma loja com dias de historia. Um auditor nao deve aceitar o
numero verde da camada de dados como prova de WAL; a prova de WAL e a cartilha de
`src/androidTest`, e ela so roda em maquina com SDK e emulador.

Preservacao de dados entre versoes: a casa nao depende de boa vontade aqui. O que
garante o banco sobreviver a uma atualizacao e **a mesma chave de assinatura de
release** — se o pacote novo for assinado por outra chave, o proprio Android recusa
instalar por cima, e o upgrade vira instalacao nova com perda de dados. Essa e a
racao de existir de uma linha unica de chave por produto
([`dist/README.md`](../dist/README.md), "Duas portas, um arquivo";
[`ConferenciaDePacote.java:34-38`](../android/src/main/java/br/com/caracore/eco/atualizacao/ConferenciaDePacote.java)).

### 3.3 O que acontece sem internet

O canal e governado por relogio, nunca por bloqueio **[codigo]**:

| Constante | Valor | Onde |
|---|---|---|
| `PISO_ENTRE_CHAMADAS_MS` | 60 s | [`PlanejadorDeCanal.java:40`](../android/src/main/java/br/com/caracore/eco/atualizacao/PlanejadorDeCanal.java) |
| `ATRASO_INICIAL_MS` (sem novidade) | 15 min | `:40` |
| `ATRASO_MAXIMO_MS` | 24 h | `:43` |
| `ATRASO_MAXIMO_FALHA_MS` (sem resposta) | 1 h | `:54` |

O teto curto da falha tem motivo escrito no codigo: conferencia sem novidade nao
tem nada a fazer; tentativa sem resposta deixa o aparelho sem saber se ha versao
nova, e o custo de perguntar de novo sao algumas centenas de bytes. Sem esse teto,
uma loja que ficou offline uma semana descobriria a atualizacao um dia depois de a
rede voltar.

E o que o produto faz sem rede: tudo. A conta de presidencia, os alertas, o resumo
do turno e o arquivo de sessoes sao locais. O canal serve para **avisar que existe
um pacote novo** — e, sem ele, o aplicativo continua funcionando e a loja
continua com os numeros dela no disco.

### 3.4 Ausencia de telemetria oculta

| Afirmacao | Medicao de 28/11/2026 |
|---|---|
| Um unico cliente de rede no codigo do app, e ele nao leva identificador | `grep -rn "java.net\|HttpURL\|Socket" android/src/main/java` → **10 linhas**: oito em [`ClienteDeCanal.java`](../android/src/main/java/br/com/caracore/eco/atualizacao/ClienteDeCanal.java) (os quatro imports `java.net.*` e quatro usos no `abrir()`/`conferir()`/`descreverErroDaGateway()`), duas em [`ManifestoEco.java:3-4`](../android/src/main/java/br/com/caracore/eco/atualizacao/ManifestoEco.java) (`URI`/`URISyntaxException`, para **parsear** endereco). `grep -rln "openConnection" android/src/main/java` → **1 arquivo**. O que de fato sai pela porta e medido na cartilha, caso `pedidoQueSaiNaoCarregaNadaDoAparelhoNemDaLoja`: `User-Agent` fixo `CaraCore Eco`, `Accept: application/json`, sem `Cookie`, sem `Authorization`, sem `?` no caminho |
| Nenhum analytics, Firebase ou servico de metrica | `grep -rin "firebase\|analytics\|telemetria" android/src/main/java` → **0 linhas** |
| Nenhum identificador de aparelho na URL do canal | a endereco e fixa, sem `?`, sem `#`, sem `imei`, sem `token` — [`ProvaCanalAtualizacao.java:527-533`](../ferramentas/ProvaCanalAtualizacao.java); a assercao esta no instrumento, nao na boa vontade. Desde a onda do cliente, a mesma guarda e conferida no pedido que chega ao servidor (`assertNull(ultimaConsulta)` em `ClienteDeCanalTest`), e nao apenas no endereco montado |
| Nenhuma leitura de IMEI, numero de serie ou endereco de pessoa | nao ha chamadas a `TelephonyManager`, `Settings.Secure` nem `AdvertisingId` na arvore (`grep` na secao 8) |
| Vizinhos Wi-Fi desligados por padrao, guardado como dado do usuario | [`EsquemaBanco.java:341`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java) (`wifi_vizinhos_ligado`) e `:394` com valor `"0"` na primeira abertura |

Recontado em 28/11 depois da onda da faixa de novidade: os dois arquivos novos
(`AvisoDeNovidade`, `FaixaDeAviso`) **nao** adicionam nenhuma linha a essa conta —
medido de novo: 10 linhas nos mesmos 2 arquivos, `openConnection` em 1 arquivo.

### 3.5 A faixa de novidade na tela operacional

O aviso de versao nova nao e uma janela: e uma linha a mais na tela que ja existe,
e ele so aparece quando o canal assinou alguma coisa. A decisao mora em
[`atualizacao/AvisoDeNovidade.java`](../android/src/main/java/br/com/caracore/eco/atualizacao/AvisoDeNovidade.java)
— Java puro, sem `View`, sem `Intent`, sem `R` — e a traducao para widgets em
[`aparelho/FaixaDeAviso.java`](../android/src/main/java/br/com/caracore/eco/aparelho/FaixaDeAviso.java),
que nao decide nada (mesmo desenho do `IntentDeInstalacao`).

| Estado da consulta | Faixa | Botao | O que fica no painel de estados |
|---|---|---|---|
| `NOVIDADE` com assinatura conferida | sim — "Novo CaraCore Eco 1.1.0 disponivel" | "Ver na loja oficial" | a frase do estado, com o motivo da consulta |
| `NOVIDADE` **mais nova que o minimo assinado** | sim, com outro titulo ("precisa ser instalado") | sim | idem |
| `NOVIDADE` vinda da memoria conferida | sim, e o detalhe diz que o canal nao respondeu agora | sim | o contato perdido continua nomeado |
| `JA_ATUALIZADO` | nao | nao | "voce ja esta na versao X" |
| `SEM_REDE` / `CANAL_NAO_PUBLICADO` | nao | nao | a frase do estado + o que o gateway respondeu |
| `RESPOSTA_INVALIDA` / `ASSINATURA_RECUSADA` | nao | **nunca** | a recusa nomeada, com campo e valor |

As tres guardas que a cartilha nao deixa afrouxar (`AvisoDeNovidadeTest`, 32 casos):

- **nada de popup**: `eModal()` e `false` por construcao, e em todo estado que nao
  e novidade a faixa, o detalhe e o botao viram `GONE` — a leitura local e o painel
  seguem tocaveis com o aviso no ar;
- **o botao nao remonta endereco**: `enderecoDaAcao()` devolve o `apkUrl` assinado,
  copiado. As duas recusas de transporte (host de fora da lista, nome de arquivo
  fora do canonico da loja) sao provadas **antes** de existir aviso, entao a tela
  nem chega a ter o que oferecer;
- **SHA-256 e da conferencia, nunca da tela**: quem soma e descarta e
  `ConferenciaDePacote`. A faixa so pode dizer "a tela do instalador pode abrir"
  se `podeOferecerInstalacao(pacote, anuncio)` bater a soma do `PacoteValidado`
  com a soma **deste** anuncio — um pacote conferido contra uma resposta anterior
  nao passa, e isso esta asserido com dois manifestos diferentes no mesmo teste.

O que a secao **nao** pode afirmar hoje: o pixel. Desde 29/11 **ha** `AndroidManifest.xml`,
`strings.xml` (so os dois rotulos do manifesto) e uma `Activity` —
`aparelho/TelaOperacaoLocal`, montada em codigo, sem layout XML e sem `R.string`
(`BUILD.md` secao 10.5). `ui/` segue com 0 arquivos, e nada do que esta acima foi
executado em celular. `FaixaDeAviso` e conferido **somente compilando** contra
`android.jar`, no passo `[2/3]` de `ferramentas\validar-canal-atualizacao.bat`;
as classes do `android.jar` de plataforma sao stubs, entao nenhuma bancada
executa widget. Ligar a faixa a uma tela de verdade e a onda 5 (e o `latest.json`
publicado e a decisao D-2 do dono).

### 3.6 O cartao de convite: o que a tela pode dizer sobre o Eco e sobre a linha CSO

Mesmo desenho das ondas anteriores: a decisao em Java puro e testavel sem aparelho
([`comum/ConviteDaCasa.java`](../android/src/main/java/br/com/caracore/eco/comum/ConviteDaCasa.java),
419 linhas, importa somente `java.util`), e a traducao mecanica para widgets em
[`aparelho/CartaoDeConvite.java`](../android/src/main/java/br/com/caracore/eco/aparelho/CartaoDeConvite.java)
(231 linhas), que nao decide nada. As palavras da marca sairam da prosa das duas
telas e passaram a morar em
[`comum/MarcaCaraCore.java`](../android/src/main/java/br/com/caracore/eco/comum/MarcaCaraCore.java)
(69 linhas): `AvisoDeNovidade` e `FaixaDeAviso` agora copiam de la, mudanca inerte
— a frase assinada da faixa continua asserida literalmente em `AvisoDeNovidadeTest`.

| Promessa | Onde mora | Como e recusada se alguem afrouxar |
|---|---|---|
| o cartao **nao toma a tela**: abre recolhido, e recolhido sobra exatamente uma linha, sem botao e sem endereco | `estadoInicial()`, `linhasDoCorpo(Estado)`, `ofereceAcao(Estado)` | `oCartaoAbreRecolhidoParaNaoEmpurrarOPainel` e os casos de corpo vazio; virar `ABERTO` no codigo deixa a cartilha vermelha (medido por mutacao em 28/11) |
| o cartao **nao e janela modal**, nao exige rede, nao promete arquivo e nao pede permissao | `eModal()`, `requerInternet()`, `prometeArquivo()`, `precisaDePermissao()` — os quatro `false` por construcao | `oCartaoNuncaEModal` (e os tres irmaos das outras guardas); trocar um `false` por `true` quebrou o teste na mesma passada |
| o endereco aberto e **um dos dois pinados**, letra por letra | `ancorarNaCasa(String)`, com `ENDERECO_FROTAS` e `ENDERECO_TRANSPORTES` | host que imita a casa (`cso.caracore.com.br.promo.example`), `http` no lugar de `https` e caminho diferente viram `RecusaConvite` com campo `url`; provado na cartilha e na sessao 11 do portao do canal |
| o texto sobre a linha CSO e **o que a pagina do CSO publica**, nao o vocabulario interno de canal | `seloDa(Frente)`, `ressalvaDa(Frente)` | a sessao 11 de `ProvaCanalAtualizacao` le `docs/index.html` da arvore (31.181 caracteres medidos na rodada do convite; **35.502 na arvore da onda da vitrine**, e e esse o numero que o log imprime hoje) e compara os dois nomes longos, os dois rotulos, a data-alvo e a frase de independencia; escrever `08/11/2029` no cartao deu `[FALHA]` + `PORTAO VERMELHO`, e `Release Candidate` / `lancamento final` sao asseridos **ausentes** nas duas superficies |
| os tres numeros da legenda do painel sao os do dominio | `painelDeCores()` x `NivelAlerta.AVISO/CRITICO/EXTREMO` | `osLimiaresDaLegendaSaoOsDoDominio` compara 80 / 100 / 130 um por um; escrever `85 %` na linha do verde deixou a cartilha vermelha |
| o quarto estado nao e vermelho e nunca aparece como verde | linha do cinza em `painelDeCores()` | assercao nominal da palavra `Cinza` na quarta posicao mais a guarda de redacao (docs/00 secao 9.2) |

O log do cartao registra **o pedido entregue ao sistema** ou **a falta de
navegador**, nunca "abriu", "carregou", "baixou" ou "instalou" — os cinco verbos
proibidos sao asseridos ausentes em `ConviteDaCasaTest` (44 casos, 0 soquete). A
frase de recusa em linguagem de loja esta em `textoDaFalha(Falha.SEM_NAVEGADOR)` e
nao culpa quem nao tem navegador instalado.

O que a secao **nao** pode afirmar hoje: o pixel. `CartaoDeConvite` entra no `[2/3]`
dos portoes como os outros tres arquivos de `aparelho/` (compila contra
`android-36`, e compilar com os stubs da plataforma prova a escrita, nao a
aparencia), e a fixacao do cartao numa `Activity` real e a onda 5. Persistir a
escolha de recolhimento tambem nao e deste codigo: nenhuma chave de configuracao e
inventada aqui, e a decisao de armazenamento e da onda das telas. Nada do cartao
depende do canal: `comum/` nao importa `atualizacao`, `dados` nem `dominio`, e o
cartao renderiza inteiro sem rede — a unica linha do repo que abre soquete continua
sendo `openConnection` em `atualizacao/ClienteDeCanal.java` (1 no total, medido).

## 4. Camada de radio e fisica de proximidade

### 4.1 Onde a decisao mora

[`dominio/RastreadorPresenca.java`](../android/src/main/java/br/com/caracore/eco/dominio/RastreadorPresenca.java)
(495 linhas) e o unico lugar do projeto que decide "chegou" e "saiu" **[codigo]**.
Maquina de histerese por serie `(tag, zona)`, com quatro relogios descritos no
cabecalho (`:13-25`):

1. **janela de voto** — so amostras dos ultimos `janelaVotoMs` contam (20 s no
   padrao); amostra velha nao vota;
2. **confirmacao de entrada** — exige N amostras `DENTRO` **e** corrida com tempo
   minimo, para quem so atravessa o recinto nao abrir sessao;
3. **confirmacao de saida** — exige M amostras `FORA` **e** ausencia de sinal
   forte por um tempo; e o degrau que impede a saida falsa por oscilacao;
4. **deriva e perda** — a deriva fecha uma sessao que so mostra sinal fraco ha
   muito tempo; a perda registra "paramos de ver" **sem afirmar saida**.

Dois relogios fisicos diferentes, separados de proposito **[codigo]**
[`Leitura.java:8-11`](../android/src/main/java/br/com/caracore/eco/dominio/Leitura.java):
`instanteCaptura` (o que aconteceu no recinto) governa as janelas de voto, e
`instanteRecebimento` (ate quando estivemos cegos) governa a perda. A varredura em
lote do Android entrega amostras com atraso, e medir silencio pelo relogio errado
fabricaria perdas que nao existiram.

### 4.2 RSSI em dBm e a banda de histerese

[`ClasseSinal`](../android/src/main/java/br/com/caracore/eco/dominio/ClasseSinal.java)
classifica cada amostra contra os dois limiares **[codigo]**:

| Classe | Condicao | Efeito |
|---|---|---|
| `DENTRO` | `rssi >= rssiEntrada` | evidencia de presenca |
| `FAIXA` | `rssiSaida <= rssi < rssiEntrada` | **nao decide nada** — e a banda que absorve a oscilacao |
| `FORA` | `rssi < rssiSaida` | evidencia de ausencia |
| `RUIDO` | `rssi < rssiPiso`, ou nenhuma medida | nao vota, nao sustenta deriva: a pilha de radio devolve `-120` quando nao mediu nada, e o anuncio que chega sem medida e o mesmo caso |

Os limites fisicos estao no codigo: o sinal de `Leitura` e anulavel (`Integer` + `temSinal()`), e a guarda aceita
ausencia sem aceitar numero fora de `[-120, 0]` ([`Leitura.java:34-36`](../android/src/main/java/br/com/caracore/eco/dominio/Leitura.java));
a amostra sem medida nao vira linha em `leitura` nem numero em `transicao`. `ZonaConfig` recusa banda invertida e banda menor que 6 dB
([`ZonaConfig.java:43-50`](../android/src/main/java/br/com/caracore/eco/dominio/ZonaConfig.java)),
e o mesmo trio virou `CHECK` no DDL (secao 3.2). Regra repetida nos dois lados de
proposito: a tela de cadastro nao pode salvar o que o motor recusaria.

Padrao de recinto medido e gravado **[codigo]**
[`ZonaConfig.java:92-95`](../android/src/main/java/br/com/caracore/eco/dominio/ZonaConfig.java):

| Parametro | `SALAO` (AREA) | `BUFFET`/`CAIXA` (PONTO) |
|---|---|---|
| `rssiEntrada` / `rssiSaida` / `rssiPiso` | -68 / -84 / -95 dBm | -70 / -86 / -95 dBm |
| banda | 16 dB | 16 dB |
| entrada | 3 amostras em 6 s | 2 amostras em 4 s |
| saida | 2 amostras em 16 s | 1 amostra em 12 s |
| perda (silencio vira observacao, nunca saida) | 45 s | 45 s |
| fechamento inferido | **desligado** (janela de 600 s se ligado) | desligado |
| teto de sessao | 3 h | 30 min |

Politica de sessao **[codigo]** [`PoliticaSessao.java:40-42`](../android/src/main/java/br/com/caracore/eco/dominio/PoliticaSessao.java):
emenda ate 45 s (reaparecimento rapido e a mesma visita, nao uma nova),
`abrirSomenteComCatalogo = true`, sobreposicao desligada, amostragem de inventario
a cada 30 s e amostra com atraso acima de 120 s rejeitada — Doze profundo nao pode
reescrever o passado.

### 4.3 Por que a fisica obriga isso

**[especificacao]** -- o motivo esta na fisica, nao na implementacao.
Parede, corpo de gente e interferencia de 2,4 GHz nao sao problema de
implementacao: sao o motivo pelo qual o projeto **recusa** o limiar unico. Uma
decisao de "saiu" tirada de uma amostra unica faria o sinal respirar e o numero
mentir. O codigo responde a isso de tres formas, todas **[codigo]**: a banda morta
(`FAIXA`), o piso que transforma `-120` em ruido em vez de ausencia, e a janela de
tempo que exige varias amostras concordes.

A sintonia no local existe para nao deixar ninguem salvar uma instalacao ruim com
numero bonito **[codigo]** [`SintoniaRssi.java`](../android/src/main/java/br/com/caracore/eco/dominio/SintoniaRssi.java):
o operador mede o ponto de dentro e o ponto de saida, e a casa propoe limiar de
entrada no percentil 10 de dentro (nunca acima do pior sample de dentro +1 dB) e
limiar de saida no percentil 90 de saida, **exatamente como medido**. Menos de 5
amostras em qualquer marcador recusa. Margem minima 6 dB, confortavel 12 dB
(`:22-23`), e a saida nao e rebaixada para fabricar margem (`:71-75`, comentario
no codigo). `relatorioDeTrilha` (`:112`) simula uma trilha real de RSSI antes de
posicionar a unidade no recinto.

### 4.4 BLE: o que existe e o que e plano

| Item | Etiqueta |
|---|---|
| `Tecnologia.BLE` como origem primaria de leitura | [codigo] [`Tecnologia.java:10`](../android/src/main/java/br/com/caracore/eco/dominio/Tecnologia.java) |
| `Leitura.ble(tag, zona, rssi, instante, leitor)` — fabrica normalizada, com `rssi` nulo quando o anuncio veio sem medida | [codigo] [`Leitura.java:50-52`](../android/src/main/java/br/com/caracore/eco/dominio/Leitura.java) |
| Deduplicacao de eco por `(tag, zona, leitor)`, com leitores diferentes contando como prova independente | [codigo] [`DeduplicadorLeituras.java`](../android/src/main/java/br/com/caracore/eco/dominio/DeduplicadorLeituras.java); caso G no replay de bancada |
| Tag por **objeto** (mesa, comanda, pulseira credenciada, cartao), servico UUID proprio, sem MAC de pessoa no caminho | **especificacao** o scanner ([`docs/00` secao 6](00-alinhamento-produto-e-arquitetura.md) — nao ha `sensor/` na arvore); **o criterio ja e [codigo]**, duas linhas abaixo |
| `FiltroDeVarredura.porServicoProprio(uuid, catalogo)` — o unico criterio construivel e o servico proprio de 128 bits; endereco de aparelho, UUID nulo, numero curto de 16 bits e escuta sem catalogo sao recusados com motivo nomeado, e o tipo nao tem como representar filtro por endereco | [codigo] [`FiltroDeVarredura.java`](../android/src/main/java/br/com/caracore/eco/dominio/FiltroDeVarredura.java); quem chama hoje e a cartilha, e a cadencia efetiva de quem chama continua onda 4 |
| `ScanThrottleGuard.planejar(radio, api, atividade, intervalo)` e `conflitoDeJanela(zona, plano)` — o orcamento de varredura da plataforma contra a cadencia pedida, e a conta de quantos milissegundos de atraso ainda deixam a zona confirmar entrada | [codigo] [`ScanThrottleGuard.java`](../android/src/main/java/br/com/caracore/eco/dominio/ScanThrottleGuard.java); numeros e fontes na secao 4.7 |
| Varredura em `foreground service` com tipo de servico e permissoes por API | **especificacao** — ha `AndroidManifest.xml` desde 29/11, mas ele **nao** pede permissao nenhuma e o servico escrito (`.aparelho.ServicoTurnoLocal`) e um `Service` comum, **sem** `foregroundServiceType`: a escolha e do dono (V-68). O que a plataforma exige esta escrito na secao 4.7 |
| Leitor BLE (`android/.../sensor/`) | **nao existe** — diretorio com zero arquivos |

O motor aceita a leitura por interface; quem enche a fila de leitura ainda nao foi
escrito. Isso e dito sem maquiagem porque e a lacuna mais provavel de ser lida como
"ja pronto".

### 4.5 Wi-Fi e rede local

**[codigo]** existe o rotulo e a regra de autoridade:
[`Tecnologia.java:5-12`](../android/src/main/java/br/com/caracore/eco/dominio/Tecnologia.java)
deja claro que leitura Wi-Fi **nunca abre sessao sozinha** — ela so corrobora
inventario. **[codigo]** tambem existe a chave de configuracao
`wifi_vizinhos_ligado` com `"0"` na primeira abertura
([`EsquemaBanco.java:341`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java),
`:394`).

**[nao existe]**: `Leitura.wifi()` (a fabrica tem `ble()` e `manual()`,
[`Leitura.java:41-48`](../android/src/main/java/br/com/caracore/eco/dominio/Leitura.java)),
nenhum contador de estacoes, nenhum cliente de rede local, nenhuma telemetria de
ponto de acesso. A divisao planejada esta em `docs/00` secao 6: modo `nosso`
(telemetria dos proprios pontos de acesso ou app de equipe) e vizinhos desligados
por padrao — e, se um dia forem ligados, **contagem agregada, nunca identidade**.

### 4.6 Traducao para os quatro sinais do Eco

Aqui mora o ponto mais facil de escrever uma mentira, entao vai em duas partes.

**[codigo]** — o insumo numerico. [`NivelAlerta.java:10-21`](../android/src/main/java/br/com/caracore/eco/dominio/NivelAlerta.java)
define cinco niveis como **fracao do limite do turno**, nao minuto absoluto, para o
mesmo conjunto de regras valar para almoco (45 min) e jantar (75 min):

| Nivel | Fracao | Rotulo | Pede som? |
|---|---|---|---|
| `OK` | 0,00 | `normal` | nao |
| `AVISO` | 0,80 | `aviso` | nao |
| `CRITICO` | 1,00 | `excedido` | sim |
| `EXTREMO` | 1,30 | `muito acima` | sim |
| `REVISAO` | — | `a confirmar` | sim |

As duas fracoes que alimentam o nivel saem do [`AvaliadorAlerta.java`](../android/src/main/java/br/com/caracore/eco/dominio/AvaliadorAlerta.java)
(255 linhas), no tique do motor e **nunca** na leitura de radio -- de proposito, para
o disparo depender do relogio de residencia e nao da cadencia do beacon:

- residencia: `fracao = duracaoMs / limite` → `NivelAlerta.de(fracao)` (`:103-104`);
- ocupacao: `NivelAlerta.de(inventario.ocupacaoFracao(capacidade))` (`:139`);
- observacao: `REVISAO` quando a sessao passa de `regra.limiteOverrideMs()` sem sinal
  (`:159-160`).

Duas regras de educacao tambem do codigo: cada alvo dispara **uma vez por nivel**, e
alerta resolvido morre na listagem mas fica no banco como prova (`:13-17`). A
conferencia de Little (inventario medio ≈ vazao × tempo de residencia, a equacao 4.5)
sai de [`EstatisticaResidencia.java:90`](../android/src/main/java/br/com/caracore/eco/dominio/EstatisticaResidencia.java),
com veredito em [`ResumoTurno.java:161-165`](../android/src/main/java/br/com/caracore/eco/dominio/ResumoTurno.java).
O estado honesto do detector tambem e codigo:
[`EstadoSessao.AGUARDANDO_CONFIRMACAO`](../android/src/main/java/br/com/caracore/eco/dominio/EstadoSessao.java)
— paramos de ver a tag e a sessao continua aberta; buraco de observacao nao e saida.

**[especificacao]** — a cor. O mapeamento para verde / amarelo / vermelho / cinza
esta em [`docs/00` secao 9.1](00-alinhamento-produto-e-arquitetura.md):

| Sinal | Formula documentada | Insumo em codigo hoje |
|---|---|---|
| Verde ● | `max(f_fluxo, f_ocup) < 0,80` | `NivelAlerta.OK` |
| Amarelo ▲ | `0,80 ≤ max(...) < 1,00` | `NivelAlerta.AVISO` |
| Vermelho ■ | `max(...) ≥ 1,00` (`EXTREMO ≥ 1,30` e o mesmo vermelho, com legenda "muito acima do limite") | `NivelAlerta.CRITICO`/`EXTREMO` |
| Cinza ◌ | `NivelAlerta.REVISAO` **ou** `radioConfiavel = false` | `REVISAO` existe; **`radioConfiavel` nao existe em codigo** (medido hoje: 0 ocorrencias) |

Duas lacunas que a tabela acima nao pode disfarcar. Os nomes `f_fluxo` e `f_ocup` da
formula **nao existem como identificadores em codigo** (medido hoje:
`grep -rEn "f_fluxo|f_ocup" android/src/main/java` devolve vazio): eles descrevem, em
`docs/00`, as duas fracoes que o `AvaliadorAlerta` calcula. E a diferenca exata entre a
conta estar pronta (esta) e a cor estar pronta (nao esta). A segunda lacuna e a propria
linha do cinza: `radioConfiavel` e insumo planejado, sem campo correspondente no dominio.

Medido hoje: **nenhum arquivo da arvore escolhe cor** — nao ha `res/values`, nao ha
`ui/`, nao ha `*.kt`. As cores aparecem em dois lugares e nenhum deles e o
aplicativo: a vitrine ([`index.html`](index.html)) e a tabela acima. O vermelho fica
reservado a risco fisico (lotacao/tempo) por decisao registrada em `docs/00` 9.2, e
o cinza **nunca** pode ser exibido como verde — faltar leitura nao e noticia boa.

### 4.7 Orcamento de varredura e ciclo de vida: o que a plataforma cobra

As secoes 4.2 e 4.6 fazem promessas sobre **chegada de amostra** ("3 amostras fortes em
6 s para entrar", "16 s sem sinal forte para sair"). Quem entrega amostra no celular nao
e a casa, e o Android: a plataforma limita quantas varreduras um app pode comecar por
janela de tempo, pode recusar o pedido, pode adiar a entrega, pode devolver resultado de
varredura anterior e pode matar o processo que escuta. Uma cadencia salva na loja que o
sistema nao cumpre nao aparece como "erro de configuracao": aparece como PERDA, como
RECUPERACAO ou como painel cinza, e a loja culpa o radio da pulseira. Esta secao existe
para essa troca de culpa morrer antes do salvar.

**[fato de plataforma]** — Wi-Fi, transcrito da pagina oficial
[`developer.android.com/develop/connectivity/wifi/wifi-scan`](https://developer.android.com/develop/connectivity/wifi/wifi-scan),
lida em 28/11/2026:

| Android | API | o que a pagina diz, literal |
|---|---|---|
| 8.0 / 8.1 | 26 / 27 | "Android 8.0 (API level 26) introduced restrictions regarding permissions and the allowed frequency of Wi-Fi scans." e "Each background app can scan one time in a 30-minute period." |
| 9 | 28 | "Android 9 (API level 28) tightened permission requirements and further limited the frequency of Wi-Fi scans." — "Each foreground app can scan four times in a 2-minute period." e "All background apps combined can scan one time in a 30-minute period." |
| 10 em diante | 29+ | "The same throttling limits from Android 9 apply. There is a new developer option to toggle the throttling off for local testing." |

Quatro consequencias que a mesma pagina deixa escritas e que viram conta, nao opiniao:

- o pedido de varredura **pode falhar por excesso de pedidos**: "Scan requests might be
  throttled because of too many scans in a short time", e "The device is idle and
  scanning is disabled";
- o resultado lido depois **pode ser velho**: "The returned scan results are the most
  recently updated results, which might be from a previous scan if your current scan
  hasn't completed or succeeded";
- do Android 10 em diante da para **nao gastar o proprio orcamento**: "Apps can passively
  listen to all scan completions on device by using the broadcast without issuing a scan
  of their own";
- em Android 9 (API 28) para frente, a varredura Wi-Fi **pede mais que permissao**:
  `ACCESS_FINE_LOCATION` **ou** `ACCESS_COARSE_LOCATION`, mais `CHANGE_WIFI_STATE`, mais
  "Location services are enabled on the device" — celular com localizacao desligada no
  balcao nao devolve vizinho nenhum, e isso e um motivo a mais para o contador de
  vizinhos continuar desligado por padrao (secao 4.5).

Contra o resultado velho, a arvore ja tem duas pecas que seguram o golpe: o cursor de
captura de [`RastreadorPresenca.java:91-95`](../android/src/main/java/br/com/caracore/eco/dominio/RastreadorPresenca.java)
devolve lista vazia para amostra mais antiga que a ultima ja vista (e conta isso em
`leiturasForaDeOrdem()`), e [`DeduplicadorLeituras.java:21-24`](../android/src/main/java/br/com/caracore/eco/dominio/DeduplicadorLeituras.java)
derruba duplicata da mesma `(tag, zona, leitor)` dentro de `janelaDuplicataMs` — 400 ms
no construtor sem argumento ([`:43-45`](../android/src/main/java/br/com/caracore/eco/dominio/DeduplicadorLeituras.java)).
O que nenhuma das duas faz, e nenhuma faria sem o carimbo de captura vindo certo, e
provar que o lote nao pertence a uma varredura anterior. Por isso o Wi-Fi continua sem
autoridade para abrir sessao sozinho.

**[fato de plataforma]** — BLE. A pagina
[`developer.android.com/develop/connectivity/bluetooth/ble/find-ble-devices`](https://developer.android.com/develop/connectivity/bluetooth/ble/find-ble-devices)
**nao publica numero de varreduras por janela**; ela da regras, textuais:

- "Because scanning is battery-intensive, you should observe the following guidelines:
  As soon as you find the device you want, stop scanning."
- "Never scan on a loop, and always set a time limit on your scan."

E a pagina
[`developer.android.com/develop/connectivity/bluetooth/ble/background`](https://developer.android.com/develop/connectivity/bluetooth/ble/background):

- "There is no limitation on using either of these APIs while the app is not visible, but
  they do both need your app process to be alive." — contorno publicado: chamar
  `startScan()` com `PendingIntent` em vez de `ScanCallback` quando o processo nao esta
  rodando;
- "Scheduling periodic scans to find devices is discouraged. That approach is less
  efficient because it starts the app process periodically regardless of whether a device
  is in range.";
- o aviso que trava a decisao de privacidade da casa, na mesma pagina: o
  `CompanionDeviceManager` tem "limited filtering and no support for non-bonded rotating
  MAC addresses", e "For BLE devices that use rotating Resolvable Private Addresses
  (RPAs), you must bond with the device using the `BluetoothDevice.createBond()` method".
  Pulseira de comanda descartavel nao se pareia, entao **o unico identificador que
  sobrevive a rotacao do endereco e o codigo que vai dentro do anuncio** — que e
  exatamente a ancora da tabela `tag` (secao 5.1). Filtrar por endereco nao identificar
  nada: so registraria que o fabricante mudou a estrategia de privacidade dele.

**[codigo]** — a conta dessas regras mora em duas guardas sem Android:

| Guarda | O que decide | Medido hoje |
|---|---|---|
| [`ScanThrottleGuard.planejar(radio, api, atividade, intervalo, escutaPassiva)`](../android/src/main/java/br/com/caracore/eco/dominio/ScanThrottleGuard.java) | devolve `Plano` com `intervaloEfetivoMs`, `varredurasPorJanela`, `janelaMs`, `gastaOrcamento`, `aprovado` e `motivo` nomeado. Sentinela `-1` (`SEM_LIMITE_PUBLICADO`) quando a pagina nao publicou numero: BLE sempre, Wi-Fi em primeiro plano nas API 26/27, e API abaixo de 26. A casa **nao inventa numero** onde a plataforma nao deu | 4/2 min em primeiro plano API 34 com pedido de 30 000 ms → `aprovado`; mesmo pedido com a tela fechada → `nao compra orcamento` + efetivo 1 800 000 ms |
| [`ScanThrottleGuard.intervaloMaximoDeChegada(zona)` e `conflitoDeJanela(zona, plano)`](../android/src/main/java/br/com/caracore/eco/dominio/ScanThrottleGuard.java) | teto de atraso entre amostras com que a zona ainda confirma: `min(janelaEntrada/(votosEntrada-1), janelaSaida/(votosSaida-1))`; acima do teto, recusa com a zona nomeada | `padraoRecinto` (3 votos em 6 s, 2 votos em 16 s) → **3 000 ms**; 8 000 ms de cadencia → conflito nomeado com "cinza por falta de leitura"; zona de 1 voto so → teto `MAX_VALUE`, cadencia nao trava nada |
| [`FiltroDeVarredura.porServicoProprio(uuid, catalogo)`](../android/src/main/java/br/com/caracore/eco/dominio/FiltroDeVarredura.java) | o unico criterio construivel e o servico proprio de 128 bits. Recusa com motivo: endereco de aparelho, UUID nulo, numero curto de 16 bits, forma fora de 8-4-4-4-12, catalogo ausente. `deveFicarMudo()` diz "sem tag ativa, nem escutar" | `dependeDeEnderecoFisico()` e `false` por construcao — o tipo nao tem campo de endereco; as 4 recusas estao travadas por assercao |

O piso de 1 000 ms por amostra (`PISO_CASA_INTERVALO_MS`) nao e numero da plataforma: e o
mesmo piso que [`PoliticaSessao.java:21-23`](../android/src/main/java/br/com/caracore/eco/dominio/PoliticaSessao.java)
ja exige para a amostragem do inventario, agora declarado tambem para o radio.

Quem chama as duas guardas hoje e so a cartilha
[`ResilienciaVarreduraTest.java`](../android/src/test/java/br/com/caracore/eco/dominio/ResilienciaVarreduraTest.java)
(22 casos dos 234 da corrida do `rodar-testes-unitarios.bat`, recontados 28/11/2026 na onda da faixa, na do convite, na da linha de operacao e na das alavancas e do raio). O chamador real — o leitor BLE da onda
4 e a tela de limites da onda 5 — ainda nao existe, e isto **[nao existe]** declarado na
secao 9, nao um detalhe de implementacao adiado.

Os tres acertos mais recentes da cartilha existem porque a pagina da plataforma da dois
comportamentos com o mesmo numero, e conta sem assercao muda de mao em silencio. Cada um
foi medido por mutacao temporaria na propria guarda (28/11/2026), com o arquivo restaurado
ao byte depois e o portao reconfirmado em verde:

- `segundoPlanoNoAndroid80E81DaNumeroPorApp` — em segundo plano nas API 26 e 27 o numero
  publicado e **1 varredura por 30 minutos por app**; do Android 9 em diante e **1 por 30
  minutos somada entre todos os apps do aparelho**. Os dois ramos devolvem o mesmo teto
  numerico (1 800 000 ms), entao o que separa os comportamentos e o motivo escrito no
  `Plano`. Sem assercao sobre a frase, apagar o ramo do 8.0/8.1 corria verde.
- `bandeiraDeEscutaPassivaNaoMudaNadaEmBle` — o comentario de `planejar` promete que a
  bandeira de escuta passiva vale so para Wi-Fi, porque em Bluetooth nao ha varredura
  alheia para colher. Reaproveitar o parametro no ramo BLE troca o orcamento (a sentinela
  `-1` vira 4 por 2 minutos) e o plano inteiro muda de motivo.
- As quatro recusas de entrada vazia — `radio`, `atividade`, `zona` e `plano` — entraram no
  caso que ja barrava `apiNivel` 0 e intervalo negativo. Sem elas, um chamador desatento
  receberia uma conta bonita para uma situacao que nao existe, que e o pior resultado
  possivel para a tela de limites.

**[especificacao]** — o que o manifesto e o servico tem de entregar para o radio
continuar de pe com a tela apagada. Desde 29/11 existe `AndroidManifest.xml` e existe um
`Service` (`.aparelho.ServicoTurnoLocal`, `exported=false`), mas nenhum dos dois declara
`foregroundServiceType`, permissao ou provedor: a escolha e do dono (V-68) e a varredura nem
nasceu. Cada linha tem a fonte e o que a plataforma faz se
faltar; as tres primeiras vem de
[`developer.android.com/about/versions/14/changes/fgs-types-required`](https://developer.android.com/about/versions/14/changes/fgs-types-required),
a ultima de
[`developer.android.com/develop/ui/compose/notifications/notification-permission`](https://developer.android.com/develop/ui/compose/notifications/notification-permission),
ambas lidas em 28/11/2026:

| Exigencia | Desde | O que acontece sem ela |
|---|---|---|
| escolher um tipo de servico adequado ao uso — a casa planeja `connectedDevice`, que a propria pagina aponta como o tipo para "interactions with external devices that require a Bluetooth, NFC, IR, USB, or network connection" | o atributo `android:foregroundServiceType` existe desde o Android 10; mirar Android 14 obriga a escolher tipo | `MissingForegroundServiceTypeException` ao chamar `startForeground()` |
| declarar a permissao do tipo (`FOREGROUND_SERVICE_CONNECTED_DEVICE`) | Android 14 | "If you call `startForeground()` without declaring the appropriate foreground service type permission, the system throws a `SecurityException`" |
| cumprir ao menos uma condicao de capacidade do tipo `connectedDevice`: declarar uma de `CHANGE_NETWORK_STATE` / `CHANGE_WIFI_STATE` / `CHANGE_WIFI_MULTICAST_STATE` / `NFC` / `TRANSMIT_IR`, **ou** ter concedida uma de `BLUETOOTH_CONNECT` / `BLUETOOTH_ADVERTISE` / `BLUETOOTH_SCAN` / `UWB_RANGING`, **ou** chamar `UsbManager.requestPermission()` | Android 14 | "If your app doesn't fulfill all of the runtime requirements for starting a foreground service, the system throws a `SecurityException` after you call `startForeground()`... might cause your app to crash" |
| pedir e obter as permissoes **antes** de `startForeground()`, e declarar os tipos usados no Play Console (Policy > App content) quando o alvo e API 34+ | Android 14 | "Permissions must be requested and granted *before* the app attempts to call `startForeground()`"; sem a declaracao de tipo no console, o pacote nao passa na loja |
| `POST_NOTIFICATIONS` pedida como permissao de execucao | Android 13 (API 33) | o servico **roda** sem ela ("Apps don't need to request the `POST_NOTIFICATIONS` permission in order to launch a foreground service"), mas em instalacao nova "notifications are off by default" e, com a permissao negada, "they still see notices related to foreground services in the Task Manager but don't see them in the notification drawer" |

A ultima linha e a que mais engana em loja: a notificacao fixa da sessao ativa, que e
pilar de convivencia (o celular da loja tem de mostrar que esta escutando), pode estar
**funcionando e invisivel**. Duas consequencias para a onda 5, ja registradas aqui para
nao virarem surpresa depois: pedir a permissao de notificacao na primeira sessao ativa,
com o motivo na tela, e nunca depender da bandeja para dizer que o app esta escutando — o
estado visivel tem de estar na propria tela do Eco.

**O que esta secao nao prova.** Os numeros acima sao transcricao de pagina oficial, nao
medicao em aparelho: nesta arvore nao ha `sensor/` e nao ha celular na bancada. Ha
`AndroidManifest.xml` desde 29/11, mas ele ainda nao declara varredura nenhuma
(0 linhas `uses-permission`). Quando o leitor BLE nascer, a primeira tarefa dele e chamar
`planejar()` com a API real do aparelho em que roda e gravar o `motivo` que a guarda
devolver; se a plataforma mudar o orcamento, muda-se o numero em um arquivo e a cartilha
aponta a divergencia — ela nao se descobre em campo, com o recinto cheio.

## 5. Privacidade por design e limites do Android

### 5.1 O modelo de credencial

O Eco nao mede pessoas: mede **objetos credenciados da sessao** — mesa, comanda,
cartao, pulseira. Isso nao e slogan de pagina, e uma linha de DDL **[codigo]**:

```
unidade TEXT NOT NULL CHECK (unidade IN ('MESA','COMANDA','CARTAO','OBJETO'))
```

em [`EsquemaBanco.java:74`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java) (o trecho
esta com o alinhamento em colunas da DDL resumido aqui; a guarda e literal).
A tabela `tag` tem oito colunas (`id`, `codigo`, `unidade`, `codigo_objeto`,
`rotulo`, `ativa`, `cadastrada_em`, `observacao`), e nenhuma delas e de pessoa. O
cabecalho do mesmo arquivo (`:25`) grava a regra: "nada de nome de pessoa em lugar
nenhum; as chaves sao as do mundo fisico".

Duas guardas que completam o desenho **[codigo]**:
`abrirSomenteComCatalogo = true` ([`PoliticaSessao.java:41`](../android/src/main/java/br/com/caracore/eco/dominio/PoliticaSessao.java))
significa que tag sem cadastro gera **leitura avulsa**, nao visita — uma pulseira
solta no recinto nao inventa cliente; e `Confianca` ([`Confianca.java:8-23`](../android/src/main/java/br/com/caracore/eco/dominio/Confianca.java))
vai escrito no registro separando "o que eu vi" de "o que eu chutei", com
`INFERIDA` **fora** da media do turno por construcao (`contaParaEstatistica()`).

### 5.2 Por que o Eco nao captura nem identifica terceiros na rua

Tres razoes, e elas sao independentes — o que faz a afirmacao sobreviver mesmo
quando uma delas for contestada:

1. **Nao escutamos o que nao e nosso.** O plano e filtro por UUID de servico
   proprio (`ScanFilter`), entao o app nao coleciona anuncios aleatorios de quem
   passa **[especificacao]** [`docs/00` secoes 6 e 11](00-alinhamento-produto-e-arquitetura.md).
   Nao ha scanner escrito que prove isso ainda — a secao 9 nomeia a ausencia.
2. **O endereco MAC rotativo do Android invalida a ideia como identificador.**
   O Android randomiza o endereco MAC usado nas sondas de Wi-Fi desde o API 23,
   passou a randomizar por rede conectada no API 29 e, com o novo conjunto de
   APIs de Bluetooth (API 31+), entrega enderecos privativos rotativos no resultado
   do scan. **[fato de plataforma, nao medido nesta arvore]** Um MAC visto na rua
   nunca e chave estavel de pessoa: na melhor das hipoteses e instavel, e na pratica
   nem se tenta associa-lo a ninguem. A casa nao usa MAC como chave em lugar nenhum
   **[codigo]**: nao existe campo, coluna nem parametro com isso (comando na
   secao 8) -- e **nao depende** do rotacionar do sistema para proteger quem passa:
   a decisao de nao escutar anuncios de terceiros e da casa, nao do fabricante.
   Para a parte de Bluetooth, a frase literal da pagina da plataforma ("no support
   for non-bonded rotating MAC addresses" e "you must bond with the device" para RPA)
   esta transcrita com URL na secao 4.7, e ela virou tipo: `FiltroDeVarredura` nao
   representa criterio por endereco.
3. **O canal nao esta ligado a casca.** Existe cliente HTTP para o manifesto,
   mas a casca nao o chama nem pede permissao de internet; nao ha analytics nem
   Firebase **[codigo]** (secao 3.4). A URL do manifesto e fixa, sem consulta,
   sem fragmento e sem dado do aparelho, assercao feita na bancada **[codigo]**
   [`ProvaCanalAtualizacao.java:527-533`](../ferramentas/ProvaCanalAtualizacao.java).

Rastreamento passivo de estranhos, perfil de deslocamento e "contagem de quem nao
esta no evento" nao sao funcionalidades desligadas: **nao estao previstas**, e o
modelo de dados nao tem onde guarda-los.

### 5.3 Limites e permissoes do Android

**[especificacao] — `AndroidManifest.xml` existe desde 29/11**
(`android/src/main/AndroidManifest.xml`, lido no pacote por `aapt2 dump badging`: **0** linhas
`uses-permission`), entao nenhuma permissao esta pedida em lugar nenhum ainda. A tabela abaixo e o que
a casa planeja pedir, com o motivo de cada uma e o degrau de API:

| Permissao | Desde | Para que | Nota da casa |
|---|---|---|---|
| `BLUETOOTH_SCAN` | API 31 (Android 12) | ler a tag BLE | pedir com `neverForLocation` onde o fabricante permite: scan sem transformar radio em localizacao da pessoa |
| `BLUETOOTH_CONNECT` | API 31 | conectar/parear a tag propria | so com dispositivo da sessao |
| `BLUETOOTH_ADVERTISE` | API 31 | anunciar um servico BLE | **nao pretendida hoje**: o Eco le, nao anuncia |
| `NEARBY_WIFI_DEVICES` | API 33 (Android 13) | contar estacoes na rede local para corroborar inventario | tambem com `neverForLocation`; depende de decisao D sobre vizinhos |
| `ACCESS_FINE_LOCATION` | qualquer | historicamente exigida para BLE scan em alguns fabricantes | **ultima opcao**: so onde o fabricante exige, nunca por reflexo |
| `REQUEST_INSTALL_PACKAGES` | API 23 (Android 6) | abrir o instalador a partir do aviso de atualizacao | so se o dono ligar a checagem; "fontes desconhecidas" e escolha explicita no aparelho |
| `FOREGROUND_SERVICE` (+ tipo) | API 29/31 | manter a varredura viva com tela apagada | servico visivel, com tipo declarado — nada de servico invisivel; o tipo planejado e `connectedDevice`, e a lista do que falta para ele nao estourar esta na secao 4.7 |
| `FOREGROUND_SERVICE_CONNECTED_DEVICE` | API 34 (Android 14) | permissao especifica do tipo de servico | normal, concedida na instalacao e nao revogavel pelo usuario; sem ela o `startForeground()` responde `SecurityException` |
| `CHANGE_WIFI_STATE` (e `ACCESS_COARSE_LOCATION` onde o app ainda usa varredura Wi-Fi propria) | API 26+ | pedir a varredura da rede local para corroborar inventario | a pagina do Wi-Fi exige permissao **e** servicos de localizacao ligados no aparelho a partir do API 28; mais um motivo para o modo vizinho continuar desligado por padrao (secao 4.5) |
| `POST_NOTIFICATIONS` | API 33 (Android 13), pedida em execucao | mostrar a notificacao fixa da sessao ativa e o aviso de atualizacao | o servico roda sem ela, mas em instalacao nova a notificacao nasce desligada e, negada, o aviso do servico sai no Gerenciador de tarefas e nao na bandeja — ver secao 4.7 |

O que o modelo de operacao **nao** permite, escrito para o auditor nao ter que
deduzir: sem credencial da sessao nao ha serie; sem serie nao ha identificacao de
pessoa; e a pulseira descartada encerra a serie do objeto. Base legal e finalidade
unica estao em [`docs/00` secao 11](00-alinhamento-produto-e-arquitetura.md).

### 5.4 O que a casa ainda nao decidiu

A escolha de `minSdk` esta aberta (**D-1/D-2** em
[`docs/01` secao 8](01-canal-de-atualizacao-gateway.md)) e ela puxa o resto: Ed25519
na caixa de seguranca do Android tem recorte de versao, e `NEARBY_WIFI_DEVICES` e
`neverForLocation` moram em API alta. Este documento **nao** inventa numero de
versao minima para parecer fechado.

## 6. Cadeia de distribuicao e atualizacao soberana

### 6.1 Uma chave de liberacao por linha, duas portas para o mesmo arquivo

| Porta | Endereco | Dono do endereco escrito |
|---|---|---|
| Loja da casa | `https://download.caracore.com.br/eco/caracore-eco-<versionName>.apk` | [`FichaDaLoja.java:30-50`](../android/src/main/java/br/com/caracore/eco/atualizacao/FichaDaLoja.java) |
| Canal (aviso assinado) | `https://github.com/chmulato/caracore-eco/releases/latest/download/latest.json` | [`PlanejadorDeCanal.java:91`](../android/src/main/java/br/com/caracore/eco/atualizacao/PlanejadorDeCanal.java), string fixa. **(Trocado em 05/12/2026: ate as 13:05 locais a linha era a `:66` e devolvia `https://api.caracore.com.br/releases/eco/latest.json`; o porque e o que foi medido estao em `docs/01` secao 15.8. `ManifestoEco.APP_ID` nao entra mais nesse endereco.)** |

Os dois enderecos acima estao em **codigo**, nao em documento de arquitetura. A
vitrine (`index.html`) descreve o mesmo par e traz a etiqueta de estado
`data-estado="pacote-publicado"` desde 30/11/2026; o contrato (`dist/README.md`)
nao carrega etiqueta nenhuma — ele lista os arquivos da pasta e de onde sai cada
numero da ficha. **(Medido em 05/12/2026, secao 15.8 do `docs/01`: a vitrine nunca escreveu
o caminho do manifesto. Ela tem 12 enderecos externos distintos (15 ocorrencias) em 8 hosts
-- loja, Central do download, Wiki, CSO, transporte, pagina da release no GitHub, licenca
`opensource.org` e o proprio `eco.caracore.com.br` -- e nenhum deles e o do `latest.json`,
entao a troca da linha `PlanejadorDeCanal.java:91` nao deixou frase vencida ali. O que ficou
vencido foi `dist/README.md`, superficie do Release Builder, declarado e nao editado.)**

**A ancora** **[codigo]**
[`FichaDaLoja.java:102-112`](../android/src/main/java/br/com/caracore/eco/atualizacao/FichaDaLoja.java)
→ chamada por [`ManifestoEco.java:384`](../android/src/main/java/br/com/caracore/eco/atualizacao/ManifestoEco.java) **(numero corrigido em 05/12/2026: no HEAD da passada a chamada estava na `:368`, nao na `:349` -- o ponteiro ja estava 19 linhas para tras quando esta onda o achou -- e a onda somou +16; conteudo identico)**:
se o host anunciado e a loja da casa, o `apkUrl` **tem** de ser o nome canonico
(`caracore-eco-<versionName>.apk`) no caminho canonico (`/eco/`); diferenca gera
`RecusaCanal` com o campo `apkUrl` e com o esperado na mensagem. Host de fora da
loja que ja esta na lista da casa passa sem ancora
([`ManifestoEco.java:68-73`](../android/src/main/java/br/com/caracore/eco/atualizacao/ManifestoEco.java)).

O motivo nao e estetica: um pacote plantado no servidor certo, com `sha256` e
`sizeBytes` honestos sobre ele, passaria em todas as outras conferencias — a
assinatura cobre o que quem assina escreveu, nao a identidade do nome do arquivo.
A ancora fecha essa fresta. O `versionName` que vira nome de arquivo e vigiado
antes: limite de 40 caracteres e recusa de `/ \ : * ? < > |`, caractere de
controle, espaco e `..`
([`FichaDaLoja.java:61-82`](../android/src/main/java/br/com/caracore/eco/atualizacao/FichaDaLoja.java)).

### 6.2 O envelope assinado

```json
{ "payload": "<base64 dos bytes assinados>", "signature": "<base64 Ed25519>", "key_id": "opcional" }
```

**[codigo]** [`VerificadorDeCanal.java:15-17`](../android/src/main/java/br/com/caracore/eco/atualizacao/VerificadorDeCanal.java).
O payload viaja em base64 porque reescrever o JSON antes de assinar produz outro
documento: o app confere a assinatura **exatamente sobre aqueles bytes** e so depois
os interpreta (`:85-90`). Um espelho aberto sem envelope valido e ignorado pelo app,
e `key_id` e informativo — a chave que confere e a embutida no aplicativo (`:34`).

Campos do manifesto, regras e motivo de cada um:
[`docs/01` secao 2](01-canal-de-atualizacao-gateway.md) e o construtor em
[`ManifestoEco.java:90-105`](../android/src/main/java/br/com/caracore/eco/atualizacao/ManifestoEco.java).
`appId`, `channel`, `versionCode`, `versionName`, `apkUrl`, `sha256`, `sizeBytes`,
`publishedAt` (com `Z` de Greenwich obrigatorio), `minVersionCode` (nunca acima do
`versionCode` anunciado — bloqueio de downgrade) e `releaseNotes` opcional. Nao
existe construtor "meio preenchido": manifesto pela metade nao vira numero de tela.
O JSON e lido por um parser proprio e rigido
([`LeitorJson.java`](../android/src/main/java/br/com/caracore/eco/atualizacao/LeitorJson.java),
353 linhas, motivo em `docs/01` secao 4).

### 6.3 Ed25519 no aparelho

**[codigo]** [`ChaveDoCanal.java`](../android/src/main/java/br/com/caracore/eco/atualizacao/ChaveDoCanal.java):
a chave publica embutida e uma constante em Java (`:38`), no formato
SubjectPublicKeyInfo (X.509) base64, aceitando as cercas de PEM (`:93-123`). Ela nao
serve para assinar nada, e nao ha segredo nela. A chave **privada** mora fora do
repositorio e nunca e versionada — o `.gitignore` barra `*.jks`, `*.keystore`,
`*.p12`, `*.pem`, `*.key` e `keystore.properties`, guarda provada em repositorio
descartavel ([`BUILD.md` secao 6](../BUILD.md)).

Por que constante e nao arquivo de chave: um recurso no pacote pode ser cortado ou
trocado sem que ninguem leia, e o `.gitignore` desta casa barra `*.pem` — uma chave
em arquivo seria barrada por engano ou exigiria excecao nominal. Compilada no
codigo, a falta da chave e **falha de build visivel** (racional no cabecalho
`:18-23`).

Hoje `CHAVE_PUBLICA_BASE64 = ""` **[codigo]** `:38`. Isso e o canal **recusando por
construcao**: `chavePublicaDoApp()` lanca `RecusaCanal` dizendo que o canal ainda nao
tem chave publica desta casa (`:56-62`), e o aplicativo que nascer sem essa linha nao
baixa pacote nenhum em vez de confiar em qualquer endereco que apareca na rede. Assim
que a chave de liberacao do Eco existir (decisao do dono, com custodia propria), o
campo e preenchido junto da primeira release.

### 6.4 SHA-256 na pasta privada, com descarte imediato

**[codigo]** [`ConferenciaDePacote.java`](../android/src/main/java/br/com/caracore/eco/atualizacao/ConferenciaDePacote.java):
roda dentro da pasta privada do aplicativo (`cacheDir` ou `filesDir`, `:14`), na
ordem tamanho → soma → veredito (`:58-79`):

1. o arquivo precisa existir na pasta privada e o `abrirDentroDaPasta` nao deixa
   nome com salto de pasta sair dela;
2. `sizeBytes` do manifesto confere byte a byte, ou **descarta** e recusa com o
   campo nomeado;
3. `sha256` confere em bytes com `MessageDigest.isEqual` (`:72`) — comparacao em
   tempo constante; o contrario e o jeito habitual de transformar uma verificacao
   criptografica em uma que vaza, bit a bit, quanto do chuto estava certo;
4. falhou qualquer uma das duas, o arquivo sai da pasta **imediatamente** (`:203`).

A mesma conta que uma pessoa faz com `sha256sum -c` tem porta aqui:
`conferirContraLinhaDeSomas` (`:88-98`) confere o arquivo contra a linha de
`SHA256SUMS.txt`. Se a promessa assinada do canal e a linha do arquivo de somas
apontam para o mesmo pacote, os dois caminhos tem de bater.

Os tres numeros publicados para cada pacote **[codigo]**
[`FichaDaLoja.java:42-45`](../android/src/main/java/br/com/caracore/eco/atualizacao/FichaDaLoja.java):

| Onde | O que diz | Quem confere |
|---|---|---|
| `apkUrl` + `sha256` + `sizeBytes` do manifesto | a promessa assinada | o app, antes de instalar |
| `SHA256SUMS.txt` na pasta `/eco/` | hex minusculo + dois espacos + nome, formato `sha256sum -c` | a pessoa que baixou (`certutil`/`sha256sum`), e o app pela linha acima |
| `CERT-FINGERPRINT.txt` na mesma pasta | impressao digital SHA-256 do certificado que assina o pacote | a pessoa; **e o Android na hora de instalar por cima** |

A terceira perna nao e conferida por codigo do app, e isso esta escrito no proprio
arquivo ([`ConferenciaDePacote.java:34-38`](../android/src/main/java/br/com/caracore/eco/atualizacao/ConferenciaDePacote.java)):
quem confere o certificado e o proprio Android; se a assinatura for de outra chave,
o sistema recusa e a base SQLite fica intacta. O que a casa garante em codigo e o
par arquivo + soma.

O arquivo de somas nasce de `ferramentas\gera-checksums.ps1`, que soma **so
baixaveis** (`*.apk`) e recusa inventar manifesto vazio — com `dist/` de hoje ele
diz `[NADA]` e sai com 1 **[codigo]**, medido na secao 7.
> **A ultima frase e da rodada de 28/11.** Em 30/11/2026, com dois `.apk` em `dist/`, a mesma
> ferramenta soma os dois e escreve `SHA256SUMS.txt` com saida 0; o `dist/SHA256SUMS.txt` versionado
> traz a linha do pacote publicado (`9aded617…` na 1.0.1). A recusa de manifesto vazio continua no
> codigo, e e ela que faz um `dist/` sem pacote dar saida 1 em vez de gerar arquivo mentiroso.

### 6.5 Instalacao nativa sem abrir a pasta para o sistema

**[codigo]** A decisao de seguranca mora longe do Android de proposito, para ser
testavel na bancada:
[`OrdemDeInstalacao.java:16-21`](../android/src/main/java/br/com/caracore/eco/atualizacao/OrdemDeInstalacao.java).
A regra dura e o **tipo do argumento**: construir uma ordem de instalacao exige um
`PacoteValidado`, e esse objeto so nasce dentro de `ConferenciaDePacote` no unico
caminho em que a soma conferiu. Nao ha construtor publico
([`PacoteValidado.java:27`](../android/src/main/java/br/com/caracore/eco/atualizacao/PacoteValidado.java),
pacote-privado) nem parametro booleano tipo "ja conferiu" que alguem possa acender
por engano. **Quem tenta pular a etapa nao erra em tempo de execucao: erra na
compilacao.**

Detalhes que a casa nao pode esquecer **[codigo]** `OrdemDeInstalacao:23-32`,
`:37-49`:

- endereco precisa ser `content://` — desde o Android 7 um `file://` entregue a
  outro app e barrado pelo proprio sistema (`FileUriExposure`), entao `file://`
  aparece como **recusa nomeada**, nao como opcao (assercao no instrumento:
  [`ProvaCanalAtualizacao.java:465`](../ferramentas/ProvaCanalAtualizacao.java)
  recusa autoridade de outro app);
- a autoridade tem de ser `br.com.caracore.eco.fileprovider` — autoridade de outro
  app significa que o pedido nao saiu daqui;
- `ACTION_VIEW` + `application/vnd.android.package-archive` +
  `FLAG_GRANT_READ_URI_PERMISSION` + `FLAG_ACTIVITY_NEW_TASK`.

A traducao para a plataforma esta em
[`aparelho/IntentDeInstalacao.java:66`](../android/src/main/java/br/com/caracore/eco/aparelho/IntentDeInstalacao.java),
que compila contra `android.jar` mas **so** e provada de fato no aparelho.
`PackageInstaller` em sessao (API 21+) e a alternativa que **nao foi adotada** nesta
etapa **[especificacao]** [`docs/01` secao 10](01-canal-de-atualizacao-gateway.md).
O XML do provedor (`res/xml/`) **[nao existe]**: a casca de 29/11 escreveu
`res/values/strings.xml` e **nenhum** `res/xml/file_paths.xml`. O app nao usa AndroidX; JUnit e
uma dependencia apenas de teste. O provedor que `IntentDeInstalacao` espera vem de
`androidx.core:core`, entao essa entrada nao e consequencia automatica.

### 6.6 O que a cadeia ainda nao tem

Nada nesta secao foi provado de ponta a ponta na rodada de 29/11: a chave publica do canal estava vazia (vencido em 05/12/2026 -- colada no tronco, campo na linha 46; as etiquetas publicadas seguem sem ela),
a custodia da chave real nao foi consultada nesta rodada e a validacao em aparelho fisico nao foi feita.
O projeto Gradle existe e gerou um `.apk` **de debug** v1; os testes Gradle e o lint ficaram vermelhos
(`BUILD.md` secao 10.6). Esse pacote nao entra em loja nem em canal. A fila esta em
[`docs/01` secao 13](01-canal-de-atualizacao-gateway.md).

****Re-medido 29/11, das 18:32 as 19:05** (janela medida pelo `mtime` dos logs
`ferramentas/out/v10-*.log`, `v10b-*.log`, `v10c-*.log`, `v10d-*.log` e das reexecucoes
`v13-*.log`, `v14-*.log`, `v15-*.log`, `v16-*.log`; texto em `BUILD.md` secoes 10.9, 10.10, 10.11 e
10.12). As tres frases acima, que sao da rodada das 14:37, foram vencidas:

- o `lint` fecha **0 erros / 18 avisos** (eram 4 erros), e as tres familias de conferencia de icone
  (`IconLauncherShape`, `IconDuplicates`, `MissingApplicationIcon`) estao em **zero**;
- `testDebugUnitTest` passou **251 testes / 0 falhas** na rodada congelada; o que pode ficar vermelho
  hoje e a **maquina** (o fork do Gradle sem reserva de memoria livre), nao o codigo, e a bancada da
  casa cobre o mesmo conjunto com `OK (251 tests)`. A distincao e gravada porque sem ela um leitor
  confunde JVM esgotada com produto quebrado. **Provada as 18:57, nao mais so afirmada:** com o language
  server do IDE fechado pelo dono (reserva livre de 281.896 KB para **4.376.384 KB**), o mesmo comando
  `--rerun-tasks` deu `BUILD SUCCESSFUL in 53s`, saida 0, `tests=251 failures=0 errors=0 skipped=0` em 11
  XML (`ferramentas/out/v14-testDebugUnitTest.log`); e os instrumentos da casa foram reexecutados na
  arvore ja reescrita em CRLF: `OK (251 tests)` com `Time: 7,414` e `PORTAO VERDE - 26 provas no banco,
  zero falhas`, ambos saida 0 (`ferramentas/out/v13-pos-checkout-com-memoria.log`), mais
  `validar-camada-dados.bat` em **96 verificacoes / 0 falhas** e `validar-canal-atualizacao.bat` em
  **132 verificacoes / 0 falhas**, ambos `PORTAO VERDE` com saida 0
  (`ferramentas/out/v16-camada.log`, `v16-canal.log`) -- os dois verdes sao da **arvore de trabalho**, e o
  tronco segue com o `58 / 7` conhecido (`docs/00` secoes 13.21 e 13.26);
- apareceu um `caracore-eco-release-unsigned.apk` de **221.860 bytes** (SHA-256 `af3fcdfb...13da1ab7`,
  gravado as 18:35:14) na area de saida do Gradle, e o veredito dele e
  `DOES NOT VERIFY / ERROR: Missing META-INF/MANIFEST.MF` com **saida 1** (medida as 19:02 com o contorno
  `java -Xmx96m -XX:+UseSerialGC -jar .../apksigner.jar`, em `ferramentas/out/v15-verify.log` e
  `v15-verify-certs.log`; `zipalign -c -v 4` pelo exe fechou `Verification successful`, saida 0, em
  `v15-zipalign-exe.log`): e prova de que a assinatura **falta**, nao um pacote distribuivel. A recusa de
  assinar sem `android/keystore.properties` (que nao existe) tambem foi **executada** as 18:58:
  `BUILD FAILED in 22s`, saida 1, `A assinatura de release exige android/keystore.properties` em
  `android\build.gradle` **line 29**, durante a avaliacao do projeto -- antes de qualquer compilacao --
  com uma segunda falha encadeada (`compileSdkVersion is not specified`) que e consequencia da primeira
  (`ferramentas/out/v14-ensaio-B-flag-sem-keystore.log`).

Continua valido, e e o ponto da secao: nenhum `.apk` em `dist/`, nenhuma etiqueta, nenhuma release,
nenhum acesso a custodia de chaves. Assinar e do dono; publicar e da frente de release.
> **Vencido em parte por 30/11/2026:** `dist/` tem dois `.apk` de release, existem as etiquetas `v1.0.0`
> e `v1.0.1` e as duas releases publicas estao no ar — tudo isso por pedido explicito do dono, com a
> custodia da chave fora deste repositorio. O que nao mudou e a ultima frase: assinar e do dono, publicar
> e da frente de release. Medicao na secao 13.28 do `docs/00`.

## 7. Compilar, auditar e testar

Comandos, pre-requisitos e o que fazer quando um portao fica vermelho estao em
[`BUILD.md`](../BUILD.md) (secoes 1 e 2). Os resultados abaixo foram **reexecutados
em 29/11/2026, das 14:37 as 14:39 local, nesta maquina, na arvore desta data** — nao copiados de execucao
anterior; os log tem nome (`ferramentas\out\gate-k\t12-*.log`) e o `sha256sum -c` do lote de **11**
caminhos foi conferido **11/11 `OK`** antes do disparo:

| Comando (raiz do repo) | Veredito historico das 14:37--14:39 | O que **nao** prova |
|---|---|---|
| `ferramentas\compilar-e-rodar-bancada.bat` | `verificacoes: 66 \| falhas: 0` → `PORTAO VERDE` (`t12-bancada.log`) | nada de Android: e conta pura, por replay de trilha de RSSI |
| `ferramentas\rodar-testes-unitarios.bat` | `OK (239 tests)` em 7,907 s → `PORTAO VERDE` (`t12-unitarios.log`; eram **234** na Onda I, e os 5 novos sao os cenarios compostos gravados na secao 13.22 do `docs/00`. A contagem se repete nas passadas, o relogio nao: 7,968 s, 7,704 s e 7,907 s) (historico da Onda I, reexecutada na arvore da vitrine congelada em **49** arquivos sujos pelo `sha256sum` dos proprios caminhos do `git status --porcelain -uall` — os 45 de codigo e instrumento da Onda H (39 em `android/src`, 6 em `ferramentas/`) mais `BUILD.md`, `docs/00`, `docs/02` e `docs/index.html` — e conferido 49/49 `OK` depois das cinco corridas; na Onda H a mesma corrida deu 7,785 s com 45 pinados. Os 73 casos novos somam exatamente as tres cartilhas da onda H, nenhum `.bat` foi editado para isso, e a Onda I **nao** escreveu cartilha: voltou 234 porque mexer so em superficie nao move o placar do dominio) arquivos sujos pelo `sha256sum` dos proprios caminhos do `git status --porcelain -uall` — os 45 de codigo e instrumento da Onda H (39 em `android/src`, 6 em `ferramentas/`) mais `BUILD.md`, `docs/00`, `docs/02` e `docs/index.html` — e conferido 49/49 `OK` depois das cinco corridas; na Onda H a mesma corrida deu 7,785 s com 45 pinados. Os 73 casos novos somam exatamente as tres cartilhas da onda H, nenhum `.bat` foi editado para isso, e a Onda I **nao** escreveu cartilha: voltou 234 porque mexer so em superficie nao move o placar do dominio) | a cartilha JUnit cobre `dominio/` (135, dos quais 19 da `LinhaDeOperacaoTest` e 73 das tres cartilhas da Onda H — `AlavancaDeAvaliacaoTest` 17, `RaioDeAcaoTest` 18, `LinhaDeCoberturaTest` 38), `atualizacao/ClienteDeCanalTest` (23, servidor em 127.0.0.1 — nunca `api.caracore.com.br`), `atualizacao/AvisoDeNovidadeTest` (32 casos da faixa, sem soquete) e `comum/ConviteDaCasaTest` (44 casos do cartao, sem soquete e sem `View`); nao cobre `aparelho/`, nem o aparelho em si — `FaixaDeAviso`, `CartaoDeConvite` e `CartaoDeCobertura` sao vistos apenas compilando, no passo `[2/3]` do portao do canal — as guardas de campo da secao 4.7 sao conta, nao radio medido em celular, `LinhaDeOperacao` e a conta da frase, nao o pixel de uma tela que ainda nao existe, e o canal real publicado so aparece na secao 3.1 do docs/01 |
| `ferramentas\validar-esquema.bat` | `PORTAO VERDE - 26 provas no banco, zero falhas` (`t12-esquema.log`) | comportamento do `EcoBanco` no celular (e SQLite de escritorio) |
| `ferramentas\validar-camada-dados.bat` | **`verificacoes: 96 \| falhas: 0` → `PORTAO VERDE`** (reconfirmado 29/11 as 14:38 em `ferramentas\out\gate-k\t12-camada.log`; eram `81 \| 0` de manha no `t3-camada.log` e `58 \| 7` na rodada de 28/11) | — (as 6 causas de 28/11 estao fechadas, e o buraco de emenda passou a ser cobrado pela regra D6 de `docs/00` secao 13.21; a regua continua valendo: **nada deve ser empacotado enquanto isto estiver vermelho** — e o numero do **tronco** ainda e `58 / 7`, `docs/00` secao 13.21) |
| `ferramentas\validar-canal-atualizacao.bat` | `verificacoes: 132 \| falhas: 0` → `PORTAO VERDE`, com `[2/3]` compilando os cinco arquivos de `aparelho\` contra `android-36` (`t12-canal.log`; a contagem do portao nao mudou na Onda H: nenhuma verificacao nova foi escrita ali, e `CartaoDeCobertura` entra so como arquivo que compila) | o aparelho: assinatura de release, FileProvider real, `download.caracore.com.br` no ar, e qualquer pixel do cartao ou da faixa |
| `powershell -NoProfile -File ferramentas\gera-checksums.ps1` | `[NADA] nenhum baixavel (*.apk) para somar` + saida 1 — **numero da rodada de 28/11**: este instrumento **nao** foi reexecutado na etapa de prontidao do empacotamento, porque o despacho dela proibe rodar a ferramenta de publicacao. Em 30/11 o `dist/SHA256SUMS.txt` do tronco ja traz as **duas** linhas (`1.0.0` e `1.0.1`), entao o `[NADA]` nao descreve mais a pasta | o artefato **nao** existe mais: ha dois `.apk` assinados; o que continua sem prova e o aparelho fisico |

O instrumento do canal e o que mais interessa a um auditor deste repo: 132
verificacoes em onze sessoes, sem rede e sem chave real, gerando par de chaves
Ed25519 descartavel na propria execucao e assinando os bytes que o app vai
conferir. "Sem rede" aqui vale para este instrumento: desde 28/11 o transporte
tem dono no codigo ([`ClienteDeCanal.java`](../android/src/main/java/br/com/caracore/eco/atualizacao/ClienteDeCanal.java)),
e ele e conferido em outra cartilha, a JUnit, contra um servidor que sobe em
127.0.0.1 dentro do proprio teste — o gateway publicado nao e chamado por
nenhuma prova desta bancada. A sessao 10 (`loja e gateway`, metodo `lojaEGateway()`)
confere o par loja × gateway e a vitrine lendo `docs/index.html` e `dist/README.md`
da arvore — pagina que promete pacote inexistente deixa de ser detalhe visual e
passa a ser portao vermelho. A sessao 11 (`cartao do aplicativo e vitrine`, metodo
`cartaoEsuperficiePublica()`) compara as palavras do `ConviteDaCasa` com as da
vitrine: os dois enderecos, os dois nomes longos, os dois rotulos de status, a
data-alvo, a frase de independencia e a ausencia dos dois vocabularios internos;
sao 12 assercoes, e nenhuma delas abre navegador nem mede pixel. O rodape do
instrumento conta 6 pacotes escritos na pasta de prova, 29 recusas com motivo
nomeado e a nota `k`, em linguagem de loja.

Conferencia do lado de quem baixou (Windows, Linux/macOS e assinatura):
[`dist/README.md`](../dist/README.md), secao "Como conferir, em cada sistema". Nao
se repete aqui para nao dividir a fonte de um procedimento.

Licenca **[codigo]**: [GPL-2.0-only](../LICENSE), copyright 2026 Cara Core
Informatica -- escolhida em 13/12/2026; a licenca anterior (MIT, desde 28/11/2026)
continua valendo para quem baixou os pacotes publicados antes da troca. O texto
integral oficial e os cabecalhos SPDX estao descritos na
[`BUILD.md` secao 5](../BUILD.md).

**Rodada v1 posterior (29/11/2026).** `assembleDebug` passou; `testDebugUnitTest` nao compilou e
nao executou testes, e `lint` apontou 4 erros e 19 avisos. Os cinco `.bat` passaram: dados 96 / 0,
unitarios 239 testes, bancada 66 / 0, esquema 26 / 0 e canal 132 / 0. A soma do APK de debug foi
conferida e as 101 entradas congeladas permaneceram identicas; isso nao prova instalacao em aparelho
nem pacote de release. As duas verificacoes Gradle vermelhas foram corrigidas na raiz no mesmo dia
(descodificador da casa no lugar do `java.util.Base64` e servidor de bancada sobre `ServerSocket`);
o placar da rodada corrigida esta em [`BUILD.md` secao 10.7](../BUILD.md): testes Gradle **251 / 0
falhas**, lint **0 erros / 19 avisos**, dados 96 / 0, bancada 66 / 0, esquema 26 / 0, unitarios
**OK (251)**, e o APK de bancada regravado em **161.655 bytes** com SHA-256
`2d01f6815887aa968ced13cc13f38c97d5561538fd9292525ab5629ac8a4e92b`. Na mesma
rodada o portao de canal voltou **132 / 10**, e as dez falhas sao promessas lidas na vitrine, que foi
reescrita por outra frente no meio da rodada e publicada: o arquivo em disco e o blob de `8f7a75b`
("docs(vitrine): reorganiza a loja do Eco para leitura em 5 segundos", 16:22:10), `+155/-244` linhas
contra o HEAD local e 23.906 bytes, sem o host da loja, sem o caminho `/eco/` e sem os seis `data-campo`
que o instrumento cobra. As duas promessas de honestidade que a pagina nova manteve (declaracao
`sem-pacote` e nenhum link `.apk`) seguem `ok`. Com a vitrine do congelamento, na mesma arvore da uma
copia fora do repo, o portao fecha **132 / 0**
(`ferramentas/out/v2-prova-vitrine-congelada.log`). A vitrine nao foi tocada aqui.
Resultados e logs completos da rodada v1: [`BUILD.md` secao 10.6](../BUILD.md).

**Rodada do pacote (29/11, 18:32--18:38).** A pergunta desta rodada nao era "compila?", e sim "o
artefato de bancada e estavel, e o que falta para assinar?". `assembleDebug` respondeu `BUILD SUCCESSFUL
in 34s` com `packageDebug`/`createDebugApkListingFileRedirect`/`assembleDebug` **`UP-TO-DATE`**, e o APK
de bancada continuou **286.022 bytes** / SHA-256 `469528406dba...54193` / gravado as 17:32:48, com
`dist/SHA256SUMS-bancada.txt` conferindo `OK` (de dentro de `dist/`, onde os caminhos gravados vivem) e as
dez entradas do pacote **10 IGUAL / 0 DIFERE**. `lint` fechou **0 erros / 18 avisos**. `testDebugUnitTest`
saiu **1** por reserva de memoria esgotada na maquina -- seis forkes sem heap, nenhum resultado escrito,
nenhuma assercao vermelha -- e o mesmo conjunto passou na bancada da casa (`OK (251 tests)` em 7,15 s) e
isolado no Gradle (`OK (1 test)`). No caminho da assinatura, duas medicoes valem registro -- com a origem
corrigida abaixo: a primeira (a flag) so foi **executada** as 18:58 e a segunda (o veredito do
`apksigner`) so ganhou log as 19:02; na janela das 18:32 as duas estavam **lidas no codigo**, nao medidas.
A flag sem
`android/keystore.properties` recusa **antes** de compilar (saida 1, frase
`A assinatura de release exige android/keystore.properties`), e `assembleRelease` sem a flag produz um
pacote que o `apksigner` chama de `DOES NOT VERIFY` -- entao o gate de recusa funciona e o pacote
"pronto para assinar" nao esta assinado. Uma pegadinha de conferencia apareceu aqui e esta gravada: no
pacote de release o AGP **encurta os caminhos de recurso**, entao procurar `mipmap` na lista do `.apk`
devolve zero sem que falte icone; a ancora honesta e o `aapt2 dump xmltree` (`icon(0x01010002)`) com as
cinco linhas `application-icon-*` do `badging`. Para o aparelho: `adb devices -l` vazio (saida 0), `adb`
fora do PATH, `sqlite3` fora do PATH e **0** chamadas de `Log.` em `android/src/main` -- por isso o
roteiro de dez passos e escrito em torno do painel do app, do `dumpsys package`, da captura de tela e do
`run-as`, na [`BUILD.md` secao 10.9](../BUILD.md). Diagnostico e tabela do trio:
[`BUILD.md` secao 10.10](../BUILD.md).

**Aviso de instrumento para quem for conferir soma depois desta data.** As 18:37 do mesmo dia um
`checkout` de outra frente regravou a arvore suja em CRLF (`core.autocrlf=true` e nenhum
`.gitattributes` -- a decisao V-48, do dono), e os sumarios congelados as 17:32 passaram a dar diferenca
**so de EOL** em **13** caminhos de 112: com o `CR` removido, cada um devolve exatamente o hash
congelado, entao nada de conteudo se moveu (`docs/index.html` e o caso mais claro: disco `aad375c0...`
contra pino `6a1e065b...`, iguais fora o CRLF). A regua viva passou a ser
`ferramentas/out/v11-congelado.sha256` (112 `OK`, saida 0), e o episodio esta contado com numero em
[`BUILD.md` secao 10.11](../BUILD.md).

**Fecho da rodada (18:55--19:05), com a maquina liberada.** O dono fechou o language server do IDE e a
reserva livre de commit subiu de 281.896 KB para **4.376.384 KB**. Na arvore reescrita em CRLF, os quatro
portoes da casa foram reexecutados e passaram: `rodar-testes-unitarios.bat` → `OK (251 tests)` com
`Time: 7,414` (saida 0), `validar-esquema.bat` → **26 provas / zero falhas** (saida 0)
(`ferramentas/out/v13-pos-checkout-com-memoria.log`), `validar-camada-dados.bat` → **96 verificacoes /
0 falhas** (saida 0) e `validar-canal-atualizacao.bat` → **132 verificacoes / 0 falhas** (saida 0)
(`ferramentas/out/v16-camada.log`, `v16-canal.log`). O `testDebugUnitTest` do Gradle -- que as 18:33 tinha
morrido por reserva -- rodou o **mesmo comando** e deu `BUILD SUCCESSFUL in 53s`, saida 0, com
`tests=251 failures=0 errors=0 skipped=0` em 11 XML (`ferramentas/out/v14-testDebugUnitTest.log`), e o
ensaio da flag sem `android/keystore.properties` foi **executado**: `BUILD FAILED in 22s`, saida 1, em
`android\build.gradle` line 29 na fase de avaliacao, com a segunda falha (`compileSdkVersion is not
specified`) sendo cascata da primeira (`ferramentas/out/v14-ensaio-B-flag-sem-keystore.log`). O veredito do
pacote sem assinatura ganhou log proprio as 19:02 (`DOES NOT VERIFY / ERROR: Missing
META-INF/MANIFEST.MF`, saida 1, e `zipalign -c -v 4` com `Verification successful`, saida 0 --
`v15-verify.log`, `v15-verify-certs.log`, `v15-zipalign-exe.log`), porque o log das 18:36 so tinha a queda
do `apksigner` com `EXITCODE_VERIFY=0` gravado por cima: **saida zero de processo que nao nasceu nao e
veredito**. A regua de 112 caminhos ficou `OK=112 MOVEU=0` em todas as aberturas e fechamentos, o APK de
bancada seguiu `469528406dba...54193` das 17:32:48, `dist/SHA256SUMS-bancada.txt` conferiu `OK` (saida 0)
e zero crash log voltou para a raiz. Nada foi desativado, nenhum caso retirado, nenhum arquivo de codigo
editado nesta passada. Texto com todas as medicoes:
[`BUILD.md` secoes 10.10, 10.11 e 10.12](../BUILD.md).

## 8. Reproduzir a auditoria em seis comandos

Todos rodados da raiz do repositorio, na Git Bash do Windows, com saida medida hoje.

```bash
# 1. So existe UM cliente de rede no codigo do app (esperado hoje, 28/11: 10 linhas em
#    2 arquivos — 8 em atualizacao/ClienteDeCanal.java, 2 em atualizacao/ManifestoEco.java
#    que sao URI de parse e nao transporte; e 1 unica linha de openConnection no repo)
grep -rn "java\.net\|HttpURL\|Socket" android/src/main/java
grep -rc "openConnection" android/src/main/java/br/com/caracore/eco/atualizacao/ClienteDeCanal.java

# 2. Android so em aparelho/ (esperado: saida vazia)
grep -rn "^import android" android/src/main/java --include=*.java | grep -v "/aparelho/"

# 3. Nenhum identificador de pessoa ou do aparelho em coluna, campo ou parametro (esperado: vazio)
grep -rniE "imei|msisdn|advertisingid|android_id|mac_address|cpf|passaporte" \
  android/src/main/java --include=*.java | grep -viE "primeiro|primeira"

# 4. As guardas do esquema que a pagina nao mostra (v3, 11/12/2026: 12 tabelas, 5 visoes e
#    16 indices = 15 `CREATE INDEX` + 1 `CREATE UNIQUE INDEX` parcial; a primeira contagem
#    imprime 13 porque um javadoc de EsquemaBanco cita `CREATE TABLE IF NOT EXISTS`)
grep -c "CREATE TABLE" android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java
grep -c "CREATE VIEW"  android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java
grep -c "CREATE INDEX" android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java
grep -c "CREATE UNIQUE INDEX" android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java

# 5. O esqueleto de radio e de tela e realmente vazio (re-medido 29/11: sensor=0, ui=0 e
#    comum=3 — comum esta no tronco desde 7501f35. A linha de baixo mudou de expected:
#    era 0 arquivos de AndroidManifest.xml / gradle / .kt na arvore; com a casca de 29/11
#    sao **4** sem o `build/` (`.gradle`, `build.gradle`, `settings.gradle`,
#    `src/main/AndroidManifest.xml`) e **7** contando os intermediarios do Gradle,
#    entao o filtro abaixo passou a fazer parte da prova)
for d in sensor ui comum; do printf "%s=%s\n" "$d" \
  "$(find android/src/main/java/br/com/caracore/eco/$d -type f 2>/dev/null | wc -l)"; done
find android ! -path "*/build/*" \( -name "AndroidManifest.xml" -o -name "*.gradle*" -o -name "*.kt" \) | wc -l

# 6. As guardas de campo da secao 4.7 sao conta pura e ainda nao tem chamador fora
#    da cartilha (esperado: 0 em cada arquivo; e 3 nomes, sendo a cartilha um deles)
grep -c "^import android" android/src/main/java/br/com/caracore/eco/dominio/ScanThrottleGuard.java \
  android/src/main/java/br/com/caracore/eco/dominio/FiltroDeVarredura.java
grep -rl "ScanThrottleGuard\|FiltroDeVarredura" android/src | sed 's|.*/||' | sort
```

Depois, os seis instrumentos da secao 7 — a saida de cada um e numerada e tem
veredito em uma linha (`PORTAO VERDE` / `PORTAO VERMELHO` com o motivo), codigo de
saida 0/1/2.

## 9. Lista fechada: o que nao existe hoje

Escrita nominalmente para ninguem procurar. Cada item e **[nao existe]**; o parente
planejado esta indicado.

| Ausencia | Onde moraria | Planejado em |
|---|---|---|
| Permissao pedida de fato no `AndroidManifest.xml` | `android/src/main/AndroidManifest.xml` | onda 4 — o manifesto **existe** desde 29/11 e tem **0** linhas `uses-permission` (medido no `aapt2 dump badging` do pacote) |
| `res/values` com cores semanticas, `res/layout`, `res/xml` (provedor de arquivos) | `android/src/main/res/` | onda das telas — `res/values/strings.xml` **existe** desde 29/11, com os 2 rotulos do manifesto; `layout/`, `xml/` e `mipmap-anydpi-v26/` seguem com 0 arquivos. **Saiu desta lista o `res/mipmap-*`**: as cinco densidades existem desde a onda do icone de 29/11 17:32, com 10 PNG gerados do mascote (`BUILD.md` secao 10.8); o que continua ausente e o **icone adaptativo** (`mipmap-anydpi-v26/` com camadas `foreground`/`background`), que depende da paleta formal da casa -- decisao V-17 a V-24 |
| ~~`androidTest/` (teste instrumentado contra o `EcoBanco` num aparelho)~~ **existe desde 30/11/2026** | `android/src/androidTest/java/br/com/caracore/eco/aparelho/EcoBancoInstrumentadoTest.java` | **saiu desta lista**: 9 casos rodando no AVD API 33 (8 com codigo `0`, 1 pulado por premissa de motor SQLite) — `BUILD.md` secao 10.13 |
| Leitor BLE / varredura em foreground service | `.../eco/sensor/` | onda 4 |
| Quem chama as guardas de campo (o `ScanThrottleGuard` e o `FiltroDeVarredura` da secao 4.7) fora da cartilha de testes | `.../eco/sensor/` (onda 4) e tela de limites em `.../eco/ui/` (onda 5) | ondas 4 e 5 |
| Contador de estacoes / telemetria de ponto de acesso | `.../eco/sensor/` | onda 4 |
| `Leitura.wifi()` | `.../eco/dominio/Leitura.java` | onda 4 |
| `radioConfiavel` (insumo do sinal cinza) | `dominio/` ou `dados/` | onda 4/5 |
| Qualquer codigo que escolha cor de mascote | `.../eco/ui/` | onda 5 |
| Tela de liga/desliga a checagem do canal | `.../eco/ui/` | onda 5 — nao ha escolha persistida hoje |
| O cartao de convite colado numa `Activity` de verdade, e a escolha de recolhimento guardada entre sessoes | `.../eco/ui/` (tela) + chave de configuracao em `dados/` | onda 5 — `ConviteDaCasa` nao inventa chave nenhuma, e `CartaoDeConvite` so traduz estado para widget |
| `CHAVE_PUBLICA_BASE64` preenchida | `.../eco/atualizacao/ChaveDoCanal.java` | decisao do dono com a frente de release — a condicao "primeira release" venceu-se (ha `v1.0.0` e `v1.0.1` publicadas) e a chave segue `""` em `:37`, entao o canal continua recusando por construcao |
| Chave de liberacao do Eco (`*.jks`) | fora do repositorio | decisao do dono |
| ~~`caracore-eco-<versao>.apk`~~ **existe desde 30/11/2026** | `dist/` + release | **saiu desta lista**: `caracore-eco-1.0.0.apk` e `caracore-eco-1.0.1.apk` em `dist/` (gitignored) e nos ativos das duas releases; a validacao de bancada que era o portao fechou com abertura limpa no AVD |
| ~~`SHA256SUMS.txt` e `CERT-FINGERPRINT.txt` reais~~ **existem** | `dist/` | **sairam desta lista**: versionados desde `28712ec`, com a certidao propria da 1.0.1 em `dist/CERT-FINGERPRINT-1.0.1.txt` |
| Pacote publicado no gateway (`latest.json` do Eco) | `api.caracore.com.br` | fila de liberacao — continua **ausente**, medido 30/11/2026: `…/releases/eco/latest.json` responde 404 `no_release`. Release no GitHub **nao** e gateway no ar |
| Migracao de esquema (`onUpgrade`) | `.../eco/aparelho/EcoBanco.java` | primeira versao com `VERSAO` maior que o gravado no aparelho. **A condicao "primeira versao publicada" se antecipou** (duas releases no ar, 30/11/2026) e o `VERSAO` continua `1`, entao a recusa proposital segue valendo de fato — o texto da excecao e que esta desatualizado |
| ~~Etiquetas `v*` e qualquer release~~ **existem** | GitHub | **sairam desta lista**: `v1.0.0` (29/11) e `v1.0.1` (anotada `c789316` sobre `775af8d`, 30/11), ambas releases publicas com a 1.0.1 marcada *Latest*. Criar etiqueta e publicar seguem sendo decisao e ato do dono, nao deste repo. O Pages, que era a outra ausencia desta linha, **deixou de ser ausencia** na rodada de 28/11: a API do repo responde `status: built` com `cname: eco.caracore.com.br` ([`BUILD.md` secao 8](../BUILD.md)) |
| Loja publicada igual ao disco | `origin/master` | **falta enviar** o corte desta rodada: o dominio ja responde `200` e serve o blob antigo, ainda com a dupla Gaspar + Eco e ainda dizendo que o endereco "nao resolve" ([`BUILD.md` secao 8, passo 5](../BUILD.md)) |
| Agenda de transacoes futuras (o que a Onda G pediu para ler) | `dados/EsquemaBanco.java`, como 12a tabela `agendamento` | **nao aprovado.** O Caminho 1, decidido pelo dono em 28/11/2026, recusa esse dado por nome em `dominio/LinhaDeOperacao.semAgendaDeTransacoes()`; o roteiro do que mudaria se um dia for aprovado esta na secao 9.2 |
| O painel mostrando o raio declarado e o estado das duas alavancas (o cartao de cobertura colado numa `Activity`) | `.../eco/ui/` | onda 5 — `dominio/LinhaDeCobertura` ja decide a frase, e `aparelho/CartaoDeCobertura` so traduz estado para widget: a unica prova que este repo tem dele e que **compila** no `[2/3]` |
| Quem entrega o valor de `wifi_vizinhos_ligado` lido da tabela `config` para a alavanca | `.../eco/dados/` (leitor de `config`) | onda 3 (a camada, `96 / 0` desde 29/11/2026) com a onda 4 por cima — o interprete do valor ja existe em `dominio/AlavancaDeAvaliacao.deChaveWifi`, o que falta e a entrega |
| Coluna de distancia em `zona` (o metro do raio declarado virar dado gravado) | `dados/EsquemaBanco.java:46-69` | **nao aprovado, e nao executado.** O roteiro com o que ela move no esquema (`VERSAO`, `onUpgrade`, as contagens pinadas) esta em `docs/00` secao 13.15 |

### 9.1 Divergencias lidas nesta rodada, declaradas em vez de escondidas

- **Nenhuma chave de configuracao guarda a cadencia de varredura que a secao 4.7
  confere.** [`EsquemaBanco.java:336-361`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java)
  declara 15 chaves (eram 12 quando esta linha foi escrita, em 29/11; a 15a,
  `leitura_bluetooth_desejada`, entrou em 06/12), e a mais proxima,
  `amostragem_inventario_ms`, e o tique de
  agregacao do inventario — nao a chegada de amostra de radio (sao loops diferentes,
  como registra `docs/00` secoes 5 e 9.3). `ScanThrottleGuard.planejar()` recebe o
  intervalo como parametro, entao enquanto o leitor da onda 4 nao existir nao ha onde
  salvar o numero que a guarda confere. Nao se criou chave nova aqui: chave sem
  consumidor e exatamente o tipo de linha que este documento recusa.
- **`modo_ultra_economia` segue sem consumidor; `wifi_vizinhos_ligado` agora tem
  interprete, mas continua sem leitor.** Medido com
  `grep -rn "WIFI_VIZINHOS_LIGADO\|ULTRA_BAHIA" --include=*.java .`: ainda devolve so
  `EsquemaBanco` (escreve o padrao `"0"` na primeira abertura, `:394` e `:396`) e
  `ferramentas/ProvaCamadaDados.java` (confere o padrao) — 8 linhas nos mesmos 2
  arquivos. A Onda H de 28/11 mudou o outro lado da fila:
  [`AlavancaDeAvaliacao.java`](../android/src/main/java/br/com/caracore/eco/dominio/AlavancaDeAvaliacao.java)
  com `deChaveWifi(String)` e o dono do que `"0"`, `"1"` e um valor torto significam, e a
  frase do padrao da casa cita a propria chave (`semente do esquema:
  wifi_vizinhos_ligado = 0`). `dominio/` nao pode importar `dados/` (regra da secao 3.1),
  entao o que falta nao e interprete e **entrega**: alguem ler a linha da tabela `config`
  e passar o valor — o que e onda 3 (a camada, verde em `96 / 0` desde 29/11/2026) com a tela da onda 5 por cima.
  `modo_ultra_economia` continua sem interprete nenhum, e e a primeira coisa que as
  guardas da secao 4.7 vao encontrar quando o leitor nascer.
- **O raio de acao nao tem onde morar.** `zona` guarda a faixa calibrada em dBm
  (`EsquemaBanco.java:51-53`) e nenhuma das 15 chaves do esquema fala de distancia,
  portanto nao ha coluna onde gravar o metro. `dominio/RaioDeAcao` declara o valor em
  memoria, com a origem escrita na frase (`declarado pelo operador`), e recusa converter
  sinal em metros porque as duas constantes da formula de propagacao nao estao medidas em
  lugar nenhum deste repo. O roteiro de uma coluna nova, com o que ela move no esquema,
  esta em `docs/00` secao 13.15. Nao se abriu coluna nesta onda pelo mesmo motivo de
  sempre: decisao sem dono e o que este documento recusa, e aqui a decisao ja tem dono.
- **A soma aproximada entre `CONFIRMADA` e `CORROBORADA` nao tem dono escrito.** As pecas
  existem, e cada uma conta uma coisa: `LinhaDeCobertura.texto()` monta o veredito de **um**
  item, `Inventario` da presentes e pendentes de confirmacao por zona,
  `SerieOcupacao.contagemEm(instante)` da a serie de ocupacao. O que nao existe em
  `dominio/` e alguem somando os vereditos da linha de cobertura para a frase "quantas mesas,
  com que grau de certeza": `confirmadas` somado com `corroboradas` nao aparece em lugar
  nenhum. **[especificacao]** na vitrine, **[nao existe]** no codigo, e quem colar isso na
  tela da onda 5 decide em que unidade o numero ainda e honesto. A vitrine nao promete numero
  antes disso desde a secao 13.17 do `docs/00`.
- **Sem escuta ligada nao ha numero, e isso ja tinha dono mas nao tinha frase.**
  `AlavancaDeAvaliacao.modoDeEscuta()` devolve `SEM_ESCUTA` quando as duas alavancas estao
  desligadas e a linha escreve `nada_colhendo` em vez de zero. A regra so aparecia na lista de
  vereditos da vitrine; a onda da secao 13.17 a levou para a abertura da secao `#cobertura`
  (`docs/index.html:184`), porque ninguem vai procurar na lista de estados para descobrir que o
  aparelho precisa estar no recinto e escutando. **Os dois ponteiros estao vencidos (`H3`, corrigido
  em 05/12/2026 com o laudo
  [07-laudo-homologacao-2026-12-05.md](07-laudo-homologacao-2026-12-05.md)):** medido na arvore
  `65eaa5c`, `grep -c 'id="cobertura"' docs/index.html` da **0**, a linha `:184` e CSS de tabela, e a
  palavra `escuta` tem **0** ocorrencias na pagina — ou seja, o espelho desta frase hoje existe **so
  aqui e no codigo**. O que a vitrine diz de parecido, em linguagem de loja, esta em
  `#como-eco-ajuda` (`docs/index.html:349`, medir presenca e fluxo na cobertura) e em `#privacidade`
  (`docs/index.html:468`, conta aparelhos e nao pessoas, com tempos como estimativa). **Vencido em
  parte pela reescrita comercial de 29/11/2026:** aquela lista nao tem mais os sete nomes de codigo,
  e na pagina de hoje nao tem nenhum dos cinco rotulos — o espelho esta no ponto seguinte.
- **Sete vereditos no codigo; a vitrine nao mostra rotulo nenhum: o espelho so existe aqui.**
  **[codigo]** A pagina chegou a listar, na reescrita comercial de 29/11/2026 (secao 13.18 do
  `docs/00`), `Contado como fato`, `Contado com reserva`, `Contado como incerto`, `Etiqueta fora do
  cadastro` e `Nada colhendo` em `docs/index.html:219-229`. **O ponteiro esta vencido (`H3`, corrigido
  em 05/12/2026 com o laudo
  [07-laudo-homologacao-2026-12-05.md](07-laudo-homologacao-2026-12-05.md)):** medido na arvore
  `65eaa5c`, aqueles cinco rotulos tem **0** ocorrencias na pagina, a palavra `veredito` tambem, e as
  linhas `:219-229` sao CSS/SVG. A tabela que o lojista ve hoje esta em `#disponibilidade`
  (`docs/index.html:472`) e fala em pacote publicado, nao em estado de contagem. O `enum` nao mudou e continua com sete estados
  ([`dominio/LinhaDeCobertura.java:45-46`](../android/src/main/java/br/com/caracore/eco/dominio/LinhaDeCobertura.java)):
  `CONFIRMADA` e o fato; `CORROBORADA` e a reserva; `AGUARDANDO`, `AMBIGUA` e `FORA_DO_RAIO` caem no
  incerto; `ITEM_NAO_CADASTRADO` e a etiqueta fora do cadastro; `NADA_COLHENDO` e o nada colhendo. O
  agrupamento e de apresentacao, nao de modelo: `ehIncerto()`
  ([`LinhaDeCobertura.java:250`](../android/src/main/java/br/com/caracore/eco/dominio/LinhaDeCobertura.java))
  devolve verdadeiro para os **seis** estados que nao sao `CONFIRMADA`, inclusive os dois que
  tiveram rotulo proprio quando a pagina os listava, e `pedeAtencaoDoOperador()` e um terceiro recorte
  (`AGUARDANDO`, `NADA_COLHENDO`, `ITEM_NAO_CADASTRADO`). Quem ler os cinco rotulos historicos como
  cinco estados vai errar a conta — na pagina de hoje nao ha nem rotulo nem nome de codigo, e a frase
  tecnica que eles sustentavam continua aqui.
- **O nome do constante `CHAVE_ULTRA_BAHIA`** ([`EsquemaBanco.java:343`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java))
  nao bate com a string que ele guarda, `modo_ultra_economia`: quem procurar "economia"
  no codigo acha a chave de configuracao e nao acha o constante. Ficou declarado em vez
  de consertado de passagem porque a rodada que fechou a camada (29/11/2026, `81 / 0` no fechamento; a
  secao 7 desta pagina aponta o reexecutado `96 / 0`)
  era da regra D6, nao da renomeacao, e este arquivo nao e da presente rodada. A renomeacao e local — dois
  arquivos citam o nome — e nao muda comportamento nenhum.
- **22 linhas de codigo com acento**, contra a convencao de ASCII declarada em
  [`BUILD.md` secao 9](../BUILD.md). Medido com
  `LC_ALL=C grep -rnP '[^\x00-\x7F]' android/src/main/java --include=*.java` (21) +
  `ferramentas/ReplayBancada.java` (1). Recontado na onda do convite (28/11/2026):
  continua 21 + 1, e `android/src/test` esta em 0 — os 44 casos novos e os tres
  arquivos de `comum/` sao ASCII puro. Fora do alcance daquele comando, os scripts
  tem **exatamente 1** linha com acento, em
  `ferramentas/rodar-testes-unitarios.bat` (a palavra "senao" acentuada num
  comentario herdado de onda anterior, `grep -rnP` sobre `*.bat` e `*.ps1`). Nenhum
  instrumento reprova isso hoje, e
  nada muda o comportamento — mas um auditor que le a regra e depois o codigo
  precisa saber que ela nao esta sendo cumprida em tudo.
- **`docs/00` escrevia `retencao_amostas_dias`** (secao 7, decisao gravada numero 2)
  contra o `retencao_amostras_dias` do codigo
  ([`EsquemaBanco.java:337`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java)).
  Quem copiasse a chave do documento nao ia encontrar a linha na tela de configuracao.
  **Corrigido nesta rodada (28/11/2026):** recontado com o padrao `retencao_amostr`
  em `docs/` e `android/src`, o resultado e **4 linhas e uma unica grafia** — a do
  codigo. Uma das quatro linhas e o proprio padrao citado nesta caixa, entao quem rodar
  o comando vai ver o documento responder por si. O que continua valido contra troca de
  numero de linha: esta caixa nomeia a secao e a decisao, nao a linha, porque a propria
  rodada de hoje empurrou o paragrafo para baixo.
- **A onda do convite abriu o portao da camada de dados e ele parou de compilar.**
  `ferramentas\validar-camada-dados.bat` compila `ferramentas\*.java` inteiro, e
  `ProvaCanalAtualizacao.java` agora le `ConviteDaCasa` — sem o pacote `comum\` na
  lista de fontes, o `[1/3]` devolveu 37 erros (`cannot find symbol: ConviteDaCasa`)
  e o portao nem chegou a medir o banco. **Corrigido na mesma rodada (28/11/2026):**
  `comum\` entrou na lista, o echo do `[1/3]` diz "convite da casa" e o bloco "O que
  isto NAO prova" declara por que o convite compila aqui sem ser provado aqui (quem
  prova e a sessao 11 do portao do canal). Depois do conserto o instrumento voltou a
  marcar **58 verificacoes com 7 falhas** — exatamente as 7 causas antigas, nenhuma
  nova. Licao registrada: todo instrumento que gloca `ferramentas\*.java` herda as
  dependencias de todo instrumento daquela pasta.
- **Erro de instrumento desta rodada, declarado:** contar fim de linha com
  `grep -c $'\r' arquivo` dentro do shell desta maquina devolve resultado falso — a
  barra-voltar e removida do comando antes do `grep`, o padrao fica vazio e casa com
  **todas** as linhas, o que faria qualquer `.java` parecer CRLF. A medida correta e
  `tr -cd '\r' | arquivo | wc -c` comparado com `wc -l`, e a vista do indice e
  `git ls-files --eol`. Medido assim: os `.java` e `.md` desta onda estao em LF e os
  cinco `.bat` em CRLF inteiro (160 linhas, 160 `CR` no `validar-camada-dados.bat`
  reescrito), ou seja, nada precisou ser convertido.
- O `apkanalyzer` **nao** imprime certificado na versao instalada nesta casa (responde
  `Verb must be one of: summary, file-size, ...`); o instrumento da linha e o
  `apksigner.bat` dos `build-tools`, chamado pelo caminho ([`BUILD.md` secao 6](../BUILD.md)).
- `certutil -printcert -jarfile` so le assinatura JAR (v1); pacote assinado em v2/v3
  responde "not signed", o que **nao** significa "sem assinatura".

### 9.2 Roteiro do esquema se a agenda de transacoes um dia for aprovada

Escrito em 28/11/2026, na onda que **recusou** o dado (Caminho 1, `docs/00` secao 13.14). Nada
disto foi executado: **as 11 tabelas e as 5 views continuam exatamente como estavam**, e esta onda
nao tocou em `dados/EsquemaBanco.java`. A secao existe para que a decisao futura nao precise
re-derivar do zero o que quebra junto.

Medido hoje, antes de qualquer hipotese:

- `dados/EsquemaBanco.java`: **11 `CREATE TABLE`** (`zona tag sessao segmento transicao leitura
  alerta regra_alerta periodo inventario_amostra config`), **5 `CREATE VIEW`**, **14
  `CREATE INDEX`**, e as 6 ocorrencias de "transacao" no `src/main` sao o sentido de transacao de
  banco (`emTransacao` em `aparelho/EcoBanco.java:205`, `dados/Executor.java:102`, chamada em
  `dados/ProjetorBanco.java:110`), nao de evento em calendario.
- O unico modelo de futuro que existe e `dominio/AgendaPeriodos` + `dominio/PeriodoOperacao`,
  gravado na tabela `periodo` e lido hoje so por `dominio/AvaliadorAlerta`.

O caminho, se e quando o dono aprovar:

1. **Tabela nova, 12a.** `agendamento(id, tipo, tag_id, zona_id, instante_alvo, dia_local,
   minuto_local, estado, origem, criado_em)` com `CHECK (tipo IN (...))` e `CHECK (estado IN
   (...))`. `dia_local`/`minuto_local` gravados **junto** do `instante_alvo` por causa da regra 4 do
   cabecalho de `EsquemaBanco`: o fuso do celular decide em que dia a conta cai, e o fuso muda com
   horario de verao. Nada de nome de pessoa (regra 3): a linha aponta para `tag`, nunca para quem
   esta por tras da tag.
2. **O instrumento de esquema fica vermelho de proposito, e isso e o sinal.** `ferramentas/
   prova-esquema.sql:16` fixa `= 11` tabelas, `:22` fixa `= 5` views e `:26` fixa `>= 14` indices
   por extenso. Tabela nova sem recontar essas tres linhas da o portao vermelho na primeira pasada —
   que e exatamente o comportamento que se quer: contagem de esquema e prova, nao comentario. Os
   numeros recontados vao para esta secao, datados.
3. **Migracao so quando houver versao publicada.** `aparelho/EcoBanco.java:125-128` (numeros
   lidos do arquivo em 30/11/2026) hoje **lanca**
   `UnsupportedOperationException` de proposito ("ainda nao existe versao publicada deste app").
   Enquanto isso for verdade nao ha migracao a escrever: o banco nasce do zero no aparelho. Se o Eco
   for publicado antes, `onUpgrade` passa a ser obrigatorio, com copia da base real fora do
   repositorio antes de testar — e a decisao e do dono, nao do codigo.
   **A condicao "se o Eco for publicado antes" venceu-se em 30/11/2026** (duas releases no ar, secao
   13.28 do `docs/00`), mas a obrigacao **nao** nasceu com ela: `EsquemaBanco.VERSAO` e
   `EcoBanco.VERSAO` seguem em `1` (`dados/EsquemaBanco.java:42`, `aparelho/EcoBanco.java:53`) e o
   `user_version` gravado no aparelho e 1, entao `onUpgrade` nunca e invocado. O que muda de estado e
   o texto da excecao, que hoje descreve um fato que nao existe mais; reescreve-se junto com a primeira
   tabela nova, nao antes.
4. **Escrita por `Executor.emTransacao`, dos dois lados.** A camada de dados tem uma interface
   (`dados/Executor.java`) com duas implementacoes (aparelho e bancada `ferramentas/
   ExecutorSqlite3.java`); tabela nova precisa das duas, senao o instrumento da bancada vira
   simulacro. A camada de dados, que era o vermelho velho deste item, fechou **81 verificacoes / 0
   falhas** de manha e foi reexecutada as 14:38 com **96 verificacoes / 0 falhas** em 29/11/2026
   (secao 7, `t12-camada.log`) — o que ainda segura uma tabela nova nao e mais o portao nem o
   projeto: o Gradle **existe** desde as 15:15 de 29/11 e o `assembleDebug` passou, entao o que falta
   e o **aparelho**. *(Isto estava assim quando foi medido em 29/11 e foi vencido no dia seguinte: o
   `EcoBanco` rodou fora da bancada — AVD API 33, `am start` com abertura limpa e leitura do arquivo
   criado pelo app — e o `androidTest/` desta casa **existe**, com
   `br/com/caracore/eco/aparelho/EcoBancoInstrumentadoTest.java`. O que continua faltando e o
   **aparelho fisico**: emulador nao mede disco real, lock sob radio pesado nem checkpoint de WAL com
   dias de historia. `BUILD.md` secoes 10.13 e 10.5.)*
5. **Leitura por um unico ponto, em `dominio/`.** O padrao da casa: a decisao em Java puro, provada
   em JUnit, e o widget em `aparelho/` apenas traduz. Aqui o leitor seria um irmao de
   `LinhaDeOperacao.proximaJanela(...)` sobre a fila de agendamentos, e o estado
   `TRANSACAO_NAO_MODELIZADA` se aposentaria nesse dia — junto com o caso de cartilha que hoje o
   trava, que vira o caso que prova o contrario.
6. **Tela de verdade so na onda 5.** `android/src/main/.../ui/` e `.../sensor/` tem **0 arquivos
   `.java`**. Desde 29/11 **ha** `AndroidManifest.xml` e Gradle, e a `Activity` que o manifesto lanca
   (`aparelho/TelaOperacaoLocal`) e montada em codigo para o operador ver o turno e o par
   arquivo x motor — nao e a tela do produto. Nada de um "widget de agenda" antes de `ui/` ter dono
   (`BUILD.md` secao 10.5).

O que a **Onda G** entregou, e nada alem disso: `dominio/LinhaDeOperacao.java` com quatro
estados (`PROXIMA_JANELA`, `NENHUMA_JANELA`, `DADOS_INDISPONIVEIS`, `TRANSACAO_NAO_MODELIZADA`), a
frase degrada `"dados indisponiveis (<motivo>)"` com o motivo sempre junto, e a recusa nomeada ao
pedido de agenda de transacoes. Cartilha: 19 casos; placar `rodar-testes-unitarios.bat` **OK (161
tests)**, antes 142. **Registro datado, nao a corrida de hoje:** na mesma data a Onda H levou o mesmo
instrumento a **OK (234 tests)** — os numeros vivos estao na tabela da secao 7.

## 10. Como este documento envelhece

- Data no topo e obrigatoria: cada resultado numerado vale para a arvore daquela
  data e foi produzido pelo comando citado ao lado dele.
- Quando a onda 4 (radio), a onda 5 (telas) ou a onda do Gradle fechar, as etiquetas
  **[especificacao]** e **[nao existe]** correspondentes sobem para **[codigo]** — e a
  secao 9 perde linhas, nao ganha asteriscos.
- Numero de instrumento nunca se copia de memoria de um documento para outro: se
  roda o instrumento de novo. E assim que `BUILD.md`, `dist/README.md`, `docs/00`,
  `docs/01` e este arquivo conseguem dizer o mesmo total sem um deles estar errado.
- Este arquivo nao e a fonte das decisoes de produto (isso e `docs/00`) nem do
  contrato do canal (isso e `docs/01`). Se qualquer um dos tres mudar de ideia, os
  outros dois se alinham a ele, e nao o contrario.
