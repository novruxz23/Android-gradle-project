package com.fisilti.app2;

import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.ImageView;

/** Instagram'daki gibi: mesajı sağa kaydırınca yanıtlanır. */
final class Kaydir implements View.OnTouchListener {
  private final MesajActivity a;
  private final GestureDetector taps;
  private final int index;
  private float x0, y0;
  private boolean sliding, armed;
  private ImageView badge;

  Kaydir(MesajActivity a, GestureDetector taps, int index) {
    this.a = a;
    this.taps = taps;
    this.index = index;
  }

  @Override public boolean onTouch(View v, MotionEvent e) {
    int act = e.getActionMasked();
    if (act == MotionEvent.ACTION_DOWN) {
      x0 = e.getRawX(); y0 = e.getRawY();
      sliding = armed = false;
      v.animate().cancel();
    } else if (act == MotionEvent.ACTION_MOVE) {
      float dx = e.getRawX() - x0, dy = Math.abs(e.getRawY() - y0);
      if (!sliding && dx > ViewConfiguration.get(a).getScaledTouchSlop() && dx > dy * 1.3f) {
        sliding = true;
        v.getParent().requestDisallowInterceptTouchEvent(true);
        MotionEvent cancel = MotionEvent.obtain(e); // uzun basma vb. iptal
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        taps.onTouchEvent(cancel);
        cancel.recycle();
        badge = a.ui.iconView(Ui.I_REPLY, 0xFFFFFFFF, 19);
        badge.setBackground(a.ui.pill(a.ui.accent, 99, 0xCCFFFFFF));
        float[] at = a.inRoot(v, 0, v.getHeight() / 2f);
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(a.px(34), a.px(34));
        l.leftMargin = Math.round(at[0] - v.getTranslationX()) - a.px(17);
        l.topMargin = Math.round(at[1]) - a.px(17);
        a.root.addView(badge, l);
      }
      if (sliding) {
        float max = a.px(64), shift = dx <= 0 ? 0 : dx < max ? dx : max + (dx - max) * .18f;
        float q = Math.min(1, shift / max);
        v.setTranslationX(shift);
        badge.setTranslationX(shift / 2);
        badge.setAlpha(q);
        boolean now = q >= .92f;
        if (now != armed) {
          armed = now;
          if (now) { a.buzz(); badge.animate().scaleX(1.25f).scaleY(1.25f).setDuration(110)
              .withEndAction(() -> { if (badge != null) badge.animate().scaleX(1).scaleY(1).setDuration(160).start(); }).start(); }
        }
        if (!armed) { badge.setScaleX(.4f + .6f * q); badge.setScaleY(.4f + .6f * q); badge.setRotation(60 * (1 - q)); }
        else badge.setRotation(0);
        return true;
      }
    } else if ((act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) && sliding) {
      sliding = false;
      v.animate().translationX(0).setStartDelay(0).setDuration(320).setInterpolator(Ui.spring()).start();
      ImageView old = badge;
      badge = null;
      old.animate().alpha(0).scaleX(.3f).scaleY(.3f).translationX(0).setDuration(200).withEndAction(() -> a.root.removeView(old)).start();
      if (armed && act == MotionEvent.ACTION_UP) a.replyTo(index, true);
      return true;
    }
    return taps.onTouchEvent(e);
  }
}
