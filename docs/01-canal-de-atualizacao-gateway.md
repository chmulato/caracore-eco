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
| O que este doc **nao** fecha | custodia da chave privada, APK de release, etiquetas, releases ou configuracao no servidor `api.caracore.com.br`; existe apenas APK debug local |
| Restricoes da rodada v1 | sem commit, push, etiquetas, release nem acesso a chave real; sem telemetria obrigatoria; nenhum identificador pessoal do dispositivo sai do aparelho |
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
https://github.com/chmulato/caracore-eco/releases/latest/download/latest.json
```

Nada de parametro de consulta, nada de fragmento, nada de identificador do aparelho no caminho.
O mesmo endereco que o app pede e o que qualquer pessoa veria no navegador.

**(A string mudou em 05/12/2026, 13:05--14:10 local: ate entao o codigo devolvia
`https://api.caracore.com.br/releases/eco/latest.json`, e o motivo da troca — ativo estavel de release
no lugar de gateway proprio, sem `api.github.com` no caminho — esta na secao 15.8. O contrato do corpo
assinado nao mudou uma virgula.)**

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

## 3.1 O que o gateway devolve hoje, medido na rua (28/11/2026, 16:45 UTC)

Nada desta secao vem de memoria nem de contrato antigo: sao as respostas que `curl` tirou do ar na
tarde de 28/11/2026. Tamanhos em bytes, corpos truncados ao que cabe na linha.

| Pedido | Codigo | Bytes | Corpo |
|---|---|---|---|
| `api.caracore.com.br/` | 200 | 64 | `{"service":"Cara Core API","docs":"https://www.caracore.com.br"}` |
| `api.caracore.com.br/releases` | 404 | 21 | `{"error":"not_found"}` |
| `api.caracore.com.br/releases/eco/latest.json` | **404** | 21 | `{"error":"not_found"}` |
| `api.caracore.com.br/releases/cso/latest.json` | 404 | 22 | `{"error":"no_release"}` |
| `api.caracore.com.br/releases/gaspar/latest.json` | 200 | 3344 | envelope com `payload` em base64, formatado com espacos |
| `api.caracore.com.br/releases/ink/latest.json` | 200 | 8859 | envelope com `payload` em base64, compacto |
| `api.caracore.com.br/releases/pdv/latest.json` | 200 | 3279 | **espelho aberto**: `appId`, `version`, `downloadUrl` |
| `api.caracore.com.br/releases/hub/latest.json` | 200 | 746 | **espelho aberto**: `appId`, `version`, `downloadUrl` |
| `HEAD api.caracore.com.br/releases/eco/latest.json` | **405** | — | `allow: GET, OPTIONS` |
| `download.caracore.com.br/eco/` | 404 | 9379 | HTML de erro do GitHub Pages (`Server: GitHub.com`) |
| `download.caracore.com.br/eco/caracore-eco-1.0.0.apk` | 404 | 9379 | o mesmo HTML |

Cabecalhos que interessam ao cliente: na API, `Server: railway-hikari`, `Cache-Control: no-store`,
`strict-transport-security: max-age=31536000; includeSubDomains`, `x-content-type-options: nosniff`;
na loja, `Server: GitHub.com` atras de Varnish (`X-Cache: HIT`, `x-github-edge-region: brazilsouth`).

O que estas linhas dizem para quem escreve ou le o cliente:

1. **A linha Eco existe como contrato, nao como conteudo.** O caminho `releases/eco/latest.json`
   ja responde, e responde 404 `not_found`. O outro 404 que a casa produz e `no_release` (o do CSO,
   que tem linha publicada mas ainda sem release). Para o aparelho os dois sao a mesma frase — *a
   casa ainda nao anunciou nada aqui* — e nenhum dos dois e erro de rede nem pode chegar na tela do
   lojista como falha. E o estado `CANAL_NAO_PUBLICADO` de `ResultadoDaConferencia`, e o cliente
   nomeia qual dos dois corpos viu.
2. **Nao existe espiada barata.** Um `HEAD` custa 405 com `allow: GET, OPTIONS`, entao a consulta e
   sempre um `GET` de corpo pequeno. Quem quiser "so saber se mudou" sem baixar o manifesto nao tem
   porta: o contrato e o arquivo inteiro, e ele cabe no teto de 64 KiB da secao 3.
3. **O gateway serve duas formas hoje, e a mais parecida com "pronto" e a que nao vale.** Gaspar e
   Ink publicam o envelope assinado; PDV e Hub publicam o espelho aberto, com `version` e
   `downloadUrl` em vez de `versionName` e `apkUrl`. Um cliente escrito pelo que se ve na rua leria
   o espelho — que nao e assinado — e aceitaria um `downloadUrl` de fora da casa. O Eco so le o
   `payload` conferido; a cartilha tem caso com os nomes do espelho da casa mentindo ao lado de um
   payload correto, para provar que o espelho nao chega na tela.
4. **Formatacao do envelope e ruido.** O mesmo envelope aparece com espacos e quebras (gaspar, hub)
   ou compacto (ink, pdv). Isso nao afeta a conferencia, porque os bytes assinados sao os do
   `payload` decodificado, nao os do envelope — mas e motivo suficiente para ninguem jamais comparar
   texto do envelope nem somar o arquivo inteiro.
5. **`Cache-Control: no-store`.** O gateway manda nao guardar a resposta em cache de terceiros, e a
   unica memoria que o Eco tem e a sua (`CacheDoCanal`). Ela nao e confiavel por ser memoria: cada
   leitura dela passa de novo pela assinatura.
6. **A loja ainda devolve HTML, nao pacote.** `download.caracore.com.br/eco/` e 404 com 9379 bytes
   de pagina de erro do GitHub Pages. Entao a ancora `ancorarNaLoja` (secao 7.1) esta provada em
   bancada contra o caminho canonico que o proprio `FichaDaLoja` monta, mas ainda nao contra
   arquivo publicado — isso e da primeira release, nao do cliente. E fica registrado para quem
   escrever o baixar: um endereco da loja que ainda nao tem pacote chega como **HTML com codigo
   404**, nunca como JSON; o que protege e conferir tamanho e SHA-256 do arquivo, nao o codigo HTTP.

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

**O estado de hoje era o vazio preenchido de proposito.** ~~`CHAVE_PUBLICA_BASE64 = ""`~~ **(vencido em
05/12/2026 — secao 15.12: a publica oficial esta colada)**; com a linha zerada,
`ChaveDoCanal.chavePublicaDoApp()` recusa com nome e sobrenome, `VerificadorDeCanal.doApp()`
recusa, e um corpo ate perfeitamente formatado seria recusado antes de virar tela. O app que nascer
sem essa linha nao baixa pacote nenhum — em vez de confiar em qualquer endereco que apareca na rede.
Isso e medido (secao 11, sessao 9), e os tres estados de linha continuam medidos por variante em
`ferramentas/chave/` (secao 15.12).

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
`SHA256SUMS.txt` e `CERT-FINGERPRINT.txt` na mesma pasta. A **porta do canal** era o manifesto
assinado em `https://api.caracore.com.br/releases/eco/latest.json`. **(Vencido em 05/12/2026,
secao 15.8: desde as 13:05 locais o manifesto que o app pede e o ativo estavel da release do GitHub,
`https://github.com/chmulato/caracore-eco/releases/latest/download/latest.json`; a porta da loja
continua a mesma, e `HOSTS_DO_PACOTE` segue aceitando os dois caminhos.)**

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

Uma porta so tambem e o motivo de haver **uma** chave de liberacao por linha, sempre a mesma: a
assinatura compativel e necessaria para atualizar o app por cima. Ela nao prova sozinha a preservacao
da base SQLite; isso exige ensaio em aparelho. Trocar a chave pode impedir a atualizacao e exigir
um procedimento de migracao, ainda nao validado.

## 8. Decisoes abertas do canal (nomeadas, com o peso de cada uma)

**D-1. Ed25519 no Android: qual caminho, e a partir de quando.** O suporte nativo a `Ed25519` da
plataforma e esperado a partir da API 33. O codigo trata `NoSuchAlgorithmException` como recusa, mas
isso nao foi exercitado em aparelho antigo. As chamadas de `Base64` (disponiveis a partir da API 26)
que o lint apontou na rodada v1 **nao estao mais abertas**: foram resolvidas na raiz em 29/11/2026 com
o descodificador da casa, sem `tools:ignore`, sem `lintOptions` relaxado e sem mexer no `minSdk` — veja
[`BUILD.md` secao 10.7](../BUILD.md). Isso nao e prova em aparelho: o pacote continua sem rodar num
API 24/25. Tres saidas para Ed25519, todas com custo declarado:

| Saida | O que faz | Peso |
|---|---|---|
| (a) `minSdk` 33 | nada para embutir; a caixa do sistema ja fala Ed25519 | corta aparelhos antigos — numa loja, isso pode ser o celular do caixa |
| (b) Conscrypt no pacote | provider que fala Ed25519 em API mais baixo | uma dependencia a mais no APK e a decisao de confiar num provedor criptografico de terceiros |
| (c) Tink (`com.google.crypto.tink:tink`) | verify Ed25519 sem provider do sistema | outra dependencia e mais codigo criptografico no caminho critico |

Nao escolho aqui: a escolha depende do `minSdk` do produto e (b) e (c) mudam a superficie de
confianca do app. O projeto Gradle ja existe, mas as alternativas ainda exigem ensaio nos aparelhos
atendidos. Enquanto nao houver decisao e prova, a compatibilidade do canal permanece pendente.

**Atualizacao de 06/12/2026 — a premissa "API 33 ja fala Ed25519" caiu em aparelho.** O validador
independente mediu, no AVD API 33, `KeyFactory.getInstance("Ed25519")` lancando
`NoSuchAlgorithmException` com os provedores `AndroidOpenSSL`, `CertPathProvider`, `BC` e
`HarmonyJSSE` carregados; `haChaveEmbutida()` devolvia falso e a batida do canal devolvia antes de
abrir soquete — sem nome e sem linha na tela, o que virou o achado D2 do laudo. O efeito colateral
tambem foi medido: a tela de novidade nunca aparecia e o app seguia em silencio, que e o pior
desfecho para o lojista e para o suporte.

O que **esta onda** fez, sem dependencia nova e sem tocar no `minSdk`: `ChaveDoCanal.estado()` passou
a nomear cinco estados — chave pronta, pacote sem chave, texto fora do base64, chave que nao e
Ed25519 e **este Android nao fala Ed25519 nativo** — e `ConferenciaDoCanal.paraExibir()` mostra esse
motivo junto da cadencia e da ultima conferencia na tela de cobertura (marcador
`eco:cobertura:canal`). As variantes de `ferramentas/chave/` passaram a cobrar o estado nomeado
(`vazia` -> AUSENTE, `b64` -> FORA_DO_BASE64, `ruim` -> INVALIDA, `valida` -> PRONTA); o estado
SEM_ED25519 e o unico que o portao de mesa nao alcanca, porque o JVM da bancada tem o algoritmo.

O que **continua sendo decisao do dono** (D-1, intacta): (a) subir o `minSdk` para 33, (b) embutir
Conscrypt, (c) Tink — ou aceitar o piso real com declaracao escrita de que, em aparelho sem
Ed25519 nativo, o canal fica parado e a tela diz o motivo. Nenhuma das quatro entrou nesta onda: o
pacote publicado continua sem canal funcional em API 33, e agora a tela diz por que.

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

**Onde a memoria assume, e onde ela nao pode assumir (decidido e medido em 28/11/2026).** Desde
esta onda o transporte tem dono: [`ClienteDeCanal`](../android/src/main/java/br/com/caracore/eco/atualizacao/ClienteDeCanal.java),
que e o unico arquivo do `src/main` com `openConnection` (medido: 1 linha) e o unico que abre
soquete. As tres regras que fecham o local-first aqui:

1. **Nenhum erro de transporte sai da chamada.** Timeout, conexao recusada, DNS, queda no meio e
   corpo acima do teto viram `Estado` com motivo nomeado — nunca excecao. Uma loja sem sinal nao
   pode ver erro nenhum por causa do canal, e o produto nao depende desta chamada para funcionar.
2. **Ausencia de anuncio deixa a memoria falar; recusa de anuncio nao.** Sem resposta (`SEM_REDE`)
   e canal nao publicado (404/410) sao ausencias: se existe uma resposta guardada que **confere de
   novo ao ser lida**, ela assume os campos, o `Estado` passa a ser `NOVIDADE` ou `JA_ATUALIZADO`
   (o que a tela pode afirmar) e a verdade do contato fica em `veioDoCache()` para a maquina e em
   `motivo()` para a pessoa, que continua dizendo "o gateway respondeu 404" antes da frase da
   memoria. Ja um corpo que chegou e nao confere e um *evento*, e engoli-lo atras de uma memoria
   local seria exatamente o jeito de esconder um manifesto plantado — por isso
   `ASSINATURA_RECUSADA` e `RESPOSTA_INVALIDA` retornam sem ler o cache. Nao ha estado novo para
   inventar: haveria dois eixos onde o lojista so precisa de uma frase.
3. **Gravar a memoria nunca e condicao.** O cache e escrito depois da conferencia, e um disco cheio
   ou uma pasta em uso devolve falso e nao interrompe nada: a conferencia da vez aconteceu e o app
   segue sem memoria nenhuma do que veio.

O par ausencia/recusa nao e refinamento de vocabulario: e a diferenca entre "a loja perdeu o sinal
e a tela ainda mostra o ultimo numero que a casa assinou" e "alguem trocou o arquivo do canal e o
aparelho fingiu que nao viu". Os dois lados tem caso na cartilha JUnit (28/11/2026, 23 casos de
`ClienteDeCanalTest`, servidor em 127.0.0.1), incluindo o caso em que o arquivo de cache e trocado
a mao e a leitura recusa em vez de virar versao nova.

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
[1/3] compilando dominio, camada de dados, canal de atualizacao, convite da casa e as provas
[2/3] conferindo o codigo que so existe no celular
      [ok] todo arquivo de aparelho\ compila contra o SDK
