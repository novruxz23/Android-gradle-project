package com.fisilti.app2;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import java.util.Random;

/** Tepki animasyonları, web'deki altı patlama çeşidi ve mesaja uçan emoji. */
final class Patlama extends View {
  static final String[][] FX = {{"gum", "💥", "Güm"}, {"klasik", "✨", "Patlama"}, {"yagmur", "🌧", "Yağmur"},
      {"fisek", "🎆", "Havai fişek"}, {"balon", "🎈", "Balon"}, {"girdap", "🌀", "Girdap"},
      {"kalp", "💞", "Dev kalp"}, {"fiskiye", "⛲", "Fıskiye"}, {"konfeti", "🎊", "Konfeti"},
      {"meteor", "☄️", "Meteor"}, {"yorunge", "🪐", "Yörünge"}, {"dalga", "🌊", "Dalga"}};

  private final Paint p = new Paint(1);
  private final String emoji, kind;
  private final float u, x, y, tx, ty, grow;
  private final float[][] r = new float[96][3];
  private final int accent;
  private float ms;

  private Patlama(MesajActivity a, String emoji, String kind, float x, float y, float tx, float ty, float grow) {
    super(a);
    this.emoji = emoji;
    this.kind = kind;
    u = a.u;
    accent = a.ui.accent;
    this.x = x; this.y = y; this.tx = tx; this.ty = ty;
    this.grow = grow;
    p.setTextAlign(Paint.Align.CENTER);
    setElevation(60 * u);
    Random random = new Random();
    for (float[] one : r) for (int i = 0; i < 3; i++) one[i] = random.nextFloat();
  }

  static String chosen(Context c) { return c.getSharedPreferences("mesaj", 0).getString("boom", "gum"); }

  /** Seçili patlama; x ve y kök görünüme göredir. */
  static void burst(MesajActivity a, float x, float y, String emoji) { burst(a, x, y, emoji, chosen(a)); }

  static void burst(MesajActivity a, float x, float y, String emoji, String kind) {
    float w = a.root.getWidth(), h = a.root.getHeight();
    float cx = Math.max(90 * a.u, Math.min(w - 90 * a.u, x)), cy = Math.max(130 * a.u, Math.min(h - 130 * a.u, y));
    int length;
    switch (kind) {
      case "yagmur": length = 2450; break;
      case "balon": length = 2750; break;
      case "kalp": case "fiskiye": case "konfeti": length = 2300; break;
      case "fisek": case "girdap": case "meteor": case "yorunge": case "dalga": length = 2100; break;
      default: length = 1600;
    }
    new Patlama(a, emoji, kind, cx, cy, cx, cy, 1).run(length, null);
    a.root.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
    if (kind.equals("gum")) a.shake();
  }

  /** Emoji dokunulan yerde büyür ve mesajın altındaki yerine uçar. strong: basılı tutunca daha büyük. */
  static void fly(MesajActivity a, String emoji, float x, float y, float tx, float ty, boolean strong, Runnable landed) {
    new Patlama(a, emoji, null, x, y, tx, ty, strong ? 2.3f : 1.6f).run(580, landed);
  }

  private void run(int length, Runnable end) {
    MesajActivity a = (MesajActivity) getContext();
    a.root.addView(this, -1, -1);
    ValueAnimator v = ValueAnimator.ofFloat(0, length);
    v.setDuration(length);
    v.setInterpolator(new LinearInterpolator());
    v.addUpdateListener(an -> { ms = (float) an.getAnimatedValue(); invalidate(); });
    v.addListener(new android.animation.AnimatorListenerAdapter() {
      @Override public void onAnimationEnd(android.animation.Animator an) {
        a.root.removeView(Patlama.this);
        if (end != null) end.run();
      }
    });
    v.start();
  }

  private static final Interpolator FLY = new PathInterpolator(.3f, .1f, .3f, 1), OUT = new PathInterpolator(.2f, .7f, .3f, 1),
      EASE_OUT = new PathInterpolator(0, 0, .58f, 1), EASE_IN = new PathInterpolator(.42f, 0, 1, 1),
      RAIN = new PathInterpolator(.4f, .1f, .8f, .8f), LINEAR = new LinearInterpolator();

  /** Bir ana kare: {yer (0-1), x, y, ölçek, saydamlık, dönüş}. */
  private static float[] k(float at, float x, float y, float scale, float alpha, float turn) {
    return new float[]{at, x, y, scale, alpha, turn};
  }

