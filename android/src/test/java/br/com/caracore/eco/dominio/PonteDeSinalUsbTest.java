// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import br.com.caracore.eco.dominio.PacoteSerialUsb.Tipo;
import br.com.caracore.eco.dominio.PonteDeSinalUsb.Estado;
import br.com.caracore.eco.dominio.PonteDeSinalUsb.Resposta;
import br.com.caracore.eco.dominio.PonteDeSinalUsb.Resultado;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A cartilha da ponte do USB-C: prazo, tentativa, permissao e cabo arrancado, julgados sem aparelho na mao.
 *
 * O que esta cartilha segura, em linguagem de balcao: nenhum pedido fica esperando para sempre, nenhum driver
 * mal-educado derruba o app que esta contando cliente, e nenhuma resposta que nao foi pedida vira numero
 * gravado. O caso mais valioso daqui e o da ponte desligada: com a loja sem pedir a ponte, o app nao abre
 * conector nenhum e nao pede permissao de USB -- e isso se prova contando as vezes que o cano foi tocado.
 *
 * Por que o transporte entra injetado: o adaptador de {@code UsbManager} ainda nao existe neste lote, e um
 * cano de mentira que responde atrasado, que cai no meio da escrita e que lanca excecao e a unica maneira de
 * julgar a maquina de estados antes da primeira visita a loja com o cabo na mochila.
 */
public class PonteDeSinalUsbTest {

    private static final long T0 = 1_700_000_000_000L;
    private static final long PRAZO = 800L;
    private static final int TETO = 128;

