# Status do projeto Eco para continuidade

Atualizado em 01/12/2026. Este documento resume o estado verificado para quem
retomar o trabalho; a especificacao das regras continua em
[03-inventario-regras-negocio.md](03-inventario-regras-negocio.md).

## Estado atual

- Branch de trabalho: `master`, acompanhando `origin/master`.
- As mudancas de cobertura e documentacao desta rodada ainda precisam ser
  registradas no commit e publicadas no remoto.
- O inventario descreve 110 regras de negocio e agora define exatamente um
  cenario canonico por regra, `C-RN001` a `C-RN110`. Os cenarios sao contrato de
  teste, nao afirmacao de que todos os 110 ja estejam automatizados.
- A rastreabilidade da secao 14 ainda agrupa regras por classes de teste; falta
  apontar cada cenario canonico para o metodo de teste especifico e classificar
  a evidência como unitária, instrumentada ou manual.
- `EsquemaBanco.VERSAO` deve permanecer `1`. `docs/index.html` ficou fora do
  escopo e nao deve ser alterado para esta continuidade.

## Verificacoes mais recentes

- Runner JVM: **359 testes aprovados**.
- Gradle JaCoCo: **80,02% de linhas** (3.560/4.449) e **70,73% de branches**
  (1.771/2.504).
- `gradlew lint`: passou.
- Testes instrumentados de `EcoBanco` e `OperacaoLocal` foram executados
  anteriormente em Android/SQLite real. A suíte instrumentada completa da tela
  nao foi repetida nesta rodada; existe historico de falhas nessa suíte, portanto
  nao declarar todos os testes de aparelho verdes sem nova execucao segura.
- A verificacao de texto encontrou **0 U+FFFD** em `android/src`.

Comandos de regressao JVM e cobertura/lint estao documentados em
[BUILD.md](../BUILD.md). Execute tarefas Gradle em sequencia, sem sobrepor
processos Gradle.

## Pendencias para a proxima IA

1. Transformar a matriz da secao 14 em rastreabilidade por ID `C-RN`, indicando
   o nome exato do metodo e se a prova e unitária, instrumentada ou manual.
2. Separar cenarios implementados, parcialmente cobertos e sem prova; cobertura
   JaCoCo global nao equivale a cobertura de regras.
3. RN-001: o teste prova que nome de pessoa nao e obrigatorio; `rotulo` continua
   texto livre. Nao inventar detector de nomes nem política de privacidade sem
   criterio de produto.
4. RN-007: tornar repetivel a prova da operacao sem internet. O historico tem
   execucao instrumentada em modo aviao, mas ainda falta uma garantia automatica
   para execucoes futuras. Diferenciar operacao local de atualizacao opcional.
5. Considerar a margem da meta: 80,02% de linhas e apenas 0,02 ponto percentual
   acima de 80%; continuar melhorando cobertura sem sacrificar o foco nas regras.

## Restrições de continuidade

- Preservar o esquema SQLite v1.
- Nao editar `docs/index.html`.
- Nao acessar `E:\\CC_KEYS` nem interagir com `emulator-5556`.
- Nao substituir provas com SQLite Android real por mocks JVM.
