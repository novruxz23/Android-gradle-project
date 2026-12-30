package com.fisilti.app2;

import android.Manifest;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.media.CamcorderProfile;
import android.media.ExifInterface;
import android.media.MediaRecorder;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;

/**
 * Kamera ekranı. Ön kamerada görüntü "aynadaki gibi"dir: önizlemede, fotoğrafta ve videoda aynı.
 * Sağ üstteki düğmeyle kapatılabilir.
 */
final class Kamera {
  private static final String[] NAMES = {"Normal", "Pembe", "Yumuşak", "Canlı", "Sıcak", "Soğuk", "Siyah beyaz"};

  private final MesajActivity a;
  private final Ui ui;
  private TextureView view;
  private SurfaceTexture surface;
  private final Paint look = new Paint();
  private Camera.CameraInfo info = new Camera.CameraInfo();
  private FrameLayout page;
  private Shutter shutter;
  private View veil, highlight;
  private ImageView still; // geçişlerde bulanık son kare
  private TextView banner, clock, mirrorButton, flip;
  private View gallery;
  private HorizontalScrollView filters;
  private final TextView[] modes = new TextView[2];
  private long started;

  Kamera(MesajActivity a) { this.a = a; ui = a.ui; }

  private int px(float v) { return ui.px(v); }

  private boolean mirror() { return a.getSharedPreferences("mesaj", 0).getBoolean("ayna", true); }

  private boolean mirrored() { return a.camId == 1 && mirror(); }

  void open() {
    if (!a.allowed(Manifest.permission.CAMERA, 3)) return;
    a.close();
    ((InputMethodManager) a.getSystemService(MesajActivity.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(a.input.getWindowToken(), 0);
    int W = a.root.getWidth(), H = a.tall;
    page = new FrameLayout(a);
    a.overlay = page;
    page.setBackgroundColor(Color.BLACK);
    page.setClickable(true);
    a.slide(page, H);
    view = new TextureView(a);
    a.at(page, view, (W - H * 3 / 4) / 2, 0, H * 3 / 4, H);
    apply();
    view.setLayerType(View.LAYER_TYPE_HARDWARE, look);
    view.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
      public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) { surface = st; start(); }
      public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { }
      public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { return true; }
      public void onSurfaceTextureUpdated(SurfaceTexture st) {
        if (fresh > 0 && --fresh == 0) reveal();
      }
    });

