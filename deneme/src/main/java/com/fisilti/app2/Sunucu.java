package com.fisilti.app2;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import com.google.firebase.messaging.FirebaseMessaging;
import java.io.*;
import java.net.*;
import java.util.UUID;
import org.json.*;

/**
 * Sunucunun HTTP uçları: Firebase kaydı, uyuyan telefonu uyandırma ve WebView'li A3A'nın alarm kuyruğu.
 * Mesajların kendisi WebSocket'ten gider.
 */
final class Sunucu {
  private static final String ADRES = "https://a3a-turn.eliyevnovruz001.workers.dev";

  static boolean gerekli(Context c) {
    SharedPreferences sp = c.getSharedPreferences("mesaj", 0);
    return sp.getString("oda", null) != null && !sp.getBoolean("peerF2", false);
  }

  private static boolean paired(Context c) { return c.getSharedPreferences("mesaj", 0).getString("oda", null) != null; }

  /** Karşı taraf beni uyandırabilsin diye telefonun Firebase adresi sunucuya yazılır. */
  static void kaydet(Context c) {
    if (!paired(c)) return;
    Context app = c.getApplicationContext();
    Senkron.get(app); // kimlik oluşsun
    try {
      FirebaseMessaging.getInstance().getToken().addOnSuccessListener(t -> new Thread(() -> {
        try {
          if (post(app, "/kayit", new JSONObject().put("token", t)) == null)
            new Handler(Looper.getMainLooper()).post(() ->
                android.widget.Toast.makeText(app, "Bildirim kaydı reddedildi: sunucuyu sıfırla", android.widget.Toast.LENGTH_LONG).show());
        } catch (Exception e) { }
      }).start());
    } catch (Exception e) { }
  }

  private static JSONObject post(Context c, String path, JSONObject body) throws Exception {
    SharedPreferences sp = c.getSharedPreferences("mesaj", 0);
    String key = sp.getString("anahtar", null);
    if (key == null) sp.edit().putString("anahtar", key = UUID.randomUUID().toString()).commit();
    body.put("oda", sp.getString("oda", "")).put("id", sp.getString("kimlik", "")).put("k", key);
    HttpURLConnection h = (HttpURLConnection) new URL(ADRES + path).openConnection();
    h.setConnectTimeout(8000);
    h.setReadTimeout(8000);
    h.setRequestMethod("POST");
    h.setDoOutput(true);
    try (OutputStream o = h.getOutputStream()) { o.write(body.toString().getBytes("UTF-8")); }
    if (h.getResponseCode() != 200) return null;
    try (BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"))) {
      return new JSONObject(r.readLine());
    }
  }

  static void ara(Context c, boolean iptal) {
    if (!paired(c)) return;
    new Thread(() -> {
      try { post(c, "/ara", iptal ? new JSONObject().put("iptal", true) : new JSONObject()); } catch (Exception e) { }
    }).start();
  }

  static void alarmCek(Context c) {
    if (!gerekli(c)) return;
    new Thread(() -> {
      try {
        JSONObject o = post(c, "/alarm", new JSONObject());
        if (o == null || !o.optBoolean("tamam")) return;
        JSONArray in = o.getJSONArray("gelen"), ok = new JSONArray();
        if (in.length() == 0) return;
        new Handler(Looper.getMainLooper()).post(() -> {
          for (int i = 0; i < in.length(); i++) Alarm.gelen(c, in.optJSONObject(i));
        });
        for (int i = 0; i < in.length(); i++) ok.put(in.getJSONObject(i).getString("no"));
        post(c, "/alarm", new JSONObject().put("onay", ok));
      } catch (Exception e) { }
    }).start();
  }

  static void alarmGonder(Context c, JSONObject komut) {
    if (!paired(c)) return;
    new Thread(() -> {
      try { post(c, "/alarm", new JSONObject().put("komut", komut)); } catch (Exception e) { }
    }).start();
  }
}
