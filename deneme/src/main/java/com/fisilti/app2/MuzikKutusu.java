package com.fisilti.app2;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Müzik paneli: kapak, ekolayzır, ilerleme çubuğu, düğmeler, liste ve JAM anahtarı. */
final class MuzikKutusu {
  private static final String PLAY = "M8 5v14l11-7z", PAUSE = "M6 5h4v14H6zM14 5h4v14h-4z",
      PREV = "M6 6h2v12H6zM9.5 12l8.5 6V6z", NEXT = "M6 18l8.5-6L6 6v12zM16 6v12h2V6h-2z",
      LOOP = "M7 7h10v3l4-4-4-4v3H5v6h2V7zM17 17H7v-3l-4 4 4 4v-3h12v-6h-2v4z",
      SHUFFLE = "M10.59 9.17L5.41 4L4 5.41l5.17 5.17 1.42-1.41zM14.5 4l2.04 2.04L4 18.59 5.41 20 17.96 7.46 20 9.5V4h-5.5zM14.83 13.41l-1.41 1.41 3.13 3.13L14.5 20H20v-5.5l-2.04 2.04-3.13-3.13z";

  private final MesajActivity a;
  private final Ui ui;
  private final Muzik m;
  private Cover disc;
  private Ritim waves, eq;
  private Seek seek;
  private TextView title, now, total, jam;
  private ImageView play, loop, shuffle;
  private Fade blur;
  private LinearLayout list;
  private int listed = -1, shown = -1, sign = -1;

  private MuzikKutusu(MesajActivity a) { this.a = a; ui = a.ui; m = Muzik.get(a); }

  static void open(MesajActivity a) { new MuzikKutusu(a).build(); }

  private int px(float v) { return a.px(v); }