[3/3] rodando a prova do canal, do pacote e da instalacao
verificacoes: 132 | falhas: 0
PORTAO VERDE            (codigo de saida 0)
```

O `[2/3]` da roda de 28/11/2026 as **15:56** (relogio da maquina; arvore do convite) compilou os
**quatro** arquivos de `aparelho\`: `EcoBanco`, `IntentDeInstalacao`, `FaixaDeAviso` e o
`CartaoDeConvite` escrito na onda do convite. A prova de que ele entrou no passo e o quarteto
`CartaoDeConvite.class`, `CartaoDeConvite$1.class`, `CartaoDeConvite$2.class` e
`CartaoDeConvite$Controle.class` em
`out\canal\aparelho\br\com\caracore\eco\aparelho\`, gravados as 15:56:27 — depois do ultimo toque no
`.bat` que dispara o passo (15:54:59) e do ultimo toque em qualquer fonte da rodada (15:53:14, em
`ConviteDaCasa.java`). Na roda das 14:55 a evidencia do mesmo tipo foi o par
`FaixaDeAviso.class` + `FaixaDeAviso$1.class`. Compilar
widget nao e executar widget: `android.jar` da bancada tem as classes como esqueleto, entao o que
`[2/3]` garante e que a traducao para `TextView`/`View`/`Intent` esta escrita certa, nao que a faixa
ou o cartao aparecem na tela — isso so com Gradle, `res/layout` e aparelho (docs/02 secoes 3.5 e 3.6).

As **133** verificacoes, por sessao do instrumento (`ferramentas/ProvaCanalAtualizacao.java`).
**(Recontado em 05/12/2026, secao 15.8: a roda de 28/11 media 132, e o +1 e a assercao de que o
endereco do anuncio nao chama `api.github.com`.)**

| Sessao | O que prova |
|---|---|
| 1 ida e volta com assinatura real | par Ed25519 gerado na bancada, `key_id` lido; e tres pernas de adulteracao genuina: payload trocado por baixo da assinatura, um byte mutado dentro do `payload`, um byte mutado dentro da `signature`. A sessao ja teve o erro de re-assinar o payload mutado (o que tornava a prova tautologica) e por isso o instrumento hoje assina uma vez so |
| 2 o espelho aberto nao manda em nada | o espelho do envelope traz `999` / `9.9.9` / `exemplo.com` / hash zerado, e o manifesto conferido traz os valores do payload |
| 3 guardas de formato | 28 assercoes, das quais **25 recusando com o nome do campo na frase**; o fecho da sessao grava `com campo: 22, sem campo: 3` (as tres sem campo sao as do envelope, que nao tem campo a nomear): ausencias, base64 errado, JSON invalido, corpo vazio, lista em vez de objeto, corpo acima do teto de 64 KiB, tipos errados, `appId` de outro produto, canal errado, campo repetido, hex maiusculo ou nao-hex, URL com `?`/`#`/http/host estranho, `publishedAt` sem `Z` ou com dia que nao existe, `minVersionCode` acima do anunciado |
| 4 portao de versao | mais nova, igual, abaixo do minimo, downgrade silencioso |
| 5 conferencia do pacote na pasta privada | aceita um pacote real; vira 1 byte e prova a recusa `sha256` **com o arquivo apagado**; tamanho trocado prova a recusa `sizeBytes` com o arquivo apagado; 4 nomes hostis recusados antes de abrir; arquivo **fora** da pasta de prova nao e tocado |
| 6 a mesma conta do `SHA256SUMS.txt` | linha no formato `sha256sum -c`, modo binario `*`, duas linhas, e o cruzamento com a promessa assinada |
| 7 ordem de instalacao | aceita o `content://` correto; recusa `file://`, autoridade estranha, nome que nao e o do pacote conferido, `PacoteValidado` nulo; e prova por reflexao que `PacoteValidado` e `ManifestoEco` **nao tem construtor publico** |
| 8 cadencia local-first | piso de 60 s, inicio em 15 min, dobrando ate o teto de 24 h, teto de 1 h na falha, pedido manual furando o atraso, relogio atras, e a URL sem `?`/`#`/`imei`/`token`. **(Desde 05/12/2026 a sessao tambem recusa `api.github.com` no caminho e pinna o ativo estavel da release — secao 15.8)** |
| 9 a chave publica do canal esta vazia no codigo | campo vazio recusa, `doApp()` recusa, ida e volta da publica descartavel em base64 e PEM, chave truncada e chave lixo recusadas |
| 10 loja e gateway: o mesmo arquivo pelas duas portas | **26 assercoes**. As duas metades do mesmo endereco escritas por caminhos diferentes (a string que o codigo monta e a que o instrumento escreve a mao, comparadas e nao copiadas); `nomeDoPacote` recusando os cinco nomes hostis (barra, `..`, espaco, vazio, 41 caracteres) com o campo `versionName` na frase; tres anuncios recusados com o campo `apkUrl` porque o arquivo apontado nao e o canonico da versao que o proprio manifesto anuncia (outro nome no mesmo host, host certo fora do caminho `/eco/`, versao 2.0.0 apontando para o arquivo da 1.1.0); o ativo de release no repositorio **continua aceito**, porque a ancora e da loja e nao de todo host; e a vitrine lida da arvore nesta roda: os seis campos padronizados, zero carga de outro servidor, zero link que termine em `.apk` enquanto `dist/` tem zero pacote |
| 11 cartao do aplicativo e vitrine: as mesmas palavras sobre a linha CSO | **12 assercoes**, escritas na onda do convite (28/11). A vitrine e lida da arvore (`docs/index.html`, 31.181 caracteres na roda em que a sessao foi escrita; **28.984 caracteres / 29.598 bytes** na noite do corte da loja; **35.502 caracteres / 36.297 bytes** na onda da vitrine (secao 13.16 do `docs/00`) — como se le da arvore, este numero envelhece a cada onda e nao e cota) e comparada, nao copiada, com o que `comum/ConviteDaCasa` devolve: os dois enderecos de href, os dois nomes longos de gestao letra por letra, os dois rotulos de status, a data-alvo `08/11/2028` presente nas duas superficies, a ausencia de `Release Candidate` e de `lancamento final` (com ou sem acento) nos dois lados, a frase de independencia, o cartao aberto sem `.apk` nem verbo "baixe" com a vitrine tambem sem link de download, e o host que imita o da casa recusado pela ancora do convite **antes** de qualquer clique. Mordida medida: com a data do cartao mutada para `08/11/2029`, esta sessao fechou com `[FALHA]` e o portao ficou `PORTAO VERMELHO` |

**O transporte, medido a parte (28/11/2026).** As verificacoes acima nao abrem soquete, e nao
precisam: quem faz o pedido e [`ClienteDeCanal`](../android/src/main/java/br/com/caracore/eco/atualizacao/ClienteDeCanal.java),
e a cartilha dele e a JUnit (**34** casos na rodada de 05/12/2026, 23 na de 28/11;
`ferramentas\rodar-testes-unitarios.bat`). O desenho da prova
e de proposito: um `HttpServer` real sobe em 127.0.0.1 dentro do teste e o codigo production
(`HttpURLConnection`) e executado de verdade — nao existe duble de transporte neste repo, porque um
duble nao reproduziria timeout, conexao recusada nem corpo cortado no meio. O que a cartilha deixa
gravado como fato, e nao como expectativa: os dois prazos (4 s de conexao, 6 s de leitura) com o
tempo devolvido em `tempoDeRespostaMs()`; o `User-Agent` fixo `CaraCore Eco` e o `Accept`
`application/json` conferidos **no pedido que chegou ao servidor**, junto com `assertNull(ultimaConsulta)`
e a ausencia de `Cookie`/`Authorization` e de qualquer cabecalho que carregue nome de maquina; e as
recusas do portao de endereco (http fora de volta-para-si-mesmo, `?`, `#`, usuario na URL, esquema
estranho, relativo, vazio, nulo) antes de qualquer byte pedido. O contrato do gateway publicado —
o que ele devolve **hoje** no endereco do Eco (404 `not_found`) e nos vizinhos — esta medido na
secao 3.1, e nenhuma prova desta bancada chama `api.caracore.com.br`.

Fechos da mesma rodada, nos outros instrumentos da casa (todos relidos depois de mexer no codigo):

| Instrumento | Medido 28/11/2026 |
|---|---|
| `ferramentas\compilar-e-rodar-bancada.bat` | `verificacoes: 66 \| falhas: 0` → `PORTAO VERDE`, saida 0 |
| `ferramentas\rodar-testes-unitarios.bat` | `OK (98 tests)` em 7,916 s → `PORTAO VERDE`, saida 0 — **reexecutado na arvore congelada da onda da faixa, 28/11/2026 as 14:53 e as 14:54** (logs `out\gate-2026-11-28-c\unitarios.log` e `out\gate-2026-11-28-c\unitarios-2.log`; a primeira dessas duas corridas levou 18,114 s: o tempo varia com a maquina e com a JVM que acabou de ligar, o que nao varia e o total de casos). Composicao medida: 43 casos da cartilha de `dominio/` + **23 de `atualizacao/ClienteDeCanalTest`** + **32 de `atualizacao/AvisoDeNovidadeTest`** (13+22+8+23+32, conferido caso a caso por `grep -c @Test`). A cartilha nova nao abre soquete nenhum: ela monta um `ResultadoDaConferencia` com manifesto assinado de verdade e confere apenas o que a tela pode escrever — os 32 casos somam 0,193 s sozinhos. O preco do transporte continua sendo um caso apenas: o de prazo de leitura, que espera os 6 s do `PRAZO_LEITURA_MS` acontecerem de verdade — a classe do cliente, sozinha, levou 8,2 s. A corrida anterior desta mesma conta, fechada na onda do cliente, marcou `OK (66 tests)` em 8,238 s (log `out\gate-2026-11-28-b\unitarios.log`): superada, nao apagada. A linha viva desta conta tambem esta em `docs/00` secao 4 e `docs/02` secao 7 |
| `ferramentas\validar-esquema.bat` | `PORTAO VERDE - 26 provas no banco, zero falhas` |
| `powershell -NoProfile -File ferramentas\gera-checksums.ps1` | `[NADA]`, saida 1 — esperado: nao ha `.apk` em `dist/`, e o instrumento se recusa a escrever manifesto sem baixavel |
| `ferramentas\validar-camada-dados.bat` | **`verificacoes: 81 \| falhas: 0` → `PORTAO VERDE`** (29/11/2026) — a camada fechou as 6 causas de 28/11 e a regra D6 do buraco de emenda (`docs/00` secao 13.21); nada do canal dependia dela, e continua nao dependendo |

