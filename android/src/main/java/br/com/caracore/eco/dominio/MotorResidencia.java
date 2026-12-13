// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Motor de tempo de residencia. Recebe leituras brutas, mantem uma maquina de
 * histerese por (tag, zona) e traduz as transicoes confirmadas em sessoes:
 * abertura, saida, perda, recuperacao, emenda e invalidacao manual.
 *
 * O que este arquivo decide, em ordem de importancia:
 *
 * 1. Uma visita e uma sessao, nao duas. Se a tag sumiu e voltou dentro da
 *    tolerancia de emenda, a sessao fechada e reaberta. Cada emenda contada e
 *    um falso-positivo de saida a menos na estatistica e uma pista de que a
 *    janela de saida esta curta demais.
 * 2. Silencio nunca fecha sessao. PERDA abre o estado AGUARDANDO_CONFIRMACAO.
 *    Quem fecha, nesse caso, e o operador ou a politica de fechamento inferido,
 *    explicitamente ligada e rotulada como chute.
 * 3. Tag fora do catalogo nao vira cliente. Vira leitura avulsa, que fica no
 *    banco como ruido e nao entra em media nenhuma.
 * 4. Zona de tipo PONTO nao abre nem fecha visita: fatia o tempo de residencia
 *    nos termos da equacao 4.5 do TCC.
 *
 * Nenhum import de Android aqui de proposito: o motor roda no celular, no teste
 * unitario e no replay de bancada com o mesmo byte-code.
 */
public final class MotorResidencia {

    private static final int MEMORIA_EMENDA = 64;

    private final Map<String, ZonaConfig> zonas = new LinkedHashMap<String, ZonaConfig>();
    private final Map<String, RastreadorPresenca> rastreadores = new LinkedHashMap<String, RastreadorPresenca>();
    private final Map<String, Sessao> abertasPorTag = new LinkedHashMap<String, Sessao>();
    private final Map<String, Sessao> fechadasRecentesPorTag = new LinkedHashMap<String, Sessao>();
    private final List<Sessao> historico = new ArrayList<Sessao>();

    private final CatalogoTags catalogo;
    private final PoliticaSessao politica;
    private final OuvidorDoMotor ouvidor;
    private ModoOperacao modoOperacao = ModoOperacao.restaurar(null);

    private long proximoId = 1L;
    private long ultimaAmostragemEm = -1L;

    private long contadorLeituras;
    private long contadorRejeitadas;
    private long contadorAvulsas;
    private long contadorEmendas;
    private long contadorDivergencias;

    public MotorResidencia(CatalogoTags catalogo, PoliticaSessao politica, OuvidorDoMotor ouvidor) {
        if (catalogo == null || politica == null || ouvidor == null) {
            throw new IllegalArgumentException("catalogo, politica e ouvidor sao obrigatorios");
        }

        this.catalogo = catalogo;
        this.politica = politica;
        this.ouvidor = ouvidor;
    }

    // ------------------------------------------------------------------ configuracao

    public void adicionarZona(ZonaConfig zona) {
        zonas.put(zona.codigo(), zona);
    }

    public ZonaConfig zona(String codigo) {
        return codigo == null ? null : zonas.get(codigo);
    }

    public List<ZonaConfig> zonas() {
        return Collections.unmodifiableList(new ArrayList<ZonaConfig>(zonas.values()));
    }

    public CatalogoTags catalogo() {
        return catalogo;
    }

    public PoliticaSessao politica() {
        return politica;
    }

    /**
     * Reconfigura uma zona em voo. As maquinas de histerese daquela zona sao
     * descartadas e recomecam do zero: medio ajustar um limiar com o recinto
     * cheio e nao querer herdar decisoes velhas da parametrizacao antiga. As
     * sessoes abertas continuam as mesmas, só passam a ser julgadas pela nova
     * janela.
     */
    public void reconfigurarZona(ZonaConfig novaZona) {
        exigeAcordado();
        zonas.put(novaZona.codigo(), novaZona);
        List<String> chaves = new ArrayList<String>(rastreadores.keySet());
        for (String chave : chaves) {
            if (chave.endsWith('@' + novaZona.codigo())) {
                rastreadores.remove(chave);
            }
        }
    }

    // ------------------------------------------------------------------ recomposicao depois de reinicio

