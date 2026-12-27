package com.fisilti.app2;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.text.*;
import android.view.View;
import android.view.animation.PathInterpolator;

/**
 * WebView'deki hediye kutusunun aynısı: 6 üç boyutlu kutu, 13 paket; her birinin kendi açılışı.
 * Ölçüler CSS pikseli (u ile çarpılır), süreler saniye.
 */
final class Hediye {
  /* ad, ana renk (--c), kurdele rengi (--r), paket türü (null: kutu) */
  static final String[][] ALL = {
      {"Pembe", "#ff5c9d", "#ffe08a", null}, {"Kırmızı", "#e5383b", "#ffffff", null}, {"Mor", "#8b5cf6", "#f9a8d4", null},
      {"Mavi", "#3b82f6", "#fde047", null}, {"Yeşil", "#10b981", "#fecaca", null}, {"Gece", "#2b2b3a", "#f5c451", null},
      {"Fiyonk", "#ff4a88", "#eef4ff", "bow"}, {"Mavi Fiyonk", "#4f8ff7", "#ffffff", "bow"}, {"Mor Fiyonk", "#9b6bf2", "#ffe3f1", "bow"},
      {"Siyah Fiyonk", "#26262f", "#f5c451", "bow"}, {"Zarf", "#f3d9b1", "#c0392b", "zarf"}, {"Şeker", "#ff6fae", "#ffffff", "seker"},
      {"Çikolata", "#6b3a22", "#8a5232", "cikolata"}, {"Puantiye", "#ff5c7a", "#ffffff", "puan"}, {"Çizgili", "#2fbf9b", "#eafff8", "cizgi"},
      {"Gökkuşağı", "#ff9f43", "#ffffff", "gok"}, {"Yıldızlı", "#1d2453", "#ffe27a", "yildiz"}, {"Bulut", "#bfe3ff", "#ffffff", "bulut"},
      {"Kazı Kazan", "#b9bec7", "#e9ecf1", "kazi"}};

  /** Açılış bittikten sonraki zaman. */
  static final float DONE = 3f;

  private static final PathInterpolator IO = new PathInterpolator(.6f, 0, .25f, 1), OUT = new PathInterpolator(.22f, .9f, .3f, 1),
      SPRING = new PathInterpolator(.2f, 1.4f, .4f, 1);

  /** <0: kapalı; aksi halde açılışın kaçıncı saniyesi. */
  float t = -1;

  private final float u;
  private final int n, c, r;
  private final String kind;
  private final boolean end;
  private final StaticLayout text;
  private final TextPaint tp = new TextPaint(1), hint = new TextPaint(1);
  private final int surface, line;
  private final Paint p = new Paint(1);
  private float width, height, cardW, cardH;

  /** end: benim mesajım (sağa yaslı). */
  Hediye(float u, int n, String message, boolean end, Typeface font, int surface, int fg) {
    this.u = u;
    this.n = Math.floorMod(n, ALL.length);
    c = Color.parseColor(ALL[this.n][1]);
    r = Color.parseColor(ALL[this.n][2]);
    kind = ALL[this.n][3];
    this.end = end;
    this.surface = surface;
    line = c;
    tp.setTypeface(font);
    tp.setTextSize(16 * u);
    tp.setColor(fg);
    hint.setTypeface(font);
    hint.setTextSize(13 * u);
    hint.setColor(Ui.alpha(fg, .6f));
    int max = (int) (194 * u), wide = (int) Math.min(max, Math.ceil(Layout.getDesiredWidth(message, tp)));
    text = StaticLayout.Builder.obtain(message, 0, message.length(), tp, Math.max(1, wide)).setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setIncludePad(false).setLineSpacing(4 * u, 1).build();
    cardW = Math.max((kind != null ? 92 : 62) * u, wide + 36 * u);
    cardH = text.getHeight() + 28 * u;
  }

  private boolean open() { return t >= 0; }

  private static float clamp(float x) { return x < 0 ? 0 : x > 1 ? 1 : x; }

  /** CSS @keyframes gibi: offsets 0..1, her aralığa yumuşatma ayrı uygulanır. */
  private static float key(float x, PathInterpolator ease, float... pairs) {
    if (x <= pairs[0]) return pairs[1];
    for (int i = 2; i < pairs.length; i += 2)
      if (x <= pairs[i]) {
        float k = ease.getInterpolation(clamp((x - pairs[i - 2]) / (pairs[i] - pairs[i - 2])));
        return pairs[i - 1] + (pairs[i + 1] - pairs[i - 1]) * k;
      }
    return pairs[pairs.length - 1];
  }

  /* ---- ölçü ---- */

  float width() {
    measure();
    return width;
  }

  float height() {
    measure();
    return height;
  }

  private float side() { return "seker".equals(kind) ? 20 * u : 0; }

