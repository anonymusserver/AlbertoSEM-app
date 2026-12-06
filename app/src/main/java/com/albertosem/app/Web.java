package com.albertosem.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.net.http.SslError;
import android.webkit.CookieManager;
import android.webkit.SslErrorHandler;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.Map;

/** Configuración del WebView: la web va dentro del APK y se sirve desde una dirección https «falsa». */
final class Web {

    /** Así el móvil guarda las ediciones (localStorage) como en una web normal. */
    static final String HOST = "appassets.androidplatform.net";
    static final String INICIO = "https://" + HOST + "/index.html";

    private Web() { }

    static void toast(Activity a, String m) {
        a.runOnUiThread(() -> Toast.makeText(a, m, Toast.LENGTH_LONG).show());
    }

    static void abrirFuera(Activity a, Uri u) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, u);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
        } catch (Exception e) {
            toast(a, "No hay ninguna app para abrir este enlace.");
        }
    }

    static void configurar(Activity a, WebView w, Cromo c) {
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setSupportZoom(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setTextZoom(100);
        s.setUserAgentString(s.getUserAgentString() + " AlbertoSEM-App/" + BuildConfig.VERSION_NAME);

        CookieManager.getInstance().setAcceptCookie(true);

        w.setBackgroundColor(0xFF070707);
        w.setWebViewClient(new Navegador(a));
        w.setWebChromeClient(c);
    }

    /** Qué se abre dentro de la app (la web) y qué fuera (WhatsApp, enlaces externos). */
    static class Navegador extends WebViewClient {
        private final Activity act;

        Navegador(Activity a) {
            act = a;
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
            Uri u = req.getUrl();
            String esquema = u.getScheme() == null ? "" : u.getScheme().toLowerCase();
            if ((esquema.equals("http") || esquema.equals("https")) && HOST.equalsIgnoreCase(u.getHost())) return false;
            if (esquema.equals("about") || esquema.equals("data") || esquema.equals("blob") || esquema.equals("javascript")) return false;
            abrirFuera(act, u); // wa.me, tel:, mailto:, otras webs
            return true;
        }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest req) {
            Uri u = req.getUrl();
            if (u == null || !HOST.equalsIgnoreCase(u.getHost())) return null;
            String ruta = u.getPath() == null ? "/" : u.getPath();
            Map<String, String> cab = new HashMap<>();
            cab.put("Cache-Control", "no-cache");
            try {
                if (ruta.equals("/") || ruta.isEmpty()) ruta = "/index.html";
                String archivo = "web" + Uri.decode(ruta).replace("..", "");
                String t = "application/octet-stream";
                if (archivo.endsWith(".html")) t = "text/html";
                else if (archivo.endsWith(".js")) t = "application/javascript";
                else if (archivo.endsWith(".css")) t = "text/css";
                else if (archivo.endsWith(".json")) t = "application/json";
                else if (archivo.endsWith(".svg")) t = "image/svg+xml";
                else if (archivo.endsWith(".png")) t = "image/png";
                else if (archivo.endsWith(".jpg") || archivo.endsWith(".jpeg")) t = "image/jpeg";
                else if (archivo.endsWith(".webp")) t = "image/webp";
                else if (archivo.endsWith(".ico")) t = "image/x-icon";
                String enc = t.startsWith("text/") || t.contains("javascript") || t.contains("json") ? "utf-8" : null;
                return new WebResourceResponse(t, enc, 200, "OK", cab, act.getAssets().open(archivo));
            } catch (Exception e) {
                return new WebResourceResponse("text/plain", "utf-8", 404, "No encontrado", cab, new ByteArrayInputStream(new byte[0]));
            }
        }

        @Override
        public void onPageFinished(WebView v, String url) {
            CookieManager.getInstance().flush();
        }

        @Override
        public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError err) {
            if (req.isForMainFrame() && act instanceof MainActivity) {
                ((MainActivity) act).mostrarError(String.valueOf(err.getDescription()));
            }
        }

        @Override
        public void onReceivedSslError(WebView v, SslErrorHandler h, SslError e) {
            h.cancel();
        }
    }
}
