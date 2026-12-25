package com.fisilti.app2;

import android.app.Activity;
import android.content.Context;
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

  int px(float v) { return Math.round(v * u); }

  Typeface font(int w) {
    if (Build.VERSION.SDK_INT >= 26)
      return new Typeface.Builder(getAssets(), "font/dm.ttf").setFontVariationSettings("'wght' " + w + ", 'opsz' 14").build();
    return Typeface.createFromAsset(getAssets(), "font/dm.ttf");
  }

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    u = getResources().getDisplayMetrics().widthPixels / 392f;
    medium = font(500); semi = font(600);
    Bitmap bg = BitmapFactory.decodeResource(getResources(), R.drawable.m_bg);
    getWindow().setStatusBarColor(bg.getPixel(bg.getWidth() / 2, 0));
    getWindow().setNavigationBarColor(bg.getPixel(bg.getWidth() / 2, bg.getHeight() - 1));

    FrameLayout root = new FrameLayout(this);
    ImageView back = new ImageView(this);
    back.setImageBitmap(bg);
    back.setScaleType(ImageView.ScaleType.CENTER_CROP);
    root.addView(back, -1, -1);
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    root.addView(col, -1, -1);
    col.addView(image(R.drawable.m_top), -1, px(59));

    scroll = new ScrollView(this);
    feed = new LinearLayout(this);
    feed.setOrientation(LinearLayout.VERTICAL);
    feed.setPadding(px(16), px(14), px(18), px(14));
    scroll.addView(feed);
    col.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

    FrameLayout bar = new FrameLayout(this);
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
    input.addTextChangedListener(new TextWatcher() {
      public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
      public void onTextChanged(CharSequence s, int a, int c, int d) {}
      public void afterTextChanged(Editable s) {
        boolean typing = s.toString().trim().length() > 0;
        skin.setImageResource(typing ? R.drawable.m_c2 : R.drawable.m_c1);
        button.setVisibility(typing ? View.VISIBLE : View.GONE);
        input.getLayoutParams().width = px(typing ? 245 : 169);
        input.requestLayout();
      }
    });
    col.addView(bar, -1, px(72));
    setContentView(root);

    try { list = new JSONArray(getSharedPreferences("mesaj", 0).getString("list", "[]")); }
    catch (JSONException e) { list = new JSONArray(); }
    for (int i = 0; i < list.length(); i++) {
      JSONObject m = list.optJSONObject(i);
      if (m != null) add(m.optString("text"), m.optLong("ts"), false);
    }
    down();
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

  void send() {
    String t = input.getText().toString().trim();
    if (t.isEmpty()) return;
    long now = System.currentTimeMillis();
    try { list.put(new JSONObject().put("text", t).put("ts", now)); }
    catch (JSONException e) { return; }
    getSharedPreferences("mesaj", 0).edit().putString("list", list.toString()).apply();
    input.setText("");
    add(t, now, true);
    down();
  }

  void down() { scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN)); }

  void add(String text, long ts, boolean animate) {
    SimpleDateFormat f = new SimpleDateFormat("d MMMM", new Locale("tr"));
    String day = f.format(new Date(ts));
    boolean newDay = !day.equals(lastDay);
    if (newDay) {
      lastDay = day;
      TextView chip = new TextView(this);
      chip.setText("♡  " + (day.equals(f.format(new Date())) ? "Bugün" : day) + "  ♡");
      chip.setTypeface(semi);
      chip.setTextSize(0, 12 * u);
      chip.setTextColor(Color.WHITE);
      chip.setPadding(px(15), px(6), px(15), px(6));
      android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
      g.setColor(0xFFEE5C9C); g.setCornerRadius(px(99)); g.setStroke(px(1), 0xA6FFFFFF);
      chip.setBackground(g);
      LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
      l.gravity = Gravity.CENTER_HORIZONTAL;
      feed.addView(chip, l);
    } else if (last != null) { last.isLast = false; last.invalidate(); }
    Bubble v = new Bubble(this, text, new SimpleDateFormat("HH:mm", Locale.US).format(new Date(ts)), newDay);
    LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
    l.gravity = Gravity.END;
    l.topMargin = px(newDay ? 20 : 3);
    feed.addView(v, l);
    last = v;
    if (animate) {
      v.setScaleX(.6f); v.setScaleY(.6f); v.setAlpha(0);
      v.post(() -> { v.setPivotX(v.getWidth()); v.setPivotY(v.getHeight());
        v.animate().scaleX(1).scaleY(1).alpha(1).setDuration(480)
            .setInterpolator(new PathInterpolator(.2f, 1.25f, .35f, 1)).start(); });
    }
  }

  /** Balon: saat ve tik, orijinaldeki gibi son satıra sığarsa yanına, sığmazsa alta yazılır. */
  class Bubble extends View {
    final TextPaint tp = new TextPaint(1);
    final Paint p = new Paint(1);
    final String text, time;
    final boolean first;
    boolean isLast = true;
    StaticLayout layout;

    Bubble(Context c, String text, String time, boolean first) {
      super(c);
      this.text = text; this.time = time; this.first = first;
      tp.setTypeface(medium); tp.setTextSize(16.5f * u); tp.setColor(Color.WHITE);
      setContentDescription(text + " " + time);
    }

    @Override protected void onMeasure(int ws, int hs) {
      int max = px(248);
      layout = StaticLayout.Builder.obtain(text, 0, text.length(), tp, max)
          .setIncludePad(false).setLineSpacing(22.275f * u - tp.getFontSpacing(), 1).build();
      float wide = 0;
      for (int i = 0; i < layout.getLineCount(); i++) wide = Math.max(wide, layout.getLineWidth(i));
      float end = layout.getLineWidth(layout.getLineCount() - 1) + 78 * u;
      boolean fits = end <= max;
      setMeasuredDimension((int) Math.ceil(Math.max(wide, fits ? end : 66 * u)) + px(30),
          layout.getHeight() + px(fits ? 22 : 38));
    }

    @Override protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight(), big = 21 * u, small = 6 * u;
      float tr = first ? big : small, br = isLast ? small : big;
      Path shape = new Path();
      shape.addRoundRect(new RectF(u / 2, u / 2, w - u / 2, h - u / 2),
          new float[]{big, big, tr, tr, br, br, big, big}, Path.Direction.CW);
      p.setStyle(Paint.Style.FILL); p.setColor(0xFFF06BA5); c.drawPath(shape, p);
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(u); p.setColor(0x99FFFFFF); c.drawPath(shape, p);
      c.save(); c.translate(15 * u, 10 * u); layout.draw(c); c.restore();
      p.setStyle(Paint.Style.FILL); p.setColor(0xBFFFFFFF); p.setTypeface(medium); p.setTextSize(11 * u);
      c.drawText(time, w - 77 * u, h - 9 * u, p);
      c.save(); c.translate(w - 32 * u, h - 20 * u); c.scale(.86f * u, .86f * u);
      Path tick = new Path();
      tick.moveTo(2.5f, 8.5f); tick.rLineTo(3.5f, 3.5f); tick.rLineTo(7.5f, -8);
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f); p.setStrokeCap(Paint.Cap.ROUND);
      c.drawPath(tick, p); c.restore();
    }
  }
}