> **Superado na noite de 28/11/2026 (onda do convite):** os 98 casos viraram **142** com os 44 de
> `comum/ConviteDaCasaTest`, o total deste portao virou **132** com a sessao 11 e o `[2/3]` passou a
> compilar **quatro** arquivos de `aparelho\`. A tabela acima e o placar da rodada das 14:53 e fica
> como registro; a linha viva desta conta esta na secao 4 do `docs/00` e na secao 7 do `docs/02`.

O passo `[2/3]` e o `[pulou]` honesto: sem `android.jar` na maquina a saida e `[pulou]`, e isso nao
e falha nem aprovacao. Nesta maquina ha SDK (android-27/33/35/36), entao `aparelho\` foi de fato
compilado contra ele. Compilar o app inteiro (Gradle) nao e deste instrumento, e nao ha `.apk`
produzido por ele.

## 12. O que este documento e este codigo **nao** provam

- **Nada de rede real.** Desde 28/11 o pedido HTTP tem dono no codigo (`ClienteDeCanal`), mas
  nenhuma prova deste repo chama `api.caracore.com.br`: a cartilha JUnit sobe um servidor em
  127.0.0.1 na propria maquina, e o instrumento da secao 11 (**147 verificacoes** em 05/12/2026, com a
  secao 12 desta passada; eram 133 antes do modelo de `latest.json` entrar na arvore)
  continua montando o corpo do
  canal localmente e assinando com chave descartavel. O que isso deixa de fora: o stack de rede do
  Android (a bancada usa o `HttpURLConnection` do JDK de escritorio), um gateway real mal
  configurado (TLS, cache, `Content-Type`, CDN servindo `latest.json` velho), e o comportamento do
  aparelho em rede cativa de verdade — a cartilha simula o portal cativo entregando HTML pelo
  servidor local, o que prova a classificacao, nao a antena.
- **Nada de chave real.** O par desta prova e gerado e jogado fora. A chave publica embutida no
  codigo esta vazia, e a sessao 9 prova a recusa nessa condicao. A custodia da chave real nao foi
  consultada na rodada v1.
- **Nada de instalacao de verdade.** A tela do instalador e do Android, e a troca por cima de um
  app ja instalado — o caso do banco continuar la — so pode ser conferida num aparelho fisico com o
  certificado da casa embutido.
- **Nada de aparencia de tela.** As telas de "ha versao nova" e "recusado porque X" ainda nao
  existem. Desde a onda da faixa (28/11) existe a decisao testada (`AvisoDeNovidade`, 32 casos) e a
  traducao para `TextView`/`View`/`Intent` compila contra o SDK (`FaixaDeAviso`, no passo `[2/3]`).
  A casca de 29/11 tem Activity e `strings.xml`, mas nao tem `res/layout` nem liga a faixa de
  atualizacao. Nenhum aparelho mostrou essa faixa: compilacao nao mede pixels.
- **Nada de `minSdk` decidido** (D-1), **nada de servidor configurado** (D-2), **nada de
  ferramenta de assinatura criada** (D-5).

## 13. Fila para o canal abrir

Ordem em que as coisas precisam acontecer, com quem decide cada uma. **Ate a rodada das 14:37--14:39 de
29/11 nada aqui tinha sido executado**; a rodada das 18:32--19:05 do mesmo dia andou **no disco** os itens
7 e 8 parciais (o `caracore-eco-release-unsigned.apk` medido byte a byte, a recusa da flag de assinatura
executada e o veredito do `apksigner` reexecutado com memoria livre; roteiro de aparelho escrito e nao
executado), cada um com log nomeado. Nenhum item de publicacao (4, 6, 7 na ponta, 9) foi executado.

| # | Item | Dono |
|---|---|---|
| 1 | **Fechado na arvore de trabalho em 29/11/2026.** O item pedia fechar a camada, entao em `PORTAO VERMELHO` `58/7`; o portao hoje devolve `96 verificacoes / 0 falhas`, com a regra D6 e os cenarios compostos (`docs/00` secoes 13.21 e 13.22; logs `ferramentas\out\gate-k\t10-camada-depois.log` e `t11-camada.log`). O `58 / 7` continua sendo o numero do **tronco**, porque nada sobe sem a palavra do dono (`docs/00` secao 13.21, paragrafo final) | quem escreve o `dados/` |
| 2 | Decidir D-1 (`minSdk` x Ed25519) — depende de quem o Eco atende | dono |
| 3 | **Parcial em 29/11/2026.** O Gradle gerou o APK debug v1 (`BUILD.md` secao 10.6), mas os testes Gradle e o lint ficaram vermelhos naquela rodada; a secao 10.7 registra a correcao na raiz dos dois, com **251 testes Gradle / 0 falhas** e **0 erros de lint** na rodada. O manifesto declara activity + servico com **0** `uses-permission` e **sem** `FileProvider`: faltam o provedor, o `res/xml/file_paths.xml` e a permissao de instalar apps desconhecidos. `IntentDeInstalacao` recebe o `content://` de fora; o app nao usa AndroidX, e JUnit e dependencia apenas de teste. Nada no app produz esse endereco ainda | onda do Gradle (proxima passada) |
| 4 | Gerar o par do canal **offline**, guardar a privada em `E:\CC_KEYS`, embutir a publica em `ChaveDoCanal` | dono (chave) + quem programa (linha) |
| 5 | Criar a ferramenta de assinatura do Eco (escreve liberacao) | dono autoriza; entao quem programa |
| 6 | **Reescrito em 05/12/2026 (secao 15.8):** o item dizia "configurar o caminho no gateway (`api.caracore.com.br/releases/eco/latest.json`)". O caminho de leitura nao depende mais disso — o app pede o ativo estavel da release. O que sobe daqui e **anexar o `latest.json` assinado a uma release** e decidir D-2/D-3, e isso e superficie do Release Builder | dono + quem publica |
| 7 | Primeira release com `.apk` assinado pela casa, `SHA256SUMS.txt` e `CERT-FINGERPRINT.txt` **juntos**. **Ensaio medido em 29/11 (pacote as 18:35--18:37, recusa as 18:58, veredito de assinatura as 19:02):** o caminho ate o pacote pronto para assinar foi andado e medido — `assembleRelease` sem a flag produz `caracore-eco-release-unsigned.apk` de 221.860 bytes (SHA-256 `af3fcdfb...13da1ab7`), `unzip -t` integro, `zipalign -c -v 4` com `Verification successful` (saida 0) e o veredito `DOES NOT VERIFY / ERROR: Missing META-INF/MANIFEST.MF` com **saida 1** (as duas chamadas, com e sem `--print-certs`); e a flag `ecoAssinarRelease` **sem** `android/keystore.properties` recusa com `BUILD FAILED in 22s`, saida 1, em `android\build.gradle` **line 29** durante a avaliacao do projeto — **antes** de qualquer tarefa de compilacao, entao o gate funciona e nenhum pacote assinado nasce. Nada foi desativado para chegar ai. Falta o par da casa: nenhuma chave do Eco existe, as duas senhas sao do dono, e `dist/`/release/etiqueta sao da frente de publicacao (`docs/00` secao 13.20). **Fechado em 29/11, hora medida no `gh` e no git nesta passada:** a release `v1.0.0` esta publica em `chmulato/caracore-eco` as `2026-11-29T22:59:15Z` (19:59:15 BRT), `isDraft:false` e `isPrerelease:false`, com tres ativos dos tamanhos do contrato; a etiqueta anotada `v1.0.0` sai as 19:58:32 BRT sobre `28712ec`, o commit das duas somas versionadas (19:58:13 BRT). Nao existe `caracore-eco-releases` (a API devolve 404 medido em 30/11): a release vive no proprio repositorio da oficina. Medido em `dist/`, os tres arquivos do contrato estao juntos na pasta — `caracore-eco-1.0.0.apk` (225.956 bytes), `SHA256SUMS.txt` e `CERT-FINGERPRINT.txt`; os dois textos estao versionados, o binario continua fora do git. O par da casa existe e a chave nao foi lida nem copiada por esta frente. Logs `ferramentas\out\v10d-release.log` (unzip/aapt2), `v15-alvo.log`, `v15-verify.log`, `v15-verify-certs.log`, `v15-zipalign-exe.log` e `v14-ensaio-B-flag-sem-keystore.log`; tabela em `BUILD.md` secoes 10.10 e 10.12 | dono |
| 8 | Ensaio com aparelho fisico: baixar, conferir, trocar 1 byte no espelho, ver o pacote sumir. **Instrumento escrito em 29/11, nao executado:** o passo a passo de dez etapas, com os caminhos medidos nesta maquina e as strings reais das telas, esta em `BUILD.md` secao 10.9, e a caixa P-4 da secao 10.3 aponta para la. `adb devices -l` segue vazio (saida 0), `adb` e `sqlite3` nao estao no PATH e o produto tem **0** chamadas de `Log.` em `android/src/main` — por isso a coleta e por painel, `dumpsys package`, captura de tela e `run-as`. Nada de aparelho foi medido: V-58, P-4 e P-5 continuam abertos ate o celular do dono | dono + bancada |
| 9 | Preencher a ficha da vitrine (`docs/index.html`, sessao `#disponibilidade`) com os valores reais do primeiro pacote e so depois tirar `data-estado="sem-pacote"`. **Cumprido em 30/11/2026:** os seis `data-campo` trazem versao `1.0.0` (codigo `1`), tamanho `225.956 bytes`, soma `a81589fe...1183e650`, certificado da casa (esquema v2), publicacao `29/11/2026` e instalacao manual; a etiqueta passou a `data-estado="pacote-publicado"` e a pagina segue sem nenhum `href` terminado em `.apk` — o arquivo e servido pela Central | quem publica |
| 10 | Ligar o `ClienteDeCanal` ao que existe de verdade. **Cumprido em 05/12/2026 (secao 15.8), com uma sobra:** o chamado existe — `aparelho/ConferenciaDoCanal`, criado no `EcoAplicacao` e perguntado pela batida de 30 s do `ServicoTurnoLocal`, com a leitura feita por `conferir(VersaoDoApp)`. O que falta e o outro lado, a tela: um `res/layout` com os tres IDs da faixa mais o rodape da marca, e a decisao do dono de pintar. Continua valendo o que a linha dizia da onda da faixa: `AvisoDeNovidade` e `FaixaDeAviso` ja tem dono e cartilha | ondas 4 e 5 (sensores e telas) |
| 11 | Uma chamada real ao endereco publicado, medida e registrada na secao 3.1 com data — para trocar "o gateway devolve 404 hoje" por "o gateway devolve o anuncio assinado, e o app o leu". **Meio caminho em 05/12/2026:** o endereco novo foi medido na rua (404 em 9 bytes, secao 15.2 e 15.8), e nenhuma chamada ainda saiu do processo do app | dono (depois do item 6) + bancada |

Na rodada v1, o lint registrou quatro erros em duas chamadas de `java.util.Base64`, disponivel a
partir do API 26 enquanto o minimo declarado e 24. **Essa parte foi corrigida na raiz no mesmo dia**,
com `DescodificadorBase64` no lugar das duas chamadas ([`BUILD.md` secao 10.7](../BUILD.md)); o mesmo
vale para os erros de compilacao dos testes Gradle. O que segue separado da D-1 sobre Ed25519 e
continua aberto: nao houve prova em aparelho antigo, nem escolha de elevar o minimo ou de acrescentar
uma biblioteca.
A wiki do Eco so deve ser acoplada depois que o pacote de release estiver compilado e validado.

O item 9 nao e enfeite: enquanto `dist/` nao tem `.apk`, a vitrine **tem** de se declarar sem
pacote e nao pode ter link terminando em `.apk`. A sessao 10 do instrumento confere as duas coisas
lendo os arquivos da arvore, entao uma ficha preenchida antes da hora ou um botao de download
antecipado deixam de ser um detalhe visual e passam a ser `PORTAO VERMELHO`.

Os itens 4, 6, 7 e 8 sao de quem e dono da chave e do dominio. Uma liberacao de teste feita por quem
escreve este documento, sem a palavra do dono, e exatamente o tipo de erro que a casa ja registrou
em outra linha.

Os itens 10 e 11 entraram na fila em 28/11/2026, quando a consulta de canal passou a ter codigo: a
numeracao antiga nao foi reescrita porque o item 9 ja esta citado acima, mas na ordem real o 11 so
faz sentido depois do 6, e o 10 depende do 3 e das ondas que ainda vao existir.

## 14. Onde eu posso ter errado nesta onda

Registrado na data, com o que foi feito, porque a regra da casa e declarar e nao esconder:

- **A sessao 1 do instrumento era tautologica** na primeira versao: ela remutava o payload e o
  assinava de novo, entao provava que a assinatura de um documento coerente confere — o que nao
  prova nada. Corrigido na mesma onda, com tres pernas que **nao** reassinam. Nenhum dos totais
  escritos depois desta correcao (94 na saida do canal, 120 com a sessao 10, 132 com a sessao 11) e
  o da versao tautologica.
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
  resultado da camada nao mudou** (continua 58/7 — **vencido em 29/11/2026**: o portao fechou `81 / 0`
  com as 6 causas nomeadas e a regra D6, `docs/00` secao 13.21, e `96 / 0` na tarde com os cenarios
  compostos, `docs/00` secao 13.22). Declaro porque a onda anterior tinha dito que
  haveria mudanca.
- **A URL de exemplo deste documento nao aponta para nada publicado.** O
  `apkUrl` da secao 2 (`https://download.caracore.com.br/eco/caracore-eco-1.1.0.apk`)
  e forma, nao endereco publicado: nao ha pacote. Ele fixa o contrato, e a secao 12
  diz o que ele nao prova.
- **Escolhas que um estranho pode contestar** (e tem razao de perguntar): dois hosts do
  GitHub na lista antes de existir release (D-3); parser JSON proprio em vez de uma lib
  (secao 4); regra em tipo em vez de parametro booleano (secao 6, passo 8) — as tres
  estao escritas com o motivo, nao so com o "o que".

Acrescidos na onda do cliente de consulta (28/11/2026), com o mesmo criterio:

- **O clasificador de recusa chamava "assinatura conferida" o que era portal cativo.** O
  `LeitorJson` coloca no slot de campo o **token** onde parou (um `<` de HTML), e a primeira
  versao de `assinaturaDaRecusa` tratava "tem campo" como "o envelope virou manifesto". Um
  pagina de login de hotel passaria a ter selo de assinatura conferida na tela de suporte.
  Achado pela propria cartilha, corrigido na mesma onda com uma lista fechada de nomes
  (`CAMPOS_DO_MANIFESTO`), e o caso que o descobriu ficou na cartilha.
- **O comentario do `Estado` contradizia o codigo, e eu quase corrigi o codigo para bater com
  o comentario.** O javadoc dizia que `Estado` descreve o contato; a regra de produto (e a que
  ficou) e a memoria assumir a frase quando o contato foi ausencia. Trocar o comportamento para
  agradar o texto teria jogado fora o caso da loja que perde o sinal e precisa continuar mostrando
  o ultimo numero assinado. Corrigido o texto, e corrigidos os **dois casos** de cartilha que
  haviam sido escritos a partir do texto velho, nao do comportamento.
- **Escrevi numeros antes de medilos duas vezes nesta onda.** Chutei "uns 13 segundos" para o
  caso de prazo e a conta real da classe e 8,2 s; e o paragrafo da rua dizia que a loja devolve
  "146 bytes de JSON" e que nao havia fato de `HEAD` — medido de novo: 9.379 bytes de HTML do
  GitHub Pages e `HEAD` com 405, `allow: GET, OPTIONS`. Os numeros desta secao sao os da reexecucao,
  nao os do chute. O mesmo vale para o relogio da corrida: as tres linhas de placar diziam 8,636 s
  e passaram a dizer 8,238 s depois do reexecutar na arvore congelada (14:25), com o total de casos
  identico nas duas — tempo e numero de casos sao coisas diferentes, e nota de rodape nao conserta
  numero escrito no corpo.
- **Meti acento num documento que a casa escreve sem acento.** O primeiro texto da secao 3.1 tinha
  26 linhas com letra acentuada; reescrito sem acento e conferido por byte (`grep -cP` com as
  sequencias UTF-8 do a, e, o, a-til: saida 0). O mesmo criterio vale para o codigo: os tres
  arquivos novos e a cartilha sao ASCII puro, como o resto do repo.
