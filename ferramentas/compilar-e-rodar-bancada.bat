@echo off
REM SPDX-License-Identifier: GPL-2.0-only
REM Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

rem ============================================================================================
rem  CaraCore Eco - bancada de tempo de residencia
rem  Compila o dominio puro (sem Android, sem Gradle, sem internet) e roda o replay de RSSI.
rem  Precisa apenas de um JDK no PATH. Serve para conferir, antes de qualquer build de APK,
rem  que nenhuma promessa de deteccao foi quebrada no caminho.
rem  Codigo de saida: 0 = todas as promessas verdes; 1 = promessa quebrada; 2 = falta o JDK.
rem ============================================================================================
setlocal enabledelayedexpansion
cd /d "%~dp0"

set "OUT=out\bancada"
set "LISTA=out\bancada\fontes.txt"
set "DOMINIO=..\android\src\main\java\br\com\caracore\eco\dominio"

where javac >nul 2>nul
if errorlevel 1 (
    echo [bancada] Falta o JDK no PATH. Instale o JDK 17 ou 21 e rode de novo.
    exit /b 2
)

if not exist "%DOMINIO%\MotorResidencia.java" (
    echo [bancada] Nao achei o dominio em %CD%\%DOMINIO%
    exit /b 2
)

if exist "out\bancada" rmdir /s /q "out\bancada"
mkdir "out\bancada" 2>nul

rem A lista de fontes vai em arquivo porque o caminho do projeto pode ter espaco.
rem Barras normais, nao invertidas: o @file do javac come "\o" como escape de acento.
for /f "delims=" %%f in ('dir /b /s "%DOMINIO%\*.java"') do (
    set "P=%%f"
    echo "!P:\=/!">> "%LISTA%"
)
set "P=%~dp0ReplayBancada.java"
echo "!P:\=/!">> "%LISTA%"

echo [bancada] compilando dominio + replay ...
javac --release 8 -encoding UTF-8 -Xlint:-options -d "%OUT%" @"%LISTA%"
if errorlevel 1 (
    echo [bancada] NAO COMPILOU - nada foi medido.
    exit /b 1
)

java -Dfile.encoding=UTF-8 -cp "%OUT%" ReplayBancada
set "CODIGO=%ERRORLEVEL%"

if "%CODIGO%"=="0" (
    echo.
    echo [bancada] pode seguir: o motor de histerese e a conta de residencia fecharam.
) else (
    echo.
    echo [bancada] ha promessas quebradas na lista acima. Nada deve ser empacotado ate aqui.
)
exit /b %CODIGO%
