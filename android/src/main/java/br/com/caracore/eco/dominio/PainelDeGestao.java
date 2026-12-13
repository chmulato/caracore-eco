// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;

/** Retrato de visitas e alertas do intervalo selecionado. */
public final class PainelDeGestao {

    /** Filtro sem zona: a casa inteira. */
    public static final String TODAS_AS_ZONAS = null;

    public static final String ESTADO_NORMAL = "normal";
    public static final String ESTADO_ATENCAO = "atencao";
    public static final String ESTADO_EXCEDIDO = "excedido";

    /** O que o cartao de tempo devolve quando ainda nao ha visita fechada. */
    public static final String SEM_MEDIO = "sem visita fechada";

    private static final long MINUTO_MS = 60_000L;

    /** Uma pessoa nas duas listas. Tudo aqui ja e texto de tela. */
    public static final class Pessoa {
        public final String codigoTag;
        public final String rotulo;
        public final String onde;
        public final String horaEntrada;
        /** Null enquanto a visita esta aberta. */
        public final String horaSaida;
        public final String decorrido;
        public final String estado;
        public final boolean aberta;
        public final int emendas;
        public final boolean comAlerta;

        Pessoa(String codigoTag, String rotulo, String onde, String horaEntrada, String horaSaida,
                String decorrido, String estado, boolean aberta, int emendas, boolean comAlerta) {
            this.codigoTag = codigoTag;
            this.rotulo = rotulo;
            this.onde = onde;
            this.horaEntrada = horaEntrada;
            this.horaSaida = horaSaida;
            this.decorrido = decorrido;
            this.estado = estado;
            this.aberta = aberta;
            this.emendas = emendas;
            this.comAlerta = comAlerta;
        }

        /** A segunda linha da pessoa, ja montada para nao nascer na Activity. */
        public String detalhe() {
            StringBuilder sb = new StringBuilder();
            sb.append("entrou ").append(horaEntrada);
            if (!aberta) {
                sb.append(" | saiu ").append(horaSaida);
            }
            sb.append(" | ").append(decorrido);
            if (emendas > 0) {
                sb.append(" | ").append(emendas).append(" emenda(s)");
            }
            if (comAlerta) {
                sb.append(aberta ? " | aviso ativo" : " | teve aviso");
            }
            return sb.toString();
        }

        /**
         * A primeira linha da visita. O tempo decorrido fica de proposito fora
         * daqui: ele ja vem em {@link #detalhe()}, e na tela as duas linhas se
         * seguem -- "quem e" em cima, "o que o arquivo sabe" embaixo. Repetir o
         * numero na mesma linha de balcao e dar ao caixa dois pesos para a mesma
         * conta.
         */
        @Override
        public String toString() {
            return rotulo + " (" + onde + ") " + estado;
        }
    }

    /** Uma linha do resumo por zona. */
    public static final class ResumoZona {
        public final String codigo;
        public final String rotulo;
        public final int presentes;
        public final int visitas;
        public final String tempoMedio;

        ResumoZona(String codigo, String rotulo, int presentes, int visitas, String tempoMedio) {
            this.codigo = codigo;
            this.rotulo = rotulo;
            this.presentes = presentes;
            this.visitas = visitas;
            this.tempoMedio = tempoMedio;
        }

        public String linha() {
            return rotulo + ": " + presentes + " agora | " + visitas + " visita(s) | media " + tempoMedio;
        }
    }

    private final List<Pessoa> presentes;
    private final List<Pessoa> historico;
    private final List<ResumoZona> zonas;
    private final String tempoMedio;
    private final int alertasAtivos;
    private final long avulsas;
    private final long divergencias;
    private final boolean dormindo;

    private PainelDeGestao(List<Pessoa> presentes, List<Pessoa> historico, List<ResumoZona> zonas,
            String tempoMedio, int alertasAtivos, long avulsas, long divergencias, boolean dormindo) {
        this.presentes = Collections.unmodifiableList(presentes);
        this.historico = Collections.unmodifiableList(historico);
        this.zonas = Collections.unmodifiableList(zonas);
        this.tempoMedio = tempoMedio;
        this.alertasAtivos = alertasAtivos;
        this.avulsas = avulsas;
        this.divergencias = divergencias;
        this.dormindo = dormindo;
    }