    /**
     * Devolve ao motor uma visita que veio do arquivo, depois de reinicio do
     * aparelho ou de processo morto. Nao emite transicao nem chama o ouvidor:
     * o fato ja esta gravado, e reanunciar seria duplicar a prova de radio.
     *
     * O que uma visita carregada nao recupera sao as maquinas de histerese:
     * quem tinha sinal no instante em que o app caiu precisa de novo as
     * amostras da janela para reafirmar a zona, e isso esta certo -- a janela e
     * o custo de afirmar. Tampouco se escreve aqui um avistamento novo: o
     * ultimo avistamento continua o que o arquivo guarda, porque dizer que a
     * tag foi vista agora seria apagar justamente o buraco de sinal que a tela
     * de revisao precisa mostrar. Uma saida manual, porem, pode fechar a visita
     * aberta mesmo antes de o radio reafirmar a presenca.
     */
    public void reAdotar(Sessao s, long agora) {
        exigeAcordado();
        registrarIdVisto(s.idLocal());
        modoOperacao.registrarSessao(s.idLocal());
        if (s.estaFechada()) {
            guardarParaEmenda(s.codigoTag(), s);
        } else {
            abertasPorTag.put(s.codigoTag(), s);
        }
    }

    /**
     * O proximo id local nunca pode repetir uma visita que ja esta no arquivo:
     * `id_local` e unico no DDL e e o que o operador ve na tela. Um reinicio
     * com tabela cheia comecando em S1 ia esbarrar na primeira entrada do
     * turno e perder a escrita.
     *
     * Publico porque a recomposicao tem de chamar com toda visita do arquivo, nao
     * so com as que voltam para a memoria: uma fechada fora da janela de emenda nao
     * e adotada, mas o numero dela continua queimado.
     */
    public void registrarIdVisto(String idLocal) {
        long digito = 0L;
        for (int i = 0; i < idLocal.length(); i++) {
            char c = idLocal.charAt(i);
            if (c >= '0' && c <= '9') {
                digito = digito * 10L + (long) (c - '0');
            }
        }
        if (digito >= proximoId) {
            proximoId = digito + 1L;
        }
    }

    // ------------------------------------------------------------------ via de dados

    /** Alimenta o motor com uma leitura de radio. Leitura manual tem metodo proprio. */
    public List<Transicao> registrar(Leitura leitura) {
        contadorLeituras++;
        if (modoOperacao.estaDormindo()) {
            contadorRejeitadas++;
            ouvidor.leituraRejeitada(leitura, "operacao em modo dormir");
            return Collections.emptyList();
        }
        ZonaConfig zona = zonas.get(leitura.codigoZona());
        if (zona == null) {
            contadorRejeitadas++;
            ouvidor.leituraRejeitada(leitura, "zona desconhecida: " + leitura.codigoZona());
            return Collections.emptyList();
        }
        if (leitura.atrasoEntregaMs() > politica.atrasoMaximoAceitoDeAmostraMs()) {
            contadorRejeitadas++;
            ouvidor.leituraRejeitada(leitura, "amostra entregue com " + leitura.atrasoEntregaMs()
                    + " ms de atraso, acima do teto de " + politica.atrasoMaximoAceitoDeAmostraMs() + " ms");
            return Collections.emptyList();
        }

        Sessao aberta = abertasPorTag.get(leitura.codigoTag());
        if (aberta != null) {
            long avistamentoAnterior = aberta.ultimoAvistamentoEm();
            aberta.avistadoEm(leitura.instanteCaptura());
            if (aberta.ultimoAvistamentoEm() != avistamentoAnterior) {
                long pausasAntesDoSinal = modoOperacao.pausaAlertasDaSessao(aberta.idLocal(),
                        leitura.instanteCaptura());
                modoOperacao.sinalVisto(aberta.idLocal(), leitura.instanteCaptura());
                if (pausasAntesDoSinal > 0L) {
                    ouvidor.modoSonoAlterado(modoOperacao.serializar(), leitura.instanteCaptura());
                }
            }
        }

        RastreadorPresenca rastreador = rastreadorDe(leitura.codigoTag(), zona);
        List<Transicao> emitidas = rastreador.registrar(leitura);
        for (Transicao t : emitidas) {
            aplicar(t, rastreador);
        }
        return emitidas;
    }

