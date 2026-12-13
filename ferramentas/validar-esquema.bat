@echo off
REM SPDX-License-Identifier: GPL-2.0-only
REM Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

setlocal EnableExtensions EnableDelayedExpansion
rem ============================================================================================
rem  CaraCore Eco - prova do esquema de dados
rem
rem  O que isto faz, em linguagem de loja: monta um banco de teste numa pasta que o
rem  programa apaga depois, escreve nele o manual inteiro de organizacao (tabelas,
rem  guardas, relatorios prontos) e confere conta por conta. Se uma regra estiver mal
rem  escrita, o teste mostra a linha com FALHA e este arquivo sai com codigo 1.
rem
rem  Por que rodar isto fora do celular: a ordem de organizacao do banco mora num
rem  arquivo sem dependencia do Android. Da para provar a estrutura de cima da mesa,
rem  com o mesmo SQLite que o celular usa, antes de gastar dez minutos num build.
rem
rem  COMO USAR
rem    1. Use esta pasta no Explorer e de dois cliques em "validar-esquema.bat".
rem    2. Para rodar na janela preta, escreva:
rem         cd /d D:\onedrive\dev\caracore-eco
rem         ferramentas\validar-esquema.bat
rem    3. Se a janela abrir e fechar na hora, rode pelo cmd (ponto 2): assim a
rem       mensagem de erro fica na tela.
rem    4. O que diz "PORTAO VERDE" esta aprovado. O que diz "PORTAO VERMELHO"
rem       precisa ser corrigido antes de qualquer tela mostrar esse numero.
rem    5. Precisa do JDK (o mesmo que compila o resto). Sem ele a janela avisa
rem       "nao encontrei o javac" e nao faz nada.
rem    6. Nada aqui mexe no banco do celular nem nos dados da loja: o arquivo de
rem       prova fica em out\esquema\prova.db e e refeito a cada execucao.
rem ============================================================================================

set "RAIZ=%~dp0.."
set "DOMINIO=%RAIZ%\android\src\main\java\br\com\caracore\eco\dominio"
set "DADOS=%RAIZ%\android\src\main\java\br\com\caracore\eco\dados"
set "OUT=%RAIZ%\out\esquema"
rem Quantas linhas [ok] o prova-esquema.sql deve imprimir. Ao acrescentar uma
rem prova la, some uma aqui; o portao reclama se as duas pontas divergirem.
set "ESPERADAS=37"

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
echo [1/3] compilando o dominio e o manual do banco
set "LISTA=%OUT%\fontes.txt"
for /f "delims=" %%f in ('dir /b /s "%DOMINIO%\*.java"') do (
    set "P=%%f"
    echo !P:\=/!>> "%LISTA%"
)
for /f "delims=" %%f in ('dir /b /s "%DADOS%\*.java"') do (
    set "P=%%f"
    echo !P:\=/!>> "%LISTA%"
)
set "P=%~dp0DerramarEsquema.java"
echo !P:\=/!>> "%LISTA%"

javac --release 8 -encoding UTF-8 -Xlint:-options -d "%OUT%" @"%LISTA%"
if errorlevel 1 (
    echo [FALHA] nao compilou. Corrija o Java antes de reclamar do banco.
    exit /b 1
)

echo [2/3] despejando o esquema em SQL
java -Dfile.encoding=UTF-8 -cp "%OUT%" DerramarEsquema > "%OUT%\esquema.sql"
if errorlevel 1 (
    echo [FALHA] o despejador nao rodou.
    exit /b 1
)

echo [3/3] criando o banco de prova e conferindo conta por conta
"%SQLITE%" "%OUT%\prova.db" ".read %OUT%\esquema.sql"
if errorlevel 1 (
    echo [FALHA] o SQLite recusou uma ordem do esquema. Leia a linha acima.
    exit /b 1
)
set "LOG=%OUT%\prova.log"
set "AVISO=%OUT%\prova-aviso.log"
rem O aviso que o SQLite cospe quando uma prova enfiada e recusada de proposito -- trecho
rem sem visita barrado pela chave estrangeira, segunda janela aberta barrada pelo indice
rem unico -- e esperado, e por isso sai para um arquivo a parte em vez de aparecer como
rem defeito no portao.
"%SQLITE%" -noheader "%OUT%\prova.db" ".read %RAIZ%\ferramentas\prova-esquema.sql" > "%LOG%" 2> "%AVISO%"
type "%LOG%"

set /a ACERTOS=0
for /f "delims=" %%l in ('findstr /c:"[ok]" "%LOG%"') do set /a ACERTOS+=1

findstr /c:"[FALHA]" "%LOG%" >nul
if not errorlevel 1 goto Vermelho
findstr /c:"[fim] prova encerrada" "%LOG%" >nul
if errorlevel 1 goto Cortado
if not "%ACERTOS%"=="%ESPERADAS%" goto Divergente
echo.
echo PORTAO VERDE - %ESPERADAS% provas no banco, zero falhas. A conta fecha e as
echo         entradas impossiveis sao barradas antes de virarem numero de relatorio.
echo.
endlocal
exit /b 0

:Cortado
echo.
echo PORTAO VERMELHO - a prova parou no meio: nao chegou ao marcador [fim].
echo         Procure a linha de erro do SQLite logo acima.
echo.
endlocal
exit /b 1

:Divergente
echo.
echo PORTAO VERMELHO - provas verdes: %ACERTOS% de %ESPERADAS%. Ou alguem acrescentou
echo         uma linha no prova-esquema.sql e esqueceu de contar, ou o SQLite nao
echo         executou alguma das assercoes.
echo.
endlocal
exit /b 1

:Vermelho
echo.
echo PORTAO VERMELHO - veja as linhas com FALHA acima e o log em out\esquema\prova.log
echo.
endlocal
exit /b 1
