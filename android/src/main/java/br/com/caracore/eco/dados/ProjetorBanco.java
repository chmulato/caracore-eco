// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dados;

import br.com.caracore.eco.dominio.AceitacaoDeCalibragem;
import br.com.caracore.eco.dominio.Alerta;
import br.com.caracore.eco.dominio.AvaliadorAlerta;
import br.com.caracore.eco.dominio.CalibragemDosRadios;
import br.com.caracore.eco.dominio.CatalogoTags;
import br.com.caracore.eco.dominio.FonteDeCalibragem;
import br.com.caracore.eco.dominio.FormatadorTempo;
import br.com.caracore.eco.dominio.Inventario;
import br.com.caracore.eco.dominio.Leitura;
import br.com.caracore.eco.dominio.OuvidorDoMotor;
import br.com.caracore.eco.dominio.PeriodoOperacao;
import br.com.caracore.eco.dominio.PerfilDeCalibragem;
import br.com.caracore.eco.dominio.PerfilDeSinalUsb;
import br.com.caracore.eco.dominio.PoliticaSessao;
import br.com.caracore.eco.dominio.RegraAlerta;
import br.com.caracore.eco.dominio.SegmentoResidencia;
import br.com.caracore.eco.dominio.Sessao;
import br.com.caracore.eco.dominio.Transicao;
import br.com.caracore.eco.dominio.UnidadeSessao;
import br.com.caracore.eco.dominio.ZonaConfig;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.TreeMap;
import java.util.Map;
import java.util.TimeZone;

/**
 * Projecao: o que o motor afirmou vira linha de banco.
 *
 * Esta classe e a unica que escreve fato de visita, e ela nao inventa fato
 * nenhum: quem decide o que e entrada, saida, perda e emenda continua sendo o
 * dominio. Aqui so ha traducao de objeto para coluna, e e por isso que ela
 * implementa OuvidorDoMotor em vez de ser chamada pelo motor: o motor ja
 * anunciava, so faltava alguem que anotasse.
 *
 * Tres relogios convivem aqui e cada um responde uma pergunta. O instante do
 * fato (quando a pessoa entrou de verdade) e do dominio. O instante da decisao
 * (quando o app teve coragem de afirmar) tambem. O instante da escrita (quando
 * a linha entrou no arquivo) e deste arquivo, relogio do aparelho, e e o que um
 * auditor usa para saber quando a casa registrou. Um relatorio com so o
 * primeiro nao diz quando foi gravado; com so o ultimo nao diz o que aconteceu.
 *
 * O que esta classe deliberadamente nao faz:
 * - nao escreve `updated_at` num UPDATE: quem faz isso e o gatilho do proprio
 *   banco (EsquemaBanco.GATILHOS), escolha provada na bancada;
 * - nao calcula media, ocupacao nem cor: conta de consulta mora nas visoes;
 * - nao apaga nada, fora o buffer de radio cru e as janelas vencidas em
 *   purgarVencidas(), que le a retencao da tabela config em vez de carregar numero
 *   fixo de programa.
 */
public final class ProjetorBanco implements OuvidorDoMotor {

    /** Quantos vinculos transicao->sessao o projector segura em memoria. */
    private static final int MEMORIA_DE_VINCULO = 256;

    private final Executor exec;
    private final Map<String, Long> rowidPorIdLocal = new HashMap<String, Long>();
    private final Map<Long, Integer> segmentosEscritos = new HashMap<Long, Integer>();
    private final Map<Transicao, Long> rowidPorTransicao = new HashMap<Transicao, Long>();

    private TimeZone fuso = TimeZone.getDefault();
    private boolean radioCruLigado = true;

    private long escritas;
    private long saltos;

    /** Amostras que chegaram sem medida de sinal: a coluna `leitura.rssi` nao aceita NULL. */
    private long leiturasSemSinal;

    public ProjetorBanco(Executor exec) {
        if (exec == null) {
            throw new IllegalArgumentException("executor obrigatorio");
        }
        this.exec = exec;
    }

    // ------------------------------------------------------------------ criterios de escrita

    /**
     * O fuso com que `dia_local` e `minuto_entrada` sao gravados. Decisao 4 do
     * EsquemaBanco: o criterio sai junto do fato, porque fuso e horario de
     * verao mudam e o relatorio do ano que vem precisa bater com o deste ano.
     */
    public void fusoDeInstalacao(TimeZone novoFuso) {
        if (novoFuso != null) {
            this.fuso = novoFuso;
        }
    }

    public TimeZone fusoAtual() {
        return fuso;
    }

    /** Radio cru desligado = nenhuma linha nova em `leitura`; as contas de visita seguem iguais. */
    public void ligarRadioCru(boolean ligado) {
        this.radioCruLigado = ligado;
    }

    public long totalDeEscritas() {
        return escritas;
    }

    public long totalDeSaltos() {
        return saltos;
    }

