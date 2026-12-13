// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import br.com.caracore.eco.dominio.AgendaPeriodos;
import br.com.caracore.eco.dominio.Alerta;
import br.com.caracore.eco.dominio.AvaliadorAlerta;
import br.com.caracore.eco.dominio.CatalogoTags;
import br.com.caracore.eco.dominio.Confianca;
import br.com.caracore.eco.dominio.DeduplicadorLeituras;
import br.com.caracore.eco.dominio.EstadoPresenca;
import br.com.caracore.eco.dominio.EstadoSessao;
import br.com.caracore.eco.dominio.EstatisticaResidencia;
import br.com.caracore.eco.dominio.FormatadorTempo;
import br.com.caracore.eco.dominio.Inventario;
import br.com.caracore.eco.dominio.Leitura;
import br.com.caracore.eco.dominio.MotorResidencia;
import br.com.caracore.eco.dominio.OuvidorDoMotor;
import br.com.caracore.eco.dominio.PeriodoOperacao;
import br.com.caracore.eco.dominio.PoliticaSessao;
import br.com.caracore.eco.dominio.RastreadorPresenca;
import br.com.caracore.eco.dominio.RegraAlerta;
import br.com.caracore.eco.dominio.ResumoTurno;
import br.com.caracore.eco.dominio.SegmentoResidencia;
import br.com.caracore.eco.dominio.SerieOcupacao;
import br.com.caracore.eco.dominio.Sessao;
import br.com.caracore.eco.dominio.SintoniaRssi;
import br.com.caracore.eco.dominio.TipoTransicao;
import br.com.caracore.eco.dominio.Transicao;
import br.com.caracore.eco.dominio.UnidadeSessao;
import br.com.caracore.eco.dominio.ZonaConfig;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bancada do CaraCore Eco: roda o motor inteiro em uma maquina, sem Android e
 * sem aparelho, contra trilhas de RSSI sinteticas.
 *
 * Cada caso e uma promessa do projeto escrita como verificacao:
 *
 *  A  oscilacao momentanea de sinal nao marca saida
 *  B  saida real marca, e o instante gravado e o ultimo avistamento forte
 *  C  silencio nao inventa saida: abre pedido de confirmacao humana
 *  D  fechamento por inferencia so existe quando alguem liga, e fica rotulado
 *  E  reaparecimento rapido emenda a visita, nao cria cliente novo
 *  F  quem so atravessa o salao nao vira sessao
 *  G  duplicata de leitura nao vira voto, e amostra fora de ordem chega em ordem
 *  H  a estatistica bate com a teoria: N = vazao x residencia (lei de Little)
 *  I  alerta dispara uma vez por nivel, nao a cada tique
 *  J  a soma dos segmentos por zona e exatamente o tempo de residencia
 *  K  o operador fecha o que o detector nao pôde fechar
 *  L  tag fora do catalogo nao virou ninguem
 *  S  a sintonia recusa uma configuracao em que as duas posicoes tem o mesmo sinal
 *
 * Compilar e rodar (Windows): ferramentas\compilar-e-rodar-bancada.bat
 * Sai com codigo 1 se qualquer promessa falhar; esse codigo e o portao.
 */
public final class ReplayBancada {

    private static final int FORTE = -58;
    private static final int FRACO = -92;

    private static final long S = 1_000L;
    private static final long MIN = 60_000L;

    private static int total;
    private static int falhas;
    private static final List<String> rodape = new ArrayList<String>();

    /** Ancora: hoje as 11:30 no fuso da maquina, dentro do turno de almoco. */
    private static final long BASE = FormatadorTempo.deMinutoDoDia(11 * 60 + 30, System.currentTimeMillis());

    private ReplayBancada() {
    }

