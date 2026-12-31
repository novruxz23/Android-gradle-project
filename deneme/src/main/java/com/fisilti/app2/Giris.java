package com.fisilti.app2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/** Giriş ekranının elde çizilen parçaları. */
final class Giris {
  private Giris() { }

  private static void heart(Canvas c, Path path, Paint p, float x, float y, float s) {
    path.rewind();
    path.moveTo(x, y + s * .85f);
    path.cubicTo(x - s * 1.5f, y - s * .1f, x - s * .7f, y - s * 1.15f, x, y - s * .4f);
    path.cubicTo(x + s * .7f, y - s * 1.15f, x + s * 1.5f, y - s * .1f, x, y + s * .85f);
    c.drawPath(path, p);
  }

  /** Arka plan: yavaşça gezinen renkli ışıklar ve aşağıdan yükselen kalpler. */
  static final class Gokyuzu extends View {
    private final Ui ui;
    private final Paint p = new Paint(1);
    private final Path path = new Path();
    private final float[][] bits = new float[22][4];
    private Shader[] lights;

    Gokyuzu(Context c, Ui ui) {
      super(c);
      this.ui = ui;
      for (float[] b : bits) for (int i = 0; i < 4; i++) b[i] = (float) Math.random();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { lights = null; }

    @Override protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight(), u = ui.u;
      if (w == 0) return;
      p.setShader(new LinearGradient(0, 0, w * .4f, h, Ui.mix(ui.accent, 0xFFFFFFFF, .45f), Ui.mix(ui.accent, 0xFF5B1E6E, .45f), Shader.TileMode.CLAMP));
      p.setColor(0xFF000000);
      c.drawRect(0, 0, w, h, p);
      if (lights == null) {
        int[] colors = {0xFFFFE1F0, 0xFFB98CFF, 0xFFFF7FB2};
        lights = new Shader[3];
        for (int i = 0; i < 3; i++) lights[i] = new RadialGradient(0, 0, w * .75f, new int[]{colors[i] & 0x00FFFFFF | 0xB0000000, colors[i] & 0x00FFFFFF},
            null, Shader.TileMode.CLAMP);
      }
      double t = SystemClock.uptimeMillis() / 1000.0;
      for (int i = 0; i < 3; i++) {
        float x = w * (.5f + .42f * (float) Math.sin(t * .23 + i * 2.1)), y = h * (.18f + .32f * i + .08f * (float) Math.cos(t * .31 + i));
        c.save();
        c.translate(x, y);
        p.setShader(lights[i]);
        c.drawCircle(0, 0, w * .75f, p);
        c.restore();
      }
      p.setShader(null);
      for (float[] b : bits) {
        float q = (float) ((t * (.035 + b[2] * .05) + b[1]) % 1);
        float x = b[0] * w + (float) Math.sin(t * 1.2 + b[3] * 6.28) * 14 * u, y = h * (1.05f - q * 1.15f);
        p.setColor(Ui.alpha(0xFFFFFFFF, .5f * (float) Math.sin(q * Math.PI)));
        heart(c, path, p, x, y, (4 + b[3] * 9) * u);
      }
      postInvalidateDelayed(33);
    }
  }

  /** İki yuvarlak birbirine yaklaşır, ortada kalp atar. */
  static final class Iki extends View {
    private final Ui ui;
    private final Paint p = new Paint(1);
    private final Path path = new Path();
    private final long born = SystemClock.uptimeMillis();

    Iki(Context c, Ui ui) { super(c); this.ui = ui; }

