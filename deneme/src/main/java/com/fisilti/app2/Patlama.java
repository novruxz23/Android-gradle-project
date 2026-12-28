package com.fisilti.app2;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.view.animation.LinearInterpolator;
import java.util.Random;

/** Tepki animasyonları, web'deki altı patlama çeşidi ve mesaja uçan emoji. */
final class Patlama extends View {
  static final String[][] FX = {{"gum", "💥", "Güm"}, {"klasik", "✨", "Patlama"}, {"yagmur", "🌧", "Yağmur"},
      {"fisek", "🎆", "Havai fişek"}, {"balon", "🎈", "Balon"}, {"girdap", "🌀", "Girdap"}};

  private final Paint p = new Paint(1);
  private final String emoji, kind;
  private final float u, x, y, tx, ty, grow;
  private final float[][] r = new float[40][3];
  private float ms;

  private Patlama(MesajActivity a, String emoji, String kind, float x, float y, float tx, float ty, float grow) {
    super(a);
    this.emoji = emoji;
    this.kind = kind;
    u = a.u;
    this.x = x; this.y = y; this.tx = tx; this.ty = ty;
    this.grow = grow;
    p.setTextAlign(Paint.Align.CENTER);
    setElevation(60 * u);
    Random random = new Random();
    for (float[] one : r) for (int i = 0; i < 3; i++) one[i] = random.nextFloat();
  }

  static String chosen(Context c) { return c.getSharedPreferences("mesaj", 0).getString("boom", "gum"); }

  /** Seçili patlama; x ve y kök görünüme göredir. */
  static void burst(MesajActivity a, float x, float y, String emoji) {
    String kind = chosen(a);
    float w = a.root.getWidth(), h = a.root.getHeight();
    float cx = Math.max(90 * a.u, Math.min(w - 90 * a.u, x)), cy = Math.max(130 * a.u, Math.min(h - 130 * a.u, y));
    int length = kind.equals("yagmur") ? 2500 : kind.equals("balon") ? 2800 : kind.equals("fisek") ? 2300 : 1900;
    new Patlama(a, emoji, kind, cx, cy, cx, cy, 1).run(length, null);
    a.root.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
  }

