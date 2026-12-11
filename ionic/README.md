# Base Ionic Android

Este app usa Ionic React, Vite e Capacitor e declara somente
`@capacitor/android`; nao ha dependencia, script ou plataforma iOS. O plugin
nativo `EcoCoveragePlugin` liga a tela ao `OperacaoLocal`, ao esquema SQLite v1
e ao servico Bluetooth ja existente em `android/src/`, sem copiar os calculos
de dominio. A selecao Bluetooth/Wi-Fi e do periodo, os indicadores e a serie
grafica usam os resultados locais do dominio.

Bluetooth observa somente anuncios e dispositivos descobriveis que o Android
expoe; nao garante detectar cada telefone nem identificar uma pessoa. A
permanencia observada e uma estimativa. Wi-Fi informa o estado deste aparelho,
mas nao a lista de clientes da loja: a contagem e a permanencia Wi-Fi vem das
varreduras de estacoes gravadas no registro local de sessoes, lidas por
`FonteClientesWifiDoRegistro` desde 08/12/2026 (BUILD.md 10.21). Desde a segunda
passada do mesmo dia (BUILD.md 10.22) quem alimenta esse registro e o proprio
aparelho da loja: a cada batida do turno ele fica uma janela curta de orelha no
segmento local e anota os enderecos que se anunciaram sozinhos, sem pedir
varredura e sem escanear porta. Nada e simulado: o celular da loja nunca entra na
propria conta, e quando a escuta nao aconteceu a tela diz o motivo em vez de
mostrar zero. A opcao Wi-Fi da tela esta ligada e o grafico comeca a preencher na
primeira janela em que alguem se anuncia.

Fonte e periodo usam seletores nativos com rotulos associados. Trocar a fonte
ou pausar o Bluetooth preserva o periodo do relatorio. Respostas antigas nao
substituem a consulta mais recente na tela. A consulta automatica de 30 segundos
nao desativa os seletores nem interrompe uma operacao iniciada pelo usuario.

A escolha de iniciar/pausar Bluetooth fica no banco local. Ao voltar ao app,
a ponte aplica a politica compartilhada: retoma somente quando a leitura era
desejada e as permissoes continuam presentes; sem permissao, orienta pelo botao
sem abrir um pedido automaticamente. O estado ativo vem do servico, nao do
simples pedido para iniciar.

O relogio compartilhado do turno e do canal inicia com a tela React. A secao
Atualizacoes mostra o diagnostico existente e oferece o endereco do pacote
somente quando `AvisoDeNovidade` aceita um anuncio assinado e mais novo que o
app instalado. Nao ha instalacao automatica, consulta web fora do Android nem
mudanca da cadencia do canal. A limitacao de Ed25519 do aparelho continua
explicita; ligar a tela ao canal nao torna um Android incompativel compativel.

## Textos e idiomas

A interface usa `src/i18n/pt-BR.ts` como catalogo padrao, incluindo titulos,
botoes, acessibilidade, avisos Android, erros e estados vazios, com acentuacao
em portugues brasileiro. `core.ts` define as chaves tipadas, interpolacao e
fallback: locale ausente ou chave sem traducao usam pt-BR; uma chave totalmente
desconhecida permanece visivel pelo nome, sem derrubar a tela.

`I18nProvider`, `useTranslation()` e `LocalizedLabel` ficam em
`src/i18n/index.tsx`. O componente devolve texto, sem inserir uma tag que mude a
semantica de `label` ou `option`. Para adicionar `en`, `es` ou `it`, registrar
um catalogo parcial em `catalogs` e selecionar o locale no provider. Esses
idiomas estao preparados nos tipos, mas ainda nao foram traduzidos.

`src/i18n/native.ts` adapta somente os formatos conhecidos da ponte Android.
Numeros, versoes, notas do autor e diagnosticos desconhecidos sao preservados;
URLs, verificacao de assinatura e funcionamento do motor nao mudam. As strings
ASCII nesse adaptador sao identificadores das mensagens recebidas, nao textos
fixos da tela. Erros conhecidos usam o codigo da ponte; erros desconhecidos
mostram orientacao segura, sem expor detalhes internos.

`npm test` verifica catalogo, fallback, interpolacao, tipos, componente e
mensagens nativas usando Node e TypeScript ja presentes, sem nova dependencia.
O modulo nao possui ESLint configurado: a verificacao estatica web e feita por
TypeScript no build; o lint informado na bancada e o Android Lint.

## Adaptacao de tela

- Viewport com `viewport-fit=cover`, sem bloquear zoom ou escala de fonte.
- Conteudo fluido, largura maxima para telas largas e grades que passam de uma
  coluna (compactas) para duas (medias) e tres (largas).
- Tipografia com `rem` e `clamp()` com valor de fallback; dimensoes sem largura
  fixa, quebra de texto e sem overflow horizontal intencional.
- Alvos de toque com minimo de 48 CSS px, hierarquia semantica e suporte a
  `prefers-reduced-motion`.
- Insets superior, laterais e inferior por `env(safe-area-inset-*)`, com
  fallbacks; `100dvh` tem `100vh` como fallback.
- O build transpila para ES2015 e CSS Chrome 69. O Android System WebView e
  atualizado independentemente da versao do Android; a compatibilidade real
  precisa ser conferida nos aparelhos suportados durante a validacao visual.

## Instalacao e validacao

Node.js e npm sao necessarios; Ionic CLI global nao e necessario. Dependencias
foram instaladas localmente e as versoes resolvidas estao fixadas no
`package-lock.json`. O projeto Android do Capacitor foi gerado em `android/`;
`variables.gradle` usa `minSdkVersion = 24`, `compileSdkVersion = 35` e
`targetSdkVersion = 35`.

Comandos usados/para repetir, dentro de `ionic/`:

1. `npm install` instala as dependencias locais.
2. `npm run dev` inicia a visualizacao web.
3. `npm run build` verifica TypeScript e gera `dist/`.
4. `npm run cap:android:add` gera a plataforma Android (ja executado).
5. `npm run cap:android:sync` recompila o frontend e sincroniza assets/plugins.
6. `cd android` e `gradlew.bat testDebugUnitTest lintDebug assembleDebug`
   verificam o projeto Android. O modulo inclui as suites unitarias do dominio
   em `android/src/test/java/br/com/caracore/eco/dominio/`.

## Pacote de homologacao

Os modulos Android React e nativo estao configurados como `1.0.3`
(`versionCode 4`) para o ciclo de 30/12/2026, acima da linha `1.0.2`/codigo 3.
**(Vencido em 08/12/2026: so este modulo React esta em `1.0.3`/codigo 4; o
modulo nativo legado voltou a `1.0.2`/codigo 3. Ver a secao "Lote de 08/12/2026"
no fim deste arquivo.)**
**(Vencido em 09/12/2026: este modulo React esta em `1.0.4`/codigo 5 e o modulo nativo
legado segue em `1.0.2`/codigo 3. O pacote nao esta publicado: sem etiqueta, sem release
e sem assinatura. Ver BUILD.md 10.23.)**
**(Vencido na mesma data: este modulo React passou a `1.0.5`/codigo 6; a 1.0.4 foi publicada como `v1.0.4` e a 1.0.5 como `v1.0.5`. Ver BUILD.md 10.25, 10.27 e 10.28.)**
**(Vencido na mesma data, segunda vez: este modulo React passou a `1.0.6`/codigo 7; o pacote foi assinado e publicado como `v1.0.6`. Ver BUILD.md 10.34.)**
O `applicationId` continua `br.com.caracore.eco`; atualizar sem perder dados
exige o mesmo certificado da instalacao anterior. A ativacao explicita da assinatura
foi preservada; o caminho relativo foi corrigido na preparacao D4 abaixo.
Esta versao em desenvolvimento nao representa uma release publicada.
Para gerar um APK release assinado, a configuracao local de assinatura deve
estar disponivel e a tarefa deve ser solicitada explicitamente:

```powershell
cd ionic\android
.\gradlew.bat assembleRelease -PecoAssinarRelease=true
```

O Gradle gera o APK em `app\build\outputs\apk\release\`. A compilacao nao
publica o arquivo; antes da homologacao, conferir assinatura, certificado,
versao, SHA-256 e instalacao/atualizacao em aparelho.

## Validacao local de 07/12/2026

O navegador foi exercitado com clique e teclado: Hoje, semana e mes, sem erros
no console, sem chamadas de leitura/canal e com fonte desabilitada fora do
Android. Na rodada de i18n, o painel real de 455 CSS px foi exercitado com
clique/teclado; quadros da mesma pagina em 320, 768 e 1024 CSS px tambem foram
medidos sem transbordamento horizontal. Isto nao homologa toda a matriz de
telas e escala de fonte.

O AVD `eco-rel-33` (API 33, porta 5554) foi aberto em modo `-read-only`, sem
salvar snapshot. A atualizacao de debug nativo 1.0.2/codigo 3 para React
1.0.3/codigo 4 foi aceita sem limpar dados. Uma etiqueta e uma visita encerrada
foram criadas por toque na tela antiga; todas as linhas anteriores dos dois
bancos sobreviveram, com `integrity_check=ok` e esquemas 1/3 preservados.
O certificado de debug foi igual nos dois APKs. Isso nao prova atualizacao de
um pacote assinado com a chave oficial de release, que nao foi acessada.

O seletor de periodo tambem foi aberto por toque real no Android, e a escolha
de mes ficou visivel na tela. O teste da consulta automatica detectou duas
mudancas do atributo `disabled` no APK anterior ao ajuste (esperado: nenhuma).
A primeira execucao instrumentada teve timeout de abertura do WebView; a
repeticao isolada dos sete casos iniciais passou. O prazo de callback do
instrumento foi ajustado de 5 para 15 segundos para este emulador; isso nao e
uma medicao nem uma promessa de tempo de abertura do produto.

A rodada final com i18n passou os nove instrumentados em 119,832 segundos,
incluindo periodo, fonte, pausa/retomada, permissao, canal, acentos e consulta
automatica sem desativar controles. Antes da instalacao do pacote novo, o teste
de idioma falhou no pacote anterior exatamente em `Periodo` sem acento; depois,
passou junto com a suite. A escolha `Este mes` (com acento na tela) tambem foi
confirmada por toque e captura real do Android, separadamente dos testes que
operam o DOM por programa. O dump de acessibilidade do emulador foi intermitente;
a captura de tela confirmou a interface, sem tratar dump vazio como tela branca.

| Verificacao final | Resultado |
| --- | --- |
| Testes de i18n e Label (`npm test`) | 18 passaram, zero falhas |
| TypeScript + Vite + sync Capacitor | Passaram |
| JVM no modulo React/Android (nao sao testes da interface React) | 439 testes: 438 compartilhados + 1 exemplo; 31 classes, zero falhas/erros/pulos |
| JVM no modulo Android nativo | Os mesmos 438 testes compartilhados, 30 classes, zero falhas/erros/pulos |
| Android Lint React / nativo | Zero erros; 105 / 91 avisos |
| APK debug React e APK de instrumentacao | Compilados |
| Instrumentados React em `eco-rel-33` | 9 passaram |
| Bancada de dominio | 438 testes passaram |
| Bancada de dados / esquema | 101/0 e 26/0 |
| Bancada do canal | 30/0, 147/0; variantes 26/0, 9/0, 10/0, 10/0 |

Como ler a contagem (D1 da auditoria do lote 1.0.3): os XML dos dois modulos
contem os mesmos 438 pares de classe/metodo. O unico caso adicional do modulo
React/Android e `ExampleUnitTest.addition_isCorrect` (`2 + 2 = 4`), gerado pelo
Capacitor, sem prova funcional do Eco. Portanto, 439 + 438 nao representam 877
casos distintos nem 439 testes da interface React. A bancada de dominio tambem
reexecuta esses 438 casos. Os 18 testes de i18n/Label e os nove instrumentados
de WebView/ponte sao grupos separados, com alcances diferentes; nenhum desses
numeros substitui a homologacao do Bluetooth fisico.

D2 da mesma auditoria: o teste de acentuacao consulta a ponte real e verifica
se os pontos do periodo contem passagens. Sem passagens, exige a mensagem
acentuada de estado vazio e a ausencia do grafico; com passagens, exige o
rotulo acessivel acentuado do grafico e a ausencia da mensagem de vazio.
Os rotulos comuns continuam obrigatorios nos dois estados. A correcao nao
adiciona limpeza nem alteracao do historico para preparar o teste.

O APK debug React final tem 4.522.711 bytes e SHA-256
`fcb54364fe7ca2ea03257b06ed2e7effabaf4e6ea9d1008febb9092d50eec9bf`.
O manifesto do proprio APK confirma `br.com.caracore.eco`, `1.0.3`, codigo 4,
minSdk 24 e targetSdk 35. Seus dez arquivos web conferem byte a byte com
`ionic/dist/`, incluindo o titulo acentuado no JavaScript empacotado. O
certificado publico de debug continua igual ao do APK nativo 1.0.2 usado no
ensaio. A chave oficial nao foi acessada; nada foi commitado ou publicado
nesta rodada.

Limites ainda abertos para homologacao: radio BLE real, retomada apos morte do
processo com radio funcional, bateria/segundo plano, matriz de WebView/telas e
upgrade com assinatura oficial. O Bluetooth do AVD apresentou falha do servico
do proprio Android e foi desligado apenas nessa sessao descartavel. O API 33
usado informa ausencia de Ed25519 nativo: o diagnostico apareceu, mas nao houve
prova de recebimento de novidade assinada nesse aparelho. A verificacao
criptografica nao foi relaxada. Naquela rodada o bundle web ainda excedia
500 kB; a medicao e a reducao posteriores estao na secao D5 abaixo.

A consolidacao de 10/12/2026 destes limites, com os 14 casos de bancada e o
placar das sete portas locais, esta em
`../docs/09-checklist-homologacao-2026-12-10.md`. Naquela data nenhum dos limites
acima foi fechado.

### Fechamento de D1/D2 em 07/12/2026

Correcao local sobre `1f12c2e`, somente neste README e no teste instrumentado;
sem alteracao do aplicativo, versao, assinatura ou historico Git. A comparacao
por classe/metodo dos XML confirmou novamente 438 casos em comum e somente
`ExampleUnitTest.addition_isCorrect` como adicional no modulo React/Android.

Prova de D2 no `eco-rel-33` (API 33, serial 5554, sessao descartavel): o mesmo
APK debug do produto foi mantido, com o SHA-256 registrado acima. Foi usada
uma amostra sintetica no SQLite real, representando tres passagens Bluetooth;
nao houve substituicao da ponte nem dos resultados do relatorio.

| Instrumento e estado do relatorio | Resultado |
| --- | --- |
| Instrumento anterior, sem passagens | 1/1 passou |
| Instrumento anterior, com tres passagens | Falha esperada: tentou ler `.empty-chart`, ausente quando ha grafico |
| Instrumento corrigido, historico mantido | 9/9 passaram, zero falhas e zero pulos, em 89,305 s |
| Instrumento corrigido, sem passagens | O mesmo caso de acentuacao passou novamente, em 9,948 s |

Sao nove casos instrumentados distintos, nao dez: a ultima linha repete um
deles no outro estado. A amostra permaneceu intacta durante a suite; depois,
foi retirada somente essa linha de teste. As duas linhas normais criadas pelo
relogio do app foram preservadas, e `integrity_check` devolveu `ok`. Relatorio
vazio nao significa apagar o banco inteiro.

Nesta rodada tambem foram reexecutados os 18 testes i18n/Label e os 439 JVM do
modulo React/Android, todos sem falhas ou pulos; o Android Lint desse modulo
teve zero erros e 105 avisos. O APK de instrumentacao foi recompilado. Os 438
testes do modulo nativo foram recontados no registro anterior, nao reexecutados.
Logs e comprovantes desta bancada ficam em `%TEMP%/eco-d1-d2-103/`.

D1 e D2 ficam corrigidos neste recorte. D3 (Bluetooth fisico e cenarios reais),
D4 (assinatura oficial e upgrade) e D5 (avaliacao do bundle) continuam abertos
para o ciclo ate 30/12/2026. Ao encerrar essa validacao, a correcao ainda
estava sem commit e sem publicacao.

## Preparacao de D3/D4 em 07/12/2026

Base do lote: `master` em `f714969b157e3b6297734d0410be7c0a5a5ecdf1`.
Esta preparacao nao homologa Bluetooth fisico nem upgrade oficial. Mantem
`br.com.caracore.eco`, `versionName 1.0.3` e `versionCode 4`; nao altera esquema,
chave do canal, configuracao privada de assinatura, vitrine ou publicacao.

### D3: comportamento preparado

- O servico compartilhado verifica fonte e pausa persistida inclusive em um
  reinicio solicitado pelo Android (`START_STICKY`). Estar marcado ativo nao
  prevalece sobre pausa ou perda de permissao.
- Antes de amostrar, descobrir ou consumir um sinal, verifica as condicoes de
  leitura. Radio desligado, permissao perdida e recusa de inicio param a captura
  sem apagar a intencao de retomar. Nao continuam gravando zeros como se fossem
  amostras de uma captura saudavel.
- Recebe a mudanca do radio; em Android 13+, o receptor aceita os tres broadcasts
  protegidos do Bluetooth, inclusive os enviados pelo UID privilegiado do radio
  (nao somente pelo UID do sistema). Nao recebe acoes personalizadas.
- Falha BLE encerra esta tentativa inteira, inclusive a descoberta classica:
  o diagnostico conserva o codigo do Android e orienta Retomar. Nao afirma que
  o caminho classico continua funcionando depois de uma falha BLE. Quando o
  aparelho nao oferece leitor BLE desde o inicio, a descoberta classica so e
  anunciada se o Android aceitar seu inicio.
- A limpeza aceita radio desligado/permissao retirada, ignora resultados tardios
  e preserva o motivo da interrupcao. A recusa do `startForeground` dentro do
  servico tambem e tratada, nao apenas a chamada feita pela ponte.
- A interface React usa i18n e `LocalizedLabel` para orientar retomada,
  configuracoes e limites de segundo plano; o diagnostico tem `role="status"`.
  Ligar novamente o radio nao dispara reconexao oculta: voltar ao app aplica a
  intencao gravada, ou o operador toca Retomar. Nao existe conexao GATT a refazer;
  esta funcao observa anuncios BLE e descoberta classica.

Limites preservados: o app nao pede exclusao da economia de bateria, nao tem
wake lock nem garante execucao apos morte do processo. `START_STICKY` e uma
solicitacao ao Android, nao uma garantia. A consulta da tela e de 30 segundos;
nao e um prazo garantido quando o sistema suspende o processo. Varredura BLE
sem filtro, tela apagada, localizacao em segundo plano e politicas do fabricante
podem limitar sinais mesmo com o servico marcado ativo. Silencio de radio nao
prova que a loja esta vazia. `neverForLocation` pode filtrar certos anuncios.
A permissao de notificacoes e declarada, mas a ponte nao a solicita: o operador
pode autoriza-la nas configuracoes; ausencia na bandeja nao prova servico parado.

Referencia de plataforma para o receptor:
[Broadcasts no Android](https://developer.android.com/develop/background-work/background-tasks/broadcasts).

### D3: checklist no aparelho fisico

Usar aparelho dedicado, autorizado, sem dados reais de clientes, e um emissor
BLE conhecido em funcionamento. Registrar modelo, Android/API, WebView, versao
instalada, hash/certificado publico do APK, horario/fuso, permissoes, localizacao,
radio, bateria e notificacoes antes de mudar qualquer ajuste. Repetir em API
24-30, 31-32 e 33-35 conforme aparelhos disponiveis; ausencia de uma faixa fica
`NAO EXECUTADO`, nao aprovada por extrapolacao.

Antes de qualquer comando, selecionar e conferir o serial fisico (nunca usar
ADB sem `-s`, nem `emulator-5556`). Estes exemplos sao Git Bash; preencher SERIAL
somente com o aparelho autorizado e verificar modelo/versao no proprio aparelho:

```sh
ADB="$ANDROID_HOME/platform-tools/adb.exe"
SERIAL="SERIAL_FISICO_AUTORIZADO"
APP="br.com.caracore.eco"
"$ADB" -s "$SERIAL" get-state
"$ADB" -s "$SERIAL" shell getprop ro.product.model
"$ADB" -s "$SERIAL" shell getprop ro.build.version.release
"$ADB" -s "$SERIAL" shell dumpsys package "$APP"
```

| Caso | Execucao exata | Aceite observavel |
| --- | --- | --- |
| D3-01 Inicio permitido | Radio/localizacao ligados; tocar Iniciar e conceder as permissoes; manter emissor conhecido anunciando por 5 min | Sem erro fatal; estado/botao coerentes; amostras/sinais reais no periodo, sem equiparar numero a pessoas |
| D3-02 Pausa persistida | Com leitura funcionando, tocar Pausar; aguardar 2 min, sair/voltar, encerrar processo e abrir novamente | Fonte e historico preservados; Iniciar continua disponivel; nenhum novo registro de captura durante a pausa |
| D3-03 Retomada | Depois da pausa, tocar Iniciar; depois interromper o radio e religar; voltar ao app ou tocar Retomar | Novas observacoes reais voltam sem duplicar sessoes; nao preencher o intervalo parado com dados inventados |
| D3-04 Radio desligado | Desligar Bluetooth nas configuracoes durante leitura; voltar ao Eco | Leitura parada, motivo e orientacao visiveis; nenhum crescimento de amostras apos parada confirmada; sem excecao na limpeza |
| D3-05 Recusa inicial | Negar dispositivos proximos e/ou localizacao ao tocar Iniciar; repetir com recusa permanente, se oferecida pelo SO | Sem captura, sem dialogos repetidos ao voltar; mensagem orienta configuracoes; autorizar manualmente e Retomar/Iniciar funciona |
| D3-06 Revogacao em curso | Nas configuracoes do Eco, retirar SCAN/CONNECT (API 31+) e localizacao, um por vez, durante leitura; reabrir apos eventual morte imposta pelo SO | Nao afirma captura ativa; historico e intencao preservados; nenhum dialogo automatico; retoma apenas com permissao restituida |
| D3-07 Processo novo, leitura desejada | Mandar para segundo plano; registrar PID, provocar morte apenas do processo Eco no aparelho de testes e comprovar PID antigo ausente/novo diferente; reabrir | Intencao restaurada do disco; sem permissao fica parado; com permissao/radio retorna a capturar; nao contar recriacao de Activity como morte de processo |
| D3-08 Forcar parada | Usar Forcar parada nas configuracoes, nas duas escolhas (pausado/ligado), e abrir manualmente | Nao exigir reinicio automatico apos force-stop; ao abrir, respeita a escolha gravada e preserva dados |
| D3-09 Segundo plano | Medir 30 min em primeiro plano, 30 min com tela apagada e 30 min usando outro app, com emissor e bateria inicial anotados | Registrar amostras reais, lacunas, aquecimento/consumo e estado ao voltar; falha de continuidade fica ressalva/bloqueio da promessa, nunca PASS por servico existente |
| D3-10 Restricoes reais | Repetir com economia de bateria e modo Restrito do fabricante; repetir negando notificacoes e sem localizacao em segundo plano | Aviso claro, sem falha fatal, sem mudar ajustes escondido; recuperar pelo app/configuracoes; quantificar perda de captura |
| D3-11 Regressao da tela | Hoje/semana/mes, Wi-Fi/Bluetooth, atualizar, pausar e retomar; girar e ampliar fonte | Periodo preservado nas trocas, controles utilizaveis, acentos/avisos legiveis; Wi-Fi sem API nao inventa clientes |
| D3-12 Encerramento | Guardar provas sem enderecos brutos/segredos; restaurar ajustes anotados | Nao apagar dados do usuario; remover somente instalacoes descartaveis da bancada autorizada |

Para D3-07, `adb shell am kill` pode nao matar um servico em primeiro plano:
provar o PID antes/depois e declarar tentativa sem efeito. Em bancada **debug**
autorizada pode-se usar `run-as br.com.caracore.eco kill -9 <PID_CONFERIDO>`;
nao executar em outro PID e nao esperar que `run-as` funcione em release.
`force-stop`, remocao dos recentes, giro de tela e morte pelo SO sao casos
diferentes. Sem uma forma autorizada de provocar/observar morte real, D3-07
continua `NAO EXECUTADO`. Nao habilitar root no celular do usuario.

Cada caso recebe PASS/FALHA/NAO EXECUTADO, horario e evidencia (tela + dados/log
pertinente). Nao coletar logcat irrestrito contendo dados de outros aplicativos.
Uma captura positiva no AVD nao substitui o emissor BLE e o aparelho fisicos.

### D4: assinatura e continuidade de versao

`ionic/android/app/build.gradle` so carrega a configuracao privada quando recebe
`-PecoAssinarRelease=true`; sem a flag, release nao usa certificado debug como
substituto. Faltando configuracao ou um dos quatro campos obrigatorios, recusa.
A revisao encontrou que `storeFile` relativo era resolvido contra
`ionic/android/app/`, embora as propriedades sejam compartilhadas com o modulo
nativo. Agora o relativo parte de `android/`, como no build nativo; caminho
absoluto continua absoluto. Nenhuma chave/senha foi aberta, criada ou trocada.

A verificacao de caminho usa nomes sinteticos, nao arquivos de chave. Isso nao
prova validade da chave oficial, alias, senha, certificado nem custodia. A
assinatura Ed25519 do anuncio de atualizacao e independente da assinatura APK.
O Release Builder/dono deve autorizar e executar a assinatura oficial em etapa
propria, sem senhas na linha de comando, chat ou logs detalhados.

Codigo 4 serve somente se a base oficial instalada tiver codigo menor que 4 e
certificado compativel. Nao presumir que a base oficial seja o debug 1.0.2/3.
Se ja houver um pacote oficial de codigo 4 ou maior, parar e planejar incremento
nos dois modulos e nos testes; nao usar downgrade nem substituir ativo publicado.

### D4: sequencia de build assinado para o responsavel

Esta sequencia e um roteiro, nao autorizacao para acessar a chave nem registro
de execucao. O responsavel deve primeiro confirmar a base oficial/certificado,
a continuidade do codigo 4 e a custodia da chave. Se a configuracao privada
apontar para unidade fora do escopo, parar e obter autorizacao especifica;
nao copiar a chave ou trocar seu caminho para contornar a restricao.

Em PowerShell, na raiz autorizada do Eco, com JDK 21 e SDK Android configurados:

```powershell
Set-Location D:\onedrive\dev\caracore-eco\ionic
npm ci
if ($LASTEXITCODE -ne 0) { throw 'Falhou a instalacao de dependencias' }
npm test
if ($LASTEXITCODE -ne 0) { throw 'Falharam os testes web' }
npm run cap:android:sync
if ($LASTEXITCODE -ne 0) { throw 'Falhou TypeScript, Vite ou sincronizacao' }
Set-Location android
.\gradlew.bat :app:testDebugUnitTest :app:lintRelease :app:assembleRelease -PecoAssinarRelease=true --console=plain
if ($LASTEXITCODE -ne 0) { throw 'Falhou validacao ou build assinado' }
```

O `npm ci` e para a bancada de release preparada, nao para apagar dependencias
no meio de outra tarefa. A flag so e usada nessa etapa autorizada; nao passar
senha/alias/chave em argumentos, variaveis expostas ou `--debug`/`--info`.
Nao usar `clean` para esconder erros. Com a flag, o destino esperado e
`ionic/android/app/build/outputs/apk/release/app-release.apk`; conferir sua
existencia e medir o arquivo real depois do ultimo build, nunca reaproveitar
checksum anterior. Executar `apksigner verify --verbose --print-certs`,
`zipalign -c -v 4` e `aapt dump badging` do SDK; registrar SHA-256/tamanho e
certificado publico, identidade/versao e ausencia de `application-debuggable`.
Release sem flag e sem assinatura nao e candidato distribuivel. Depois do
ensaio abaixo, a publicacao continua exigindo autorizacao propria.

### D4: roteiro de upgrade oficial sem apagar dados

1. Obter o APK anterior **publicamente distribuido e oficialmente assinado** e
   o candidato assinado pelo responsavel. Registrar origem, hash SHA-256 e
   checksum publicado do anterior. Nao chamar de oficial um arquivo debug do
   disco. Sem os dois artefatos, esta perna fica `NAO EXECUTADO`.
2. Para cada APK, executar as ferramentas do SDK, com caminhos absolutos locais:
   `apksigner.bat verify --verbose --print-certs "<APK>"` e
   `aapt.exe dump badging "<APK>"`. Exigir verificacao criptografica positiva,
   identidade `br.com.caracore.eco`, candidato `1.0.3`/4 e base com codigo menor.
   Comparar SHA-256 do **certificado publico**, nao apenas o hash do arquivo.
   Neste ensaio exige-se o mesmo certificado, sem introduzir rotacao de chave.
3. Reservar aparelho de teste sem instalacao debug conflitante. Se ja existir
   Eco com outro certificado ou dados reais, parar: nao desinstalar para fazer
   o upgrade passar. Na bancada limpa, instalar a base oficial e criar dados
   identificaveis pela interface: turno, zona, etiqueta, visita encerrada,
   escolhas de fonte/pausa e observacoes de cobertura. Usar dados recentes,
   dentro da retencao; registrar o que a versao antiga realmente oferece.
4. Medir a base antes: versao, certificado, telas, contagens e registros dos
   **dois bancos**, `caracore_eco.db` e `eco_cobertura.db`, inclusive esquema
   (`PRAGMA user_version`) e `PRAGMA integrity_check`. No codigo atual os destinos
   sao 1 e 3; medir a origem em vez de assumir que ambos ja estavam nessa versao.
   Se a versao antiga legitimamente nao criava um deles, registrar essa ausencia
   e validar sua criacao no candidato, sem inventar uma base anterior vazia.
5. Pausar a captura para a primeira perna, anotar a escolha e parar apenas o Eco
   (`adb -s "$SERIAL" shell am force-stop br.com.caracore.eco`). Guardar copia
   consistente dos dois bancos e arquivos WAL/SHM existentes, fora do repo.
   Nao copiar apenas o `.db` de um processo ainda escrevendo.
6. Executar `adb -s "$SERIAL" install -r "<APK_CANDIDATO_OFICIAL>"`.
   Nao usar `uninstall`, `pm clear`, `-d`, `-t`, assinatura debug ou alteracao de
   identidade para contornar recusa. Qualquer incompatibilidade bloqueia D4.
7. Antes da primeira abertura, repetir a coleta com o app parado: o conteudo
   anterior deve estar preservado. Abrir o candidato e conferir versao, estado
   da pausa, periodos e historico. Parar novamente e medir os dois bancos:
   integridade `ok`, esquemas esperados, cada registro anterior preservado ou
   transformado exatamente pela migracao prevista. Contagem total sozinha nao
   prova preservacao. Separar acrescimos normais do relogio e efeitos de retencao;
   toda exclusao/mutacao inesperada reprova, nao vira excecao generica.
8. Repetir em uma segunda bancada/snapshot da base oficial com leitura desejada
   ligada e sessao aberta, sem fazer downgrade da instalacao ja atualizada.
   Conferir retomada condicionada ao radio/permissoes e ausencia de duplicacao
   de sessao. Reabrir mais uma vez e verificar persistencia e ausencia de erro
   fatal. Exercitar tambem D3 no aparelho fisico.
9. Anexar hashes/certificados publicos, versoes, inventario antes/depois,
   diferencas explicadas, telas e resultado. Nao anexar chaves, senhas ou dados
   reais de clientes. D4 so fecha com as duas pernas e as provas completas.

**Limite de inspecao do APK oficial:** `allowBackup=false`, release sem debug e
nenhum exportador integral dos dois bancos na ponte React. Portanto `adb backup`
e `run-as` nao sao um roteiro valido para extrair esses dados de um celular
comum. A prova interna completa exige bancada dedicada previamente autorizada
com acesso de leitura (por exemplo, AVD `eco-rel-33` com imagem userdebug que
aceite `adb root`, sempre confirmando `adb -s <serial> emu avd name`). Se essa
bancada nao existir, registrar bloqueio da prova interna, nao tornar o APK
release depuravel nem alterar permissoes de arquivos para contornar.

Nessa bancada autorizada, com o app parado, `adb -s <serial> pull
/data/user/0/br.com.caracore.eco/databases <pasta-externa-da-etapa>` coleta o
conjunto; analisar copias com SQLite, guardar `user_version`, `integrity_check`,
esquema e linhas por chave primaria de cada tabela. Repetir antes, apos instalar
sem abrir e apos a primeira abertura. AVD prova atualizacao/dados, nao radio
fisico; no celular comum a verificacao visual e complementar e nao autoriza
alegar que todas as linhas dos bancos foram comparadas.

### Provas locais desta preparacao

Medicao do lote sobre `f714969`, sem commit: fontes de codigo/teste/build
congeladas antes da execucao e 11/11 hashes reconferidos depois. Este registro e
os roteiros sao documentacao; nao mudam o APK medido.

| Verificacao | Resultado medido |
| --- | --- |
| i18n e `LocalizedLabel` | 20 testes, zero falhas |
| TypeScript, Vite e sincronizacao Capacitor | Passaram; aviso de tamanho do bundle permanece em D5 |
| JVM do Android React | 441 testes, zero falhas/erros/pulos, 31 classes |
| JVM do Android nativo | 440 testes, zero falhas/erros/pulos, 30 classes |
| Intersecao das duas suites JVM | Os mesmos 440 pares classe/metodo; o adicional React e `ExampleUnitTest.addition_isCorrect`, nao sao 881 casos distintos |
| Android Lint | Zero erros; 105 avisos no React e 91 no nativo |
| Compilacao | APKs debug dos dois modulos e APK de instrumentacao gerados |
| Instrumentacao no `eco-rel-33`, API 33 | 11/11 passaram, sem pulos, em 108,681 s; retomada sem permissao tambem passou isoladamente em 24,390 s |
| Assets embarcados no APK React | 10/10 arquivos iguais aos de `ionic/dist/` |
| Configuracao D4 sem chave | Caminhos relativo/absoluto conferidos com valores sinteticos; caminho relativo antigo diverge; release sem flag nao assina |
| Navegador real, fora do Android | Aviso pt-BR legivel, selecao de mes funcional, controles nativos indisponiveis sem simulacao; zero erros/avisos de console e zero fetch/XHR |

As duas novas guardas de politica foram executadas antes da correcao e falharam
com `expected PARAR but was NADA`; depois passaram. O caso de inicio tardio do
servico tambem falhou no APK anterior preservado, antes de testar o corrigido.

A primeira rodada instrumentada terminou 10/11: o caso de retomada sem permissao
expirou e falhou tambem isoladamente. A captura posterior mostrou `System UI
isn't responding`, e `dumpsys window` confirmou o foco na janela de ANR de
`com.android.systemui`; a tela estava acordada, nao suspensa. Essa evidencia de
interferencia da bancada foi preservada, sem apagar os resultados vermelhos.
Depois de encerrar a sessao descartavel e abrir outra do mesmo `eco-rel-33`,
o mesmo APK/teste passou isoladamente e na suite completa, sem mudar fonte,
prazo ou assercoes. Antes/depois da repeticao nao havia janela de ANR com foco.
Os pacotes de ensaio foram removidos, sua ausencia conferida e o AVD encerrado;
nenhum comando foi dirigido ao `emulator-5556`.