    public static PainelDeGestao montar(List<Sessao> visitasDoRecorte, CatalogoTags catalogo,
            List<ZonaConfig> zonasConfig, List<Alerta> alertasAbertos, Set<String> alvosComAlerta,
            String zonaFiltro, TimeZone fuso, long agoraMs, long avulsas, long divergencias) {
        return montar(visitasDoRecorte, catalogo, zonasConfig, alertasAbertos, alvosComAlerta, zonaFiltro,
                fuso, agoraMs, avulsas, divergencias, false);
    }

    public static PainelDeGestao montar(List<Sessao> visitasDoRecorte, CatalogoTags catalogo,
            List<ZonaConfig> zonasConfig, List<Alerta> alertasAbertos, Set<String> alvosComAlerta,
            String zonaFiltro, TimeZone fuso, long agoraMs, long avulsas, long divergencias, boolean dormindo) {

        List<Sessao> visitas = new ArrayList<Sessao>();
        if (visitasDoRecorte != null) {
            for (int i = 0; i < visitasDoRecorte.size(); i++) {
                if (visitasDoRecorte.get(i) != null) {
                    visitas.add(visitasDoRecorte.get(i));
                }
            }
        }
        List<Alerta> abertos = new ArrayList<Alerta>();
        if (alertasAbertos != null) {
            for (int i = 0; i < alertasAbertos.size(); i++) {
                if (alertasAbertos.get(i) != null && alertasAbertos.get(i).estaAberto()) {
                    abertos.add(alertasAbertos.get(i));
                }
            }
        }
        List<ZonaConfig> configs = zonasConfig == null ? new ArrayList<ZonaConfig>()
                : new ArrayList<ZonaConfig>(zonasConfig);

        List<Sessao> naArea = separar(visitas, true);
        List<Sessao> jaForam = separar(visitas, false);
        Collections.sort(naArea, porMaisTempoNaArea(agoraMs));
        Collections.sort(jaForam, pelaSaidaMaisRecente());

        List<Pessoa> naCasa = new ArrayList<Pessoa>();
        for (int i = 0; i < naArea.size(); i++) {
            naCasa.add(descrever(naArea.get(i), catalogo, configs, alertaDe(naArea.get(i), abertos),
                    alvosComAlerta, fuso, agoraMs));
        }
        List<Pessoa> passadas = new ArrayList<Pessoa>();
        for (int i = 0; i < jaForam.size(); i++) {
            passadas.add(descrever(jaForam.get(i), catalogo, configs, alertaDe(jaForam.get(i), abertos),
                    alvosComAlerta, fuso, agoraMs));
        }

        List<ResumoZona> resumo = new ArrayList<ResumoZona>();
        for (int i = 0; i < configs.size(); i++) {
            ZonaConfig z = configs.get(i);
            if (z == null || (zonaFiltro != null && !zonaFiltro.equals(z.codigo()))) {
                continue;
            }
            int aqui = 0;
            int doRecorte = 0;
            List<Long> duracoes = new ArrayList<Long>();
            for (int j = 0; j < visitas.size(); j++) {
                Sessao s = visitas.get(j);
                if (!z.codigo().equals(s.codigoZona())) {
                    continue;
                }
                doRecorte++;
                if (s.estaFechada()) {
                    duracoes.add(Long.valueOf(s.duracaoMs(agoraMs)));
                } else {
                    aqui++;
                }
            }
            resumo.add(new ResumoZona(z.codigo(), z.rotulo(), aqui, doRecorte, mediaLegivel(duracoes)));
        }

        int alertasContados = 0;
        for (int i = 0; i < abertos.size(); i++) {
            if (zonaFiltro == null || pertenceAoRecorte(abertos.get(i), visitas, zonaFiltro)) {
                alertasContados++;
            }
        }

        return new PainelDeGestao(naCasa, passadas, resumo, tempoMedioDe(visitas, agoraMs),
                alertasContados, avulsas, divergencias, dormindo);
    }