  private float top() { return "bulut".equals(kind) ? 14 * u : 0; }

  private float grow() { return t >= DONE ? 1 : clamp((t - .25f) / .7f); }

  private float boxLeft() { return open() && t >= 1.45f ? 0 : 1; }

  private void measure() {
    if (kind != null) {
      width = cardW + 2 * side() + 8 * u;
      height = cardH + top() + 8 * u;
      return;
    }
    if (!open()) {
      width = Math.max(170 * u, cardW);
      height = 154 * u;
      return;
    }
    float gone = IO.getInterpolation(clamp((t - 1f) / .45f));
    boolean done = t >= DONE;
    width = done ? cardW + 8 * u : Math.max(150 * u, cardW + 8 * u);
    height = 8 * u + cardH * SPRING.getInterpolation(grow()) + (done ? 0 : 116 * u * (1 - gone));
  }

  /* ---- çizim ---- */

  void draw(Canvas canvas) {
    measure();
    if (kind != null) wrapped(canvas);
    else boxed(canvas);
  }

  private void card(Canvas canvas, RectF box, float radius, float alpha, boolean words, float wordAlpha, float wordDy) {
    if (alpha <= 0) return;
    p.reset();
    p.setAntiAlias(true);
    p.setColor(surface);
    p.setAlpha((int) (255 * clamp(alpha)));
    p.setShadowLayer(6 * u, 0, 2 * u, Ui.alpha(Color.BLACK, .18f * clamp(alpha)));
    canvas.drawRoundRect(box, radius, radius, p);
    p.clearShadowLayer();
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(2 * u);
    p.setColor(line);
    p.setAlpha((int) (255 * clamp(alpha)));
    canvas.drawRoundRect(box, radius, radius, p);
    if (!words || wordAlpha <= 0) return;
    canvas.save();
    canvas.translate(box.centerX() - text.getWidth() / 2f, box.centerY() - text.getHeight() / 2f + wordDy);
    int a = tp.getAlpha();
    tp.setAlpha((int) (a * clamp(wordAlpha * alpha)));
    text.draw(canvas);
    tp.setAlpha(a);
    canvas.restore();
  }

  private void boxed(Canvas canvas) {
    float bw = 124 * u, bh = 116 * u;
    if (!open()) {
      float left = end ? width - bw - 4 * u : 4 * u;
      float wig = wiggle(2.2f);
      canvas.save();
      canvas.rotate(wig, left + bw / 2, 10 * u + bh / 2);
      canvas.translate(left, 10 * u);
      box(canvas, bw / 100, 0, 0, 0, 1, 1, 1, 0, 1, 1);
      canvas.restore();
      String s = "Açmak için dokun 🎁";
      canvas.drawText(s, end ? width - hint.measureText(s) - 4 * u : 4 * u, height - 8 * u, hint);
      return;
    }
    float appear = clamp((t - .25f) / .7f), k = SPRING.getInterpolation(appear);
    float cl = end ? width - cardW - 4 * u : 4 * u;
    if (t >= DONE) k = appear = 1;
    if (t < 1.45f) {
      float boxTop = 4 * u + cardH * k, left = end ? width - bw - 4 * u : 4 * u;
      float gone = IO.getInterpolation(clamp((t - 1f) / .45f));
      float alpha = 1 - gone, scale = 1 - .7f * gone, rot = 0, turn = 1;
      if (n == 2) {
        float x = clamp(t / 1.2f), angle = key(x, IO, 0, 0, .3f, 0, .8f, 540, 1, 720);
        turn = (float) Math.cos(Math.toRadians(angle));
        scale = key(x, IO, 0, 1, .8f, 1, 1, 0);
        alpha = key(x, IO, 0, 1, .8f, 1, 1, 0);
      } else if (n == 3) {
        float x = clamp(t / 1.2f);
        scale = key(x, IO, 0, 1, .3f, .85f, .7f, 1.35f, 1, 1.8f);
        alpha = key(x, IO, 0, 1, .7f, 1, 1, 0);
      } else if (n == 4) {
        float x = clamp(t / 1.3f);
        rot = key(x, IO, 0, 0, .4f, -12, 1, 360);
        scale = key(x, IO, 0, 1, .4f, 1, 1, 0);
        alpha = key(x, IO, 0, 1, .4f, 1, 1, 0);
      }
      float dy = 0, lidRot = 0, sx = 1, sy = 1, lidAlpha;
      float x = clamp(t);
      if (n == 0) {
        dy = key(x, OUT, 0, 0, .2f, -6, 1, -40);
        lidRot = key(x, OUT, 0, 0, .2f, 0, 1, -18);
        lidAlpha = key(x, OUT, 0, 1, .2f, 1, 1, 0);
      } else if (n == 1) {
        dy = key(x, OUT, 0, 0, .25f, 6, 1, -90);
        lidRot = key(x, OUT, 0, 0, .25f, 0, 1, 360);
        sx = key(x, OUT, 0, 1, .25f, 1.05f, 1, 1);
        sy = key(x, OUT, 0, 1, .25f, .8f, 1, 1);
        lidAlpha = key(x, OUT, 0, 1, .25f, 1, 1, 0);
      } else {
        dy = key(x, OUT, 0, 0, 1, -46);
        lidRot = key(x, OUT, 0, 0, 1, 8);
        lidAlpha = key(x, OUT, 0, 1, 1, 0);
      }
      float base = n == 5 ? IO.getInterpolation(clamp(t - .2f)) : 0;
      if (alpha > 0) {
        canvas.save();
        canvas.translate(left, boxTop);
        canvas.rotate(rot, bw / 2, bh / 2);
        canvas.scale(scale * turn, scale, bw / 2, bh / 2);
        box(canvas, bw / 100, dy, lidRot, clamp(alpha), sx, sy, clamp(lidAlpha), 40 * base, 1 - .4f * base, 1 - base);
        canvas.restore();
      }
    }
    float a = clamp(appear * 1.6f);
    RectF box = new RectF(cl, 4 * u + (1 - k) * 70 * u, cl + cardW, 4 * u + (1 - k) * 70 * u + cardH);
    canvas.save();
    canvas.scale(.3f + .7f * k, .3f + .7f * k, box.centerX(), box.centerY());
    card(canvas, box, 16 * u, a, true, 1, 0);
    canvas.restore();
  }

