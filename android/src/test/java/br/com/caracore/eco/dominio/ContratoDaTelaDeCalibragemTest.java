// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

/**
 * O contrato da tela de calibragem: as duas fontes do dominio, os quatro blocos e as
 * nove linhas que a loja le.
 *
 * A tela recebe as linhas prontas de {@link CalibragemDosRadios} e {@link PerfilDeSinalUsb}
 * e so agrupa; esta cartilha segura o que o painel pode prometer: as nove chaves na ordem
 * em que aparecem, os blocos "ble", "wifi", "classico" e "audio" com a contagem que a
 * pagina desenha, a faixa e o padrao de cada linha, e o validador de escrita aceitando o
 * proprio padrao. Uma linha que chegue com bloco desconhecido nao e reescrita nem perdida.
 */
public class ContratoDaTelaDeCalibragemTest {

    /** chave, bloco, unidade, minimo, maximo, padrao, ligado -- medidos no dominio. */
    private static final String[][] MEDIDAS = {
            {"janela_sem_sinal_bluetooth_ms", "ble", "ms", "30000", "600000", "90000", "nao"},
            {"amostragem_bluetooth_ms", "ble", "ms", "5000", "120000", "30000", "nao"},
            {"janela_sem_sinal_rede_ms", "wifi", "ms", "30000", "600000", "90000", "nao"},
            {"varredura_wifi_ms", "wifi", "ms", "2000", "60000", "5000", "nao"},
            {"intervalo_descoberta_ms", "classico", "ms", "5000", "300000", "15000", "nao"},
            {"descoberta_classica_ligada", "classico", "ligado ou desligado", "0", "1", "1", "sim"},
            {"tom_frequencia_hz", "audio", "hz", "100", "4000", "440", "nao"},
            {"tom_duracao_ms", "audio", "ms", "50", "3000", "300", "nao"},
            {"tom_nivel", "audio", "por cento", "0", "100", "60", "nao"},
    };

    private static Map<String, String> configVazio() {
        return new HashMap<String, String>();
    }

    private static List<FilaDeCalibragem> linhasDosRadios() {
        return CalibragemDosRadios.deConfig(configVazio()).linhasDaTela();
    }

    private static List<FilaDeCalibragem> linhasDoTom() {
        return PerfilDeSinalUsb.deConfig(configVazio()).linhasDaTela();
    }

    private static List<FilaDeCalibragem> asNove() {
        List<FilaDeCalibragem> linhas = new ArrayList<FilaDeCalibragem>(linhasDosRadios());
        linhas.addAll(linhasDoTom());
        return linhas;
    }

    @Test
    public void asDuasFontesSomamNoveLinhas() {
        assertEquals("a calibragem dos radios tem seis alavancas", 6, linhasDosRadios().size());
        assertEquals("o tom do fone USB tem tres", 3, linhasDoTom().size());
        assertEquals("a tela desenha as duas fontes juntas", 9, asNove().size());
    }

    @Test
    public void osQuatroBlocosAparecemNaOrdemDaPagina() {
        Map<String, Integer> contagens = new LinkedHashMap<String, Integer>();
        for (FilaDeCalibragem linha : asNove()) {
            Integer antes = contagens.get(linha.bloco());
            contagens.put(linha.bloco(), Integer.valueOf(antes == null ? 1 : antes.intValue() + 1));
        }
        assertEquals(Arrays.asList("ble", "wifi", "classico", "audio"),
                new ArrayList<String>(contagens.keySet()));
        assertEquals(Arrays.asList(Integer.valueOf(2), Integer.valueOf(2), Integer.valueOf(2),
                Integer.valueOf(3)), new ArrayList<Integer>(contagens.values()));
    }

