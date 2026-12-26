package com.fisilti.app2;

import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.*;
import java.util.Calendar;

/** Uygulamanın kendi alarmları. gun: bit 0 = Pazartesi ... bit 6 = Pazar, 0 = tek sefer. */
final class Alarm {
  static final String AL = "fisilti.alarm";
  static Runnable yenile;

  private static SharedPreferences sp(Context c) { return c.getSharedPreferences("alarmlar", 0); }

  static synchronized JSONArray liste(Context c) {
    try { return new JSONArray(sp(c).getString("liste", "[]")); } catch (JSONException e) { return new JSONArray(); }
  }

  private static void yaz(Context c, JSONArray a) { sp(c).edit().putString("liste", a.toString()).commit(); }

  static synchronized JSONObject bul(Context c, int id) {
    JSONArray a = liste(c);
    for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null && o.optInt("id") == id) return o; }
    return null;
  }

  /** Ekler ya da günceller. */
  static synchronized void kaydet(Context c, JSONObject y) {
    try {
      JSONArray a = liste(c), n = new JSONArray();
      int id = y.optInt("id"), max = 0;
      for (int i = 0; i < a.length(); i++) max = Math.max(max, a.getJSONObject(i).optInt("id"));
      if (id <= 0) { id = max + 1; y.put("id", id); }
      iptal(c, id);
      if (y.optBoolean("acik")) { y.put("zaman", sonraki(y.optInt("s"), y.optInt("d"), y.optInt("gun"), System.currentTimeMillis())); kur(c, y.getLong("zaman"), pi(c, id, false)); }
      boolean var = false;
      for (int i = 0; i < a.length(); i++) {
        JSONObject o = a.getJSONObject(i);
        if (o.optInt("id") == id) { n.put(y); var = true; } else n.put(o);
      }
      if (!var) n.put(y);
      yaz(c, n);
    } catch (JSONException e) { }
  }

  static synchronized void sil(Context c, int id) {
    JSONArray a = liste(c), n = new JSONArray();
    for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null && o.optInt("id") != id) n.put(o); }
    iptal(c, id);
    yaz(c, n);
  }

  /** Sevgiliden WebSocket ile gelen belge: uygula ve ulaştığını bildir. */
  static void belge(Context c, Senkron sync, JSONObject d) {
    if (d.optString("from").equals(sync.id)) return;
    gelen(c, d);
    try { sync.write("alarmack/" + d.optString("rid"), new JSONObject().put("n", d.optLong("n"))); } catch (JSONException e) { }
  }

  /** Sevgiliden gelen komut (iki yoldan da gelse bir kez uygulanır). */
  static synchronized void gelen(Context c, JSONObject k) {
    if (k == null) return;
    try {
      String rid = k.getString("rid"), iz = k.optString("tip") + "|" + k.optInt("s") + "|" + k.optInt("d") + "|" + k.optInt("gun") + "|" + k.optString("etiket");
      if (iz.equals(sp(c).getString("iz" + rid, null))) return;
      sp(c).edit().putString("iz" + rid, iz).commit();
      JSONArray a = liste(c);
      int id = 0;
      for (int i = 0; i < a.length(); i++) if (rid.equals(a.getJSONObject(i).optString("rid"))) id = a.getJSONObject(i).optInt("id");
      if ("sil".equals(k.optString("tip"))) { if (id > 0) sil(c, id); if (yenile != null) yenile.run(); return; }
      int s = k.getInt("s"), d = k.getInt("d"), gun = k.getInt("gun");
      // tek seferlik alarm geç ulaştıysa yarına kaydırma, kapalı ekle
      boolean gecti = gun == 0 && sonraki(s, d, 0, k.optLong("n", System.currentTimeMillis())) <= System.currentTimeMillis();
      kaydet(c, new JSONObject().put("id", id).put("rid", rid).put("sev", true).put("s", s).put("d", d).put("gun", gun)
          .put("etiket", k.optString("etiket")).put("acik", !gecti));
      String saat = String.format(java.util.Locale.US, "%02d:%02d", s, d);
      NotificationManager nm = c.getSystemService(NotificationManager.class);
      Notification.Builder b;
      if (Build.VERSION.SDK_INT >= 26) {
        nm.createNotificationChannel(new NotificationChannel("alarmgeldi", "Sevgiliden alarm", NotificationManager.IMPORTANCE_HIGH));
        b = new Notification.Builder(c, "alarmgeldi");
      } else b = new Notification.Builder(c);
      nm.notify(10, b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
          .setContentTitle(gecti ? "⏰ " + saat + " alarmı geç ulaştı" : "💌 Sevgilin sana " + saat + " alarmı kurdu")
          .setContentText(k.optString("etiket")).setAutoCancel(true)
          .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MesajActivity.class), PendingIntent.FLAG_IMMUTABLE)).build());
      if (yenile != null) yenile.run();
    } catch (JSONException e) { }
  }

  static long sonraki(int saat, int dk, int gun, long simdi) {
    for (int i = 0; i <= 7; i++) {
      Calendar k = Calendar.getInstance();
      k.setTimeInMillis(simdi);
      k.add(Calendar.DAY_OF_MONTH, i);
      k.set(Calendar.HOUR_OF_DAY, saat); k.set(Calendar.MINUTE, dk); k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0);
      int bit = (k.get(Calendar.DAY_OF_WEEK) + 5) % 7;
      if (k.getTimeInMillis() > simdi && (gun == 0 || (gun & (1 << bit)) != 0)) return k.getTimeInMillis();
    }
    return simdi + 86400000L;
  }

  /* erteleme alarmı ayrı istek kodu kullanır, asıl tekrar bozulmaz */
  private static PendingIntent pi(Context c, int id, boolean ertele) {
    Intent i = new Intent(c, AlarmAlici.class).setAction(AL).putExtra("id", id).putExtra("ertele", ertele);
    return PendingIntent.getBroadcast(c, ertele ? 200000 + id : 100000 + id, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }

  static boolean izinVar(Context c) {
    return Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
  }

  private static void kur(Context c, long zaman, PendingIntent p) {
    AlarmManager am = c.getSystemService(AlarmManager.class);
    PendingIntent goster = PendingIntent.getActivity(c, 0, new Intent(c, MesajActivity.class), PendingIntent.FLAG_IMMUTABLE);
    try { am.setAlarmClock(new AlarmManager.AlarmClockInfo(zaman, goster), p); }
    catch (SecurityException e) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, p); }
  }

  static void ertele(Context c, int id, int dk) { ertelemeKur(c, id, System.currentTimeMillis() + dk * 60000L); }

  private static void ertelemeKur(Context c, int id, long zaman) {
    sp(c).edit().putLong("ert" + id, zaman).commit();
    kur(c, zaman, pi(c, id, true));
  }

  static void ertelemeBitti(Context c, int id) { sp(c).edit().remove("ert" + id).commit(); }

  private static void iptal(Context c, int id) {
    AlarmManager am = c.getSystemService(AlarmManager.class);
    am.cancel(pi(c, id, false));
    am.cancel(pi(c, id, true));
    ertelemeBitti(c, id);
  }

  /** Alarm çaldı: tekrarlıysa sonrakini kur, tek seferlikse kapat. */
  static synchronized void caldi(Context c, int id) {
    JSONObject o = bul(c, id);
    if (o == null) return;
    try {
      if (o.optInt("gun") == 0) o.put("acik", false);
      kaydet(c, o);
    } catch (JSONException e) { }
  }

  /** Telefon açılınca, uygulama güncellenince, saat değişince. */
  static synchronized void hepsiniKur(Context c) {
    JSONArray a = liste(c);
    for (int i = 0; i < a.length(); i++) {
      JSONObject o = a.optJSONObject(i);
      if (o == null) continue;
      int id = o.optInt("id");
      long ert = sp(c).getLong("ert" + id, 0), simdi = System.currentTimeMillis();
      if (o.optBoolean("acik")) {
        if (o.optInt("gun") == 0 && o.optLong("zaman") <= simdi) {
          try { o.put("acik", false); kaydet(c, o); } catch (JSONException e) { }
        } else kaydet(c, o);
      }
      if (ert > simdi - 3600000L) ertelemeKur(c, id, Math.max(ert, simdi + 5000));
    }
  }
}
