// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/**
 * A ronda dos radios: os tres degraus na ordem, as tres respostas possiveis da sonda e as
 * contas de quem nao respondeu.
 *
 * O que a cartilha ganha aqui que o arquivo do celular nunca deu: cada degrau pode ser feito
 * recusar de verdade, um de cada vez, sem permissao pendente, sem banco ilegivel e sem aparelho
 * na mao. As janelas em si sao do {@link EstadoDosRadios}; o que se prova aqui e o quando-perguntar
 * e o o-que-fazer-quando-silencia, que e justamente onde a loja pode ser enganada por um "o
 * Bluetooth nao desligou" que na verdade nunca foi ouvido.
 */
public class RondaDosRadiosTest {

    private static final long MINUTO = 60_000L;
    private static final long HORA = 3_600_000L;

    /** Trilho compartilhado: e o unico jeito de ver a ORDEM entre degraus de objetos diversos. */
    private static final class Diario {
        private final List<String> trilho = new ArrayList<String>();

        private void add(String passo) {
            trilho.add(passo);
        }

        private List<String> trilho() {
            return trilho;
        }
    }

    /** A sonda que a cartilha manda: resposta combinada de mao, com conta de perguntas feitas. */
    private static final class SondaFalsa implements RondaDosRadios.Sonda {
        private final Diario diario;
        private Boolean blue = Boolean.TRUE;
        private Boolean rede = Boolean.TRUE;
        private boolean estoura;
        private int perguntasBlue;
        private int perguntasRede;

        private SondaFalsa(Diario diario) {
            this.diario = diario;
        }

        @Override
        public Boolean bluetoothLigado() {
            diario.add("sonda-bluetooth");
            perguntasBlue++;
            if (estoura) {
                throw new SecurityException("BLUETOOTH_CONNECT ainda nao foi concedida");
            }
            return blue;
        }

        @Override
        public Boolean wifiLigado() {
            diario.add("sonda-wifi");
            perguntasRede++;
            if (estoura) {
                throw new SecurityException("estado da rede indisponivel");
            }
            return rede;
        }
    }

    /** O registro do aviso: aceita, recusa sem estourar, ou estoura como o contexto sem fila. */
    private static final class CampainhaFalsa implements RondaDosRadios.Campainha {
        private final Diario diario;
        private boolean aceita = true;
        private boolean estoura;
        private int anexacoes;
        private RondaDosRadios.Alarme recebido;

        private CampainhaFalsa(Diario diario) {
            this.diario = diario;
        }

        @Override
        public boolean anexar(RondaDosRadios.Alarme alarme) {
            diario.add("campainha");
            anexacoes++;
            if (estoura) {
                throw new IllegalStateException("contexto sem fila de broadcast");
            }
            if (!aceita) {
                return false;
            }
            recebido = alarme;
            return true;
        }
    }

    /** O arquivo das janelas: reloga, estoura, ou reloga entregando o que ja gravou. */
    private static final class ArquivoFalso implements RondaDosRadios.Arquivo {
        private final Diario diario;
        private final List<EstadoDosRadios.Janela> gravadas = new ArrayList<EstadoDosRadios.Janela>();
        private int religacoes;
        private boolean estoura;

        private ArquivoFalso(Diario diario) {
            this.diario = diario;
        }

        @Override
        public void religar(EstadoDosRadios historico) {
            diario.add("arquivo");
            religacoes++;
            if (estoura) {
                throw new IllegalStateException("banco fechado no instante de abrir");
            }
            historico.restaurar(new ArrayList<EstadoDosRadios.Janela>(gravadas));
        }
    }

    @Test
    public void degrausAcontecemNaOrdemArquivoSementeCampainha() {
        Diario diario = new Diario();
        RondaDosRadios ronda = new RondaDosRadios(new SondaFalsa(diario), new CampainhaFalsa(diario),
                new ArquivoFalso(diario));

        ronda.vigiar(10 * HORA);

        assertEquals(Arrays.asList("arquivo", "sonda-bluetooth", "sonda-wifi", "campainha"),
                diario.trilho());
    }

