package com.fisilti.app2;

import android.app.*;
import android.content.*;
import android.os.*;
import java.io.*;
import java.util.List;

/** Uygulama çökerse hatayı dosyaya yazar ve ekranda gösterir (telefonda ekran görüntüsü alınabilsin diye). */
public final class Hata extends Application {
  @Override public void onCreate() {
    super.onCreate();
    final Thread.UncaughtExceptionHandler old = Thread.getDefaultUncaughtExceptionHandler();
    Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
      try {
        StringWriter s = new StringWriter();
        error.printStackTrace(new PrintWriter(s));
        write(this, "İş parçacığı: " + thread.getName() + "\n" + s);
        startActivity(new Intent(this, HataEkrani.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
      } catch (Throwable ignored) { }
      if (old != null) old.uncaughtException(thread, error);
      else android.os.Process.killProcess(android.os.Process.myPid());
    });
  }

  static File file(Context c) { return new File(c.getFilesDir(), "hata.txt"); }

  private static void write(Context c, String text) throws IOException {
    String head = "Fisilti2 v48 · Android " + Build.VERSION.RELEASE + " (" + Build.VERSION.SDK_INT + ") · "
        + Build.MANUFACTURER + " " + Build.MODEL + "\n\n";
    try (Writer w = new OutputStreamWriter(new FileOutputStream(file(c)), "UTF-8")) { w.write(head + text); }
  }

  /** Java dışı çökmeler (WebRTC gibi yerel kod) yakalanamaz; Android 11+ bunları sonradan bildirir. */
  static void sonKapanis(Context c) {
    try {
      if (Build.VERSION.SDK_INT >= 30) system(c);
      if (file(c).exists()) c.startActivity(new Intent(c, HataEkrani.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    } catch (Exception ignored) { }
  }

  @android.annotation.TargetApi(30)
  private static void system(Context c) throws IOException {
    List<ApplicationExitInfo> all = c.getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(c.getPackageName(), 0, 8);
    SharedPreferences sp = c.getSharedPreferences("hata", 0);
    long seen = sp.getLong("son", 0);
    for (ApplicationExitInfo e : all) {
      if (e.getTimestamp() <= seen) return;
      if (!e.getProcessName().equals(c.getPackageName())) continue;
      if (e.getReason() != ApplicationExitInfo.REASON_CRASH_NATIVE && e.getReason() != ApplicationExitInfo.REASON_ANR) continue;
      sp.edit().putLong("son", e.getTimestamp()).apply();
      StringBuilder b = new StringBuilder(e.getReason() == ApplicationExitInfo.REASON_ANR ? "Uygulama dondu (ANR)\n" : "Yerel kod çökmesi\n");
      b.append(e.getDescription()).append('\n');
      try (InputStream in = e.getTraceInputStream()) {
        if (in != null) {
          StringBuilder run = new StringBuilder();
          for (int x; (x = in.read()) >= 0 && b.length() < 6000; ) {
            if (x >= 32 && x < 127) run.append((char) x);
            else { if (run.length() > 5) b.append(run).append('\n'); run.setLength(0); }
          }
        }
      }
      write(c, b.toString());
      return;
    }
  }
}
