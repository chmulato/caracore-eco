# SPDX-License-Identifier: GPL-2.0-only
# Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

# ============================================================================
#  CaraCore Eco - soma SHA-256 dos arquivos de uma pasta (loja do pacote)
#
#  O que isto faz, em linguagem de loja: olha cada arquivo da pasta (por
#  default, dist/) e escreve o retrato de cada um - 64 caracteres que mudam
#  se mudar uma virgula do pacote - no arquivo SHA256SUMS.txt. A equipe de
#  eventos confere o .apk baixado contra essa linha antes de instalar.
#
#  COMO USAR
#    1. Ja existe .apk em dist\? Entao, nesta pasta, no PowerShell:
#         powershell -NoProfile -File ferramentas\gera-checksums.ps1
#    2. Para somar outra pasta (ensaio, bancada):
#         powershell -NoProfile -File ferramentas\gera-checksums.ps1 -Pasta ferramentas\out\ensaio
#    2b. Se a janela recusar a politica de execucao do computador, nao baixe a
#        politica para rodar o script: mande o conteudo pela entrada padrao, que
#        funciona sem mudar nada no Windows:
#         Get-Content ferramentas\gera-checksums.ps1 -Raw | powershell -NoProfile -Command -
#    3. O arquivo de saida e SHA256SUMS.txt na propria pasta somada. O formato e
#       o do "sha256sum -c" do Linux: hex minusculo, dois espacos, nome, fim de
#       linha LF, UTF-8 sem BOM. Por isso o mesmo manifesto vale nos dois mundos.
#    3b. So entram no manifesto os baixaveis (por default, *.apk). README,
#        CERT-FINGERPRINT.txt e o proprio SHA256SUMS.txt ficam fora: um manifesto
#        que soma a documentaria fingiria que ha o que baixar. Para somar outro
#        tipo, passe -Padrao (ex.: -Padrao '*.bin').
#    4. Este script nao baixa, nao instala, nao assina e nao sobe nada para
#       lugar nenhum. Ele so le e escreve texto.
#    5. Sai com 1 se nao ha nada para somar (e o caso de hoje: o .apk ainda nao
#       existe). Sai com 2 se a pasta nem existe.
#
#  Porque LF e minusculo: quem for conferir num notebook Linux do escritorio usa
#  "sha256sum -c", que e sensivel a espacamento e a CRLF. Escrever no formato
#  dele evita a situacao em que a soma esta certa e a conferencia da erro.
# ============================================================================

[CmdletBinding()]
param(
    [string] $Pasta = '',
    [string] $Padrao = '*.apk',
    [switch] $Mostrar
)

$ErrorActionPreference = 'Stop'

if ([string]::IsNullOrWhiteSpace($Pasta)) {
    $Pasta = Join-Path $PSScriptRoot '..\dist'
}

if (-not (Test-Path -LiteralPath $Pasta -PathType Container)) {
    Write-Host "[FALHA] nao encontrei a pasta: $Pasta"
    exit 2
}

$caminhoReal = (Resolve-Path -LiteralPath $Pasta).Path
$arquivos = @(Get-ChildItem -LiteralPath $caminhoReal -File |
    Where-Object { $_.Name -like $Padrao } |
    Sort-Object -Property Name)

if ($arquivos.Count -eq 0) {
    Write-Host ''
    Write-Host "[NADA] nenhum baixavel ($Padrao) para somar em $caminhoReal"
    Write-Host '       Esperado ai: caracore-eco-<versao>.apk (o pacote gerado pelo build).'
    Write-Host '       Enquanto o pacote nao existir, nao ha o que somar - e nem manifesto'
    Write-Host '       de favor: um SHA256SUMS.txt sem .apk ao lado diria que existe.'
    exit 1
}

$linhas = @()
foreach ($arquivo in $arquivos) {
    $hash = (Get-FileHash -LiteralPath $arquivo.FullName -Algorithm SHA256).Hash.ToLower()
    $linhas += ('{0}  {1}' -f $hash, $arquivo.Name)
}

$saida = Join-Path $caminhoReal 'SHA256SUMS.txt'
$texto = ($linhas -join "`n") + "`n"
$utf8SemBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllText($saida, $texto, $utf8SemBom)

Write-Host ''
Write-Host "[ok] $($arquivos.Count) arquivo(s) somados em $(Split-Path -Leaf $caminhoReal)\"
Write-Host "     manifesto: $saida"
if ($Mostrar) {
    Write-Host ''
    foreach ($linha in $linhas) { Write-Host "     $linha" }
}
exit 0
