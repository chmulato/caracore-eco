// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import br.com.caracore.eco.dominio.PacoteSerialUsb.Codificacao;
import br.com.caracore.eco.dominio.PacoteSerialUsb.Decodificacao;
import br.com.caracore.eco.dominio.PacoteSerialUsb.Sorte;
import br.com.caracore.eco.dominio.PacoteSerialUsb.Tipo;

import org.junit.Test;

/**
 * A cartilha do quadro do USB-C: os bytes que a ponte troca com o periferico, na ordem certa e com a soma.
 *
 * O que esta cartilha segura, em linguagem de bancada: um quadro cortado ao meio pelo cabo tem de virar
 * "espera mais" e nao excecao; lixo antes da marca tem de sair byte por byte ate a marca aparecer; e uma soma
 * que nao bate jogou o quadro inteiro fora, porque deixar metade de um numero passar e pior do que nao ler
 * nada -- a loja contaria uma visita que a placa nunca afirmou.
 *
 * Por que o quadro e julgado sem periferico: o formato e a unica coisa que app e placa precisam conhecer
 * juntas antes de existir qualquer cabo. Se a conta de bytes morasse no adaptador de {@code UsbManager},
 * nenhuma bancada conseguiria provar o formato antes da primeira visita a loja com o aparelho na mochila.
 */
public class PacoteSerialUsbTest {

    private static final int TETO = 128;

    @Test
    public void oQuadroSaiNaOrdemQueACartilhaEscreve() {
        Codificacao sonda = PacoteSerialUsb.codificar(Tipo.SONDA, 7, null, TETO);

        assertTrue("a sonda da casa cabe no teto de 128: " + sonda.motivo(), sonda.ok());
        assertEquals("sonda nao tem payload: cabecalho, payload vazio e soma", 10, sonda.tamanho());
        byte[] q = sonda.bytes();
        assertEquals(PacoteSerialUsb.MARCA_1, q[0] & 0xFF);
        assertEquals(PacoteSerialUsb.MARCA_2, q[1] & 0xFF);
        assertEquals(PacoteSerialUsb.VERSAO_ATUAL, q[2] & 0xFF);
        assertEquals(Tipo.SONDA.codigo(), q[3] & 0xFF);
        assertEquals(0x00, q[4] & 0xFF);
        assertEquals(0x07, q[5] & 0xFF);
        assertEquals(0x00, q[6] & 0xFF);
        assertEquals("sonda nao anuncia payload", 0x00, q[7] & 0xFF);
        assertEquals("a soma e big-endian igual aos outros campos", 0x00, q[8] & 0xFF);
        assertEquals("69 + 67 + 1 + 1 + 7 = 145", 0x91, q[9] & 0xFF);
    }

    @Test
    public void aSequenciaEOComprimentoSaoBigEndian() {
        byte[] quadro = PacoteSerialUsb.codificar(Tipo.CALIBRAR, 0x1234, new byte[] { 1, 2, 3 }, TETO).bytes();

        assertEquals("cabecalho 8, payload 3, soma 2", 13, quadro.length);
        assertEquals(0x12, quadro[4] & 0xFF);
        assertEquals("a sequencia 0x1234 sai big-endian, nao de cabeca para baixo", 0x34, quadro[5] & 0xFF);
        assertEquals(0x00, quadro[6] & 0xFF);
        assertEquals(0x03, quadro[7] & 0xFF);
        assertEquals("o payload comeca logo depois do cabecalho", 0x01, quadro[8] & 0xFF);
        assertEquals(0x03, quadro[10] & 0xFF);
    }

    @Test
    public void todoQuadroEscritoVoltaPeloMesmoCaminho() {
        Tipo[] pedidos = { Tipo.SONDA, Tipo.CALIBRAR, Tipo.LER_LIMIAR, Tipo.STATUS };
        for (int i = 0; i < pedidos.length; i++) {
            byte[] payload = new byte[] { (byte) (i + 1), (byte) 0x7F, (byte) 0x80 };
            Codificacao codigo = PacoteSerialUsb.codificar(pedidos[i], i * 1000, payload, TETO);
            assertTrue("o pedido " + pedidos[i] + " nao saiu", codigo.ok());
            byte[] quadro = codigo.bytes();

            Decodificacao devolta = PacoteSerialUsb.decodificar(quadro, quadro.length, TETO);

            assertEquals("o proprio quadro foi recusado: " + devolta, Sorte.QUADRO, devolta.sorte());
            assertEquals(pedidos[i], devolta.pacote().tipo());
            assertEquals(i * 1000, devolta.pacote().sequencia());
            assertEquals(PacoteSerialUsb.VERSAO_SUPORTADA, devolta.pacote().versao());
            assertArrayEquals(payload, devolta.pacote().payload());
            assertEquals(3, devolta.pacote().payloadBytes());
            assertEquals("nada pode sobrar do buffer depois de um quadro inteiro", quadro.length,
                    devolta.consumir());
            assertNull("quadro honesto nao tem motivo de reclamacacao", devolta.motivo());
        }
    }

