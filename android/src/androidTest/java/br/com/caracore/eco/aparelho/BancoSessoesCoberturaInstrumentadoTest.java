// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.eco.aparelho;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import br.com.caracore.eco.dominio.SessaoCobertura;
import br.com.caracore.eco.dominio.ChaveDeSessao;
import br.com.caracore.eco.dominio.ObservadorBluetooth;

/** Contexto alvo: o teste escreve no mesmo diretorio de banco que a producao usa. */
public class BancoSessoesCoberturaInstrumentadoTest {
    @Test
    public void zerarERestaurarPreservaHistoricoEAmostrasPosterioresAoReabrir() {
        Context contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String nome = "eco-teste-" + UUID.randomUUID().toString() + ".db";
        BancoSessoesCobertura banco = new BancoSessoesCobertura(contexto, nome);
        try {
            banco.registrar("BLUETOOTH", Arrays.asList(
                    new SessaoCobertura(1L, 19L, true)));
            banco.zerar("BLUETOOTH", 20L);
            banco.registrar("BLUETOOTH", Arrays.asList(new SessaoCobertura(21L, 30L, true)));
            banco.zerar("BLUETOOTH", 40L);
            banco.close();
            banco = new BancoSessoesCobertura(contexto, nome);
            assertEquals(40L, banco.inicioContagem("BLUETOOTH"));
            assertEquals(true, banco.restaurar("BLUETOOTH"));
            assertEquals(20L, banco.inicioContagem("BLUETOOTH"));
            assertEquals(1, banco.consultar("BLUETOOTH", banco.inicioContagem("BLUETOOTH"), 50L).size());
            assertEquals(true, banco.restaurar("BLUETOOTH"));
            assertEquals(0L, banco.inicioContagem("BLUETOOTH"));
            assertEquals(2, banco.consultar("BLUETOOTH", 0L, 50L).size());
            assertEquals(false, banco.restaurar("BLUETOOTH"));
        } finally {
            banco.close();
            contexto.deleteDatabase(nome);
        }
    }

    /**
     * Cada fonte tem o seu proprio marco de zeramento. O pedido da rede nao pode mover o
     * corte do Bluetooth, e devolver a rede ao marco anterior nao toca no do Bluetooth.
     */
    @Test
    public void zerarUmaFonteNaoMoveOMarcoDaOutra() {
        Context contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String nome = "eco-teste-" + UUID.randomUUID().toString() + ".db";
        BancoSessoesCobertura banco = new BancoSessoesCobertura(contexto, nome);
        try {
            banco.zerar("BLUETOOTH", 20L);
            banco.zerar("WIFI", 40L);
            banco.close();

            banco = new BancoSessoesCobertura(contexto, nome);
            assertEquals(20L, banco.inicioContagem("BLUETOOTH"));
            assertEquals(40L, banco.inicioContagem("WIFI"));

            assertEquals(true, banco.restaurar("WIFI"));
            assertEquals("a rede volta ao marco anterior sem ter o seu",
                    0L, banco.inicioContagem("WIFI"));
            assertEquals("restaurar a rede nao pode tocar no corte do bluetooth",
                    20L, banco.inicioContagem("BLUETOOTH"));
            assertEquals(false, banco.restaurar("WIFI"));
            assertEquals(20L, banco.inicioContagem("BLUETOOTH"));
        } finally {
            banco.close();
            contexto.deleteDatabase(nome);
        }
    }

    @Test
    public void migracaoDoBancoAnteriorPreservaSessoes() {
        Context contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String nome = "eco-teste-" + UUID.randomUUID().toString() + ".db";
        SQLiteDatabase antigo = contexto.openOrCreateDatabase(nome, Context.MODE_PRIVATE, null);
        BancoSessoesCobertura banco = null;
        try {
            antigo.execSQL("CREATE TABLE sessao_cobertura (id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + " fonte TEXT NOT NULL, entrada INTEGER NOT NULL, saida INTEGER NOT NULL,"
                    + " valida INTEGER NOT NULL)");
            antigo.execSQL("INSERT INTO sessao_cobertura (fonte, entrada, saida, valida)"
                    + " VALUES ('BLUETOOTH', 1, 20, 1)");
            antigo.setVersion(1);
            antigo.close();
            banco = new BancoSessoesCobertura(contexto, nome);
            assertEquals(1, banco.consultar("BLUETOOTH", 0L, 30L).size());
            assertEquals(0L, banco.inicioContagem("BLUETOOTH"));
            banco.zerar("BLUETOOTH", 10L);
            assertEquals(true, banco.restaurar("BLUETOOTH"));
            assertEquals(1, banco.consultar("BLUETOOTH", 0L, 30L).size());
        } finally {
            if (antigo.isOpen()) {
                antigo.close();
            }
            if (banco != null) {
                banco.close();
            }
            contexto.deleteDatabase(nome);
        }
    }

