@echo off
REM SPDX-License-Identifier: GPL-2.0-only
REM Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

setlocal EnableExtensions EnableDelayedExpansion
rem A prova le "docs/index.html", "dist/README.md" e "dist" por caminho relativo: a raiz do
rem repositorio e fixada aqui, e nao presumida do diretorio de onde a janela foi aberta.
cd /d "%~dp0.."
rem ============================================================================================
rem  CaraCore Eco - prova do canal de atualizacao (manifesto assinado + pacote + instalacao)
rem
rem  O que isto faz, em linguagem de loja: monta um anuncio de versao nova como o
rem  gateway da casa monta, assina com uma chave que e gerada agora e jogada fora
rem  no fim, e confere se o programa do celular aceita somente o que esta certo.
rem  Depois escreve um pacote de mentira na pasta privada, troca um byte dentro
rem  dele e mostra que o arquivo e apagado antes de virar opcao de instalar.
rem  Se alguma promessa for quebrada, a linha sai com FALHA e este arquivo volta
rem  com codigo 1.
rem
rem  O que isto NAO prova:
rem    - nada de rede: quem busca o manifesto em api.caracore.com.br e o
rem      ClienteDeCanal (android/.../atualizacao/), e a cartilha JUnit dele roda
rem      contra um servidor em 127.0.0.1; aqui o corpo do canal e montado na
rem      maquina e nao abre soquete nenhum;
rem    - nada de chave da casa: o par Ed25519 desta prova e descartavel, gerado
rem      na pasta temporaria e apagado no fim. Desde 05/12/2026 a arvore traz a
rem      publica oficial da casa colada em ChaveDoCanal, e a privada
rem      correspondente nao existe neste repositorio nem nesta maquina. Os
rem      estados que a arvore nao tem mais -- linha zerada, texto colado errado,
rem      base64 que nao e uma chave -- rodam contra copias do arquivo da chave
rem      feitas ali mesmo na pasta temporaria: o repositorio nao e tocado, e uma
rem      das assercoes rele o arquivo real para conferir que a linha traz a
rem      publica oficial;
rem    - nada de instalacao de verdade: a tela do instalador e do Android, e a
rem      troca de certificado com o app ja instalado so pode ser conferida num
rem      aparelho;
rem    - nada de aparencia de tela. A sessao 11 confere texto do cartao do
rem      aplicativo contra o texto da vitrine publicada; ela nao abre navegador,
rem      nao mede pixel e nao roda nenhuma View.
rem    - nada de aparelho fisico na ponte Android. O passo extra confere
rem      comportamento de aparelho\FonteDeVersaoDoAparelho e
rem      aparelho\ConferenciaDoCanal numa JVM, com dubles de API escritos em
rem      ferramentas\ponte\android\; ele nao roda View, nao sobe emulador e nao
rem      mede sinal.
rem
rem  COMO USAR
rem    1. De dois cliques em "validar-canal-atualizacao.bat", ou na janela preta:
rem         cd /d D:\onedrive\dev\caracore-eco
rem         ferramentas\validar-canal-atualizacao.bat
rem    2. Precisa de um JDK 15 ou mais novo no PATH (e ele que tem o Ed25519 da
rem      prova). Sem javac, ou sem Ed25519, a janela avisa e volta com codigo 2.
rem    3. "PORTAO VERDE" no fim = aprovado. "PORTAO VERMELHO" = tem linha com
rem      FALHA acima; nada de canal aberto, etiqueta ou release enquanto isso
rem      estiver aqui.
rem    4. Os arquivos de prova vao para uma pasta temporaria da maquina e sao
rem      apagados no fim. Nenhum dado da loja e tocado aqui.
rem    5. O passo "aparelho" so compila: sem android.jar na maquina a saida e
rem      [pulou], e isso nao e falha nem aprovacao. Com android.jar, o mesmo passo
rem      roda tambem a prova da ponte Android (ponte\ProvaPonteAndroid.java +
rem      os dubles de ponte\android\), que e onde aparelho\FonteDeVersaoDoAparelho
rem      e aparelho\ConferenciaDoCanal deixam de ser so codigo que compila.
rem ============================================================================================