    public static void main(String[] args) {
        System.out.println("== CaraCore Eco - bancada de tempo de residencia ==");
        System.out.println("ancora local: " + FormatadorTempo.deInstante(BASE) + " (fuso "
                + java.util.TimeZone.getDefault().getID() + ")");
        System.out.println();

        casoA();
        casoB();
        casoC();
        casoD();
        casoE();
        casoF();
        casoG();
        casoH();
        casoI();
        casoJ();
        casoK();
        casoL();
        casoSintonia();

        System.out.println();
        System.out.println("-- o que a bancada viu, em linguagem de loja --");
        for (String linha : rodape) {
            System.out.println(linha);
        }
        System.out.println();
        System.out.println("verificacoes: " + total + " | falhas: " + falhas);
        System.out.println(falhas == 0 ? "PORTAO VERDE" : "PORTAO VERMELHO");
        System.exit(falhas == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------------ A

    private static void casoA() {
        Banco b = new Banco(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("MESA01", 0, 20_000L);
        b.amostra("MESA01", "SALAO", FRACO, 22_000L);
        b.forte("MESA01", 24_000L, 40_000L);

        verificar("A entrada confirmou com 3+ amostras fortes", b.entradas() == 1, "entradas=" + b.entradas());
        verificar("A oscilacao momentanea nao marcou saida", b.saidas() == 0, "saidas=" + b.saidas());
        verificar("A sessao seguiu aberta depois do buraco de sinal", b.abertas() == 1, "abertas=" + b.abertas());
        verificar("A ameaca de saida foi revertida quando o sinal voltou",
                b.estadoAgora("MESA01") == EstadoPresenca.PRESENTE, "estado=" + b.estadoAgora("MESA01"));
        nota("A", "uma pessoa passando na porta do salao derrubou o sinal por 2 s e o relogio da mesa "
                + "nem piscou: " + b.saidas() + " saidas em " + FormatadorTempo.deMs(b.duracaoAtual("MESA01"))
                + " de visita");
    }

    // ------------------------------------------------------------------ B

    private static void casoB() {
        Banco b = new Banco(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("MESA01", 0, 30_000L);
        for (long t = 32_000L; t <= 48_000L; t += 2_000L) {
            b.amostra("MESA01", "SALAO", FRACO, t);
        }

        verificar("B saida real confirmada", b.saidas() == 1, "saidas=" + b.saidas());
        Transicao saida = b.ultima("MESA01", "SALAO", TipoTransicao.SAIDA);
        verificar("B o instante gravado e o ultimo avistamento forte, nao o da decisao",
                saida != null && saida.instanteFato() == BASE + 30_000L,
                saida == null ? "sem saida" : "fato=+" + (saida.instanteFato() - BASE) / S + "s");
        verificar("B a decisao levou a janela de saida (16 s) para sair",
                saida != null && saida.atrasoConfirmacaoMs() == 16_000L,
                saida == null ? "-" : "atraso=" + saida.atrasoConfirmacaoMs() + "ms");
        verificar("B a confianca da saida foi estreita, nao alta",
                saida != null && saida.confianca() == Confianca.ESTREITA,
                saida == null ? "-" : "confianca=" + saida.confianca());
        Sessao fechada = b.fechada("MESA01");
        verificar("B a residencia gravada e de 30 s", fechada != null
                && fechada.duracaoMs(BASE + 60_000L) == 30_000L,
                fechada == null ? "-" : "duracao=" + fechada.duracaoMs(BASE + 60_000L) / S + "s");
        nota("B", "a mesa saiu as +30s e o app so teve coragem de afirmar as +46s: a conta usa o +30s, "
                + "o +46s fica registrado como atraso de confirmacao");
    }

    // ------------------------------------------------------------------ C

    private static void casoC() {
        Banco b = new Banco(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("MESA01", 0, 20_000L);
        b.silencioAte(70_000L);

        verificar("C o silencio gerou perda de sinal", b.perdas() == 1, "perdas=" + b.perdas());
        verificar("C o silencio NAO gerou saida", b.saidas() == 0, "saidas=" + b.saidas());
        verificar("C a sessao ficou pedindo confirmacao humana",
                b.estadoSessao("MESA01") == EstadoSessao.AGUARDANDO_CONFIRMACAO,
                "estado=" + b.estadoSessao("MESA01"));
        Inventario inv = b.inventario(BASE + 70_000L);
        verificar("C o inventario separa o certo do duvidoso",
                inv.presentes() == 1 && inv.emCurso() == 0 && inv.pendentesDeConfirmacao() == 1,
                "presentes=" + inv.presentes() + " emCurso=" + inv.emCurso() + " pendentes="
                        + inv.pendentesDeConfirmacao());
        nota("C", "o beacon ficou mudo 50 s. O painel mostra 1 mesa e 1 duvida, nao 1 saida: " + inv);
    }

    // ------------------------------------------------------------------ D

    private static void casoD() {
        Banco b = new Banco(ZonaConfig.padraoRecinto("SALAO", "Salao").comFechamentoInferido(true, 600_000L));
        b.forte("MESA01", 0, 20_000L);
        b.silencioAte(700_000L);

        verificar("D com a politica ligada houve fechamento por inferencia", b.saidas() == 1,
                "saidas=" + b.saidas());
        Sessao fechada = b.fechada("MESA01");
        verificar("D o fechamento veio rotulado como chute", fechada != null
                && fechada.confiancaSaida() == Confianca.INFERIDA,
                fechada == null ? "-" : "confianca=" + fechada.confiancaSaida());
        long inicio = BASE;
        long fim = BASE + 1_200_000L;
        ResumoTurno honesto = EstatisticaResidencia.resumo(b.fechadas(), inicio, fim, 60);
        ResumoTurno comChute = EstatisticaResidencia.resumoInclusiveInferidas(b.fechadas(), inicio, fim, 60);
        verificar("D a media do turno exclui o chute por padrao",
                honesto.visitas() == 0 && comChute.visitas() == 1,
                "excluidas=" + honesto.visitas() + " incluidas=" + comChute.visitas());
        verificar("D o resumo devolve quantas visitas foram excluidas", honesto.excluidasInferidas() == 1,
                "excluidasInferidas=" + honesto.excluidasInferidas());
        verificar("D a sessao chutada esta marcada como suspeita",
                fechada != null && fechada.estaSuspeita(fim), fechada == null ? "-" : "suspeita=ok");
        nota("D", "o radio emudeceu as +20s. Com a politica ligada o app chutou que a mesa saiu la e rotulou "
                + "de INFERIDA: " + (fechada == null ? "-" : FormatadorTempo.deMs(fechada.duracaoMs(fim)))
                + " que nao entram na media (" + honesto.visitas() + " visitas contam, "
                + honesto.excluidasInferidas() + " vai para a fila de revisao humana)");
    }

    // ------------------------------------------------------------------ E

    private static void casoE() {
        Banco b = new Banco(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("MESA01", 0, 30_000L);
        for (long t = 32_000L; t <= 46_000L; t += 2_000L) {
            b.amostra("MESA01", "SALAO", FRACO, t);
        }
        int fechadasDepoisDaSaida = b.fechadas().size();
        b.forte("MESA01", 50_000L, 60_000L);

        Sessao atual = b.motor.sessaoDaTag("MESA01");
        verificar("E o reaparecimento rapido emendou em vez de abrir visita nova",
                b.abertas() == 1 && atual != null, "abertas=" + b.abertas());
        verificar("E a visita emendada e o mesmo objeto da visita fechada",
                atual != null && fechadasDepoisDaSaida == 1 && atual == b.fechadas().get(0),
                fechadasDepoisDaSaida + " fechamento(s), mesma sessao? " + (atual != null && !b.fechadas()
                        .isEmpty() && atual == b.fechadas().get(0)));
        verificar("E a emenda foi contada", b.motor.contadorEmendas() == 1,
                "emendas=" + b.motor.contadorEmendas());
        verificar("E o historico de abertura tem uma unica linha (uma pessoa, uma visita)",
                b.ouvidor.abertas().size() == 1 && b.ouvidor.emendadas().size() == 1,
                "abertas=" + b.ouvidor.abertas().size() + " emendadas=" + b.ouvidor.emendadas().size());
        verificar("E o relogio voltou a andar e a saida falsa ficou no contador da sessao",
                atual != null && atual.contadorEmendas() == 1
                        && atual.estado() == EstadoSessao.EM_CURSO,
                atual == null ? "-" : "emendasDaSessao=" + atual.contadorEmendas());
        nota("E", "a mesa foi ao banheiro, o detector afirmou saida e a politica de emenda (45 s) consertou "
                + "sozinha: 1 visita, " + b.motor.contadorEmendas() + " emenda. Cada emenda dessas e uma "
                + "pista de que a janela de saida esta curta");
    }

    // ------------------------------------------------------------------ F

    private static void casoF() {
        Banco b = new Banco(ZonaConfig.padraoRecinto("SALAO", "Salao"), 1_000L);
        b.amostra("PASSANTE", "SALAO", FORTE, 0L);
        b.amostra("PASSANTE", "SALAO", FORTE, 1_000L);
        b.amostra("PASSANTE", "SALAO", FORTE, 2_000L);
        b.amostra("PASSANTE", "SALAO", FORTE, 3_000L);
        b.amostra("PASSANTE", "SALAO", FRACO, 4_000L);
        b.amostra("PASSANTE", "SALAO", FRACO, 5_000L);
        b.amostra("PASSANTE", "SALAO", FRACO, 6_000L);

        verificar("F quem atravessa o salao rapido nao abre sessao",
                b.abertas() == 0 && b.entradas() == 0, "abertas=" + b.abertas() + " entradas=" + b.entradas());
        verificar("F a maquina chegou a ficar em candidatura, e nao passou disso",
                b.estadoAgora("PASSANTE") == EstadoPresenca.AUSENTE, "estado=" + b.estadoAgora("PASSANTE"));
        nota("F", "4 amostras fortes em 3 s com 3 votos exigidos: o voto bateu, o relogio de 6 s nao. "
                + b.entradas() + " visitas criadas");
    }

    // ------------------------------------------------------------------ G

    private static void casoG() {
        DeduplicadorLeituras eco = new DeduplicadorLeituras(400L, 1);
        for (int i = 0; i < 10; i++) {
            long instante = BASE + i * 2_000L;
            eco.oferecer(Leitura.ble("MESA01", "SALAO", FORTE, instante, "balcao"));
            eco.oferecer(Leitura.ble("MESA01", "SALAO", FORTE, instante, "balcao"));
        }
        verificar("G o eco do mesmo leitor foi derrubado", eco.contadorDuplicatas() == 10,
                "duplicatas=" + eco.contadorDuplicatas());
        verificar("G passou justamente o que nao era eco", eco.contadorAceitas() == 10,
                "aceitas=" + eco.contadorAceitas());
        verificar("G a taxa de duplicacao ficou em 50 %", Math.abs(eco.taxaDeDuplicacao() - 0.5) < 1e-9,
                "taxa=" + eco.taxaDeDuplicacao());

        DeduplicadorLeituras leitores = new DeduplicadorLeituras(400L, 1);
        for (int i = 0; i < 5; i++) {
            long instante = BASE + i * 2_000L;
            leitores.oferecer(Leitura.ble("MESA01", "SALAO", FORTE, instante, "balcao"));
            leitores.oferecer(Leitura.ble("MESA01", "SALAO", -61, instante, "tablet"));
        }
        verificar("G leitor diferente nao e duplicata: sao duas provas do mesmo fato",
                leitores.contadorDuplicatas() == 0 && leitores.contadorAceitas() == 10,
                "duplicatas=" + leitores.contadorDuplicatas() + " aceitas=" + leitores.contadorAceitas());

        DeduplicadorLeituras foraDeOrdem = new DeduplicadorLeituras(400L, 4);
        foraDeOrdem.oferecer(Leitura.ble("MESA02", "SALAO", FORTE, BASE + 10_000L, "balcao"));
        foraDeOrdem.oferecer(Leitura.ble("MESA02", "SALAO", FORTE, BASE + 8_000L, "balcao"));
        foraDeOrdem.oferecer(Leitura.ble("MESA02", "SALAO", FORTE, BASE + 9_000L, "balcao"));
        List<Leitura> escoadas = foraDeOrdem.escoarTudo();
        verificar("G amostra que chega atrasada sai na ordem em que aconteceu",
                escoadas.size() == 3 && escoadas.get(0).instanteCaptura() == BASE + 8_000L
                        && escoadas.get(1).instanteCaptura() == BASE + 9_000L
                        && escoadas.get(2).instanteCaptura() == BASE + 10_000L,
                tamanhosDeCaptura(escoadas));
        nota("G", "varredura em lote no Android entrega amostra fora de ordem e repetida: "
                + (int) (eco.taxaDeDuplicacao() * 100) + "% de eco derrubado, 0% entre leitores diferentes, "
                + "e a fila de reordenacao devolveu +8s, +9s, +10s");
    }

    private static String tamanhosDeCaptura(List<Leitura> lista) {
        StringBuilder sb = new StringBuilder();
        for (Leitura l : lista) {
            sb.append('+').append((l.instanteCaptura() - BASE) / S).append("s ");
        }
        return sb.length() == 0 ? "vazia" : sb.toString().trim();
    }

    // ------------------------------------------------------------------ H

    private static void casoH() {
        List<Sessao> sessoes = new ArrayList<Sessao>();
        long passo = 3 * MIN;
        long duracao = 30 * MIN;
        for (int i = 0; i < 40; i++) {
            long entrada = BASE + i * passo;
            sessoes.add(visitaFechada("H" + i, entrada, entrada + duracao));
        }
        long inicioJanela = BASE + 40 * MIN;
        long fimJanela = BASE + 100 * MIN;

        ResumoTurno r = EstatisticaResidencia.resumo(sessoes, inicioJanela, fimJanela, 60);
        SerieOcupacao serie = r.serie();
        verificar("H a media reproduz o tempo sorteado (30 min)", Math.abs(r.mediaMs() - duracao) < 1_000L,
                "media=" + FormatadorTempo.deMs((long) r.mediaMs()));
        verificar("H a mediana bate com a media em ritmo constante", Math.abs(r.p50Ms() - duracao) < 1_000L,
                "p50=" + FormatadorTempo.deMs((long) r.p50Ms()));
        verificar("H o desvio saiu zero (turno metronomico)", r.desvioMs() < 1_000L,
                "dp=" + FormatadorTempo.deMs((long) r.desvioMs()));
        verificar("H a vazao saiu 20 visitas por hora", Math.abs(r.vazaoPorHora() - 20.0) < 0.01,
                "vazao=" + String.format(java.util.Locale.US, "%.2f", r.vazaoPorHora()) + "/h");
        verificar("H o inventario medio foi exatamente 10 mesas", Math.abs(serie.media() - 10.0) < 1e-9,
                "N=" + String.format(java.util.Locale.US, "%.4f", serie.media()));
        verificar("H o pico de ocupacao foi 10", serie.pico() == 10, "pico=" + serie.pico());
        verificar("H a lei de Little fechou em 1,000", Math.abs(r.fatorLittle() - 1.0) < 1e-9,
                "fator=" + String.format(java.util.Locale.US, "%.4f", r.fatorLittle()));
        verificar("H o veredito do texto esta dentro da tolerancia de 10 %",
                r.vereditoLittle().startsWith("consistente"), r.vereditoLittle());
        nota("H", "20 visitas/h x 30 min de residencia = 10 mesas naArea. O app mediu N="
                + String.format(java.util.Locale.US, "%.1f", r.inventarioMedio())
                + " na serie de ocupacao e fator " + String.format(java.util.Locale.US, "%.3f", r.fatorLittle())
                + ". Se o detector inventar saida, esse numero despenca e a conta delata sozinha");
    }

    // ------------------------------------------------------------------ I

    private static void casoI() {
        Banco b = new Banco(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("MESA01", 0, 20_000L);

        AgendaPeriodos agenda = new AgendaPeriodos().adicionar(PeriodoOperacao.almocoPadrao());
        AvaliadorAlerta avaliador = new AvaliadorAlerta(RegraAlerta.padrao(), agenda, 30 * MIN);
        Map<String, Long> tetos = new LinkedHashMap<String, Long>();
        tetos.put("SALAO", 3 * MIN * 60L);

        List<String> disparados = new ArrayList<String>();
        int ticks = 0;
        for (long t = 22_000L; t <= 3 * 60 * MIN; t += 30_000L) {
            b.amostra("MESA01", "SALAO", FORTE, t);
            Inventario inv = b.inventario(BASE + t);
            AvaliadorAlerta.Resultado res = avaliador.avaliar(inv, BASE + t, tetos);
            for (Alerta a : res.disparados) {
                disparados.add(a.codigoRegra() + "/" + a.nivel() + " em +" + (BASE + t - BASE) / MIN + "min");
            }
            ticks++;
        }
        verificar("I o aviso de 80 % disparou uma unica vez", contagemNivel(disparados, "AVISO_MESA") == 1,
                "avisos=" + contagemNivel(disparados, "AVISO_MESA"));
        verificar("I o critico de 100 % disparou uma unica vez", contagemNivel(disparados, "CRITICO_MESA") == 1,
                "criticos=" + contagemNivel(disparados, "CRITICO_MESA"));
        verificar("I o extremo de 130 % disparou uma unica vez",
                contagemNivel(disparados, "EXTREMO_MESA") == 1, "extremos=" + contagemNivel(disparados,
                        "EXTREMO_MESA"));
        verificar("I foram 3 alertas em 3 h de tique, nao milhares",
                disparados.size() == 3 && ticks > 300, "eventos=" + disparados.size() + " ticks=" + ticks);
        verificar("I o alarme ficou armado enquanto a mesa nao virou",
                avaliador.abertos().size() == 3, "abertos=" + avaliador.abertos().size());

        b.silencioAte(3 * 60 * MIN + 5_000L);
        b.marcarSaidaManual("MESA01", 3 * 60 * MIN + 10_000L);
        AvaliadorAlerta.Resultado depois = avaliador.avaliar(b.inventario(BASE + 3 * 60 * MIN
                + 40_000L), BASE + 3 * 60 * MIN + 40_000L, tetos);
        verificar("I virar a mesa resolveu os tres alertas de uma vez", depois.resolvidos.size() == 3,
                "resolvidos=" + depois.resolvidos.size());
        nota("I", "limite do almoco 45 min: " + String.join(" | ", disparados));
    }

    private static int contagemNivel(List<String> lista, String codigoRegra) {
        int n = 0;
        for (String s : lista) {
            if (s.startsWith(codigoRegra + "/")) {
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ J

    private static void casoJ() {
        ZonaConfig salao = ZonaConfig.padraoRecinto("SALAO", "Salao");
        ZonaConfig buffet = ZonaConfig.padraoPonto("BUFFET", "Buffet");
        Banco b = new Banco(salao, 2_000L, buffet);

        for (long t = 0; t <= 100_000L; t += 2_000L) {
            b.amostra("MESA01", "SALAO", FORTE, t);
            if (t >= 20_000L && t <= 40_000L) {
                b.amostra("MESA01", "BUFFET", FORTE, t);
            }
            if (t > 40_000L && t <= 52_000L) {
                b.amostra("MESA01", "BUFFET", FRACO, t);
            }
        }
        for (long t = 102_000L; t <= 116_000L; t += 2_000L) {
            b.amostra("MESA01", "SALAO", FRACO, t);
        }

        Sessao s = b.fechada("MESA01");
        verificar("J a visita fechou", s != null, s == null ? "ainda aberta" : "fechada");
        if (s != null) {
            long tRes = s.duracaoMs(BASE + 200_000L);
            long soma = s.somaSegmentosMs(BASE + 200_000L);
            verificar("J a soma dos segmentos e exatamente o T_res (equacao 4.5)", soma == tRes,
                    "segmentos=" + soma / S + "s T_res=" + tRes / S + "s");
            verificar("J os tres termos foram gravados: salao, buffet, salao",
                    s.segmentos().size() == 3, "segmentos=" + s.segmentos().size());
            verificar("J o trecho do buffet tem 20 s", duracaoDe(s, "BUFFET") == 20_000L,
                    "buffet=" + duracaoDe(s, "BUFFET") / S + "s");
            verificar("J o salao ficou com os outros 40 s nos dois trechos",
                    duracaoDe(s, "SALAO") == 80_000L, "salao=" + duracaoDe(s, "SALAO") / S + "s");
            verificar("J a entrada no ponto foi registrada no fato, nao na decisao",
                    inicioDe(s, "BUFFET") == BASE + 20_000L,
                    "buffet comeca em +" + (inicioDe(s, "BUFFET") - BASE) / S + "s");
            StringBuilder detalhe = new StringBuilder();
            for (SegmentoResidencia seg : s.segmentos()) {
                detalhe.append(seg.rotuloZona()).append(' ').append(seg.duracaoMs(BASE + 200_000L) / S)
                        .append("s  ");
            }
            nota("J", "T_res = " + FormatadorTempo.deMs(tRes) + " = " + detalhe
                    + "(soma exata, sem buraco e sem sobreposicao)");
        }
    }

    private static long duracaoDe(Sessao s, String codigoZona) {
        long totalMs = 0L;
        for (SegmentoResidencia seg : s.segmentos()) {
            if (seg.codigoZona().equals(codigoZona)) {
                totalMs += seg.duracaoMs(BASE + 200_000L);
            }
        }
        return totalMs;
    }

    private static long inicioDe(Sessao s, String codigoZona) {
        for (SegmentoResidencia seg : s.segmentos()) {
            if (seg.codigoZona().equals(codigoZona)) {
                return seg.inicioEm();
            }
        }
        return -1L;
    }

    // ------------------------------------------------------------------ K

    private static void casoK() {
        Banco b = new Banco(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("MESA01", 0, 20_000L);
        b.silencioAte(70_000L);
        int antesDeFechar = b.fechadas().size();

        b.marcarSaidaManual("MESA01", 80_000L);
        Sessao fechada = b.fechada("MESA01");
        verificar("K o operador fechou a sessao pendente", b.fechadas().size() == antesDeFechar + 1
                && fechada != null, "fechadas=" + b.fechadas().size());
        verificar("K a palavra do operador vale como fato, nao como chute",
                fechada != null && fechada.confiancaSaida() == Confianca.MANUAL,
                fechada == null ? "-" : "confianca=" + fechada.confiancaSaida());
        verificar("K o relogio de residencia parou no toque",
                fechada != null && fechada.saidaEm() == BASE + 80_000L,
                fechada == null ? "-" : "saida=+" + (fechada.saidaEm() - BASE) / S + "s");
        verificar("K o que entrou na media foi o tempo observado, nao o total",
                fechada != null && fechada.duracaoObservadaMs(BASE + 80_000L) < fechada.duracaoMs(
                        BASE + 80_000L),
                fechada == null ? "-" : "observada=" + fechada.duracaoObservadaMs(BASE + 80_000L) / S
                        + "s de " + fechada.duracaoMs(BASE + 80_000L) / S + "s");
        nota("K", "o garcom viu a mesa sair e apertou o botao: " + FormatadorTempo.relogioDe(
                fechada == null ? 0L : fechada.duracaoMs(BASE + 80_000L)) + " de visita, dos quais "
                + FormatadorTempo.relogioDe(fechada == null ? 0L : fechada.tempoCegoMs())
                + " sem nenhuma prova de radio");
    }

    // ------------------------------------------------------------------ L

    private static void casoL() {
        Banco b = new Banco(ZonaConfig.padraoRecinto("SALAO", "Salao"));
        b.forte("TAGSOLTA", 0, 60_000L);

        verificar("L tag sem cadastro nao virou cliente",
                b.abertas() == 0 && b.ouvidor.abertas().isEmpty(),
                "abertas=" + b.abertas() + " sessoesCriadas=" + b.ouvidor.abertas().size());
        verificar("L o radio disse o que viu; quem barrou foi o catalogo, nao o detector",
                b.entradas() == 1, "afirmacoes de presenca=" + b.entradas());
        verificar("L a leitura ficou registrada como avulsa", b.motor.contadorAvulsas() == 1,
                "avulsas=" + b.motor.contadorAvulsas());
        verificar("L o radio continuou sendo medido mesmo sem virar visita", b.motor.contadorLeituras() > 20,
                "leituras=" + b.motor.contadorLeituras());
        nota("L", "uma tag que nao esta na lista da casa e ouvida " + b.motor.contadorLeituras()
                + " vezes e afirmada como presenca, mas vira " + b.motor.contadorAvulsas()
                + " leitura avulsa e 0 visitas: o operador ve e cadastra, e a media do turno nao e contaminada");
    }

    // ------------------------------------------------------------------ S

    private static void casoSintonia() {
        int[] dentro = { -55, -58, -60, -62, -64, -66, -68, -63 };
        int[] fora = { -88, -91, -94, -96, -99, -101, -90 };
        SintoniaRssi.Sugestao limpa = SintoniaRssi.sugerir(dentro, fora);
        verificar("S a sintonia props um limiar de entrada dentro da nuvem medida",
                limpa.rssiEntrada >= -70 && limpa.rssiEntrada <= -55, "entrada=" + limpa.rssiEntrada + "dBm");
        verificar("S a banda de histerese saiu acima do minimo de 6 dB",
                limpa.margemDb >= SintoniaRssi.MARGEM_MINIMA_DB, "margem=" + limpa.margemDb + "dB");
        verificar("S a configuracao foi aprovada para uso", limpa.utilizavel, limpa.motivo);
        verificar("S a margem confortavel (12 dB) tambem foi atingida",
                limpa.margemDb >= SintoniaRssi.MARGEM_CONFORTAVEL_DB, "margem=" + limpa.margemDb + "dB");

        int[] encostadas = { -55, -56, -58, -57, -56, -57 };
        int[] noMesmoLugar = { -59, -60, -61, -60, -59, -62 };
        SintoniaRssi.Sugestao suja = SintoniaRssi.sugerir(encostadas, noMesmoLugar);
        verificar("S quando as duas posicoes tem o mesmo sinal a bancada recusa, em vez de fingir",
                !suja.utilizavel, "margem=" + suja.margemDb + "dB -> " + suja.motivo);

        SintoniaRssi.Sugestao poucas = SintoniaRssi.sugerir(new int[] { -58, -60 }, fora);
        verificar("S meia duzia de amostras nao viram configuracao", !poucas.utilizavel, poucas.motivo);

        int[] trilha = { FORTE, FORTE, FORTE, FRACO, FORTE, FORTE, FORTE, FORTE, FRACO, FRACO, FORTE, FORTE,
                FORTE, FORTE };
        String relatorio = SintoniaRssi.relatorioDeTrilha(trilha, 4_000,
                ZonaConfig.padraoRecinto("SALAO", "Salao"));
        verificar("S uma trilha com buracos curtos seguidos de volta deu zero saida",
                contar(relatorio, "SAIDA") == 0 && contar(relatorio, "ENTRADA") == 1,
                relatorioLinhas(relatorio));
        int[] trilhaDeSaida = { FORTE, FORTE, FORTE, FRACO, FRACO, FRACO, FRACO, FRACO, FRACO, FRACO, FRACO,
                FRACO, FRACO, FRACO };
        String relatorioSaida = SintoniaRssi.relatorioDeTrilha(trilhaDeSaida, 4_000,
                ZonaConfig.padraoRecinto("SALAO", "Salao"));
        verificar("S a mesma trilha sem volta deu exatamente uma saida",
                contar(relatorioSaida, "SAIDA") == 1 && contar(relatorioSaida, "ENTRADA") == 1,
                relatorioLinhas(relatorioSaida));
        nota("S", "sugestao para o salao: entrada " + limpa.rssiEntrada + " dBm / saida " + limpa.rssiSaida
                + " dBm, margem " + limpa.margemDb + " dB em " + limpa.amostrasDentro + "+"
                + limpa.amostrasFora + " amostras. Com as posicoes coladas (" + suja.margemDb
                + " dB) o app nao deixa salvar a configuracao");
    }

    private static int contar(String texto, String agulha) {
        int n = 0;
        int i = 0;
        while ((i = texto.indexOf(agulha, i)) >= 0) {
            n++;
            i += agulha.length();
        }
        return n;
    }

    private static String relatorioLinhas(String relatorio) {
        String[] linhas = relatorio.split("\n");
        return linhas.length + " linha(s): " + linhas[0];
    }

    // ------------------------------------------------------------------ util

    private static Sessao visitaFechada(String tag, long entrada, long saida) {
        Sessao s = new Sessao(tag, tag, "SALAO", UnidadeSessao.MESA, tag, entrada, Confianca.ESTREITA, "bancada");
        s.mudarParaZona("SALAO", "Salao", entrada);
        s.fechar(saida, Confianca.ESTREITA, "bancada");
        return s;
    }

    private static void verificar(String nome, boolean ok, String detalhe) {
        total++;
        if (!ok) {
            falhas++;
        }
        System.out.println((ok ? "  [ok]   " : "  [FALHA]") + " " + nome + "  (" + detalhe + ")");
    }

    private static void nota(String caso, String texto) {
        rodape.add("  " + caso + " - " + texto);
    }

    /**
     * Mundo de um caso: catalogo com duas mesas, uma area, pontos opcionais e um
     * relogio que anda a mando do teste. Nenhuma chamada de sistema real.
     */
    private static final class Banco {
        final MotorResidencia motor;
        final OuvidorDoMotor.Memoria ouvidor = new OuvidorDoMotor.Memoria();
        final ZonaConfig area;
        final long passoMs;
        long relogio;

        Banco(ZonaConfig area) {
            this(area, 2_000L);
        }

        Banco(ZonaConfig area, long passoMs, ZonaConfig... pontos) {
            this.area = area;
            this.passoMs = passoMs;
            this.motor = new MotorResidencia(catalogo(), PoliticaSessao.padrao(), ouvidor);
            motor.adicionarZona(area);
            for (ZonaConfig p : pontos) {
                motor.adicionarZona(p);
            }
            relogio = BASE;
        }

        private static CatalogoTags catalogo() {
            CatalogoTags c = new CatalogoTags();
            c.registrar("MESA01", UnidadeSessao.MESA, "01", "Mesa 01");
            c.registrar("MESA02", UnidadeSessao.MESA, "02", "Mesa 02");
            c.registrar("PASSANTE", UnidadeSessao.COMANDA, "C-9", "Comanda C-9");
            return c;
        }

        void forte(String tag, long desdeDelta, long ateDelta) {
            for (long t = desdeDelta; t <= ateDelta; t += passoMs) {
                amostra(tag, area.codigo(), FORTE, t);
            }
        }

        /** Uma amostra no instante pedido, na zona pedida, e o tique do relogio. */
        void amostra(String tag, String zona, int rssi, long deltaMs) {
            long instante = Math.max(relogio, BASE + deltaMs);
            relogio = instante;
            motor.registrar(Leitura.ble(tag, zona, rssi, instante, "balcao"));
            motor.inspecionarTempo(instante);
        }

        /** Sobe o relogio sem emitir amostra nenhuma: o caso do beacon mudo. */
        void silencioAte(long deltaMs) {
            long alvo = BASE + deltaMs;
            for (long t = relogio + passoMs; t <= alvo; t += passoMs) {
                relogio = t;
                motor.inspecionarTempo(t);
            }
            relogio = Math.max(relogio, alvo);
            motor.inspecionarTempo(relogio);
        }

        void marcarSaidaManual(String tag, long deltaMs) {
            motor.marcarSaidaManual(tag, BASE + deltaMs);
        }

        int entradas() {
            return contar(TipoTransicao.ENTRADA);
        }

        int saidas() {
            return contar(TipoTransicao.SAIDA);
        }

        int perdas() {
            return contar(TipoTransicao.PERDA);
        }

        int contar(TipoTransicao tipo) {
            int n = 0;
            for (Transicao t : ouvidor.transicoes()) {
                if (t.tipo() == tipo) {
                    n++;
                }
            }
            return n;
        }

        Transicao ultima(String tag, String zona, TipoTransicao tipo) {
            Transicao ultima = null;
            for (Transicao t : ouvidor.transicoes()) {
                if (t.tipo() == tipo && t.chaveSerie().equals(tag + "@" + zona)) {
                    ultima = t;
                }
            }
            return ultima;
        }

        int abertas() {
            return motor.abertas().size();
        }

        List<Sessao> fechadas() {
            return ouvidor.fechadas();
        }

        Sessao fechada(String tag) {
            for (Sessao s : ouvidor.fechadas()) {
                if (s.codigoTag().equals(tag)) {
                    return s;
                }
            }
            return null;
        }

        EstadoPresenca estadoAgora(String tag) {
            RastreadorPresenca r = motor.rastreador(tag, area.codigo());
            return r == null ? null : r.estado();
        }

        EstadoSessao estadoSessao(String tag) {
            Sessao s = motor.sessaoDaTag(tag);
            return s == null ? null : s.estado();
        }

        long duracaoAtual(String tag) {
            Sessao s = motor.sessaoDaTag(tag);
            return s == null ? 0L : s.duracaoMs(relogio);
        }

        Inventario inventario(long instante) {
            return motor.inventarioAtual(instante, area.codigo());
        }
    }
}
