package com.fisilti.app2;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;

/** Tema resimleri bir kez çözülür; tema değiştirirken ekran takılmaz. */
final class Resim {
  private static final LruCache<Long, Bitmap> CACHE = new LruCache<Long, Bitmap>(56 * 1024) { // KB
    @Override protected int sizeOf(Long key, Bitmap b) { return b.getByteCount() / 1024; }
  };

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
