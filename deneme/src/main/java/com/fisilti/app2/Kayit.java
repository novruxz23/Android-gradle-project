package com.fisilti.app2;

import android.annotation.SuppressLint;
import android.media.*;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Ses kaydı: mikrofonu kendimiz okuruz (dalga gerçek sesten hesaplanır), AAC olarak .m4a yazarız. */
final class Kayit {
  private static final int RATE = 44100;

  private AudioRecord mic;
  private MediaCodec codec;
  private MediaMuxer muxer;
  private Thread thread;
  private final File out;
  private volatile boolean running, paused;
  private volatile float level, loudest;
  private volatile long samples, heard;
  private int track = -1;
  private boolean wrote;
  private float floor = -1, peak;

  Kayit(File out) { this.out = out; }

  @SuppressLint("MissingPermission")
  boolean start() {
    try {
      int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
      mic = new AudioRecord(MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(min * 4, 16384));
      if (mic.getState() != AudioRecord.STATE_INITIALIZED) { release(); return false; }
      MediaFormat format = MediaFormat.createAudioFormat("audio/mp4a-latm", RATE, 1);
      format.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
      format.setInteger(MediaFormat.KEY_BIT_RATE, 48000);
      format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384);
      codec = MediaCodec.createEncoderByType("audio/mp4a-latm");
      codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
      codec.start();
      muxer = new MediaMuxer(out.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
      mic.startRecording();
      if (mic.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) { release(); return false; }
    } catch (IOException | RuntimeException e) { release(); return false; }
    running = true;
    thread = new Thread(this::run, "kayit");
    thread.start();
    return true;
  }

  private void run() {
    short[] pcm = new short[1024]; // ~23 ms
    try {
      while (running) {
        int n = mic.read(pcm, 0, pcm.length);
        if (n < 0) break;
        if (n == 0) continue;
        heard += n;
        measure(pcm, n);
        if (paused) continue;
        feed(pcm, n, false);
        drain(false);
      }
      feed(pcm, 0, true);
      drain(true);
    } catch (RuntimeException e) { wrote = false; }
  }

  /** Sessizlik tabanı ve en yüksek yer sürekli ayarlanır: mikrofon kısık olsa da dalga tam boy oynar. */
  private void measure(short[] pcm, int n) {
    double sum = 0;
    for (int i = 0; i < n; i++) sum += (double) pcm[i] * pcm[i];
    float rms = (float) Math.sqrt(sum / n);
    loudest = Math.max(loudest, rms);
    if (floor < 0 || rms < floor) floor = rms;
    else floor += (rms - floor) * .004f;
    floor = Math.min(floor, 500);
    peak = Math.max(Math.max(rms, peak * .99f), Math.max(floor * 5, 450));
    float quiet = floor * 1.4f + 15;
    float v = Math.max(0, Math.min(1, (rms - quiet) / Math.max(1, peak - quiet)));
    level = (float) Math.pow(v, .6);
  }

  private void feed(short[] pcm, int n, boolean end) {
    int from = 0, tries = 0;
    while (true) {
      int index = codec.dequeueInputBuffer(10000);
      if (index < 0) {
        if (++tries > 100) return;
        drain(false);
        continue;
      }
      ByteBuffer in = codec.getInputBuffer(index);
      in.clear();
      in.order(ByteOrder.nativeOrder());
      int count = Math.min(n - from, in.remaining() / 2);
      for (int i = 0; i < count; i++) in.putShort(pcm[from + i]);
      long time = samples * 1_000_000L / RATE;
      from += count;
      samples += count;
      codec.queueInputBuffer(index, 0, count * 2, time, end && from >= n ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
      if (from >= n) return;
    }
  }

  private void drain(boolean end) {
    MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    int empty = 0;
    while (true) {
      int index = codec.dequeueOutputBuffer(info, end ? 10000 : 0);
      if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
        track = muxer.addTrack(codec.getOutputFormat());
        muxer.start();
      } else if (index >= 0) {
        ByteBuffer data = codec.getOutputBuffer(index);
        if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0 && track >= 0) {
          muxer.writeSampleData(track, data, info);
          wrote = true;
        }
        codec.releaseOutputBuffer(index, false);
        if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return;
      } else if (index == MediaCodec.INFO_TRY_AGAIN_LATER) {
        if (!end || ++empty > 100) return;
      }
    }
  }

  void pause(boolean on) { paused = on; }

  boolean paused() { return paused; }

  float level() { return paused ? 0 : level; }

  long millis() { return samples * 1000 / RATE; }

  /** İki saniyedir mikrofondan neredeyse hiç ses gelmiyor. */
  boolean silent() { return heard > RATE * 2 && loudest < 25; }

  /** Kaydı bitirir; dosya kullanılabilir ise true. */
  boolean stop() {
    running = false;
    try { if (thread != null) thread.join(2000); }
    catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    boolean ok = wrote && thread != null && !thread.isAlive();
    try { if (muxer != null && track >= 0) muxer.stop(); }
    catch (RuntimeException e) { ok = false; }
    release();
    return ok;
  }

  private void release() {
    try { if (mic != null) mic.release(); } catch (RuntimeException e) { }
    try { if (codec != null) codec.release(); } catch (RuntimeException e) { }
    try { if (muxer != null) muxer.release(); } catch (RuntimeException e) { }
    mic = null;
    codec = null;
    muxer = null;
  }
}
