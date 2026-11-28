# CaraCore Eco — canal de atualizacao pelo Gateway

Especificacao do manifesto, verificacao criptografica no aparelho e abertura do instalador nativo.
Tudo que aqui aparece escrito **medido** tem o comando que o produziu na secao 11; o que nao tem
comando e intencao, e esta marcado como tal.

| Campo | Valor |
|---|---|
| Produto | CaraCore Eco (APK Android) |
| Pacote | `br.com.caracore.eco` |
| Repositorio | `D:\onedrive\dev\caracore-eco` — o **unico** repo tocado nesta onda |
| Data desta versao | 28/11/2026 |
| O que este doc fecha | formato do manifesto, envelope assinado, verificacao local (Ed25519 + SHA-256), cadencia offline-first, abertura do instalador |
| O que este doc **nao** fecha | a chave privada da casa (ainda nao existe), o `.apk`, etiquetas, releases, qualquer configuracao no servidor `api.caracore.com.br` |
| Restricoes vigentes | sem `git push`, sem tags, sem releases, sem gerar `.apk`; sem telemetria obrigatoria; nenhum identificador pessoal do dispositivo sai do aparelho |
| Irmao de casa | mesmo desenho de envelope da linha Gaspar (`caracore-mascote`, `tools/gaspar_channel.py` + `gaspar/updates.py`): payload em base64, assinatura Ed25519, `key_id` informativo, espelho aberto. Muda o `appId` e o caminho |
| Codigo deste doc | `android/src/main/java/br/com/caracore/eco/atualizacao/` (9 arquivos) e `.../aparelho/IntentDeInstalacao.java` |

---

## 1. Regra mae

Tres frases, e o resto do documento sao consequencias delas:

1. **Nada e executado porque o gateway respondeu.** A resposta da rede e dados, nao instrucao.
2. **A unica autoridade e a assinatura Ed25519 sobre os bytes que chegaram**, conferida com a chave
   publica embutida no aplicativo — nao com uma chave que a propria mensagem sugira.
3. **O que falha a conferencia desaparece antes de virar opcao na tela.** Sem "instalar assim
   mesmo", sem "ignorar aviso", sem cache do pacote recusado.

A consequencia pratica para quem opera a loja: uma queda de energia no meio do download, um
roteador que devolve pagina de captive portal, um espelho adulterado e um manifesto velho
reenviado por engano produzem todos o mesmo resultado — o Eco continua na versao que ja esta no
aparelho, e diz por que.

## 2. O manifesto: o que o canal promete, campo por campo

Endpoint (fixo no codigo, compilado em `PlanejadorDeCanal.enderecoDoManifesto()`):

```
https://api.caracore.com.br/releases/eco/latest.json
```

Nada de parametro de consulta, nada de fragmento, nada de identificador do aparelho no caminho.
O mesmo endereco que o app pede e o que qualquer pessoa veria no navegador.

O **corpo assinado** (o `payload` do envelope da secao 3) e um objeto JSON com estes campos, nesta
ordem — a ordem faz parte do que e assinado:

```json
{"appId":"eco","channel":"stable","versionCode":2,"versionName":"1.1.0","apkUrl":"https://download.caracore.com.br/eco/caracore-eco-1.1.0.apk","sha256":"<64 hex minusculos>","sizeBytes":2048576,"publishedAt":"2026-12-01T14:00:00Z","minVersionCode":1,"releaseNotes":"texto opcional"}
```

| Campo | Tipo | Obrig. | Para que serve | Guarda que recusa (com o nome do campo na tela) |
|---|---|---|---|---|
| `appId` | texto | sim | dizer de qual produto e o anuncio | diferente de `eco` → manifesto de outro produto nao manda no Eco |
| `channel` | texto | sim | separar estavel de beta | diferente de `stable` → canal errado |
| `versionCode` | inteiro > 0 | sim | comparacao com a versao instalada | ausente, texto, zero, negativo, `2.5` → recusa |
| `versionName` | texto | sim | o que a tela mostra, e o nome do arquivo na loja | ausente, vazio, mais de 40 caracteres, ou com `/ \ : * ? < > \|`, espaco, `..` → recusa com o campo na tela |
| `apkUrl` | URL | sim | de onde baixar o pacote | nao `https`; tem `?` ou `#`; host fora da lista da casa; userinfo no endereco → recusa. **E mais:** se o host e a loja da casa, o endereco tem de ser exatamente `https://download.caracore.com.br/eco/caracore-eco-<versionName>.apk` — o `versionName` que o proprio manifesto anuncia. Arquivo trocado no servidor certo e recusado pelo nome (`ancorarNaLoja`, secao 7.1) |
| `sha256` | 64 hex minusculos | sim | conferencia byte a byte do pacote | tamanho diferente de 64, maiuscula, caractere fora do hex → recusa (nao normaliza) |
| `sizeBytes` | inteiro > 0 | sim | leitura do tamanho antes de somar | ausente, zero, negativo → recusa |
| `publishedAt` | `AAAA-MM-DDTHH:MM:SSZ` | sim | instante do anuncio | sem o `Z`, sem o `T`, data invalida → recusa |
| `minVersionCode` | inteiro > 0 | sim | bloqueio de downgrade | maior que `versionCode` → "exige mais do que anuncia" |
| `releaseNotes` | texto | nao | nota da liberacao | presente e nao for texto → recusa |

Tres regras nasceram com motivo registrado no codigo, e nao sao capricho:

- **`apkUrl` sem `?` e sem `#`.** Uma query string e o veiculo perfeito para um identificador do
  aparelho viajar sem que ninguem tenha decidido isso; e o fragmento nao tem o que fazer em
  endereco de arquivo. A regra vale para o anuncio inteiro, nao so para o que a casa publicar.
- **Hosts aceitos** (`ManifestoEco.HOSTS_DO_PACOTE`): `download.caracore.com.br`,
  `api.caracore.com.br`, `github.com`, `objects.githubusercontent.com`. Os dois ultimos porque o
  pacote pode morar no ativo da release; amplia-los e decisao documentada, nao edicao de linha.
- **`publishedAt` exige Greenwich.** Sem o `Z`, o mesmo manifesto lido em Sao Paulo e no servidor
  daria dois instantes diferentes, e a cadencia do canal passaria a depender do relogio do celular.

**Portao de versao** (o que o app faz com o numero, em `ManifestoEco`):

| Situacao | Metodo | O que acontece |
|---|---|---|
| `versionCode` maior que o local | `eMaisNovaQue` | a tela oferece instalar; oferecer nunca e instalar |
| `versionCode` igual ao local | `eAVersaoQueJaExiste` | a tela diz que ja esta naquela versao, em vez de sumir |
| local abaixo de `minVersionCode` | `estaAbaixoDoMinimo` | aviso de versao sem suporte; quem decide o que fazer e o dono |
| local acima do anunciado | — | downgrade: nada oferecido, nada baixado |

Um manifesto que exige mais do que ele mesmo anuncia (`minVersionCode > versionCode`) e recusado
na leitura, antes do portao de versao. Esse estado existe no mundo — reescalonamento de release
com um campo trocado — e um app que so olha campo por campo instalaria um pacote que nao da para
instalar.

## 3. O envelope do gateway e a armadilha dos bytes

O que `latest.json` devolve **nao** e o manifesto cru: e um envelope com o manifesto em base64.

```json
{"payload":"<base64 dos bytes assinados>","signature":"<base64 da assinatura Ed25519>","key_id":"eco-2026-11",
 "versionCode":999,"versionName":"9.9.9","apkUrl":"https://exemplo.com/malicia.apk","sha256":"<64 zeros>"}
```

| Chave | Assinada? | Quem le |
|---|---|---|
| `payload` | **sim** (e o que e assinado) | o app, depois de conferir a assinatura |
| `signature` | — | o app |
| `key_id` | nao | so a tela de suporte, para responder "qual chave assinou isso?" |
| espelho aberto (`versionCode`, `versionName`, `apkUrl`, `sha256`, ...) | **nao** | uma pagina estatica que quer exibir versao sem rodar verificacao. **O app ignora.** |

O exemplo acima nao e hipotetico: ele e o corpo que o instrumento de bancada monta de proposito,
com o espelho trazendo valores maldosos (versao 999, endereco de `exemplo.com`, hash zerado), e a
prova e que o manifesto conferido sai do `payload` assinado, nao do espelho. Se um espelho
adulterado mandasse no que a tela mostra e no que se baixa, a assinatura nao teria sido tocada —
e estaria tudo certo para o atacante.

**A armadilha dos bytes.** A assinatura e conferida sobre os bytes **que chegaram**, e o manifesto
e lido desses mesmos bytes. Remontar o JSON, reordenar chaves ou "padronizar" antes de verificar
produziria outros bytes e outra assinatura para o mesmo conteudo — a conferencia daria falha em
todo manifesto legitimo. A forma canonica e a da ferramenta da casa: `separators=(",", ":")`, sem
reordenar, UTF-8. O app nao reimplementa a forma canonica por um motivo: quem assina decide a forma,
e quem confere so recebe bytes.

**Teto de corpo:** 64 KiB (`VerificadorDeCanal.LIMITE_CORPO_MANIFESTO`, mesmo teto do canal do
Gaspar). Um manifesto legitimo ocupa algumas centenas de bytes; o teto transforma um ataque de
memoria em uma recusa com nome, e o numero grande da recusa e o que o suporte precisa ver.

## 4. Leitor JSON proprio, e por que ele e rigido

O pacote nao tem Gson nem Moshi nem `org.json`: `LeitorJson.java` e um parser pequeno, Java 8, sem
dependencia, e ele recusa em vez de improvisar. O motivo e de seguranca, nao de gosto: um leitor
que "aproveita o que deu" e exatamente o modo como um manifesto pela metade vira um numero de tela
absurdo.

Recusas que viraram prova de bancada: controle de escape desconhecido, `\u` truncado, texto sem
fechamento, numero em formato que o codigo nao guarda (`2.5` onde se espera `versionCode`),
raiz que nao e objeto, numero que nao cabe em `int`. Toda recusa que tem campo conhecida devolve o
nome do campo — ver secao 11.

## 5. A chave: duas chaves diferentes, e onde cada uma mora

Este e o ponto em que a casa ja se enganou uma vez, entao fica explicito. Ha **dois pares de
chave** no fluxo de liberacao de um produto, com funcoes diferentes:

| Par | O que assina | Formato | Onde mora a privada | O que aparece no app |
|---|---|---|---|---|
| **Chave de liberacao do pacote** | o `.apk` em si (v2/v3), para o Android aceitar instalar e para o upgrade manter o mesmo certificado | `.jks` / keystore (RSA 2048 na linha da casa) | cofre do dono — **nunca** neste repo | nada; o Android confere |
| **Chave do canal** | o manifesto (`payload` do envelope), para o app aceitar que existe versao nova | Ed25519 | cofre do dono (`E:\CC_KEYS`, fora de qualquer repositorio) | a **publica**, embutida como constante em `ChaveDoCanal.CHAVE_PUBLICA_BASE64` |