- **Os dois instrumentos do canal diziam "quem busca o manifesto e a camada do celular".** Era
  verdade quando escrito; deixou de ser nesta onda, porque agora ha dono para o pedido. Reescrito
  no `validar-canal-atualizacao.bat` e no cabecalho do `ProvaCanalAtualizacao.java` com o nome do
  dono, mantendo o que o instrumento continua nao provando (ele segue sem abrir soquete), e o
  instrumento foi reexecutado depois do toque.

Acrescidos na onda do aviso de novidade (28/11/2026, rodada das 14:41 as 14:56), com o mesmo criterio:

- **A linha fixa do painel engolia a prova quando a faixa aparecia.** `AvisoDeNovidade.linhaDoPainel()`
  devolvia o titulo da faixa nos casos em que havia faixa, entao no caso da memoria conferida
  desaparecia exatamente o "o canal nao respondeu agora" — o unico indice de que quem estava
  falando era o cache e nao o gateway. Achado pela propria cartilha
  (`memoriaConferidaAbreFaixaEAvisaQueFoiAMemoria`, vermelho na primeira corrida de 98 casos),
  corrigido em producao: o painel passou a ser sempre `paraExibir() + " | " + motivo`, e o caso foi
  reescrito para pinar a frase inteira do painel em vez de conferir so "tem a palavra cache". O
  comentario ja dizia que o painel e "o lugar de onde o suporte le"; o codigo nao cumpria.
- **A lista de congelamento estava errada na primeira vez.** Congelei 14 arquivos lendo
  `git status --porcelain`, que agrupa diretorio novo num so item — os tres arquivos desta onda
  (`AvisoDeNovidade.java`, `FaixaDeAviso.java`, `AvisoDeNovidadeTest.java`) nem apareciam na lista.
  Refeita com `--porcelain -uall` sao **33** arquivos, e o `sha256sum -c` dessa lista fechou 33/33
  `OK` no fim das corridas. Importa porque "gate na arvore congelada" so vale se a lista for a
  arvore inteira: `out\gate-2026-11-28-c\freeze-codigo.txt` e `codigo-tocado.txt` ficaram na bancada.
- **O tempo da suite mudou mais que a contagem, e eu quase escolhi um numero so.** A corrida com os
  32 casos novos marcou `Time: 18,114` e a repeticao da mesma arvore congelada marcou
  `Time: 7,916` (logs `unitarios.log` e `unitarios-2.log`, 14:53 e 14:54). Medido por classe: a
  cartilha nova leva 0,193 s sozinha, entao o salto e JVM fria e nao custo dos casos. Os dois
  numeros ficaram escritos, porque o que se promete e a contagem (98), nao o relogio.
- **Acento voltou a vazar para superficie ASCII.** Nas tres linhas novas de codigo e na cartilha o
  corte saiu limpo na primeira escrita, mas no `docs/02-tecnico.md` entraram `secao`, `versao`,
  `ancora`, `refazela`, `so` e `sao` em texto que a casa escreve sem acento. Pego na varredura por
  byte (`grep -nP '[\x80-\xFF]'`) e conferido contra o blob do `HEAD`: o conjunto de bytes nao-ASCII
  do arquivo reescrito e identico ao do arquivo versionado. Vale para os quatro documentos tocados
  nesta onda.

## 15. Checagem de versao nova com o APK hospedado no GitHub — mapa e desenho (05/12/2026, 10:40--11:05 local)

Onda de mapeamento. Nenhum arquivo de codigo, recurso ou esquema foi tocado: `git diff --name-only`
desta passada devolve so Markdown, e `EsquemaBanco.VERSAO` segue `1` (`dados/EsquemaBanco.java:42`).
O que segue e o estado medido do app mais o desenho enxuto para ele descobrir versao nova numa release
do GitHub sem quebrar o uso offline.

### 15.1 O que ja existe (medido, com endereco)

| Camada | Onde | O que faz hoje |
|---|---|---|
| Versao instalada | — | **Ninguem le.** `getPackageInfo` ocorre 0 vezes em `android/src/main` e 0 nas duas suites de teste. As 13 ocorrencias de `PackageManager` sao de permissao (`PERMISSION_GRANTED`) e de `canRequestPackageInstalls()` (`aparelho/IntentDeInstalacao.java:97`). Todo metodo do canal recebe `versionCodeLocal` **por parametro**, de um chamado que ainda nao existe. **(Vencido em 05/12/2026, 11:38--11:43 local, pela Ficha 1 — secao 15.6)** |
| Endereco do anuncio | `atualizacao/PlanejadorDeCanal.java:91` | `https://github.com/chmulato/caracore-eco/releases/latest/download/latest.json`, string fixa. **(Vencido no proprio mapa: ate 05/12/2026 12:35 a linha dizia `api.caracore.com.br/releases/eco/latest.json` na `:66`; a troca e a Ficha 2 estao na secao 15.8.)** |
| Cadencia | `PlanejadorDeCanal.java:40-57` | piso 60 s entre chamadas, 15 min de atraso inicial, teto 24 h, teto de 1 h em falha. **Nada agenda**: 0 ocorrencias de `WorkManager`, `AlarmManager` ou `JobScheduler` em `android/src/main` |
| Formato do anuncio | `atualizacao/ManifestoEco.java:78-95` | `appId`, `canal`, `versionCode`, `versionName`, `apkUrl`, `sha256`, `sizeBytes`, `publicadoEm`, `minVersionCode`, `releaseNotes` |
| Comparacao | `ManifestoEco.eMaisNovaQue(...)`, usada em `ClienteDeCanal.java:348` (era `:201` e `:275`; a onda de 05/12 juntou as duas em uma porta so e a passada de hoje empurrou a linha 5 para baixo, conteudo identico), mais o espelho `anunciaVersaoMaisAntigaQue(VersaoDoApp)` (`ManifestoEco.java:202`), chamado so pela frase de quem nao viu novidade (`ClienteDeCanal.java:366`) | decisao estrita de novidade; `ResultadoDaConferencia.Estado` tem `NOVIDADE`, `JA_ATUALIZADO`, `SEM_REDE`, `CANAL_NAO_PUBLICADO`, `RESPOSTA_INVALIDA`. Igual e atrasado dao o mesmo estado, com frases diferentes |
| Confianca | `VerificadorDeCanal.java` + `ChaveDoCanal.java:37` | envelope Ed25519 (`payload` + `signature`). ~~**A chave publica embutida esta vazia** (`CHAVE_PUBLICA_BASE64 = ""`)~~ **(vencido em 05/12/2026 — secao 15.12: a publica oficial esta colada, o campo esta hoje na linha 46)**, e `chavePublicaDoApp()` recusa com nome proprio quando a linha esta zerada (`:77-82`; eram `:55-60`). Enquanto nao houver anuncio assinado, nenhum caminho — gateway ou GitHub — entrega novidade |
| Hosts do pacote | `ManifestoEco.java:68-72` | `download.caracore.com.br`, `api.caracore.com.br`, `github.com`, `objects.githubusercontent.com`; https obrigatorio, sem `?` nem `#` |
| Ancora do nome | `FichaDaLoja.ancorarNaLoja` | so o host da loja e obrigado ao arquivo canonico; os demais passam (e a decisao D-3, secao 8) |
| Rede | `ClienteDeCanal.java:1-11,182,381-385,77-80` (a faixa do `abrir()` era `:358-362` ate 05/12/2026; movida +23, nada reescrito) | `HttpURLConnection` proprio, sem biblioteca; 4 s de conexao e 6 s de leitura; `IOException` vira `SEM_REDE` (`:211-213`), 404 vira `CANAL_NAO_PUBLICADO` (`:186`), corpo grande demais e recusa nomeada (`:198`). Nenhum `Log.` no caminho |
| Baixar e conferir | `ConferenciaDePacote.java`, `PacoteValidado.java`, `OrdemDeInstalacao.java`, `IntentDeInstalacao.java` | SHA-256 do arquivo conferido contra o manifesto; o intent de instalacao existe, mas o manifest **nao** tem `FileProvider` nem `REQUEST_INSTALL_PACKAGES` (item 3 da fila, secao 13) |
| Tela | `AvisoDeNovidade.java:61-69`, `aparelho/FaixaDeAviso.java` | tres tipos (`NADA`, `NOVIDADE`, `NOVIDADE_ACIMA_DO_MINIMO`) e a faixa ja compilada. Hoje `FaixaDeAviso` e chamada so para `aplicarMarca` em `TelaOperacaoLocal.java:610` — o aviso em si nunca e invocado |
| Cache | `CacheDoCanal.java:33-61` | ultimo corpo guardado como arquivo na pasta privada, relido pelo verificador (a assinatura pega aqueles bytes) |
| Banca | `android/src/test/.../atualizacao/` | 6 arquivos, **118** casos `@Test`, um deles (`ClienteDeCanalTest`, 34) com soquete real em 127.0.0.1 e os outros cinco sem rede nenhuma. **(Recontado em 05/12/2026 pela secao 15.8: a onda do mapa media 91, e a secao 15.7 levou a 102.)** |

Retrato de uma frase: a maquina inteira de decidir e avisar esta construida e testada, falta ligar
duas fichas — **onde o app le a propria versao** e **quem chama a consulta**. A primeira foi ligada
em 05/12/2026 (secao 15.6); a segunda, que e o que botaria rede no caminho, segue nao existindo.
**(Vencido em 05/12/2026, 13:05--14:10 local: as duas fichas estao ligadas, e a segunda -- o chamador
no `Handler` que ja roda o turno -- esta na secao 15.8. O que segue valido e que nenhuma faixa aparece
na tela, porque a chave assinada ainda nao existe.)**

### 15.2 O que o GitHub entrega hoje (medido em 05/12/2026, sem token)

- `https://api.github.com/repos/chmulato/caracore-eco/releases/latest` devolve **200**, 13.895 bytes,
  `tag_name` `v1.0.1`, `draft` falso, 3 ativos. O ativo do APK traz
  `digest: sha256:9aded61768708183dc1b8c087036e0a7370617fccebd00da8b183248e930ddfa`, **igual** a linha
  de `dist/SHA256SUMS.txt` e ao hash do arquivo no disco: o GitHub ja calcula a mesma soma da casa.
- Limite sem autenticacao: **60 requisicoes por hora por IP** (medido: `remaining 58`).
- `https://github.com/chmulato/caracore-eco/releases/latest/download/caracore-eco-1.0.1.apk` devolve
  **200 em 2 redirecionamentos**; o primeiro salto (302) vai para `release-assets.githubusercontent.com`,
  **nao** para `objects.githubusercontent.com` como dizia a D-3. Frase vencida nesta data; o texto
  antigo fica na secao 8 por valor historico.
- `.../releases/latest/download/latest.json` devolve **404** porque o arquivo ainda nao existe, mas o
  redirecionamento ja resolve para `.../releases/download/v1.0.1/latest.json`: o caminho estavel funciona
  sem conhecer o numero da versao.

### 15.3 Desenho proposto

1. **Fonte: um `latest.json` anexado como ativo da release**, lido de
   `https://github.com/chmulato/caracore-eco/releases/latest/download/latest.json` — mesmo envelope
   assinado de hoje, mesma ordem de campos. O app **nao** usa `api.github.com`: 60 requisicoes/h por IP
   nao combina com uma loja com varios aparelhos atras do mesmo NAT, e o JSON da API e largo (13.895
   bytes) para uma decisao de um numero. A mudanca no codigo e uma string em `PlanejadorDeCanal`;
   `ManifestoEco`, `VerificadorDeCanal`, `ConferenciaDePacote` e `AvisoDeNovidade` ficam como estao.
   **(Executado em 05/12/2026, secao 15.8: a string virou o endereco do ativo em
   `PlanejadorDeCanal.java:91`, e as quatro classes citadas nao receberam uma linha.)**
2. **Ficha 1 — `VersaoDoApp.ler(contexto)`**, unico ponto novo de leitura:
   `contexto.getPackageManager().getPackageInfo(contexto.getPackageName(), 0)` e, sem AndroidX
   (`android.useAndroidX=false`, `android/gradle.properties`), a diferenca de API se resolve com
   `Build.VERSION.SDK_INT >= 28 ? longVersionCode : versionCode`. Devolve o par
   `(versionCode, versionName)` uma vez por checagem e e o unico lugar do app que conhece a propria
   versao. Falha (pacote proprio indisponivel) e tratada como `NADA`: sem aviso, sem ruido, sem
   bloqueio — nunca Exception para a tela.
   **(Na implementacao de 05/12/2026 a assinatura virou `VersaoDoApp.ler(fonte)`, e a linha do
   `Contexto` foi morar em `aparelho/FonteDeVersaoDoAparelho.ler(contexto)`. O motivo, os dois
   desvios de API e a medida do portao estao na secao 15.6.)**
3. **Ficha 2 — ligar a chamada ao agendamento que ja existe**: o servico que roda o turno
   (`aparelho/ServicoTurnoLocal`, que ja tem `Handler`) pergunta ao `PlanejadorDeCanal` se a janela
   chegou e invoca `conferir(VersaoDoApp.ler(ctx))`. Agendar **fora** do processo precisa de
   `androidx.work`, que o modulo desligou de proposito — escolha do dono registrada como D-7 abaixo.
   **(Ligada em 05/12/2026, secao 15.8: a batida de 30 s chama `ConferenciaDoCanal.bater(agora)`, que
   so abre fio quando a janela chegou e a chave existe; a D-7 foi resolvida "dentro do processo".)**
