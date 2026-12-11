# Checklist de homologacao fisica do Eco - consolidado em 10/12/2026

Consolidado escrito em **10/12/2026** sobre a ponta local `24d48bd` (15 commits a
frente de `origin/master` `41da1aa`, 0 atras). Escopo: auditar e fechar a lista de
pendencias da etapa final da linha 1.0.6 nas tres frentes pedidas -- pt-BR em
navegrafao/grafico/persistencia, roteiro de teste em hardware fisico e fluxo de
assinatura oficial do manifesto -- e deixar o roteiro unico para a sessao com
aparelho na mao.

Modo desta execucao: **somente leitura na arvore**, exceto este arquivo e duas
linhas de ponteiro (`docs/04`, `ionic/README.md`). Nenhum `git push`, nenhuma
etiqueta, nenhuma release, nenhuma alteracao em vitrine, `latest.json` ou no
repositorio `caracore-site`. Nenhum acesso, listagem ou consulta a `E:\CC_KEYS`
ou a `E:`. Os instrumentos desta rodada ficaram em `ferramentas/out/homolog-10-12/`
(pasta ignorada pelo git) e os numeros abaixo se reconstituem a partir dos logs dela.

## 1. A base medida, antes de qualquer conclusao

| O que a ordem nomeou | O que esta no disco | Diferenca |
| --- | --- | --- |
| commit base `d08194d` | `d08194d` existe, mas e **ancestral** de cabeca: "feat(react): endurece leitura Bluetooth e reduz bundle na 1.0.3", 07/12/2026 18:59 | **51 commits** separam `d08194d` de `24d48bd`; a base esta vencida |
| v1.0.6 | etiqueta `v1.0.6` -> `7a19c10` (09/12/2026 18:37), release publicada `Latest` | continua a versao publicada mais nova |
| versionCode 7 | `ionic/android/app/build.gradle:27-28` ja declara `versionCode 8` / `versionName "1.0.7"` (subiu em `e86e17f`) | a linha viva e a 1.0.7; o 7 e o que esta no ar |

Nada nesta auditoria foi concluido contra `d08194d`: as medicoes abaixo sao da
arvore `24d48bd`, que e o que existe para homologar. A vitrine e o `latest.json`
da 1.0.6 publicada nao foram tocados.

## 2. Suite de validacao local - placar da rodada

Comandos executados em sequencia, um por vez, sem dividir CPU (10/12/2026
23:08-23:12 local). Log nomeado em `ferramentas/out/homolog-10-12/`, exit code em
`placar.txt`.

| Portao | Comando | Veredito | Tempo | Placar medido |
| --- | --- | --- | --- | --- |
| Unitarios de mesa | `ferramentas\rodar-testes-unitarios.bat` | **verde** | 19 s | `OK (743 tests)` |
| Esquema SQL | `ferramentas\validar-esquema.bat` | **verde** | 6 s | `PORTAO VERDE - 32 provas no banco, zero falhas` |
| Camada de dados | `ferramentas\validar-camada-dados.bat` | **vermelho** | 40 s | `verificacoes: 101`, `falhas: 1` -> `[FALHA] 11 tabelas no arquivo` |
| Canal de atualizacao | `ferramentas\validar-canal-atualizacao.bat` | **verde** | 32 s | `verificacoes: 147`, `falhas: 0`; `6 pacotes` e `30 recusas`; variante da chave `10` provas, `0` falhas |
| Testes da casca | `npm test` em `ionic/` | **verde** | 15 s | `# tests 80 / pass 80 / fail 0 / skipped 0` |
| Build da casca | `npm run build` em `ionic/` | **verde** | 9 s | `index-CidvWoqT.js 447.31 kB`, `built in 3.96s` |
| Testes do Gradle | `./gradlew testDebugUnitTest --rerun-tasks` | **verde** | 62 s | 52 suites, **744 testes, 0 falhas, 0 erros, 0 pulos** |

O unico vermelho e o pino das 11 tabelas, que **nao e uma regressao da 1.0.6
publicada**: `git show v1.0.6:.../EsquemaBanco.java | grep -c CREATE TABLE` = 11, e
`origin/master` (`41da1aa`) tambem = 11. A 12a tabela (`janela_radio`,
`EsquemaBanco.java:226`) entrou em `c50e921`, que e um dos 15 commits ainda nao
enviados. Item com dono na secao 7.

