@echo off
REM SPDX-License-Identifier: GPL-2.0-only
REM Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

rem ============================================================================================
rem  CaraCore Eco - testes unitarios de regra e dados, sem Gradle
rem
rem  O que isto faz, em linguagem de loja: compila o nucleo de conta, a camada
rem  de dados e a cartilha de testes, e roda os casos. Se
rem  alguma promessa de deteccao ou de tempo de residencia tiver caido, este
rem  arquivo mostra a linha com FALHA e sai com codigo 1.
rem
rem  Desde a onda do canal, ele tambem compila o pacote "atualizacao" e roda a
rem  cartilha do ClienteDeCanal, que sobe um servidor em 127.0.0.1 e fala com ele
rem  por soquete de verdade. Nada deste arquivo sai da maquina: o endereco
rem  externo nunca e chamado, e nao ha pedido a api.caracore.com.br. O preco e o
rem  caso de prazo de leitura, que espera o servidor calar por seis segundos e
rem  passa a classe inteira a 8,2 s (medido em 28/11/2026, 23 casos) - e o custo
rem  de provar que os 6 s prometidos existem, em vez de estarem escritos.
rem
rem  Desde a onda do convite, ele tambem compila o pacote "comum" (a marca e o
rem  cartao de convite da casa) e roda a cartilha do ConviteDaCasa, 44 casos que
rem  nao abrem soquete nenhum: ela confere o que a tela pode escrever sobre o Eco
rem  e sobre a linha CSO, e o que ela nunca pode escrever. A comparacao do cartao
rem  com a vitrine publicada nao passa por aqui - quem le docs/index.html e o
rem  instrumento do canal, na sessao 11.
rem
rem  Por que isto existe fora do celular: dominio e dados nao importam nada do
rem  Android, entao da para conferir a matematica e as politicas de persistencia
rem  em segundos, sem precisar de SDK ou build de APK.
rem
rem  COMO USAR
rem    1. De dois cliques em "rodar-testes-unitarios.bat", ou, na janela preta:
rem         cd /d D:\onedrive\dev\caracore-eco
rem         ferramentas\rodar-testes-unitarios.bat
rem    2. Precisa de um JDK no PATH e das duas jars abaixo no cache local do Maven
rem       (%USERPROFILE%\.m2\repository). Qualquer build Maven da casa ja baixou
rem       elas. Sem elas a janela diz onde buscar, e nao faz nada.
rem         junit\junit\4.x\junit-4.x.jar
rem         org\hamcrest\hamcrest-core\1.3\hamcrest-core-1.3.jar
rem    3. Codigo de saida: 0 = cartilha verde; 1 = promessa quebrada;
rem       2 = falta JDK, falta jar ou falta fonte.
rem ============================================================================================
setlocal EnableExtensions EnableDelayedExpansion
cd /d "%~dp0.."

set "TESTROOT=android\src\test\java"
set "DOMINIO=android\src\main\java\br\com\caracore\eco\dominio"
set "DADOS=android\src\main\java\br\com\caracore\eco\dados"
set "CANAL=android\src\main\java\br\com\caracore\eco\atualizacao"
set "COMUM=android\src\main\java\br\com\caracore\eco\comum"
set "APARELHO=android\src\main\java\br\com\caracore\eco\aparelho"
set "OUT=ferramentas\out\unitarios"
set "LISTA=%OUT%\fontes.txt"
set "M2=%USERPROFILE%\.m2\repository"

where javac >nul 2>nul
if errorlevel 1 (
    echo [FALHA] nao encontrei o javac. Instale o JDK 17 e rode de novo.
    exit /b 2
)

if not exist "%DOMINIO%\MotorResidencia.java" (
    echo [FALHA] nao encontrei o dominio em %CD%\%DOMINIO%
    exit /b 2
)
if not exist "%CANAL%\ClienteDeCanal.java" (
    echo [FALHA] nao encontrei o canal de atualizacao em %CD%\%CANAL%
    exit /b 2
)
if not exist "%DADOS%\ProjetorBanco.java" (
    echo [FALHA] nao encontrei a camada de dados em %CD%\%DADOS%
    exit /b 2
)
if not exist "%COMUM%\ConviteDaCasa.java" (
    echo [FALHA] nao encontrei o convite da casa em %CD%\%COMUM%
    exit /b 2
)
if not exist "%TESTROOT%" (
    echo [FALHA] nao encontrei a cartilha de testes em %CD%\%TESTROOT%
    exit /b 2
)

