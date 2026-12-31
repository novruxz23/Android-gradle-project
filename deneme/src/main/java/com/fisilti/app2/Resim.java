package com.fisilti.app2;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import java.io.File;

/** Tema resimleri bir kez çözülür; tema değiştirirken ekran takılmaz. */
final class Resim {
  private static final LruCache<Long, Bitmap> CACHE = new LruCache<Long, Bitmap>(56 * 1024) { // KB
    @Override protected int sizeOf(Long key, Bitmap b) { return b.getByteCount() / 1024; }
  };

  /** Balon gövdeleri. */
  static final LruCache<String, Bitmap> shells = new LruCache<String, Bitmap>(24 * 1024) {
    @Override protected int sizeOf(String key, Bitmap b) { return b.getByteCount() / 1024; }
  };

  private static final LruCache<String, Bitmap> FILES = new LruCache<String, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 1024 / 3)) {
    @Override protected int sizeOf(String key, Bitmap b) { return b.getByteCount() / 1024; }
  };

  /** Sohbetteki fotoğraf: tam boyutunda, bir kez çözülüp saklanır. */
  static Bitmap file(String path) {
    String key = path + ":" + new File(path).lastModified();
    Bitmap b = FILES.get(key);
    if (b != null) return b;
    BitmapFactory.Options o = new BitmapFactory.Options();
    try { b = BitmapFactory.decodeFile(path, o); }
    catch (OutOfMemoryError e) { // bellek kalmadıysa yarı boyut
      FILES.evictAll();
      o.inSampleSize = 2;
      b = BitmapFactory.decodeFile(path, o);
    }
    if (b != null) {
      b.setHasMipMap(true); // küçük gösterilirken pürüzsüz ve hızlı
      b.prepareToDraw();
      FILES.put(key, b);
    }
    return b;
  }

  static Bitmap get(Resources r, int id, int sample) {
    if (id == 0) return null;
    long key = (long) id << 8 | sample;
    Bitmap b = CACHE.get(key);
    if (b == null) {
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inSampleSize = sample;
      b = BitmapFactory.decodeResource(r, id, o);
      if (b != null) CACHE.put(key, b);
    }
    return b;
  }
}
