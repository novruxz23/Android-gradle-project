package com.fisilti.app2;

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
    GridLayout grid = new GridLayout(a);
    grid.setColumnCount(2);
    int gap = ui.px(8), side = ui.px(8), cell = (a.root.getWidth() - side * 2 - gap) / 2, n = paths.size();
    grid.setPadding(side, ui.px(14), side, ui.px(14));
    for (int i = 0, slot = 0; i < n; i++) {
      String path = paths.get(i);
      boolean wide = n % 2 == 1 && i == 0; // tek sayıda ilk fotoğraf boydan boya
      int w = wide ? cell * 2 + gap : cell, h = wide ? Math.round(cell * 1.45f) : Math.round(cell * 1.34f);
      FrameLayout f = new FrameLayout(a);
      f.setBackground(ui.pill(0x66FFFFFF, 22, 0));
      f.setClipToOutline(true);
      f.setElevation(ui.px(6));
      ImageView v = new ImageView(a);
      v.setImageBitmap(a.small(path, w));
      v.setScaleType(ImageView.ScaleType.CENTER_CROP);
      f.addView(v, -1, -1);
      View edge = new View(a);
      edge.setBackground(ui.pill(0, 22, Color.WHITE));
      f.addView(edge, -1, -1);
      Ui.press(f);
      f.setOnClickListener(x -> photo(a, path, paths, () -> album(a, paths)));
      GridLayout.LayoutParams g = new GridLayout.LayoutParams(GridLayout.spec(slot / 2), GridLayout.spec(slot % 2, wide ? 2 : 1));
      g.width = w;
      g.height = h;
      g.setMargins(0, 0, wide || slot % 2 == 1 ? 0 : gap, gap);
      grid.addView(f, g);
      slot += wide ? 2 : 1;
      ui.enter(f, i % 2 == 0 ? -30 : 30, 40, .7f, 560, 60 + Math.min(i, 10) * 70);
    }
    LinearLayout middle = new LinearLayout(a);
    middle.setGravity(Gravity.CENTER);
    middle.addView(grid, -2, -2);
    scroll.addView(middle, -1, -1);
    page.addView(scroll, -1, -1);
    page.addView(rain, -1, -1);
  }

  private static final String[] QUICK = {"❤️", "😂", "😮", "😍", "😢", "👏", "🔥"};

  /** Alttaki yanıt alanı: hızlı emojiler, kamera, yazı, çıkartma, gönder. shown: ekrandaki resim. */
  private static void replyBar(MesajActivity a, FrameLayout page, String preview, java.util.function.Supplier<String> shown) {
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
    faces.setBackground(ui.pill(0x2EFFFFFF, 30, 0x40FFFFFF));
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
    page.addView(x, Ui.at(ui.px(18), ui.px(24), ui.px(46), ui.px(46)));
    TextView count = ui.center(view.count(), 15, Color.WHITE, ui.bold);
    count.setShadowLayer(8, 0, 1, 0xCC000000);
    FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-2, ui.px(46), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
    cl.topMargin = ui.px(24);
    page.addView(count, cl);
    LinearLayout save = new LinearLayout(a);
    save.setGravity(Gravity.CENTER);
    save.setPadding(ui.px(15), 0, ui.px(18), 0);
    save.setBackground(ui.grad(99, Ui.alpha(Ui.mix(ui.accent, Color.WHITE, .25f), .95f), Ui.alpha(ui.accent, .95f)));
    ImageView arrow = ui.iconView("M12 4v11M7 11l5 5 5-5M5 20h14", Color.WHITE, 20);
    TextView word = ui.label("Kaydet", 14, Color.WHITE, ui.bold);
    save.addView(arrow, ui.px(22), ui.px(22));
    save.addView(word, Ui.lp(-2, -2, ui.px(7), 0, 0, 0));
    save.setContentDescription("Galeriye kaydet");
    Ui.press(save);
    Runnable fresh = () -> {
      arrow.setImageDrawable(ui.icon("M12 4v11M7 11l5 5 5-5M5 20h14", Color.WHITE, 20));
      word.setText("Kaydet");
    };
    save.setOnClickListener(v -> {
      if (!save(a, view.path())) return;
      arrow.setImageDrawable(ui.icon("M5 12.5l4.5 4.5L19 7", Color.WHITE, 22));
      word.setText("Kaydedildi");
      ui.enter(arrow, 0, -18, .2f, 520, 0);
    });
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-2, ui.px(46), Gravity.TOP | Gravity.RIGHT);
    l.topMargin = ui.px(24);
    l.rightMargin = ui.px(18);
    page.addView(save, l);
    view.moved = () -> { count.setText(view.count()); fresh.run(); };
    replyBar(a, page, "📷 Fotoğraf", view::path);
    ui.enter(view, 0, 0, .8f, 300, 0);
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
      return true;
    } catch (Exception e) { a.say("Kaydedilemedi"); return false; }
  }

  private static final class Zoom extends View {
    private final List<String> all;
    private int at;
    private Bitmap picture;
    private final Paint paint = new Paint(3);
    private float zoom = 1, x, y, drag, side;
    private final ScaleGestureDetector pinch;
    private final GestureDetector touch;
    private final MesajActivity a;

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
        @Override public boolean onDoubleTap(MotionEvent e) {
          if (zoom > 1) { zoom = 1; x = y = 0; }
          else {
            zoom = 2.5f;
            x = (getWidth() / 2f - e.getX()) * 1.5f;
            y = (getHeight() / 2f - e.getY()) * 1.5f;
            clamp();
          }
          invalidate();
          return true;
        }
        @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
          if (pinch.isInProgress() || e2.getPointerCount() > 1) return true;
          if (zoom > 1) { x -= dx; y -= dy; clamp(); }
          else if (Math.abs(drag) > Math.abs(side)) drag -= dy;
          else if (Math.abs(side) > Math.abs(drag)) side -= dx;
          else if (Math.abs(dx) > Math.abs(dy)) side -= dx;
          else drag -= dy;
          invalidate();
          return true;
        }
      });
    }

    String path() { return all.get(at); }
    String count() { return all.size() > 1 ? at + 1 + " / " + all.size() : ""; }
    Runnable moved;

    boolean show() {
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inJustDecodeBounds = true;
      BitmapFactory.decodeFile(path(), o);
      o.inSampleSize = 1;
      while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 2048) o.inSampleSize *= 2;
      o.inJustDecodeBounds = false;
      picture = BitmapFactory.decodeFile(path(), o);
      zoom = 1;
      x = y = drag = side = 0;
      invalidate();
      return picture != null;
    }

    private float fit() { return Math.min((float) getWidth() / picture.getWidth(), (float) getHeight() / picture.getHeight()); }

    private void clamp() {
      if (picture == null) return;
      float mx = Math.max(0, (picture.getWidth() * fit() * zoom - getWidth()) / 2);
      float my = Math.max(0, (picture.getHeight() * fit() * zoom - getHeight()) / 2);
      x = Math.max(-mx, Math.min(mx, x));
      y = Math.max(-my, Math.min(my, y));
      invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
      pinch.onTouchEvent(e);
      touch.onTouchEvent(e);
      if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
        if (Math.abs(drag) > getHeight() * .14f) a.dismiss();
        else if (Math.abs(side) > getWidth() * .2f) {
          int next = at + (side < 0 ? 1 : -1);
          if (next >= 0 && next < all.size()) {
            float from = side < 0 ? getWidth() : -getWidth();
            at = next;
            show();
            if (moved != null) moved.run();
            setTranslationX(from);
            animate().translationX(0).setStartDelay(0).setDuration(250).start();
          }
        }
        drag = side = 0;
        invalidate();
      }
      return true;
    }

    @Override protected void onDraw(Canvas c) {
      if (picture == null) return;
      float k = fit() * zoom * (1 - Math.min(.3f, Math.abs(drag) / getHeight()));
      float w = picture.getWidth() * k, h = picture.getHeight() * k;
      float left = (getWidth() - w) / 2 + x + side, top = (getHeight() - h) / 2 + y + drag;
      c.drawBitmap(picture, null, new RectF(left, top, left + w, top + h), paint);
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
