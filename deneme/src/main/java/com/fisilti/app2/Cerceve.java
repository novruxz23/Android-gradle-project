package com.fisilti.app2;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.os.SystemClock;
import android.view.View;

/** Web'deki hareketli profil çerçevesi. Görünüm kenarı = fotoğraf çapı × 1.8; fotoğraf tam ortadadır. */
final class Cerceve extends View {
  static final float SCALE = 1.8f;
  static final String[] NAMES = {"Yok", "Pembe", "Altın", "Neon", "Gökkuşağı", "🌸 Çiçek", "💗 Kalp", "👑 Taç", "🎀 Fiyonk",
      "❄️ Buz", "🔥 Ateş", "🪐 Galaksi", "🍭 Şeker", "🦋 Kelebek", "⭐ Yıldız", "🍒 Kiraz", "🌙 Ay",
      "İnci", "Dantel", "Kalpler", "Kedi", "Tavşan", "Melek", "Şeytan", "Sakura", "Pırlanta", "Defne"};
  private static final String[] EMOJI = {"", "", "", "", "", "🌸", "💗", "👑", "🎀", "❄️", "🔥", "🪐", "🍭", "🦋", "⭐", "🍒", "🌙"};
  private static final int[] PINK = {0xFFFF5FA8, 0xFFFFD1E8, 0xFFFF5FA8, 0xFFFFFFFF, 0xFFFF5FA8};
  private static final int[][] COLORS = {null, PINK,
      {0xFFB8860B, 0xFFFFF3B0, 0xFFF2C14E, 0xFFFFFBE0, 0xFFB8860B},
      {0xFFD65CFF, 0xFF5CE1FF, 0xFFD65CFF, 0xFFFF5CD0, 0xFFD65CFF},
      {0xFFFF5F6D, 0xFFFFC371, 0xFFFFF275, 0xFF47CF73, 0xFF4FACFE, 0xFFB36BFF, 0xFFFF5F6D},
      PINK, PINK, PINK, PINK,
      {0xFF7FD4FF, 0xFFFFFFFF, 0xFFB9ECFF, 0xFF4FB4FF, 0xFF7FD4FF},
      {0xFFFF3D00, 0xFFFFB300, 0xFFFFE56B, 0xFFFF6D00, 0xFFFF3D00},
      {0xFF1B1464, 0xFF7B2FF7, 0xFFF107A3, 0xFF22D3EE, 0xFF1B1464},
      {0xFFFF7AB8, 0xFFFFFFFF, 0xFF7EE8D0, 0xFFFFFFFF, 0xFFFF7AB8, 0xFFFFFFFF, 0xFF7EE8D0, 0xFFFFFFFF, 0xFFFF7AB8},
      {0xFF6EC6FF, 0xFFD6A8FF, 0xFFFFFFFF, 0xFF6EC6FF},
      {0xFFFFCC33, 0xFFFFF6C9, 0xFFFFCC33, 0xFFFFF6C9, 0xFFFFCC33},
      {0xFFD90452, 0xFFFF8FAB, 0xFFD90452},
      {0xFF2E2A72, 0xFFB9B4FF, 0xFFFFF3B0, 0xFF2E2A72}};

  private final Paint ring = new Paint(1), text = new Paint(1);
  private final Matrix turn = new Matrix();
  private final RectF oval = new RectF();
  private SweepGradient sweep;
  private int frame, built = -1;

  Cerceve(Context c) { super(c); }

  void set(int f) {
    frame = f < 0 || f >= NAMES.length ? 0 : f;
    built = -1;
    invalidate();
  }

