package com.fisilti.app;

import android.content.*;
import android.os.Build;

public class AlarmAlici extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) {
    if (!Alarm.AL.equals(i.getAction())) { Alarm.hepsiniKur(c); return; }
    int id = i.getIntExtra("id", 0);
    org.json.JSONObject o = Alarm.bul(c, id);
    if (o == null) return;
    Intent s = new Intent(c, AlarmServis.class).putExtra("id", id)
        .putExtra("etiket", o.optString("etiket")).putExtra("renk", o.optString("renk"));
    if (i.getBooleanExtra("ertele", false)) Alarm.ertelemeBitti(c, id);
    else Alarm.caldi(c, id);
    try { if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(s); else c.startService(s); } catch (Exception e) {}
  }
}
