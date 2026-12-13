// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.aparelho;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.json.JSONObject;

import br.com.caracore.eco.atualizacao.AvisoDeNovidade;
import br.com.caracore.eco.atualizacao.ResultadoDaConferencia;
import br.com.caracore.eco.dominio.CalibragemDosRadios;
import br.com.caracore.eco.dominio.EstadoDaLeitura;
import br.com.caracore.eco.dominio.FilaDeCalibragem;
import br.com.caracore.eco.dominio.EstadoDosRadios;
import br.com.caracore.eco.dominio.FonteDeCalibragem;
import br.com.caracore.eco.dominio.PerfilDeCalibragem;
import br.com.caracore.eco.dominio.PerfilDeSinalUsb;
import br.com.caracore.eco.dominio.PonteDeSinalUsb;
import br.com.caracore.eco.dominio.PoliticaDeLeituraBluetooth;
import br.com.caracore.eco.dominio.RelatorioCobertura;

@CapacitorPlugin(
        name = "EcoCoverage",
        permissions = {
                @Permission(
                        alias = "nearby",
                        strings = { Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT }),
                @Permission(alias = "location", strings = { Manifest.permission.ACCESS_FINE_LOCATION })
        })
public final class EcoCoveragePlugin extends Plugin {

    @Override
    protected void handleOnResume() {
        ServicoTurnoLocal.ligarSePermitido(getContext(), getActivity());
        retomarBluetooth();
    }

    @PluginMethod
    public void getDashboard(PluginCall call) {
        getActivity().runOnUiThread(() -> resolverFonte(call));
    }

