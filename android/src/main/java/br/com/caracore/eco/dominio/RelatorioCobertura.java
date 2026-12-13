// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** Agregacoes por periodo para o relatorio de cobertura. */
public final class RelatorioCobertura {

    /**
     * Orcamento de intervalo de cada fonte, um por fonte e nenhum compartilhado. O
     * teto nao e um numero do relatorio: e a propria janela de silencio da fonte,
     * porque passado ela o observador ja encerrou a presencia e creditar o intervalo
     * inteiro inventaria tempo de quem foi embora. Era um literal unico com o numero
     * do Bluetooth, aplicado igual as duas fontes -- hoje os dois dao o mesmo numero,
     * e o que muda e de quem e o numero: cada relatorio le a janela do observador que
     * produziu as amostras, em vez de carregar uma copia privada que pode divergir.
     */
    public static final long ORCAMENTO_INTERVALO_BLUETOOTH_MS =
            ObservadorBluetooth.JANELA_SEM_SINAL_MS;
    public static final long ORCAMENTO_INTERVALO_WIFI_MS = ObservadorRedeWifi.JANELA_SEM_SINAL_MS;
    private static final long HORA_MS = 60L * 60L * 1000L;

    public enum Periodo {
        DIA, SEMANA, MES
    }

    public enum Fonte {
        BLUETOOTH, WIFI
    }

    /** Uma contagem Wi-Fi agregada no instante da varredura, sem identidade de estacao. */
    public static final class AmostraWifi {
        public final long instante;
        public final int estacoesVistas;
        public final int novasPassagens;

        public AmostraWifi(long instante, int estacoesVistas) {
            this(instante, estacoesVistas, 0);
        }

        public AmostraWifi(long instante, int estacoesVistas, int novasPassagens) {
            if (estacoesVistas < 0 || novasPassagens < 0) {
                throw new IllegalArgumentException("contagens Wi-Fi nao podem ser negativas");
            }
            this.instante = instante;
            this.estacoesVistas = estacoesVistas;
            this.novasPassagens = novasPassagens;
        }
    }

    /** Instantaneo agregado BLE; nenhum endereco ou nome do dispositivo e mantido. */
    public static final class AmostraBluetooth {
        public final long instante;
        public final int dispositivosPresentes;
        public final int novasPassagens;

        public AmostraBluetooth(long instante, int dispositivosPresentes, int novasPassagens) {
            if (dispositivosPresentes < 0 || novasPassagens < 0) {
                throw new IllegalArgumentException("contagens Bluetooth nao podem ser negativas");
            }
            this.instante = instante;
            this.dispositivosPresentes = dispositivosPresentes;
            this.novasPassagens = novasPassagens;
        }
    }

    /** Um intervalo grafico. No Wi-Fi, o valor e o pico de estacoes por amostra, nao passagens. */
    public static final class Ponto {
        public final long inicio;
        public final long fim;
        public final String rotulo;
        public final int passagens;
        public final int visitasNaMedia;
        public final int saidasInferidas;
        public final long tempoMedioMs;
        public final double medianaMs;
        public final int picoEstacoesWifi;
        public final int amostrasWifi;
        public final int amostrasBluetooth;
        public final int picoDispositivosBluetooth;
        public final long permanenciaMediaEstimadaMs;
        /** Meia-noite de domingo que abre a semana calendario deste balde. */
        public final long inicioDaSemana;
        /** 0 = domingo, 1 = segunda, ... 6 = sabado. */
        public final int indiceDoDiaNaSemana;

