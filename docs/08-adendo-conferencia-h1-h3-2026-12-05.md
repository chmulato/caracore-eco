# Adendo de conferencia documental - H1 e H3 em `3f2fb38`

Execucao de **05/12/2026, 08:40 local**, do Eco Validator sobre a ponta local
`3f2fb38`. Recorte pedido: conferencia documental rapida do fechamento de `H1` e
`H3`, **sem reabrir emulador**, sem alterar codigo Java/Gradle/XML/HTML, sem
empacotar a `1.0.2`, sem etiqueta, sem release e sem `git push`.

Modo: somente leitura na arvore, exceto este arquivo. Nenhuma consulta a `E:` ou
`E:\CC_KEYS` (nem listagem, nem teste de existencia da unidade), nenhum
certificado ou keystore aberto, nenhum comando enderecando `emulator-5556`,
nenhum repositorio vizinho tocado. Nenhum processo `adb` ou `qemu` foi iniciado
nesta passada.

## Veredito

**H1 e H3 estao atendidas em `3f2fb38`. Codigo inalterado. Liberacao tecnica para
o fluxo da `1.0.2` mantida.**

## Alcance do commit (medido)

| Conferencia | Comando | Resultado |
|---|---|---|
| Ponta | `git rev-parse HEAD` | `3f2fb38475493705a3ac5e45dbc98b6eaaa4b935` |
| Arvore antes deste adendo | `git status --porcelain` | **vazio** |
| Distance do remoto | `git status --porcelain -b` | `## master...origin/master [ahead 3]` |
| Arquivos tocados | `git diff --numstat 65eaa5c 3f2fb38` | `9 0 BUILD.md`, `22 7 docs/00`, `25 13 docs/02`, `29 0 docs/04` - **so os 4 Markdown** |
| Codigo e vitrine | `git diff --numstat 65eaa5c 3f2fb38 -- android ionic ferramentas docs/index.html` | **vazio** |
| Codigo desde a base | `git diff --numstat 8ae1c91 HEAD -- android ionic ferramentas docs/index.html` | **vazio** - o codigo de `8ae1c91` (= `d4e9f7d`) segue intacto |
| Blob da vitrine | `git rev-parse 65eaa5c:docs/index.html` / `3f2fb38:docs/index.html` | `522b236f` nos dois - **byte identico** |
| Etiqueta no HEAD | `git tag --points-at HEAD \| wc -l` | **0** |
| Sujeira de whitespace | `git diff --check 65eaa5c 3f2fb38` | saida vazia, exit **0** |
| `U+FFFD` nos cinco arquivos | `grep -c $'\xef\xbf\xbd'` | **0** em `BUILD.md`, `docs/00`, `docs/02`, `docs/04`, `docs/07` |

## H1 - gravada dentro da arvore

- `docs/04-status-e-continuidade.md:170-198` registra os quatro verbos de ambiente com
  comando, valores e somas; `BUILD.md` ganha 9 linhas que apontam para esse item em vez de
  apoiar-se em `mtime`.
- **As somas gravadas no documento batem com os arquivos que este auditor copiou do
  aparelho na manha:** `sha256sum` das copias em `%TEMP%\eco-homolog-3de7672\db\` devolveu
  `2e02c8a632dc7736ab851bfd265314a41c9978ec848f3a418bbc29b7ef2748df` (`caracore_eco.db`,
  155.648 B) e `ebd4507d68f8beee2a4af1e5406406da4b72f41a5dce7652ed72840ac734096f`
  (`eco_cobertura.db`, 45.056 B) - identicos a `docs/04:184-186`.
- A receita de reconfirmacao escrita no documento foi **executada por este auditor** e
  reproduz os valores: `od -An -tu1 -j60 -N4 caracore_eco.db` -> `0 0 0 1`;
  `od -An -tu1 -j60 -N4 eco_cobertura.db` -> `0 0 0 3`.
- Continua correta a medicao de que os logs de 05/12 nao gravavam essa parte: a varredura
  `grep -il -e run-as -e user_version -e "emu kill" -e kill-server` sobre
  `%TEMP%\eco-r1-*.log` devolve **0** arquivos tambem nesta passada.

**Fecho de H1 com uma ressalva de forma:** a evidencia passa a ser reprodutivel por
comando nomeado, mas os dois arquivos copiados do aparelho continuam **fora** da arvore, em
pasta temporaria. O que ficou versionado e a soma, o tamanho e a receita - que e o formato
adequado para o repo (o banco do aparelho nao deve ser commitado). A `R1` deixa de depender
de memoria de sessao.

## H3 - ponteiros reescritos contra os ids reais

- `grep -o 'id="[a-zA-Z0-9-]*"' docs/index.html` devolve **12** ids: `comecar`,
  `como-eco-ajuda`, `conheca-o-eco`, `conteudo`, `cso`, `disponibilidade`,
  `o-que-eco-observa`, `onde-eco-pode-ajudar`, `privacidade`, `rodape`, `suporte`, `topo`.
  `#aberto` e `#cobertura` **nao** estao entre eles, e o texto novo afirma isso com o
  comando medido (`grep -c 'id="aberto"'` = 0, `grep -c 'id="cobertura"'` = 0).
- Cada ponteiro novo foi conferido linha a linha na vitrine:

| Ponteiro corrigido | O que a vitrine tem naquela linha | Veredicto |
|---|---|---|
| `docs/index.html:592` (href do repositorio) | `<li><a href="https://github.com/chmulato/caracore-eco">Codigo-fonte no GitHub</a></li>`, dentro da lista `Ajuda e suporte` do rodape | **OK** |
| `docs/index.html:568` (rodape) | `<footer class="rodape" id="rodape">` | **OK** |
| `docs/index.html:474` (`#disponibilidade`, fala de codigo aberto) | `Pacote publicado em 30/11/2026 - versao 1.0.1. Para Android, gratuito e de codigo aberto.` | **OK** |
| `docs/index.html:472` (abertura de `#disponibilidade`) | `<section id="disponibilidade" data-estado="pacote-publicado">` | **OK** |
| `docs/index.html:349` (`#como-eco-ajuda`) | `Mede presenca e fluxo na cobertura.` | **OK** |
| `docs/index.html:468` (`#privacidade`) | `Eco conta aparelhos, nao pessoas. Os tempos sao estimativa.` | **OK** |
| `docs/index.html:313` / `:315` / `:184` / `:219-229` (os velhos) | `</g>`, `<text ...>Aparelho</text>`, `.ficha thead th{...}` e blocos `@media print` | **OK: o texto novo diz que sao SVG/CSS, nao ancora** |

- Os zeros afirmados no texto novo conferem: `escuta`, `Contado como fato`,
  `Nada colhendo` e `veredito` tem **0** ocorrencias em `docs/index.html`.
- Nenhum arquivo da trilha ativa continua citando `#aberto` ou `#cobertura` como se
  existissem: as ocorrencias restantes em `docs/00` (`:679`, `:1135`, `:1742-1743`, `:3372`)
  e em `docs/02:1184` sao **narrativa historica** da onda que criou e depois removeu as
  ancoras, redigidas no passado - o que e o tratamento correto, nao ponteiro vivo.

### Nuances medidas em H3 (forma, nao conteudo)

- **A1 - contagem de destinos depende do instrumento.** `docs/00:590` grava **15 ocorrencias
  / 11 destinos** com o comando `grep -oE '<a [^>]*href="https?://[^"]+"'`. Medido hoje:
  esse comando literal da **15 ocorrencias / 12** saidas unicas, porque a expressao captura o
  atributo inteiro do `<a>` e dois links com o mesmo destino mas classes diferentes contam
  separados. **Os 11 destinos do documento estao certos** se a contagem for por URL:
  `grep -o 'href="http[^"]*"' docs/index.html | wc -l` = 16 (15 de `<a>` + 1 `canonical`) e
  `... | sort -u | wc -l` = 12 (11 entre os `<a>`). Recomendo nomear o comando por URL na
  linha, para o proximo leitor nao tirar 12.
- **A2 - "o do repositorio aparece 1 vez" e verdadeiro por URL, falso por subcadeia.**
  `grep -n 'github.com/chmulato/caracore-eco' docs/index.html` devolve **2** linhas:
  `:511` (`.../caracore-eco/releases/tag/v1.0.1`, um destino diferente) e `:592` (a URL
  pelada do repositorio). Como URL pelada, aparece **1** vez - como a linha afirma. Vale
  escrever o comando exato para o numero nao virar discussao.
- **A3 - acentos.** O delta de linhas com caractere fora do ASCII introduzido por
  `3f2fb38` foi medido: `BUILD.md` 1065 -> 1067, `docs/00` 418 -> 421, `docs/02` 162 -> 163,
  `docs/04` 10 -> 10. Os tres primeiros arquivos ja convivem com centenas de linhas acentuadas,
  entao o acrescimo segue a convencao de cada arquivo. Contando as linhas **somadas** pelo
  `3f2fb38`, sao 2 em `BUILD.md`, 4 em `docs/00`, 3 em `docs/02` e **0** em `docs/04`: o bloco
  novo daquele arquivo nao acrescentou acento nenhum, e os 10 que ele tem sao antigos.
  Nenhum dos cinco arquivos tem `U+FFFD`.

## Residuo nomeado (nada editado aqui)

- **R-07:** o laudo [docs/07-laudo-homologacao-2026-12-05.md](07-laudo-homologacao-2026-12-05.md)
  continua descrevendo `H1` (linha **106**) e `H3` (linha **119**) como ressalvas em aberto -
  inclusive "Fora do recorte pedido, nada editado" na de `H3` - porque `3f2fb38` tocou os outros
  quatro arquivos e **0** ocorrencias de `docs/07` na lista dele. O estado correto hoje e:
  `H1` e `H3` **fechadas em `3f2fb38`**, `H2` e `H4` **ainda abertas**. Um adendo de duas
  linhas no laudo fecha a contradicao; fica para pedido proprio, porque editar o laudo nao
  estava no escopo desta conferencia.

## Liberacao para o fluxo de pacote/release `1.0.2`

**Mantida.** O codigo nao se moveu desde a base homologada: `git diff --numstat 8ae1c91 HEAD`
sobre `android/`, `ionic/`, `ferramentas/` e `docs/index.html` devolve **vazio**, entao as
evidencias do laudo continuam valendo para a ponta atual - portoes `380`, `26 provas`,
`101|0`, `132|0` com 6 pacotes e 29 recusas, e os **37** testes instrumentados em 4 classes
com `user_version` 1 e 3. Permanecem as duas condicoes de superficie do laudo: empacotar a
partir de `8ae1c91` ou descendente so de documentacao, e a decisao de assinatura
(keystore/Ed25519) na mesa do Release Builder. `H2` (lint `release` nao reprodutivel) e
`H4` (artefatos historicos em pasta temporaria) seguem abertas e nao travam o codigo:
`H2` e de relatorio, `H4` e de guarda de evidencia.

Este adendo **nao** empacota, **nao** assina, **nao** cria etiqueta, **nao** envia nada ao
remoto e **nao** reabre aparelho ou emulador.
