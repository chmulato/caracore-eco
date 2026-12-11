# Contrato do pacote distribuído

Atualizado em 11/12/2026. Este é o lugar do **contrato**, não do arquivo.
O binário `.apk` não entra no repositório: a release exige pedido explícito do
dono. O pacote de teste fica em `android/build/`, fora desta pasta.

| Arquivo | O que é | Medido nesta rodada |
| --- | --- | --- |
| `caracore-eco-1.0.0.apk` | pacote de release publicado em 29/11/2026 | existe em `dist/` (gitignored) e na release `v1.0.0` |
| `caracore-eco-1.0.1.apk` | pacote de release assinado em 30/11/2026 (`versionCode 2`), **mesma chave** do 1.0.0 | existe em `dist/` (gitignored) **e** na release pública `v1.0.1` (etiqueta anotada `c789316` → commit `775af8d`, publicado às 15:06Z) |
| `caracore-eco-1.0.3.apk` | pacote de release assinado em 08/12/2026 (`versionCode 4`, casca React/Capacitor), **mesma chave** do 1.0.0 e do 1.0.1 | existe em `dist/` (gitignored) **e** na release pública `v1.0.3` (etiqueta anotada `f857e04` → commit `33893d8`, publicada às 11:40Z) |
| `caracore-eco-1.0.4.apk` | pacote de release assinado em 09/12/2026 (`versionCode 5`, casca React/Capacitor, escuta mDNS do segmento Wi-Fi), **mesma chave** do 1.0.0, do 1.0.1 e do 1.0.3 | existe em `dist/` (gitignored) **e** na release pública `v1.0.4` (etiqueta anotada sobre o commit de registro, publicada em 09/12/2026) |
| `caracore-eco-1.0.5.apk` | pacote de release assinado em 09/12/2026 (`versionCode 6`, casca React/Capacitor, máquina de estados da leitura da Rodada 12), **mesma chave** das anteriores | existe em `dist/` (gitignored) **e** na release pública `v1.0.5` (etiqueta anotada sobre o commit de registro, publicada em 09/12/2026) |
| `caracore-eco-1.0.6.apk` | pacote de release assinado em 09/12/2026 (`versionCode 7`, casca React/Capacitor, prova de vida nas duas fontes de leitura da Rodada 13), **mesma chave** das anteriores | existe em `dist/` (gitignored) **e** na release pública `v1.0.6` (etiqueta anotada sobre o commit de registro, publicada em 09/12/2026) |
| `caracore-eco-1.0.7.apk` | pacote de release assinado em 11/12/2026 (`versionCode 8`, textos de balcão mais curtos e espera de rede em laço fechado), **mesma chave** das anteriores | existe em `dist/` (gitignored) **e** na release pública `v1.0.7` (etiqueta anotada sobre o commit `768acc5`, publicada às 19:28Z de 11/12/2026; 3.473.304 B, SHA-256 `eb1e3f91e522d12513e7f73c2cb5203f48581d850f27291408e1bebd413fe9a5`) |
| `SHA256SUMS.txt` | soma dos arquivos de release baixáveis | existe e está versionado desde `28712ec` |
| `CERT-FINGERPRINT.txt` | impressão do certificado de release | existe e está versionado desde `28712ec` |
| `CERT-FINGERPRINT-1.0.1.txt` | certidão da 1.0.1 (chave inalterada, prova no aparelho) | medida em 30/11/2026; versionada desde `6c4f190` e anexada à release `v1.0.1` |
| `CERT-FINGERPRINT-1.0.3.txt` | certidão da 1.0.3 (chave inalterada; upgrade 1.0.1 -> 1.0.3 medido com dados preservados) | medida em 08/12/2026; versionada e anexada à release `v1.0.3`, com exceção nominal própria no `.gitignore` |
| `CERT-FINGERPRINT-1.0.4.txt` | certidão da 1.0.4 (chave inalterada; upgrade 1.0.3 -> 1.0.4 não executado em aparelho, declarado) | medida em 09/12/2026; versionada e anexada à release `v1.0.4`, com exceção nominal própria no `.gitignore` |
| `CERT-FINGERPRINT-1.0.5.txt` | certidão da 1.0.5 (chave inalterada; upgrade 1.0.4 -> 1.0.5 não executado em aparelho, declarado) | medida em 09/12/2026; versionada e anexada à release `v1.0.5`, com exceção nominal própria no `.gitignore` |
| `CERT-FINGERPRINT-1.0.6.txt` | certidão da 1.0.6 (chave inalterada; upgrade 1.0.5 -> 1.0.6 não executado em aparelho, declarado) | medida em 09/12/2026; versionada e anexada à release `v1.0.6`, com exceção nominal própria no `.gitignore` |
| `CERT-FINGERPRINT-1.0.7.txt` | certidão da 1.0.7 (chave inalterada; upgrade 1.0.1 -> 1.0.7 não executado em aparelho, declarado) | medida em 11/12/2026, 12.809 B; versionada e anexada à release `v1.0.7`, com exceção nominal própria no `.gitignore` |
| `SHA256SUMS-bancada.txt` | soma do APK de teste fora de dist/; não é manifesto de release | sim |
| `README.md` | este contrato | sim |

