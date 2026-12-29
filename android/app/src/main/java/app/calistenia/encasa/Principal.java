package app.calistenia.encasa;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Muestra la interfaz web incluida en el APK y le presta los sensores, la voz y los archivos del teléfono. */
public final class Principal extends Activity {
    // Dominio reservado por Android para contenido local: nunca sale a la red.
    private static final String SITIO = "https://appassets.androidplatform.net/";
    private static final int PIDE_PERMISOS = 1, PIDE_ARCHIVO = 2, PIDE_DESTINO = 3;
    private static final Map<String, String> TIPOS = Map.of("html", "text/html", "css", "text/css", "js", "text/javascript", "svg", "image/svg+xml", "woff2", "font/woff2", "png", "image/png");

    private WebView web;
    private Voz voz;
    private ValueCallback<Uri[]> eligeArchivo;
    private String porGuardar, porEmpezar;
    private static long ultimoCierre;
    private volatile String margenes = "[0,0]";
    private final Runnable avisaDato = () -> llama("alDato");

    @Override protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        voz = new Voz(this);
        FrameLayout marco = new FrameLayout(this);
        marco.setBackgroundColor(getColor(R.color.azul));
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.azul));
        marco.addView(web, new FrameLayout.LayoutParams(-1, -1));
        setContentView(marco);
        ajustaBordes(marco);
        revisaVersion();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        // Con la pantalla bloqueada la interfaz sigue sumando distancia y hablando.
        web.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false);
        web.addJavascriptInterface(new Puente(), "Nativo");
        web.setWebViewClient(new Cliente());
        web.setWebChromeClient(new Cromo());
        if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) WebView.setWebContentsDebuggingEnabled(true);
        Registro.alCambiar = avisaDato;
        web.loadUrl(SITIO + "index.html");
    }

    private void llama(String funcion, String... args) {
        StringBuilder a = new StringBuilder();
        for (String x : args) a.append(a.length() > 0 ? "," : "").append(x);
        String js = "window." + funcion + "&&window." + funcion + "(" + a + ")";
        runOnUiThread(() -> { if (web != null) web.evaluateJavascript(js, null); });
    }

    private void ajustaBordes(View marco) {
        if (Build.VERSION.SDK_INT < 30) return; // antes de Android 11 el sistema deja el espacio
        getWindow().setDecorFitsSystemWindows(false);
        WindowManager.LayoutParams w = getWindow().getAttributes(); w.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; getWindow().setAttributes(w);
        getWindow().setStatusBarColor(0); getWindow().setNavigationBarColor(0);
        boolean oscuro = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        marco.setOnApplyWindowInsetsListener((v, in) -> {
            Insets b = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()), t = in.getInsets(WindowInsets.Type.ime());
            v.setPadding(b.left, 0, b.right, t.bottom);
            float d = getResources().getDisplayMetrics().density;
            int arriba = Math.round(b.top / d), abajo = t.bottom > 0 ? 0 : Math.round(b.bottom / d);
            margenes = "[" + arriba + "," + abajo + "]";
            llama("alMargen", String.valueOf(arriba), String.valueOf(abajo));
            return WindowInsets.CONSUMED;
        });
        WindowInsetsController c = getWindow().getInsetsController();
        if (c != null) c.setSystemBarsAppearance(oscuro ? 0 : WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS, WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS | WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
    }

    private void revisaVersion() {
        PackageInfo p = WebView.getCurrentWebViewPackage();
        int v = 0; try { v = p == null ? 0 : Integer.parseInt(p.versionName.split("\\.")[0]); } catch (RuntimeException e) { v = 999; }
        if (v < 108) avisaVersion("La app necesita una versión reciente de «Android System WebView» o de Chrome. Actualízala en Play Store y vuelve a abrirla.");
    }
    private void avisaVersion(String texto) {
        PackageInfo p = WebView.getCurrentWebViewPackage();
        new AlertDialog.Builder(this).setTitle("Actualiza un componente").setMessage(texto)
            .setPositiveButton("Actualizar", (x, y) -> abre(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + (p == null ? "com.google.android.webview" : p.packageName))))).setNegativeButton("Seguir así", null).show();
    }

    private boolean abre(Intent i) { try { startActivity(i); return true; } catch (ActivityNotFoundException e) { Toast.makeText(this, "No hay una app para abrir eso", Toast.LENGTH_LONG).show(); return false; } }

    @SuppressWarnings("deprecation") @Override public void onBackPressed() {
        web.evaluateJavascript("!!(window.alAtras&&window.alAtras())", r -> { if (!"true".equals(r)) moveTaskToBack(true); });
    }

    @Override protected void onDestroy() {
        if (Registro.alCambiar == avisaDato) Registro.alCambiar = null; voz.cierra();
        WebView w = web; web = null; ((FrameLayout) w.getParent()).removeView(w); w.destroy();
        super.onDestroy();
    }

    // ---- permisos y arranque de la salida ----
    private void empieza(String cfg) {
        boolean gps = true, pasos = false;
        try { JSONObject c = new JSONObject(cfg); gps = c.optBoolean("gps", true); pasos = c.optBoolean("pasos"); } catch (Exception e) { /* valores por defecto */ }
        porEmpezar = cfg; List<String> faltan = new ArrayList<>();
        if (gps && !Seguimiento.tiene(this, Manifest.permission.ACCESS_FINE_LOCATION)) { faltan.add(Manifest.permission.ACCESS_FINE_LOCATION); faltan.add(Manifest.permission.ACCESS_COARSE_LOCATION); }
        if (pasos && !Seguimiento.puedeContar(this)) faltan.add(Manifest.permission.ACTIVITY_RECOGNITION);
        // Las notificaciones son opcionales: se preguntan una sola vez.
        if (Build.VERSION.SDK_INT >= 33 && !Seguimiento.tiene(this, Manifest.permission.POST_NOTIFICATIONS) && !getPreferences(MODE_PRIVATE).getBoolean("avisos", false)) {
            faltan.add(Manifest.permission.POST_NOTIFICATIONS); getPreferences(MODE_PRIVATE).edit().putBoolean("avisos", true).apply();
        }
        if (faltan.isEmpty()) arranca(); else requestPermissions(faltan.toArray(new String[0]), PIDE_PERMISOS);
    }
    @Override public void onRequestPermissionsResult(int codigo, String[] p, int[] r) { if (codigo == PIDE_PERMISOS && porEmpezar != null) arranca(); }

    private void arranca() {
        String cfg = porEmpezar; porEmpezar = null; boolean gps = true;
        try { gps = new JSONObject(cfg).optBoolean("gps", true); } catch (Exception e) { /* valor por defecto */ }
        if (gps && !Seguimiento.tiene(this, Manifest.permission.ACCESS_FINE_LOCATION)) { listo(Seguimiento.tiene(this, Manifest.permission.ACCESS_COARSE_LOCATION) ? "aproximada" : "permiso"); return; }
        if (gps && !getSystemService(LocationManager.class).isProviderEnabled(LocationManager.GPS_PROVIDER)) { listo("apagada"); return; }
        if (!gps && !Seguimiento.puedeContar(this)) { listo("pasos"); return; }
        Registro.abre(cfg);
        try { startForegroundService(new Intent(this, Seguimiento.class)); listo("ok"); } catch (RuntimeException e) { Registro.cierra(); listo("error"); }
    }
    private void listo(String r) { llama("alEmpezar", JSONObject.quote(r)); }

    // ---- archivos ----
    @Override protected void onActivityResult(int codigo, int r, Intent i) {
        Uri u = r == RESULT_OK && i != null ? i.getData() : null;
        if (codigo == PIDE_ARCHIVO && eligeArchivo != null) { eligeArchivo.onReceiveValue(u == null ? null : new Uri[]{u}); eligeArchivo = null; }
        if (codigo == PIDE_DESTINO && porGuardar != null) {
            String t = porGuardar; porGuardar = null; if (u == null) return;
            try (OutputStream o = getContentResolver().openOutputStream(u, "wt")) { o.write(t.getBytes(StandardCharsets.UTF_8)); Toast.makeText(this, "Archivo guardado", Toast.LENGTH_SHORT).show(); } catch (IOException | RuntimeException e) { Toast.makeText(this, "No se pudo guardar el archivo", Toast.LENGTH_LONG).show(); }
        }
    }

    /** Funciones que la interfaz puede llamar como window.Nativo. Llegan en otro hilo. */
    private final class Puente {
        @JavascriptInterface public String margenes() { return margenes; }
        @JavascriptInterface public String sensores() {
            SensorManager s = getSystemService(SensorManager.class);
            return "{\"pasos\":" + (s.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null || s.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null) + ",\"barometro\":" + (s.getDefaultSensor(Sensor.TYPE_PRESSURE) != null) + "}";
        }
        @JavascriptInterface public void empieza(String cfg) { runOnUiThread(() -> Principal.this.empieza(cfg)); }
        @JavascriptInterface public String activa() { return Registro.config(); }
        @JavascriptInterface public String lee(int desde) { return Registro.lee(desde); }
        @JavascriptInterface public boolean cuenta() { return Seguimiento.puedeContar(Principal.this); }
        @JavascriptInterface public void pausa(boolean si) { runOnUiThread(() -> { Seguimiento s = Seguimiento.vivo; if (s != null) s.cambia(si); }); }
        @JavascriptInterface public void termina() { Registro.cierra(); runOnUiThread(() -> { if (Seguimiento.vivo != null) startService(new Intent(Principal.this, Seguimiento.class).setAction(Seguimiento.TERMINA)); }); }
        @JavascriptInterface public void texto(String t) { runOnUiThread(() -> { Seguimiento s = Seguimiento.vivo; if (s != null) s.escribe(t); }); }
        @JavascriptInterface public void di(String t) { voz.di(t); }
        @JavascriptInterface public void calla() { voz.calla(); }
        @JavascriptInterface public void pantalla(boolean encendida) { runOnUiThread(() -> { if (encendida) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }); }
        @JavascriptInterface public void ajustes(String cual) {
            runOnUiThread(() -> abre("ubicacion".equals(cual) ? new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS) : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))));
        }
        @JavascriptInterface public void guarda(String nombre, String tipo, String contenido) {
            runOnUiThread(() -> { porGuardar = contenido; try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(tipo).putExtra(Intent.EXTRA_TITLE, nombre), PIDE_DESTINO); } catch (ActivityNotFoundException e) { porGuardar = null; Toast.makeText(Principal.this, "No hay dónde guardar el archivo", Toast.LENGTH_LONG).show(); } });
        }
    }

    private final class Cliente extends WebViewClient {
        @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest q) {
            Uri u = q.getUrl(); String ruta = u.getPath() == null ? "" : u.getPath().substring(1);
            try {
                if (!u.toString().startsWith(SITIO) || ruta.contains("..")) throw new IOException();
                String tipo = TIPOS.getOrDefault(ruta.substring(ruta.lastIndexOf('.') + 1), "application/octet-stream");
                WebResourceResponse r = new WebResourceResponse(tipo, tipo.startsWith("text/") || tipo.endsWith("xml") ? "utf-8" : null, getAssets().open("www/" + ruta));
                r.setResponseHeaders(Map.of("Cache-Control", "no-cache", "Access-Control-Allow-Origin", "*")); return r;
            } catch (IOException e) { return new WebResourceResponse("text/plain", "utf-8", 404, "No existe", Map.of(), new java.io.ByteArrayInputStream(new byte[0])); }
        }
        // Los enlaces de fuera (YouTube) se abren en su app o en el navegador.
        @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest q) {
            Uri u = q.getUrl(); if (u.toString().startsWith(SITIO)) return false;
            if ("https".equals(u.getScheme())) abre(new Intent(Intent.ACTION_VIEW, u)); return true;
        }
        // Android puede cerrar el proceso que dibuja para liberar memoria. La salida sigue en el servicio y se retoma.
        @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
            long ahora = SystemClock.elapsedRealtime(); boolean seguido = ultimoCierre > 0 && ahora - ultimoCierre < 60_000; ultimoCierre = ahora;
            if (seguido && d.didCrash()) avisaVersion("«Android System WebView» se cerró dos veces seguidas. Actualízalo en Play Store y vuelve a abrir la app."); else recreate();
            return true;
        }
    }

    private final class Cromo extends WebChromeClient {
        @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> r, FileChooserParams p) {
            if (eligeArchivo != null) eligeArchivo.onReceiveValue(null); eligeArchivo = r;
            try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), PIDE_ARCHIVO); return true; } catch (ActivityNotFoundException e) { eligeArchivo = null; return false; }
        }
    }
}