    /**
     * Tic-tac do motor. Precisa ser chamado com o relogio andando, mesmo sem
     * leitura nenhuma, porque perda de sinal, deriva e amostragem do inventario
     * sao afirmadas por tempo, nao por amostra.
     */
    public List<Transicao> inspecionarTempo(long agora) {
        List<Transicao> todas = new ArrayList<Transicao>();
        if (!modoOperacao.estaDormindo()) {
            for (RastreadorPresenca r : new ArrayList<RastreadorPresenca>(rastreadores.values())) {
                List<Transicao> emitidas = r.inspecionarTempo(agora);
                for (Transicao t : emitidas) {
                    aplicar(t, r);
                }
                todas.addAll(emitidas);
            }
            checarTetos(agora);
        }
        podarFechadasRecentes(agora);
        amostrarInventario(agora);
        ouvidor.cicloProcessado(agora, todas);
        return todas;
    }

    // ------------------------------------------------------------------ via do operador

    /** O operador viu chegar. Vale mesmo com tag fora do catalogo. */
    public Transicao marcarEntradaManual(String codigoTag, String codigoZona, long agora) {
        exigeAcordado();
        ZonaConfig zona = exigeZona(codigoZona);
        RastreadorPresenca r = rastreadorDe(codigoTag, zona);
        Transicao t = r.marcarEntradaManual(agora);
        aplicar(t, r);
        return t;
    }

    public Transicao marcarSaidaManual(String codigoTag, long agora) {
        exigeAcordado();
        Sessao aberta = abertasPorTag.get(codigoTag);
        if (aberta == null) {
            return Transicao.nenhuma(codigoTag + "@manual", agora, "sessao desta tag ja estava fechada");
        }
        ZonaConfig zona = exigeZona(aberta.codigoZona());
        RastreadorPresenca r = rastreadorDe(codigoTag, zona);
        Transicao t = r.marcarSaidaManualComSessaoAberta(agora);
        aplicar(t, r);
        return t;
    }

    /** Atalho da tela: fechar pela unidade, sem saber o codigo da tag. */
    public List<Transicao> marcarSaidaPorUnidade(String codigoObjeto, long agora) {
        exigeAcordado();
        List<Transicao> feitas = new ArrayList<Transicao>();
        for (Sessao s : new ArrayList<Sessao>(abertasPorTag.values())) {
            if (codigoObjeto.equals(s.codigoObjeto())) {
                feitas.add(marcarSaidaManual(s.codigoTag(), agora));
            }
        }
        return feitas;
    }

    /**
     * O operador disse que aquilo nao foi uma visita. A sessao sai do inventario
     * e seus segmentos fecham no ultimo avistamento, sem fabricar uma transicao
     * de saida nem notificar o ouvidor como visita fechada.
     */
    public boolean anularSessao(String idLocal, String motivo) {
        exigeAcordado();
        Sessao aberta = abertasPorTag.remove(idLocalToTag(idLocal));
        if (aberta != null) {
            aberta.invalidar(motivo);
            contadorDivergencias++;
            limparPausaDaSessao(aberta.idLocal(), aberta.ultimoAvistamentoEm());
            return true;
        }
        for (Sessao s : historico) {
            if (s.idLocal().equals(idLocal)) {
                s.invalidar(motivo);
                limparPausaDaSessao(s.idLocal(), s.ultimoAvistamentoEm());
                return true;
            }
        }
        return false;
    }

    /** Entra no sono global sem fechar nem alterar as visitas em curso. */
    public boolean dormir(long agora) {
        if (!modoOperacao.dormir(agora, abertasPorTag.values())) {
            return false;
        }
        ouvidor.modoSonoAlterado(modoOperacao.serializar(), agora);
        return true;
    }

    /** Acorda e retoma todos os relogios operacionais a partir do ponto pausado. */
    public boolean acordar(long agora) {
        if (!modoOperacao.estaDormindo()) {
            return false;
        }
        long pausaMs = modoOperacao.duracaoSono(agora);
        if (!modoOperacao.acordar(agora, abertasPorTag.values())) {
            return false;
        }
        for (RastreadorPresenca rastreador : rastreadores.values()) {
            rastreador.deslocarRelogioPausado(pausaMs);
        }
        ouvidor.modoSonoAlterado(modoOperacao.serializar(), agora);
        return true;
    }

