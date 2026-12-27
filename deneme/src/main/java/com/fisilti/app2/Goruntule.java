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

  /** Albüm sayfası: bütün fotoğraflar alt alta; dokununca tam ekran. */
  static void album(MesajActivity a, List<String> paths) {
    Ui ui = a.ui;
    a.screen(Color.BLACK);
    FrameLayout page = (FrameLayout) a.overlay;
    page.setOnClickListener(null);
    ScrollView scroll = new ScrollView(a);
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(0, ui.px(72), 0, ui.px(20));
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inSampleSize = 2;
    for (int i = 0; i < paths.size(); i++) {
      String path = paths.get(i);
      ImageView v = new ImageView(a);
      v.setImageBitmap(BitmapFactory.decodeFile(path, o));
      v.setAdjustViewBounds(true);
      v.setOnClickListener(x -> photo(a, path));
      col.addView(v, Ui.lp(-1, -2, 0, 0, 0, ui.px(6)));
      ui.enter(v, 0, 40, .9f, 350, Math.min(i, 6) * 60);
    }
    scroll.addView(col);
    page.addView(scroll, -1, -1);
    TextView title = ui.center(paths.size() + " fotoğraf", 18, Color.WHITE, ui.bold);
    page.addView(title, Ui.at(ui.px(70), ui.px(14), ui.px(250), ui.px(46)));
    TextView x = round(a, "✕");
    x.setOnClickListener(v -> a.close());
    page.addView(x, Ui.at(ui.px(14), ui.px(14), ui.px(46), ui.px(46)));
  }

  /** Alttaki yanıt çubuğu: kamera, yazı, çıkartma, gönder. */
  private static void replyBar(MesajActivity a, FrameLayout page, String preview) {
    Ui ui = a.ui;
    LinearLayout row = new LinearLayout(a);
    row.setGravity(Gravity.CENTER_VERTICAL);
    ImageView cam = ui.iconView(Ui.I_CAM, Color.WHITE, 22);
    cam.setBackground(ui.pill(ui.accent, 99, 0));
    cam.setContentDescription("Kamerayla yanıtla");
    cam.setOnClickListener(v -> { a.close(); a.camera(); a.shotReply = preview; });
    EditText text = new EditText(a);
    text.setHint("Yanıtla…");
    text.setTextColor(Color.WHITE);
    text.setHintTextColor(0x99FFFFFF);
    text.setTextSize(0, 15.5f * ui.u);
    text.setSingleLine();
    text.setBackground(ui.pill(0x55222222, 99, 0x66FFFFFF));
    text.setPadding(ui.px(16), 0, ui.px(16), 0);
    text.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEND);
    TextView sticker = round(a, "💟");
    sticker.setContentDescription("Çıkartmayla yanıtla");
    sticker.setOnClickListener(v -> { a.close(); a.toggleStickers(); a.shotReply = preview; });
    TextView send = round(a, "➤");
    send.setContentDescription("Gönder");
    Runnable go = () -> {
      String t = text.getText().toString().trim();
      if (t.isEmpty()) return;
      try { a.close(); a.send(new JSONObject().put("text", t).put("reply", preview)); a.say("Yanıt gönderildi"); }
      catch (org.json.JSONException e) { }
    };
    send.setOnClickListener(v -> go.run());
    text.setOnEditorActionListener((v, id, e) -> { go.run(); return true; });
    row.addView(cam, Ui.lp(ui.px(46), ui.px(46), 0, 0, ui.px(8), 0));
    row.addView(text, new LinearLayout.LayoutParams(0, ui.px(46), 1));
    row.addView(sticker, Ui.lp(ui.px(46), ui.px(46), ui.px(8), 0, 0, 0));
    row.addView(send, Ui.lp(ui.px(46), ui.px(46), ui.px(8), 0, 0, 0));
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    l.setMargins(ui.px(12), 0, ui.px(12), ui.px(14));
    page.addView(row, l);
  }

  /** Fotoğraf: iki parmakla / çift dokunuşla büyüt, yana kaydırınca diğeri, aşağı kaydırınca kapat. */
  static void photo(MesajActivity a, String path) {
    List<String> all = new ArrayList<>();
    for (int i = 0; i < a.list.length(); i++) {
      JSONObject m = a.list.optJSONObject(i);
      if (m.has("img") && !m.has("vid")) all.add(m.optString("img"));
    }
    if (!all.contains(path)) { all.clear(); all.add(path); }
    Ui ui = a.ui;
    a.screen(Color.BLACK);
    FrameLayout page = (FrameLayout) a.overlay;
    page.setOnClickListener(null);
    Zoom view = new Zoom(a, all, all.indexOf(path));
    page.addView(view, -1, -1);
    if (!view.show()) { a.say("Fotoğraf açılamadı"); a.close(); return; }
    TextView x = round(a, "✕");
    x.setOnClickListener(v -> a.close());
    page.addView(x, Ui.at(ui.px(14), ui.px(14), ui.px(46), ui.px(46)));
    TextView save = round(a, "⬇");
    save.setContentDescription("Kaydet");
    save.setOnClickListener(v -> save(a, view.path()));
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(ui.px(46), ui.px(46), Gravity.TOP | Gravity.RIGHT);
    l.topMargin = l.rightMargin = ui.px(14);
    page.addView(save, l);
    replyBar(a, page, "📷 Fotoğraf");
    ui.enter(view, 0, 0, .8f, 300, 0);
  }

  private static TextView round(MesajActivity a, String s) {
    TextView t = a.ui.center(s, 20, Color.WHITE, a.ui.bold);
    t.setBackground(a.ui.pill(0x66000000, 99, 0x55FFFFFF));
    Ui.press(t);
    return t;
  }

  static void save(MesajActivity a, String path) {
    if (Build.VERSION.SDK_INT < 29) { a.say("Kaydetmek için Android 10 gerekli"); return; }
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
    } catch (Exception e) { a.say("Kaydedilemedi"); }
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
        if (Math.abs(drag) > getHeight() * .14f) a.close();
        else if (Math.abs(side) > getWidth() * .2f) {
          int next = at + (side < 0 ? 1 : -1);
          if (next >= 0 && next < all.size()) {
            float from = side < 0 ? getWidth() : -getWidth();
            at = next;
            show();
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
    bl.setMargins(ui.px(18), 0, ui.px(18), ui.px(76));
    page.addView(bar, bl);
    TextView x = round(a, "✕");
    x.setOnClickListener(v -> a.close());
    page.addView(x, Ui.at(ui.px(14), ui.px(14), ui.px(46), ui.px(46)));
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
    replyBar(a, page, "🎥 Video");
  }
}
