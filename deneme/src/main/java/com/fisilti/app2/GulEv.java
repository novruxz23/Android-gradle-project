package com.fisilti.app2;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;

/** Gül albümünün ana sayfası; ölçüler web'deki 941×1670'lik sahneden. */
final class GulEv extends View {
  interface Secim { void open(int i); }

  private static final float W = 941, H = 1670, TOP = 215, BOT = 160;
  private static final float[][] TILES = {{38, 250, 578, 798}, {603, 252, 917, 515}, {603, 543, 917, 797},
      {37, 833, 358, 1083}, {30, 1118, 358, 1385}, {398, 835, 917, 1395}};
  private static final String[] ICONS = {Ui.I_GALLERY, Ui.I_HEART, Ui.I_GALLERY, "M8 5v14l11-7z",
      "M12 4v11M7 11l5 5 5-5M5 20h14", Ui.I_GALLERY};
  private static final int[][] ROSES = {{874, 163, 47}, {93, 263, 50}, {878, 266, 33}, {557, 353, 29}, {885, 545, 39},
      {84, 642, 48}, {532, 764, 41}, {68, 852, 34}, {878, 863, 42}, {452, 860, 35}, {63, 1130, 35}, {446, 1174, 48},
      {728, 1386, 42}, {70, 1453, 47}, {540, 245, 36}, {910, 1484, 36}, {344, 970, 30}};

  private final Ui ui;
  private final Secim pick;
  private final Gul.Yagmur rain;
  private final Paint p = new Paint(3);
  private final RectF r = new RectF();
  final Bitmap[] covers = new Bitmap[6];
  final String[] names = new String[6];
  final int[] counts = new int[6];
  private float s, hd, m;
  private final long born;
  private int down = -1;
  private float lift;

  GulEv(MesajActivity a, Gul.Yagmur rain, boolean entrance, Secim pick) {
    super(a);
    ui = a.ui;
    this.rain = rain;
    this.pick = pick;
    born = SystemClock.uptimeMillis() - (entrance ? 0 : 6000);
    setContentDescription("Fotoğraf albümü");
  }

  private float y(float y) { return (y <= TOP ? y : y >= H - BOT ? hd - (H - y) : TOP + (y - TOP) * m) * s; }

  private RectF tile(int i) {
    float[] t = TILES[i];
    return new RectF(t[0] * s, y(t[1]), t[2] * s, y(t[3]));
  }

