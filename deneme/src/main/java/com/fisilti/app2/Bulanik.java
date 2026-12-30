package com.fisilti.app2;

import android.annotation.TargetApi;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.SystemClock;
import android.widget.ScrollView;

/** WebView'deki gibi: hızlı kaydırırken mesajlar hafifçe bulanır, durunca netleşir. */
@TargetApi(31)
final class Bulanik {
  private final ScrollView list;
  private final float u;
  private final RenderEffect[] steps = new RenderEffect[9];
  private final Runnable clear = () -> set(0);
  private long last;
  private float blur;
  private int level;

  Bulanik(ScrollView list, float u) {
    this.list = list;
    this.u = u;
    list.setOnScrollChangeListener((v, x, y, oldX, oldY) -> {
      long now = SystemClock.uptimeMillis();
      float speed = Math.abs(y - oldY) / u / Math.max(16, now - last); // birim / ms
      last = now;
      float want = speed < .45f ? 0 : Math.min(2.6f, speed * .65f);
      blur = blur * .6f + want * .4f;
      set(Math.min(8, Math.round(blur / .3f)));
      list.removeCallbacks(clear);
      list.postDelayed(clear, 80);
    });
  }

  private void set(int n) {
    if (n == 0) blur = 0;
    if (n == level) return;
    level = n;
    if (n > 0 && steps[n] == null) steps[n] = RenderEffect.createBlurEffect(n * .15f * u, n * .34f * u, Shader.TileMode.CLAMP);
    list.setRenderEffect(n == 0 ? null : steps[n]);
  }
}