set "RAIZ=%~dp0.."
set "SRC=%RAIZ%\android\src\main\java"
set "DOMINIO=%SRC%\br\com\caracore\eco\dominio"
set "DADOS=%SRC%\br\com\caracore\eco\dados"
set "CANAL=%SRC%\br\com\caracore\eco\atualizacao"
set "COMUM=%SRC%\br\com\caracore\eco\comum"
set "APARELHO=%SRC%\br\com\caracore\eco\aparelho"
set "OUT=%RAIZ%\out\canal"
rem O caminho da lista de arquivos do celular e definido aqui, fora de qualquer
rem bloco ( ): dentro do bloco o cmd expande %VAR% na hora de ler o bloco todo,
rem e o set ainda nao teria acontecido.
set "LISTA2=%OUT%\aparelho.txt"
set "LISTA3=%OUT%\ponte.txt"

where javac >nul 2>nul
if errorlevel 1 (
    echo [FALHA] nao encontrei o javac. Instale o JDK 17 ou aponte o PATH para ele.
    exit /b 2
)

if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%"

echo.
echo [1/3] compilando dominio, camada de dados, canal de atualizacao, convite da casa e as provas
set "LISTA=%OUT%\fontes.txt"
for /f "delims=" %%f in ('dir /b /s "%DOMINIO%\*.java"') do (
    set "P=%%f"
    echo !P:\=/!>> "%LISTA%"
)
for /f "delims=" %%f in ('dir /b /s "%DADOS%\*.java"') do (
    set "P=%%f"
    echo !P:\=/!>> "%LISTA%"
)
for /f "delims=" %%f in ('dir /b /s "%CANAL%\*.java"') do (
    set "P=%%f"
    echo !P:\=/!>> "%LISTA%"
)
for /f "delims=" %%f in ('dir /b /s "%COMUM%\*.java"') do (
    set "P=%%f"
    echo !P:\=/!>> "%LISTA%"
)
for /f "delims=" %%f in ('dir /b "%~dp0*.java"') do (
    set "P=%~dp0%%f"
    echo !P:\=/!>> "%LISTA%"
)
javac --release 8 -encoding UTF-8 -Xlint:-options -d "%OUT%" @"%LISTA%"
if errorlevel 1 (
    echo [FALHA] nao compilou. Corrija o Java antes de reclamar do canal.
    exit /b 1
)

echo [2/3] conferindo o codigo que so existe no celular
set "ANDROID_JAR="
for /d %%d in ("%LOCALAPPDATA%\Android\Sdk\platforms\android-*") do (
    if exist "%%d\android.jar" set "ANDROID_JAR=%%d\android.jar"
)
if not defined ANDROID_JAR (
    if exist "%ANDROID_HOME%\platforms" (
        for /d %%d in ("%ANDROID_HOME%\platforms\android-*") do (
            if exist "%%d\android.jar" set "ANDROID_JAR=%%d\android.jar"
        )
    )
)
if not defined ANDROID_JAR (
    if exist "%USERPROFILE%\AppData\Local\Android\Sdk\platforms" (
        for /d %%d in ("%USERPROFILE%\AppData\Local\Android\Sdk\platforms\android-*") do (
            if exist "%%d\android.jar" set "ANDROID_JAR=%%d\android.jar"
        )
    )
)
if not defined ANDROID_JAR (
    echo         [pulou] sem android.jar na maquina: a pasta aparelho\ nao foi conferida.
    echo                 Compilacao do app e coisa do Gradle, nao deste portao.
) else (
    echo         conferindo aparelho\ contra !ANDROID_JAR!
    if exist "%LISTA2%" del "%LISTA2%"
    for /f "delims=" %%f in ('dir /b /s "%APARELHO%\*.java"') do (
        set "P2=%%f"
        echo !P2:\=/!>> "%LISTA2%"
    )
    javac --release 8 -encoding UTF-8 -Xlint:-options -cp "!ANDROID_JAR!;%OUT%" -d "%OUT%\aparelho" @"%LISTA2%"
    if errorlevel 1 (
        echo [FALHA] o codigo do celular nao compila contra o SDK. Veja a linha acima.
        exit /b 1
    )
    echo         [ok] todo arquivo de aparelho\ compila contra o SDK
    echo         rodando a prova de comportamento da ponte Android
    if not exist "%OUT%\ponte" mkdir "%OUT%\ponte"
    if exist "%LISTA3%" del "%LISTA3%"
    for /f "delims=" %%f in ('dir /b /s "%~dp0ponte\android\*.java"') do (
        set "P3=%%f"
        echo !P3:\=/!>> "%LISTA3%"
    )
    set "P3=%~dp0ponte\ProvaPonteAndroid.java"
    echo !P3:\=/!>> "%LISTA3%"
    javac --release 8 -encoding UTF-8 -Xlint:-options -cp "%OUT%;%OUT%\aparelho" -d "%OUT%\ponte" @"%LISTA3%"
    if errorlevel 1 (
        echo [FALHA] os dubles de API ou a prova da ponte nao compilaram. Veja a linha acima.
        exit /b 1
    )
    java -Dfile.encoding=UTF-8 -cp "%OUT%;%OUT%\aparelho;%OUT%\ponte" ProvaPonteAndroid
    if errorlevel 1 (
        echo [FALHA] a ponte Android nao passou: os .class do SDK encontram os dubles acima.
        exit /b 1
    )
)