        private Ponto(Balde balde) {
            inicio = balde.inicio;
            fim = balde.fim;
            rotulo = balde.rotulo;
            inicioDaSemana = balde.inicioDaSemana;
            indiceDoDiaNaSemana = balde.indiceDoDiaNaSemana;
            passagens = balde.passagens;
            visitasNaMedia = balde.visitasNaMedia;
            saidasInferidas = balde.saidasInferidas;
            tempoMedioMs = balde.visitasNaMedia == 0 ? 0L : balde.somaDuracaoMs / balde.visitasNaMedia;
            medianaMs = EstatisticaResidencia.percentil(balde.duracoes, 0.50);
            picoEstacoesWifi = balde.picoEstacoesWifi;
            amostrasWifi = balde.amostrasWifi;
            amostrasBluetooth = balde.amostrasBluetooth;
            picoDispositivosBluetooth = balde.picoDispositivosBluetooth;
            permanenciaMediaEstimadaMs = balde.passagens == 0 ? 0L
                    : balde.somaDispositivoMs / balde.passagens;
        }

        public boolean temTempoMedio() {
            return visitasNaMedia > 0;
        }

        public boolean temPermanenciaMediaEstimada() {
            return passagens > 0 && permanenciaMediaEstimadaMs > 0L;
        }
    }

    public static final class Resultado {
        public final Fonte fonte;
        public final Periodo periodo;
        public final long inicio;
        public final long fim;
        /**
         * O instante da leitura que abriu o recorte. A janela do calendario vai alem dele (o dia
         * fecha a meia-noite, a semana no sabado, o mes na virada), e este campo e o que separa
         * o pedaco que ja aconteceu do pedaco que ainda esta por vir.
         */
        public final long ancora;
        public final List<Ponto> pontos;
        public final int totalPassagens;
        public final int visitasNaMedia;
        public final int sessoesEmAndamento;
        public final int saidasInferidas;
        public final long tempoMedioMs;
        public final double medianaMs;
        public final int picoEstacoesWifi;
        public final int amostrasWifi;
        public final int amostrasBluetooth;
        public final int picoDispositivosBluetooth;
        public final long permanenciaMediaEstimadaMs;
        private final List<Long> duracoes;

        private Resultado(Fonte fonte, Periodo periodo, List<Balde> baldes, long ancora) {
            this(fonte, periodo, baldes, ancora, null, 0, 0L);
        }

        private Resultado(Fonte fonte, Periodo periodo, List<Balde> baldes, long ancora,
                List<Long> duracoesPeriodo, int emAndamento, long inicioContagem) {
            this.fonte = fonte;
            this.periodo = periodo;
            this.ancora = ancora;
            List<Ponto> feitos = new ArrayList<Ponto>();
            int passagens = 0;
            int visitas = 0;
            int inferidas = 0;
            long soma = 0L;
            int picoWifi = 0;
            int amostras = 0;
            int amostrasBluetooth = 0;
            int picoBluetooth = 0;
            long somaDispositivoMs = 0L;
            List<Long> duracoesFechadas = new ArrayList<Long>();
            for (Balde balde : baldes) {
                feitos.add(new Ponto(balde));
                passagens += balde.passagens;
                visitas += balde.visitasNaMedia;
                inferidas += balde.saidasInferidas;
                soma += balde.somaDuracaoMs;
                picoWifi = Math.max(picoWifi, balde.picoEstacoesWifi);
                amostras += balde.amostrasWifi;
                amostrasBluetooth += balde.amostrasBluetooth;
                picoBluetooth = Math.max(picoBluetooth, balde.picoDispositivosBluetooth);
                somaDispositivoMs += balde.somaDispositivoMs;
                duracoesFechadas.addAll(balde.duracoes);
            }
            pontos = Collections.unmodifiableList(feitos);
            fim = baldes.isEmpty() ? ancora : baldes.get(baldes.size() - 1).fim;
            long inicioPeriodo = baldes.isEmpty() ? ancora : baldes.get(0).inicio;
            inicio = duracoesPeriodo == null ? inicioPeriodo
                    : Math.min(fim, Math.max(inicioContagem, inicioPeriodo));
            if (duracoesPeriodo != null) {
                duracoesFechadas = new ArrayList<Long>(duracoesPeriodo);
                visitas = duracoesPeriodo.size();
                passagens = visitas;
                soma = 0L;
                for (Long duracao : duracoesPeriodo) {
                    soma += duracao;
                }
            }
            totalPassagens = passagens;
            visitasNaMedia = visitas;
            sessoesEmAndamento = emAndamento;
            saidasInferidas = inferidas;
            tempoMedioMs = visitas == 0 ? 0L : soma / visitas;
            duracoes = Collections.unmodifiableList(duracoesFechadas);
            medianaMs = EstatisticaResidencia.percentil(duracoes, 0.50);
            picoEstacoesWifi = picoWifi;
            amostrasWifi = amostras;
            this.amostrasBluetooth = amostrasBluetooth;
            picoDispositivosBluetooth = picoBluetooth;
            permanenciaMediaEstimadaMs = passagens == 0 ? 0L : somaDispositivoMs / passagens;
        }

