package br.com.caracore.eco.aparelho;

import android.content.Context;

import java.util.List;

import br.com.caracore.eco.dados.ProjetorBanco;
import br.com.caracore.eco.dados.RecomposerBanco;
import br.com.caracore.eco.dominio.MotorResidencia;
import br.com.caracore.eco.dominio.PoliticaSessao;
import br.com.caracore.eco.dominio.Sessao;
import br.com.caracore.eco.dominio.Transicao;
import br.com.caracore.eco.dominio.ZonaConfig;

/**
 * O fio que liga o motor de residencia ao banco do aparelho.
 *
 * Esta classe e o item 4 da trilha de empacotamento (docs/01 secao 10.2):
 * abrir o {@link EcoBanco}, montar o {@link ProjetorBanco} como ouvinte do
 * motor, chamar {@link RecomposerBanco} na abertura e agendar o
 * {@link ProjetorBanco#purgarVencidas(long)}. A decisao morar aqui, e nao
 * espalhada pela Activity, e de medicao: os cinco instrumentos de bancada ja
 * provam dominio, camada de dados e recomposicao com um {@code Executor} de
 * arquivo, e o que nunca tinha sido escrito -- ate hoje -- e a sequencia que o
 * celular executa. Se a sequencia estiver na tela, ela so e conferida em
 * aparelho, e aparelho na bancada e o portao que ainda nao passou.
 *
 * A ordem da abertura e a ordem que a prova da camada de dados consagra:
 *
 * <ol>
 * <li>{@link EcoBanco} abre (e cria) {@code caracore_eco.db} na pasta privada
 * do app -- {@code allowBackup=false} no manifesto, entao nada disso sai do
 * aparelho por backup;</li>
 * <li>se o arquivo ainda nao tem zona nenhuma, a casa e semeada com o padrao de
 * fabrica: fuso de instalacao, politica padrao (emenda de 45 s, catalogo
 * obrigatorio no radio, amostra de inventario a cada 30 s) e as duas zonas que
 * a tela sabe nomear. Semear so quando esta vazio e o que faz o app religar
 * dezenas de vezes sem reescrever a opinicao da loja;</li>
 * <li>{@link RecomposerBanco#motorRecomposto(long, br.com.caracore.eco.dominio.OuvidorDoMotor)}
 * traz o turno de volta do arquivo -- com a regra D6 incluida, porque quem
 * conta o buraco de emenda e o {@link Sessao}, e o replay passa pelo mesmo
 * codigo que a onda 2 provou;</li>
 * <li>o {@link ProjetorBanco} e entregue ao motor como ouvinte, entao cada
 * transicao que a tela provoca escreve na hora: nao existe "memoria do app que
 * o arquivo nao sabe".</li>
 * </ol>
 *
 * O que esta casca NAO faz, declarado em vez de escondido no comentario:
 *
 * - nao liga o canal de atualizacao (sem INTERNET no manifesto, sem chave do
 *   canal -- D-1/D-2 continuam decisoes do dono), entao a faixa de
 *   {@link FaixaDeAviso} entra na tela vazia e so o rodape de marca e escrito;
 * - nao tem leitor BLE: as transicoes que nascem aqui sao todas
 *   {@code MANUAL}, com a confianca e a tecnologia marcadas como tais;
 * - nao faz nada em thread propria. {@link EcoBanco} abre o SQLite no
 *   construtor, e o painel escreve no fio principal. Num pacote de bancada, com
 *   uma tabela de dezenas de linhas, isso e aceitavel e medido; na onda 5, com
 *   historico e exportacao, o relogio passa para um fio de trabalho -- o
 *   contrato de escrita do ProjetorBanco ja e sequencial, entao a mudanca e de
 *   chamada, nao de dado.
 */
public final class OperacaoLocal {

    /** As duas zonas que a tela de bancada sabe nomear, sempre com o mesmo codigo. */
    public static final String ZONA_SALAO = "SALAO";
    public static final String ZONA_CAIXA = "CAIXA";

