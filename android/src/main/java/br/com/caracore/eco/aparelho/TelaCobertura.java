// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.sqlite.SQLiteException;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import br.com.caracore.eco.dominio.FormatadorTempo;
import br.com.caracore.eco.dominio.PoliticaDeLeituraBluetooth;
import br.com.caracore.eco.dominio.RelatorioCobertura;

/** Jornada principal de observacao agregada, sem catalogo de etiquetas. */
public final class TelaCobertura extends Activity {

    private static final int PEDIDO_BLUETOOTH = 7302;
    private final Handler atualizador = new Handler(Looper.getMainLooper());
    private final Runnable atualizarPeriodicamente = new Runnable() {
        @Override
        public void run() {
            atualizar();
            atualizador.postDelayed(this, ServicoLeituraBluetooth.INTERVALO_AMOSTRA_MS);
        }
    };

    private OperacaoLocal operacao;
    private Spinner fonte;
    private Spinner periodo;
    private Button bluetooth;
    private TextView estado;
    private TextView[] medias;
    private TextView intervalo;
    private TextView distribuicao;
    private LinearLayout grafico;
    private LinearLayout faixas;
    private TextView contagemAcumulada;
    private TextView estadoContagem;
    private TextView canal;
    private boolean configurando;

    @Override
    protected void onCreate(Bundle estadoSalvo) {
        super.onCreate(estadoSalvo);
        operacao = ((EcoAplicacao) getApplication()).operacao();
        setContentView(montarTela());
        configurarSeletores();
        atualizar();
    }

    @Override
    protected void onResume() {
        super.onResume();
        retomarLeituraSePedida();
        atualizador.removeCallbacks(atualizarPeriodicamente);
        atualizador.postDelayed(atualizarPeriodicamente, ServicoLeituraBluetooth.INTERVALO_AMOSTRA_MS);
        atualizar();
    }

    /**
     * A retomada que o Android nao faz sozinho: se o operador deixou a leitura
     * ligada e o processo foi encerrado (ou a permissao foi revogada), a volta
     * a esta tela religa a leitura sem exigir que ele descubra o botao. Sem
     * permissao, nao pede sozinha: nomeia o motivo e deixa o toque.
     */
    private void retomarLeituraSePedida() {
        PoliticaDeLeituraBluetooth.Decisao decisao = PoliticaDeLeituraBluetooth.decidir(
                operacao.fonteCobertura() == RelatorioCobertura.Fonte.BLUETOOTH,
                operacao.leituraBluetoothDesejada(), operacao.bluetoothAtivo(),
                temPermissoesBluetooth(), operacao.radioBluetoothLigado());
        if (decisao == PoliticaDeLeituraBluetooth.Decisao.INICIAR) {
            iniciarBluetooth();
        } else if (decisao == PoliticaDeLeituraBluetooth.Decisao.PARAR) {
            stopService(new Intent(TelaCobertura.this, ServicoLeituraBluetooth.class));
            operacao.marcarBluetoothAtivo(false);
            operacao.informarEstadoBluetooth(temPermissoesBluetooth()
                    ? "Leitura Bluetooth pausada pelo operador"
                    : "Bluetooth pausado: permissao de leitura indisponivel");
        } else if (decisao == PoliticaDeLeituraBluetooth.Decisao.AGUARDAR_PERMISSAO) {
            operacao.informarEstadoBluetooth(
                    "Leitura Bluetooth pausada pelo Android: toque em Retomar para devolver a permissao");
        } else if (decisao == PoliticaDeLeituraBluetooth.Decisao.RADIO_DESLIGADO) {
            // Mesmo literal que o servico usa ao encerrar e que a camada web
            // traduz com o passo que falta (ionic/src/i18n/native.ts).
            operacao.informarEstadoBluetooth("Bluetooth desligado no aparelho");
        }
    }

    @Override
    protected void onPause() {
        atualizador.removeCallbacks(atualizarPeriodicamente);
        super.onPause();
    }

