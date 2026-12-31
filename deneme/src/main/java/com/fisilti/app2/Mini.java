package com.fisilti.app2;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

/** Küçük, kısa animasyonlar: her işin kendine özgü minik bir hareketi var. Dokunmayı engellemez. */
final class Mini extends View {
  static final int TAP = 0, SEND = 1, VOICE = 2, PHOTO = 3, PIN = 4, FILE = 5, SPARKLE = 6, GIFT = 7, COPY = 8, SAVE = 9, EDIT = 10, HEART = 11, NOTE = 12;

  private final MesajActivity a;
  private final int kind;
  private final float x, y, u;
  private final long start = SystemClock.uptimeMillis(), life;
  private final Paint p = new Paint(1);
  private final Path path = new Path();
  private final RectF r = new RectF();
  private boolean gone;

  private Mini(MesajActivity a, int kind, float x, float y) {
    super(a);
    this.a = a;
    this.kind = kind;
    this.x = x;
    this.y = y;
    u = a.u;
    life = kind == TAP ? 420 : kind == HEART || kind == NOTE ? 1200 : 1000;
  }

  /** x, y: kök görünüme göre. */
  static void play(MesajActivity a, int kind, float x, float y) {
    Mini m = new Mini(a, kind, x, y);
    m.setElevation(a.px(70));
    m.setOutlineProvider(null);
    a.root.addView(m, -1, -1);
  }

  /** Gönder düğmesinin üstünde. */
  static void send(MesajActivity a, int kind) {
    play(a, kind, a.root.getWidth() - 46 * a.u, a.root.getHeight() - 112 * a.u);
  }

  /** Ekranın ortasının biraz altında (bilgi verici işler). */
  static void middle(MesajActivity a, int kind) {
    play(a, kind, a.root.getWidth() / 2f, a.root.getHeight() * .6f);
  }

  private static float downX, downY;

  /** Düğmeye dokununca parmağın ucunda minik kıvılcım. Dokunmayı tüketmez. */
  static void watch(MesajActivity a, MotionEvent e) {
    int act = e.getActionMasked();
    if (act == MotionEvent.ACTION_DOWN) { downX = e.getRawX(); downY = e.getRawY(); }
    if (act != MotionEvent.ACTION_UP || a.root == null) return;
    if (Math.hypot(e.getRawX() - downX, e.getRawY() - downY) > 12 * a.u || !button(a, a.root, e.getRawX(), e.getRawY())) return;
    int[] at = new int[2];
    a.root.getLocationOnScreen(at);
    play(a, TAP, e.getRawX() - at[0], e.getRawY() - at[1]);
  }

  private static boolean button(MesajActivity a, View v, float rx, float ry) {
    if (v.getVisibility() != VISIBLE || v.getAlpha() < .3f || v instanceof Mini || v instanceof Cop) return false;
    int[] at = new int[2];
    v.getLocationOnScreen(at);
    boolean inside = rx >= at[0] && ry >= at[1] && rx < at[0] + v.getWidth() && ry < at[1] + v.getHeight();
    if (!inside) return false;
    if (v instanceof ViewGroup) {
      ViewGroup g = (ViewGroup) v;
      for (int i = g.getChildCount() - 1; i >= 0; i--) if (button(a, g.getChildAt(i), rx, ry)) return true;
    }
    // ekranı kaplayan zeminler düğme sayılmaz
    return v.hasOnClickListeners() && (v.getHeight() < 110 * a.u || v.getWidth() < a.root.getWidth() * .5f);
  }

  private static float ease(float q) { q = Math.max(0, Math.min(1, q)); return q * q * (3 - 2 * q); }

  private static float back(float q) {
    q = Math.max(0, Math.min(1, q)) - 1;
    return 1 + q * q * (2.7f * q + 1.7f);
  }

  private void fill(int color, float alpha) {
    p.setStyle(Paint.Style.FILL);
    p.setColor(Ui.alpha(color, Math.max(0, Math.min(1, alpha))));
  }

  private void line(int color, float alpha, float width) {
    fill(color, alpha);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(width * u);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
  }

