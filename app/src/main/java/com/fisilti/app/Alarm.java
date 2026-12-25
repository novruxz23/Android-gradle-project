package com.fisilti.app;

import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.*;
import java.util.Calendar;

/* Alarm listesi ve Android'e kurulması. gun: bit 0 = Pazartesi ... bit 6 = Pazar, 0 = tek sefer. */
class Alarm {
  static final String AL = "a3a.alarm";

  private static SharedPreferences sp(Context c) { return c.getSharedPreferences("a3a_alarm", 0); }

  static synchronized JSONArray liste(Context c) {
    try { return new JSONArray(sp(c).getString("liste", "[]")); } catch (Exception e) { return new JSONArray(); }
  }

  private static void yaz(Context c, JSONArray a) { sp(c).edit().putString("liste", a.toString()).commit(); }

  static synchronized JSONObject bul(Context c, int id) {
    JSONArray a = liste(c);
    for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null && o.optInt("id") == id) return o; }
    return null;
  }

  /* ekler ya da günceller */
  static synchronized void kaydet(Context c, String json) {
    try {
      JSONObject y = new JSONObject(json);
      JSONArray a = liste(c), n = new JSONArray();
      int id = y.optInt("id"), max = 0;
      for (int i = 0; i < a.length(); i++) max = Math.max(max, a.getJSONObject(i).optInt("id"));
      if (id <= 0) { id = max + 1; y.put("id", id); }
      boolean var = false;
      for (int i = 0; i < a.length(); i++) {
        JSONObject o = a.getJSONObject(i);
        if (o.optInt("id") == id) { n.put(y); var = true; } else n.put(o);
      }
      if (!var) n.put(y);
      iptal(c, id);
      if (y.optBoolean("acik")) { y.put("zaman", sonraki(y.optInt("s"), y.optInt("d"), y.optInt("gun"))); planla(c, id, y.getLong("zaman")); }
      yaz(c, n);
    } catch (Exception e) {}
  }

  static synchronized void sil(Context c, int id) {
    JSONArray a = liste(c), n = new JSONArray();
    for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null && o.optInt("id") != id) n.put(o); }
    iptal(c, id);
    yaz(c, n);
  }

  /* sevgiliden gelen komut */
  static synchronized void gelen(Context c, JSONObject k) throws Exception {
    String rid = k.getString("rid");
    JSONArray a = liste(c);
    int id = 0;
    for (int i = 0; i < a.length(); i++) if (rid.equals(a.getJSONObject(i).optString("rid"))) id = a.getJSONObject(i).optInt("id");
    if ("sil".equals(k.optString("tip"))) { if (id > 0) sil(c, id); return; }
    int s = k.getInt("s"), d = k.getInt("d"), gun = k.getInt("gun");
    /* tek seferlik alarm geç ulaştıysa yarına kaydırma, kapalı ekle */
    boolean gecti = gun == 0 && sonraki(s, d, 0, k.getLong("n")) <= System.currentTimeMillis();
    kaydet(c, new JSONObject().put("id", id).put("rid", rid).put("sev", true).put("s", s).put("d", d).put("gun", gun)
        .put("etiket", k.optString("etiket")).put("renk", k.optString("renk")).put("acik", !gecti).toString());
    String saat = String.format(java.util.Locale.US, "%02d:%02d", s, d);
    bildir(c, gecti ? "⏰ " + saat + " alarmı geç ulaştı" : "💌 Sevgilin sana " + saat + " alarmı kurdu", k.optString("etiket"));
  }

  private static void bildir(Context c, String baslik, String metin) {
    NotificationManager nm = c.getSystemService(NotificationManager.class);
    Notification.Builder b;
    if (Build.VERSION.SDK_INT >= 26) {
      nm.createNotificationChannel(new NotificationChannel("alarmgeldi", "Sevgiliden alarm", NotificationManager.IMPORTANCE_HIGH));
      b = new Notification.Builder(c, "alarmgeldi");
    } else b = new Notification.Builder(c);
    nm.notify(10, b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(baslik).setContentText(metin).setAutoCancel(true)
        .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).build());
  }

  /* sevgilime kurduklarım (sadece görüntü ve silme için) */
  static synchronized JSONArray gonderilen(Context c) {
    try { return new JSONArray(sp(c).getString("giden", "[]")); } catch (Exception e) { return new JSONArray(); }
  }

  static synchronized void gonderildi(Context c, JSONObject k) throws Exception {
    JSONArray a = gonderilen(c), n = new JSONArray();
    for (int i = 0; i < a.length(); i++) if (!a.getJSONObject(i).optString("rid").equals(k.getString("rid"))) n.put(a.getJSONObject(i));
    if (!"sil".equals(k.optString("tip"))) n.put(new JSONObject(k.toString()).put("bekliyor", true));
    sp(c).edit().putString("giden", n.toString()).commit();
  }

  static synchronized void ulasanlar(Context c, JSONArray bekleyen) throws Exception {
    JSONArray a = gonderilen(c);
    String b = bekleyen.toString();
    for (int i = 0; i < a.length(); i++) a.getJSONObject(i).put("bekliyor", b.contains("\"" + a.getJSONObject(i).optString("rid") + "\""));
    sp(c).edit().putString("giden", a.toString()).commit();
  }

  static long sonraki(int saat, int dk, int gun) { return sonraki(saat, dk, gun, System.currentTimeMillis()); }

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

  /* ertele alarmı ayrı istek kodu kullanır, asıl tekrar bozulmaz */
  private static PendingIntent pi(Context c, int id, boolean ertele) {
    Intent i = new Intent(c, AlarmAlici.class).setAction(AL).putExtra("id", id).putExtra("ertele", ertele);
    return PendingIntent.getBroadcast(c, ertele ? 200000 + id : 100000 + id, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }

  static boolean izinVar(Context c) {
    return Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
  }

  private static void kur(Context c, long zaman, PendingIntent p) {
    AlarmManager am = c.getSystemService(AlarmManager.class);
    PendingIntent goster = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
    try { am.setAlarmClock(new AlarmManager.AlarmClockInfo(zaman, goster), p); }
    catch (SecurityException e) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, p); }
  }

  static void planla(Context c, int id, long zaman) { kur(c, zaman, pi(c, id, false)); }

  static void ertele(Context c, int id, int dk) { ertelemeKur(c, id, System.currentTimeMillis() + dk * 60000L); }

  /* erteleme zamanı saklanır: telefon kapanıp açılsa da yeniden kurulur */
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

  /* alarm çaldı: tekrarlıysa sonrakini kur, tek seferlikse kapat */
  static synchronized void caldi(Context c, int id) {
    JSONObject o = bul(c, id);
    if (o == null) return;
    try {
      if (o.optInt("gun") == 0) o.put("acik", false);
      kaydet(c, o.toString());
    } catch (Exception e) {}
  }

  /* telefon açılınca, uygulama güncellenince, saat değişince */
  static synchronized void hepsiniKur(Context c) {
    JSONArray a = liste(c);
    for (int i = 0; i < a.length(); i++) {
      JSONObject o = a.optJSONObject(i);
      if (o == null) continue;
      int id = o.optInt("id");
      long ert = sp(c).getLong("ert" + id, 0), simdi = System.currentTimeMillis();
      if (o.optBoolean("acik")) {
      /* telefon kapalıyken saati geçen tek seferlik alarm yarına kaymasın */
      if (o.optInt("gun") == 0 && o.optLong("zaman") <= System.currentTimeMillis()) {
        try { o.put("acik", false); kaydet(c, o.toString()); } catch (Exception e) {}
      } else kaydet(c, o.toString());
      }
      /* saati bir saatten az geçmiş erteleme hemen çalar */
      if (ert > simdi - 3600000L) ertelemeKur(c, id, Math.max(ert, simdi + 5000));
    }
  }
}