  /** web'deki element.animate: t süre oranı, ease bütün harekete uygulanır. */
  private void play(Canvas c, float size, float t, Interpolator ease, float[]... f) {
    if (t <= 0 || t >= 1) return;
    float e = ease.getInterpolation(t);
    int i = 1;
    while (i < f.length - 1 && f[i][0] < e) i++;
    float[] a = f[i - 1], b = f[i];
    float q = (e - a[0]) / (b[0] - a[0]);
    float scale = a[3] + (b[3] - a[3]) * q;
    draw(c, a[1] + (b[1] - a[1]) * q, a[2] + (b[2] - a[2]) * q, size * scale, a[4] + (b[4] - a[4]) * q, a[5] + (b[5] - a[5]) * q);
  }

  /** size: emojinin ekrandaki boyu (px). Çok büyük yazı yerine küçük yazı ölçeklenir. */
  private void draw(Canvas c, float px, float py, float size, float alpha, float turn) {
    if (alpha <= 0 || size <= 0) return;
    float base = 64 * u;
    p.setStyle(Paint.Style.FILL);
    p.setColor(Color.BLACK);
    p.setAlpha((int) (255 * Math.min(1, alpha)));
    p.setTextSize(base);
    c.save();
    c.translate(px, py);
    c.rotate(turn);
    c.scale(size / base, size / base);
    c.drawText(emoji, 0, -(p.ascent() + p.descent()) / 2, p);
    c.restore();
  }

  /** 150'lik halka, .25'ten 2.6 katına büyürken solar. */
  private void ring(Canvas c, float cx, float cy, float delay) {
    float t = (ms - delay) / 550;
    if (t <= 0 || t >= 1) return;
    float e = EASE_OUT.getInterpolation(t), scale = .25f + 2.35f * e;
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(7 * u * scale);
    p.setColor(accent);
    p.setAlpha((int) (230 * (1 - e)));
    c.drawCircle(cx, cy, 71.5f * u * scale, p);
  }

  /** Büyük emoji: yukarıdan iner, oturur, hafif yaylanır. */
  private void hero(Canvas c, float size, float delay) {
    play(c, size * u, (ms - delay) / 1500, EASE_OUT, k(0, x, y, 2.6f, 0, -18), k(.22f, x, y, .82f, 1, 4), k(.36f, x, y, 1.14f, 1, -2),
        k(.48f, x, y, 1, 1, 0), k(.8f, x, y, 1, 1, 0), k(1, x, y - 40 * u, .7f, 0, 0));
  }

