package com.albertosem.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

public class MainActivity extends Activity {

    private WebView web;
    private Cromo cromo;
    private long ultimoAtras = 0;

    @Override
    protected void onCreate(Bundle guardado) {
        super.onCreate(guardado);

        FrameLayout raiz = new FrameLayout(this);
        web = new WebView(this);
        ProgressBar barra = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        barra.setMax(100);
        int alto = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 3, getResources().getDisplayMetrics());
        raiz.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        raiz.addView(barra, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, alto, Gravity.TOP));
        setContentView(raiz);

        cromo = new Cromo(this, barra);
        Web.configurar(this, web, cromo);

        if (guardado != null) web.restoreState(guardado);
        else web.loadUrl(Web.INICIO);

        // Se actualiza sola: al abrirla mira en GitHub si hay versión nueva.
        Actualizador.comprobar(this, false);
    }

    @Override
    protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        web.saveState(estado);
    }

    void mostrarError(String detalle) {
        web.loadUrl("file:///android_asset/error.html?m=" + Uri.encode(detalle == null ? "" : detalle));
    }

    @Override
    public void onBackPressed() {
        // 1) la web cierra lo que tenga abierto (panel de edición, página de un servicio, menú)
        web.evaluateJavascript(
                "(function(){if(window.__atrasApp){try{if(window.__atrasApp())return 1;}catch(e){}}return 0;})()",
                r -> {
                    if ("1".equals(r)) return;
                    // 2) doble pulsación para salir
                    long ahora = SystemClock.elapsedRealtime();
                    if (ahora - ultimoAtras < 2000) {
                        finish();
                    } else {
                        ultimoAtras = ahora;
                        Toast.makeText(this, "Pulsa otra vez atrás para salir", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    @Override
    protected void onActivityResult(int pedido, int codigo, Intent datos) {
        super.onActivityResult(pedido, codigo, datos);
        if (pedido == Cromo.PEDIR_ARCHIVO) cromo.resultado(codigo, datos);
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onDestroy() {
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
