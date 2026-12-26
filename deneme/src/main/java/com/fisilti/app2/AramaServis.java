package com.fisilti.app2;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;

/** Arama sürerken açık kalır: uygulama arkaya geçince mikrofon, kamera ve ekran paylaşımı kesilmez. */
public class AramaServis extends Service {
  static final String BITIR = "fisilti.arama.bitir";
  /** Servis ön plana geçince (ekran paylaşımı izni için gerekli) bir kez çalışır. */
  static Runnable hazir;
  static Runnable kapat;

  static void baslat(Context c, boolean screen) {
    try {
      Intent i = new Intent(c, AramaServis.class).putExtra("ekran", screen);
      if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    } catch (Exception e) { }
  }

  static void durdur(Context c) { c.stopService(new Intent(c, AramaServis.class)); }

  @Override public IBinder onBind(Intent i) { return null; }

  @Override public int onStartCommand(Intent i, int flags, int startId) {
    if (i == null) { stopSelf(); return START_NOT_STICKY; }
    if (BITIR.equals(i.getAction())) { if (kapat != null) kapat.run(); stopSelf(); return START_NOT_STICKY; }
    Notification.Builder b;
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationChannel ch = new NotificationChannel("surenarama", "Süren arama", NotificationManager.IMPORTANCE_LOW);
      getSystemService(NotificationManager.class).createNotificationChannel(ch);
      b = new Notification.Builder(this, "surenarama");
    } else b = new Notification.Builder(this);
    boolean screen = i.getBooleanExtra("ekran", false);
    Intent open = new Intent(this, MesajActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    Notification n = b.setSmallIcon(android.R.drawable.sym_action_call).setContentTitle(screen ? "Ekranın paylaşılıyor" : "Arama sürüyor 💗")
        .setContentText("Dönmek için dokun").setOngoing(true)
        .setContentIntent(PendingIntent.getActivity(this, 40, open, PendingIntent.FLAG_IMMUTABLE))
        .addAction(new Notification.Action.Builder(null, "Bitir", PendingIntent.getService(this, 41,
            new Intent(this, AramaServis.class).setAction(BITIR), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build())
        .build();
    try {
      if (Build.VERSION.SDK_INT >= 30) {
        int type = 0x80; // mikrofon
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) type |= 0x40;
        if (screen) type |= 0x20; // ekran yansıtma
        startForeground(12, n, type);
      } else if (Build.VERSION.SDK_INT >= 29 && screen) startForeground(12, n, 0x20);
      else startForeground(12, n);
    } catch (Exception e) {
      // arka planda mikrofon türü reddedilirse yine de ön planda kal (yoksa sistem uygulamayı kapatır)
      hazir = null;
      try { startForeground(12, n, 0x1); } catch (Exception x) { stopSelf(); return START_NOT_STICKY; }
    }
    if (hazir != null) { Runnable r = hazir; hazir = null; new Handler(Looper.getMainLooper()).post(r); }
    return START_NOT_STICKY;
  }
}
