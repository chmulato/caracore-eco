// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * A ronda dos dois radios: os tres degraus que ela refaz e as contas do que o aparelho nao respondeu.
 *
 * Por que esta classe existe separada do vigia do celular: os tres degraus -- religar o arquivo,
 * semear o estado atual, pendurar a campainha -- sao exatamente o que a loja cobra, e eles moravam
 * dentro de um arquivo com import de Android. Enquanto moraram la, nenhuma cartilha de mesa conseguia
 * responder se um degrau que falha cala os outros, e a unica resposta possivel era ler o codigo. Aqui
 * nao ha SDK nenhum: as perguntas do aparelho entram por {@link Sonda}, o registro do aviso por
 * {@link Campainha} e o arquivo por {@link Arquivo}, entao cada recusa pode ser encenada sem permissao
 * concedida, sem banco aberto e sem telefone na mao. O vigia do celular ({@code aparelho/VigiaDeRadios})
 * e o que ainda toca Android, e so porque e la que o adaptador e o receptor moram.
 *
 * A ordem dos degraus e escrita aqui de proposito: primeiro o arquivo, depois a semente, so entao a
 * campainha. Semear antes de ler o arquivo abriria uma janela nova em cima da que comecou ontem, e o
 * trecho que atravessou a noite sairia do relatorio em pedacos.
 *
 * Nada aqui jura pelo que nao viu. {@link #vigiando()} e falso enquanto o registro nao pega, e
 * pergunta sem resposta vira conta, nao janela: {@code null} da {@link Sonda} significa "o aparelho nao
 * disse", e abrir uma janela desligada ali inventaria um trecho que ninguem observou. Quem manda nas
 * janelas continua sendo o {@link EstadoDosRadios} -- esta classe so decide quando perguntar e o que
 * fazer quando a resposta nao vem.
 */
public final class RondaDosRadios {

    /** As duas perguntas de tres respostas que so o aparelho sabe fazer. */
    public interface Sonda {

        /**
         * {@code TRUE}, {@code FALSE}, ou {@code null} para "nao respondeu" -- aparelho sem Bluetooth,
         * estado intermediario, aviso fora de ordem. Lancar vale como recusa do sistema (e o caso da
         * permissao que nao foi concedida) e entra na conta de sondas recusadas.
         */
        Boolean bluetoothLigado();

        /** O mesmo tres-valores para a rede local. */
        Boolean wifiLigado();
    }

    /** Onde a ronda pendura o aviso de que um radio se mexeu. */
    public interface Campainha {

        /**
         * {@code true} quando o sistema aceitou o aviso. {@code false} ou lancar contam como registro
         * recusado, e a ronda tenta de novo na proxima chamada.
         */
        boolean anexar(Alarme alarme);
    }

    /**
     * A campainha tocando: qual dos dois radios o aparelho disse que se mexeu, e em que instante.
     *
     * O instante vem de quem ouviu o aviso, nao de quem anota: o trecho medido comeca no broadcast,
     * e nao no fim da passada de leitura do adaptador.
     */
    public interface Alarme {

        /** Radio ausente ou desconhecido nao abre janela nenhuma: e o silencio de sempre. */
        void radioAvisou(EstadoDosRadios.Radio radio, long agoraMs);
    }

    /** O arquivo das janelas, visto de fora: religar e ler o que ja existe la. */
    public interface Arquivo {

        /**
         * Liga o projector ao historico. Lancar significa "o disco recusou agora": a sessao continua
         * em memoria e a conta de {@link RondaDosRadios#falhasDeRegistro()} sobe.
         */
        void religar(EstadoDosRadios historico);
    }

    /** A vigia sem banco: o aparelho com o arquivo fechado, que ainda assim ouve os radios. */
    public static final Arquivo SEM_ARQUIVO = new Arquivo() {
        @Override
        public void religar(EstadoDosRadios historico) {
            // Nada para religar: de proposito, esta ronda nao conta falha de quem nunca teve arquivo.
        }
    };

    private final EstadoDosRadios historico = new EstadoDosRadios();
    private final Sonda sonda;
    private final Campainha campainha;
    private final Arquivo arquivo;

    private long sondasRecusadas;
    private long registrosRecusados;
    private long falhasDeRegistro;
    private boolean arquivoReligado;
    private boolean vigiando;

    /**
     * A campainha tocando virou chamada de ronda. Um objeto proprio em vez de {@code this} porque o
     * Java nao deixa a classe implementar interface declarada dentro dela mesma -- e o adapter de tres
     * linhas sai mais honesto que mover a interface para outro arquivo so para caber no idioma.
     */
    private final Alarme alarme = new Alarme() {
        @Override
        public void radioAvisou(EstadoDosRadios.Radio radio, long agoraMs) {
            RondaDosRadios.this.radioAvisou(radio, agoraMs);
        }
    };

    public RondaDosRadios(Sonda sonda, Campainha campainha, Arquivo arquivo) {
        if (sonda == null || campainha == null || arquivo == null) {
            throw new IllegalArgumentException("sonda, campainha e arquivo sao obrigatorios");
        }
        this.sonda = sonda;
        this.campainha = campainha;
        this.arquivo = arquivo;
    }

    /** O historico que a tela e o relatorio de cobertura leem. */
    public EstadoDosRadios historico() {
        return historico;
    }

    /** A ronda esta de fato ouvindo? {@code false} e o silencio com motivo: permissao ou registro. */
    public boolean vigiando() {
        return vigiando;
    }

    /** O primeiro degrau pegou? Serve para a cartilha provar que relogar nao se repete a toa. */
    public boolean arquivoReligado() {
        return arquivoReligado;
    }

    /** Perguntas que o sistema nao respondeu. Ausencia de resposta nao e "desligado". */
    public long sondasRecusadas() {
        return sondasRecusadas;
    }

    /** Tentativas de registro recusadas. Cada uma delas e um periodo em que a vigia esteve muda. */
    public long registrosRecusados() {
        return registrosRecusados;
    }

    /** Avisos que chegaram mas nao viraram janela por culpa do arquivo, mais a escrita que estourou. */
    public long falhasDeRegistro() {
        return falhasDeRegistro;
    }

    /** Os tres degraus, na ordem, com o relogio do aparelho. */
    public void vigiar() {
        vigiar(System.currentTimeMillis());
    }

    /**
     * Os tres degraus com o instante vindo de fora, que e o que permite a cartilha encenar a noite que
     * atravessa a morte do processo sem relogio nenhum. No celular, quem traz o instante e o vigia do
     * aparelho ({@code aparelho/VigiaDeRadios}), com o relogio do sistema na mao.
     *
     * Cada degrau falha sozinho e deixa os outros acontecerem. Subir a excecao do primeiro custava o
     * ultimo -- e o ultimo e o que faz a vigia existir. Por isso o metodo e idempotente: quem chega
     * depois de conceder a permissao pode chamar de novo, e so o que faltou e refeito.
     */
    public void vigiar(long agoraMs) {
        religarArquivo();
        semearEstadoAtual(agoraMs);
        registrarCampainha();
    }

    /**
     * O que a campainha faz quando o aparelho avisa: pergunta de novo aquele radio e anota o extremo
     * que ele mostra agora, nao o extra do aviso. Um aviso fora de ordem, repetido ou mandado por outro
     * aplicativo no maximo faz uma passada de leitura a mais; o que entra no historico passa pelos dois
     * unicos valores que ele aceita como transicao.
     */
    private void radioAvisou(EstadoDosRadios.Radio radio, long agoraMs) {
        if (radio == EstadoDosRadios.Radio.BLUETOOTH) {
            Boolean estado = perguntarBluetooth();
            if (estado != null) {
                registrar(radio, estado.booleanValue(), agoraMs);
            }
            return;
        }
        if (radio == EstadoDosRadios.Radio.WIFI) {
            Boolean estado = perguntarWifi();
            if (estado != null) {
                registrar(radio, estado.booleanValue(), agoraMs);
            }
        }
    }

    private void religarArquivo() {
        if (arquivoReligado) {
            return;
        }
        try {
            arquivo.religar(historico);
            arquivoReligado = true;
        } catch (RuntimeException arquivoRecusado) {
            // Banco ilegivel no instante de abrir nao pode calar a vigia: sem o arquivo religado, as
            // janelas desta sessao continuam no historico em memoria e o relatorio sai -- so nao
            // atravessa a morte do processo.
            falhasDeRegistro++;
        }
    }

    private void semearEstadoAtual(long agoraMs) {
        Boolean estadoBlue = perguntarBluetooth();
        if (estadoBlue != null) {
            registrar(EstadoDosRadios.Radio.BLUETOOTH, estadoBlue.booleanValue(), agoraMs);
        }
        Boolean estadoRede = perguntarWifi();
        if (estadoRede != null) {
            registrar(EstadoDosRadios.Radio.WIFI, estadoRede.booleanValue(), agoraMs);
        }
    }

    private void registrarCampainha() {
        if (vigiando) {
            return;
        }
        boolean aceito;
        try {
            aceito = campainha.anexar(alarme);
        } catch (RuntimeException registroRecusado) {
            registrosRecusados++;
            return;
        }
        if (!aceito) {
            registrosRecusados++;
            return;
        }
        // Guardar o "vigiando" so depois que o sistema aceitou: marcar antes faria a vigia jurar que
        // ouve um aviso que nunca foi registrado, e o relatorio negaria janela por um tempo mudo.
        vigiando = true;
    }

    private Boolean perguntarBluetooth() {
        try {
            return sonda.bluetoothLigado();
        } catch (RuntimeException consultaRecusada) {
            sondasRecusadas++;
            return null;
        }
    }

    private Boolean perguntarWifi() {
        try {
            return sonda.wifiLigado();
        } catch (RuntimeException consultaRecusada) {
            sondasRecusadas++;
            return null;
        }
    }

    /**
     * Registrar no dominio e a unica escrita que a ronda faz, entao o try nao protege conta de janela:
     * protege quem chama. O gravador roda la dentro e pode estourar por disco cheio ou banco fechado.
     */
    private void registrar(EstadoDosRadios.Radio radio, boolean ligado, long instanteMs) {
        try {
            historico.registrar(radio, ligado, instanteMs);
        } catch (RuntimeException gravacaoRecusada) {
            falhasDeRegistro++;
        }
    }
}
