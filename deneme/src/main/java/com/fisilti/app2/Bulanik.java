package com.fisilti.app2;

import android.annotation.TargetApi;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.view.Choreographer;
import android.widget.ScrollView;

/**
 * Kaydırma bulanıklığı: her ekran karesinde hıza bakılır, bulanıklık yumuşakça açılıp kapanır.
 * Yalnız dikeydir; yavaş kaydırırken yazılar net kalır.
 */
@TargetApi(31)
final class Bulanik implements Choreographer.FrameCallback {
  private static final float STEP = .5f; // piksel; küçük adımlar geçişi fark ettirmez

  private final ScrollView list;
  private final float u;
  private final RenderEffect[] steps = new RenderEffect[25];
  private boolean running;
  private float amount, speed;
  private int lastY, level;
  private long lastNanos;

  Bulanik(ScrollView list, float u) {
    this.list = list;
    this.u = u;
    list.setOnScrollChangeListener((v, x, y, oldX, oldY) -> {
      if (running) return;
      running = true;
      lastY = oldY;
      lastNanos = 0;
      speed = 0;
      Choreographer.getInstance().postFrameCallback(this);
    });
  }

  @Override public void doFrame(long nanos) {
    int y = list.getScrollY();
    float ms = lastNanos == 0 ? 16 : Math.max(4, Math.min(50, (nanos - lastNanos) / 1e6f));
    lastNanos = nanos;
    float now = Math.abs(y - lastY) / u / ms; // birim / ms
    lastY = y;
    speed += (now - speed) * (1 - (float) Math.exp(-ms / 40));
    float want = Math.max(0, Math.min(1, (speed - .5f) / 2.6f)) * 4.2f * u;
    amount += (want - amount) * (1 - (float) Math.exp(-ms / (want > amount ? 55f : 85f)));
    int n = Math.min(steps.length - 1, Math.round(amount / STEP));
    if (n != level) {
      level = n;
      if (n > 0 && steps[n] == null) steps[n] = RenderEffect.createBlurEffect(.01f, n * STEP, Shader.TileMode.CLAMP);
      list.setRenderEffect(n == 0 ? null : steps[n]);
    }
    if (n > 0 || speed > .05f) Choreographer.getInstance().postFrameCallback(this);
    else { running = false; amount = 0; }
  }
}
