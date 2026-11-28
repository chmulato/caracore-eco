@echo off
rem ============================================================================================
rem  CaraCore Eco - testes unitarios do dominio, sem Gradle
rem
rem  O que isto faz, em linguagem de loja: compila o nucleo de conta (o mesmo que
rem  vai dentro do celular) junto com a cartilha de testes e roda a cartilha. Se
rem  alguma promessa de deteccao ou de tempo de residencia tiver caido, este
rem  arquivo mostra a linha com FALHA e sai com codigo 1.
rem
rem  Por que isto existe fora do celular: o dominio nao importa nada do Android,
rem  entao da para conferir a matematica em segundos, com o mesmo JUnit dos outros
rem  produtos da casa, antes de gastar dez minutos num build de APK. Quando o
rem  projeto Gradle nascer, ele passa a rodar estes mesmos arquivos de teste;
rem  este script e a prova de que eles ja rodavam antes do Gradle existir.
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
echo [1/2] compilando dominio + cartilha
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
