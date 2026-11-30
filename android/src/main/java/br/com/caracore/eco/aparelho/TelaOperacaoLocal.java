package br.com.caracore.eco.aparelho;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import br.com.caracore.eco.dominio.PainelDeGestao;
import br.com.caracore.eco.dominio.ZonaConfig;

import java.util.ArrayList;
import java.util.List;

/**
 * A tela de gestao da loja: o fluxo Pessoa -> Mesa ocupada -> Tempo contado em
 * quatro cartoes, duas listas, o resumo por zona e uma gaveta de diagnostico.
 *
 * Nenhum numero nasce aqui. Os cartoes, as linhas e o aviso de sobra vem de
 * {@link PainelDeGestao#montar}, que a cartilha de mesa {@code
 * PainelDeGestaoTest} morde caso por caso; a janela do dia e o fuso da
 * instalacao sao escolha do {@link OperacaoLocal}, nao desta classe. O que a
 * tela decide e aparencia: o que mostrar, em que ordem, e com que rotulo.
 *
 * As duas listas separam quem esta sentado de quem ja saiu porque a pergunta do
 * caixa e diferente nas duas: "tem mesa livre?" e "o almoco fechou em quanto
 * tempo?". Na lista de presentes cada linha traz o proprio botao SAIDA -- o
 * achado E4 da Fase de Validacao Real mostrou que a tecla do caixa fecha ate a
 * visita que voltou do arquivo, e obrigar o operador a digitar de novo a
 * etiqueta que esta na sua frente e um degrau a mais no balcao.
 *
 * A gaveta DETALHES TECNICOS guarda o dump antigo ({@link OperacaoLocal#painel}),
 * que era a tela inteira ate aqui. Ele continua existindo porque e o que a banca
 * le sem ligar adb, mas deixou de ser a cara do produto: lojista nao le coluna
 * de 12 campos.
 *
 * Limitacoes desta casca, registradas em vez de escondidas:
 * - a janela e o dia de hoje no fuso gravado na abertura, e nao o turno
 *   (almoco/jantar) da {@code v_resumo_turno}; a conta por turno existe no
 *   arquivo e vira linha da tela na onda 5, junto com as cores V-17 a V-24;
 * - "divergencias nesta abertura" e contador deste processo: o esquema nao tem
 *   coluna para isso, entao o numero zera quando o app reabre;
 * - o seletor de zona e filtro de leitura. Com "Todas as zonas" chosen, a tecla
 *   ENTRADA devolve a recusa nomeada do {@code OperacaoLocal} em vez de chutar
 *   uma zona -- chute de tela e como se inventa uma mesa no salao errado;
 * - a unidade cadastrada e sempre MESA (o seletor mesa/comanda/cartao e da
 *   onda 5), e a faixa de aviso de novidade continua fora: ela depende do canal
 *   e das decisoes D-1/D-2 do dono (chave e endereco), e o manifesto desta onda
 *   nao pede a permissao INTERNET.
 *
 * Cada bloco recebe uma marca em {@code setTag}, e a cartilha de aparelho
 * {@code TelaOperacaoLocalInstrumentadoTest} procura os blocos por essa marca.
 * Marca e texto, nao {@code R.id}: pelos dois motivos abaixo -- a {@code R} nao
 * existe no classpath dos instrumentos de bancada, e um indice de layout muda
 * quando se troca a ordem de duas linhas.
 *
 * Os rotulos sao constantes Java, e nao {@code R.string.*}, por um motivo de
 * instrumento: o passo [2/3] de {@code ferramentas/validar-camada-dados.bat} e o
 * de {@code ferramentas/validar-canal-atualizacao.bat} compilam {@code aparelho/}
 * com {@code javac --release 8} contra o {@code android.jar} da maquina, e nesse
 * classpath nao existe o {@code R} -- quem gera o {@code R} e o AAPT, que so roda
 * dentro do Gradle. Usar {@code R.string} aqui deixaria a tela invisivel para os
 * dois portoes que existem para conferir justamente o codigo do celular. E o
 * mesmo motivo que faz a casa guardar a sua assinatura em
 * {@code MarcaCaraCore.assinatura()} em vez de XML. A onda 5, com layout, cores
 * e copy da loja, move os rotulos para o {@code res/} junto com o resto.
 */
