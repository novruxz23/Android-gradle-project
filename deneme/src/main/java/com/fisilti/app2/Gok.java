package com.fisilti.app2;

import android.graphics.*;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** Canlı gökyüzü: seçilen saate göre güneş / ay yay çizer, renkler yumuşakça geçer. */
final class Gok extends View {
  private static final int[][] SKY = {
      {0xFF140F3D, 0xFF3B2168, 0xFF8A3B7F}, {0xFFFF9EC4, 0xFFFFC09A, 0xFFFFE7B3},
      {0xFF62B8FF, 0xFFB7A6FF, 0xFFFFC1DD}, {0xFF5B41AC, 0xFFE0609C, 0xFFFFAB7A}};
  private final Paint p = new Paint(1);
  private final Path path = new Path();
  private final float d;
  private final int[] color = SKY[1].clone();
  private float hour = 7, shown = 7, night;
  private long last;
  private Shader back;
  private final int[] painted = new int[3];
  private Bitmap glowSun, glowMoon, cloud, hillFar, hillNear;
  private final Rect src = new Rect();
  private final RectF dst = new RectF();
  private float orbX, orbY, downX, downY, lastX, dragged;
  private boolean dragging;
  java.util.function.IntConsumer picked; // sürüklenen saat, gece yarısından dakika

  Gok(MesajActivity a) {
    super(a);
    d = a.u;
  }

  void time(float h) {
    if (dragging) return; // sürüklerken parmak belirler
    hour = h;
    invalidate();
  }