Provas externas ao repositorio: `%TEMP%/eco-d3-d4-103/`, incluindo
`validacao-final.log` (builds verdes e primeira instrumentacao vermelha),
`instrumentados-corrigidos.log`, `retomada-isolada.log`, `tela-apos-falha.png`,
`janela-apos-falha.txt`, `retomada-repeticao.log`, `instrumentados-repeticao.log`,
`placar-final.json`, `fontes-finais.json`, `assinatura-debug.txt`,
`identidade-apk.txt` e `cleanup-repeticao.log`.

APK React medido: `br.com.caracore.eco`, `1.0.3`/4, minSdk 24, targetSdk 35,
4.523.811 bytes, SHA-256
`8bc8617430194950602a472fd0fae4579475a34aa07be087fbe82a5870c45809`.
A assinatura v2 foi verificada, mas e **Android Debug**, nao oficial; certificado
publico SHA-256 `27ffb6664017d07399ad6d3ae4f5d61ba1c69b26ac84c3dd43f2769150c97c90`.
D3 fisico e D4 oficial continuam abertos. D5 ficou fora daquela preparacao;
o lote seguinte, descrito abaixo, mede e otimiza o bundle.

## D5: bundle e validacao conjunta em 07/12/2026

### Escopo e escolha

Mantida a base `master` em `f714969` e todo o lote local D3/D4. A nova alteracao
de produto fica em `vite.config.ts`: somente os pontos de entrada
`@ionic/core/components/ion-*.js` podem ser descartados quando nenhum export e
utilizado. Seus proxies preparam classes/prototipos; os wrappers utilizados
registram explicitamente os elementos (por definidor ou diretamente pela classe).
A premissa vale para este app somente cliente, sem SSR nem tags Ionic manuais
que dependam de import lateral; nao se afirma ausencia universal de efeitos
nesses modulos. A regra nao se estende ao runtime compartilhado `p-*.js`, CSS,
Capacitor, i18n ou demais dependencias.
Versoes conferidas: Ionic React/Core 8.8.21 e Vite 6.4.6 do lockfile existente;
nenhuma dependencia foi adicionada, removida ou atualizada.

