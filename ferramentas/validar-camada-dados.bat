@echo off
REM SPDX-License-Identifier: GPL-2.0-only
REM Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

setlocal EnableExtensions EnableDelayedExpansion
rem ============================================================================================
rem  CaraCore Eco - prova da camada de dados (projector + recomposicao)
rem
rem  O que isto faz, em linguagem de loja: escreve um turno inteiro de salao num
rem  banco SQLite de teste, fecha o programa, abre de novo a partir do arquivo e
rem  confere se cada conta voltou igual. Depois compara os numeros com o que o
rem  proprio SQLite calcula nas consultas prontas. Se alguma promessa for
rem  quebrada, a linha sai com FALHA e este arquivo volta com codigo 1.
rem
rem  O que isto NAO prova:
rem    - nada de radio, antena ou celular: as intensidades de sinal sao digitadas;
rem    - nada do SQLite do Android (quem escreve aqui e o sqlite3 de linha de
rem      comando; no celular e o EcoBanco). A SQL e a mesma, a porta nao e;
rem    - nada de aparencia de tela.
rem    - nada do convite da casa: a pasta comum\ entra na lista porque todo arquivo
rem      de ferramentas\ e compilado junto, e o instrumento do canal le as palavras
rem      do cartao. Quem prova o cartao e o portao do canal, nao este.
rem
rem  COMO USAR
rem    1. De dois cliques em "validar-camada-dados.bat", ou na janela preta:
rem         cd /d D:\onedrive\dev\caracore-eco
rem         ferramentas\validar-camada-dados.bat
rem    2. Precisa do JDK (o mesmo que compila o resto) e do sqlite3, no PATH ou
rem       no SDK do Android. Sem eles a janela avisa e nao faz nada (codigo 2).
rem    3. "PORTAO VERDE" no fim = aprovado. "PORTAO VERMELHO" = tem linha com
rem       FALHA acima; nada deve ser empacotado enquanto isso estiver aberto.
rem    4. O arquivo de prova fica em out\camada\prova-camada.db e e refeito a
rem       cada execucao. Nenhum dado da loja e tocado aqui.
rem    5. O passo "aparelho" (EcoBanco.java) so roda se existir SDK do Android
rem       na maquina. Ele apenas compila: sem android.jar a saida e [pulou], e
rem       isso nao e falha nem aprovacao.
rem ============================================================================================

set "RAIZ=%~dp0.."
set "SRC=%RAIZ%\android\src\main\java"
set "DOMINIO=%SRC%\br\com\caracore\eco\dominio"
set "DADOS=%SRC%\br\com\caracore\eco\dados"
set "CANAL=%SRC%\br\com\caracore\eco\atualizacao"
set "COMUM=%SRC%\br\com\caracore\eco\comum"
set "APARELHO=%SRC%\br\com\caracore\eco\aparelho"
set "OUT=%RAIZ%\out\camada"
set "DB=%OUT%\prova-camada.db"
rem O caminho da lista de arquivos do celular e definido aqui, fora de qualquer
rem bloco ( ): dentro do bloco o cmd expande %VAR% na hora de ler o bloco todo,
rem e o set ainda nao teria acontecido.
set "LISTA2=%OUT%\aparelho.txt"

where javac >nul 2>nul
if errorlevel 1 (
    echo [FALHA] nao encontrei o javac. Instale o JDK 17 ou aponte o PATH para ele.
    exit /b 2
)

set "SQLITE=sqlite3"
where sqlite3 >nul 2>nul
if errorlevel 1 (
    if exist "%LOCALAPPDATA%\Android\Sdk\platform-tools\sqlite3.exe" (
        set "SQLITE=%LOCALAPPDATA%\Android\Sdk\platform-tools\sqlite3.exe"
    )
)
if not exist "%SQLITE%" (
    if not exist "%SQLITE%.exe" (
        echo [FALHA] nao encontrei o sqlite3, nem no PATH nem no SDK do Android.
        echo         Sem ele da para compilar, mas nao da para abrir o banco de prova.
        exit /b 2
    )
)

if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%"

echo.
echo [1/3] compilando dominio, camada de dados, canal, convite da casa e a prova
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
    echo [FALHA] nao compilou. Corrija o Java antes de reclamar do banco.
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
)

echo [3/3] rodando a prova de ida e volta contra o SQLite
java -Dfile.encoding=UTF-8 -cp "%OUT%" ProvaCamadaDados "!SQLITE!" "%DB%"
set "CODIGO=%ERRORLEVEL%"

if not exist "%DB%" (
    echo.
    echo PORTAO VERMELHO - o banco de prova nao chegou a existir. Rode pelo cmd para
    echo         ler a linha de erro acima.
    exit /b 1
)

if "%CODIGO%"=="0" (
    echo.
    echo [camada de dados] pode seguir: o que o app escreve e o que o app le do arquivo
    echo         sao a mesma conta, e as guardas do banco valem para a escrita do app.
) else (
    echo.
    echo [camada de dados] ha promessas quebradas na lista acima. Nada deve ser
    echo         empacotado ate aqui. O banco de prova fica em out\camada e pode ser aberto.
)
exit /b %CODIGO%
