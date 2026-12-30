package com.fisilti.app2;

import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

/** Alarm sayfası (WebView'dekinin aynısı): gökyüzü kartı, dönen tekerlek, kendime / sevgilime. */
final class AlarmSayfa {
  private static final String[] DAYS = {"Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz"};
  private final MesajActivity a;
  private final Ui ui;
  private boolean toPeer;
  private int id, hour = 7, minute = 0, days;
  private String rid = "";
  private boolean fromPeer;
  private Wheel hw, mw;
  private EditText note;
  private TextView go, hint, listTitle, now, date, next;
  private Gok gok;
  private boolean stagger = true;
  private String minuteShown = "";
  private final TextView[] dayViews = new TextView[7], segs = new TextView[2];
  private View thumb;
  private LinearLayout list;
  private FrameLayout sky;
  FrameLayout view;

  AlarmSayfa(MesajActivity a) { this.a = a; ui = a.ui; }

  private int px(float v) { return ui.px(v); }

  private LinearLayout card() {
    LinearLayout l = new LinearLayout(a);
    l.setOrientation(LinearLayout.VERTICAL);
    l.setBackground(ui.pill(ui.soft(.15f), 34, 0x8CFFFFFF));
    l.setPadding(px(14), px(16), px(14), px(16));
    l.setElevation(px(3));
    return l;
  }

  private TextView chip(String s) {
    TextView t = ui.center(s, 12.5f, ui.fg, ui.bold);
    t.setBackground(ui.raised(16, Ui.mix(ui.surf, ui.accent, .2f), ui.line));
    t.setPadding(px(12), px(9), px(12), px(13));
    Ui.press(t);
    return t;
  }

  private LinearLayout row() {
    LinearLayout r = new LinearLayout(a);
    r.setGravity(Gravity.CENTER);
    return r;
  }