    /** Quantas amostras ficaram fora de `leitura` por nao terem sinal medido, e nao por capricho. */
    public long totalDeLeiturasSemSinal() {
        return leiturasSemSinal;
    }

    /** Guarda o fuso em vigor na tabela config, para a recomposicao nao depender do aparelho. */
    public void registrarFusoDeInstalacao(long agoraMs) {
        escrever(EsquemaBanco.insertConfig(EsquemaBanco.CHAVE_FUSO_INSTALACAO, fuso.getID(), agoraMs));
    }

    @Override
    public void modoSonoAlterado(String estadoSerializado, long agora) {
        escrever(EsquemaBanco.insertConfig(EsquemaBanco.CHAVE_MODO_SONO, estadoSerializado, agora));
    }

    public void fonteCoberturaAlterada(String fonte, long agora) {
        escrever(EsquemaBanco.insertConfig(EsquemaBanco.CHAVE_FONTE_COBERTURA, fonte, agora));
    }

    /**
     * A vontade do operador sobre a leitura Bluetooth, para ela sobreviver ao
     * processo. E o que permite a leitura voltar sozinha na proxima abertura em
     * vez de a tela fingir que nunca foi ligada.
     */
    public void leituraBluetoothAlterada(boolean desejada, long agora) {
        escrever(EsquemaBanco.insertConfig(EsquemaBanco.CHAVE_LEITURA_BLUETOOTH_DESEJADA,
                desejada ? "1" : "0", agora));
    }

    /**
     * Os cinco parametros de politica de sessao viram linhas de config. Sem
     * isso, reiniciar o app volta a rodar com a opiniao do programador, e a
     * promessa escrita no EsquemaBanco e que a loja muda sem a gente.
     */
    public void registrarPolitica(final PoliticaSessao politica, final long agoraMs) {
        exec.emTransacao(new Runnable() {
            @Override
            public void run() {
                escrever(EsquemaBanco.insertConfig(EsquemaBanco.CHAVE_TOLERANCIA_EMENDA_MS,
                        String.valueOf(politica.toleranciaEmendaMs()), agoraMs));
                escrever(EsquemaBanco.insertConfig(EsquemaBanco.CHAVE_AMOSTRAGEM_INVENTARIO_MS,
                        String.valueOf(politica.intervaloAmostragemInventarioMs()), agoraMs));
                escrever(EsquemaBanco.insertConfig(EsquemaBanco.CHAVE_ATRASO_MAXIMO_AMOSTRA_MS,
                        String.valueOf(politica.atrasoMaximoAceitoDeAmostraMs()), agoraMs));
                escrever(EsquemaBanco.insertConfig(EsquemaBanco.CHAVE_EXIGIR_CATALOGO,
                        ligouDesligou(politica.abrirSomenteComCatalogo()), agoraMs));
                escrever(EsquemaBanco.insertConfig(EsquemaBanco.CHAVE_PERMITIR_SOBREPOSICAO,
                        ligouDesligou(politica.permitirSobreposicao()), agoraMs));
            }
        });
    }

    // ------------------------------------------------------------------ a calibragem da tela