    @Test
    public void quadroCortadoAoMeioPediuEsperaSemJogarNadaFora() {
        byte[] quadro = PacoteSerialUsb.codificar(Tipo.STATUS, 1, new byte[] { 1, 2, 3, 4, 5, 6 }, TETO).bytes();
        assertEquals(16, quadro.length);

        assertEquals("sem byte nenhum, falta o cabecalho inteiro", 8, falta(quadro, 0));
        assertEquals("com a primeira marca sozinha, ainda falta o cabecalho", 7, falta(quadro, 1));
        assertEquals(1, falta(quadro, 7));
        assertEquals("com o cabecalho inteiro, a espera e do payload mais a soma", 8, falta(quadro, 8));
        assertEquals(1, falta(quadro, 15));

        assertEquals(Sorte.QUADRO, PacoteSerialUsb.decodificar(quadro, 16, TETO).sorte());
    }

    @Test
    public void lixoAntesDaMarcaSaiUmBytePorVez() {
        byte[] quadro = PacoteSerialUsb.codificar(Tipo.LER_LIMIAR, 9, null, TETO).bytes();
        byte[] bruto = juntar(new byte[] { 0x00, 0x45, 0x11 }, quadro);

        Decodificacao primeiro = PacoteSerialUsb.decodificar(bruto, bruto.length, TETO);
        assertEquals(Sorte.DESCARTAR, primeiro.sorte());
        assertEquals("o cano so pode perder um byte por vez", 1, primeiro.consumir());
        assertTrue("a espera nao avisou que perdeu um byte: " + primeiro.motivo(),
                primeiro.motivo().contains("um byte foi jogado fora para procurar a marca"));

        Decodificacao segundo = PacoteSerialUsb.decodificar(aPartirDe(bruto, 1), bruto.length - 1, TETO);
        assertEquals(Sorte.DESCARTAR, segundo.sorte());
        assertEquals(1, segundo.consumir());
        assertTrue("a marca partida nao foi dita: " + segundo.motivo(),
                segundo.motivo().contains("nao comecam com a marca do quadro")
                        && segundo.motivo().contains("69 17"));

        assertEquals(Sorte.DESCARTAR,
                PacoteSerialUsb.decodificar(aPartirDe(bruto, 2), bruto.length - 2, TETO).sorte());

        Decodificacao terceiro = PacoteSerialUsb.decodificar(aPartirDe(bruto, 3), bruto.length - 3, TETO);
        assertEquals("depois do lixo o quadro tinha de aparecer", Sorte.QUADRO, terceiro.sorte());
        assertEquals(Tipo.LER_LIMIAR, terceiro.pacote().tipo());
        assertEquals(9, terceiro.pacote().sequencia());
    }

    @Test
    public void versaoQueACasaNAoLeEEiTudoQueAPontePodeDizer() {
        byte[] quadro = cabecalho(2, Tipo.STATUS.codigo(), 0, 0);

        Decodificacao recusa = PacoteSerialUsb.decodificar(quadro, quadro.length, TETO);

        assertEquals(Sorte.DESCARTAR, recusa.sorte());
        assertEquals(1, recusa.consumir());
        assertTrue("a frase nao nomeia a versao: " + recusa.motivo(),
                recusa.motivo().contains("a placa falou na versao 2") && recusa.motivo().contains("so le 1"));
        assertNull(recusa.pacote());
    }

    @Test
    public void tipoQueACasaNaoConheceSaiPeloMesmoBuraco() {
        byte[] quadro = cabecalho(1, 0x7F, 0, 0);

        Decodificacao recusa = PacoteSerialUsb.decodificar(quadro, quadro.length, TETO);

        assertEquals(Sorte.DESCARTAR, recusa.sorte());
        assertEquals(1, recusa.consumir());
        assertTrue("a frase nao mostra o codigo desconhecido: " + recusa.motivo(),
                recusa.motivo().contains("um tipo que a casa nao conhece (127)"));
    }

