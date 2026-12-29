package com.fisilti.app2;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import java.util.ArrayList;
import java.util.Random;

/**
 * Sesli aramanın sinema sahnesi: sevgilinin fotoğrafındaki renkler iki yandan ışır;
 * biri konuşunca fotoğrafın çevresinde dalgalar ve parıltılar çıkar, susunca durur.
 */
final class Sahne extends View {
  private final float u;
  private final int left, right;
  private final View face;
  private final Paint p = new Paint(1), wave = new Paint(1);
  private final Path path = new Path();
  private final Random random = new Random();
  private final ArrayList<float[]> rings = new ArrayList<>(), bits = new ArrayList<>(); // {yaş, güç, renk} - {x, y, vx, vy, can, renk}
  private RadialGradient glowL, glowR, halo;
  private LinearGradient shade;
  private float them, me, themGoal, meGoal, time, sinceRing, ringing;
  private long last = SystemClock.uptimeMillis();
  boolean calling; // henüz açılmadı: yumuşak halkalar

  Sahne(Context c, Bitmap photo, int accent, float u, View face) {
    super(c);
    this.u = u;
    this.face = face;
    int l = average(photo, 0f, .36f), r = average(photo, .64f, 1f);
    left = l == 0 ? Ui.mix(accent, Color.WHITE, .15f) : lively(l);
    right = r == 0 ? Ui.mix(accent, 0xFF7B2FF7, .35f) : lively(r);
  }

  private static int average(Bitmap b, float from, float to) {
    if (b == null) return 0;
    long r = 0, g = 0, bl = 0, n = 0;
    for (int y = 0; y < b.getHeight(); y += 3)
      for (int x = (int) (b.getWidth() * from); x < b.getWidth() * to; x += 3) {
        int c = b.getPixel(x, y);
        if (Color.alpha(c) < 200) continue;
        r += Color.red(c); g += Color.green(c); bl += Color.blue(c); n++;
      }
    return n == 0 ? 0 : Color.rgb((int) (r / n), (int) (g / n), (int) (bl / n));
  }

  private static int lively(int c) {
    float[] hsv = new float[3];
    Color.colorToHSV(c, hsv);
    hsv[1] = Math.min(1, hsv[1] * 1.3f);
    hsv[2] = Math.max(.45f, Math.min(1, hsv[2] * 1.15f));
    return Color.HSVToColor(hsv);
  }

  /** 0-1 arası ses seviyeleri. */
  void level(double their, double mine) {
    float t = shape(their), m = shape(mine);
    boolean seen = getVisibility() == VISIBLE; // gizliyken parçacık biriktirme
    if (seen && t - themGoal > .22f) burst(t, left);
    if (seen && m - meGoal > .22f) burst(m * .7f, right);
    themGoal = t;
    meGoal = m;
  }

  private static float shape(double v) { return v < .012 ? 0 : (float) Math.min(1, Math.sqrt(v) * 1.5); }

  private void burst(float power, int color) {
    rings.add(new float[]{0, power, color});
    float cx = centerX(), cy = centerY();
    for (int i = 0; i < 6 + power * 12; i++) {
      float an = random.nextFloat() * 6.283f, sp = (60 + random.nextFloat() * 160 * power) * u;
      bits.add(new float[]{cx + (float) Math.cos(an) * 74 * u, cy + (float) Math.sin(an) * 74 * u,
          (float) Math.cos(an) * sp, (float) Math.sin(an) * sp, 1, color});
    }
  }

  private float centerX() { return getWidth() / 2f; }

  private float centerY() {
    if (face == null || face.getHeight() == 0) return getHeight() * .36f;
    int[] a = new int[2], b = new int[2];
    face.getLocationInWindow(a);
    getLocationInWindow(b);
    return a[1] - b[1] + face.getHeight() / 2f;
  }

  private static int clear(int c) { return c & 0x00FFFFFF; }
  private static int alpha(int c, int a) { return clear(c) | a << 24; }