set "J="
for /f "delims=" %%f in ('dir /b /s "%M2%\junit\junit\junit-4*.jar" 2^>nul ^| findstr /i /v "sources javadoc"') do set "J=%%f"
set "H="
for /f "delims=" %%f in ('dir /b /s "%M2%\org\hamcrest\hamcrest-core\hamcrest-core-1*.jar" 2^>nul ^| findstr /i /v "sources javadoc"') do set "H=%%f"
if not defined J (
    echo [FALHA] falta a jar do JUnit 4 em %M2%\junit\junit
    echo         Baixe com qualquer build Maven da casa, ou copie a jar para la.
    exit /b 2
)
if not defined H (
    echo [FALHA] falta a jar do hamcrest-core em %M2%\org\hamcrest\hamcrest-core
    echo         O JUnit 4 nao anda sem ela.
    exit /b 2
)

if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%"

rem Barras normais, nao invertidas: o @file do javac come "\o" como escape de acento.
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
rem O pacote "aparelho" precisa do SDK, mas estes quatro arquivos nao importam nada do
rem Android: o contrato da fonte de rede, a leitura do registro local de sessoes, o
rem contrato da escuta passiva e a sua cartilha de janela/endereco proprio. Sem eles na
rem lista, a cartilha do aparelho nasce vermelha por simbolo ausente.
for %%f in (FonteClientesWifi.java FonteClientesWifiDoRegistro.java EscutaDeAnuncios.java LeitorRedeLocal.java) do (
    if not exist "%APARELHO%\%%f" (
        echo [FALHA] nao encontrei %APARELHO%\%%f
        exit /b 2
    )
    set "P=%APARELHO%\%%f"
    echo !P:\=/!>> "%LISTA%"
)
for /f "delims=" %%f in ('dir /b /s "%TESTROOT%\*Test.java"') do (
    set "P=%%f"
    echo !P:\=/!>> "%LISTA%"
)

rem As classes de teste sao descobertas no disco, nao numa lista escrita a mao:
rem acrescentar um arquivo *Test.java ja coloca ele na corrida. O dir /b /s
rem devolve caminho absoluto, entao a raiz real (a que o pushd resolveu) e cortada
rem do nome - senão a classe nasceria com "D:.onedrive.dev..." dentro do nome.
set "CLASSES="
pushd "%TESTROOT%"
set "RAIZ=%CD%\"
for /f "delims=" %%f in ('dir /b /s *Test.java 2^>nul') do (
    set "T=%%f"
    set "T=!T:%RAIZ%=!"
    set "T=!T:.java=!"
    set "T=!T:\=.!"
    set "CLASSES=!CLASSES! !T!"
)
popd
if not defined CLASSES (
    echo [FALHA] nenhum *Test.java dentro de %TESTROOT%
    exit /b 2
)

echo.
echo [1/2] compilando dominio + dados + canal + convite + cartilha
javac --release 8 -encoding UTF-8 -Xlint:-options -cp "%J%;%H%" -d "%OUT%" @"%LISTA%"
if errorlevel 1 (
    echo [FALHA] nao compilou - nada foi medido.
    exit /b 1
)

echo [2/2] rodando:!CLASSES!
echo       junit: %J%
echo.
java -Dfile.encoding=UTF-8 -cp "%OUT%;%J%;%H%" org.junit.runner.JUnitCore!CLASSES!
set "CODIGO=%ERRORLEVEL%"

echo.
if "%CODIGO%"=="0" (
    echo PORTAO VERDE - a cartilha do dominio passou inteira.
) else (
    echo PORTAO VERMELHO - veja a lista de falhas acima e o nome do teste.
)
rem Sem endlocal aqui: depois dele o CODIGO deixa de existir, e o "exit /b" sem
rem valor sairia com 0 - um portao verde mentindo sobre uma cartilha vermelha.
exit /b %CODIGO%