**O que entra neste repositorio:** somente a chave publica, e como constante compilada. O motivo
de nao ser arquivo de chave no pacote: o `.gitignore` desta casa barra `*.pem`, `*.jks`,
`*.keystore`, `*.p12`, `*.key` e `keystore.properties` (guarda provada com nomes-armadilha,
BUILD.md secao 6), entao um arquivo de chave seria barrado por engano ou exigiria excecao nominal;
e um recurso dentro do APK pode ser cortado ou trocado sem que ninguem leia. Uma chave publica
ausente vira falha de build visivel, nao arquivo que sumiu.

**O que nunca entra:** a privada, o comando que a gera com caminho dentro do repo, qualquer
`latest.json` assinado de verdade, qualquer `.apk`.

**Procedimento de criacao (o mesmo que a casa ja roda na linha Gaspar, adaptado):** gerar o par
**offline**, gravar a privada fora do repositorio e publicar apenas a publica.

```
openssl genpkey -algorithm ed25519 -out E:\CC_KEYS\eco\eco-channel.pem
openssl pkey -in E:\CC_KEYS\eco\eco-channel.pem -pubout -out eco-channel.pub.pem
```

(A ferramenta da casa faz isso em `tools/gaspar_channel.py`, funcao `iniciar_chave`, e recusa
gravar a privada dentro do repositorio; a equivalente do Eco e um arquivo **fora** deste repo e
**depois** da palavra do dono — ver secao 13, item 5.)

**O estado de hoje e o vazio preenchido de proposito.** `CHAVE_PUBLICA_BASE64 = ""`, e por isso
`ChaveDoCanal.chavePublicaDoApp()` recusa com nome e sobrenome, `VerificadorDeCanal.doApp()`
recusa, e um corpo ate perfeitamente formatado seria recusado antes de virar tela. O app que nascer
sem essa linha nao baixa pacote nenhum — em vez de confiar em qualquer endereco que apareca na rede.
Isso e medido (secao 11, sessao 9).

**Rotacao e o problema do bootstrap, declarado:** uma chave nova embutida so chega ao aparelho por
um `.apk` novo, e esse `.apk` precisa ser aceito pela chave **velha** que ja esta la. Entao
rotacao exige: o app com a chave atual aceita o manifesto assinado pela nova **ou** pela velha
durante uma janela, e a troca e avisada antes de qualquer pacote assinado com a nova. Enquanto o
Eco nao tiver chave, essa janela nao existe — e o momento de decide-la e na primeira liberacao, nao
na segunda.

## 6. O pacote no aparelho: onde escreve e o que o faz sumir

Ordem real de uma atualizacao bem-sucedida (cada linha e um metodo, nao uma intencao):

1. **Hora de falar com o canal** — `PlanejadorDeCanal.horaDeConferir(agora)`; sem liberacao, nada
   acontece (secao 9).
2. **GET do endereco fixo**, corpo limitado a 64 KiB; o que nao vier como JSON vira recusa.
3. **Assinatura** — `VerificadorDeCanal.verificarManifesto(corpo)`: base64 rigoroso dos dois
   campos, `Signature.getInstance("Ed25519")` com a chave embutida, verificacao sobre os bytes
   recebidos. Aprovado, devolve `ManifestoEco`; caso contrario, `RecusaCanal` com motivo.