  private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }

  /** Zıplayarak gelen (overshoot) eğri. */
  private static float back(float q) { q = q - 1; return 1 + q * q * (2.4f * q + 1.4f); }

  @Override protected void onDraw(Canvas c) {
    if (getWidth() == 0) return;
    s = getWidth() / W;
    hd = getHeight() / s;
    m = Math.max(.5f, (hd - TOP - BOT) / (H - TOP - BOT));
    float t = (SystemClock.uptimeMillis() - born) / 1000f;
    lift += ((down >= 0 ? 1 : 0) - lift) * .25f;

    c.drawColor(Gul.ZEMIN);
    for (int i = 0; i < 6; i++) drawTile(c, i, clamp((t - .15f - i * .09f) / .95f));

    // dal çerçeveler karoların üstünde
    float q = clamp(t / 1.1f), grow = 1 + .05f * (1 - q) * (1 - q);
    c.save();
    c.scale(grow, grow, getWidth() / 2f, getHeight() / 2f);
    p.setAlpha((int) (255 * q));
    band(c, "top.webp", 0, TOP * s);
    band(c, "mid.webp", TOP * s, getHeight() - BOT * s);
    band(c, "bot.webp", getHeight() - BOT * s, getHeight());
    c.restore();

    for (int i = 0; i < ROSES.length; i++) {
      float in = clamp((t - .45f - i * .08f) / 1f);
      if (in <= 0) continue;
      float e = back(in), breath = 1.03f + .07f * (float) Math.sin(t * 1.5f + i), size = ROSES[i][2] * 1.1f * s * e * breath;
      p.setAlpha((int) (255 * clamp(in * 2)));
      c.save();
      c.translate(ROSES[i][0] * s, y(ROSES[i][1]));
      c.rotate(-140 * (1 - e) + 4 * (float) Math.sin(t * .9f + i * 1.7f));
      Bitmap rose = Gul.resim(getContext(), "rose" + (i + 1) % 17 + ".webp");
      r.set(-size, -size, size, size);
      if (rose != null) c.drawBitmap(rose, null, r, p);
      c.restore();
    }
    p.setAlpha(255);
    title(c, t);
    if (isShown()) postInvalidateOnAnimation();
  }

  private void band(Canvas c, String name, float top, float bottom) {
    Bitmap b = Gul.resim(getContext(), name);
    if (b == null) return;
    r.set(0, top, getWidth(), bottom);
    c.drawBitmap(b, null, r, p);
  }

  private void title(Canvas c, float t) {
    float cx = getWidth() / 2f;
    // fiyonk
    c.save();
    c.translate(467 * s - 63 * s, 14 * s);
    c.scale(s, s);
    c.rotate(3 * (float) Math.sin(t * 1.26f), 63, 45);
    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(7); p.setColor(0xFFD9619C);
    p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
    c.drawPath(Ui.svg("M52 34C38 16 10 6 9 30C8 44 13 48 21 49C12 53 10 73 27 73C39 73 47 61 53 49M74 34C88 16 116 6 117 30C118 44 113 48 105 49C114 53 116 73 99 73C87 73 79 61 73 49"), p);
    c.drawCircle(63, 41, 12, p);
    c.restore();
    p.setStyle(Paint.Style.FILL);
    p.setTypeface(ui.black);
    p.setTextSize(58 * s);
    p.setTextAlign(Paint.Align.CENTER);
    String text = "Fotoğraf Albümü";
    float wide = p.measureText(text), base = 176 * s;
    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(9 * s); p.setColor(Color.WHITE);
    c.drawText(text, cx - 24 * s, base, p);
    p.setStyle(Paint.Style.FILL); p.setColor(Gul.PEMBE);
    c.drawText(text, cx - 24 * s, base, p);
    float beat = 1 + .14f * (float) Math.max(0, Math.sin(t * 2.6f));
    c.save();
    c.translate(cx - 24 * s + wide / 2 + 40 * s, base - 22 * s);
    c.scale(s * 1.9f * beat, s * 1.9f * beat);
    c.translate(-16, -15);
    Path heart = Ui.svg("M16 27C7 20 2 15 2 9a7 7 0 0 1 14-2a7 7 0 0 1 14 2c0 6-5 11-14 18z");
    p.setStyle(Paint.Style.FILL); p.setColor(0xFFFBD0E3); c.drawPath(heart, p);
    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.6f); p.setColor(0xFFE8609F); c.drawPath(heart, p);
    c.restore();
    p.setStyle(Paint.Style.FILL);
    p.setTextAlign(Paint.Align.LEFT);
  }

  private void drawTile(Canvas c, int i, float in) {
    if (in <= 0) return;
    RectF box = tile(i);
    float cq = 9.41f * s, round = 6.4f * cq;
    float e = back(in), scale = .7f + .3f * e, press = i == down ? lift : 0;
    c.save();
    c.translate(0, (1 - e) * 9 * cq - press * .9f * cq);
    c.scale(scale * (1 + .025f * press), scale * (1 + .025f * press), box.centerX(), box.centerY());
    c.rotate((i % 2 == 0 ? -5 : 5) * (1 - e), box.centerX(), box.centerY());
    int alpha = (int) (255 * clamp(in * 2));
    p.setStyle(Paint.Style.FILL);
    // kalınlık: alttaki koyu katmanlar ve gölge
    int[] depth = {0x61 << 24 | 0x8C235F, 0xFFA64279, 0xFFC45C92, 0xFFDE78AA};
    float[] drop = {3.4f, 2.1f, 1.4f, .7f};
    for (int k = 0; k < 4; k++) {
      p.setColor(depth[k]); p.setAlpha(k == 0 ? alpha / 3 : alpha);
      r.set(box); r.offset(0, drop[k] * cq);
      c.drawRoundRect(r, round, round, p);
    }
    p.setColor(Color.BLACK); p.setAlpha(alpha);
    p.setShader(new LinearGradient(box.left, box.top, box.right * .6f + box.left * .4f, box.bottom,
        new int[]{0xFFFFE0EF, 0xFFF7ADD0, 0xFFD87DAF}, null, Shader.TileMode.CLAMP));
    c.drawRoundRect(box, round, round, p);
    p.setShader(null);

    c.save();
    Path clip = new Path();
    clip.addRoundRect(box, round, round, Path.Direction.CW);
    c.clipPath(clip);
    Bitmap cover = covers[i];
    if (cover != null) {
      float k = Math.max(box.width() / cover.getWidth(), box.height() / cover.getHeight());
      r.set(box.centerX() - cover.getWidth() * k / 2, box.centerY() - cover.getHeight() * k / 2,
          box.centerX() + cover.getWidth() * k / 2, box.centerY() + cover.getHeight() * k / 2);
      p.setColor(Color.BLACK); p.setAlpha(alpha);
      c.drawBitmap(cover, null, r, p);
      p.setShader(new LinearGradient(0, box.top + box.height() * .58f, 0, box.bottom, 0, 0x80781E5A, Shader.TileMode.CLAMP));
      c.drawRect(box, p);
      p.setShader(null);
    } else {
      float big = (i == 0 || i == 5 ? 162 : 86) * s, k = big / 24;
      c.save();
      c.translate(box.centerX() - big / 2, box.top + box.height() * .38f - big / 2);
      c.scale(k, k);
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f); p.setColor(0x80BE508C);
      p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
      c.drawPath(Ui.svg(ICONS[i]), p);
      c.restore();
      p.setStyle(Paint.Style.FILL);
    }
    // cam parlaması
    p.setColor(Color.BLACK); p.setAlpha(alpha);
    p.setShader(new LinearGradient(0, box.top, 0, box.top + box.height() * .3f, 0x66FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
    c.drawRect(box, p);
    p.setShader(null);
    c.restore();
    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(.6f * cq); p.setColor(Color.WHITE); p.setAlpha(alpha * 3 / 4);
    c.drawRoundRect(box, round, round, p);
    p.setStyle(Paint.Style.FILL);

    android.text.TextPaint text = new android.text.TextPaint(1);
    text.setTypeface(ui.bold); text.setTextSize(3.5f * cq); text.setColor(Color.WHITE); text.setAlpha(alpha);
    text.setShadowLayer(.8f * cq, 0, .2f * cq, 0x80781E5A);
    text.setTextAlign(Paint.Align.CENTER);
    String name = TextUtils.ellipsize(names[i] == null ? "" : names[i], text, box.width() - 6 * cq, TextUtils.TruncateAt.END).toString();
    c.drawText(name, box.centerX(), box.bottom - 9 * cq, text);
    text.setTypeface(ui.medium); text.setTextSize(3.3f * cq);
    c.drawText(String.valueOf(counts[i]), box.centerX(), box.bottom - 4.6f * cq, text);
    if (i != 0 && i != 5) { text.setTextSize(6 * cq); c.drawText("›", box.right - 5 * cq, box.bottom - 4 * cq, text); }
    c.restore();
  }

  @Override public boolean onTouchEvent(MotionEvent e) {
    int act = e.getActionMasked(), at = -1;
    for (int i = 0; i < 6 && s > 0; i++) if (tile(i).contains(e.getX(), e.getY())) at = i;
    if (act == MotionEvent.ACTION_DOWN) {
      down = at;
      if (at >= 0) rain.burst(e.getX(), e.getY(), 5);
    } else if (act == MotionEvent.ACTION_MOVE && at != down) down = -1;
    else if (act == MotionEvent.ACTION_UP) {
      if (down >= 0 && down == at) { int i = down; postDelayed(() -> pick.open(i), 120); }
      down = -1;
    } else if (act == MotionEvent.ACTION_CANCEL) down = -1;
    return true;
  }
}
