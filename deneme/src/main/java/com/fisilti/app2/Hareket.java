package com.fisilti.app2;

import android.annotation.TargetApi;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.View;

/** Hareket bulanıklığı: görünüm ne kadar hızlı kayıyorsa o yönde o kadar bulanır, durunca netleşir. */
final class Hareket {
  private Hareket() { }

  static void follow(View v, long ms) {
    if (Build.VERSION.SDK_INT >= 31) watch(v, ms);
  }

  @TargetApi(31)
  private static void watch(View v, long ms) {
    float d = v.getResources().getDisplayMetrics().density;
    long end = SystemClock.uptimeMillis() + ms;
    float[] last = {v.getTranslationX(), v.getTranslationY(), v.getScaleX()};
    int[] set = {0, 0};
    Choreographer.getInstance().postFrameCallback(new Choreographer.FrameCallback() {
      @Override public void doFrame(long nanos) {
        float zoom = Math.abs(v.getScaleX() - last[2]) * v.getWidth() * .3f;
        int x = Math.round(Math.min(9 * d, Math.abs(v.getTranslationX() - last[0]) * .35f + zoom) / 3) * 3;
        int y = Math.round(Math.min(9 * d, Math.abs(v.getTranslationY() - last[1]) * .35f + zoom) / 3) * 3;
        last[0] = v.getTranslationX(); last[1] = v.getTranslationY(); last[2] = v.getScaleX();
        boolean more = SystemClock.uptimeMillis() < end && v.isAttachedToWindow();
        if (!more) x = y = 0;
        if (x != set[0] || y != set[1]) {
          set[0] = x; set[1] = y;
          v.setRenderEffect(x + y == 0 ? null : RenderEffect.createBlurEffect(Math.max(.01f, x), Math.max(.01f, y), Shader.TileMode.CLAMP));
        }
        if (more) Choreographer.getInstance().postFrameCallback(this);
      }
    });
  }
}