  /** Emoji dokunulan yerde büyür ve mesajın altındaki yerine uçar. strong: basılı tutunca daha büyük. */
  static void fly(MesajActivity a, String emoji, float x, float y, float tx, float ty, boolean strong, Runnable landed) {
    new Patlama(a, emoji, null, x, y, tx, ty, strong ? 1.45f : 1).run(720, landed);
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

  private static float out(float t) { t = Math.max(0, Math.min(1, t)); return 1 - (1 - t) * (1 - t) * (1 - t); }

  private static float mix(float a, float b, float t) { return a + (b - a) * t; }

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

  private void ring(Canvas c, float cx, float cy, float t) {
    if (t <= 0 || t >= 1) return;
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(7 * u * (1 - t) + u);
    p.setColor(Color.WHITE);
    p.setAlpha((int) (220 * (1 - t)));
    c.drawCircle(cx, cy, (10 + 75 * out(t)) * u, p);
  }

  /** Büyük emoji: yukarıdan iner, oturur, hafif yaylanır, süzülüp kaybolur. */
  private void hero(Canvas c, float size, float delay) {
    float t = (ms - delay) / 1500, s, a = 1, lift = 0, turn = 0;
    if (t <= 0 || t >= 1) return;
    if (t < .22f) { float k = t / .22f; s = 2.6f - 1.78f * k * k; a = k; turn = -18 + 22 * k; }
    else if (t < .36f) { float k = (t - .22f) / .14f; s = .82f + .32f * out(k); turn = 4 - 6 * k; }
    else if (t < .48f) { float k = (t - .36f) / .12f; s = 1.14f - .14f * k; turn = -2 + 2 * k; }
    else if (t < .8f) s = 1;
    else { float k = (t - .8f) / .2f; s = 1 - .3f * k; a = 1 - k; lift = 40 * u * k; }
    draw(c, x, y - lift, size * u * s, a, turn);
  }

  @Override protected void onDraw(Canvas c) {
    float W = getWidth(), H = getHeight();
    if (kind == null) { // uçuş
      if (ms < 300) {
        float t = ms / 300, s = out(t) + (float) Math.sin(t * Math.PI) * .35f;
        draw(c, x, y - 18 * u * out(t), 58 * u * grow * s, 1, -14 * (1 - t));
      } else {
        float t = out((ms - 300) / 420);
        float py = mix(y - 18 * u, ty, t) - (float) Math.sin(t * Math.PI) * 40 * u;
        draw(c, mix(x, tx, t), py, mix(58 * grow, 13, t) * u, 1, 0);
      }
      return;
    }
    switch (kind) {
      case "klasik":
        for (int i = 0; i < 22; i++) {
          float t = (ms - i * 12) / 1300;
          if (t <= 0 || t >= 1) continue;
          float an = (float) (i * Math.PI * 2 / 22), reach = (110 + r[i][0] * 90) * u;
          float go = out(t / .45f), fall = Math.max(0, (t - .45f) / .55f);
          draw(c, x + (float) Math.cos(an) * reach * go, y + (float) Math.sin(an) * reach * go + 110 * u * fall * fall,
              (40 + r[i][1] * 24) * u * Math.min(1, .3f + t * 3), 1 - fall, (r[i][2] * 90 - 45) * t);
        }
        ring(c, x, y, (ms - 300) / 550);
        hero(c, 110, 0);
        break;
      case "yagmur":
        for (int i = 0; i < 36; i++) {
          float t = (ms - r[i][0] * 650) / (1300 + r[i][1] * 500);
          if (t <= 0 || t >= 1) continue;
          draw(c, (i % 6 + .2f + r[i][2] * .6f) * W / 6, mix(-60 * u, H + 60 * u, t * t * .6f + t * .4f),
              (40 + r[i][1] * 24) * u, 1, (r[i][2] * 120 - 60) * t);
        }
        break;
      case "fisek": {
        float[][] at = {{x, y - 40 * u}, {W * .25f, H * .3f}, {W * .75f, H * .42f}};
        for (int k = 0; k < 3; k++) {
          float d = k * 320, up = (ms - d) / 450, boom = (ms - d - 450) / 1000, cx = at[k][0], cy = at[k][1];
          if (up > 0 && up < 1) draw(c, cx, mix(H + 40 * u, cy, out(up)), 52 * u, 1, 0);
          if (boom <= 0 || boom >= 1) continue;
          ring(c, cx, cy, boom / .55f);
          for (int i = 0; i < 10; i++) {
            float an = (float) (i * Math.PI * 2 / 10), reach = (115 + (i % 2) * 30) * u * out(boom / .5f);
            float fall = Math.max(0, (boom - .5f) * 2);
            draw(c, cx + (float) Math.cos(an) * reach, cy + (float) Math.sin(an) * reach + 80 * u * fall,
                40 * u * Math.min(1, .2f + boom * 4), 1 - fall, 60 * fall);
          }
        }
        break;
      }
      case "balon":
        for (int i = 0; i < 20; i++) {
          float t = (ms - r[i][0] * 450) / (1800 + r[i][1] * 500);
          if (t <= 0 || t >= 1) continue;
          float px = (i % 4 + .25f + r[i][2] * .5f) * W / 4, sway = (float) Math.sin(t * Math.PI * 3) * (28 + r[i][1] * 20) * u;
          draw(c, px + sway, mix(H + 70 * u, -80 * u, t), (50 + r[i][2] * 34) * u, 1, (float) Math.sin(t * Math.PI * 3) * 12);
        }
        break;
      case "girdap":
        for (int i = 0; i < 26; i++) {
          float t = (ms - i * 16) / 900;
          if (t <= 0 || t >= 1) continue;
          float in = t * t, an = i * .75f + in * 6.5f, reach = (210 * (1 - in) + 12) * u;
          draw(c, x + (float) Math.cos(an) * reach, y + (float) Math.sin(an) * reach, 42 * u * (1.25f - in * .7f),
              Math.min(1, Math.min(t * 8, (1 - t) * 8)), in * 720);
        }
        hero(c, 120, 500);
        break;
      default: { // güm
        float q = (ms - 310) / 1000;
        if (q > 0 && q < 1)
          for (int i = 0; i < 18; i++) {
            float an = (float) (i * Math.PI * 2 / 18), d = (130 + r[i][0] * 60) * u * out(q);
            draw(c, x + (float) Math.cos(an) * d, y + (float) Math.sin(an) * d + 40 * u * q * q,
                (34 + r[i][1] * 16) * u * Math.min(1, .2f + q * 5), 1 - Math.max(0, (q - .55f) / .45f), (r[i][2] * 80 - 40) * q);
          }
        ring(c, x, y, (ms - 300) / 550);
        ring(c, x, y, (ms - 430) / 550);
        hero(c, 190, 0);
      }
    }
  }
}
