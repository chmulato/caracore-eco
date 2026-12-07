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
mas nao a lista de clientes da loja: para contagem e permanencia Wi-Fi e
necessaria uma implementacao autorizada de `FonteClientesWifi`, ainda nao
configurada.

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
O `applicationId` continua `br.com.caracore.eco`; atualizar sem perder dados
exige o mesmo certificado da instalacao anterior. A configuracao de assinatura
nao mudou. Esta versao em desenvolvimento nao representa uma release publicada.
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
criptografica nao foi relaxada. O bundle web continua acima de 500 kB.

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