    /** Recompõe o modo global e seus relogios a partir da chave de configuracao existente. */
    public void restaurarModoSono(String estadoSerializado) {
        ModoOperacao restaurado = ModoOperacao.restaurar(estadoSerializado);
        Set<String> idsValidos = new LinkedHashSet<String>();
        for (Sessao sessao : abertasPorTag.values()) {
            idsValidos.add(sessao.idLocal());
        }
        for (Sessao sessao : fechadasRecentesPorTag.values()) {
            idsValidos.add(sessao.idLocal());
        }
        restaurado.reterSessoes(idsValidos);
        modoOperacao = restaurado;
    }

    public boolean estaDormindo() {
        return modoOperacao.estaDormindo();
    }

    public Map<String, Long> pausasAlertas(long agora) {
        return modoOperacao.pausasAlertas(agora, abertasPorTag.values());
    }

    public Map<String, Long> pausasDesdeUltimoSinal(long agora) {
        return modoOperacao.pausasDesdeUltimoSinal(agora, abertasPorTag.values());
    }

    // ------------------------------------------------------------------ leitura de estado

    public Inventario inventarioAtual(long agora, String codigoZona) {
        List<Sessao> emZona = new ArrayList<Sessao>();
        int emCurso = 0;
        int pendentes = 0;
        for (Sessao s : abertasPorTag.values()) {
            if (codigoZona != null && !codigoZona.equals(s.codigoZona())) {
                continue;
            }
            emZona.add(s);
            if (s.estado() == EstadoSessao.AGUARDANDO_CONFIRMACAO) {
                pendentes++;
            } else {
                emCurso++;
            }
        }
        return new Inventario(agora, codigoZona == null ? "TODAS" : codigoZona, emCurso, pendentes, emZona);
    }

    public List<Sessao> abertas() {
        return Collections.unmodifiableList(new ArrayList<Sessao>(abertasPorTag.values()));
    }

    /** Todo fechamento conhecido pelo motor, na ordem em que fechou. */
    public List<Sessao> historicoFechado() {
        return Collections.unmodifiableList(historico);
    }

    public Sessao sessaoDaTag(String codigoTag) {
        return abertasPorTag.get(codigoTag);
    }

    public RastreadorPresenca rastreador(String codigoTag, String codigoZona) {
        ZonaConfig zona = zonas.get(codigoZona);
        if (zona == null) {
            return null;
        }
        return rastreadores.get(codigoTag.toUpperCase() + '@' + zona.codigo());
    }

    public long contadorLeituras() {
        return contadorLeituras;
    }

    public long contadorRejeitadas() {
        return contadorRejeitadas;
    }

    public long contadorAvulsas() {
        return contadorAvulsas;
    }

    public long contadorEmendas() {
        return contadorEmendas;
    }

    public long contadorDivergencias() {
        return contadorDivergencias;
    }

    // ------------------------------------------------------------------ aplicacao das transicoes

    private void aplicar(Transicao t, RastreadorPresenca rastreador) {
        if (t.tipo() == TipoTransicao.NENHUMA) {
            return;
        }
        ouvidor.transicao(t);
        ZonaConfig zona = rastreador.zona();
        String tag = rastreador.codigoTag();
        switch (t.tipo()) {
            case ENTRADA:
                if (zona.ehArea()) {
                    abrirOuEmendar(tag, zona, t);
                } else {
                    tratarPonto(t, tag, zona, TipoTransicao.ENTRADA);
                }
                break;
            case SAIDA:
                if (zona.ehArea()) {
                    fechar(tag, t);
                } else {
                    tratarPonto(t, tag, zona, TipoTransicao.SAIDA);
                }
                break;
            case PERDA:
                suspender(tag, t);
                break;
            case RECUPERACAO:
                retomar(tag, t);
                break;
            default:
                break;
        }
    }

