# CaraCore Eco — documento tecnico do repositorio

Documento aberto, para desenvolvedor, auditor e usuario tecnico. Atualizado em
**28/11/2026**, medido na arvore desta data (codigo local sobre `898546d`, lote
da distribuicao direta ainda nao versionado).

Este documento **nao inventa fato novo**: ele organiza o que ja esta na arvore,
diz onde cada coisa mora em `arquivo:linha`, e marca o que ainda e plano. O que
faz um repositorio aberto ser auditavel nao e a promessa de que o codigo e limpo,
e a possibilidade de qualquer pessoa conferir com o proprio comando. A secao 8 da
os comandos, e a secao 9 lista nominalmente o que nao existe.

## 0. Como ler as tres etiquetas

Cada afirmacao tecnica deste arquivo carrega uma delas. Sem etiqueta, a frase nao
aparece.

| Etiqueta | O que significa | Como se confere |
|---|---|---|
| **[codigo]** | existe um arquivo nesta arvore que faz isso hoje | `arquivo:linha` citado na frase |
| **[especificacao]** | decidido e escrito em `docs/00`/`docs/01`, mas **nenhum codigo executa ainda** | ler a secao citada e procurar o arquivo da secao 9 |
| **[nao existe]** | nao ha arquivo, campo, endpoint, permissao nem comando para isso | secao 9, lista fechada |

Um fato **[especificacao]** nunca e escrito aqui no tom de fato feito. Essa e a
regra que separa documentacao tecnica de material de venda.

## 1. Publicos: quem le o que

| Leitor | Arquivo | O que encontra |
|---|---|---|
| Dono de casa, produtor, coordenador | [`README.md`](../README.md) | linguagem de loja, sem ruido tecnico |
| Quem compila e testa | [`BUILD.md`](../BUILD.md) | pre-requisitos, os seis instrumentos, o que fazer quando um fica vermelho |
| Quem mexe no produto | [`docs/00-alinhamento-produto-e-arquitetura.md`](00-alinhamento-produto-e-arquitetura.md) | decisoes de arquitetura, histerese, cores, telas, validacao |
| Quem opera o canal | [`docs/01-canal-de-atualizacao-gateway.md`](01-canal-de-atualizacao-gateway.md) | manifesto, envelope, assinatura, instalacao, decisoes abertas |
| Quem baixa o pacote | [`dist/README.md`](../dist/README.md) | contrato do artefato e como conferir soma e certificado |
| Visitante da vitrine | [`index.html`](index.html) | `eco.caracore.com.br`, prosa de loja, sem terceiros |
| **Auditor e tecnico** | **este arquivo** | mapa do que existe, limites reais e como reproduzir cada prova |

Nenhuma dessas paginas repete numero de outra por memoria: onde este arquivo cita
um resultado, ele aponta o instrumento que o produziu.

## 2. O que existe de fato na arvore

Contagem medida em 28/11/2026, por pasta, com o comando abaixo (ele soma o que esta
rastreado com o que esta no disco e ainda nao foi enviado, e descarta o lixo de
bancada que o `.gitignore` cobre):

```bash
git ls-files --cached --others --exclude-standard android/src/main/java/br/com/caracore/eco/dominio | wc -l
```

Nota que importa ao auditor: `find ferramentas -type f` devolve **129** nesta maquina
em 28/11/2026, e o numero **cresce a cada execucao** porque a pasta guarda o lixo
descartavel de `ferramentas/out/` (barrado pelo `.gitignore`). O numero da tabela e o
que o repositorio carrega, nao o que a bancada deixa no disco.

| Caminho | Arquivos | Papel |
|---|---|---|
| `android/src/main/java/br/com/caracore/eco/dominio/` | 33 | a conta: histerese, residencia, alertas, estatistica, e as duas guardas de campo (`ScanThrottleGuard`, `FiltroDeVarredura`). **Sem Android, sem thread, sem tela** |
| `.../eco/dados/` | 4 | `EsquemaBanco` (DDL como texto), `Executor` (interface), `ProjetorBanco`, `RecomposerBanco` |
| `.../eco/atualizacao/` | 10 | manifesto, Ed25519, SHA-256, cadencia, ordem de instalacao, ficha da loja |
| `.../eco/aparelho/` | 2 | `EcoBanco`, `IntentDeInstalacao` — os unicos que importam `android.*` |
| `.../eco/sensor/` | **0** | esqueleto vazio: onda 4 ([nao existe] leitor BLE/Wi-Fi) |
| `.../eco/ui/`, `.../eco/comum/` | **0** | esqueletos vazios, mesma situacao |
| `android/src/main/res/{values,layout,xml,mipmap-anydpi-v26}/` | **0** | esqueletos vazios |
| `android/src/test/java/.../dominio/` | 3 | cartilha JUnit 4 (41 testes) |
| `ferramentas/` | 12 | os seis instrumentos e as provas de bancada |
| `docs/` | 6 | os dois documentos de projeto, este arquivo, a vitrine, `CNAME`, `.nojekyll` |
| `dist/` | 1 | o contrato do pacote (nenhum `.apk`) |

**Detalhe que so aparece ao clonar**: os diretorios de esqueleto acima existem no
disco de quem escreve, mas Git nao rastreia diretorio vazio. Uma clonagem limpa
recebe os `.java` e **nao** recebe `sensor/`, `ui/`, `comum/` nem `res/`. Quem for
avaliar o projeto pelo que chega no clone deve esperar isso, e a secao 9 confirma
que nao ha codigo perdido ali.

Tambem [nao existe]: `AndroidManifest.xml`, `build.gradle`, `settings.gradle`,
wrapper do Gradle, qualquer `.kt`. E por isso que os instrumentos chamam `javac`
direto com `--release 8` em vez de `gradlew` ([`BUILD.md`](../BUILD.md), secoes 2 e 4).

## 3. Arquitetura local-first / offline-first

### 3.1 O principio, em uma frase

Nenhuma decisao de uso do produto depende da rede. **[codigo]**
[`PlanejadorDeCanal.java:7-12`](../android/src/main/java/br/com/caracore/eco/atualizacao/PlanejadorDeCanal.java)
documenta essa intencao, e a secao 8 prova que ela e verificavel: o codigo do app
nao tem cliente HTTP nenhum.

A divisao de trabalho e rigida:

- `dominio/` — so aritmetica de tempo e de sinal. Nao conhece SQLite, nao conhece
  Android, nao conhece rede. Java 8 puro (`--release 8` nos scripts), sem
  `java.time`, sem `var`, sem record.
- `dados/` — escreve e recompoem no banco, por uma interface `Executor`
  ([`dados/Executor.java`](../android/src/main/java/br/com/caracore/eco/dados/Executor.java))
  implementada duas vezes: `ExecutorSqlite3` na bancada de mesa e `EcoBanco` no
  celular. Mesmo byte-code dos projetores nos dois lados.
- `atualizacao/` — o canal. Decide, assina, confere; **abre zero soquetes**.
- `aparelho/` — a tradugao mecanica para a plataforma. Os dois arquivos importam
  `android.*` e por isso so compilam contra `android.jar`; o comportamento deles
  so e conferido de verdade no aparelho ([`EcoBanco.java:36-41`](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java)).

### 3.2 Persistencia local em SQLite

| Fato | Onde | Etiqueta |
|---|---|---|
| Nome do arquivo de banco: `caracore_eco.db`, na pasta privada do app | [`EcoBanco.java:46`](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java) | [codigo] |
| Esquema v1: 11 tabelas, 5 visoes, 14 indices (contados com `grep -c` hoje) | [`EsquemaBanco.java`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java) | [codigo] |
| `PRAGMA foreign_keys` ligado **por conexao**, em `onConfigure` (nao no meio do `onCreate`, onde seria no-op dentro de transacao) | [`EcoBanco.java:64-68`](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java) | [codigo] |
| **WAL** ligado (`enableWriteAheadLogging()`) | [`EcoBanco.java:66`](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java) | [codigo] |
| `PRAGMA busy_timeout = 5000` — radio e operador escrevem juntos; 5 s esperando o lock em vez de estourar | [`EcoBanco.java:52`](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java) | [codigo] |
| Transacao real no aparelho (ou tudo, ou nada) | [`EcoBanco.java:134-143`](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java) | [codigo] |
| Retencao: leituras cruas 30 dias, amostras 180 dias — parametro editavel, nunca `DELETE` escondido | [`EsquemaBanco.java:352-353`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java) | [codigo] |
| `onUpgrade` **recusa** em voz alta: ainda nao ha versao publicada, entao nao ha de onde migrar | [`EcoBanco.java:83-86`](../android/src/main/java/br/com/caracore/eco/aparelho/EcoBanco.java) | [codigo] |
| A guarda do banco espelha a guarda do codigo: `CHECK (rssi_saida < rssi_entrada)`, `CHECK (rssi_piso <= rssi_saida)`, `CHECK (rssi_entrada - rssi_saida >= 6)` | [`EsquemaBanco.java:65-67`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java) | [codigo] |

