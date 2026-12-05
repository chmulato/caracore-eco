# Laudo de homologacao do Eco - execucao de 05/12/2026

Laudo independente, escrito em **05/12/2026** sobre a ponta local `3de7672`
(base de codigo `8ae1c91`, que contem o lote `d4e9f7d`). Escopo: revalidar os
portoes de bancada, conferir a prova instrumentada de `R1` e cruzar
[BUILD.md](../BUILD.md) (secao 90-110),
[docs/04-status-e-continuidade.md](04-status-e-continuidade.md) e
[docs/06-plano-fechamento.md](06-plano-fechamento.md).

Modo da execucao: **somente leitura na arvore**, exceto este arquivo. Nenhum
`git push`, nenhuma etiqueta, nenhuma release, nenhum pacote `1.0.2` gerado,
nenhum `reset --hard` ou `git clean -fd`. Nenhum acesso, listagem ou consulta a
`E:` ou `E:\CC_KEYS`, nenhum certificado ou keystore aberto, nenhum comando
enderecando `emulator-5556`. Repositorios vizinhos nao foram tocados.

## Veredito

**HOMOLOGADO COM RESSALVAS** para o estado `8ae1c91` + `3de7672`.

Os quatro portoes de bancada foram reexecutados nesta data e passaram. A prova
instrumentada que fecha `R1` foi **reproduzida por este auditor** em aparelho
isolado proprio, com os mesmos binarios gravados no disco, e os dois
`PRAGMA user_version` medidos no diretorio do aplicativo. As ressalvas
remanescentes sao de evidencia historica e de artefato, nao de codigo.

## Portoes de bancada (reexecutados em 05/12/2026 na ponta `3de7672`)