    private void abrirOuEmendar(String tag, ZonaConfig zona, Transicao t) {
        if (abertasPorTag.containsKey(tag)) {
            if (!politica.permitirSobreposicao()) {
                // Reentrada sem saida: a maquina achou que tinha saido e nao saido,
                // ou disse duas vezes a mesma coisa. A visita continua a mesma, e o
                // contador de emendas e o termometro de que a janela esta curta.
                Sessao jaAberta = abertasPorTag.get(tag);
                jaAberta.contarEmendaDeReafirmacao();
                contadorEmendas++;
                ouvidor.sessaoEmendada(jaAberta, t);
                return;
            }
        }
        CatalogoTags.Registro registro = catalogo.buscarAtiva(tag);
        if (registro == null && politica.abrirSomenteComCatalogo()) {
            contadorAvulsas++;
            ouvidor.leituraAvulsa(Leitura.ble(tag, zona.codigo(), t.rssiUltimo(), t.instanteFato(),
                    "motor"), "tag sem cadastro ativo no catalogo");
            return;
        }
        Sessao fechadaRecente = fechadasRecentesPorTag.get(tag);
        if (fechadaRecente != null && politica.toleranciaEmendaMs() > 0L
                && t.instanteFato() - fechadaRecente.saidaEm() <= politica.toleranciaEmendaMs()) {
            fechadasRecentesPorTag.remove(tag);
            fechadaRecente.reabrirParaEmenda(t.instanteFato());
            // A saida retractada ja fechou o termo da area com fim gravado, entao a
            // reafirmacao abre um termo novo. Sem esta linha os segundos observados
            // depois da emenda ficam sem termo na equacao 4.5, e a prova de ida e
            // volta chama isso de presenca observada sem termo de zona.
            fechadaRecente.mudarParaZona(zona.codigo(), zona.rotulo(), t.instanteFato());
            modoOperacao.registrarSessao(fechadaRecente.idLocal());
            abertasPorTag.put(tag, fechadaRecente);
            historico.remove(fechadaRecente);
            contadorEmendas++;
            ouvidor.sessaoEmendada(fechadaRecente, t);
            return;
        }
        String objeto = registro != null ? registro.codigoObjeto : tag;
        UnidadeSessao unidade = registro != null ? registro.unidade : UnidadeSessao.COMANDA;
        Sessao nova = new Sessao("S" + (proximoId++), tag, zona.codigo(), unidade, objeto, t.instanteFato(),
                t.confianca(), t.motivo());
        // O recinto tambem e um termo da equacao 4.5. Abrir o segmento da area na
        // entrada e o que faz a soma dos segmentos bater com T_res exatamente,
        // mesmo quando nao existe nenhum ponto intermediario cadastrado.
        nova.mudarParaZona(zona.codigo(), zona.rotulo(), t.instanteFato());
        modoOperacao.registrarSessao(nova.idLocal());
        abertasPorTag.put(tag, nova);
        ouvidor.sessaoAberta(nova, t);
    }

    private void fechar(String tag, Transicao t) {
        Sessao aberta = abertasPorTag.remove(tag);
        if (aberta == null) {
            contadorDivergencias++;
            ouvidor.saidaSemSessao(t);
            return;
        }
        aberta.fechar(t.instanteFato(), t.confianca(), t.motivo());
        guardarParaEmenda(tag, aberta);
        historico.add(aberta);
        ouvidor.sessaoFechada(aberta, t);
    }

    private void tratarPonto(Transicao t, String tag, ZonaConfig zona, TipoTransicao tipo) {
        Sessao aberta = abertasPorTag.get(tag);
        if (aberta == null) {
            contadorAvulsas++;
            ouvidor.leituraAvulsa(Leitura.ble(tag, zona.codigo(), t.rssiUltimo(), t.instanteFato(), "motor"),
                    "ponto " + zona.codigo() + " visto sem sessao aberta na area");
            return;
        }
        if (tipo == TipoTransicao.ENTRADA) {
            aberta.mudarParaZona(zona.codigo(), zona.rotulo(), t.instanteFato());
        } else {
            // Voltou para o recinto: fecha o ponto e reabre o segmento da area. E
            // isso que faz a soma dos segmentos ser o T_res, sem buraco no meio.
            aberta.fecharSegmentoAtualEm(t.instanteFato());
            ZonaConfig area = zonas.get(aberta.codigoZona());
            if (area != null) {
                aberta.mudarParaZona(area.codigo(), area.rotulo(), t.instanteFato());
            }
        }
    }

    private void suspender(String tag, Transicao t) {
        Sessao aberta = abertasPorTag.get(tag);
        if (aberta == null) {
            return;
        }
        aberta.suspenderPorPerdaDeSinal(t.instanteFato());
        ouvidor.sessaoSuspensa(aberta, t);
    }

    private void retomar(String tag, Transicao t) {
        Sessao aberta = abertasPorTag.get(tag);
        if (aberta == null) {
            return;
        }
        aberta.retomar(t.instanteFato());
        ouvidor.sessaoRetomada(aberta, t);
    }