  @Override public boolean onTouchEvent(MotionEvent e) {
    float x = e.getX(), y = e.getY();
    int act = e.getActionMasked();
    if (act == MotionEvent.ACTION_DOWN) {
      downX = lastX = x; downY = y;
      dragging = false;
      if (Math.hypot(x - orbX, y - orbY) < 48 * d) grab();
    } else if (act == MotionEvent.ACTION_MOVE) {
      float slop = 8 * d;
      if (!dragging && Math.abs(x - downX) > slop && Math.abs(x - downX) > Math.abs(y - downY)) grab();
      if (dragging) {
        boolean sun = dragged >= 5 && dragged < 19;
        dragged = (dragged + (x - lastX) / (.8f * getWidth()) * (sun ? 14 : 10) + 24) % 24; // top parmağın altında kalır
        int minutes = Math.round(dragged * 12) * 5 % 1440;
        hour = shown = dragged;
        if (picked != null) picked.accept(minutes);
        invalidate();
      }
      lastX = x;
    } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) dragging = false;
    return true;
  }

  private void grab() {
    dragging = true;
    dragged = shown;
    getParent().requestDisallowInterceptTouchEvent(true);
    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
  }

  private static Bitmap glow(int size, int tint) {
    Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
    Paint g = new Paint(1);
    g.setShader(new RadialGradient(size / 2f, size / 2f, size / 2f, tint, tint & 0x00FFFFFF, Shader.TileMode.CLAMP));
    new Canvas(b).drawCircle(size / 2f, size / 2f, size / 2f, g);
    return b;
  }

  /** Bulut ve tepeler bir kez çizilip saklanır: her karede yeniden hesaplamak kasıyordu. */
  @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
    if (w <= 0 || h <= 0) return;
    glowSun = glow(128, 0xAAFFF3C0);
    glowMoon = glow(128, 0x77DCD2FF);
    float s = 20 * d;
    cloud = Bitmap.createBitmap((int) (s * 4.4f), (int) (s * 2.8f), Bitmap.Config.ALPHA_8);
    Canvas c = new Canvas(cloud);
    Paint ink = new Paint(1);
    Path shape = new Path();
    float x = s * .9f, y = s * 1.55f;
    shape.addCircle(x, y, s * .9f, Path.Direction.CW);
    shape.addCircle(x + s * 1.1f, y - s * .45f, s * 1.1f, Path.Direction.CW);
    shape.addCircle(x + s * 2.3f, y, s * .85f, Path.Direction.CW);
    shape.addRoundRect(x - s * .8f, y, x + s * 3.3f, y + s, s, s, Path.Direction.CW);
    c.drawPath(shape, ink);
    hillFar = hill(w, h, .76f, 12, 0);
    hillNear = hill(w, h, .84f, 9, 2.2f);
  }

  private static int phase(float h) { return h >= 5 && h < 11 ? 1 : h >= 11 && h < 17 ? 2 : h >= 17 && h < 21 ? 3 : 0; }

  private static float rnd(int i, int k) {
    float v = (float) Math.sin(i * 127.1 + k * 311.7) * 43758.5f;
    return v - (float) Math.floor(v);
  }

  @Override protected void onDraw(Canvas c) {
    long now = SystemClock.uptimeMillis();
    float dt = last == 0 ? 0 : Math.min(.1f, (now - last) / 1000f), k = 1 - (float) Math.exp(-dt * 5);
    last = now;
    float w = getWidth(), h = getHeight(), t = (now % 600_000) / 1000f;
    int ph = phase(hour);
    for (int i = 0; i < 3; i++) color[i] = Ui.mix(color[i], SKY[ph][i], k);
    shown = (shown + (((hour - shown) % 24 + 36) % 24 - 12) * k + 24) % 24; // gece yarısından kısa yoldan
    night += ((ph == 0 ? 1 : 0) - night) * k;
    p.setStyle(Paint.Style.FILL);
    p.setColor(Color.BLACK);
    if (back == null || painted[0] != color[0] || painted[1] != color[1] || painted[2] != color[2]) {
      System.arraycopy(color, 0, painted, 0, 3);
      back = new LinearGradient(0, 0, w * .3f, h, painted.clone(), null, Shader.TileMode.CLAMP);
    }
    p.setShader(back);
    c.drawRect(0, 0, w, h, p);
    p.setShader(null);

    p.setColor(Color.WHITE);
    for (int i = 0; i < 34; i++) { // yıldızlar
      float tw = .5f + .5f * (float) Math.sin(t * (1.5f + rnd(i, 1) * 3) + i);
      p.setAlpha((int) (235 * night * tw));
      c.drawCircle(rnd(i, 2) * w, rnd(i, 3) * h * .72f, (.6f + rnd(i, 4) * 1.3f) * d, p);
    }
    float shoot = (t % 5.5f) / .9f; // kayan yıldız
    if (night > .5f && shoot < 1) {
      float x = w * (.95f - .6f * shoot), y = h * (.08f + .3f * shoot);
      p.setStrokeWidth(2 * d);
      p.setStrokeCap(Paint.Cap.ROUND);
      for (int i = 0; i < 4; i++) { // sönen kuyruk
        p.setAlpha((int) (255 * (float) Math.sin(shoot * Math.PI) * (1 - i * .25f)));
        c.drawLine(x + i * 12 * d, y - i * 6 * d, x + (i + 1) * 12 * d, y - (i + 1) * 6 * d, p);
      }
    }

    // güneş 06-18, ay 18-06 arasında soldan sağa yay çizer
    boolean sun = shown >= 5 && shown < 19;
    float way = sun ? (shown - 5) / 14f : ((shown + 24 - 19) % 24) / 10f;
    float ox = w * (.1f + .8f * way), oy = h * .66f - (float) Math.sin(way * Math.PI) * h * .5f, r = 17 * d;
    float pulse = 1 + .08f * (float) Math.sin(t * 2.2f);
    orbX = ox; orbY = oy;
    if (dragging) pulse = 1.25f;
    float gr = r * 3.2f * pulse;
    dst.set(ox - gr, oy - gr, ox + gr, oy + gr);
    p.setColor(Color.BLACK);
    c.drawBitmap(sun ? glowSun : glowMoon, null, dst, p);
    if (sun) {
      p.setColor(0xCCFFF0A8);
      p.setStrokeWidth(3 * d);
      p.setStrokeCap(Paint.Cap.ROUND);
      for (int i = 0; i < 10; i++) {
        double an = i * Math.PI / 5 + t * .35;
        float from = r * 1.35f, to = r * (1.7f + (i % 2) * .25f) * pulse;
        c.drawLine(ox + (float) Math.cos(an) * from, oy + (float) Math.sin(an) * from, ox + (float) Math.cos(an) * to, oy + (float) Math.sin(an) * to, p);
      }
      p.setColor(0xFFFFE066);
      c.drawCircle(ox, oy, r, p);
      p.setColor(0x66FF7FA8); // yanaklar
      c.drawCircle(ox - r * .55f, oy + r * .2f, r * .2f, p);
      c.drawCircle(ox + r * .55f, oy + r * .2f, r * .2f, p);
      face(c, ox, oy, r, 0xFF9A5B00);
    } else {
      p.setColor(0xFFFFF4D6);
      c.drawCircle(ox, oy, r, p);
      p.setColor(0x33B59A6A);
      c.drawCircle(ox - r * .4f, oy - r * .35f, r * .2f, p);
      c.drawCircle(ox + r * .45f, oy + r * .4f, r * .14f, p);
      face(c, ox, oy, r, 0xFF6B5A8E);
      p.setColor(Color.WHITE); // uyuyan ayın "z"leri
      p.setTextSize(12 * d);
      p.setFakeBoldText(true);
      for (int i = 0; i < 3; i++) {
        float q = (t * .4f + i / 3f) % 1;
        p.setAlpha((int) (220 * (float) Math.sin(q * Math.PI)));
        c.drawText("z", ox + r + q * 22 * d, oy - r * .4f - q * 26 * d, p);
      }
    }

    for (int i = 0; i < 4; i++) { // süzülen bulutlar
      float size = (13 + rnd(i, 5) * 9) * d, span = w + size * 8;
      float x = (rnd(i, 6) * span + t * (7 + i * 4) * d) % span - size * 4, y = h * (.14f + .14f * i);
      p.setColor(Color.WHITE);
      p.setAlpha((int) (95 - 60 * night));
      float scale = size / (20 * d);
      dst.set(x, y - cloud.getHeight() * scale / 2, x + cloud.getWidth() * scale, y + cloud.getHeight() * scale / 2);
      c.drawBitmap(cloud, null, dst, p);
    }

    p.setColor(0x55FFFFFF);
    c.drawBitmap(hillFar, 0, h - hillFar.getHeight(), p);
    p.setColor(night > .5f ? 0x772A1550 : 0x77FF8FBE);
    c.drawBitmap(hillNear, 0, h - hillNear.getHeight(), p);
    if (isShown()) postInvalidateDelayed(33);
  }

  private void face(Canvas c, float x, float y, float r, int ink) {
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(1.8f * d);
    p.setColor(ink);
    c.drawArc(x - r * .5f, y - r * .25f, x - r * .15f, y + r * .1f, 200, 140, false, p);
    c.drawArc(x + r * .15f, y - r * .25f, x + r * .5f, y + r * .1f, 200, 140, false, p);
    c.drawArc(x - r * .25f, y, x + r * .25f, y + r * .42f, 20, 140, false, p);
    p.setStyle(Paint.Style.FILL);
  }

  private Bitmap hill(int w, int h, float base, float amp, float shift) {
    float top = h * base - amp * d - 2;
    Bitmap b = Bitmap.createBitmap(w, Math.max(1, (int) (h - top)), Bitmap.Config.ALPHA_8);
    Path shape = new Path();
    shape.moveTo(0, b.getHeight());
    for (int i = 0; i <= 24; i++) shape.lineTo(w * i / 24f, h * base - top + (float) Math.sin(i / 24f * 6.8f + shift) * amp * d);
    shape.lineTo(w, b.getHeight());
    shape.close();
    new Canvas(b).drawPath(shape, new Paint(1));
    return b;
  }
}
