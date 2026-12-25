package com.fisilti.app;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.net.Uri;
import android.os.*;
import androidx.core.app.NotificationCompat;

/* Alarm çalarken açık kalan servis: ses en yüksekte kalır (kısılırsa geri açılır), kapatılana ya da ertelenene kadar susmaz. */
public class AlarmServis extends Service {
  static final String KAPAT = "a3a.alarm.kapat", ERTELE = "a3a.alarm.ertele";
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
      h.postDelayed(this, 300);
    }
  };

  /* alarm sesini sona çeker; ilk seferde eski düzeyi saklar */
  private void sesiAc() {
    try {
      AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
      int hedef = am.getStreamMaxVolume(AudioManager.STREAM_ALARM), cur = am.getStreamVolume(AudioManager.STREAM_ALARM);
      if (cur < hedef) {
        if (eskiSes < 0) eskiSes = cur;
        am.setStreamVolume(AudioManager.STREAM_ALARM, hedef, 0);
      }
      Bildirim.zilDurumu(this, true);
    } catch (Exception e) {}
  }

  @Override public IBinder onBind(Intent i) { return null; }

  @Override public int onStartCommand(Intent i, int f, int sid) {
    if (i == null) { bitir(); return START_NOT_STICKY; }
    if (KAPAT.equals(i.getAction())) { bitir(); return START_NOT_STICKY; }
    if (ERTELE.equals(i.getAction())) { if (caliyor) Alarm.ertele(this, id, i.getIntExtra("dk", 5)); bitir(); return START_NOT_STICKY; }
    durdurSes();
    id = i.getIntExtra("id", 0);
    String etiket = i.getStringExtra("etiket"), renk = i.getStringExtra("renk");
    if (etiket == null || etiket.isEmpty()) etiket = "Alarm";

    NotificationManager nm = getSystemService(NotificationManager.class);
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationChannel ch = new NotificationChannel("alarm1", "Alarm", NotificationManager.IMPORTANCE_HIGH);
      ch.setSound(null, null);
      ch.setBypassDnd(true);
      nm.createNotificationChannel(ch);
    }
    Intent tam = new Intent(this, AlarmEkrani.class).putExtra("etiket", etiket).putExtra("renk", renk)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    PendingIntent ac = PendingIntent.getActivity(this, 31, tam, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    Notification n = new NotificationCompat.Builder(this, "alarm1")
        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("⏰ " + etiket).setContentText("Alarm çalıyor")
        .setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_MAX)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setOngoing(true)
        .setContentIntent(ac).setFullScreenIntent(ac, true)
        /* erteleme soru çözmeden olmaz: düğme ekranı soruyla açar */
        .addAction(0, "Ertele 🧮", PendingIntent.getActivity(this, 34, new Intent(tam).putExtra("soru", true), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
        .addAction(0, "Kapat", servis(KAPAT, 33)).build();
    if (Build.VERSION.SDK_INT >= 29) startForeground(9, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
    else startForeground(9, n);
    caliyor = true;
    cal();
    try { startActivity(tam); } catch (Exception e) {}
    h.removeCallbacks(bekci);
    h.postDelayed(bekci, 300);
    return START_REDELIVER_INTENT;
  }

  private PendingIntent servis(String a, int kod) {
    return PendingIntent.getService(this, kod, new Intent(this, AlarmServis.class).setAction(a), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }

  private void cal() {
    AudioAttributes aa = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    sesiAc();
    /* çalan müzik dursun, alarm duyulsun */
    try { ((AudioManager) getSystemService(AUDIO_SERVICE)).requestAudioFocus(null, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT); } catch (Exception e) {}
    sesKur(false);
    try {
      vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);
      long[] sure = {0, 700, 300, 700, 900};
      if (Build.VERSION.SDK_INT >= 26) vib.vibrate(VibrationEffect.createWaveform(sure, 0), aa);
      else vib.vibrate(sure, 0, aa);
    } catch (Exception e) {}
  }

  /* yedek: telefonun alarm sesi bozulursa uygulamanın kendi zili */
  private void sesKur(boolean yedek) {
    AudioAttributes aa = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    if (!yedek) mp = hazirla(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), aa);
    if (mp == null) mp = hazirla(Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.ring), aa);
    if (mp == null) return;
    mp.setOnErrorListener((p, ne, ek) -> { if (p == mp) { p.release(); mp = null; } return true; });
    mp.setVolume(1f, 1f);
    mp.start();
  }

  private MediaPlayer hazirla(Uri u, AudioAttributes aa) {
    if (u == null) return null;
    MediaPlayer p = new MediaPlayer();
    try {
      p.setAudioAttributes(aa);
      p.setDataSource(this, u);
      p.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
      p.setLooping(true);
      p.prepare();
      return p;
    } catch (Exception e) { p.release(); return null; }
  }

  private void durdurSes() {
    if (mp != null || vib != null) Bildirim.zilDurumu(this, false);
    try { ((AudioManager) getSystemService(AUDIO_SERVICE)).abandonAudioFocus(null); } catch (Exception e) {}
    if (mp != null) { mp.release(); mp = null; }
    if (vib != null) { vib.cancel(); vib = null; }
    if (eskiSes >= 0) {
      try { ((AudioManager) getSystemService(AUDIO_SERVICE)).setStreamVolume(AudioManager.STREAM_ALARM, eskiSes, 0); } catch (Exception e) {}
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