    /**
     * A razao de o arquivo vir antes da semente, e nao preferencia de estilo: a janela que
     * atravessou a noite e a MESMA linha, entao a semente de hoje precisa encontra-la aberta.
     * Inverter a ordem deixaria o trecho das 21h de ontem comecando no relogio de hoje.
     */
    @Test
    public void janelaQueAtravessouANoiteNaoReabreNoRelogioDeHoje() {
        Diario diario = new Diario();
        SondaFalsa sonda = new SondaFalsa(diario);
        ArquivoFalso arquivo = new ArquivoFalso(diario);
        RondaDosRadios ronda = new RondaDosRadios(sonda, new CampainhaFalsa(diario), arquivo);

        long ontem = 20 * HORA;
        long hoje = ontem + 13 * HORA;
        arquivo.gravadas.add(new EstadoDosRadios.Janela(EstadoDosRadios.Radio.BLUETOOTH, false, ontem, 0L));
        sonda.blue = Boolean.FALSE;
        sonda.rede = null;

        ronda.vigiar(hoje);

        EstadoDosRadios.Janela aberta = ronda.historico().janelaEmAndamento(EstadoDosRadios.Radio.BLUETOOTH);
        assertNotNull("a janela lida do arquivo segue aberta", aberta);
        assertEquals("a semente nao reabre o que o arquivo ja tinha", ontem, aberta.inicioMs);
        assertEquals("o tempo que esta sessao viu comeca hoje, nao ontem", hoje,
                ronda.historico().observacaoDesde());
        assertEquals("e o trecho de ontem ate hoje sai inteiro no relatorio", 1,
                ronda.historico().janelasNoPeriodo(EstadoDosRadios.Radio.BLUETOOTH, false, ontem, hoje + MINUTO)
                        .size());
        assertEquals("a duracao do trecho atravessa a noite inteira", 13 * HORA + MINUTO,
                ronda.historico().janelasNoPeriodo(EstadoDosRadios.Radio.BLUETOOTH, false, ontem, hoje + MINUTO)
                        .get(0).duracaoAte(hoje + MINUTO));
    }

    /** Degrau 1 recusa: o relatorio da sessao continua e a vigia nao fica muda por causa do disco. */
    @Test
    public void arquivoQueEstouraNaoCalasementeNaCampainha() {
        Diario diario = new Diario();
        SondaFalsa sonda = new SondaFalsa(diario);
        CampainhaFalsa campainha = new CampainhaFalsa(diario);
        ArquivoFalso arquivo = new ArquivoFalso(diario);
        arquivo.estoura = true;
        RondaDosRadios ronda = new RondaDosRadios(sonda, campainha, arquivo);

        ronda.vigiar(5 * HORA);

        assertEquals("arquivo ilegivel e uma falha de registro contada", 1L, ronda.falhasDeRegistro());
        assertFalse("o arquivo nao ficou religado", ronda.arquivoReligado());
        assertTrue("e a vigia continua ouvindo", ronda.vigiando());
        assertEquals(Boolean.TRUE, ronda.historico().estadoEm(EstadoDosRadios.Radio.BLUETOOTH, 5 * HORA));
        assertEquals("a campainha foi anexada mesmo com o arquivo recusado", 1, campainha.anexacoes);
    }

    @Test
    public void arquivoSoReligaUmaVezMesmoComRondaRefeita() {
        Diario diario = new Diario();
        ArquivoFalso arquivo = new ArquivoFalso(diario);
        RondaDosRadios ronda = new RondaDosRadios(new SondaFalsa(diario), new CampainhaFalsa(diario), arquivo);

        ronda.vigiar(1 * HORA);
        ronda.vigiar(2 * HORA);
        ronda.vigiar(3 * HORA);

        assertEquals("religar duas vezes duplicaria as janelas lidas", 1, arquivo.religacoes);
        assertTrue(ronda.arquivoReligado());
        assertEquals(1,
                ronda.historico().janelasNoPeriodo(EstadoDosRadios.Radio.BLUETOOTH, true, 0L, 4 * HORA).size());
    }