    // ------------------------------------------------------------------ cartoes

    public int presentesAgora() {
        return presentes.size();
    }

    public int alertasAtivos() {
        return alertasAtivos;
    }

    /** Fechadas + abertas do recorte: quantas pessoas a casa atendeu na janela. */
    public int pessoasAtendidas() {
        return presentes.size() + historico.size();
    }

    public String tempoMedio() {
        return tempoMedio;
    }

    public List<Pessoa> presentes() {
        return presentes;
    }

    public List<Pessoa> historico() {
        return historico;
    }

    public List<ResumoZona> zonas() {
        return zonas;
    }

    public long avulsas() {
        return avulsas;
    }

    public long divergencias() {
        return divergencias;
    }

    public boolean estaDormindo() {
        return dormindo;
    }

    /** A faixa de sobra so aparece quando ha sobra: casa limpa nao pede olhar. */
    public boolean temAvisoDeSobra() {
        return avulsas > 0L || divergencias > 0L;
    }

    public String avisoDeSobra() {
        return "Registros sem visita no arquivo: " + avulsas + " | divergencias nesta abertura: "
                + divergencias + " | Confira a etiqueta.";
    }

    /**
     * Media do cartao sobre todas as visitas fechadas recebidas, inclusive as
     * fechadas por inferencia. O resumo do turno aplica seu proprio filtro.
     */
    public static String tempoMedioDe(List<Sessao> visitas, long agoraMs) {
        List<Long> duracoes = new ArrayList<Long>();
        for (int i = 0; visitas != null && i < visitas.size(); i++) {
            Sessao s = visitas.get(i);
            if (s != null && s.estaFechada()) {
                duracoes.add(Long.valueOf(s.duracaoMs(agoraMs)));
            }
        }
        return mediaLegivel(duracoes);
    }

    /** Hora do relogio no fuso dado, sem perguntar nada ao fuso do ambiente. */
    public static String relogioNoFuso(long instanteMs, TimeZone fuso) {
        int deslocamento = fuso == null ? (int) (TimeZone.getDefault().getOffset(instanteMs) / MINUTO_MS)
                : (int) (fuso.getOffset(instanteMs) / MINUTO_MS);
        return FormatadorTempo.rotuloDeMinuto(FormatadorTempo.minutoDoDia(instanteMs, deslocamento));
    }

    // ------------------------------------------------------------------ miudo

    private static List<Sessao> separar(List<Sessao> visitas, boolean soAbertas) {
        List<Sessao> fora = new ArrayList<Sessao>();
        for (int i = 0; i < visitas.size(); i++) {
            Sessao s = visitas.get(i);
            if (s.estaFechada() != soAbertas) {
                fora.add(s);
            }
        }
        return fora;
    }

    /**
     * A ordem pedida na tela e "quem esta ha mais tempo na area primeiro". Comparar
     * o texto formatado ("1 h" contra "58 min") ordenaria por dicionario, entao a
     * ordem nasce do milissegundo da sessao e o texto so veste depois.
     */
    private static Comparator<Sessao> porMaisTempoNaArea(final long agoraMs) {
        return new Comparator<Sessao>() {
            @Override
            public int compare(Sessao a, Sessao b) {
                return Long.compare(b.duracaoMs(agoraMs), a.duracaoMs(agoraMs));
            }
        };
    }

    private static Comparator<Sessao> pelaSaidaMaisRecente() {
        return new Comparator<Sessao>() {
            @Override
            public int compare(Sessao a, Sessao b) {
                return Long.compare(b.saidaEm(), a.saidaEm());
            }
        };
    }

