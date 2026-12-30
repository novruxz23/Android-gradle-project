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
  private boolean showAlbums;
  private String album; // null: ana sayfa ya da albüm listesi
  private final List<JSONObject> shown = new ArrayList<>();
  private ImageView add;
  private Secici picker;
  private boolean wantsPick;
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

  private FrameLayout body;
  private Gul.Yagmur rain;
  private LinearLayout nav;
  private View pill;

  /** soft: yaprak kalpten gelince alttan kaymak yerine yumuşakça belirir. */
  FrameLayout open(boolean soft) {
    showAlbums = false;
    album = null;
    folder = null;
    picker = null;
    view = new FrameLayout(a);
    view.setClickable(true);
    view.setBackgroundColor(Gul.ZEMIN);
    body = new FrameLayout(a);
    view.addView(body, -1, -1);
    rain = new Gul.Yagmur(a);

    nav = new LinearLayout(a) {
      @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        movePill(false);
      }
    };
    FrameLayout bar = new FrameLayout(a);
    bar.setBackground(ui.pill(0xB3FFD7EB, 30, 0xCCFFFFFF));
    pill = new View(a);
    pill.setBackground(ui.pill(0xD9FFF0F8, 26, Color.WHITE));
    bar.addView(pill, new FrameLayout.LayoutParams(1, px(52)));
    String[] icons = {Ui.I_GALLERY, Ui.I_HEART}, names = {"Galeri", "Albümler"};
    for (int i = 0; i < 2; i++) {
      boolean albums = i == 1;
      LinearLayout b = new LinearLayout(a);
      b.setOrientation(LinearLayout.VERTICAL);
      b.setGravity(Gravity.CENTER);
      b.addView(ui.iconView(icons[i], Gul.YAZI, 22), px(24), px(24));
      b.addView(ui.center(names[i], 12.5f, Gul.YAZI, ui.bold), -2, -2);
      b.setOnClickListener(v -> {
        if (showAlbums == albums) return;
        rain.burst(v.getX() + nav.getLeft() + bar.getLeft() + v.getWidth() / 2f, view.getHeight() - px(50), 9);
        showAlbums = albums;
        album = null;
        folder = null;
        movePill(true);
        paint(true, albums ? 1 : -1);
      });
      nav.addView(b, new LinearLayout.LayoutParams(0, px(52), 1));
    }
    bar.addView(nav, -1, px(52));
    bar.setPadding(px(6), px(5), px(6), px(5));
    FrameLayout.LayoutParams nl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    nl.setMargins(px(22), 0, px(22), px(8));
    view.addView(bar, nl);
    view.addView(rain, -1, -1);
    FrameLayout.LayoutParams xl = new FrameLayout.LayoutParams(px(48), px(44));
    xl.setMargins(px(10), px(10), 0, 0);
    view.addView(Gul.geri(a, this::back), xl);
    add = ui.iconView(Ui.I_PLUS, 0xFFD0307F, 22);
    add.setBackground(ui.pill(0xF2FFEBF5, 99, Color.WHITE));
    add.setContentDescription("Fotoğraf ekle");
    Ui.press(add);
    add.setOnClickListener(v -> {
      if (a.mediaAllowed()) choose();
      else { wantsPick = true; a.askMedia(); }
    });
    FrameLayout.LayoutParams al = new FrameLayout.LayoutParams(px(42), px(42), Gravity.RIGHT);
    al.setMargins(0, px(11), px(12), 0);
    view.addView(add, al);
    paint(true, 0);
    view.setAlpha(0);
    Ui.ready(view, () -> {
      if (soft) {
        view.setScaleX(1.04f); view.setScaleY(1.04f);
        view.animate().alpha(1).scaleX(1).scaleY(1).setDuration(900).start();
      } else {
        view.setAlpha(1);
        view.setTranslationY(view.getHeight());
        view.animate().translationY(0).setDuration(520).setInterpolator(new android.view.animation.PathInterpolator(.18f, 1.05f, .3f, 1)).start();
      }
    });
    return view;
  }

  private void movePill(boolean animate) {
    int half = nav.getWidth() / 2;
    if (half <= 0) return;
    if (pill.getLayoutParams().width != half) {
      pill.getLayoutParams().width = half;
      pill.post(pill::requestLayout);
    }
    float x = showAlbums ? half : 0;
    if (animate) pill.animate().translationX(x).setDuration(550).setInterpolator(Ui.spring()).start();
    else pill.setTranslationX(x);
  }

  private View viewer;

  /** Telefonun geri tuşu: önce fotoğrafı, sonra albümü kapatır. */
  boolean geriTusu() {
    if (picker != null && picker.opened()) { picker.close(); return true; }
    if (viewer != null && viewer.getParent() == view) { view.removeView(viewer); return true; }
    if (album == null && folder == null) return false;
    back();
    return true;
  }

  private void back() {
    if (album == null && folder == null) { a.close(); return; }
    album = null;
    folder = null;
    paint(true, -1);
  }

  void refresh() { if (view != null && view.getParent() != null) paint(false, 0); }

  /** dir: 0 ilk açılış ya da yenileme, 1 sağdan, -1 soldan kayarak gelir. */
  private void paint(boolean animate, int dir) {
    View old = body.getChildCount() > 0 ? body.getChildAt(body.getChildCount() - 1) : null;
    if (folder != null && !animate) return; // telefon klasörü eşitlemeden etkilenmez
    int scrolled = 0;
    if (!animate && album != null && grid != null) scrolled = grid.getFirstVisiblePosition();
    View next;
    if (folder != null) next = device(animate);
    else if (album != null) next = grid(animate);
    else if (showAlbums) next = albums(animate);
    else next = home(animate && dir == 0);
    boolean top = album == null && folder == null;
    ((View) nav.getParent()).setVisibility(top ? View.VISIBLE : View.GONE);
    int plus = album != null ? View.VISIBLE : View.GONE; // ana sayfada ve listede "+" yok
    if (add.getVisibility() != plus) {
      add.setVisibility(plus);
      if (plus == View.VISIBLE) ui.enter(add, 0, 0, .2f, 520, 250);
    }
    body.addView(next, -1, -1);
    if (scrolled > 0) grid.setSelection(scrolled);
    if (old == null) return;
    if (dir == 0) { body.removeView(old); return; }
    int w = view.getWidth();
    next.setTranslationX(dir * w);
    next.animate().translationX(0).setDuration(460).start();
    old.animate().translationX(-dir * w).setDuration(460).withEndAction(() -> body.removeView(old)).start();
  }

  private View home(boolean entrance) {
    GulEv ev = new GulEv(a, rain, entrance, i -> {
      if (album != null || showAlbums) return;
      album = ALBUMS[i][0];
      paint(true, 1);
    });
    for (int i = 0; i < ALBUMS.length; i++) {
      List<JSONObject> in = photos(ALBUMS[i][0]);
      ev.names[i] = albumName(ALBUMS[i][0], ALBUMS[i][1]);
      ev.counts[i] = in.size();
      ev.covers[i] = in.isEmpty() ? null : thumb(in.get(0));
    }
    return ev;
  }

  private String name(String id) {
    for (String[] x : ALBUMS) if (x[0].equals(id)) return albumName(x[0], x[1]);
    return "Galeri";
  }

  private View grid(boolean animate) {
    FrameLayout page = new FrameLayout(a);
    page.setBackgroundColor(Gul.ZEMIN);
    page.setClickable(true);
    shown.clear();
    shown.addAll(photos(album));
    grid = new GridView(a);
    grid.setNumColumns(3);
    grid.setHorizontalSpacing(px(6));
    grid.setVerticalSpacing(px(6));
    grid.setPadding(px(10), px(72), px(10), px(30));
    grid.setClipToPadding(false);
    grid.setVerticalScrollBarEnabled(false);
    grid.setSelector(new android.graphics.drawable.ColorDrawable(0));
    grid.setAdapter(adapter);
    grid.setOnItemClickListener((p, v, i, id) -> show(shown.get(i)));
    if (animate) {
      android.view.animation.AnimationSet pop = new android.view.animation.AnimationSet(false);
      pop.addAnimation(new android.view.animation.ScaleAnimation(.6f, 1, .6f, 1, 1, .5f, 1, .5f));
      pop.addAnimation(new android.view.animation.AlphaAnimation(0, 1));
      pop.setDuration(500);
      pop.setInterpolator(Ui.spring());
      grid.setLayoutAnimation(new android.view.animation.LayoutAnimationController(pop, .07f));
    }
    page.addView(grid, -1, -1);
    TextView title = heading(page, name(album) + " ♡");
    String id = album;
    if (!id.equals("all") && !id.equals("fav")) title.setOnLongClickListener(v -> { rename(id, name(id)); return true; });
    if (shown.isEmpty()) page.addView(ui.center("Henüz bir şey yok\n＋ ile ekleyebilirsin", 15, 0xFFA93B83, ui.bold), -1, -1);
    return page;
  }

  private TextView heading(FrameLayout page, String text) {
    TextView t = ui.center(text, 20, Gul.PEMBE, ui.black);
    t.setBackgroundColor(0xEBFBBFDA);
    t.setPadding(px(62), 0, px(62), 0);
    t.setSingleLine();
    t.setEllipsize(TextUtils.TruncateAt.END);
    page.addView(t, new FrameLayout.LayoutParams(-1, px(64), Gravity.TOP));
    return t;
  }

  /* ---- Albümler: telefonun kendi klasörleri ---- */

  private static final class Folder {
    final String name;
    final List<Uri> items = new ArrayList<>();
    Folder(String name) { this.name = name; }
  }

  private Folder folder;
  private List<Folder> folders; // son okunan liste

  private static boolean video(Uri u) { return u.toString().contains("/video/"); }

  private List<Folder> scan() {
    Folder all = new Folder("Tüm Fotoğraflar");
    Map<String, Folder> map = new LinkedHashMap<>();
    Uri files = android.provider.MediaStore.Files.getContentUri("external");
    try (android.database.Cursor q = a.getContentResolver().query(files,
        new String[]{"_id", "media_type", "bucket_id", "bucket_display_name"}, "media_type IN (1,3)", null, "date_added DESC")) {
      while (q != null && q.moveToNext()) {
        Uri u = ContentUris.withAppendedId(q.getInt(1) == 3 ? android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            : android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, q.getLong(0));
        String key = String.valueOf(q.getString(2)), name = q.getString(3);
        all.items.add(u);
        Folder f = map.get(key);
        if (f == null) map.put(key, f = new Folder(name == null ? "Diğer" : name));
        f.items.add(u);
      }
    } catch (RuntimeException e) { }
    List<Folder> out = new ArrayList<>(map.values());
    Collections.sort(out, (x, y) -> y.items.size() - x.items.size());
    out.add(0, all);
    return out;
  }

  /** Küçük resim arka planda okunur. */
  private void show(ImageView v, Uri uri) {
    String key = uri.toString();
    v.setTag(key);
    Bitmap b = cache.get(key);
    v.setImageBitmap(b);
    if (b != null) return;
    a.pool.execute(() -> {
      if (!key.equals(v.getTag())) return; // hızlı kaydırmada geçilen kareyi okuma
      Bitmap t = a.thumb(uri);
      if (t == null) return;
      a.handler.post(() -> {
        cache.put(key, t);
        if (key.equals(v.getTag())) { v.setImageBitmap(t); v.setAlpha(0f); v.animate().alpha(1).setDuration(220).start(); }
      });
    });
  }

  private View albums(boolean animate) {
    FrameLayout page = new FrameLayout(a);
    page.setBackgroundColor(Gul.ZEMIN);
    page.setClickable(true);
    ScrollView sc = new ScrollView(a);
    sc.setVerticalScrollBarEnabled(false);
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(px(18), px(72), px(18), px(96));
    sc.addView(col);
    page.addView(sc, -1, -1);
    heading(page, "Albümler ♡");
    if (!a.mediaAllowed()) {
      col.addView(ui.center("Telefonundaki albümler burada görünür", 15, Gul.YAZI, ui.bold), Ui.lp(-1, -2, 0, px(60), 0, px(18)));
      TextView ok = ui.primary("Fotoğraflara izin ver");
      ok.setOnClickListener(v -> a.askMedia());
      col.addView(ok, -1, px(56));
      return page;
    }
    if (folders != null) cards(col, animate);
    else col.addView(ui.center("Yükleniyor…", 15, Gul.YAZI, ui.bold), Ui.lp(-1, -2, 0, px(40), 0, 0));
    new Thread(() -> {
      List<Folder> found = scan();
      a.handler.post(() -> {
        boolean first = folders == null;
        boolean same = !first && folders.size() == found.size() && folders.get(0).items.size() == found.get(0).items.size();
        folders = found;
        if (!same && col.isAttachedToWindow()) { col.removeAllViews(); cards(col, first); }
      });
    }).start();
    return page;
  }

  private void cards(LinearLayout col, boolean animate) {
    int i = 0;
    for (Folder f : folders) {
      LinearLayout card = new LinearLayout(a);
      card.setGravity(Gravity.CENTER_VERTICAL);
      card.setPadding(px(12), px(12), px(14), px(12));
      card.setBackground(ui.pill(0x9EFFEBF5, 20, 0xB3FFFFFF));
      ImageView cover = new ImageView(a);
      cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
      cover.setBackground(ui.pill(0xCCFFD0E6, 16, Color.WHITE));
      cover.setClipToOutline(true);
      if (!f.items.isEmpty()) show(cover, f.items.get(0));
      card.addView(cover, px(64), px(64));
      LinearLayout texts = new LinearLayout(a);
      texts.setOrientation(LinearLayout.VERTICAL);
      texts.addView(ui.label(f.name, 16, Gul.YAZI, ui.bold));
      texts.addView(ui.label(f.items.size() + " öğe", 13, Ui.alpha(Gul.YAZI, .7f), ui.medium));
      card.addView(texts, Ui.lp(0, -2, px(14), 0, 0, 0));
      ((LinearLayout.LayoutParams) texts.getLayoutParams()).weight = 1;
      card.addView(ui.label("›", 22, 0xFFE0428E, ui.bold));
      Ui.press(card);
      card.setOnClickListener(v -> { folder = f; paint(true, 1); });
      col.addView(card, Ui.lp(-1, -2, 0, 0, 0, px(11)));
      if (animate && i < 9) ui.enter(card, -40, 0, .92f, 600, 60 + i++ * 70);
    }
  }

  private View device(boolean animate) {
    Folder f = folder;
    FrameLayout page = new FrameLayout(a);
    page.setBackgroundColor(Gul.ZEMIN);
    page.setClickable(true);
    GridView g = new GridView(a);
    g.setNumColumns(3);
    g.setHorizontalSpacing(px(6));
    g.setVerticalSpacing(px(6));
    g.setPadding(px(10), px(72), px(10), px(30));
    g.setClipToPadding(false);
    g.setVerticalScrollBarEnabled(false);
    g.setSelector(new android.graphics.drawable.ColorDrawable(0));
    int cell = (a.root.getWidth() - px(32)) / 3;
    g.setAdapter(new BaseAdapter() {
      public int getCount() { return f.items.size(); }
      public Object getItem(int i) { return f.items.get(i); }
      public long getItemId(int i) { return i; }
      public View getView(int i, View old, ViewGroup parent) {
        FrameLayout tile = (FrameLayout) old;
        if (tile == null) {
          tile = new FrameLayout(a);
          tile.setLayoutParams(new AbsListView.LayoutParams(cell, cell));
          ImageView v = new ImageView(a);
          v.setScaleType(ImageView.ScaleType.CENTER_CROP);
          v.setBackground(ui.pill(0x66FFFFFF, 16, 0));
          v.setClipToOutline(true);
          tile.addView(v, -1, -1);
          TextView mark = ui.label("▶", 15, Color.WHITE, ui.bold);
          mark.setShadowLayer(4, 0, 1, 0xAA000000);
          FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM);
          l.setMargins(px(8), 0, 0, px(6));
          tile.addView(mark, l);
        }
        Uri u = f.items.get(i);
        show((ImageView) tile.getChildAt(0), u);
        tile.getChildAt(1).setVisibility(video(u) ? View.VISIBLE : View.GONE);
        return tile;
      }
    });
    g.setOnItemClickListener((p, v, i, id) -> open(f.items.get(i)));
    if (animate) {
      android.view.animation.AnimationSet pop = new android.view.animation.AnimationSet(false);
      pop.addAnimation(new android.view.animation.ScaleAnimation(.6f, 1, .6f, 1, 1, .5f, 1, .5f));
      pop.addAnimation(new android.view.animation.AlphaAnimation(0, 1));
      pop.setDuration(420);
      pop.setInterpolator(Ui.spring());
      g.setLayoutAnimation(new android.view.animation.LayoutAnimationController(pop, .05f));
    }
    page.addView(g, -1, -1);
    heading(page, f.name + " ♡");
    return page;
  }

  /** Telefondaki fotoğraf: büyük göster; ortak albüme ekle ya da sohbete gönder. */
  private void open(Uri uri) {
    FrameLayout page = new FrameLayout(a);
    page.setBackgroundColor(Color.BLACK);
    page.setClickable(true);
    if (video(uri)) {
      VideoView v = new VideoView(a);
      v.setVideoURI(uri);
      page.addView(v, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
      v.start();
    } else {
      ImageView v = new ImageView(a);
      page.addView(v, -1, -1);
      a.pool.execute(() -> {
        try {
          Bitmap b = a.full(uri);
          a.handler.post(() -> v.setImageBitmap(b));
        } catch (Exception e) { a.handler.post(() -> a.say("Açılamadı")); }
      });
    }
    LinearLayout bar = new LinearLayout(a);
    String[] names = {"Kapat", "💗 Ortak albüme", "Sohbete gönder"};
    for (int i = 0; i < 3; i++) {
      int n = i;
      TextView t = ui.center(names[i], 13.5f, Color.WHITE, ui.bold);
      t.setBackground(ui.pill(n == 0 ? 0x55FFFFFF : Ui.alpha(ui.accent, .9f), 99, 0));
      Ui.press(t);
      t.setOnClickListener(v -> {
        if (n == 0) view.removeView(page);
        else if (n == 1) { view.removeView(page); add(Collections.singletonList(uri)); }
        else { a.close(); a.sendAll(Collections.singletonList(uri), Collections.singletonList(video(uri))); }
      });
      bar.addView(t, Ui.lp(0, px(44), px(4), 0, px(4), 0));
      ((LinearLayout.LayoutParams) t.getLayoutParams()).weight = n == 0 ? .7f : 1.2f;
    }
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    l.setMargins(px(10), 0, px(10), px(18));
    page.addView(bar, l);
    view.addView(page, -1, -1);
    viewer = page;
    ui.enter(page, 0, 0, .85f, 300, 0);
  }

  /** Uygulamanın kendi galeri seçicisi. */
  private void choose() {
    picker = new Secici(a);
    picker.into(view, this::add);
  }

  /** İzin penceresinden dönüş. */
  void allowed(boolean ok) {
    boolean pick = wantsPick;
    wantsPick = false;
    if (!ok) { a.say("İzin verilmedi"); return; }
    if (pick) choose(); else paint(true, 0);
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
      paint(false, 0);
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
      int cell = (a.root.getWidth() - px(32)) / 3;
      TextView badge;
      ImageView image;
      FrameLayout f = (FrameLayout) old;
      if (f == null) {
        f = new FrameLayout(a);
        f.setLayoutParams(new AbsListView.LayoutParams(cell, cell));
        image = new ImageView(a);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackground(ui.pill(0x66FFFFFF, 16, 0));
        image.setClipToOutline(true);
        f.addView(image, -1, -1);
        badge = ui.label("", 15, Color.WHITE, ui.bold);
        badge.setShadowLayer(4, 0, 1, 0xAA000000);
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM);
        l.setMargins(px(6), 0, 0, px(6));
        f.addView(badge, l);
        View edge = new View(a);
        edge.setBackground(ui.pill(0, 16, 0xCCFFFFFF));
        f.addView(edge, -1, -1);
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
          paint(false, 0);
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
              paint(false, 0);
            }).show();
      });
      bar.addView(t, Ui.lp(0, px(42), px(4), 0, px(4), 0));
      ((LinearLayout.LayoutParams) t.getLayoutParams()).weight = 1;
    }
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    l.setMargins(px(10), 0, px(10), px(18));
    page.addView(bar, l);
    view.addView(page, -1, -1);
    viewer = page;
    ui.enter(page, 0, 0, .85f, 300, 0);
  }

  private void change(JSONObject old, JSONObject d) throws JSONException {
    a.sync.write("gal/p_" + old.optString("id"), d.put("u", System.currentTimeMillis()));
  }

  /** Seçilen dosyaları albüme ekler ve karşıya yollar. */
  private void add(List<Uri> uris) {
    String target = album == null ? "all" : album;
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
