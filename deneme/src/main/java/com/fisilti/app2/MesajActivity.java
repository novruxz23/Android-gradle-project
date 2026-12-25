package com.fisilti.app2;

import android.app.Activity;
import android.content.*;
import android.content.ClipboardManager;
import android.graphics.drawable.GradientDrawable;
import android.view.inputmethod.InputMethodManager;
import java.io.*;
import android.media.ExifInterface;
import android.app.AlertDialog;
import android.provider.AlarmClock;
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
import android.widget.*;
import org.json.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** WebView'siz mesaj ekranı. Görseller ve ölçüler orijinal ekrandan (392px genişlik) alındı. */
public class MesajActivity extends Activity {
  float u;
  Typeface medium, semi;
  LinearLayout feed;
  ScrollView scroll;
  EditText input;
  JSONArray list;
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
    u = getResources().getDisplayMetrics().widthPixels / 392f;
    tema = getSharedPreferences("mesaj", 0).getInt("tema", 0);
    loadThemes();
    medium = font(500); semi = font(600);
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
    at(head, tap(this::profile), px(12), px(8), px(44), px(44));
    decorate();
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
    rbar.setBackground(pill(0xFFFFE4F0, 14, 0xFFF6A6C8));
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
    input.setTextColor(Color.WHITE);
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

