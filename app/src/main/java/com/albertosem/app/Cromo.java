package com.albertosem.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.widget.ProgressBar;

/** Barra de carga y selector de archivos (planos, fotos, Word, Excel...). */
class Cromo extends WebChromeClient {

    static final int PEDIR_ARCHIVO = 4321;

    private final Activity act;
    private final ProgressBar barra;
    private ValueCallback<Uri[]> pendiente;
    private Uri fotoCamara;

    Cromo(Activity a, ProgressBar b) {
        act = a;
        barra = b;
    }

    @Override
    public void onProgressChanged(WebView v, int p) {
        if (barra == null) return;
        barra.setProgress(p);
        barra.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
    }

    @Override
    public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams params) {
        if (pendiente != null) pendiente.onReceiveValue(null);
        pendiente = cb;
        fotoCamara = null;

        boolean soloImagenes = false;
        String[] tipos = params.getAcceptTypes();
        if (tipos != null && tipos.length > 0) {
            soloImagenes = true;
            for (String t : tipos) {
                if (t == null || t.trim().isEmpty() || !t.trim().startsWith("image/")) {
                    soloImagenes = false;
                    break;
                }
            }
        }

        Intent elegir = new Intent(Intent.ACTION_GET_CONTENT);
        elegir.addCategory(Intent.CATEGORY_OPENABLE);
        elegir.setType(soloImagenes ? "image/*" : "*/*");
        if (params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
            elegir.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        }

        Intent selector = Intent.createChooser(elegir, "Elegir archivo");

        // Opción de hacer la foto con la cámara en ese momento.
        try {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, "AlbertoSEM_" + System.currentTimeMillis() + ".jpg");
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AlbertoSEMTattoo");
            fotoCamara = act.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (fotoCamara != null) {
                Intent camara = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                camara.putExtra(MediaStore.EXTRA_OUTPUT, fotoCamara);
                camara.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                selector.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{camara});
            }
        } catch (Exception e) {
            fotoCamara = null;
        }

        try {
            act.startActivityForResult(selector, PEDIR_ARCHIVO);
        } catch (Exception e) {
            borrarFotoVacia();
            pendiente = null;
            return false;
        }
        return true;
    }

    void resultado(int codigo, Intent datos) {
        if (pendiente == null) return;
        Uri[] r = null;
        if (codigo == Activity.RESULT_OK) {
            ClipData clip = datos == null ? null : datos.getClipData();
            Uri uno = datos == null ? null : datos.getData();
            if (clip != null && clip.getItemCount() > 0) {
                r = new Uri[clip.getItemCount()];
                for (int i = 0; i < clip.getItemCount(); i++) r[i] = clip.getItemAt(i).getUri();
                borrarFotoVacia();
            } else if (uno != null) {
                r = new Uri[]{uno};
                borrarFotoVacia();
            } else if (fotoCamara != null) {
                r = new Uri[]{fotoCamara}; // la foto recién hecha
            }
        } else {
            borrarFotoVacia();
        }
        pendiente.onReceiveValue(r);
        pendiente = null;
        fotoCamara = null;
    }

    private void borrarFotoVacia() {
        if (fotoCamara == null) return;
        try {
            act.getContentResolver().delete(fotoCamara, null, null);
        } catch (Exception ignored) {
        }
        fotoCamara = null;
    }
}