        public boolean temTempoMedio() {
            return visitasNaMedia > 0;
        }

        public boolean temPermanenciaMediaEstimada() {
            return totalPassagens > 0 && permanenciaMediaEstimadaMs > 0L;
        }

        /** Distribuicao das contagens em faixas completas com amostras da fonte. */
        public DistribuicaoFaixas distribuicao(TimeZone fuso) {
            List<Long> valores = new ArrayList<Long>();
            for (Ponto ponto : pontos) {
                if (!faixaCompleta(ponto, periodo, fuso, ancora)) {
                    continue;
                }

                if (fonte == Fonte.WIFI && ponto.amostrasWifi > 0) {
                    valores.add((long) ponto.picoEstacoesWifi);
                } else if (fonte == Fonte.BLUETOOTH && ponto.amostrasBluetooth > 0) {
                    valores.add((long) ponto.passagens);
                }
            }
            return new DistribuicaoFaixas(valores, pontos.size());
        }

        /** Distribuicao das duracoes validas, nao das contagens por faixa. */
        public DistribuicaoFaixas distribuicaoResidencia() {
            return new DistribuicaoFaixas(duracoes, duracoes.size());
        }
    }

    public static final class DistribuicaoFaixas {
        public final int faixasUsadas;
        public final int faixasTotais;
        public final long minimo;
        public final double primeiroQuartil;
        public final double mediana;
        public final double terceiroQuartil;
        public final long maximo;
        public final double media;

        private DistribuicaoFaixas(List<Long> valores, int faixasTotais) {
            this.faixasUsadas = valores.size();
            this.faixasTotais = faixasTotais;
            minimo = EstatisticaResidencia.minimo(valores);
            primeiroQuartil = EstatisticaResidencia.percentil(valores, 0.25);
            mediana = EstatisticaResidencia.percentil(valores, 0.50);
            terceiroQuartil = EstatisticaResidencia.percentil(valores, 0.75);
            maximo = EstatisticaResidencia.maximo(valores);
            media = EstatisticaResidencia.media(valores);
        }

        public boolean temDados() {
            return faixasUsadas > 0;
        }
    }

    private static final class Balde {
        final long inicio;
        final long fim;
        final String rotulo;
        final long inicioDaSemana;
        final int indiceDoDiaNaSemana;
        int passagens;
        int visitasNaMedia;
        int saidasInferidas;
        long somaDuracaoMs;
        int picoEstacoesWifi;
        int amostrasWifi;
        int amostrasBluetooth;
        int picoDispositivosBluetooth;
        long somaDispositivoMs;
        final List<Long> duracoes = new ArrayList<Long>();

        Balde(TimeZone zona, long inicio, long fim, String rotulo) {
            this.inicio = inicio;
            this.fim = fim;
            this.rotulo = rotulo;
            // A semana que abraca o balde e decidida no relogio de parede do fuso exibido:
            // o mesmo par de limites que a tela usa para abrir a semana ao tocar na faixa.
            Calendar dia = Calendar.getInstance(zona, Locale.ROOT);
            dia.setTimeInMillis(inicio);
            indiceDoDiaNaSemana = (dia.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY + 7) % 7;
            dia.add(Calendar.DAY_OF_MONTH, -indiceDoDiaNaSemana);
            dia.set(Calendar.HOUR_OF_DAY, 0);
            dia.set(Calendar.MINUTE, 0);
            dia.set(Calendar.SECOND, 0);
            dia.set(Calendar.MILLISECOND, 0);
            inicioDaSemana = dia.getTimeInMillis();
        }
    }

