// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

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
 * O disco guarda a mesma regra: `idx_janela_radio_aberta` recusa, no SQLite, a segunda
 * janela aberta do mesmo radio. Quando o INSERT bate nela -- aparelho que veio da v2 sem
 * o saneamento, ou projector que abriu sem reler o arquivo --, este arquivo fecha a
 * linha velha no instante em que a nova comecou e tenta de novo uma unica vez.
 *
 * O saramento pode falhar em dois pontos, e cada um tem uma consequencia propria:
 * - o fechamento da linha velha recusado (por exemplo o `CHECK (fim_em >= inicio_em)`
 *   quando o relogio do aparelho recuou entre processos): a janela velha segue aberta no
 *   disco, o mapa nao muda -- ele continua apontando a linha que o arquivo tambem mantem
 *   aberta -- e o caso entra em {@code aberturasTravadas};
 * - o fechamento vence e a abertura nova recusa: no disco nao ha mais janela aberta deste
 *   radio, entao o id velho sai do mapa. Deixar o id ali faria o fechamento seguinte
 *   reescrever o fim de uma linha que ja fechou -- e essa seria a memoria contando uma
 *   historia que o arquivo nao conta. O caso tambem conta em {@code aberturasTravadas}.
 *
 * Em ambos, a recusa nao vira erro engolido: fica num contador que a tela de suporte pode
 * nomear.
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
    private long aberturasRecuperadas;
    private long aberturasTravadas;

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
        long id;
        try {
            id = inserir(janela);
        } catch (RuntimeException recusadaPeloDisco) {
            // A trava recusou: o arquivo tem uma janela aberta que este processo nao
            // conhece. Fecha a velha onde a nova comeca e tenta uma vez so -- recusa de
            // disco nao melhora repetindo.
            try {
                exec.executar(EsquemaBanco.fecharJanelaAbertaDoRadio(janela.radio.name(),
                        janela.inicioMs));
            } catch (RuntimeException fechamentoRecusado) {
                // O proprio fechamento foi recusado (o CHECK `fim_em >= inicio_em` quando o
                // relogio recuou, por exemplo). A linha velha segue aberta no disco e o mapa
                // fica como esta: soltar o id aqui deixaria a memoria sem a unica linha que
                // ainda tem para fechar.
                aberturasTravadas++;
                return;
            }
            escritas++;
            try {
                id = inserir(janela);
            } catch (RuntimeException segundaRecusa) {
                // O fechamento venceu: no disco nao ha mais janela aberta deste radio. Soltar
                // o id velho evita que o fechamento seguinte reescreva o fim de uma linha ja
                // fechada -- memoria e arquivo seguem contando a mesma historia.
                linhaAberta.remove(janela.radio);
                aberturasTravadas++;
                return;
            }
            aberturasRecuperadas++;
        }
        if (id < 0L) {
            recusas++;
            return;
        }
        linhaAberta.put(janela.radio, Long.valueOf(id));
        escritas++;
    }

    private long inserir(EstadoDosRadios.Janela janela) {
        return exec.inserir(EsquemaBanco.insertJanelaRadio(janela.radio.name(), janela.ligado,
                janela.inicioMs, System.currentTimeMillis()));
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

    /**
     * Ordens de escrita que o disco aceitou: abertura, fechamento e o fechamento do
     * saramento. Conta ordens, nao linhas afetadas (um UPDATE que casa zero linhas conta)
     * e nao inclui tentativa recusada -- essas vivem nos contadores de recusa.
     */
    public long escritas() {
        return escritas;
    }

    /**
     * Eventos que este projector deixou de gravar sem retentativa: radio desconhecido na
     * leitura do arquivo, abertura sem rowid e fechamento sem linha na memoria. E a recusa
     * silenciosa de quem le e nao inventa; a recusa da trava tem contador proprio.
     */
    public long recusas() {
        return recusas;
    }

    /**
     * Aberturas que a trava recusou e o saramento resolveu: o fechamento da linha velha e
     * a abertura nova venceram. Cada uma soma duas ordens em {@link #escritas()}.
     */
    public long aberturasRecuperadas() {
        return aberturasRecuperadas;
    }

    /**
     * Aberturas que o saramento nao resolveu, por inteiro ou em parte: o fechamento da
     * linha velha foi recusado, ou ele venceu e a abertura nova nao. O radio fica sem
     * linha aberta nova; quando o fechamento venceu, o id velho sai do mapa para nao
     * reescrever linha ja fechada.
     *
     * Nenhum destes quatro contadores viaja hoje no payload da tela: expo-los e edicao em
     * {@code ionic/android}, frente separada. Ate la, quem le e a cartilha e o suporte.
     */
    public long aberturasTravadas() {
        return aberturasTravadas;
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
