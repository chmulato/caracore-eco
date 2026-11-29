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
| JDK 17 (`javac`/`java` no PATH) | compilar o domínio e a cartilha de testes em Java 8 puro | os scripts avisam `[FALHA] nao encontrei o javac` e saem com 2 |
| JDK 15 ou mais novo, no mesmo JDK | o `Ed25519` da prova do canal (`KeyPairGenerator`/`Signature`) | `validar-canal-atualizacao.bat` avisa e sai com 2 quando o algoritmo não existe |
| `sqlite3.exe` (vem no Android SDK, em `platform-tools`) | abrir o banco de prova do esquema e da camada de dados | o script procura no PATH e depois em `%LOCALAPPDATA%\Android\Sdk\platform-tools` |
| JUnit 4 + `hamcrest-core` no cache local do Maven (`%USERPROFILE%\.m2\repository`) | rodar a cartilha sem Gradle | o script diz qual das duas jars faltou |
| PowerShell 5.1 (já vem no Windows) | gerar as somas SHA-256 do pacote | `powershell -NoProfile -Command "(Get-Command Get-FileHash).Name"` |
| `android.jar` de qualquer platform do SDK (opcional) | compilar `aparelho/` contra o SDK, no passo `[2/3]` dos portões | sem ele a linha é `[pulou]` — não é falha nem aprovação |

Nada aqui pede internet durante a execução dos instrumentos: eles só leem o que
já está no disco. As jars do JUnit vêm de qualquer build Maven anterior da casa.

## 2. Os seis instrumentos, e o que cada um prova

Rode da raiz do repositório. Todos devolvem 0 quando passam e 1 quando há
promessa quebrada (2 é falta de ferramenta).

