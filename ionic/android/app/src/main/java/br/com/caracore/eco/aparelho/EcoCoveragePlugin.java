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
import java.util.Locale;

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

    @PluginMethod
    public void getDashboard(PluginCall call) {
        String periodo = call.getString("period");
        try {
            call.resolve(dashboard(periodo(periodo)));
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            call.reject("Nao foi possivel carregar o relatorio local.", "REPORT_UNAVAILABLE", e);
        }
    }

    @PluginMethod
    public void setSource(PluginCall call) {
        String sourceName = call.getString("source");
        if (sourceName == null) {
            call.reject("A fonte de cobertura e obrigatoria.", "SOURCE_REQUIRED");
            return;
        }

        final RelatorioCobertura.Fonte fonte;
        try {
            fonte = RelatorioCobertura.Fonte.valueOf(sourceName.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            call.reject("Fonte de cobertura desconhecida.", "SOURCE_INVALID", e);
            return;
        }

        try {
            OperacaoLocal operacao = operacao();
            operacao.selecionarFonteCobertura(fonte, System.currentTimeMillis());
            if (fonte == RelatorioCobertura.Fonte.WIFI) {
                pararBluetooth(operacao);
                resolverFonte(call, RelatorioCobertura.Periodo.DIA);
                return;
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            call.reject("Nao foi possivel selecionar a fonte de cobertura.", "SOURCE_CHANGE_FAILED", e);
            return;
        }

        solicitarPermissoesBluetooth(call);
    }

    @PluginMethod
    public void setBluetoothActive(PluginCall call) {
        Boolean active = call.getBoolean("active");
        if (active == null) {
            call.reject("O estado ativo/inativo e obrigatorio.", "ACTIVE_REQUIRED");
            return;
        }

        try {
            OperacaoLocal operacao = operacao();
            if (!active) {
                pararBluetooth(operacao);
                resolverFonte(call, RelatorioCobertura.Periodo.DIA);
                return;
            }
            operacao.selecionarFonteCobertura(
                    RelatorioCobertura.Fonte.BLUETOOTH, System.currentTimeMillis());
        } catch (IllegalArgumentException | IllegalStateException e) {
            call.reject("Nao foi possivel alterar a leitura Bluetooth.", "BLUETOOTH_STATE_FAILED", e);
            return;
        }

        solicitarPermissoesBluetooth(call);
    }

    @PluginMethod
    public void refresh(PluginCall call) {
        try {
            call.resolve(dashboard(periodo(call.getString("period"))));
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            call.reject("Falha ao atualizar os dados da cobertura.", "REFRESH_FAILED", e);
        }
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
        if (!temPermissoesBluetooth()) {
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
        Intent servico = new Intent(getContext(), ServicoLeituraBluetooth.class);
        OperacaoLocal operacao = operacao();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                getContext().startForegroundService(servico);
            } else {
                getContext().startService(servico);
            }
            operacao.marcarBluetoothAtivo(true);
        } catch (IllegalStateException | SecurityException e) {
            operacao.marcarBluetoothAtivo(false);
            call.reject("Android nao permitiu iniciar a leitura Bluetooth.", "BLUETOOTH_START_FAILED", e);
            return;
        }
        resolverFonte(call, RelatorioCobertura.Periodo.DIA);
    }

    private void pararBluetooth(OperacaoLocal operacao) {
        getContext().stopService(new Intent(getContext(), ServicoLeituraBluetooth.class));
        operacao.marcarBluetoothAtivo(false);
    }

    private void resolverFonte(PluginCall call, RelatorioCobertura.Periodo periodo) {
        try {
            call.resolve(dashboard(periodo));
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            call.reject("A fonte foi selecionada, mas o relatorio nao pode ser lido.", "REPORT_UNAVAILABLE", e);
        }
    }

    private JSObject dashboard(RelatorioCobertura.Periodo periodo) throws IOException {
        OperacaoLocal operacao = operacao();
        RelatorioCobertura.Fonte fonte = operacao.fonteCobertura();
        RelatorioCobertura.Resultado resultado = fonte == RelatorioCobertura.Fonte.BLUETOOTH
                ? operacao.relatorioBluetooth(periodo, "", System.currentTimeMillis())
                : operacao.relatorioWifi(periodo, System.currentTimeMillis());
        EstadoWifiLocal wifi = operacao.estadoWifiLocal();

        JSObject resposta = new JSObject();
        resposta.put("source", fonte.name());
        resposta.put("period", periodo.name());
        resposta.put("bluetoothActive", operacao.bluetoothAtivo());
        resposta.put("bluetoothStatus", operacao.estadoBluetooth());
        resposta.put("wifiRadioEnabled", wifi.radioLigado);
        resposta.put("wifiConnected", wifi.conectado);
        resposta.put("totalPassagens", resultado.totalPassagens);
        resposta.put("visitasNaMedia", resultado.visitasNaMedia);
        resposta.put("saidasInferidas", resultado.saidasInferidas);
        resposta.put("mediaSessoesMs", resultado.tempoMedioMs);
        resposta.put("permanenciaMediaEstimadaMs", resultado.permanenciaMediaEstimadaMs);
        resposta.put("picoBluetooth", resultado.picoDispositivosBluetooth);
        resposta.put("picoWifi", resultado.picoEstacoesWifi);
        resposta.put("amostrasWifi", resultado.amostrasWifi);

        JSArray pontos = new JSArray();
        for (RelatorioCobertura.Ponto ponto : resultado.pontos) {
            JSObject item = new JSObject();
            item.put("inicio", ponto.inicio);
            item.put("fim", ponto.fim);
            item.put("rotulo", ponto.rotulo);
            item.put("passagens", ponto.passagens);
            item.put("visitasNaMedia", ponto.visitasNaMedia);
            item.put("saidasInferidas", ponto.saidasInferidas);
            item.put("tempoMedioMs", ponto.tempoMedioMs);
            item.put("picoBluetooth", ponto.picoDispositivosBluetooth);
            item.put("picoWifi", ponto.picoEstacoesWifi);
            item.put("permanenciaMediaEstimadaMs", ponto.permanenciaMediaEstimadaMs);
            pontos.put(item);
        }
        resposta.put("points", pontos);
        return resposta;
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
