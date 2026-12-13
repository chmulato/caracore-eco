#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-2.0-only
# Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

"""Assinador do canal de atualizacao do CaraCore Eco (o latest.json da release).

O que este arquivo faz
======================
Mede o pacote da release, confere as regras do proprio aplicativo antes de
assinar, monta o payload canonico que o canal usa, assina esses mesmos bytes
com Ed25519 e grava o envelope {"payload": "...", "signature": "..."} -- a
forma que o gateway devolve e que o VerificadorDeCanal do app confere. As
regras ficam em android/src/main/java/br/com/caracore/eco/atualizacao/
ManifestoEco.java e o envelope em VerificadorDeCanal.java.

O que este arquivo nunca faz
============================
Nao imprime, nao registra em log, nao grava em arquivo nenhum e nao repassa a
linha de comando o conteudo da chave privada. A chave entra so pelo caminho:
o openssl le o arquivo e devolve a publica e a assinatura. Nenhum byte privado
atravessa este codigo, e nada do que for impresso aqui sai dos caminhos,
formatos e publicas.

De onde vem a chave
===================
1. --chave <caminho>
2. variavel de ambiente ECO_CHANNEL_KEY_PATH
3. padrao da casa: E:\\CC_KEYS\\eco\\eco-channel.pem

Se a chave nao existir, se o openssl nao le o formato, ou se a privada nao
gerar a publica embutida no app (ChaveDoCanal.CHAVE_PUBLICA_BASE64), o
assinador para com codigo 2 sem gravar nada: o canal segue sem anuncio, e para
o aplicativo ausencia nao e erro (CANAL_NAO_PUBLICADO).

Codigos de saida
================
0  gravou o manifesto e o verificador do app aceitou os bytes
1  contrato ou conteudo errado (pacote, payload, campos do manifesto)
2  uso errado, openssl ausente, chave indisponivel ou chave que nao e a da casa

Passos intermediarios
=====================
Payload, assinatura, publica da casa e o conferidor Java ficam em
<raiz>/out/canal-assinatura/, pasta que o .gitignore barra. O unico arquivo que
interessa levar para a release e o --saida.

Nota de casa
============
Este e o segundo assinador do mesmo contrato. O primeiro e
ferramentas/AssinadorDoCanal.java com ferramentas/assinar-manifesto-do-canal.bat.
Os dois montam o payload byte a byte igual, e a prova que amarra um ao outro e
--esperar-payload: quem divergir da referencia para antes de assinar.
"""

import argparse
import base64
import hashlib
import os
import re
import shutil
import subprocess
import sys
from datetime import datetime
from pathlib import Path

APP_ID = "eco"
CANAL = "stable"
TETO_DO_CORPO = 64 * 1024
DIGITOS_SHA256 = 64
MAIOR_CODIGO = 2 ** 31 - 1
HEX_MINUSCULO = frozenset("0123456789abcdef")

# Unicos hosts de onde o Eco aceita baixar pacote (ManifestoEco.HOSTS_DO_PACOTE,
# com o primeiro vindo de FichaDaLoja.HOST_DA_LOJA). Ampliar e decisao documentada.
HOSTS_DO_PACOTE = (
    "download.caracore.com.br",
    "api.caracore.com.br",
    "github.com",
    "objects.githubusercontent.com",
)

VARIAVEL_DA_CHAVE = "ECO_CHANNEL_KEY_PATH"
CAMINHO_PADRAO_DA_CHAVE = "E:\\CC_KEYS\\eco\\eco-channel.pem"
BASE_DA_RELEASE = "https://github.com/chmulato/caracore-eco/releases/download/"

SAIDA_GRAVOU = 0
SAIDA_CONTRATO = 1
SAIDA_USO = 2