4. **Comparacao objetiva:** `manifesto.eMaisNovaQue(versionCodeLocal)`. Se o `versionCode` remoto nao e
   estritamente maior, o estado e `JA_ATUALIZADO` e nenhuma faixa aparece — o app nao oferece
   "atualizar" para a versao que ja esta instalada, nem rebaixa. Se `minVersionCode` passou do local,
   `NOVIDADE_ACIMA_DO_MINIMO`.
   **(Complementado em 05/12/2026 pela secao 15.7: a frase vale, mas o argumento deixou de ser um
   numero solto -- `eMaisNovaQue` agora tambem aceita a leitura `VersaoDoApp`, compara em `long` e
   trata a ausencia de leitura como "nenhuma faixa", inclusive no caminho do minimo.)**
5. **Confianca em duas camadas, com uma so raiz.** A raiz continua sendo a assinatura Ed25519 da casa
   sobre o `latest.json`: hospedagem GitHub, TLS e CDN **nao** substituem a chave soberana (D-5 e item 4
   da fila). O `digest` que o GitHub calcula vira **segunda opiniao na publicacao**: a ferramenta confere
   `digest` do ativo == linha de `SHA256SUMS.txt` == hash medido no build, e recusa publicar se divergir.
   Sem a chave embutida, o canal continua fechado seja qual for a fonte — comportamento correto, nao
   bug.
6. **Continuidade de assinatura e o ponto do Android.** Upgrade so acontece se a chave for a mesma:
   medido em `BUILD.md` secao 10.18, os tres pacotes (1.0.0, 1.0.1, 1.0.2) carregam a impressao
   `5d9d9d24...f411f51c`. A forca bruta dessa regra e do sistema (instalacao com chave diferente e
   recusada pelo gerenciador de pacotes), entao o app nao precisa duplicar a checagem — a ferramenta de
   release e que **nunca** deve assinar com outra chave, e a certidao publicada
   (`CERT-FINGERPRINT-<versao>.txt`) e a prova conferivel.
7. **Ancora estendida ao caminho do GitHub (decisao nova: D-6).** Passar a exigir, para host de GitHub,
   o formato `https://github.com/chmulato/caracore-eco/releases/download/<etiqueta>/caracore-eco-<versionName>.apk`:
   repositorio fixo, tag visivel e nome canonico. Medido: os ativos publicados hoje ja seguem exatamente
   esse nome, entao a regra nao quebra o que esta no ar e fecha o buraco apontado na D-3 (um `apkUrl`
   de github aceito com qualquer nome). A lista `HOSTS_DO_PACOTE` **nao** precisa ganhar
   `release-assets.githubusercontent.com`, porque o que se valida e a string anunciada, e o
   `HttpURLConnection` segue o redirecionamento sozinho.
8. **Offline e falha, sem mudanca de contrato.** Sem rede, 404, corpo acima do teto ou JSON torto:
   o aparelho continua usando o que tem, nenhuma leitura local para, nenhum toque interrompido, nenhum
   erro assustador na tela — e o que os estados `SEM_REDE`, `CANAL_NAO_PUBLICADO` e `RESPOSTA_INVALIDA`
   ja significam, com 4 s / 6 s de prazo e o cache do ultimo corpo conferido. O desenho nao acrescenta
   tela nova de erro.
9. **Passo a passo do que muda quando a onda executar:** (a) `VersaoDoApp` (arquivo novo, ~40 linhas,
   so leitura de `PackageManager`); (b) uma string de endereco e, se o dono quiser, um seletor de fonte
   em `PlanejadorDeCanal`; (c) chamada agendada no servico de turno; (d) regra de ancora por host em
   `FichaDaLoja`; (e) campos extras opcionais no manifesto (`repo`, `tag`, `certFingerprint`) **somente**
   se a D-6 pedir. Nada de banco, nada de permissao nova alem de `REQUEST_INSTALL_PACKAGES` e
   `FileProvider`, que a fila ja cobra do item 3.

### 15.4 Decisoes novas nomeadas (peso de cada uma)

- **D-6 — ancorar o caminho do GitHub.** Custo: quase zero para publicar (o nome ja bate); beneficio:
  o manifesto deixa de poder apontar para qualquer repositorio dos dois hosts. Sem decisao, a superficie
  da D-3 continua aberta.
- **D-7 — agendar dentro ou fora do processo.** Dentro (o `Handler` do turno) nao pede AndroidX e para de
  checar com a tela fechada; fora (`androidx.work`) acorda com o app morto, mas implica religar o
  AndroidX do modulo. O desenho acima funciona nos dois casos; a escolha e do dono.
- **D-2 e D-3 continuam vivas**, agora com um dado novo: o GitHub serve o pacote e o `latest.json` sem
  infraestrutura da casa, entao a pergunta real deixou de ser "onde mora o arquivo" e passou a ser
  "quem assina o arquivo e o que acontece quando o redirecionamento muda de host".

### 15.5 O que esta passada nao fez

Nenhum arquivo de codigo, recurso, layout ou esquema alterado; nenhum build; nenhum `git push`, etiqueta
ou release; nenhuma consulta a `E:` ou `E:\CC_KEYS`; nenhum aparelho ou emulador enderecado. As
medicoes de GitHub foram leituras publicas de HTTP (duas URLs de API e duas de ativo), sem token e sem
escrita. Documento tocado: este `docs/01` e `docs/04-status-e-continuidade.md`.

### 15.6 Ficha 1 ligada — a leitura da versao instalada (05/12/2026, 11:38--11:43 local)

Onda de codigo enxuta. Tres arquivos novos, nenhum deles abrindo soquete, agendando, pedindo permissao
ou tocando banco.

| Arquivo | O que e | Medido |
|---|---|---|
| `atualizacao/VersaoDoApp.java` | a decisao pura: `NADA`, o par bruto, a regra de qual codigo vale | 149 linhas, zero import do Android |
| `aparelho/FonteDeVersaoDoAparelho.java` | a ponte: `Context` -> `PackageInfo` -> `Bruto` | 89 linhas, as unicas chamadas de `getPackageInfo` do app |
| `test/.../atualizacao/VersaoDoAppTest.java` | a cartilha das quatro regras, sem SDK | 126 linhas, 13 casos `@Test` |

**Por que dois arquivos em vez de um.** O desenho desta secao dizia `VersaoDoApp.ler(contexto)` dentro de
`atualizacao`. Isso quebraria o portao da casa: `ferramentas/rodar-testes-unitarios.bat` compila os
quatro pacotes puros com `javac --release 8` e **sem `android.jar` no caminho** -- a cabeca do proprio
script registra que ele existe para rodar sem SDK. Medido antes da onda: zero importa `android.*` em
`dominio`, `dados`, `atualizacao` e `comum`; os 14 arquivos de `aparelho` eram os unicos que importam.
Entao a regra ficou onde pode ser provada (bancada) e o contato com o sistema ficou onde sempre esteve
(`aparelho`), do mesmo jeito que `IntentDeInstalacao` faz com o `FileProvider`.

**Os dois desvios de API, pelos numeros do modulo** (`android/build.gradle`: `minSdk 24`,
`compileSdk 35`):

- `SDK_INT >= TIRAMISU` (33) -> `getPackageInfo(pacote, PackageInfoFlags.of(0L))`; abaixo disso ->
  `getPackageInfo(pacote, 0)`. Os dois bracos existem porque nenhum funciona no outro, e chamar a rota
  nova em aparelho velho daria `NoSuchMethodError`;
- `SDK_INT >= P` (28) -> `getLongVersionCode()`; abaixo disso o campo de 32 bits e o unico lido, e o
  longo vai como `SEM_CODIGO_LONGO` (`-1`). O campo `PackageInfo.versionCode`, depreciado desde o 28, e
  tocado so no braco em que ele e a unica opcao -- por constructo, nao por descuido.

**O que a cartilha prova** (13 casos): leitura completa devolve numero e nome; com o codigo longo
presente ele ganha do curto (2 contra 5 -> 5); sem ele vale o de 32 bits; longo negativo nao e conta como
numero; `Integer.MAX_VALUE` nao estoura; fonte que lanca excecao, fonte que devolve `null`, fonte ausente
e falha de execucao viram todos o mesmo `NADA`, sem subir nada para a tela; nome nulo nao invalida um
codigo valido (vira string vazia); zero e negativo nao sao leitura; e `NADA` nao inventa numero, nome ou
texto.

**Portao medido**: `rodar-testes-unitarios.bat` deu **380 testes** na arvore limpa de `306012f` (base,
7,5 s) e **393 testes, `OK`, 7,7 s** com a onda. O delta e 13 -- exatamente os casos novos, nenhum teste
da casa perdido. A sonda de compilacao do lado Android, roda fora do repositorio com
`javac -source 8 -target 8 -bootclasspath <sdk>/platforms/android-35/android.jar`, passou com exit 0 e
os quatro `.class` esperados; sobrou um unico aviso de depreciacao, na linha do campo de 32 bits do
braco antigo.

**O que esta onda nao fez**: nenhum build Gradle, nenhum `lint` (a abertura H2 segue aberta), nenhum
aparelho ou emulador; `EsquemaBanco.VERSAO` continua 1; nenhuma permissao nova no
`AndroidManifest.xml`; e a Ficha 2 (o chamador) nao foi escrita -- **nada agenda rede**, e nenhuma linha
de produto chama `FonteDeVersaoDoAparelho` ainda. Fica registrada uma conta para quem escrever a Ficha 2:
o `ManifestoEco` compara em `int` (`ManifestoEco.java:80` e `:153`) e o numero instalado agora e `long`.
Nota (05/12/2026, 12:10--12:35 local): essa conta foi fechada pela secao 15.7 -- as portas de
`VersaoDoApp` existem, comparam em `long` e calam o `NADA`. O que continua valendo ai em cima e
so o resto da frase: nenhuma linha de produto chama nenhuma das duas.
**(Vencido em 05/12/2026 pela secao 15.8: a ficha 2 ligou o chamador. Medido na arvore desta
passada, `grep -rn "FonteDeVersaoDoAparelho\." android/src/main` devolve uma unica linha de
produto -- `aparelho/ConferenciaDoCanal.java:115` -- e nenhuma linha de produto chama as portas
de `VersaoDoApp` para pintar faixa: a faixa continua pedido do dono.)**

### 15.7 A conta em `long` — novidade apoiada no `VersaoDoApp` (05/12/2026, 12:10--12:35 local)

A passada deixou a leitura instalada pronta e a decisao ainda falando `int`. Este bloco abre a
porta de `VersaoDoApp` nas tres classes que decidem a faixa, sem fechar a porta de `int` que a
cartilha ja usa: **+210/-3** em 4 arquivos de codigo, nenhum arquivo novo.

- `ManifestoEco.java:167` — `eMaisNovaQue(VersaoDoApp)`: `instalada.codigo() < versionCode`, com a
  leitura ausente respondendo `false`. O numero instalado anda em `long` de ponta a ponta;
  esmagado para `int`, um aparelho acima de 2.147.483.647 pareceria mais velho do que e, e a faixa
  mentiria.
- `ManifestoEco.java:181` — `estaAbaixoDoMinimo(VersaoDoApp)`: o mesmo guarda. Era aqui a
  armadilha: pela porta antiga, um zero de "nao consegui ler" batia `0 < minVersionCode` e virava
  `NOVIDADE_ACIMA_DO_MINIMO` -- a faixa mais alta da casa, levantada por uma leitura que nao
  aconteceu.
- `ResultadoDaConferencia.java:181` e `:186` — as duas perguntas que a tela faz, agora com a
  leitura por objeto. Sao delegacao pura: a regra mora uma so vez no manifesto, e a segunda copia
  da mesma conta e o jeito de as duas portas divergirem na proxima onda sem que nenhuma cartilha
  acuse.
- `AvisoDeNovidade.java:91` — o construtor que recebe `VersaoDoApp`; `:113` e o `decidir` que
  reconfere a estrita contra o aparelho de agora. Um `NOVIDADE` vindo da memoria pode ter sido
  conferido contra uma versao mais antiga, e sem esse reconfere a faixa reabria sozinha depois de
  uma atualizacao feita a mao.

**Por que nao uma classe nova**: a comparacao ja tinha dona (`ManifestoEco`) e a faixa tambem
(`AvisoDeNovidade.decidir`). Um arquivo extra repetindo a conta passaria verde hoje e divergiria
amanha. O que faltava era uma porta, nao um segundo arbitro.

**O que a cartilha prova**: **11** casos novos em `AvisoDeNovidadeTest.java` (**32 → 43**). Remoto
maior avanca; igual nao abre faixa; menor nao oferece rebaixamento; `VersaoDoApp.NADA` nao abre
faixa nem alarme de minimo; `null` no lugar da leitura tambem fica calado; a memoria conferida
contra versao mais antiga nao reabre; o codigo instalado acima de `Integer.MAX_VALUE` nao se
esmaga; e as duas portas do resultado sem manifesto respondem `false`. As **393** provas que ja
existiam passaram como estavam — nenhuma assinatura antiga mudou de sentido, e o unico corpo
reescrito foi o `decidir(r, int)`, que passou a chamar o mesmo `semFaixa(r)` da porta nova, sem
alteracao de comportamento.

**Portao medido nesta arvore**: `rodar-testes-unitarios.bat` devolveu `OK (404 tests)` em `Time:
7,323`, exit **0**, com os cinco arquivos congelados por `sha256sum` antes da corrida e `sha256sum
-c` dando **5 OK** depois — o placar e destes bytes, nao de uma memoria.

**O que esta onda nao fez**: nenhuma linha de produto chama as portas novas, porque a Ficha 2 (o
chamador e o agendamento) continua por escrever — **nada agenda rede**; o `ClienteDeCanal` segue
classificando pelo `int` que recebe, entao as duas portas vao conviver ate a Ficha 2 escolher por
onde o turno anda; nenhum `gradle`, nenhum `lint` (H2 aberta), nenhum aparelho ou emulador;
`EsquemaBanco.VERSAO` continua **1**; nenhuma permissao nova no `AndroidManifest.xml`;
`emulator-5556` nao foi enderecado e nenhuma consulta a `E:`/`CC_KEYS` foi feita.
**(Vencido em 05/12/2026, 13:05--14:10 local, pela secao 15.8: a Ficha 2 foi ligada, o chamador passou
a falar pela porta de `VersaoDoApp`, e pela primeira vez uma linha de produto agenda contato de
rede — dentro do processo, com o canal ainda fechado por falta de chave.)**