    @Test
    public void montarRecusaOQueNAoEPonte() {
        PerfilDeCalibragem usb = perfilLigado();
        Relogio.Falso relogio = new Relogio.Falso(T0);

        try {
            PonteDeSinalUsb.montar(null, usb, relogio);
            fail("sem cano nao ha ponte");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("a ponte precisa de transporte, perfil e relogio"));
        }
        try {
            PonteDeSinalUsb.montar(new Cano(), null, relogio);
            fail("sem perfil nao ha prazo nem teto");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("a ponte precisa de transporte, perfil e relogio"));
        }
        try {
            PonteDeSinalUsb.montar(new Cano(), usb, null);
            fail("sem relogio nao ha prazo");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("a ponte precisa de transporte, perfil e relogio"));
        }
        try {
            PonteDeSinalUsb.montar(new Cano(),
                    PerfilDeCalibragem.padraoDe(FonteDeCalibragem.BLUETOOTH_BAIXA_ENERGIA), relogio);
            fail("o perfil do Bluetooth nao manda no conector");
        } catch (IllegalArgumentException esperado) {
            assertTrue("a recusa nao diz qual perfil veio: " + esperado.getMessage(),
                    esperado.getMessage().contains("so usa o perfil da fonte usb")
                            && esperado.getMessage().contains("Bluetooth de baixa energia"));
        }

        assertNotNull("o perfil da fonte usb tem de montar", PonteDeSinalUsb.montar(new Cano(), usb, relogio));
    }

    @Test
    public void comAPonteDesligadaNadaTocaOConector() {
        Cano cano = new Cano();
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = PonteDeSinalUsb.montar(cano,
                PerfilDeCalibragem.padraoDe(FonteDeCalibragem.USB_SERIAL), relogio);

        Resultado aberto = ponte.abrir();

        assertFalse("a casa abriu o conector sem a loja pedir", aberto.aceito());
        assertEquals(Estado.DESATIVADA, aberto.estado());
        assertTrue(aberto.motivo().contains("desligada no perfil")
                && aberto.motivo().contains("nenhuma permissao foi pedida"));
        assertTrue(ponte.enviar(Tipo.SONDA, null).motivo().contains("desligada no perfil"));
        assertTrue(ponte.testarPonte().motivo().contains("desligada no perfil"));
        assertTrue("inspecionar nao devolveu a frase do estado: " + ponte.inspecionar().motivo(),
                ponte.inspecionar().motivo().contains("desativada pela loja"));

        assertEquals("o cano nao podia ter sido aberto", 0, cano.aberturas);
        assertEquals("o cano nao podia ter sido lido", 0, cano.leituras);
        assertTrue(cano.enviados.isEmpty());
        assertFalse(ponte.esperandoResposta());
        assertEquals(0, ponte.sequenciaEnviada());
    }

    @Test
    public void cadaRespostaDeAberturaTemSeuEstadoESeuNomeNaTela() {
        julgaAbertura(TransporteSerialUsb.Abertura.PRONTO, Estado.PRONTA, true, "ponte aberta");
        julgaAbertura(TransporteSerialUsb.Abertura.DESATIVADA_PELA_LOJA, Estado.DESATIVADA, false,
                "o transporte diz que a loja nao ligou a ponte");
        julgaAbertura(TransporteSerialUsb.Abertura.SEM_PERMISSAO, Estado.SEM_PERMISSAO, false,
                "falta a permissao de USB neste aparelho");
        julgaAbertura(TransporteSerialUsb.Abertura.SEM_PERIFERICO, Estado.SEM_PERIFERICO, false,
                "nao ha periferico no conector USB-C");
        julgaAbertura(TransporteSerialUsb.Abertura.PORTA_OCUPADA, Estado.FALHA, false,
                "esta segurando a porta serial");
        julgaAbertura(TransporteSerialUsb.Abertura.NAO_SUPORTADO_PELO_APARELHO, Estado.SEM_PORTA, false,
                "nao expoe porta serial pelo USB-C");
        julgaAbertura(null, Estado.FALHA, false, "abertura que nao existe");
    }

    @Test
    public void aPonteAbreSozinhaQuandoOPedidoSai() {
        Cano cano = new Cano();
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = montar(cano, relogio);

        Resultado enviado = ponte.enviar(Tipo.SONDA, null);

        assertEquals(1, cano.aberturas);
        assertTrue(enviado.motivo(), enviado.aceito());
        assertEquals(Estado.AGUARDANDO, enviado.estado());
        assertEquals("o primeiro quadro da sessao e o numero um", 1, ponte.sequenciaEnviada());
        assertEquals(T0 + PRAZO, ponte.prazoLimiteMs());
        assertTrue(enviado.motivo().contains("pedido SONDA enviado (seq 1)"));
        assertTrue(enviado.motivo().contains("em ate 800 ms"));
        assertEquals(1, cano.enviados.size());
        assertEquals(Tipo.SONDA, decodificar(cano.enviados.get(0)).tipo());
        assertEquals(1, decodificar(cano.enviados.get(0)).sequencia());
        assertEquals("nada pode ser reenviado antes do prazo", 0, ponte.tentativasUsadas());

        Resultado espera = ponte.inspecionar();
        assertTrue("inspecionar nao pode inventar timeout: " + espera.motivo(), espera.aceito());
        assertTrue(espera.motivo().contains("a SONDA (seq 1) ainda espera: faltam 800 ms de prazo"));
        assertEquals(Estado.AGUARDANDO, ponte.estado());
        assertTrue(ponte.esperandoResposta());
        assertEquals("ler o cano nao pode ter escrito outra coisa", 1, cano.enviados.size());
    }

    @Test
    public void aPonteNaoEmpilhaPedido() {
        Cano cano = new Cano();
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = montar(cano, relogio);
        ponte.enviar(Tipo.SONDA, null);

        Resultado segunda = ponte.enviar(Tipo.STATUS, null);

        assertFalse(segunda.aceito());
        assertTrue("a ponte aceitou dois pedidos voando: " + segunda.motivo(),
                segunda.motivo().contains("a ponte nao empilha pedido")
                        && segunda.motivo().contains("seq 1 de SONDA"));
        assertEquals(1, cano.enviados.size());
        assertEquals(1, ponte.sequenciaEnviada());
        assertEquals(Estado.AGUARDANDO, ponte.estado());
        assertEquals(T0 + PRAZO, ponte.prazoLimiteMs());
    }

    @Test
    public void aRespostaCertaFechaOCicloEATelaLe() {
        Cano cano = new Cano();
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = montar(cano, relogio);
        ponte.enviar(Tipo.STATUS, new byte[] { 1, 2, 3 });
        cano.devolve(quadro(Tipo.RESPOSTA_STATUS, 1, new byte[] { 'o', 'i' }));

        Resultado resposta = ponte.inspecionar();

        assertTrue(resposta.motivo(), resposta.aceito());
        assertTrue(resposta.motivo().contains("a placa respondeu RESPOSTA_STATUS (seq 1)"));
        assertTrue("a tela nao ve a palavra da placa: " + resposta.motivo(),
                resposta.motivo().contains("\"oi\""));
        assertEquals(Estado.PRONTA, ponte.estado());
        assertFalse(ponte.esperandoResposta());
        assertEquals(-1L, ponte.prazoLimiteMs());
        assertEquals(0, ponte.tentativasUsadas());
        assertEquals(0, ponte.bytesSemQuadro());
        assertEquals(0, ponte.respostasForaDaEspera());

        Resposta ultima = ponte.ultimaResposta();
        assertNotNull(ultima);
        assertEquals(Tipo.RESPOSTA_STATUS, ultima.tipo());
        assertEquals(1, ultima.sequencia());
        assertEquals("oi", ultima.texto());
        assertArrayEquals(new byte[] { 'o', 'i' }, ultima.corpo());
        assertEquals(T0, ultima.chegadaMs());

        assertTrue(ponte.inspecionar().motivo().contains("nada pendente: a ponte esta pronta"));
    }

    @Test
    public void aRespostaQueNAoFoiPedidaEContadaEIgnorada() {
        Cano cano = new Cano();
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = montar(cano, relogio);
        ponte.enviar(Tipo.SONDA, null);

        cano.devolve(quadro(Tipo.RESPOSTA_STATUS, 1, null));
        Resultado trocada = ponte.inspecionar();
        assertTrue("a ponte parou de esperar por causa de resposta alheia: " + trocada.motivo(),
                trocada.aceito());
        assertEquals(1, ponte.respostasForaDaEspera());
        assertNull(ponte.ultimaResposta());
        assertTrue(ponte.esperandoResposta());

        cano.devolve(quadro(Tipo.RESPOSTA_SONDA, 99, null));
        ponte.inspecionar();
        assertEquals("resposta com sequencia de outra chamada entrou como resposta", 2,
                ponte.respostasForaDaEspera());
        assertNull(ponte.ultimaResposta());

        cano.devolve(quadro(Tipo.RESPOSTA_SONDA, 1, new byte[] { 't', 'u' }));
        assertTrue(ponte.inspecionar().aceito());
        assertEquals(Tipo.RESPOSTA_SONDA, ponte.ultimaResposta().tipo());
        assertEquals("tu", ponte.ultimaResposta().texto());
        assertEquals("a contagem de respostas alheias nao apaga a que valia", 2, ponte.respostasForaDaEspera());
    }

    @Test
    public void oPrazoReplicaComSequenciaNovaAteONumeroDoPerfil() {
        Cano cano = new Cano();
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = montar(cano, relogio);
        ponte.enviar(Tipo.SONDA, null);

        relogio.avancar(PRAZO);
        Resultado primeira = ponte.inspecionar();
        assertTrue(primeira.motivo(), primeira.aceito());
        assertEquals("sem resposta de SONDA em 800 ms: tentativa 1 de 2 enviada (seq 2)", primeira.motivo());
        assertEquals(2, cano.enviados.size());
        assertEquals(2, decodificar(cano.enviados.get(1)).sequencia());
        assertEquals(1, ponte.tentativasUsadas());
        assertEquals(T0 + 2 * PRAZO, ponte.prazoLimiteMs());
        assertTrue(ponte.esperandoResposta());

        relogio.avancar(PRAZO);
        Resultado segunda = ponte.inspecionar();
        assertTrue(segunda.motivo().contains("tentativa 2 de 2 enviada (seq 3)"));
        assertEquals(2, ponte.tentativasUsadas());

        relogio.avancar(PRAZO);
        Resultado fim = ponte.inspecionar();

        assertFalse(fim.aceito());
        assertEquals(Estado.FALHA, ponte.estado());
        assertTrue("a frase nao diz que nada foi gravado: " + fim.motivo(),
                fim.motivo().contains("a placa nao respondeu SONDA em 800 ms, e as 2 tentativas do perfil acabaram")
                        && fim.motivo().contains("o pedido foi abandonado e nada foi gravado"));
        assertFalse(ponte.esperandoResposta());
        assertEquals(0, ponte.payloadPendente().length);
        assertEquals("o prazo nao pode estourar a cota de escrita", 3, cano.escritas);
        assertEquals(3, ponte.tentativasUsadas());
    }

    @Test
    public void oCanoFechadoAntesDaEscritaEEiDesconectada() {
        Cano cano = new Cano();
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = montar(cano, relogio);
        assertTrue(ponte.abrir().aceito());
        cano.aberto = false;

        Resultado enviado = ponte.enviar(Tipo.SONDA, null);

        assertFalse(enviado.aceito());
        assertEquals(Estado.DESCONECTADA, enviado.estado());
        assertTrue(enviado.motivo().contains("o cano se fechou antes de escrever")
                && enviado.motivo().contains("a loja pode tentar de novo quando reconectar"));
        assertTrue(cano.enviados.isEmpty());
        assertFalse(ponte.esperandoResposta());
    }

    @Test
    public void oCanoQueCaiNoMeioDaEscritaEEiDesconectada() {
        Cano cano = new Cano();
        cano.caiNoMeio = true;
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = montar(cano, relogio);

        Resultado enviado = ponte.enviar(Tipo.SONDA, null);

        assertFalse(enviado.aceito());
        assertEquals(Estado.DESCONECTADA, enviado.estado());
        assertTrue(enviado.motivo().contains("o cano caiu no meio da escrita"));
        assertFalse(ponte.esperandoResposta());
        assertEquals(1, cano.escritas);
    }

    @Test
    public void aEscritaQueAceitaMetadeEsgotaAsTentativasDoPerfil() {
        Cano cano = new Cano();
        cano.parcial = 5;
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = montar(cano, relogio);

        Resultado enviado = ponte.enviar(Tipo.SONDA, null);

        assertFalse(enviado.aceito());
        assertEquals(Estado.FALHA, enviado.estado());
        assertTrue("a frase nao conta quantos bytes entraram: " + enviado.motivo(),
                enviado.motivo().contains("a escrita falhou 3 vezes (o cano aceitou 5 de 10 bytes)")
                        && enviado.motivo().contains("as 2 tentativas do perfil acabaram")
                        && enviado.motivo().contains("nada foi enviado"));
        assertEquals(3, cano.escritas);
        assertEquals(1, cano.aberturas);
        assertEquals(3, ponte.tentativasUsadas());
        assertFalse(ponte.esperandoResposta());
    }

    @Test
    public void transporteQueLancaNAoDerrubaALoja() {
        Cano abrir = new Cano();
        abrir.lancarEm = "abrir";
        PonteDeSinalUsb ponteAbrir = montar(abrir, new Relogio.Falso(T0));
        assertEquals(Estado.FALHA, ponteAbrir.abrir().estado());
        assertTrue("a ponte engoliu o lance sem dizer o que falhou: " + ponteAbrir.motivo(),
                ponteAbrir.motivo().contains("o transporte do USB-C falhou ao abrir (IllegalStateException)")
                        && ponteAbrir.motivo().contains("o app continua contando as visitas"));
        assertFalse(ponteAbrir.esperandoResposta());

        Cano escrever = new Cano();
        PonteDeSinalUsb ponteEscrever = montar(escrever, new Relogio.Falso(T0));
        assertTrue(ponteEscrever.abrir().aceito());
        escrever.lancarEm = "escrever";
        assertFalse(ponteEscrever.enviar(Tipo.SONDA, null).aceito());
        assertEquals(Estado.FALHA, ponteEscrever.estado());
        assertTrue(ponteEscrever.motivo().contains("falhou ao escrever"));

        Cano ler = new Cano();
        PonteDeSinalUsb ponteLer = montar(ler, new Relogio.Falso(T0));
        ponteLer.enviar(Tipo.SONDA, null);
        ler.lancarEm = "ler";
        Resultado inspecionar = ponteLer.inspecionar();
        assertFalse(inspecionar.aceito());
        assertEquals(Estado.FALHA, ponteLer.estado());
        assertTrue("a leitura nao foi protegida: " + inspecionar.motivo(),
                inspecionar.motivo().contains("falhou ao ler")
                        && inspecionar.motivo().contains("a ponte parou, mas o app continua contando as visitas"));
        assertFalse(ponteLer.esperandoResposta());

        Cano fechar = new Cano();
        PonteDeSinalUsb ponteFechar = montar(fechar, new Relogio.Falso(T0));
        fechar.lancarEm = "fechar";
        assertFalse(ponteFechar.fechar().aceito());
        assertEquals(Estado.FALHA, ponteFechar.estado());
        assertTrue(ponteFechar.motivo().contains("falhou ao fechar"));
    }

    @Test
    public void oQuadroPartidoEntreDuasLeiturasNAoSePerde() {
        Cano cano = new Cano();
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = montar(cano, relogio);
        ponte.enviar(Tipo.STATUS, null);
        byte[] resposta = quadro(Tipo.RESPOSTA_STATUS, 1, new byte[] { 'a', 'b', 'c', 'd' });
        assertEquals(14, resposta.length);

        cano.devolve(Arrays.copyOf(resposta, 6));
        Resultado meio = ponte.inspecionar();

        assertTrue("a meia resposta foi tratada como lixo: " + meio.motivo(), meio.aceito());
        assertTrue(meio.motivo().contains("ainda espera"));
        assertEquals("o que ja chegou nao pode ter sido jogado fora", 6, ponte.bytesSemQuadro());
        assertNull(ponte.ultimaResposta());

        cano.devolve(Arrays.copyOfRange(resposta, 6, resposta.length));
        Resultado fim = ponte.inspecionar();

        assertTrue("o resto do quadro nao fechou o ciclo: " + fim.motivo(), fim.aceito());
        assertEquals(Estado.PRONTA, ponte.estado());
        assertEquals(0, ponte.bytesSemQuadro());
        assertEquals("abcd", ponte.ultimaResposta().texto());
    }

    @Test
    public void lixoAntesDaMarcaDesandaSemPerderAResposta() {
        Cano cano = new Cano();
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = montar(cano, relogio);
        ponte.enviar(Tipo.SONDA, null);
        cano.devolve(new byte[] { 0x00, 0x45, 0x11 }, quadro(Tipo.RESPOSTA_SONDA, 1, new byte[] { 7, 8 }));

        Resultado resposta = ponte.inspecionar();

        assertTrue("a ponte nao desandou o lixo: " + resposta.motivo(), resposta.aceito());
        assertEquals(Estado.PRONTA, ponte.estado());
        assertEquals("lixo no cano nao e resposta alheia", 0, ponte.respostasForaDaEspera());
        assertNull(ponte.ultimaResposta().texto());
        assertArrayEquals(new byte[] { 7, 8 }, ponte.ultimaResposta().corpo());
        assertEquals(0, ponte.bytesSemQuadro());
    }

    @Test
    public void reabrirComPedidoEmVooNAoDeixaPedidoEterno() {
        Cano cano = new Cano();
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = montar(cano, relogio);
        ponte.enviar(Tipo.CALIBRAR, new byte[] { 1, 2 });
        assertTrue(ponte.esperandoResposta());

        Resultado reaberta = ponte.abrir();

        assertFalse("a reabertura escondeu o pedido abandonado: " + reaberta.motivo(), reaberta.aceito());
        assertTrue(reaberta.motivo().contains("aberto de novo com a CALIBRAR (seq 1) em voo")
                && reaberta.motivo().contains("o pedido foi descartado e nada foi gravado"));
        assertEquals(Estado.PRONTA, ponte.estado());
        assertFalse("o pedido ficaria em voo para sempre", ponte.esperandoResposta());
        assertEquals(-1L, ponte.prazoLimiteMs());
        assertEquals("cano novo, sessao nova", 0, ponte.sequenciaEnviada());

        relogio.avancar(10 * PRAZO);
        assertTrue("a ponte ficou muda depois da reabertura", ponte.inspecionar().aceito());
        assertTrue(ponte.inspecionar().motivo().contains("nada pendente"));
    }

    @Test
    public void fecharLiberaOCanoEASessaoNovaRecomecaONumero() {
        Cano cano = new Cano();
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = montar(cano, relogio);
        assertTrue(ponte.fechar().aceito());
        assertEquals("fechar o que nao esta aberto nao e erro", 1, cano.fechamentos);
        assertTrue(ponte.motivo().contains("a ponte fechou o cano: o periferico foi liberado"));

        Resultado reaberta = ponte.enviar(Tipo.SONDA, null);
        assertTrue(reaberta.motivo(), reaberta.aceito());
        assertEquals("a ponte reabre o cano sozinha quando o pedido sai", 1, cano.aberturas);
        Resultado fechado = ponte.fechar();

        assertEquals(Estado.FECHADA, ponte.estado());
        assertFalse(ponte.esperandoResposta());
        assertEquals(-1L, ponte.prazoLimiteMs());
        assertEquals(0, ponte.bytesSemQuadro());
        assertEquals(2, cano.fechamentos);

        Resultado denovo = ponte.enviar(Tipo.SONDA, null);
        assertTrue(denovo.motivo(), denovo.aceito());
        assertEquals("cano novo, sessao nova: a sequencia recomeca do um", 1, ponte.sequenciaEnviada());
        assertEquals(2, cano.aberturas);
    }

    @Test
    public void enviarRecusaOTipoQueEAPlacaFalaEOQuadroGrande() {
        Cano cano = new Cano();
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = montar(cano, relogio);

        Resultado resposta = ponte.enviar(Tipo.RESPOSTA_SONDA, null);
        assertFalse(resposta.aceito());
        assertTrue(resposta.motivo().contains("RESPOSTA_SONDA e o que a placa responde, nao o que se pede dela"));
        assertTrue(cano.enviados.isEmpty());

        assertFalse(ponte.enviar(null, null).aceito());
        assertTrue(ponte.motivo().contains("sem tipo nao ha o que enviar"));
        assertTrue(cano.enviados.isEmpty());

        Resultado enorme = ponte.enviar(Tipo.STATUS, new byte[200]);
        assertFalse(enorme.aceito());
        assertTrue("a escrita saiu sem o teto ser medido: " + enorme.motivo(),
                enorme.motivo().contains("o quadro sairia com 210 bytes e a ponte aceita no maximo 128")
                        && enorme.motivo().contains("nada foi escrito no barramento"));
        assertTrue(cano.enviados.isEmpty());
        assertFalse(ponte.esperandoResposta());
        assertEquals(Estado.PRONTA, ponte.estado());
        assertEquals(1, cano.aberturas);
    }

    @Test
    public void testarPonteEAuditoriaDeUmClique() {
        Cano cano = new Cano();
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = montar(cano, relogio);
        cano.devolve(quadro(Tipo.RESPOSTA_SONDA, 1, new byte[] { 'o', 'i' }));

        Resultado teste = ponte.testarPonte();

        assertTrue(teste.motivo(), teste.aceito());
        assertEquals(Estado.PRONTA, teste.estado());
        assertEquals("a sonda tem de sair pelo cano", 1, cano.enviados.size());
        assertEquals(Tipo.RESPOSTA_SONDA, ponte.ultimaResposta().tipo());
        assertEquals(1, decodificar(cano.enviados.get(0)).sequencia());

        Cano mudo = new Cano();
        PonteDeSinalUsb semResposta = montar(mudo, new Relogio.Falso(T0));
        Resultado atraso = semResposta.testarPonte();
        assertTrue("o teste nao pode travar esperando: " + atraso.motivo(), atraso.aceito());
        assertEquals(Estado.AGUARDANDO, atraso.estado());
        assertTrue(atraso.motivo().contains("ainda espera"));

        Cano desligada = new Cano();
        PonteDeSinalUsb off = PonteDeSinalUsb.montar(desligada,
                PerfilDeCalibragem.padraoDe(FonteDeCalibragem.USB_SERIAL), new Relogio.Falso(T0));
        assertFalse(off.testarPonte().aceito());
        assertEquals("nada de permissao para quem nao ligou a ponte", 0, desligada.aberturas);
    }

    @Test
    public void oHistoricoTemTetoEONomeDeCadaEstado() {
        Cano cano = new Cano();
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = montar(cano, relogio);
        assertTrue(ponte.abrir().aceito());

        for (int i = 0; i < 200; i++) {
            ponte.inspecionar();
        }

        List<String> linhas = ponte.historico();
        assertEquals("a ponte acumula log sem teto", 64, linhas.size());
        assertEquals("pronta: ponte aberta: o cano esta pronto para trocar quadros", linhas.get(0));
        assertTrue(linhas.get(1).startsWith("pronta: nada pendente: a ponte esta pronta"));
        assertTrue(linhas.get(63).startsWith("pronta: "));
        try {
            linhas.add("linha plantada");
            fail("o historico entregue ao observador tem de ser so de leitura");
        } catch (UnsupportedOperationException esperado) {
            assertEquals(64, ponte.historico().size());
        }
    }

    @Test
    public void aSuperficieDeLeituraSeDescreveParaATela() {
        Cano cano = new Cano();
        Relogio.Falso relogio = new Relogio.Falso(T0);
        PonteDeSinalUsb ponte = montar(cano, relogio);

        assertEquals(Estado.FECHADA, ponte.estado());
        assertTrue(ponte.motivo().contains("a ponte ainda nao foi aberta"));
        assertEquals("PonteDeSinalUsb{fechada seq=0 pendente=null tentativas=0/2 prazo=800ms}",
                ponte.toString());
        assertNull(ponte.ultimaResposta());
        assertEquals(0, ponte.respostasForaDaEspera());
        assertEquals(0, ponte.payloadPendente().length);

        Resultado enviado = ponte.enviar(Tipo.CALIBRAR, new byte[] { 1, 2, 3 });
        assertTrue(enviado.motivo(), enviado.aceito());
        assertTrue("o estado nao aparece no resumo: " + ponte, ponte.toString()
                .contains("esperando a placa seq=1 pendente=CALIBRAR tentativas=0/2 prazo=800ms"));
        assertTrue(enviado.toString().startsWith("Resultado{aceito AGUARDANDO -- "));
        assertArrayEquals(new byte[] { 1, 2, 3 }, ponte.payloadPendente());
        byte[] pendente = ponte.payloadPendente();
        pendente[0] = 99;
        assertEquals("o payload pendente pode ser editado por quem le", 1, ponte.payloadPendente()[0]);

        cano.devolve(quadro(Tipo.RESPOSTA_CALIBRAR, 1, new byte[] { 1, 2 }));
        ponte.inspecionar();
        assertTrue("a resposta binaria nao se descreve: " + ponte.ultimaResposta(),
                ponte.ultimaResposta().toString().contains("Resposta{RESPOSTA_CALIBRAR seq=1 2B}"));

        Cano off = new Cano();
        PonteDeSinalUsb desligada = PonteDeSinalUsb.montar(off,
                PerfilDeCalibragem.padraoDe(FonteDeCalibragem.USB_SERIAL), new Relogio.Falso(T0));
        assertTrue(desligada.abrir().toString().startsWith("Resultado{recusa DESATIVADA -- "));
    }

    // ------------------------------------------------------------------ os auxiliares

    private static PonteDeSinalUsb montar(Cano cano, Relogio.Falso relogio) {
        return PonteDeSinalUsb.montar(cano, perfilLigado(), relogio);
    }

    /** O perfil da fonte usb com a ponte ligada: prazo 800 ms, duas tentativas, teto de 128 bytes. */
    private static PerfilDeCalibragem perfilLigado() {
        Map<String, String> disco = new HashMap<String, String>();
        disco.put("perfil_usb_ponte_ligada", "1");
        return PerfilDeCalibragem.deChaves(FonteDeCalibragem.USB_SERIAL, disco);
    }

    private static void julgaAbertura(TransporteSerialUsb.Abertura abertura, Estado esperado, boolean aceito,
            String frase) {
        Cano cano = new Cano();
        cano.abertura = abertura;
        PonteDeSinalUsb ponte = montar(cano, new Relogio.Falso(T0));

        Resultado resultado = ponte.abrir();

        assertEquals(abertura + " aceita?", aceito, resultado.aceito());
        assertEquals(abertura + " virou o estado errado", esperado, resultado.estado());
        assertTrue(abertura + " sem frase propria: " + resultado.motivo(), resultado.motivo().contains(frase));
        assertEquals(abertura + " o estado da ponte divergiu do resultado", esperado, ponte.estado());
        assertEquals(1, cano.aberturas);
    }

    private static byte[] quadro(Tipo tipo, int sequencia, byte[] payload) {
        return PacoteSerialUsb.codificar(tipo, sequencia, payload, TETO).bytes();
    }

    private static PacoteSerialUsb decodificar(byte[] quadro) {
        PacoteSerialUsb.Decodificacao d = PacoteSerialUsb.decodificar(quadro, quadro.length, TETO);
        assertEquals("a ponte escreveu um quadro que o codec recusa: " + d, PacoteSerialUsb.Sorte.QUADRO,
                d.sorte());
        return d.pacote();
    }

    /**
     * O cano de bancada: obedece o contrato do transporte -- nunca espera, nunca lancra, devolve no maximo o
     * espaco pedido -- e deixa a loja escolher quando ele mente.
     */
    private static final class Cano implements TransporteSerialUsb {
        private final ByteArrayOutputStream espera = new ByteArrayOutputStream();
        private final List<byte[]> enviados = new ArrayList<byte[]>();
        private int lidoAte;

        Abertura abertura = Abertura.PRONTO;
        boolean aberto = true;
        boolean caiNoMeio;
        int parcial = -1;
        String lancarEm;
        int aberturas;
        int fechamentos;
        int leituras;
        int escritas;

        /** Manda bytes para a ponte ler na proxima inspecao. */
        void devolve(byte[]... pedacos) {
            for (byte[] pedaco : pedacos) {
                espera.write(pedaco, 0, pedaco.length);
            }
        }

        @Override
        public Abertura abrir() {
            aberturas++;
            lancar("abrir");
            aberto = true;
            return abertura;
        }

        @Override
        public int escrever(byte[] dados) {
            escritas++;
            lancar("escrever");
            if (caiNoMeio || !aberto) {
                return -1;
            }
            enviados.add(dados.clone());
            return parcial >= 0 ? parcial : dados.length;
        }

        @Override
        public int ler(byte[] destino) {
            leituras++;
            lancar("ler");
            byte[] tudo = espera.toByteArray();
            int disponivel = tudo.length - lidoAte;
            if (disponivel <= 0) {
                return 0;
            }
            int copiar = Math.min(disponivel, destino.length);
            System.arraycopy(tudo, lidoAte, destino, 0, copiar);
            lidoAte += copiar;
            return copiar;
        }

        @Override
        public boolean aindaAberto() {
            return aberto;
        }

        @Override
        public void fechar() {
            fechamentos++;
            lancar("fechar");
            aberto = false;
        }

        private void lancar(String onde) {
            if (onde.equals(lancarEm)) {
                throw new IllegalStateException("o driver do " + onde + " lanca sem avisar");
            }
        }
    }
}