    @Test
    public void migracaoDaVersaoDoisPreservaMarcosEAdicionaCheckpointDePresenca() {
        Context contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String nome = "eco-teste-" + UUID.randomUUID().toString() + ".db";
        SQLiteDatabase antigo = contexto.openOrCreateDatabase(nome, Context.MODE_PRIVATE, null);
        BancoSessoesCobertura banco = null;
        try {
            antigo.execSQL("CREATE TABLE sessao_cobertura (id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + " fonte TEXT NOT NULL, entrada INTEGER NOT NULL, saida INTEGER NOT NULL,"
                    + " valida INTEGER NOT NULL CHECK (valida IN (0,1)), CHECK (saida >= entrada))");
            antigo.execSQL("CREATE INDEX idx_cobertura_fonte_saida"
                    + " ON sessao_cobertura(fonte, saida)");
            antigo.execSQL("CREATE TABLE marco_contagem (id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + " inicio INTEGER NOT NULL CHECK (inicio >= 0))");
            antigo.execSQL("INSERT INTO sessao_cobertura (fonte, entrada, saida, valida)"
                    + " VALUES ('BLUETOOTH', 1, 20, 1)");
            antigo.execSQL("INSERT INTO marco_contagem (inicio) VALUES (10)");
            antigo.setVersion(2);
            antigo.close();

            banco = new BancoSessoesCobertura(contexto, nome);
            assertEquals("o marco global gravado antes da versao 5 vira o marco do bluetooth",
                    10L, banco.inicioContagem("BLUETOOTH"));
            assertEquals("a rede comeca sem marco em vez de herdar o corte alheio",
                    0L, banco.inicioContagem("WIFI"));
            assertEquals(1, banco.consultar("BLUETOOTH", 0L, 30L).size());
            try (Cursor cursor = banco.getReadableDatabase().rawQuery(
                    "SELECT * FROM presenca_aberta LIMIT 0", null)) {
                assertEquals(4, cursor.getColumnCount());
            }
        } finally {
            if (antigo.isOpen()) {
                antigo.close();
            }
            if (banco != null) {
                banco.close();
            }
            contexto.deleteDatabase(nome);
        }
    }

    @Test
    public void processoNovoRestauraPresencaEAoFecharMoveUmaVezParaHistorico() {
        Context contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String nome = "eco-teste-" + UUID.randomUUID().toString() + ".db";
        BancoSessoesCobertura banco = new BancoSessoesCobertura(contexto, nome);
        try {
            ObservadorBluetooth primeiro = new ObservadorBluetooth();
            primeiro.observar("AA:BB:CC:DD:EE:FF", 1_000L);
            primeiro.observar("AA:BB:CC:DD:EE:FF", 31_000L);
            banco.sincronizarBluetooth(java.util.Collections.<SessaoCobertura>emptyList(),
                    primeiro.exportarPresencas());
            String idSessao = primeiro.exportarPresencas().get(0).idSessao;
            String chaveHash = primeiro.exportarPresencas().get(0).chave;
            assertTrue(!chaveHash.contains("AA:BB:CC:DD:EE:FF"));
            try (Cursor cursor = banco.getReadableDatabase().rawQuery(
                    "SELECT chave FROM presenca_aberta", null)) {
                assertEquals(true, cursor.moveToFirst());
                assertEquals(chaveHash, cursor.getString(0));
            }
            banco.close();

            banco = new BancoSessoesCobertura(contexto, nome);
            ObservadorBluetooth restaurado = new ObservadorBluetooth();
            restaurado.restaurarPresencas(banco.presencasAbertas());
            restaurado.observar("AA:BB:CC:DD:EE:FF", 61_000L);
            SessaoCobertura atual = restaurado.sessoesParaRelatorio(61_000L).get(0);
            assertEquals(1_000L, atual.entrada);
            assertEquals(61_000L, atual.saida);
            assertEquals(idSessao, atual.idSessao);

            ObservadorBluetooth.Amostra encerramento = restaurado.amostrar(151_000L);
            banco.sincronizarBluetooth(encerramento.sessoesEncerradas,
                    restaurado.exportarPresencas());
            restaurado.confirmarEncerradas(encerramento.sessoesEncerradas.size());
            banco.close();

            banco = new BancoSessoesCobertura(contexto, nome);
            assertEquals(0, banco.presencasAbertas().size());
            List<SessaoCobertura> historico = banco.consultar("BLUETOOTH", 0L, 200_000L);
            assertEquals(1, historico.size());
            assertEquals(idSessao, historico.get(0).idSessao);
        } finally {
            banco.close();
            contexto.deleteDatabase(nome);
        }
    }