### 15.8 Ficha 2 ligada — o anuncio vira ativo da release e o turno passa a perguntar (05/12/2026, 13:05--14:10 local)

Onda de codigo. **8 arquivos alterados (+515/-21) e 1 novo** (`aparelho/ConferenciaDoCanal.java`, 128
linhas). `EsquemaBanco.VERSAO` continua **1** (`dados/EsquemaBanco.java:42`) e as 13 linhas de
`uses-permission` do `AndroidManifest.xml` nao mudaram de letra. Nenhum `gradle`, nenhum `lint`,
nenhum aparelho.

**As duas fichas do mapa, ligadas:**

- **endereco** — `PlanejadorDeCanal.java:91` devolve agora
  `https://github.com/chmulato/caracore-eco/releases/latest/download/latest.json`. E a string do item 1
  da secao 15.3, e nada mais: `ManifestoEco`, `VerificadorDeCanal`, `ConferenciaDePacote` e
  `AvisoDeNovidade` ficaram como estavam, e a guarda de origem do `ClienteDeCanal` nao precisou ser
  tocada porque o endereco ja era aceito por ser https absoluto sem `?`, sem `#` e sem usuario.
  `api.github.com` fica de fora pelo que foi medido na secao 15.2 — 60 pedidos por hora por IP nao
  combina com uma loja com varios celulares atras do mesmo NAT, e 13.895 bytes para responder um numero
  e caro demais. **Medido nesta passada:** o caminho estavel devolve **404 em 9 bytes**, resolvido em
  `.../releases/download/v1.0.1/latest.json`, porque o arquivo ainda nao foi anexado a release nenhuma.
  Anexar e do Release Builder; ate la, o 404 cai no estado `CANAL_NAO_PUBLICADO`, que a cartilha ja
  cobria com o gateway.
- **chamador** — a batida de 30 s que ja existia em `aparelho/ServicoTurnoLocal` pergunta, depois de
  `inspecionarTempo(agora)`, por `aplicacao.conferenciaDoCanal().bater(agora)`. A decisao D-7 (secao
  15.4) foi resolvida **dentro do processo**: nao nasceu `WorkManager`, `AlarmManager`, `JobScheduler`
  nem um segundo relogio — o modulo continua sem AndroidX, de proposito. O custo aceito e o mesmo do
  turno: com a tela fora de cena e o servico parado pelo API 26+, a checagem para. Ela nao perde dado,
  porque o que se adia e uma pergunta, e a pergunta se refaz quando alguem abre o Eco.

**Por que um fio, se o relogio e o `Handler` que ja existia:** `NetworkOnMainThreadException` e
`RuntimeException`, e o `ClienteDeCanal` nao a converte em estado porque nem a ve — ela nasce no
`HttpURLConnection`, no fio que chamou. Entao `bater()` so da a partida e devolve em milissegundos, e um
fio daemon de vida curta, nomeado `eco-canal`, faz o contato; quem limita a vida dele sao os 4 s de
conexao e os 6 s de leitura que ja eram do cliente. O guarda `emVoo` vive num unico
`try/catch/finally`, porque uma excecao fora do caminho nao pode deixar a janela entupida para sempre.

**Uma porta em vez de um numero solto:** `ClienteDeCanal.java` ganhou `conferir(VersaoDoApp)` ao lado do
`conferir(int)` que a cartilha usa desde a secao 4 (+86/-9), e o corpo antigo virou um `private` que
recebe um holder interno `Leitura`). A decisao passou a ser `manifesto.eMaisNovaQue(instalada)`, em
`long`, e o holder so escolhe qual das duas entradas o chamador trouxe — a conta continua tendo um dono
so. `null` entra como `VersaoDoApp.NADA`, nunca como "versao zero". A imprecisao fica escrita no javadoc
em vez de virar surpresa: **sem leitura o estado e `JA_ATUALIZADO`, com o motivo dizendo que a versao
deste aparelho nao foi lida**, e a faixa continua `Tipo.NADA`; dar nome proprio a esse estado e decisao
do dono, junto com a onda da faixa.

**Cadencia com porta unica:** `PlanejadorDeCanal.registrarResultado(agora, resultado)` e o novo ponto
por onde o chamador conta o desfecho, e a regra de desempate mora inteira la, no puro sem Android:
`SEM_REDE` vai para o teto da falha (1 h); `CANAL_NAO_PUBLICADO` e `JA_ATUALIZADO` dobram ate o teto do
dia; `NOVIDADE` e `RESPOSTA_INVALIDA` voltam ao atraso curto de 15 min por serem evento; e `null` recusa
com nome e campo (`RecusaCanal`, campo `resultado`) sem mexer na cadencia. O planejador continua sem
saber se o aparelho tem antena.

**O canal segue fechado, agora sem gastar nada:** com `ChaveDoCanal.CHAVE_PUBLICA_BASE64` vazio
(secao 5), `bater()` devolve antes de criar fio, porque `haChaveEmbutida()` e falso — ligar o chamador
nao poe trafego na loja. **(vencido em 05/12/2026 pela publica oficial colada na arvore — secao
15.12:**
**o estado de chave vazia nao e mais o do codigo; na arvore de hoje quem segura a batida e o relogio
do `PlanejadorDeCanal` junto com o contato em voo, e o caminho da linha zerada continua conferido por
variante em `ferramentas/chave/`.)** A cadencia nasceu no `EcoAplicacao` e nao no servico, pelo mesmo motivo do
banco: o servico morre e renasce com a tela, e um relogio que nasce a cada renascimento esqueceria o
piso de 1 min entre contatos. Ela e criada na primeira batida que perguntar, nunca no `onCreate` —
abrir o canal nao pode acrescentar um passo ao inicio do app, que e o unico momento em que o lojista
espera.

**O que a cartilha prova — 16 casos novos, `404 → 420`:**

- `ClienteDeCanalTest` (+218/-0, secao 8, 11 casos, a classe vai de 23 para **34**): a porta de
  `VersaoDoApp` refaz os contatos de cima — leitura mais antiga abre `NOVIDADE`; igual ou mais nova nao
  oferece nada nem rebaixa; `NADA` fica `JA_ATUALIZADO` nomeando a comparacao que nao aconteceu, com
  `AvisoDeNovidade.Tipo.NADA` e sem filtro de minimo; `null` responde igual; **o codigo instalado acima
  de 2^31 comparado em `long` devolve `JA_ATUALIZADO` na porta nova e `NOVIDADE` na de `int` esmagada,
  no mesmo contato** — e essa a prova de que a porta do numero nao era a do celular; 404 sem cache nao
  inventa versao; memoria conferida assume o pedido sem esconder o que o canal respondeu agora; portal
  cativo e corpo de outra chave recusam sem reabrir faixa e sem reescrever o cache; sem rede nao muda
  nada do uso offline.
- `PlanejadorDeCanalTest` (+101/-0, 5 casos, a classe vai de 5 para **10**): o endereco pinado e o
  do ativo estavel, com https, sem `?`, sem `#`, sem `api.github.com` e sem caminho de versao; contato
  que nao responde cai no teto de 1 h e nao no de 24 h; canal sem anuncio e aparelho em dia dobram ate o
  dia; novidade e anuncio recusado devolvem o atraso curto; e a porta sem resultado recusa nomeando a
  dependencia sem tocar na cadencia.
- As **404** provas que ja existiam passaram como estavam: nenhum estado, nenhum literal de motivo e
  nenhuma assinatura mudaram de sentido. O pacote `atualizacao` vai de 102 para **118** casos em 6
  arquivos.

**Portao medido nesta arvore:** `rodar-testes-unitarios.bat` → `OK (420 tests)` em `Time: 7,661`, exit
**0**; `validar-camada-dados.bat` → `[ok] todo arquivo de aparelho\ compila contra o SDK`, depois
`verificacoes: 101 | falhas: 0` e `PORTAO VERDE`; `validar-canal-atualizacao.bat` → **133 verificacoes
/ 0 falhas** e `PORTAO VERDE` — era 132, e o +1 a assercao nova de que o endereco nao chama a API. O
placar e dos bytes congelados antes da corrida (`sha256sum -c` nos 9 arquivos do lote mais os docs
desta onda), nao de memoria.

**Duas coisas que eu errei no caminho, medidas e nao escondidas:** (a) escrevi o `conferenciaDoCanal()`
lazy no `EcoAplicacao` sem declarar o campo, e o `[2/3]` do instrumento de camada devolveu **3 erros**
`cannot find symbol` — corrigido na passada, com o instrumento reexecutado; (b) o `.bat` devolveu saida
**0** para o powershell mesmo com `[FALHA]` impresso, entao quem le exit code em vez de log teria
aprovado uma arvore vermelha. Regra da casa confirmada na pratica: o veredito se le no log.

**O que fica vencido por esta mudanca, e foi corrigido no lugar:** o endereco antigo
(`api.caracore.com.br/releases/eco/latest.json`) aparecia como fato presente em `docs/01` secoes 2 e
15.1, em `docs/02-tecnico.md:750` (incluindo a linha `PlanejadorDeCanal.java:66`, que agora e `:91`) e
na linha V-53 do `docs/00`; a contagem do instrumento (132) aparecia como numero de hoje em
`docs/01` secao 11. As demais ocorrecoes de "132" em `docs/00` e `docs/02` sao registros datados de
rodadas passadas e ficaram como historico, com esta frase como marcador. `dist/README.md:28` tambem
nomeia o caminho do gateway e **nao** foi tocado: superficie do Release Builder, declarada aqui como
residuo.

**Numeros de linha movidos por esta onda, com as palavras citadas intactas** (re-medidos na arvore do
commit, nao presumidos): em `PlanejadorDeCanal` as constantes de cadencia subiram 3 e a faixa virou
`:40-57`; em `FichaDaLoja` tudo subiu 2 (`:30-50`, `:36`, `:42-45`, `:61-82`, `:102-112`); em
`ClienteDeCanal` os pulos sao desiguais porque a onda abriu portas em tres pontos (`:77-80`, `:182`,
`:186`, `:198`, `:211-213`, `:358-362`) e os dois antigos chamadores de `eMaisNovaQue` (`:201` e
`:275`) viraram uma porta so, `:343`. Os espelhos refeitos foram `docs/01` secao 15.1, as tabelas de
`docs/02` e a linha de `docs/04` que cita o nome do pacote. No mesmo passe o inventario de cartilhas de
`docs/02` (linha 113) foi recontado no disco: 6 arquivos em `test/.../atualizacao/`, 34 casos em
`ClienteDeCanalTest` e 43 em `AvisoDeNovidadeTest`, e a nota correspondente entrou em V-69 no `docs/00`.

**O que esta onda nao fez:** nenhum aviso aparece em tela nenhuma — nenhuma faixa foi pintada, nenhum
botao de "procurar atualizacao" foi criado (o `pedidoManualLibera` do planejador continua esperando a
onda que o criar), nenhum pacote baixado nem instalado; nenhuma chave embutida (a Ed25519 publica
continua vazia, e sem ela o canal fica inerte por construcao); nenhum `latest.json` anexado a release;
nenhum `git push`, etiqueta ou release; nenhum `gradle` nem `lint` (H2 continua aberta); nenhuma
consulta a `E:` ou `E:\CC_KEYS`; `emulator-5556` nao foi enderecado; os repositorios vizinhos nao foram
tocados.

### 15.9 O modelo de `latest.json` da release, conferido na bancada sem chave real (05/12/2026, a partir do tronco `1db4998`)

Onda de estrutura, nao de produto. **1 arquivo novo** (`ferramentas/exemplos/latest.exemplo.json`: 5
linhas, 650 bytes, LF, ASCII por byte) e **1 alterado** (`ferramentas/ProvaCanalAtualizacao.java`,
+123/-0, secao 12). Nenhum `.java` de produto nem de cartilha JUnit mudou: `EsquemaBanco.VERSAO` continua
**1** (`dados/EsquemaBanco.java:42`) e o `AndroidManifest.xml` nao ganhou nenhuma linha de
`uses-permission`.

**O que e o modelo, e por que ele mora na arvore:** a pergunta de quem publica e sempre a mesma — "que
JSON eu anexa na release?". A resposta estava dividida entre a secao 2 (os campos), a secao 3 (o
envelope) e o codigo. Agora existe um arquivo que o verificador do app le de verdade, com valor de
exemplo em cada campo e nenhuma chave dentro. Ele nao se passa por anuncio: `key_id` vale
`"eco-2026-11-exemplo"` e a `signature` sao os 64 bytes zeros em base64, um placeholder.

| campo do payload | valor no modelo | onde a guarda mora |
| --- | --- | --- |
| `appId` | `eco` | `ManifestoEco.java:91` e recusa de produto em `:131` |
| `channel` | `stable` | `ManifestoEco.java:92` e `:134` |
| `versionCode` | `2` | `ManifestoEco.java:93` (inteiro lido como texto, sem `double`) |
| `versionName` | `1.1.0` | `ManifestoEco.java:94` + ancora de nome `FichaDaLoja.java:61` |
| `apkUrl` | `https://download.caracore.com.br/eco/caracore-eco-1.1.0.apk` | `ManifestoEco.java:95`, hosts admitidos `:68-73`, ancora `FichaDaLoja.java:86` |
| `sha256` | 64 hex minusculas | `ManifestoEco.java:96` |
| `sizeBytes` | `2048576` | `ManifestoEco.java:97` |
| `publishedAt` | `2026-12-01T14:00:00Z` | `ManifestoEco.java:98-99` |
| `minVersionCode` | `1` | `ManifestoEco.java:100` + coerencia `:145-150` |
| `releaseNotes` | texto livre | `ManifestoEco.java:101` (opcional por contrato) |