    /**
     * O caso da permissao que ainda nao foi concedida: no Android 12+, ler o adaptador sem
     * BLUETOOTH_CONNECT estoura aqui. As duas perguntas viram recusa, nenhuma janela abre, e os
     * outros degraus acontecem -- e isso que faz a proxima chamada depois do "Permitir" funcionar.
     */
    @Test
    public void sondaQueEstouraContaDuasRecusasEAbreJanelaNenhuma() {
        Diario diario = new Diario();
        SondaFalsa sonda = new SondaFalsa(diario);
        sonda.estoura = true;
        RondaDosRadios ronda = new RondaDosRadios(sonda, new CampainhaFalsa(diario), new ArquivoFalso(diario));

        ronda.vigiar(9 * HORA);

        assertEquals(2L, ronda.sondasRecusadas());
        assertNull(ronda.historico().janelaEmAndamento(EstadoDosRadios.Radio.BLUETOOTH));
        assertNull(ronda.historico().janelaEmAndamento(EstadoDosRadios.Radio.WIFI));
        assertEquals("sem anotacao viva nao ha historia nenhuma", 0L,
                ronda.historico().primeiroInstanteVisto());
        assertTrue("a campainha foi registrada mesmo assim", ronda.vigiando());

        ronda.vigiar(10 * HORA);
        assertEquals("as contas somam entre passadas, nao se reiniciam", 4L, ronda.sondasRecusadas());
    }

    /** Responder "nao sei" nao e responder "desligado": o silencio nao pode virar janela. */
    @Test
    public void sondaSemRespostaAbreJanelaNenhumaEContaZero() {
        Diario diario = new Diario();
        SondaFalsa sonda = new SondaFalsa(diario);
        sonda.blue = null;
        sonda.rede = Boolean.TRUE;
        RondaDosRadios ronda = new RondaDosRadios(sonda, new CampainhaFalsa(diario), new ArquivoFalso(diario));

        ronda.vigiar(2 * HORA);

        assertEquals("pergunta respondida com silencio nao e recusa", 0L, ronda.sondasRecusadas());
        assertNull(ronda.historico().janelaEmAndamento(EstadoDosRadios.Radio.BLUETOOTH));
        assertEquals(Boolean.TRUE, ronda.historico().estadoEm(EstadoDosRadios.Radio.WIFI, 2 * HORA));
    }

    /** Estado intermediario do Android (TURNING_ON / ENABLING) passa pela mesma regra da sonda. */
    @Test
    public void avisoComEstadoIntermediarioNaoAbreJanelaNemContaRecusa() {
        Diario diario = new Diario();
        SondaFalsa sonda = new SondaFalsa(diario);
        CampainhaFalsa campainha = new CampainhaFalsa(diario);
        RondaDosRadios ronda = new RondaDosRadios(sonda, campainha, new ArquivoFalso(diario));
        sonda.blue = null;
        sonda.rede = null;
        ronda.vigiar(4 * HORA);

        campainha.recebido.radioAvisou(EstadoDosRadios.Radio.BLUETOOTH, 4 * HORA + MINUTO);

        assertEquals("silencio da sonda nunca e recusa", 0L, ronda.sondasRecusadas());
        assertNull("o pisca do radio nao e transicao",
                ronda.historico().janelaEmAndamento(EstadoDosRadios.Radio.BLUETOOTH));
        assertEquals("e o aviso mudo tambem nao abriu historia", 0L,
                ronda.historico().primeiroInstanteVisto());
        assertEquals("a semente e o aviso perguntaram cada um uma vez", 2, sonda.perguntasBlue);
    }

    @Test
    public void campainhaQueEstouraContaETentaNaProximaRonda() {
        Diario diario = new Diario();
        CampainhaFalsa campainha = new CampainhaFalsa(diario);
        campainha.estoura = true;
        RondaDosRadios ronda = new RondaDosRadios(new SondaFalsa(diario), campainha, new ArquivoFalso(diario));

        ronda.vigiar(1 * HORA);

        assertFalse("nada foi registrado, entao a vigia nao pode jurar que ouve", ronda.vigiando());
        assertEquals(1L, ronda.registrosRecusados());

        campainha.estoura = false;
        ronda.vigiar(2 * HORA);

        assertTrue(ronda.vigiando());
        assertEquals("a recusa continua registrada mesmo depois do sucesso", 1L, ronda.registrosRecusados());
        assertEquals(2, campainha.anexacoes);
        assertEquals("o arquivo religado na primeira passada nao e refeito", 1,
                vezesQueLeuOArquivo(diario));
    }