O grafo anterior retinha calendario, inputs, textarea, select e range que o Eco
nao usa. A remocao pelo empacotador reduz codigo de verdade: nao aumenta o
limite de aviso, nao fatia artificialmente todo o fornecedor, nao substitui
Ionic por uma implementacao caseira e nao atrasa o relatorio com `lazy` sem
necessidade. A montagem `root -> IonApp -> App`, providers, estilos, seletores,
ponte, polling e canal permanecem. Os imports dinamicos internos do Ionic
continuam sendo emitidos e precisam estar presentes no APK para uso offline.

Foram acrescentadas tres guardas de build em `tests/bundle.test.mjs`: entrada
ate 500.000 bytes e soma JavaScript ate 550.000, ausencia de cinco componentes
sem uso, presenca de entrada/Ionic/i18n/ponte. As duas primeiras reprovaram na
configuracao anterior; a terceira ja passava. O teste instrumentado existente
tambem confere a montagem real e os onze elementos Ionic usados, sem substituir
`customElements` nem a ponte. Mudanca futura de versao Ionic exige repetir essas
provas e revisar a premissa da regra, nao apenas subir o teto do teste.

### Tamanho dos arquivos de producao

Bytes medidos no disco depois do ultimo passo do Vite; kB abaixo e decimal.
`renderedLength` por modulo serve para localizar peso antes da minificacao, nao
para somar diretamente com o tamanho final. O gzip e comparacao de compressao,
nao promessa de trafego ou memoria do WebView, que le assets locais do APK.

