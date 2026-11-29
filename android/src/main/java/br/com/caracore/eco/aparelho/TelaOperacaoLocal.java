package br.com.caracore.eco.aparelho;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * A tela da casca: tres botoes, dois campos e o painel que o banco escreveu.
 *
 * Ela e feita em Java, sem `res/layout`, e isso e escolha registrada -- nao e o
 * padrao da casa para produto. A onda 5 (docs/00, item 5 da trilha) traz as
 * telas de verdade, com layout XML, as cores V-17 a V-24 e o roteiro V-22/V-23.
 * Ate la, o que esta tela tem de servir para a Fase de Validacao Real e:
 * apertar ENTRADA com uma etiqueta, ver a linha aparecer no painel, apertar
 * RELER O ARQUIVO e continuar vendo a mesma linha -- o que prova, no aparelho,
 * o fio {@code motor -> projetor -> arquivo -> recompositor} que a bancada so
 * consegue provar com {@code ExecutorSqlite3} de mesa.
 *
 * O rodape vem de {@link FaixaDeAviso#aplicarMarca(TextView)}: a marca e sempre,
 * com canal ou sem canal. A faixa de aviso de novidade NAO entra nesta casca --
 * {@link FaixaDeAviso#aplicar} precisa de um {@code AvisoDeNovidade}, que so
 * nasce de um {@code ResultadoDaConferencia}, que so o {@code ClienteDeCanal}
 * monta, e o canal depende das decisoes D-1/D-2 do dono (chave e endereco) e da
 * permissao INTERNET que o manifesto desta onda nao pede. Os tres widgets da
 * faixa entram com o canal, no lugar que o cabecalho de {@link FaixaDeAviso}
 * reservou.
 *
 * Nenhum texto aqui decide nada: as linhas vem de {@link OperacaoLocal}, e as
 * consequencias (emenda, teto, buraco de emenda) sao as do {@code MotorResidencia}
 * que os testes unitarios ja mordem. Quando a zona digitada nao existe, o motor
 * reclama e a tela mostra a recusa com nome -- a tela nao inventa zona padrao
 * para "ajudar", porque ajuda que esconde o dedo e o que faz a loja confiar no
 * numero errado.
 *
 * Os rotulos dos botoes sao constantes Java, e nao {@code R.string.*}, por um
 * motivo de instrumento: o passo [2/3] de {@code ferramentas/validar-camada-dados.bat}
 * e o de {@code ferramentas/validar-canal-atualizacao.bat} compilam {@code aparelho/}
 * com {@code javac --release 8} contra o {@code android.jar} da maquina, e nesse
 * classpath nao existe o {@code R} -- quem gera o {@code R} e o AAPT, que so roda
 * dentro do Gradle. Usar {@code R.string} aqui deixaria a tela invisivel para os
 * dois portoes que existem para conferir justamente o codigo do celular. E o
 * mesmo motivo que faz a casa guardar a sua assinatura em
 * {@code MarcaCaraCore.assinatura()} em vez de XML. A onda 5, com layout, cores
 * e copy da loja, move os rotulos para o {@code res/} junto com o resto.
 */
public final class TelaOperacaoLocal extends Activity {

    private static final String ROTULO_ENTRADA = "Marcar entrada";
    private static final String ROTULO_SAIDA = "Marcar saida";
    private static final String ROTULO_RELER = "Reler o arquivo";
    private static final String ROTULO_ETIQUETA = "Etiqueta";
    private static final String ROTULO_ZONA = "Zona (SALAO, CAIXA)";
    private static final String ETIQUETA_EXEMPLO = "TAG-01";

    private OperacaoLocal operacao;
    private EditText campoEtiqueta;
    private EditText campoZona;
    private TextView textoPainel;
    private String ultimaAcao = "(nenhuma tecla apertada)";

    @Override
    protected void onCreate(Bundle estadoSalvo) {
        super.onCreate(estadoSalvo);
        operacao = ((EcoAplicacao) getApplication()).operacao();
        setContentView(montarTela());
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

        campoEtiqueta = new EditText(this);
        campoEtiqueta.setHint(ROTULO_ETIQUETA);
        campoEtiqueta.setText(ETIQUETA_EXEMPLO);
        campoEtiqueta.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        campoEtiqueta.setSingleLine(true);

        campoZona = new EditText(this);
        campoZona.setHint(ROTULO_ZONA);
        campoZona.setText(OperacaoLocal.ZONA_SALAO);
        campoZona.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        campoZona.setSingleLine(true);

        coluna.addView(campoEtiqueta);
        coluna.addView(campoZona);
        coluna.addView(linhaDeBotoes());

        textoPainel = new TextView(this);
        textoPainel.setTypeface(Typeface.MONOSPACE);
        textoPainel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        coluna.addView(textoPainel);

        TextView rodape = new TextView(this);
        rodape.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        FaixaDeAviso.aplicarMarca(rodape);
        coluna.addView(rodape);

        ScrollView rolagem = new ScrollView(this);
        rolagem.addView(coluna);
        return rolagem;
    }

    private View linhaDeBotoes() {
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);

        Button entrada = new Button(this);
        entrada.setText(ROTULO_ENTRADA);
        entrada.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                agir(operacao.marcarEntrada(textoDe(campoEtiqueta), textoDe(campoZona),
                        System.currentTimeMillis()));
            }
        });

        Button saida = new Button(this);
        saida.setText(ROTULO_SAIDA);
        saida.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                agir(operacao.marcarSaida(textoDe(campoEtiqueta), System.currentTimeMillis()));
            }
        });

        Button reler = new Button(this);
        reler.setText(ROTULO_RELER);
        reler.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                operacao.recomporDoArquivo(System.currentTimeMillis());
                agir("motor montado so com o que esta no arquivo");
            }
        });

        linha.addView(entrada);
        linha.addView(saida);
        linha.addView(reler);
        return linha;
    }

    // ------------------------------------------------------------------ miudo

    private void agir(String resultado) {
        ultimaAcao = resultado;
        redesenhar();
    }

    private void redesenhar() {
        if (textoPainel != null) {
            textoPainel.setText(operacao.painel(System.currentTimeMillis())
                    + System.lineSeparator() + "ultima acao: " + ultimaAcao);
        }
    }

    private String textoDe(EditText campo) {
        return campo.getText().toString();
    }

    private int dp(int valor) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, valor,
                getResources().getDisplayMetrics());
    }
}
