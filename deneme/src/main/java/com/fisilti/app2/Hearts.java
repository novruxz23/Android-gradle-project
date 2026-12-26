package com.fisilti.app2;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

/** Arka planda süzülen kalpler. */
final class Hearts extends View {
  private final Paint p = new Paint(1);
  private final float[][] h;
  private final Ui ui;

  Hearts(Context c, Ui ui, int n) {
    super(c);
    this.ui = ui;
    h = new float[n][4];
    for (float[] x : h) { x[0] = (float) Math.random() * .92f; x[1] = (float) Math.random() * .95f; x[2] = 20 + (float) Math.random() * 44; x[3] = (float) Math.random(); }
    p.setColor(Ui.alpha(ui.accent, .25f));
  }

  @Override protected void onDraw(Canvas c) {
    float t = SystemClock.uptimeMillis() / 9000f;
    for (float[] x : h) {
      float k = (float) Math.sin((t + x[3]) * 6.283);
      p.setTextSize(x[2] * ui.u);
      c.save();
      float px = x[0] * getWidth(), py = x[1] * getHeight() + x[2] * ui.u - Math.abs(k) * 22 * ui.u;
      c.rotate(8 * k, px, py);
      c.drawText("♥", px, py, p);
      c.restore();
    }
    postInvalidateDelayed(33);
  }
}
