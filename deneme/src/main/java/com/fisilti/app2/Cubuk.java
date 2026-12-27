package com.fisilti.app2;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Üst ve alt çubuklar: resim yerine doğrudan çizilir, her temada kendi renginde ve keskin görünür. */
final class Cubuk extends Drawable {
  static final int UST = 0, ALT = 1, YAZARKEN = 2, KAYIT = 3;

  private final int type, color, soft, edge;
  private final boolean dark;
  private final Paint p = new Paint(1);
  private final Path mic = Ui.svg(Ui.I_MIC), gallery = Ui.svg("M7 4h10a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H7a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3zM4 17l5-5 4 4 3-3 4 4M15.5 8.5h.1"),
      sticker = Ui.svg("M13 20H8a4 4 0 0 1-4-4V8a4 4 0 0 1 4-4h8a4 4 0 0 1 4 4v5L13 20zM13 20v-3a4 4 0 0 1 4-4h3M9 9.5h.1M14.5 9.5h.1M9 13.5q2 2 4 .5"),
      phone = Ui.svg(Ui.I_CALL), video = Ui.svg("M5 6h8a3 3 0 0 1 3 3v6a3 3 0 0 1-3 3H5a3 3 0 0 1-3-3V9a3 3 0 0 1 3-3zM16.5 10.5L22 7v10l-5.500-3.500z"),
      camera = Ui.svg("M8.500 5h7l1.5 2.500h2.500a2 2 0 0 1 2 2V17a2 2 0 0 1-2 2h-15a2 2 0 0 1-2-2V9.500a2 2 0 0 1 2-2H7zM12 9.500a3.500 3.500 0 1 0 0 7a3.500 3.500 0 1 0 0-7z"),
      gift = Ui.svg("M3 8h18v4H3zM5 12v9h14v-9M12 8v13M12 8C9 8 7 6.500 7.500 4.800C8.500 2.500 11.500 4 12 8C12.5 4 15.500 2.500 16.500 4.800C17 6.500 15 8 12 8"),
      send = Ui.svg("M3 5L21 4L13 21L10.500 13zM10.500 13L15 9"),
      trash = Ui.svg("M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v5M14 11v5");

  Cubuk(int type, int theme, int surface) {
    this.type = type;
    // açık renkli temalarda (limon gibi) beyaz simgeler okunsun
    color = Color.luminance(theme) > .34f ? Ui.mix(theme, Color.BLACK, .2f) : theme;
    dark = Color.luminance(surface) < .2f;
    soft = Ui.mix(surface, color, dark ? .18f : .08f);
    edge = Ui.mix(color, Color.WHITE, .5f);
  }

