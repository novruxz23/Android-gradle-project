package com.fisilti.app2;

import android.graphics.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;

/** WebView'deki "Çıkartma yap" ekranı: şekil, yazı, yazı rengi, büyüt, döndür, beyaz kenarlık. */
final class CikartmaYap {
  private static final int SIZE = 320;
  private static final String[] SHAPES = {"Köşeli", "Daire", "Kalp", "Yıldız", "Çiçek", "Bulut", "Serbest"};
  private static final String[] ICONS = {"M5 5h14v14H5z", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z",
      "M12 21l-1.4-1.3C5.4 15.4 2 12.3 2 8.5 2 5.4 4.4 3 7.5 3c1.7 0 3.4.8 4.5 2.1C13.1 3.8 14.8 3 16.5 3 19.6 3 22 5.4 22 8.5c0 3.8-3.4 6.9-8.6 11.2z",
      "M12 2.5l2.9 6.1 6.6.8-4.9 4.6 1.3 6.6L12 17.2 6.1 20.6l1.3-6.6L2.5 9.4l6.6-.8z",
      "M12 2a3.5 3.5 0 0 1 3.3 2.4 3.5 3.5 0 0 1 4.3 4.3A3.5 3.5 0 0 1 19.6 15.3 3.5 3.5 0 0 1 15.3 19.6 3.5 3.5 0 0 1 8.7 19.6 3.5 3.5 0 0 1 4.4 15.3 3.5 3.5 0 0 1 4.4 8.7 3.5 3.5 0 0 1 8.7 4.4 3.5 3.5 0 0 1 12 2z",
      "M7 19a4.5 4.5 0 0 1-.8-8.9A6 6 0 0 1 17.7 9 5 5 0 0 1 17 19z", "M3 3h18v18H3z"};
  private static final int[] COLORS = {0xFFE8438F, 0xFFFFFFFF, 0xFF222222, 0xFF3A86FF, 0xFFFFB703};

  private final MesajActivity a;
  private final Ui ui;
  private final Bitmap source;
  private final Bitmap out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
  private int shape, color = COLORS[0];
  private float zoom = 1, turn, cx = SIZE / 2f, cy = SIZE / 2f, textY = SIZE - 52;
  private boolean border = true;
  private String text = "";
  private View stage;
  private SeekBar zoomBar, turnBar;

  CikartmaYap(MesajActivity a, Bitmap source) {
    this.a = a;
    ui = a.ui;
    this.source = source;
  }

  private int px(float v) { return ui.px(v); }

  void open() {
    a.screen(ui.soft(.3f));
    FrameLayout page = (FrameLayout) a.overlay;
    page.setOnClickListener(null);
    page.setClickable(true);
    ScrollView sc = new ScrollView(a);
    sc.setVerticalScrollBarEnabled(false);
    sc.setFillViewport(true);
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER_HORIZONTAL);
    col.setPadding(px(18), px(16), px(18), px(20));
    sc.addView(col);
    page.addView(sc, -1, -1);

    col.addView(ui.center("Çıkartma yap", 23, ui.fg, ui.black), -1, -2);
    col.addView(ui.center("Parmakla sürükle, iki parmakla büyüt ve döndür", 12.5f, Ui.alpha(ui.fg, .65f), ui.medium), Ui.lp(-1, -2, 0, px(6), 0, px(10)));

    stage = stage();
    stage.setBackground(ui.pill(Ui.mix(ui.surf, ui.accent, .14f), 26, ui.line));
    int side = Math.min(px(290), a.root.getWidth() - px(40));
    col.addView(stage, side, side);

    LinearLayout shapes = new LinearLayout(a);
    ImageView[] picks = new ImageView[SHAPES.length];
    for (int i = 0; i < SHAPES.length; i++) {
      int n = i;
      picks[i] = new ImageView(a);
      picks[i].setScaleType(ImageView.ScaleType.CENTER);
      picks[i].setContentDescription(SHAPES[i]);
      picks[i].setOnClickListener(v -> { shape = n; mark(picks); render(); });
      shapes.addView(picks[i], Ui.lp(px(48), px(48), px(3), px(5), px(3), px(3)));
    }
    mark(picks);
    HorizontalScrollView hs = new HorizontalScrollView(a);
    hs.setHorizontalScrollBarEnabled(false);
    hs.addView(shapes);
    col.addView(hs, Ui.lp(-1, -2, 0, px(12), 0, 0));

