package com.fisilti.app2;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/** Alttan açılan pencere: tutup aşağı çekince kayarak kapanır, az çekilirse yerine yaylanır. */
final class Surukle extends FrameLayout {
  private final View scroller;
  private final Runnable close;
  private final int grab, slop;
  private float x0, y0;
  private VelocityTracker speed;
  private boolean pulling;

  /** scroller: içerik en üstteyken çekilebilir. grab: bu yükseklikteki başlıktan her zaman çekilir. */
  Surukle(Context c, View scroller, int grab, Runnable close) {
    super(c);
    this.scroller = scroller;
    this.grab = grab;
    this.close = close;
    slop = Math.round(ViewConfiguration.get(c).getScaledTouchSlop() * .9f);
    setClipChildren(false);
  }

  @Override public boolean onInterceptTouchEvent(MotionEvent e) {
    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) start(e);
    else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && speed != null) {
      speed.addMovement(e);
      float dy = e.getRawY() - y0, dx = e.getRawX() - x0;
      boolean top = y0 - rawTop() < grab;
      if (dy > slop && dy > Math.abs(dx) * 1.3f && (top || !scroller.canScrollVertically(-1))) {
        pulling = true;
        getParent().requestDisallowInterceptTouchEvent(true);
        return true;
      }
    }
    return false;
  }

  private float rawTop() {
    int[] at = new int[2];
    getLocationOnScreen(at);
    return at[1];
  }

  private void start(MotionEvent e) {
    x0 = e.getRawX();
    y0 = e.getRawY();
    pulling = false;
    if (speed == null) speed = VelocityTracker.obtain();
    speed.clear();
    speed.addMovement(e);
  }

  @Override public boolean onTouchEvent(MotionEvent e) {
    int act = e.getActionMasked();
    if (act == MotionEvent.ACTION_DOWN) { start(e); animate().cancel(); return true; }
    if (speed == null) return true;
    speed.addMovement(e);
    float dy = e.getRawY() - y0;
    if (act == MotionEvent.ACTION_MOVE) {
      if (dy > slop) pulling = true;
      if (pulling) move(Math.max(0, dy - slop));
    } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
      speed.computeCurrentVelocity(1000);
      boolean go = act == MotionEvent.ACTION_UP && pulling
          && (dy > getHeight() * .25f || speed.getYVelocity() > 1100 && dy > slop * 3);
      Hareket.follow(this, 400);
      if (go) animate().translationY(getHeight()).setDuration(220).withEndAction(close).start();
      else animate().translationY(0).setDuration(380).setInterpolator(Ui.spring()).start();
      pulling = false;
    }
    return true;
  }

  /** Parmak sayfayı taşır (ham koordinat kullanıldığı için kayarken titremez). */
  private void move(float y) { setTranslationY(y); }
}
