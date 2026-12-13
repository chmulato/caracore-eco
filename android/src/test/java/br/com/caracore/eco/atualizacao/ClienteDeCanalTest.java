// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Cartilha do cliente de canal, com soquete de verdade.
 *
 * O que esta cartilha trava nao e a matematica do manifesto -- isso ja mora na
 * bancada de {@code ferramentas/ProvaCanalAtualizacao.java}, que roda sem rede
 * nenhuma. Aqui o que se prova e a costura: o que {@link ClienteDeCanal} faz
 * quando um soquete responde, quando um soquete nao responde, e quando um soquete
 * responde uma coisa que nao e o que foi combinado.
 *
 * Por que servidor real, e nao um duble de transporte: porque o transporte e
 * justamente a parte em questao. Um duble responderia o que eu mandasse, e a
 * cartilha ficaria verde sem nunca ter passado por {@code HttpURLConnection}, que
 * e onde moram o prazo de conexao, o prazo de leitura, o corpo de erro e a queda
 * no meio. Entao cada caso sobe um soquete de escuta em 127.0.0.1, com porta
 * escolhida pelo sistema, e aponta o cliente para ele. Nada aqui sai da maquina:
 * nem pedido a {@code api.caracore.com.br}, nem dependencia de provedor, e por
 * isso a cartilha roda sem internet.
 *
 * O servidor e escrito a mao, sobre {@link ServerSocket}, e nao tirado de uma
 * lib: {@code com.sun.net.httpserver} -- que era o que esta classe usava -- e API
 * da JVM, nao do Android, e por isso a compilacao de testes do Gradle nao a via
 * (11 erros em 29/11/2026). {@code java.net.ServerSocket} e {@link Socket} estao
 * nos dois mundos, entao o mesmo arquivo compila e roda na bancada de {@code
 * javac} e no {@code testDebugUnitTest}. O que ele sabe fazer e o minimo desta
 * cartilha: uma linha de pedido, as linhas de cabecalho, uma resposta com codigo,
 * {@code Content-Length} e corpo, e {@code Connection: close} para cada pedido
 * fechar a sua conexao -- sem keep-alive nao ha estado entre casos.
 *
 * As chaves sao geradas a cada caso e descartadas no mesmo minuto. O que importa
 * para a prova e a relacao entre a chave embutida no verificador e a chave que
 * assinou o corpo -- a mesma guarda do produto, com outros numeros.
 *
 * O caso de prazo de leitura e o preco desta cartilha: ele espera o servidor
 * calar alem do {@link ClienteDeCanal#PRAZO_LEITURA_MS}, de proposito, porque um
 * prazo que nunca foi disparado na bancada e um prazo que nao existe. Medido em
 * 28/11/2026: a classe inteira roda em 8,2 s com 23 casos, e seis desses segundos
 * sao daquele caso. Os outros 33 custam milissegundos. **Recontado em 05/12/2026**,
 * com a porta de {@link VersaoDoApp} na secao 8: **34** casos nesta classe, e a
 * suite inteira fecha com 420 casos entre 7,5 s e 8,7 s na mesma maquina, conforme
 * a carga -- o que nao muda e o custo: o caso de prazo segue sendo o unico que
 * custa segundos.
 *
 * Onde isto roda: na JVM. E teste de unidade, nao de aparelho -- o que inclui o
 * {@code testDebugUnitTest} do Gradle, que executa estas classes no Java da
 * maquina, sem Android no caminho.
 */
public class ClienteDeCanalTest {

    /** Endereco canonico da loja para a versao 1.1.0, montado por quem e dono dele. */
    private static final String URL_LOJA_1_1_0 = FichaDaLoja.urlOficial("1.1.0");

    /** Dois hashes de demonstracao: 64 hex minusculos cada, sem serem de arquivo real. */
    private static final String SHA_A =
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private static final String SHA_B =
            "fedcba9876543210fedcba9876543210fedcba9876543210fedcba9876543210";

    private static final String PUBLICADO_EM = "2026-11-28T14:00:00Z";

    private static final String PULOS = "\r\n";

    private ServerSocket escuta;
    private volatile boolean escutaViva;
    private File pastaCache;
    private String endereco;
    private CacheDoCanal cache;

    private volatile int statusServido = 200;
    private volatile byte[] corpoServido = "{}".getBytes(StandardCharsets.UTF_8);
    private volatile long atrasoServidoMs = 0L;
    private volatile Map<String, List<String>> ultimosCabecalhos;
    private volatile String ultimoCaminho;
    private volatile String ultimaConsulta;
    private volatile String ultimoMetodo;

    // ------------------------------------------------------------------ sobe e desce a bancada

    @Before
    public void sobeServidorLocalEpreparaPasta() throws IOException {
        pastaCache = Files.createTempDirectory("eco-canal-cache").toFile();
        escuta = new ServerSocket();
        escuta.bind(new InetSocketAddress("127.0.0.1", 0), 16);
        escutaViva = true;
        Thread fio = new Thread(new Runnable() {
            @Override
            public void run() {
                atendeAEscuta();
            }
        }, "eco-canal-bancada");
        fio.setDaemon(true);
        fio.start();
        endereco = "http://127.0.0.1:" + escuta.getLocalPort() + "/latest.json";
        cache = new CacheDoCanal(pastaCache);
    }

    @After
    public void derrubaServidorEJogaPastaFora() throws IOException {
        atrasoServidoMs = 0L;
        derrubaAEscuta();
        apagarRecursivo(pastaCache);
    }

    /** Aceita conexoes ate a escuta fechar; um pedido por conexao, sem estado entre eles. */
    private void atendeAEscuta() {
        while (escutaViva) {
            Socket soquete = null;
            try {
                soquete = escuta.accept();
                atendeUm(soquete);
            } catch (IOException ignora) {
                // a escuta fechou no meio de um caso, ou o cliente foi embora antes
                // de ler a resposta (o caso de prazo estourado): aqui isso e o esperado.
            } finally {
                try {
                    if (soquete != null) {
                        soquete.close();
                    }
                } catch (IOException ignora) {
                    // ja era.
                }
            }
        }
    }

    private void atendeUm(Socket soquete) throws IOException {
        soquete.setSoTimeout(8_000);
        InputStream entrada = soquete.getInputStream();
        String linha = leLinha(entrada);
        if (linha == null) {
            return;
        }
        String[] pedido = linha.split(" ");
        if (pedido.length < 2) {
            return;
        }
        ultimoMetodo = pedido[0];
        URI alvo = URI.create(pedido[1]);
        ultimoCaminho = alvo.getPath();
        ultimaConsulta = alvo.getRawQuery();
        Map<String, List<String>> cabecalhos = new LinkedHashMap<String, List<String>>();
        while (true) {
            String campo = leLinha(entrada);
            if (campo == null || campo.length() == 0) {
                break;
            }
            int doisPontos = campo.indexOf(':');
            if (doisPontos <= 0) {
                continue;
            }
            String nome = campo.substring(0, doisPontos).trim();
            String valor = campo.substring(doisPontos + 1).trim();
            List<String> valores = cabecalhos.get(nome);
            if (valores == null) {
                valores = new ArrayList<String>(1);
                cabecalhos.put(nome, valores);
            }
            valores.add(valor);
        }
        ultimosCabecalhos = cabecalhos;
        if (atrasoServidoMs > 0L) {
            try {
                Thread.sleep(atrasoServidoMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        byte[] corpo = corpoServido;
        StringBuilder cab = new StringBuilder(256);
        cab.append("HTTP/1.1 ").append(statusServido).append(' ').append(motivoHttp(statusServido))
                .append(PULOS);
        cab.append("Content-Type: application/json").append(PULOS);
        cab.append("Content-Length: ").append(corpo.length).append(PULOS);
        cab.append("Connection: close").append(PULOS).append(PULOS);
        OutputStream saida = soquete.getOutputStream();
        saida.write(cab.toString().getBytes(StandardCharsets.US_ASCII));
        if (corpo.length > 0) {
            saida.write(corpo);
        }
        saida.flush();
    }

    /** Uma linha do pedido, com CRLF ou LF; {@code null} no fim do fluxo. */
    private static String leLinha(InputStream entrada) throws IOException {
        StringBuilder sb = new StringBuilder(64);
        int b;
        while ((b = entrada.read()) != -1) {
            if (b == '\n') {
                return sb.toString();
            }
            if (b != '\r') {
                sb.append((char) b);
            }
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    /** So o que os casos desta cartilha usam; o numero, nao a frase, e o que o cliente le. */
    private static String motivoHttp(int status) {
        if (status == 200) {
            return "OK";
        }
        if (status == 404) {
            return "Not Found";
        }
        return "Resposta";
    }

    private void derrubaAEscuta() throws IOException {
        escutaViva = false;
        ServerSocket velha = escuta;
        escuta = null;
        if (velha != null) {
            velha.close();
        }
    }

    // ------------------------------------------------------------------ 1. os cinco campos pedidos

    @Test
    public void anuncioAssinadoMaisNovoDevolveOsCincoCamposEGuardaOsBytes() throws Exception {
        KeyPair casa = parDeChaves();
        byte[] envelope = envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), "");
        sirvo(200, envelope);

        ResultadoDaConferencia r = clienteDe(casa).conferir(1);

        assertEquals(r.motivo(), ResultadoDaConferencia.Estado.NOVIDADE, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.CONFERIDA, r.statusDaAssinatura());
        assertEquals("1.1.0", r.versaoMaisRecente());
        assertEquals(2, r.codigoDeVersao());
        assertEquals(URL_LOJA_1_1_0, r.enderecoOficialDeDownload());
        assertEquals(SHA_A, r.sha256Esperado());
        assertEquals(2_048_576L, r.tamanhoAnunciadoBytes());
        assertFalse("resposta da vez nao e memoria local", r.veioDoCache());
        assertTrue("o anuncio da vez tem de virar memoria do aparelho", cache.haResposta());
        assertTrue("a memoria guarda os bytes que conferiram, nao um resumo",
                Arrays.equals(envelope, cache.ler()));
        assertTrue(r.paraExibir(), r.paraExibir().contains("tem versao nova"));
        assertFalse("nenhum caminho de arquivo sai na linha da tela",
                r.paraExibir().contains(CacheDoCanal.ARQUIVO_DA_ULTIMA_RESPOSTA));
    }

    @Test
    public void mesmaVersaoAnunciadaDevolveJaAtualizadoSemQualquerAviso() throws Exception {
        KeyPair casa = parDeChaves();
        sirvo(200, envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), ""));

        ResultadoDaConferencia r = clienteDe(casa).conferir(2);

        assertEquals(r.motivo(), ResultadoDaConferencia.Estado.JA_ATUALIZADO, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.CONFERIDA, r.statusDaAssinatura());
        assertFalse("estar na ultima versao nao e novidade", r.anuncioMaisNovoQue(2));
        assertEquals("assinatura conferida com a chave da casa", r.avisoDeAssinatura());
        assertTrue(r.paraExibir(), r.paraExibir().contains("voce ja esta na versao 1.1.0"));
    }

    @Test
    public void minimoAcimaDoQueEstaNoAparelhoMarcaQueFicarComoEstaNaoEOpcao() throws Exception {
        KeyPair casa = parDeChaves();
        sirvo(200, envelope(casa, payloadEco(5, "1.4.0", urlLoja("1.4.0"), SHA_A, 2_048_576L, 3), ""));

        ClienteDeCanal cliente = clienteDe(casa);
        ResultadoDaConferencia abaixoDoMinimo = cliente.conferir(2);
        ResultadoDaConferencia entreMinimoEAnuncio = cliente.conferir(4);

        assertEquals(ResultadoDaConferencia.Estado.NOVIDADE, abaixoDoMinimo.estado());
        assertTrue("com 2 instalado e minimo 3, a tela nao pode oferecer 'depois'",
                abaixoDoMinimo.exigeAtualizacaoAcimaDoMinimo(2));
        assertFalse("com 4 instalado e minimo 3, o aparelho ja esta acima do piso",
                entreMinimoEAnuncio.exigeAtualizacaoAcimaDoMinimo(4));
        assertTrue(entreMinimoEAnuncio.anuncioMaisNovoQue(4));
    }

    // ------------------------------------------------------------------ 2. o canal sem anuncio

    @Test
    public void gatewayDizNotFoundEIssoNaoERedeNemInvencaoDeVersao() throws Exception {
        sirvo(404, "{\"error\":\"not_found\"}".getBytes(StandardCharsets.UTF_8));

        ResultadoDaConferencia r = clienteDe(parDeChaves()).conferir(1);

        assertEquals(ResultadoDaConferencia.Estado.CANAL_NAO_PUBLICADO, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.SEM_RESPOSTA, r.statusDaAssinatura());
        assertTrue("o motivo nomeia o corpo que a casa devolve hoje: " + r.motivo(),
                r.motivo().contains("not_found"));
        assertFalse("sem anuncio nao existe anuncio", r.temAnuncio());
        assertEquals(ResultadoDaConferencia.SEM_ANUNCIO, r.codigoDeVersao());
        assertEquals("", r.versaoMaisRecente());
        assertEquals("", r.enderecoOficialDeDownload());
        assertEquals("", r.sha256Esperado());
        assertFalse("nada foi guardado de uma resposta que nao anunciou nada", cache.haResposta());
        assertTrue(r.paraExibir(), r.paraExibir().contains("ainda nao publicou"));
    }

    @Test
    public void gatewayDizNoReleaseEOTambemCanalSemAnuncio() throws Exception {
        sirvo(404, "{\"error\":\"no_release\"}".getBytes(StandardCharsets.UTF_8));

        ResultadoDaConferencia r = clienteDe(parDeChaves()).conferir(1);

        assertEquals(ResultadoDaConferencia.Estado.CANAL_NAO_PUBLICADO, r.estado());
        assertTrue("o motivo nomeia o outro 404 da casa: " + r.motivo(),
                r.motivo().contains("no_release"));
    }

    @Test
    public void statusForaDeQuatroZeroQuatroETratadoComoAusenciaDeAnuncio() throws Exception {
        sirvo(403, "{\"error\":\"proibido\"}".getBytes(StandardCharsets.UTF_8));

        ResultadoDaConferencia r = clienteDe(parDeChaves()).conferir(1);

        assertEquals(ResultadoDaConferencia.Estado.SEM_REDE, r.estado());
        assertTrue("o codigo aparece no motivo, para o suporte: " + r.motivo(), r.motivo().contains("403"));
        assertFalse(r.temAnuncio());
    }

    // ------------------------------------------------------------------ 3. ausencia de rede

    @Test
    public void portaFechadaSemCacheDevolveSemRedeSemInventarUmNumero() throws Exception {
        derrubaAEscuta();

        ResultadoDaConferencia r = clienteDe(parDeChaves()).conferir(1);

        assertEquals(ResultadoDaConferencia.Estado.SEM_REDE, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.SEM_RESPOSTA, r.statusDaAssinatura());
        assertFalse(r.temAnuncio());
        assertFalse(r.veioDoCache());
        assertEquals(ResultadoDaConferencia.SEM_ANUNCIO, r.codigoDeVersao());
        assertEquals(ResultadoDaConferencia.SEM_ANUNCIO, r.tamanhoAnunciadoBytes());
        assertTrue("a recusa nomeia o tipo de falha: " + r.motivo(), r.motivo().contains("ConnectException"));
        assertEquals("o canal nao respondeu, entao nao houve o que conferir", r.avisoDeAssinatura());
        assertTrue(r.paraExibir(), r.paraExibir().contains("nada do funcionamento local muda"));
    }

    @Test
    public void portaFechadaComCacheValidoDazVersaoConhecidaEAvisaQueNAoFoiAvezQueRespondeu()
            throws Exception {
        KeyPair casa = parDeChaves();
        sirvo(200, envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), ""));
        assertEquals(ResultadoDaConferencia.Estado.NOVIDADE, clienteDe(casa).conferir(1).estado());

        derrubaAEscuta();
        ResultadoDaConferencia r = clienteDe(casa).conferir(1);

        assertEquals("a tela ainda precisa dizer a versao oficial que a casa anunciou",
                ResultadoDaConferencia.Estado.NOVIDADE, r.estado());
        assertTrue("e marcar de onde ela saiu", r.veioDoCache());
        assertTrue(r.temAnuncio());
        assertEquals("1.1.0", r.versaoMaisRecente());
        assertEquals(2, r.codigoDeVersao());
        assertEquals(ResultadoDaConferencia.Assinatura.CONFERIDA, r.statusDaAssinatura());
        assertTrue("o motivo nomeia a falha de rede antes da memoria: " + r.motivo(),
                r.motivo().contains("nao respondeu"));
        assertTrue("e diz que os numeros sao memoria: " + r.motivo(),
                r.motivo().contains("ultimo anuncio conferido"));
        assertTrue("a frase do lojista carrega a ressalva: " + r.paraExibir(),
                r.paraExibir().contains("ultimo anuncio guardado"));
    }

    @Test
    public void canalNaoPublicadoComCacheValidoMostraAMemoriaSemEsconderOQuatroZeroQuatro()
            throws Exception {
        KeyPair casa = parDeChaves();
        sirvo(200, envelope(casa, payloadEco(3, "1.2.0", urlLoja("1.2.0"), SHA_B, 3_072_000L, 1), ""));
        assertEquals(ResultadoDaConferencia.Estado.NOVIDADE, clienteDe(casa).conferir(1).estado());

        sirvo(404, "{\"error\":\"not_found\"}".getBytes(StandardCharsets.UTF_8));
        ResultadoDaConferencia r = clienteDe(casa).conferir(1);

        assertEquals(ResultadoDaConferencia.Estado.NOVIDADE, r.estado());
        assertTrue("veio da memoria, e isto a maquina pode ler", r.veioDoCache());
        assertEquals("1.2.0", r.versaoMaisRecente());
        assertEquals(3, r.codigoDeVersao());
        assertEquals(urlLoja("1.2.0"), r.enderecoOficialDeDownload());
        assertTrue("o motivo continua dizendo o que o canal respondeu agora: " + r.motivo(),
                r.motivo().contains("404 com not_found"));
    }

    @Test
    public void arquivoDeCacheTrocadoAMaoNaoViraAnuncio() throws Exception {
        KeyPair casa = parDeChaves();
        KeyPair intrusa = parDeChaves();
        sirvo(200, envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), ""));
        clienteDe(casa).conferir(1);
        assertTrue(cache.haResposta());

        escreveNoCache(envelope(intrusa, payloadEco(99, "9.9.9", urlLoja("9.9.9"), SHA_A, 1L, 1), ""));
        derrubaAEscuta();
        ResultadoDaConferencia r = clienteDe(casa).conferir(1);

        assertEquals(ResultadoDaConferencia.Estado.SEM_REDE, r.estado());
        assertEquals("uma memoria que nao confere e um evento, nao um silencio",
                ResultadoDaConferencia.Assinatura.RECUSADA, r.statusDaAssinatura());
        assertFalse("memoria adulterada nao pode virar versao na tela", r.temAnuncio());
        assertEquals(ResultadoDaConferencia.SEM_ANUNCIO, r.codigoDeVersao());
        assertTrue("a tela de suporte tem de saber que a memoria tambem falhou: " + r.motivo(),
                r.motivo().contains("tambem nao conferiu"));
    }

    // ------------------------------------------------------------------ 4. corpo que nao e anuncio

    @Test
    public void portalCativoHtmlERecusadoEMesmoComCacheNaoAssumeONada() throws Exception {
        KeyPair casa = parDeChaves();
        byte[] valido = envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), "");
        sirvo(200, valido);
        clienteDe(casa).conferir(1);

        sirvo(200, ("<!DOCTYPE html><html><head><title>Login do hotel</title></head><body>"
                + "<form>cole sua senha</form></body></html>").getBytes(StandardCharsets.UTF_8));
        ResultadoDaConferencia r = clienteDe(casa).conferir(1);

        assertEquals("um corpo que chegou e um evento, nao uma ausencia: a memoria nao o cobre",
                ResultadoDaConferencia.Estado.RESPOSTA_INVALIDA, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.NAO_CONFERIDA, r.statusDaAssinatura());
        assertFalse(r.temAnuncio());
        assertFalse("recusa nao chega por memoria", r.veioDoCache());
        assertTrue(r.paraExibir(), r.paraExibir().contains("nao e um anuncio valido"));
        assertTrue("o cache conserva a ultima resposta que conferiu, nao o lixo da vez",
                Arrays.equals(valido, cache.ler()));
    }

    @Test
    public void duzentosSemCorpoERespostaInvalidaComOMotivoCerto() {
        sirvo(200, new byte[0]);

        ResultadoDaConferencia r = clienteDe(parDeChaves()).conferir(1);

        assertEquals("o corpo vazio tem de chegar ao cliente como corpo vazio: " + r.motivo(),
                ResultadoDaConferencia.Estado.RESPOSTA_INVALIDA, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.NAO_CONFERIDA, r.statusDaAssinatura());
        assertTrue("o motivo diz o codigo visto: " + r.motivo(), r.motivo().contains("sem corpo nenhum"));
    }

    @Test
    public void corpoMaiorQueOTetoERecusadoSemVirarManifesto() {
        byte[] enorme = new byte[200_000];
        Arrays.fill(enorme, (byte) 'A');
        sirvo(200, enorme);

        ResultadoDaConferencia r = clienteDe(parDeChaves()).conferir(1);

        assertEquals(ResultadoDaConferencia.Estado.RESPOSTA_INVALIDA, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.NAO_CONFERIDA, r.statusDaAssinatura());
        assertTrue("o teto aparece na recusa com o numero: " + r.motivo(),
                r.motivo().contains("maior que o teto de " + CacheDoCanal.TETO_BYTES));
        assertFalse("nada de um corpo recusado vira memoria", cache.haResposta());
    }

    @Test
    public void envelopeSemPayloadDizQualCampoFalta() throws Exception {
        sirvo(200, "{\"signature\":\"aGVsbG8=\",\"versionName\":\"1.1.0\"}"
                .getBytes(StandardCharsets.UTF_8));

        ResultadoDaConferencia r = clienteDe(parDeChaves()).conferir(1);

        assertEquals(ResultadoDaConferencia.Estado.RESPOSTA_INVALIDA, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.NAO_CONFERIDA, r.statusDaAssinatura());
        assertTrue("a recusa nomeia o campo: " + r.motivo(), r.motivo().contains("payload"));
    }

    /**
     * O outro lado do envelope: o payload veio, a marca da assinatura nao. Uma
     * assinatura ausente cai no mesmo lugar de uma assinatura que nao bate, e esse e
     * o ponto do caso -- tratar "sem assinatura" como "ainda nao conferida" equivaleria
     * a aceitar o que nunca foi assinado.
     */
    @Test
    public void envelopeSemAssinaturaCaiNoMesmoLugarDeUmaAssinaturaQuebrada() throws Exception {
        KeyPair casa = parDeChaves();
        byte[] valido = envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), "");
        sirvo(200, valido);
        clienteDe(casa).conferir(1);

        sirvo(200, ("{\"payload\":\"" + base64(payloadEco(9, "9.9.9", urlLoja("9.9.9"), SHA_A, 1L, 1))
                + "\",\"versionName\":\"9.9.9\"}").getBytes(StandardCharsets.UTF_8));
        ResultadoDaConferencia r = clienteDe(casa).conferir(1);

        assertEquals("assinatura que falta e assinatura que mente dao a mesma recusa",
                ResultadoDaConferencia.Estado.ASSINATURA_RECUSADA, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.RECUSADA, r.statusDaAssinatura());
        assertFalse("sem assinatura nao existe anuncio aproveitado", r.temAnuncio());
        assertFalse("a memoria local nao cobre a falta de assinatura", r.veioDoCache());
        assertTrue(r.avisoDeAssinatura(), r.avisoDeAssinatura().contains("nao confere"));
        assertTrue("o cache conserva a ultima resposta que conferiu", Arrays.equals(valido, cache.ler()));
    }

    /**
     * Terceira forma de corpo errado: o JSON que para no meio, sintoma de uma conexao
     * cortada depois do cabecalho. Nao e ausencia de rede (algo chegou) e nao e
     * anuncio (nada chegou ao fim para ser assinado), entao e resposta invalida, e a
     * memoria do aparelho fica exatamente onde estava.
     */
    @Test
    public void envelopeCortadoNoMeioERecusadoSemTocarAMemoria() throws Exception {
        KeyPair casa = parDeChaves();
        byte[] valido = envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), "");
        sirvo(200, valido);
        clienteDe(casa).conferir(1);

        sirvo(200, Arrays.copyOf(valido, valido.length / 2));
        ResultadoDaConferencia r = clienteDe(casa).conferir(1);

        assertEquals("corpo pela metade nao e falta de rede: " + r.motivo(),
                ResultadoDaConferencia.Estado.RESPOSTA_INVALIDA, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.NAO_CONFERIDA, r.statusDaAssinatura());
        assertFalse(r.temAnuncio());
        assertTrue("a frase diz que dava para conferir nada: " + r.avisoDeAssinatura(),
                r.avisoDeAssinatura().contains("nao era um anuncio"));
        assertTrue("o corte aparece na recusa: " + r.motivo(), r.motivo().contains("aspas de fechamento"));
        assertTrue("a memoria guarda o ultimo inteiro, nao o pedaco", Arrays.equals(valido, cache.ler()));
    }

    @Test
    public void assinaturaDeOutraChaveRecusadaNaoSeCalaAtrasDaMemoriaLocal() throws Exception {
        KeyPair casa = parDeChaves();
        KeyPair intrusa = parDeChaves();
        byte[] valido = envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), "");
        sirvo(200, valido);
        clienteDe(casa).conferir(1);

        sirvo(200, envelope(intrusa, payloadEco(99, "9.9.9", urlLoja("9.9.9"), SHA_A, 1L, 1), ""));
        ResultadoDaConferencia r = clienteDe(casa).conferir(1);

        assertEquals("a unica recusa que nao pode virar silencio e a de assinatura",
                ResultadoDaConferencia.Estado.ASSINATURA_RECUSADA, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.RECUSADA, r.statusDaAssinatura());
        assertFalse(r.temAnuncio());
        assertFalse("a memoria local nao lava uma assinatura quebrada", r.veioDoCache());
        assertTrue(r.avisoDeAssinatura(), r.avisoDeAssinatura().contains("nao confere"));
        assertTrue("o cache nao e reescrito por um corpo recusado", Arrays.equals(valido, cache.ler()));
    }

    @Test
    public void manifestoDeOutroProdutoTemAssinaturaConferidaMasRecusaONomeDoCampo() throws Exception {
        KeyPair casa = parDeChaves();
        byte[] payloadDeGaspar = ("{\"appId\":\"gaspar\",\"channel\":\"stable\",\"versionCode\":9,"
                + "\"versionName\":\"1.7.4\",\"apkUrl\":\"" + urlLoja("1.7.4") + "\",\"sha256\":\"" + SHA_A
                + "\",\"sizeBytes\":10,\"publishedAt\":\"" + PUBLICADO_EM + "\",\"minVersionCode\":1}")
                        .getBytes(StandardCharsets.UTF_8);
        sirvo(200, envelope(casa, payloadDeGaspar, ""));

        ResultadoDaConferencia r = clienteDe(casa).conferir(1);

        assertEquals(ResultadoDaConferencia.Estado.RESPOSTA_INVALIDA, r.estado());
        assertEquals("a casa assinou, e o que assinou nao e do Eco: a assinatura esta conferida",
                ResultadoDaConferencia.Assinatura.CONFERIDA, r.statusDaAssinatura());
        assertTrue("o campo aparecido na tela e appId: " + r.motivo(), r.motivo().contains("appId"));
        assertFalse(r.temAnuncio());
    }

    @Test
    public void pacoteAnunciadoNaLojaComNomeQueNaoEODaVersaoERecusadoPeloTransporte() throws Exception {
        KeyPair casa = parDeChaves();
        String plantado = "https://download.caracore.com.br/eco/caracore-eco-0.9.0.apk";
        sirvo(200, envelope(casa, payloadEco(2, "1.1.0", plantado, SHA_A, 2_048_576L, 1), ""));

        ResultadoDaConferencia r = clienteDe(casa).conferir(1);

        assertEquals(ResultadoDaConferencia.Estado.RESPOSTA_INVALIDA, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.CONFERIDA, r.statusDaAssinatura());
        assertTrue("a recusa diz o nome canonico esperado, para quem publica: " + r.motivo(),
                r.motivo().contains(URL_LOJA_1_1_0));
        assertFalse("arquivo plantado no servidor certo nao vira endereco de download", r.temAnuncio());
    }

    @Test
    public void espelhoAbertoComNomesQueOGatewayUsaDeVerdadeNaoMoveAResposta() throws Exception {
        KeyPair casa = parDeChaves();
        byte[] comEspelhoMentiroso = envelope(casa,
                payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1),
                "\"key_id\":\"eco-2026-11\",\"version\":\"9.9.9\",\"versionCode\":999,"
                        + "\"downloadUrl\":\"https://exemplo.com/malicia.apk\",\"sha256\":"
                        + "\"0000000000000000000000000000000000000000000000000000000000000000\"");
        byte[] soOPayload = envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), "");
        ClienteDeCanal cliente = clienteDe(casa);

        sirvo(200, comEspelhoMentiroso);
        ResultadoDaConferencia comEspelho = cliente.conferir(1);
        cache.apagar();
        sirvo(200, soOPayload);
        ResultadoDaConferencia semEspelho = cliente.conferir(1);

        assertEquals(comEspelho.versaoMaisRecente(), semEspelho.versaoMaisRecente());
        assertEquals("1.1.0", comEspelho.versaoMaisRecente());
        assertEquals(2, comEspelho.codigoDeVersao());
        assertEquals(URL_LOJA_1_1_0, comEspelho.enderecoOficialDeDownload());
        assertEquals(SHA_A, comEspelho.sha256Esperado());
        assertFalse("nada de exemplo.com saiu daqui",
                comEspelho.enderecoOficialDeDownload().contains("exemplo.com"));
    }

    // ------------------------------------------------------------------ 5. o prazo, medido no relogio

    @Test
    public void servidorQueDemoraAlmDoPrazoDeLeituraCaiComOMotivoNomeadoENaoPendura() throws Exception {
        KeyPair casa = parDeChaves();
        sirvo(200, envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), ""));
        atrasoServidoMs = ClienteDeCanal.PRAZO_LEITURA_MS + 500L;

        long antes = System.currentTimeMillis();
        ResultadoDaConferencia r = clienteDe(casa).conferir(1);
        long gastou = System.currentTimeMillis() - antes;
        atrasoServidoMs = 0L;

        assertEquals(ResultadoDaConferencia.Estado.SEM_REDE, r.estado());
        assertTrue("a recusa nomeia o prazo estourado: " + r.motivo(),
                r.motivo().contains("SocketTimeoutException"));
        assertTrue("o prazo de " + ClienteDeCanal.PRAZO_LEITURA_MS + " ms tem de ser o que derruba, e nao"
                + " a teimosia do servidor: gastou " + gastou + " ms",
                gastou < ClienteDeCanal.PRAZO_LEITURA_MS + 3_000L);
        assertTrue("o tempo medido sai no resultado, para a tela de suporte: " + r.tempoDeRespostaMs(),
                r.tempoDeRespostaMs() >= 1_000L && r.tempoDeRespostaMs() <= gastou + 500L);
        assertFalse("um corpo que nunca chegou nao vira anuncio", r.temAnuncio());
    }

    // ------------------------------------------------------------------ 6. o pedido que sai da maquina

    @Test
    public void pedidoQueSaiNaoCarregaNadaDoAparelhoNemDaLoja() throws Exception {
        KeyPair casa = parDeChaves();
        sirvo(200, envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), ""));

        clienteDe(casa).conferir(1);

        assertEquals("GET", ultimoMetodo);
        assertEquals("/latest.json", ultimoCaminho);
        assertNull("consulta no endereco seria o veiculo de um identificador viajando sem ninguem querer",
                ultimaConsulta);
        assertNotNull(ultimosCabecalhos);
        assertEquals(ClienteDeCanal.PEDIDO_USER_AGENT, primeiroValor("User-Agent"));
        assertEquals("application/json", primeiroValor("Accept"));
        assertNull("o canal nao precisa saber quem liga: nada de Cookie",
                primeiroValor("Cookie"));
        assertNull(primeiroValor("Authorization"));
        String nomeDeQuemUsa = System.getProperty("user.name", "").toLowerCase(Locale.ROOT);
        for (Map.Entry<String, List<String>> campo : ultimosCabecalhos.entrySet()) {
            for (String valor : campo.getValue()) {
                String baixo = valor.toLowerCase(Locale.ROOT);
                assertFalse("cabecalho com a maquina que compila: " + valor,
                        baixo.contains("java") || baixo.contains("jdk") || baixo.contains("hotspot")
                                || baixo.contains("windows"));
                if (nomeDeQuemUsa.length() > 2) {
                    assertFalse("cabecalho com o nome de quem esta na frente do computador",
                            baixo.contains(nomeDeQuemUsa));
                }
            }
        }
    }

    // ------------------------------------------------------------------ 7. a guarda de origem

    @Test
    public void enderecoForaDaGuardaDeOrigemRecusaAntesDeAbrirSoquete() {
        VerificadorDeCanal verificador = new VerificadorDeCanal(parDeChaves().getPublic());
        CacheDoCanal pasta = new CacheDoCanal(pastaCache);

        recusaEndereco(verificador, pasta, "http://exemplo.com/latest.json");
        recusaEndereco(verificador, pasta, "http://api.caracore.com.br/releases/eco/latest.json");
        recusaEndereco(verificador, pasta, "https://api.caracore.com.br/releases/eco/latest.json?a=1");
        recusaEndereco(verificador, pasta, "https://api.caracore.com.br/releases/eco/latest.json#x");
        recusaEndereco(verificador, pasta, "https://casa:senha@api.caracore.com.br/latest.json");
        recusaEndereco(verificador, pasta, "ftp://127.0.0.1/latest.json");
        recusaEndereco(verificador, pasta, "latest.json");
        recusaEndereco(verificador, pasta, "");
        recusaEndereco(verificador, pasta, null);

        new ClienteDeCanal("http://127.0.0.1:9/latest.json", verificador, pasta);
        new ClienteDeCanal("http://localhost:9/latest.json", verificador, pasta);
        new ClienteDeCanal("https://api.caracore.com.br/releases/eco/latest.json", verificador, pasta);
    }

    @Test
    public void clienteDoAppNasceComAChaveDaCasaSemAbrirSoquete() {
        ClienteDeCanal cliente = ClienteDeCanal.doApp(pastaCache);
        assertEquals("o cliente do aplicativo aponta para o endereco fixo da casa",
                PlanejadorDeCanal.enderecoDoManifesto(), cliente.endereco());
        assertFalse("montar o cliente nao gasta rede nem dados da loja", cache.haResposta());
        try {
            ChaveDoCanal.deBase64("");
            fail("linha vazia tem de recusar com nome, nao virar chave qualquer");
        } catch (RecusaCanal semChave) {
            assertTrue("a recusa nomeia o campo: " + semChave.getMessage(),
                    semChave.getMessage().contains("chave publica"));
        }
    }

    @Test
    public void dependenciaNulaRecusaComNomeEONaoComPonteiroVazio() {
        try {
            new ClienteDeCanal(endereco, null, new CacheDoCanal(pastaCache));
            fail("montar cliente sem verificador tem de recusar");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("verificador"));
        }
        try {
            new ClienteDeCanal(endereco, new VerificadorDeCanal(parDeChaves().getPublic()), null);
            fail("montar cliente sem cache tem de recusar");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("cache"));
        }
    }

    // ------------------------------------------------------- 8. a porta da leitura instalada

    /**
     * Os casos abaixo refazem os contatos de cima pela porta de {@link VersaoDoApp}
     * -- a porta que o celular usa, porque o {@code versionCode} instalado e um
     * {@code long} desde o API 28. O transporte nao mudou nada (as portas de
     * {@code int} continuam verdes com os mesmos numeros, secoes 1 a 7), entao o
     * que se trava aqui e a costura: quem decide a faixa passou a ser a leitura, nao
     * um numero solto que o chamador teve de adivinhar.
     */
    @Test
    public void leituraMaisAntigaQueOAnuncioAbreNovidadePelaPortaDaLeitura() throws Exception {
        KeyPair casa = parDeChaves();
        byte[] valido = envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), "");
        sirvo(200, valido);

        ResultadoDaConferencia r = clienteDe(casa).conferir(instalada(1));

        assertEquals(r.motivo(), ResultadoDaConferencia.Estado.NOVIDADE, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.CONFERIDA, r.statusDaAssinatura());
        assertTrue("anuncio assinado e mais novo que a leitura: " + r.motivo(),
                r.anuncioMaisNovoQue(instalada(1)));
        assertFalse("resposta da vez nao e memoria local", r.veioDoCache());
        assertEquals("1.1.0", r.versaoMaisRecente());
        assertTrue("os bytes que conferiram viram memoria do aparelho", Arrays.equals(valido, cache.ler()));
        assertEquals("a faixa falada com a leitura diz o mesmo que a falada com o numero",
                AvisoDeNovidade.Tipo.NOVIDADE, new AvisoDeNovidade(r, instalada(1)).tipo());
    }

    @Test
    public void leituraIgualOuMaisNovaQueOManifestoNaoOfereceNemDowngrade() throws Exception {
        KeyPair casa = parDeChaves();
        sirvo(200, envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), ""));
        ClienteDeCanal cliente = clienteDe(casa);

        ResultadoDaConferencia igual = cliente.conferir(instalada(2));
        ResultadoDaConferencia maisNova = cliente.conferir(instalada(3));

        assertEquals(ResultadoDaConferencia.Estado.JA_ATUALIZADO, igual.estado());
        assertEquals(ResultadoDaConferencia.Estado.JA_ATUALIZADO, maisNova.estado());
        assertFalse(igual.anuncioMaisNovoQue(instalada(2)));
        assertFalse("o canal nao oferece voltar para tras", maisNova.anuncioMaisNovoQue(instalada(3)));
        assertEquals(AvisoDeNovidade.Tipo.NADA, new AvisoDeNovidade(igual, instalada(2)).tipo());
        assertEquals(AvisoDeNovidade.Tipo.NADA, new AvisoDeNovidade(maisNova, instalada(3)).tipo());
        assertTrue("sem novidade a frase e a de sempre: " + igual.motivo(),
                igual.motivo().contains("a versao que ja esta aqui"));
    }

    @Test
    public void leituraNadaNaoAbreFaixaEMostraQueNaoHouveComparacao() throws Exception {
        KeyPair casa = parDeChaves();
        sirvo(200, envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), ""));

        ResultadoDaConferencia r = clienteDe(casa).conferir(VersaoDoApp.NADA);

        assertEquals("o anuncio conferido e verdadeiro, quem falta e a comparacao",
                ResultadoDaConferencia.Estado.JA_ATUALIZADO, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.CONFERIDA, r.statusDaAssinatura());
        assertTrue("os campos assinados valem mesmo sem leitura", r.temAnuncio());
        assertEquals("1.1.0", r.versaoMaisRecente());
        assertFalse(r.anuncioMaisNovoQue(VersaoDoApp.NADA));
        assertFalse("sem leitura nao existe filtro de minimo",
                r.exigeAtualizacaoAcimaDoMinimo(VersaoDoApp.NADA));
        assertEquals(AvisoDeNovidade.Tipo.NADA, new AvisoDeNovidade(r, VersaoDoApp.NADA).tipo());
        assertTrue("o motivo diz o que nao aconteceu: " + r.motivo(), r.motivo().contains("nao foi lida"));
    }

    @Test
    public void leituraNulaRespondeComoNadaEINaoViraVersaoZero() throws Exception {
        KeyPair casa = parDeChaves();
        sirvo(200, envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), ""));

        ResultadoDaConferencia r = clienteDe(casa).conferir((VersaoDoApp) null);

        assertEquals(ResultadoDaConferencia.Estado.JA_ATUALIZADO, r.estado());
        assertFalse("dependencia nula nao vira codigo zero", r.anuncioMaisNovoQue(null));
        assertEquals(AvisoDeNovidade.Tipo.NADA, new AvisoDeNovidade(r, null).tipo());
        assertTrue("a frase nomeia a ausencia em vez de mentir um numero: " + r.motivo(),
                r.motivo().contains("nao foi lida"));
    }

    @Test
    public void codigoInstaladoAcimaDoIntComparaEmLongENaoOfereceOPacoteQueJaEstaAqui()
            throws Exception {
        KeyPair casa = parDeChaves();
        sirvo(200, envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), ""));
        ClienteDeCanal cliente = clienteDe(casa);
        long alemDoInt = 1L << 31;

        ResultadoDaConferencia pelaLeitura = cliente.conferir(instaladaLonga(alemDoInt));
        ResultadoDaConferencia peloNumeroEsmagado = cliente.conferir((int) alemDoInt);

        assertEquals("dois elevado a trinta e um instalado contra dois anunciado: nao ha novidade",
                ResultadoDaConferencia.Estado.JA_ATUALIZADO, pelaLeitura.estado());
        assertEquals("a porta de int esmagada diria o contrario, e e por isso que o celular nao usa ela",
                ResultadoDaConferencia.Estado.NOVIDADE, peloNumeroEsmagado.estado());
        assertEquals(AvisoDeNovidade.Tipo.NADA,
                new AvisoDeNovidade(pelaLeitura, instaladaLonga(alemDoInt)).tipo());
    }

    @Test
    public void leituraAbaixoDoMinimoAvancaParaAcimaDoMinimoENoMinimoFicaNoSimples() throws Exception {
        KeyPair casa = parDeChaves();
        sirvo(200, envelope(casa, payloadEco(5, "1.4.0", urlLoja("1.4.0"), SHA_A, 2_048_576L, 3), ""));
        ClienteDeCanal cliente = clienteDe(casa);

        ResultadoDaConferencia abaixo = cliente.conferir(instalada(2));
        ResultadoDaConferencia noMinimo = cliente.conferir(instalada(3));

        assertEquals(ResultadoDaConferencia.Estado.NOVIDADE, abaixo.estado());
        assertTrue("com 2 instalado e minimo 3, a tela nao pode oferecer 'depois'",
                abaixo.exigeAtualizacaoAcimaDoMinimo(instalada(2)));
        assertEquals(AvisoDeNovidade.Tipo.NOVIDADE_ACIMA_DO_MINIMO,
                new AvisoDeNovidade(abaixo, instalada(2)).tipo());
        assertFalse(noMinimo.exigeAtualizacaoAcimaDoMinimo(instalada(3)));
        assertEquals(AvisoDeNovidade.Tipo.NOVIDADE, new AvisoDeNovidade(noMinimo, instalada(3)).tipo());
    }

    @Test
    public void quatroZeroQuatroPelaPortaDaLeituraECanalSemAnuncioSemNumeroInventado() throws Exception {
        sirvo(404, "{\"error\":\"not_found\"}".getBytes(StandardCharsets.UTF_8));

        ResultadoDaConferencia r = clienteDe(parDeChaves()).conferir(instalada(1));

        assertEquals(ResultadoDaConferencia.Estado.CANAL_NAO_PUBLICADO, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.SEM_RESPOSTA, r.statusDaAssinatura());
        assertFalse(r.temAnuncio());
        assertEquals(ResultadoDaConferencia.SEM_ANUNCIO, r.codigoDeVersao());
        assertEquals("sem anuncio a leitura nao abre nada",
                AvisoDeNovidade.Tipo.NADA, new AvisoDeNovidade(r, instalada(1)).tipo());
        assertFalse("nada foi guardado de uma resposta que nao anunciou nada", cache.haResposta());
    }

    @Test
    public void memoriaConferidaAssumeOPedidoDaLeituraSemEsconderQuemNaoRespondeu() throws Exception {
        KeyPair casa = parDeChaves();
        sirvo(200, envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), ""));
        assertEquals(ResultadoDaConferencia.Estado.NOVIDADE,
                clienteDe(casa).conferir(instalada(1)).estado());

        derrubaAEscuta();
        ResultadoDaConferencia semContato = clienteDe(casa).conferir(instalada(1));
        assertEquals("a memoria nao reabre faixa depois de o lojista atualizar na mao",
                AvisoDeNovidade.Tipo.NADA,
                new AvisoDeNovidade(clienteDe(casa).conferir(instalada(2)), instalada(2)).tipo());

        assertEquals(ResultadoDaConferencia.Estado.NOVIDADE, semContato.estado());
        assertTrue("o que aparece e memoria, e a frase diz isso", semContato.veioDoCache());
        assertTrue("o contato da vez continua nomeado: " + semContato.motivo(),
                semContato.motivo().contains("nao respondeu"));
        assertEquals(AvisoDeNovidade.Tipo.NOVIDADE, new AvisoDeNovidade(semContato, instalada(1)).tipo());
    }

    @Test
    public void portalCativoPelaPortaDaLeituraERespostaInvalidaEAFaixaFicaCalada() throws Exception {
        sirvo(200, ("<!DOCTYPE html><html><body><form>cole sua senha</form></body></html>")
                .getBytes(StandardCharsets.UTF_8));

        ResultadoDaConferencia r = clienteDe(parDeChaves()).conferir(instalada(1));

        assertEquals(ResultadoDaConferencia.Estado.RESPOSTA_INVALIDA, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.NAO_CONFERIDA, r.statusDaAssinatura());
        assertFalse(r.temAnuncio());
        assertFalse("corpo recusado nao vira memoria", cache.haResposta());
        assertEquals("corpo que nao e anuncio nao vira convite",
                AvisoDeNovidade.Tipo.NADA, new AvisoDeNovidade(r, instalada(1)).tipo());
    }

    @Test
    public void assinaturaDeOutraChavePelaPortaDaLeituraRecusaSemCavarAtrasDaMemoria() throws Exception {
        KeyPair casa = parDeChaves();
        KeyPair intrusa = parDeChaves();
        byte[] valido = envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), "");
        sirvo(200, valido);
        clienteDe(casa).conferir(instalada(1));

        sirvo(200, envelope(intrusa, payloadEco(9, "9.9.9", urlLoja("9.9.9"), SHA_B, 2_048_576L, 1), ""));
        ResultadoDaConferencia r = clienteDe(casa).conferir(instalada(1));

        assertEquals("a unica recusa que nao pode virar silencio e a de assinatura",
                ResultadoDaConferencia.Estado.ASSINATURA_RECUSADA, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.RECUSADA, r.statusDaAssinatura());
        assertFalse("recusa nao mostra numero", r.temAnuncio());
        assertFalse("nem com leitura presente a memoria encobre uma recusa", r.veioDoCache());
        assertEquals(AvisoDeNovidade.Tipo.NADA, new AvisoDeNovidade(r, instalada(1)).tipo());
        assertTrue("o cache nao e reescrito por um corpo recusado", Arrays.equals(valido, cache.ler()));
    }

    @Test
    public void semRedePelaPortaDaLeituraDevolveSemRedeENadaDoInstaladoMuda() throws Exception {
        derrubaAEscuta();

        ResultadoDaConferencia r = clienteDe(parDeChaves()).conferir(instalada(1));

        assertEquals(ResultadoDaConferencia.Estado.SEM_REDE, r.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.SEM_RESPOSTA, r.statusDaAssinatura());
        assertFalse(r.temAnuncio());
        assertFalse(r.veioDoCache());
        assertEquals(AvisoDeNovidade.Tipo.NADA, new AvisoDeNovidade(r, instalada(1)).tipo());
        assertTrue("o uso offline segue inteiro: " + r.paraExibir(),
                r.paraExibir().contains("nada do funcionamento local muda"));
    }

    /**
     * "Sem novidade" tem duas caras que o lojista entende diferente: o canal anuncia
     * exatamente o que esta aqui, ou anuncia algo mais antigo. O estado e o mesmo nos
     * dois casos, e a frase nao pode ser a mesma nos dois -- dizer "a versao que ja
     * esta aqui" para um anuncio atrasado e afirmar na tela de suporte algo que a
     * propria conta desmente. As duas portas tem de concordar, senao a linha muda
     * conforme quem chamou.
     */
    @Test
    public void anuncioMaisAntigoQueALeituraNaoSeChamaDeUltimaVersao() throws Exception {
        KeyPair casa = parDeChaves();
        sirvo(200, envelope(casa, payloadEco(2, "1.1.0", URL_LOJA_1_1_0, SHA_A, 2_048_576L, 1), ""));
        ClienteDeCanal cliente = clienteDe(casa);

        ResultadoDaConferencia atrasado = cliente.conferir(instalada(3));
        ResultadoDaConferencia atrasadoPeloNumero = cliente.conferir(3);
        ResultadoDaConferencia igual = cliente.conferir(instalada(2));

        assertEquals(ResultadoDaConferencia.Estado.JA_ATUALIZADO, atrasado.estado());
        assertEquals(ResultadoDaConferencia.Assinatura.CONFERIDA, atrasado.statusDaAssinatura());
        assertFalse("anuncio atrasado nao vira novidade pela leitura",
                atrasado.anuncioMaisNovoQue(instalada(3)));
        assertFalse("nem pelo numero solto", atrasadoPeloNumero.anuncioMaisNovoQue(3));
        assertEquals("a faixa continua calada: o aparelho ja esta na frente",
                AvisoDeNovidade.Tipo.NADA, new AvisoDeNovidade(atrasado, instalada(3)).tipo());
        assertTrue("a linha diz que o atraso e do canal: " + atrasado.motivo(),
                atrasado.motivo().contains("mais antiga"));
        assertTrue("a porta de int diz o mesmo: " + atrasadoPeloNumero.motivo(),
                atrasadoPeloNumero.motivo().contains("mais antiga"));
        assertTrue("igualdade segue dita palavra por palavra como era: " + igual.motivo(),
                igual.motivo().contains("o gateway anuncia a versao que ja esta aqui"));
    }

    // ------------------------------------------------------------------ ferramentas da cartilha

    /**
     * Primeiro valor de um cabecalho do pedido que chegou, sem depender de maiuscula
     * ou minuscula: quem escreve o nome do cabecalho e o {@code HttpURLConnection},
     * e o que esta cartilha confere e o conteudo, nao a grafia.
     */
    private String primeiroValor(String nome) {
        Map<String, List<String>> cabecalhos = ultimosCabecalhos;
        if (cabecalhos == null) {
            return null;
        }
        for (Map.Entry<String, List<String>> campo : cabecalhos.entrySet()) {
            if (campo.getKey().equalsIgnoreCase(nome)) {
                List<String> valores = campo.getValue();
                return valores == null || valores.isEmpty() ? null : valores.get(0);
            }
        }
        return null;
    }

    private void sirvo(int status, byte[] corpo) {
        statusServido = status;
        corpoServido = corpo;
        atrasoServidoMs = 0L;
    }

    private ClienteDeCanal clienteDe(KeyPair par) {
        return new ClienteDeCanal(endereco, new VerificadorDeCanal(par.getPublic()), cache);
    }

    /** Par descartavel do caso. O que importa e a relacao chave-que-assina x chave-do-verificador. */
    private KeyPair parDeChaves() {
        try {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (Exception e) {
            fail("esta JVM nao fala Ed25519: " + e);
            return null;
        }
    }

    private void recusaEndereco(VerificadorDeCanal verificador, CacheDoCanal pasta, String endereco) {
        try {
            new ClienteDeCanal(endereco, verificador, pasta);
            fail("o endereco passou sem guarda: " + endereco);
        } catch (RecusaCanal e) {
            assertTrue("a recusa de endereco nomeia a guarda: " + e.getMessage(),
                    e.getMessage().contains("endereco do manifesto"));
        }
    }

    /** O endereco canonico da loja para a versao que o anuncio traz, montado por quem e dono dele. */
    private static String urlLoja(String versionName) {
        return FichaDaLoja.urlOficial(versionName);
    }

    /**
     * A leitura do aparelho falada como o celular a entrega, so que pelo caminho
     * curto: {@code codigoLongo} ausente, como num API anterior a 28. Positivo e o
     * unico caso que vira leitura presente -- zero e negativo sao {@code NADA}, e nao
     * versao zero.
     */
    private static VersaoDoApp instalada(int codigoCurto) {
        return VersaoDoApp.de(new VersaoDoApp.Bruto(codigoCurto, VersaoDoApp.SEM_CODIGO_LONGO, "1.0.0"));
    }

    /** A mesma leitura pelo caminho longo, o que ganha a partir do API 28. */
    private static VersaoDoApp instaladaLonga(long codigoLongo) {
        return VersaoDoApp.de(new VersaoDoApp.Bruto((int) codigoLongo, codigoLongo, "1.0.0"));
    }

    private static byte[] payloadEco(int versionCode, String versionName, String apkUrl, String sha256,
            long sizeBytes, int minVersionCode) {
        StringBuilder sb = new StringBuilder(512);
        sb.append('{');
        sb.append("\"appId\":\"eco\",");
        sb.append("\"channel\":\"stable\",");
        sb.append("\"versionCode\":").append(versionCode).append(',');
        sb.append("\"versionName\":\"").append(versionName).append("\",");
        sb.append("\"apkUrl\":\"").append(apkUrl).append("\",");
        sb.append("\"sha256\":\"").append(sha256).append("\",");
        sb.append("\"sizeBytes\":").append(sizeBytes).append(',');
        sb.append("\"publishedAt\":\"").append(PUBLICADO_EM).append("\",");
        sb.append("\"minVersionCode\":").append(minVersionCode);
        sb.append('}');
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** O envelope do gateway: payload e assinatura em base64, e um espelho aberto opcional. */
    private static byte[] envelope(KeyPair par, byte[] payload, String espelhoAberto) {
        try {
            Signature assinatura = Signature.getInstance("Ed25519");
            assinatura.initSign(par.getPrivate());
            assinatura.update(payload);
            StringBuilder sb = new StringBuilder(2048);
            sb.append("{\"payload\":\"").append(base64(payload))
                    .append("\",\"signature\":\"").append(base64(assinatura.sign())).append('"');
            if (espelhoAberto.length() > 0) {
                sb.append(',').append(espelhoAberto);
            }
            sb.append('}');
            return sb.toString().getBytes(StandardCharsets.UTF_8);
        } catch (Exception e) {
            fail("nao deu para montar o envelope de teste: " + e);
            return null;
        }
    }

    private static String base64(byte[] dados) {
        return Base64.getEncoder().encodeToString(dados);
    }

    private void escreveNoCache(byte[] corpo) throws IOException {
        OutputStream saida = new FileOutputStream(cache.arquivo());
        try {
            saida.write(corpo);
        } finally {
            saida.close();
        }
    }

    private static void apagarRecursivo(File origem) {
        if (origem == null || !origem.exists()) {
            return;
        }
        File[] filhos = origem.listFiles();
        if (filhos != null) {
            for (int i = 0; i < filhos.length; i++) {
                apagarRecursivo(filhos[i]);
            }
        }
        origem.delete();
    }
}
