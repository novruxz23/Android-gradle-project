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
  void show(boolean want) {
    if (want == on) return;
    on = want;
    animate().cancel();
    if (want) {
      setVisibility(VISIBLE);
      setScaleX(0); setScaleY(0); setRotation(send ? -120 : 90);
      animate().scaleX(1).scaleY(1).rotation(0).setStartDelay(send ? 0 : 90).setDuration(620).setInterpolator(Ui.spring()).start();
    } else {
      long wait = Math.max(0, 420 - (SystemClock.uptimeMillis() - flown));
      animate().scaleX(0).scaleY(0).rotation(send ? 60 : -60).setStartDelay(wait).setDuration(220)
          .withEndAction(() -> { if (!on) setVisibility(INVISIBLE); }).start();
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
    float cx = getWidth() / 2f, cy = getHeight() / 2f, r = getWidth() * (send ? .37f : .39f);
    float breath = (now % 1600) / 1600f;
    p.setStyle(Paint.Style.STROKE); // yayılan halka
    p.setStrokeWidth(2 * u);
    p.setColor(Color.WHITE);
    p.setAlpha((int) (170 * (1 - breath)));
    c.drawCircle(cx, cy, r + (getWidth() / 2f - r - u) * breath, p);
    p.setStyle(Paint.Style.FILL);
    p.setAlpha(255);
    p.setColor(Color.BLACK);
    p.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r,
        send ? Ui.mix(accent, Color.WHITE, .3f) : 0xFFFFF0B8, send ? Ui.mix(accent, Color.BLACK, .08f) : 0xFFFFB3D4, Shader.TileMode.CLAMP));
    c.drawCircle(cx, cy, r, p);
    p.setShader(null);
    if (send) { // ince cam kenar
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(1.4f * u);
      p.setColor(0x8CFFFFFF);
      c.drawCircle(cx, cy, r - .7f * u, p);
      p.setStyle(Paint.Style.FILL);
    }
    if (send) plane(c, cx, cy, r, now);
    else box(c, cx, cy, r, now);
    if (getVisibility() == VISIBLE) postInvalidateDelayed(30);
  }

  private void plane(Canvas c, float cx, float cy, float r, long now) {
    float t = (now - flown) / 420f, k = r / 17f;
    c.save();
    path.rewind();
    path.addCircle(cx, cy, r, Path.Direction.CW);
    c.clipPath(path);
    float dx = 0, dy = 0;
    if (t < .5f) { float q = t * 2; dx = q * q * 2 * r; dy = -q * q * 2 * r; } // uçup gider
    else if (t < 1) { float q = 1 - (t - .5f) * 2; dx = -q * q * 2 * r; dy = q * q * 2 * r; } // alttan döner
    c.translate(cx + dx, cy + dy);
    c.scale(k, k);
    c.translate(-12.6f, -11.4f); // ucu yukarı bakan uçağı görsel olarak ortala
    path.rewind();
    path.moveTo(21, 3); path.lineTo(14.5f, 21); path.lineTo(11, 13); path.lineTo(3, 9.5f); path.close();
    p.setColor(Color.WHITE);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeWidth(2.4f);
    p.setStyle(Paint.Style.FILL_AND_STROKE);
    c.drawPath(path, p);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(1.7f);
    p.setColor(Ui.mix(accent, Color.WHITE, .1f));
    c.drawLine(11, 13, 17, 7, p);
    p.setStyle(Paint.Style.FILL);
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
