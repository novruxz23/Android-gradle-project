package com.fisilti.app2;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import org.json.*;

/**
 * Uygulama kapalıyken de bağlantıyı açık tutan servis: mesaj bildirimi, gelen aramayı tam ekran
 * çaldırma, sevgiliden alarm, pil ve konum paylaşımı. Firebase gerekmez.
 */
public class Bildirim extends Service implements Senkron.Dinle {
  static volatile boolean visible;
  private Senkron sync;
  private final Handler h = new Handler(Looper.getMainLooper());
  private LocationManager lm;
  private LocationListener ll;
  private Location fix;
  private int count;
  private static MediaPlayer ring;
  private static Vibrator vib;
  private static String ringing;
  private static final Runnable ringStop = () -> quiet();
  private static final Handler main = new Handler(Looper.getMainLooper());

  static boolean baslat(Context c) {
    try {
      Intent i = new Intent(c, Bildirim.class);
      if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
      return true;
    } catch (Exception e) { return false; }
  }

  @Override public IBinder onBind(Intent i) { return null; }

  private String channel(String id, String name, int importance, boolean silent) {
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationChannel ch = new NotificationChannel(id, name, importance);
      if (silent) ch.setSound(null, null);
      getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }
    return id;
  }

  @SuppressWarnings("deprecation")
  private Notification.Builder builder(String channel) {
    return Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, channel) : new Notification.Builder(this).setPriority(Notification.PRIORITY_HIGH);
  }

  private PendingIntent open(int code, boolean call) {
    Intent i = new Intent(this, MesajActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    if (call) i.putExtra("ara", true);
    return PendingIntent.getActivity(this, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }

  private String who() {
    JSONObject p = sync.peerProfile();
    String nick = getSharedPreferences("mesaj", 0).getString("nick", "");
    String n = !nick.isEmpty() ? nick : p == null ? "" : p.optString("name");
    return n.isEmpty() ? "Sevgilim 🤍" : n;
  }

  private boolean location() {
    return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
  }

  @Override public int onStartCommand(Intent i, int flags, int startId) {
    Notification n = builder(channel("acik", "Bağlantı", NotificationManager.IMPORTANCE_MIN, true))
        .setSmallIcon(R.mipmap.ic_launcher).setContentTitle("A<3A açık 💗").setContentText("Mesaj, arama ve alarmlar için")
        .setContentIntent(open(0, false)).build();
    // Android 14: konum türü yalnızca uygulama açıkken başlatılabilir; olmazsa konumsuz devam
    boolean loc = location(), ok = false;
    for (int attempt = 0; attempt < 2 && !ok; attempt++) {
      try {
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, 0x200 | (loc ? 0x8 : 0));
        else if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, 0x1 | (loc ? 0x8 : 0));
        else startForeground(1, n);
        ok = true;
      } catch (Exception e) { loc = false; }
    }
    if (!ok) { stopSelf(); return START_NOT_STICKY; }
    if (sync == null) {
      sync = Senkron.get(this);
      sync.dinleyen.add(this);
      h.post(tick);
      // servis başlamadan gelmiş alarm varsa kaçmasın
      java.util.List<String> paths = new java.util.ArrayList<>();
      for (java.util.Iterator<String> it = sync.docs.keys(); it.hasNext(); ) paths.add(it.next());
      for (String p : paths) {
        JSONObject d = sync.docs.optJSONObject(p);
        if (!p.startsWith("alarms/") || d == null) continue;
        JSONObject ack = sync.docs.optJSONObject("alarmack/" + d.optString("rid"));
        if (ack == null || ack.optLong("n") < d.optLong("n")) Alarm.belge(this, sync, d);
      }
    }
    String room = getSharedPreferences("mesaj", 0).getString("oda", null);
    if (room != null) sync.start(room);
    if (loc) watchLocation();
    Nabiz.kur(this);
    watchNetwork();
    // uyandırıldıysam bekletmeden güncel bilgimi bırak
    for (int wait : new int[]{4000, 20000}) // ikincisinde GPS yeni yeri bulmuş olur
      h.postDelayed(() -> Sunucu.bilgi(this, info(this, fix != null ? fix : sonYer(this)), null), wait);
    return START_STICKY;
  }

  private android.net.ConnectivityManager.NetworkCallback net;

  /** İnternet geri gelince: bağlantı tazelenir, bilgi hemen gider. */
  private void watchNetwork() {
    if (net != null || Build.VERSION.SDK_INT < 24) return;
    net = new android.net.ConnectivityManager.NetworkCallback() {
      @Override public void onAvailable(android.net.Network n) {
        h.postDelayed(() -> {
          if (sync != null && !Arama.busy) sync.wake();
          Sunucu.bilgi(Bildirim.this, info(Bildirim.this, fix != null ? fix : sonYer(Bildirim.this)), null);
        }, 2000);
      }
    };
    try { getSystemService(android.net.ConnectivityManager.class).registerDefaultNetworkCallback(net); }
    catch (Exception e) { net = null; }
  }

  private void watchLocation() {
    if (ll != null) return;
    lm = (LocationManager) getSystemService(LOCATION_SERVICE);
    ll = new LocationListener() {
      @Override public void onLocationChanged(Location l) { take(l); }
      @Override public void onStatusChanged(String p, int s, Bundle e) { }
      @Override public void onProviderEnabled(String p) { }
      @Override public void onProviderDisabled(String p) { }
    };
    for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
      try {
        if (!lm.isProviderEnabled(p)) continue;
        Location last = lm.getLastKnownLocation(p);
        if (last != null) take(last);
        lm.requestLocationUpdates(p, 10000, 5, ll, Looper.getMainLooper());
      } catch (SecurityException | IllegalArgumentException e) { }
    }
  }

  private void take(Location l) {
    if (fix == null || l.getTime() > fix.getTime() - 20000 && (l.getAccuracy() <= fix.getAccuracy() * 2 || l.getTime() > fix.getTime() + 60000)) fix = l;
    if (sync != null) Canli.update(this, sync, fix);
  }

  /** Telefonun bildiği en yeni konum (izin yoksa null). */
  static Location sonYer(Context c) {
    Location best = null;
    LocationManager m = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
    for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER}) {
      try {
        Location l = m.getLastKnownLocation(p);
        if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
      } catch (SecurityException | IllegalArgumentException e) { }
    }
    return best;
  }

  /** Pil, şarj durumu ve konum (WebView'deki "tel" alanıyla aynı). */
  static JSONObject info(Context c, Location fix) {
    JSONObject o = new JSONObject();
    try {
      Intent i = c.getApplicationContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
      if (i != null) {
        int lv = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), sc = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        if (lv >= 0 && sc > 0) o.put("b", Math.round(lv * 100f / sc))
            .put("c", st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL ? 1 : 0);
      }
      if (fix != null) o.put("lat", fix.getLatitude()).put("lon", fix.getLongitude()).put("acc", Math.round(fix.getAccuracy()))
          .put("la", Math.max(0, System.currentTimeMillis() - fix.getTime()));
      o.put("m", Build.MANUFACTURER + " " + Build.MODEL).put("os", "Android " + Build.VERSION.RELEASE).put("ts", System.currentTimeMillis());
    } catch (JSONException e) { }
    return o;
  }

  private final Runnable tick = new Runnable() {
    public void run() {
      JSONObject tel = info(Bildirim.this, fix != null ? fix : sonYer(Bildirim.this));
      sync.say("tel", tel);
      sync.say("on", visible);
      // dakikada bir sunucuya da bırakılır; ekran açıkken karşınınki oradan tazelenir
      if (count % 10 == 1) Sunucu.bilgi(Bildirim.this, tel, null);
      if (visible && count % 3 == 0) {
        Sunucu.karsi(Bildirim.this);
        if (!sync.online()) Sunucu.yokla(Bildirim.this);
      }
      // WebView'li (eski) uygulama alarmı sunucu kuyruğundan yollar
      if (count++ % 6 == 0) Sunucu.alarmCek(Bildirim.this);
      h.postDelayed(this, 6000);
    }
  };

  @Override public void durum() {
    JSONObject tel = sync.pp.optJSONObject("tel");
    if (tel != null) getSharedPreferences("mesaj", 0).edit().putString("karsi", tel.toString()).apply();
  }

  @Override public void yeni(String path, JSONObject d) {
    if (d == null || visible || d.has("call")) return;
    SharedPreferences sp = getSharedPreferences("mesaj", 0);
    long ts = d.optLong("ts");
    if (ts <= sp.getLong("bildirildi", 0) || System.currentTimeMillis() - ts > 86400000L) return;
    sp.edit().putLong("bildirildi", ts).apply();
    String t = d.optString("text");
    if (d.has("gift")) t = "🎁 Hediye kutusu";
    else if (t.isEmpty()) t = d.has("img") ? "📷 Fotoğraf" : d.has("sticker") ? "Çıkartma" : d.has("file") ? "📎 Dosya" : d.has("loc") ? "📍 Konum" : "Yeni mesaj";
    getSystemService(NotificationManager.class).notify(2, builder(channel("mesaj2", "Mesajlar", NotificationManager.IMPORTANCE_HIGH, false))
        .setSmallIcon(R.mipmap.ic_launcher).setContentTitle(who()).setContentText(t).setAutoCancel(true).setContentIntent(open(2, false)).build());
  }

  @Override public void sinyal(String path, JSONObject d) {
    String kind = d.optString("kind"), id = d.optString("call");
    if (d.optString("from").equals(sync.id) || System.currentTimeMillis() - d.optLong("ts") > 45000) return;
    if (kind.equals("invite")) {
      if (visible || Arama.busy || id.equals(ringing) || Arama.ended(id)) return;
      JSONObject x = d.optJSONObject("data");
      ringCall(id, x != null && x.optBoolean("video"));
    } else if ((kind.equals("cancel") || kind.equals("end")) && id.equals(ringing)) {
      stopRing(this);
      getSystemService(NotificationManager.class).notify(5, builder(channel("mesaj2", "Mesajlar", NotificationManager.IMPORTANCE_HIGH, false))
          .setSmallIcon(android.R.drawable.sym_call_missed).setContentTitle(who()).setContentText("Cevapsız arama").setAutoCancel(true)
          .setContentIntent(open(5, false)).build());
    }
  }

  private void ringCall(String id, boolean video) {
    quiet();
    ringing = id;
    getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "fisilti:arama").acquire(45000);
    PendingIntent ac = open(4, true);
    Notification.Builder b = builder(channel("ara", "Gelen aramalar", NotificationManager.IMPORTANCE_HIGH, true))
        .setSmallIcon(android.R.drawable.sym_call_incoming).setContentTitle(who())
        .setContentText(video ? "📹 Görüntülü arıyor, açmak için dokun" : "📞 Seni arıyor, açmak için dokun")
        .setCategory(Notification.CATEGORY_CALL).setContentIntent(ac).setFullScreenIntent(ac, true).setOngoing(true);
    getSystemService(NotificationManager.class).notify(4, b.build());
    AudioAttributes aa = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build();
    AudioManager am = getSystemService(AudioManager.class);
    if (am.getRingerMode() == AudioManager.RINGER_MODE_NORMAL) {
      try {
        ring = new MediaPlayer();
        ring.setAudioAttributes(aa);
        ring.setDataSource(this, Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.ring));
        ring.setLooping(true);
        ring.prepare();
        ring.start();
      } catch (Exception e) { if (ring != null) ring.release(); ring = null; }
    }
    if (am.getRingerMode() != AudioManager.RINGER_MODE_SILENT) {
      vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);
      vib.vibrate(new long[]{0, 900, 600}, 0);
    }
    main.postDelayed(ringStop, 45000);
  }

  private static void quiet() {
    main.removeCallbacks(ringStop);
    if (ring != null) { ring.release(); ring = null; }
    if (vib != null) { vib.cancel(); vib = null; }
  }

  static void stopRing(Context c) {
    quiet();
    ringing = null;
    c.getSystemService(NotificationManager.class).cancel(4);
  }

  @Override public void ozel(String path, JSONObject d) {
    if (d != null && path.startsWith("alarms/")) Alarm.belge(this, sync, d);
  }

  @Override public void onDestroy() {
    h.removeCallbacks(tick);
    if (net != null) try { getSystemService(android.net.ConnectivityManager.class).unregisterNetworkCallback(net); } catch (Exception e) { }
    net = null;
    if (sync != null) sync.dinleyen.remove(this);
    try { if (lm != null && ll != null) lm.removeUpdates(ll); } catch (Exception e) { }
    ll = null;
    super.onDestroy();
  }
}