    @Test
    public void quadroQueAnunciaMaisDoQueAPonteAceitaNaoEntra() {
        byte[] quadro = cabecalho(1, Tipo.STATUS.codigo(), 3, 400);

        Decodificacao recusa = PacoteSerialUsb.decodificar(quadro, quadro.length, TETO);

        assertEquals("um anuncio mentiroso nao pode segurar o buffer da ponte", Sorte.DESCARTAR, recusa.sorte());
        assertEquals(1, recusa.consumir());
        assertTrue("a frase nao conta o tamanho anunciado: " + recusa.motivo(),
                recusa.motivo().contains("anunciou um quadro de 410 bytes")
                        && recusa.motivo().contains("teto de 128"));
    }

    @Test
    public void somaQueNaoBateJogaOQuadroInteiroFora() {
        byte[] quadro = PacoteSerialUsb.codificar(Tipo.STATUS, 1, new byte[] { 10, 20, 30 }, TETO).bytes();
        quadro[8] ^= (byte) 0xFF;

        Decodificacao recusa = PacoteSerialUsb.decodificar(quadro, quadro.length, TETO);

        assertEquals(Sorte.DESCARTAR, recusa.sorte());
        assertEquals("metade de um quadro lido e pior que nenhum", quadro.length, recusa.consumir());
        assertTrue("a frase nao diz que o quadro inteiro saiu: " + recusa.motivo(),
                recusa.motivo().contains("a soma do quadro nao bate")
                        && recusa.motivo().contains("o quadro inteiro foi jogado fora, nao somente um byte"));
        assertTrue(recusa.motivo().contains("anunciada"));
        assertTrue("a soma nao autentica ninguem: a frase promete seguranca de mais",
                !recusa.motivo().contains("autentic"));
    }

    @Test
    public void aEscritaRecusaONumeroQueNaoCabeNoQuadro() {
        Codificacao semTipo = PacoteSerialUsb.codificar(null, 1, null, TETO);
        assertNull(semTipo.bytes());
        assertFalse(semTipo.ok());
        assertTrue(semTipo.motivo().contains("sem tipo nao ha o que enviar"));

        assertTrue(PacoteSerialUsb.codificar(Tipo.SONDA, -1, null, TETO).motivo()
                .contains("sequencia -1 fora de 0 a 65535"));
        assertTrue(PacoteSerialUsb.codificar(Tipo.SONDA, 65536, null, TETO).motivo()
                .contains("sequencia 65536 fora de 0 a 65535"));
        assertNotNull("o topo da faixa tem de passar",
                PacoteSerialUsb.codificar(Tipo.SONDA, 65535, null, TETO).bytes());

        Codificacao enorme = PacoteSerialUsb.codificar(Tipo.STATUS, 1, new byte[65537], TETO);
        assertFalse(enorme.ok());
        assertTrue(enorme.motivo().contains("payload de 65537 bytes nao cabe no campo de comprimento"));
        assertEquals("recusa nao tem tamanho", 0, enorme.tamanho());
    }

    @Test
    public void oTetoDeQuadroDaPonteValeNaEscrita() {
        Codificacao justo = PacoteSerialUsb.codificar(Tipo.CALIBRAR, 1, new byte[118], TETO);
        assertTrue("o teto e inclusivo: 8 + 118 + 2 = 128, e a recusa dizia " + justo.motivo(), justo.ok());
        assertEquals(128, justo.tamanho());

        Codificacao passou = PacoteSerialUsb.codificar(Tipo.CALIBRAR, 1, new byte[119], TETO);
        assertFalse(passou.ok());
        assertTrue("a recusa nao conta o que sairia: " + passou.motivo(),
                passou.motivo().contains("o quadro sairia com 129 bytes e a ponte aceita no maximo 128")
                        && passou.motivo().contains("nada foi escrito no barramento"));

        assertTrue(PacoteSerialUsb.codificar(Tipo.SONDA, 1, null, 0).motivo().contains("no maximo 0"));
        assertTrue(PacoteSerialUsb.codificar(Tipo.SONDA, 1, null, -1).motivo().contains("no maximo -1"));
    }

