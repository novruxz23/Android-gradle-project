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
      "❄️ Buz", "🔥 Ateş", "🪐 Galaksi", "🍭 Şeker", "🦋 Kelebek", "⭐ Yıldız", "🍒 Kiraz", "🌙 Ay"};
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
