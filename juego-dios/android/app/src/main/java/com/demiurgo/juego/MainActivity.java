package com.demiurgo.juego;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.pm.ApplicationInfo;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.view.DisplayCutout;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Locale;

/** Muestra el juego a pantalla completa. Todo se sirve desde el propio APK: no usa Internet. */
public class MainActivity extends Activity {
    private static final String HOST = "demiurgo.local";
    private WebView web;
    private boolean lista;

    @Override
    @SuppressLint("SetJavaScriptEnabled")
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        try {
            web = new WebView(this);
        } catch (RuntimeException e) {
            Toast.makeText(this, R.string.sin_webview, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        if ((getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            WebView.setWebContentsDebuggingEnabled(true);
        }
        web.setBackgroundColor(getColorCielo());
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setSupportZoom(false);
        s.setTextZoom(100);
        web.setWebViewClient(new Cliente());
        web.setOnApplyWindowInsetsListener((v, in) -> {
            enviarMargenes(in);
            return in;
        });
        setContentView(web);
        pantallaCompleta();
        web.loadUrl("https://" + HOST + "/index.html");
    }

    private int getColorCielo() {
        return getResources().getColor(R.color.cielo, getTheme());
    }

    /** Pasa al juego el hueco de la cámara y de las barras, en píxeles CSS. */
    private void enviarMargenes(WindowInsets in) {
        int l = 0, t = 0, r = 0, b = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Insets i = in.getInsets(WindowInsets.Type.displayCutout() | WindowInsets.Type.systemBars());
            l = i.left; t = i.top; r = i.right; b = i.bottom;
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            DisplayCutout c = in.getDisplayCutout();
            if (c != null) {
                l = c.getSafeInsetLeft(); t = c.getSafeInsetTop(); r = c.getSafeInsetRight(); b = c.getSafeInsetBottom();
            }
        }
        if (!lista) return;
        float d = getResources().getDisplayMetrics().density;
        js(String.format(Locale.US, "window.demiInsets&&demiInsets(%.1f,%.1f,%.1f,%.1f)", t / d, r / d, b / d, l / d));
    }

    private void js(String codigo) {
        if (web != null) web.evaluateJavascript(codigo, null);
    }

    @SuppressWarnings("deprecation")
    private void pantallaCompleta() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.systemBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean foco) {
        super.onWindowFocusChanged(foco);
        if (foco) pantallaCompleta();
    }

    @Override
    protected void onPause() {
        // Guarda la partida antes de congelar el WebView.
        if (web != null) {
            web.evaluateJavascript("window.demiPause&&demiPause()", r -> { });
            web.onPause();
        }
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) {
            web.onResume();
            js("window.demiResume&&demiResume()");
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    /** El botón Atrás cierra fichas y menús; en la portada sale del juego. */
    @Override
    @SuppressWarnings("deprecation")
    @SuppressLint("GestureBackNavigation")
    public void onBackPressed() {
        if (web == null) {
            finish();
            return;
        }
        web.evaluateJavascript("window.demiBack?demiBack():false", r -> {
            if (!"true".equals(r)) finish();
        });
    }

    private final class Cliente extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest req) {
            if (!HOST.equals(req.getUrl().getHost())) return vacia();
            String ruta = req.getUrl().getPath();
            if (ruta == null || ruta.contains("..")) return vacia();
            try {
                InputStream in = getAssets().open(ruta.substring(1));
                return new WebResourceResponse(tipo(ruta), "utf-8", in);
            } catch (IOException e) {
                return vacia();
            }
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
            return !HOST.equals(req.getUrl().getHost());
        }

        @Override
        public void onPageFinished(WebView v, String url) {
            lista = true;
            v.requestApplyInsets();
        }

        /** Si Android mata el proceso de dibujo por memoria, se vuelve a crear la pantalla. */
        @Override
        public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
            web = null;
            v.destroy();
            recreate();
            return true;
        }

        private WebResourceResponse vacia() {
            return new WebResourceResponse("text/plain", "utf-8", 404, "No encontrado", Collections.emptyMap(), null);
        }

        private String tipo(String r) {
            if (r.endsWith(".html")) return "text/html";
            if (r.endsWith(".js")) return "text/javascript";
            if (r.endsWith(".css")) return "text/css";
            if (r.endsWith(".woff2")) return "font/woff2";
            return "application/octet-stream";
        }
    }
}
