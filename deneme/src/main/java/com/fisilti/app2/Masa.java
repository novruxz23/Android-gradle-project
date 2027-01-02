package com.fisilti.app2;

import java.util.*;
import org.json.*;

/** Bilardonun fiziği ve kuralları (ekrandan bağımsız): atış yapan da izleyen de aynı hesabı yürütür. */
final class Masa {
  static final int R = 13, L = 130, RT = 880, T = 110, BT = 485;
  static final int[][] CEP = {{132, 112}, {505, 105}, {878, 112}, {132, 483}, {505, 490}, {878, 483}};

  static final class Top {
    final int n;
    double x, y, vx, vy, spin, side, dx, dy, bx, by;
    int push;
    double[] p = {0, 0, 1}, q = {0, 1, 0}; // yuvarlanırken dönen eksenler
    android.graphics.Bitmap resim;
    boolean kirli = true;
    double donus;
    Top(int n, double x, double y) { this.n = n; this.x = x; this.y = y; }
  }

  /** Atış sırasında ekranın sesini, titreşimini ve efektini vereceği olaylar. */
  interface Olay {
    default void carpma(double x, double y, double hiz) { }
    default void bant(double x, double y, double hiz) { }
    default void cep(Top t, int[] cep) { }
  }

  final List<Top> toplar = new ArrayList<>();
  /** Bu atışta ilk dokunulan top (-1: hiçbiri) ve cebe girenler. */
  int ilk = -1;
  final List<Integer> giren = new ArrayList<>();

  static Masa dizilis() {
    Masa m = new Masa();
    m.toplar.add(new Top(0, 300, 297.5));
    int[] sira = {1, 9, 2, 10, 8, 3, 11, 7, 14, 4, 5, 13, 15, 6, 12};
    int k = 0;
    for (int i = 0; i < 5; i++)
      for (int j = 0; j <= i; j++) m.toplar.add(new Top(sira[k++], 660 + i * 22.8, 297.5 + (j - i / 2.0) * 26.4));
    return m;
  }

  static Masa oku(JSONArray a) {
    Masa m = new Masa();
    for (int i = 0; a != null && i < a.length(); i++) {
      JSONArray t = a.optJSONArray(i);
      if (t != null) m.toplar.add(new Top(t.optInt(0), t.optDouble(1), t.optDouble(2)));
    }
    return m;
  }

  JSONArray yaz() {
    JSONArray a = new JSONArray();
    try {
      for (Top t : toplar) a.put(new JSONArray().put(t.n).put(Math.round(t.x * 100) / 100.0).put(Math.round(t.y * 100) / 100.0));
    } catch (JSONException e) { }
    return a;
  }

  Top beyaz() {
    for (Top t : toplar) if (t.n == 0) return t;
    return null;
  }

  static int tur(int n) { return n < 8 ? 0 : 1; }

  boolean hareketli() {
    for (Top t : toplar) if (t.vx != 0 || t.vy != 0 || t.push > 0) return true;
    return false;
  }

  /** Beyaz topa vurur. aim: yön (radyan), guc: 0..1, sx: yan falso, sy: üst/alt falso. */
  void vur(double aim, double guc, double sx, double sy) {
    Top w = beyaz();
    ilk = -1;
    giren.clear();
    if (w == null) return;
    double v = .8 + 37 * Math.pow(guc, 1.8);
    w.vx = Math.cos(aim) * v;
    w.vy = Math.sin(aim) * v;
    w.spin = -sy;
    w.side = sx;
    w.dx = w.vx;
    w.dy = w.vy;
    w.push = 0;
  }

  boolean bosMu(double x, double y) {
    if (x < L + R || x > RT - R || y < T + R || y > BT - R) return false;
    for (Top t : toplar) if (t.n != 0 && Math.hypot(t.x - x, t.y - y) <= 2 * R + 1) return false;
    return true;
  }