    try { list = new JSONArray(getSharedPreferences("mesaj", 0).getString("list", "[]")); }
    catch (JSONException e) { list = new JSONArray(); }
    render();
    root.addOnLayoutChangeListener((v, l, t, r, b2, a, b3, c, d) -> tall = Math.max(tall, b2 - t));
    page.setLayoutTransition(new android.animation.LayoutTransition());
    root.addView(new Hearts(this), 1, new FrameLayout.LayoutParams(-1, -1));
    root.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
      public void onChildViewAdded(View p, View child) {
        if (child instanceof TextView) return;
        child.setAlpha(0); child.setTranslationY(px(70));
        child.animate().alpha(1).translationY(0).setDuration(280).setInterpolator(new PathInterpolator(.2f, .9f, .25f, 1)).start();
      }
      public void onChildViewRemoved(View p, View child) { }
    });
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

  @Override protected void onStop() { finishRecord(false); stopPlay(); close(); super.onStop(); }

  void toggleStickers() {
    if (stickers.getVisibility() == View.VISIBLE) { stickers.setVisibility(View.GONE); return; }
    stickers.removeAllViews();
    stickers.addView(image(R.drawable.m_stk), -1, -1);
    at(stickers, tap(() -> startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 2)),
        px(13), px(39), px(79), px(79));
    LinearLayout row = new LinearLayout(this);
    File[] all = getFilesDir().listFiles((d, n) -> n.startsWith("stk_"));
    for (File f : all) {
      ImageView v = new ImageView(this);
      v.setImageBitmap(BitmapFactory.decodeFile(f.getPath()));
      v.setOnClickListener(z -> {
        stickers.setVisibility(View.GONE);
        try { push(new JSONObject().put("text", "").put("stk", f.getPath()).put("ts", System.currentTimeMillis())); }
        catch (JSONException e) { }
      });
      LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(79), px(79));
      l.rightMargin = px(8);
      row.addView(v, l);
    }
    HorizontalScrollView h = new HorizontalScrollView(this);
    h.addView(row);
    at(stickers, h, px(100), px(39), px(247), px(79));
    stickers.setVisibility(View.VISIBLE);
  }

  void save() { getSharedPreferences("mesaj", 0).edit().putString("list", list.toString()).apply(); }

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
      TextView chip = label("♡  " + (day.equals(f.format(new Date())) ? "Bugün" : day) + "  ♡", 12, Color.WHITE, semi);
      chip.setPadding(px(15), px(6), px(15), px(6));
      chip.setBackground(pill(CHIP[tema], 99, 0xA6FFFFFF));
      LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
      l.gravity = Gravity.CENTER_HORIZONTAL;
      l.topMargin = i > 0 ? px(14) : 0;
      feed.addView(chip, l);
    }
    Bubble v = new Bubble(this, m, newDay);
    GestureDetector g = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
      @Override public boolean onDown(MotionEvent e) { return true; }
      @Override public boolean onDoubleTap(MotionEvent e) { react(i, getSharedPreferences("mesaj", 0).getString("dbl", "💗")); return true; }
      @Override public boolean onSingleTapUp(MotionEvent e) {
        if (m.has("voice") && e.getX() < px(46)) play(m.optString("voice"));
        else if (m.has("vid")) watch(m.optString("vid"));
        else if (m.has("geo")) {
          try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(m.optString("geo")))); }
          catch (ActivityNotFoundException x) { say("Harita uygulaması yok"); }
        }
        else if (m.has("gift") && !m.has("opened")) {
          try { m.put("opened", true); } catch (JSONException x) { }
          save(); render();
          burst(x0(v), y0(v));
        }
        return true;
      }
      @Override public void onLongPress(MotionEvent e) { menu(v, i); }
    });
    v.setOnTouchListener((x, e) -> g.onTouchEvent(e));
    LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
    l.gravity = Gravity.END;
    l.topMargin = px(newDay ? 20 : 4);
    feed.addView(v, l);
    last = v;
    if (animate) {
      v.setScaleX(.6f); v.setScaleY(.6f); v.setAlpha(0);
      v.post(() -> { v.setPivotX(v.getWidth()); v.setPivotY(v.getHeight());
        v.animate().scaleX(1).scaleY(1).alpha(1).setDuration(480)
            .setInterpolator(new PathInterpolator(.2f, 1.25f, .35f, 1)).start(); });
    }
  }

  void react(int i, String emoji) {
    burst(root.getWidth() * .7f, tall * .5f);
    JSONObject m = list.optJSONObject(i);
    try {
      if (emoji.equals(m.optString("react"))) m.remove("react"); else m.put("react", emoji);
    } catch (JSONException e) { }
    save();
    int y = scroll.getScrollY();
    render();
    scroll.post(() -> scroll.post(() -> scroll.scrollTo(0, y)));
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

  @Override public void onBackPressed() { if (overlay != null) close(); else super.onBackPressed(); }

  void hit(int x, int y, int w, int h, Runnable action) {
    View v = new View(this);
    v.setOnClickListener(z -> { close(); action.run(); });
    at(overlay, v, x, y, w, h);
  }

  void menu(Bubble v, int i) {
    close();
    ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(), 0);
    JSONObject m = list.optJSONObject(i);
    int[] a = new int[2], b = new int[2];
    v.getLocationInWindow(a); root.getLocationInWindow(b);
    int h = v.getHeight();
    int top = Math.max(px(70), Math.min(a[1] - b[1], tall - h - px(250)));
    Bitmap shot = Bitmap.createBitmap(v.getWidth(), h, Bitmap.Config.ARGB_8888);
    v.draw(new Canvas(shot));
    overlay = new FrameLayout(this);
    overlay.setBackgroundColor(0x61000000);
    overlay.setOnClickListener(z -> close());
    ImageView copy = new ImageView(this);
    copy.setImageBitmap(shot);
    at(overlay, copy, a[0] - b[0], top, v.getWidth(), h);
    at(overlay, image(R.drawable.m_rx), px(16), top - px(62), px(352), px(54));
    String[] emojis = {"💗", "😍", "😮", "😢", "👍", "🔥", "🥰"};
    for (int k = 0; k < 7; k++) {
      String em = emojis[k];
      hit(px(25 + 42 * k), top - px(55), px(40), px(40), () -> react(i, em));
    }
    hit(px(319), top - px(55), px(40), px(40), () -> picker(i));
    int y = top + h + px(8);
    at(overlay, image(R.drawable.m_menu), px(118), y, px(250), px(232));
    String when = new SimpleDateFormat("EEE HH:mm", new Locale("tr")).format(new Date(m.optLong("ts")));
    at(overlay, label(when, 12, 0xFFB0507E, medium), px(129), y + px(10), px(200), px(20));
    String text = m.optString("text");
    String preview = m.has("img") ? "Fotoğraf" : m.has("voice") ? "Sesli mesaj" : m.has("stk") ? "Çıkartma" : text;
    hit(px(119), y + px(36), px(248), px(47), () -> { cancel(); reply = preview; quoteBar("Sen", preview); });
    hit(px(119), y + px(83), px(248), px(47), () -> ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
        .setPrimaryClip(ClipData.newPlainText("mesaj", text)));
    hit(px(119), y + px(130), px(248), px(47), () -> {
      if (text.isEmpty()) return;
      cancel(); edit = i; input.setText(text); input.setSelection(input.length()); quoteBar("Düzenle", text);
    });
    hit(px(119), y + px(177), px(248), px(53), () -> { cancel(); list.remove(i); save(); render(); });
    blur(true);
    root.addView(overlay, -1, -1);
  }

  @Override protected void onActivityResult(int code, int result, Intent data) {
    if (result != RESULT_OK) return;
    if (code == 5) { attach(data.getData()); return; }
    if (code == 4) {
      try (FileOutputStream out = new FileOutputStream(new File(getFilesDir(), "avatar.jpg"))) {
        full(data.getData()).compress(Bitmap.CompressFormat.JPEG, 88, out);
      } catch (Exception e) { say("Fotoğraf açılamadı"); return; }
      decorate();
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
    if (film != null) {
      try { film.stop(); } catch (RuntimeException e) { }
      film.release(); film = null;
    }
    if (cam != null) { cam.release(); cam = null; }
    if (overlay != null) { root.removeView(overlay); overlay = null; blur(false); }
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
    TextureView view = new TextureView(this);
    at(overlay, view, (W - H * 3 / 4) / 2, 0, H * 3 / 4, H);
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
  }

  void say(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

  void ask(String title, java.util.function.Consumer<String> done) {
    EditText e = new EditText(this);
    new AlertDialog.Builder(this).setTitle(title).setView(e)
        .setPositiveButton("Ara", (d, w) -> done.accept(e.getText().toString().trim())).show();
  }

  void more() {
    screen(0);
    at(overlay, image(R.drawable.m_more), px(150), px(55), px(236), px(395));
    Runnable none = () -> say("Bu ekran henüz yok");
    Runnable[] act = {this::pick,
        () -> new AlertDialog.Builder(this).setTitle("Tel Bilgi").setMessage(Build.MANUFACTURER + " " + Build.MODEL
            + "\nAndroid " + Build.VERSION.RELEASE + " (benim telefonum)" + "\nPil %" + ((BatteryManager) getSystemService(BATTERY_SERVICE))
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            + "\n\nKARŞIDAKİ TELEFON\nBilgi alınamadı (henüz eşleşme yok)").show(),
        () -> { try { startActivity(new Intent(AlarmClock.ACTION_SHOW_ALARMS)); } catch (Exception e) { say("Saat uygulaması yok"); } },
        () -> ask("Mesajlarda ara", q -> {
          int child = 0;
          String last2 = "";
          SimpleDateFormat f = new SimpleDateFormat("d MMMM", new Locale("tr"));
          for (int i = 0; i < list.length(); i++) {
            JSONObject m = list.optJSONObject(i);
            String day = f.format(new Date(m.optLong("ts")));
            if (!day.equals(last2)) { last2 = day; child++; }
            if (!q.isEmpty() && m.optString("text").toLowerCase().contains(q.toLowerCase())) {
              scroll.smoothScrollTo(0, feed.getChildAt(child).getTop());
              return;
            }
            child++;
          }
          say("Bulunamadı");
        }), this::profile, this::sent, this::frames, this::themes, this::emojis};
    act[1] = this::phone;
    act[2] = this::alarm;
    act[3] = this::find;
    for (int i = 0; i < 9; i++) hit(px(155), px(64 + i * 42), px(226), px(40), act[i]);
  }

  void videoAsk() {
    screen(0x61000000);
    at(overlay, image(R.drawable.m_ask), px(51), px(257), px(289), px(286));
    hit(px(51), px(443), px(289), px(40), () -> calling(true));
    hit(px(51), px(496), px(289), px(40), () -> { });
  }

  void calling(boolean video) {
    if (!allowed(Manifest.permission.RECORD_AUDIO, 1) || video && !allowed(Manifest.permission.CAMERA, 3)) return;
    screen(Color.BLACK);
    overlay.setOnClickListener(null);
    overlay.addView(image(R.drawable.m_call), -1, -1);
    if (video) {
      TextureView v = new TextureView(this);
      int H = tall;
      at(overlay, v, (root.getWidth() - H * 3 / 4) / 2, 0, H * 3 / 4, H);
      v.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
        public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
          try {
            cam = Camera.open(Camera.getNumberOfCameras() > 1 ? 1 : 0);
            cam.setDisplayOrientation(90);
            cam.setPreviewTexture(st);
            cam.startPreview();
          } catch (Exception e) { say("Kamera açılamadı"); }
        }
        public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { }
        public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { return true; }
        public void onSurfaceTextureUpdated(SurfaceTexture st) { }
      });
    }
    at(overlay, image(R.drawable.m_hang), px(160), px(678), px(72), px(90));
    hit(px(160), px(678), px(72), px(72), () -> { });
    tone = new ToneGenerator(AudioManager.STREAM_VOICE_CALL, 70);
    tone.startTone(ToneGenerator.TONE_SUP_RINGTONE);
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

  void gifts() {
    if (stickers.getVisibility() == View.VISIBLE) { stickers.setVisibility(View.GONE); return; }
    stickers.removeAllViews();
    at(stickers, image(R.drawable.m_gift), px(9), px(37), px(342), px(139));
    int[] cx = {51, 136, 223, 308};
    for (int i = 0; i < 4; i++) {
      int n = i;
      at(stickers, tap(() -> {
        String t = input.getText().toString().trim();
        if (t.isEmpty()) return;
        stickers.setVisibility(View.GONE);
        input.setText("");
        try { push(new JSONObject().put("text", t).put("gift", n).put("ts", System.currentTimeMillis())); }
        catch (JSONException e) { }
      }), px(9 + cx[i] - 35), px(70), px(70), px(90));
    }
    stickers.setVisibility(View.VISIBLE);
  }

  Bitmap giftBox(int n) {
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inScaled = false;
    Bitmap all = BitmapFactory.decodeResource(getResources(), R.drawable.m_gift, o);
    int[] cx = {51, 136, 223, 308};
    return Bitmap.createBitmap(all, (cx[n] - 28) * 3, 45 * 3, 56 * 3, 54 * 3);
  }

  int tema, tall;
  String[] TEMA, NAMES;
  int[] MINE, CHIP;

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
    TEMA = new String[n]; NAMES = new String[n]; MINE = new int[n]; CHIP = new int[n];
    for (int i = 0; i < n; i++) {
      String[] a = all.get(i).split("\\|");
      TEMA[i] = i == 0 ? "" : "_" + a[0];
      NAMES[i] = a[1];
      MINE[i] = Color.parseColor(a[2]);
      CHIP[i] = Color.parseColor(a[3]);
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
    return col;
  }

  void themes() {
    LinearLayout col = panel("Tema");
    GridLayout grid = null;
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inSampleSize = 6;
    for (int i = 0; i < TEMA.length; i++) {
      boolean night = TEMA[i].startsWith("_w"), first = night && !TEMA[i - 1].startsWith("_w");
      if (i == 0 || first) {
        TextView t = label(night ? "GECE KOLEKSİYONU" : "KLASİK TEMALAR", 12, 0xFFEE5C9C, semi);
        t.setPadding(px(4), px(14), 0, px(8));
        col.addView(t);
        grid = new GridLayout(this);
        grid.setColumnCount(3);
        col.addView(grid);
      }
      int n = i;
      LinearLayout card = new LinearLayout(this);
      card.setOrientation(LinearLayout.VERTICAL);
      card.setPadding(px(5), px(5), px(5), px(5));
      card.setBackground(pill(i == tema ? 0xFFEE5C9C : 0xFFFFC6DE, 16, 0));
      ImageView v = new ImageView(this);
      v.setScaleType(ImageView.ScaleType.CENTER_CROP);
      v.setImageBitmap(BitmapFactory.decodeResource(getResources(),
          getResources().getIdentifier("m_bg" + TEMA[i], "drawable", getPackageName()), o));
      card.addView(v, -1, px(night ? 150 : 90));
      TextView name = label(NAMES[i], 11, i == tema ? Color.WHITE : 0xFF7A1D4A, semi);
      name.setGravity(Gravity.CENTER);
      name.setSingleLine(true);
      card.addView(name, -1, -2);
      card.setOnClickListener(z -> {
        getSharedPreferences("mesaj", 0).edit().putInt("tema", n).apply();
        recreate();
      });
      GridLayout.LayoutParams l = new GridLayout.LayoutParams();
      l.width = (root.getWidth() - px(28)) / 3 - px(8);
      l.setMargins(px(4), px(4), px(4), px(4));
      grid.addView(card, l);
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

  float x0(View v) { return root.getWidth() * .65f; }
  float y0(View v) { return tall * .55f; }

  void burst(float x, float y) {
    for (int i = 0; i < 16; i++) {
      TextView h = label("♥", 14 + i % 4 * 5, MINE[tema], semi);
      at(root, h, (int) x, (int) y, -2, -2);
      double a = i * Math.PI / 8;
      h.animate().translationX((float) Math.cos(a) * px(60 + i % 3 * 35)).translationY((float) Math.sin(a) * px(70 + i % 5 * 20))
          .alpha(0).setDuration(800).withEndAction(() -> root.removeView(h)).start();
    }
  }

  class Hearts extends View {
    final Paint p = new Paint(1);
    Hearts(Context c) { super(c); }
    @Override protected void onDraw(Canvas c) {
      long t = android.os.SystemClock.uptimeMillis();
      for (int i = 0; i < 9; i++) {
        float phase = (t / (11000f + i * 900) + i * .13f) % 1;
        p.setColor(MINE[tema]); p.setAlpha((int) (110 * (1 - phase))); p.setTextSize((12 + i % 3 * 6) * u);
        c.drawText("♥", getWidth() * ((i * .37f + .05f) % 1) + (float) Math.sin(t / 900.0 + i) * 14 * u, getHeight() * (1 - phase), p);
      }
      postInvalidateDelayed(32);
    }
  }

  ImageView pfp, ring;

  Bitmap round() {
    Bitmap src = BitmapFactory.decodeFile(new File(getFilesDir(), "avatar.jpg").getPath());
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

  void decorate() {
    pfp.setImageBitmap(round());
    int f = getSharedPreferences("mesaj", 0).getInt("frame", 0);
    if (f == 0) ring.setImageDrawable(null);
    else ring.setImageResource(getResources().getIdentifier("m_f" + f, "drawable", getPackageName()));
  }

  int sheet(int res) {
    screen(Color.BLACK);
    int off = tall - px(800);
    at(overlay, image(res), 0, off, root.getWidth(), px(800));
    return off;
  }

  void keep(int x, int y, int w, int h, Runnable r) { at(overlay, tap(r), x, y, w, h); }

  void profile() {
    int off = sheet(R.drawable.m_prof);
    Bitmap me = round();
    if (me != null) {
      ImageView v = new ImageView(this);
      v.setImageBitmap(me);
      at(overlay, v, px(134), off + px(380), px(122), px(122));
    }
    keep(px(130), off + px(376), px(130), px(130),
        () -> startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 4));
    EditText name = new EditText(this);
    name.setText(getSharedPreferences("mesaj", 0).getString("name", ""));
    name.setHint("Adın");
    name.setSingleLine(true);
    final View page2 = overlay;
    name.setOnFocusChangeListener((v, focused) -> page2.setTranslationY(focused ? -px(260) : 0));
    name.setGravity(Gravity.CENTER);
    name.setTextSize(0, 16 * u);
    name.setTextColor(0xFF7A1D4A);
    name.setBackground(pill(0xFFFFC6DE, 18, 0xFFF6A6C8));
    at(overlay, name, px(19), off + px(596), px(354), px(55));
    keep(px(19), off + px(665), px(354), px(55), () -> {
      getSharedPreferences("mesaj", 0).edit().putString("name", name.getText().toString().trim()).apply();
      close();
      say("Kaydedildi");
    });
    keep(px(130), off + px(740), px(130), px(40), this::close);
  }

  void sent() {
    int off = sheet(R.drawable.m_files);
    LinearLayout row = new LinearLayout(this);
    for (int i = list.length() - 1; i >= 0; i--) {
      JSONObject m = list.optJSONObject(i);
      if (!m.has("img")) continue;
      ImageView v = new ImageView(this);
      v.setImageBitmap(BitmapFactory.decodeFile(m.optString("img")));
      v.setScaleType(ImageView.ScaleType.CENTER_CROP);
      v.setOnClickListener(z -> {
        if (m.has("vid")) watch(m.optString("vid"));
        else {
          screen(Color.BLACK);
          ImageView big = new ImageView(this);
          big.setImageBitmap(BitmapFactory.decodeFile(m.optString("img")));
          overlay.addView(big, -1, -1);
        }
      });
      LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(96), px(96));
      l.rightMargin = px(8);
      row.addView(v, l);
    }
    if (row.getChildCount() > 0) {
      HorizontalScrollView h = new HorizontalScrollView(this);
      h.setBackgroundColor(0xFFFFD6E8);
      h.setPadding(px(8), px(7), px(8), px(7));
      h.addView(row);
      at(overlay, h, px(17), off + px(598), px(357), px(110));
    }
    keep(px(19), off + px(720), px(354), px(56), this::close);
  }

  void frames() {
    int off = sheet(R.drawable.m_frame);
    for (int k = 0; k < 9; k++) {
      int n = k;
      int[] x = {26, 141, 255}, y = {462, 571, 679};
      keep(px(x[k % 3]), off + px(y[k / 3]), px(109), px(102), () -> {
        getSharedPreferences("mesaj", 0).edit().putInt("frame", n).apply();
        decorate();
        close();
        say("Çerçeve seçildi");
      });
    }
  }

  void emojis() {
    int off = sheet(R.drawable.m_emoji);
    String[] e = {"💗", "❤️", "🧡", "💛", "💚", "💙", "💜", "🩷", "🤍", "🖤", "💖", "💕", "💞", "💓", "💘", "💝", "💔", "🫶",
        "😍", "🥰", "😘", "💋"};
    keep(px(10), off + px(512), px(372), px(44), () -> picker(-1));
    int[] x = {53, 111, 168, 226, 283, 338}, y = {606, 662, 719, 776};
    for (int k = 0; k < e.length; k++) {
      String em = e[k];
      keep(px(x[k % 6] - 26), off + px(y[k / 6] - 26), px(52), px(52), () -> {
        getSharedPreferences("mesaj", 0).edit().putString("dbl", em).apply();
        close();
        say("Çift dokunma tepkisi: " + em);
      });
    }
  }

  void phone() {
    int off = sheet(R.drawable.m_tel);
    keep(px(165), off + px(647), px(60), px(60), this::close);
    int battery = ((BatteryManager) getSystemService(BATTERY_SERVICE)).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
    TextView mine = label("Benim telefonum: " + Build.MANUFACTURER + " " + Build.MODEL + "\nAndroid "
        + Build.VERSION.RELEASE + " · Pil %" + battery, 13, 0xFF7A1D4A, semi);
    mine.setGravity(Gravity.CENTER);
    mine.setBackground(pill(0xFFFFE4F0, 16, 0xFFF6A6C8));
    at(overlay, mine, px(24), off + px(724), px(344), px(62));
  }

  void send(JSONObject m) {
    try { push(m.put("ts", System.currentTimeMillis())); } catch (JSONException e) { }
  }

  void plus() {
    int off = sheet(R.drawable.m_plus);
    keep(px(142), off + px(572), px(236), px(74), () -> startActivityForResult(
        new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 5));
    keep(px(142), off + px(658), px(236), px(74), this::location);
  }

  void attach(Uri uri) {
    String name = "Dosya";
    try (Cursor q = getContentResolver().query(uri, new String[]{"_display_name"}, null, null, null)) {
      if (q != null && q.moveToFirst()) name = q.getString(0);
    }
    try { send(new JSONObject().put("text", "📄 " + name)); } catch (JSONException e) { }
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

  void alarm() {
    screen(0xFFFFB0CF);
    overlay.setOnClickListener(null);
    int W = root.getWidth();
    ScrollView sc = new ScrollView(this);
    FrameLayout f = new FrameLayout(this);
    sc.addView(f, W, px(1126));
    overlay.addView(sc, -1, -1);
    at(f, image(R.drawable.m_alarm), 0, 0, W, px(1126));
    TextClock time = new TextClock(this);
    time.setFormat24Hour("HH:mm"); time.setFormat12Hour("HH:mm");
    time.setTextSize(0, 62 * u); time.setTextColor(Color.WHITE); time.setTypeface(font(800)); time.setGravity(Gravity.CENTER);
    at(f, time, px(96), px(72), px(200), px(76));
    TextClock date = new TextClock(this);
    date.setFormat24Hour("d MMMM EEEE"); date.setFormat12Hour("d MMMM EEEE");
    date.setTextSize(0, 14 * u); date.setTextColor(Color.WHITE); date.setTypeface(semi); date.setGravity(Gravity.CENTER);
    at(f, date, px(96), px(148), px(200), px(24));
    LinearLayout wheel = new LinearLayout(this);
    wheel.setGravity(Gravity.CENTER);
    wheel.setBackground(pill(0xFFFFBFD8, 20, 0));
    NumberPicker hour = new NumberPicker(this), minute = new NumberPicker(this);
    hour.setMaxValue(23); hour.setValue(7); minute.setMaxValue(59);
    NumberPicker.Formatter two = v -> String.format(Locale.US, "%02d", v);
    hour.setFormatter(two); minute.setFormatter(two);
    wheel.addView(hour, px(110), -1); wheel.addView(minute, px(110), -1);
    at(f, wheel, px(29), px(365), px(334), px(179));
    int[][] plus = {{45, 63, 10}, {115, 65, 30}, {188, 65, 60}, {260, 87, 480}};
    for (int[] a : plus) at(f, tap(() -> {
      Calendar c = Calendar.getInstance();
      c.add(Calendar.MINUTE, a[2]);
      hour.setValue(c.get(Calendar.HOUR_OF_DAY)); minute.setValue(c.get(Calendar.MINUTE));
    }), px(a[0]), px(556), px(a[1]), px(40));
    ArrayList<Integer> days = new ArrayList<>();
    String[] names = {"Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz"};
    int[] ids = {2, 3, 4, 5, 6, 7, 1};
    for (int i = 0; i < 7; i++) {
      int n = i;
      TextView d = label(names[i], 12, 0xFF7A1D4A, semi);
      d.setGravity(Gravity.CENTER);
      d.setBackground(pill(0xFFFFC6DE, 99, 0));
      d.setOnClickListener(z -> {
        boolean on = !days.remove(Integer.valueOf(ids[n]));
        if (on) days.add(ids[n]);
        d.setBackground(pill(on ? 0xFFEE5C9C : 0xFFFFC6DE, 99, 0));
        d.setTextColor(on ? Color.WHITE : 0xFF7A1D4A);
      });
      at(f, d, px(29 + i * 48.5f), px(607), px(43), px(43));
    }
    EditText note = new EditText(this);
    note.setHint("Not yaz 💕"); note.setSingleLine(true); note.setTextSize(0, 15 * u); note.setPadding(px(18), 0, px(18), 0);
    note.setBackground(pill(0xFFFFC6DE, 18, 0));
    at(f, note, px(29), px(663), px(334), px(52));
    String[] quick = {"Uyan bebeğim 💕", "İlacını iç 💊", "Beni ara 📞", "Okula geç kalma 🎒"};
    int[][] spot = {{32, 729, 130}, {169, 729, 92}, {268, 729, 92}, {125, 770, 142}};
    for (int i = 0; i < 4; i++) {
      String t = quick[i];
      at(f, tap(() -> note.setText(t)), px(spot[i][0]), px(spot[i][1]), px(spot[i][2]), px(36));
    }
    TextView mine = label(getSharedPreferences("mesaj", 0).getString("alarm", "Henüz alarm yok. Yukarıdan bir tane kur 🧸"),
        13, 0xFFB0507E, semi);
    mine.setGravity(Gravity.CENTER);
    mine.setBackground(pill(0xFFFFD0E3, 16, 0));
    at(f, mine, px(29), px(943), px(334), px(62));
    at(f, tap(() -> say("Sevgiline alarm için eşleşme gerekiyor")), px(200), px(250), px(175), px(48));
    at(f, tap(() -> {
      Intent i = new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, hour.getValue())
          .putExtra(AlarmClock.EXTRA_MINUTES, minute.getValue()).putExtra(AlarmClock.EXTRA_MESSAGE, note.getText().toString())
          .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
      if (!days.isEmpty()) i.putExtra(AlarmClock.EXTRA_DAYS, days);
      try {
        startActivity(i);
        String set = String.format(Locale.US, "⏰ %02d:%02d  %s", hour.getValue(), minute.getValue(), note.getText());
        getSharedPreferences("mesaj", 0).edit().putString("alarm", set).apply();
        mine.setText(set);
        say("Alarm kuruldu");
      } catch (Exception e) { say("Alarm kurulamadı"); }
    }), px(29), px(820), px(334), px(62));
    at(f, tap(this::close), px(166), px(1042), px(60), px(60));
  }

  class Bubble extends View {
    final TextPaint tp = new TextPaint(1);
    final Paint p = new Paint(1);
    final String text, time, quote, emoji;
    final boolean first;
    boolean isLast = true;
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
      p.setStyle(Paint.Style.FILL); p.setColor(MINE[tema]); c.drawPath(shape, p);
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
          c.drawText("Sen", 27 * u, y + 16 * u, p);
          TextPaint q = new TextPaint(tp);
          q.setTextSize(13.5f * u);
          String cut = TextUtils.ellipsize(quote.replace('\n', ' '), q, w - 51 * u, TextUtils.TruncateAt.END).toString();
          c.drawText(cut, 27 * u, y + 33 * u, q);
          y += 47 * u;
        }
        c.save(); c.translate(16 * u, y); layout.draw(c); c.restore();
      }
      float mid = layout != null ? h - 18 * u : h - 14 * u;
      p.setStyle(Paint.Style.FILL); p.setColor(0xD9FFFFFF); p.setTypeface(medium); p.setTextSize(11.5f * u);
      p.setTextAlign(Paint.Align.RIGHT);
      c.drawText(time, w - 37 * u, mid + 4 * u, p);
      p.setTextAlign(Paint.Align.LEFT);
      c.save(); c.translate(w - 34 * u, mid - 7 * u); c.scale(.86f * u, .86f * u);
      Path tick = new Path();
      tick.moveTo(2.5f, 8.5f); tick.rLineTo(3.5f, 3.5f); tick.rLineTo(7.5f, -8);
      tick.moveTo(8.5f, 8.5f); tick.rLineTo(3.5f, 3.5f); tick.rLineTo(7.5f, -8);
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f); p.setColor(0xFF4FD1FF);
      p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
      c.drawPath(tick, p); c.restore();
      p.setStrokeCap(Paint.Cap.BUTT);
      chip(c, w, h);
    }

    void chip(Canvas c, float w, float h) {
      if (!emoji.isEmpty()) {
        RectF chip = new RectF(w - 41 * u, h - 9.5f * u, w - 8 * u, h + 11.5f * u);
        p.setStyle(Paint.Style.FILL); p.setColor(0xFFFFE4F0); c.drawRoundRect(chip, 11 * u, 11 * u, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(u); p.setColor(0xFFF6A6C8); c.drawRoundRect(chip, 11 * u, 11 * u, p);
        p.setStyle(Paint.Style.FILL); p.setColor(Color.BLACK); p.setTextSize(13 * u); p.setTextAlign(Paint.Align.CENTER);
        c.drawText(emoji, chip.centerX(), chip.centerY() + 4.5f * u, p);
        p.setTextAlign(Paint.Align.LEFT);
      }
    }
  }
}