    /** Recusar sem lancar (o registro devolve falso) conta igual: o periodo mudo e exatamente o mesmo. */
    @Test
    public void campainhaQueRecusaSemEstourarContaIgualEAndaAteAceitar() {
        Diario diario = new Diario();
        CampainhaFalsa campainha = new CampainhaFalsa(diario);
        campainha.aceita = false;
        RondaDosRadios ronda = new RondaDosRadios(new SondaFalsa(diario), campainha, new ArquivoFalso(diario));

        ronda.vigiar(1 * HORA);
        assertFalse(ronda.vigiando());
        assertEquals(1L, ronda.registrosRecusados());

        campainha.aceita = true;
        ronda.vigiar(2 * HORA);
        assertTrue(ronda.vigiando());
        assertEquals(1L, ronda.registrosRecusados());
        assertEquals(2, campainha.anexacoes);
    }

    /** Aceito uma vez, o registro nao se repete a cada ronda: duas vias de aviso entregariam dois trechos. */
    @Test
    public void campainhaAceitaNaoEAnexadaDeNovo() {
        Diario diario = new Diario();
        CampainhaFalsa campainha = new CampainhaFalsa(diario);
        RondaDosRadios ronda = new RondaDosRadios(new SondaFalsa(diario), campainha, new ArquivoFalso(diario));

        ronda.vigiar(1 * HORA);
        ronda.vigiar(2 * HORA);
        ronda.vigiar(3 * HORA);

        assertEquals(1, campainha.anexacoes);
        assertEquals(0L, ronda.registrosRecusados());
    }

    /**
     * O alarme que a campainha recebeu e a porta de entrada do aviso: mexer por ele tem de aparecer no
     * historico desta ronda, que e o que a tela e o relatorio de cobertura leem. Provar por aqui, e nao
     * por identidades de objeto, e o que continua valendo quando o adapter do celular entra no caminho.
     */
    @Test
    public void alarmeRecebidoPelaCampainhaRoteiaParaOHistoricoDaRonda() {
        Diario diario = new Diario();
        SondaFalsa sonda = new SondaFalsa(diario);
        CampainhaFalsa campainha = new CampainhaFalsa(diario);
        RondaDosRadios ronda = new RondaDosRadios(sonda, campainha, new ArquivoFalso(diario));
        ronda.vigiar(1 * HORA);

        sonda.blue = Boolean.FALSE;
        campainha.recebido.radioAvisou(EstadoDosRadios.Radio.BLUETOOTH, 2 * HORA);

        assertEquals(Boolean.FALSE, ronda.historico().estadoEm(EstadoDosRadios.Radio.BLUETOOTH, 2 * HORA));
        assertEquals(2 * HORA,
                ronda.historico().janelaEmAndamento(EstadoDosRadios.Radio.BLUETOOTH).inicioMs);
    }

    /**
     * O aviso so liga o radio que se mexeu: o outro nao e perturbado, e a transicao anotada e a que a
     * sonda responde no instante do aviso -- nao a que a semente deixou.
     */
    @Test
    public void avisoReperguntaSoORadioQueMexeu() {
        Diario diario = new Diario();
        SondaFalsa sonda = new SondaFalsa(diario);
        CampainhaFalsa campainha = new CampainhaFalsa(diario);
        RondaDosRadios ronda = new RondaDosRadios(sonda, campainha, new ArquivoFalso(diario));
        ronda.vigiar(10 * HORA);
        int perguntasRedeAteAqui = sonda.perguntasRede;

        sonda.blue = Boolean.FALSE;
        campainha.recebido.radioAvisou(EstadoDosRadios.Radio.BLUETOOTH, 10 * HORA + MINUTO);

        assertEquals("a rede nao foi perturbada por um aviso do Bluetooth", perguntasRedeAteAqui,
                sonda.perguntasRede);
        assertEquals(Boolean.FALSE, ronda.historico().estadoEm(EstadoDosRadios.Radio.BLUETOOTH, 11 * HORA));
        assertEquals("a janela ligada fechou", 1,
                ronda.historico().janelasNoPeriodo(EstadoDosRadios.Radio.BLUETOOTH, true, 0L, 12 * HORA).size());
        assertEquals("e a desligada abriu no instante do aviso", 10 * HORA + MINUTO,
                ronda.historico().janelaEmAndamento(EstadoDosRadios.Radio.BLUETOOTH).inicioMs);
    }