    @Test
    public void reabreSessoesSemIdentificadoresEFiltraFonteEIntervalo() {
        Context contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String nome = "eco-teste-" + UUID.randomUUID().toString() + ".db";
        BancoSessoesCobertura banco = new BancoSessoesCobertura(contexto, nome);
        try {
            banco.registrar("BLUETOOTH", Arrays.asList(
                    new SessaoCobertura(10L, 20L, true),
                    new SessaoCobertura(20L, 30L, false),
                    new SessaoCobertura(30L, 40L, true)));
            banco.registrar("WIFI", Arrays.asList(new SessaoCobertura(10L, 25L, true)));
            banco.close();
            banco = new BancoSessoesCobertura(contexto, nome);
            try (Cursor cursor = banco.getReadableDatabase().rawQuery(
                    "SELECT * FROM sessao_cobertura LIMIT 0", null)) {
                assertArrayEquals(new String[] {"id", "fonte", "entrada", "saida", "valida", "id_sessao"},
                        cursor.getColumnNames());
            }
            List<SessaoCobertura> sessoes = banco.consultar("BLUETOOTH", 19L, 40L);
            assertEquals(3, sessoes.size());
            assertEquals(10L, sessoes.get(0).entrada);
            assertEquals(20L, sessoes.get(0).saida);
            assertEquals(true, sessoes.get(0).valida);
            assertEquals(false, sessoes.get(1).valida);
            assertEquals(1, banco.consultar("WIFI", 20L, 40L).size());
        } finally {
            banco.close();
            contexto.deleteDatabase(nome);
        }
    }

    @Test
    public void bancoDoAppGravaNoDiretorioDaAplicacaoESobeParaAVersaoCinco() {
        Context contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String nome = "eco-teste-" + UUID.randomUUID().toString() + ".db";
        SQLiteDatabase legado = contexto.openOrCreateDatabase(nome, Context.MODE_PRIVATE, null);
        try {
            legado.execSQL("CREATE TABLE sessao_cobertura (id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + " fonte TEXT NOT NULL, entrada INTEGER NOT NULL, saida INTEGER NOT NULL,"
                    + " valida INTEGER NOT NULL CHECK (valida IN (0,1)), CHECK (saida >= entrada))");
            legado.execSQL("CREATE TABLE marco_contagem (id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + " inicio INTEGER NOT NULL CHECK (inicio >= 0))");
            legado.execSQL("INSERT INTO sessao_cobertura (fonte, entrada, saida, valida)"
                    + " VALUES ('BLUETOOTH', 1, 20, 1)");
            legado.execSQL("INSERT INTO marco_contagem (inicio) VALUES (10)");
            legado.setVersion(2);
        } finally {
            legado.close();
        }
        BancoSessoesCobertura banco = new BancoSessoesCobertura(contexto, nome);
        try {
            assertEquals(contexto.getDatabasePath("eco_cobertura.db").getParent(),
                    contexto.getDatabasePath(nome).getParent());
            assertEquals(5L, escalar(banco, "PRAGMA user_version"));
            assertEquals("o marco global gravado antes da versao 5 vira o marco do bluetooth",
                    10L, banco.inicioContagem("BLUETOOTH"));
            assertEquals("a rede comeca sem marco em vez de herdar o corte alheio",
                    0L, banco.inicioContagem("WIFI"));
            assertEquals(1, banco.consultar("BLUETOOTH", 0L, 30L).size());
            assertEquals(0L, escalar(banco, "SELECT COUNT(*) FROM presenca_aberta"));
            try (Cursor colunas = banco.getReadableDatabase().rawQuery(
                    "SELECT * FROM presenca_aberta LIMIT 0", null)) {
                assertArrayEquals(new String[] {"chave", "id_sessao", "fonte", "entrada", "ultimo_sinal"},
                        colunas.getColumnNames());
            }
            assertEquals("o salto da versao 2 nao pode aplicar o ALTER duas vezes", 1,
                    colunasChamadasFonte(banco, "presenca_aberta"));
            assertEquals("o marco ganha a coluna da fonte uma so vez", 1,
                    colunasChamadasFonte(banco, "marco_contagem"));
            banco.zerar("WIFI", 20L);
            assertEquals("zerar a rede depois de migrar nao pode tocar no corte do bluetooth",
                    10L, banco.inicioContagem("BLUETOOTH"));
            assertEquals(20L, banco.inicioContagem("WIFI"));
        } finally {
            banco.close();
            contexto.deleteDatabase(nome);
        }
    }