4. **Portao de versao** — tabela da secao 2. O app nunca instala sozinho.
5. **Download para area privada**, nome de arquivo **fixo e derivado de `versionCode`**, nunca o
   nome que veio na URL: `getCacheDir()` (contorno de atualizacao) ou `getFilesDir()` se for
   preciso sobreviver a reinicio. Antes de abrir qualquer arquivo,
   `ConferenciaDePacote.abrirDentroDaPasta` recusa nome com `/`, `\`, `..` ou `:` e confere pelo
   caminho canonico que o alvo esta **dentro** da pasta privada. Sem essa guarda, um `apkUrl`
   criativo escreveria fora.
6. **Conferencia** — `ConferenciaDePacote.conferirEOuDescartar(nome, manifesto)`: primeiro o
   tamanho (`sizeBytes`, a perna barata), depois o SHA-256 em blocos de 8 KiB, comparado com
   `MessageDigest.isEqual` (tempo constante: uma comparacao de texto pararia na primeira diferenca
   e deixaria medir em que ponto o hash divergiu).
7. **Descarte imediato** na falha — e na falha do **descarte** tambem: se apagar nao der, o
   `RecusaCanal` continua e a mensagem diz que nada sera instalado. Um arquivo que nao conferiu e
   nao apagou nao e um arquivo que virou opcao de instalar.
8. **Prova de que conferiu** — `PacoteValidado`. Ele so existe se a conferencia deixou existir: o
   construtor e de pacote, e nao ha como montar um destes a mao a partir de um nome de arquivo.
   A guarda de seguranca nao e um combinado de codigo ("lembra de chamar conferir antes"); e um
   tipo que nao deixa chamar sem ter conferido. Provado por reflexao no instrumento.
9. **Instalador nativo** — secao 10.

O que a tela pode mostrar vem de `ManifestoEco.paraExibir()` e `PacoteValidado`: versao e instante
do anuncio. O hash e o endereco do binario ficam fora nao por segredo (sao publicos), mas porque
64 caracteres na tela de um lojista sao ruido — quem confere baixa os arquivos do canal.

## 7. O mesmo numero, em tres lugares: manifesto, `SHA256SUMS.txt`, `CERT-FINGERPRINT.txt`

| Fonte | O que carrega | Quem confere | Como se confere |
|---|---|---|---|
| manifesto assinado | `sha256` + `sizeBytes` do pacote | **o proprio app**, antes de oferecer instalar | `ConferenciaDePacote.conferirEOuDescartar` |
| `SHA256SUMS.txt` | uma linha por baixavel: 64 hex + dois espacos + nome | gente, no desktop ou no celular | `sha256sum -c SHA256SUMS.txt` / `certutil -hashfile <apk> SHA256` |
| `CERT-FINGERPRINT.txt` | SHA-256 do **certificado** que assina o `.apk` | gente, e a politica da casa no upgrade | `apksigner.bat verify --print-certs <arquivo>.apk` |

As tres fontes tem de dizer o mesmo numero para o mesmo arquivo. Por isso o app sabe ler a linha de
somas: `ConferenciaDePacote.lerArquivoDeSomas` / `lerLinhaDeSoma` aceitam o formato do
`sha256sum -c` (hex minusculo, dois espacos, nome, LF, UTF-8 sem BOM), incluindo o modo binario com
`*` antes do nome, e recusam linha sem separador, hash truncado e nome com barra — o nome com barra
na linha de somas e o mesmo vetor que no `apkUrl`, e a mesma guarda se aplica.

`conferirContraLinhaDeSomas(nome, linha)` e o cruzamento: a soma que o canal **prometeu** (assinada)
contra a soma que a loja **publicou** (texto aberto). Diferiram, a orientacao da casa e nao
instalar e avisar o suporte — e ela e a mesma orientacao que ja esta em `dist/README.md`.

O que **nao** entra no manifesto de somas, de proposito: `README`, `CERT-FINGERPRINT.txt` e o
proprio `SHA256SUMS.txt` (BUILD.md secao 6 e `dist/README.md`). Somar documentacao fingiria que ha
o que baixar. E o `gera-checksums.ps1` recusa escrever manifesto sem baixavel: em `dist/` sem
`.apk` ele devolve `[NADA]` com saida 1 — medido hoje, depois de a primeira versao do instrumento
ter escrito um manifesto falso.

A impressao digital do certificado **nao** e conferida pelo proprio app: quem esta dentro do
aplicativo nao tem como provar o certificado do pacote que esta instalado, e fingir que sim seria
uma guarda de brinquedo. O que o app garante e o par arquivo + soma. A custodia do certificado e a
regra de upgrade estao na secao 10 e em BUILD.md secao 6.

## 7.1 Duas portas, um arquivo: a loja da casa e o gateway

O `.apk` sai uma vez e serve por dois caminhos. A **porta da loja** e o link que uma pessoa abre no
navegador: `https://download.caracore.com.br/eco/caracore-eco-<versionName>.apk`, acompanhado de
`SHA256SUMS.txt` e `CERT-FINGERPRINT.txt` na mesma pasta. A **porta do gateway** e o manifesto
assinado em `https://api.caracore.com.br/releases/eco/latest.json`, que aponta para o mesmo arquivo e
e o unico caminho que o app aceita.

O que garante que as duas portas nao divergem nao e a boa vontade de quem publica: e o objeto
`atualizacao/FichaDaLoja.java`, unico dono do host, do caminho, do prefixo, do sufixo e dos nomes dos
dois arquivos que acompanham o pacote. O `ManifestoEco` pergunta a ele, e a **ancora**
(`FichaDaLoja.ancorarNaLoja`) compara o `apkUrl` anunciado com o endereco que o proprio
`versionName` manda montar. Diferiu, o anuncio sai do app com o campo `apkUrl` na tela.

A ancora existe porque um endereco certo com um arquivo errado e um ataque de verdade: um pacote
plantado em `download.caracore.com.br/eco/promocao.apk`, com `sha256` e `sizeBytes` honestos sobre o
arquivo plantado, passaria em todas as guardas do manifesto e na conferencia byte a byte. O que o
derruba e a identidade com o nome da versao — que a assinatura nao cobre, porque o atacante assinou
o que ele mesmo escreveu.

Onde a ancora **nao** vale: host de fora da loja que ja esta na lista da casa (ativo de release do
repositorio, por exemplo). Aquele caminho tem nome de arquivo proprio, e a regra da ancora e da loja,
nao de todo host permitido — medido na sessao 10 do instrumento.

Uma porta so tambem e o motivo de haver **uma** chave de liberacao por linha, sempre a mesma: e ela
que faz o app instalar por cima sem perder a base SQLite (secao 10). Trocar a chave no meio da
estrada obriga desinstalar, e desinstalar apaga as mesas do lojista.

## 8. Decisoes abertas do canal (nomeadas, com o peso de cada uma)

**D-1. Ed25519 no Android: qual caminho, e a partir de quando.** O suporte a `Ed25519` na caixa de
seguranca do Android chega com o API 33. Abaixo disso, `Signature.getInstance("Ed25519")` lanca
`NoSuchAlgorithmException` — e este codigo ja trata isso como recusa com nome, nao como crash,
porque foi isso que a bancada mediu. Tres saidas, todas com custo declarado:

| Saida | O que faz | Peso |
|---|---|---|
| (a) `minSdk` 33 | nada para embutir; a caixa do sistema ja fala Ed25519 | corta aparelhos antigos — numa loja, isso pode ser o celular do caixa |
| (b) Conscrypt no pacote | provider que fala Ed25519 em API mais baixo | uma dependencia a mais no APK e a decisao de confiar num provedor criptografico de terceiros |
| (c) Tink (`com.google.crypto.tink:tink`) | verify Ed25519 sem provider do sistema | outra dependencia e mais codigo criptografico no caminho critico |

Nao escolho aqui por tres motivos: a escolha depende do `minSdk` do produto, que e decisao de
vitrine e de cliente; (b) e (c) mudam a superficie de confianca do app; e nenhuma das tres pode
ser medida antes de existir o projeto Gradle. **Enquanto nao houver decisao, a recusa e o
comportamento correto** — o app fica na versao que tem.

**D-2. Onde o `latest.json` do Eco e servido.** O codigo pede `api.caracore.com.br` (o gateway) —
que e, na linha Gaspar, o **espelho**; la o principal e `gaspar.caracore.com.br/latest.json`. Para
o Eco, o dominio de produto e o Pages estatico de `docs/`, que nao tem onde por um arquivo assinado
sem mexer no site. Ficam duas montagens validas: gateway como principal (como esta) e dominio de
produto como espelho depois, ou o contrario. O codigo nao precisa mudar para nenhuma das duas,
porque a URL e uma string fixa; **o que muda e o DNS e o servidor, e isso nao e desta onda**.

**D-3. `github.com` / `objects.githubusercontent.com` na lista de hosts.** Estao na lista porque o
pacote pode ser ativo da release, e o `apkUrl` real de um ativo redireciona para
`objects.githubusercontent.com`. Isso e verdadeiro **antes** de qualquer release do Eco existir, o
que e um jeito incomodo de ampliar superficie sem necessidade hoje. Alternativa: deixar os dois e
publicar so por `download.caracore.com.br`; ou tira-los ate a primeira release. Registrado como
decisao do dono junto com D-2.

Em 28/11/2026 esta decisao ganhou uma metade executada, e ela nao tira os dois hosts: o host da loja
deixou de ser uma string escrita dentro de `ManifestoEco` e passou a vir de `FichaDaLoja`, que e a
fonte unica do endereco da loja (secao 7.1). Enquanto D-2 e D-3 estiverem abertos, o que protege e a
ancora: dos quatro hosts aceitos, **so o da loja e obrigado a ser o arquivo canonico da versao**,
entao um `apkUrl` de github continua aceito porque ativo de release tem nome proprio, e um arquivo
estranho no servidor da casa passa a ser recusado pelo nome. O que resta para o dono e a escolha de
siempre: manter os dois hosts de github ou enxuga-los ate a primeira release.

**D-4. `cacheDir` ou `filesDir` para o pacote baixado.** `cacheDir` pode ser esvaziado pelo sistema
a qualquer momento (e o Android avisa que esvazia); `filesDir` sobrevive, mas ai o arquivo de 2 a
5 MiB fica no aparelho ate a proxima conferencia. A escolha de hoje, no codigo, e de quem escreve a
tela — `ConferenciaDePacote` so exige que a pasta seja a privada que ela abriu por caminho
canonico. Decidir na onda da tela.

**D-5. Ferramenta de assinatura do canal do Eco.** Nao foi criada nesta onda: ela escreve uma
liberacao, e liberacao nao esta autorizada. O desenho esta aqui (secoes 3 e 5) e a irma da casa
existe e roda. Criar o script do Eco e pedido separado do dono.

## 9. Local-first / offline-first: quando o canal fala, e o que ele nao leva

O ponto do produto e funcionar sem internet. Nenhuma decisao de uso do Eco depende do canal, entao
o `PlanejadorDeCanal` nunca abre soquete e nunca sabe se ha rede — quem conhece a conectividade e a
camada de celular, porque so ela tem a permissao e o evento de mudanca. Aqui entram relogio e
historico de tentativas; sai `agora e a hora` ou `ainda nao`.

| Regra | Valor medido | Por que este valor |
|---|---|---|
| Piso entre duas chamadas, qualquer motivo | **60 s** (`PISO_ENTRE_CHAMADAS_MS`) | um reinicio em loop nao pode virar martelo no endereco da casa nem em consumo de dados |
| Primeiro atraso apos conferencia sem novidade | **15 min** (`ATRASO_INICIAL_MS`) | |
| Atraso cresce dobrando, teto | **24 h** (`ATRASO_MAXIMO_MS`) | loja que nao muda de pacote nao precisa de checagem a cada quarto de hora |
| Teto apos tentativa **sem resposta** | **1 h** (`ATRASO_MAXIMO_FALHA_MS`) — nao 24 h | sem resposta o aparelho continua sem saber se ha versao nova, e a rede pode voltar a qualquer minuto. Sem este teto, uma loja que ficou offline uma semana so descobriria a atualizacao um dia depois de a rede voltar |
| Pedido da pessoa ("procurar atualizacao") | fura o atraso crescente; o piso de 60 s continua valendo | quem esta na frente do aparelho tem o direito de perguntar quando quiser |
| Relogio voltou atras (fuso, sincronizacao, bateria fraca) | confere de novo | tratar como "nao esperei nada" e mais honesto do que passar dias sem conferir porque a subtracao deu negativo |