  @Override public void draw(Canvas c) {
    Rect b = getBounds();
    float k = b.width() / 392f;
    if (k <= 0) return;
    c.save();
    c.translate(b.left, b.top);
    c.scale(k, k);
    if (type == UST) {
      body(c, new RectF(4, 4, 388, 55), color);
      circle(c, 35, 29.5f, 19.5f, 0x2EFFFFFF, 0x8CFFFFFF);
      glyph(c, Ui.svg(Ui.I_USER), 35, 29.5f, 24, Color.WHITE, false);
      for (float x : new float[]{278, 322, 367}) circle(c, x, 29.5f, 18.5f, 0x26FFFFFF, 0x33FFFFFF);
      glyph(c, phone, 278, 29.5f, 21, Color.WHITE, true);
      glyph(c, video, 322, 29.5f, 23, Color.WHITE, true);
      p.setStyle(Paint.Style.FILL);
      p.setColor(Color.WHITE);
      for (int i = -1; i <= 1; i++) c.drawCircle(367, 29.5f + i * 6.5f, 2.2f, p);
    } else if (type == KAYIT) {
      body(c, new RectF(10, 9, 382, 68), soft);
      circle(c, 39, 38, 21, Ui.alpha(color, .16f), 0);
      glyph(c, trash, 39, 38, 22, dark ? edge : color, false);
      circle(c, 72, 38, 4.5f, 0xFFFF4D6A, 0);
      circle(c, 281, 38, 21, Ui.alpha(color, .16f), 0);
      p.setStyle(Paint.Style.FILL);
      p.setColor(dark ? edge : color);
      c.drawRoundRect(new RectF(275, 30, 278.5f, 46), 1.7f, 1.7f, p);
      c.drawRoundRect(new RectF(283.5f, 30, 287, 46), 1.7f, 1.7f, p);
      p.setColor(color);
      c.drawRoundRect(new RectF(310, 17, 374, 60), 21.5f, 21.5f, p);
      glyph(c, send, 342, 38.5f, 24, Color.WHITE, false);
    } else {
      body(c, new RectF(4, 8, 388, 68), color);
      circle(c, 36.7f, 37, 20.5f, 0x4D000000, 0x66FFFFFF);
      if (type == ALT) {
        camera(c);
        glyph(c, mic, 254, 37, 25, Color.WHITE, false);
        glyph(c, gallery, 290, 37, 25, Color.WHITE, false);
        glyph(c, sticker, 324, 37, 25, Color.WHITE, false);
      } else {
        glyph(c, gift, 36.7f, 36.5f, 23, Color.WHITE, false);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE);
        c.drawRoundRect(new RectF(323, 22, 377, 53), 15.5f, 15.5f, p);
        glyph(c, send, 350, 37.5f, 21, color, false);
      }
    }
    c.restore();
  }

  /** Dolgulu kamera: beyaz gövde, renkli mercek ve flaş noktası. */
  private void camera(Canvas c) {
    p.setStyle(Paint.Style.FILL);
    p.setColor(Color.BLACK);
    p.setShader(new LinearGradient(17, 17, 57, 57, Ui.mix(color, Color.WHITE, .45f), Ui.mix(color, Color.BLACK, .28f), Shader.TileMode.CLAMP));
    c.drawCircle(36.7f, 37, 20.5f, p);
    p.setShader(null);
    p.setColor(Color.WHITE);
    c.drawRoundRect(new RectF(31.5f, 25.5f, 42, 33), 2.8f, 2.8f, p);
    c.drawRoundRect(new RectF(24.5f, 29, 49, 47), 5.5f, 5.5f, p);
    p.setColor(Ui.mix(color, Color.BLACK, .12f));
    c.drawCircle(36.7f, 38, 6.2f, p);
    p.setColor(Color.WHITE);
    c.drawCircle(36.7f, 38, 3.5f, p);
    p.setColor(color);
    c.drawCircle(36.7f, 38, 2, p);
    c.drawCircle(45, 33, 1.3f, p);
  }

  /** Yumuşak gölge, hafif renk geçişi ve ince parlak kenar. */
  private void body(Canvas c, RectF r, int fill) {
    float round = r.height() / 2;
    p.setStyle(Paint.Style.FILL);
    for (int i = 3; i >= 1; i--) {
      p.setColor(0x0E000000);
      c.drawRoundRect(new RectF(r.left - i * .5f, r.top + i * .4f, r.right + i * .5f, r.bottom + i), round + i, round + i, p);
    }
    p.setColor(Color.BLACK);
    p.setShader(new LinearGradient(0, r.top, 0, r.bottom, Ui.mix(fill, Color.WHITE, type == KAYIT ? .02f : .14f),
        Ui.mix(fill, Color.BLACK, type == KAYIT ? .02f : .07f), Shader.TileMode.CLAMP));
    c.drawRoundRect(r, round, round, p);
    p.setShader(null);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(1.1f);
    p.setShader(new LinearGradient(0, r.top, 0, r.bottom, Ui.alpha(edge, .9f), Ui.alpha(edge, .25f), Shader.TileMode.CLAMP));
    c.drawRoundRect(new RectF(r.left + .6f, r.top + .6f, r.right - .6f, r.bottom - .6f), round, round, p);
    p.setShader(null);
  }

  private void circle(Canvas c, float x, float y, float r, int fill, int stroke) {
    p.setStyle(Paint.Style.FILL);
    p.setColor(fill);
    c.drawCircle(x, y, r, p);
    if (stroke == 0) return;
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(1);
    p.setColor(stroke);
    c.drawCircle(x, y, r, p);
  }

  private void glyph(Canvas c, Path path, float x, float y, float size, int ink, boolean filled) {
    c.save();
    c.translate(x - size / 2, y - size / 2);
    c.scale(size / 24, size / 24);
    p.setStyle(filled ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
    p.setStrokeWidth(filled ? 1 : 1.8f);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setColor(ink);
    c.drawPath(path, p);
    c.restore();
  }

  @Override public void setAlpha(int a) { }
  @Override public void setColorFilter(ColorFilter f) { }
  @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
