package com.fisilti.app2;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/** Alt çubukta parmak gezdirince: simgenin etrafında halka ve adı; bırakınca o açılır. */
final class Gezinti extends View {
  private final MesajActivity a;
  private final float u;
  private final Paint p = new Paint(1);
  private float x, y, goalX, goalY, shown, x0, y0;
  private View hot;
  private boolean down, sliding;

  Gezinti(MesajActivity a) {
    super(a);
    this.a = a;
    u = a.u;
    p.setTypeface(a.ui.bold);
    p.setTextAlign(Paint.Align.CENTER);
  }

  private float[] centre(View v) { return a.inRoot(v, v.getWidth() / 2f, v.getHeight() / 2f); }

  private View under(float px, float py) {
    View best = null;
    float near = 30 * u;
    for (View v : a.icons) {
      if (!v.isShown() || v.getAlpha() < .5f) continue;
      float[] c = centre(v);
      float d = (float) Math.hypot(px - c[0], (py - c[1]) * .6f);
      if (d < near) { near = d; best = v; }
    }
    return best;
  }

  private void point(View v) {
    if (v == hot) return;
    hot = v;
    if (v != null) {
      float[] c = centre(v);
      goalX = c[0]; goalY = c[1];
      if (shown < .05f) { x = goalX; y = goalY; }
      performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }
    invalidate();
  }

  /** true: dokunuşu biz aldık (parmak simgeler arasında geziyor). inRoot koordinatları pencereye göredir. */
  boolean touch(MotionEvent e) {
    int act = e.getActionMasked();
    int[] w = new int[2];
    a.root.getLocationOnScreen(w);
    float px = e.getRawX() - w[0], py = e.getRawY() - w[1];
    if (act == MotionEvent.ACTION_DOWN) {
      down = under(px, py) != null;
      sliding = false;
      x0 = px; y0 = py;
      if (down) point(under(px, py));
      return false;
    }
    if (!down) return false;
    if (!sliding && a.overlay != null) { // artı menüsü açıldı: parmak artık onun
      down = false;
      point(null);
      return false;
    }
    if (act == MotionEvent.ACTION_MOVE) {
      if (!sliding && Math.hypot(px - x0, py - y0) > ViewConfiguration.get(a).getScaledTouchSlop() * 1.5f) sliding = true;
      if (sliding) point(under(px, py));
      return sliding;
    }
    if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
      View picked = hot;
      down = false;
      point(null);
      if (!sliding) return false;
      sliding = false;
      if (act == MotionEvent.ACTION_UP && picked != null) {
        if (picked instanceof Arti) a.plus(); else picked.performClick();
      }
      return true;
    }
    return sliding;
  }

  boolean sliding() { return sliding; }

  @Override protected void onDraw(Canvas c) {
    float want = hot != null ? 1 : 0;
    shown += (want - shown) * .3f;
    x += (goalX - x) * .35f;
    y += (goalY - y) * .35f;
    if (shown < .02f && hot == null) { shown = 0; return; }
    float r = 23 * u * (.6f + .4f * shown);
    p.setStyle(Paint.Style.FILL);
    p.setColor(Color.WHITE);
    p.setAlpha((int) (60 * shown));
    c.drawCircle(x, y, r, p);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(2.4f * u);
    p.setAlpha((int) (255 * shown));
    c.drawCircle(x, y, r, p);
    p.setStyle(Paint.Style.FILL);
    if (hot != null && sliding) {
      CharSequence name = hot instanceof Arti ? "Ekle" : hot.getContentDescription();
      p.setTextSize(12.5f * u);
      float half = p.measureText(name.toString()) / 2 + 12 * u, lx = Math.max(half + 4 * u, Math.min(getWidth() - half - 4 * u, x));
      float ly = y - 56 * u;
      p.setColor(a.ui.accent);
      p.setAlpha((int) (255 * shown));
      c.drawRoundRect(new RectF(lx - half, ly - 15 * u, lx + half, ly + 11 * u), 13 * u, 13 * u, p);
      p.setColor(Color.WHITE);
      p.setAlpha((int) (255 * shown));
      c.drawText(name.toString(), lx, ly + 2.5f * u, p);
    }
    if (Math.abs(goalX - x) > .5f || Math.abs(want - shown) > .02f) postInvalidateOnAnimation();
  }
}
