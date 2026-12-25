package com.fisilti.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.*;
import android.view.WindowManager;
import android.webkit.*;

/* Kilit ekranının üstünde açılan animasyonlu alarm ekranı. */
public class AlarmEkrani extends Activity {
  private WebView web;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (!AlarmServis.caliyor) { finish(); return; }
    if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
    else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    AlarmServis.ekran = this;
    web = new WebView(this);
    setContentView(web);
    web.getSettings().setJavaScriptEnabled(true);
    web.addJavascriptInterface(new Object() {
      @JavascriptInterface public void kapat() { gonder(AlarmServis.KAPAT, 0); }
      @JavascriptInterface public void ertele(int dk) { gonder(AlarmServis.ERTELE, Math.max(1, Math.min(30, dk))); }
    }, "Alarm");
    yukle(getIntent());
  }

  private void yukle(Intent i) {
    String e = i.getStringExtra("etiket"), r = i.getStringExtra("renk");
    web.loadUrl("file:///android_asset/alarm.html#" + Uri.encode(e == null ? "" : e) + "|" + Uri.encode(r == null ? "" : r) + (i.getBooleanExtra("soru", false) ? "|soru" : ""));
  }

  private void gonder(String a, int dk) {
    runOnUiThread(() -> { startService(new Intent(this, AlarmServis.class).setAction(a).putExtra("dk", dk)); finish(); });
  }

  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if (web != null) { web.loadUrl("about:blank"); yukle(i); } }

  /* ses tuşları alarmı kısamasın */
  @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
    int k = e.getKeyCode();
    if (k == android.view.KeyEvent.KEYCODE_VOLUME_DOWN || k == android.view.KeyEvent.KEYCODE_VOLUME_UP || k == android.view.KeyEvent.KEYCODE_VOLUME_MUTE) return true;
    return super.dispatchKeyEvent(e);
  }

  /* geri tuşu alarmı yanlışlıkla kapatmasın */
  @Override public void onBackPressed() {}

  @Override protected void onDestroy() {
    if (AlarmServis.ekran == this) AlarmServis.ekran = null;
    if (web != null) web.destroy();
    super.onDestroy();
  }
}