## 3. Eixo 1 - pt-BR em navegacao, grafico e persistencia

**Esta fechado, medido hoje:**

- O helper e um componente React, nao um dicionario: `ionic/src/i18n/index.tsx:33-39`
  devolve fragmento de texto puro (nao abre tag nenhuma), e o `I18nProvider` grava
  `document.documentElement.lang` e `document.title` (`index.tsx:22-23`).
- Catalogo com **225 chaves** em `ionic/src/i18n/pt-BR.ts`; o fallback e o proprio
  pt-BR, e uma locale desconhecida cai em pt-BR (`ionic/src/i18n/core.ts:9-10` e a
  cadeia de escolha em `core.ts:22-35`).
- Cobertura: `App.tsx` tem **53 ocorrencias** de `LocalizedLabel` (52 usos + import)
  e os rotulos restantes passam por `t()` inline. Nao ha string de tela escrita fora
  do catalogo: `ionic/src` tem **0 ocorrencias** de `Intl.`/`toLocale` e os unicos tres
  `.tsx` da arvore sao `App.tsx`, `i18n/index.tsx`, `main.tsx`.
- Navegacao: nao ha abas nem roteador -- uma `IonPage` com trilha de perfuracao
  rotulada por `t('cut.trail')` (`App.tsx:389-410`) e dias da semana pelo catalogo
  (`App.tsx:128`).
- Persistencia: **0** ocorrencias de `localStorage`/`sessionStorage`/`indexedDB` em
  `ionic/src` - tudo vai pelo plugin `EcoCoverage`, e no banco todo instante e
  INTEGER em epoch-millis. A unica string chaveada por data e `dia_local`
  (`EsquemaBanco.java:101`), gravada em ISO sem locale (`FormatadorTempo.java:112`,
  `%04d-%02d-%02d` sob `Locale.US`), ou seja, **nenhum dado gravado depende de idioma**
  -- trocar a lingua da loja nao reescreve nem invalida nada.
- Formatacao ao balcao ja e brasileira: `dd/MM/yyyy HH:mm:ss` (`FormatadorTempo.java:59`),
  `HH:mm:ss` (`:63`), `dd/MM HH:mm` (`:67`), `HH:mm` do minuto do dia (`:122`).

**Fica aberto, e se nomeia aqui:**

- Os idiomas `en`/`es`/`it` existem como tipo (`core.ts:3`) mas nao como arquivo:
  `catalogs = { 'pt-BR': ptBR }` (`core.ts:10`). Para o Eco de loja brasileira isto nao
  e defeito; e a razao pela qual a casa nunca prometeu multi-idioma.
- O rotulo do eixo x do grafico nao vem do catalogo: `ionic/src/services/chartView.ts:162-164` recorta o que
  o aparelho manda, e o formato nasce no Java (`dd/MM HH:mm`). Sai certo em pt-BR hoje,
  mas a mudanca de formato e uma decisao de Java, nao de texto.
- A data curta do cartao e montada a mao (`App.tsx:133-137`), com zero a esquerda, sem
  `Intl`. Coerente com o resto; nao reusa o helper do eixo.
- A etiqueta **"em desenvolvimento"** que a loja ve nao esta neste repositorio: o unico
  registro dela no Eco e o comentario `android/src/main/java/br/com/caracore/eco/comum/ConviteDaCasa.java:214`,
  que diz que a pagina publicada escreve "em desenvolvimento" com alvo. A ficha do Eco
  na vitrine e superficie do Site Builder - **observacao registrada, nada alterado aqui**.

## 4. Eixo 2 - o que o roteiro de hardware cobre e o que ainda nao existe

Medido em arquivos rastreados (`git grep -il`, case-insensitive): **zero ocorrencias**
de `esp32`, `esp-32`, `433 mhz`, `rf433` ou `rf 433` no repositorio inteiro. Nao ha
documento, plano, codigo, teste ou checklist que mencione o prototipo ESP32 / RF 433 MHz.
Afirmar que a integracao "esta pendente de bancada" seria inventar uma frente que aqui
nunca foi aberta. O que existe no lugar do cano serial:

- codec de quadro e maquina de estados prontos e testados: `dominio/PacoteSerialUsb.java`,
  `dominio/PonteDeSinalUsb.java` (20 casos), com transporte injetado;
- o transporte que roda hoje e o `TransporteSerialUsb.NENHUM` (`dominio/TransporteSerialUsb.java:71`);
- **nenhum adaptador**: `UsbManager` aparece em 3 linhas, todas de comentario de javadoc,
  e o manifesto `ionic/android/app/src/main/AndroidManifest.xml` declara as duas
  `uses-feature` de Bluetooth (`:4-5`) e **nenhuma** `android.hardware.usb.host` nem
  `intent-filter` de dispositivo serial conectado. Sem esses dois itens, cabo OTG nenhum
  abre a ponte.

Roteiros humanos que ja existem e podem ser executados na sessao (os numeros de
linha sao do `ionic/README.md` ja com o ponteiro deste lote, gravado em 10/12/2026):

| Onde | O que e | Estado declarado |
| --- | --- | --- |
| `ionic/README.md:298-342` | **D3**, 12 casos D3-01..D3-12 de ciclo de vida do processo com PASS/FALHA/NAO EXECUTADO | D3-07 continua `NAO EXECUTADO`: falta forma autorizada de provocar morte real (`:336-342`) |
| `ionic/README.md:605-645` | **D5**, 7 passos de abertura a frio/quente com `meminfo` | roteiro, sem resultado de aparelho |
| `BUILD.md:1205` (secao 10.9) | roteiro de 10 passos em aparelho, PowerShell | `:1213` registra `adb devices -l` vazio: **nenhum passo [3] em diante foi executado** |
| `docs/05-avaliacao-cenarios-usabilidade.md:38-45` | UX-01..UX-06 | escopo marcado como historico (`:3-7`) |

Limites ainda abertos para homologacao, na propria superficie do app
(`ionic/README.md:202-203`): radio BLE real, retomada apos morte do processo com radio
funcional, bateria/segundo plano, matriz de WebView/telas e upgrade com assinatura
oficial. O adendo do laudo (`docs/08-adendo-conferencia-h1-h3-2026-12-05.md:112`) fecha
H1 e H3 e deixa **H2 e H4 abertos** (`:124-126`). Em `BUILD.md:967-970` o checklist de
release vai de P-1 a P-9: P-1 a P-3 nao
foram fechados, P-4 a P-6 aguardam aparelho, **P-7 aguarda um SHA de pacote e os
portoes dele**, P-8 aguarda chave e canal reais, e P-9 pede o que continuar sem medicao.

Uma ressalva que muda a forma de conduzir a sessao: `BUILD.md:1217` mede **0** chamadas
de `android.util.Log` ou `System.out` em `android/src/main/java` -- o `logcat` nao traz
linha nenhuma escrita pelo Eco. Em aparelho, a prova visivel e o painel da tela e o que
se coleta do lado de fora e o que o proprio Android fala do app (inicio, queda, SQLite).

## 5. Checklist final da sessao em aparelho fisico

Cada linha e um caso com resultado escrito a mao na sessao. Nenhuma delas esta
executada hoje: onde nao ha aparelho, o veredito e `NAO EXECUTADO`, nunca aprovado.
Copiar esta tabela para a lauda da bancada; o resultado se registra depois em
`docs/04` com data e SHA do pacote ensaiado.

