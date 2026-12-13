// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dados;

import br.com.caracore.eco.dominio.Alerta;
import br.com.caracore.eco.dominio.CatalogoTags;
import br.com.caracore.eco.dominio.Confianca;
import br.com.caracore.eco.dominio.MotorResidencia;
import br.com.caracore.eco.dominio.NivelAlerta;
import br.com.caracore.eco.dominio.OuvidorDoMotor;
import br.com.caracore.eco.dominio.PeriodoOperacao;
import br.com.caracore.eco.dominio.PoliticaSessao;
import br.com.caracore.eco.dominio.RegraAlerta;
import br.com.caracore.eco.dominio.Sessao;
import br.com.caracore.eco.dominio.Tecnologia;
import br.com.caracore.eco.dominio.TipoTransicao;
import br.com.caracore.eco.dominio.Transicao;
import br.com.caracore.eco.dominio.UnidadeSessao;
import br.com.caracore.eco.dominio.ZonaConfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/**
 * Recomposicao: o que o arquivo devolve em objetos do dominio.
 *
 * Este e o lado que da valor ao arquivo. Um banco que so aceita escrita e um
 * gasto em disco; a promessa de auditabilidade (secao 9.5 do documento de
 * alinhamento) so existe se, dado um instante, der para reconstruir a conta que
 * a tela mostrou naquele instante sem perguntar nada a uma memoria que ja morreu.
 *
 * O metodo e deliberateo: nada aqui recebe um numero "porque a coluna diz que
 * eh assim". O que se faz e reexecutar nos objetos os mesmos metodos do dominio
 * que o motor executou ao vivo, alimentados pelos fatos gravados. Assim a
 * recomposicao e um segundo caminho para o mesmo numero, e se o caminho do
 * arquivo e o caminho da memoria divergirem, a divergencia aparece como falha
 * de prova em vez de ficar escondida atras de um setter que copia coluna por
 * coluna. Copiar coluna por coluna produziria um verde que nao prova nada.
 *
 * Nada de import de Android aqui, de proposito: e o que permite a bancada
 * (ferramentas/validar-camada-dados.bat) conferir a recomposicao inteira contra
 * SQLite de escritorio, sem aparelho e sem Gradle.
 */
public final class RecomposerBanco {

    /**
     * O retrato do banco num instante. Os campos sao publicos e finais porque
     * isto e um saco de leitura: quem recebe monta o motor, e o saco nao decide
     * nada.
     */
    public static final class Acervo {
        public final List<ZonaConfig> zonas;
        public final List<PeriodoOperacao> periodos;
        public final List<RegraAlerta> regras;
        public final CatalogoTags catalogo;
        public final PoliticaSessao politica;
        public final Map<String, String> config;
        public final List<Sessao> abertas;
        public final List<Sessao> fechadasRecentes;
        public final List<Alerta> alertasAbertos;

        Acervo(List<ZonaConfig> zonas, List<PeriodoOperacao> periodos, List<RegraAlerta> regras,
                CatalogoTags catalogo, PoliticaSessao politica, Map<String, String> config,
                List<Sessao> abertas, List<Sessao> fechadasRecentes, List<Alerta> alertasAbertos) {
            this.zonas = Collections.unmodifiableList(zonas);
            this.periodos = Collections.unmodifiableList(periodos);
            this.regras = Collections.unmodifiableList(regras);
            this.catalogo = catalogo;
            this.politica = politica;
            this.config = Collections.unmodifiableMap(config);
            this.abertas = Collections.unmodifiableList(abertas);
            this.fechadasRecentes = Collections.unmodifiableList(fechadasRecentes);
            this.alertasAbertos = Collections.unmodifiableList(alertasAbertos);
        }

        /** Uma linha para a tela dizer o que o app carregou do arquivo ao ligar. */
        public String resumo() {
            return "zonas=" + zonas.size() + " turnos=" + periodos.size() + " regras=" + regras.size()
                    + " tags=" + catalogo.tamanho() + " abertas=" + abertas.size()
                    + " fechadasNaJanelaDeEmenda=" + fechadasRecentes.size()
                    + " alertasVivos=" + alertasAbertos.size() + " config=" + config.size();
        }
    }