  /** 100x94 birimlik kutu; dy/lidRot/sx/sy kapağa, baseDy/baseScale gövdeye uygulanır. */
  private void box(Canvas canvas, float s, float dy, float lidRot, float alphaOverride, float sx, float sy, float lidAlpha,
      float baseDy, float baseScale, float baseAlpha) {
    float alpha = t < 0 ? 1 : alphaOverride;
    canvas.save();
    canvas.scale(s, s);
    int all = canvas.saveLayerAlpha(-60, -120, 160, 170, (int) (255 * alpha));
    p.reset();
    p.setAntiAlias(true);
    p.setColor(Ui.alpha(Color.BLACK, .18f));
    canvas.drawOval(new RectF(8, 84, 92, 94), p);
    int g = canvas.saveLayerAlpha(-60, -20, 160, 170, (int) (255 * baseAlpha));
    canvas.translate(0, baseDy);
    canvas.scale(baseScale, baseScale, 50, 66);
    rect(canvas, 13, 44, 74, 45, c, 7);
    rect(canvas, 42, 44, 16, 45, r, 0);
    sheen(canvas, 13, 44, 74, 45, 7);
    rect(canvas, 13, 44, 74, 9, 0x30000000, 0);
    canvas.restoreToCount(g);
    int l = canvas.saveLayerAlpha(-90, -130, 190, 170, (int) (255 * lidAlpha));
    canvas.translate(0, dy);
    canvas.rotate(lidRot, 50, 30);
    canvas.scale(sx, sy, 50, 40);
    rect(canvas, 7, 30, 86, 19, c, 6);
    rect(canvas, 41, 30, 18, 19, r, 0);
    sheen(canvas, 7, 30, 86, 19, 6);
    rect(canvas, 11, 32, 78, 3, 0x60FFFFFF, 2);
    canvas.translate(20, 1);
    canvas.scale(.6f, .6f);
    bow(canvas, p, r);
    canvas.restoreToCount(l);
    canvas.restoreToCount(all);
    canvas.restore();
  }

  private void rect(Canvas canvas, float x, float y, float w, float h, int color, float radius) {
    p.setShader(null);
    p.setColor(color);
    canvas.drawRoundRect(new RectF(x, y, x + w, y + h), radius, radius, p);
  }

  private void sheen(Canvas canvas, float x, float y, float w, float h, float radius) {
    p.setColor(Color.BLACK);
    p.setShader(new LinearGradient(x, 0, x + w, 0, new int[]{0x59FFFFFF, 0x00FFFFFF, 0x00000000, 0x4D000000},
        new float[]{0, .35f, .65f, 1}, Shader.TileMode.CLAMP));
    canvas.drawRoundRect(new RectF(x, y, x + w, y + h), radius, radius, p);
    p.setShader(null);
  }