    private RelatorioCobertura() {
    }

    /**
     * Limites [inicio, fim) da unidade inteira do calendario local que contem a ancora: o dia
     * civil de 24 h, a semana de domingo a sabado, ou o mes do dia 1 a virada. Nenhum dos tres
     * e cortado no instante da leitura, entao a semana sempre mostra os seus 7 dias e o mes
     * sempre mostra os seus. O tempo que ainda nao passou e medido por {@link #fimDecorrido}.
     */
    public static long[] intervalo(Periodo periodo, long ancora, TimeZone fuso) {
        Calendar[] limites = limitesPeriodo(periodo, ancora, fuso);
        return new long[] { limites[0].getTimeInMillis(), limites[1].getTimeInMillis() };
    }

    /**
     * Conta uma passagem por entrada Bluetooth valida. A media usa apenas
     * sessoes fechadas cuja entrada e saida foram confirmadas; abertas e
     * inferidas nao entram no denominador.
     */
    public static Resultado bluetooth(List<Sessao> sessoes, Map<String, Tecnologia> fontePorSessao,
            Periodo periodo, long referencia, TimeZone fuso) {
        List<Balde> baldes = baldes(periodo, referencia, fuso);
        if (sessoes != null) {
            for (Sessao sessao : sessoes) {
                if (!entradaNoRecorte(sessao, fontePorSessao, Fonte.BLUETOOTH, baldes)) {
                    continue;
                }
                Balde balde = baldeDaEntrada(baldes, sessao.entradaEm());
                balde.passagens++;
                if (!sessao.estaFechada()) {
                    continue;
                }
                if (sessao.confiancaSaida() == Confianca.INFERIDA) {
                    balde.saidasInferidas++;
                    continue;
                }
                long duracao = sessao.duracaoMs(sessao.saidaEm());
                if (duracao <= 0L) {
                    continue;
                }
                balde.visitasNaMedia++;
                balde.somaDuracaoMs += duracao;
                balde.duracoes.add(Long.valueOf(duracao));
            }
        }
        return new Resultado(Fonte.BLUETOOTH, periodo, baldes, referencia);
    }

    public static Resultado sessoesCobertura(List<SessaoCobertura> sessoes, Fonte fonte,
            Periodo periodo, long referencia, TimeZone fuso) {
        return sessoesCobertura(sessoes, fonte, periodo, referencia, fuso, 0L);
    }

    /** Cada sessao contribui uma vez ao periodo e pela sua intersecao em cada faixa. */
    public static Resultado sessoesCobertura(List<SessaoCobertura> sessoes, Fonte fonte,
            Periodo periodo, long ancora, TimeZone fuso, long inicioContagem) {
        if (fonte == null) {
            throw new IllegalArgumentException("fonte obrigatoria");
        }
        if (inicioContagem < 0L) {
            throw new IllegalArgumentException("inicio de contagem invalido");
        }
        List<Balde> baldes = baldes(periodo, ancora, fuso);
        long fimDoRecorte = baldes.isEmpty() ? ancora : baldes.get(baldes.size() - 1).fim;
        List<Long> duracoesPeriodo = new ArrayList<Long>();
        int emAndamento = 0;
        if (sessoes != null) {
            for (SessaoCobertura sessao : sessoes) {
                if (sessao == null || !sessao.valida || sessao.duracaoMs() <= 0L) {
                    continue;
                }
                if (baldes.isEmpty()) {
                    continue;
                }
                long inicio = Math.max(Math.max(sessao.entrada, baldes.get(0).inicio), inicioContagem);
                // O teto e o fim da unidade exibida, e nao a ancora: ao descer para um dia
                // passado a ancora cai na madrugada daquele dia, e sessao nenhuma pode ser
                // cortada no meio por causa de quem escolheu a janela.
                long fim = Math.min(sessao.saida, fimDoRecorte);
                if (fim <= inicio) {
                    continue;
                }
                duracoesPeriodo.add(Long.valueOf(fim - inicio));
                if (sessao.emAndamento) {
                    emAndamento++;
                }
                for (Balde balde : baldes) {
                    long duracao = Math.min(fim, balde.fim) - Math.max(inicio, balde.inicio);
                    if (duracao <= 0L) {
                        continue;
                    }
                    balde.passagens++;
                    balde.visitasNaMedia++;
                    balde.somaDuracaoMs += duracao;
                    balde.duracoes.add(Long.valueOf(duracao));
                }
            }
        }
        return new Resultado(fonte, periodo, baldes, ancora, duracoesPeriodo, emAndamento, inicioContagem);
    }

