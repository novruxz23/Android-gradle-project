package com.fisilti.app2;

import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.*;
import org.json.*;

/** WebView'deki tema penceresinin aynısı: klasik temalar, gece koleksiyonu, arka plan kartı. */
final class Temalar {
  /* id -> sayfa rengi, parıltı rengi, vurgu (WebView'deki --bg, --glow1, --accent) */
  private static final String[][] SKIN = {
      {"pembe", "#FFC6DE", "#FFE0EE", "#EE5C9C"}, {"lavanta", "#E2D6FF", "#D8C8FF", "#F06CC0"},
      {"nane", "#CDF3E3", "#BFF0DD", "#FF7FA8"}, {"orman", "#E9F1EE", "#A6E3CD", "#F0592F"},
      {"okyanus", "#DCEBFA", "#B5D8FF", "#FF8A3D"}, {"gece", "#12101F", "#2B2060", "#FF6AA8"},
      {"seftali", "#FFD9C7", "#FFE3D4", "#EE7A55"}, {"cilek", "#FFC9CF", "#FFDDE0", "#E8334F"},
      {"limon", "#FFF3B8", "#FFF7CC", "#FF8FB3"}, {"bulut", "#DDE9F7", "#E6F0FF", "#8FB6F5"},
      {"gunbatimi", "#FFD3B8", "#FFD9A8", "#9A5CE8"}, {"bogurtlen", "#1E0F24", "#4A1A55", "#FF6AB8"},
      {"kahve", "#EAD8C8", "#F2E0CF", "#D9825B"}, {"kiyamet", "#0C120A", "#1E3A12", "#8CFF3C"}};

  /** Tema seçilince ekran yeniden kurulur; pencere aynı yerde açık kalsın. */
  static int reopen = -1, classicX, nightX;

  private final MesajActivity a;
  private final Ui ui;
  private ScrollView sheet;
  private HorizontalScrollView classic, night;

  Temalar(MesajActivity a) { this.a = a; ui = a.ui; }

  private int px(float v) { return ui.px(v); }

  void open(boolean again) {
    LinearLayout col = a.panels.sheet(!again);
    sheet = (ScrollView) col.getParent();
    if (again) { a.overlay.animate().cancel(); a.overlay.setAlpha(1); }

    TextView badge = ui.center("🎨", 32, Color.BLACK, Typeface.DEFAULT);
    badge.setBackground(ui.grad(24, Ui.mix(ui.accent, Color.WHITE, .7f), Ui.mix(ui.accent, Color.WHITE, .3f)));
    badge.setElevation(px(6));
    col.addView(badge, Ui.lp(px(64), px(64), 0, 0, 0, 0));
    if (!again) ui.enter(badge, 0, 0, .3f, 600, 100);
    col.addView(ui.center("Tema", 26, ui.fg, ui.black), Ui.lp(-1, -2, 0, px(12), 0, 0));

    head(col, "KLASİK TEMALAR");
    LinearLayout row = new LinearLayout(a);
    row.setPadding(px(18), px(8), px(18), px(12));
    row.setClipToPadding(false);
    LinearLayout nights = new LinearLayout(a);
    nights.setPadding(px(18), px(8), px(18), px(12));
    nights.setClipToPadding(false);
    LinearLayout column = null;
    int wide = a.root.getWidth(), c = 0, w = 0;
    for (String id : a.lines("order.txt")) {
      int n = Arrays.asList(a.ID).indexOf(id);
      if (n < 0) continue;
      boolean wall = id.matches("w\\d+");
      View card = wall ? new Night(n) : new Classic(n);
      card.setContentDescription(a.NAMES[n]);
      card.setOnClickListener(v -> choose(n));
      Ui.press(card);
      if (wall) {
        nights.addView(card, Ui.lp((int) (wide * .34f), (int) (wide * .34f * 15 / 9), 0, 0, px(12), 0));
        if (!again) ui.enter(card, 26, 0, .9f, 420, 180 + Math.min(w++, 5) * 45);
      } else {
        if (column == null || column.getChildCount() == 2) {
          column = new LinearLayout(a);
          column.setOrientation(LinearLayout.VERTICAL);
          column.setClipChildren(false);
          row.addView(column);
        }
        column.addView(card, Ui.lp((int) (wide * .38f), px(116), 0, 0, px(12), px(12)));
        if (!again) ui.enter(card, 0, 22, .9f, 420, 120 + Math.min(c++, 7) * 45);
      }
    }
    classic = scroller(col, row);
    head(col, "GECE KOLEKSİYONU");
    night = scroller(col, nights);

    head(col, "ARKA PLAN");
    background(col);
    TextView done = ui.primary("Bitti");
    done.setOnClickListener(v -> a.close());
    col.addView(done, Ui.lp(-1, px(54), 0, px(14), 0, 0));

    if (again) {
      int y = reopen;
      Ui.ready(sheet, () -> sheet.post(() -> { sheet.scrollTo(0, y); classic.scrollTo(classicX, 0); night.scrollTo(nightX, 0); }));
    }
    reopen = -1;
  }

