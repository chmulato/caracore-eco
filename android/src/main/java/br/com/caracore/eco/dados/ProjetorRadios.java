package br.com.caracore.eco.dados;

import br.com.caracore.eco.dominio.EstadoDosRadios;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Projecao: o que o radio afirmou vira linha de `janela_radio`.
 *
 * Mesma forma do {@link ProjetorBanco}: quem decide o que e janela continua sendo o
 * dominio, e aqui so ha traducao de objeto para coluna. Por isso esta classe
 * implementa {@link EstadoDosRadios.OuvidorDeRadios} em vez de ser chamada pelo
 * {@code EstadoDosRadios}: o historico ja anunciava, so faltava alguem anotar.
 *
 * A janela nasce linha no instante em que abre, com `fim_em` NULL, e e a MESMA linha
 * que fecha depois. Isso e o que faz o gravado valer a pena: um Bluetooth que apagou
 * as 21h de ontem e continuou apagado quando o Android matou o processo e o app abriu
 * de manha ganha um trecho so, das 21h ate a hora em que acendeu -- e nao dois, nem
 * um comecando no relogio de hoje. Reler o arquivo e o que devolve o comeco.
 *
 * O que esta classe nao faz:
 * - nao apaga janela vencida: o corte mora em {@code ProjetorBanco.purgarVencidas()}, que le
 *   `retencao_janelas_dias` da config. Radio muda poucas vezes por dia, entao a tabela cresce
 *   devagar, mas cresce -- e decisao de politica, nao deste arquivo, ate onde crescer;
 * - nao deduz transicao que o dominio nao viu: se o ouvidor recebe um fechamento
 *   sem abertura guardada, ele registra a recusa em vez de inventar a linha.
 *
 * Sem Android de proposito, como o resto de dados: a mesma classe roda no aparelho
 * (pelo {@code EcoBanco}) e na cartilha de mesa (pelo ExecutorSqlite3 ou um falso), o
 * que e a unica forma de provar conta de banco sem emulador.
 */
public final class ProjetorRadios implements EstadoDosRadios.OuvidorDeRadios {

    private final Executor exec;
    private final Map<EstadoDosRadios.Radio, Long> linhaAberta =
            new EnumMap<EstadoDosRadios.Radio, Long>(EstadoDosRadios.Radio.class);

    private long escritas;
    private long recusas;

    public ProjetorRadios(Executor exec) {
        if (exec == null) {
            throw new IllegalArgumentException("executor obrigatorio");
        }
        this.exec = exec;
    }

    /**
     * Religa o historico ao arquivo: primeiro le o que ja existe, depois passa a
     * anunciar aqui. A ordem importa -- anunciar antes de ler deixaria a janela aberta
     * de ontem sem linha conhecida para fechar, e o fechamento cairia em recusa.
     */
    public void conectar(EstadoDosRadios historico) {
        restaurarNo(historico);
        historico.definirOuvidor(this);
    }

    /**
     * Le o arquivo e devolve o historico reconstruido, sem escrever nada.
     *
     * O recorte e o mesmo numero que purgarVencidas() usa para apagar: leria mais, a memoria do
     * celular guardaria janela que ja nao esta no disco; leria menos, o gravado pareceria menor do
     * que e. Quem manda no prazo e a config, nunca esta classe.
     */
    public void restaurarNo(EstadoDosRadios historico) {
        linhaAberta.clear();
        long dias = ProjetorBanco.diasDeConfig(exec, EsquemaBanco.CHAVE_RETENCAO_JANELAS_DIAS,
                EsquemaBanco.RETENCAO_JANELAS_PADRAO_DIAS);
        long corteEm = System.currentTimeMillis() - dias * 86_400_000L;
        List<EstadoDosRadios.Janela> janelas = new ArrayList<EstadoDosRadios.Janela>();
        for (Executor.Fila linha : exec.consultar(EsquemaBanco.consultaJanelasRadio(corteEm))) {
            EstadoDosRadios.Radio radio = radioDe(linha.texto(1));
            if (radio == null) {
                recusas++;
                continue;
            }
            Long fim = linha.longoOpcional(4);
            if (fim == null) {
                linhaAberta.put(radio, Long.valueOf(linha.longo(0)));
                janelas.add(new EstadoDosRadios.Janela(radio, linha.booleano(2), linha.longo(3), 0L));
                continue;
            }
            janelas.add(new EstadoDosRadios.Janela(radio, linha.booleano(2), linha.longo(3), fim.longValue()));
        }
        historico.restaurar(janelas);
    }

    @Override
    public void janelaAberta(EstadoDosRadios.Janela janela) {
        long id = exec.inserir(EsquemaBanco.insertJanelaRadio(janela.radio.name(), janela.ligado,
                janela.inicioMs, System.currentTimeMillis()));
        if (id < 0L) {
            recusas++;
            return;
        }
        linhaAberta.put(janela.radio, Long.valueOf(id));
        escritas++;
    }

    @Override
    public void janelaFechada(EstadoDosRadios.Janela janela) {
        Long id = linhaAberta.remove(janela.radio);
        if (id == null) {
            recusas++;
            return;
        }
        exec.executar(EsquemaBanco.fecharJanelaRadio(id.longValue(), janela.fimMs));
        escritas++;
    }

    /** Quantas linhas este projector escreveu e quantas ele recusou -- a tela de suporte le. */
    public long escritas() {
        return escritas;
    }

    public long recusas() {
        return recusas;
    }

    /** Nome de radio vindo do arquivo. Desconhecido devolve null: radio novo nao derruba a leitura. */
    private static EstadoDosRadios.Radio radioDe(String nome) {
        if (nome == null) {
            return null;
        }
        try {
            return EstadoDosRadios.Radio.valueOf(nome.trim());
        } catch (IllegalArgumentException desconhecido) {
            return null;
        }
    }
}

