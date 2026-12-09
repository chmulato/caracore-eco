package com.getcapacitor.myapp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeFalse;

import android.Manifest;
import android.app.ActivityManager;
import android.app.UiAutomation;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import br.com.caracore.eco.MainActivity;
import br.com.caracore.eco.aparelho.EcoAplicacao;
import br.com.caracore.eco.aparelho.EcoBanco;
import br.com.caracore.eco.aparelho.OperacaoLocal;
import br.com.caracore.eco.aparelho.ServicoLeituraBluetooth;
import br.com.caracore.eco.aparelho.ServicoTurnoLocal;
import br.com.caracore.eco.atualizacao.AvisoDeNovidade;
import br.com.caracore.eco.atualizacao.ResultadoDaConferencia;
import br.com.caracore.eco.dados.EsquemaBanco;
import br.com.caracore.eco.dominio.RelatorioCobertura;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Calendar;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public class ExampleInstrumentedTest {
    private static final String APP_ID = "br.com.caracore.eco";
    private static final long ASYNC_TIMEOUT_MS = 15_000L;
    private static final long CALLBACK_TIMEOUT_MS = 15_000L;
    private static final long HOUR_MS = 3_600_000L;

    private Context context;
    private EcoAplicacao application;
    private OperacaoLocal operation;
    private ActivityScenario<MainActivity> scenario;
    private RelatorioCobertura.Fonte originalSource;
    private boolean originalDesired;
    private boolean originalActive;
    private boolean originalClockRunning;
    private String originalStatus;

    @Before
    public void launchWithBluetoothPaused() throws Exception {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        application = (EcoAplicacao) context.getApplicationContext();
        operation = application.operacao();
        onMain(() -> {
            originalSource = operation.fonteCobertura();
            originalDesired = operation.leituraBluetoothDesejada();
            originalActive = operation.bluetoothAtivo();
            originalStatus = operation.estadoBluetooth();
            originalClockRunning = serviceRunning(ServicoTurnoLocal.class);
            context.stopService(new Intent(context, ServicoLeituraBluetooth.class));
            operation.marcarBluetoothAtivo(false);
            operation.marcarLeituraBluetoothDesejada(false, System.currentTimeMillis());
            operation.selecionarFonteCobertura(RelatorioCobertura.Fonte.BLUETOOTH,
                    System.currentTimeMillis());
            return null;
        });
        await("Fixture Bluetooth service stopped",
                () -> onMain(() -> !serviceRunning(ServicoLeituraBluetooth.class)));
        scenario = ActivityScenario.launch(MainActivity.class);
        awaitPageAndObserveNativeCalls();
    }

    @After
    public void restoreLocalState() throws Exception {
        try {
            if (originalSource != null) {
                onMain(() -> {
                    context.stopService(new Intent(context, ServicoLeituraBluetooth.class));
                    operation.marcarBluetoothAtivo(false);
                    operation.selecionarFonteCobertura(originalSource, System.currentTimeMillis());
                    operation.marcarLeituraBluetoothDesejada(originalDesired,
                            System.currentTimeMillis());
                    operation.informarEstadoBluetooth(originalStatus);
                    if (originalActive) {
                        Intent reader = new Intent(context, ServicoLeituraBluetooth.class);
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            context.startForegroundService(reader);
                        } else {
                            context.startService(reader);
                        }
                    }
                    return null;
                });
            }
        } finally {
            try {
                if (scenario != null) {
                    scenario.close();
                }
            } finally {
                if (context != null && !originalClockRunning) {
                    context.stopService(new Intent(context, ServicoTurnoLocal.class));
                }
            }
        }
    }

    @Test
    public void installedPackageVersionAndReactMountAreReal() throws Exception {
        assertEquals(APP_ID, context.getPackageName());
        PackageInfo installed = context.getPackageManager().getPackageInfo(APP_ID, 0);
        assertEquals("1.0.3", installed.versionName);
        long versionCode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                ? installed.getLongVersionCode() : installed.versionCode;
        assertEquals(4L, versionCode);
        scenario.onActivity(activity -> {
            assertEquals("br.com.caracore.eco.MainActivity", activity.getClass().getName());
            assertSame(operation, ((EcoAplicacao) activity.getApplication()).operacao());
            assertNotNull(activity.getBridge());
            assertNotNull(activity.getBridge().getWebView());
            assertNotNull(activity.getBridge().getPlugin("EcoCoverage"));
        });
        assertTrue(jsTrue("window.Capacitor.isNativePlatform()"
                + " && window.Capacitor.getPlatform() === 'android'"));
        assertTrue(jsTrue("!!document.querySelector('#root > ion-app .ion-page #dashboard-title')"));
        assertTrue(jsTrue("['ion-app','ion-button','ion-card','ion-card-content','ion-card-header',"
                + "'ion-card-subtitle','ion-card-title','ion-content','ion-header','ion-title','ion-toolbar']"
                + ".every(tag => customElements.get(tag) && document.querySelector(tag))"));
        assertEquals("Relat\u00f3rio de cobertura", jsValue(
                "document.querySelector('#dashboard-title').textContent.trim()"));
        assertEquals("[\"DIA\",\"SEMANA\",\"MES\"]", jsValue(
                "Array.from(document.querySelector('#report-period').options, o => o.value)")
                .toString());
        assertEquals("[\"BLUETOOTH\",\"WIFI\"]", jsValue(
                "Array.from(document.querySelector('#coverage-source').options, o => o.value)")
                .toString());
        JSONObject call = nativeCall("getDashboard", new JSONObject().put("period", "DIA"));
        assertReport(call, "DIA", "BLUETOOTH");
    }

    @Test
    public void localizedPortugueseLabelsAndAccessibilityAreRendered() throws Exception {
        JSONObject report = successfulValue(refreshReact());
        JSONArray points = report.getJSONArray("points");
        boolean hasPassages = false;
        for (int i = 0; i < points.length(); i++) {
            hasPassages |= points.getJSONObject(i).getInt("passagens") > 0;
        }
        assertEquals("pt-BR", jsValue("document.documentElement.lang"));
        assertEquals("CaraCore Eco", jsValue("document.title"));
        assertEquals("Per\u00edodo", jsValue(
                "document.querySelector('label[for=\"report-period\"]').textContent"));
        assertEquals("Per\u00edodo do relat\u00f3rio", jsValue(
                "document.querySelector('#report-period').getAttribute('aria-label')"));
        assertEquals("Este m\u00eas", jsValue(
                "document.querySelector('#report-period option[value=\"MES\"]').textContent"));
        assertEquals("Atualiza\u00e7\u00f5es", jsValue(
                "document.querySelector('#updates-title').textContent"));
        if (hasPassages) {
            assertTrue(jsTrue("!document.querySelector('.empty-chart')"));
            assertEquals("Gr\u00e1fico de cobertura por intervalo", jsValue(
                    "document.querySelector('.report-chart').getAttribute('aria-label')"));
        } else {
            assertTrue(jsTrue("!document.querySelector('.report-chart')"));
            assertEquals("Sem amostras nesta faixa do relat\u00f3rio.", jsValue(
                    "document.querySelector('.empty-chart').textContent"));
        }
        assertTrue(jsTrue("!document.querySelector('.notice')"));
    }

    @Test
    public void programmaticReactPeriodChangesReachNativeRefreshAndPoints() throws Exception {
        for (String period : new String[] { "SEMANA", "MES", "DIA" }) {
            JSONObject call = changeSelectProgrammatically("report-period", period,
                    "refresh", period);
            assertReport(call, period, "BLUETOOTH");
            assertEquals(period, jsValue("document.querySelector('#report-period').value"));
        }
    }

    @Test
    public void automaticRefreshDoesNotDisableSourceControl() throws Exception {
        awaitUiIdle();
        clearCalls();
        evaluate("window.__ecoDisabledChanges = 0;"
                + "window.__ecoObserver = new MutationObserver(function(records) {"
                + "window.__ecoDisabledChanges += records.length; });"
                + "window.__ecoObserver.observe(document.querySelector('#coverage-source'),"
                + "{attributes: true, attributeFilter: ['disabled']}); true");
        try {
            await("Automatic native refresh", 40_000L, () -> jsTrue(
                    "window.__ecoTest.calls.some(c => c.method === 'refresh' && c.done && !c.error)"));
            awaitUiIdle();
            assertEquals(0, ((Number) jsValue("window.__ecoDisabledChanges")).intValue());
        } finally {
            evaluate("window.__ecoObserver.disconnect(); true");
        }
    }

    @Test
    public void programmaticWifiSelectionPreservesWeekMonthAndBluetoothDesire() throws Exception {
        for (String period : new String[] { "SEMANA", "MES" }) {
            setLocalChoice(RelatorioCobertura.Fonte.BLUETOOTH, true);
            refreshReact();
            changeSelectProgrammatically("report-period", period, "refresh", period);
            JSONObject call = changeSelectProgrammatically("coverage-source", "WIFI",
                    "setSource", period);
            assertReport(call, period, "WIFI");
            assertWifiHandover(call);
            assertLocalAndPersistedChoice(RelatorioCobertura.Fonte.WIFI, true);
            assertEquals(period, jsValue("document.querySelector('#report-period').value"));
        }
    }

    @Test
    public void nativeBluetoothPausePreservesWeekAndMonthAndClearsDesire() throws Exception {
        for (String period : new String[] { "SEMANA", "MES" }) {
            setLocalChoice(RelatorioCobertura.Fonte.BLUETOOTH, true);
            JSONObject call = nativeCall("setBluetoothActive", new JSONObject()
                    .put("active", false).put("period", period));
            assertReport(call, period, "BLUETOOTH");
            assertPaused(call);
            assertLocalAndPersistedChoice(RelatorioCobertura.Fonte.BLUETOOTH, false);
            JSONObject refreshed = nativeCall("refresh", new JSONObject().put("period", period));
            assertReport(refreshed, period, "BLUETOOTH");
            assertPaused(refreshed);
        }
    }

    @Test
    public void invalidPeriodRejectsBeforeChangingSourceOrBluetoothDesire() throws Exception {
        setLocalChoice(RelatorioCobertura.Fonte.BLUETOOTH, true);
        assertRejectedWithoutMutation("setSource", new JSONObject().put("source", "WIFI"),
                RelatorioCobertura.Fonte.BLUETOOTH, true);
        assertRejectedWithoutMutation("setBluetoothActive", new JSONObject().put("active", false),
                RelatorioCobertura.Fonte.BLUETOOTH, true);

        setLocalChoice(RelatorioCobertura.Fonte.WIFI, false);
        assertRejectedWithoutMutation("setSource", new JSONObject().put("source", "BLUETOOTH"),
                RelatorioCobertura.Fonte.WIFI, false);
        assertRejectedWithoutMutation("setBluetoothActive", new JSONObject().put("active", true),
                RelatorioCobertura.Fonte.WIFI, false);
    }

    @Test
    public void pauseSurvivesRecreationWithPersistedChoiceLiveClockAndSafeChannel() throws Exception {
        setLocalChoice(RelatorioCobertura.Fonte.BLUETOOTH, true);
        JSONObject paused = nativeCall("setBluetoothActive", new JSONObject()
                .put("active", false).put("period", "MES"));
        assertPaused(paused);
        assertLocalAndPersistedChoice(RelatorioCobertura.Fonte.BLUETOOTH, false);
        long beforeRecreation = onMain(() -> operation.ticks());

        scenario.recreate();
        awaitPageAndObserveNativeCalls();
        await("Turn clock must advance after recreation",
                () -> onMain(() -> operation.ticks()) > beforeRecreation);
        scenario.onActivity(activity ->
                assertSame(operation, ((EcoAplicacao) activity.getApplication()).operacao()));
        JSONObject reopened = nativeCall("refresh", new JSONObject().put("period", "MES"));
        assertReport(reopened, "MES", "BLUETOOTH");
        assertPaused(reopened);
        assertLocalAndPersistedChoice(RelatorioCobertura.Fonte.BLUETOOTH, false);

        scenario.moveToState(Lifecycle.State.CREATED);
        long beforeResume = onMain(() -> operation.ticks());
        scenario.moveToState(Lifecycle.State.RESUMED);
        await("Turn clock must advance after resume",
                () -> onMain(() -> operation.ticks()) > beforeResume);
        assertChannelMatchesRealConferenceAndRenderedLink();
    }

    @Test
    public void resumeWithoutPermissionsPreservesDesireAndDoesNotOpenPermissionDialog()
            throws Exception {
        assumeFalse("Requires missing Bluetooth/location permission; no permission is revoked",
                hasBluetoothPermissions());
        UiAutomation automation = InstrumentationRegistry.getInstrumentation().getUiAutomation();
        AtomicBoolean permissionWindowSeen = new AtomicBoolean();
        automation.setOnAccessibilityEventListener(event -> {
            if ((event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                    || event.getEventType() == AccessibilityEvent.TYPE_WINDOWS_CHANGED)
                    && isPermissionPackage(event.getPackageName())) {
                permissionWindowSeen.set(true);
            }
        });
        try {
            scenario.moveToState(Lifecycle.State.CREATED);
            setLocalChoice(RelatorioCobertura.Fonte.BLUETOOTH, true);
            onMain(() -> {
                operation.informarEstadoBluetooth("Awaiting resume diagnostic");
                return null;
            });
            long beforeResume = onMain(() -> operation.ticks());
            scenario.moveToState(Lifecycle.State.RESUMED);
            await("Resume must diagnose missing permissions without a dialog", () -> {
                assertFalse("Permission controller opened on resume", permissionWindowSeen.get());
                assertNoPermissionWindow(automation);
                AtomicBoolean focused = new AtomicBoolean();
                scenario.onActivity(activity -> focused.set(activity.hasWindowFocus()));
                return focused.get() && onMain(() -> operation.ticks() > beforeResume
                        && operation.estadoBluetooth().toLowerCase(Locale.ROOT).contains("permiss"));
            });
            JSONObject call = nativeCall("refresh", new JSONObject().put("period", "MES"));
            assertReport(call, "MES", "BLUETOOTH");
            JSONObject value = successfulValue(call);
            assertTrue(value.getBoolean("bluetoothDesired"));
            assertFalse(value.getBoolean("bluetoothActive"));
            assertTrue(value.getString("bluetoothStatus").toLowerCase(Locale.ROOT).contains("permiss"));
            assertLocalAndPersistedChoice(RelatorioCobertura.Fonte.BLUETOOTH, true);
            assertFalse(hasBluetoothPermissions());
            assertFalse("Permission controller opened on resume", permissionWindowSeen.get());
            assertNoPermissionWindow(automation);
        } finally {
            automation.setOnAccessibilityEventListener(null);
        }
    }

    @Test
    public void staleServiceStartCannotOverridePersistedPause() throws Exception {
        onMain(() -> {
            operation.informarEstadoBluetooth("Awaiting service decision");
            context.startService(new Intent(context, ServicoLeituraBluetooth.class));
            return null;
        });
        await("Service must refuse a stale start after pause", () -> onMain(() ->
                !serviceRunning(ServicoLeituraBluetooth.class)
                        && operation.estadoBluetooth().equals("Leitura Bluetooth pausada pelo operador")));
        JSONObject report = successfulValue(refreshReact());
        assertFalse(report.getBoolean("bluetoothActive"));
        assertFalse(report.getBoolean("bluetoothDesired"));
        assertLocalAndPersistedChoice(RelatorioCobertura.Fonte.BLUETOOTH, false);
        String action = actionButtonLabel();
        assertFalse("A reading that never started cannot offer to pause it: " + action,
                action.contains("Pausar"));
        assertTrue("The button has to name the step the operator can take: " + action,
                action.contains("Iniciar") || action.contains("Retomar") || action.contains("Tentar"));
        assertFalse("The pill cannot claim a running reading: " + pillLabel(),
                pillLabel().contains("ativa"));
    }

    @Test
    public void serviceWithoutPermissionStopsAndExplainsHowToResume() throws Exception {
        assumeFalse("Requires missing permission; no device permission is changed", hasBluetoothPermissions());
        setLocalChoice(RelatorioCobertura.Fonte.BLUETOOTH, true);
        onMain(() -> {
            operation.informarEstadoBluetooth("Awaiting service decision");
            context.startService(new Intent(context, ServicoLeituraBluetooth.class));
            return null;
        });
        await("Service must stop without permission", () -> onMain(() ->
                !serviceRunning(ServicoLeituraBluetooth.class)
                        && operation.estadoBluetooth().equals("Bluetooth pausado: permissao de leitura indisponivel")));
        JSONObject report = successfulValue(refreshReact());
        assertFalse(report.getBoolean("bluetoothActive"));
        assertTrue(report.getBoolean("bluetoothDesired"));
        assertLocalAndPersistedChoice(RelatorioCobertura.Fonte.BLUETOOTH, true);
        assertEquals("A blocked reading asks to try again, not to resume a pause nobody made",
                "Tentar de novo", actionButtonLabel());
        assertTrue("Blocked reads are coloured differently from a running one: " + pillLabel(),
                pillLabel().contains("falta um passo"));
        assertTrue(jsTrue("document.querySelector('.reading-guidance').textContent.includes('permiss')"));
        assertTrue(jsTrue("document.querySelector('.source-panel').textContent.includes('permiss\\u00e3o')"));
        assertTrue(jsTrue("document.querySelector('.source-panel').textContent.includes('economia de bateria')"));
        assertNoPermissionWindow(InstrumentationRegistry.getInstrumentation().getUiAutomation());
    }

    private String actionButtonLabel() throws Exception {
        return String.valueOf(jsValue("document.querySelector('.action-button').textContent")).trim();
    }

    private String pillLabel() throws Exception {
        return String.valueOf(jsValue("document.querySelector('.setup-badge').textContent")).trim();
    }

    private void assertRejectedWithoutMutation(String method, JSONObject options,
            RelatorioCobertura.Fonte source, boolean desired) throws Exception {
        boolean active = onMain(() -> operation.bluetoothAtivo());
        JSONObject rejected = nativeCall(method, options.put("period", "INVALID"));
        assertTrue("Invalid period resolved: " + rejected, rejected.has("error"));
        assertFalse(rejected.getJSONObject("error").getString("message").trim().isEmpty());
        assertFalse(rejected.getJSONObject("error").getString("code").trim().isEmpty());
        assertLocalAndPersistedChoice(source, desired);
        assertEquals(active, onMain(() -> operation.bluetoothAtivo()).booleanValue());
        JSONObject verified = nativeCall("getDashboard", new JSONObject().put("period", "SEMANA"));
        assertReport(verified, "SEMANA", source.name());
        assertEquals(desired, successfulValue(verified).getBoolean("bluetoothDesired"));
        assertEquals(active, successfulValue(verified).getBoolean("bluetoothActive"));
    }

    private void assertChannelMatchesRealConferenceAndRenderedLink() throws Exception {
        AtomicReference<JSONObject> captured = new AtomicReference<>();
        AtomicReference<ResultadoDaConferencia> conference = new AtomicReference<>();
        await("Stable channel snapshot", () -> {
            ResultadoDaConferencia before = onMain(() -> application.conferenciaDoCanal().ultima());
            JSONObject call = refreshReact();
            ResultadoDaConferencia after = onMain(() -> application.conferenciaDoCanal().ultima());
            if (before != after) {
                return false;
            }
            captured.set(successfulValue(call));
            conference.set(after);
            return true;
        });
        JSONObject value = captured.get();
        assertFalse(value.getString("channelStatus").trim().isEmpty());
        assertTrue(value.get("updateNotice") instanceof String);
        assertTrue("updateUrl must be present, including when null", value.has("updateUrl"));
        ResultadoDaConferencia result = conference.get();
        AvisoDeNovidade notice = result == null ? null : new AvisoDeNovidade(result, 4);
        String expectedUrl = notice != null && notice.ofereceAcao() ? notice.enderecoDaAcao() : null;
        if (expectedUrl == null) {
            assertSame(JSONObject.NULL, value.get("updateUrl"));
            assertEquals("", value.getString("updateNotice"));
        } else {
            assertEquals(ResultadoDaConferencia.Assinatura.CONFERIDA, result.statusDaAssinatura());
            assertEquals(expectedUrl, value.getString("updateUrl"));
            assertEquals("https", Uri.parse(expectedUrl).getScheme());
            assertFalse(value.getString("updateNotice").trim().isEmpty());
        }
        JSONObject rendered = (JSONObject) jsValue("(function() {"
                + "var section = document.querySelector('[aria-labelledby=\"updates-title\"]');"
                + "var link = section.querySelector('a');"
                + "return {status: section.querySelector('[role=\"status\"]').textContent.trim(),"
                + "href: link ? link.getAttribute('href') : null}; })()");
        String renderedStatus = rendered.getString("status");
        String normalizedStatus = java.text.Normalizer.normalize(renderedStatus,
                java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        assertEquals(value.getString("channelStatus").trim(), normalizedStatus);
        if (value.getString("channelStatus").contains("nao fala Ed25519")) {
            assertTrue(renderedStatus.contains("n\u00e3o fala Ed25519"));
        }
        if (expectedUrl == null) {
            assertSame(JSONObject.NULL, rendered.get("href"));
        } else {
            assertEquals(expectedUrl, rendered.getString("href"));
        }
    }

    private void assertReport(JSONObject call, String period, String source) throws Exception {
        JSONObject value = successfulValue(call);
        assertEquals(period, call.getJSONObject("options").getString("period"));
        assertEquals(period, value.getString("period"));
        assertEquals(source, value.getString("source"));
        assertTrue(value.get("bluetoothActive") instanceof Boolean);
        assertTrue(value.get("bluetoothDesired") instanceof Boolean);
        assertFalse(value.getString("bluetoothStatus").trim().isEmpty());
        JSONArray points = value.getJSONArray("points");
        assertTrue("Native report must include interval buckets", points.length() > 0);
        long end = points.getJSONObject(points.length() - 1).getLong("fim");
        assertTrue("Report predates native call", end >= call.getLong("started"));
        assertTrue("Report is in the future", end <= call.getLong("finished"));
        Calendar cursor = Calendar.getInstance(onMain(() -> operation.fusoAtual()), Locale.ROOT);
        cursor.setTimeInMillis(end);
        if ("DIA".equals(period)) {
            cursor.setTimeInMillis(end - 24L * HOUR_MS);
            assertEquals(24, points.length());
        } else {
            cursor.set(Calendar.HOUR_OF_DAY, 0);
            cursor.set(Calendar.MINUTE, 0);
            cursor.set(Calendar.SECOND, 0);
            cursor.set(Calendar.MILLISECOND, 0);
            if ("SEMANA".equals(period)) {
                int days = (cursor.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7;
                cursor.add(Calendar.DAY_OF_MONTH, -days);
            } else {
                cursor.set(Calendar.DAY_OF_MONTH, 1);
            }
        }
        for (int i = 0; i < points.length(); i++) {
            JSONObject point = points.getJSONObject(i);
            long start = cursor.getTimeInMillis();
            assertTrue("Unexpected extra bucket", start < end);
            assertEquals(start, point.getLong("inicio"));
            if ("DIA".equals(period)) {
                cursor.setTimeInMillis(start + HOUR_MS);
            } else {
                cursor.add(Calendar.DAY_OF_MONTH, 1);
            }
            cursor.setTimeInMillis(Math.min(end, cursor.getTimeInMillis()));
            assertEquals(cursor.getTimeInMillis(), point.getLong("fim"));
            assertFalse(point.getString("rotulo").trim().isEmpty());
            for (String metric : new String[] { "passagens", "visitasNaMedia", "saidasInferidas",
                    "tempoMedioMs", "picoBluetooth", "picoWifi", "permanenciaMediaEstimadaMs" }) {
                assertTrue("Negative " + metric, point.getLong(metric) >= 0L);
            }
        }
        assertEquals("Missing period buckets", end, cursor.getTimeInMillis());
    }

    private void assertPaused(JSONObject call) throws Exception {
        JSONObject value = successfulValue(call);
        assertFalse(value.getBoolean("bluetoothActive"));
        assertFalse(value.getBoolean("bluetoothDesired"));
        await("Bluetooth reader must really stop", () -> onMain(() ->
                !operation.bluetoothAtivo() && !serviceRunning(ServicoLeituraBluetooth.class)));
    }

    /**
     * Choosing Wi-Fi parks the reader without erasing the operator's wish: the screen
     * is on the network source, and going back to Bluetooth starts reading again.
     */
    private void assertWifiHandover(JSONObject call) throws Exception {
        JSONObject value = successfulValue(call);
        assertFalse(value.getBoolean("bluetoothActive"));
        assertTrue("Wi-Fi selection must not clear the persisted Bluetooth desire",
                value.getBoolean("bluetoothDesired"));
        String readingState = value.getString("readingState");
        assertTrue("The network source reports its own reading state, never an operator pause: "
                + readingState, readingState.equals("ATIVO") || readingState.equals("NAO_INICIADO")
                || readingState.equals("BLOQUEADO_ACAO_NECESSARIA"));
        await("Bluetooth reader must really stop", () -> onMain(() ->
                !operation.bluetoothAtivo() && !serviceRunning(ServicoLeituraBluetooth.class)));
    }

    private JSONObject successfulValue(JSONObject call) throws Exception {
        assertFalse("Native call rejected: " + call, call.has("error"));
        return call.getJSONObject("value");
    }

    private void setLocalChoice(RelatorioCobertura.Fonte source, boolean desired) throws Exception {
        onMain(() -> {
            assertFalse("Fixture must not have a running Bluetooth reader", operation.bluetoothAtivo());
            operation.selecionarFonteCobertura(source, System.currentTimeMillis());
            operation.marcarLeituraBluetoothDesejada(desired, System.currentTimeMillis());
            return null;
        });
    }

    private void assertLocalAndPersistedChoice(RelatorioCobertura.Fonte source, boolean desired)
            throws Exception {
        assertEquals(source, onMain(() -> operation.fonteCobertura()));
        assertEquals(desired, onMain(() -> operation.leituraBluetoothDesejada()).booleanValue());
        assertEquals(source.name(), persistedConfig(EsquemaBanco.CHAVE_FONTE_COBERTURA));
        assertEquals(desired ? "1" : "0", persistedConfig(EsquemaBanco.CHAVE_LEITURA_BLUETOOTH_DESEJADA));
    }

    private String persistedConfig(String key) {
        try (SQLiteDatabase database = SQLiteDatabase.openDatabase(
                context.getDatabasePath(EcoBanco.ARQUIVO).getAbsolutePath(), null,
                SQLiteDatabase.OPEN_READONLY);
                Cursor cursor = database.rawQuery("SELECT valor FROM config WHERE chave = ?",
                        new String[] { key })) {
            assertTrue("Missing persisted config: " + key, cursor.moveToFirst());
            String value = cursor.getString(0);
            assertFalse(cursor.moveToNext());
            return value;
        }
    }

    private void awaitPageAndObserveNativeCalls() throws Exception {
        await("Packaged React page and native dashboard", () -> jsTrue(
                "!!(window.Capacitor && document.querySelector('#dashboard-title')"
                + " && document.querySelector('select#report-period')"
                + " && document.querySelector('select#coverage-source')"
                + " && !document.querySelector('#coverage-source').disabled"
                + " && document.querySelector('#updates-title'))"));
        assertNoReactError();
        // Observe real promises without replacing their results or the native implementation.
        assertEquals("true", evaluate("(function() {"
                + "window.__ecoTest = {calls: []};"
                + "var original = window.Capacitor.nativePromise;"
                + "window.Capacitor.nativePromise = function(plugin, method, options) {"
                + "if (plugin !== 'EcoCoverage') return original.apply(this, arguments);"
                + "var call = {method: method, options: options || {}, started: Date.now(), done: false};"
                + "window.__ecoTest.calls.push(call);"
                + "var promise = original.apply(this, arguments);"
                + "promise.then(function(value) { call.value = value; call.finished = Date.now(); call.done = true; },"
                + "function(error) { call.error = {message: String(error && error.message || error),"
                + "code: String(error && error.code || '')}; call.finished = Date.now(); call.done = true; });"
                + "return promise; }; return true; })()"));
    }

    private JSONObject nativeCall(String method, JSONObject options) throws Exception {
        clearCalls();
        evaluate("window.Capacitor.nativePromise('EcoCoverage', " + JSONObject.quote(method)
                + ", " + options + ").catch(function() {}); true");
        return awaitCall(method, options.getString("period"));
    }

    private JSONObject changeSelectProgrammatically(String id, String value, String method,
            String period) throws Exception {
        awaitUiIdle();
        clearCalls();
        assertEquals("true", evaluate("(function() {"
                + "var select = document.getElementById(" + JSONObject.quote(id) + ");"
                + "if (!select || select.disabled) return false;"
                + "Object.getOwnPropertyDescriptor(HTMLSelectElement.prototype, 'value').set.call(select, "
                + JSONObject.quote(value) + ");"
                + "select.dispatchEvent(new Event('change', {bubbles: true})); return true; })()"));
        JSONObject call = awaitCall(method, period);
        successfulValue(call);
        awaitUiIdle();
        return call;
    }

    private JSONObject refreshReact() throws Exception {
        awaitUiIdle();
        String period = (String) jsValue("document.querySelector('#report-period').value");
        clearCalls();
        assertEquals("true", evaluate("(function() {"
                + "var button = document.querySelector('.refresh-button');"
                + "if (!button || button.disabled) return false; button.click(); return true; })()"));
        JSONObject call = awaitCall("refresh", period);
        successfulValue(call);
        awaitUiIdle();
        return call;
    }

    private void clearCalls() throws Exception {
        evaluate("window.__ecoTest.calls = []; true");
    }

    private JSONObject awaitCall(String method, String period) throws Exception {
        AtomicReference<JSONObject> found = new AtomicReference<>();
        await("Native " + method + "(" + period + ")", () -> {
            JSONArray calls = (JSONArray) jsValue("window.__ecoTest.calls");
            for (int i = calls.length() - 1; i >= 0; i--) {
                JSONObject call = calls.getJSONObject(i);
                if (method.equals(call.getString("method"))
                        && period.equals(call.getJSONObject("options").optString("period"))
                        && call.getBoolean("done")) {
                    found.set(call);
                    return true;
                }
            }
            return false;
        });
        return found.get();
    }

    private void awaitUiIdle() throws Exception {
        await("React dashboard request finished", () -> jsTrue(
                "!!document.querySelector('#coverage-source')"
                + " && !document.querySelector('#coverage-source').disabled"));
        assertNoReactError();
    }

    private void assertNoReactError() throws Exception {
        Object error = jsValue("document.querySelector('.error-notice')"
                + " ? document.querySelector('.error-notice').textContent : ''");
        assertEquals("React reported a native failure: " + error, "", error);
    }

    private Object jsValue(String expression) throws Exception {
        String encoded = evaluate("JSON.stringify((" + expression + "))");
        Object decoded = new JSONTokener(encoded).nextValue();
        assertTrue("JavaScript did not return JSON: " + encoded, decoded instanceof String);
        return new JSONTokener((String) decoded).nextValue();
    }

    private boolean jsTrue(String expression) throws Exception {
        return "true".equals(evaluate("(" + expression + ")"));
    }

    private String evaluate(String script) throws Exception {
        CountDownLatch complete = new CountDownLatch(1);
        AtomicReference<String> result = new AtomicReference<>();
        scenario.onActivity(activity -> activity.getBridge().getWebView().evaluateJavascript(script,
                value -> {
                    result.set(value);
                    complete.countDown();
                }));
        assertTrue("WebView JavaScript callback timed out",
                complete.await(CALLBACK_TIMEOUT_MS, TimeUnit.MILLISECONDS));
        assertNotNull(result.get());
        return result.get();
    }

    private <T> T onMain(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        new Handler(Looper.getMainLooper()).post(task);
        return task.get(CALLBACK_TIMEOUT_MS, TimeUnit.MILLISECONDS);
    }

    private void await(String description, Callable<Boolean> condition) throws Exception {
        await(description, ASYNC_TIMEOUT_MS, condition);
    }

    private void await(String description, long timeoutMs, Callable<Boolean> condition) throws Exception {
        long deadline = SystemClock.elapsedRealtime() + timeoutMs;
        do {
            if (condition.call()) {
                return;
            }
            long remaining = deadline - SystemClock.elapsedRealtime();
            if (remaining <= 0L) {
                break;
            }
            Thread.sleep(Math.min(100L, remaining));
        } while (SystemClock.elapsedRealtime() < deadline);
        fail(description + " timed out after " + timeoutMs + " ms");
    }

    private boolean hasBluetoothPermissions() {
        if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || (context.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)
                        == PackageManager.PERMISSION_GRANTED
                && context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                        == PackageManager.PERMISSION_GRANTED);
    }

    private boolean isPermissionPackage(CharSequence name) {
        if (name == null) {
            return false;
        }
        String packageName = name.toString();
        return packageName.contains("permissioncontroller") || packageName.contains("packageinstaller");
    }

    private void assertNoPermissionWindow(UiAutomation automation) {
        AccessibilityNodeInfo root = automation.getRootInActiveWindow();
        if (root != null) {
            try {
                assertFalse("Permission dialog is active", isPermissionPackage(root.getPackageName()));
            } finally {
                root.recycle();
            }
        }
    }

    private boolean serviceRunning(Class<?> serviceClass) {
        ActivityManager manager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        assertNotNull(manager);
        for (ActivityManager.RunningServiceInfo service : manager.getRunningServices(Integer.MAX_VALUE)) {
            if (serviceClass.getName().equals(service.service.getClassName())) {
                return true;
            }
        }
        return false;
    }
}
