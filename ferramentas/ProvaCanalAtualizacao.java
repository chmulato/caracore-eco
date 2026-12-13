// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import br.com.caracore.eco.atualizacao.ChaveDoCanal;
import br.com.caracore.eco.atualizacao.ConferenciaDePacote;
import br.com.caracore.eco.atualizacao.DescodificadorBase64;
import br.com.caracore.eco.atualizacao.FichaDaLoja;
import br.com.caracore.eco.atualizacao.ManifestoEco;
import br.com.caracore.eco.atualizacao.OrdemDeInstalacao;
import br.com.caracore.eco.atualizacao.PacoteValidado;
import br.com.caracore.eco.atualizacao.PlanejadorDeCanal;
import br.com.caracore.eco.atualizacao.RecusaCanal;
import br.com.caracore.eco.atualizacao.VerificadorDeCanal;
import br.com.caracore.eco.comum.ConviteDaCasa;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

/**
 * Prova do canal de atualizacao: manifesto assinado, conferencia do pacote e
 * entrega ao instalador do Android.
 *
 * O que este programa faz, em linguagem de loja: monta um anuncio de versao
 * nova como o gateway monta, assina com uma chave que foi jogada fora, e
 * confere se o programa do celular aceita so o que esta certo. Depois escreve
 * um pacote de mentirinha na pasta privada, troca um byte dentro dele e mostra
 * que o arquivo e apagado antes de virar opcao de instalar. No fim, confere se
 * o app continua funcionando sem internet.
 *
 * O que isto NAO prova, e precisa estar escrito:
 * - nada de rede: o pedido em api.caracore.com.br passou a ter dono no codigo
 *   em 28/11/2026, o ClienteDeCanal, cuja cartilha JUnit roda contra um
 *   servidor em 127.0.0.1. Este instrumento nao abre soquete: aqui o corpo do
 *   canal e um arquivo de texto na maquina;
 * - nada de chave da casa nesta maquina: o par Ed25519 desta prova e descartavel,
 *   gerado e apagado a cada execucao. Desde 05/12/2026 a arvore traz a publica
 *   oficial colada em ChaveDoCanal, e a privada correspondente nao existe aqui; a
 *   secao 9 prova que a chave embutida abre a guarda e que o que ela nao assinou
 *   continua de fora. Linha vazia e texto colado errado seguem conferidos por
 *   variante, em ferramentas/chave/;
 * - nada de instalacao de verdade: a tela do instalador e do Android, e a
 *   troca de certificado com o app instalado so pode ser conferida num
 *   aparelho;
 * - nada de link simbolico para fora da pasta privada: a guarda de caminho
 *   esta no codigo e funciona no que a bancada consegue montar (nome com
 *   barra, com "..", com dois pontos).
 *
 * Codigo de saida: 0 = tudo verde; 1 = promessa quebrada; 2 = faltou o JDK com
 * Ed25519 (gerar o par descartavel) ou nao deu para criar a pasta de prova.
 */
public final class ProvaCanalAtualizacao {

    private static final String HOST_DA_CASA = "https://download.caracore.com.br/eco/";
    private static final String URL_BOA = HOST_DA_CASA + "caracore-eco-1.1.0.apk";
    private static final String PUBLICADO_BOA = "2026-12-01T14:00:00Z";
    private static final String HEX_64 = repeat("a", 64);
    private static final String ZERO_HEX = repeat("0", 64);

    private static int total;
    private static int falhas;
    private static final List<String> rodape = new ArrayList<String>();

    private static KeyPair par;
    private static VerificadorDeCanal verificador;

    private static File pastaPrivada;
    private static int pacotesEscritos;
    private static int recusasNomeadas;
    private static int guardasComCampo;
    private static int guardasSemCampo;

    private ProvaCanalAtualizacao() {
    }