    @Test
    public void fecharEReabrirOProcessoRestauraCheckpointEApagaOHashAoEncerrar()
            throws IOException {
        Context contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String nome = "eco-teste-" + UUID.randomUUID().toString() + ".db";
        String identificador = "AA:BB:CC:DD:EE:FF";
        String chaveHash;
        String idSessao;
        BancoSessoesCobertura banco = new BancoSessoesCobertura(contexto, nome);
        try {
            ObservadorBluetooth primeiro = new ObservadorBluetooth();
            primeiro.observar(identificador, 1_000L);
            primeiro.observar(identificador, 31_000L);
            chaveHash = primeiro.exportarPresencas().get(0).chave;
            idSessao = primeiro.exportarPresencas().get(0).idSessao;
            assertTrue(!chaveHash.contains(identificador));
            banco.sincronizarBluetooth(Collections.<SessaoCobertura>emptyList(),
                    primeiro.exportarPresencas());
            assertEquals(1L, escalar(banco, "SELECT COUNT(*) FROM presenca_aberta"));
            assertEquals(0L, escalar(banco, "SELECT COUNT(*) FROM sessao_cobertura"));
            assertTrue(!dadosDoAppContem(contexto, nome, identificador));
        } finally {
            banco.close();
        }

        banco = new BancoSessoesCobertura(contexto, nome);
        try {
            ObservadorBluetooth restaurado = new ObservadorBluetooth();
            restaurado.restaurarPresencas(banco.presencasAbertas());
            List<SessaoCobertura> abertas = restaurado.sessoesParaRelatorio(31_000L);
            assertEquals(1, abertas.size());
            assertEquals(1_000L, abertas.get(0).entrada);
            assertEquals(31_000L, abertas.get(0).saida);
            assertEquals(idSessao, abertas.get(0).idSessao);
            assertEquals(true, abertas.get(0).emAndamento);

            ObservadorBluetooth.Amostra amostra = restaurado.amostrar(
                    31_000L + ObservadorBluetooth.JANELA_SEM_SINAL_MS);
            assertEquals(1, amostra.sessoesEncerradas.size());
            banco.sincronizarBluetooth(amostra.sessoesEncerradas, restaurado.exportarPresencas());
            restaurado.confirmarEncerradas(amostra.sessoesEncerradas.size());
            assertEquals(0L, escalar(banco, "SELECT COUNT(*) FROM presenca_aberta"));
            assertEquals(1L, escalar(banco, "SELECT COUNT(*) FROM sessao_cobertura"));
            assertEquals(1, banco.consultar("BLUETOOTH", 0L, 200_000L).size());
            assertTrue(!dadosDoAppContem(contexto, nome, identificador));
        } finally {
            banco.close();
        }

        banco = new BancoSessoesCobertura(contexto, nome);
        try {
            ObservadorBluetooth novaAbertura = new ObservadorBluetooth();
            novaAbertura.restaurarPresencas(banco.presencasAbertas());
            assertEquals(0, banco.presencasAbertas().size());
            assertEquals(0, novaAbertura.sessoesParaRelatorio(200_000L).size());
            assertEquals(0L, escalar(banco, "SELECT COUNT(*) FROM presenca_aberta"));
            assertEquals(1, banco.consultar("BLUETOOTH", 0L, 200_000L).size());
            assertEquals(idSessao, banco.consultar("BLUETOOTH", 0L, 200_000L).get(0).idSessao);
            assertTrue(!dadosDoAppContem(contexto, nome, identificador));
        } finally {
            banco.close();
            contexto.deleteDatabase(nome);
        }
    }

