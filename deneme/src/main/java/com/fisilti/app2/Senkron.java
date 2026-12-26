package com.fisilti.app2;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** WebView'li uygulamayla aynı sunucu ve aynı mesaj biçimi. Belgeler ana iş parçacığında tutulur. */
final class Senkron {
  static final String SUNUCU = "wss://a3a-turn.eliyevnovruz001.workers.dev/oda?oda=";

  private final SharedPreferences sp;
  private final Runnable changed;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final ExecutorService writer = Executors.newSingleThreadExecutor();
  private final Map<String, String[]> parts = new HashMap<>();
  final String id;
  JSONObject docs, waiting, media;
  private final File dir;
  private volatile Soket ws;
  private volatile boolean dead;
  private boolean peer;
  java.util.function.BiConsumer<String, JSONObject> onSignal;

  boolean peerUp() { return peer && ws != null; }

  /** Arama sinyali: saklanmaz. */
  void signal(JSONObject d) {
    send("{\"t\":\"w\",\"p\":\"signals/s" + UUID.randomUUID().toString().replace("-", "") + "\",\"d\":" + d + "}");
  }
  private Thread thread;

  Senkron(SharedPreferences sp, File dir, Runnable changed) {
    this.dir = dir;
    this.sp = sp;
    this.changed = changed;
    String me = sp.getString("kimlik", null);
    if (me == null) { me = "g_" + UUID.randomUUID().toString().substring(0, 8); sp.edit().putString("kimlik", me).apply(); }
    id = me;
    try { docs = new JSONObject(sp.getString("docs", "{}")); waiting = new JSONObject(sp.getString("waiting", "{}")); media = new JSONObject(sp.getString("media", "{}")); }
    catch (JSONException e) { docs = new JSONObject(); waiting = new JSONObject(); media = new JSONObject(); }
  }

  private void keep() { sp.edit().putString("docs", docs.toString()).putString("waiting", waiting.toString()).putString("media", media.toString()).apply(); }

  /** Demo bittiğinde: her şeyi unut. */
  void clear() { docs = new JSONObject(); waiting = new JSONObject(); media = new JSONObject(); keep(); }

  void start(String room) {
    if (thread != null) return;
    thread = new Thread(() -> {
      while (!dead) {
        try (Soket s = new Soket(SUNUCU + room + "&id=" + id)) {
          ws = s;
          main.post(() -> {
            for (Iterator<String> it = waiting.keys(); it.hasNext(); ) sendDoc(it.next());
          });
          while (!dead) {
            Object got = s.read();
            if (got instanceof byte[]) chunk((byte[]) got); // dosya parçası: diske, okuma iş parçacığında
            else {
              String text = (String) got;
              if (text.startsWith("{\"t\":\"ah\"")) begin(text); else main.post(() -> receive(text));
            }
          }
        } catch (Exception e) { }
        ws = null;
        drop();
        main.post(() -> peer = false);
        try { Thread.sleep(2000); } catch (InterruptedException e) { return; }
      }
    });
    thread.start();
    main.post(beat);
  }

