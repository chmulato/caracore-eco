# Plano de fechamento dos pontos em aberto

Registrado em 02/12/2026 para continuidade por pessoas e outras IAs. Este e
um plano, nao uma declaracao de que as etapas foram executadas. O contexto
verificado esta em [04-status-e-continuidade.md](04-status-e-continuidade.md).

## Revisao de escopo posterior ao plano

O usuario redefiniu o objetivo para estimar a permanencia media de
aparelhos na cobertura, sem cadastro, e decidiu retirar a operacao por
etiquetas. Wi-Fi ambiental e preferencial, com selecao manual de Bluetooth
quando indisponivel. A jornada principal local agora usa sessoes por janela
de silencio; a operacao anterior e seus dados estao preservados. Permanecem
pendentes a validacao de campo e a interrupcao abrupta real do processo (kill
ou queda de energia). A prova do banco, da migracao ate a versao 3 e da
interface foi executada em aparelho isolado em 05/12/2026, no emulador `eco-qa-33`
(API 33): checkpoint visivel depois de reabrir banco e observador, linha de
presenca removida quando a sessao encerra, identificador cru ausente do
arquivo e 14 testes de tela. O registro anterior, de 03/12/2026, nao tinha artefato de
execucao por tras da classe de cobertura: o `OK (7 tests)` ali escrito era contagem de metodo
no arquivo, e a unica corrida dessa classe gravada em disco naquela arvore deu `Tests run: 5,
Failures: 5`. A historia e as saidas da execucao de 05/12/2026 estao na ressalva `R1` de
[04-status-e-continuidade.md](04-status-e-continuidade.md). A retomada provada e a de alavancas reabertas
pelo proprio teste, que ainda nao e a morte real do processo. Checkpoints
periodicos reduzem a janela de perda, mas o ultimo sinal
salvo pode estar ate um ciclo de amostragem atrasado. Marcos restauraveis de
zeramento nao sao copia externa do banco.

As etapas abaixo refletem o escopo anterior: a rastreabilidade das 110 regras,
o campo `rotulo`, a fonte de roteador e os cenarios de cadastro nao constituem
mais prioridades automaticas da nova jornada. Reclassifique as regras e
cenarios para o novo objetivo antes de tomar a matriz historica como contrato.
Consulte a secao inicial do [inventario](03-inventario-regras-negocio.md).

## Ponto de partida

- Referencia de codigo ao elaborar o plano: commit `c34ea64`. A proxima versao
  em desenvolvimento e `1.0.2`, codigo `3`; nao ha release 1.0.2 publicada.
- Existem 110 regras com um cenario canonico por regra. A associacao por metodo
  e a prova de todos esses cenarios ainda nao foram estabelecidas.
- Ultimas evidencias registradas: o placar de JVM, lint e cobertura e de 03/12/2026, medido na
  arvore do lote de codigo versionada depois em `d4e9f7d` (o `android/build/reports/jacoco/
  debugUnitTest/report.xml` tem data 03/12/2026 03:50 local e o commit e de 06:00, entao a
  execucao usou o conteudo que virou esse commit; o rotulo antigo `52484ce` se referia a `HEAD`
  daquele momento, nao ao codigo medido). Sao 380 testes JVM nos dois instrumentos (bancada
  `OK (380 tests)` e Gradle na
  variante `debug`, 26 suites, zero falha). Lint aprovado (0 erros; 87 avisos no
  debug, 18 no release). Cobertura medida na mesma arvore: 80,47% de linhas e
  70,93% de branches, com `--rerun-tasks`; a corrida anterior, sem forcar
  reexecucao, deu 71,01% (oscilacao de mais ou menos 2 branches no numerador).
  Os 80,02% e 70,73% de 01/12/2026, medidos com 359 testes, seguem como
  referencia historica. Os 37 testes instrumentados foram aprovados em 05/12/2026, no emulador
  isolado `eco-qa-33` (API 33) -- 14 na classe de interface, 7 na de cobertura, 12
  no `EcoBanco` e 4 na `OperacaoLocal`.
- O inicio e as estatisticas possuem navegacao fixa e tema claro inspirado no
  mascote. A distribuicao estatistica representa contagens por faixa, conforme
  explicado no status e no [BUILD.md](../BUILD.md). Ela nao demonstra coleta
  continua; a fonte Wi-Fi injetada em testes nao prova integracao real.
- Nao houve validacao da usabilidade com pessoas leigas. As telas de
  configuracao nao fizeram parte do escopo de interface desta etapa.

## Etapas e criterios de conclusao

### 1. Rastreabilidade das regras — iniciar primeiro

- Refinar a secao 14 do [inventario](03-inventario-regras-negocio.md) para
  relacionar cada `C-RN001` a `C-RN110` ao seu oraculo, metodo de teste ou
  outra evidencia, e tipo de prova: unitaria, instrumentada ou manual.
- Classificar cada cenario como coberto, parcial ou sem prova; registrar o
  motivo e o que falta. Uma referencia a uma classe ou percentual global de
  cobertura nao basta para confirmar o cenario.
