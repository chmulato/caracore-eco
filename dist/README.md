# Contrato do pacote distribuído

Atualizado em 29/11/2026. Este é o lugar do **contrato**, não do arquivo.
O binário `.apk` não entra no repositório: a release exige pedido explícito do
dono. O pacote de teste fica em `android/build/`, fora desta pasta.

| Arquivo | O que é | Medido nesta rodada |
| --- | --- | --- |
| `caracore-eco-<versao>.apk` | pacote de release a publicar | **não existe em dist/** |
| `SHA256SUMS.txt` | soma dos arquivos de release baixáveis | **não existe** |
| `CERT-FINGERPRINT.txt` | impressão do certificado de release | **não existe** |
| `SHA256SUMS-bancada.txt` | soma do APK de teste fora de dist/; não é manifesto de release | sim |
| `README.md` | este contrato | sim |

A guarda desta pasta está no `.gitignore` da raiz: `dist/*` barra tudo, com
exceção nominal dos quatro arquivos de texto; o binário continua fora.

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
| Publicado em | `publishedAt` do manifesto, em Greenwich |
| Como instalar | os passos da vitrine (`docs/index.html`, seção **Onde baixar**), que valem para qualquer pacote da casa baixado fora da loja do celular |

A vitrine se declara **sem pacote** (`data-estado="sem-pacote"`) enquanto a
coluna do meio da ficha disser **"— não publicado"**, e não publica link nenhum
que termine em `.apk`: o link só entra junto do arquivo que ele aponta. A mesma
asserção está no instrumento do canal (sessão 10), então "página promete o que
não existe" deixa de ser um cuidado e vira verificação.

## Como o artefato chega aqui

1. Após autorização e validação, o build de release gera o pacote em `android/build/outputs/apk/release/`.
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

A cadeia inteira (soma por dois caminhos diferentes, num pacote Android **real e
assinado** de outra linha da casa, lido sem ser movido nem modificado) também
foi conferida hoje:

```
certutil -hashfile pdv-sms-enviar-2.0.apk SHA256      ->  4fe511ad...459fc2c3
Get-FileHash -Algorithm SHA256 (mesmo arquivo)        ->  4fe511ad...459fc2c3   (bate)
apksigner verify --print-certs                        ->  Signer #1 certificate SHA-256 digest: 27ffb666...50c97c90
                                                        CN = Android Debug  (denuncia pacote de bancada)
```

É este o par de números que `SHA256SUMS.txt` e `CERT-FINGERPRINT.txt` vão
publicar para o Eco, e é esta a conferência que a página do produto promete.

## Estado local em 29/11/2026

- Existe um APK **de teste**, `android/build/outputs/apk/debug/caracore-eco-debug.apk`,
  versão `1.0.0`, código `1`, assinado com certificado Android Debug. Não é release.
- `SHA256SUMS-bancada.txt` aponta para esse arquivo fora de `dist/`. Para conferi-lo,
  execute `sha256sum -c SHA256SUMS-bancada.txt` dentro de `dist/`. O arquivo pode
  ser sobrescrito por outro build; a soma só vale para os bytes conferidos nesta rodada.
- Em `dist/` não há APK de release, `SHA256SUMS.txt` nem `CERT-FINGERPRINT.txt`.
  A chave real não foi consultada nesta rodada; assinatura e publicação dependem
  de autorização própria e de validação em aparelho físico.
- O repositório público foi medido em 28/11/2026 (`200`, branch `master`).
  A existência de código público não transforma o APK de teste em pacote liberado.