    EditText field = ui.field("Yazı ekle (isteğe bağlı)");
    field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(18)});
    field.addTextChangedListener(new TextWatcher() {
      public void beforeTextChanged(CharSequence s, int x, int y, int z) { }
      public void onTextChanged(CharSequence s, int x, int y, int z) { }
      public void afterTextChanged(Editable s) { text = s.toString().trim(); render(); }
    });
    col.addView(field, Ui.lp(-1, px(50), 0, px(10), 0, 0));

    LinearLayout colors = new LinearLayout(a);
    colors.setGravity(Gravity.CENTER);
    View[] dots = new View[COLORS.length];
    for (int i = 0; i < COLORS.length; i++) {
      int n = i;
      dots[i] = new View(a);
      dots[i].setOnClickListener(v -> { color = COLORS[n]; dots(dots); render(); });
      colors.addView(dots[i], Ui.lp(px(32), px(32), px(6), 0, px(6), 0));
    }
    dots(dots);
    col.addView(colors, Ui.lp(-1, -2, 0, px(10), 0, 0));

    zoomBar = slider(col, "Büyüt", 460, 60, v -> { zoom = .4f + v / 100f; render(); });
    turnBar = slider(col, "Döndür", 360, 180, v -> { turn = v - 180; render(); });

    CheckBox edge = new CheckBox(a);
    edge.setText("Beyaz kenarlık ve gölge");
    edge.setTextColor(ui.fg);
    edge.setChecked(true);
    edge.getButtonDrawable().setTint(ui.accent);
    edge.setOnCheckedChangeListener((v, on) -> { border = on; render(); });
    col.addView(edge, Ui.lp(-1, -2, 0, px(6), 0, 0));

    LinearLayout actions = new LinearLayout(a);
    TextView cancel = ui.center("Vazgeç", 15, ui.accent, ui.bold);
    cancel.setBackground(ui.pill(ui.soft(.8f), 20, ui.line));
    cancel.setOnClickListener(v -> a.close());
    actions.addView(cancel, Ui.lp(0, px(54), 0, 0, px(10), 0));
    ((LinearLayout.LayoutParams) cancel.getLayoutParams()).weight = 1;
    TextView ok = ui.primary("Çıkartmayı ekle");
    ok.setOnClickListener(v -> save());
    actions.addView(ok, Ui.lp(0, px(54), 0, 0, 0, 0));
    ((LinearLayout.LayoutParams) ok.getLayoutParams()).weight = 1.6f;
    col.addView(actions, Ui.lp(-1, -2, 0, px(12), 0, 0));

    render();
    ui.enter(stage, 0, 20, .8f, 420, 60);
  }

  private void mark(ImageView[] picks) {
    for (int i = 0; i < picks.length; i++) {
      boolean on = i == shape;
      picks[i].setImageDrawable(new MuzikKutusu.Fill(ICONS[i], on ? ui.accent : Ui.alpha(ui.fg, .55f), px(28)));
      android.graphics.drawable.GradientDrawable g = ui.pill(ui.soft(.7f), 16, 0);
      g.setStroke(px(on ? 3 : 1), on ? ui.accent : ui.line);
      picks[i].setBackground(g);
      picks[i].animate().translationY(on ? -px(3) : 0).scaleX(on ? 1.08f : 1).scaleY(on ? 1.08f : 1)
          .setDuration(220).setInterpolator(Ui.spring()).start();
    }
  }

  private void dots(View[] dots) {
    for (int i = 0; i < dots.length; i++) {
      android.graphics.drawable.GradientDrawable g = ui.pill(COLORS[i], 99, 0);
      g.setStroke(px(COLORS[i] == color ? 3 : 1), COLORS[i] == color ? ui.accent : ui.line);
      dots[i].setBackground(g);
    }
  }

  private interface Value { void set(int v); }

  private SeekBar slider(LinearLayout col, String name, int max, int start, Value on) {
    LinearLayout row = new LinearLayout(a);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.addView(ui.label(name, 13, ui.fg, ui.semi), px(58), -2);
    SeekBar bar = new SeekBar(a);
    bar.setMax(max);
    bar.setProgress(start);
    bar.getProgressDrawable().setTint(ui.accent);
    bar.getThumb().setTint(ui.accent);
    bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      public void onProgressChanged(SeekBar s, int v, boolean user) { if (user) on.set(v); }
      public void onStartTrackingTouch(SeekBar s) { }
      public void onStopTrackingTouch(SeekBar s) { }
    });
    row.addView(bar, Ui.lp(0, -2, 0, 0, 0, 0));
    ((LinearLayout.LayoutParams) bar.getLayoutParams()).weight = 1;
    col.addView(row, Ui.lp(-1, px(38), 0, px(6), 0, 0));
    return bar;
  }

  /** Önizleme ve parmak hareketleri. */
  private View stage() {
    return new View(a) {
      final Paint p = new Paint(3);
      float x, y, gap, angle, midX, midY;
      boolean onText;

      @Override protected void onDraw(Canvas c) { c.drawBitmap(out, null, new Rect(0, 0, getWidth(), getHeight()), p); }

      @Override public boolean onTouchEvent(MotionEvent e) {
        getParent().requestDisallowInterceptTouchEvent(true);
        float k = (float) SIZE / getWidth();
        int action = e.getActionMasked();
        if (e.getPointerCount() > 1) {
          float dx = e.getX(1) - e.getX(0), dy = e.getY(1) - e.getY(0);
          float d = (float) Math.hypot(dx, dy), an = (float) Math.toDegrees(Math.atan2(dy, dx));
          float mx = (e.getX(0) + e.getX(1)) / 2, my = (e.getY(0) + e.getY(1)) / 2;
          if (action == MotionEvent.ACTION_MOVE && gap > 0) {
            cx += (mx - midX) * k;
            cy += (my - midY) * k;
            zoom = Math.max(.4f, Math.min(5, zoom * d / gap));
            turn += an - angle;
            turn = ((turn + 540) % 360) - 180;
            zoomBar.setProgress(Math.round((zoom - .4f) * 100));
            turnBar.setProgress(Math.round(turn + 180));
            render();
          }
          gap = action == MotionEvent.ACTION_POINTER_UP ? 0 : d;
          angle = an;
          midX = mx;
          midY = my;
          x = Float.NaN; // kalan parmak sıçratmasın
          return true;
        }
        gap = 0;
        if (action == MotionEvent.ACTION_DOWN) onText = !text.isEmpty() && Math.abs(e.getY() * k - textY) < 32;
        else if (action == MotionEvent.ACTION_MOVE && !Float.isNaN(x)) {
          if (onText) textY = Math.max(30, Math.min(SIZE - 30, textY + (e.getY() - y) * k));
          else { cx += (e.getX() - x) * k; cy += (e.getY() - y) * k; }
          render();
        }
        x = e.getX();
        y = e.getY();
        return true;
      }
    };
  }

  private Path path(float m) {
    float w = SIZE - 2 * m, c = SIZE / 2f, u = w / 2;
    Path p = new Path();
    switch (SHAPES[shape]) {
      case "Daire": p.addCircle(c, c, u, Path.Direction.CW); break;
      case "Kalp":
        p.moveTo(c, c + u * .95f);
        p.cubicTo(c - u * 1.35f, c + u * .1f, c - u * 1.05f, c - u, c - u * .5f, c - u * .8f);
        p.cubicTo(c - u * .2f, c - u * .72f, c, c - u * .5f, c, c - u * .3f);
        p.cubicTo(c, c - u * .5f, c + u * .2f, c - u * .72f, c + u * .5f, c - u * .8f);
        p.cubicTo(c + u * 1.05f, c - u, c + u * 1.35f, c + u * .1f, c, c + u * .95f);
        break;
      case "Yıldız":
        float big = u * 1.05f, small = big * .52f;
        for (int i = 0; i < 10; i++) {
          double an = -Math.PI / 2 + i * Math.PI / 5;
          float r = i % 2 == 1 ? small : big, x = c + (float) Math.cos(an) * r, y = c + (float) Math.sin(an) * r + 6;
          if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
        break;
      case "Çiçek":
        float ring = u * .8f, petal = u * .27f;
        for (int i = 0; i < 8; i++) {
          double an = i * Math.PI / 4;
          p.addCircle(c + (float) Math.cos(an) * ring, c + (float) Math.sin(an) * ring, petal, Path.Direction.CW);
        }
        p.addCircle(c, c, ring, Path.Direction.CW);
        break;
      case "Bulut":
        float q = w / 100;
        for (int[] b : new int[][]{{28, 64, 20}, {48, 44, 25}, {72, 50, 21}, {80, 68, 15}, {20, 76, 12}})
          p.addCircle(m + b[0] * q, m + b[1] * q, b[2] * q, Path.Direction.CW);
        p.addRect(m + 18 * q, m + 66 * q, m + 84 * q, m + 86 * q, Path.Direction.CW);
        break;
      default:
        float r = SHAPES[shape].equals("Serbest") ? 10 : 64;
        p.addRoundRect(new RectF(m, m, m + w, m + w), r, r, Path.Direction.CW);
    }
    return p;
  }

  private void render() {
    out.eraseColor(0);
    Canvas c = new Canvas(out);
    Paint p = new Paint(3);
    int m = border ? 18 : 6;
    if (border) {
      p.setColor(Color.WHITE);
      p.setShadowLayer(10, 0, 3, 0x52000000);
      c.drawPath(path(m), p);
      p.clearShadowLayer();
    }
    int layer = c.saveLayer(0, 0, SIZE, SIZE, null);
    p.setColor(Color.BLACK);
    c.drawPath(path(border ? m + 7 : m), p);
    Paint inside = new Paint(3);
    inside.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
    int photo = c.saveLayer(0, 0, SIZE, SIZE, inside);
    float s = Math.max((float) SIZE / source.getWidth(), (float) SIZE / source.getHeight()) * zoom;
    c.translate(cx, cy);
    c.rotate(turn);
    c.scale(s, s);
    c.drawBitmap(source, -source.getWidth() / 2f, -source.getHeight() / 2f, new Paint(3));
    c.restoreToCount(photo);
    c.restoreToCount(layer);
    if (!text.isEmpty()) {
      TextPaint t = new TextPaint(1);
      t.setTypeface(ui.black);
      t.setTextAlign(Paint.Align.CENTER);
      float size = 50;
      t.setTextSize(size);
      while (t.measureText(text) > SIZE - 50 && size > 18) t.setTextSize(size -= 2);
      float base = textY - (t.ascent() + t.descent()) / 2;
      t.setStyle(Paint.Style.STROKE);
      t.setStrokeJoin(Paint.Join.ROUND);
      t.setStrokeWidth(Math.max(8, size * .22f));
      t.setColor(color == Color.WHITE ? 0xFF222222 : Color.WHITE);
      c.drawText(text, SIZE / 2f, base, t);
      t.setStyle(Paint.Style.FILL);
      t.setColor(color);
      c.drawText(text, SIZE / 2f, base, t);
    }
    stage.invalidate();
  }

  private void save() {
    try (FileOutputStream f = new FileOutputStream(new File(a.getFilesDir(), "stk_" + System.currentTimeMillis() + ".png"))) {
      out.compress(Bitmap.CompressFormat.PNG, 100, f);
    } catch (IOException e) { a.say("Çıkartma kaydedilemedi"); return; }
    a.close();
    a.showStickers();
  }
}
