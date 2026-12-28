package com.fisilti.app2;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.File;
import java.io.InputStream;
import java.util.Random;

/** Müzik çalar (web sürümüyle aynı): 3 hazır şarkı + kendi şarkın, JAM ile birlikte dinleme. */
final class Muzik {
  private static Muzik one;
  static Muzik get(Context c) { if (one == null) one = new Muzik(c.getApplicationContext()); return one; }

  static final String[] NAMES = {"Tek gülüş", "ADA", "Bir Ömür Sen"};
  private final Context c;
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final Random random = new Random();
  private final AudioManager audio;
  private MediaPlayer player;
  private final Bitmap[] covers = new Bitmap[3];
  int index;
  boolean loop, shuffle, jam;
  private boolean leader;
  private long lastN = -1, sentAt;
  Senkron sync;
  /** Panel ve yuvarlak düğme yenilensin. */
  Runnable ui, fab;

  private final AudioManager.OnAudioFocusChangeListener focus = change -> {
    if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) hush();
  };

  private Muzik(Context c) {
    this.c = c;
    audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
  }

  private File custom() { return new File(c.getFilesDir(), "music"); }
  int count() { return custom().exists() ? 4 : 3; }
  String name(int i) { return i < 3 ? NAMES[i] : "Kendi şarkın"; }

  Bitmap cover(int i) {
    if (i > 2) return null;
    if (covers[i] == null) try (InputStream in = c.getAssets().open("muzik/" + i + ".jpg")) {
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inSampleSize = 2;
      covers[i] = BitmapFactory.decodeStream(in, null, o);
    } catch (Exception e) { }
    return covers[i];
  }

  boolean playing() { try { return player != null && player.isPlaying(); } catch (IllegalStateException e) { return false; } }
  int position() { return player == null ? 0 : player.getCurrentPosition(); }
  int duration() { return player == null ? 0 : player.getDuration(); }

  private boolean load(int i) {
    release();
    index = ((i % count()) + count()) % count();
    try {
      player = new MediaPlayer();
      player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
          .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
      if (index < 3) try (AssetFileDescriptor f = c.getAssets().openFd("muzik/" + index + ".mp3")) {
        player.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength());
      } else player.setDataSource(custom().getPath());
      player.prepare();
      player.setOnCompletionListener(m -> {
        if (loop) { m.seekTo(0); m.start(); changed(); }
        else next();
        send();
      });
      return true;
    } catch (Exception e) {
      release();
      if (index == 3) custom().delete();
      return false;
    }
  }

  private void release() { if (player != null) { player.release(); player = null; } }

  private void start() {
    if (player == null && !load(index)) return;
    audio.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
    player.start();
    tick();
  }

  /** Panel açılınca süre görünsün diye şarkıyı hazırlar. */
  void ready() { if (player == null) load(index); }

  void toggle() {
    if (playing()) player.pause(); else start();
    changed(); send();
  }

  void play(int i) {
    if (i == index && player != null) { toggle(); return; }
    if (load(i)) start();
    changed(); send();
  }

  void next() {
    int n = index + 1;
    if (shuffle && count() > 1) do { n = random.nextInt(count()); } while (n == index);
    if (load(n)) start();
    changed(); send();
  }

  void previous() {
    if (player != null && player.getCurrentPosition() > 3000) player.seekTo(0);
    else { boolean was = playing(); if (load(index - 1) && was) start(); }
    changed(); send();
  }

  void seek(int ms) {
    if (player == null) return;
    player.seekTo(ms);
    changed(); send();
  }

  /** Arama, ses kaydı, video: yalnızca bende durur, karşıya gönderilmez. */
  void hush() {
    if (!playing()) return;
    player.pause();
    changed();
  }

  void customPicked() {
    boolean ok = load(3);
    if (ok) start();
    changed();
  }

  void jamSwitch() {
    jam = !jam;
    if (jam) {
      if (!playing()) start();
      send();
    } else {
      leader = false;
      say(0, false, 0);
    }
    changed();
  }

  private void send() {
    if (!jam || index > 2) return;
    leader = true;
    sentAt = System.currentTimeMillis();
    say(1, playing(), position() / 1000.0);
  }

  private void say(int on, boolean play, double pos) {
    if (sync == null) return;
    try {
      JSONObject m = new JSONObject().put("jam", on).put("n", System.currentTimeMillis() * 1000 + random.nextInt(999)).put("play", play);
      if (on == 1) m.put("i", index).put("pos", pos);
      lastN = m.optLong("n");
      sync.say("mp", m);
    } catch (JSONException e) { }
  }

  /** Karşıdan gelen çalma bilgisi. canStart: ekran açıkken müzik başlatılabilir. Yeni başladıysa true. */
  boolean receive(JSONObject m, boolean canStart) {
    if (m == null || !m.has("n")) return false;
    long n = m.optLong("n");
    if (n == lastN) return false;
    boolean firstSeen = lastN == -1;
    boolean play = m.optBoolean("play");
    if (firstSeen && !play) { lastN = n; return false; }
    if (play && !canStart) return false;
    lastN = n;
    if (m.optInt("jam") == 0) { jam = false; leader = false; changed(); return false; }
    jam = true;
    leader = false;
    int i = m.optInt("i", index);
    if (i < 0 || i > 2) return false;
    if ((i != index || player == null) && !load(i)) return false;
    int at = (int) (m.optDouble("pos") * 1000) + (play ? 300 : 0);
    if (Math.abs(player.getCurrentPosition() - at) > 700) player.seekTo(at);
    boolean started = play && !playing();
    if (started) start(); else if (!play && playing()) player.pause();
    changed();
    return started;
  }

  private final Runnable ticker = new Runnable() {
    @Override public void run() {
      if (ui != null) ui.run();
      if (!playing()) return;
      if (jam && leader && System.currentTimeMillis() - sentAt > 4000) send();
      handler.postDelayed(this, 500);
    }
  };

  void tick() { handler.removeCallbacks(ticker); handler.post(ticker); }

  private void changed() {
    if (ui != null) ui.run();
    if (fab != null) fab.run();
  }
}