    private final EcoBanco banco;
    private final ProjetorBanco projetor;
    private final RecomposerBanco recomposer;

    private final String linhaDaAbertura;
    private final long[] corteDeRetencao;
    private final boolean semeadora;

    private MotorResidencia motor;
    private long ticks;
    private long ultimoTickEmMs;

    private OperacaoLocal(EcoBanco banco, ProjetorBanco projetor, RecomposerBanco recomposer,
            String linhaDaAbertura, long[] corteDeRetencao, boolean semeadora) {
        this.banco = banco;
        this.projetor = projetor;
        this.recomposer = recomposer;
        this.linhaDaAbertura = linhaDaAbertura;
        this.corteDeRetencao = corteDeRetencao;
        this.semeadora = semeadora;
    }

    /**
     * Abre o arquivo, semea se ele esta vazio e devolve o motor ja recomposto.
     * Chamado uma vez, no {@code onCreate} do {@link EcoAplicacao}.
     */
    public static OperacaoLocal abrir(Context contexto) {
        long agora = System.currentTimeMillis();
        EcoBanco banco = new EcoBanco(contexto.getApplicationContext());
        ProjetorBanco projetor = new ProjetorBanco(banco);
        RecomposerBanco recomposer = new RecomposerBanco(banco);

        List<ZonaConfig> zonasDoArquivo = recomposer.carregarZonas();
        boolean semeadora = zonasDoArquivo.isEmpty();
        if (semeadora) {
            projetor.registrarFusoDeInstalacao(agora);
            projetor.registrarPolitica(PoliticaSessao.padrao(), agora);
            projetor.criarZona(ZonaConfig.padraoSalao(ZONA_SALAO, "Salao"), agora);
            projetor.criarZona(ZonaConfig.padraoPonto(ZONA_CAIXA, "Caixa"), agora);
        }

        MotorResidencia motor = recomposer.motorRecomposto(agora, projetor);
        String linhaDaAbertura = recomposer.recompor(agora).resumo();
        long[] corte = projetor.purgarVencidas(agora);

        OperacaoLocal operacao = new OperacaoLocal(banco, projetor, recomposer, linhaDaAbertura,
                corte, semeadora);
        operacao.motor = motor;
        return operacao;
    }

    /** O motor vivo: quem decide permanencia, emenda e cor de setor. */
    public MotorResidencia motor() {
        return motor;
    }

    /** Quantas batidas do relogio do turno este processo ja deu. */
    public long ticks() {
        return ticks;
    }

    /** Instante da ultima batida, ou 0 se o relogio ainda nao andou. */
    public long ultimoTickEmMs() {
        return ultimoTickEmMs;
    }

    /** Quantas linhas o projeto gravou no arquivo desde a abertura. */
    public long escritasNoArquivo() {
        return projetor.totalDeEscritas();
    }

    /** Quantas escritas o projeto deixou de fazer porque nao mudou nada. */
    public long saltosNoArquivo() {
        return projetor.totalDeSaltos();
    }

    // ------------------------------------------------------------------ via do operador

    /**
     * Entrada marcada pelo caixa. Zona errada e recusa com nome, nao excecao:
     * {@code MotorResidencia.exigeZona} lanca, e a tela nao pode fechar porque
     * alguem digitou "SAO".
     */
    public String marcarEntrada(String codigoTag, String codigoZona, long agora) {
        String tag = normalizar(codigoTag);
        if (tag.length() == 0) {
            return "recusa: digite o codigo da etiqueta antes de marcar entrada";
        }
        String zona = normalizar(codigoZona);
        try {
            Transicao t = motor.marcarEntradaManual(tag, zona, agora);
            Sessao s = motor.sessaoDaTag(tag);
            return "ENTRADA " + tag + " em " + zona + " -> " + t.tipo() + " (" + t.motivo() + ")"
                    + linhaDaSessao(s, agora);
        } catch (IllegalArgumentException e) {
            return "recusa: " + e.getMessage();
        }
    }