    private final Executor exec;

    public RecomposerBanco(Executor exec) {
        if (exec == null) {
            throw new IllegalArgumentException("executor obrigatorio");
        }
        this.exec = exec;
    }

    // ------------------------------------------------------------------ a foto inteira

    public Acervo recompor(long agora) {
        List<ZonaConfig> zonas = carregarZonas();
        List<PeriodoOperacao> periodos = carregarPeriodos();
        List<RegraAlerta> regras = carregarRegras();
        CatalogoTags catalogo = carregarCatalogo();
        Map<String, String> config = carregarConfig();
        PoliticaSessao politica = politicaDeConfig(config);
        return new Acervo(zonas, periodos, regras, catalogo, politica, config,
                sessoesComEstado(agora, true), sessoesFechadasNaJanelaDeEmenda(agora, politica),
                carregarAlertasAbertos());
    }

    /**
     * Monta um motor do zero a partir do arquivo: zonas, catalogo e politica
     * voltam, e as visitas em curso voltam dentro do proprio motor, no estado
     * em que estavam. O aparelho nao sabe de memoria nenhuma anterior a esta
     * chamada.
     *
     * Quem escolhe o ouvidor e o chamador, e isso e a pergunta da banca de
     * dados: com OuvidorDoMotor.NADA a recomposicao so le (a tela de revisao
     * acorda muda); com o ProjetorBanco ela volta a escrever, e ai da para
     * provar que a primeira amostra depois do reinicio nao inventa visita nova.
     */
    public MotorResidencia motorRecomposto(long agora, OuvidorDoMotor ouvidor) {
        Acervo acervo = recompor(agora);
        PoliticaSessao politica = acervo.politica;
        MotorResidencia motor = new MotorResidencia(acervo.catalogo, politica, ouvidor);
        for (int i = 0; i < acervo.zonas.size(); i++) {
            motor.adicionarZona(acervo.zonas.get(i));
        }
        for (int i = 0; i < acervo.abertas.size(); i++) {
            Sessao volta = acervo.abertas.get(i);
            motor.reAdotar(volta, agora);
            // A memoria adotou e o arquivo ja tinha: sem este aviso, quem escreve
            // trata o trecho restaurado como se fosse novo e o duplica.
            ouvidor.sessaoRestaurada(volta);
        }
        for (int i = 0; i < acervo.fechadasRecentes.size(); i++) {
            // Fechada dentro da janela de emenda volta para a memoria do lado
            // certo: quem reAdotar ve fechada nao coloca em abertas, guarda
            // como candidata a emenda, igual ao caminho do motor ao vivo.
            Sessao volta = acervo.fechadasRecentes.get(i);
            motor.reAdotar(volta, agora);
            ouvidor.sessaoRestaurada(volta);
        }
        // Fechada fora da janela de emenda nao volta para a memoria, mas o numero
        // dela continua queimado no arquivo. Reemitir um numero ja usado estoura o
        // UNIQUE de `sessao.id_local` e a remessa inteira cai: na loja, a visita nova
        // do turno simplesmente nao aparece no relatorio.
        List<Executor.Fila> idsDoArquivo = exec.consultar("SELECT id_local FROM sessao ORDER BY id");
        for (int i = 0; i < idsDoArquivo.size(); i++) {
            motor.registrarIdVisto(idsDoArquivo.get(i).texto(0));
        }
        return motor;
    }

    // ------------------------------------------------------------------ configuracao da casa