  /** Bir kare (1/60 sn). */
  void adim(Olay o) {
    final int n = 8;
    for (int s = 0; s < n; s++) {
      for (Top b : toplar) {
        b.x += b.vx / n;
        b.y += b.vy / n;
        if (b.x < L + R || b.x > RT - R) {
          b.x = b.x < L + R ? L + R : RT - R;
          if (Math.abs(b.vx) > 2) o.bant(b.x, b.y, Math.abs(b.vx));
          b.vx *= -.8;
          b.vy *= .95;
          if (b.side != 0) {
            b.vy -= (b.x == L + R ? 1 : -1) * Math.abs(b.vx) * .75 * b.side;
            b.side *= .6;
          }
        }
        if (b.y < T + R || b.y > BT - R) {
          b.y = b.y < T + R ? T + R : BT - R;
          if (Math.abs(b.vy) > 2) o.bant(b.x, b.y, Math.abs(b.vy));
          b.vy *= -.8;
          b.vx *= .95;
          if (b.side != 0) {
            b.vx += (b.y == T + R ? 1 : -1) * Math.abs(b.vy) * .75 * b.side;
            b.side *= .6;
          }
        }
      }
      for (int i = 0; i < toplar.size(); i++)
        for (int j = i + 1; j < toplar.size(); j++) {
          Top p = toplar.get(i), q = toplar.get(j);
          double dx = q.x - p.x, dy = q.y - p.y, l = Math.hypot(dx, dy);
          if (l == 0 || l >= 2 * R) continue;
          if (ilk < 0 && (p.n == 0 || q.n == 0)) ilk = p.n != 0 ? p.n : q.n;
          double nx = dx / l, ny = dy / l, gap = (2 * R - l) / 2, v = (p.vx - q.vx) * nx + (p.vy - q.vy) * ny;
          p.x -= nx * gap;
          p.y -= ny * gap;
          q.x += nx * gap;
          q.y += ny * gap;
          if (v <= 0) continue;
          double k = v * .975;
          p.vx -= k * nx;
          p.vy -= k * ny;
          q.vx += k * nx;
          q.vy += k * ny;
          if (p.n == 0 && p.spin != 0) { // falso: çarptıktan sonra ileri gider ya da geri çeker
            p.vx += p.dx * .2 * p.spin;
            p.vy += p.dy * .2 * p.spin;
            p.bx = p.dx * .032 * p.spin;
            p.by = p.dy * .032 * p.spin;
            p.push = 18;
            p.spin = 0;
          }
          if (v > .6) o.carpma(p.x + nx * R, p.y + ny * R, v);
        }
      for (Iterator<Top> it = toplar.iterator(); it.hasNext(); ) {
        Top b = it.next();
        double cut = Math.min(3, Math.max(0, Math.hypot(b.vx, b.vy) - 8) * .3);
        for (int[] h : CEP)
          if (Math.hypot(b.x - h[0], b.y - h[1]) < (h[0] == 505 ? 23 : 24) - cut) {
            it.remove();
            giren.add(b.n);
            o.cep(b, h);
            break;
          }
      }
    }
    for (Top b : toplar) {
      if (b.side != 0 && Math.hypot(b.vx, b.vy) > 1) {
        double c = Math.cos(b.side * .0042), q = Math.sin(b.side * .0042), vx = b.vx;
        b.vx = vx * c - b.vy * q;
        b.vy = vx * q + b.vy * c;
      }
      yuvarla(b, b.vx, b.vy);
      double v = Math.hypot(b.vx, b.vy), yeni = v * .994 - .035, k = yeni > .05 ? yeni / v : 0;
      b.vx *= k;
      b.vy *= k;
      b.side *= .988;
      if (b.push > 0) {
        b.push--;
        b.vx += b.bx;
        b.vy += b.by;
      }
    }
  }

  private static void yuvarla(Top b, double dx, double dy) {
    double l = Math.hypot(dx, dy);
    if (l < .001) return;
    double kx = -dy / l, ky = dx / l, t = -l / R, c = Math.cos(t), s = Math.sin(t);
    b.p = don(b.p, kx, ky, c, s);
    b.q = don(b.q, kx, ky, c, s);
    b.donus -= t;
    if (b.donus > .1) {
      b.donus = 0;
      b.kirli = true;
    }
  }

  private static double[] don(double[] a, double kx, double ky, double c, double s) {
    double x = a[0], y = a[1], z = a[2], d = (kx * x + ky * y) * (1 - c);
    double[] v = {x * c + ky * z * s + kx * d, y * c - kx * z * s + ky * d, z * c + (kx * y - ky * x) * s};
    double n = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
    if (n > 0) for (int i = 0; i < 3; i++) v[i] /= n;
    return v;
  }

  /** Atışın sonucunu baştan sona hesaplar (ekrana çizmeden). */
  void bitir() {
    Olay sessiz = new Olay() { };
    for (int i = 0; i < 2000 && hareketli(); i++) adim(sessiz);
  }

  /**
   * 8 top kuralları. d: atıştan önceki oyun; sıra, gruplar ve kazanan güncellenir.
   * ben: atışı yapan, o: karşısı.
   */
  void kurallar(JSONObject d, String ben, String o) throws JSONException {
    String duz = d.optString("duz"); // düz topların sahibi
    boolean grup = !duz.isEmpty();
    int benim = ben.equals(duz) ? 0 : 1, atis = d.optInt("atis") + 1;
    boolean sekizde = grup;
    if (grup) {
      for (Top t : toplar) if (t.n != 0 && t.n != 8 && tur(t.n) == benim) sekizde = false;
      for (int n : giren) if (n != 0 && n != 8 && tur(n) == benim) sekizde = false; // bu atışta bitirdiyse 8 henüz serbest değil
    }
    boolean yanlis = ilk < 0 || (sekizde ? ilk != 8 : !grup ? ilk == 8 : ilk == 8 || tur(ilk) != benim);
    boolean faul = giren.contains(0) || yanlis;
    String mesaj = faul ? ilk < 0 ? "Faul: hiçbir topa değmedi" : yanlis ? "Faul: yanlış topa değdi" : "Faul: beyaz top girdi" : "";
    if (giren.contains(0)) {
      double x = 300, y = 297.5;
      while (!bosMu(x, y) && x < RT - 3 * R) x += 9;
      toplar.add(0, new Top(0, x, y));
    }
    d.put("atis", atis).put("msj", mesaj).put("el", faul);
    if (giren.contains(8)) {
      if (atis == 1) toplar.add(new Top(8, 660, 297.5)); // açılışta giren 8 geri konur
      else {
        d.put("kazanan", sekizde && !faul ? ben : o);
        return;
      }
    }
    int ilkGiren = -1;
    for (int n : giren) if (n != 0 && n != 8) { ilkGiren = n; break; }
    if (!grup && atis > 1 && !faul && ilkGiren > 0) {
      duz = tur(ilkGiren) == 0 ? ben : o;
      d.put("duz", duz);
      grup = true;
      benim = ben.equals(duz) ? 0 : 1;
    }
    boolean devam = false;
    for (int n : giren) if (!faul && n != 0 && n != 8 && (!grup || tur(n) == benim)) devam = true;
    d.put("sira", devam ? ben : o);
  }
}