  private void heart(Canvas c, float cx, float cy, float s) {
    path.rewind();
    path.moveTo(cx, cy + s * .85f);
    path.cubicTo(cx - s * 1.5f, cy - s * .1f, cx - s * .7f, cy - s * 1.15f, cx, cy - s * .4f);
    path.cubicTo(cx + s * .7f, cy - s * 1.15f, cx + s * 1.5f, cy - s * .1f, cx, cy + s * .85f);
    c.drawPath(path, p);
  }

  @Override protected void onDraw(Canvas c) {
    if (gone) return;
    float t = (SystemClock.uptimeMillis() - start) / (float) life;
    if (t >= 1) {
      gone = true;
      post(() -> a.root.removeView(this));
      return;
    }
    int accent = a.ui.accent;
    float out = 1 - ease((t - .72f) / .28f), in = back(t / .28f);
    if (kind == TAP) {
      for (int i = 0; i < 6; i++) {
        double an = i * 1.0472 - .5;
        float from = (13 + 13 * ease(t)) * u, len = 7 * u * (1 - t);
        line(i % 2 == 0 ? accent : 0xFFFFC1DC, 1 - t, 2.4f);
        c.drawLine(x + (float) Math.cos(an) * from, y + (float) Math.sin(an) * from,
            x + (float) Math.cos(an) * (from + len), y + (float) Math.sin(an) * (from + len), p);
      }
    } else if (kind == SEND) {
      float q = ease(t / .85f);
      for (int i = 1; i <= 7; i++) {
        float b = Math.max(0, q - i * .045f);
        fill(accent, out * (1 - i / 8f));
        c.drawCircle(x - 150 * u * b * b, y - 190 * u * b + 40 * u * (float) Math.sin(b * Math.PI), (4 - i * .4f) * u, p);
      }
      c.save();
      c.translate(x - 150 * u * q * q, y - 190 * u * q + 40 * u * (float) Math.sin(q * Math.PI));
      c.rotate(-20 - 55 * q);
      float s = u * in * (1 - q * .35f);
      c.scale(s, s);
      path.rewind();
      path.moveTo(17, 0); path.lineTo(-13, -13); path.lineTo(-6, 0); path.lineTo(-13, 13); path.close();
      fill(accent, out);
      c.drawPath(path, p);
      line(0xFFFFFFFF, out, 0);
      p.setStrokeWidth(2);
      c.drawLine(-5, 0, 14, 0, p);
      c.restore();
    } else if (kind == HEART || kind == NOTE) {
      for (int i = 0; i < 6; i++) {
        float q = (t - i * .07f) / .62f;
        if (q <= 0 || q >= 1) continue;
        float px = x + ((i * 37) % 70 - 35) * u + (float) Math.sin(q * 7 + i) * 9 * u, py = y - q * (80 + i % 3 * 24) * u;
        fill(i % 2 == 0 ? accent : 0xFFFF8FBC, (float) Math.sin(q * Math.PI));
        if (kind == HEART) heart(c, px, py, (7 + i % 3 * 2.5f) * u);
        else {
          c.drawCircle(px, py, 5 * u, p);
          c.drawRect(px + 3 * u, py - 17 * u, px + 5 * u, py, p);
          c.drawRoundRect(px + 3 * u, py - 18 * u, px + 12 * u, py - 13.5f * u, 2 * u, 2 * u, p);
        }
      }
    } else {
      // beyaz yuvarlak rozet + içinde hareketli simge
      float cy = y - 26 * u * ease(t), s = Math.max(.01f, in * (.7f + .3f * out));
      c.save();
      c.translate(x, cy);
      c.scale(s * u, s * u);
      fill(0xFF000000, .12f * out);
      c.drawCircle(0, 3, 30, p);
      fill(0xFFFFFFFF, .97f * out);
      c.drawCircle(0, 0, 30, p);
      icon(c, t, out, accent);
      c.restore();
      float q = (t - .34f) / .4f;
      if (q > 0 && q < 1)
        for (int i = 0; i < 8; i++) {
          double an = i * .7854 + .39;
          float d = (32 + 20 * ease(q)) * u;
          fill(i % 2 == 0 ? accent : 0xFFFFC1DC, 1 - q);
          c.drawCircle(x + (float) Math.cos(an) * d, cy + (float) Math.sin(an) * d, (3.2f - 2 * q) * u, p);
        }
    }
    postInvalidateOnAnimation();
  }

