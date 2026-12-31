package com.fisilti.app2;

import android.app.*;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

/** Telefon uygulamayı kapattıysa Firebase uyandırır: bağlantı yeniden kurulur, bildirim oradan gelir. */
public class PushService extends FirebaseMessagingService {
  @Override public void onNewToken(String t) { Sunucu.kaydet(this); }

  @Override public void onMessageReceived(RemoteMessage m) {
    String room = getSharedPreferences("mesaj", 0).getString("oda", null);
    if (room == null) return;
    String tur = m.getData().get("tur"), text = m.getData().get("text");
    new Handler(Looper.getMainLooper()).post(() -> {
      if ("iptal".equals(tur)) Bildirim.stopRing(this);
      boolean up = Bildirim.baslat(this);
      Senkron sync = Senkron.get(this);
      if (!Bildirim.visible && !Arama.busy) sync.wake(); // uykuda kalmış bağlantı tazelensin
      // servis açılamazsa mesaj yine de haber verilsin
      if (!up && "msg".equals(tur)) notice(text);
    });
  }

  private void notice(String text) {
    NotificationManager nm = getSystemService(NotificationManager.class);
    Notification.Builder b;
    if (Build.VERSION.SDK_INT >= 26) {
      nm.createNotificationChannel(new NotificationChannel("mesaj2", "Mesajlar", NotificationManager.IMPORTANCE_HIGH));
      b = new Notification.Builder(this, "mesaj2");
    } else b = new Notification.Builder(this).setPriority(Notification.PRIORITY_HIGH);
    nm.notify(2, b.setSmallIcon(R.mipmap.ic_launcher).setContentTitle("A<3A").setContentText(text == null ? "Yeni mesaj" : text)
        .setAutoCancel(true)
        .setContentIntent(PendingIntent.getActivity(this, 2, new Intent(this, MesajActivity.class), PendingIntent.FLAG_IMMUTABLE)).build());
  }
}