public final class TelaOperacaoLocal extends Activity {

    private static final String FLUXO = "Pessoa  ->  Mesa ocupada  ->  Tempo contado";
    private static final String TITULO_PRESENTES = "Presentes agora";
    private static final String TITULO_ALERTAS = "Alertas ativos";
    private static final String TITULO_ATENDIDAS = "Pessoas atendidas";
    private static final String TITULO_MEDIO = "Tempo medio";
    private static final String SECAO_PRESENTES = "Quem esta sentado";
    private static final String SECAO_HISTORICO = "Historico de hoje";
    private static final String SECAO_ZONAS = "Resumo por zona";
    private static final String VAZIO_PRESENTES = "ninguem sentado na zona escolhida";
    private static final String VAZIO_HISTORICO = "nenhuma visita fechada hoje na zona escolhida";
    private static final String ROTULO_ETIQUETA = "Etiqueta";
    private static final String ROTULO_APELIDO = "Apelido da mesa (opcional)";
    private static final String ROTULO_ENTRADA = "Marcar entrada";
    private static final String ROTULO_SAIDA = "Marcar saida";
    private static final String ROTULO_CADASTRAR = "Cadastrar etiqueta";
    private static final String ROTULO_ATUALIZAR = "Atualizar (reler o arquivo)";
    private static final String ROTULO_SAIDA_LINHA = "Saida";
    private static final String ROTULO_USAR_AVULSA = "Usar a etiqueta avulsa";
    private static final String GAVETA_FECHADA = "Detalhes tecnicos (aperte para abrir)";
    private static final String GAVETA_ABERTA = "Detalhes tecnicos (aperte para fechar)";
    private static final String ZONA_TODAS = "Todas as zonas";
    private static final String ETIQUETA_SUGESTAO = "TAG-01";

    private static final int TEXTO_CAPTION = 11;
    private static final int TEXTO_CORPO = 13;
    private static final int TEXTO_CARTAO = 26;

    private OperacaoLocal operacao;
    private EditText campoEtiqueta;
    private EditText campoApelido;
    private Spinner seletorZona;
    private TextView valorPresentes;
    private TextView valorAlertas;
    private TextView valorAtendidas;
    private TextView valorMedio;
    private LinearLayout listaPresentes;
    private LinearLayout listaHistorico;
    private LinearLayout listaZonas;
    private LinearLayout faixaSobra;
    private TextView textoSobra;
    private TextView linhaAcao;
    private Button botaoGaveta;
    private TextView corpoGaveta;
    private final List<String> codigosDeZona = new ArrayList<String>();
    private boolean gavetaAberta;
    private String ultimaAcao = "(nenhuma tecla apertada)";

    @Override
    protected void onCreate(Bundle estadoSalvo) {
        super.onCreate(estadoSalvo);
        operacao = ((EcoAplicacao) getApplication()).operacao();
        setContentView(montarTela());
        montarSeletorDeZonas();
        redesenhar();
    }

    /**
     * Religar o relogio ao voltar para a frente e a unica defesa que a casca tem
     * contra o API 26+ parar o servico em segundo plano: quem devolve o
     * batimento e a volta do lojista, nao uma notificacao que ainda nao foi
     * escolhida (V-68).
     */
    @Override
    protected void onResume() {
        super.onResume();
        startService(new Intent(this, ServicoTurnoLocal.class));
        redesenhar();
    }

    // ------------------------------------------------------------------ montagem

    private View montarTela() {
        LinearLayout coluna = new LinearLayout(this);
        coluna.setOrientation(LinearLayout.VERTICAL);
        int margem = dp(14);
        coluna.setPadding(margem, margem, margem, margem);

        coluna.addView(marcador(FLUXO, "eco:fluxo", true, TEXTO_CAPTION));

        seletorZona = new Spinner(this);
        seletorZona.setTag("eco:seletor:zona");
        seletorZona.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> pai, View vista, int posicao, long id) {
                redesenhar();
            }

