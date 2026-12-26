package com.fisilti.app2;

import android.app.AlertDialog;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.*;

/**
 * İki telefon arasında ortak galeri ve albümler. Kayıtlar WebView'li uygulamayla aynı:
 * gal/p_id (fotoğraf) ve gal/a_id (albüm); dosyaların kendisi parça parça gider.
 */
final class Galeri {
  private static final String[][] ALBUMS = {{"all", "Tüm Fotoğraflar"}, {"fav", "Favoriler"}, {"shot", "Ekran Görüntüleri"},
      {"vid", "Videolar"}, {"dl", "Download"}, {"cam", "Camera"}};
  private final MesajActivity a;
  private final Ui ui;
  FrameLayout view;
  private GridView grid;
  private LinearLayout albumList;
  private ScrollView albumScroll;
  private TextView heading, count, tabPhotos, tabAlbums, back;
  private boolean showAlbums;
  private String album = "all";
  private final List<JSONObject> shown = new ArrayList<>();
  private final android.util.LruCache<String, Bitmap> cache = new android.util.LruCache<>(150);

  Galeri(MesajActivity a) { this.a = a; ui = a.ui; }

  private int px(float v) { return ui.px(v); }

  private List<JSONObject> photos(String album) {
    List<JSONObject> out = new ArrayList<>();
    for (Iterator<String> it = a.sync.docs.keys(); it.hasNext(); ) {
      String p = it.next();
      JSONObject d = a.sync.docs.optJSONObject(p);
      if (!p.startsWith("gal/p_") || d == null || d.optBoolean("del")) continue;
      if (album.equals("all") || (album.equals("fav") ? d.optBoolean("fav") : album.equals(d.optString("album")))) out.add(d);
    }
    Collections.sort(out, (x, y) -> Long.compare(y.optLong("ts"), x.optLong("ts")));
    return out;
  }

  private String albumName(String id, String fallback) {
    JSONObject d = a.sync.docs.optJSONObject("gal/a_" + id);
    return d == null || d.optString("name").isEmpty() ? fallback : d.optString("name");
  }

  FrameLayout open() {
    view = new FrameLayout(a);
    view.setClickable(true);
    view.setBackground(ui.grad(0, Ui.mix(ui.surf, Color.WHITE, .2f), Ui.mix(ui.surf, ui.accent, .2f)));
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    LinearLayout head = new LinearLayout(a);
    head.setGravity(Gravity.CENTER_VERTICAL);
    head.setPadding(px(10), px(12), px(14), px(8));
    back = ui.center("‹", 30, ui.accent, ui.black);
    back.setOnClickListener(v -> back());
    head.addView(back, px(40), px(44));
    LinearLayout names = new LinearLayout(a);
    names.setOrientation(LinearLayout.VERTICAL);
    heading = ui.label("", 24, ui.fg, ui.black);
    count = ui.label("", 12.5f, Ui.alpha(ui.fg, .65f), ui.semi);
    names.addView(heading);
    names.addView(count, Ui.lp(-2, -2, 0, px(3), 0, 0));
    head.addView(names, Ui.lp(0, -2, px(4), 0, 0, 0));
    ((LinearLayout.LayoutParams) names.getLayoutParams()).weight = 1;
    ImageView add = ui.iconView(Ui.I_PLUS, Color.WHITE, 22);
    add.setBackground(ui.pill(ui.accent, 99, 0));
    add.setElevation(px(4));
    add.setContentDescription("Fotoğraf ekle");
    Ui.press(add);
    add.setOnClickListener(v -> a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
        .setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"}).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 8));
    head.addView(add, px(44), px(44));
    col.addView(head, -1, -2);

    FrameLayout body = new FrameLayout(a);
    grid = new GridView(a);
    grid.setNumColumns(3);
    grid.setHorizontalSpacing(px(3));
    grid.setVerticalSpacing(px(3));
    grid.setPadding(px(3), 0, px(3), 0);
    grid.setAdapter(adapter);
    grid.setOnItemClickListener((p, v, i, id) -> show(shown.get(i)));
    body.addView(grid, -1, -1);
    albumScroll = new ScrollView(a);
    albumList = new LinearLayout(a);
    albumList.setOrientation(LinearLayout.VERTICAL);
    albumList.setPadding(px(12), 0, px(12), px(12));
    albumScroll.addView(albumList);
    body.addView(albumScroll, -1, -1);
    col.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));

