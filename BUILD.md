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
| `ferramentas\rodar-testes-unitarios.bat` | a cartilha de testes do domínio (JUnit 4), com as classes descobertas no disco — criar um `*Test.java` novo já entra na corrida sem mexer em lista. Desde a rodada de resiliência de campo, `ResilienciaVarreduraTest` (20 casos) responde por quase metade da corrida: orçamento de varredura do Android, conflito entre cadência e janela da zona, e o filtro de varredura que não expressa endereço físico | `OK (41 tests)` em 0,519 s → `PORTAO VERDE` |
| `ferramentas\validar-esquema.bat` | a ordem de organização do banco contra SQLite de verdade: 11 tabelas, 5 visões, índices, padrões, as guardas que barram entrada impossível e as contas que as telas fazem | `PORTAO VERDE - 26 provas no banco, zero falhas` |
| `ferramentas\validar-camada-dados.bat` | ida e volta da camada de dados: escrever um turno inteiro, fechar, reabrir a partir do arquivo e conferir cada conta, mais as guardas do banco valendo para a escrita do app | **`verificacoes: 58 \| falhas: 7` → `PORTAO VERMELHO`** — a onda está aberta (transação por remessa em `ExecutorSqlite3`); nada deve ser empacotado enquanto isso estiver vermelho |
| `ferramentas\validar-canal-atualizacao.bat` | o canal de atualização de ponta a ponta, sem rede e sem chave real: assinatura Ed25519 sobre os bytes recebidos, espelho aberto ignorado, guardas de campo com nome, portão de versão (downgrade), SHA-256 na pasta privada com descarte imediato, `SHA256SUMS.txt`, ordem de instalacao e cadência offline-first; mais a sessão 10, que confere se a loja da casa e o gateway apontam para o mesmo arquivo e se a vitrine diz a verdade sobre o que ainda não existe | `verificacoes: 120 \| falhas: 0` → `PORTAO VERDE`, e `[ok] todo arquivo de aparelho\ compila contra o SDK` |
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
android/src/main/java/br/com/caracore/eco/dominio/   33 arquivos - a conta, sem Android
android/src/main/java/br/com/caracore/eco/dados/      4 arquivos  - EsquemaBanco (DDL), Executor, ProjetorBanco, RecomposerBanco
android/src/main/java/br/com/caracore/eco/atualizacao/ 10 arquivos - manifesto, Ed25519, SHA-256, cadência, ordem de instalação, ficha da loja
android/src/main/java/br/com/caracore/eco/aparelho/   2 arquivos  - EcoBanco e IntentDeInstalacao (só compilam contra o SDK)
android/src/main/java/br/com/caracore/eco/sensor/     0 arquivos  - esqueleto vazio (onda 4)
android/src/test/java/br/com/caracore/eco/dominio/    3 arquivos  - cartilha JUnit (41 testes)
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
2. no Pages do repositório, escolher a branch `master` e a pasta `/docs` — **não feito**: o endpoint
   do Pages ainda devolve `404` (site não configurado);
3. apontar o registro `eco.caracore.com.br` (a casa tem `gaspar.caracore.com.br`
   apontando hoje; `eco` ainda não responde — medido em 28/11/2026);
4. conferir depois: `curl -sI https://eco.caracore.com.br/` deve devolver 200 e o
   `CNAME` servido.

Passos 2, 3 e 4 não foram executados por quem escreveu este arquivo. O passo 1 foi executado pelo
dono e o primeiro envio por ele autorizado levou só código, textos e site: **nenhuma etiqueta,
nenhuma release, nenhum `.apk`, nenhum cambio de registro de dominio.**

## 9. Convenções que um estranho precisa saber antes de mexer

- O domínio **não importa nada do Android** (`grep -R "^import android"` em
  `dominio/` tem de voltar vazio). É isso que permite os instrumentos acima.
- Java 8 no domínio: sem `java.time`, sem `var`, sem record. O `--release 8` dos
  scripts é o que garante.
- Arquivos de código e script em ASCII sem acento; `.bat` com CRLF (Windows
  exige); `.java`, `.sql`, `.ps1` e os manifestos com LF. A página publicada em
  `docs/index.html` é prosa de loja e usa acentos, com `charset="utf-8"`.
- Instrumento de bancada tem banner no topo explicando o que faz, como usar e o
  que ele **não** faz, e saída com código 0/1/2. Verdict sempre em uma linha:
  `PORTAO VERDE` ou `PORTAO VERMELHO` com o motivo.
- Nada de número solto em documento: resultado de instrumento se escreve com a
  data da medição e o comando que o produziu.
