package com.fisilti.app2;

import android.content.Context;
import android.content.SharedPreferences;
import android.location.Location;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Canlı konum: süresi dolana kadar gönderilen konum mesajı yeni yerle güncellenir. */
final class Canli {
  private static long last;

  private static SharedPreferences sp(Context c) { return c.getSharedPreferences("canli", 0); }

  static void start(Context c, String id, long until) { sp(c).edit().putLong("messages/" + id, until).apply(); }

  static void stop(Context c, Senkron sync, String id) {
    String path = "messages/" + id;
    sp(c).edit().remove(path).apply();
    JSONObject d = sync.docs.optJSONObject(path);
    if (d == null) return;
    try { sync.write(path, new JSONObject(d.toString()).put("live", System.currentTimeMillis())); }
    catch (JSONException e) { }
  }

  static void update(Context c, Senkron sync, Location fix) {
    long now = System.currentTimeMillis();
    if (now - last < 10000) return;
    List<String> paths = new ArrayList<>(sp(c).getAll().keySet());
    for (String path : paths) {
      JSONObject d = sync.docs.optJSONObject(path);
      if (sp(c).getLong(path, 0) < now || d != null && d.optBoolean("deleted")) { sp(c).edit().remove(path).apply(); continue; }
      if (d == null) continue;
      try {
        JSONObject loc = new JSONObject().put("lat", Math.round(fix.getLatitude() * 1e6) / 1e6)
            .put("lon", Math.round(fix.getLongitude() * 1e6) / 1e6).put("acc", Math.round(fix.getAccuracy()));
        sync.write(path, new JSONObject(d.toString()).put("loc", loc).put("at", now));
        last = now;
      } catch (JSONException e) { }
    }
  }
}