    /** Radio que a ronda nao conhece (GPS, ou um nome novo) nao pergunta nada e nao inventa janela. */
    @Test
    public void avisoSemRadioConhecidoNaoPerguntaNada() {
        Diario diario = new Diario();
        SondaFalsa sonda = new SondaFalsa(diario);
        CampainhaFalsa campainha = new CampainhaFalsa(diario);
        RondaDosRadios ronda = new RondaDosRadios(sonda, campainha, new ArquivoFalso(diario));
        ronda.vigiar(6 * HORA);
        int perguntasAteAqui = sonda.perguntasBlue + sonda.perguntasRede;

        campainha.recebido.radioAvisou(null, 7 * HORA);

        assertEquals("a ronda nao foi ao aparelho por aviso nenhum", perguntasAteAqui,
                sonda.perguntasBlue + sonda.perguntasRede);
        assertEquals(0L, ronda.sondasRecusadas());
        assertEquals(0L, ronda.falhasDeRegistro());
        assertEquals(Boolean.TRUE, ronda.historico().estadoEm(EstadoDosRadios.Radio.BLUETOOTH, 7 * HORA));
    }

    /** Relogio ajustado para tras perde a transicao em silencio -- e isso nao e falha de registro. */
    @Test
    public void relogioParaTrasPerdeATransicaoSemContarComoFalha() {
        Diario diario = new Diario();
        SondaFalsa sonda = new SondaFalsa(diario);
        CampainhaFalsa campainha = new CampainhaFalsa(diario);
        RondaDosRadios ronda = new RondaDosRadios(sonda, campainha, new ArquivoFalso(diario));
        ronda.vigiar(10 * HORA);

        sonda.blue = Boolean.FALSE;
        campainha.recebido.radioAvisou(EstadoDosRadios.Radio.BLUETOOTH, 10 * HORA - MINUTO);

        EstadoDosRadios.Janela aberta = ronda.historico().janelaEmAndamento(EstadoDosRadios.Radio.BLUETOOTH);
        assertTrue("a janela continua ligada: o relogio atras nao a fechou", aberta.ligado);
        assertEquals(10 * HORA, aberta.inicioMs);
        assertEquals("a pergunta aconteceu e a escrita foi recusada pelo dominio", 2, sonda.perguntasBlue);
        assertEquals("recusa do relogio nao vira falha de registro", 0L, ronda.falhasDeRegistro());
        assertEquals("nem vira sonda recusada", 0L, ronda.sondasRecusadas());
    }

    /** Ronda refeita com as mesmas respostas nao reabre janela: o pisca nao contaminaria a soma do dia. */
    @Test
    public void rondaRefeitaComMesmoEstadoNaoAbreJanelaNova() {
        Diario diario = new Diario();
        RondaDosRadios ronda = new RondaDosRadios(new SondaFalsa(diario), new CampainhaFalsa(diario),
                new ArquivoFalso(diario));

        ronda.vigiar(1 * HORA);
        ronda.vigiar(2 * HORA);
        ronda.vigiar(3 * HORA);

        List<EstadoDosRadios.Janela> ligadas =
                ronda.historico().janelasNoPeriodo(EstadoDosRadios.Radio.WIFI, true, 0L, 4 * HORA);
        assertEquals(1, ligadas.size());
        assertEquals("a janela unica comeca na primeira ronda", 1 * HORA, ligadas.get(0).inicioMs);
        assertEquals("e dura ate o limite pedido, sem buraco", 3 * HORA, ligadas.get(0).duracaoAte(4 * HORA));
    }