  private void build() {
    a.screen(0x22000000);
    m.ready();
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(px(12), px(12), px(12), px(12));

    LinearLayout head = new LinearLayout(a);
    head.setGravity(Gravity.CENTER_VERTICAL);
    head.addView(ui.label("MÜZİK", 13, Ui.alpha(ui.fg, .6f), ui.black), 0, -2);
    ((LinearLayout.LayoutParams) head.getChildAt(0).getLayoutParams()).width = -2;
    jam = ui.center("", 12.5f, ui.fg, ui.bold);
    jam.setOnClickListener(v -> {
      if (!m.jam && a.getSharedPreferences("mesaj", 0).getString("oda", null) == null) { a.say("Önce sevgilinle eşleş"); return; }
      m.jamSwitch();
    });
    Ui.press(jam);
    head.addView(jam, Ui.lp(-2, px(30), px(12), 0, 0, 0));
    head.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
    ImageView x = ui.iconView(Ui.I_X, ui.fg, 16);
    x.setBackground(ui.pill(Ui.alpha(ui.accent, .14f), 99, 0));
    x.setOnClickListener(v -> a.close());
    head.addView(x, px(30), px(30));
    col.addView(head, -1, px(32));

    disc = new Cover(a, 24);
    FrameLayout art = new FrameLayout(a);
    waves = new Ritim(a, m, ui, a.u, disc, true);
    art.addView(waves, -1, -1);
    art.addView(disc, new FrameLayout.LayoutParams(px(100), px(100), Gravity.CENTER));
    art.setClipChildren(false);
    col.addView(art, Ui.lp(-1, px(122), 0, 0, 0, 0));
    eq = new Ritim(a, m, ui, a.u, disc, false);
    col.addView(eq, center(px(160), px(18), 0, 2));
    title = ui.center("", 16, ui.fg, ui.black);
    col.addView(title, -1, -2);
    col.addView(ui.center("Ahmx", 13, Ui.alpha(ui.fg, .6f), ui.medium), -1, -2);

    LinearLayout bar = new LinearLayout(a);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    now = ui.label("0:00", 11.5f, Ui.alpha(ui.fg, .6f), ui.medium);
    total = ui.label("0:00", 11.5f, Ui.alpha(ui.fg, .6f), ui.medium);
    seek = new Seek(a);
    bar.addView(now);
    bar.addView(seek, new LinearLayout.LayoutParams(0, px(26), 1));
    bar.addView(total);
    col.addView(bar, Ui.lp(-1, -2, 0, px(8), 0, px(2)));

    LinearLayout row = new LinearLayout(a);
    row.setGravity(Gravity.CENTER);
    loop = button(row, LOOP, 34, false, () -> { m.loop = !m.loop; draw(); });
    button(row, PREV, 34, false, m::previous);
    play = button(row, PLAY, 44, true, m::toggle);
    button(row, NEXT, 34, false, m::next);
    shuffle = button(row, SHUFFLE, 34, false, () -> { m.shuffle = !m.shuffle; draw(); });
    col.addView(row, Ui.lp(-1, px(46), 0, px(2), 0, px(4)));

    View line = new View(a);
    line.setBackgroundColor(Ui.alpha(ui.accent, .25f));
    col.addView(line, -1, Math.max(1, px(1)));
    list = new LinearLayout(a);
    list.setOrientation(LinearLayout.VERTICAL);
    col.addView(list, Ui.lp(-1, -2, 0, px(6), 0, 0));
    ScrollView sc = new ScrollView(a);
    sc.setVerticalScrollBarEnabled(false);
    sc.addView(col);
    FrameLayout box = new FrameLayout(a);
    blur = new Fade(a);
    blur.setAlpha(.34f);
    box.addView(blur, -1, -1);
    box.addView(sc, -1, -2);
    box.setBackground(ui.pill(Ui.mix(ui.surf, ui.accent, .2f), 26, Ui.alpha(ui.accent, .3f)));
    box.setClipToOutline(true);
    box.setElevation(px(14));
    box.setClickable(true);
    int width = Math.min(px(236), a.root.getWidth() - px(24));
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(width, -2, Gravity.BOTTOM | Gravity.RIGHT);
    lp.setMargins(px(12), px(70), px(12), px(80));
    Surukle pull = new Surukle(a, sc, px(56), a::close);
    pull.addView(box, -1, -2);
    a.overlay.addView(pull, lp);
    box.setAlpha(0);
    Ui.ready(box, () -> {
      box.setPivotX(box.getWidth() - px(26));
      box.setPivotY(box.getHeight());
      box.setScaleX(.2f); box.setScaleY(.2f); box.setTranslationY(px(20));
      box.animate().alpha(1).scaleX(1).scaleY(1).translationY(0).setDuration(450).setInterpolator(Ui.spring()).start();
    });
    draw();
    m.ui = this::draw;
    box.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
      @Override public void onViewAttachedToWindow(View v) { }
      @Override public void onViewDetachedFromWindow(View v) { m.ui = null; }
    });
    if (m.playing()) m.tick();
  }

  private android.graphics.drawable.Drawable toggle(boolean on) {
    Bitmap b = Bitmap.createBitmap(px(34), px(19), Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    Paint p = new Paint(1);
    p.setColor(on ? ui.accent : Ui.alpha(ui.fg, .22f));
    c.drawRoundRect(new RectF(0, 0, b.getWidth(), b.getHeight()), px(10), px(10), p);
    p.setColor(Color.WHITE);
    c.drawCircle(on ? b.getWidth() - px(9.5f) : px(9.5f), px(9.5f), px(7.5f), p);
    return new android.graphics.drawable.BitmapDrawable(a.getResources(), b);
  }

  private LinearLayout.LayoutParams center(int w, int h, int top, int bottom) {
    LinearLayout.LayoutParams p = Ui.lp(w, h, 0, px(top), 0, px(bottom));
    p.gravity = Gravity.CENTER_HORIZONTAL;
    return p;
  }

  private ImageView button(LinearLayout row, String path, int size, boolean main, Runnable r) {
    ImageView v = new ImageView(a);
    v.setImageDrawable(new Fill(path, main ? Color.WHITE : ui.fg, px(main ? 22 : 20)));
    v.setScaleType(ImageView.ScaleType.CENTER);
    if (main) v.setBackground(ui.pill(ui.accent, 99, 0));
    v.setOnClickListener(z -> r.run());
    Ui.press(v);
    row.addView(v, Ui.lp(px(size), px(size), px(7), 0, px(7), 0));
    return v;
  }

  private static String time(int ms) { return ms / 60000 + ":" + (ms / 1000 % 60 < 10 ? "0" : "") + ms / 1000 % 60; }

  private void draw() {
    boolean on = m.playing();
    if (m.index != shown) {
      shown = m.index;
      title.setText(m.name(shown));
      disc.set(m.cover(shown));
      Bitmap art = m.cover(shown); // kapağın bulanığı panelin arkasında
      if (art != null) blur.set(Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(art, 9, 9, true), 72, 72, true));
    }
    int state = (on ? 1 : 0) | (m.loop ? 2 : 0) | (m.shuffle ? 4 : 0) | (m.jam ? 8 : 0) | m.index << 4;
    int d = m.duration();
    total.setText(time(d));
    if (!seek.drag) { now.setText(time(m.position())); seek.value = d > 0 ? m.position() / (float) d : 0; seek.invalidate(); }
    if (state == sign && listed == m.count()) return;
    sign = state;
    play.setImageDrawable(new Fill(on ? PAUSE : PLAY, Color.WHITE, px(22)));
    loop.setImageDrawable(new Fill(LOOP, m.loop ? ui.accent : ui.fg, px(20)));
    shuffle.setImageDrawable(new Fill(SHUFFLE, m.shuffle ? ui.accent : ui.fg, px(20)));
    jam.setText("JAM");
    jam.setCompoundDrawablesWithIntrinsicBounds(null, null, toggle(m.jam), null);
    jam.setCompoundDrawablePadding(px(8));
    if (!on) disc.animate().scaleX(.93f).scaleY(.93f).setDuration(500).setInterpolator(Ui.spring()).start();
    waves.invalidate();
    eq.invalidate();
    rows(on);
  }

  private void rows(boolean on) {
    boolean fresh = listed != m.count();
    if (fresh) { list.removeAllViews(); listed = m.count(); }
    for (int i = 0; i < m.count(); i++) {
      int n = i;
      if (fresh) {
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(8), 0, px(8), 0);
        TextView num = ui.center("", 12, Ui.alpha(ui.fg, .6f), ui.bold);
        row.addView(num, px(20), -1);
        Cover thumb = new Cover(a, 12);
        thumb.set(m.cover(i));
        row.addView(thumb, Ui.lp(px(28), px(28), px(6), 0, px(10), 0));
        row.addView(ui.label(m.name(i), 14, ui.fg, ui.semi));
        row.setOnClickListener(v -> m.play(n));
        Ui.press(row);
        list.addView(row, Ui.lp(-1, px(38), 0, px(1), 0, px(1)));
        ui.enter(row, 0, 14, .95f, 400, 120 + i * 80);
      }
      LinearLayout row = (LinearLayout) list.getChildAt(i);
      boolean cur = i == m.index;
      row.setBackground(cur ? ui.pill(Ui.alpha(ui.accent, .14f), 14, 0) : null);
      ((TextView) row.getChildAt(0)).setText(cur && on ? "♪" : String.valueOf(i + 1));
      ((TextView) row.getChildAt(2)).setTextColor(cur ? ui.accent : ui.fg);
    }
  }

  /** Dolu SVG simge. */
  static final class Fill extends Drawable {
    private final Path path;
    private final Paint p = new Paint(1);
    private final int size;
    Fill(String d, int color, int size) { path = Ui.svg(d); p.setColor(color); this.size = size; }
    @Override public void draw(Canvas c) {
      c.save();
      c.translate(getBounds().exactCenterX() - size / 2f, getBounds().exactCenterY() - size / 2f);
      c.scale(size / 24f, size / 24f);
      c.drawPath(path, p);
      c.restore();
    }
    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
    @Override public void setAlpha(int x) { p.setAlpha(x); }
    @Override public void setColorFilter(android.graphics.ColorFilter f) { p.setColorFilter(f); }
    @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
  }

  /** Yuvarlak köşeli kapak; kapağı olmayan şarkıda nota. */
  private final class Cover extends View {
    private final Paint p = new Paint(3);
    private final float radius;
    private Bitmap art, old;
    private long since;
    Cover(Context c, float radius) { super(c); this.radius = radius; }
    void set(Bitmap b) {
      if (b == art) return;
      old = art;
      art = b;
      since = android.os.SystemClock.uptimeMillis();
      invalidate();
    }
    private void paint(Canvas c, Bitmap b, int alpha) {
      BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
      Matrix matrix = new Matrix();
      matrix.setScale(getWidth() / (float) b.getWidth(), getHeight() / (float) b.getHeight());
      s.setLocalMatrix(matrix);
      p.setShader(s);
      p.setColor(Color.BLACK);
      p.setAlpha(alpha);
      c.drawRoundRect(new RectF(0, 0, getWidth(), getHeight()), px(radius), px(radius), p);
    }
    @Override protected void onDraw(Canvas c) {
      if (art != null) {
        float q = old == null ? 1 : Math.min(1, (android.os.SystemClock.uptimeMillis() - since) / 380f);
        if (q < 1) { paint(c, old, 255); postInvalidateOnAnimation(); }
        paint(c, art, Math.round(255 * q));
        return;
      }
      RectF r = new RectF(0, 0, getWidth(), getHeight());
      p.setShader(null);
      p.setColor(Ui.mix(ui.surf, ui.accent, .5f));
      c.drawRoundRect(r, px(radius), px(radius), p);
      p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(getHeight() * .5f);
      c.drawText("♫", r.centerX(), r.centerY() + getHeight() * .17f, p);
    }
  }

  /** Panelin arkasındaki bulanık kapak: yenisi eskisinin üstünde belirir. */
  private static final class Fade extends View {
    private final Paint p = new Paint(3);
    private Bitmap art, old;
    private long since;
    Fade(Context c) { super(c); }
    @Override protected void onMeasure(int w, int h) { // boyu içerik belirler
      setMeasuredDimension(MeasureSpec.getMode(w) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(w) : 0,
          MeasureSpec.getMode(h) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(h) : 0);
    }
    void set(Bitmap b) { old = art; art = b; since = android.os.SystemClock.uptimeMillis(); invalidate(); }
    private void paint(Canvas c, Bitmap b, int alpha) {
      float k = Math.max(getWidth() / (float) b.getWidth(), getHeight() / (float) b.getHeight());
      c.save();
      c.translate((getWidth() - b.getWidth() * k) / 2, (getHeight() - b.getHeight() * k) / 2);
      c.scale(k, k);
      p.setAlpha(alpha);
      c.drawBitmap(b, 0, 0, p);
      c.restore();
    }
    @Override protected void onDraw(Canvas c) {
      if (art == null) return;
      float q = old == null ? 1 : Math.min(1, (android.os.SystemClock.uptimeMillis() - since) / 450f);
      if (q < 1) { paint(c, old, 255); postInvalidateOnAnimation(); }
      paint(c, art, Math.round(255 * q));
    }
  }

  private final class Seek extends View {
    float value;
    boolean drag;
    private final Paint p = new Paint(1);
    Seek(Context c) { super(c); }
    @Override protected void onDraw(Canvas c) {
      float l = px(10), r = getWidth() - px(10), y = getHeight() / 2f, x = l + (r - l) * Math.min(1, value);
      p.setStrokeWidth(px(4)); p.setStrokeCap(Paint.Cap.ROUND);
      p.setColor(Ui.alpha(ui.fg, .18f)); c.drawLine(l, y, r, y, p);
      p.setColor(ui.accent); c.drawLine(l, y, x, y, p);
      c.drawCircle(x, y, px(drag ? 8 : 6), p);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
      value = Math.max(0, Math.min(1, (e.getX() - px(10)) / (getWidth() - px(20))));
      int act = e.getActionMasked();
      drag = act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_MOVE;
      getParent().requestDisallowInterceptTouchEvent(drag);
      now.setText(time((int) (value * m.duration())));
      if (act == MotionEvent.ACTION_UP) m.seek((int) (value * m.duration()));
      invalidate();
      return true;
    }
  }
}
