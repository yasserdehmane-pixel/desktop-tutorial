package fr.carnet.muscu;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import android.os.Vibrator;

/**
 * Chrono de repos natif :
 *  - notification permanente avec décompte en direct (écran verrouillé compris) + boutons +30 s / Arrêter
 *  - alarme exacte qui sonne et vibre à la fin, même appli fermée.
 */
public class RestTimer {
  static final String CH_RUN = "repos_en_cours";
  static final String CH_END = "repos_termine";
  static final int ID_RUN = 1, ID_END = 2;
  static final String ACT_END = "fr.carnet.muscu.REST_END";
  static final String ACT_PLUS = "fr.carnet.muscu.REST_PLUS30";
  static final String ACT_STOP = "fr.carnet.muscu.REST_STOP";
  static final long[] VIBRATION = {0, 400, 200, 400, 200, 600};

  static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences("rest", Context.MODE_PRIVATE);
  }

  static void createChannels(Context c) {
    NotificationManager nm = c.getSystemService(NotificationManager.class);
    NotificationChannel run = new NotificationChannel(CH_RUN, "Repos en cours", NotificationManager.IMPORTANCE_LOW);
    run.setDescription("Décompte du temps de repos");
    run.setShowBadge(false);
    run.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
    nm.createNotificationChannel(run);

    NotificationChannel end = new NotificationChannel(CH_END, "Fin du repos", NotificationManager.IMPORTANCE_HIGH);
    end.setDescription("Sonnerie et vibration à la fin du repos");
    end.enableVibration(true);
    end.setVibrationPattern(VIBRATION);
    end.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
    end.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
        new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build());
    nm.createNotificationChannel(end);
  }

  static PendingIntent broadcast(Context c, String action, int code) {
    Intent i = new Intent(c, RestReceiver.class).setAction(action);
    return PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }

  static PendingIntent openApp(Context c) {
    Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
    return PendingIntent.getActivity(c, 10, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }

  static void start(Context c, long endAt, long total) {
    prefs(c).edit().putLong("endAt", endAt).putLong("total", total).apply();
    NotificationManager nm = c.getSystemService(NotificationManager.class);
    nm.cancel(ID_END);
    showRunning(c, endAt);
    schedule(c, endAt);
  }

  static void showRunning(Context c, long endAt) {
    createChannels(c);
    long left = Math.max(1000, endAt - System.currentTimeMillis());
    // Base du Chronometer = horloge "elapsedRealtime" au moment de la fin du repos
    long base = SystemClock.elapsedRealtime() + (endAt - System.currentTimeMillis());
    String fin = new SimpleDateFormat("HH:mm:ss", Locale.FRANCE).format(new Date(endAt));
    RemoteViews small = new RemoteViews(c.getPackageName(), R.layout.notif_rest);
    small.setChronometer(R.id.chrono, base, null, true);
    small.setChronometerCountDown(R.id.chrono, true);
    small.setTextViewText(R.id.label, "Repos en cours\nfin à " + fin);
    RemoteViews big = new RemoteViews(c.getPackageName(), R.layout.notif_rest_big);
    big.setChronometer(R.id.chrono, base, null, true);
    big.setChronometerCountDown(R.id.chrono, true);
    big.setTextViewText(R.id.label, "Fin à " + fin + " · prépare la série suivante 💪");
    Notification n = new Notification.Builder(c, CH_RUN)
        .setSmallIcon(R.drawable.ic_stat_timer)
        .setContentTitle("Repos en cours")
        .setContentText("Fin à " + fin)
        .setStyle(new Notification.DecoratedCustomViewStyle())
        .setCustomContentView(small)
        .setCustomBigContentView(big)
        .setCustomHeadsUpContentView(small)
        .setShowWhen(false)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setColor(0xFF9695E8)
        .setCategory(Notification.CATEGORY_PROGRESS)
        .setVisibility(Notification.VISIBILITY_PUBLIC)
        .setContentIntent(openApp(c))
        .setTimeoutAfter(left + 1500)
        .addAction(new Notification.Action.Builder(
            Icon.createWithResource(c, R.drawable.ic_stat_timer), "+30 s", broadcast(c, ACT_PLUS, 2)).build())
        .addAction(new Notification.Action.Builder(
            Icon.createWithResource(c, R.drawable.ic_stat_timer), "Arrêter", broadcast(c, ACT_STOP, 3)).build())
        .build();
    try { c.getSystemService(NotificationManager.class).notify(ID_RUN, n); } catch (SecurityException ignored) {}
  }

  static void schedule(Context c, long endAt) {
    AlarmManager am = c.getSystemService(AlarmManager.class);
    PendingIntent pi = broadcast(c, ACT_END, 1);
    am.cancel(pi);
    if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
      am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pi);
    } else {
      am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pi);
    }
  }

  static void stop(Context c) {
    prefs(c).edit().putLong("endAt", 0).putLong("total", 0).apply();
    c.getSystemService(AlarmManager.class).cancel(broadcast(c, ACT_END, 1));
    c.getSystemService(NotificationManager.class).cancel(ID_RUN);
  }

  /** Appelé par l'alarme à la fin du repos. */
  static void finish(Context c) {
    long endAt = prefs(c).getLong("endAt", 0);
    if (endAt == 0) return; // arrêté entre-temps
    stop(c);
    if (MainActivity.resumed) {
      // Appli à l'écran : le carnet bipe déjà, on ajoute juste la vibration
      vibrate(c);
      return;
    }
    createChannels(c);
    Notification n = new Notification.Builder(c, CH_END)
        .setSmallIcon(R.drawable.ic_stat_timer)
        .setContentTitle("Repos terminé — go ! 💪")
        .setContentText("C'est l'heure de la série suivante")
        .setColor(0xFF9695E8)
        .setCategory(Notification.CATEGORY_ALARM)
        .setVisibility(Notification.VISIBILITY_PUBLIC)
        .setAutoCancel(true)
        .setContentIntent(openApp(c))
        .setTimeoutAfter(5 * 60 * 1000)
        .build();
    try { c.getSystemService(NotificationManager.class).notify(ID_END, n); } catch (SecurityException ignored) {}
  }

  static void plus30(Context c) {
    SharedPreferences p = prefs(c);
    long endAt = p.getLong("endAt", 0), total = p.getLong("total", 0);
    if (endAt == 0) return;
    start(c, endAt + 30000, total + 30000);
  }

  static void vibrate(Context c) {
    try {
      Vibrator v = c.getSystemService(Vibrator.class);
      if (v != null) v.vibrate(VibrationEffect.createWaveform(VIBRATION, -1));
    } catch (Exception ignored) {}
  }

  /** Remet le chrono du carnet à jour avec l'état natif (après +30 s / Arrêter depuis la notification). */
  static void syncToWeb(Context c) {
    MainActivity m = MainActivity.current.get();
    if (m == null) return;
    SharedPreferences p = prefs(c);
    long endAt = p.getLong("endAt", 0), total = p.getLong("total", 0);
    if (endAt > System.currentTimeMillis()) {
      m.runJs("window.__nativeRestSync && window.__nativeRestSync(" + endAt + "," + total + ")");
    } else {
      m.runJs("window.__nativeRestSync && window.__nativeRestSync(0,0)");
    }
  }
}