    /** Saida marcada pelo caixa. Tag sem sessao aberta devolve linha, nao erro. */
    public String marcarSaida(String codigoTag, long agora) {
        String tag = normalizar(codigoTag);
        if (tag.length() == 0) {
            return "recusa: digite o codigo da etiqueta antes de marcar saida";
        }
        Transicao t = motor.marcarSaidaManual(tag, agora);
        return "SAIDA " + tag + " -> " + t.tipo() + " (" + t.motivo() + ")";
    }

    /**
     * Relogio do turno: fecha sessoes acima do teto, amostra o inventario e
     * avisa o projetor. Devolve quantas transicoes o tempo produziu.
     */
    public int inspecionarTempo(long agora) {
        List<Transicao> feitas = motor.inspecionarTempo(agora);
        ticks++;
        ultimoTickEmMs = agora;
        return feitas.size();
    }

    /**
     * Religao o motor a partir do arquivo. O botao RELER O ARQUIVO da tela e o
     * unico chamador: depois de apertar ENTRADA, fechar o app nem precisa -- o
     * motor novo nasce so com o que esta no disco, e o que a tela mostra passa a
     * ser a prova de que a escrita chegou ao arquivo.
     */
    public void recomporDoArquivo(long agora) {
        motor = recomposer.motorRecomposto(agora, projetor);
    }

    // ------------------------------------------------------------------ o que a tela mostra

    /**
     * O painel em texto: o que o arquivo disse na abertura, o que o motor tem
     * aberto agora e os contadores que a banca precisa ver sem ligar adb.
     */
    public String painel(long agora) {
        StringBuilder sb = new StringBuilder();
        sb.append("arquivo ").append(EcoBanco.ARQUIVO).append(" (esquema v")
                .append(EcoBanco.VERSAO).append(")")
                .append(semeadora ? " - casinha semeada agora" : " - ja existia").append('\n');
        sb.append("na abertura: ").append(linhaDaAbertura).append('\n');
        sb.append("retencao: leituras cortadas=").append(corteDeRetencao[0])
                .append(" amostras cortadas=").append(corteDeRetencao[1]).append('\n');

        sb.append("abertas do motor: ").append(motor.abertas().size());
        List<Sessao> abertas = motor.abertas();
        for (int i = 0; i < abertas.size(); i++) {
            sb.append(linhaDaSessao(abertas.get(i), agora));
        }
        sb.append('\n');

        sb.append("emendas do turno: ").append(motor.contadorEmendas())
                .append(" | leituras=").append(motor.contadorLeituras())
                .append(" rejeitadas=").append(motor.contadorRejeitadas())
                .append(" avulsas=").append(motor.contadorAvulsas())
                .append(" divergencias=").append(motor.contadorDivergencias()).append('\n');
        sb.append("relogio: ticks=").append(ticks)
                .append(ultimoTickEmMs == 0L ? " (parado)" : " (ha " + segundosDesde(ultimoTickEmMs, agora) + "s)")
                .append(" | escritas=").append(projetor.totalDeEscritas())
                .append(" saltos=").append(projetor.totalDeSaltos()).append('\n');
        sb.append("no arquivo: sessoes=").append(banco.contar("sessao"))
                .append(" transicoes=").append(banco.contar("transicao"))
                .append(" leituras=").append(banco.contar("leitura")).append('\n');
        sb.append("inventario do motor: ").append(motor.inventarioAtual(agora, null).toString());
        return sb.toString();
    }

    // ------------------------------------------------------------------ miudo

    private String linhaDaSessao(Sessao s, long agora) {
        if (s == null) {
            return "";
        }
        return " | " + s.codigoTag() + " em " + s.codigoZona()
                + " ha " + (agora - s.entradaEm()) / 60_000L + "min"
                + " emendas=" + s.contadorEmendas()
                + " cegoEmenda=" + s.tempoEmendaCegoMs() / 1_000L + "s";
    }

    private static String normalizar(String texto) {
        return texto == null ? "" : texto.trim().toUpperCase(java.util.Locale.ROOT);
    }

    private static long segundosDesde(long instante, long agora) {
        return (agora - instante) / 1_000L;
    }
}