    @Test
    public void aRespostaSoVemDepoisDoPedidoCerto() {
        assertEquals(Tipo.RESPOSTA_SONDA, Tipo.SONDA.respostaEsperada());
        assertEquals(Tipo.RESPOSTA_CALIBRAR, Tipo.CALIBRAR.respostaEsperada());
        assertEquals(Tipo.RESPOSTA_LER_LIMIAR, Tipo.LER_LIMIAR.respostaEsperada());
        assertEquals(Tipo.RESPOSTA_STATUS, Tipo.STATUS.respostaEsperada());
        assertNull("erro nao espera resposta de ninguem", Tipo.ERRO.respostaEsperada());

        assertFalse(Tipo.SONDA.ehResposta());
        assertTrue(Tipo.RESPOSTA_SONDA.ehResposta());
        assertTrue("o erro vem da placa: e resposta", Tipo.ERRO.ehResposta());

        PacoteSerialUsb sonda = decodifica(Tipo.SONDA, 3, null);
        assertFalse("pergunta nao responde a si mesma", sonda.respondeA(Tipo.SONDA));
        assertFalse("um quadro nao responde a outro pedido", sonda.respondeA(Tipo.CALIBRAR));
        assertFalse("sem pedido nao ha resposta esperada", sonda.respondeA(null));

        PacoteSerialUsb resposta = decodifica(Tipo.RESPOSTA_SONDA, 3, null);
        assertTrue(resposta.respondeA(Tipo.SONDA));
        assertFalse("a resposta fala so do pedido dela", resposta.respondeA(Tipo.STATUS));
        assertFalse("a resposta nao responde a uma resposta", decodifica(Tipo.RESPOSTA_CALIBRAR, 3, null)
                .respondeA(Tipo.SONDA));
        assertFalse(resposta.respondeA(null));
        assertFalse("uma resposta nao responde a outra resposta", resposta.respondeA(Tipo.RESPOSTA_SONDA));
    }

    @Test
    public void osCodigosDeTipoSaoOsDaCartilha() {
        assertEquals(0x01, Tipo.SONDA.codigo());
        assertEquals(0x81, Tipo.RESPOSTA_SONDA.codigo());
        assertEquals(0x02, Tipo.CALIBRAR.codigo());
        assertEquals(0x82, Tipo.RESPOSTA_CALIBRAR.codigo());
        assertEquals(0x03, Tipo.LER_LIMIAR.codigo());
        assertEquals(0x83, Tipo.RESPOSTA_LER_LIMIAR.codigo());
        assertEquals(0x04, Tipo.STATUS.codigo());
        assertEquals(0x84, Tipo.RESPOSTA_STATUS.codigo());
        assertEquals(0xFF, Tipo.ERRO.codigo());

        assertEquals(Tipo.RESPOSTA_STATUS, Tipo.deCodigo(0x84));
        assertEquals(Tipo.ERRO, Tipo.deCodigo(255));
        assertNull("a placa falou fora da cartilha", Tipo.deCodigo(0x77));
        assertNull(Tipo.deCodigo(-1));
        assertEquals("a cartilha tem os quatro pares de pedido e resposta mais o erro", 9, Tipo.values().length);
    }

    @Test
    public void textoDoPayloadS6ETextoQuandoCadaByteELeguivel() {
        assertEquals("Hi", decodifica(Tipo.ERRO, 1, new byte[] { 'H', 'i' }).payloadComoTexto());
        assertEquals("", decodifica(Tipo.RESPOSTA_SONDA, 1, new byte[0]).payloadComoTexto());
        assertNull("salto de linha nao e frase de balcao",
                decodifica(Tipo.ERRO, 1, new byte[] { 'a', 0x0A, 'b' }).payloadComoTexto());
        assertNull("byte acentuado nao vira texto sem codificacao combinada",
                decodifica(Tipo.ERRO, 1, new byte[] { (byte) 0xE9 }).payloadComoTexto());
        assertNull("o zero de enchimento nao e palavra",
                decodifica(Tipo.ERRO, 1, new byte[] { 0 }).payloadComoTexto());
        assertEquals(" ", decodifica(Tipo.ERRO, 1, new byte[] { 32 }).payloadComoTexto());
        assertEquals("~", decodifica(Tipo.ERRO, 1, new byte[] { 126 }).payloadComoTexto());
    }

    @Test
    public void oPayloadNAoVazaReferenciaViva() {
        byte[] original = { 1, 2, 3 };
        Codificacao codigo = PacoteSerialUsb.codificar(Tipo.CALIBRAR, 1, original, TETO);
        original[0] = 99;
        assertEquals("a escrita gravou o byte que a loja mudou depois", 1, codigo.bytes()[8] & 0xFF);

        PacoteSerialUsb pacote = decodifica(Tipo.STATUS, 1, new byte[] { 7, 8, 9 });
        byte[] copia = pacote.payload();
        copia[0] = 99;
        assertEquals("o payload do quadro pode ser editado por quem recebe", 7, pacote.payload()[0]);
        assertEquals(3, pacote.payloadBytes());
    }