    /**
     * As quinze colunas de volta ao construtor de zona, na ordem exata dele. A
     * prova de ida e volta e o que impede uma troca de posicao entre janela de
     * entrada e janela de saida de passar despercebida.
     */
    public List<ZonaConfig> carregarZonas() {
        List<Executor.Fila> linhas = exec.consultar("SELECT codigo, rotulo, tipo, rssi_entrada, rssi_saida,"
                + " rssi_piso, votos_entrada, janela_entrada_ms, votos_saida, janela_saida_ms,"
                + " janela_voto_ms, janela_perda_ms, fechamento_inferido, janela_inferido_ms,"
                + " teto_sessao_ms FROM zona WHERE ativo = 1 ORDER BY id");
        List<ZonaConfig> zonas = new ArrayList<ZonaConfig>();
        for (int i = 0; i < linhas.size(); i++) {
            Executor.Fila l = linhas.get(i);
            zonas.add(new ZonaConfig(l.texto(0), l.texto(1), l.texto(2), l.inteiro(3), l.inteiro(4),
                    l.inteiro(5), l.inteiro(6), l.longo(7), l.inteiro(8), l.longo(9), l.longo(10),
                    l.longo(11), l.booleano(12), l.longo(13), l.longo(14)));
        }
        return zonas;
    }

    public List<PeriodoOperacao> carregarPeriodos() {
        List<Executor.Fila> linhas = exec.consultar("SELECT codigo, rotulo, minuto_inicio, minuto_fim,"
                + " limite_ms, codigo_zona, capacidade, ativo FROM periodo ORDER BY id");
        List<PeriodoOperacao> periodos = new ArrayList<PeriodoOperacao>();
        for (int i = 0; i < linhas.size(); i++) {
            Executor.Fila l = linhas.get(i);
            periodos.add(new PeriodoOperacao(l.texto(0), l.texto(1), l.inteiro(2), l.inteiro(3),
                    l.longo(4), l.texto(5), l.inteiro(6), l.booleano(7)));
        }
        return periodos;
    }

    public List<RegraAlerta> carregarRegras() {
        List<Executor.Fila> linhas = exec.consultar("SELECT codigo, rotulo, alvo, codigo_zona, nivel,"
                + " limite_override_ms, som, vibracao, silencio_ms, minimo_visitas_ocupacao, ativo"
                + " FROM regra_alerta ORDER BY id");
        List<RegraAlerta> regras = new ArrayList<RegraAlerta>();
        for (int i = 0; i < linhas.size(); i++) {
            Executor.Fila l = linhas.get(i);
            regras.add(new RegraAlerta(l.texto(0), l.texto(1), l.texto(2), l.texto(3),
                    NivelAlerta.valueOf(l.texto(4)), l.longo(5), l.booleano(6), l.booleano(7),
                    l.longo(8), l.inteiro(9), l.booleano(10)));
        }
        return regras;
    }

    /** O espelho em memoria que a loja mantem; `codigo_objeto` e a unidade do registro. */
    public CatalogoTags carregarCatalogo() {
        List<Executor.Fila> linhas = exec.consultar("SELECT codigo, unidade, codigo_objeto, rotulo, ativa"
                + " FROM tag ORDER BY id");
        CatalogoTags catalogo = new CatalogoTags();
        for (int i = 0; i < linhas.size(); i++) {
            Executor.Fila l = linhas.get(i);
            catalogo.registrar(new CatalogoTags.Registro(l.texto(0), UnidadeSessao.de(l.texto(1)),
                    l.texto(2), l.texto(3), l.booleano(4)));
        }
        return catalogo;
    }

    public Map<String, String> carregarConfig() {
        List<Executor.Fila> linhas = exec.consultar("SELECT chave, valor FROM config ORDER BY chave");
        Map<String, String> valores = new LinkedHashMap<String, String>();
        for (int i = 0; i < linhas.size(); i++) {
            Executor.Fila l = linhas.get(i);
            valores.put(l.texto(0), l.texto(1));
        }
        return valores;
    }

