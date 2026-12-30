package com.fisilti.app2;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;
import java.util.Random;

/** Geri alınan mesaj buruşup top olur, kavis çizerek çöp kutusuna gider; kapak kapanır. */
final class Cop extends View {
  private static final int N = 10;
  private final MesajActivity a;
  private final Bitmap shot;
  private final float left, top, u;
  private final long start = SystemClock.uptimeMillis();
  private final Paint p = new Paint(3);
  private final RectF r = new RectF();
  private final float[] mesh = new float[(N + 1) * (N + 1) * 2], wrinkle = new float[(N + 1) * (N + 1)];
  private boolean thud, gone;

  private Cop(MesajActivity a, Bitmap shot, float left, float top) {
    super(a);
    this.a = a;
    this.shot = shot;
    this.left = left;
    this.top = top;
    u = a.u;
    Random random = new Random();
    for (int i = 0; i < wrinkle.length; i++) wrinkle[i] = random.nextFloat() * 2 - 1;
  }

  /** v silinmeden önce çağrılır. */
  static void take(MesajActivity a, View v) {
    if (v == null || v.getWidth() == 0 || v.getHeight() == 0 || v.getVisibility() != VISIBLE) return;
    Bitmap b;
    try {
      b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
      v.draw(new Canvas(b));
    } catch (RuntimeException | OutOfMemoryError e) { return; }
    float[] at = a.inRoot(v, 0, 0);
    Cop c = new Cop(a, b, at[0], at[1]);
    c.setElevation(a.px(50));
    c.setOutlineProvider(null);
    a.root.addView(c, -1, -1);
  }

  private static float ease(float q) { q = Math.max(0, Math.min(1, q)); return q * q * (3 - 2 * q); }

  @Override protected void onDraw(Canvas c) {
    if (gone) return;
    float t = SystemClock.uptimeMillis() - start;
    float w = shot.getWidth(), h = shot.getHeight();
    float bx = getWidth() / 2f, by = getHeight() - 150 * u;
    float rise = ease(t / 280), sink = ease((t - 1100) / 260);
    float binY = by + (1 - rise) * 190 * u + sink * 210 * u;

    // buruşma
    float crumple = ease(t / 330), ball = 30 * u;
    float fly = ease((t - 330) / 450), into = ease((t - 700) / 130);
    float sx = left + w / 2, sy = top + h / 2;
    float mx = (sx + bx) / 2, my = Math.min(sy, binY) - 130 * u;
    float x = (1 - fly) * (1 - fly) * sx + 2 * (1 - fly) * fly * mx + fly * fly * bx;
    float y = (1 - fly) * (1 - fly) * sy + 2 * (1 - fly) * fly * my + fly * fly * (binY - 30 * u);
    y += into * 46 * u;

    float wobble = 0;
    if (t > 800) wobble = (float) (Math.sin((t - 800) / 32.0) * Math.max(0, 1 - (t - 800) / 300f)) * 9;
    float open = ease((t - 380) / 200) - ease((t - 830) / 90);

    bin(c, bx, binY, open, wobble, 1 - sink);

    if (into < 1) {
      int k = 0;
      for (int j = 0; j <= N; j++)
        for (int i = 0; i <= N; i++, k++) {
          float fx = (i / (float) N - .5f) * w, fy = (j / (float) N - .5f) * h;
          float nx = i / (float) N * 2 - 1, ny = j / (float) N * 2 - 1;
          // kareyi daireye eşle, kenarları kırışık olsun
          float cx = nx * (float) Math.sqrt(1 - ny * ny / 2), cy = ny * (float) Math.sqrt(1 - nx * nx / 2);
          float rr = ball * (1 + wrinkle[k] * .38f);
          float tx = cx * rr + wrinkle[(k + 7) % wrinkle.length] * 7 * u, ty = cy * rr + wrinkle[(k + 13) % wrinkle.length] * 7 * u;
          mesh[k * 2] = fx + (tx - fx) * crumple;
          mesh[k * 2 + 1] = fy + (ty - fy) * crumple;
        }
      c.save();
      c.translate(x, y);
      c.rotate(fly * 540);
      float s = 1 - into * .7f;
      c.scale(s, s);
      p.setAlpha(255);
      c.drawBitmapMesh(shot, N, N, mesh, 0, null, 0, p);
      c.restore();
      if (into > 0) bin(c, bx, binY, open, wobble, 1 - sink); // topun önünde kalsın
    }

    if (t > 830) {
      if (!thud) { thud = true; a.buzz(); }
      float q = (t - 830) / 420f;
      if (q < 1) {
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 12; i++) {
          double an = Math.PI + i * Math.PI / 11;
          float d = (24 + 46 * ease(q) + (i % 3) * 6) * u;
          p.setColor(Ui.alpha(i % 2 == 0 ? a.ui.accent : 0xFFFFD1E8, 1 - q));
          c.drawCircle(bx + (float) Math.cos(an) * d, binY - 30 * u + (float) Math.sin(an) * d * .8f, (4.5f - 3 * q) * u, p);
        }
      }
    }

    if (t < 1400) postInvalidateOnAnimation();
    else {
      gone = true;
      post(() -> a.root.removeView(this));
    }
  }

  private void bin(Canvas c, float x, float y, float open, float wobble, float alpha) {
    c.save();
    c.translate(x, y);
    c.rotate(wobble);
    p.setStyle(Paint.Style.FILL);
    p.setColor(Ui.alpha(0xFFFFFFFF, .96f * alpha));
    c.drawCircle(0, 0, 44 * u, p);
    p.setColor(Ui.alpha(a.ui.accent, alpha));
    Path body = new Path();
    r.set(-17 * u, -11 * u, 17 * u, 24 * u);
    float[] corners = {2 * u, 2 * u, 2 * u, 2 * u, 10 * u, 10 * u, 10 * u, 10 * u};
    body.addRoundRect(r, corners, Path.Direction.CW);
    c.drawPath(body, p);
    p.setColor(Ui.alpha(0xFFFFFFFF, .9f * alpha));
    for (int i = -1; i <= 1; i++) {
      r.set((i * 9.5f - 2) * u, -3 * u, (i * 9.5f + 2) * u, 16 * u);
      c.drawRoundRect(r, 2 * u, 2 * u, p);
    }
    c.rotate(-62 * open, -22 * u, -17 * u);
    c.translate(0, -5 * open * u);
    p.setColor(Ui.alpha(a.ui.accent, alpha));
    r.set(-22 * u, -20 * u, 22 * u, -14 * u);
    c.drawRoundRect(r, 3 * u, 3 * u, p);
    r.set(-8 * u, -26 * u, 8 * u, -19 * u);
    c.drawRoundRect(r, 3.5f * u, 3.5f * u, p);
    c.restore();
  }
}
