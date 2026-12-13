// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dados;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import br.com.caracore.eco.dominio.FonteDeCalibragem;
import br.com.caracore.eco.dominio.PerfilDeCalibragem;
import br.com.caracore.eco.dominio.PerfilDeCalibragem.Chave;
import br.com.caracore.eco.dominio.SugestaoDePerfil;

import org.junit.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * O arquivo por tras da secao de calibragem: os perfis por fonte e a foto da ultima sondagem.
 *
 * O que esta cartilha segura, em linguagem de bancada: a loja mexe em tres numero e um sai torto -- ou entra
 * tudo, ou nao entra nada, porque um perfil com a saida ja baixada e a entrada de antes e um detector que
 * oscila. O segundo ponto que importa e o apagamento: "restaurar o padrao" tem de sumir com a linha, e nao
 * escrever o numero da casa, senao a tela passa a dizer "ajuste da loja" para um numero que a loja acabou de
 * mandar embora. O terceiro e a foto da sondagem: ela sobrevive ao fechamento da tela e continua sendo so uma
 * sugestao enquanto alguem nao apertar usar.
 *
 * O executor falso guarda `config` de verdade, inclusive o DELETE: so assim o ida e volta e o recorte por
 * fonte acontecem na cartilha de mesa, sem SQLite e sem emulador.
 */
public class ProjetorBancoPerfisTest {

    private static final long AGORA = 1_700_000_000_000L;
    private static final FonteDeCalibragem BLE = FonteDeCalibragem.BLUETOOTH_BAIXA_ENERGIA;
    private static final FonteDeCalibragem USB = FonteDeCalibragem.USB_SERIAL;

    @Test
    public void osNumerosDoPerfilVoltamPeloLeitorComoAjusteDaLoja() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();

        List<String> recusas = new ProjetorBanco(banco).gravarPerfis(null, pedidos(
                "perfil_ble_rssi_entrada", "-60", "perfil_ble_rssi_saida", "-80", "perfil_ble_votos_entrada", "4"),
                AGORA);

        assertEquals(String.valueOf(recusas), 0, recusas.size());
        assertEquals("o perfil abriu transacao por linha", 1, banco.transacoes);
        assertEquals(3, banco.comandos.size());
        for (int i = 0; i < banco.comandos.size(); i++) {
            assertTrue("fora da tabela de ajustes: " + banco.comandos.get(i), banco.comandos.get(i)
                    .startsWith("INSERT OR REPLACE INTO config (chave, valor, atualizado_em) VALUES (")
                    && banco.comandos.get(i).endsWith(AGORA + ")"));
        }