    /**
     * A politica de sessao volta toda do arquivo. Os tres parametros que
     * `popularPadroes()` nao gravava (atraso maximo da amostra, catalogo
     * obrigatorio, sobreposicao) so existem em config depois de
     * `ProjetorBanco.registrarPolitica` rodar; sem eles, ligar o app de novo
     * seria voltar a rodar com a opiniao do programador.
     */
    public PoliticaSessao politicaDeConfig(Map<String, String> config) {
        PoliticaSessao padrao = PoliticaSessao.padrao();
        return new PoliticaSessao(
                longoDe(config, EsquemaBanco.CHAVE_TOLERANCIA_EMENDA_MS, padrao.toleranciaEmendaMs()),
                ligadoDe(config, EsquemaBanco.CHAVE_EXIGIR_CATALOGO, padrao.abrirSomenteComCatalogo()),
                ligadoDe(config, EsquemaBanco.CHAVE_PERMITIR_SOBREPOSICAO, padrao.permitirSobreposicao()),
                longoDe(config, EsquemaBanco.CHAVE_AMOSTRAGEM_INVENTARIO_MS,
                        padrao.intervaloAmostragemInventarioMs()),
                longoDe(config, EsquemaBanco.CHAVE_ATRASO_MAXIMO_AMOSTRA_MS,
                        padrao.atrasoMaximoAceitoDeAmostraMs()));
    }

    /**
     * O fuso com que a casa gravou os fatos. Se a chave nao existe, o aparelho
     * que esta lendo opina: e a limitacao declarada na decisao 4 do `EsquemaBanco`, nao um
     * comportamento escondido.
     */
    public TimeZone fusoDeInstalacao(Map<String, String> config) {
        String id = config.get(EsquemaBanco.CHAVE_FUSO_INSTALACAO);
        return id == null || id.trim().isEmpty() ? TimeZone.getDefault() : TimeZone.getTimeZone(id.trim());
    }

    /** As linhas de transicao ainda sem visita ligada: a prova de radio de um fato que nao virou conta. */
    public List<Transicao> transicoesAvulsas() {
        List<Executor.Fila> linhas = exec.consultar("SELECT chave_serie, tipo, instante_fato,"
                + " instante_decisao, confianca, motivo, votos_dentro, votos_fora, rssi_ultimo, tecnologia"
                + " FROM transicao WHERE sessao_id IS NULL ORDER BY id");
        List<Transicao> avulsas = new ArrayList<Transicao>();
        for (int i = 0; i < linhas.size(); i++) {
            Executor.Fila l = linhas.get(i);
            avulsas.add(new Transicao(l.texto(0), TipoTransicao.valueOf(l.texto(1)), l.longo(2),
                    l.longo(3), Confianca.valueOf(l.texto(4)), l.texto(5), l.inteiro(6), l.inteiro(7),
                    l.inteiroOpcional(8), Tecnologia.valueOf(l.texto(9))));
        }
        return avulsas;
    }

    public List<Alerta> carregarAlertasAbertos() {
        List<Executor.Fila> linhas = exec.consultar("SELECT codigo_regra, rotulo_regra, nivel,"
                + " identificador_alvo, rotulo_alvo, limite_ms, observado_ms, unidade, disparado_em, som,"
                + " vibracao, reconhecido_em, reconhecido_por FROM alerta WHERE resolvido_em IS NULL"
                + " ORDER BY id");
        List<Alerta> abertos = new ArrayList<Alerta>();
        for (int i = 0; i < linhas.size(); i++) {
            Executor.Fila l = linhas.get(i);
            Alerta a = new Alerta(l.texto(0), l.texto(1), NivelAlerta.valueOf(l.texto(2)), l.texto(3),
                    l.texto(4), l.longo(5), l.longo(6), l.longo(8), l.booleano(9), l.booleano(10),
                    l.texto(7));
            Long reconhecido = l.longoOpcional(11);
            if (reconhecido != null) {
                a.reconhecer(reconhecido.longValue(), l.texto(12));
            }
            abertos.add(a);
        }
        return abertos;
    }

    // ------------------------------------------------------------------ visitas

