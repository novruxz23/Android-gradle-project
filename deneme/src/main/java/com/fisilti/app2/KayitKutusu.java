package com.fisilti.app2;

import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.util.List;

/** Sade kayıt çubuğu: sil, süre, akan ses dalgası, duraklat, gönder. */
final class KayitKutusu extends View {
  private final MesajActivity a;
  private final float u;
  private final Paint p = new Paint(1);
  private final RectF r = new RectF();
  private float live, lid;
  private boolean onBin;
  long sampleAt;
  private long binning; // silme animasyonunun başlangıcı
  private float level;
  private Kayit binned;

  KayitKutusu(MesajActivity a) {
    super(a);
    this.a = a;
    u = a.u;
    setContentDescription("Ses kaydı: sil, duraklat, gönder");
  }

  private void round(Canvas c, float l, float t, float right, float b, float radius) {
    r.set(l * u, t * u, right * u, b * u);
    c.drawRoundRect(r, radius * u, radius * u, p);
  }

  /** Dolgun çöp kutusu; dokununca kapağı açılır. */
  private void bin(Canvas c, float x, float y, int color) {
    lid += ((onBin ? 1 : 0) - lid) * .3f;
    float open = lid, shake = 0, grow = 1;
    if (binning > 0) {
      float t = SystemClock.uptimeMillis() - binning;
      open = Math.min(1, t / 150) - Math.max(0, Math.min(1, (t - 560) / 90));
      open *= 1.5f;
      if (t > 620) shake = (float) Math.sin((t - 620) / 28.0) * Math.max(0, 1 - (t - 620) / 220) * 14;
      grow = 1 + .35f * Math.min(1, t / 150) - .35f * Math.max(0, Math.min(1, (t - 700) / 150));
    }
    c.save();
    c.translate(x * u, y * u);
    c.scale(grow, grow);
    c.rotate(shake);
    p.setStyle(Paint.Style.FILL);
    p.setColor(color);
    r.set(-7.5f * u, -4.5f * u, 7.5f * u, 11 * u);
    float[] corners = {1 * u, 1 * u, 1 * u, 1 * u, 4.5f * u, 4.5f * u, 4.5f * u, 4.5f * u};
    Path body = new Path();
    body.addRoundRect(r, corners, Path.Direction.CW);
    c.drawPath(body, p);
    p.setColor(0xE6FFFFFF);
    for (int i = -1; i <= 1; i++) {
      r.set((i * 4.2f - .9f) * u, -1 * u, (i * 4.2f + .9f) * u, 7.5f * u);
      c.drawRoundRect(r, u, u, p);
    }
    c.rotate(-24 * open, -9 * u, -7 * u);
    c.translate(0, -2 * open * u);
    p.setColor(color);
    r.set(-10 * u, -8.5f * u, 10 * u, -6 * u);
    c.drawRoundRect(r, 1.3f * u, 1.3f * u, p);
    r.set(-3.8f * u, -11.5f * u, 3.8f * u, -8 * u);
    c.drawRoundRect(r, 1.6f * u, 1.6f * u, p);
    c.restore();
  }

  @Override protected void onDraw(Canvas c) {
    Kayit kayit = a.kayit;
    if (kayit == null) return;
    if (binning > 0 && binned != kayit) binning = 0;
    float w = getWidth() / u;
    int surf = a.ui.surf, accent = a.ui.accent;
    boolean dark = Color.luminance(surf) < .2f;
    int ink = dark ? Color.WHITE : Ui.mix(accent, Color.BLACK, .35f);
    long now = SystemClock.uptimeMillis();
    live += (kayit.level() - live) * .4f;

    p.setStyle(Paint.Style.FILL);
    p.setColor(dark ? Ui.mix(surf, Color.WHITE, .08f) : 0xF7FFFFFF);
    round(c, 10, 10, w - 10, 70, 30);

    bin(c, 40, 40, accent);
    if (binning > 0) {
      gather(c, w, accent, ink);
      return;
    }

    p.setStyle(Paint.Style.FILL);
    p.setColor(0xFFFF3B5C);
    p.setAlpha(kayit.paused() ? 255 : (int) (150 + 105 * Math.sin(now / 220.0)));
    c.drawCircle(68 * u, 40 * u, 4 * u, p);
    p.setColor(ink);
    p.setTypeface(a.ui.bold);
    p.setTextSize(14.5f * u);
    c.drawText(MesajActivity.length(kayit.millis()), 77 * u, 45 * u, p);

    float left = 118, right = w - 114;
    if (kayit.silent() && !kayit.paused()) {
      p.setTypeface(a.ui.semi);
      p.setTextSize(11.5f * u);
      p.setTextAlign(Paint.Align.CENTER);
      c.drawText("Mikrofondan ses gelmiyor", (left + right) / 2 * u, 44 * u, p);
      p.setTextAlign(Paint.Align.LEFT);
    } else { // en yeni çubuk sağda, akarak sola gider
      List<Integer> amps = a.amps;
      float step = 5.2f;
      int count = (int) ((right - left) / step);
      float slide = kayit.paused() ? 0 : Math.min(1, (now - sampleAt) / 70f);
      c.save();
      c.clipRect(left * u, 14 * u, right * u, 66 * u);
      for (int i = 0; i <= count; i++) {
        int at = amps.size() - 1 - i;
        float v = i == 0 ? live : at >= 0 ? amps.get(at) / 99f : 0;
        float h = 3.2f + v * 34, x = right - step * (i + slide);
        p.setColor(accent);
        p.setAlpha(i > count - 6 ? Math.max(30, (count - i) * 40) : at >= 0 || i == 0 ? 255 : 70);
        round(c, x, 40 - h / 2, x + 3, 40 + h / 2, 1.5f);
      }
      c.restore();
    }

    // duraklat / devam
    p.setStyle(Paint.Style.FILL);
    p.setColor(accent);
    float x = w - 91;
    if (kayit.paused()) {
      Path play = new Path();
      play.moveTo((x - 5) * u, 31 * u);
      play.lineTo((x + 9) * u, 40 * u);
      play.lineTo((x - 5) * u, 49 * u);
      play.close();
      c.drawPath(play, p);
    } else {
      round(c, x - 6.5f, 32, x - 2, 48, 2);
      round(c, x + 2, 32, x + 6.5f, 48, 2);
    }
    // gönder
    float sx = w - 40;
    p.setColor(Color.BLACK);
    p.setShader(new LinearGradient(0, 17 * u, 0, 63 * u, Ui.mix(accent, Color.WHITE, .3f), accent, Shader.TileMode.CLAMP));
    c.drawCircle(sx * u, 40 * u, 23 * u, p);
    p.setShader(null);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(3 * u);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setColor(Color.WHITE);
    Path up = new Path();
    up.moveTo(sx * u, 50 * u);
    up.lineTo(sx * u, 31 * u);
    up.moveTo((sx - 8) * u, 38.5f * u);
    up.lineTo(sx * u, 30.5f * u);
    up.lineTo((sx + 8) * u, 38.5f * u);
    c.drawPath(up, p);
    p.setStrokeCap(Paint.Cap.BUTT);

    postInvalidateOnAnimation();
  }

