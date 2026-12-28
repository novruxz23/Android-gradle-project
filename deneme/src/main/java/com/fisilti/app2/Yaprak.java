package com.fisilti.app2;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.View;
import java.util.ArrayList;
import java.util.Random;

/** Sohbette sağdan sola kaydırınca yapraklar kalp olur, kalp atar, dağılır ve albüm açılır (web ile aynı akış). */
final class Yaprak extends View {
  private static final int N = 260;
  private static final int[][] TINTS = {{0xFFFF9FC6, 0xFFE0408A}, {0xFFFFC4DC, 0xFFF06AA8}, {0xFFFF7FB4, 0xFFC92874}};

  private static final class Leaf {
    float x, y, vx, vy, turn, spin, flip, flipSpeed, size, k, sway, fx, fy, fa, age;
    int tint;
    boolean seek, frozen;
    float tx, ty;
  }

  private final MesajActivity a;
  private final Random random = new Random();
  private final Bitmap[] petal = new Bitmap[3];
  private final ArrayList<Leaf> leaves = new ArrayList<>();
  private final Paint p = new Paint(3);
  private final float d;
  private float[][] targets;
  private float drag, veil, gatherTime, hold, finale, shown;
  private int phase, sought, beats = -1; // 0 sürükleme, 1 toplanma, 2 son, 3 vazgeçme
  private long last = SystemClock.uptimeMillis();
  private boolean opened;

  Yaprak(MesajActivity a) {
    super(a);
    this.a = a;
    d = getResources().getDisplayMetrics().density;
    for (int i = 0; i < 3; i++) petal[i] = sprite(TINTS[i][0], TINTS[i][1]);
  }

  private static Bitmap sprite(int light, int dark) {
    Bitmap b = Bitmap.createBitmap(64, 84, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    Path path = new Path();
    path.moveTo(32, 78);
    path.cubicTo(6, 62, 0, 28, 17, 10);
    path.cubicTo(24, 3, 30, 8, 32, 15);
    path.cubicTo(34, 8, 40, 3, 47, 10);
    path.cubicTo(64, 28, 58, 62, 32, 78);
    Paint q = new Paint(1);
    q.setShader(new LinearGradient(32, 78, 32, 6, dark, light, Shader.TileMode.CLAMP));
    c.drawPath(path, q);
    q.setShader(null);
    q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(1.4f); q.setColor(0x80CE8CAE);
    c.drawPath(path, q);
    return b;
  }

  void pull(float progress) { drag = Math.max(0, Math.min(1, progress)); }

  void release(boolean go) {
    if (phase != 0) return;
    phase = go ? 1 : 3;
    if (!go) for (Leaf f : leaves) { f.seek = false; f.vx = random(-500, 500) * d / 2; f.vy = random(-160, 160) * d; }
  }

  boolean dragging() { return phase == 0; }

  private float random(float a, float b) { return a + random.nextFloat() * (b - a); }

  private float heart() { return Math.min(getWidth() * .72f / 32, getHeight() * .34f / 30); }

  private void targets() {
    float s = heart(), cx = getWidth() / 2f, cy = getHeight() / 2f - 10 * d;
    targets = new float[N][2];
    for (int i = 0; i < N; i++) {
      boolean edge = i < N * .56f;
      double t = edge ? i / (N * .56) * 6.2832 : random(0, 6.2832f);
      double x = 16 * Math.pow(Math.sin(t), 3), y = 13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t);
      double in = edge ? 1 : Math.sqrt(random.nextFloat());
      targets[i][0] = (float) (cx + x * in * s);
      targets[i][1] = (float) (cy - (y * in + 2.4) * s);
    }
    for (int i = N - 1; i > 0; i--) { int j = random.nextInt(i + 1); float[] t = targets[i]; targets[i] = targets[j]; targets[j] = t; }
  }

  private void spawn(boolean seek) {
    Leaf f = new Leaf();
    f.x = getWidth() + random(8, 60) * d;
    f.y = random(.05f, .95f) * getHeight();
    f.vx = -random(260, 620) * d;
    f.vy = random(-120, 120) * d;
    f.turn = random(0, 360); f.spin = random(-230, 230);
    f.flip = random(0, 6.28f); f.flipSpeed = random(2, 7);
    f.size = random(17, 29) * d * (seek ? 1.15f : 1);
    f.tint = random.nextInt(3);
    f.k = random(30, 62);
    f.sway = random(0, 6.28f);
    if (seek && sought < N) { f.seek = true; f.tx = targets[sought][0]; f.ty = targets[sought][1]; sought++; }
    leaves.add(f);
  }

  private static float beat(float t) {
    if (t >= 1.86f) return 1;
    float c = t % .62f;
    return 1 + .12f * (float) Math.exp(-Math.pow(c / .07, 2)) + .08f * (float) Math.exp(-Math.pow((c - .2) / .07, 2));
  }