    /**
     * As visitas que ainda pedem gente: EM_CURSO e AGUARDANDO_CONFIRMACAO.
     * Reconstruir uma destas e o que faz o app ligado no meio do turno mostrar
     * a mesma unidade que a tela mostrava antes de reiniciar.
     *
     * A coluna `estado` escolhe as linhas; o objeto vem do replay. Se os dois
     * caminhos divergirem, quem acusa e a prova de ida e volta, nao este filtro.
     */
    public List<Sessao> sessoesComEstado(long horizonte, boolean soAsAbertas) {
        String onde = soAsAbertas ? "estado IN ('EM_CURSO','AGUARDANDO_CONFIRMACAO')" : "estado = 'FECHADA'";
        List<Executor.Fila> linhas = exec.consultar(selSessao() + " WHERE " + onde + " ORDER BY id");
        List<Sessao> sessoes = new ArrayList<Sessao>();
        for (int i = 0; i < linhas.size(); i++) {
            sessoes.add(reconstruir(linhas.get(i), horizonte));
        }
        return sessoes;
    }

    /**
     * Fechadas dentro da tolerancia de emenda: sao as unicas que o motor ainda
     * pode reabrir, e por isso precisam voltar para a memoria junto com as
     * abertas. Uma fechada fora dessa janela nao volta porque o proprio dominio
     * deixaria de considerala.
     */
    public List<Sessao> sessoesFechadasNaJanelaDeEmenda(long horizonte, PoliticaSessao politica) {
        if (politica.toleranciaEmendaMs() <= 0L) {
            return Collections.emptyList();
        }
        List<Executor.Fila> linhas = exec.consultar(selSessao() + " WHERE estado = 'FECHADA'"
                + " AND saida_em >= " + (horizonte - politica.toleranciaEmendaMs())
                + " AND saida_em <= " + horizonte + " ORDER BY saida_em, id");
        List<Sessao> fechadas = new ArrayList<Sessao>();
        for (int i = 0; i < linhas.size(); i++) {
            fechadas.add(reconstruir(linhas.get(i), horizonte));
        }
        return fechadas;
    }

    /**
     * Auditoria de instante (secao 9.5): o que estava aberto em `instante`,
     * reconstruido so com o que o arquivo tem. E o que responde "que horas essa
     * unidade estava no vermelho" sem depender da memoria de ninguem.
     */
    public List<Sessao> sessoesAbertasEm(long instante) {
        List<Executor.Fila> linhas = exec.consultar(selSessao() + " WHERE entrada_em <= " + instante
                + " AND (saida_em IS NULL OR saida_em > " + instante + ")"
                + " AND estado <> 'INVALIDA' ORDER BY id");
        List<Sessao> abertas = new ArrayList<Sessao>();
        for (int i = 0; i < linhas.size(); i++) {
            abertas.add(reconstruir(linhas.get(i), instante));
        }
        return abertas;
    }

    /** Inclui visitas iniciadas antes do intervalo que continuaram nele. */
    public List<Sessao> visitasDoIntervalo(long inicioEm, long fimEm, String zonaFiltro, long horizonte) {
        String onde = " WHERE entrada_em <= " + fimEm
                + " AND (saida_em IS NULL OR saida_em > " + inicioEm + ")"
                + " AND estado <> 'INVALIDA'";
        if (zonaFiltro != null && zonaFiltro.trim().length() > 0) {
            onde = onde + " AND codigo_zona = " + EsquemaBanco.texto(zonaFiltro.trim());
        }
        List<Executor.Fila> linhas = exec.consultar(selSessao() + onde + " ORDER BY entrada_em, id");
        List<Sessao> visitas = new ArrayList<Sessao>();
        for (int i = 0; i < linhas.size(); i++) {
            visitas.add(reconstruir(linhas.get(i), horizonte));
        }
        return visitas;
    }

    /** Uma visita pelo rotulo da tela, para o operador abrir o historico e a conta vir igual. */
    public Sessao sessaoPorIdLocal(String idLocal, long horizonte) {
        List<Executor.Fila> linhas = exec.consultar(selSessao() + " WHERE id_local = "
                + EsquemaBanco.texto(idLocal));
        return linhas.isEmpty() ? null : reconstruir(linhas.get(0), horizonte);
    }

