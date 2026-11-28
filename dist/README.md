# Contrato do pacote distribuído

Atualizado em 28/11/2026. Este é o lugar do **contrato**, não do arquivo.
O binário `.apk` não entra no repositório: ele nasce numa release (pedido
explícito do dono). Aqui ficam as provas que permitem a qualquer pessoa conferir
se o arquivo que ela baixou é o arquivo que a casa distribuiu.

| Arquivo | O que é | Existe hoje? |
| --- | --- | --- |
| `caracore-eco-<versao>.apk` | nome do pacote quando ele for publicado (ex.: `caracore-eco-1.0.0.apk`) | **não** |
| `SHA256SUMS.txt` | uma linha por arquivo baixável: 64 caracteres + dois espaços + nome | **não** |
| `CERT-FINGERPRINT.txt` | impressão digital SHA-256 do certificado que assina o pacote | **não** |
| `README.md` | este contrato | sim |

A guarda desta pasta está no `.gitignore` da raiz: `dist/*` barra tudo, com
exceção nominal dos três arquivos de texto. Ao acrescentar um quarto arquivo
aqui, some uma linha de exceção lá — e some o binário continua fora.

## Como o artefato chega aqui

1. O build gera o pacote em `android/app/build/outputs/apk/release/`.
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

## O que ainda não existe (para ninguém procurar)

- Nenhum `.apk` do Eco foi gerado: o build com Gradle ainda não está escrito.
- Nenhuma chave de release do Eco foi criada. As pastas de chave da casa têm a
  do Gaspar (`gaspar-release.jks`, de 11/11/2026) e **nenhum arquivo com nome do
  Eco**. Criar e guardar essa chave é decisão do dono, com custódia própria, e
  ela não entra neste repositório.
- O repositório público `github.com/chmulato/caracore-eco` **existe desde 28/11/2026** (medido:
  `200`, branch `master`). O que isso muda e o que não muda: o código, a licença MIT e os scripts de
  bancada podem ser lidos e conferidos hoje; **continua não havendo release, nem `.apk`, nem link de
  download, nem botão na página do produto** — nada disso depende de abrir o repositório, e sim do
  build com Gradle, da chave de liberação do Eco e da validação de bancada em aparelho físico.
