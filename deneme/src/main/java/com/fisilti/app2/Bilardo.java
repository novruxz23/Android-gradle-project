package com.fisilti.app2;

import android.graphics.*;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import java.util.*;
import org.json.*;

/**
 * İki telefonda 8 top bilardo. Oyun "room/bilardo" belgesinde tutulur: atış yapan, atışı (yön, güç,
 * falso) ve sonucunu yazar; karşı taraf aynı atışı kendi ekranında oynatır. Nişan alırken ıstaka
 * durum mesajıyla canlı görünür.
 */
final class Bilardo extends View implements Senkron.Dinle, Masa.Olay {
  private static final String YOL = "room/bilardo";
  private static final int PEMBE = 0xFFE8468A, KOYU = 0xFF8D1F55;
  private static final int[] RENK = {0xFFFFFAF5, 0xFFFFD23F, 0xFF3FB4F5, 0xFFFF4766, 0xFFA96BFF, 0xFFFF9138, 0xFF2FD3A0, 0xFF9A5B45, 0xFF33203F};

  private final MesajActivity a;
  private final Senkron sync;
  private final Paint p = new Paint(3), yazi = new Paint(1);
  private final Bitmap benFoto, oFoto;
  private final Random rnd = new Random();

  private JSONObject oyun; // null: henüz oyun yok
  private Masa masa = Masa.dizilis();
  private Bitmap zemin;
  private float k = 1, ox, oy;

  // nişan
  private double aim, sx, sy, sonAci;
  private float guc;
  private int mod; // 1 nişan, 2 güç, 3 falso, 4 beyazı taşı
  private boolean falso;

  // atış canlandırması
  private int vurus; // ıstakanın ileri gidişi
  private JSONObject atis;
  private boolean oynuyor;
  private long son, birikmis, gonderildi, acildi = SystemClock.uptimeMillis(), bitti, onay;

  private static final class Parca { float x, y, vx, vy, l = 1, s; int renk; boolean kalp; }
  private static final class Yazi { String t; float x, y; int l = 70; }
  private final List<Parca> parcalar = new ArrayList<>();
  private final List<Yazi> yazilar = new ArrayList<>();

  Bilardo(MesajActivity a) {
    super(a);
    this.a = a;
    sync = a.sync;
    benFoto = a.round();
    oFoto = a.peerRound();
    yazi.setTextAlign(Paint.Align.CENTER);
    yazi.setTypeface(a.ui.bold);
    setKeepScreenOn(true);
    setClickable(true);
    JSONObject d = sync.docs.optJSONObject(YOL);
    if (d != null) al(d, false);
  }

  private String ben() { return sync.id; }

  /** Karşımdakinin kimliği: oyunda kayıtlı iki kişiden ben olmayanı. */
  private String o() {
    if (oyun != null) {
      String x = oyun.optString("a"), y = oyun.optString("b");
      String diger = ben().equals(x) ? y : x;
      if (!diger.isEmpty()) return diger;
    }
    if (ben().equals("p_a")) return "p_b";
    if (ben().equals("p_b")) return "p_a";
    JSONObject pr = sync.peerProfile();
    for (Iterator<String> it = sync.docs.keys(); it.hasNext(); ) {
      String k = it.next();
      if (k.startsWith("profiles/") && sync.docs.optJSONObject(k) == pr) return k.substring(9);
    }
    return "o";
  }

  private boolean siraBende() { return oyun != null && ben().equals(oyun.optString("sira")) && oyun.optString("kazanan").isEmpty(); }

  private boolean hazir() { return siraBende() && !oynuyor && vurus == 0; }

