package com.fisilti.app2;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Uygulama kapatılmış olsa da internet varken 15 dakikada bir: pil ve konum gider, servis ayağa kalkar. */
public class Nabiz extends JobService {
  static void kur(Context c) {
    try {
      JobScheduler s = c.getSystemService(JobScheduler.class);
      for (JobInfo j : s.getAllPendingJobs()) if (j.getId() == 7) return;
      s.schedule(new JobInfo.Builder(7, new ComponentName(c, Nabiz.class))
          .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(15 * 60 * 1000L).setPersisted(true).build());
    } catch (Exception e) { }
  }

  @Override public boolean onStartJob(JobParameters p) {
    if (getSharedPreferences("mesaj", 0).getString("oda", null) == null) return false;
    Bildirim.baslat(this);
    Sunucu.bilgi(this, Bildirim.info(this, Bildirim.sonYer(this)), () -> jobFinished(p, false));
    return true;
  }

  @Override public boolean onStopJob(JobParameters p) { return false; }
}
