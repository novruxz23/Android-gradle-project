package com.fisilti.app2;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/**
 * WebView'li uygulamayla aynı sunucu ve aynı mesaj biçimi. Belgeler ana iş parçacığında tutulur.
 * Uygulama boyunca tek bağlantı: hem ekran hem arka plan servisi bunu dinler.
 */
final class Senkron {
  static final String SUNUCU = "wss://a3a-turn.eliyevnovruz001.workers.dev/oda?oda=";

  interface Dinle {
    default void degisti() { }                              // mesaj / dosya değişti
    default void yeni(String path, JSONObject d) { }        // karşıdan ilk kez gelen mesaj
    default void sinyal(String path, JSONObject d) { }      // arama sinyali
    default void durum() { }                                // çevrimiçi / yazıyor / pil
    default void ozel(String path, JSONObject d) { }        // profil, tema, galeri, alarm, tik
  }

  private static Senkron tek;
  static synchronized Senkron get(Context c) {
    if (tek == null) tek = new Senkron(c.getApplicationContext());
    return tek;
  }

  final List<Dinle> dinleyen = new CopyOnWriteArrayList<>();
  private final SharedPreferences sp;
  private final Handler main = new Handler(Looper.getMainLooper());
  private ExecutorService writer = Executors.newSingleThreadExecutor();
  private final Map<String, String[]> parts = new HashMap<>();
  private final LinkedHashMap<String, JSONObject> signals = new LinkedHashMap<>();
  /** id: kişi (p_a = Novrx, p_b = Ada); giriş yapılmadıysa cihaz kimliği. cihaz: bu telefon. */
  String id;
  final String cihaz;
  JSONObject docs, waiting, media;
  final File dir;
  private volatile Soket ws;
  private volatile boolean dead;
  private boolean peer;
  private Thread thread;
  private String room;
  private volatile long heard;
  /** Cevap bekleyen aramam: karşı telefon sonradan bağlanırsa yeniden çaldırılır. */
  JSONObject ringing;

  /** Karşıdan gelen son durum bilgisi. */
  JSONObject pp = new JSONObject();
  long ppAt;
  /** Kendi durumum: her kalp atışında karşıya gider. */
  private final JSONObject mine = new JSONObject();

  private Senkron(Context c) {
    dir = c.getFilesDir();
    sp = c.getSharedPreferences("mesaj", 0);
    String me = sp.getString("kimlik", null);
    if (me == null) { me = "g_" + UUID.randomUUID().toString().substring(0, 8); sp.edit().putString("kimlik", me).apply(); }
    cihaz = me;
    id = sp.getString("kisi", me);
    // eski eşleşme (kelimesiz) sunucuya artık giremez: giriş ekranı yeniden gelsin
    if (sp.getString("oda", null) != null && sp.getString("kelime", null) == null) sp.edit().remove("oda").apply();
    try { docs = new JSONObject(sp.getString("docs", "{}")); waiting = new JSONObject(sp.getString("waiting", "{}")); media = new JSONObject(sp.getString("media", "{}")); }
    catch (JSONException e) { docs = new JSONObject(); waiting = new JSONObject(); media = new JSONObject(); }
  }

  private void keep() { sp.edit().putString("docs", docs.toString()).putString("waiting", waiting.toString()).putString("media", media.toString()).apply(); }

  /** Sunucudan ses çıkmıyorsa bağlantı kapatılır; döngü hemen yenisini açar. */
  void wake() {
    Soket s = ws;
    if (s != null && System.currentTimeMillis() - heard > 10000) s.close();
  }

  /** Demo bittiğinde: her şeyi unut. */
  void clear() { docs = new JSONObject(); waiting = new JSONObject(); media = new JSONObject(); keep(); }

  boolean peerUp() { return peer && ws != null; }

  boolean online() { return System.currentTimeMillis() - ppAt < 8000 && pp.optBoolean("on"); }

  /** Karşının müzik çalar bilgisi (JAM). */
  JSONObject peerMusic() { return pp.optJSONObject("mp"); }

  boolean typing() { return System.currentTimeMillis() - ppAt < 5000 && pp.optLong("typing") > 0; }

  void say(String key, Object value) {
    try {
      Object old = mine.opt(key);
      mine.put(key, value == null ? JSONObject.NULL : value);
      if (old == null || !old.toString().equals(String.valueOf(value))) presence();
    } catch (JSONException e) { }
  }