    /**
     * A reconstrucao em si. A ordem e a ordem em que os fatos aconteceram ao
     * vivo: nasce a visita, volta o que foi visto, voltam os trechos de zona,
     * voltam os buracos de sinal, volta a conta de emendas e so no fim o fecho.
     * Trocar essa sequencia e o jeito facil de obter um numero que parece certo.
     */
    private Sessao reconstruir(Executor.Fila l, long horizonte) {
        long rowid = l.longo(0);
        long entradaEm = l.longo(6);
        Long saidaEm = l.longoOpcional(10);

        Sessao s = new Sessao(l.texto(1), l.texto(2), l.texto(3), UnidadeSessao.de(l.texto(4)), l.texto(5),
                entradaEm, Confianca.valueOf(l.texto(7)), l.texto(8));
        s.marcarPersistidaEm(Long.valueOf(rowid));

        Long avistado = l.longoOpcional(11);
        if (avistado != null) {
            s.avistadoEm(avistado.longValue());
        }
        replayTrechos(s, rowid, horizonte);
        replaySilencios(s, rowid, entradaEm, horizonte);
        replayEmendas(s, rowid);

        String estado = l.texto(9);
        if ("INVALIDA".equals(estado)) {
            // Sessao.invalidar() le o ultimo avistamento para ancorar a saida, e
            // e por isso que ele precisa ter voltado antes desta linha.
            s.invalidar(l.texto(14));
        } else if (saidaEm != null && saidaEm.longValue() <= horizonte) {
            s.fechar(saidaEm.longValue(), confianca(l.texto(12)), l.texto(13));
        }
        if (l.texto(14) != null && !"INVALIDA".equals(estado)) {
            s.setObservacao(l.texto(14));
        }
        return s;
    }

    /**
     * Trechos da equacao 4.5, na ordem em que comecaram. O ultimo volta aberto se a
     * visita nao fechou. O fim volta tambem: ele e fato gravado, nao conta derivada,
     * porque uma emenda abre um termo novo da mesma zona depois de um fim ja escrito.
     * Fechar so no fim da visita juntaria os dois em um termo so e a soma dos termos
     * passaria a discordar da linha.
     */
    private void replayTrechos(Sessao s, long rowid, long horizonte) {
        List<Executor.Fila> linhas = exec.consultar("SELECT codigo_zona, rotulo_zona, inicio_em, fim_em"
                + " FROM segmento WHERE sessao_id = " + rowid + " AND inicio_em <= " + horizonte
                + " ORDER BY inicio_em, id");
        for (int i = 0; i < linhas.size(); i++) {
            Executor.Fila l = linhas.get(i);
            s.mudarParaZona(l.texto(0), l.texto(1), l.longo(2));
            Long fim = l.longoOpcional(3);
            if (fim != null && fim.longValue() <= horizonte) {
                s.fecharSegmentoAtualEm(fim.longValue());
            }
        }
    }