  /** 100x70 birimlik fiyonk. */
  private static void bow(Canvas canvas, Paint p, int color) {
    Path tails = new Path();
    tails.moveTo(44, 36); tails.cubicTo(38, 46, 30, 54, 20, 58); tails.lineTo(31, 59); tails.lineTo(34, 68);
    tails.cubicTo(44, 60, 50, 48, 52, 38); tails.close();
    tails.moveTo(56, 36); tails.cubicTo(62, 46, 70, 54, 80, 58); tails.lineTo(69, 59); tails.lineTo(66, 68);
    tails.cubicTo(56, 60, 50, 48, 48, 38); tails.close();
    Path loops = new Path();
    loops.moveTo(48, 30); loops.cubicTo(36, 10, 10, 2, 5, 17); loops.cubicTo(0, 32, 15, 46, 48, 35); loops.close();
    loops.moveTo(52, 30); loops.cubicTo(64, 10, 90, 2, 95, 17); loops.cubicTo(100, 32, 85, 46, 52, 35); loops.close();
    Shader down = new LinearGradient(0, 8, 0, 68, new int[]{0x73FFFFFF, 0x00FFFFFF, 0x40000000}, new float[]{0, .45f, 1}, Shader.TileMode.CLAMP);
    for (Path path : new Path[]{tails, loops}) {
      p.setShader(null); p.setColor(color); canvas.drawPath(path, p);
      p.setColor(Color.BLACK); p.setShader(down); canvas.drawPath(path, p);
    }
    p.setShader(null);
    Path shade = new Path();
    shade.moveTo(43, 30); shade.cubicTo(32, 18, 17, 14, 15, 21); shade.cubicTo(13, 28, 25, 35, 43, 32); shade.close();
    shade.moveTo(57, 30); shade.cubicTo(68, 18, 83, 14, 85, 21); shade.cubicTo(87, 28, 75, 35, 57, 32); shade.close();
    p.setColor(0x33000000); canvas.drawPath(shade, p);
    RectF knot = new RectF(40, 23, 60, 42);
    p.setColor(color); canvas.drawRoundRect(knot, 8, 8, p);
    p.setColor(Color.BLACK); p.setShader(down); canvas.drawRoundRect(knot, 8, 8, p);
    p.setShader(null);
  }

  private float wiggle(float period) {
    float x = SystemClock.uptimeMillis() % (long) (period * 1000) / (period * 1000);
    return key(x, OUT, 0, 0, .7f, 0, .76f, -9, .82f, 8, .88f, -5, .94f, 2, 1, 0);
  }

  private float radius() {
    switch (kind) {
      case "bow": case "seker": case "bulut": return 26 * u;
      case "kazi": return 12 * u;
      case "zarf": case "cikolata": return 10 * u;
      default: return 18 * u;
    }
  }

  private void wrapped(Canvas canvas) {
    float left = end ? width - cardW - side() - 4 * u : side() + 4 * u, y = top() + 4 * u;
    RectF box = new RectF(left, y, left + cardW, y + cardH);
    float radius = Math.min(radius(), cardH / 2);
    if (!open()) {
      canvas.save();
      canvas.rotate(wiggle(2.6f), box.centerX(), box.centerY());
      cover(canvas, box, radius, 0);
      shine(canvas, box, radius);
      canvas.restore();
      return;
    }
    if (t >= DONE) { card(canvas, box, radius, 1, true, 1, 0); return; }
    float late = n == 10 ? .9f : n == 18 ? 1.9f : .65f;
    float x = clamp((t - late) / .6f);
    float alpha = key(x, OUT, 0, 0, .6f, 1, 1, 1), scale = key(x, OUT, 0, .7f, .6f, 1.06f, 1, 1);
    float words = OUT.getInterpolation(clamp((t - late - .1f) / .6f));
    canvas.save();
    canvas.scale(scale, scale, box.centerX(), box.centerY());
    card(canvas, box, radius, alpha, true, words, 7 * u * (1 - words));
    canvas.restore();
    leave(canvas, box, radius);
  }

