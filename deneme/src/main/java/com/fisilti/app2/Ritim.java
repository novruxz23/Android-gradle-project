package com.fisilti.app2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * Şarkının ritmine göre hareket eden görsel. Ses izleme izni gerekmesin diye her şarkının bas / orta / tiz
 * şiddeti önceden çıkarılmıştır (assets/muzik/N.ritim, 50 ms'de 3 bayt). Yalnızca panel açıkken çizilir.
 */
final class Ritim extends View {
  private final Muzik m;
  private final Ui ui;
  private final View cover;
  private final boolean rings;
  private final float u;
  private final Paint p = new Paint(1);
  private final RectF box = new RectF();
  private int song = -1;
  private byte[] data;
  private final float[] level = new float[3], born = {-1, -1, -1, -1};
  private final float[] bars = new float[25];
  private float lastBass;
  private long lastBeat, seen, mark;

  /** rings: kapağın arkasındaki dalgalar; değilse çubuklar. cover: vuruşta büyüyen kapak (yalnız dalgalarda). */
  Ritim(Context c, Muzik m, Ui ui, float u, View cover, boolean rings) {
    super(c);
    this.m = m;
    this.ui = ui;
    this.u = u;
    this.cover = cover;
    this.rings = rings;
  }

  private void load() {
    song = m.index;
    data = null;
    try (InputStream in = getContext().getAssets().open("muzik/" + song + ".ritim")) {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buf = new byte[4096];
      for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
      data = out.toByteArray();
    } catch (Exception e) { }
  }

  private float at(float frame, int band) {
    int i = (int) frame, last = data.length / 3 - 1;
    if (last < 0) return 0;
    float q = frame - i;
    int a = Math.max(0, Math.min(last, i)), b = Math.max(0, Math.min(last, i + 1));
    return ((data[a * 3 + band] & 255) * (1 - q) + (data[b * 3 + band] & 255) * q) / 255f;
  }

  @Override protected void onDraw(Canvas c) {
    if (song != m.index) load();
    boolean on = m.playing() && data != null;
    long now = SystemClock.uptimeMillis();
    int pos = on ? m.position() : 0;
    // MediaPlayer konumu kaba adımlarla ilerler; arayı saatle tamamla
    if (pos != seen) { seen = pos; mark = now; }
    float frame = (pos + (on ? Math.min(120, now - mark) : 0)) / 50f;
    for (int b = 0; b < 3; b++) {
      float goal = on ? at(frame, b) : 0;
      level[b] += (goal - level[b]) * (goal > level[b] ? .6f : .16f);
    }
    boolean still = level[0] + level[1] + level[2] < .02f;
    float w = getWidth(), h = getHeight();
    if (rings) {
      float bass = on ? at(frame, 0) : 0;
      if (bass > .45f && bass - lastBass > .09f && now - lastBeat > 260) {
        lastBeat = now;
        for (int i = 0; i < born.length; i++) if (born[i] < 0) { born[i] = now; break; }
      }
      lastBass = bass;
      float half = cover.getWidth() / 2f, cx = w / 2, cy = h / 2;
      p.setStyle(Paint.Style.FILL);
      p.setColor(Ui.alpha(ui.accent, .1f + .22f * level[0]));
      float glow = half + (5 + 13 * level[0]) * u;
      box.set(cx - glow, cy - glow, cx + glow, cy + glow);
      if (level[0] > .02f) c.drawRoundRect(box, 34 * u, 34 * u, p);
      p.setStyle(Paint.Style.STROKE);
      for (int i = 0; i < born.length; i++) {
        if (born[i] < 0) continue;
        float q = (now - born[i]) / 750f;
        if (q >= 1) { born[i] = -1; continue; }
        still = false;
        float r = half + q * 46 * u;
        p.setStrokeWidth((3.5f - 2.5f * q) * u);
        p.setColor(Ui.alpha(ui.accent, .7f * (1 - q)));
        box.set(cx - r, cy - r, cx + r, cy + r);
        c.drawRoundRect(box, 26 * u + q * 40 * u, 26 * u + q * 40 * u, p);
      }
      float s = on ? 1 + .075f * level[0] * level[0] : 1;
      if (on) { cover.animate().cancel(); cover.setScaleX(s); cover.setScaleY(s); }
    } else {
      p.setStyle(Paint.Style.FILL);
      int n = bars.length;
      float step = Math.min(7.5f * u, w / n), left = (w - step * n) / 2;
      for (int i = 0; i < n; i++) {
        float d = Math.abs(i - (n - 1) / 2f) / ((n - 1) / 2f); // ortada bas, kenarlarda tiz
        float v = d < .5f ? level[0] + (level[1] - level[0]) * d * 2 : level[1] + (level[2] - level[1]) * (d - .5f) * 2;
        float wob = .65f + .35f * (float) Math.sin(now / 110.0 + i * 1.9);
        float goal = v * wob * (1 - d * .25f);
        bars[i] += (goal - bars[i]) * .5f;
        float bh = Math.max(3.5f * u, bars[i] * h);
        p.setColor(Ui.mix(ui.accent, 0xFFB36BFF, d * .7f));
        box.set(left + i * step + step * .2f, (h - bh) / 2, left + i * step + step * .8f, (h + bh) / 2);
        c.drawRoundRect(box, 3 * u, 3 * u, p);
      }
    }
    if ((on || !still) && isShown()) postInvalidateOnAnimation();
  }
}