RAIZ = Path(__file__).resolve().parent.parent
PACOTE_APP = RAIZ / "android" / "src" / "main" / "java" / "br" / "com" / "caracore" / "eco"
FONTE_DA_PUBLICA = PACOTE_APP / "atualizacao" / "ChaveDoCanal.java"
PASSOS = RAIZ / "out" / "canal-assinatura"

# Conferidor de ultima maos: o verificador do app de verdade, sobre os bytes que
# viraram o arquivo. Gerado em out/ (ignorado) e rodado em modo arquivo-unico do
# java, com as classes do canal no classpath.
CONFERIDOR = """import br.com.caracore.eco.atualizacao.RecusaCanal;
import br.com.caracore.eco.atualizacao.VerificadorDeCanal;
import java.nio.file.Files;
import java.nio.file.Paths;

public class ConferidorDoCanal {
    public static void main(String[] args) throws Exception {
        byte[] corpo = Files.readAllBytes(Paths.get(args[0]));
        try {
            Object manifesto = VerificadorDeCanal.doApp().verificarManifesto(corpo);
            System.out.println("[ok] o verificador do app aceitou o manifesto");
            System.out.println("     " + manifesto);
        } catch (RecusaCanal recusa) {
            System.out.println("[RECUSADO] motivo = " + recusa.getMessage()
                    + " | campo = " + recusa.campo());
            System.exit(1);
        } catch (RuntimeException falha) {
            System.out.println("[RECUSADO] " + falha);
            System.exit(1);
        }
    }
}
"""


class Parada(Exception):
    """Parada com codigo de saida proprio; a mensagem ja foi impressa."""

    def __init__(self, codigo):
        super().__init__("codigo %d" % codigo)
        self.codigo = codigo


def falhar(codigo, mensagem):
    print("[FALHA] " + mensagem)
    raise Parada(codigo)


# --------------------------------------------------------------------- pacote


def medir_apk(caminho, version_name, sha_esperado, tamanho_esperado):
    """Mede o pacote e barra nome fora do canonico. Nada disso depende de rede."""
    arquivo = Path(caminho)
    if not arquivo.is_file():
        falhar(SAIDA_USO, "o pacote nao foi encontrado: %s" % arquivo)
    bruto = arquivo.read_bytes()
    if len(bruto) == 0:
        falhar(SAIDA_CONTRATO, "o pacote esta vazio (0 bytes)")

    nome_canonico = "caracore-eco-%s.apk" % version_name
    if arquivo.name != nome_canonico:
        falhar(SAIDA_CONTRATO,
               "o arquivo lido nao tem o nome canonico do pacote (%s); o endereco do "
               "canal nao pode apontar para outro nome" % nome_canonico)

    tamanho = len(bruto)
    sha = hashlib.sha256(bruto).hexdigest()
    if sha_esperado and sha_esperado.strip().lower() != sha:
        falhar(SAIDA_CONTRATO,
               "sha256 medido (%s) nao bate com o esperado (%s): o pacote lido nao e o "
               "que vai a release" % (sha, sha_esperado.strip().lower()))
    if tamanho_esperado is not None and tamanho_esperado != tamanho:
        falhar(SAIDA_CONTRATO,
               "tamanho medido (%d B) nao bate com o esperado (%d B)" % (tamanho, tamanho_esperado))
    return arquivo.name, tamanho, sha


def conferir_instante(texto):
    if len(texto) != 20 or texto[10] != "T" or texto[19] != "Z":
        falhar(SAIDA_CONTRATO,
               "publishedAt precisa ter o formato 2026-12-09T21:39:57Z (20 caracteres, "
               "T na posicao 10 e Z no fim); veio %r" % texto)
    try:
        datetime.strptime(texto, "%Y-%m-%dT%H:%M:%SZ")
    except ValueError:
        falhar(SAIDA_CONTRATO, "publishedAt nao e um instante valido: %r" % texto)


# --------------------------------------------------------------------- payload


