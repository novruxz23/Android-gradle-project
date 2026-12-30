package com.fisilti.app2;

import android.graphics.*;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;

/** Alarm kurulunca: çalar saat düşer, akrep yelkovan döner, zil çalar; sevgiliye ise zarf uçar. */
final class Calar extends View {
  private final Paint p = new Paint(1);
  private final Path path = new Path();
  private final int accent, hour, minute;
  private final boolean send;
  private final String line;
  private final float d;
  private final long begin = SystemClock.uptimeMillis();
  private boolean buzzed, gone;

  Calar(MesajActivity a, int hour, int minute, boolean send, String line) {
    super(a);
    accent = a.ui.accent;
    d = a.u;
    this.hour = hour;
    this.minute = minute;
    this.send = send;
    this.line = line;
    p.setTypeface(a.ui.black);
    p.setTextAlign(Paint.Align.CENTER);
    setOnClickListener(v -> leave());
  }

  private void leave() {
    if (gone || getParent() == null) return;
    gone = true;
    animate().alpha(0).setDuration(280).withEndAction(() -> { if (getParent() != null) ((ViewGroup) getParent()).removeView(this); }).start();
  }

  private static float ease(float t) { t = Math.max(0, Math.min(1, t)); return 1 - (1 - t) * (1 - t) * (1 - t); }

  private static float back(float t) {
    t = Math.max(0, Math.min(1, t)) - 1;
    return t * t * (2.7f * t + 1.7f) + 1;
  }

  private void heart(Canvas c, float x, float y, float r, int tint) {
    path.rewind();
    path.moveTo(x, y + r * .9f);
    path.cubicTo(x - r * 1.7f, y - r * .2f, x - r * .8f, y - r * 1.3f, x, y - r * .45f);
    path.cubicTo(x + r * .8f, y - r * 1.3f, x + r * 1.7f, y - r * .2f, x, y + r * .9f);
    p.setColor(tint);
    c.drawPath(path, p);
  }

  @Override protected void onDraw(Canvas c) {
    long ms = SystemClock.uptimeMillis() - begin;
    float w = getWidth(), h = getHeight(), cx = w / 2, cy = h * .42f, r = 86 * d;
    p.setStyle(Paint.Style.FILL);
    p.setColor(0xB3200A2E);
    p.setAlpha((int) (185 * ease(ms / 250f)));
    c.drawRect(0, 0, w, h, p);

    boolean ringing = ms > 1150 && ms < 2500;
    if (ringing && !buzzed) { buzzed = true; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); }

    // kalpler ve yıldızlar saçılır
    float spread = (ms - 1150) / 1300f;
    if (spread > 0 && spread < 1) {
      int[] tints = {accent, 0xFFFFC1DD, 0xFFFFE066, Color.WHITE};
      for (int i = 0; i < 26; i++) {
        double an = i * 2.399;
        float far = r * (1.1f + (i % 5) * .28f) * ease(spread) + r * .6f;
        float x = cx + (float) Math.cos(an) * far, y = cy + (float) Math.sin(an) * far + spread * spread * 120 * d;
        heart(c, x, y, (5 + i % 4 * 2) * d, Ui.alpha(tints[i % 4], 1 - spread));
      }
    }

