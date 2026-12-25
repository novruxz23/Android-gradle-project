package com.fisilti.app2;

import android.app.Activity;
import android.content.*;
import android.content.ClipboardManager;
import android.graphics.drawable.GradientDrawable;
import android.view.inputmethod.InputMethodManager;
import java.io.*;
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
    medium = font(500); semi = font(600);
    Bitmap bg = BitmapFactory.decodeResource(getResources(), R.drawable.m_bg);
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
    col.addView(image(R.drawable.m_top), -1, px(59));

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
    ImageView skin = image(R.drawable.m_c1);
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
        skin.setImageResource(typing ? R.drawable.m_c2 : R.drawable.m_c1);
        button.setVisibility(typing ? View.VISIBLE : View.GONE);
        photoHit.setVisibility(typing ? View.GONE : View.VISIBLE);
        for (View i : icons) i.setVisibility(typing ? View.GONE : View.VISIBLE);
        input.getLayoutParams().width = px(typing ? 245 : 169);
        input.requestLayout();
      }
    });
    icon(20, "Kamera", this::camera);
    icon(237, "Sesli mesaj", this::record);
    icon(307, "Çıkartmalar", this::toggleStickers);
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
          bar(c, p, i * 3.8f * u, getHeight() / 2f, from + i < amps.size() ? amps.get(from + i) : 0, 0xFFEE5C9C);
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

  @Override protected void onStop() { finishRecord(false); stopPlay(); super.onStop(); }

  void camera() {
    Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
    if (Build.VERSION.SDK_INT >= 29) {
      shotUri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, new ContentValues());
      i.putExtra(MediaStore.EXTRA_OUTPUT, shotUri);
    }
    try { startActivityForResult(i, 3); }
    catch (ActivityNotFoundException e) { Toast.makeText(this, "Kamera yok", Toast.LENGTH_SHORT).show(); }
  }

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
      if (edit >= 0) { list.getJSONObject(edit).put("text", t); save(); cancel(); render(); return; }
      JSONObject m = new JSONObject().put("text", t).put("ts", System.currentTimeMillis());
      if (reply != null) m.put("reply", reply);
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
    col2.addView(label(title, 12, 0xFFEE5C9C, semi));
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
      chip.setBackground(pill(0xFFEE5C9C, 99, 0xA6FFFFFF));
      LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
      l.gravity = Gravity.CENTER_HORIZONTAL;
      l.topMargin = i > 0 ? px(14) : 0;
      feed.addView(chip, l);
    }
    Bubble v = new Bubble(this, m, newDay);
    GestureDetector g = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
      @Override public boolean onDown(MotionEvent e) { return true; }
      @Override public boolean onDoubleTap(MotionEvent e) { react(i, "💗"); return true; }
      @Override public boolean onSingleTapUp(MotionEvent e) {
        if (m.has("voice") && e.getX() < px(46)) play(m.optString("voice"));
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

  void close() { if (overlay != null) { root.removeView(overlay); overlay = null; blur(false); } }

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
    int top = Math.max(px(70), Math.min(a[1] - b[1], root.getHeight() - h - px(250)));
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

  void pick() {
    startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 1);
  }

  @Override protected void onActivityResult(int code, int result, Intent data) {
    if (result != RESULT_OK) return;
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

    int extra() { return emoji.isEmpty() ? 0 : px(14); }

    @Override protected void onMeasure(int ws, int hs) {
      if (msg.has("voice")) { setMeasuredDimension(px(259), px(68) + extra()); return; }
      if (sticker != null) { setMeasuredDimension(px(136), px(136) + extra()); return; }
      if (photo != null) {
        int w = px(240), h = Math.min(px(300), w * photo.getHeight() / photo.getWidth());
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
          layout.getHeight() + px(fits ? 21 : 38) + (quote.isEmpty() ? 0 : px(50)) + extra());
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
      p.setStyle(Paint.Style.FILL); p.setColor(0xFFF06BA5); c.drawPath(shape, p);
      c.save(); c.clipPath(shape); c.translate(0, u);
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(u); p.setColor(0xB3FFFFFF); c.drawPath(shape, p);
      c.restore();
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(u); p.setColor(0x99FFFFFF); c.drawPath(shape, p);
      p.setStyle(Paint.Style.FILL);
      if (msg.has("voice")) {
        p.setColor(0xFFFFE4F0); c.drawCircle(23 * u, 22 * u, 19 * u, p);
        p.setColor(0xFFF06BA5);
        if (msg.optString("voice").equals(playing)) {
          c.drawRect(17 * u, 15 * u, 21 * u, 29 * u, p); c.drawRect(25 * u, 15 * u, 29 * u, 29 * u, p);
        } else {
          Path tri = new Path();
          tri.moveTo(18 * u, 14 * u); tri.lineTo(31 * u, 22 * u); tri.lineTo(18 * u, 30 * u); tri.close();
          c.drawPath(tri, p);
        }
        String[] a = msg.optString("wave").split(",");
        for (int i = 0; i < a.length && i < 40; i++)
          bar(c, p, (50 + i * 4.3f) * u, 22 * u, a[i].isEmpty() ? 0 : Integer.parseInt(a[i]), 0xB3FFFFFF);
        p.setColor(Color.WHITE); p.setTypeface(medium); p.setTextSize(12 * u);
        c.drawText(length(msg.optLong("dur")), 230 * u, 26 * u, p);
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
      } else {
        float y = 10 * u;
        if (!quote.isEmpty()) {
          p.setColor(0x2EFFFFFF);
          c.drawRoundRect(new RectF(15 * u, y, w - 15 * u, y + 44 * u), 10 * u, 10 * u, p);
          p.setColor(Color.WHITE); p.setTypeface(semi); p.setTextSize(12 * u);
          c.drawText("Sen", 25 * u, y + 17 * u, p);
          TextPaint q = new TextPaint(tp);
          q.setTextSize(13.5f * u); q.setColor(0xE6FFFFFF);
          String cut = TextUtils.ellipsize(quote.replace('\n', ' '), q, w - 50 * u, TextUtils.TruncateAt.END).toString();
          c.drawText(cut, 25 * u, y + 35 * u, q);
          y += 50 * u;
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
        RectF chip = new RectF(w - 41 * u, h - 8 * u, w - 9 * u, h + 12 * u);
        p.setStyle(Paint.Style.FILL); p.setColor(0xFFFFE4F0); c.drawRoundRect(chip, 10 * u, 10 * u, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(u); p.setColor(0xFFF6A6C8); c.drawRoundRect(chip, 10 * u, 10 * u, p);
        p.setStyle(Paint.Style.FILL); p.setColor(Color.BLACK); p.setTextSize(13 * u);
        c.drawText(emoji, w - 33 * u, h + 7 * u, p);
      }
    }
  }
}