def unidades_utf16(valor):
    """Code units do Java: o mesmo conteudo tem de sair com os mesmos bytes."""
    bruto = valor.encode("utf-16-le", "surrogatepass")
    return [int.from_bytes(bruto[i:i + 2], "little") for i in range(0, len(bruto), 2)]


def fugir(valor):
    """Fuga de JSON com ensure_ascii, igual a do assinador Java."""
    saida = []
    for unidade in unidades_utf16(valor):
        if unidade == 0x22:
            saida.append('\\"')
        elif unidade == 0x5C:
            saida.append("\\\\")
        elif unidade == 0x0A:
            saida.append("\\n")
        elif unidade == 0x0D:
            saida.append("\\r")
        elif unidade == 0x09:
            saida.append("\\t")
        elif unidade < 0x20 or unidade >= 0x80:
            saida.append("\\u%04x" % unidade)
        else:
            saida.append(chr(unidade))
    return "".join(saida)


def montar_payload(campos, notas):
    """Payload canonico: mesma ordem de chaves e mesma forma compacta do canal."""
    partes = [
        '"appId":"%s"' % fugir(campos["appId"]),
        '"channel":"%s"' % fugir(campos["channel"]),
        '"versionCode":%d' % campos["versionCode"],
        '"versionName":"%s"' % fugir(campos["versionName"]),
        '"apkUrl":"%s"' % fugir(campos["apkUrl"]),
        '"sha256":"%s"' % fugir(campos["sha256"]),
        '"sizeBytes":%d' % campos["sizeBytes"],
        '"publishedAt":"%s"' % fugir(campos["publishedAt"]),
        '"minVersionCode":%d' % campos["minVersionCode"],
    ]
    if notas:
        partes.append('"releaseNotes":"%s"' % fugir(notas))
    json_texto = "{" + ",".join(partes) + "}"
    bruto = json_texto.encode("utf-8")
    if not bruto.startswith(b"{"):
        falhar(SAIDA_CONTRATO, "payload montado fora do formato de objeto JSON")
    if b"\n" in bruto or b"\r" in bruto:
        falhar(SAIDA_CONTRATO, "payload com quebra de linha: o canal espera uma linha")
    return bruto


# --------------------------------------------------------------------- contrato


def conferir_contrato(campos, notas):
    """As regras do ManifestoEco aplicadas antes de assinar, com nome de campo."""
    if campos["appId"] != APP_ID:
        falhar(SAIDA_CONTRATO, "o manifesto e de outro produto, nao do Eco (appId=%r)" % campos["appId"])
    if campos["channel"] != CANAL:
        falhar(SAIDA_CONTRATO, "o manifesto e de outro canal (channel=%r)" % campos["channel"])

    codigo = campos["versionCode"]
    if codigo <= 0 or codigo > MAIOR_CODIGO:
        falhar(SAIDA_CONTRATO, "versionCode (%d) precisa ser inteiro positivo que o Eco guarda" % codigo)
    if not campos["versionName"]:
        falhar(SAIDA_CONTRATO, "versionName obrigatorio vazio no manifesto")

    sha = campos["sha256"]
    if len(sha) != DIGITOS_SHA256:
        falhar(SAIDA_CONTRATO, "sha256 precisa ter exatamente %d caracteres (veio %d)"
               % (DIGITOS_SHA256, len(sha)))
    if set(sha) - HEX_MINUSCULO:
        falhar(SAIDA_CONTRATO, "sha256 com caractere que nao e hexadecimal minusculo")

    if campos["sizeBytes"] <= 0:
        falhar(SAIDA_CONTRATO, "tamanho do pacote precisa ser maior que zero")

    url = campos["apkUrl"]
    if "?" in url or "#" in url:
        falhar(SAIDA_CONTRATO, "o endereco do pacote nao pode trazer consulta nem fragmento")
    if not url.startswith("https://"):
        falhar(SAIDA_CONTRATO, "o pacote so pode vir por endereco cifrado (https)")
    resto = url[len("https://"):]
    host = resto.split("/", 1)[0].lower()
    if host not in HOSTS_DO_PACOTE:
        falhar(SAIDA_CONTRATO, "o pacote viria de um endereco que nao e da casa (host=%r)" % host)

    conferir_instante(campos["publishedAt"])
    if campos["minVersionCode"] > campos["versionCode"]:
        falhar(SAIDA_CONTRATO,
               "minVersionCode (%d) acima do versionCode (%d) anunciado: o app recusaria "
               "o manifesto" % (campos["minVersionCode"], campos["versionCode"]))
    if notas and not isinstance(notas, str):
        falhar(SAIDA_CONTRATO, "releaseNotes nao e texto")