echo [3/3] rodando a prova do canal, do pacote e da instalacao
java -Dfile.encoding=UTF-8 -cp "%OUT%" ProvaCanalAtualizacao
set "CODIGO=%ERRORLEVEL%"

echo.
echo         conferindo o canal contra as quatro variantes da linha da chave
rem A arvore traz a publica oficial da casa colada desde 05/12/2026, entao o
rem caminho "chave configurada" e o caminho de sempre. Os estados que sobraram
rem para conferir -- linha zerada, texto colado errado, base64 que nao e chave
rem -- sao montados pelo GerarVarianteChave numa copia do arquivo da chave, na
rem pasta temporaria; o resto do produto executado aqui e o codigo de sempre,
rem compilado da arvore.
if exist "%OUT%\chave" rmdir /s /q "%OUT%\chave"
mkdir "%OUT%\chave"
javac --release 8 -encoding UTF-8 -Xlint:-options -cp "%OUT%" -d "%OUT%\chave" "%~dp0chave\GerarVarianteChave.java"
if errorlevel 1 (
    echo [FALHA] a ferramenta que monta as variantes da chave nao compilou.
    exit /b 1
)
java -Dfile.encoding=UTF-8 -cp "%OUT%\chave;%OUT%" GerarVarianteChave "%OUT%\chave"
if errorlevel 1 (
    echo [FALHA] sem as variantes da chave nao ha o que conferir; a prova parou aqui.
    exit /b 1
)
javac --release 8 -encoding UTF-8 -Xlint:-options -cp "%OUT%" -d "%OUT%\chave" "%OUT%\chave\ParDeExemplo.java" "%~dp0chave\ProvaChaveEmbutida.java"
if errorlevel 1 (
    echo [FALHA] a prova da chave embutida nao compilou.
    exit /b 1
)
for %%c in (valida ruim b64 vazia) do (
    javac --release 8 -encoding UTF-8 -Xlint:-options -cp "%OUT%;%OUT%\chave" -d "%OUT%\chave\%%c" "%OUT%\chave\src-%%c\br\com\caracore\eco\atualizacao\ChaveDoCanal.java"
    if errorlevel 1 (
        echo [FALHA] a variante %%c do arquivo da chave nao compilou.
        exit /b 1
    )
)
set "CHAVE_FALHAS=0"
for %%c in (valida ruim b64 vazia) do (
    echo.
    java -Dfile.encoding=UTF-8 -cp "%OUT%\chave\%%c;%OUT%\chave;%OUT%" ProvaChaveEmbutida %%c
    if errorlevel 1 set /a CHAVE_FALHAS+=1
)
if not "%CHAVE_FALHAS%"=="0" (
    echo.
    echo [FALHA] ha casos da prova de chave embutida que nao passaram, na lista acima.
    set "CODIGO=1"
)
rmdir /s /q "%OUT%\chave"

if "%CODIGO%"=="0" (
    echo.
    echo [canal de atualizacao] pode seguir: o que o app aceita vem assinado pela casa,
    echo         o pacote e conferido byte a byte na pasta privada e o que nao confere e apagado.
    echo         A linha da arvore traz a publica oficial, e nas variantes de copia -- linha
    echo         zerada, texto colado errado, base64 que nao e chave -- o que nao confere fica
    echo         de fora e o relogio do turno segue vivo.
) else (
    echo.
    echo [canal de atualizacao] ha promessas quebradas na lista acima. Canal nenhum deve
    echo         ser aberto, nem etiqueta, nem release, nem pacote, ate aqui.
)
exit /b %CODIGO%