    /**
     * Devolve os buracos de sinal reexecutando suspender e retomar nos instantes
     * gravados. O tempo cego sai da mesma formula que usou ao vivo, e e por isso
     * que a prova consegue acusar uma coluna de contagem que nao bate com os
     * fatos que ela resume.
     *
     * A saida entra no replay por lealdade ao que o dominio fez: `fechar()` encerrou
     * a espera no instante da saida, e uma visita emendada tem justamente uma saida
     * no meio da conta. Sem ela, o buraco aberto pela emenda seria cobrado duas
     * vezes: como tempo cego e como o buraco que a tela de sintonia mostra.
     *
     * A entrada de uma area depois de uma saida retractada e o par que fecha o buraco,
     * e ela passa pelo mesmo metodo do caminho ao vivo (`contarBuracoDeEmenda`), para
     * que memoria e arquivo concordem sem que nenhum dos dois leia o numero do outro.
     * O tipo da zona vem da configuracao gravada, nao da zona em que a visita foi
     * encontrada: ponto reavistado nao reabre conta nenhuma, e uma visita que terminou
     * num ponto nao deixaria de cobrar o buraco da area onde ele se abriu.
     *
     * A saida e consumida por etiqueta, nao por zona: ao vivo, `fechadasRecentesPorTag`
     * e uma chave por tag, entao o cliente que sai da area e e reavistado em outro ponto
     * emenda a mesma visita e cobra o buraco do mesmo jeito. Exigir a mesma zona aqui
     * deixava esse segundo trecho de fora, e o replay cobrava menos do que a memoria.
     */
    private void replaySilencios(Sessao s, long rowid, long entradaEm, long horizonte) {
        List<Executor.Fila> linhas = exec.consultar("SELECT tipo, instante_fato,"
                + " (SELECT z.tipo FROM zona z WHERE z.codigo = transicao.codigo_zona) FROM transicao"
                + " WHERE sessao_id = " + rowid + " AND tipo IN ('PERDA','RECUPERACAO','SAIDA','ENTRADA')"
                + " AND instante_fato >= " + entradaEm + " AND instante_fato <= " + horizonte
                + " ORDER BY instante_fato, id");
        long saidaRetractada = -1L;
        for (int i = 0; i < linhas.size(); i++) {
            Executor.Fila l = linhas.get(i);
            String tipo = l.texto(0);
            long instante = l.longo(1);
            boolean naArea = "AREA".equals(l.texto(2));
            if ("PERDA".equals(tipo)) {
                s.suspenderPorPerdaDeSinal(instante);
            } else if ("RECUPERACAO".equals(tipo)) {
                s.retomar(instante);
            } else if ("ENTRADA".equals(tipo)) {
                if (naArea && saidaRetractada >= 0L) {
                    s.contarBuracoDeEmenda(saidaRetractada, instante);
                }
                saidaRetractada = -1L;
            } else if (naArea) {
                s.encerrarCegoNaSaidaRegistrada(instante);
                saidaRetractada = instante;
            }
        }
    }

    /**
     * A conta de emendas nao vem da coluna que a guarda: vem de quantas
     * entradas a linha de prova de radio amarrar a esta visita. Menos uma, que
     * a primeira entrada abre a visita e nao emenda nada. E o segundo caminho
     * independente para o mesmo numero, e o que faz a assercao de ida e volta
     * valer alguma coisa.
     */
    private void replayEmendas(Sessao s, long rowid) {
        long entradas = exec.primeiroLongo("SELECT COUNT(*) FROM transicao WHERE sessao_id = " + rowid
                + " AND tipo = 'ENTRADA'", 0L);
        for (long i = 1L; i < entradas; i++) {
            s.contarEmendaDeReafirmacao();
        }
    }

    // ------------------------------------------------------------------ util da leitura

    /**
     * A ordem das colunas abaixo e o contrato de `reconstruir()`. Mudar aqui
     * exige mudar la, e a prova de ida e volta e o que impede um engano de
     * posicao de passar verde. `tempo_cego_ms` e `contador_emendas` ficam de
     * fora de proposito: os dois sao recalculados a partir dos fatos, nao lidos.
     */
    private static String selSessao() {
        return "SELECT id, id_local, codigo_tag, codigo_zona, unidade, codigo_objeto, entrada_em,"
                + " confianca_entrada, motivo_entrada, estado, saida_em, ultimo_avistamento_em,"
                + " confianca_saida, motivo_saida, observacao FROM sessao";
    }

    private static Confianca confianca(String valor) {
        return valor == null ? null : Confianca.valueOf(valor);
    }

    private static long longoDe(Map<String, String> config, String chave, long padrao) {
        String valor = config.get(chave);
        if (valor == null) {
            return padrao;
        }
        try {
            return Long.parseLong(valor.trim());
        } catch (NumberFormatException e) {
            return padrao;
        }
    }

    private static boolean ligadoDe(Map<String, String> config, String chave, boolean padrao) {
        String valor = config.get(chave);
        return valor == null ? padrao : !"0".equals(valor.trim());
    }
}