  /** Rozetin içi; birim: rozet yarıçapı 30. Çizgi kalınlıkları ölçekle büyüdüğü için u'ya bölünür. */
  private void icon(Canvas c, float t, float out, int accent) {
    float m = 1 / u, q = ease((t - .15f) / .4f);
    path.rewind();
    switch (kind) {
      case VOICE: {
        float bob = (float) Math.sin(t * 25) * 1.5f;
        fill(accent, out);
        r.set(-5, -15 + bob, 5, 3 + bob);
        c.drawRoundRect(r, 5, 5, p);
        line(accent, out, 2.6f * m);
        r.set(-10, -10 + bob, 10, 9 + bob);
        c.drawArc(r, 20, 140, false, p);
        c.drawLine(0, 10 + bob, 0, 15 + bob, p);
        for (int i = 1; i <= 2; i++) {
          line(accent, out * (float) Math.max(0, Math.sin(t * 16 - i)), 2 * m);
          r.set(-12 - i * 5, -18, 12 + i * 5, 6);
          c.drawArc(r, -35, 70, false, p);
          c.drawArc(r, 145, 70, false, p);
        }
        break;
      }
      case PHOTO: {
        c.rotate(-18 + 24 * back(t / .5f));
        line(accent, out, 2.6f * m);
        r.set(-15, -14, 15, 15);
        c.drawRoundRect(r, 4, 4, p);
        path.moveTo(-12, 9); path.lineTo(-4, 0); path.lineTo(1, 5); path.lineTo(6, 0); path.lineTo(12, 7);
        c.drawPath(path, p);
        fill(accent, out);
        c.drawCircle(5, -6, 3 * q + .5f, p);
        fill(0xFFFFFFFF, Math.max(0, 1 - Math.abs(t - .42f) * 9));
        c.drawRect(-13, -12, 13, 13, p);
        break;
      }
      case PIN: {
        float drop = t < .32f ? -26 * (1 - (t / .32f) * (t / .32f)) : -(float) Math.abs(Math.sin((t - .32f) * 13)) * 9 * Math.max(0, 1 - (t - .32f) * 2.4f);
        float w = ease((t - .32f) / .5f);
        if (w > 0) { line(accent, out * (1 - w), 2 * m); r.set(-6 - 16 * w, 14 - 3 - 5 * w, 6 + 16 * w, 14 + 3 + 5 * w); c.drawOval(r, p); }
        c.translate(0, drop);
        path.moveTo(0, 14); path.cubicTo(-18, -3, -11, -18, 0, -18); path.cubicTo(11, -18, 18, -3, 0, 14); path.close();
        fill(accent, out);
        c.drawPath(path, p);
        fill(0xFFFFFFFF, out);
        c.drawCircle(0, -7, 4.5f, p);
        break;
      }
      case FILE: {
        c.translate(0, 8 * (1 - back(t / .45f)));
        path.moveTo(-10, -16); path.lineTo(4, -16); path.lineTo(12, -8); path.lineTo(12, 16); path.lineTo(-10, 16); path.close();
        line(accent, out, 2.6f * m);
        c.drawPath(path, p);
        for (int i = 0; i < 3; i++) {
          float w = ease((t - .2f - i * .1f) / .2f);
          if (w > 0) c.drawLine(-5, -3 + i * 7, -5 + 12 * w, -3 + i * 7, p);
        }
        break;
      }
      case SPARKLE: {
        for (int i = 0; i < 3; i++) {
          float sx = i == 0 ? -3 : i == 1 ? 11 : 9, sy = i == 0 ? 2 : i == 1 ? -11 : 12;
          float s = (i == 0 ? 15 : 7) * Math.max(.05f, back((t - i * .12f) / .3f));
          c.save();
          c.translate(sx, sy);
          c.rotate(90 * ease(t));
          path.rewind();
          path.moveTo(0, -s); path.quadTo(0, 0, s, 0); path.quadTo(0, 0, 0, s); path.quadTo(0, 0, -s, 0); path.quadTo(0, 0, 0, -s);
          fill(accent, out);
          c.drawPath(path, p);
          c.restore();
        }
        break;
      }
      case GIFT: {
        float open = back((t - .3f) / .3f);
        fill(accent, out);
        r.set(-13, -2, 13, 16);
        c.drawRoundRect(r, 3, 3, p);
        c.save();
        c.translate(0, -9 * open);
        c.rotate(-16 * open);
        r.set(-15, -9, 15, -2);
        c.drawRoundRect(r, 2, 2, p);
        line(accent, out, 2.4f * m);
        r.set(-9, -17, 0, -9); c.drawOval(r, p);
        r.set(0, -17, 9, -9); c.drawOval(r, p);
        c.restore();
        fill(0xFFFFFFFF, out);
        c.drawRect(-2.5f, -2, 2.5f, 16, p);
        break;
      }
      case COPY: {
        float d = 6 * back((t - .1f) / .35f);
        line(accent, out * .45f, 2.6f * m);
        r.set(-10 - d * .7f, -14 - d * .7f, 8 - d * .7f, 9 - d * .7f);
        c.drawRoundRect(r, 4, 4, p);
        fill(0xFFFFFFFF, out);
        r.set(-9 + d * .7f, -11 + d * .5f, 9 + d * .7f, 12 + d * .5f);
        c.drawRoundRect(r, 4, 4, p);
        line(accent, out, 2.6f * m);
        c.drawRoundRect(r, 4, 4, p);
        check(c, d * .7f, d * .5f + 1, ease((t - .42f) / .2f), out, accent);
        break;
      }
      case SAVE: {
        float fall = ease(t / .38f), land = (t - .38f) / .2f;
        float dip = land > 0 && land < 1 ? (float) Math.sin(land * Math.PI) * 4 : 0;
        line(accent, out, 3 * m);
        path.moveTo(-14, 6 + dip); path.lineTo(-14, 15 + dip); path.lineTo(14, 15 + dip); path.lineTo(14, 6 + dip);
        c.drawPath(path, p);
        if (t < .55f) {
          float ay = -16 + 14 * fall + dip;
          c.drawLine(0, ay - 3, 0, ay + 10, p);
          c.drawLine(-7, ay + 4, 0, ay + 11, p);
          c.drawLine(7, ay + 4, 0, ay + 11, p);
        } else check(c, 0, -5, ease((t - .55f) / .2f), out, accent);
        break;
      }
      case EDIT: {
        float w = ease((t - .12f) / .55f);
        line(accent, out, 2.4f * m);
        path.moveTo(-16, 13);
        for (int i = 1; i <= 24 * w; i++) path.lineTo(-16 + i * 1.3f, 13 + (float) Math.sin(i * .8) * 2.5f);
        c.drawPath(path, p);
        c.translate(-16 + 31 * w, 9 + (float) Math.sin(w * 19) * 2);
        c.rotate(38);
        fill(accent, out);
        r.set(-4, -26, 4, -7);
        c.drawRoundRect(r, 2, 2, p);
        path.rewind();
        path.moveTo(-4, -6); path.lineTo(4, -6); path.lineTo(0, 2); path.close();
        c.drawPath(path, p);
        break;
      }
      default:
        break;
    }
  }

  private void check(Canvas c, float cx, float cy, float q, float out, int accent) {
    if (q <= 0) return;
    line(accent, out, 3 / u);
    float a1 = Math.min(1, q * 2), a2 = Math.max(0, q * 2 - 1);
    c.drawLine(cx - 6, cy, cx - 6 + 4.5f * a1, cy + 4.5f * a1, p);
    if (a2 > 0) c.drawLine(cx - 1.5f, cy + 4.5f, cx - 1.5f + 8 * a2, cy + 4.5f - 9 * a2, p);
  }
}
