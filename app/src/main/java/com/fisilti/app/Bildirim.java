package com.fisilti.app;

import android.app.*;
import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.*;

/* Mesaj sesi ve titreşimi alarm kanalından verilir (sessizde, aramadayken de duyulur).
   "Rahatsız Etme erişimi" verildiyse çalma süresince Rahatsız Etme kapatılıp sonra geri alınır. */
class Bildirim {
  private static final Handler h = new Handler(Looper.getMainLooper());
  private static MediaPlayer mp;
  private static Context app;
  private static boolean zil, msg;
  private static int eskiFiltre = -1, eskiSes = -1;
  private static long son;
  private static final Runnable bitir = () -> msgDur();

  static boolean dndIzni(Context c) {
    return c.getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted();
  }

  private static void dnd(Context c) {
    try {
      NotificationManager nm = c.getSystemService(NotificationManager.class);
      if (zil || msg) {
        int f = nm.getCurrentInterruptionFilter();
        if (dndIzni(c) && f != NotificationManager.INTERRUPTION_FILTER_ALL) {
          if (eskiFiltre < 0) eskiFiltre = f;
          nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
        }
      } else if (eskiFiltre >= 0) {
        nm.setInterruptionFilter(eskiFiltre);
        eskiFiltre = -1;
      }
    } catch (Exception e) {}
  }

  static synchronized void zilDurumu(Context c, boolean v) { zil = v; dnd(c); }

  /* mesaj kanalı: sesi ve titreşimi biz veriyoruz, kanal sessiz */
  static String kanal(Context c, String ad, String isim) {
    String id = ad + (dndIzni(c) ? "d" : "");
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationManager nm = c.getSystemService(NotificationManager.class);
      NotificationChannel ch = new NotificationChannel(id, isim, NotificationManager.IMPORTANCE_HIGH);
      ch.setSound(null, null);
      ch.enableVibration(true);
      ch.setVibrationPattern(new long[]{0, 1});
      ch.setBypassDnd(true);
      nm.createNotificationChannel(ch);
    }
    return id;
  }

  private static Uri varsayilan(Context c) {
    return Uri.parse("android.resource://" + c.getPackageName() + "/" + R.raw.msg_tone);
  }

  private static MediaPlayer hazirla(Context c, Uri u, AudioAttributes aa) {
    MediaPlayer p = new MediaPlayer();
    try {
      p.setAudioAttributes(aa);
      p.setDataSource(c, u);
      p.setWakeMode(c, PowerManager.PARTIAL_WAKE_LOCK);
      p.prepare();
      return p;
    } catch (Exception e) { p.release(); return null; }
  }

  static synchronized void mesaj(Context c) {
    long simdi = SystemClock.elapsedRealtime();
    if (simdi - son < 1500) return;
    son = simdi;
    msgDur();
    app = c.getApplicationContext();
    msg = true;
    dnd(app);
    AudioAttributes aa = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    try {
      Vibrator v = (Vibrator) app.getSystemService(Context.VIBRATOR_SERVICE);
      long[] sure = {0, 400, 200, 400};
      if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createWaveform(sure, -1), aa);
      else v.vibrate(sure, -1, aa);
    } catch (Exception e) {}
    try {
      AudioManager am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
      int cur = am.getStreamVolume(AudioManager.STREAM_ALARM);
      /* zil çalarken ses düzeyini Zil yönetir */
      if (!zil && cur == 0) { am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM) / 2, 0); eskiSes = cur; }
    } catch (Exception e) {}
    mp = hazirla(app, varsayilan(app), aa);
    if (mp != null) { mp.setOnCompletionListener(p -> msgDur()); mp.start(); }
    h.postDelayed(bitir, 5000);
  }

  private static synchronized void msgDur() {
    h.removeCallbacks(bitir);
    if (mp != null) { mp.release(); mp = null; }
    if (!msg) return;
    msg = false;
    if (eskiSes >= 0) {
      try { ((AudioManager) app.getSystemService(Context.AUDIO_SERVICE)).setStreamVolume(AudioManager.STREAM_ALARM, eskiSes, 0); } catch (Exception e) {}
      eskiSes = -1;
    }
    dnd(app);
  }
}