            @Override
            public void onNothingSelected(AdapterView<?> pai) {
                redesenhar();
            }
        });
        coluna.addView(seletorZona);

        valorPresentes = new TextView(this);
        valorAlertas = new TextView(this);
        valorAtendidas = new TextView(this);
        valorMedio = new TextView(this);
        LinearLayout primeiraLinha = new LinearLayout(this);
        primeiraLinha.setOrientation(LinearLayout.HORIZONTAL);
        primeiraLinha.addView(cartao("presentes", TITULO_PRESENTES, valorPresentes));
        primeiraLinha.addView(cartao("alertas", TITULO_ALERTAS, valorAlertas));
        LinearLayout segundaLinha = new LinearLayout(this);
        segundaLinha.setOrientation(LinearLayout.HORIZONTAL);
        segundaLinha.addView(cartao("atendidas", TITULO_ATENDIDAS, valorAtendidas));
        segundaLinha.addView(cartao("medio", TITULO_MEDIO, valorMedio));
        coluna.addView(primeiraLinha);
        coluna.addView(segundaLinha);

        coluna.addView(marcador(SECAO_PRESENTES, "eco:secao:presentes", true, TEXTO_CORPO));
        listaPresentes = new LinearLayout(this);
        listaPresentes.setOrientation(LinearLayout.VERTICAL);
        listaPresentes.setTag("eco:lista:presentes");
        coluna.addView(listaPresentes);

        coluna.addView(marcador(SECAO_HISTORICO, "eco:secao:historico", true, TEXTO_CORPO));
        listaHistorico = new LinearLayout(this);
        listaHistorico.setOrientation(LinearLayout.VERTICAL);
        listaHistorico.setTag("eco:lista:historico");
        coluna.addView(listaHistorico);

        coluna.addView(marcador(SECAO_ZONAS, "eco:secao:zonas", true, TEXTO_CORPO));
        listaZonas = new LinearLayout(this);
        listaZonas.setOrientation(LinearLayout.VERTICAL);
        listaZonas.setTag("eco:lista:zonas");
        coluna.addView(listaZonas);

        textoSobra = new TextView(this);
        textoSobra.setTag("eco:aviso:texto");
        textoSobra.setTextSize(TEXTO_CORPO);
        Button usarAvulsa = new Button(this);
        usarAvulsa.setTag("eco:aviso:avulsa");
        usarAvulsa.setText(ROTULO_USAR_AVULSA);
        usarAvulsa.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                usarEtiquetaAvulsa();
            }
        });
        faixaSobra = new LinearLayout(this);
        faixaSobra.setOrientation(LinearLayout.VERTICAL);
        faixaSobra.setTag("eco:aviso:sobra");
        faixaSobra.addView(textoSobra);
        faixaSobra.addView(usarAvulsa);
        coluna.addView(faixaSobra);

        campoEtiqueta = new EditText(this);
        campoEtiqueta.setTag("eco:campo:etiqueta");
        // Sem texto pronto: o valor de exemplo de uma casca anterior (TAG-01)
        // virava cadastro de uma mesa que nao existe, porque o campo ia direto
        // para a tecla. Agora exemplo e so dica, e some no primeiro toque.
        campoEtiqueta.setHint(ETIQUETA_SUGESTAO + " - " + ROTULO_ETIQUETA);
        campoEtiqueta.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        campoEtiqueta.setSingleLine(true);

        campoApelido = new EditText(this);
        campoApelido.setTag("eco:campo:apelido");
        campoApelido.setHint(ROTULO_APELIDO);
        campoApelido.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        campoApelido.setSingleLine(true);

        coluna.addView(campoEtiqueta);
        coluna.addView(campoApelido);
        coluna.addView(linhaDeBotoes());

        linhaAcao = new TextView(this);
        linhaAcao.setTag("eco:linha:acao");
        linhaAcao.setTextSize(TEXTO_CORPO);
        coluna.addView(linhaAcao);

        botaoGaveta = new Button(this);
        botaoGaveta.setTag("eco:gaveta:botao");
        botaoGaveta.setText(GAVETA_FECHADA);
        botaoGaveta.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                alternarGaveta();
            }
        });
        corpoGaveta = new TextView(this);
        corpoGaveta.setTag("eco:gaveta:corpo");
        corpoGaveta.setTypeface(Typeface.MONOSPACE);
        corpoGaveta.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXTO_CAPTION);
        corpoGaveta.setVisibility(View.GONE);
        coluna.addView(botaoGaveta);
        coluna.addView(corpoGaveta);

        TextView rodape = new TextView(this);
        rodape.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXTO_CAPTION);
        FaixaDeAviso.aplicarMarca(rodape);
        coluna.addView(rodape);

        ScrollView rolagem = new ScrollView(this);
        rolagem.addView(coluna);
        return rolagem;
    }

    /** Cartao do topo: o numero em cima, o nome embaixo, os dois do mesmo bloco. */
    private View cartao(String marca, String caption, TextView valor) {
        LinearLayout bloco = new LinearLayout(this);
        bloco.setOrientation(LinearLayout.VERTICAL);
        bloco.setTag("eco:card:" + marca);
        bloco.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        valor.setTag("eco:valor:" + marca);
        valor.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXTO_CARTAO);
        valor.setText("");
        TextView nome = new TextView(this);
        nome.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXTO_CAPTION);
        nome.setText(caption);
        bloco.addView(valor);
        bloco.addView(nome);
        return bloco;
    }

    private TextView marcador(String texto, String marca, boolean negrito, int tamanho) {
        TextView linha = new TextView(this);
        linha.setTag(marca);
        linha.setText(texto);
        linha.setTextSize(TypedValue.COMPLEX_UNIT_SP, tamanho);
        if (negrito) {
            linha.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return linha;
    }

    /**
     * Duas linhas de tecla: em cima as duas que escrevem fato de visita, embaixo
     * as duas que escrevem catalogo e relem o arquivo. Separadas porque o dedo do
     * caixa erra, e uma entrada marcada na zona errada e conta errada no almoco.
     */
    private View linhaDeBotoes() {
        LinearLayout coluna = new LinearLayout(this);
        coluna.setOrientation(LinearLayout.VERTICAL);

        LinearLayout visita = new LinearLayout(this);
        visita.setOrientation(LinearLayout.HORIZONTAL);
        visita.addView(tecla("eco:botao:entrada", ROTULO_ENTRADA, new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                agir(operacao.marcarEntrada(textoDe(campoEtiqueta), zonaSelecionada(),
                        System.currentTimeMillis()));
            }
        }));
        visita.addView(tecla("eco:botao:saida", ROTULO_SAIDA, new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                agir(operacao.marcarSaida(textoDe(campoEtiqueta), System.currentTimeMillis()));
            }
        }));

        LinearLayout apoio = new LinearLayout(this);
        apoio.setOrientation(LinearLayout.HORIZONTAL);
        apoio.addView(tecla("eco:botao:cadastrar", ROTULO_CADASTRAR, new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                agir(operacao.cadastrarEtiqueta(textoDe(campoEtiqueta), "", textoDe(campoApelido),
                        System.currentTimeMillis()));
            }
        }));
        apoio.addView(tecla("eco:botao:atualizar", ROTULO_ATUALIZAR, new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                operacao.recomporDoArquivo(System.currentTimeMillis());
                agir("motor montado so com o que esta no arquivo");
            }
        }));

        coluna.addView(visita);
        coluna.addView(apoio);
        return coluna;
    }

    private Button tecla(String marca, String rotulo, View.OnClickListener acao) {
        Button botao = new Button(this);
        botao.setTag(marca);
        botao.setText(rotulo);
        botao.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        botao.setOnClickListener(acao);
        return botao;
    }

    /** "Todas as zonas" + cada zona do arquivo, na ordem em que o motor as le. */
    private void montarSeletorDeZonas() {
        List<String> nomes = new ArrayList<String>();
        nomes.add(ZONA_TODAS);
        codigosDeZona.add(PainelDeGestao.TODAS_AS_ZONAS);
        for (ZonaConfig zona : operacao.zonasParaSelecao()) {
            nomes.add(zona.rotulo() + " (" + zona.codigo() + ")");
            codigosDeZona.add(zona.codigo());
        }
        ArrayAdapter<String> adaptador = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, nomes);
        adaptador.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        seletorZona.setAdapter(adaptador);
    }

    // ------------------------------------------------------------------ conteudo

    private void redesenhar() {
        if (valorPresentes == null) {
            return;
        }
        long agora = System.currentTimeMillis();
        PainelDeGestao painel = operacao.painelDeGestao(zonaSelecionada(), agora);

        valorPresentes.setText(String.valueOf(painel.presentesAgora()));
        valorAlertas.setText(String.valueOf(painel.alertasAtivos()));
        valorAtendidas.setText(String.valueOf(painel.pessoasAtendidas()));
        valorMedio.setText(painel.tempoMedio());

        preencher(listaPresentes, painel.presentes(), true, VAZIO_PRESENTES);
        preencher(listaHistorico, painel.historico(), false, VAZIO_HISTORICO);

        listaZonas.removeAllViews();
        for (PainelDeGestao.ResumoZona zona : painel.zonas()) {
            TextView linha = new TextView(this);
            linha.setTag("eco:linha:zona");
            linha.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXTO_CORPO);
            linha.setText(zona.linha());
            listaZonas.addView(linha);
        }

        textoSobra.setText(painel.avisoDeSobra());
        faixaSobra.setVisibility(painel.temAvisoDeSobra() ? View.VISIBLE : View.GONE);

        linhaAcao.setText("ultima acao: " + ultimaAcao);
        if (gavetaAberta) {
            corpoGaveta.setText(operacao.painel(agora));
        }
    }

    private void preencher(LinearLayout lista, List<PainelDeGestao.Pessoa> pessoas, boolean comSaida,
            String quandoVazia) {
        lista.removeAllViews();
        if (pessoas.isEmpty()) {
            TextView vazia = new TextView(this);
            vazia.setTag("eco:linha:vazia");
            vazia.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXTO_CORPO);
            vazia.setText(quandoVazia);
            lista.addView(vazia);
            return;
        }
        for (PainelDeGestao.Pessoa pessoa : pessoas) {
            lista.addView(linhaDe(pessoa, comSaida));
        }
    }

    /** Primeira linha e quem e a visita; a segunda e o que o arquivo sabe dela. */
    private View linhaDe(final PainelDeGestao.Pessoa pessoa, boolean comSaida) {
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);

        TextView corpo = new TextView(this);
        corpo.setTag("eco:linha:pessoa");
        corpo.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXTO_CORPO);
        corpo.setText(pessoa.toString() + System.lineSeparator() + pessoa.detalhe());
        linha.addView(corpo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (comSaida) {
            Button saida = new Button(this);
            saida.setTag("eco:botao:saida-linha");
            saida.setText(ROTULO_SAIDA_LINHA);
            final String etiqueta = pessoa.codigoTag;
            saida.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View origem) {
                    agir(operacao.marcarSaida(etiqueta, System.currentTimeMillis()));
                }
            });
            linha.addView(saida);
        }
        return linha;
    }

    private void usarEtiquetaAvulsa() {
        String sugerida = operacao.etiquetaAvulsaSugerida();
        if (sugerida == null || sugerida.trim().length() == 0) {
            agir("o arquivo nao aponta etiqueta avulsa para cadastrar");
            return;
        }
        campoEtiqueta.setText(sugerida);
        agir("etiqueta avulsa " + sugerida + " no campo: cadastre e marque entrada");
    }

    private void alternarGaveta() {
        gavetaAberta = !gavetaAberta;
        botaoGaveta.setText(gavetaAberta ? GAVETA_ABERTA : GAVETA_FECHADA);
        corpoGaveta.setVisibility(gavetaAberta ? View.VISIBLE : View.GONE);
        if (gavetaAberta) {
            corpoGaveta.setText(operacao.painel(System.currentTimeMillis()));
        }
    }

    // ------------------------------------------------------------------ miudo

    private void agir(String resultado) {
        ultimaAcao = resultado;
        redesenhar();
    }

    private String zonaSelecionada() {
        int posicao = seletorZona == null ? 0 : seletorZona.getSelectedItemPosition();
        if (posicao < 0 || posicao >= codigosDeZona.size()) {
            return PainelDeGestao.TODAS_AS_ZONAS;
        }
        return codigosDeZona.get(posicao);
    }

    private String textoDe(EditText campo) {
        return campo.getText().toString();
    }

    private int dp(int valor) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, valor,
                getResources().getDisplayMetrics());
    }
}