    /**
     * Resume observacoes BLE anonimas. A residencia e estimada pela area sob a
     * contagem de dispositivos presentes dividida pelas novas deteccoes; nao e
     * identidade de pessoa nem substitui a media de sessoes confirmadas.
     */
    public static Resultado bluetoothObservado(List<AmostraBluetooth> amostras, Periodo periodo,
            long referencia, TimeZone fuso) {
        return bluetoothObservado(amostras, periodo, referencia, fuso,
                ORCAMENTO_INTERVALO_BLUETOOTH_MS, 0L);
    }

    /**
     * Mesma resumacao com o orcamento de intervalo declarado por quem le e com o marco
     * de zeramento da contagem. Quem tem o observador na ma o diz o orcamento que a
     * propria janela de silencio dele impoe; sem isso o relatorio estima com um teto
     * que nenhum observador prometeu.
     *
     * O marco e o instante em que o operador zerou a contagem: amostra escrita antes
     * dele nao volta a contar so porque o periodo do relatorio e mais largo. E a mesma
     * regra que o relatorio de sessoes ja obedecia, agora nas duas fontes medidas --
     * antes so a rede local obedecia, e o Bluetooth continuava somando o que estava
     * no arquivo antes do zeramento.
     */
    public static Resultado bluetoothObservado(List<AmostraBluetooth> amostras, Periodo periodo,
            long referencia, TimeZone fuso, long orcamentoIntervaloMs, long inicioContagem) {
        orcamentoValido(orcamentoIntervaloMs);
        marcoValido(inicioContagem);
        List<Balde> baldes = baldes(periodo, referencia, fuso);
        if (amostras != null) {
            List<AmostraBluetooth> ordenadas = new ArrayList<AmostraBluetooth>();
            for (AmostraBluetooth amostra : amostras) {
                if (amostra != null && amostra.instante >= inicioContagem) {
                    ordenadas.add(amostra);
                }
            }
            Collections.sort(ordenadas, new Comparator<AmostraBluetooth>() {
                @Override
                public int compare(AmostraBluetooth a, AmostraBluetooth b) {
                    return Long.compare(a.instante, b.instante);
                }
            });
            long[] intervalo = intervalo(periodo, referencia, fuso);
            AmostraBluetooth anterior = null;
            for (AmostraBluetooth amostra : ordenadas) {
                Balde balde = baldeNoInstante(baldes, amostra.instante);
                if (balde != null) {
                    balde.amostrasBluetooth++;
                    balde.passagens += amostra.novasPassagens;
                    balde.picoDispositivosBluetooth = Math.max(
                            balde.picoDispositivosBluetooth, amostra.dispositivosPresentes);
                }
                if (anterior != null) {
                    somarResidenciaObservada(baldes, anterior, amostra,
                            intervalo[0], intervalo[1], orcamentoIntervaloMs);
                }
                anterior = amostra;
            }
        }
        return new Resultado(Fonte.BLUETOOTH, periodo, baldes, referencia);
    }

