package com.fisilti.app2;

import android.graphics.*;
import android.os.SystemClock;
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

  Gok(MesajActivity a) {
    super(a);
    d = a.u;
  }

  void hour(int h) { hour = h; invalidate(); }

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
    shown += (hour - shown) * k;
    night += ((ph == 0 ? 1 : 0) - night) * k;
    p.setStyle(Paint.Style.FILL);
    p.setColor(Color.BLACK);
    p.setShader(new LinearGradient(0, 0, w * .3f, h, color, null, Shader.TileMode.CLAMP));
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
      p.setShader(new LinearGradient(x, y, x + 46 * d, y - 23 * d, Color.WHITE, 0x00FFFFFF, Shader.TileMode.CLAMP));
      p.setAlpha((int) (255 * (float) Math.sin(shoot * Math.PI)));
      c.drawLine(x, y, x + 46 * d, y - 23 * d, p);
      p.setShader(null);
    }

    // güneş 06-18, ay 18-06 arasında soldan sağa yay çizer
    boolean sun = shown >= 5 && shown < 19;
    float way = sun ? (shown - 5) / 14f : ((shown + 24 - 19) % 24) / 10f;
    float ox = w * (.1f + .8f * way), oy = h * .66f - (float) Math.sin(way * Math.PI) * h * .5f, r = 17 * d;
    float pulse = 1 + .08f * (float) Math.sin(t * 2.2f);
    p.setColor(Color.BLACK);
    p.setShader(new RadialGradient(ox, oy, r * 3.2f * pulse, sun ? 0xAAFFF3C0 : 0x77DCD2FF, 0x00FFFFFF, Shader.TileMode.CLAMP));
    c.drawCircle(ox, oy, r * 3.2f * pulse, p);
    p.setShader(null);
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
      path.rewind();
      path.addCircle(x, y, size, Path.Direction.CW);
      path.addCircle(x + size * 1.1f, y - size * .45f, size * 1.15f, Path.Direction.CW);
      path.addCircle(x + size * 2.3f, y, size * .9f, Path.Direction.CW);
      path.addRoundRect(x - size * .7f, y, x + size * 3f, y + size, size, size, Path.Direction.CW);
      c.drawPath(path, p);
    }

    hill(c, w, h, .76f, 12, 0x55FFFFFF, 0);
    hill(c, w, h, .84f, 9, night > .5f ? 0x772A1550 : 0x77FF8FBE, 2.2f);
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

  private void hill(Canvas c, float w, float h, float base, float amp, int tint, float shift) {
    path.rewind();
    path.moveTo(0, h);
    for (int i = 0; i <= 24; i++) {
      float x = w * i / 24f;
      path.lineTo(x, h * base + (float) Math.sin(i / 24f * 6.8f + shift) * amp * d);
    }
    path.lineTo(w, h);
    path.close();
    p.setColor(tint);
    c.drawPath(path, p);
  }
}