No envelope, `payload` e `signature` sao lidos e conferidos nessa ordem (`VerificadorDeCanal.java:84-89`)
e `key_id` e informativo (`:97-110`). O modelo nao traz o espelho aberto da secao 3: ele e do gateway
que responde ao aparelho, nao do ativo que alguem anexa.

**A prova em dois tempos, e o motivo de serem dois:** com o arquivo cru, o app recusa no campo
`signature` com a frase "a assinatura do manifesto nao confere com a chave da casa". Isso ja diz que
JSON, base64 e envelope estao inteiros, porque a recusa nao caiu em "nao e JSON" nem em `payload`. So
isso nao provaria o conteudo: a assinatura e conferida **antes** de abrir o documento, entao um campo
errado ficaria escondido atras da recusa. Por isso os mesmos bytes do modelo sao reassinados com o par
descartavel da bancada e passam pelo verificador real, e so depois os dez campos sao conferidos um a um.
O que a secao 12 devolve: ao ativo publicado falta **somente** a assinatura feita com a chave da casa.

**O que o espaco pode e o que nao pode:** o modelo tem recuo, para gente ler, e o leitor de JSON tolera
espaco entre os campos do envelope (`LeitorJson.java:329-341`) — a prova disso e o lugar onde a recusa
cai. O payload assinado nao tolera: a forma canonica da secao 2 (virgula e dois-pontos sem espaco, sem
quebra de linha, ordem fixa dos campos) e conferida byte a byte, porque regrava-lo de outro jeito produz
outros bytes e a assinatura nao bateria.

**Portao medido nesta arvore:** `validar-canal-atualizacao.bat` → **147 verificacoes / 0 falhas** e
`PORTAO VERDE` (era 133; os +14 sao a secao 12), com recusas de motivo nomeado indo de 29 para **30** e
os 6 pacotes da pasta de prova intactos. `rodar-testes-unitarios.bat` → `OK (423 tests)` e
`validar-camada-dados.bat` → `verificacoes: 101 | falhas: 0`, os dois sem mudanca de numero porque nada
de produto nem de cartilha foi tocado. O placar e dos bytes congelados antes da corrida
(`sha256sum -c` fora da arvore, no lote desta onda), nao de memoria.

**O que esta passada nao fez:** nenhum `latest.json` foi anexado a release, publicado ou baixado — a
onda escreve o modelo e prova a estrutura dele na maquina; nenhuma chave foi criada, lida ou embutida, e
`E:` / `E:\CC_KEYS` nao foram consultados nem para teste de existencia; nenhuma rede foi aberta pela
bancada (o instrumento nao abre soquete); nenhuma etiqueta ou release criada; nenhum `gradle` nem
`lint`; `emulator-5556` nao foi enderecado; os repositorios vizinhos nao foram tocados. O caminho real
do ativo (`.../releases/latest/download/latest.json`) continua em 404 medido na secao 15.8, e enquanto
`ChaveDoCanal.CHAVE_PUBLICA_BASE64` estiver vazio o canal segue inerte por construcao — o modelo nao
liga nada sozinho.

**Residuo declarado, nao corrigido de passagem:** `dist/README.md:28`, `:57` e `:206` ainda nomeiam o
caminho aposentado do gateway (`api.caracore.com.br/releases/eco/latest.json`) e a tabela de ativos de
`dist/` nao menciona o `latest.json` desta secao. Superficie do Release Builder: fica registrado aqui
como achado, e mexer neles e pedido proprio.

### 15.10 A ponte Android executada na bancada, com dubles de API (05/12/2026, a partir do tronco `3bce1e8`)

A casa deixou escrito, na rodada "Auditoria e re-execucao da Ficha 1" de `docs/04`, que a ponte **nao**
tem caso unitario e que "a prova dela e a compilacao". A secao 15.6 desta folha diz o mesmo de outro
lado: a sonda de compilacao do lado Android passou com exit 0. Nenhuma das duas frases e apagada aqui
-- para a cartilha JVM elas continuam verdadeiras --; o que esta passada acrescenta e o degrau que
faltava: as duas classes de `aparelho/` que falam com o pacote agora sao **executadas** numa maquina
sem celular.

**Como, em tres passos.** O passo `aparelho` de `ferramentas/validar-canal-atualizacao.bat` sempre
compilou `aparelho/*.java` contra o `android.jar` real, para `out\canal\aparelho`. O que nasceu
aqui e o degrau seguinte: os quatro dubles de API de `ferramentas/ponte/android/` e a prova
`ferramentas/ponte/ProvaPonteAndroid.java` sao compilados **sem** o jar na frente, e entao a ponte
roda com `aparelho` primeiro no caminho de classes e os dubles por ultimo. O `.class` conferido e o
mesmo que o SDK produziu; o que muda e o que responde quando a ponte pergunta ao sistema. Se um
duble mentir sobre um nome, um tipo ou um numero de parametro, o desfecho e
`NoSuchMethodError` na bancada -- provado abaixo, no controle 2 -- e nao uma tela da loja.

**Por que os dubles moram em `ferramentas/` e nao em `android/src/`.** Gradle nao le
`ferramentas/`, entao nada daqui entra no APK nem no pacote de teste. E por que a ponte nao perde a
prova de aparelho: continua de pe a cartilha instrumentada de `android/src/androidTest`, que e
outra frente e precisa de Gradle mais emulador.

| Arquivo | O que e | Medido |
|---|---|---|
| `ferramentas/ponte/ProvaPonteAndroid.java` | a prova das duas classes | 431 linhas, 30 verificacoes, 5 secoes |
| `ferramentas/ponte/android/content/Context.java` | duble de `Context` | 46 linhas, os 4 metodos que o produto chama |
| `ferramentas/ponte/android/content/pm/PackageManager.java` | duble do gerenciador, com os dois bracos | 88 linhas, conta qual caminho foi andado |
| `ferramentas/ponte/android/content/pm/PackageInfo.java` | duble do pacote | 36 linhas, `int` curto, `String` e accessor longo |
| `ferramentas/ponte/android/os/Build.java` | duble do numero da API | 46 linhas, `SDK_INT` **sem** `final` de proposito |

**O que os 30 casos conferem.** Ponte da versao (11): API 34 da o codigo de 64 bits e anda so o
caminho das flags; API 27 da o de 32 bits, anda so o caminho antigo e **nao toca** o accessor
longo -- o duble dele lancar `NoSuchMethodError` se for chamado; contexto nulo, `PackageManager`
nulo, `PackageInfo` nulo, fonte que lanca e `versionCode` zero todos devolvem `VersaoDoApp.NADA`,
sem excecao na tela. Batida do canal (8): construtor recusa contexto nulo com nome, `bater()` com
a chave vazia nao cria fio `eco-canal`, nao gasta janela do relogio, nao deixa resultado
pendurado, e a linha de suporte nao expoe endereco nenhum. Relogio (4): a instancia usa o mesmo
`PlanejadorDeCanal` da cartilha e passa a esperar depois de uma tentativa sem resposta. Transporte
que falha (5): a excecao nao sobe para quem bate, a janela em voo e devolvida no `finally`, nada
e registrado como resultado e a falha gasta uma janela em vez de martelar a cada 30 s.

**Tres controles de mutacao, para a prova nao ser enfeite.** (1) Trocar o `TIRAMISU` da ponte por
`999` num `cp` temporario: `verificacoes: 30 | falhas: 2`, saida 1. (2) Trocar `PackageInfoFlags.of(long)`
por `of(int)` num duble: a ponte para de linkar e a JVM devolve
`NoSuchMethodError: ...PackageInfoFlags.of(long)`, saida 1. (3) Apagar a guarda da chave em
`ConferenciaDoCanal.bater()`: `verificacoes: 30 | falhas: 2` -- inclusive um fio `eco-canal` vivo
contado na janela -- saida 1. Os tres rodaram em copia, na maquina, sem tocar a arvore.

**O que fica so no aparelho.** Nenhuma View e instanciada, nenhum `Handler` do
`ServicoTurnoLocal` e disparado de verdade, nenhum soquete e aberto e nenhum `Log` do sistema e
lido. A ordem das duas guardas de `bater()` (chave, depois fio em voo) nao e visivel de fora
enquanto a chave estiver vazia -- a prova registra o efeito de estar bloqueado, nao a prioridade
entre elas. E o `am instrument` de `android/src/androidTest` continua a unica forma de conferir
`getPackageInfo` no sistema real.

**Portoes depois desta passada** (medidos na arvore congelada, 05/12/2026):
`rodar-testes-unitarios.bat` `OK (423 tests)` saida 0; `validar-camada-dados.bat`
`verificacoes: 101 | falhas: 0` saida 0; `validar-canal-atualizacao.bat` ponte
`verificacoes: 30 | falhas: 0` e canal `verificacoes: 147 | falhas: 0`, saida 0. Os tres
instrumentos rodam da raiz do repositorio.

**O que esta passada nao fez**: nenhum `gradle`, nenhum `lint` (H2 segue aberta), nenhum emulator
ou aparelho -- `emulator-5556` nao foi enderecado; nenhuma chave criada, lida ou embutida
(`ChaveDoCanal.CHAVE_PUBLICA_BASE64` continua `""`; o campo, que na epoca desta passada estava na
linha 37, esta hoje na 44 -- movido pela onda da secao 15.11, conteudo do campo intacto) **(as duas
frases venceram em 05/12/2026 na passada da secao 15.12: o campo esta na linha 46 e traz a publica
oficial da casa)**; nenhum
arquivo de produto alterado, `EsquemaBanco.VERSAO` continua **1** (`dados/EsquemaBanco.java:42`) e
nenhuma permissao nova no `AndroidManifest.xml`; `E:` / `E:\CC_KEYS` nao foram consultados nem para
teste de existencia; nenhuma etiqueta, release ou `git push` **(a etiqueta e a release seguem
retidas; o push venceu: `b816dd1` e a ponta de `origin/master` desde 05/12/2026)**.

### 15.11 O canal com a linha da chave preenchida, executado na bancada (05/12/2026, a partir do tronco `d657359`)

**O que esta onda fecha.** As secoes anteriores provaram o canal com a chave **passada por
parametro** e com a linha da arvore **vazia**. O meio -- linha preenchida -- nunca tinha sido
executado, e a leitura desta passada achou ai um defeito de verdade, nao de escrita.

**O achado.** `ServicoTurnoLocal` chama `ConferenciaDoCanal.bater(agora)` numa linha anterior ao
`postDelayed` da propria batida, sem `try`. A guarda chamava `ChaveDoCanal.haChaveEmbutida()`, que
era `normalizar(CHAVE_PUBLICA_BASE64).length() > 0`. `normalizar` **lanca** ao achar caractere fora
do base64. Entao, no dia em que alguem colasse a chave errado, a batida de 30 s lancaria na thread
da tela: o `Handler` perdia a fila, o relogio do turno parava e o processo caia na frente do lojista.
No outro caso -- texto que e base64 mas nao e chave -- a guarda devolvia verdadeiro, o fio
`eco-canal` nascia so para receber uma recusa no construtor do verificador, e a contagem de
tentativas sem resposta do `PlanejadorDeCanal` passava a martelar o mesmo erro ate o teto de uma
hora. Nenhum dos dois estados dependia da rede: dependiam de uma linha de texto.

**A correcao, em dois campos de `ChaveDoCanal`.** `haChaveEmbutida()` agora pergunta se **da para
conferir** (`deBase64` dentro de `try`, recusa vira `false`) e nunca lanca -- quem a chama e o
relogio, na thread da tela. A pergunta "existe alguma coisa colada" mudou de nome,
`haTextoColado()`, e fica em `chavePublicaDoApp()`, para a tela continuar dizendo "ainda nao tem
chave" quando a linha esta vazia e "a chave colada nao presta" quando alguem errou o colar. O
estado publicado -- linha vazia -- nao mudou de comportamento em nada: a frase da recusa e a mesma,
byte a byte, e a corrida `vazia` da prova confere exatamente essa frase.

**O instrumento.** `ferramentas/chave/GerarVarianteChave.java` (212 linhas) le o arquivo real da
chave, confere que a linha procurada aparece uma vez so, gera um par Ed25519 descartavel e escreve
na pasta temporaria da bancada tres copias do mesmo arquivo com so essa linha trocada (`valida`,
`ruim`, `b64`) mais `ParDeExemplo.java` com o par. `ferramentas/chave/ProvaChaveEmbutida.java` (483
linhas) roda o produto de sempre contra a variante colocada **na frente** do classpath; cada uma
das quatro corridas comeca lendo o arquivo da arvore e conferindo que a linha continua `""`. Nada
de segredo entra no repositorio: o par existe enquanto a pasta temporaria existe, e o `.bat` apaga
a pasta no fim. O passo esta dentro de `[3/3]` de `ferramentas/validar-canal-atualizacao.bat`
(+57/-3), que continua com os tres rotulos de sempre porque cinco arquivos e o BUILD.md pinam esses
rotulos. **(frase da linha `""` vencida em 05/12/2026 pela publica oficial colada — secao 15.12:**
**a assercao de abertura passou a conferir que o arquivo real traz a publica de 60 caracteres, e o
`""` virou a quarta variante, gerada na pasta temporaria como as outras tres.)**