    /**
     * Wi-Fi entrega contagens agregadas. O relatorio mostra o pico de estacoes e
     * estima permanencia somente se a fonte tambem informar novas conexoes.
     */
    public static Resultado wifi(List<AmostraWifi> amostras, Periodo periodo, long referencia, TimeZone fuso) {
        return wifi(amostras, periodo, referencia, fuso, ORCAMENTO_INTERVALO_WIFI_MS, 0L);
    }

    /**
     * A rede local tem orcamento proprio, porque a janela que segura uma presenca e a
     * que decide ate onde dois instantes descrevem a mesma visita. Com o teto do
     * Bluetooth aplicado a fonte de rede, a escuta da loja podia registrar amostras e
     * ainda devolver permanencia zero: o cartao dizia "sem dados" em cima de medida
     * que existia no arquivo.
     *
     * O marco de zeramento tem aqui o mesmo efeito que no Bluetooth: medida gravada
     * antes do zeramento nao volta a contar. As duas fontes leem a mesma tabela e
     * agora devolvem a mesma regra para o mesmo gesto do operador.
     */
    public static Resultado wifi(List<AmostraWifi> amostras, Periodo periodo, long referencia,
            TimeZone fuso, long orcamentoIntervaloMs, long inicioContagem) {
        orcamentoValido(orcamentoIntervaloMs);
        marcoValido(inicioContagem);
        List<Balde> baldes = baldes(periodo, referencia, fuso);
        if (amostras != null) {
            List<AmostraWifi> ordenadas = new ArrayList<AmostraWifi>();
            for (AmostraWifi amostra : amostras) {
                if (amostra != null && amostra.instante >= inicioContagem) {
                    ordenadas.add(amostra);
                }
            }
            Collections.sort(ordenadas, new Comparator<AmostraWifi>() {
                @Override
                public int compare(AmostraWifi a, AmostraWifi b) {
                    return Long.compare(a.instante, b.instante);
                }
            });
            long[] intervalo = intervalo(periodo, referencia, fuso);
            AmostraWifi anterior = null;
            for (AmostraWifi amostra : ordenadas) {
                Balde balde = baldeNoInstante(baldes, amostra.instante);
                if (balde != null) {
                    balde.amostrasWifi++;
                    balde.picoEstacoesWifi = Math.max(balde.picoEstacoesWifi, amostra.estacoesVistas);
                    balde.passagens += amostra.novasPassagens;
                }
                if (anterior != null) {
                    somarResidenciaObservada(baldes,
                            new AmostraBluetooth(anterior.instante, anterior.estacoesVistas, 0),
                            new AmostraBluetooth(amostra.instante, amostra.estacoesVistas,
                                    amostra.novasPassagens),
                            intervalo[0], intervalo[1], orcamentoIntervaloMs);
                }
                anterior = amostra;
            }
        }
        return new Resultado(Fonte.WIFI, periodo, baldes, referencia);
    }

    private static boolean entradaNoRecorte(Sessao sessao, Map<String, Tecnologia> fontePorSessao,
            Fonte fonte, List<Balde> baldes) {
        if (sessao == null || sessao.estado() == EstadoSessao.INVALIDA
                || sessao.confiancaEntrada() == null || sessao.confiancaEntrada() == Confianca.INFERIDA
                || fontePorSessao == null) {
            return false;
        }
        Tecnologia tecnologia = fontePorSessao.get(sessao.idLocal());
        if (fonte == Fonte.BLUETOOTH && tecnologia != Tecnologia.BLE) {
            return false;
        }
        return baldeDaEntrada(baldes, sessao.entradaEm()) != null;
    }

