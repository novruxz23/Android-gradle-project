package com.fisilti.app2;

import android.Manifest;
import android.app.NotificationManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Girişte bütün izinler tek ekranda, sırayla istenir; hepsi verilmeden geçilmez. */
final class Izinler {
  static final int KOD = 11;

  private static final int BILDIRIM = 0, KAMERA = 1, MIKROFON = 2, KONUM = 3, ARKAPLAN = 4, MEDYA = 5,
      PIL = 6, TAMEKRAN = 7, ALARM = 8, OTOBASLAT = 9, XIAOMI = 10, SAYI = 11;
  private static final String[][] YAZI = {
      {"🔔 Bildirimler", "Mesaj ve arama haber versin"},
      {"📷 Kamera", "Fotoğraf ve görüntülü arama"},
      {"🎤 Mikrofon", "Sesli mesaj ve arama"},
      {"📍 Konum", "Kesin konum"},
      {"🗺️ Arka planda konum", "\"Her zaman izin ver\" seç"},
      {"🖼️ Fotoğraf ve videolar", "\"Tümüne izin ver\" seç"},
      {"🔋 Pil kısıtlaması yok", "Telefon uygulamayı uyutmasın"},
      {"📲 Tam ekran arama", "Kilitliyken de çalsın"},
      {"⏰ Alarm", "Alarm tam vaktinde çalsın"},
      {"🚀 Otomatik başlatma", "Listede Fisilti2'yi aç"},
      {"🪟 Diğer izinler", "Kilit ekranında göster ve açılır pencere: izin ver"}};

  private final MesajActivity a;
  private final Ui ui;
  private FrameLayout view;
  private LinearLayout rows;
  private int last = -1;

  Izinler(MesajActivity a) { this.a = a; ui = a.ui; }

  boolean active() { return view != null; }

  private int px(float v) { return ui.px(v); }

  private SharedPreferences sp() { return a.getSharedPreferences("mesaj", 0); }

  private static boolean xiaomi() {
    String m = (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase(Locale.ROOT);
    return m.contains("xiaomi") || m.contains("redmi") || m.contains("poco");
  }

  private static String[] perms(int i) {
    switch (i) {
      case BILDIRIM: return Build.VERSION.SDK_INT >= 33 ? new String[]{"android.permission.POST_NOTIFICATIONS"} : null;
      case KAMERA: return new String[]{Manifest.permission.CAMERA};
      case MIKROFON: return new String[]{Manifest.permission.RECORD_AUDIO};
      case KONUM: return new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION};
      case ARKAPLAN: return Build.VERSION.SDK_INT >= 29 ? new String[]{"android.permission.ACCESS_BACKGROUND_LOCATION"} : null;
      case MEDYA: return Build.VERSION.SDK_INT >= 33
          ? new String[]{"android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO"}
          : new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
      default: return null;
    }
  }

  /** Bu telefonda böyle bir izin var mı? */
  private boolean gerekli(int i) {
    switch (i) {
      case BILDIRIM: case ARKAPLAN: return perms(i) != null;
      case TAMEKRAN: return Build.VERSION.SDK_INT >= 34;
      case ALARM: return Build.VERSION.SDK_INT >= 31;
      case OTOBASLAT: case XIAOMI: return xiaomi();
      default: return true;
    }
  }

  private boolean verildi(int i) {
    if (!gerekli(i)) return true;
    String[] p = perms(i);
    if (p != null) {
      for (String s : p) if (a.checkSelfPermission(s) != PackageManager.PERMISSION_GRANTED) return false;
      return true;
    }
    if (i == PIL) return ((PowerManager) a.getSystemService(Context.POWER_SERVICE)).isIgnoringBatteryOptimizations(a.getPackageName());
    if (i == TAMEKRAN) return Build.VERSION.SDK_INT < 34 || a.getSystemService(NotificationManager.class).canUseFullScreenIntent();
    if (i == ALARM) return Alarm.izinVar(a);
    return sp().getBoolean("izinAcildi" + i, false); // Xiaomi ayarları okunamıyor: sayfa açıldıysa tamam
  }

  private int sirada() {
    for (int i = 0; i < SAYI; i++) if (!verildi(i)) return i;
    return -1;
  }

  /** Her öne gelişte: eksik varsa ekran açılır, tamamsa kapanır. */
  void kontrol() {
    if (view == null) {
      if (sirada() < 0 || a.arama.active()) return;
      open();
      return;
    }
    if (sirada() < 0) { done(); return; }
    paint();
    if (last >= 0) {
      boolean ok = verildi(last);
      last = -1;
      // verildiyse sıradakine kendiliğinden geç; reddedildiyse düğmeye basılmasını bekle
      if (ok) a.handler.postDelayed(() -> { if (view != null && last < 0 && sirada() >= 0) iste(sirada()); }, 300);
    }
  }