  /** Ses dalgaları ve süre sırayla kavis çizip kutuya atlar. */
  private void gather(Canvas c, float w, int accent, int ink) {
    float t = SystemClock.uptimeMillis() - binning;
    List<Integer> amps = a.amps;
    float left = 118, right = w - 114, step = 5.2f;
    int count = (int) ((right - left) / step);
    p.setStyle(Paint.Style.FILL);
    for (int i = count; i >= 0; i--) {
      int at = amps.size() - 1 - i;
      float v = i == 0 ? level : at >= 0 ? amps.get(at) / 99f : 0;
      float q = Math.max(0, Math.min(1, (t - 40 - (count - i) * 5) / 330));
      if (q >= 1) continue;
      float e = q * q;
      float x = right - step * i, h = (3.2f + v * 34) * (1 - .85f * q);
      float px = x + (40 - x) * e, py = 40 - (float) Math.sin(q * Math.PI) * (26 + (i % 4) * 5) + e * -4;
      p.setColor(accent);
      round(c, px, py - h / 2, px + 3 + q * 2, py + h / 2, 2.5f);
    }
    float q = Math.max(0, Math.min(1, (t - 180) / 340));
    if (q < 1) {
      c.save();
      float x = 77 + (30 - 77) * q * q, y = 45 - (float) Math.sin(q * Math.PI) * 30;
      c.scale(1 - .8f * q, 1 - .8f * q, x * u, y * u);
      c.rotate(-220 * q, x * u, y * u);
      p.setTypeface(a.ui.bold);
      p.setTextSize(14.5f * u);
      p.setColor(ink);
      c.drawText(MesajActivity.length(a.kayit.millis()), x * u, y * u, p);
      c.restore();
    }
    p.setColor(accent);
    p.setAlpha((int) (255 * Math.max(0, 1 - t / 200)));
    c.drawCircle((w - 40) * u, 40 * u, 23 * u * Math.max(0, 1 - t / 260), p);
    if (t > 620 && t < 880) {
      float k = (t - 620) / 260;
      for (int i = 0; i < 7; i++) {
        double an = Math.PI + i * Math.PI / 6;
        p.setColor(accent);
        p.setAlpha((int) (255 * (1 - k)));
        c.drawCircle((40 + (float) Math.cos(an) * (12 + 18 * k)) * u, (32 + (float) Math.sin(an) * (12 + 18 * k)) * u, (3 - 2 * k) * u, p);
      }
    }
    if (t < 900) postInvalidateOnAnimation();
    else {
      binning = 0;
      a.finishRecord(false);
    }
  }

  @Override public boolean onTouchEvent(MotionEvent e) {
    if (binning > 0 && binned == a.kayit) return true;
    float x = e.getX() / u, w = getWidth() / u;
    int act = e.getActionMasked();
    onBin = x < 62 && (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_MOVE);
    if (act != MotionEvent.ACTION_UP || a.kayit == null) return true;
    if (x < 62) {
      level = live;
      a.kayit.pause(true);
      binned = a.kayit;
      binning = SystemClock.uptimeMillis();
      a.buzz();
      invalidate();
    }
    else if (x > w - 66) a.finishRecord(true);
    else if (x > w - 116) { a.kayit.pause(!a.kayit.paused()); invalidate(); }
    return true;
  }
}
