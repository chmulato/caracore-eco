# Como contribuir

O CaraCore Eco é mantido pela Cara Core Informática. Toda contribuição — código,
teste, documento ou correção — é aceita somente com o **Developer Certificate of
Origin (DCO)**: o autor confirma que tem o direito de enviar aquele conteúdo e
concorda com a licença do projeto (GPL-2.0-only).

## Assinatura obrigatória

Todo commit deve sair assinado:

```
git commit -s
```

Isso acrescenta ao commit a linha:

```
Signed-off-by: Nome <email>
```

O nome e o email devem ser os do autor real e iguais aos configurados no Git
(`git config user.name` e `git config user.email`). Commit sem a linha
`Signed-off-by:` não entra no projeto.

## Verificação

A linha `Signed-off-by:` é conferida em todo commit a partir de 13/12/2026, data
em que a regra passou a valer neste repositório. Commit sem a linha é devolvido no
pull request. Commits públicos anteriores a essa data não são reescritos nem
invalidados por não a terem: a verificação não altera o histórico já publicado.

## Fluxo

1. Abra uma branch a partir de `master`.
2. Faça commits pequenos, cada um assinado com `git commit -s`.
3. Rode os testes da frente alterada: `npm test` em `ionic/` e os portões de
   `ferramentas/` descritos no `BUILD.md`.
4. Abra o pull request explicando o que muda e por quê.

Ao contribuir, você concorda que a contribuição é distribuída sob a
`SPDX-License-Identifier: GPL-2.0-only`.

## Cabeçalho nos arquivos

Todo arquivo-fonte começa com o cabeçalho SPDX de licença e autoria. Não remova
nem altere esse cabeçalho.