| Medida | Antes D5 | Depois D5 |
| --- | ---: | ---: |
| JS principal | 1.052.338 B | 417.224 B |
| Gzip do principal | 239.431 B | 121.748 B |
| Soma de todos os JS | 1.073.241 B | 445.123 B |
| Arquivos JS | 8 | 9 |
| CSS | 40.830 B | 40.830 B |
| Aviso Vite acima de 500 kB | Presente | Ausente, limite original mantido |

Reducao: 60,35% no principal e 58,53% na soma JavaScript. Nao e uma medicao de
melhora de tempo de abertura ou memoria. ReactDOM e o runtime Ionic continuam
entre os maiores itens; nao foram retirados componentes necessarios para buscar
um numero menor.

| Chunk depois D5 | Bytes | Gzip |
| --- | ---: | ---: |
| `index-BlyWzHVz.js` | 417.224 | 121.748 |
| `p-BXR3hJaT-DrzU-rgY.js` | 10.451 | 3.065 |
| `p-CRcc_AVn-D3yzgNf8.js` | 6.674 | 2.717 |
| `p-DlwWvSZ--DuJJV6Lx.js` | 5.175 | 2.293 |
| `p-LIYB2NaM-aIi8FtCX.js` | 1.623 | 829 |
| `p-D6Ynv7Xh-Cx9Lvyqr.js` | 1.257 | 644 |
| `p-DZmhtKIM-ZFKhytVv.js` | 1.017 | 561 |
| `p-BmVRXR1y-DJT2PskO.js` | 996 | 513 |
| `p-du4WR5yd-DNxmrsK_.js` | 706 | 453 |

