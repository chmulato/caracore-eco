# Avaliacao de cenarios de usabilidade assistida por IA

**Escopo historico:** o usuario decidiu retirar o cadastro e a operacao manual
por etiquetas e priorizar a residencia media de aparelhos na cobertura. Os
cenarios abaixo descrevem a interface anterior e precisam ser revisados antes
de serem usados como criterio de aceitacao da nova jornada. Veja a direcao atual
no [inventario](03-inventario-regras-negocio.md).

Este roteiro avalia se as tarefas principais do Eco parecem compreensiveis e
economicas em passos para uma pessoa sem treinamento. Ele complementa o
[inventario de regras](03-inventario-regras-negocio.md) e os testes: nao cria
novas regras de negocio e nao substitui observacao com pessoas reais.

## Condicoes e limites

- Execute as tarefas em um aparelho ou emulador dedicado, com dados ficticios.
  A classe de testes de interface apaga visitas e tags: veja o aviso em
  [BUILD.md](../BUILD.md#testes-instrumentados-de-interface-e-acessibilidade).
- Nao envie codigo, imagens, registros, dados de pessoas ou outras informacoes
  sensiveis a servicos externos. Use apenas um ambiente de IA autorizado e
  materiais cuja utilizacao seja permitida.
- Registre versao ou commit **e alteracoes locais**, aparelho, Android,
  tamanho de tela e fonte, data e estado inicial. Use uma execucao separada por
  cenario; restaure as precondicoes antes de repetir.
- A IA examina somente as evidencias fornecidas; nao deve presumir cliques,
  conteudo fora da tela, resultados de testes ou compreensao de usuarios.
  Falta de evidencia significa **nao avaliado**, nunca aprovado.
- As tarefas abaixo sao cenarios de experiencia, nao duplicatas dos cenarios
  canonicos `C-RN`: cada um agrupa as regras que encontra em uma jornada.
  A prova de cada regra continua sendo rastreada separadamente no inventario.

## Cenarios distintos

Use os objetivos como enunciados neutros para a pessoa; nao entregue os passos
da solucao. As expectativas sao verificadas pelo avaliador, nao sao instrucoes
que o participante deva receber.

| ID | Objetivo e precondicao | Expectativa a verificar | Regras relacionadas |
|---|---|---|---|
| UX-01 | Registrar uma nova etiqueta `TAG-UX1` para uma mesa; catalogo sem essa etiqueta. O apelido e opcional. | Cadastro sem exigir nome de pessoa; a etiqueta fica disponivel para a operacao. | RN-001, RN-012 |
| UX-02 | Registrar a entrada da etiqueta ja cadastrada e depois sua saida; zona valida disponivel e nenhuma visita aberta para ela. | A entrada aparece entre os presentes; a saida fecha a visita e atualiza os indicadores e o historico. | RN-035, RN-036 |
| UX-03 | Entender quantas visitas estao presentes e o tempo medio; iniciar com dados conhecidos, depois consultar o estado sem visitas fechadas. | Os valores refletem a base preparada; ausencia de media nao e apresentada como media real igual a zero. | RN-061, RN-078 |
| UX-04 | Consultar os tres periodos e explicar a distribuicao; preparar contagens conhecidas e, em outra execucao, Wi-Fi sem amostras do roteador. | A janela e a fonte ficam identificaveis; media e quartis representam contagens de faixas completas com amostras, e ausencia de dados nao vira media individual inventada. | RN-074, RN-076, RN-080 |
| UX-05 | Tentar registrar entrada sem escolher zona ou usando uma etiqueta sem cadastro ativo; catalogo e seletor preparados para cada tentativa. | Cada recusa orienta uma proxima acao e nao abre visita. Esta e uma guarda da operacao local; nao confundir com o comportamento de entrada manual no motor. | RN-005, RN-050; guarda da operacao local |
| UX-06 | Pausar a operacao e depois retoma-la com uma visita aberta. | O estado de pausa fica identificavel, a visita nao e fechada pela pausa, e os controles de operacao voltam a funcionar ao acordar. | RN-051, RN-052 |

Para UX-05, execute as duas tentativas a partir de estados independentes. Para
UX-03 e UX-04, confira os numeros e a fonte com a base preparada e com os
testes de negocio; texto plausivel nao e prova de calculo correto.

## Como registrar uma execucao

1. Prepare dados ficticios e anote o estado inicial e o resultado esperado.
   Capture a tela inicial e, quando possivel, uma sequencia das telas ou a
   gravacao da tarefa, incluindo rolagens e mensagens. Registre tambem o
   estado final; nao invente valores que nao tenham sido observados.
2. Para execucao humana, leia somente o objetivo. Nao oriente durante a
   tentativa; registre separadamente toda ajuda prestada. Peca que a pessoa
   explique o significado dos indicadores e o que faria diante de uma recusa.
3. Conte **toques** (cada toque, inclusive nos itens de menu), **rolagens**
   (cada gesto de deslizar), **entradas de texto** (cada campo preenchido),
   erros e pedidos de ajuda. Marque o tempo do inicio do objetivo ate o
   resultado confirmado, sem incluir preparacao. Informe a definicao e o ponto
   inicial em comparacoes; nao some automaticamente gestos a toques.
4. Classifique conclusao como `sem ajuda`, `com ajuda`, `nao concluiu` ou
   `nao observado`. Anote a explicacao da pessoa sem transforma-la em prova
   matematica da regra. Em avaliacao apenas por IA, use `nao observado` para
   conclusao e compreensao humanas.
5. Compare a quantidade de passos entre versoes **somente** com mesmo cenario,
   estado inicial, dispositivo e metodo de contagem. Registre os valores
   observados; metas de toques, tempo e taxa de sucesso dependem de aprovacao
   do produto e de uma linha de base, nao de um numero inventado pela IA.
6. Revise cada achado contra o inventario e os testes. Se possivel, transforme
   a melhoria aprovada em teste de regressao; nao marque uma regra como coberta
   apenas por uma analise de IA.

### Modelo de registro por cenario

```text
ID / data / versao e alteracoes locais:
Dispositivo / Android / tela / fonte:
Precondicao e dados ficticios:
Evidencias e origem: [telas, sequencia, teste, observacao humana]
Resultado esperado / resultado observado:
Toques / rolagens / campos preenchidos / erros / pedidos de ajuda:
Tempo / ponto de inicio e fim:
Conclusao humana: sem ajuda | com ajuda | nao concluiu | nao observado
Compreensao humana e evidencia: [relato ou nao observado]
Achados: observacao | hipotese | nao avaliado
Regra relacionada / metodo de teste ou evidencia:
Limite, acao proposta e responsavel:
```

## Prompt para avaliacao assistida

Forneca ao modelo somente os registros e evidencias permitidos do cenario
selecionado. Use o mesmo prompt, modelo e configuracao nas comparacoes e
registre-os; respostas diferentes nao sao, por si, evidencia de regressao.

```text
Atue como avaliador de usabilidade do Eco para uma pessoa sem treinamento.
Analise apenas o cenario, as regras e as evidencias recebidas.

1. Identifique o objetivo, as precondicoes e o resultado observado.
2. Distinga observacoes com referencia exata a evidencia de hipoteses.
   Indique o que nao e possivel avaliar. Nao imagine telas, passos ou usuarios.
3. Avalie clareza dos rotulos e mensagens, facilidade de encontrar a informacao,
   esforco observado e consistencia do resultado com as regras fornecidas.
4. Informe toques, rolagens, campos e tempo somente se estiverem registrados;
   nao estime medidas a partir de capturas estaticas.
5. Liste melhorias concretas por prioridade, indicando risco para a regra,
   evidencia necessaria e teste de regressao sugerido. Nao altere regras.
6. Separe verificacao automatizada, analise por IA e observacao humana.
   Nao declare usabilidade validada, nem cobertura total de regras.

Responda para cada ID: objetivo; evidencia; observado; hipotese; nao avaliado;
medidas registradas; risco; melhoria proposta; validacao humana e teste pendentes.
Se faltarem dados, solicite-os em vez de preencher lacunas.
```

## Evidencia disponivel e proximos passos

A classe [TelaOperacaoLocalInstrumentadoTest](../android/src/androidTest/java/br/com/caracore/eco/aparelho/TelaOperacaoLocalInstrumentadoTest.java)
passou com 14 testes em emulador API 33, medido em 03/12/2026 com o aplicativo
zerado antes da classe (`am force-stop` e `pm clear`). Jornadas usam Espresso e
Accessibility Test Framework nos controles acionados. Os testes existentes
verificam partes de UX-01, UX-02, UX-04, UX-05 e UX-06; isso nao mede numero
de passos nem demonstra compreensao humana. A classe tambem testa estados
vazios, mas UX-03 precisa de dados conhecidos e validacao da interpretacao.

A [tela](../android/src/main/java/br/com/caracore/eco/aparelho/TelaOperacaoLocal.java)
agora separa inicio e estatisticas com navegacao fixa; a evolucao detalhada e
opcional. Ainda nao foi medido se essa organizacao reduz passos ou melhora a
compreensao. Priorize coletar evidencias dos seis cenarios, avaliar as hipoteses
com IA e realizar observacao moderada com pessoas leigas antes de definir metas
ou declarar a experiencia aprovada.
