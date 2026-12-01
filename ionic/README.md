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

O modulo Android esta configurado como versao `1.0.2` (`versionCode 3`), acima
da versao publicada `1.0.1`. Para gerar um APK release assinado, a configuracao
local de assinatura deve estar disponivel e a tarefa deve ser solicitada
explicitamente:

```powershell
cd ionic\android
.\gradlew.bat assembleRelease -PecoAssinarRelease=true
```

O Gradle gera o APK em `app\build\outputs\apk\release\`. A compilacao nao
publica o arquivo; antes da homologacao, conferir assinatura, certificado,
versao, SHA-256 e instalacao/atualizacao em aparelho.

Validar em dispositivo as permissoes Bluetooth, coleta em primeiro plano,
persistencia e leitura dos relatorios; nenhum aparelho/emulador foi usado nesta
etapa. A compilacao nao certifica adaptacao visual nem substitui a validacao de
instalacao, atualizacao e assinatura do pacote de release.
O build web alerta que o bundle principal excede 500 kB e o lint ainda reporta
avisos; antes da entrega, validar telas compactas, medias e tablet, retrato e
paisagem, escala de fonte, bateria, segundo plano e versoes de System WebView.