# --------------------------------------------------------------------- chave


def resolver_chave(args):
    if args.chave:
        return args.chave, "flag --chave"
    do_ambiente = os.environ.get(VARIAVEL_DA_CHAVE)
    if do_ambiente:
        return do_ambiente, "variavel " + VARIAVEL_DA_CHAVE
    return CAMINHO_PADRAO_DA_CHAVE, "caminho padrao do cofre do dono"


def _openssl():
    caminho = shutil.which("openssl")
    if not caminho:
        falhar(SAIDA_USO, "nao encontrei o openssl no PATH; ele assina e confere o Ed25519 "
                          "sem que a chave privada passe por este processo")
    return caminho


def _publicar(caminho):
    """Publica Ed25519 (SPKI DER em base64) da privada. So o caminho entra no comando."""
    proc = subprocess.run([_openssl(), "pkey", "-in", caminho, "-pubout", "-outform", "DER"],
                          capture_output=True)
    if proc.returncode != 0 or not proc.stdout:
        falhar(SAIDA_USO,
               "a chave em %s nao e um PEM Ed25519 que o openssl le (esperado 'BEGIN "
               "PRIVATE KEY' ou 'BEGIN EC PRIVATE KEY'); nada foi assinado e nada foi "
               "gravado" % caminho)
    return base64.b64encode(proc.stdout).decode("ascii")


def normalizar_publica(texto):
    sem_armadura = [linha for linha in texto.splitlines() if not linha.startswith("-----")]
    return re.sub(r"\s+", "", "".join(sem_armadura))


def publica_da_arvore():
    if not FONTE_DA_PUBLICA.is_file():
        falhar(SAIDA_USO, "nao achei %s para ler a publica embutida no app" % FONTE_DA_PUBLICA)
    conteudo = FONTE_DA_PUBLICA.read_text(encoding="utf-8", errors="replace")
    achado = re.search(r'CHAVE_PUBLICA_BASE64\s*=\s*"([^"]+)"', conteudo)
    if not achado:
        falhar(SAIDA_USO, "a linha da chave publica nao esta em %s; sem publica nao ha o que conferir"
               % FONTE_DA_PUBLICA)
    return achado.group(1)


def publica_esperada(args):
    if not args.publica_do_app:
        return publica_da_arvore()
    origem = Path(args.publica_do_app)
    if origem.is_file():
        conteudo = origem.read_text(encoding="utf-8", errors="replace")
        achado = re.search(r'CHAVE_PUBLICA_BASE64\s*=\s*"([^"]+)"', conteudo)
        return achado.group(1) if achado else conteudo
    return args.publica_do_app