Sobre a linha do WAL, uma honestidade obrigatoria: a bancada usa outro executor, e
ele diz no proprio cabecalho que **nao cobre WAL nem ocupacao de disco do celular**
([`ferramentas/ExecutorSqlite3.java:31`](../ferramentas/ExecutorSqlite3.java)).
Ou seja: o WAL esta escrito no codigo, mas o comportamento dele so sera
**[codigo]** provado depois da validacao em aparelho fisico; ate aqui e plano. Um auditor nao deve aceitar o numero verde da
camada de dados como prova de WAL.

Preservacao de dados entre versoes: a casa nao depende de boa vontade aqui. O que
garante o banco sobreviver a uma atualizacao e **a mesma chave de assinatura de
release** — se o pacote novo for assinado por outra chave, o proprio Android recusa
instalar por cima, e o upgrade vira instalacao nova com perda de dados. Essa e a
racao de existir de uma linha unica de chave por produto
([`dist/README.md`](../dist/README.md), "Duas portas, um arquivo";
[`ConferenciaDePacote.java:34-38`](../android/src/main/java/br/com/caracore/eco/atualizacao/ConferenciaDePacote.java)).

### 3.3 O que acontece sem internet

O canal e governado por relogio, nunca por bloqueio **[codigo]**:

| Constante | Valor | Onde |
|---|---|---|
| `PISO_ENTRE_CHAMADAS_MS` | 60 s | [`PlanejadorDeCanal.java:37`](../android/src/main/java/br/com/caracore/eco/atualizacao/PlanejadorDeCanal.java) |
| `ATRASO_INICIAL_MS` (sem novidade) | 15 min | `:40` |
| `ATRASO_MAXIMO_MS` | 24 h | `:43` |
| `ATRASO_MAXIMO_FALHA_MS` (sem resposta) | 1 h | `:54` |

O teto curto da falha tem motivo escrito no codigo: conferencia sem novidade nao
tem nada a fazer; tentativa sem resposta deixa o aparelho sem saber se ha versao
nova, e o custo de perguntar de novo sao algumas centenas de bytes. Sem esse teto,
uma loja que ficou offline uma semana descobriria a atualizacao um dia depois de a
rede voltar.

E o que o produto faz sem rede: tudo. A conta de presidencia, os alertas, o resumo
do turno e o arquivo de sessoes sao locais. O canal serve para **avisar que existe
um pacote novo** — e, sem ele, o aplicativo continua funcionando e a loja
continua com os numeros dela no disco.

### 3.4 Ausencia de telemetria oculta

| Afirmacao | Medicao de 28/11/2026 |
|---|---|
| Nenhum cliente de rede no codigo do app | `grep -rn "java.net\|HttpURL\|Socket" android/src/main/java` → **2 linhas**, e as duas sao `java.net.URI` / `URISyntaxException` em [`ManifestoEco.java:3-4`](../android/src/main/java/br/com/caracore/eco/atualizacao/ManifestoEco.java), usadas para **parsear** endereco, nao para abrir conexao |
| Nenhum analytics, Firebase ou servico de metrica | `grep -rin "firebase\|analytics\|telemetria" android/src/main/java` → **0 linhas** |
| Nenhum identificador de aparelho na URL do canal | a endereco e fixa, sem `?`, sem `#`, sem `imei`, sem `token` — [`ProvaCanalAtualizacao.java:527-533`](../ferramentas/ProvaCanalAtualizacao.java); a assercao esta no instrumento, nao na boa vontade |
| Nenhuma leitura de IMEI, numero de serie ou endereco de pessoa | nao ha chamadas a `TelephonyManager`, `Settings.Secure` nem `AdvertisingId` na arvore (`grep` na secao 8) |
| Vizinhos Wi-Fi desligados por padrao, guardado como dado do usuario | [`EsquemaBanco.java:341`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java) (`wifi_vizinhos_ligado`) e `:394` com valor `"0"` na primeira abertura |

## 4. Camada de radio e fisica de proximidade

### 4.1 Onde a decisao mora

[`dominio/RastreadorPresenca.java`](../android/src/main/java/br/com/caracore/eco/dominio/RastreadorPresenca.java)
(495 linhas) e o unico lugar do projeto que decide "chegou" e "saiu" **[codigo]**.
Maquina de histerese por serie `(tag, zona)`, com quatro relogios descritos no
cabecalho (`:13-25`):

1. **janela de voto** — so amostras dos ultimos `janelaVotoMs` contam (20 s no
   padrao); amostra velha nao vota;
2. **confirmacao de entrada** — exige N amostras `DENTRO` **e** corrida com tempo
   minimo, para quem so atravessa o salao nao abrir sessao;
3. **confirmacao de saida** — exige M amostras `FORA` **e** ausencia de sinal
   forte por um tempo; e o degrau que impede a saida falsa por oscilacao;
4. **deriva e perda** — a deriva fecha uma sessao que so mostra sinal fraco ha
   muito tempo; a perda registra "paramos de ver" **sem afirmar saida**.

Dois relogios fisicos diferentes, separados de proposito **[codigo]**
[`Leitura.java:8-11`](../android/src/main/java/br/com/caracore/eco/dominio/Leitura.java):
`instanteCaptura` (o que aconteceu no salao) governa as janelas de voto, e
`instanteRecebimento` (ate quando estivemos cegos) governa a perda. A varredura em
lote do Android entrega amostras com atraso, e medir silencio pelo relogio errado
fabricaria perdas que nao existiram.

### 4.2 RSSI em dBm e a banda de histerese

[`ClasseSinal`](../android/src/main/java/br/com/caracore/eco/dominio/ClasseSinal.java)
classifica cada amostra contra os dois limiares **[codigo]**:

| Classe | Condicao | Efeito |
|---|---|---|
| `DENTRO` | `rssi >= rssiEntrada` | evidencia de presenca |
| `FAIXA` | `rssiSaida <= rssi < rssiEntrada` | **nao decide nada** — e a banda que absorve a oscilacao |
| `FORA` | `rssi < rssiSaida` | evidencia de ausencia |
| `RUIDO` | `rssi < rssiPiso` | nao vota, nao sustenta deriva: a pilha de radio devolve `-120` quando nao mediu nada |

Os limites fisicos tambem estao no codigo: `Leitura` recusa RSSI fora de
`[-120, 0]` ([`Leitura.java:28-30`](../android/src/main/java/br/com/caracore/eco/dominio/Leitura.java)),
`ZonaConfig` recusa banda invertida e banda menor que 6 dB
([`ZonaConfig.java:43-50`](../android/src/main/java/br/com/caracore/eco/dominio/ZonaConfig.java)),
e o mesmo trio virou `CHECK` no DDL (secao 3.2). Regra repetida nos dois lados de
proposito: a tela de cadastro nao pode salvar o que o motor recusaria.

Padrao de salao medido e gravado **[codigo]**
[`ZonaConfig.java:92-95`](../android/src/main/java/br/com/caracore/eco/dominio/ZonaConfig.java):

| Parametro | `SALAO` (AREA) | `BUFFET`/`CAIXA` (PONTO) |
|---|---|---|
| `rssiEntrada` / `rssiSaida` / `rssiPiso` | -68 / -84 / -95 dBm | -70 / -86 / -95 dBm |
| banda | 16 dB | 16 dB |
| entrada | 3 amostras em 6 s | 2 amostras em 4 s |
| saida | 2 amostras em 16 s | 1 amostra em 12 s |
| perda (silencio vira observacao, nunca saida) | 45 s | 45 s |
| fechamento inferido | **desligado** (janela de 600 s se ligado) | desligado |
| teto de sessao | 3 h | 30 min |

Politica de sessao **[codigo]** [`PoliticaSessao.java:40-42`](../android/src/main/java/br/com/caracore/eco/dominio/PoliticaSessao.java):
emenda ate 45 s (reaparecimento rapido e a mesma visita, nao uma nova),
`abrirSomenteComCatalogo = true`, sobreposicao desligada, amostragem de inventario
a cada 30 s e amostra com atraso acima de 120 s rejeitada — Doze profundo nao pode
reescrever o passado.

### 4.3 Por que a fisica obriga isso

**[especificacao]** -- o motivo esta na fisica, nao na implementacao.
Parede, corpo de gente e interferencia de 2,4 GHz nao sao problema de
implementacao: sao o motivo pelo qual o projeto **recusa** o limiar unico. Uma
decisao de "saiu" tirada de uma amostra unica faria o sinal respirar e o numero
mentir. O codigo responde a isso de tres formas, todas **[codigo]**: a banda morta
(`FAIXA`), o piso que transforma `-120` em ruido em vez de ausencia, e a janela de
tempo que exige varias amostras concordes.

