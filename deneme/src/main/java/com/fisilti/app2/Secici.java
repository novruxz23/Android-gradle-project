package com.fisilti.app2;

import android.content.ContentUris;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Fotoğraf ve video seçme penceresi. Uzun basınca favoriye eklenir. */
final class Secici {
  private final MesajActivity a;
  private final Ui ui;

  Secici(MesajActivity a) { this.a = a; ui = a.ui; }

  private int px(float v) { return ui.px(v); }

  /** Telefonun kendi dosya seçicisi: izin verilmezse ya da fotoğraf listede yoksa. */
  static void system(MesajActivity a) {
    a.startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("*/*")
        .putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"}).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 10);
  }

  private java.util.function.Consumer<List<Uri>> done; // null: sohbete gönder
  private FrameLayout host, layer;

  void open() {
    a.screen(0x61000000);
    show((FrameLayout) a.overlay, true);
  }

  /** Ortak albüme ekleme: galeri sayfasının üstünde açılır. */
  void into(FrameLayout host, java.util.function.Consumer<List<Uri>> done) {
    this.host = host;
    this.done = done;
    layer = new FrameLayout(a);
    layer.setBackgroundColor(0x61000000);
    layer.setOnClickListener(v -> close());
    host.addView(layer, -1, -1);
    show(layer, true);
  }

  boolean opened() { return layer != null && layer.getParent() != null; }

  void close() {
    if (done == null) a.close();
    else host.removeView(layer);
  }

  private void again() {
    if (done == null) { a.pick(); return; }
    layer.removeAllViews();
    show(layer, false);
  }

