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

  private final android.util.LruCache<String, Bitmap> cache = new android.util.LruCache<>(120);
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

  private List<Uri> query(Set<String> favs) {
    List<Uri> all = new ArrayList<>();
    if (a.tab == 2) for (String f : favs) all.add(Uri.parse(f));
    else {
      Uri base = a.tab == 1 ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
      try (Cursor q = a.getContentResolver().query(base, new String[]{"_id"}, "_display_name LIKE ?",
          new String[]{"%" + a.search + "%"}, "date_added DESC")) {
        while (q != null && q.moveToNext()) all.add(ContentUris.withAppendedId(base, q.getLong(0)));
      } catch (RuntimeException e) { a.say("Galeri okunamadı"); }
    }
    return all;
  }

  private void mark(FrameLayout f, Uri uri, boolean on) {
    f.getChildAt(0).setAlpha(on ? .55f : 1f);
    ((TextView) f.getChildAt(1)).setText(on ? "✔" : uri.toString().contains("/video/") ? "▶" : "");
  }

  private void show(FrameLayout parent, boolean animate) {
    Set<String> favs = new HashSet<>(a.getSharedPreferences("mesaj", 0).getStringSet("fav", new HashSet<>()));
    List<Uri> all = query(favs);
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
    Runnable[] reload = {null};
    find.setOnClickListener(v -> {
      if (a.search.isEmpty()) a.ask("Galeride ara", q -> { a.search = q; find.setText(q.isEmpty() ? "🔍" : "🔍✕"); reload[0].run(); });
      else { a.search = ""; find.setText("🔍"); reload[0].run(); }
    });
    if (done == null) head.addView(find, new FrameLayout.LayoutParams(px(56), -1, Gravity.RIGHT));
    sheet.addView(head, -1, px(56));

    LinearLayout tabs = new LinearLayout(a);
    tabs.setPadding(px(10), 0, px(10), px(10));
    String[] names = {"📷 Tümü", "▶ Videolar", "★ Favoriler", "📁 Diğer"};
    TextView[] tab = new TextView[4];
    Runnable paint = () -> {
      for (int i = 0; i < 4; i++) {
        if (tab[i] == null) continue;
        boolean on = i == a.tab;
        tab[i].setTextColor(on ? Color.WHITE : ui.fg);
        tab[i].setBackground(ui.pill(on ? ui.accent : ui.soft(.7f), 99, on ? 0 : ui.line));
      }
    };
    for (int i = 0; i < (done == null ? 4 : 3); i++) {
      int n = i;
      tab[i] = ui.center(names[i], 13, ui.fg, ui.bold);
      tab[i].setOnClickListener(v -> {
        if (n == 3) { a.close(); system(a); return; }
        a.tab = n;
        paint.run();
        reload[0].run();
      });
      Ui.press(tab[i]);
      tabs.addView(tab[i], Ui.lp(0, px(36), px(3), 0, px(3), 0));
      ((LinearLayout.LayoutParams) tab[i].getLayoutParams()).weight = 1;
    }
    paint.run();
    sheet.addView(tabs, -1, -2);

    String verb = done == null ? "Gönder" : "Ekle";
    TextView send = ui.primary(verb);
    int cell = (a.root.getWidth() - px(4)) / 3;
    FrameLayout middle = new FrameLayout(a);
    GridView grid = new GridView(a);
    grid.setVerticalScrollBarEnabled(false);
    grid.setNumColumns(3);
    grid.setHorizontalSpacing(px(2));
    grid.setVerticalSpacing(px(2));
    grid.setAdapter(new BaseAdapter() {
      public int getCount() { return all.size(); }
      public Object getItem(int i) { return all.get(i); }
      public long getItemId(int i) { return i; }
      public View getView(int i, View old, ViewGroup parent) {
        FrameLayout f = (FrameLayout) old;
        if (f == null) {
          f = new FrameLayout(a);
          f.setLayoutParams(new AbsListView.LayoutParams(cell, cell));
          ImageView v = new ImageView(a);
          v.setScaleType(ImageView.ScaleType.CENTER_CROP);
          v.setBackgroundColor(ui.soft(.5f));
          f.addView(v, -1, -1);
          TextView t = ui.center("", 15, Color.WHITE, ui.black);
          t.setShadowLayer(6, 0, 1, 0xCC000000);
          f.addView(t, new FrameLayout.LayoutParams(px(34), px(34), Gravity.TOP | Gravity.RIGHT));
        }
        ImageView v = (ImageView) f.getChildAt(0);
        Uri uri = all.get(i);
        mark(f, uri, chosen.contains(uri));
        if (!uri.equals(v.getTag())) { // aynı kare yeniden boşaltılmaz: beyaz yanıp sönme olmaz
          v.setTag(uri);
          Bitmap have = cache.get(uri.toString());
          v.setImageBitmap(have);
          if (have == null) a.pool.execute(() -> {
            if (!uri.equals(v.getTag())) return;
            Bitmap t = a.thumb(uri);
            if (t == null) return;
            a.handler.post(() -> { cache.put(uri.toString(), t); if (uri.equals(v.getTag())) v.setImageBitmap(t); });
          });
        }
        return f;
      }
    });
    grid.setOnItemClickListener((p, v, i, id) -> {
      Uri uri = all.get(i);
      if (!chosen.remove(uri)) chosen.add(uri);
      mark((FrameLayout) v, uri, chosen.contains(uri));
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
    TextView none = ui.center("", 14, ui.fg, ui.semi);
    middle.addView(none, -1, -1);
    Runnable empty = () -> none.setText(!all.isEmpty() ? "" : a.tab == 2 ? "Favori yok. Fotoğrafa uzun bas." : "Burada bir şey yok.");
    empty.run();
    reload[0] = () -> {
      all.clear();
      all.addAll(query(favs));
      ((BaseAdapter) grid.getAdapter()).notifyDataSetChanged();
      grid.setSelection(0);
      empty.run();
    };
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
