# GUARDRAILS — cercas operacionais do CaraCore Eco

O que não se faz neste repositório sem ordem explícita e nominal do dono. Não substitui o
`BUILD.md` (como compilar e provar) nem o `docs/00` (as decisões de arquitetura): substitui a
suposição. Cada linha é conferível por comando.

## 1. Publicar

- Nenhum `git push`, nenhuma etiqueta, nenhuma release ou pacote remoto sem pedido do dono para o
  ato. "Commitar" autoriza o commit local; "publicar" autoriza o push. São atos diferentes e um
  não herda a autorização do outro.
- O lote é o caminho nomeado: o `git add` recebe o arquivo desta rodada, nunca `git add .`.

## 2. Segredo e chave

- Chave privada não mora nesta árvore: `secrets/`, `credentials/`, `*.jks`, `*.keystore`, `*.p12`,
  `*.pem`, `*.key`, `local.properties` e `.env*` estão barrados no `.gitignore`. A chave de release
  do APK vive fora do repositório, sob custódia do dono.
- Não listar, ler ou consultar cofre de chaves, segredos, credenciais ou ambientes externos. Um
  portão que pedir segredo para, e a pergunta sobe para o dono.
- A chave pública do canal (`ferramentas/chave/`) é pública e se lê; assinar pacote com chave que
  não é desta casa continua proibido.

## 3. Frente de outra mão

- Vitrine e página comercial (`docs/index.html`, `dist/README.md`, `eco.caracore.com.br`) são de
  custódia do Site Builder: ler e conferir sim, editar ou propor mudança escrita não.
- Release, manifesto assinado, pacote publicado e catálogo do gateway são do Release Builder.
- Repositório irmão fica fora da cerca: nada desta frente escreve em `caracore-*` vizinho.

## 4. Número e prova

- Número em documento vem de medição desta árvore, com data, comando e log; régua herdada de texto
  antigo é hipótese e se escreve como hipótese.
- O congelado (`sha256sum -c`) se tira depois do último toque no código e antes do primeiro portão.
  Byte mexido no lote invalida a corrida, e o portão volta do zero.
- Portão vermelho se declara vermelho; o que não rodou por ambiente (arquivo travado, ferramenta
  ausente, permissão recusada) vai nomeado na lacuna, nunca dentro do placar.

## 5. Conferência rápida

- `git status --porcelain` devolve só o lote nomeado; `git tag --points-at HEAD` devolve vazio;
- `git rev-list --count origin/master..HEAD` é o quanto está local, e `git ls-files` não tem `*.jks`.