  private void show(FrameLayout parent, boolean animate) {
    List<Uri> all = new ArrayList<>();
    Set<String> favs = new HashSet<>(a.getSharedPreferences("mesaj", 0).getStringSet("fav", new HashSet<>()));
    if (a.tab == 2) for (String f : favs) all.add(Uri.parse(f));
    else {
      Uri base = a.tab == 1 ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
      try (Cursor q = a.getContentResolver().query(base, new String[]{"_id"}, "_display_name LIKE ?",
          new String[]{"%" + a.search + "%"}, "date_added DESC")) {
        while (q != null && q.moveToNext()) all.add(ContentUris.withAppendedId(base, q.getLong(0)));
      } catch (RuntimeException e) { a.say("Galeri okunamadı"); }
    }
    LinkedHashSet<Uri> chosen = new LinkedHashSet<>();

    LinearLayout sheet = new LinearLayout(a);
    sheet.setOrientation(LinearLayout.VERTICAL);
    sheet.setClickable(true);
    GradientDrawable bg = ui.grad(0, Ui.mix(ui.surf, ui.accent, .2f), ui.soft(.2f));
    float r = px(30);
    bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
    sheet.setBackground(bg);

    FrameLayout head = new FrameLayout(a);
    head.addView(ui.center(done == null ? "Galeri" : "Albüme ekle", 19, ui.fg, ui.black), -1, -1);
    TextView x = ui.center("✕", 18, ui.fg, ui.bold);
    x.setOnClickListener(v -> close());
    head.addView(x, new FrameLayout.LayoutParams(px(52), -1, Gravity.LEFT));
    TextView find = ui.center(a.search.isEmpty() ? "🔍" : "🔍✕", 17, ui.fg, ui.bold);
    find.setOnClickListener(v -> {
      if (a.search.isEmpty()) a.ask("Galeride ara", q -> { a.search = q; a.pick(); });
      else { a.search = ""; a.pick(); }
    });
    if (done == null) head.addView(find, new FrameLayout.LayoutParams(px(56), -1, Gravity.RIGHT));
    sheet.addView(head, -1, px(56));

    LinearLayout tabs = new LinearLayout(a);
    tabs.setPadding(px(10), 0, px(10), px(10));
    String[] names = {"📷 Tümü", "▶ Videolar", "★ Favoriler", "📁 Diğer"};
    for (int i = 0; i < (done == null ? 4 : 3); i++) {
      int n = i;
      boolean on = i == a.tab;
      TextView t = ui.center(names[i], 13, on ? Color.WHITE : ui.fg, ui.bold);
      t.setBackground(ui.pill(on ? ui.accent : ui.soft(.7f), 99, on ? 0 : ui.line));
      t.setOnClickListener(v -> {
        if (n == 3) { a.close(); system(a); return; }
        a.tab = n;
        again();
      });
      Ui.press(t);
      tabs.addView(t, Ui.lp(0, px(36), px(3), 0, px(3), 0));
      ((LinearLayout.LayoutParams) t.getLayoutParams()).weight = 1;
    }
    sheet.addView(tabs, -1, -2);

    String verb = done == null ? "Gönder" : "Ekle";
    TextView send = ui.primary(verb);
    int cell = (a.root.getWidth() - px(4)) / 3;
    FrameLayout middle = new FrameLayout(a);
    GridView grid = new GridView(a);
    grid.setNumColumns(3);
    grid.setHorizontalSpacing(px(2));
    grid.setVerticalSpacing(px(2));
    grid.setAdapter(new BaseAdapter() {
      public int getCount() { return all.size(); }
      public Object getItem(int i) { return all.get(i); }
      public long getItemId(int i) { return i; }
      public View getView(int i, View old, ViewGroup parent) {
        TextView mark = null;
        FrameLayout f = (FrameLayout) old;
        if (f == null) {
          f = new FrameLayout(a);
          f.setLayoutParams(new AbsListView.LayoutParams(cell, cell));
          ImageView v = new ImageView(a);
          v.setScaleType(ImageView.ScaleType.CENTER_CROP);
          f.addView(v, -1, -1);
          mark = ui.center("", 15, Color.WHITE, ui.black);
          mark.setShadowLayer(6, 0, 1, 0xCC000000);
          f.addView(mark, new FrameLayout.LayoutParams(px(34), px(34), Gravity.TOP | Gravity.RIGHT));
        }
        ImageView v = (ImageView) f.getChildAt(0);
        mark = (TextView) f.getChildAt(1);
        Uri uri = all.get(i);
        v.setTag(uri);
        v.setImageBitmap(null);
        v.setBackgroundColor(ui.soft(.5f));
        boolean on = chosen.contains(uri);
        v.setAlpha(on ? .55f : 1f);
        mark.setText(on ? "✔" : uri.toString().contains("/video/") ? "▶" : "");
        a.pool.execute(() -> {
          Bitmap t = a.thumb(uri);
          v.post(() -> { if (uri.equals(v.getTag()) && t != null) v.setImageBitmap(t); });
        });
        return f;
      }
    });
    grid.setOnItemClickListener((p, v, i, id) -> {
      Uri uri = all.get(i);
      if (!chosen.remove(uri)) chosen.add(uri);
      ((BaseAdapter) grid.getAdapter()).notifyDataSetChanged();
      send.setText(chosen.isEmpty() ? verb : verb + " (" + chosen.size() + ")");
    });
    grid.setOnItemLongClickListener((p, v, i, id) -> {
      String key = all.get(i).toString();
      boolean added = !favs.remove(key);
      if (added) favs.add(key);
      a.getSharedPreferences("mesaj", 0).edit().putStringSet("fav", new HashSet<>(favs)).apply();
      a.say(added ? "Favorilere eklendi" : "Favorilerden çıkarıldı");
      return true;
    });
    middle.addView(grid, -1, -1);
    if (all.isEmpty()) middle.addView(ui.center(a.tab == 2 ? "Favori yok. Fotoğrafa uzun bas." : "Burada bir şey yok.",
        14, ui.fg, ui.semi), -1, -1);
    sheet.addView(middle, new LinearLayout.LayoutParams(-1, 0, 1));
    send.setOnClickListener(v -> {
      if (chosen.isEmpty()) { a.say("Önce fotoğraf seç"); return; }
      close();
      if (done != null) { done.accept(new java.util.ArrayList<>(chosen)); return; }
      List<Boolean> videos = new java.util.ArrayList<>();
      for (Uri uri : chosen) videos.add(uri.toString().contains("/video/"));
      a.sendAll(new java.util.ArrayList<>(chosen), videos);
    });
    sheet.addView(send, Ui.lp(-1, px(54), px(16), px(10), px(16), px(16)));
    Surukle pull = new Surukle(a, grid, px(100), this::close);
    pull.addView(sheet, -1, -1);
    parent.addView(pull, new FrameLayout.LayoutParams(-1, a.tall * 7 / 8, Gravity.BOTTOM));
    if (animate) Ui.ready(pull, () -> {
      sheet.setTranslationY(sheet.getHeight());
      sheet.animate().translationY(0).setDuration(420).setInterpolator(new android.view.animation.PathInterpolator(.18f, 1.05f, .3f, 1)).start();
    });
  }
}