| ID | O que fazer no aparelho | O que tem de aparecer | Onde anotar |
| --- | --- | --- | --- |
| HF-01 | Ligar o radio BLE e aproximar um emissor conhecido | visita entra na janela de residencia e sai depois da janela de perda | `ionic/README.md` D3-01..D3-06 |
| HF-02 | Marcar os 3 pontos da loja (balcao, meio, porta) com o mesmo emissor | entrada/saida batem com a zona escolhida, sem visita fantasma | docs/07 (precisao de campo) |
| HF-03 | Matar o processo de verdade (`am force-stop`) com radio ligado | o app reabre, o radio retoma e o historico nao duplica nem perde | `ionic/README.md` D3-07 |
| HF-04 | Deixar o app 30 min em segundo plano com tela apagada | contagem continua coerente; sem zerao silencioso | `ionic/README.md` D5 |
| HF-05 | Abrir em 3 larguras de tela e com fonte grande | nada corta, nada some do toque de 44 dp | docs/04 item 6 |
| HF-06 | Instalar por cima do 1.0.6 publicado o pacote do SHA medido | `Success`, mesmo certificado, linhas da jornada preservadas | `dist/CERT-FINGERPRINT-1.0.6.txt` |
| HF-07 | Apos o dono assinar e anexar o `latest.json`, abrir o app sem rede e depois com rede | cartao de novidade legitima; recusa com campo nomeado se o manifesto for adulterado | BUILD.md P-8 |
| HF-08 | Modo aviao: 2 turnos inteiros de leitura | contagem e relatorio seguem funcionando; nada espera nuvem | docs/04 item 4 (RN-007) |
| HF-09 | Ligar a fonte Wi-Fi num roteador autorizado da casa | clientes do segmento aparecem com a escuta mDNS, sem pedir nada a internet | docs/04 item 7 |
| HF-10 | Uma pessoa leiga faz o caminho feliz sem ajuda | ela chega ao relatorio sem ler manual; registrar as palavras dela | `docs/05` UX-01..UX-06 |
| HF-11 | Ligar e desligar os dois radios durante um turno | as janelas aparecem marcadas no grafico e no historico (tabela nova `janela_radio`) | onda `c50e921` |
| HF-12 | Abrir a tela de calibragem pelos controles: gravar um perfil, desfazer, restaurar padrao por fonte | escrita recusa numero fora da faixa com frase de balcao; o reset apaga so a fonte escolhida | onda `24d48bd` |
| HF-13 | Testar a ponte USB-C **sem cabo** | estado `sem porta serial neste aparelho` (`dominio/PonteDeSinalUsb.java:598`), sem travar a interface nem abrir `UsbManager` | onda `24d48bd` |
| HF-14 | Fechar H2 e H4 do adendo com o aparelho na mao | os dois viram medidos ou ganham limitacao declarada | `docs/08-adendo-conferencia-h1-h3-2026-12-05.md:112` e `:124-126` |

Nenhuma linha desta tabela depende de nuvem. As que dependem de chave (HF-07) dependem
do dono, nao de servidor.

## 6. Eixo 3 - assinatura oficial e manifesto

### 6.1 O que foi conferido hoje, sem tocar em chave privada

- O payload assinado em 09/12 (`out/canal-assinatura/payload.bin`, **531 B**) declara
  `sha256 57a04d27...992c6b03` e `sizeBytes 3417188`. O `dist/caracore-eco-1.0.6.apk`
  medido hoje da **exatamente** os mesmos `3417188 B` e a mesma soma, e a linha de
  `dist/SHA256SUMS.txt` bate com as duas.
- Rodar o assinador hoje contra a referencia de 09/12 reproduz o payload **identico byte
  a byte** (`[ok] identico byte a byte a payload.bin (531 B)`), o que prova que o
  contrato nao deriva: sai o mesmo JSON do mesmo pacote.
- A publica embutida no app (`ChaveDoCanal.java:50`, 60 caracteres base64) e a publica
  gravada na regua (`ferramentas/out/regua-106/pub-canal.der`) dao o **mesmo DER de 44
  bytes** (`cmp` = 0).
- O pacote publicado confere com a certidao: `apksigner verify --print-certs` em
  `dist/caracore-eco-1.0.6.apk` devolve hoje a impressao `5d9d9d24...f411f51c`, a mesma
  registrada em `dist/CERT-FINGERPRINT-1.0.6.txt`, `versionCode 7` / `1.0.6`.

### 6.2 A falha segura: cinco sondas de recusa mais a ordem de resolucao

Nenhuma sonda leu `E:` nem `E:\CC_KEYS`: as chaves usadas foram um caminho inexistente
e um par descartavel gerado dentro de `ferramentas/out/`. Log em
`ferramentas/out/homolog-10-12/assinador.log`.

