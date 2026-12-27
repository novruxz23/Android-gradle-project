package com.fisilti.app2;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.view.View;
import android.view.animation.LinearInterpolator;
import java.util.Random;

/** Tepki animasyonları (A3A'daki gibi): basılı tutunca büyük emoji + halkalar + saçılan emojiler; çift dokunuşta uçan emoji. */
final class Patlama extends View {
  private final Paint p = new Paint(1);
  private final String emoji;
  private final float u, x, y, tx, ty;
  private final boolean big;
  private final float[] angle = new float[18], reach = new float[18], size = new float[18], spin = new float[18];
  private float ms;

  private Patlama(MesajActivity a, String emoji, boolean big, float x, float y, float tx, float ty) {
    super(a);
    this.emoji = emoji;
    this.big = big;
    u = a.u;
    this.x = x; this.y = y; this.tx = tx; this.ty = ty;
    p.setTextAlign(Paint.Align.CENTER);
    setElevation(60 * u);
    Random r = new Random();
    for (int i = 0; i < angle.length; i++) {
      angle[i] = (float) (i * Math.PI * 2 / angle.length);
      reach[i] = (125 + r.nextInt(65)) * u;
      size[i] = (26 + r.nextInt(18)) * u;
      spin[i] = r.nextInt(80) - 40;
    }
  }

  /** Büyük patlama; x ve y kök görünüme göredir. */
  static void burst(MesajActivity a, float x, float y, String emoji) {
    float w = a.root.getWidth(), h = a.root.getHeight(), m = 95 * a.u;
    float cx = Math.max(m, Math.min(w - m, x)), cy = Math.max(m * 1.4f, Math.min(h - m * 1.4f, y));
    new Patlama(a, emoji, true, cx, cy, cx, cy).run(1600, null);
  }

  /** Dokunulan yerde belirip mesajın altındaki yerine uçar. */
  static void fly(MesajActivity a, String emoji, float x, float y, float tx, float ty, Runnable landed) {
    new Patlama(a, emoji, false, x, y, tx, ty).run(720, landed);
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

  private void draw(Canvas c, float px, float py, float textSize, float alpha, float turn) {
    if (alpha <= 0 || textSize <= 0) return;
    p.setStyle(Paint.Style.FILL);
    p.setColor(Color.BLACK);
    p.setAlpha((int) (255 * Math.min(1, alpha)));
    p.setTextSize(textSize);
    c.save();
    c.rotate(turn, px, py);
    c.drawText(emoji, px, py - (p.ascent() + p.descent()) / 2, p);
    c.restore();
  }

  @Override protected void onDraw(Canvas c) {
    if (!big) {
      if (ms < 300) {
        float t = ms / 300, s = out(t) + (float) Math.sin(t * Math.PI) * .35f;
        draw(c, x, y - 18 * u * out(t), 58 * u * s, 1, -14 * (1 - t));
      } else {
        float t = out((ms - 300) / 420);
        float px = x + (tx - x) * t, py = y - 18 * u + (ty - (y - 18 * u)) * t - (float) Math.sin(t * Math.PI) * 40 * u;
        draw(c, px, py, (58 - 45 * t) * u, 1, 0);
      }
      return;
    }
    // saçılanlar
    float q = (ms - 310) / 1000;
    if (q > 0 && q < 1)
      for (int i = 0; i < angle.length; i++) {
        float d = reach[i] * out(q);
        draw(c, x + (float) Math.cos(angle[i]) * d, y + (float) Math.sin(angle[i]) * d + 40 * u * q * q,
            size[i] * Math.min(1, .2f + q * 5), 1 - Math.max(0, (q - .55f) / .45f), spin[i] * q);
      }
    // iki halka
    for (int start : new int[]{300, 430}) {
      float t = (ms - start) / 550;
      if (t <= 0 || t >= 1) continue;
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(7 * u * (1 - t) + u);
      p.setColor(Color.WHITE);
      p.setAlpha((int) (220 * (1 - t)));
      c.drawCircle(x, y, (20 + 110 * out(t)) * u, p);
    }
    // büyük emoji: büyükten gelip oturur, yaylanır, yukarı süzülüp kaybolur
    float t = ms / 1500, s, a = 1, lift = 0, turn = 0;
    if (t < .22f) { float k = t / .22f; s = 2.6f - 1.78f * k * k; a = k; turn = -18 + 22 * k; }
    else if (t < .36f) { float k = (t - .22f) / .14f; s = .82f + .32f * out(k); turn = 4 - 6 * k; }
    else if (t < .48f) { float k = (t - .36f) / .12f; s = 1.14f - .14f * k; turn = -2 + 2 * k; }
    else if (t < .8f) s = 1;
    else { float k = Math.min(1, (t - .8f) / .2f); s = 1 - .3f * k; a = 1 - k; lift = 40 * u * k; }
    draw(c, x, y - lift, 130 * u * s, a, turn);
  }
}
