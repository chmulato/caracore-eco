@echo off
REM SPDX-License-Identifier: GPL-2.0-only
REM Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

setlocal EnableExtensions EnableDelayedExpansion
rem ============================================================================================
rem  CaraCore Eco - assina o manifesto do canal de atualizacao (Ed25519) e grava o latest.json
rem
rem  O que isto faz, em linguagem de loja: compila o codigo do canal do app junto com o
rem  assinador (ferramentas\AssinadorDoCanal.java), mede o .apk da versao com as proprias
rem  maos (tamanho e SHA-256), monta o payload canonico que o app le, assina esses bytes com
rem  a chave privada do canal e so grava o latest.json depois de o proprio verificador do app
rem  (VerificadorDeCanal.doApp(), com a publica embutida em ChaveDoCanal) dizer que o
rem  envelope esta valido.
rem
rem  De onde vem a chave privada, nesta ordem: --chave <caminho>, a variavel de ambiente
rem  ECO_CHANNEL_KEY_PATH e o caminho padrao do cofre do dono (E:\CC_KEYS\eco\eco-channel.pem).
rem  Sem chave disponivel a janela avisa, nao grava nada e volta com codigo 2: um manifesto
rem  sem assinatura valida e recusado pelo app, entao publicar um seria pior que deixar o
rem  canal mudo. O conteudo da chave nunca e impresso, nunca e copiado e nunca entra no
rem  repositorio (.gitignore barra *.pem).
rem
rem  COMO USAR
rem    cd /d D:\onedrive\dev\caracore-eco
rem    ferramentas\assinar-manifesto-do-canal.bat --apk dist\caracore-eco-1.0.6.apk ^
rem        --version-code 7 --version-name 1.0.6 --tag v1.0.6 ^
rem        --published-at 2026-12-09T21:39:57Z --min-version-code 6 ^
rem        --saida ferramentas\out\canal\latest.json
rem
rem  A pasta de saida fica em ferramentas\out\ (ignorado pelo git, como todo o out\ da
rem  casa). Nao usar out\canal: essa pasta e do portao validar-canal-atualizacao.bat e ela
rem  e apagada no comeco de cada corrida dele.
rem
rem  O que isto NAO faz:
rem    - nao sobe nada para o GitHub: anexar o arquivo a release e pedido do dono;
rem    - nao gera chave, nao troca a publica embutida no app e recusa chave de outra casa
rem      antes de gravar (um desafio fixo e assinado e conferido pela publica do app);
rem    - nao abre rede: o endereco do pacote e montado a partir da etiqueta e conferido pelo
rem      parser do app, mas baixar o pacote de la fora nao e tarefa deste portao;
rem    - nao prova aparelho: instalar por cima de outra versao continua sendo prova fisica.
rem ============================================================================================

set "RAIZ=%~dp0.."
set "SRC=%RAIZ%\android\src\main\java"
set "DOMINIO=%SRC%\br\com\caracore\eco\dominio"
set "DADOS=%SRC%\br\com\caracore\eco\dados"
set "CANAL=%SRC%\br\com\caracore\eco\atualizacao"
set "COMUM=%SRC%\br\com\caracore\eco\comum"
set "OUT=%RAIZ%\out\canal-assinatura"

where javac >nul 2>nul
if errorlevel 1 (
    echo [FALHA] nao encontrei o javac. Instale o JDK 15 ou mais novo no PATH.
    exit /b 2
)

if not "%~1"=="" goto ASSINA
echo [FALHA] este portao precisa dos argumentos da versao que vai ao ar.
echo         Exemplo:
echo           ferramentas\assinar-manifesto-do-canal.bat --apk dist\caracore-eco-1.0.6.apk
echo               --version-code 7 --version-name 1.0.6 --tag v1.0.6
echo               --published-at 2026-12-09T21:39:57Z --min-version-code 6
echo               --saida ferramentas\out\canal\latest.json
echo         Texto com espaco em --notas vai entre aspas, como o cmd manda.
exit /b 2

:ASSINA
if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%"

echo.
echo [1/2] compilando o canal do app e o assinador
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
set "P=%~dp0AssinadorDoCanal.java"
echo !P:\=/!>> "%LISTA%"

javac --release 8 -encoding UTF-8 -Xlint:-options -d "%OUT%" @"%LISTA%"
if errorlevel 1 (
    echo [FALHA] nao compilou. Corrija o Java antes de assinar o canal.
    exit /b 1
)

echo [2/2] assinando o manifesto e conferindo com o verificador do app
java -Dfile.encoding=UTF-8 -cp "%OUT%" AssinadorDoCanal %*
set "CODIGO=%ERRORLEVEL%"

echo.
if "%CODIGO%"=="0" (
    echo [assinador do canal] pronto: o envelope foi conferido pelo proprio app e o arquivo
    echo         esta na pasta pedida em --saida. Anexar a release e pedido do dono.
) else if "%CODIGO%"=="2" (
    echo [assinador do canal] parou antes de gravar: problema na chave do canal -- indisponivel
    echo         ou em formato nao lido -- ou argumento faltando. Nada foi assinado e o canal
    echo         segue sem anuncio.
) else (
    echo [assinador do canal] ha promessas quebradas na lista acima. Nada foi gravado; o canal
    echo         nao deve receber este manifesto.
)
exit /b %CODIGO%