    private static List<Balde> baldes(Periodo periodo, long referencia, TimeZone fuso) {
        Calendar[] limites = limitesPeriodo(periodo, referencia, fuso);
        Calendar inicio = limites[0];
        Calendar fim = limites[1];
        TimeZone zona = inicio.getTimeZone();

        List<Balde> feitos = new ArrayList<Balde>();
        if (periodo == Periodo.DIA) {
            long cursor = inicio.getTimeInMillis();
            long limite = fim.getTimeInMillis();
            SimpleDateFormat formato = new SimpleDateFormat("HH:mm Z", Locale.ROOT);
            formato.setTimeZone(zona);
            while (cursor < limite) {
                long inicioBalde = cursor;
                long proximo = Math.min(cursor + HORA_MS, limite);
                String rotulo = formato.format(new Date(inicioBalde));
                feitos.add(new Balde(zona, inicioBalde, proximo, rotulo));
                cursor = proximo;
            }
        } else {
            Calendar cursor = (Calendar) inicio.clone();
            SimpleDateFormat formato = new SimpleDateFormat("dd/MM", Locale.ROOT);
            formato.setTimeZone(zona);
            while (cursor.before(fim)) {
                long inicioBalde = cursor.getTimeInMillis();
                Calendar proximo = (Calendar) cursor.clone();
                proximo.add(Calendar.DAY_OF_MONTH, 1);
                if (proximo.after(fim)) {
                    proximo = (Calendar) fim.clone();
                }
                feitos.add(new Balde(zona, inicioBalde, proximo.getTimeInMillis(),
                        formato.format(new Date(inicioBalde))));
                cursor = proximo;
            }
        }
        return feitos;
    }

    /**
     * Faixa que pode entrar na comparacao estatistica. A janela do calendario mostra o dia, a
     * semana e o mes inteiros -- inclusive o pedaco que ainda nao aconteceu, que a tela pinta
     * como futuro -- mas a mediana nao pode comparar uma terca-feira pela metade com tercas
     * fechadas, entao o balde cujo tempo ainda nao passou inteiro fica fora da conta.
     */
    private static boolean faixaCompleta(Ponto ponto, Periodo periodo, TimeZone fuso, long corte) {
        if (ponto.fim > corte) {
            return false;
        }
        if (periodo == Periodo.DIA) {
            return ponto.fim - ponto.inicio == HORA_MS;
        }
        Calendar proximoDia = Calendar.getInstance(fuso == null ? TimeZone.getDefault() : fuso, Locale.ROOT);
        proximoDia.setTimeInMillis(ponto.inicio);
        proximoDia.add(Calendar.DAY_OF_MONTH, 1);
        return ponto.fim == proximoDia.getTimeInMillis();
    }

    private static Calendar[] limitesPeriodo(Periodo periodo, long ancora, TimeZone fuso) {
        if (periodo == null) {
            throw new IllegalArgumentException("periodo obrigatorio");
        }
        TimeZone zona = fuso == null ? TimeZone.getDefault() : (TimeZone) fuso.clone();
        Calendar inicio = Calendar.getInstance(zona, Locale.ROOT);
        inicio.setTimeInMillis(ancora);
        inicio.set(Calendar.HOUR_OF_DAY, 0);
        inicio.set(Calendar.MINUTE, 0);
        inicio.set(Calendar.SECOND, 0);
        inicio.set(Calendar.MILLISECOND, 0);
        // Os tres periodos sao a unidade inteira do calendario local que contem a ancora: o
        // Dia vai da meia-noite de hoje a meia-noite seguinte (24 h), a Semana do domingo
        // 00:00 a virada de sabado para domingo (os 7 dias, Dom a Sab) e o Mes do dia 1 a
        // virada do proprio mes. A ancora e o que permite a tela descer de uma semana para o
        // dia dela sem mudar de regra: qualquer instante dentro da unidade devolve a mesma
        // janela. O que ainda nao aconteceu permanece no eixo como coluna sem barra, e nao
        // como numero: quem mostra minutos de radio usa tempoDecorridoAte, nunca este fim.
        if (periodo == Periodo.SEMANA) {
            inicio.setFirstDayOfWeek(Calendar.SUNDAY);
            int diasDesdeDomingo = (inicio.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY + 7) % 7;
            inicio.add(Calendar.DAY_OF_MONTH, -diasDesdeDomingo);
        } else if (periodo == Periodo.MES) {
            inicio.set(Calendar.DAY_OF_MONTH, 1);
        }
        Calendar fim = (Calendar) inicio.clone();
        if (periodo == Periodo.DIA) {
            fim.add(Calendar.DAY_OF_MONTH, 1);
        } else if (periodo == Periodo.SEMANA) {
            fim.add(Calendar.DAY_OF_MONTH, 7);
        } else {
            fim.add(Calendar.MONTH, 1);
        }
        return new Calendar[] { inicio, fim };
    }