    public static void main(String[] args) {
        System.out.println("== CaraCore Eco - prova do canal de atualizacao (manifesto + pacote + instalacao) ==");
        try {
            par = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            System.out.println("[FALHA] este JDK nao tem Ed25519 (precisa de JDK 15 ou mais novo): "
                    + e.getMessage());
            System.out.println("        sem o par descartavel nao da para conferir assinatura, e a prova inteira para aqui.");
            System.exit(2);
        }
        verificador = new VerificadorDeCanal(par.getPublic());
        System.out.println("chave da prova: par Ed25519 descartavel, gerado agora e jogado fora no fim (publico "
                + par.getPublic().getEncoded().length + " bytes, algoritmo " + ChaveDoCanal.ALGORITMO + ")");

        pastaPrivada = new File(System.getProperty("java.io.tmpdir"), "eco-canal-" + System.currentTimeMillis());
        if (!pastaPrivada.mkdirs()) {
            System.out.println("[FALHA] nao deu para criar a pasta de prova em " + pastaPrivada);
            System.exit(2);
        }
        System.out.println("pasta privada de prova: " + pastaPrivada.getAbsolutePath());
        System.out.println();

        secao("1 ida e volta com assinatura real", new Runnable() {
            public void run() {
                assinaturaReal();
            }
        });
        secao("2 o espelho aberto nao manda em nada", new Runnable() {
            public void run() {
                espelhoAberto();
            }
        });
        secao("3 guardas de formato, uma recusa por motivo", new Runnable() {
            public void run() {
                guardasDeFormato();
            }
        });
        secao("4 portao de versao (downgrade e repeticao)", new Runnable() {
            public void run() {
                portaoDeVersao();
            }
        });
        secao("5 conferencia do pacote na pasta privada", new Runnable() {
            public void run() {
                conferenciaDoPacote();
            }
        });
        secao("6 a mesma conta do SHA256SUMS.txt", new Runnable() {
            public void run() {
                linhaDeSomas();
            }
        });
        secao("7 ordem de instalacao", new Runnable() {
            public void run() {
                ordemDeInstalacao();
            }
        });
        secao("8 cadencia local-first, sem identificador do aparelho", new Runnable() {
            public void run() {
                cadencia();
            }
        });
        secao("9 a chave publica oficial da casa esta colada no app", new Runnable() {
            public void run() {
                chaveEmbutida();
            }
        });
        secao("10 loja e gateway: o mesmo arquivo pelas duas portas", new Runnable() {
            public void run() {
                lojaEGateway();
            }
        });
        secao("11 cartao do aplicativo e vitrine: as mesmas palavras sobre a linha CSO",
                new Runnable() {
                    public void run() {
                        cartaoEsuperficiePublica();
                    }
                });
        secao("12 o modelo de latest.json da release, sem chave real e sem rede", new Runnable() {
            public void run() {
                modeloDoManifesto();
            }
        });

        limpar(pastaPrivada);

        System.out.println("-- o que a bancada viu, em linguagem de loja --");
        for (int i = 0; i < rodape.size(); i++) {
            System.out.println(rodape.get(i));
        }
        System.out.println();
        System.out.println("pacotes escritos na pasta de prova: " + pacotesEscritos + " | recusas com motivo nomeado: "
                + recusasNomeadas);
        System.out.println("verificacoes: " + total + " | falhas: " + falhas);
        System.out.println(falhas == 0 ? "PORTAO VERDE" : "PORTAO VERMELHO");
        System.exit(falhas == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------------ 1

    private static void assinaturaReal() {
        String corpo = envelope(payload("1.1.0", 2, 1, HEX_64, 2048576L, URL_BOA, PUBLICADO_BOA));
        ManifestoEco m = verificarManifestoOuPerder(corpo);
        verificar("o corpo assinado virou manifesto", m != null, "");
        if (m == null) {
            return;
        }
        verificar("todos os campos prometidos voltam do payload assinado",
                "eco".equals(m.appId()) && "stable".equals(m.canal()) && m.versionCode() == 2
                        && "1.1.0".equals(m.versionName()) && URL_BOA.equals(m.apkUrl())
                        && HEX_64.equals(m.sha256()) && m.sizeBytes() == 2048576L
                        && m.minVersionCode() == 1 && m.publicadoEmMs() > 0L,
                "code=" + m.versionCode() + " size=" + m.sizeBytes() + " min=" + m.minVersionCode());
        verificar("publishedAt vira o mesmo instante, nao importa o fuso da maquina",
                m.publicadoEmMs() == 1_796_133_600_000L,
                "ms=" + m.publicadoEmMs() + " (esperado 1796133600000 = 2026-12-01 14:00 GMT)");
        verificar("o texto que a tela mostra traz a versao e o anuncio",
                m.paraExibir().contains("1.1.0") && m.paraExibir().contains(PUBLICADO_BOA), m.paraExibir());

        // A assinatura e sobre os bytes que chegaram. As tres adulteracoes
        // abaixo tem o mesmo tamanho de envelope e de assinatura, cada uma
        // tocando um ponto diferente do caminho.
        String pBoa = payload("1.1.0", 2, 1, HEX_64, 2048576L, URL_BOA, PUBLICADO_BOA);
        String assinado = envelope(pBoa);
        verificar("um payload trocado por baixo da assinatura recusa",
                recusou(trocarPayload(assinado, pBoa.replace("\"1.1.0\"", "\"9.9.9\"")), "signature"), "");
        verificar("um byte diferente dentro do payload assinado recusa",
                recusou(mutarBase64(assinado, "payload"), "signature"), "");
        verificar("um byte diferente dentro da assinatura recusa",
                recusou(mutarBase64(assinado, "signature"), "signature"), "");
        verificar("o envelope diz qual chave assinou, sem que isso valha nada",
                "eco-2026-11".equals(verificador.chaveIdDoEnvelope(bytes(assinado))),
                verificador.chaveIdDoEnvelope(bytes(assinado)));
        nota("a", "o anuncio de versao nova so vale se a assinatura bate sobre os bytes que chegaram: "
                + "1 manifesto aceito e as tres adulteracoes recusadas");
    }

    // ------------------------------------------------------------------ 2

    private static void espelhoAberto() {
        // o envelope montado por `envelope()` sempre traz o espelho aberto com
        // valores maldosos (999 / 9.9.9 / exemplo.com). Se o app lesse do
        // espelho, estas tres linhas abaixo estariam vermelhas.
        ManifestoEco m = verificarManifestoOuPerder(envelope(
                payload("1.1.0", 2, 1, HEX_64, 2048576L, URL_BOA, PUBLICADO_BOA)));
        verificar("o numero de versao vem do payload assinado, nao do espelho",
                m != null && m.versionCode() == 2, m == null ? "null" : "code=" + m.versionCode());
        verificar("o nome de versao vem do payload assinado", m != null && "1.1.0".equals(m.versionName()),
                m == null ? "null" : m.versionName());
        verificar("o endereco do pacote vem do payload assinado",
                m != null && URL_BOA.equals(m.apkUrl()), m == null ? "null" : m.apkUrl());
        verificar("a soma que a tela nunca mostra tambem nao vem do espelho",
                m != null && HEX_64.equals(m.sha256()), m == null ? "null" : m.sha256());
        nota("b", "o gateway publica um espelho aberto para quem so quer exibir; o app le so o que esta "
                + "assinado, entao um arquivo trocado no servidor nao muda a tela nem o download");
    }

    // ------------------------------------------------------------------ 3

    private static void guardasDeFormato() {
        String boa = envelope(payload("1.1.0", 2, 1, HEX_64, 2048576L, URL_BOA, PUBLICADO_BOA));
        String pBoa = payload("1.1.0", 2, 1, HEX_64, 2048576L, URL_BOA, PUBLICADO_BOA);

        esperarRecusa("corpo vazio do canal recusa", "", "nao devolveu nada", new byte[0]);
        esperarRecusa("corpo que nao e JSON recusa", "", "nao e JSON", bytes("isto nao e json"));
        esperarRecusa("corpo que e lista, nao objeto, recusa", "", "nao e um objeto JSON", bytes("[]"));
        esperarRecusa("corpo maior que o teto de 64 KiB recusa", "", "grande demais",
                bytes(boa.substring(0, boa.length() - 1) + ",\"lixo\":\"" + repeat("a", 70 * 1024) + "\"}"));
        esperarRecusa("envelope sem payload recusa", "payload", "sem o campo",
                bytes("{\"signature\":\"" + b64("x".getBytes(StandardCharsets.UTF_8)) + "\"}"));
        esperarRecusa("envelope sem signature recusa", "signature", "sem o campo",
                bytes("{\"payload\":\"" + b64(pBoa.getBytes(StandardCharsets.UTF_8)) + "\"}"));
        esperarRecusa("payload que nao e base64 recusa", "payload", "nao e base64",
                bytes("{\"payload\":\"%%% nao base64 %%%\",\"signature\":\"" + assinaturaDe(pBoa) + "\"}"));
        // o que a casa assina e base64 de uma linha so; um corpo com quebras
        // dentro do texto cai antes de chegar na decodificacao, e a frase que
        // sai e a do leitor de JSON, nao a do base64.
        esperarRecusa("payload quebrado em linhas dentro do envelope recusa", "", "controle dentro de texto",
                bytes("{\"payload\":\"" + quebraEmLinhas(b64(pBoa.getBytes(StandardCharsets.UTF_8)))
                        + "\",\"signature\":\"" + assinaturaDe(pBoa) + "\"}"));

        esperarRecusaPayload("appId de outro produto recusa", "appId",
                pBoa.replace("\"appId\":\"eco\"", "\"appId\":\"gaspar\""), "de outro produto");
        esperarRecusaPayload("channel errado recusa", "channel",
                pBoa.replace("\"channel\":\"stable\"", "\"channel\":\"beta\""), "outro canal");
        esperarRecusaPayload("falta um campo obrigatorio e a recusa diz qual", "versionName",
                semCampo(pBoa, "versionName"), "obrigatorio ausente");
        esperarRecusaPayload("versionCode zero nao e versao", "versionCode",
                pBoa.replace("\"versionCode\":2", "\"versionCode\":0"), "maior que zero");
        esperarRecusaPayload("versionCode fracionario recusa", "versionCode",
                pBoa.replace("\"versionCode\":2", "\"versionCode\":2.5"), "fracao");
        esperarRecusaPayload("sizeBytes negativo recusa", "sizeBytes",
                pBoa.replace("\"sizeBytes\":2048576", "\"sizeBytes\":-1"), "maior que zero");
        esperarRecusaPayload("sha256 curto recusa", "sha256",
                pBoa.replace(HEX_64, repeat("a", 63)), "64 caracteres");
        esperarRecusaPayload("sha256 com letra maiuscula recusa", "sha256",
                pBoa.replace(HEX_64, repeat("A", 64)), "hexadecimal minusculo");
        esperarRecusaPayload("sha256 com caractere que nao e hex recusa", "sha256",
                pBoa.replace(HEX_64, repeat("z", 64)), "hexadecimal minusculo");
        esperarRecusaPayload("pacote por http recusa", "apkUrl",
                pBoa.replace(URL_BOA, URL_BOA.replace("https://", "http://")), "endereco cifrado");
        esperarRecusaPayload("pacote de endereco que nao e da casa recusa", "apkUrl",
                pBoa.replace(URL_BOA, "https://exemplo.com.br/eco.apk"), "nao e da casa");
        esperarRecusaPayload("consulta na URL do pacote recusa", "apkUrl",
                pBoa.replace(URL_BOA, URL_BOA + "?imei=123456789"), "consulta nem fragmento");
        esperarRecusaPayload("fragmento na URL do pacote recusa", "apkUrl",
                pBoa.replace(URL_BOA, URL_BOA + "#x"), "consulta nem fragmento");
        esperarRecusaPayload("publishedAt sem o Z de Greenwich recusa", "publishedAt",
                pBoa.replace(PUBLICADO_BOA, "2026-12-01T14:00:00"), "formato");
        esperarRecusaPayload("publishedAt com dia que nao existe recusa", "publishedAt",
                pBoa.replace(PUBLICADO_BOA, "2026-13-45T99:99:99Z"), "instante valido");
        esperarRecusaPayload("minVersionCode maior que a versao anunciada recusa", "minVersionCode",
                pBoa.replace("\"minVersionCode\":1", "\"minVersionCode\":7"),
                "mais nova do que a que ele anuncia");
        esperarRecusaPayload("campo repetido no mesmo objeto recusa", "",
                pBoa.replaceFirst("\"channel\":\"stable\"", "\"channel\":\"stable\",\"channel\":\"stable\""),
                "repetido");

        String comChaveDuplicada = envelope(pBoa.replaceFirst("\"channel\":\"stable\"",
                "\"channel\":\"stable\",\"channel\":\"stable\""));
        verificar("campo repetido no envelope inteiro tambem e recusado",
                recusou(comChaveDuplicada, "channel"), "");
        ManifestoEco m = verificarManifestoOuPerder(boa);
        verificar("o que esta certo e aceito antes das recusas", m != null, "");
        verificar("toda recusa de campo aponta o nome do campo, menos as tres de envelope",
                guardasSemCampo == 3, "com campo: " + guardasComCampo + ", sem campo: " + guardasSemCampo);
        nota("c", "cada promessa do manifesto tem uma recusa com o proprio nome: "
                + (guardasComCampo + guardasSemCampo) + " formatos errados recusados, " + guardasComCampo
                + " deles apontando o campo na frase");
    }

    // ------------------------------------------------------------------ 4

    private static void portaoDeVersao() {
        ManifestoEco m = verificarManifestoOuPerder(envelope(
                payload("1.1.0", 2, 1, HEX_64, 2048576L, URL_BOA, PUBLICADO_BOA)));
        verificar("versao 2 e mais nova que a 1 que esta no aparelho",
                m != null && m.eMaisNovaQue(1), "");
        verificar("versao 2 nao e mais nova que a 2", m != null && !m.eMaisNovaQue(2), "");
        verificar("versao 2 nao e mais nova que a 5 (o aparelho esta na frente)",
                m != null && !m.eMaisNovaQue(5), "");
        verificar("abaixo do minimo o aparelho e empurrado para atualizar",
                m != null && m.estaAbaixoDoMinimo(0), "");
        verificar("na minima nao se incomoda com nada", m != null && !m.estaAbaixoDoMinimo(1), "");
        verificar("a mesma versao que ja existe e dita como repetida, nao como novidade",
                m != null && m.eAVersaoQueJaExiste(2), "");
        nota("d", "o anuncio nao vira instalacao sozinho: quem ve a novidade e o aparelho que esta atras, "
                + "e o bloqueio de downgrade vem do minVersionCode assinado");
    }

    // ------------------------------------------------------------------ 5

    private static void conferenciaDoPacote() {
        byte[] bytesDoPacote = pacoteDe(4096);
        String sha = sha256Hex(bytesDoPacote);
        ConferenciaDePacote conferencia = new ConferenciaDePacote(pastaPrivada);

        escrever("caracore-eco-1.1.0.apk", bytesDoPacote);
        ManifestoEco m = verificarManifestoOuPerder(envelope(
                payload("1.1.0", 2, 1, sha, bytesDoPacote.length, URL_BOA, PUBLICADO_BOA)));
        PacoteValidado pacote = null;
        try {
            pacote = conferencia.conferirEOuDescartar("caracore-eco-1.1.0.apk", m);
        } catch (RecusaCanal e) {
            verificar("o pacote certo passou na conferencia", false, e.toString());
        }
        verificar("o pacote com a soma anunciada vira prova de pacote valido", pacote != null
                && pacote.tamanho() == bytesDoPacote.length && sha.equals(pacote.sha256())
                && "1.1.0".equals(pacote.versao()), pacote == null ? "null" : pacote.toString());

        // adulteracao que nao muda o tamanho: so a soma percebe.
        escrever("pacote-trocado.apk", bytesDoPacote);
        byte[] adulterado = bytesDoPacote.clone();
        adulterado[17] = (byte) (adulterado[17] ^ 0x5A);
        escrever("pacote-trocado.apk", adulterado);
        ManifestoEco prometeOriginal = verificarManifestoOuPerder(envelope(
                payload("1.1.0", 2, 1, sha, bytesDoPacote.length, URL_BOA, PUBLICADO_BOA)));
        String motivo = null;
        try {
            conferencia.conferirEOuDescartar("pacote-trocado.apk", prometeOriginal);
        } catch (RecusaCanal e) {
            motivo = e.campo() + ": " + e.getMessage();
        }
        verificar("um byte trocado dentro do pacote recusa pela soma", "sha256".equals(campoDe(motivo)),
                motivo);
        verificar("o pacote recusado saiu da pasta privada",
                !new File(pastaPrivada, "pacote-trocado.apk").exists(), "");

        // tamanho diferente do anunciado: recusa antes de ler o arquivo todo.
        escrever("pacote-curto.apk", pacoteDe(1024));
        motivo = null;
        try {
            conferencia.conferirEOuDescartar("pacote-curto.apk", prometeOriginal);
        } catch (RecusaCanal e) {
            motivo = e.campo() + ": " + e.getMessage();
        }
        verificar("tamanho que nao bate com o anunciado recusa por sizeBytes", "sizeBytes".equals(campoDe(motivo)),
                motivo);
        verificar("o pacote de tamanho errado tambem foi descartado",
                !new File(pastaPrivada, "pacote-curto.apk").exists(), "");

        // o nome do arquivo nao pode apontar para fora da pasta privada.
        File fora = new File(pastaPrivada.getParentFile(), "eco-canal-fora-" + System.nanoTime() + ".txt");
        escreverEm(fora, "nao me apague".getBytes(StandardCharsets.UTF_8));
        String[] nomesHostis = {"..\\..\\" + fora.getName(), "../" + fora.getName(),
                pastaPrivada.getName() + "/" + fora.getName(), fora.getName() + ":$DATA"};
        int recusadosSemTocar = 0;
        for (int i = 0; i < nomesHostis.length; i++) {
            try {
                conferencia.conferirEOuDescartar(nomesHostis[i], prometeOriginal);
            } catch (RecusaCanal e) {
                if (e.campo() != null && e.campo().length() > 0) {
                    recusadosSemTocar++;
                }
            }
        }
        verificar("nome de arquivo que aponta para fora da pasta e recusado antes de abrir",
                recusadosSemTocar == nomesHostis.length, recusadosSemTocar + " de " + nomesHostis.length);
        verificar("e o arquivo que estava fora continua onde estava", fora.exists(), fora.getAbsolutePath());

        verificar("a pasta que a conferencia protege e a pasta privada recebida",
                pastaPrivada.equals(conferencia.pasta()), "");

        fora.delete();
        nota("e", "o pacote baixado e conferido byte a byte na pasta privada do app, e o que nao confere "
                + "e apagado la mesmo, sem virar botao de instalar");
    }

    // ------------------------------------------------------------------ 6

    private static void linhaDeSomas() {
        byte[] bytesDoPacote = pacoteDe(2048);
        String sha = sha256Hex(bytesDoPacote);
        escrever("caracore-eco-2.0.0.apk", bytesDoPacote);
        ConferenciaDePacote conferencia = new ConferenciaDePacote(pastaPrivada);

        String linha = sha + "  caracore-eco-2.0.0.apk";
        ConferenciaDePacote.LinhaDeSoma lida = ConferenciaDePacote.lerLinhaDeSoma(linha);
        verificar("a linha no formato do sha256sum -c e lida",
                sha.equals(lida.sha256()) && "caracore-eco-2.0.0.apk".equals(lida.nome()), lida.toString());
        verificar("o arquivo confere contra a linha de somas",
                conferencia.conferirContraLinhaDeSomas("caracore-eco-2.0.0.apk", lida), "");
        verificar("o modo binario do GNU (*arquivo) tambem e aceito",
                conferencia.conferirContraLinhaDeSomas("caracore-eco-2.0.0.apk",
                        ConferenciaDePacote.lerLinhaDeSoma(sha + " *caracore-eco-2.0.0.apk")), "");
        verificar("linha que aponta para outro nome nao confere o arquivo",
                !conferencia.conferirContraLinhaDeSomas("caracore-eco-2.0.0.apk",
                        ConferenciaDePacote.lerLinhaDeSoma(sha + "  outro-arquivo.apk")), "");
        verificar("linha com caminho em vez de nome e recusada", recusouLinha(sha + "  dist/x.apk"), "");
        verificar("linha sem separador entre a soma e o nome e recusada", recusouLinha(sha + "x.apk"), "");
        verificar("linha com a soma truncada e recusada", recusouLinha(sha.substring(0, 60) + "  x.apk"), "");

        // a cadeia fechada: a mesma soma nos dois caminhos (manifesto assinado e
        // o manifesto de texto que a casa publica no dist/).
        ManifestoEco m = verificarManifestoOuPerder(envelope(
                payload("2.0.0", 3, 1, sha, bytesDoPacote.length,
                        HOST_DA_CASA + "caracore-eco-2.0.0.apk", PUBLICADO_BOA)));
        verificar("a promessa assinada e a linha do SHA256SUMS.txt apontam para os mesmos bytes",
                m != null && sha.equals(m.sha256()) && sha.equals(lida.sha256()), sha.substring(0, 12) + "...");

        List<ConferenciaDePacote.LinhaDeSoma> arquivo = ConferenciaDePacote.lerArquivoDeSomas(
                "# comentario\n\n" + linha + "\n" + repeat("b", 64) + "  outro.apk\n");
        verificar("o arquivo de somas inteiro e lido, pulando comentario e linha vazia", arquivo.size() == 2,
                "linhas=" + arquivo.size());
        nota("f", "quem baixou o pacote pode conferir pelo caminho de texto (SHA256SUMS.txt) e pelo caminho "
                + "assinado: os dois mostram a mesma soma para os mesmos " + bytesDoPacote.length + " bytes");
    }

    // ------------------------------------------------------------------ 7

    private static void ordemDeInstalacao() {
        byte[] bytesDoPacote = pacoteDe(512);
        String sha = sha256Hex(bytesDoPacote);
        escrever("para-instalar.apk", bytesDoPacote);
        ManifestoEco m = verificarManifestoOuPerder(envelope(
                payload("1.1.0", 2, 1, sha, bytesDoPacote.length, URL_BOA, PUBLICADO_BOA)));
        PacoteValidado pacote = new ConferenciaDePacote(pastaPrivada).conferirEOuDescartar("para-instalar.apk", m);
        String uri = "content://" + OrdemDeInstalacao.AUTORIDADE_DO_PROVEDOR + "/apk/para-instalar.apk";
        OrdemDeInstalacao ordem = new OrdemDeInstalacao(uri, pacote);
        verificar("o pacote conferido vira ordem de instalacao pelo provedor do proprio app",
                OrdemDeInstalacao.ACAO_INSTALAR.equals(ordem.acao())
                        && OrdemDeInstalacao.TIPO_PACOTE.equals(ordem.tipoMime())
                        && uri.equals(ordem.uri()), ordem.paraExibir());
        verificar("a concessao de leitura e a tarefa nova sao as duas flags",
                ordem.flagsDeConcessao().length == 2
                        && OrdemDeInstalacao.CONCESSAO_DE_LEITURA.equals(ordem.flagsDeConcessao()[0])
                        && OrdemDeInstalacao.NOVA_TAREFA.equals(ordem.flagsDeConcessao()[1]), "");
        verificar("a linha que a pessoa le traz a versao, sem hash nem endereco",
                ordem.paraExibir().contains("1.1.0") && !ordem.paraExibir().contains(sha)
                        && !ordem.paraExibir().contains("download.caracore") && !ordem.paraExibir().contains("content:"),
                ordem.paraExibir());

        verificar("um file:// e recusado: o Android nao deixa entregar arquivo privado assim",
                recusouOrdem("file:///" + pastaPrivada.getAbsolutePath().replace('\\', '/') + "/para-instalar.apk",
                        pacote), "");
        verificar("a autoridade de outro app e recusada",
                recusouOrdem("content://br.com.outro.app.fileprovider/apk/para-instalar.apk", pacote), "");
        verificar("um endereco que nao aponta para o arquivo conferido e recusado",
                recusouOrdem("content://" + OrdemDeInstalacao.AUTORIDADE_DO_PROVEDOR + "/apk/qualquer-coisa.apk",
                        pacote), "");
        verificar("sem pacote nao ha ordem: o construtor recusa o nulo",
                recusouOrdemComPacoteNulo(uri), "");

        verificar("quem esta fora do pacote nao forja uma validacao: pacote nao tem construtor publico",
                semConstrutorPublico(PacoteValidado.class), nomesDeConstrutores(PacoteValidado.class));
        verificar("quem esta fora do pacote nao forja um manifesto: manifesto tambem nao tem",
                semConstrutorPublico(ManifestoEco.class), nomesDeConstrutores(ManifestoEco.class));
        nota("g", "nao existe, no codigo, o caminho 'pedir para instalar sem ter conferido': o objeto que a "
                + "tela entrega ao instalador so nasce dentro da conferencia");
    }

    // ------------------------------------------------------------------ 8

    private static void cadencia() {
        long hora = 3_600_000L;
        long minuto = 60_000L;
        long t = 1_796_133_600_000L;
        PlanejadorDeCanal plano = new PlanejadorDeCanal();
        verificar("na primeira abertura do app, a cadencia libera conferir", plano.horaDeConferir(t), "");
        plano.registrarTentativaSemResposta(t);
        verificar("sem resposta, o mesmo minuto nao e repetido", !plano.horaDeConferir(t + minuto / 2),
                "falta " + plano.faltaParaConferirMs(t + minuto / 2) + " ms");
        verificar("tentativa sem resposta comeca o atraso em 15 min",
                plano.atrasoAtualMs() == PlanejadorDeCanal.ATRASO_INICIAL_MS, "" + plano.atrasoAtualMs());
        verificar("quem aperta o botao nao espera os 15 min, mas espera o piso de 1 min",
                !plano.pedidoManualLibera(t + minuto / 2) && plano.pedidoManualLibera(t + minuto), "");
        for (int i = 0; i < 12; i++) {
            plano.registrarTentativaSemResposta(t + (i + 1) * hora);
        }
        verificar("tentativa sem resposta para de crescer em 1 hora, nao em 1 dia",
                plano.atrasoAtualMs() == PlanejadorDeCanal.ATRASO_MAXIMO_FALHA_MS,
                "atraso=" + plano.atrasoAtualMs() / 60000L + " min");

        PlanejadorDeCanal quieto = new PlanejadorDeCanal();
        quieto.registrarConferencia(t, false);
        verificar("conferencia sem novidade marca o primeiro atraso em 15 min",
                quieto.atrasoAtualMs() == PlanejadorDeCanal.ATRASO_INICIAL_MS
                        && !quieto.horaDeConferir(t + 14 * minuto) && quieto.horaDeConferir(t + 15 * minuto),
                "atraso=" + quieto.atrasoAtualMs() + " ms");
        quieto.registrarConferencia(t + 15 * minuto, false);
        verificar("duas conferencias iguais dobram o atraso para 30 min",
                quieto.atrasoAtualMs() == 2 * PlanejadorDeCanal.ATRASO_INICIAL_MS, "" + quieto.atrasoAtualMs());
        for (int i = 0; i < 12; i++) {
            quieto.registrarConferencia(t + (i + 2) * hora, false);
        }
        verificar("o atraso cresce ate o teto de um dia e para de crescer ali",
                quieto.atrasoAtualMs() == PlanejadorDeCanal.ATRASO_MAXIMO_MS && quieto.estaNoTetoDeAtraso(),
                "atraso=" + quieto.atrasoAtualMs() / 3_600_000L + " h, tentativas=" + quieto.tentativasSemNovidade());
        quieto.registrarConferencia(t + 30 * hora, true);
        verificar("quando chega novidade, o atraso volta a ser curto",
                quieto.atrasoAtualMs() == PlanejadorDeCanal.ATRASO_INICIAL_MS && quieto.tentativasSemNovidade() == 0,
                "" + quieto.atrasoAtualMs());

        PlanejadorDeCanal relogioTorto = new PlanejadorDeCanal();
        relogioTorto.registrarConferencia(t, false);
        verificar("relogio que voltou atras nao tranca a checagem por dias",
                relogioTorto.horaDeConferir(t - 24 * hora), "");

        String url = PlanejadorDeCanal.enderecoDoManifesto();
        verificar("o endereco do canal e fixo e assinado por ninguem alem da casa",
                "https://github.com/chmulato/caracore-eco/releases/latest/download/latest.json"
                        .equals(url), url);
        verificar("o endereco do canal nao leva consulta, fragmento ou dado do aparelho",
                url.indexOf('?') < 0 && url.indexOf('#') < 0 && !url.contains("imei") && !url.contains("token"),
                url);
        verificar("o canal nao pergunta a api.github.com: e ativo de release, um arquivo estatico",
                !url.contains("api.github.com") && url.indexOf("https://") == 0, url);
        verificar("a linha de estado do canal nao expoe caminho, hash nem chave",
                plano.paraExibir().indexOf("C:\\") < 0 && plano.paraExibir().indexOf(HEX_64) < 0,
                plano.paraExibir());
        nota("h", "sem internet o Eco trabalha igual: a checagem e por tempo, nunca por bloqueio, e nenhum "
                + "dado do aparelho viaja no endereco do canal");
    }

    // ------------------------------------------------------------------ 9

    private static void chaveEmbutida() {
        String oficial = "MCowBQYDK2VwAyEAv68HAImJisMxehn8H9phSPxXa9GZ1cfp0TfDkiqwXMY=";
        verificar("a chave publica oficial da casa esta embutida no app",
                ChaveDoCanal.haChaveEmbutida() && oficial.equals(ChaveDoCanal.CHAVE_PUBLICA_BASE64),
                "base64 com " + ChaveDoCanal.CHAVE_PUBLICA_BASE64.length() + " caracteres");
        PublicKey daCasa = null;
        String motivo = null;
        try {
            daCasa = ChaveDoCanal.chavePublicaDoApp();
        } catch (RecusaCanal e) {
            motivo = e.getMessage();
        }
        verificar("com a linha preenchida, o app devolve a chave em vez de recusar",
                daCasa != null && daCasa.getEncoded().length == 44
                        && ("EdDSA".equals(daCasa.getAlgorithm())
                                || "Ed25519".equals(daCasa.getAlgorithm())),
                daCasa == null ? String.valueOf(motivo)
                        : "algoritmo=" + daCasa.getAlgorithm()
                                + " bytes=" + daCasa.getEncoded().length);
        String motivo2 = null;
        try {
            VerificadorDeCanal.doApp();
        } catch (RecusaCanal e) {
            motivo2 = e.getMessage();
        }
        verificar("o verificador do aplicativo nasce com a chave da casa", motivo2 == null,
                String.valueOf(motivo2));
        verificar("chave embutida nao e aprovacao por padrao: o que a casa nao assinou continua de fora",
                !appAceitaCorpoDeOutraChave(), "");

        // o formato que estava colado na constante: publica em base64 (X.509 DER).
        String base64 = b64(par.getPublic().getEncoded());
        PublicKey deVolta = ChaveDoCanal.deBase64(base64);
        verificar("a chave publica do formato que a casa embutiu e lida de volta",
                deVolta != null && java.util.Arrays.equals(deVolta.getEncoded(), par.getPublic().getEncoded()),
                "algoritmo=" + deVolta.getAlgorithm() + " base64=" + base64.length() + " caracteres");
        verificar("a mesma chave lida de volta confere o manifesto do canal",
                new VerificadorDeCanal(deVolta).verificarManifesto(
                        bytes(envelope(payload("1.1.0", 2, 1, HEX_64, 2048576L, URL_BOA, PUBLICADO_BOA))))
                        .versionCode() == 2, "");
        String PEM = "-----BEGIN PUBLIC KEY-----\n" + quebraEmLinhas(base64) + "\n-----END PUBLIC KEY-----";
        verificar("colar a chave com as linhas do PEM tambem funciona (a cerca e ignorada)",
                ChaveDoCanal.deBase64(PEM) != null, "");
        verificar("uma chave truncada no meio do base64 e recusada com o motivo",
                recusouBase64(base64.substring(0, base64.length() - 8)), "");
        verificar("texto que nao e base64 no lugar da chave e recusado com o motivo",
                recusouBase64("nao e uma chave"), "");
        nota("i", "a publica oficial esta colada na arvore desde 05/12/2026, e a privada nao existe "
                + "aqui: o que nao for assinado por ela fica de fora, medido na linha de cima. Os estados "
                + "de linha vazia e de texto colado errado seguem conferidos por variante, em "
                + "ferramentas/chave/, porque na arvore aquele caminho nao e mais alcancavel.");
    }

    // ------------------------------------------------------------------ 10

    /**
     * Loja e gateway sao duas portas para o mesmo arquivo. Esta sessao confere
     * tres coisas: que o endereco que o codigo monta e o endereco que o gateway
     * publica (escritos separados, sem um copiar do outro), que o anuncio na
     * loja so vale se for o arquivo canonico daquela versao, e que as superficies
     * escritas da casa -- a pagina do produto e o contrato de `dist/` -- nao
     * prometem um endereco diferente nem um botao para o que nao existe.
     *
     * O que isto nao prova: que o arquivo esta la. `dist/` esta vazio de
     * proposito, e a sessao confere justamente que a pagina diz isso.
     */
    private static void lojaEGateway() {
        verificar("o endereco que o codigo monta e o endereco que o gateway publica",
                URL_BOA.equals(FichaDaLoja.urlOficial("1.1.0")),
                "codigo: " + FichaDaLoja.urlOficial("1.1.0") + " | gateway: " + URL_BOA);
        verificar("o nome do arquivo na loja e o nome desta versao",
                "caracore-eco-1.1.0.apk".equals(FichaDaLoja.nomeDoPacote("1.1.0")),
                FichaDaLoja.nomeDoPacote("1.1.0"));

        ManifestoEco m = verificarManifestoOuPerder(envelope(
                payload("1.1.0", 2, 1, HEX_64, 2048576L, URL_BOA, PUBLICADO_BOA)));
        verificar("o pacote anunciado vem da loja da casa",
                m != null && FichaDaLoja.ehHostDaLoja(hostDe(m.apkUrl())), m == null ? "null" : m.apkUrl());
        verificar("o anuncio e o arquivo canonico da versao que ele mesmo anuncia",
                m != null && FichaDaLoja.urlOficial(m.versionName()).equals(m.apkUrl()),
                m == null ? "null" : "versionName=" + m.versionName() + " url=" + m.apkUrl());

        String pBoa = payload("1.1.0", 2, 1, HEX_64, 2048576L, URL_BOA, PUBLICADO_BOA);
        esperarRecusaPayload("outro arquivo no mesmo host da loja recusa", "apkUrl",
                pBoa.replace(URL_BOA, HOST_DA_CASA + "promocao.apk"), "arquivo canonico");
        esperarRecusaPayload("o pacote da loja fora do caminho da linha Eco recusa", "apkUrl",
                pBoa.replace(URL_BOA, "https://download.caracore.com.br/gaspar/caracore-eco-1.1.0.apk"),
                "arquivo canonico");
        esperarRecusaPayload("versao anunciada que nao bate com o nome do arquivo recusa", "apkUrl",
                payload("2.0.0", 3, 1, HEX_64, 2048576L, URL_BOA, PUBLICADO_BOA), "arquivo canonico");

        String ativoDoRepo = "https://github.com/chmulato/caracore-eco/releases/download/v1.1.0/eco-android.apk";
        ManifestoEco fora = verificarManifestoOuPerder(envelope(
                payload("1.1.0", 2, 1, HEX_64, 2048576L, ativoDoRepo, PUBLICADO_BOA)));
        verificar("a ancora e so da loja: ativo de release do repositorio continua aceito",
                fora != null && ativoDoRepo.equals(fora.apkUrl()),
                fora == null ? "recusado" : fora.apkUrl());

        verificar("versionName com barra nao gera nome de pacote", recusouNome("1.1/0", "versionName"), "");
        verificar("versionName com salto de pasta recusa", recusouNome("1.0/../x", "versionName"), "");
        verificar("versionName com espaco recusa", recusouNome("1.0 beta", "versionName"), "");
        verificar("versionName vazio recusa", recusouNome("", "versionName"), "");
        verificar("versionName com 41 caracteres (limite 40) recusa",
                recusouNome(repeat("9", 41), "versionName"), "");

        String pagina = arquivoDeTexto(new File("docs/index.html"));
        String contrato = arquivoDeTexto(new File("dist/README.md"));
        verificar("a vitrine foi lida da arvore (o instrumento roda da raiz do repo)",
                pagina.length() > 0, "docs/index.html tem " + pagina.length() + " caracteres");
        verificar("o contrato de dist/ foi lido da arvore",
                contrato.length() > 0, "dist/README.md tem " + contrato.length() + " caracteres");
        verificar("a vitrine nomeia a loja da casa pelo host canonico",
                pagina.contains(FichaDaLoja.HOST_DA_LOJA), FichaDaLoja.HOST_DA_LOJA);
        verificar("a vitrine nomeia o caminho da linha Eco",
                pagina.contains(FichaDaLoja.CAMINHO_DA_LOJA), FichaDaLoja.CAMINHO_DA_LOJA);
        verificar("a vitrine tem o campo padronizado da versao",
                pagina.contains("data-campo=\"versao\""), "");
        verificar("a vitrine tem o campo padronizado do tamanho",
                pagina.contains("data-campo=\"tamanho\""), "");
        verificar("a vitrine tem o campo padronizado da soma SHA-256",
                pagina.contains("data-campo=\"sha256\"") && pagina.contains("SHA-256"), "");
        verificar("a vitrine tem o campo padronizado da impressao digital do certificado",
                pagina.contains("data-campo=\"certificado\"") && pagina.contains("CERT-FINGERPRINT"), "");
        verificar("a vitrine tem o campo padronizado da data de publicacao",
                pagina.contains("data-campo=\"publicado\""), "");
        verificar("a vitrine tem o campo padronizado de como instalar",
                pagina.contains("data-campo=\"instalar\""), "");
        verificar("a vitrine nao carrega nada de outro servidor (nada de script, fonte ou imagem externa)",
                contagemDe(pagina, "<script") == 0 && contagemDe(pagina, "src=\"http") == 0
                        && contagemDe(pagina, "@import") == 0 && contagemDe(pagina, "<link rel=\"stylesheet\"") == 0,
                "script=" + contagemDe(pagina, "<script") + " src=http=" + contagemDe(pagina, "src=\"http")
                        + " @import=" + contagemDe(pagina, "@import"));
        int pacotesEmDist = pacotesEmDist();
        verificar("o contrato de dist/ nomeia os dois arquivos que acompanham o pacote",
                contrato.contains(FichaDaLoja.ARQUIVO_DE_SOMAS)
                        && contrato.contains(FichaDaLoja.ARQUIVO_DE_CERTIFICADO), "");
        verificar("enquanto nao ha pacote, a vitrine se declara sem pacote e nao tem link de download",
                contagemDe(pagina, ".apk\"") == 0
                        && (pacotesEmDist > 0 || pagina.contains("data-estado=\"sem-pacote\"")),
                "pacotes em dist/: " + pacotesEmDist + " | terminam em .apk dentro de aspas: "
                        + contagemDe(pagina, ".apk\""));
        nota("j", "a loja e o gateway apontam para o mesmo arquivo, e a pagina diz a verdade sobre o que "
                + "ainda nao existe: " + pacotesEmDist + " pacote(s) em dist/, nenhum link de download na vitrine");
    }

    // ------------------------------------------------------------------ 11

    /**
     * O cartao de convite do aplicativo e a vitrine publicada sao duas superficies
     * que o mesmo visitante pode ler no mesmo dia: uma no aparelho, outra no
     * navegador. Esta sessao confere que elas apontam para os mesmos enderecos,
     * repetem os mesmos rotulos de status e a mesma data-alvo, e que nenhuma das
     * duas usa vocabulario que a casa nao publica ("Release Candidate",
     * "lancamento final"). A regra vem da decisao do dono em docs/00 secao 12.8:
     * o rotulo e o do CSO, lido na superficie dele.
     *
     * Como o codigo do aplicativo e ASCII e a pagina e prosa com acento, a
     * comparacao de texto dobra os acentos da pagina ({@link #semAcento}) antes de
     * procurar. O que nao dobra: os dois separadores do selo sao diferentes de
     * proposito (a pagina usa um ponto medio, o codigo um travessao), entao a
     * assercao pega a parte substantiva do rotulo, nao a linha inteira.
     *
     * O que isto nao prova: o pixel nem o navegador. Nenhuma tela roda aqui, e o
     * fato de as paginas do CSO estarem no ar (HTTP 200) e medido fora deste
     * instrumento, com curl, na caixa V-39; aqui e texto conferindo texto.
     */
    private static void cartaoEsuperficiePublica() {
        String pagina = arquivoDeTexto(new File("docs/index.html"));
        String paginaDobrada = semAcento(pagina);
        String cartao = textoDoCartaoInteiro();

        verificar("a vitrine foi lida da arvore para a comparacao com o cartao",
                pagina.length() > 0, "docs/index.html tem " + pagina.length() + " caracteres");
        verificar("o endereco da Frotas que o cartao abre e o mesmo href da vitrine",
                pagina.contains(ConviteDaCasa.enderecoOficial(ConviteDaCasa.Frente.FROTAS)),
                ConviteDaCasa.enderecoOficial(ConviteDaCasa.Frente.FROTAS));
        verificar("o endereco de disponibilidade do Transportes que o cartao abre e o mesmo href da vitrine",
                pagina.contains(ConviteDaCasa.enderecoOficial(ConviteDaCasa.Frente.TRANSPORTES)),
                ConviteDaCasa.enderecoOficial(ConviteDaCasa.Frente.TRANSPORTES));
        verificar("os dois nomes longos de gestao aparecem na vitrine letra por letra igual ao cartao",
                paginaDobrada.contains(ConviteDaCasa.nomeDa(ConviteDaCasa.Frente.FROTAS))
                        && paginaDobrada.contains(ConviteDaCasa.nomeDa(ConviteDaCasa.Frente.TRANSPORTES)),
                ConviteDaCasa.nomeDa(ConviteDaCasa.Frente.FROTAS) + " | "
                        + ConviteDaCasa.nomeDa(ConviteDaCasa.Frente.TRANSPORTES));
        verificar("o rotulo da Frotas diz 'em producao' nas duas superficies",
                paginaDobrada.contains("em producao")
                        && ConviteDaCasa.seloDa(ConviteDaCasa.Frente.FROTAS).contains("em producao"),
                ConviteDaCasa.seloDa(ConviteDaCasa.Frente.FROTAS));
        verificar("o rotulo do Transportes diz 'Em desenvolvimento' nas duas superficies",
                paginaDobrada.contains("Em desenvolvimento")
                        && ConviteDaCasa.seloDa(ConviteDaCasa.Frente.TRANSPORTES).contains("Em desenvolvimento"),
                ConviteDaCasa.seloDa(ConviteDaCasa.Frente.TRANSPORTES));
        verificar("a data-alvo 08/11/2028 esta escrita nas duas superficies",
                pagina.contains("08/11/2028")
                        && ConviteDaCasa.seloDa(ConviteDaCasa.Frente.TRANSPORTES).contains("08/11/2028"),
                "vitrine e cartao");
        verificar("nenhuma das duas superficies escreve 'Release Candidate'",
                paginaDobrada.indexOf("Release Candidate") < 0 && cartao.indexOf("Release Candidate") < 0,
                "pagina=" + contagemDe(paginaDobrada, "Release Candidate")
                        + " cartao=" + contagemDe(cartao, "Release Candidate"));
        verificar("nenhuma das duas superficies escreve 'lancamento final', com ou sem acento",
                paginaDobrada.indexOf("lancamento final") < 0 && cartao.indexOf("lancamento final") < 0,
                "pagina=" + contagemDe(paginaDobrada, "lancamento final")
                        + " cartao=" + contagemDe(cartao, "lancamento final"));
        verificar("as duas superficies afirmam que o Eco funciona sozinho, sem contratacao",
                paginaDobrada.contains("funciona sozinho")
                        && ConviteDaCasa.linhaDeIndependencia().contains("nao exige conta"),
                ConviteDaCasa.linhaDeIndependencia());
        verificar("o cartao aberto nao escreve .apk nem manda baixar, e a vitrine segue sem link de download",
                cartao.indexOf(".apk") < 0 && cartao.indexOf("baixe") < 0
                        && contagemDe(pagina, ".apk\"") == 0,
                "cartao .apk=" + contagemDe(cartao, ".apk") + " | vitrine .apk entre aspas="
                        + contagemDe(pagina, ".apk\""));
        verificar("host que imita o da casa e recusado pela ancora do convite antes de qualquer clique",
                recusouHostImitado(), "esperava RecusaConvite com campo url");
        nota("k", "o que o cartao do aplicativo escreve sobre a linha CSO e o que a vitrine "
                + "publica: os mesmos dois enderecos, os mesmos rotulos e a mesma data-alvo; "
                + "o vocabulario interno de canal nao aparece em nenhum dos dois");
    }

    /** Todas as linhas do cartao aberto, em uma string so, para comparar com a pagina. */
    private static String textoDoCartaoInteiro() {
        StringBuilder sb = new StringBuilder();
        for (String linha : ConviteDaCasa.linhasVisiveis(ConviteDaCasa.Estado.ABERTO)) {
            sb.append(linha).append('\n');
        }
        return sb.toString();
    }

    private static boolean recusouHostImitado() {
        try {
            ConviteDaCasa.ancorarNaCasa("https://cso.caracore.com.br.promo.example/");
            return false;
        } catch (br.com.caracore.eco.comum.RecusaConvite esperada) {
            return "url".equals(esperada.campo());
        }
    }

    // ------------------------------------------------------------------ 12

    /**
     * O modelo de {@code latest.json} que mora em
     * {@code ferramentas/exemplos/latest.exemplo.json}: a estrutura do ativo que
     * a release publica, conferida na arvore, sem chave real e sem abrir soquete.
     *
     * A recusa e a aceitacao aparecem juntas por um motivo de honestidade. O
     * verificador confere a assinatura ANTES de abrir o payload: um modelo com um
     * campo errado seria recusado por "signature" e a bancada diria "so falta
     * assinar" sem ter lido nada. Entao o mesmo byte reassinado com o par
     * descartavel tem de passar, e so depois disso os dez campos sao conferidos.
     *
     * O modelo tem recuo, para gente ler. Que o espaco entre os campos do
     * envelope nao quebra nada se prova pelo proprio lugar da recusa: ela cai em
     * "signature", e nao em "nao e JSON". O que nao pode ter espaco e o payload
     * assinado, conferido abaixo na forma canonica.
     */
    private static void modeloDoManifesto() {
        File arquivo = new File("ferramentas/exemplos/latest.exemplo.json");
        String corpo = arquivoDeTexto(arquivo);
        verificar("o modelo de latest.json existe na arvore e e legivel", corpo.length() > 0, arquivo.getPath());
        if (corpo.length() == 0) {
            return;
        }
        byte[] cru = bytes(corpo);
        verificar("o modelo cabe no teto de corpo do canal", cru.length <= VerificadorDeCanal.LIMITE_CORPO_MANIFESTO,
                cru.length + " bytes lidos num teto de " + VerificadorDeCanal.LIMITE_CORPO_MANIFESTO);
        verificar("o modelo e ASCII por byte", bytesForaDoAscii(cru) == 0,
                bytesForaDoAscii(cru) + " bytes com a metade alta do byte ligada");
        verificar("o modelo nao tem caractere quebrado", corpo.indexOf('\uFFFD') < 0,
                "primeira ocorrencia na posicao " + corpo.indexOf('\uFFFD'));
        conferirRecusa("com a placeholder no lugar da assinatura o app recusa e diz o campo", "signature",
                "assinatura", cru);
        verificar("o key_id do modelo se anuncia como exemplo, nao como a chave da casa",
                "eco-2026-11-exemplo".equals(verificador.chaveIdDoEnvelope(cru)),
                "key_id lido: \"" + verificador.chaveIdDoEnvelope(cru) + "\"");
        int chave = corpo.indexOf("\"payload\"");
        verificar("o modelo traz o payload dentro do envelope", chave >= 0,
                chave < 0 ? "nao ha campo payload" : "posicao " + chave);
        if (chave < 0) {
            return;
        }
        int doisPontos = corpo.indexOf(':', chave);
        int abre = corpo.indexOf('"', doisPontos);
        int fecha = corpo.indexOf('"', abre + 1);
        verificar("o payload do modelo vem em texto entre aspas, depois de dois-pontos",
                doisPontos > chave && abre > doisPontos && fecha > abre,
                "chave " + chave + " | dois-pontos " + doisPontos + " | aspas " + abre + "/" + fecha);
        if (abre <= doisPontos || fecha <= abre) {
            return;
        }
        byte[] assinados;
        try {
            assinados = DescodificadorBase64.decodificar(corpo.substring(abre + 1, fecha));
        } catch (RuntimeException e) {
            verificar("o payload do modelo e base64 legivel", false, e.getClass().getSimpleName() + ": " + e.getMessage());
            return;
        }
        String texto = new String(assinados, StandardCharsets.UTF_8);
        verificar("o payload esta na forma canonica, sem espaco depois da virgula nem dos dois-pontos",
                texto.indexOf(", ") < 0 && texto.indexOf(": ") < 0 && texto.indexOf('\n') < 0,
                "virgula " + texto.indexOf(", ") + " | dois-pontos " + texto.indexOf(": ") + " | quebra "
                        + texto.indexOf('\n'));
        verificar("os campos do payload vao na ordem do contrato", campoForaDaOrdem(texto) < 0,
                "quebra a ordem a partir da posicao " + campoForaDaOrdem(texto));
        String reAssinado = "{\"payload\":\"" + b64(assinados) + "\",\"signature\":\"" + assinaturaDe(texto)
                + "\",\"key_id\":\"eco-2026-11\"}";
        ManifestoEco m = verificarManifestoOuPerder(reAssinado);
        if (m == null) {
            return;
        }
        verificar("reassinado, o modelo e o Eco do canal stable na versao 2 / 1.1.0, minimo 1",
                "eco".equals(m.appId()) && "stable".equals(m.canal()) && m.versionCode() == 2
                        && "1.1.0".equals(m.versionName()) && m.minVersionCode() == 1,
                m.appId() + " / " + m.canal() + " / code " + m.versionCode() + " / name " + m.versionName()
                        + " / min " + m.minVersionCode());
        verificar("a URL do modelo e a ancora da loja para esta versao",
                URL_BOA.equals(m.apkUrl()) && FichaDaLoja.urlOficial("1.1.0").equals(m.apkUrl()), m.apkUrl());
        verificar("o hash e o tamanho do modelo passam pelas guardas de formato",
                HEX_64.equals(m.sha256()) && m.sizeBytes() == 2048576L,
                "sha de " + m.sha256().length() + " hex | " + m.sizeBytes() + " bytes");
        verificar("a data e as notas do modelo chegam como texto para a tela",
                PUBLICADO_BOA.equals(m.publicadoEmTexto()) && m.publicadoEmMs() > 0L
                        && m.releaseNotes().length() > 0,
                m.publicadoEmTexto() + " | " + m.releaseNotes());
        nota("l", "o latest.json de exemplo da arvore tem a estrutura inteira e a assinatura trocada de "
                + "proposito: o app recusa por assinatura e aceita os mesmos bytes reassinados com a chave "
                + "descartavel da bancada. Falta so a chave real, e nenhum segredo foi tocado aqui.");
    }

    /** Quantos bytes caem fora do ASCII de sete bits. */
    private static int bytesForaDoAscii(byte[] cru) {
        int n = 0;
        for (int i = 0; i < cru.length; i++) {
            if ((cru[i] & 0x80) != 0) {
                n++;
            }
        }
        return n;
    }

    /** Posicao do campo que quebra a ordem canonica do payload, ou -1 quando a ordem e a do contrato. */
    private static int campoForaDaOrdem(String payload) {
        String[] ordem = {"appId", "channel", "versionCode", "versionName", "apkUrl", "sha256", "sizeBytes",
                "publishedAt", "minVersionCode", "releaseNotes"};
        int anterior = -1;
        for (int i = 0; i < ordem.length; i++) {
            int atual = payload.indexOf("\"" + ordem[i] + "\":");
            if (atual < 0 || atual < anterior) {
                return atual;
            }
            anterior = atual;
        }
        return -1;
    }

    // ------------------------------------------------------------------ ajuda

    private static String payload(String versionName, int versionCode, int minVersionCode, String sha,
            long size, String apkUrl, String publicadoEm) {
        return "{\"appId\":\"eco\",\"channel\":\"stable\",\"versionCode\":" + versionCode
                + ",\"versionName\":\"" + versionName + "\",\"apkUrl\":\"" + apkUrl + "\",\"sha256\":\"" + sha
                + "\",\"sizeBytes\":" + size + ",\"publishedAt\":\"" + publicadoEm + "\",\"minVersionCode\":"
                + minVersionCode + ",\"releaseNotes\":\"prova de bancada: nada aqui e pacote de verdade\"}";
    }

    /**
     * Envelope do gateway: payload e assinatura em base64, o key_id informativo
     * e -- de proposito -- o espelho aberto com valores maldosos.
     */
    private static String envelope(String payloadTexto) {
        return "{\"payload\":\"" + b64(payloadTexto.getBytes(StandardCharsets.UTF_8))
                + "\",\"signature\":\"" + assinaturaDe(payloadTexto)
                + "\",\"key_id\":\"eco-2026-11\""
                + ",\"versionCode\":999,\"versionName\":\"9.9.9\""
                + ",\"apkUrl\":\"https://exemplo.com/malicia.apk\",\"sha256\":\"" + ZERO_HEX + "\"}";
    }

    private static String assinaturaDe(String payloadTexto) {
        try {
            Signature s = Signature.getInstance(ChaveDoCanal.ALGORITMO);
            s.initSign(par.getPrivate());
            s.update(payloadTexto.getBytes(StandardCharsets.UTF_8));
            return b64(s.sign());
        } catch (Exception e) {
            throw new IllegalStateException("nao deu para assinar com a chave descartavel: " + e, e);
        }
    }

    /** Troca o payload do envelope sem trocar a assinatura: o ataque mais barato do mundo. */
    private static String trocarPayload(String envelopeTexto, String payloadNovo) {
        int inicio = envelopeTexto.indexOf("\"payload\":\"") + "\"payload\":\"".length();
        int fim = envelopeTexto.indexOf('"', inicio);
        return envelopeTexto.substring(0, inicio) + b64(payloadNovo.getBytes(StandardCharsets.UTF_8))
                + envelopeTexto.substring(fim);
    }

    /**
     * Troca uma letra do base64 de um campo, sem mexer no tamanho: e o byte
     * errado que um arquivo cortado ou um proxy ansioso produz, e a unica
     * coisa que percebe e a assinatura.
     */
    private static String mutarBase64(String envelopeTexto, String campo) {
        String chave = "\"" + campo + "\":\"";
        int inicio = envelopeTexto.indexOf(chave) + chave.length();
        int alvo = inicio + 4;
        char original = envelopeTexto.charAt(alvo);
        char trocado = original == 'B' ? 'C' : 'B';
        return new StringBuilder(envelopeTexto).replace(alvo, alvo + 1, String.valueOf(trocado)).toString();
    }

    private static String semCampo(String payloadTexto, String campo) {
        int inicio = payloadTexto.indexOf("\"" + campo + "\"");
        int virgulaAntes = payloadTexto.lastIndexOf(',', inicio);
        int virgulaDepois = payloadTexto.indexOf(',', inicio);
        return payloadTexto.substring(0, virgulaAntes + 1) + payloadTexto.substring(virgulaDepois + 1);
    }

    private static ManifestoEco verificarManifestoOuPerder(String corpo) {
        try {
            return verificador.verificarManifesto(bytes(corpo));
        } catch (RecusaCanal e) {
            verificar("o corpo valido foi aceito", false, e.toString());
            return null;
        }
    }

    private static void esperarRecusa(String nome, String campo, String motivoNaFrase, byte[] corpo) {
        conferirRecusa(nome, campo, motivoNaFrase, corpo);
    }

    private static void esperarRecusaPayload(String nome, String campo, String payloadMutado, String motivoNaFrase) {
        conferirRecusa(nome, campo, motivoNaFrase, bytes(envelope(payloadMutado)));
    }

    private static void conferirRecusa(String nome, String campo, String motivoNaFrase, byte[] corpo) {
        try {
            ManifestoEco m = verificador.verificarManifesto(corpo);
            verificar(nome, false, "aceitou o que deveria recusar: " + m);
        } catch (RecusaCanal e) {
            boolean campoBate = campo.length() == 0 || campo.equals(e.campo());
            boolean fraseBate = motivoNaFrase.length() == 0
                    || e.getMessage().toLowerCase(Locale.ROOT).contains(motivoNaFrase.toLowerCase(Locale.ROOT));
            if (e.campo().length() > 0) {
                guardasComCampo++;
                recusasNomeadas++;
            } else {
                guardasSemCampo++;
            }
            verificar(nome, campoBate && fraseBate, "recusa[" + e.campo() + "]: " + e.getMessage());
        } catch (RuntimeException e) {
            verificar(nome, false, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private static boolean recusou(String corpo, String campo) {
        try {
            verificador.verificarManifesto(bytes(corpo));
            return false;
        } catch (RecusaCanal e) {
            boolean bate = campo.equals(e.campo());
            if (bate) {
                recusasNomeadas++;
            }
            return bate;
        }
    }

    private static String campoDe(String motivo) {
        if (motivo == null) {
            return "";
        }
        int doisPontos = motivo.indexOf(':');
        return doisPontos < 0 ? "" : motivo.substring(0, doisPontos).trim();
    }

    private static boolean recusouLinha(String linha) {
        try {
            ConferenciaDePacote.lerLinhaDeSoma(linha);
            return false;
        } catch (RecusaCanal e) {
            return e.campo().length() > 0 || e.getMessage().length() > 0;
        }
    }

    private static boolean recusouOrdem(String uri, PacoteValidado pacote) {
        try {
            new OrdemDeInstalacao(uri, pacote);
            return false;
        } catch (RecusaCanal e) {
            return e.campo().length() > 0;
        }
    }

    private static boolean recusouOrdemComPacoteNulo(String uri) {
        try {
            new OrdemDeInstalacao(uri, null);
            return false;
        } catch (RecusaCanal e) {
            return "pacote".equals(e.campo());
        }
    }

    private static boolean recusouBase64(String texto) {
        try {
            return ChaveDoCanal.deBase64(texto) == null;
        } catch (RecusaCanal e) {
            return e.getMessage().indexOf("chave") >= 0;
        }
    }

    /**
     * O corpo assinado pelo par descartavel desta bancada passaria pelo
     * verificador do aplicativo? Com a publica oficial colada na arvore, a
     * resposta tem de ser nao: a assinatura nao bate, e nada de anuncio sai disso.
     */
    private static boolean appAceitaCorpoDeOutraChave() {
        try {
            VerificadorDeCanal.doApp().verificarManifesto(bytes(envelope(payload("1.1.0", 2, 1, HEX_64,
                    2048576L, URL_BOA, PUBLICADO_BOA))));
            return true;
        } catch (RecusaCanal e) {
            return false;
        } catch (IllegalStateException e) {
            return false;
        }
    }

    private static boolean semConstrutorPublico(Class<?> tipo) {
        Constructor[] construtores = tipo.getDeclaredConstructors();
        if (construtores.length != 1) {
            return false;
        }
        return !Modifier.isPublic(construtores[0].getModifiers());
    }

    private static String nomesDeConstrutores(Class<?> tipo) {
        Constructor[] construtores = tipo.getDeclaredConstructors();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < construtores.length; i++) {
            sb.append(Modifier.toString(construtores[i].getModifiers())).append(" ")
                    .append(construtores[i].getParameterTypes().length).append(" param; ");
        }
        return sb.toString().trim();
    }

    private static byte[] pacoteDe(int tamanho) {
        byte[] bytes = new byte[tamanho];
        for (int i = 0; i < tamanho; i++) {
            bytes[i] = (byte) ((i * 31 + 7) % 251);
        }
        return bytes;
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            return ConferenciaDePacote.paraHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("este JDK nao tem SHA-256", e);
        }
    }

    private static void escrever(String nome, byte[] bytes) {
        escreverEm(new File(pastaPrivada, nome), bytes);
        pacotesEscritos++;
    }

    private static void escreverEm(File arquivo, byte[] bytes) {
        FileOutputStream saida = null;
        try {
            saida = new FileOutputStream(arquivo);
            saida.write(bytes);
        } catch (IOException e) {
            throw new IllegalStateException("nao deu para escrever " + arquivo + ": " + e, e);
        } finally {
            if (saida != null) {
                try {
                    saida.close();
                } catch (IOException ignorada) {
                    // a bancada so quer saber se o arquivo existe para a proxima linha
                }
            }
        }
    }

    private static void limpar(File pasta) {
        File[] filhos = pasta.listFiles();
        if (filhos != null) {
            for (int i = 0; i < filhos.length; i++) {
                filhos[i].delete();
            }
        }
        pasta.delete();
    }

    private static byte[] bytes(String texto) {
        return texto.getBytes(StandardCharsets.UTF_8);
    }

    private static String b64(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static String quebraEmLinhas(String base64) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < base64.length(); i += 64) {
            sb.append(base64, i, Math.min(i + 64, base64.length())).append('\n');
        }
        return sb.toString();
    }

    private static String repeat(String pedaco, int vezes) {
        StringBuilder sb = new StringBuilder(pedaco.length() * vezes);
        for (int i = 0; i < vezes; i++) {
            sb.append(pedaco);
        }
        return sb.toString();
    }

    /** Host de uma URL ja aceita, em minusculo, para conferir a porta da rua. */
    private static String hostDe(String url) {
        try {
            String host = new java.net.URI(url).getHost();
            return host == null ? "" : host.toLowerCase(Locale.ROOT);
        } catch (java.net.URISyntaxException e) {
            return "";
        }
    }

    /** O nome de arquivo da loja nao pode ser qualquer texto: recusa e diz o campo. */
    private static boolean recusouNome(String versionName, String campo) {
        try {
            FichaDaLoja.nomeDoPacote(versionName);
            return false;
        } catch (RecusaCanal e) {
            return campo.equals(e.campo());
        }
    }

    /** Le um arquivo de texto da arvore, em UTF-8. Vazio quando nao esta la ou nao da para ler. */
    private static String arquivoDeTexto(File arquivo) {
        java.io.FileInputStream entrada = null;
        try {
            entrada = new java.io.FileInputStream(arquivo);
            java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
            byte[] bloco = new byte[8192];
            int lidos;
            while ((lidos = entrada.read(bloco)) > 0) {
                buffer.write(bloco, 0, lidos);
            }
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        } finally {
            if (entrada != null) {
                try {
                    entrada.close();
                } catch (IOException ignorada) {
                    // a leitura falhou e isso ja esta na contagem da assercao
                }
            }
        }
    }

    /** Quantas vezes um texto aparece dentro de outro, sem sobreposicao. */
    /**
     * Dobra os acentos do texto lido da pagina para comparar com o codigo, que e
     * ASCII por convencao da casa (BUILD.md, secao 9). NFD separa a letra do sinal
     * diacritico e o sinal sai da contagem: "Gestao" passa a caber em "Gestao".
     * Nada mais e alterado, e e por isso que o ponto medio do selo publicado nao
     * vira travessao: a assercao nunca pede a linha inteira.
     */
    private static String semAcento(String texto) {
        String dobrado = java.text.Normalizer.normalize(texto, java.text.Normalizer.Form.NFD);
        return dobrado.replaceAll("\\p{M}+", "");
    }

    private static int contagemDe(String texto, String agulha) {
        int n = 0;
        int i = texto.indexOf(agulha);
        while (i >= 0) {
            n++;
            i = texto.indexOf(agulha, i + agulha.length());
        }
        return n;
    }

    /** Pacotes Android que existe(m) em `dist/` agora, contado no disco. */
    private static int pacotesEmDist() {
        File[] filhos = new File("dist").listFiles();
        if (filhos == null) {
            return 0;
        }
        int n = 0;
        for (int i = 0; i < filhos.length; i++) {
            if (filhos[i].getName().endsWith(".apk")) {
                n++;
            }
        }
        return n;
    }

    private static void secao(String nome, Runnable corpo) {
        System.out.println("-- " + nome);
        try {
            corpo.run();
        } catch (Throwable t) {
            verificar(nome + " nao estourou no meio", false, t.getClass().getSimpleName() + ": " + t.getMessage());
        }
        System.out.println();
    }

    private static void verificar(String nome, boolean ok, String detalhe) {
        total++;
        if (!ok) {
            falhas++;
        }
        System.out.println((ok ? "  [ok]   " : "  [FALHA]") + " " + nome
                + (detalhe == null || detalhe.length() == 0 ? "" : "  (" + detalhe + ")"));
    }

    private static void nota(String caso, String texto) {
        rodape.add("  " + caso + " - " + texto);
    }
}
