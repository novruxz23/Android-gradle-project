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

  private static final LruCache<String, Bitmap> FILES = new LruCache<String, Bitmap>(48 * 1024) {
    @Override protected int sizeOf(String key, Bitmap b) { return b.getByteCount() / 1024; }
  };

  /** Sohbetteki fotoğraf: kısa kenarı en az size olacak kadar küçültülür. */
  static Bitmap file(String path, int size) {
    File f = new File(path);
    String key = path + ":" + size + ":" + f.lastModified();
    Bitmap b = FILES.get(key);
    if (b != null) return b;
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inJustDecodeBounds = true;
    BitmapFactory.decodeFile(path, o);
    o.inSampleSize = 1;
    while (Math.min(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= size) o.inSampleSize *= 2;
    o.inJustDecodeBounds = false;
    b = BitmapFactory.decodeFile(path, o);
    if (b != null) { b.prepareToDraw(); FILES.put(key, b); }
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