def conferir_chave(args):
    caminho, origem = resolver_chave(args)
    arquivo = Path(caminho)
    if not arquivo.is_file():
        print("[FALHA] chave do canal nao esta disponivel (%s): %s" % (origem, caminho))
        print("        nada foi assinado e nenhum latest.json foi gravado; o canal")
        print("        segue sem anuncio ate a chave existir.")
        print("        Aponte %s para a privada do canal ou restaure o arquivo no" % VARIAVEL_DA_CHAVE)
        print("        caminho padrao do cofre do dono.")
        raise Parada(SAIDA_USO)

    obtida = normalizar_publica(_publicar(str(arquivo)))
    esperada = normalizar_publica(publica_esperada(args))
    if args.publica_do_app:
        print("[aviso] a publica conferida foi informada na linha de comando (--publica-do-app);")
        print("        isto existe para as provas de variante da casa (ferramentas\\chave\\),")
        print("        nao para publicar: o app de verdade so aceita a chave da arvore.")
    if obtida != esperada:
        falhar(SAIDA_USO,
               "a chave informada nao e a chave da casa: a publica que ela gera nao bate com a "
               "publica embutida no aplicativo. Nada foi assinado e nada foi gravado; um par "
               "novo nao serviria, porque o app so aceita a assinatura da chave que ele ja leva "
               "embutida")
    print("  [ok] a chave e a da casa (a publica que ela gera bate com a do app)")
    return str(arquivo)


# --------------------------------------------------------------------- assinatura


def pem_da_publica(base64_spki):
    linhas = [base64_spki[i:i + 64] for i in range(0, len(base64_spki), 64)]
    return "-----BEGIN PUBLIC KEY-----\n" + "\n".join(linhas) + "\n-----END PUBLIC KEY-----\n"


def assinar(caminho_privada, dados, destino):
    proc = subprocess.run([_openssl(), "pkeyutl", "-sign", "-inkey", caminho_privada,
                           "-rawin", "-in", str(dados), "-out", str(destino)],
                          capture_output=True)
    if proc.returncode != 0:
        falhar(SAIDA_USO, "o openssl nao assinou os bytes (codigo %d); nada foi gravado no saida"
               % proc.returncode)
    assinatura = destino.read_bytes()
    if len(assinatura) != 64:
        falhar(SAIDA_USO, "a assinatura saiu com %d bytes e o Ed25519 da 64" % len(assinatura))
    return assinatura


def conferir_assinatura(publica_pem, dados, assinatura):
    proc = subprocess.run([_openssl(), "pkeyutl", "-verify", "-pubin", "-inkey", str(publica_pem),
                           "-rawin", "-in", str(dados), "-sigfile", str(assinatura)],
                          capture_output=True)
    return proc.returncode == 0


def montar_envelope(payload, assinatura):
    corpo = ('{"payload":"' + base64.b64encode(payload).decode("ascii")
             + '","signature":"' + base64.b64encode(assinatura).decode("ascii") + '"}')
    bruto = corpo.encode("ascii")
    if len(bruto) > TETO_DO_CORPO:
        falhar(SAIDA_CONTRATO, "o manifesto veio grande demais (%d bytes, teto %d)"
               % (len(bruto), TETO_DO_CORPO))
    return bruto


# --------------------------------------------------------------------- app


def classes_do_app(dir_classes, pedida_na_linha):
    """Classes do canal do app: as pedidas, ou compiladas da arvore agora."""
    pronto = (dir_classes / "br" / "com" / "caracore" / "eco" / "atualizacao"
              / "VerificadorDeCanal.class")
    if pronto.is_file():
        return dir_classes
    if pedida_na_linha:
        falhar(SAIDA_USO, "as classes do app pedidas em %s nao estao la" % dir_classes)
    if not shutil.which("javac"):
        falhar(SAIDA_USO, "nao achei o javac para compilar o canal do app e conferir o manifesto "
                          "de ponta a ponta")
    fontes = sorted((PACOTE_APP / "atualizacao").glob("*.java"))
    fontes += sorted((PACOTE_APP / "comum").glob("*.java"))
    dir_classes.mkdir(parents=True, exist_ok=True)
    proc = subprocess.run(["javac", "--release", "8", "-encoding", "UTF-8", "-Xlint:-options",
                           "-d", str(dir_classes)] + [str(f) for f in fontes], capture_output=True)
    if proc.returncode != 0 or not pronto.is_file():
        falhar(SAIDA_CONTRATO, "nao compilei o canal do app (%d fontes) para conferir o manifesto"
               % len(fontes))
    return dir_classes


