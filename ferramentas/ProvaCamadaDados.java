// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import br.com.caracore.eco.dados.EsquemaBanco;
import br.com.caracore.eco.dados.Executor;
import br.com.caracore.eco.dados.ProjetorBanco;
import br.com.caracore.eco.dados.RecomposerBanco;
import br.com.caracore.eco.dados.SubidaDeEsquema;

import br.com.caracore.eco.dominio.AgendaPeriodos;
import br.com.caracore.eco.dominio.Alerta;
import br.com.caracore.eco.dominio.AvaliadorAlerta;
import br.com.caracore.eco.dominio.CatalogoTags;
import br.com.caracore.eco.dominio.Confianca;
import br.com.caracore.eco.dominio.EstadoSessao;
import br.com.caracore.eco.dominio.FormatadorTempo;
import br.com.caracore.eco.dominio.Inventario;
import br.com.caracore.eco.dominio.Leitura;
import br.com.caracore.eco.dominio.MotorResidencia;
import br.com.caracore.eco.dominio.OuvidorDoMotor;
import br.com.caracore.eco.dominio.PeriodoOperacao;
import br.com.caracore.eco.dominio.PoliticaSessao;
import br.com.caracore.eco.dominio.RegraAlerta;
import br.com.caracore.eco.dominio.SegmentoResidencia;
import br.com.caracore.eco.dominio.Sessao;
import br.com.caracore.eco.dominio.Tecnologia;
import br.com.caracore.eco.dominio.Transicao;
import br.com.caracore.eco.dominio.UnidadeSessao;
import br.com.caracore.eco.dominio.ZonaConfig;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/**
 * Prova da camada de dados: projector e recomposicao contra SQLite de verdade.
 *
 * O que este programa faz, em linguagem de loja: abre um arquivo de banco num
 * canto da mesa, escreve nele um turno inteiro de salao com o programa do
 * celular, fecha o programa, abre de novo a partir do arquivo e confere se a
 * conta voltou igual. Depois compara cada numero com o que o proprio SQLite
 * calcula nas suas consultas prontas. Sao tres caminhos independentes para o
 * mesmo numero: o da memoria, o do arquivo e o da consulta.
 *
 * O que isto NAO prova, e precisa estar escrito:
 * - nada sobre radio, antena ou aparelho: as leituras de RSSI sao digitadas
 *   aqui, como na bancada de tempo de residencia;
 * - nada sobre o SQLite do Android: quem escreve aqui e o sqlite3 de linha de
 *   comando (ferramentas/ExecutorSqlite3), e no celular e o EcoBanco. A SQL e a
 *   mesma, a porta nao e;
 * - nada de aparencia de tela.
 *
 * Codigo de saida: 0 = tudo verde; 1 = promessa quebrada; 2 = faltou sqlite3 ou
 * o banco de prova. Quem decide o portao e o .bat, pelo codigo.
 */
public final class ProvaCamadaDados {

    private static final int FORTE = -58;
    private static final int FRACO = -92;
    private static final long S = 1_000L;
    private static final long MIN = 60_000L;
    private static final long HORA = 60 * MIN;
    private static final long DIA = 24 * HORA;

    /**
     * Ancora fixa: 28/11/2026 02:00:00 no meridiano de Greenwich. Em GMT e o dia
     * 28 as 02:00 (minuto 120 do dia); em Sao Paulo e o dia 27 as 23:00
     * (minuto 1380). Escolhida de proposito para que a coluna de data seja
     * conferivel a lapis nos dois fusos, sem depender de hora de verao.
     */
    private static final long T0 = 1_795_831_200_000L;

    /** O passo das amostras digitadas, igual ao da bancada de histerese. */
    private static final long PASSO = 2_000L;

    private static int total;
    private static int falhas;
    private static final List<String> rodape = new ArrayList<String>();

    private static ExecutorSqlite3 exec;
    private static ProjetorBanco projetor;
    private static RecomposerBanco recomposer;

    private static MotorResidencia motor;
    private static long fimDoTurno;

    private ProvaCamadaDados() {
    }

