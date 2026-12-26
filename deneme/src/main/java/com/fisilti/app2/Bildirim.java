package com.fisilti.app2;

import android.app.*;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import java.io.*;
import java.net.*;
import org.json.JSONObject;

/** Uygulama arka plandayken sunucuya "yeni mesaj var mı" diye sorar; Firebase gerekmez. */
public class Bildirim extends Service {
  static volatile boolean visible;
  private volatile boolean dead;
  private Thread thread;

  @Override public IBinder onBind(Intent i) { return null; }

  @Override public int onStartCommand(Intent i, int flags, int startId) {
    NotificationManager nm = getSystemService(NotificationManager.class);
    if (Build.VERSION.SDK_INT >= 26) {
      nm.createNotificationChannel(new NotificationChannel("acik", "Bağlantı", NotificationManager.IMPORTANCE_MIN));
      nm.createNotificationChannel(new NotificationChannel("mesaj", "Mesajlar", NotificationManager.IMPORTANCE_HIGH));
    }
    startForeground(1, build("acik", "Mesajlar bekleniyor 💗"));
    if (thread == null) {
      thread = new Thread(this::watch);
      thread.start();
    }
    return START_STICKY;
  }

  private Notification build(String channel, String text) {
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, channel)
        : new Notification.Builder(this).setPriority(channel.equals("mesaj") ? Notification.PRIORITY_HIGH : Notification.PRIORITY_MIN)
            .setDefaults(channel.equals("mesaj") ? Notification.DEFAULT_ALL : 0);
    return b.setSmallIcon(R.mipmap.ic_launcher).setContentTitle("Sevgilim 🤍").setContentText(text).setAutoCancel(true)
        .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MesajActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE))
        .build();
  }

  private void watch() {
    while (!dead) {
      try {
        String room = getSharedPreferences("mesaj", 0).getString("oda", null), id = getSharedPreferences("mesaj", 0).getString("kimlik", null);
        if (room != null && id != null) {
          HttpURLConnection h = (HttpURLConnection) new URL(Senkron.SUNUCU.replace("wss:", "https:").replace("/oda?", "/yeni?") + room + "&id=" + id).openConnection();
          h.setConnectTimeout(8000);
          h.setReadTimeout(8000);
          try (BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"))) {
            JSONObject o = new JSONObject(r.readLine());
            long call = o.optLong("ara"), n = o.optLong("n");
            if (call > getSharedPreferences("mesaj", 0).getLong("rang", 0)) {
              getSharedPreferences("mesaj", 0).edit().putLong("rang", call).apply();
              if (!visible) getSystemService(NotificationManager.class).notify(3, build("mesaj", "📞 Seni arıyor, hemen aç"));
            }
            if (n > getSharedPreferences("mesaj", 0).getLong("seen", 0)) {
              getSharedPreferences("mesaj", 0).edit().putLong("seen", n).apply();
              if (!visible) getSystemService(NotificationManager.class).notify(2, build("mesaj", o.optString("text")));
            }
          }
        }
      } catch (Exception e) { } // internet yoksa sonra tekrar dener
      try { Thread.sleep(15000); } catch (InterruptedException e) { return; }
    }
  }

  @Override public void onDestroy() {
    dead = true;
    if (thread != null) thread.interrupt();
  }
}