    private void checarTetos(long agora) {
        for (Sessao s : new ArrayList<Sessao>(abertasPorTag.values())) {
            ZonaConfig zona = zonas.get(s.codigoZona());
            if (zona == null) {
                continue;
            }
            long pausa = modoOperacao.pausaAlertasDaSessao(s.idLocal(), agora);
            if (s.duracaoAlertaMs(agora, pausa) > zona.tetoSessaoMs()
                    && s.estado() == EstadoSessao.EM_CURSO) {
                s.suspenderPorPerdaDeSinal(agora);
                s.setObservacao("acima do teto de " + zona.tetoSessaoMs() + " ms da zona " + zona.codigo());
                ouvidor.sessaoAcimaDoTeto(s, agora);
            }
        }
    }

    // ------------------------------------------------------------------ util internals

    private RastreadorPresenca rastreadorDe(String codigoTag, ZonaConfig zona) {
        String chave = codigoTag.toUpperCase() + '@' + zona.codigo();
        RastreadorPresenca r = rastreadores.get(chave);
        if (r == null) {
            r = new RastreadorPresenca(codigoTag, zona);
            rastreadores.put(chave, r);
        }
        return r;
    }

    private ZonaConfig exigeZona(String codigoZona) {
        ZonaConfig zona = zonas.get(codigoZona);
        if (zona == null) {
            throw new IllegalArgumentException("zona nao cadastrada: " + codigoZona);
        }
        return zona;
    }

    private void exigeAcordado() {
        if (modoOperacao.estaDormindo()) {
            throw new IllegalStateException("operacao em modo dormir; acorde antes de continuar");
        }
    }

    private void guardarParaEmenda(String tag, Sessao fechada) {
        while (fechadasRecentesPorTag.size() >= MEMORIA_EMENDA) {
            String maisVelha = fechadasRecentesPorTag.keySet().iterator().next();
            Sessao removida = fechadasRecentesPorTag.remove(maisVelha);
            limparPausaDaSessao(removida.idLocal(), fechada.saidaEm());
        }
        fechadasRecentesPorTag.put(tag, fechada);
    }

    private void podarFechadasRecentes(long agora) {
        if (politica.toleranciaEmendaMs() <= 0L) {
            for (Sessao sessao : fechadasRecentesPorTag.values()) {
                limparPausaDaSessao(sessao.idLocal(), agora);
            }
            fechadasRecentesPorTag.clear();
            return;
        }
        long corte = agora - politica.toleranciaEmendaMs();
        List<String> vencidas = new ArrayList<String>();
        for (Map.Entry<String, Sessao> e : fechadasRecentesPorTag.entrySet()) {
            if (e.getValue().saidaEm() < corte) {
                vencidas.add(e.getKey());
            }
        }
        for (String tag : vencidas) {
            Sessao removida = fechadasRecentesPorTag.remove(tag);
            limparPausaDaSessao(removida.idLocal(), agora);
        }
    }

    private void limparPausaDaSessao(String idLocal, long agora) {
        if (modoOperacao.removerSessao(idLocal)) {
            ouvidor.modoSonoAlterado(modoOperacao.serializar(), agora);
        }
    }

    private void amostrarInventario(long agora) {
        if (ultimaAmostragemEm < 0L) {
            ultimaAmostragemEm = agora;
            return;
        }
        if (agora - ultimaAmostragemEm < politica.intervaloAmostragemInventarioMs()) {
            return;
        }
        ultimaAmostragemEm = agora;
        for (ZonaConfig zona : zonas.values()) {
            if (!zona.ehArea()) {
                continue;
            }
            ouvidor.inventarioAmostrado(inventarioAtual(agora, zona.codigo()));
        }
    }

    private List<ZonaConfig> zonasDeAcompanhamento() {
        List<ZonaConfig> todas = new ArrayList<ZonaConfig>();
        for (ZonaConfig z : zonas.values()) {
            if (z.ehArea()) {
                todas.add(z);
            }
        }
        return todas;
    }

    private String idLocalToTag(String idLocal) {
        for (Sessao s : abertasPorTag.values()) {
            if (s.idLocal().equals(idLocal)) {
                return s.codigoTag();
            }
        }
        return idLocal;
    }
}
