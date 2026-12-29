package com.fisilti.app2;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.View;
import java.util.ArrayList;
import java.util.Random;

/** Sohbette sağdan sola kaydırınca yapraklar kalp olur, kalp atar, dağılır ve albüm açılır (web'in hareket hesabı). */
final class Yaprak extends View {
  private static final int N = 360;
  private static final float SPEED = .82f; // web'den biraz daha ağır akar

  private static final class Leaf {
    float x, y, vx, vy, turn, spin, flip, flipSpeed, size, k, c, sway, fx, fy, fa, age;
    int kind;
    boolean seek, frozen;
    float tx, ty;
  }

  private static final class Bit {
    float x, y, vx, vy, s, a = 1, r;
  }

  private final MesajActivity a;
  private final Random random = new Random();
  private final Bitmap[] petal;
  private final ArrayList<Leaf> leaves = new ArrayList<>();
  private final ArrayList<Bit> hearts = new ArrayList<>(), sparks = new ArrayList<>();
  private final ArrayList<float[]> rings = new ArrayList<>();
  private final Paint p = new Paint(3), q = new Paint(1);
  private final RectF box = new RectF();
  private final float d;
  private float[][] targets;
  private float drag, gatherTime, hold, finale, shown, emit, time;
  private int phase, sought, beats = -1; // 0 sürükleme, 1 toplanma, 2 son, 3 vazgeçme
  private long last = SystemClock.uptimeMillis();
  private boolean opened;

  Yaprak(MesajActivity a) {
    super(a);
    this.a = a;
    d = getResources().getDisplayMetrics().density;
    petal = Gul.yapraklar(a);
  }

  void pull(float progress) { drag = Math.max(0, Math.min(1, progress)); }

  void release(boolean go) {
    if (phase != 0) return;
    phase = go ? 1 : 3;
    if (go) drag = 1;
    else for (Leaf f : leaves) { f.seek = false; f.vx = random(40, 200) * d; f.vy = random(-160, 160) * d; }
  }

  boolean dragging() { return phase == 0; }

