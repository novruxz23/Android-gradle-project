package com.fisilti.app2;

import android.app.Activity;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.*;
import java.io.*;

/** Çökme raporu. Ayrı süreçte çalışır: asıl uygulama kapansa da ekranda kalır. */
public final class HataEkrani extends Activity {
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    StringBuilder text = new StringBuilder();
    try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(Hata.file(this)), "UTF-8"))) {
      for (String l; (l = r.readLine()) != null; ) text.append(l).append('\n');
    } catch (IOException e) { text.append("Rapor okunamadı"); }
    float d = getResources().getDisplayMetrics().density;
    int pad = Math.round(16 * d);
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setBackgroundColor(Color.WHITE);
    col.setFitsSystemWindows(true);
    col.setPadding(pad, pad, pad, pad);
    TextView title = new TextView(this);
    title.setText("Uygulama hata verdi. Bu ekranın görüntüsünü al.");
    title.setTextSize(17);
    title.setTextColor(Color.BLACK);
    col.addView(title);
    TextView body = new TextView(this);
    body.setText(text);
    body.setTextSize(11);
    body.setTypeface(Typeface.MONOSPACE);
    body.setTextColor(Color.DKGRAY);
    body.setTextIsSelectable(true);
    ScrollView sc = new ScrollView(this);
    sc.setVerticalScrollBarEnabled(false);
    sc.addView(body);
    col.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1));
    Button copy = new Button(this);
    copy.setText("Kopyala");
    copy.setOnClickListener(v -> {
      getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("hata", text));
      Toast.makeText(this, "Kopyalandı", Toast.LENGTH_SHORT).show();
    });
    col.addView(copy);
    Button close = new Button(this);
    close.setText("Kapat");
    close.setOnClickListener(v -> { Hata.file(this).delete(); finish(); });
    col.addView(close);
    setContentView(col);
  }
}
