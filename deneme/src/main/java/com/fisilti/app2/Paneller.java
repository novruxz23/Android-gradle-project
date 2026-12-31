package com.fisilti.app2;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.location.Address;
import android.location.Geocoder;
import android.net.Uri;
import android.text.TextUtils;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

/**
 * Menüler ve alt sayfalar. Ekran görüntüsü yerine gerçek görünümler: arkadaki sohbet menünün içine
 * karışmaz, yazılar canlıdır ve her şey ilk kareden itibaren animasyonla gelir.
 */
final class Paneller {
  private final MesajActivity a;
  private final Ui ui;

  Paneller(MesajActivity a) { this.a = a; ui = a.ui; }

  private int px(float v) { return ui.px(v); }

  private int soft(float t) { return ui.soft(t); }

  private GradientDrawable card(float radius) {
    GradientDrawable g = ui.grad(radius, soft(.45f), Ui.mix(ui.surf, ui.accent, .06f));
    g.setStroke(px(2), Ui.mix(ui.surf, ui.accent, .35f));
    return g;
  }

  private View tile(String icon, int color, int fill) {
    ImageView v = ui.iconView(icon, color, 19);
    v.setBackground(ui.pill(fill, 12, 0));
    v.setElevation(px(2));
    return v;
  }

  private void keyboardAway() {
    ((InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(a.input.getWindowToken(), 0);
  }

  /* ---- üç nokta menüsü ---- */
  void more() {
    a.screen(0);
    keyboardAway();
    LinearLayout box = new LinearLayout(a);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setBackground(card(26));
    box.setPadding(px(6), px(8), px(6), px(8));
    box.setElevation(px(14));
    box.setClickable(true);
    String[] icons = {Ui.I_PHONE, Ui.I_ALARM, Ui.I_SEARCH, Ui.I_USER, Ui.I_FOLDER, Ui.I_FRAME, Ui.I_BRUSH, Ui.I_HEART};
    String[] names = {"Tel Bilgi", "Alarm", "Mesajlarda ara", "Profilim", "Gönderilen dosyalar", "Çerçeveler", "Tema", "Tepki emojileri"};
    Runnable[] act = {this::phone, a::alarm, a::find, this::profile, this::files, this::frames, a::themes, this::emojis};
    for (int i = 0; i < names.length; i++) {
      Runnable r = act[i];
      LinearLayout row = new LinearLayout(a);
      row.setGravity(Gravity.CENTER_VERTICAL);
      row.setPadding(px(8), 0, px(12), 0);
      row.addView(tile(icons[i], ui.accent, soft(.8f)), px(34), px(34));
      TextView t = ui.label(names[i], 15, ui.fg, ui.semi);
      row.addView(t, Ui.lp(0, -2, px(12), 0, 0, 0));
      ((LinearLayout.LayoutParams) t.getLayoutParams()).weight = 1;
      row.addView(ui.label("›", 18, ui.accent, ui.bold));
      Ui.press(row);
      row.setOnClickListener(v -> { a.close(); r.run(); });
      box.addView(row, -1, px(43));
      ui.enter(row, 0, 16, .97f, 400, 60 + i * 40);
    }
    String version = "";
    try { version = "Fisilti2 v" + a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionCode; }
    catch (android.content.pm.PackageManager.NameNotFoundException e) { }
    box.addView(ui.center(version, 11, Ui.alpha(ui.fg, .45f), ui.medium), -1, px(22));
    a.overlay.addView(box, Ui.at(a.root.getWidth() - px(244), px(58), px(236), -2));
    box.setPivotX(px(236));
    box.setPivotY(0);
    ui.enter(box, 0, -10, .7f, 380, 0);
  }

  /* ---- mesaja uzun basınca ---- */
  void message(View bubble, int index, JSONObject m) {
    a.close();
    keyboardAway();
    int[] at = new int[2], base = new int[2];
    bubble.getLocationInWindow(at);
    a.root.getLocationInWindow(base);
    int h = bubble.getHeight();
    boolean own = !m.optBoolean("gelen");
    String text = m.optString("text");
    boolean plain = !text.isEmpty() && !m.has("img") && !m.has("voice") && !m.has("stk") && !m.has("file") && !m.has("call") && !m.has("gift") && !m.has("lat");
    int rows = 1 + (plain ? 1 : 0) + (plain && own ? 1 : 0) + (own ? 1 : 0);
    int menuHeight = px(38 + rows * 46 + (own ? 6 : 0));
    int height = a.root.getHeight() > 0 ? a.root.getHeight() : a.tall;
    int top = Math.max(px(78), Math.min(at[1] - base[1], height - h - menuHeight - px(24)));

    Bitmap shot = Bitmap.createBitmap(bubble.getWidth(), h, Bitmap.Config.ARGB_8888);
    bubble.draw(new Canvas(shot));
    a.screen(0x61000000);
    ImageView copy = new ImageView(a);
    copy.setImageBitmap(shot);
    a.overlay.addView(copy, Ui.at(at[0] - base[0], top, bubble.getWidth(), h));
    float travel = at[1] - base[1] - top; // balon şu an durduğu yerden yeni yerine süzülür
    bubble.animate().alpha(0).setStartDelay(110).setDuration(50).start(); // kopya görünür olunca gizlenir
    copy.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
      public void onViewAttachedToWindow(View v) {}
      public void onViewDetachedFromWindow(View v) { bubble.animate().cancel(); bubble.animate().setStartDelay(0); bubble.setAlpha(1); }
    });
    if (Math.abs(travel) > px(14)) glide(copy, travel, 1, 0);
    else { // yerinde duruyorsa küçük bir zıplama
      copy.setTranslationY(travel);
      copy.animate().translationY(-px(12)).scaleX(1.05f).scaleY(1.05f).setDuration(150)
          .withEndAction(() -> copy.animate().translationY(0).scaleX(1).scaleY(1).setDuration(420).setInterpolator(Ui.spring()).start()).start();
    }

    boolean left = !own;
    int anchor = left ? at[0] - base[0] : at[0] - base[0] + bubble.getWidth(); // çubuk ve menü balonun hizasında
    String mine = MesajActivity.mineOf(m);
    GridLayout rx = new GridLayout(a);
    rx.setColumnCount(8);
    rx.setBackground(bar(99));
    rx.setPadding(px(8), px(6), px(8), px(6));
    rx.setElevation(px(12));
    if (android.os.Build.VERSION.SDK_INT >= 28) { rx.setOutlineSpotShadowColor(ui.accent); rx.setOutlineAmbientShadowColor(ui.accent); }
    rx.setClickable(true);
    String[] quick = a.quick();
    for (int k = 0; k < quick.length; k++) rx.addView(choice(quick[k], k, index, mine), cell(40, 40));
    TextView plus = ui.center("+", 22, Ui.alpha(ui.fg, .6f), ui.black);
    Ui.press(plus);
    rx.addView(plus, cell(40, 40));
    ui.enter(plus, 0, 16, .3f, 380, 7 * 28);
    int barWidth = px(352);
    FrameLayout.LayoutParams spot = Ui.at(clamp(left ? anchor : anchor - barWidth, barWidth), top - px(60), barWidth, -2);
    a.overlay.addView(rx, spot);
    glide(rx, travel + px(26), .85f, 40);
    plus.setOnClickListener(v -> { // çubuk büyük ızgaraya döner
      rx.removeAllViews();
      rx.setBackground(bar(22));
      for (int k = 0; k < MORE.length; k++) rx.addView(choice(MORE[k], k, index, mine), cell(42, 38));
      int height2 = px(12 + (MORE.length + 7) / 8 * 38);
      spot.topMargin = Math.max(px(8), top - height2 - px(8));
      rx.setLayoutParams(spot);
      rx.setElevation(px(16));
      rx.bringToFront();
    });

    LinearLayout box = new LinearLayout(a);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setBackground(card(18));
    box.setElevation(px(10));
    box.setClickable(true);
    box.setPadding(0, 0, 0, px(4));
    String when = new SimpleDateFormat("EEE HH:mm", new Locale("tr")).format(new Date(m.optLong("ts")));
    TextView head = ui.center(when, 12, Ui.alpha(ui.fg, .65f), ui.semi);
    box.addView(head, -1, px(34));
    row(box, "Yanıtla", Ui.I_REPLY, ui.fg, () -> { a.close(); a.replyTo(index, false); });
    if (plain) row(box, "Kopyala", Ui.I_COPY, ui.fg, () -> {
      a.close();
      ((ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("mesaj", text));
      a.say("Kopyalandı");
      Mini.middle(a, Mini.COPY);
    });
    if (plain && own) row(box, "Düzenle", Ui.I_EDIT, ui.fg, () -> {
      a.close(); a.cancel(); a.edit = index; a.input.setText(text); a.input.setSelection(a.input.length()); a.quoteBar("Düzenle", text);
    });
    if (own) {
      View line = new View(a);
      line.setBackgroundColor(Ui.alpha(ui.accent, .18f));
      box.addView(line, -1, px(6));
      TextView[] label = new TextView[1];
      boolean[] sure = {false};
      label[0] = row(box, "Geri al", Ui.I_UNDO, 0xFFE5383B, () -> {
        if (!sure[0]) { sure[0] = true; label[0].setText("Emin misin? Tekrar dokun"); return; }
        a.close(); a.cancel();
        int[] run = a.albumRun(index); // albümün bütün fotoğrafları birlikte geri alınır
        for (int i = run == null ? index : run[0]; i < (run == null ? index + 1 : run[0] + run[1]); i++) Cop.take(a, a.bubbleAt(i));
        if (run == null) a.erase(index);
        else for (int i = run[0] + run[1] - 1; i >= run[0]; i--) a.erase(i);
        a.render();
      });
    }
    int x = clamp(left ? anchor : anchor - px(250), px(250));
    a.overlay.addView(box, Ui.at(x, top + h + px(8), px(250), -2));
    box.setPivotX(own ? px(250) : 0);
    box.setPivotY(0);
    glide(box, travel + px(34), .9f, 90);
    a.blur(true);
  }

  /** Aşağıdan yukarı yumuşakça süzülüp hafifçe yerine oturur. */
  private void glide(View v, float dy, float scale, long delay) {
    v.setTranslationY(dy);
    v.setScaleX(scale);
    v.setScaleY(scale);
    if (scale < 1) v.setAlpha(0);
    Ui.ready(v, () -> v.animate().translationY(0).scaleX(1).scaleY(1).alpha(1).setStartDelay(delay).setDuration(520)
        .setInterpolator(new android.view.animation.PathInterpolator(.22f, 1.16f, .36f, 1)).start());
  }

  private TextView row(LinearLayout box, String name, String icon, int color, Runnable r) {
    LinearLayout row = new LinearLayout(a);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(px(16), 0, px(16), 0);
    TextView t = ui.label(name, 15, color, ui.semi);
    row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
    row.addView(ui.iconView(icon, color, 19), px(22), px(22));
    Ui.press(row);
    row.setOnClickListener(v -> r.run());
    box.addView(row, -1, px(46));
    return t;
  }

  /* ---- artı menüsü ---- */
  private static final String[] MORE = "😍 😘 🤗 😎 🥹 😭 😡 🤔 🙄 😴 🤩 🥳 😅 🤣 😇 😏 👏 🙏 💪 👌 ✌️ 🤝 💖 💕 💔 ✨ 🎉 🌸 🎀 ⭐ 🍓 🧸".split(" ");

  private int clamp(int x, int width) {
    int screen = a.root.getWidth() > 0 ? a.root.getWidth() : px(392);
    return Math.max(px(8), Math.min(x, screen - width - px(8)));
  }

  private GradientDrawable bar(float radius) {
    GradientDrawable g = ui.pill(ui.surf, radius, 0);
    g.setStroke(px(1.5f), Ui.mix(ui.surf, ui.accent, .35f));
    return g;
  }

  private GridLayout.LayoutParams cell(int w, int h) {
    GridLayout.LayoutParams l = new GridLayout.LayoutParams();
    l.width = px(w);
    l.height = px(h);
    l.setMargins(px(1), 0, px(1), 0);
    return l;
  }

  /** Kısa dokunuş gönderir; basılı tutunca emoji büyür ve yarım saniyede kendiliğinden uçup patlar. */
  private TextView choice(String em, int order, int index, String mine) {
    TextView t = ui.center(em, 25, Color.BLACK, android.graphics.Typeface.DEFAULT);
    if (em.equals(mine)) t.setBackground(ui.pill(Ui.mix(ui.surf, ui.accent, .3f), 99, 0));
    boolean[] done = {false};
    java.util.function.Consumer<Boolean> fire = strong -> {
      if (done[0]) return;
      done[0] = true;
      float[] from = a.inRoot(t, t.getWidth() / 2f, t.getHeight() / 2f);
      a.close();
      a.pickReaction(index, em, from[0], from[1], strong);
    };
    Runnable held = () -> fire.accept(true);
    t.setOnTouchListener((v, e) -> {
      int action = e.getAction();
      if (action == android.view.MotionEvent.ACTION_DOWN) {
        done[0] = false;
        v.getParent().requestDisallowInterceptTouchEvent(true);
        v.animate().scaleX(1.9f).scaleY(1.9f).translationY(-px(8)).setStartDelay(0).setDuration(500)
            .setInterpolator(new android.view.animation.PathInterpolator(.2f, .9f, .3f, 1)).start();
        v.postDelayed(held, 520);
      } else if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
        v.removeCallbacks(held);
        v.animate().scaleX(1).scaleY(1).translationY(0).setStartDelay(0).setDuration(150).start();
        if (action == android.view.MotionEvent.ACTION_UP) fire.accept(false);
      }
      return true;
    });
    t.setOnClickListener(v -> fire.accept(false)); // erişilebilirlik
    ui.enter(t, 0, 16, .3f, 380, order * 28);
    return t;
  }

