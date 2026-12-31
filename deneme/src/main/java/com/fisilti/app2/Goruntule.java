package com.fisilti.app2;

import android.animation.ValueAnimator;
import android.content.ContentValues;
import android.graphics.*;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.JSONObject;

/** Sohbetteki fotoğraf ve videoları tam ekran açar. */
final class Goruntule {
  private Goruntule() { }

  /** Albüm: Instagram gibi üçlü ızgara; seçilen tam ekran açılır, kapatınca buraya döner. */
  static void album(MesajActivity a, List<String> paths) {
    Ui ui = a.ui;
    a.screen(Gul.ZEMIN);
    FrameLayout page = (FrameLayout) a.overlay;
    page.setOnClickListener(null);
    Gul.Yagmur rain = new Gul.Yagmur(a);
    ScrollView scroll = new ScrollView(a);
    scroll.setVerticalScrollBarEnabled(false);
    scroll.setFillViewport(true);
    int gap = ui.px(8), cell = (a.root.getWidth() - gap * 3) / 2, n = paths.size();
    LinearLayout both = new LinearLayout(a);
    both.setGravity(Gravity.CENTER_VERTICAL);
    both.setPadding(gap, ui.px(14), 0, ui.px(14));
    LinearLayout[] side = new LinearLayout[2];
    int[] tall = new int[2];
    for (int i = 0; i < 2; i++) {
      side[i] = new LinearLayout(a);
      side[i].setOrientation(LinearLayout.VERTICAL);
      both.addView(side[i], Ui.lp(cell, -2, 0, 0, gap, 0));
    }
    for (int i = 0; i < n; i++) {
      String path = paths.get(i);
      Bitmap bm = a.small(path, cell);
      // fotoğrafın kendi oranı: hiçbir yeri kesilmez
      int h = bm == null ? cell : Math.round(cell * (float) bm.getHeight() / bm.getWidth());
      int to = tall[0] <= tall[1] ? 0 : 1;
      tall[to] += h + gap;
      FrameLayout f = new FrameLayout(a);
      f.setBackground(ui.pill(0x66FFFFFF, 20, 0));
      f.setClipToOutline(true);
      f.setElevation(ui.px(5));
      ImageView v = new ImageView(a);
      v.setImageBitmap(bm);
      v.setScaleType(ImageView.ScaleType.FIT_CENTER);
      f.addView(v, -1, -1);
      Ui.press(f);
      f.setOnClickListener(x -> photo(a, path, paths, () -> album(a, paths)));
      side[to].addView(f, Ui.lp(cell, h, 0, 0, 0, gap));
      ui.enter(f, to == 0 ? -30 : 30, 40, .8f, 520, 60 + Math.min(i, 10) * 60);
    }
    scroll.addView(both, -1, -1);
    page.addView(scroll, -1, -1);
    page.addView(rain, -1, -1);
  }

  private static final String[] QUICK = {"❤️", "😂", "😮", "😍", "😢", "👏", "🔥"};

  /** Alttaki yanıt alanı: hızlı emojiler, kamera, yazı, çıkartma, gönder. shown: ekrandaki resim. */
  private static LinearLayout replyBar(MesajActivity a, FrameLayout page, String preview, java.util.function.Supplier<String> shown) {
    Ui ui = a.ui;
    java.util.function.LongSupplier ts = () -> {
      String path = shown.get();
      for (int i = a.list.length() - 1; i >= 0; i--) {
        JSONObject m = a.list.optJSONObject(i);
        if (path.equals(m.optString("img")) || path.equals(m.optString("vid"))) return m.optLong("ts");
      }
      return 0;
    };
    java.util.function.Consumer<String> answer = t -> { // görüntüleyici açık kalır
      try {
        a.send(new JSONObject().put("text", t).put("reply", preview).put("rts", ts.getAsLong()));
        a.buzz();
        a.say("Yanıt gönderildi");
      } catch (org.json.JSONException e) { }
    };

    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(ui.px(12), ui.px(30), ui.px(12), ui.px(16));
    col.setBackground(new android.graphics.drawable.GradientDrawable(
        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0, 0x99000000, 0xE6000000}));
    col.setClickable(true);
    col.setClipChildren(false);