  private void presence() {
    if (!peer) return;
    try { send(new JSONObject().put("t", "pr").put("p", mine.put("f2", 1)).put("id", id).toString()); }
    catch (JSONException e) { }
  }

  /** Arama sinyali: saklanmaz. */
  void signal(JSONObject d) {
    String kind = d.optString("kind");
    if (kind.equals("invite")) ringing = d;
    else if (kind.equals("cancel") || kind.equals("end")) ringing = null;
    send("{\"t\":\"w\",\"p\":\"signals/s" + UUID.randomUUID().toString().replace("-", "") + "\",\"d\":" + d + "}");
  }

  /** Son 45 saniyedeki sinyaller (ekran sonradan açılırsa arama kaçmasın). */
  Map<String, JSONObject> recentSignals() {
    long now = System.currentTimeMillis();
    for (Iterator<JSONObject> it = signals.values().iterator(); it.hasNext(); )
      if (now - it.next().optLong("ts") > 45000) it.remove();
    return new LinkedHashMap<>(signals);
  }

  void start(String r) {
    if (thread != null && r.equals(room)) return;
    if (thread != null) stop();
    room = r;
    dead = false;
    if (writer.isShutdown()) writer = Executors.newSingleThreadExecutor();
    thread = new Thread(() -> {
      while (!dead && Thread.currentThread() == thread) {
        try (Soket s = new Soket(SUNUCU + r + "&id=" + cihaz + "&k=" + java.net.URLEncoder.encode(sp.getString("kelime", ""), "UTF-8"))) {
          if (dead || Thread.currentThread() != thread) return;
          ws = s;
          heard = System.currentTimeMillis();
          main.post(() -> {
            List<String> all = new ArrayList<>();
            for (Iterator<String> it = waiting.keys(); it.hasNext(); ) all.add(it.next());
            for (String p : all) sendDoc(p);
          });
          while (!dead && Thread.currentThread() == thread) {
            Object got = s.read();
            heard = System.currentTimeMillis();
            if (got instanceof byte[]) chunk((byte[]) got); // dosya parçası: diske, okuma iş parçacığında
            else {
              String text = (String) got;
              if (text.startsWith("{\"t\":\"ah\"")) begin(text); else main.post(() -> receive(text));
            }
          }
        } catch (Exception e) { }
        if (Thread.currentThread() != thread) return;
        ws = null;
        drop();
        main.post(() -> { peer = false; ppAt = 0; for (Dinle l : dinleyen) l.durum(); });
        try { Thread.sleep(2000); } catch (InterruptedException e) { return; }
      }
    });
    thread.start();
    main.removeCallbacks(beat);
    main.post(beat);
  }

  private final Runnable beat = new Runnable() {
    public void run() {
      if (dead) return;
      send("#hb");
      presence();
      for (Dinle l : dinleyen) l.durum();
      main.postDelayed(this, 3000);
    }
  };

  private void send(String text) {
    Soket s = ws;
    if (s == null || writer.isShutdown()) return;
    writer.execute(() -> { try { s.send(text); } catch (Exception e) { s.close(); } });
  }

  private void sendDoc(String path) {
    try {
      // sunucu '{"t":"w",' ile başlayan paketleri saklar: sıra önemli
      send("{\"t\":\"w\",\"p\":" + JSONObject.quote(path) + ",\"d\":" + full(path) + "}");
    } catch (Exception e) { waiting.remove(path); }
  }

  private static String base64(File f) throws IOException {
    byte[] b = new byte[(int) f.length()];
    try (DataInputStream in = new DataInputStream(new FileInputStream(f))) { in.readFully(b); }
    return android.util.Base64.encodeToString(b, android.util.Base64.NO_WRAP);
  }

  /** Belgeler dosya içeriği olmadan saklanır; gönderirken dosyadan eklenir. */
  private JSONObject full(String path) throws Exception {
    JSONObject d = new JSONObject(docs.getJSONObject(path).toString());
    String file = media.optString(path);
    if (file.isEmpty() || d.optBoolean("deleted")) return d;
    String s = base64(new File(file));
    if (path.startsWith("profiles/")) d.put("photo", "data:image/jpeg;base64," + s);
    else if (path.equals("room/bgphoto")) d.put("d", "data:image/jpeg;base64," + s);
    else if (d.optJSONObject("img") != null) d.getJSONObject("img").put("d", "data:image/jpeg;base64," + s);
    else if (d.optJSONObject("sticker") != null) d.getJSONObject("sticker").put("d", "data:image/png;base64," + s);
    else if (d.optJSONObject("file") != null) d.getJSONObject("file").put("b64", s);
    return d;
  }

