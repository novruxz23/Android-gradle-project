package com.fisilti.app2;

import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

/** Yazarken alt çubukta beliren iki canlı düğme: hediye kutusu ve büyük gönder düğmesi. */
final class Dugmecik extends View {
  private final Paint p = new Paint(1);
  private final Path path = new Path();
  private final boolean send;
  private final int accent;
  private final float u;
  private long flown = -10_000;
  private boolean on;

  Dugmecik(MesajActivity a, boolean send) {
    super(a);
    this.send = send;
    accent = a.ui.accent;
    u = a.u;
    setVisibility(INVISIBLE);
    setContentDescription(send ? "Gönder" : "Hediye gönder");
    Ui.press(this);
  }

  /** Zıplayarak gelir, küçülerek gider; uçak uçarken gitmeyi bekler. */
  void show(boolean want) { show(want, null); }

  /** gone: düğme tamamen kaybolunca çalışır (yeniden yazılırsa çalışmaz). */
  void show(boolean want, Runnable gone) {
    if (want == on) return;
    on = want;
    animate().cancel();
    if (want) {
      setVisibility(VISIBLE);
      setScaleX(0); setScaleY(0); setRotation(send ? 0 : 90);
      animate().scaleX(1).scaleY(1).rotation(0).setStartDelay(send ? 0 : 90).setDuration(620).setInterpolator(Ui.spring()).start();
    } else {
      long wait = Math.max(0, 230 - (SystemClock.uptimeMillis() - flown)); // uçak çıksın
      animate().scaleX(0).scaleY(0).rotation(send ? 0 : -60).setStartDelay(wait).setDuration(160)
          .withEndAction(() -> { if (on) return; setVisibility(INVISIBLE); if (gone != null) gone.run(); }).start();
    }
    invalidate();
  }

  /** Gönderirken uçak fırlar. */
  void fly() { flown = SystemClock.uptimeMillis(); invalidate(); }

  private void star(Canvas c, float x, float y, float r) {
    path.rewind();
    path.moveTo(x, y - r);
    path.quadTo(x, y, x + r, y);
    path.quadTo(x, y, x, y + r);
    path.quadTo(x, y, x - r, y);
    path.quadTo(x, y, x, y - r);
    c.drawPath(path, p);
  }

  @Override protected void onDraw(Canvas c) {
    long now = SystemClock.uptimeMillis();
    if (send) {
      pill(c, now);
      if (now - flown < 450) postInvalidateOnAnimation();
      return;
    }
    float cx = getWidth() / 2f, cy = getHeight() / 2f, r = getWidth() * .39f;
    float breath = (now % 1600) / 1600f;
    p.setStyle(Paint.Style.STROKE); // yayılan halka
    p.setStrokeWidth(2 * u);
    p.setColor(Color.WHITE);
    p.setAlpha((int) (170 * (1 - breath)));
    c.drawCircle(cx, cy, r + (getWidth() / 2f - r - u) * breath, p);
    p.setStyle(Paint.Style.FILL);
    p.setAlpha(255);
    p.setColor(Color.BLACK);
    p.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r, 0xFFFFF0B8, 0xFFFFB3D4, Shader.TileMode.CLAMP));
    c.drawCircle(cx, cy, r, p);
    p.setShader(null);
    box(c, cx, cy, r, now);
    if (getVisibility() == VISIBLE) postInvalidateDelayed(30);
  }

  /** Instagram'ın düğmesi: düz renkli hap, içinde yuvarlak köşeli, yarıklı dolu uçak. */
  private void pill(Canvas c, long now) {
    float cx = getWidth() / 2f, cy = getHeight() / 2f, w = 24 * u, h = 16.5f * u;
    path.rewind();
    path.addRoundRect(cx - w, cy - h, cx + w, cy + h, h, h, Path.Direction.CW);
    p.setStyle(Paint.Style.FILL);
    p.setColor(accent);
    c.drawPath(path, p);
    float t = (now - flown) / 420f, dx = 0, dy = 0;
    if (t < .5f) { float q = t * 2; dx = q * q * 1.6f * w; dy = -q * q * 2 * h; } // uçup gider
    else if (t < 1) { float q = 1 - (t - .5f) * 2; dx = -q * q * 1.6f * w; dy = q * q * 2 * h; } // soldan döner
    c.save();
    c.clipPath(path);
    c.translate(cx + dx, cy + dy);
    float k = 2 * h / 792f; // ölçüler örnek görselden
    c.scale(k, k);
    c.translate(-602, -436);
    path.rewind();
    path.moveTo(460, 248);
    path.lineTo(752, 248);
    path.cubicTo(785, 248, 808, 275, 808, 308);
    path.cubicTo(808, 323, 804, 337, 797, 349);
    path.lineTo(647, 597);
    path.cubicTo(634, 618, 617, 626, 595, 626);
    path.cubicTo(565, 626, 541, 606, 534, 573);
    path.lineTo(513, 468);
    path.lineTo(677, 373);
    path.cubicTo(690, 365, 690, 350, 683, 343);
    path.cubicTo(677, 336, 665, 336, 655, 342);
    path.lineTo(495, 433);
    path.lineTo(422, 359);
    path.cubicTo(408, 344, 400, 329, 400, 311);
    path.cubicTo(400, 276, 426, 248, 460, 248);
    path.close();
    p.setColor(Color.WHITE);
    c.drawPath(path, p);
    c.restore();
  }

  /** Kurdeleli kutu; arada bir kapağı zıplar ve parıltı saçar. */
  private void box(Canvas c, float cx, float cy, float r, long now) {
    float k = r / 22f, beat = (now % 2200) / 2200f;
    float hop = beat < .3f ? (float) Math.sin(beat / .3f * Math.PI) : 0;
    float wiggle = beat < .3f ? (float) Math.sin(beat / .3f * Math.PI * 4) * 7 : 0;
    c.save();
    c.translate(cx, cy + k);
    c.scale(k, k);
    c.rotate(wiggle);
    p.setColor(0xFFF25C9A);
    c.drawRoundRect(-11, -1, 11, 13, 3, 3, p);
    p.setColor(0xFFFFE066);
    c.drawRect(-2.5f, -1, 2.5f, 13, p);
    c.translate(0, -5 * hop);
    c.rotate(-8 * hop);
    p.setColor(0xFFFF7FB4);
    c.drawRoundRect(-13, -7, 13, 0, 2.5f, 2.5f, p);
    p.setColor(0xFFFFE066);
    c.drawRect(-2.5f, -7, 2.5f, 0, p);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(2.6f);
    path.rewind();
    path.moveTo(0, -8); path.cubicTo(-12, -19, -15, -6, 0, -8); path.cubicTo(15, -6, 12, -19, 0, -8);
    c.drawPath(path, p);
    p.setStyle(Paint.Style.FILL);
    c.restore();
    if (hop > 0) {
      p.setColor(Color.WHITE);
      p.setAlpha((int) (255 * hop));
      star(c, cx - r * .75f, cy - r * (.35f + beat), 4 * u * hop);
      star(c, cx + r * .7f, cy - r * (.2f + beat * 1.3f), 5 * u * hop);
      star(c, cx + r * .15f, cy - r * (.7f + beat), 3 * u * hop);
      p.setAlpha(255);
    }
  }
}