A guarda desta pasta está no `.gitignore` da raiz: `dist/*` barra tudo, com
exceção nominal dos arquivos de texto nomeados; o binário continua fora.

## Duas portas, um arquivo

O pacote que a equipe de eventos baixa na loja é **o mesmo** pacote que o app
recebe pelo aviso de atualização. Não há dois arquivos, dois nomes ou duas somas:

| Porta | Endereço | O que faz |
| --- | --- | --- |
| Loja da casa | `https://download.caracore.com.br/eco/caracore-eco-<versão>.apk` | de onde o arquivo desce, para quem baixa pelo navegador |
| Gateway (aviso assinado) | `https://api.caracore.com.br/releases/eco/latest.json` | campo `apkUrl` do manifesto, que **aponta para o endereço de cima**, byte por byte |

A regra está em código, não em boa vontade: `FichaDaLoja` é dona do host, do
caminho `/eco/` e do nome `caracore-eco-<versão>.apk`; `ManifestoEco` aceita o
endereço do anúncio só quando ele é exatamente o endereço canônico dessa versão
(`FichaDaLoja.ancorarNaLoja`). Host de fora da loja que já está na lista da casa
(ativo de release, por exemplo) não passa por essa âncora. A prova é a sessão 10
de `ferramentas\validar-canal-atualizacao.bat`, medida em 28/11/2026 com
`verificacoes: 120 | falhas: 0` → `PORTAO VERDE`; antes da sessão 10, o mesmo
instrumento media 94.

Por isso a mesma assinatura vale nas duas pontas: **uma** chave de liberação por
linha, sempre a mesma, é necessária para o Android aceitar a atualização do app.
A preservação do banco precisa ser ensaiada em aparelho; a assinatura sozinha
não a comprova. A impressão digital sai em `CERT-FINGERPRINT.txt` junto do primeiro
`.apk` de release.

## A ficha padronizada da loja

São estes os campos que a página do produto (`docs/index.html`) publica para cada
pacote, e onde cada um nasce. Nada é digitado de memória: os três números vêm dos
arquivos que a própria bancada gera no passo de publicação.

| Campo | Fonte do número |
| --- | --- |
| Versão | `versionName` do manifesto assinado, igual ao nome do arquivo |
| Tamanho | `sizeBytes` do manifesto, conferido contra o arquivo baixado |
| SHA-256 | a linha de `SHA256SUMS.txt` desta pasta (gerada por `ferramentas\gera-checksums.ps1`) |
| Impressão digital do certificado | `CERT-FINGERPRINT.txt`, lido do pacote com `apksigner.bat verify --print-certs` |
| Publicado em | `publishedAt` da release no GitHub, em Greenwich (o canal plano `…/releases/eco/latest.json` serve o manifesto do gateway a partir da própria release) |
| Como instalar | os passos da vitrine (`docs/index.html`, seção **Disponibilidade**), que valem para qualquer pacote da casa baixado fora da loja do celular |

A vitrine se declara **com pacote publicado** (`data-estado="pacote-publicado"`)
desde que a ficha traz versão, tamanho, soma, impressão do certificado, data e
instalação — todos conferidos nos arquivos desta pasta e na release `v1.0.0`. A
página continua sem publicar link nenhum que termine em `.apk`: o arquivo é
servido pela Central, e a vitrine aponta para lá. A mesma asserção está no
instrumento do canal (sessão 10), então "página promete o que não existe" deixa
de ser um cuidado e vira verificação.

## Como o artefato chega aqui