  FrameLayout open() {
    view = new FrameLayout(a);
    view.setBackground(ui.grad(0, Ui.mix(ui.surf, ui.accent, .3f), Ui.mix(ui.surf, ui.accent, .5f)));
    view.setClickable(true);
    ScrollView sc = new ScrollView(a);
    sc.setVerticalScrollBarEnabled(false);
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(px(14), px(16), px(14), px(24));

    sky = new FrameLayout(a);
    sky.setClipToOutline(true);
    sky.setBackground(ui.pill(0xFF3B2168, 38, 0));
    gok = new Gok(a);
    gok.picked = m -> { hw.set(m / 60, false); mw.set(m % 60, false); };
    sky.addView(gok, -1, -1);
    TextView head = ui.label("Alarm ⏰", 22, Color.WHITE, ui.black);
    head.setShadowLayer(8, 0, 2, 0x4D000000);
    sky.addView(head, Ui.at(px(20), px(18), -2, -2));
    now = ui.center("", 68, Color.WHITE, ui.black);
    now.setShadowLayer(18, 0, 4, 0x4D000000);
    sky.addView(now, Ui.at(0, px(56), -1, px(80)));
    date = ui.center("", 14, Color.WHITE, ui.bold);
    date.setShadowLayer(6, 0, 1, 0x66000000);
    sky.addView(date, Ui.at(0, px(137), -1, px(22)));
    next = ui.center("", 13, Color.WHITE, ui.bold);
    next.setBackground(ui.pill(0x3DFFFFFF, 18, 0x73FFFFFF));
    FrameLayout.LayoutParams nl = new FrameLayout.LayoutParams(-1, px(36), Gravity.BOTTOM);
    nl.setMargins(px(14), 0, px(14), px(12));
    sky.addView(next, nl);
    col.addView(sky, -1, px(214));

    FrameLayout seg = new FrameLayout(a);
    seg.setBackground(ui.pill(ui.soft(.3f), 99, 0x8CFFFFFF));
    seg.setPadding(px(6), px(6), px(6), px(6));
    thumb = new View(a);
    thumb.setBackground(ui.grad(99, Ui.mix(ui.accent, Color.WHITE, .2f), ui.accent));
    seg.addView(thumb, px(176), px(44));
    LinearLayout both = new LinearLayout(a);
    String[] names = {"🙋 Kendime", "💌 Sevgilime"};
    for (int i = 0; i < 2; i++) {
      int n = i;
      segs[i] = ui.center(names[i], 15, ui.fg, ui.black);
      segs[i].setOnClickListener(v -> {
        if (toPeer == (n == 1)) return;
        toPeer = n == 1;
        clear(); paint(); stagger = true; list();
      });
      both.addView(segs[i], new LinearLayout.LayoutParams(0, -1, 1));
    }
    seg.addView(both, -1, px(44));
    col.addView(seg, Ui.lp(-1, px(56), 0, px(16), 0, px(16)));

    LinearLayout form = card();
    form.addView(ui.label("SAAT SEÇ", 13, ui.accent, ui.black), Ui.lp(-2, -2, px(4), 0, 0, px(8)));
    hint = ui.label("Saat onun telefonuna göre çalar", 12, Ui.alpha(ui.fg, .65f), ui.semi);
    form.addView(hint, Ui.lp(-2, -2, px(4), 0, 0, px(8)));
    FrameLayout wheels = new FrameLayout(a);
    wheels.setBackground(ui.pill(Ui.mix(ui.surf, ui.accent, .14f), 28, 0));
    View band = new View(a);
    GradientDrawable bg = ui.pill(ui.soft(.4f), 20, 0);
    bg.setStroke(px(2), ui.accent);
    band.setBackground(bg);
    FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1, px(60), Gravity.CENTER);
    bl.leftMargin = bl.rightMargin = px(12);
    wheels.addView(band, bl);
    LinearLayout wr = row();
    hw = new Wheel(24, v -> { hour = v; sky(); });
    mw = new Wheel(60, v -> { minute = v; sky(); });
    wr.addView(hw, px(96), px(180));
    wr.addView(ui.label(":", 34, ui.accent, ui.black), Ui.lp(-2, -2, px(10), 0, px(10), 0));
    wr.addView(mw, px(96), px(180));
    wheels.addView(wr, -1, px(180));
    form.addView(wheels, -1, px(180));
    LinearLayout quick = row();
    String[] qn = {"+10 dk", "+30 dk", "+1 saat", "+8 saat 😴"};
    int[] qm = {10, 30, 60, 480};
    for (int i = 0; i < 4; i++) {
      int m = qm[i];
      TextView t = chip(qn[i]);
      t.setOnClickListener(v -> {
        ui.enter(t, 0, 0, .7f, 450, 0);
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(System.currentTimeMillis() + m * 60000L + 59999);
        days = 0; paint();
        hw.set(c.get(Calendar.HOUR_OF_DAY), true); mw.set(c.get(Calendar.MINUTE), true);
      });
      quick.addView(t, Ui.lp(-2, -2, px(3), 0, px(3), 0));
    }
    form.addView(quick, Ui.lp(-1, -2, 0, px(14), 0, 0));
    LinearLayout dr = row();
    for (int i = 0; i < 7; i++) {
      int n = i;
      dayViews[i] = ui.center(DAYS[i], 11.5f, ui.fg, ui.bold);
      dayViews[i].setOnClickListener(v -> {
        days ^= 1 << n; paint();
        v.animate().rotationBy(360).setDuration(420).start();
      });
      dr.addView(dayViews[i], Ui.lp(px(43), px(43), px(2.5f), 0, px(2.5f), 0));
    }
    dr.setClipChildren(false); // seçilen gün yukarı zıplayınca kesilmesin
    dr.setClipToPadding(false);
    dr.setPadding(0, px(6), 0, px(3));
    form.setClipChildren(false);
    form.addView(dr, Ui.lp(-1, -2, 0, px(8), 0, 0));
    note = ui.field("Not yaz 💕");
    note.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
    form.addView(note, Ui.lp(-1, px(52), 0, px(14), 0, 0));
    String[] notes = {"Uyan bebeğim 💕", "İlacını iç 💊", "Beni ara 📞", "Okula geç kalma 🎒"};
    LinearLayout r1 = row(), r2 = row();
    for (int i = 0; i < 4; i++) {
      String s = notes[i];
      TextView t = chip(s);
      t.setOnClickListener(v -> {
        note.setText(s);
        ui.enter(t, 0, 0, .7f, 450, 0);
        ui.enter(note, 0, 0, .93f, 400, 0);
      });
      (i < 3 ? r1 : r2).addView(t, Ui.lp(-2, -2, px(3), 0, px(3), 0));
    }
    form.addView(r1, Ui.lp(-1, -2, 0, px(12), 0, 0));
    form.addView(r2, Ui.lp(-1, -2, 0, px(7), 0, 0));
    go = ui.primary("");
    go.setOnClickListener(v -> save());
    form.addView(go, Ui.lp(-1, px(62), 0, px(16), 0, 0));
    android.animation.ObjectAnimator breathe = android.animation.ObjectAnimator.ofPropertyValuesHolder(go,
        android.animation.PropertyValuesHolder.ofFloat("scaleX", 1, 1.035f, 1),
        android.animation.PropertyValuesHolder.ofFloat("scaleY", 1, 1.07f, 1));
    breathe.setDuration(1700); breathe.setRepeatCount(-1); breathe.start();
    col.addView(form, -1, -2);

