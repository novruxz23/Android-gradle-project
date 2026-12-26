package com.fisilti.app2;

import android.content.*;

/** Telefon açılınca ya da uygulama güncellenince bağlantı ve alarmlar kendiliğinden geri gelir. */
public class Acilis extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) {
    Alarm.hepsiniKur(c);
    if (c.getSharedPreferences("mesaj", 0).getString("oda", null) != null) Bildirim.baslat(c);
  }
}