    /**
     * O try que protege quem chama: instante impossivel vira conta, nao lanca-fogo no toque do
     * lojista em ligar o radio. O gravador mora la dentro e pode estourar por disco cheio.
     */
    @Test
    public void instanteInvalidoNaoDerrubaARondaEContaFalhaDeRegistro() {
        Diario diario = new Diario();
        SondaFalsa sonda = new SondaFalsa(diario);
        RondaDosRadios ronda = new RondaDosRadios(sonda, new CampainhaFalsa(diario), new ArquivoFalso(diario));

        ronda.vigiar(-1L);

        assertEquals("as duas anotacoes recusadas pelo dominio ficaram contabilizadas", 2L,
                ronda.falhasDeRegistro());
        assertNull(ronda.historico().janelaEmAndamento(EstadoDosRadios.Radio.BLUETOOTH));
        assertTrue("e a vigia segue ouvindo para a proxima ronda", ronda.vigiando());
        assertEquals(2, sonda.perguntasBlue + sonda.perguntasRede);
    }

    @Test
    public void rondaSemPortasMontadasRecusaNascer() {
        Diario diario = new Diario();
        SondaFalsa sonda = new SondaFalsa(diario);
        CampainhaFalsa campainha = new CampainhaFalsa(diario);
        ArquivoFalso arquivo = new ArquivoFalso(diario);
        try {
            new RondaDosRadios(null, campainha, arquivo);
            fail("sonda ausente nao pode virar vigia muda");
        } catch (IllegalArgumentException obrigatorio) {
            assertTrue(obrigatorio.getMessage().contains("sonda"));
        }
        try {
            new RondaDosRadios(sonda, null, arquivo);
            fail("campainha ausente nao pode virar vigia que jura que ouve");
        } catch (IllegalArgumentException obrigatorio) {
            assertTrue(obrigatorio.getMessage().contains("campainha"));
        }
        try {
            new RondaDosRadios(sonda, campainha, null);
            fail("arquivo ausente nao pode virar arquivo inventado");
        } catch (IllegalArgumentException obrigatorio) {
            assertTrue(obrigatorio.getMessage().contains("arquivo"));
        }
    }

    /** O aparelho sem banco aberto: a vigia existe em memoria e nao conta falha de quem nunca teve arquivo. */
    @Test
    public void rondaSemArquivoContinuaSemeandoEContaZero() {
        Diario diario = new Diario();
        CampainhaFalsa campainha = new CampainhaFalsa(diario);
        RondaDosRadios ronda = new RondaDosRadios(new SondaFalsa(diario), campainha, RondaDosRadios.SEM_ARQUIVO);

        ronda.vigiar(8 * HORA);

        assertEquals(0L, ronda.falhasDeRegistro());
        assertTrue("sem banco, o degrau 1 esta resolvido por nao haver o que religar",
                ronda.arquivoReligado());
        assertTrue(ronda.vigiando());
        assertEquals(1, campainha.anexacoes);
        assertEquals(Boolean.TRUE, ronda.historico().estadoEm(EstadoDosRadios.Radio.BLUETOOTH, 8 * HORA));
    }

    /** O historico e sempre o mesmo objeto: a tela e o relatorio de cobertura leem por ele. */
    @Test
    public void historicoDaRondaEUmObjetoSo() {
        Diario diario = new Diario();
        RondaDosRadios ronda = new RondaDosRadios(new SondaFalsa(diario), new CampainhaFalsa(diario),
                new ArquivoFalso(diario));

        assertNotNull(ronda.historico());
        assertSame("a ronda nao troca de historico entre chamadas", ronda.historico(), ronda.historico());
    }

    /** Quantas vezes o trilho mostra leitura de arquivo: o degrau 1 nao pode se repetir a toa. */
    private static int vezesQueLeuOArquivo(Diario diario) {
        int vezes = 0;
        for (String passo : diario.trilho()) {
            if ("arquivo".equals(passo)) {
                vezes++;
            }
        }
        return vezes;
    }
}