  /** Kapalı görünümün kopyası, türüne göre bir hareketle gider. */
  private void leave(Canvas canvas, RectF box, float radius) {
    float x, a = 1, sx = 1, sy = 1, ty = 0, rot = 0, rx = 0, px = box.centerX(), py = box.centerY();
    switch (n) {
      case 6:
        x = clamp(t / .8f); rx = key(x, IO, 0, 0, .25f, -18, 1, 95); sx = sy = key(x, IO, 0, 1, .25f, 1.05f, 1, 1); a = key(x, IO, 0, 1, .25f, 1, 1, 0); break;
      case 7:
        x = clamp(t / 1.1f); px = box.left + box.width() * .08f;
        rot = key(x, IO, 0, 0, .2f, 7, .4f, -5, .6f, 3, 1, 10); ty = key(x, IO, 0, 0, .6f, 0, 1, 70); a = key(x, IO, 0, 1, .6f, 1, 1, 0); break;
      case 8:
        x = clamp(t / .9f); rot = key(x, IO, 0, 0, .25f, -14, 1, 540); sx = sy = key(x, IO, 0, 1, .25f, 1.1f, 1, 0); a = key(x, IO, 0, 1, .25f, 1, 1, 0); break;
      case 9:
        x = clamp(t / 1.3f); sx = key(x, IO, 0, 1, .2f, 1.08f, .45f, .96f, 1, .7f); sy = key(x, IO, 0, 1, .2f, .9f, .45f, 1.06f, 1, .7f);
        ty = key(x, IO, 0, 0, .2f, 0, .45f, -14, 1, -100); a = key(x, IO, 0, 1, .45f, 1, 1, 0); break;
      case 10:
        x = clamp((t - .8f) / .6f); ty = key(x, IO, 0, 0, 1, 36); sx = sy = key(x, IO, 0, 1, 1, .75f); a = 1 - x; break;
      case 11:
        x = clamp(t - .25f); rx = key(x, IO, 0, 0, 1, 720); sx = sy = key(x, IO, 0, 1, 1, .3f); a = key(x, IO, 0, 1, .7f, 1, 1, 0); break;
      case 12:
        x = clamp(t); sx = key(x, IO, 0, 1, .25f, 1.06f, 1, .8f); sy = key(x, IO, 0, 1, .25f, .92f, 1, .8f);
        ty = key(x, IO, 0, 0, .25f, 8, 1, -90); rx = key(x, IO, 0, 0, .25f, 0, 1, 360); a = key(x, IO, 0, 1, .25f, 1, 1, 0); break;
      case 13:
        x = clamp(t); sx = key(x, IO, 0, 1, .15f, 1.08f, .3f, .92f, .45f, 1.1f, .65f, 1.02f, 1, 1.45f);
        sy = key(x, IO, 0, 1, .15f, .9f, .3f, 1.1f, .45f, .94f, .65f, 1.02f, 1, 1.45f); a = key(x, IO, 0, 1, .65f, 1, 1, 0); break;
      case 14:
        x = clamp(t / .9f); sx = key(x, IO, 0, 1, .25f, 1.08f, 1, 0); a = key(x, IO, 0, 1, .25f, 1, 1, 0); break;
      case 15:
        x = clamp(t / .9f); sx = key(x, IO, 0, 1, .22f, .08f, .45f, 1.08f, .68f, .08f, .8f, .8f, 1, 0); a = key(x, IO, 0, 1, .8f, 1, 1, 0); break;
      case 16:
        x = clamp(t / 1.1f); sx = sy = key(x, IO, 0, 1, .25f, .85f, 1, .05f); rot = key(x, IO, 0, 0, .25f, -5, 1, 30);
        ty = key(x, IO, 0, 0, .25f, 0, 1, -100); a = key(x, IO, 0, 1, .25f, 1, 1, 0); break;
      case 17:
        x = clamp(t / 1.4f); ty = key(x, IO, 0, 0, .5f, -26, 1, -70); sx = sy = key(x, IO, 0, 1, .5f, 1, 1, 1.15f); a = key(x, IO, 0, 1, .5f, 1, 1, 0); break;
      default:
        x = clamp((t - 1.8f) / .7f); rx = key(x, IO, 0, 0, .3f, 0, 1, -95); sx = sy = key(x, IO, 0, 1, .3f, 1.1f, 1, 1); a = key(x, IO, 0, 1, .3f, 1, 1, 0);
    }
    if (a <= 0) return;
    canvas.save();
    canvas.translate(0, ty * u);
    canvas.rotate(rot, px, py);
    canvas.scale(sx, sy, px, py);
    if (rx != 0) {
      android.graphics.Camera cam = new android.graphics.Camera();
      Matrix m = new Matrix();
      cam.rotateX(rx);
      cam.getMatrix(m);
      m.preTranslate(-px, -py);
      m.postTranslate(px, py);
      canvas.concat(m);
    }
    int layer = canvas.saveLayerAlpha(box.left - 40 * u, box.top - 30 * u, box.right + 40 * u, box.bottom + 20 * u, (int) (255 * clamp(a)));
    cover(canvas, box, radius, t);
    canvas.restoreToCount(layer);
    canvas.restore();
  }

  private void shine(Canvas canvas, RectF box, float radius) {
    float x = SystemClock.uptimeMillis() % 3000 / 3000f;
    if (x < .55f) return;
    float at = box.left - box.width() * .6f + (x - .55f) / .45f * box.width() * 2.2f;
    p.reset();
    p.setAntiAlias(true);
    p.setColor(Color.BLACK);
    p.setShader(new LinearGradient(at - 16 * u, box.top, at + 16 * u, box.top + 12 * u, new int[]{0, 0x8CFFFFFF, 0},
        null, Shader.TileMode.CLAMP));
    canvas.drawRoundRect(box, radius, radius, p);
    p.setShader(null);
  }

  private void fill(Canvas canvas, RectF b, Shader shader) {
    p.setColor(Color.BLACK);
    p.setShader(shader);
    canvas.drawRect(b, p);
    p.setShader(null);
  }