  @Override protected void onDraw(Canvas c) {
    if (frame == 0 || getWidth() == 0) return;
    if (frame >= COLORS.length) {
      drawn(c, getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()) / SCALE / 2, SystemClock.uptimeMillis());
      if (isShown()) postInvalidateDelayed(33);
      return;
    }
    float cx = getWidth() / 2f, cy = getHeight() / 2f, face = Math.min(getWidth(), getHeight()) / SCALE;
    float thick = face * .1f, radius = face / 2 + thick * .7f;
    if (built != frame) { sweep = new SweepGradient(cx, cy, COLORS[frame], null); built = frame; }
    long now = SystemClock.uptimeMillis();
    float period = frame == 3 ? 1600 : frame == 10 ? 1100 : 3000;
    turn.setRotate(now % (long) period / period * 360, cx, cy);
    sweep.setLocalMatrix(turn);
    ring.setStyle(Paint.Style.STROKE);
    ring.setShader(sweep);
    float pulse = frame == 3 ? .75f + .25f * (float) Math.sin(now / 290.0) : 1;
    oval.set(cx - radius, cy - radius, cx + radius, cy + radius);
    ring.setStrokeWidth(thick * 2.1f); ring.setAlpha((int) (55 * pulse)); c.drawOval(oval, ring); // ışıltı
    ring.setStrokeWidth(thick); ring.setAlpha((int) (255 * pulse)); c.drawOval(oval, ring);