| Comando | O que prova | Medido em 28/11/2026 |
| --- | --- | --- |
| `ferramentas\compilar-e-rodar-bancada.bat` | o motor de histerese e a conta de tempo de residência, por replay escrito de trilha de RSSI (oscilação, silêncio, emenda, passante, duplicata, Little, disparos, equação 4.5, catálogo) | `verificacoes: 66 \| falhas: 0` → `PORTAO VERDE` |
| `ferramentas\rodar-testes-unitarios.bat` | a cartilha de testes do domínio (JUnit 4), com as classes descobertas no disco — criar um `*Test.java` novo já entra na corrida sem mexer em lista. Desde a rodada de resiliência de campo, `ResilienciaVarreduraTest` (22 casos) responde por um sexto da conta do domínio: orçamento de varredura do Android, conflito entre cadência e janela da zona, e o filtro de varredura que não expressa endereço físico. Desde 28/11 entram aqui também `ClienteDeCanalTest` (23 casos), que sobe um servidor HTTP real em 127.0.0.1 dentro do próprio teste — o `ClienteDeCanal` é exercitado com soquete de verdade, nunca contra `api.caracore.com.br` — e `AvisoDeNovidadeTest` (32 casos), que é a cartilha do aviso de novidade: ela monta o resultado da consulta com manifesto assinado de verdade e confere o que a tela pode escrever (faixa, botão, painel, resumo de integridade, frase do pacote baixado) **sem abrir soquete nenhum** — e `ConviteDaCasaTest` (44 casos), a cartilha do cartão de convite: ela confere o que a tela pode escrever sobre o Eco e sobre a linha CSO (estados, rótulos, ressalvas, endereços pinados, frases de falha e de log, e os três limiares da legenda batidos contra `NivelAlerta`) também **sem abrir soquete nenhum** — e, na rodada das alavancas e do raio, `AlavancaDeAvaliacaoTest` (17), `RaioDeAcaoTest` (18) e `LinhaDeCoberturaTest` (38): as duas alavancas explícitas (Wi-Fi do local, Bluetooth da zona) com o teto de autoridade de cada uma, o raio de ação declarado por quem conhece o chão — com a conversão de sinal em metros recusada por nome — e a linha do painel que só firma o que o motor viu. Nenhuma das três abre soquete nem toca em `View` | `OK (234 tests)` em 7,785 s → `PORTAO VERDE` (135 de `dominio/` + 23 do canal + 32 da faixa + 44 do convite; as passagens da mesma corrida no mesmo dia marcaram 7,762 s, 7,36 s, 7,882 s e 7,785 s — o relógio varia, a contagem não; o caso de prazo de leitura custa os 6 s reais do timeout) |
| `ferramentas\validar-esquema.bat` | a ordem de organização do banco contra SQLite de verdade: 11 tabelas, 5 visões, índices, padrões, as guardas que barram entrada impossível e as contas que as telas fazem | `PORTAO VERDE - 26 provas no banco, zero falhas` |
| `ferramentas\validar-camada-dados.bat` | ida e volta da camada de dados: escrever um turno inteiro, fechar, reabrir a partir do arquivo e conferir cada conta, mais as guardas do banco valendo para a escrita do app. A lista de fontes inclui `comum\` porque este portão compila `ferramentas\*.java` inteiro, e o instrumento do canal lê as palavras do cartão — quem prova o cartão é a sessão 11 do portão do canal, não este | **`verificacoes: 58 \| falhas: 7` → `PORTAO VERMELHO`** — a onda está aberta (transação por remessa em `ExecutorSqlite3`); nada deve ser empacotado enquanto isso estiver vermelho |
| `ferramentas\validar-canal-atualizacao.bat` | o canal de atualização de ponta a ponta, sem rede e sem chave real: assinatura Ed25519 sobre os bytes recebidos, espelho aberto ignorado, guardas de campo com nome, portão de versão (downgrade), SHA-256 na pasta privada com descarte imediato, `SHA256SUMS.txt`, ordem de instalacao e cadência offline-first; a sessão 10, que confere se a loja da casa e o gateway apontam para o mesmo arquivo e se a vitrine diz a verdade sobre o que ainda não existe; e a sessão 11, que compara as palavras do `ConviteDaCasa` com as da vitrine lida de `docs/index.html` da árvore — os dois endereços, os dois nomes longos, os dois rótulos, a data-alvo e a ausência dos vocabulários internos (12 asserções). O transporte em si não passa por aqui: ele é conferido na cartilha JUnit da linha acima | `verificacoes: 132 \| falhas: 0` → `PORTAO VERDE`, e `[ok] todo arquivo de aparelho\ compila contra o SDK` — o `[2/3]` hoje compila **cinco** arquivos (`EcoBanco`, `IntentDeInstalacao`, `FaixaDeAviso`, `CartaoDeConvite` e `CartaoDeCobertura`); é o ponto mais perto de um "build do APK" que existe sem projeto Gradle, e garante escrita, não pixel |
| `powershell -NoProfile -File ferramentas\gera-checksums.ps1` | a soma SHA-256 dos baixáveis de `dist/`, no formato do `sha256sum -c` | somado contra arquivos reais: `[ok] 1 arquivo(s)`; contra `dist/` de hoje: `[NADA]` com saída 1 |

Quando um deles fica vermelho:

- **bancada / unitários** — leia a linha com o nome do caso. O domínio não tem
  Android, não tem tela e não tem thread: uma falha aqui é conta errada, não
  ambiente.
- **esquema** — leia a linha `[FALHA]` e o log em `out\esquema\prova.log`. Uma
  linha de `FOREIGN KEY constraint failed` em `out\esquema\prova-aviso.log` é
  **esperada** (é a recusa que a própria prova enfiou) e não conta como falha.
- **camada de dados** — as 7 falhas medidas em 28/11/2026 **não** são uma causa
  só: duas remessas barradas por `FOREIGN KEY constraint failed` (sessões 3 e
  6), um `Parse error: no such column: S1` (o `id` está sendo interpolado como
  literal SQL, sem aspa), uma visita que volta `EM_CURSO` na memória e
  `AGUARDANDO_CONFIRMACAO` no arquivo (sessão 6), o alerta reconhecido que
  continua na lista de abertos (sessão 7), a média de `INVALIDA` que volta nula
  (sessão 9) e um `NullPointerException` no teste de fuso (sessão 11). Nada é
  empacotado com isto aberto. O banco de prova fica em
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
android/src/main/java/br/com/caracore/eco/aparelho/   5 arquivos  - EcoBanco, IntentDeInstalacao, FaixaDeAviso, CartaoDeConvite e CartaoDeCobertura (só compilam contra o SDK; nenhum widget executa na bancada)
android/src/main/java/br/com/caracore/eco/sensor/     0 arquivos  - esqueleto vazio (onda 4)
android/src/main/java/br/com/caracore/eco/ui/         0 arquivos  - esqueleto vazio (onda 5)
android/src/main/java/br/com/caracore/eco/comum/      3 arquivos  - MarcaCaraCore (as palavras da marca num lugar só), RecusaConvite e ConviteDaCasa (o que o cartão do convite pode escrever sobre o Eco e sobre a linha CSO). Java puro, só `java.util`; não importa `atualizacao`, `dados` nem `dominio`
android/src/test/java/br/com/caracore/eco/dominio/    7 arquivos  - cartilha JUnit do domínio (135 testes: 13 do motor por replay, 22 das guardas de campo, 8 da sintonia de RSSI, 19 da linha de operação e 73 das alavancas, do raio e da linha de cobertura — 17 + 18 + 38)
android/src/test/java/br/com/caracore/eco/atualizacao/ 2 arquivos  - ClienteDeCanalTest (23 testes, servidor em 127.0.0.1) e AvisoDeNovidadeTest (32 testes, sem soquete)
android/src/test/java/br/com/caracore/eco/comum/      1 arquivo   - ConviteDaCasaTest (44 testes, sem soquete e sem `View`)
ferramentas/                                         12 arquivos  - os instrumentos acima e as provas de bancada
docs/                                                 6 arquivos  - alinhamento, canal, técnico, site, CNAME, .nojekyll
dist/                                                 1 arquivo   - o contrato do pacote
README.md  BUILD.md  LICENSE  .gitignore
```