def conferir_com_o_app(corpo, dir_classes, pedida_na_linha):
    """Ultima maos: o verificador do app de verdade sobre os bytes que viram arquivo."""
    classes = classes_do_app(dir_classes, pedida_na_linha)
    conferidor = PASSOS / "ConferidorDoCanal.java"
    conferidor.write_text(CONFERIDOR, encoding="ascii", newline="\n")
    para_conferir = PASSOS / "manifesto-para-conferencia.bin"
    para_conferir.parent.mkdir(parents=True, exist_ok=True)
    para_conferir.write_bytes(corpo)
    proc = subprocess.run(["java", "-cp", str(classes), str(conferidor), str(para_conferir)],
                          capture_output=True)
    saida = proc.stdout.decode("utf-8", "replace").strip()
    if proc.returncode != 0:
        falhar(SAIDA_CONTRATO, "o verificador do app recusou o manifesto que ia virar o arquivo:\n"
               "        " + (saida or "(sem saida)"))
    for linha in saida.splitlines():
        print("  " + linha)
    print("  [ok] o verificador do app aceitou este envelope")


def gravar(caminho, corpo):
    destino = Path(caminho)
    destino.parent.mkdir(parents=True, exist_ok=True)
    destino.write_bytes(corpo)
    volta = destino.read_bytes()
    if volta != corpo:
        falhar(SAIDA_CONTRATO, "o arquivo gravado nao e identico ao que foi conferido")
    return destino


# --------------------------------------------------------------------- linha de comando


def argumentador():
    parser = argparse.ArgumentParser(
        prog="assinar_manifesto_do_canal.py",
        description="Assina o latest.json do canal de atualizacao do CaraCore Eco.",
        epilog="A chave privada nunca e impressa nem copiada: so o caminho dela entra no openssl.")
    parser.add_argument("--apk", required=True, help="caminho do pacote da release")
    parser.add_argument("--version-code", type=int, required=True)
    parser.add_argument("--version-name", required=True)
    parser.add_argument("--tag", required=True, help="etiqueta da release (ex.: v1.0.6)")
    parser.add_argument("--published-at", required=True, help="2026-12-09T21:39:57Z")
    parser.add_argument("--min-version-code", type=int, default=None,
                        help="padrao: o proprio versionCode (nao bloqueia downgrade)")
    parser.add_argument("--notas", default="", help="releaseNotes opcional")
    parser.add_argument("--saida", default=None, help="padrao: out/canal-assinatura/latest.json")
    parser.add_argument("--chave", default=None, help="privada do canal (senao, ECO_CHANNEL_KEY_PATH)")
    parser.add_argument("--sha256-esperado", default=None, help="confere o sha256 medido contra este")
    parser.add_argument("--tamanho-esperado", type=int, default=None, help="confere o tamanho em bytes")
    parser.add_argument("--esperar-payload", default=None,
                        help="arquivo de referencia: o payload tem de ser identico byte a byte")
    parser.add_argument("--publica-do-app", default=None,
                        help="so para provas de variante da casa: publica a conferir (arquivo ou base64)")
    parser.add_argument("--classes-app", default=None,
                        help="so para provas de variante: diretorio com as classes do app")
    return parser


def main(argv=None):
    args = argumentador().parse_args(argv)
    try:
        return rodar(args)
    except Parada as parada:
        return parada.codigo
    except KeyboardInterrupt:
        print("[FALHA] interrompido; nada foi gravado no saida")
        return SAIDA_USO