    private static Pessoa descrever(Sessao s, CatalogoTags catalogo, List<ZonaConfig> configs, Alerta alerta,
            Set<String> alvosComAlerta, TimeZone fuso, long agoraMs) {
        CatalogoTags.Registro r = catalogo == null ? null : catalogo.buscar(s.codigoTag());
        String nome = r != null && temTexto(r.rotulo) ? r.rotulo.trim()
                : (temTexto(s.codigoObjeto()) ? s.codigoObjeto().trim() : s.codigoTag());
        String codigo = temTexto(s.codigoObjeto()) ? s.codigoObjeto().trim() : s.codigoTag();
        String onde = rotuloDaZona(s.codigoZona(), configs) + " / " + s.unidade().rotulo() + " " + codigo;
        boolean teveAlerta = alvosComAlerta != null && (alvosComAlerta.contains("sessao:" + s.idLocal())
                || alvosComAlerta.contains("revisao:" + s.idLocal()));
        return new Pessoa(s.codigoTag(), nome, onde, relogioNoFuso(s.entradaEm(), fuso),
                s.estaFechada() ? relogioNoFuso(s.saidaEm(), fuso) : null,
                FormatadorTempo.deMs(s.duracaoMs(agoraMs)), estadoDe(s, alerta),
                !s.estaFechada(), s.contadorEmendas(), s.estaFechada() ? teveAlerta : alerta != null);
    }

    private static String estadoDe(Sessao s, Alerta alerta) {
        if (alerta != null) {
            return paraTela(alerta.nivel());
        }
        return s.estado() == EstadoSessao.AGUARDANDO_CONFIRMACAO ? ESTADO_ATENCAO : ESTADO_NORMAL;
    }

    private static String paraTela(NivelAlerta nivel) {
        if (nivel == NivelAlerta.CRITICO || nivel == NivelAlerta.EXTREMO) {
            return ESTADO_EXCEDIDO;
        }
        if (nivel == NivelAlerta.AVISO || nivel == NivelAlerta.REVISAO) {
            return ESTADO_ATENCAO;
        }
        return ESTADO_NORMAL;
    }

    /** O alerta mais severo que fala desta visita (alvo {@code sessao:} ou {@code revisao:}). */
    private static Alerta alertaDe(Sessao s, List<Alerta> abertos) {
        String alvo = "sessao:" + s.idLocal();
        String revisao = "revisao:" + s.idLocal();
        Alerta mais = null;
        for (int i = 0; i < abertos.size(); i++) {
            Alerta a = abertos.get(i);
            String id = a.identificadorAlvo() == null ? "" : a.identificadorAlvo();
            if (!alvo.equals(id) && !revisao.equals(id)) {
                continue;
            }
            if (mais == null || (ESTADO_EXCEDIDO.equals(paraTela(a.nivel()))
                    && !ESTADO_EXCEDIDO.equals(paraTela(mais.nivel())))) {
                mais = a;
            }
        }
        return mais;
    }

    private static boolean pertenceAoRecorte(Alerta a, List<Sessao> visitas, String zona) {
        String alvo = a.identificadorAlvo();
        if (("ocupacao:" + zona).equals(alvo)) {
            return true;
        }
        for (int i = 0; i < visitas.size(); i++) {
            String id = visitas.get(i).idLocal();
            if (("sessao:" + id).equals(alvo) || ("revisao:" + id).equals(alvo)) {
                return true;
            }
        }
        return false;
    }

    private static ZonaConfig zonaDe(String codigo, List<ZonaConfig> configs) {
        for (int i = 0; i < configs.size(); i++) {
            if (codigo != null && codigo.equals(configs.get(i).codigo())) {
                return configs.get(i);
            }
        }
        return null;
    }

    private static String rotuloDaZona(String codigo, List<ZonaConfig> configs) {
        ZonaConfig z = zonaDe(codigo, configs);
        return z != null && temTexto(z.rotulo()) ? z.rotulo().trim()
                : (temTexto(codigo) ? codigo : "sem zona");
    }

    private static String mediaLegivel(List<Long> duracoesMs) {
        if (duracoesMs.isEmpty()) {
            return SEM_MEDIO;
        }
        return FormatadorTempo.deMs((long) EstatisticaResidencia.media(duracoesMs));
    }

    private static boolean temTexto(String valor) {
        return valor != null && valor.trim().length() > 0;
    }
}