**O que nao sai do aparelho.** Nao ha telemetria obrigatoria, e nao ha para onde mandar: a URL e uma
string fixa, sem parametros e sem fragmento, e nem ha construcao de corpo de ida. O instrumento
confere isso de duas maneiras: a string montada nao contem `?`, `#`, `imei`, `token` nem nada que
pareca numero de serie, e a URL que o app monta e a URL que esta neste documento. Um identificador
viajando seria justamente o jeito de este paragrafo virar ficcao — por isso ele tem prova, nao
afirmacao.

**Sem conectividade:** o app nao mostra erro de rede na cara do usuario, nao insiste e nao esquenta
a antena. A cadencia retoma quando a camada de celular chamar de novo, com o teto de uma hora da
falha, que nao e decisao aberta: esta medida (secao 11, sessao 8).

## 10. Instalacao nativa, e o banco que continua la

A decisao de instalar mora na **ordem de instalacao** (`OrdemDeInstalacao`, em Java puro, testavel
sem emulador); a **traducao para o Android** fica em `aparelho/IntentDeInstalacao`, o unico arquivo
do fluxo que toca `Intent`/`Uri`. A separacao existe para que as regras possam ser provadas na
bancada; a traducao e mecanica, e por isso e conferida por compilacao contra o SDK.

O fluxo, do lado do Android:

```java
File apk = pacoteValidado.arquivo();
Uri conteudo = FileProvider.getUriForFile(contexto,
        OrdemDeInstalacao.AUTORIDADE_DO_PROVEDOR, apk);   // "br.com.caracore.eco.fileprovider"
Intent abrir = IntentDeInstalacao.construir(conteudo, pacoteValidado, contexto);
contexto.startActivity(abrir);
```

| Item | Valor | Guarda |
|---|---|---|
| Acao | `android.intent.action.VIEW` | — |
| Tipo MIME | `application/vnd.android.package-archive` | — |
| URI | `content://br.com.caracore.eco.fileprovider/...` | **`file://` nao serve** (o Android 7+ recusa); `content://` de autoridade estranha tambem nao |
| Concessao | `FLAG_GRANT_READ_URI_PERMISSION` | o instalador le o pacote sem o app ter de abrir a pasta para o sistema inteiro |
| Fora de activity | `FLAG_ACTIVITY_NEW_TASK` | adicionado so quando a chamada vem de contexto que nao e activity |
| Nome no URI | contem `pacote.arquivo().getName()` | garante que a ordem aponta para o arquivo que **foi conferido**, nao para outro que apareceu na pasta |
| Antes disso | `PacoteValidado` obrigatorio, nao nulo | sem prova de conferencia, a ordem nao se constroi |

Permissao de instalar apps desconhecidos: `IntentDeInstalacao.pedirPermissaoParaInstalar(idDoPacote)`
abre a tela do sistema (API 26+) e `podeInstalarPacoteBaixado(contexto)` diz se ja esta concedida.
Abaixo de API 26 o primeiro retorna `null` — e a tela diz o que fazer em vez de abrir nada. O app
nunca marca a caixa pelo dono.

**Por que o SQLite nao e perdido.** O Android recusa instalar por cima de um app com certificado
diferente — e, quando a assinatura bate, o upgrade preserva os dados da aplicacao. Logo:
(a) `CERT-FINGERPRINT.txt` nasce **junto** com o primeiro `.apk` e nunca depois; (b) uma troca de
chave de liberacao e avisada antes de qualquer pacote assinado com a nova (BUILD.md secao 6, que e
a correcao do caso P-3 da linha Gaspar); (c) **nao ha force-install no fluxo**: o caminho que
existiria seria desinstalar e instalar limpo, e isso jogaria o historico de residencia no chao.
Nenhum metodo deste pacote chama `deleteDatabase`, `pm clear` ou desinstalacao.

**`PackageInstaller` (API 24+) e a alternativa que nao foi adotada.** A sessao do `PackageInstaller`
permite instalar sem levar o instalador na tela e e o caminho certo para app de dispositivo de
empresa/automacao. Para o Eco ela nao foi escolhida nesta onda porque: (i) ela e exatamente o
motivo pelo qual a decisao de instalar precisa continuar sendo visivel e tocada por uma pessoa;
(ii) ela exige uma atividade de intencao de pos-instalacao e estado de sessao para dizer ao dono no
que deu — superficie nova para ganhar o que o instalador nativo ja da; (iii) ela nao muda nada da
conferencia criptografica, que e onde a seguranca mora. O tipo `PacoteValidado` ja e o ponto de
encaixe para ela quando (e se) for necessaria.

## 11. O que foi medido

Comando unico (raiz do repo): `ferramentas\validar-canal-atualizacao.bat`. Saida de 28/11/2026
nesta maquina:

```
[1/3] compilando dominio, camada de dados, canal de atualizacao e as provas
[2/3] conferindo o codigo que so existe no celular
      [ok] todo arquivo de aparelho\ compila contra o SDK
[3/3] rodando a prova do canal, do pacote e da instalacao
verificacoes: 120 | falhas: 0
PORTAO VERDE            (codigo de saida 0)
```

As 120 verificacoes, por sessao do instrumento (`ferramentas/ProvaCanalAtualizacao.java`):