    @Test
    public void duasFontesDaMesmaEstacaoNaoDisputamAPresencaAberta() {
        Context contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String nome = "eco-teste-" + UUID.randomUUID().toString() + ".db";
        BancoSessoesCobertura banco = new BancoSessoesCobertura(contexto, nome);
        String bruto = "ESTACAO-DE-TESTE-01";
        try {
            String chaveBluetooth = ChaveDeSessao.pseudonimo(bruto);
            String chaveRede = ChaveDeSessao.pseudonimo("WIFI", bruto);
            banco.sincronizarBluetooth(Collections.<SessaoCobertura>emptyList(), Arrays.asList(
                    new ObservadorBluetooth.PresencaPersistida(chaveBluetooth, "sessao-b", 1L, 2L)));
            banco.sincronizarSessoes("WIFI", Collections.<SessaoCobertura>emptyList(), Arrays.asList(
                    new ObservadorBluetooth.PresencaPersistida(chaveRede, "sessao-w", 3L, 4L)));

            assertEquals("as duas fontes ocupam linhas diferentes", 2L,
                    escalar(banco, "SELECT COUNT(*) FROM presenca_aberta"));
            assertEquals(1, banco.presencasAbertas().size());
            assertEquals(chaveBluetooth, banco.presencasAbertas().get(0).chave);
            assertEquals(1, banco.presencasAbertas("WIFI").size());
            assertEquals(chaveRede, banco.presencasAbertas("WIFI").get(0).chave);

            banco.sincronizarSessoes("WIFI", Collections.<SessaoCobertura>emptyList(), Arrays.asList(
                    new ObservadorBluetooth.PresencaPersistida(chaveRede, "sessao-w", 3L, 9L)));
            assertEquals("regravar a mesma estacao nao pode dobrar a linha", 2L,
                    escalar(banco, "SELECT COUNT(*) FROM presenca_aberta"));
            assertEquals(9L, banco.presencasAbertas("WIFI").get(0).ultimoSinal);

            banco.sincronizarSessoes("WIFI", Arrays.asList(
                    new SessaoCobertura(3L, 9L, true, false, "sessao-w", chaveRede)),
                    Collections.<ObservadorBluetooth.PresencaPersistida>emptyList());
            assertEquals(1L, escalar(banco, "SELECT COUNT(*) FROM presenca_aberta"));
            assertEquals("encerrar a rede nao pode tocar na presenca do bluetooth", 1,
                    banco.presencasAbertas().size());
            assertTrue(banco.presencasAbertas("WIFI").isEmpty());
            assertEquals(1, banco.consultar("WIFI", 0L, 10L).size());
            assertEquals(0, banco.consultar("BLUETOOTH", 0L, 10L).size());
        } finally {
            banco.close();
            contexto.deleteDatabase(nome);
        }
    }

    private static int colunasChamadasFonte(BancoSessoesCobertura banco, String tabela) {
        int encontradas = 0;
        try (Cursor cursor = banco.getReadableDatabase()
                .rawQuery("PRAGMA table_info(" + tabela + ")", null)) {
            int rotulo = cursor.getColumnIndex("name");
            while (rotulo >= 0 && cursor.moveToNext()) {
                if ("fonte".equals(cursor.getString(rotulo))) {
                    encontradas++;
                }
            }
        }
        return encontradas;
    }

    private static long escalar(BancoSessoesCobertura banco, String sql) {
        try (Cursor cursor = banco.getReadableDatabase().rawQuery(sql, null)) {
            assertEquals(true, cursor.moveToFirst());
            return cursor.getLong(0);
        }
    }

    private static boolean dadosDoAppContem(Context contexto, String nome, String texto)
            throws IOException {
        File principal = contexto.getDatabasePath(nome);
        File pasta = principal.getParentFile();
        String base = principal.getName();
        return arquivoContem(principal, texto)
                || arquivoContem(new File(pasta, base + "-wal"), texto)
                || arquivoContem(new File(pasta, base + "-shm"), texto);
    }

    private static boolean arquivoContem(File arquivo, String texto) throws IOException {
        if (!arquivo.exists()) {
            return false;
        }
        byte[] dados = new byte[(int) arquivo.length()];
        try (InputStream entrada = new FileInputStream(arquivo)) {
            int lido = 0;
            while (lido < dados.length) {
                int restante = entrada.read(dados, lido, dados.length - lido);
                if (restante < 0) {
                    break;
                }
                lido += restante;
            }
        }
        return new String(dados, StandardCharsets.ISO_8859_1).indexOf(texto) >= 0;
    }
}