  private File decode(String dataUrl, String name) {
    try {
      File f = new File(dir, name);
      try (FileOutputStream out = new FileOutputStream(f)) {
        out.write(android.util.Base64.decode(dataUrl.substring(dataUrl.indexOf(',') + 1), android.util.Base64.DEFAULT));
      }
      return f;
    } catch (IOException | IllegalArgumentException e) { return null; }
  }

  /** Gelen dosya içeriğini diske yazar, belgeden çıkarır. */
  private void unpack(String path, JSONObject d) throws JSONException {
    for (String kind : new String[]{"img", "sticker", "file"}) {
      JSONObject o = d.optJSONObject(kind);
      if (o == null) continue;
      String key = kind.equals("file") ? "b64" : "d", s = o.optString(key);
      o.remove(key);
      if (s.isEmpty() || media.has(path)) continue;
      File f = decode(s, "gelen-" + UUID.randomUUID() + (kind.equals("file") ? ".bin" : ".img"));
      if (f != null) media.put(path, f.getPath());
    }
  }

  /** Kendi yaptığım değişiklik: sakla, sunucu onaylayana kadar beklet. */
  void write(String path, JSONObject d) {
    try { docs.put(path, d); waiting.put(path, 1); } catch (JSONException e) { return; }
    keep();
    sendDoc(path);
  }

  /** Tikler: karşıdan gelen mesajlar ulaştı; ekran açıksa okundu. */
  void markRecv() {
    long max = 0;
    for (Iterator<String> it = docs.keys(); it.hasNext(); ) {
      String p = it.next();
      if (!p.startsWith("messages/")) continue;
      JSONObject d = docs.optJSONObject(p);
      if (d != null && !d.optString("uid").equals(id)) max = Math.max(max, d.optLong("ts"));
    }
    if (max == 0) return;
    JSONObject old = docs.optJSONObject("receipts/" + id);
    long dlv = old == null ? 0 : old.optLong("dlv"), read = old == null ? 0 : old.optLong("read");
    long nd = Math.max(dlv, max), nr = Bildirim.visible ? Math.max(read, max) : read;
    if (nd == dlv && nr == read) return;
    try { write("receipts/" + id, new JSONObject().put("dlv", nd).put("read", nr)); } catch (JSONException e) { }
  }

  /** 'r' okundu, 'd' ulaştı, 's' gönderildi, 'w' henüz sunucuda değil. */
  char tick(String msgId, long ts) {
    if (waiting.has("messages/" + msgId)) return 'w';
    char st = 's';
    for (Iterator<String> it = docs.keys(); it.hasNext(); ) {
      String p = it.next();
      if (!p.startsWith("receipts/") || p.equals("receipts/" + id)) continue;
      JSONObject r = docs.optJSONObject(p);
      if (r == null) continue;
      if (r.optLong("read") >= ts) return 'r';
      if (r.optLong("dlv") >= ts) st = 'd';
    }
    return st;
  }

  /** Karşıdakinin profil belgesi (ad, fotoğraf, çerçeve). */
  JSONObject peerProfile() {
    JSONObject best = null;
    for (Iterator<String> it = docs.keys(); it.hasNext(); ) {
      String p = it.next();
      if (!p.startsWith("profiles/") || p.equals("profiles/" + id)) continue;
      JSONObject d = docs.optJSONObject(p);
      if (d != null && (best == null || d.optLong("ts") > best.optLong("ts"))) best = d;
    }
    return best;
  }

  File peerPhoto() { File f = new File(dir, "peer.jpg"); return f.exists() ? f : null; }

