package fr.carnet.muscu;

import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.webkit.JavascriptInterface;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Fonctions Android appelables depuis le JavaScript (window.AndroidBridge). */
public class Bridge {
  private final MainActivity a;

  Bridge(MainActivity a) { this.a = a; }

  @JavascriptInterface
  public void restStart(double endAt, double total) {
    RestTimer.start(a, (long) endAt, (long) total);
  }

  @JavascriptInterface
  public void restStop() {
    RestTimer.stop(a);
  }

  @JavascriptInterface
  public void keepScreenOn(boolean on) {
    a.keepScreenOn(on);
  }

  /** Ouvre le menu Partager d'Android (Drive, mail, WhatsApp…) avec le fichier. */
  @JavascriptInterface
  public void shareFile(String name, String mime, String content) {
    try {
      File dir = new File(a.getCacheDir(), "share");
      dir.mkdirs();
      File f = new File(dir, safe(name));
      try (FileOutputStream o = new FileOutputStream(f)) {
        o.write(content.getBytes(StandardCharsets.UTF_8));
      }
      Uri uri = FileProvider.getUriForFile(a, a.getPackageName() + ".files", f);
      Intent send = new Intent(Intent.ACTION_SEND)
          .setType(baseMime(mime))
          .putExtra(Intent.EXTRA_STREAM, uri)
          .putExtra(Intent.EXTRA_SUBJECT, name)
          .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      a.startActivity(Intent.createChooser(send, "Envoyer " + name));
    } catch (Exception e) {
      toast("Partage impossible : " + e.getMessage());
    }
  }

  /** Enregistre le fichier dans le dossier Téléchargements du téléphone. */
  @JavascriptInterface
  public void saveFile(String name, String mime, String content) {
    try {
      byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
      if (Build.VERSION.SDK_INT >= 29) {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Downloads.DISPLAY_NAME, safe(name));
        v.put(MediaStore.Downloads.MIME_TYPE, baseMime(mime));
        v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
        Uri uri = a.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        if (uri == null) throw new Exception("stockage indisponible");
        try (OutputStream o = a.getContentResolver().openOutputStream(uri)) {
          if (o == null) throw new Exception("stockage indisponible");
          o.write(bytes);
        }
        toast(name + " enregistré dans Téléchargements");
      } else {
        File f = new File(a.getExternalFilesDir(null), safe(name));
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(bytes); }
        toast("Enregistré : " + f.getAbsolutePath());
      }
    } catch (Exception e) {
      toast("Enregistrement impossible : " + e.getMessage());
    }
  }

  private void toast(final String msg) {
    a.runOnUiThread(() -> Toast.makeText(a, msg, Toast.LENGTH_LONG).show());
  }

  private static String safe(String n) {
    String s = n == null ? "fichier" : n.replaceAll("[\\\\/:*?\"<>|]", "_");
    return s.isEmpty() ? "fichier" : s;
  }

  private static String baseMime(String m) {
    if (m == null || m.isEmpty()) return "application/octet-stream";
    int i = m.indexOf(';');
    return (i >= 0 ? m.substring(0, i) : m).trim();
  }
}