### D5: verificacao no navegador e correcao do comando de bancada

O servidor de desenvolvimento e as duas producoes (antes/depois) foram abertos
no navegador real. Na comparacao, os sete elementos medidos mantiveram as mesmas
dimensoes; a montagem, os onze elementos Ionic usados e o efeito de toque dos
botoes continuaram registrados. O CSS ficou byte-identico. Selecao de mes/semana
por clique e teclado e rolagem ate Atualizacoes funcionaram; fora do Android,
os controles nativos permaneceram indisponiveis, sem simulacao de dados ou
ponte. Ao final: zero erros/avisos de console e zero requisicoes fetch/XHR.

A primeira invocacao Android usou tarefas sem o prefixo `:app:` e incluiu a
instrumentacao do modulo auxiliar gerado `capacitor-cordova-android-plugins`.
Ela falhou em `checkDebugAndroidTestDuplicateClasses` por misturar Kotlin
stdlib 1.8.22 com jdk7/jdk8 1.6.21. O comando composto continuou ate o modulo
nativo e terminou com codigo zero; a conferencia por data rejeitou o XML e o APK
React antigos. Portanto esse primeiro log nao comprova o lote D5, apesar do
codigo final zero. O conflito auxiliar ficou registrado, sem mudar dependencias
para encobri-lo. O roteiro passou a nomear as quatro tarefas do aplicativo
`:app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest`
e a exigir codigo zero em cada etapa antes de prosseguir; o modulo nativo tem
invocacao propria. O resultado da repeticao deve ser lido no registro abaixo.

### D5: roteiro de abertura e memoria no aparelho

Usar o mesmo aparelho dedicado autorizado da D3, com serial conferido, mesma
versao Android/WebView, orientacao, brilho, bateria/temperatura, permissoes e
massa de dados. Guardar modelo, hashes dos APKs e configuracoes; nao comparar
nativo antigo contra React novo como se toda diferenca viesse do bundle.
Para isolar D5, usar os dois APKs de bancada React 1.0.3/4, antes/depois somente
do empacotamento, com o mesmo certificado debug e dados sinteticos equivalentes.
Isso nao substitui a perna oficial D4 e nao autoriza redistribuir codigo 4 em
dois pacotes de release. Em aparelho com instalacao oficial/dados reais, parar.

1. Preparar uma copia restauravel dos dois bancos para cada perna; instalar
   cada APK com `install -r`, sem `pm clear`, sem desinstalar e sem downgrade.
   Confirmar hash do arquivo, certificado, versao e dados antes de cronometrar.
2. Fazer dez aberturas frias de processo por APK: parar somente Eco com
   `adb -s "$SERIAL" shell am force-stop br.com.caracore.eco`; confirmar ausencia
   do PID anterior; executar `adb -s "$SERIAL" shell am start -W -n
   br.com.caracore.eco/.MainActivity`. Guardar `ThisTime`, `TotalTime` e `WaitTime`.
   Esses tempos sao da Activity, nao comprovam relatorio React pronto.
3. Medir separadamente, com gravacao de tela ou trace autorizado no aparelho,
   o intervalo do toque de abertura ate titulo/controles visiveis e utilizaveis
   e ate a resposta nativa real. Registrar criterio e escala do video; nao usar
   o timeout do teste automatizado como tempo de abertura. Sem esse instrumento,
   marcar o tempo da interface como NAO MEDIDO.
4. Fazer dez retornos quentes por APK, saindo pela tela inicial e reabrindo
   sem matar processo; comprovar que o PID foi mantido. Alternar a ordem das
   pernas em bancadas equivalentes, sem build pesado concorrente nem mudar
   economia de bateria entre medicoes. Apresentar cada amostra, mediana e faixa;
   nao escolher somente a melhor corrida.
5. Aos 30 s e aos 5 min do mesmo roteiro (Hoje/semana/mes, atualizar, pausar,
   retomar), guardar `adb -s "$SERIAL" shell dumpsys meminfo br.com.caracore.eco`:
   TOTAL PSS/RSS e heaps nativo/Java. Confirmar os PIDs/processos WebView ligados
   ao Eco e medir cada um por PID quando permitido; nao somar renderizadores de
   outros apps. Se o SO nao permitir atribuir o renderizador, declarar essa
   parcela ausente. Medir tambem apos dez ciclos de periodo/pausa/retomada.
6. Repetir com emissor BLE real conforme D3 e com massa historica identica;
   nao equiparar heap JavaScript, PSS e tamanho comprimido do APK. Se houver
   tela branca, componente indefinido, erro de chunk ou perda de dados, reprovar
   antes de discutir velocidade. Qualquer diferenca de memoria/tempo so e
   alegada depois da medicao; resultados inconclusivos permanecem registrados.
7. Guardar provas fora do repo e restaurar apenas os ajustes da bancada.
   Antes de 30/12/2026, concluir tambem os 12 casos D3 e as duas pernas D4 com
   artefatos oficiais. A data e alvo de release, nao uma aprovacao automatica.

### D5: placar da repeticao validada

Fontes de codigo/teste/build: 13/13 hashes iguais ao congelamento anterior ao
build. XML de testes, relatorios Lint e os dois APKs React foram conferidos com
data posterior ao congelamento, sem aproveitar arquivos do build interrompido.
A documentacao foi atualizada depois e nao integra o hash do APK.