    private View montarTela() {
        LinearLayout coluna = new LinearLayout(this);
        coluna.setOrientation(LinearLayout.VERTICAL);
        coluna.setPadding(dp(14), dp(14), dp(14), dp(14));
        coluna.addView(texto("Tempo de residencia medio", "eco:cobertura:titulo", 24));
        coluna.addView(texto("Sessoes estimadas de aparelhos observados, nao de pessoas.",
                "eco:cobertura:aviso", 14));

        fonte = new Spinner(this);
        fonte.setTag("eco:relatorio:fonte");
        fonte.setMinimumHeight(dp(48));
        coluna.addView(fonte);
        estado = texto("", "eco:cobertura:estado", 14);
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        coluna.addView(estado);
        canal = texto("", "eco:cobertura:canal", 12);
        canal.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        coluna.addView(canal);
        Button operacao = new Button(this);
        operacao.setText("Operacao do caixa");
        operacao.setTag("eco:navegacao:operacao");
        operacao.setMinHeight(dp(48));
        operacao.setContentDescription("Abrir a tela de operacao do caixa");
        operacao.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                startActivity(new Intent(TelaCobertura.this, TelaOperacaoLocal.class));
            }
        });
        coluna.addView(operacao);
        bluetooth = new Button(this);
        bluetooth.setTag("eco:relatorio:ativar-bluetooth");
        bluetooth.setMinHeight(dp(48));
        bluetooth.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                alternarBluetooth();
            }
        });
        coluna.addView(bluetooth);

        contagemAcumulada = texto("", "eco:cobertura:contagem", 18);
        coluna.addView(contagemAcumulada);
        medias = new TextView[RelatorioCobertura.Periodo.values().length];
        String[] titulos = {"Diario - ultimas 24 horas", "Semanal - semana atual",
                "Mensal - mes atual"};
        String[] marcas = {"dia", "semana", "mes"};
        for (int i = 0; i < medias.length; i++) {
            coluna.addView(texto(titulos[i], null, 16));
            medias[i] = texto("", "eco:cobertura:media:" + marcas[i], 22);
            coluna.addView(medias[i]);
        }
        coluna.addView(texto("Cada sessao termina no ultimo sinal apos 90 segundos de silencio. "
                + "As sessoes em andamento usam o ultimo sinal observado; duracao zero "
                + "nao entra na media. Falhas e mudancas de identificador podem dividir visitas.",
                "eco:cobertura:limites", 14));

        coluna.addView(texto("Distribuicao dos tempos de residencia", null, 16));
        periodo = new Spinner(this);
        periodo.setTag("eco:relatorio:periodo");
        periodo.setMinimumHeight(dp(48));
        coluna.addView(periodo);
        intervalo = texto("", "eco:relatorio:intervalo", 14);
        coluna.addView(intervalo);
        distribuicao = texto("", "eco:relatorio:distribuicao:resumo", 14);
        coluna.addView(distribuicao);
        grafico = new LinearLayout(this);
        grafico.setTag("eco:relatorio:distribuicao:grafico");
        coluna.addView(grafico);
        faixas = new LinearLayout(this);
        faixas.setOrientation(LinearLayout.VERTICAL);
        faixas.setTag("eco:relatorio:faixas");
        coluna.addView(faixas);

        coluna.addView(texto("Zerar altera apenas o inicio da contagem; as sessoes permanecem "
                + "no aparelho e podem ser restauradas. Nao e copia externa do banco.", null, 14));
        Button zerar = new Button(this);
        zerar.setText("Zerar contagem");
        zerar.setTag("eco:cobertura:zerar");
        zerar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                confirmarZeramento();
            }
        });
        coluna.addView(zerar);
        Button restaurar = new Button(this);
        restaurar.setText("Restaurar backup");
        restaurar.setTag("eco:cobertura:restaurar");
        restaurar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                confirmarRestauracao();
            }
        });
        coluna.addView(restaurar);
        estadoContagem = texto("", "eco:cobertura:contagem:estado", 14);
        estadoContagem.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        coluna.addView(estadoContagem);

        ScrollView rolagem = new ScrollView(this);
        rolagem.addView(coluna);
        return rolagem;
    }

    private void configurarSeletores() {
        configurando = true;
        ArrayAdapter<String> fontes = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, new String[] {"Wi-Fi", "Bluetooth"});
        fontes.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        fonte.setAdapter(fontes);
        fonte.setSelection(operacao.fonteCobertura() == RelatorioCobertura.Fonte.WIFI ? 0 : 1);
        ArrayAdapter<String> periodos = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, new String[] {"Dia", "Semana", "Mes"});
        periodos.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        periodo.setAdapter(periodos);
        configurando = false;
        fonte.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> pai, View vista, int posicao, long id) {
                if (configurando) {
                    return;
                }
                RelatorioCobertura.Fonte escolhida = posicao == 0
                        ? RelatorioCobertura.Fonte.WIFI : RelatorioCobertura.Fonte.BLUETOOTH;
                if (escolhida != operacao.fonteCobertura()) {
                    operacao.selecionarFonteCobertura(escolhida, System.currentTimeMillis());
                    if (escolhida == RelatorioCobertura.Fonte.WIFI) {
                        stopService(new Intent(TelaCobertura.this, ServicoLeituraBluetooth.class));
                        operacao.marcarBluetoothAtivo(false);
                        operacao.marcarLeituraBluetoothDesejada(false, System.currentTimeMillis());
                    }
                }
                atualizar();
            }

            @Override
            public void onNothingSelected(AdapterView<?> pai) {
            }
        });
        periodo.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> pai, View vista, int posicao, long id) {
                atualizar();
            }

            @Override
            public void onNothingSelected(AdapterView<?> pai) {
            }
        });
    }

    private void atualizar() {
        if (medias == null || periodo.getSelectedItemPosition() < 0) {
            return;
        }
        canal.setText(((EcoAplicacao) getApplication()).conferenciaDoCanal().paraExibir());
        boolean wifi = operacao.fonteCobertura() == RelatorioCobertura.Fonte.WIFI;
        bluetooth.setVisibility(wifi ? View.GONE : View.VISIBLE);
        if (operacao.bluetoothAtivo()) {
            bluetooth.setText("Pausar leitura Bluetooth");
        } else if (operacao.leituraBluetoothDesejada()) {
            bluetooth.setText("Retomar leitura Bluetooth");
        } else {
            bluetooth.setText("Ativar leitura Bluetooth");
        }
        if (wifi) {
            try {
                EstadoWifiLocal local = operacao.estadoWifiLocal();
                String radio = !local.radioLigado ? "desligado"
                        : local.conectado ? "ligado e conectado" : "ligado, sem conexao";
                estado.setText("Wi-Fi deste aparelho: " + radio
                        + ". Observacao ambiental indisponivel: o estado local nao detecta aparelhos "
                        + "proximos. Selecione Bluetooth se desejar.");
            } catch (IllegalStateException e) {
                estado.setText("Estado Wi-Fi indisponivel: " + e.getMessage()
                        + ". Selecione Bluetooth se desejar.");
            }
        } else {
            estado.setText(operacao.estadoBluetooth()
                    + ". Sinais ausentes e identificadores aleatorios podem alterar a estimativa.");
        }
        long agora = System.currentTimeMillis();
        RelatorioCobertura.Fonte fonteAtual = wifi
                ? RelatorioCobertura.Fonte.WIFI : RelatorioCobertura.Fonte.BLUETOOTH;
        OperacaoLocal.ContagemAcumulada acumulada = operacao.contagemAcumulada(fonteAtual, agora);
        contagemAcumulada.setText("Sessoes desde o inicio ou ultimo zeramento: "
                + acumulada.sessoes + (acumulada.inicio < 0L ? ""
                        : " | Tempo decorrido: " + FormatadorTempo.relogioDe(agora - acumulada.inicio)
                                + " (nao comprova leitura continua)"));
        RelatorioCobertura.Periodo[] periodos = RelatorioCobertura.Periodo.values();
        RelatorioCobertura.Resultado selecionado = null;
        for (int i = 0; i < periodos.length; i++) {
            RelatorioCobertura.Resultado resultado = operacao.relatorioSessoesCobertura(
                    fonteAtual, periodos[i], agora);
            String resumo = resultado.temTempoMedio()
                    ? "Media " + FormatadorTempo.deMs(resultado.tempoMedioMs)
                            + " | Mediana " + tempo(resultado.medianaMs)
                            + " | " + resultado.visitasNaMedia + " sessoes na estatistica"
                    : "Indisponivel: sem sessoes elegiveis";
            medias[i].setText(resumo + " | " + resultado.sessoesEmAndamento + " em andamento");
            if (i == periodo.getSelectedItemPosition()) {
                selecionado = resultado;
            }
        }
        grafico.removeAllViews();
        faixas.removeAllViews();
        if (selecionado == null) {
            intervalo.setText("");
            distribuicao.setText("Distribuicao indisponivel.");
            return;
        }
        SimpleDateFormat formato = new SimpleDateFormat("dd/MM/yyyy HH:mm Z", Locale.ROOT);
        formato.setTimeZone(operacao.fusoAtual());
        intervalo.setText(formato.format(new Date(selecionado.inicio)) + " ate "
                + formato.format(new Date(selecionado.fim)));
        RelatorioCobertura.DistribuicaoFaixas dados = selecionado.distribuicaoResidencia();
        if (!dados.temDados()) {
            distribuicao.setText("Distribuicao indisponivel: sem sessoes elegiveis.");
            return;
        }
        String descricao = dados.faixasUsadas + " sessoes validas. Minimo " + tempo(dados.minimo)
                + " | Q1 " + tempo(dados.primeiroQuartil) + " | Mediana " + tempo(dados.mediana)
                + " | Q3 " + tempo(dados.terceiroQuartil) + " | Maximo " + tempo(dados.maximo)
                + " | Media " + tempo(dados.media) + ". Triangulo: media.";
        distribuicao.setText(descricao);
        GraficoCaixa caixa = new GraficoCaixa(dados);
        caixa.setContentDescription(descricao);
        grafico.addView(caixa, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));
        for (RelatorioCobertura.Ponto ponto : selecionado.pontos) {
            faixas.addView(texto(ponto.rotulo + ": "
                    + (ponto.temTempoMedio()
                            ? FormatadorTempo.deMs(ponto.tempoMedioMs) + " | "
                                    + ponto.visitasNaMedia + " sessoes"
                            : "sem sessoes validas"), null, 14));
        }
    }

    private void confirmarZeramento() {
        new AlertDialog.Builder(this)
                .setTitle("Zerar contagem")
                .setMessage("Reiniciar a contagem agora, so na fonte selecionada? Os dados "
                        + "permanecem no aparelho e o ponto anterior pode ser restaurado.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Zerar", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialogo, int botao) {
                        try {
                            operacao.zerarContagem(operacao.fonteCobertura(),
                                    System.currentTimeMillis());
                            estadoContagem.setText("Contagem reiniciada; historico preservado.");
                            atualizar();
                        } catch (SQLiteException | IllegalArgumentException e) {
                            Log.e("EcoCobertura", "Falha ao zerar contagem", e);
                            estadoContagem.setText("Falha ao zerar contagem: " + e.getMessage());
                        }
                    }
                }).show();
    }

    private void confirmarRestauracao() {
        new AlertDialog.Builder(this)
                .setTitle("Restaurar backup")
                .setMessage("Restaurar o ponto anterior da fonte selecionada sem apagar sessoes "
                        + "posteriores?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Restaurar", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialogo, int botao) {
                        try {
                            boolean restaurado =
                                    operacao.restaurarContagem(operacao.fonteCobertura());
                            estadoContagem.setText(restaurado ? "Ponto anterior restaurado."
                                    : "Nenhum ponto anterior para restaurar.");
                            atualizar();
                        } catch (SQLiteException e) {
                            Log.e("EcoCobertura", "Falha ao restaurar contagem", e);
                            estadoContagem.setText("Falha ao restaurar contagem: " + e.getMessage());
                        }
                    }
                }).show();
    }

    private void alternarBluetooth() {
        long agora = System.currentTimeMillis();
        if (operacao.bluetoothAtivo()) {
            stopService(new Intent(this, ServicoLeituraBluetooth.class));
            operacao.marcarBluetoothAtivo(false);
            operacao.marcarLeituraBluetoothDesejada(false, agora);
            operacao.informarEstadoBluetooth("Leitura Bluetooth pausada pelo operador");
        } else if (!temPermissoesBluetooth()) {
            operacao.marcarLeituraBluetoothDesejada(true, agora);
            requestPermissions(permissoesBluetooth(), PEDIDO_BLUETOOTH);
        } else {
            operacao.marcarLeituraBluetoothDesejada(true, agora);
            iniciarBluetooth();
        }
        atualizar();
        atualizador.postDelayed(new Runnable() {
            @Override
            public void run() {
                atualizar();
            }
        }, 1000L);
    }

    private String[] permissoesBluetooth() {
        if (Build.VERSION.SDK_INT >= 31) {
            return new String[] {android.Manifest.permission.BLUETOOTH_SCAN,
                    android.Manifest.permission.BLUETOOTH_CONNECT,
                    android.Manifest.permission.ACCESS_FINE_LOCATION};
        }
        return new String[] {android.Manifest.permission.ACCESS_FINE_LOCATION};
    }

    private boolean temPermissoesBluetooth() {
        for (String permissao : permissoesBluetooth()) {
            if (checkSelfPermission(permissao) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void onRequestPermissionsResult(int codigo, String[] permissoes, int[] resultados) {
        super.onRequestPermissionsResult(codigo, permissoes, resultados);
        if (codigo == PEDIDO_BLUETOOTH) {
            if (temPermissoesBluetooth()
                    && operacao.fonteCobertura() == RelatorioCobertura.Fonte.BLUETOOTH) {
                iniciarBluetooth();
            } else {
                // Sem permissao a vontade fica desligada: pedir de novo a cada
                // abertura seria insistencia, e o botao continua ali para o toque.
                operacao.marcarLeituraBluetoothDesejada(false, System.currentTimeMillis());
                operacao.informarEstadoBluetooth("Leitura nao iniciada: permissoes ou fonte indisponiveis");
            }
            atualizar();
        }
    }

    private void iniciarBluetooth() {
        Intent servico = new Intent(this, ServicoLeituraBluetooth.class);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(servico);
        } else {
            startService(servico);
        }
    }

    private TextView texto(String conteudo, String marca, int tamanho) {
        TextView vista = new TextView(this);
        vista.setText(conteudo);
        vista.setTag(marca);
        vista.setTextSize(TypedValue.COMPLEX_UNIT_SP, tamanho);
        return vista;
    }

    private int dp(int valor) {
        return (int) (valor * getResources().getDisplayMetrics().density + 0.5f);
    }

    private static String tempo(double valor) {
        return FormatadorTempo.deMs(Math.round(valor));
    }

    private final class GraficoCaixa extends View {
        private final RelatorioCobertura.DistribuicaoFaixas dados;
        private final Paint tinta = new Paint(Paint.ANTI_ALIAS_FLAG);

        GraficoCaixa(RelatorioCobertura.DistribuicaoFaixas dados) {
            super(TelaCobertura.this);
            this.dados = dados;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float esquerda = dp(12);
            float largura = Math.max(0, getWidth() - dp(24));
            float centro = getHeight() / 2f;
            float minimo = posicao(dados.minimo, esquerda, largura);
            float q1 = posicao(dados.primeiroQuartil, esquerda, largura);
            float mediana = posicao(dados.mediana, esquerda, largura);
            float q3 = posicao(dados.terceiroQuartil, esquerda, largura);
            float maximo = posicao(dados.maximo, esquerda, largura);
            float media = posicao(dados.media, esquerda, largura);
            tinta.setColor(distribuicao.getCurrentTextColor());
            tinta.setStyle(Paint.Style.STROKE);
            tinta.setStrokeWidth(dp(2));
            canvas.drawLine(minimo, centro, maximo, centro, tinta);
            canvas.drawLine(minimo, centro - dp(8), minimo, centro + dp(8), tinta);
            canvas.drawLine(maximo, centro - dp(8), maximo, centro + dp(8), tinta);
            canvas.drawRect(q1, centro - dp(12), q3, centro + dp(12), tinta);
            canvas.drawLine(mediana, centro - dp(12), mediana, centro + dp(12), tinta);
            tinta.setStyle(Paint.Style.FILL);
            Path marcador = new Path();
            marcador.moveTo(media, centro - dp(21));
            marcador.lineTo(media - dp(5), centro - dp(15));
            marcador.lineTo(media + dp(5), centro - dp(15));
            marcador.close();
            canvas.drawPath(marcador, tinta);
        }

        private float posicao(double valor, float esquerda, float largura) {
            return dados.minimo == dados.maximo ? esquerda + largura / 2f
                    : esquerda + (float) ((valor - dados.minimo) / (dados.maximo - dados.minimo))
                    * largura;
        }
    }
}