    LinearLayout mine = card();
    listTitle = ui.label("", 13, ui.accent, ui.black);
    mine.addView(listTitle, Ui.lp(-2, -2, px(4), 0, 0, 0));
    list = new LinearLayout(a);
    list.setOrientation(LinearLayout.VERTICAL);
    mine.addView(list, -1, -2);
    col.addView(mine, Ui.lp(-1, -2, 0, px(16), 0, px(16)));

    ImageView x = ui.iconView(Ui.I_X, Color.WHITE, 24);
    GradientDrawable xg = ui.pill(ui.accent, 99, 0);
    xg.setStroke(px(3), 0xD9FFFFFF);
    x.setBackground(xg);
    x.setOnClickListener(v -> a.close());
    LinearLayout.LayoutParams xl = Ui.lp(px(58), px(58), 0, 0, 0, 0);
    xl.gravity = Gravity.CENTER_HORIZONTAL;
    col.addView(x, xl);
    sc.addView(col);
    view.addView(sc, -1, -1);

    paint();
    list();
    hw.set(hour, false); mw.set(minute, false);
    tick.run();
    Alarm.yenile = () -> a.handler.post(() -> { if (view.isAttachedToWindow()) list(); });
    View[] parts = {sky, seg, form, mine, x};
    for (int i = 0; i < parts.length; i++) ui.enter(parts[i], 0, 90, .7f, 650, 100 + i * 100);
    return view;
  }

  private final Runnable tick = new Runnable() {
    public void run() {
      if (view.getParent() == null && now.getText().length() > 0) return;
      Date d = new Date();
      String clock = new SimpleDateFormat("HH:mm", Locale.US).format(d);
      now.setText(clock);
      if (!clock.equals(minuteShown)) { // dakika değişince zıplar
        if (!minuteShown.isEmpty()) ui.enter(now, 0, -24, .85f, 600, 0);
        minuteShown = clock;
      }
      date.setText(new SimpleDateFormat("d MMMM EEEE", new Locale("tr")).format(d));
      long best = Long.MAX_VALUE;
      JSONArray l = Alarm.liste(a);
      for (int i = 0; i < l.length(); i++) {
        JSONObject o = l.optJSONObject(i);
        if (o.optBoolean("acik")) best = Math.min(best, Alarm.sonraki(o.optInt("s"), o.optInt("d"), o.optInt("gun"), System.currentTimeMillis()));
      }
      if (best == Long.MAX_VALUE) next.setText("Kurulu alarm yok, uyu rahat 🧸");
      else {
        long m = (best - System.currentTimeMillis() + 59999) / 60000, g = m / 1440, s = m % 1440 / 60, k = m % 60;
        next.setText("💗 Sonraki alarm " + (g > 0 ? g + " gün " : "") + (s > 0 ? s + " saat " : "") + (k > 0 ? k + " dk " : "") + "sonra");
      }
      a.handler.postDelayed(this, 1000);
    }
  };

  private void sky() { gok.time(hour + minute / 60f); }

  private static String icon(int h) { return h >= 5 && h < 11 ? "🌅" : h >= 11 && h < 17 ? "☀️" : h >= 17 && h < 21 ? "🌇" : "🌙"; }

  private void paint() {
    for (int i = 0; i < 7; i++) {
      boolean on = (days & (1 << i)) != 0;
      dayViews[i].setBackground(ui.pill(on ? ui.accent : Ui.mix(ui.surf, ui.accent, .2f), 99, 0));
      dayViews[i].setTextColor(on ? Color.WHITE : ui.fg);
      dayViews[i].animate().translationY(on ? -px(3) : 0).scaleX(on ? 1.08f : 1).scaleY(on ? 1.08f : 1).setDuration(250).setInterpolator(Ui.spring()).start();
    }
    for (int i = 0; i < 2; i++) segs[i].setTextColor((i == 1) == toPeer ? Color.WHITE : Ui.alpha(ui.fg, .7f));
    thumb.animate().translationX(toPeer ? px(176) : 0).setDuration(300).setInterpolator(Ui.spring()).start();
    hint.setVisibility(toPeer ? View.VISIBLE : View.GONE);
    go.setText(toPeer ? "Sevgilime gönder 💌" : id > 0 ? "Değişikliği kaydet ✓" : "Alarmı kur ⏰");
    listTitle.setText(toPeer ? "SEVGİLİME KURDUKLARIM" : "ALARMLARIM");
  }

  private void clear() { id = 0; rid = ""; fromPeer = false; days = 0; note.setText(""); }

  private static String dayText(int g) {
    if (g == 0) return "Bir kez";
    if (g == 127) return "Her gün";
    if (g == 31) return "Hafta içi";
    if (g == 96) return "Hafta sonu";
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < 7; i++) if ((g & (1 << i)) != 0) b.append(b.length() > 0 ? ", " : "").append(DAYS[i]);
    return b.toString();
  }

  /** Sevgilime kurduklarım: senkron belgelerinden. */
  private List<JSONObject> sent() {
    List<JSONObject> out = new ArrayList<>();
    for (Iterator<String> it = a.sync.docs.keys(); it.hasNext(); ) {
      String p = it.next();
      JSONObject d = a.sync.docs.optJSONObject(p);
      if (p.startsWith("alarms/") && d != null && a.sync.id.equals(d.optString("from")) && !"sil".equals(d.optString("tip"))) out.add(d);
    }
    return out;
  }

  void list() {
    list.removeAllViews();
    List<JSONObject> l = new ArrayList<>();
    if (toPeer) l = sent();
    else { JSONArray x = Alarm.liste(a); for (int i = 0; i < x.length(); i++) l.add(x.optJSONObject(i)); }
    Collections.sort(l, (p, q) -> p.optInt("s") * 60 + p.optInt("d") - q.optInt("s") * 60 - q.optInt("d"));
    if (l.isEmpty()) {
      TextView e = ui.center(toPeer ? "Ona henüz alarm kurmadın. Bir tane gönder 💌" : "Henüz alarm yok. Yukarıdan bir tane kur 🧸", 14, Ui.alpha(ui.fg, .7f), ui.semi);
      e.setPadding(px(8), px(18), px(8), px(14));
      list.addView(e);
      ui.enter(e, 0, 30, .8f, 600, 100);
      stagger = false;
      return;
    }
    int order = 0;
    for (JSONObject o : l) {
      LinearLayout r = new LinearLayout(a);
      r.setGravity(Gravity.CENTER_VERTICAL);
      r.setBackground(ui.raised(26, Ui.mix(ui.surf, ui.accent, .16f), ui.line));
      r.setPadding(px(11), px(11), px(11), px(15));
      r.addView(ui.center(icon(o.optInt("s")), 23, ui.fg, ui.bold), px(46), px(46));
      LinearLayout tx = new LinearLayout(a);
      tx.setOrientation(LinearLayout.VERTICAL);
      tx.addView(ui.label(String.format(Locale.US, "%02d:%02d", o.optInt("s"), o.optInt("d")), 27, ui.fg, ui.black));
      String et = o.optString("etiket");
      tx.addView(ui.label((et.isEmpty() ? "" : et + " · ") + dayText(o.optInt("gun")), 11.5f, Ui.alpha(ui.fg, .7f), ui.semi));
      if (toPeer) {
        JSONObject ack = a.sync.docs.optJSONObject("alarmack/" + o.optString("rid"));
        tx.addView(ui.label(ack != null && ack.optLong("n") >= o.optLong("n") ? "✓ Ona ulaştı" : "⏳ Telefonuna ulaşmayı bekliyor", 11.5f, ui.accent, ui.black));
      } else if (o.optBoolean("sev")) tx.addView(ui.label("💌 Sevgilinden", 11.5f, ui.accent, ui.black));
      r.addView(tx, Ui.lp(0, -2, px(9), 0, 0, 0));
      ((LinearLayout.LayoutParams) tx.getLayoutParams()).weight = 1;
      if (!toPeer) {
        boolean on = o.optBoolean("acik");
        if (!on) tx.setAlpha(.45f);
        tx.setOnClickListener(v -> {
          id = o.optInt("id"); rid = o.optString("rid"); fromPeer = o.optBoolean("sev"); days = o.optInt("gun");
          note.setText(o.optString("etiket")); hw.set(o.optInt("s"), true); mw.set(o.optInt("d"), true); paint();
        });
        Switch sw = new Switch(a);
        sw.setChecked(on);
        sw.setOnCheckedChangeListener((v, c) -> {
          try { o.put("acik", c); Alarm.kaydet(a, o); } catch (JSONException e) { }
          a.handler.postDelayed(this::list, 250);
        });
        r.addView(sw);
      }
      TextView del = ui.center("🗑️", 15, ui.fg, ui.bold);
      del.setBackground(ui.pill(Ui.alpha(ui.accent, .16f), 13, 0));
      del.setOnClickListener(v -> r.animate().translationX(px(420)).rotation(8).alpha(0).setDuration(300).withEndAction(() -> {
        if (toPeer) command("sil", o.optString("rid"), o.optInt("s"), o.optInt("d"), o.optInt("gun"), o.optString("etiket"));
        else { Alarm.sil(a, o.optInt("id")); if (id == o.optInt("id")) { clear(); paint(); } }
        list();
      }).start());
      r.addView(del, Ui.lp(px(34), px(34), px(8), 0, 0, 0));
      list.addView(r, Ui.lp(-1, -2, 0, px(10), 0, 0));
      if (stagger && order < 8) ui.enter(r, toPeer ? 90 : -90, 0, .9f, 560, 80 + order++ * 80);
    }
    stagger = false;
  }

  private void command(String tip, String key, int s, int d, int g, String et) {
    try {
      JSONObject k = new JSONObject().put("tip", tip).put("rid", key).put("s", s).put("d", d).put("gun", g).put("etiket", et)
          .put("renk", String.format("#%06x", ui.accent & 0xFFFFFF)).put("from", a.sync.id).put("n", System.currentTimeMillis());
      a.sync.write("alarms/" + key, k);
      Sunucu.alarmGonder(a, k);
    } catch (JSONException e) { }
  }

  private void save() {
    String et = note.getText().toString().trim();
    if (toPeer) {
      if (a.getSharedPreferences("mesaj", 0).getString("oda", null) == null) { a.say("Önce sevgilinle eşleş"); return; }
      command("kur", "r" + Long.toString(System.currentTimeMillis(), 36) + UUID.randomUUID().toString().substring(0, 5), hour, minute, days, et);
      ring(true, "Sevgiline gönderildi 💌");
    } else {
      if (Build.VERSION.SDK_INT >= 33) a.allowed("android.permission.POST_NOTIFICATIONS", 7);
      try {
        JSONObject o = new JSONObject().put("id", id).put("s", hour).put("d", minute).put("gun", days).put("etiket", et).put("acik", true);
        if (!rid.isEmpty()) o.put("rid", rid).put("sev", fromPeer);
        Alarm.kaydet(a, o);
      } catch (JSONException e) { }
      ring(false, "Alarm kuruldu 💗");
      permissions();
    }
    clear(); paint(); stagger = true; list();
  }

  private void permissions() {
    Uri me = Uri.parse("package:" + a.getPackageName());
    try {
      if (!Alarm.izinVar(a) && Build.VERSION.SDK_INT >= 31) a.startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, me));
      else if (Build.VERSION.SDK_INT >= 34 && !a.getSystemService(android.app.NotificationManager.class).canUseFullScreenIntent())
        a.startActivity(new Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT", me));
    } catch (Exception e) { }
  }

  private void ring(boolean send, String line) {
    android.view.inputmethod.InputMethodManager keys = a.getSystemService(android.view.inputmethod.InputMethodManager.class);
    keys.hideSoftInputFromWindow(note.getWindowToken(), 0);
    Calar c = new Calar(a, hour, minute, send, line);
    c.setElevation(px(20));
    view.addView(c, -1, -1);
  }

  private interface Picked { void on(int v); }

  /** Dönen saat tekerleği. */
  private final class Wheel extends View {
    private final int count;
    private final Picked picked;
    private final Paint p = new Paint(1);
    private final OverScroller scroller = new OverScroller(a);
    private VelocityTracker speed;
    private float pos, lastY, downY;
    private int value;

    Wheel(int count, Picked picked) {
      super(a);
      this.count = count; this.picked = picked;
      p.setTypeface(ui.black); p.setTextAlign(Paint.Align.CENTER);
    }

    void set(int v, boolean smooth) {
      scroller.forceFinished(true);
      float target = v * px(60);
      value = v; picked.on(v);
      if (smooth) { scroller.startScroll(0, (int) pos, 0, (int) (target - pos), 500); postInvalidateOnAnimation(); }
      else { pos = target; invalidate(); }
    }

    private void moved() {
      int v = Math.max(0, Math.min(count - 1, Math.round(pos / px(60))));
      if (v != value) { value = v; picked.on(v); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); }
    }

    private void snap() {
      int target = Math.max(0, Math.min(count - 1, Math.round(pos / px(60)))) * px(60);
      scroller.startScroll(0, (int) pos, 0, target - (int) pos, 220);
      postInvalidateOnAnimation();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
      if (speed == null) speed = VelocityTracker.obtain();
      speed.addMovement(e);
      if (e.getAction() == MotionEvent.ACTION_DOWN) {
        getParent().requestDisallowInterceptTouchEvent(true);
        scroller.forceFinished(true);
        lastY = downY = e.getY();
      } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
        pos = Math.max(0, Math.min((count - 1) * px(60), pos + lastY - e.getY()));
        lastY = e.getY();
        moved(); invalidate();
      } else {
        speed.computeCurrentVelocity(1000);
        float v = speed.getYVelocity();
        if (Math.abs(e.getY() - downY) < px(6)) set(Math.max(0, Math.min(count - 1, value + Math.round((e.getY() - getHeight() / 2f) / px(60)))), true);
        else if (Math.abs(v) > 300) {
          int step = px(60);
          scroller.fling(0, (int) pos, 0, (int) -v, 0, 0, 0, (count - 1) * step);
          int end = Math.round(scroller.getFinalY() / (float) step) * step;
          scroller.forceFinished(true); // tam bir sayının üzerinde dursun
          scroller.startScroll(0, (int) pos, 0, Math.max(0, Math.min((count - 1) * step, end)) - (int) pos, 700);
          postInvalidateOnAnimation();
        } else snap();
        speed.recycle(); speed = null;
      }
      return true;
    }

    @Override protected void onDraw(Canvas c) {
      if (scroller.computeScrollOffset()) { pos = scroller.getCurrY(); moved(); postInvalidateOnAnimation(); }
      float step = px(60), mid = getHeight() / 2f;
      for (int i = 0; i < count; i++) {
        float y = mid + i * step - pos;
        if (y < -step || y > getHeight() + step) continue;
        float near = Math.max(0, 1 - Math.abs(y - mid) / step);
        p.setColor(Ui.mix(Ui.alpha(ui.fg, .45f), ui.accent, near));
        p.setTextSize(px(30) * (1 + .4f * near));
        c.drawText(String.format(Locale.US, "%02d", i), getWidth() / 2f, y + p.getTextSize() * .35f, p);
      }
    }
  }
}