    /**
     * Quantos milissegundos do balde ja aconteceram, medidos ate o corte da leitura. O balde
     * inteiro no futuro devolve zero -- e nao um intervalo -- para que nenhum numero de radio
     * ou de residancia seja afirmado sobre horas que ainda nao passaram.
     */
    public static long tempoDecorridoAte(long inicioBalde, long fimBalde, long corte) {
        if (inicioBalde < 0L || fimBalde <= inicioBalde) {
            throw new IllegalArgumentException("balde invalido");
        }
        if (corte <= inicioBalde) {
            return 0L;
        }
        return Math.min(fimBalde, corte) - inicioBalde;
    }

    /** Limite ja vivido de um balde: o fim do calendario, ou o corte quando ele chega antes. */
    public static long fimDecorrido(long inicioBalde, long fimBalde, long corte) {
        long decorrido = tempoDecorridoAte(inicioBalde, fimBalde, corte);
        return decorrido == 0L ? -1L : inicioBalde + decorrido;
    }

    private static Balde baldeDaEntrada(List<Balde> baldes, long instante) {
        return baldeNoInstante(baldes, instante);
    }

    private static void somarResidenciaObservada(List<Balde> baldes, AmostraBluetooth anterior,
            AmostraBluetooth atual, long inicioPeriodo, long fimPeriodo, long orcamentoIntervaloMs) {
        long intervaloMs = atual.instante - anterior.instante;
        if (intervaloMs <= 0L || intervaloMs > orcamentoIntervaloMs
                || anterior.dispositivosPresentes == 0) {
            return;
        }
        long inicio = Math.max(anterior.instante, inicioPeriodo);
        long fim = Math.min(atual.instante, fimPeriodo);
        if (fim <= inicio) {
            return;
        }
        for (Balde balde : baldes) {
            long sobreposicao = Math.min(fim, balde.fim) - Math.max(inicio, balde.inicio);
            if (sobreposicao > 0L) {
                balde.somaDispositivoMs += anterior.dispositivosPresentes * sobreposicao;
            }
        }
    }

    /**
     * Orcamento zero ou negativo nao e "estimativa apertada": e o cartao de
     * permanencia zerado de proposito, com duas amostras reais no arquivo. Recusa.
     */
    private static void orcamentoValido(long orcamentoIntervaloMs) {
        if (orcamentoIntervaloMs <= 0L) {
            throw new IllegalArgumentException("orcamento de intervalo deve ser positivo");
        }
    }

    /**
     * Marco negativo nao e "sem marco": e um instante que nenhum zeramento produz,
     * porque {@code zerar} recusa instante menor ou igual a zero. Recusa com a mesma
     * mensagem do relatorio de sessoes, para o gesto do operador ter uma regra so.
     */
    private static void marcoValido(long inicioContagem) {
        if (inicioContagem < 0L) {
            throw new IllegalArgumentException("inicio de contagem invalido");
        }
    }

    private static Balde baldeNoInstante(List<Balde> baldes, long instante) {
        for (Balde balde : baldes) {
            if (instante >= balde.inicio && instante < balde.fim) {
                return balde;
            }
        }
        return null;
    }
}
