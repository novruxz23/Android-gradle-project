package com.fisilti.app2;

import android.app.Activity;
import android.content.*;
import android.content.ClipboardManager;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.inputmethod.InputMethodManager;
import java.io.*;
import android.animation.*;
import android.media.ExifInterface;
import android.app.AlertDialog;
import android.database.Cursor;
import android.hardware.Camera;
import android.util.Size;
import java.util.concurrent.*;
import android.Manifest;
import android.content.pm.PackageManager;
import android.media.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.graphics.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.app.NotificationManager;
import android.content.res.Configuration;
import android.widget.*;
import org.json.*;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.*;

/** WebView'siz mesaj ekranı. Görseller ve ölçüler orijinal ekrandan (392px genişlik) alındı. */
public class MesajActivity extends Activity {
  float u;
  Typeface medium, semi;
  Ui ui;
  Paneller panels;
  Galeri gallery;
  Eslesme pairing;
  TextView nameView, statusView;
  private long typedAt;
  LinearLayout feed;
  ScrollView scroll;
  EditText input;
  JSONArray list;
  Senkron sync;
  String lastDay = "";
  Bubble last;
  FrameLayout root, overlay;
  LinearLayout page, rbar;
  ImageView back;
  View photoHit;
  String reply;
  int edit = -1;
  FrameLayout bar, recBar, stickers;
  final List<View> icons = new ArrayList<>();
  static Uri shotUri;
  MediaRecorder rec;
  MediaPlayer player;
  String recPath, playing;
  boolean paused;
  long ms;
  final ArrayList<Integer> amps = new ArrayList<>();
  final Handler handler = new Handler(Looper.getMainLooper());
  TextView clock;
  View wave;

  int px(float v) { return Math.round(v * u); }

  Typeface font(int w) {
    if (Build.VERSION.SDK_INT >= 26)
      return new Typeface.Builder(getAssets(), "font/dm.ttf").setFontVariationSettings("'wght' " + w + ", 'opsz' 16").build();
    return Typeface.createFromAsset(getAssets(), "font/dm.ttf");
  }

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    ui = new Ui(this);
    panels = new Paneller(this);
    u = ui.u;
    tema = getSharedPreferences("mesaj", 0).getInt("tema", 0);
    loadThemes();
    if (tema >= ID.length) tema = 0;
    medium = ui.medium; semi = ui.semi;
    Bitmap bg = BitmapFactory.decodeResource(getResources(), res("m_bg"));
    getWindow().setStatusBarColor(bg.getPixel(bg.getWidth() / 2, 0));
    getWindow().setNavigationBarColor(bg.getPixel(bg.getWidth() / 2, bg.getHeight() - 1));

    root = new FrameLayout(this);
    back = new ImageView(this);
    back.setImageBitmap(bg);
    back.setScaleType(ImageView.ScaleType.CENTER_CROP);
    root.addView(back, -1, getResources().getDisplayMetrics().heightPixels);
    LinearLayout col = new LinearLayout(this);
    page = col;
    col.setOrientation(LinearLayout.VERTICAL);
    root.addView(col, -1, -1);
    FrameLayout head = new FrameLayout(this);
    head.addView(image(res("m_top")), -1, -1);
    at(head, tap(() -> calling(false)), px(259), px(12), px(40), px(40));
    at(head, tap(this::videoAsk), px(304), px(12), px(40), px(40));
    at(head, tap(this::more), px(347), px(12), px(40), px(40));
    pfp = new ImageView(this);
    ring = new ImageView(this);
    at(head, pfp, px(15), px(10), px(40), px(40));
    at(head, ring, px(9), px(4), px(52), px(52));
    nameView = label("", 16.5f, Color.WHITE, ui.bold);
    nameView.setSingleLine(true);
    nameView.setEllipsize(TextUtils.TruncateAt.END);
    nameView.setIncludeFontPadding(false);
    at(head, nameView, px(64), px(13), px(180), px(22));
    statusView = label("Çevrimdışı", 12, 0xE6FFFFFF, medium);
    statusView.setSingleLine(true);
    statusView.setIncludeFontPadding(false);
    at(head, statusView, px(64), px(35), px(180), px(17));
    at(head, tap(this::profile), px(12), px(8), px(44), px(44));
    col.addView(head, -1, px(59));

    scroll = new ScrollView(this);
    feed = new LinearLayout(this);
    feed.setOrientation(LinearLayout.VERTICAL);
    feed.setPadding(px(16), px(14), px(18), px(14));
    feed.setClipChildren(false);
    feed.setClipToPadding(false);
    scroll.addView(feed);
    col.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