Rodados da raiz do repositorio, um por vez, saidas em
`%TEMP%\eco-homolog-3de7672\`.

| Instrumento | Resultado colado |
|---|---|
| `ferramentas\rodar-testes-unitarios.bat` | `OK (380 tests)` / `PORTAO VERDE` |
| `ferramentas\validar-esquema.bat` | `PORTAO VERDE - 26 provas no banco, zero falhas` |
| `ferramentas\validar-camada-dados.bat` | `verificacoes: 101 \| falhas: 0` / `PORTAO VERDE` |
| `ferramentas\validar-canal-atualizacao.bat` | `pacotes escritos na pasta de prova: 6 \| recusas com motivo nomeado: 29`, `verificacoes: 132 \| falhas: 0` / `PORTAO VERDE` |

Os quatro batem com o que `docs/04` e `docs/06` afirmam, incluido o `380` da
ponta nova (o `b4e231d` e os dois registros seguintes nao tocaram codigo:
`git diff --name-only d4e9f7d 8ae1c91` devolve so `docs/04-status-e-continuidade.md`).

## Prova instrumentada de `R1` (reexecutada por este auditor)

AVD `eco-qa-33` (API 33) sobe em serial dedicado e explicito `emulator-5554`; o
nome foi conferido com `adb -s emulator-5554 emu avd name` (saida `eco-qa-33`).
Instalados os dois APKs ja gravados no disco, sem recompilar:

- `caracore-eco-debug.apk` sha256 `8c7a8df0fe4d1c254f962246f9511b2e333679d6fb87b640a654bce8e1f75ff1`
- `caracore-eco-debug-androidTest.apk` sha256 `e0552708590a3c3375a3f23c0c73ebd70defcdd7363dd863aba3623f60e81a0b`

Os dois hashes batem com os gravados em `docs/04:158-161` e com os arquivos em
`android/build/outputs/apk/`. No `classes.dex` do APK de teste existe a
referencia a `getTargetContext`, e o log de build de 05/12 registra
`assembleDebugAndroidTest UP-TO-DATE` - o binario de teste e o codigo da arvore.

Uma classe por vez, com `am force-stop` entre elas e `pm clear
br.com.caracore.eco` antes da classe de tela. Vereditos lidos na saida do
`am instrument` (nunca no codigo de saida do `adb`):

| Classe | Casos no arquivo | Veredito medido agora |
|---|---|---|
| `BancoSessoesCoberturaInstrumentadoTest` | 7 | `OK (7 tests)` |
| `EcoBancoInstrumentadoTest` | 12 | `OK (12 tests)` |
| `OperacaoLocalInstrumentadoTest` | 4 | `OK (4 tests)` |
| `TelaOperacaoLocalInstrumentadoTest` | 14 | `OK (14 tests)`, `Time: 113.963` |

**37 testes, zero falhas**, igual a rodada de 05/12 descrita em `BUILD.md:90-96`
(cujos quatro logs existem: `eco-r1-instrumentado.log`,
`eco-r1-EcoBancoInstrumentadoTest.log`, `eco-r1-OperacaoLocalInstrumentadoTest.log`,
`eco-r1-TelaOperacaoLocalInstrumentadoTest.log`, com `OK (7)`, `OK (12)`, `OK (4)` e
`OK (14)` e os mesmos tempos).

No diretorio do aplicativo, lido com `run-as br.com.caracore.eco ls -l databases`:
`caracore_eco.db` e `eco_cobertura.db`, e **0** arquivos `eco-teste-*`. Os dois
bancos foram copiados para fora da arvore e o `user_version` foi lido no cabecalho
SQLite (offset 60), sem abrir o banco: `caracore_eco.db` = **1**,
`eco_cobertura.db` = **3**. Confirma `BUILD.md:97-99` e `docs/04:141-143`.

Encerramento: `adb -s emulator-5554 emu kill` (`OK: killing emulator, bye bye`),
`adb kill-server`, e `tasklist` sem processo `qemu-system`. A arvore segue limpa.

## Coerencia dos tres registros

- Os tres documentos concordam em data (05/12/2026), AVD (`eco-qa-33`), serial
  (`emulator-5554`), arvore (`8ae1c91`, codigo `d4e9f7d`), contagem por classe
  (7/12/4/14), total (37), zero falhas, os dois `user_version` e a ausencia de
  `eco-teste-*.db`.
- `docs/04:39-44` reescreve o ponteiro de remote no passado e diz de proposito que
  a distancia `master` x `origin/master` nao se grava no texto. Coerente com o
  medido: `origin/master` = `8ae1c91`, `HEAD` = `3de7672`, `1` a frente.
- `docs/04:169-186` cita tres artefatos antigos como historico e os tres foram
  conferidos nesta data: `Tests run: 5,  Failures: 5`
  (`%TEMP%\eco-valid-52484ce\v6-instru-cobertura.log`, 03/12 03:20), `Tests run: 12,
  Failures: 1` com `FAILURES!!!` (`%TEMP%\cc-eco-validacao\instrumentado.txt`, 30/11
  17:22) e `OK (9 tests)` (`%TEMP%\eco-gradle-3011\...\test-results.log`). Os tres tem
  **0** ocorrencias de `BancoSessoesCoberturaInstrumentadoTest`, como o doc afirma. O
  relatorio guardado na arvore (`android/build/outputs/androidTest-results/connected/debug`)
  segue vermelho: `tests="23" failures="5" errors="0"`, com `TelaOperacaoLocalInstrumentadoTest`
  em 7 casos - exatamente o que `docs/04:183-186` descre.
- `docs/04` tem **1** ocorrencia de `AGUARDANDO`, na frase que diz que o bloco
  instrumentado **nao** esta mais aguardando dispositivo. Nenhum veredito de
  aparelho continua escrito como se tivesse sido obtido sem execucao.

## Ressalvas remanescentes

- **H1 - artefato da parte de ambiente da prova.** Os sub-itens de `BUILD.md:97-100`
  (leitura com `run-as`, ausencia de `eco-teste-*.db`, `adb emu kill` e
  `adb kill-server`) nao tem linha gravada em nenhum dos logs de 05/12: a varredura
  `grep -il -e run-as -e user_version -e "emu kill" -e kill-server` sobre
  `%TEMP%\eco-r1-*.log` devolveu **0** arquivos. Ficaram como memoria de sessao.
  Estao **fechados por esta execucao**, cujos logs estao em
  `%TEMP%\eco-homolog-3de7672\` (`instru-*.log` e `db/*.db`), mas a casa perde a
  prova se alguem limpar a pasta temporaria. Recomendo, em pedido proprio, gravar o
  veredito de `user_version` dentro de um dos logs de instrumentacao.
- **H2 - lint da variante `release` nao reprodutivel.** `docs/04` mantem
  `0 erros / 18 avisos` na `release`; o relatorio em disco dessa variante e de
  29/11/2026 e a task esta `UP-TO-DATE`. A variante `debug` (`0 erros / 87 avisos`)
  foi reproduzida nesta sessao de auditoria anterior; a `release` nao.
- **H3 - ponteiros por numero de linha para a vitrine, vencidos desde `403c069`.**
  Fora do recorte pedido, nada editado: `docs/00:584` e `docs/00:1737` citam
  `docs/index.html:315`/`:313` como a secao `#aberto`, e `docs/02:1185`/`:1190`
  citam `:184` e `:219-229` como `#cobertura` e a secao comercial. Medido hoje: as
  linhas indicadas sao CSS/SVG e `grep -o 'id="[a-zA-Z-]*"' docs/index.html` devolve
  12 ids - `#aberto` e `#cobertura` nao existem mais na pagina.
- **H4 - as tres fontes historicas de device moram em pasta temporaria**
  (`%TEMP%\cc-eco-validacao\`, `%TEMP%\eco-gradle-3011\`,
  `%TEMP%\eco-valid-52484ce\`). `docs/04:172` ja avisa que valem enquanto a pasta nao
  for limpa. A prova vigente de `R1` nao depende delas.

## O que este laudo nao mediu

- JaCoCo (`80,47%` de linhas, `70,93%` de branches) e as 26 suites do Gradle
  `testDebugUnitTest`: nao reexecutados, para nao escrever em `android/build` depois
  da rodada de 03/12/2026. O codigo da ponta e identico ao daquela medicao.
- `compilar-e-rodar-bancada.bat` (replay) e `validar-canal` com chave de assinatura:
  o replay passou `66 | 0` na sessao de auditoria de 03/12 e nao ha codigo novo desde
  entao; nao foi reexecutado aqui.
- Morte real do processo (queda de energia ou `force-stop` no meio de uma sessao) e
  precisao de campo com aparelho fisico: continuam abertos, como dizem `docs/04:166-168`
  e `docs/06:22`. A prova de reabertura usa alavancas novas, nao mata o processo.
- Validacao com pessoas leigas e integracao Wi-Fi com roteador real.

## Liberacao para o fluxo de pacote/release `1.0.2`

**Ha liberacao tecnica para abrir o fluxo de pacote e release da `1.0.2`**, com duas
condicoes de superficie, nao de codigo:

1. Empacotar a partir de `8ae1c91` (ou de um descendente so de documentacao, como
   `3de7672`): o codigo do lote `d4e9f7d` esta provado em JVM (380 testes), nos quatro
   portoes e nos 37 testes de aparelho, com os dois bancos no caminho certo.
2. Antes de publicar, o Release Builder precisa decidir a assinatura: o APK
   `debug` e o que existe na arvore, `caracore-eco-release-unsigned.apk` e de
   30/11/2026, e gerar o pacote de release move chave e keystore para a mesa - frente
   que nao e desta auditoria e que este laudo nao executou.

Este laudo **nao** empacota, **nao** assina, **nao** cria etiqueta e **nao** envia
nada ao remoto.