  void receive(String text) {
    if (dead || text.equals("#ok")) return;
    if (text.startsWith("#ack ")) {
      waiting.remove(text.substring(5)); keep();
      for (Dinle l : dinleyen) l.ozel(text.substring(5), null);
      return;
    }
    if (text.equals("#gone")) { peer = false; ppAt = 0; for (Dinle l : dinleyen) l.durum(); return; }
    try {
      if (text.equals("#peer")) {
        peer = true;
        asked.clear();
        JSONObject out = new JSONObject();
        for (Iterator<String> it = docs.keys(); it.hasNext(); ) {
          String p = it.next();
          if (!p.startsWith("profiles/") && !p.startsWith("room/")) out.put(p, docs.get(p));
        }
        send(new JSONObject().put("t", "sync").put("s", out).toString());
        presence();
        if (ringing != null && System.currentTimeMillis() - ringing.optLong("ts") < 45000) signal(ringing);
        for (Dinle l : dinleyen) l.durum();
        return;
      }
      JSONObject m = new JSONObject(text);
      String t = m.optString("t");
      if (t.equals("p")) { // büyük paket parça parça gelir
        String key = m.getString("id");
        String[] a = parts.get(key);
        if (a == null) {
          int n = m.getInt("n");
          if (n < 1 || n > 500) return;
          parts.put(key, a = new String[n]);
        }
        a[m.getInt("i")] = m.getString("d");
        for (String x : a) if (x == null) return;
        parts.remove(key);
        receive(android.text.TextUtils.join("", a));
        return;
      }
      if (t.equals("aq")) { String key = m.getString("id"); if (safe(key)) pushAsset(key, "application/octet-stream"); return; }
      if (t.equals("pr")) {
        if (m.optString("id").equals(id)) return;
        JSONObject p = m.optJSONObject("p");
        pp = p == null ? new JSONObject() : p;
        ppAt = System.currentTimeMillis();
        if (pp.optInt("f2") == 1) sp.edit().putBoolean("peerF2", true).apply();
        for (Dinle l : dinleyen) l.durum();
        return;
      }
      List<String> fresh = new ArrayList<>(), special = new ArrayList<>();
      boolean msgs = false;
      if (t.equals("w")) {
        String p = m.getString("p");
        msgs = apply(p, m.optJSONObject("d"), fresh, special);
      } else if (t.equals("sync")) {
        JSONObject s = m.getJSONObject("s");
        for (Iterator<String> it = s.keys(); it.hasNext(); ) { String p = it.next(); msgs |= apply(p, s.optJSONObject(p), fresh, special); }
      } else return;
      keep();
      if (msgs) { markRecv(); for (Dinle l : dinleyen) l.degisti(); }
      for (String p : fresh) for (Dinle l : dinleyen) l.yeni(p, docs.optJSONObject(p));
      for (String p : special) for (Dinle l : dinleyen) l.ozel(p, docs.optJSONObject(p));
    } catch (Exception e) { } // bozuk paket uygulamayı düşürmesin
  }

  /** true: mesaj listesi değişti. */
  private boolean apply(String path, JSONObject d, List<String> fresh, List<String> special) throws JSONException {
    if (path.startsWith("signals/")) {
      if (d != null) {
        signals.put(path, d);
        recentSignals();
        for (Dinle l : dinleyen) l.sinyal(path, d);
      }
      return false;
    }
    JSONObject old = docs.optJSONObject(path);
    if (d == null) { docs.remove(path); return path.startsWith("messages/"); }
    if (path.startsWith("receipts/")) {
      if (path.equals("receipts/" + id)) return false;
      if (old != null) d.put("dlv", Math.max(d.optLong("dlv"), old.optLong("dlv"))).put("read", Math.max(d.optLong("read"), old.optLong("read")));
      docs.put(path, d);
      special.add(path);
      return false;
    }
    if (path.startsWith("profiles/")) {
      if (path.equals("profiles/" + id) || old != null && old.optLong("ts") >= d.optLong("ts")) return false;
      String photo = d.optString("photo");
      d.remove("photo");
      if (photo.startsWith("data:image/")) decode(photo, "peer.jpg"); else new File(dir, "peer.jpg").delete();
      docs.put(path, d);
      special.add(path);
      return false;
    }
    if (path.startsWith("room/")) {
      if (d.optString("by").equals(id) || old != null && old.optLong("ts") >= d.optLong("ts")) return false;
      if (path.equals("room/bgphoto")) {
        String data = d.optString("d");
        d.remove("d");
        media.remove(path);
        if (data.startsWith("data:image/")) decode(data, "arka.jpg"); else new File(dir, "arka.jpg").delete();
      }
      docs.put(path, d);
      special.add(path);
      return false;
    }
    if (path.startsWith("gal/")) {
      if (old != null && old.optLong("u") >= d.optLong("u") && !d.optBoolean("del")) return false;
      docs.put(path, d);
      special.add(path);
      return false;
    }
    if (path.startsWith("alarms/") || path.startsWith("alarmack/")) {
      if (old != null && old.optLong("n") >= d.optLong("n")) return false;
      docs.put(path, d);
      special.add(path);
      return false;
    }
    if (!path.startsWith("messages/")) return false;
    unpack(path, d);
    if (old != null) {
      if (old.optLong("edited") > d.optLong("edited")) d.put("text", old.optString("text")).put("edited", old.optLong("edited"));
      if (old.optBoolean("deleted")) d.put("deleted", true).put("text", "");
      JSONObject a = old.optJSONObject("reactions"), b = d.optJSONObject("reactions");
      if (a != null) {
        if (b == null) d.put("reactions", b = new JSONObject());
        if (a.has(id)) b.put(id, a.get(id)); // kendi tepkimde benim kopyam geçerli
      }
    } else if (!d.optString("uid").equals(id) && !d.optBoolean("deleted")) fresh.add(path);
    docs.put(path, d);
    return true;
  }