  private void color(Canvas canvas, RectF b, int color) {
    p.setShader(null);
    p.setColor(color);
    canvas.drawRect(b, p);
  }

  private Path polygon(float x, float y, float w, float h, float... pts) {
    Path path = new Path();
    for (int i = 0; i < pts.length; i += 2) {
      if (i == 0) path.moveTo(x + pts[i] * w, y + pts[i + 1] * h);
      else path.lineTo(x + pts[i] * w, y + pts[i + 1] * h);
    }
    path.close();
    return path;
  }

  /** Paketin kendisi. open: açılışın saniyesi (parçalar hareket eder). */
  private void cover(Canvas canvas, RectF b, float radius, float open) {
    float w = b.width(), h = b.height();
    int d = Ui.mix(c, Color.BLACK, .28f);
    p.reset();
    p.setAntiAlias(true);
    p.setColor(c);
    p.setShadowLayer(8 * u, 0, 4 * u, 0x3D000000);
    canvas.drawRoundRect(b, radius, radius, p);
    p.clearShadowLayer();

    if (kind.equals("seker")) { // bükülmüş uçlar
      float away = open > 0 ? IO.getInterpolation(clamp(open / .8f)) : 0;
      for (int i = 0; i < 2; i++) {
        float ew = 22 * u, x = i == 0 ? b.left - ew + 4 * u : b.right - 4 * u, dir = i == 0 ? -1 : 1;
        canvas.save();
        canvas.translate(dir * 34 * u * away, 0);
        canvas.rotate(dir * 90 * away, x + ew / 2, b.centerY());
        Path wing = i == 0 ? polygon(x, b.top, ew, h, 0, 0, .3f, .2f, 1, .38f, 1, .62f, .3f, .8f, 0, 1, .18f, .5f)
            : polygon(x, b.top, ew, h, 1, 0, .7f, .2f, 0, .38f, 0, .62f, .7f, .8f, 1, 1, .82f, .5f);
        p.setColor(Ui.alpha(c, 1 - away));
        canvas.drawPath(wing, p);
        p.setColor(Ui.alpha(0xFFFFB3D1, 1 - away));
        p.setStrokeWidth(2.5f * u);
        float from = i == 0 ? x + ew : x, to = i == 0 ? x : x + ew;
        for (int k = -2; k <= 2; k++) canvas.drawLine(from, b.centerY() + k * h * .03f, to, b.centerY() + k * h * .2f, p);
        canvas.restore();
      }
    }
    if (kind.equals("bulut")) {
      p.setColor(Color.WHITE);
      canvas.drawCircle(b.left + w * .16f + 17 * u, b.top + 4 * u, 17 * u, p);
      canvas.drawCircle(b.right - w * .16f - 22 * u, b.top + 4 * u, 22 * u, p);
    }

    Path clip = new Path();
    clip.addRoundRect(b, radius, radius, Path.Direction.CW);
    canvas.save();
    canvas.clipPath(clip);
    float cx = b.centerX(), cy = b.centerY();
    switch (kind) {
      case "bow":
        fill(canvas, b, new RadialGradient(b.left + w * .3f, b.top, w, 0x59FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        int[] band = {d, r, Color.WHITE, r, d};
        float[] stops = {0, .25f, .5f, .75f, 1};
        fill(canvas, new RectF(cx - 6 * u, b.top, cx + 6 * u, b.bottom), new LinearGradient(cx - 6 * u, 0, cx + 6 * u, 0, band, stops, Shader.TileMode.CLAMP));
        fill(canvas, new RectF(b.left, cy - 6 * u, b.right, cy + 6 * u), new LinearGradient(0, cy - 6 * u, 0, cy + 6 * u, band, stops, Shader.TileMode.CLAMP));
        break;
      case "zarf": {
        p.setColor(0xFFE7C793);
        canvas.drawPath(polygon(b.left, b.bottom - h * .7f, w / 2, h * .7f, 0, 0, 1, 1, 0, 1), p);
        canvas.drawPath(polygon(cx, b.bottom - h * .7f, w / 2, h * .7f, 1, 0, 1, 1, 0, 1), p);
        float flap = open > 0 ? IO.getInterpolation(clamp(open / .8f)) : 0;
        p.setColor(0xFFF7E1B5);
        canvas.drawPath(polygon(b.left, b.top, w, h * .62f * (1 - 1.75f * flap), 0, 0, 1, 0, .5f, 1), p);
        float seal = open > 0 ? OUT.getInterpolation(clamp(open / .5f)) : 0;
        float sy = b.top + h * .56f;
        canvas.save();
        canvas.scale(1 + seal, 1 + seal, cx, sy);
        canvas.rotate(120 * seal, cx, sy);
        p.setColor(Ui.alpha(r, 1 - seal));
        canvas.drawCircle(cx, sy, 13 * u, p);
        p.setColor(Ui.alpha(0xFFFFD9A0, 1 - seal));
        p.setTextSize(15 * u);
        p.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("✦", cx, sy + 5 * u, p);
        canvas.restore();
        break;
      }
      case "seker":
        canvas.save();
        canvas.rotate(35, cx, cy);
        for (float x = cx - w; x < cx + w; x += 19 * u) {
          color(canvas, new RectF(x + 11 * u, cy - w, x + 13 * u, cy + w), 0xFFFFC2DA);
          color(canvas, new RectF(x + 13 * u, cy - w, x + 19 * u, cy + w), r);
        }
        canvas.restore();
        fill(canvas, b, new LinearGradient(0, b.top, 0, cy, 0xA6FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        break;
      case "cikolata":
        fill(canvas, b, new LinearGradient(b.left, b.top, b.left + w * .4f, b.bottom, r, c, Shader.TileMode.CLAMP));
        for (float x = b.left; x < b.right; x += 24 * u) {
          color(canvas, new RectF(x, b.top, x + 2 * u, b.bottom), 0x40FFFFFF);
          color(canvas, new RectF(x + 21 * u, b.top, x + 24 * u, b.bottom), 0x73000000);
        }
        color(canvas, new RectF(b.left, b.top + h * .47f, b.right, b.top + h * .52f), 0x73000000);
        color(canvas, new RectF(b.left, b.top + h * .52f, b.right, b.top + h * .57f), 0x38FFFFFF);
        p.setColor(Color.BLACK);
        p.setShader(new LinearGradient(b.right - w * .38f, b.top, b.right, b.bottom,
            new int[]{0xFF9A6B12, 0xFFFFE9A3, 0xFFD4A52C, 0xFFFFF3C4, 0xFFA87715}, null, Shader.TileMode.CLAMP));
        canvas.drawPath(polygon(b.right - w * .38f, b.top, w * .38f, h, .18f, 0, 1, 0, 1, 1, 0, 1, .12f, .8f, .03f, .6f, .16f, .4f, .06f, .2f), p);
        p.setShader(null);
        break;
      case "puan":
        fill(canvas, b, new LinearGradient(0, b.top, 0, b.bottom, new int[]{0xFFFF8FA6, c, 0xFFD92F55}, new float[]{0, .6f, 1}, Shader.TileMode.CLAMP));
        for (float x = b.left; x < b.right + 9 * u; x += 17 * u)
          for (float y = b.top; y < b.bottom + 9 * u; y += 17 * u) {
            p.setColor(Color.WHITE);
            canvas.drawCircle(x + 7 * u, y + 6 * u, 3.6f * u, p);
            p.setColor(0xFFFFD1DA);
            canvas.drawCircle(x + 15.5f * u, y + 14.5f * u, 2.6f * u, p);
          }
        break;
      case "cizgi":
        canvas.save();
        canvas.rotate(45, cx, cy);
        for (float x = cx - w; x < cx + w; x += 20 * u) {
          color(canvas, new RectF(x + 9 * u, cy - w, x + 11 * u, cy + w), 0xFF1C8F75);
          color(canvas, new RectF(x + 11 * u, cy - w, x + 18 * u, cy + w), r);
          color(canvas, new RectF(x + 18 * u, cy - w, x + 20 * u, cy + w), 0xFFFFD166);
        }
        canvas.restore();
        fill(canvas, b, new RadialGradient(b.left + w * .3f, b.top, w * .8f, 0x8CFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        break;
      case "gok":
        fill(canvas, b, new LinearGradient(b.left, b.top, b.right, b.top + 16 * u,
            new int[]{0xFFFF5F8F, 0xFFFF9F43, 0xFFFFE66D, 0xFF5EE7A0, 0xFF4FACFE, 0xFFA66BF3, 0xFFFF6FD8}, null, Shader.TileMode.CLAMP));
        fill(canvas, b, new LinearGradient(0, b.top, 0, cy, 0xBFFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        break;
      case "yildiz":
        fill(canvas, b, new LinearGradient(0, b.top, 0, b.bottom, new int[]{0xFF35408A, c, c}, new float[]{0, .65f, 1}, Shader.TileMode.CLAMP));
        fill(canvas, b, new RadialGradient(b.left + w * .75f, b.top + h * .2f, w * .5f, 0xFF6B4FB8, 0x006B4FB8, Shader.TileMode.CLAMP));
        for (float x = b.left + 3 * u; x < b.right; x += 23 * u)
          for (float y = b.top + 4 * u; y < b.bottom; y += 19 * u) { p.setColor(r); canvas.drawCircle(x + 9 * u, y + 6 * u, 1.6f * u, p); }
        for (float x = b.left + 11 * u; x < b.right; x += 31 * u)
          for (float y = b.top + 12 * u; y < b.bottom; y += 27 * u) { p.setColor(Color.WHITE); canvas.drawCircle(x, y, 1.1f * u, p); }
        p.setColor(r);
        p.setShadowLayer(5 * u, 0, 0, r);
        canvas.drawCircle(b.left + 23 * u, cy, 11 * u, p);
        p.clearShadowLayer();
        p.setColor(Ui.mix(c, 0xFF35408A, .5f));
        canvas.drawCircle(b.left + 29 * u, cy - 3 * u, 10 * u, p);
        break;
      case "bulut":
        fill(canvas, b, new LinearGradient(0, b.top, 0, b.bottom, new int[]{Color.WHITE, Color.WHITE, c}, new float[]{0, .2f, 1}, Shader.TileMode.CLAMP));
        break;
      default: // kazı kazan
        fill(canvas, b, new LinearGradient(b.left, b.top, b.left + 30 * u, b.top + 14 * u,
            new int[]{0xFF9AA1AD, 0xFFEEF1F5, 0xFFB9BEC7, 0xFFF7F8FA, 0xFF9AA1AD}, null, Shader.TileMode.MIRROR));
        p.setColor(Color.WHITE);
        for (float x = b.left + 4 * u; x < b.right; x += 9 * u)
          for (float y = b.top + 5 * u; y < b.bottom; y += 11 * u) canvas.drawCircle(x, y, 1.1f * u, p);
        p.setTextSize(15 * u);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.CENTER);
        if (open <= 0) {
          p.setColor(0xFF6C7380);
          canvas.drawText("? ? ?", cx, cy + 5 * u, p);
        } else {
          String[] strip = {"?", "7", "♦", "♣", "★", "7", "♦", "♣", "7", "★"};
          for (int i = 0; i < 3; i++) {
            float x = cx + (i - 1) * 26 * u - 11 * u;
            RectF reel = new RectF(x, cy - 13 * u, x + 22 * u, cy + 13 * u);
            p.setColor(Color.WHITE);
            canvas.drawRoundRect(reel, 6 * u, 6 * u, p);
            float pos = 9 * OUT.getInterpolation(clamp(open / (.9f + i * .35f)));
            canvas.save();
            canvas.clipRect(reel);
            p.setColor(0xFFD63B6A);
            for (int k = 0; k < strip.length; k++) canvas.drawText(strip[k], reel.centerX(), cy + 6 * u + (k - pos) * 26 * u, p);
            canvas.restore();
          }
        }
    }
    // kabarıklık: üstte ışık, altta gölge
    fill(canvas, b, new LinearGradient(0, b.top, 0, b.top + 4 * u, 0x8CFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
    fill(canvas, b, new LinearGradient(0, b.bottom - 10 * u, 0, b.bottom, 0x00000000, 0x33000000, Shader.TileMode.CLAMP));
    canvas.restore();
    if (kind.equals("kazi")) {
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(3 * u);
      p.setColor(0xFFF5C451);
      canvas.drawRoundRect(b, radius, radius, p);
      p.setStyle(Paint.Style.FILL);
    }
    if (kind.equals("bow")) {
      float bw = 54 * u;
      canvas.save();
      canvas.translate(cx - bw / 2, cy - bw * .35f);
      canvas.scale(bw / 100, bw / 100);
      p.setShader(null);
      bow(canvas, p, r);
      canvas.restore();
    }
  }

  /** Seçme panelindeki küçük görünüm. */
  static final class Art extends View {
    private final float u;
    private final Hediye gift;

    Art(Context context, float u, int n) {
      super(context);
      this.u = u;
      gift = new Hediye(u, n, "", false, Typeface.DEFAULT, Color.WHITE, Color.BLACK);
    }

    @Override protected void onDraw(Canvas canvas) {
      float w = getWidth(), h = getHeight();
      if (gift.kind == null) {
        canvas.save();
        canvas.translate(w / 2 - 31 * u, h / 2 - 29 * u);
        gift.box(canvas, .62f * u, 0, 0, 1, 1, 1, 1, 0, 1, 1);
        canvas.restore();
        return;
      }
      float half = ("seker".equals(gift.kind) ? 20 : 33) * u;
      RectF box = new RectF(w / 2 - half, h / 2 - 18 * u, w / 2 + half, h / 2 + 18 * u);
      if ("bulut".equals(gift.kind)) box.offset(0, 6 * u);
      canvas.save();
      if (gift.kind.equals("bow") || gift.kind.equals("bulut")) canvas.scale(.82f, .82f, w / 2, h / 2);
      gift.cover(canvas, box, gift.kind.matches("bow|seker|bulut") ? 18 * u : gift.radius() * .8f, 0);
      canvas.restore();
    }
  }
}