  private float random(float a, float b) { return a + random.nextFloat() * (b - a); }
  private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }

  private float heart() { return Math.min(getWidth() * .72f / 32, getHeight() * .34f / 30); }

  private void targets() {
    float s = heart(), cx = getWidth() / 2f, cy = getHeight() / 2f - 10 * d;
    targets = new float[N][2];
    for (int i = 0; i < N; i++) {
      boolean edge = i < N * .56f;
      double t = edge ? i / (N * .56) * 6.2832 + random(-.03f, .03f) : random(0, 6.2832f);
      double x = 16 * Math.pow(Math.sin(t), 3), y = 13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t);
      double in = edge ? 1 : Math.sqrt(random.nextFloat());
      targets[i][0] = (float) (cx + x * in * s);
      targets[i][1] = (float) (cy - (y * in + 2.4) * s);
    }
    for (int i = N - 1; i > 0; i--) { int j = random.nextInt(i + 1); float[] t = targets[i]; targets[i] = targets[j]; targets[j] = t; }
  }

  /** Yapraklar sağdan uçup gelir. */
  private void spawn(boolean seek) {
    Leaf f = new Leaf();
    f.x = getWidth() + random(8, 60) * d;
    f.y = random(.05f, .95f) * getHeight();
    f.vx = -random(260, 620) * d;
    f.vy = random(-120, 120) * d;
    f.turn = random(0, 360); f.spin = random(-230, 230);
    f.flip = random(0, 6.28f); f.flipSpeed = random(2, 7);
    f.size = random(17, 29) * d * Math.max(.8f, Math.min(1.5f, getWidth() / (400 * d)));
    f.kind = random.nextInt(3);
    f.k = random(10, 22);
    f.c = random(1.2f, 3.2f);
    f.sway = random(0, 6.28f);
    if (seek && sought < N) {
      f.seek = true; f.tx = targets[sought][0]; f.ty = targets[sought][1];
      if (sought % 2 == 0) f.size *= 1.22f;
      sought++;
    }
    leaves.add(f);
  }

  private static float beat(float t) {
    if (t >= 1.86f) return 1;
    float c = t % .62f;
    return 1 + .12f * (float) Math.exp(-Math.pow(c / .07, 2)) + .08f * (float) Math.exp(-Math.pow((c - .2) / .07, 2));
  }

  private void heartAt(Canvas c, float x, float y, float size) {
    Path h = new Path();
    h.moveTo(x, y + size * .5f);
    h.cubicTo(x - size, y - size * .1f, x - size * .4f, y - size * .8f, x, y - size * .25f);
    h.cubicTo(x + size * .4f, y - size * .8f, x + size, y - size * .1f, x, y + size * .5f);
    c.drawPath(h, q);
  }

  @Override protected void onDraw(Canvas canvas) {
    float W = getWidth(), H = getHeight();
    if (W == 0) return;
    if (targets == null) targets();
    long now = SystemClock.uptimeMillis();
    float dt = Math.min(.05f, (now - last) / 1000f) * SPEED, s = heart(), cx = W / 2, cy = H / 2 - 10 * d;
    last = now;
    time += dt;
    float goal = phase == 0 ? drag : phase == 3 ? 0 : 1;
    shown += (goal - shown) * Math.min(1, dt * (phase == 3 ? 5 : 4));

    if (phase == 0 || phase == 1) {
      int want = phase == 0 ? Math.round(N * clamp(drag * 1.15f)) : N;
      for (int k = 0; sought < want && k < (phase == 1 ? 9 : 5); k++) spawn(true);
    }
    if (phase == 0 || phase == 1 || phase == 2 && finale < 1.86f) {
      emit += dt * (30 + 40 * drag);
      while (emit >= 1) { emit--; spawn(false); }
    }
    int near = 0;
    for (Leaf f : leaves) if (f.seek && Math.hypot(f.tx - f.x, f.ty - f.y) < 14 * d) near++;
    float together = sought == 0 ? 0 : near / (float) sought;
    if (phase == 1) {
      gatherTime += dt;
      if (sought >= N && together > .82f && gatherTime > .9f || gatherTime > 2.9f) {
        hold += dt;
        if (hold > .6f) {
          phase = 2;
          for (Leaf f : leaves) if (f.seek) { f.frozen = true; f.fx = f.x; f.fy = f.y; f.fa = random(-.6f, .6f); }
        }
      }
    }
    float veil = 1, wash = 0;
    if (phase == 2) {
      finale += dt;
      wash = clamp((finale - 1.9f) / .9f);
      wash = 1 - (1 - wash) * (1 - wash) * (1 - wash);
      veil = finale < 2.6f ? 1 : Math.max(0, 1 - (finale - 2.6f) / .8f);
      int b = (int) (finale / .62f);
      if (finale < 1.86f && b > beats) {
        beats = b;
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        rings.add(new float[]{finale, 1});
        rings.add(new float[]{finale + .16f, .6f});
        for (int i = 0; i < 5; i++) {
          Bit h = new Bit();
          h.x = cx + random(-1, 1) * s * 9; h.y = cy + random(-.2f, 1) * s * 5;
          h.vx = random(-25, 25) * d; h.vy = -random(60, 150) * d; h.s = random(9, 19) * d;
          hearts.add(h);
        }
        for (int i = 0; i < 10; i++) {
          Bit k = new Bit();
          float an = random(0, 6.283f), sp = random(70, 200) * d;
          k.x = cx + (float) Math.cos(an) * s * 8; k.y = cy - s * 2 + (float) Math.sin(an) * s * 7;
          k.vx = (float) Math.cos(an) * sp; k.vy = (float) Math.sin(an) * sp; k.s = random(1, 2.6f) * d;
          sparks.add(k);
        }
      }
      if (!opened && finale > 2.3f) {
        opened = true;
        a.blur(false);
        a.gallery(true);
        bringToFront();
      }
    }

    canvas.drawColor(Color.argb((int) (165 * clamp(shown * 1.5f) * veil), 255, 214, 235));
    float glow = (phase == 1 ? together : phase == 2 ? Math.max(0, 1 - Math.max(0, finale - 2.2f) / .6f) * (1 + (beat(finale) - 1) * 3) : 0) * .6f;
    if (glow > .01f) {
      int alpha = (int) (255 * Math.min(1, glow));
      p.setShader(new RadialGradient(cx, cy, s * 19, new int[]{Color.argb(alpha, 255, 205, 230), Color.argb((int) (alpha * .45f), 255, 190, 222), 0x00FFBEDE},
          new float[]{0, .6f, 1}, Shader.TileMode.CLAMP));
      p.setAlpha(255);
      canvas.drawRect(0, 0, W, H, p);
      p.setShader(null);
    }

    float out0 = clamp((finale - 1.9f) / 1.1f), out = out0 * out0 * (3 - 2 * out0);
    for (int i = leaves.size() - 1; i >= 0; i--) {
      Leaf f = leaves.get(i);
      f.age += dt;
      float size = f.size, x, y, la = Math.min(1, f.age * 5);
      if (f.frozen) {
        if (out0 >= 1) { leaves.remove(i); continue; }
        double ang = out * f.fa * 1.4;
        float z = (1 + (beat(finale) - 1) * 1.15f) * (1 + out * 3), dx = f.fx - cx, dy = f.fy - cy;
        x = cx + (float) (dx * Math.cos(ang) - dy * Math.sin(ang)) * z;
        y = cy + (float) (dx * Math.sin(ang) + dy * Math.cos(ang)) * z;
        f.turn += f.spin * dt * .25f;
        f.flip += f.flipSpeed * dt * .4f;
        size *= 1 + out * .7f;
        la = clamp(1 - (out - .3f) / .7f);
      } else {
        if (f.seek) {
          float wob = phase == 0 ? 14 * d : 0, swirl = together > .5f ? 0 : f.c;
          float ex = f.tx + (float) Math.sin(time * 3 + f.sway) * wob, ey = f.ty + (float) Math.cos(time * 2.3f + f.sway) * wob;
          float dx = ex - f.x, dy = ey - f.y;
          f.vx += (dx * f.k - dy * swirl - f.vx * 7) * dt;
          f.vy += (dy * f.k + dx * swirl - f.vy * 7) * dt;
        } else {
          if (phase != 3) f.vx += (-120 * d - f.vx) * .4f * dt;
          f.vy += (float) Math.sin(time * 2 + f.flip) * 30 * d * dt;
          f.vx *= 1 - .5f * dt;
        }
        f.x += f.vx * dt;
        f.y += f.vy * dt;
        f.turn += f.spin * dt;
        f.flip += f.flipSpeed * dt;
        x = f.x; y = f.y;
        if (!f.seek && (x < -70 * d || x > W + 120 * d || y < -100 * d || y > H + 60 * d)) { leaves.remove(i); continue; }
      }
      if (phase == 3) la = Math.min(la, shown * 2.5f);
      Gul.ciz(canvas, petal[f.kind], x, y, size, f.turn, f.flip, la, p, box);
    }

    if (phase == 2) {
      for (float[] ring : rings) {
        float age = finale - ring[0];
        if (age < 0 || age >= .9f) continue;
        float rad = s * (7 + age * 20);
        int al = (int) (255 * (1 - age / .9f) * .5f * ring[1]);
        p.setShader(new RadialGradient(cx, cy - s * 2, rad, new int[]{Color.argb(al, 255, 214, 234), Color.argb((int) (al * .55f), 255, 150, 200), 0x00FF96C8},
            new float[]{0, .55f, 1}, Shader.TileMode.CLAMP));
        p.setAlpha(255);
        canvas.drawRect(0, 0, W, H, p);
        p.setShader(null);
      }
      for (Bit h : hearts) {
        h.x += h.vx * dt; h.y += h.vy * dt; h.a -= dt * .7f;
        if (h.a <= 0) continue;
        q.setColor(0xFFFF5FA2); q.setAlpha((int) (255 * h.a));
        heartAt(canvas, h.x, h.y, h.s);
      }
      for (Bit k : sparks) {
        k.x += k.vx * dt; k.y += k.vy * dt; k.vx *= .97f; k.a -= dt * 1.3f;
        if (k.a <= 0) continue;
        q.setColor(Color.WHITE); q.setAlpha((int) (90 * k.a));
        canvas.drawCircle(k.x, k.y, k.s * 2.6f, q);
        q.setAlpha((int) (255 * k.a));
        canvas.drawCircle(k.x, k.y, k.s, q);
      }
      if (wash > 0 && veil > 0) { // ışık dalgası
        float rr = Math.max(1, wash * (float) Math.hypot(W, H) * .62f);
        int al = (int) (255 * veil);
        p.setShader(new RadialGradient(cx, cy, rr, new int[]{Color.argb(al, 255, 252, 254), Color.argb(al, 255, 232, 243), 0x00FFD6EA},
            new float[]{0, .7f, 1}, Shader.TileMode.CLAMP));
        p.setAlpha(255);
        canvas.drawCircle(cx, cy, rr, p);
        p.setShader(null);
      }
    }

    if (phase == 3 && shown < .03f || phase == 2 && veil <= 0) {
      post(() -> a.petalsDone(this));
      return;
    }
    postInvalidateOnAnimation();
  }
}