| Sonda | Situacao simulada | Resultado |
| --- | --- | --- |
| P1 | `--chave` apontando para arquivo que nao existe | **codigo 2**, `[FALHA] chave do canal nao esta disponivel (flag --chave)`, nada gravado |
| P2 | `ECO_CHANNEL_KEY_PATH` apontando para arquivo que nao existe | **codigo 2**, nada gravado |
| P3 | payload conferido contra a referencia de 09/12 e depois chave ausente | **codigo 2** depois do `[ok] identico byte a byte` |
| P4 | par Ed25519 descartavel gerado agora | **codigo 2**, `[FALHA] a chave informada nao e a chave da casa` |
| P5 | payload divergente da referencia | **codigo 1** (contrato), nao se confunde com falta de chave |
| P6 | ordem de resolucao da chave | `--chave` > `ECO_CHANNEL_KEY_PATH` > `E:\CC_KEYS\eco\eco-channel.pem` |

P6 importa o modulo e chama `resolver_chave` direto, sem ler disco nenhum; a mesma
sonda imprime os codigos declarados no modulo -- `SAIDA_CONTRATO=1`, `SAIDA_USO=2`,
`SAIDA_GRAVOU=0` -- que sao exatamente os que as recusas P1..P5 devolvem na pratica.
Depois das cinco recusas, os **21 arquivos** de `out/canal-assinatura/` continuam com o
mesmo tamanho e o mesmo `mtime` de antes: o assinador para antes de gravar. A
conferencia de que nada foi escrito esta no proprio log (blocos `--- antes` e
`--- depois`).

E o outro lado da cerca, medido com o verificador do **app de verdade**
(`VerificadorDeCanal.doApp()`, classes compiladas da arvore de hoje):

- o envelope assinado pela variante de 09/12 (`ferramentas/out/portoes-108/latest-variante.json`,
  825 B) e **recusado**: `[RECUSADO] motivo = a assinatura do manifesto nao confere com a
  chave da casa | campo = signature`, exit code **1**;
- virar 1 bit da assinatura da mesma forma devolve a mesma recusa, exit **1**.

Ou seja: um manifesto assinado por chave que nao e a da casa nunca abre o canal, e a
ausencia da chave nunca produce um arquivo pela metade. As duas promessas estao provadas.

### 6.3 O que falta - e e do dono

A 1.0.6 esta publicada **sem anuncio no canal**: o caminho que o app le
(`PlanejadorDeCanal.enderecoDoManifesto`, registrado em `ferramentas/out/regua-106/LEIA-ME-canal-1.0.6.txt:31-33`)
da 302 para `.../v1.0.6/latest.json` e hoje e 404. O que falta sao os quatro passos do
dono, todos nomeados naquele arquivo de registro (secao 3 dele): assinar `payload.bin`
com a privada do canal, conferir contra a publica, montar o envelope e anexar o
`latest.json` na release `v1.0.6`. O payload pronto ja existe; so a assinatura falta. O
gateway plano (`api.caracore.com.br/releases/eco/latest.json`) responde 200 desde
09/12/2026 (`LEIA-ME-canal-1.0.6.txt:27`), mas com outro formato e sem envelope -- nao e
o que o app aceita. Nada nesta rodada assinou, anexou ou publicou, porque a ordem vedou
`E:` e publicar e pedido a parte.

## 7. Dividas e divergencias achadas nesta auditoria

| # | Onde | O que venceu | O que fazer | Custo |
| --- | --- | --- | --- | --- |
| 1 | `ferramentas/ProvaCamadaDados.java:206-207` | o pino `== 11L` vale para a 1.0.6 publicada e para `origin/master`; a arvore local tem 12 tabelas desde `c50e921` | subir o pino para 12 e acrescentar a assercao de que `janela_radio` fecha na mesma linha -- **FEITO em 11/12/2026**: pino em 12, assercoes de `janela_radio` e da amostra sem medida no lugar, e o portao da camada reexecutado fechado em `verificacoes: 108`, `falhas: 0` | re-gelar o lote e reexecutar a suite inteira (codigo de prova muda bytes) |
| 2 | `ionic/android/app/build/outputs/apk/release/app-release.apk` (3.426.608 B, 10/12 17:50) | e o unico 1.0.7/codigo 8 assinado em disco e foi built logo depois de `068ef8c` (17:49:45): **3 commits a menos** que a ponta (`1dc16e3`, `395c350`, `24d48bd`); 0 ocorrencias de `PROFILE_WRITE_FAILED`/`USB_BRIDGE_FAILED` no `classes.dex` | reempacotar do SHA que sera homologado antes da sessao | build + `apksigner verify` + certidao nova |
| 3 | `dist/README.md:214-216` | diz que o canal "nao esta no ar" medindo 404 em **30/11/2026**, mas o gateway foi medido **200** em 09/12/2026 (`LEIA-ME-canal-1.0.6.txt:27`) | regravar a linha com a medicao de 09/12 e separar gateway (200, sem assinatura) do caminho que o app le (404) | so texto |
| 4 | `docs/04-status-e-continuidade.md:1156-1185` | as 7 pendencias listadas seguem abertas; nenhuma delas e de codigo desta rodada (a 8a, gravada agora, e o ponteiro para este documento) | cada uma tem dono e prova propria | onda a onda |
| 5 | meta de cobertura | `docs/04:1168` registra 80,47% de linhas: **0,47 ponto** acima do piso de 80% | nao tratar como folga; qualquer onda mal coberta derruba o portao | medir a margem a cada lote |