    public static void main(String[] args) {
        if (args.length < 2) {
            System.out.println("[FALHA] uso: java ProvaCamadaDados <caminho do sqlite3> <caminho do banco>");
            System.exit(2);
        }
        System.out.println("== CaraCore Eco - prova da camada de dados (projector + recomposicao) ==");
        System.out.println("banco de prova: " + args[1]);
        System.out.println("ancora: " + FormatadorTempo.deInstante(T0) + " = " + T0 + " ms (GMT dia 28, "
                + "Sao Paulo dia 27); fuso da maquina: " + TimeZone.getDefault().getID());
        System.out.println();
        try {
            exec = new ExecutorSqlite3(args[0], args[1]);
        } catch (Exception e) {
            System.out.println("[FALHA] nao deu para abrir o sqlite3: " + e);
            System.exit(2);
        }

        secao("1 primeira abertura do arquivo", new Runnable() {
            public void run() {
                primeiraAbertura();
            }
        });
        secao("2 ida e volta da configuracao", new Runnable() {
            public void run() {
                idaEVoltaConfiguracao();
            }
        });
        secao("3 turno escrito ao vivo", new Runnable() {
            public void run() {
                turnoAoVivo();
            }
        });
        secao("4 ida e volta visita por visita", new Runnable() {
            public void run() {
                idaEVoltaVisitas();
            }
        });
        secao("5 auditoria de instante", new Runnable() {
            public void run() {
                auditoriaDeInstante();
            }
        });
        secao("6 reinicio do app no meio do turno", new Runnable() {
            public void run() {
                reinicioDoApp();
            }
        });
        secao("7 alertas depois de reiniciar", new Runnable() {
            public void run() {
                alertasAposReinicio();
            }
        });
        secao("8 limites lidos do arquivo", new Runnable() {
            public void run() {
                limitesDaCasa();
            }
        });
        secao("9 guardas do banco na escrita do app", new Runnable() {
            public void run() {
                guardasDeEscrita();
            }
        });
        secao("10 retencao e purga", new Runnable() {
            public void run() {
                retencaoEPurga();
            }
        });
        secao("11 fuso gravado contra fuso do aparelho", new Runnable() {
            public void run() {
                fusos();
            }
        });
        secao("12 integridade do arquivo", new Runnable() {
            public void run() {
                integridade();
            }
        });
        secao("13 emenda composta: duas areas, ponto solto e replay", new Runnable() {
            public void run() {
                emendaComposta();
            }
        });
        secao("14 saida de visita que voltou do arquivo", new Runnable() {
            public void run() {
                saidaDeRestaurada();
            }
        });
        secao("15 subida da v3: janela aberta unica no arquivo", new Runnable() {
            public void run() {
                subidaDaTrava();
            }
        });

        System.out.println();
        System.out.println("-- o que a bancada viu, em linguagem de loja --");
        for (int i = 0; i < rodape.size(); i++) {
            System.out.println(rodape.get(i));
        }
        System.out.println();
        System.out.println("remessas ao sqlite3: " + exec.totalDeRemessas() + " | ordens escritas: "
                + exec.totalDeOrdens());
        System.out.println("verificacoes: " + total + " | falhas: " + falhas);
        System.out.println(falhas == 0 ? "PORTAO VERDE" : "PORTAO VERMELHO");
        System.exit(falhas == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------------ 1

    private static void primeiraAbertura() {
        String[] ordens = EsquemaBanco.todasAsOrdens();
        for (int i = 0; i < ordens.length; i++) {
            exec.executar(ordens[i]);
        }
        String[] padroes = EsquemaBanco.popularPadroes(T0);
        for (int i = 0; i < padroes.length; i++) {
            exec.executar(padroes[i]);
        }
        exec.flush();

        verificar("esquema aceito pelo SQLite sem recusa", true, ordens.length + " ordens, "
                + padroes.length + " padroes");
        verificar("12 tabelas no arquivo", um("SELECT COUNT(*) FROM sqlite_master WHERE type='table'"
                + " AND name NOT LIKE 'sqlite_%'") == 12L, "");
        verificar("5 consultas prontas no arquivo", um("SELECT COUNT(*) FROM sqlite_master"
                + " WHERE type='view'") == 5L, "");

        projetor = new ProjetorBanco(exec);
        projetor.fusoDeInstalacao(TimeZone.getTimeZone("GMT"));
        projetor.registrarFusoDeInstalacao(T0);
        recomposer = new RecomposerBanco(exec);

        Map<String, String> config = recomposer.carregarConfig();
        verificar("a casa abre com 3 zonas, 2 turnos e 5 regras de alerta", um("SELECT COUNT(*) FROM zona")
                == 3L && um("SELECT COUNT(*) FROM periodo") == 2L
                && um("SELECT COUNT(*) FROM regra_alerta") == 5L, "zonas=" + um("SELECT COUNT(*) FROM zona")
                        + " turnos=" + um("SELECT COUNT(*) FROM periodo") + " regras="
                        + um("SELECT COUNT(*) FROM regra_alerta"));
        verificar("o fuso da instalacao volta do arquivo", "GMT".equals(
                recomposer.fusoDeInstalacao(config).getID()), "chave=" + EsquemaBanco.CHAVE_FUSO_INSTALACAO
                + " valor=" + config.get(EsquemaBanco.CHAVE_FUSO_INSTALACAO));
        nota("a", "loja abre o app e encontra o salao ja montado: 3 zonas, 2 turnos, 5 regras de alerta e"
                + " " + config.size() + " ajustes gravados como linha, nao como numero dentro do programa");
    }

    // ------------------------------------------------------------------ 2

    private static void idaEVoltaConfiguracao() {
        List<ZonaConfig> zonas = recomposer.carregarZonas();
        verificar("as 3 zonas voltam do arquivo", zonas.size() == 3, "tam=" + zonas.size());
        verificar("SALAO volta igual ao que o dominio descreve", "".equals(diff(zona(zonas, "SALAO"),
                ZonaConfig.padraoRecinto("SALAO", "Recinto"))), diff(zona(zonas, "SALAO"),
                ZonaConfig.padraoRecinto("SALAO", "Recinto")));
        verificar("BUFFET (ponto) volta igual", "".equals(diff(zona(zonas, "BUFFET"),
                ZonaConfig.padraoPonto("BUFFET", "Buffet"))), diff(zona(zonas, "BUFFET"),
                ZonaConfig.padraoPonto("BUFFET", "Buffet")));
        verificar("a largura da banda de histerese sobreviveu a ida e volta",
                zona(zonas, "SALAO").larguraBandaDb() == ZonaConfig.padraoRecinto("SALAO", "Recinto")
                        .larguraBandaDb(), "dB=" + zona(zonas, "SALAO").larguraBandaDb());

        List<PeriodoOperacao> periodos = recomposer.carregarPeriodos();
        verificar("os 2 turnos voltam iguais", periodos.size() == 2
                && "".equals(diff(periodo(periodos, "ALMOCO"), PeriodoOperacao.almocoPadrao()))
                && "".equals(diff(periodo(periodos, "JANTAR"), PeriodoOperacao.jantarPadrao())),
                diff(periodo(periodos, "ALMOCO"), PeriodoOperacao.almocoPadrao()));

        List<RegraAlerta> regras = recomposer.carregarRegras();
        List<RegraAlerta> espelho = RegraAlerta.padrao();
        String desvio = "";
        for (int i = 0; i < espelho.size() && i < regras.size(); i++) {
            desvio += diff(regras.get(i), espelho.get(i));
        }
        verificar("as 5 regras de alerta voltam campo por campo", regras.size() == 5
                && desvio.length() == 0, "tam=" + regras.size() + " " + desvio);

        CatalogoTags catalogo = new CatalogoTags();
        catalogo.registrar("MESA01", UnidadeSessao.MESA, "01", "Mesa 01");
        catalogo.registrar("MESA02", UnidadeSessao.MESA, "02", "Mesa 02");
        catalogo.registrar("MESA03", UnidadeSessao.MESA, "03", "Mesa 03");
        catalogo.registrar("MESA04", UnidadeSessao.MESA, "04", "Mesa 04");
        catalogo.registrar("MESA05", UnidadeSessao.MESA, "05", "Mesa 05");
        catalogo.registrar("PASSANTE", UnidadeSessao.COMANDA, "C-9", "Comanda C-9");
        projetor.criarCatalogo(catalogo, T0);
        CatalogoTags deVolta = recomposer.carregarCatalogo();
        verificar("o catalogo volta com as mesmas 6 etiquetas", deVolta.tamanho() == 6,
                "tam=" + deVolta.tamanho());
        CatalogoTags.Registro r = deVolta.buscar("PASSANTE");
        verificar("unidade e objeto do catalogo voltam trocados por texto, nao por posicao",
                r != null && r.unidade == UnidadeSessao.COMANDA && "C-9".equals(r.codigoObjeto)
                        && "Comanda C-9".equals(r.rotulo) && r.ativo, String.valueOf(r));

        projetor.registrarPolitica(PoliticaSessao.padrao(), T0);
        verificar("a politica do programador volta da config igual ao padrao",
                "".equals(diff(recomposer.politicaDeConfig(recomposer.carregarConfig()),
                        PoliticaSessao.padrao())),
                diff(recomposer.politicaDeConfig(recomposer.carregarConfig()), PoliticaSessao.padrao()));
        PoliticaSessao daLoja = new PoliticaSessao(90_000L, false, true, 15_000L, 30_000L);
        projetor.registrarPolitica(daLoja, T0);
        verificar("o que a loja mudou no app volta do arquivo mudado",
                "".equals(diff(recomposer.politicaDeConfig(recomposer.carregarConfig()), daLoja)),
                diff(recomposer.politicaDeConfig(recomposer.carregarConfig()), daLoja));
        verificar("as tres chaves novas existem no arquivo", um("SELECT COUNT(*) FROM config WHERE chave IN ("
                + EsquemaBanco.texto(EsquemaBanco.CHAVE_ATRASO_MAXIMO_AMOSTRA_MS) + ", "
                + EsquemaBanco.texto(EsquemaBanco.CHAVE_EXIGIR_CATALOGO) + ", "
                + EsquemaBanco.texto(EsquemaBanco.CHAVE_PERMITIR_SOBREPOSICAO) + ")") == 3L, "");
        projetor.registrarPolitica(PoliticaSessao.padrao(), T0);
        nota("b", "tudo o que a loja pode mudar (limite de emenda, atraso de amostra, catalogo obrigatorio,"
                + " sobreposicao) esta em linhas do arquivo: se o programa acordar com outra ideia, a"
                + " divergencia aparece aqui");
    }

    // ------------------------------------------------------------------ 3

    private static void turnoAoVivo() {
        CatalogoTags catalogo = recomposer.carregarCatalogo();
        PoliticaSessao politica = recomposer.politicaDeConfig(recomposer.carregarConfig());
        List<ZonaConfig> zonas = recomposer.carregarZonas();
        motor = new MotorResidencia(catalogo, politica, projetor);
        for (int i = 0; i < zonas.size(); i++) {
            motor.adicionarZona(zonas.get(i));
        }

        // MESA01: entra no salao, passa pelo buffet, volta ao salao e sai; depois volta dentro
        // da janela de emenda e sai de novo. E a visita mais rica do turno.
        fortes("MESA01", "SALAO", 0, 8_000L);
        fortes("MESA01", "BUFFET", 30_000L, 38_000L);
        fracas("MESA01", "BUFFET", 70_000L, 74_000L);
        fracas("MESA01", "SALAO", 100_000L, 120_000L);
        fortes("MESA01", "SALAO", 130_000L, 138_000L);
        fracas("MESA01", "SALAO", 200_000L, 220_000L);

        // MESA02: entrada pelo radio, saida marcada pelo operador na tela.
        fortes("MESA02", "SALAO", 0, 8_000L);
        motor.marcarSaidaManual("MESA02", T0 + 300_000L);

        // MESA03: o beacon emudeceu. Perda de sinal, nunca saida. Fica pedindo gente.
        fortes("MESA03", "SALAO", 0, 8_000L);
        silencioAte(150_000L);

        // MESA05: o operador viu chegar, o radio nao viu nada. Entra sem amostra.
        motor.marcarEntradaManual("MESA05", "SALAO", T0 + 40_000L);

        // PASSANTE: comanda que o operador mandou esquecer depois de aberta.
        fortes("PASSANTE", "SALAO", 0, 8_000L);
        fimDoTurno = T0 + 12 * MIN;
        inspecionar(fimDoTurno);
        Sessao passante = motor.sessaoDaTag("PASSANTE");
        String idDoPassante = passante.idLocal();
        boolean anulou = motor.anularSessao(idDoPassante, "mesa reservada errada");
        projetor.registrarInvalidacao(passante);

        // ZZ9: etiqueta fora do catalogo, com o catalogo obrigatorio ligado, nao vira cliente.
        fortes("ZZ9", "SALAO", 0, 10_000L);

        // Amostra entregue 200 s depois do fuso de aceite: rejeitada, mas o radio cru fica.
        motor.registrar(new Leitura("MESA02", "SALAO", FORTE, T0 + 9 * MIN, T0 + 9 * MIN + 200_000L,
                "tablet", Tecnologia.BLE));
        inspecionar(fimDoTurno);

        verificar("cinco visitas nasceram no arquivo", um("SELECT COUNT(*) FROM sessao") == 5L,
                "linhas=" + um("SELECT COUNT(*) FROM sessao"));
        verificar("a etiqueta desconhecida nao virou visita", um("SELECT COUNT(*) FROM sessao"
                + " WHERE codigo_tag='ZZ9'") == 0L, "avulsas=" + motor.contadorAvulsas());
        verificar("a etiqueta desconhecida ficou no radio cru", um("SELECT COUNT(*) FROM leitura"
                + " WHERE codigo_tag='ZZ9'") >= 1L, "leituras de ZZ9");
        verificar("a amostra atrasada foi contada como rejeitada", motor.contadorRejeitadas() == 1L,
                "rejeitadas=" + motor.contadorRejeitadas());
        verificar("a amostra atrasada nao mudou visita nenhuma", um("SELECT COUNT(*) FROM sessao"
                + " WHERE codigo_tag='MESA02' AND saida_em IS NOT NULL") == 1L, "");
        verificar("a anulacao virou INVALIDA com o motivo do operador", anulou
                && um("SELECT COUNT(*) FROM sessao WHERE estado='INVALIDA'"
                        + " AND observacao='mesa reservada errada'") == 1L,
                "id=" + idDoPassante);
        verificar("a entrada marcada a mao gravou confianca MANUAL e o motivo do operador",
                um("SELECT COUNT(*) FROM sessao WHERE codigo_tag='MESA05'"
                        + " AND confianca_entrada='MANUAL' AND motivo_entrada='operador marcou entrada'")
                        == 1L, "");
        verificar("a saida manual gravou confianca MANUAL", um("SELECT COUNT(*) FROM sessao"
                + " WHERE codigo_tag='MESA02' AND confianca_saida='MANUAL'") == 1L, "");
        verificar("a mesa muda de sinal ficou AGUARDANDO_CONFIRMACAO, nunca fechada",
                um("SELECT COUNT(*) FROM sessao WHERE codigo_tag='MESA03'"
                        + " AND estado='AGUARDANDO_CONFIRMACAO' AND saida_em IS NULL") == 1L, "");
        verificar("a emenda de MESA01 ficou contada na mesma linha, nao em visita nova",
                um("SELECT COUNT(*) FROM sessao WHERE codigo_tag='MESA01'") == 1L
                        && um("SELECT contador_emendas FROM sessao WHERE codigo_tag='MESA01'") == 1L,
                "emendas=" + um("SELECT contador_emendas FROM sessao WHERE codigo_tag='MESA01'"));
        verificar("a prova de radio ficou com o fato, nao com a conta", um("SELECT COUNT(*) FROM transicao")
                >= 8L, "transicoes=" + um("SELECT COUNT(*) FROM transicao"));

        // Amostra sem medida de sinal: ela nao pode virar numero, nem no radio cru nem na decisao.
        long cruAntes = um("SELECT COUNT(*) FROM leitura");
        long semSinalAntes = projetor.totalDeLeiturasSemSinal();
        projetor.gravarLeitura(new Leitura("MUDA01", "SALAO", null, fimDoTurno, fimDoTurno, "sonda",
                Tecnologia.BLE));
        verificar("a amostra sem medida nao virou linha no radio cru e ficou contada como ausencia",
                um("SELECT COUNT(*) FROM leitura") == cruAntes
                        && projetor.totalDeLeiturasSemSinal() == semSinalAntes + 1L,
                "novas=" + (um("SELECT COUNT(*) FROM leitura") - cruAntes) + " contadas="
                        + (projetor.totalDeLeiturasSemSinal() - semSinalAntes));
        projetor.transicao(Transicao.nenhuma("MUDA01@SALAO", fimDoTurno, "decisao sem medida de sinal"));
        verificar("a decisao sem medida escreveu NULL, e nao o zero dBm que passa como presenca",
                um("SELECT COUNT(*) FROM transicao WHERE rssi_ultimo IS NULL") >= 1L
                        && um("SELECT COUNT(*) FROM transicao WHERE rssi_ultimo=0") == 0L,
                "nulas=" + um("SELECT COUNT(*) FROM transicao WHERE rssi_ultimo IS NULL") + " zeros="
                        + um("SELECT COUNT(*) FROM transicao WHERE rssi_ultimo=0"));

        verificar("o inventario amostrado gerou serie de ocupacao", um("SELECT COUNT(*)"
                + " FROM inventario_amostra") >= 1L, "amostras=" + um("SELECT COUNT(*)"
                        + " FROM inventario_amostra"));
        nota("c", "um turno de verdade foi escrito: " + um("SELECT COUNT(*) FROM sessao") + " visitas,"
                + " " + um("SELECT COUNT(*) FROM transicao") + " decisoes de radio e"
                + " " + um("SELECT COUNT(*) FROM leitura") + " amostras cruas no arquivo");
    }

    // ------------------------------------------------------------------ 4

    private static void idaEVoltaVisitas() {
        List<Executor.Fila> linhas = exec.consultar("SELECT id_local, codigo_tag, codigo_zona, unidade,"
                + " codigo_objeto, entrada_em, estado, saida_em, confianca_saida, motivo_saida,"
                + " tempo_cego_ms, contador_emendas, ultimo_avistamento_em, observacao, dia_local,"
                + " minuto_entrada FROM sessao ORDER BY id");
        verificar("volta o mesmo numero de visitas que o arquivo tem", !linhas.isEmpty(),
                "linhas=" + linhas.size());
        int divergentes = 0;
        for (int i = 0; i < linhas.size(); i++) {
            Executor.Fila l = linhas.get(i);
            String idLocal = l.texto(0);
            Sessao s = recomposer.sessaoPorIdLocal(idLocal, fimDoTurno);
            String desvio = "";
            if (s == null) {
                desvio += "nao recompoem; ";
            } else {
                desvio += igual("tag", s.codigoTag(), l.texto(1));
                desvio += igual("zona", s.codigoZona(), l.texto(2));
                desvio += igual("unidade", s.unidade().name(), l.texto(3));
                desvio += igual("objeto", s.codigoObjeto(), l.texto(4));
                desvio += igual("entrada", String.valueOf(s.entradaEm()), l.texto(5));
                desvio += igual("estado", s.estado().name(), l.texto(6));
                desvio += igual("saida", s.saidaEm() < 0L ? null : String.valueOf(s.saidaEm()), l.texto(7));
                desvio += igual("confianca da saida", nome(s.confiancaSaida()), l.texto(8));
                desvio += igual("motivo da saida", s.motivoSaida(), l.texto(9));
                desvio += igual("tempo cego", String.valueOf(s.tempoCegoMs()), l.texto(10));
                desvio += igual("emendas", String.valueOf(s.contadorEmendas()), l.texto(11));
                desvio += igual("ultimo avistamento", String.valueOf(s.ultimoAvistamentoEm()), l.texto(12));
                desvio += igual("observacao", s.observacao(), l.texto(13));
                desvio += igual("dia local", FormatadorTempo.diaLocal(s.entradaEm(), 0), l.texto(14));
                desvio += igual("minuto de entrada", String.valueOf(FormatadorTempo.minutoDoDia(
                        s.entradaEm(), 0)), l.texto(15));
                desvio += trechosConferem(s, l);
                desvio += residuoDaConta(s, l);
            }
            if (desvio.length() > 0) {
                divergentes++;
                System.out.println("    [desvio] " + idLocal + ": " + desvio);
            }
        }
        verificar("toda visita recomposta bate com a linha do arquivo, campo por campo",
                divergentes == 0, divergentes + " de " + linhas.size() + " visita(s) divergente(s)");

        long cegos = um("SELECT COUNT(*) FROM sessao WHERE tempo_cego_ms > 0");
        verificar("a mesa muda tem tempo cego contado a partir das transicoes", cegos >= 1L,
                "com buraco=" + cegos);
        verificar("a soma dos buracos recomposta e a soma da coluna", recompostoCegoTotal()
                == um("SELECT IFNULL(SUM(tempo_cego_ms),0) FROM sessao"),
                "recomposto=" + recompostoCegoTotal() + " coluna="
                        + um("SELECT IFNULL(SUM(tempo_cego_ms),0) FROM sessao"));

        String idEmendada = umTexto("SELECT id_local FROM sessao WHERE codigo_tag='MESA01'");
        long saidaRetractada = instantesDe("MESA01", "SALAO", "SAIDA", 1);
        long reafirmacao = instantesDe("MESA01", "SALAO", "ENTRADA", 2);
        long buraco = buracoDeEmendaSql(umTexto("SELECT id FROM sessao WHERE id_local="
                + EsquemaBanco.texto(idEmendada)));
        verificar("o buraco que a emenda abriu e o que as decisoes gravadas declaram",
                reafirmacao - saidaRetractada == buraco && buraco > 0L, "saidas e reafirmacoes="
                        + (saidaRetractada - T0) / S + "s -> " + (reafirmacao - T0) / S + "s, buraco="
                        + buraco / S + "s");
        long emendaNaMemoria = 0L;
        long emendaNoArquivo = 0L;
        long cegoDasEmendasNoArquivo = um("SELECT IFNULL(SUM(tempo_cego_ms),0) FROM sessao");
        List<Executor.Fila> todasAsVisitas = exec.consultar("SELECT id_local FROM sessao ORDER BY id");
        for (int i = 0; i < todasAsVisitas.size(); i++) {
            Sessao visita = recomposer.sessaoPorIdLocal(todasAsVisitas.get(i).texto(0), fimDoTurno);
            if (visita == null) {
                continue;
            }
            emendaNaMemoria += visita.tempoEmendaCegoMs();
            emendaNoArquivo += buracoDeEmendaSql(umTexto("SELECT id FROM sessao WHERE id_local="
                    + EsquemaBanco.texto(visita.idLocal())));
        }
        verificar("regra D6: o buraco de emenda que a memoria carrega e o que as transicoes declaram",
                emendaNaMemoria == emendaNoArquivo, "memoria=" + emendaNaMemoria / S + "s, arquivo="
                        + emendaNoArquivo / S + "s");
        verificar("regra D6: o buraco de emenda mora dentro do tempo cego, nao fora dele",
                emendaNoArquivo <= cegoDasEmendasNoArquivo, "emenda=" + emendaNoArquivo / S + "s de "
                        + cegoDasEmendasNoArquivo / S + "s cegos");
        nota("d", "cada visita pode ser relida do arquivo: o que a tela mostrou e o que o banco guarda,"
                + " inclusive o quanto do tempo foi observado e o quanto foi buraco de sinal");
        nota("m", "a emenda de " + idEmendada + " deixou " + buraco / S + " s entre a saida que a maquina"
                + " retractou (" + (saidaRetractada - T0) / S + "s) e a reafirmacao"
                + " (" + (reafirmacao - T0) / S + "s). Esses segundos nao viram termo de zona nem sumiram:"
                + " a regra D6 (docs/00, secao 13.21, 29/11/2026) os cobra como tempo cego da visita, no"
                + " caminho ao vivo e no replay, e a tela de sintonia os mostra separados do buraco de sinal");
    }

    // ------------------------------------------------------------------ 5

    private static void auditoriaDeInstante() {
        long instante = T0 + 5 * MIN;
        List<Sessao> noInstante = recomposer.sessoesAbertasEm(instante);
        Set<String> idsRecompostos = new LinkedHashSet<String>();
        for (int i = 0; i < noInstante.size(); i++) {
            idsRecompostos.add(noInstante.get(i).idLocal());
        }
        Set<String> idsDoArquivo = novos(exec.consultar("SELECT id_local FROM sessao WHERE entrada_em <="
                + instante + " AND (saida_em IS NULL OR saida_em > " + instante + ")"
                + " AND estado <> 'INVALIDA'"));
        verificar("o instante escolhido tinha visitas abertas", !noInstante.isEmpty(),
                "noInstante=" + noInstante.size());
        verificar("a auditoria de instante devolve as mesmas mesas da consulta SQL",
                idsRecompostos.equals(idsDoArquivo), "recomposto=" + idsRecompostos + " sql=" + idsDoArquivo);

        int estadoErrado = 0;
        int duracaoErrada = 0;
        for (int i = 0; i < noInstante.size(); i++) {
            Sessao s = noInstante.get(i);
            String esperado = estadoNoInstanteSQL(s, instante);
            if (!esperado.equals(s.estado().name())) {
                estadoErrado++;
                System.out.println("    [desvio] " + s.idLocal() + ": estado recomposto="
                        + s.estado().name() + " esperado pelos fatos=" + esperado);
            }
            long duracaoEsperada = instante - s.entradaEm();
            if (s.duracaoMs(instante) != duracaoEsperada) {
                duracaoErrada++;
            }
        }
        verificar("o estado de cada mesa no instante bate com as transicoes gravadas", estadoErrado == 0,
                estadoErrado + " divergente(s)");
        verificar("a duracao no instante e saida menos entrada, para toda visita aberta",
                duracaoErrada == 0, duracaoErrada + " divergente(s)");
        nota("e", "da para responder o que estava acontecendo as "
                + FormatadorTempo.diaLocal(instante, 0) + " "
                + FormatadorTempo.rotuloDeMinuto(FormatadorTempo.minutoDoDia(instante, 0))
                + " sem depender da memoria de ninguem: " + noInstante.size() + " mesa(s)");
    }

    // ------------------------------------------------------------------ 6

    private static void reinicioDoApp() {
        List<Sessao> antes = new ArrayList<Sessao>();
        antes.addAll(motor.abertas());
        Map<String, Sessao> porIdAntes = new HashMap<String, Sessao>();
        for (int i = 0; i < antes.size(); i++) {
            porIdAntes.put(antes.get(i).idLocal(), antes.get(i));
        }

        long trechosAntes = um("SELECT COUNT(*) FROM segmento");
        MotorResidencia reaberto = recomposer.motorRecomposto(fimDoTurno, projetor);
        List<Sessao> depois = reaberto.abertas();
        verificar("o app reaberto carrega as mesmas visitas abertas", depois.size() == antes.size(),
                "antes=" + antes.size() + " depois=" + depois.size());

        // O reinicio nao pode contar o mesmo trecho duas vezes: quem adota uma
        // visita do arquivo tem de saber que os segmentos dela ja estao la.
        // Achado E4, medido no aparelho; provado aqui porque a mesa usa o mesmo
        // projector e o mesmo recomposer.
        verificar("reabrir o app nao re-insere trecho de residencia ja gravado",
                um("SELECT COUNT(*) FROM segmento") == trechosAntes,
                "trechos antes=" + trechosAntes + " depois=" + um("SELECT COUNT(*) FROM segmento"));

        String desvio = "";
        for (int i = 0; i < depois.size(); i++) {
            Sessao nova = depois.get(i);
            Sessao velha = porIdAntes.get(nova.idLocal());
            if (velha == null) {
                desvio += nova.idLocal() + " nao estava aberta antes; ";
                continue;
            }
            desvio += igual("estado de " + nova.idLocal(), nova.estado().name(), velha.estado().name());
            desvio += igual("duracao de " + nova.idLocal(), String.valueOf(nova.duracaoMs(fimDoTurno)),
                    String.valueOf(velha.duracaoMs(fimDoTurno)));
            desvio += igual("tempo cego de " + nova.idLocal(), String.valueOf(nova.tempoCegoMs()),
                    String.valueOf(velha.tempoCegoMs()));
            desvio += igual("avistamento de " + nova.idLocal(),
                    String.valueOf(nova.ultimoAvistamentoEm()),
                    String.valueOf(velha.ultimoAvistamentoEm()));
        }
        verificar("nada mudou de estado, duracao ou buraco ao atravessar o reinicio",
                desvio.length() == 0, desvio);

        Set<String> pelaConsulta = novos(exec.consultar("SELECT id_local FROM v_ocupacao_atual"));
        Set<String> pelaMemoria = new LinkedHashSet<String>();
        for (int i = 0; i < depois.size(); i++) {
            pelaMemoria.add(depois.get(i).idLocal());
        }
        verificar("memoria recomposta, arquivo e consulta pronta dizem as mesmas mesas",
                pelaConsulta.equals(pelaMemoria), "consulta=" + pelaConsulta + " memoria=" + pelaMemoria);

        long visitasAntes = um("SELECT COUNT(*) FROM sessao");
        fortesEm(reaberto, "MESA03", "SALAO", 13 * MIN, 13 * MIN + 8_000L);
        verificar("reafirmar uma visita que ja estava no arquivo nao cria visita nova",
                um("SELECT COUNT(*) FROM sessao") == visitasAntes, "linhas antes=" + visitasAntes
                        + " depois=" + um("SELECT COUNT(*) FROM sessao"));
        Sessao m3 = reaberto.sessaoDaTag("MESA03");
        verificar("a reafirmacao depois do reinicio virou emenda contada na mesma linha", m3 != null
                && um("SELECT contador_emendas FROM sessao WHERE codigo_tag='MESA03'") == 1L,
                "emendas na coluna=" + (m3 == null ? "-"
                        : String.valueOf(m3.contadorEmendas())));
        verificar("o contador recomposto a partir das transicoes bate com a coluna", m3 != null
                && recomposer.sessaoPorIdLocal(m3.idLocal(), fimDoTurno + 14 * MIN).contadorEmendas()
                        == (int) um("SELECT contador_emendas FROM sessao WHERE codigo_tag='MESA03'"), "");

        String maiorNumeroAntes = maiorIdLocalDoArquivo();
        fortesEm(reaberto, "MESA04", "SALAO", 14 * MIN, 14 * MIN + 8_000L);
        Sessao m4 = reaberto.sessaoDaTag("MESA04");
        verificar("a visita nova depois do reinicio nao repetiu um numero de visita ja usado", m4 != null
                && um("SELECT COUNT(*) FROM sessao WHERE id_local=" + EsquemaBanco.texto(m4.idLocal())) == 1L
                && m4.idLocal().compareTo(maiorNumeroAntes) > 0, "novo="
                        + (m4 == null ? "-" : m4.idLocal()) + " maior antigo=" + maiorNumeroAntes);
        verificar("nenhum trecho de residencia ficou escrito duas vezes depois do reinicio",
                um("SELECT COUNT(*) FROM (SELECT sessao_id, inicio_em FROM segmento"
                        + " GROUP BY sessao_id, inicio_em HAVING COUNT(*) > 1)") == 0L,
                "repetidos=" + um("SELECT COUNT(*) FROM (SELECT sessao_id, inicio_em FROM segmento"
                        + " GROUP BY sessao_id, inicio_em HAVING COUNT(*) > 1)"));
        // A excecao e a visita anulada: Sessao.invalidar() marca o estado e nao
        // fecha o termo atual, entao o arquivo dela fica com fim_em vazio de
        // proposito enquanto a banca nao decidir se anulada conta como tempo.
        // Achado declarado, nao corrigido aqui (muda regra de negocio).
        verificar("nenhum trecho segue aberto numa visita fechada que nao foi anulada",
                um("SELECT COUNT(*) FROM segmento g JOIN sessao s ON s.id = g.sessao_id"
                        + " WHERE s.saida_em IS NOT NULL AND g.fim_em IS NULL"
                        + " AND s.estado <> 'INVALIDA'") == 0L,
                "soltos=" + um("SELECT COUNT(*) FROM segmento g JOIN sessao s ON s.id = g.sessao_id"
                        + " WHERE s.saida_em IS NOT NULL AND g.fim_em IS NULL"
                        + " AND s.estado <> 'INVALIDA'"));
        motor = reaberto;
        fimDoTurno = T0 + 15 * MIN;
        inspecionar(fimDoTurno);
        nota("f", "fechar e abrir o app no meio do turno nao inventa cliente novo nem perde o que estava"
                + " na mesa: " + visitasAntes + " visita(s) antes e " + um("SELECT COUNT(*) FROM sessao")
                + " depois, com a mesma conta");
    }

    // ------------------------------------------------------------------ 7

    private static void alertasAposReinicio() {
        long agora = T0 + 40 * MIN;
        List<RegraAlerta> regras = recomposer.carregarRegras();
        AgendaPeriodos agenda = new AgendaPeriodos();
        List<PeriodoOperacao> periodos = recomposer.carregarPeriodos();
        for (int i = 0; i < periodos.size(); i++) {
            agenda.adicionar(periodos.get(i));
        }
        Map<String, Long> tetos = new HashMap<String, Long>();
        List<ZonaConfig> zonas = recomposer.carregarZonas();
        for (int i = 0; i < zonas.size(); i++) {
            tetos.put(zonas.get(i).codigo(), Long.valueOf(zonas.get(i).tetoSessaoMs()));
        }

        AvaliadorAlerta avaliador = new AvaliadorAlerta(regras, agenda, 30 * MIN);
        Inventario inv = recomposer.motorRecomposto(agora, OuvidorDoMotor.NADA).inventarioAtual(agora, null);
        AvaliadorAlerta.Resultado primeiro = avaliador.avaliar(inv, agora, tetos);
        projetor.registrarAlertas(primeiro, agora);
        long linhasDepoisDaPrimeira = um("SELECT COUNT(*) FROM alerta");
        verificar("o aviso do turno nasceu no arquivo", linhasDepoisDaPrimeira >= 1L,
                "disparados=" + primeiro.disparados.size() + " linhas=" + linhasDepoisDaPrimeira);

        ProjetorBanco outroProcesso = new ProjetorBanco(exec);
        outroProcesso.fusoDeInstalacao(TimeZone.getTimeZone("GMT"));
        AvaliadorAlerta avaliadorNovo = new AvaliadorAlerta(recomposer.carregarRegras(), agenda, 30 * MIN);
        AvaliadorAlerta.Resultado repetido = avaliadorNovo.avaliar(
                recomposer.motorRecomposto(agora, OuvidorDoMotor.NADA).inventarioAtual(agora, null), agora,
                tetos);
        outroProcesso.registrarAlertas(repetido, agora);
        verificar("o app reiniciado nao duplica o aviso que ja esta no arquivo",
                um("SELECT COUNT(*) FROM alerta") == linhasDepoisDaPrimeira,
                "linhas=" + um("SELECT COUNT(*) FROM alerta") + " esperado=" + linhasDepoisDaPrimeira
                        + " (processo novo tentou " + repetido.disparados.size() + ")");
        verificar("o processo novo contou os saltos em vez de gravar de novo",
                outroProcesso.totalDeSaltos() >= 1L, "saltos=" + outroProcesso.totalDeSaltos());

        String alvo = repetido.disparados.isEmpty() ? null : repetido.disparados.get(0).identificadorAlvo();
        projetor.reconhecerAlertas(alvo, agora, "balcao");
        List<Alerta> abertos = recomposer.carregarAlertasAbertos();
        int reconhecidos = 0;
        for (int i = 0; i < abertos.size(); i++) {
            if (abertos.get(i).foiReconhecido()) {
                reconhecidos++;
            }
        }
        verificar("o reconhecimento do operador volta do arquivo com quem e quando",
                alvo != null && reconhecidos >= 1, "abertos=" + abertos.size() + " reconhecidos="
                        + reconhecidos);
        verificar("quem reconheceu esta gravado como texto, nao como numero",
                um("SELECT COUNT(*) FROM alerta WHERE reconhecido_por='balcao'") >= 1L, "");

        motor.marcarSaidaManual("MESA03", agora + MIN);
        projetor.registrarAlertas(avaliador.avaliar(
                motor.inventarioAtual(agora + 2 * MIN, null), agora + 2 * MIN, tetos), agora + 2 * MIN);
        verificar("a conta que o operador resolveu sai da listagem mas fica no arquivo",
                recomposer.carregarAlertasAbertos().size() < abertos.size()
                        && um("SELECT COUNT(*) FROM alerta") == linhasDepoisDaPrimeira,
                "abertos agora=" + recomposer.carregarAlertasAbertos().size() + " total de linhas="
                        + um("SELECT COUNT(*) FROM alerta"));
        nota("g", "o alerta que apitou esta no arquivo com a conta que o gerou; reiniciar o app no meio do"
                + " turno nao faz o mesmo aviso apitar duas vezes (" + linhasDepoisDaPrimeira
                + " linha(s) de alerta)");
    }

    // ------------------------------------------------------------------ 8

    private static void limitesDaCasa() {
        Map<String, String> config = recomposer.carregarConfig();
        String[] chaves = { EsquemaBanco.CHAVE_TOLERANCIA_EMENDA_MS,
                EsquemaBanco.CHAVE_AMOSTRAGEM_INVENTARIO_MS, EsquemaBanco.CHAVE_ATRASO_MAXIMO_AMOSTRA_MS,
                EsquemaBanco.CHAVE_EXIGIR_CATALOGO, EsquemaBanco.CHAVE_PERMITIR_SOBREPOSICAO,
                EsquemaBanco.CHAVE_RETENCAO_LEITURAS_DIAS, EsquemaBanco.CHAVE_RETENCAO_AMOSTRAS_DIAS,
                EsquemaBanco.CHAVE_POLITICA_INFERIDO, EsquemaBanco.CHAVE_WIFI_VIZINHOS_LIGADO,
                EsquemaBanco.CHAVE_SOM_ALERTAS_LIGADO, EsquemaBanco.CHAVE_ULTRA_BAHIA,
                EsquemaBanco.CHAVE_FUSO_INSTALACAO };
        String faltando = "";
        for (int i = 0; i < chaves.length; i++) {
            if (config.get(chaves[i]) == null) {
                faltando += chaves[i] + " ";
            }
        }
        verificar("as " + chaves.length + " chaves de ajuste existem no arquivo", faltando.length() == 0,
                "faltam: " + faltando);
        verificar("o chute por inferencia e o radar de vizinhos nascem desligados",
                "0".equals(config.get(EsquemaBanco.CHAVE_POLITICA_INFERIDO))
                        && "0".equals(config.get(EsquemaBanco.CHAVE_WIFI_VIZINHOS_LIGADO)),
                "inferido=" + config.get(EsquemaBanco.CHAVE_POLITICA_INFERIDO) + " wifi="
                        + config.get(EsquemaBanco.CHAVE_WIFI_VIZINHOS_LIGADO));
        verificar("nenhum numero de ajuste vem chutado do programa: a recomposicao concorda com a coluna",
                String.valueOf(recomposer.politicaDeConfig(config).toleranciaEmendaMs())
                        .equals(config.get(EsquemaBanco.CHAVE_TOLERANCIA_EMENDA_MS)),
                "coluna=" + config.get(EsquemaBanco.CHAVE_TOLERANCIA_EMENDA_MS) + " objeto="
                        + recomposer.politicaDeConfig(config).toleranciaEmendaMs());
        nota("h", "o que a loja pode mudar esta em linhas do arquivo e nao solto dentro do programa:"
                + " " + config.size() + " ajuste(s) conferidos");
    }

    // ------------------------------------------------------------------ 9

    private static void guardasDeEscrita() {
        verificar("trecho de visita sem visita e barrado pelo banco", recusou(
                "INSERT INTO segmento (sessao_id, codigo_zona, rotulo_zona, inicio_em) VALUES (999999,"
                        + " 'SALAO', 'Salao', " + (T0 + MIN) + ")"), "recusa: " + ultimaRecusa);
        verificar("etiqueta com nome de pessoa e barrada pelo banco", recusou(
                "INSERT INTO tag (codigo, unidade, codigo_objeto, rotulo, cadastrada_em) VALUES"
                        + " ('NOME01', 'PESSOA', '1', 'Nome de alguem', " + T0 + ")"),
                "recusa: " + ultimaRecusa + " (LGPD no DDL, nao so na tela)");
        verificar("banda de histerese invertida e barrada pelo banco", recusou(
                "INSERT INTO zona (codigo, rotulo, tipo, rssi_entrada, rssi_saida, rssi_piso,"
                        + " votos_entrada, janela_entrada_ms, votos_saida, janela_saida_ms, janela_voto_ms,"
                        + " janela_perda_ms, fechamento_inferido, janela_inferido_ms, teto_sessao_ms,"
                        + " atualizado_em) VALUES ('GUARDA_INVERTIDA', 'Invertida', 'AREA', -90, -70, -95,"
                        + " 3, 6000, 2, 16000, 20000, 45000, 0, 600000, 10800000, " + T0 + ")"),
                "recusa: " + ultimaRecusa);
        verificar("saida antes da entrada e barrada pelo banco", recusou(
                "INSERT INTO sessao (id_local, codigo_tag, codigo_zona, unidade, entrada_em,"
                        + " confianca_entrada, estado, saida_em, created_at, updated_at, dia_local,"
                        + " minuto_entrada) VALUES ('S_GUARDA', 'MESA09', 'SALAO', 'MESA', " + (T0 + MIN)
                        + ", 'ALTA', 'FECHADA', " + T0 + ", " + T0 + ", " + T0 + ", '2026-11-28', 125)"),
                "recusa: " + ultimaRecusa);
        verificar("visita anulada nao entra na media do turno", mediaDoSalaoExcluiInvalidada(),
                "INVALIDA no arquivo=" + um("SELECT COUNT(*) FROM sessao WHERE estado='INVALIDA'")
                        + ", visitas na media=" + umTexto("SELECT visitas FROM v_resumo_turno WHERE"
                                + " codigo_zona='SALAO'"));
        verificar("a mesa que ficou muda aparece na fila de revisao", um("SELECT COUNT(*) FROM v_revisao"
                + " WHERE estado='AGUARDANDO_CONFIRMACAO'") >= 1L, "revisao=" + um("SELECT COUNT(*)"
                        + " FROM v_revisao") + " linha(s)");
        nota("i", "as guardas que a gente escreve no esquema valem para o que o proprio app escreve, nao"
                + " so para o teste enfiado na mao: entrada errada nao vira numero de relatorio");
    }

    // ------------------------------------------------------------------ 10

    private static void retencaoEPurga() {
        long diasLeituras = Long.parseLong(recomposer.carregarConfig()
                .get(EsquemaBanco.CHAVE_RETENCAO_LEITURAS_DIAS));
        long diasJanelas = Long.parseLong(recomposer.carregarConfig()
                .get(EsquemaBanco.CHAVE_RETENCAO_JANELAS_DIAS));
        long velho = T0 - (diasLeituras + 5) * DIA;
        long janelaVelha = T0 - (diasJanelas + 5) * DIA;
        exec.executar("INSERT INTO leitura (codigo_tag, codigo_zona, leitor, rssi, instante_captura,"
                + " instante_recebimento, tecnologia) VALUES ('VETERANA','SALAO','balcao',-60," + velho
                + "," + velho + ",'BLE')");
        exec.executar("INSERT INTO inventario_amostra (instante, codigo_zona, em_curso, pendentes) VALUES ("
                + velho + ", 'SALAO', 1, 0)");
        // Uma janela fechada e uma aberta com o mesmo comeco: e a dupla que o prazo tem de
        // separar. A fechada ja virou numero para a loja; a aberta e o trecho que continua
        // acontecendo agora, e perde-la tira do projector a unica linha que ele teria para fechar.
        exec.executar("INSERT INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)"
                + " VALUES ('BLUETOOTH', 0, " + janelaVelha + ", " + (janelaVelha + DIA) + ", " + T0 + ")");
        exec.executar("INSERT INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)"
                + " VALUES ('WIFI', 0, " + janelaVelha + ", NULL, " + T0 + ")");
        exec.flush();
        long antesLeituras = um("SELECT COUNT(*) FROM leitura");
        long antesAmostas = um("SELECT COUNT(*) FROM inventario_amostra");
        long antesJanelas = um("SELECT COUNT(*) FROM janela_radio");

        long[] cortou = projetor.purgarVencidas(T0);
        verificar("a purga tirou exatamente o que o arquivo tinha de vencido",
                antesLeituras - um("SELECT COUNT(*) FROM leitura") == cortou[0]
                        && antesAmostas - um("SELECT COUNT(*) FROM inventario_amostra") == cortou[1],
                "leituras cortadas=" + cortou[0] + " amostras cortadas=" + cortou[1]);
        verificar("o que venceu saiu do radio cru", um("SELECT COUNT(*) FROM leitura"
                + " WHERE codigo_tag='VETERANA'") == 0L, "");
        verificar("o que era novo ficou intacto", um("SELECT COUNT(*) FROM leitura") == antesLeituras - 1L,
                "agora=" + um("SELECT COUNT(*) FROM leitura") + " antes=" + antesLeituras);
        verificar("o corte leu os dias da config, nao do programa", cortou[2] == T0 - diasLeituras * DIA,
                "corte=" + cortou[2] + " esperado=" + (T0 - diasLeituras * DIA));
        verificar("a janela vencida saiu e a de hoje ficou",
                antesJanelas - um("SELECT COUNT(*) FROM janela_radio") == cortou[4] && cortou[4] == 1L,
                "janelas cortadas=" + cortou[4] + " restam=" + um("SELECT COUNT(*) FROM janela_radio"));
        verificar("o corte de janelas leu os dias da config, nao do programa",
                cortou[5] == T0 - diasJanelas * DIA,
                "corte=" + cortou[5] + " esperado=" + (T0 - diasJanelas * DIA));
        verificar("a janela ainda aberta sobrevive ao prazo no SQLite de verdade",
                um("SELECT COUNT(*) FROM janela_radio WHERE radio='WIFI' AND fim_em IS NULL") == 1L,
                "abertas=" + um("SELECT COUNT(*) FROM janela_radio WHERE fim_em IS NULL"));
        // A consulta que reabre o historico roda aqui com o SQL que o proprio EsquemaBanco
        // monta: se a clausula mudar de forma, e esta prova que quebra, nao a memoria de quem
        // escreveu o recorte.
        List<Executor.Fila> reabertas = exec.consultar(EsquemaBanco.consultaJanelasRadio(cortou[5]));
        verificar("a reabertura so ve a janela que o arquivo ainda tem", reabertas.size() == 1
                        && "WIFI".equals(reabertas.get(0).texto(1)),
                "linhas=" + reabertas.size());
        nota("j", "o aparelho guarda " + diasLeituras + " dia(s) de radio cru e apaga o resto sozinho,"
                + " sem o numero estar chumbado dentro do programa");
        nota("j", "as janelas de radio tem prazo proprio (" + diasJanelas + " dias) e a reabertura le"
                + " so o que o prazo deixa no arquivo, incluindo a janela em andamento");
    }

    // ------------------------------------------------------------------ 11

    private static void fusos() {
        verificar("a ancora e 28/11/2026 02:00 em Greenwich",
                "2026-11-28".equals(FormatadorTempo.diaLocal(T0, 0))
                        && FormatadorTempo.minutoDoDia(T0, 0) == 120,
                "GMT=" + FormatadorTempo.diaLocal(T0, 0) + " "
                        + FormatadorTempo.minutoDoDia(T0, 0));
        verificar("o mesmo instante e 27/11/2026 23:00 em Sao Paulo",
                "2026-11-27".equals(FormatadorTempo.diaLocal(T0, -180))
                        && FormatadorTempo.minutoDoDia(T0, -180) == 1380,
                "GMT-3=" + FormatadorTempo.diaLocal(T0, -180) + " "
                        + FormatadorTempo.minutoDoDia(T0, -180));
        verificar("as visitas gravadas com o fuso da casa guardaram o dia 28",
                um("SELECT COUNT(*) FROM sessao WHERE dia_local='2026-11-28'") == um("SELECT COUNT(*)"
                        + " FROM sessao"), "dia 28=" + um("SELECT COUNT(*) FROM sessao"
                                + " WHERE dia_local='2026-11-28'") + " de " + um("SELECT COUNT(*)"
                                        + " FROM sessao"));

        int abertasAntes = recomposer.sessoesAbertasEm(T0 + 5 * MIN).size();
        String gravadoAntes = umTexto("SELECT dia_local || ' ' || minuto_entrada || ' ' "
                + "|| IFNULL(motivo_saida,'-') FROM sessao WHERE codigo_tag='MESA02'");
        TimeZone maquina = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"));
            String gravadoDepois = umTexto("SELECT dia_local || ' ' || minuto_entrada || ' ' "
                    + "|| IFNULL(motivo_saida,'-') FROM sessao WHERE codigo_tag='MESA02'");
            verificar("mudar o fuso do aparelho nao muda o que ja esta gravado",
                    gravadoAntes.equals(gravadoDepois), "antes=" + gravadoAntes + " depois="
                            + gravadoDepois);
            verificar("a recomposicao nao depende do fuso do aparelho para ler a historia",
                    recomposer.sessoesAbertasEm(T0 + 5 * MIN).size() == abertasAntes,
                    "abertas no instante=" + abertasAntes);

            TimeZone.setDefault(TimeZone.getTimeZone("GMT"));
            verificar("com o fuso do arquivo restaurado, o mesmo instante vira a mesma data",
                    "2026-11-28".equals(FormatadorTempo.diaLocal(T0)),
                    "GMT=" + FormatadorTempo.diaLocal(T0));

            TimeZone.setDefault(maquina);
            int deslocamentoDaMaquina = maquina.getOffset(T0) / 60_000;
            ProjetorBanco semFuso = new ProjetorBanco(exec);
            Sessao solta = new Sessao("SFUSO", "MESA02", "SALAO", UnidadeSessao.MESA, "02", T0,
                    Confianca.ALTA, "gravada sem ler a chave de fuso");
            semFuso.sessaoAberta(solta, null);
            String diaSemChave = umTexto("SELECT dia_local FROM sessao WHERE id_local='SFUSO'");
            String diaDaMaquina = FormatadorTempo.diaLocal(T0, deslocamentoDaMaquina);
            verificar("quem escreve sem a chave de fuso grava o dia do relogio da maquina",
                    diaSemChave.equals(diaDaMaquina), "sem a chave=" + diaSemChave + " (maquina "
                            + maquina.getID() + ", offset " + deslocamentoDaMaquina + " min)");
            verificar("e por isso a data gravada pode trocar de dia se a chave for ignorada",
                    deslocamentoDaMaquina == 0 || !"2026-11-28".equals(diaSemChave),
                    "com a chave=2026-11-28, sem a chave=" + diaSemChave
                            + " (limitacao declarada na decisao 4 do EsquemaBanco)");
        } finally {
            TimeZone.setDefault(maquina);
            exec.executar("DELETE FROM sessao WHERE id_local='SFUSO'");
            exec.flush();
        }
        nota("k", "a data que esta no arquivo nao mudou quando o relogio da maquina mudou de ideia;"
                + " o que protege a historia e a chave de fuso gravada, e ela existe desde a primeira"
                + " abertura (limitacao: um build novo que esqueca de ler a chave volta a opinar)");
    }

    // ------------------------------------------------------------------ 12

    private static void integridade() {
        verificar("o SQLite declara o arquivo integro", "ok".equals(umTexto("PRAGMA integrity_check")),
                umTexto("PRAGMA integrity_check"));
        verificar("nenhum trecho de visita ficou sem dono", um("SELECT COUNT(*) FROM segmento g"
                + " LEFT JOIN sessao s ON s.id = g.sessao_id WHERE s.id IS NULL") == 0L, "");
        verificar("nenhuma decisao de radio aponta para visita apagada", um("SELECT COUNT(*) FROM"
                + " transicao t LEFT JOIN sessao s ON s.id = t.sessao_id"
                + " WHERE t.sessao_id IS NOT NULL AND s.id IS NULL") == 0L, "");
        verificar("nenhuma visita fechou antes de abrir", um("SELECT COUNT(*) FROM sessao"
                + " WHERE saida_em IS NOT NULL AND saida_em < entrada_em") == 0L, "");
        verificar("nenhuma visita aparece com tempo observado negativo", um("SELECT COUNT(*)"
                + " FROM v_arquivo_sessoes WHERE duracao_observada_ms < 0") == 0L, "");
        verificar("a decisao sem visita fica guardada como prova solta",
                recomposer.transicoesAvulsas().size() == um("SELECT COUNT(*) FROM transicao"
                        + " WHERE sessao_id IS NULL"), "avulsas=" + recomposer.transicoesAvulsas().size()
                        + " linhas=" + um("SELECT COUNT(*) FROM transicao WHERE sessao_id IS NULL"));
        Transicao solta = null;
        for (Transicao t : recomposer.transicoesAvulsas()) {
            if ("MUDA01@SALAO".equals(t.chaveSerie())) {
                solta = t;
            }
        }
        verificar("a coluna de sinal anulavel volta do arquivo como ausencia, nao como zero dBm",
                solta != null && solta.rssiUltimo() == null,
                "de volta=" + (solta == null ? "a linha nao voltou" : String.valueOf(solta.rssiUltimo())));

        Sessao deTeste = new Sessao("SCASCATA", "MESA09", "SALAO", UnidadeSessao.MESA, "09", T0 + 20 * MIN,
                Confianca.ALTA, "visita para o teste de cascata");
        deTeste.mudarParaZona("SALAO", "Salao", T0 + 20 * MIN);
        deTeste.mudarParaZona("BUFFET", "Buffet", T0 + 21 * MIN);
        projetor.sessaoAberta(deTeste, null);
        projetor.sessaoFechada(deTeste, null);
        long rowid = deTeste.idPersistida().longValue();
        verificar("a visita de teste entrou com seus dois trechos", um("SELECT COUNT(*) FROM segmento"
                + " WHERE sessao_id = " + rowid) == 2L, "trechos=" + um("SELECT COUNT(*) FROM segmento"
                        + " WHERE sessao_id = " + rowid));
        exec.executar("DELETE FROM sessao WHERE id = " + rowid);
        exec.flush();
        verificar("apagar a visita leva os trechos junto (CASCADE), sem resto solto",
                um("SELECT COUNT(*) FROM segmento WHERE sessao_id = " + rowid) == 0L, "");
        nota("l", "o arquivo se desmonta sem deixar poeira: some a visita, somem os trechos dela, e a"
                + " prova de radio continua onde estava");
    }

    // ------------------------------------------------------------------ 13

    /**
     * Cenarios compostos de emenda, do jeito que a mesa realmente faz: duas
     * emendas na mesma visita, a segunda vinda de OUTRA area, um ponto visto
     * enquanto a visita estava fechada, e uma reafirmacao sem saida nenhuma no
     * meio. Os numeros vem da regra do dominio (Sessao.contarBuracoDeEmenda,
     * docs/00 secao 13.21) e sao cobrados por tres caminhos: a memoria do motor,
     * a recomposicao do arquivo e o SQL que so le as decisoes gravadas.
     */
    private static void emendaComposta() {
        long a = 20 * MIN;
        long b = 40 * MIN;
        long fim = T0 + 55 * MIN;

        ZonaConfig varanda = ZonaConfig.padraoRecinto("VARANDA", "Varanda");
        projetor.criarZona(varanda, T0);
        CatalogoTags novas = new CatalogoTags();
        novas.registrar("MESA09", UnidadeSessao.MESA, "09", "Mesa 09");
        novas.registrar("MESA10", UnidadeSessao.MESA, "10", "Mesa 10");
        projetor.criarCatalogo(novas, T0);
        verificar("uma segunda area e duas etiquetas novas entram no arquivo sem tocar no esquema",
                um("SELECT COUNT(*) FROM zona WHERE codigo='VARANDA' AND tipo='AREA'") == 1L
                        && um("SELECT COUNT(*) FROM tag WHERE codigo IN ('MESA09','MESA10')") == 2L,
                "zonas=" + um("SELECT COUNT(*) FROM zona") + " tags=" + um("SELECT COUNT(*) FROM tag"));

        MotorResidencia composto = recomposer.motorRecomposto(fimDoTurno, projetor);
        composto.adicionarZona(varanda);

        // MESA09: entra, sai, e reafirmada 36 s depois na mesma area. No meio da
        // janela de emenda o buffet aparece e desaparece com a visita fechada.
        fortesEm(composto, "MESA09", "SALAO", a, a + 30_000L);
        fracasEm(composto, "MESA09", "SALAO", a + 32_000L, a + 46_000L);
        fortesEm(composto, "MESA09", "BUFFET", a + 48_000L, a + 52_000L);
        fracasEm(composto, "MESA09", "BUFFET", a + 54_000L, a + 66_000L);
        fortesEm(composto, "MESA09", "SALAO", a + 66_000L, a + 76_000L);
        Sessao nove = composto.sessaoDaTag("MESA09");
        String idNove = nove.idLocal();
        fracasEm(composto, "MESA09", "SALAO", a + 78_000L, a + 92_000L);
        // Sai do salao e volta pela varanda: area diferente, mesma visita.
        fortesEm(composto, "MESA09", "VARANDA", a + 96_000L, a + 106_000L);
        fracasEm(composto, "MESA09", "VARANDA", a + 108_000L, a + 122_000L);

        verificar("as duas emendas de MESA09 ficaram na mesma linha de visita",
                um("SELECT COUNT(*) FROM sessao WHERE codigo_tag='MESA09'") == 1L
                        && um("SELECT contador_emendas FROM sessao WHERE codigo_tag='MESA09'") == 2L,
                "emendas=" + nove.contadorEmendas());
        verificar("regra D6: o buraco de MESA09 e a soma dos dois trechos retractados (36 s + 20 s)",
                56_000L == nove.tempoEmendaCegoMs() && 56_000L == nove.tempoCegoMs(),
                "emenda=" + nove.tempoEmendaCegoMs() / S + "s cego=" + nove.tempoCegoMs() / S + "s");
        verificar("equacao 4.5 de MESA09: T_res = termos (50 s) + buraco de emenda (56 s)",
                106_000L == nove.duracaoMs(fim) && 50_000L == nove.somaSegmentosMs(fim)
                        && nove.duracaoMs(fim) - nove.somaSegmentosMs(fim) == nove.tempoEmendaCegoMs(),
                "T_res=" + nove.duracaoMs(fim) / S + "s termos=" + nove.somaSegmentosMs(fim) / S + "s");
        verificar("o ponto visto com a visita fechada virou prova solta, nao conta de visita",
                um("SELECT COUNT(*) FROM transicao WHERE codigo_tag='MESA09' AND codigo_zona='BUFFET'") >= 2L
                        && um("SELECT COUNT(*) FROM transicao WHERE codigo_tag='MESA09'"
                                + " AND codigo_zona='BUFFET' AND sessao_id IS NOT NULL") == 0L,
                "solta=" + um("SELECT COUNT(*) FROM transicao WHERE codigo_tag='MESA09'"
                        + " AND codigo_zona='BUFFET' AND sessao_id IS NULL"));

        Executor.Fila linhaNove = exec.consultar("SELECT id_local, codigo_tag, codigo_zona, unidade,"
                + " codigo_objeto, entrada_em, estado, saida_em, confianca_saida, motivo_saida,"
                + " tempo_cego_ms, contador_emendas, ultimo_avistamento_em, observacao, dia_local,"
                + " minuto_entrada FROM sessao WHERE codigo_tag='MESA09'").get(0);
        Sessao voltaNove = recomposer.sessaoPorIdLocal(idNove, fim);
        String desvioNove = igual("estado de MESA09", voltaNove.estado().name(), linhaNove.texto(6))
                + igual("saida de MESA09", String.valueOf(voltaNove.saidaEm()), linhaNove.texto(7))
                + igual("tempo cego de MESA09", String.valueOf(voltaNove.tempoCegoMs()),
                        linhaNove.texto(10))
                + igual("emendas de MESA09", String.valueOf(voltaNove.contadorEmendas()),
                        linhaNove.texto(11))
                + igual("buraco de emenda recomposto", String.valueOf(voltaNove.tempoEmendaCegoMs()),
                        String.valueOf(nove.tempoEmendaCegoMs()))
                + igual("duracao recomposta", String.valueOf(voltaNove.duracaoMs(fim)),
                        String.valueOf(nove.duracaoMs(fim)))
                + igual("termos recompostos", String.valueOf(voltaNove.somaSegmentosMs(fim)),
                        String.valueOf(nove.somaSegmentosMs(fim)));
        verificar("MESA09 volta do arquivo com a mesma conta da memoria, inclusive o buraco",
                desvioNove.length() == 0, desvioNove);
        verificar("o replay abre tres termos para MESA09: salao, salao reafirmado, varanda",
                voltaNove.segmentos().size() == 3
                        && "SALAO".equals(voltaNove.segmentos().get(1).codigoZona())
                        && "VARANDA".equals(voltaNove.segmentos().get(2).codigoZona()),
                "termos=" + voltaNove.segmentos());
        long sqlNove = buracoDeEmendaSql(umTexto("SELECT id FROM sessao WHERE codigo_tag='MESA09'"));
        verificar("regra D6 no SQL: o buraco que as decisoes gravadas de MESA09 declaram e o da memoria",
                56_000L == sqlNove, "sql=" + sqlNove / S + "s");
        verificar("equacao 4.5 de MESA09 confere pelo caminho do arquivo",
                residuoDaConta(voltaNove, linhaNove).length() == 0, residuoDaConta(voltaNove, linhaNove));
        verificar("a consulta pronta conta MESA09 com o buraco fora do tempo observado",
                um("SELECT duracao_observada_ms FROM v_arquivo_sessoes WHERE codigo_tag='MESA09'") == 50_000L
                        && um("SELECT IFNULL(SUM(duracao_ms),0) FROM v_segmentos WHERE id_local="
                                + EsquemaBanco.texto(idNove)) == 50_000L,
                "observada=" + um("SELECT duracao_observada_ms FROM v_arquivo_sessoes"
                        + " WHERE codigo_tag='MESA09'") / S + "s");

        // MESA10: a varanda afirma a mesa com a visita ja aberta (emenda sem saida
        // nenhuma antes) e depois o radio emudece de verdade.
        fortesEm(composto, "MESA10", "SALAO", b, b + 30_000L);
        fortesEm(composto, "MESA10", "VARANDA", b + 32_000L, b + 42_000L);
        Sessao dez = composto.sessaoDaTag("MESA10");
        silencioEm(composto, b + 44_000L, b + 120_000L);
        fortesEm(composto, "MESA10", "VARANDA", b + 124_000L, b + 134_000L);
        fracasEm(composto, "MESA10", "VARANDA", b + 136_000L, b + 150_000L);
        verificar("MESA10 tem uma emenda contada e nenhum buraco cobrado",
                dez != null && dez.contadorEmendas() == 1 && dez.tempoEmendaCegoMs() == 0L,
                "emendas=" + (dez == null ? "-" : String.valueOf(dez.contadorEmendas()))
                        + " buraco=" + (dez == null ? "-"
                                : String.valueOf(dez.tempoEmendaCegoMs() / S)) + "s");
        verificar("o silencio de MESA10 e cobrado como buraco de sinal, nao de emenda",
                dez != null && dez.tempoCegoMs() == 94_000L
                        && dez.tempoEmendaCegoMs() < dez.tempoCegoMs(),
                "cego=" + (dez == null ? "-" : String.valueOf(dez.tempoCegoMs() / S)) + "s");
        Executor.Fila linhaDez = exec.consultar("SELECT id_local, codigo_tag, codigo_zona, unidade,"
                + " codigo_objeto, entrada_em, estado, saida_em, confianca_saida, motivo_saida,"
                + " tempo_cego_ms, contador_emendas, ultimo_avistamento_em, observacao, dia_local,"
                + " minuto_entrada FROM sessao WHERE codigo_tag='MESA10'").get(0);
        Sessao voltaDez = recomposer.sessaoPorIdLocal(linhaDez.texto(0), fim);
        verificar("o replay de MESA10 cobra o buraco de sinal e nenhuma emenda",
                voltaDez.tempoCegoMs() == 94_000L && voltaDez.tempoEmendaCegoMs() == 0L
                        && voltaDez.contadorEmendas() == 1
                        && residuoDaConta(voltaDez, linhaDez).length() == 0,
                "cego=" + voltaDez.tempoCegoMs() / S + "s emenda=" + voltaDez.tempoEmendaCegoMs() / S
                        + "s emendas=" + voltaDez.contadorEmendas() + " "
                        + residuoDaConta(voltaDez, linhaDez));
        long sqlDez = buracoDeEmendaSql(umTexto("SELECT id FROM sessao WHERE codigo_tag='MESA10'"));
        verificar("buraco de emenda e buraco de sinal sao contas separadas na mesma visita",
                um("SELECT duracao_ms - duracao_observada_ms FROM v_arquivo_sessoes"
                        + " WHERE codigo_tag='MESA10'") == 94_000L && sqlDez == 0L,
                "coluna=" + linhaDez.texto(10) + " sql=" + sqlDez / S + "s");

        verificar("as visitas novas nao sujam o arquivo: nenhum trecho ou decisao sem dono",
                um("SELECT COUNT(*) FROM segmento g LEFT JOIN sessao s ON s.id = g.sessao_id"
                        + " WHERE s.id IS NULL") == 0L
                        && um("SELECT COUNT(*) FROM transicao t LEFT JOIN sessao s"
                                + " ON s.id = t.sessao_id WHERE t.sessao_id IS NOT NULL"
                                + " AND s.id IS NULL") == 0L
                        && um("SELECT COUNT(*) FROM sessao WHERE saida_em IS NOT NULL"
                                + " AND saida_em < entrada_em") == 0L
                        && um("SELECT COUNT(*) FROM v_arquivo_sessoes WHERE duracao_observada_ms < 0")
                                == 0L,
                "segmentos orfaos=" + um("SELECT COUNT(*) FROM segmento g LEFT JOIN sessao s"
                        + " ON s.id = g.sessao_id WHERE s.id IS NULL"));

        nota("n", "a visita com duas emendas (MESA09) e a visita com reafirmacao sem saida e perda real"
                + " (MESA10) voltam do arquivo com a mesma conta da memoria: 56 s de buraco de emenda na"
                + " primeira, 94 s de buraco de sinal e 0 s de emenda na segunda");
    }

    // ------------------------------------------------------------------ cenario, em amostras

    // ------------------------------------------------------------------ 14

    /**
     * O achado E4 da bancada de aparelho, provado sem aparelho.
     *
     * Reabrir o app e fechar uma visita que voltou do arquivo tem de fechar a
     * linha que ja estava la. O que acontecia: o projector da reabertura, que e
     * outro objeto com a memoria de trechos vazia, nao sabia quantos trechos
     * aquela visita ja tinha escrito e, na saida, reinseria o restaurado agora
     * fechado, deixando o original em `fim_em IS NULL` para sempre. Na loja e a
     * mesma pessoa contada duas vezes no relatorio de trechos, com uma mesa que
     * nunca parece sair do salao.
     *
     * A secao 6 nao cobre isto: la o projector ainda e o mesmo objeto da abertura
     * anterior. Aqui nasce um novo, que e o que um reinicio de verdade cria.
     */
    private static void saidaDeRestaurada() {
        ProjetorBanco reabertura = new ProjetorBanco(exec);
        reabertura.fusoDeInstalacao(recomposer.fusoDeInstalacao(recomposer.carregarConfig()));
        long visitasAntes = um("SELECT COUNT(*) FROM sessao");
        long trechosAntes = um("SELECT COUNT(*) FROM segmento");
        MotorResidencia reaberto = recomposer.motorRecomposto(T0 + 6 * HORA, reabertura);
        List<Sessao> abertas = reaberto.abertas();
        verificar("reabrir com projector novo nao escreve visita nem trecho so por abrir",
                um("SELECT COUNT(*) FROM sessao") == visitasAntes
                        && um("SELECT COUNT(*) FROM segmento") == trechosAntes,
                "visitas=" + um("SELECT COUNT(*) FROM sessao") + "/" + visitasAntes + " trechos="
                        + um("SELECT COUNT(*) FROM segmento") + "/" + trechosAntes);

        String desvio = "";
        for (int i = 0; i < abertas.size(); i++) {
            Sessao volta = abertas.get(i);
            String qual = EsquemaBanco.texto(volta.idLocal());
            String deOnde = " FROM segmento g JOIN sessao s ON s.id = g.sessao_id WHERE s.id_local = " + qual;
            long trechosDela = um("SELECT COUNT(*)" + deOnde);
            reaberto.marcarSaidaManual(volta.codigoTag(), T0 + 6 * HORA);
            if (um("SELECT COUNT(*)" + deOnde) != trechosDela) {
                desvio += volta.codigoTag() + " ganhou trecho so por fechar ("
                        + um("SELECT COUNT(*)" + deOnde) + " contra " + trechosDela + "); ";
            }
            if (um("SELECT COUNT(*)" + deOnde + " AND g.fim_em IS NULL") != 0L) {
                desvio += volta.codigoTag() + " deixou trecho aberto no arquivo; ";
            }
            if (um("SELECT COUNT(*) FROM sessao WHERE id_local = " + qual
                    + " AND saida_em IS NOT NULL") != 1L) {
                desvio += volta.codigoTag() + " nao fechou a linha original; ";
            }
        }
        verificar("a saida de uma visita vinda do arquivo fecha a linha que ja estava la, sem duplicar trecho",
                desvio.length() == 0, desvio);
        nota("o", "apertar SAIDA numa visita que voltou do arquivo fecha aquela visita: " + abertas.size()
                + " estava(m) aberta(s) na reabertura, "
                + um("SELECT COUNT(*) FROM sessao WHERE saida_em IS NULL")
                + " continuam abertas e nenhum trecho de residencia foi escrito duas vezes");
    }

    // ------------------------------------------------------------------ 15

    /**
     * A subida da v3 num arquivo que ja tem historia: a v2 deixava duas janelas abertas
     * do mesmo radio nascendo; o saneamento fecha a mais antiga no instante em que a
     * seguinte comecou, a trava unica parcial nasce depois e passa a recusar a proxima
     * duplicata. A subida roda pelo proprio codigo de producao (SubidaDeEsquema.ordensPara),
     * com o sqlite3 de verdade atras do Executor.
     */
    private static void subidaDaTrava() {
        exec.executar("DROP INDEX idx_janela_radio_aberta");
        long fechadaEm = T0 + MIN;
        long fimDaFechada = T0 + 2 * MIN;
        long primeiraAberta = T0 + 3 * MIN;
        long segundaAberta = T0 + 4 * MIN;
        long terceiraAberta = T0 + 5 * MIN;
        exec.executar("INSERT INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)"
                + " VALUES ('BLUETOOTH', 1, " + fechadaEm + ", " + fimDaFechada + ", " + T0 + ")");
        exec.executar("INSERT INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)"
                + " VALUES ('BLUETOOTH', 0, " + primeiraAberta + ", NULL, " + T0 + ")");
        exec.executar("INSERT INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)"
                + " VALUES ('BLUETOOTH', 1, " + segundaAberta + ", NULL, " + T0 + ")");
        exec.executar("INSERT INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)"
                + " VALUES ('BLUETOOTH', 0, " + terceiraAberta + ", NULL, " + T0 + ")");
        exec.flush();
        long linhasAntes = um("SELECT COUNT(*) FROM janela_radio");

        String[] subida = SubidaDeEsquema.ordensPara(2, 3);
        for (int i = 0; i < subida.length; i++) {
            exec.executar(subida[i]);
        }
        exec.flush();

        verificar("a subida da v3 nao perdeu linha nenhuma",
                um("SELECT COUNT(*) FROM janela_radio") == linhasAntes,
                "antes=" + linhasAntes + " depois=" + um("SELECT COUNT(*) FROM janela_radio"));
        verificar("sobrou uma janela aberta por radio depois da subida",
                um("SELECT COUNT(*) FROM janela_radio WHERE radio='BLUETOOTH'"
                        + " AND fim_em IS NULL") == 1L
                        && um("SELECT COUNT(*) FROM janela_radio WHERE fim_em IS NULL") == 2L,
                "abertas=" + um("SELECT COUNT(*) FROM janela_radio WHERE fim_em IS NULL"));
        verificar("o saneamento fechou a duplicata no instante em que a seguinte comecou",
                um("SELECT fim_em FROM janela_radio WHERE radio='BLUETOOTH' AND inicio_em="
                        + primeiraAberta) == segundaAberta
                        && um("SELECT fim_em FROM janela_radio WHERE radio='BLUETOOTH' AND inicio_em="
                                + segundaAberta) == terceiraAberta,
                "fim da 1a=" + umTexto("SELECT fim_em FROM janela_radio WHERE radio='BLUETOOTH'"
                        + " AND inicio_em=" + primeiraAberta)
                        + " fim da 2a=" + umTexto("SELECT fim_em FROM janela_radio"
                                + " WHERE radio='BLUETOOTH' AND inicio_em=" + segundaAberta));
        verificar("a janela mais nova do radio continua aberta",
                um("SELECT COUNT(*) FROM janela_radio WHERE radio='BLUETOOTH' AND inicio_em="
                        + terceiraAberta + " AND fim_em IS NULL") == 1L, "");
        verificar("historico fechado nao foi tocado pela subida",
                um("SELECT fim_em FROM janela_radio WHERE radio='BLUETOOTH' AND inicio_em="
                        + fechadaEm) == fimDaFechada,
                "fim=" + umTexto("SELECT fim_em FROM janela_radio WHERE radio='BLUETOOTH'"
                        + " AND inicio_em=" + fechadaEm));
        verificar("a trava unica parcial nasceu no arquivo",
                um("SELECT COUNT(*) FROM sqlite_master WHERE type='index'"
                        + " AND name='idx_janela_radio_aberta'"
                        + " AND upper(sql) LIKE '%WHERE FIM_EM IS NULL%'") == 1L, "");
        verificar("a segunda janela aberta do mesmo radio passou a ser recusada pelo disco",
                recusou("INSERT INTO janela_radio (radio, ligado, inicio_em, fim_em, gravada_em)"
                        + " VALUES ('BLUETOOTH', 1, " + (terceiraAberta + MIN) + ", NULL, " + T0 + ")"),
                "recusa: " + ultimaRecusa);
        long linhasDepois = um("SELECT COUNT(*) FROM janela_radio");
        String[] deNovo = SubidaDeEsquema.ordensPara(2, 3);
        for (int i = 0; i < deNovo.length; i++) {
            exec.executar(deNovo[i]);
        }
        exec.flush();
        verificar("rodar a mesma subida de novo nao muda uma linha",
                um("SELECT COUNT(*) FROM janela_radio") == linhasDepois
                        && um("SELECT COUNT(*) FROM janela_radio WHERE radio='BLUETOOTH'"
                                + " AND fim_em IS NULL") == 1L,
                "linhas=" + um("SELECT COUNT(*) FROM janela_radio"));
        nota("p", "a loja que veio da versao antiga nao perde nada: os trechos de radio que"
                + " estavam abertos demais viram trechos emendados, com o comeco preservado, e o"
                + " proprio arquivo passa a recusar a segunda abertura enquanto a primeira nao"
                + " fechar");
    }

    // ------------------------------------------------------------------ pecas

    private static void fortes(String tag, String zona, long desde, long ate) {
        amostras(tag, zona, FORTE, desde, ate);
    }

    private static void fracas(String tag, String zona, long desde, long ate) {
        amostras(tag, zona, FRACO, desde, ate);
    }

    private static void amostras(String tag, String zona, int rssi, long desde, long ate) {
        for (long d = desde; d <= ate; d += PASSO) {
            motor.registrar(Leitura.ble(tag, zona, rssi, T0 + d, "balcao"));
            motor.inspecionarTempo(T0 + d);
        }
    }

    private static void fortesEm(MotorResidencia m, String tag, String zona, long desde, long ate) {
        for (long d = desde; d <= ate; d += PASSO) {
            m.registrar(Leitura.ble(tag, zona, FORTE, T0 + d, "balcao"));
            m.inspecionarTempo(T0 + d);
        }
    }

    /** Mesma coisa com sinal fraco: a mesa esta la, mas o radio mal a enxerga. */
    private static void fracasEm(MotorResidencia m, String tag, String zona, long desde, long ate) {
        for (long d = desde; d <= ate; d += PASSO) {
            m.registrar(Leitura.ble(tag, zona, FRACO, T0 + d, "balcao"));
            m.inspecionarTempo(T0 + d);
        }
    }

    /** Sobe o relogio desse instante ate aquele sem emitir amostra nenhuma. */
    private static void silencioEm(MotorResidencia m, long desde, long ate) {
        for (long d = desde; d <= ate; d += PASSO) {
            m.inspecionarTempo(T0 + d);
        }
    }

    /** Sobe o relogio sem emitir amostra nenhuma: o caso do beacon que emudeceu. */
    private static void silencioAte(long ate) {
        for (long d = PASSO; d <= ate; d += PASSO) {
            motor.inspecionarTempo(T0 + d);
        }
    }

    private static void inspecionar(long instante) {
        motor.inspecionarTempo(instante);
    }

    /** O instante em que o arquivo registrou a n-esima transicao deste tipo para esta tag e zona. */
    private static long instantesDe(String tag, String zona, String tipo, int n) {
        List<Executor.Fila> linhas = exec.consultar("SELECT instante_fato FROM transicao WHERE codigo_tag="
                + EsquemaBanco.texto(tag) + " AND codigo_zona=" + EsquemaBanco.texto(zona) + " AND tipo="
                + EsquemaBanco.texto(tipo) + " ORDER BY id");
        if (linhas.size() < n) {
            return -1L;
        }
        return Long.parseLong(linhas.get(n - 1).texto(0));
    }

    // ------------------------------------------------------------------ leituras do arquivo

    private static long um(String sql) {
        return exec.primeiroLongo(sql, -1L);
    }

    private static String umTexto(String sql) {
        return exec.primeiroTexto(sql);
    }

    private static Set<String> novos(List<Executor.Fila> linhas) {
        Set<String> ids = new LinkedHashSet<String>();
        for (int i = 0; i < linhas.size(); i++) {
            ids.add(linhas.get(i).texto(0));
        }
        return ids;
    }

    private static ZonaConfig zona(List<ZonaConfig> zonas, String codigo) {
        for (int i = 0; i < zonas.size(); i++) {
            if (codigo.equals(zonas.get(i).codigo())) {
                return zonas.get(i);
            }
        }
        return null;
    }

    private static PeriodoOperacao periodo(List<PeriodoOperacao> periodos, String codigo) {
        for (int i = 0; i < periodos.size(); i++) {
            if (codigo.equals(periodos.get(i).codigo())) {
                return periodos.get(i);
            }
        }
        return null;
    }

    private static String maiorIdLocalDoArquivo() {
        String maior = umTexto("SELECT MAX(id_local) FROM sessao");
        return maior == null ? "S0" : maior;
    }

    /**
     * O que o dominio calcula para o instante, a partir so das transicoes
     * gravadas: se existe perda mais recente que a ultima recuperacao, a mesa
     * estava esperando gente. Escrevido em SQL para ser um caminho separado do
     * Java que se esta conferindo.
     */
    private static String estadoNoInstanteSQL(Sessao s, long instante) {
        Long saida = s.saidaEm() < 0L ? null : Long.valueOf(s.saidaEm());
        if (saida != null && saida.longValue() <= instante) {
            return EstadoSessao.FECHADA.name();
        }
        long perdas = um("SELECT COUNT(*) FROM transicao WHERE sessao_id = " + s.idPersistida()
                + " AND tipo='PERDA' AND instante_fato <= " + instante);
        long recuperacoes = um("SELECT COUNT(*) FROM transicao WHERE sessao_id = " + s.idPersistida()
                + " AND tipo='RECUPERACAO' AND instante_fato <= " + instante);
        return perdas > recuperacoes ? EstadoSessao.AGUARDANDO_CONFIRMACAO.name()
                : EstadoSessao.EM_CURSO.name();
    }

    /** A soma dos buracos de sinal, recalculada visita por visita pela recomposicao. */
    private static long recompostoCegoTotal() {
        List<Executor.Fila> linhas = exec.consultar("SELECT id_local FROM sessao ORDER BY id");
        long total = 0L;
        for (int i = 0; i < linhas.size(); i++) {
            Sessao s = recomposer.sessaoPorIdLocal(linhas.get(i).texto(0), fimDoTurno);
            if (s != null) {
                total += s.tempoCegoMs();
            }
        }
        return total;
    }

    /**
     * A equacao 4.5 em duas metades, ambas lidas do arquivo:
     * - sem emenda, a soma dos termos tem de ser exatamente o T_res;
     * - com emenda, o unico segundo que pode faltar nos termos e o buraco que a
     *   propria maquina declarou entre a saida retractada e a reafirmacao.
     *
     * Regra D6 (docs/00, secao 13.21, fechada em 29/11/2026): esse buraco e tempo cego,
     * nao tempo observado. Ninguem viu a mesa ali. Entao a sobra tem de bater com o
     * buraco que as transicoes gravadas declaram, o dominio tem de carregar o mesmo
     * numero em `tempoEmendaCegoMs`, e ele nao pode passar do tempo cego guardado.
     */
    private static String residuoDaConta(Sessao s, Executor.Fila l) {
        if (s.saidaEm() < 0L || "INVALIDA".equals(l.texto(6))) {
            return "";
        }
        long somaNaMemoria = s.somaSegmentosMs(s.saidaEm());
        long somaNoArquivo = um("SELECT IFNULL(SUM(duracao_ms),0) FROM v_segmentos WHERE id_local="
                + EsquemaBanco.texto(s.idLocal()));
        long residencia = um("SELECT duracao_ms FROM v_arquivo_sessoes WHERE id_local="
                + EsquemaBanco.texto(s.idLocal()));
        if (somaNaMemoria != somaNoArquivo) {
            return "os termos recompostos da memoria nao sao os do arquivo: " + somaNaMemoria + " vs "
                    + somaNoArquivo + "; ";
        }
        long buracoDaEmenda = buracoDeEmendaSql(String.valueOf(s.idPersistida().longValue()));
        long residuo = residencia - somaNoArquivo;
        if (residuo != buracoDaEmenda) {
            return "equacao 4.5 aberta em " + s.idLocal() + ": T_res=" + residencia / S + "s, termos="
                    + somaNoArquivo / S + "s, sobra sem termo=" + residuo / S + "s, buraco declarado de emenda="
                    + buracoDaEmenda / S + "s; ";
        }
        if (s.tempoEmendaCegoMs() != buracoDaEmenda) {
            return "regra D6 aberta em " + s.idLocal() + ": a memoria conta " + s.tempoEmendaCegoMs() / S
                    + " s de buraco de emenda e as transicoes gravadas declaram " + buracoDaEmenda / S + " s; ";
        }
        long cegoDoArquivo = l.longo(10);
        if (s.tempoEmendaCegoMs() > cegoDoArquivo) {
            return "regra D6 aberta em " + s.idLocal() + ": o buraco de emenda de "
                    + s.tempoEmendaCegoMs() / S + " s e maior que o tempo cego guardado, "
                    + cegoDoArquivo / S + " s; ";
        }
        if (buracoDaEmenda > 0L) {
            System.out.println("    [regra D6] " + s.idLocal() + ": faltam " + buracoDaEmenda / S
                    + " s de termos, cobrados como tempo cego da visita (T_res=" + residencia / S
                    + "s, termos=" + somaNoArquivo / S + "s, cego=" + s.tempoCegoMs() / S + "s)");
        }
        return "";
    }

    /**
     * Quantos segundos a maquina mesma declarou de ausencia dentro de uma visita
     * que foi emendada: para cada afirmacao de entrada numa AREA cujo antecedente
     * imediato entre as decisoes de area da visita for uma saida, a distancia entre
     * as duas. Contado em SQL, a partir das decisoes gravadas, sem nenhuma ajuda da
     * memoria do motor. So area: ponto reavistado nao retracta saida nenhuma, entao
     * nao abre buraco de emenda. O par e por antecedente, nao por zona: ao vivo a
     * chave da emenda e a etiqueta, entao quem sai do salao e e visto na varanda
     * emenda a mesma visita, e duas entradas seguidas so emendam uma vez.
     */
    private static long buracoDeEmendaSql(String rowid) {
        String antecedente = "SELECT p.tipo FROM transicao p WHERE p.sessao_id = t.sessao_id"
                + " AND p.tipo IN ('SAIDA','ENTRADA') AND (p.instante_fato < t.instante_fato"
                + " OR (p.instante_fato = t.instante_fato AND p.id < t.id))"
                + " ORDER BY p.instante_fato DESC, p.id DESC LIMIT 1";
        return um("SELECT IFNULL(SUM(t.instante_fato - (SELECT p.instante_fato FROM transicao p"
                + " WHERE p.sessao_id = t.sessao_id AND p.tipo='SAIDA'"
                + " AND (p.instante_fato < t.instante_fato OR (p.instante_fato = t.instante_fato"
                + " AND p.id < t.id)) ORDER BY p.instante_fato DESC, p.id DESC LIMIT 1)), 0)"
                + " FROM transicao t WHERE t.sessao_id = " + rowid + " AND t.tipo='ENTRADA'"
                + " AND (SELECT z.tipo FROM zona z WHERE z.codigo = t.codigo_zona)='AREA'"
                + " AND (" + antecedente + ")='SAIDA'");
    }

    /** Trecho a trecho: o que a memoria reconstitui contra a linha que o arquivo guarda. */
    private static String trechosConferem(Sessao s, Executor.Fila l) {
        List<SegmentoResidencia> naMemoria = s.segmentos();
        // A coluna 0 da fila e `id_local`, que e texto ('S1'); segmento.sessao_id guarda o
        // numero da linha. Pedir uma coisa pela outra da "no such column: S1".
        List<Executor.Fila> noArquivo = exec.consultar("SELECT codigo_zona, inicio_em, fim_em FROM segmento"
                + " WHERE sessao_id = " + s.idPersistida().longValue() + " ORDER BY inicio_em, id");
        if (naMemoria.size() != noArquivo.size()) {
            return "trechos: memoria=" + naMemoria.size() + " arquivo=" + noArquivo.size() + "; ";
        }
        String desvio = "";
        for (int i = 0; i < naMemoria.size(); i++) {
            SegmentoResidencia g = naMemoria.get(i);
            Executor.Fila a = noArquivo.get(i);
            desvio += igual("zona do trecho " + i + " de " + s.idLocal(), g.codigoZona(), a.texto(0));
            desvio += igual("inicio do trecho " + i + " de " + s.idLocal(),
                    String.valueOf(g.inicioEm()), a.texto(1));
            if (g.estaAberto()) {
                if (a.texto(2) != null && Long.parseLong(a.texto(2)) <= fimDoTurno) {
                    desvio += "fim do trecho " + i + " de " + s.idLocal() + "=" + a.texto(2)
                            + " mas a memoria deixou aberto; ";
                }
            } else {
                desvio += igual("fim do trecho " + i + " de " + s.idLocal(),
                        String.valueOf(g.fimEm()), a.texto(2));
            }
        }
        return desvio;
    }

    /**
     * A guarda de escrita que so o banco faz. Nao basta "deu excecao": uma
     * recusa do SQLite por constraint e o que se espera, e um erro de bancada
     * (sqlite3 ausente, flags erradas, SQL mal escrita) tambem estouraria. Por
     * isso a mensagem tem de dizer constraint, e ela sai no detalhe da linha.
     */
    private static String ultimaRecusa = "";

    private static boolean recusou(String sql) {
        try {
            exec.executar(sql);
            exec.flush();
            ultimaRecusa = "o SQLite aceitou a ordem, e nao devia";
            return false;
        } catch (RuntimeException e) {
            ultimaRecusa = String.valueOf(e.getMessage());
            return ultimaRecusa.indexOf("constraint failed") >= 0;
        }
    }

    /**
     * O que a consulta pronta conta como visita contra o que o dominio devolve
     * quando se le o arquivo: a comanda anulada e o chute por inferencia tem de
     * sumir dos dois lados, cada um pelo seu caminho.
     */
    private static boolean mediaDoSalaoExcluiInvalidada() {
        long visitasNaMedia = um("SELECT IFNULL(SUM(visitas),0) FROM v_resumo_turno");
        List<Sessao> fechadas = recomposer.sessoesComEstado(fimDoTurno, false);
        int contaveis = 0;
        for (int i = 0; i < fechadas.size(); i++) {
            if (fechadas.get(i).confiancaSaida() != Confianca.INFERIDA) {
                contaveis++;
            }
        }
        return visitasNaMedia == contaveis && fechadas.size() < um("SELECT COUNT(*) FROM sessao"
                + " WHERE saida_em IS NOT NULL");
    }

    // ------------------------------------------------------------------ comparacoes campo a campo

    private static String igual(String nome, String obtido, String esperado) {
        if (obtido == null ? esperado == null : obtido.equals(esperado)) {
            return "";
        }
        return nome + "=" + String.valueOf(obtido) + " no arquivo=" + String.valueOf(esperado) + "; ";
    }

    private static String nome(Object valor) {
        return valor == null ? null : String.valueOf(valor);
    }

    private static String diff(ZonaConfig a, ZonaConfig b) {
        if (a == null || b == null) {
            return "zona ausente; ";
        }
        String desvio = "";
        desvio += igual("rotulo", a.rotulo(), b.rotulo());
        desvio += igual("tipo", a.tipo(), b.tipo());
        desvio += igual("rssi de entrada", String.valueOf(a.rssiEntrada()),
                String.valueOf(b.rssiEntrada()));
        desvio += igual("rssi de saida", String.valueOf(a.rssiSaida()), String.valueOf(b.rssiSaida()));
        desvio += igual("rssi de piso", String.valueOf(a.rssiPiso()), String.valueOf(b.rssiPiso()));
        desvio += igual("votos de entrada", String.valueOf(a.votosEntrada()),
                String.valueOf(b.votosEntrada()));
        desvio += igual("votos de saida", String.valueOf(a.votosSaida()), String.valueOf(b.votosSaida()));
        desvio += igual("janela de entrada", String.valueOf(a.janelaConfirmacaoEntradaMs()),
                String.valueOf(b.janelaConfirmacaoEntradaMs()));
        desvio += igual("janela de saida", String.valueOf(a.janelaConfirmacaoSaidaMs()),
                String.valueOf(b.janelaConfirmacaoSaidaMs()));
        desvio += igual("janela de voto", String.valueOf(a.janelaVotoMs()),
                String.valueOf(b.janelaVotoMs()));
        desvio += igual("janela de perda", String.valueOf(a.janelaPerdaMs()),
                String.valueOf(b.janelaPerdaMs()));
        desvio += igual("fechamento inferido", String.valueOf(a.fechamentoInferido()),
                String.valueOf(b.fechamentoInferido()));
        desvio += igual("janela do inferido", String.valueOf(a.janelaFechamentoInferidoMs()),
                String.valueOf(b.janelaFechamentoInferidoMs()));
        desvio += igual("teto da visita", String.valueOf(a.tetoSessaoMs()),
                String.valueOf(b.tetoSessaoMs()));
        return desvio;
    }

    private static String diff(PeriodoOperacao a, PeriodoOperacao b) {
        if (a == null || b == null) {
            return "turno ausente; ";
        }
        return igual("rotulo", a.rotulo(), b.rotulo())
                + igual("inicio", String.valueOf(a.minutoInicio()), String.valueOf(b.minutoInicio()))
                + igual("fim", String.valueOf(a.minutoFim()), String.valueOf(b.minutoFim()))
                + igual("limite", String.valueOf(a.limiteResidenciaMs()),
                        String.valueOf(b.limiteResidenciaMs()))
                + igual("zona", a.codigoZona(), b.codigoZona())
                + igual("capacidade", String.valueOf(a.capacidadeDeLugares()),
                        String.valueOf(b.capacidadeDeLugares()))
                + igual("ativo", String.valueOf(a.ativo()), String.valueOf(b.ativo()));
    }

    private static String diff(RegraAlerta a, RegraAlerta b) {
        if (a == null || b == null) {
            return "regra ausente; ";
        }
        return igual("rotulo", a.rotulo(), b.rotulo()) + igual("alvo", a.alvo(), b.alvo())
                + igual("zona", a.codigoZona(), b.codigoZona())
                + igual("nivel", nome(a.nivel()), nome(b.nivel()))
                + igual("limite proprio", String.valueOf(a.limiteOverrideMs()),
                        String.valueOf(b.limiteOverrideMs()))
                + igual("som", String.valueOf(a.som()), String.valueOf(b.som()))
                + igual("vibracao", String.valueOf(a.vibracao()), String.valueOf(b.vibracao()))
                + igual("silencio", String.valueOf(a.silencioAposDisparoMs()),
                        String.valueOf(b.silencioAposDisparoMs()))
                + igual("minimo de visitas", String.valueOf(a.minimoVisitasParaOcupacao()),
                        String.valueOf(b.minimoVisitasParaOcupacao()))
                + igual("ativo", String.valueOf(a.ativo()), String.valueOf(b.ativo()));
    }

    private static String diff(PoliticaSessao a, PoliticaSessao b) {
        if (a == null || b == null) {
            return "politica ausente; ";
        }
        return igual("tolerancia de emenda", String.valueOf(a.toleranciaEmendaMs()),
                String.valueOf(b.toleranciaEmendaMs()))
                + igual("catalogo obrigatorio", String.valueOf(a.abrirSomenteComCatalogo()),
                        String.valueOf(b.abrirSomenteComCatalogo()))
                + igual("sobreposicao", String.valueOf(a.permitirSobreposicao()),
                        String.valueOf(b.permitirSobreposicao()))
                + igual("amostragem", String.valueOf(a.intervaloAmostragemInventarioMs()),
                        String.valueOf(b.intervaloAmostragemInventarioMs()))
                + igual("atraso maximo", String.valueOf(a.atrasoMaximoAceitoDeAmostraMs()),
                        String.valueOf(b.atrasoMaximoAceitoDeAmostraMs()));
    }

    // ------------------------------------------------------------------ saida

    private static void secao(String nome, Runnable corpo) {
        System.out.println("-- " + nome);
        try {
            corpo.run();
        } catch (Throwable t) {
            verificar(nome + " nao estourou no meio", false, t.getClass().getSimpleName() + ": "
                    + t.getMessage());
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