    /**
     * A calibragem da tela vira linha de `config` -- ou nao vira nenhuma.
     *
     * Tudo ou nada por motivo: gravar o que passou deixaria a loja com a janela de Bluetooth
     * encurtada e o rearme da descoberta no padrao, sem uma linha na tela dizendo qual dos
     * dois aconteceu. O preco de adivinhar isso e a loja contando saida que nao houve.
     *
     * Chave que nao e desta tela tambem fica de fora: a calibragem nao e um editor generico
     * de config. Retencao, fuso, modo silencio e fonte de cobertura tem suas proprias janelas
     * e as suas proprias regras, e uma tela de timings nao tem autoridade sobre elas.
     *
     * @return as linhas de recusa para a tela mostrar; lista vazia quando tudo foi gravado.
     */
    public List<String> gravarCalibragem(Map<String, String> pedidos, long agoraMs) {
        List<String> recusas = new ArrayList<String>();
        final List<String> ordens = new ArrayList<String>();
        if (pedidos != null && !pedidos.isEmpty()) {
            Map<String, String> emOrdem = new TreeMap<String, String>(pedidos);
            for (Map.Entry<String, String> entrada : emOrdem.entrySet()) {
                AceitacaoDeCalibragem aceite = aceitar(entrada.getKey(), entrada.getValue());
                if (aceite == null) {
                    recusas.add("[" + entrada.getKey() + "] nao e ajuste da calibragem, nada foi gravado");
                } else if (!aceite.aceita()) {
                    recusas.add(aceite.motivo());
                } else {
                    ordens.add(EsquemaBanco.insertConfig(entrada.getKey(), aceite.valorComoTexto(), agoraMs));
                }
            }
        }
        if (!recusas.isEmpty() || ordens.isEmpty()) {
            return recusas;
        }
        exec.emTransacao(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < ordens.size(); i++) {
                    escrever(ordens.get(i));
                }
            }
        });
        return recusas;
    }

    /** O dono da chave: uma das seis alavancas de radio, um dos tres ajustes do tom, ou ninguem. */
    private static AceitacaoDeCalibragem aceitar(String chave, String crua) {
        CalibragemDosRadios.Parametro alavanca = CalibragemDosRadios.deChave(chave);
        if (alavanca != null) {
            return CalibragemDosRadios.validar(alavanca, crua);
        }
        return PerfilDeSinalUsb.validar(chave, crua);
    }

    // ------------------------------------------------------------------ os perfis por fonte

    /**
     * Os numeros de um perfil de fonte viram linha de `config` -- ou nao viram nenhuma.
     *
     * Mesma disciplina de {@link #gravarCalibragem(Map, long)}: tudo ou nada por lote, uma transacao, e a
     * recusa devolvida em frases. O que muda aqui e que a cerca nao e so a faixa do numero: cada chave e
     * conferida contra o lote inteiro em andamento (por isso o mapa candidato cresce a cada aceite), porque a
     * loja costuma mexer em dois vizinhos de uma vez -- baixar a saida e subir a entrada -- e conferir cada
     * um contra o disco velho recusaria uma troca que, junta, e exatamente o que a casa quer.
     *
     * Chave que nao e de perfil fica de fora com motivo: os perfis nao sao um editor generico de config, e as
     * alavancas do radio e o tom do fone ja tem caminho e dono.
     *
     * @param disco   o que o arquivo guarda hoje, para a ordem ser conferida contra os vizinhos
     * @param pedidos as chaves e os valores digitados na tela
     * @return as recusas; lista vazia quando tudo foi gravado
     */
    public List<String> gravarPerfis(Map<String, String> disco, Map<String, String> pedidos, long agoraMs) {
        List<String> recusas = new ArrayList<String>();
        final List<String> ordens = new ArrayList<String>();
        if (pedidos != null && !pedidos.isEmpty()) {
            Map<String, String> candidato = disco == null ? new HashMap<String, String>()
                    : new HashMap<String, String>(disco);
            Map<String, String> emOrdem = new TreeMap<String, String>(pedidos);
            for (Map.Entry<String, String> entrada : emOrdem.entrySet()) {
                String chave = entrada.getKey();
                PerfilDeCalibragem.PontoDePerfil ponto = PerfilDeCalibragem.deChaveDeDisco(chave);
                if (ponto == null) {
                    recusas.add("[" + chave + "] nao e chave de perfil, nada foi gravado");
                    continue;
                }
                AceitacaoDeCalibragem aceite = PerfilDeCalibragem.validar(ponto.fonte(), ponto.chave(), candidato,
                        entrada.getValue());
                if (!aceite.aceita()) {
                    recusas.add(aceite.motivo());
                    continue;
                }
                candidato.put(chave, aceite.valorComoTexto());
                ordens.add(EsquemaBanco.insertConfig(chave, aceite.valorComoTexto(), agoraMs));
            }
        }
        if (!recusas.isEmpty() || ordens.isEmpty()) {
            return recusas;
        }
        exec.emTransacao(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < ordens.size(); i++) {
                    escrever(ordens.get(i));
                }
            }
        });
        return recusas;
    }

    /**
     * Guarda a foto da ultima sondagem de ruido, para a sugestao sobreviver a fechamento de tela.
     *
     * Nega qualquer chave fora da familia `sondagem_<fonte>_`: a foto e escrita pelo app a partir de uma conta
     * ja conferida, e nao e um lugar de guardar o que a loja digitar por outros caminhos.
     *
     * @return as recusas; lista vazia quando tudo foi gravado
     */
    public List<String> gravarSondagem(Map<String, String> chaves, long agoraMs) {
        List<String> recusas = new ArrayList<String>();
        final List<String> ordens = new ArrayList<String>();
        if (chaves != null && !chaves.isEmpty()) {
            Map<String, String> emOrdem = new TreeMap<String, String>(chaves);
            for (Map.Entry<String, String> entrada : emOrdem.entrySet()) {
                if (!ehChaveDeSondagem(entrada.getKey())) {
                    recusas.add("[" + entrada.getKey() + "] nao e foto de sondagem, nada foi gravado");
                    continue;
                }
                ordens.add(EsquemaBanco.insertConfig(entrada.getKey(), entrada.getValue(), agoraMs));
            }
        }
        if (!recusas.isEmpty() || ordens.isEmpty()) {
            return recusas;
        }
        exec.emTransacao(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < ordens.size(); i++) {
                    escrever(ordens.get(i));
                }
            }
        });
        return recusas;
    }

    /**
     * Apaga a foto da sondagem de uma fonte: e o botao "descartar".
     *
     * @return quantas ordens de apagamento sairam -- uma por chave da familia, existisse a linha no disco ou
     *         nao. {@link Executor#executar} nao devolve linhas tocadas, entao prometer "chaves apagadas"
     *         seria um numero chutado: a tela diz quantas chaves desta fonte a casa mandou embora.
     */
    public int descartarSondagem(FonteDeCalibragem fonte) {
        if (fonte == null) {
            return 0;
        }
        final List<String> ordens = ordensDeApagar(PerfilDeCalibragem.chavesDeSondagemDe(fonte));
        return apagarEmTransacao(ordens);
    }

    /**
     * Volta uma fonte ao padrao da casa, apagando o que a loja gravou nela.
     *
     * Apaga em vez de escrever o numero da casa: gravando o padrao, a linha passaria a existir no disco e a
     * tela diria "ajuste da loja" para um numero que a loja acabou de mandar embora. Visita, sessao, alerta e
     * janela de radio ficam onde estao -- restaurar um limiar nao e apagar a historia da loja, e o preco de
     * confundir os dois e o caixa perder o turno de hoje.
     *
     * @return quantas ordens de apagamento sairam, no mesmo criterio de {@link #descartarSondagem}: uma por
     *         chave do perfil e da foto daquela fonte.
     */
    public int restaurarPadraoDaFonte(FonteDeCalibragem fonte) {
        if (fonte == null) {
            return 0;
        }
        List<String> chaves = new ArrayList<String>(PerfilDeCalibragem.chavesDePerfilDe(fonte));
        chaves.addAll(PerfilDeCalibragem.chavesDeSondagemDe(fonte));
        return apagarEmTransacao(ordensDeApagar(chaves));
    }

    private List<String> ordensDeApagar(List<String> chaves) {
        List<String> ordens = new ArrayList<String>();
        for (int i = 0; i < chaves.size(); i++) {
            ordens.add(EsquemaBanco.apagarConfig(chaves.get(i)));
        }
        return ordens;
    }

    private int apagarEmTransacao(final List<String> ordens) {
        if (ordens.isEmpty()) {
            return 0;
        }
        exec.emTransacao(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < ordens.size(); i++) {
                    escrever(ordens.get(i));
                }
            }
        });
        return ordens.size();
    }

    private static boolean ehChaveDeSondagem(String chave) {
        if (chave == null) {
            return false;
        }
        for (FonteDeCalibragem fonte : FonteDeCalibragem.values()) {
            if (PerfilDeCalibragem.chavesDeSondagemDe(fonte).contains(chave)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ o que a loja cadastra

    public void criarZona(ZonaConfig zona, long agoraMs) {
        escrever(EsquemaBanco.insertZona(zona, agoraMs));
    }

    public void criarPeriodo(PeriodoOperacao periodo) {
        escrever(EsquemaBanco.insertPeriodo(periodo));
    }

    public void criarRegra(RegraAlerta regra) {
        escrever(EsquemaBanco.insertRegra(regra));
    }

    public void criarCatalogo(CatalogoTags catalogo, long agoraMs) {
        String[] ordens = EsquemaBanco.popularTags(catalogo, agoraMs);
        for (int i = 0; i < ordens.length; i++) {
            escrever(ordens[i]);
        }
    }

    /**
     * Cadastro de uma etiqueta so, sem reescrever o catalogo inteiro. Devolve o
     * que o arquivo ja tinha antes, para quem chama dizer "linha nova" de "linha
     * atualizada" em vez de adivinhar.
     *
     * Por que o teste de existencia e necessario: `tag.codigo` e UNIQUE, e a
     * loja digita a mesma etiqueta mais de uma vez (retoque de rotulo, unidade que
     * voltou do conserto). Deixar o INSERT estourar jogaria no operador um erro
     * de banco por um gesto comum de balcao.
     */
    public boolean registrarTag(String codigo, UnidadeSessao unidade, String codigoObjeto, String rotulo,
            long agoraMs) {
        String procura = "SELECT COUNT(*) FROM tag WHERE codigo = " + EsquemaBanco.texto(codigo);
        boolean jaEstava = exec.primeiroLongo(procura, 0L) > 0L;
        if (jaEstava) {
            escrever(EsquemaBanco.atualizarTag(codigo, unidade.name(), codigoObjeto, rotulo));
        } else {
            escrever(EsquemaBanco.insertTag(codigo, unidade.name(), codigoObjeto, rotulo, agoraMs));
        }
        return jaEstava;
    }

    // ------------------------------------------------------------------ OuvidorDoMotor

    @Override
    public void transicao(Transicao t) {
        String chave = t.chaveSerie();
        int corte = chave.lastIndexOf('@');
        String codigoTag = corte < 0 ? chave : chave.substring(0, corte);
        String codigoZona = corte < 0 ? "DESCONHECIDA" : chave.substring(corte + 1);
        long rowidDeTransicao = inserir("INSERT INTO transicao (chave_serie, codigo_tag, codigo_zona,"
                + " tipo, instante_fato, instante_decisao, confianca, motivo, votos_dentro, votos_fora,"
                + " rssi_ultimo, tecnologia, gravada_em) VALUES ("
                + EsquemaBanco.texto(chave) + ", " + EsquemaBanco.texto(codigoTag) + ", "
                + EsquemaBanco.texto(codigoZona) + ", " + EsquemaBanco.texto(t.tipo().name()) + ", "
                + t.instanteFato() + ", " + t.instanteDecisao() + ", "
                + EsquemaBanco.texto(t.confianca().name()) + ", "
                + EsquemaBanco.textoOpcional(t.motivo()) + ", " + t.amostrasDentro() + ", "
                + t.amostrasFora() + ", " + EsquemaBanco.numeroOpcional(t.rssiUltimo()) + ", "
                + EsquemaBanco.texto(t.tecnologia().name()) + ", " + relogioDoAparelho() + ")");
        if (rowidPorTransicao.size() >= MEMORIA_DE_VINCULO) {
            rowidPorTransicao.clear();
        }
        rowidPorTransicao.put(t, Long.valueOf(rowidDeTransicao));
    }

    @Override
    public void sessaoAberta(Sessao s, Transicao causa) {
        long rowid = inserir("INSERT INTO sessao (id_local, codigo_tag, codigo_zona, unidade,"
                + " codigo_objeto, entrada_em, confianca_entrada, motivo_entrada, estado,"
                + " tempo_cego_ms, contador_emendas, ultimo_avistamento_em, observacao, dia_local,"
                + " minuto_entrada, created_at, updated_at) VALUES ("
                + EsquemaBanco.texto(s.idLocal()) + ", " + EsquemaBanco.texto(s.codigoTag()) + ", "
                + EsquemaBanco.texto(s.codigoZona()) + ", " + EsquemaBanco.texto(s.unidade().name())
                + ", " + EsquemaBanco.textoOpcional(s.codigoObjeto()) + ", " + s.entradaEm() + ", "
                + EsquemaBanco.texto(s.confiancaEntrada().name()) + ", "
                + EsquemaBanco.textoOpcional(s.motivoEntrada()) + ", "
                + EsquemaBanco.texto(s.estado().name()) + ", " + s.tempoCegoMs() + ", "
                + s.contadorEmendas() + ", " + s.ultimoAvistamentoEm() + ", "
                + EsquemaBanco.textoOpcional(s.observacao()) + ", "
                + EsquemaBanco.texto(diaLocal(s.entradaEm())) + ", " + minutoDoDia(s.entradaEm()) + ", "
                + relogioDoAparelho() + ", " + relogioDoAparelho() + ")");
        s.marcarPersistidaEm(Long.valueOf(rowid));
        rowidPorIdLocal.put(s.idLocal(), Long.valueOf(rowid));
        vincular(causa, rowid);
        gravarSegmentos(s, rowid);
    }

    /**
     * A visita veio do arquivo, e os trechos dela ja estao na tabela `segmento`
     * sem que este projector os tenha escrito. Contar quantos ha e o que segura
     * {@link #gravarSegmentos} de re-inseri-los: sem esta linha, o reinicio com
     * uma visita aberta deixava um trecho duplicado e o original parado em
     * `fim_em IS NULL` para sempre, com a residencia contada em dobro no
     * relatorio. Achado E4, medido no aparelho.
     */
    @Override
    public void sessaoRestaurada(Sessao s) {
        if (s.idPersistida() != null) {
            rowidPorIdLocal.put(s.idLocal(), s.idPersistida());
            segmentosEscritos.put(s.idPersistida(), Integer.valueOf(s.segmentos().size()));
        }
    }

    @Override
    public void sessaoFechada(Sessao s, Transicao causa) {
        long rowid = rowid(s);
        atualizarSessao(s, rowid);
        vincular(causa, rowid);
        gravarSegmentos(s, rowid);
    }

    @Override
    public void sessaoEmendada(Sessao s, Transicao causa) {
        long rowid = rowid(s);
        atualizarSessao(s, rowid);
        vincular(causa, rowid);
        gravarSegmentos(s, rowid);
    }

    @Override
    public void sessaoSuspensa(Sessao s, Transicao causa) {
        long rowid = rowid(s);
        atualizarSessao(s, rowid);
        vincular(causa, rowid);
    }

    @Override
    public void sessaoRetomada(Sessao s, Transicao causa) {
        long rowid = rowid(s);
        atualizarSessao(s, rowid);
        // A suspensao amarra a PERDA a visita; amarrar so a saida deixava a
        // RECUPERACAO como prova solta, e o replay nao via a hora em que o buraco
        // de sinal acabou: cobrava o silencio ate a saida, a mais do que o radio
        // ficou mudo.
        vincular(causa, rowid);
    }

    @Override
    public void sessaoAcimaDoTeto(Sessao s, long agora) {
        atualizarSessao(s, rowid(s));
    }

    @Override
    public void leituraRejeitada(Leitura leitura, String motivo) {
        gravarLeitura(leitura);
        saltos++;
    }

    @Override
    public void leituraAvulsa(Leitura leitura, String motivo) {
        gravarLeitura(leitura);
        saltos++;
    }

    @Override
    public void saidaSemSessao(Transicao causa) {
        // O fato de radio ja esta escrito, na tabela transicao. Aqui so fica a
        // contagem: divergencia entre a maquina e a conta e o numero que a tela
        // de sintonia mostra, e nao ha coluna para ele no banco.
        saltos++;
    }

    @Override
    public void inventarioAmostrado(Inventario inventario) {
        escrever("INSERT INTO inventario_amostra (instante, codigo_zona, em_curso, pendentes) VALUES ("
                + inventario.instante() + ", " + EsquemaBanco.texto(inventario.codigoZona()) + ", "
                + inventario.emCurso() + ", " + inventario.pendentesDeConfirmacao() + ")");
    }

    /** Persiste somente contagens agregadas de radio; identificadores de dispositivos nao entram no arquivo. */
    public void registrarAmostraCobertura(String origem, long instante, int presentes, int novasPassagens) {
        if (origem == null || origem.trim().isEmpty() || presentes < 0 || novasPassagens < 0) {
            throw new IllegalArgumentException("origem e contagens validas sao obrigatorias");
        }
        escrever("INSERT INTO inventario_amostra (instante, codigo_zona, em_curso, pendentes) VALUES ("
                + instante + ", " + EsquemaBanco.texto(origem.trim()) + ", "
                + presentes + ", " + novasPassagens + ")");
    }

    // ------------------------------------------------------------------ entrada de radio

    /**
     * O caminho normal do radio cru. Nao vem do ouvidor porque o motor so
     * anuncia o que decidiu, e o buffer existe justamente para guardar o que nao
     * decidiu nada.
     */
    public void gravarLeitura(Leitura leitura) {
        if (!radioCruLigado) {
            saltos++;
            return;
        }
        if (!leitura.temSinal()) {
            // `leitura` e o buffer do radio cru: linha sem medida nao e amostra. Escrever zero
            // para nao perder a linha seria gravar a leitura mais forte possivel (0 dBm passa
            // na guarda de faixa e vira "dentro do raio"), que e a mentira que D46 fecha.
            leiturasSemSinal++;
            return;
        }
        escrever("INSERT INTO leitura (codigo_tag, codigo_zona, leitor, rssi, instante_captura,"
                + " instante_recebimento, tecnologia) VALUES ("
                + EsquemaBanco.texto(leitura.codigoTag()) + ", "
                + EsquemaBanco.texto(leitura.codigoZona()) + ", "
                + EsquemaBanco.texto(leitura.codigoLeitor()) + ", " + leitura.rssi() + ", "
                + leitura.instanteCaptura() + ", " + leitura.instanteRecebimento() + ", "
                + EsquemaBanco.texto(leitura.tecnologia().name()) + ")");
    }

    // ------------------------------------------------------------------ alertas

    /**
     * Anota o que uma passada do avaliador mudou. O id da linha nao volta do
     * dominio (Alerta nao tem campo de id), entao a linha e procurada pelo que
     * ela e: regra mais alvo, enquanto estiver aberta. E isso que faz um app
     * reiniciado no meio do turno nao gravar de novo o aviso que ja esta no
     * arquivo.
     */
    public void registrarAlertas(AvaliadorAlerta.Resultado resultado, long agora) {
        for (int i = 0; i < resultado.disparados.size(); i++) {
            inserirAlertaSeNaoEstiverAberto(resultado.disparados.get(i));
        }
        for (int i = 0; i < resultado.resolvidos.size(); i++) {
            Alerta morto = resultado.resolvidos.get(i);
            escrever("UPDATE alerta SET resolvido_em = " + agora + " WHERE codigo_regra = "
                    + EsquemaBanco.texto(morto.codigoRegra()) + " AND identificador_alvo = "
                    + EsquemaBanco.texto(morto.identificadorAlvo()) + " AND resolvido_em IS NULL");
        }
    }

    private void inserirAlertaSeNaoEstiverAberto(Alerta a) {
        String aberta = "SELECT COUNT(*) FROM alerta WHERE codigo_regra = "
                + EsquemaBanco.texto(a.codigoRegra()) + " AND identificador_alvo = "
                + EsquemaBanco.texto(a.identificadorAlvo()) + " AND resolvido_em IS NULL";
        if (exec.primeiroLongo(aberta, 0L) > 0L) {
            saltos++;
            return;
        }
        inserir("INSERT INTO alerta (codigo_regra, rotulo_regra, nivel, identificador_alvo, rotulo_alvo,"
                + " limite_ms, observado_ms, unidade, disparado_em, som, vibracao) VALUES ("
                + EsquemaBanco.texto(a.codigoRegra()) + ", " + EsquemaBanco.texto(a.rotuloRegra()) + ", "
                + EsquemaBanco.texto(a.nivel().name()) + ", " + EsquemaBanco.texto(a.identificadorAlvo())
                + ", " + EsquemaBanco.texto(a.rotuloAlvo()) + ", " + a.limiteMs() + ", "
                + a.observadoMs() + ", " + EsquemaBanco.texto(a.unidade()) + ", " + a.disparadoEm()
                + ", " + (a.tocaSom() ? 1 : 0) + ", " + (a.vibracao() ? 1 : 0) + ")");
    }

    /** O operador deu o "ok" na tela: o alarme cala, a linha fica e ganha quem reconheceu. */
    public void reconhecerAlertas(String identificadorAlvo, long agora, String quem) {
        escrever("UPDATE alerta SET reconhecido_em = " + agora + ", reconhecido_por = "
                + EsquemaBanco.texto(quem) + " WHERE identificador_alvo = "
                + EsquemaBanco.texto(identificadorAlvo)
                + " AND resolvido_em IS NULL AND reconhecido_em IS NULL");
    }

    // ------------------------------------------------------------------ manutencao

    /**
     * O corte de retencao que a loja configurou. Devolve quanto saiu de cada buffer e ate onde foi
     * o corte, porque "apaguei o que venceu" sem dizer quanto e conversa, e porque a linha cortada
     * e o que a tela de_configuracao precisa mostrar antes de alguem mexer no parametro.
     *
     * As posicoes importam: [0] e [1] sao quantas linhas sairam de leitura e de inventario, [2] e
     * [3] os cortes dessas duas, [4] e [5] o mesmo par para as janelas de radio. Os indices velhos
     * nao se mexeram justamente porque a tela de suporte e a cartilha de mesa ja os leem.
     */
    public long[] purgarVencidas(long agora) {
        long diasLeituras = diasDeConfig(exec, EsquemaBanco.CHAVE_RETENCAO_LEITURAS_DIAS,
                EsquemaBanco.RETENCAO_LEITURAS_PADRAO_DIAS);
        long diasAmostas = diasDeConfig(exec, EsquemaBanco.CHAVE_RETENCAO_AMOSTRAS_DIAS,
                EsquemaBanco.RETENCAO_AMOSTRAS_PADRAO_DIAS);
        long diasJanelas = diasDeConfig(exec, EsquemaBanco.CHAVE_RETENCAO_JANELAS_DIAS,
                EsquemaBanco.RETENCAO_JANELAS_PADRAO_DIAS);
        long corteLeituras = agora - diasLeituras * 86_400_000L;
        long corteAmostas = agora - diasAmostas * 86_400_000L;
        long corteJanelas = agora - diasJanelas * 86_400_000L;
        long antesLeituras = exec.contar("leitura");
        long antesAmostas = exec.contar("inventario_amostra");
        long antesJanelas = exec.contar("janela_radio");
        escrever("DELETE FROM leitura WHERE instante_captura < " + corteLeituras);
        escrever("DELETE FROM inventario_amostra WHERE instante < " + corteAmostas);
        // O AND fim_em IS NOT NULL e o que deixa a janela em andamento sobreviver ao prazo: sem
        // ela, um Bluetooth desligado ha oito meses perderia o comeco do proprio trecho. A trava
        // idx_janela_radio_aberta garante no disco que essa linha aberta e uma so por radio, e e
        // nela que um projector restaurado se apoia para fechar o trecho.
        escrever("DELETE FROM janela_radio WHERE inicio_em < " + corteJanelas
                + " AND fim_em IS NOT NULL");
        return new long[] { antesLeituras - exec.contar("leitura"),
                antesAmostas - exec.contar("inventario_amostra"), corteLeituras, corteAmostas,
                antesJanelas - exec.contar("janela_radio"), corteJanelas };
    }

    /**
     * O operador anulou a visita pelo atalho da tela (MotorResidencia.anularSessao
     * nao passa pelo ouvidor). O arquivo precisa acabar com o mesmo estado que
     * a memoria do motor tem, senao a media do dia seguinte nao bate.
     */
    public void registrarInvalidacao(Sessao s) {
        long rowid = rowid(s);
        atualizarSessao(s, rowid);
        gravarSegmentos(s, rowid);
    }

    // ------------------------------------------------------------------ pecas internas

    /**
     * Escreve o estado inteiro da sessao, nao o pedaco que mudou. Coluna
     * esquecida num UPDATE e o tipo de erro que so aparece seis meses depois,
     * quando o arquivo nao bate com a tela.
     */
    private void atualizarSessao(Sessao s, long rowid) {
        escrever("UPDATE sessao SET saida_em = " + EsquemaBanco.numero(ouNull(s.saidaEm()))
                + ", confianca_saida = "
                + EsquemaBanco.textoOpcional(s.confiancaSaida() == null ? null : s.confiancaSaida().name())
                + ", motivo_saida = " + EsquemaBanco.textoOpcional(s.motivoSaida())
                + ", estado = " + EsquemaBanco.texto(s.estado().name())
                + ", tempo_cego_ms = " + s.tempoCegoMs()
                + ", contador_emendas = " + s.contadorEmendas()
                + ", ultimo_avistamento_em = " + s.ultimoAvistamentoEm()
                + ", observacao = " + EsquemaBanco.textoOpcional(s.observacao())
                + " WHERE id = " + rowid);
    }

    /**
     * Amarra a linha de transicao que causou este efeito a sessao que ele mexeu.
     * Os dois numeros sao diferentes e trocalos e caro: o `id` da transicao so
     * localiza a linha, e quem vai para a coluna `sessao_id` e a visita. Escrever
     * o id da transicao nos dois lados viola a chave estrangeira (a visita com
     * aquele numero quase nunca existe), a remessa inteira e descartada e o
     * UPDATE da visita que estava na mesma remessa se perde junto.
     */
    private void vincular(Transicao causa, long rowidDeSessao) {
        Long rowid = causa == null ? null : rowidPorTransicao.remove(causa);
        if (rowid != null) {
            escrever("UPDATE transicao SET sessao_id = " + rowidDeSessao + " WHERE id = "
                    + rowid.longValue());
        }
    }

    /**
     * Append-only dos termos da equacao 4.5: o que ainda nao virou linha entra,
     * e o trecho que estava aberto recebe o fim. Inicio nunca e reescrito,
     * porque inicio e fato.
     */
    private void gravarSegmentos(Sessao s, long rowid) {
        List<SegmentoResidencia> segmentos = s.segmentos();
        int escritosAntes = antesEscritos(rowid);
        for (int i = escritosAntes; i < segmentos.size(); i++) {
            SegmentoResidencia g = segmentos.get(i);
            inserir("INSERT INTO segmento (sessao_id, codigo_zona, rotulo_zona, inicio_em, fim_em)"
                    + " VALUES (" + rowid + ", " + EsquemaBanco.texto(g.codigoZona()) + ", "
                    + EsquemaBanco.texto(g.rotuloZona()) + ", " + g.inicioEm() + ", "
                    + EsquemaBanco.numero(g.estaAberto() ? null : Long.valueOf(g.fimEm())) + ")");
        }
        if (escritosAntes > 0) {
            SegmentoResidencia ultimo = segmentos.get(escritosAntes - 1);
            if (!ultimo.estaAberto()) {
                escrever("UPDATE segmento SET fim_em = " + ultimo.fimEm() + " WHERE sessao_id = " + rowid
                        + " AND inicio_em = " + ultimo.inicioEm() + " AND fim_em IS NULL");
            }
        }
        segmentosEscritos.put(Long.valueOf(rowid), Integer.valueOf(segmentos.size()));
    }

    private int antesEscritos(long rowid) {
        Long chave = Long.valueOf(rowid);
        Integer ja = segmentosEscritos.get(chave);
        return ja == null ? 0 : ja.intValue();
    }

    private long rowid(Sessao s) {
        if (s.idPersistida() != null) {
            return s.idPersistida().longValue();
        }
        Long porId = rowidPorIdLocal.get(s.idLocal());
        if (porId != null) {
            return porId.longValue();
        }
        throw new IllegalStateException("sessao " + s.idLocal() + " nunca passou por sessaoAberta:"
                + " o projector so escreve visita que ele viu nascer");
    }

    private String diaLocal(long instanteMs) {
        return FormatadorTempo.diaLocal(instanteMs, deslocamentoMinutos(instanteMs));
    }

    private int minutoDoDia(long instanteMs) {
        return FormatadorTempo.minutoDoDia(instanteMs, deslocamentoMinutos(instanteMs));
    }

    private int deslocamentoMinutos(long instanteMs) {
        return fuso.getOffset(instanteMs) / 60_000;
    }

    /**
     * Quantos dias a loja pediu de guarda para uma tabela. Package-private porque o
     * {@code ProjetorRadios} precisa do mesmo numero para recortar a leitura que reabre o
     * historico: dois leitores do mesmo parametro divergiriam, e a divergencia se leria como
     * janela apagada que nunca existiu.
     */
    static long diasDeConfig(Executor exec, String chave, long padrao) {
        String valor = exec.primeiroTexto("SELECT valor FROM config WHERE chave = "
                + EsquemaBanco.texto(chave));
        if (valor == null) {
            return padrao;
        }
        try {
            return Long.parseLong(valor.trim());
        } catch (NumberFormatException e) {
            return padrao;
        }
    }

    private static Long ouNull(long instante) {
        return instante < 0L ? null : Long.valueOf(instante);
    }

    private static String ligouDesligou(boolean valor) {
        return valor ? "1" : "0";
    }

    /** Relogio do aparelho, nao o relogio da historia: "gravada em" e sobre o arquivo. */
    private static long relogioDoAparelho() {
        return System.currentTimeMillis();
    }

    private void escrever(String sql) {
        exec.executar(sql);
        escritas++;
    }

    private long inserir(String sql) {
        long rowid = exec.inserir(sql);
        escritas++;
        return rowid;
    }
}