| Verificacao | Resultado atual medido |
| --- | --- |
| Testes web | 23/23, zero falhas/pulos: 20 i18n/Label e 3 guardas do bundle |
| TypeScript + Vite + sync Capacitor | Passaram; sem aviso de chunk acima de 500 kB |
| JVM React/Android | 441/441 em 31 classes, zero falhas/erros/pulos |
| JVM nativo | 440/440 em 30 classes, zero falhas/erros/pulos |
| Casos compartilhados | 440 pares classe/metodo; so `ExampleUnitTest.addition_isCorrect` e exclusivo do modulo React |
| Android Lint debug | Zero erros; 105 avisos no React e 91 no nativo, nao eliminados neste lote |
| Builds Android | Dois `BUILD SUCCESSFUL`; APKs debug e instrumentacao do app gerados |
| Instrumentacao no `eco-rel-33`, API 33 | 11/11, zero falhas/pulos, em 89,303 s; montagem e elementos Ionic conferidos no WebView real |
| Etapas do executor | Tres `EXITCODE=0`, nenhum `BUILD FAILED` na repeticao |
| Assets de producao no APK | 11/11 byte-identicos ao `dist` e ao bundle otimizado testado no navegador; sem chunks antigos |
| Arquivos adicionais do Capacitor | `cordova.js` e `cordova_plugins.js` existem, ambos vazios e iguais a saida do sync |
| Configuracao D4 sintetica | Relativo/absoluto corretos; relativo anterior diverge; sem flag nao configura assinatura release; nenhuma chave lida |

APK React D5: **4.375.824 bytes**, SHA-256
`fe127b78fc5ed5ae0ec3250f8d589385460dc5a036b8edc60acf9d526e53a71d`.
O manifesto embarcado confirma `br.com.caracore.eco`, `1.0.3`/4, minSdk 24 e
targetSdk 35. A verificacao criptografica v2 passou com certificado **Android
Debug**, SHA-256 `27ffb6664017d07399ad6d3ae4f5d61ba1c69b26ac84c3dd43f2769150c97c90`.
Os dois APKs foram preservados fora do repo em `%TEMP%/eco-d5-103/`:
`d3-d4-antes-d5.apk` (4.523.811 bytes, hash registrado acima) e `d5-depois.apk`
(4.375.824 bytes, hash conferido depois da copia). A reducao do pacote nao prova
menor memoria ou abertura mais rapida.

Provas desta rodada: `%TEMP%/eco-d5-103/`, especialmente `antes-bundle.json`,
`depois-bundle.json`, `guardas-antes.log`, `validacao-final.log` (tentativa
interrompida), `validacao-repeticao.log` (tres etapas verdes), `placar-final.json`,
`fontes-finais.json`, `assinatura-debug.txt`, `identidade-apk.txt`,
`browser-scroll.json` e `browser-producao.png`. A conferencia dos assets tambem
identificou os dois arquivos vazios gerados pelo Capacitor; eles foram medidos
separadamente, nao contados como JavaScript retirado nem ignorados genericamente.

Na bancada descartavel tambem houve interacao por toque real, alem da suite
automatizada: a fonte Bluetooth foi escolhida na lista nativa, Iniciar abriu os
dois dialogos reais do Android (localizacao e dispositivos proximos), as duas
recusas foram confirmadas e o Eco exibiu, em pt-BR, `Permissoes de Bluetooth ou
localizacao recusadas. Toque em iniciar para tentar novamente.`, permanecendo
parado com o controle disponivel. Capturas `avd-inicio.png`,
`avd-recusa-final.png` e `janela-apos-toques.txt`. Isso cobre a recusa inicial
em emulador; nao substitui radio fisico, revogacao em curso, segundo plano nem
morte de processo reais.


## Lote de 08/12/2026: ordem do tema, empacotador canonico e numeros medidos

Base `d08194d`. Rodada pedida sobre os achados D1 a D5 do laudo independente de
06/12/2026 (`ferramentas/out/eco-validator-20261206/LAUDO-eco-validator-20261206.md`).
Houve build, teste e medicao de pacote. Nenhuma chave oficial foi aberta, nenhum
release assinado foi gerado, nenhuma etiqueta ou publicacao.

### D1: as folhas do tema passaram depois das folhas do Ionic

Ate aqui `src/main.tsx` importava `theme/variables.css` e `theme/layout.css`
**antes** das sete folhas de `@ionic/react/css/*`. O Vite escreve o CSS no sentido
do grafo de importacoes, entao as folhas do Eco ficavam antes das do Ionic no
mesmo seletor `:root` e o azul do framework vencia. A ordem foi invertida em
`ionic/src/main.tsx:18-19`.

O efeito se mede no CSS gerado, nao no `index.html`: o bundle carrega **uma**
unica folha (`dist/assets/index-CFzK-M5p.css`, 40.830 B), e nela:

| Ocorrencia de `--ion-color-primary` | Deslocamento no arquivo | Valor |
| --- | ---: | --- |
| primeira | 6 | `#0054e9` (padrao do Ionic) |
| segunda | 34.985 | `#104050` (tema do Eco) |

Mesmo seletor, mesma especificidade: a ultima declaracao e a que o navegador
aplica, entao o verde-petroleo do Eco passa a vigorar. O `index.html` continua
com 535 bytes dentro do APK; o que muda la dentro e o nome do arquivo
referenciado.

### D2: tamanho real do bundle e APK efetivo no disco

Medidos depois do ultimo `npm run build` (08/12/2026, 11:05:22Z) e do
`npx cap sync android`:

| Item | Valor medido |
| --- | --- |
| `ionic/dist/` | 486.488 B em 11 arquivos |
| JS principal | `assets/index-DtEpJEf1.js`, 417.224 B |
| CSS | `assets/index-CFzK-M5p.css`, 40.830 B |
| Conteudo de `assets/public/` no APK | 13 arquivos: os 11 do `dist/` + `cordova.js` + `cordova_plugins.js` |

Pacotes efetivamente em disco nesta maquina, com a versao lida no proprio APK
(`aapt2 dump badging`, build-tools 35.0.0):

| Pacote | Versao no manifesto | Bytes | SHA-256 |
| --- | --- | ---: | --- |
| `ionic/android/app/build/outputs/apk/debug/app-debug.apk` | `1.0.3` / codigo 4 | 4.376.334 | `44333e9418a0c47b511915e65a9b82e04cbfaf4b81b5fd1f927a324c9362cc82` |
| `android/build/outputs/apk/debug/caracore-eco-debug.apk` | `1.0.2` / codigo 3 | 328.527 | `32eff35b2ecf42c4ad439d6bd6eae31ae58277bb4c856e40f075ab09b0ee8067` |

Contra o `APK React D5` registrado acima (4.375.824 B, `fe127b78...`): os dois
pacotes tem 455 entradas e 19 delas diferem - os 9 JS e o CSS renomeados pelo
hash novo, mais o `index.html` que aponta para eles. Nenhum arquivo web mudou de
tamanho descompactado; os 510 bytes a mais sao de compressao, nao de codigo.
Os tres hashes de APK das secoes anteriores (`fcb54364...`, `8bc86174...`,
`fe127b78...`) continuam validos para os builds que descrevem e passam a ser
historico; o arquivo em disco agora e o `44333e94...`.

Assinatura medida com `apksigner verify --verbose --print-certs` nos dois APKs de
debug: `Verifies`, v1 (JAR) `false`, v2 `true`, certificado `C=US, O=Android,
CN=Android Debug`. O `assembleDebug` do modulo React rodou com
`-PecoAssinarRelease=true` (a configuracao privada existe nesta maquina) e isso
**nao** altera o pacote de debug: a configuracao de assinatura esta presa ao
`buildType release`, como nas secoes anteriores. Nenhuma chave oficial foi
lida, criada ou trocada, e nenhum `app-release.apk` novo foi gerado.

### D3: quem empacota a 1.0.3

| Pacote / arquivo | `versionName` | `versionCode` | Estado |
| --- | --- | ---: | --- |
| `dist/caracore-eco-1.0.0.apk` | 1.0.0 | 1 | publicado |
| `dist/caracore-eco-1.0.1.apk` | 1.0.1 | 2 | publicado, versao anterior (`v1.0.1`) |
| `dist/caracore-eco-1.0.3.apk` | 1.0.3 | 4 | publicado, Latest (`v1.0.3`, 08/12/2026) |
| `android/build/outputs/apk/release/caracore-eco-release.apk` | 1.0.2 | 3 | assinado, so no disco |
| `android/build.gradle` (modulo legado) | 1.0.2 | 3 | igual ao pacote 1.0.2 |
| `ionic/android/app/build.gradle` (canonico) | 1.0.3 | 4 | APK medido acima |
| proximo codigo livre | - | 5 | - |

