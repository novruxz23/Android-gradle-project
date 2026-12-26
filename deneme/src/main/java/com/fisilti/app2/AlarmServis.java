package com.fisilti.app2;

import android.app.*;
import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.*;

/** Alarm çalarken açık kalan servis: ses en yüksekte kalır, kapatılana ya da ertelenene kadar susmaz. */
public class AlarmServis extends Service {
  static final String KAPAT = "fisilti.alarm.kapat", ERTELE = "fisilti.alarm.ertele";
  static AlarmEkrani ekran;
  static volatile boolean caliyor;
  private MediaPlayer mp;
  private Vibrator vib;
  private int id, eskiSes = -1;
  private final Handler h = new Handler(Looper.getMainLooper());
  private final Runnable bekci = new Runnable() {
    @Override public void run() {
      if (!caliyor) return;
      sesiAc();
      try {
        if (mp == null) sesKur(true);
        else if (!mp.isPlaying()) mp.start();
      } catch (Exception e) { if (mp != null) { mp.release(); mp = null; } }
      h.postDelayed(this, 500);
    }
  };

  private void sesiAc() {
    try {
      AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
      int max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM), cur = am.getStreamVolume(AudioManager.STREAM_ALARM);
      if (cur < max) {
        if (eskiSes < 0) eskiSes = cur;
        am.setStreamVolume(AudioManager.STREAM_ALARM, max, 0);
      }
    } catch (Exception e) { }
  }

  @Override public IBinder onBind(Intent i) { return null; }

  @Override public int onStartCommand(Intent i, int flags, int startId) {
    if (i == null || KAPAT.equals(i.getAction())) { bitir(); return START_NOT_STICKY; }
    if (ERTELE.equals(i.getAction())) { if (caliyor) Alarm.ertele(this, id, i.getIntExtra("dk", 5)); bitir(); return START_NOT_STICKY; }
    durdurSes();
    id = i.getIntExtra("id", 0);
    String etiket = i.getStringExtra("etiket");
    if (etiket == null || etiket.isEmpty()) etiket = "Alarm";
    NotificationManager nm = getSystemService(NotificationManager.class);
    Intent tam = new Intent(this, AlarmEkrani.class).putExtra("etiket", etiket)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    PendingIntent ac = PendingIntent.getActivity(this, 31, tam, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    Notification.Builder b;
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationChannel ch = new NotificationChannel("alarm1", "Alarm", NotificationManager.IMPORTANCE_HIGH);
      ch.setSound(null, null);
      ch.setBypassDnd(true);
      nm.createNotificationChannel(ch);
      b = new Notification.Builder(this, "alarm1");
    } else b = new Notification.Builder(this).setPriority(Notification.PRIORITY_MAX);
    Intent soru = new Intent(tam).putExtra("soru", true);
    Notification n = b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("⏰ " + etiket).setContentText("Alarm çalıyor")
        .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(true)
        .setContentIntent(ac).setFullScreenIntent(ac, true)
        .addAction(new Notification.Action.Builder(null, "Ertele 🧮", PendingIntent.getActivity(this, 34, soru,
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build())
        .addAction(new Notification.Action.Builder(null, "Kapat", PendingIntent.getService(this, 33,
            new Intent(this, AlarmServis.class).setAction(KAPAT), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build())
        .build();
    if (Build.VERSION.SDK_INT >= 29) startForeground(9, n, 0x2); // mediaPlayback
    else startForeground(9, n);
    caliyor = true;
    cal();
    try { startActivity(tam); } catch (Exception e) { }
    h.removeCallbacks(bekci);
    h.postDelayed(bekci, 500);
    return START_REDELIVER_INTENT;
  }

  private static AudioAttributes alarmSes() {
    return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
  }

  private void cal() {
    sesiAc();
    try { ((AudioManager) getSystemService(AUDIO_SERVICE)).requestAudioFocus(null, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT); } catch (Exception e) { }
    sesKur(false);
    try {
      vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);
      long[] sure = {0, 700, 300, 700, 900};
      if (Build.VERSION.SDK_INT >= 26) vib.vibrate(VibrationEffect.createWaveform(sure, 0), alarmSes());
      else vib.vibrate(sure, 0, alarmSes());
    } catch (Exception e) { }
  }

  /** Telefonun alarm sesi bozulursa uygulamanın kendi zili. */
  private void sesKur(boolean yedek) {
    if (!yedek) mp = hazirla(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM));
    if (mp == null) mp = hazirla(Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.ring));
    if (mp == null) return;
    mp.setOnErrorListener((p, a, b) -> { if (p == mp) { p.release(); mp = null; } return true; });
    mp.start();
  }

  private MediaPlayer hazirla(Uri u) {
    if (u == null) return null;
    MediaPlayer p = new MediaPlayer();
    try {
      p.setAudioAttributes(alarmSes());
      p.setDataSource(this, u);
      p.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
      p.setLooping(true);
      p.prepare();
      return p;
    } catch (Exception e) { p.release(); return null; }
  }

  private void durdurSes() {
    try { ((AudioManager) getSystemService(AUDIO_SERVICE)).abandonAudioFocus(null); } catch (Exception e) { }
    if (mp != null) { mp.release(); mp = null; }
    if (vib != null) { vib.cancel(); vib = null; }
    if (eskiSes >= 0) {
      try { ((AudioManager) getSystemService(AUDIO_SERVICE)).setStreamVolume(AudioManager.STREAM_ALARM, eskiSes, 0); } catch (Exception e) { }
      eskiSes = -1;
    }
  }

  private void bitir() {
    caliyor = false;
    h.removeCallbacks(bekci);
    durdurSes();
    if (ekran != null) ekran.finish();
    stopForeground(true);
    stopSelf();
  }

  @Override public void onDestroy() { caliyor = false; h.removeCallbacks(bekci); durdurSes(); super.onDestroy(); }
}
