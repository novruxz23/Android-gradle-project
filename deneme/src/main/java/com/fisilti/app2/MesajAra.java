package com.fisilti.app2;

import android.graphics.*;
import android.text.*;
import android.text.style.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.JSONObject;

/** Mesajlarda arama: süzgeçler, eşleşen yeri boyalı sonuç kartları, dokununca mesaja gider. */
final class MesajAra {
  private static final String[] FILTERS = {"Hepsi", "📷 Fotoğraf & video", "🔗 Bağlantı", "📄 Dosya", "Benim", "Onun"};

  private final MesajActivity a;
  private final Ui ui;
  private LinearLayout found;
  private EditText field;
  private TextView count;
  private int filter;
  private final Bitmap mine, theirs;

  MesajAra(MesajActivity a) {
    this.a = a;
    ui = a.ui;
    mine = a.round();
    theirs = a.peerRound();
  }

  private int px(float v) { return ui.px(v); }

  /** Büyük/küçük harf ve Türkçe karakter farkı gözetilmez; uzunluk değişmez, konumlar aynı kalır. */
  static String plain(String s) {
    char[] c = s.toCharArray();
    for (int i = 0; i < c.length; i++) {
      char x = Character.toLowerCase(c[i]);
      int k = "çğışöüâîûİ".indexOf(x);
      c[i] = c[i] == 'İ' ? 'i' : k >= 0 ? "cgisouaiui".charAt(k) : x;
    }
    return new String(c);
  }