  private void head(LinearLayout col, String s) {
    TextView t = ui.label(s, 13, ui.accent, ui.black);
    t.setLetterSpacing(.06f);
    col.addView(t, Ui.lp(-1, -2, px(4), px(16), 0, px(2)));
  }

  private HorizontalScrollView scroller(LinearLayout col, LinearLayout row) {
    HorizontalScrollView h = new HorizontalScrollView(a);
    h.setHorizontalScrollBarEnabled(false);
    h.addView(row);
    col.addView(h, Ui.lp(-1, -2, -px(18), 0, -px(18), 0));
    return h;
  }

  private void choose(int n) {
    if (n == a.tema) return;
    a.getSharedPreferences("mesaj", 0).edit().putInt("tema", n).apply();
    try { a.sync.write("room/skin", new JSONObject().put("name", a.ID[n]).put("by", a.sync.id).put("ts", System.currentTimeMillis())); }
    catch (JSONException e) { }
    reopen = sheet.getScrollY();
    classicX = classic.getScrollX();
    nightX = night.getScrollX();
    a.recreate();
    a.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
  }

  private void background(LinearLayout col) {
    File photo = new File(a.getFilesDir(), "arka.jpg");
    boolean has = photo.exists();
    LinearLayout box = new LinearLayout(a);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setBackground(ui.pill(ui.soft(.45f), 22, ui.line));
    box.setPadding(px(12), px(12), px(12), px(12));
    LinearLayout top = new LinearLayout(a);
    ImageView preview = new ImageView(a);
    preview.setImageBitmap(has ? a.small(photo.getPath(), px(96)) : sample(a.res("m_bg"), 6));
    preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
    preview.setBackground(ui.pill(ui.surf, 16, 0));
    preview.setClipToOutline(true);
    top.addView(preview, px(72), px(108));
    LinearLayout side = new LinearLayout(a);
    side.setOrientation(LinearLayout.VERTICAL);
    side.addView(ui.label("Sohbet arka planı", 15, ui.fg, ui.bold));
    side.addView(ui.label(has ? "Kendi fotoğrafın (sevgiline de gider)" : "Temanın kendi resmi", 12.5f, Ui.alpha(ui.fg, .7f), ui.medium),
        Ui.lp(-1, -2, 0, px(5), 0, px(8)));
    TextView pick = ui.primary(has ? "📷 Fotoğrafı değiştir" : "📷 Fotoğraf seç");
    pick.setTextSize(0, 14 * ui.u);
    pick.setOnClickListener(v -> a.startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 7));
    side.addView(pick, -1, px(46));
    if (has) {
      TextView remove = ui.center("Fotoğrafı kaldır", 13.5f, ui.accent, ui.bold);
      remove.setPadding(0, px(9), 0, 0);
      remove.setOnClickListener(v -> { a.close(); a.backgroundPhoto(null); });
      side.addView(remove, -1, -2);
    }
    top.addView(side, Ui.lp(0, -2, px(12), 0, 0, 0));
    ((LinearLayout.LayoutParams) side.getLayoutParams()).weight = 1;
    box.addView(top, -1, -2);
    if (has) {
      JSONObject d = a.sync.docs.optJSONObject("room/bgphoto");
      SeekBar dim = new SeekBar(a);
      dim.setMax(70);
      dim.setProgress((int) Math.round((d == null ? .25 : d.optDouble("dim", .25)) * 100));
      dim.getProgressDrawable().setTint(ui.accent);
      dim.getThumb().setTint(ui.accent);
      dim.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
        public void onProgressChanged(SeekBar s, int v, boolean user) {
          if (user) a.back.setColorFilter(Color.argb(v * 255 / 100, 0, 0, 0), PorterDuff.Mode.SRC_ATOP);
        }
        public void onStartTrackingTouch(SeekBar s) { }
        public void onStopTrackingTouch(SeekBar s) {
          try { a.sync.write("room/bgphoto", new JSONObject().put("d", "").put("dim", s.getProgress() / 100.0)
              .put("by", a.sync.id).put("ts", System.currentTimeMillis())); }
          catch (JSONException e) { }
        }
      });
      LinearLayout perde = new LinearLayout(a);
      perde.setGravity(Gravity.CENTER_VERTICAL);
      perde.addView(ui.label("Perde", 13, ui.fg, ui.semi));
      perde.addView(dim, Ui.lp(0, -2, px(4), 0, 0, 0));
      ((LinearLayout.LayoutParams) dim.getLayoutParams()).weight = 1;
      box.addView(perde, Ui.lp(-1, px(40), 0, px(8), 0, 0));
    }
    col.addView(box, Ui.lp(-1, -2, 0, px(6), 0, 0));
  }

  private Bitmap sample(int res, int by) {
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inSampleSize = by;
    return BitmapFactory.decodeResource(a.getResources(), res, o);
  }

  /** İçinde küçük bir sohbet görünen klasik tema kartı. */
  private final class Classic extends View {
    final int n;
    final Paint p = new Paint(1);
    int bg = 0, glow = 0, accent = 0;

    Classic(int n) {
      super(a);
      this.n = n;
      bg = glow = a.SURF[n];
      accent = a.MINE[n];
      for (String[] s : SKIN) if (s[0].equals(a.ID[n])) {
        bg = Color.parseColor(s[1]); glow = Color.parseColor(s[2]); accent = Color.parseColor(s[3]);
      }
    }

    private void round(Canvas c, float l, float t, float r, float b, float radius, int color) {
      p.setColor(color);
      c.drawRoundRect(new RectF(l, t, r, b), radius, radius, p);
    }

    @Override protected void onDraw(Canvas c) {
      float u = ui.u, w = getWidth(), h = getHeight(), m = 3 * u;
      boolean on = n == a.tema;
      round(c, 0, 3 * u, w, h, 24 * u, a.LINE[n]);
      round(c, 0, 0, w, h - 3 * u, 24 * u, bg);
      p.setShader(new LinearGradient(8 * u, 8 * u, w - 8 * u, 76 * u, new int[]{glow, bg, a.MINE[n]}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP));
      c.drawRoundRect(new RectF(8 * u, 8 * u, w - 8 * u, 82 * u), 17 * u, 17 * u, p);
      p.setShader(null);
      round(c, 17 * u, 19 * u, 17 * u + (w - 16 * u) * .5f, 35 * u, 8 * u, a.SURF[n]);
      round(c, w - 17 * u - (w - 16 * u) * .56f, 41 * u, w - 17 * u, 57 * u, 8 * u, a.MINE[n]);
      round(c, 17 * u, 67 * u, 17 * u + (w - 16 * u) * .34f, 74 * u, 4 * u, accent);
      p.setTypeface(ui.bold);
      p.setTextSize(13.5f * u);
      p.setTextAlign(Paint.Align.CENTER);
      p.setColor(Color.luminance(bg) < .2f ? Color.WHITE : a.ui.dark ? 0xFF2A1830 : Ui.mix(a.MINE[n], Color.BLACK, .55f));
      c.drawText(a.NAMES[n], w / 2, h - 13 * u, p);
      if (on) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(m);
        p.setColor(ui.accent);
        c.drawRoundRect(new RectF(m / 2, m / 2, w - m / 2, h - 3 * u - m / 2), 23 * u, 23 * u, p);
        p.setStyle(Paint.Style.FILL);
        tick(c, p, w - 17 * u, 17 * u);
      }
    }
  }

  private void tick(Canvas c, Paint p, float x, float y) {
    float u = ui.u;
    p.setColor(ui.accent);
    c.drawCircle(x, y, 12 * u, p);
    p.setColor(Color.WHITE);
    p.setTextSize(15 * u);
    p.setTextAlign(Paint.Align.CENTER);
    c.drawText("✓", x, y + 5 * u, p);
  }

  /** Gece koleksiyonu: temanın duvar kâğıdı, altında adı. */
  private final class Night extends View {
    final int n;
    final Paint p = new Paint(3);
    final Bitmap picture;

    Night(int n) {
      super(a);
      this.n = n;
      picture = sample(a.getResources().getIdentifier("m_bg_" + a.ID[n], "drawable", a.getPackageName()), 4);
    }

    @Override protected void onDraw(Canvas c) {
      float u = ui.u, w = getWidth(), h = getHeight();
      Path clip = new Path();
      clip.addRoundRect(new RectF(0, 0, w, h), 24 * u, 24 * u, Path.Direction.CW);
      c.save();
      c.clipPath(clip);
      c.drawColor(a.SURF[n]);
      if (picture != null) {
        float s = Math.max(w / picture.getWidth(), h / picture.getHeight());
        float bw = picture.getWidth() * s, bh = picture.getHeight() * s;
        c.drawBitmap(picture, null, new RectF((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2), p);
      }
      p.setShader(new LinearGradient(0, h - 70 * u, 0, h, 0, 0xCC000000, Shader.TileMode.CLAMP));
      c.drawRect(0, h - 70 * u, w, h, p);
      p.setShader(null);
      c.restore();
      p.setColor(Color.WHITE);
      p.setTypeface(ui.bold);
      p.setTextSize(13 * u);
      p.setTextAlign(Paint.Align.CENTER);
      List<String> names = new ArrayList<>();
      String line = "";
      for (String word : a.NAMES[n].split(" ")) {
        if (!line.isEmpty() && p.measureText(line + " " + word) > w - 14 * u) { names.add(line); line = word; }
        else line = line.isEmpty() ? word : line + " " + word;
      }
      names.add(line);
      for (int i = 0; i < names.size(); i++) c.drawText(names.get(i), w / 2, h - 12 * u - (names.size() - 1 - i) * 16 * u, p);
      if (n == a.tema) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3 * u);
        p.setColor(ui.accent);
        c.drawRoundRect(new RectF(1.5f * u, 1.5f * u, w - 1.5f * u, h - 1.5f * u), 23 * u, 23 * u, p);
        p.setStyle(Paint.Style.FILL);
        tick(c, p, w - 19 * u, 19 * u);
      }
    }
  }
}