    rbar = new LinearLayout(this);
    rbar.setGravity(Gravity.CENTER_VERTICAL);
    rbar.setPadding(px(16), px(7), px(8), px(7));
    rbar.setBackground(pill(SURF[tema], 14, LINE[tema]));
    rbar.setVisibility(View.GONE);
    LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
    rl.leftMargin = rl.rightMargin = px(28);
    col.addView(rbar, rl);
    bar = new FrameLayout(this);
    ImageView skin = image(res("m_c1"));
    bar.addView(skin, -1, -1);
    input = new EditText(this);
    input.setBackground(null);
    input.setPadding(0, 0, 0, 0);
    input.setSingleLine(true);
    input.setTypeface(font(400));
    input.setTextSize(0, 16 * u);
    input.setTextColor(TYPE[tema]);
    input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2000)});
    input.setImeOptions(4);
    input.setOnEditorActionListener((v, a, e) -> { send(); return true; });
    place(bar, input, 72, 20, 169, 33);
    View button = new View(this);
    button.setContentDescription("Gönder");
    button.setOnClickListener(v -> send());
    place(bar, button, 323, 23, 54, 31);
    button.setVisibility(View.GONE);
    photoHit = new View(this);
    photoHit.setContentDescription("Fotoğraf");
    photoHit.setOnClickListener(v -> pick());
    place(bar, photoHit, 273, 19, 34, 34);
    input.addTextChangedListener(new TextWatcher() {
      public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
      public void onTextChanged(CharSequence s, int a, int c, int d) {}
      public void afterTextChanged(Editable s) {
        typing(s.length() > 0);
        boolean typing = s.toString().trim().length() > 0;
        skin.setImageResource(res(typing ? "m_c2" : "m_c1"));
        button.setVisibility(typing ? View.VISIBLE : View.GONE);
        photoHit.setVisibility(typing ? View.GONE : View.VISIBLE);
        for (View i : icons) i.setVisibility(typing ? View.GONE : View.VISIBLE);
        input.getLayoutParams().width = px(typing ? 245 : 169);
        input.requestLayout();
      }
    });
    View gift = tap(this::gifts);
    gift.setVisibility(View.GONE);
    place(bar, gift, 20, 19, 34, 34);
    input.addTextChangedListener(new TextWatcher() {
      public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
      public void onTextChanged(CharSequence s, int a, int c, int d) {}
      public void afterTextChanged(Editable s) { gift.setVisibility(s.toString().trim().isEmpty() ? View.GONE : View.VISIBLE); }
    });
    icon(20, "Kamera", this::camera);
    icon(237, "Sesli mesaj", this::record);
    icon(307, "Çıkartmalar", this::toggleStickers);
    icon(343, "Ekle", () -> { });
    final Runnable longPlus = this::plus;
    icons.get(icons.size() - 1).setOnTouchListener((v, e) -> {
      if (e.getAction() == MotionEvent.ACTION_DOWN) handler.postDelayed(longPlus, 3000);
      else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
        handler.removeCallbacks(longPlus);
        if (e.getEventTime() - e.getDownTime() < 3000) say("Konum ve dosya için artıya 3 saniye basılı tut");
      }
      return true;
    });
    stickers = new FrameLayout(this);
    stickers.setVisibility(View.GONE);
    LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(px(360), px(176));
    sl.leftMargin = px(16);
    col.addView(stickers, sl);
    col.addView(bar, -1, px(72));
    recBar = new FrameLayout(this);
    recBar.setVisibility(View.GONE);
    recBar.addView(image(R.drawable.m_rec), -1, -1);
    clock = label("0:00", 14, 0xFF7A1D4A, semi);
    place(recBar, clock, 83, 28, 50, 22);
    wave = new View(this) {
      final Paint p = new Paint(1);
      @Override protected void onDraw(Canvas c) {
        int from = Math.max(0, amps.size() - 30);
        for (int i = 0; i < 30; i++)
          bar(c, p, i * 3.8f * u, getHeight() / 2f, from + i < amps.size() ? amps.get(from + i) : 0, CHIP[tema]);
      }
    };
    place(recBar, wave, 138, 20, 114, 36);
    at(recBar, tap(() -> finishRecord(false)), px(19), px(18), px(40), px(40));
    at(recBar, tap(() -> { if (rec == null) return; paused = !paused; if (paused) rec.pause(); else rec.resume(); }), px(261), px(18), px(40), px(40));
    at(recBar, tap(() -> finishRecord(true)), px(310), px(17), px(64), px(43));
    col.addView(recBar, -1, px(72));
    setContentView(root);
    sync = Senkron.get(this);
    arama = new Arama(this);
    try { list = new JSONArray(getSharedPreferences("mesaj", 0).getString("list", "[]")); }
    catch (JSONException e) { list = new JSONArray(); }
    demo = getSharedPreferences("mesaj", 0).getBoolean("demo", false);
    render();
    sync.dinleyen.add(listener);
    root.addOnLayoutChangeListener((v, l, t, r, b2, a, b3, c, d) -> tall = Math.max(tall, b2 - t));
    View fab = tap(this::music);
    fab.setContentDescription("Müzik");
    fab.setOnLongClickListener(z -> { pickSong(); return true; });
    root.addView(fab, new FrameLayout.LayoutParams(1, 1));
    root.post(() -> {
      int W = root.getWidth(), H = getResources().getDisplayMetrics().heightPixels;
      float k = Math.max(W / 392f, H / 800f);
      FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(px(48), px(48));
      fp.leftMargin = Math.round(357 * k - (392 * k - W) / 2) - px(24);
      fp.topMargin = Math.round(692 * k - (800 * k - H) / 2) - px(24);
      fab.setLayoutParams(fp);
    });
    applyBackground();
    header();
    pair();
    incoming();
    fromCall(getIntent());
  }

  private final Senkron.Dinle listener = new Senkron.Dinle() {
    @Override public void degisti() { incoming(); if (gallery != null) gallery.refresh(); }
    @Override public void durum() { header(); }
    @Override public void sinyal(String path, JSONObject d) {
      if (arama.active() || Bildirim.visible) arama.onSignal(path, d);
    }
    @Override public void ozel(String path, JSONObject d) {
      if (path.startsWith("receipts/") || path.startsWith("messages/")) ticks();
      else if (path.startsWith("profiles/")) header();
      else if (path.equals("room/skin")) syncSkin();
      else if (path.equals("room/bgphoto")) applyBackground();
      else if (path.startsWith("gal/")) { if (gallery != null) gallery.refresh(); }
      else if (path.startsWith("alarmack/") && Alarm.yenile != null) Alarm.yenile.run();
    }
  };

  void ticks() {
    for (int i = 0; i < feed.getChildCount(); i++) feed.getChildAt(i).invalidate();
  }

  String peerName() {
    JSONObject p = sync.peerProfile();
    String n = p == null ? "" : p.optString("name");
    return n.isEmpty() ? "Sevgilim 🤍" : n;
  }

  Bitmap peerRound() {
    File f = sync.peerPhoto();
    return f == null ? null : round(f);
  }

  private long shownPhoto = -1;
  private int shownFrame = -1;

  /** Üst şerit: karşının adı, fotoğrafı, çerçevesi ve durumu. */
  void header() {
    nameView.setText(peerName());
    String s = sync.typing() ? "yazıyor…" : sync.online() ? "Çevrimiçi" : "Çevrimdışı";
    if (!s.contentEquals(statusView.getText())) {
      statusView.setText(s);
      statusView.setAlpha(0);
      statusView.animate().alpha(1).setDuration(220).start();
    }
    File photo = sync.peerPhoto();
    long stamp = photo == null ? 0 : photo.lastModified() + photo.length();
    if (stamp != shownPhoto) { shownPhoto = stamp; pfp.setImageBitmap(peerRound()); }
    JSONObject p = sync.peerProfile();
    int frame = p == null ? 0 : p.optInt("frame");
    if (frame != shownFrame) {
      shownFrame = frame;
      if (frame < 1 || frame > 8) ring.setImageDrawable(null);
      else ring.setImageResource(getResources().getIdentifier("m_f" + frame, "drawable", getPackageName()));
    }
  }

  void typing(boolean on) {
    if (sync == null) return;
    handler.removeCallbacks(stopTyping);
    if (!on) { stopTyping.run(); return; }
    if (System.currentTimeMillis() - typedAt > 1500) sync.say("typing", typedAt = System.currentTimeMillis());
    handler.postDelayed(stopTyping, 3000);
  }

  private final Runnable stopTyping = new Runnable() {
    public void run() { typedAt = 0; sync.say("typing", null); }
  };

  /** Karşıdaki temayı değiştirdiyse burada da uygula. */
  void syncSkin() {
    SharedPreferences sp = getSharedPreferences("mesaj", 0);
    JSONObject d = sync.docs.optJSONObject("room/skin");
    if (d != null && !d.optString("by").equals(sync.id) && d.optLong("ts") > sp.getLong("skinTs", 0)) {
      int n = Arrays.asList(ID).indexOf(d.optString("name"));
      sp.edit().putLong("skinTs", d.optLong("ts")).apply();
      if (n >= 0) sp.edit().putInt("tema", n).apply();
    }
    if (sp.getInt("tema", 0) != tema && !arama.active()) recreate();
  }

  void applyBackground() {
    File f = new File(getFilesDir(), "arka.jpg");
    Bitmap b = f.exists() ? small(f.getPath(), getResources().getDisplayMetrics().widthPixels) : null;
    if (b == null) {
      back.setImageBitmap(BitmapFactory.decodeResource(getResources(), res("m_bg")));
      back.clearColorFilter();
      return;
    }
    JSONObject d = sync.docs.optJSONObject("room/bgphoto");
    double dim = d == null ? .25 : Math.max(0, Math.min(.7, d.optDouble("dim", .25)));
    back.setImageBitmap(b);
    back.setColorFilter(Color.argb((int) (dim * 255), 0, 0, 0), PorterDuff.Mode.SRC_ATOP);
  }

  /** Arka plan fotoğrafı ikinizde de değişir. uri null: kaldır. */
  void backgroundPhoto(Uri uri) {
    File f = new File(getFilesDir(), "arka.jpg");
    try {
      if (uri == null) { f.delete(); sync.media.remove("room/bgphoto"); }
      else {
        try (FileOutputStream out = new FileOutputStream(f)) { full(uri).compress(Bitmap.CompressFormat.JPEG, 72, out); }
        sync.media.put("room/bgphoto", f.getPath());
      }
      sync.write("room/bgphoto", new JSONObject().put("d", "").put("dim", .25).put("by", sync.id).put("ts", System.currentTimeMillis()));
    } catch (Exception e) { say("Fotoğraf açılamadı"); return; }
    applyBackground();
  }

  /** Ad, fotoğraf ve çerçeve karşıya gider. */
  void publishProfile() {
    SharedPreferences sp = getSharedPreferences("mesaj", 0);
    File photo = new File(getFilesDir(), "avatar.jpg");
    try {
      if (photo.exists()) sync.media.put("profiles/" + sync.id, photo.getPath());
      sync.write("profiles/" + sync.id, new JSONObject().put("name", sp.getString("name", "")).put("photo", "")
          .put("frame", sp.getInt("frame", 0)).put("ts", System.currentTimeMillis()));
    } catch (JSONException e) { }
  }

  Bitmap small(String path, int size) {
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inJustDecodeBounds = true;
    BitmapFactory.decodeFile(path, o);
    o.inSampleSize = 1;
    while (Math.min(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= size) o.inSampleSize *= 2;
    o.inJustDecodeBounds = false;
    return BitmapFactory.decodeFile(path, o);
  }

  /** Arama bildiriminden açıldıysa kilit ekranının üstünde göster. */
  private void fromCall(Intent i) {
    if (i != null && i.getBooleanExtra("ara", false)) {
      i.removeExtra("ara");
      lockScreen(true);
    }
  }

  @SuppressWarnings("deprecation")
  private void lockScreen(boolean on) {
    if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(on); setTurnScreenOn(on); }
    else if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
    else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
  }

  void callEnded() {
    lockScreen(false);
    handler.post(() -> { if (!isFinishing() && !isDestroyed()) syncSkin(); });
  }

  @Override protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    fromCall(i);
  }

  @Override protected void onUserLeaveHint() {
    super.onUserLeaveHint();
    if (Build.VERSION.SDK_INT >= 26 && !ownScreen && arama.wantsPip())
      try { enterPictureInPictureMode(new android.app.PictureInPictureParams.Builder().setAspectRatio(new android.util.Rational(9, 16)).build()); }
      catch (Exception e) { }
  }

  @Override public void onPictureInPictureModeChanged(boolean on, Configuration c) {
    super.onPictureInPictureModeChanged(on, c);
    arama.pip(on);
  }

  @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
    super.onRequestPermissionsResult(code, p, r);
    if (code == 7 && sync != null && getSharedPreferences("mesaj", 0).getString("oda", null) != null) {
      Bildirim.baslat(this);
      battery();
    }
  }

  /** Telefon uygulamayı uyutursa arama ve alarm gelmez: bir kez izin istenir. */
  private void battery() {
    SharedPreferences sp = getSharedPreferences("mesaj", 0);
    android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
    if (sp.getBoolean("pilSoruldu", false) || pm.isIgnoringBatteryOptimizations(getPackageName())) return;
    sp.edit().putBoolean("pilSoruldu", true).apply();
    try { startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))); }
    catch (Exception e) { }
  }

  ImageView image(int res) {
    ImageView v = new ImageView(this);
    v.setImageResource(res);
    v.setScaleType(ImageView.ScaleType.FIT_XY);
    return v;
  }

  void place(FrameLayout p, View v, int x, int y, int w, int h) {
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(px(w), px(h));
    l.leftMargin = px(x); l.topMargin = px(y);
    p.addView(v, l);
  }

  void bar(Canvas c, Paint p, float x, float cy, int amp, int color) {
    float h = (2 + amp * .28f) * u;
    p.setColor(color);
    c.drawRoundRect(new RectF(x, cy - h / 2, x + 2 * u, cy + h / 2), u, u, p);
  }

  View tap(Runnable r) {
    View v = new View(this);
    v.setOnClickListener(z -> r.run());
    return v;
  }

  void icon(int x, String name, Runnable r) {
    View v = tap(r);
    v.setContentDescription(name);
    place(bar, v, x, 19, 34, 34);
    icons.add(v);
  }

  String length(long t) { return String.format(Locale.US, "%d:%02d", t / 60000, t / 1000 % 60); }

  final Runnable tick = new Runnable() {
    public void run() {
      if (rec == null) return;
      if (!paused) { ms += 100; amps.add(Math.min(99, rec.getMaxAmplitude() / 200)); }
      clock.setText(length(ms));
      wave.invalidate();
      handler.postDelayed(this, 100);
    }
  };

  void record() {
    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
      requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
      return;
    }
    stickers.setVisibility(View.GONE);
    recPath = new File(getFilesDir(), System.currentTimeMillis() + ".m4a").getPath();
    try {
      rec = new MediaRecorder();
      rec.setAudioSource(MediaRecorder.AudioSource.MIC);
      rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
      rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
      rec.setOutputFile(recPath);
      rec.prepare();
      rec.start();
    } catch (Exception e) { rec.release(); rec = null; return; }
    ms = 0; paused = false; amps.clear();
    bar.setVisibility(View.GONE); recBar.setVisibility(View.VISIBLE);
    handler.post(tick);
  }

  void finishRecord(boolean keep) {
    if (rec == null) return;
    try { rec.stop(); } catch (RuntimeException e) { keep = false; }
    rec.release(); rec = null;
    recBar.setVisibility(View.GONE); bar.setVisibility(View.VISIBLE);
    if (!keep) { new File(recPath).delete(); return; }
    StringBuilder w = new StringBuilder();
    for (int i = 0; i < 40; i++) w.append(amps.isEmpty() ? 0 : amps.get(i * amps.size() / 40)).append(',');
    try {
      push(new JSONObject().put("text", "").put("voice", recPath).put("dur", ms).put("wave", w.toString())
          .put("ts", System.currentTimeMillis()));
    } catch (JSONException e) { }
  }

  void stopPlay() {
    if (player != null) { player.release(); player = null; }
    playing = null;
    for (int i = 0; i < feed.getChildCount(); i++) feed.getChildAt(i).invalidate();
  }

  void play(String path) {
    boolean same = path.equals(playing);
    stopPlay();
    if (same) return;
    try {
      player = new MediaPlayer();
      player.setDataSource(path);
      player.prepare();
      player.setOnCompletionListener(m -> stopPlay());
      player.start();
      playing = path;
    } catch (IOException e) { stopPlay(); }
  }

  @Override protected void onStop() {
    finishRecord(false); stopPlay();
    if (cam != null || film != null) close(); // kamera bırakılsın; diğer sayfalar açık kalır
    super.onStop();
  }

  private boolean ownScreen;

  /** Kendi açtığımız pencereler (dosya seçici, izin) küçük pencereyi tetiklemesin. */
  @Override public void startActivityForResult(Intent i, int code) {
    ownScreen = true;
    super.startActivityForResult(i, code);
  }

  void toggleStickers() {
    if (stickers.getVisibility() == View.VISIBLE) { stickers.setVisibility(View.GONE); return; }
    stickers.removeAllViews();
    LinearLayout card = card("Çıkartmalar");
    LinearLayout row = new LinearLayout(this);
    row.setPadding(px(8), 0, px(8), 0);
    TextView add = ui.center("＋", 34, ui.accent, ui.black);
    add.setBackground(pill(SURF[tema], 18, LINE[tema]));
    add.setOnClickListener(z -> startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 2));
    row.addView(add, Ui.lp(px(79), px(79), px(4), 0, px(4), 0));
    ui.enter(add, 0, 12, .3f, 450, 0);
    File[] all = getFilesDir().listFiles((d, n) -> n.startsWith("stk_"));
    int n = 0;
    for (File f : all) {
      ImageView v = new ImageView(this);
      v.setImageBitmap(small(f.getPath(), px(79)));
      v.setOnClickListener(z -> {
        stickers.setVisibility(View.GONE);
        try { push(new JSONObject().put("text", "").put("stk", f.getPath()).put("ts", System.currentTimeMillis())); }
        catch (JSONException e) { }
      });
      Ui.press(v);
      row.addView(v, Ui.lp(px(79), px(79), px(4), 0, px(4), 0));
      v.setRotation(-12);
      v.animate().rotation(0).setStartDelay(Math.min(++n, 8) * 40).setDuration(450).setInterpolator(Ui.spring()).start();
      ui.enter(v, 0, 12, .3f, 450, Math.min(n, 8) * 40);
    }
    HorizontalScrollView h = new HorizontalScrollView(this);
    h.setHorizontalScrollBarEnabled(false);
    h.addView(row);
    card.addView(h, -1, -2);
    at(stickers, card, px(9), px(30), px(342), px(145));
    stickers.setVisibility(View.VISIBLE);
    ui.enter(card, 0, 12, .97f, 280, 0);
  }

  /** Çıkartma ve hediye panellerinin zemini. */
  LinearLayout card(String title) {
    LinearLayout card = new LinearLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setBackground(pill(SURF[tema], 22, LINE[tema]));
    TextView t = label(title, 13, ui.fg, ui.bold);
    t.setGravity(Gravity.CENTER);
    card.addView(t, -1, px(42));
    return card;
  }

  void save() {
    getSharedPreferences("mesaj", 0).edit().putString("list", list.toString()).apply();
    publish();
  }

  /** Listede değişen her şeyi (yeni, düzenlenen, silinen, tepki) karşıya gönderir. */
  void publish() {
    if (sync == null) return;
    try {
      for (int i = 0; i < list.length(); i++) {
        JSONObject m = list.getJSONObject(i);
        String key = m.optString("id");
        if (key.isEmpty()) continue;
        String path = "messages/" + key, react = m.optString("react");
        JSONObject old = sync.docs.optJSONObject(path);
        JSONObject d = old == null ? new JSONObject().put("uid", sync.id).put("ts", m.getLong("ts")).put("text", m.optString("text"))
            .put("reactions", new JSONObject()) : new JSONObject(old.toString());
        if (old == null && m.has("reply")) d.put("reply", new JSONObject().put("t", m.getString("reply")));
        if (old == null && m.has("gift")) d.put("gift", m.getInt("gift") + 1); // WebView'de 1'den başlar
        if (old == null && m.has("call")) d.put("call", m.getJSONObject("call"));
        boolean changed = old == null;
        if (old != null && !m.optBoolean("gelen") && !m.has("file") && !m.has("call") && !m.optString("text").equals(old.optString("text"))) {
          d.put("text", m.optString("text")).put("edited", System.currentTimeMillis());
          changed = true;
        }
        JSONObject r = d.optJSONObject("reactions");
        if (r == null) d.put("reactions", r = new JSONObject());
        String mine = r.optString(sync.id).equals("false") ? "" : r.optString(sync.id);
        if (!m.optBoolean("peerReact") && !react.equals(mine)) {
          r.put(sync.id, react.isEmpty() ? (Object) false : react);
          changed = true;
        }
        if (old == null) attach(path, d, m);
        if (old == null && d.optJSONObject("file") != null && d.getJSONObject("file").has("asset"))
          sync.pushAsset(d.getJSONObject("file").getString("asset"), d.getJSONObject("file").optString("type"));
        if (changed) sync.write(path, d);
        if (old == null && demo && !m.optBoolean("gelen")) reply(m);
      }
    } catch (JSONException e) { }
  }

  /** Fotoğraf, çıkartma ve ses, WebView'li uygulamanın biçimiyle gider. */
  void attach(String path, JSONObject d, JSONObject m) throws JSONException {
    if (m.has("voice")) {
      d.put("file", new JSONObject().put("name", "ses.m4a").put("type", "audio/mp4").put("size", new File(m.getString("voice")).length()));
      sync.media.put(path, m.getString("voice"));
      return;
    }
    if (m.has("vid") || m.has("file")) {
      boolean video = m.has("vid");
      File f = new File(m.getString(video ? "vid" : "file"));
      String key = sync.keepAsset(f);
      if (key == null) return;
      d.put("text", "").put("file", new JSONObject().put("name", video ? "video.mp4" : m.optString("name", "dosya"))
          .put("type", video ? "video/mp4" : m.optString("mime", "application/octet-stream")).put("size", f.length()).put("asset", key));
      return;
    }
    boolean photo = m.has("img");
    if (!photo && !m.has("stk")) return;
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inJustDecodeBounds = true;
    String src = m.getString(photo ? "img" : "stk");
    BitmapFactory.decodeFile(src, o);
    int max = photo ? 1280 : 320;
    o.inSampleSize = 1;
    while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > max) o.inSampleSize *= 2;
    o.inJustDecodeBounds = false;
    Bitmap b = BitmapFactory.decodeFile(src, o);
    if (b == null) return;
    File f = new File(getFilesDir(), "giden-" + UUID.randomUUID());
    try (FileOutputStream out = new FileOutputStream(f)) {
      b.compress(photo ? Bitmap.CompressFormat.JPEG : Bitmap.CompressFormat.PNG, 80, out);
    } catch (IOException e) { return; }
    d.put(photo ? "img" : "sticker", photo ? new JSONObject().put("w", b.getWidth()).put("h", b.getHeight()) : new JSONObject());
    sync.media.put(path, f.getPath());
  }

  /** Gelen dosyayı ekrandaki mesaja bağlar; false: gösterilemiyor. */
  boolean show(String path, JSONObject d, JSONObject m) throws JSONException {
    if (m.has("img") || m.has("stk") || m.has("voice") || m.has("file")) return true;
    String file = sync.media.optString(path);
    JSONObject f = d.optJSONObject("file");
    if (f != null && f.has("asset")) {
      file = sync.assetPath(f.optString("asset"));
      if (file == null) return false;
      String type = f.optString("type");
      if (type.startsWith("video")) {
        String thumb = poster(file);
        if (thumb == null) return false;
        m.put("vid", file).put("img", thumb);
        return true;
      }
      if (!type.startsWith("audio")) {
        m.put("file", file).put("name", f.optString("name", "dosya")).put("mime", type);
        return true;
      }
    } else if (f != null && !f.optString("type").startsWith("audio") && !file.isEmpty()) {
      m.put("file", file).put("name", f.optString("name", "dosya")).put("mime", f.optString("type"));
      return true;
    }
    if (file.isEmpty()) return false;
    if (d.has("img")) m.put("img", file);
    else if (d.has("sticker")) m.put("stk", file);
    else if (d.optJSONObject("file") != null && d.getJSONObject("file").optString("type").startsWith("audio")) {
      long length = 0;
      try {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        r.setDataSource(file);
        length = Long.parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
        r.release();
      } catch (Exception e) { }
      m.put("voice", file).put("dur", length).put("wave", TextUtils.join(",", Collections.nCopies(40, "30")));
    } else return false;
    return true;
  }

  String poster(String video) {
    File out = new File(video + ".jpg");
    if (out.exists()) return out.getPath();
    try {
      MediaMetadataRetriever r = new MediaMetadataRetriever();
      r.setDataSource(video);
      Bitmap b = r.getFrameAtTime(0);
      r.release();
      if (b == null) return null;
      try (FileOutputStream o = new FileOutputStream(out)) { b.compress(Bitmap.CompressFormat.JPEG, 80, o); }
      return out.getPath();
    } catch (Exception e) { return null; }
  }

  /** Gelen dosyaya dokununca İndirilenler'e kopyalar. */
  void download(JSONObject m) {
    if (Build.VERSION.SDK_INT < 29) { say("Dosya kaydetmek için Android 10 gerekli"); return; }
    try {
      ContentValues v = new ContentValues();
      v.put("_display_name", new File(m.optString("name", "dosya")).getName());
      Uri to = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
      try (InputStream in = new FileInputStream(m.optString("file")); OutputStream out = getContentResolver().openOutputStream(to)) {
        byte[] b = new byte[65536];
        for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
      }
      say("İndirilenler'e kaydedildi");
    } catch (Exception e) { say("Kaydedilemedi"); }
  }

  boolean demo;

  /** Sunucuya hiç bağlanmadan, karşıdan yazılıyormuş gibi bir mesaj. */
  void fake(String key, String text, String quote) {
    try {
      JSONObject d = new JSONObject().put("uid", "demo").put("ts", System.currentTimeMillis()).put("text", text);
      if (quote != null) d.put("reply", new JSONObject().put("t", quote));
      sync.receive(new JSONObject().put("t", "w").put("p", "messages/demo" + key).put("d", d).toString());
    } catch (JSONException e) { }
  }

  void reply(JSONObject m) {
    String[] words = {"Seni çok özledim 🥺", "Hehe 💗", "Akşam konuşalım mı?", "Sen ne yapıyorsun? 🎀"};
    String text = m.has("img") ? "Çok güzel çıkmışsın 🥰" : m.has("voice") ? "Sesin ne tatlı 💗" : words[(int) (Math.random() * words.length)];
    handler.postDelayed(() -> { if (demo) fake(Long.toString(System.nanoTime(), 36), text, null); }, 1200);
  }

  void startDemo() {
    demo = true;
    getSharedPreferences("mesaj", 0).edit().putBoolean("demo", true).apply();
    fake("1", "Merhaba sevgilim 💗", null);
    fake("2", "Bu demo sohbet, istediğini dene 🎀", null);
    fake("3", "Uzun bas: tepki, yanıtla, sil. Fotoğraf ve ses de at!", "Merhaba sevgilim 💗");
  }

  /** Gerçek sohbete geçmeden önce demo mesajları silinir; asla karşıya gitmez. */
  void endDemo() {
    SharedPreferences sp = getSharedPreferences("mesaj", 0);
    if (!sp.getBoolean("demo", false)) return;
    demo = false;
    for (int i = list.length() - 1; i >= 0; i--) {
      JSONObject m = list.optJSONObject(i);
      if (m.optBoolean("demo") || m.optString("id").startsWith("demo")) list.remove(i);
    }
    sp.edit().putString("list", list.toString()).remove("demo").apply();
    sync.clear();
    render();
  }

  void erase(int i) {
    String path = "messages/" + list.optJSONObject(i).optString("id");
    JSONObject d = sync.docs.optJSONObject(path);
    list.remove(i);
    save();
    if (d != null) try { sync.write(path, new JSONObject(d.toString()).put("deleted", true).put("text", "")); }
    catch (JSONException e) { }
  }

  /** Sunucudan gelen belgeleri ekrandaki listeye işler. */
  void incoming() {
    try {
      Map<String, Integer> at = new HashMap<>();
      for (int i = 0; i < list.length(); i++) if (list.getJSONObject(i).has("id")) at.put(list.getJSONObject(i).getString("id"), i);
      List<JSONObject> fresh = new ArrayList<>();
      Set<Integer> dead = new TreeSet<>(Collections.reverseOrder());
      boolean dirty = false;
      for (Iterator<String> it = sync.docs.keys(); it.hasNext(); ) {
        String path = it.next();
        if (!path.startsWith("messages/")) continue;
        String key = path.substring(9);
        JSONObject d = sync.docs.getJSONObject(path);
        Integer i = at.get(key);
        if (d.optBoolean("deleted")) { if (i != null) dead.add(i); continue; }
        JSONObject m = i == null ? new JSONObject().put("id", key).put("ts", d.optLong("ts")) : list.getJSONObject(i);
        String before = m.toString();
        if (!d.optString("uid").equals(sync.id)) m.put("gelen", true);
        if (d.optInt("gift") > 0) m.put("gift", d.optInt("gift") - 1);
        if (d.optJSONObject("call") != null) m.put("call", d.getJSONObject("call"));
        boolean media = (d.has("img") || d.has("sticker") || d.has("file")) && show(path, d, m);
        m.put("text", m.has("file") ? "📄 " + m.optString("name") : media ? "" : body(d));
        JSONObject q = d.optJSONObject("reply"), r = d.optJSONObject("reactions");
        if (q != null) m.put("reply", q.optString("t"));
        m.remove("react"); m.remove("peerReact");
        if (r != null) {
          String mine = r.optString(sync.id), other = "";
          for (Iterator<String> k = r.keys(); k.hasNext(); ) {
            String who = k.next();
            if (!who.equals(sync.id) && !r.optString(who).equals("false")) other = r.optString(who);
          }
          if (!mine.isEmpty() && !mine.equals("false")) m.put("react", mine);
          else if (!other.isEmpty()) m.put("react", other).put("peerReact", true);
        }
        if (i == null) fresh.add(m);
        else if (!before.equals(m.toString())) dirty = true;
      }
      if (fresh.isEmpty() && dead.isEmpty() && !dirty) return;
      if (!dead.isEmpty()) { close(); cancel(); }
      for (int i : dead) list.remove(i);
      Collections.sort(fresh, (a, b) -> Long.compare(a.optLong("ts"), b.optLong("ts")));
      for (JSONObject m : fresh) list.put(m);
      getSharedPreferences("mesaj", 0).edit().putString("list", list.toString()).apply();
      int y = scroll.getScrollY();
      boolean bottom = y + scroll.getHeight() >= feed.getHeight() - px(80);
      render();
      if (!bottom && fresh.isEmpty()) scroll.post(() -> scroll.post(() -> scroll.scrollTo(0, y)));
    } catch (JSONException e) { }
  }

  String body(JSONObject d) {
    String t = d.optString("text");
    if (!t.isEmpty()) return t;
    if (d.optJSONObject("call") != null) return callLabel(d.optJSONObject("call"));
    if (d.optBoolean("sticker") || d.optJSONObject("sticker") != null || !d.optString("sticker").isEmpty() && !d.optString("sticker").equals("false")) return "Çıkartma (henüz gösterilemiyor)";
    return "📎 Fotoğraf / dosya (henüz gösterilemiyor)";
  }

  /** Eşleşme yoksa: 6 haneli kod ya da gizli kelime. */
  void pair() {
    SharedPreferences sp = getSharedPreferences("mesaj", 0);
    if (sp.getString("oda", null) != null) {
      endDemo(); sync.start(sp.getString("oda", null)); watch(); return; }
    if (pairing != null && pairing.active()) return;
    pairing = new Eslesme(this);
    pairing.open();
  }

  void paired(String room) {
    getSharedPreferences("mesaj", 0).edit().putString("oda", room).remove("peerF2").apply();
    pairing = null;
    endDemo();
    sync.start(room);
    publishProfile();
    watch();
  }

  void watch() {
    SharedPreferences sp = getSharedPreferences("mesaj", 0);
    Bildirim.baslat(this);
    List<String> need = new ArrayList<>();
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
      need.add("android.permission.POST_NOTIFICATIONS");
    if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
      need.add(Manifest.permission.ACCESS_FINE_LOCATION);
      need.add(Manifest.permission.ACCESS_COARSE_LOCATION);
    }
    if (!need.isEmpty() && !sp.getBoolean("izinSoruldu", false)) {
      sp.edit().putBoolean("izinSoruldu", true).apply();
      requestPermissions(need.toArray(new String[0]), 7);
    } else battery();
  }

  @Override protected void onResume() {
    super.onResume();
    ownScreen = false;
    Bildirim.visible = true;
    NotificationManager nm = getSystemService(NotificationManager.class);
    nm.cancel(2);
    nm.cancel(5);
    sync.say("on", true);
    sync.markRecv();
    syncSkin();
    applyBackground();
    header();
    Map<String, JSONObject> recent = sync.recentSignals();
    Arama.forget(recent.values());
    for (Map.Entry<String, JSONObject> e : recent.entrySet()) arama.onSignal(e.getKey(), e.getValue());
  }

  @Override protected void onPause() {
    Bildirim.visible = false;
    typing(false);
    sync.say("on", false);
    super.onPause();
  }

  @Override protected void onDestroy() {
    if (arama != null) arama.hangup();
    if (pairing != null) pairing.close();
    if (sync != null) sync.dinleyen.remove(listener);
    Alarm.yenile = null;
    super.onDestroy();
  }

  void send() {
    String t = input.getText().toString().trim();
    if (t.isEmpty()) return;
    try {
      if (edit >= 0) { list.getJSONObject(edit).put("text", t); save(); input.setText(""); cancel(); render(); return; }
      JSONObject m = new JSONObject().put("text", t).put("ts", System.currentTimeMillis());
      if (reply != null) m.put("reply", reply);
      input.setText("");
      cancel();
      push(m);
    } catch (JSONException e) { }
  }

  void push(JSONObject m) {
    if (demo) try { m.put("demo", true); } catch (JSONException e) { }
    if (m.has("voice") && new File(m.optString("voice")).length() > 700_000) say("Ses çok uzun, karşıya gönderilmedi");
    else if (m.has("vid") && new File(m.optString("vid")).length() > 50_000_000) say("Video çok büyük, karşıya gönderilmedi");
    else
      try { m.put("id", "d" + Long.toString(System.currentTimeMillis(), 36) + UUID.randomUUID().toString().substring(0, 6)); }
      catch (JSONException e) { }
    list.put(m); save();
    if (last != null) { last.isLast = false; last.invalidate(); }
    add(list.length() - 1, true);
    down();
  }

  void render() {
    feed.removeAllViews(); lastDay = ""; last = null;
    for (int i = 0; i < list.length(); i++) {
      if (last != null) last.isLast = false;
      add(i, false);
    }
    down();
  }

  void down() { scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN)); }

  GradientDrawable pill(int fill, float radius, int stroke) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(fill); g.setCornerRadius(px(radius)); g.setStroke(px(1), stroke);
    return g;
  }

  TextView label(String s, float size, int color, Typeface f) {
    TextView t = new TextView(this);
    t.setText(s); t.setTextSize(0, size * u); t.setTextColor(color); t.setTypeface(f);
    return t;
  }

  void quoteBar(String title, String body) {
    rbar.removeAllViews();
    LinearLayout col2 = new LinearLayout(this);
    col2.setOrientation(LinearLayout.VERTICAL);
    col2.addView(label(title, 12, CHIP[tema], semi));
    TextView b = label(body, 13.5f, 0xFFB0507E, medium);
    b.setSingleLine(true); b.setEllipsize(TextUtils.TruncateAt.END);
    col2.addView(b);
    rbar.addView(col2, new LinearLayout.LayoutParams(0, -2, 1));
    TextView x = label("×", 20, 0xFFB0507E, medium);
    x.setPadding(px(12), 0, px(6), 0);
    x.setOnClickListener(v -> { if (edit >= 0) input.setText(""); cancel(); });
    rbar.addView(x);
    rbar.setVisibility(View.VISIBLE);
    input.requestFocus();
    ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(input, 0);
  }

  void cancel() { reply = null; edit = -1; rbar.setVisibility(View.GONE); }

  void add(int i, boolean animate) {
    JSONObject m = list.optJSONObject(i);
    long ts = m.optLong("ts");
    SimpleDateFormat f = new SimpleDateFormat("d MMMM", new Locale("tr"));
    String day = f.format(new Date(ts));
    boolean newDay = !day.equals(lastDay);
    if (newDay) {
      lastDay = day;
      if (last != null) last.isLast = true;
      TextView chip = label("♡  " + (day.equals(f.format(new Date())) ? "Bugün" : day) + "  ♡", 12, DAY[tema], semi);
      chip.setPadding(px(15), px(6), px(15), px(6));
      chip.setBackground(pill(CHIP[tema], 99, 0xA6FFFFFF));
      LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
      l.gravity = Gravity.CENTER_HORIZONTAL;
      l.topMargin = i > 0 ? px(14) : 0;
      feed.addView(chip, l);
      if (animate) from(chip, 0, 4, 1, 400, .25f, .1f, .25f, 1);
    }
    Bubble v = new Bubble(this, m, newDay);
    GestureDetector g = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
      @Override public boolean onDown(MotionEvent e) { return true; }
      @Override public boolean onDoubleTap(MotionEvent e) { react(i, getSharedPreferences("mesaj", 0).getString("dbl", "💗")); return true; }
      @Override public boolean onSingleTapUp(MotionEvent e) {
        if (m.has("voice") && e.getX() < px(46)) play(m.optString("voice"));
        else if (m.has("call")) calling(m.optJSONObject("call").optBoolean("video"));
        else if (m.has("vid")) watch(m.optString("vid"));
        else if (m.has("file")) download(m);
        else if (m.has("geo")) {
          try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(m.optString("geo")))); }
          catch (ActivityNotFoundException x) { say("Harita uygulaması yok"); }
        }
        else if (m.has("gift") && !m.has("opened")) openGift(v, m);
        return true;
      }
      @Override public void onLongPress(MotionEvent e) { menu(v, i); }
    });
    v.setOnTouchListener((x, e) -> g.onTouchEvent(e));
    LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
    l.gravity = m.optBoolean("gelen") ? Gravity.START : Gravity.END;
    l.topMargin = px(newDay ? 20 : 4);
    feed.addView(v, l);
    last = v;
    if (animate) {
      v.metaT = v.tickT = 0;
      v.setScaleX(.8f); v.setScaleY(.8f); v.setAlpha(0); v.setTranslationX(px(12)); v.setTranslationY(px(16));
      v.post(() -> {
        v.setPivotX(v.getWidth()); v.setPivotY(v.getHeight());
        v.animate().alpha(1).setDuration(264).start();
        ValueAnimator move = ValueAnimator.ofFloat(0, 1);
        move.setDuration(480); move.setInterpolator(new PathInterpolator(.2f, 1.25f, .35f, 1));
        move.addUpdateListener(an -> {
          float q = (float) an.getAnimatedValue();
          v.setScaleX(.8f + .2f * q); v.setScaleY(.8f + .2f * q);
          v.setTranslationX(px(12) * (1 - q)); v.setTranslationY(px(16) * (1 - q));
        });
        move.start();
        ValueAnimator meta = ValueAnimator.ofFloat(0, 800);
        meta.setDuration(800); meta.setInterpolator(new android.view.animation.LinearInterpolator());
        meta.addUpdateListener(an -> {
          float t = (float) an.getAnimatedValue();
          v.tickT = Math.min(1, t / 380);
          v.metaT = Math.max(0, (t - 300) / 500);
          v.invalidate();
        });
        meta.start();
      });
    }
  }

  void react(int i, String emoji) {
    JSONObject m = list.optJSONObject(i);
    try {
      if (emoji.equals(m.optString("react")) && !m.has("peerReact")) m.remove("react"); else m.put("react", emoji);
      m.remove("peerReact");
    } catch (JSONException e) { }
    save();
    int y = scroll.getScrollY();
    render();
    scroll.post(() -> scroll.post(() -> scroll.scrollTo(0, y)));
    int n = 0;
    for (int k = 0; k < feed.getChildCount(); k++) {
      View child = feed.getChildAt(k);
      if (!(child instanceof Bubble) || n++ != i) continue;
      ValueAnimator pop = ValueAnimator.ofFloat(.4f, 1);
      pop.setDuration(420); pop.setInterpolator(new PathInterpolator(.2f, 1.6f, .4f, 1));
      pop.addUpdateListener(an -> { ((Bubble) child).chipT = (float) an.getAnimatedValue(); child.invalidate(); });
      pop.start();
    }
  }

  void at(FrameLayout p, View v, int x, int y, int w, int h) {
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(w, h);
    l.leftMargin = x; l.topMargin = y;
    p.addView(v, l);
  }

  void blur(boolean on) {
    if (Build.VERSION.SDK_INT < 31) return;
    RenderEffect e = on ? RenderEffect.createBlurEffect(px(8), px(8), Shader.TileMode.CLAMP) : null;
    back.setRenderEffect(e); page.setRenderEffect(e);
  }

  @Override public void onBackPressed() {
    if (arama.fullScreen()) { arama.mini(true); return; }
    if (pairing != null && pairing.active()) { pairing.close(); return; }
    if (stickers.getVisibility() == View.VISIBLE) { stickers.setVisibility(View.GONE); return; }
    if (overlay != null) close(); else super.onBackPressed();
  }

  void hit(int x, int y, int w, int h, Runnable action) {
    View v = new View(this);
    v.setOnClickListener(z -> { close(); action.run(); });
    at(overlay, v, x, y, w, h);
  }

  void menu(Bubble v, int i) { panels.message(v, i, list.optJSONObject(i)); }

  @Override protected void onActivityResult(int code, int result, Intent data) {
    if (result != RESULT_OK || data == null && code != 3) return;
    if (code == 7) { close(); backgroundPhoto(data.getData()); return; }
    if (code == 8) { gallery(); gallery.add(data); return; }
    if (code == 9) { arama.shareResult(data); return; }
    if (code == 6) {
      try (InputStream in = getContentResolver().openInputStream(data.getData());
           OutputStream out = new FileOutputStream(new File(getFilesDir(), "music"))) {
        byte[] buf = new byte[65536];
        for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
      } catch (IOException e) { say("Şarkı açılamadı"); return; }
      if (song != null) { song.release(); song = null; }
      music();
      return;
    }
    if (code == 5) { attach(data.getData()); return; }
    if (code == 4) {
      try (FileOutputStream out = new FileOutputStream(new File(getFilesDir(), "avatar.jpg"))) {
        Bitmap big = full(data.getData());
        float k = Math.min(1, 480f / Math.min(big.getWidth(), big.getHeight()));
        Bitmap.createScaledBitmap(big, Math.round(big.getWidth() * k), Math.round(big.getHeight() * k), true)
            .compress(Bitmap.CompressFormat.JPEG, 85, out);
      } catch (Exception e) { say("Fotoğraf açılamadı"); return; }
      publishProfile();
      profile();
      return;
    }
    try {
      Uri uri = code == 3 ? shotUri : data.getData();
      Bitmap bm;
      if (code == 3 && Build.VERSION.SDK_INT < 29) {
        bm = (Bitmap) data.getExtras().get("data");
      } else if (Build.VERSION.SDK_INT >= 28) {
        int side = code == 2 ? 320 : 1280;
        bm = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), uri), (d, info, src) -> {
          d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
          d.setTargetSampleSize(Math.max(1, Math.max(info.getSize().getWidth(), info.getSize().getHeight()) / side));
        });
      } else {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = 4;
        bm = BitmapFactory.decodeStream(getContentResolver().openInputStream(uri), null, o);
      }
      if (code == 2) {
        try (FileOutputStream out = new FileOutputStream(new File(getFilesDir(), "stk_" + System.currentTimeMillis() + ".png"))) {
          bm.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        stickers.setVisibility(View.GONE);
        toggleStickers();
        return;
      }
      File file = new File(getFilesDir(), System.currentTimeMillis() + ".jpg");
      try (FileOutputStream out = new FileOutputStream(file)) { bm.compress(Bitmap.CompressFormat.JPEG, 85, out); }
      push(new JSONObject().put("text", "").put("img", file.getPath()).put("ts", System.currentTimeMillis()));
    } catch (Exception e) {
      Toast.makeText(this, "Fotoğraf açılamadı", Toast.LENGTH_SHORT).show();
    }
  }

  Camera cam;
  int camId = 0, filter = 0;

  boolean allowed(String perm, int code) {
    if (checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED) return true;
    requestPermissions(new String[]{perm}, code);
    return false;
  }

  void close() {
    if (tone != null) { tone.release(); tone = null; }
    if (pulse != null) { pulse.cancel(); pulse = null; mic(true); }
    if (film != null) {
      try { film.stop(); } catch (RuntimeException e) { }
      film.release(); film = null;
    }
    if (cam != null) { cam.release(); cam = null; }
    if (overlay != null) {
      View old = overlay;
      overlay = null;
      blur(false);
      old.animate().alpha(0).setStartDelay(0).setDuration(150).start();
      handler.postDelayed(() -> root.removeView(old), 160);
    }
  }

  void photo(Bitmap bm) {
    File file = new File(getFilesDir(), System.nanoTime() + ".jpg");
    try (FileOutputStream out = new FileOutputStream(file)) {
      bm.compress(Bitmap.CompressFormat.JPEG, 88, out);
      push(new JSONObject().put("text", "").put("img", file.getPath()).put("ts", System.currentTimeMillis()));
    } catch (Exception e) { }
  }

  ColorMatrix matrix() {
    float[][] f = {{1,1,1,1,1,1}, {1.1f,1,1.02f,1.1f,.94f,1.03f}, {1.1f,.9f,1.12f,1,1,1}, {1.6f,1.1f,1,1,1,1},
        {1.1f,1,1,1.14f,1.03f,.86f}, {1.15f,1,1.04f,.92f,1,1.1f}, {0,1,1,1,1,1}};
    float[] v = f[filter];
    float k = v[1] * v[2], t = (1 - v[1]) * 127.5f;
    ColorMatrix m = new ColorMatrix();
    m.setSaturation(v[0]);
    m.postConcat(new ColorMatrix(new float[]{k*v[3],0,0,0,t, 0,k*v[4],0,0,t, 0,0,k*v[5],0,t, 0,0,0,1,0}));
    return m;
  }

  void camera() {
    if (!allowed(Manifest.permission.CAMERA, 3)) return;
    close();
    ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(), 0);
    int W = root.getWidth(), H = tall;
    overlay = new FrameLayout(this);
    overlay.setBackgroundColor(Color.BLACK);
    overlay.setClickable(true);
    slide(overlay, tall);
    TextureView view = new TextureView(this);
    at(overlay, view, (W - H * 3 / 4) / 2, 0, H * 3 / 4, H);
    view.setScaleX(camId == 1 ? -1 : 1); // ön kamera aynalanmaz: görünen = gönderilen
    final Paint look = new Paint();
    look.setColorFilter(new ColorMatrixColorFilter(matrix()));
    view.setLayerType(View.LAYER_TYPE_HARDWARE, look);
    Camera.CameraInfo info = new Camera.CameraInfo();
    Camera.getCameraInfo(camId, info);
    view.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
      public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
        try {
          cam = Camera.open(camId);
          Camera.Parameters pr = cam.getParameters();
          if (pr.getSupportedFocusModes().contains("continuous-picture")) pr.setFocusMode("continuous-picture");
          pr.setRotation(info.orientation);
          Camera.Size a = null, b = null;
          for (Camera.Size z : pr.getSupportedPreviewSizes()) if (z.width * 3 == z.height * 4 && z.width <= 1600 && (a == null || z.width > a.width)) a = z;
          for (Camera.Size z : pr.getSupportedPictureSizes()) if (z.width * 3 == z.height * 4 && z.width <= 4200 && (b == null || z.width > b.width)) b = z;
          if (a != null) pr.setPreviewSize(a.width, a.height);
          if (b != null) pr.setPictureSize(b.width, b.height);
          cam.setParameters(pr);
          cam.setDisplayOrientation(camId == 1 ? (360 - info.orientation) % 360 : info.orientation);
          cam.setPreviewTexture(st);
          cam.startPreview();
        } catch (Exception e) { Toast.makeText(MesajActivity.this, "Kamera açılamadı", Toast.LENGTH_SHORT).show(); }
      }
      public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { }
      public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { return true; }
      public void onSurfaceTextureUpdated(SurfaceTexture st) { }
    });
    at(overlay, image(R.drawable.m_camx), 0, 0, px(80), px(80));
    View shade = new View(this);
    shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0, 0xB0000000, 0xF0000000}));
    at(overlay, shade, 0, H - px(250), W, px(250));
    String[] icons2 = {"▦", "⟳"};
    for (int i = 0; i < 2; i++) {
      TextView t = label(icons2[i], 22, Color.WHITE, semi);
      t.setGravity(Gravity.CENTER);
      t.setBackground(pill(0x33FFFFFF, 99, 0x55FFFFFF));
      at(overlay, t, i == 0 ? px(36) : W - px(84), H - px(138), px(48), px(48));
    }
    String[] names = {"Normal", "Pembe", "Yumuşak", "Canlı", "Sıcak", "Soğuk", "Siyah beyaz"};
    LinearLayout row = new LinearLayout(this);
    row.setPadding(px(14), 0, px(14), 0);
    TextView[] chips = new TextView[names.length];
    for (int i = 0; i < names.length; i++) {
      int n = i;
      chips[i] = label(names[i], 11, Color.WHITE, semi);
      chips[i].setGravity(Gravity.CENTER);
      swatch(chips[i], i, i == filter);
      chips[i].setOnClickListener(z -> {
        filter = n;
        look.setColorFilter(new ColorMatrixColorFilter(matrix()));
        view.setLayerPaint(look);
        for (int j = 0; j < chips.length; j++) {
          swatch(chips[j], j, j == n);
        }
      });
      LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(62), -2);
      row.addView(chips[i], l);
    }
    HorizontalScrollView hs = new HorizontalScrollView(this);
    hs.addView(row);
    at(overlay, hs, 0, H - px(222), W, px(68));
    hit(px(16), px(14), px(48), px(48), () -> { });
    hit(px(36), H - px(138), px(48), px(48), this::pick);
    hit(W - px(84), H - px(138), px(48), px(48), () -> { camId = 1 - camId; camera(); });
    View shutter = tap(() -> {
      if (cam == null) return;
      if (videoMode) { film(); return; }
      try {
        cam.takePicture(null, null, (data, c) -> {
          BitmapFactory.Options o = new BitmapFactory.Options();
          o.inSampleSize = 2;
          Bitmap raw = BitmapFactory.decodeByteArray(data, 0, data.length, o);
          Matrix turn = new Matrix();
          int exif = 1;
          try { exif = new ExifInterface(new ByteArrayInputStream(data)).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1); }
          catch (IOException e) { }
          turn.postRotate(exif == 6 ? 90 : exif == 3 ? 180 : exif == 8 ? 270 : 0);
          Bitmap up = Bitmap.createBitmap(raw, 0, 0, raw.getWidth(), raw.getHeight(), turn, true);
          Bitmap done = Bitmap.createBitmap(up.getWidth(), up.getHeight(), Bitmap.Config.ARGB_8888);
          new Canvas(done).drawBitmap(up, 0, 0, look);
          close();
          photo(done);
        });
      } catch (RuntimeException e) { }
    });
    GradientDrawable ring = pill(Color.WHITE, 99, 0);
    ring.setStroke(px(6), 0xFFFF6FAE);
    shutter.setBackground(ring);
    at(overlay, shutter, W / 2 - px(46), H - px(160), px(92), px(92));
    TextView[] modes = {label("Fotoğraf", 13, Color.WHITE, semi), label("Video", 13, Color.WHITE, semi)};
    for (int i = 0; i < 2; i++) {
      int n = i;
      modes[i].setGravity(Gravity.CENTER);
      modes[i].setBackground(pill((i == 1) == videoMode ? 0xFFEC4899 : 0xFF222222, 99, 0));
      modes[i].setOnClickListener(z -> {
        if (film != null) return;
        videoMode = n == 1;
        for (int j = 0; j < 2; j++) modes[j].setBackground(pill(j == n ? 0xFFEC4899 : 0xFF222222, 99, 0));
      });
      at(overlay, modes[i], px(i == 0 ? 109 : 201), H - px(54), px(90), px(34));
    }
    root.addView(overlay, -1, -1);
  }

  Bitmap thumb(Uri uri) {
    try {
      if (Build.VERSION.SDK_INT >= 29) return getContentResolver().loadThumbnail(uri, new Size(360, 360), null);
      return MediaStore.Images.Thumbnails.getThumbnail(getContentResolver(), ContentUris.parseId(uri),
          MediaStore.Images.Thumbnails.MINI_KIND, null);
    } catch (Exception e) { return null; }
  }

  Bitmap full(Uri uri) throws IOException {
    if (Build.VERSION.SDK_INT >= 28)
      return ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), uri), (d, info, src) -> {
        d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
        d.setTargetSampleSize(Math.max(1, Math.max(info.getSize().getWidth(), info.getSize().getHeight()) / 1280));
      });
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inSampleSize = 4;
    try (InputStream in = getContentResolver().openInputStream(uri)) { return BitmapFactory.decodeStream(in, null, o); }
  }

  final ExecutorService pool = Executors.newFixedThreadPool(3);

  void pick() {
    String[] need = Build.VERSION.SDK_INT >= 33 ? new String[]{"android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO"}
        : new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
    for (String n : need) if (checkSelfPermission(n) != PackageManager.PERMISSION_GRANTED) { requestPermissions(need, 2); return; }
    close();
    ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(), 0);
    ArrayList<Uri> all = new ArrayList<>();
    Uri base = tab == 1 ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
    Set<String> favs = new HashSet<>(getSharedPreferences("mesaj", 0).getStringSet("fav", new HashSet<>()));
    if (tab == 2) for (String f : favs) all.add(Uri.parse(f));
    else try (Cursor q = getContentResolver().query(base, new String[]{"_id"}, "_display_name LIKE ?",
        new String[]{"%" + search + "%"}, "date_added DESC")) {
      while (q != null && q.moveToNext()) all.add(ContentUris.withAppendedId(base, q.getLong(0)));
    }
    LinkedHashSet<Uri> chosen = new LinkedHashSet<>();
    int W = root.getWidth(), off = tall - px(800);
    overlay = new FrameLayout(this);
    overlay.setBackgroundColor(0x61000000);
    overlay.setClickable(true);
    at(overlay, image(R.drawable.m_gal), 0, off, W, px(800));
    slide(overlay, px(736));
    TextView count = label("Seçilen: 0", 15, 0xFF7A1D4A, semi);
    at(overlay, count, px(16), off + px(747), px(160), px(28));
    GridView grid = new GridView(this);
    grid.setNumColumns(3);
    grid.setHorizontalSpacing(px(2));
    grid.setVerticalSpacing(px(2));
    int cell = (W - px(4)) / 3;
    grid.setAdapter(new BaseAdapter() {
      public int getCount() { return all.size(); }
      public Object getItem(int i) { return all.get(i); }
      public long getItemId(int i) { return i; }
      public View getView(int i, View old, ViewGroup parent) {
        ImageView v = old != null ? (ImageView) old : new ImageView(MesajActivity.this);
        v.setLayoutParams(new AbsListView.LayoutParams(cell, cell));
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Uri uri = all.get(i);
        v.setTag(uri);
        v.setImageBitmap(null);
        v.setAlpha(chosen.contains(uri) ? .5f : 1f);
        pool.execute(() -> {
          Bitmap t = thumb(uri);
          v.post(() -> { if (uri.equals(v.getTag())) v.setImageBitmap(t); });
        });
        return v;
      }
    });
    grid.setOnItemClickListener((a, v, i, id) -> {
      Uri uri = all.get(i);
      if (!chosen.remove(uri)) chosen.add(uri);
      v.setAlpha(chosen.contains(uri) ? .5f : 1f);
      count.setText("Seçilen: " + chosen.size());
    });
    grid.setOnItemLongClickListener((a, v, i, id) -> {
      String key = all.get(i).toString();
      boolean added = !favs.remove(key);
      if (added) favs.add(key);
      getSharedPreferences("mesaj", 0).edit().putStringSet("fav", new HashSet<>(favs)).apply();
      say(added ? "Favorilere eklendi" : "Favorilerden çıkarıldı");
      return true;
    });
    at(overlay, grid, 0, off + px(200), W, px(516));
    int[][] tabs = {{12, 104}, {144, 92}, {266, 114}};
    for (int i = 0; i < 3; i++) {
      int n = i;
      hit(px(tabs[i][0]), off + px(149), px(tabs[i][1]), px(44), () -> { tab = n; pick(); });
    }
    View line = new View(this);
    line.setBackgroundColor(0xFFD0307F);
    at(overlay, line, px(tabs[tab][0] + 8), off + px(195), px(tabs[tab][1] - 16), px(3));
    hit(px(350), off + px(90), px(42), px(44), () -> ask("Galeride ara", q -> { search = q; pick(); }));
    hit(px(12), off + px(90), px(44), px(44), () -> { });
    View go = tap(() -> {
      close();
      for (Uri uri : chosen) try {
        if (uri.toString().contains("/video/")) copyVideo(uri); else photo(full(uri));
      } catch (IOException e) { }
    });
    at(overlay, go, px(226), off + px(728), px(152), px(58));
    root.addView(overlay, -1, -1);
  }

  ToneGenerator tone;
  MediaRecorder film;
  String filmPath, search = "";
  boolean videoMode;
  int tab;

  void screen(int color) {
    close();
    ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(), 0);
    overlay = new FrameLayout(this);
    overlay.setBackgroundColor(color);
    overlay.setOnClickListener(z -> close());
    root.addView(overlay, -1, -1);
    View o = overlay;
    o.setAlpha(0);
    o.animate().alpha(1).setDuration(150).start();
    arama.front();
  }

  /** Tam ekran sayfayı açar (alarm, galeri). */
  private void page(FrameLayout p) {
    ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(), 0);
    overlay = p;
    root.addView(p, -1, -1);
    arama.front();
  }

  void gallery() {
    close();
    if (gallery == null) gallery = new Galeri(this);
    page(gallery.open());
  }

  void alarm() {
    close();
    page(new AlarmSayfa(this).open());
  }

  void say(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

  void ask(String title, java.util.function.Consumer<String> done) {
    EditText e = new EditText(this);
    new AlertDialog.Builder(this).setTitle(title).setView(e)
        .setPositiveButton("Ara", (d, w) -> done.accept(e.getText().toString().trim())).show();
  }

  void more() { panels.more(); }

  boolean micOn = true, camOn = true;
  ValueAnimator pulse;

  void videoAsk() {
    screen(0x61000000);
    micOn = camOn = true;
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setBackground(pill(0xFF262628, 20, 0));
    box.setClickable(true);
    String[] rows = {"Görüntülü aransın mı?", "🎤 Mikrofon açık", "📷 Kamera açık", "Ara", "Vazgeç"};
    for (int i = 0; i < 5; i++) {
      int n = i;
      TextView t = label(rows[i], i == 0 ? 16.5f : 15, i == 3 ? 0xFF4DA3FF : Color.WHITE, i == 0 || i == 3 ? font(700) : medium);
      t.setGravity(Gravity.CENTER);
      if (i > 0) {
        View line = new View(this);
        line.setBackgroundColor(0xFF444446);
        box.addView(line, -1, px(1));
      }
      box.addView(t, -1, px(i == 0 ? 72 : 51));
      t.setOnClickListener(z -> {
        if (n == 1) { micOn = !micOn; t.setText(micOn ? "🎤 Mikrofon açık" : "🔇 Mikrofon kapalı"); }
        if (n == 2) { camOn = !camOn; t.setText(camOn ? "📷 Kamera açık" : "🚫 Kamera kapalı"); }
        if (n == 3) { close(); arama.start(true, micOn, camOn); }
        if (n == 4) close();
      });
    }
    at(overlay, box, px(51), px(257), px(289), -2);
    from(box, 0, 0, .8f, 300, .2f, 1.4f, .35f, 1);
  }

  int vy(float css) { return Math.round(css * tall / 800f); }

  void mic(boolean on) { ((AudioManager) getSystemService(AUDIO_SERVICE)).setMicrophoneMute(!on); }

  Arama arama;

  void calling(boolean video) {
    close();
    arama.start(video);
  }

  void film() {
    if (film == null) {
      if (!allowed(Manifest.permission.RECORD_AUDIO, 1)) return;
      filmPath = new File(getFilesDir(), System.currentTimeMillis() + ".mp4").getPath();
      try {
        Camera.CameraInfo info = new Camera.CameraInfo();
        Camera.getCameraInfo(camId, info);
        cam.unlock();
        film = new MediaRecorder();
        film.setCamera(cam);
        film.setAudioSource(MediaRecorder.AudioSource.CAMCORDER);
        film.setVideoSource(MediaRecorder.VideoSource.CAMERA);
        film.setProfile(CamcorderProfile.get(camId, CamcorderProfile.QUALITY_HIGH));
        film.setOutputFile(filmPath);
        film.setOrientationHint(info.orientation);
        film.prepare();
        film.start();
        say("Kayıt başladı, durdurmak için tekrar bas");
      } catch (Exception e) { say("Video kaydedilemedi"); close(); }
    } else {
      close();
      sendVideo(filmPath);
    }
  }

  void sendVideo(String path) {
    try {
      MediaMetadataRetriever r = new MediaMetadataRetriever();
      r.setDataSource(path);
      Bitmap frame = r.getFrameAtTime(0);
      r.release();
      String img = path + ".jpg";
      try (FileOutputStream out = new FileOutputStream(img)) { frame.compress(Bitmap.CompressFormat.JPEG, 80, out); }
      push(new JSONObject().put("text", "").put("img", img).put("vid", path).put("ts", System.currentTimeMillis()));
    } catch (Exception e) { say("Video gönderilemedi"); }
  }

  void copyVideo(Uri uri) {
    File file = new File(getFilesDir(), System.nanoTime() + ".mp4");
    try (InputStream in = getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(file)) {
      byte[] buf = new byte[65536];
      for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
    } catch (IOException e) { say("Video açılamadı"); return; }
    sendVideo(file.getPath());
  }

  void watch(String path) {
    screen(Color.BLACK);
    VideoView v = new VideoView(this);
    v.setVideoPath(path);
    overlay.addView(v, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
    v.start();
  }

  static final String[] GIFTS = {"Pembe", "Kırmızı", "Mor", "Mavi", "Yeşil", "Gece", "Fiyonk", "Mavi Fiyonk", "Mor Fiyonk",
      "Siyah Fiyonk", "Zarf", "Şeker", "Çikolata", "Puantiye"};

  void gifts() {
    if (stickers.getVisibility() == View.VISIBLE) { stickers.setVisibility(View.GONE); return; }
    stickers.removeAllViews();
    LinearLayout card = card("Hediye kutusu seç, mesajın içine girsin");
    LinearLayout row = new LinearLayout(this);
    for (int i = 0; i < GIFTS.length; i++) {
      int n = i;
      LinearLayout cell = new LinearLayout(this);
      cell.setOrientation(LinearLayout.VERTICAL);
      ImageView v = new ImageView(this);
      v.setImageBitmap(giftBox(i));
      cell.addView(v, px(84), px(58));
      TextView name = label(GIFTS[i], 12, ui.fg, medium);
      name.setGravity(Gravity.CENTER);
      name.setSingleLine(true);
      cell.addView(name, px(84), -2);
      cell.setOnClickListener(z -> {
        String t = input.getText().toString().trim();
        if (t.isEmpty()) return;
        stickers.setVisibility(View.GONE);
        input.setText("");
        try { push(new JSONObject().put("text", t).put("gift", n).put("ts", System.currentTimeMillis())); }
        catch (JSONException e) { }
      });
      row.addView(cell);
      Ui.press(cell);
      ui.enter(cell, 0, 14, .5f, 420, Math.min(i, 8) * 35);
    }
    HorizontalScrollView h = new HorizontalScrollView(this);
    h.setHorizontalScrollBarEnabled(false);
    h.addView(row);
    card.addView(h, -1, -2);
    at(stickers, card, px(9), px(30), px(342), px(145));
    stickers.setVisibility(View.VISIBLE);
    ui.enter(card, 0, 12, .97f, 250, 0);
  }

  void openGift(View v, JSONObject m) {
    v.setPivotX(v.getWidth() / 2f); v.setPivotY(v.getHeight());
    ObjectAnimator shake = ObjectAnimator.ofFloat(v, "rotation", 0, -14, 12, -10, 8, 0);
    shake.setDuration(800);
    shake.addListener(new AnimatorListenerAdapter() {
      @Override public void onAnimationEnd(Animator a) {
        v.animate().scaleX(1.4f).scaleY(1.4f).alpha(0).setDuration(220).withEndAction(() -> {
          try { m.put("opened", true); } catch (JSONException x) { }
          save(); render();
        }).start();
      }
    });
    shake.start();
  }

  Bitmap giftBox(int n) {
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inScaled = false;
    n = Math.floorMod(n, GIFTS.length); // A3A'daki fazladan kutular en yakın görselle gösterilir
    return BitmapFactory.decodeResource(getResources(), getResources().getIdentifier("m_g" + n, "drawable", getPackageName()), o);
  }

  int tema, tall;
  String[] TEMA, NAMES;
  int[] MINE, CHIP, DAY, SURF, LINE, TYPE;
  String[] ID;

  List<String> lines(String file) {
    List<String> out = new ArrayList<>();
    try (BufferedReader r = new BufferedReader(new InputStreamReader(getAssets().open(file), "UTF-8"))) {
      for (String l; (l = r.readLine()) != null; ) out.add(l);
    } catch (IOException e) { }
    return out;
  }

  void loadThemes() {
    List<String> all = lines("themes.txt");
    int n = all.size();
    TEMA = new String[n]; NAMES = new String[n]; MINE = new int[n]; CHIP = new int[n]; DAY = new int[n]; SURF = new int[n]; LINE = new int[n]; TYPE = new int[n]; ID = new String[n];
    for (int i = 0; i < n; i++) {
      String[] a = all.get(i).split("\\|");
      TEMA[i] = i == 0 ? "" : "_" + a[0];
      NAMES[i] = a[1];
      MINE[i] = Color.parseColor(a[2]);
      CHIP[i] = Color.parseColor(a[3]);
      DAY[i] = Color.parseColor(a[4]); SURF[i] = Color.parseColor(a[5]); LINE[i] = Color.parseColor(a[6]);
      TYPE[i] = Color.parseColor(a[8]); ID[i] = a[0];
    }
  }

  int res(String name) { return getResources().getIdentifier(name + TEMA[tema], "drawable", getPackageName()); }

  LinearLayout panel(String title) {
    screen(0x61000000);
    ScrollView sc = new ScrollView(this);
    sc.setClickable(true);
    sc.setBackground(pill(0xFFFFE4F0, 28, 0xFFF6A6C8));
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(px(14), px(16), px(14), px(20));
    TextView t = label(title, 22, 0xFF7A1D4A, font(800));
    t.setGravity(Gravity.CENTER);
    col.addView(t, -1, -2);
    sc.addView(col);
    overlay.addView(sc, new FrameLayout.LayoutParams(-1, tall * 4 / 5, Gravity.BOTTOM));
    blur(true);
    slide(overlay, tall);
    return col;
  }

  void themes() {
    LinearLayout col = panel("");
    col.setPadding(0, 0, 0, px(24));
    col.removeAllViews();
    col.addView(image(R.drawable.m_th_head), -1, px(177));
    LinearLayout classic = new LinearLayout(this), night = new LinearLayout(this);
    classic.setPadding(px(8), 0, px(8), 0);
    night.setPadding(px(8), 0, px(8), 0);
    LinearLayout column = null;
    for (String id : lines("order.txt")) {
      int n = Arrays.asList(ID).indexOf(id);
      boolean dark = id.startsWith("w") && id.length() < 4;
      ImageView v = new ImageView(this);
      v.setImageResource(getResources().getIdentifier("m_k_" + id, "drawable", getPackageName()));
      v.setScaleType(ImageView.ScaleType.FIT_XY);
      if (n == tema) {
        GradientDrawable edge = pill(0, 20, 0);
        edge.setStroke(px(3), 0xFFEE5C9C);
        v.setForeground(edge);
      }
      v.setOnClickListener(z -> {
        getSharedPreferences("mesaj", 0).edit().putInt("tema", n).apply();
        try { sync.write("room/skin", new JSONObject().put("name", ID[n]).put("by", sync.id).put("ts", System.currentTimeMillis())); }
        catch (JSONException e) { }
        recreate();
      });
      LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(dark ? 109 : 131), px(dark ? 181 : 124));
      l.setMargins(px(7), px(5), px(7), px(5));
      if (dark) night.addView(v, l);
      else {
        if (column == null || column.getChildCount() == 2) {
          column = new LinearLayout(this);
          column.setOrientation(LinearLayout.VERTICAL);
          classic.addView(column);
        }
        column.addView(v, l);
      }
    }
    for (LinearLayout row : new LinearLayout[]{classic, night}) {
      if (row == night) col.addView(image(R.drawable.m_th_night), -1, px(36));
      HorizontalScrollView h = new HorizontalScrollView(this);
      h.setHorizontalScrollBarEnabled(false);
      h.addView(row);
      col.addView(h);
    }
    themeButtons(col);
  }

  private void themeButtons(LinearLayout col) {
    TextView pick = ui.primary("🖼️ Arka plan fotoğrafı seç");
    pick.setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 7));
    col.addView(pick, Ui.lp(-1, px(54), px(16), px(16), px(16), 0));
    if (new File(getFilesDir(), "arka.jpg").exists()) {
      TextView remove = ui.center("Fotoğrafı kaldır", 14, ui.accent, ui.bold);
      remove.setPadding(0, px(14), 0, px(4));
      remove.setOnClickListener(v -> { close(); backgroundPhoto(null); });
      col.addView(remove, -1, -2);
    }
  }

  void picker(int index) {
    LinearLayout col = panel("Tepki emojileri");
    for (String line : lines("emoji.txt")) {
      String[] a = line.split("\t");
      TextView t = label(a[0], 13, 0xFFEE5C9C, semi);
      t.setPadding(px(4), px(12), 0, px(6));
      col.addView(t);
      GridLayout grid = new GridLayout(this);
      grid.setColumnCount(6);
      for (String em : a[1].split(" ")) {
        TextView v = label(em, 28, Color.BLACK, Typeface.DEFAULT);
        v.setGravity(Gravity.CENTER);
        v.setOnClickListener(z -> {
          close();
          if (index >= 0) react(index, em);
          else {
            getSharedPreferences("mesaj", 0).edit().putString("dbl", em).apply();
            say("Çift dokunma tepkisi: " + em);
          }
        });
        grid.addView(v, (root.getWidth() - px(28)) / 6, px(52));
      }
      col.addView(grid);
    }
  }

  void swatch(TextView t, int i, boolean on) {
    int[] colors = {0xFFBBBBBB, 0xFFFF8CC0, 0xFFF3D9C8, 0xFFFF5A36, 0xFFE8A34A, 0xFF5AA9E6, 0xFF555555};
    GradientDrawable g = pill(colors[i], 99, on ? Color.WHITE : 0x33FFFFFF);
    g.setStroke(px(on ? 3 : 1), on ? Color.WHITE : 0x55FFFFFF);
    g.setSize(px(40), px(40));
    g.setBounds(0, 0, px(40), px(40));
    t.setCompoundDrawables(null, g, null, null);
    t.setAlpha(on ? 1f : .75f);
  }

  ImageView pfp, ring;

  Bitmap round() { return round(new File(getFilesDir(), "avatar.jpg")); }

  Bitmap round(File file) {
    Bitmap src = file.exists() ? small(file.getPath(), 240) : null;
    if (src == null) return null;
    int n = Math.min(src.getWidth(), src.getHeight());
    Bitmap out = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(out);
    Paint p = new Paint(3);
    c.drawCircle(120, 120, 120, p);
    p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
    int x = (src.getWidth() - n) / 2, y = (src.getHeight() - n) / 2;
    c.drawBitmap(src, new Rect(x, y, x + n, y + n), new Rect(0, 0, 240, 240), p);
    return out;
  }

  void from(View v, float dx, float dy, float scale, long ms, float a, float b, float c, float d) {
    v.setAlpha(0); v.setTranslationX(px(dx)); v.setTranslationY(px(dy)); v.setScaleX(scale); v.setScaleY(scale);
    v.animate().alpha(1).translationX(0).translationY(0).scaleX(1).scaleY(1).setDuration(ms)
        .setInterpolator(new PathInterpolator(a, b, c, d)).start();
  }

  /** Başlangıç konumu ilk kareden ÖNCE verilir; panel önce yerinde görünüp sonra kaymaz. */
  void slide(FrameLayout panel, int distance) {
    Ui.ready(panel, () -> {
      for (int i = 0; i < panel.getChildCount(); i++) {
        View v = panel.getChildAt(i);
        v.setTranslationY(distance);
        v.animate().translationY(0).setDuration(600).setInterpolator(new PathInterpolator(.18f, 1.05f, .3f, 1)).start();
      }
    });
  }

  void keep(int x, int y, int w, int h, Runnable r) { at(overlay, tap(r), x, y, w, h); }

  void profile() { panels.profile(); }

  void send(JSONObject m) {
    try { push(m.put("ts", System.currentTimeMillis())); } catch (JSONException e) { }
  }

  void plus() { panels.plus(); }

  void attach(Uri uri) {
    String name = "Dosya";
    try (Cursor q = getContentResolver().query(uri, new String[]{"_display_name"}, null, null, null)) {
      if (q != null && q.moveToFirst()) name = q.getString(0);
    }
    File f = new File(getFilesDir(), "dosya-" + System.nanoTime());
    try (InputStream in = getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(f)) {
      byte[] buf = new byte[65536];
      long total = 0;
      for (int n; (n = in.read(buf)) > 0; ) {
        if ((total += n) > 50_000_000) { say("Dosya çok büyük (en fazla 50 MB)"); f.delete(); return; }
        out.write(buf, 0, n);
      }
      String mime = getContentResolver().getType(uri);
      send(new JSONObject().put("text", "📄 " + name).put("file", f.getPath()).put("name", name)
          .put("mime", mime == null ? "application/octet-stream" : mime));
    } catch (Exception e) { say("Dosya okunamadı"); }
  }

  void location() {
    close();
    if (!allowed(Manifest.permission.ACCESS_FINE_LOCATION, 4)) return;
    android.location.LocationManager lm = (android.location.LocationManager) getSystemService(LOCATION_SERVICE);
    android.location.Location best = null;
    for (String name : lm.getProviders(true)) {
      android.location.Location l = lm.getLastKnownLocation(name);
      if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
    }
    if (best == null) { say("Konum alınamadı, GPS'i açıp tekrar dene"); return; }
    String point = best.getLatitude() + "," + best.getLongitude();
    try { send(new JSONObject().put("text", "📍 Konumum\n" + point).put("geo", "geo:" + point + "?q=" + point)); }
    catch (JSONException e) { }
  }

  void find() {
    screen(Color.BLACK);
    slide(overlay, tall);
    overlay.setOnClickListener(null);
    int W = root.getWidth();
    at(overlay, image(R.drawable.m_find), 0, 0, W, px(800));
    EditText field = new EditText(this);
    field.setHint("🔍  Mesajlarda ara");
    field.setSingleLine(true);
    field.setTextSize(0, 15 * u);
    field.setTextColor(0xFF7A1D4A);
    field.setPadding(px(16), 0, px(16), 0);
    field.setBackground(pill(0xFFFFE4F0, 23, 0xFFF6A6C8));
    at(overlay, field, px(12), px(12), px(332), px(46));
    LinearLayout found = new LinearLayout(this);
    found.setOrientation(LinearLayout.VERTICAL);
    ScrollView sc = new ScrollView(this);
    sc.addView(found);
    at(overlay, sc, px(12), px(72), px(368), px(420));
    keep(px(344), px(12), px(44), px(46), this::close);
    field.addTextChangedListener(new TextWatcher() {
      public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
      public void onTextChanged(CharSequence s, int a, int c, int d) {}
      public void afterTextChanged(Editable s) {
        found.removeAllViews();
        String q = s.toString().toLowerCase(new Locale("tr"));
        for (int i = 0; !q.isEmpty() && i < list.length(); i++) {
          String t = list.optJSONObject(i).optString("text");
          if (!t.toLowerCase(new Locale("tr")).contains(q)) continue;
          TextView r = label(t, 15, 0xFF7A1D4A, medium);
          r.setPadding(px(14), px(12), px(14), px(12));
          r.setBackground(pill(0xFFFFE4F0, 16, 0xFFF6A6C8));
          final int index = i;
          r.setOnClickListener(z -> {
            close();
            int child = 0;
            for (int b = 0; b < feed.getChildCount(); b++)
              if (feed.getChildAt(b) instanceof Bubble && child++ == index) scroll.smoothScrollTo(0, feed.getChildAt(b).getTop());
          });
          found.addView(r);
        }
      }
    });
  }

  MediaPlayer song;

  void pickSong() { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("audio/*"), 6); }

  void music() {
    if (song != null) {
      if (song.isPlaying()) { song.pause(); say("Müzik durdu"); } else { song.start(); say("Müzik çalıyor"); }
      return;
    }
    File f = new File(getFilesDir(), "music");
    if (!f.exists()) { pickSong(); return; }
    try {
      song = new MediaPlayer();
      song.setDataSource(f.getPath());
      song.setLooping(true);
      song.prepare();
      song.start();
      say("Müzik çalıyor · değiştirmek için basılı tut");
    } catch (IOException e) { song.release(); song = null; f.delete(); pickSong(); }
  }

  static String callLabel(JSONObject call) {
    String k = call.optBoolean("video") ? "Görüntülü" : "Sesli", st = call.optString("status");
    if (st.equals("started")) return k + " arama açıldı";
    if (st.equals("ended")) return k + " arama kapandı";
    if (st.equals("declined")) return "Reddedilen " + k.toLowerCase(new Locale("tr")) + " arama";
    if (st.equals("busy")) return "Meşgul";
    return "Cevapsız " + k.toLowerCase(new Locale("tr")) + " arama";
  }

  class Bubble extends View {
    final TextPaint tp = new TextPaint(1);
    final Paint p = new Paint(1);
    final String text, time, quote, emoji;
    final boolean first;
    boolean isLast = true;
    float metaT = 1, tickT = 1, chipT = 1;
    StaticLayout layout;
    Bitmap photo, sticker;
    final JSONObject msg;

    Bubble(Context c, JSONObject m, boolean first) {
      super(c);
      msg = m;
      if (m.has("gift") && !m.has("opened")) sticker = giftBox(m.optInt("gift"));
      if (m.has("stk")) sticker = BitmapFactory.decodeFile(m.optString("stk"));
      text = m.optString("text");
      time = new SimpleDateFormat("HH:mm", Locale.US).format(new Date(m.optLong("ts")));
      quote = m.optString("reply");
      emoji = m.optString("react");
      this.first = first;
      if (m.has("img")) photo = BitmapFactory.decodeFile(m.optString("img"));
      tp.setTypeface(medium); tp.setTextSize(16.5f * u); tp.setColor(Color.WHITE);
      setContentDescription(text + " " + time);
    }

    int extra() { return emoji.isEmpty() ? 0 : px(12); }

    @Override protected void onMeasure(int ws, int hs) {
      if (msg.has("voice")) { setMeasuredDimension(px(259), px(68) + extra()); return; }
      if (msg.has("call")) { setMeasuredDimension(px(250), px(68) + extra()); return; }
      if (sticker != null) { setMeasuredDimension(px(136), px(136) + extra()); return; }
      if (photo != null) {
        int w = px(240), h = w * photo.getHeight() / photo.getWidth();
        if (h > px(360)) { h = px(360); w = h * photo.getWidth() / photo.getHeight(); }
        setMeasuredDimension(w + px(8), h + px(26) + extra());
        return;
      }
      int max = px(248);
      layout = StaticLayout.Builder.obtain(text, 0, text.length(), tp, max)
          .setIncludePad(false).setLineSpacing(22.275f * u - tp.getFontSpacing(), 1).build();
      float wide = 0;
      for (int i = 0; i < layout.getLineCount(); i++) wide = Math.max(wide, layout.getLineWidth(i));
      float end = layout.getLineWidth(layout.getLineCount() - 1) + 62 * u;
      boolean fits = end <= max;
      float w = Math.max(wide, fits ? end : 62 * u);
      if (!quote.isEmpty()) w = Math.max(w, Math.min(max, tp.measureText(quote) * 13.5f / 16.5f + 22 * u));
      setMeasuredDimension((int) Math.ceil(w) + px(32),
          layout.getHeight() + px(fits ? 21 : 38) + (quote.isEmpty() ? 0 : px(47)) + extra());
    }

    @Override protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight() - extra(), big = 21 * u, small = 6 * u;
      float tr = first ? big : small, br = isLast ? big : small;
      if (sticker != null) {
        float k = Math.min(128 * u / sticker.getWidth(), 128 * u / sticker.getHeight());
        c.drawBitmap(sticker, null, new RectF(w - 4 * u - sticker.getWidth() * k, 4 * u, w - 4 * u, 4 * u + sticker.getHeight() * k), p);
        chip(c, w, h);
        return;
      }
      Path shape = new Path();
      shape.addRoundRect(new RectF(u / 2, u / 2, w - u / 2, h - u / 2),
          new float[]{big, big, tr, tr, br, br, big, big}, Path.Direction.CW);
      p.setStyle(Paint.Style.STROKE); p.setColor(0x0CB03C78);
      c.save(); c.translate(0, 2 * u);
      for (int i = 1; i <= 4; i++) { p.setStrokeWidth(i * 3 * u); c.drawPath(shape, p); }
      c.restore();
      boolean in = msg.optBoolean("gelen");
      p.setStyle(Paint.Style.FILL); p.setColor(in ? SURF[tema] : MINE[tema]); c.drawPath(shape, p);
      c.save(); c.clipPath(shape); c.translate(0, u);
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(u); p.setColor(0xB3FFFFFF); c.drawPath(shape, p);
      c.restore();
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(u); p.setColor(0x99FFFFFF); c.drawPath(shape, p);
      p.setStyle(Paint.Style.FILL);
      if (msg.has("voice")) {
        p.setColor(Color.WHITE); c.drawCircle(23 * u, 23 * u, 19 * u, p);
        p.setColor(0xFFD0307F);
        if (msg.optString("voice").equals(playing)) {
          c.drawRect(17 * u, 15 * u, 21 * u, 29 * u, p); c.drawRect(25 * u, 15 * u, 29 * u, 29 * u, p);
        } else {
          Path tri = new Path();
          tri.moveTo(18 * u, 16 * u); tri.lineTo(30 * u, 23 * u); tri.lineTo(18 * u, 30 * u); tri.close();
          c.drawPath(tri, p);
        }
        String[] a = msg.optString("wave").split(",");
        p.setColor(0x73FFFFFF);
        for (int i = 0; i < 32 && a.length >= 40; i++) {
          String n = a[i * 40 / 32];
          float bh = (4 + (n.isEmpty() ? 0 : Integer.parseInt(n)) * .25f) * u, x = (50 + i * 5.4f) * u;
          c.drawRoundRect(new RectF(x, 22.5f * u - bh / 2, x + 3 * u, 22.5f * u + bh / 2), 1.5f * u, 1.5f * u, p);
        }
        p.setColor(Color.WHITE); p.setTypeface(medium); p.setTextSize(11.5f * u);
        c.drawText(length(msg.optLong("dur")), 230 * u, 27 * u, p);
      } else if (msg.has("call")) {
        JSONObject call = msg.optJSONObject("call");
        String status = call.optString("status");
        boolean ok = status.equals("started") || status.equals("ended");
        p.setColor(Color.WHITE); c.drawCircle(30 * u, 30 * u, 19 * u, p);
        Drawable icon = ui.icon(call.optBoolean("video") ? Ui.I_CAM : Ui.I_CALL, ok ? 0xFF1FAF64 : status.equals("busy") ? 0xFFD98500 : 0xFFE5383B, 20);
        icon.setBounds(px(20), px(20), px(40), px(40));
        icon.draw(c);
        p.setStyle(Paint.Style.FILL); p.setColor(in ? TYPE[tema] : Color.WHITE); p.setTypeface(ui.bold); p.setTextSize(13.5f * u);
        c.drawText(callLabel(call), 57 * u, 26 * u, p);
        long d = call.optLong("dur");
        p.setTypeface(medium); p.setTextSize(11.5f * u);
        c.drawText(d > 0 ? (d >= 60 ? d / 60 + " dk " : "") + d % 60 + " sn" : "Dokun, tekrar ara", 57 * u, 44 * u, p);
      } else if (photo != null) {
        RectF dst = new RectF(4 * u, 4 * u, w - 4 * u, h - 22 * u);
        Path clip = new Path();
        clip.addRoundRect(dst, 17 * u, 17 * u, Path.Direction.CW);
        float s = Math.max(dst.width() / photo.getWidth(), dst.height() / photo.getHeight());
        float cw = dst.width() / s, ch = dst.height() / s;
        int sx = (int) ((photo.getWidth() - cw) / 2), sy = (int) ((photo.getHeight() - ch) / 2);
        c.save(); c.clipPath(clip);
        c.drawBitmap(photo, new Rect(sx, sy, sx + (int) cw, sy + (int) ch), dst, p);
        c.restore();
        if (msg.has("vid")) {
          p.setColor(Color.WHITE); p.setTextSize(44 * u); p.setTextAlign(Paint.Align.CENTER);
          c.drawText("▶", dst.centerX(), dst.centerY() + 15 * u, p);
          p.setTextAlign(Paint.Align.LEFT);
        }
      } else {
        float y = 10 * u;
        if (!quote.isEmpty()) {
          RectF box = new RectF(16 * u, y, w - 16 * u, y + 42 * u);
          Path clip = new Path();
          clip.addRoundRect(box, 10 * u, 10 * u, Path.Direction.CW);
          c.save(); c.clipPath(clip);
          p.setColor(0x33FFFFFF); c.drawRect(box, p);
          p.setColor(CHIP[tema]); c.drawRect(box.left, box.top, box.left + 3 * u, box.bottom, p);
          c.restore();
          p.setColor(Color.WHITE); p.setTypeface(font(700)); p.setTextSize(12 * u);
          c.drawText(in ? "" : "Sen", 27 * u, y + 16 * u, p);
          TextPaint q = new TextPaint(tp);
          q.setTextSize(13.5f * u);
          String cut = TextUtils.ellipsize(quote.replace('\n', ' '), q, w - 51 * u, TextUtils.TruncateAt.END).toString();
          c.drawText(cut, 27 * u, y + 33 * u, q);
          y += 47 * u;
        }
        tp.setColor(in ? TYPE[tema] : Color.WHITE);
        c.save(); c.translate(16 * u, y); layout.draw(c); c.restore();
      }
      float mid = layout != null ? h - 18 * u : h - 14 * u;
      p.setStyle(Paint.Style.FILL); p.setColor(Color.argb((int) (217 * metaT), 255, 255, 255)); if (in) p.setColor(0xFFB0507E); p.setTypeface(medium); p.setTextSize(11.5f * u);
      p.setTextAlign(Paint.Align.RIGHT);
      c.drawText(time, w - 37 * u, mid + (8 - 4 * metaT) * u, p);
      p.setTextAlign(Paint.Align.LEFT);
      if (in) { chip(c, w, h); return; }
      char state = demo || msg.optBoolean("demo") ? 'r' : msg.has("id") ? sync.tick(msg.optString("id"), msg.optLong("ts")) : 'w';
      c.save(); c.translate(w - 34 * u, mid - 7 * u); c.scale(.86f * u, .86f * u);
      Path tick = new Path();
      if (state == 'w') { // henüz sunucuya ulaşmadı: saat
        tick.addCircle(11, 8, 6.5f, Path.Direction.CW);
        tick.moveTo(11, 4.5f); tick.lineTo(11, 8); tick.lineTo(13.5f, 9.5f);
      } else {
        tick.moveTo(2.5f, 8.5f); tick.rLineTo(3.5f, 3.5f); tick.rLineTo(7.5f, -8);
        if (state != 's') { tick.moveTo(8.5f, 8.5f); tick.rLineTo(3.5f, 3.5f); tick.rLineTo(7.5f, -8); }
      }
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(state == 'w' ? 1.3f : 1.8f); p.setColor(state == 'r' ? 0xFF4FD1FF : 0xCCFFFFFF);
      p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
      c.clipRect(0f, -2f, 22f * tickT, 18f); c.drawPath(tick, p); c.restore();
      p.setStrokeCap(Paint.Cap.BUTT);
      chip(c, w, h);
    }

    void chip(Canvas c, float w, float h) {
      if (!emoji.isEmpty()) {
        RectF chip = new RectF(w - 41 * u, h - 9.5f * u, w - 8 * u, h + 11.5f * u);
        c.save(); c.scale(chipT, chipT, chip.centerX(), chip.centerY());
        p.setStyle(Paint.Style.FILL); p.setColor(SURF[tema]); c.drawRoundRect(chip, 11 * u, 11 * u, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(u); p.setColor(LINE[tema]); c.drawRoundRect(chip, 11 * u, 11 * u, p);
        p.setStyle(Paint.Style.FILL); p.setColor(Color.BLACK); p.setTextSize(13 * u); p.setTextAlign(Paint.Align.CENTER);
        c.drawText(emoji, chip.centerX(), chip.centerY() + 4.5f * u, p);
        p.setTextAlign(Paint.Align.LEFT);
        c.restore();
      }
    }
  }
}