  @Override protected void onDraw(Canvas canvas) {
    float W = getWidth(), H = getHeight();
    if (W == 0) return;
    if (targets == null) targets();
    long time = SystemClock.uptimeMillis();
    float dt = Math.min(.033f, (time - last) / 1000f), s = heart(), cx = W / 2, cy = H / 2 - 10 * d;
    last = time;
    float goal = phase == 0 ? drag : phase == 3 ? 0 : 1;
    shown += (goal - shown) * Math.min(1, dt * 5);

    if (phase == 0 || phase == 1) {
      int want = phase == 0 ? Math.round(N * Math.min(1, drag * 1.15f)) : N;
      for (int k = 0; sought < want && k < (phase == 1 ? 14 : 6); k++) spawn(true);
    }
    int near = 0;
    for (Leaf f : leaves) if (f.seek && Math.hypot(f.tx - f.x, f.ty - f.y) < 14 * d) near++;
    float together = sought == 0 ? 0 : near / (float) sought;
    if (phase == 1) {
      gatherTime += dt;
      if (sought >= N && together > .82f && gatherTime > .9f || gatherTime > 2.6f) {
        hold += dt;
        if (hold > .35f) {
          phase = 2;
          for (Leaf f : leaves) if (f.seek) { f.frozen = true; f.fx = f.x; f.fy = f.y; f.fa = random(-.6f, .6f); }
        }
      }
    }
    float alpha = 1;
    if (phase == 2) {
      finale += dt;
      int b = (int) (finale / .62f);
      if (finale < 1.86f && b > beats) { beats = b; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); }
      alpha = finale < 2.6f ? 1 : Math.max(0, 1 - (finale - 2.6f) / .7f);
      if (!opened && finale > 2.3f) {
        opened = true;
        a.blur(false);
        a.gallery();
        bringToFront();
      }
    }
    canvas.drawColor(Color.argb((int) (150 * Math.min(1, shown * 1.5f) * alpha), 255, 214, 235));
    float glow = phase == 1 ? together : phase == 2 ? Math.max(0, 1 - Math.max(0, finale - 2) / .6f) * (1 + (beat(finale) - 1) * 3) : 0;
    if (glow > .02f) {
      p.setShader(new RadialGradient(cx, cy, s * 19, new int[]{Color.argb((int) Math.min(255, 180 * glow), 255, 255, 255), 0x00FFBEDE}, null, Shader.TileMode.CLAMP));
      canvas.drawRect(0, 0, W, H, p);
      p.setShader(null);
    }

    float out = Math.max(0, Math.min(1, (finale - 1.9f) / 1.1f));
    out = out * out * (3 - 2 * out);
    for (int i = leaves.size() - 1; i >= 0; i--) {
      Leaf f = leaves.get(i);
      f.age += dt;
      float size = f.size, x, y, la = 1;
      if (f.frozen) {
        double ang = out * f.fa * 1.4;
        float z = (1 + (beat(finale) - 1) * 1.15f) * (1 + out * 3), dx = f.fx - cx, dy = f.fy - cy;
        x = cx + (float) (dx * Math.cos(ang) - dy * Math.sin(ang)) * z;
        y = cy + (float) (dx * Math.sin(ang) + dy * Math.cos(ang)) * z;
        f.turn += f.spin * dt * .25f;
        f.flip += f.flipSpeed * dt * .4f;
        size *= 1 + out * .7f;
        la = Math.max(0, Math.min(1, 1 - (out - .3f) / .7f));
      } else {
        if (f.seek) {
          float wob = phase == 0 ? 14 * d : 0;
          float ex = f.tx + (float) Math.sin(f.age * 3 + f.sway) * wob, ey = f.ty + (float) Math.cos(f.age * 2.3f + f.sway) * wob;
          f.vx += ((ex - f.x) * f.k - f.vx * 9) * dt;
          f.vy += ((ey - f.y) * f.k - f.vy * 9) * dt;
        } else {
          f.vy += (float) Math.sin(f.age * 3 + f.sway) * 60 * d * dt;
          if (phase == 3) la = Math.max(0, 1 - f.age / 1.2f) * Math.min(1, shown * 3);
        }
        f.x += f.vx * dt;
        f.y += f.vy * dt;
        f.turn += f.spin * dt;
        f.flip += f.flipSpeed * dt;
        x = f.x; y = f.y;
        if (!f.seek && (x < -60 * d || x > W + 80 * d)) { leaves.remove(i); continue; }
      }
      if (phase == 3) la = Math.min(la, shown * 2.5f);
      if (la <= 0) continue;
      p.setAlpha((int) (255 * Math.min(1, la)));
      canvas.save();
      canvas.translate(x, y);
      canvas.rotate(f.turn);
      canvas.scale(.3f + .7f * Math.abs((float) Math.cos(f.flip)), 1);
      float h = size * 84 / 64;
      canvas.drawBitmap(petal[f.tint], null, new android.graphics.RectF(-size / 2, -h / 2, size / 2, h / 2), p);
      canvas.restore();
    }
    p.setAlpha(255);

    if (phase == 3 && shown < .03f || phase == 2 && alpha <= 0) {
      post(() -> a.petalsDone(this));
      return;
    }
    postInvalidateOnAnimation();
  }
}