  @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
    float r = Math.max(w, h) * .62f;
    glowL = new RadialGradient(0, 0, r, new int[]{alpha(left, 230), alpha(left, 90), clear(left)}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP);
    glowR = new RadialGradient(0, 0, r, new int[]{alpha(right, 230), alpha(right, 90), clear(right)}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP);
    int mid = Ui.mix(left, right, .5f);
    halo = new RadialGradient(0, 0, 150 * u, new int[]{alpha(mid, 0), alpha(Ui.mix(mid, Color.WHITE, .4f), 170), clear(mid)},
        new float[]{.38f, .5f, 1}, Shader.TileMode.CLAMP);
    shade = new LinearGradient(0, 0, 0, h, new int[]{0xB0000000, 0x00000000, 0x00000000, 0xC8000000}, new float[]{0, .22f, .66f, 1}, Shader.TileMode.CLAMP);
  }

  @Override protected void onDraw(Canvas c) {
    int W = getWidth(), H = getHeight();
    if (W == 0 || glowL == null) return;
    long now = SystemClock.uptimeMillis();
    float dt = Math.min(.05f, (now - last) / 1000f);
    last = now;
    time += dt;
    them += (themGoal - them) * Math.min(1, dt * 14);
    me += (meGoal - me) * Math.min(1, dt * 14);

    c.drawColor(Ui.mix(Ui.mix(left, right, .5f), Color.BLACK, .78f));
    p.setColor(Color.BLACK);
    float drift = (float) Math.sin(time * .35f) * 26 * u;
    glow(c, glowL, -20 * u + drift, H * .34f - drift, 1 + them * .12f);
    glow(c, glowR, W + 20 * u - drift, H * .6f + drift, 1 + them * .12f);
    p.setShader(shade);
    c.drawRect(0, 0, W, H, p);

    float cx = centerX(), cy = centerY();
    p.setShader(halo);
    p.setAlpha((int) (255 * (.5f + .5f * Math.max(them, me * .6f))));
    c.save();
    c.translate(cx, cy);
    float s = 1 + them * .25f + (calling ? .05f * (float) Math.sin(time * 3.2f) : 0);
    c.scale(s, s);
    c.drawCircle(0, 0, 150 * u, p);
    c.restore();
    p.setShader(null);
    p.setAlpha(255);

    wave.setStyle(Paint.Style.STROKE);
    if (calling) {
      ringing += dt;
      if (ringing > 1.15f) { ringing = 0; rings.add(new float[]{0, .5f, Color.WHITE}); }
    }
    if (them > .3f && (sinceRing += dt) > .42f) { sinceRing = 0; rings.add(new float[]{0, them * .8f, left}); }
    blob(c, cx, cy, them, left, 0);
    blob(c, cx, cy, them * .8f, Ui.mix(left, Color.WHITE, .55f), 2.1f);
    blob(c, cx, cy, them * .65f, right, 4.2f);
    blob(c, cx, cy, me * .45f, Color.WHITE, 1.2f); // benim sesim: ince beyaz dalga

    for (int i = rings.size() - 1; i >= 0; i--) {
      float[] r = rings.get(i);
      r[0] += dt;
      float t = r[0] / 1.4f;
      if (t >= 1) { rings.remove(i); continue; }
      float e = 1 - (1 - t) * (1 - t);
      wave.setStrokeWidth((1 + 4 * (1 - t) * r[1]) * u);
      wave.setColor((int) r[2]);
      wave.setAlpha((int) (200 * (1 - t) * Math.min(1, r[1] + .25f)));
      c.drawCircle(cx, cy, (76 + e * (70 + 90 * r[1])) * u, wave);
    }
    for (int i = bits.size() - 1; i >= 0; i--) {
      float[] b = bits.get(i);
      b[4] -= dt * 1.1f;
      if (b[4] <= 0) { bits.remove(i); continue; }
      b[0] += b[2] * dt; b[1] += b[3] * dt; b[2] *= .95f; b[3] *= .95f;
      p.setColor(Ui.mix((int) b[5], Color.WHITE, .5f));
      p.setAlpha((int) (255 * b[4]));
      c.drawCircle(b[0], b[1], (1 + 2.6f * b[4]) * u, p);
    }
    if (isShown()) postInvalidateOnAnimation();
  }

  private void glow(Canvas c, Shader s, float x, float y, float scale) {
    p.setShader(s);
    c.save();
    c.translate(x, y);
    c.scale(scale, scale);
    float r = Math.max(getWidth(), getHeight()) * .62f;
    c.drawCircle(0, 0, r, p);
    c.restore();
    p.setShader(null);
  }

  /** Sesle dalgalanan halka; ses yoksa hiç çizilmez. */
  private void blob(Canvas c, float cx, float cy, float v, int color, float shift) {
    if (v < .03f) return;
    path.rewind();
    for (int i = 0; i <= 72; i++) {
      double an = i * Math.PI * 2 / 72;
      double k = Math.sin(an * 5 + time * 7 + shift) * .55 + Math.sin(an * 8 - time * 9 + shift * 2) * .3 + Math.sin(an * 3 + time * 4) * .35;
      float r = (float) (80 + v * 20 + k * v * 15) * u;
      float x = cx + (float) Math.cos(an) * r, y = cy + (float) Math.sin(an) * r;
      if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
    }
    wave.setStrokeWidth((2 + 3 * v) * u);
    wave.setColor(color);
    wave.setAlpha((int) (90 + 165 * v));
    c.drawPath(path, wave);
  }

  /** Küçük pencerenin zemini: fotoğraftaki renklerin koyusu. */
  android.graphics.drawable.GradientDrawable back(float radius) {
    android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(
        android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[]{Ui.mix(left, Color.BLACK, .5f), Ui.mix(right, Color.BLACK, .66f)});
    g.setCornerRadius(radius);
    return g;
  }

  /** Küçük penceredeki fotoğraf: konuşulunca çevresi fotoğrafın renkleriyle parlar. */
  final class Halka extends FrameLayout {
    private final View photo;
    private final Paint q = new Paint(1);
    private final RectF oval = new RectF();
    private RadialGradient a1, a2;
    private SweepGradient sweep;
    private float v, t;
    private long before = SystemClock.uptimeMillis();

    Halka(Context c, View photo) {
      super(c);
      this.photo = photo;
      setWillNotDraw(false);
      addView(photo);
    }

    /** Fotoğraf çapını ayarlar, görünümün gereken kenarını döndürür. */
    int face(int size) {
      photo.setLayoutParams(new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
      return Math.round(size * 1.6f);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
      float r = Math.max(1, w * .36f);
      a1 = new RadialGradient(0, 0, r, new int[]{alpha(left, 255), alpha(left, 150), clear(left)}, new float[]{0, .55f, 1}, Shader.TileMode.CLAMP);
      a2 = new RadialGradient(0, 0, r, new int[]{alpha(right, 255), alpha(right, 150), clear(right)}, new float[]{0, .55f, 1}, Shader.TileMode.CLAMP);
      int light1 = Ui.mix(left, Color.WHITE, .3f), light2 = Ui.mix(right, Color.WHITE, .3f);
      sweep = new SweepGradient(w / 2f, h / 2f, new int[]{light2, light1, light1, light2, light2}, new float[]{0, .25f, .6f, .85f, 1});
    }

    @Override protected void onDraw(Canvas c) {
      if (a1 == null) return;
      long now = SystemClock.uptimeMillis();
      float dt = Math.min(.05f, (now - before) / 1000f);
      before = now;
      t += dt;
      float goal = calling ? .3f + .2f * (float) Math.sin(t * 3.2f) : Math.max(themGoal, meGoal * .8f);
      v += (goal - v) * Math.min(1, dt * 14);
      float cx = getWidth() / 2f, cy = getHeight() / 2f, r = getWidth() / 3.2f;
      // iki yandan ışıma
      float shift = r * .42f, turn = t * 2.2f, big = .85f + v * .5f;
      for (int i = 0; i < 2; i++) {
        float sign = i == 0 ? -1 : 1;
        c.save();
        c.translate(cx + sign * shift * (float) Math.cos(turn * .5f), cy + sign * shift * (float) Math.sin(turn * .5f));
        c.scale(big, big);
        q.setStyle(Paint.Style.FILL);
        q.setShader(i == 0 ? a1 : a2);
        q.setAlpha((int) (255 * Math.min(1, .25f + v)));
        c.drawCircle(0, 0, getWidth() * .36f, q);
        c.restore();
      }
      q.setShader(sweep);
      q.setStyle(Paint.Style.STROKE);
      for (int i = 0; i < 2; i++) {
        float rad = r + (2.5f + i * 5) * u + v * (2 + i * 4) * u + (i == 1 ? (float) Math.sin(t * 11) * v * 2 * u : 0);
        q.setStrokeWidth((i == 0 ? 2 + 2.5f * v : 1.5f) * u);
        q.setAlpha((int) (i == 0 ? 170 + 85 * v : 230 * v));
        oval.set(cx - rad, cy - rad, cx + rad, cy + rad);
        c.drawOval(oval, q);
      }
      q.setShader(null);
      if (isShown()) postInvalidateOnAnimation();
    }
  }
}