**Publicado em 09/12/2026 (retrato novo; a tabela acima e o estado de 08/12):**
`dist/caracore-eco-1.0.4.apk` tem 3.411.536 bytes, SHA-256 `ddc487c0…0b4c3`,
`versionCode 5`, e e o `Latest` da release `v1.0.4`; a 1.0.3 passa a versao
anterior. Ver `BUILD.md` 10.24.

**Publicado em 09/12/2026 (retrato seguinte):** `dist/caracore-eco-1.0.5.apk` tem 3.413.956 bytes, SHA-256 `eda0e7db…8b4a46c`, `versionCode 6`, e e o `Latest` da release `v1.0.5`; a 1.0.4 passa a versao anterior. A camada web embarcada segue a da Rodada 12 (`index-CaB4XmUD.js`, 421,85 kB). Ver `BUILD.md` 10.26.

**Publicado em 09/12/2026 (retrato seguinte):** `dist/caracore-eco-1.0.6.apk` tem
3.417.188 bytes, SHA-256 `57a04d27...992c6b03`, `versionCode 7`, e passou a ser o
`Latest` da release `v1.0.6`; a 1.0.5 passa a versao anterior. A camada web
embarcada e a da Rodada 13 (`index-DcUIbASP.js`, 423.421 bytes, com
`MOTOR_SEM_AMOSTRA`). O canal `latest.json` segue 404 nesta rodada, com o payload
pronto fora do git. Ver `BUILD.md` 10.34.

Em `d08194d` os **dois** modulos declaravam codigo 4. O modulo legado voltou a
3/`1.0.2` (o numero do pacote assinado em 05/12) e o React ficou como dono do
4/`1.0.3`. Nenhum codigo publicado foi reusado (1, 2 e 3 pertencem a 1.0.0,
1.0.1 e 1.0.2) e os dois modulos voltaram a ter codigos diferentes, que e o que
impede um pacote de substituir o outro no mesmo `applicationId`.

A procura por versao escrita em tela nao achou literal neste repositorio: o
arquivo `ionic/app/src/pages/SettingsPage.tsx` citado no laudo de 06/12 **nao
existe** na arvore. Corrigido em 08/12: `grep -rn "1\.0\." ionic/src` devolve
**zero** linhas na arvore de `cf9bbd8`. A redacao anterior citava as linhas 70
e 75 de `src/i18n/native.ts` como se fossem o resultado dessa busca. As duas
linhas existem e sao de fato as expressoes que interpretam o texto de versao
que chega do canal pela ponte, mas nenhuma delas contem `1.0.`, entao a busca
nao as encontra. A conclusao do paragrafo segue de pe, e mais forte com zero
ocorrencias: nao ha numero de versao fixado em tela. A versao que o aparelho
mostra vem do pacote: `FonteDeVersaoDoAparelho.java:87` devolve
`informacao.versionName` lido do `PackageInfo`.

### D5: o que a 1.0.1 publicada realmente contem

A prova nao e leitura de codigo: e procura do nome do arquivo dentro do
`classes.dex` de cada pacote.

| Pacote | `caracore_eco.db` | `eco_cobertura.db` | classe `BancoSessoesCobertura` |
| --- | --- | --- | --- |
| 1.0.0 publicado | sim | nao | nao |
| 1.0.1 publicada | sim | nao | nao |
| 1.0.2 assinada (disco) | sim | sim | sim |
| 1.0.3 React (disco, debug) | sim | sim | sim |
| 1.0.3 publicada (Latest, `v1.0.3`) | sim | sim | sim |

Quem tem a 1.0.1 instalada tem **um** banco: `caracore_eco.db`, esquema v1
(`EsquemaBanco.java:39` e `:42`, `EcoBanco.java:52,55`). O arquivo
`eco_cobertura.db` nasce com o codigo que declara `BancoSessoesCobertura`
(`VERSAO = 3`, `BancoSessoesCobertura.java:18,21` ate 07/12/2026; `VERSAO = 4` em
`:19,22` desde 08/12/2026, BUILD.md 10.21) na primeira abertura do
pacote que o contem, e o esquema da operacao nao subiu com a versao. As
expectativas de "dois bancos" valem para a 1.0.2 e para a 1.0.3, nao para a
1.0.1.

A ultima linha da tabela e de 08/12 e foi medida no pacote publicado, nao
deduzida: `dist/caracore-eco-1.0.3.apk` tem 3.388.829 bytes, SHA-256
`12608f4bc73e2346040c5b07ec799145ea8fcfa27969fd98512c18256f03c9f4` e os tres
nomes acima aparecem dentro dos `classes.dex` dele (7.292.196 bytes de dex
somados).

**Metodo real desta conclusao.** Comparacao dos APKs no disco (entradas,
tamanhos, dex), leitura do fonte atual e os ensaios ja escritos nesta pagina
(secoes D4 e D5). **Nao** houve execucao de upgrade 1.0.1->1.0.3 com chave
oficial. No AVD `eco-rel-33` a instalacao com `adb install -r` foi recusada -
`INSTALL_FAILED_UPDATE_INCOMPATIBLE`, `Failed to finalize session`,
`versionsCode ... signatures do not match` - porque a base instalada era
assinada com a chave oficial e o candidato com a de debug: a recusa prova a
identidade dos certificados, nao o caminho de upgrade. Uma escuta na porta
18101 apareceu durante as medicoes e nao pertencia a este repositorio: nao ha
lancador desktop no repo (`tools/desktop-launcher.mjs` nao existe) e, quando o
processo foi consultado, ja tinha encerrado. A perna oficial do upgrade continua
pendida e mora no roteiro D4 desta pagina.

### Testes reexecutados nesta rodada

| Instrumento | Resultado medido |
| --- | --- |
| `npm test` (web) | 23 casos, zero falhas, zero pulos |
| `testDebugUnitTest` no modulo React/Android | 441 testes em 31 classes, zero falhas/erros/pulos, executado sem cache (`--no-build-cache --rerun-tasks`) |
| `testDebugUnitTest` no modulo nativo | 440 testes em 30 classes, zero falhas/erros/pulos, mesma execucao sem cache |
| `assembleDebug` dos dois modulos | `BUILD SUCCESSFUL`; os dois APKs medidos acima |

### O que ficou aberto

- A perna oficial do D4 (mesmo certificado, `install -r` sem limpar dados,
  contagem linha a linha dos dois bancos) segue `NAO EXECUTADO`.
- A matriz de telas e escala de fonte nao foi reaberta no navegador depois da
  troca de ordem das folhas: a mudanca e de cascata (`#104050` vigora), nao de
  layout; o registro das rodadas anteriores segue valendo.
- A vitrine nao esta mais na 1.0.1: em 08/12 a ficha aponta para a **1.0.3**
  (`versionCode 4`, 3.388.829 bytes, SHA-256
  `12608f4bc73e2346040c5b07ec799145ea8fcfa27969fd98512c18256f03c9f4`), com a
  1.0.1 listada como versao anterior e o aviso da proxima versao em 30/12/2026.
  Medido sem alterar nada: a release publica `v1.0.3` nao e rascunho e o asset
  traz esse digest; `https://download.caracore.com.br/eco/` devolve 200 com o
  mesmo `Content-Length` do `.apk`; e a ficha deste repo (`docs/index.html`)
  subiu no commit `9dcaa4b`. A pagina da loja e superficie do Release Builder:
  lida para conferir, nao alterada nesta rodada.