    LinearLayout tabs = new LinearLayout(a);
    tabs.setPadding(px(20), px(8), px(20), px(14));
    tabPhotos = ui.center("Galeri", 15, ui.fg, ui.black);
    tabAlbums = ui.center("Albümler", 15, ui.fg, ui.black);
    tabPhotos.setOnClickListener(v -> { showAlbums = false; album = "all"; paint(true); });
    tabAlbums.setOnClickListener(v -> { showAlbums = true; paint(true); });
    tabs.addView(tabPhotos, new LinearLayout.LayoutParams(0, px(46), 1));
    tabs.addView(tabAlbums, new LinearLayout.LayoutParams(0, px(46), 1));
    col.addView(tabs, -1, -2);
    view.addView(col, -1, -1);
    paint(true);
    Ui.ready(view, () -> {
      view.setTranslationY(view.getHeight());
      view.animate().translationY(0).setDuration(450).setInterpolator(new android.view.animation.PathInterpolator(.18f, 1.05f, .3f, 1)).start();
    });
    return view;
  }

  private void back() {
    if (!showAlbums && !album.equals("all")) { showAlbums = true; album = "all"; paint(true); }
    else a.close();
  }

  void refresh() { if (view != null && view.getParent() != null) paint(false); }

  private void paint(boolean animate) {
    boolean lists = showAlbums;
    String name = "Galeri";
    for (String[] x : ALBUMS) if (x[0].equals(album) && !album.equals("all")) name = albumName(x[0], x[1]);
    heading.setText(lists ? "Albümler" : name);
    for (TextView t : new TextView[]{tabPhotos, tabAlbums}) {
      boolean on = (t == tabAlbums) == lists;
      t.setBackground(on ? ui.pill(ui.accent, 99, 0) : null);
      t.setTextColor(on ? Color.WHITE : ui.fg);
    }
    grid.setVisibility(lists ? View.GONE : View.VISIBLE);
    albumScroll.setVisibility(lists ? View.VISIBLE : View.GONE);
    shown.clear();
    shown.addAll(photos(album));
    count.setText(lists ? "Ortak albümleriniz" : shown.size() + " öğe · ikiniz de görürsünüz");
    adapter.notifyDataSetChanged();
    if (lists) albums(animate);
    if (animate) ui.enter(lists ? albumScroll : grid, 0, 30, .97f, 320, 0);
  }

  private void albums(boolean animate) {
    albumList.removeAllViews();
    LinearLayout row = null;
    int w = (a.root.getWidth() - px(40)) / 2;
    for (int i = 0; i < ALBUMS.length; i++) {
      String id = ALBUMS[i][0], name = albumName(id, ALBUMS[i][1]);
      if (i % 2 == 0) { row = new LinearLayout(a); albumList.addView(row); }
      List<JSONObject> in = photos(id);
      LinearLayout cell = new LinearLayout(a);
      cell.setOrientation(LinearLayout.VERTICAL);
      FrameLayout cover = new FrameLayout(a);
      cover.setBackground(ui.pill(Ui.mix(ui.surf, ui.accent, .18f), 22, 0));
      cover.setClipToOutline(true);
      Bitmap b = in.isEmpty() ? null : thumb(in.get(0));
      if (b != null) {
        ImageView v = new ImageView(a);
        v.setImageBitmap(b);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.addView(v, -1, -1);
      } else cover.addView(ui.center(id.equals("fav") ? "💗" : id.equals("vid") ? "🎬" : "🖼️", 34, Color.BLACK, ui.bold), -1, -1);
      cell.addView(cover, w, w);
      cell.addView(ui.label(name, 14.5f, ui.fg, ui.bold), Ui.lp(-2, -2, px(4), px(8), 0, 0));
      cell.addView(ui.label(String.valueOf(in.size()), 12, Ui.alpha(ui.fg, .6f), ui.medium), Ui.lp(-2, -2, px(4), px(4), 0, px(12)));
      Ui.press(cell);
      cell.setOnClickListener(v -> { album = id; showAlbums = false; paint(true); });
      if (!id.equals("all") && !id.equals("fav")) cell.setOnLongClickListener(v -> { rename(id, name); return true; });
      row.addView(cell, Ui.lp(w, -2, px(4), 0, px(4), 0));
      if (animate) ui.enter(cell, 0, 20, .85f, 420, i * 50);
    }
  }

  private void rename(String id, String old) {
    EditText e = new EditText(a);
    e.setText(old);
    e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
    new AlertDialog.Builder(a).setTitle("Albüm adı").setView(e).setNegativeButton("Vazgeç", null).setPositiveButton("Kaydet", (d, w) -> {
      String name = e.getText().toString().trim();
      if (name.isEmpty()) return;
      try { a.sync.write("gal/a_" + id, new JSONObject().put("id", id).put("name", name).put("cover", "").put("u", System.currentTimeMillis())); }
      catch (JSONException x) { }
      paint(false);
    }).show();
  }

  /** Küçük resim: önce küçük dosya, yoksa asıl dosya (ikisi de gerekince karşıdan istenir). */
  private Bitmap thumb(JSONObject d) {
    String key = d.optString("th");
    Bitmap b = cache.get(key);
    if (b != null) return b;
    String file = a.sync.assetPath(key);
    if (file == null) return null;
    b = a.small(file, px(140));
    if (b != null) cache.put(key, b);
    return b;
  }

  private final BaseAdapter adapter = new BaseAdapter() {
    public int getCount() { return shown.size(); }
    public Object getItem(int i) { return shown.get(i); }
    public long getItemId(int i) { return i; }
    public View getView(int i, View old, ViewGroup parent) {
      int cell = (a.root.getWidth() - px(12)) / 3;
      TextView badge;
      ImageView image;
      FrameLayout f = (FrameLayout) old;
      if (f == null) {
        f = new FrameLayout(a);
        f.setLayoutParams(new AbsListView.LayoutParams(cell, cell));
        image = new ImageView(a);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackgroundColor(Ui.mix(ui.surf, ui.accent, .18f));
        f.addView(image, -1, -1);
        badge = ui.label("", 15, Color.WHITE, ui.bold);
        badge.setShadowLayer(4, 0, 1, 0xAA000000);
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM);
        l.setMargins(px(6), 0, 0, px(6));
        f.addView(badge, l);
      } else {
        image = (ImageView) f.getChildAt(0);
        badge = (TextView) f.getChildAt(1);
      }
      JSONObject d = shown.get(i);
      image.setImageBitmap(thumb(d));
      badge.setText((d.optString("type").startsWith("video") ? "▶ " : "") + (d.optBoolean("fav") ? "💗" : ""));
      return f;
    }
  };

  /** Tam ekran görüntüleyici. */
  private void show(JSONObject d) {
    String file = a.sync.assetPath(d.optString("full"));
    boolean video = d.optString("type").startsWith("video");
    FrameLayout page = new FrameLayout(a);
    page.setBackgroundColor(Color.BLACK);
    page.setClickable(true);
    if (file == null) page.addView(ui.center("Karşı telefondan indiriliyor…\nBiraz sonra tekrar dene.", 15, Color.WHITE, ui.semi), -1, -1);
    else if (video) {
      VideoView v = new VideoView(a);
      v.setVideoPath(file);
      page.addView(v, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
      v.start();
    } else {
      ImageView v = new ImageView(a);
      v.setImageBitmap(a.small(file, a.root.getWidth() * 2));
      page.addView(v, -1, -1);
    }
    LinearLayout bar = new LinearLayout(a);
    bar.setGravity(Gravity.CENTER);
    String[] names = {"Kapat", d.optBoolean("fav") ? "💗 Favori" : "🤍 Favori", "İndir", "Sil"};
    for (int i = 0; i < 4; i++) {
      int n = i;
      TextView t = ui.center(names[i], 13.5f, Color.WHITE, ui.bold);
      t.setBackground(ui.pill(n == 3 ? 0xCCE5383B : 0x55FFFFFF, 99, 0));
      Ui.press(t);
      t.setOnClickListener(v -> {
        if (n == 0) view.removeView(page);
        else if (n == 1) {
          try {
            boolean fav = !d.optBoolean("fav");
            change(d, new JSONObject(d.toString()).put("fav", fav));
            d.put("fav", fav);
            t.setText(fav ? "💗 Favori" : "🤍 Favori");
          } catch (JSONException x) { }
          paint(false);
        } else if (n == 2) {
          if (file == null) { a.say("Henüz indirilmedi"); return; }
          try {
            String ext = video ? ".mp4" : d.optString("type").equals("image/png") ? ".png" : ".jpg";
            a.download(new JSONObject().put("file", file).put("name", d.optString("name", "foto").replaceAll("[\\\\/:*?\"<>|]", " ") + ext));
          } catch (JSONException x) { }
        } else new AlertDialog.Builder(a).setMessage("İkinizin albümünden de silinsin mi?").setNegativeButton("Vazgeç", null)
            .setPositiveButton("Sil", (x, w) -> {
              try { change(d, new JSONObject().put("id", d.optString("id")).put("del", true)); } catch (JSONException e) { }
              view.removeView(page);
              paint(false);
            }).show();
      });
      bar.addView(t, Ui.lp(0, px(42), px(4), 0, px(4), 0));
      ((LinearLayout.LayoutParams) t.getLayoutParams()).weight = 1;
    }
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    l.setMargins(px(10), 0, px(10), px(18));
    page.addView(bar, l);
    view.addView(page, -1, -1);
    ui.enter(page, 0, 0, .85f, 300, 0);
  }

  private void change(JSONObject old, JSONObject d) throws JSONException {
    a.sync.write("gal/p_" + old.optString("id"), d.put("u", System.currentTimeMillis()));
  }

  /** Seçilen dosyaları albüme ekler ve karşıya yollar. */
  void add(Intent data) {
    List<Uri> uris = new ArrayList<>();
    if (data.getClipData() != null)
      for (int i = 0; i < data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
    else if (data.getData() != null) uris.add(data.getData());
    String target = album;
    a.say("Ekleniyor…");
    a.pool.execute(() -> {
      int ok = 0;
      for (Uri u : uris) {
        JSONObject d = keep(u, target);
        if (d == null) continue;
        ok++;
        a.handler.post(() -> {
          a.sync.write("gal/p_" + d.optString("id"), d);
          a.sync.pushAsset(d.optString("th"), "image/jpeg");
          a.sync.pushAsset(d.optString("full"), d.optString("type"));
          if (a.gallery != null) a.gallery.refresh();
        });
      }
      int n = ok;
      a.handler.post(() -> a.say(n > 0 ? n + " öğe eklendi 💗" : "Eklenemedi (en fazla 50 MB)"));
    });
  }

  private JSONObject keep(Uri uri, String target) {
    File tmp = new File(a.getCacheDir(), "gal-" + System.nanoTime()), small = new File(tmp.getPath() + ".jpg");
    try {
      String type = a.getContentResolver().getType(uri);
      if (type == null) type = "image/jpeg";
      boolean video = type.startsWith("video");
      String name = "Fotoğraf";
      try (android.database.Cursor q = a.getContentResolver().query(uri, new String[]{"_display_name"}, null, null, null)) {
        if (q != null && q.moveToFirst()) name = q.getString(0).replaceAll("\\.[^.]+$", "");
      }
      try (InputStream in = a.getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(tmp)) {
        byte[] b = new byte[65536];
        long total = 0;
        for (int n; (n = in.read(b)) > 0; ) {
          if ((total += n) > 50_000_000) return null;
          out.write(b, 0, n);
        }
      }
      Bitmap t;
      if (video) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        r.setDataSource(tmp.getPath());
        t = r.getFrameAtTime(0);
        r.release();
      } else t = a.full(uri);
      if (t == null) return null;
      float k = Math.min(1, 480f / Math.max(t.getWidth(), t.getHeight()));
      t = Bitmap.createScaledBitmap(t, Math.max(1, Math.round(t.getWidth() * k)), Math.max(1, Math.round(t.getHeight() * k)), true);
      try (OutputStream out = new FileOutputStream(small)) { t.compress(Bitmap.CompressFormat.JPEG, 82, out); }
      String th = a.sync.keepAsset(small), full = a.sync.keepAsset(tmp);
      if (th == null || full == null) return null;
      long now = System.currentTimeMillis();
      boolean virtual = target.equals("all") || target.equals("fav");
      return new JSONObject().put("id", Long.toString(now, 36) + UUID.randomUUID().toString().substring(0, 5))
          .put("album", virtual ? (video ? "vid" : "cam") : target).put("name", name.length() > 60 ? name.substring(0, 60) : name)
          .put("type", type).put("fav", target.equals("fav")).put("ts", now).put("size", tmp.length()).put("th", th).put("full", full).put("u", now);
    } catch (Exception e) { return null; }
    finally { tmp.delete(); small.delete(); }
  }
}
