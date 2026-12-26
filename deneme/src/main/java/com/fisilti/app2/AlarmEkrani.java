package com.fisilti.app2;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.view.animation.LinearInterpolator;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Kilit ekranının üstünde açılan animasyonlu alarm ekranı (kaydırarak kapat, soru çözerek ertele). */
public class AlarmEkrani extends Activity {
  private Ui ui;
  private FrameLayout root;
  private String label = "";
  private int a, koyu;
  private int answer;
  private String typed = "", last = "";
  private TextView title, etk;
  private LinearLayout question, boxes;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (!AlarmServis.caliyor) { finish(); return; }
    if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
    else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    AlarmServis.ekran = this;
    ui = new Ui(this);
    a = ui.accent;
    koyu = Ui.mix(0xFF2A0B2E, a, .35f);
    root = new FrameLayout(this);
    setContentView(root);
    read(getIntent());
  }

  private void read(Intent i) {
    String e = i.getStringExtra("etiket");
    label = e == null || e.isEmpty() || e.equals("Alarm") ? "Günaydın, uyanma vakti! 💕" : e;
    if (i.getBooleanExtra("soru", false)) ask(); else ringing();
  }

  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if (root != null) read(i); }

  private int dp(float v) { return ui.px(v); }

  private void send(String action, int minutes) {
    startService(new Intent(this, AlarmServis.class).setAction(action).putExtra("dk", minutes));
    finish();
  }

  /* ---- çalma ekranı: gün doğumu ---- */
  private void ringing() {
    root.removeAllViews();
    root.addView(new Sky(), -1, -1);
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER_HORIZONTAL);
    col.setPadding(dp(22), dp(36), dp(22), dp(28));
    TextClock day = new TextClock(this);
    day.setFormat12Hour("d MMMM EEEE"); day.setFormat24Hour("d MMMM EEEE");
    day.setTextSize(0, dp(15)); day.setTextColor(Color.WHITE); day.setTypeface(ui.bold); day.setGravity(Gravity.CENTER);
    col.addView(day);
    TextClock clock = new TextClock(this);
    clock.setFormat12Hour("HH:mm"); clock.setFormat24Hour("HH:mm");
    clock.setTextSize(0, dp(96)); clock.setTextColor(Color.WHITE); clock.setTypeface(ui.black); clock.setGravity(Gravity.CENTER);
    clock.setShadowLayer(1, 0, dp(6), 0x24000000);
    col.addView(clock);
    LinearLayout middle = new LinearLayout(this);
    middle.setOrientation(LinearLayout.VERTICAL);
    middle.setGravity(Gravity.CENTER);
    TextView bubble = ui.center(label, 19, koyu, ui.black);
    bubble.setBackground(ui.pill(Color.WHITE, 22, 0));
    bubble.setPadding(dp(20), dp(12), dp(20), dp(12));
    middle.addView(bubble, Ui.lp(-2, -2, 0, 0, 0, dp(8)));
    loop(bubble, "translationY", 1400, 0, -dp(6), 0);
    Mascot mascot = new Mascot();
    middle.addView(mascot, dp(220), dp(220));
    col.addView(middle, new LinearLayout.LayoutParams(-1, 0, 1));
    TextView snooze = ui.center("🧮 Soru çöz, ertele", 19, koyu, ui.black);
    snooze.setBackground(ui.raised(24, Color.WHITE, Ui.mix(Color.WHITE, a, .45f)));
    Ui.press(snooze);
    snooze.setOnClickListener(v -> ask());
    col.addView(snooze, Ui.lp(-1, dp(66), 0, 0, 0, dp(14)));
    col.addView(slider(), -1, dp(74));
    root.addView(col, -1, -1);
    ui.enter(day, 0, 50, .85f, 700, 0);
    ui.enter(clock, 0, 50, .85f, 700, 0);
    ui.enter(snooze, 0, 50, .85f, 700, 150);
  }

  private static void loop(View v, String prop, long ms, float... values) {
    android.animation.ObjectAnimator o = android.animation.ObjectAnimator.ofFloat(v, prop, values);
    o.setDuration(ms); o.setRepeatCount(ValueAnimator.INFINITE); o.start();
  }

  /** Kaydırarak kapat: yanlışlıkla dokunmayla kapanmasın. */
  private View slider() {
    FrameLayout track = new FrameLayout(this);
    GradientDrawable g = ui.pill(Ui.alpha(koyu, .55f), 99, 0);
    g.setStroke(dp(2), 0xA6FFFFFF);
    track.setBackground(g);
    TextView hint = ui.center("Kapatmak için kaydır ››", 17, Color.WHITE, ui.black);
    hint.setPadding(dp(56), 0, 0, 0);
    track.addView(hint, -1, -1);
    loop(hint, "alpha", 1600, 1, .5f, 1);
    TextView knob = ui.center("♥", 28, a, ui.black);
    knob.setBackground(ui.pill(Color.WHITE, 99, 0));
    knob.setElevation(dp(6));
    track.addView(knob, Ui.at(dp(7), dp(7), dp(60), dp(60)));
    float[] start = {0};
    knob.setOnTouchListener((v, e) -> {
      float end = track.getWidth() - knob.getWidth() - dp(14);
      if (e.getAction() == MotionEvent.ACTION_DOWN) start[0] = e.getRawX() - knob.getTranslationX();
      else if (e.getAction() == MotionEvent.ACTION_MOVE) knob.setTranslationX(Math.max(0, Math.min(end, e.getRawX() - start[0])));
      else if (e.getAction() == MotionEvent.ACTION_UP && knob.getTranslationX() > end * .8f) send(AlarmServis.KAPAT, 0);
      else knob.animate().translationX(0).setDuration(350).setInterpolator(Ui.spring()).start();
      return true;
    });
    return track;
  }

  /* ---- soru ekranı ---- */
  private void ask() {
    root.removeAllViews();
    root.setBackgroundColor(Ui.mix(Color.WHITE, a, .14f));
    View band = new View(this);
    band.setBackground(ui.grad(0, Ui.mix(a, Color.WHITE, .3f), a));
    root.addView(band, -1, dp(260));
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(dp(18), dp(24), dp(18), dp(20));
    LinearLayout head = new LinearLayout(this);
    head.setGravity(Gravity.CENTER_VERTICAL);
    TextView back = ui.center("‹", 26, Color.WHITE, ui.black);
    back.setBackground(ui.pill(0x40FFFFFF, 16, 0));
    back.setOnClickListener(v -> ringing());
    head.addView(back, dp(46), dp(46));
    title = ui.center("Uyanık mısın? 🤓", 19, Color.WHITE, ui.black);
    head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
    head.addView(new View(this), dp(46), 1);
    col.addView(head);
    LinearLayout card = new LinearLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setGravity(Gravity.CENTER_HORIZONTAL);
    card.setBackground(ui.pill(Color.WHITE, 34, 0));
    card.setElevation(dp(8));
    card.setPadding(dp(14), dp(18), dp(14), dp(18));
    etk = ui.center("ERTELEMEK İÇİN ÇÖZ", 13, a, ui.black);
    card.addView(etk);
    question = new LinearLayout(this);
    question.setGravity(Gravity.CENTER);
    card.addView(question, Ui.lp(-1, -2, 0, dp(12), 0, dp(12)));
    boxes = new LinearLayout(this);
    boxes.setGravity(Gravity.CENTER);
    card.addView(boxes, -1, -2);
    col.addView(card, Ui.lp(-1, -2, 0, dp(16), 0, dp(16)));
    LinearLayout pad = new LinearLayout(this);
    pad.setOrientation(LinearLayout.VERTICAL);
    String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "✓"};
    LinearLayout row = null;
    for (int i = 0; i < 12; i++) {
      if (i % 3 == 0) { row = new LinearLayout(this); pad.addView(row, new LinearLayout.LayoutParams(-1, 0, 1)); }
      String k = keys[i];
      boolean ok = k.equals("✓");
      TextView t = ui.center(k, 28, ok ? Color.WHITE : k.equals("⌫") ? a : koyu, ui.black);
      t.setBackground(ui.raised(22, ok ? a : Color.WHITE, ok ? Ui.mix(a, Color.BLACK, .35f) : Ui.mix(Color.WHITE, a, .28f)));
      Ui.press(t);
      t.setOnClickListener(v -> key(k, card, pad, col));
      LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -1, 1);
      l.setMargins(dp(5), dp(5), dp(5), dp(5));
      row.addView(t, l);
    }
    col.addView(pad, new LinearLayout.LayoutParams(-1, 0, 1));
    root.addView(col, -1, -1);
    ui.enter(card, 0, 50, .85f, 450, 0);
    newQuestion();
  }

  private static int rnd(int from, int to) { return from + (int) (Math.random() * (to - from + 1)); }

  private void newQuestion() {
    String q;
    int x, y; String op;
    do {
      int t = rnd(0, 2);
      if (t == 0) { x = rnd(11, 49); y = rnd(3, 19); answer = x + y; op = "+"; }
      else if (t == 1) { x = rnd(21, 60); y = rnd(3, 19); answer = x - y; op = "−"; }
      else { x = rnd(2, 9); y = rnd(3, 9); answer = x * y; op = "×"; }
      q = x + op + y;
    } while (q.equals(last));
    last = q; typed = "";
    question.removeAllViews();
    String[] parts = {"" + x, op, "" + y};
    for (int i = 0; i < 3; i++) {
      TextView v = ui.label(parts[i], 54, i == 1 ? a : koyu, ui.black);
      question.addView(v, Ui.lp(-2, -2, dp(5), 0, dp(5), 0));
      ui.enter(v, 0, 0, .2f, 450, i * 70);
    }
    boxes();
  }

  private void boxes() {
    boxes.removeAllViews();
    int n = String.valueOf(answer).length();
    for (int i = 0; i < n; i++) {
      boolean full = i < typed.length();
      TextView t = ui.center(full ? typed.substring(i, i + 1) : "", 32, koyu, ui.black);
      GradientDrawable g = ui.pill(Ui.mix(Color.WHITE, a, .14f), 18, 0);
      if (full) g.setStroke(dp(3), a); else g.setStroke(dp(3), Ui.mix(Color.WHITE, a, .45f), dp(6), dp(5));
      t.setBackground(g);
      boxes.addView(t, Ui.lp(dp(54), dp(62), dp(4), 0, dp(4), 0));
      if (full && i == typed.length() - 1) ui.enter(t, 0, 0, .6f, 300, 0);
    }
  }

  private void key(String k, View card, View pad, LinearLayout col) {
    if (k.equals("⌫")) { if (!typed.isEmpty()) typed = typed.substring(0, typed.length() - 1); }
    else if (k.equals("✓")) {
      if (typed.isEmpty()) return;
      if (typed.equals(String.valueOf(answer))) { minutes(card, pad, col); return; }
      title.setText("Olmadı 🙈 Yenisini dene");
      ValueAnimator shake = ValueAnimator.ofFloat(0, -1, 1, -1, 1, 0);
      shake.setDuration(450);
      shake.addUpdateListener(an -> card.setTranslationX(dp(16) * (float) an.getAnimatedValue()));
      shake.start();
      newQuestion();
      return;
    } else if (typed.length() < String.valueOf(answer).length()) typed += k;
    boxes();
  }

  private void minutes(View card, View pad, LinearLayout col) {
    title.setText("Aferin, doğru! 💗");
    col.removeView(card);
    col.removeView(pad);
    LinearLayout list = new LinearLayout(this);
    list.setOrientation(LinearLayout.VERTICAL);
    list.setGravity(Gravity.CENTER_VERTICAL);
    Object[][] rows = {{5, "😌", "Azıcık daha"}, {10, "😴", "Bir şekerleme"}, {15, "🛌", "Derin uyku"}};
    int i = 0;
    for (Object[] r : rows) {
      TextView t = ui.label(r[1] + "   " + r[0] + " dakika\n" + r[2], 22, koyu, ui.black);
      t.setPadding(dp(22), dp(18), dp(22), dp(22));
      t.setBackground(ui.raised(30, Color.WHITE, Ui.mix(Color.WHITE, a, .28f)));
      Ui.press(t);
      int m = (Integer) r[0];
      t.setOnClickListener(v -> send(AlarmServis.ERTELE, m));
      list.addView(t, Ui.lp(-1, -2, 0, dp(9), 0, dp(9)));
      ui.enter(t, 0, 50, .85f, 500, i++ * 80);
    }
    col.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
    confetti();
  }

  private void confetti() {
    String[] e = {"💗", "✨", "⭐", "🎀", "💕"};
    for (int i = 0; i < 26; i++) {
      TextView t = ui.label(e[i % 5], 24, a, ui.bold);
      root.addView(t, Ui.at(getResources().getDisplayMetrics().widthPixels / 2, getResources().getDisplayMetrics().heightPixels / 3, -2, -2));
      double ang = i / 26.0 * 6.283;
      float r = dp(90 + (float) Math.random() * 150);
      t.animate().translationX((float) Math.cos(ang) * r).translationY((float) Math.sin(ang) * r + dp(60)).rotation(rnd(-90, 90))
          .alpha(0).scaleX(1.3f).scaleY(1.3f).setDuration(1000).withEndAction(() -> root.removeView(t)).start();
    }
  }

  /** Gökyüzü: dönen güneş ışınları, yanıp sönen yıldızlar, geçen bulutlar ve tepeler. */
  private final class Sky extends View {
    final Paint p = new Paint(1);
    final long start = SystemClock.uptimeMillis();
    final float[][] stars = new float[16][4];
    Sky() {
      super(AlarmEkrani.this);
      for (float[] s : stars) { s[0] = (float) Math.random(); s[1] = (float) Math.random() * .34f; s[2] = 8 + (float) Math.random() * 9; s[3] = (float) Math.random(); }
    }
    @Override protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight(), t = (SystemClock.uptimeMillis() - start) / 1000f;
      p.setShader(new LinearGradient(0, 0, 0, h, new int[]{koyu, a, 0xFFFFB38A, 0xFFFFE3A8}, new float[]{0, .48f, .76f, 1}, Shader.TileMode.CLAMP));
      c.drawRect(0, 0, w, h, p);
      p.setShader(null);
      p.setColor(0x1EFFFFFF);
      float cx = w / 2, cy = h * .47f, r = Math.max(w, h);
      RectF sun = new RectF(cx - r, cy - r, cx + r, cy + r);
      for (int i = 0; i < 16; i++) c.drawArc(sun, i * 22.5f + t * 6, 9, true, p);
      p.setColor(Color.WHITE);
      p.setTextAlign(Paint.Align.CENTER);
      for (float[] s : stars) {
        float k = .5f + .5f * (float) Math.cos((t / 1.8f + s[3]) * 6.283);
        p.setAlpha((int) (40 + 215 * k)); p.setTextSize(dp(s[2]) * (.5f + .5f * k));
        c.drawText("✦", s[0] * w, s[1] * h + dp(20), p);
      }
      p.setColor(0x80FFFFFF);
      for (int i = 0; i < 2; i++) {
        float k = ((t + i * 11) % 18) / 18f, x = -dp(140) + k * (w + dp(280)), y = h * (i == 0 ? .24f : .58f), s = i == 0 ? 1 : .7f;
        c.drawRoundRect(x, y, x + dp(110) * s, y + dp(34) * s, dp(17) * s, dp(17) * s, p);
        c.drawCircle(x + dp(44) * s, y, dp(26) * s, p);
        c.drawCircle(x + dp(73) * s, y + dp(4) * s, dp(19) * s, p);
      }
      p.setColor(Ui.mix(Color.WHITE, a, .55f));
      c.drawOval(-w * .3f, h * .87f, w * .7f, h * 1.11f, p);
      p.setColor(Ui.mix(Color.WHITE, a, .75f));
      c.drawOval(w * .35f, h * .89f, w * 1.35f, h * 1.13f, p);
      postInvalidateOnAnimation();
    }
  }

  /** Zıplayan alarm saati (WebView'deki SVG'nin aynısı, 200x200). */
  private final class Mascot extends View {
    final Paint p = new Paint(1);
    final long start = SystemClock.uptimeMillis();
    Mascot() { super(AlarmEkrani.this); }

    private void line(Canvas c, Path path, int color, float width) {
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(width); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(color);
      c.drawPath(path, p);
      p.setStyle(Paint.Style.FILL);
    }

    private void dot(Canvas c, float x, float y, float r, int color) { p.setColor(color); c.drawCircle(x, y, r, p); }

    @Override protected void onDraw(Canvas c) {
      float t = ((SystemClock.uptimeMillis() - start) % 1100) / 1100f, k = getWidth() / 200f;
      float angle = t > .55f ? 0 : 9 * (float) Math.sin(t / .55f * 3 * 6.283);
      c.scale(k, k);
      p.setAlpha(255);
      int wave = Ui.alpha(Color.WHITE, .25f + .75f * Math.abs((float) Math.sin(t * 6.283)));
      line(c, Ui.svg("M14 62q-14 22 0 46M186 62q14 22 0 46"), wave, 6);
      c.rotate(angle, 100, 190);
      line(c, Ui.svg("M62 172l-14 20M138 172l14 20"), koyu, 11);
      for (float x : new float[]{52, 148}) { dot(c, x, 46, 30, Color.WHITE); dot(c, x, 46, 24, a); }
      line(c, Ui.svg("M100 38V20"), koyu, 7);
      dot(c, 100, 18, 9, 0xFFFFD257);
      dot(c, 100, 110, 74, a);
      dot(c, 100, 110, 61, Color.WHITE);
      line(c, Ui.svg("M100 58v8M100 154v8M48 110h8M144 110h8"), Ui.alpha(a, .45f), 5);
      line(c, Ui.svg("M66 98q11-13 22 0M112 98q11-13 22 0"), koyu, 7);
      p.setColor(Ui.alpha(a, .4f));
      c.drawOval(54, 112, 76, 126, p);
      c.drawOval(124, 112, 146, 126, p);
      p.setColor(koyu);
      c.drawPath(Ui.svg("M84 120q16 30 32 0z"), p);
      postInvalidateOnAnimation();
    }
  }

  /** Ses tuşları alarmı kısamasın. */
  @Override public boolean dispatchKeyEvent(KeyEvent e) {
    int k = e.getKeyCode();
    if (k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_MUTE) return true;
    return super.dispatchKeyEvent(e);
  }

  /** Geri tuşu alarmı yanlışlıkla kapatmasın. */
  @Override public void onBackPressed() { }

  @Override protected void onDestroy() {
    if (AlarmServis.ekran == this) AlarmServis.ekran = null;
    super.onDestroy();
  }
}