## 8. Ordem de execucao ate a homologacao

1. **(dono)** decidir o item 1 da secao 7 - corrigir o pino das tabelas ou homologar a
   1.0.6 publicada e tratar a 1.0.7 depois. Com o portao vermelho, a casa nao abre
   etiqueta, release nem canal.
2. **(frente de codigo)** reempacotar o 1.0.7 do SHA escolhido, com `apksigner verify` e
   certidao nova - o pacote de 17:50 de hoje nao serve para ensaiar a tela de calibragem.
3. **(dono)** assinar e anexar o `latest.json` da 1.0.6 (secao 6.3), se a intencao for
   homologar tambem o anuncio.
4. **(bancada)** executar HF-01 a HF-14 com aparelho fisico, anotando resultado por caso.
5. **(frente de documento)** fechar o veredito em `docs/04` com data, SHA do pacote e
   contagem de casos executados; o que nao rodou fica `NAO EXECUTADO`.

## 9. O que esta ordem nao tocou

- **Vitrines**: `docs/index.html`, `docs/tecnico.html`, `docs/CNAME`, `docs/assets/` e o
  `caracore-site` seguem intocados. `git status --porcelain -- '*.html' '*.css'` = vazio.
- **`latest.json`**: nada assinado, nada anexado, nenhuma release alterada. A `v1.0.6`
  continua `Latest` com os mesmos ativos.
- **Remoto**: nenhum `git push` ate o momento deste commit. `origin/master` estava em
  `41da1aa` e a ponta local versionada era `24d48bd` (0 atras / 15 a frente, medido em
  10/12/2026 antes de registrar este documento).
- **Etiquetas**: nenhuma criada ou movida; `git tag --points-at HEAD` = vazio. As seis
  etiquetas publicadas (`v1.0.0`, `v1.0.1`, `v1.0.3`, `v1.0.4`, `v1.0.5`, `v1.0.6`) seguem
  onde estavam.
- **`E:\CC_KEYS`**: nao acessado, nem listado, nem estatisticado. As sondas usaram
  caminho inexistente e par descartavel dentro de `ferramentas/out/`.
- **`BUILD.md`**: continua modificado e **nao commitado de proposito** - a diferenca dele
  carrega o hunk `regua-p7b` de outra frente, e levar esse trabalho dentro deste commit nao
  e desta ordem.
- **Repositorios vizinhos**: censo refeito na entrega -- `git status --porcelain` nos
  **38** repositorios com `.git` em `D:\onedrive\dev`. Todos dao **0**, menos tres:
  o proprio Eco (`1` depois deste commit, so o `BUILD.md` retido; eram 4 antes dele),
  `caracore-ru` (4 arquivos nao rastreados: `BUILD.md`, `GUARDRAILS.md`,
  `scripts/verify_v2_gates.bat`,
  `src/test/java/br/ufpr/caracore/bunker/BunkerLocalFirstTest.java`) e `caracore-site`
  (4 arquivos de vitrine modificados: `assets/js/catalog-data.js`,
  `assets/js/planning-data.js`, `portfolio.html`, `sitemap.xml` -- e `1` commit local
  ainda nao enviado sobre `origin/master`). Nada disso foi escrito, revertido ou limpo
  por esta rodada: sao frentes de outras sessoes, declarados como alheios.
