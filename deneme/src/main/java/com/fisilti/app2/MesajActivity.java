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
  Gezinti hover;
  static Uri shotUri;
  Kayit kayit;
  KayitKutusu kutu;
  MediaPlayer player;
  float speed = 1;
  String recPath, playing;
  long ms;
  final ArrayList<Integer> amps = new ArrayList<>();
  final Handler handler = new Handler(Looper.getMainLooper());

  int px(float v) { return Math.round(v * u); }

  Typeface font(int w) {
    if (Build.VERSION.SDK_INT >= 26)
      return new Typeface.Builder(getAssets(), "font/dm.ttf").setFontVariationSettings("'wght' " + w + ", 'opsz' 16").build();
    return Typeface.createFromAsset(getAssets(), "font/dm.ttf");
  }

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    Hata.sonKapanis(this); // önceki çökmenin raporu varsa gösterilir
    ui = new Ui(this);
    panels = new Paneller(this);
    u = ui.u;
    tema = getSharedPreferences("mesaj", 0).getInt("tema", 0);
    loadThemes();
    if (tema >= ID.length) tema = 0;
    medium = ui.medium; semi = ui.semi;
    Bitmap bg = Resim.get(getResources(), res("m_bg"), 1);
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
    View band = new View(this);
    band.setBackground(new Cubuk(Cubuk.UST, MINE[tema], SURF[tema]));
    head.addView(band, -1, -1);
    at(head, tap(() -> calling(false)), px(259), px(12), px(40), px(40));
    at(head, tap(() -> calling(true)), px(304), px(12), px(40), px(40));
    at(head, tap(this::more), px(347), px(12), px(40), px(40));
    pfp = new ImageView(this);
    ring = new Cerceve(this);
    at(head, pfp, px(15), px(10), px(40), px(40));
    at(head, ring, px(35) - Cerceve.side(px(40)) / 2, px(30) - Cerceve.side(px(40)) / 2, Cerceve.side(px(40)), Cerceve.side(px(40)));
    head.setClipChildren(false);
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
    at(head, tap(() -> panels.nickname()), px(62), px(8), px(180), px(46));
    col.addView(head, -1, px(59));

    scroll = new ScrollView(this);
    scroll.setVerticalScrollBarEnabled(false);
    feed = new LinearLayout(this);
    if (Build.VERSION.SDK_INT >= 31) new Bulanik(scroll, u);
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
    View skin = new View(this);
    skin.setBackground(new Cubuk(Cubuk.YAZARKEN, MINE[tema], SURF[tema]));
    bar.addView(skin, -1, -1);
    View marks = new View(this);
    marks.setBackground(new Cubuk(Cubuk.ALT, MINE[tema], SURF[tema]));
    bar.addView(marks, -1, -1);
    input = new EditText(this);
    input.setBackground(null);
    input.setPadding(0, 0, 0, 0);
    input.setSingleLine(true);
    input.setTypeface(font(400));
    input.setTextSize(0, 16 * u);
    input.setTextColor(Color.WHITE);
    input.setHint("Mesaj yazın...");
    input.setHintTextColor(0xC7FFFFFF);
    input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2000)});
    input.setImeOptions(4);
    input.setOnEditorActionListener((v, a, e) -> { send(); return true; });
    place(bar, input, 72, 20, 169, 33);
    Dugmecik button = new Dugmecik(this, true);
    button.setOnClickListener(v -> { button.fly(); send(); });
    place(bar, button, 319, 12, 62, 52);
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
        if (typing) { // eski simgeler anında kalkar
          button.show(true);
          marks.animate().cancel();
          marks.setVisibility(View.INVISIBLE);
          photoHit.setVisibility(View.GONE);
          for (View i : icons) { i.animate().cancel(); i.setVisibility(View.GONE); }
        } else button.show(false, () -> { // gönder düğmesi gittikten SONRA geri gelirler
          marks.setAlpha(0);
          marks.setVisibility(View.VISIBLE);
          marks.animate().alpha(1).setDuration(200).start();
          photoHit.setVisibility(View.VISIBLE);
          for (View i : icons) {
            i.setVisibility(View.VISIBLE);
            if (i instanceof Arti) { i.setScaleX(0); i.setScaleY(0); i.animate().scaleX(1).scaleY(1).setDuration(240).start(); }
          }
        });
        input.getLayoutParams().width = px(typing ? 245 : 169);
        input.requestLayout();
      }
    });
    Dugmecik gift = new Dugmecik(this, false);
    gift.setOnClickListener(v -> gifts());
    place(bar, gift, 8, 9, 58, 58);
    input.addTextChangedListener(new TextWatcher() {
      public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
      public void onTextChanged(CharSequence s, int a, int c, int d) {}
      public void afterTextChanged(Editable s) { gift.show(!s.toString().trim().isEmpty()); }
    });
    icon(20, "Kamera", this::camera);
    icon(237, "Sesli mesaj", this::record);
    icon(307, "Çıkartmalar", this::toggleStickers);
    Arti more = new Arti(this, u, this::plus, () -> say("Konum ve dosya için artıya 3 saniye basılı tut"));
    place(bar, more, 336, 13, 48, 48);
    icons.add(more);
    more.drag = e -> panels.plusTouch(e);
    hover = new Gezinti(this);
    hover.setElevation(px(40));
    hover.setOutlineProvider(null);
    root.post(() -> root.addView(hover, -1, -1));
    stickers = new FrameLayout(this);
    stickers.setVisibility(View.GONE);
    LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(px(360), px(176));
    sl.leftMargin = px(16);
    col.addView(stickers, sl);
    col.addView(bar, -1, px(72));
    recBar = new FrameLayout(this);
    recBar.setVisibility(View.GONE);
    kutu = new KayitKutusu(this);
    recBar.addView(kutu, -1, -1);
    col.addView(recBar, -1, px(80));
    // mesajlar alt kenara bağlı kalsın: klavye açılıp kapanırken liste de çubukla birlikte kayar
    scroll.addOnLayoutChangeListener((v, l, t, r, b2, ol, ot, or, ob) -> {
      int shrunk = (ob - ot) - (b2 - t);
      if (ob > ot && shrunk != 0) scroll.scrollBy(0, shrunk);
    });
    if (Build.VERSION.SDK_INT >= 30) softKeyboard(bg.getPixel(bg.getWidth() / 2, bg.getHeight() - 1));
    else setContentView(root);
    sync = Senkron.get(this);
    arama = new Arama(this);
    try { list = new JSONArray(getSharedPreferences("mesaj", 0).getString("list", "[]")); }
    catch (JSONException e) { list = new JSONArray(); }
    demo = getSharedPreferences("mesaj", 0).getBoolean("demo", false);
    render();
    sync.dinleyen.add(listener);
    root.addOnLayoutChangeListener((v, l, t, r, b2, a, b3, c, d) -> tall = Math.max(tall, b2 - t));
    View fab = new View(this) {
      private final Paint ring = new Paint(1);
      private final Path note = Ui.svg("M12 3v10.55A4 4 0 1 0 14 17V7h4V3h-6z");
      private Shader fill;
      @Override protected void onDraw(Canvas c) {
        boolean on = Muzik.get(getContext()).playing();
        long now = android.os.SystemClock.uptimeMillis();
        float r = getWidth() / 2f, disc = r * .72f;
        float up = (float) Math.sin(now % 3600 / 3600f * 6.2832f) * 2.5f * u; // süzülür
        c.save();
        c.translate(0, up);
        if (on) {
          float t = now % 2000 / 2000f;
          ring.setStyle(Paint.Style.STROKE); ring.setStrokeWidth(2 * u); ring.setColor(ui.accent);
          for (int i = 0; i < 2; i++) {
            float q = (t + i * .5f) % 1;
            ring.setAlpha((int) (180 * (1 - q)));
            c.drawCircle(r, r, disc + (r - disc) * q, ring);
          }
        }
        if (fill == null) fill = new LinearGradient(r - disc, r - disc, r + disc, r + disc, ui.accent, ui.mine, Shader.TileMode.CLAMP);
        ring.setStyle(Paint.Style.FILL);
        ring.setColor(Color.BLACK);
        ring.setShadowLayer(8 * u, 0, 4 * u, 0x40000000);
        ring.setShader(fill);
        c.drawCircle(r, r, disc, ring);
        ring.setShader(null);
        ring.clearShadowLayer();
        ring.setColor(Color.WHITE);
        float beat = on ? 1 + .18f * (float) Math.max(0, Math.sin(now % 1000 / 1000f * 6.2832f)) : 1;
        c.translate(r, r);
        c.rotate((beat - 1) * 44);
        c.scale(19 * u / 24 * beat, 19 * u / 24 * beat);
        c.translate(-12, -12);
        c.drawPath(note, ring);
        c.restore();
        postInvalidateDelayed(on ? 33 : 66);
      }
    };
    fab.setOnClickListener(z -> music());
    Muzik.get(this).sync = sync;
    Muzik.get(this).fab = fab::invalidate;
    fab.setContentDescription("Müzik");
    Ui.press(fab);
    root.addView(fab, new FrameLayout.LayoutParams(px(54), px(54)));
    fab.setVisibility(View.INVISIBLE);
    // yanıt çubuğu, çıkartmalar ya da klavye açılınca düğme onların üstüne çıkar
    root.getViewTreeObserver().addOnPreDrawListener(() -> {
      int W = root.getWidth(), H = getResources().getDisplayMetrics().heightPixels;
      if (W == 0 || scroll.getHeight() == 0) return true;
      float k = Math.max(W / 392f, H / 800f);
      int[] s = new int[2], o = new int[2];
      scroll.getLocationInWindow(s);
      root.getLocationInWindow(o);
      float x = 357 * k - (392 * k - W) / 2 - fab.getWidth() / 2f;
      float y = Math.min(692 * k - (800 * k - H) / 2 - fab.getHeight() / 2f, s[1] - o[1] + scroll.getHeight() - fab.getHeight());
      if (fab.getX() != x) fab.setX(x);
      if (fab.getY() != y) fab.setY(y);
      int see = recBar.getVisibility() == View.VISIBLE ? View.INVISIBLE : View.VISIBLE;
      if (fab.getVisibility() != see) fab.setVisibility(see);
      return true;
    });
    applyBackground();
    header();
    pair();
    incoming();
    if (Temalar.reopen >= 0) root.post(() -> new Temalar(this).open(true));
    fromCall(getIntent());
    coverOldLook();
    root.postDelayed(this::welcome, 1500);
    new Thread(() -> { // gece temalarının küçük resimleri tema ekranı açılmadan hazırlansın
      for (String id : ID) if (id.matches("w\\d+")) Resim.get(getResources(), getResources().getIdentifier("m_bg_" + id, "drawable", getPackageName()), 4);
    }).start();
  }

  boolean welcoming;

  /** İlk girişte: önce ad, sonra fotoğraf. */
  private void welcome() {
    if (isFinishing() || overlay != null || arama.active() || pairing != null && pairing.active()) return;
    SharedPreferences sp = getSharedPreferences("mesaj", 0);
    if (!sp.getString("name", "").trim().isEmpty() || sp.getBoolean("welcomed", false)) return;
    panels.welcome();
  }

  /**
   * Instagram'daki gibi akıcı klavye (Android 11+): sistem her karede klavyenin yüksekliğini bildirir,
   * ekran tek seferde zıplamak yerine klavyeyle birlikte kayar.
   */
  @android.annotation.TargetApi(30)
  private void softKeyboard(int behind) {
    FrameLayout shell = new FrameLayout(this);
    shell.setBackgroundColor(behind);
    shell.addView(root, -1, -1);
    getWindow().setDecorFitsSystemWindows(false);
    final boolean[] moving = {false};
    shell.setOnApplyWindowInsetsListener((v, insets) -> {
      if (!moving[0]) fit(shell, insets);
      return android.view.WindowInsets.CONSUMED;
    });
    shell.setWindowInsetsAnimationCallback(new android.view.WindowInsetsAnimation.Callback(
        android.view.WindowInsetsAnimation.Callback.DISPATCH_MODE_STOP) {
      @Override public void onPrepare(android.view.WindowInsetsAnimation animation) {
        if ((animation.getTypeMask() & android.view.WindowInsets.Type.ime()) != 0) moving[0] = true;
      }
      @Override public android.view.WindowInsets onProgress(android.view.WindowInsets insets,
          java.util.List<android.view.WindowInsetsAnimation> running) {
        fit(shell, insets);
        return insets;
      }
      @Override public void onEnd(android.view.WindowInsetsAnimation animation) {
        if ((animation.getTypeMask() & android.view.WindowInsets.Type.ime()) == 0) return;
        moving[0] = false;
        shell.requestApplyInsets();
      }
    });
    setContentView(shell);
  }

  /** Durum çubuğu, gezinme çubuğu ve klavye kadar boşluk. */
  @android.annotation.TargetApi(30)
  private void fit(View shell, android.view.WindowInsets insets) {
    android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout());
    int keyboard = insets.getInsets(android.view.WindowInsets.Type.ime()).bottom;
    shell.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, keyboard));
  }

  private final Senkron.Dinle listener = new Senkron.Dinle() {
    @Override public void degisti() { incoming(); if (gallery != null) gallery.refresh(); }
    @Override public void durum() { header(); jamIn(); }
    @Override public void sinyal(String path, JSONObject d) {
      if (arama.active() || Bildirim.visible) arama.onSignal(path, d);
    }
    @Override public void ozel(String path, JSONObject d) {
      if (path.startsWith("receipts/") || path.startsWith("messages/")) ticks();
      else if (path.startsWith("profiles/")) header();
      else if (path.equals("room/skin")) syncSkin();
      else if (path.startsWith("room/boom_")) handler.postDelayed(() -> playBoom(), 350); // tepki rozeti önce gelsin
      else if (path.equals("room/bgphoto")) applyBackground();
      else if (path.startsWith("gal/")) { if (gallery != null) gallery.refresh(); }
      else if (path.startsWith("alarmack/") && Alarm.yenile != null) Alarm.yenile.run();
    }
  };

  void ticks() {
    for (int i = 0; i < feed.getChildCount(); i++) feed.getChildAt(i).invalidate();
  }

  String peerName() {
    String nick = getSharedPreferences("mesaj", 0).getString("nick", "");
    if (!nick.isEmpty()) return nick;
    return realName();
  }

  String realName() {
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
      ring.set(frame);
    }
    pickedForMe(p);
  }

  /** Sevgilim benim için çerçeve seçtiyse uygula. */
  private void pickedForMe(JSONObject p) {
    JSONObject pick = p == null ? null : p.optJSONObject("forPeer");
    if (pick == null) return;
    SharedPreferences sp = getSharedPreferences("mesaj", 0);
    long ts = pick.optLong("ts");
    if (ts == sp.getLong("peerPickTs", 0)) return;
    int f = Math.max(0, Math.min(Cerceve.NAMES.length - 1, pick.optInt("f")));
    sp.edit().putLong("peerPickTs", ts).putInt("frame", f).apply();
    publishProfile();
    say(f == 0 ? "Sevgilin çerçeveni kaldırdı" : "Sevgilin sana " + Cerceve.NAMES[f] + " çerçevesini seçti 💝");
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
    if (sp.getInt("tema", 0) != tema && !arama.active()) restyle();
  }

  private static Bitmap lastLook;
  private static int lookX, lookY;

  /** Tema değişimi: eski görünümün resmi üstte kalır, yeni ekran hazır olunca yumuşakça kaybolur. */
  void restyle() {
    lastLook = null;
    if (root.getWidth() > 0 && root.getHeight() > 0) try {
      Bitmap shot = Bitmap.createBitmap(root.getWidth() / 2, root.getHeight() / 2, Bitmap.Config.RGB_565);
      Canvas c = new Canvas(shot);
      c.scale(.5f, .5f);
      root.draw(c);
      int[] at = new int[2];
      root.getLocationInWindow(at);
      lastLook = shot; lookX = at[0]; lookY = at[1];
    } catch (RuntimeException | OutOfMemoryError e) { }
    recreate();
    overridePendingTransition(0, 0);
  }

  private void coverOldLook() {
    if (lastLook == null) return;
    ImageView old = new ImageView(this);
    old.setImageBitmap(lastLook);
    old.setScaleType(ImageView.ScaleType.FIT_XY);
    old.setElevation(px(200));
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(lastLook.getWidth() * 2, lastLook.getHeight() * 2);
    l.leftMargin = lookX; l.topMargin = lookY;
    lastLook = null;
    ViewGroup decor = (ViewGroup) getWindow().getDecorView();
    decor.addView(old, l);
    old.postDelayed(() -> old.animate().alpha(0).setDuration(360).withEndAction(() -> decor.removeView(old)).start(), 220);
  }

  void applyBackground() {
    File f = new File(getFilesDir(), "arka.jpg");
    Bitmap b = f.exists() ? small(f.getPath(), getResources().getDisplayMetrics().widthPixels) : null;
    if (b == null) {
      back.setImageBitmap(Resim.get(getResources(), res("m_bg"), 1));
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
      JSONObject me = new JSONObject().put("name", sp.getString("name", "")).put("photo", "")
          .put("frame", sp.getInt("frame", 0)).put("ts", System.currentTimeMillis());
      if (sp.contains("giftTs")) me.put("forPeer", new JSONObject().put("f", sp.getInt("giftFrame", 0)).put("ts", sp.getLong("giftTs", 0)));
      sync.write("profiles/" + sync.id, me);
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
      try { enterPictureInPictureMode(new android.app.PictureInPictureParams.Builder().setAspectRatio(arama.pipRatio()).build()); }
      catch (Exception e) { }
  }

  private android.util.Rational shape;

  /** Küçük pencere açıkken içerik değişirse oranı da değişir. */
  void pipShape(android.util.Rational r) {
    if (Build.VERSION.SDK_INT < 26 || r.equals(shape)) return;
    shape = r;
    try { setPictureInPictureParams(new android.app.PictureInPictureParams.Builder().setAspectRatio(r).build()); }
    catch (Exception e) { }
  }

  @Override public void onPictureInPictureModeChanged(boolean on, Configuration c) {
    super.onPictureInPictureModeChanged(on, c);
    shape = null;
    arama.pip(on);
  }

  @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
    super.onRequestPermissionsResult(code, p, r);
    boolean any = false;
    for (int x : r) any |= x == PackageManager.PERMISSION_GRANTED;
    if (code == 2 && r.length > 0) { if (any) pick(); else Secici.system(this); }
    if (code == 3 && any) camera();
    if (code == 8 && gallery != null && overlay != null && overlay == gallery.view) gallery.allowed(any);
    if (code == 4 && any) location(liveAsked);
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

  static String length(long t) { return String.format(Locale.US, "%d:%02d", t / 60000, t / 1000 % 60); }

  final Runnable tick = new Runnable() {
    public void run() {
      if (kayit == null) return;
      if (!kayit.paused()) {
        ms = kayit.millis();
        amps.add((int) (kayit.level() * 99));
        kutu.sampleAt = android.os.SystemClock.uptimeMillis();
      }
      handler.postDelayed(this, 70);
    }
  };

  void record() {
    Muzik.get(this).hush();
    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
      requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
      return;
    }
    if (kayit != null) return;
    stickers.setVisibility(View.GONE);
    stopPlay();
    recPath = new File(getFilesDir(), System.currentTimeMillis() + ".m4a").getPath();
    Kayit next = new Kayit(new File(recPath));
    if (!next.start()) { say("Mikrofon açılamadı"); return; }
    kayit = next;
    ms = 0; amps.clear();
    bar.setVisibility(View.GONE); recBar.setVisibility(View.VISIBLE);
    kutu.invalidate();
    handler.post(tick);
  }

  void finishRecord(boolean keep) {
    if (kayit == null) return;
    handler.removeCallbacks(tick);
    ms = kayit.millis();
    boolean ok = kayit.stop();
    kayit = null;
    if (!ok && keep) { say("Ses kaydedilemedi"); keep = false; }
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

  /** Aynı sese tekrar dokunmak duraklatır / sürdürür; from 0..1 ise o noktadan çalar. */
  void play(String path, float from) {
    if (path.equals(playing) && player != null) {
      try {
        if (from >= 0) { player.seekTo((int) (from * player.getDuration())); if (!player.isPlaying()) resume(); }
        else if (player.isPlaying()) player.pause();
        else resume();
      } catch (IllegalStateException e) { stopPlay(); }
      redraw();
      return;
    }
    stopPlay();
    try {
      player = new MediaPlayer();
      player.setDataSource(path);
      player.prepare();
      player.setOnCompletionListener(m -> stopPlay());
      if (from > 0) player.seekTo((int) (from * player.getDuration()));
      playing = path;
      resume();
    } catch (IOException | IllegalStateException e) { stopPlay(); }
  }

  private void resume() {
    Muzik.get(this).hush();
    player.start();
    applySpeed();
  }

  private void applySpeed() {
    try { player.setPlaybackParams(player.getPlaybackParams().setSpeed(speed)); }
    catch (IllegalStateException | IllegalArgumentException e) { }
  }

  void nextSpeed() {
    speed = speed == 1 ? 1.5f : speed == 1.5f ? 2 : 1;
    if (player != null && player.isPlaying()) applySpeed();
    redraw();
  }

  private void redraw() { for (int i = 0; i < feed.getChildCount(); i++) feed.getChildAt(i).invalidate(); }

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
    shotReply = null;
    if (stickers.getVisibility() == View.VISIBLE) { stickers.setVisibility(View.GONE); return; }
    stickers.removeAllViews();
    LinearLayout card = card("Çıkartmalar");
    LinearLayout row = new LinearLayout(this);
    row.setPadding(px(8), 0, px(8), 0);
    TextView add = ui.center("＋\nÇıkartma yap", 12, ui.accent, ui.black);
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
      v.setOnLongClickListener(z -> {
        new AlertDialog.Builder(this).setMessage("Bu çıkartma silinsin mi?").setNegativeButton("Vazgeç", null)
            .setPositiveButton("Sil", (d2, w2) -> { f.delete(); showStickers(); }).show();
        return true;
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

  void showStickers() {
    stickers.setVisibility(View.GONE);
    toggleStickers();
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
        String path = "messages/" + key, react = mineOf(m);
        JSONObject old = sync.docs.optJSONObject(path);
        JSONObject d = old == null ? new JSONObject().put("uid", sync.id).put("ts", m.getLong("ts")).put("text", m.optString("text"))
            .put("reactions", new JSONObject()) : new JSONObject(old.toString());
        if (old == null && m.has("reply")) {
          JSONObject q = new JSONObject().put("t", m.getString("reply"));
          if (m.has("rts")) q.put("ts", m.getLong("rts"));
          d.put("reply", q);
        }
        if (old == null && m.has("gift")) d.put("gift", m.getInt("gift") + 1); // WebView'de 1'den başlar
        if (old == null && m.has("call")) d.put("call", m.getJSONObject("call"));
        if (old == null && m.optBoolean("ayna")) d.put("ayna", true);
        if (old == null && m.has("album")) d.put("album", m.getString("album"));
        boolean changed = old == null;
        if (old != null && !m.optBoolean("gelen") && !m.has("file") && !m.has("call") && !m.optString("text").equals(old.optString("text"))) {
          d.put("text", m.optString("text")).put("edited", System.currentTimeMillis());
          changed = true;
        }
        JSONObject r = d.optJSONObject("reactions");
        if (r == null) d.put("reactions", r = new JSONObject());
        String mine = r.optString(sync.id).equals("false") ? "" : r.optString(sync.id);
        if (!react.equals(mine)) {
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

  /** ses~saniye~32 harflik dalga.m4a */
  static String voiceName(long ms, String wave) {
    String[] a = wave.split(",");
    if (a.length < 40) return "ses.m4a";
    StringBuilder s = new StringBuilder("ses~").append(Math.round(ms / 1000f)).append('~');
    for (int i = 0; i < 32; i++) {
      String n = a[i * 40 / 32];
      s.append(Character.forDigit(n.isEmpty() ? 0 : Math.min(35, Integer.parseInt(n) * 35 / 99), 36));
    }
    return s.append(".m4a").toString();
  }

  static String waveFrom(String name) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("^ses~\\d+~([0-9a-z]{32})").matcher(name);
    if (!m.find()) return TextUtils.join(",", Collections.nCopies(40, "30"));
    StringBuilder w = new StringBuilder();
    for (int i = 0; i < 40; i++) w.append(Character.digit(m.group(1).charAt(i * 32 / 40), 36) * 99 / 35).append(',');
    return w.toString();
  }

  /** Fotoğraf, çıkartma ve ses, WebView'li uygulamanın biçimiyle gider. */
  void attach(String path, JSONObject d, JSONObject m) throws JSONException {
    if (m.has("lat")) {
      d.put("loc", new JSONObject().put("lat", m.getDouble("lat")).put("lon", m.getDouble("lon")).put("acc", m.optInt("acc")));
      if (m.has("live")) d.put("live", m.getLong("live"));
      return;
    }
    if (m.has("voice")) {
      d.put("file", new JSONObject().put("name", voiceName(m.optLong("dur"), m.optString("wave"))).put("type", "audio/mp4").put("size", new File(m.getString("voice")).length()));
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
        if (d.optBoolean("ayna")) {
          m.put("ayna", true);
          Bitmap b = BitmapFactory.decodeFile(thumb);
          if (b != null) try (FileOutputStream out = new FileOutputStream(thumb)) { flip(b).compress(Bitmap.CompressFormat.JPEG, 80, out); }
          catch (IOException e) { }
        }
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
      m.put("voice", file).put("dur", length).put("wave", waveFrom(d.getJSONObject("file").optString("name")));
    } else return false;
    return true;
  }

  String poster(String video) {
    File out = new File(video + ".jpg");
    if (out.exists()) return out.getPath();
    try {
      MediaMetadataRetriever r = new MediaMetadataRetriever();
      r.setDataSource(video);
      Bitmap b = r.getFrameAtTime(500_000);
      if (b == null) b = r.getFrameAtTime(0);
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
      Mini.middle(this, Mini.SAVE);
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
      Set<JSONObject> touched = Collections.newSetFromMap(new IdentityHashMap<>());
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
        if (d.has("album")) m.put("album", d.optString("album"));
        if (d.has("edited")) m.put("edited", d.optLong("edited"));
        JSONObject loc = d.optJSONObject("loc");
        if (loc != null && loc.has("lat")) {
          m.put("lat", loc.optDouble("lat")).put("lon", loc.optDouble("lon")).put("acc", loc.optInt("acc"));
          if (d.has("live")) m.put("live", d.optLong("live")).put("at", d.optLong("at", d.optLong("ts")));
          media = true;
        }
        m.put("text", m.has("file") ? "📄 " + m.optString("name") : media ? "" : body(d));
        JSONObject q = d.optJSONObject("reply"), r = d.optJSONObject("reactions");
        if (q != null) m.put("reply", q.optString("t"));
        if (q != null && q.optLong("ts") > 0) m.put("rts", q.optLong("ts"));
        m.remove("react"); m.remove("peerReact"); m.remove("peer");
        if (r != null) {
          String mine = r.optString(sync.id), other = "";
          for (Iterator<String> k = r.keys(); k.hasNext(); ) {
            String who = k.next();
            if (!who.equals(sync.id) && !r.optString(who).equals("false")) other = r.optString(who);
          }
          if (!mine.isEmpty() && !mine.equals("false")) m.put("react", mine);
          if (!other.isEmpty()) m.put("peer", other);
        }
        if (i == null) fresh.add(m);
        else if (!same(before, m, false)) {
          if (same(before, m, true)) touched.add(m); else dirty = true;
        }
      }
      if (fresh.isEmpty() && dead.isEmpty() && !dirty) {
        if (touched.isEmpty()) return;
        getSharedPreferences("mesaj", 0).edit().putString("list", list.toString()).apply();
        for (int k = 0; k < feed.getChildCount(); k++) {
          View child = feed.getChildAt(k);
          if (child instanceof Bubble && touched.contains(((Bubble) child).msg)) ((Bubble) child).reacted();
        }
        return;
      }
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

  /** JSON metninin anahtar sırası değişebilir: değerleri karşılaştır. */
  private static boolean same(String before, JSONObject now, boolean ignoreReactions) throws JSONException {
    JSONObject old = new JSONObject(before);
    Set<String> keys = new HashSet<>();
    for (Iterator<String> i = old.keys(); i.hasNext(); ) keys.add(i.next());
    for (Iterator<String> i = now.keys(); i.hasNext(); ) keys.add(i.next());
    if (ignoreReactions) { keys.remove("react"); keys.remove("peer"); keys.remove("peerReact"); }
    for (String k : keys) if (!String.valueOf(old.opt(k)).equals(String.valueOf(now.opt(k)))) return false;
    return true;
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
    // tema değişince ekran yeniden kurulur; "Demo" ya da "Sonra" diyene kodu tekrar sorma (menüde "Eşleş" var)
    if (sp.getBoolean("eslesmeSonra", false) || sp.getBoolean("demo", false) || pairAsked) return;
    openPairing();
  }

  static boolean pairAsked;

  void openPairing() {
    pairAsked = true;
    close();
    pairing = new Eslesme(this);
    pairing.open();
  }

  void paired(String room) {
    root.postDelayed(this::welcome, 2500);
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
    handler.postDelayed(this::playBoom, 900);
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
      if (edit >= 0) { list.getJSONObject(edit).put("text", t).put("edited", System.currentTimeMillis()); save(); input.setText(""); cancel(); render(); Mini.send(this, Mini.EDIT); return; }
      JSONObject m = new JSONObject().put("text", t).put("ts", System.currentTimeMillis());
      if (reply != null) m.put("reply", reply);
      if (reply != null && replyTs > 0) m.put("rts", replyTs);
      input.setText("");
      cancel();
      push(m);
    } catch (JSONException e) { }
  }

  void push(JSONObject m) {
    if (demo) try { m.put("demo", true); } catch (JSONException e) { }
    if (m.has("voice") || m.has("img") || m.has("lat") || m.has("file") || m.has("gift") || m.has("stk"))
      Mini.send(this, m.has("voice") ? Mini.VOICE : m.has("img") ? Mini.PHOTO : m.has("lat") ? Mini.PIN : m.has("file") ? Mini.FILE
        : m.has("gift") ? Mini.GIFT : Mini.SPARKLE);
    try {
      if (batchAlbum != null && m.has("img") && !m.has("vid")) m.put("album", batchAlbum);
      if (shotReply != null && (m.has("img") || m.has("stk"))) {
        m.put("reply", shotReply);
        if (shotTs > 0) m.put("rts", shotTs);
        shotReply = null;
      }
    } catch (JSONException e) { }
    if (m.has("voice") && new File(m.optString("voice")).length() > 700_000) say("Ses çok uzun, karşıya gönderilmedi");
    else if (m.has("vid") && new File(m.optString("vid")).length() > 50_000_000) say("Video çok büyük, karşıya gönderilmedi");
    else
      try { m.put("id", "d" + Long.toString(System.currentTimeMillis(), 36) + UUID.randomUUID().toString().substring(0, 6)); }
      catch (JSONException e) { }
    list.put(m); save();
    add(list.length() - 1, true);
    down();
  }

  void render() {
    feed.removeAllViews(); lastDay = ""; last = null;
    for (int i = 0; i < list.length(); i++) {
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

  /** Yanıtlanan fotoğraf, video ya da çıkartmanın dosyası. */
  String replyShot(long ts) {
    if (ts <= 0) return null;
    for (int i = list.length() - 1; i >= 0; i--) {
      JSONObject m = list.optJSONObject(i);
      if (m.optLong("ts") != ts) continue;
      String path = m.has("img") ? m.optString("img") : m.has("stk") ? m.optString("stk") : "";
      if (!path.isEmpty() && new File(path).exists()) return path;
    }
    return null;
  }

  private boolean quiet;

  /** i. mesajı yanıtla. buzzed: titreşim zaten verildi. */
  void replyTo(int i, boolean buzzed) {
    JSONObject m = list.optJSONObject(i);
    if (m == null) return;
    String preview = m.has("img") ? "Fotoğraf" : m.has("voice") ? "Sesli mesaj" : m.has("stk") ? "Çıkartma" : m.has("lat") ? "📍 Konum"
        : m.has("gift") ? "🎁 Hediye" : m.optString("text");
    cancel();
    reply = preview;
    if (m.has("img") || m.has("stk")) replyTs = m.optLong("ts");
    quiet = buzzed;
    quoteBar(m.optBoolean("gelen") ? peerName() : "Sen", preview);
    quiet = false;
    input.requestFocus();
    input.post(() -> ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(input, 0));
  }

  /** Yanıtlarken kısacık titreşim. */
  void buzz() {
    android.os.Vibrator v = (android.os.Vibrator) getSystemService(VIBRATOR_SERVICE);
    if (v == null) return;
    if (Build.VERSION.SDK_INT >= 26) v.vibrate(android.os.VibrationEffect.createOneShot(28, android.os.VibrationEffect.DEFAULT_AMPLITUDE));
    else v.vibrate(28);
  }

  void quoteBar(String title, String body) {
    if (!quiet && !"Düzenle".equals(title)) buzz();
    rbar.removeAllViews();
    LinearLayout col2 = new LinearLayout(this);
    col2.setOrientation(LinearLayout.VERTICAL);
    col2.addView(label(title, 12, ui.accent, semi));
    TextView b = label(body, 13.5f, ui.fg, medium);
    b.setSingleLine(true); b.setEllipsize(TextUtils.TruncateAt.END);
    col2.addView(b);
    String shot = replyShot(replyTs);
    if (shot != null) {
      ImageView thumb = new ImageView(this);
      thumb.setImageBitmap(small(shot, px(44)));
      thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
      thumb.setBackground(pill(0, 10, 0));
      thumb.setClipToOutline(true);
      LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(px(44), px(44));
      tl.rightMargin = px(10);
      rbar.addView(thumb, tl);
    }
    rbar.addView(col2, new LinearLayout.LayoutParams(0, -2, 1));
    TextView x = label("×", 20, ui.accent, medium);
    x.setPadding(px(12), 0, px(6), 0);
    x.setOnClickListener(v -> { if (edit >= 0) input.setText(""); cancel(); });
    rbar.addView(x);
    rbar.setVisibility(View.VISIBLE);
    input.requestFocus();
    ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(input, 0);
  }

  void cancel() { reply = null; replyTs = 0; edit = -1; rbar.setVisibility(View.GONE); }

  String batchAlbum, shotReply;
  long replyTs, shotTs;
  private boolean hidden;

  /** Birlikte gönderilen fotoğraflar (2 ve üstü) tek albüm olur: {ilk sıra, adet} ya da null. */
  int[] albumRun(int i) {
    String key = list.optJSONObject(i).optString("album");
    if (key.isEmpty()) return null;
    int from = i, to = i;
    while (from > 0 && inAlbum(from - 1, key)) from--;
    while (to + 1 < list.length() && inAlbum(to + 1, key)) to++;
    return to - from + 1 >= 2 && inAlbum(i, key) ? new int[]{from, to - from + 1} : null;
  }

  private boolean inAlbum(int i, String key) {
    JSONObject m = list.optJSONObject(i);
    return m.has("img") && !m.has("vid") && key.equals(m.optString("album"));
  }

  /** Seçilenleri gönderir: fotoğraflar önce (albüm olsun diye), videolar sonra. */
  void sendAll(List<Uri> picked, List<Boolean> videos) {
    int photos = 0;
    for (boolean v : videos) if (!v) photos++;
    batchAlbum = photos >= 2 ? "a" + Long.toString(System.currentTimeMillis(), 36) : null;
    for (int i = 0; i < picked.size(); i++) if (!videos.get(i)) sendPicked(picked.get(i), false);
    boolean album = batchAlbum != null;
    batchAlbum = null;
    for (int i = 0; i < picked.size(); i++) if (videos.get(i)) sendPicked(picked.get(i), true);
    if (album) render();
  }

  void add(int i, boolean animate) {
    JSONObject m = list.optJSONObject(i);
    int[] run = albumRun(i);
    if (run != null && run[0] != i) { // albümün diğer fotoğrafları ilk balonun içinde
      hidden = true;
      Bubble rest = new Bubble(this, m, false);
      hidden = false;
      rest.setVisibility(View.GONE);
      feed.addView(rest);
      return;
    }
    if (last != null) { last.isLast = false; last.invalidate(); }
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
    if (run != null) v.album(run[0], run[1]);
    GestureDetector g = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
      @Override public boolean onDown(MotionEvent e) { return true; }
      @Override public boolean onDoubleTap(MotionEvent e) {
        if (!v.onChip(e.getX(), e.getY()) && !m.has("call") && !m.has("gift")) tapReact(i);
        return true;
      }
      @Override public boolean onSingleTapUp(MotionEvent e) {
        if (v.onChip(e.getX(), e.getY())) pat(i);
        else if (v.onQuote(e.getX(), e.getY())) Goruntule.photo(MesajActivity.this, v.shotPath);
        else if (m.has("voice")) {
          String path = m.optString("voice");
          float x = e.getX(), y = e.getY(), w = v.getWidth();
          if (x < px(62)) play(path, -1);
          else if (path.equals(playing) && y > px(56) && x < px(146)) nextSpeed();
          else if (y < px(58)) play(path, Math.max(0, Math.min(.98f, (x - px(66)) / (w - px(84)))));
        }
        else if (m.has("call")) calling(m.optJSONObject("call").optBoolean("video"));
        else if (m.has("vid")) watch(m.optString("vid"), m.optBoolean("ayna"));
        else if (v.tiles != null) Goruntule.album(MesajActivity.this, v.albumPaths);
        else if (m.has("img")) Goruntule.photo(MesajActivity.this, m.optString("img"));
        else if (m.has("file")) download(m);
        else if (m.has("lat")) locationTap(m);
        else if (m.has("geo")) {
          try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(m.optString("geo")))); }
          catch (ActivityNotFoundException x) { say("Harita uygulaması yok"); }
        }
        else if (v.gift != null && !m.has("opened")) v.openGift();
        return true;
      }
      @Override public void onLongPress(MotionEvent e) {
        if (!v.onChip(e.getX(), e.getY())) { menu(v, i); return; }
        String em = mineOf(m).isEmpty() ? firstReaction(m) : mineOf(m);
        float[] at = inRoot(v, v.chipBox.centerX(), v.chipBox.centerY());
        setReaction(i, em);
        Patlama.burst(MesajActivity.this, at[0], at[1], em);
        shareBoom(m, em);
      }
    });
    v.setOnTouchListener(new Kaydir(this, g, i));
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

  float[] inRoot(View v, float x, float y) {
    int[] at = new int[2], base = new int[2];
    v.getLocationInWindow(at);
    root.getLocationInWindow(base);
    return new float[]{at[0] - base[0] + x, at[1] - base[1] + y};
  }

  Bubble bubbleAt(int index) {
    int n = 0;
    for (int k = 0; k < feed.getChildCount(); k++) {
      View child = feed.getChildAt(k);
      if (child instanceof Bubble && n++ == index) return (Bubble) child;
    }
    return null;
  }

  static String mineOf(JSONObject m) { return m.optBoolean("peerReact") ? "" : m.optString("react"); }
  static String theirsOf(JSONObject m) { return m.optBoolean("peerReact") ? m.optString("react") : m.optString("peer"); }

  /** Tepkiyi koyar (zaten varsa dokunmaz). */
  void setReaction(int i, String emoji) {
    JSONObject m = list.optJSONObject(i);
    if (m != null && !emoji.equals(mineOf(m))) react(i, emoji);
  }

  /** Karşınınki varsa o, yoksa çift dokunma emojisi. */
  private String firstReaction(JSONObject m) {
    String other = theirsOf(m);
    return other.isEmpty() ? getSharedPreferences("mesaj", 0).getString("dbl", "💗") : other;
  }

  /** Çift dokunuş: emojin varsa kalkar, yoksa gelir. */
  private void tapReact(int i) {
    JSONObject m = list.optJSONObject(i);
    if (!mineOf(m).isEmpty()) { react(i, mineOf(m)); return; }
    react(i, firstReaction(m));
    glow(m);
  }

  /** Tepki rozetine dokunma: tepkin yoksa ekler, varsa parlatır. */
  private void pat(int i) {
    JSONObject m = list.optJSONObject(i);
    if (mineOf(m).isEmpty()) react(i, firstReaction(m));
    glow(m);
  }

  JSONObject glowing;
  long glowStart;
  final Map<JSONObject, String> chipSeen = new IdentityHashMap<>();
  final Map<JSONObject, Long> chipPop = new IdentityHashMap<>();

  /** Mesajın altındaki tepki kısa süre parlar. */
  void glow(JSONObject m) {
    glowing = m;
    glowStart = android.os.SystemClock.uptimeMillis() + 80;
    ticks();
  }

  /** Güm patlamasında sohbet sarsılır. */
  void shake() {
    ValueAnimator v = ValueAnimator.ofFloat(0, 1);
    v.setStartDelay(320);
    v.setDuration(300);
    float[][] at = {{0, 0}, {-7, 4}, {6, -3}, {-3, 1}, {0, 0}};
    v.addUpdateListener(an -> {
      float t = (float) an.getAnimatedValue() * 4;
      int i = Math.min(3, (int) t);
      scroll.setTranslationX((at[i][0] + (at[i + 1][0] - at[i][0]) * (t - i)) * u);
      scroll.setTranslationY((at[i][1] + (at[i + 1][1] - at[i][1]) * (t - i)) * u);
    });
    v.start();
  }

  /** 7 hızlı tepki (web'deki varsayılanlar). */
  static final String QUICK = "💗 😍 😮 😢 👍 🔥 🥰";

  String[] quick() {
    String[] q = getSharedPreferences("mesaj", 0).getString("quick", QUICK).split(" ");
    return q.length == 7 ? q : QUICK.split(" ");
  }

  /** Menüden seçilen emoji mesajın köşesine uçar; basılı tutulduysa orada patlar. */
  void pickReaction(int i, String emoji, float x, float y, boolean strong) {
    JSONObject m = list.optJSONObject(i);
    Bubble b = bubbleAt(i);
    if (m == null || b == null) return;
    if (!strong && emoji.equals(mineOf(m))) { react(i, emoji); return; } // aynısı: kaldır
    float[] to = inRoot(b, m.optBoolean("gelen") ? 22 * u : b.getWidth() - 22 * u, b.getHeight() - b.extra());
    Patlama.fly(this, emoji, x, y, to[0], to[1], strong, () -> {
      if (i >= list.length() || list.optJSONObject(i) != m) return;
      setReaction(i, emoji);
      if (strong) { Patlama.burst(this, to[0], to[1], emoji); shareBoom(m, emoji); } else glow(m);
    });
  }

  /** Patlama sevgilimin ekranında da olsun (benim seçtiğim emoji ve animasyonla). */
  private void shareBoom(JSONObject m, String emoji) {
    if (demo || getSharedPreferences("mesaj", 0).getString("oda", null) == null) return;
    try {
      sync.write("room/boom_" + sync.id, new JSONObject().put("by", sync.id).put("ts", System.currentTimeMillis())
          .put("msg", m.optString("id")).put("e", emoji).put("fx", Patlama.chosen(this)));
    } catch (JSONException e) { }
  }

  private void playBoom() {
    if (!Bildirim.visible || sync == null) return;
    JSONObject boom = null;
    for (Iterator<String> it = sync.docs.keys(); it.hasNext(); ) {
      String key = it.next();
      if (!key.startsWith("room/boom_") || key.equals("room/boom_" + sync.id)) continue;
      JSONObject d = sync.docs.optJSONObject(key);
      if (d != null && (boom == null || d.optLong("ts") > boom.optLong("ts"))) boom = d;
    }
    SharedPreferences sp = getSharedPreferences("mesaj", 0);
    if (boom == null || boom.optLong("ts") <= sp.getLong("boomTs", 0)) return;
    sp.edit().putLong("boomTs", boom.optLong("ts")).apply();
    if (System.currentTimeMillis() - boom.optLong("ts") > 86_400_000L) return;
    float x = root.getWidth() / 2f, y = root.getHeight() * .45f;
    String id = boom.optString("msg"), emoji = boom.optString("e"), fx = boom.optString("fx", "gum");
    for (int i = 0; i < list.length(); i++) {
      if (id.isEmpty() || !id.equals(list.optJSONObject(i).optString("id"))) continue;
      Bubble b = bubbleAt(i);
      if (b == null || overlay != null) break;
      float[] at = inRoot(b, b.getWidth() / 2f, b.getHeight() / 2f);
      if (at[1] > px(70) && at[1] < root.getHeight() - px(90)) { x = at[0]; y = at[1]; }
    }
    Patlama.burst(this, x, y, emoji, fx);
  }

  void react(int i, String emoji) {
    JSONObject m = list.optJSONObject(i);
    try {
      if (m.optBoolean("peerReact")) { // eski kayıt: karşının tepkisi ayrı alana
        m.put("peer", m.optString("react"));
        m.remove("react");
        m.remove("peerReact");
      }
      if (emoji.equals(m.optString("react"))) m.remove("react"); else m.put("react", emoji);
    } catch (JSONException e) { }
    save();
    Bubble b = bubbleAt(i);
    if (b != null && b.msg == m) b.reacted(); else render();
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
    if (overlay != null && gallery != null && overlay == gallery.view && gallery.geriTusu()) return;
    if (panels.plusOpen()) { panels.plusClose(null); return; }
    if (overlay != null) dismiss(); else super.onBackPressed();
  }

  private float downX, downY;
  private long downAt;
  private boolean swipeable;
  private Yaprak petals;

  /** Sağdan sola kaydırma: yapraklardan kalp ve albüm. */
  @Override public boolean dispatchTouchEvent(MotionEvent e) {
    int act = e.getActionMasked();
    Mini.watch(this, e);
    if (hover != null && (overlay == null || act != MotionEvent.ACTION_DOWN)) {
      boolean was = hover.sliding();
      if (hover.touch(e)) {
        if (!was) { // ilk kayma: altta basılı kalan düğme bırakılsın
          MotionEvent cancel = MotionEvent.obtain(e);
          cancel.setAction(MotionEvent.ACTION_CANCEL);
          super.dispatchTouchEvent(cancel);
          cancel.recycle();
        }
        return true;
      }
    }
    if (act == MotionEvent.ACTION_DOWN) {
      Rect area = new Rect();
      swipeable = petals == null && scroll != null && scroll.getGlobalVisibleRect(area) && area.contains((int) e.getRawX(), (int) e.getRawY())
          && overlay == null && stickers.getVisibility() != View.VISIBLE && recBar.getVisibility() != View.VISIBLE
          && !arama.fullScreen() && (pairing == null || !pairing.active());
      downX = e.getX(); downY = e.getY(); downAt = e.getEventTime();
    } else if (petals != null && petals.dragging()) {
      float far = (downX - e.getX()) / (root.getWidth() * .22f);
      petals.pull(far);
      if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL || act == MotionEvent.ACTION_POINTER_DOWN) {
        boolean go = act == MotionEvent.ACTION_UP && (far > .6f || far > .3f && e.getEventTime() - downAt < 350);
        petals.release(go);
        if (!go) blur(false);
      }
      return true;
    } else if (act == MotionEvent.ACTION_MOVE && swipeable) {
      float dx = e.getX() - downX, dy = Math.abs(e.getY() - downY);
      if (dx > px(14) || dy > px(24) && dy > Math.abs(dx) * 1.2f) swipeable = false;
      else if (dx < -px(18) && -dx > dy * 1.4f) {
        swipeable = false;
        MotionEvent cancel = MotionEvent.obtain(e);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        super.dispatchTouchEvent(cancel);
        cancel.recycle();
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(), 0);
        petals = new Yaprak(this);
        petals.setElevation(px(60));
        root.addView(petals, -1, -1);
        blur(true);
        return true;
      }
    } else if (petals != null) return true; // animasyon sürerken dokunma geçmesin
    return super.dispatchTouchEvent(e);
  }

  void petalsDone(Yaprak v) {
    root.removeView(v);
    if (petals == v) petals = null;
  }

  void menu(Bubble v, int i) { panels.message(v, i, list.optJSONObject(i)); }

  @Override protected void onActivityResult(int code, int result, Intent data) {
    if (result != RESULT_OK || data == null && code != 3) return;
    if (code == 7) { close(); backgroundPhoto(data.getData()); return; }
    if (code == 9) { arama.shareResult(data); return; }
    if (code == 10) {
      List<Uri> picked = new ArrayList<>();
      if (data.getClipData() != null)
        for (int i = 0; i < data.getClipData().getItemCount(); i++) picked.add(data.getClipData().getItemAt(i).getUri());
      else if (data.getData() != null) picked.add(data.getData());
      List<Boolean> videos = new ArrayList<>();
      for (Uri uri : picked) {
        String mime = getContentResolver().getType(uri);
        videos.add(mime != null && mime.startsWith("video"));
      }
      sendAll(picked, videos);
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
      if (welcoming) panels.welcomePhoto(); else profile();
      return;
    }
    try {
      Uri uri = code == 3 ? shotUri : data.getData();
      // bazı galeriler (MIUI gibi) seçilen fotoğrafı data yerine clipData içinde verir
      if (uri == null && data != null && data.getClipData() != null) uri = data.getClipData().getItemAt(0).getUri();
      Bitmap bm = code == 3 && Build.VERSION.SDK_INT < 29 ? (Bitmap) data.getExtras().get("data") : full(uri);
      if (code == 2) { stickers.setVisibility(View.GONE); new CikartmaYap(this, bm).open(); return; }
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
    welcoming = false;
    if (tone != null) { tone.release(); tone = null; }
    if (pulse != null) { pulse.cancel(); pulse = null; mic(true); }
    if (film != null) {
      try { film.stop(); } catch (RuntimeException e) { }
      film.release(); film = null;
    }
    if (cam != null) { cam.release(); cam = null; }
    if (overlay != null && overlay.findFocus() != null)
      ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(overlay.getWindowToken(), 0);
    if (overlay != null) {
      View old = overlay;
      overlay = null;
      blur(false);
      if ("page".equals(old.getTag())) {
        old.animate().translationX(old.getWidth()).setStartDelay(0).setDuration(260)
            .setInterpolator(new android.view.animation.AccelerateInterpolator(1.3f)).start();
        Hareket.follow(old, 270);
        handler.postDelayed(() -> root.removeView(old), 280);
      } else {
        old.animate().alpha(0).setStartDelay(0).setDuration(150).start();
        handler.postDelayed(() -> root.removeView(old), 160);
      }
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

  void camera() { new Kamera(this).open(); }

  Bitmap thumb(Uri uri) {
    try {
      if (Build.VERSION.SDK_INT >= 29) return getContentResolver().loadThumbnail(uri, new Size(360, 360), null);
      return MediaStore.Images.Thumbnails.getThumbnail(getContentResolver(), ContentUris.parseId(uri),
          MediaStore.Images.Thumbnails.MINI_KIND, null);
    } catch (Exception e) { return null; }
  }

  Bitmap full(Uri uri) throws IOException {
    if (Build.VERSION.SDK_INT >= 28)
      try { return decode(ImageDecoder.createSource(getContentResolver(), uri)); }
      catch (IOException | RuntimeException first) { } // bazı galeriler yalnızca düz akış verir: kopyadan aç
    File copy = new File(getCacheDir(), "acilan");
    try (InputStream in = getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(copy)) {
      if (in == null) throw new IOException("okunamadı");
      byte[] buf = new byte[65536];
      for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
    }
    try {
      if (Build.VERSION.SDK_INT >= 28) return decode(ImageDecoder.createSource(copy));
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inJustDecodeBounds = true;
      BitmapFactory.decodeFile(copy.getPath(), o);
      o.inSampleSize = Math.max(1, Math.max(o.outWidth, o.outHeight) / 1280);
      o.inJustDecodeBounds = false;
      Bitmap b = BitmapFactory.decodeFile(copy.getPath(), o);
      if (b == null) throw new IOException("resim değil");
      return b;
    } finally { copy.delete(); }
  }

  @android.annotation.TargetApi(28)
  private static Bitmap decode(ImageDecoder.Source source) throws IOException {
    return ImageDecoder.decodeBitmap(source, (d, info, src) -> {
      d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
      d.setTargetSampleSize(Math.max(1, Math.max(info.getSize().getWidth(), info.getSize().getHeight()) / 1280));
    });
  }

  final ExecutorService pool = Executors.newFixedThreadPool(3);

  private static String[] mediaNeeds() {
    return Build.VERSION.SDK_INT >= 33 ? new String[]{"android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO"}
        : new String[]{"android.permission.READ_EXTERNAL_STORAGE"};
  }

  boolean mediaAllowed() {
    for (String p : mediaNeeds()) if (checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED) return true;
    return false;
  }

  void askMedia() { requestPermissions(mediaNeeds(), 8); }

  void pick() {
    String[] need = Build.VERSION.SDK_INT >= 33 ? new String[]{"android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO"}
        : new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
    for (String n : need) if (checkSelfPermission(n) != PackageManager.PERMISSION_GRANTED) { requestPermissions(need, 2); return; }
    new Secici(this).open();
  }

  void sendPicked(Uri uri, boolean video) {
    if (video) { copyVideo(uri); return; }
    try { photo(full(uri)); } catch (Exception e) { say("Fotoğraf açılamadı"); }
  }

  ToneGenerator tone;
  MediaRecorder film;
  String filmPath, search = "";
  boolean videoMode;
  int tab;

  Runnable returnTo;

  /** Tam ekran fotoğraftan çıkınca geldiği listeye döner. */
  void dismiss() {
    Runnable r = returnTo;
    returnTo = null;
    close();
    if (r != null) r.run();
  }

  void screen(int color) {
    close();
    returnTo = null;
    shotReply = null;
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
  private boolean softPage;

  private void page(FrameLayout p) {
    ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(), 0);
    overlay = p;
    p.setTag("page");
    root.addView(p, -1, -1);
    boolean soft = softPage;
    softPage = false;
    p.setAlpha(0);
    Ui.ready(p, () -> {
      if (soft) { p.setScaleX(1.14f); p.setScaleY(1.14f); }
      else p.setTranslationX(p.getWidth());
      p.animate().translationX(0).scaleX(1).scaleY(1).setStartDelay(0).setDuration(380)
          .setInterpolator(new android.view.animation.DecelerateInterpolator(1.8f)).start();
      p.setAlpha(1);
      Hareket.follow(p, 400);
    });
    arama.front();
  }

  void gallery() { gallery(false); }

  void gallery(boolean soft) {
    close();
    if (gallery == null) gallery = new Galeri(this);
    softPage = soft;
    page(gallery.open(soft));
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

  ValueAnimator pulse;

  int vy(float css) { return Math.round(css * tall / 800f); }

  void mic(boolean on) { ((AudioManager) getSystemService(AUDIO_SERVICE)).setMicrophoneMute(!on); }

  Arama arama;

  void calling(boolean video) {
    close();
    arama.start(video);
  }

  void sendVideo(String path) { sendVideo(path, false); }

  /** mirrored: ön kamerada aynalı çekildi; küçük resim ve oynatma da aynalı gösterilir. */
  void sendVideo(String path, boolean mirrored) {
    try {
      MediaMetadataRetriever r = new MediaMetadataRetriever();
      r.setDataSource(path);
      Bitmap frame = r.getFrameAtTime(500_000); // ilk kare çoğu kamerada gri/siyah olur
      if (frame == null) frame = r.getFrameAtTime(0);
      r.release();
      String img = path + ".jpg";
      try (FileOutputStream out = new FileOutputStream(img)) {
        (mirrored ? flip(frame) : frame).compress(Bitmap.CompressFormat.JPEG, 80, out);
      }
      JSONObject m = new JSONObject().put("text", "").put("img", img).put("vid", path).put("ts", System.currentTimeMillis());
      if (mirrored) m.put("ayna", true);
      push(m);
    } catch (Exception e) { say("Video gönderilemedi"); }
  }

  static Bitmap flip(Bitmap b) {
    Matrix m = new Matrix();
    m.setScale(-1, 1);
    return Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
  }

  void copyVideo(Uri uri) {
    File file = new File(getFilesDir(), System.nanoTime() + ".mp4");
    try (InputStream in = getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(file)) {
      byte[] buf = new byte[65536];
      for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
    } catch (IOException e) { say("Video açılamadı"); return; }
    sendVideo(file.getPath());
  }

  void watch(String path, boolean mirrored) { Muzik.get(this).hush(); Goruntule.video(this, path, mirrored); }

  void gifts() {
    if (stickers.getVisibility() == View.VISIBLE) { stickers.setVisibility(View.GONE); return; }
    stickers.removeAllViews();
    LinearLayout card = card("Hediye kutusu seç, mesajın içine girsin");
    LinearLayout row = new LinearLayout(this);
    row.setPadding(px(8), 0, px(8), 0);
    for (int i = 0; i < Hediye.ALL.length; i++) {
      int n = i;
      LinearLayout cell = new LinearLayout(this);
      cell.setOrientation(LinearLayout.VERTICAL);
      cell.addView(new Hediye.Art(this, u, i), px(82), px(66));
      TextView name = label(Hediye.ALL[i][0], 12, ui.fg, medium);
      name.setGravity(Gravity.CENTER);
      name.setSingleLine(true);
      cell.addView(name, px(82), -2);
      cell.setOnClickListener(z -> {
        String t = input.getText().toString().trim();
        if (t.isEmpty()) { say("Önce mesajını yaz, sonra kutuyu seç"); return; }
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
    sc.setVerticalScrollBarEnabled(false);
    sc.setClickable(true);
    sc.setBackground(pill(ui.soft(.3f), 28, ui.line));
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(px(14), px(16), px(14), px(20));
    TextView t = label(title, 22, ui.fg, font(800));
    t.setGravity(Gravity.CENTER);
    col.addView(t, -1, -2);
    sc.addView(col);
    Surukle pull = new Surukle(this, sc, px(60), this::dismiss);
    pull.addView(sc, -1, -1);
    overlay.addView(pull, new FrameLayout.LayoutParams(-1, tall * 4 / 5, Gravity.BOTTOM));
    blur(true);
    slide(overlay, tall);
    return col;
  }

  void themes() { new Temalar(this).open(false); }

  void picker(int index) {
    LinearLayout col = panel("Tepki emojileri");
    for (String line : lines("emoji.txt")) {
      String[] a = line.split("\t");
      TextView t = label(a[0], 13, ui.accent, semi);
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

  ImageView pfp;
  Cerceve ring;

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

  void location() { location(0); }

  /** Konumu kart olarak gönderir; minutes > 0 ise o süre boyunca canlı güncellenir. */
  private int liveAsked;

  void location(int minutes) {
    close();
    liveAsked = minutes;
    if (!allowed(Manifest.permission.ACCESS_FINE_LOCATION, 4)) return;
    android.location.LocationManager lm = (android.location.LocationManager) getSystemService(LOCATION_SERVICE);
    android.location.Location[] best = {null};
    for (String name : lm.getProviders(true)) {
      android.location.Location l = lm.getLastKnownLocation(name);
      if (l != null && (best[0] == null || l.getTime() > best[0].getTime())) best[0] = l;
    }
    if (best[0] != null && System.currentTimeMillis() - best[0].getTime() < 30000) { sendLocation(best[0], minutes); return; }
    say("Konum alınıyor…");
    boolean[] sent = {false};
    android.location.LocationListener[] listener = {null};
    Runnable finish = () -> {
      if (sent[0]) return;
      sent[0] = true;
      lm.removeUpdates(listener[0]);
      if (best[0] == null) say("Konum alınamadı. Konumu (GPS) açıp tekrar dene");
      else sendLocation(best[0], minutes);
    };
    listener[0] = new android.location.LocationListener() {
      @Override public void onLocationChanged(android.location.Location l) { best[0] = l; finish.run(); }
      @Override public void onStatusChanged(String p, int s, Bundle e) { }
      @Override public void onProviderEnabled(String p) { }
      @Override public void onProviderDisabled(String p) { }
    };
    for (String name : new String[]{"gps", "network"})
      try { if (lm.isProviderEnabled(name)) lm.requestLocationUpdates(name, 0, 0, listener[0], android.os.Looper.getMainLooper()); }
      catch (SecurityException | IllegalArgumentException e) { }
    handler.postDelayed(finish, 12000);
  }

  private void sendLocation(android.location.Location l, int minutes) {
    try {
      JSONObject m = new JSONObject().put("text", "").put("lat", Math.round(l.getLatitude() * 1e6) / 1e6)
          .put("lon", Math.round(l.getLongitude() * 1e6) / 1e6).put("acc", Math.round(l.getAccuracy()));
      if (minutes > 0) m.put("live", System.currentTimeMillis() + minutes * 60000L);
      send(m);
      if (minutes == 0) return;
      String id = m.optString("id");
      if (sync == null || id.isEmpty() || getSharedPreferences("mesaj", 0).getString("oda", null) == null) {
        say("Canlı konum, sevgilinle eşleşince güncellenir");
        return;
      }
      Canli.start(this, id, m.getLong("live"));
      watch();
    } catch (JSONException e) { }
  }

  void openMap(JSONObject m) {
    String point = m.optDouble("lat") + "," + m.optDouble("lon");
    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + point + "?q=" + point + "(Konum)"))); }
    catch (ActivityNotFoundException x) {
      try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps?q=" + point))); }
      catch (ActivityNotFoundException y) { say("Harita uygulaması yok"); }
    }
  }

  private void locationTap(JSONObject m) {
    if (m.optBoolean("gelen") || m.optLong("live") < System.currentTimeMillis() || sync == null || !m.has("id")) { openMap(m); return; }
    panels.choose("📍", "Canlı konum", "Konumun şu an paylaşılıyor", new String[]{"🗺️  Haritada aç", "✋  Paylaşımı durdur"}, w -> {
      if (w == 0) openMap(m);
      else { Canli.stop(this, sync, m.optString("id")); incoming(); }
    });
  }

  void find() { new MesajAra(this).open(); }

  /** Listedeki mesaja kaydırır ve bir an parlatır. */
  void jump(int index) {
    int child = 0;
    for (int b = 0; b < feed.getChildCount(); b++) {
      View v = feed.getChildAt(b);
      if (!(v instanceof Bubble) || child++ != index) continue;
      handler.postDelayed(() -> {
        scroll.smoothScrollTo(0, Math.max(0, v.getTop() - scroll.getHeight() / 3));
        v.setPivotX(v.getWidth() / 2f);
        v.setPivotY(v.getHeight() / 2f);
        ValueAnimator flash = ValueAnimator.ofFloat(0, 1, 0, 1, 0);
        flash.setStartDelay(250);
        flash.setDuration(1100);
        flash.addUpdateListener(an -> {
          float q = (float) an.getAnimatedValue();
          v.setScaleX(1 + .1f * q);
          v.setScaleY(1 + .1f * q);
        });
        flash.start();
      }, 220);
      return;
    }
  }

  void music() { MuzikKutusu.open(this); }

  /** Karşının JAM açtığı şarkı. */
  private void jamIn() {
    if (sync == null) return;
    Muzik m = Muzik.get(this);
    boolean started = m.receive(sync.peerMusic(), hasWindowFocus() && !arama.active());
    if (started) {
      say("🎵 Sevgilin müzik açtı");
      if (overlay == null && input.getText().length() == 0 && !input.hasFocus()) music();
    }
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
    final String text, time, quote;
    String emoji;
    int count;
    final RectF chipBox = new RectF();
    final boolean first;
    boolean isLast = true;
    float metaT = 1, tickT = 1, chipT = 1;
    StaticLayout layout;
    Bitmap photo, sticker;
    final JSONObject msg;
    Hediye gift;
    private ValueAnimator idle;

    Bubble(Context c, JSONObject m, boolean first) {
      super(c);
      msg = m;
      if (m.has("stk")) sticker = Resim.file(m.optString("stk"));
      text = m.optString("text");
      time = (m.has("edited") ? "düzenlendi · " : "") + new SimpleDateFormat("HH:mm", Locale.US).format(new Date(m.optLong("ts")));
      quote = m.optString("reply");
      shotPath = quote.isEmpty() ? null : replyShot(m.optLong("rts"));
      if (shotPath != null) shot = small(shotPath, px(130));
      String a = theirsOf(m), b = mineOf(m);
      emoji = a.equals(b) ? b : a + b;
      count = (a.isEmpty() ? 0 : 1) + (b.isEmpty() ? 0 : 1);
      this.first = first;
      if (m.has("img") && !hidden) photo = Resim.file(m.optString("img"));
      tp.setTypeface(medium); tp.setTextSize(16.5f * u); tp.setColor(Color.WHITE);
      setContentDescription(text + " " + time);
      if (m.has("gift")) {
        gift = new Hediye(u, m.optInt("gift"), text, !m.optBoolean("gelen"), semi, SURF[tema], ui.fg);
        if (m.has("opened")) gift.t = Hediye.DONE;
        else setContentDescription("Hediye kutusu, açmak için dokun " + time);
      }
    }

    int extra() { return emoji.isEmpty() ? 0 : px(12); }

    /** Tepki değişti: bütün sohbeti yeniden kurmadan yalnız bu balon. */
    void reacted() {
      String a = theirsOf(msg), b = mineOf(msg);
      emoji = a.equals(b) ? b : a + b;
      count = (a.isEmpty() ? 0 : 1) + (b.isEmpty() ? 0 : 1);
      requestLayout();
      invalidate();
    }

    boolean onChip(float x, float y) {
      return !emoji.isEmpty() && x > chipBox.left - 6 * u && x < chipBox.right + 6 * u && y > chipBox.top - 8 * u && y < chipBox.bottom + 6 * u;
    }

    Bitmap shot;
    String shotPath;
    Bitmap[] tiles;
    List<String> albumPaths;

    void album(int from, int count) {
      albumPaths = new ArrayList<>();
      for (int i = from; i < from + count; i++) albumPaths.add(list.optJSONObject(i).optString("img"));
      tiles = new Bitmap[Math.min(4, count)];
      for (int i = 0; i < tiles.length; i++) tiles[i] = Resim.file(albumPaths.get(i));
      photo = null;
    }

    private void picture(Canvas c, Bitmap b, RectF dst, float radius) { rounded(c, b, dst, radius); }

    /** Yanıtlanan resmin üstüne mi dokunuldu? */
    boolean onQuote(float x, float y) {
      if (shot == null) return false;
      return photo != null ? x < 75 * u && y < 100 * u : layout != null && x < 140 * u && y < 150 * u;
    }

    private void cover(Canvas c, Bitmap b, RectF dst) {
      if (b == null) return;
      float s = Math.max(dst.width() / b.getWidth(), dst.height() / b.getHeight());
      float cw = dst.width() / s, ch = dst.height() / s;
      int sx = (int) ((b.getWidth() - cw) / 2), sy = (int) ((b.getHeight() - ch) / 2);
      p.setColor(Color.BLACK);
      c.drawBitmap(b, new Rect(sx, sy, sx + (int) cw, sy + (int) ch), dst, p);
    }

    /** Kapalı kutu sallanır ve parlar. */
    @Override protected void onAttachedToWindow() {
      super.onAttachedToWindow();
      if (gift == null || gift.t >= 0) return;
      idle = ValueAnimator.ofFloat(0, 1);
      idle.setDuration(1000);
      idle.setRepeatCount(ValueAnimator.INFINITE);
      idle.addUpdateListener(a -> invalidate());
      idle.start();
    }

    @Override protected void onDetachedFromWindow() {
      if (idle != null) idle.cancel();
      super.onDetachedFromWindow();
    }

    void openGift() {
      if (gift.t >= 0) return;
      try { msg.put("opened", true); } catch (JSONException e) { }
      save();
      if (idle != null) idle.cancel();
      performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
      ValueAnimator run = ValueAnimator.ofFloat(0, Hediye.DONE);
      run.setDuration((long) (Hediye.DONE * 1000));
      run.setInterpolator(new android.view.animation.LinearInterpolator());
      run.addUpdateListener(a -> {
        gift.t = (float) a.getAnimatedValue();
        requestLayout();
        invalidate();
      });
      run.start();
    }

    @Override protected void onMeasure(int ws, int hs) {
      if (gift != null) { setMeasuredDimension((int) Math.ceil(gift.width()), (int) Math.ceil(gift.height()) + extra()); return; }
      if (msg.has("voice")) { setMeasuredDimension(px(276), px(84) + extra()); return; }
      if (msg.has("call")) { setMeasuredDimension(px(250), px(68) + extra()); return; }
      if (msg.has("lat")) { setMeasuredDimension(px(240), px(196) + extra()); return; }
      if (msg.has("file") && !msg.has("vid")) { setMeasuredDimension(px(252), px(78) + extra()); return; }
      if (tiles != null) { setMeasuredDimension(px(252), px(tiles.length == 2 ? 148 : 270) + extra()); return; }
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
      p.setTypeface(medium); p.setTextSize(11.5f * u);
      float meta = 62 * u + Math.max(0, p.measureText(time) - p.measureText("00:00"));
      float end = layout.getLineWidth(layout.getLineCount() - 1) + meta;
      boolean fits = end <= max;
      float w = Math.max(wide, fits ? end : meta);
      if (shot != null) w = Math.max(w, 140 * u);
      else if (!quote.isEmpty()) w = Math.max(w, Math.min(max, tp.measureText(quote) * 13.5f / 16.5f + 22 * u));
      setMeasuredDimension((int) Math.ceil(w) + px(32),
          layout.getHeight() + px(fits ? 21 : 38) + (quote.isEmpty() ? 0 : px(shot != null ? 148 : 47)) + extra());
    }

    private Bitmap shell(int w, int h, float tr, float br, int color) {
      String key = w + "x" + h + ":" + (int) tr + ":" + (int) br + ":" + color;
      Bitmap b = Resim.shells.get(key);
      if (b != null) return b;
      b = Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.ARGB_8888);
      Canvas c = new Canvas(b);
      float big = 21 * u;
      Paint q = new Paint(1);
      Path shape = new Path();
      shape.addRoundRect(new RectF(u / 2, u / 2, w - u / 2, h - u / 2),
          new float[]{big, big, tr, tr, br, br, big, big}, Path.Direction.CW);
      q.setStyle(Paint.Style.FILL); q.setColor(color); c.drawPath(shape, q);
      c.save(); c.clipPath(shape); c.translate(0, u);
      q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(u); q.setColor(0xB3FFFFFF); c.drawPath(shape, q);
      c.restore();
      q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(u); q.setColor(0x99FFFFFF); c.drawPath(shape, q);
      b.prepareToDraw();
      Resim.shells.put(key, b);
      return b;
    }

    /** Köşeleri yuvarlak resim: kırpma yerine boyama (kaydırırken çok daha ucuz). */
    private void rounded(Canvas c, Bitmap b, RectF dst, float radius) {
      if (b == null) return;
      BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
      float k = Math.max(dst.width() / b.getWidth(), dst.height() / b.getHeight());
      Matrix m = new Matrix();
      m.setScale(k, k);
      m.postTranslate(dst.centerX() - b.getWidth() * k / 2, dst.centerY() - b.getHeight() * k / 2);
      s.setLocalMatrix(m);
      p.setStyle(Paint.Style.FILL);
      p.setColor(Color.BLACK);
      p.setShader(s);
      c.drawRoundRect(dst, radius, radius, p);
      p.setShader(null);
    }

    @Override protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight() - extra(), big = 21 * u, small = 6 * u;
      float tr = first ? big : small, br = isLast ? big : small;
      if (gift != null) {
        gift.draw(c);
        chip(c, w, h);
        return;
      }
      if (sticker != null) {
        float k = Math.min(128 * u / sticker.getWidth(), 128 * u / sticker.getHeight());
        p.setColor(Color.BLACK); // tam opak
        c.drawBitmap(sticker, null, new RectF(w - 4 * u - sticker.getWidth() * k, 4 * u, w - 4 * u, 4 * u + sticker.getHeight() * k), p);
        chip(c, w, h);
        return;
      }
      boolean in = msg.optBoolean("gelen");
      p.setColor(Color.BLACK);
      // gölge balonun dışına taşar: eskisi gibi doğrudan ekrana çizilir (resme konunca dikdörtgen kesiliyordu)
      Path shade = new Path();
      shade.addRoundRect(new RectF(u / 2, u / 2, w - u / 2, h - u / 2),
          new float[]{big, big, tr, tr, br, br, big, big}, Path.Direction.CW);
      p.setStyle(Paint.Style.STROKE); p.setColor(0x0CB03C78);
      c.save(); c.translate(0, 2 * u);
      for (int i = 1; i <= 4; i++) { p.setStrokeWidth(i * 3 * u); c.drawPath(shade, p); }
      c.restore();
      p.setStyle(Paint.Style.FILL); p.setColor(Color.BLACK);
      c.drawBitmap(shell((int) w, (int) h, tr, br, MINE[tema]), 0, 0, p); // iki taraf da aynı okunaklı renkte
      p.setStyle(Paint.Style.FILL);
      if (msg.has("voice")) {
        voice(c, w);
      } else if (msg.has("call")) {
        JSONObject call = msg.optJSONObject("call");
        String status = call.optString("status");
        boolean ok = status.equals("started") || status.equals("ended");
        p.setColor(Color.WHITE); c.drawCircle(30 * u, 30 * u, 19 * u, p);
        Drawable icon = ui.icon(call.optBoolean("video") ? Ui.I_CAM : Ui.I_CALL, ok ? 0xFF1FAF64 : status.equals("busy") ? 0xFFD98500 : 0xFFE5383B, 20);
        icon.setBounds(px(20), px(20), px(40), px(40));
        icon.draw(c);
        p.setStyle(Paint.Style.FILL); p.setColor(Color.WHITE); p.setTypeface(ui.bold); p.setTextSize(13.5f * u);
        c.drawText(callLabel(call), 57 * u, 26 * u, p);
        long d = call.optLong("dur");
        p.setTypeface(medium); p.setTextSize(11.5f * u);
        c.drawText(d > 0 ? (d >= 60 ? d / 60 + " dk " : "") + d % 60 + " sn" : "Dokun, tekrar ara", 57 * u, 44 * u, p);
      } else if (msg.has("lat")) {
        location(c, w);
      } else if (msg.has("file") && !msg.has("vid")) {
        file(c, w);
      } else if (tiles != null) {
        float size = (w - 11 * u) / 2;
        for (int i = 0; i < tiles.length; i++) {
          float x = 4 * u + (i % 2) * (size + 3 * u), y = 4 * u + (i / 2) * (size + 3 * u);
          RectF dst = new RectF(x, y, x + size, y + size);
          if (tiles.length == 3 && i == 2) dst.right = w - 4 * u; // üçüncü fotoğraf alt sırayı kaplar
          rounded(c, tiles[i], dst, 12 * u);
          if (i == 3 && albumPaths.size() > 4) {
            p.setColor(0x99000000); c.drawRoundRect(dst, 12 * u, 12 * u, p);
            p.setColor(Color.WHITE); p.setTypeface(ui.bold); p.setTextSize(30 * u); p.setTextAlign(Paint.Align.CENTER);
            c.drawText("+" + (albumPaths.size() - 4), dst.centerX(), dst.centerY() + 10 * u, p);
            p.setTextAlign(Paint.Align.LEFT);
          }
        }
      } else if (photo != null) {
        RectF dst = new RectF(4 * u, 4 * u, w - 4 * u, h - 22 * u);
        rounded(c, photo, dst, 17 * u);
        if (msg.has("vid")) {
          p.setColor(Color.WHITE); p.setTextSize(44 * u); p.setTextAlign(Paint.Align.CENTER);
          c.drawText("▶", dst.centerX(), dst.centerY() + 15 * u, p);
          p.setTextAlign(Paint.Align.LEFT);
        }
        if (!quote.isEmpty()) {
          p.setTypeface(font(700)); p.setTextSize(11.5f * u);
          String tag = "↩ " + quote;
          p.setColor(0x99000000);
          if (shot != null) { // yanıtlanan fotoğraf küçük kart olarak üstte
            c.drawRoundRect(new RectF(9 * u, 9 * u, Math.max(73 * u, 21 * u + p.measureText(tag)), 101 * u), 14 * u, 14 * u, p);
            picture(c, shot, new RectF(14 * u, 14 * u, 68 * u, 78 * u), 10 * u);
            p.setColor(Color.WHITE); c.drawText(tag, 15 * u, 93 * u, p);
          } else {
            c.drawRoundRect(new RectF(11 * u, 11 * u, 23 * u + p.measureText(tag), 33 * u), 11 * u, 11 * u, p);
            p.setColor(Color.WHITE); c.drawText(tag, 17 * u, 26 * u, p);
          }
        }
      } else {
        float y = 10 * u;
        if (shot != null) {
          p.setColor(0xE6FFFFFF); p.setTypeface(font(700)); p.setTextSize(11.5f * u);
          c.drawText("↩ " + quote, 16 * u, y + 11 * u, p);
          RectF dst = new RectF(16 * u, y + 19 * u, 136 * u, y + 139 * u);
          picture(c, shot, dst, 14 * u);
          y += 148 * u;
        } else if (!quote.isEmpty()) {
          RectF box = new RectF(16 * u, y, w - 16 * u, y + 42 * u);
          p.setColor(0x33FFFFFF); c.drawRoundRect(box, 10 * u, 10 * u, p);
          p.setColor(CHIP[tema]); c.drawRoundRect(box.left + 4 * u, box.top + 7 * u, box.left + 7 * u, box.bottom - 7 * u, 2 * u, 2 * u, p);
          p.setColor(Color.WHITE); p.setTypeface(font(700)); p.setTextSize(12 * u);
          c.drawText(in ? "" : "Sen", 27 * u, y + 16 * u, p);
          TextPaint q = new TextPaint(tp);
          q.setTextSize(13.5f * u);
          String cut = TextUtils.ellipsize(quote.replace('\n', ' '), q, w - 51 * u, TextUtils.TruncateAt.END).toString();
          c.drawText(cut, 27 * u, y + 33 * u, q);
          y += 47 * u;
        }
        tp.setColor(Color.WHITE);
        c.save(); c.translate(16 * u, y); layout.draw(c); c.restore();
      }
      float mid = layout != null ? h - 18 * u : h - 14 * u;
      p.setStyle(Paint.Style.FILL); p.setColor(Color.argb((int) (217 * metaT), 255, 255, 255)); p.setTypeface(medium); p.setTextSize(11.5f * u);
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

    private Bitmap face; // sesi gönderenin fotoğrafı
    private boolean faced;

    /** Sesli mesaj: gönderenin fotoğrafı üstünde oynat düğmesi, ilerleme halkası, cam panelde dalga. */
    private void voice(Canvas c, float w) {
      boolean on = msg.optString("voice").equals(playing) && player != null, running = false;
      long total = Math.max(1, msg.optLong("dur")), at = 0;
      if (on) try {
        running = player.isPlaying();
        at = player.getCurrentPosition();
        total = Math.max(1, player.getDuration());
      } catch (IllegalStateException e) { }
      float done = on ? Math.min(1, at / (float) total) : 0;
      long now = android.os.SystemClock.uptimeMillis();
      if (!faced) { faced = true; face = msg.optBoolean("gelen") ? peerRound() : round(); }
      float cx = 33 * u, cy = 32 * u, r = 21 * u;

      p.setStyle(Paint.Style.FILL);
      p.setColor(0x2EFFFFFF); // cam panel
      c.drawRoundRect(new RectF(6 * u, 6 * u, w - 6 * u, 58 * u), 24 * u, 24 * u, p);
      p.setColor(Color.WHITE);
      if (running) for (int i = 0; i < 2; i++) {
        float q = ((now % 1400) / 1400f + i * .5f) % 1;
        p.setAlpha((int) (90 * (1 - q)));
        c.drawCircle(cx, cy, r + q * 9 * u, p);
      }
      p.setAlpha(255);
      c.drawCircle(cx, cy, r + 1.5f * u, p);
      if (face != null) {
        p.setColor(Color.BLACK);
        c.drawBitmap(face, null, new RectF(cx - r, cy - r, cx + r, cy + r), p);
        p.setColor(0x4D000000);
        c.drawCircle(cx, cy, r, p);
      } else {
        p.setColor(Color.BLACK);
        p.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r, Ui.mix(MINE[tema], Color.WHITE, .25f), Ui.mix(MINE[tema], Color.BLACK, .15f), Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);
      }
      if (on) { // çevresinde ilerleme halkası
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.6f * u); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(Color.WHITE);
        c.drawArc(cx - r - 4 * u, cy - r - 4 * u, cx + r + 4 * u, cy + r + 4 * u, -90, 360 * done, false, p);
        p.setStrokeCap(Paint.Cap.BUTT); p.setStyle(Paint.Style.FILL);
      }
      p.setColor(Color.WHITE);
      if (running) {
        c.drawRoundRect(new RectF(cx - 6 * u, cy - 7.5f * u, cx - 2 * u, cy + 7.5f * u), 2 * u, 2 * u, p);
        c.drawRoundRect(new RectF(cx + 2 * u, cy - 7.5f * u, cx + 6 * u, cy + 7.5f * u), 2 * u, 2 * u, p);
      } else {
        Path tri = new Path();
        tri.moveTo(cx - 4 * u, cy - 7 * u); tri.lineTo(cx + 7.5f * u, cy); tri.lineTo(cx - 4 * u, cy + 7 * u); tri.close();
        p.setStyle(Paint.Style.FILL_AND_STROKE); p.setStrokeWidth(3 * u); p.setStrokeJoin(Paint.Join.ROUND);
        c.drawPath(tri, p);
        p.setStyle(Paint.Style.FILL);
      }

      String[] a = msg.optString("wave").split(",");
      int bars = 34, peak = 1;
      float[] level = new float[bars];
      for (int i = 0; i < bars; i++) {
        String n = a.length >= 40 ? a[i * 40 / bars] : "30";
        level[i] = n.isEmpty() ? 0 : Integer.parseInt(n);
        peak = Math.max(peak, (int) level[i]);
      }
      float x0 = 66 * u, span = w - x0 - 18 * u, step = span / bars, thick = step * .55f;
      Path wave = new Path();
      for (int i = 0; i < bars; i++) { // komşularla yumuşatılmış, akıcı bir tepe çizgisi
        float share = (level[Math.max(0, i - 1)] + 2 * level[i] + level[Math.min(bars - 1, i + 1)]) / 4 / peak;
        float bh = (4 + (float) Math.pow(share, 1.5) * 28) * u, x = x0 + i * step;
        if (running) {
          float near = Math.max(0, 1 - Math.abs((i + .5f) / bars - done) * 8);
          bh *= 1 + near * (.35f + .2f * (float) Math.sin(now / 90.0 + i));
        }
        wave.addRoundRect(new RectF(x, cy - bh / 2, x + thick, cy + bh / 2), thick / 2, thick / 2, Path.Direction.CW);
      }
      p.setColor(0x73FFFFFF);
      c.drawPath(wave, p);
      if (on) {
        float head = x0 + done * (span - step + thick);
        c.save();
        c.clipRect(x0, 0, head, 60 * u);
        p.setColor(Color.WHITE);
        c.drawPath(wave, p);
        c.restore();
        p.setColor(Color.WHITE);
        c.drawRoundRect(new RectF(head - 1.3f * u, cy - 19 * u, head + 1.3f * u, cy + 19 * u), 1.3f * u, 1.3f * u, p);
        c.drawCircle(head, cy - 19 * u, 3.6f * u, p);
      }

      float mid = getHeight() - extra() - 14 * u;
      p.setColor(Color.WHITE); p.setTypeface(medium); p.setTextSize(11.5f * u);
      String time = length(on ? at : total);
      c.drawText(time, x0, mid + 4 * u, p);
      float after = x0 + p.measureText(time) + 8 * u;
      if (on) { // hız düğmesi: dokun, 1x / 1.5x / 2x
        p.setColor(0x40FFFFFF);
        c.drawRoundRect(new RectF(after, mid - 8 * u, after + 32 * u, mid + 8 * u), 8 * u, 8 * u, p);
        p.setColor(Color.WHITE); p.setTypeface(ui.bold); p.setTextSize(10.5f * u); p.setTextAlign(Paint.Align.CENTER);
        c.drawText(speed == 1 ? "1x" : speed == 2 ? "2x" : "1.5x", after + 16 * u, mid + 3.8f * u, p);
        p.setTextAlign(Paint.Align.LEFT);
      } else { // küçük mikrofon işareti
        Drawable mic = ui.icon(Ui.I_MIC, 0xCCFFFFFF, 13);
        mic.setBounds((int) (after - 3 * u), (int) (mid - 7 * u), (int) (after + 10 * u), (int) (mid + 6 * u));
        mic.draw(c);
        p.setStyle(Paint.Style.FILL);
      }
      if (running) postInvalidateDelayed(16);
    }

    /** Harita görünümlü konum kartı. */
    private void location(Canvas c, float w) {
      boolean live = msg.has("live"), running = live && msg.optLong("live") > System.currentTimeMillis();
      RectF card = new RectF(4 * u, 4 * u, w - 4 * u, 174 * u);
      Path clip = new Path();
      clip.addRoundRect(card, 17 * u, 17 * u, Path.Direction.CW);
      c.save(); c.clipPath(clip);
      p.setStyle(Paint.Style.FILL); p.setColor(0xFFF2EFE9); c.drawRect(card, p);
      p.setColor(0xFFCFE8C4); c.drawCircle(card.left + 36 * u, card.top + 24 * u, 34 * u, p);
      p.setColor(0xFFBFDFF5); c.drawOval(new RectF(card.right - 80 * u, card.top + 70 * u, card.right + 30 * u, card.top + 140 * u), p);
      c.save(); c.rotate(-18, card.centerX(), card.top + 60 * u);
      p.setColor(Color.WHITE);
      for (int i = -3; i <= 4; i++) c.drawRect(card.centerX() + i * 62 * u, card.top - 60 * u, card.centerX() + (i * 62 + 7) * u, card.top + 180 * u, p);
      for (int i = -1; i <= 3; i++) c.drawRect(card.left - 60 * u, card.top + i * 46 * u + 8 * u, card.right + 60 * u, card.top + i * 46 * u + 17 * u, p);
      c.restore();
      p.setColor(Color.WHITE); c.drawRect(card.left, card.top + 118 * u, card.right, card.bottom, p);
      long now = android.os.SystemClock.uptimeMillis();
      float x = card.centerX(), y = card.top + 76 * u, bob = (float) Math.sin(now / 255.0) * 3 * u;
      if (running) { // canlı: yayılan halka
        float t = now % 1600 / 1600f;
        p.setColor(0xFFFF2587); p.setAlpha((int) (110 * (1 - t))); c.drawCircle(x, y, (8 + 34 * t) * u, p);
        p.setAlpha(255);
      }
      p.setColor(0x335A003C); c.drawOval(new RectF(x - 10 * u, y - 3 * u, x + 10 * u, y + 4 * u), p);
      y += bob;
      Path pin = new Path();
      pin.moveTo(x, y);
      pin.cubicTo(x - 4 * u, y - 7 * u, x - 16 * u, y - 16 * u, x - 16 * u, y - 27 * u);
      pin.cubicTo(x - 16 * u, y - 36 * u, x - 9 * u, y - 43 * u, x, y - 43 * u);
      pin.cubicTo(x + 9 * u, y - 43 * u, x + 16 * u, y - 36 * u, x + 16 * u, y - 27 * u);
      pin.cubicTo(x + 16 * u, y - 16 * u, x + 4 * u, y - 7 * u, x, y);
      pin.close();
      p.setColor(0xFFFF2587); c.drawPath(pin, p);
      p.setColor(Color.WHITE); c.drawCircle(x, y - 27 * u, 6 * u, p);
      p.setColor(0xFF5E1243); p.setTypeface(ui.bold); p.setTextSize(14.5f * u);
      c.drawText(live ? running ? "Canlı konum" : "Canlı konum bitti" : "Konum", card.left + 13 * u, card.top + 139 * u, p);
      p.setTypeface(medium); p.setTextSize(11.5f * u); p.setColor(0xB35E1243);
      String info;
      if (running) info = (msg.optLong("live") - System.currentTimeMillis()) / 60000 + 1 + " dk daha · son: "
          + new SimpleDateFormat("HH:mm", Locale.US).format(new Date(msg.optLong("at", msg.optLong("ts"))));
      else info = (msg.optInt("acc") > 0 ? "yaklaşık " + msg.optInt("acc") + " m · " : "") + "dokun, haritada aç";
      c.drawText(info, card.left + 13 * u, card.top + 158 * u, p);
      c.restore();
      if (isShown()) postInvalidateDelayed(40);
    }

    private void file(Canvas c, float w) {
      p.setStyle(Paint.Style.FILL); p.setColor(0x26FFFFFF);
      c.drawRoundRect(new RectF(8 * u, 8 * u, w - 8 * u, 54 * u), 15 * u, 15 * u, p);
      p.setColor(Color.WHITE); c.drawCircle(31 * u, 31 * u, 18 * u, p);
      Drawable icon = ui.icon(Ui.I_FILE, 0xFFD0307F, 20);
      icon.setBounds(px(21), px(21), px(41), px(41));
      icon.draw(c);
      TextPaint t = new TextPaint(1);
      t.setColor(Color.WHITE); t.setTypeface(ui.bold); t.setTextSize(13.5f * u);
      String name = msg.optString("name", "Dosya");
      c.drawText(TextUtils.ellipsize(name, t, w - 68 * u, TextUtils.TruncateAt.MIDDLE).toString(), 56 * u, 28 * u, t);
      long size = new File(msg.optString("file")).length();
      int dot = name.lastIndexOf('.');
      String kind = dot > 0 && name.length() - dot <= 6 ? " · " + name.substring(dot + 1).toUpperCase(Locale.US) : "";
      t.setTypeface(medium); t.setTextSize(11.5f * u); t.setAlpha(210);
      c.drawText((size >= 1_000_000 ? String.format(Locale.US, "%.1f MB", size / 1e6) : Math.max(1, size / 1000) + " KB") + kind, 56 * u, 45 * u, t);
    }

    /** Mesajın altındaki tepki rozeti: benim mesajımda sağda, onunkinde solda; ikimiz de koyduysak "2". */
    void chip(Canvas c, float w, float h) {
      String sig = count + emoji, seen = chipSeen.put(msg, sig);
      long now = android.os.SystemClock.uptimeMillis();
      if (seen != null && !seen.equals(sig) && count > 0) chipPop.put(msg, now);
      if (emoji.isEmpty()) return;
      p.setTypeface(Typeface.DEFAULT); p.setTextSize(13 * u);
      float faces = p.measureText(emoji);
      p.setTypeface(ui.bold); p.setTextSize(11 * u);
      String n = count > 1 ? String.valueOf(count) : "";
      float wide = faces + 12 * u + (n.isEmpty() ? 0 : p.measureText(n) + 3 * u);
      float left = msg.optBoolean("gelen") ? 8 * u : w - 8 * u - wide;
      chipBox.set(left, h - 10 * u, left + wide, h + 11 * u);
      Long popped = chipPop.get(msg);
      float scale = 1;
      if (popped != null && now - popped < 420) {
        scale = .4f + .6f * new PathInterpolator(.2f, 1.6f, .4f, 1).getInterpolation((now - popped) / 420f);
        postInvalidateDelayed(16);
      }
      c.save(); c.scale(scale, scale, chipBox.centerX(), chipBox.centerY());
      float round = 10.5f * u;
      long since = now - glowStart;
      if (msg == glowing && since < 800) {
        if (since > 0) {
          float strength = since < 280 ? since / 280f : (800 - since) / 520f;
          p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * u); p.setColor(ui.accent);
          for (int i = 1; i <= 4; i++) {
            float o = (i * 2.4f - 1) * u;
            p.setAlpha((int) (Math.max(0, strength) * (200 - i * 40)));
            c.drawRoundRect(new RectF(chipBox.left - o, chipBox.top - o, chipBox.right + o, chipBox.bottom + o), round + o, round + o, p);
          }
          p.setAlpha(255);
        }
        postInvalidateDelayed(16);
      }
      p.setStyle(Paint.Style.FILL); p.setColor(SURF[tema]); c.drawRoundRect(chipBox, round, round, p);
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(u); p.setColor(LINE[tema]); c.drawRoundRect(chipBox, round, round, p);
      p.setStyle(Paint.Style.FILL); p.setColor(Color.BLACK); p.setTypeface(Typeface.DEFAULT); p.setTextSize(13 * u);
      c.drawText(emoji, left + 6 * u, h + 5 * u, p);
      if (!n.isEmpty()) {
        p.setColor(Ui.alpha(ui.fg, .65f)); p.setTypeface(ui.bold); p.setTextSize(11 * u);
        c.drawText(n, left + 9 * u + faces, h + 4.5f * u, p);
      }
      c.restore();
    }
  }
}