1. Após autorização e validação, o build de release gera o pacote em `android/build/outputs/apk/release/` (módulo legado) ou em `ionic/android/app/build/outputs/apk/release/` (casca, rota canônica desde a 1.0.3).
2. Quem publica copia o `.apk` para cá e roda, na raiz do repositório:

   ```
   powershell -NoProfile -File ferramentas\gera-checksums.ps1
   ```

   O script lê cada arquivo da pasta, escreve `SHA256SUMS.txt` no formato do
   `sha256sum -c` do Linux (hex minúsculo, dois espaços, nome, LF, UTF-8 sem
   BOM) e não toca em mais nada. Só entram no manifesto os baixáveis (`*.apk`):
   README, `CERT-FINGERPRINT.txt` e o próprio `SHA256SUMS.txt` ficam de fora,
   porque um manifesto que soma a documentaria fingiria que há o que baixar.
3. A soma do certificado vai para `CERT-FINGERPRINT.txt` no mesmo passo
   (comando no [`BUILD.md`](../BUILD.md), seção 6).
4. Subir qualquer um destes arquivos para o remoto, ou criar uma release, é
   pedido próprio do dono. Nada aqui se publica sozinho.

## Como conferir, em cada sistema

Windows, na pasta do arquivo baixado:

```
certutil -hashfile caracore-eco-1.0.0.apk SHA256
```

Linux ou macOS, com o manifesto na mesma pasta:

```
sha256sum -c SHA256SUMS.txt
```

Assinatura do pacote (Android SDK, `build-tools`; a ferramenta não fica no PATH,
então chame pelo caminho):

```
"%LOCALAPPDATA%\Android\Sdk\build-tools\36.1.0\apksigner.bat" verify --print-certs caracore-eco-1.0.0.apk
```

A casa tem o `apkanalyzer`, mas ele **não** imprime certificado nesta versão
(respondeu `Verb must be one of: summary, file-size, download-size, features,
compare`): o instrumento da linha é o `apksigner.bat`.

O `certutil -printcert -jarfile` que aparece em manual antigo só lê assinatura
JAR (esquema v1). Um pacote assinado hoje costuma ser v2/v3, e o comando responde
"not signed" — o que não significa "sem assinatura".

**A conferência que a casa espera da equipe de eventos:** os 64 caracteres do
`certutil` idênticos aos da linha do `SHA256SUMS.txt`, e o
`Signer #1 certificate SHA-256 digest` do `apksigner` idêntico ao publicado em
`CERT-FINGERPRINT.txt`. Se qualquer dos dois diferir: não instalar, apagar o
arquivo e avisar o suporte (suporte@caracore.com.br). Instalar um pacote fora da
loja do celular exige autorizar isso no próprio aparelho, e a casa orienta o
passo a passo no atendimento.

## Prova do instrumento, medida em 28/11/2026

Sem `.apk` para somar, o instrumento foi provado contra arquivos reais de verdade
numa pasta descartável (`ferramentas/out/ensaio/`, fora do repositório pelo
`.gitignore`): um `LICENSE` copiado para lá com nome de pacote e um `.txt` ao
lado, para provar que só o baixável entra no manifesto.

```
[ok] 1 arquivo(s) somados em ensaio\
66c52aacefee88ba99f00bded228cb6036eba18983106297dbb02fc56b5703f9  caracore-eco-0.0.0-exemplo.apk
```

O mesmo arquivo, conferido por fora, pelos dois caminhos que a equipe usa:

```
sha256sum -c SHA256SUMS.txt   ->  caracore-eco-0.0.0-exemplo.apk: OK   (saida 0)

certutil -hashfile caracore-eco-0.0.0-exemplo.apk SHA256
  66c52aacefee88ba99f00bded228cb6036eba18983106297dbb02fc56b5703f9
  = exatamente os 64 caracteres da linha do manifesto (bate, caractere a caractere)
```

Rodado contra `dist/` de hoje, o mesmo script diz a verdade e sai com 1:

```
[NADA] nenhum baixavel (*.apk) para somar em ...\dist
```

Ferramenta provada; o que falta é o artefato — e o portão dele é a validação de
bancada, não o instrumento.
> **Vencido no dia seguinte:** em 30/11/2026 a pasta tem dois baixáveis (`1.0.0` e
> `1.0.1`), o script soma os dois, `SHA256SUMS.txt` está preenchido e versionado, e a
> validação de bancada fechou com o pacote assinado aberto limpo no aparelho.

