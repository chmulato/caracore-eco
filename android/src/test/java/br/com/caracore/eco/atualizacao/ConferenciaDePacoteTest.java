// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;

public class ConferenciaDePacoteTest {

    @Rule
    public final TemporaryFolder temporaria = new TemporaryFolder();

    @Test
    public void pacoteComTamanhoEShaCorretosGeraProvaUsavelParaInstalacao() throws Exception {
        byte[] conteudo = "apk valido".getBytes(StandardCharsets.UTF_8);
        ManifestoEco manifesto = manifesto(conteudo);
        File arquivo = new File(temporaria.getRoot(), FichaDaLoja.nomeDoPacote(manifesto.versionName()));
        Files.write(arquivo.toPath(), conteudo);

        PacoteValidado pacote = new ConferenciaDePacote(temporaria.getRoot())
                .conferirEOuDescartar(arquivo.getName(), manifesto);
        OrdemDeInstalacao ordem = new OrdemDeInstalacao(
                "content://" + OrdemDeInstalacao.AUTORIDADE_DO_PROVEDOR + "/" + arquivo.getName(), pacote);

        assertEquals(arquivo, pacote.arquivo());
        assertEquals(manifesto.sha256(), pacote.sha256());
        assertEquals(OrdemDeInstalacao.ACAO_INSTALAR, ordem.acao());
        assertEquals("instalar a versao 1.0.1", ordem.paraExibir());
        assertEquals(OrdemDeInstalacao.TIPO_PACOTE, ordem.tipoMime());
    }

    @Test
    public void divergenciaDeTamanhoDescartaArquivoAntesDaValidacaoDoHash() throws Exception {
        byte[] esperado = "conteudo maior".getBytes(StandardCharsets.UTF_8);
        ManifestoEco manifesto = manifesto(esperado);
        File arquivo = new File(temporaria.getRoot(), FichaDaLoja.nomeDoPacote(manifesto.versionName()));
        Files.write(arquivo.toPath(), "curto".getBytes(StandardCharsets.UTF_8));

        try {
            new ConferenciaDePacote(temporaria.getRoot()).conferirEOuDescartar(arquivo.getName(), manifesto);
            fail("tamanho divergente deveria ser recusado");
        } catch (RecusaCanal e) {
            assertEquals("sizeBytes", e.campo());
            assertFalse(arquivo.exists());
        }
    }

    @Test
    public void divergenciaDeHashComMesmoTamanhoDescartaArquivo() throws Exception {
        byte[] esperado = "correto".getBytes(StandardCharsets.UTF_8);
        ManifestoEco manifesto = manifesto(esperado);
        File arquivo = new File(temporaria.getRoot(), FichaDaLoja.nomeDoPacote(manifesto.versionName()));
        Files.write(arquivo.toPath(), "trocado".getBytes(StandardCharsets.UTF_8));

        try {
            new ConferenciaDePacote(temporaria.getRoot()).conferirEOuDescartar(arquivo.getName(), manifesto);
            fail("hash divergente deveria ser recusado");
        } catch (RecusaCanal e) {
            assertEquals("sha256", e.campo());
            assertFalse(arquivo.exists());
        }
    }

    @Test
    public void nomeForaDaPastaPrivadaERecusadoSemApagarArquivoDeFora() throws Exception {
        File externo = new File(temporaria.getRoot().getParentFile(), "eco-pacote-nao-apagar.apk");
        Files.write(externo.toPath(), "nao tocar".getBytes(StandardCharsets.UTF_8));
        try {
            new ConferenciaDePacote(temporaria.getRoot()).conferirEOuDescartar("../eco-pacote-nao-apagar.apk",
                    manifesto("nao tocar".getBytes(StandardCharsets.UTF_8)));
            fail("caminho relativo deveria ser recusado");
        } catch (RecusaCanal e) {
            assertTrue(externo.exists());
        } finally {
            Files.deleteIfExists(externo.toPath());
        }
    }

    @Test
    public void linhaDeSomasConfereNomeEHashERecusaCaminho() throws Exception {
        byte[] conteudo = "apk".getBytes(StandardCharsets.UTF_8);
        String hash = ConferenciaDePacote.paraHex(MessageDigest.getInstance("SHA-256").digest(conteudo));
        File arquivo = new File(temporaria.getRoot(), "pacote.apk");
        Files.write(arquivo.toPath(), conteudo);
        ConferenciaDePacote conferencia = new ConferenciaDePacote(temporaria.getRoot());

        assertTrue(conferencia.conferirContraLinhaDeSomas("pacote.apk",
                ConferenciaDePacote.lerLinhaDeSoma(hash + "  pacote.apk")));
        assertFalse(conferencia.conferirContraLinhaDeSomas("outro.apk",
                ConferenciaDePacote.lerLinhaDeSoma(hash + "  pacote.apk")));
        try {
            ConferenciaDePacote.lerLinhaDeSoma(hash + "  ../pacote.apk");
            fail("nome com caminho deveria ser recusado");
        } catch (RecusaCanal esperado) {
            assertTrue(esperado.getMessage().contains("linha de soma"));
        }
    }

    @Test
    public void ordemDeInstalacaoExigeUriContentDoProvedorEDoArquivoConferido() throws Exception {
        byte[] conteudo = "apk valido".getBytes(StandardCharsets.UTF_8);
        ManifestoEco manifesto = manifesto(conteudo);
        File arquivo = new File(temporaria.getRoot(), FichaDaLoja.nomeDoPacote(manifesto.versionName()));
        Files.write(arquivo.toPath(), conteudo);
        PacoteValidado pacote = new ConferenciaDePacote(temporaria.getRoot())
                .conferirEOuDescartar(arquivo.getName(), manifesto);

        recusarOrdem("file:///privado/" + arquivo.getName(), pacote, "uri");
        recusarOrdem("content://outro.app/" + arquivo.getName(), pacote, "uri");
        recusarOrdem("content://" + OrdemDeInstalacao.AUTORIDADE_DO_PROVEDOR + "/outro.apk", pacote, "uri");
    }

    private static ManifestoEco manifesto(byte[] conteudo) throws Exception {
        String hash = ConferenciaDePacote.paraHex(MessageDigest.getInstance("SHA-256").digest(conteudo));
        String payload = "{\"appId\":\"eco\",\"channel\":\"stable\",\"versionCode\":2,"
                + "\"versionName\":\"1.0.1\",\"apkUrl\":\"" + FichaDaLoja.urlOficial("1.0.1")
                + "\",\"sha256\":\"" + hash + "\",\"sizeBytes\":" + conteudo.length
                + ",\"publishedAt\":\"2026-12-01T14:00:00Z\",\"minVersionCode\":1}";
        return ManifestoEco.dePayloadAssinado(payload.getBytes(StandardCharsets.UTF_8));
    }

    private static void recusarOrdem(String uri, PacoteValidado pacote, String campo) {
        try {
            new OrdemDeInstalacao(uri, pacote);
            fail("a ordem deveria ter sido recusada: " + uri);
        } catch (RecusaCanal e) {
            assertEquals(campo, e.campo());
        }
    }
}
