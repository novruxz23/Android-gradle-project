package com.fisilti.app2;

import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.util.List;

/** Web'deki gibi büyük kayıt kutusu: süre, geniş ses dalgası, sil / duraklat / gönder. */
final class KayitKutusu extends View {
  private final MesajActivity a;
  private final float u;
  private final Paint p = new Paint(1);
  private float live;
  long sampleAt;

  KayitKutusu(MesajActivity a) {
    super(a);
    this.a = a;
    u = a.u;
    setContentDescription("Ses kaydı: sil, duraklat, gönder");
  }

  private void circle(Canvas c, float x, float y, int fill) {
    p.setStyle(Paint.Style.FILL);
    p.setColor(fill);
    c.drawCircle(x, y, 23 * u, p);
  }

  @Override protected void onDraw(Canvas c) {
    Kayit kayit = a.kayit;
    if (kayit == null) return;
    float w = getWidth();
    int surf = a.ui.surf, accent = a.ui.accent;
    boolean dark = Color.luminance(surf) < .2f;
    int ink = dark ? Color.WHITE : Ui.mix(accent, Color.BLACK, .35f);
    long now = SystemClock.uptimeMillis();
    live += (kayit.level() - live) * .4f;

    RectF card = new RectF(10 * u, 6 * u, w - 10 * u, 170 * u);
    p.setStyle(Paint.Style.FILL);
    p.setColor(Color.BLACK);
    p.setShader(new LinearGradient(0, card.top, 0, card.bottom, dark ? Ui.mix(surf, Color.WHITE, .08f) : Color.WHITE,
        Ui.mix(surf, accent, .12f), Shader.TileMode.CLAMP));
    c.drawRoundRect(card, 30 * u, 30 * u, p);
    p.setShader(null);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(1.8f * u);
    p.setColor(Ui.alpha(accent, .55f));
    c.drawRoundRect(card, 30 * u, 30 * u, p);

    // süre
    p.setStyle(Paint.Style.FILL);
    p.setColor(0xFFFF3B5C);
    float pulse = kayit.paused() ? 0 : (float) (Math.sin(now / 220.0) + 1) / 2;
    p.setAlpha(70);
    c.drawCircle(32 * u, 29 * u, (7 + 4 * pulse) * u, p);
    p.setAlpha(255);
    c.drawCircle(32 * u, 29 * u, 5.5f * u, p);
    p.setColor(ink);
    p.setTypeface(a.ui.black);
    p.setTextSize(19 * u);
    c.drawText(MesajActivity.length(kayit.millis()), 48 * u, 36 * u, p);
    p.setTypeface(a.ui.semi);
    p.setTextSize(12 * u);
    p.setAlpha(170);
    p.setTextAlign(Paint.Align.RIGHT);
    c.drawText(kayit.paused() ? "Duraklatıldı" : kayit.silent() ? "Mikrofondan ses gelmiyor!" : "Kaydediliyor…", w - 30 * u, 34 * u, p);
    p.setTextAlign(Paint.Align.LEFT);

    // dalga: en yeni çubuk sağda, akarak sola gider
    List<Integer> amps = a.amps;
    int count = 40;
    float left = 26 * u, right = w - 26 * u, step = (right - left) / count, mid = 82 * u;
    float slide = kayit.paused() ? 0 : Math.min(1, (now - sampleAt) / 70f);
    c.save();
    c.clipRect(left - step, 44 * u, right + step, 122 * u);
    for (int i = 0; i <= count; i++) {
      int at = amps.size() - 1 - i;
      float v = at >= 0 ? amps.get(at) / 99f : 0;
      if (i == 0) v = live;
      float h = (5 + v * 68) * u, x = right - step * (i + slide) + step * .2f;
      p.setColor(Ui.mix(accent, Color.WHITE, at >= 0 ? (1 - v) * .25f : .4f));
      p.setAlpha(Math.max(40, 255 - i * 5));
      c.drawRoundRect(new RectF(x, mid - h / 2, x + step * .62f, mid + h / 2), step * .31f, step * .31f, p);
    }
    c.restore();

    // sil
    float y = 143 * u;
    int soft = Ui.mix(dark ? surf : Color.WHITE, accent, .18f);
    circle(c, 46 * u, y, soft);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(2 * u);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setColor(ink);
    c.drawLine(37 * u, y - 6 * u, 55 * u, y - 6 * u, p);
    c.drawLine(43 * u, y - 10 * u, 49 * u, y - 10 * u, p);
    Path bin = new Path();
    bin.moveTo(40 * u, y - 6 * u);
    bin.lineTo(41.5f * u, y + 10 * u);
    bin.lineTo(50.5f * u, y + 10 * u);
    bin.lineTo(52 * u, y - 6 * u);
    c.drawPath(bin, p);
    // duraklat / devam
    circle(c, 104 * u, y, soft);
    p.setColor(ink);
    if (kayit.paused()) {
      p.setStyle(Paint.Style.FILL);
      Path play = new Path();
      play.moveTo(99 * u, y - 9 * u);
      play.lineTo(113 * u, y);
      play.lineTo(99 * u, y + 9 * u);
      play.close();
      c.drawPath(play, p);
    } else {
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(4 * u);
      c.drawLine(99 * u, y - 7 * u, 99 * u, y + 7 * u, p);
      c.drawLine(109 * u, y - 7 * u, 109 * u, y + 7 * u, p);
    }
    p.setStrokeCap(Paint.Cap.BUTT);
    // gönder
    RectF send = new RectF(w - 158 * u, y - 23 * u, w - 22 * u, y + 23 * u);
    p.setStyle(Paint.Style.FILL);
    p.setColor(Color.BLACK);
    p.setShader(new LinearGradient(send.left, 0, send.right, 0, Ui.mix(accent, Color.WHITE, .3f), accent, Shader.TileMode.CLAMP));
    c.drawRoundRect(send, 23 * u, 23 * u, p);
    p.setShader(null);
    p.setColor(Color.WHITE);
    p.setTypeface(a.ui.black);
    p.setTextSize(15.5f * u);
    p.setTextAlign(Paint.Align.CENTER);
    c.drawText("Gönder  ➤", send.centerX(), y + 5.5f * u, p);
    p.setTextAlign(Paint.Align.LEFT);

    postInvalidateOnAnimation();
  }

  @Override public boolean onTouchEvent(MotionEvent e) {
    if (e.getAction() != MotionEvent.ACTION_UP || a.kayit == null) return true;
    float x = e.getX(), y = e.getY();
    if (y < 116 * u) return true;
    if (x < 74 * u) a.finishRecord(false);
    else if (x < 134 * u) { a.kayit.pause(!a.kayit.paused()); invalidate(); }
    else if (x > getWidth() - 166 * u) a.finishRecord(true);
    return true;
  }
}
