// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Context;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

import br.com.caracore.eco.dados.EsquemaBanco;
import br.com.caracore.eco.dados.Executor;
import br.com.caracore.eco.dados.ProjetorBanco;
import br.com.caracore.eco.dados.RecomposerBanco;
import br.com.caracore.eco.dominio.AgendaPeriodos;
import br.com.caracore.eco.dominio.AvaliadorAlerta;
import br.com.caracore.eco.dominio.EstadoDaLeitura;
import br.com.caracore.eco.dominio.FonteDeCalibragem;
import br.com.caracore.eco.dominio.MotorResidencia;
import br.com.caracore.eco.dominio.ObservadorBluetooth;
import br.com.caracore.eco.dominio.ObservadorRedeWifi;
import br.com.caracore.eco.dominio.PainelDeGestao;
import br.com.caracore.eco.dominio.PeriodoOperacao;
import br.com.caracore.eco.dominio.PerfilDeCalibragem;
import br.com.caracore.eco.dominio.PonteDeSinalUsb;
import br.com.caracore.eco.dominio.RelatorioCobertura;
import br.com.caracore.eco.dominio.Relogio;
import br.com.caracore.eco.dominio.Sessao;
import br.com.caracore.eco.dominio.SessaoCobertura;
import br.com.caracore.eco.dominio.SondaDeRuidoAmbiente;
import br.com.caracore.eco.dominio.SugestaoDePerfil;
import br.com.caracore.eco.dominio.Tecnologia;
import br.com.caracore.eco.dominio.Transicao;
import br.com.caracore.eco.dominio.TransporteSerialUsb;
import br.com.caracore.eco.dominio.UnidadeSessao;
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
 * <li>{@link RecomposerBanco#motorRecomposto(long, br.com.caracore.eco.dominio.OuvidorDoMotor)}
 * traz o turno de volta do arquivo -- com a regra D6 incluida, porque quem
 * conta o buraco de emenda e o {@link Sessao}, e o replay passa pelo mesmo
 * codigo que a onda 2 provou;</li>
 * <li>o {@link ProjetorBanco} e entregue ao motor como ouvinte, entao cada
 * transicao que a tela provoca escreve na hora: nao existe "memoria do app que
 * o arquivo nao sabe";</li>
 * <li>o {@link EcoBanco} ja criou o arquivo com as tres zonas, os dois turnos, as
 * cinco regras e as onze chaves de {@code popularPadroes()}, entao o que esta
 * casca acrescenta na abertura e o que so se sabe no aparelho: o fuso de
 * instalacao (decisao 4 do {@link EsquemaBanco}, que nenhum outro lugar pode
 * opinar) e, se o arquivo nao tem zona nenhuma, a politica que ele mesmo traz
 * (de fabrica: emenda de 45 s, catalogo obrigatorio no radio, amostra de
 * inventario a cada 30 s) e as duas zonas que a tela sabe nomear. Checar se o
 * arquivo esta sem zona, e nao se a lista de zonas ativas esta vazia, e o que faz
 * o app religar dezenas de vezes sem reescrever a opiniao da loja e sem estourar
 * o UNIQUE de {@code zona.codigo};</li>
 * <li>as regras de alerta voltam do arquivo para um {@link AvaliadorAlerta}, e uma
 * passada dele corre na abertura, no tique do relogio e depois de cada tecla do
 * operador. O {@link ProjetorBanco} ja sabia gravar alerta; o que faltava era
 * alguem chamar o avaliador: sem chamada a tabela {@code alerta} fica vazia, e o
 * teto que a loja cadastrou so vale na memoria do processo.</li>
 * </ol>
 *
 * O que esta casca NAO faz, declarado em vez de escondido no comentario:
 *
 * - nao liga o canal de atualizacao: quem da a batida e o relogio do
 *   {@link ServicoTurnoLocal}, nao esta casca. A publica da casa esta embutida
 *   desde 05/12/2026, mas o anuncio em si ainda nao foi publicado (o endereco que
 *   o codigo monta devolve 404), e D-1 (minSdk x Ed25519) e D-2 (onde o manifesto
 *   mora) continuam decisoes do dono. A faixa de
 *   {@link FaixaDeAviso} entra na tela vazia e so o rodape de marca e escrito;
 * - as teclas de entrada continuam criando transicoes {@code MANUAL}; a
 *   varredura BLE/classica agrega contagens sem gravar enderecos;
 * - nao faz nada em thread propria. {@link EcoBanco} abre o SQLite no
 *   construtor, e o painel escreve no fio principal. Num pacote de bancada, com
 *   uma tabela de dezenas de linhas, isso e aceitavel e medido; na onda 5, com
 *   historico e exportacao, o relogio passa para um fio de trabalho -- o
 *   contrato de escrita do ProjetorBanco ja e sequencial, entao a mudanca e de
 *   chamada, nao de dado.
 */
public final class OperacaoLocal {

    /**
     * As duas zonas que a tela de bancada sabe nomear, sempre com o mesmo codigo.
     * O codigo gravado e o da semente antiga: troca-lo seria migracao de dado,
     * nao renomeacao, porque as visitas ja escritas apontam para ele.
     */
    public static final String ZONA_RECINTO = "SALAO";
    public static final String ZONA_CAIXA = "CAIXA";
    public static final String AMOSTRA_BLUETOOTH = "__COBERTURA_BLUETOOTH__";
    /**
     * A marca da mesma tabela para a medida que a escuta da rede local fez. As duas
     * fontes gravam so contagem agregada em {@code inventario_amostra} e se separa
     * uma da outra por esta marca: o relatorio de uma nunca le a amostra da outra.
     * Marca nova nao exige migracao de esquema, porque a tabela ja tem indice por
     * (codigo_zona, instante) e a retencao apaga por instante, sem olhar a marca.
     */
    public static final String AMOSTRA_WIFI = "__COBERTURA_WIFI__";

    /**
     * O teto usado fora de qualquer turno cadastrado. Mesmo numero do
     * {@code AvaliadorAlerta.padrao()}, e ele mora aqui porque quem decide quando
     * chamar o avaliador e esta casca, nao o dominio.
     */
    private static final long LIMITE_FORA_DE_TURNO_MS = 30 * 60_000L;

    /**
     * As duas consultas do painel que nao sao um COUNT de tabela inteira.
     * "transicao sem visita" e o numero que a banca de E1 procura no arquivo: o
     * fato de radio que nao virou conta de ninguem.
     */
    private static final String SELECAO_TRANSICOES_AVULSAS =
            "SELECT COUNT(*) FROM transicao WHERE sessao_id IS NULL";

    private static final String SELECAO_ALERTAS_ABERTOS =
            "SELECT COUNT(*) FROM alerta WHERE resolvido_em IS NULL";

    private final EcoBanco banco;
    private final ProjetorBanco projetor;
    private final RecomposerBanco recomposer;
    private final Context contexto;
    private final BancoSessoesCobertura bancoCobertura;
    private final ObservadorBluetooth observadorBluetooth;
    private final ObservadorRedeWifi observadorRedeWifi;

    private final String linhaDaAbertura;
    private final long[] corteDeRetencao;
    private final boolean arquivoSemVisita;
    private final boolean fusoAnotadoNestaAbertura;

    private TransporteSerialUsb transporteUsb = TransporteSerialUsb.NENHUM;
    private PonteDeSinalUsb ponteUsb;

    private MotorResidencia motor;
    private AvaliadorAlerta avaliador;
    private Map<String, Long> tetosPorZona;
    private long ticks;
    private long ultimoTickEmMs;
    private RelatorioCobertura.Fonte fonteCobertura;
    private FonteClientesWifi fonteClientesWifi;
    private LeitorRedeLocal leitorRede;
    private volatile boolean escutaRedeEmVoo;
    private String estadoBluetooth = "Bluetooth ainda nao iniciado";
    private boolean bluetoothAtivo;
    // O booleano acima so diz que o servico nasceu; so este carimbo diz que ele
    // mediu alguma coisa dentro do orcamento. E a diferenca entre "ativo" e
    // "ativo em cima de um fio de amostragem que parou".
    private long ultimaAmostraBluetoothEmMs;
    private boolean leituraBluetoothDesejada;
    // A diferenca entre "ninguem escolheu ainda" e "escolheram e depois pausaram" nao
    // esta no valor da vontade (os dois sao false), e sim na chave existir no arquivo.
    private boolean escolhaFeita;
    private long pedidoDeInicioEmMs;

    private OperacaoLocal(Context contexto, EcoBanco banco, ProjetorBanco projetor, RecomposerBanco recomposer,
            String linhaDaAbertura, long[] corteDeRetencao, boolean arquivoSemVisita,
            boolean fusoAnotadoNestaAbertura, RelatorioCobertura.Fonte fonteCobertura) {
        this.contexto = contexto.getApplicationContext();
        this.bancoCobertura = new BancoSessoesCobertura(this.contexto);
        this.observadorBluetooth = new ObservadorBluetooth();
        this.observadorBluetooth.restaurarPresencas(this.bancoCobertura.presencasAbertas());
        this.observadorRedeWifi = new ObservadorRedeWifi();
        this.observadorRedeWifi.restaurarPresencas(this.bancoCobertura
                .presencasAbertas(RelatorioCobertura.Fonte.WIFI.name()));
        this.fonteClientesWifi = new FonteClientesWifiDoRegistro(
                new FonteClientesWifiDoRegistro.Registro() {
                    @Override
                    public List<SessaoCobertura> consultar(String fonte, long inicio, long fim) {
                        return bancoCobertura.consultar(fonte, inicio, fim);
                    }

                    @Override
                    public long inicioContagem(String fonte) {
                        return bancoCobertura.inicioContagem(fonte);
                    }
                });
        this.leitorRede = new LeitorRedeLocal(new EscutaAnunciosMulticast(this.contexto));
        this.banco = banco;
        this.projetor = projetor;
        this.recomposer = recomposer;
        this.linhaDaAbertura = linhaDaAbertura;
        this.corteDeRetencao = corteDeRetencao;
        this.arquivoSemVisita = arquivoSemVisita;
        this.fusoAnotadoNestaAbertura = fusoAnotadoNestaAbertura;
        this.fonteCobertura = fonteCobertura;
    }

    /**
     * Abre o arquivo, semea o que so o aparelho sabe e devolve o motor ja
     * recomposto. Chamado uma vez, no {@code onCreate} do {@link EcoAplicacao}.
     */
    public static OperacaoLocal abrir(Context contexto) {
        long agora = System.currentTimeMillis();
        EcoBanco banco = new EcoBanco(contexto.getApplicationContext());
        ProjetorBanco projetor = new ProjetorBanco(banco);
        RecomposerBanco recomposer = new RecomposerBanco(banco);

        Map<String, String> configDaAbertura = recomposer.carregarConfig();
        String fusoGravado = configDaAbertura.get(EsquemaBanco.CHAVE_FUSO_INSTALACAO);
        boolean fusoAnotadoNestaAbertura = fusoGravado == null;
        if (fusoAnotadoNestaAbertura) {
            // O fuso de instalacao e a unica coluna do arquivo que depende do
            // aparelho onde o app rodou a primeira vez, e o popularPadroes() do
            // EsquemaBanco nao a escreve: sem esta linha, dia_local e minuto_entrada
            // saem pelo fuso do celular que estiver aberto naquele momento.
            projetor.registrarFusoDeInstalacao(agora);
        } else {
            projetor.fusoDeInstalacao(recomposer.fusoDeInstalacao(configDaAbertura));
        }
        if (banco.contar("zona") == 0L) {
            projetor.registrarPolitica(recomposer.politicaDeConfig(configDaAbertura), agora);
            projetor.criarZona(ZonaConfig.padraoRecinto(ZONA_RECINTO, "Recinto"), agora);
            projetor.criarZona(ZonaConfig.padraoPonto(ZONA_CAIXA, "Caixa"), agora);
        }

        MotorResidencia motor = recomposer.motorRecomposto(agora, projetor);
        motor.restaurarModoSono(configDaAbertura.get(EsquemaBanco.CHAVE_MODO_SONO));
        RecomposerBanco.Acervo acervo = recomposer.recompor(agora);
        String linhaDaAbertura = acervo.resumo();
        long[] corte = projetor.purgarVencidas(agora);
        boolean arquivoSemVisita = banco.contar("sessao") == 0L && banco.contar("transicao") == 0L;

        OperacaoLocal operacao = new OperacaoLocal(contexto, banco, projetor, recomposer, linhaDaAbertura,
                corte, arquivoSemVisita, fusoAnotadoNestaAbertura,
                fonteConfigurada(configDaAbertura.get(EsquemaBanco.CHAVE_FONTE_COBERTURA)));
        operacao.leituraBluetoothDesejada =
                "1".equals(configDaAbertura.get(EsquemaBanco.CHAVE_LEITURA_BLUETOOTH_DESEJADA));
        // O que distingue o aparelho que ninguem mexeu do aparelho em pausa nao e o
        // valor acima (os dois dao false) e o fato de a chave existir no arquivo.
        operacao.escolhaFeita =
                configDaAbertura.containsKey(EsquemaBanco.CHAVE_LEITURA_BLUETOOTH_DESEJADA);
        operacao.motor = motor;
        operacao.avaliador = new AvaliadorAlerta(acervo.regras, agendaDe(acervo.periodos),
                LIMITE_FORA_DE_TURNO_MS);
        operacao.avaliador.restaurar(acervo.alertasAbertos);
        operacao.tetosPorZona = tetosDe(motor.zonas());
        operacao.avaliarAlertas(agora);
        return operacao;
    }

    /** O motor vivo: quem decide permanencia, emenda e cor de setor. */
    public MotorResidencia motor() {
        return motor;
    }

    public synchronized RelatorioCobertura.Fonte fonteCobertura() {
        return fonteCobertura;
    }

    public synchronized void selecionarFonteCobertura(RelatorioCobertura.Fonte fonte, long agora) {
        if (fonte == null) {
            throw new IllegalArgumentException("fonte de cobertura obrigatoria");
        }
        fonteCobertura = fonte;
        projetor.fonteCoberturaAlterada(fonte.name(), agora);
    }

    /** Injeta uma API autorizada do roteador; sem ela, o app continua usando o estado Wi-Fi local. */
    public synchronized void configurarFonteClientesWifi(FonteClientesWifi fonte) {
        fonteClientesWifi = fonte;
    }

    public EstadoWifiLocal estadoWifiLocal() {
        return EstadoWifiLocal.consultar(contexto);
    }

    /**
     * A porta do banco deste processo, para quem precisa gravar sem abrir um segundo
     * abridor do mesmo arquivo. Quem pede entrega ao projector da sua superficie -- a
     * janela de radio e o caso de hoje -- e nao escreve SQL solto por ai.
     */
    public Executor portaDoBanco() {
        return banco;
    }

    /**
     * O que o arquivo guarda de calibragem, cru, para a tela montar as linhas.
     *
     * Devolve o config inteiro e nao so as nove chaves porque quem recorta a lista sao as
     * duas bases puras ({@code CalibragemDosRadios} e {@code PerfilDeSinalUsb}), e elas ja
     * ignoram o que nao e delas. Um recorte aqui seria uma segunda lista de chaves para
     * manter igual em dois lugares.
     */
    public synchronized Map<String, String> calibragemDoDisco() {
        return recomposer.carregarConfig();
    }

    /**
     * Grava a calibragem que a loja escreveu. Devolve as linhas de recusa, e nao grava
     * metade: a camada de dados decide o tudo-ou-nada, e a tela mostra o que voltou.
     */
    public synchronized List<String> gravarCalibragem(Map<String, String> pedidos) {
        return projetor.gravarCalibragem(pedidos, System.currentTimeMillis());
    }

    // ------------------------------------------------------------------ os perfis por fonte

    /**
     * Os quatro perfis como o disco os tem agora.
     *
     * Le o config uma vez so e reparte: o recorte de qual chave e de qual fonte pertence ao dominio
     * ({@link PerfilDeCalibragem}), e uma segunda lista aqui envelheceria no dia que a casa acrescentar um
     * numero.
     */
    public synchronized Map<FonteDeCalibragem, PerfilDeCalibragem> perfisDoDisco() {
        return PerfilDeCalibragem.todos(calibragemDoDisco());
    }

    /**
     * Grava os numeros que a loja escreveu num perfil. Devolve as recusas e nao grava metade: a faixa do
     * numero e a ordem com os vizinhos sao conferidos juntos, na camada de dados.
     */
    public synchronized List<String> gravarPerfis(Map<String, String> pedidos) {
        List<String> recusas = projetor.gravarPerfis(calibragemDoDisco(), pedidos, System.currentTimeMillis());
        if (recusas.isEmpty()) {
            ponteUsb = null;
        }
        return recusas;
    }

    /**
     * Volta uma fonte ao padrao da casa apagando o que ela gravou -- e so ela.
     *
     * Visita, sessao e alerta ficam onde estao: restaurar limiar nao e apagar a historia da loja.
     *
     * @return quantas ordens de apagamento sairam: uma por chave do perfil e da foto daquela fonte, existisse
     *         a linha no disco ou nao
     */
    public synchronized int restaurarPadraoDaFonte(FonteDeCalibragem fonte) {
        int limpas = projetor.restaurarPadraoDaFonte(fonte);
        ponteUsb = null;
        return limpas;
    }

    /**
     * Abre uma sondagem de ruido ambiente na fonte pedida, com o perfil e o relogio de quem chama.
     *
     * O relogio entra por parametro de proposito: a janela de trinta segundos e o que a loja vive, e o que a
     * bancada reproduz sem esperar de verdade.
     */
    public synchronized SondaDeRuidoAmbiente.Abertura abrirSondagem(FonteDeCalibragem fonte, Relogio relogio) {
        return SondaDeRuidoAmbiente.abrir(fonte, PerfilDeCalibragem.deChaves(fonte, calibragemDoDisco()), relogio);
    }

    /** Guarda a foto de uma sugestao para a loja decidir depois. Recusa nao tem foto: nada e escrito. */
    public synchronized List<String> gravarSondagem(SugestaoDePerfil sugestao, long instanteMs) {
        if (sugestao == null || !sugestao.utilizavel()) {
            return Collections.singletonList(sugestao == null ? "nenhuma sugestao para guardar"
                    : sugestao.motivo());
        }
        return projetor.gravarSondagem(sugestao.paraChavesDeSondagem(instanteMs), instanteMs);
    }

    /**
     * Os numeros que a foto da sondagem guarda, ja traduzidos para chave de perfil e ja conferidos contra o
     * disco de hoje. Lista vazia significa que nao ha foto, ou que a loja mudou algum vizinho desde entao.
     */
    public synchronized Map<String, String> sugestaoGuardada(FonteDeCalibragem fonte) {
        return PerfilDeCalibragem.pedidosDaSondagem(calibragemDoDisco(), fonte);
    }

    /** Aceita a sugestao guardada: mesmo caminho, mesma cerca, do numero digitado na tela. */
    public synchronized List<String> aplicarSugestaoGuardada(FonteDeCalibragem fonte) {
        Map<String, String> pedidos = sugestaoGuardada(fonte);
        if (pedidos.isEmpty()) {
            return Collections.singletonList("nao ha sugestao guardada para " + fonte.nomeDeLoja());
        }
        List<String> recusas = projetor.gravarPerfis(calibragemDoDisco(), pedidos, System.currentTimeMillis());
        if (recusas.isEmpty()) {
            ponteUsb = null;
        }
        return recusas;
    }

    /** Descarta a foto da sondagem. O numero vigente da fonte nao e tocado. */
    public synchronized int descartarSondagem(FonteDeCalibragem fonte) {
        return projetor.descartarSondagem(fonte);
    }

    /**
     * A ponte do USB-C, montada sobre o transporte configurado.
     *
     * Sem adaptador no aparelho ainda, a ponte vem sobre {@link TransporteSerialUsb#NENHUM}: ela responde
     * "este aparelho nao expoe porta serial" em vez de estourar, e a tela mostra a frase. Trocar por um
     * transporte de verdade e uma linha de {@link #configurarTransporteUsb}, sem tocar na ponte.
     */
    public synchronized PonteDeSinalUsb ponteUsb() {
        if (ponteUsb == null) {
            ponteUsb = PonteDeSinalUsb.montar(transporteUsb,
                    PerfilDeCalibragem.deChaves(FonteDeCalibragem.USB_SERIAL, calibragemDoDisco()),
                    new Relogio.DoSistema());
        }
        return ponteUsb;
    }

    /** Troca o cano serial da ponte (adaptador do aparelho, ou simulacao de bancada). */
    public synchronized void configurarTransporteUsb(TransporteSerialUsb transporte) {
        if (transporte == null) {
            throw new IllegalArgumentException("o transporte serial e obrigatorio");
        }
        transporteUsb = transporte;
        ponteUsb = null;
    }

    /** Troca a escuta do segmento local por outra (bancada, ou adaptador do roteador). */
    public synchronized void configurarLeitorRede(LeitorRedeLocal leitor) {
        if (leitor == null) {
            throw new IllegalArgumentException("o leitor de rede local e obrigatorio");
        }
        leitorRede = leitor;
    }

    /**
     * A batida do turno pergunta se e a hora de ouvir a rede. Devolve em
     * milissegundos, sempre: quem espera o fim da janela e o fio "eco-rede", nunca o
     * relogio da tela -- do mesmo jeito que a conferencia do canal faz.
     *
     * So escuta com a fonte de rede selecionada. Com o Bluetooth de volta na frente,
     * a escuta para sozinha, e as sessoes ja gravadas continuam no banco: a loja nao
     * perde o que contou porque mudou de fonte.
     */
    public synchronized void baterLeituraRede(long agora) {
        if (fonteCobertura != RelatorioCobertura.Fonte.WIFI || escutaRedeEmVoo) {
            return;
        }
        escutaRedeEmVoo = true;
        final LeitorRedeLocal leitor = leitorRede;
        final long inicioDaJanela = agora;
        Thread fio = new Thread(new Runnable() {
            @Override
            public void run() {
                escutarRedeLocal(leitor, inicioDaJanela);
            }
        }, "eco-rede");
        boolean fioLigado = false;
        try {
            fio.setDaemon(true);
            fio.start();
            fioLigado = true;
        } finally {
            // O fio que nao liga devolve a bandeira: sem isto a tela fica travada em
            // "escutando" para sempre depois de uma recusa do sistema, porque quem
            // desliga a bandeira e o proprio fio que nunca chegou a rodar.
            if (!fioLigado) {
                escutaRedeEmVoo = false;
            }
        }
    }

    /** Roda no fio da escuta: ouve a janela e so entao grava a amostra no ciclo. */
    private void escutarRedeLocal(LeitorRedeLocal leitor, long inicioDaJanela) {
        try {
            LeitorRedeLocal.Resultado amostra = leitor.varrer();
            if (!amostra.escutou()) {
                return;
            }
            long fimDaJanela = Math.max(inicioDaJanela, System.currentTimeMillis());
            registrarEstacoesWifi(amostra.aparelhos(), fimDaJanela);
        } finally {
            escutaRedeEmVoo = false;
        }
    }

    /** O que a escuta de rede viu por ultimo, ou por que nao viu. Nada de endereco aqui. */
    public String estadoLeituraRede() {
        return leitorRede.estadoParaExibir();
    }

    /** true quando a ultima janela de escuta aconteceu; e o sinal da tela, nao o texto dela. */
    public boolean escutaRedeAtiva() {
        return leitorRede.escutaAtiva();
    }

    /** O identificador bruto nao e gravado; somente seu hash temporario da sessao aberta e persistido. */
    public synchronized void observarBluetooth(String identificadorEfemero, long instante) {
        if (fonteCobertura == RelatorioCobertura.Fonte.BLUETOOTH) {
            if (observadorBluetooth.observar(identificadorEfemero, instante)) {
                bancoCobertura.sincronizarBluetooth(observadorBluetooth.sessoesEncerradasPendentes(),
                        observadorBluetooth.exportarPresencas());
                observadorBluetooth.confirmarEncerradas(
                        observadorBluetooth.sessoesEncerradasPendentes().size());
            }
            carimbarProvaDeVida(instante);
        }
    }

    public synchronized void amostrarBluetooth(long instante) {
        if (fonteCobertura != RelatorioCobertura.Fonte.BLUETOOTH) {
            return;
        }
        ObservadorBluetooth.Amostra amostra = observadorBluetooth.amostrar(instante);
        persistirEstadoBluetooth(amostra);
        projetor.registrarAmostraCobertura(AMOSTRA_BLUETOOTH, amostra.instante,
                amostra.dispositivosPresentes, amostra.novasPassagens);
        carimbarProvaDeVida(instante);
    }

    /**
     * Guarda a hora da ultima medida viva do Bluetooth: um sinal ouvido ou uma
     * amostra gravada. A loja vazia a tres da manha continua medindo, entao a batida
     * da amostragem vale como vida e nao apenas a passagem de alguem.
     */
    private void carimbarProvaDeVida(long instante) {
        if (instante > ultimaAmostraBluetoothEmMs) {
            ultimaAmostraBluetoothEmMs = instante;
        }
    }

    private void persistirEstadoBluetooth(ObservadorBluetooth.Amostra amostra) {
        bancoCobertura.sincronizarBluetooth(amostra.sessoesEncerradas,
                observadorBluetooth.exportarPresencas());
        observadorBluetooth.confirmarEncerradas(amostra.sessoesEncerradas.size());
    }

    /** Persiste estado aberto no ciclo de vida sem inventar uma saida. */
    public synchronized void interromperObservacaoBluetooth() {
        ObservadorBluetooth.Amostra amostra = observadorBluetooth.amostrar(System.currentTimeMillis());
        persistirEstadoBluetooth(amostra);
    }

    /**
     * Varredura autorizada do equipamento de rede: presenca, fluxo e permanencia com
     * deduplicacao por janela de silencio. So conta com a fonte de rede selecionada,
     * para a leitura nao seguir gravando sessoes de uma fonte que o operador deixou de lado.
     *
     * A contagem que a propria janela mediu vai para o arquivo junto com as sessoes.
     * Ela era calculada e jogada fora, e o relatorio da rede vivia de reconstrucao a
     * partir dos instantes de inicio de sessao -- uma amostra por visita, nao uma por
     * escuta. Aqui entra so agregado, igual ao Bluetooth: nem endereco nem identidade.
     */
    public synchronized void registrarEstacoesWifi(List<String> estacoes, long instante) {
        if (fonteCobertura != RelatorioCobertura.Fonte.WIFI) {
            return;
        }
        ObservadorRedeWifi.Amostra amostra = observadorRedeWifi.varrer(estacoes, instante);
        bancoCobertura.sincronizarSessoes(RelatorioCobertura.Fonte.WIFI.name(),
                amostra.sessoesEncerradas, observadorRedeWifi.exportarPresencas());
        observadorRedeWifi.confirmarEncerradas(amostra.sessoesEncerradas.size());
        projetor.registrarAmostraCobertura(AMOSTRA_WIFI, amostra.amostra.instante,
                amostra.amostra.estacoesVistas, amostra.amostra.novasPassagens);
    }

    public synchronized RelatorioCobertura.Resultado relatorioSessoesCobertura(
            RelatorioCobertura.Fonte fonte, RelatorioCobertura.Periodo periodo, long referencia) {
        long inicio = bancoCobertura.inicioContagem(fonte.name());
        long[] intervalo = RelatorioCobertura.intervalo(periodo, referencia, projetor.fusoAtual());
        List<SessaoCobertura> sessoes =
                bancoCobertura.consultar(fonte.name(), Math.max(inicio, intervalo[0]), intervalo[1]);
        if (fonte == RelatorioCobertura.Fonte.BLUETOOTH) {
            sessoes.addAll(observadorBluetooth.sessoesParaRelatorio(referencia));
        } else if (fonte == RelatorioCobertura.Fonte.WIFI) {
            sessoes.addAll(observadorRedeWifi.sessoesParaRelatorio(referencia));
        }
        return RelatorioCobertura.sessoesCobertura(
                sessoes, fonte, periodo, referencia, projetor.fusoAtual(), inicio);
    }

    /**
     * Recomeca a contagem de UMA fonte do zero. O que ja foi gravado no banco permanece:
     * o gesto move so o marco de comecar a contar, entao o historico continua valendo e a
     * outra fonte nem fica sabendo do pedido.
     */
    public synchronized void zerarContagem(RelatorioCobertura.Fonte fonte, long instante) {
        bancoCobertura.zerar(fonte.name(), instante);
    }

    public synchronized boolean restaurarContagem(RelatorioCobertura.Fonte fonte) {
        return bancoCobertura.restaurar(fonte.name());
    }

    public static final class ContagemAcumulada {
        public final int sessoes;
        public final long inicio;

        private ContagemAcumulada(int sessoes, long inicio) {
            this.sessoes = sessoes;
            this.inicio = inicio;
        }
    }

    public synchronized ContagemAcumulada contagemAcumulada(RelatorioCobertura.Fonte fonte, long agora) {
        long inicio = bancoCobertura.inicioContagem(fonte.name());
        List<SessaoCobertura> sessoes =
                bancoCobertura.consultar(fonte.name(), inicio, agora);
        if (fonte == RelatorioCobertura.Fonte.BLUETOOTH) {
            sessoes.addAll(observadorBluetooth.sessoesParaRelatorio(agora));
        } else if (fonte == RelatorioCobertura.Fonte.WIFI) {
            sessoes.addAll(observadorRedeWifi.sessoesParaRelatorio(agora));
        }
        int contagem = 0;
        long primeiroInstante = inicio > 0L ? inicio : -1L;
        for (SessaoCobertura sessao : sessoes) {
            if (sessao.valida && sessao.entrada <= agora && inicio == 0L
                    && (primeiroInstante < 0L || sessao.entrada < primeiroInstante)) {
                primeiroInstante = sessao.entrada;
            }
            if (sessao.valida && Math.min(sessao.saida, agora) > Math.max(sessao.entrada, inicio)) {
                contagem++;
            }
        }
        return new ContagemAcumulada(contagem, primeiroInstante);
    }

    public synchronized void informarEstadoBluetooth(String estado) {
        if (estado == null || estado.trim().isEmpty()) {
            throw new IllegalArgumentException("estado Bluetooth obrigatorio");
        }
        estadoBluetooth = estado.trim();
    }

    public synchronized String estadoBluetooth() {
        return estadoBluetooth;
    }

    public synchronized void marcarBluetoothAtivo(boolean ativo) {
        bluetoothAtivo = ativo;
        if (ativo) {
            // O motor de pe ainda nao mediu nada: sem este carimbo a primeira batida
            // (que so chega depois do intervalo de amostragem) leria como "sem vida"
            // e a tela acusaria travamento num servico recem-nascido.
            ultimaAmostraBluetoothEmMs = System.currentTimeMillis();
        }
    }

    public synchronized boolean bluetoothAtivo() {
        return bluetoothAtivo;
    }

    /**
     * A prova de vida do Bluetooth para a pilula do painel: o motor mediu alguma
     * coisa dentro do orcamento da casa, nao "o objeto disse que comecou". Quem
     * chama e o plugin que monta o dashboard, e o orcamento mora no dominio para
     * que a cartilha possa provar o numero sem aparelho.
     */
    public synchronized boolean provaDeVidaBluetooth(long agora) {
        return EstadoDaLeitura.provaDeVida(agora, ultimaAmostraBluetoothEmMs);
    }

    /**
     * O adaptador Bluetooth existe e esta ligado. Fato do aparelho, lido em um
     * lugar so porque tres quem decide precisa dele: a politica que religa na
     * abertura, o estado que a tela mostra e o servico que confere antes de
     * coletar. Cada um com a sua copia e o comando diz "ligar" enquanto o
     * diagnostico diz "radio desligado".
     */
    public boolean radioBluetoothLigado() {
        Object servico = contexto.getSystemService(Context.BLUETOOTH_SERVICE);
        if (!(servico instanceof BluetoothManager)) {
            return false;
        }
        try {
            BluetoothAdapter adaptador = ((BluetoothManager) servico).getAdapter();
            return adaptador != null && adaptador.isEnabled();
        } catch (SecurityException e) {
            // Mesma defesa que o servico ja faz ao consultar o adaptador: sem
            // permissao, dizer "desligado" segura o inicio em vez de lancar na tela.
            return false;
        }
    }

    /** A vontade do operador, que sobrevive ao processo: voltar a ligar quando o app reabrir. */
    public synchronized boolean leituraBluetoothDesejada() {
        return leituraBluetoothDesejada;
    }

    /**
     * Grava a vontade junto do resto da configuracao. Pausar e escolha do
     * operador e fica gravado; encerramento pelo Android nao passa por aqui,
     * entao a vontade continua ligada e a leitura retoma na proxima abertura
     * quando as permissoes estiverem de pe.
     */
    public synchronized void marcarLeituraBluetoothDesejada(boolean desejada, long agora) {
        leituraBluetoothDesejada = desejada;
        escolhaFeita = true;
        projetor.leituraBluetoothAlterada(desejada, agora);
    }

    /** Quantas batidas do relogio do turno este processo ja deu. */
    public long ticks() {
        return ticks;
    }

    /** Instante da ultima batida, ou 0 se o relogio ainda nao andou. */
    public long ultimoTickEmMs() {
        return ultimoTickEmMs;
    }

    /** Se alguem ja escolheu ler por Bluetooth: sem escolha, a tela nao diz "pausado". */
    public synchronized boolean escolhaFeita() {
        return escolhaFeita;
    }

    /** Anota que o pedido de inicio saiu e espera o Android confirmar o servico. */
    public synchronized void marcarPedidoDeInicioBluetooth(long agora) {
        pedidoDeInicioEmMs = agora;
    }

    /** O pedido de inicio ainda esta dentro da espera curta, ou ja perdeu a validade. */
    public synchronized boolean aguardandoConfirmacaoDeInicio(long agora) {
        return EstadoDaLeitura.aindaAguardando(agora, pedidoDeInicioEmMs);
    }

    /** A janela de escuta da rede esta aberta agora? O fio que a fecha nao passa pela tela. */
    public boolean escutaDeRedeEmVoo() {
        return escutaRedeEmVoo;
    }

    /** Alguma janela de escuta de rede foi tentada desde a abertura do arquivo? */
    public boolean algumaJanelaDeRedeExecutada() {
        return leitorRede.algumaJanelaExecutada();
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
     *
     * Etiqueta que a casa nao cadastrou e recusada ANTES de mexer no motor, e
     * isso e o que faz o fluxo do caixa fechar. Medido na tela, com a correcao
     * antiga: apertar ENTRADA numa etiqueta sem cadastro devolvia a recusa certa,
     * mas o {@code marcarEntradaManual} de dominio ja tinha virado o rastreador da
     * tag para "presente" e escrito uma transicao sem visita; o operador entao
     * apertava CADASTRAR (que e o remedio indicado na frase) e ENTRADA de novo, e
     * a segunda tecla devolvia "NENHUMA (ja estava registrado como presente)" com
     * {@code sessao} zerada -- a visita nunca abria. O dominio continua como a
     * bancada prova (cenario L): e o radio que ouve uma tag fora do catalogo, a
     * decisao fica como leitura avulsa. O que a tela nao pode e transformar um
     * dedo errado em fato de radio.
     *
     * Quando mesmo assim nenhuma visita abre, a linha diz o motivo em vez de so o
     * tipo da transicao, e o caminho de volta e CADASTRAR.
     *
     * Zona vazia tambem e recusa aqui, e nao no {@code exigeZona} do motor, por uma
     * questao de leitura: a tela tem um seletor que vale "todas as zonas" para o
     * retrato, e essa escolha de visualizacao chega vazia. Devolver
     * "zona nao cadastrada: " com o nome em branco jogaria no caixa uma frase de
     * programador; a frase abaixo diz o que apertar.
     */
    public String marcarEntrada(String codigoTag, String codigoZona, long agora) {
        if (motor.estaDormindo()) {
            return "recusa: a operacao esta dormindo; aperte ACORDAR antes de continuar";
        }
        String tag = normalizar(codigoTag);
        if (tag.length() == 0) {
            return "recusa: digite o codigo da etiqueta antes de marcar entrada";
        }
        String zona = normalizar(codigoZona);
        if (zona.length() == 0) {
            return "recusa: escolha a zona do recinto antes de marcar entrada";
        }
        if (motor.catalogo().buscarAtiva(tag) == null) {
            return "ENTRADA " + tag + " em " + zona + " -> nada gravado | " + porqueSemVisita(tag, zona);
        }
        try {
            Transicao t = motor.marcarEntradaManual(tag, zona, agora);
            avaliarAlertas(agora);
            Sessao s = motor.sessaoDaTag(tag);
            String linha = "ENTRADA " + tag + " em " + zona + " -> " + t.tipo() + " (" + t.motivo() + ")";
            return s != null ? linha + linhaDaSessao(s, agora) : linha + " | " + porqueSemVisita(tag, zona);
        } catch (IllegalArgumentException e) {
            return "recusa: " + e.getMessage();
        }
    }

    /**
     * Cadastro de etiqueta: o codigo que o caixa ve na unidade vira linha na tabela
     * {@code tag} e registro no catalogo do motor, nesta ordem -- o arquivo
     * primeiro, porque um catalogo que o disco nao conhece e memoria de app que
     * o arquivo nao sabe.
     *
     * Este e o degrau que faltava entre apertar ENTRADA e ter uma visita. Com o
     * catalogo obrigatorio (o padrao da casa), uma etiqueta desconhecida escreve
     * a transicao e para na leitura avulsa, com {@code sessao_id} nulo e nenhuma
     * linha em {@code sessao}. Aqui a etiqueta passa a ser conhecida antes da
     * proxima tecla, e a entrada seguinte vira visita de verdade.
     *
     * A casca cadastra como {@code MESA} com o proprio codigo de etiqueta como
     * objeto quando a loja nao digita outro: o seletor de unidade (MESA, COMANDA,
     * CARTAO, OBJETO) e da onda 5, junto com a tela de cadastro.
     */
    public String cadastrarEtiqueta(String codigoTag, String codigoObjeto, String rotulo, long agora) {
        if (motor.estaDormindo()) {
            return "recusa: a operacao esta dormindo; aperte ACORDAR antes de continuar";
        }
        String tag = normalizar(codigoTag);
        if (tag.length() == 0) {
            return "recusa: digite o codigo da etiqueta antes de cadastrar";
        }
        String objeto = normalizar(codigoObjeto);
        if (objeto.length() == 0) {
            objeto = tag;
        }
        String nome = rotulo == null ? tag : rotulo.trim();
        if (nome.length() == 0) {
            nome = tag;
        }
        boolean jaEstava = projetor.registrarTag(tag, UnidadeSessao.MESA, objeto, nome, agora);
        motor.catalogo().registrar(tag, UnidadeSessao.MESA, objeto, nome);
        return "CADASTRO " + tag + " como " + UnidadeSessao.MESA.rotulo() + " " + nome
                + " (objeto " + objeto + ")" + (jaEstava ? " - linha ja existia, atualizada" : " - linha nova")
                + " | catalogo do motor: " + motor.catalogo().tamanho() + " etiqueta(s)";
    }

    /** Saida marcada pelo caixa. Tag sem sessao aberta devolve linha, nao erro. */
    public String marcarSaida(String codigoTag, long agora) {
        if (motor.estaDormindo()) {
            return "recusa: a operacao esta dormindo; aperte ACORDAR antes de continuar";
        }
        String tag = normalizar(codigoTag);
        if (tag.length() == 0) {
            return "recusa: digite o codigo da etiqueta antes de marcar saida";
        }
        Transicao t = motor.marcarSaidaManual(tag, agora);
        // A saida apertada encerra o aviso da visita na hora, nao trinta segundos
        // depois: quem resolve o alerta e a passada, e a passada so roda no relogio.
        avaliarAlertas(agora);
        return "SAIDA " + tag + " -> " + t.tipo() + " (" + t.motivo() + ")";
    }

    /**
     * Relogio do turno: fecha sessoes acima do teto, amostra o inventario,
     * avisa o projetor e passa as regras de alerta. Devolve quantas transicoes o
     * tempo produziu.
     */
    public int inspecionarTempo(long agora) {
        List<Transicao> feitas = motor.inspecionarTempo(agora);
        avaliarAlertas(agora);
        ticks++;
        ultimoTickEmMs = agora;
        return feitas.size();
    }

    /**
     * Uma passada do avaliador sobre a casa inteira e o que o projetor anota.
     *
     * Casa inteira, e nao zona por zona, e uma exigencia do dominio:
     * {@code AvaliadorAlerta.fecharAlertasOrfaos} encerra, em cada chamada, todo
     * alerta cujo alvo nao apareceu na lista daquela chamada -- avaliar uma zona
     * de cada vez faria o inventario do caixa fechar o aviso da outra zona. Uma
     * passada por chamada tambem e o que impede o loop: o avaliador so le o
     * motor, e o projetor so escreve linha nova se ainda nao ha alerta aberto
     * para a mesma regra e o mesmo alvo.
     *
     * Devolve quantos avisos esta passada abriu; os que ela encerrou vao para o
     * arquivo com {@code resolvido_em} preenchido e ficam fora da contagem.
     */
    public int avaliarAlertas(long agora) {
        AvaliadorAlerta.Resultado resultado = avaliador.avaliar(motor.inventarioAtual(agora, null), agora,
                tetosPorZona, motor.pausasAlertas(agora), motor.pausasDesdeUltimoSinal(agora));
        projetor.registrarAlertas(resultado, agora);
        return resultado.disparados.size();
    }

    public String dormir(long agora) {
        if (!motor.dormir(agora)) {
            return "a operacao ja esta dormindo";
        }
        avaliarAlertas(agora);
        return "MODO DORMINDO: visitas mantidas e alertas por tempo pausados";
    }

    public String acordar(long agora) {
        if (!motor.acordar(agora)) {
            return "a operacao ja esta ativa";
        }
        List<Transicao> transicoes = motor.inspecionarTempo(agora);
        int alertas = avaliarAlertas(agora);
        return "MODO ACORDADO: " + transicoes.size() + " transicao(oes) retomada(s), "
                + alertas + " novo(s) alerta(s)";
    }

    public boolean estaDormindo() {
        return motor.estaDormindo();
    }

    public TimeZone fusoAtual() {
        return projetor.fusoAtual();
    }

    /**
     * Religao o motor a partir do arquivo. O botao RELER O ARQUIVO da tela e o
     * unico chamador: depois de apertar ENTRADA, fechar o app nem precisa -- o
     * motor novo nasce so com o que esta no disco, e o que a tela mostra passa a
     * ser a prova de que a escrita chegou ao arquivo.
     */
    public void recomporDoArquivo(long agora) {
        if (motor.estaDormindo()) {
            throw new IllegalStateException("operacao em modo dormir; acorde antes de reler o arquivo");
        }
        motor = recomposer.motorRecomposto(agora, projetor);
        motor.restaurarModoSono(recomposer.carregarConfig().get(EsquemaBanco.CHAVE_MODO_SONO));
    }

    // ------------------------------------------------------------------ o que a tela mostra

    public PainelDeGestao painelDeGestao(String zonaFiltro, long agora) {
        String zona = normalizar(zonaFiltro);
        String filtro = zona.length() == 0 ? PainelDeGestao.TODAS_AS_ZONAS : zona;
        Calendar inicio = Calendar.getInstance(projetor.fusoAtual());
        inicio.setTimeInMillis(agora);
        inicio.set(Calendar.HOUR_OF_DAY, 0);
        inicio.set(Calendar.MINUTE, 0);
        inicio.set(Calendar.SECOND, 0);
        inicio.set(Calendar.MILLISECOND, 0);
        List<Sessao> visitas = recomposer.visitasDoIntervalo(inicio.getTimeInMillis(), agora, filtro, agora);
        Set<String> alvosComAlerta = new HashSet<String>();
        List<Executor.Fila> alvos = banco.consultar("SELECT DISTINCT identificador_alvo FROM alerta");
        for (Executor.Fila alvo : alvos) {
            alvosComAlerta.add(alvo.texto(0));
        }
        return PainelDeGestao.montar(visitas, motor.catalogo(), motor.zonas(),
                recomposer.carregarAlertasAbertos(), alvosComAlerta, filtro, projetor.fusoAtual(), agora,
                banco.primeiroLongo(SELECAO_TRANSICOES_AVULSAS, 0L), motor.contadorDivergencias(),
                motor.estaDormindo());
    }

    /** Relatorio de passagens Bluetooth dentro do dia, semana ou mes local. */
    public RelatorioCobertura.Resultado relatorioBluetooth(RelatorioCobertura.Periodo periodo,
            String zonaFiltro, long referencia) {
        long[] intervalo = RelatorioCobertura.intervalo(periodo, referencia, projetor.fusoAtual());
        List<RelatorioCobertura.AmostraBluetooth> amostras = amostrasBluetooth(intervalo);
        if (!amostras.isEmpty()) {
            return RelatorioCobertura.bluetoothObservado(amostras, periodo, referencia,
                    projetor.fusoAtual(), observadorBluetooth.janelaSemSinalMs(),
                    bancoCobertura.inicioContagem(RelatorioCobertura.Fonte.BLUETOOTH.name()));
        }

        String zona = normalizar(zonaFiltro);
        String filtro = zona.length() == 0 ? PainelDeGestao.TODAS_AS_ZONAS : zona;
        List<Sessao> visitas = recomposer.visitasDoIntervalo(intervalo[0], intervalo[1] - 1L,
                filtro, referencia);
        String where = " WHERE s.entrada_em >= " + intervalo[0] + " AND s.entrada_em < " + intervalo[1]
                + " AND s.estado <> 'INVALIDA'";
        if (filtro != null) {
            where += " AND s.codigo_zona = " + EsquemaBanco.texto(filtro);
        }
        List<Executor.Fila> origens = banco.consultar("SELECT s.id_local,"
                + " (SELECT t.tecnologia FROM transicao t WHERE t.sessao_id = s.id ORDER BY t.id LIMIT 1)"
                + " FROM sessao s" + where);
        Map<String, Tecnologia> tecnologiaPorSessao = new HashMap<String, Tecnologia>();
        for (Executor.Fila origem : origens) {
            if (!origem.nulo(1)) {
                tecnologiaPorSessao.put(origem.texto(0), Tecnologia.valueOf(origem.texto(1)));
            }
        }
        return RelatorioCobertura.bluetooth(visitas, tecnologiaPorSessao, periodo, referencia,
                projetor.fusoAtual());
    }

    /** A cobertura automatica nao usa sessoes antigas de etiquetas como substituto. */
    public RelatorioCobertura.Resultado relatorioBluetoothObservado(
            RelatorioCobertura.Periodo periodo, long referencia) {
        long[] intervalo = RelatorioCobertura.intervalo(periodo, referencia, projetor.fusoAtual());
        return RelatorioCobertura.bluetoothObservado(amostrasBluetooth(intervalo), periodo,
                referencia, projetor.fusoAtual(), observadorBluetooth.janelaSemSinalMs(),
                bancoCobertura.inicioContagem(RelatorioCobertura.Fonte.BLUETOOTH.name()));
    }

    private List<RelatorioCobertura.AmostraBluetooth> amostrasBluetooth(long[] intervalo) {
        List<Executor.Fila> amostrasRadio = banco.consultar("SELECT instante, em_curso, pendentes"
                + " FROM inventario_amostra WHERE codigo_zona = "
                + EsquemaBanco.texto(AMOSTRA_BLUETOOTH) + " AND instante >= "
                + Math.max(0L, intervalo[0] - ObservadorBluetooth.JANELA_SEM_SINAL_MS)
                + " AND instante <= " + intervalo[1] + " ORDER BY instante");
        List<RelatorioCobertura.AmostraBluetooth> amostras =
                new ArrayList<RelatorioCobertura.AmostraBluetooth>();
        for (Executor.Fila linha : amostrasRadio) {
            amostras.add(new RelatorioCobertura.AmostraBluetooth(
                    linha.longo(0), linha.inteiro(1), linha.inteiro(2)));
        }
        return amostras;
    }

    /**
     * O relatorio da rede local le primeiro a medida que a propria escuta gravou
     * ({@link #AMOSTRA_WIFI}), uma amostra por janela de escuta. O caminho derivado
     * dos inicios de sessao so desce quando o arquivo ainda nao tem medida nenhuma
     * neste periodo -- e era exatamente o contrario antes: a medida existia na
     * varredura, era jogada fora, e o painel vivia de reconstrucao.
     *
     * Os dois caminhos devolvem amostra agregada; nenhum dos dois traz identidade de
     * aparelho, e a marca no arquivo separa a rede do Bluetooth.
     */
    public RelatorioCobertura.Resultado relatorioWifi(RelatorioCobertura.Periodo periodo,
            long referencia) throws IOException {
        long[] intervalo = RelatorioCobertura.intervalo(periodo, referencia, projetor.fusoAtual());
        long orcamento = observadorRedeWifi.janelaSemSinalMs();
        long marco = bancoCobertura.inicioContagem(RelatorioCobertura.Fonte.WIFI.name());
        List<RelatorioCobertura.AmostraWifi> medidas = amostrasWifiMedidas(intervalo);
        if (!medidas.isEmpty()) {
            return RelatorioCobertura.wifi(medidas, periodo, referencia, projetor.fusoAtual(),
                    orcamento, marco);
        }
        FonteClientesWifi fonte;
        synchronized (this) {
            fonte = fonteClientesWifi;
        }
        if (fonte == null) {
            return RelatorioCobertura.wifi(new ArrayList<RelatorioCobertura.AmostraWifi>(),
                    periodo, referencia, projetor.fusoAtual(), orcamento, marco);
        }
        List<RelatorioCobertura.AmostraWifi> amostras = fonte.consultarAmostras(intervalo[0], intervalo[1]);
        return RelatorioCobertura.wifi(amostras, periodo, referencia, projetor.fusoAtual(),
                orcamento, marco);
    }

    /**
     * A medida gravada pela escuta da rede local, com a mesma volta de uma janela de
     * silencio para o relatorio creditar a area que comecou antes do periodo. A leitura
     * e identica a do Bluetooth ({@link #amostrasBluetooth}): quem corta o que o
     * operador zerou e o dominio, nas duas fontes, e nao esta consulta.
     */
    private List<RelatorioCobertura.AmostraWifi> amostrasWifiMedidas(long[] intervalo) {
        List<Executor.Fila> linhas = banco.consultar("SELECT instante, em_curso, pendentes"
                + " FROM inventario_amostra WHERE codigo_zona = "
                + EsquemaBanco.texto(AMOSTRA_WIFI) + " AND instante >= "
                + Math.max(0L, intervalo[0] - ObservadorRedeWifi.JANELA_SEM_SINAL_MS)
                + " AND instante <= " + intervalo[1] + " ORDER BY instante");
        List<RelatorioCobertura.AmostraWifi> amostras =
                new ArrayList<RelatorioCobertura.AmostraWifi>();
        for (Executor.Fila linha : linhas) {
            amostras.add(new RelatorioCobertura.AmostraWifi(
                    linha.longo(0), linha.inteiro(1), linha.inteiro(2)));
        }
        return amostras;
    }

    /** As zonas do arquivo, para o seletor da tela montar "Todas" + cada uma delas. */
    public List<ZonaConfig> zonasParaSelecao() {
        return motor.zonas();
    }

    /** A etiqueta do registro sem visita mais recente, mesmo se anterior a hoje. */
    public String etiquetaAvulsaSugerida() {
        return banco.primeiroTexto("SELECT codigo_tag FROM transicao WHERE sessao_id IS NULL"
                + " ORDER BY instante_decisao DESC LIMIT 1");
    }

    /**
     * O painel em texto: o que o arquivo disse na abertura, o que o motor tem
     * aberto agora e os contadores que a banca precisa ver sem ligar adb.
     */
    public String painel(long agora) {
        StringBuilder sb = new StringBuilder();
        sb.append("arquivo ").append(EcoBanco.ARQUIVO).append(" (esquema v")
                .append(EcoBanco.VERSAO).append(")")
                .append(arquivoSemVisita ? " - casinha semeada agora" : " - ja existia").append('\n');
        String falhaDeSubida = EcoBanco.falhaDeSubida();
        if (falhaDeSubida != null) {
            sb.append("subida do esquema: ").append(falhaDeSubida).append('\n');
        }
        sb.append("na abertura: ").append(linhaDaAbertura).append('\n');
        sb.append("fuso de instalacao: ").append(projetor.fusoAtual().getID())
                .append(fusoAnotadoNestaAbertura ? " (anotado nesta abertura)"
                        : " (ja estava no arquivo)").append('\n');
        sb.append("retencao: leituras cortadas=").append(corteDeRetencao[0])
                .append(" amostras cortadas=").append(corteDeRetencao[1])
                .append(" janelas cortadas=").append(corteDeRetencao[4]).append('\n');

        sb.append("abertas do motor: ").append(motor.abertas().size());
        sb.append(" | modo: ").append(motor.estaDormindo() ? "dormindo" : "acordado");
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
        sb.append("catalogo do motor: ").append(motor.catalogo().tamanho())
                .append(" etiqueta(s) | avisos abertos do avaliador: ")
                .append(avaliador.abertos().size()).append('\n');
        sb.append("relogio: ticks=").append(ticks)
                .append(ultimoTickEmMs == 0L ? " (parado)" : " (ha " + segundosDesde(ultimoTickEmMs, agora) + "s)")
                .append(" | escritas=").append(projetor.totalDeEscritas())
                .append(" saltos=").append(projetor.totalDeSaltos()).append('\n');
        sb.append("no arquivo: sessoes=").append(banco.contar("sessao"))
                .append(" transicoes=").append(banco.contar("transicao"))
                .append(" sem visita=").append(banco.primeiroLongo(SELECAO_TRANSICOES_AVULSAS, -1L))
                .append(" leituras=").append(banco.contar("leitura"))
                .append(" tags=").append(banco.contar("tag"))
                .append(" alertas=").append(banco.contar("alerta"))
                .append(" abertos=").append(banco.primeiroLongo(SELECAO_ALERTAS_ABERTOS, -1L)).append('\n');
        sb.append("inventario do motor: ").append(motor.inventarioAtual(agora, null).toString());
        return sb.toString();
    }

    // ------------------------------------------------------------------ miudo

    /**
     * O nome do motivo pelo qual a tecla nao abriu visita, em vez de uma linha que
     * so diz "ENTRADA". Os tres casos sao os unicos que o motor devolve sem sessao
     * (MotorResidencia.abrirOuEmendar e tratarPonto), e cada um tem um remedio
     * diferente no balcao.
     */
    private String porqueSemVisita(String tag, String zona) {
        if (motor.catalogo().buscarAtiva(tag) == null) {
            return "visita nao abriu: etiqueta " + tag
                    + " sem cadastro ativo no catalogo (aperte CADASTRAR e depois ENTRADA)";
        }
        ZonaConfig z = motor.zona(zona);
        if (z != null && !z.ehArea()) {
            return "a zona " + zona + " e ponto: ela divide uma visita ja aberta, nao abre uma nova";
        }
        return "o motor nao tem visita aberta para " + tag;
    }

    private static AgendaPeriodos agendaDe(List<PeriodoOperacao> periodos) {
        AgendaPeriodos agenda = new AgendaPeriodos();
        for (int i = 0; i < periodos.size(); i++) {
            agenda.adicionar(periodos.get(i));
        }
        return agenda;
    }

    /** O teto de cada zona cadastrada, para o alerta fora de turno usar em vez de opinar. */
    private static Map<String, Long> tetosDe(List<ZonaConfig> zonas) {
        Map<String, Long> tetos = new HashMap<String, Long>();
        for (int i = 0; i < zonas.size(); i++) {
            ZonaConfig z = zonas.get(i);
            tetos.put(z.codigo(), Long.valueOf(z.tetoSessaoMs()));
        }
        return tetos;
    }

    private static RelatorioCobertura.Fonte fonteConfigurada(String valor) {
        if (valor == null || valor.trim().isEmpty()) {
            // Sem a chave gravada abre na fonte que conta: a do roteador ainda nao tem implementacao.
            return RelatorioCobertura.Fonte.BLUETOOTH;
        }
        try {
            return RelatorioCobertura.Fonte.valueOf(valor.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("fonte de cobertura invalida no arquivo: " + valor, e);
        }
    }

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