  @Override protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    sync.dinleyen.add(this);
  }

  @Override protected void onDetachedFromWindow() {
    sync.dinleyen.remove(this);
    sync.say("bil", null);
    super.onDetachedFromWindow();
  }

  @Override public void ozel(String yol, JSONObject d) {
    if (YOL.equals(yol) && d != null) al(d, true);
  }

  @Override public void durum() { invalidate(); }

  /** Gelen (ya da kayıtlı) oyun. canli: yeni geldiyse atışı canlandırılır. */
  private void al(JSONObject d, boolean canli) {
    JSONObject s = d.optJSONObject("son");
    oyun = d;
    bitti = 0;
    if (canli && s != null) {
      masa = Masa.oku(s.optJSONArray("once"));
      atis = s;
      aim = s.optDouble("aim");
      guc = (float) s.optDouble("guc");
      sx = s.optDouble("sx");
      sy = s.optDouble("sy");
      oynuyor = false;
      vurus = 1;
    } else {
      masa = Masa.oku(d.optJSONArray("toplar"));
      vurus = 0;
      oynuyor = false;
      atis = null;
      sx = sy = 0;
      guc = 0;
    }
    invalidate();
  }

  private void kaydet(JSONObject d) {
    try {
      // saatler farklı olsa da yeni hali her zaman eskisinden büyük damga taşır
      long eski = oyun == null ? 0 : oyun.optLong("ts");
      JSONObject x = sync.docs.optJSONObject(YOL);
      if (x != null) eski = Math.max(eski, x.optLong("ts"));
      d.put("by", ben()).put("ts", Math.max(System.currentTimeMillis(), eski + 1));
      sync.write(YOL, d);
    } catch (JSONException e) { }
  }

  private void yeniOyun() {
    try {
      String diger = o();
      // sırayla: geçen oyunu kaybeden başlar
      String basla = oyun != null && !oyun.optString("kazanan").isEmpty() && !ben().equals(oyun.optString("kazanan")) ? ben()
          : oyun != null && !oyun.optString("kazanan").isEmpty() ? diger : ben();
      Masa m = Masa.dizilis();
      JSONObject d = new JSONObject().put("a", ben()).put("b", diger).put("sira", basla).put("duz", "").put("kazanan", "")
          .put("el", false).put("atis", 0).put("msj", "").put("toplar", m.yaz());
      kaydet(d);
      al(d, false);
      acildi = SystemClock.uptimeMillis();
      a.send(new JSONObject().put("text", "🎱 Bilardo açtım, gel oynayalım! (+ → Oyunlar)"));
    } catch (JSONException e) { }
  }

  private void atisYap() {
    if (!hazir() || guc <= .05f) { guc = 0; return; }
    try {
      JSONObject s = new JSONObject().put("once", masa.yaz()).put("aim", aim).put("guc", guc).put("sx", sx).put("sy", sy);
      Masa sonuc = Masa.oku(masa.yaz());
      sonuc.vur(aim, guc, sx, sy);
      sonuc.bitir();
      JSONObject d = new JSONObject(oyun.toString());
      sonuc.kurallar(d, ben(), o());
      d.put("toplar", sonuc.yaz()).put("son", s);
      kaydet(d);
      sync.say("bil", null);
      al(d, true);
    } catch (JSONException e) { }
  }

  /* ---- canlandırma ---- */

  private void kare() {
    long now = SystemClock.uptimeMillis();
    birikmis += son == 0 ? 16 : Math.min(60, now - son);
    son = now;
    while (birikmis >= 16) {
      birikmis -= 16;
      if (vurus > 0 && ++vurus > 9) { // ıstaka beyaza değdi
        vurus = 0;
        masa.vur(aim, guc, sx, sy);
        oynuyor = true;
        titre(HapticFeedbackConstants.LONG_PRESS);
        Masa.Top w = masa.beyaz();
        if (w != null) sac((float) w.x, (float) w.y, 6 + (int) (guc * 16), false);
        guc = 0;
      }
      if (oynuyor) {
        masa.adim(this);
        if (!masa.hareketli()) bit();
      }
      for (Iterator<Parca> it = parcalar.iterator(); it.hasNext(); ) {
        Parca q = it.next();
        q.x += q.vx;
        q.y += q.vy;
        q.vy += .03f;
        if ((q.l -= .018f) <= 0) it.remove();
      }
      for (Iterator<Yazi> it = yazilar.iterator(); it.hasNext(); ) if (--it.next().l <= 0) it.remove();
      if (oyun != null && !oyun.optString("kazanan").isEmpty() && !oynuyor && vurus == 0) {
        if (bitti == 0) bitti = now;
        if (parcalar.size() < 40 && rnd.nextInt(3) == 0) {
          Parca q = new Parca();
          q.x = rnd.nextInt(1000);
          q.y = -10;
          q.vy = 1 + rnd.nextFloat();
          q.s = 6 + rnd.nextInt(7);
          q.renk = new int[]{0xFFFF4F97, 0xFFFFD83D, 0xFFFFFFFF, 0xFF8FE3FF}[rnd.nextInt(4)];
          q.kalp = true;
          q.l = 2.4f;
          parcalar.add(q);
        }
      }
    }
  }

  /** Atış bitti: atan telefonun hesabı esas alınır. */
  private void bit() {
    oynuyor = false;
    atis = null;
    sx = sy = 0;
    masa = Masa.oku(oyun.optJSONArray("toplar"));
    String m = oyun.optString("msj");
    if (!m.isEmpty()) yaz(m, 505, 210);
  }

  @Override public void carpma(double x, double y, double hiz) {
    if (hiz > 5) sac((float) x, (float) y, 3, false);
    if (hiz > 9) titre(HapticFeedbackConstants.VIRTUAL_KEY);
  }

  @Override public void bant(double x, double y, double hiz) { sac((float) x, (float) y, 3, false); }

  @Override public void cep(Masa.Top t, int[] h) {
    sac(h[0], h[1], 20, true);
    titre(HapticFeedbackConstants.LONG_PRESS);
    String[] l = t.n == 0 ? new String[]{"Ups! 🙈", "Eyvah! 🥺"} : new String[]{"Yaşasın! 💕", "Süpersin! 🌟", "Hop! 🐰", "Tatlışş 🌸"};
    yaz(l[rnd.nextInt(l.length)], h[0] < 300 ? h[0] + 90 : h[0] > 700 ? h[0] - 90 : h[0], h[1] < 300 ? 190 : 420);
  }

  private void titre(int tur) { performHapticFeedback(tur); }

  private void sac(float x, float y, int n, boolean buyuk) {
    for (int i = 0; i < n && parcalar.size() < 200; i++) {
      double q = rnd.nextDouble() * 6.283, v = .5 + rnd.nextDouble() * (buyuk ? 4 : 1.5);
      Parca s = new Parca();
      s.x = x;
      s.y = y;
      s.vx = (float) (Math.cos(q) * v);
      s.vy = (float) (Math.sin(q) * v - (buyuk ? 1 : 0));
      s.s = buyuk ? 4 + rnd.nextInt(5) : 2;
      s.renk = new int[]{0xFFFFFFFF, 0xFFFF4F97, 0xFFFFD6E8, 0xFFFFE27A}[rnd.nextInt(4)];
      s.kalp = buyuk;
      parcalar.add(s);
    }
  }

  private void yaz(String t, float x, float y) {
    Yazi v = new Yazi();
    v.t = t;
    v.x = x;
    v.y = y;
    yazilar.add(v);
  }

  /* ---- dokunma ---- */

  @Override public boolean onTouchEvent(MotionEvent e) {
    int act = e.getActionMasked();
    // ekran yatay çizilir (90° döndürülmüş): x aşağı doğru, y sola doğru
    double x = (e.getY() - oy) / k, y = (getWidth() - e.getX() - ox) / k;
    boolean kazanan = oyun != null && !oyun.optString("kazanan").isEmpty() && !oynuyor && vurus == 0;
    if (act == MotionEvent.ACTION_DOWN) {
      mod = 0;
      if (falso) {
        if (Math.hypot(x - 505, y - 290) < 125) { mod = 3; falsoAyarla(x, y); } else falso = false;
        return true;
      }
      if (Math.hypot(x - 45, y - 40) < 40) { a.dismiss(); return true; }
      if (oyun == null) {
        if (Math.abs(x - 505) < 170 && Math.abs(y - 340) < 45) yeniOyun();
        return true;
      }
      if (Math.hypot(x - 955, y - 40) < 40) { // yeni oyun: yanlışlıkla olmasın diye iki dokunuş
        if (SystemClock.uptimeMillis() - onay < 2500) { onay = 0; yeniOyun(); }
        else { onay = SystemClock.uptimeMillis(); yaz("Yeni oyun için tekrar dokun", 505, 210); }
        return true;
      }
      if (kazanan) {
        if (SystemClock.uptimeMillis() - bitti > 700 && Math.abs(x - 500) < 130 && Math.abs(y - 428) < 40) yeniOyun();
        return true;
      }
      if (!hazir()) return true;
      if (Math.hypot(x - 505, y - 36) < 36) { falso = true; return true; }
      Masa.Top w = masa.beyaz();
      if (w == null) return true;
      if (oyun.optBoolean("el") && Math.hypot(x - w.x, y - w.y) < 44) mod = 4;
      else if (x > 915) { mod = 2; gucAyarla(y); }
      else { mod = 1; sonAci = Math.atan2(y - w.y, x - w.x); }
      return true;
    }
    if (act == MotionEvent.ACTION_MOVE && mod != 0) {
      Masa.Top w = masa.beyaz();
      if (mod == 3) falsoAyarla(x, y);
      else if (w == null || !hazir()) mod = 0;
      else if (mod == 4) {
        if (masa.bosMu(x, y)) { w.x = x; w.y = y; }
      } else if (mod == 2) gucAyarla(y);
      else {
        double q = Math.atan2(y - w.y, x - w.x), d = Math.atan2(Math.sin(q - sonAci), Math.cos(q - sonAci));
        aim += d * .5; // parmağın yarısı kadar döner: ince ayar kolay
        sonAci = q;
      }
      bildir(false);
    } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
      if (mod == 2 && act == MotionEvent.ACTION_UP) atisYap();
      else if (mod == 2) guc = 0;
      if (mod != 0 && mod != 3) bildir(true);
      mod = 0;
    }
    invalidate();
    return true;
  }

  private void gucAyarla(double y) {
    float yeni = (float) Math.max(0, Math.min(1, (y - 150) / 300));
    if ((int) (yeni * 10) != (int) (guc * 10)) titre(HapticFeedbackConstants.CLOCK_TICK);
    guc = yeni;
  }

  private void falsoAyarla(double x, double y) {
    sx = (x - 505) / 85;
    sy = (y - 290) / 85;
    double l = Math.hypot(sx, sy);
    if (l > 1) { sx /= l; sy /= l; }
    if (l < .15) sx = sy = 0;
    invalidate();
  }

  /** Nişanım karşı ekranda canlı görünsün. */
  private void bildir(boolean kesin) {
    Masa.Top w = masa.beyaz();
    long now = SystemClock.uptimeMillis();
    if (w == null || !hazir() || !kesin && now - gonderildi < 120) return;
    gonderildi = now;
    try { sync.say("bil", new JSONObject().put("aim", aim).put("guc", guc).put("x", w.x).put("y", w.y)); }
    catch (JSONException e) { }
  }

  /* ---- çizim ---- */

  @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
    if (w == 0 || h == 0) return;
    k = Math.min(h / 1000f, w / 560f);
    ox = (w - 560 * k) / 2;
    oy = (h - 1000 * k) / 2;
    float z = Math.min(k, 2.2f);
    zemin = Bitmap.createBitmap(Math.max(1, Math.round(1000 * z)), Math.max(1, Math.round(560 * z)), Bitmap.Config.RGB_565);
    Canvas c = new Canvas(zemin);
    c.scale(z, z);
    zeminCiz(c);
  }

  @Override protected void onDraw(Canvas c) {
    if (zemin == null) return;
    kare();
    long now = SystemClock.uptimeMillis();
    c.drawColor(0xFFF7A8C8);
    c.save();
    c.translate(getWidth() - ox, oy);
    c.rotate(90);
    c.scale(k, k);
    p.setColor(Color.WHITE);
    c.drawBitmap(zemin, null, new RectF(0, 0, 1000, 560), p);

    Masa.Top w = masa.beyaz();
    for (Masa.Top t : masa.toplar) { // açılışta toplar sırayla yukarıdan düşer
      float q = Math.max(0, Math.min(1, (now - acildi - (t.n == 0 ? 0 : t.n * 35)) / 450f)), hop = q < .7f ? 1 - (q / .7f) * (q / .7f) : 0;
      p.setColor(0x40301020);
      c.drawOval((float) t.x - 11, (float) t.y - 7, (float) t.x + 16, (float) t.y + 19, p);
      if (q > 0) top(c, t, (float) t.x, (float) t.y - hop * 260, 1);
    }

    // nişan çizgisi ve ıstaka (benim ya da karşınınki)
    boolean benim = hazir() && mod != 4;
    double yon = aim;
    float cek = guc;
    JSONObject canli = sync.pp.optJSONObject("bil");
    boolean onun = oyun != null && !siraBende() && oyun.optString("kazanan").isEmpty() && canli != null && sync.online() && !oynuyor && vurus == 0;
    if (onun) {
      yon = canli.optDouble("aim");
      cek = (float) canli.optDouble("guc");
      if (w != null && oyun.optBoolean("el")) { w.x = canli.optDouble("x", w.x); w.y = canli.optDouble("y", w.y); }
    }
    if (w != null && (benim || onun || vurus > 0) && oyun != null) {
      if (benim) rehber(c, w, yon, now);
      float geri = vurus > 0 ? vurus < 5 ? 20 + cek * 90 + vurus * 3 : Math.max(Masa.R, (20 + cek * 90 + 12) * (1 - (vurus - 4) / 5f)) : 20 + cek * 90;
      istaka(c, (float) w.x, (float) w.y, yon, geri);
    }
    if (oyun != null && oyun.optBoolean("el") && hazir() && w != null) {
      yazi.setColor(Color.WHITE);
      yazi.setTextSize(15);
      c.drawText("✋ beyazı taşı", (float) w.x, (float) w.y - 24, yazi);
    }

    for (Parca q : parcalar) {
      p.setColor(q.renk);
      p.setAlpha((int) (255 * Math.max(0, Math.min(1, q.l))));
      if (q.s > 3) kalp(c, q.x, q.y, q.s, p); else c.drawCircle(q.x, q.y, q.s, p);
    }
    p.setAlpha(255);
    ust(c, now);
    gucCubugu(c);
    for (Yazi v : yazilar) {
      float g = Math.min(1, (70 - v.l) / 7f);
      yazi.setTextSize(28 * g);
      yazi.setStyle(Paint.Style.STROKE);
      yazi.setStrokeWidth(7);
      yazi.setColor(0xFF6B0F3D);
      yazi.setAlpha(Math.min(255, v.l * 13));
      c.drawText(v.t, v.x, v.y - (70 - v.l) * .5f, yazi);
      yazi.setStyle(Paint.Style.FILL);
      yazi.setColor(Color.WHITE);
      yazi.setAlpha(Math.min(255, v.l * 13));
      c.drawText(v.t, v.x, v.y - (70 - v.l) * .5f, yazi);
    }
    if (falso) falsoPaneli(c);
    if (oyun == null) baslangic(c);
    else if (!oyun.optString("kazanan").isEmpty() && bitti > 0) son_(c, now);
    c.restore();
    postInvalidateOnAnimation();
  }

  private void rehber(Canvas c, Masa.Top w, double yon, long now) {
    double u = Math.cos(yon), v = Math.sin(yon), d = 900;
    Masa.Top vurulan = null;
    for (Masa.Top b : masa.toplar) {
      if (b == w) continue;
      double dx = b.x - w.x, dy = b.y - w.y, al = dx * u + dy * v, h = 4 * Masa.R * Masa.R - (dx * dx + dy * dy - al * al);
      if (al > 0 && h > 0 && al - Math.sqrt(h) < d) { d = al - Math.sqrt(h); vurulan = b; }
    }
    double carp = d;
    if (u != 0) d = Math.min(d, ((u > 0 ? Masa.RT - Masa.R : Masa.L + Masa.R) - w.x) / u);
    if (v != 0) d = Math.min(d, ((v > 0 ? Masa.BT - Masa.R : Masa.T + Masa.R) - w.y) / v);
    float ex = (float) (w.x + u * d), ey = (float) (w.y + v * d);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeWidth(8);
    p.setColor(0x50FFFFFF);
    c.drawLine((float) w.x, (float) w.y, ex, ey, p);
    p.setStrokeWidth(3.5f);
    p.setColor(Color.WHITE);
    p.setPathEffect(new DashPathEffect(new float[]{3, 11}, -(now % 14000) / 25f));
    c.drawLine((float) w.x, (float) w.y, ex, ey, p);
    p.setPathEffect(null);
    c.drawCircle(ex, ey, Masa.R, p);
    if (vurulan != null && d == carp) { // çarpılan top nereye gidecek
      double nx = (vurulan.x - ex) / (2 * Masa.R), ny = (vurulan.y - ey) / (2 * Masa.R), cos = u * nx + v * ny;
      p.setStrokeWidth(4);
      c.drawLine((float) (vurulan.x + nx * Masa.R), (float) (vurulan.y + ny * Masa.R),
          (float) (vurulan.x + nx * (Masa.R + 10 + 30 * cos)), (float) (vurulan.y + ny * (Masa.R + 10 + 30 * cos)), p);
    }
    p.setStyle(Paint.Style.FILL);
  }

  private void istaka(Canvas c, float x, float y, double yon, float geri) {
    c.save();
    c.translate(x, y);
    c.rotate((float) Math.toDegrees(yon));
    p.setColor(0x303A001F);
    c.drawRoundRect(-geri - 322, 8, -geri - 4, 16, 4, 4, p);
    p.setShader(new LinearGradient(0, -6, 0, 6, new int[]{0xFF8A5A34, 0xFFFFE6C4, 0xFF7A4A2A}, new float[]{0, .35f, 1}, Shader.TileMode.CLAMP));
    c.drawRoundRect(-geri - 330, -5, -geri, 5, 4, 4, p);
    p.setShader(null);
    p.setColor(0xFFFFF0F6);
    c.drawRoundRect(-geri - 130, -6, -geri, 6, 5, 5, p);
    p.setColor(0xFF5C2F4A);
    c.drawRoundRect(-geri - 10, -4, -geri, 4, 2, 2, p);
    fiyonk(c, -geri - 140, 0, 12);
    c.restore();
  }

  private void ust(Canvas c, long now) {
    for (int i = 0; i < 2; i++) {
      String kim = i == 0 ? ben() : oyun == null ? "" : o();
      float x = i == 0 ? 90 : 680;
      boolean sirasi = oyun != null && oyun.optString("kazanan").isEmpty() && oyun.optString("sira").equals(i == 0 ? ben() : o());
      if (sirasi) {
        p.setColor(0xFFFFD83D);
        p.setAlpha(170 + (int) (85 * Math.sin(now / 160.0)));
        c.drawRoundRect(x - 5, 1, x + 245, 69, 30, 30, p);
        p.setAlpha(255);
      }
      p.setColor(sirasi ? PEMBE : 0xFF9D7890);
      c.drawRoundRect(x, 6, x + 240, 64, 26, 26, p);
      float fx = i == 0 ? x + 31 : x + 209;
      Bitmap foto = i == 0 ? benFoto : oFoto;
      p.setColor(Color.WHITE);
      c.drawCircle(fx, 35, 27, p);
      if (foto != null) c.drawBitmap(foto, null, new RectF(fx - 25, 10, fx + 25, 60), p);
      else {
        yazi.setTextSize(30);
        yazi.setColor(KOYU);
        c.drawText(i == 0 ? "🙋" : "💗", fx, 46, yazi);
      }
      String ad = i == 0 ? a.getSharedPreferences("mesaj", 0).getString("name", "Sen") : a.peerName();
      if (ad.length() > 12) ad = ad.substring(0, 11) + "…";
      float orta = i == 0 ? x + 149 : x + 91;
      yazi.setColor(Color.WHITE);
      yazi.setTextSize(18);
      c.drawText(ad, orta, 29, yazi);
      String duz = oyun == null ? "" : oyun.optString("duz");
      for (int j = 0; j < 7; j++) { // grubunda kalan toplar
        float bx = orta - 66 + j * 22;
        if (duz.isEmpty()) {
          p.setColor(0x55FFFFFF);
          c.drawCircle(bx, 48, 9, p);
          continue;
        }
        int n = kim.equals(duz) ? j + 1 : j + 9;
        boolean masada = false;
        for (Masa.Top t : masa.toplar) masada |= t.n == n;
        p.setAlpha(255);
        if (masada) kucukTop(c, n, bx, 48, 9);
        else {
          p.setColor(0x30FFFFFF);
          c.drawCircle(bx, 48, 9, p);
        }
      }
    }
    // ortada falso düğmesi
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(3);
    p.setColor(hazir() ? 0xFFFFD83D : 0x88C9508A);
    c.drawCircle(505, 36, 32, p);
    p.setStyle(Paint.Style.FILL);
    beyazKure(c, 505, 36, 27);
    yazi.setTextSize(15);
    yazi.setColor(KOYU);
    String alt = oyun == null ? "" : !oyun.optString("kazanan").isEmpty() ? "" : oynuyor || vurus > 0 ? "" : siraBende() ? "Senin sıran"
        : sync.online() && sync.pp.optJSONObject("bil") != null ? a.peerName() + " nişan alıyor…" : "Sıra: " + a.peerName();
    if (!alt.isEmpty()) {
      float g = yazi.measureText(alt) / 2 + 14;
      p.setColor(0xF2FFF0F6);
      c.drawRoundRect(505 - g, 76, 505 + g, 100, 12, 12, p);
      c.drawText(alt, 505, 93, yazi);
    }
    p.setColor(PEMBE);
    c.drawCircle(45, 40, 27, p);
    yazi.setColor(Color.WHITE);
    yazi.setTextSize(38);
    c.drawText("‹", 43, 52, yazi);
    if (oyun != null) {
      p.setColor(PEMBE);
      c.drawCircle(955, 40, 27, p);
      yazi.setTextSize(30);
      c.drawText("↻", 955, 51, yazi);
    }
  }

  private void gucCubugu(Canvas c) {
    if (!hazir()) return;
    p.setColor(0xFFC9508A);
    c.drawRoundRect(938, 135, 972, 465, 17, 17, p);
    float h = guc * 300;
    p.setColor(Color.HSVToColor(new float[]{(340 + guc * 60) % 360, .35f + guc * .5f, 1}));
    c.drawRoundRect(943, 140, 967, 160 + h, 12, 12, p);
    p.setColor(Color.WHITE);
    kalp(c, 955, 152 + h, 17, p);
    yazi.setColor(Color.WHITE);
    yazi.setTextSize(13);
    c.drawText("çek 💗", 955, 482, yazi);
  }

  private void falsoPaneli(Canvas c) {
    p.setColor(0xCC3A0A24);
    c.drawRect(-200, -200, 1200, 760, p);
    p.setColor(0xFFFFF0F6);
    c.drawRoundRect(340, 130, 670, 475, 32, 32, p);
    yazi.setColor(KOYU);
    yazi.setTextSize(18);
    c.drawText("Falso: topa nereden vurulsun?", 505, 162, yazi);
    yazi.setTextSize(14);
    c.drawText("Kapatmak için dışarı dokun", 505, 452, yazi);
    beyazKure(c, 505, 290, 118);
  }

  /** Beyaz top ve üstünde vuruş noktası. */
  private void beyazKure(Canvas c, float x, float y, float r) {
    p.setColor(0x553A001F);
    c.drawCircle(x + r * .08f, y + r * .14f, r + 3, p);
    p.setShader(new RadialGradient(x - r * .35f, y - r * .4f, r * 1.5f, new int[]{Color.WHITE, 0xFFFBEEE6, 0xFFB98EA0}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP));
    p.setColor(Color.WHITE);
    c.drawCircle(x, y, r, p);
    p.setShader(null);
    p.setColor(0xFFE0102F);
    c.drawCircle(x + (float) sx * r * .72f, y + (float) sy * r * .72f, r * .18f, p);
  }

  private void kucukTop(Canvas c, int n, float x, float y, float r) {
    p.setColor(Color.WHITE);
    c.drawCircle(x, y, r + 1, p);
    p.setColor(RENK[n > 8 ? n - 8 : n]);
    if (n > 8) {
      c.save();
      c.clipRect(x - r, y - r * .6f, x + r, y + r * .6f);
      c.drawCircle(x, y, r, p);
      c.restore();
    } else c.drawCircle(x, y, r, p);
  }

  private void baslangic(Canvas c) {
    p.setColor(0x995C1238);
    c.drawRect(-200, -200, 1200, 760, p);
    kart(c, 300, 130, 710, 420, 0xFFFF8FC0);
    yuzler(c, 505, 215, benFoto, oFoto);
    yazi.setColor(KOYU);
    yazi.setTextSize(28);
    c.drawText("Bilardo 🎱", 505, 280, yazi);
    p.setColor(PEMBE);
    c.drawRoundRect(340, 305, 670, 375, 35, 35, p);
    yazi.setColor(Color.WHITE);
    yazi.setTextSize(23);
    c.drawText("Oyunu başlat 💕", 505, 349, yazi);
  }

  private void son_(Canvas c, long now) {
    boolean ben = ben().equals(oyun.optString("kazanan"));
    float q = Math.min(1, (now - bitti) / 450f), e = 1 + 2.7f * (q - 1) * (q - 1) * (q - 1) + 1.7f * (q - 1) * (q - 1);
    p.setColor(ben ? 0xC9A0205A : 0xD02E1A3F);
    c.drawRect(-200, -200, 1200, 760, p);
    c.save();
    c.scale(e, e, 500, 290);
    kart(c, 290, 110, 710, 480, ben ? 0xFFFFD83D : 0xFF8D6AB0);
    float zipla = ben ? (float) Math.abs(Math.sin(now / 220.0)) * 14 : 0;
    yuzler(c, 500, 200 - zipla, ben ? benFoto : oFoto, null);
    yazi.setColor(ben ? 0xFFD9307A : 0xFF6A4A8F);
    yazi.setTextSize(36);
    c.drawText(ben ? "Kazandın! 🎉" : a.peerName() + " kazandı", 500, 292, yazi);
    yazi.setTextSize(22);
    yazi.setColor(0xFFD9307A);
    c.drawText(ben ? "Harikasın, tavşişko gurur duydu" : "hehehehehe 😝", 500, 335, yazi);
    p.setColor(PEMBE);
    c.drawRoundRect(385, 402, 615, 456, 27, 27, p);
    yazi.setColor(Color.WHITE);
    yazi.setTextSize(21);
    c.drawText("Tekrar oyna 💕", 500, 436, yazi);
    c.restore();
    for (Parca s : parcalar) if (s.kalp) {
      p.setColor(s.renk);
      kalp(c, s.x, s.y, s.s, p);
    }
  }

  private void kart(Canvas c, float l, float t, float r, float b, int kenar) {
    p.setColor(kenar);
    c.drawRoundRect(l - 10, t - 10, r + 10, b + 10, 44, 44, p);
    p.setColor(0xFFFFF0F6);
    c.drawRoundRect(l, t, r, b, 36, 36, p);
  }

  private void yuzler(Canvas c, float x, float y, Bitmap bir, Bitmap iki) {
    Bitmap[] f = iki == null && bir != null ? new Bitmap[]{bir} : new Bitmap[]{bir, iki};
    for (int i = 0; i < f.length; i++) {
      float cx = f.length == 1 ? x : x + (i == 0 ? -62 : 62);
      p.setColor(PEMBE);
      c.drawCircle(cx, y, 42, p);
      if (f[i] != null) c.drawBitmap(f[i], null, new RectF(cx - 38, y - 38, cx + 38, y + 38), p);
      else {
        yazi.setTextSize(40);
        c.drawText("💗", cx, y + 14, yazi);
      }
    }
    if (f.length == 2) {
      yazi.setTextSize(30);
      c.drawText("💞", x, y + 10, yazi);
    }
  }

  /* ---- toplar ---- */

  private static final int S = 56;
  private final int[] piksel = new int[S * S];
  private byte[][] rakam = new byte[16][];

  /** Topun üstündeki sayı (alfa haritası). */
  private byte[] rakam(int n) {
    if (rakam[n] == null) {
      Bitmap b = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
      Paint t = new Paint(1);
      t.setTextAlign(Paint.Align.CENTER);
      t.setTypeface(Typeface.DEFAULT_BOLD);
      t.setTextSize(n > 9 ? 42 : 50);
      new Canvas(b).drawText(String.valueOf(n), 32, 32 - (t.ascent() + t.descent()) / 2, t);
      int[] px = new int[64 * 64];
      b.getPixels(px, 0, 64, 0, 0, 64, 64);
      byte[] a8 = new byte[px.length];
      for (int i = 0; i < px.length; i++) a8[i] = (byte) (px[i] >>> 24);
      rakam[n] = a8;
    }
    return rakam[n];
  }

  /** Top her pikseli küre yüzeyi olarak aydınlatılarak çizilir; sayı ve çizgi topla birlikte döner. */
  private void kure(Masa.Top t) {
    if (t.resim == null) t.resim = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
    int n = t.n, taban = RENK[n > 8 ? n - 8 : n];
    double[] a1 = t.p, q = t.q;
    double r0 = q[1] * a1[2] - q[2] * a1[1], r1 = q[2] * a1[0] - q[0] * a1[2], r2 = q[0] * a1[1] - q[1] * a1[0];
    byte[] m = n == 0 ? null : rakam(n);
    double yari = S / 2.0;
    for (int j = 0; j < S; j++)
      for (int i = 0; i < S; i++) {
        double x = (i + .5) / yari - 1, y = (j + .5) / yari - 1, h = x * x + y * y;
        if (h > 1.06) { piksel[j * S + i] = 0; continue; }
        double z = Math.sqrt(Math.max(0, 1 - h)), u0 = x * a1[0] + y * a1[1] + z * a1[2], v = x * q[0] + y * q[1] + z * q[2];
        double cr, cg, cb;
        if (n == 0) { // beyazda kırmızı noktalar
          double s = kis((Math.abs(u0) - .97) * 90 + .5);
          cr = 255 + (220 - 255) * s;
          cg = 250 + (40 - 250) * s;
          cb = 240 + (60 - 240) * s;
        } else {
          double s = n > 8 ? kis((Math.abs(v) - .55) * 22 + .5) : 0; // çizgililerde beyaz kuşaklar
          cr = Color.red(taban) + (255 - Color.red(taban)) * s;
          cg = Color.green(taban) + (250 - Color.green(taban)) * s;
          cb = Color.blue(taban) + (240 - Color.blue(taban)) * s;
          double u = (x * r0 + y * r1 + z * r2) * (u0 < 0 ? -1 : 1), d = Math.sqrt(u * u + v * v);
          if (Math.abs(u0) > .6 && d < .5) { // sayının beyaz dairesi
            double w = kis((.47 - d) * 30), ink = 0;
            int gx = (int) (32 + u * 66), gy = (int) (32 + v * 66);
            if (gx >= 0 && gx < 64 && gy >= 0 && gy < 64) ink = (m[gy * 64 + gx] & 255) / 255.0;
            double dr = 255 + (20 - 255) * ink, dg = 250 + (14 - 250) * ink, db = 240 + (20 - 240) * ink;
            cr += (dr - cr) * w;
            cg += (dg - cg) * w;
            cb += (db - cb) * w;
          }
        }
        double isik = Math.max(0, -.3 * x - .48 * y + .82 * z), golge = (.5 + .58 * isik) * (.72 + .28 * Math.sqrt(z));
        double hh = Math.max(0, -.16 * x - .26 * y + .952 * z), h2 = hh * hh, h4 = h2 * h2, h8 = h4 * h4, h14 = h8 * h4 * h2;
        double parlak = Math.pow(hh, 110) * .9 + h14 * .13;
        cr = Math.min(255, cr * golge);
        cg = Math.min(255, cg * golge);
        cb = Math.min(255, cb * golge);
        int alfa = (int) (255 * kis((1.03 - Math.sqrt(h)) * 13));
        piksel[j * S + i] = Color.argb(alfa, (int) (cr + (255 - cr) * parlak), (int) (cg + (255 - cg) * parlak), (int) (cb + (255 - cb) * parlak));
      }
    t.resim.setPixels(piksel, 0, S, 0, 0, S, S);
    t.kirli = false;
  }

  private static double kis(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }

  private void top(Canvas c, Masa.Top t, float x, float y, float olcek) {
    if (t.resim == null || t.kirli) kure(t);
    float r = Masa.R * olcek;
    p.setAlpha(255);
    c.drawBitmap(t.resim, null, new RectF(x - r, y - r, x + r, y + r), p);
  }

  /* ---- masa ---- */

  private static void kalp(Canvas c, float x, float y, float s, Paint p) {
    Path q = new Path();
    q.moveTo(x, y + s);
    q.cubicTo(x - s * 1.6f, y, x - s, y - s * 1.2f, x, y - s * .4f);
    q.cubicTo(x + s, y - s * 1.2f, x + s * 1.6f, y, x, y + s);
    c.drawPath(q, p);
  }

  private void fiyonk(Canvas c, float x, float y, float s) {
    Paint f = new Paint(1);
    for (int d = -1; d <= 1; d += 2) {
      Path q = new Path();
      q.moveTo(x, y);
      q.cubicTo(x + d * s, y - s, x + d * s * 1.5f, y + s * .2f, x + d * s * .9f, y + s * .6f);
      q.cubicTo(x + d * s * .5f, y + s * .7f, x, y, x, y);
      f.setColor(PEMBE);
      f.setStyle(Paint.Style.FILL);
      c.drawPath(q, f);
      f.setColor(0xFF9C1F57);
      f.setStyle(Paint.Style.STROKE);
      f.setStrokeWidth(2);
      c.drawPath(q, f);
    }
    f.setStyle(Paint.Style.FILL);
    f.setColor(0xFFFF7AB0);
    c.drawCircle(x, y, s * .28f, f);
  }

  private void oval(Canvas c, float x, float y, float rx, float ry, float rad, int ic, int dis) {
    Paint f = new Paint(1);
    c.save();
    c.translate(x, y);
    c.rotate((float) Math.toDegrees(rad));
    c.scale(rx, ry);
    f.setShader(new RadialGradient(-.3f, -.4f, 1.45f, ic, dis, Shader.TileMode.CLAMP));
    c.drawCircle(0, 0, 1, f);
    c.restore();
  }

  private void tuy(Canvas c, float x, float y, float rx, float ry, int n) {
    Paint f = new Paint(1);
    f.setStrokeWidth(.35f);
    Random r = new Random(n);
    for (int i = 0; i < n; i++) {
      double t = r.nextDouble() * 6.283, m = .55 + r.nextDouble() * .47;
      float px = (float) (x + Math.cos(t) * rx * m), py = (float) (y + Math.sin(t) * ry * m);
      f.setColor(i % 3 != 0 ? 0xCCFFFFFF : 0x66C9A39A);
      c.drawLine(px, py, px + (float) Math.cos(t + .5) * 2.2f, py + (float) Math.sin(t + .5) * 2.2f + .6f, f);
    }
  }

  /** Masanın ortasındaki tavşişko. */
  private void tavsan(Canvas c, float x, float y, float s) {
    c.save();
    c.translate(x, y);
    c.scale(s, s);
    for (int d = -1; d <= 1; d += 2) {
      oval(c, d * 13, -36, 9, 26, d * .24f, 0xFFFFFDFB, 0xFFD9C3BD);
      tuy(c, d * 13, -36, 8, 24, 160);
      oval(c, d * 13.5f, -35, 4.2f, 19, d * .24f, 0xFFFFD9E2, 0xFFE58CA4);
    }
    oval(c, 0, 30, 22, 19, 0, 0xFFFFFAF6, 0xFFCFB5AE);
    tuy(c, 0, 30, 21, 18, 350);
    oval(c, 0, 0, 27, 23, 0, 0xFFFFFFFF, 0xFFDCC6C0);
    tuy(c, 0, 0, 27, 23, 800);
    Paint f = new Paint(1);
    for (int d = -1; d <= 1; d += 2) {
      oval(c, d * 15, 8, 9, 6, 0, 0xFFFFB9CA, 0x00FFB9CA);
      oval(c, d * 11, -3, 5.6f, 6.6f, 0, 0xFF6B3A2C, 0xFF160806);
      f.setStyle(Paint.Style.FILL);
      f.setColor(Color.WHITE);
      c.drawCircle(d * 11 - 1.8f, -5.8f, 2.1f, f);
      c.drawCircle(d * 11 + 2, -.6f, 1, f);
      oval(c, d * 4.5f, 9, 6, 5, 0, 0xFFFFFFFF, 0xFFEADED9);
      f.setColor(0xFFA9857C);
      f.setStrokeWidth(.35f);
      for (int i = -1; i < 2; i++) c.drawLine(d * 7, 9 + i * 1.6f, d * 34, 8 + i * 7, f);
      oval(c, d * 10, 43, 8, 5.5f, 0, 0xFFFFFFFF, 0xFFD5BDB6);
    }
    oval(c, 0, 5.5f, 3, 2.3f, 0, 0xFFFFA3B8, 0xFFD9607E);
    f.setColor(0xFF8A4A4A);
    f.setStrokeWidth(.6f);
    f.setStyle(Paint.Style.STROKE);
    Path agiz = new Path();
    agiz.moveTo(0, 7.5f);
    agiz.lineTo(0, 10.5f);
    agiz.moveTo(-3.5f, 12);
    agiz.quadTo(-1.5f, 13.5f, 0, 10.5f);
    agiz.quadTo(1.5f, 13.5f, 3.5f, 12);
    c.drawPath(agiz, f);
    fiyonk(c, 0, 23, 11);
    fiyonk(c, 17, -19, 9);
    c.restore();
  }

  private void zeminCiz(Canvas c) {
    Paint g = new Paint(1);
    c.drawColor(0xFFFBC4DC);
    g.setColor(0x30F48FBC);
    for (int i = 0; i < 1000; i += 44) {
      c.drawRect(i, 0, i + 22, 560, g);
      c.drawRect(0, i, 1000, i + 22, g);
    }
    for (int[] q : new int[][]{{400, 28}, {605, 28}, {300, 542}, {720, 542}, {40, 120}, {962, 520}}) fiyonk(c, q[0], q[1], 15);
    int L = Masa.L, T = Masa.T;
    g.setColor(0x40A83A70);
    c.drawRoundRect(88, 70, 922, 528, 44, 44, g);
    g.setColor(0xFFD9609A);
    c.drawRoundRect(84, 62, 918, 520, 44, 44, g);
    g.setColor(0xFFFFF0F6);
    c.drawRoundRect(88, 66, 914, 516, 40, 40, g);
    g.setColor(0xFFD9578F);
    c.drawRoundRect(L - 18, T - 18, L + 768, T + 393, 20, 20, g);
    g.setColor(0xFFFF8CC4);
    c.drawRoundRect(L - 12, T - 12, L + 762, T + 387, 14, 14, g);
    g.setColor(0xFFFA85BC);
    c.drawRoundRect(L, T, L + 750, T + 375, 6, 6, g);
    g.setStrokeWidth(.7f);
    Random r = new Random(7);
    for (int i = 0; i < 12000; i++) { // çuha dokusu
      float x = L + r.nextInt(746), y = T + r.nextInt(371);
      g.setColor(i % 2 == 0 ? 0x26FFFFFF : 0x246B0F3D);
      c.drawLine(x, y, x + 2 + r.nextInt(3), y + r.nextInt(3) - 1, g);
    }
    for (int[] q : new int[][]{{250, 175}, {765, 165}, {330, 430}, {690, 440}}) fiyonk(c, q[0], q[1], 22);
    g.setColor(0xFFE8559A);
    for (int[] q : new int[][]{{320, 240}, {345, 385}, {730, 420}}) kalp(c, q[0], q[1], 13, g);
    g.setStyle(Paint.Style.STROKE);
    g.setStrokeWidth(3);
    g.setColor(0xFFFFE1EE);
    kalp(c, 505, 300, 150, g);
    g.setStyle(Paint.Style.FILL);
    tavsan(c, 505, 318, 2.7f);
    g.setColor(0x12FA85BC);
    for (int[] q : Masa.CEP) {
      g.setColor(0xFFFF9AC8);
      c.drawCircle(q[0], q[1], 29, g);
      g.setColor(0xFF8D2E5C);
      c.drawCircle(q[0], q[1], 24, g);
      g.setColor(0xFF1C0512);
      c.drawCircle(q[0], q[1], 22, g);
    }
    for (int[] q : new int[][]{{108, 86}, {505, 78}, {902, 86}, {108, 508}, {505, 520}, {902, 508}}) fiyonk(c, q[0], q[1], 21);
  }
}
