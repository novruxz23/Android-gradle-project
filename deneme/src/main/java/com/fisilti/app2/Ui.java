package com.fisilti.app2;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.widget.*;
import java.io.*;

/** Ortak çizim, renk ve animasyon yardımcıları. Ölçüler 392px genişlikli ekrana göre. */
final class Ui {
  final Context c;
  final float u;
  final Typeface normal, medium, semi, bold, black;
  /** accent: vurgu, mine: balon, surf: yüzey, line: çizgi, fg: yazı */
  int accent, mine, surf, line, fg;

  Ui(Context c) {
    this.c = c;
    u = Math.min(c.getResources().getDisplayMetrics().widthPixels, c.getResources().getDisplayMetrics().heightPixels) / 392f;
    normal = font(400); medium = font(500); semi = font(600); bold = font(700); black = font(800);
    theme();
  }

  boolean dark;

  /** Kart zemini: açık temada beyaza, koyu temada hafifçe aydınlığa doğru. */
  int soft(float t) { return mix(surf, Color.WHITE, dark ? t * .12f : t); }

  void theme() {
    int tema = c.getSharedPreferences("mesaj", 0).getInt("tema", 0), i = 0;
    String[] a = null;
    try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("themes.txt"), "UTF-8"))) {
      for (String l; (l = r.readLine()) != null; i++) if (i == tema || i == 0) a = l.split("\\|");
    } catch (IOException e) { }
    if (a == null) a = "pembe|Pembe|#F06BA5|#EE5C9C|#FFFFFF|#FFE4F0|#F6A6C8|#7A1D4A|#FFFFFF".split("\\|");
    mine = Color.parseColor(a[2]); accent = Color.parseColor(a[3]); surf = Color.parseColor(a[5]);
    line = Color.parseColor(a[6]); fg = Color.parseColor(a[7]);
    dark = Color.luminance(surf) < .2f;
    if (dark) accent = mix(mine, Color.WHITE, .28f); // koyu temalarda çip rengi zeminle aynı
    else if (accent == surf || Color.luminance(accent) > .75f) accent = mine; // açık çipli temalar
  }

  Typeface font(int w) {
    if (android.os.Build.VERSION.SDK_INT >= 26)
      return new Typeface.Builder(c.getAssets(), "font/dm.ttf").setFontVariationSettings("'wght' " + w + ", 'opsz' 16").build();
    return Typeface.createFromAsset(c.getAssets(), "font/dm.ttf");
  }

  int px(float v) { return Math.round(v * u); }

  static int mix(int a, int b, float t) {
    return Color.argb(Math.round(Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t), Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
        Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t), Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
  }

  static int alpha(int color, float a) { return (color & 0xFFFFFF) | Math.round(a * 255) << 24; }

  GradientDrawable pill(int fill, float radius, int stroke) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(fill); g.setCornerRadius(px(radius));
    if (stroke != 0) g.setStroke(px(1.2f), stroke);
    return g;
  }

  GradientDrawable grad(float radius, int... colors) {
    GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors);
    g.setCornerRadius(px(radius));
    return g;
  }

  /** Alt kenarında koyu "3B" gölge olan düğme zemini. */
  Drawable raised(float radius, int fill, int edge) {
    LayerDrawable d = new LayerDrawable(new Drawable[]{pill(edge, radius, 0), pill(fill, radius, 0)});
    d.setLayerInset(1, 0, 0, 0, px(4));
    return d;
  }

  TextView label(String s, float size, int color, Typeface f) {
    TextView t = new TextView(c);
    t.setText(s); t.setTextSize(0, size * u); t.setTextColor(color); t.setTypeface(f);
    t.setIncludeFontPadding(false);
    return t;
  }

  TextView center(String s, float size, int color, Typeface f) {
    TextView t = label(s, size, color, f);
    t.setGravity(Gravity.CENTER);
    return t;
  }

  /** Büyük, kabarık ana düğme. */
  TextView primary(String s) {
    TextView t = center(s, 16, Color.WHITE, bold);
    t.setBackground(raised(20, accent, mix(accent, Color.BLACK, .22f)));
    t.setPadding(0, 0, 0, px(4));
    press(t);
    return t;
  }

  EditText field(String hint) {
    EditText e = new EditText(c);
    e.setHint(hint); e.setSingleLine(true); e.setTextSize(0, 15.5f * u); e.setTypeface(medium);
    e.setTextColor(fg); e.setHintTextColor(alpha(fg, .45f)); e.setPadding(px(18), 0, px(18), 0);
    e.setBackground(pill(mix(surf, accent, .16f), 18, line));
    return e;
  }

  static LinearLayout.LayoutParams lp(int w, int h, int l, int t, int r, int b) {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
    p.setMargins(l, t, r, b);
    return p;
  }

  static FrameLayout.LayoutParams at(int x, int y, int w, int h) {
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(w, h);
    l.leftMargin = x; l.topMargin = y;
    return l;
  }

  /** Dokununca hafifçe küçülür. */
  static void press(View v) {
    v.setOnTouchListener((x, e) -> {
      if (e.getAction() == MotionEvent.ACTION_DOWN) x.animate().scaleX(.95f).scaleY(.95f).setDuration(90).start();
      else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) x.animate().scaleX(1).scaleY(1).setDuration(160).start();
      return false;
    });
  }

  static PathInterpolator spring() { return new PathInterpolator(.2f, 1.35f, .35f, 1); }

  /**
   * Giriş animasyonu. Başlangıç durumu HEMEN uygulanır ve animasyon ilk çizimden hemen önce başlar:
   * böylece görünüm önce yerine "atılıp" sonra animasyona geçmez.
   */
  void enter(View v, float dx, float dy, float scale, long ms, long delay) {
    v.animate().cancel();
    v.setAlpha(0); v.setTranslationX(px(dx)); v.setTranslationY(px(dy)); v.setScaleX(scale); v.setScaleY(scale);
    ready(v, () -> v.animate().alpha(1).translationX(0).translationY(0).scaleX(1).scaleY(1)
        .setStartDelay(delay).setDuration(ms).setInterpolator(spring()).withLayer().start());
  }

  /** Görünüm yerleşince, ilk kare çizilmeden önce bir kez çalışır. */
  static void ready(View v, Runnable r) {
    v.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
      @Override public boolean onPreDraw() {
        ViewTreeObserver o = v.getViewTreeObserver();
        if (o.isAlive()) o.removeOnPreDrawListener(this);
        r.run();
        return true;
      }
    });
    v.invalidate();
  }

  /* ---- ikonlar: WebView'deki SVG yollarının aynısı (24x24) ---- */
  static final String I_GALLERY = "M4 4h16v16H4zM4 17l5-5 4 4 3-3 4 4",
      I_PHONE = "M7 3h10v18H7zM11 18h2",
      I_ALARM = "M12 5a8 8 0 1 0 0 16 8 8 0 0 0 0-16M12 9v4l3 2M5 3L2 6M19 3l3 3",
      I_SEARCH = "M10.5 4a6.5 6.5 0 1 0 0 13 6.5 6.5 0 0 0 0-13M15.5 15.5L21 21",
      I_USER = "M12 4a4 4 0 1 0 0 8 4 4 0 0 0 0-8M4 21c1-5 15-5 16 0",
      I_FOLDER = "M3 6h6l2 2h10v11H3z",
      I_FRAME = "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18M12 7a5 5 0 1 0 0 10 5 5 0 0 0 0-10",
      I_BRUSH = "M4 20c4 0 6-1 6-4a3 3 0 0 0-6 1zM10 14L20 4",
      I_HEART = "M12 20S3 15 3 9a4.5 4.5 0 0 1 9-1 4.5 4.5 0 0 1 9 1c0 6-9 11-9 11z",
      I_REPLY = "M9 7L4 12l5 5M4 12h9c5 0 7 3 7 7",
      I_COPY = "M9 9h11v11H9zM5 15H4V4h11v1",
      I_EDIT = "M4 20h4L19 9l-4-4L4 16zM13 7l4 4",
      I_UNDO = "M9 4L4 9l5 5M4 9h10a6 6 0 0 1 0 12h-3",
      I_FILE = "M6 3h8l5 5v13H6zM14 3v5h5M9 13h7M9 17h5",
      I_PIN = "M12 21s7-6.3 7-12a7 7 0 0 0-14 0c0 5.7 7 12 7 12zM12 6.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5",
      I_GAME = "M7 8h10a5 5 0 0 1 4.6 7l-.9 2.1a2 2 0 0 1-3.3.6L15 15.5H9l-2.4 2.2a2 2 0 0 1-3.3-.6L2.4 15A5 5 0 0 1 7 8zM7.5 10.5v3M6 12h3M16 11h.01M18 13h.01",
      I_SPEAKER = "M4 9h4l5-4v14l-5-4H4zM16.5 8.5a5 5 0 0 1 0 7M19 6a8.5 8.5 0 0 1 0 12",
      I_MIC = "M8.75 5.75a3.25 3.25 0 0 1 6.5 0v5.5a3.25 3.25 0 0 1-6.5 0zM5.5 11a6.5 6.5 0 0 0 13 0M12 17.5V21M8.5 21h7",
      I_MICOFF = "M8.75 5.75a3.25 3.25 0 0 1 6.5 0v5.5a3.25 3.25 0 0 1-6.5 0zM5.5 11a6.5 6.5 0 0 0 13 0M12 17.5V21M8.5 21h7M3.5 3.5l17 17",
      I_CAM = "M2.5 9a3 3 0 0 1 3-3h7a3 3 0 0 1 3 3v6a3 3 0 0 1-3 3h-7a3 3 0 0 1-3-3zM15.5 10.5l6-3.5v10l-6-3.5",
      I_CAMOFF = "M2.5 9a3 3 0 0 1 3-3h7a3 3 0 0 1 3 3v6a3 3 0 0 1-3 3h-7a3 3 0 0 1-3-3zM15.5 10.5l6-3.5v10l-6-3.5M3 3l18 18",
      I_FLIP = "M4.5 11a7.5 7.5 0 0 1 12.8-4.3L20 9.2M20 4.2v5h-5M19.5 13a7.5 7.5 0 0 1-12.8 4.3L4 14.8M4 19.8v-5h5",
      I_SCREEN = "M2.5 7a3 3 0 0 1 3-3h13a3 3 0 0 1 3 3v7a3 3 0 0 1-3 3h-13a3 3 0 0 1-3-3zM8.5 21h7M12 17v4M12 13.5V8M9.3 10.4L12 7.7l2.7 2.7",
      I_CALL = "M6.6 10.8c1.4 2.8 3.8 5.1 6.6 6.6l2.2-2.2c.3-.3.7-.4 1-.2 1.1.4 2.3.6 3.6.6.6 0 1 .4 1 1V20c0 .6-.4 1-1 1C10.6 21 3 13.4 3 4c0-.6.4-1 1-1h3.5c.6 0 1 .4 1 1 0 1.2.2 2.4.6 3.6.1.3 0 .7-.2 1z",
      I_END = "M2.5 14.5c5-6 14-6 19 0l-2.6 2.6-3.4-2v-2.6c-2.3-.8-4.7-.8-7 0v2.600l-3.4 2z",
      I_DOWN = "M6 9.5l6 6 6-6", I_X = "M6 6l12 12M18 6L6 18", I_PLUS = "M12 5v14M5 12h14",
      I_PIP = "M2.5 7a3 3 0 0 1 3-3h13a3 3 0 0 1 3 3v9a3 3 0 0 1-3 3h-13a3 3 0 0 1-3-3zM12 12h7v5h-7z";

  Drawable icon(String d, int color, float size) { return new Icon(svg(d), color, px(size)); }

  ImageView iconView(String d, int color, float size) {
    ImageView v = new ImageView(c);
    v.setImageDrawable(icon(d, color, size));
    v.setScaleType(ImageView.ScaleType.CENTER);
    return v;
  }

  private static final class Icon extends Drawable {
    final Path path; final Paint p = new Paint(1); final int size;
    Icon(Path path, int color, int size) {
      this.path = path; this.size = size;
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(color);
      p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
    }
    @Override public void draw(Canvas c) {
      c.save();
      c.translate(getBounds().exactCenterX() - size / 2f, getBounds().exactCenterY() - size / 2f);
      c.scale(size / 24f, size / 24f);
      c.drawPath(path, p);
      c.restore();
    }
    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
    @Override public void setAlpha(int a) { p.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
  }

  /** Küçük SVG yol okuyucu: M L H V C S Q A Z (büyük ve küçük harf). */
  static Path svg(String d) {
    Path p = new Path();
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("[A-Za-z]|-?(\\d*\\.\\d+|\\d+)").matcher(d);
    java.util.ArrayList<String> t = new java.util.ArrayList<>();
    while (m.find()) t.add(m.group());
    float x = 0, y = 0, sx = 0, sy = 0, cx = 0, cy = 0;
    char cmd = 'M';
    int[] i = {0};
    while (i[0] < t.size()) {
      if (Character.isLetter(t.get(i[0]).charAt(0))) cmd = t.get(i[0]++).charAt(0);
      char k = Character.toUpperCase(cmd);
      boolean rel = Character.isLowerCase(cmd);
      float ox = rel ? x : 0, oy = rel ? y : 0;
      if (k == 'Z') { p.close(); x = sx; y = sy; cx = x; cy = y; cmd = 'M'; continue; }
      if (k == 'M') { x = ox + n(t, i); y = oy + n(t, i); p.moveTo(x, y); sx = x; sy = y; cx = x; cy = y; cmd = rel ? 'l' : 'L'; }
      else if (k == 'L') { x = ox + n(t, i); y = oy + n(t, i); p.lineTo(x, y); cx = x; cy = y; }
      else if (k == 'H') { x = ox + n(t, i); p.lineTo(x, y); cx = x; cy = y; }
      else if (k == 'V') { y = oy + n(t, i); p.lineTo(x, y); cx = x; cy = y; }
      else if (k == 'C' || k == 'S') {
        float x1 = k == 'C' ? ox + n(t, i) : 2 * x - cx, y1 = k == 'C' ? oy + n(t, i) : 2 * y - cy;
        float x2 = ox + n(t, i), y2 = oy + n(t, i), ex = ox + n(t, i), ey = oy + n(t, i);
        p.cubicTo(x1, y1, x2, y2, ex, ey); cx = x2; cy = y2; x = ex; y = ey;
      } else if (k == 'Q') {
        float x1 = ox + n(t, i), y1 = oy + n(t, i), ex = ox + n(t, i), ey = oy + n(t, i);
        p.quadTo(x1, y1, ex, ey); cx = x1; cy = y1; x = ex; y = ey;
      } else if (k == 'A') {
        float rx = n(t, i), ry = n(t, i), rot = n(t, i), large = n(t, i), sweep = n(t, i), ex = ox + n(t, i), ey = oy + n(t, i);
        arc(p, x, y, ex, ey, Math.abs(rx), Math.abs(ry), rot, large != 0, sweep != 0);
        x = ex; y = ey; cx = x; cy = y;
      } else break;
    }
    return p;
  }

  private static float n(java.util.List<String> t, int[] i) { return i[0] < t.size() ? Float.parseFloat(t.get(i[0]++)) : 0; }

  private static void arc(Path p, float x0, float y0, float x, float y, float rx, float ry, float deg, boolean large, boolean sweep) {
    if (rx == 0 || ry == 0) { p.lineTo(x, y); return; }
    double phi = Math.toRadians(deg), cos = Math.cos(phi), sin = Math.sin(phi);
    double dx = (x0 - x) / 2, dy = (y0 - y) / 2, x1 = cos * dx + sin * dy, y1 = -sin * dx + cos * dy;
    double l = x1 * x1 / (rx * rx) + y1 * y1 / (ry * ry);
    if (l > 1) { rx *= Math.sqrt(l); ry *= Math.sqrt(l); }
    double num = rx * rx * ry * ry - rx * rx * y1 * y1 - ry * ry * x1 * x1, den = rx * rx * y1 * y1 + ry * ry * x1 * x1;
    double f = (large == sweep ? -1 : 1) * Math.sqrt(Math.max(0, num / den));
    double cxp = f * rx * y1 / ry, cyp = -f * ry * x1 / rx;
    double cx = cos * cxp - sin * cyp + (x0 + x) / 2, cy = sin * cxp + cos * cyp + (y0 + y) / 2;
    double a0 = Math.atan2((y1 - cyp) / ry, (x1 - cxp) / rx), a1 = Math.atan2((-y1 - cyp) / ry, (-x1 - cxp) / rx), da = a1 - a0;
    if (!sweep && da > 0) da -= 2 * Math.PI; else if (sweep && da < 0) da += 2 * Math.PI;
    int steps = Math.max(8, (int) (Math.abs(da) * 12));
    for (int s = 1; s <= steps; s++) {
      double a = a0 + da * s / steps;
      p.lineTo((float) (cx + rx * Math.cos(a) * cos - ry * Math.sin(a) * sin), (float) (cy + rx * Math.cos(a) * sin + ry * Math.sin(a) * cos));
    }
  }
}
