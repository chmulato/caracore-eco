# Base Ionic Android

Este frontend inicial usa Ionic React, Vite e Capacitor. Ele fica isolado em
`ionic/` e declara somente `@capacitor/android`; nao ha dependencia, script ou
plataforma iOS. A tela atual e uma estrutura visual, sem leitura de radios ou
dados de negocio ligados.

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
   verificam o projeto Android.

O build web e o Android de depuracao passaram; o projeto Capacitor inclui apenas
um teste unitario de exemplo. A compilacao nao executou o app em dispositivo ou
emulador, nao certifica adaptacao visual e nao produz um APK de release. O lint
Android ainda reporta avisos do template; o build web alerta que o bundle
principal excede 500 kB. Antes de certificar a interface, validar em telas
compactas, medias e tablet, retrato/paisagem, escala de fonte e versoes de
System WebView.
