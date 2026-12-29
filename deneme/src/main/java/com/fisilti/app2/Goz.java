package com.fisilti.app2;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.view.TextureView;
import java.util.concurrent.CountDownLatch;
import org.webrtc.EglBase;
import org.webrtc.EglRenderer;
import org.webrtc.GlRectDrawer;
import org.webrtc.ThreadUtils;
import org.webrtc.VideoFrame;
import org.webrtc.VideoSink;

/** Görüntü penceresi. TextureView olduğu için köşeleri yuvarlanır, döndürülür, üstüne animasyon konur. */
final class Goz extends TextureView implements VideoSink, TextureView.SurfaceTextureListener {
  private final EglRenderer renderer = new EglRenderer("goz");
  private volatile int videoW, videoH;
  private boolean whole; // ekran paylaşımı: kırpmadan sığdır
  /** Sıradaki karelerden sonra bir kez çalışır. */
  private Runnable next;
  private int wait;

  Goz(Context c, EglBase.Context egl) {
    super(c);
    renderer.init(egl, EglBase.CONFIG_PLAIN, new GlRectDrawer());
    setSurfaceTextureListener(this);
  }

  void mirror(boolean on) { renderer.setMirror(on); }

  void whole(boolean on) {
    if (whole == on) return;
    whole = on;
    requestLayout();
  }

  void after(int frames, Runnable r) { wait = frames; next = r; }

  void release() { renderer.release(); }

  @Override public void onFrame(VideoFrame f) {
    int w = f.getRotatedWidth(), h = f.getRotatedHeight();
    if (w != videoW || h != videoH) {
      videoW = w;
      videoH = h;
      post(this::requestLayout);
    }
    renderer.onFrame(f);
  }

  @Override protected void onMeasure(int ws, int hs) {
    int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
    if (whole && videoW > 0 && videoH > 0) {
      float k = Math.min((float) w / videoW, (float) h / videoH);
      w = Math.round(videoW * k);
      h = Math.round(videoH * k);
    }
    setMeasuredDimension(w, h);
  }

  @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
    if (r > l && b > t) renderer.setLayoutAspectRatio((r - l) / (float) (b - t));
  }

  @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) { renderer.createEglSurface(st); }
  @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { }

  @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
    CountDownLatch done = new CountDownLatch(1);
    renderer.releaseEglSurface(done::countDown);
    ThreadUtils.awaitUninterruptibly(done);
    return true;
  }

  @Override public void onSurfaceTextureUpdated(SurfaceTexture st) {
    if (next != null && --wait <= 0) {
      Runnable r = next;
      next = null;
      r.run();
    }
  }
}