  void open() {
    a.screen(ui.soft(.35f));
    FrameLayout page = (FrameLayout) a.overlay;
    page.setOnClickListener(null);
    page.setClickable(true);
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    page.addView(col, -1, -1);

    LinearLayout head = new LinearLayout(a);
    head.setGravity(Gravity.CENTER_VERTICAL);
    head.setPadding(px(10), px(12), px(12), px(12));
    head.setBackground(ui.grad(0, ui.mine, Ui.mix(ui.mine, ui.accent, .5f)));
    TextView back = ui.center("‹", 34, Color.WHITE, ui.bold);
    back.setOnClickListener(v -> a.close());
    head.addView(back, px(38), px(46));
    LinearLayout box = new LinearLayout(a);
    box.setGravity(Gravity.CENTER_VERTICAL);
    box.setBackground(ui.pill(ui.soft(.85f), 23, 0));
    box.addView(ui.iconView(Ui.I_SEARCH, ui.accent, 18), Ui.lp(px(20), px(20), px(14), 0, px(8), 0));
    field = new EditText(a);
    field.setBackground(null);
    field.setHint("Ne arıyorsun?");
    field.setSingleLine(true);
    field.setTextSize(0, 15.5f * ui.u);
    field.setTextColor(ui.fg);
    field.setHintTextColor(Ui.alpha(ui.fg, .45f));
    field.setTypeface(ui.medium);
    field.setImeOptions(3); // ara
    box.addView(field, Ui.lp(0, -2, 0, 0, 0, 0));
    ((LinearLayout.LayoutParams) field.getLayoutParams()).weight = 1;
    TextView clear = ui.center("✕", 15, ui.accent, ui.bold);
    clear.setVisibility(View.GONE);
    clear.setOnClickListener(v -> field.setText(""));
    box.addView(clear, px(40), px(46));
    head.addView(box, Ui.lp(0, px(46), px(4), 0, 0, 0));
    ((LinearLayout.LayoutParams) box.getLayoutParams()).weight = 1;
    col.addView(head, -1, -2);

    LinearLayout chips = new LinearLayout(a);
    chips.setPadding(px(12), px(12), px(12), px(4));
    TextView[] chip = new TextView[FILTERS.length];
    for (int i = 0; i < FILTERS.length; i++) {
      int n = i;
      chip[i] = ui.center(i == 5 ? a.peerName() : FILTERS[i], 13, ui.fg, ui.bold);
      chip[i].setPadding(px(14), 0, px(14), 0);
      chip[i].setOnClickListener(v -> {
        filter = n;
        paint(chip);
        search();
      });
      Ui.press(chip[i]);
      chips.addView(chip[i], Ui.lp(-2, px(36), 0, 0, px(8), 0));
      ui.enter(chip[i], 30, 0, .9f, 350, 60 + i * 40);
    }
    paint(chip);
    HorizontalScrollView hs = new HorizontalScrollView(a);
    hs.setHorizontalScrollBarEnabled(false);
    hs.addView(chips);
    col.addView(hs, -1, -2);

    count = ui.label("", 12.5f, ui.accent, ui.black);
    col.addView(count, Ui.lp(-1, -2, px(18), px(8), 0, px(2)));

    ScrollView sc = new ScrollView(a);
    sc.setVerticalScrollBarEnabled(false);
    sc.setFillViewport(true);
    found = new LinearLayout(a);
    found.setOrientation(LinearLayout.VERTICAL);
    found.setPadding(px(12), px(6), px(12), px(20));
    sc.addView(found);
    col.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1));

    field.addTextChangedListener(new TextWatcher() {
      public void beforeTextChanged(CharSequence s, int x, int y, int z) { }
      public void onTextChanged(CharSequence s, int x, int y, int z) { }
      public void afterTextChanged(Editable s) {
        clear.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
        search();
      }
    });
    search();
    ui.enter(head, 0, -30, 1, 320, 0);
    field.requestFocus();
    field.postDelayed(() -> ((InputMethodManager) a.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)).showSoftInput(field, 0), 180);
  }

  private void paint(TextView[] chip) {
    for (int i = 0; i < chip.length; i++) {
      boolean on = i == filter;
      chip[i].setBackground(ui.pill(on ? ui.accent : ui.soft(.7f), 99, on ? 0 : ui.line));
      chip[i].setTextColor(on ? Color.WHITE : ui.fg);
    }
  }

  private boolean fits(JSONObject m) {
    switch (filter) {
      case 1: return m.has("img");
      case 2: return m.optString("text").contains("http://") || m.optString("text").contains("https://") || m.has("geo");
      case 3: return m.has("file");
      case 4: return !m.optBoolean("gelen");
      case 5: return m.optBoolean("gelen");
      default: return true;
    }
  }

  private void search() {
    found.removeAllViews();
    String q = plain(field.getText().toString().trim());
    if (q.isEmpty() && (filter == 0 || filter > 3)) {
      count.setText("");
      empty("🔍", "Bir kelime yaz ya da yukarıdan bir süzgeç seç");
      return;
    }
    int n = 0;
    for (int i = a.list.length() - 1; i >= 0; i--) {
      JSONObject m = a.list.optJSONObject(i);
      String text = m.optString("text");
      if (!fits(m) || !plain(text).contains(q)) continue;
      if (++n <= 100) card(i, m, text, q, n);
    }
    count.setText(n == 0 ? "" : n + " SONUÇ" + (n > 100 ? " (ilk 100'ü)" : ""));
    if (n == 0) empty("🥺", "Böyle bir mesaj bulamadım");
  }

  private void empty(String emoji, String text) {
    TextView e = ui.center(emoji, 52, Color.BLACK, Typeface.DEFAULT);
    found.addView(e, Ui.lp(-1, -2, 0, px(70), 0, px(12)));
    found.addView(ui.center(text, 14, Ui.alpha(ui.fg, .65f), ui.semi), Ui.lp(-1, -2, px(30), 0, px(30), 0));
    ui.enter(e, 0, 14, .5f, 450, 0);
  }

  private void card(int index, JSONObject m, String text, String q, int n) {
    boolean in = m.optBoolean("gelen");
    LinearLayout card = new LinearLayout(a);
    card.setBackground(ui.pill(ui.soft(.75f), 20, ui.line));
    card.setPadding(px(12), px(11), px(12), px(11));
    Bitmap face = in ? theirs : mine;
    if (face != null) {
      ImageView v = new ImageView(a);
      v.setImageBitmap(face);
      card.addView(v, px(40), px(40));
    } else {
      String name = in ? a.peerName() : "Sen";
      TextView v = ui.center(name.isEmpty() ? "💗" : name.substring(0, name.offsetByCodePoints(0, 1)), 17, Color.WHITE, ui.black);
      v.setBackground(ui.pill(in ? ui.accent : ui.mine, 99, 0));
      card.addView(v, px(40), px(40));
    }
    LinearLayout mid = new LinearLayout(a);
    mid.setOrientation(LinearLayout.VERTICAL);
    LinearLayout top = new LinearLayout(a);
    TextView who = ui.label(in ? a.peerName() : "Sen", 13.5f, ui.accent, ui.black);
    who.setSingleLine(true);
    top.addView(who, Ui.lp(0, -2, 0, 0, px(6), 0));
    ((LinearLayout.LayoutParams) who.getLayoutParams()).weight = 1;
    top.addView(ui.label(new SimpleDateFormat("d MMM · HH:mm", new Locale("tr")).format(new Date(m.optLong("ts"))), 11.5f, Ui.alpha(ui.fg, .55f), ui.medium));
    mid.addView(top, -1, -2);
    if (text.isEmpty()) text = m.has("vid") ? "🎬 Video" : m.has("img") ? "📷 Fotoğraf" : m.has("voice") ? "🎤 Sesli mesaj" : "💬";
    int at = q.isEmpty() ? -1 : plain(text).indexOf(q), from = Math.max(0, at - 30);
    SpannableString s = new SpannableString((from > 0 ? "…" : "") + text.substring(from));
    if (at >= 0) {
      int start = at - from + (from > 0 ? 1 : 0), end = Math.min(s.length(), start + q.length());
      s.setSpan(new BackgroundColorSpan(Ui.alpha(ui.accent, .35f)), start, end, 0);
      s.setSpan(new StyleSpan(Typeface.BOLD), start, end, 0);
    }
    TextView body = ui.label("", 14.5f, ui.fg, ui.medium);
    body.setText(s);
    body.setMaxLines(2);
    body.setEllipsize(TextUtils.TruncateAt.END);
    mid.addView(body, Ui.lp(-1, -2, 0, px(5), 0, 0));
    card.addView(mid, Ui.lp(0, -2, px(10), 0, 0, 0));
    ((LinearLayout.LayoutParams) mid.getLayoutParams()).weight = 1;
    if (m.has("img") && new File(m.optString("img")).exists()) {
      ImageView thumb = new ImageView(a);
      thumb.setImageBitmap(a.small(m.optString("img"), px(48)));
      thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
      thumb.setBackground(ui.pill(ui.surf, 12, 0));
      thumb.setClipToOutline(true);
      card.addView(thumb, Ui.lp(px(48), px(48), px(8), 0, 0, 0));
    }
    Ui.press(card);
    card.setOnClickListener(v -> { a.close(); a.jump(index); });
    found.addView(card, Ui.lp(-1, -2, 0, 0, 0, px(8)));
    if (n <= 8) ui.enter(card, 0, 18, .96f, 320, n * 35);
  }
}