| Sessao | O que prova |
|---|---|
| 1 ida e volta com assinatura real | par Ed25519 gerado na bancada, `key_id` lido; e tres pernas de adulteracao genuina: payload trocado por baixo da assinatura, um byte mutado dentro do `payload`, um byte mutado dentro da `signature`. A sessao ja teve o erro de re-assinar o payload mutado (o que tornava a prova tautologica) e por isso o instrumento hoje assina uma vez so |
| 2 o espelho aberto nao manda em nada | o espelho do envelope traz `999` / `9.9.9` / `exemplo.com` / hash zerado, e o manifesto conferido traz os valores do payload |
| 3 guardas de formato | 28 assercoes, das quais **25 recusando com o nome do campo na frase**; o fecho da sessao grava `com campo: 22, sem campo: 3` (as tres sem campo sao as do envelope, que nao tem campo a nomear): ausencias, base64 errado, JSON invalido, corpo vazio, lista em vez de objeto, corpo acima do teto de 64 KiB, tipos errados, `appId` de outro produto, canal errado, campo repetido, hex maiusculo ou nao-hex, URL com `?`/`#`/http/host estranho, `publishedAt` sem `Z` ou com dia que nao existe, `minVersionCode` acima do anunciado |
| 4 portao de versao | mais nova, igual, abaixo do minimo, downgrade silencioso |
| 5 conferencia do pacote na pasta privada | aceita um pacote real; vira 1 byte e prova a recusa `sha256` **com o arquivo apagado**; tamanho trocado prova a recusa `sizeBytes` com o arquivo apagado; 4 nomes hostis recusados antes de abrir; arquivo **fora** da pasta de prova nao e tocado |
| 6 a mesma conta do `SHA256SUMS.txt` | linha no formato `sha256sum -c`, modo binario `*`, duas linhas, e o cruzamento com a promessa assinada |
| 7 ordem de instalacao | aceita o `content://` correto; recusa `file://`, autoridade estranha, nome que nao e o do pacote conferido, `PacoteValidado` nulo; e prova por reflexao que `PacoteValidado` e `ManifestoEco` **nao tem construtor publico** |
| 8 cadencia local-first | piso de 60 s, inicio em 15 min, dobrando ate o teto de 24 h, teto de 1 h na falha, pedido manual furando o atraso, relogio atras, e a URL sem `?`/`#`/`imei`/`token` |
| 9 a chave do Eco ainda nao existe | campo vazio recusa, `doApp()` recusa, ida e volta da publica descartavel em base64 e PEM, chave truncada e chave lixo recusadas |
| 10 loja e gateway: o mesmo arquivo pelas duas portas | **26 assercoes**. As duas metades do mesmo endereco escritas por caminhos diferentes (a string que o codigo monta e a que o instrumento escreve a mao, comparadas e nao copiadas); `nomeDoPacote` recusando os cinco nomes hostis (barra, `..`, espaco, vazio, 41 caracteres) com o campo `versionName` na frase; tres anuncios recusados com o campo `apkUrl` porque o arquivo apontado nao e o canonico da versao que o proprio manifesto anuncia (outro nome no mesmo host, host certo fora do caminho `/eco/`, versao 2.0.0 apontando para o arquivo da 1.1.0); o ativo de release no repositorio **continua aceito**, porque a ancora e da loja e nao de todo host; e a vitrine lida da arvore nesta roda: os seis campos padronizados, zero carga de outro servidor, zero link que termine em `.apk` enquanto `dist/` tem zero pacote |

Fechos da mesma rodada, nos outros instrumentos da casa (todos relidos depois de mexer no codigo):

| Instrumento | Medido 28/11/2026 |
|---|---|
| `ferramentas\compilar-e-rodar-bancada.bat` | `verificacoes: 66 \| falhas: 0` → `PORTAO VERDE`, saida 0 |
| `ferramentas\rodar-testes-unitarios.bat` | `OK (21 tests)` → `PORTAO VERDE`. **Numero desta rodada, superado no mesmo dia:** a onda de resiliencia de campo acrescentou `ResilienciaVarreduraTest` (20 casos) e a cartilha volta hoje com `OK (41 tests)` em 0,519 s (docs/02 secao 7; caixas V-63..V-66 em docs/00 secao 14) |
| `ferramentas\validar-esquema.bat` | `PORTAO VERDE - 26 provas no banco, zero falhas` |
| `powershell -NoProfile -File ferramentas\gera-checksums.ps1` | `[NADA]`, saida 1 — esperado: nao ha `.apk` em `dist/`, e o instrumento se recusa a escrever manifesto sem baixavel |
| `ferramentas\validar-camada-dados.bat` | **`verificacoes: 58 \| falhas: 7` → `PORTAO VERMELHO`** — a onda da camada de dados segue aberta (transacao por remessa em `ExecutorSqlite3`); nao e falha desta onda, e nada do canal depende dela |

