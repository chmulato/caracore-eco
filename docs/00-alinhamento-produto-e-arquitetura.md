# CaraCore Eco — alinhamento de produto e arquitetura

**Documento consolidador da fase de planejamento.** Tudo que estava espalhado em decisoes de
conversa entra aqui, datado, com o que ja foi medido separado do que ainda e intencao.

| Campo | Valor |
|---|---|
| Produto | CaraCore Eco (APK Android) |
| Pacote | `br.com.caracore.eco` |
| Repositorio | `D:\onedrive\dev\caracore-eco` (pasta propria; `.git` criado em 28/11/2026 com `origin` no repo publico — prova na V-47) |
| Data desta versao | 28/11/2026 |
| Base teorica (somente leitura) | `D:\onedrive\dev\caracore-site\publications\livros\tcc.html` / `publications/livros/tcc.html` / https://caracore.com.br/publications/livros/tcc.html |
| Regra de ouro | **Nao alterar `caracore-site` nem nenhum outro repositorio da Cara Core Informatica sem autorizacao explicita.** Este documento le a base teorica; nao escreve nela. |
| Restricoes vigentes | sem `git push`, sem tags, sem releases; sem dependencia obrigatoria de nuvem externa. **Vale para rodada sem pedido do dono:** em 30/11/2026 houve push, etiqueta `v1.0.1` e release publica por autorizacao explicita (secao 13.28) |

---

## 1. O que o produto resolve, em linguagem de loja

Existe uma conta que todo dono de loja, casa de show e organizador de evento faz de cabeca e
nunca acerta: **quanto tempo cada unidade, cada pessoa, cada grupo fica em cada parte do local, e
quantos estao la agora**. Com essa conta errada, o prejuizo aparece como unidade ocupada depois do
horario, fila no buffet, area estourada em capacidade e, no caso de evento, risco de seguranca.

O CaraCore Eco faz a conta com instrumento em vez de achismo:

- **entrada** e **saida** de cada objeto (mesa, comanda, cartao, pulseira credenciada) em cada
  zona (a area de cobertura do recinto e os pontos dentro dela: bar, caixa, pista, camarote);
- **tempo de residencia** individual, por unidade e por zona, com o **inventario instantaneo**
  ("quem esta aqui agora");
- **alertas visuais** quando uma unidade ou uma area passa da faixa configurada para aquele
  periodo;
- **exportacao e consulta local** (CSV e o proprio arquivo SQLite), para o gestor conferir o
  numero dele quando quiser.

Nada disso depende de internet, de servidor alugado ou de cadastro de pessoa.

## 2. Modelo operacional: dois clientes, um motor

O motor foi escrito para o turno de restaurante (almoco/jantar) e **generaliza para o evento com
participantes credenciados** sem mudar uma linha de dominio. O que muda e o cadastro:

| Conceito do restaurante | Equivalente no evento/show | Onde mora no codigo |
|---|---|---|
| Zona (SALAO, BUFFET, CAIXA) | Setor delimitado (pista, camarote, area de alimentacao) | `ZonaConfig` (AREA / PONTO) |
| Turno (ALMOCO 11h-14h30, JANTAR 18h30-22h30) | Janela do evento (portaria, show 1, show 2, saida) | `PeriodoOperacao` (minuto_inicio/fim, limite, capacidade) |
| Unidade (mesa, comanda, cartao, objeto) | Pulseira, cartao ou credencial da bilheteria | `CatalogoTags.Registro` + `UnidadeSessao` |
| Capacidade de lugares | Densidade maxima aceita pelo Corpo de Bombeiros / alvara do setor | `PeriodoOperacao.capacidadeDeLugares()` |

Premissas do modelo de evento, registradas porque definem o que o app **nao** faz:

1. **Local fisico delimitado.** A area controlada tem contorno conhecido; fora dele, o app nao
   acompanha ninguem.
2. **Participante credenciado, por opt-in.** A identidade que o app ve e a **credencial**
   (ingresso convertido em pulseira/tag BLE, ou sessao do app do evento instalada pelo
   proprio participante). Quem nao credencia nao e medido.
3. **Sem rastreamento passivo de terceiros.** Ler anuncios BLE de celulares alheios (MAC
   randomizado) e explicitamente **fora de escopo** — e a arquitetura ajuda: a varredura tem
   `ScanFilter` pelo UUID de servico propio, entao o app nao coleta o que nao publica nosso
   servico.
4. **LAN/Wi-Fi e opcional e local.** Se existir rede, ela e a rede do local (telemetria dos
   nossos proprios pontos de acesso ou o app de equipe). Nuvem externa obrigatoria: nenhuma.
   Volatil por decisao: `wifi_vizinhos_ligado = 0` (provado no portao do esquema).

## 3. Fundamentacao: tempo de residencia, nao contador de pessoas

Do TCC (`publications/livros/tcc.html`), o produto herda quatro ideias e um numero:

| Ideia do TCC | O que virou no app | Prova ja executada |
|---|---|---|
| `T_res = Σ termos de etapa` (equacao 4.5) | Cada zona de tipo PONTO fatia a residencia em segmentos; a area de cobertura tambem e termo | `somaDosSegmentosEExatamenteOTempoDeResidencia` (JUnit) + `equacao 4.5 fechada no SQL` (portao do esquema) |
| Entrada/saida como **transicao** com instante de fato e instante de decisao | Tabela `transicao` append-only, com votos e RSSI | Replay de bancada, casos A, B, K |
| **Inventario instantaneo** | `Inventario` + `v_ocupacao_atual` + amostragem periodica | casos C, H; `inventario_amostra` |
| Permanencia por setor e por janela de tempo | `ResumoTurno` + `v_resumo_turno` (dia_local + turno) | portao do esquema (medias e exclusoes) |
| Lei de Little (`N = λ·W`) como **auto-cheque** do detector | `SerieOcupacao` + fator Little no replay (caso H, 1,0000) | declarado como extrapolacao nossa, nao citacao do TCC |

O ponto que sustenta o produto inteiro: **o instante de saida nao e o instante em que o sinal
sumiu.** E o instante em que a histerese teve coragem de afirmar, e a diferenca entre os dois
fica gravada (`instante_fato` vs `instante_decisao`, `atrasoConfirmacaoMs`). Sem essa
separacao, todo relatorio de ocupacao seria uma fotografia borrada.

## 4. Arquitetura em camadas e o que existe hoje

```
android/src/main/java/br/com/caracore/eco/
  dominio/     ← 37 arquivos. NENHUM import de Android. Roda no celular, no teste unitario
                 e no replay de bancada com o mesmo byte-code. Os tres ultimos, da Onda H de
                 28/11/2026, sao a doutrina da secao 6.1 em conta: `AlavancaDeAvaliacao` (o par
                 explicito Wi-Fi / Bluetooth e a escada de autoridade), `RaioDeAcao` (o metro
                 declarado pelo operador, sempre junto da faixa calibrada da zona, e a recusa de
                 converter dBm em metro) e `LinhaDeCobertura` (a frase do painel por item e por
                 zona, com os sete vereditos e o estado incerto).
  dados/       ← 4 arquivos: EsquemaBanco (DDL puro), Executor, ProjetorBanco, RecomposerBanco.
                 Tambem sem Android. Falta so o EcoBanco (esta em aparelho/, onda 3).
  atualizacao/ ← 14 arquivos: LeitorJson, ManifestoEco, RecusaCanal, ChaveDoCanal,
                 VerificadorDeCanal, PacoteValidado, ConferenciaDePacote, PlanejadorDeCanal,
                 OrdemDeInstalacao, FichaDaLoja, os tres de 28/11/2026 que deram
                 transporte ao canal (ClienteDeCanal, CacheDoCanal, ResultadoDaConferencia) e
                 o `AvisoDeNovidade` da mesma data, que e a decisao da tela: faixa, botao,
                 painel, resumo de integridade e a frase do pacote baixado.
                 Nenhum deles importa Android, e por isso o canal
                 inteiro e provado na bancada, sem emulador (docs/01). E so um abre soquete:
                 `ClienteDeCanal`, medido como o unico arquivo do `src/main` com `openConnection`
                 (1 linha); o `PlanejadorDeCanal` continua sem saber se ha rede.
  aparelho/    ← 5 arquivos: EcoBanco (SQLite do Android), IntentDeInstalacao (a traducao do
                 `content://` para `Intent`), FaixaDeAviso (a traducao do `AvisoDeNovidade`
                 para `TextView`/`View`/`Intent`), CartaoDeConvite (a traducao do
                 `ConviteDaCasa`, 28/11) e CartaoDeCobertura (a traducao da `LinhaDeCobertura`
                 e das duas alavancas para quatro `TextView` e dois `View`, Onda H de
                 28/11). Unicos arquivos do repo que precisam do SDK, e os cinco so
                 **compilam** aqui: nada de widget executa na bancada.
                 **Re-contado em 30/11/2026 (onda do crash, secao 13.27):** sao **9** os
                 arquivos de `aparelho/` -- entram `EcoAplicacao`, `OperacaoLocal`,
                 `TelaOperacaoLocal` e `ServicoTurnoLocal`, a casca e o fio da onda do
                 Gradle. E a frase "so compilam" caiu para um deles: o `EcoBanco` agora
                 abre num AVD API 33, com a unica cartilha instrumentada da casa em
                 `src/androidTest` (nove casos, 0 falhas, 1 pulo). Os outros oito seguem
                 sem execucao provada em widget -- faixa, cartoes, tela e servico continuam
                 dependendo do roteiro em aparelho fisico.
  sensor/      ← esqueleto vazio (onda 4)
  ui/          ← esqueleto vazio (onda 5, incluida aqui a superficie do Eco)
  comum/       ← 3 arquivos desde 28/11 (onda do convite): MarcaCaraCore (as palavras da
                 marca num unico lugar), RecusaConvite e ConviteDaCasa (o que o cartao pode
                 escrever sobre o Eco e sobre a linha CSO). Java puro, so `java.util`; nao
                 importa `atualizacao`, `dados` nem `dominio` — a independencia e regra de
                 codigo, nao de boa vontade
android/src/test/java/.../dominio/  ← MotorResidenciaBancadaTest (13),
                ResilienciaVarreduraTest (22, cartilha das duas guardas novas:
                ScanThrottleGuard, orcamento de varredura da plataforma, e
                FiltroDeVarredura, o que o celular registra no filtro), SintoniaRssiTest (8),
                LinhaDeOperacaoTest (19, a frase da linha de operacao: proxima janela do
                turno, degradacao "dados indisponiveis" e a recusa da agenda de transacoes)
                e, desde a Onda H de 28/11, AlavancaDeAvaliacaoTest (17, o par explicito e a
                escada de autoridade), RaioDeAcaoTest (18, o metro declarado contra a faixa
                calibrada, e a recusa de converter dBm em metro) e LinhaDeCoberturaTest (38,
                os sete vereditos por item e por zona, a recusa de objeto nao cadastrado e a
                varredura de 45 combinacoes alavanca x estado x fonte)
android/src/test/java/.../atualizacao/  ← ClienteDeCanalTest (23): o cliente do
                canal contra um HttpServer real que sobe em 127.0.0.1 dentro
                do teste; AvisoDeNovidadeTest (32): a decisao da faixa, sem
                soquete nenhum.
android/src/test/java/.../comum/  ← ConviteDaCasaTest (44): o cartao do convite,
                sem soquete e sem `View`.
                Total medido da corrida: 18+22+8+19+17+18+38+23+32+44 = 239
ferramentas/  ← ReplayBancada, DerramarEsquema, ExecutorSqlite3, ProvaCamadaDados,
                ProvaCanalAtualizacao, prova-esquema.sql, os cinco .bat e gera-checksums.ps1
docs/         ← este documento, 01-canal-de-atualizacao-gateway.md, 02-tecnico.md (a leitura
                aberta de codigo, com o que existe e o que so esta especificado), index.html
                (site), CNAME, .nojekyll
dist/         ← README.md com o contrato do pacote (o binario nao mora aqui)
raiz          ← README.md (loja), BUILD.md (tecnica), LICENSE (GPL-2.0-only), .gitignore
```

Regra de dependendencia que da longevidade ao projeto: `dominio`, `dados`, `atualizacao` e
`OrdemDeInstalacao` **nao conhecem Android**. Por isso as esteiras de prova rodam em
`javac`/`java` e SQLite de escritorio, em segundos, sem SDK, sem emulador, sem Gradle — e
continuarao rodando quando o Gradle quebrar. O que so existe no celular (`aparelho/`) e conferido
por **compilacao contra o `android.jar`**, e a linha de saida quando a maquina nao tem SDK e
`[pulou]`, nunca aprovacao antecipada.

Medido nesta maquina em 28/11/2026 (reexecutado na noite desta data, na arvore da Onda H —
secao 13.15; os placares das ondas das 14:25, das 14:53, do convite e da linha de operacao ficam
como registro nas secoes 13.10, 13.11, 13.12 e 13.14):

| Instrumento | Resultado |
|---|---|
| `ferramentas\compilar-e-rodar-bancada.bat` | `verificacoes: 66 \| falhas: 0` → `PORTAO VERDE`, exit 0 (compilado com `--release 8`) — **identico a onda G, a onda F e a onda I** (reexecutado na onda da vitrine, log `ferramentas\out\gate-i\bancada.log`): as tres classes novas nao tocam o motor de histerese nem a conta de residencia, e o replay nao chama nenhuma delas |
| `ferramentas\rodar-testes-unitarios.bat` | `OK (239 tests)` em **8,948 s** → `PORTAO VERDE`, exit 0 (medido 29/11 a tarde, secao 13.22: os cinco casos novos de emenda composta levaram `MotorResidenciaBancadaTest` de 13 para 18 e a corrida de 234 para **239**; outra passagem no mesmo dia marcou 7,968 s e a passada da arvore congelada marcou 7,704 s (`ferramentas\out\gate-k\t11-unitarios.log`) — o relogio varia, a contagem nao. A onda da vitrine tinha reexecutado a corrida em 234, arvore congelada antes do disparo em **49** arquivos sujos pelo proprio `sha256sum` dos caminhos do `git status --porcelain -uall` — 45 de codigo e instrumento mais `docs/index.html`, `docs/00`, `docs/02` e `BUILD.md` — e conferido **49/49 `OK`** depois das cinco corridas; log `ferramentas\out\gate-i\unitarios.log`. Na onda H a mesma corrida deu 7,785 s com 45 arquivos pinados, e na onda F 7,36 s) — JUnit 4.13.2 do cache local, sem Gradle; `MotorResidenciaBancadaTest` (18) + `ResilienciaVarreduraTest` (22) + `SintoniaRssiTest` (8) + `LinhaDeOperacaoTest` (19) + `AlavancaDeAvaliacaoTest` (17) + `RaioDeAcaoTest` (18) + `LinhaDeCoberturaTest` (38) + `ClienteDeCanalTest` (23) + `AvisoDeNovidadeTest` (32) + `ConviteDaCasaTest` (44) = 239 (cada numero conferido por `grep -c @Test` no arquivo). A descoberta e no disco, nao em lista: os tres arquivos `*Test.java` novos entraram sem mexer em nenhum `.bat`. Reexecutado em 28/11/2026 seis vezes na mesma data: 43 (guardas de campo), 66 (cliente de canal), 98 (faixa), 142 (convite), 161 (linha de operacao) e **234** (alavancas, raio e linha de cobertura — somaram exatamente os 73 casos das tres cartilhas novas); a onda da vitrine **nao** escreveu cartilha e por isso voltou 234, o que e a prova de que mexer so em superficie nao move o placar do dominio. O preco de medir o transporte de verdade e um caso so: o do prazo de leitura, que espera os 6 s acontecerem; as tres cartilhas desta onda nao abrem soquete nem dormem, e a corrida inteira continuou abaixo de 8 s |
| `ferramentas\validar-esquema.bat` | `PORTAO VERDE - 26 provas no banco, zero falhas`, exit 0 — e as duas linhas que interessam para a onda continuam `11 tabelas criadas` e `5 visoes de leitura criadas`, com o cabecalho do log byte a byte igual ao da onda anterior (`esquema v1 criado: 12 tabelas, 5 visoes, 14 indices`). **Nenhuma tabela e nenhuma view mudou**, e o raio declarado nao virou coluna: ver secao 13.15 e o item de esquema em `docs/02` secao 9.2 |
| `ferramentas\validar-camada-dados.bat` | **`verificacoes: 58 \| falhas: 7` → `PORTAO VERMELHO`**, exit 1 — onda 3 aberta, com **seis causas distintas** medidas hoje (duas remessas barradas por `FOREIGN KEY`, um `Parse error: no such column: S1` por `id` interpolado sem aspa, estado recomposto diferente do gravado, alerta reconhecido ainda listado como aberto, media de `INVALIDA` nula e um `NullPointerException` no teste de fuso). A onda do convite tocou so a **lista de fontes** deste portao (entrou `comum\`, porque ele compila `ferramentas\*.java` inteiro e o instrumento do canal agora le as palavras do cartao): a contagem voltou identica, 58/7, e quem prova o cartao e o portao do canal, nao este. A Onda H **nao** mexeu neste portao e ele voltou 58/7, e a Onda I (a da vitrine, que nao escreveu uma linha de `android/src`) tambem nao o mexeu — `verificacoes: 58 | falhas: 7` com exit 1, log `ferramentas\out\gate-i\camada.log`. **Fechado em 29/11/2026:** as seis causas acima corrigidas, mais o buraco de emenda cobrado pela regra D6 (secao 13.21), e o portao devolveu `verificacoes: 81 | falhas: 0` → `PORTAO VERDE` com exit 0 (log `ferramentas\out\gate-k\t3-camada.log`). O resto desta celula e registro das rodadas de 28/11, nao estado de hoje. **Recontado 29/11 a tarde** (secao 13.22): a secao 13 da prova somou **15** verificacoes de cenarios compostos e o portao devolveu `verificacoes: 96 | falhas: 0` → `PORTAO VERDE` com exit 0 (log `ferramentas\out\gate-k\t10-camada-depois.log`); no caminho apareceram tres defeitos do caminho do arquivo -- o replay pareava a emenda so dentro da mesma zona, a `RECUPERACAO` era gravada sem amarrar a visita e o oraculo SQL nao exigia que a saida fosse o antecedente imediato -- todos corrigidos e com o vermelho medido antes (`t10-camada-antes.log`). Reconfirmado `96 | 0` na arvore pinada em 11 caminhos, `11/11 OK` depois das cinco corridas (`t11-camada.log`). A regua continua: nada e empacotado com isto aberto — e ele nao esta aberto |
| `ferramentas\validar-canal-atualizacao.bat` | `verificacoes: 132 \| falhas: 0` → `PORTAO VERDE`, exit 0, com `[ok] todo arquivo de aparelho\ compila contra o SDK` — sessao 10 (loja e gateway) somou 26 ao total que era 94 e a sessao 11 (cartao e vitrine) somou os 12 que vao de 120 a **132**. O `[2/3]` hoje compila os **cinco** arquivos de `aparelho\` contra `android-36\android.jar`, e ai esta a unica prova que este repo tem de `CartaoDeCobertura`: ele **compila**, nao executa — o pixel continua onda 5. A contagem do portao nao mudou com a onda: nenhuma verificacao nova foi escrita aqui, e o cartao de cobertura e do painel, nao do canal. **Reexecutado na onda da vitrine (secao 13.16), mesma contagem 132/0 com a pagina nova** — as sessoes `j` e `k` passaram a imprimir `docs/index.html tem 35.502 caracteres` (liam 28.984 na onda H), e nenhuma das assercoes literais da pagina precisou mudar de texto: o pino e de conteudo obrigatorio, nao de tamanho |
| `ferramentas\gera-checksums.ps1` | `[ok] 1 arquivo(s)` contra arquivos reais + manifesto relido por `sha256sum -c` (`OK`) e por `certutil` (mesmos 64 caracteres); contra `dist/` de hoje: `[NADA]` com exit 1 (secao 13) |

Um defeito real de dominio foi achado por essa bancada e corrigido: a tela de sintonia
**fabricava** a margem minima de 6 dB (`Math.min(p90Fora, rssiEntrada - 6)`), o que deixava
`utilizavel` verdadeiro sempre — ou seja, uma instalacao ruim poderia ser salva com um numero
bonito. Hoje a sugestao devolve as nuvens como foram medidas e recusa (`SintoniaRssi.java:70-93`,
com guarda de regressao em `SintoniaRssiTest.recusaQuandosAsPosicoesTemOMesmoSinal` e no caso S
do replay).

## 5. Regras de entrada, saida e histerese (parametrizacao real)

Julgador por (tag, zona): Schmitt trigger de RSSI com votos em janela de tempo.

| Parametro | Default da casa | O que protege |
|---|---|---|
| `rssi_entrada` / `rssi_saida` | -68 / -84 dBm (area de cobertura) | banda de 16 dB; **CHECK no banco exige margem ≥ 6 dB** e `rssi_saida < rssi_entrada` |
| `rssi_piso` | -95 dBm | amostra abaixo disso vira RUIDO, nao voto FORA |
| `votos_entrada` + `janela_entrada_ms` | 3 em 6 s | entrada rapida sem confirmar passante |
| `votos_saida` + `janela_saida_ms` | 2 em 16 s | **oscilacao momentanea nao marca saida falsa** (caso A do replay) |
| `janela_perda_ms` | 45 s (sempre > saida) | silencio vira PERDA, nunca saida inventada (caso C) |
| `janela_voto_ms` | 20 s | teto da janela de votos |
| `fechamento_inferido` / `janela_inferido_ms` | **0 (desligado)** / 600 s | se ligado, a saida vira `INFERIDA`, rotulada, **fora da media** (caso D) |
| `teto_sessao_ms` | 3 h | acima disso, revisao humana, nao fechamento automatico |
| `tolerancia_emenda_ms` | 45 s | reentrada emenda a mesma visita, nao abre segunda (caso E) |
| `atraso_maximo_aceito_de_amostra_ms` | (PoliticaSessao) | varredura em lote antiga nao corrompe a janela |
| catalogo de tags | sem cadastro → **leitura avulsa**, nao vira visita | tag solta no recinto nao inventa cliente (caso L) |

Dois relogios, sempre gravados: `instante_captura` (governa as janelas fisicas de voto) e
`instante_recebimento` (governa perda de observacao, porque o Android entrega em lote).

## 6. Estrategia de deteccao BLE / Wi-Fi

- **Tag BLE por objeto** (mesa, comanda, pulseira credenciada, cartao), servico UUID propio,
  sem MAC de pessoa no caminho. A ancora de AREA e o que da o "estar no recinto"; os PONTOS fatiam.
- **`DeduplicadorLeituras`** na porta de entrada: ordena por instante de captura e derruba eco
  por `(tag, zona, leitor)`; **leitores diferentes sao provas independentes e nao sao
  deduplicados** (caso G: 10 ecos caidos, dois leitores com 0 duplicatas).
- **Varredura em foreground service** com tipos de servico corretos e permissas por API
  (`BLUETOOTH_SCAN` com `neverForLocation` onde vale, localizacao quando o fabricante exige);
  nada de servico invisivel.
- **Orcamento de varredura e ciclo de vida (o que a plataforma cobra)**. Quem decide a chegada
  da amostra no aparelho e o Android, nao a casa: em primeiro plano o teto publicado de Wi-Fi
  e 4 varreduras por janela de 2 minutos (API 28+), e em segundo plano 1 por 30 minutos somada
  entre **todos** os apps (servico em primeiro plano nao compra orcamento de primeiro plano).
  Em BLE a pagina lida nao publica numero, entao a casa se segura no proprio piso de 1 s por
  amostra e nas duas regras da plataforma (nunca varrer em laco; sempre dar tempo limitado).
  `ScanThrottleGuard` conta o pedido contra esse orcamento e `conflitoDeJanela` recusa por nome
  o limite cadastrado que o celular nunca cumpriria; `FiltroDeVarredura` so escuta o servico
  proprio da casa e nao expressa endereco de aparelho. Os fatos transcritos com URL e data de
  leitura, o checklist de tipo de servico (`android:foregroundServiceType`,
  `FOREGROUND_SERVICE_CONNECTED_DEVICE`) e da notificacao permanente (`POST_NOTIFICATIONS` de
  runtime na API 33+, desligada por padrao em install novo) estao em `docs/02-tecnico.md`,
  secao 4.7.
- **Wi-Fi**: modo `nosso` (telemetria dos nossos proprios pontos de acesso / app de equipe) e
  vizinhos **desligado por padrao**; vira apenas contagem agregada se um dia for ligado, nunca
  identidade.
- **Fallback manual sempre disponivel**: o operador marca entrada/saida. O registro fica com
  `confianca = MANUAL` e entra na conta sem fingir que foi radio.

### 6.1 As duas alavancas explicitas e o raio de acao inicial (Onda H, 28/11/2026)

O paragrafo acima e doutrina; esta secao e o lugar do codigo onde a doutrina virou conta.
O dono pediu, em 28/11/2026, que a avaliacao por **Wi-Fi existente** (cobertura ampla, util em
shopping e evento) e a avaliacao por **Bluetooth** (alcance curto calibrado por zona, ex.: mesa
compartilhada a ~8 m em meio a multidao) aparecam como **controles explicitos**, com o **raio de
acao inicial** visivel por item e por zona no painel local, e que leitura ambigua ou fora do raio
dega **estado incerto**, nunca falso positivo. Tres classes em `dominio/`, nenhuma delas no `dados/`:

| Classe | O que e | O que ela **nao** faz |
|---|---|---|
| `AlavancaDeAvaliacao` | o par de alavancas (`WIFI_DO_LOCAL`, `BLUETOOTH_DA_ZONA`, mais a escada de autoridade `NADA < CORROBORAR < ALIMENTAR_HISTERESE < DECIDIR`) e a origem de cada estado. O padrao da casa sai do `EsquemaBanco`: Wi-Fi desligado (`wifi_vizinhos_ligado = "0"`), Bluetooth ligado como fonte primaria | nao le banco, nao guarda estado (imutavel; `comAlavanca` devolve copia), nao da ao Wi-Fi teto maior que `CORROBORAR` |
| `RaioDeAcao` | o metro que o **operador declarou** para a zona, sempre acompanhado da faixa calibrada da propria zona (`rssiEntrada` / `rssi_saida` / `rssi_piso`), e as quatro respostas possiveis de uma amostra contra ele: `DENTRO_DO_RAIO`, `ALEM_DO_RAIO`, `RADIO_SEM_RESPOSTA`, `RAIO_NAO_DECLARADO` (mais `AMBIGUA`, a banda morta) | **nao converte dBm em metro**: `conversaoRecusada` devolve a recusa com o motivo, porque nao ha constante de propagacao medida neste aparelho; nao existe coluna de distancia no esquema, entao o numero so entra como declaracao do operador nesta sessao |
| `LinhaDeCobertura` | a frase do painel por item e por zona, com veredito (`CONFIRMADA`, `CORROBORADA`, `AGUARDANDO`, `FORA_DO_RAIO`, `AMBIGUA`, `NADA_COLHENDO`, `ITEM_NAO_CADASTRADO`), o motivo e a saida `ehIncerto()`. Compositora: o veredito de presenca vem de `RastreadorPresenca`/`MotorResidencia`, a faixa de `ZonaConfig`, o teto de `AlavancaDeAvaliacao`, o metro de `RaioDeAcao` | nao decide histerese, nao le radio, nao pinta cor (a cor continua nas secoes 9 e 9.3), nao escreve numero de esquema na frase |

O que segura as tres exigencias do dono, medido cartilha a cartilha (secao 13.15):

- **Falso positivo**: nenhuma linha sai `CONFIRMADA` sem que o motor tenha dito `PRESENTE`, e mesmo
  com `PRESENTE` a firma so com Bluetooth `DENTRO_DO_RAIO` ou com o toque do operador. Amostra da
  banda morta, de chao de radio (`-120 dBm`), de alavanca desligada ou de Wi-Fi e **incerta** por
  construcao; `ALEM_DO_RAIO` com motor `AUSENTE` diz "fora do raio esperado", que e o jeito honesto
  de nao afirmar presenca em lugar nenhum.
- **Nunca pessoa**: a linha so nasce de `CatalogoTags.Registro`, cujo tipo e `UnidadeSessao`
  (`MESA`, `COMANDA`, `CARTAO`, `OBJETO`). Tag sem unidade, tag desativada ou tag fora do catalogo
  cai em `ITEM_NAO_CADASTRADO`, e o motivo da recusa e a regra escrita: "o Eco so monitora objeto
  cadastrado - mesa, comanda, cartao, objeto - e nunca pessoa".
- **Alavanca como escolha**: ligar o Wi-Fi **nao** compra autoridade de sessao; o console escreve ao
  lado de cada alavanca o teto dela e de onde veio o estado. Desligar as duas com nenhuma amostra
  escrita e `NADA_COLHENDO`, nao ausencia: tela vazia nao e medida.

### 6.2 Onde cada fonte de deteccao mora, em arquivo (03/12/2026)

O recinto generico so e verdade se cada fonte tiver um dono nomeado no codigo. Esta secao nao
introduz comportamento: ela aponta o que ja esta medido, para a generalizacao nao virar frase sem
endereco.

- **Bluetooth (fonte primaria).** `aparelho/ServicoLeituraBluetooth.java` e o unico dono do que se
  escuta, e liga de proposito as duas leituras: o scan BLE (`SCAN_MODE_LOW_LATENCY` em `:177`,
  `MATCH_MODE_AGGRESSIVE` em `:179`, `startScan` em `:182`) e a descoberta classica
  (`startDiscovery` em `:218`, rearmada a cada 15 s por `:30`). As duas rodam juntas porque em
  aparelho mais antigo o scanner BLE pode vir nulo (`:174`); nesse caso o proprio servico escreve
  "Descoberta classica ativa; BLE indisponivel" (`:186`) e a leitura continua, marcada como vinda
  de anuncio e nao de scan. Os demais degraus de compatibilidade tambem estao nomeados ali: aviso
  de limitacao em segundo plano a partir da API 29 (`:191`) e receptor nao exportado na API 33
  (`:205`).
- **Wi-Fi da cobertura do recinto (fonte somada, nunca sozinha).** A unica porta de entrada e a
  interface opcional `aparelho/FonteClientesWifi.java`, que devolve contagens agregadas de um
  controlador/roteador autorizado. `OperacaoLocal` guarda a fonte em campo privado (`:137`,
  injetada por `configurarFonteClientesWifi`, `:223`) e, **sem fonte, o relatorio sai com lista
  vazia** (`:623-626`): nao existe caminho no app que fabrique cliente Wi-Fi a partir do que o
  Bluetooth viu. `aparelho/EstadoWifiLocal.java` e outra coisa e se anuncia como tal -- estado do
  radio *deste* aparelho, nao lista de vizinhos.
- **O que ainda nao existe.** Nenhuma implementacao de `FonteClientesWifi` mora em `src/main`
  (medido em 03/12/2026; as unicas fontes vivas estao na cartilha instrumentada
  `TelaOperacaoLocalInstrumentadoTest:337/375/400`). O Wi-Fi da cobertura e hoje contrato pronto
  e fonte ausente: ligar a alavanca sem adaptador injetado nao muda numero nenhum na tela.
  **Superado em parte em 08/12/2026 (BUILD.md 10.21):** `src/main` ja tem
  `aparelho/FonteClientesWifiDoRegistro.java`, que le as sessoes de rede do banco local, e o
  construtor do `OperacaoLocal` ja a liga (campo `OperacaoLocal.java:142`, ligacao em `:157`,
  injetavel por `configurarFonteClientesWifi` em `:246`, ramo sem fonte em `:681-684`). O que
  segue ausente e a fonte autorizada de estacoes da loja: `registrarEstacoesWifi` (`:293`) grava
  a varredura no registro de sessoes, mas nenhum codigo de producao a chama -- sem adaptador de
  roteador, a opcao Wi-Fi da tela continua desligada e nada na interface promete o contrario.
  **Superado de novo em 08/12/2026, segunda passada (BUILD.md 10.22):** existe implementacao de
  producao que alimenta o registro sem nenhum adaptador de roteador -- `LeitorRedeLocal` ouve os
  anuncios que os proprios aparelhos fazem no segmento local (`EscutaAnunciosMulticast`) e a batida
  do turno (`ServicoTurnoLocal` -> `baterLeituraRede`) entrega o que ouviu a `registrarEstacoesWifi`.
  A opcao Wi-Fi da tela foi ligada na mesma passada. Nada aqui mudou de ideia sobre a lista de
  clientes: o Android nao expoe essa lista a app comum (medido no `android.jar` das APIs 35 e 36),
  entao o que a loja ve e o que o segmento anunciou, com a recusa nomeada quando a escuta nao
  aconteceu. As ancora desta secao apontam para o `OperacaoLocal` de antes da passada; no arquivo
  de hoje o campo esta em `:142`, `configurarFonteClientesWifi` em `:249` e `registrarEstacoesWifi`
  em `:354` -- o texto citado nao mudou de conteudo, so de numero de linha.

## 7. Modelo de dados local (SQLite)

Doze tabelas (`EsquemaBanco`, v3, provadas contra SQLite de escritorio):

`zona`, `tag`, `sessao`, `segmento`, `transicao`, `leitura`, `alerta`, `regra_alerta`,
`periodo`, `inventario_amostra`, `config`, `janela_radio` (as janelas de ligar e desligar
dos rádios, acrescentada na v2; no `sqlite_master` do arquivo de bancada o `sqlite_sequence`
do SQLite aparece à parte).

Cinco visoes que sao, na pratica, as telas em SQL: `v_ocupacao_atual`, `v_resumo_turno`,
`v_arquivo_sessoes`, `v_segmentos` (a equacao 4.5 em forma de tabela), `v_revisao`.

Dezesseis índices de consulta, entre eles o único parcial `idx_janela_radio_aberta`
(`ON janela_radio(radio) WHERE fim_em IS NULL`): no disco, no máximo uma janela aberta por
rádio, e a subida para a v3 fecha as duplicatas legadas antes de criar a trava
([`BUILD.md` seção 10.41](../BUILD.md)).

Decisoes gravadas no DDL, nao em conversa:

1. **Prova e append-only**: `transicao` e `sessao` nao se apagam; apagar uma delas apaga a
   capacidade de explicar um numero ao gestor.
2. **`leitura` e bufe circular** com retencao explicita (`retencao_leituras_dias = 30`,
   `retencao_amostras_dias = 180`). Radio cru nao conta historia.
3. **Nenhum nome de pessoa em lugar nenhum.** Chaves do mundo fisico: tag, mesa, comanda,
   cartao, pulseira. O `CHECK` de `tag.unidade` recusa `PESSOA` (provado no portao).
4. **`dia_local` e `minuto_entrada` gravados no momento da escrita**, nao derivados por
   `strftime` na consulta: fuso e horario de verao mudam, e um relatorio de 2027 precisa bater
   com o de 2026.
5. **Chave estrangeira com semantica separada**: `segmento` morre com a visita (CASCADE),
   `transicao` sobrevive a ela (SET NULL) — o fato de radio fica, a chave sai. Provado.
6. `PRAGMA foreign_keys = ON` vale **por conexao e e no-op dentro de transacao**: quem liga a
   guarda e o `EcoBanco.onConfigure`, nao uma linha no meio do `onCreate`. (Achado desta
   rodada de prova; documentado porque e o tipo de erro que so aparece em producao.)

## 8. A dupla na interface: Gaspar ancora, Eco responde

A casa tem um mascote de infraestrutura — o **Gaspar** — e o nome deste produto pede um
companheiro: o **Eco** (*èco*, o retorno do sinal). A decisao registrada aqui e a de que **os
dois nao disputam o mesmo canal**.

| | Gaspar | Eco |
|---|---|---|
| O que representa | **O sistema esta funcionando?** — LAN/BLE/varredura/banco/servico em primeiro plano | **O que o sistema esta vendo?** — fluxo, ocupacao e tempo de residencia por setor |
| Visual | contorno **verde-limao suave e semitransparente**, estavel, sem animacao continua | silhueta serena/atenta de **eco visual**: ondas e arcos concentricos sutis saindo do retorno, com um toque italiano (linhas depuradas, nada cartunesco) |
| Muda de cor por lotacao? | **Nao, nunca** | **Sim, implicitamente** (secao 9) |
| Muda de cor por saude do radio? | Sim | Nao |
| Onde aparece | cabecalho do painel e tela de configuracao (estado de infraestrutura) | cabecalho do painel, cartao de cada setor e tela de sintonia RSSI |

**Por que a separacao e obrigatoria, e nao escolha estetica:** se o Gaspar tambem ficasse
vermelho com lotacao, uma queda de varredura (radio mudo, todas as sessoes virando PERDA)
pintaria o local de verde-calmo exatamente no momento em que a leitura esta mais falsa. Sao dois
canais ortogonais: **Gaspar diz se pode confiar no numero; Eco diz o que o numero mostra.**
Nenhum dos dois pode ser pintado pelo outro, e nenhuma tela pode "amassar" os dois num unico
icone.

**Canal de atualizacao nao e oferta cruzada** (gravado aqui em 28/11/2026, porque a loja do Eco
parou de repetir a frase): sao dois aplicativos, com instalar, ciclo e release proprios. O pacote
do Eco nunca aparece no manifesto do Gaspar, e o Gaspar nunca aparece no manifesto do Eco — cada
linha serve a release mais nova da propria linha. Quem instala um nao recebe o outro, e nenhuma
superficie de venda de um dos dois e obrigada a falar do vizinho.

Estados do Gaspar (canal de infraestrutura, sem cor de fluxo):

| Estado | Quando | Forma |
|---|---|---|
| `OPERANDO` | varredura ativa, banco sano, servico em primeiro plano vivo | contorno verde-limao suave, estatico |
| `SEM_VARREDURA` | permissao negada, Bluetooth desligado, servico parado | cinza + traco do contorno interrompido |
| `BANCADA` | app em modo de teste/sintonia | verde-limao com os arcos do Eco em modo bruto (numeros na tela) |
| `ECONOMIA` | `modo_ultra_economia = 1` | mesma forma, alpha reduzido; nenhuma animacao |

Estados do Eco (canal de fluxo): quatro — verde, amarelo, vermelho e **neutro de qualidade**
(secao 9.2). A forma da silhueta **nao muda entre cores**: o que muda e o matiz, o ritmo dos
arcos e a legenda numerica. Uma silhueta que se contorce a cada estado seria o "alarme estridente"
que a casa recusa.

Contrato visual para implementacao (onda 5):

- **Cor nao existe em codigo Java.** Tokens em `android/src/main/res/values/eco_semantica.xml`
  (`eco_verde`, `eco_amarelo`, `eco_vermelho`, `eco_neutro_qualidade`, `gaspar_limao`,
  `gaspar_alpha`), com o matiz escolhido para **contraste minimo 3:1 contra o fundo** no par
  icone/fundo (WCAG 1.4.11, componente nao-textual).
- Vetor (`VectorDrawable`) em `res/drawable`, **sem bitmap**: a silhueta precisa continuar nitida
  em tela de 5 polegadas de balcao e num monitor de banca a 5 metros.
- Animacao: **maximo uma propriedade animada** (opacidade/deslocamento dos arcos), 1 ciclo lento,
  respeitando `movimento reduzido` (`PreferenceManager`/`Settings.Global.ANIMATOR_DURATION_SCALE`)
  e congelando em `modo_ultra_economia`.
- **Nao intrusivo** (regra da casa para elemento flutuante): o Eco mora na margem, nao cobre
  conteudo operacional, `pointer-events none`, `aria-hidden` com um **equivalente textual**
  ("Pista: 92% da capacidade, 1 mesa 38% acima do limite") para TalkBack e para quem esta do
  outro lado da sala por videochamada.
- Impressao e captura de tela de relatorio: o Eco sai como silhueta monocromaticia rotulada, nao
  como mancha de cor (folheto impresso em preto e branco nao pode mentir).

**Fora da dupla, e sem depender dela: a linha CaraCore CSO.** Gaspar e Eco sao os dois canais de uma
mesma tela; **CSO Gestao de Frotas** e **CSO Gestao de Transportes** sao outras duas frentes da casa,
com outro objeto — veiculo, carga e a prova operacional por tras do documento. O registro que vale
para quem implementa e curto e obrigatorio: **nenhuma tela, chave de `config`, permissao, intent ou
canal de atualizacao do Eco pode exigir contratacao de CSO ou de Gaspar**, e nada do que o CSO oferece
hoje inclui o Eco. A vitrine documenta as frases-fonte e o status medidos (secao 12.8), e a caixa V-41
e o portao dessa independencia.

## 9. Semantica implicita de cores (verde / amarelo / vermelho)

**A cor e uma saida do motor, nao um controle.** Nao existe em nenhuma tela, intent, API local
ou chave de `config` um botao "pintar o Eco". O que existe e uma funcao pura do estado medido —
proposta de implementacao: `CorEco.de(NivelAlerta nivelFluxo, boolean radioConfiavel)`, em
`ui/`, com a tabela abaixo testada por JUnit.

### 9.1 Como a cor e computada

Duas fracoes por setor, ambas ja produzidas pelo dominio que existe hoje:

```
f_fluxo(setor) = max sobre as visitas abertas de (duracaoMs(agora) / limiteVigente(visita, agora))
f_ocup(setor)  = presentes(agora) / capacidadeDeLugares(periodoVigente)

nivelFluxo = mais_severo( NivelAlerta.de(f_fluxo), NivelAlerta.de(f_ocup) )
cor        = tabela(nivelFluxo)   # e o Gaspar quem diz se o nivel merece confianca
```

`limiteVigente` vem de `PeriodoOperacao.limiteResidenciaMs()` (turno do almoco, do jantar, ou
janela do show) e, fora de qualquer janela cadastrada, do teto da zona limitado por
`limiteForaDeTurnoMs` — exatamente como `AvaliadorAlerta.limiteVigente()` ja faz. Ou seja: **a
cor nao inventa regra nova; ela pinta o veredito que o motor ja emite.**

| Cor | Condicao medida | Significado operacional |
|---|---|---|
| **Verde** | `max(f_fluxo, f_ocup) < 0,80` | fluxo e residencia dentro da faixa esperada no setor |
| **Amarelo** | `0,80 ≤ max(f_fluxo, f_ocup) < 1,00` (`NivelAlerta.AVISO`) | **pre-alarme**: aproximando do limite configurado. Acao preventiva (liberar unidade, abrir fila, abrir saida lateral) para nao formar gargalo |
| **Vermelho** | `max(f_fluxo, f_ocup) ≥ 1,00` (`CRITICO`); `≥ 1,30` (`EXTREMO`) e o mesmo vermelho, com a legenda "muito acima do limite" | **limiar critico** de lotacao ou residencia excedida. Apoia resposta rapida de seguranca e mitigacao de risco |
| **Neutro de qualidade** | `NivelAlerta.REVISAO`, ou `radioConfiavel = false` | o numero nao esta pronto para ser lido: pedir confirmacao humana. **Nao e vermelho** |

Limiares 80/100/130 % sao os de `NivelAlerta` (`AVISO`/`CRITICO`/`EXTREMO`) e os padroes gravados
em `regra_alerta` — editaveis na tela de configuracao, por setor, sem rebuild.

### 9.2 Porque o "vermelho" e so para risco fisico

`NivelAlerta.REVISAO` e, hoje, o nivel **mais severo** em `ordenacao()` — porque mede urgencia de
decisao humana, nao de seguranca fisica. Se a cor usasse `ordenacao()` sem tratamento, **o setor
mais mal observado ficaria vermelho** e a equipe sairia correndo para um problema que e do
instrumento. Decisao registrada: `CorEco` trata `REVISAO` e "radio nao confiavel" como o quarto
estado neutro, e o vermelho fica reservado a lotacao/tempo. Consequencia exigida: o neutro de
qualidade **nunca** pode ser exibido como verde ("sem noticia boa noticia").

### 9.3 Anti-piscada: a mesma disciplina da histerese de sinal, agora na cor

Mudar cor a cada amostra seria o alarme estridente em forma visual. Regras:

1. A cor so e reavaliada no **tique do motor** (`inspecionarTempo` / `inventarioAmostrado`),
   nunca em cima de uma amostra de radio isolada — e assim que o `AvaliadorAlerta` ja funciona.
2. **Dwell de estado**: a cor muda depois de 2 ciclos consecutivos de amostragem no mesmo nivel
   (default `amostragem_inventario_ms = 30 s` → latencia maxima de mudanca ~60 s, medida e
   declarada na propria legenda "atualizado ha 40 s").
3. `silencioAposDisparoMs` por regra continua governando **som/vibracao**; a cor **jamais**
   depende de som, e som jamais e automatico pela cor (secao 10.5).
4. Descida de nivel (vermelho → verde) segue o mesmo dwell: ninguem mereceria um "resolveu" que
   o ruido do recinto ainda nao confirmou.

### 9.4 Granularidade

- Por **setor**: cada cartao de zona tem seu Eco proprio (e seu Gaspar de infraestrutura no
  cabecalho, unico).
- **Eco global** do cabecalho = o **pior** nivel dentre os setores visiveis do periodo vigente —
  nunca media (media esconde o setor criticamente cheio atras de cinco vazios).
- Por **janela**: o nivel e sempre relativo ao `periodo`/janela do evento em vigor; mudar de
  janela muda o denominador, e a tela mostra o denominador junto da cor.

### 9.5 Auditabilidade: a cor de amanha se recompoe de hoje

A cor nunca e gravada como ordem nem como verdade: o que se grava sao os **insumos**
(`inventario_amostra`, `sessao`, `transicao`, `alerta`). Propriedade desejada, e futura prova:

> dado um instante `t` e um setor, recomputar `CorEco` a partir do arquivo SQLite reprodiz
> exatamente a cor que a tela mostrou.

Isso e o que permite responder, seis meses depois, a pergunta de um boletim de ocorrencia:
"a que horas o camarote estava vermelho?". Passo tecnico pendente: visao derivada
`v_eco_estado_por_zona` (inventario amostrado + regra vigente) para tornar a recomposicao uma
consulta, nao um programa.

## 10. Seguranca e legibilidade sob pressao

1. **Leitura em um relance, a distancia.** O estado implicito existe para que a equipe em campo
   saiba **qual setor precisa de alguem** sem parar para ler tabela. Em evento de alta densidade,
   o custo de olhar numeros e alto e o de errar a prioridade e maior ainda: cor por setor reduz
   falha operacional porque transforma tres perguntas (quantos, ha quanto tempo, contra qual
   limite) em uma resposta posicionada.
2. **Cor nunca e o unico canal.** Todo estado vem com (a) percentual contra o limite, (b) o nome
   da regra que o produziu, (c) desde quando. Daltonismo, tela com brilho no minimo ao sol,
   monitor escuro de banca e print em preto e branco sao cobertos pelos tres itens.
3. **Vermelho com motivo.** O vermelho aponta o setor; o cartao do setor diz `SALAO_CHEIO 96/90
   lugares` ou `CRITICO_MESA mesa 12, 108 min de 45 min`. Sem motivo, o vermelho gera corrida
   para nada e, em tres semanas, a equipe passa a desconfiar do painel.
4. **Falha do instrumento nunca se disfarca de tranquilidade.** Radio mudo, permissao negada,
   servico em primeiro plano morto ou bateria em economia extrema => Gaspar cinza **e** Eco
   neutro de qualidade. E a decisao mais importante de seguranca deste documento: o painel
   nunca mostra "tudo verde" quando na verdade nao esta medindo.
5. **Baixo ruido, por construcao.** A cor e muda; o som e por regra e por escolha
   (`som_alertas_ligado`, `RegraAlerta.som`), com silencio apos disparo. Uma area critica
   silenciosa permite conversa no recinto — que em evento e condicao de seguranca, nao conforto.
6 **Latencia declarada.** A cor atrasa ate 1 ciclo de amostragem (~30 s; dwell ate ~60 s). Isso e
   dito na tela, nao escondido, porque um vermelho que chega "na hora exata" seria uma promessa
   que o radio Android nao cumpre.
7. **Sem culpa, sem vigilancia de pessoa.** O vermelho nao aponta para alguem: aponta para um
   setor e para uma faixa de tempo. Mesa/comanda/pulseira viram numero de objeto. O discurso da
   ferramenta para a equipe e "liberar a unidade / abrir saida", nunca "fulano esta ha muito tempo".

## 11. Privacidade e LGPD por design (recorte do produto)

- **Base legal e finalidade unica**: gestao de capacidade e tempo de permanencia em area
  controlada, com credencial opt-in. Nao e marketing, nao e perfil de pessoa.
- **Minimizacao**: identificadores de objeto; nenhum nome, CPF, foto, celular ou MAC de pessoa.
- **Nao-coleta**: sem escuta de anuncios de terceiros (`ScanFilter` por UUID propio); telemetria
  de vizinhos desligada por padrao e, se ligada, agregado sem identidade.
- **Retencao**: `leitura` 30 dias (bufe circular), amostras 180 dias; visita e transicao ficam
  enquanto o gestor quiser o relatorio, e sao anonimas por construcao.
- **Localidade**: nada sai do celular, a nao ser que o gestor exporte. LAN e opcional. Sem
  telemetria do fabricante, sem analytics no APK.
- **Transparencia no local**: aviso de entrada, informacao no ingresso/regulamento e canal de
  suporte da casa para o titular; descarte da pulseira encerra a serie do objeto.

## 12. Site estatico: `eco.caracore.com.br`

O site do produto e a primeira superficie da casa que fala do Eco para quem nao
le codigo. Ele e publicado pelo GitHub Pages a partir da pasta `docs` da `master`,
entao o proprio site e um artefato versionado junto com o codigo — o que obriga
a pagina a mentir menos: se ela diz "sem nuvem obrigatoria", ela mesma tem de
funcionar sem servidor de terceiros.

Superficies criadas em 28/11/2026. **Estado do envio, re-medido na noite de 28/11/2026 (onda da
secao 13.13):** o repositorio publico existe, a branch `master` esta no ar, o `HEAD` remoto bate com
o local **e o site esta publicado** — `https://eco.caracore.com.br/` devolve **200** com
`Server: GitHub.com`, 26.166 bytes e sha256 `c7a75fe2498a`, que e letra por letra o blob de
`docs/index.html` de `origin/master` (e tambem o de `HEAD`, porque os dois commits locais ainda nao
enviados nao tocaram a pagina). A API do Pages confirma: `status: built`,
`cname: eco.caracore.com.br`. Continua nao feito: etiqueta, release — e o **envio** do que esta no
disco, porque a pagina no ar ainda e a anterior as ondas da distribuicao, do convite e do corte do
Gaspar.

**Superado em parte na onda da vitrine (secao 13.16), medida no mesmo dia:** o `HEAD` remoto deixou de
coincidir com a pagina servida. `origin/master` ja e `8336371`, cujo blob de `docs/index.html` tem
29.598 bytes (`17213d48b42e`), e o dominio continua devolvendo os 26.166 bytes de `c7a75fe2498a` —
o blob de `898546d`. A API de Pages ainda diz `status: built`, e a unica execucao de
`pages-build-deployment` do repositorio e a de `2026-11-28T11:44:59Z`. O "nao enviado do disco"
deixou de ser o motivo: o que esta no ar e o ultimo commit que o Pages reconstruiu. **Recontado apos
o envio do lote da vitrine:** `origin/master` e `d3c3050`, o blob de `docs/index.html` la tem 36.297
bytes / `a8703325995a` — igual ao disco naquela hora —, e o dominio segue devolvendo
`c7a75fe2498a`. A pendencia
deixou de ser "o remoto esta atrasado" e voltou a ser o que sempre foi do Pages: nenhuma construcao
nova desde `11:44:59Z`, apesar de quatro pushes. **Recontado na onda da secao 13.17, 29/11/2026:**
o disco ja nao e mais aquele — a pagina corrigida da vitrine e `a82766bccfed` (590 linhas / 36.851
bytes), entao o remoto de `d3c3050` continha os dois buracos que a secao 13.17 nomeia. **Enviada em
pedido proprio do dono, 29/11/2026 as 08:41Z:** o commit
`130bf3da076d125bae5f77eea36ae020750f8bf9` (`d3c3050..130bf3d`, quatro arquivos de texto,
+199 / −31, diff de codigo vazio contra o pai) levou a pagina corrigida, e o que esta no remoto hoje
e `git cat-file blob 130bf3d:docs/index.html` = 36.851 bytes / `a82766bccfed`, conferido no raw com o
SHA pinado. O dominio segue `c7a75fe2498a` e a unica construcao do Pages continua a de
`11:44:59Z`: pedir a reconstrucao e ato do dono, e a prova de que virou e o sumario servido bater em
`a82766bccfed6f56d516fa2c183fb4c0920df16640442df7bd475e405774cc83`. **Recontado na onda da secao
13.18, 29/11/2026:** a pagina do disco mudou de novo, agora so de tom — 582 linhas / 35.884 bytes /
`67905f3665ab` — e **essa pagina esta no tronco**. O pedido proprio do dono que fechou aquela onda
levou o commit `cd4131cbe5336dc2f96a155fc7d5106b59d00429` com exatamente os quatro textos do lote
(`docs/index.html`, este arquivo, `docs/02` e `BUILD.md`): +268 / −128, diff de codigo vazio contra
o pai, push `9a53214..cd4131c`, `HEAD` == `origin/master` == `git ls-remote origin refs/heads/master`
medidos no instante do envio, **0** etiquetas, nenhum `merge`, nenhum `.apk` em `dist\` e nenhuma
reconstrucao do Pages pedida. No raw com o SHA pinado, `docs/index.html` de `cd4131c` devolve os
mesmos 35.884 bytes / `67905f3665ab` do disco. A frase desta secao que dizia "o remoto continua
`9a53214ce0e7` com a pagina de `130bf3d`" valeu ate aquele push e nao vale mais: o que se sustenta
depois de qualquer commit e a ancestralidade — `git merge-base --is-ancestor cd4131c HEAD` devolve 0,
e o registro deste paragrafo e um commit a mais na ponta. Consequencia pratica para o Pages: falta
**um** ato do dono, `gh api -X POST repos/chmulato/caracore-eco/pages/builds`. Sem ele, o dominio
segue servindo `c7a75fe2498a` (26.166 bytes), a unica construcao continua a de
`2026-11-28T11:44:59Z`, e a prova de que a comercial virou e o sumario servido bater em
`67905f3665abb28ced73a6052fc8ac16c31274f87ff3221e0ff1364f1d673484`. Os **45** arquivos de codigo e
instrumento continuaram fora deste envio.

> Este paragrafo substitui a linha que dizia "O que continua nao feito: Pages, registro de dominio,
> etiqueta e release", medida naquela manha como `000` (nao resolve). A medicao nova e do mesmo dia,
> e o que mudou foi o estado la fora, nao o texto aqui: os quatro passos de `BUILD.md` secao 8 hoje
> estao feitos nos tres primeiros, e o quarto ("conferir o 200 servido") e este paragrafo.

| Arquivo | O que e | Prova de hoje |
|---|---|---|
| `docs/index.html` | a pagina do produto, autocontida | parser: 0 erros de aninhamento e 0 tag aberta no fim; **582 linhas; 35.884 bytes; sha256 `67905f3665ab`; 35.112 caracteres** — no disco e no tronco desde o envio da onda comercial da secao 13.18 (commit `cd4131c`, 29/11/2026; `git show cd4131c:docs/index.html` e o raw com o SHA pinado devolvem o mesmo sumario do disco). O blob anterior do tronco era **590 linhas; 36.851 bytes; `a82766bccfed`; 36.043 caracteres** em `130bf3d` (recontado na secao 13.17, 29/11/2026, depois da correcao dos dois buracos; a pagina enviada em `d3c3050` e **584 linhas; 36.297 bytes; `a8703325995a`; 35.502 caracteres**); `lang="pt-BR"`, `charset="utf-8"`. Recontado na onda da vitrine (secao 13.16), depois das ondas do corte do Gaspar (13.13) e do convite (13.12). **O blob de `HEAD` foi o mesmo disco ate a onda 13.17:** `git cat-file -s d3c3050:docs/index.html` = 36.297 bytes e o sumario `a8703325995a`, conferido tambem no raw com SHA pinado. O confere-aninhamento ainda devolve 438 linhas / 26.166 bytes / `c7a75fe2498a` para o blob de `898546d` — que e o que o dominio serve hoje, e assim que a linha deixa de ser memoria |
| `docs/CNAME` | `eco.caracore.com.br` em uma linha | formato da casa (mesmo arquivo existe em `caracore-site`, `caracore-pdv-releases`, `caracore-ink-releases`, `caracore-hub-releases`); servido pelo raw do remoto com esse conteudo |
| `docs/.nojekyll` | desliga o processador Jekyll do Pages | presente nos cinco repositorios de superficie citados acima (nos `*-releases`, em `docs/`; no `caracore-site`, na raiz) |

### 12.1 Pagina sem nenhum servidor de terceiros (decisao, com o motivo)

A pagina carrega **zero** recurso externo: sem CDN de CSS, sem framework, sem
fonte do Google, sem icone de terceiros, sem analitica. Medido no proprio
arquivo: **10 URLs distintas** em `href` de `<a>` (**10 ocorrencias** — desde a onda da
secao 13.16 nenhum destino se repete, porque o botao do topo virou navegacao interna), todas de saida para conteudo,
suporte ou vizinhanca da casa, e **0** recurso em `src` ou `link rel=stylesheet`. O CSS e o SVG vao
dentro do arquivo; o
resultado e uma pagina que abre do disco, copiada por e-mail, e que continua
identica em 2036.

> Ate o corte registrado na secao 13.13 esta linha dizia "11 URLs distintas (12 ocorrencias, porque
> o Gaspar aparece duas vezes)". O numero mudou junto da lista; a conclusao desta secao — **zero
> terceiros** — nao mudou, e continua sendo o motivo da decisao. A onda da secao 13.16 mudou a linha
> de novo, e desta vez sem mexer em lista de saida nenhuma: o botao `Ver o codigo do Eco` saiu do
> topo e deu o lugar a `Como ele alcanca o salão` (mesma classe, mesmo tamanho, ancora interna), e o
> repositorio ficou com um unico `href` — e ele continua unico, mas mudou de lugar: esta na lista
> "Ajuda e suporte" do rodape, `docs/index.html:592` (`<footer class="rodape" id="rodape">`,
> linha 568). **Ponteiro corrigido em 05/12/2026, ressalva `H3` do laudo
> [07-laudo-homologacao-2026-12-05.md](07-laudo-homologacao-2026-12-05.md):** a secao `#aberto` nao
> existe mais na pagina (`grep -c 'id="aberto"' docs/index.html` = **0**) e a linha `:315` deste
> registro e markup de SVG, nao ancora. Recontado com
> `grep -oE '<a [^>]*href="https?://[^"]+"'`: **15 ocorrencias / 11 destinos**, medidos hoje na
> arvore `65eaa5c` — o do repositorio aparece **1** vez, como esta linha sempre afirmou. O par
> antigo (**10/10**) era da onda 13.18 e foi vencido pelas linhas de download e de suporte que a
> vitrine ganhou depois. **Correcao de instrumento gravada aqui:** esta linha
> dizia reproduzir a contagem com `grep -oE '<a [^>]*href="https?://"'`, e esse comando devolve **0**
> porque exige a aspa logo depois de `//`, o que nao existe em URL nenhuma — a contagem de 10 nunca
> saiu do comando escrito. Continua **0** em `src="http`, **0** em `<link rel="stylesheet"` e **0**
> em `<script`; recontado hoje na arvore `65eaa5c`, o arquivo tem **7** `src=` (todos PNG de
> `docs/assets/img/`) e **2** `url(` (os dois woff2 de `docs/assets/fonts/`), e esses nove caminhos
> sao locais — entao o "0 em `src`" desta nota sempre significou `src` de fora, e assim fica nomeado.
> Esses tres zeros
> sao tambem as assercoes de ausencia da sessao 11 do portao do canal, que reprovam a pagina se
> alguma delas voltar. **O que nao foi re-medido nesta onda:** o navegador nao foi reaberto (o painel da
> Browser desta conversa nao esta visivel, e a chamada de leitura da pagina ficou pendurada e foi
> cancelada — duas tentativas). A ultima re-medicao de `performance.getEntriesByType('resource')` e
> a da onda da distribuicao: **0 pedidos de rede** ao abrir a pagina. Como a pagina e um arquivo
> unico e a regra dos tres zeros foi reprovada por texto nesta rodada, o numero antigo continua
> valendo; ele sera reaberto junto com o pixel da tela, na bancada com aparelho.

A unica URL do arquivo que nao e saida e o `link rel="canonical"` com
`https://eco.caracore.com.br/`. Nao quebra a regra: navegador nao baixa
canonical, entao ele nao conta como recurso externo (V-29) nem como link que
precisa responder (V-30). E um compromisso com o dominio, e o dominio passou a responder: medido
em 28/11/2026 `eco.caracore.com.br` devolve **200** e serve o `index.html` do repositorio (secao
12, paragrafo do estado do envio, e secao 12.7). Entao o canonical ja aponta para a propria pagina
publicada — que e exatamente o que a regra dele pede — e a ressalva honesta que a vitrine faz hoje
nao e mais "nada esta no ar", e sim que **o ar ainda mostra a rodada anterior da pagina**.

Isto e divergencia deliberada da pagina do Gaspar, lida sem alterar: o `index.html`
dela puxa Tailwind por CDN, Font Awesome por CDN e Inter do Google Fonts. Nao e
erro la — e uma pagina de vitrine comercial, com outro prazo e outro publico. Aqui
a promessa do produto (local-first, sem nuvem obrigatoria, horizonte 2026-2036)
precisa ser visivel na superficie: uma pagina que depende de tres servidores
estrangeiros para existir nao pode contar a historia de que o dado nao sai do
aparelho. Se um dia a casa quiser unificar o visual, o caminho e o contrario
(versionar os ativos do Gaspar), nao o deste site.

### 12.2 Nada e prometido antes de existir

Medido hoje, depois do primeiro push: `eco.caracore.com.br` devolve **000** (nao resolve — nem
registro, nem Pages) e `github.com/chmulato/caracore-eco` devolve **200** (o repo existe, a
`master` esta no ar). A pagina, por isso:

> **Vencido na noite do mesmo dia** (secao 12, paragrafo do estado do envio, e secao 13.13): o
> dominio passou a resolver e o Pages serve a pagina. O que a lista abaixo afirma sobre **o que a
> pagina nao tem** continua verdadeiro, e continua sendo a regra; o que deixou de valer e a premissa
> "logo, nada esta no ar".

- nao tem botao de download, nem link de release, nem "versao mais recente";
- nao tem href que aponte para artefato: os links externos **eram**, antes do corte, 11 destinos
  distintos em 12 ocorrencias de `href` com `http` (+ 1 `mailto:` de suporte, que nao e `http`);
  sao conteudo, suporte, a linha CSO e o **codigo** (`github.com/chmulato/caracore-eco`), e todos
  devolveram **200** medidos em 28/11/2026 — `gaspar`, `cso`,
  `cso-transp` (raiz, `disponibilidade.html` e `tecnologia.html`), `download`, `wiki`,
  `caracore.com.br` (raiz e o TCC), `opensource.org/license/mit` e o repo. A ancora `#virtual-tracker`
  tambem foi conferida: o `id` existe na pagina de destino. **(Esta lista e a de antes do corte da
  secao 13.13: o `gaspar` que aparece aqui ja nao esta na pagina; a lista de hoje e a do bloco
  abaixo.)**

  > **Recontado na onda da secao 13.13 — e recontado de novo ao descobrir que o denominador estava
  > errado nas duas pontas.** Medido com `grep -oE '<a [^>]*href="https?://"'` nos dois lados: o blob
  > publicado de `HEAD` tem **12 ocorrencias / 11 destinos** de `href` com `http`; a pagina deste
  > disco, depois que o Gaspar saiu, tem **11 ocorrencias / 10 destinos**. Eu vinha escrevendo
  > "11 unicos / 12 ocorrencias" para as duas, e isso era falso para as duas: o numero so vale com o
  > denominador nomeado (o que entra na conta: `href` de `<a>`; o que fica fora: `mailto:` e o
  > `rel=canonical`). O membro repetido era o `gaspar` (botao do topo + ficha "O outro da casa");
  > hoje o repetido e o repositorio (botao novo do topo + link da secao `#aberto`). Re-medidos um por
  > um na noite de 28/11/2026, os **dez** destinos dao todos **200**: `cso`, `cso-transp` (raiz,
  > `disponibilidade.html`, `tecnologia.html`), `download`, `wiki`, `caracore.com.br` (raiz e o TCC),
  > `opensource.org/license/mit` e `github.com/chmulato/caracore-eco`; a ancora `#virtual-tracker`
  > continua existindo na pagina de destino. O `rel="canonical"` para `eco.caracore.com.br/` e o
  > **onzeavo** literal `http` do arquivo (11 `href` + 1 canonical = 12 literais) e devolve **200** —
  > nao mais uma promessa de publicacao. Aprendizado escrito para a proxima vez: numero igual nao e
  > fato igual, e conta de link sem dizer o que foi contado nao e prova.
  >
  > **Recontado na onda da secao 13.16 com o mesmo instrumento:** o arquivo deste disco tem agora
  > **10 ocorrencias / 10 destinos** de `href` com `http` — nenhum destino se repete, porque o botao
  > do topo perdeu o `github` e ganhou uma ancora interna. Somando o canonical, sao **11 literais
  > `http`** no arquivo (10 `href` + 1 canonical), nao 12. As duas frases acima ("hoje o repetido e o
  > repositorio" e "onzeavo literal: 11 + 1 = 12") passam a valer so para a arvore em que foram
  > medidas. Os dez destinos sao os mesmos dez, e os dez foram reabertos um por um nesta onda: todos
  > **200**, inclusive o canonical `eco.caracore.com.br/` — **onze URLs conferidas, zero falha**.
- tem uma secao "Estado de hoje, para nao prometer o que nao existe" com tres
  listas: o que ja e de pe e provado, o que ainda esta em bancada, o que ainda
  nao existe;
- explica, em vez de esconder, por que nao ha botao: "enquanto nao houver
  arquivo, nao ha botao". O lugar do download, quando existir, e a release, e a
  pagina passara a apontar para ela com o nome e o tamanho do arquivo na tela.

A frase do repositorio entrou na secao `#aberto` com uma ressalva escrita na mesma tela: abrir o
codigo nao publica aplicativo. O item da lista "ainda nao existe" perdeu a linha que negava o
repositorio e passou a nomear o que de fato falta — etiqueta, release, arquivo e ficha na central.

### 12.3 A loja nao fala do Gaspar (decisao de 28/11/2026, com a prova de nao-perda)

A pagina ja teve duas fichas cruzadas, um link para `gaspar.caracore.com.br` no botao
secundario do topo, uma ficha "O outro da casa" e uma clausula de rodape sobre releases
separadas. **Nenhuma dessas superficies existe mais**, por decisao do dono: na loja do Eco,
o assunto e o Eco.

| O que a vitrine afirmava | Onde o mesmo fato esta agora |
|---|---|
| Gaspar e Eco sao canais ortogonais: um ancora, outro responde | secao 8, paragrafo "Por que a separacao e obrigatoria" |
| "Gaspar nunca muda de cor porque a casa esta cheia" | secao 8, linha "Muda de cor por lotacao?" da matriz |
| "Eco nunca muda de cor porque o Bluetooth esta mudo" | secao 8, linha "Muda de cor por saude do radio?"; e a negacao equivalente continua na vitrine, dita sozinha, sem nomear ninguem |
| sao dois aplicativos, com instalar e releases proprios | secao 8, paragrafo "Canal de atualizacao nao e oferta cruzada" (novo nesta onda) |
| o Eco nunca e oferecido pelo canal de atualizacao do Gaspar | mesma linha: era frase de venda e virou norma de produto, datada |

Nada foi apagado sem destino: a coluna da direita foi conferida antes do corte, e as duas
ultimas linhas so mudaram de superficie porque passaram a existir no interno. O `BUILD.md`
continua nomeando a chave do outro produto (secao 6) porque la aquilo e **prova de que nao
existe chave do Eco**, nao propaganda; `dist/README.md` hoje aponta para essa secao em vez de
repetir o nome.

### 12.4 Semaforo na pagina: quatro estados, nenhum so cor

Verde ●, amarelo ▲, vermelho ■ e **cinza ◌** (o estado de qualidade da secao 9.1:
"o instrumento nao sabe") estao na pagina com simbolo e nome, entao a leitura nao
depende de cor. `@media print` passa tudo para preto e branco com borda de
1 pixel e esconde a marca; movimento so existe sob `prefers-reduced-motion:
no-preference` e so anima **uma** propriedade (a opacidade do terceiro arco, o
retorno do *èco*).

### 12.5 Contraste medido — e o defeito que a medicao pegou

Calculado pela formula de luminancia relativa da WCAG, hoje, nos pares da pagina:

| Par | Razao | Piso | Situacao |
|---|---|---|---|
| texto corpo `#1F2933` sobre `#FBFAF7` | 14,14:1 | 4,5 | OK |
| texto suave `#4A5763` sobre `#FBFAF7` | 7,10:1 | 4,5 | OK |
| link `#0B5C3B` sobre o papel | 7,71:1 | 4,5 | OK |
| botao branco sobre `#0B5C3B` | 8,05:1 | 4,5 | OK |
| chips de estado (verde/amarelo/vermelho/cinza) sobre o cartao | 4,24 a 5,62:1 | 3,0 | OK |
| arco do Eco `#C2CBD4` sobre a chapa `#232B33` | 8,73:1 | 3,0 | OK |
| arco do Eco `#C2CBD4` sobre o papel `#FBFAF7` | 1,57:1 | 3,0 | **reprovado — e e por isso que a chapa fica** |
| contorno do Gaspar `#A9D93B` a 0,80 sobre a chapa | 6,09:1 | 3,0 | *historico*: o contorno saiu da pagina nesta onda; o numero fica como o motivo da chapa |
| contorno do Gaspar `#A9D93B` a 0,62 sobre o papel | 1,34:1 | 3,0 | *historico*: foi esta reprovacao que gerou a chapa escura |

Como estes numeros sao obtidos hoje: `node ferramentas/out/confere-contraste.js` (luminancia
relativa da WCAG, com o canal alfa composto antes da razao). O instrumento se auto-confere
reproduzindo 8,73:1 e 7,71:1 igual ao que esta tabelado, e as duas linhas de limao com 6,08:1
e 1,33:1 — 0,01 abaixo do registrado, diferenca de arredondamento do canal composto, declarada
em vez de escondida.

A primeira versao punha o limao suave, semitransparente, direto sobre o papel
claro: ficou invisivel nos numeros (1,34:1). A correcao nao foi escurecer o
limao — o "verde-limao suave e semitransparente" e o pedido do dono e a
identidade do Gaspar. Foi colocar a marca sobre uma chapa escura
(`#232B33`), onde o mesmo limao a 0,80 da 6,09:1 e o arco claro do Eco da
8,73:1. Ficou assim por escrito para a onda 5: **o token semantico do app
(`eco_semantica.xml`) ainda sera medido no fundo real das telas** (V-24); o que
esta tabelado aqui e a pagina, nao o aplicativo.

> **Mudanca nesta onda, sem mudar o motivo:** com o contorno do Gaspar fora da
> pagina, sobrou o token `--limao` declarado e nunca usado, e ele saiu. O que a
> medicao nova (1,57:1) mostra e que a chapa escura deixou de ser um abrigo para a
> cor do vizinho e passou a ser a unica sustentacao da cor do proprio Eco: o arco
> claro `#C2CBD4` sobre o papel nao alcancaria nem o piso 3,0 de componente
> nao-textual. Remover o Gaspar, portanto, **nao** libera a pagina de fundo escuro.

### 12.6 Arte ainda e marcador

O desenho da marca e geometria: tres arcos concetricos em volta de um ponto, sem
contorno de outro mascote. A pagina continua dizendo, em uma linha abaixo da
marca, que a arte definitiva e decisao do dono (secao 16, item 2) — a frase so
perdeu o "da dupla" porque a pagina nao mostra mais a dupla. Publicar um
fantasminha inventado como se fosse a identidade aprovada seria a mesma falta
de honestidade de um botao de download sem arquivo.

O reposicionamento dentro da chapa e aritmetico, nao de gosto. Os tracos dos
arcos ocupam x 168..242 e y 44..100 no `viewBox` 260x140 (o ultimo arco vai de
`M208 44` a y 100 com raio 34), entao o grupo recebeu
`translate(130 72) scale(1.5) translate(-205 -72)`: o centro do desenho, (205,
72), cai no centro da chapa (130, 72) e o par fica em x 74,5..185,5 e y
30..114, com a metade do traco (3,75) ainda dentro da area util de 236x124 que
sai do `box-sizing:border-box` com os paddings de 12/8 px.

**O que isso prova e o que nao prova:** o bloco `svg` foi relido como XML
(`ferramentas/out/marca-check.xml`, parse OK, uma unica tinta `#C2CBD4` nos
grupos) e a conta acima e derivada dos proprios dados de `path`. **A captura de
tela real da pagina nao foi medida nesta rodada** — o navegador da conversa nao
abriu (as chamadas `tabs.new()`/`goto` ficaram penduradas e foram canceladas).
Entao a geometria esta conferida no texto, e o pixel continua devendo; vale
como pendencia da mesma forma que o painel visual da onda 5.

### 12.7 O que ainda nao foi verificado nesta superficie

- **Render visual.** Medido em navegador real em 28/11/2026 (secao 12.9): a pagina
  abre, os cartoes aparecem, a ficha escura da dupla renderiza, os selos de status
  tem as cores previstas e a arvore de acessibilidade esta correta. O painel desta
  maquina abriu com viewport de **463 x 385 px**, entao o que foi visto e o layout
  estreito; o layout largo (≥ 640 px, duas colunas), a impressao em PDF e o TalkBack
  do celular ficaram para a V-46.
  > **Esse registro e da pagina anterior ao corte da loja (28/11, onda da secao
  > 13.13):** a ficha escura que ele descreve tinha os dois contornos, e nao ha
  > re-render desde que a marca virou so Eco. A nova rodada de navegador nao
  > abriu nesta onda (`tabs.new()`/`goto` penduraram e foram canceladas), entao o
  > que existe hoje da pagina re-renderizada e o registro antigo, mais as contas
  > de texto e de contraste desta secao. **V-46 passa a incluir explicitamente o
  > pixel da marca sem o Gaspar.**
- **Publicacao.** Os quatro passos (criar o repo, apontar o Pages para
  `master` + `/docs`, registrar o DNS, conferir o 200 servido) estao no
  `BUILD.md`, secao 8. Em 28/11/2026 o **primeiro** deixou de ser pendencia: o dono criou o repo,
  esta etapa conectou o `origin`, comitou os 50 arquivos e enviou a `master`.
  > **Re-medido na noite de 28/11/2026: os passos 2, 3 e 4 tambem estavam feitos, e este documento
  > nao sabia.** Pages pela API = `status: built` com `cname: eco.caracore.com.br`;
  > `https://eco.caracore.com.br/` = **200**, `Server: GitHub.com`, 26.166 bytes, sha256
  > `c7a75fe2498a`; `/CNAME` = 200; `/.nojekyll` = 200; caminho inventado = **404** (prova de que e o
  > Pages deste repo, nao uma pagina de parking de registro). Sobrou uma pendencia que este paragrafo
  > nem sabia nomear: **o conteudo no ar e o blob de `origin/master`, nao a arvore deste disco.** As
  > ondas da distribuicao, do cliente do canal, do aviso, do convite e do corte do Gaspar estao todas
  > fora do envio — entao a loja publicada ainda mostra a dupla, ainda tem **15** ocorrencias de
  > "gaspar" e ainda contem a frase "ele nao resolve (medido em 28/11/2026)", que hoje contraria a
  > propria tela em que esta escrita. Corrigir superficie publicada = enviar versao nova, nao trocar
  > o arquivo por fora; e enviar e ato do dono, com o gate desta rodada por cima.
  >
  > **Re-medido de novo na onda da vitrine (secao 13.16), ainda 28/11/2026 — e a pendencia trocou de
  > nome.** O envio aconteceu: `origin/master` ja e `8336371`, e o blob dele para `docs/index.html` e
  > 29.598 bytes (`17213d48b42e`, zero ocorrencias de "gaspar"). O dominio continua devolvendo
  > 26.166 / `c7a75fe2498a`, que e o blob `dbede71` escrito em `c81c211` e herdado sem alteracao por
  > `898546d`, `c818788` e `df6f30b` — **nao** o primeiro `index.html` importado (blob `5072252`,
  > 25.765 bytes em `52c0760`), como este bloco dizia. A API de Pages segue `status: built` com
  > `build_type: workflow`, e a unica execucao de `pages-build-deployment` do repo e a de
  > `2026-11-28T11:44:59Z`, head `898546d7`. O que falta, medida aqui, nao e commit nem push: e o
  > Pages reconstruir — e pedir a reconstrucao e ato do dono.
  >
  > **Terceira medicao do mesmo bloco, feita depois do push do lote da vitrine (ainda 28/11):** o
  > remoto agora e `d3c3050`, e o blob dele de `docs/index.html` e byte a byte o do disco — 36.297
  > bytes / `a8703325995a`, 584 linhas, com `id="cobertura"` presente e **zero** ocorrencias de
  > "gaspar". O dominio nao se mexeu: segue em 26.166 / `c7a75fe2498a`, com a dupla no lugar, com as
  > **15** linhas de "gaspar" e com a frase "ele nao resolve (medido em 28/11/2026)" contrariando a
  > propria tela. `GET /repos/chmulato/caracore-eco/pages/builds` continua listando **uma**
  > construcao (`2026-11-28T11:44:59Z`, commit `898546d7`). A pendencia de enviar saiu da lista; a
  > que sobrou e uma so, e ela e do dono: reconstruir o Pages.

### 12.8 Linha CaraCore CSO na vitrine (o que foi lido, nao o que foi inventado)

A pagina ganhou a secao `#cso`: dois cartoes, um por frente da linha, com o objeto de cada uma e o
status. Os rotulos **nao sao nossos** — sao os que a casa publica, lidos hoje:

| Frente | O que a superficie publica da casa diz (28/11/2026) | O que a vitrine do Eco escreve |
|---|---|---|
| **CSO Gestao de Frotas** | `download.caracore.com.br`: "Gestao de frota **em producao**: auditoria operacional com placa unica e historico por veiculo..." e "Nao emite nota fiscal e nao e rastreador"; `disponibilidade.html`: "Frotas Web — disponivel agora" | selo `●  Disponivel · em producao`, o objeto (inventario, abastecimento, manutencao, qualidade operacional) e a ressalva do que **nao** faz, repetida com as palavras da pagina do CSO |
| **CSO Gestao de Transportes** | `disponibilidade.html`: "Em desenvolvimento — Transportes com Virtual Tracker — alvo 08/11/2028 · Nao ha download publico agora · O botao abaixo fica desativado de proposito ate la"; raiz do `cso-transp`: "Duas aplicacoes CSO, nao um terceiro produto... A data nao libera entrega automatica. Contratar a Frotas hoje nao inclui Transportes nem Virtual Tracker"; catalogo da central: "CSO Transportes · Em desenvolvimento · 08/11/2028" | selo `○  Em desenvolvimento · alvo 08/11/2028`, sem prometer arquivo, sem prometer data propria e sem insinuar que contratar Frotas traz Transportes junto |

**As tres decisoes do dono desta rodada (28/11/2026), cada uma com a medicao que a motivou:**

1. **Copiar o rotulo do CSO, e nao o termo interno de canal.** A diretriz de trabalho pedia
   "pre-lancamento / Release Candidate". Varridas as superficies publicas da linha (raiz do `cso`,
   raiz do `cso-transp`, `disponibilidade.html`, `tecnologia.html` e a Central de downloads), a
   expressao "Release Candidate" **nao aparece em nenhuma delas** — o vocabulario RC da casa esta
   hoje no Hub ("Beta (RC)"). Publicar "Release Candidate" no Eco seria escrever, para o mesmo
   produto, um status diferente do que o visitante ve no clique seguinte. Fica o texto do CSO.
2. **Nomes longos de gestao** — "CaraCore CSO Gestao de Frotas" e "CaraCore CSO Gestao de
   Transportes", que sao os nomes com que a propria pagina de Disponibilidade do CSO se apresenta
   ("A Gestao de Frotas abre no navegador..."; "o desktop de Transportes depende da homologacao").
   Os rotulos com botao ("Frotas Web", "Transportes com Virtual Tracker") continuam no texto, como
   nome da superficie onde moram.
3. **A Central de downloads como caminho de entrega.** O bloco open-source da pagina agora aponta
   para `download.caracore.com.br` (200), onde a casa ja publica "versao, SHA-256 e ressalva antes
   do download", e diz em voz alta que **a central ainda nao lista o Eco** — medido: zero ocorrencias
   da palavra isolada "eco" no HTML da central (pagina de 24.463 bytes). A regra da casa ("o botao so
   aparece junto do arquivo") fica espelhada na vitrine, e o link de download so entra com o pacote.

Fica registrada uma divergencia de vocabulario, porque ela toca superficie: a diretriz escreveu
"Checker virtual"; todas as paginas publicas da linha escrevem **Virtual Tracker** (com marca de
produto em uma das ocorrencias), definido como a capacidade de integracao e localizacao pelo celular
do motorista dentro do Transportes, nao um produto separado. A vitrine usa o nome publicado. Trocar
para "checker virtual" e pedido proprio e toca os dois cartoes e a frase de tecnologia.

O que a vitrine **nao** afirma: que o Eco faz parte do CSO, que existe bundle, que o Transportes tem
arquivo hoje, ou que a data 08/11/2028 seja promessa de entrega — a propria pagina do CSO diz que "a
data nao libera entrega automatica". As caixas V-39..V-45 amarram essas frases a prova.

**Espelho no aparelho (28/11/2026, onda do convite — secao 13.12).** As mesmas palavras desta secao
passaram a morar tambem em `comum/ConviteDaCasa`, dentro do app, e a igualdade entre as duas
superficies deixou de ser confianca: a sessao 11 do `validar-canal-atualizacao.bat` le
`docs/index.html` da arvore e compara endereco, nome longo, rotulo de status, data-alvo e frase de
independencia, alem de asserir **ausentes** `Release Candidate` e `lancamento final` nos dois lados.
A diretriz desta onda pedia "Transportes ... com lancamento final em 08/11/2028"; o cartao escreveu
o que a pagina escreve (`Em desenvolvimento - alvo 08/11/2028`), porque a decisao 1 acima e do dono
e vale para as duas superficies. Quem quiser o termo interno no app precisa pedir: a troca e de duas
linhas no cartao, e a sessao 11 fica vermelha ate a vitrine acompanhar. A V-45 (reconferir quando o
CSO promover o Transportes) agora cobre as duas superficies de uma vez, e o cartao repete as quatro
negacoes acima — `prometeArquivo()` e `false` por construcao, com caso proprio na cartilha.

### 12.9 O que o navegador mostrou (28/11/2026)

A pagina foi aberta no navegador embutido desta maquina (`file:///D:/onedrive/dev/caracore-eco/docs/index.html`)
e tudo abaixo foi lido dela mesma, nao do arquivo. O painel abriu com **viewport de 463 x 385 px**
(`innerWidth` 464, `devicePixelRatio` 1,14) e nao existe operacao no navegador desta casa para
alargar: `resize_page`, `set_device_metrics_override`, `emulate_media` e `print_to_pdf` devolveram
`Unsupported in-app browser operation`, e `Control+-` (zoom) nao mudou o viewport medido.

> **Esta tabela e da pagina de antes do corte da secao 13.13** — e continua sendo, ate novo print, o
> que o navegador desta maquina viu. O que ela mede em estrutura envelheceu com o corte das secoes
> `#dupla` e `#gaspar`: re-contado no arquivo naquela noite sao **9** secoes com id e **12 `id`** no
> total, entao a linha "Secoes | 10" e numero de historico, nao de agora. As linhas que nao dependem
> de quantidade de secao continuam valendo e foram re-medidas por fora: **0** recursos externos,
> **11 `href` em `<a>` (10 distintas)** + 1 canonical, os dois selos com 5,13:1 e 5,47:1 e a ancora
> `#virtual-tracker` viva no destino. Altura do documento, arvore de 211 nos e as seis capturas sao
> da pagina antiga e **precisam de captura nova** antes de qualquer frase sobre como a loja ficou; a
> roda da marca nova em pixel esta na V-46.

| O que foi medido | Resultado no navegador |
|---|---|
| Carga | `readyState = complete`, titulo correto, `lang="pt-BR"`, altura do documento 10.447 px |
| Secoes | 10 `<section>` com id, incluindo a nova `#cso`; 1 `h1` e 10 `h2` |
| Recursos externos | `performance.getEntriesByType('resource')` = **0**; `document.styleSheets` sem nenhuma folha externa; `document.fonts` = 0; nenhuma imagem fora; 0 tag `<script>` |
| Links de saida | 11 `href` em `<a>` (10 distintas) + 1 `rel=canonical` que o navegador nao baixa |
| Selos de status | texto computado `rgb(46,125,50)` e `rgb(95,107,116)` sobre `rgb(255,255,255)`: **5,13:1** e **5,47:1** (mesmos numeros da formula da secao 12.5); a borda da pilula e `rgb(220,215,203)` = **1,44:1**, decorativa |
| Acessibilidade | arvore com 211 nos; os glifos ●/○ dos selos estao `aria-hidden="true"` e a arvore devolve so as palavras; a FAQ nova aparece como `DisclosureTriangle ... expandable focusable`; link "Ir para o conteudo" presente |
| Interacao real (clique, nao script) | clique no indice levou a `location.hash = "#cso"` com a secao no topo; clique na FAQ nova abriu a resposta (`open = true`) |
| Media queries parseadas | `(min-width: 640px) => .dupla`, `(min-width: 700px) => .semaforo`, `(min-width: 640px) => .cso`, `(prefers-reduced-motion: no-preference) => .onda { animation ... }`, `print => 5 regras` |
| Animacao | um unico elemento animado na pagina inteira: `.onda` (o arco do retorno) |

Capturas gravadas em `out\validacao\2026-11-28\` (pasta barrada pelo `.gitignore`: as imagens ficam
nesta maquina, nao no repositorio; versionar e pedido proprio do dono):

| Arquivo | Pixels | SHA-256 (16 primeiros) |
|---|---|---|
| `pagina-inteira-463px.png` | 512 x 11.910 | `74c5a5efa9cdb509` |
| `secao-cso-463px.png` | 512 x 1.801 | `1d0929abf012fedf` |
| `secao-estado-463px.png` | 512 x 848 | `ada34e1fbfa4aafb` |
| `bloco-central-downloads-463px.png` | 512 x 405 | `97e9b5a94026fb3a` |
| `faq-cso-aberta-463px.png` | 512 x 439 | `28fe0ac960ca7dae` |
| `topo-marca-463px.png` | 512 x 662 | `13c4325e8c0dae9f` |

Um achado da impressao, declarado e nao escondido: a regra `print` pinta de preto as bordas de
`.cartao, .estado, .etapa, .regras, details, pre` — e os selos novos (`.selo-status`) **nao estao
nessa lista**. No papel, a pilula de status perde o contorno (fica em `1,44:1` sobre branco) e o
texto continua na cor da tela. Nao ha perda de informacao, porque o status vai na palavra e a palavra
imprime legivel; e um defeito de acabamento. O contorno e de uma linha nos CSS, e a prova de que
mexeu e reimprimir a pagina em PDF. Ficou na V-46 junto do que o painel estreito nao alcancou.

## 13. Loja open-source do `.apk`

"Loja open-source" aqui tem quatro obrigacoes, e cada uma tem prova ou esta
declarada como ausente:

1. **da para compilar e provar sem celular** — os seis instrumentos da secao 4;
2. **da para saber o que o pacote e** — nome versionado, licenca, permissoes
   (permissoes ainda nao: o manifesto nasce na onda 4);
3. **da para conferir que o arquivo e aquele** — SHA-256 + impressao digital do
   certificado publicados juntos do primeiro pacote;
4. **nada e prometido antes de existir** — nem botao, nem manifesto de favor.

### 13.1 Superficies escritas hoje

| Arquivo | Papel | Prova |
|---|---|---|
| `LICENSE` | GPL-2.0-only, copyright 2026 Cara Core Informatica | texto integral oficial da GNU GPL v2.0, sem corte |
| `README.md` | leitura de loja (o que e, o semaforo, a dupla, LGPD, o que nao existe) | licenca dita aqui; sem numero inventado |
| `BUILD.md` | metade tecnica: pre-requisitos, 4 instrumentos, licenca, assinatura, distribuicao, publicacao, convencoes | cada comando da tabela foi executado hoje nesta maquina |
| `dist/README.md` | contrato do artefato: nomes, formato do manifesto, como conferir em 3 sistemas | cadeia provada com arquivo real (13.4) |
| `.gitignore` | guardas de segredo, bancada, build e binario | prova em repositorio descartavel (13.5) |
| `ferramentas/gera-checksums.ps1` | soma SHA-256 dos baixaveis | executado hoje: `[ok]` / `[NADA]` |

### 13.2 Licenca escolhida, datada e reversivel

**GPL-2.0-only** (13/12/2026). Motivo: e o padrao de protecao do kernel Linux --
o texto integral oficial no `LICENSE` e o cabecalho SPDX
`SPDX-License-Identifier: GPL-2.0-only` no topo de cada arquivo-fonte deixam a
autoria e as obrigacoes de redistribuicao explicitas. A licenca anterior **MIT**
(28/11/2026) valeu ate a troca e continua valendo para quem baixou os pacotes
publicados antes dela; o que for distribuido a partir de 13/12/2026 segue a
GPL-2.0-only. A troca toca cinco superficies: `LICENSE`, a secao "Licenca" do
`README.md`, o rodape de `docs/index.html`, a secao 5 do `BUILD.md` e o catalogo
de suporte da casa (este ultimo ainda nao existe, entao a contagem hoje e 5 de 5).
> **A condicao se encerrou em 29--30/11/2026:** ha duas releases no ar (`v1.0.0`, `v1.0.1`), entao a
> reversibilidade simples nao existe mais. A troca para GPL-2.0-only veio em 13/12/2026 como decisao
> nova com data, nao revisao de rascunho, e os rodapes de `docs/index.html` e `docs/tecnico.html`
> foram atualizados para GPL-2.0-only em 13/12/2026.

### 13.3 Contrato do artefato, e por que o binario nao entra no repo

`dist/` guarda **o contrato**, nao o pacote:

- `caracore-eco-<versao>.apk` — nome do arquivo quando existir;
- `SHA256SUMS.txt` — uma linha por baixavel: 64 caracteres, dois espacos, nome,
  LF, UTF-8 sem BOM (formato do `sha256sum -c`, para o manifesto valer nos dois
  sistemas);
- `CERT-FINGERPRINT.txt` — impressao digital SHA-256 do certificado;
- `README.md` — o contrato.

O `.apk` mora na **release**, nao no git: binario em repositorio cresce para
sempre, e a casa ja separa codigo (repo de produto) de pacote (linhas
`*-releases`). A distribicao pelo Pages (`docs/downloads/*.apk`) fica como
alternativa nao escolhida: um binario de dezenas de MB servido de pagina
estatica e o pior dos dois mundos. Registrar o contrario hoje seria hipoteca.

### 13.4 Cadeia de conferencia provada com arquivo real

Sem APK do Eco, a cadeia foi provada (28/11/2026) contra um pacote Android real
e assinado de outra linha da casa, lido **sem mover e sem modificar**:

```
certutil -hashfile <apk> SHA256   -> 4fe511ad...459fc2c3
Get-FileHash -Algorithm SHA256    -> 4fe511ad...459fc2c3   (bate, caractere a caractere)
sha256sum -c SHA256SUMS.txt       -> OK (exit 0)
apksigner verify --print-certs    -> Signer #1 certificate SHA-256 digest: 27ffb666...50c97c90
                                     CN = Android Debug
```

Tres coisas que a medicao ensinou - e cada uma corrigiu o texto que eu tinha
escrito antes de medir:

- **o certificado denuncia pacote de bancada**: `CN=Android Debug` esta na saida
  antes de instalar qualquer coisa. E por isso que `CERT-FINGERPRINT.txt` nasce
  junto do primeiro `.apk`, nao depois.
- **`apkanalyzer apk signature --print-certs` nao existe** na versao instalada
  (respondeu `Verb must be one of: summary, file-size, download-size, features,
  compare`). O instrumento da linha e `apksigner.bat`, que **nao esta no PATH**:
  a doc precisa do caminho completo, e nao do nome solto que eu tinha escrito.
- **um fixture de mentira prova o formato, nao o conteudo**: a soma do Eco ainda
  nao foi feita sobre um `.apk` do Eco. O que esta provado e a ferramenta e o
  formato do manifesto.

E o defeito real que a primeira execucao do `gera-checksums.ps1` mostrou antes
de qualquer documento ser fechado: a versao inicial somava **qualquer** arquivo
da pasta e gerou um `dist/SHA256SUMS.txt` cujo unico conteudo era o proprio
`README.md` — um manifesto dizendo "ha algo para baixar" quando nao ha. Foi
apagado, a regra passou a `*.apk` com padrao ajustavel, e os dois caminhos foram
re-medidos: `[ok] 1 arquivo(s)` no fixture e `[NADA]` com exit 1 em `dist/`.

### 13.5 Guarda do `.gitignore` provada

Montado um repositorio descartavel **fora** deste projeto, com este `.gitignore`
e arquivos de nome-armadilha (`dist/caracore-eco-1.0.0.apk`,
`android/secrets/gaspar-release.jks`, `keystore.properties`,
`local.properties`, `out/x.class`, `ferramentas/out/prova.db`, `.log`):

- entrariam no commit: `.gitignore`, `README.md`, `BUILD.md`, `LICENSE`,
  `docs/CNAME`, `docs/index.html`, `dist/README.md`, `dist/SHA256SUMS.txt`,
  `dist/CERT-FINGERPRINT.txt`;
- ficaram barrados: o `.apk`, a `.jks` dentro de `secrets/`, os dois
  `.properties`, `out/` e `ferramentas/out/`.

Ou seja: nem binario, nem chave, nem lixo de bancada escapa. A prova foi feita num repo espelho,
quando este ainda nao tinha `.git`; no primeiro commit deste repo o `git add --dry-run -A` repetiu o
resultado no arquivo de verdade — 50 nomes listados, zero coincidencias (secao 15, item 8; V-47).

### 13.6 Instrumento novo, dois defeitos cacados na primeira rodada

`ferramentas\rodar-testes-unitarios.bat` existe porque o `BUILD.md` so pode
oferecer um comando que roda na maquina de quem le — e o JUnit era rodado por
comando manual meu, que nao e instrumento de ninguem. Ele descobriu as classes
`*Test.java` no disco (sem lista escrita a mao) e usou as jars do cache local do
Maven. Na primeira execucao ele mesmo estava errado duas vezes:

1. `dir /b /s` devolve caminho absoluto, e o nome da classe nasceu como
   `D:.onedrive.dev.caracore-eco.br.com...Test` — 2 falhas de
   `ClassNotFoundException`. Corrigido cortando a raiz real apos o `pushd`.
2. Pior: o script imprimia `PORTAO VERMELHO` e **sairia com 0**, porque o
   `endlocal` vinha antes de `exit /b %CODIGO%` e a variavel ja nao existia. Um
   portao verde mentindo sobre uma cartilha vermelha e exatamente a familia de
   defeito contra a qual a secao 10 existe. Corrigido, e a saida naquela rodada era
   `OK (21 tests)` / exit 0, com o caminho de falha re-medido em vermelho / exit 1.
   **Superada a cada rodada, de proposito:** a cartilha anda com o dominio, entao o total nao
   fica escrito aqui. A linha viva desta conta esta na tabela da secao 4 deste documento; os
   casos de resiliencia que a compoem estao descritos em `docs/02` secao 4.7 e provados pelas
   caixas V-63..V-68 da secao 14.

### 13.7 O que a loja ainda nao tem (e por que nao foi feito "para preencher")

- **Catalogo de app** (o `metadata/br.com.caracore.eco.yml` no formato de
  catalogos abertos): adiado ate a escolha do **canal de distribuicao** (secao 16, item 9 —
  nao confundir com o *canal de atualizacao*, que e o anuncio assinado em `docs/01`). Escrever
  um arquivo que ninguem le hoje so criaria a obrigacao de mante-lo igual a
  outras cinco superficies.
- **CHANGELOG e versionamento**: nascem com a primeira etiqueta; nao se inventa
  numero de versao antes do primeiro pacote (a casa tem a regra "proxima versao"
  sem numero).
- **Pagina de download**: so com arquivo medido (nome, tamanho, soma).
- **Chave de liberacao do Eco**: nao existe (conferido nas pastas de chave da
  casa, que tem a do Gaspar e nada do Eco). Criar e guardar e decisao e ato do
  dono.

### 13.8 O canal de atualizacao (docs/01) e o que a loja continua sem prometer

A onda do canal escreveu especificacao, codigo e instrumento:
[`docs/01-canal-de-atualizacao-gateway.md`](01-canal-de-atualizacao-gateway.md),
`android/src/main/java/br/com/caracore/eco/atualizacao/` (9 arquivos) e
`ferramentas\validar-canal-atualizacao.bat` (`verificacoes: 94 | falhas: 0` → `PORTAO VERDE`,
medido 28/11/2026 nesta onda; recontado nas ondas seguintes — ver o marcador abaixo).

> **Superado em 28/11/2026, na onda seguinte (secao 13.9):** os 9 arquivos viraram 10 com a entrada
> de `FichaDaLoja.java`, e o paragrafo abaixo que declara `docs/index.html` e `dist/README.md`
> intactos valeu apenas enquanto aquela onda durou — a onda da distribuicao tocou os dois. Os
> numeros de instrumento tambem mudaram: o total era 94 na saida original do canal, passou a 120 com a
> sessao 10 e a **132** com a sessao 11 (onda do convite, secao 13.12). O que continua valido e o
> contrato e as guardas, nao a contagem.

O que isso **muda** nas superficies escritas aqui e em `dist/README.md`: nada. O contrato da loja
(nomes, `SHA256SUMS.txt`, `CERT-FINGERPRINT.txt`, como conferir no desktop) continua valido e e a
mesma soma que o app passa a conferir sozinho antes de oferecer instalar. O que isso **nao** muda:

- o `README.md` da loja **nao** ganhou nenhuma dessas palavras: a contagem medida em 28/11/2026 de
  `Ed25519`, `latest.json`, `apkUrl`, `FileProvider`, `manifesto`, `SHA-256` e `instalador` no
  `README.md` e **zero** ocorrencias. A pagina `docs/index.html` nao teve **nenhuma linha tocada**
  nesta onda (`git status` dela limpo, medido tambem para `dist/README.md`): o que ela ja tem —
  `SHA-256` em 2 linhas e `instalador` em 1, na secao de quem baixa o pacote por fora — e outro
  assunto e continua valido;
- **nenhuma superficie diz que o canal esta aberto**, porque ele nao esta: nao ha chave do Eco, nao
  ha `latest.json` publicado, nao ha `.apk`. O codigo de hoje recusa o canal por construcao
  (`CHAVE_PUBLICA_BASE64 = ""`), e a V-54 prova essa recusa;
  > **So a terceira clausula dessa frase era da onda:** em 30/11/2026 ha `.apk` assinado em `dist/` e
  > nas releases `v1.0.0` e `v1.0.1` (secao 13.28). As duas primeiras continuam verdadeiras e a recusa
  > por construcao segue de pe — pacote publicado no GitHub **nao** abre o canal, que depende da chave
  > publica no app e do manifesto assinado no gateway.
- a vitrine nao promete atualizacao automatica: o que existe e o anuncio conferido e a oferta de
  instalar, com a decisao na mao de quem esta na frente do aparelho.

### 13.9 Duas portas, um arquivo: o que a onda da distribuicao mudou

A onda anterior deixou o contrato do canal escrito e conferido, mas o endereco da loja ainda era uma
string repetida em tres lugares (o manifesto, a pagina e o contrato de `dist/`). Esta onda tirou a
repeticao do caminho critico e deu a cada palavra um dono:

- **`atualizacao/FichaDaLoja.java`** (o decimo arquivo do pacote, criado nesta onda) e o unico dono
  do host (`download.caracore.com.br`), do caminho (`/eco/`), do prefixo e sufixo do pacote
  (`caracore-eco-` + `<versao>` + `.apk`), do limite do `versionName` (40 caracteres) e dos nomes dos
  dois arquivos que acompanham o baixavel (`SHA256SUMS.txt`, `CERT-FINGERPRINT.txt`). Ele **nao** e a
  lista de hosts permitidos, **nao** abre rede e **nao** e dono de pasta privada — isso esta escrito
  no javadoc dele para que ninguem confunda as duas coisas.
- **`ManifestoEco`** passou a ler o host da loja **dele** (nao de uma lista sua) e, quando o anuncio
  vem do servidor da casa, chama `ancorarNaLoja`: o `apkUrl` tem de ser exatamente o arquivo canonico
  da versao que o proprio manifesto anuncia. Diferiu, recusa com o campo `apkUrl` na frase. A guarda
  tem dente porque um arquivo plantado no servidor certo, com soma e tamanho honestos sobre o
  arquivo plantado, passaria em todas as outras checagens — a assinatura nao cobre identidade de nome,
  cobre apenas o que o atacante escreveu.
- **`ConferenciaDePacote`** trocou dois literais `"SHA256SUMS.txt"` pela mesma constante. **Mudanca
  inerte**: o valor e identico, e declarada aqui porque mexer em arquivo de lote sem dizer e o jeito
  de fazer uma prova antiga virar duvida.
- **O instrumento** ganhou a sessao 10 (`lojaEGateway`), com **26** assercoes, e o total do canal
  passou de 94 para **120** (`verificacoes: 120 | falhas: 0` → `PORTAO VERDE`, exit 0, medido
  28/11/2026 nesta maquina com `ferramentas\validar-canal-atualizacao.bat`). O rodape de recusas
  nomeadas foi recontado: `pacotes escritos na pasta de prova: 6 | recusas com motivo nomeado: 29`
  (era 26; as 3 novas sao as recusas de `apkUrl` da ancora). A sessao 3 nao mudou: continua
  `com campo: 22, sem campo: 3`.
- **A vitrine** (`docs/index.html`) ganhou a sessao `#distribuicao` com a ficha padronizada de seis
  campos (versao, tamanho, soma SHA-256, impressao digital do certificado, publicado em, como
  instalar), o passo a passo de instalacao em quatro etapas, os comandos de conferencia e um
  paragrafo de privacidade. Os campos que ainda nao existem dizem **"— nao publicado"**, e a sessao
  inteira carrega `data-estado="sem-pacote"` — marcador que a pessoa nao ve e o instrumento le. O que
  estava em `#aberto` foi **realocado**, nao apagado: os comandos de `certutil`/`sha256sum` e a
  medida de que a Central de downloads da casa ainda nao lista o Eco continuam na pagina, agora dentro
  de `#distribuicao`.
- **`dist/README.md`** passou a declarar as duas portas e a ficha, com a regra da ancora e o motivo
  de haver **uma** chave de liberacao por linha (e ela que faz instalar por cima manter as unidades do
  lojista).

Como a onda mexeu no que a pagina **promete**, a promessa virou assercao lida da arvore: a sessao 10
abre `docs/index.html` e `dist/README.md` e confere o host canonico, o caminho `/eco/`, os seis
`data-campo`, a ausencia de carga externa e — enquanto `dist/` tem **0** pacote — a ausencia de
qualquer link terminando em `.apk`. Um botao de download antecipado deixa de ser detalhe visual e
passa a ser `PORTAO VERMELHO`.

Medida no navegador (28/11/2026, `file:///D:/onedrive/dev/caracore-eco/docs/index.html`, carga
completa): `performance.getEntriesByType('resource')` devolve **0** entradas; `0` elementos
`<script>`; `0` imagens; `0` formularios, campos de entrada ou botoes; `0` links de ancora que
terminem em `.apk`; **1** elemento `<link>` — o `rel="canonical"` para `https://eco.caracore.com.br/`,
que e uma declaracao de endereco, nao um download. O unico `<link>` da pagina e tambem o motivo de a
contagem de recursos permanecer zero: navegador nenhum busca canonical.

O render tambem foi visto, e nao so contado: a captura desta roda e um PNG de **512 x 439** pixels
medidos no proprio arquivo (32.205 bytes, SHA-256
`f1111a372af7f758f873aacbfb66b61f17383fd1bb57c96b4a8a67560b32d1be`), guardado em
`out\validacao\2026-11-28\vitrine-distribuicao.png` — pasta que o `.gitignore` barra, entao o
comprovante fica na maquina e nao sobe com o lote. Na pagina aberta, a sessao `#distribuicao` mede
**3507 px** de altura, os seis campos da ficha aparecem com o valor **"— nao publicado"** e o item
**"Onde baixar"** esta no indice do topo. O que **nao** foi medido nesta roda: a largura em CSS do
painel (a chamada que devia ler `innerWidth` expirou antes de responder) e tudo o que cai fora de uma
janela estreita — as duas colunas em tela larga, o PDF de impressao e o leitor de tela continuam na
V-46 e nao passam por esta captura.

O que a onda **nao** toca: nenhum outro repositorio, nenhuma configuracao de servidor, nenhuma chave,
nenhuma etiqueta, nenhum release, nenhum `.apk`, e nada foi enviado para o remoto (`git status` na
secao 17 mostra a arvore inteira do lote).

### 13.10 A onda do cliente de consulta: o canal passou a ter transporte, e o local-first continuou

Medida em 28/11/2026, arvore desta data, nada versionado alem do que ja estava (`HEAD` ainda em
`898546d`).

O que existia antes desta onda e o que faltava: o pacote `atualizacao/` ja tinha endereco (`PlanejadorDeCanal`),
envelope e assinatura (`VerificadorDeCanal`, `ChaveDoCanal`), schema (`ManifestoEco`, `LeitorJson`),
conferencia do pacote (`ConferenciaDePacote`) e cadencia — e nenhum codigo pedia o manifesto pela
rede. Os tres arquivos novos fecham exatamente esse vao:

| Arquivo | O que passa a existir | Onde a regra e conferida |
|---|---|---|
| `ClienteDeCanal.java` | o unico `openConnection` do `src/main` (medido: 1 linha, 1 arquivo); prazos de 4 s (conexao) e 6 s (leitura); nenhum erro de transporte sai da chamada | `ClienteDeCanalTest`, 23 casos |
| `CacheDoCanal.java` | a ultima resposta **conferida** guardada como bytes crus, na pasta privada; gravar que falha nao interrompe nada; arquivo trocado a mao recusa na re-conferencia | casos do cache (grava, assume, recusa, nao toca em recusa) |
| `ResultadoDaConferencia.java` | os cinco campos pedidos pelo produto (versao, `versionCode`, URL oficial, `sha256`, status da assinatura) com sentinela `-1` em vez de zero, e a frase de tela | `paraExibir()` / `avisoDeAssinatura()` conferidos caso a caso |

O contrato com `api.caracore.com.br` foi **medido na rua** antes de escrito (docs/01 secao 3.1): o
caminho do Eco devolve `404` com `not_found` — o anuncio nao existe, e o app agora nomeia isso em
vez de presumir. Nenhuma prova deste repo chama o gateway: a cartilha sobe um `HttpServer` em
127.0.0.1, porque um duble de transporte nao reproduz timeout, conexao recusada nem corpo cortado.

Placar da onda (reexecutado na arvore congelada, e nao copiado da rodada anterior). Linha das
14:25 de 28/11, superada as 14:53 pela onda da faixa — ver secao 13.11:

| Instrumento | Medido |
|---|---|
| `rodar-testes-unitarios.bat` | `OK (66 tests)` → `PORTAO VERDE` (43 de `dominio/` + 23 do canal; 13+22+8+23 conferidos por `grep -c @Test`) |
| `validar-canal-atualizacao.bat` | `verificacoes: 120 \| falhas: 0` → `PORTAO VERDE` |
| `compilar-e-rodar-bancada.bat` | `66 \| 0` → `PORTAO VERDE` |
| `validar-esquema.bat` | 26 provas → `PORTAO VERDE` |
| `validar-camada-dados.bat` | **`58 \| 7` → `PORTAO VERMELHO`** (onda 3, anterior e fora desta onda) |
| `gera-checksums.ps1` | `[NADA]`, saida 1 — por desenho: nao ha `.apk` |

Morderancia provada por tres mutacoes temporarias no codigo do cliente, cada uma com o arquivo
restaurado ao byte depois (M1 tirar o 404 do mapeamento → 3 casos vermelhos; M2 voltar a heuristica
frouxa de "tem campo entao conferiu" → 2; M3 deixar a memoria engolir recusa → 5, entre eles o caso
que da nome ao risco desta onda). O M2 achou um defeito **de producao**, nao de teste, e ele esta
escrito na secao 14 do docs/01.

O que esta onda **mudou nas superficies escritas** (e por isso o paragrafo da secao 13.8 sobre
`docs/index.html` intocado agora so vale para aquela onda): a vitrine ganhou uma frase na secao de
privacidade do caminho de atualizacao, dizendo que na falta de rede o aparelho mostra o ultimo
numero assinado que ja esta guardado — e os dois instrumentos do canal perderam a frase "quem busca
o manifesto e a camada do celular", que deixou de ser verdade. `README.md` da loja e
`dist/README.md` nao foram tocados. Continua valido, e continua sendo o portao: **nenhuma superficie
diz que o canal esta aberto**, porque nao ha chave do Eco, nao ha `latest.json` publicado e nao ha
`.apk`; `CHAVE_PUBLICA_BASE64 = ""` recusa com nome antes de abrir soquete, e agora ha inclusive um
caso de cartilha travando essa recusa sem rede nenhuma.

### 13.11 A onda do aviso de novidade: a decisao da tela passou a ter dono, e o pixel continua no aparelho

Pediram a ligacao do verificador de versao **a interface do APK**. Medido antes de escrever, o
pedido esbarrava em duas premissas que nao existem neste repo: nao ha `res/layout`, nao ha Activity,
nao ha `strings.xml`, nao ha `AndroidManifest.xml`, nao ha projeto Gradle — os pacotes `ui/` e
`comum/` tem **zero arquivos**, e `android/src/main/res/values`, `res/layout`, `res/xml` e
`res/mipmap-anydpi-v26` tambem (contados, nao lembrados). *(Estado daquele momento: a casca Android de
29/11, secao 13.24, escreveu o manifesto, o Gradle e o `strings.xml`, e a `Activity` lancavel nasceu em
`aparelho/`, nao em `ui/`.)* E nao ha build de APK: o mais perto de uma
verificacao do lado Android que roda aqui e o passo `[2/3]` do portao do canal, que compila `aparelho\`
contra o `android.jar` do SDK (android-27/33/35/36 na maquina) com as classes do framework como
esqueleto. Entao a onda fez a metade provavel e nomeou a outra:

- **`atualizacao/AvisoDeNovidade.java`** — a decisao, em Java puro, sem `View`, sem `Intent`, sem `R`.
  Tres tipos (`NADA`, `NOVIDADE`, `NOVIDADE_ACIMA_DO_MINIMO`) e as tres regras que doem: faixa so com
  novidade **conferida** (recusa e ausencia nunca viram popup, porque o eco funciona sem internet e
  aviso a cada consulta perdida ensinaria o lojista a fechar janela sem ler); acao so com anuncio
  assinado, e o endereco que ela abre e o `apkUrl` assinado **copiado sem tocar**; `eModal()` devolve
  `false` por construcao. O texto da faixa, o rotulo do botao, o resumo de integridade, a linha do
  painel e a frase do pacote baixado sao daqui, e por isso sao testaveis sem aparelho.
- **`aparelho/FaixaDeAviso.java`** — a traducao mecanica (`TextView`/`View`/`GONE`, `Intent` +
  `ACTION_VIEW` no endereco assinado, rodape da marca). Nao decide nada e e visto apenas compilando.
- **`atualizacao/AvisoDeNovidadeTest.java`** — 32 casos, **zero soquete**: montam
  `ResultadoDaConferencia` com manifesto assinado de verdade (chave descartavel da bancada) e
  pinam palavra por palavra o que a tela pode escrever, inclusive as duas guardas de integridade:
  `host` fora da lista da casa recusa antes de virar aviso, e um `PacoteValidado` conferido contra
  **outro** anuncio nunca vira "pode instalar".

Defeito real de producao achado pela cartilha e corrigido na onda: `linhaDoPainel()` devolvia o
titulo da faixa quando havia faixa, entao no caso da memoria conferida sumia o "o canal nao
respondeu agora" — a unica marca de que quem falou foi o cache. O painel passou a ser sempre
`paraExibir() + " | " + motivo`. Esta em docs/01 secao 14.

Placar da onda (arvore congelada em 33 arquivos, `sha256sum -c` 33/33 `OK` no fim das corridas;
`out\gate-2026-11-28-c\`):

| Instrumento | Medido 28/11/2026 |
|---|---|
| `rodar-testes-unitarios.bat` | `OK (98 tests)` → `PORTAO VERDE` (43 de `dominio/` + 23 do canal + 32 da faixa; 13+22+8+23+32 conferidos por `grep -c @Test`). `Time: 18,114` na primeira passagem, `Time: 7,916` na repeticao |
| `validar-canal-atualizacao.bat` | `verificacoes: 120 \| falhas: 0` → `PORTAO VERDE`, e o `[2/3]` compilou os **tres** arquivos de `aparelho\` (`FaixaDeAviso.class` + `FaixaDeAviso$1.class` gravados as 14:55:43, depois do ultimo toque no fonte, 14:42:49) |
| `compilar-e-rodar-bancada.bat` | `66 \| 0` → `PORTAO VERDE` (inalterado: a faixa nao toca o motor) |
| `validar-esquema.bat` | 26 provas → `PORTAO VERDE` |
| `validar-camada-dados.bat` | **`58 \| 7` → `PORTAO VERMELHO`** — onda 3, anterior e fora desta onda |
| `gera-checksums.ps1` | `[NADA]`, saida 1 — por desenho: nao ha `.apk` |

O local-first saiu da onda conferido de proposito, nao por sorte: `openConnection` continua sendo
**1 linha em 1 arquivo** em todo `src/main` (o `ClienteDeCanal`), e a cartilha da faixa nao importa
`java.net` — se o aviso dependesse de rede, ele nao teria como ser escrito sem soquete.

O que esta onda **nao** mudou nas superficies: `README.md` da loja, `dist/README.md` e
`docs/index.html`. A vitrine ficou como esta por decisao, nao por esquecimento — a regra da casa e
que nenhuma superficie prometa uma tela que nao existe, e as frases que ja estao la sao
condicionais ("quando o app avisa que ha uma versao nova, o endereco que ele consulta e assinado
pela casa") e continuam verdadeiras sobre a decisao escrita aqui. Nada foi commitado, nada foi
enviado, nenhuma etiqueta foi criada.

**Marcador de superacao (28/11/2026, onda do convite — secao 13.12):** a frase "os pacotes `ui/` e
`comum/` tem **zero arquivos**" valeu na arvore das 14:53 e nao vale mais na arvore da noite:
`comum/` tem **3** arquivos e `aparelho/` passou de tres para **quatro**. O placar desta secao
(`OK (98 tests)`, `120 verificacoes`) e o da rodada das 14:53; a corrida reexecutada na onda do
convite marcou `OK (142 tests)` e `132 verificacoes`. O que continua valido, reconfirmando na
arvore nova: `ui/` e os quatro diretorios de `res/` seguem em **0** arquivos, nao ha `AndroidManifest.xml`,
nao ha Gradle, e nenhum pixel de widget e medido nesta bancada. (**Superado na mesma tarde de 29/11 pela
casca Android da secao 13.24:** ha `AndroidManifest.xml`, ha Gradle, ha `strings.xml` com 2 rotulos e ha
uma `Activity` lancavel em `aparelho/`. `ui/` continua em **0**, `res/layout`/`res/xml`/`res/mipmap-*`
continua em **0**, e o pixel continua sem medicao nenhuma.) (**Vencida em 29/11 as 17:32 pela onda do
icone do lancador, `BUILD.md` secao 10.8:** `res/mipmap-*` nao esta mais em **0** -- sao **10** PNG em
cinco densidades, do mascote da casa, e o `<application>` passou a ter `android:icon` e
`android:roundIcon`; `res/` inteiro passou de 1 para **11** arquivos. `ui/`, `res/layout`, `res/xml` e
`res/mipmap-anydpi-v26` continuam em **0**, e o pixel de widget continua sem medicao nenhuma: a onda
provou o recurso empacotado dentro do APK, nao o desenho na tela do celular.)

### 13.12 A onda do convite: o que a tela pode escrever sobre o Eco e sobre a linha CSO

O pedido desta vez foi um componente de CTA "visualmente limpo, discreto e nao
intrusivo" **dentro da aplicacao local**, apresentando o que o app permite e
divulgando a linha CSO (Frotas no ar; Transportes "com lancamento final em
08/11/2028"), com acao para abrir o endereco oficial, recolhimento do cartao e
resiliencia sem internet.

Medido antes de escrever, o pedido tinha duas premissas que este repo nao tem, e uma
que ele nao pode aceitar como veio:

- **nao ha tela**: `ui/` tem 0 arquivos, os quatro `res/` tambem, nao ha
  `AndroidManifest.xml` nem Gradle, e `ANDROID_HOME` esta vazio (o `android.jar` de
  `android-36` existe e e o que o passo `[2/3]` usa). Entao "dentro da aplicacao" e
  metade provavel em Java puro + widget que so compila — o mesmo desenho das duas
  ondas anteriores, nao um atalho;
- **"lancamento final em 08/11/2028" nao e o que a pagina do CSO escreve**. A
  superficie publicada diz `Em desenvolvimento` com alvo `08/11/2028` e acrescenta
  que a data nao libera a entrega sozinha (secao 12.8, decisao do dono de 28/11 de
  seguir a superficie, nao o vocabulario interno). O cartao seguiu a pagina, e a
  divergencia virou **recusa asserida**: `Release Candidate` e `lancamento final`
  (com ou sem acento) estao ausentes das duas superficies, provado na cartilha e na
  sessao 11 do portao do canal. Se o dono preferir o termo interno, a troca e de
  duas linhas mais as assercoes, nao de uma decisao desta onda;
- **o cartao nao pode prometer o que o instrumento recusa**: enquanto
  `validar-camada-dados.bat` estivesse em 58/7, nenhuma linha do cartao falaria de
  historico persistido — a condicao deixou de existir em 29/11/2026 (`81 / 0` de manha, `96 / 0` na
  tarde do mesmo dia, secao 13.22), e ainda
  assim nenhuma linha nova foi escrita: o cartao segue prometendo so o painel
  operacional ja medido na bancada (fluxo e presenca sem internet, residencia contra o limite do
  turno, painel de quatro cores) mais a limitacao do aparelho bloqueado/standby.

O que entrou em codigo, com tamanho medido:

| Arquivo | Linhas | Dono de que |
|---|---|---|
| `comum/MarcaCaraCore.java` | 69 | as palavras da marca: razao social, produto, nome da linha e os dois nomes longos de gestao. O literal citado agora existe em **exatamente 1** arquivo de `src/main` |
| `comum/RecusaConvite.java` | 42 | a recusa com campo nomeado, espelhando `RecusaCanal` |
| `comum/ConviteDaCasa.java` | 419 | o que o cartao pode escrever, em que estado, com que endereco e com que log |
| `aparelho/CartaoDeConvite.java` | 231 | traducao mecanica para `TextView`/`View` + `ACTION_VIEW`, e o aviso de "sem navegador" |
| `comum/ConviteDaCasaTest.java` | 503 | **44 casos**, zero soquete, zero `View` |

Tocados sem mudar de comportamento: `AvisoDeNovidade` e `FaixaDeAviso` passaram a
copiar a marca de `MarcaCaraCore` (a frase assinada continua asserida literalmente
em `AvisoDeNovidadeTest`, que nao foi editado), e os tres instrumentos que globam
fonte (`rodar-testes-unitarios.bat`, `validar-canal-atualizacao.bat`,
`validar-camada-dados.bat`) passaram a listar `comum\`. O instrumento do canal
ganhou a **sessao 11** (metodo `cartaoEsuperficiePublica()`, 12 assercoes) e o
rodape com a nota `k`.

**Defeito que a propria onda abriu e fechou:** `validar-camada-dados.bat` compila
`ferramentas\*.java` inteiro, entao ao importar `ConviteDaCasa` no instrumento do
canal ele parou no `[1/3]` com 37 erros `cannot find symbol` — o portao da camada
nem chegava a medir o banco. Corrigido na rodada (anexo 9.1 de docs/02), e o
instrumento voltou a marcar 58/7, as mesmas 7 causas de antes, nenhuma nova.

Placar da onda (arvore congelada com `git status --porcelain -uall`: **44 arquivos**,
`sha256sum -c` **44/44 OK** depois das corridas; logs em `ferramentas\out\gate-f\`):

| Instrumento | Medido 28/11/2026 |
|---|---|
| `rodar-testes-unitarios.bat` | `OK (142 tests)` → `PORTAO VERDE`; saida 0. Duas corridas do mesmo conjunto: `Time: 7,762` e `Time: 7,36`. Contagem conferida por `grep -c @Test`: 13+22+8+23+32+44 = 142 |
| `validar-canal-atualizacao.bat` | `verificacoes: 132 \| falhas: 0` → `PORTAO VERDE`; saida 0; `[2/3]` compilou os **quatro** arquivos de `aparelho\` contra `android-36`; rodape `6 pacotes \| 29 recusas nomeadas` + nota `k` |
| `compilar-e-rodar-bancada.bat` | `66 \| 0` → `PORTAO VERDE`; saida 0 (a onda nao toca o motor) |
| `validar-esquema.bat` | 26 provas → `PORTAO VERDE`; saida 0 |
| `validar-camada-dados.bat` | **`58 \| 7` → `PORTAO VERMELHO`**; saida 1 — onda 3, anterior a esta, com o compile consertado nesta |
| `gera-checksums.ps1` | `[NADA]`, saida 1 — por desenho: nao ha `.apk` |

As guardas tem mordida medida, por mutacao na arvore e restauracao depois: trocar
`estadoInicial()` para `ABERTO`, o `80 %` da legenda para `85 %`, a data-alvo para
`08/11/2029` ou `eModal()` para `true` deixou **exatamente 4** testes vermelhos, um
por guarda (`oCartaoAbreRecolhidoParaNaoEmpurrarOPainel`,
`osLimiaresDaLegendaSaoOsDoDominio`, `oSeloDoTransportesTemODiaAlvoSemPrometerEntrega`,
`oCartaoNuncaEModal`). Com a data mutada, o portao do canal fechou a sessao 11 com
`[FALHA] a data-alvo 08/11/2028 esta escrita nas duas superficies` e saida
`PORTAO VERMELHO` — a consistencia entre cartao e vitrine e portao, nao
coincidencia. O fonte voltou byte a byte (`sha256` `339d18ac…`, conferido com
`sha256sum -c`).

O local-first continuou conferido por medida, nao por assertiva: os imports de
`comum\` sao **so** `java.util` (0 de `java.net`, 0 de `android`, 0 de outros
pacotes do produto), `openConnection` segue em **1** linha no `src/main` inteiro,
`^import android` fora de `aparelho/` segue vazio, e as quatro promessas do cartao
(`eModal`, `requerInternet`, `prometeArquivo`, `precisaDePermissao`) sao `false` por
construcao e testadas uma a uma.

Erros desta rodada, declarados: o primeiro `MarcaCaraCore` saiu com ruido de prosa e
palavra em ingles no javadoc (reescrito); um `Edit` deletou o metodo `alternar()`
inteiro e outro apagou `int n = 0;` de `contagemDe` no instrumento — os dois
apareceram ao reler a regiao, antes de qualquer corrida; a contagem de fim de linha
com `grep -c $'\r'` neste shell devolve falso (o padrao fica vazio e casa com todas
as linhas) e exigiu `tr -cd '\r' | wc -c`; um loop com `cmd //c "ferramentas\\$b.bat"`
comeu o caminho e os cinco portoes devolveram "nao e reconhecido" com saida 1 sem
terem rodado (refeito com nome literal, como a casa ja registra); e um comentario de
cartilha escreveu `5 | 7 falhas` quando o numero medido e 58 verificacoes / 7
falhas — corrigido antes do congelamento.

Na **propagacao para os documentos**, a varredura byte a byte pelo literal antigo achou mais do que
o plano pedia: cinco contagens vencidas dentro do proprio `docs/01` (tres frases com `120` e o
placar das 14:53 com `OK (98 tests)`), um `os tres arquivos` de `aparelho/` em `docs/02` secao 3.1
que hoje sao quatro, e uma datacao errada **antiga**: a secao 13.8 deste documento atribuia `120` a
onda do canal, quando o total medido naquela onda foi **94** — o 120 e da onda da distribuicao, e a
prova e a propria secao 13.9, que registra a passagem de 94 para 120. As linhas historicas receberam
marcador de superacao (nao foram reescritas); as vivas foram recontadas para 142 e 132. Sairam do
mesmo pente dois erros de digitacao em prosa ja versionada nestas ondas (`dueno` por `dono` em
`docs/01`, `tradugao` por `traducao` em `docs/02`, duas linhas) — mudam letra, nao fato. O
`dist/README.md` **nao** foi tocado: a frase dele ("medida em 28/11/2026 com `verificacoes: 120`") e
datada e continua verdadeira para a medicao que cita; o total de hoje esta em BUILD.md e na secao 4
deste documento, e trocar a frase da loja so para trocar numero e pedido proprio.

O que esta onda **nao** mudou nas superficies: `README.md` da loja, `dist/README.md`
e `docs/index.html` ficaram intocados. A vitrine ja publica as duas frentes, e o que
esta onda fez foi amarrar o cartao a ela por instrumento — nao acrescentar frase
nova. Nada foi commitado, nada foi enviado ao remoto, nenhuma etiqueta foi criada
(`git tag | wc -l` = 0; tronco local `df6f30b`, `ahead 2` de `origin/master`
`898546d`).

> **Vencido na mesma data, pela onda da secao 13.13:** as tres superficies acima
> deixaram de estar intocadas — foi justamente nelas que o corte do Gaspar aconteceu.
> O paragrafo fica como registro do que a onda do convite fez (o cartao amarrado a
> vitrine por instrumento), e os numeros de `git` dele continuam validos para aquele
> momento: nada foi commitado em nenhuma das duas ondas.

### 13.13 A onda da loja sem Gaspar: o CTA volta a ser o Eco

Decisao do dono em 28/11/2026, aplicada sozinha: **na loja do Eco nao se fala do
Gaspar**. O recorte e de superficie de venda (`README.md`, `docs/index.html`,
`dist/README.md`), nao de contrato — o contrato esta e ficou nos internos (secoes 8 e
12.3).

| Onde | O que saiu | O que entrou |
|---|---|---|
| `docs/index.html`, meta descricao | "parceiro do Gaspar e vizinho da linha CSO" | "da mesma casa da linha CaraCore CSO" |
| `docs/index.html`, marca | o contorno `#A9D93B` (4 tracos + 3 pontos) e o token `--limao` do `:root` | so os tres arcos, centralizados por transformacao; o `<title>` da marca nomeia apenas o Eco |
| `docs/index.html`, botoes do topo | `Conheca o Gaspar` → `gaspar.caracore.com.br` | `Ver o codigo do Eco` → `https://github.com/chmulato/caracore-eco` (medido `200` nesta rodada). **Superado na onda seguinte, secao 13.16:** o secundario do topo voltou a ser navegacao interna (`Como ele alcanca o salão` → `#cobertura`) e o github ficou so em `#aberto` |
| `docs/index.html`, nav e secoes | item "Gaspar + Eco", secao `#dupla` (25 linhas) e secao `#gaspar` (6 linhas) | a etimologia do nome e a postura do Eco ("nao pergunta nada, nao manda tocar em nada, nao grita") realocadas para dentro de `#produto`; nada apagado sem destino |
| `docs/index.html`, `#estado` | "definicao da dupla na tela" | "definicao do painel de quatro cores na tela" |
| `docs/index.html`, FAQ e rodape | "tem CSO **ou Gaspar**" e a clausula "Gaspar e Eco tem releases separadas" | "tem CSO" e "cada frente da casa tem seu instalar, sua release e seu contrato" |
| `README.md` | secao "Quem e o Eco" montada sobre o par, linha do Gaspar na tabela da linha e o fecho "o Eco nunca e oferecido pelo canal do Gaspar" | secao "Quem e o Eco" dita sozinha (com a sua negacao sobre cor), tabela so com as duas frentes CSO e fecho "nada no Eco depende de a casa ter qualquer outro produto" |
| `dist/README.md` | o nome do arquivo de chave do outro produto | "a chave de outro produto da linha", com ponteiro para `BUILD.md` secao 6 — onde arquivo e data continuam escritos, porque la aquilo e prova de que **nao existe** chave do Eco |

O que foi medido nesta onda:

- `grep -c -i gaspar` = **0** nas tres superficies de loja (`docs/index.html`, `README.md`,
  `dist/README.md`). Continua nos internos, onde o nome e contrato e custodia, nao oferta:
  `BUILD.md` **7**, `docs/00` **61**, `docs/01` **9**, `docs/02` **1**. Quando estas duas linhas
  foram escritas hoje de manha os internos marcavam 6 e 32; eles cresceram porque a propria onda do
  corte e a re-medicao do Pages entraram nos internos citando o vizinho que saiu da vitrine.
- Vitrine recontada (secao 12): parser 0 erros de aninhamento, **491 linhas**, **29.598 bytes**,
  sha256 `17213d48b42e`, **9** secoes (eram 11), **12 `id`**, **10 ancoras internas distintas em 12
  ocorrencias** e nenhuma ancora morta, **10 destinos `http` distintos em 11 `href` de `<a>`** (era
  11 em 12, com o Gaspar repetido) + 1 `rel=canonical` = **12 literais `http`** no arquivo, mais 1
  `mailto:` de suporte que nao e `http`. `README.md`: 176 linhas (eram 184), 9.767 bytes.
  O blob publicado de `HEAD`, medido pelo mesmo instrumento, continua **438 linhas / 26.166 bytes /
  sha256 `c7a75fe2498a`** — e a diferenca entre as duas linhas e exatamente o que esta onda cortou
  e ainda nao enviou. **Recontado duas vezes depois desta onda, na mesma data:** a onda G comitou e
  enviou o lote, entao aqueles 491 / 29.598 / `17213d48b42e` deixaram de ser arvore suja e viraram
  o blob de `HEAD` e de `origin/master`; e a onda da vitrine (secao 13.16) escreveu por cima
  **584 linhas / 36.297 bytes / sha256 `a8703325995a` / 35.502 caracteres**, com **10** secoes,
  **13** `id`, **11** ancoras internas distintas em **16** ocorrencias e nenhuma ancora morta,
  **10** destinos `http` distintos em **11** literais (10 `href` de `<a>` + 1 canonical) e o mesmo
  1 `mailto:`. O que esta no ar nao mudou com nada disso: segue `c7a75fe2498a`, o blob que o Pages
  reconstruiu pela ultima vez as 11:44:59Z.
- CSS morto removido com prova de uso zero antes de tirar: `.dupla` (2 regras, o unico
  consumidor era a secao cortada) e `--limao` (`var(--limao)` = 0 ocorrencias).
- Contraste (secao 12.5): o arco do Eco sobre o papel e **1,57:1**, abaixo do piso 3,0
  de componente nao-textual — a chapa escura deixou de ser abrigo da cor do vizinho e
  passou a sustentar a cor do proprio Eco. O instrumento de contraste se auto-confere
  nas linhas ja tabeladas (8,73:1 e 7,71:1 batem igual; as duas de limao dao 6,08 e
  1,33, 0,01 abaixo por arredondamento do canal composto — divergencia declarada).
- **Nenhum instrumento pinha texto do Gaspar.** As sessoes 10 e 11 de
  `ferramentas/ProvaCanalAtualizacao.java` amarram host, caminho, os seis `data-campo`,
  `SHA-256`, `CERT-FINGERPRINT`, `data-estado="sem-pacote"`, os dois hrefs CSO, os dois
  nomes longos e os tres strings de status: todos reconfirmados presentes apos o corte,
  antes de rodar o gate.

- **Gate da onda, reexecutado do zero depois do ultimo toque no texto.** Arvore suja congelada por
  sha256 nas **45** entradas do `git status --porcelain -uall` (manifesto `5cb4279c15a739f2`) e
  reconfirida no fim: **45/45 iguais**, nenhum arquivo se moveu durante a corrida. Medido, da raiz
  do repositorio: `rodar-testes-unitarios.bat` **OK (142 tests) em 7,635 s**;
  `compilar-e-rodar-bancada.bat` **66 verificacoes / 0 falhas**; `validar-esquema.bat` **26 provas /
  zero falhas**; `validar-canal-atualizacao.bat` **132 verificacoes / 0 falhas**, com 6 pacotes
  escritos e 29 recusas nomeadas — os quatro **PORTAO VERDE**; `validar-camada-dados.bat`
  **58 / 7 falhas — PORTAO VERMELHO**, o vermelho conhecido da camada de dados (item 3 da frente,
  nao desta onda); `gera-checksums.ps1` **[NADA]** com saida 1, porque `dist/` continua sem `.apk`.
  Depois desta corrida este documento ainda recebeu uma linha (esta) e nada mais: provado por diff
  dos dois manifestos (**44 de 45 hashes identicos**, o diferente e `docs/00` deste paragrafo) e
  pelo instrumento do canal — o unico que le superficie de loja — reexecutado no estado final.

O que esta onda **nao** fecha:

- **Pixel da marca nova** — o navegador da conversa nao abriu (`tabs.new()` e `goto`
  ficaram pendurados e foram cancelados). A geometria esta conferida no texto e no XML
  parseado; a captura continua devendo, e a V-46 foi ampliada para dizer isso.
- **A pagina publicada nao e esta pagina.** `eco.caracore.com.br` **resolve e serve** (200, `Server:
  GitHub.com`, sha256 `c7a75fe2498a` = blob de `origin/master`) — ao contrario do que este
  documento dizia pela manha e do que a propria vitrine no ar ainda escreve. O corte do Gaspar, a
  ficha de distribuicao e o cartao do convite existem portanto **so no disco**: sete arquivos desta
  onda e das anteriores estao modificados sem commit. Fechar isto e pedido do dono (envio + o gate
  desta rodada por cima), nao ajuste de texto.
- **Nao ha botao de download, e nao pode haver**: `dist/` continua com 0 `.apk`, a
  vitrine segue `data-estado="sem-pacote"` e o unico destino novo e o repositorio.
- Nada commitado, nada enviado, nenhuma etiqueta (`git tag | wc -l` = 0).

### 13.14 A onda da linha de operacao (Onda G, Caminho 1): o futuro que o Eco sabe, e o futuro que ele recusa por nome

Decisao do dono em 28/11/2026, na noite do mesmo dia, com escopo fechado em **um** caminho — **Caminho 1**: a
linha dedicada do painel local conta a **proxima janela de funcionamento que o proprio Eco ja
modela**, degrada com aviso legivel quando o dado nao chegou, e **recusa por nome** a agenda de
transacoes. Os outros caminhos sugeridos (criar tabela de agendamentos, ou consultar agenda de
outro sistema) **nao foram aprovados e nao foram escritos**. A proibicao de API externa e de
referencia a PDV/Gaspar continuava de pe e foi respeitada: `LinhaDeOperacao` nao abre soquete, nao
importa nada de `android.*` e nao nomeia nenhum vizinho.

**A premissa que a onda recebeu estava errada, e a medicao veio antes da primeira linha escrita.**

| o que a onda pediu | o que o repositorio mede |
|---|---|
| "leia as proximas transacoes agendadas da base local" | `grep -r -i transacao android/src/main` casa **6 linhas em 3 arquivos** que ja existiam (`aparelho/EcoBanco.java:24`, `:130`, `:135`; `dados/Executor.java:100`, `:102`; `dados/ProjetorBanco.java:110`). As seis sao o sentido de **transacao de banco** — o tudo-ou-nada de uma escrita — e nao um evento marcado em calendario. Nao ha entidade de agendamento. **Pinos re-medidos em 30/11/2026:** o `EcoBanco` mudou de linha com a onda do crash (secao 13.27) e aqueles tres sitios hoje sao `:25`, `:200` e `:205`; a mesma busca na arvore de hoje casa **11 linhas em 5 arquivos**, porque `dominio/LinhaDeOperacao.java` entrou depois desta leitura com cinco mencoes proprias. |
| "a base local tem as transacoes" | `dados/EsquemaBanco.java`: **11 `CREATE TABLE`** (`zona tag sessao segmento transicao leitura alerta regra_alerta periodo inventario_amostra config`), **5 `CREATE VIEW`**, **14 `CREATE INDEX`**. Nenhuma tabela guarda promessa futura; `transicao` grava o **passado** que o detector afirmou, que e outra coisa. |
| "exiba na area 'Operacao em tempo real' do painel local" | no `src/main` esse nome aparece **uma vez**, em comentario de `comum/ConviteDaCasa.java:28`, e para dizer que o cartao **nao obstrui** a operacao. Nao existe regiao, metodo ou chave com esse nome. E `sensor/` e `ui/` tem **0 arquivos `.java`**: a tela que receberia a linha ainda nao foi escrita (ondas 4 e 5). |
| "emende a linha no projetor que ja monta o painel" | **nao existe** `ProjetorBanco.linhaDeOperacao()`. O projetor escreve agregados de contagem; nao havia linha para emendar, havia linha para nascer. |
| (o unico futuro que o Eco ja modela) | `dominio/AgendaPeriodos.java` + `dominio/PeriodoOperacao.java`: turno com inicio, fim, teto de residencia e zona, gravado na tabela `periodo` (2 linhas no padrao do DDL). Consumido hoje por **um** codigo apenas — `AvaliadorAlerta`, que escolhe o teto de mesa conforme o turno. Foi sobre essa agenda, e nao sobre um sistema externo, que a linha passou a ser calculada. |

**O que foi escrito:** `android/src/main/java/br/com/caracore/eco/dominio/LinhaDeOperacao.java` e a
cartilha `android/src/test/java/br/com/caracore/eco/dominio/LinhaDeOperacaoTest.java`, **19 casos**.
Quatro estados, cada um com a sua frase e o seu motivo legivel:

| estado | o que a linha escreve | quando |
|---|---|---|
| `PROXIMA_JANELA` | `abre em 60 min (Almoco, 11:00)` / `fecha em 180 min (Almoco, ate 14:30)` | ha agenda cadastrada e ha fronteira ate amanha |
| `NENHUMA_JANELA` | `nenhuma janela futura agendada` | a agenda existe, mas nenhum periodo esta ativo |
| `DADOS_INDISPONIVEIS` | `dados indisponiveis (agenda ausente)` | faltou a agenda, faltou o relogio, ou a leitura de fora falhou — o motivo vem sempre junto |
| `TRANSACAO_NAO_MODELIZADA` | `o Eco nao modela transacoes agendadas` | pedirem exatamente esse dado; a tela nao finge que consultou nada |

Regras que a cartilha segura, porque sao do produto e nao do autor:

- **falta de agenda nao e a mesma coisa que falta de janela.** As duas recusas tem frases
  diferentes de proposito: trocas-las diria ao lojista que ele nao cadastrou nada, quando o
  cadastro esta la e so esta desligado.
- **turno que atravessa a madrugada nao esconde o fim de hoje.** As fronteiras de hoje e de amanha
  sao calculadas no mesmo referencial e a frase leva o horario escrito, nao so a conta de minutos.
  Dos dois casos de madrugada, um so confere o **rotulo** (`ate 01:00`) e o minuto do dia do
  instante prometido, porque o intervalo em minutos e justamente o que o horario de verao mexe.
- **um segundo antes de abrir nunca diz "0 min"** — a conta arredonda para cima, senao a tela
  prometeria um futuro de zero minutos.
- **dois turnos na mesma fronteira: vence o cadastrado primeiro.** E a mesma regra que
  `AgendaPeriodos.sobreposicoes()` ja declara para a tela de limites; agora vale tambem para a linha.
- **o horizonte para em amanha**, porque a agenda e de minuto-do-dia e nao de calendario. Limitacao
  escrita no javadoc, nao silencio.
- **periodo preso a uma zona entra na linha global**: `proximaJanela` nao recebe zona, entao a
  janela de um setor que o painel nao esta olhando pode aparecer como promessa geral. Limitacao
  declarada em caso proprio; quando a tela existir, ou se passa a zona para o calculo, ou se diz no
  rotulo.
- **nenhum estado escreve texto vazio nem a palavra `null`**, e duas chamadas no mesmo instante dao
  a mesma linha — a linha e relida a cada tick, e nao pode piscar entre duas caras.
- **a recusa nao cita contagem de tabelas.** Racional medido: `dominio/` nao le `dados/`, entao um
  "11 tabelas e 5 views" escrito dentro de `LinhaDeOperacao` envelheceria **mudo** na primeira
  migracao. A cartilha trava isso (caso que recusa digito no motivo) e o numero provado mora nesta
  secao e em [`docs/02` secao 9](02-tecnico.md).

**Gate desta onda, medido na arvore congelada.** A arvore suja foi amarrada por sha256 nas **47**
entradas do `git status --porcelain -uall` (as 45 da onda do convite, mais `dominio/LinhaDeOperacao.java`
e a sua cartilha; manifesto `e24deb98b9cbe166`) e reconfirida no fim: **47/47 `OK`** — nenhum arquivo
se moveu durante a corrida. Medido da raiz do repositorio: `rodar-testes-unitarios.bat` **OK (161
tests) em 7,882 s** (eram **142** antes da onda; os **+19** sao todos da linha de operacao),
`compilar-e-rodar-bancada.bat` **66 verificacoes / 0 falhas**, `validar-esquema.bat` **26 provas /
zero falhas**, `validar-canal-atualizacao.bat` **132 verificacoes / 0 falhas** — os quatro **PORTAO
VERDE** e com os mesmos numeros da onda anterior, ou seja **a Onda G nao piorou gate nenhum**.
`validar-camada-dados.bat` continua **58 / 7 — PORTAO VERMELHO**, o vermelho conhecido da camada de
dados (item 1 da secao 15), que esta onda nao tocou: nenhum arquivo de `dados/` nem de `ferramentas/`
entrou no recorte dela. Codigo de saida lido log a log (`EXITCODE=`), nao o exit do pipe.

**O que se moveu depois da corrida, declarado:** os dois unicos arquivos que hoje dao `FAILED` no
mesmo manifesto sao `docs/00` (este paragrafo e o placar da secao 4) e `docs/02` (a linha da
`rodar-testes-unitarios.bat` na secao 7) — prose, nenhum `.java`, nenhum `.bat`, nenhuma vitrine.
Nenhum instrumento le estes dois arquivos: o unico que le superficie de loja abre `docs/index.html`
(`ferramentas/ProvaCanalAtualizacao.java:645` e `:707`), e `dist/` continua sem `.apk` — o
`gera-checksums.ps1` reexecutado depois responde `[NADA]` com **saida 1**, como a secao 4 registra.
O placar acima e portanto o placar do **codigo**, e o codigo esta byte a byte igual ao que foi medido.

O que a cartilha dos 19 casos prova, em uma linha cada: dentro do turno a frase e o **fechamento**,
fora dele e a **abertura**, a madrugada mostra o fim de hoje, um segundo antes nao vira "0 min",
agenda ausente e agenda desligada sao frases diferentes, relogio quebrado nao vira conta, a recusa de
transacao diz o que se procurou sem citar contagem de tabelas, e nenhum estado escreve vazio, `null`
ou digito de esquema.

**Roteiro futuro do esquema** — nao executado, nao aprovado, escrito para nao ser inventado depois.
Se um dia a agenda de transacoes for decidida, ela entra como **12a tabela** (`agendamento`), com
`tipo` restrito por `CHECK`, `instante_alvo` em epoch ms **mais** `dia_local` e `minuto_local`
gravados junto do fato (e a regra 4 do cabecalho de `EsquemaBanco`: o fuso decide em que dia a conta
cai, e o fuso muda com horario de verao), chave estrangeira para `tag` e `zona` quando o agendamento
apontar para uma unidade, e um unico leitor em `dominio/` — o mesmo desenho de sempre: decisao em Java
puro, prova em JUnit, widget so na onda 5. Consequencias ja medidas do que quebra junto:

- `ferramentas/prova-esquema.sql:16` e `:22` **fixam 11 e 5 por extenso**, e `:26` fixa `>= 14`
  indices. A tabela nova nao "passa" no instrumento: ela o **vermelha de proposito**, e ai os tres
  numeros tem de ser recontados, nao ritocados. E o comportamento desejado — contagem de esquema e
  prova, nao comentario.
- `aparelho/EcoBanco.java:125-128` — `onUpgrade` **lanca** `UnsupportedOperationException` de
  proposito ("ainda nao existe versao publicada deste app"). Enquanto isso for verdade, tabela nova
  nao exige migracao: o banco nasce do zero no aparelho. Se alguma versao for publicada antes, a
  migracao deixa de ser opcional e passa a ser decisao do dono, com backup da base real antes.
  **A condicao "se alguma versao for publicada" venceu-se em 30/11/2026** (secao 13.28): existem duas
  releases no ar, `v1.0.0` e `v1.0.1`. O comportamento, no entanto, nao mudou: `EsquemaBanco.VERSAO` e
  `EcoBanco.VERSAO` seguem em `1` (`dados/EsquemaBanco.java:42`, `aparelho/EcoBanco.java:53`), o
  `user_version` gravado no aparelho e 1, entao `onUpgrade` **nunca e chamado** e a frase que ele lanca
  esta desatualizada sem estar errada no efeito. Deixar o texto coerente com o fato e decisao do dono
  (mexer em `.java` nao estava no recorte desta rodada).
- `dados/Executor.java` e a bancada (`ferramentas/ExecutorSqlite3.java`) tem de aceitar a escrita, e
  a camada de dados continua com os 7 vermelhos proprios (item 3) antes de qualquer tabela nova.
- a frase `TRANSACAO_NAO_MODELIZADA` so entao se aposenta, e ai o caso que a trava vira o caso que
  prova o contrario — o que e a hora certa de reescrever esta secao, nao de apagar.

O que esta onda **nao** fecha:

- **O pixel.** A linha ainda nao aparece em lugar nenhum da tela, porque `ui/` esta vazio. O que foi
  entregue e o dono do calculo e da frase — que e exatamente o que a onda 5 teria de inventar se nao
  existisse. Ligar `LinhaDeOperacao` numa `Activity` e onda 5, com o Gradle.
- **Nenhuma linha de painel foi cortada nem recolocada**: nao havia `linhaDeOperacao()` no projetor,
  entao nao ha regressao de painel a declarar aqui; o painel continua sem essa linha.
- **O envio desta rodada e pedido proprio.** O texto desta secao foi escrito, gateado e commitado na
  mesma ordem de servico do dono; a prova do que ficou no ar (`eco.caracore.com.br` sem o Gaspar) e
  medida **depois** do push e registrada em sequencia, porque nenhum commit pode escrever o proprio
  hash.
- **O placar do tronco enviado e outro, e isso vai para a bancada antes de alguem conferir.** A corrida
  local, com os pacotes que ainda so estao no disco, marca **161**. A arvore que fica no GitHub — o
  conteudo versionado mais os dois arquivos desta onda, compilados pelo `.bat` **versionado**, que
  varre so `dominio/` — marca **`OK (60 tests)`** em 0,351 s: `13 + 20 + 8` do que ja esta
  versionado, mais os **19** novos. Medido desmontando `git archive HEAD` num diretorio temporario e
  rodando o instrumento la. Os outros **101** casos da corrida local sao **99** em `atualizacao/` e
  `comum/`, pacotes inteiros fora do tronco, e **2** na versao de disco de `ResilienciaVarreduraTest`,
  que ainda nao foi enviada; e o `.bat` da onda do convite que exige os dois pacotes continua no
  disco. Nenhum desses tres e novidade desta onda, e a ausencia esta escrita na secao 9 de `docs/02`.

### 13.15 A onda das alavancas e do raio de acao (Onda H): o alcance passou a ter dono, e a conversao passou a ter recusa

**Pedido do dono, 28/11/2026** — levar para o app/painel do Eco a avaliacao com o **Wi-Fi ja
existente no local** (cobertura ampla, util em shopping e evento) e a avaliacao com **Bluetooth**
(alcance curto calibrado por zona, como a mesa compartilhada a ~8 m no meio da multidao), tratando as
duas como **alavancas explicitas** e mostrando o **raio de acao inicial por item e por zona** no
console. Duas clausulas do mesmo pedido viraram assercao de cartilha, e nao preferencia de escrita:
monitorar **so objetos, mesas e comandas cadastradas (nunca pessoas)** e tratar leitura **ambigua ou
fora do raio esperado como estado incerto**, nunca como falso positivo.

**Premissas medidas antes de editar** — o que a onda encontrou no disco:

- `Tecnologia.WIFI` (`dominio/Tecnologia.java:12`) era uma letra sem nenhum consumidor em `dominio/`:
  "cobertura por Wi-Fi" nao tinha onde ser decidida. Hoje tem dois, os dois dentro da linha que monta
  a frase (`LinhaDeCobertura.java:125` e `:207`).
- A chave `wifi_vizinhos_ligado` esta declarada em `dados/EsquemaBanco.java:341`, nasce com `"0"` e e
  pinada por extenso em `ferramentas/prova-esquema.sql:41`. Ela nao tinha leitura de dominio nenhuma,
  e `docs/02` secao 9 dizia isso; a frase foi corrigida nesta onda. Continua valendo para a **leitura
  do disco**: `AlavancaDeAvaliacao.deChaveWifi(String)` sabe interpretar `"0"`, `"1"` e o valor
  estranho, mas nenhum codigo do app chama o metodo ainda.
- **Nao existe coluna de distancia em lugar nenhum**: `zona` carrega `rssi_entrada` / `rssi_saida` /
  `rssi_piso` (`EsquemaBanco.java:51-53`) com a margem de 6 dB travada em `:67`, e nenhuma das 11
  tabelas guarda metros. O raio nao tinha onde morar, e esta onda **nao** abriu coluna para preencher
  o buraco.

**O que entrou** — tres classes de decisao, um widget mecanico e tres cartilhas (73 casos):

| Arquivo | O que decide | O que recusa, por nome |
|---|---|---|
| `dominio/AlavancaDeAvaliacao.java` (252 linhas) | o par explicito `WIFI_DO_LOCAL` / `BLUETOOTH_DA_ZONA` e a escada de autoridade `NADA < CORROBORAR < ALIMENTAR_HISTERESE < DECIDIR`; o padrao da casa vem do esquema (Wi-Fi desligado com a origem escrita na frase, Bluetooth ligado como fonte primaria) | emprestar ao Wi-Fi teto acima de `CORROBORAR`; lembrar estado (a classe e imutavel e `comAlavanca` devolve copia); ler banco ou abrir soquete |
| `dominio/RaioDeAcao.java` (240 linhas) | tres origens (`DECLARADO_PELO_OPERADOR`, `NAO_DECLARADO`, `CONVERSAO_RECUSADA`) e cinco compatibilidades de sinal, emprestando sempre a faixa calibrada da **propria** zona (`-68 / -84 / -95` no salao, `-70 / -86 / -95` no ponto) | pedir metros a partir do sinal: `conversaoRecusada(zona)` devolve recusa com a palavra `propagacao` e **sem numero**; metros `<= 0` ou acima da trava de entrada (`METROS_MAXIMOS = 300`); zona nula, porque a faixa e o que da sentido ao metro |
| `dominio/LinhaDeCobertura.java` (264 linhas) | a linha do painel por item, em sete vereditos (`CONFIRMADA`, `CORROBORADA`, `AGUARDANDO`, `FORA_DO_RAIO`, `AMBIGUA`, `NADA_COLHENDO`, `ITEM_NAO_CADASTRADO`): quem pode firmar (motor `PRESENTE` + Bluetooth dentro do raio, ou toque do operador) e o que so acompanha (contagem de estacoes do Wi-Fi, sem nenhuma identidade) | registro fora do catalogo, sem unidade ou inativo — `-(sem codigo)` quando nao veio nada; amostra de alavanca desligada; digito de esquema dentro da frase de tela |
| `aparelho/CartaoDeCobertura.java` (121 linhas) | nada: e o widget que pinta os tres textos e repassa o toque ao ouvinte | — |

As cartilhas sao `AlavancaDeAvaliacaoTest` (17), `RaioDeAcaoTest` (18) e `LinhaDeCoberturaTest` (38).
A maior e uma varredura de 3 alavancas x 5 estados do motor x 3 fontes, com `EnumSet` provando que
nenhum dos sete vereditos ficou sem caso — armadilha que so pega cartilha escrita por quem ja sabia a
resposta.

**Decisoes desta onda, datadas de 28/11/2026**

1. **O metro nao se deduz do sinal.** As duas constantes que a formula de propagacao precisa (potencia
   do radio e indice de perdas) nao estao medidas em lugar nenhum deste repo, entao quem pede metros a
   partir de RSSI recebe uma recusa com nome, nao um chute arredondado. E o mesmo criterio que fechou
   a margem de 6 dB fabricada da sintonia (secao 4).
2. **O Wi-Fi corrobora, nunca firma.** O teto dele e travado por construcao, e a frase da recusa diz o
   que ele faz ("contagem agregada") e o que ele nao faz ("abrir ou fechar sessao"). A
   contagem de estacoes entra como `CORROBORADA` e continua `ehIncerto() == true`.
3. **Ambiguo e fora-do-raio viram estado, nao saida.** `RaioDeAcao.exigeEstadoIncerto` e verdadeiro
   para as quatro compatibilidades que nao sao `DENTRO_DO_RAIO`, e `LinhaDeCobertura.ehIncerto()` e
   verdadeiro para os seis vereditos que nao sao `CONFIRMADA`. Os dois tem caso que varre a enum
   inteira, porque a regra do dono e sobre o conjunto, nao sobre um exemplo.
4. **Nunca-pessoa e estrutural, nao de copy.** As entradas do cartao sao `CatalogoTags.Registro` e
   `UnidadeSessao`, que so sabem de mesa, comanda, cartao e objeto; sem catalogo ativo nao ha linha, e
   a recusa nomina o que se procurou.
5. **Numero nao declarado aparece como ausencia**, nao como zero nem como default inventado
   (`raio inicial: nao declarado`), inclusive quando a zona existe e so falta o metro.

**O que esta onda nao fecha**

- **O pixel.** Pelo mesmo motivo declarado na Onda G: `ui/` tem 0 arquivos `.java`, nao ha
  `AndroidManifest.xml` nem projeto Gradle. `CartaoDeCobertura` aparece no portao do canal porque
  **compila** contra `android-36\android.jar` no `[2/3]` (V-74), nao porque alguem o mostrou.
- **Ler a chave do disco.** `deChaveWifi` recebe o valor por parametro; quem o le da tabela `config` e
  a camada de dados, que continua nos mesmos 7 vermelhos (item 1 da secao 9 de `docs/02`) e nao foi
  tocada.
- **Guardar a escolha.** O esquema tem 15 chaves (`EsquemaBanco.java:336-361`) e uma delas e de
  Bluetooth: `leitura_bluetooth_desejada` (`:361`), gravada quando o operador toca a alavanca
  (`ProjetorBanco.java:119-121`) e lida na abertura (`OperacaoLocal.java:200-201`). A frase anterior
  dizia "12 chaves, nenhuma de Bluetooth" — numero que valia em 29/11 (`d3c3050`); virou 14 com
  `modo_sono`/`fonte_cobertura` (30/11, `220273a`) e 15 com a chave do Bluetooth (06/12, `84675e1`).
  O que continua sem guarda e o metro: nenhuma das 15 chaves fala de distancia e `zona` so tem as tres
  faixas de sinal (`EsquemaBanco.java:51-53`), entao o raio declarado vive na memoria do processo —
  o mesmo desenho do cartao do convite, cuja escolha de recolhimento tambem nao e persistida. A
  alavanca de Wi-Fi fica no meio do caminho: `wifi_vizinhos_ligado` (`:341`, semente `"0"` em `:405`)
  existe, mas `AlavancaDeAvaliacao.deChaveWifi` so tem chamada de teste.
- **O roteiro do raio no esquema, escrito para nao ser inventado depois.** Se o metro um dia for
  gravado, entra como coluna nova em `zona` (`raio_inicial_metros`, `NULL` = nao declarado, com
  `CHECK (raio_inicial_metros > 0)`), sobe `VERSAO` de `1` (`EsquemaBanco.java:42`, `EcoBanco.java:50`)
  e `onUpgrade` deixa de lancar `UnsupportedOperationException` (`EcoBanco.java:125-128`). O que nao muda
  com isso: as tres contagens pinadas em `ferramentas/prova-esquema.sql:16` / `:22` / `:26`
  continuariam `11` / `5` / `>= 14` — e e justamente por isso que a coluna nova nao pode entrar
  "porque o portao deixa".

**Placar medido desta onda** — arvore congelada em **45** arquivos de codigo e instrumento (39 em
`android/src`, 6 em `ferramentas/`), `sha256sum -c` **45/45** antes e depois da corrida, com `docs/`
fora do pino pela regra da casa (editar so documento nao invalida gate de codigo); logs em
`ferramentas\out\gate-h\`:

- `rodar-testes-unitarios.bat` → `OK (234 tests)` em 7,785 s, `PORTAO VERDE`
- `compilar-e-rodar-bancada.bat` → `verificacoes: 66 | falhas: 0`, `PORTAO VERDE` — identico a onda G:
  nenhuma das tres classes novas entra no motor de histerese nem no replay
- `validar-esquema.bat` → `PORTAO VERDE - 26 provas no banco, zero falhas`, com `11 tabelas criadas` e
  `5 visoes de leitura criadas` intactas e o cabecalho do log igual ao da onda anterior
- `validar-canal-atualizacao.bat` → `verificacoes: 132 | falhas: 0`, `PORTAO VERDE`, agora com os
  **cinco** arquivos de `aparelho\` compilados no `[2/3]`
- `validar-camada-dados.bat` → `verificacoes: 58 | falhas: 7`, `PORTAO VERMELHO` — fora de escopo por
  decisao do dono, e continua sendo o portao do que vem depois

A cadeia de contagem da casa em 28/11/2026 e **43 → 66 → 98 → 142 → 161 → 234**: os 73 casos novos
somam exatamente as tres cartilhas, porque o `.bat` descobre os `*Test.java` no disco e **nenhum
`.bat` foi editado nesta onda**. Nada foi commitado, pushado ou etiquetado — o pedido desta onda diz
nao fazer isso, e a arvore continua suja com `HEAD == origin/master` em `8336371`. **(Superado na
onda seguinte: o dono autorizou e o lote da vitrine foi commitado e enviado em `d3c3050`; os cinco
caminhos daquele envio saem desta conta — ver secao 13.16.)**

### 13.16 A onda da vitrine: o CTA passa a explicar os dois alcances (Onda I)

Pedido do dono, em 28/11/2026: ajustar a loja e o CTA para que o visitante entenda de cara (a) a
cobertura por Wi-Fi, com o celular da casa plugado na rede do local; (b) a cobertura por Bluetooth,
com o Wi-Fi desligado ou em zona curta; (c) o raio de acao e a conta aproximada da loja ou da zona
— com honestidade de produto, sem prometer o que ainda nao existe e sem fingir precisao
absoluta. A regra mais antiga da casa continua no texto: medem-se etiquetas credenciadas de mesa,
comanda, cartao ou objeto, nunca pessoa.

**O que foi escrito na superficie** — `docs/index.html`, cinco blocos tocados e uma sessao nova:

| Bloco | Antes | Depois |
|---|---|---|
| `<meta name="description">` | "...quantas mesas estao ocupadas, ha quanto tempo e onde o fluxo esta apertando — medido no proprio aparelho, sem nuvem" | acrescenta "com alcance pela rede Wi-Fi do local e pelo Bluetooth da zona, conta aproximada com o grau de certeza de cada item" |
| `.sub` + `.acoes` (hero) | botao `Codigo aberto e verificavel` → `#aberto` e botao secundario `Ver o codigo do Eco` → github | `.sub` nomeia o que da alcance ("a rede do local para ver longe e o Bluetooth da zona para ver perto"); CTA primario `Como ele alcanca o salon` → `#cobertura`, secundario `O que ja existe e o que ainda nao` → `#estado` |
| `nav.indice` | nove itens | dez itens, com `Wi-Fi e Bluetooth` → `#cobertura` entre "O que resolve" e "O semaforo" |
| `#produto` | tres itens (`Ocupacao agora`, `Tempo de cada mesa`, `O que ja passou`) | quatro itens: entram `Ocupacao aproximada` (com o "o que ele nao confirma aparece como nao confirmado, nunca como ocupado nem como vazio") e `Raio de acao por zona` antes do tempo de cada mesa; paragrafo-ponte com link para `#cobertura` |
| `#cobertura` | **nao existia** | sessao nova: as duas alavancas como `.etapa`, o raio em linguagem de chao, os sete vereditos um por um e o cartao "Ate onde isto vale hoje" com tres estados |
| `#perguntas` | cinco perguntas e "Precisa de internet?" | duas perguntas novas: "Sem Wi-Fi no local, o Eco para?" e "O numero que aparece e exato?" |

**Nada foi apagado sem destino.** O botao do github saiu do hero e o mesmo endereco continua na
pagina, hoje em `docs/index.html:592` — rodape `#rodape` (`<footer class="rodape" id="rodape">`,
linha 568), lista "Ajuda e suporte"; a linha `:313` e a secao `#aberto` deste paragrafo estavam
vencidas (**`H3`, corrigida em 05/12/2026** com o laudo
[07-laudo-homologacao-2026-12-05.md](07-laudo-homologacao-2026-12-05.md)) e o destino e o mesmo,
medido `200` naquela rodada. O que a pagina afirma hoje, em texto, sobre codigo aberto esta na
linha de `#disponibilidade` (`docs/index.html:474`). E a regra de nao-promessa passou a
valer sobre tres linhas que a propria onda H deixou vencidas:

1. `#local` dizia que o apoio por Wi-Fi do entorno "e escolha explicita **na tela de ajustes**, com
   o porque escrito na tela". Medido: `AlavancaDeAvaliacao.deChaveWifi` e o interprete da chave, e
   nenhum leitor da tabela `config` existe no dominio (secao 13.15). A linha agora diz o que e:
   regra escrita e provada no codigo, tela ainda em validacao.
2. `#cso` abria com "O Eco mede **pessoas** e mesas", contradizendo a guarda do item nao cadastrado
   e a propria pagina, que em `#local` e no FAQ escreve que se mede o objeto, nao a pessoa. Virou
   "O Eco mede mesas, comandas e objetos credenciados".
3. `#estado` afirmava que o endereco "passa a responder quando o site for publicado a partir dele —
   enquanto isso, ele nao resolve (medido em 28/11/2026)". A medicao desta onda devolve **200**. A
   linha foi reescrita com o que se pode medir hoje: o endereco responde, e o que ainda nao subiu e
   esta versao do texto.

**Palavras que nao entraram:** nenhum "exato", nenhum "100%", nenhum "ja pode instalar", nenhuma
distancia em metros atribuida ao app. O unico metro da pagina e o exemplo de chao ("a mesa
compartilhada a algo em torno de 8 metros"), e a frase ao lado diz que o Eco nao deduz metro nenhum
a partir da forca do sinal — a mesma decisao datada da secao 13.15, agora escrita para quem compra.

**Fatos recontados na pagina nova:**

- 35.502 caracteres / 36.297 bytes / 584 linhas / sha256 `a8703325995a`. O instrumento do canal
  imprime o mesmo 35.502 duas vezes (sessoes `j` e `k`), contra o 28.984 que ele lia na onda H.
  **Estes quatro numeros sao da pagina que foi enviada, e nao do disco de hoje:** a secao 13.17
  corrigiu duas frases da propria vitrine e o instrumento passou a ler 36.043 caracteres em
  36.851 bytes / 590 linhas / `a82766bccfed`. Onde este arquivo diz que remoto e disco batem, o
  que bate e o registro daquela rodada.
- secoes: 9 → 10 (`#cobertura` entrou). Links internos: 16 `href="#…"`, **0** quebrados — cada um
  bate com um `id="…"` da pagina.
- literais `http(s)://`: eram 12 (11 `href` de `<a>` + 1 `rel=canonical`), agora **11** (10 `href` +
  1 canonical). A saida e o href duplicado do github no hero, nao um destino perdido. V-29
  recontado nesta onda.
- `src=` 0, `url(` 0, `@import` 0, `<script` 0, `.apk"` 0 — a pagina continua sem servidor de
  terceiros e sem link de download.
- os 11 destinos absolutos, conferidos um a um com `curl -sIL` em 28/11/2026: **todos 200**. A lista
  sai do proprio arquivo (`grep -oE '<a [^>]*href="https?://[^"]*"'` + o canonical) e o resultado
  esta gravado em `ferramentas\out\gate-i\links.log`, com 11 linhas.
- as 11 ancoras internas (`href="#…"`) tem todas um `id` correspondente na pagina: `comm -23` entre
  a lista de ancoras e a de `id=` devolve **vazio** — nenhum apontamento quebrado depois de criada
  a secao `#cobertura`. Listas em `ferramentas\out\gate-i\ancoras.txt` e `…\ids.txt`.
- **nao re-medido nesta onda, declarado:** o pixel da pagina reescrita. A tentativa de reabrir a
  Browser desta conversa para contar `performance.getEntriesByType('resource')` prendeu e foi
  cancelada duas vezes (o painel da Browser nao esta visivel, e sem painel aberto a leitura da pagina
  nao e liberada). O unico 0 de rede registrado continua sendo o da onda da distribuicao (secao
  13.9, linha "Medida no navegador"), e a captura nova segue devolvida na V-46.

- o que as sessoes `j` e `k` de `ferramentas/ProvaCanalAtualizacao.java` pinam continua igual: os
  seis `data-campo` (`versao`, `tamanho`, `sha256`, `certificado`, `publicado`, `instalar`),
  `data-estado="sem-pacote"` (1), `download.caracore.com.br` (2), `/eco/` (1), `SHA-256` (1),
  `CERT-FINGERPRINT` (2), os dois enderecos da linha CSO, os dois nomes longos, `em producao`,
  `Em desenvolvimento`, `08/11/2028`, `funciona sozinho` — e ausentes `Release Candidate` e
  `lancamento final` (com ou sem acento).

**Placar medido desta onda** — arvore congelada em **49** arquivos sujos pelo `sha256sum` dos
prorios caminhos (`git status --porcelain -uall`), 45 de codigo e instrumento mais 4 de superficie
e documento (`docs/index.html`, `docs/00`, `docs/02`, `BUILD.md`); `sha256sum -c` **49/49 `OK`**
depois das cinco corridas, com nenhum arquivo de codigo tocado durante elas. Logs em
`ferramentas\out\gate-i\`:

- `rodar-testes-unitarios.bat` → `OK (234 tests)` em **7,535 s**, `PORTAO VERDE`. Mesma contagem da
  onda H: esta onda nao escreveu cartilha, escreveu superficie.
- `compilar-e-rodar-bancada.bat` → `verificacoes: 66 | falhas: 0`, `PORTAO VERDE`
- `validar-esquema.bat` → `PORTAO VERDE - 26 provas no banco, zero falhas`, com as `11 tabelas` e as
  `5 visoes` intactas
- `validar-canal-atualizacao.bat` → `verificacoes: 132 | falhas: 0`, `PORTAO VERDE`, 6 pacotes e 29
  recusas nomeadas — a mesma contagem da onda H, agora sobre a pagina reescrita
- `validar-camada-dados.bat` → `verificacoes: 58 | falhas: 7`, `PORTAO VERMELHO` — inalterado e
  fora de escopo por decisao do dono; continua sendo o portao do que vem depois
- o sexto instrumento da casa, `ferramentas\gera-checksums.ps1`, nao estava na lista pedida e foi
  rodado mesmo assim: `[NADA]` com saida **1** (`ferramentas\out\gate-i\checksums.log`) e `dist/`
  intacto — so o `README.md`, **0** entradas sujas em `dist\` em `git status --porcelain -uall`. E
  exatamente a regra da V-34: sem `.apk` nao ha soma, e nao se escreve manifesto de favor.

**O que se mexeu depois das cinco corridas, nomeado.** Reexecutar o `sha256sum -c` do mesmo
`congelado-i.csv` no fim da onda devolve **46 `OK` e 3 `FAILED`**, e os tres sao documento puro, sem
instrumento que os leia: `BUILD.md` (`f1f491aadd1f` → `56bf6a4338b2`),
`docs/00-alinhamento-produto-e-arquitetura.md` (`d6a2f6a37e1e` → `9c431fae8d7d`) e
`docs/02-tecnico.md` (`7427af49a5b3` → `a9c562a05135`). **`docs/index.html` esta entre os 46 `OK`**
— sumario `a8703325995a` dos dois lados —, entao a pagina que o portao do canal leu e exatamente
a pagina desta entrega, e nenhum `.java`, `.bat` ou `.ps1` mudou. Um quinto arquivo entrou na lista
de sujos depois do congelamento: `docs/01-canal-de-atualizacao-gateway.md`, que na hora da lista
ainda estava limpo e recebeu a linha da contagem nova de caracteres. Por isso a lista do fechamento
tem **50** entradas sujas, nao 49, e o placar acima e o placar da lista de 49.

**O que o dominio servia antes deste envio, medido.** `curl https://eco.caracore.com.br/` devolvia
**200** com 26.166 bytes e sha256 `c7a75fe2498a`, que e letra por letra o blob de `docs/index.html`
em `898546d` — **nao** o de `origin/master` daquela hora (`8336371`), cujo blob era 29.598 bytes /
`17213d48b42e`. A API de Pages devolvia `status: built` com `build_type: workflow`, e a unica
construcao registrada no repositorio era a de `2026-11-28T11:44:59Z`, com head `898546d7`. Ou seja:
o push da onda G subiu, o Pages nao reconstruiu desde aquele horario, e a pagina no ar ainda era a
que dizia que o endereco "nao resolve". Pedir a reconstricao e decisao do dono, nao deste lote.

**O envio deste lote, medido depois dele.** O dono autorizou commit e push em pedido proprio, e o
gate foi reexecutado antes, na arvore dos cinco caminhos congelada em
`ferramentas\out\gate-i2\congelado-i2.csv` (`sha256sum -c` 5/5 `OK` antes e depois das cinco
corridas, logs em `ferramentas\out\gate-i2\`): `OK (234 tests)` em 7,5 s, bancada 66 verificacoes e
0 falhas, esquema 26 provas com as 11 tabelas e as 5 visoes, canal 132 e 0 falhas lendo a pagina a
**35.502 caracteres**, camada ainda 58 e 7 com saida 1, e o sexto instrumento confirmado no mesmo
lugar (`[NADA]`, saida 1, `dist\` com 0 entradas sujas). O commit
`d3c30503e9ba18c82ff156fcb4e63fabe90b6fe7` traz exatamente os cinco caminhos (+518 / −81, e
`git diff --name-only 8336371 d3c3050` nao lista nenhum `.java`, `.bat` ou `.ps1`), e o push moveu
`refs/heads/master`: `git rev-parse HEAD`, `git rev-parse origin/master` e
`git ls-remote origin refs/heads/master` dao os mesmos `d3c3050…`. Nenhuma etiqueta criada (0 local,
0 remota) e nenhum `.apk` (`dist\` so tem o `README.md`). A prova do conteudo enviado se faz no
blob, nao no nome da branch: `git cat-file blob HEAD:docs/index.html` = 36.297 bytes / sha256
`a8703325995a`, e o raw com o SHA pinado
(`raw.githubusercontent.com/chmulato/caracore-eco/d3c3050…/docs/index.html`) devolve os mesmos
36.297 bytes e o mesmo sumario. **Este** `docs/00` voltou a mover depois das cinco corridas do
`gate-i2` — o resultado de um push nao pode ser escrito no commit que ele empurra —, entao o hash
deste arquivo aqui nao e mais o da linha `d6a2f6a37e1e → 9c431fae8d7d` do bloco acima; a diferenca
e so esta pagina de registro, e nenhum instrumento a le.

**O que o push nao mudou no ar.** Re-medido logo depois do envio, o dominio continua devolvendo
26.166 bytes / `c7a75fe2498a`, com **0** ocorrencias de `id="cobertura"` e **15** linhas com
"gaspar" — a pagina antiga. `GET /repos/chmulato/caracore-eco/pages/builds` lista **uma unica**
construcao (`2026-11-28T11:44:59Z`, commit `898546d7`) e `GET /repos/…/pages` segue `status: built`
com `source.branch: master`, `path: /docs`, `build_type: workflow` e o certificado aprovado ate
2027-02-26. Quatro pushes depois daquele horario, nenhuma construcao nova.

**O que fica local, declarado.** *(medido naquele momento; o lote saiu na rodada seguinte, ver
paragrafo abaixo)* Saem deste envio os **45** arquivos que continuam sujos no
`git status --porcelain -uall` (39 em `android/`, 6 em `ferramentas/`): as alavancas, o raio, a linha
do console, o canal, o convite, a camada e os instrumentos. A vitrine publicada descreve o
comportamento que essa metade entrega, mas o codigo dela ainda nao esta no remoto — entao o `docs/00`
agora enviado cita cartilhas e placares que um `git grep` no remoto nao encontra. O envio desse lote
vem em pedido proprio, e a ordem recomendada e mandar o codigo antes de pedir a reconstrucao do
Pages, para o site e o repo contarem a mesma versao da historia.

**A ordem recomendada acima foi cumprida no mesmo dia, no pedido proprio do dono.** O lote dos 45
entrou no commit `7501f355ca0e2b51604ad06345ed4237b305fd54` sobre `73bacc3`, com exatamente os 45
arquivos (39 novos + 6 modificados; `git diff --numstat 73bacc3 7501f35` = +11.625 / −1, repartidos
em `android/src/main` 32 arquivos +6.009, `android/src/test` 7 arquivos +2.713 e `ferramentas/` 6
arquivos +2.903 / −1) e **zero** textos do lote da vitrine dentro dele. O push `73bacc3..7501f35`
deixou `HEAD` e `git ls-remote origin refs/heads/master` no mesmo hash. Como este paragrafo e
posterior aquele push, ele afirma ancestralidade (`git merge-base --is-ancestor 7501f355 HEAD` devolve
0) e nao ponta. O efeito pratica pedido acima se cumpriu: o `git grep` do remoto agora acha as
cartilhas e os placares que o `docs/00` cita, e a unica recomendacao que continua de pe e a ordem — o
codigo ja esta no repo, falta so o ato do dono de pedir a reconstrucao do Pages (sessao 13.19).

### 13.17 A vitrine publicada tinha dois buracos, e eles foram fechados no disco

Com o lote da vitrine ja no remoto (`d3c3050`), a releitura da pagina que esta la achou duas frases
que prometiam o que nenhum arquivo desta arvore entrega. Nao eram erros de portugues: eram
assercoes sem dono.

**Buraco 1 — a pagina apresentava a conta aproximada como se nascesse da forca do sinal.** O
`index.html` enviado nao tem nenhuma linha dizendo que existe uma metrica que converte RSSI em area,
nem que a soma aproximada entre `CONFIRMADA` e `CORROBORADA` esta escrita em algum lugar. Medido:
`RaioDeAcao` so tem `porMetros(int)` e `porMargem(int,int,int)` — entrada declarada, nunca medida —,
e o javadoc de `AlavancaDeAvaliacao.avaliar()` diz por escrito que a classe "nao deduz distancia
alguma a partir da forca do sinal". Em `dominio/`, a expressao `confirmadas` + `corroboradas` nao
aparece somada em lugar nenhum.

**Buraco 2 — a pagina dizia que as duas alavancas podem estar desligadas, sem dizer o que o
celular mostra quando estao.** `AlavancaDeAvaliacao` tem `modoDeEscuta()` com `SEM_ESCUTA`, e a
regra ja estava no codigo: sem escuta o estado e `nada_colhendo`, nunca zero. A pagina contava a
regra do veredito mas nao contava a condicao de quem mede.

**O que se escreveu no lugar.** Na abertura da secao `#cobertura`, onde antes so dizia que as
duas alavancas trabalham juntas, agora esta:

> Sao duas alavancas separadas, cada uma com sua autoridade, e elas trabalham juntas. **Quem mede
> é o aparelho da casa, e ele precisa estar no salão e escutando: sem escuta ligada não há número
> nenhum, e o Eco mostra esse estado em vez de inventar zero.** Uma alavanca não substitui a
> outra: a rede do local reforça o que a zona começou a ver, e a zona é quem firma o fato.

E no cartao "Ate onde isto vale hoje", o bloco que jogava a conta aproximada para "ainda nao
existe" voltou para "ainda em bancada", com a separacao honesta entre regra escrita e tela que
falta, e a frase nova de fechamento:

> **Ainda não existe** — a conta que transforma a força do sinal em metros de área coberta:
> o raio de hoje é uma distância declarada por quem conhece o salão, e o banco de dados não tem
> campo para guardá-la por zona. **Sinal nenhum vira metro sozinho.** Não há pacote para instalar.

**A pagina recontada depois da correcao.** 590 linhas / 36.851 bytes / sha256 `a82766bccfed` /
36.043 caracteres — o instrumento do canal imprime esse 36.043 duas vezes (sessoes `j` e `k`), contra
o 35.502 que ele leu na pagina enviada. Seicoes: 10, intactas. Ids: 13 (as 10 secoes mais `topo`,
`conteudo` e `marca-titulo`). Literais `http(s)://`: **11**, todos destinos distintos, sendo 10 em
`href` de `<a>` e 1 no `rel=canonical`; com o `mailto:` de suporte sao **11 links de saida**, cada
um uma vez. Os 16 `href="#…"` internos batem com os ids e **0** apontam para o nada. `github`: 1
ocorrencia. `gaspar`: 0. `src=`, `url(`, `@import`, `<script`, `.apk"`: 0.

**Portao reexecutado na arvore corrigida.** Congelado em `ferramentas\out\gate-j\congelado-j.csv`,
**45** arquivos de codigo e instrumento (39 em `android/src`, 6 em `ferramentas/`) conferidos
`45/45 OK` antes e depois das cinco corridas, mais o pino da vitrine e dos quatro documentos em
`congelado-j-docs.csv`. Logs na mesma pasta: `rodar-testes-unitarios.bat` → `OK (234 tests)`;
`compilar-e-rodar-bancada.bat` → 66 verificacoes, 0 falhas; `validar-esquema.bat` → 26 provas,
11 tabelas, 5 visoes; `validar-canal-atualizacao.bat` → **132 verificacoes, 0 falhas, `PORTAO
VERDE`** com a pagina nova; `validar-camada-dados.bat` → 58 e 7, `PORTAO VERMELHO`, saida 1 (mesmo
portao aberto da onda H, fora de escopo deste texto).

**O que isso muda na conta do remoto.** A pagina que estava no repo (`a8703325995a`, em
`d3c3050`) tinha os dois buracos, e a correcao foi **enviada no pedido proprio do dono de 29/11/2026
as 08:41Z**: commit `130bf3da076d125bae5f77eea36ae020750f8bf9`, push `d3c3050..130bf3d`, exatamente os
quatro arquivos de texto deste lote (`docs/index.html`, `docs/00`, `docs/02`, `BUILD.md`), +199 / −31,
com diff de codigo vazio contra o pai. `HEAD` == `refs/heads/master` == `git ls-remote origin
refs/heads/master`, `0/0` de distancia, **0** etiquetas locais e remotas, `dist\` so com o
`README.md`, nenhum `merge`, nenhuma reconstrucao do Pages pedida. No raw com o SHA pinado,
`docs/index.html` devolve 36.851 bytes e `a82766bccfed6f56…5774cc83` — o mesmo sumario do disco, entao
o remoto de hoje ja tem a pagina corrigida. As frases "byte a byte o do disco" que este arquivo e o
`BUILD.md` escreveram sobre `d3c3050` ficam valendo como registro daquela hora, nao como estado de
agora. O dominio continua servindo a pagina anterior ao lote (`c7a75fe2498a`) porque a unica
construcao do Pages continua a de `2026-11-28T11:44:59Z`: nenhum visitante le as duas frases erradas, e
pedir a reconstrucao segue ato do dono. Os 45 arquivos de codigo e instrumento continuam fora do
remoto — este envio nao mexeu neles.

### 13.18 A vitrine passou a falar linguagem de loja, e o tecnico ficou aqui dentro (29/11/2026)

**O que a onda fez na pagina, medido.** `docs/index.html` foi reescrita em tom comercial: beneficio,
conta aproximada honesta e postura sem promessa irreal, sem vocabulario de engenharia no meio. Os
numeros novos do arquivo: **582 linhas / 35.884 bytes / 35.112 caracteres / sha256
`67905f3665abb28ced73a6052fc8ac16c31274f87ff3221e0ff1364f1d673484`** (antes: 590 / 36.851 / 36.043 /
`a82766bccfed`). As 582 linhas conferidas de duas maneiras (`wc -l` e `grep -c ""`), com o ultimo byte
do arquivo sendo `0a`; **a contagem de 583 que estava escrita aqui era erro meu de instrumento**, e o
que ela media era o mesmo arquivo. Trechos de codigo visiveis (`<code>`) caem de **14** para **8**. O
vocabulario de bastidor caiu de **66** para **20** posicoes distintas, contado por termos nomeados
(`SQLite`, `Java 8`, `branch`, `master`, `opt-in`, `LAN`, `Greenwich`, `bytes`, `veredito`, os sete
nomes de estado, `portao`, `bancada`, `compilar`, `script`, `medido em`, `release`, os nomes dos
arquivos de conferencia, etc.) e rodado nos dois lados: o depois e a pagina do disco, o antes e o blob
exato do `130bf3d` (`git show 130bf3d:docs/index.html`, com `a82766bccfed` provado no arquivo).
**Erro de instrumento declarado, tres vezes nesta secao.** A primeira passada escreveu `69 → 23`
comparando rascunho do disco com rascunho do disco; a segunda escreveu `70 → 24`, que e soma de acerto
por termo e por isso conta `sha256sum` tambem dentro de `SHA256SUMS` (4 acertos a mais no antes, 3 no
depois); a terceira maquina, escrita as pressas com a lista de termos sem acento, perdeu o `portao`
acentuado do antes e devolveu 65 em vez de 66. O numero que vale e o das **posicoes distintas**: uma
unica alternancia, termos dobrados sem acento, do mais longo ao mais curto, em
`ferramentas/out/gate-k/ruido2.py`; o contador por termo continua em `ferramentas/out/gate-k/ruido.py`
e so serve para dizer **quais** termos aparecem, nao **quantas** posicoes. Nenhum dos dois sobe em
commit: a pasta `out/` e barrada pela guarda do repo.
**Dos 20 que ficaram**, 6 sao a instrucao de verificacao que o comprador executa com as proprias maos
(`SHA256SUMS.txt` 3, `sha256sum -c` 1, `certutil` 1, `CERT-FINGERPRINT.txt` 1), 7 dizem que algo ainda
esta pendente (`validacao` 6, `homologacao` 1), 3 sao prosa que o contador pega por semelhanca (`nada
colhendo` 1, `fora do raio` 1, `ambigua` 1 — os tres escritos em frase de loja ou rotulo, nenhum como
nome de estado do codigo), 2 apontam para o `repositorio` (a pagina diz explicitamente que abrir o
repositorio nao publica aplicativo) e 2 sao o nome `Virtual Tracker`, que pertence a pagina do CSO e
nao ao Eco. Estao em **0**: `compilar`, `bancada`, `portao`, `veredito`, `SQLite`, `Java 8`, `branch`,
`master`, `opt-in`, `LAN`, `Greenwich`, `bytes`, `script`, `medido em`, `release` (a ultima saida foi o
pe de pagina, onde "sua release" passou a "sua versão") e `sessenta e quatro caracteres`.
Estrutura conferida depois da reescrita: **10** secoes, **13** ids, nav com **10** itens, **17** links
internos em **11** destinos e **0** quebrados, **10** ocorrencias de `<a href="http…">` mais o
`rel=canonical`, e os **11** enderecos conferidos um a um devolvem **200**.

**O que saiu da pagina e onde mora agora (prova de nao-perda, item por item).**

| O que a vitrine dizia | Onde ficou |
|---|---|
| Os sete estados pelo nome de codigo (Confirmada, Corroborada, Aguardando, Fora do raio, Ambigua, Nada colhendo, Item nao cadastrado) | Dono unico continua `dominio/LinhaDeCobertura.java:45-46` (o `enum`) e `:236` (`texto()`); a pagina agora da **cinco rotulos de loja**, e o espelho rotulo↔estado esta em `docs/02` secao 9 |
| "compila em Java 8 puro e roda numa bancada de testes com o mesmo SQLite do celular" | `docs/02:123` e `BUILD.md:15` e `:316` (as duas ancora desceram 7 e 30 linhas com os paragrafos desta propria secao; os bytes vizinhos nao mudaram — `BUILD.md:15` e `:17` e `:54`, citados abaixo, estao antes do ponto de insercao e continuam nos lugares) |
| "um script da casa monta um banco de prova, escreve a ordem de organizacao inteira e confere conta por conta" | `BUILD.md:17` e `:54` (o banco de prova) e a secao 7 do `docs/02` (as guardas do esquema) |
| "na branch `master`" | este arquivo, secao 12 (o tronco `master` do ecossistema) e `BUILD.md` secao 8 |
| "o site publicado e a rodada anterior da pagina" e "`eco.caracore.com.br` tambem responde" | secao 12 deste arquivo e `BUILD.md` secao 8, com o sumario servido `c7a75fe2498a` re-medido hoje |
| "banco SQLite", "rede local (LAN/Wi-Fi)" e "opt-in" na secao `#local` | secao 7 do `docs/02` (o banco) e a regra 3 deste arquivo, em `:269` (nenhum nome de pessoa em lugar nenhum) |
| "as sessenta e quatro caracteres", "o instante, em Greenwich", "chave de liberação", "nem API para forçar", "em linguagem de bancada", "caixa postal do canal", "abre o portão do pacote" | reescritos em linguagem de loja; a soma de 64 caracteres e a impressao digital continuam nomeadas na ficha de `#distribuicao`, nos arquivos `SHA256SUMS.txt` e `CERT-FINGERPRINT.txt` |

**O que ficou na pagina de proposito.** Quatro blocos seguem usando palavra tecnica: a ficha do pacote
(`SHA-256`, `CERT-FINGERPRINT` e os seis `data-campo`), os dois comandos de conferencia (`certutil
-hashfile` e `sha256sum -c`), o nome `BUILD.md` para quem monta o pacote, e os rotulos de status da
linha CSO. O motivo e comercial, nao tecnico: o Eco e distribuido fora da loja do celular, e uma
pagina que promete "conferir antes de instalar" deixa de ser honesta se esconder o comando. Esses
literais sao tambem travados pelo portao do canal — remover qualquer um reprova a pagina.

**O que nao se mediu nesta onda, declarado.** O navegador nao foi reaberto (a pagina continua um
arquivo unico, sem `src`, sem `@import`, sem `<script`, sem stylesheet externo — os tres zeros foram
re-confirados por texto), entao a contagem de pedidos de rede ao abrir a pagina continua a da onda da
distribuicao (0). O pixel da tela em aparelho real segue sendo a onda 5 da bancada.

**Estado do disco contra o remoto, reescrito no pedido que registrou o envio.** A pagina comercial
**foi commitada e enviada** no pedido proprio do dono que fechou esta onda, 29/11/2026: o commit
`cd4131cbe5336dc2f96a155fc7d5106b59d00429` levou exatamente os quatro textos do lote (+268 / −128 no
`git diff --numstat 9a53214 cd4131c`, distribuidos em `BUILD.md` 30/0, este arquivo 101/6, `docs/02`
26/3 e `docs/index.html` 111/119), com diff de codigo vazio contra o pai e mensagem ASCII; o push
`9a53214..cd4131c` deixou `HEAD`, `refs/heads/master` e `git ls-remote origin refs/heads/master` no
mesmo hash, medidos logo em seguida. `git show HEAD:docs/index.html` somado deu `67905f3665ab` — o
mesmo sumario do disco, conferido tambem no raw com o SHA pinado. Este paragrafo e um registro
escrito **depois** daquele push, entao ele nao afirma no presente que `master` e `cd4131c` (isso
envelheceria no proprio commit deste texto, que e um a mais na ponta) e afirma o que resiste:
`cd4131c` e ancestral de `master`, e o blob de `docs/index.html` no tronco e `67905f3665ab` ate uma
onda mexer na pagina. Pages: nenhum push dispara construcao, a unica continua a de
`2026-11-28T11:44:59Z`, o dominio segue `c7a75fe2498a` / 26.166 bytes (a pagina anterior aos tres
envios) e o ato que falta e **um so**, do dono — `gh api -X POST
repos/chmulato/caracore-eco/pages/builds`, com a prova sendo o sumario servido bater em
`67905f3665ab`. Os **45** arquivos de codigo e instrumento continuaram fora dos dois commits: o
congelado `ferramentas/out/gate-k/retidos-45.csv` conferiu `45/45 OK` antes do stage, com o stage
feito e depois do push. **Essa leitura ja envelheceu**: o mesmo congelado e o lote que saiu no
pedido seguinte do dono, no mesmo dia — o paragrafo "A ordem recomendada acima foi cumprida"
(sessao 13.16) e a sessao 13.19 contam o envio. A tabela abaixo passa a ler como registro da
decisao, nao como estado de hoje.

**Destino dos 45 arquivos (6 modificados + 39 novos) — decidido em 29/11 de manha e cumprido em
29/11, 08:12 local, no commit `7501f355`.**

| Grupo | Arquivos | Destino decidido hoje |
|---|---|---|
| Codigo modificado | `dados/EsquemaBanco.java`, `dominio/Alerta.java`, `dominio/FormatadorTempo.java`, `dominio/MotorResidencia.java`, `src/test/…/ResilienciaVarreduraTest.java` | **Retido para envio** — e a base das ondas novas; nao pode subir sozinho sem as classes novas que o teste ja chama |
| Codigo novo do app | 28 arquivos em `android/src/main` (`aparelho/` 5, `atualizacao/` 14, `comum/` 3, `dados/` 3, `dominio/` 3) | **Retido para envio** — e a metade que a vitrine descreve; o portao dele e a bancada com aparelho |
| Testes novos | 6 cartilhas em `android/src/test` (`atualizacao/` 2, `comum/` 1, `dominio/` 3) | **Frente de testes** — so faz sentido junto do grupo acima; sao eles que provam as guardas |
| Instrumentos de bancada | `ferramentas/ExecutorSqlite3.java`, `ProvaCamadaDados.java`, `ProvaCanalAtualizacao.java`, `validar-camada-dados.bat`, `validar-canal-atualizacao.bat`, e o `rodar-testes-unitarios.bat` modificado | **Frente de bancada** — vao no mesmo lote do codigo que eles executam; o `.bat` modificado e o unico chamador das cartilhas novas |
| Artefatos de medicao | tudo em `ferramentas/out/`, incluido `gate-j/congelado-j.csv` e o `gate-k/` desta onda | **Nao entra** — a guarda `.gitignore:46` (`out/`) barra; sao hashes e logs de uma rodada, nao historia do produto |

O que ancora esses 45 como "retido" e medido, nao e escolha de quem escreve: `validar-camada-dados.bat`
continua **58 / 7, PORTAO VERMELHO** no tronco (a camada de dados esta aberta desde a onda G; na
**arvore de trabalho** ela fechou `81 / 0` de manha e `96 / 0` a tarde de 29/11/2026 (secoes 13.21 e
13.22), e so passa a valer no repo
depois de o dono autorizar o envio); a chave do Eco
ainda nao existe, e sem ela o codigo se recusa a funcionar (`docs/02`, sessao `i` do portao do canal);
`ANDROID_HOME` esta vazio e o projeto Gradle do app ainda nao existe no repo, entao nao ha `.apk` para
gerar daqui; e **7 linhas** dos arquivos retidos tem acento contra a convencao ASCII da casa
(`EsquemaBanco.java` 4, `MotorResidencia.java` 1, `PlanejadorDeCanal.java` 1,
`rodar-testes-unitarios.bat` 1) — as 21 linhas ja declaradas em `docs/02` continuam valendo para o
resto do `android/src/main/java`.

**Re-medido depois do envio, no blob do tronco, e nao no disco.** Os quatro ancora permanecem
verdadeiros, com uma diferenca de estado: eles agora moram dentro do repo. A camada de dados segue
**58 / 7** no commit `7501f35` (mesmos sete nomes de falha da rodada anterior, entao nao e regressao
deste lote); a chave do Eco segue inexistente; `ANDROID_HOME` segue vazio e o projeto Gradle segue
ausente. E as **7** linhas acentuadas foram provadas arquivo por arquivo no conteudo commitado
(`EsquemaBanco.java` linhas 16, 22, 139, 456; `MotorResidencia.java` 89; `PlanejadorDeCanal.java` 47;
`rodar-testes-unitarios.bat` 116) — ou seja, o tronco publico agora carrega essas sete linhas contra a
convencao ASCII, e isso foi deixado de proposito para nao mexer no que ja estava validado. Ficam como
polimento proprio, nao como correcao de passagem.

**Erro de instrumento declarado.** A primeira tentativa de contar essas linhas foi
`LC_ALL=C grep -cP '[\x{00C0}-\x{024F}]'` no blob de cada arquivo, e ela devolveu **zero** para os 45
— falso negativo: em locale `C` o padrao PCRE nao decodifica UTF-8, entao nada casa. O numero honesto
sai de decodificar linha por linha em ASCII e contar as que estouram (Python, 7 em 45 arquivos). Quem
repetir a contagem em Windows deve usar o segundo instrumento, nao o primeiro.


Pessoa/instrumento de fora do desenvolvimento, **somente leitura**: audita e prova, nao homologa
pela leitura do codigo. Vereditos: `APROVADO` / `APROVADO COM RESSALVAS` / `REPROVADO` /
`AGUARDANDO HOMOLOGACAO`; achados numerados `D1..Dn`; todo item precisa de comando ou artefato
nomeado.

**Ja medivel hoje (instrumento existe e roda):**

| # | O que provar | Instrumento |
|---|---|---|
| V-01 | `dominio` nao importa Android | `grep -R "^import android" android/src/main/java/br/com/caracore/eco/dominio` vazio + compilacao `--release 8` |
| V-02 | Oscilacao momentanea nao marca saida falsa | caso A do `ReplayBancada` + `MotorResidenciaBancadaTest.oscilacaoMomentaneaNaoMarcaSaida` |
| V-03 | Instante de fato != instante de decisao, e a diferenca fica provada | caso B (16 s de confirmacao, `ESTREITA`) |
| V-04 | Silencio nunca fecha visita; vira PERDA e pede humano | caso C |
| V-05 | Fechamento inferido e opt-in, rotulado e excluido da media | caso D |
| V-06 | Emenda nao gera segunda visita | caso E |
| V-07 | Passante nao vira visita | caso F |
| V-08 | Duplicata derrubada; leitores distintos viram prova | caso G |
| V-09 | Auto-cheque de Little sem maquiagem | caso H (fator 1,0000) |
| V-10 | Um disparo por nivel por alvo, e resolucao limpa o alvo | caso I (3 disparos em 3 h) |
| V-11 | Equacao 4.5: soma dos segmentos = `T_res` | caso J + `v_segmentos` no portao do esquema |
| V-12 | Tag fora do catalogo nao vira cliente | caso L |
| V-13 | Sintonia recusa instalacao ruim em vez de fabricar margem | caso S + `SintoniaRssiTest` |
| V-14 | Guardas fisicas no banco: histerese invertida, banda < 6 dB, perda <= saida, RSSI absurdo, `unidade = PESSOA`, saida antes da entrada | `validar-esquema.bat` |
| V-15 | LGPD de escrita: `dia_local`/`minuto_entrada` gravados; visoes de resumo excludem `INFERIDA`/`INVALIDA` | `validar-esquema.bat` |
| V-16 | `PRAGMA foreign_keys` por conexao (e nao dentro de transacao) | linha de aviso esperada em `out\esquema\prova-aviso.log` + `EcoBanco.onConfigure`, **quando existir** |
| V-29 | A pagina nao chama servidor de fora: zero CSS/JS/fonte/imagem externos | contagem de recursos externos = `0` (medido 28/11): `src=` = 0, `url(` = 0, `@import` = 0. O `grep` de `http://`/`https://` em `docs/index.html` devolve **12 literais** e so destes tipos: **11 `href` de `<a>`** (saida para conteudo, suporte, a linha CSO e o proprio codigo) + **1 `rel=canonical`** (que navegador nao baixa). O rodape nao contem URL nenhuma. Prova no navegador, mesmo dia: `performance.getEntriesByType('resource')` = 0 (captura da onda da distribuicao, secao 13.9 — **reabrir o navegador nao foi possivel na onda da vitrine**, declarado na secao 13.16). **Re-contado na onda da secao 13.13:** antes do corte eram 13 literais (12 `href` + 1 canonical); saiu o `gaspar`, que era o membro repetido. **Re-contado de novo na onda da vitrine (13.16), mesmo dia:** **11 literais** (10 `href` de `<a>` + 1 canonical), porque o `href` do github estava escrito duas vezes — no botao do hero e em `#aberto` — e o botao passou a apontar para `#cobertura`. O destino continua na pagina, uma unica vez (`docs/index.html:313`), e `src=` / `url(` / `@import` / `<script` seguem em **0** |
| V-30 | Todo link de saida da pagina responde | `curl -sI -o /dev/null -w "%{http_code} "` em cada `href` de `<a>`: **10 URLs distintas (11 ocorrencias)**, todas `200` — re-medido uma por uma na noite de 28/11/2026, depois do corte do Gaspar. O `mailto:` de suporte fica fora porque nao e `http`. O `rel=canonical` nao e baixar e por isso nao entra aqui, mas **hoje ele tambem devolve 200** (V-37 fechou; a frase antiga "ainda nao resolve" estava vencida). **Recontado na onda da vitrine (secao 13.16), mesmo dia:** **10 distintas em 10 ocorrencias** — a repeticao que sobrava era o github, que aparecia no hero e em `#aberto`; saiu do hero. Os 10 destinos mais o canonical foram conferidos um a um com `curl -sIL` nesta rodada: **todos 200** |
| V-31 | Contraste da pagina nos numeros da formula WCAG | razoes da tabela da secao 12.5 refeitas a partir dos HEX de `docs/index.html` (texto 4,5:1, nao-texto 3:1). Esta caixa listava sete valores soltos que nao correspondiam a nenhuma linha da tabela — sobra de uma paleta antiga; a lista saiu, e a tabela da secao 12.5 passa a ser a unica fonte dos numeros |
| V-32 | A pagina nao promete o que nao existe | `grep -o 'href="[^"]*"' docs/index.html` sem nenhuma terminacao `.apk`; bloco "Estado de hoje" diz que nao ha pacote, e `ls dist/` nao tem `.apk` |
| V-33 | O manifesto e legivel pelos dois mundos | `gera-checksums.ps1` + `sha256sum -c` (`OK`) + `certutil -hashfile` (os mesmos 64 caracteres) contra um arquivo real de bancada |
| V-34 | Nao existe manifesto sem baixavel (anti-manifesto-falso) | `gera-checksums.ps1` em `dist/` sem `.apk` devolve `[NADA]` com saida 1; medido hoje, depois de a primeira versao do instrumento ter escrito um manifesto falso |
| V-35 | Guarda de segredo do `.gitignore`: dry-run lista so os textos | `git add --dry-run -A` em repositorio descartavel com nomes-armadilha (`.apk`, `.jks`, `keystore.properties`, `local.properties`, `out/`); prova de 28/11 na secao 13.5 |
| V-39 | Os dois hosts da linha CSO respondem, e a vitrine escreve o status que a pagina publica do CSO escreve | `curl -sI` em `cso`, `cso-transp`, `cso-transp/disponibilidade.html` e `cso-transp/tecnologia.html` (todos 200 em 28/11) + leitura literal das frases de `disponibilidade.html` comparada com os selos da secao `#cso` de `docs/index.html` |
| V-40 | Nenhuma frase do Eco atribui ao CSO o que ele nao afirma | comparar paragrafo a paragrafo com as frases-fonte ("Nao emite nota fiscal e nao e rastreador", "Nao ha download publico agora", "Contratar a Frotas hoje nao inclui Transportes nem Virtual Tracker", "a data nao libera entrega automatica") |
| V-41 | Independencia real: o Eco nao exige CSO nem Gaspar para operar | texto da secao "O Eco funciona sozinho" +, quando houver app, revisao de codigo: nenhuma checagem de licenciamento ou contratacao cruzada em `config`, permissao, intent ou canal de atualizacao |
| V-42 | A Central de downloads ainda nao lista o Eco, e a pagina diz isso | `curl -s -o /dev/null -w "%{http_code}" https://download.caracore.com.br/` = 200 + contagem da palavra isolada "eco" no HTML da central = 0 (medido 28/11) |
| V-43 | Contraste dos selos de status novos | conta WCAG refeita a partir dos HEX da pagina: verde `#2E7D32` sobre o cartao branco = **5,13:1**; neutro `#5F6B74` sobre branco = **5,47:1**. Recontado no navegador em 28/11 a partir do estilo computado: mesmos **5,13** e **5,47**, e a borda da pilula e a `--linha` decorativa (`rgb(220,215,203)`, **1,44:1**) — ela **nao** carrega o status, que vai em glifo ●/○ mais a palavra |
| V-36 | A pagina abre em navegador real e renderiza como desenhada: cartoes, ficha escura do duo, selos, FAQ, indice, arvore de acessibilidade | **Medido 28/11/2026** na secao 12.9: aba aberta no navegador embutido, viewport 463 x 385 px, 0 recursos externos vistos pelo proprio navegador (`performance`), 211 nos na arvore, glifos `aria-hidden`, clique real no indice e na FAQ. As seis capturas estao em `out\validacao\2026-11-28\` com SHA-256 na tabela da secao 12.9. O que o painel estreito nao alcancou virou V-46, nao ficou escondido dentro desta caixa. **Re-qualificado na mesma noite pela onda da secao 13.13:** as capturas e a contagem de secoes sao da pagina **com** a dupla; a marca hoje e so Eco e a `#dupla` saiu, entao esta caixa prova que a pagina **abre e renderiza**, nao que ela renderiza como esta desenhada agora. Print novo esta devolvido (V-46) |
| V-47 | O que esta no remoto e o que esta no disco, e nada de segredo ou de artefato subiu | **Medido 28/11/2026:** `git ls-remote origin` = `git rev-parse HEAD` (no primeiro push `52c0760…`, no segundo `c81c211…`); `git status` limpo e `## master...origin/master` sem divergencia; `git add --dry-run -A` listou 50 arquivos com **0** coincidencias para `.class`, `out/`, `.db`, `.log`, `.jks`, `.keystore`, `.pem`, `.apk`, `local.properties`. **A conferencia do arquivo servido se faz na URL com o SHA pinado**, nao no nome da branch: depois do segundo push o `raw/…/master/docs/index.html` ainda devolvia `4cf0c0c51c31` (o blob do commit anterior — cache do `raw.githubusercontent`, medido duas vezes), enquanto `raw/…/<sha>/docs/index.html` devolvia `c7a75fe2498a`, igual ao blob daquele SHA. A regra e reexecutar estes comandos **a cada push**, porque o que vale e o SHA servido, nao o do disco de ontem nem o que a branch ainda mostra |

| V-49 | O manifesto assinado e a unica fonte do que o app aceita, e o espelho aberto nao manda em nada | `ferramentas\validar-canal-atualizacao.bat`, sessoes 1 e 2 (**medido 28/11/2026**): par Ed25519 gerado na bancada e tres adulteracoes genuinas — payload trocado por baixo da assinatura, 1 byte mutado dentro do `payload`, 1 byte mutado dentro da `signature` — todas recusando; o espelho do envelope traz `999` / `9.9.9` / `exemplo.com` / hash zerado e o manifesto conferido continua saindo do `payload`. A sessao 1 ja foi tautologica (re-assinava o payload mutado) e isso esta declarado na secao 17 |
| V-50 | Toda recusa do manifesto diz o campo, na tela | sessao 3, medida 28/11/2026 no log do proprio instrumento: **25 recusas conferindo campo + frase**, das quais 22 com o nome do campo e **3 sem campo a nomear** (as tres de formato estrutural: corpo vazio, nao-JSON, lista em vez de objeto). A assercao enumeravel e `guardasSemCampo == 3`; um total solto tipo ">= 22" nao e prova de nada |
| V-51 | O pacote que nao confere nao fica no aparelho, e o que confere so vira opcao depois de conferido | sessao 5: aceitar um pacote real; virar 1 byte → recusa `sha256` **com o arquivo ausente da pasta**; tamanho trocado → recusa `sizeBytes` com o arquivo ausente; 4 nomes hostis recusados antes de abrir qualquer arquivo; um arquivo **fora** da pasta de prova permanece intocado. Comprovantes medidos: `pacotes escritos na pasta de prova: 6 \| recusas com motivo nomeado: 29` (o 29 e o total recontado em 28/11/2026 depois da sessao 10; a rodada que abriu esta caixa media 26) |
| V-52 | Instalar sem conferir e inexistente no tipo, nao um combinado de codigo | sessao 7: `OrdemDeInstalacao` recusa `file://`, autoridade estranha, URI cujo nome nao e o do pacote conferido e `PacoteValidado` nulo; prova por reflexao de que `PacoteValidado` e `ManifestoEco` **nao tem construtor publico** |
| V-53 | Nada do aparelho viaja no endereco do canal, e a cadencia e a medida | sessao 8: `enderecoDoManifesto()` = `https://github.com/chmulato/caracore-eco/releases/latest/download/latest.json` sem `?`, sem `#`, sem `api.github.com`, sem `imei`/`token`/numero de serie — **(re-pinado em 05/12/2026, 13:05--14:10 local; ate entao a assercao valia para `https://api.caracore.com.br/releases/eco/latest.json`; ver `docs/01` secao 15.8)**; atrasos medidos — piso 60 s, inicio 15 min, dobrando ate 24 h sem novidade, **1 h na falha** (que nao e o teto de 24 h), pedido manual furando o atraso, relogio atrasado conferindo de novo |
| V-54 | Sem chave embutida, o canal nao abre | sessao 9: `CHAVE_PUBLICA_BASE64 = ""` → `chavePublicaDoApp()` e `VerificadorDeCanal.doApp()` recusam com nome; ida e volta da publica descartavel em base64 **e com as cercas de PEM**; chave truncada e chave lixo recusadas. Esta caixa tambem prova o que a casa errou na onda: o comentario prometia tolerar o PEM e o codigo nao tolerava |
| V-55 | O codigo que so existe no celular compila contra o SDK | passo `[2/3]` dos portoes: `aparelho\` compilado contra `android-36/android.jar` → `[ok] todo arquivo de aparelho\ compila contra o SDK`. Hoje sao **tres** arquivos (`EcoBanco`, `IntentDeInstalacao`, `FaixaDeAviso`), provados pelo par `FaixaDeAviso.class` + `FaixaDeAviso$1.class` com gravacao posterior ao ultimo toque no fonte. Sem `android.jar` na maquina a linha e `[pulou]`, e `[pulou]` nao e aprovacao — nem falha. Compilar widget nao e executar widget: as classes do framework aqui sao esqueleto |
| V-56 | O pacote de prova nao virou artefato nem segredo subiu | `git status` depois da onda do canal: nada de `.apk`, `latest.json` assinado, `.pem` ou chave em nenhum caminho novo; `dist/` continua com 1 arquivo. A guarda nominal do `.gitignore` e a mesma da V-47 |
| V-60 | Loja e gateway nao podem apontar para arquivos diferentes | sessao 10, medida 28/11/2026: a string que o codigo monta (`FichaDaLoja.urlOficial("1.1.0")`) e a que o instrumento escreve a mao sao comparadas, nao copiadas uma da outra; tres anuncios recusados com o campo `apkUrl` na frase (outro nome no mesmo host da loja, host certo fora do caminho `/eco/`, `versionName` 2.0.0 apontando para o pacote da 1.1.0); e o ativo de release no repositorio **continua aceito**, porque a ancora e da loja e nao de todo host permitido |
| V-61 | `versionName` nao vira nome de caminho | sessao 10: cinco entradas recusadas por `FichaDaLoja.nomeDoPacote` com o campo `versionName` na frase — barra, `..`, espaco, vazio e 41 caracteres (o limite medido no codigo e 40). O nome do baixavel e escrito no servidor a partir deste campo, entao a guarda dele e a mesma que a linha de somas ja tem |
| V-63 | Orcamento de varredura: a cadencia que a plataforma adia e recusada, nao aceita em silencio | `ScanThrottleGuard.planejar(WIFI, 34, PRIMEIRO_PLANO, 10_000)` devolve `aprovado = false` com `intervaloEfetivoMs = 30_000` (o teto publicado e 4 varreduras por janela de 2 min), e o mesmo pedido em `SEGUNDO_PLANO_COM_SERVICO` cobra minimo 1_800_000 ms porque servico em primeiro plano **nao** compra orcamento de primeiro plano. Medido 28/11/2026 em `rodar-testes-unitarios.bat` → `OK (66 tests)`, sendo 22 casos da cartilha `ResilienciaVarreduraTest` — entre eles o ramo do Android 8.0/8.1 em segundo plano (`segundoPlanoNoAndroid80E81DaNumeroPorApp`), que e o unico lugar onde a distincao "1 por 30 minutos **por app**" versus "1 por 30 minutos **somado entre apps**" existe fora do texto do motivo. **Nota de superacao da contagem:** o `OK (66 tests)` e o placar da rodada em que ele foi escrito; a corrida passou a `OK (98 tests)` as 14:53 do mesmo dia, com a onda da faixa — os 22 casos desta cartilha e as duas assercoes acima nao mudaram |
| V-64 | Limite cadastrado que o radio nao alcanca morre antes de salvar, nao vira painel cinza | `conflitoDeJanela(padraoRecinto("SALAO"), plano de 8_000 ms)` nomeia `SALAO`, o passo `8000` e o teto `3000` (3 votos jamais cabem na janela de 6 s), e a frase diz que o painel apareceria **cinza por falta de leitura, nao por lotacao**; zona de ponto com 1 voto so devolve `null` porque `intervaloMaximoDeChegada` e `Long.MAX_VALUE`. Cartilha: `tetoDeChegadaDaZonaDeSalaoETresSegundos`, `passoLentoDentroDoPisoAindaConflitaComZonaDeSalao`, `umaAmostraSoNaoTravaCadencia`, `cadenciaRealDaPlataformaConflitaComAZoneDeSalaoEmSegundoPlano` |
| V-65 | O filtro de varredura nao expressa endereco fisico de nada | `FiltroDeVarredura.porServicoProprio` so aceita o UUID de 128 bits do servico da casa (formato `8-4-4-4-12`, entrada minuscula saida maiuscula) e recusa as tres formas de endereco (`AA:BB:CC:DD:EE:FF` e as variants) com a palavra **rotaciona** na frase, alem do numero curto de 16 bits, do UUID nulo e da escuta geral sem servico. `dependeDeEnderecoFisico()` e `false` por construcao, `criterios()` e lista imutavel, e sem tag ativa o filtro declara **mudo de proposito**. Sem catalogo nulo o construtor recusa |
| V-66 | As duas guardas de campo sao dominio puro, e nada fora da cartilha as chama | comando 6 da secao 8 de `docs/02-tecnico.md`: `grep -c "^import android"` em `ScanThrottleGuard.java` e `FiltroDeVarredura.java` = **0 / 0**, e `grep -rl "ScanThrottleGuard\|FiltroDeVarredura" android/src` devolve exatamente **3** nomes (as duas guardas + a cartilha). Quem chama a guarda na tela e no leitor de radio e onda 4/5, e esta escrito na secao 9 |
| V-69 | O canal tem dono de transporte, e o local-first dele e medido com soquete real | cartilha `ClienteDeCanalTest` (23 casos), medida 28/11/2026 dentro de `rodar-testes-unitarios.bat` → `OK (66 tests)` em 8,238 s, com um `HttpServer` real em 127.0.0.1 (sem duble de transporte no repo, e sem chamada a `api.caracore.com.br`). O que sai provado, por caso nomeado: os dois prazos (4 s conexao / 6 s leitura) com o `SocketTimeoutException` **nomeado** na frase e o `tempoDeRespostaMs()` abaixo do prazo; conexao recusada vira estado, nao excecao; 404/410 viram `CANAL_NAO_PUBLICADO` com `not_found`/`no_release` lidos do corpo de erro; HTML de portal cativo vira `RESPOSTA_INVALIDA` com `NAO_CONFERIDA` (e o cache nao e tocado); corpo acima do teto de 64 KiB vira recusa com o teto na frase; **ausencia de anuncio deixa a memoria conferida assumir a frase, recusa de anuncio nunca e engolida pela memoria** (o caso da chave estrangeira e o do arquivo de cache trocado a mao); o pedido que chega ao servidor e `GET` sem consulta, com `User-Agent` fixo `CaraCore Eco`, sem `Cookie`/`Authorization` e sem nenhum cabecalho que carregue nome de maquina; e o portao de endereco recusa http fora de volta-para-si-mesmo, `?`, `#`, usuario na URL, esquema estranho, relativo, vazio e nulo **antes** de abrir soquete. **Nota de superacao da contagem:** o `OK (66 tests)` e o placar da rodada das 14:25; na mesma data, as 14:53, a onda da faixa levou a corrida a `OK (98 tests)` com estes mesmos 23 casos dentro — ver V-70 e secao 13.11. **(Recontado em 05/12/2026: a classe tem 34 casos, com a secao 8 da porta `VersaoDoApp`, e a suite inteira fecha `OK (420 tests)` — `docs/01` secao 15.8.)** |
| V-70 | A decisao do aviso existe sem tela, e o que a tela pode escrever esta pinado caso a caso | cartilha `AvisoDeNovidadeTest` (32 casos, `Time` proprio de 0,193 s, **sem abrir soquete**), medida 28/11/2026 dentro de `rodar-testes-unitarios.bat` → `OK (98 tests)`. Sai provado, por caso nomeado: faixa e botao so aparecem em `NOVIDADE` com assinatura `CONFERIDA` e anuncio presente — as recusas (`RESPOSTA_INVALIDA`, `ASSINATURA_RECUSADA`) e as ausencias (`SEM_REDE`, `CANAL_NAO_PUBLICADO`) nunca viram popup, e o motivo delas vai nomeado para a linha do painel, jamais para o silencio; `eModal()` e `false` por construcao e nenhum metodo desta classe toca em `View`; a acao abre **exatamente** o `apkUrl` assinado (o caso do host fora da guarda da casa e o do nome de arquivo fora do canonico da loja recusam na construcao do anuncio, antes de existir aviso); o aparelho abaixo do `minVersionCode` muda o titulo sem travar nada; a memoria conferida abre a faixa e diz que foi a memoria; `SHA-256` aparece so como resumo de 12 digitos mais a origem da assinatura, e a palavra "verificado" nao sai daqui porque quem valida o arquivo e a `ConferenciaDePacote`; e `podeOferecerInstalacao` exige que a soma do `PacoteValidado` seja a soma **deste** anuncio (pacote conferido contra anuncio anterior recusa). O que fica de fora e declarado: nenhum pixel — `FaixaDeAviso` e visto apenas compilando no `[2/3]`. **Nota de superacao da contagem:** o `OK (98 tests)` e o placar da rodada das 14:53; ainda em 28/11, a onda do convite levou a corrida a `OK (142 tests)`, com estes mesmos 32 casos dentro — ver V-71 e secao 13.12 |
| V-71 | O cartao do convite escreve o que a vitrine publica, e nem uma linha a mais | cartilha `ConviteDaCasaTest` (44 casos, **sem soquete e sem `View`**) + sessao 11 do `validar-canal-atualizacao.bat` (metodo `cartaoEsuperficiePublica()`, 12 assercoes), ambos medidos 28/11/2026 na arvore congelada em 44 arquivos (`sha256sum -c` 44/44 `OK`): corrida `OK (142 tests)` → `PORTAO VERDE` e `132 verificacoes / 0 falhas` → `PORTAO VERDE`. Sai provado, por caso nomeado: `estadoInicial()` e `RECOLHIDO` (decisao datada 28/11, a tela operacional nao pode ser empurrada pelo panfleto) e recolhido sobra **exatamente uma linha**, sem botao e sem endereco; `eModal()`, `requerInternet()`, `prometeArquivo()` e `precisaDePermissao()` sao `false` por construcao e cada um tem o seu caso; `ancorarNaCasa` so aceita os dois enderecos pinados **inteiros** — o host que imita a casa, o `http` no lugar do `https` e o caminho diferente recusam com campo `url`, e a sessao 11 confere os dois enderecos contra os `href` lidos de `docs/index.html` da arvore (31.181 caracteres; **recontado na onda da vitrine, secao 13.16: 35.502 caracteres na arvore desta rodada, e e este numero que o log do canal imprime hoje**); os dois nomes longos, os dois rotulos de status e a data-alvo `08/11/2028` sao iguais letra por letra nas duas superficies, e `Release Candidate` / `lancamento final` estao **ausentes** das duas (a decisao do dono de seguir a superficie publicada, secao 12.8 item 1, virou assercao, nao preferencia estilistica); os tres numeros da legenda do painel (80 / 100 / 130) sao comparados um por um com `NivelAlerta.AVISO/CRITICO/EXTREMO`, entao se o limiar do dominio mudar a copy do cartao fica vermelha antes de virar tela; a linha do cinza carrega o "nao e vermelho, e nunca aparece como verde" da secao 9.2; a frase de independencia e a mesma medida na vitrine (V-41); e o log do cartao nunca afirma que a pagina abriu, carregou, baixou ou instalou nada — os cinco verbos estao asseridos ausentes. **Mordida medida por mutacao** (28/11): as quatro guardas trocadas de proposito deram exatamente 4 testes vermelhos, um por guarda, e a data mutada fechou a sessao 11 com `[FALHA]` + `PORTAO VERMELHO`; o fonte voltou byte a byte (`sha256` `339d18ac…`). Independencia conferida por medida, nao por assertiva: os imports de `comum\` sao somente `java.util`, `openConnection` continua em 1 linha no `src/main` inteiro e `^import android` fora de `aparelho/` continua vazio. O que fica de fora e declarado: nenhum pixel (`CartaoDeConvite` so compila), nenhuma `Activity`, nenhuma chave de configuracao guardando o recolhimento (onda 5). **Nota de superacao da contagem:** o `OK (142 tests)` e o placar da rodada do convite; na mesma data a linha de operacao levou a corrida a 161 e as alavancas e o raio a **234**, com estes mesmos 44 casos dentro — ver V-72, V-74 e secao 13.15 |
| V-73 | A linha de operacao aparece no painel local, com cor e sem sobrepor nada | **Nao medido e nao medivel hoje** (28/11/2026, onda G): a decisao e a frase ja tem dono em `dominio/LinhaDeOperacao` e 19 casos na cartilha, mas `android/src/main/java/.../ui/` tem **0 arquivos `.java`**, nao ha `AndroidManifest.xml`, `res/layout` nem projeto Gradle — entao nao existe onde colar a linha. Dependencia: ondas 4 e 5 (leitor real + telas). A emenda nao e escolher cor nova: e ligar `proximaJanela(agenda, agora)` numa `TextView` ja existente, com o `dados indisponiveis` do mesmo objeto, e medir que a linha nao tapa os contadores do painel (mesma regra de nao obstruir do cartao, secao 13.12) |

| V-72 | A linha de operacao existe sem tela, e o que ela promete ou recusa esta pinado caso a caso | cartilha `LinhaDeOperacaoTest` (19 casos) medida 28/11/2026 na arvore congelada em 47 arquivos (`sha256sum -c` 47/47), corrida `OK (161 tests) em 7,882 s` → `PORTAO VERDE`. Sai provado, por nome: dentro do turno a frase e o **fechamento** com o horario escrito (`fecha em 180 min (Almoco, ate 14:30)`), fora dele e a **abertura** (`abre em 60 min (Almoco, 11:00)`); um segundo antes de abrir **nao** diz "0 min"; o turno que atravessa a madrugada mostra o fim de hoje, e o caso so confere o rotulo e o minuto do dia no instante prometido, porque o intervalo em minutos e justamente o que o horario de verao mexe; `agenda ausente`, `agenda vazia`, `todos desligados` e `relogio quebrado` dao frases diferentes de `nenhuma janela futura agendada` — ausencia de cadastro nao e cadastro desligado; a recusa de agenda de transacao nomeia o que se procurou (`transacao`, `pedido`, `reserva`, `evento`) e **recusa escrever digito de esquema na frase**, porque `dominio/` nao le `dados/` e um "11 tabelas" ali envelheceria mudo na primeira migracao; nenhum estado escreve texto vazio ou `null`, e duas chamadas no mesmo instante dao a mesma linha, porque a linha e relida a cada tick. Limitacoes declaradas em caso proprio, nao escondidas: horizonte ate amanha (a agenda e de minuto-do-dia, nao de calendario) e periodo preso a uma zona entrando na linha global (`proximaJanela` nao recebe zona). O que fica de fora e declarado: nenhum pixel — a linha ainda nao esta em tela nenhuma, porque `ui/` tem 0 arquivos (V-73). **Nota de superacao da contagem:** o `OK (161 tests)` e o placar da rodada da linha de operacao, escrito na arvore entao congelada em 47 arquivos; na mesma data a Onda H levou a corrida a `OK (234 tests)` na arvore congelada em 45 — congelado que se reconta a cada onda, nunca herdado do vizinho — ver V-74 e secao 13.15 |
| V-74 | As duas alavancas e o raio de acao existem sem tela, e a conversao de sinal em metros esta recusada por nome | cartilhas `AlavancaDeAvaliacaoTest` (17), `RaioDeAcaoTest` (18) e `LinhaDeCoberturaTest` (38) — **73 casos novos** — medidas 28/11/2026 dentro de `rodar-testes-unitarios.bat` → `OK (234 tests)` em 7,785 s na arvore congelada em 45 arquivos (`sha256sum -c` 45/45 antes e depois), com `validar-esquema.bat` ainda em `11 tabelas criadas` / `5 visoes de leitura criadas` e `validar-canal-atualizacao.bat` em `132 verificacoes / 0 falhas`. Sai provado, por nome: o padrao da casa nao e escolha de quem escreveu a classe — Wi-Fi **desligado** com a origem na frase (`semente do esquema: wifi_vizinhos_ligado = 0`, a mesma chave pinada em `ferramentas/prova-esquema.sql:41`) e Bluetooth **ligado** como fonte primaria, porque nenhuma das 12 chaves do esquema fala de Bluetooth (contagem lida em 28/11: em 08/12 sao 15, e uma delas, `leitura_bluetooth_desejada`, e do proprio Bluetooth — ver secao 13.15); o teto do Wi-Fi e `CORROBORAR` por construcao, e pedir mais que isso devolve recusa com o nome da alavanca; `conversaoRecusada(zona)` e o unico caminho para quem pede metros a partir de sinal, e a recusa traz `propagacao` **sem numero**; metros `<= 0` e acima da trava de entrada (`METROS_MAXIMOS = 300`) recusam na porta, zona nula recusa ("a faixa calibrada e o que da sentido aos metros"); `exigeEstadoIncerto` e verdadeiro para as quatro compatibilidades que nao sao `DENTRO_DO_RAIO` e `ehIncerto()` para os seis vereditos que nao sao `CONFIRMADA`, ambos com caso que varre a enum; amostra de alavanca desligada vira `AMBIGUA` com o nome dela na frase, jamais saida confirmada; item sem cadastro, sem unidade ou inativo devolve `ITEM_NAO_CADASTRADO` com a palavra `objeto cadastrado` e sem nome de pessoa; nenhuma saida escreve texto vazio, `null` ou digito de esquema, e nenhuma escreve cor. **Varredura de mordida:** 3 alavancas x 5 estados do motor x 3 fontes, com `EnumSet` conferindo que os sete vereditos aparecem — dois deles como ausencia provada (`FORA_DO_RAIO`, `NADA_COLHENDO`), que e o lado que cartilha otimista nao escreve. O que fica de fora e declarado: nenhum pixel (V-75), nenhuma leitura da chave no disco (a camada de dados continua `58 / 7`), nenhuma persistencia do raio ou da escolha (o raio segue sem coluna; a escolha do Bluetooth passou a ser gravada em 06/12, ver secao 13.15) |
| V-75 | O cartao de cobertura aparece no painel local com as duas alavancas e o raio do item | **Nao medido e nao medivel hoje** (28/11/2026, onda H): `aparelho/CartaoDeCobertura.java` (121 linhas) existe e o portao do canal prova a unica coisa que este repo pode provar dele — ele **compila** contra `android-36\android.jar` no `[2/3]`, hoje com os **cinco** arquivos de `aparelho\`. Mas `ui/` tem **0 arquivos `.java`**, nao ha `AndroidManifest.xml` nem projeto Gradle, entao nao ha onde montar o cartao nem toque para repassar. Dependencia: ondas 4 e 5 (leitor real + telas), mesmo degrau da V-73. Quando for a hora, a medicao nao e de gosto: ligar `LinhaDeCobertura` na tela, conferir que alternar o Wi-Fi **nao** abre nem fecha sessao nenhuma, que o `raio inicial: nao declarado` aparece quando ninguem declarou, e que o cartao nao tapa os contadores do painel (mesma regra de nao obstruir do convite, secao 13.12) |
| V-76 | A vitrine explica os dois alcances, o raio e a conta aproximada sem prometer tela nem pacote | Onda I, 28/11/2026. `docs/index.html` recontado a **35.502 caracteres / 36.297 bytes / 584 linhas / sha256 `a8703325995a`**, com parser devolvendo 0 erros de aninhamento e 0 tag aberta no fim. Entraram: a sessao `#cobertura` (as duas alavancas como `.etapa`, o raio em linguagem de chao, os sete vereditos um por um e o cartao "Ate onde isto vale hoje" com tres estados), o CTA do hero movido de `#aberto` para `#cobertura` com o secundario em `#estado`, o `.sub` nomeando o que da alcance, a nav com **10** itens e `#produto` com **4** itens (`Ocupacao aproximada` e `Raio de acao por zona` na frente). Prova de que nada quebrou, medida e nao lida: as assercoes das sessoes `j` e `k` de `ferramentas/ProvaCanalAtualizacao.java` seguem verdes (`132 verificacoes / 0 falhas`) com os seis `data-campo`, `data-estado="sem-pacote"`, o host e o caminho da loja, `SHA-256`, `CERT-FINGERPRINT`, os dois enderecos e os dois nomes longos da linha CSO, `em producao`, `Em desenvolvimento`, `08/11/2028` e `funciona sozinho` presentes, e `Release Candidate`, `lancamento final` (com ou sem acento), `.apk"`, `<script`, `src="http`, `@import` e `<link rel="stylesheet"` **ausentes**. 16 links internos com **0** quebrados; 10 destinos `href` + 1 canonical conferidos um a um com `curl -sIL`: **todos 200**. A onda corrigiu tres frases da propria loja que o codigo da onda H deixou vencidas (a tela de ajustes que ainda nao existe como escolha do Wi-Fi vizinho; "O Eco mede pessoas e mesas"; "o endereco nao resolve", medido 200) e nao escreveu: numero de precisao absoluta, promessa de instalacao, nem metro atribuido ao app — o unico metro da pagina e o exemplo de chao, com a frase ao lado dizendo que o Eco nao converte forca de sinal em distancia. Fecha com o sexto instrumento (`gera-checksums.ps1` → `[NADA]`, saida **1**, `dist\` com **0** entradas sujas) e com o `sha256sum -c` reexecutado no fechamento da onda: **46 `OK` / 3 `FAILED`**, os tres apenas documento, com `docs/index.html` entre os `OK` (`a8703325995a` dos dois lados) — ou seja, o placar das cinco corridas e da mesma pagina que esta no disco. **Envio, no mesmo dia e em pedido proprio do dono:** commit `d3c3050` com os cinco caminhos do lote (+518 / −81 no total, distribuidos em `docs/00` 342/33, `docs/index.html` 111/18, `docs/02` 44/20, `BUILD.md` 20/9, `docs/01` 1/1 — soma conferida no `git diff --numstat HEAD~1 HEAD`, nao prevista), push `8336371..d3c3050`, prova de `HEAD == origin/master == git ls-remote` no mesmo hash, **0** etiquetas e `dist\` so com o `README.md`. **Superado na onda da secao 13.17 (29/11/2026):** a releitura da pagina enviada achou dois buracos de promessa — a conta aproximada parecendo nascer da forca do sinal, e as duas alavancas contadas como opcoes sem dizer o que a tela mostra quando nenhuma delas esta escutando —, a pagina do disco passou a **36.851 bytes / 590 linhas / `a82766bccfed` / 36.043 caracteres**, e o portao do canal foi reexecutado nela (`132 verificacoes / 0 falhas`, `PORTAO VERDE`, congelado `45/45 OK` antes e depois). **A correcao foi enviada** no pedido proprio do dono de 29/11/2026 as 08:41Z, commit `130bf3da076d125bae5f77eea36ae020750f8bf9` (`d3c3050..130bf3d`, quatro arquivos de texto, +199 / −31, diff de codigo vazio, `HEAD == origin/master == ls-remote`, 0 etiquetas), entao o que esta no remoto hoje e `a82766bccfed` — o `a8703325995a` desta linha e o blob de `d3c3050`, nao o de hoje, e o "dos dois lados" vale para a rodada do `gate-i`. O dominio segue `c7a75fe2498a` porque o Pages nao reconstruiu desde `2026-11-28T11:44:59Z` |
`d3c30503e9ba18c82ff156fcb4e63fabe90b6fe7` com os cinco caminhos do lote (+518 / −81, `git diff
--name-only` contra `8336371` sem nenhum arquivo de codigo), push `8336371..d3c3050` em
`refs/heads/master`, `git rev-parse HEAD` = `git rev-parse origin/master` = `git ls-remote origin
refs/heads/master`, **0** etiquetas locais e remotas, `dist/` so com o `README.md` e **[NADA]** do
sexto instrumento. O Pages segue sem construcao nova, entao a loja no ar ainda e a rodada anterior |

**AGUARDANDO HOMOLOGACAO (o artefato ainda nao existe — nao homologar por antecipacao):**

| # | O que provar | Dependencia |
|---|---|---|
| V-17 | Cor **sem comando manual**: nao ha intent, config, API ou toque que pinte o Eco | `CorEco` + `res/values/eco_semantica.xml` (onda 5) |
| V-18 | Tabela da secao 9.1 executada como funcao pura (0..0,79 verde; 0,80 amarelo; 1,00 e 1,30 vermelho; `REVISAO` neutro) | teste JUnit proposto `CorEcoTest` |
| V-19 | Vermelho nao nasce de buraco de observacao (radio mudo => neutro de qualidade, nunca verde) | `CorEcoTest` + caso de bancada com varredura parada |
| V-20 | Anti-piscada: dwell de 2 ciclos medido em trilha real de RSSI | `SintoniaRssi.relatorioDeTrilha` + novo caso no `ReplayBancada` |
| V-21 | Gaspar nunca muda de cor por lotacao; Eco nunca muda por saude do radio | teste de render/ screenshot comparativo |
| V-22 | Legibilidade a 5 m / 1 s: um operador nomeia o setor que exige acao | roteiro de bancada com aparelho fisio (a medir, com o dono nomeando participantes) |
| V-23 | Redundancia nao-cromatica: daltonismo (simulacao), brilho maximo, print P&B, TalkBack | screenshots + arvore de acessibilidade |
| V-24 | Contraste 3:1 dos tokens contra o fundo | medicao dos HEX em `eco_semantica.xml` |
| V-25 | Som jamais disparado pela cor; cor muda em silencio | `AvaliadorAlerta` + log do `ServicoLeitura` |
| V-26 | Recomposicao historica da cor a partir do arquivo SQLite (secao 9.5) | visao `v_eco_estado_por_zona` |
| V-27 | Ausencia de dependencia de nuvem no artefato | manifesto/`build.gradle` sem chaves de servico + APK sem permissao de Internet? (a decidir: LAN usa `INTERNET`, entao a prova e **ausencia de hosts externos hardcoded**, varredura de strings no APK) |
| V-28 | Sem telemetria indevida: nenhuma analitica no APK, vizinhos desligado | `grep` de pacotes + `config` default |
| V-46 | O que o painel de 463 px nao alcancou: layout largo (≥ 640 px, duas colunas no semaforo e nos cartoes CSO — a `.dupla` saiu da pagina na onda da loja sem Gaspar, entao sobram dois grids, nao tres), impressao real em PDF (inclusive o contorno dos selos, hoje fora da regra `print`), `prefers-reduced-motion` ligado no sistema e TalkBack no celular; **e, desde 28/11, o pixel da marca agora que ela e so Eco** (a chapa escura com tres arcos centralizados por transformacao geometrica) | navegador desta maquina nao tem operacao para alargar nem para imprimir (medido: `resize_page`, `set_device_metrics_override`, `emulate_media`, `print_to_pdf` = `Unsupported`; `Control+-` nao mexe no viewport). Precisa de janela larga do painel, ou do navegador do dono com F12 em 1.280 px + Ctrl+P; o TalkBack e do aparelho fisio da onda de bancada. Nesta rodada o navegador da conversa nem abriu (`tabs.new()`/`goto` penduraram, depois canceladas), entao a marca nova segue nao renderizada |
| V-48 | Fim de linha deterministico no repo publicado (`.gitattributes` da casa) | **Decisao do dono, nao executada nesta etapa** (o recorte aprovado era os 50 arquivos que ja existiam). Medido no primeiro commit, byte a byte: os tres `.bat` estao no disco com CRLF (56 CR em `compilar-e-rodar-bancada.bat`) e o **blob saiu com 0 CR** porque `core.autocrlf=true` normaliza e nao ha `.gitattributes` neste repo; `gera-checksums.ps1` ja e LF dos dois lados, entao ele nao muda. `BUILD.md` secao 9 diz que o `.bat` precisa de CRLF porque "Windows exige" — quem clona no Windows com o padrao do instalador recebe CRLF de volta e funciona, mas quem clona com `autocrlf=input` ou em Linux recebe LF. `caracore-site` e `caracore-pdv` possuem `.gitattributes` (`* text=auto eol=lf` + `.bat/.cmd/.ps1` em CRLF + binarios); `caracore-mascote` e este repo nao possuem. Fechar isto e acrescentar o arquivo e reexecutar o `dry-run` da guarda |
| V-37 | O Pages serve o dominio: `curl -sI https://eco.caracore.com.br/` devolve 200 e o `CNAME` | **FECHADO na noite de 28/11/2026, medido nesta onda:** `eco.caracore.com.br` = 200, `Server: GitHub.com`, 26.166 bytes, sha256 `c7a75fe2498a` igual ao blob de `docs/index.html` em `origin/master`; `/CNAME` = 200; `/.nojekyll` = 200; caminho inventado = 404 (descarta parking de registro); API `repos/chmulato/caracore-eco/pages` = `status: built` com `cname: eco.caracore.com.br`, nao mais 404. **Ressalva que nao e deste item:** o que o dominio serve e o `master` enviado, nao a arvore deste disco — a pagina publicada ainda tem a dupla e ainda diz que o endereco "nao resolve". Ver secoes 12.7 e 13.13. **Re-medido na onda da vitrine (secao 13.16), no mesmo dia:** a igualdade com `origin/master` deixou de valer — o remoto ja e `8336371` (blob da pagina: 29.598 bytes / `17213d48b42e`) e o dominio continua devolvendo `c7a75fe2498a`, que e o blob de `898546d`. A unica execucao de `pages-build-deployment` do repositorio e a de `2026-11-28T11:44:59Z`, head `898546d7`, e a API segue em `status: built` com `build_type: workflow`. A ressalva antiga ("o envio do que esta no disco") virou outra coisa: o push aconteceu e o Pages e que nao reconstroi desde entao. Pedir a reconstricao e decisao do dono. **Re-medido depois do push do lote da vitrine (ainda 28/11):** o remoto agora e `d3c3050` e o blob de `docs/index.html` la e o do disco (36.297 bytes / `a8703325995a`, 584 linhas, `id="cobertura"` presente, zero "gaspar"); o dominio segue servindo `c7a75fe2498a` (26.166 bytes, com a dupla e com a frase "ele nao resolve"), e `GET /repos/chmulato/caracore-eco/pages/builds` continua com **uma** construcao (`2026-11-28T11:44:59Z`, `898546d7`). A parte "esta no remoto" desta caixa esta fechada; falta so a construcao |
| V-38 | Primeira release traz `.apk` + `SHA256SUMS.txt` + `CERT-FINGERPRINT.txt` com o `CN` da chave da casa (e nao `Android Debug`), e a pagina passa a apontar para o arquivo medido | Gradle (secao 15, item 6) + chave de liberacao do Eco (custodia do dono; criar, assinar e publicar sao do Release Builder, secao 13.20). Medido em 28/11 como tecnica: `apksigner.bat verify --print-certs` num `.apk` real le o certificado sem instalar nada |
| V-44 | O Eco entra na Central de downloads com versao, SHA-256 e ressalva de homologacao — e so depois disso a vitrine ganha link de download | Gradle + chave + publicacao pelo Release Builder, com autorizacao do dono (secao 13.20). A vitrine ja aponta para a central como caminho, sem fingir que la existe arquivo |
| V-45 | Quando a linha CSO promover o Transportes, os selos da vitrine do Eco sao reescritos no mesmo ciclo | Envelhecimento deliberado: a caixa so fecha com uma leitura nova de `disponibilidade.html`. Recheca a cada toque na pagina do Eco |
| V-57 | O canal serve o manifesto de verdade, e o aparelho o aceita pela rede | **Nao medido e nao medivel hoje** (28/11/2026, reescrito na onda do cliente): o transporte ja tem dono no codigo (`ClienteDeCanal`) e a cartilha JUnit dele roda com soquete real contra 127.0.0.1, mas **nenhuma prova deste repo chama `api.caracore.com.br`** — nem o instrumento das 132 verificacoes (recontado 28/11 na onda do convite; era 120), que continua montando e assinando o corpo na maquina. O que falta para esta linha fechar: a chave real do Eco (docs/01 secao 5), publicar no gateway (docs/01, D-2; chave privada e gateway sao do Release Builder, secao 13.20) e um `.apk` assinado pela casa; o item 11 da fila de docs/01 secao 13 e justamente a primeira chamada real medida. Continua fora de prova um gateway mal configurado (TLS, `Content-Type`, CDN segurando `latest.json` velho) e o stack de rede do Android, que a bancada nao reproduz |
| V-58 | Instalar por cima do app ja instalado mantem o banco SQLite | aparelho fisico + certificado da casa. A regra esta escrita (docs/01 secao 10: `CERT-FINGERPRINT.txt` junto do primeiro `.apk`, nenhum `force-install`, nenhum metodo que chame `deleteDatabase`/`pm clear`), mas quem prova e o Android, nao a bancada |
| V-59 | `Ed25519` existe na caixa de seguranca do aparelho alvo | decisao aberta D-1 (docs/01 secao 8): `minSdk` 33 **ou** Conscrypt **ou** Tink. Hoje, abaixo de API 33, o comportamento correto medido e a recusa com nome (`NoSuchAlgorithmException` embrulhada em `RecusaCanal`) — o app fica na versao que tem, e isso nao e defeito |
| V-67 | O adiamento real da varredura pelo sistema, e o resultado velho que a chamada devolve | **Nao medido e nao medivel sem aparelho** (28/11/2026): `ScanThrottleGuard` reproduz o numero publicado pela plataforma e recusa a cadencia que nao cabe nele, mas quem adia a varredura e o fabricante. Precisa da onda de bancada com aparelho fisico: pedir varreduras acima do teto em primeiro plano, ler no `logcat` a recusa (`throttled because of too many scans in a short time`) e conferir se o `getScanResults()` devolveu leitura de uma varredura anterior. A cartilha prova a conta, nao o radio |
| V-68 | O servico em primeiro plano do Eco abre com tipo valido e com a notificacao visivel | depende do `AndroidManifest.xml` e do servico, que ainda nao existem na arvore (onda 5). Regras, permissas (`FOREGROUND_SERVICE_CONNECTED_DEVICE` + condicao de capacidade) e a armadilha do `MissingForegroundServiceTypeException` ao mirar API 34 estao transcritos com URL e data em docs/02 secao 4.7 — a pagina da casa nao prova que o app cumpre |
| V-77 | O `.apk` empacotado carrega a regra D6, e os cinco portoes sao verdes **no SHA do pacote** | **Nao medido e nao medivel hoje** (29/11, etapa de prontidao -- secao 13.23 e `BUILD.md` secoes 10.2 e 10.3): o `HEAD` (`60ebc3a`) tem **0** ocorrencias de `contarBuracoDeEmenda` e **0** de `emendaComposta`, entao empacotar hoje daria um artefato sem a regra e sem a camada verde. Depende de envio autorizado do lote (paragrafo final da secao 13.21) e do projeto Gradle. A caixa **P-7** do checklist do Eco Validator fecha isto, com `git rev-parse HEAD` e o `sha256sum` de cada log no relatorio |
| V-78 | Existe o que abrir no celular, e o produto liga o motor ao banco do telefone | **Nao medido e nao medivel hoje** (29/11, medido em `BUILD.md` 10.1): **0** ocorrencias de `extends Activity`/`Service`/`Application`/`BroadcastReceiver` em `android/src/main`, `sensor/` e `ui/` com **0** arquivos, `res` com **0** arquivos, e `new ProjetorBanco(`/`new RecomposerBanco(`/`new EcoBanco(` sem nenhum chamado de produto. Depende das ondas 4 e 5 e do item 4 da lista `BUILD.md` 10.2. As caixas **P-3** (identidade lida no manifesto do pacote) e **P-4** (instalacao por cima sem `pm clear`) so fazem sentido depois disso. **Re-medido em 30/11/2026, na onda do crash (secao 13.27):** ja ha o que abrir e o fio ja roda no aparelho — AVD `eco-qa-33` (API 33), APK debug `caracore-eco-debug.apk` de 319.284 bytes (`sha256 a6291d38…72a5ad6`) instalado do zero, `am start` da `TelaOperacaoLocal` com `Status: ok` / `LaunchState: COLD` / 2.953 ms, `topResumedActivity` na propria tela, **0** `FATAL EXCEPTION` no logcat desde o start, **nenhuma** entrada nova no dropbox e o `caracore_eco.db` do app com 12 tabelas, 5 visoes, 1 gatilho, `user_version = 1` e os padroes semeados. O que segue aberto nesta caixa: **aparelho fisico** (o AVD nao mede disco real nem lock sob radio) e as duas caixas do dono, P-3 e P-4 |
| V-79 | A abertura do banco no Android nao estoura, e a rota `execSQL` x `rawQuery` tem cartilha reexecutavel | **Medido em 30/11/2026** (secao 13.27): `./gradlew connectedDebugAndroidTest` no AVD `eco-qa-33` → `tests="9" failures="0" errors="0" skipped="1"` em 1,956 s; o pulo e o `RETURNING`, que o SQLite 3.32.2 do API 33 nem compila. A prova roda com `androidx.test:runner` + `kotlin-stdlib` no escopo `androidTest` (0 ocorrencias de `kotlin` nos `classes*.dex` do APK do app). Continua fora: motor SQLite >= 3.35 (o caso volta de pulado para executado) e aparelho fisico |

O que **mudou de caixa nestas seis rodadas**: V-29..V-35 entraram como ja mediaveis porque o
objeto deles existe no disco (pagina, manifesto, guarda do `.gitignore`); V-36..V-38 entraram como
`AGUARDANDO` porque dependem de navegador, de publicacao e de chave. Na rodada da vitrine CSO
entraram V-39..V-43 (mediaveis hoje: hosts, frases-fonte, independencia, central e contraste dos
selos) e V-44..V-45 (`AGUARDANDO`: presenca na Central de downloads e re-leitura do status do
Transportes). **Na rodada do navegador, V-36 foi dividida e isso esta declarado aqui:** a parte que
dependia so de abrir a pagina foi medida, e a caixa subiu para o grupo `Ja medivel hoje`
(secao 12.9); o que ficou de fora
(janela larga, PDF de impressao, `prefers-reduced-motion` no sistema, TalkBack) nao foi varrido para
dentro da caixa promovida — virou V-46, nova, em `AGUARDANDO`. **Na rodada do primeiro push**
entraram V-47 (mediavel: remoto == disco, guarda do `dry-run`, arquivo servido com o mesmo SHA) e
V-48 (`AGUARDANDO`: decisao do `.gitattributes`, que nao estava no recorte aprovado). **Na rodada do
canal de atualizacao** entraram V-49..V-56 (mediaveis hoje, no `validar-canal-atualizacao.bat`:
assinatura sobre os bytes recebidos, espelho aberto ignorado, recusa com campo nomeado, pacote que
nao confere apagado antes de virar opcao, guarda de tipo, cadencia sem identificador do aparelho, o
`[pulou]` honesto do SDK e a ausencia de artefato/segredo no `git status`) e V-57..V-59
(`AGUARDANDO`: o pedido pela rede de verdade, a instalacao por cima do app ja instalado e o provedor
Ed25519 do aparelho — os tres dependem de chave real, de `minSdk` decidido e de aparelho fisico, e
nada disso pode ser homologado pela leitura do codigo). Nenhuma outra
caixa antiga (V-01..V-35, V-39..V-43) foi rebaixada; V-43 ganhou a recontagem no navegador e V-37
perdeu a dependencia "repo nao existe" sem mudar de veredito — continua `AGUARDANDO` porque Pages e
registro seguem atos do dono. A rodada do canal **nao** mexeu em V-14/V-15/V-16 (guardas do banco e
LGPD de escrita): elas continuam presas ao `validar-esquema.bat`, que segue verde, e ao
`validar-camada-dados.bat`, que segue vermelho por causa da onda 3, nao por causa do canal.
**Na rodada da resiliencia de campo** entraram V-63..V-66 (mediaveis hoje, na cartilha
`ResilienciaVarreduraTest` dentro de `rodar-testes-unitarios.bat`: o orcamento de varredura, o
conflito do limite cadastrado com as janelas da zona, o filtro que nao expressa endereco fisico e
o dominio puro das duas guardas) e V-67..V-68 (`AGUARDANDO`: o adiamento real da varredura pelo
fabricante, o resultado velho devolvido pelo `getScanResults()` e o servico em primeiro plano com
tipo valido e notificacao visivel — os tres dependem de aparelho fisico e de `AndroidManifest.xml`,
e nenhum deles pode ser homologado pela conta feita na bancada).

### 13.19 Fronteira de custodia: a vitrine passa ao Site Builder e o Eco Builder fica no nucleo (29/11/2026)

**A regra, datada.** A partir de 29/11/2026 a superficie publica desta loja tem outro dono. Toda
gestao visual, texto comercial, chamada para a acao (CTA), apresentacao do mascote e paginas
publicas de `eco.caracore.com.br` — `docs/index.html` e qualquer outro arquivo da vitrine — passam
a ser custodia **exclusiva do Site Builder**. O Eco Builder nao edita, nao refatora, nao
sobrescreve e nao propoe mudanca nesses arquivos, **mesmo quando enxerga um ajuste de texto ou de
layout**. Se notar uma dependencia tecnica que bata na pagina publica, ele reporta a observacao e
para ai; a execucao e de quem custodia a superficie.

**O que continua sendo do Eco Builder.** A engenharia do produto: o dominio Java 8 sem importa
do Android, a camada de dados, o canal de atualizacao, os instrumentos de bancada, a arquitetura
local-first, a Regra de Longevidade (2026-2036) e a Retrocompatibilidade de Dados, e os textos
internos (`BUILD.md`, este `docs/00`, `docs/02`) **apenas nas suas secoes tecnicas** — a copy da
vitrine nao se discute aqui dentro por cima, ela se discute com quem a custodia.

**O que a pagina publica tem a ver com o portao (observacao tecnica, nenhuma edicao).**
`ferramentas/ProvaCanalAtualizacao.java` le a vitrine como prova: `docs/index.html` em `:645` e
`dist/README.md` em `:646`, e `docs/index.html` outra vez em `:707`. As duas sessoes que nascem
dessas leituras sao as anotadas `j` (`:681`, loja e gateway apontando para o mesmo arquivo) e `k`
(`:755`, o que o cartao do app escreve sobre a linha CSO). Consequencia pratica, medida nesta
rodada: uma reescrita comercial da pagina pode deixar o portao dos **132** vermelhos sem que
exista defeito nenhum de produto — o vermelho ai e um aviso de que a superficie mudou de mao, nao
de que o codigo quebrou. Quem reescreve a pagina **nao** deve mexer no instrumento, e o Eco
Builder, ao receber um vermelho desses, nomeia a sessao e devolve a decisao ao dono: ajustar a
pagina ou ajustar o literal pinado. O caminho inverso tambem vale: nenhuma mudanca de codigo desta
casa altera `docs/index.html` sem pedido.

**Estado medido no dia da fronteira.** O blob de `docs/index.html` no tronco e no disco e
`67905f3665ab` / 35.884 bytes (conferido `git show HEAD:docs/index.html` contra o arquivo do disco,
somando os dois lados); os 45 arquivos tecnicos estao no tronco desde `7501f35`, enviado no mesmo
dia; o `git status --porcelain -uall` desta rodada so contem os textos internos que escrevem esta
secao. Etiquetas: **0** no disco e **0** no remoto. Pages continua com **uma** construcao
(`2026-11-28T11:44:59Z`) e o dominio servindo `c7a75fe2498a` / 26.166 bytes — pedir a
reconstrucao segue ato do dono, e a vitrine que ele sobe e a que o Site Builder custodia.

**O que esta secao nao decide.** Se a pagina precisa ou nao de algum ajuste: isso e leitura de quem
a custodia. E ela nao reabre nada ja fechado: os numeradores do portao, os literais pinados e as
sessoes `j` / `k` continuam como foram medidos.

### 13.20 Fronteira de release: publicar pacote e assinar manifesto passam ao Release Builder (29/11/2026)

**A regra, datada.** Desde 29/11/2026 o controle de releases, o manifesto de atualizacao e a
publicacao de release e de gateway sao delegados ao **Release Builder**. O Eco Builder nao gerencia
release, nao publica pacote, nao assina manifesto, nao toca catalogo de download e **nao acessa
chave privada Ed25519** — nem a do Eco, nem a de outro produto da casa. O que continua sendo do Eco
Builder e o nucleo tecnico: o dominio Java 8, a camada de dados, o **cliente** do canal (leitura,
cache, conferencia e recusa do que chegar), os instrumentos de bancada, os 45 arquivos do lote
tecnico (ja no tronco desde `7501f35`) e a documentacao tecnica interna, sempre sob a Regra de
Longevidade (2026-2036) e a Retrocompatibilidade de Dados.

**Por que a fronteira nova nao solta o contrato.** O que o Release Builder publicar do outro lado
da rede e lido por codigo desta casa: `ManifestoEco` decide quais campos existem,
`VerificadorDeCanal` confere a assinatura sobre os bytes recebidos e `RecusaCanal` devolve o nome
do campo quando falta. Entao a delegacao muda **quem executa**, nao **o que o aparelho aceita** — e
e isso que mantem a Regra de Longevidade dentro do meu escopo mesmo depois de tirar a publicacao
dele. Se um manifesto publicado la fora nao couber no leitura daqui, o aparelho recusa com nome: a
recusa e minha para consertar, o anuncio la fora e do Release Builder.

**Estado medido no dia da delegacao (nenhum dos dois lados violado).**

| O que foi conferido | Como foi medido | Resultado |
|---|---|---|
| Material privado dentro do codigo | `grep` de `PKCS8`, `getPrivate`, `BEGIN .*PRIVATE`, `KeyPairGenerator` em `android/src/main/java` | **0** ocorrencias |
| O que a classe da chave expoe | `atualizacao/ChaveDoCanal.java`: comentario `:11`, campo `CHAVE_PUBLICA_BASE64` vazio em `:38`, `ALGORITMO = "Ed25519"` em `:41`, `chavePublicaDoApp()` recusando com nome em `:56`-`:59` | so chave **publica**; sem chave embutida, o canal se recusa a abrir |
| Arquivo de chave ou artefato versionado | `git ls-files` casando `.jks`, `.keystore`, `.pem`, `.p12`, `.apk`, `secret`, `latest.json` | **0** arquivos |
| Chave do Eco nos depositos da casa | listagem de nome em `E:\CC_KEYS` e `Documents\caracore-chaves`, **sem ler conteudo de arquivo nenhum** | pastas existem (5 e 1 itens); **nenhum** nome com `eco`; a que existe e a do Gaspar, de outro produto |
| Vitrine e superficies alheias nesta rodada | `git status` por caminho + sumario de cada arquivo | `docs/CNAME`, `docs/.nojekyll` e `dist/README.md` com disco == tronco; `docs/index.html` esta sujo na arvore **por edicao do Site Builder**, e nenhum bloco do meu diff toca esse arquivo |

**O que isto muda nas caixas antigas.** V-38 (primeira release com `.apk`, `SHA256SUMS.txt` e
`CERT-FINGERPRINT.txt`), V-44 (Central de downloads) e V-57 (o manifesto servido de verdade) deixam
de ler como "o dono executa" e passam a ler como **"o dono autoriza, o Release Builder executa"**.
A autorizacao continua sendo do dono — o que mudou foi a mao, nao o portao. Os passos 12 a 15 da
secao 15 vao receber a mesma anotacao.

**O que esta secao nao muda, e continua valido.** Nenhuma etiqueta no disco ou no remoto, nenhuma
release criada, nenhum `.apk` em `dist/`, nenhuma reconstrucao do Pages pedida: medido hoje, **0**
etiquetas dos dois lados, `dist/` so com `README.md`, Pages com **uma** unica construcao
(`2026-11-28T11:44:59Z`) e o dominio servindo `c7a75fe2498a`. Nada do que a delegacao traz foi
executado, porque o despacho desta rodada nao autoriza execucao de release nenhuma.

**Limitacao declarada.** Esta fronteira e de processo, nao tecnica: nenhum guardiao neste repo
impede o Eco Builder de publicar uma release. O que impede e o despacho do dono, e por isso a regra
fica escrita aqui dentro — quem chegar depois de mim precisa ler que a publicacao tem outro dono,
e que a chave privada nao entra nesta arvore por mao nenhuma.

### 13.21 Regra D6: o buraco de emenda vira tempo cego, e a equacao 4.5 fecha (29/11/2026)

**A premissa do despacho estava vencida, e foi medida antes de executar.** O pedido mandava localizar
"o registro da Decisao 6" neste documento. Medido com `grep -rniE 'decis[ãa]o 6'` em `docs/*.md`,
`BUILD.md` e `README.md`: **0** ocorrencias. Em `*.java` eram **3**, todas comentario do proprio
instrumento, e nenhuma delas apontava para texto que existisse. A etiqueta era apenas o apelido do que o
portao imprimia como `[decisao aberta]`. O registro nasce aqui, datado, e as citacoes passam a
apontar para esta secao. A "Decisao 4" citada no mesmo bloco e outra coisa, e ela existe: e o item 4
da lista numerada do cabecalho de `dados/EsquemaBanco.java`. As duas citacoes que diziam apenas "Decisao
4" agora nomeiam o arquivo, para nao virarem fantasma como a de cima virou.

**A regra.** Os segundos entre a saida que a maquina retractou e a reafirmacao que reabriu a visita
sao **tempo cego da visita** — nem termo de zona, nem tempo observado. O motivo e um so: naquele
trecho nenhum sinal afirmou presenca na area; a unidade estava marcada como fora e voltou.

1. A conta vive em `dominio/Sessao.contarBuracoDeEmenda(saidaRetractada, reafirmacao)`: soma em
   `tempoCegoMs` e espelha em `tempoEmendaCegoMs`, para a tela de sintonia poder dizer quanto do
   cego foi buraco de radio e quanto foi a maquina mudando de ideia.
2. Ao vivo quem chama e `reabrirParaEmenda`; no arquivo quem chama e
   `dados/RecomposerBanco.replaySilencios`. E o **mesmo metodo** nos dois caminhos, entao memoria e
   replay chegam ao mesmo numero sem que um leia o do outro.
3. So zona de tipo `AREA`, e o tipo vem da tabela `zona` — nao da zona em que a visita foi
   encontrada: ponto reavistado nao retracta saida nenhuma, e uma visita que terminasse num ponto
   nao deixaria de cobrar o buraco da area onde ele se abriu.
4. Consequencia na equacao 4.5, agora asserida e nao anotada: `T_res = soma_dos_termos +
   buraco_de_emenda`, com `buraco_de_emenda <= tempo_cego_ms`.

**Por que nao ha migracao nenhuma.** Nenhuma coluna nova, nenhum `VERSAO` movido, nenhuma tabela:
`tempoEmendaCegoMs` e contabilidade de memoria derivada de linhas de `transicao` que ja existiam, e a
coluna gravada continua sendo `tempo_cego_ms` (que agora passa a incluir o buraco). `contador_emendas`
continua sendo a procedencia, nao a conta. Prova de ausencias: `dados/EsquemaBanco.java` nao esta na
lista de arquivos sujos desta rodada (`git status --short`), e o portao do esquema segue `11 tabelas
criadas` / `5 visoes de leitura criadas` com `26 provas / zero falhas`.

**O que foi medido na arvore (29/11/2026, logs em `ferramentas\out\gate-k\`):**

| Conferido | Como | Resultado |
|---|---|---|
| A sobra da conta e o buraco que as transicoes declaram | `buracoDeEmendaSql` (SQL puro) x `residuoDaConta`, visita por visita | `S1`: `T_res=138s`, termos `110s`, buraco `28s` — a linha impressa passou de `[decisao aberta]` para `[regra D6]` |
| Memoria e arquivo carregam o mesmo numero | `Sessao.tempoEmendaCegoMs()` x SQL | `[ok] regra D6: o buraco de emenda que a memoria carrega e o que as transicoes declaram (memoria=28s, arquivo=28s)` |
| O buraco mora dentro do cego | soma dos buracos x `SUM(tempo_cego_ms)` | `[ok] regra D6: o buraco de emenda mora dentro do tempo cego, nao fora dele (emenda=28s de 122s cegos)` |
| A coluna gravada e a recomposta, campo por campo | sessao 4 do portao (`idaEVoltaVisitas`) | `recomposto=122000 coluna=122000` e `0 de 5 visita(s) divergente(s)` |
| O portao inteiro | contagem impressa no fim do log | `verificacoes: 81 \| falhas: 0` → `PORTAO VERDE`, exit 0 (eram `79 \| 0` na rodada das 6 causas no mesmo dia e `58 \| 7` na de 28/11) |
| A assercao nova tem mordida | mutacao temporaria: os dois `+=` de `contarBuracoDeEmenda` viraram `+= 0L`, log `t6-mutacao-unitarios.log` | `MotorResidenciaBancadaTest.reentradaRapidaEmendaEUnaUmaUnicaVisita` ficou **vermelho** com `a emenda cobra o trecho entre a saida retractada e a reafirmacao` (`:136`); `Tests run: 234, Failures: 1`. Revertida a mutacao, o portao voltou a verde |
| A cartilha do dominio nao mudou de tamanho | `rodar-testes-unitarios.bat` | `OK (234 tests)` — os 4 assert entraram dentro de um caso que ja existia, nenhum `.bat` foi tocado |

**Nota de superacao (29/11 a tarde, secao 13.22).** As duas ultimas linhas sao o placar da rodada da
manha, nao o de hoje: a cartilha do dominio ganhou cinco casos compostos e passou a `OK (239 tests)`, e
o portao da camada ganhou quinze verificacoes e passou a `verificacoes: 96 | falhas: 0`. O `S1` das
linhas acima continua sendo a emenda de uma zona so, que e o caso que aquela rodada mediu.

**Onde isso aparece na tela.** `duracaoObservadaMs` continua `duracaoMs - tempoCegoMs`, entao o numero
que o gestor compara com a media do recinto ja nao conta o buraco como presenca. No `S1` da prova, 122 s
de cego em 138 s de residencia sao 88% do tempo — acima dos 30% que `Sessao.estaSuspeita` usa —, entao
a visita cai na tela de sintonia, que e o lugar onde a maquina diz em voz alta que mudou de ideia.
Declarado como o que e: os 88% sao aritmetica dos dois numeros medidos acima, e `estaSuspeita` nao e
asserido por nome para o `S1` em nenhum instrumento.

**O que esta secao venceu, e onde foi reescrito.** `BUILD.md` secao 2 (a linha do instrumento e o
bullet "quando um deles fica vermelho") e o paragrafo do gate do lote tecnico; `docs/01` (a linha da
camada na tabela da onda do cliente e a nota do diagnostico errado); `docs/02` secao 7 (a tabela dos
instrumentos), as duas linhas "hoje 58/7", a justificativa de deixar o constante `CHAVE_ULTRA_BAHIA`
sem renomear e o item 4 da frente; `docs/00` (a linha do portao na tabela da secao 4, a regra do
cartao na secao 13.12, a ancora da secao 13.19 e os itens 1 e 7 da secao 15). Medido antes de editar,
o numero de mencoes ao `58 / 7` era **29 linhas em quatro arquivos**, nao as 6 do despacho — as
tabelas **datadas** das ondas de 28/11 (secoes 13.10 a 13.18, o paragrafo da Onda G, o `58 / 7` do
blob de `7501f35`) ficaram como estao porque descrevem a rodada em que foram escritas: o que mudou
foi o estado de hoje, nao a historia.

**Limitacao declarada.** Um arquivo escrito por build anterior guarda `tempo_cego_ms` **sem** o buraco
de emenda — na prova de 28/11 a soma da casa era 94 s; com a regra, 122 s. Reler essa base com o
codigo de hoje faz a recomposicao discordar da coluna, e o portao "toda visita recomposta bate com a
linha do arquivo, campo por campo" acusa — que e exatamente o comportamento pedido: a coluna e um
resumo, e quem decide e o replay das linhas de `transicao`. Nada disso atingiu base de ninguem:
medido hoje, **0** etiquetas, **0** releases e **0** `.apk` publicados, entao nao existe arquivo nesse
formato fora da maquina de quem desenvolve.

**Onde eu errei nesta rodada, e como foi corrigido.** Escrevi duas frases afirmando que o `EcoBanco`
do celular nao existia (aqui e no item 1 da secao 15). Ele existe: `aparelho/EcoBanco.java`, 4 arquivos
em `dados/` e nenhum `SQLiteOpenHelper` fora dele — a frase errada ia no lugar da verdadeira, que e "o
helper existe mas so e exercitado num telefone de verdade". E o inventario de acentos: a casa pede
prosa sem acento nas secoes novas de `docs/00`, e eu escrevi `so` como `só` em duas linhas desta secao.
Corrigido nesta mesma passada, medido por `grep -cP` antes e depois.

**O que esta secao nao fecha.** O tronco continua com `58 / 7` ate o dono autorizar o envio (nada foi
commitado nesta rodada); remedido em 29/11 a tarde (secao 13.22): o `HEAD` de agora e `60ebc3a`, **cinco**
commits depois de `7501f35`, e os cinco mexem so em vitrine (`docs/index.html`, `docs/assets/`),
`README.md` e `.github/workflows/` — o blob de `ferramentas/ProvaCamadaDados.java` e identico nos dois
refs (`e608777`), entao o numero do tronco nao mudou de verdade. o `EcoBanco` do celular continua recusando migracao em voz alta
(`aparelho/EcoBanco.java:125-128` lanca `UnsupportedOperationException`; pinos lidos do arquivo em 30/11/2026); `CHAVE_ULTRA_BAHIA` segue com
nome diferente da string que guarda; e as 22 linhas de codigo com acento contra a convencao ASCII da
casa continuam no inventario de `docs/02`.

### 13.22 Bancada composta: duas areas, ponto no meio do caminho e o replay que cobrava de menos (29/11/2026)

A rodada nao inventou regra nenhuma. Ela fez o que a loja faz num dia cheio -- cliente que e visto
duas vezes na mesma visita, cliente que sai da area e e reavistado em outro ponto, ponto que aparece
quando a visita ja estava fechada, radio que emudece de verdade -- e cobrou a conta pelos tres
caminhos que a casa tem: a memoria do motor, a recomposicao do arquivo (`RecomposerBanco`) e o SQL
que so le as decisoes gravadas. **Tres defeitos apareceram, e os tres estavam no caminho do arquivo,
nao na regra.** Nenhum deles mudaria o numero que a tela mostra enquanto o app esta aberto: so quando
o celular reinicia.

**O que foi escrito.** Cinco casos novos na cartilha do dominio
(`android/src/test/.../MotorResidenciaBancadaTest.java`, de 13 para **18** `@Test`, corrida de
**234** para **239** testes): duas emendas na mesma visita somam os dois buracos (40 s); emenda vinda
de OUTRA area continua sendo a mesma visita e cobra o buraco (20 s); reafirmacao com a visita ja
aberta conta emenda e nao cobra buraco (0 s); buraco de emenda misturado com perda real nao e cobrado
duas vezes (o buraco de emenda fica dentro do tempo cego, 20 s dentro de 78 s); relogio virado para
tras nao cobra buraco negativo. Na prova da camada entrou a secao 13 (`emendaComposta()`), com **15**
verificacoes novas (de **81** para **96**), incluindo a equacao 4.5 conferida termo a termo pelo
caminho do arquivo.

**Os tres defeitos e a medida de cada um** (log vermelho `ferramentas\out\gate-k\t10-camada-antes.log`,
verde `t10-camada-depois.log`):

1. **`RecomposerBanco.replaySilencios` pareava saida e entrada so dentro da mesma zona.** Cobrava
   `36 s` onde a memoria cobrava `56 s` -- sumia o trecho retractado do cliente que saiu da area e
   foi reavistado na varanda. Ao vivo a chave da emenda e a **etiqueta** (`fechadasRecentesPorTag`),
   nunca a zona; o replay passou a consumir a saida retractada do mesmo jeito.
2. **`ProjetorBanco.sessaoRetomada` gravava a `RECUPERACAO` sem amarrar a visita**, enquanto
   `sessaoSuspensa` amarrava a `PERDA`. Resultado medido: o replay de MESA10 cobrava `104 s` de
   buraco de sinal contra os `94 s` da memoria -- os `10 s` a mais eram o trecho reavistado que o
   arquivo nao sabia que tinha voltado, empurrado ate a saida. A recobracao passa a ser vinculada, e
   o buraco de sinal fecha na hora em que o radio voltou.
3. **O oraculo SQL (`buracoDeEmendaSql`) pedia saida da mesma zona e nao exigia que ela fosse o
   antecedente imediato.** Marcava `36 s` onde a memoria marcava `56 s`, e deixaria duas entradas
   seguidas pagarem o mesmo buraco duas vezes. Passou a somar so a entrada de area cujo antecedente
   imediato entre decisoes de area for uma saida -- que e o que o dominio faz.

**Mordida provada.** Nao basta o verde: cada assertiva nova foi batida com mutacao temporaria,
revertida e conferida por hash (`ferramentas\out\gate-k\mut\`). Mutacao A -- `contarBuracoDeEmenda`
sem cobrar -- vermelha **5** testes da cartilha (os quatro novos dependentes da regra mais
`reentradaRapidaEmendaEUnaUmaUnicaVisita`) e **4** verificacoes da secao 13. Mutacao B -- guardado so
o relogio negativo, deixando `reafirmacao <= saidaRetractada` passar -- vermelha **exatamente 1**
teste (`relogioViradoParaTrasNaoCobraBuracoNegativo`). Mutacao C -- tirado o `return` da reafirmacao
com a visita aberta -- vermelha **exatamente 1** (`reafirmacaoComAVisitaAbertaContaEmendaMasNaoCobraBuraco`).
Depois do revert, `sha256sum -c` devolveu `OK` nos tres arquivos mutados e o `git diff` de
`MotorResidencia.java` voltou a ser so o lote das rodadas anteriores.

**O que esta rodada nao tocou.** Zero alteracao de esquema: `EsquemaBanco.java` esta byte a byte igual
ao do `HEAD` (blob `160b9bf6`, `git diff --numstat` vazio), `VERSAO` continua `1` na linha 42, e o
portao do esquema segue com as mesmas 26 provas. Nenhum `.apk`, nenhuma chave, nenhum commit, nenhum
push -- e nada de `docs/index.html`, `README.md` ou `docs/assets/`, que sao da frente da vitrine.
`ASCII` medido nos arquivos tocados por `grep -cP '[^\x00-\x7F]'`: **0** linhas em
`MotorResidenciaBancadaTest.java`, `ProvaCamadaDados.java`, `RecomposerBanco.java` e
`ProjetorBanco.java`. As duas linhas com acento que continuam em `Sessao.java:11` e
`MotorResidencia.java:89` sao as mesmas do `HEAD` (contagem conferida nos dois), entrada do
inventario de `docs/02`, nao desta rodada.

**Reexecucao na arvore congelada (14:07--14:10 local).** A lista de congelados e o lote: **11** caminhos
-- 7 `.java` (os quatro de `android/src/main`, a cartilha do dominio, `ExecutorSqlite3.java` e
`ProvaCamadaDados.java`) e 4 `.md` (`BUILD.md`, `docs/00`, `docs/01`, `docs/02`) -- pinados em
`ferramentas\out\gate-k\t11-congelado.sha256` antes do disparo e conferidos depois: **11/11 `OK`**, com
nenhum arquivo movido durante as cinco corridas. Placar, todos com saida 0 e log em
`ferramentas\out\gate-k\`: camada `verificacoes: 96 | falhas: 0` (`t11-camada.log`), esquema
`26 provas / zero falhas` (`t11-esquema.log`), canal `132 | 0` com `[ok] todo arquivo de aparelho\
compila contra o SDK` (`t11-canal.log`), unitarios `OK (239 tests)` em `Time: 7,704`
(`t11-unitarios.log`), bancada `66 | 0` (`t11-bancada.log`). Os unicos caminhos do lote que mudaram
depois disso sao documentos: `docs/00` e `BUILD.md`, que registram a propria reexecucao, e `docs/01`,
alinhado na etapa do empacotamento (secao 13.23) -- medido no `sha256sum -c` do congelado `t11` lido em
29/11 as 14:37: **8 `OK` / 3 `FAILED`**. Markdown nao entra em nenhuma lista de fontes, entao o placar
continua sendo do codigo pinado (os sete `.java` seguem `OK` no mesmo hash).

**O que o verde continua nao cobrindo.** Nada de radio de verdade: as intensidades sao digitadas. O
`EcoBanco` do celular nao e exercitado por nenhum destes portoes, entao a porta de escrita no telefone
segue provada so em aparelho. E a janela de emenda de 45 s e o teto de 3 h dao resultados diferentes
por politica da loja -- a bancada usa o padrao de fabrica, medido, nao um numero escolhido para
passar.

**Re-escrito em 30/11/2026 pela onda do crash (secao 13.27), no trecho do meio:** a porta de escrita
do telefone nao "segue provada so em aparelho" como promessa — ela ja foi provada em aparelho
(emulado): `src/androidTest/.../EcoBancoInstrumentadoTest.java`, nove casos no AVD `eco-qa-33` com
o `SQLiteOpenHelper` e o `SQLiteDatabase` verdadeiros, e o APK debug aberto do zero na
`TelaOperacaoLocal` sem `FATAL EXCEPTION`. O que continua descoberto e o **aparelho fisico**: disco
real, lock sob radio pesado e checkpoint de WAL com dias de historia. O resto do paragrafo vale
como estava.

### 13.23 Prontidao para o empacotamento e a trilha do Eco Validator (29/11/2026)

A pergunta desta rodada nao foi "escrever mais codigo", e sim: **sobrou pendencia de codigo no escopo
do Eco antes de existir um `.apk`?** A resposta e medida, caixa por caixa, em `BUILD.md` secoes 10.1 a
10.3. O resumo e um so: **o nucleo esta pronto, o involoe do app nao existe.**

**O que ja aguenta o empacotamento** (medido em 29/11, na mesma arvore da secao 13.22):
`dominio/` com 37 arquivos e **140** casos JUnit conferidos por `grep -c @Test`; `dados/` com 4 arquivos
e `96 verificacoes / 0 falhas`; `EsquemaBanco.java` byte a byte igual ao do `HEAD` (blob `160b9bf6`,
`VERSAO = 1` na linha 42) -- zero mudanca de esquema, zero migracao; `atualizacao/` com 14 arquivos e
`132 verificacoes / 0 falhas`; `aparelho/` com 5 arquivos compilando contra `android-36\android.jar` e
o `EcoBanco.onConfigure` (`:64-68`) ligando chave estrangeira, WAL e `busy_timeout = 5000`.

**Esta lista e fotografia de 29/11 e foi vencida duas vezes:** pela onda da casca Android (secao
13.24, mesmo dia, que trouxe `build.gradle`, `AndroidManifest.xml` e os quatro arquivos de casca) e
pela onda do crash (secao 13.27, 30/11), que reescreveu o `onConfigure` -- hoje ele ocupa as linhas
`:96-110` do arquivo, nao `:64-68` -- e provou a abertura no AVD. Os numeros acima ficam como foram
medidos no dia; o estado vivo esta na secao 13.27 e em `docs/02` secao 3.2.

**O que bloqueia, medido e nao opinado:**
`android/gradle/` **vazio**, nenhum `build.gradle`, `settings.gradle`, wrapper ou `AndroidManifest.xml`;
`android/src/main/res` com **0** arquivos (quatro pastas criadas e vazias); `sensor/` e `ui/` com **0**
arquivos `.java` cada; **0** ocorrencias de `extends Activity`, `extends Service`, `extends Application`
ou `extends BroadcastReceiver` em todo `android/src/main` -- nao ha o que abrir no celular;
`new ProjetorBanco(` e `new RecomposerBanco(` aparecem **so** em `ferramentas/ProvaCamadaDados.java`
(quatro sitios: `:206`, `:209`, `:603`, `:783`); em todo `android/` -- `main` e `test` -- as duas
construcoes tem **0** chamados, e `new EcoBanco(` tem **0** ocorrencias em qualquer `.java` do repo. O
unico `new MotorResidencia(` de `src/main` esta em `RecomposerBanco.java:124` -- ou seja, o motor
verde nunca foi ligado ao banco do celular por codigo de produto, e sim pela bancada; `dist/` com **1**
arquivo (`README.md`, 8.833 B) e **0** `.apk`, com o `gera-checksums.ps1` devolvendo `[NADA]` e saida 1.
Na configuracao local, das **12** chaves declaradas em `EsquemaBanco.java:336-351`, **6** sao lidas de
volta pelo produto (`RecomposerBanco.java:226` e `:243`) e **4** nao tem nenhum consumidor fora do
instrumento (`fechamento_inferido_ligado`, `wifi_vizinhos_ligado`, `som_alertas_ligado`,
`modo_ultra_economia`); o corte de retencao existe (`ProjetorBanco.purgarVencidas`, `:335`) mas e chamado
so por `ProvaCamadaDados.java:727` -- falta quem o agende. `ChaveDoCanal.java:38` continua com
`CHAVE_PUBLICA_BASE64 = ""`, entao o canal **recusa** por desenho, e isso esta certo ate a chave existir.

**A maquina nao e o bloqueio.** SDK em `%LOCALAPPDATA%\Android\Sdk` com platforms `android-27`, `-33`,
`-35`, `-36` e build-tools `36.1.0` (la estao `aapt2.exe`, `apksigner.bat`, `zipalign.exe`;
`apkanalyzer.bat` em `cmdline-tools\latest\bin`); cache do Gradle com `gradle-7.5-bin`, `gradle-8.9-bin`
e `gradle-9.7.1-bin`, AGP `8.7.3` e `7.4.2` e **19** grupos `androidx*`; JDK 21 no PATH (`21.0.9`). O que
falta na maquina sao duas coisas e nenhuma delas e projeto: `adb devices` devolve lista **vazia** (medido
29/11), e `ANDROID_HOME` esta **indefinida** (`cmd //c "echo [%ANDROID_HOME%]"` devolve o literal), com
`gradle` fora do PATH.

**O que venceria qualquer empacotamento hoje:** o `HEAD` (`60ebc3a`) **nao** contem a regra D6 --
`git show HEAD:android/src/main/java/br/com/caracore/eco/dominio/Sessao.java` e o do
`dados/RecomposerBanco.java` tem **0** ocorrencias de `contarBuracoDeEmenda` (no disco: 2), e o
`ProvaCamadaDados.java` do tronco tem **0** `emendaComposta`. O verde `96 / 0` e da arvore de trabalho.
Entao a ordem honesta e: envio autorizado do lote (o paragrafo final da secao 13.21 grava que o tronco
continua `58 / 7` ate a palavra do dono), ondas 4 e 5 com o fio de ligacao, projeto Gradle com `minSdk`
decidido (D-1 continua aberto, e decisao do dono), chave do canal, e so depois o pacote -- que ja e da
frente de release, secao 13.20.

**Checklist pos-empacotamento.** Ficou em `BUILD.md` secao 10.3, nove caixas (P-1 integridade e
manifesto, P-2 assinatura da casa contra `CN=Android Debug`, P-3 identidade lida no `AndroidManifest.xml`
do pacote, P-4 instalacao por cima sem `pm clear`, P-5 persistencia e recomposicao com o banco puxado do
aparelho, P-6 D6 sem regressao no radio de verdade, P-7 os cinco portoes no SHA empacotado, P-8 canal com
a chave real, P-9 o que se declara nao medido). Cada caixa aponta a V- que ela fecha, nenhuma delas foi
executada nesta etapa, e nenhuma pode ser homologada pela leitura do codigo.

**O que esta rodada nao tocou.** Nenhum `.apk`, nenhuma chave, nenhum `gera-checksums.ps1` de publicacao,
nenhum commit, push ou etiqueta; nenhum toque em `docs/index.html`, `README.md` ou `docs/assets/`, que
sao da frente da vitrine, e nenhum acesso a custodia de chaves.

**Reexecucao final dos portoes (29/11, 14:37--14:39 local).** A arvore foi pinada de novo antes do
disparo -- **11** caminhos em `ferramentas\out\gate-k\t12-congelado.sha256`, **11/11 `OK`** -- e os cinco
instrumentos rodaram com saida 0: camada `96 | 0` (`t12-camada.log`), esquema `26 provas / zero falhas`
(`t12-esquema.log`), unitarios `OK (239 tests)` em `Time: 7,907` (`t12-unitarios.log`), bancada `66 | 0`
(`t12-bancada.log`) e canal `132 | 0` com o `[ok] todo arquivo de aparelho\ compila contra o SDK`
(`t12-canal.log`). Depois das cinco corridas e destes paragrafos, o `sha256sum -c` do congelado `t12`, lido as 14:44,
devolve **8 `OK` / 3 `FAILED`**: os tres que se moveram sao documentos que registram a propria
reexecucao (`BUILD.md`, este `docs/00` e a tabela da secao 7 do `docs/02`), e os sete `.java` seguem
`OK` no hash pinado.
O `sha256sum -c` do congelado `t11`, lido na mesma passada, devolveu **8 `OK` /
3 `FAILED`**: os sete `.java` seguem byte a byte iguais, e os tres que se moveram sao os documentos que
registram esta propria reexecucao (`BUILD.md`, `docs/00`, `docs/01`). Por isso o placar `t12` e a
confirmacao do mesmo codigo do `t11`, nao uma medicao nova: markdown nao entra em lista de fontes. A
contagem nova desta etapa e de leitura, nao de escrita -- `dominio/` segue 37 arquivos, `dados/` 4,
`atualizacao/` 14, `aparelho/` 5, `sensor/` e `ui/` em **0**. (Os numeros de `aparelho/` e de `res/`
deste paragrafo foram vencidos na mesma tarde pela casca Android: `aparelho/` passou a **9** e `res/`
a **1** arquivo. Ver secao 13.24.)

### 13.24 A casca Android compila, e o motor passa a ter um fio ate o arquivo (29/11/2026)

Registro historico da casca das 15:13--15:19. O APK foi sobrescrito pela rodada v1
posterior; os resultados atuais e as pendencias estao na secao 13.25.

**O que mudou de estado.** A frase "nao existe projeto do celular", que carregou ate as 15:13 de
29/11/2026, nao e mais verdade. `android/` agora tem `settings.gradle`, `build.gradle`,
`gradle.properties`, wrapper do Gradle **8.9**, `keystore.properties.example`,
`src/main/AndroidManifest.xml`, `src/main/res/values/strings.xml` e quatro classes novas em
`aparelho/`: `EcoAplicacao`, `OperacaoLocal`, `TelaOperacaoLocal`, `ServicoTurnoLocal`. Sao **14**
arquivos novos; `EsquemaBanco.java` nao entrou no lote, e isso e provado no hash do congelado, nao na
vontade.

**A ligacao que o item 4 da secao 15 pedia.** `OperacaoLocal.abrir(contexto)` e o fio: `EcoBanco` ->
`ProjetorBanco` -> `RecomposerBanco` -> `recomposer.motorRecomposto(agora, projetor)`. A semeadura
(fuso, politica, `padraoRecinto`, `padraoPonto`) so roda quando `recomposer.carregarZonas()` devolve
lista vazia; o comportamento no aparelho ainda nao foi medido. A entrada marcada na
tela passa por `MotorResidencia.marcarEntradaManual` e o que a linha mostra vem do proprio `Sessao`:
`contadorEmendas()` e `tempoEmendaCegoMs()`. Isso importa para a **Decisao 6** (secao 13.21): o buraco
de emenda do celular e o mesmo metodo do dominio (`Sessao.java:101`) e o mesmo do replay
(`RecomposerBanco.java:445`) -- nao existe uma segunda conta desenhada para a interface. O servico de
30 s chama `motor.inspecionarTempo(agora)`, o mesmo passo de relogio que a cartilha testa, e o painel
pele o par arquivo x motor (`banco.contar("sessao"/"transicao"/"leitura")` ao lado dos contadores do
motor), que e o par que `ProvaCamadaDados.java` ja confronta.

**Duas armadilhas medida por mim nesta casca.** (1) `res/` nao pode carregar o que a tela usa: o passo
`[2/3]` do `validar-canal-atualizacao.bat` compila `aparelho/` contra o `android.jar` **sem `R`
gerado**, entao um `R.string` na `Activity` quebraria o instrumento -- os rotulos viraram constantes
Java e `strings.xml` ficou so com os dois nomes que o manifesto le. (2) `settings.gradle` sem
`dependencyResolutionManagement` morre em `processDebugResources` com "no repositories are defined",
porque e o AGP quem pede o `aapt2` ao Gradle, nao o modulo.

**Placar (log lido, nao notificacao).** `BUILD SUCCESSFUL in 41s`, **40** tarefas, **0** downloads
(`ferramentas/out/gradle-assemblodebug.log`). APK debug **134.147 B**, sha256
`25bbb2822baa942db44397bec4fc31221ed72b3d067919b131a11b54c9569b73`. `aapt2 dump badging`:
`versionCode='1'`, `versionName='0.0.0-bancada'`, `minSdkVersion:'24'`, `targetSdkVersion:'35'`,
**0** linhas `uses-permission`. `aapt2 dump xmltree`: `application` + `activity` + `service`
(`exported=false`). `apksigner verify --print-certs`: saida **0**, `CN=Android Debug`,
`27ffb6664017d07399ad6d3ae4f5d61ba1c69b26ac84c3dd43f2769150c97c90`. Cinco portoes reexecutados na
arvore da casca, todos com saida 0: camada **96 / 0**, esquema **26 provas**, unitarios
**`OK (239 tests)`** em `Time: 8,496`, bancada **66 / 0**, canal **132 / 0** com o
`[ok] todo arquivo de aparelho\ compila contra o SDK`. Log de cada um em `ferramentas/out/` com o
sufixo `-gradle-29-11`. O `sha256sum -c` do lote de **30** caminhos deu **30/30 `OK`** antes das
corridas e **26 `OK` / 4 `FAILED`** na releitura do fechamento -- os quatro moveis sao os documentos que
registram a propria onda (`BUILD.md`, `docs/00`, `docs/01`, `docs/02`); nenhum `.java`, `.gradle`,
`.xml`, `.properties`, `.bat` ou PNG se mexeu depois do gate. Os **5** PNG de `docs/assets/img/` entraram
na lista justamente para provar que ficaram quietos, porque a vitrine e do Site Builder (secao 13.19).

**O que nao foi medido naquela casca.** Nada rodou em aparelho: nenhum pixel, nenhum QR, nenhuma
varredura BLE (`BluetoothAdapter`/`ScanCallback` tem **0** ocorrencias nos quatro arquivos novos),
nenhum canal (`ClienteDeCanal`/`CacheDoCanal` nem sao importados). Naquela corrida o `lint` nao rodou;
a rodada posterior e a secao 13.25. `minSdk 24` x Ed25519 abaixo de API 33 e a **D-1** do dono;
servir sem `foregroundServiceType` e a **V-68** do dono. Em API 26+ o sistema pode interromper o
servico; persistencia e recomposicao apos interrupcao ainda nao foram provadas no aparelho. Falta ainda
a instalacao: `IntentDeInstalacao` recebe o `content://` de fora e nao ha `res/xml/file_paths.xml` nem
provedor no manifesto. O app nao usa AndroidX; a rodada v1 acrescentou JUnit apenas para teste.
O script oficial `gradlew` traz 5 linhas nao-ASCII de fabrica; o jar do wrapper e binario e nao entra
em contagem de arquivos ASCII.

### 13.25 Material local da v1 (29/11/2026)

O APK de debug local foi compilado com `versionName 1.0.0` e `versionCode 1`. Tem 134.139 bytes e
SHA-256 `72f7d9f3089bc238c61b493c0da0499595ab3486816aeab8bf440e8290844611`; a soma separada em
`dist/SHA256SUMS-bancada.txt` foi conferida. E um pacote de teste, assinado com o certificado de
`Android Debug`, nao um pacote de release.

A rodada final teve `assembleDebug` com saida 0. `testDebugUnitTest` falhou na compilacao com 11 erros
para `com.sun.net.httpserver`, sem executar teste algum; `lint` terminou com 4 erros de compatibilidade
com `Base64` nas APIs 24/25 e 19 avisos. Os cinco instrumentos de bancada passaram: camada de dados
**96 / 0**, unitarios **239 testes**, bancada de dominio **66 / 0**, esquema **26 provas / 0** e canal
**132 / 0**. Esses unitarios nao sao os testes Gradle. Os 101 arquivos de codigo, build, instrumentos,
vitrine e contrato de `dist/` congelados foram conferidos 101/101 apos as corridas; os documentos de
registro nao integram essa lista. Resultados e logs: `BUILD.md` secao 10.6.

Continuam pendentes a decisao D-1 sobre Ed25519 e a V-68 sobre o servico, a validacao em aparelho, a
assinatura de release e o checklist P-1 a P-9. A chave real nao foi consultada. A wiki so sera acoplada
depois de um pacote de release compilado e validado; nenhum pacote de release foi gerado ou publicado
nesta etapa.

**Corrigido no mesmo dia 29/11/2026:** as duas verificacoes Gradle vermelhas acima deixaram de estar
pendentes. Os 11 erros vinham do servidor `com.sun.net.httpserver` usado pela cartilha — modulo do JDK
que nao existe no `android.jar` com que o Gradle compila testes — e foram trocados por um servidor
minimo sobre `java.net.ServerSocket`. Os 4 erros de `lint` vinham de duas chamadas de
`java.util.Base64` (API 26) e passaram a usar `DescodificadorBase64`, da casa. Nenhuma checagem foi
desativada nem suprimida, e o `minSdk` seguiu 24. Na rodada congelada em 102 entradas: `testDebugUnitTest`
**251 testes / 0 falhas / 0 erros / 0 pulos**, `lint` **0 erros / 19 avisos**, `assembleDebug` com saida 0,
camada de dados **96 / 0**, bancada de dominio **66 / 0**, esquema **26 / 0** e unitarios da bancada
**OK (251)**. O APK de bancada mudou com o codigo: **161.655 bytes**, SHA-256
`2d01f6815887aa968ced13cc13f38c97d5561538fd9292525ab5629ac8a4e92b`, e `dist/SHA256SUMS-bancada.txt` foi
regravada e conferida `OK`. Diagnostico, opcoes rejeitadas, mordidas e logs: `BUILD.md` secao 10.7.

**Ressalva medida, e de fora deste lote:** o portao de canal fechou a rodada com **132 verificacoes /
10 falhas**, e as dez sao promessas lidas na vitrine (`docs/index.html`), nao do canal. A pagina foi
reescrita por outra frente no meio da rodada e publicada: o arquivo em disco e o blob de `8f7a75b`
("docs(vitrine): reorganiza a loja do Eco para leitura em 5 segundos", 16:22:10) — `+155/-244` linhas
contra o HEAD local, 23.906 bytes, `df2f36f6…` no disco contra `a5e30a9b…` do congelamento, sem o host da
loja, sem o caminho `/eco/`, sem os seis `data-campo` padronizados, sem o endereco de disponibilidade do
Transportes e sem o paragrafo de que o Eco dispensa contratacao. As duas promessas de honestidade que a
pagina nova manteve seguem `ok`: declaracao `sem-pacote` e nenhum link `.apk`. Copia da mesma arvore fora
do repo, com a vitrine do congelamento: **132 / 0, PORTAO VERDE**
(`ferramentas/out/v2-prova-vitrine-congelada.log`). A vitrine e superficie de outro agente e nao foi
tocada aqui; o portao segue vermelho ate decidir se a pagina recupera os campos ou se o instrumento e
realinhado a ela — decisao do dono.
**Vencido as 19:04 do mesmo dia, por medicao e nao por edicao:** a vitrine do disco mudou de novo depois
disso (o commit `c937ad4` das 18:39 reescreveu a pagina), e o
`validar-canal-atualizacao.bat` reexecutado na arvore atual devolve **132 verificacoes / 0 falhas**,
`PORTAO VERDE`, saida 0 (`ferramentas/out/v16-canal.log`) -- o bloco que conferia a pagina devolve
`[ok]` item por item (host canonico `download.caracore.com.br`, caminho `/eco/`, os seis campos
padronizados, ausencia de script/fonte/imagem externa e a declaracao `sem-pacote` com **0** `.apk` em
`dist/`), com a vitrine lida da arvore em **26.852 caracteres**; a decisao acima deixa de estar pendente
enquanto o disco for este. A vitrine continua sem
ser tocada por esta frente (`git status --porcelain -- '*.html' '*.css'` = **0** linhas, medido as 19:07
em `ferramentas/out/v17-fechamento.log`).

### 13.26 O pacote e estavel, o roteiro de aparelho esta escrito e a assinatura tem dono (29/11/2026)

Rodada das tarefas #95 (teste em aparelho) e #94 (ensaio de assinatura/release), sem tocar codigo nem
vitrine. Registrada aqui porque venceu frases datadas das secoes 13.23 e 13.25.

**O pacote de bancada nao se moveu.** `assembleDebug` respondeu `BUILD SUCCESSFUL in 34s` com as quatro
tarefas de empacotamento `UP-TO-DATE`, e o APK seguiu **286.022 bytes**, SHA-256 `469528406dba...54193`
e gravacao das 17:32:48: as mesmas 24 horas que separam os hashes sao a prova de que nenhuma tarefa
reescreveu o arquivo. `dist/SHA256SUMS-bancada.txt` confere `OK` com saida 0, e as dez entradas do APK
conferidas uma a uma deram **10 IGUAL / 0 DIFERE** (tabela 4.5 da secao 10.10). `resources.arsc` segue
1.788 bytes e `EsquemaBanco.java:42` segue `public static final int VERSAO = 1`. Placar de tools no
pacote: `aapt2 badging` 200/335, `aapt2 xmltree` com `icon(0x01010002)=@0x7f010000` e
`roundIcon(0x0101052c)=@0x7f010001`, cinco `application-icon-*` de 48 a 192 px, `apkanalyzer` `OK`,
`zipalign -c -v 4` saida 0, `apksigner` `CN=Android Debug` com `SHA256withRSA` (P-1, P-3, P-9 da secao
10.3). `lint` fechou **0 erros / 18 avisos**, com `IconLauncherShape 0`, `IconDuplicates 0` e
`MissingApplicationIcon 0` -- a casa de icones nao deve nada ao checker, que e o que estava em jogo aqui.

**A maquina passou a ser o bloqueio, e isso corrige a secao 13.23.** Aquela rodada gravou que "a maquina
nao e o bloqueio"; no teste em JVM ocupada ela e. As 18:33 a reserva de memoria livre do Windows era
1.018.112 KB e as 18:37 estava em 281.896 KB, e o `testDebugUnitTest` morreu com `Could not reserve
enough space for object heap` em seis forkes, sem executas nenhum teste (zero arquivos de resultado,
zero falha de assercao). O maior consumidor medido e um `java` de frente vizinha (language server,
`-Xmx64G` = 46.940.790.784 bytes, ligado desde 26/11 as 17:55); ele nao e meu para derrubar. No mesmo
instante o instrumento da casa passou com `OK (251 tests)` em 7,15 s, o esquema com 26 provas / zero
falhas, e o mesmo teste Gradle isolado passou (`OK (1 test)`) -- o vermelho e do fork, nao do codigo.
Contorno medido para as ferramentas: `apksigner.bat` morre com o mesmo erro de reserva, e o mesmo jar com
`java -Xmx96m -XX:+UseSerialGC -jar` roda e da veredito. Os quatro arquivos de crash que cairam na raiz
foram movidos para `ferramentas/out/`; a raiz voltou a zero arquivos soltos.
**Resolvido as 18:55 do mesmo dia, e ai a tese virou medida.** O dono fechou o language server do IDE e a
reserva livre subiu de 281.896 KB para **4.376.384 KB (~4,17 GB)**. Com esse espaco, o **mesmo** comando
`testDebugUnitTest --rerun-tasks` que tinha morrido passou: `BUILD SUCCESSFUL in 53s`, saida 0, e os 11
arquivos XML somam **tests=251 failures=0 errors=0 skipped=0** (`ferramentas/out/v14-testDebugUnitTest.log`,
driver `ferramentas/out/v14_gate.sh`). Os dois instrumentos da casa foram reexecutados na arvore ja reescrita
em CRLF e passaram inteiros -- `OK (251 tests)` com `Time: 7,414` e `PORTAO VERDE - 26 provas no banco, zero
falhas`, ambos saida 0, com a regua de 112 caminhos em `OK=112 MOVEU=0` antes e depois e zero crash log na
raiz (`ferramentas/out/v13-pos-checkout-com-memoria.log`). Sobrou uma correcao de origem, nao de veredito:
o `DOES NOT VERIFY` das 18:36 nao tinha log (o `apksigner` ali caiu com DOS 1455 e o wrapper gravou
`EXITCODE_VERIFY=0` sobre a JVM morta); reexecutado as **19:02** com a JVM pequena, virou medida com saida
**1** (`ferramentas/out/v15-verify.log`, `v15-verify-certs.log`), e o `zipalign -c -v 4` do mesmo pacote
fechou `Verification successful` com saida **0** (`ferramentas/out/v15-zipalign-exe.log`). O vermelho das
18:33 era reserva, nao codigo, e o placar deixou de depender do "medido antes do checkout": `BUILD.md`
secoes 10.10, 10.11 e 10.12.
**Os outros dois portoes, reexecutados as 19:04 na mesma arvore CRLF** (`ferramentas/out/v16_portoes.sh` →
`v16-camada.log`, `v16-canal.log`): `validar-camada-dados.bat` devolveu **96 verificacoes / 0 falhas**,
`PORTAO VERDE`, saida 0 (`remessas ao sqlite3: 465 | ordens escritas: 718`), e
`validar-canal-atualizacao.bat` devolveu **132 verificacoes / 0 falhas**, `PORTAO VERDE`, saida 0
(6 pacotes escritos na pasta de prova, 29 recusas com motivo nomeado). Isso nao muda o contraste desta
secao: o verde `96 / 0` e da **arvore de trabalho**, e o **tronco** `c937ad4` continua com o `58 / 7`
conhecido (secoes 13.21 e 13.25) -- a re-medicao so prova que a distincao sobreviveu ao `checkout` em
CRLF. A regua de 112 caminhos ficou `OK=112 MOVEU=0` antes e depois das duas corridas, o APK seguiu
`469528406dba...54193` de 17:32:48, zero crash log na raiz e `HEAD`/status inalterados.

**#94 ensaiado por execucao, e o gate de recusa funciona.** `assembleRelease -PecoAssinarRelease=true`
**sem** `android/keystore.properties` (que nao existe; so existe o `.example`) falhou com **saida 1** e
`FAILURE: Build completed with 2 failures.`: a primeira e `A assinatura de release exige
android/keystore.properties` em `* Where: Build file '...android\build.gradle' line: 29`, durante a
`evaluating root project`, e a segunda e cascata (`compileSdkVersion is not specified`) porque a excecao
interrompeu a avaliacao antes de registrar o SDK. **Medido as 18:58** (`ferramentas/out/v14-ensaio-B-flag-sem-keystore.log`,
`BUILD FAILED in 22s`); a tentativa das 18:35 nao chegou a veredito -- o log
`ferramentas/out/v10-ensaio-B-release-com-flag.log` para na inicializacao do daemon, sem linha de saida.
A caixa P-6, que so podia fechar com uma prova, esta fechada (`VERDE`). `assembleRelease` sem a flag
produziu `caracore-eco-release-unsigned.apk` de **221.860 bytes** (SHA-256 `af3fcdfb...13da1ab7`,
gravado as 18:35:14): `unzip -t` integro, **sem** `application-debuggable` (e o debug tem, medido no
xmltree), `zipalign` saida 0 e o veredito real `DOES NOT VERIFY / ERROR: Missing META-INF/MANIFEST.MF` com
saida 1 -- o pacote e genuinamente nao assinado, e nao ha nenhum `.jks` ou `keystore.properties` no repo. Descoberta de instrumento que evita falso alarme futuro:
no pacote de release o AGP **encurta os caminhos de recurso** (`res/mipmap-xxhdpi-v4/ic_launcher.png` vira
`res/RJ.png`), entao `grep mipmap` devolve zero sem faltar icone; a ancora valida e o `xmltree` + as cinco
linhas `application-icon-*` do `badging`. O que falta para assinar e do dono e esta nomeado na secao 10.10:
chave do Eco (inexistente), as duas senhas, custodia e copia externa com a consequencia de perda, e a
decisao de reaproveitar a chave do Gaspar -- que e outra decisao, nao um atalho.

**#95 tem roteiro, nao tem aparelho.** `adb devices -l` segue vazio (saida 0, medido as 18:33), `adb` nao
esta no PATH (`where adb` saida 1) e `sqlite3` tambem nao (saida 1). O produto nao escreve uma linha de
log: **0** ocorrencias de `Log.` em `android/src/main` (varrido). Os dois fatos juntos definem o metodo da
sessao de bancada -- leitura pelo painel do app, `dumpsys package`, captura de tela e `run-as` para o banco
-- e e assim que o passo a passo de 10 etapas esta escrito, com os caminhos medidos nesta maquina e as
strings reais das telas, na secao 10.9 do `BUILD.md`. A caixa P-4 da secao 10.3 aponta para la.

**Frases vencidas.** "A maquina nao e o bloqueio" (secao 13.23) vale para o empacotamento, nao para o fork
de testes sob JVM ocupada. "Nenhum pacote de release foi gerado" (secao 13.25) venceu em disco: existe um
`caracore-eco-release-unsigned.apk` **na area de saida do Gradle**, nao assinado, nao copiado para
`dist/`, nao publicado -- a frente de distribuicao segue o Release Builder (secao 13.20). O `HEAD` continua `58 / 7` na
camada de dados e **sem** a regra D6: medido as 18:33 em `5d6bb8d` e re-medido as 18:44 em `c937ad4`, os
dois com **0** ocorrencias de `contarBuracoDeEmenda` em `Sessao.java` (no disco: 2), entao o APK de
bancada carrega uma regra que o tronco nao tem.

**Erros de instrumento desta rodada, declarados.** (a) `cmd //c "..."` sem `MSYS_NO_PATHCONV=1` virou
comando mastigado pelo MSYS e devolveu saida 0 sem executar o `.bat` -- o `bat` estava bem, o verde era do
meu invoke, e o bloco foi reexecutado com a variavel e deu `PORTAO VERDE`; (b) saida de comando atras de
`| head` e a saida do `head`, nao a do programa -- `apksigner` e `where sqlite3` foram re-medidos sem
pipe e os vereditos mudaram; (c) `sha256sum -c dist/SHA256SUMS-bancada.txt` do centro do repo deu `FAILED
open or read` porque o arquivo gravado guarda caminhos relativos a `dist/` -- conferido de dentro de
`dist/`, deu `OK`; (d) o veredito `DOES NOT VERIFY` do pacote sem assinatura foi escrito apontando para
`v10d-release.log`, e esse arquivo so tem a **queda** do `apksigner` (DOS 1455) com `EXITCODE_VERIFY=0`
gravado por cima -- saida 0 de processo que nao nasceu nao e veredito. O texto estava certo e a origem
estava errada; reexecutado as 19:02 com o contorno de JVM pequena, virou medida com saida **1**
(`ferramentas/out/v15-verify.log`). Regra que fica: citar o log que **contem a linha**, nao o log do mesmo
minuto.

**A arvore mudou de `mtime` sob os pes desta onda, e a diferenca e de EOL, nao de substancia.** Na passada
de fechamento (18:43), a lista congelada de **112** caminhos (secao 13.25 e `BUILD.md` 10.8) deixou de
bater: **99 `OK` / 13 `FAILED`**, saida 1, contra os 112/112 medidos as 18:32 no mesmo disco. Os treze tem
`mtime` **18:37:27**, todos no mesmo segundo, e o `git reflog` da hora mostra `rebase (start): checkout
origin/master` (18:37:26) e um commit de vitrine (18:39:02) -- obra de outra frente, nao desta. A causa e
de configuracao: `core.autocrlf=true` sem nenhum `.gitattributes` no repo (a decisao **V-48**, do dono),
entao o `checkout` regrava a arvore suja em CRLF. A prova de que nada se perdeu: para os treze caminhos, o
SHA-256 do conteudo **com o CR removido** e exatamente o hash congelado na v8 -- **13 `SO-EOL` / 0
`CONTEUDO-MUDOU`** (`ferramentas/out/v11-congelado.log`). Exemplo medido: `docs/index.html` em disco tem
27.021 bytes e sumario `aad375c0...`; com o CR fora devolve **`6a1e065b...`**, o pino desta onda, e o blob
do `HEAD` tem 26.488 bytes -- a diferenca de 533 e o numero de linhas. A mesma lista, regravada as 18:45
em `ferramentas/out/v11-congelado.sha256`, confere **112 `OK` / 0 `FAILED`** (saida 0). Detalhe em
[`BUILD.md` secao 10.11](../BUILD.md).

**Nao medido:** V-58 (instalar por cima mantendo o banco), P-4, P-5 (recomposicao com o banco puxado do
aparelho) e os dois avisos de `MissingBackup`/`ScopedStorage`, que sao de onda 5 -- nada disso se resolve
sem o celular do dono plugado. **Nao tocado por esta onda:** `docs/index.html`, `docs/assets/*.png`, `README.md` e a custodia de chaves
(`E:\CC_KEYS`); nenhum commit, push, etiqueta, merge ou deploy executado aqui. O `HEAD`, porem, saiu de
`5d6bb8d` para **`c937ad4`** as 18:39 por outra frente, com o envio ao remoto junto (`origin/master` no
mesmo commit, `0 / 0` de diferenca) -- as frases de ponta desta secao foram re-medidas contra a ponta nova
na tabela acima e no paragrafo de EOL.

### 13.27 O crash da abertura: o pragma que devolve linha e a cartilha de aparelho (30/11/2026)

**O que chegou a esta onda.** O `caracore-eco-1.0.0.apk` publicado em
`entrega-release-20261129` morria ao abrir. Reproduzido em AVD limpo (`eco-qa-33`, API 33),
o `logcat` deu duas quedas do pacote (10:11:52Z, pilha em `ferramentas/out/eco-qa-18-logcat-bruto.log`,
e a entrada `data_app_crash` do dropbox as 10:33:25Z, pid 4285):

```
java.lang.RuntimeException: Unable to create application br.com.caracore.eco.aparelho.EcoAplicacao:
android.database.sqlite.SQLiteException: unknown error (code 0 SQLITE_OK): Queries can be performed
using SQLiteDatabase query or rawQuery methods only.
    at br.com.caracore.eco.aparelho.EcoBanco.onConfigure(EcoBanco.java:67)
    at br.com.caracore.eco.aparelho.EcoBanco.<init>(EcoBanco.java:58)
    at br.com.caracore.eco.aparelho.EcoAplicacao.onCreate(EcoAplicacao.java:43)
```

Nenhum portao de bancada viu isso: o `PRAGMA busy_timeout = 5000` que derrubava a abertura e
valido no SQLite de bancada, e o `EcoBanco` importa `android.*`, entao a casa nao o executava
em lugar nenhum.

**Causa raiz, medida antes de escrever a correcao.** `SQLiteDatabase.execSQL` recusa qualquer
ordem que devolva linha, e `PRAGMA busy_timeout = N` devolve uma linha com o numero efetivo.
A tabela de rotas foi medida com uma sonda temporaria sobre o `SQLiteDatabase` real do AVD
(`SondaPortasSqlTeste`, apagada depois de transcrita em `ferramentas/out/eco-qa-22-sonda-portas.log`):

| ordem | `execSQL` | `rawQuery` |
|---|---|---|
| `PRAGMA busy_timeout = 5000` | **estoura** | passa e devolve a linha com o numero |
| `PRAGMA foreign_keys = ON` | passa | passa |
| `CREATE TABLE` / `INSERT` sem `RETURNING` | passa | passa, com zero linhas |
| `INSERT ... RETURNING id` | **nao compila** no SQLite 3.32.2 do API 33 (syntax error nas duas portas) | idem |

Ou seja: no Android `rawQuery` nao e porta somente-leitura, e `RETURNING` so e caso a partir do
SQLite 3.35 -- por isso o caso da cartilha que o cobra nasce pulando no API 33.

**Correcao (Opcao A, escolhida pelo dono).** `onConfigure` escreve o pragma por `rawQuery`, com
o `Cursor` em `try-with-resources`, e **confere o numero que volta dele** (`EcoBanco.java:96-110`):
sem linha devolvida, ou com numero diferente de `BUSY_TIMEOUT_MS`, a abertura lanca
`IllegalStateException` com as duas cifras na mensagem -- nao se confia em pragma escrito. Em
`executar`, o que tem cara de linha (`PRAGMA` no inicio ou `RETURNING` no corpo, comparado em
`Locale.ROOT` sobre a forma do statement, nao sobre o dado) sai pelo `rawQuery` com o cursor lido
e fechado ali mesmo; o resto continua no `execSQL`, que e a porta que reclama alto quando a ordem
nao vale (`EcoBanco.java:148-163`).

**Achado novo, que a instrucao desta onda nao previa.** `busy_timeout` e **por conexao, nao por
arquivo**. Lido pela porta de leitura depois da abertura, ele responde **2500** no API 33, porque
cada conexao nova da piscina de leitura do WAL nasce com o default da plataforma e o pragma escrito
numa conexao nao alcanca as outras. Lido **dentro de transacao** -- unica porta que o Android cola
na conexao que escreve -- responde **5000** (`ferramentas/out/eco-qa-27-sonda-mestre2.log`; a sonda
`SondaConexoesTeste` viveu uma rodada e foi apagada). Como no WAL o leitor nao espera lock, o numero
pedido vale onde faz falta: na conexao que escreve, que e a do radio e do operador juntos. O que
estava errado era a assercao da cartilha, que cobrava pela porta errada.

**Cartilha de aparelho, prova reexecutavel.**
`android/src/androidTest/java/br/com/caracore/eco/aparelho/EcoBancoInstrumentadoTest.java`: nove
casos que apagam o arquivo do banco antes de cada um (para que `onCreate` seja `onCreate` de verdade)
e cobram as 11 tabelas pelo nome, as 5 visoes, o gatilho `trg_sessao_updated_at`, `user_version = 1`,
`foreign_keys = 1`, `journal_mode = wal`, os padroes da loja (3 zonas, 2 periodos, 11 chaves de config
e `RegraAlerta.padrao().size()` regras), a escrita sem linha, o pragma que devolve linha, o rowid do
`inserir` e o `RETURNING` (pulado onde o motor nao o conhece). Veredito medido em 30/11/2026 no
`eco-qa-33`: **9 casos, 0 falhas, 1 pulo** em 1,956 s
(`android/build/outputs/androidTest-results/connected/debug/TEST-eco-qa-33(AVD) - 13-_-.xml`), com o
`fd` e o `busy_timeout` de cada porta logados em `ferramentas/out/eco-qa-28-cartilha.log`.

**O que foi preciso acrescentar ao build.** `android/build.gradle` ganhou
`testInstrumentationRunner 'androidx.test.runner.AndroidJUnitRunner'` e tres
`androidTestImplementation` (`junit:4.13.2`, `androidx.test:runner:1.5.2`,
`kotlin-stdlib:1.9.20`). O `kotlin-stdlib` nao e enfeite: sem ele o runner morre em
`registerTestStorage` com `NoClassDefFoundError: kotlin/jvm/internal/Lambda`, medido na primeira
passada. Nada disso entra no pacote do app -- `grep -c kotlin` em cada `classes*.dex` do APK debug
deu **0**, e as tres linhas so existem no escopo `androidTest`.

**Abertura limpa, provada no AVD com o lote desta onda.** Sequencia medida em
`ferramentas/out/eco-qa-29-abertura.log` e `eco-qa-30-abertura-prova.log`, sem tocar no pacote
assinado: `adb uninstall br.com.caracore.eco` (a saida do uninstall foi
`Failure [DELETE_FAILED_INTERNAL_ERROR]`, e ainda assim o pacote sumiu de `pm list packages` --
declarado, nao escondido), `adb install -r` do `caracore-eco-debug.apk` de 319.284 bytes com
`sha256 a6291d38b7997434f25fbb156c73a0d7fb5edd2f8ecc66a72399c611f72a5ad6` → `Success`,
`am start -W` da `TelaOperacaoLocal` → `Status: ok`, `LaunchState: COLD`, `TotalTime: 2953 ms`,
`topResumedActivity` na propria tela, processo vivo (`pidof` = 10137), **0** `FATAL EXCEPTION` na
janela de 522 linhas do logcat contada desde o start (o passo 8 do registro nomeia o intervalo; a
onda nao mediu se o buffer foi limpo antes, e nao afirma isso) e **nenhuma entrada nova** no dropbox
(3 linhas com o pacote antes, 3 depois;
a unica `data_app_crash` do pacote continua a de 10:33:25Z, pid 4285, do pacote velho). O arquivo
criado pelo app foi puxado com `run-as` e lido fora do aparelho
(`ferramentas/out/eco-qa-33-banco-lido.log`): `user_version = [(1,)]`, `journal_mode = wal`,
**12** nomes de tabela (as 11 do esquema + `android_metadata`), 5 visoes, 1 gatilho, e os padroes
semeados (3 zonas, 2 periodos, 11 chaves de config, 5 regras). Detalhe honesto: nessa leitura de
bancada o `PRAGMA foreign_keys` da conexao do Python responde **0** -- e exatamente o efeito
por-conexao descrito acima, e nao o estado do app.

**Placar da rodada.** Os cinco portoes de bancada reexecutados na arvore congelada desta onda
(`ferramentas/out/eco-qa-34-congelado.sha`, hashes dos tres arquivos tocados):
`compilar-e-rodar-bancada` **66 verificacoes / 0 falhas** PORTAO VERDE; `rodar-testes-unitarios`
**251** testes OK; `validar-esquema` **26** provas / 0 falhas; `validar-camada-dados` **96 / 0**
PORTAO VERDE; `validar-canal-atualizacao` **132 / 0** PORTAO VERDE (6 pacotes, 29 recusas nomeadas).
`./gradlew lint assembleDebug testDebugUnitTest` → `BUILD SUCCESSFUL`, lint com **0 erros / 18 avisos**
e as mesmas **251** unidades no Gradle (`eco-qa-38-gradle-lint-test.log`).

**Onde eu errei nesta onda.** (a) Escrevi a assercao do pragma cobrando o numero lido pela porta de
leitura: o vermelho era meu, nao do codigo, e custou duas sondas ate a verdade aparecer. (b) Chamei
aquele valor de "a conexao aberta", singular, sem saber que o processo tem uma piscina de leituras.
(c) A primeira versao da sonda chamava `banco.getWritableDatabaseForSonda()`, metodo que nao existe
no produto -- cria-lo seria codigo de producao para servir teste; a sonda passou a abrir o mesmo
arquivo pela API publica do Android. (d) Deixei a sonda de conexoes medir a porta de escrita
*depois* de ja ter reescrito o pragma, o que nao respondia nada; a segunda passada mediu na abertura
limpa. (e) Escrevi `logcat -c` na sequencia da abertura limpa sem ter medido que o buffer foi limpo:
o registro so nomeia a janela de 522 linhas contada desde o start, e a frase acima foi corrigida nessa
medida. (f) Escrevi de memoria a linha de comando do `emulator` no `BUILD.md` e so fui conferir no
processo vivo depois; a forma lida (pid 11992) e a que ficou la. (g) Medi EOL com `grep -c $'\r'` e o
padrao chegou vazio ao grep, dando "todas as linhas com CR" -- leitura falsa. Re-medido com `awk`
byte a byte: **0** linhas com CR no disco e **0** no blob de `HEAD`, ou seja, a arvore esta em **LF**
e as minhas edicoes nao moveram EOL (o aviso `LF will be replaced by CRLF` do `git diff` vem do
`core.autocrlf=true` sem `.gitattributes`, que e a decisao aberta V-48 do dono).

**Nao medido:** aparelho fisico (o AVD nao mede disco real, lock sob radio pesado nem checkpoint de
WAL com dias de historia), `RETURNING` num motor >= 3.35, e qualquer API 24/25 do `minSdk`.
**Nao tocado:** o `caracore-eco-1.0.0.apk` e a pasta `entrega-release-20261129` (so leitura de hash),
`EsquemaBanco.java` (`VERSAO = 1` intacto), `docs/index.html`, `docs/assets/*.png`, a vitrine, o
canal e a custodia de chaves. **Nenhum commit, push, etiqueta, merge ou deploy** executado aqui.
Ponta medida as 08:07 de 30/11/2026: `HEAD == refs/remotes/origin/master == 6f7c335` com `0 / 0`, e o
lote vive so no disco (4 modificados + a pasta nova `android/src/androidTest`).
**Fato lido nesta passada, e nao e desta onda:** a etiqueta `v1.0.0` (anotada, 29/11 19:58) aponta para
`28712ec`, e o `EcoBanco.java` desse commit tem o pragma na porta errada -- linha 67,
`db.execSQL(PRAGMA_BUSY_TIMEOUT);`. O defeito esta portanto na **fonte etiquetada**, nao num passo
posterior de empacotamento; mover etiqueta, trocar artefato ou reescrever catalogo e ato do dono com o
Release Builder.

### 13.28 A publicacao da 1.0.1: etiqueta, release e o que ela nao move (30/11/2026)

**Foi pedido explicito do dono nesta rodada.** Nenhuma medicao anterior foi reescrita: as linhas que
diziam "sem etiqueta, sem release, sem `.apk`" eram verdade na hora em que foram medidas e agora tem a
data em que venceram. O que segue e o estado medido depois do ato.

- **Commit do lote.** `6c4f190` traz a correcao (`EcoBanco.java` com o pragma na porta de leitura, a
  blindagem de `executar()`), a cartilha de instrumentacao
  `android/src/androidTest/java/br/com/caracore/eco/aparelho/EcoBancoAberturaTest.java`, a certidao
  `dist/CERT-FINGERPRINT-1.0.1.txt` sanitizada e os textos. `775af8d` traz o bump `versionCode 2` /
  `versionName '1.0.1'` e as tres dependencias `androidTestImplementation` em `android/build.gradle`.
  Medido agora: `HEAD == refs/remotes/origin/master == 775af8d`, `0 / 0`.
- **Etiqueta.** `v1.0.1` anotada (objeto `c789316`), que se desambigua para `775af8d`. No remoto,
  `git ls-remote origin refs/tags/v1.0.1` devolve o mesmo par. A anotacao carrega as duas somas (pacote
  e certificado), o commit de origem, o hash do build sem assinatura e o placar do portao.
- **Release.** publica (`isDraft false`, `isPrerelease false`), `target = master`,
  `published_at = 2026-11-30T15:06:08Z`, com o selo **Latest** trocado de lado -- a 1.0.0 deixa de ser a
  mais nova. Tres ativos: `caracore-eco-1.0.1.apk`, `SHA256SUMS.txt`, `CERT-FINGERPRINT-1.0.1.txt`. O
  `.apk` baixado da release e identico byte a byte ao `dist/caracore-eco-1.0.1.apk` (`cmp`, 226.192 B).
- **Numeros do pacote.** SHA-256 `9aded61768708183dc1b8c087036e0a7370617fccebd00da8b183248e930ddfa`;
  assinatura so no esquema **v2** (v1 `false`, v2 `true`, v3/v4 `false`), 1 signatario; impressao do
  certificado `5d9d9d24a96dfeaeca3a9308b1dd3374518f5abe634cd4a61b1c727df411f51c` -- **a mesma** da 1.0.0,
  e por isso ele instala por cima sem desinstalar (`adb install -r` = `Success` no AVD).
- **Reprodutibilidade.** O build sem assinatura reproduz
  `7fdbd3583ca85e48ada1f667303addb033c9bb990a12bfdeb89d386db47af5b3` em duas corridas, uma delas com
  `--rerun-tasks`; as 15 entradas do zip tem nomes e somas iguais, e a diferenca para o assinado e de
  exatamente 4.096 B -- o bloco que o esquema v2 acrescenta depois do diretorio central. O pacote **nao**
  carrega o SHA do commit (`META-INF/version-control-info.textproto` = `NO_SUPPORTED_VCS_FOUND`), entao a
  amarracao artefato <-> fonte e externa: etiqueta + corpo da release.
- **O que a publicacao nao moveu.** Escrita em 30/11/2026 e **vencida**: re-medida em 06/12/2026 no ref
  `7a537c3` e nas superficies no ar, nenhum dos ponteiros abaixo esta atrasado. A loja
  (`download.caracore.com.br/eco/`) e o gateway ja descem a 1.0.1, o manifesto pedido pelo app e o ativo
  estavel da release (`docs/01` secoes 15.2 e 15.8), `…/releases/eco/latest.json` responde 200 com
  `version 1.0.1` (6.768 B, `9aded617`), a vitrine anuncia 1.0.1 e a publica esta colada no `HEAD`
  (`ChaveDoCanal.java:46`, nao mais `:37`). **Falta o proximo corte:** as etiquetas publicadas seguem com a linha vazia.
  Mover ponteiro de download, reescrever vitrine e reimplantar o gateway sao pedidos proprios do dono --
  e frente do Site Builder e do Release Builder, nao desta.
- **Continua sem prova:** aparelho fisico (tudo foi medido em AVD), o canal assinado de ponta a ponta e
  qualquer API 24/25 do `minSdk`. O `minSdk 24` e afirmacao de configuracao, nao de execucao.

## 15. Proximos passos antes de expandir o codigo do app

Nada aqui autoriza etiqueta ou release. **O primeiro commit e o primeiro push foram pedido
explicito do dono e executados em 28/11/2026** (a prova esta na V-47); os passos de
publicacao abaixo continuam atos do dono.

1. **Fechar a camada de dados** (`dados/`): `EcoBanco extends SQLiteOpenHelper` com `onConfigure`
   (`journal_mode=WAL`, `foreign_keys=ON`, `busy_timeout`), `onCreate`/`onUpgrade` usando
   `EsquemaBanco`, `ProjetorBanco implements OuvidorDoMotor` (sessao/segmento/transicao/alerta),
   repositorios (`zona`, `tag`, `sessao`, `leitura`, `alerta`, `periodo/regra`, `config`) e
   `ManutencaoBanco` (retencao + exportacao CSV).
   *Prova:* compilacao contra `platforms/android-35/android.jar` + teste local de `ProjetorBanco`
   na arvore `dominio`/`dados` (sem Android).
   **Estado medido em 29/11/2026:** o portao deste item fechou na arvore de trabalho — `validar-
   camada-dados.bat` deu `96 verificacoes / 0 falhas`, `PORTAO VERDE` (log
   `ferramentas\out\gate-k\t10-camada-depois.log`; eram `81 / 0` de manha, mesmo exit 0, log
   `t3-camada.log`) — e o que faltava nele era a regra D6 do buraco de emenda (secao 13.21), depois
   os cenarios compostos de zona, emenda e recobracao (secao 13.22). O que o verde nao cobre e o aparelho: medido, `dados/` tem 4 arquivos
   (`EsquemaBanco`, `Executor`, `ProjetorBanco`, `RecomposerBanco`) e nenhuma `SQLiteOpenHelper` —
   o helper do celular mora em `aparelho/EcoBanco.java` e so e exercitado num telefone de verdade.
   Verde de bancada nao e verde de aparelho.
   **Re-escrito em 30/11/2026 (secao 13.27):** a frase acima ganhou a outra metade. O `EcoBanco` do
   celular ja e exercitado num aparelho emulado, com cartilha propria em `src/androidTest` (nove
   casos, 0 falhas, 1 pulo no AVD API 33), e o `onConfigure` deste item precisou ser reescrito: o
   `PRAGMA busy_timeout` ia por `execSQL` e derrubava a abertura do pacote 1.0.0 publicado. O que
   falta continua sendo o aparelho fisico, e verde de bancada continua nao sendo verde de aparelho.
2. **Traducao de cores como funcao pura ANTES de qualquer desenho**: `CorEco` + `CorEcoTest`
   cobrindo V-18/V-19. *Prova:* JUnit local na esteira do `ReplayBancada`.
3. **Tokens visuais** `res/values/eco_semantica.xml` e silhuetas vetor (Gaspar/Eco), com o
   contrato da secao 8 (1 animacao, margem, `aria-hidden` + texto). *Prova:* medicao de contraste
   (V-24) + screenshot.
4. **Camada de sensores** (`sensor/`): `FonteSensores`, `BleLeitor` (ScanFilter por UUID,
   `MATCH_NUM_FOUND`, entrega em lote), `ServicoLeitura` em primeiro plano, `FonteManual` e o
   encaixe do `DeduplicadorLeituras`. *Prova:* compilacao + `aapt2 dump` do manifesto + teste com
   tag fisica na bancada.
5. **Telas** (`ui/`): painel de ocupacao com Eco por setor, detalhe da unidade, resumo do turno/
   janela do evento, alertas com "reconhecer", cadastro de zonas/tags (pareamento), limites por
   periodo, sintonia RSSI ao vivo, historico/exportacao. *Prova:* roteiro V-22 e V-23.
6. **Gradle e empacotamento**: `build.gradle`/`settings.gradle`/wrapper, `minSdk 24`,
   `compileSdk 35`, `--release 8` no dominio, `keystore.properties.example`, lint com
   `abortOnError`. *Prova:* APK debug gerado na maquina + `aapt2 dump` do manifesto +
   `apksigner.bat verify --print-certs` (o `apkanalyzer` instalado nao tem o verbo
   `signature`; medido em 28/11 — secao 13.4).
   **Parcialmente executado em 29/11/2026:** o APK debug v1 foi compilado e conferido com `aapt2`
   e `apksigner`; `versionName 1.0.0`, `versionCode 1` e a soma do wrapper estao definidos.
   O lint da rodada v1 apontou incompatibilidade de Base64 em API 24/25 e os testes Gradle tambem
   falharam antes de executar; **ambos foram corrigidos na raiz no mesmo dia** (secao 10.7 do
   `BUILD.md`), sem supressao e sem alterar o `minSdk`. Assinatura de release e os testes no aparelho
   continuam pendentes.
   Resultados e logs: secao 13.25 e `BUILD.md` secao 10.6.
7. **Os seis instrumentos de bancada** devem continuar verdes antes de qualquer expansao, e a
   contagem de hoje (28/11/2026, nesta maquina, reexecutada na arvore da Onda I — a da vitrine — e
   congelada em 49 arquivos sujos pelo `sha256sum` dos caminhos do `git status --porcelain -uall`,
   45 de codigo e instrumento mais 4 de superficie e documento, com `sha256sum -c` 49/49 `OK` no fim
   da corrida — recontado no fechamento da onda em 46 `OK` / 3 `FAILED`, os tres apenas documento e
   `docs/index.html` entre os `OK` (bloco "O que se mexeu depois das cinco corridas", secao 13.16);
   o resto desta linha esta nas secoes 13.15 e 13.16)
   e **cinco verdes e um que recusa por
   desenho**: `compilar-e-rodar-bancada.bat` (66 verificacoes / 0 falhas),
   `rodar-testes-unitarios.bat` (251 testes desde a rodada v2 de 29/11, quando entrou o
   `DescodificadorBase64Test` com 12 casos — remedido 29/11 as 17:32 em
   `ferramentas/out/v8b-unitarios.log` e na corrida Gradle da mesma arvore, 11 classes; a serie
   anterior era 239 desde a bancada composta de 29/11 a tarde, 234 na
   onda das alavancas e do raio, 161 na da linha de operacao, 142 na do convite, 98 na da faixa e 66 na do cliente), `validar-esquema.bat` (26 provas),
   `validar-canal-atualizacao.bat` (132 verificacoes / 0 falhas, com a sessao 11 do cartao),
   `validar-camada-dados.bat`
   (**96 / 0 — `PORTAO VERDE` desde 29/11/2026**, com a regra D6 da secao 13.21 e os cenarios
   compostos da secao 13.22; o item 1 desta
   secao esta fechado na **arvore de trabalho**, e o tronco ainda carrega o `58 / 7` de `7501f35`
   ate o dono autorizar o envio) e `gera-checksums.ps1` (`[ok]` com
   baixavel; `[NADA]` + saida 1 sem ele, que e o caso de hoje). Se a camada voltar a ficar vermelha,
   isso nao contamina o verde do canal: os dois portoes compilam juntos, e nada no `atualizacao/`
   depende do `dados/`.
   Registrado porque doeu: na abertura desta onda a camada parou no `[1/3]` (37 erros
   `cannot find symbol`) porque o globo `ferramentas\*.java` herdou o import novo do instrumento do
   canal; com `comum\` na lista ela voltou a medir os mesmos 58/7.
8. **So depois disso**: **documentacao** `docs/01..07` (arquitetura, modelo de dados, histerese,
   deteccao BLE/Wi-Fi, LGPD, telas, roteiro de validacao). O `README.md` em linguagem de loja com a
   metade tecnica em `BUILD.md` ja existe. O `git init` deste repo, que estava neste item, foi
   executado em 28/11/2026 como pedido explicito do dono (a guarda do `.gitignore` esta na secao 13.5
   e a prova do envio na V-47).
9. **Decisoes que pedem o dono antes do commit** (secao 16).

Passos da rodada de site e loja, que nao dependem de codigo de app:

10. **Fechar a homologacao do que ja existe**: V-29..V-35 estao medidos nesta rodada e
    esperam o Eco Validator recheca-los por conta propria (comando nomeado em cada caixa).
11. **Capturar o render da pagina** (V-36) em navegador real: **feito em 28/11/2026** (secao 12.9)
    no painel desta maquina, que abriu a 463 x 385 px. O que aquele tamanho nao mostra (duas
    colunas), a impressao em PDF, o `prefers-reduced-motion` do sistema e o TalkBack ficaram na V-46.
12. **Publicar o site e ato do dono**, na ordem de `BUILD.md` secao 8. O passo 1 (repo publico) foi
    executado em 28/11/2026; faltam Pages na branch `master` com pasta `/docs`, registro
    `eco.caracore.com.br` e a conferencia do 200 e do `CNAME` servidos (V-37).
    > **Passos 2, 3 e 4 fechados na noite de 28/11/2026, medidos e recontados na secao 12.7** (Pages
    > `built`, dominio 200, `CNAME` 200, sha do servido igual ao blob de `origin/master`). O que
    > permanece como pendencia real, e nao estava escrito aqui: **enviar o que este disco ja tem
    > modificado**, porque a pagina no ar e a de antes das ondas de distribuicao, cliente, aviso,
    > convite e corte do Gaspar.
    > **Recontado em 29/11/2026:** aquela pendencia de envio foi fechada pelos despachos do proprio
    > dono (`cd4131c` levou os textos, `7501f35` levou os 45 arquivos tecnicos). O que resta e **um
    > ato so**, do dono: pedir a reconstrucao do Pages (secao 13.19, com a prova sendo o sumario
    > servido). Publicar release, manifesto ou catalogo de gateway **nao** e mais desta frente —
    > desde 29/11/2026 e do Release Builder (secao 13.20).
13. **Escolher o canal de distribuicao do `.apk`** (secao 16, item 9) antes de escrever
    catalogos ou pagina de download: a escolha muda superficie ja escrita, e o contrato atual
    de proposito nao fecha nenhum canal.
14. **Primeiro pacote**: Gradle (item 6) + chave de liberacao do Eco (custodia do dono, execucao e
    assinatura pelo Release Builder — secao 13.20; o Eco Builder nao acessa chave privada) +
    `SHA256SUMS.txt` e `CERT-FINGERPRINT.txt` nascendo **junto** do `.apk` (V-38). A casa ja
    teve certificado publicado que nao batia com a chave em uso; a regra do Eco e nao deixar
    o pacote sair na frente da impressao digital.
15. **Entrar na Central de downloads da casa** (V-44) com versao, SHA-256 e estado de homologacao,
    na forma que o catalogo ja usa para os outros produtos — execucao do Release Builder
    (secao 13.20), autorizacao do dono. O link de download na vitrine do Eco so
    existe depois deste item, e nunca antes.
16. **Varredura de vizinhanca a cada toque na pagina** (V-45): os selos da secao `#cso` sao copia de
    `cso-transp.caracore.com.br/disponibilidade.html` e do catalogo da central. Se o CSO promover o
    Transportes, a vitrine do Eco e um dos espelhos a atualizar no mesmo ciclo — e o mesmo vale para
    qualquer frase que a casa escreve sobre outro produto.

## 16. O que este documento nao decide

1. **Produto primario da vitrine**: restaurante (turnos) ou evento/show (janelas por setor)?
   O motor atende os dois; a loja e a copia de tela precisam de um primeiro cliente.
2. **Arte do Eco**: produzir do zero ou derivar da familia visual do Gaspar (mesma linguagem,
   novo retorno/ondas)? Envolve licenca e patrimonio da casa.
3. **Onde o Eco mora na tela**: peca no cabecalho, cartao por setor, ou os dois (o documento
   assume os dois, com o cartao por setor como canal primario).
4. **Segunda superficie**: mostrar o estado em tela de evento/TV local pela LAN (opcional,
   off-por-padrao) — se sim, e o primeiro item de LAN do produto.
5. **Dwell da cor** (2 ciclos) e **periodo de amostragem** (30 s): aceitar o default ou medir com
   o dono em bancada antes de virar padrao gravado.
6. **Vermelho com vibracao no pulso** (app de equipe) — utilidade real contra ruido em evento.
7. **Qual tag/pulseira comprar** (fabricante, UUID propio, intervalo de broadcast): e escolha de
   mercado e de custo, nao de codigo.
8. **Medicao de acesso no site**: a pagina de hoje nao carrega analitica nenhuma, e isso foi
   escolhido por ser o menor caminho para um dominio sem politico de cookie (secao 12.2). Ligar
   o GA4 que a casa ja usa no site central e ato do dono e exige reescrever o texto de
   privacidade da pagina, nao so colar um script.
9. **Canal de distribuicao do `.apk`**: release do GitHub (e o que o contrato de `dist/` assume
   ao nao inventar URL), arquivo servido pelo proprio Pages, ou catalogos abertos. Cada um tem
   um custo diferente para a equipe de eventos (tamanho, autenticacao, permanencia do link).
   Nenhum deles foi escolhido, e a pagina nao promete nenhum.
   *Andou nesta rodada (28/11/2026):* a porta da loja da casa ganhou endereco canonico em codigo
   (`FichaDaLoja`), com a ancora que amarra o anuncio do gateway ao mesmo arquivo (docs/01 secao 7.1).
   Isso **nao** escolhe o canal: so impede que loja e gateway passem a prometer dois arquivos. O que
   continua com o dono e o de sempre — publicar em qual servidor (D-2), manter ou enxugar os hosts de
   github (D-3) e a primeira liberacao.
10. **Se o documento de alinhamento volta a ter acento**: `docs/00` foi escrito sem acentos
    (heranca das secoes antigas), enquanto `README.md`, `BUILD.md`, `dist/README.md` e a pagina
    usam acentos. A regra ASCII da casa vale para codigo e script; para prosa e opcional.
    Normalizar e barato e nao muda fato nenhum — por isso esta aqui como escolha, nao como erro.
11. **Endereco de suporte do Eco**: a pagina e o `README.md` apontam para a wiki da casa e para
    o e-mail de suporte ja usado nos outros produtos. Se o Eco precisar de caixa propria, e
    decisao de loja, nao de codigo.
12. **Ed25519 em Android antigo** — as tres saidas com o peso de cada uma estao em `docs/01`
    secao 8 (D-1). Nada se escolhe aqui antes de existir o projeto Gradle, e a recusa com nome e o
    comportamento correto enquanto a decisao nao vem.
13. **Onde o `latest.json` do Eco e servido e quem o assina** — `docs/01` secao 8 (D-2 e D-5).
    Envolve DNS e servidor, que nao sao deste repo; a ferramenta de assinatura do Eco e pedido
    separado do dono porque escreve uma liberacao.
14. **Hosts do GitHub na lista de hosts permitidos e a pasta do pacote baixado** — `docs/01`
    secao 8 (D-3 e D-4). A primeira amplia superficie sem necessidade hoje; a segunda se decide na
    onda da tela, e nenhuma das duas mudou o codigo por acaso.
15. **O botao "ligar/desligar a checagem do canal"**: o pedido da etapa fala em checagem **opcional**
    e nao bloqueante. O que existe hoje e a metade medida: nenhuma decisao de uso do Eco depende da
    rede, a cadencia tem piso de 60 s e teto de 24 h, o pedido manual fura o atraso e nada do
    aparelho viaja no endereco (V-53). O que **nao** existe e uma escolha gravada do lojista para
    desligar a checagem — isso e tela, e tela e onda 5. Nao foi escrito codigo de bandeirola para
    preencher a lacuna: sem a tela, um campo salvo seria promessa sem caminho. Registrar a decisao
    de onde ela mora (`config` do banco local, padrao ligado) na onda da tela.

## 17. Onde eu posso ter errado (declarado, nao escondido)

- Os numeros "verdes" acima sao medidos nesta maquina em 28/11/2026 e envelhecem no proximo
  commit: quem for homologar recheca os seis instrumentos, nao confie nesta tabela.
- `EsquemaBanco` e `validar-esquema.bat` foram provados contra SQLite de escritorio; **o
  SQLite do Android 7 (API 24) ainda nao foi exercido** — em especial o comportamento de
  `strftime` no gatilho e `AUTOINCREMENT`. Nao ha como provar isso sem aparelho/Gradle.
- Nenhuma linha de `dados/` alem de `EsquemaBanco` existe: as caixas V-17..V-28 e V-37..V-38 sao
  `AGUARDANDO HOMOLOGACAO` por ausencia de objeto, nao por reprovacao. V-36 saiu dessa lista em
  28/11/2026, quando o navegador abriu; o que dela faltou virou V-46.
- A promessa "a cor atrasa no maximo ~60 s" e derivada dos defaults atuais
  (`amostragem_inventario_ms = 30 s`, dwell proposto de 2 ciclos). Ainda nao foi medida em
  varredura real de Android, onde o sistema pode adiar o servico em primeiro plano.
- O termo "leitura em 1 s a 5 m" (secao 10.1) e uma hipotese de projeto, **nao um resultado**;
  V-22 existe justamente para medi-lo ou derruba-lo.
- Durante a prova do esquema, uma linha de aviso do SQLite (`FOREIGN KEY constraint failed`)
  aparece em `out\esquema\prova-aviso.log`: ela e **esperada** (e a recusa de um trecho sem
  visita que a propria prova enfiou). O portao nao a conta como falha; se alguem achar isso
  estranho, a alternativa seria perder a prova da chave estrangeira.
- `caracore-site` nao foi tocado. O TCC entrou aqui como referencia lida, com caminho e URL.

Da rodada de site e loja (28/11/2026):

- **O render da pagina nao foi visto em navegador** (V-36 continua aberta). O que a secao 12
  registra sao fatos de estrutura recontados na noite de 28/11, depois do corte do Gaspar
  (secao 13.13): **12 `id`** no arquivo, **10 ancoras internas distintas em 12 ocorrencias** e
  nenhuma ancora morta (cada `href="#..."` tem o `id` correspondente), zero recurso externo,
  **10 URLs distintas** de saida com 200 e contas
  de contraste refeitas pela formula da WCAG. A linha antiga dizia "13 ids, 11 links internos":
  eram os numeros da pagina com a secao `#dupla` e o botao do Gaspar, e foram substituidos em vez
  de preservados.
  Ninguem pode dizer que "a pagina ficou bonita" com estas linhas: precisa de screenshot.
- **Duas promessas quase erradas que a medicao pegou**, e que invalidam print antigo:
  (a) a primeira versao do `gera-checksums.ps1` somava qualquer arquivo e escreveu em `dist/`
      um `SHA256SUMS.txt` continendo so o `README.md` — um manifesto afirmando que havia o que
      baixar. O arquivo foi apagado e o instrumento passou a aceitar so baixaveis (`-Padrao`),
      com saida 1 quando nao ha nada;
  (b) o `rodar-testes-unitarios.bat` devolvia saida **0** ate com portao vermelho, porque o
      `endlocal` apagava a variavel com o codigo antes do `exit /b`. Um portao que mente
      verde e pior que um portao ausente. Corrigido e re-medido nos dois caminhos (1 na
      falha provocada, 0 no verde real).
- **`apkanalyzer apk signature --print-certs` nao existe** no build-tools desta maquina (o
  erro lista os verbos disponiveis). O instrumento correto e `apksigner.bat verify
  --print-certs`, chamado por caminho completo porque nao esta no PATH. Se esse comando
  errado estiver em manual de outro produto da casa, ele tambem esta errado la — corrigir
  os vizinhos e pedido proprio, nao desta rodada.
- **As provas de manifesto e de `.gitignore` usaram objeto de fora**: um `.apk` real de outra
  linha da casa (lido sem tocar, so para o `certutil`/`Get-FileHash`/`sha256sum` baterem) e um
  `git init` descartavel em pasta temporaria com nomes-armadilha. O instrumento esta provado;
  o artefato do Eco continua nao existindo, e e isso que a pagina diz.
- **Os HEX da pagina nao sao os tokens do app.** A ficha escura que salvou o limao do contraste
  vive em `docs/index.html`; `eco_semantica.xml` sera medido no fundo real das telas (V-24).
  Pagina web verde nao homologa aplicativo verde.
- **Nada foi commitado, enviado, etiquetado ou publicado**, e o `caracore-eco` ainda nem e
  repositorio git (medido: `git rev-parse` responde `not a git repository`). Os passos de
  publicacao estao escritos em `BUILD.md` secao 8 como atos do dono.
  **Essa linha e o estado daquele momento, e foi vencida no mesmo dia:** o `git init` aconteceu,
  o `origin` aponta para o repo publico e houve envios autorizados pelo dono — a prova esta na
  V-47. Etiquetar e publicar continua sem prova: nao ha tag, nao ha release, nao ha `.apk`.
  **Essa ultima frase venceu-se em 30/11/2026:** ha duas etiquetas (`v1.0.0`, `v1.0.1`), duas releases
  publicas e dois `.apk` assinados em `dist/`. O que continua sem prova nao e a existencia do artefato,
  e o canal: **vencido em 06/12/2026** (gateway 200 com `version 1.0.1`, publica colada no `HEAD`). Medicao na
  secao 13.28.

Da rodada da vitrine CSO (28/11/2026):

- **O termo "Release Candidate" nao tinha chao.** A diretriz pedia esse rotulo para o Transportes;
  varrido o texto das superficies publicas da linha, ele nao aparece em nenhuma (o vocabulario RC da
  casa esta no Hub). O dono decidiu entao **copiar o que o CSO diz**, e a vitrine escreve "Em
  desenvolvimento · alvo 08/11/2028". Se alguem preferir o termo interno, isso e mudanca de superficie
  em tres lugares: o selo, a frase do cartao e a tabela da secao 12.8.
- **"Checker virtual" nao e o nome publicado.** As paginas da linha escrevem **Virtual Tracker**,
  definido como capacidade dentro do Transportes, nao produto separado. A vitrine segue o nome
  publicado; a palavra da diretriz ficou so neste registro.
- **Um detalhe de cor que quase virou sinal.** Os selos novos nasceram com bordas tintadas
  (`#B9CDBA`, `#C5CBD0`); medidas contra o cartao branco deram **1,68:1** e **1,64:1** — uma borda que
  nao significa nada para quem nao ve cor e ainda fingia carregar o status. As bordas voltaram a ser
  a `--linha` decorativa de todos os cartoes, e o status ficou no glifo ●/○ mais a palavra. O texto
  dos selos mede 5,13:1 (verde) e 5,47:1 (neutro).
- **Frases sobre produto alheio sao as mais frageis deste repo** e por isso ganharam caixa propria
  (V-39..V-45): envelhecem quando o
  outro produto muda, e a unica defesa e reler a fonte. Nada aqui saiu de memoria — cada aspa desta
  secao veio de um `curl` de hoje.

Da varredura de numeros depois da vitrine (28/11/2026):

- **Quatro numeros deste documento estavam velhos**, e todos eram minha propria sobra de rodada
  anterior: a tabela da secao 12 dizia `370 linhas; 21.135 bytes`, a V-29 dizia "as 5 URLs de saida" e a
  nota sobre o render dizia "12 ids, 10 links internos". Cada um foi recontado no arquivo naquela
  rodada, nao de memoria, e o `curl` de cada destino voltou **200**.
  **Esta nota nao repete os valores vivos de proposito**: quem os quiser le a tabela da secao 12.1 e as
  caixas V-29/V-30, que sao a unica fonte. Um numero escrito com "hoje" dentro de uma nota de rodada
  envelhece na rodada seguinte — foi exatamente assim que os quatro ficaram velhos, no mesmo dia.
- **A V-31 listava sete ratios de contraste que nao existiam em lugar nenhum** deste documento: eram
  de uma paleta que nao e mais a da pagina. A lista saiu e a tabela da secao 12.5 virou a unica fonte
  dos numeros. Uma caixa de validacao que cita valores nao tabelados e a mesma falta que o manifesto
  de favor: parece prova, nao e.
- **Contar linhas tem mais de um metodo, entao o numero foi medido por dois caminhos** e eles batem:
  `wc -l` e `len(splitlines())` dao o mesmo inteiro, porque o arquivo termina com quebra de linha. O
  valor que a tabela publica hoje e recontado por esses dois caminhos a cada rodada; o `434` que
  circulei numa nota anterior nao sai de nenhum dos dois metodos e foi corrigido na hora.
- **Os quatro instrumentos foram reexecutados depois de tudo**: bancada `66 verificacoes / 0 falhas`,
  cartilha `OK (21 tests)`, esquema `26 provas, zero falhas`, soma de pacotes `[NADA]` com saida **1**
  medida sem pipe (medida com pipe tinha saida `0` do `tail` — o numero do meio do canal nao e o do
  programa). `dist/` continua com o `README.md` e nenhum `SHA256SUMS.txt`.

Da captura em navegador (28/11/2026):

- **A rodada anterior escreveu "o painel nao abriu", e desta vez ele abriu.** A diferenca nao foi o
  painel: foi a ordem. Antes a primeira chamada fazia abrir aba e navegar na mesma passada e
  pendurava; agora a aba foi criada sozinha, depois navegada, e a pagina carregou. O que ficou
  verdadeiro das duas vezes: **esta maquina nao tem navegador largo por dentro do painel** — abriu a
  463 x 385 px e nao ha operacao para mudar isso (`resize_page`, `set_device_metrics_override`,
  `emulate_media`, `print_to_pdf` = `Unsupported`; `Control+-` nao altera o `innerWidth`).
- **Promovi a V-36 pela metade, e digo qual metade.** Render, arvore de acessibilidade, contraste
  computado, zero recurso externo visto pelo `performance` do navegador e dois cliques reais (indice
  e FAQ) estao medidos. Janela larga, PDF de impressao, `prefers-reduced-motion` do sistema e
  TalkBack **nao** estao, e por isso viraram V-46 em vez de sumirem dentro de uma caixa verde.
- **Um defeito que so o navegador achou**: os selos novos ficaram fora da lista de bordas da regra
  `print`. No papel a pilula perde o contorno (1,44:1 sobre branco) e imprime na cor da tela. Nada
  se perde de informacao (o status vai na palavra), entao nao corrigi de passagem: a correcao e uma
  linha nos CSS e a prova e reimprimir. Esta na V-46, com o nome do seletor.
- **Os numeros que a pagina afirmava sobre si mesma bateram com o navegador**: 5,13:1 e 5,47:1 dos
  selos, 0 recurso externo, 11 `href` de saida, 1 `h1` e 10 `h2`, um unico elemento animado (`.onda`).
  O `grep` e o navegador concordaram — o que nao quer dizer que o `grep` fosse dispensavel, quer
  dizer que a conta estava certa antes.
- **As capturas moram em `out\validacao\2026-11-28\`, que o `.gitignore` barra.** Sem decisao do dono,
  elas ficam nesta maquina e o documento carrega os SHA-256; versionar as imagens e pedido proprio.

Da primeira importacao e dos dois primeiros pushes (28/11/2026):

- **O que subiu.** `git init -b master`, `origin` em `https://github.com/chmulato/caracore-eco.git` e
  um commit com **50 arquivos / 8.627 linhas**: `52c076086358d6cdb02a220a0ac03206168bb383`. A ordem do
  portao foi a da casa: os 50 SHA-256 congelados em `out\validacao\2026-11-28\congelado-pre-gate.sha256`
  (08:03:17), depois os tres instrumentos (`PORTAO VERDE`: bancada 66/0, cartilha `OK (21 tests)`,
  esquema 26/0, todos gravados entre 08:03:24 e 08:03:41), depois a reconferencia dos mesmos 50 hashes
  contra o disco, e so entao o commit. O gate escreve so em `out/` e `ferramentas/out/`, que o
  `.gitignore` barra — por isso ele nao move hash de nada que entra.
- **A guarda funcionou no repo de verdade, nao num ensaio.** `git add --dry-run -A` listou 50 nomes e
  **zero** coincidencias para `.class`, `out/`, `.db`, `.log`, `.jks`, `.keystore`, `.pem`, `.apk`,
  `local.properties`. `out/` e `ferramentas/out/` ficaram fora, entao as capturas da V-36 e os `.class`
  da bancada nao foram enviados.
- **`main` nunca existiu aqui.** O repo foi criado vazio com `default_branch = main` (placeholder, sem
  ref). O push da `master` fez o GitHub apontar o padrao para `master` sozinho; medido depois:
  `branches` = `[master]`, `default` = `master`. Nao houve o que apagar.
- **Uma frase deste documento foi vencida pelo proprio push**, do mesmo jeito que aconteceu no Gaspar:
  o texto media `github.com/chmulato/caracore-eco` = **404** e dizia isso na secao 12.2, na V-37 e no
  `dist/README.md`. O 404 era verdade antes do envio; virou 200 no instante do push. As cinco frases
  foram reescritas no commit seguinte, `c81c211`, que e historico e por isso pode ser nomeado aqui. O
  SHA deste que o nomeia nao pode ser escrito neste arquivo: ele nasce deste commit, e fica na conversa.
- **O `raw` por nome de branch atrasa, o por SHA nao.** Depois do segundo push, `ls-remote` ja apontava
  para `c81c211…` e o `raw/…/master/docs/index.html` ainda devolvia os bytes do commit anterior (medido
  duas vezes, com e sem `Cache-Control: no-cache`). A conferencia do "o que esta no ar" passou a ser
  feita na URL com o SHA pinado — que bateu com o blob. Isto esta na V-47 porque e o tipo de erro que
  faz alguem jurar que o envio falhou, ou jurar que um arquivo velho era o novo.
- **O gate foi reexecutado na arvore de cada commit**, nao herdado do anterior: congelado dos 50 hashes
  as 08:18:24, os quatro instrumentos depois, e a reconferencia 50/50 OK antes do `git commit`. Entre o
  primeiro e o segundo envio o que mudou foi texto (`git diff --name-only` = cinco arquivos de
  documento); nenhum `.java`, nenhum `.sql`, nenhum `.bat`.
- **O que o push nao e.** Pages continua desligado (`repos/…/pages` = 404), `eco.caracore.com.br`
  continua sem resolver, nao ha etiqueta, nao ha release, nao ha `.apk`. Abrir o codigo nao publica
  aplicativo, e a pagina agora diz isso na propria tela.
  > **Duas dessas quatro frases venceram na noite do mesmo dia** (medicao na secao 12.7 e V-37):
  > o Pages foi configurado e o dominio passou a servir 200. As outras duas continuam de pe —
  > **nao ha etiqueta, nao ha release, nao ha `.apk`** — e por isso a frase central ("abrir o codigo
  > nao publica aplicativo") segue verdadeira: o que o Pages serve hoje e a pagina de leitura, sem
  > pacote. O registro acima fica como foi medido de manha, com a data dele.
  > **Essa "Continua de pe" caiu em 29--30/11/2026** (secoes 13.26 e 13.28): ha duas etiquetas
  > (`v1.0.0`, `v1.0.1`), duas releases publicas e dois `.apk` assinados. A frase central, no entanto,
  > nao se desfaz com isso: o que o Pages serve ainda e so a pagina de leitura, porque o binario e
  > gitignored e mora na Central (`download.caracore.com.br/eco/`) e nos ativos da release. Abrir o
  > codigo continua sem publicar aplicativo -- o pacote passa por outro caminho, com pedido proprio.
- **Fim de linha: medido e nao consertado de passagem.** Os `.bat` do disco sao CRLF e o blob saiu LF
  (`core.autocrlf=true`, sem `.gitattributes`). Corrigir seria acrescentar um arquivo que nao estava no
  recorte aprovado, entao virou V-48 com o numero de bytes medidos e a comparacao com `caracore-site`
  e `caracore-pdv`.

Da rodada do canal de atualizacao (28/11/2026):

- **A primeira versao da sessao 1 do instrumento nao provava nada.** Ela mutava o payload e
  **re-assinava** o resultado: a assinatura de um documento coerente confere, e o caso estava verde
  contra um ataque que nao era o ataque. Corrigido na mesma onda com tres pernas que nunca
  reassinam (payload trocado por baixo da assinatura, 1 byte dentro do `payload`, 1 byte dentro da
  `signature`). A contagem desta onda e a primeira que o instrumento corrigido produziu; a versao
  tautologica nunca foi registrada como resultado em documento, e nao escrevo numero do que nao medi.
- **Um comentario prometeu o que o codigo nao fazia.** `ChaveDoCanal.normalizar` dizia aceitar as
  cercas de PEM (`openssl ... -pubout`), e o codigo teria lido a chave colada pelo dono como lixo:
  tirar so os tracos deixa `BEGINPUBLICKEY` dentro do base64. Implementado o que estava escrito
  (descartar linha que comeca com `-----`) e a promessa virou verificacao na sessao 9. Este e o
  tipo de defeito que so aparece no dia em que a chave existir — por isso a linha agora tem prova.
- **Duas recusas entregavam o token em vez do campo.** A tela de suporte mostraria `"2.5"` ou
  `sha256sum` em vez de `versionCode`/`sizeBytes`. `ManifestoEco` passou a embrulhar a recusa do
  leitor com o nome do campo. Uma assercao de total (`recusasNomeadas >= 22`) foi trocada pela
  enumeravel (`guardasSemCampo == 3`), que e a que se pode recheca.
- **Um teto de cadencia estava errado e eu o tinha escrito como razoavel.** Tentativa sem resposta
  heredava o teto de 24 h da conferencia sem novidade: uma loja que passou a semana offline so
  descobriria a atualizacao **um dia** depois de a rede voltar. Corrigido com teto proprio de 1 h,
  o motivo gravado na constante, e o caminho de ida do pedido manual (`pedidoManualLibera`). O nome
  do caso antigo ("uma falha pode ser repetida") tambem estava errado: virou tres assercoes da
  regra medida.
- **`apkUrl` com host do GitHub na lista antes de existir release** (docs/01, D-3). Deixei e
  registrei como decisao do dono em vez de cortar, porque o `apkUrl` real de um ativo de release
  redireciona para `objects.githubusercontent.com` — mas a superficie ampliada sem necessidade e um
  custo real, e por isso esta nomeada, nao embutida no texto.
- **Diagnostico errado meu, na onda da camada de dados.** O `ProvaCamadaDados` nao compilava por
  renomeacao `texto` → `umTexto` meio aplicada; eu tinha escrito, na rodada anterior, que o problema
  era leitura mal enderecada. Corrigi a definicao e os dois chamados de `PRAGMA integrity_check`, e
  **o resultado da camada nao mudou**: continua `58 / 7` (relido hoje, 10:37 local, com as 7 falhas
  nomeadas em BUILD.md secao 2). Nada do canal depende dessas 7, e nada delas foi consertado de
  passagem nesta onda. **Vencido no mesmo dia (secoes 13.21 e 13.22):** as sete causas foram corrigidas
  e o portao fechou `81 / 0` de manha e `96 / 0` a tarde na **arvore de trabalho**; o `58 / 7` continua
  sendo o numero do **tronco** (`7501f35` la, `60ebc3a` hoje), porque nada foi enviado sem a palavra do
  dono.
- **Nada foi enviado, etiquetado, publicado ou empacotado nesta onda**, e nada foi commitado: o
  lote inteiro esta no disco de `D:\onedrive\dev\caracore-eco` esperando a palavra do dono. `dist/`
  segue com 1 arquivo, nenhum `.apk` foi gerado, nenhuma chave foi criada, e o `git status` da
  entrega nao mostra `latest.json` assinado nem `.pem` em caminho nenhum.

Da rodada da distribuicao direta (28/11/2026):

- **Escrevi um numero antes de medi-lo.** A ficha de `dist/README.md` saiu do lote dizendo
  `verificacoes: 124 | falhas: 0` — a sessao 10 ainda nem tinha rodado, e o 124 foi chuto meu. O
  instrumento foi executado depois e devolveu **120 / 0**; o 124 foi corrigido no lugar, com o total
  anterior (94) nomeado ao lado. E a mesma familia de erro da rodada do canal, e por isso a regra da
  casa nao e "numero aproximado": e numero medido com o comando nomeado.
- **Tambem chutei a janela do navegador.** Escrevi "500 x 375 px" na secao 13.9 sem medir; a captura
  real e um PNG de **512 x 439** (contado no arquivo), e a chamada que leria `innerWidth` expirou sem
  resposta — entao a largura em CSS **nao** esta medida, e a frase agora diz isso em vez de fingir.
- **A primeira execucao da sessao 10 nao compilou.** O helper de leitura de arquivo usou
  `FileInputStream` sem o caminho qualificado e o `[1/3]` devolveu `cannot find symbol` com saida 1.
  Corrigido e reexecutado; os dois numeros acima sao do segundo run, e um portao que nao compila nao
  e um portao verde com defeito — e portao nenhum.
- **Uma mudanca inerte entrou no lote e por isso e declarada aqui.** `ConferenciaDePacote` trocou
  dois literais `"SHA256SUMS.txt"` pela constante `FichaDaLoja.ARQUIVO_DE_SOMAS`: mesmo valor, mesmo
  comportamento, zero risco — e exatamente por parecer inerte que ela aparece nomeada, para que a
  prova antiga da sessao 6 continue atribuivel ao codigo de hoje.
- **A copy da pagina nova foi conferida contra a regra da casa, nao contra o meu ouvido.** `docs/01`
  recebeu uma frase com acento ("só também é") e uma palavra em ingles ("accompanied") que o
  `grep` byte a byte pegou antes de virar documento. A pagina `docs/index.html` e os READMEs tem
  acento por escolha; `docs/00`, `docs/01` e codigo nao tem.
- **O que estava em `#aberto` foi realocado, nao apagado.** Os comandos de conferencia
  (`certutil`, `sha256sum`), a regra dos 64 caracteres e a medida de que a Central de downloads ainda
  nao lista o Eco continuam na pagina, agora dentro de `#distribuicao`, e a secao antiga aponta para
  la. A sessao 10 le a pagina da arvore e confere os seis campos e a ausencia de link de download,
  entao a mudanca de lugar nao quebrou nenhuma assercao — o que provou foi o contrario: as assercoes
  foram escritas depois de a pagina existir, e passaram no primeiro run verde.
- **Nada fora deste repo foi tocado.** `caracore-loja`, `caracore-site`, `caracore-mascote` e
  `caracore-ink` seguem intocados, e nenhuma configuracao do `api.caracore.com.br` ou do
  `download.caracore.com.br` foi mexida: o que esta aqui e o endereco que o **app** aceita e a ficha
  que a **pagina** mostra, nao o servidor que os serve. Nenhum `git push`, nenhuma etiqueta, nenhuma
  release, nenhum `.apk`, nenhuma chave criada ou lida de `E:\CC_KEYS`.