  @Override protected void onDraw(Canvas c) {
    float W = getWidth(), H = getHeight();
    if (kind == null) { // çubuktan mesajın köşesine uçuş
      float e = FLY.getInterpolation(Math.min(1, ms / 580)), s0 = grow;
      float[][] f = {k(0, x, y, s0, 1, 0), k(.42f, (x + tx) / 2, (y + ty) / 2 - 40 * u, s0 * .85f, 1, -14), k(.8f, tx, ty, 1.55f, 1, 8), k(1, tx, ty, 1, 1, 0)};
      int i = 1;
      while (i < 3 && f[i][0] < e) i++;
      float q = (e - f[i - 1][0]) / (f[i][0] - f[i - 1][0]);
      float[] a = f[i - 1], b = f[i];
      draw(c, a[1] + (b[1] - a[1]) * q, a[2] + (b[2] - a[2]) * q, 28 * u * (a[3] + (b[3] - a[3]) * q), 1, a[5] + (b[5] - a[5]) * q);
      return;
    }
    switch (kind) {
      case "klasik":
        hero(c, 110, 0);
        ring(c, x, y, 300);
        for (int i = 0; i < 22; i++) {
          float an = (float) (i * Math.PI * 2 / 22), d = (110 + r[i][0] * 90) * u;
          float px = x + (float) Math.cos(an) * d, py = y + (float) Math.sin(an) * d;
          play(c, (40 + r[i][1] * 24) * u, (ms - i * 12) / 1300, OUT, k(0, x, y, .3f, 0, 0),
              k(.45f, px, py, 1.15f, 1, r[i][2] * 40 - 20), k(1, px, py + 110 * u, .8f, 0, r[i][2] * 90 - 45));
        }
        break;
      case "yagmur":
        for (int i = 0; i < 36; i++) {
          float px = (i % 6 + .2f + r[i][2] * .6f) * W / 6;
          play(c, (40 + r[i][1] * 24) * u, (ms - r[i][0] * 650) / (1300 + r[i][1] * 500), RAIN,
              k(0, px, -60 * u, 1, 1, r[i][2] * 40 - 20), k(1, px, H + 60 * u, 1, 1, r[i][0] * 120 - 60));
        }
        break;
      case "fisek": {
        float[][] at = {{x, y - 40 * u}, {W * .25f, H * .3f}, {W * .75f, H * .42f}};
        for (int n = 0; n < 3; n++) {
          float d = n * 320, cx = at[n][0], cy = at[n][1];
          play(c, 52 * u, (ms - d) / 520, OUT, k(0, cx, H + 40 * u, .7f, 1, 0), k(.5f, cx, cy, 1, 1, 0), k(1, cx, cy, 1.8f, 0, 0));
          ring(c, cx, cy, d + 450);
          for (int i = 0; i < 10; i++) {
            float an = (float) (i * Math.PI * 2 / 10), reach = (115 + (i % 2) * 30) * u;
            float px = cx + (float) Math.cos(an) * reach, py = cy + (float) Math.sin(an) * reach;
            play(c, 40 * u, (ms - d - 450) / 1000, OUT, k(0, cx, cy, .2f, 0, 0), k(.5f, px, py, 1.25f, 1, 0), k(1, px, py + 80 * u, .5f, 0, 60));
          }
        }
        break;
      }
      case "balon":
        for (int i = 0; i < 20; i++) {
          float px = (i % 4 + .25f + r[i][2] * .5f) * W / 4, sw = (28 + r[i][1] * 20) * u;
          play(c, (50 + r[i][2] * 34) * u, (ms - r[i][0] * 450) / (1800 + r[i][1] * 500), LINEAR, k(0, px, H + 70 * u, .8f, 1, 0),
              k(.333f, px + sw, H * .66f, 1, 1, 12), k(.667f, px - sw, H * .33f, 1.08f, 1, -12), k(1, px, -80 * u, 1.15f, 1, 8));
        }
        break;
      case "girdap":
        hero(c, 120, 500);
        for (int i = 0; i < 26; i++) {
          float[][] f = new float[11][];
          for (int n = 0; n <= 10; n++) {
            float an = i * .75f + n * .65f, reach = (210 * (1 - n / 10f) + 12) * u;
            f[n] = k(n / 10f, x + (float) Math.cos(an) * reach, y + (float) Math.sin(an) * reach, 1.25f - n * .07f, n == 0 || n == 10 ? 0 : 1, n * 72);
          }
          play(c, 42 * u, (ms - i * 16) / 900, EASE_IN, f);
        }
        break;
      case "kalp": { // emojiler dev bir kalp olur, atar, dağılır
        float form = OUT.getInterpolation(Math.min(1, ms / 550)), leave = Math.max(0, (ms - 1600) / 700);
        float beat = ms > 550 && ms < 1600 ? (float) Math.pow(Math.abs(Math.sin((ms - 550) / 525 * Math.PI)), 3) * .13f : 0;
        float cy = Math.max(170 * u, Math.min(H - 170 * u, y)), cx = W / 2;
        for (int i = 0; i < 26; i++) {
          double t = i * Math.PI * 2 / 26;
          float hx = (float) (16 * Math.pow(Math.sin(t), 3)) * 9.4f * u;
          float hy = (float) -(13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)) * 9.4f * u;
          float grow2 = form * (1 + beat + leave * 1.1f);
          draw(c, x + (cx + hx * grow2 - x) * form, y + (cy + hy * grow2 - y) * form, 32 * u * (1 + beat), 1 - leave, leave * (r[i][0] * 160 - 80));
        }
        draw(c, cx, cy, 110 * u * form * (1 + beat * 2), 1 - leave, 0);
        break;
      }
      case "fiskiye": // basılan yerden fışkırır, yer çekimiyle dökülür
        for (int i = 0; i < 44; i++) {
          float t = (ms - i * 22) / 1200;
          if (t <= 0 || t >= 1) continue;
          float vx = (r[i][0] - .5f) * 340 * u, vy = -(380 + r[i][1] * 300) * u;
          draw(c, x + vx * t, y + vy * t + 760 * u * t * t, (26 + r[i][2] * 24) * u, Math.min(1, (1 - t) * 3), (r[i][0] - .5f) * 540 * t);
        }
        hero(c, 90, 0);
        break;
      case "konfeti": { // renkli kâğıtlar ve emojiler iki alt köşeden fırlar
        int[] colors = {accent, 0xFFFFD166, 0xFF7BDFF2, 0xFFB794F6, 0xFFFF8FAB, 0xFF80ED99};
        for (int i = 0; i < 96; i++) {
          float t = (ms - r[i][2] * 200) / 2000;
          if (t <= 0 || t >= 1) continue;
          boolean left = i % 2 == 0;
          float go = 1 - (float) Math.pow(1 - t, 3);
          float px = (left ? -20 * u : W + 20 * u) + (left ? 1 : -1) * r[i][0] * W * .95f * go;
          float py = H * .88f - (.25f + r[i][1] * .65f) * H * go + H * .75f * t * t;
          if (i % 8 == 0) { draw(c, px, py, 38 * u, 1 - t * t * t, t * 360); continue; }
          p.setStyle(Paint.Style.FILL);
          p.setColor(colors[i % colors.length]);
          p.setAlpha((int) (255 * (1 - t * t * t)));
          c.save();
          c.translate(px, py);
          c.rotate(t * (400 + r[i][0] * 500));
          c.scale(1, (float) Math.abs(Math.cos(t * 14 + i))); // kâğıt dönerken incelir
          c.drawRoundRect(-5 * u, -8 * u, 5 * u, 8 * u, 2 * u, 2 * u, p);
          c.restore();
        }
        hero(c, 110, 100);
        break;
      }
      case "meteor": // üstten kuyruklu emojiler yağıp tek noktaya çarpar
        for (int i = 0; i < 9; i++) {
          float t = (ms - i * 85) / 520;
          if (t <= 0) continue;
          float sx = i % 2 == 0 ? -60 * u : W + 60 * u, sy = r[i][0] * H * .35f - 40 * u;
          if (t < 1) {
            for (int tail = 5; tail >= 0; tail--) {
              float q = EASE_IN.getInterpolation(Math.max(0, t - tail * .055f));
              draw(c, sx + (x - sx) * q, sy + (y - sy) * q, (46 - tail * 5) * u, 1 - tail * .17f, 0);
            }
          } else ring(c, x, y, i * 85 + 520);
        }
        for (int i = 0; i < 16; i++) {
          float an = (float) (i * Math.PI * 2 / 16), d = (90 + r[i][1] * 120) * u;
          play(c, 30 * u, (ms - 1150) / 850, OUT, k(0, x, y, .3f, 1, 0), k(1, x + (float) Math.cos(an) * d, y + (float) Math.sin(an) * d, 1, 0, r[i][2] * 120 - 60));
        }
        hero(c, 150, 640);
        break;
      case "yorunge": { // gezegen gibi iki halkada döner, sonra uzaya savrulur
        float in = OUT.getInterpolation(Math.min(1, ms / 450)), leave = Math.max(0, (ms - 1500) / 600);
        for (int i = 0; i < 24; i++) {
          boolean outer = i >= 12;
          float an = (float) (i % 12 * Math.PI * 2 / 12) + (outer ? -1 : 1) * ms / 260;
          float reach = (outer ? 150 : 95) * u * in * (1 + leave * leave * 2.5f), tilt = outer ? .55f : -.55f;
          float ex = (float) Math.cos(an) * reach, ey = (float) Math.sin(an) * reach * .38f, depth = (float) Math.sin(an);
          draw(c, x + ex * (float) Math.cos(tilt) - ey * (float) Math.sin(tilt), y + ex * (float) Math.sin(tilt) + ey * (float) Math.cos(tilt),
              (30 + 10 * depth) * u, (1 - leave) * (.75f + .25f * depth), 0);
        }
        draw(c, x, y, (100 + 8 * (float) Math.sin(ms / 90)) * u * in, 1 - leave, 0);
        break;
      }
      case "dalga": // merkezden iç içe emoji halkaları yayılır
        for (int ringNo = 0; ringNo < 4; ringNo++) {
          float t = (ms - ringNo * 240) / 1200;
          if (t <= 0 || t >= 1) continue;
          int n = 8 + ringNo * 4;
          float reach = 230 * u * OUT.getInterpolation(t);
          for (int i = 0; i < n; i++) {
            float an = (float) (i * Math.PI * 2 / n) + ringNo * .3f;
            draw(c, x + (float) Math.cos(an) * reach, y + (float) Math.sin(an) * reach, (22 + 20 * t) * u, 1 - t * t, 0);
          }
          ring(c, x, y, ringNo * 240);
        }
        hero(c, 120, 0);
        break;
      default: // güm
        hero(c, 190, 0);
        ring(c, x, y, 300);
        ring(c, x, y, 430);
        for (int i = 0; i < 18; i++) {
          float an = (float) (i * Math.PI * 2 / 18), d = (130 + r[i][0] * 60) * u, cos = (float) Math.cos(an), sin = (float) Math.sin(an);
          play(c, (34 + r[i][1] * 16) * u, (ms - 310) / 1000, OUT, k(0, x, y, .2f, 0, 0), k(.2f, x + cos * d / 2, y + sin * d / 2, 1.2f, 1, 0),
              k(1, x + cos * d, y + sin * d + 40 * u, .8f, 0, r[i][2] * 80 - 40));
        }
    }
  }
}