    @Test
    public void cadaLinhaBateComOLiteralMedido() {
        List<FilaDeCalibragem> nove = asNove();
        assertEquals("a tabela medida tem as nove linhas", MEDIDAS.length, nove.size());
        Set<String> chaves = new HashSet<String>();
        for (int i = 0; i < MEDIDAS.length; i++) {
            String[] medida = MEDIDAS[i];
            FilaDeCalibragem linha = nove.get(i);
            assertEquals("ordem da tela", medida[0], linha.chave());
            assertTrue("chave repetida: " + medida[0], chaves.add(medida[0]));
            assertEquals("bloco de " + medida[0], medida[1], linha.bloco());
            assertEquals("unidade de " + medida[0], medida[2], linha.unidade());
            assertEquals("minimo de " + medida[0], Long.parseLong(medida[3]), linha.minimo());
            assertEquals("maximo de " + medida[0], Long.parseLong(medida[4]), linha.maximo());
            assertEquals("padrao de " + medida[0], Long.parseLong(medida[5]), linha.padrao());
            assertEquals("liga/desliga de " + medida[0], "sim".equals(medida[6]), linha.ehLigado());
            assertEquals("arquivo virgem mostra o padrao em " + medida[0], linha.padrao(), linha.valor());
            assertFalse("a linha chega muda em " + medida[0], linha.motivo().isEmpty());
        }
        assertEquals("as nove chaves sao unicas", 9, chaves.size());
    }

    @Test
    public void faixaCoerenteEValidadoresAceitamOPadrao() {
        int ligados = 0;
        for (FilaDeCalibragem linha : asNove()) {
            String chave = linha.chave();
            assertTrue("minimo acima do padrao em " + chave, linha.minimo() <= linha.padrao());
            assertTrue("padrao acima do maximo em " + chave, linha.padrao() <= linha.maximo());
            assertFalse("unidade vazia em " + chave, linha.unidade().isEmpty());
            if (linha.ehLigado()) {
                ligados++;
                assertEquals("descoberta_classica_ligada", chave);
                assertEquals(0L, linha.minimo());
                assertEquals(1L, linha.maximo());
            }
            String padrao = String.valueOf(linha.padrao());
            CalibragemDosRadios.Parametro parametro = CalibragemDosRadios.deChave(chave);
            PerfilDeSinalUsb.ChaveDoTom tom = PerfilDeSinalUsb.deChave(chave);
            assertTrue("chave sem dono no dominio: " + chave, (parametro == null) != (tom == null));
            AceitacaoDeCalibragem aceite = parametro != null
                    ? CalibragemDosRadios.validar(parametro, padrao)
                    : PerfilDeSinalUsb.validar(tom, padrao);
            assertTrue("o padrao foi recusado em " + chave + ": " + aceite.motivo(), aceite.aceita());
            assertEquals("valor aceito de " + chave, linha.padrao(), aceite.valor());
            assertTrue("gravar o padrao e voltar ao padrao em " + chave, aceite.voltouAoPadrao());
        }
        assertEquals("so a descoberta classica e liga/desliga", 1, ligados);
    }

    @Test
    public void chaveDeUmaFonteNaoEPadraoNaOutra() {
        assertNull(CalibragemDosRadios.deChave(PerfilDeSinalUsb.CHAVE_NIVEL));
        assertNull(PerfilDeSinalUsb.deChave(CalibragemDosRadios.Parametro.VARREDURA_WIFI.chave()));
        assertNull(CalibragemDosRadios.deChave("chave_que_nao_existe"));
        assertNull(PerfilDeSinalUsb.deChave("chave_que_nao_existe"));
        assertNull(CalibragemDosRadios.deChave(null));
        assertNull(PerfilDeSinalUsb.deChave(null));
    }

    @Test
    public void linhaComBlocoDesconhecidoNaoSePerdeNemEReescrita() {
        FilaDeCalibragem linha = new FilaDeCalibragem("usb_faixa_hz", "faixa do usb", "usb", "hz",
                1L, 2L, 1L, 1L, false, false, "padrao da casa: o disco nao tem esta chave");
        assertEquals("usb", linha.bloco());
        assertEquals("usb_faixa_hz", linha.chave());
        assertEquals("faixa do usb", linha.nome());
        assertEquals("hz", linha.unidade());
        assertEquals(1L, linha.padrao());
        assertFalse("bloco novo nao vira linha muda", linha.motivo().isEmpty());
        for (FilaDeCalibragem conhecida : asNove()) {
            assertTrue("bloco fora do contrato: " + conhecida.bloco(),
                    Arrays.asList("ble", "wifi", "classico", "audio").contains(conhecida.bloco()));
        }
    }
}