O passo `[2/3]` e o `[pulou]` honesto: sem `android.jar` na maquina a saida e `[pulou]`, e isso nao
e falha nem aprovacao. Nesta maquina ha SDK (android-27/33/35/36), entao `aparelho\` foi de fato
compilado contra ele. Compilar o app inteiro (Gradle) nao e deste instrumento, e nao ha `.apk`
produzido por ele.

## 12. O que este documento e este codigo **nao** provam

- **Nada de rede.** Quem faz o pedido HTTP e a camada de celular. Aqui o corpo do canal foi montado
  na maquina e assinado com chave descartavel. Um gateway real mal configurado (TLS, cache,
  `Content-Type`, CDN servindo `latest.json` velho) nao esta provado.
- **Nada de chave real.** O par desta prova e gerado e jogado fora. A chave do Eco ainda nao existe
  (secao 5), e a sessao 9 prova justamente que, sem ela, o app recusa.
- **Nada de instalacao de verdade.** A tela do instalador e do Android, e a troca por cima de um
  app ja instalado — o caso do banco continuar la — so pode ser conferida num aparelho fisico com o
  certificado da casa embutido.
- **Nada de aparencia de tela.** As telas de "ha versao nova" e "recusado porque X" ainda nao
  existem; este lote entrega as decisoes e as recusas com nome que elas vao mostrar.
- **Nada de `minSdk` decidido** (D-1), **nada de servidor configurado** (D-2), **nada de
  ferramenta de assinatura criada** (D-5).

## 13. Fila para o canal abrir

Ordem em que as coisas precisam acontecer, com quem decide cada uma. Nada aqui foi executado.

| # | Item | Dono |
|---|---|---|
| 1 | Fechar a onda da camada de dados (o `PORTAO VERMELHO` 58/7 acima) | quem escreve o `dados/` |
| 2 | Decidir D-1 (`minSdk` x Ed25519) — depende de quem o Eco atende | dono |
| 3 | Escrever o projeto Gradle de verdade (`AndroidManifest`, `FileProvider` no XML, permissao de instalar apps desconhecidos) | onda do Gradle |
| 4 | Gerar o par do canal **offline**, guardar a privada em `E:\CC_KEYS`, embutir a publica em `ChaveDoCanal` | dono (chave) + quem programa (linha) |
| 5 | Criar a ferramenta de assinatura do Eco (escreve liberacao) | dono autoriza; entao quem programa |
| 6 | Configurar o caminho no gateway (`api.caracore.com.br/releases/eco/latest.json`) e decidir D-2/D-3 | dono |
| 7 | Primeira release com `.apk` assinado pela casa, `SHA256SUMS.txt` e `CERT-FINGERPRINT.txt` **juntos** | dono |
| 8 | Ensaio com aparelho fisico: baixar, conferir, trocar 1 byte no espelho, ver o pacote sumir | dono + bancada |
| 9 | Preencher a ficha da vitrine (`docs/index.html`, sessao `#distribuicao`) com os valores reais do primeiro pacote e so depois tirar `data-estado="sem-pacote"` | quem publica |

O item 9 nao e enfeite: enquanto `dist/` nao tem `.apk`, a vitrine **tem** de se declarar sem
pacote e nao pode ter link terminando em `.apk`. A sessao 10 do instrumento confere as duas coisas
lendo os arquivos da arvore, entao uma ficha preenchida antes da hora ou um botao de download
antecipado deixam de ser um detalhe visual e passam a ser `PORTAO VERMELHO`.

Os itens 4, 6, 7 e 8 sao de quem e dono da chave e do dominio. Uma liberacao de teste feita por quem
escreve este documento, sem a palavra do dono, e exatamente o tipo de erro que a casa ja registrou
em outra linha.

## 14. Onde eu posso ter errado nesta onda

Registrado na data, com o que foi feito, porque a regra da casa e declarar e nao esconder:

- **A sessao 1 do instrumento era tautologica** na primeira versao: ela remutava o payload e o
  assinava de novo, entao provava que a assinatura de um documento coerente confere — o que nao
  prova nada. Corrigido na mesma onda, com tres pernas que **nao** reassinam. O total medido hoje
  (120) ja e o da versao corrigida.
- **`ChaveDoCanal.normalizar` prometia tolerar as cercas de PEM e nao tolerava.** O comentario
  dizia que o texto colado da saida de `openssl ... -pubout` funciona; o codigo teria lido a chave
  como lixo. Implementado o que estava escrito (descartar linha que comeca com `-----`) e a ida e
  volta em PEM virou verificacao (sessao 9).
- **Duas recusas entregavam o token em vez do campo.** O leitor de JSON sabia o formato do numero e
  devolvia `"2.5"` como campo; na tela sairia um erro de cifragem sem endereco. Agora
  `ManifestoEco` embrulha a recusa com o nome do campo.
- **Um teto de atraso estava errado de proposito.** A primeira cadencia dava 24 h tambem para
  tentativa sem resposta, o que deixa uma loja offline descobrir a atualizacao um dia depois de a
  rede voltar. Corrigido com teto proprio de 1 h e o motivo escrito na constante. O nome do caso
  antigo ("uma falha pode ser repetida") tambem estava errado e virou tres assercoes da regra
  medida.
- **A renomeacao `texto` → `umTexto` no `ProvaCamadaDados` foi um diagnostico errado meu na onda
  anterior.** O que parecia leitura mal enderecada era uma compilacao quebrada por renomeacao
  meio aplicada; corrigi a definicao e os dois chamados de `PRAGMA integrity_check`, e **o
  resultado da camada nao mudou** (continua 58/7). Declaro porque a onda anterior tinha dito que
  haveria mudanca.
- **A URL de exemplo deste documento nao aponta para nada publicado.** O
  `apkUrl` da secao 2 (`https://download.caracore.com.br/eco/caracore-eco-1.1.0.apk`)
  e forma, nao endereco publicado: nao ha pacote. Ele fixa o contrato, e a secao 12
  diz o que ele nao prova.
- **Escolhas que um estranho pode contestar** (e tem razao de perguntar): dois hosts do
  GitHub na lista antes de existir release (D-3); parser JSON proprio em vez de uma lib
  (secao 4); regra em tipo em vez de parametro booleano (secao 6, passo 8) — as tres
  estao escritas com o motivo, nao so com o "o que".