    float fall = back(ms / 520f);
    c.save();
    c.translate(cx, cy - (1 - fall) * h * .6f);
    if (ringing) c.rotate((float) Math.sin(ms / 22.0) * 7 * (1 - (ms - 1150) / 1350f));
    if (ringing) { // ses dalgaları
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeWidth(5 * d);
      for (int i = 0; i < 3; i++) {
        float q = ((ms - 1150) / 520f + i / 3f) % 1, rr = r * (1.22f + q * .55f);
        p.setColor(Ui.alpha(Color.WHITE, 1 - q));
        c.drawArc(-rr, -rr, rr, rr, -32, 36, false, p);
        c.drawArc(-rr, -rr, rr, rr, 176, 36, false, p);
      }
      p.setStyle(Paint.Style.FILL);
    }
    // ayaklar, ziller, tokmak
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeWidth(11 * d);
    p.setColor(Ui.mix(accent, Color.BLACK, .2f));
    c.drawLine(-r * .55f, r * .75f, -r * .78f, r * 1.08f, p);
    c.drawLine(r * .55f, r * .75f, r * .78f, r * 1.08f, p);
    float knock = ringing ? (float) Math.sin(ms / 16.0) * 14 * d : 0;
    c.drawLine(0, -r, knock, -r * 1.24f, p);
    c.drawCircle(knock, -r * 1.27f, 9 * d, p);
    for (int side = -1; side <= 1; side += 2) {
      c.save();
      c.rotate(side * 36);
      p.setColor(accent);
      c.drawArc(-r * .42f, -r * 1.36f, r * .42f, -r * .72f, 180, 180, true, p);
      c.restore();
    }
    p.setColor(accent);
    c.drawCircle(0, 0, r, p);
    p.setColor(0xFFFFF5FA);
    c.drawCircle(0, 0, r * .82f, p);
    p.setStrokeWidth(3 * d);
    for (int i = 0; i < 12; i++) {
      double an = i * Math.PI / 6;
      float in = i % 3 == 0 ? .64f : .71f;
      p.setColor(Ui.alpha(accent, i % 3 == 0 ? 1 : .5f));
      c.drawLine((float) Math.sin(an) * r * in, -(float) Math.cos(an) * r * in, (float) Math.sin(an) * r * .75f, -(float) Math.cos(an) * r * .75f, p);
    }
    float turn = ease((ms - 250) / 900f);
    double ha = turn * (Math.PI * 2 + (hour % 12 + minute / 60f) * Math.PI / 6);
    double ma = turn * (Math.PI * 6 + minute * Math.PI / 30);
    p.setColor(0xFF4A1030);
    p.setStrokeWidth(7 * d);
    c.drawLine(0, 0, (float) Math.sin(ha) * r * .42f, -(float) Math.cos(ha) * r * .42f, p);
    p.setStrokeWidth(4.5f * d);
    c.drawLine(0, 0, (float) Math.sin(ma) * r * .62f, -(float) Math.cos(ma) * r * .62f, p);
    heart(c, 0, 0, 8 * d, accent);
    c.restore();

    float text = ease((ms - 700) / 350f);
    p.setColor(Ui.alpha(Color.WHITE, text));
    p.setTextSize(52 * d);
    c.drawText(String.format(java.util.Locale.US, "%02d:%02d", hour, minute), cx, cy + r * 1.95f + (1 - text) * 24 * d, p);
    p.setTextSize(17 * d);
    c.drawText(line, cx, cy + r * 2.32f + (1 - text) * 40 * d, p);

    if (send && ms > 1250) { // zarf sevgiliye uçar
      float in = back((ms - 1250) / 350f), go = Math.max(0, (ms - 1900) / 600f);
      c.save();
      c.translate(cx + go * go * w * .65f, cy - r * .1f - go * go * h * .55f);
      c.rotate(-10 + go * 25);
      c.scale(in, in);
      p.setColor(Color.WHITE);
      c.drawRoundRect(-46 * d, -30 * d, 46 * d, 30 * d, 9 * d, 9 * d, p);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(3 * d);
      p.setColor(Ui.alpha(accent, .7f));
      path.rewind();
      path.moveTo(-42 * d, -26 * d); path.lineTo(0, 6 * d); path.lineTo(42 * d, -26 * d);
      c.drawPath(path, p);
      p.setStyle(Paint.Style.FILL);
      heart(c, 0, 8 * d, 11 * d, accent);
      c.restore();
    }

    if (ms > 2600) leave();
    if (!gone) postInvalidateOnAnimation();
  }
}