  private final List<LinearLayout> pills = new ArrayList<>();
  private Runnable[] pillActs;
  private int hot = -1;

  void plus() {
    a.screen(0x8C4A1030);
    keyboardAway();
    a.blur(true);
    pills.clear();
    hot = -1;
    a.overlay.setOnClickListener(v -> plusClose(null));
    String[][] rows = {{Ui.I_FILE, "Dosya", "Telefondan seç"}, {Ui.I_PIN, "Konum", "Şu an olduğun yer"}, {Ui.I_PIN, "Canlı konum", "Hareket ettikçe güncellenir"}};
    Runnable[] act = {() -> a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 5),
        a::location,
        () -> choose("📍", "Canlı konum", "Ne kadar süre paylaşılsın?",
            new String[]{"⏱️  15 dakika", "🕐  1 saat", "🌙  8 saat"}, w -> a.location(new int[]{15, 60, 480}[w]))};
    pillActs = act;
    for (int i = 0; i < 3; i++) {
      Runnable r = act[i];
      LinearLayout pill = new LinearLayout(a);
      pill.setGravity(Gravity.CENTER_VERTICAL);
      pill.setBackground(card(99));
      pill.setPadding(px(10), 0, px(14), 0);
      pill.setElevation(px(8));
      ImageView icon = ui.iconView(rows[i][0], Color.WHITE, 23);
      icon.setBackground(ui.pill(i == 0 ? Ui.mix(ui.accent, Color.BLACK, .3f) : ui.accent, 99, 0));
      pill.addView(icon, px(52), px(52));
      LinearLayout tx = new LinearLayout(a);
      tx.setOrientation(LinearLayout.VERTICAL);
      tx.addView(ui.label(rows[i][1], 16, ui.fg, ui.bold));
      tx.addView(ui.label(rows[i][2], 12, Ui.alpha(ui.fg, .65f), ui.medium), Ui.lp(-2, -2, 0, px(3), 0, 0));
      pill.addView(tx, Ui.lp(-2, -2, px(12), 0, 0, 0));
      pills.add(pill);
      pill.setOnClickListener(v -> plusClose(r));
      pill.setOnTouchListener((v, e) -> { plusTouch(e); return true; });
      FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(px(236), px(74), Gravity.BOTTOM | Gravity.RIGHT);
      l.setMargins(0, 0, px(14), px(256 - i * 86));
      a.overlay.addView(pill, l);
      ui.enter(pill, 40, 30, .6f, 380, (2 - i) * 70);
    }
  }

  /** Parmak gezerken altındaki seçenek öne çıkar; bırakınca açılır. */
  void plusTouch(android.view.MotionEvent e) {
    if (a.overlay == null || pills.isEmpty() || pills.get(0).getParent() != a.overlay) return;
    int act = e.getActionMasked(), found = -1;
    int[] at = new int[2];
    for (int i = 0; i < pills.size(); i++) {
      View v = pills.get(i);
      v.getLocationOnScreen(at);
      float x = e.getRawX() - at[0] + v.getTranslationX() - (hot == i ? -px(16) : 0), y = e.getRawY() - at[1];
      if (x > -px(20) && x < v.getWidth() + px(20) && y > -px(6) && y < v.getHeight() + px(6)) found = i;
    }
    if (act == android.view.MotionEvent.ACTION_UP) {
      if (found >= 0) plusClose(pillActs[found]); else light(-1);
    } else light(act == android.view.MotionEvent.ACTION_CANCEL ? -1 : found);
  }

  private void light(int n) {
    if (n == hot) return;
    hot = n;
    for (int i = 0; i < pills.size(); i++) {
      LinearLayout v = pills.get(i);
      boolean on = i == n;
      GradientDrawable g = card(99);
      if (on) { g = ui.grad(99, Ui.mix(ui.surf, ui.accent, .18f), Ui.mix(ui.surf, ui.accent, .5f)); g.setStroke(px(3), ui.accent); }
      v.setBackground(g);
      v.animate().scaleX(on ? 1.1f : n < 0 ? 1 : .94f).scaleY(on ? 1.1f : n < 0 ? 1 : .94f).translationX(on ? -px(16) : 0).setStartDelay(0)
          .setDuration(260).setInterpolator(Ui.spring()).start();
      v.getChildAt(0).animate().rotationBy(on ? 360 : 0).setDuration(420).start();
    }
    if (n >= 0) pills.get(n).performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
  }

  boolean plusOpen() { return a.overlay != null && !pills.isEmpty() && pills.get(0).getParent() == a.overlay; }

  /** Kapanış: seçenekler sırayla yana kayıp gider. */
  void plusClose(Runnable then) {
    if (!plusOpen()) return;
    for (int i = 0; i < pills.size(); i++) {
      View v = pills.get(i);
      v.setOnTouchListener(null);
      v.setClickable(false);
      v.animate().translationX(px(270)).translationY(px(24)).alpha(0).scaleX(.7f).scaleY(.7f).setStartDelay((2 - i) * 45).setDuration(220)
          .setInterpolator(new android.view.animation.AccelerateInterpolator()).start();
    }
    List<LinearLayout> mine = new ArrayList<>(pills);
    pills.clear();
    View layer = a.overlay;
    a.blur(false);
    a.handler.postDelayed(() -> {
      if (a.overlay != layer) return;
      a.close();
      if (then != null) then.run();
    }, 320);
  }

  /* ---- alt sayfa iskeleti ---- */
  LinearLayout sheet() { return sheet(true); }

  LinearLayout sheet(boolean animate) {
    a.screen(0x8C4A1030);
    keyboardAway();
    ScrollView sc = new ScrollView(a);
    sc.setClickable(true);
    sc.setVerticalScrollBarEnabled(false);
    GradientDrawable bg = ui.grad(0, Ui.mix(ui.surf, ui.accent, .2f), soft(.2f));
    float r = px(34);
    bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
    sc.setBackground(bg);
    sc.setClipToOutline(true);
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER_HORIZONTAL);
    col.setPadding(px(18), px(10), px(18), px(20));
    View grab = new View(a);
    grab.setBackground(ui.pill(Ui.alpha(ui.fg, .25f), 99, 0));
    col.addView(grab, Ui.lp(px(56), px(6), 0, 0, 0, px(14)));
    sc.addView(col);
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    l.topMargin = px(70);
    Surukle pull = new Surukle(a, sc, px(44), a::dismiss);
    pull.addView(sc, -1, -2);
    a.overlay.addView(pull, l);
    a.blur(true);
    if (animate) Ui.ready(sc, () -> {
      sc.setTranslationY(sc.getHeight());
      sc.animate().translationY(0).setDuration(480).setInterpolator(new android.view.animation.PathInterpolator(.18f, 1.05f, .3f, 1)).start();
      Hareket.follow(sc, 480);
    });
    return col;
  }

  /** Ekranın ortasında beliren pencere. */
  private LinearLayout popup() {
    a.screen(0x8C4A1030);
    keyboardAway();
    ScrollView sc = new ScrollView(a);
    sc.setClickable(true);
    sc.setVerticalScrollBarEnabled(false);
    GradientDrawable bg = ui.grad(34, Ui.mix(ui.surf, ui.accent, .2f), soft(.2f));
    bg.setStroke(px(2), Ui.mix(ui.surf, Color.WHITE, .7f));
    sc.setBackground(bg);
    sc.setClipToOutline(true);
    sc.setElevation(px(16));
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER_HORIZONTAL);
    col.setPadding(px(20), px(24), px(20), px(20));
    sc.addView(col);
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
    l.setMargins(px(28), px(40), px(28), px(40));
    a.overlay.addView(sc, l);
    a.blur(true);
    sc.setAlpha(0);
    Ui.ready(sc, () -> {
      sc.setScaleX(.7f); sc.setScaleY(.7f); sc.setTranslationY(px(60));
      sc.animate().alpha(1).scaleX(1).scaleY(1).translationY(0).setDuration(520).setInterpolator(Ui.spring()).start();
      Hareket.follow(sc, 520);
    });
    return col;
  }

  private void title(LinearLayout col, String title, String sub) {
    col.addView(ui.center(title, 23, ui.fg, ui.black), Ui.lp(-1, -2, 0, px(6), 0, 0));
    if (sub != null) col.addView(ui.center(sub, 13.5f, Ui.alpha(ui.accent, .95f), ui.medium), Ui.lp(-1, -2, 0, px(10), 0, 0));
  }

  private TextView link(String s, Runnable r) {
    TextView t = ui.center(s, 14.5f, ui.accent, ui.bold);
    t.setPadding(0, px(14), 0, px(6));
    t.setOnClickListener(v -> r.run());
    return t;
  }

  /* ---- uygulamanın renklerinde seçim penceresi ---- */
  void choose(String emoji, String title, String sub, String[] rows, java.util.function.IntConsumer pick) {
    LinearLayout col = sheet();
    TextView badge = ui.center(emoji, 32, Color.BLACK, ui.bold);
    badge.setBackground(ui.pill(soft(.35f), 99, 0));
    badge.setElevation(px(5));
    col.addView(badge, Ui.lp(px(70), px(70), 0, 0, 0, 0));
    title(col, title, sub);
    for (int i = 0; i < rows.length; i++) {
      int n = i;
      TextView row = ui.center(rows[i], 16.5f, Color.WHITE, ui.bold);
      GradientDrawable g = ui.grad(99, Ui.mix(ui.accent, Color.WHITE, .32f), ui.accent);
      g.setStroke(px(2), 0x80FFFFFF);
      row.setBackground(g);
      row.setElevation(px(4));
      Ui.press(row);
      row.setOnClickListener(v -> { a.close(); pick.accept(n); });
      col.addView(row, Ui.lp(-1, px(54), px(6), px(i == 0 ? 18 : 10), px(6), 0));
      ui.enter(row, 0, 24, .8f, 420, 80 + i * 70);
    }
    col.addView(link("Vazgeç", a::close), -1, -2);
    ui.enter(badge, 0, 20, .4f, 480, 40);
  }

  /* ---- profil ---- */
  void profile() {
    LinearLayout col = sheet();
    TextView heart = ui.center("💗", 30, Color.BLACK, ui.bold);
    heart.setBackground(ui.pill(soft(.35f), 18, 0));
    heart.setElevation(px(5));
    col.addView(heart, px(60), px(60));
    FrameLayout photo = new FrameLayout(a);
    GradientDrawable ring = ui.pill(Ui.mix(ui.surf, ui.accent, .25f), 99, 0);
    ring.setStroke(px(4), ui.accent);
    photo.setBackground(ring);
    Bitmap me = a.round();
    if (me == null) photo.addView(ui.iconView(Ui.I_CAM, ui.accent, 36), -1, -1);
    else {
      ImageView v = new ImageView(a);
      v.setImageBitmap(me);
      v.setPadding(px(6), px(6), px(6), px(6));
      photo.addView(v, -1, -1);
    }
    photo.setOnClickListener(v -> a.startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 4));
    Ui.press(photo);
    col.addView(photo, Ui.lp(px(130), px(130), 0, px(14), 0, 0));
    title(col, "Profilin", "Karşındaki seni bu ad ve fotoğrafla görür.");
    EditText name = ui.field("Adın");
    name.setGravity(Gravity.CENTER);
    name.setText(a.getSharedPreferences("mesaj", 0).getString("name", ""));
    name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(24)});
    col.addView(name, Ui.lp(-1, px(55), 0, px(18), 0, 0));
    TextView save = ui.primary("Kaydet");
    save.setOnClickListener(v -> {
      a.getSharedPreferences("mesaj", 0).edit().putString("name", name.getText().toString().trim()).apply();
      a.publishProfile();
      keyboardAway();
      a.close();
      a.say("Kaydedildi");
      Mini.middle(a, Mini.SAVE);
    });
    col.addView(save, Ui.lp(-1, px(58), 0, px(14), 0, 0));
    if (a.getSharedPreferences("mesaj", 0).getString("oda", null) == null)
      col.addView(link("💞 Sevgilinle eşleş", () -> { a.close(); a.openPairing(); }), -1, -2);
    col.addView(link("Vazgeç", a::close), -1, -2);
    ui.enter(photo, 0, 30, .6f, 450, 120);
  }

  /* ---- karşıdakine takma ad (yalnız sende görünür) ---- */
  void nickname() {
    LinearLayout col = sheet();
    SharedPreferences sp = a.getSharedPreferences("mesaj", 0);
    FrameLayout photo = avatar(a.peerRound());
    col.addView(photo, Ui.lp(px(110), px(110), 0, 0, 0, 0));
    title(col, "Takma ad", a.realName() + " için bir takma ad yaz. Sadece sen görürsün.");
    EditText name = ui.field(a.realName());
    name.setGravity(Gravity.CENTER);
    name.setText(sp.getString("nick", ""));
    name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(30)});
    col.addView(name, Ui.lp(-1, px(55), 0, px(18), 0, 0));
    java.util.function.Consumer<String> save = v -> {
      sp.edit().putString("nick", v).apply();
      keyboardAway();
      a.close();
      a.header();
      a.render();
    };
    TextView ok = ui.primary("Kaydet");
    ok.setOnClickListener(v -> save.accept(name.getText().toString().trim()));
    col.addView(ok, Ui.lp(-1, px(58), 0, px(14), 0, 0));
    if (!sp.getString("nick", "").isEmpty()) col.addView(link("Takma adı kaldır", () -> save.accept("")), -1, -2);
    col.addView(link("Vazgeç", a::close), -1, -2);
    ui.enter(photo, 0, 30, .6f, 450, 100);
  }

  private FrameLayout avatar(Bitmap bm) {
    FrameLayout photo = new FrameLayout(a);
    GradientDrawable ring = ui.pill(Ui.mix(ui.surf, ui.accent, .25f), 99, 0);
    ring.setStroke(px(4), ui.accent);
    photo.setBackground(ring);
    if (bm == null) photo.addView(ui.iconView(Ui.I_CAM, ui.accent, 34), -1, -1);
    else {
      ImageView v = new ImageView(a);
      v.setImageBitmap(bm);
      v.setPadding(px(6), px(6), px(6), px(6));
      photo.addView(v, -1, -1);
    }
    return photo;
  }

  /* ---- ilk giriş: önce ad, sonra fotoğraf ---- */
  void welcome() {
    LinearLayout col = popup();
    title(col, "Hoş geldin", "Sohbette görünecek adını yaz.");
    EditText name = ui.field("Adın");
    name.setGravity(Gravity.CENTER);
    name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(24)});
    col.addView(name, Ui.lp(-1, px(55), 0, px(18), 0, 0));
    TextView go = ui.primary("Devam");
    go.setOnClickListener(v -> {
      String n = name.getText().toString().trim();
      if (n.isEmpty()) return;
      a.getSharedPreferences("mesaj", 0).edit().putString("name", n).apply();
      a.publishProfile();
      keyboardAway();
      welcomePhoto();
    });
    col.addView(go, Ui.lp(-1, px(58), 0, px(14), 0, 0));
  }

  void welcomePhoto() {
    LinearLayout col = popup();
    a.welcoming = true; // sheet() önceki pencereyi kapatırken bayrağı sıfırlar
    SharedPreferences sp = a.getSharedPreferences("mesaj", 0);
    Bitmap me = a.round();
    title(col, "Merhaba " + sp.getString("name", ""), "İstersen bir fotoğraf ekle. Sonra da ekleyebilirsin.");
    FrameLayout photo = avatar(me);
    Runnable choose = () -> a.startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 4);
    photo.setOnClickListener(v -> choose.run());
    Ui.press(photo);
    col.addView(photo, Ui.lp(px(130), px(130), 0, px(14), 0, 0));
    Runnable done = () -> { a.welcoming = false; sp.edit().putBoolean("welcomed", true).apply(); a.close(); };
    TextView main = ui.primary(me == null ? "Fotoğraf seç" : "Bitti");
    main.setOnClickListener(v -> { if (me == null) choose.run(); else done.run(); });
    col.addView(main, Ui.lp(-1, px(58), 0, px(18), 0, 0));
    col.addView(link(me == null ? "Şimdi değil" : "Başka fotoğraf seç", me == null ? done : choose), -1, -2);
    ui.enter(photo, 0, 30, .6f, 450, 100);
  }

  /* ---- gönderilen dosyalar ---- */
  void files() {
    LinearLayout col = sheet();
    title(col, "Gönderilen dosyalar", null);
    GridLayout grid = new GridLayout(a);
    grid.setColumnCount(3);
    int cell = (a.root.getWidth() - px(36)) / 3 - px(8), n = 0;
    for (int i = a.list.length() - 1; i >= 0 && n < 90; i--) {
      JSONObject m = a.list.optJSONObject(i);
      if (!m.has("img") && !m.has("file")) continue;
      View v;
      if (m.has("img")) {
        ImageView img = new ImageView(a);
        img.setImageBitmap(a.small(m.optString("img"), cell));
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setBackground(ui.pill(soft(.3f), 16, 0));
        img.setClipToOutline(true);
        v = img;
        v.setOnClickListener(z -> { if (m.has("vid")) a.watch(m.optString("vid"), m.optBoolean("ayna")); else Goruntule.photo(a, m.optString("img")); });
      } else {
        TextView t = ui.center("📄\n" + m.optString("name"), 12, ui.fg, ui.semi);
        t.setMaxLines(4);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setBackground(ui.pill(soft(.3f), 16, 0));
        t.setPadding(px(8), 0, px(8), 0);
        v = t;
        v.setOnClickListener(z -> a.download(m));
      }
      Ui.press(v);
      GridLayout.LayoutParams l = new GridLayout.LayoutParams();
      l.width = l.height = cell;
      l.setMargins(px(4), px(4), px(4), px(4));
      grid.addView(v, l);
      ui.enter(v, 0, 20, .6f, 380, Math.min(n++, 14) * 35);
    }
    if (n == 0) col.addView(ui.center("Henüz gönderilen dosya yok 📁", 14, Ui.alpha(ui.fg, .7f), ui.semi), Ui.lp(-1, px(110), 0, 0, 0, 0));
    else col.addView(grid, Ui.lp(-2, -2, 0, px(14), 0, 0));
    col.addView(link("Kapat", a::close), -1, -2);
  }

  /* ---- çerçeveler ---- */
  void frames() {
    LinearLayout col = sheet();
    title(col, "Çerçeveler", null);
    SharedPreferences sp = a.getSharedPreferences("mesaj", 0);
    Bitmap me = a.round();
    android.graphics.drawable.Drawable empty = ui.pill(Ui.mix(ui.surf, ui.accent, .3f), 99, 0);

    // kime: kendime mi, sevgilime mi
    boolean[] theirs = {false};
    Bitmap them = a.peerRound();
    LinearLayout whom = new LinearLayout(a);
    whom.setBackground(ui.pill(soft(.5f), 99, 0));
    whom.setPadding(px(4), px(4), px(4), px(4));
    TextView[] tabs = {ui.center("Benim çerçevem", 14, ui.fg, ui.bold), ui.center("Sevgilim için 💝", 14, ui.fg, ui.bold)};
    for (TextView tab : tabs) whom.addView(tab, new LinearLayout.LayoutParams(0, px(40), 1));
    col.addView(whom, Ui.lp(-1, -2, 0, px(10), 0, 0));

    // sahne: bulanık sohbet üstünde büyük fotoğraf
    FrameLayout stage = new FrameLayout(a);
    stage.setClipToOutline(true);
    LinearLayout chat = new LinearLayout(a);
    chat.setOrientation(LinearLayout.VERTICAL);
    chat.setAlpha(.45f);
    chat.setPadding(px(18), px(12), px(18), px(12));
    String[] lines = {"Seni çok seviyorum 💕", "Ben daha çok 🥹", "Özledim seni", "Bebeğimmm 🎀"};
    for (int i = 0; i < lines.length; i++) {
      TextView bubble = ui.label(lines[i], 13.5f, Color.WHITE, ui.semi);
      bubble.setBackground(ui.pill(ui.accent, 18, 0));
      bubble.setPadding(px(13), px(8), px(13), px(8));
      LinearLayout.LayoutParams l = Ui.lp(-2, -2, 0, px(5), 0, px(5));
      l.gravity = i % 2 == 1 ? Gravity.END : Gravity.START;
      chat.addView(bubble, l);
    }
    stage.addView(chat, -1, -1);
    FrameLayout big = new FrameLayout(a);
    stage.addView(big, new FrameLayout.LayoutParams(-1, px(190), Gravity.TOP));
    TextView who = ui.center(sp.getString("name", ""), 17, ui.fg, ui.black);
    who.setShadowLayer(8, 0, 0, ui.surf);
    FrameLayout.LayoutParams wl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    wl.bottomMargin = px(10);
    stage.addView(who, wl);
    col.addView(stage, Ui.lp(-1, px(215), 0, px(10), 0, px(10)));

    GridLayout grid = new GridLayout(a);
    grid.setColumnCount(3);
    int cell = (a.root.getWidth() - px(36)) / 3 - px(8);
    View[] tiles = new View[Cerceve.NAMES.length];
    java.util.function.IntConsumer show = n -> {
      int[] bg = {0, 0, 0xFFFFF1C2, 0xFFE6D6FF, 0xFFFFE3EC, 0, 0, 0, 0, 0xFFD6EFFF, 0xFFFFDCC7, 0xFFE6D6FF, 0, 0xFFD6EFFF, 0xFFFFF1C2, 0, 0xFFE6D6FF,
          0xFFF3DCEB, 0xFFFFC9E0, 0, 0xFFFFE3EC, 0xFFFFD6E8, 0xFFCFE3FF, 0xFFFFD5DA, 0, 0xFFC9D6EE, 0xFFFFF1C2};
      stage.setBackground(ui.pill(bg[n] == 0 || ui.dark ? soft(.45f) : bg[n], 26, 0));
      big.removeAllViews();
      FrameLayout face = Cerceve.around(a, theirs[0] ? them : me, empty, px(104), n);
      big.addView(face, new FrameLayout.LayoutParams(Cerceve.side(px(104)), Cerceve.side(px(104)), Gravity.CENTER));
      ui.enter(face, 0, 0, .7f, 450, 0);
      for (int i = 0; i < tiles.length; i++) {
        if (tiles[i] == null) continue;
        GradientDrawable g = ui.pill(soft(i == n ? .9f : .55f), 20, 0);
        g.setStroke(px(i == n ? 3 : 1), i == n ? ui.accent : Color.WHITE);
        tiles[i].setBackground(g);
      }
    };
    for (int k = 0; k < Cerceve.NAMES.length; k++) {
      int n = k;
      if (n == Cerceve.REMOVED) continue;
      LinearLayout tile = new LinearLayout(a);
      tile.setOrientation(LinearLayout.VERTICAL);
      tile.setGravity(Gravity.CENTER_HORIZONTAL);
      tile.addView(Cerceve.around(a, me, empty, px(48), n), Cerceve.side(px(48)), Cerceve.side(px(48)));
      tile.addView(ui.center(Cerceve.NAMES[n], 11.5f, ui.fg, ui.bold), -1, -2);
      tile.setPadding(0, px(4), 0, px(8));
      tiles[n] = tile;
      Ui.press(tile);
      tile.setOnClickListener(v -> {
        if (theirs[0]) {
          sp.edit().putInt("giftFrame", n).putLong("giftTs", System.currentTimeMillis()).apply();
          a.say("Sevgiline gönderildi 💝");
        } else sp.edit().putInt("frame", n).apply();
        a.publishProfile();
        a.header();
        show.accept(n);
        float[] at = a.inRoot(v, v.getWidth() / 2f, v.getHeight() * .3f);
        Mini.play(a, theirs[0] ? Mini.HEART : Mini.SPARKLE, at[0], at[1]);
      });
      GridLayout.LayoutParams l = new GridLayout.LayoutParams();
      l.width = cell;
      l.height = -2;
      l.setMargins(px(4), px(4), px(4), px(4));
      grid.addView(tile, l);
      ui.enter(tile, 0, 24, .7f, 420, Math.min(k, 9) * 40);
    }
    java.util.function.Consumer<Boolean> choose = other -> {
      theirs[0] = other;
      for (int i = 0; i < 2; i++) {
        boolean on = (i == 1) == other;
        tabs[i].setTextColor(on ? Color.WHITE : ui.fg);
        tabs[i].setBackground(on ? ui.pill(ui.accent, 99, 0) : null);
      }
      for (View tile : tiles) {
        if (tile == null) continue;
        FrameLayout box = (FrameLayout) ((LinearLayout) tile).getChildAt(0);
        if (box.getChildAt(0) instanceof ImageView) ((ImageView) box.getChildAt(0)).setImageBitmap(other ? them : me);
      }
      JSONObject p = a.sync == null ? null : a.sync.peerProfile();
      int now = !other ? sp.getInt("frame", 0) : p != null ? p.optInt("frame") : sp.getInt("giftFrame", 0);
      who.setText(other ? a.peerName() : sp.getString("name", ""));
      show.accept(Math.max(0, Math.min(Cerceve.NAMES.length - 1, now)));
    };
    tabs[0].setOnClickListener(v -> choose.accept(false));
    tabs[1].setOnClickListener(v -> choose.accept(true));
    choose.accept(false);
    col.addView(grid, -2, -2);
    TextView ok = ui.primary("Tamam");
    ok.setOnClickListener(v -> a.close());
    col.addView(ok, Ui.lp(-1, px(56), 0, px(10), 0, 0));
  }

  /* ---- tepki emojileri (web'deki ekran) ---- */
  private static final String[][] CATS = {
      {"💗 Kalpler", "💗 ❤️ 🧡 💛 💚 💙 💜 🩷 🤍 🖤 💖 💕 💞 💓 💘 💝 💔 🫶 😍 🥰 😘 💋"},
      {"😊 Yüzler", "😂 🤣 😊 😇 🥹 😏 😎 🤩 🥳 😮 😢 😭 😡 🤔 🙄 😴 🥺 😌 😅 🤗 🫠 😜 😋 😱"},
      {"👍 Eller", "👍 👏 🙏 💪 👌 ✌️ 🤝 🤞 👋 🤟 🫰 🙌 🤙 ✋ 🫡 👎"},
      {"🎉 Eğlence", "🔥 ✨ 🎉 🎀 ⭐ 🍓 🧸 🌈 🎈 🎂 🍫 🍭 🧁 ☕ 🎁 💎 👑 🦄"},
      {"🌸 Doğa", "🌸 🌹 🌷 🌻 🍀 🦋 🐱 🐶 🐰 🐼 🐻 🦊 🐥 🌙 ☀️ 🌊"}};

  private GradientDrawable flat(int color, float radius) { return ui.pill(color, radius, 0); }

  private void pop(View v) {
    v.setScaleX(1.6f);
    v.setScaleY(1.6f);
    v.animate().scaleX(1).scaleY(1).setStartDelay(0).setDuration(340).setInterpolator(Ui.spring()).start();
  }

  /** Tepki seçimi: arkada bulanık sohbet, ortada gerçek mesajdaki gibi önizleme, altta sade çekmece. */
  void emojis() {
    a.screen(0x8A12060C);
    keyboardAway();
    a.blur(true);
    a.overlay.setOnClickListener(null);
    android.content.SharedPreferences sp = a.getSharedPreferences("mesaj", 0);
    boolean night = Color.luminance(ui.surf) < .2f;
    int paper = night ? ui.surf : Color.WHITE, faint = Ui.alpha(ui.fg, .07f);
    int[] target = {0}; // 0..6 hızlı tepki, 7 çift dokunma

    LinearLayout all = new LinearLayout(a);
    all.setOrientation(LinearLayout.VERTICAL);
    a.overlay.addView(all, -1, -1);

    FrameLayout top = new FrameLayout(a);
    all.addView(top, new LinearLayout.LayoutParams(-1, 0, 1));
    TextView done = ui.center("Bitti", 15, Color.WHITE, ui.bold);
    done.setBackground(flat(0x33FFFFFF, 99));
    done.setOnClickListener(v -> a.close());
    Ui.press(done);
    FrameLayout.LayoutParams dl = new FrameLayout.LayoutParams(px(72), px(38), Gravity.TOP | Gravity.RIGHT);
    dl.setMargins(0, px(14), px(14), 0);
    top.addView(done, dl);

    LinearLayout scene = new LinearLayout(a);
    scene.setOrientation(LinearLayout.VERTICAL);
    scene.setClipChildren(false);
    scene.setPadding(px(14), 0, px(14), 0);
    top.addView(scene, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL));
    LinearLayout bar = new LinearLayout(a);
    bar.setGravity(Gravity.CENTER);
    bar.setBackground(flat(paper, 99));
    bar.setElevation(px(10));
    bar.setPadding(px(5), px(5), px(5), px(5));
    TextView[] slots = new TextView[8];
    for (int i = 0; i < 7; i++) {
      slots[i] = ui.center("", 24, Color.BLACK, Typeface.DEFAULT);
      bar.addView(slots[i], px(42), px(42));
    }
    scene.addView(bar, -2, -2);
    FrameLayout msg = new FrameLayout(a);
    msg.setClipChildren(false);
    TextView sample = ui.label("Seni çok seviyorum 💕", 16.5f, Color.WHITE, ui.semi);
    sample.setBackground(flat(ui.accent, 22));
    sample.setPadding(px(16), px(11), px(16), px(11));
    FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-2, -2);
    sl.bottomMargin = px(22);
    msg.addView(sample, sl);
    slots[7] = ui.center("", 19, Color.BLACK, Typeface.DEFAULT);
    slots[7].setElevation(px(3));
    FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(px(44), px(34), Gravity.BOTTOM | Gravity.RIGHT);
    cl.rightMargin = px(10);
    cl.bottomMargin = px(2);
    msg.addView(slots[7], cl);
    LinearLayout.LayoutParams ml = Ui.lp(-2, -2, 0, px(10), 0, 0);
    scene.addView(msg, ml);
    TextView hint = ui.label("", 13, 0xCCFFFFFF, ui.semi);
    scene.addView(hint, Ui.lp(-2, -2, px(6), px(8), 0, 0));

    LinearLayout drawer = new LinearLayout(a);
    drawer.setOrientation(LinearLayout.VERTICAL);
    drawer.setClickable(true);
    GradientDrawable sheetBg = new GradientDrawable();
    sheetBg.setColor(paper);
    float r = px(28);
    sheetBg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
    drawer.setBackground(sheetBg);
    drawer.setElevation(px(20));
    int tallest = Math.round(a.root.getHeight() * .56f);
    all.addView(drawer, new LinearLayout.LayoutParams(-1, tallest));
    all.addOnLayoutChangeListener((v, l, t, right, b, ol, ot, or, ob) -> { // klavye açılınca çekmece sığsın
      int h = Math.min(tallest, b - t);
      if (drawer.getLayoutParams().height != h) {
        drawer.getLayoutParams().height = h;
        drawer.post(drawer::requestLayout);
      }
    });

    LinearLayout tabs = new LinearLayout(a);
    tabs.setPadding(px(10), px(10), px(10), 0);
    drawer.addView(tabs, -1, -2);
    ScrollView sc = new ScrollView(a);
    sc.setVerticalScrollBarEnabled(false);
    drawer.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1));
    LinearLayout body = new LinearLayout(a);
    body.setOrientation(LinearLayout.VERTICAL);
    body.setPadding(px(10), px(6), px(10), px(18));
    sc.addView(body);

    Runnable paint = () -> {
      String[] q = a.quick();
      for (int i = 0; i < 7; i++) {
        slots[i].setText(q[i]);
        slots[i].setBackground(target[0] == i ? flat(Ui.alpha(ui.accent, .22f), 99) : null);
      }
      slots[7].setText(sp.getString("dbl", "💗"));
      GradientDrawable chip = flat(paper, 99);
      chip.setStroke(px(target[0] == 7 ? 2.5f : 1), target[0] == 7 ? ui.accent : Ui.alpha(ui.fg, .12f));
      slots[7].setBackground(chip);
      hint.setText(target[0] == 7 ? "Çift dokununca bu tepki gider" : (target[0] + 1) + ". tepkiyi değiştiriyorsun");
    };
    for (int i = 0; i < 8; i++) {
      int n = i;
      slots[i].setOnClickListener(v -> { target[0] = n; paint.run(); pop(v); });
    }
    java.util.function.Consumer<String> assign = em -> {
      int at = target[0];
      if (at == 7) sp.edit().putString("dbl", em).apply();
      else {
        String[] q = a.quick();
        q[at] = em;
        sp.edit().putString("quick", String.join(" ", q)).apply();
        if (at < 6) target[0] = at + 1;
      }
      paint.run();
      pop(slots[at]);
    };

    GridLayout grid = new GridLayout(a);
    grid.setColumnCount(7);
    int cell = (a.root.getWidth() - px(20)) / 7;
    body.addView(grid, -2, -2);
    LinearLayout[] names = new LinearLayout[CATS.length];
    java.util.function.IntConsumer show = cat -> {
      for (int i = 0; i < names.length; i++) {
        names[i].getChildAt(0).setAlpha(i == cat ? 1 : .45f);
        names[i].getChildAt(1).animate().scaleX(i == cat ? 1 : 0).setDuration(220).start();
      }
      grid.removeAllViews();
      String[] list = CATS[cat][1].split(" ");
      for (int k = 0; k < list.length; k++) {
        String em = list[k];
        TextView t = ui.center(em, 28, Color.BLACK, Typeface.DEFAULT);
        Ui.press(t);
        t.setOnClickListener(v -> assign.accept(em));
        GridLayout.LayoutParams l = new GridLayout.LayoutParams();
        l.width = cell;
        l.height = px(50);
        grid.addView(t, l);
        ui.enter(t, 0, 8, .6f, 280, (k % 7) * 22 + (k / 7) * 34);
      }
    };
    for (int i = 0; i < CATS.length; i++) {
      int n = i;
      LinearLayout tab = new LinearLayout(a);
      tab.setOrientation(LinearLayout.VERTICAL);
      tab.setGravity(Gravity.CENTER_HORIZONTAL);
      tab.addView(ui.center(CATS[i][0].substring(0, CATS[i][0].indexOf(' ')), 21, Color.BLACK, Typeface.DEFAULT), px(48), px(34));
      View line = new View(a);
      line.setBackground(flat(ui.accent, 99));
      tab.addView(line, px(24), px(3));
      tab.setOnClickListener(v -> show.accept(n));
      names[i] = tab;
      tabs.addView(tab, new LinearLayout.LayoutParams(0, -2, 1));
    }

    LinearLayout own = new LinearLayout(a);
    own.setGravity(Gravity.CENTER_VERTICAL);
    EditText input = new EditText(a);
    input.setHint("Başka emoji yaz…");
    input.setSingleLine();
    input.setTextSize(0, 15 * ui.u);
    input.setTextColor(ui.fg);
    input.setHintTextColor(Ui.alpha(ui.fg, .45f));
    input.setBackground(flat(faint, 99));
    input.setPadding(px(16), 0, px(16), 0);
    own.addView(input, new LinearLayout.LayoutParams(0, px(44), 1));
    TextView add = ui.center("Ekle", 14.5f, ui.accent, ui.bold);
    add.setOnClickListener(v -> {
      String s = input.getText().toString().trim();
      if (s.isEmpty() || s.codePointAt(0) < 0x2190) { a.say("Bir emoji yaz"); return; }
      java.text.BreakIterator one = java.text.BreakIterator.getCharacterInstance();
      one.setText(s);
      String em = s.substring(0, one.next());
      if (em.length() > 12 || em.contains(" ")) { a.say("Bir emoji yaz"); return; }
      assign.accept(em);
      input.setText("");
    });
    own.addView(add, px(58), px(44));
    body.addView(own, Ui.lp(-1, -2, 0, px(10), 0, 0));

    body.addView(ui.label("Patlama animasyonu", 13, Ui.alpha(ui.fg, .55f), ui.bold), Ui.lp(-1, -2, px(6), px(18), 0, px(8)));
    HorizontalScrollView side = new HorizontalScrollView(a);
    side.setHorizontalScrollBarEnabled(false);
    LinearLayout effects = new LinearLayout(a);
    side.addView(effects);
    body.addView(side, -1, -2);
    TextView[] cards = new TextView[Patlama.FX.length];
    Runnable mark = () -> {
      for (int i = 0; i < cards.length; i++) {
        boolean on = Patlama.FX[i][0].equals(Patlama.chosen(a));
        cards[i].setTextColor(on ? Color.WHITE : ui.fg);
        cards[i].setBackground(flat(on ? ui.accent : faint, 99));
      }
    };
    for (int i = 0; i < cards.length; i++) {
      String[] fx = Patlama.FX[i];
      cards[i] = ui.center(fx[1] + "  " + fx[2], 13.5f, ui.fg, ui.semi);
      cards[i].setPadding(px(15), 0, px(15), 0);
      Ui.press(cards[i]);
      cards[i].setOnClickListener(v -> {
        sp.edit().putString("boom", fx[0]).apply();
        mark.run();
        float[] at = a.inRoot(sample, sample.getWidth() / 2f, sample.getHeight() / 2f);
        Patlama.burst(a, at[0], at[1], sp.getString("dbl", "💗"));
      });
      effects.addView(cards[i], Ui.lp(-2, px(40), 0, 0, px(8), 0));
    }
    TextView reset = ui.center("Varsayılana dön", 13.5f, Ui.alpha(ui.fg, .55f), ui.semi);
    reset.setPadding(0, px(14), 0, px(2));
    reset.setOnClickListener(v -> {
      sp.edit().remove("quick").remove("dbl").remove("boom").apply();
      target[0] = 0;
      paint.run();
      mark.run();
    });
    body.addView(reset, -1, -2);
    paint.run();
    mark.run();
    show.accept(0);

    scene.setAlpha(0);
    drawer.setTranslationY(a.root.getHeight() * .6f);
    Ui.ready(drawer, () -> {
      drawer.animate().translationY(0).setStartDelay(0).setDuration(440)
          .setInterpolator(new android.view.animation.DecelerateInterpolator(2.2f)).start();
      Hareket.follow(drawer, 440);
      scene.setAlpha(1);
      ui.enter(bar, 0, 26, .5f, 460, 130);
      ui.enter(msg, -40, 0, .8f, 420, 60);
    });
  }

  /* ---- karşının telefonu: konum, pil ---- */
  private TextView place, battery;
  private Liquid liquid;
  private TextView mapText;
  private View phonePage;
  private String geocoded = "";

  void phone() {
    a.screen(0x804A1030);
    keyboardAway();
    a.blur(true);
    FrameLayout page = new FrameLayout(a);
    phonePage = page;
    page.setOnClickListener(v -> a.close());
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER_HORIZONTAL);
    col.setPadding(px(18), px(14), px(18), px(14));

    LinearLayout box = new LinearLayout(a);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setBackground(card(34));
    box.setPadding(px(14), px(18), px(14), px(14));
    box.setElevation(px(14));
    box.setClickable(true);
    TextView title = ui.center("📍 Konum:", 24, ui.fg, ui.black);
    box.addView(title);
    place = ui.center("—", 15, ui.fg, ui.bold);
    place.setBackground(ui.pill(soft(.75f), 18, ui.line));
    place.setPadding(px(12), px(10), px(12), px(10));
    box.addView(place, Ui.lp(-1, -2, px(8), px(10), px(8), 0));
    FrameLayout bar = new FrameLayout(a);
    liquid = new Liquid();
    bar.addView(liquid, -1, -1);
    battery = ui.center("⚡ Şarj: —", 24, Color.WHITE, ui.black);
    battery.setShadowLayer(8, 0, 3, Ui.alpha(ui.fg, .7f));
    bar.addView(battery, -1, -1);
    box.addView(bar, Ui.lp(-1, px(78), 0, px(16), 0, 0));
    TextView status = ui.center("", 12.5f, ui.fg, ui.semi);
    box.addView(status, Ui.lp(-1, -2, 0, px(6), 0, px(12)));

    LinearLayout map = new LinearLayout(a);
    map.setOrientation(LinearLayout.VERTICAL);
    map.setBackground(ui.pill(soft(.35f), 26, ui.line));
    map.setPadding(px(10), px(12), px(10), px(10));
    LinearLayout head = new LinearLayout(a);
    head.setGravity(Gravity.CENTER_VERTICAL);
    head.addView(ui.label("📍 Konum", 16, ui.fg, ui.black), new LinearLayout.LayoutParams(0, -2, 1));
    head.addView(ui.label("dokun, haritada aç", 11.5f, Ui.alpha(ui.fg, .65f), ui.semi));
    map.addView(head, Ui.lp(-1, -2, px(6), 0, px(6), px(10)));
    FrameLayout view = new FrameLayout(a);
    view.addView(new Map(), -1, -1);
    mapText = ui.center("", 13, 0xFF7A1D4A, ui.bold);
    mapText.setPadding(px(10), 0, px(10), px(12));
    FrameLayout.LayoutParams ml = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    view.addView(mapText, ml);
    map.addView(view, -1, px(176));
    TextView google = ui.center("Google Haritalar ↗", 13, Color.WHITE, ui.bold);
    google.setBackground(ui.pill(0xFF1A73E8, 99, 0));
    map.addView(google, Ui.lp(-1, px(40), 0, px(8), 0, 0));
    View.OnClickListener openMap = v -> {
      JSONObject t = tel();
      if (t == null || !t.has("lat")) { a.say("Henüz konum gelmedi"); return; }
      String p = t.optDouble("lat") + "," + t.optDouble("lon");
      try { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + p + "?q=" + p))); }
      catch (ActivityNotFoundException e) { a.say("Harita uygulaması yok"); }
    };
    map.setOnClickListener(openMap);
    google.setOnClickListener(openMap);
    Ui.press(map);
    box.addView(map, -1, -2);
    col.addView(box, -1, -2);

    ImageView x = ui.iconView(Ui.I_X, Color.WHITE, 26);
    GradientDrawable xg = ui.pill(ui.accent, 99, 0);
    xg.setStroke(px(3), 0xD9FFFFFF);
    x.setBackground(xg);
    x.setOnClickListener(v -> a.close());
    col.addView(x, Ui.lp(px(62), px(62), 0, px(16), 0, 0));
    ScrollView sc = new ScrollView(a);
    sc.addView(col);
    sc.setVerticalScrollBarEnabled(false);
    sc.setClipChildren(false);
    page.addView(sc, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
    a.overlay.addView(page, -1, -1);

    page.setAlpha(0);
    Ui.ready(page, () -> {
      page.setAlpha(1);
      sc.setScaleX(.75f); sc.setScaleY(.75f); sc.setTranslationY(px(70));
      sc.animate().scaleX(1).scaleY(1).translationY(0).setDuration(520).setInterpolator(Ui.spring()).start();
      Hareket.follow(sc, 520);
    });
    View[] parts = {title, place, bar, map, x};
    for (int i = 0; i < parts.length; i++) ui.enter(parts[i], 0, 40, .75f, 600, 250 + i * 130);
    geocoded = "";
    refreshPhone(status);
  }

  private JSONObject tel() {
    JSONObject t = a.sync.pp.optJSONObject("tel");
    if (t != null) return t;
    try { return new JSONObject(a.getSharedPreferences("mesaj", 0).getString("karsi", "")); } catch (JSONException e) { return null; }
  }

  private void refreshPhone(TextView status) {
    if (phonePage.getParent() == null) return;
    JSONObject t = tel();
    if (t == null) {
      status.setText("Henüz bilgi gelmedi");
      mapText.setText("Henüz konum gelmedi");
    } else {
      long age = System.currentTimeMillis() - t.optLong("ts", 0);
      String seen = age < 30000 ? "Şimdi güncel 💚" : "Son görülme: " + new SimpleDateFormat("d MMMM HH:mm", new Locale("tr")).format(new Date(t.optLong("ts")));
      status.setText(seen + (t.has("m") ? "\n" + t.optString("m") + " · " + t.optString("os") : ""));
      if (t.has("b")) {
        battery.setText((t.optInt("c") == 1 ? "⚡ " : "🔋 ") + "Şarj: %" + t.optInt("b"));
        liquid.level = t.optInt("b") / 100f;
      }
      if (t.has("lat")) {
        double lat = t.optDouble("lat"), lon = t.optDouble("lon");
        mapText.setText("Konum ±" + t.optInt("acc") + " m");
        String key = String.format(Locale.US, "%.4f,%.4f", lat, lon);
        if (!key.equals(geocoded)) {
          geocoded = key;
          place.setText(key);
          a.pool.execute(() -> address(lat, lon));
        }
      } else mapText.setText("Henüz konum gelmedi");
    }
    a.handler.postDelayed(() -> refreshPhone(status), 3000);
  }

  @SuppressWarnings("deprecation")
  private void address(double lat, double lon) {
    try {
      List<Address> l = new Geocoder(a, new Locale("tr")).getFromLocation(lat, lon, 1);
      if (l == null || l.isEmpty()) return;
      Address d = l.get(0);
      StringBuilder s = new StringBuilder();
      for (String p : new String[]{d.getAdminArea(), d.getSubAdminArea(), d.getSubLocality()})
        if (p != null) s.append(s.length() > 0 ? " / " : "").append(p);
      String line = d.getMaxAddressLineIndex() >= 0 ? d.getAddressLine(0) : "";
      a.handler.post(() -> place.setText(s + (line.isEmpty() ? "" : "\n" + line)));
    } catch (Exception e) { }
  }

  /** Dalgalanan pil göstergesi. */
  private final class Liquid extends View {
    float level = 0, shown = 0;
    final Paint p = new Paint(1);
    Liquid() { super(a); }
    @Override protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight(), t = android.os.SystemClock.uptimeMillis() / 500f;
      shown += (level - shown) * .06f;
      Path clip = new Path();
      clip.addRoundRect(new RectF(0, 0, w, h), h / 2, h / 2, Path.Direction.CW);
      c.save();
      c.clipPath(clip);
      c.drawColor(Ui.mix(ui.surf, ui.accent, .22f));
      float edge = w * shown;
      Path wave = new Path();
      wave.moveTo(0, 0);
      for (int i = 0; i <= 20; i++) wave.lineTo(edge + (float) Math.sin(i / 20f * 6.283f + t) * px(5) * (shown > .01f ? 1 : 0), h * i / 20);
      wave.lineTo(0, h);
      wave.close();
      p.setColor(ui.accent);
      c.drawPath(wave, p);
      p.setColor(0x40FFFFFF);
      c.drawRoundRect(px(14), px(8), w - px(14), px(22), px(7), px(7), p);
      c.restore();
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(px(2)); p.setColor(ui.line);
      c.drawRoundRect(px(1), px(1), w - px(1), h - px(1), h / 2, h / 2, p);
      p.setStyle(Paint.Style.FILL);
      postInvalidateDelayed(33);
    }
  }

  /** Süs haritası ve zıplayan iğne (gerçek harita dokununca açılır). */
  private final class Map extends View {
    final Paint p = new Paint(1);
    Map() { super(a); }
    @Override protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight();
      Path clip = new Path();
      clip.addRoundRect(new RectF(0, 0, w, h), px(18), px(18), Path.Direction.CW);
      c.save();
      c.clipPath(clip);
      c.drawColor(0xFFF3F1EC);
      p.setColor(0xFFCDEBD2);
      c.drawRect(0, 0, w * .38f, h * .34f, p);
      p.setStyle(Paint.Style.STROKE);
      p.setColor(0xFFC4DDF5); p.setStrokeWidth(px(12));
      c.drawLine(w * .42f, -10, w * 1.05f, h * .55f, p);
      p.setColor(Color.WHITE); p.setStrokeWidth(px(7));
      c.drawLine(0, h * .62f, w, h * .3f, p);
      c.drawLine(w * .22f, 0, w * .55f, h, p);
      c.drawLine(0, h * .9f, w, h * .68f, p);
      p.setColor(0xFFFFE7A8); p.setStrokeWidth(px(9));
      c.drawLine(0, h * .28f, w, h * .86f, p);
      p.setStyle(Paint.Style.FILL);
      float bob = (float) Math.abs(Math.sin(android.os.SystemClock.uptimeMillis() / 450.0)) * px(8);
      p.setColor(0x33000000);
      c.drawOval(w / 2 - px(10), h * .56f, w / 2 + px(10), h * .56f + px(7), p);
      c.save();
      c.translate(w / 2 - px(24), h * .56f - px(46) - bob);
      c.scale(px(48) / 24f, px(48) / 24f);
      p.setColor(ui.accent);
      c.drawPath(Ui.svg("M12 22s7-6.3 7-12a7 7 0 0 0-14 0c0 5.7 7 12 7 12z"), p);
      p.setColor(Color.WHITE);
      c.drawCircle(12, 10, 2.8f, p);
      c.restore();
      c.restore();
      postInvalidateDelayed(33);
    }
  }
}