  private final Runnable beat = new Runnable() {
    public void run() {
      if (dead) return;
      send("#hb");
      if (peer) try {
        send(new JSONObject().put("t", "pr").put("p", new JSONObject().put("on", true)).put("id", id).toString());
      } catch (JSONException e) { }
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

  /** Belgeler dosya içeriği olmadan saklanır; gönderirken dosyadan eklenir. */
  private JSONObject full(String path) throws Exception {
    JSONObject d = new JSONObject(docs.getJSONObject(path).toString());
    String file = media.optString(path);
    if (file.isEmpty() || d.optBoolean("deleted")) return d;
    File f = new File(file);
    byte[] b = new byte[(int) f.length()];
    try (DataInputStream in = new DataInputStream(new FileInputStream(f))) { in.readFully(b); }
    String s = android.util.Base64.encodeToString(b, android.util.Base64.NO_WRAP);
    if (d.optJSONObject("img") != null) d.getJSONObject("img").put("d", "data:image/jpeg;base64," + s);
    else if (d.optJSONObject("sticker") != null) d.getJSONObject("sticker").put("d", "data:image/png;base64," + s);
    else if (d.optJSONObject("file") != null) d.getJSONObject("file").put("b64", s);
    return d;
  }

  /** Gelen dosya içeriğini diske yazar, belgeden çıkarır. */
  private void unpack(String path, JSONObject d) throws JSONException {
    for (String kind : new String[]{"img", "sticker", "file"}) {
      JSONObject o = d.optJSONObject(kind);
      if (o == null) continue;
      String key = kind.equals("file") ? "b64" : "d", s = o.optString(key);
      o.remove(key);
      if (s.isEmpty() || media.has(path)) continue;
      try {
        File f = new File(dir, "gelen-" + UUID.randomUUID() + (kind.equals("file") ? ".bin" : ".img"));
        try (FileOutputStream out = new FileOutputStream(f)) {
          out.write(android.util.Base64.decode(s.substring(s.indexOf(',') + 1), android.util.Base64.DEFAULT));
        }
        media.put(path, f.getPath());
      } catch (IOException | IllegalArgumentException e) { }
    }
  }

  /** Kendi yaptığım değişiklik: sakla, sunucu onaylayana kadar beklet. */
  void write(String path, JSONObject d) {
    try { docs.put(path, d); waiting.put(path, 1); } catch (JSONException e) { return; }
    keep();
    sendDoc(path);
  }

  void receive(String text) {
    if (dead || text.equals("#ok")) return;
    if (text.startsWith("#ack ")) { waiting.remove(text.substring(5)); keep(); return; }
    if (text.equals("#gone")) { peer = false; return; }
    try {
      if (text.equals("#peer")) {
        peer = true;
        asked.clear();
        send(new JSONObject().put("t", "sync").put("s", docs).toString());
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
        receive(String.join("", a));
        return;
      }
      if (t.equals("aq")) { String key = m.getString("id"); if (safe(key)) pushAsset(key, "application/octet-stream"); return; }
      if (t.equals("w")) apply(m.getString("p"), m.optJSONObject("d"));
      else if (t.equals("sync")) {
        JSONObject s = m.getJSONObject("s");
        for (Iterator<String> it = s.keys(); it.hasNext(); ) { String p = it.next(); apply(p, s.optJSONObject(p)); }
      } else return;
      keep();
      changed.run();
    } catch (Exception e) { } // bozuk paket uygulamayı düşürmesin
  }

  /* ---- büyük dosyalar: {t:'ah'} başlığı, ardından ikili parçalar ---- */
  private static final int BIG = 50_000_000;
  private final Set<String> asked = new HashSet<>();
  private String assetId;
  private long assetSize, assetGot;
  private File assetFile;
  private OutputStream assetOut;

  private static boolean safe(String id) { return id.matches("[0-9a-f]{32}"); }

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
      if (assetGot == assetSize && assetFile.renameTo(asset(assetId))) main.post(changed);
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

  private void apply(String path, JSONObject d) throws JSONException {
    if (path.startsWith("signals/")) { if (onSignal != null && d != null) onSignal.accept(path, d); return; }
    if (!path.startsWith("messages/")) return;
    JSONObject old = docs.optJSONObject(path);
    if (d == null) { docs.remove(path); return; }
    unpack(path, d);
    if (old != null) {
      if (old.optLong("edited") > d.optLong("edited")) d.put("text", old.optString("text")).put("edited", old.optLong("edited"));
      if (old.optBoolean("deleted")) d.put("deleted", true).put("text", "");
      JSONObject a = old.optJSONObject("reactions"), b = d.optJSONObject("reactions");
      if (a != null) {
        if (b == null) d.put("reactions", b = new JSONObject());
        if (a.has(id)) b.put(id, a.get(id)); // kendi tepkimde benim kopyam geçerli
      }
    }
    docs.put(path, d);
  }

  void stop() {
    dead = true;
    main.removeCallbacks(beat);
    writer.shutdown();
    Soket s = ws;
    if (s != null) s.close();
    if (thread != null) thread.interrupt();
  }
}
