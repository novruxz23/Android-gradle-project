package com.fisilti.app2;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Artı düğmesi (A3A'daki gibi): 3 saniye basılı tutunca halka dolar, kısa dokunuşta sallanır. */
final class Arti extends View {
  private final float u;
  private final Paint p = new Paint(1);
  private final Runnable full, brief;
  private ValueAnimator fill;
  java.util.function.Consumer<MotionEvent> drag; // menü açıldıktan sonra parmak gezdirme
  private float progress;
  private boolean done;

  Arti(Context c, float u, Runnable full, Runnable brief) {
    super(c);
    this.u = u;
    this.full = full;
    this.brief = brief;
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    setContentDescription("Ekle: konum ve dosya için basılı tut");
  }

  @Override protected void onDraw(Canvas c) {
    float x = getWidth() / 2f, y = getHeight() / 2f;
    p.setColor(Color.WHITE);
    p.setStrokeWidth(1.8f * u);
    c.drawCircle(x, y, 11 * u, p);
    c.drawLine(x - 5 * u, y, x + 5 * u, y, p);
    c.drawLine(x, y - 5 * u, x, y + 5 * u, p);
    if (progress <= 0) return;
    p.setStrokeWidth(3.2f * u);
    p.setColor(0x40FFFFFF);
    c.drawCircle(x, y, 19 * u, p);
    p.setColor(Color.WHITE);
    c.drawArc(x - 19 * u, y - 19 * u, x + 19 * u, y + 19 * u, -90, 360 * progress, false, p);
  }

  @Override public boolean onTouchEvent(MotionEvent e) {
    if (e.getAction() == MotionEvent.ACTION_DOWN) {
      done = false;
      getParent().requestDisallowInterceptTouchEvent(true);
      animate().scaleX(1.18f).scaleY(1.18f).rotation(0).setDuration(200).setInterpolator(Ui.spring()).start();
      fill = ValueAnimator.ofFloat(0, 1);
      fill.setDuration(3000);
      fill.setInterpolator(new LinearInterpolator());
      fill.addUpdateListener(a -> {
        progress = (float) a.getAnimatedValue();
        invalidate();
        if (progress >= 1 && !done) {
          done = true;
          performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
          reset();
          full.run();
        }
      });
      fill.start();
    } else if (e.getAction() == MotionEvent.ACTION_MOVE && done) {
      if (drag != null) drag.accept(e);
    } else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
      if (done) { if (drag != null) drag.accept(e); return true; }
      reset();
      if (e.getAction() == MotionEvent.ACTION_UP) {
        setRotation(-18);
        animate().rotation(0).setDuration(450).setInterpolator(Ui.spring()).start();
        brief.run();
      }
    }
    return true;
  }

  private void reset() {
    if (fill != null) { ValueAnimator f = fill; fill = null; f.cancel(); }
    progress = 0;
    invalidate();
    animate().scaleX(1).scaleY(1).setDuration(160).start();
  }
}