A sintonia no local existe para nao deixar ninguem salvar uma instalacao ruim com
numero bonito **[codigo]** [`SintoniaRssi.java`](../android/src/main/java/br/com/caracore/eco/dominio/SintoniaRssi.java):
o operador mede o ponto de dentro e o ponto de saida, e a casa propoe limiar de
entrada no percentil 10 de dentro (nunca acima do pior sample de dentro +1 dB) e
limiar de saida no percentil 90 de saida, **exatamente como medido**. Menos de 5
amostras em qualquer marcador recusa. Margem minima 6 dB, confortavel 12 dB
(`:22-23`), e a saida nao e rebaixada para fabricar margem (`:71-75`, comentario
no codigo). `relatorioDeTrilha` (`:112`) simula uma trilha real de RSSI antes de
montar a mesa no salao.

### 4.4 BLE: o que existe e o que e plano

| Item | Etiqueta |
|---|---|
| `Tecnologia.BLE` como origem primaria de leitura | [codigo] [`Tecnologia.java:10`](../android/src/main/java/br/com/caracore/eco/dominio/Tecnologia.java) |
| `Leitura.ble(tag, zona, rssi, instante, leitor)` — fabrica normalizada | [codigo] [`Leitura.java:41-43`](../android/src/main/java/br/com/caracore/eco/dominio/Leitura.java) |
| Deduplicacao de eco por `(tag, zona, leitor)`, com leitores diferentes contando como prova independente | [codigo] [`DeduplicadorLeituras.java`](../android/src/main/java/br/com/caracore/eco/dominio/DeduplicadorLeituras.java); caso G no replay de bancada |
| Tag por **objeto** (mesa, comanda, pulseira credenciada, cartao), servico UUID proprio, sem MAC de pessoa no caminho | **especificacao** o scanner ([`docs/00` secao 6](00-alinhamento-produto-e-arquitetura.md) — nao ha `sensor/` na arvore); **o criterio ja e [codigo]**, duas linhas abaixo |
| `FiltroDeVarredura.porServicoProprio(uuid, catalogo)` — o unico criterio construivel e o servico proprio de 128 bits; endereco de aparelho, UUID nulo, numero curto de 16 bits e escuta sem catalogo sao recusados com motivo nomeado, e o tipo nao tem como representar filtro por endereco | [codigo] [`FiltroDeVarredura.java`](../android/src/main/java/br/com/caracore/eco/dominio/FiltroDeVarredura.java); quem chama hoje e a cartilha, e a cadencia efetiva de quem chama continua onda 4 |
| `ScanThrottleGuard.planejar(radio, api, atividade, intervalo)` e `conflitoDeJanela(zona, plano)` — o orcamento de varredura da plataforma contra a cadencia pedida, e a conta de quantos milissegundos de atraso ainda deixam a zona confirmar entrada | [codigo] [`ScanThrottleGuard.java`](../android/src/main/java/br/com/caracore/eco/dominio/ScanThrottleGuard.java); numeros e fontes na secao 4.7 |
| Varredura em `foreground service` com tipo de servico e permissoes por API | **especificacao** — nao ha `AndroidManifest.xml`; o que a plataforma exige esta escrito na secao 4.7 |
| Leitor BLE (`android/.../sensor/`) | **nao existe** — diretorio com zero arquivos |

O motor aceita a leitura por interface; quem enche a fila de leitura ainda nao foi
escrito. Isso e dito sem maquiagem porque e a lacuna mais provavel de ser lida como
"ja pronto".

### 4.5 Wi-Fi e rede local

**[codigo]** existe o rotulo e a regra de autoridade:
[`Tecnologia.java:5-12`](../android/src/main/java/br/com/caracore/eco/dominio/Tecnologia.java)
deja claro que leitura Wi-Fi **nunca abre sessao sozinha** — ela so corrobora
inventario. **[codigo]** tambem existe a chave de configuracao
`wifi_vizinhos_ligado` com `"0"` na primeira abertura
([`EsquemaBanco.java:341`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java),
`:394`).

**[nao existe]**: `Leitura.wifi()` (a fabrica tem `ble()` e `manual()`,
[`Leitura.java:41-48`](../android/src/main/java/br/com/caracore/eco/dominio/Leitura.java)),
nenhum contador de estacoes, nenhum cliente de rede local, nenhuma telemetria de
ponto de acesso. A divisao planejada esta em `docs/00` secao 6: modo `nosso`
(telemetria dos proprios pontos de acesso ou app de equipe) e vizinhos desligados
por padrao — e, se um dia forem ligados, **contagem agregada, nunca identidade**.

### 4.6 Traducao para os quatro sinais do Eco

Aqui mora o ponto mais facil de escrever uma mentira, entao vai em duas partes.

**[codigo]** — o insumo numerico. [`NivelAlerta.java:10-21`](../android/src/main/java/br/com/caracore/eco/dominio/NivelAlerta.java)
define cinco niveis como **fracao do limite do turno**, nao minuto absoluto, para o
mesmo conjunto de regras valar para almoco (45 min) e jantar (75 min):

| Nivel | Fracao | Rotulo | Pede som? |
|---|---|---|---|
| `OK` | 0,00 | `normal` | nao |
| `AVISO` | 0,80 | `aviso` | nao |
| `CRITICO` | 1,00 | `excedido` | sim |
| `EXTREMO` | 1,30 | `muito acima` | sim |
| `REVISAO` | — | `a confirmar` | sim |

As duas fracoes que alimentam o nivel saem do [`AvaliadorAlerta.java`](../android/src/main/java/br/com/caracore/eco/dominio/AvaliadorAlerta.java)
(255 linhas), no tique do motor e **nunca** na leitura de radio -- de proposito, para
o disparo depender do relogio de residencia e nao da cadencia do beacon:

- residencia: `fracao = duracaoMs / limite` → `NivelAlerta.de(fracao)` (`:103-104`);
- ocupacao: `NivelAlerta.de(inventario.ocupacaoFracao(capacidade))` (`:139`);
- observacao: `REVISAO` quando a sessao passa de `regra.limiteOverrideMs()` sem sinal
  (`:159-160`).

Duas regras de educacao tambem do codigo: cada alvo dispara **uma vez por nivel**, e
alerta resolvido morre na listagem mas fica no banco como prova (`:13-17`). A
conferencia de Little (inventario medio ≈ vazao × tempo de residencia, a equacao 4.5)
sai de [`EstatisticaResidencia.java:90`](../android/src/main/java/br/com/caracore/eco/dominio/EstatisticaResidencia.java),
com veredito em [`ResumoTurno.java:161-165`](../android/src/main/java/br/com/caracore/eco/dominio/ResumoTurno.java).
O estado honesto do detector tambem e codigo:
[`EstadoSessao.AGUARDANDO_CONFIRMACAO`](../android/src/main/java/br/com/caracore/eco/dominio/EstadoSessao.java)
— paramos de ver a tag e a sessao continua aberta; buraco de observacao nao e saida.

**[especificacao]** — a cor. O mapeamento para verde / amarelo / vermelho / cinza
esta em [`docs/00` secao 9.1](00-alinhamento-produto-e-arquitetura.md):

| Sinal | Formula documentada | Insumo em codigo hoje |
|---|---|---|
| Verde ● | `max(f_fluxo, f_ocup) < 0,80` | `NivelAlerta.OK` |
| Amarelo ▲ | `0,80 ≤ max(...) < 1,00` | `NivelAlerta.AVISO` |
| Vermelho ■ | `max(...) ≥ 1,00` (`EXTREMO ≥ 1,30` e o mesmo vermelho, com legenda "muito acima do limite") | `NivelAlerta.CRITICO`/`EXTREMO` |
| Cinza ◌ | `NivelAlerta.REVISAO` **ou** `radioConfiavel = false` | `REVISAO` existe; **`radioConfiavel` nao existe em codigo** (medido hoje: 0 ocorrencias) |

Duas lacunas que a tabela acima nao pode disfarcar. Os nomes `f_fluxo` e `f_ocup` da
formula **nao existem como identificadores em codigo** (medido hoje:
`grep -rEn "f_fluxo|f_ocup" android/src/main/java` devolve vazio): eles descrevem, em
`docs/00`, as duas fracoes que o `AvaliadorAlerta` calcula. E a diferenca exata entre a
conta estar pronta (esta) e a cor estar pronta (nao esta). A segunda lacuna e a propria
linha do cinza: `radioConfiavel` e insumo planejado, sem campo correspondente no dominio.