- **Concluida quando:** os 110 cenarios estiverem classificados e cada
  classificacao tiver evidencia ou lacuna explicitada, sem declarar cobertura
  inexistente.

### 2. Regressao e funcionamento offline

- Usar a classificacao da etapa 1 para priorizar riscos, criar testes
  unitarios para regras e limites que possam ser isolados e preservar provas
  instrumentadas onde Android ou SQLite real forem necessarios.
- Automatizar uma prova repetivel da RN-007 sem conectividade de internet,
  incluindo perda durante o uso e verificacao das jornadas locais aplicaveis.
  Distinguir rede, radios e atualizacao opcional; nao presumir que ativar modo
  aviao sozinho exercita a leitura Bluetooth.
- Reexecutar as verificacoes pertinentes e medir JaCoCo novamente, registrando
  versao, comandos, resultados e eventuais limites.
- **Concluida quando:** os cenarios priorizados tiverem prova aprovada, a
  verificacao offline for repetivel e as lacunas restantes estiverem
  registradas; a cobertura medida nao substitui a matriz por regra.

### 3. Privacidade e campo `rotulo`

- Obter decisao de produto sobre o uso permitido do texto livre e um criterio
  verificavel para RN-001. O comportamento existente nao exige nome, mas nao
  detecta nomes informados voluntariamente.
- Depois da decisao, implementar somente o comportamento aprovado, atualizar
  orientacoes e criar testes de casos validos, invalidos e limites aplicaveis.
- **Concluida quando:** politica, comportamento e testes estiverem alinhados.
  Nao inventar detector de nomes nem prometer eliminacao de dados pessoais.

### 4. Wi-Fi e dados de campo

- Decidir se integracao real com roteador entra na versao e qual fonte
  autorizada sera usada. Registrar requisitos de acesso e comportamento em
  indisponibilidade sem armazenar credenciais em codigo ou documentacao.
- Se incluida, implementar e validar com fonte real autorizada, incluindo
  amostras, ausencia de dados e falhas; conferir relatorios e explicitar que
  contagens agregadas e leitura de radio nao filtram zonas.
- **Concluida quando:** a integracao incluida tiver evidencia real e testes
  apropriados; se excluida, a decisao e a limitacao deverao estar registradas,
  sem apresentar a fonte simulada como coleta real.

### 5. Usabilidade e acessibilidade

- Executar UX-01 a UX-06 do [roteiro](05-avaliacao-cenarios-usabilidade.md)
  com dados ficticios e pessoas leigas, registrando conclusao, ajuda, erros,
  compreensao, toques, rolagens e tempo observados.
- Avaliar controles adicionais, leitor de tela, tamanho de fonte e aparelhos
  representativos. Priorizar melhorias identificadas, corrigir as aprovadas e
  repetir os cenarios afetados. A IA pode apoiar a analise com material
  autorizado, mas nao substitui observacao humana.
- Definir metas de sucesso, tempo e passos com produto, apoiadas em linha de
  base; nao inventar metas ou declarar usabilidade aprovada sem evidencias.
- **Concluida quando:** as evidencias forem registradas, os problemas
  prioritarios acordados forem corrigidos e retestados, e os demais tiverem
  tratamento ou aceite explicito.

### 6. Interfaces de configuracao

- Decidir com produto quais configuracoes e jornadas precisam entrar na
  versao. Detalhar os requisitos e implementar apenas o escopo aprovado.
- Testar navegacao de ida e retorno ao inicio, estados vazios e invalidos,
  acessibilidade e persistencia conforme as regras pertinentes.
- **Concluida quando:** as jornadas incluidas estiverem funcionais e
  comprovadas; exclusoes e limitacoes estiverem registradas.

### 7. Validacao final e decisao de release

- Reexecutar testes de regressao pertinentes, testes Android em dispositivo
  dedicado, build e lint; atualizar inventario, status e evidencias.
- Revisar resultados com produto, inclusive pendencias, riscos e exclusoes.
  A publicacao de pacote ou criacao de release exige pedido especifico.
- **Concluida quando:** as verificacoes aplicaveis passarem, as decisoes de
  escopo estiverem registradas e riscos remanescentes forem aceitos
  explicitamente. Uma release nao decorre automaticamente deste plano.

## Dependencias e retomada

1. Iniciar pela etapa 1; usar seu resultado para priorizar a etapa 2.
2. Etapas 3, 4 e 5 podem avancar em paralelo, respeitando as decisoes e
   recursos necessarios. A etapa 6 depende de definicao de escopo.
3. Executar a etapa 7 depois das etapas incluidas no escopo e dos respectivos
   retestes. Nao ha prazo, responsaveis ou metas quantitativas aprovados ainda.
4. Ao retomar, conferir branch e alteracoes locais, reler o status e o
   inventario, e atualizar ambos com evidencias reais a cada etapa.

Preservar as restricoes e o uso de dispositivo isolado descritos no
[status](04-status-e-continuidade.md). Nao enviar codigo, credenciais ou
informacoes sensiveis a servicos externos.