A cadeia inteira (soma por dois caminhos diferentes, num pacote Android **real e
assinado** de outra linha da casa, lido sem ser movido nem modificado) também
foi conferida hoje:

```
certutil -hashfile pdv-sms-enviar-2.0.apk SHA256      ->  4fe511ad...459fc2c3
Get-FileHash -Algorithm SHA256 (mesmo arquivo)        ->  4fe511ad...459fc2c3   (bate)
apksigner verify --print-certs                        ->  Signer #1 certificate SHA-256 digest: 27ffb666...50c97c90
                                                        CN = Android Debug  (denuncia pacote de bancada)
```

É este o par de números que `SHA256SUMS.txt` e `CERT-FINGERPRINT.txt` publicam
para o Eco, e é esta a conferência que a página do produto promete. O par do Eco,
medido no pacote de release: SHA-256 `a81589fe…1183e650` e impressão do
certificado `5d9d9d24…f411f51c`, com esquema v2 verdadeiro e v3/v4 falsos.
O par do pacote seguinte, `caracore-eco-1.0.1.apk` (226.192 bytes, `versionCode 2`),
medido em 30/11/2026: SHA-256 `9aded617…e930ddfa` e **a mesma** impressão de
certificado `5d9d9d24…f411f51c` — por isso ele instala por cima do 1.0.0 sem
desinstalar (provado no AVD `eco-rel-33`: `adb install -r` = `Success`).

## Estado local em 30/11/2026

- `dist/` traz os quatro arquivos do contrato: os pacotes `caracore-eco-1.0.0.apk`
  (225.956 bytes) e `caracore-eco-1.0.1.apk` (226.192 bytes), ambos conferidos byte
  a byte contra as linhas de `SHA256SUMS.txt`, o `SHA256SUMS.txt` e o
  `CERT-FINGERPRINT.txt`, mais a `CERT-FINGERPRINT-1.0.1.txt` da rodada de 30/11.
  Os textos estão versionados desde `28712ec` (a certidão da 1.0.1 entrou no
  tronco em `6c4f190`); os binários continuam fora do repositório.
- A 1.0.1 está **publicada**, medido em 30/11/2026 às 12:06 (local): etiqueta
  anotada `v1.0.1` sobre o commit `775af8d`, release pública em
  <https://github.com/chmulato/caracore-eco/releases/tag/v1.0.1> com os três ativos
  (`caracore-eco-1.0.1.apk`, `SHA256SUMS.txt`, `CERT-FINGERPRINT-1.0.1.txt`) e o
  selo *Latest* trocando de lado — a 1.0.0 deixa de ser a mais nova. O `.apk`
  baixado da release é byte a byte o desta pasta (`cmp` = idêntico, 226.192 B,
  `9aded617…e930ddfa`). O par local continua em
  `entrega-release-20261129/eco/1.0.1/` com a mesma soma.
- O que a publicação **não** moveu: o endereço da loja
  (`download.caracore.com.br/eco/caracore-eco-1.0.1.apk`) e o gateway seguem
  descendo o 1.0.0, e a vitrine continua anunciando a 1.0.0. Mover ponteiro de
  download e reescrever vitrine são pedidos próprios do dono — e são frente do
  Site Builder e do Release Builder, não desta.
- A release `v1.0.0` está pública no GitHub e a Central serve o mesmo arquivo em
  `download.caracore.com.br/eco/`. A vitrine registra isso na ficha de
  disponibilidade.
- Continua existindo o APK **de teste** `android/build/outputs/apk/debug/`,
  assinado com certificado Android Debug, e o `SHA256SUMS-bancada.txt` que aponta
  para ele. Nenhum dos dois é release: o sufixo `-bancada` no nome existe para não
  se confundir com o manifesto oficial, e nada desta pasta publica aquele arquivo.
- O canal de atualização **não** está no ar: `…/releases/eco/latest.json`
  responde 404 `no_release`, medido em 30/11/2026. O gateway já conhece o id
  `eco` no código commitado, mas a instância do Railway não foi reimplantada,
  então nenhuma página pode dizer que o canal funciona. A chave de liberação não
  foi consultada nesta rodada.
- O repositório público foi medido em 28/11/2026 (`200`, branch `master`).