    @Override protected void onDraw(Canvas c) {
      float u = ui.u, cx = getWidth() / 2f, cy = getHeight() / 2f;
      long now = SystemClock.uptimeMillis();
      float in = Math.max(0, Math.min(1, (now - born - 200) / 900f));
      in = 1 - (1 - in) * (1 - in) * (1 - in);
      float apart = (64 + 70 * (1 - in)) * u, bob = (float) Math.sin(now / 700.0) * 3 * u;
      // aralarındaki kesik çizgili yay
      p.setStyle(Paint.Style.FILL);
      for (int i = 1; i < 14; i++) {
        float q = i / 14f, x = cx - apart + 2 * apart * q, y = cy - (float) Math.sin(q * Math.PI) * 34 * u;
        float wave = .5f + .5f * (float) Math.sin(now / 160.0 - i * .8);
        p.setColor(Ui.alpha(0xFFFFFFFF, (.35f + .65f * wave) * in));
        c.drawCircle(x, y, (1.6f + 1.2f * wave) * u, p);
      }
      for (int side = -1; side <= 1; side += 2) {
        float x = cx + side * apart, y = cy + side * bob;
        p.setColor(0x40FFFFFF);
        c.drawCircle(x, y, 34 * u, p);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(x, y, 27 * u, p);
        p.setColor(side < 0 ? ui.accent : Ui.mix(ui.accent, 0xFF9B5CFF, .6f));
        c.drawCircle(x, y - 7 * u, 8 * u, p);
        c.save();
        c.clipRect(x - 20 * u, y, x + 20 * u, y + 19 * u);
        c.drawOval(new RectF(x - 15 * u, y + 4 * u, x + 15 * u, y + 34 * u), p);
        c.restore();
      }
      float s = (float) (now % 1100) / 1100f;
      float beat = 1 + .22f * (float) (Math.max(0, Math.sin(s * 12.5)) * Math.max(0, 1 - s * 2));
      p.setColor(Ui.alpha(0xFFFFFFFF, .35f * (1 - s) * in));
      heart(c, path, p, cx, cy - 4 * u, (20 + 24 * s) * u);
      p.setColor(Ui.alpha(0xFFFFFFFF, in));
      heart(c, path, p, cx, cy - 4 * u, 19 * u * beat);
      p.setColor(Ui.alpha(ui.accent, in));
      heart(c, path, p, cx, cy - 4 * u, 12 * u * beat);
      postInvalidateOnAnimation();
    }
  }

  /** Altı haneli kod kutuları; rakamlar sırayla zıplayarak yerine oturur. */
  static final class Haneler extends View {
    private final Ui ui;
    private final Paint p = new Paint(1);
    private final RectF r = new RectF();
    private String text = "";
    private final long[] at = new long[6];
    /** true: yazı yazılıyor, sıradaki kutu yanıp söner. */
    boolean typing;

    Haneler(Context c, Ui ui) { super(c); this.ui = ui; }

    void set(String s) {
      long now = SystemClock.uptimeMillis();
      for (int i = 0; i < Math.min(6, s.length()); i++)
        if (i >= text.length() || text.charAt(i) != s.charAt(i)) at[i] = now + (s.length() - text.length() > 1 ? i * 80 : 0);
      text = s;
      setContentDescription(s);
      invalidate();
    }

    @Override protected void onDraw(Canvas c) {
      float u = ui.u, gap = 6 * u, w = Math.min((getWidth() - 5 * gap) / 6f, 44 * u), h = getHeight() - 4 * u;
      float left = (getWidth() - 6 * w - 5 * gap) / 2;
      long now = SystemClock.uptimeMillis();
      boolean more = false;
      for (int i = 0; i < 6; i++) {
        boolean full = i < text.length(), next = typing && hasFocusHint && i == text.length();
        r.set(left + i * (w + gap), 2 * u, left + i * (w + gap) + w, 2 * u + h);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.mix(ui.surf, ui.accent, full ? .24f : .1f));
        c.drawRoundRect(r, 13 * u, 13 * u, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth((next ? 2.5f : 1.3f) * u);
        p.setColor(next ? Ui.alpha(ui.accent, .55f + .45f * (float) Math.sin(now / 220.0)) : Ui.alpha(ui.accent, full ? .75f : .3f));
        c.drawRoundRect(r, 13 * u, 13 * u, p);
        more |= next;
        p.setStyle(Paint.Style.FILL);
        if (!full) {
          p.setColor(Ui.alpha(ui.fg, .25f));
          c.drawCircle(r.centerX(), r.centerY(), 3 * u, p);
          continue;
        }
        float q = Math.max(0, Math.min(1, (now - at[i]) / 340f));
        if (q < 1) more = true;
        float k = q - 1, s = q == 0 ? 0 : 1 + k * k * (2.7f * k + 1.7f);
        p.setColor(ui.fg);
        p.setTypeface(ui.black);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(Math.max(.1f, 27 * u * s));
        c.drawText(String.valueOf(text.charAt(i)), r.centerX(), r.centerY() + 9.5f * u * s, p);
      }
      if (more) postInvalidateOnAnimation();
    }

    boolean hasFocusHint;
    void focus(boolean on) { hasFocusHint = on; invalidate(); }
  }
}