    still = new ImageView(a);
    still.setScaleType(ImageView.ScaleType.FIT_XY);
    still.setVisibility(View.INVISIBLE);
    a.at(page, still, (W - H * 3 / 4) / 2, 0, H * 3 / 4, H);
    veil = new View(a);
    veil.setBackgroundColor(Color.BLACK);
    veil.setAlpha(0);
    page.addView(veil, -1, -1);
    View shade = new View(a);
    shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0, 0xB0000000, 0xF0000000}));
    a.at(page, shade, 0, H - px(250), W, px(250));

    banner = ui.center("", 26, Color.WHITE, ui.black);
    banner.setShadowLayer(12, 0, 2, 0xAA000000);
    banner.setAlpha(0);
    page.addView(banner, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

    TextView x = button("✕", 20);
    x.setOnClickListener(v -> a.close());
    a.at(page, x, px(14), px(14), px(46), px(46));
    mirrorButton = button("", 13);
    mirrorButton.setOnClickListener(v -> {
      a.getSharedPreferences("mesaj", 0).edit().putBoolean("ayna", !mirror()).apply();
      apply();
      mirrorButton.animate().rotationYBy(360).setDuration(400).start();
    });
    a.at(page, mirrorButton, W - px(130), px(14), px(116), px(46));
    clock = ui.center("", 14, Color.WHITE, ui.bold);
    clock.setBackground(ui.pill(0xFFE5383B, 99, 0));
    clock.setVisibility(View.GONE);
    FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(px(84), px(34), Gravity.CENTER_HORIZONTAL);
    cl.topMargin = px(20);
    page.addView(clock, cl);

    LinearLayout row = new LinearLayout(a);
    row.setPadding(px(14), 0, px(14), 0);
    TextView[] chips = new TextView[NAMES.length];
    for (int i = 0; i < NAMES.length; i++) {
      int n = i;
      chips[i] = ui.center(NAMES[i], 11, Color.WHITE, ui.semi);
      a.swatch(chips[i], i, i == a.filter);
      chips[i].setOnClickListener(z -> {
        a.filter = n;
        tint();
        for (int j = 0; j < chips.length; j++) a.swatch(chips[j], j, j == n);
      });
      row.addView(chips[i], new LinearLayout.LayoutParams(px(62), -2));
    }
    filters = new HorizontalScrollView(a);
    filters.setHorizontalScrollBarEnabled(false);
    filters.addView(row);
    a.at(page, filters, 0, H - px(228), W, px(68));

    gallery = new Deste();
    gallery.setContentDescription("Galeriden seç");
    Ui.press(gallery);
    gallery.setOnClickListener(v -> { a.close(); a.pick(); });
    a.at(page, gallery, px(30), H - px(144), px(60), px(60));
    flip = button("", 22);
    flip.setCompoundDrawablesWithIntrinsicBounds(ui.icon(Ui.I_FLIP, Color.WHITE, 24), null, null, null);
    flip.setPadding(px(12), 0, 0, 0);
    flip.setOnClickListener(v -> turnAround());
    a.at(page, flip, W - px(84), H - px(138), px(48), px(48));
    shutter = new Shutter();
    shutter.setContentDescription("Çek");
    shutter.setOnClickListener(v -> shoot());
    a.at(page, shutter, W / 2 - px(46), H - px(160), px(92), px(92));

    highlight = new View(a);
    highlight.setBackground(ui.pill(0xFFEC4899, 99, 0));
    View track = new View(a);
    track.setBackground(ui.pill(0xFF222222, 99, 0));
    a.at(page, track, W / 2 - px(96), H - px(56), px(192), px(38));
    a.at(page, highlight, W / 2 - px(93), H - px(53), px(90), px(32));
    for (int i = 0; i < 2; i++) {
      int n = i;
      modes[i] = ui.center(i == 0 ? "Fotoğraf" : "Video", 13, Color.WHITE, ui.bold);
      modes[i].setOnClickListener(v -> mode(n == 1, true));
      a.at(page, modes[i], W / 2 - px(93) + i * px(96), H - px(53), px(90), px(32));
    }
    mode(a.videoMode, false);
    a.root.addView(page, -1, -1);
  }

  /** Üst üste duran fotoğraf kartları; öndeki, sohbetteki son fotoğraf. */
  private final class Deste extends View {
    private final Paint p = new Paint(3);
    private final RectF r = new RectF();
    private Bitmap last;

    Deste() {
      super(a);
      for (int i = a.list.length() - 1; i >= 0 && last == null; i--) {
        org.json.JSONObject m = a.list.optJSONObject(i);
        if (m != null && m.has("img")) last = a.small(m.optString("img"), px(60));
      }
    }

    private void card(Canvas c, float turn, int fill) {
      float u = getWidth() / 60f;
      c.save();
      c.rotate(turn, getWidth() / 2f, getHeight() / 2f);
      r.set(9 * u, 9 * u, 51 * u, 51 * u);
      p.setShader(null);
      p.setStyle(Paint.Style.FILL);
      p.setColor(fill);
      c.drawRoundRect(r, 12 * u, 12 * u, p);
      c.restore();
    }

    @Override protected void onDraw(Canvas c) {
      float u = getWidth() / 60f;
      card(c, -16, 0x66FFFFFF);
      card(c, 9, Ui.alpha(Ui.mix(ui.accent, Color.WHITE, .45f), .9f));
      p.setStyle(Paint.Style.FILL);
      p.setColor(Color.WHITE);
      r.set(8 * u, 8 * u, 52 * u, 52 * u);
      c.drawRoundRect(r, 13 * u, 13 * u, p);
      r.inset(2.6f * u, 2.6f * u);
      Path clip = new Path();
      clip.addRoundRect(r, 11 * u, 11 * u, Path.Direction.CW);
      c.save();
      c.clipPath(clip);
      if (last != null) {
        float k = Math.max(r.width() / last.getWidth(), r.height() / last.getHeight());
        float w = last.getWidth() * k, h = last.getHeight() * k;
        c.drawBitmap(last, null, new RectF(r.centerX() - w / 2, r.centerY() - h / 2, r.centerX() + w / 2, r.centerY() + h / 2), p);
      } else { // fotoğraf yoksa güneşli dağ simgesi
        p.setShader(new LinearGradient(0, r.top, 0, r.bottom, Ui.mix(ui.accent, Color.WHITE, .5f), ui.accent, Shader.TileMode.CLAMP));
        c.drawRect(r, p);
        p.setShader(null);
        p.setColor(0xFFFFF3B0);
        c.drawCircle(23 * u, 22 * u, 4.5f * u, p);
        p.setColor(Color.WHITE);
        Path hills = new Path();
        hills.moveTo(10 * u, 50 * u);
        hills.lineTo(24 * u, 32 * u);
        hills.lineTo(33 * u, 42 * u);
        hills.lineTo(40 * u, 35 * u);
        hills.lineTo(52 * u, 50 * u);
        hills.close();
        c.drawPath(hills, p);
      }
      c.restore();
    }
  }

  private TextView button(String s, float size) {
    TextView t = ui.center(s, size, Color.WHITE, ui.bold);
    t.setBackground(ui.pill(0x55000000, 99, 0x66FFFFFF));
    Ui.press(t);
    return t;
  }

  private void apply() {
    // ön kameranın önizlemesi zaten aynalıdır; "Ayna" kapalıysa geri çevrilir
    view.setScaleX(a.camId == 1 && !mirror() ? -1 : 1);
    if (mirrorButton != null) {
      mirrorButton.setVisibility(a.camId == 1 ? View.VISIBLE : View.GONE);
      mirrorButton.setText(mirror() ? "🪞 Ayna açık" : "🪞 Ayna kapalı");
    }
  }

  private void tint() {
    Paint p = new Paint();
    if (!a.videoMode) p.setColorFilter(new ColorMatrixColorFilter(a.matrix()));
    look.set(p);
    view.setLayerPaint(look);
  }

  /** Fotoğraf <-> Video: kayan seçici, şekil değiştiren deklanşör, kısa bir göz kırpma ve büyük yazı. */
  private void mode(boolean video, boolean animate) {
    if (a.film != null || animate && video == a.videoMode) return;
    a.videoMode = video;
    tint();
    float x = video ? px(96) : 0, y = video ? px(24) : 0;
    modes[0].setAlpha(video ? .65f : 1);
    modes[1].setAlpha(video ? 1 : .65f);
    if (!animate) {
      highlight.setTranslationX(x);
      filters.setTranslationY(y);
      filters.setAlpha(video ? 0 : 1);
      filters.setVisibility(video ? View.INVISIBLE : View.VISIBLE);
      shutter.video = video ? 1 : 0;
      return;
    }
    highlight.animate().translationX(x).setDuration(320).setInterpolator(Ui.spring()).start();
    filters.setVisibility(View.VISIBLE);
    filters.animate().translationY(y).alpha(video ? 0 : 1).setDuration(260)
        .withEndAction(() -> filters.setVisibility(a.videoMode ? View.INVISIBLE : View.VISIBLE)).start();
    shutter.to(video ? 1 : 0);
    // bulanık kare deklanşöre doğru daire olarak çekilir, altından yeni mod çıkar
    soften(0);
    if (freeze()) {
      float cx = shutter.getLeft() + shutter.getWidth() / 2f - still.getLeft(), cy = shutter.getTop() + shutter.getHeight() / 2f;
      android.animation.Animator circle = ViewAnimationUtils.createCircularReveal(still, (int) cx, (int) cy,
          (float) Math.hypot(still.getWidth(), still.getHeight()), 0);
      circle.setDuration(620);
      circle.addListener(new android.animation.AnimatorListenerAdapter() {
        @Override public void onAnimationEnd(android.animation.Animator x) { still.setVisibility(View.INVISIBLE); }
      });
      circle.start();
    }
    veil.setBackgroundColor(Color.WHITE);
    veil.setAlpha(.5f);
    veil.animate().alpha(0).setDuration(320).withEndAction(() -> veil.setBackgroundColor(Color.BLACK)).start();
    view.animate().cancel();
    float sx = a.camId == 1 && !mirror() ? -1 : 1;
    view.setScaleY(1.18f);
    view.setScaleX(sx * 1.18f);
    view.animate().scaleX(sx).scaleY(1).setDuration(650).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    banner.setText(video ? "🎥 Video" : "📷 Fotoğraf");
    banner.animate().cancel();
    banner.setAlpha(0);
    banner.setScaleX(.5f);
    banner.setScaleY(.5f);
    banner.setTranslationY(px(40));
    banner.animate().alpha(1).scaleX(1).scaleY(1).translationY(0).setStartDelay(0).setDuration(340).setInterpolator(Ui.spring())
        .withEndAction(() -> banner.animate().alpha(0).translationY(-px(30)).setStartDelay(380).setDuration(250).start()).start();
  }

  /** Son kareyi küçültüp büyüterek bulanık bir örtü yapar. */
  private boolean freeze() {
    Bitmap shot = view.isAvailable() ? view.getBitmap(360, 480) : null;
    if (shot == null) return false;
    still.animate().cancel();
    still.setImageBitmap(shot);
    still.setColorFilter(look.getColorFilter());
    still.setScaleX(view.getScaleX() < 0 ? -1 : 1);
    still.setAlpha(1f);
    still.setVisibility(View.VISIBLE);
    return true;
  }

  private int fresh; // yeni kameradan beklenen kare
  private boolean turning;

  private void reveal() {
    turning = false;
    still.animate().alpha(0).setDuration(340).withEndAction(() -> { still.setVisibility(View.INVISIBLE); soften(0); }).start();
  }

  /** Donmuş kare pikselli değil, buzlu cam gibi yumuşakça bulanır. */
  private void soften(float radius) {
    if (android.os.Build.VERSION.SDK_INT < 31) return;
    still.setRenderEffect(radius < .5f ? null
        : android.graphics.RenderEffect.createBlurEffect(radius, radius, android.graphics.Shader.TileMode.CLAMP));
  }

  /** Kamerayı açmak yavaştır; ekran donmasın diye arka planda açılır. */
  private void start() {
    final int id = a.camId;
    final FrameLayout mine = page;
    final SurfaceTexture target = surface;
    new Thread(() -> {
      Camera cam = null;
      Camera.CameraInfo about = new Camera.CameraInfo();
      synchronized (Kamera.class) {
        try {
          Camera.getCameraInfo(id, about);
          cam = Camera.open(id);
          Camera.Parameters pr = cam.getParameters();
          if (pr.getSupportedFocusModes().contains("continuous-picture")) pr.setFocusMode("continuous-picture");
          pr.setRotation(about.orientation);
          Camera.Size s = null, b = null;
          for (Camera.Size z : pr.getSupportedPreviewSizes()) if (z.width * 3 == z.height * 4 && z.width <= 1600 && (s == null || z.width > s.width)) s = z;
          for (Camera.Size z : pr.getSupportedPictureSizes()) if (z.width * 3 == z.height * 4 && z.width <= 4200 && (b == null || z.width > b.width)) b = z;
          if (s != null) pr.setPreviewSize(s.width, s.height);
          if (b != null) pr.setPictureSize(b.width, b.height);
          cam.setParameters(pr);
          cam.setDisplayOrientation(id == 1 ? (360 - about.orientation) % 360 : about.orientation);
          cam.setPreviewTexture(target);
          cam.startPreview();
        } catch (Exception e) {
          if (cam != null) cam.release();
          cam = null;
        }
      }
      Camera ready = cam;
      a.handler.post(() -> {
        if (a.overlay != mine || a.camId != id || a.cam != null) { if (ready != null) ready.release(); return; }
        if (ready == null) { a.say("Kamera açılamadı"); return; }
        info = about;
        a.cam = ready;
      });
    }).start();
  }

  /** Görüntü kart gibi döner; yeni kameranın ilk kareleri gelince netleşir. */
  private void turnAround() {
    if (a.film != null || surface == null || turning || Camera.getNumberOfCameras() < 2) return;
    turning = true;
    flip.animate().rotationBy(360).setDuration(600).setInterpolator(Ui.spring()).start();
    float far = 14000 * a.getResources().getDisplayMetrics().density;
    View[] card = {view, still};
    boolean frozen = freeze();
    if (frozen) {
      android.animation.ValueAnimator fog = android.animation.ValueAnimator.ofFloat(0, px(26));
      fog.setDuration(230);
      fog.addUpdateListener(f -> soften((float) f.getAnimatedValue()));
      fog.start();
    }
    for (View v : card) {
      v.setCameraDistance(far);
      v.animate().cancel();
    }
    still.animate().rotationY(90).setDuration(190).start();
    view.animate().rotationY(90).setDuration(190).withEndAction(() -> {
      if (a.overlay != page) return;
      if (frozen) view.setAlpha(0);
      still.setRotationY(-90);
      view.setRotationY(-90);
      still.animate().rotationY(0).setDuration(260).start();
      view.animate().rotationY(0).setDuration(260).withEndAction(() -> {
        if (a.overlay != page) return;
        if (a.cam != null) { a.cam.release(); a.cam = null; }
        a.camId = 1 - a.camId;
        apply();
        view.setAlpha(1);
        fresh = 3;
        start();
        view.postDelayed(() -> { if (turning) reveal(); }, 1500);
      }).start();
    }).start();
  }

  private void shoot() {
    if (a.cam == null) return;
    if (a.videoMode) { film(); return; }
    boolean flipPhoto = mirrored();
    try {
      a.cam.takePicture(null, null, (data, c) -> {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = 2;
        Bitmap raw = BitmapFactory.decodeByteArray(data, 0, data.length, o);
        Matrix m = new Matrix();
        int exif = 1;
        try { exif = new ExifInterface(new ByteArrayInputStream(data)).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1); }
        catch (IOException e) { }
        m.postRotate(exif == 6 ? 90 : exif == 3 ? 180 : exif == 8 ? 270 : 0);
        if (flipPhoto) m.postScale(-1, 1);
        Bitmap up = Bitmap.createBitmap(raw, 0, 0, raw.getWidth(), raw.getHeight(), m, true);
        Bitmap done = Bitmap.createBitmap(up.getWidth(), up.getHeight(), Bitmap.Config.ARGB_8888);
        new Canvas(done).drawBitmap(up, 0, 0, look);
        a.close();
        a.photo(done);
      });
    } catch (RuntimeException e) { }
  }

  private void film() {
    if (a.film == null) {
      if (!a.allowed(Manifest.permission.RECORD_AUDIO, 1)) return;
      a.filmPath = new File(a.getFilesDir(), System.currentTimeMillis() + ".mp4").getPath();
      try {
        a.cam.unlock();
        a.film = new MediaRecorder();
        a.film.setCamera(a.cam);
        a.film.setAudioSource(MediaRecorder.AudioSource.CAMCORDER);
        a.film.setVideoSource(MediaRecorder.VideoSource.CAMERA);
        a.film.setProfile(CamcorderProfile.get(a.camId, CamcorderProfile.hasProfile(a.camId, CamcorderProfile.QUALITY_720P)
            ? CamcorderProfile.QUALITY_720P : CamcorderProfile.QUALITY_HIGH));
        a.film.setOutputFile(a.filmPath);
        a.film.setOrientationHint(info.orientation);
        a.film.prepare();
        a.film.start();
      } catch (Exception e) { a.say("Video kaydedilemedi"); a.close(); return; }
      shutter.record(true);
      gallery.setVisibility(View.INVISIBLE);
      flip.setVisibility(View.INVISIBLE);
      mirrorButton.setVisibility(View.GONE);
      started = System.currentTimeMillis();
      clock.setVisibility(View.VISIBLE);
      ui.enter(clock, 0, -20, .7f, 300, 0);
      MediaRecorder mine = a.film;
      Runnable tick = new Runnable() {
        @Override public void run() {
          if (a.film != mine) return;
          long s = (System.currentTimeMillis() - started) / 1000;
          clock.setText(String.format(java.util.Locale.US, "● %d:%02d", s / 60, s % 60));
          if (s >= 90) film(); else clock.postDelayed(this, 250);
        }
      };
      tick.run();
    } else {
      boolean flipVideo = mirrored();
      a.close();
      a.sendVideo(a.filmPath, flipVideo);
    }
  }

  /** Beyaz daire (fotoğraf) <-> kırmızı nokta (video) <-> kare (kayıtta). */
  private final class Shutter extends View {
    float video, square;
    private final Paint p = new Paint(1);

    Shutter() { super(a); Ui.press(this); }

    void to(float target) {
      android.animation.ValueAnimator v = android.animation.ValueAnimator.ofFloat(video, target);
      v.setDuration(320);
      v.addUpdateListener(an -> { video = (float) an.getAnimatedValue(); invalidate(); });
      v.start();
    }

    void record(boolean on) {
      android.animation.ValueAnimator v = android.animation.ValueAnimator.ofFloat(square, on ? 1 : 0);
      v.setDuration(250);
      v.addUpdateListener(an -> { square = (float) an.getAnimatedValue(); invalidate(); });
      v.start();
    }

    @Override protected void onDraw(Canvas c) {
      float u = ui.u, m = getWidth() / 2f;
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(6 * u);
      p.setColor(Ui.mix(0xFFFF6FAE, Color.WHITE, video));
      c.drawCircle(m, m, m - 3 * u, p);
      p.setStyle(Paint.Style.FILL);
      p.setColor(Ui.mix(Color.WHITE, 0xFFE5383B, video));
      float r = (40 - 9 * video) * u * (1 - square) + 19 * u * square;
      float round = r * (1 - square) + 7 * u * square;
      c.drawRoundRect(new RectF(m - r, m - r, m + r, m + r), round, round, p);
    }
  }
}