    @PluginMethod
    public void setSource(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            String sourceName = call.getString("source");
            if (sourceName == null) {
                call.reject("A fonte de cobertura e obrigatoria.", "SOURCE_REQUIRED");
                return;
            }
            try {
                periodo(call.getString("period"));
                RelatorioCobertura.Fonte fonte = RelatorioCobertura.Fonte.valueOf(
                        sourceName.trim().toUpperCase(Locale.ROOT));
                OperacaoLocal operacao = operacao();
                long agora = System.currentTimeMillis();
                operacao.selecionarFonteCobertura(fonte, agora);
                if (fonte == RelatorioCobertura.Fonte.WIFI) {
                    // Trocar de fonte nao e pedir para parar de ler. A vontade gravada
                    // fica onde estava e volta com o Bluetooth na frente; o que para
                    // agora e o servico, porque a fila de leitura passou a ser a rede.
                    pararBluetooth(operacao);
                    operacao.informarEstadoBluetooth("Leitura Bluetooth pausada: fonte Wi-Fi selecionada");
                    // Primeira escuta imediata, sem esperar a proxima batida do turno.
                    // Devolve em milissegundos: quem ouve a janela e o fio "eco-rede".
                    operacao.baterLeituraRede(agora);
                    resolverFonte(call);
                } else {
                    operacao.marcarLeituraBluetoothDesejada(true, agora);
                    solicitarPermissoesBluetooth(call);
                }
            } catch (IllegalArgumentException | IllegalStateException e) {
                call.reject("Nao foi possivel selecionar a fonte e o periodo.", "SOURCE_CHANGE_FAILED", e);
            }
        });
    }

    @PluginMethod
    public void setBluetoothActive(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            Boolean active = call.getBoolean("active");
            if (active == null) {
                call.reject("O estado ativo/inativo e obrigatorio.", "ACTIVE_REQUIRED");
                return;
            }
            try {
                periodo(call.getString("period"));
                OperacaoLocal operacao = operacao();
                long agora = System.currentTimeMillis();
                operacao.marcarLeituraBluetoothDesejada(active, agora);
                if (!active) {
                    pararBluetooth(operacao);
                    operacao.informarEstadoBluetooth("Leitura Bluetooth pausada pelo operador");
                    resolverFonte(call);
                } else {
                    operacao.selecionarFonteCobertura(RelatorioCobertura.Fonte.BLUETOOTH, agora);
                    solicitarPermissoesBluetooth(call);
                }
            } catch (IllegalArgumentException | IllegalStateException e) {
                call.reject("Nao foi possivel alterar a leitura Bluetooth.", "BLUETOOTH_STATE_FAILED", e);
            }
        });
    }

    @PluginMethod
    public void refresh(PluginCall call) {
        getDashboard(call);
    }

    /**
     * Grava a calibragem que a loja escreveu na tela.
     *
     * A porta nao decide faixa nenhuma: ela traduz o JSON em texto e entrega as chaves para
     * o dominio, que e o unico lugar onde o chao e o topo estao escritos. Chave que nao e da
     * calibragem tambem desce e e recusada la embaixo -- a tela nao e um editor de config.
     *
     * A resposta e sempre o painel inteiro, com as linhas ja recalculadas, porque uma recusa
     * em meio ao lote nao pode deixar a tela mostrando o numero que o disco recusou.
     */
    @PluginMethod
    public void setCalibragem(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            Map<String, String> pedidos = pedidosDeCalibragem(call.getData() == null ? null
                    : call.getData().optJSONObject("valores"));
            List<String> recusas;
            try {
                recusas = operacao().gravarCalibragem(pedidos);
            } catch (IllegalArgumentException | IllegalStateException e) {
                call.reject("Nao foi possivel gravar a calibragem.", "CALIBRATION_WRITE_FAILED", e);
                return;
            }
            resolverCalibragem(call, recusas);
        });
    }

    /**
     * Os valores que a tela escreveu, sempre como texto.
     *
     * O painel inteiro vem na mesma chamada (fonte, periodo, ancora), entao os ajustes vao
     * num objeto separado: sem essa separacao, um "period" que chegasse junto entraria como
     * chave de calibragem e o lote inteiro seria recusado por um motivo que a loja nao entende.
     *
     * O navegador manda numero como Double, e "45000.0" nao e uma contagem de milissegundos
     * que o dominio aceite: numero inteiro vira texto sem casa decimal, e o que tem resto
     * descreve como veio para a recusa nomear o valor. Booleano vira 0 e 1, que e como o
     * disco ja guarda todo liga/desliga da casa.
     */
    private static Map<String, String> pedidosDeCalibragem(JSONObject pedido) {
        Map<String, String> valores = new LinkedHashMap<String, String>();
        if (pedido == null) {
            return valores;
        }
        Iterator<String> chaves = pedido.keys();
        while (chaves.hasNext()) {
            String chave = chaves.next();
            if (pedido.isNull(chave)) {
                valores.put(chave, "");
                continue;
            }
            Object bruto = pedido.opt(chave);
            if (bruto instanceof Boolean) {
                valores.put(chave, ((Boolean) bruto).booleanValue() ? "1" : "0");
            } else if (bruto instanceof Number) {
                double numero = ((Number) bruto).doubleValue();
                long inteiro = (long) numero;
                valores.put(chave, numero == (double) inteiro ? String.valueOf(inteiro)
                        : String.valueOf(bruto));
            } else {
                valores.put(chave, bruto == null ? "" : String.valueOf(bruto));
            }
        }
        return valores;
    }

    private void resolverCalibragem(PluginCall call, List<String> recusas) {
        try {
            JSObject resposta = dashboard(periodo(call.getString("period")), ancoraDaChamada(call));
            resposta.put("calibragemRecusas", linhasComoArray(recusas));
            call.resolve(resposta);
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            call.reject("Nao foi possivel reler o painel depois da calibragem.", "REPORT_UNAVAILABLE", e);
        }
    }

    /**
     * O painel inteiro reescrito, com as recusas da operacao ao lado.
     *
     * A releitura faz parte do contrato: uma recusa em meio ao lote nao pode deixar a tela mostrando o
     * numero que o disco recusou, e a loja precisa ver a linha ja recalculada com o seu motivo.
     */
    private void resolverPerfis(PluginCall call, List<String> recusas) {
        try {
            JSObject resposta = dashboard(periodo(call.getString("period")), ancoraDaChamada(call));
            resposta.put("perfisRecusas", linhasComoArray(recusas));
            call.resolve(resposta);
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            call.reject("Nao foi possivel reler o painel depois do perfil.", "REPORT_UNAVAILABLE", e);
        }
    }

    /**
     * A fonte que a tela pediu, na unica palavra que o disco usa: ble, wifi, classico ou usb.
     *
     * Aceitar tambem o nome do enum criaria duas maneiras de escrever a mesma escolha numa chamada que a
     * loja pode repetir; null devolve a chamada para o recado de balcao, que nomeia as quatro palavras.
     */
    private FonteDeCalibragem fontePedida(PluginCall call) {
        return FonteDeCalibragem.deChave(call.getString("fonte"));
    }

    /**
     * Devolve o painel depois de uma limpeza, dizendo quantas ordens de apagamento sairam.
     *
     * O numero e contado como o dominio o conta: uma ordem por chave da familia, existisse a linha no disco
     * ou nao. Prometer "chaves apagadas" seria um numero chutado -- o executor nao devolve linhas tocadas.
     */
    private void resolverLimpeza(PluginCall call, FonteDeCalibragem fonte, int ordens, String campo) {
        try {
            JSObject resposta = dashboard(periodo(call.getString("period")), ancoraDaChamada(call));
            resposta.put(campo, (long) ordens);
            resposta.put("limpezaFonte", fonte.chave());
            call.resolve(resposta);
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            call.reject("Nao foi possivel reler o painel depois da limpeza.", "REPORT_UNAVAILABLE", e);
        }
    }

    /**
     * Grava os numeros que a loja escreveu no perfil de uma ou mais fontes.
     *
     * Mesma regra da calibragem dos radios: a porta traduz JSON em texto e entrega as chaves ao dominio,
     * que e o unico lugar onde a faixa de cada numero e a ordem com os vizinhos estao escritos. Chave que
     * nao e de perfil desce tambem e e recusada la embaixo, com o nome da chave na frase.
     */
    @PluginMethod
    public void setPerfis(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            Map<String, String> pedidos = pedidosDeCalibragem(call.getData() == null ? null
                    : call.getData().optJSONObject("valores"));
            List<String> recusas;
            try {
                recusas = operacao().gravarPerfis(pedidos);
            } catch (IllegalArgumentException | IllegalStateException e) {
                call.reject("Nao foi possivel gravar o perfil da fonte.", "PROFILE_WRITE_FAILED", e);
                return;
            }
            resolverPerfis(call, recusas);
        });
    }

    /**
     * Volta o perfil de uma fonte ao padrao da casa. Visita, sessao e alerta ficam onde estao.
     */
    @PluginMethod
    public void resetPerfil(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            FonteDeCalibragem fonte = fontePedida(call);
            if (fonte == null) {
                call.reject("A fonte do perfil e obrigatoria: ble, wifi, classico ou usb.",
                        "PROFILE_SOURCE_REQUIRED");
                return;
            }
            int ordens;
            try {
                ordens = operacao().restaurarPadraoDaFonte(fonte);
            } catch (IllegalArgumentException | IllegalStateException e) {
                call.reject("Nao foi possivel restaurar o perfil da fonte.", "PROFILE_RESET_FAILED", e);
                return;
            }
            resolverLimpeza(call, fonte, ordens, "perfilChavesApagadas");
        });
    }

    /**
     * Aceita a sugestao que a sondagem deixou guardada para uma fonte.
     *
     * Nao existe atalho pela porta: o que a loja aperta aqui passa pela mesma cerca do numero digitado,
     * entao uma foto antiga cujo vizinho mudou e recusada em vez de gravada pela metade.
     */
    @PluginMethod
    public void aplicarSugestao(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            FonteDeCalibragem fonte = fontePedida(call);
            if (fonte == null) {
                call.reject("A fonte da sugestao e obrigatoria: ble, wifi, classico ou usb.",
                        "PROFILE_SOURCE_REQUIRED");
                return;
            }
            List<String> recusas;
            try {
                recusas = operacao().aplicarSugestaoGuardada(fonte);
            } catch (IllegalArgumentException | IllegalStateException e) {
                call.reject("Nao foi possivel aplicar a sugestao guardada.", "SUGGESTION_APPLY_FAILED", e);
                return;
            }
            resolverPerfis(call, recusas);
        });
    }

    /**
     * Joga fora a foto da sondagem de uma fonte. O numero vigente da fonte nao e tocado.
     */
    @PluginMethod
    public void descartarSondagem(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            FonteDeCalibragem fonte = fontePedida(call);
            if (fonte == null) {
                call.reject("A fonte da sondagem e obrigatoria: ble, wifi, classico ou usb.",
                        "PROFILE_SOURCE_REQUIRED");
                return;
            }
            int ordens;
            try {
                ordens = operacao().descartarSondagem(fonte);
            } catch (IllegalArgumentException | IllegalStateException e) {
                call.reject("Nao foi possivel descartar a sondagem.", "SURVEY_DISCARD_FAILED", e);
                return;
            }
            resolverLimpeza(call, fonte, ordens, "sondagemChavesApagadas");
        });
    }

    /**
     * O teste de um clique da ponte do USB-C: pede "esta ai?" e devolve o que a placa respondeu.
     *
     * A porta nao toca o conector por fora da ponte nem inventa estado: o que vem e a resposta da maquina
     * de estados, com o nome tecnico e a palavra de balcao que o proprio dominio escreve. Sem adaptador no
     * aparelho ainda, a ponte vem sobre o transporte que nao ha e a frase diz isso -- a tela so mostra.
     */
    @PluginMethod
    public void testarPonteUsb(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            PonteDeSinalUsb ponte;
            PonteDeSinalUsb.Resultado resultado;
            try {
                ponte = operacao().ponteUsb();
                resultado = ponte.testarPonte();
            } catch (IllegalArgumentException | IllegalStateException e) {
                call.reject("Nao foi possivel testar a ponte do USB-C.", "USB_BRIDGE_FAILED", e);
                return;
            }
            JSObject resposta = new JSObject();
            resposta.put("aceito", resultado.aceito());
            resposta.put("estado", resultado.estado().name());
            resposta.put("estadoDeBalcao", ponte.nomeDoEstado());
            resposta.put("motivo", resultado.motivo());
            resposta.put("esperandoResposta", ponte.esperandoResposta());
            resposta.put("tentativasUsadas", (long) ponte.tentativasUsadas());
            resposta.put("sequenciaEnviada", (long) ponte.sequenciaEnviada());
            resposta.put("respostasForaDaEspera", (long) ponte.respostasForaDaEspera());
            resposta.put("bytesSemQuadro", (long) ponte.bytesSemQuadro());
            resposta.put("prazoLimiteMs", ponte.prazoLimiteMs());
            resposta.put("historico", linhasComoArray(ponte.historico()));
            call.resolve(resposta);
        });
    }

    @PluginMethod
    public void resetCount(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            try {
                periodo(call.getString("period"));
                OperacaoLocal operacao = operacao();
                // O pedido e da fonte que esta na frente: a outra guarda a propria
                // contagem, e o que ja foi gravado no banco permanece no banco.
                operacao.zerarContagem(operacao.fonteCobertura(), System.currentTimeMillis());
                resolverFonte(call);
            } catch (IllegalArgumentException | IllegalStateException e) {
                call.reject("Nao foi possivel zerar a contagem.", "RESET_FAILED", e);
            }
        });
    }

    private void solicitarPermissoesBluetooth(PluginCall call) {
        if (temPermissoesBluetooth()) {
            iniciarBluetooth(call);
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            requestPermissionForAliases(new String[] { "nearby", "location" }, call, "permissoesBluetoothRecebidas");
        } else {
            requestPermissionForAlias("location", call, "permissoesBluetoothRecebidas");
        }
    }

    @PermissionCallback
    private void permissoesBluetoothRecebidas(PluginCall call) {
        OperacaoLocal operacao = operacao();
        if (operacao.fonteCobertura() != RelatorioCobertura.Fonte.BLUETOOTH
                || !operacao.leituraBluetoothDesejada()) {
            resolverFonte(call);
            return;
        }
        if (!temPermissoesBluetooth()) {
            // Recusar a janela do Android nao e o lojista mandando pausar: a vontade
            // fica gravada, e o que muda na tela e o passo que falta dar.
            operacao.informarEstadoBluetooth("Permissoes recusadas. Toque em iniciar para tentar novamente.");
            call.reject("Permissoes Bluetooth ou localizacao recusadas.", "PERMISSION_DENIED");
            return;
        }
        iniciarBluetooth(call);
    }

    private boolean temPermissoesBluetooth() {
        if (getContext().checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || (getContext().checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)
                        == PackageManager.PERMISSION_GRANTED
                && getContext().checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                        == PackageManager.PERMISSION_GRANTED);
    }

    private void iniciarBluetooth(PluginCall call) {
        try {
            iniciarBluetooth();
        } catch (IllegalStateException | SecurityException e) {
            operacao().informarEstadoBluetooth("Android nao permitiu iniciar. Toque em retomar para tentar novamente.");
            call.reject("Android nao permitiu iniciar a leitura Bluetooth.", "BLUETOOTH_START_FAILED", e);
            return;
        }
        resolverFonte(call);
    }

    private void iniciarBluetooth() {
        if (operacao().bluetoothAtivo() && operacao().provaDeVidaBluetooth(System.currentTimeMillis())) {
            return;
        }
        // Servico de pe sem medida dentro do orcamento e o "tentar de novo" da pilula
        // "motor sem amostra": o pedido desce para o onStartCommand, que reposta a
        // amostragem. Sem isto o botao apareceria sem levar a lugar nenhum.
        Intent servico = new Intent(getContext(), ServicoLeituraBluetooth.class);
        operacao().informarEstadoBluetooth("Aguardando inicio da leitura Bluetooth");
        // A partir daqui o Android pode demorar uma batida para responder. Enquanto
        // isso, a tela diz que esta esperando, e nao que o operador pediu pausa.
        operacao().marcarPedidoDeInicioBluetooth(System.currentTimeMillis());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getContext().startForegroundService(servico);
        } else {
            getContext().startService(servico);
        }
    }

    private void retomarBluetooth() {
        OperacaoLocal operacao = operacao();
        boolean permissoes = temPermissoesBluetooth();
        if (!permissoes && operacao.bluetoothAtivo()) {
            pararBluetooth(operacao);
        }
        PoliticaDeLeituraBluetooth.Decisao decisao = PoliticaDeLeituraBluetooth.decidir(
                operacao.fonteCobertura() == RelatorioCobertura.Fonte.BLUETOOTH,
                operacao.leituraBluetoothDesejada(), operacao.bluetoothAtivo(), permissoes,
                operacao.radioBluetoothLigado());
        if (decisao == PoliticaDeLeituraBluetooth.Decisao.PARAR) {
            pararBluetooth(operacao);
        } else if (decisao == PoliticaDeLeituraBluetooth.Decisao.AGUARDAR_PERMISSAO) {
            operacao.informarEstadoBluetooth("Permissoes ausentes. Toque em retomar para autorizar a leitura.");
        } else if (decisao == PoliticaDeLeituraBluetooth.Decisao.RADIO_DESLIGADO) {
            // Mesmo literal que o servico usa ao encerrar e que a camada web
            // traduz com o passo que falta (ionic/src/i18n/native.ts).
            operacao.informarEstadoBluetooth("Bluetooth desligado no aparelho");
        } else if (decisao == PoliticaDeLeituraBluetooth.Decisao.INICIAR) {
            try {
                iniciarBluetooth();
            } catch (IllegalStateException | SecurityException e) {
                operacao.informarEstadoBluetooth("Android nao permitiu retomar. Tente pelo botao de leitura.");
            }
        } else if (!operacao.leituraBluetoothDesejada() && !operacao.bluetoothAtivo()
                && operacao.escolhaFeita()) {
            // So pode dizer "pausada" quem um dia pediu para ler. No aparelho onde
            // ninguem mexeu, a frase da abertura continua valendo.
            operacao.informarEstadoBluetooth("Leitura Bluetooth pausada. Toque em retomar para ler.");
        }
    }

    private void pararBluetooth(OperacaoLocal operacao) {
        getContext().stopService(new Intent(getContext(), ServicoLeituraBluetooth.class));
        operacao.marcarBluetoothAtivo(false);
    }

    private void resolverFonte(PluginCall call) {
        try {
            call.resolve(dashboard(periodo(call.getString("period")), ancoraDaChamada(call)));
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            call.reject("Nao foi possivel carregar o relatorio local.", "REPORT_UNAVAILABLE", e);
        }
    }

    /**
     * A unidade do calendario que a tela abriu, em epoch ms. Zero significa "a unidade de
     * agora": o toque desce de mes para semana e de semana para dia entregando ao relatorio
     * o mesmo instante que o relatorio devolveu no balde, entao nenhuma data e montada na
     * tela e o painel aberto nao depende do relogio do navegador.
     */
    private long ancoraDaChamada(PluginCall call) {
        Long ancora = call.getLong("anchor");
        return ancora == null || ancora.longValue() <= 0L ? 0L : ancora.longValue();
    }

    private JSObject dashboard(RelatorioCobertura.Periodo periodo, long ancoraPedida) throws IOException {
        OperacaoLocal operacao = operacao();
        RelatorioCobertura.Fonte fonte = operacao.fonteCobertura();
        long agora = System.currentTimeMillis();
        long ancora = ancoraPedida > 0L ? ancoraPedida : agora;
        RelatorioCobertura.Resultado resultado = fonte == RelatorioCobertura.Fonte.BLUETOOTH
                ? operacao.relatorioBluetooth(periodo, "", ancora)
                : operacao.relatorioWifi(periodo, ancora);
        EstadoWifiLocal wifi = operacao.estadoWifiLocal();
        boolean relogioVivo = EstadoDaLeitura.relogioVivo(agora, operacao.ultimoTickEmMs());
        // O estado de negocio que a tela mostra: cada fonte tem a sua prova de que esta
        // lendo, e o motivo nomeia o passo que falta quando nao esta. No Bluetooth a
        // prova e a ultima medida dentro do orcamento, nao o booleano de "comecou".
        EstadoDaLeitura.Veredito leitura = fonte == RelatorioCobertura.Fonte.BLUETOOTH
                ? EstadoDaLeitura.doBluetooth(operacao.leituraBluetoothDesejada(), operacao.escolhaFeita(),
                        operacao.bluetoothAtivo(), operacao.provaDeVidaBluetooth(agora),
                        temPermissoesBluetooth(), operacao.radioBluetoothLigado(),
                        operacao.aguardandoConfirmacaoDeInicio(agora))
                : EstadoDaLeitura.daRedeLocal(operacao.escutaRedeAtiva(), operacao.escutaDeRedeEmVoo(),
                        operacao.algumaJanelaDeRedeExecutada(), relogioVivo, wifi.radioLigado, wifi.conectado);

        JSObject resposta = new JSObject();
        resposta.put("source", fonte.name());
        resposta.put("period", periodo.name());
        resposta.put("anchorMs", ancora);
        resposta.put("referenceMs", agora);
        resposta.put("bluetoothActive", operacao.bluetoothAtivo());
        resposta.put("bluetoothDesired", operacao.leituraBluetoothDesejada());
        resposta.put("bluetoothStatus", operacao.estadoBluetooth());
        resposta.put("readingState", leitura.estado.name());
        resposta.put("readingReason", leitura.motivo.name());
        EcoAplicacao aplicativo = (EcoAplicacao) getContext().getApplicationContext();
        ConferenciaDoCanal canal = aplicativo.conferenciaDoCanal();
        resposta.put("channelStatus", canal.paraExibir());
        resposta.put("updateNotice", "");
        resposta.put("updateUrl", JSONObject.NULL);
        ResultadoDaConferencia conferencia = canal.ultima();
        if (conferencia != null) {
            AvisoDeNovidade aviso = new AvisoDeNovidade(conferencia, FonteDeVersaoDoAparelho.ler(getContext()));
            if (aviso.mostraFaixa()) {
                resposta.put("updateNotice", aviso.titulo() + " | " + aviso.detalhe());
                if (aviso.ofereceAcao()) {
                    resposta.put("updateUrl", aviso.enderecoDaAcao());
                }
            }
        }
        resposta.put("wifiRadioEnabled", wifi.radioLigado);
        resposta.put("wifiConnected", wifi.conectado);
        resposta.put("wifiListening", operacao.escutaRedeAtiva());
        resposta.put("wifiStatus", operacao.estadoLeituraRede());
        resposta.put("totalPassagens", resultado.totalPassagens);
        resposta.put("visitasNaMedia", resultado.visitasNaMedia);
        resposta.put("saidasInferidas", resultado.saidasInferidas);
        resposta.put("mediaSessoesMs", resultado.tempoMedioMs);
        resposta.put("permanenciaMediaEstimadaMs", resultado.permanenciaMediaEstimadaMs);
        resposta.put("picoBluetooth", resultado.picoDispositivosBluetooth);
        resposta.put("picoWifi", resultado.picoEstacoesWifi);
        resposta.put("amostrasWifi", resultado.amostrasWifi);
        resposta.put("amostrasBluetooth", resultado.amostrasBluetooth);
        Map<String, String> disco = operacao.calibragemDoDisco();
        anexarCalibragem(resposta, disco);
        anexarPerfis(resposta, disco);

        JSArray pontos = new JSArray();
        JSArray desligadoPorBalde = new JSArray();
        VigiaDeRadios vigia = aplicativo.radios();
        if (vigia != null) {
            // Aparelho que abriu o app sem a permissao concedida, ou cujo registro do receptor
            // falhou, ganha outra tentativa a cada leitura do relatorio: `vigiar()` refaz so o
            // degrau que faltou, e a vigia nao fica muda ate o proximo reinicio.
            vigia.vigiar();
        }
        EstadoDosRadios historico = vigia == null ? null : vigia.historico();
        // O balde so ganha numero quando o radio foi de fato visto nele: historico que
        // comecou ha cinco minutos nao pode responder "zero minutos desligado" para um dia
        // inteiro, e a tela usa primeiroInstanteVisto para dizer onde comeca a historia.
        // Como a janela agora e a unidade inteira do calendario, ela pode ter partes que
        // ainda nao aconteceram: janela em andamento no EstadoDosRadios chega ate o limite
        // pedido, entao perguntar ao futuro por minutos de radio inventaria numero. So o
        // trecho vivido e consultado, e balde sem nenhum minuto vivido devolve zero faixas.
        long primeiroBalde = 0L;
        long ultimoBaldeVisto = 0L;
        for (RelatorioCobertura.Ponto ponto : resultado.pontos) {
            JSObject item = new JSObject();
            item.put("inicio", ponto.inicio);
            item.put("fim", ponto.fim);
            item.put("rotulo", ponto.rotulo);
            item.put("inicioDaSemana", ponto.inicioDaSemana);
            item.put("diaDaSemana", ponto.indiceDoDiaNaSemana);
            item.put("passagens", ponto.passagens);
            item.put("visitasNaMedia", ponto.visitasNaMedia);
            item.put("saidasInferidas", ponto.saidasInferidas);
            item.put("tempoMedioMs", ponto.tempoMedioMs);
            item.put("picoBluetooth", ponto.picoDispositivosBluetooth);
            item.put("picoWifi", ponto.picoEstacoesWifi);
            item.put("permanenciaMediaEstimadaMs", ponto.permanenciaMediaEstimadaMs);
            pontos.put(item);
            long fimVisto = RelatorioCobertura.fimDecorrido(ponto.inicio, ponto.fim, agora);
            if (fimVisto < 0L) {
                desligadoPorBalde.put(0L);
                continue;
            }
            desligadoPorBalde.put(historico == null ? 0L
                    : historico.minutosBluetoothDesligadoComWifiLigado(ponto.inicio, fimVisto));
            if (primeiroBalde == 0L) {
                primeiroBalde = ponto.inicio;
            }
            ultimoBaldeVisto = fimVisto;
        }
        resposta.put("points", pontos);
        resposta.put("radioHistorySince", historico == null ? 0L : historico.primeiroInstanteVisto());
        resposta.put("radioObservedFrom", historico == null ? 0L : historico.observacaoDesde());
        // "Neste periodo o Bluetooth nao ficou desligado" so pode ser dito do tempo que a vigia
        // acompanhou: janela restaurada do arquivo atravessa o trecho em que o app esteve fechado,
        // e sem o receptor registrado nenhum flap chegou. Fora dai, zero minutos e falta de
        // observacao, nao resultado -- e a tela tem de dizer isso com palavras.
        resposta.put("radioFullyObserved", historico != null && vigia != null && vigia.vigiando()
                && primeiroBalde != 0L && historico.observavaDesde(primeiroBalde));
        resposta.put("bluetoothOffWifiOnMinutes", historico == null || primeiroBalde == 0L
                || ultimoBaldeVisto <= primeiroBalde ? 0L
                : historico.minutosBluetoothDesligadoComWifiLigado(primeiroBalde, ultimoBaldeVisto));
        resposta.put("bluetoothOffByBucket", desligadoPorBalde);
        return resposta;
    }

    /**
     * As nove linhas da calibragem, com a faixa, o numero vigente, o motivo e o bloco, mais o
     * tom como o motor de audio o receberia.
     *
     * A faixa atravessa a ponte em vez de ser reescrita na interface: se o teto morasse nos
     * dois lados, a tela poderia prometer um numero que o produto nao aceita, e a cartilha de
     * mesa -- que so ve o dominio -- continuaria verde. O bloco vem junto pela mesma razao: a
     * pagina agrupa, nao inventa, o que e leitura principal e o que e descoberta.
     */
    private void anexarCalibragem(JSObject resposta, Map<String, String> disco) {
        CalibragemDosRadios radios = CalibragemDosRadios.deConfig(disco);
        PerfilDeSinalUsb tom = PerfilDeSinalUsb.deConfig(disco);
        List<FilaDeCalibragem> linhas = new ArrayList<FilaDeCalibragem>(radios.linhasDaTela());
        linhas.addAll(tom.linhasDaTela());
        resposta.put("calibragem", filasComoArray(linhas));
        JSObject doTom = new JSObject();
        doTom.put("formato", tom.formatoAberto());
        doTom.put("amostras", tom.amostras());
        doTom.put("periodoEmAmostras", tom.periodoEmAmostras());
        doTom.put("pico", tom.alturaDePico());
        doTom.put("taxa", (long) PerfilDeSinalUsb.TAXA_POR_SEGUNDO);
        resposta.put("tom", doTom);
    }

    /**
     * Os quatro perfis por fonte: as linhas de cada um, os furos de ordem do disco e a foto da sondagem.
     *
     * Vem num campo separado de {@code calibragem} de proposito. As alavancas do bloco acima governam a
     * contagem de hoje; os numeros de perfil governam zona nova, sondagem e barramento serial. Misturados
     * numa lista so, a tela teria de adivinhar qual numero manda -- que e exatamente a distincao que o
     * manual desta casa escreve.
     *
     * A faixa atravessa a ponte do mesmo jeito: o chao e o topo saem do dominio, e a porta nao reescreve
     * numero nenhum. A foto da sondagem entra porque e uma decisao pendente da loja, nao um numero vigente:
     * enquanto ninguem apertar "usar estes numeros", a contagem da loja continua a que estava.
     */
    private void anexarPerfis(JSObject resposta, Map<String, String> disco) {
        JSArray conjunto = new JSArray();
        for (FonteDeCalibragem fonte : PerfilDeCalibragem.fontesNaOrdemDaTela()) {
            PerfilDeCalibragem perfil = PerfilDeCalibragem.deChaves(fonte, disco);
            JSObject item = new JSObject();
            item.put("fonte", fonte.chave());
            item.put("nome", fonte.nomeDeLoja());
            item.put("medeForcaDeSinal", fonte.medeForcaDeSinal());
            item.put("linhas", filasComoArray(perfil.linhasDaTela()));
            item.put("avisos", linhasComoArray(perfil.avisos()));
            item.put("sondagem", anexarSondagem(disco, fonte));
            conjunto.put(item);
        }
        resposta.put("perfis", conjunto);
    }

    /**
     * A foto de uma fonte: se ha, quando rodou, com que confianca e quais numeros ela propoe hoje.
     *
     * {@code pedidos} vem de {@link PerfilDeCalibragem#pedidosDaSondagem}, ja traduzido para chave de perfil
     * e ja conferido contra o disco de hoje -- por isso ele pode vir mais curto que a foto. O numero que a
     * foto guarda e texto, como o disco o tem: a porta nao converte o que nao le, senao o "usar" da tela
     * gravaria um numero que a sonda nunca propunha.
     */
    private JSObject anexarSondagem(Map<String, String> disco, FonteDeCalibragem fonte) {
        Map<String, String> pedidos = PerfilDeCalibragem.pedidosDaSondagem(disco, fonte);
        JSObject foto = new JSObject();
        foto.put("guardada", PerfilDeCalibragem.temSondagem(disco, fonte));
        foto.put("aplicavel", !pedidos.isEmpty());
        String instante = disco.get(PerfilDeCalibragem.chaveDeSondagem(fonte, PerfilDeCalibragem.SUFIXO_INSTANTE));
        foto.put("instanteMs", textoParaInstante(instante));
        String confianca = disco
                .get(PerfilDeCalibragem.chaveDeSondagem(fonte, PerfilDeCalibragem.SUFIXO_CONFIABILIDADE));
        foto.put("confiabilidade", confianca == null ? "" : confianca.trim());
        JSObject propostas = new JSObject();
        for (Map.Entry<String, String> entrada : pedidos.entrySet()) {
            propostas.put(entrada.getKey(), entrada.getValue());
        }
        foto.put("pedidos", propostas);
        return foto;
    }

    /** O instante da foto em epoch ms; zero quando a foto nao existe ou o disco guarda texto que nao e numero. */
    private static long textoParaInstante(String crua) {
        if (crua == null) {
            return 0L;
        }
        try {
            return Long.parseLong(crua.trim());
        } catch (NumberFormatException naoNumero) {
            return 0L;
        }
    }

    /** As linhas de um perfil, ou as recusas de um lote, sempre no mesmo formato que a tela ja conhece. */
    private static JSArray filasComoArray(List<FilaDeCalibragem> linhas) {
        JSArray conjunto = new JSArray();
        for (int i = 0; i < linhas.size(); i++) {
            FilaDeCalibragem linha = linhas.get(i);
            JSObject item = new JSObject();
            item.put("chave", linha.chave());
            item.put("nome", linha.nome());
            item.put("bloco", linha.bloco());
            item.put("unidade", linha.unidade());
            item.put("minimo", linha.minimo());
            item.put("maximo", linha.maximo());
            item.put("padrao", linha.padrao());
            item.put("valor", linha.valor());
            item.put("ajustada", linha.ajustada());
            item.put("igualAoPadrao", linha.ehIgualAoPadrao());
            item.put("ligado", linha.ehLigado());
            item.put("motivo", linha.motivo());
            conjunto.put(item);
        }
        return conjunto;
    }

    private static JSArray linhasComoArray(List<String> linhas) {
        JSArray conjunto = new JSArray();
        for (int i = 0; i < linhas.size(); i++) {
            conjunto.put(linhas.get(i));
        }
        return conjunto;
    }

    private RelatorioCobertura.Periodo periodo(String valor) {
        if (valor == null) {
            return RelatorioCobertura.Periodo.DIA;
        }
        try {
            return RelatorioCobertura.Periodo.valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Periodo de relatorio desconhecido.", e);
        }
    }

    private OperacaoLocal operacao() {
        EcoAplicacao aplicativo = (EcoAplicacao) getContext().getApplicationContext();
        return aplicativo.operacao();
    }
}
