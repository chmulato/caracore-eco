// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.io.IOException;
import java.text.SimpleDateFormat;
import br.com.caracore.eco.dominio.FormatadorTempo;
import br.com.caracore.eco.dominio.PainelDeGestao;
import br.com.caracore.eco.dominio.PoliticaDeLeituraBluetooth;
import br.com.caracore.eco.dominio.RelatorioCobertura;
import br.com.caracore.eco.dominio.ZonaConfig;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * A tela de gestao da loja: o fluxo Pessoa -> Unidade ocupada -> Tempo contado em
 * quatro cartoes, duas listas, o resumo por zona e uma gaveta de diagnostico.
 *
 * Nenhum numero nasce aqui. Os cartoes, as linhas e o aviso de sobra vem de
 * {@link PainelDeGestao#montar}, que a cartilha de bancada {@code
 * PainelDeGestaoTest} morde caso por caso; a janela do dia e o fuso da
 * instalacao sao escolha do {@link OperacaoLocal}, nao desta classe. O que a
 * tela decide e aparencia: o que mostrar, em que ordem, e com que rotulo.
 *
 * As duas listas separam quem ainda esta na area de quem ja saiu porque a
 * pergunta do caixa e diferente nas duas: "tem unidade livre?" e "o ultimo
 * atendimento fechou em quanto tempo?". Na lista de presentes cada linha traz
 * o proprio botao SAIDA -- o achado E4 da Fase de Validacao Real mostrou que a
 * tecla do caixa fecha ate a visita que voltou do arquivo, e obrigar o operador
 * a digitar de novo a etiqueta que esta na sua frente e um degrau a mais no
 * balcao.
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
 *   uma zona -- chute de tela e como se inventa uma unidade no recinto errado;
 * - a unidade cadastrada e sempre MESA (o seletor de unidade e da onda 5), e a
 *   faixa de aviso de novidade continua fora: ela depende do canal
 *   e das decisoes D-1/D-2 do dono (chave e endereco); INTERNET tambem pode
 *   ser usada por uma fonte autorizada do roteador, sem habilitar o canal.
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

    private static final String FLUXO = "Pessoa  ->  Unidade ocupada  ->  Tempo contado";
    private static final String TITULO_PRESENTES = "Presentes agora";
    private static final String TITULO_ALERTAS = "Alertas ativos";
    private static final String TITULO_ATENDIDAS = "Pessoas atendidas";
    private static final String TITULO_MEDIO = "Tempo medio";
    private static final String SECAO_PRESENTES = "Quem esta na area";
    private static final String SECAO_HISTORICO = "Historico de hoje";
    private static final String SECAO_ZONAS = "Resumo por zona";
    private static final String VAZIO_PRESENTES = "ninguem na area escolhida";
    private static final String VAZIO_HISTORICO = "nenhuma visita fechada hoje na zona escolhida";
    private static final String ROTULO_ETIQUETA = "Etiqueta";
    private static final String ROTULO_APELIDO = "Apelido da unidade (opcional)";
    private static final String ROTULO_ENTRADA = "Marcar entrada";
    private static final String ROTULO_SAIDA = "Marcar saida";
    private static final String ROTULO_CADASTRAR = "Cadastrar etiqueta";
    private static final String ROTULO_ATUALIZAR = "Atualizar (reler o arquivo)";
    private static final String ROTULO_SAIDA_LINHA = "Saida";
    private static final String ROTULO_USAR_AVULSA = "Usar a etiqueta avulsa";
    private static final String ROTULO_DORMIR = "Dormir operacao";
    private static final String ROTULO_ACORDAR = "Acordar operacao";
    private static final String ESTADO_ACORDADO = "Operacao acordada";
    private static final String ESTADO_DORMINDO =
            "Operacao dormindo: presenca e tempo de visita continuam; alertas por tempo pausados";
    private static final String DESCRICAO_ACORDAR = "Acordar a operacao e retomar os relogios";
    private static final String DESCRICAO_DORMIR = "Colocar a operacao em modo dormir";
    private static final String TITULO_RELATORIO = "Relatorio da cobertura";
    private static final String ROTULO_PASSAGENS = "Passagens detectadas";
    private static final String ROTULO_MEDIA_RELATORIO = "Permanencia media";
    private static final String FONTE_BLUETOOTH = "Bluetooth";
    private static final String FONTE_WIFI = "Wi-Fi (roteador)";
    private static final String SEM_DADOS_BLUETOOTH = "Nenhum sinal observado neste periodo";
    private static final String RESUMO_WIFI_INDISPONIVEL = "Clientes Wi-Fi da loja: sem amostras do roteador";
    private static final String SEM_AMOSTRAS_WIFI = "Sem amostras agregadas do roteador";
    private static final String SEM_MEDIA_WIFI = "nao disponivel para contagem agregada";
    private static final String WIFI_SEM_HISTORICO =
            "Estado do Wi-Fi deste aparelho nao conta clientes da loja nem permanencia individual";
    private static final String SEM_MEDIA_RELATORIO = "sem permanencia media disponivel";
    private static final String AVISO_BLUETOOTH =
            "BLE + descoberta classica: so sinais anunciados/descobriveis; silencio >90 s inicia nova passagem. "
                    + "Enderecos aleatorios podem duplicar; permanencia estimada e consumo maior de bateria.";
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
    private Spinner seletorPeriodoRelatorio;
    private Spinner seletorFonteRelatorio;
    private TextView intervaloRelatorio;
    private TextView destaqueRelatorio;
    private TextView resumoRelatorio;
    private TextView avisoResumoRelatorio;
    private TextView estadoRelatorio;
    private TextView tituloPassagensRelatorio;
    private TextView tituloPermanenciaRelatorio;
    private TextView tituloDistribuicao;
    private TextView resumoDistribuicao;
    private LinearLayout graficoDistribuicao;
    private LinearLayout graficoPassagens;
    private LinearLayout graficoPermanencia;
    private Button botaoAtivarBluetooth;
    private TextView valorPresentes;
    private TextView valorAlertas;
    private TextView valorAtendidas;
    private TextView valorMedio;
    private TextView estadoOperacao;
    private Button botaoSono;
    private Button botaoUsarAvulsa;
    private LinearLayout listaPresentes;
    private LinearLayout listaHistorico;
    private LinearLayout listaZonas;
    private LinearLayout faixaSobra;
    private TextView textoSobra;
    private TextView linhaAcao;
    private Button botaoGaveta;
    private TextView corpoGaveta;
    private final List<String> codigosDeZona = new ArrayList<String>();
    private final List<View> controlesBloqueadosDuranteSono = new ArrayList<View>();
    private boolean gavetaAberta;
    private boolean detalhesRelatorioAbertos;
    private boolean evolucaoRelatorioAberta;
    private boolean emEstatisticas;
    private Button botaoInicio;
    private boolean configurandoSeletores;
    private String ultimaAcao = "(nenhuma tecla apertada)";
    private static final int PEDIDO_PERMISSOES_BLUETOOTH = 7302;
    private final Handler atualizadorTela = new Handler(Looper.getMainLooper());
    private final Runnable atualizarRelatorio = new Runnable() {
        @Override
        public void run() {
            redesenhar();
            atualizadorTela.postDelayed(this, ServicoLeituraBluetooth.INTERVALO_AMOSTRA_MS);
        }
    };

    @Override
    protected void onCreate(Bundle estadoSalvo) {
        super.onCreate(estadoSalvo);
        operacao = ((EcoAplicacao) getApplication()).operacao();
        setContentView(montarTela());
        montarSeletorDeZonas();
        montarSeletoresRelatorio();
        redesenhar();
    }

    /**
     * Religar o relogio ao voltar para a frente e a unica defesa que a casca tem
     * contra o API 26+ parar o servico em segundo plano: quem devolve o
     * batimento e a volta do lojista, nao uma notificacao que ainda nao foi
     * escolhida (V-68). A ligacao passa pela mesma guarda do plugin: com a tela
     * apagada ou trancada o Android (API 31+) derruba o processo ao recusar o
     * servico, entao o relogio fica para a proxima vez que a tela volta.
     */
    @Override
    protected void onResume() {
        super.onResume();
        ServicoTurnoLocal.ligarSePermitido(this, this);
        PoliticaDeLeituraBluetooth.Decisao decisao = PoliticaDeLeituraBluetooth.decidir(
                operacao.fonteCobertura() == RelatorioCobertura.Fonte.BLUETOOTH,
                operacao.leituraBluetoothDesejada(), operacao.bluetoothAtivo(),
                temPermissoesBluetooth(), operacao.radioBluetoothLigado());
        if (decisao == PoliticaDeLeituraBluetooth.Decisao.INICIAR) {
            iniciarServicoBluetooth();
        } else if (decisao == PoliticaDeLeituraBluetooth.Decisao.PARAR) {
            stopService(new Intent(this, ServicoLeituraBluetooth.class));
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
        atualizadorTela.removeCallbacks(atualizarRelatorio);
        atualizadorTela.postDelayed(atualizarRelatorio, ServicoLeituraBluetooth.INTERVALO_AMOSTRA_MS);
        redesenhar();
    }

    @Override
    protected void onPause() {
        atualizadorTela.removeCallbacks(atualizarRelatorio);
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (emEstatisticas) {
            botaoInicio.performClick();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    public void onRequestPermissionsResult(int codigo, String[] permissoes, int[] resultados) {
        super.onRequestPermissionsResult(codigo, permissoes, resultados);
        if (codigo != PEDIDO_PERMISSOES_BLUETOOTH) {
            return;
        }
        if (temPermissoesBluetooth()) {
            operacao.marcarLeituraBluetoothDesejada(true, System.currentTimeMillis());
            if (Build.VERSION.SDK_INT >= 30 && !temPermissaoLocalizacaoEmSegundoPlano()) {
                iniciarServicoBluetooth();
                explicarLocalizacaoEmSegundoPlano();
            } else {
                iniciarServicoBluetooth();
            }
        } else {
            operacao.marcarLeituraBluetoothDesejada(false, System.currentTimeMillis());
            operacao.informarEstadoBluetooth(
                    "Bluetooth pausado: conceda dispositivos proximos e localizacao para medir a cobertura");
        }
        redesenhar();
    }

    private void ativarBluetooth() {
        if (operacao.fonteCobertura() != RelatorioCobertura.Fonte.BLUETOOTH) {
            operacao.selecionarFonteCobertura(
                    RelatorioCobertura.Fonte.BLUETOOTH, System.currentTimeMillis());
            seletorFonteRelatorio.setSelection(0);
        }
        long agora = System.currentTimeMillis();
        if (operacao.bluetoothAtivo()) {
            stopService(new Intent(this, ServicoLeituraBluetooth.class));
            operacao.marcarBluetoothAtivo(false);
            operacao.marcarLeituraBluetoothDesejada(false, agora);
            operacao.informarEstadoBluetooth("Leitura Bluetooth pausada pelo operador");
            redesenhar();
            return;
        }
        operacao.marcarLeituraBluetoothDesejada(true, agora);
        if (!temPermissoesBluetooth()) {
            requestPermissions(permissoesBluetooth(), PEDIDO_PERMISSOES_BLUETOOTH);
            return;
        }
        if (Build.VERSION.SDK_INT >= 30 && !temPermissaoLocalizacaoEmSegundoPlano()) {
            iniciarServicoBluetooth();
            explicarLocalizacaoEmSegundoPlano();
            return;
        }
        iniciarServicoBluetooth();
        redesenhar();
    }

    private String[] permissoesBluetooth() {
        if (Build.VERSION.SDK_INT >= 31) {
            return new String[] {
                    android.Manifest.permission.BLUETOOTH_SCAN,
                    android.Manifest.permission.BLUETOOTH_CONNECT,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION,
                    android.Manifest.permission.ACCESS_FINE_LOCATION
            };
        }
        if (Build.VERSION.SDK_INT == 29) {
            return new String[] {
                    android.Manifest.permission.ACCESS_COARSE_LOCATION,
                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
            };
        }
        return new String[] {
                android.Manifest.permission.ACCESS_COARSE_LOCATION,
                android.Manifest.permission.ACCESS_FINE_LOCATION
        };
    }

    private boolean temPermissoesBluetooth() {
        String[] permissoes = permissoesBluetooth();
        for (String permissao : permissoes) {
            if (android.Manifest.permission.ACCESS_BACKGROUND_LOCATION.equals(permissao)) {
                continue;
            }
            if (checkSelfPermission(permissao) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    private void iniciarServicoBluetooth() {
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(new Intent(this, ServicoLeituraBluetooth.class));
        } else {
            startService(new Intent(this, ServicoLeituraBluetooth.class));
        }
    }

    private boolean temPermissaoLocalizacaoEmSegundoPlano() {
        return Build.VERSION.SDK_INT < 29 || checkSelfPermission(
                android.Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    private void explicarLocalizacaoEmSegundoPlano() {
        operacao.informarEstadoBluetooth(
                "Varredura ativa; Android pode limitar leituras em segundo plano sem localizacao permanente");
        new AlertDialog.Builder(this)
                .setTitle("Leitura durante o dia")
                .setMessage("Para manter a observacao Bluetooth quando a tela nao estiver aberta, permita "
                        + "localizacao em segundo plano nas configuracoes. Sem isso, o Android pode limitar "
                        + "as leituras; o app continua utilizavel.")
                .setPositiveButton("Abrir configuracoes", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Intent configuracoes = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + getPackageName()));
                        startActivity(configuracoes);
                    }
                })
                .setNegativeButton("Continuar", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        iniciarServicoBluetooth();
                        redesenhar();
                    }
                })
                .show();
    }

    // ------------------------------------------------------------------ montagem

    private View montarTela() {
        LinearLayout coluna = new LinearLayout(this);
        coluna.setOrientation(LinearLayout.VERTICAL);
        int margem = dp(14);
        coluna.setPadding(margem, margem, margem, margem);
        final LinearLayout areaOperacao = new LinearLayout(this);
        areaOperacao.setOrientation(LinearLayout.VERTICAL);
        areaOperacao.setTag("eco:area:operacao");
        final LinearLayout areaEstatisticas = new LinearLayout(this);
        areaEstatisticas.setOrientation(LinearLayout.VERTICAL);
        areaEstatisticas.setTag("eco:area:estatisticas");
        areaEstatisticas.setVisibility(View.GONE);

        areaOperacao.addView(marcador(FLUXO, "eco:fluxo", true, TEXTO_CAPTION));

        estadoOperacao = marcador(ESTADO_ACORDADO, "eco:estado:operacao", true, TEXTO_CORPO);
        estadoOperacao.setPadding(0, dp(8), 0, dp(4));
        estadoOperacao.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        areaOperacao.addView(estadoOperacao);
        botaoSono = new Button(this);
        botaoSono.setTag("eco:botao:sono");
        botaoSono.setMinHeight(dp(48));
        botaoSono.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXTO_CORPO);
        botaoSono.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                alternarSono();
            }
        });
        areaOperacao.addView(botaoSono);

        seletorZona = new Spinner(this);
        seletorZona.setTag("eco:seletor:zona");
        seletorZona.setMinimumHeight(dp(48));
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

        areaEstatisticas.addView(marcador(TITULO_RELATORIO, "eco:relatorio:titulo", true, TEXTO_CORPO));
        LinearLayout seletoresRelatorio = new LinearLayout(this);
        seletoresRelatorio.setOrientation(LinearLayout.HORIZONTAL);
        seletorPeriodoRelatorio = new Spinner(this);
        seletorPeriodoRelatorio.setTag("eco:relatorio:periodo");
        seletorPeriodoRelatorio.setMinimumHeight(dp(48));
        seletorFonteRelatorio = new Spinner(this);
        seletorFonteRelatorio.setTag("eco:relatorio:fonte");
        seletorFonteRelatorio.setMinimumHeight(dp(48));
        seletoresRelatorio.addView(seletorPeriodoRelatorio,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        seletoresRelatorio.addView(seletorFonteRelatorio,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        areaEstatisticas.addView(seletoresRelatorio);

        intervaloRelatorio = marcador("", "eco:relatorio:intervalo", false, TEXTO_CORPO);
        areaEstatisticas.addView(intervaloRelatorio);

        botaoAtivarBluetooth = new Button(this);
        botaoAtivarBluetooth.setTag("eco:relatorio:ativar-bluetooth");
        botaoAtivarBluetooth.setText("Ativar leitura Bluetooth");
        botaoAtivarBluetooth.setMinHeight(dp(48));
        botaoAtivarBluetooth.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                ativarBluetooth();
            }
        });
        destaqueRelatorio = marcador("", "eco:relatorio:destaque", true, TEXTO_CARTAO);
        resumoRelatorio = marcador("", "eco:relatorio:resumo", false, TEXTO_CORPO);
        avisoResumoRelatorio = marcador("", "eco:relatorio:aviso", false, TEXTO_CAPTION);
        estadoRelatorio = marcador("", "eco:relatorio:estado", false, TEXTO_CAPTION);
        estadoRelatorio.setVisibility(View.GONE);
        final Button detalhesRelatorio = new Button(this);
        detalhesRelatorio.setTag("eco:relatorio:detalhes");
        detalhesRelatorio.setText("Entenda os dados (abrir)");
        detalhesRelatorio.setMinHeight(dp(48));
        detalhesRelatorio.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                detalhesRelatorioAbertos = !detalhesRelatorioAbertos;
                estadoRelatorio.setVisibility(detalhesRelatorioAbertos ? View.VISIBLE : View.GONE);
                detalhesRelatorio.setText(detalhesRelatorioAbertos
                        ? "Entenda os dados (fechar)" : "Entenda os dados (abrir)");
            }
        });
        graficoPassagens = new LinearLayout(this);
        graficoPassagens.setOrientation(LinearLayout.VERTICAL);
        graficoPassagens.setTag("eco:relatorio:grafico:passagens");
        graficoPermanencia = new LinearLayout(this);
        graficoPermanencia.setOrientation(LinearLayout.VERTICAL);
        graficoPermanencia.setTag("eco:relatorio:grafico:permanencia");
        areaEstatisticas.addView(destaqueRelatorio);
        areaEstatisticas.addView(avisoResumoRelatorio);
        areaEstatisticas.addView(botaoAtivarBluetooth);
        areaEstatisticas.addView(resumoRelatorio);
        tituloPassagensRelatorio = marcador(ROTULO_PASSAGENS,
                "eco:relatorio:titulo:passagens", true, TEXTO_CAPTION);
        tituloDistribuicao = marcador("", "eco:relatorio:distribuicao:titulo", true, TEXTO_CORPO);
        resumoDistribuicao = marcador("", "eco:relatorio:distribuicao:resumo", false, TEXTO_CORPO);
        graficoDistribuicao = new LinearLayout(this);
        graficoDistribuicao.setOrientation(LinearLayout.VERTICAL);
        graficoDistribuicao.setTag("eco:relatorio:distribuicao:grafico");
        areaEstatisticas.addView(tituloDistribuicao);
        areaEstatisticas.addView(resumoDistribuicao);
        areaEstatisticas.addView(graficoDistribuicao);
        final Button evolucaoRelatorio = new Button(this);
        evolucaoRelatorio.setTag("eco:relatorio:evolucao");
        evolucaoRelatorio.setText("Ver evolucao por faixa");
        evolucaoRelatorio.setMinHeight(dp(48));
        evolucaoRelatorio.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                evolucaoRelatorioAberta = !evolucaoRelatorioAberta;
                int visibilidade = evolucaoRelatorioAberta ? View.VISIBLE : View.GONE;
                tituloPassagensRelatorio.setVisibility(visibilidade);
                graficoPassagens.setVisibility(visibilidade);
                tituloPermanenciaRelatorio.setVisibility(visibilidade);
                graficoPermanencia.setVisibility(visibilidade);
                evolucaoRelatorio.setText(evolucaoRelatorioAberta
                        ? "Ocultar evolucao por faixa" : "Ver evolucao por faixa");
            }
        });
        areaEstatisticas.addView(evolucaoRelatorio);
        tituloPassagensRelatorio.setVisibility(View.GONE);
        graficoPassagens.setVisibility(View.GONE);
        areaEstatisticas.addView(tituloPassagensRelatorio);
        areaEstatisticas.addView(graficoPassagens);
        tituloPermanenciaRelatorio = marcador(ROTULO_MEDIA_RELATORIO,
                "eco:relatorio:titulo:permanencia", true, TEXTO_CAPTION);
        tituloPermanenciaRelatorio.setVisibility(View.GONE);
        graficoPermanencia.setVisibility(View.GONE);
        areaEstatisticas.addView(tituloPermanenciaRelatorio);
        areaEstatisticas.addView(graficoPermanencia);
        areaEstatisticas.addView(detalhesRelatorio);
        areaEstatisticas.addView(estadoRelatorio);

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
        areaOperacao.addView(primeiraLinha);
        areaOperacao.addView(segundaLinha);

        areaOperacao.addView(marcador(SECAO_PRESENTES, "eco:secao:presentes", true, TEXTO_CORPO));
        listaPresentes = new LinearLayout(this);
        listaPresentes.setOrientation(LinearLayout.VERTICAL);
        listaPresentes.setTag("eco:lista:presentes");
        areaOperacao.addView(listaPresentes);

        areaOperacao.addView(marcador(SECAO_HISTORICO, "eco:secao:historico", true, TEXTO_CORPO));
        listaHistorico = new LinearLayout(this);
        listaHistorico.setOrientation(LinearLayout.VERTICAL);
        listaHistorico.setTag("eco:lista:historico");
        areaOperacao.addView(listaHistorico);

        areaOperacao.addView(marcador(SECAO_ZONAS, "eco:secao:zonas", true, TEXTO_CORPO));
        listaZonas = new LinearLayout(this);
        listaZonas.setOrientation(LinearLayout.VERTICAL);
        listaZonas.setTag("eco:lista:zonas");
        areaOperacao.addView(listaZonas);

        textoSobra = new TextView(this);
        textoSobra.setTag("eco:aviso:texto");
        textoSobra.setTextSize(TEXTO_CORPO);
        botaoUsarAvulsa = new Button(this);
        botaoUsarAvulsa.setTag("eco:aviso:avulsa");
        botaoUsarAvulsa.setText(ROTULO_USAR_AVULSA);
        botaoUsarAvulsa.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                usarEtiquetaAvulsa();
            }
        });
        faixaSobra = new LinearLayout(this);
        faixaSobra.setOrientation(LinearLayout.VERTICAL);
        faixaSobra.setTag("eco:aviso:sobra");
        faixaSobra.addView(textoSobra);
        faixaSobra.addView(botaoUsarAvulsa);
        controlesBloqueadosDuranteSono.add(botaoUsarAvulsa);
        areaOperacao.addView(faixaSobra);

        campoEtiqueta = new EditText(this);
        campoEtiqueta.setTag("eco:campo:etiqueta");
        // Sem texto pronto: o valor de exemplo de uma casca anterior (TAG-01)
        // virava cadastro de uma unidade que nao existe, porque o campo ia direto
        // para a tecla. Agora exemplo e so dica, e some no primeiro toque.
        campoEtiqueta.setHint(ETIQUETA_SUGESTAO + " - " + ROTULO_ETIQUETA);
        campoEtiqueta.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        campoEtiqueta.setSingleLine(true);
        campoEtiqueta.setMinHeight(dp(48));

        campoApelido = new EditText(this);
        campoApelido.setTag("eco:campo:apelido");
        campoApelido.setHint(ROTULO_APELIDO);
        campoApelido.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        campoApelido.setSingleLine(true);
        campoApelido.setMinHeight(dp(48));

        areaOperacao.addView(campoEtiqueta);
        areaOperacao.addView(campoApelido);
        areaOperacao.addView(linhaDeBotoes());

        linhaAcao = new TextView(this);
        linhaAcao.setTag("eco:linha:acao");
        linhaAcao.setTextSize(TEXTO_CORPO);
        areaOperacao.addView(linhaAcao);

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
        areaOperacao.addView(botaoGaveta);
        areaOperacao.addView(corpoGaveta);

        TextView rodape = new TextView(this);
        rodape.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXTO_CAPTION);
        FaixaDeAviso.aplicarMarca(rodape);
        areaOperacao.addView(rodape);

        coluna.addView(areaOperacao);
        coluna.addView(areaEstatisticas);
        final ScrollView rolagem = new ScrollView(this);
        rolagem.addView(coluna);
        LinearLayout navegacao = new LinearLayout(this);
        navegacao.setOrientation(LinearLayout.HORIZONTAL);
        final Button irOperacao = new Button(this);
        final Button irEstatisticas = new Button(this);
        botaoInicio = irOperacao;
        irOperacao.setTag("eco:navegacao:operacao");
        irEstatisticas.setTag("eco:navegacao:estatisticas");
        irOperacao.setText("Inicio (atual)");
        irEstatisticas.setText("Estatisticas");
        irOperacao.setMinHeight(dp(48));
        irEstatisticas.setMinHeight(dp(48));
        irOperacao.setContentDescription("Inicio, selecionado");
        irEstatisticas.setContentDescription("Estatisticas");
        irOperacao.setSelected(true);
        irOperacao.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                areaOperacao.setVisibility(View.VISIBLE);
                areaEstatisticas.setVisibility(View.GONE);
                emEstatisticas = false;
                irOperacao.setSelected(true);
                irEstatisticas.setSelected(false);
                irOperacao.setText("Inicio (atual)");
                irEstatisticas.setText("Estatisticas");
                irOperacao.setContentDescription("Inicio, selecionado");
                irEstatisticas.setContentDescription("Estatisticas");
                rolagem.scrollTo(0, 0);
            }
        });
        irEstatisticas.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View origem) {
                areaOperacao.setVisibility(View.GONE);
                areaEstatisticas.setVisibility(View.VISIBLE);
                emEstatisticas = true;
                irOperacao.setSelected(false);
                irEstatisticas.setSelected(true);
                irOperacao.setText("Inicio");
                irEstatisticas.setText("Estatisticas (atual)");
                irOperacao.setContentDescription("Inicio");
                irEstatisticas.setContentDescription("Estatisticas, selecionada");
                rolagem.scrollTo(0, 0);
            }
        });
        navegacao.addView(irOperacao,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        navegacao.addView(irEstatisticas,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.addView(navegacao);
        raiz.addView(rolagem, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return raiz;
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
        controlesBloqueadosDuranteSono.add(botao);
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

        redesenharRelatorio(agora);

        boolean dormindo = painel.estaDormindo();
        estadoOperacao.setText(dormindo
                ? ESTADO_DORMINDO
                : ESTADO_ACORDADO);
        botaoSono.setText(dormindo ? ROTULO_ACORDAR : ROTULO_DORMIR);
        botaoSono.setContentDescription(dormindo
                ? DESCRICAO_ACORDAR
                : DESCRICAO_DORMIR);
        campoEtiqueta.setEnabled(!dormindo);
        campoApelido.setEnabled(!dormindo);
        for (View controle : controlesBloqueadosDuranteSono) {
            controle.setEnabled(!dormindo);
        }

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

    private void montarSeletoresRelatorio() {
        configurandoSeletores = true;
        ArrayAdapter<String> periodos = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, new String[] { "Dia", "Semana", "Mes" });
        periodos.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        seletorPeriodoRelatorio.setAdapter(periodos);
        ArrayAdapter<String> fontes = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, new String[] { FONTE_BLUETOOTH, FONTE_WIFI });
        fontes.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        seletorFonteRelatorio.setAdapter(fontes);
        seletorFonteRelatorio.setSelection(
                operacao.fonteCobertura() == RelatorioCobertura.Fonte.WIFI ? 1 : 0);
        configurandoSeletores = false;
        seletorPeriodoRelatorio.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> pai, View vista, int posicao, long id) {
                TelaOperacaoLocal.this.redesenhar();
            }

            @Override
            public void onNothingSelected(AdapterView<?> pai) {
                TelaOperacaoLocal.this.redesenhar();
            }
        });
        seletorFonteRelatorio.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> pai, View vista, int posicao, long id) {
                if (configurandoSeletores) {
                    return;
                }
                RelatorioCobertura.Fonte fonte = posicao == 1
                        ? RelatorioCobertura.Fonte.WIFI : RelatorioCobertura.Fonte.BLUETOOTH;
                if (fonte == operacao.fonteCobertura()) {
                    redesenhar();
                    return;
                }
                operacao.selecionarFonteCobertura(fonte, System.currentTimeMillis());
                if (fonte == RelatorioCobertura.Fonte.BLUETOOTH) {
                    ativarBluetooth();
                } else {
                    stopService(new Intent(TelaOperacaoLocal.this, ServicoLeituraBluetooth.class));
                    operacao.informarEstadoBluetooth("Bluetooth desligado pelo modo Wi-Fi selecionado");
                }
                redesenhar();
            }

            @Override
            public void onNothingSelected(AdapterView<?> pai) {
                redesenhar();
            }
        });
    }

    private void redesenharRelatorio(long referencia) {
        RelatorioCobertura.Periodo periodo = periodoRelatorio();
        long[] intervalo = RelatorioCobertura.intervalo(periodo, referencia, operacao.fusoAtual());
        SimpleDateFormat formato = new SimpleDateFormat("dd/MM/yyyy HH:mm Z", Locale.ROOT);
        formato.setTimeZone(operacao.fusoAtual());
        String nomePeriodo = periodo == RelatorioCobertura.Periodo.DIA ? "Ultimas 24 horas"
                : periodo == RelatorioCobertura.Periodo.SEMANA ? "Semana atual" : "Mes atual";
        intervaloRelatorio.setText(nomePeriodo + ": " + formato.format(new Date(intervalo[0]))
                + " ate " + formato.format(new Date(intervalo[1])));
        String faixa = periodo == RelatorioCobertura.Periodo.DIA ? "hora" : "dia";
        tituloDistribuicao.setText(seletorFonteRelatorio.getSelectedItemPosition() == 1
                ? "Distribuicao do pico de clientes por " + faixa
                : "Distribuicao de passagens por " + faixa);
        resumoDistribuicao.setText("Distribuicao indisponivel: sem faixas completas com amostras.");
        graficoDistribuicao.removeAllViews();
        if (seletorFonteRelatorio.getSelectedItemPosition() == 1) {
            tituloPassagensRelatorio.setText("Pico de clientes conectados");
            tituloPermanenciaRelatorio.setText("Permanencia individual");
            destaqueRelatorio.setText("Sem dados do roteador");
            avisoResumoRelatorio.setText(
                    "Contagem agregada de dispositivos; nao identifica pessoas nem filtra zonas.");
            botaoAtivarBluetooth.setVisibility(View.GONE);
            graficoPermanencia.removeAllViews();
            graficoPermanencia.addView(marcador(SEM_MEDIA_WIFI,
                    "eco:relatorio:sem-media", false, TEXTO_CAPTION));
            EstadoWifiLocal estado = operacao.estadoWifiLocal();
            String estadoRadio = !estado.radioLigado ? "radio desligado"
                    : estado.conectado ? "aparelho conectado" : "radio ligado, sem conexao";
            try {
                RelatorioCobertura.Resultado resultado = operacao.relatorioWifi(periodo, referencia);
                desenharDistribuicao(resultado);
                if (resultado.amostrasWifi > 0) {
                    destaqueRelatorio.setText(resultado.picoEstacoesWifi + " clientes no pico");
                    String mediaWifi = resultado.temPermanenciaMediaEstimada()
                            ? FormatadorTempo.deMs(resultado.permanenciaMediaEstimadaMs)
                            : "indisponivel sem entradas agregadas";
                    resumoRelatorio.setText("Novas conexoes: " + resultado.totalPassagens
                            + " | permanencia estimada: " + mediaWifi);
                    estadoRelatorio.setText("Wi-Fi do aparelho: " + estadoRadio
                            + " | fonte agregada do roteador ativa; radios nao sao alterados pelo app");
                    desenharGraficoWifi(resultado);
                    if (resultado.temPermanenciaMediaEstimada()) {
                        tituloPermanenciaRelatorio.setText("Permanencia estimada (roteador)");
                        desenharGraficoPermanencia(resultado);
                    }
                } else {
                    resumoRelatorio.setText(RESUMO_WIFI_INDISPONIVEL);
                    estadoRelatorio.setText("Wi-Fi do aparelho: " + estadoRadio + " | "
                            + WIFI_SEM_HISTORICO + "; radios nao sao alterados pelo app");
                    graficoPassagens.removeAllViews();
                    graficoPassagens.addView(marcador(SEM_AMOSTRAS_WIFI,
                            "eco:relatorio:sem-wifi", false, TEXTO_CAPTION));
                }
            } catch (IOException e) {
                destaqueRelatorio.setText("Dados do roteador indisponiveis");
                resumoRelatorio.setText("Falha na consulta ao roteador: " + e.getMessage());
                estadoRelatorio.setText("A operacao local continua; revise a integracao Wi-Fi.");
                graficoPassagens.removeAllViews();
                graficoPassagens.addView(marcador("Consulta indisponivel",
                        "eco:relatorio:sem-wifi", false, TEXTO_CAPTION));
            }
            return;
        }

        tituloPassagensRelatorio.setText(ROTULO_PASSAGENS);
        tituloPermanenciaRelatorio.setText("Permanencia media Bluetooth");
        botaoAtivarBluetooth.setVisibility(View.VISIBLE);
        botaoAtivarBluetooth.setText(operacao.bluetoothAtivo() ? "Pausar leitura Bluetooth"
                : operacao.leituraBluetoothDesejada() ? "Retomar leitura Bluetooth"
                        : "Ativar leitura Bluetooth");
        botaoAtivarBluetooth.setContentDescription(operacao.bluetoothAtivo()
                ? "Pausar observacao Bluetooth"
                : operacao.leituraBluetoothDesejada()
                        ? "Retomar observacao Bluetooth"
                        : "Solicitar permissao e iniciar observacao Bluetooth");
        RelatorioCobertura.Resultado resultado = operacao.relatorioBluetooth(
                periodo, zonaSelecionada(), referencia);
        desenharDistribuicao(resultado);
        boolean haAmostras = false;
        for (RelatorioCobertura.Ponto ponto : resultado.pontos) {
            if (ponto.amostrasBluetooth > 0) {
                haAmostras = true;
                break;
            }
        }
        destaqueRelatorio.setText(!haAmostras && resultado.totalPassagens == 0
                ? "Sem dados de passagens" : resultado.totalPassagens + " passagens detectadas");
        avisoResumoRelatorio.setText(
                "Contagem aproximada; uma passagem pode ser contada mais de uma vez."
                        + " A leitura por radio nao filtra zonas.");
        String media = resultado.temPermanenciaMediaEstimada()
                ? FormatadorTempo.deMs(resultado.permanenciaMediaEstimadaMs)
                : resultado.temTempoMedio() ? FormatadorTempo.deMs(resultado.tempoMedioMs)
                        : SEM_MEDIA_RELATORIO;
        String medida = resultado.temPermanenciaMediaEstimada()
                ? "Permanencia estimada" : ROTULO_MEDIA_RELATORIO;
        String resumo = medida + ": " + media;
        if (!resultado.temPermanenciaMediaEstimada() && resultado.saidasInferidas > 0) {
            resumo += " | saidas inferidas fora da media: " + resultado.saidasInferidas;
        }
        resumoRelatorio.setText(resumo);
        String estadoBluetooth = operacao.estadoBluetooth();
        if (!operacao.bluetoothAtivo() && "Bluetooth ainda nao iniciado".equals(estadoBluetooth)) {
            estadoBluetooth = "Toque em Ativar leitura para iniciar";
        }
        estadoRelatorio.setText(estadoBluetooth + " | " + AVISO_BLUETOOTH
                + " Radios do aparelho nao sao alterados pelo app.");
        desenharGraficoPassagens(resultado);
        desenharGraficoPermanencia(resultado);
    }

    private void desenharDistribuicao(RelatorioCobertura.Resultado resultado) {
        RelatorioCobertura.DistribuicaoFaixas dados = resultado.distribuicao(operacao.fusoAtual());
        String base = "Faixas completas com amostras: " + dados.faixasUsadas + "/" + dados.faixasTotais
                + ". A coleta em uma faixa pode ser parcial.";
        if (!dados.temDados()) {
            resumoDistribuicao.setText(base + " Distribuicao indisponivel.");
            return;
        }
        String valores = "Minimo " + dados.minimo + " | Q1 " + numero(dados.primeiroQuartil)
                + " | Mediana " + numero(dados.mediana) + " | Q3 " + numero(dados.terceiroQuartil)
                + " | Maximo " + dados.maximo + " | Media " + numero(dados.media);
        resumoDistribuicao.setText(base + "\n" + valores
                + "\nQ1, mediana e Q3 dividem os valores em quatro partes; triangulo: media."
                + " Valores arredondados a 2 casas.");
        GraficoCaixa grafico = new GraficoCaixa(dados);
        grafico.setContentDescription(valores);
        graficoDistribuicao.addView(grafico,
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));
    }

    private static String numero(double valor) {
        return String.format(new Locale("pt", "BR"), "%.2f", valor);
    }

    private final class GraficoCaixa extends View {
        private final RelatorioCobertura.DistribuicaoFaixas dados;
        private final Paint tinta = new Paint(Paint.ANTI_ALIAS_FLAG);

        GraficoCaixa(RelatorioCobertura.DistribuicaoFaixas dados) {
            super(TelaOperacaoLocal.this);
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
            tinta.setColor(resumoDistribuicao.getCurrentTextColor());
            tinta.setStyle(Paint.Style.STROKE);
            tinta.setStrokeWidth(dp(2));
            canvas.drawLine(minimo, centro, maximo, centro, tinta);
            canvas.drawLine(minimo, centro - dp(8), minimo, centro + dp(8), tinta);
            canvas.drawLine(maximo, centro - dp(8), maximo, centro + dp(8), tinta);
            canvas.drawRect(q1, centro - dp(12), q3, centro + dp(12), tinta);
            canvas.drawLine(mediana, centro - dp(12), mediana, centro + dp(12), tinta);
            tinta.setStyle(Paint.Style.FILL);
            Path marcadorMedia = new Path();
            marcadorMedia.moveTo(media, centro - dp(21));
            marcadorMedia.lineTo(media - dp(5), centro - dp(15));
            marcadorMedia.lineTo(media + dp(5), centro - dp(15));
            marcadorMedia.close();
            canvas.drawPath(marcadorMedia, tinta);
        }

        private float posicao(double valor, float esquerda, float largura) {
            if (dados.minimo == dados.maximo) {
                return esquerda + largura / 2f;
            }
            return esquerda + (float) ((valor - dados.minimo) / (dados.maximo - dados.minimo)) * largura;
        }
    }

    private void desenharGraficoWifi(RelatorioCobertura.Resultado resultado) {
        graficoPassagens.removeAllViews();
        int maximo = Math.max(1, resultado.picoEstacoesWifi);
        for (RelatorioCobertura.Ponto ponto : resultado.pontos) {
            LinearLayout linha = new LinearLayout(this);
            linha.setOrientation(LinearLayout.HORIZONTAL);
            linha.setTag("eco:relatorio:linha:passagens");
            TextView rotulo = marcador(ponto.rotulo, null, false, TEXTO_CAPTION);
            linha.addView(rotulo, new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
            ProgressBar barra = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            barra.setMax(maximo);
            barra.setProgress(ponto.picoEstacoesWifi);
            barra.setContentDescription(ponto.rotulo + ": " + ponto.picoEstacoesWifi
                    + " clientes conectados");
            linha.addView(barra, new LinearLayout.LayoutParams(0, dp(24), 1f));
            linha.addView(marcador(String.valueOf(ponto.picoEstacoesWifi), null, false, TEXTO_CAPTION),
                    new LinearLayout.LayoutParams(dp(36), ViewGroup.LayoutParams.WRAP_CONTENT));
            graficoPassagens.addView(linha);
        }
    }

    private void desenharGraficoPassagens(RelatorioCobertura.Resultado resultado) {
        graficoPassagens.removeAllViews();
        int maximo = 1;
        for (RelatorioCobertura.Ponto ponto : resultado.pontos) {
            maximo = Math.max(maximo, ponto.passagens);
        }
        for (RelatorioCobertura.Ponto ponto : resultado.pontos) {
            LinearLayout linha = new LinearLayout(this);
            linha.setOrientation(LinearLayout.HORIZONTAL);
            linha.setTag("eco:relatorio:linha:passagens");
            TextView rotulo = marcador(ponto.rotulo, null, false, TEXTO_CAPTION);
            linha.addView(rotulo, new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
            ProgressBar barra = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            barra.setMax(maximo);
            barra.setProgress(ponto.passagens);
            barra.setContentDescription(ponto.rotulo + ": " + ponto.passagens + " passagens");
            linha.addView(barra, new LinearLayout.LayoutParams(0, dp(24), 1f));
            TextView valor = marcador(String.valueOf(ponto.passagens), null, false, TEXTO_CAPTION);
            linha.addView(valor, new LinearLayout.LayoutParams(dp(36), ViewGroup.LayoutParams.WRAP_CONTENT));
            graficoPassagens.addView(linha);
        }
    }

    private void desenharGraficoPermanencia(RelatorioCobertura.Resultado resultado) {
        graficoPermanencia.removeAllViews();
        long maximo = 1L;
        for (RelatorioCobertura.Ponto ponto : resultado.pontos) {
            long valor = ponto.temPermanenciaMediaEstimada()
                    ? ponto.permanenciaMediaEstimadaMs : ponto.tempoMedioMs;
            maximo = Math.max(maximo, valor);
        }
        for (RelatorioCobertura.Ponto ponto : resultado.pontos) {
            LinearLayout linha = new LinearLayout(this);
            linha.setOrientation(LinearLayout.HORIZONTAL);
            linha.setTag("eco:relatorio:linha:permanencia");
            TextView rotulo = marcador(ponto.rotulo, null, false, TEXTO_CAPTION);
            linha.addView(rotulo, new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
            ProgressBar barra = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            barra.setMax(100);
            long duracaoMedida = ponto.temPermanenciaMediaEstimada()
                    ? ponto.permanenciaMediaEstimadaMs : ponto.tempoMedioMs;
            boolean temValor = ponto.temPermanenciaMediaEstimada() || ponto.temTempoMedio();
            barra.setProgress(temValor ? (int) Math.min(100L, duracaoMedida * 100L / maximo) : 0);
            String texto = temValor ? FormatadorTempo.deMs(duracaoMedida) : "-";
            String tipo = ponto.temPermanenciaMediaEstimada() ? " de permanencia estimada"
                    : " de permanencia media confirmada";
            barra.setContentDescription(ponto.rotulo + ": " + texto + tipo);
            linha.addView(barra, new LinearLayout.LayoutParams(0, dp(24), 1f));
            TextView valor = marcador(texto, "eco:relatorio:valor:permanencia", false, TEXTO_CAPTION);
            linha.addView(valor, new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
            graficoPermanencia.addView(linha);
        }
    }

    private RelatorioCobertura.Periodo periodoRelatorio() {
        int posicao = seletorPeriodoRelatorio.getSelectedItemPosition();
        if (posicao == 1) {
            return RelatorioCobertura.Periodo.SEMANA;
        }
        if (posicao == 2) {
            return RelatorioCobertura.Periodo.MES;
        }
        return RelatorioCobertura.Periodo.DIA;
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
            saida.setEnabled(!operacao.estaDormindo());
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

    private void alternarSono() {
        long agora = System.currentTimeMillis();
        agir(operacao.estaDormindo() ? operacao.acordar(agora) : operacao.dormir(agora));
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