**Os quatro casos e o que cada um prova.** `valida` -- 25 verificacoes: a guarda abre; a chave
embutida e a do par de exemplo byte a byte; o corpo assinado vira manifesto com os campos do payload
(`code=2`, `1.1.0`, `min=1`, tamanho); o que nao confere continua de fora -- assinado por **outra
chave**, payload trocado por baixo de uma assinatura valida para outro texto, assinatura de
placeholder, assinatura ausente, assinatura com um byte virado, `key_id` mentiroso -- todos recusados
com o campo `signature`; o espelho aberto do envelope nao manda no que a tela mostra; e o mesmo
corpo honesto continua aceito depois das mutacoes. `ruim` -- 8 verificacoes: a guarda devolve falso
**sem lancar**, e a recusa diz "caractere que nao e base64", nao "ainda nao tem". `b64` -- 9: a
guarda devolve falso sem lancar e a recusa nomeia a chave que nao e Ed25519; a de exemplo ainda
confere quando passada por parametro, o que nao confere e a colada. `vazia` -- 9: o estado publicado
esta intacto, frase incluida. Somando com as outras duas sessoes do mesmo portao, o instrumento
fecha `verificacoes: 30` (ponte) + `147` (canal) + `51` (chave) = **228** verificacoes, `falhas: 0`.

**Controles de mutacao.** Refazer a guarda velha (`normalizar(...).length() > 0`) numa copia
temporaria e rodar os dois casos que a exercitam: `ruim` sai `verificacoes: 8 | falhas: 1` (a linha
que falha e justamente "a guarda do relogio do turno devolve falso, sem lancar", com o
`RecusaCanal` na mao) e `b64` sai `verificacoes: 9 | falhas: 1` (`embutida=true`), ambos com saida 1
-- o instrumento enxerga o defeito que a onda corrigiu. A especificidade vem do proprio caso
`valida`: com a linha preenchida por uma chave e o envelope assinado por **outra**, a recusa e
`signature`; a chave colada nao e uma credencial que se escolhe pela mensagem.

**O que fica por medida, declarado.** Nenhuma corrida abriu soquete: nenhum caso chama `conferir()`,
e a rota com servidor em 127.0.0.1 pertence a cartilha JUnit de `ClienteDeCanalTest`, sob Gradle.
Nenhuma View nem `Handler` executado: a consequencia no relogio do turno e uma prova **composta**, e
cada metade tem instrumento proprio -- aqui, a guarda devolve falso sem lancar; em
`ferramentas/ponte/`, com a guarda falsa a batida nao cria fio `eco-canal` nem toca a pasta privada.
Nada rodou em aparelho nem emulador; `emulator-5556` nao foi enderecado; `E:` / `E:\CC_KEYS` nao
foram consultados, nem para teste de existencia. ~~A chave da casa continua inexistente, e a linha da
arvore continua vazia -- provado dentro da propria corrida.~~ **(vencido em 05/12/2026 pela chave
oficial colada — secao 15.12: a chave da casa agora existe na arvore, e a privada nao; a corrida
`vazia` passou a existir como variante, e a assercao de preservacao virou "a variante esta zerada e a
arvore segue com a oficial".)**

**Dois pinos que vao vencer quando a chave existir.** Em `ClienteDeCanalTest`, o caso
`clienteDoAppRecusaNomeandoAChaveEnquantoNaoHaChaveEmbutida`; em `ferramentas/ProvaCanalAtualizacao`,
a assercao "ainda nao ha chave publica embutida no app". Os dois afirmam o estado de hoje no nome: no
dia em que o dono colar a chave de liberacao, os dois passam a ser falsos e tem de ser reescritos na
mesma onda -- nao antes. **(este "dia" chegou: reescritos em 05/12/2026 na secao 15.12, na mesma
passada da colagem.)**

**Portoes desta passada** (arvore congelada, 05/12/2026): `rodar-testes-unitarios.bat`
`OK (423 tests)` saida 0; `validar-camada-dados.bat` `verificacoes: 101 | falhas: 0` saida 0;
`validar-canal-atualizacao.bat` ponte `30 | 0`, canal `147 | 0`, chave `51 | 0` nas quatro corridas,
saida 0. `EsquemaBanco.VERSAO` continua **1**, `AndroidManifest.xml` nao foi tocado, um commit local
na `master`, ~~sem push, sem etiqueta, sem release~~ **(o "sem push" venceu em 05/12/2026: o lote foi
enviado por ordem do dono na passada que sincronizou `b816dd1` com `origin/master`; etiqueta e release
continuam retidas)**.

### 15.12 A chave publica oficial embutida, e os quatro estados que viraram variante (05/12/2026, a partir do tronco `b816dd1`)

**O que esta onda fecha.** A linha da chave do codigo da casa era `""` de proposito desde que o canal
nasceu. Por decisao do dono, a publica oficial entrou na arvore: `atualizacao/ChaveDoCanal.java` traz
`MCowBQYDK2VwAyEAv68HAImJisMxehn8H9phSPxXa9GZ1cfp0TfDkiqwXMY=` -- **60** caracteres base64 que abrem
em **44** bytes DER com o prefixo SPKI `302a300506032b6570032100` (o decodificador base64 da maquina,
nunca um texto copiado de documento). A privada correspondente nao existe neste repositorio nem nesta maquina, e nada
desta passada consultou `E:` / `E:\CC_KEYS`, nem de existencia. O campo, que o registro anterior desta
mesma secao colocava na linha 44, esta hoje na **46**: as duas linhas a mais sao do comentario de
classe que passou a dizer que a chave existe, e o conteudo da linha e o que importava.

**O que muda no comportamento do app.** `ChaveDoCanal.haChaveEmbutida()` devolve `true` e nao lanca;
`chavePublicaDoApp()` devolve uma publica de 44 bytes cujo `getAlgorithm()`, neste JDK da bancada, e
`EdDSA` -- o nome vem do provedor, nao da casa, entao a assercao aceita `EdDSA` ou `Ed25519` em vez de
presumir um dos dois. A batida de 30 s de `ServicoTurnoLocal` deixa de esbarra na guarda da chave: o
que passa a segura o contato e o relogio do `PlanejadorDeCanal` (piso de 1 min, atraso dobrado, tetos
de 1 h e 24 h) junto com a janela em voo, e nenhuma das duas inventou nada nesta passada. Como o
anuncio ainda nao existe -- `https://github.com/chmulato/caracore-eco/releases/latest/download/latest.json`
devolve **404** com corpo de **9** bytes, medido com `curl -L` nesta passada, o mesmo par de
`302 → 404` da secao 15.9 -- o aparelho que rodar com esta chave colada nao mostra faixa nenhuma: o
`ClienteDeCanal` devolve `CANAL_NAO_PUBLICADO`, o `ConferenciaDoCanal` nao lanca nada para a tela e o
lojista segue usando o app como usa hoje. Offline e assinatura invalida tem o mesmo fim, e a prova dos
tres estados nao e desta passada: `ClienteDeCanalTest` serve `404` em quatro casos proprios, e a ponte
confere que nada fica pendurado nem vira janela de erro.

**O instrumento teve de mudar de forma, nao de tamanho.** Com a linha preenchida na arvore, tres dos
quatro estados que a bancada conferia deixaram de ser alcancaveis pelo codigo da arvore. Entao:

- `ferramentas/chave/GerarVarianteChave.java` (+82/-29) nao procura mais um marcador fixo: procura o
  **comeco** da linha, `public static final String CHAVE_PUBLICA_BASE64 = `, confere que ela aparece
  uma vez so, le o valor que esta la e escreve **quatro** variantes na pasta temporaria -- `valida`,
  `ruim`, `b64` e a nova `vazia` (linha zerada). A assercao de saida nao e mais "a linha esta vazia":
  e "com a linha da chave trocada, o resto do arquivo e byte identico ao da arvore", conferido por
  round-trip. Assim a ferramenta serve tanto a arvore com `""` (ate ontem) quanto com os 60 caracteres
  (hoje) sem trocar uma letra.
- `ferramentas/chave/ProvaChaveEmbutida.java` (+46/-22) comeca cada corrida lendo o arquivo real e
  conferindo que a linha da arvore traz a publica oficial; a corrida `vazia` agora roda contra a
  variante compilada (`src-vazia` na frente do classpath), como as outras tres, e a ultima assercao
  diz as duas coisas de uma vez: a variante esta zerada **e** a arvore segue com a oficial -- ou seja,
  o repositorio nao foi tocado para fazer a prova.
- `ferramentas/validar-canal-atualizacao.bat` (+20/-20) compila as quatro variantes em vez de tres e
  roda as quatro com o mesmo classpath, sem o ramo especial que usava a classe da arvore para o caso
  `vazia`. Os rotulos `[1/3]`, `[2/3]`, `[3/3]` seguem os mesmos.
- `ferramentas/ponte/ProvaPonteAndroid.java` (+67/-40): a secao 3 deixou de se chamar
  `batidaSemChave` e virou `batidaComJanelaNegada`. Gasta a janela com
  `registrarTentativaSemResposta(agora)` **antes** do `bater(agora)` -- com a chave colada, chamar a
  batida com a janela aberta acordaria um fio `eco-canal` de verdade, e esta bancada nao abre soquete.
  As oito assercoes do bloco continuam as oito; uma delas foi reescrita para o que da para medir: com
  a janela ja gasta, `faltaParaConferirMs` nao se move, `tentativasSemNovidade()` continua `0` e
  `horaDeConferir(agora)` continua `false`. As premissas passaram a conferir por reflexao que a classe
  carregada traz a publica oficial, e saiu a nota "k" dizendo que aqui o que segura a batida e o
  relogio e o contato em voo, nunca a ausencia de chave. O disparo de janela gasta nao e uma
  verificacao -- `nota()` e o que nao conta no total --, por isso a sessao fecha os mesmos `30`.
- `ferramentas/ProvaCanalAtualizacao.java` (+36/-18), secao 9: o titulo era "a chave do Eco ainda nao
  existe, e o app recusa por isso" e agora e "a chave publica oficial da casa esta colada no app"; as
  quatro assercoes do bloco conferem a linha de 60 caracteres, a chave devolvida sem recusa, o
  `VerificadorDeCanal.doApp()` nascendo com ela, e -- o ponto que nao pode se perder -- que o corpo
  assinado por **outra** chave continua recusando com o campo `signature`. O utilitario que fazia
  essa ultima pergunta mudou de nome (`podeConferirSemChave` → `appAceitaCorpoDeOutraChave`) porque o
  nome velho descrevia um estado que nao existe mais.
- `android/src/test/.../ClienteDeCanalTest.java` (+10/-8): o caso
  `clienteDoAppRecusaNomeandoAChaveEnquantoNaoHaChaveEmbutida` virou
  `clienteDoAppNasceComAChaveDaCasaSemAbrirSoquete` -- confere o endereco fixo da casa, que montar o
  cliente nao gastou resposta nenhuma no cache duble, e que a linha zerada continua recusando com
  nome quando lida direto. Um metodo sai, outro entra: a contagem da cartilha nao se moveu.
- `aparelho/ConferenciaDoCanal.java` (+10/-7), `aparelho/OperacaoLocal.java` (+5/-2),
  `atualizacao/ClienteDeCanal.java` (+8/-3), `atualizacao/ChaveDoCanal.java` (+10/-8) e o comentario de
  `DescodificadorBase64Test.java` (+2/-1) so realinham o que estava escrito: nenhum dos quatro
  devolve comportamento diferente do que a secao 15.11 mediu, exceto a propria linha da chave.

**Os quatro estados, hoje.** `valida` 25 verificacoes (a guarda abre com a chave de exemplo, o que a
chave nao assinou fica de fora), `ruim` 8, `b64` 9, `vazia` 9 -- as tres ultimas por variante. Somando
com as outras duas sessoes do mesmo portao: ponte `30` + canal `147` + chave `51` = **228**
verificacoes, `falhas: 0`, saida 0. Os totais das tres sessoes sao os mesmos da passada anterior: o
que mudou foi de onde vem o estado conferido, nao quantas perguntas sao feitas.

**Portoes desta passada**: `rodar-testes-unitarios.bat` `OK (423 tests)` saida 0;
`validar-camada-dados.bat`
`verificacoes: 101 | falhas: 0` saida 0; `validar-canal-atualizacao.bat` `30 | 0`, `147 | 0` e as
quatro corridas `25 | 0`, `8 | 0`, `9 | 0`, `9 | 0`, saida 0. **Prova do que foi executado**: os
**11** arquivos de codigo (`.java` e `.bat`) foram congelados por `sha256` as 19:22:24Z UTC, os tres
instrumentos rodaram em sequencia contra essa arvore, e a lista reconfere `OK` nos 11 depois do
disparo -- nada de codigo mudou entre o congelamento e o resultado. As duas edicoes posteriores sao
`BUILD.md` e este arquivo, que instrumento nenhum executa; a contagem de linhas deste ultimo (+122/-13
ate aqui) e do registro, nao da medicao. `EsquemaBanco.VERSAO` continua **1**
(`dados/EsquemaBanco.java`, arquivo nao tocado), o `AndroidManifest.xml` nao foi aberto (mesmas **13**
`uses-permission`), um commit local na `master`, sem push, sem etiqueta, sem release, sem
`reset --hard` nem `git clean -fd`; repositorios vizinhos intocados.

**O que fica por medir, declarado.** O anuncio assinado pela chave recem-colada ainda nao foi
publicado -- isso e do Release Builder, e nenhum aviso de novidade pode ser conferido de ponta a ponta
por falta do arquivo, nao por falta de chave. O `latest.json` do endereco pinado continua 404 (medido
acima), entao o estado "canal aberto, novidade oferecida" segue nao medido em vivo. O que a chave
desbloqueia no aparelho depende da faixa da tela, que e pedido do dono e nao entrou.