def rodar(args):
    version_name = args.version_name
    version_code = args.version_code
    min_code = version_code if args.min_version_code is None else args.min_version_code

    if args.tag != "v" + version_name:
        print("[aviso] a etiqueta %s nao e v%s; o endereco do pacote sai da etiqueta, "
              "confira se e a que vai ao ar" % (args.tag, version_name))

    print("[1/5] medindo o pacote")
    nome, tamanho, sha = medir_apk(args.apk, version_name, args.sha256_esperado,
                                   args.tamanho_esperado)
    apk_url = BASE_DA_RELEASE + args.tag + "/" + nome
    campos = {
        "appId": APP_ID,
        "channel": CANAL,
        "versionCode": version_code,
        "versionName": version_name,
        "apkUrl": apk_url,
        "sha256": sha,
        "sizeBytes": tamanho,
        "publishedAt": args.published_at,
        "minVersionCode": min_code,
    }
    print("  apk            = %s" % nome)
    print("  tamanho apk    = %d B" % tamanho)
    print("  sha256 apk     = %s" % sha)
    print("  versionCode    = %d / versionName %s" % (version_code, version_name))
    print("  minVersionCode = %d" % min_code)
    print("  publishedAt    = %s" % args.published_at)
    print("  apkUrl         = %s" % apk_url)

    print("[2/5] conferindo as regras do app antes de assinar")
    conferir_contrato(campos, args.notas)
    print("  [ok] os nove campos passam no ManifestoEco (appId, channel, versionCode, "
          "versionName, apkUrl, sha256, sizeBytes, publishedAt, minVersionCode)")

    print("[3/5] montando o payload canonico")
    payload = montar_payload(campos, args.notas)
    print("  bytes do payload = %d" % len(payload))
    if args.esperar_payload:
        referencia = Path(args.esperar_payload)
        if not referencia.is_file():
            falhar(SAIDA_USO, "o arquivo de referencia do payload nao existe: %s" % referencia)
        esperado = referencia.read_bytes()
        if esperado != payload:
            falhar(SAIDA_CONTRATO,
                   "o payload nao e identico byte a byte a %s (esperado %d B, montado %d B)"
                   % (referencia, len(esperado), len(payload)))
        print("  [ok] identico byte a byte a %s (%d B)" % (referencia.name, len(payload)))

    print("[4/5] assinando com a chave do canal")
    caminho_privada = conferir_chave(args)
    PASSOS.mkdir(parents=True, exist_ok=True)
    arquivo_payload = PASSOS / "payload.bin"
    arquivo_payload.write_bytes(payload)
    publica = normalizar_publica(publica_esperada(args))
    arquivo_publica = PASSOS / "publica-da-casa.pem"
    arquivo_publica.write_text(pem_da_publica(publica), encoding="ascii", newline="\n")
    arquivo_assinatura = PASSOS / "assinatura.bin"
    assinatura = assinar(caminho_privada, arquivo_payload, arquivo_assinatura)
    print("  bytes assinados   = %d" % len(payload))
    print("  bytes assinatura  = %d" % len(assinatura))
    if not conferir_assinatura(arquivo_publica, arquivo_payload, arquivo_assinatura):
        falhar(SAIDA_CONTRATO, "a assinatura nao confere com a publica da casa; nada foi gravado "
                               "no saida")
    print("  [ok] a assinatura confere com a publica da casa")

    print("[5/5] conferindo com o verificador do app e gravando")
    corpo = montar_envelope(payload, assinatura)
    print("  bytes do envelope = %d" % len(corpo))
    pedida_na_linha = args.classes_app is not None
    dir_classes = Path(args.classes_app) if pedida_na_linha else PASSOS / "app"
    conferir_com_o_app(corpo, dir_classes, pedida_na_linha)

    saida = Path(args.saida) if args.saida else PASSOS / "latest.json"
    destino = gravar(saida, corpo)
    print("  [ok] gravado: %s (%d B)" % (destino, len(corpo)))
    print()
    print("[assinador do canal] manifesto pronto para ir a release %s." % args.tag)
    print("        Publicar e pedido a parte: gh release upload %s \"%s\" --clobber"
          % (args.tag, destino))
    return SAIDA_GRAVOU


if __name__ == "__main__":
    sys.exit(main())