    String emoji = EMOJI[frame];
    if (!emoji.isEmpty()) {
      text.setTextAlign(Paint.Align.CENTER);
      text.setTextSize(face * .32f);
      float x, y, lean = 0;
      if (frame == 7 || frame == 8) { // taç ve fiyonk tepede sallanır
        float q = (float) Math.sin(now / 450.0);
        x = cx; y = cy - face / 2 - face * (frame == 7 ? .08f : .01f) - q * face * .03f; lean = q * 10;
      } else {
        float orbit = frame == 16 ? 7000 : frame == 10 ? 2200 : frame == 9 ? 6000 : 4000;
        double an = now % (long) orbit / orbit * 6.2832;
        x = cx - (float) Math.sin(an) * radius; y = cy + (float) Math.cos(an) * radius;
      }
      c.save();
      c.rotate(lean, x, y);
      c.drawText(emoji, x, y + text.getTextSize() * .35f, text);
      c.restore();
    }
    if (isShown()) postInvalidateDelayed(33);
  }

  private final Paint ink = new Paint(1);
  private final android.graphics.Path path = new android.graphics.Path();

  private void band(Canvas c, float cx, float cy, float r, float width, int color) {
    ink.setStyle(Paint.Style.STROKE);
    ink.setStrokeWidth(width);
    ink.setColor(color);
    c.drawCircle(cx, cy, r, ink);
    ink.setStyle(Paint.Style.FILL);
  }

  private void dot(Canvas c, float x, float y, float r, int color) {
    ink.setStyle(Paint.Style.FILL);
    ink.setColor(color);
    c.drawCircle(x, y, r, ink);
  }

  private void heart(Canvas c, float x, float y, float s, float turn, int color) {
    path.rewind();
    path.moveTo(0, s * .85f);
    path.cubicTo(-s * 1.5f, -s * .1f, -s * .7f, -s * 1.15f, 0, -s * .4f);
    path.cubicTo(s * .7f, -s * 1.15f, s * 1.5f, -s * .1f, 0, s * .85f);
    c.save();
    c.translate(x, y);
    c.rotate(turn);
    ink.setStyle(Paint.Style.FILL);
    ink.setColor(color);
    c.drawPath(path, ink);
    dot(c, -s * .42f, -s * .38f, s * .17f, 0xAAFFFFFF);
    c.restore();
  }

  private void flower(Canvas c, float x, float y, float s, float turn) {
    c.save();
    c.translate(x, y);
    c.rotate(turn);
    for (int i = 0; i < 5; i++) {
      path.rewind();
      path.moveTo(0, 0);
      path.cubicTo(-s * .75f, -s * .35f, -s * .55f, -s * 1.15f, -s * .14f, -s);
      path.lineTo(0, -s * .82f);
      path.lineTo(s * .14f, -s);
      path.cubicTo(s * .55f, -s * 1.15f, s * .75f, -s * .35f, 0, 0);
      ink.setStyle(Paint.Style.FILL);
      ink.setColor(0xFFFFB7D5);
      c.drawPath(path, ink);
      c.rotate(72);
    }
    dot(c, 0, 0, s * .24f, 0xFFFF5F9E);
    dot(c, 0, 0, s * .09f, 0xFFFFF0A8);
    c.restore();
  }

  private void spark(Canvas c, float x, float y, float s, int color) {
    path.rewind();
    path.moveTo(x, y - s);
    path.quadTo(x, y, x + s, y);
    path.quadTo(x, y, x, y + s);
    path.quadTo(x, y, x - s, y);
    path.quadTo(x, y, x, y - s);
    ink.setStyle(Paint.Style.FILL);
    ink.setColor(color);
    c.drawPath(path, ink);
  }

  /** Üçgen kulak / boynuz: tabanı halkada, ucu dışarıda. */
  private void tip(Canvas c, float cx, float cy, float angle, float from, float to, float half, float bend, int color) {
    c.save();
    c.rotate(angle, cx, cy);
    path.rewind();
    path.moveTo(cx - half, cy - from);
    path.quadTo(cx - half * .8f, cy - (from + to) / 2, cx + bend, cy - to);
    path.quadTo(cx + half * .8f, cy - (from + to) / 2, cx + half, cy - from);
    path.close();
    ink.setStyle(Paint.Style.FILL);
    ink.setColor(color);
    c.drawPath(path, ink);
    c.restore();
  }

  /** Elde çizilen yeni çerçeveler. r: fotoğraf yarıçapı; görünüm merkezden 1.8r uzanır. */
  private void drawn(Canvas c, float cx, float cy, float r, long now) {
    double t = now / 1000.0;
    int kind = frame - COLORS.length;
    ink.setShader(null);
    switch (kind) {
      case 0: { // inci
        for (int i = 0; i < 28; i++) {
          double an = i * 6.2832 / 28;
          float x = cx + (float) Math.cos(an) * r * 1.13f, y = cy + (float) Math.sin(an) * r * 1.13f, s = r * .122f;
          dot(c, x, y + s * .18f, s, 0x33502040);
          dot(c, x, y, s, 0xFFEBD9E6);
          dot(c, x - s * .14f, y - s * .14f, s * .74f, 0xFFFFF7FB);
          float glow = (float) Math.max(0, Math.cos(an - t * 1.8));
          dot(c, x - s * .34f, y - s * .34f, s * (.2f + .2f * glow * glow * glow), 0xFFFFFFFF);
        }
        break;
      }
      case 1: { // dantel
        c.save();
        c.rotate((float) (t * 6 % 360), cx, cy);
        for (int i = 0; i < 24; i++) {
          double an = i * 6.2832 / 24;
          dot(c, cx + (float) Math.cos(an) * r * 1.19f, cy + (float) Math.sin(an) * r * 1.19f, r * .165f, 0xFFFFFFFF);
        }
        band(c, cx, cy, r * 1.11f, r * .2f, 0xFFFFFFFF);
        for (int i = 0; i < 24; i++) {
          double an = i * 6.2832 / 24;
          dot(c, cx + (float) Math.cos(an) * r * 1.24f, cy + (float) Math.sin(an) * r * 1.24f, r * .045f, 0xFFFF9CC8);
        }
        band(c, cx, cy, r * 1.07f, r * .05f, 0xFFFF86BB);
        c.restore();
        break;
      }
      case 2: { // kalpler
        band(c, cx, cy, r * 1.08f, r * .08f, 0xFFFF9CC8);
        for (int i = 0; i < 12; i++) {
          double an = i * 6.2832 / 12 + t * .45;
          float beat = 1 + .28f * (float) Math.max(0, Math.sin(t * 4 - i * .9));
          heart(c, cx + (float) Math.cos(an) * r * 1.3f, cy + (float) Math.sin(an) * r * 1.3f, r * .15f * beat,
              (float) Math.toDegrees(an) + 90, i % 2 == 0 ? 0xFFFF3D7F : 0xFFFF8FBC);
        }
        break;
      }
      case 3: { // kedi
        float twitch = (float) Math.pow(Math.max(0, Math.sin(t * 2.2)), 8) * 9;
        for (int side = -1; side <= 1; side += 2) {
          tip(c, cx, cy, side * (37 + (side > 0 ? twitch : 0)), r * .98f, r * 1.7f, r * .36f, side * r * .06f, 0xFF3A2A33);
          tip(c, cx, cy, side * (37 + (side > 0 ? twitch : 0)), r * 1.08f, r * 1.53f, r * .2f, side * r * .04f, 0xFFFF9CC0);
        }
        band(c, cx, cy, r * 1.07f, r * .13f, 0xFF3A2A33);
        ink.setStrokeCap(Paint.Cap.ROUND);
        ink.setColor(0xFF3A2A33);
        ink.setStrokeWidth(r * .045f);
        for (int side = -1; side <= 1; side += 2)
          for (int i = -1; i <= 1; i++)
            c.drawLine(cx + side * r * .92f, cy + r * (.38f + i * .13f), cx + side * r * 1.62f, cy + r * (.34f + i * .28f), ink);
        heart(c, cx, cy + r * 1.1f, r * .17f, 0, 0xFFFF5F9E);
        break;
      }
      case 4: { // tavşan
        for (int side = -1; side <= 1; side += 2) {
          float sway = side * 21 + (float) Math.sin(t * 2 + side) * 5;
          c.save();
          c.rotate(sway, cx, cy);
          ink.setColor(0xFFFFFFFF);
          ink.setStyle(Paint.Style.FILL);
          oval.set(cx - r * .23f, cy - r * 1.78f, cx + r * .23f, cy - r * .9f);
          c.drawOval(oval, ink);
          ink.setColor(0xFFFFAECB);
          oval.set(cx - r * .11f, cy - r * 1.64f, cx + r * .11f, cy - r * 1.06f);
          c.drawOval(oval, ink);
          c.restore();
        }
        band(c, cx, cy, r * 1.07f, r * .14f, 0xFFFFFFFF);
        band(c, cx, cy, r * 1.15f, r * .035f, 0xFFFFAECB);
        for (int side = -1; side <= 1; side += 2) tip(c, cx + side * r * .2f, cy + r * 2.18f, side * 90, r * .02f, r * .3f, r * .17f, 0, 0xFFFF6FA6);
        dot(c, cx, cy + r * 1.12f, r * .11f, 0xFFFF4F8E);
        break;
      }
      case 5: { // melek
        float flap = (float) Math.sin(t * 2.6) * 9;
        for (int side = -1; side <= 1; side += 2) {
          c.save();
          c.scale(side, 1, cx, cy);
          for (int i = 0; i < 5; i++) {
            c.save();
            c.rotate(-34 + i * 17 + flap * (1 - i * .15f), cx + r * .8f, cy);
            oval.set(cx + r * .78f, cy - r * .13f, cx + r * (1.76f - i * .1f), cy + r * .13f);
            ink.setStyle(Paint.Style.FILL);
            ink.setColor(i % 2 == 0 ? 0xFFFFFFFF : 0xFFE9F1FF);
            c.drawOval(oval, ink);
            c.restore();
          }
          c.restore();
        }
        band(c, cx, cy, r * 1.06f, r * .1f, 0xFFFFFFFF);
        float up = (float) Math.sin(t * 2) * r * .05f;
        ink.setStyle(Paint.Style.STROKE);
        oval.set(cx - r * .62f, cy - r * 1.62f + up, cx + r * .62f, cy - r * 1.26f + up);
        ink.setStrokeWidth(r * .22f); ink.setColor(0x55FFE066); c.drawOval(oval, ink);
        ink.setStrokeWidth(r * .1f); ink.setColor(0xFFFFD43B); c.drawOval(oval, ink);
        break;
      }
      case 6: { // şeytan
        float glow = .5f + .5f * (float) Math.sin(t * 4);
        band(c, cx, cy, r * 1.12f, r * .26f, Ui.alpha(0xFFFF1744, .18f + .2f * glow));
        for (int side = -1; side <= 1; side += 2)
          tip(c, cx, cy, side * 34, r, r * 1.68f, r * .24f, side * r * .34f, 0xFFD50032);
        band(c, cx, cy, r * 1.07f, r * .13f, 0xFFD50032);
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeCap(Paint.Cap.ROUND);
        ink.setStrokeWidth(r * .09f);
        float wag = (float) Math.sin(t * 3) * r * .14f;
        path.rewind();
        path.moveTo(cx + r * .6f, cy + r * .9f);
        path.cubicTo(cx + r * 1.2f, cy + r * 1.6f, cx + r * 1.65f, cy + r * .9f, cx + r * 1.42f + wag, cy + r * .45f);
        c.drawPath(path, ink);
        tip(c, cx + r * 1.42f + wag, cy + r * .45f, -20, 0, r * .3f, r * .16f, 0, 0xFFD50032);
        break;
      }
      case 7: { // sakura
        band(c, cx, cy, r * 1.07f, r * .07f, 0xFF8D5A5A);
        float[] at = {200, 222, 246, 20, 44, 68};
        float[] size = {.26f, .37f, .25f, .27f, .39f, .24f};
        for (int i = 0; i < at.length; i++) {
          double an = Math.toRadians(at[i]);
          flower(c, cx + (float) Math.cos(an) * r * 1.14f, cy + (float) Math.sin(an) * r * 1.14f, r * size[i],
              (float) Math.sin(t * 1.4 + i) * 14 + i * 23);
        }
        for (int i = 0; i < 6; i++) {
          float q = (float) ((t * .22 + i / 6.0) % 1);
          float x = cx + r * (-1.5f + i * .6f) + (float) Math.sin(t * 2 + i) * r * .12f, y = cy - r * 1.5f + q * r * 3;
          c.save();
          c.rotate(q * 420 + i * 50, x, y);
          ink.setStyle(Paint.Style.FILL);
          ink.setColor(Ui.alpha(0xFFFFB7D5, (float) Math.sin(q * 3.1416)));
          oval.set(x - r * .055f, y - r * .1f, x + r * .055f, y + r * .1f);
          c.drawOval(oval, ink);
          c.restore();
        }
        break;
      }
      case 8: { // pırlanta
        band(c, cx, cy, r * 1.09f, r * .11f, 0xFFD9E2F0);
        band(c, cx, cy, r * 1.09f, r * .03f, 0xFFFFFFFF);
        for (int i = 0; i < 22; i++) {
          double an = i * 6.2832 / 22;
          float x = cx + (float) Math.cos(an) * r * 1.12f, y = cy + (float) Math.sin(an) * r * 1.12f;
          c.save();
          c.rotate(45, x, y);
          ink.setStyle(Paint.Style.FILL);
          ink.setColor(i % 2 == 0 ? 0xFFBFE4FF : 0xFFFFFFFF);
          c.drawRect(x - r * .06f, y - r * .06f, x + r * .06f, y + r * .06f, ink);
          c.restore();
        }
        for (int i = 0; i < 6; i++) {
          float q = (float) Math.max(0, Math.sin(t * 3 + i * 2.1));
          double an = i * 1.0472 + .5;
          spark(c, cx + (float) Math.cos(an) * r * 1.3f, cy + (float) Math.sin(an) * r * 1.3f, r * .32f * q, 0xFFFFFFFF);
        }
        break;
      }
      default: { // defne
        for (int side = -1; side <= 1; side += 2)
          for (int i = 0; i < 9; i++) {
            float angle = side * (166 - i * 15.5f);
            float sway = (float) Math.sin(t * 2 + i * .6) * 4;
            for (int leaf = -1; leaf <= 1; leaf += 2) {
              c.save();
              c.rotate(angle, cx, cy);
              c.rotate(side * -leaf * 34 + sway, cx, cy - r * 1.14f);
              ink.setStyle(Paint.Style.FILL);
              ink.setColor(leaf > 0 ? 0xFFF2C14E : 0xFFD9A32B);
              oval.set(cx + leaf * r * .1f - r * .065f, cy - r * 1.36f, cx + leaf * r * .1f + r * .065f, cy - r * 1.02f);
              c.drawOval(oval, ink);
              c.restore();
            }
          }
        band(c, cx, cy, r * 1.05f, r * .06f, 0xFFF2C14E);
        heart(c, cx, cy + r * 1.14f, r * .18f, 0, 0xFFE63966);
      }
    }
  }

  /** Verilen fotoğraf çapı için görünüm kenarı. */
  static int side(int face) { return Math.round(face * SCALE); }

  static android.widget.FrameLayout around(Context c, Bitmap photo, android.graphics.drawable.Drawable empty, int face, int frame) {
    android.widget.FrameLayout box = new android.widget.FrameLayout(c);
    android.widget.ImageView v = new android.widget.ImageView(c);
    if (photo != null) v.setImageBitmap(photo); else v.setBackground(empty);
    box.addView(v, new android.widget.FrameLayout.LayoutParams(face, face, android.view.Gravity.CENTER));
    Cerceve ring = new Cerceve(c);
    ring.set(frame);
    box.addView(ring, new android.widget.FrameLayout.LayoutParams(side(face), side(face), android.view.Gravity.CENTER));
    return box;
  }
}