  /* ---- büyük dosyalar: {t:'ah'} başlığı, ardından ikili parçalar ---- */
  private static final int BIG = 50_000_000;
  private final Set<String> asked = new HashSet<>();
  private String assetId;
  private long assetSize, assetGot;
  private File assetFile;
  private OutputStream assetOut;

  static boolean safe(String id) { return id.matches("[0-9a-f]{32}"); }

  private File asset(String id) { return new File(dir, "asset-" + id); }

  private void drop() {
    if (assetOut == null) return;
    try { assetOut.close(); } catch (IOException e) { }
    assetOut = null;
    new File(assetFile.getPath()).delete();
  }

  private void begin(String text) {
    drop();
    try {
      JSONObject m = new JSONObject(text);
      String key = m.getString("id");
      long size = m.getLong("size");
      if (!safe(key) || size <= 0 || size > BIG || asset(key).exists()) return;
      assetId = key; assetSize = size; assetGot = 0;
      assetFile = new File(dir, "yarim-" + key);
      assetOut = new FileOutputStream(assetFile);
    } catch (Exception e) { }
  }

  private void chunk(byte[] b) {
    if (assetOut == null) return;
    try {
      assetOut.write(b);
      assetGot += b.length;
      if (assetGot < assetSize) return;
      assetOut.close();
      assetOut = null;
      if (assetGot == assetSize && assetFile.renameTo(asset(assetId)))
        main.post(() -> { for (Dinle l : dinleyen) { l.degisti(); l.ozel("gal/", null); } });
    } catch (IOException e) { drop(); }
  }

  /** Dosyayı karşıya akıtır (karşı taraf bağlı değilse sonra {t:'aq'} ile ister). */
  void pushAsset(String key, String type) {
    File f = asset(key);
    Soket s = ws;
    if (s == null || !peer || !f.exists() || writer.isShutdown()) return;
    writer.execute(() -> {
      try (InputStream in = new FileInputStream(f)) {
        s.send(new JSONObject().put("t", "ah").put("id", key).put("type", type).put("size", f.length()).toString());
        byte[] b = new byte[60000];
        for (int n; (n = in.read(b)) > 0; ) s.send(2, Arrays.copyOf(b, n));
      } catch (Exception e) { s.close(); }
    });
  }

  /** Yeni dosyayı depoya kopyalar; kimliğini döner, çok büyükse null. */
  String keepAsset(File from) {
    if (from.length() <= 0 || from.length() > BIG) return null;
    String key = UUID.randomUUID().toString().replace("-", "");
    try (InputStream in = new FileInputStream(from); OutputStream out = new FileOutputStream(asset(key))) {
      byte[] b = new byte[65536];
      for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
    } catch (IOException e) { return null; }
    return key;
  }

  /** İndirilmişse dosyanın yolu; değilse karşıdan ister. */
  String assetPath(String key) {
    if (!safe(key)) return null;
    if (asset(key).exists()) return asset(key).getPath();
    if (peer && asked.add(key)) try { send(new JSONObject().put("t", "aq").put("id", key).toString()); } catch (JSONException e) { }
    return null;
  }

  void stop() {
    dead = true;
    main.removeCallbacks(beat);
    Soket s = ws;
    ws = null;
    if (s != null) s.close();
    if (thread != null) thread.interrupt();
    thread = null;
    peer = false;
  }
}