Medido hoje: **nenhum arquivo da arvore escolhe cor** — nao ha `res/values`, nao ha
`ui/`, nao ha `*.kt`. As cores aparecem em dois lugares e nenhum deles e o
aplicativo: a vitrine ([`index.html`](index.html)) e a tabela acima. O vermelho fica
reservado a risco fisico (lotacao/tempo) por decisao registrada em `docs/00` 9.2, e
o cinza **nunca** pode ser exibido como verde — faltar leitura nao e noticia boa.

### 4.7 Orcamento de varredura e ciclo de vida: o que a plataforma cobra

As secoes 4.2 e 4.6 fazem promessas sobre **chegada de amostra** ("3 amostras fortes em
6 s para entrar", "16 s sem sinal forte para sair"). Quem entrega amostra no celular nao
e a casa, e o Android: a plataforma limita quantas varreduras um app pode comecar por
janela de tempo, pode recusar o pedido, pode adiar a entrega, pode devolver resultado de
varredura anterior e pode matar o processo que escuta. Uma cadencia salva na loja que o
sistema nao cumpre nao aparece como "erro de configuracao": aparece como PERDA, como
RECUPERACAO ou como painel cinza, e a loja culpa o radio da pulseira. Esta secao existe
para essa troca de culpa morrer antes do salvar.

**[fato de plataforma]** — Wi-Fi, transcrito da pagina oficial
[`developer.android.com/develop/connectivity/wifi/wifi-scan`](https://developer.android.com/develop/connectivity/wifi/wifi-scan),
lida em 28/11/2026:

| Android | API | o que a pagina diz, literal |
|---|---|---|
| 8.0 / 8.1 | 26 / 27 | "Android 8.0 (API level 26) introduced restrictions regarding permissions and the allowed frequency of Wi-Fi scans." e "Each background app can scan one time in a 30-minute period." |
| 9 | 28 | "Android 9 (API level 28) tightened permission requirements and further limited the frequency of Wi-Fi scans." — "Each foreground app can scan four times in a 2-minute period." e "All background apps combined can scan one time in a 30-minute period." |
| 10 em diante | 29+ | "The same throttling limits from Android 9 apply. There is a new developer option to toggle the throttling off for local testing." |

Quatro consequencias que a mesma pagina deixa escritas e que viram conta, nao opiniao:

- o pedido de varredura **pode falhar por excesso de pedidos**: "Scan requests might be
  throttled because of too many scans in a short time", e "The device is idle and
  scanning is disabled";
- o resultado lido depois **pode ser velho**: "The returned scan results are the most
  recently updated results, which might be from a previous scan if your current scan
  hasn't completed or succeeded";
- do Android 10 em diante da para **nao gastar o proprio orcamento**: "Apps can passively
  listen to all scan completions on device by using the broadcast without issuing a scan
  of their own";
- em Android 9 (API 28) para frente, a varredura Wi-Fi **pede mais que permissao**:
  `ACCESS_FINE_LOCATION` **ou** `ACCESS_COARSE_LOCATION`, mais `CHANGE_WIFI_STATE`, mais
  "Location services are enabled on the device" — celular com localizacao desligada no
  balcao nao devolve vizinho nenhum, e isso e um motivo a mais para o contador de
  vizinhos continuar desligado por padrao (secao 4.5).

Contra o resultado velho, a arvore ja tem duas pecas que seguram o golpe: o cursor de
captura de [`RastreadorPresenca.java:91-95`](../android/src/main/java/br/com/caracore/eco/dominio/RastreadorPresenca.java)
devolve lista vazia para amostra mais antiga que a ultima ja vista (e conta isso em
`leiturasForaDeOrdem()`), e [`DeduplicadorLeituras.java:21-24`](../android/src/main/java/br/com/caracore/eco/dominio/DeduplicadorLeituras.java)
derruba duplicata da mesma `(tag, zona, leitor)` dentro de `janelaDuplicataMs` — 400 ms
no construtor sem argumento ([`:43-45`](../android/src/main/java/br/com/caracore/eco/dominio/DeduplicadorLeituras.java)).
O que nenhuma das duas faz, e nenhuma faria sem o carimbo de captura vindo certo, e
provar que o lote nao pertence a uma varredura anterior. Por isso o Wi-Fi continua sem
autoridade para abrir sessao sozinho.

**[fato de plataforma]** — BLE. A pagina
[`developer.android.com/develop/connectivity/bluetooth/ble/find-ble-devices`](https://developer.android.com/develop/connectivity/bluetooth/ble/find-ble-devices)
**nao publica numero de varreduras por janela**; ela da regras, textuais:

- "Because scanning is battery-intensive, you should observe the following guidelines:
  As soon as you find the device you want, stop scanning."
- "Never scan on a loop, and always set a time limit on your scan."

E a pagina
[`developer.android.com/develop/connectivity/bluetooth/ble/background`](https://developer.android.com/develop/connectivity/bluetooth/ble/background):

- "There is no limitation on using either of these APIs while the app is not visible, but
  they do both need your app process to be alive." — contorno publicado: chamar
  `startScan()` com `PendingIntent` em vez de `ScanCallback` quando o processo nao esta
  rodando;
- "Scheduling periodic scans to find devices is discouraged. That approach is less
  efficient because it starts the app process periodically regardless of whether a device
  is in range.";
- o aviso que trava a decisao de privacidade da casa, na mesma pagina: o
  `CompanionDeviceManager` tem "limited filtering and no support for non-bonded rotating
  MAC addresses", e "For BLE devices that use rotating Resolvable Private Addresses
  (RPAs), you must bond with the device using the `BluetoothDevice.createBond()` method".
  Pulseira de comanda descartavel nao se pareia, entao **o unico identificador que
  sobrevive a rotacao do endereco e o codigo que vai dentro do anuncio** — que e
  exatamente a ancora da tabela `tag` (secao 5.1). Filtrar por endereco nao identificar
  nada: so registraria que o fabricante mudou a estrategia de privacidade dele.

**[codigo]** — a conta dessas regras mora em duas guardas sem Android:

| Guarda | O que decide | Medido hoje |
|---|---|---|
| [`ScanThrottleGuard.planejar(radio, api, atividade, intervalo, escutaPassiva)`](../android/src/main/java/br/com/caracore/eco/dominio/ScanThrottleGuard.java) | devolve `Plano` com `intervaloEfetivoMs`, `varredurasPorJanela`, `janelaMs`, `gastaOrcamento`, `aprovado` e `motivo` nomeado. Sentinela `-1` (`SEM_LIMITE_PUBLICADO`) quando a pagina nao publicou numero: BLE sempre, Wi-Fi em primeiro plano nas API 26/27, e API abaixo de 26. A casa **nao inventa numero** onde a plataforma nao deu | 4/2 min em primeiro plano API 34 com pedido de 30 000 ms → `aprovado`; mesmo pedido com a tela fechada → `nao compra orcamento` + efetivo 1 800 000 ms |
| [`ScanThrottleGuard.intervaloMaximoDeChegada(zona)` e `conflitoDeJanela(zona, plano)`](../android/src/main/java/br/com/caracore/eco/dominio/ScanThrottleGuard.java) | teto de atraso entre amostras com que a zona ainda confirma: `min(janelaEntrada/(votosEntrada-1), janelaSaida/(votosSaida-1))`; acima do teto, recusa com a zona nomeada | `padraoSalao` (3 votos em 6 s, 2 votos em 16 s) → **3 000 ms**; 8 000 ms de cadencia → conflito nomeado com "cinza por falta de leitura"; zona de 1 voto so → teto `MAX_VALUE`, cadencia nao trava nada |
| [`FiltroDeVarredura.porServicoProprio(uuid, catalogo)`](../android/src/main/java/br/com/caracore/eco/dominio/FiltroDeVarredura.java) | o unico criterio construivel e o servico proprio de 128 bits. Recusa com motivo: endereco de aparelho, UUID nulo, numero curto de 16 bits, forma fora de 8-4-4-4-12, catalogo ausente. `deveFicarMudo()` diz "sem tag ativa, nem escutar" | `dependeDeEnderecoFisico()` e `false` por construcao — o tipo nao tem campo de endereco; as 4 recusas estao travadas por assercao |

O piso de 1 000 ms por amostra (`PISO_CASA_INTERVALO_MS`) nao e numero da plataforma: e o
mesmo piso que [`PoliticaSessao.java:21-23`](../android/src/main/java/br/com/caracore/eco/dominio/PoliticaSessao.java)
ja exige para a amostragem do inventario, agora declarado tambem para o radio.

Quem chama as duas guardas hoje e so a cartilha
[`ResilienciaVarreduraTest.java`](../android/src/test/java/br/com/caracore/eco/dominio/ResilienciaVarreduraTest.java)
(20 casos dos 41 do `rodar-testes-unitarios.bat`). O chamador real — o leitor BLE da onda
4 e a tela de limites da onda 5 — ainda nao existe, e isto **[nao existe]** declarado na
secao 9, nao um detalhe de implementacao adiado.

**[especificacao]** — o que a onda do Gradle/manifesto tem de entregar para o radio
continuar de pe com a tela apagada. Cada linha tem a fonte e o que a plataforma faz se
faltar; as tres primeiras vem de
[`developer.android.com/about/versions/14/changes/fgs-types-required`](https://developer.android.com/about/versions/14/changes/fgs-types-required),
a ultima de
[`developer.android.com/develop/ui/compose/notifications/notification-permission`](https://developer.android.com/develop/ui/compose/notifications/notification-permission),
ambas lidas em 28/11/2026:

| Exigencia | Desde | O que acontece sem ela |
|---|---|---|
| escolher um tipo de servico adequado ao uso — a casa planeja `connectedDevice`, que a propria pagina aponta como o tipo para "interactions with external devices that require a Bluetooth, NFC, IR, USB, or network connection" | o atributo `android:foregroundServiceType` existe desde o Android 10; mirar Android 14 obriga a escolher tipo | `MissingForegroundServiceTypeException` ao chamar `startForeground()` |
| declarar a permissao do tipo (`FOREGROUND_SERVICE_CONNECTED_DEVICE`) | Android 14 | "If you call `startForeground()` without declaring the appropriate foreground service type permission, the system throws a `SecurityException`" |
| cumprir ao menos uma condicao de capacidade do tipo `connectedDevice`: declarar uma de `CHANGE_NETWORK_STATE` / `CHANGE_WIFI_STATE` / `CHANGE_WIFI_MULTICAST_STATE` / `NFC` / `TRANSMIT_IR`, **ou** ter concedida uma de `BLUETOOTH_CONNECT` / `BLUETOOTH_ADVERTISE` / `BLUETOOTH_SCAN` / `UWB_RANGING`, **ou** chamar `UsbManager.requestPermission()` | Android 14 | "If your app doesn't fulfill all of the runtime requirements for starting a foreground service, the system throws a `SecurityException` after you call `startForeground()`... might cause your app to crash" |
| pedir e obter as permissoes **antes** de `startForeground()`, e declarar os tipos usados no Play Console (Policy > App content) quando o alvo e API 34+ | Android 14 | "Permissions must be requested and granted *before* the app attempts to call `startForeground()`"; sem a declaracao de tipo no console, o pacote nao passa na loja |
| `POST_NOTIFICATIONS` pedida como permissao de execucao | Android 13 (API 33) | o servico **roda** sem ela ("Apps don't need to request the `POST_NOTIFICATIONS` permission in order to launch a foreground service"), mas em instalacao nova "notifications are off by default" e, com a permissao negada, "they still see notices related to foreground services in the Task Manager but don't see them in the notification drawer" |

A ultima linha e a que mais engana em loja: a notificacao fixa da sessao ativa, que e
pilar de convivencia (o celular da loja tem de mostrar que esta escutando), pode estar
**funcionando e invisivel**. Duas consequencias para a onda 5, ja registradas aqui para
nao virarem surpresa depois: pedir a permissao de notificacao na primeira sessao ativa,
com o motivo na tela, e nunca depender da bandeja para dizer que o app esta escutando — o
estado visivel tem de estar na propria tela do Eco.

**O que esta secao nao prova.** Os numeros acima sao transcricao de pagina oficial, nao
medicao em aparelho: nesta arvore nao ha `sensor/`, nao ha `AndroidManifest.xml` e nao ha
celular na bancada. Quando o leitor BLE nascer, a primeira tarefa dele e chamar
`planejar()` com a API real do aparelho em que roda e gravar o `motivo` que a guarda
devolver; se a plataforma mudar o orcamento, muda-se o numero em um arquivo e a cartilha
aponta a divergencia — ela nao se descobre em campo, com o salao cheio.

## 5. Privacidade por design e limites do Android

### 5.1 O modelo de credencial

O Eco nao mede pessoas: mede **objetos credenciados da sessao** — mesa, comanda,
cartao, pulseira. Isso nao e slogan de pagina, e uma linha de DDL **[codigo]**:

```
unidade TEXT NOT NULL CHECK (unidade IN ('MESA','COMANDA','CARTAO','OBJETO'))
```

em [`EsquemaBanco.java:74`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java) (o trecho
esta com o alinhamento em colunas da DDL resumido aqui; a guarda e literal).
A tabela `tag` tem oito colunas (`id`, `codigo`, `unidade`, `codigo_objeto`,
`rotulo`, `ativa`, `cadastrada_em`, `observacao`), e nenhuma delas e de pessoa. O
cabecalho do mesmo arquivo (`:25`) grava a regra: "nada de nome de pessoa em lugar
nenhum; as chaves sao as do mundo fisico".

Duas guardas que completam o desenho **[codigo]**:
`abrirSomenteComCatalogo = true` ([`PoliticaSessao.java:41`](../android/src/main/java/br/com/caracore/eco/dominio/PoliticaSessao.java))
significa que tag sem cadastro gera **leitura avulsa**, nao visita — uma pulseira
solta no salao nao inventa cliente; e `Confianca` ([`Confianca.java:8-23`](../android/src/main/java/br/com/caracore/eco/dominio/Confianca.java))
vai escrito no registro separando "o que eu vi" de "o que eu chutei", com
`INFERIDA` **fora** da media do turno por construcao (`contaParaEstatistica()`).

### 5.2 Por que o Eco nao captura nem identifica terceiros na rua

Tres razoes, e elas sao independentes — o que faz a afirmacao sobreviver mesmo
quando uma delas for contestada:

1. **Nao escutamos o que nao e nosso.** O plano e filtro por UUID de servico
   proprio (`ScanFilter`), entao o app nao coleciona anuncios aleatorios de quem
   passa **[especificacao]** [`docs/00` secoes 6 e 11](00-alinhamento-produto-e-arquitetura.md).
   Nao ha scanner escrito que prove isso ainda — a secao 9 nomeia a ausencia.
2. **O endereco MAC rotativo do Android invalida a ideia como identificador.**
   O Android randomiza o endereco MAC usado nas sondas de Wi-Fi desde o API 23,
   passou a randomizar por rede conectada no API 29 e, com o novo conjunto de
   APIs de Bluetooth (API 31+), entrega enderecos privativos rotativos no resultado
   do scan. **[fato de plataforma, nao medido nesta arvore]** Um MAC visto na rua
   nunca e chave estavel de pessoa: na melhor das hipoteses e instavel, e na pratica
   nem se tenta associa-lo a ninguem. A casa nao usa MAC como chave em lugar nenhum
   **[codigo]**: nao existe campo, coluna nem parametro com isso (comando na
   secao 8) -- e **nao depende** do rotacionar do sistema para proteger quem passa:
   a decisao de nao escutar anuncios de terceiros e da casa, nao do fabricante.
   Para a parte de Bluetooth, a frase literal da pagina da plataforma ("no support
   for non-bonded rotating MAC addresses" e "you must bond with the device" para RPA)
   esta transcrita com URL na secao 4.7, e ela virou tipo: `FiltroDeVarredura` nao
   representa criterio por endereco.
3. **Nao ha para onde mandar.** O app nao tem cliente HTTP, nao tem analytics, nao
   tem Firebase **[codigo]** (secao 3.4), e a unica URL de saida planejada e a do
   manifesto — fixa, sem consulta, sem fragmento, sem dado do aparelho, assercao
   feita pelo instrumento de bancada **[codigo]**
   [`ProvaCanalAtualizacao.java:527-533`](../ferramentas/ProvaCanalAtualizacao.java).

Rastreamento passivo de estranhos, perfil de deslocamento e "contagem de quem nao
esta no evento" nao sao funcionalidades desligadas: **nao estao previstas**, e o
modelo de dados nao tem onde guarda-los.

### 5.3 Limites e permissoes do Android

**[especificacao] — nenhum `AndroidManifest.xml` existe hoje na arvore**, entao
nenhuma permissao esta pedida em lugar nenhum. A tabela abaixo e o que a casa
planeja pedir, com o motivo de cada uma e o degrau de API:

| Permissao | Desde | Para que | Nota da casa |
|---|---|---|---|
| `BLUETOOTH_SCAN` | API 31 (Android 12) | ler a tag BLE | pedir com `neverForLocation` onde o fabricante permite: scan sem transformar radio em localizacao da pessoa |
| `BLUETOOTH_CONNECT` | API 31 | conectar/parear a tag propria | so com dispositivo da sessao |
| `BLUETOOTH_ADVERTISE` | API 31 | anunciar um servico BLE | **nao pretendida hoje**: o Eco le, nao anuncia |
| `NEARBY_WIFI_DEVICES` | API 33 (Android 13) | contar estacoes na rede local para corroborar inventario | tambem com `neverForLocation`; depende de decisao D sobre vizinhos |
| `ACCESS_FINE_LOCATION` | qualquer | historicamente exigida para BLE scan em alguns fabricantes | **ultima opcao**: so onde o fabricante exige, nunca por reflexo |
| `REQUEST_INSTALL_PACKAGES` | API 23 (Android 6) | abrir o instalador a partir do aviso de atualizacao | so se o dono ligar a checagem; "fontes desconhecidas" e escolha explicita no aparelho |
| `FOREGROUND_SERVICE` (+ tipo) | API 29/31 | manter a varredura viva com tela apagada | servico visivel, com tipo declarado — nada de servico invisivel; o tipo planejado e `connectedDevice`, e a lista do que falta para ele nao estourar esta na secao 4.7 |
| `FOREGROUND_SERVICE_CONNECTED_DEVICE` | API 34 (Android 14) | permissao especifica do tipo de servico | normal, concedida na instalacao e nao revogavel pelo usuario; sem ela o `startForeground()` responde `SecurityException` |
| `CHANGE_WIFI_STATE` (e `ACCESS_COARSE_LOCATION` onde o app ainda usa varredura Wi-Fi propria) | API 26+ | pedir a varredura da rede local para corroborar inventario | a pagina do Wi-Fi exige permissao **e** servicos de localizacao ligados no aparelho a partir do API 28; mais um motivo para o modo vizinho continuar desligado por padrao (secao 4.5) |
| `POST_NOTIFICATIONS` | API 33 (Android 13), pedida em execucao | mostrar a notificacao fixa da sessao ativa e o aviso de atualizacao | o servico roda sem ela, mas em instalacao nova a notificacao nasce desligada e, negada, o aviso do servico sai no Gerenciador de tarefas e nao na bandeja — ver secao 4.7 |

O que o modelo de operacao **nao** permite, escrito para o auditor nao ter que
deduzir: sem credencial da sessao nao ha serie; sem serie nao ha identificacao de
pessoa; e a pulseira descartada encerra a serie do objeto. Base legal e finalidade
unica estao em [`docs/00` secao 11](00-alinhamento-produto-e-arquitetura.md).

### 5.4 O que a casa ainda nao decidiu

A escolha de `minSdk` esta aberta (**D-1/D-2** em
[`docs/01` secao 8](01-canal-de-atualizacao-gateway.md)) e ela puxa o resto: Ed25519
na caixa de seguranca do Android tem recorte de versao, e `NEARBY_WIFI_DEVICES` e
`neverForLocation` moram em API alta. Este documento **nao** inventa numero de
versao minima para parecer fechado.

## 6. Cadeia de distribuicao e atualizacao soberana

### 6.1 Uma chave de liberacao por linha, duas portas para o mesmo arquivo

| Porta | Endereco | Dono do endereco escrito |
|---|---|---|
| Loja da casa | `https://download.caracore.com.br/eco/caracore-eco-<versionName>.apk` | [`FichaDaLoja.java:28-48`](../android/src/main/java/br/com/caracore/eco/atualizacao/FichaDaLoja.java) |
| Gateway (aviso assinado) | `https://api.caracore.com.br/releases/eco/latest.json` | [`PlanejadorDeCanal.java:66`](../android/src/main/java/br/com/caracore/eco/atualizacao/PlanejadorDeCanal.java), montado a partir de `ManifestoEco.APP_ID` |

Os dois enderecos acima estao em **codigo**, nao em documento de arquitetura. A
vitrine (`index.html`) e o contrato (`dist/README.md`) descrevem o mesmo par e
carregam a etiqueta de estado `data-estado="sem-pacote"` enquanto nao ha pacote.

**A ancora** **[codigo]**
[`FichaDaLoja.java:100-110`](../android/src/main/java/br/com/caracore/eco/atualizacao/FichaDaLoja.java)
→ chamada por [`ManifestoEco.java:349`](../android/src/main/java/br/com/caracore/eco/atualizacao/ManifestoEco.java):
se o host anunciado e a loja da casa, o `apkUrl` **tem** de ser o nome canonico
(`caracore-eco-<versionName>.apk`) no caminho canonico (`/eco/`); diferenca gera
`RecusaCanal` com o campo `apkUrl` e com o esperado na mensagem. Host de fora da
loja que ja esta na lista da casa passa sem ancora
([`ManifestoEco.java:68-73`](../android/src/main/java/br/com/caracore/eco/atualizacao/ManifestoEco.java)).

O motivo nao e estetica: um pacote plantado no servidor certo, com `sha256` e
`sizeBytes` honestos sobre ele, passaria em todas as outras conferencias — a
assinatura cobre o que quem assina escreveu, nao a identidade do nome do arquivo.
A ancora fecha essa fresta. O `versionName` que vira nome de arquivo e vigiado
antes: limite de 40 caracteres e recusa de `/ \ : * ? < > |`, caractere de
controle, espaco e `..`
([`FichaDaLoja.java:59-80`](../android/src/main/java/br/com/caracore/eco/atualizacao/FichaDaLoja.java)).

### 6.2 O envelope assinado

```json
{ "payload": "<base64 dos bytes assinados>", "signature": "<base64 Ed25519>", "key_id": "opcional" }
```

**[codigo]** [`VerificadorDeCanal.java:15-17`](../android/src/main/java/br/com/caracore/eco/atualizacao/VerificadorDeCanal.java).
O payload viaja em base64 porque reescrever o JSON antes de assinar produz outro
documento: o app confere a assinatura **exatamente sobre aqueles bytes** e so depois
os interpreta (`:85-90`). Um espelho aberto sem envelope valido e ignorado pelo app,
e `key_id` e informativo — a chave que confere e a embutida no aplicativo (`:34`).

Campos do manifesto, regras e motivo de cada um:
[`docs/01` secao 2](01-canal-de-atualizacao-gateway.md) e o construtor em
[`ManifestoEco.java:90-105`](../android/src/main/java/br/com/caracore/eco/atualizacao/ManifestoEco.java).
`appId`, `channel`, `versionCode`, `versionName`, `apkUrl`, `sha256`, `sizeBytes`,
`publishedAt` (com `Z` de Greenwich obrigatorio), `minVersionCode` (nunca acima do
`versionCode` anunciado — bloqueio de downgrade) e `releaseNotes` opcional. Nao
existe construtor "meio preenchido": manifesto pela metade nao vira numero de tela.
O JSON e lido por um parser proprio e rigido
([`LeitorJson.java`](../android/src/main/java/br/com/caracore/eco/atualizacao/LeitorJson.java),
353 linhas, motivo em `docs/01` secao 4).

### 6.3 Ed25519 no aparelho

**[codigo]** [`ChaveDoCanal.java`](../android/src/main/java/br/com/caracore/eco/atualizacao/ChaveDoCanal.java):
a chave publica embutida e uma constante em Java (`:38`), no formato
SubjectPublicKeyInfo (X.509) base64, aceitando as cercas de PEM (`:93-123`). Ela nao
serve para assinar nada, e nao ha segredo nela. A chave **privada** mora fora do
repositorio e nunca e versionada — o `.gitignore` barra `*.jks`, `*.keystore`,
`*.p12`, `*.pem`, `*.key` e `keystore.properties`, guarda provada em repositorio
descartavel ([`BUILD.md` secao 6](../BUILD.md)).

Por que constante e nao arquivo de chave: um recurso no pacote pode ser cortado ou
trocado sem que ninguem leia, e o `.gitignore` desta casa barra `*.pem` — uma chave
em arquivo seria barrada por engano ou exigiria excecao nominal. Compilada no
codigo, a falta da chave e **falha de build visivel** (racional no cabecalho
`:18-23`).

Hoje `CHAVE_PUBLICA_BASE64 = ""` **[codigo]** `:38`. Isso e o canal **recusando por
construcao**: `chavePublicaDoApp()` lanca `RecusaCanal` dizendo que o canal ainda nao
tem chave publica desta casa (`:56-62`), e o aplicativo que nascer sem essa linha nao
baixa pacote nenhum em vez de confiar em qualquer endereco que apareca na rede. Assim
que a chave de liberacao do Eco existir (decisao do dono, com custodia propria), o
campo e preenchido junto da primeira release.

### 6.4 SHA-256 na pasta privada, com descarte imediato

**[codigo]** [`ConferenciaDePacote.java`](../android/src/main/java/br/com/caracore/eco/atualizacao/ConferenciaDePacote.java):
roda dentro da pasta privada do aplicativo (`cacheDir` ou `filesDir`, `:14`), na
ordem tamanho → soma → veredito (`:58-79`):

1. o arquivo precisa existir na pasta privada e o `abrirDentroDaPasta` nao deixa
   nome com salto de pasta sair dela;
2. `sizeBytes` do manifesto confere byte a byte, ou **descarta** e recusa com o
   campo nomeado;
3. `sha256` confere em bytes com `MessageDigest.isEqual` (`:72`) — comparacao em
   tempo constante; o contrario e o jeito habitual de transformar uma verificacao
   criptografica em uma que vaza, bit a bit, quanto do chuto estava certo;
4. falhou qualquer uma das duas, o arquivo sai da pasta **imediatamente** (`:203`).

A mesma conta que uma pessoa faz com `sha256sum -c` tem porta aqui:
`conferirContraLinhaDeSomas` (`:88-98`) confere o arquivo contra a linha de
`SHA256SUMS.txt`. Se a promessa assinada do canal e a linha do arquivo de somas
apontam para o mesmo pacote, os dois caminhos tem de bater.

Os tres numeros publicados para cada pacote **[codigo]**
[`FichaDaLoja.java:40-43`](../android/src/main/java/br/com/caracore/eco/atualizacao/FichaDaLoja.java):

| Onde | O que diz | Quem confere |
|---|---|---|
| `apkUrl` + `sha256` + `sizeBytes` do manifesto | a promessa assinada | o app, antes de instalar |
| `SHA256SUMS.txt` na pasta `/eco/` | hex minusculo + dois espacos + nome, formato `sha256sum -c` | a pessoa que baixou (`certutil`/`sha256sum`), e o app pela linha acima |
| `CERT-FINGERPRINT.txt` na mesma pasta | impressao digital SHA-256 do certificado que assina o pacote | a pessoa; **e o Android na hora de instalar por cima** |

A terceira perna nao e conferida por codigo do app, e isso esta escrito no proprio
arquivo ([`ConferenciaDePacote.java:34-38`](../android/src/main/java/br/com/caracore/eco/atualizacao/ConferenciaDePacote.java)):
quem confere o certificado e o proprio Android; se a assinatura for de outra chave,
o sistema recusa e a base SQLite fica intacta. O que a casa garante em codigo e o
par arquivo + soma.

O arquivo de somas nasce de `ferramentas\gera-checksums.ps1`, que soma **so
baixaveis** (`*.apk`) e recusa inventar manifesto vazio — com `dist/` de hoje ele
diz `[NADA]` e sai com 1 **[codigo]**, medido na secao 7.

### 6.5 Instalacao nativa sem abrir a pasta para o sistema

**[codigo]** A decisao de seguranca mora longe do Android de proposito, para ser
testavel na bancada:
[`OrdemDeInstalacao.java:16-21`](../android/src/main/java/br/com/caracore/eco/atualizacao/OrdemDeInstalacao.java).
A regra dura e o **tipo do argumento**: construir uma ordem de instalacao exige um
`PacoteValidado`, e esse objeto so nasce dentro de `ConferenciaDePacote` no unico
caminho em que a soma conferiu. Nao ha construtor publico
([`PacoteValidado.java:27`](../android/src/main/java/br/com/caracore/eco/atualizacao/PacoteValidado.java),
pacote-privado) nem parametro booleano tipo "ja conferiu" que alguem possa acender
por engano. **Quem tenta pular a etapa nao erra em tempo de execucao: erra na
compilacao.**

Detalhes que a casa nao pode esquecer **[codigo]** `OrdemDeInstalacao:23-32`,
`:37-49`:

- endereco precisa ser `content://` — desde o Android 7 um `file://` entregue a
  outro app e barrado pelo proprio sistema (`FileUriExposure`), entao `file://`
  aparece como **recusa nomeada**, nao como opcao (assercao no instrumento:
  [`ProvaCanalAtualizacao.java:465`](../ferramentas/ProvaCanalAtualizacao.java)
  recusa autoridade de outro app);
- a autoridade tem de ser `br.com.caracore.eco.fileprovider` — autoridade de outro
  app significa que o pedido nao saiu daqui;
- `ACTION_VIEW` + `application/vnd.android.package-archive` +
  `FLAG_GRANT_READ_URI_PERMISSION` + `FLAG_ACTIVITY_NEW_TASK`.

A tradugao para a plataforma esta em
[`aparelho/IntentDeInstalacao.java:66`](../android/src/main/java/br/com/caracore/eco/aparelho/IntentDeInstalacao.java),
que compila contra `android.jar` mas **so** e provada de fato no aparelho.
`PackageInstaller` em sessao (API 21+) e a alternativa que **nao foi adotada** nesta
etapa **[especificacao]** [`docs/01` secao 10](01-canal-de-atualizacao-gateway.md).
O XML do provedor (`res/xml/`) **[nao existe]**: ele entra na onda do Gradle.

### 6.6 O que a cadeia ainda nao tem

Nada nesta secao funciona de ponta a ponta hoje, e o motivo e externo ao codigo:
nenhuma chave de liberacao do Eco existe, nenhum `.apk` foi gerado (o projeto
Gradle ainda nao esta escrito) e a validacao em aparelho fisico nao foi feita. A
fila com o portao de cada item esta em
[`docs/01` secao 13](01-canal-de-atualizacao-gateway.md).

## 7. Compilar, auditar e testar

Comandos, pre-requisitos e o que fazer quando um portao fica vermelho estao em
[`BUILD.md`](../BUILD.md) (secoes 1 e 2). Os resultados abaixo foram **reexecutados
em 28/11/2026 nesta maquina, na arvore desta data** — nao copiados de execucao
anterior:

| Comando (raiz do repo) | Veredito medido hoje | O que **nao** prova |
|---|---|---|
| `ferramentas\compilar-e-rodar-bancada.bat` | `verificacoes: 66 \| falhas: 0` → `PORTAO VERDE` | nada de Android: e conta pura, por replay de trilha de RSSI |
| `ferramentas\rodar-testes-unitarios.bat` | `OK (41 tests)` → `PORTAO VERDE` | a cartilha JUnit cobre `dominio/`; nao cobre `aparelho/`, nem o aparelho em si — as guardas de campo da secao 4.7 sao conta, nao radio medido em celular |
| `ferramentas\validar-esquema.bat` | `PORTAO VERDE - 26 provas no banco, zero falhas` | comportamento do `EcoBanco` no celular (e SQLite de escritorio) |
| `ferramentas\validar-camada-dados.bat` | **`verificacoes: 58 \| falhas: 7` → `PORTAO VERMELHO`** | — (a onda esta aberta: 6 causas distintas, listado em `BUILD.md` secao 2; **nada deve ser empacotado enquanto isto estiver vermelho**) |
| `ferramentas\validar-canal-atualizacao.bat` | `verificacoes: 120 \| falhas: 0` → `PORTAO VERDE` | o aparelho: assinatura de release, FileProvider real, `download.caracore.com.br` no ar |
| `powershell -NoProfile -File ferramentas\gera-checksums.ps1` | `[NADA] nenhum baixavel (*.apk) para somar` + saida 1 | o artefato (inexistente por desenho, nao por esquecimento) |

O instrumento do canal e o que mais interessa a um auditor deste repo: 120
verificacoes em dez sessoes, sem rede e sem chave real, gerando par de chaves
Ed25519 descartavel na propria execucao e assinando os bytes que o app vai
conferir. A sessao 10 (`loja e gateway`) confere o par loja × gateway e a vitrine
lendo `docs/index.html` e `dist/README.md` da arvore
([`ProvaCanalAtualizacao.java:636-641`](../ferramentas/ProvaCanalAtualizacao.java))
— pagina que promete pacote inexistente deixa de ser detalhe visual e passa a ser
portao vermelho.

Conferencia do lado de quem baixou (Windows, Linux/macOS e assinatura):
[`dist/README.md`](../dist/README.md), secao "Como conferir, em cada sistema". Nao
se repete aqui para nao dividir a fonte de um procedimento.

Licenca **[codigo]**: [MIT](../LICENSE), copyright 2026 Cara Core Informatica —
escolhida em 28/11/2026 por ser o padrao de menor atrito para codigo aberto usavel
em produto comercial ([`BUILD.md` secao 5](../BUILD.md)).

## 8. Reproduzir a auditoria em seis comandos

Todos rodados da raiz do repositorio, na Git Bash do Windows, com saida medida hoje.

```bash
# 1. Nao existe cliente de rede no codigo do app (esperado: 2 linhas, ambas URI de parse)
grep -rn "java\.net\|HttpURL\|Socket" android/src/main/java

# 2. Android so em aparelho/ (esperado: saida vazia)
grep -rn "^import android" android/src/main/java --include=*.java | grep -v "/aparelho/"

# 3. Nenhum identificador de pessoa ou do aparelho em coluna, campo ou parametro (esperado: vazio)
grep -rniE "imei|msisdn|advertisingid|android_id|mac_address|cpf|passaporte" \
  android/src/main/java --include=*.java | grep -viE "primeiro|primeira"

# 4. As guardas do esquema que a pagina nao mostra (esperado: 11 tabelas / 5 visoes / 14 indices)
grep -c "CREATE TABLE" android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java
grep -c "CREATE VIEW"  android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java
grep -c "CREATE INDEX" android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java

# 5. O esqueleto de radio e realmente vazio (esperado: 0 em cada)
for d in sensor ui comum; do printf "%s=%s\n" "$d" \
  "$(find android/src/main/java/br/com/caracore/eco/$d -type f 2>/dev/null | wc -l)"; done
find android -name "AndroidManifest.xml" -o -name "*.gradle*" -o -name "*.kt" | wc -l

# 6. As guardas de campo da secao 4.7 sao conta pura e ainda nao tem chamador fora
#    da cartilha (esperado: 0 em cada arquivo; e 3 nomes, sendo a cartilha um deles)
grep -c "^import android" android/src/main/java/br/com/caracore/eco/dominio/ScanThrottleGuard.java \
  android/src/main/java/br/com/caracore/eco/dominio/FiltroDeVarredura.java
grep -rl "ScanThrottleGuard\|FiltroDeVarredura" android/src | sed 's|.*/||' | sort
```

Depois, os seis instrumentos da secao 7 — a saida de cada um e numerada e tem
veredito em uma linha (`PORTAO VERDE` / `PORTAO VERMELHO` com o motivo), codigo de
saida 0/1/2.

## 9. Lista fechada: o que nao existe hoje

Escrita nominalmente para ninguem procurar. Cada item e **[nao existe]**; o parente
planejado esta indicado.

| Ausencia | Onde moraria | Planejado em |
|---|---|---|
| `AndroidManifest.xml` e qualquer permissao pedida de fato | `android/src/main/` | onda do Gradle |
| `build.gradle`, `settings.gradle`, wrapper do Gradle, `gradlew` | raiz do modulo | onda do Gradle |
| `res/values` (cores, strings), `res/layout`, `res/xml` (provedor de arquivos), `res/mipmap-*` | `android/src/main/res/` | onda das telas |
| Leitor BLE / varredura em foreground service | `.../eco/sensor/` | onda 4 |
| Quem chama as guardas de campo (o `ScanThrottleGuard` e o `FiltroDeVarredura` da secao 4.7) fora da cartilha de testes | `.../eco/sensor/` (onda 4) e tela de limites em `.../eco/ui/` (onda 5) | ondas 4 e 5 |
| Contador de estacoes / telemetria de ponto de acesso | `.../eco/sensor/` | onda 4 |
| `Leitura.wifi()` | `.../eco/dominio/Leitura.java` | onda 4 |
| `radioConfiavel` (insumo do sinal cinza) | `dominio/` ou `dados/` | onda 4/5 |
| Qualquer codigo que escolha cor de mascote | `.../eco/ui/` | onda 5 |
| Tela de liga/desliga a checagem do canal | `.../eco/ui/` | onda 5 — nao ha escolha persistida hoje |
| `CHAVE_PUBLICA_BASE64` preenchida | `.../eco/atualizacao/ChaveDoCanal.java` | primeira release |
| Chave de liberacao do Eco (`*.jks`) | fora do repositorio | decisao do dono |
| `caracore-eco-<versao>.apk` | `dist/` + release | apos validacao de bancada |
| `SHA256SUMS.txt` e `CERT-FINGERPRINT.txt` reais | `dist/` | junto do primeiro pacote |
| Pacote publicado no gateway (`latest.json` do Eco) | `api.caracore.com.br` | fila de liberacao |
| Migracao de esquema (`onUpgrade`) | `.../eco/aparelho/EcoBanco.java` | primeira versao publicada (recusa antes disso de proposito) |
| Etiquetas, releases e Pages configurado | GitHub | pedido do dono |
| `eco.caracore.com.br` no ar | registro + Pages | [`BUILD.md` secao 8](../BUILD.md) |

### 9.1 Divergencias lidas nesta rodada, declaradas em vez de escondidas

- **Nenhuma chave de configuracao guarda a cadencia de varredura que a secao 4.7
  confere.** [`EsquemaBanco.java:336-350`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java)
  declara 12 chaves, e a mais proxima, `amostragem_inventario_ms`, e o tique de
  agregacao do inventario — nao a chegada de amostra de radio (sao loops diferentes,
  como registra `docs/00` secoes 5 e 9.3). `ScanThrottleGuard.planejar()` recebe o
  intervalo como parametro, entao enquanto o leitor da onda 4 nao existir nao ha onde
  salvar o numero que a guarda confere. Nao se criou chave nova aqui: chave sem
  consumidor e exatamente o tipo de linha que este documento recusa.
- **`modo_ultra_economia` e `wifi_vizinhos_ligado` nao tem consumidor no dominio.**
  Medido com `grep -rn "WIFI_VIZINHOS_LIGADO\|ULTRA_BAHIA" --include=*.java .`: so
  `EsquemaBanco` (escreve o padrao `"0"` na primeira abertura, `:394` e `:396`) e
  `ferramentas/ProvaCamadaDados.java` (confere o padrao). As duas chaves existem,
  viram linha editavel na tela de configuracao, e hoje nenhuma decisao de radio nem de
  desenho obedece a elas. E a primeira coisa que as guardas da secao 4.7 vao encontrar
  quando o leitor nascer.
- **O nome do constante `CHAVE_ULTRA_BAHIA`** ([`EsquemaBanco.java:343`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java))
  nao bate com a string que ele guarda, `modo_ultra_economia`: quem procurar "economia"
  no codigo acha a chave de configuracao e nao acha o constante. Ficou declarado em vez
  de consertado de passagem porque a onda da camada de dados esta aberta e vermelha
  (58/7, secao 7) e este arquivo nao e da presente rodada. A renomeacao e local — dois
  arquivos citam o nome — e nao muda comportamento nenhum.
- **22 linhas de codigo com acento**, contra a convencao de ASCII declarada em
  [`BUILD.md` secao 9](../BUILD.md). Medido com
  `LC_ALL=C grep -rnP '[^\x00-\x7F]' android/src/main/java --include=*.java` (21) +
  `ferramentas/ReplayBancada.java` (1). Nenhum instrumento reprova isso hoje, e
  nada muda o comportamento — mas um auditor que le a regra e depois o codigo
  precisa saber que ela nao esta sendo cumprida em tudo.
- **`docs/00` escrevia `retencao_amostas_dias`** (secao 7, decisao gravada numero 2)
  contra o `retencao_amostras_dias` do codigo
  ([`EsquemaBanco.java:337`](../android/src/main/java/br/com/caracore/eco/dados/EsquemaBanco.java)).
  Quem copiasse a chave do documento nao ia encontrar a linha na tela de configuracao.
  **Corrigido nesta rodada (28/11/2026):** recontado com o padrao `retencao_amostr`
  em `docs/` e `android/src`, o resultado e **4 linhas e uma unica grafia** — a do
  codigo. Uma das quatro linhas e o proprio padrao citado nesta caixa, entao quem rodar
  o comando vai ver o documento responder por si. O que continua valido contra troca de
  numero de linha: esta caixa nomeia a secao e a decisao, nao a linha, porque a propria
  rodada de hoje empurrou o paragrafo para baixo.
- O `apkanalyzer` **nao** imprime certificado na versao instalada nesta casa (responde
  `Verb must be one of: summary, file-size, ...`); o instrumento da linha e o
  `apksigner.bat` dos `build-tools`, chamado pelo caminho ([`BUILD.md` secao 6](../BUILD.md)).
- `certutil -printcert -jarfile` so le assinatura JAR (v1); pacote assinado em v2/v3
  responde "not signed", o que **nao** significa "sem assinatura".

## 10. Como este documento envelhece

- Data no topo e obrigatoria: cada resultado numerado vale para a arvore daquela
  data e foi produzido pelo comando citado ao lado dele.
- Quando a onda 4 (radio), a onda 5 (telas) ou a onda do Gradle fechar, as etiquetas
  **[especificacao]** e **[nao existe]** correspondentes sobem para **[codigo]** — e a
  secao 9 perde linhas, nao ganha asteriscos.
- Numero de instrumento nunca se copia de memoria de um documento para outro: se
  roda o instrumento de novo. E assim que `BUILD.md`, `dist/README.md`, `docs/00`,
  `docs/01` e este arquivo conseguem dizer o mesmo total sem um deles estar errado.
- Este arquivo nao e a fonte das decisoes de produto (isso e `docs/00`) nem do
  contrato do canal (isso e `docs/01`). Se qualquer um dos tres mudar de ideia, os
  outros dois se alinham a ele, e nao o contrario.
