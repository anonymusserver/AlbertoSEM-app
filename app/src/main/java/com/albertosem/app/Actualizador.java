package com.albertosem.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Busca en GitHub (Releases) si hay una versión nueva del APK y la instala. */
final class Actualizador {

    private static final String TIPO_APK = "application/vnd.android.package-archive";
    private static boolean buscando = false;

    private Actualizador() { }

    static void comprobar(Activity act, boolean manual) {
        String repo = BuildConfig.REPO;
        if (repo == null || repo.isEmpty()) {
            if (manual) Web.toast(act, "Esta versión no tiene configuradas las actualizaciones.");
            return;
        }
        if (buscando) return;
        buscando = true;
        if (manual) Web.toast(act, "Buscando actualización…");
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL("https://api.github.com/repos/" + repo + "/releases?per_page=30").openConnection();
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setRequestProperty("User-Agent", "AlbertoSEMTattoo");
                c.setConnectTimeout(10000);
                c.setReadTimeout(15000);
                if (c.getResponseCode() != 200) throw new Exception("GitHub respondió " + c.getResponseCode());
                String texto;
                try (InputStream in = c.getInputStream()) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] b = new byte[8192];
                    int n;
                    while ((n = in.read(b)) > 0) out.write(b, 0, n);
                    texto = new String(out.toByteArray(), StandardCharsets.UTF_8);
                }
                // Versiones publicadas como app-1, app-2...
                JSONArray todas = new JSONArray(texto);
                JSONObject j = null;
                int nueva = 0;
                for (int k = 0; k < todas.length(); k++) {
                    JSONObject x = todas.getJSONObject(k);
                    String tag = x.optString("tag_name", "");
                    if (!tag.startsWith("app-")) continue;
                    int n = Integer.parseInt("0" + tag.replaceAll("[^0-9]", ""));
                    if (n > nueva) { nueva = n; j = x; }
                }
                if (j == null) throw new Exception("todavía no hay ninguna versión publicada");
                String apk = null;
                JSONArray assets = j.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.getJSONObject(i);
                        if (a.optString("name").toLowerCase().endsWith(".apk")) {
                            apk = a.optString("browser_download_url");
                            break;
                        }
                    }
                }
                final String enlace = apk;
                final int nv = nueva;
                if (nv > BuildConfig.VERSION_CODE && enlace != null) {
                    act.runOnUiThread(() -> preguntar(act, nv, enlace));
                } else if (manual) {
                    Web.toast(act, "Ya tienes la última versión (" + BuildConfig.VERSION_NAME + ").");
                }
            } catch (Exception e) {
                if (manual) Web.toast(act, "No se ha podido comprobar: " + e.getMessage());
            } finally {
                buscando = false;
            }
        }).start();
    }

    private static void preguntar(Activity act, int version, String enlace) {
        if (act.isFinishing()) return;
        new AlertDialog.Builder(act)
                .setTitle("Nueva versión de Alberto SEM Tattoo")
                .setMessage("Hay una versión nueva (1." + version + "). Tienes la " + BuildConfig.VERSION_NAME + ".\n\n¿La descargo e instalo ahora?")
                .setPositiveButton("Actualizar", (d, i) -> descargar(act, version, enlace))
                .setNegativeButton("Más tarde", null)
                .show();
    }

    private static void descargar(Activity act, int version, String enlace) {
        if (!act.getPackageManager().canRequestPackageInstalls()) {
            Web.toast(act, "Activa «Permitir de esta fuente» para Alberto SEM Tattoo y vuelve a pulsar Actualizar.");
            try {
                act.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + act.getPackageName())));
            } catch (Exception ignored) {
            }
            return;
        }
        DownloadManager dm = (DownloadManager) act.getSystemService(Context.DOWNLOAD_SERVICE);
        DownloadManager.Request r = new DownloadManager.Request(Uri.parse(enlace));
        r.setTitle("Alberto SEM Tattoo 1." + version);
        r.setMimeType(TIPO_APK);
        r.setDestinationInExternalFilesDir(act, Environment.DIRECTORY_DOWNLOADS, "AlbertoSEMTattoo-" + version + "-" + System.currentTimeMillis() + ".apk");
        r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        final long id = dm.enqueue(r);
        Web.toast(act, "Descargando la actualización…");

        Context app = act.getApplicationContext();
        BroadcastReceiver fin = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                if (i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1) != id) return;
                try {
                    app.unregisterReceiver(this);
                } catch (Exception ignored) {
                }
                Uri u = dm.getUriForDownloadedFile(id);
                if (u == null) {
                    Web.toast(act, "La descarga de la actualización ha fallado.");
                    return;
                }
                Intent instalar = new Intent(Intent.ACTION_VIEW);
                instalar.setDataAndType(u, TIPO_APK);
                instalar.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    app.startActivity(instalar);
                } catch (Exception e) {
                    Web.toast(act, "Abre la notificación de descarga para instalar la actualización.");
                }
            }
        };
        IntentFilter filtro = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(fin, filtro, Context.RECEIVER_EXPORTED);
        else app.registerReceiver(fin, filtro);
    }
}
