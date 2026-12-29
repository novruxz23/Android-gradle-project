package com.fisilti.app2;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Gül albümünün ortak parçaları: web'deki resimler, yaprak yağmuru, kalp biçimli geri düğmesi. */
final class Gul {
  private Gul() { }

  static final int ZEMIN = 0xFFFBBFDA, YAZI = 0xFF6B2455, PEMBE = 0xFFD94F8F;
  private static final Map<String, Bitmap> cache = new HashMap<>();

  static Bitmap resim(Context c, String name) {
    Bitmap b = cache.get(name);
    if (b == null) try (InputStream in = c.getAssets().open("album/" + name)) {
      b = BitmapFactory.decodeStream(in);
      cache.put(name, b);
    } catch (Exception e) { }
    return b;
  }

  static Bitmap[] yapraklar(Context c) {
    return new Bitmap[]{resim(c, "petal0.png"), resim(c, "petal1.png"), resim(c, "petal2.png")};
  }

  /** Dönerek süzülen tek yaprak çizimi. */
  static void ciz(Canvas c, Bitmap b, float x, float y, float size, float turn, float flip, float alpha, Paint p, RectF r) {
    if (b == null || alpha <= 0) return;
    p.setAlpha((int) (255 * Math.min(1, alpha)));
    c.save();
    c.translate(x, y);
    c.rotate(turn);
    c.scale(.25f + .75f * Math.abs((float) Math.cos(flip)), 1);
    float h = size * b.getHeight() / b.getWidth();
    r.set(-size / 2, -h / 2, size / 2, h / 2);
    c.drawBitmap(b, null, r, p);
    c.restore();
  }

  /** Albümdeki hafif yaprak yağmuru ve parıltılar; dokunmaları engellemez. */
  static final class Yagmur extends View {
    private final class Leaf {
      float x, y, vx, vy, turn, spin, flip, speed, size, alpha, life, max;
      int kind;
    }
    private final Random random = new Random();
    private final ArrayList<Leaf> leaves = new ArrayList<>();
    private final float[][] sparks = new float[16][5];
    private final Bitmap[] petals;
    private final Paint p = new Paint(3), white = new Paint(1);
    private final RectF r = new RectF();
    private final Path star = new Path();
    private final float d;
    private long last = SystemClock.uptimeMillis();
    private boolean placed;

    Yagmur(Context c) {
      super(c);
      petals = yapraklar(c);
      d = getResources().getDisplayMetrics().density;
      white.setColor(Color.WHITE);
    }

    private float rnd(float a, float b) { return a + random.nextFloat() * (b - a); }

    private void fall(Leaf f, boolean first) {
      f.x = rnd(0, getWidth());
      f.y = first ? rnd(-40 * d, getHeight()) : -40 * d;
      f.vx = rnd(-10, 14) * d; f.vy = rnd(24, 56) * d;
      f.turn = rnd(0, 360); f.spin = rnd(-70, 70);
      f.flip = rnd(0, 6.28f); f.speed = rnd(1, 3);
      f.size = rnd(14, 26) * d * 1.15f; f.alpha = rnd(.6f, .95f);
      f.kind = random.nextInt(3); f.life = 0; f.max = 0;
    }

    /** Dokunulan yerden yaprak saçılır. */
    void burst(float x, float y, int n) {
      for (int i = 0; i < n; i++) {
        Leaf f = new Leaf();
        float a = rnd(0, 6.28f), v = rnd(60, 200) * d;
        f.x = x; f.y = y; f.vx = (float) Math.cos(a) * v; f.vy = (float) Math.sin(a) * v - 80 * d;
        f.turn = rnd(0, 360); f.spin = rnd(-280, 280); f.flip = rnd(0, 6.28f); f.speed = rnd(3, 8);
        f.size = rnd(12, 22) * d; f.kind = random.nextInt(3); f.max = rnd(.8f, 1.4f);
        leaves.add(f);
      }
    }

    @Override public boolean onTouchEvent(MotionEvent e) { return false; }

    @Override protected void onDraw(Canvas c) {
      if (getWidth() == 0) return;
      if (!placed) {
        placed = true;
        for (int i = 0; i < 15; i++) { Leaf f = new Leaf(); fall(f, true); leaves.add(f); }
        for (float[] s : sparks) { s[0] = rnd(0, getWidth()); s[1] = rnd(0, getHeight()); s[2] = rnd(5, 12) * d; s[3] = rnd(0, 6.28f); s[4] = rnd(.7f, 1.7f); }
      }
      long now = SystemClock.uptimeMillis();
      float dt = Math.min(.05f, (now - last) / 1000f), t = now / 1000f;
      last = now;
      for (float[] s : sparks) {
        float k = (float) Math.pow(Math.max(0, Math.sin(t * s[4] + s[3])), 3), q = s[2] * k;
        if (k < .03f) continue;
        star.rewind();
        star.moveTo(s[0], s[1] - q);
        star.quadTo(s[0], s[1], s[0] + q, s[1]);
        star.quadTo(s[0], s[1], s[0], s[1] + q);
        star.quadTo(s[0], s[1], s[0] - q, s[1]);
        star.quadTo(s[0], s[1], s[0], s[1] - q);
        white.setAlpha((int) (240 * k));
        c.drawPath(star, white);
      }
      for (int i = leaves.size() - 1; i >= 0; i--) {
        Leaf f = leaves.get(i);
        f.life += dt;
        boolean thrown = f.max > 0;
        if (thrown) { f.vy += 380 * d * dt; f.vx *= 1 - 1.5f * dt; }
        f.x += (f.vx + (thrown ? 0 : (float) Math.sin(t * 1.3f + f.flip) * 18 * d)) * dt;
        f.y += f.vy * dt;
        f.turn += f.spin * dt;
        f.flip += f.speed * dt;
        if (thrown && f.life > f.max) { leaves.remove(i); continue; }
        if (!thrown && f.y > getHeight() + 40 * d) fall(f, false);
        ciz(c, petals[f.kind], f.x, f.y, f.size, f.turn, f.flip, thrown ? 1 - f.life / f.max : f.alpha, p, r);
      }
      if (isShown()) postInvalidateOnAnimation();
    }
  }

  /** Kalp biçimli geri düğmesi. */
  static View geri(Context c, Runnable action) {
    View v = new View(c) {
      private final Paint p = new Paint(1);
      @Override protected void onDraw(Canvas k) {
        float w = getWidth(), h = getHeight();
        Path heart = new Path();
        heart.moveTo(w * .5f, h * .92f);
        heart.cubicTo(w * .02f, h * .62f, -w * .04f, h * .2f, w * .24f, h * .08f);
        heart.cubicTo(w * .38f, h * .02f, w * .48f, h * .12f, w * .5f, h * .2f);
        heart.cubicTo(w * .52f, h * .12f, w * .62f, h * .02f, w * .76f, h * .08f);
        heart.cubicTo(w * 1.04f, h * .2f, w * .98f, h * .62f, w * .5f, h * .92f);
        p.setStyle(Paint.Style.FILL); p.setColor(0xF2FFEBF5); k.drawPath(heart, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w * .045f); p.setColor(Color.WHITE); k.drawPath(heart, p);
        p.setColor(0xFFD0307F); p.setStrokeWidth(w * .07f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        Path arrow = new Path();
        arrow.moveTo(w * .56f, h * .3f); arrow.lineTo(w * .4f, h * .46f); arrow.lineTo(w * .56f, h * .62f);
        k.drawPath(arrow, p);
      }
    };
    v.setContentDescription("Geri");
    Ui.press(v);
    v.setOnClickListener(x -> action.run());
    return v;
  }
}