Não existe `AndroidManifest.xml`, `build.gradle`, `settings.gradle`, wrapper do
Gradle nem `res/values` — e é por isso que os instrumentos chamam `javac`
direto em vez de `gradlew`. Isso muda na onda do Gradle, registrada no
documento de alinhamento.

## 4. Compilar o APK hoje

**Não dá.** O projeto de celular ainda não está escrito, então não há
`gradlew assembleDebug` para oferecer, e nenhuma página deste repositório
promete um `.apk`. O que existe de compilável hoje é o que roda fora do
celular, listado acima. Quando o Gradle entrar, esta seção passa a ter:
`compileSdk`/`minSdk`, o comando de build, o caminho do pacote gerado
(`android/app/build/outputs/apk/release/`) e o passo de cópia para `dist/`.

## 5. Licença

[MIT](LICENSE), copyright 2026 Cara Core Informática, escolhida por ser o padrão
de menor atrito para código aberto que pode ser usado em produto comercial e por
ser aceita pelos catálogos de app aberto. A troca por outra licença é reversível
enquanto não houver release, e toca **cinco superfícies**: `LICENSE`,
a seção "Licença" do `README.md`, o rodapé de `docs/index.html`, esta seção e o
catálogo de suporte da casa. Mudar a licença depois do primeiro pacote publicado
é decisão nova, não revisão: quem baixou sob MIT continua sob MIT.

## 6. Assinatura do pacote

A chave de liberação do Eco **ainda não existe**. As pastas de chave da casa têm
a do Gaspar (`gaspar-release.jks`, de 11/11/2026) e nenhuma do Eco. Criar essa
chave é pedido do dono, com custódia própria, e ela não entra neste repositório —
o `.gitignore` barra `*.jks`, `*.keystore`, `*.p12`, `*.pem`, `*.key` e
`keystore.properties`.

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

**A vitrine enquanto não há pacote.** `docs/index.html` declara
`data-estado="sem-pacote"` e a sessão 10 lê a página da árvore para conferir que
ela não tem nenhum link terminando em `.apk`, que os seis campos da ficha estão
presentes e que nada é carregado de outro servidor. Preencher a ficha antes de
existir o pacote, ou publicar o botão de download antecipado, deixa de ser
detalhe visual e passa a ser portão vermelho.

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

Os passos 2, 3 e 4 não foram executados por quem escreveu este arquivo, e o texto ficou uma tarde
dizendo que eles faltavam. O passo 1 foi executado pelo dono e o primeiro envio por ele autorizado
levou só código, textos e site: **nenhuma etiqueta, nenhuma release, nenhum `.apk`, nenhum cambio de
registro de dominio.**

## 9. Convenções que um estranho precisa saber antes de mexer

- O domínio **não importa nada do Android** (`grep -R "^import android"` em
  `dominio/` tem de voltar vazio). É isso que permite os instrumentos acima.
- Java 8 no domínio: sem `java.time`, sem `var`, sem record. O `--release 8` dos
  scripts é o que garante.
- Arquivos de código e script em ASCII sem acento; `.bat` com CRLF (Windows
  exige); `.java`, `.sql`, `.ps1` e os manifestos com LF. A página publicada em
  `docs/index.html` é prosa de loja e usa acentos, com `charset="utf-8"`.
  Exceção medida e declarada (28/11): **1** linha acentuada em
  `ferramentas\rodar-testes-unitarios.bat`, num comentário herdado de onda anterior;
  o código continua 21+1 linhas (contagem em `docs/02` seção 9.1).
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