    LinearLayout faces = new LinearLayout(a);
    faces.setClipChildren(false);
    faces.setPadding(ui.px(6), 0, ui.px(6), 0);
    for (int i = 0; i < QUICK.length; i++) {
      TextView t = ui.center(QUICK[i], 26, Color.WHITE, ui.bold);
      hold(a, t, QUICK[i], answer);
      faces.addView(t, new LinearLayout.LayoutParams(0, ui.px(52), 1));
      ui.enter(t, 0, 26, .4f, 420, 120 + i * 40);
    }
    col.addView(faces, Ui.lp(-1, -2, 0, 0, 0, ui.px(10)));

    LinearLayout row = new LinearLayout(a);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setBackground(ui.pill(0x2EFFFFFF, 30, 0x66FFFFFF));
    row.setPadding(ui.px(5), ui.px(5), ui.px(5), ui.px(5));
    ImageView cam = ui.iconView(Ui.I_CAM, Color.WHITE, 22);
    cam.setBackground(ui.grad(99, Ui.mix(ui.accent, Color.WHITE, .3f), ui.accent));
    cam.setContentDescription("Kamerayla yanıtla");
    Ui.press(cam);
    cam.setOnClickListener(v -> { long at = ts.getAsLong(); a.returnTo = null; a.close(); a.camera(); a.shotReply = preview; a.shotTs = at; });
    EditText text = new EditText(a);
    text.setHint("Yanıtla…");
    text.setTextColor(Color.WHITE);
    text.setHintTextColor(0xB3FFFFFF);
    text.setTextSize(0, 15.5f * ui.u);
    text.setSingleLine();
    text.setBackground(null);
    text.setPadding(ui.px(13), 0, ui.px(10), 0);
    text.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEND);
    ImageView sticker = ui.iconView("M13 20H8a4 4 0 0 1-4-4V8a4 4 0 0 1 4-4h8a4 4 0 0 1 4 4v5L13 20zM13 20v-3a4 4 0 0 1 4-4h3M9 9.5h.1M14.5 9.5h.1M9 13.5q2 2 4 .5",
        Color.WHITE, 27);
    sticker.setContentDescription("Çıkartmayla yanıtla");
    Ui.press(sticker);
    sticker.setOnClickListener(v -> { long at = ts.getAsLong(); a.returnTo = null; a.close(); a.toggleStickers(); a.shotReply = preview; a.shotTs = at; });
    ImageView send = ui.iconView("M3 5L21 4L13 21L10.5 13zM10.5 13L15 9", Color.WHITE, 22);
    send.setBackground(ui.grad(99, Ui.mix(ui.accent, Color.WHITE, .3f), ui.accent));
    send.setContentDescription("Gönder");
    Ui.press(send);
    send.setVisibility(View.GONE);
    Runnable go = () -> {
      String t = text.getText().toString().trim();
      if (t.isEmpty()) return;
      answer.accept(t);
      text.setText("");
      ((android.view.inputmethod.InputMethodManager) a.getSystemService(MesajActivity.INPUT_METHOD_SERVICE))
          .hideSoftInputFromWindow(text.getWindowToken(), 0);
    };
    send.setOnClickListener(v -> go.run());
    text.setOnEditorActionListener((v, id, e) -> { go.run(); return true; });
    text.addTextChangedListener(new android.text.TextWatcher() {
      public void beforeTextChanged(CharSequence s, int x, int y, int z) { }
      public void onTextChanged(CharSequence s, int x, int y, int z) { }
      public void afterTextChanged(android.text.Editable s) {
        boolean typed = !s.toString().trim().isEmpty();
        if (typed == (send.getVisibility() == View.VISIBLE)) return;
        send.setVisibility(typed ? View.VISIBLE : View.GONE);
        sticker.setVisibility(typed ? View.GONE : View.VISIBLE);
        ui.enter(typed ? send : sticker, 0, 0, .3f, 300, 0);
      }
    });
    row.addView(cam, ui.px(44), ui.px(44));
    row.addView(text, new LinearLayout.LayoutParams(0, ui.px(44), 1));
    row.addView(sticker, ui.px(48), ui.px(44));
    row.addView(send, ui.px(48), ui.px(44));
    col.addView(row, -1, -2);
    page.addView(col, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    return col;
  }

  /** Dokun: emoji yukarı uçar. Basılı tut: büyür ve patlar. İkisi de yanıt olarak gider. */
  private static void hold(MesajActivity a, TextView t, String emoji, java.util.function.Consumer<String> answer) {
    boolean[] done = {false};
    java.util.function.Supplier<float[]> at = () -> {
      int[] v = new int[2], r = new int[2];
      t.getLocationInWindow(v);
      a.root.getLocationInWindow(r);
      return new float[]{v[0] - r[0] + t.getWidth() / 2f, v[1] - r[1] + t.getHeight() / 2f};
    };
    Runnable boom = () -> {
      done[0] = true;
      t.animate().scaleX(1).scaleY(1).translationY(0).setDuration(200).start();
      float[] p = at.get();
      Patlama.burst(a, p[0], p[1] - 150 * a.u, emoji);
      answer.accept(emoji);
    };
    t.setContentDescription(emoji);
    t.setOnTouchListener((v, e) -> {
      int act = e.getActionMasked();
      if (act == MotionEvent.ACTION_DOWN) {
        done[0] = false;
        t.animate().scaleX(1.9f).scaleY(1.9f).translationY(-22 * a.u).setDuration(430).start();
        t.postDelayed(boom, 430);
      } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
        t.removeCallbacks(boom);
        t.animate().scaleX(1).scaleY(1).translationY(0).setDuration(200).start();
        if (act == MotionEvent.ACTION_UP && !done[0]) {
          float[] p = at.get();
          Patlama.fly(a, emoji, p[0], p[1], a.root.getWidth() / 2f, a.root.getHeight() * .42f, true, null);
          answer.accept(emoji);
        }
      }
      return true;
    });
  }

  private static ImageView icon(MesajActivity a, String d) {
    ImageView v = a.ui.iconView(d, Color.WHITE, 22);
    v.setBackground(a.ui.pill(0x66000000, 99, 0x55FFFFFF));
    Ui.press(v);
    return v;
  }

  /** Fotoğraf: iki parmakla / çift dokunuşla büyüt, yana kaydırınca diğeri, aşağı kaydırınca kapat. */
  static void photo(MesajActivity a, String path) {
    List<String> all = new ArrayList<>();
    for (int i = 0; i < a.list.length(); i++) {
      JSONObject m = a.list.optJSONObject(i);
      if (m.has("img") && !m.has("vid")) all.add(m.optString("img"));
    }
    if (!all.contains(path)) { all.clear(); all.add(path); }
    photo(a, path, all, null);
  }

  private static void photo(MesajActivity a, String path, List<String> all, Runnable back) {
    Ui ui = a.ui;
    a.screen(Color.BLACK);
    a.returnTo = back;
    FrameLayout page = (FrameLayout) a.overlay;
    page.setOnClickListener(null);
    Zoom view = new Zoom(a, all, all.indexOf(path));
    page.addView(view, -1, -1);
    if (!view.show()) { a.say("Fotoğraf açılamadı"); a.close(); return; }
    ImageView x = icon(a, Ui.I_X);
    x.setContentDescription("Kapat");
    x.setOnClickListener(v -> a.dismiss());
    FrameLayout top = new FrameLayout(a);
    top.addView(x, Ui.at(ui.px(14), 0, ui.px(42), ui.px(42)));
    TextView count = ui.center(view.count(), 13.5f, Color.WHITE, ui.bold);
    count.setPadding(ui.px(14), ui.px(6), ui.px(14), ui.px(6));
    count.setBackground(ui.pill(0x55000000, 99, 0x33FFFFFF));
    count.setVisibility(all.size() > 1 ? View.VISIBLE : View.GONE);
    top.addView(count, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
    String down = "M12 4v11M7 11l5 5 5-5M5 20h14";
    ImageView save = icon(a, down);
    save.setContentDescription("Galeriye kaydet");
    Runnable fresh = () -> {
      save.setImageDrawable(ui.icon(down, Color.WHITE, 22));
      save.setBackground(ui.pill(0x66000000, 99, 0x55FFFFFF));
    };
    save.setOnClickListener(v -> {
      if (!save(a, view.path())) return;
      save.setImageDrawable(ui.icon("M5 12.5l4.5 4.5L19 7", Color.WHITE, 22));
      save.setBackground(ui.pill(ui.accent, 99, 0));
      ui.enter(save, 0, 0, .4f, 520, 0);
    });
    FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(ui.px(42), ui.px(42), Gravity.RIGHT);
    sl.rightMargin = ui.px(14);
    top.addView(save, sl);
    FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-1, ui.px(42), Gravity.TOP);
    tl.topMargin = ui.px(24);
    page.addView(top, tl);
    LinearLayout bottom = replyBar(a, page, "📷 Fotoğraf", view::path);
    Runnable strip = filmstrip(a, bottom, all, view);
    view.moved = () -> { count.setText(view.count()); fresh.run(); strip.run(); ui.enter(count, 0, 0, .8f, 260, 0); };
    boolean[] bare = {false};
    view.tapped = () -> { // tek dokunuş: yalnız fotoğraf kalsın
      bare[0] = !bare[0];
      for (View v : new View[]{top, bottom}) {
        if (!bare[0]) v.setVisibility(View.VISIBLE);
        v.animate().alpha(bare[0] ? 0 : 1).translationY(bare[0] ? (v == top ? -ui.px(20) : ui.px(30)) : 0).setStartDelay(0).setDuration(200)
            .withEndAction(() -> { if (bare[0]) v.setVisibility(View.INVISIBLE); }).start();
      }
    };
    ui.enter(view, 0, 0, .88f, 320, 0);
  }

  /** Alttaki küçük resim şeridi: seçili olan büyür; dokununca ona gider. */
  private static Runnable filmstrip(MesajActivity a, LinearLayout into, List<String> all, Zoom view) {
    Ui ui = a.ui;
    if (all.size() < 2) return () -> { };
    HorizontalScrollView scroll = new HorizontalScrollView(a);
    scroll.setHorizontalScrollBarEnabled(false);
    scroll.setClipChildren(false);
    LinearLayout row = new LinearLayout(a);
    row.setClipChildren(false);
    row.setPadding(ui.px(4), ui.px(6), ui.px(4), ui.px(6));
    for (int i = 0; i < all.size(); i++) {
      int n = i;
      ImageView v = new ImageView(a);
      v.setScaleType(ImageView.ScaleType.CENTER_CROP);
      v.setBackground(ui.pill(0x33FFFFFF, 11, 0));
      v.setClipToOutline(true);
      v.setOnClickListener(x -> view.go(n));
      row.addView(v, Ui.lp(ui.px(40), ui.px(50), ui.px(4), 0, ui.px(4), 0));
      a.pool.execute(() -> {
        Bitmap b = a.small(all.get(n), ui.px(50));
        a.handler.post(() -> v.setImageBitmap(b));
      });
    }
    scroll.addView(row);
    LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
    l.gravity = Gravity.CENTER_HORIZONTAL;
    l.bottomMargin = ui.px(6);
    into.addView(scroll, 0, l);
    Runnable mark = () -> {
      for (int i = 0; i < row.getChildCount(); i++) {
        boolean on = i == view.index();
        row.getChildAt(i).animate().scaleX(on ? 1.18f : 1).scaleY(on ? 1.18f : 1).alpha(on ? 1 : .5f).setDuration(220).start();
      }
      View now = row.getChildAt(view.index());
      scroll.smoothScrollTo(now.getLeft() - (scroll.getWidth() - now.getWidth()) / 2, 0);
    };
    Ui.ready(scroll, mark);
    return mark;
  }

  private static TextView round(MesajActivity a, String s) {
    TextView t = a.ui.center(s, 20, Color.WHITE, a.ui.bold);
    t.setBackground(a.ui.pill(0x66000000, 99, 0x55FFFFFF));
    Ui.press(t);
    return t;
  }

  static boolean save(MesajActivity a, String path) {
    if (Build.VERSION.SDK_INT < 29) { a.say("Kaydetmek için Android 10 gerekli"); return false; }
    try {
      ContentValues v = new ContentValues();
      v.put("_display_name", "Fisilti_" + System.currentTimeMillis() + ".jpg");
      v.put("mime_type", "image/jpeg");
      v.put("relative_path", "Pictures/Fisilti");
      Uri to = a.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
      try (InputStream in = new FileInputStream(path); OutputStream out = a.getContentResolver().openOutputStream(to)) {
        byte[] b = new byte[65536];
        for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
      }
      a.say("Galeriye kaydedildi");
      Mini.middle(a, Mini.SAVE);
      return true;
    } catch (Exception e) { a.say("Kaydedilemedi"); return false; }
  }

  /** Modern görüntüleyici: parmağı izleyen sayfalar, fotoğrafın renginde bulanık fon, yuvarlak köşeler. */
  private static final class Zoom extends View {
    private final List<String> all;
    private int at;
    private final Map<Integer, Bitmap[]> pages = new HashMap<>(); // {fotoğraf, bulanık fon}
    private final Set<Integer> loading = new HashSet<>();
    private final Paint paint = new Paint(3), shade = new Paint(2);
    private final Matrix matrix = new Matrix();
    private final RectF dst = new RectF();
    private float zoom = 1, x, y, drag, side;
    private ValueAnimator slide;
    private final ScaleGestureDetector pinch;
    private final GestureDetector touch;
    private final MesajActivity a;
    Runnable moved, tapped;

    Zoom(MesajActivity a, List<String> all, int at) {
      super(a);
      this.a = a;
      this.all = all;
      this.at = at;
      pinch = new ScaleGestureDetector(a, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
        @Override public boolean onScale(ScaleGestureDetector d) {
          float next = Math.max(1, Math.min(5, zoom * d.getScaleFactor())), k = next / zoom;
          float fx = d.getFocusX() - getWidth() / 2f, fy = d.getFocusY() - getHeight() / 2f;
          x = fx - (fx - x) * k;
          y = fy - (fy - y) * k;
          zoom = next;
          clamp();
          return true;
        }
      });
      touch = new GestureDetector(a, new GestureDetector.SimpleOnGestureListener() {
        @Override public boolean onDown(MotionEvent e) { return true; }
        @Override public boolean onSingleTapConfirmed(MotionEvent e) {
          if (tapped != null) tapped.run();
          return true;
        }
        @Override public boolean onDoubleTap(MotionEvent e) {
          if (zoom > 1) zoomTo(1, 0, 0);
          else zoomTo(2.5f, (getWidth() / 2f - e.getX()) * 1.5f, (getHeight() / 2f - e.getY()) * 1.5f);
          return true;
        }
        @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
          if (pinch.isInProgress() || e2.getPointerCount() > 1) return true;
          if (zoom > 1) { x -= dx; y -= dy; clamp(); }
          else if (drag != 0) drag -= dy;
          else if (side != 0 || Math.abs(dx) > Math.abs(dy)) {
            boolean edge = side - dx > 0 && Zoom.this.at == 0 || side - dx < 0 && Zoom.this.at == all.size() - 1;
            side -= edge ? dx * .35f : dx; // uçlarda lastik gibi direnir
          } else drag -= dy;
          invalidate();
          return true;
        }
        @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
          if (zoom == 1 && drag == 0 && Math.abs(vx) > 700 && Math.abs(vx) > Math.abs(vy) && side * vx > 0) turn(vx < 0 ? 1 : -1);
          return true;
        }
      });
    }

    String path() { return all.get(at); }
    int index() { return at; }
    String count() { return all.size() > 1 ? at + 1 + " / " + all.size() : ""; }

    private static Bitmap decode(String path) {
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inJustDecodeBounds = true;
      BitmapFactory.decodeFile(path, o);
      o.inSampleSize = 1;
      while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 2048) o.inSampleSize *= 2;
      o.inJustDecodeBounds = false;
      return BitmapFactory.decodeFile(path, o);
    }

    /** Küçültüp kutu bulanıklığı: arka fon fotoğrafın renklerini alır. */
    private static Bitmap soft(Bitmap b) {
      int w = 36, h = Math.max(1, Math.min(96, 36 * b.getHeight() / b.getWidth()));
      Bitmap small = Bitmap.createScaledBitmap(b, w, h, true).copy(Bitmap.Config.ARGB_8888, true);
      int[] in = new int[w * h], out = new int[w * h];
      small.getPixels(in, 0, w, 0, 0, w, h);
      for (int pass = 0; pass < 3; pass++) {
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) {
          int r = 0, g = 0, bl = 0, n = 0;
          for (int q = -2; q <= 2; q++) for (int s = -2; s <= 2; s++) {
            int c = in[Math.max(0, Math.min(h - 1, j + q)) * w + Math.max(0, Math.min(w - 1, i + s))];
            r += Color.red(c); g += Color.green(c); bl += Color.blue(c); n++;
          }
          out[j * w + i] = Color.rgb(r / n, g / n, bl / n);
        }
        System.arraycopy(out, 0, in, 0, in.length);
      }
      small.setPixels(in, 0, w, 0, 0, w, h);
      return small;
    }

    private static Bitmap[] page(String path) {
      Bitmap b = decode(path);
      return b == null ? null : new Bitmap[]{b, soft(b)};
    }

    /** Komşu sayfalar arka planda hazırlanır, uzaktakiler bırakılır. */
    private void around() {
      pages.keySet().removeIf(i -> Math.abs(i - at) > 1);
      for (int i : new int[]{at - 1, at + 1}) {
        if (i < 0 || i >= all.size() || pages.containsKey(i) || !loading.add(i)) continue;
        a.pool.execute(() -> {
          Bitmap[] made = page(all.get(i));
          a.handler.post(() -> {
            loading.remove(i);
            if (made != null && Math.abs(i - at) <= 1) { pages.put(i, made); invalidate(); }
          });
        });
      }
    }

    boolean show() {
      if (!pages.containsKey(at)) {
        Bitmap[] made = page(path());
        if (made != null) pages.put(at, made);
      }
      zoom = 1;
      x = y = drag = side = 0;
      around();
      invalidate();
      return pages.containsKey(at);
    }

    /** Küçük resimden seçme. */
    void go(int i) {
      if (i == at || i < 0 || i >= all.size()) return;
      float from = i > at ? .35f : -.35f;
      at = i;
      show();
      if (moved != null) moved.run();
      setAlpha(.2f);
      setTranslationX(getWidth() * from);
      animate().alpha(1).translationX(0).setStartDelay(0).setDuration(280).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }

    private void turn(int step) {
      int next = at + step;
      if (next < 0 || next >= all.size() || slide != null) return;
      settle(-step * (getWidth() + 18 * a.u), () -> {
        at = next;
        side = 0;
        show();
        if (moved != null) moved.run();
      });
    }

    private void settle(float to, Runnable end) {
      if (slide != null) slide.cancel();
      slide = ValueAnimator.ofFloat(side, to);
      slide.setDuration(260);
      slide.setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f));
      slide.addUpdateListener(v -> { side = (float) v.getAnimatedValue(); invalidate(); });
      slide.addListener(new android.animation.AnimatorListenerAdapter() {
        @Override public void onAnimationEnd(android.animation.Animator x) { slide = null; if (end != null) end.run(); }
      });
      slide.start();
    }

    private void zoomTo(float to, float tx, float ty) {
      float z0 = zoom, x0 = x, y0 = y;
      ValueAnimator v = ValueAnimator.ofFloat(0, 1);
      v.setDuration(260);
      v.setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f));
      v.addUpdateListener(an -> {
        float k = (float) an.getAnimatedValue();
        zoom = z0 + (to - z0) * k;
        x = x0 + (tx - x0) * k;
        y = y0 + (ty - y0) * k;
        clamp();
      });
      v.start();
    }

    /** Fotoğraf üstteki düğmelerle alttaki şeridin arasına yerleşir. */
    private float fit(Bitmap b) {
      return Math.min((getWidth() - 16 * a.u) / b.getWidth(), (getHeight() - 320 * a.u) / b.getHeight());
    }

    private float centre() { return (getHeight() - 320 * a.u) / 2 + 78 * a.u; }

    private void clamp() {
      Bitmap[] now = pages.get(at);
      if (now == null) return;
      float mx = Math.max(0, (now[0].getWidth() * fit(now[0]) * zoom - getWidth()) / 2);
      float my = Math.max(0, (now[0].getHeight() * fit(now[0]) * zoom - getHeight()) / 2);
      x = Math.max(-mx, Math.min(mx, x));
      y = Math.max(-my, Math.min(my, y));
      invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
      if (e.getActionMasked() == MotionEvent.ACTION_DOWN && slide != null) return false;
      pinch.onTouchEvent(e);
      touch.onTouchEvent(e);
      if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
        if (Math.abs(drag) > getHeight() * .13f) a.dismiss();
        else if (drag != 0) {
          ValueAnimator back = ValueAnimator.ofFloat(drag, 0);
          back.setDuration(280);
          back.setInterpolator(Ui.spring());
          back.addUpdateListener(v -> { drag = (float) v.getAnimatedValue(); invalidate(); });
          back.start();
        } else if (side != 0 && slide == null) {
          if (Math.abs(side) > getWidth() * .3f && (side < 0 ? at < all.size() - 1 : at > 0)) turn(side < 0 ? 1 : -1);
          else settle(0, null);
        }
      }
      return true;
    }

    private void backdrop(Canvas c, int i, float alpha) {
      Bitmap[] one = pages.get(i);
      if (one == null || alpha <= 0) return;
      float k = Math.max((float) getWidth() / one[1].getWidth(), (float) getHeight() / one[1].getHeight());
      dst.set(0, 0, one[1].getWidth() * k, one[1].getHeight() * k);
      dst.offset((getWidth() - dst.width()) / 2, (getHeight() - dst.height()) / 2);
      shade.setAlpha((int) (255 * Math.min(1, alpha)));
      c.drawBitmap(one[1], null, dst, shade);
    }

    private void photo(Canvas c, int i, float offset) {
      Bitmap[] one = pages.get(i);
      if (one == null) return;
      Bitmap b = one[0];
      boolean current = i == at;
      float away = Math.min(1, Math.abs(offset) / getWidth());
      float k = fit(b) * (current ? zoom : 1) * (1 - .12f * away) * (1 - Math.min(.3f, Math.abs(drag) / getHeight()));
      float w = b.getWidth() * k, h = b.getHeight() * k;
      float left = (getWidth() - w) / 2 + offset + (current ? x : 0), top = centre() - h / 2 + (current ? y + drag : 0);
      dst.set(left, top, left + w, top + h);
      float round = 22 * a.u * Math.max(0, 2 - (current ? zoom : 1)); // büyütünce köşeler düzleşir
      BitmapShader skin = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
      matrix.setScale(k, k);
      matrix.postTranslate(left, top);
      skin.setLocalMatrix(matrix);
      paint.setShader(skin);
      c.drawRoundRect(dst, round, round, paint);
      paint.setShader(null);
    }

    @Override protected void onDraw(Canvas c) {
      float turn = Math.min(1, Math.abs(side) / Math.max(1, getWidth()));
      int next = side < 0 ? at + 1 : at - 1;
      float fade = 1 - Math.min(1, Math.abs(drag) / (getHeight() * .4f));
      c.drawColor(Color.BLACK);
      backdrop(c, at, fade);
      if (side != 0) backdrop(c, next, turn * fade);
      c.drawColor(0x8C000000);
      photo(c, at, side);
      if (side != 0) photo(c, next, side + (side < 0 ? 1 : -1) * (getWidth() + 18 * a.u));
    }
  }

  /** Video: dokununca durur / devam eder. mirrored: ön kamerada aynalı çekilmiş. */
  static void video(MesajActivity a, String path, boolean mirrored) {
    Ui ui = a.ui;
    a.screen(Color.BLACK);
    FrameLayout page = (FrameLayout) a.overlay;
    page.setOnClickListener(null);
    TextureView view = new TextureView(a);
    page.addView(view, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
    TextView playIcon = round(a, "▶");
    playIcon.setTextSize(0, 30 * ui.u);
    playIcon.setVisibility(View.GONE);
    page.addView(playIcon, new FrameLayout.LayoutParams(ui.px(76), ui.px(76), Gravity.CENTER));
    ProgressBar bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
    bar.setMax(1000);
    bar.getProgressDrawable().setTint(ui.accent);
    FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1, ui.px(8), Gravity.BOTTOM);
    bl.setMargins(ui.px(18), 0, ui.px(18), ui.px(150));
    page.addView(bar, bl);
    ImageView x = icon(a, Ui.I_X);
    x.setOnClickListener(v -> a.close());
    page.addView(x, Ui.at(ui.px(18), ui.px(24), ui.px(46), ui.px(46)));
    if (mirrored) view.setScaleX(-1);
    final MediaPlayer[] player = {null};
    final Surface[] surface = {null};
    Runnable tick = new Runnable() {
      @Override public void run() {
        MediaPlayer p = player[0];
        if (p == null) return;
        if (p.getDuration() > 0) bar.setProgress((int) (p.getCurrentPosition() * 1000L / p.getDuration()));
        bar.postDelayed(this, 100);
      }
    };
    view.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
      public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
        try {
          MediaPlayer p = new MediaPlayer();
          player[0] = p;
          surface[0] = new Surface(st);
          p.setSurface(surface[0]);
          p.setDataSource(path);
          p.setOnVideoSizeChangedListener((mp, vw, vh) -> {
            if (vw == 0 || vh == 0) return;
            float k = Math.min((float) page.getWidth() / vw, (float) page.getHeight() / vh);
            view.setLayoutParams(new FrameLayout.LayoutParams((int) (vw * k), (int) (vh * k), Gravity.CENTER));
          });
          p.setOnPreparedListener(mp -> { mp.start(); bar.post(tick); });
          p.setOnCompletionListener(mp -> playIcon.setVisibility(View.VISIBLE));
          p.prepareAsync();
        } catch (Exception e) { a.say("Video açılamadı"); a.close(); }
      }
      public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { }
      public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
        if (player[0] != null) { player[0].release(); player[0] = null; }
        if (surface[0] != null) surface[0].release();
        return true;
      }
      public void onSurfaceTextureUpdated(SurfaceTexture st) { }
    });
    View.OnClickListener toggle = v -> {
      MediaPlayer p = player[0];
      if (p == null) return;
      if (p.isPlaying()) { p.pause(); playIcon.setVisibility(View.VISIBLE); }
      else { p.start(); playIcon.setVisibility(View.GONE); }
    };
    page.setOnClickListener(toggle);
    playIcon.setOnClickListener(toggle);
    replyBar(a, page, "🎥 Video", () -> path);
  }
}