        Map<String, String> disco = new RecomposerBanco(banco).carregarConfig();
        PerfilDeCalibragem perfil = PerfilDeCalibragem.deChaves(BLE, disco);
        assertEquals(-60, perfil.rssiEntrada());
        assertEquals(-80, perfil.rssiSaida());
        assertEquals(4, perfil.votosDeEntrada());
        assertTrue("o numero gravado voltou como padrao da casa: " + perfil.motivoDe(Chave.RSSI_ENTRADA),
                perfil.motivoDe(Chave.RSSI_ENTRADA).contains("ajuste da loja em Bluetooth de baixa energia")
                        && perfil.motivoDe(Chave.RSSI_ENTRADA).contains("-60 dBm"));
        assertEquals("o numero que a tela nao tocou virou ajuste", -95, perfil.rssiPiso());
        assertFalse(perfil.ajustada(Chave.RSSI_PISO));
        assertTrue("a origem do padrao se perdeu: " + perfil.motivoDe(Chave.RSSI_PISO),
                perfil.motivoDe(Chave.RSSI_PISO).contains("o disco nao tem esta chave"));
        assertFalse("o perfil do USB-C mudou de carona", perfil.ponteLigada());
    }

    @Test
    public void numeroForaDaFaixaSeguraOTodoEForaDoDisco() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();
        banco.config.put("perfil_ble_votos_entrada", "4");

        List<String> recusas = new ProjetorBanco(banco).gravarPerfis(banco.config, pedidos(
                "perfil_ble_rssi_saida", "-140", "perfil_ble_perda_ms", "900000"), AGORA);

        String lote = String.join(" | ", recusas);
        assertEquals("as duas chaves estao fora: " + lote, 2, recusas.size());
        assertTrue("a recusa nao cita o teto do dBm: " + lote,
                lote.contains("[-140] fora da faixa") && lote.contains("entre -110 e -50 dBm"));
        assertTrue("a recusa nao cita o teto da janela: " + lote,
                lote.contains("[900000] fora da faixa") && lote.contains("entre 5000 e 600000 ms"));
        assertEquals("meio perfil entrou no disco", 0, banco.comandos.size());
        assertEquals("a transacao abriu para nao gravar nada", 0, banco.transacoes);
        assertEquals("4", banco.config.get("perfil_ble_votos_entrada"));
        assertFalse(banco.config.containsKey("perfil_ble_rssi_saida"));
        assertFalse(banco.config.containsKey("perfil_ble_perda_ms"));
    }

    @Test
    public void vizinhosQueMudamJuntosPassamONumeroSozinhoNao() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();
        banco.config.put("perfil_ble_rssi_saida", "-84");
        banco.config.put("perfil_ble_rssi_piso", "-95");
        ProjetorBanco projetor = new ProjetorBanco(banco);

        List<String> sozinho = projetor.gravarPerfis(banco.config, pedidos("perfil_ble_rssi_saida", "-100"), AGORA);

        assertEquals(1, sozinho.size());
        assertTrue("a cerca nao olhou o piso que ficou no disco: " + sozinho,
                sozinho.get(0).contains("o piso de ruido (-95 dBm) nao pode ficar acima do limiar de saida "
                        + "(-100 dBm)") && sozinho.get(0).contains("nada foi gravado"));
        assertEquals(0, banco.comandos.size());

        List<String> juntos = projetor.gravarPerfis(banco.config, pedidos(
                "perfil_ble_rssi_saida", "-100", "perfil_ble_rssi_piso", "-110"), AGORA);

        assertEquals("a troca em par foi recusada: " + juntos, 0, juntos.size());
        assertEquals("o lote inteiro coube numa transacao so", 1, banco.transacoes);
        assertEquals(2, banco.comandos.size());
        PerfilDeCalibragem reaberto = PerfilDeCalibragem.deChaves(BLE, new RecomposerBanco(banco).carregarConfig());
        assertEquals(-100, reaberto.rssiSaida());
        assertEquals(-110, reaberto.rssiPiso());
        assertEquals("o par gravado ainda assim briga entre si: " + reaberto.avisos(), 0, reaberto.avisos().size());
    }

    @Test
    public void chaveDeForaDoPerfilNAoEntraPorEstaPorta() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();
        banco.config.put("varredura_wifi_ms", "9000");
        ProjetorBanco projetor = new ProjetorBanco(banco);

        List<String> alheia = projetor.gravarPerfis(banco.config, pedidos(
                "varredura_wifi_ms", "1200", "perfil_ble_votos_entrada", "6"), AGORA);

        assertEquals(1, alheia.size());
        assertTrue("a recusa nao nomeia a chave: " + alheia,
                alheia.get(0).contains("[varredura_wifi_ms] nao e chave de perfil, nada foi gravado"));
        assertEquals("a alavanca do radio saiu da tela de perfil", 0, banco.comandos.size());
        assertEquals("9000", banco.config.get("varredura_wifi_ms"));
        assertFalse("o numero valido do mesmo lote vazou", banco.config.containsKey("perfil_ble_votos_entrada"));

        List<String> deOutraFonte = projetor.gravarPerfis(banco.config,
                pedidos("perfil_usb_rssi_entrada", "-70", "perfil_classico_tentativas", "1"), AGORA);
        assertEquals("chave de outra fonte passou: " + deOutraFonte, 2, deOutraFonte.size());
        assertTrue("a recusa nao diz que a chave nao e de perfil: " + deOutraFonte,
                deOutraFonte.get(0).contains("nao e chave de perfil"));
        assertEquals(0, banco.comandos.size());

        assertEquals("o numero certo escrito como palavra tambem recusa", 1,
                projetor.gravarPerfis(banco.config, pedidos("perfil_ble_votos_entrada", "dois"), AGORA).size());
        assertEquals(0, banco.comandos.size());
    }

    @Test
    public void loteVazioOuNuloNAoEscreveNemAbreTransacao() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();
        ProjetorBanco projetor = new ProjetorBanco(banco);

        assertEquals(0, projetor.gravarPerfis(null, new TreeMap<String, String>(), AGORA).size());
        assertEquals(0, projetor.gravarPerfis(null, null, AGORA).size());
        assertEquals(0, projetor.gravarSondagem(new TreeMap<String, String>(), AGORA).size());
        assertEquals(0, projetor.gravarSondagem(null, AGORA).size());
        assertEquals("pedir para gravar nada gravou alguma coisa", 0, banco.comandos.size());
        assertEquals(0, banco.transacoes);
    }

    @Test
    public void aEsperaTotalDaPonteValeNoLoteInteiro() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();
        ProjetorBanco projetor = new ProjetorBanco(banco);

        List<String> justo = projetor.gravarPerfis(banco.config, pedidos(
                "perfil_usb_ponte_ligada", "1", "perfil_usb_prazo_serial_ms", "3000", "perfil_usb_tentativas", "4"),
                AGORA);

        assertEquals("o teto de 15 s e inclusivo: " + justo, 0, justo.size());
        assertEquals(3, banco.comandos.size());
        PerfilDeCalibragem usb = PerfilDeCalibragem.deChaves(USB, banco.config);
        assertTrue(usb.ponteLigada());
        assertEquals(3_000L, usb.prazoSerialMs());
        assertEquals(4, usb.tentativasSerial());
        assertEquals("prazo vezes tentativas e o que a casa limita", 15_000L,
                usb.prazoSerialMs() * (usb.tentativasSerial() + 1L));

        List<String> passou = projetor.gravarPerfis(banco.config, pedidos("perfil_usb_tentativas", "5"), AGORA);
        assertEquals(1, passou.size());
        assertTrue("a recusa nao conta a espera resultante: " + passou,
                passou.get(0).contains("a espera total chegaria a 18000 ms (3000 ms x 6 tentativas)")
                        && passou.get(0).contains("limita a 15000"));
        assertEquals("o lote recusado reescreveu a ponte", "4", banco.config.get("perfil_usb_tentativas"));
        assertEquals(3, banco.comandos.size());

        assertEquals("ligado escrito por extenso nao e liga/desligado", 1,
                projetor.gravarPerfis(banco.config, pedidos("perfil_usb_ponte_ligada", "ligado"), AGORA).size());
        assertEquals(3, banco.comandos.size());
        assertTrue("a recusa desarmando a ponte", PerfilDeCalibragem.deChaves(USB, banco.config).ponteLigada());
    }

    @Test
    public void aFotoDaSondagemSobreviveAoDiaSeguinteSemMudarAContagem() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();
        ProjetorBanco projetor = new ProjetorBanco(banco);

        List<String> recusas = projetor.gravarSondagem(sugestao().paraChavesDeSondagem(AGORA), AGORA);

        assertEquals(String.valueOf(recusas), 0, recusas.size());
        assertEquals(1, banco.transacoes);
        assertEquals("a foto sao cinco numero, o instante e a confianca", 7, banco.comandos.size());
        for (int i = 0; i < banco.comandos.size(); i++) {
            assertTrue("a foto vazou para o numero vigente: " + banco.comandos.get(i),
                    banco.comandos.get(i).contains("'sondagem_ble_"));
        }
        assertEquals("1700000000000", banco.config.get("sondagem_ble_instante_ms"));
        assertEquals("ALTA", banco.config.get("sondagem_ble_confiabilidade"));
        assertFalse("a sugestao gravada mudou a contagem da loja sozinha",
                banco.config.containsKey("perfil_ble_rssi_entrada"));

        Map<String, String> disco = new RecomposerBanco(banco).carregarConfig();
        Map<String, String> pedidos = PerfilDeCalibragem.pedidosDaSondagem(disco, BLE);
        assertEquals("a foto nao se traduziu inteira: " + pedidos, 5, pedidos.size());
        assertTrue(pedidos.containsKey("perfil_ble_rssi_entrada"));
        assertFalse("o instante da foto virou limiar", pedidos.containsKey("perfil_ble_instante_ms"));

        List<String> aplicar = projetor.gravarPerfis(disco, pedidos, AGORA + 86_400_000L);
        assertEquals("a sugestao de ontem nao passou na cerca: " + aplicar, 0, aplicar.size());
        PerfilDeCalibragem hoje = PerfilDeCalibragem.deChaves(BLE, new RecomposerBanco(banco).carregarConfig());
        assertEquals(-62, hoje.rssiEntrada());
        assertEquals(-104, hoje.rssiPiso());
        assertEquals(24_000L, hoje.silencioMs());
        assertTrue("o numero aceito nao ficou marcado como ajuste da loja: " + hoje.avisos(),
                hoje.ajustada(Chave.RSSI_ENTRADA) && hoje.ajustada(Chave.RSSI_PISO));
        assertFalse("o que a sonda nao props apareceu como ajuste", hoje.ajustada(Chave.PERDA_MS));
        assertEquals(45_000L, hoje.perdaMs());
        assertEquals(12, banco.comandos.size());
    }

    @Test
    public void chaveQueNaoEFotoNAoEntraPeloPortoDaSondagem() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();
        banco.config.put("perfil_ble_rssi_entrada", "-70");
        ProjetorBanco projetor = new ProjetorBanco(banco);

        List<String> vigente = projetor.gravarSondagem(pedidos("perfil_ble_rssi_entrada", "-60"), AGORA);
        assertEquals(1, vigente.size());
        assertTrue("a recusa nao nomeia a chave: " + vigente,
                vigente.get(0).contains("[perfil_ble_rssi_entrada] nao e foto de sondagem, nada foi gravado"));
        assertEquals("-70", banco.config.get("perfil_ble_rssi_entrada"));

        List<String> lote = projetor.gravarSondagem(
                pedidos("sondagem_ble_rssi_saida", "-88", "varredura_wifi_ms", "1"), AGORA);
        assertEquals(1, lote.size());
        assertTrue(lote.get(0).contains("[varredura_wifi_ms] nao e foto de sondagem"));
        assertEquals("a chave boa do lote recusado entrou", 0, banco.comandos.size());
        assertFalse(banco.config.containsKey("sondagem_ble_rssi_saida"));
        assertEquals("-70", banco.config.get("perfil_ble_rssi_entrada"));
    }

    @Test
    public void descartarAFotoNaoTocaNoNumeroVigente() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();
        ProjetorBanco projetor = new ProjetorBanco(banco);
        projetor.gravarSondagem(sugestao().paraChavesDeSondagem(AGORA), AGORA);
        projetor.gravarSondagem(pedidos("sondagem_usb_instante_ms", String.valueOf(AGORA)), AGORA);
        projetor.gravarPerfis(banco.config, pedidos("perfil_ble_rssi_saida", "-84"), AGORA);
        int transacoesAntes = banco.transacoes;
        int antes = banco.config.size();

        int limpas = projetor.descartarSondagem(BLE);

        assertEquals("a foto do BLE sao nove numero mais instante e confianca", 11, limpas);
        assertEquals("descartar abriu transacao por lote", transacoesAntes + 1, banco.transacoes);
        assertEquals("saiu do disco mais do que a foto tinha", antes - 7, banco.config.size());
        assertTrue("descartar a foto levou o numero vigente", banco.config.containsKey("perfil_ble_rssi_saida"));
        assertTrue("a foto de outra fonte saiu junto", banco.config.containsKey("sondagem_usb_instante_ms"));
        assertFalse(banco.config.containsKey("sondagem_ble_rssi_saida"));
        assertFalse(banco.config.containsKey("sondagem_ble_instante_ms"));
        for (int i = banco.comandos.size() - limpas; i < banco.comandos.size(); i++) {
            assertTrue("descartar escreveu em vez de apagar: " + banco.comandos.get(i),
                    banco.comandos.get(i).startsWith("DELETE FROM config WHERE chave = '"));
        }

        assertEquals("sem fonte nao ha o que descartar", 0, projetor.descartarSondagem(null));
        assertEquals("descartar o que nao existe abriu transacao", transacoesAntes + 1, banco.transacoes);
        assertEquals("a rede local tem seis numero mais instante e confianca", 8,
                projetor.descartarSondagem(FonteDeCalibragem.REDE_LOCAL));
        assertTrue(banco.comandos.get(banco.comandos.size() - 1)
                .startsWith("DELETE FROM config WHERE chave = 'sondagem_wifi_"));
    }

    @Test
    public void restaurarAPadraoApagaSoAquelaFonteEContinuaRecemInstalado() {
        ExecutorGravandoConfig banco = new ExecutorGravandoConfig();
        banco.config.put("varredura_wifi_ms", "9000");
        banco.config.put("sondagem_usb_instante_ms", String.valueOf(AGORA));
        banco.config.put("perfil_usb_ponte_ligada", "1");
        banco.config.put("perfil_ble_rssi_saida", "-84");
        banco.config.put("perfil_classico_votos_entrada", "5");
        ProjetorBanco projetor = new ProjetorBanco(banco);
        assertEquals(0, projetor.gravarPerfis(banco.config,
                pedidos("perfil_ble_rssi_entrada", "-66", "perfil_ble_perda_ms", "90000"), AGORA).size());
        assertEquals(0, projetor.gravarSondagem(sugestao().paraChavesDeSondagem(AGORA), AGORA).size());

        int limpas = projetor.restaurarPadraoDaFonte(BLE);

        assertEquals("nove numero do perfil mais onze da foto", 20, limpas);
        Map<String, String> depois = new RecomposerBanco(banco).carregarConfig();
        assertEquals("sobrou linha do BLE", 4, depois.size());
        assertTrue(depois.containsKey("varredura_wifi_ms"));
        assertTrue("restaurar um perfil limpou outro canal", depois.containsKey("perfil_classico_votos_entrada"));
        assertTrue("restaurar um perfil limpou a ponte do USB-C", depois.containsKey("perfil_usb_ponte_ligada"));
        assertTrue(depois.containsKey("sondagem_usb_instante_ms"));
        for (int i = banco.comandos.size() - limpas; i < banco.comandos.size(); i++) {
            String sql = banco.comandos.get(i);
            assertTrue("restaurar escreveu numero em vez de apagar: " + sql,
                    sql.startsWith("DELETE FROM config WHERE chave = '"));
            assertTrue("a limpeza passou para outra fonte: " + sql,
                    sql.contains("'perfil_ble_") || sql.contains("'sondagem_ble_"));
        }

        PerfilDeCalibragem reaberto = PerfilDeCalibragem.deChaves(BLE, depois);
        assertEquals(-68, reaberto.rssiEntrada());
        assertEquals(45_000L, reaberto.perdaMs());
        assertFalse("de volta ao padrao virou ajuste da loja", reaberto.ajustada(Chave.RSSI_ENTRADA));
        assertTrue("a tela nao pode dizer de onde veio o numero: " + reaberto.motivoDe(Chave.RSSI_ENTRADA),
                reaberto.motivoDe(Chave.RSSI_ENTRADA).contains("padrao da casa"));
        assertEquals("o disco limpo nao pode anunciar furo: " + reaberto.avisos(), 0, reaberto.avisos().size());

        int transacoesDepoisDaLimpeza = banco.transacoes;
        assertEquals("sem fonte nao ha o que restaurar", 0, projetor.restaurarPadraoDaFonte(null));
        assertEquals("restaurar o nada abriu transacao", transacoesDepoisDaLimpeza, banco.transacoes);
        assertEquals("restaurar o nada escreveu no disco", 29, banco.comandos.size());
    }

    @Test
    public void asChavesNovasNAoAparecemNoPovoamentoDoPrimeiroDia() {
        String semear = String.join(" ", EsquemaBanco.popularPadroes(AGORA));

        assertFalse("o primeiro dia ja escrevia perfil", semear.contains("'perfil_"));
        assertFalse("o primeiro dia ja escrevia sondagem", semear.contains("'sondagem_"));
        assertTrue("o povoamento parou de escrever a calibragem que ja era da casa",
                semear.contains("'" + EsquemaBanco.CHAVE_SOM_ALERTAS_LIGADO + "'"));
        assertEquals("as tres zonas que o perfil copia sumiram do povoamento", 3,
                count(semear, "INSERT INTO zona"));
    }

    // ------------------------------------------------------------------ os auxiliares

    /** Uma sugestao de sala vazia: entrada -62, saida -84, piso -104, silencio 24 s, permanencia 6 s. */
    private static SugestaoDePerfil sugestao() {
        Map<Chave, Long> proposta = new EnumMap<Chave, Long>(Chave.class);
        proposta.put(Chave.RSSI_ENTRADA, Long.valueOf(-62L));
        proposta.put(Chave.RSSI_SAIDA, Long.valueOf(-84L));
        proposta.put(Chave.RSSI_PISO, Long.valueOf(-104L));
        proposta.put(Chave.SILENCIO_MS, Long.valueOf(24_000L));
        proposta.put(Chave.PERMANENCIA_MS, Long.valueOf(6_000L));
        return SugestaoDePerfil.de(BLE, SugestaoDePerfil.Confiabilidade.ALTA, proposta,
                SugestaoDePerfil.medir(12, 10, 30_000L, 1_200L, 4_000L, 22),
                "a casa ficou vazia por dez amostras seguidas");
    }

    private static Map<String, String> pedidos(String... pares) {
        Map<String, String> mapa = new TreeMap<String, String>();
        for (int i = 0; i < pares.length; i += 2) {
            mapa.put(pares[i], pares[i + 1]);
        }
        return mapa;
    }

    private static int count(String texto, String pedaco) {
        int vezes = 0;
        for (int i = texto.indexOf(pedaco); i >= 0; i = texto.indexOf(pedaco, i + pedaco.length())) {
            vezes++;
        }
        return vezes;
    }

    /**
     * Um `config` que existe de verdade: aplica o INSERT OR REPLACE e o DELETE que o projector emite e devolve
     * no SELECT, para o ida e volta e o recorte por fonte acontecerem na cartilha de mesa.
     */
    private static final class ExecutorGravandoConfig implements Executor {
        final Map<String, String> config = new TreeMap<String, String>();
        final List<String> comandos = new ArrayList<String>();
        int transacoes;

        @Override
        public void executar(String sql) {
            comandos.add(sql);
            if (sql.startsWith("INSERT OR REPLACE INTO config")) {
                String[] pares = textoEntreAspas(sql, 2);
                config.put(pares[0], pares[1]);
            } else if (sql.startsWith("DELETE FROM config")) {
                config.remove(textoEntreAspas(sql, 1)[0]);
            }
        }

        @Override
        public long inserir(String sql) {
            throw new UnsupportedOperationException(sql);
        }

        @Override
        public List<Fila> consultar(String sql) {
            if (sql.equals("SELECT chave, valor FROM config ORDER BY chave")) {
                List<Fila> linhas = new ArrayList<Fila>();
                for (Map.Entry<String, String> entrada : config.entrySet()) {
                    linhas.add(new Fila(new String[] { entrada.getKey(), entrada.getValue() }));
                }
                return linhas;
            }
            throw new UnsupportedOperationException(sql);
        }

        @Override
        public void emTransacao(Runnable trabalho) {
            transacoes++;
            trabalho.run();
        }

        /** Os primeiros {@code quantas} textos entre aspas simples da ordem. */
        private static String[] textoEntreAspas(String sql, int quantas) {
            String[] saida = new String[quantas];
            int desde = 0;
            for (int i = 0; i < quantas; i++) {
                int a = sql.indexOf('\'', desde);
                int b = sql.indexOf('\'', a + 1);
                assertTrue("ordem de config sem texto entre aspas: " + sql, a >= 0 && b > a);
                saida[i] = sql.substring(a + 1, b);
                desde = b + 1;
            }
            return saida;
        }
    }
}