  private void open() {
    a.close();
    view = new FrameLayout(a);
    view.setClickable(true);
    view.setElevation(px(80));
    view.addView(new Giris.Gokyuzu(a, ui), -1, -1);
    ScrollView sc = new ScrollView(a);
    sc.setFillViewport(true);
    sc.setVerticalScrollBarEnabled(false);
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER);
    col.setPadding(px(20), px(40), px(20), px(24));
    TextView title = ui.center("İzinler 💗", 30, Color.WHITE, ui.black);
    title.setShadowLayer(16, 0, 4, 0x55500030);
    col.addView(title, -1, -2);
    col.addView(ui.center("Her şey çalışsın diye hepsine izin ver", 14, 0xF2FFFFFF, ui.semi), Ui.lp(-1, -2, 0, px(4), 0, px(16)));
    rows = new LinearLayout(a);
    rows.setOrientation(LinearLayout.VERTICAL);
    rows.setBackground(ui.pill(Ui.alpha(Ui.mix(ui.surf, Color.WHITE, Color.luminance(ui.surf) < .2f ? 0 : .6f), .94f), 30, 0x99FFFFFF));
    rows.setPadding(px(10), px(10), px(10), px(10));
    col.addView(rows, -1, -2);
    TextView go = ui.primary("Hepsine izin ver");
    go.setOnClickListener(v -> { int i = sirada(); if (i >= 0) iste(i); else done(); });
    col.addView(go, Ui.lp(-1, px(58), 0, px(14), 0, 0));
    sc.addView(col);
    view.addView(sc, -1, -1);
    a.root.addView(view, -1, -1);
    view.setAlpha(0);
    view.animate().alpha(1).setDuration(300).start();
    paint();
  }

  private void paint() {
    rows.removeAllViews();
    for (int i = 0; i < SAYI; i++) {
      if (!gerekli(i)) continue;
      final int n = i;
      boolean ok = verildi(i);
      LinearLayout row = new LinearLayout(a);
      row.setGravity(Gravity.CENTER_VERTICAL);
      row.setPadding(px(8), px(7), px(8), px(7));
      LinearLayout text = new LinearLayout(a);
      text.setOrientation(LinearLayout.VERTICAL);
      TextView name = ui.center(YAZI[i][0], 14, ui.fg, ui.bold);
      name.setGravity(Gravity.START);
      TextView note = ui.center(YAZI[i][1], 11.5f, Ui.alpha(ui.fg, .6f), ui.medium);
      note.setGravity(Gravity.START);
      text.addView(name, -1, -2);
      text.addView(note, -1, -2);
      row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
      row.addView(ui.center(ok ? "✓" : "○", 18, ok ? ui.accent : Ui.alpha(ui.fg, .35f), ui.black), px(30), -2);
      if (!ok) { row.setOnClickListener(v -> iste(n)); Ui.press(row); }
      rows.addView(row, -1, -2);
    }
  }

  private void iste(int i) {
    if (i == ARKAPLAN && !verildi(KONUM)) i = KONUM; // önce ön plan konumu şart
    last = i;
    String[] p = perms(i);
    if (p != null) {
      boolean again = false;
      for (String s : p) again |= a.shouldShowRequestPermissionRationale(s);
      // iki kez reddedilen izin bir daha sorulmaz: ayar sayfasından açılır
      if (sp().getBoolean("izinSorgu" + i, false) && !again) ayarlar();
      else {
        sp().edit().putBoolean("izinSorgu" + i, true).apply();
        a.requestPermissions(p, KOD);
      }
      return;
    }
    Uri me = Uri.parse("package:" + a.getPackageName());
    Intent in;
    if (i == PIL) in = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, me);
    else if (i == TAMEKRAN) in = new Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT", me);
    else if (i == ALARM) in = new Intent("android.settings.REQUEST_SCHEDULE_EXACT_ALARM", me);
    else {
      sp().edit().putBoolean("izinAcildi" + i, true).apply();
      if (i == OTOBASLAT) in = new Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity");
      else in = new Intent("miui.intent.action.APP_PERM_EDITOR")
          .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
          .putExtra("extra_pkgname", a.getPackageName());
    }
    try { a.startActivity(in); }
    catch (Exception e) { ayarlar(); }
  }

  private void ayarlar() {
    try { a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.getPackageName()))); }
    catch (Exception e) { a.say("Ayarlar açılamadı"); }
  }

  private void done() {
    a.root.removeView(view);
    view = null;
    a.permitted();
  }
}