    @Test
    public void aDecodificacaoNuncaLancaComBufferQueMente() {
        assertEquals(Sorte.INCOMPLETO, PacoteSerialUsb.decodificar(null, 12, TETO).sorte());
        assertEquals(Sorte.INCOMPLETO, PacoteSerialUsb.decodificar(new byte[4], 0, TETO).sorte());
        assertEquals(Sorte.INCOMPLETO, PacoteSerialUsb.decodificar(new byte[4], -3, TETO).sorte());

        byte[] quadro = PacoteSerialUsb.codificar(Tipo.STATUS, 1, new byte[] { 1, 2, 3, 4, 5, 6 }, TETO).bytes();
        Decodificacao menteTamanho = PacoteSerialUsb.decodificar(quadro, 999, TETO);
        assertEquals("quem chamou pediu mais bytes do que o buffer tem: vale o buffer", Sorte.QUADRO,
                menteTamanho.sorte());

        byte[] curto = new byte[12];
        System.arraycopy(quadro, 0, curto, 0, 12);
        Decodificacao truncado = PacoteSerialUsb.decodificar(curto, curto.length, TETO);
        assertEquals(Sorte.INCOMPLETO, truncado.sorte());
        assertEquals("espera nao descarta o que ainda nao foi lido", 0, truncado.consumir());
        assertTrue(truncado.motivo().contains("faltam 4 bytes do quadro"));
    }

    @Test
    public void oLogDoQuadroSeDescreveParaABancada() {
        Codificacao ok = PacoteSerialUsb.codificar(Tipo.SONDA, 1, null, TETO);
        assertTrue(ok.toString().contains("ok 10 bytes"));
        assertTrue(PacoteSerialUsb.codificar(null, 1, null, TETO).toString().contains("recusa"));

        Decodificacao quadro = PacoteSerialUsb.decodificar(ok.bytes(), ok.tamanho(), TETO);
        assertTrue("o quadro nao se descreve: " + quadro,
                quadro.toString().contains("PacoteSerialUsb{v1 SONDA") && quadro.toString().contains("seq=1")
                        && quadro.toString().contains("payload=0B"));
        assertTrue(PacoteSerialUsb.decodificar(new byte[] { 0x45 }, 1, TETO).toString()
                .contains("INCOMPLETO consome=0"));
    }

    /** Quantos bytes a espera diz que faltam, com a promessa de nao descartar nada. */
    private static int falta(byte[] quadro, int tamanho) {
        Decodificacao espera = PacoteSerialUsb.decodificar(quadro, tamanho, TETO);
        assertEquals("cortaram o quadro e a decodificacao jogou bytes fora: " + espera, Sorte.INCOMPLETO,
                espera.sorte());
        assertEquals("espera nao descarta nada", 0, espera.consumir());
        assertTrue("a espera nao disse quantos bytes faltam: " + espera.motivo(),
                espera.motivo().startsWith("faltam "));
        int fim = espera.motivo().indexOf(" bytes");
        return Integer.parseInt(espera.motivo().substring("faltam ".length(), fim));
    }

    private static PacoteSerialUsb decodifica(Tipo tipo, int sequencia, byte[] payload) {
        byte[] quadro = PacoteSerialUsb.codificar(tipo, sequencia, payload, TETO).bytes();
        Decodificacao d = PacoteSerialUsb.decodificar(quadro, quadro.length, TETO);
        assertEquals(Sorte.QUADRO, d.sorte());
        return d.pacote();
    }

    /** Cabecalho de oito bytes sem soma: so para os casos recusados antes de a soma ser lida. */
    private static byte[] cabecalho(int versao, int tipo, int seqBaixo, int comprimento) {
        return new byte[] { (byte) PacoteSerialUsb.MARCA_1, (byte) PacoteSerialUsb.MARCA_2, (byte) versao,
                (byte) tipo, (byte) 0, (byte) seqBaixo, (byte) (comprimento >>> 8), (byte) comprimento };
    }

    private static byte[] juntar(byte[] a, byte[] b) {
        byte[] tudo = new byte[a.length + b.length];
        System.arraycopy(a, 0, tudo, 0, a.length);
        System.arraycopy(b, 0, tudo, a.length, b.length);
        return tudo;
    }

    private static byte[] aPartirDe(byte[] bruto, int pos) {
        byte[] resto = new byte[bruto.length - pos];
        System.arraycopy(bruto, pos, resto, 0, resto.length);
        return resto;
    }
}
