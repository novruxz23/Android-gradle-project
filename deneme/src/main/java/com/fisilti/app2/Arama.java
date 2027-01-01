package com.fisilti.app2;

import android.Manifest;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.*;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;
import org.webrtc.*;
import org.webrtc.AudioTrack;

/** WebView'li uygulamayla aynı sinyaller ve aynı arama ekranı. */
final class Arama {
  private final MesajActivity a;
  private final Ui ui;
  private final Set<String> handled = new HashSet<>();
  private static final Set<String> ENDED = Collections.synchronizedSet(new HashSet<>());
  private final EglBase egl = EglBase.create();
  private PeerConnectionFactory factory;
  private volatile List<PeerConnection.IceServer> ice = Collections.singletonList(
      PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer());
  private Call c;

  static boolean ended(String id) { return ENDED.contains(id); }

  /** Kapanmış aramanın eski daveti ekranda bir an bile görünmesin. */
  static void forget(Collection<JSONObject> signals) {
    for (JSONObject x : signals) {
      String k = x.optString("kind");
      if (k.equals("cancel") || k.equals("end")) ENDED.add(x.optString("call"));
    }
  }
  /** Süren arama varken servis ikinci kez çaldırmasın. */
  static volatile boolean busy;

  private static final class Call {
    String id, peer;
    boolean out, video, camOn, muted, remoteSet, live, mini, pip, sharing, peerMuted, peerCam, peerScreen, accepted, speaker;
    long since;
    PeerConnection pc;
    AudioTrack mic;
    AudioSource micSource;
    VideoTrack cam, screen, remote, remoteScreen, shown, shownPeer;
    Goz other;
    FrameLayout farBox, localBox, mineBox, peerBox, meHolder, themHolder;
    Sahne stage;
    ImageView meBadge, themBadge, flipShot;
    LinearLayout card;
    ImageView cardPhoto;
    Sahne.Halka halo;
    TextView cardName, cardTime;
    VideoSource camSource, screenSource;
    CameraVideoCapturer capturer;
    boolean back;
    VideoCapturer screenCapturer;
    SurfaceTextureHelper helper, screenHelper;
    final List<IceCandidate> early = new ArrayList<>();
    int seq;
    FrameLayout view, avatar;
    LinearLayout middle, buttons, pills;
    TextView status, name, topName, mutedPill, sharePill;
    View minimize;
    Goz local, far, mine;
    TextView miniEnd;
    MediaPlayer ring;
    ToneGenerator tone;
    Runnable timeout;
    ValueAnimator pulse;
  }

  Arama(MesajActivity a) {
    this.a = a;
    ui = a.ui;
    Rtc.init(a);
    new Thread(() -> ice = Rtc.ice()).start();
    AramaServis.kapat = this::hangup;
    a.handler.postDelayed(() -> new Thread(this::build).start(), 2500); // ağır hazırlık arama açılmadan yapılsın
  }

  private int px(float v) { return ui.px(v); }

  private boolean permitted(boolean video) {
    List<String> need = new ArrayList<>();
    if (a.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.RECORD_AUDIO);
    if (video && a.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.CAMERA);
    if (need.isEmpty()) return true;
    a.requestPermissions(need.toArray(new String[0]), 1);
    return false;
  }

  /* ---- başlatma ve sinyaller ---- */

  void start(boolean video) { start(video, true, true); }

  void start(boolean video, boolean micOn, boolean camOn) {
    if (c != null) { restore(); return; }
    if (!permitted(video)) return;
    if (a.getSharedPreferences("mesaj", 0).getString("oda", null) == null) { a.say("Önce sevgilinle eşleş"); a.openPairing(); return; }
    c = new Call();
    Muzik.get(a).hush();
    c.id = "c_" + Long.toString(System.currentTimeMillis(), 36) + UUID.randomUUID().toString().substring(0, 4);
    busy = true;
    c.out = true;
    c.video = video;
    c.muted = !micOn;
    screen(a.sync.online() ? "Çalıyor…" : "Aranıyor…");
    media();
    buttons();
    if (video && camOn) cameraSoon();
    c.tone = new ToneGenerator(AudioManager.STREAM_VOICE_CALL, 70);
    c.tone.startTone(ToneGenerator.TONE_SUP_RINGTONE);
    Call mine = c;
    timeout(45000, this::hangup);
    signal("invite", json("video", video), null);
    Sunucu.ara(a, false); // karşı telefon uyuyorsa Firebase ile uyandırılır
  }

  private static JSONObject json(Object... kv) {
    JSONObject o = new JSONObject();
    try { for (int i = 0; i < kv.length; i += 2) o.put((String) kv[i], kv[i + 1]); } catch (JSONException e) { }
    return o;
  }

  private void signal(String kind, Object data, String to) {
    if (c == null) return;
    a.sync.signal(json("from", a.sync.id, "to", to == null ? JSONObject.NULL : to, "call", c.id, "kind", kind,
        "data", data == null ? JSONObject.NULL : data, "ts", System.currentTimeMillis()));
  }

  void onSignal(String path, JSONObject x) {
    if (x == null || !handled.add(path)) return;
    String kind = x.optString("kind"), from = x.optString("from"), id = x.optString("call");
    if (from.equals(a.sync.id) || System.currentTimeMillis() - x.optLong("ts") > 45000) return;
    if (!x.isNull("to") && !x.optString("to").equals(a.sync.id)) return;
    JSONObject d = x.optJSONObject("data");
    if (kind.equals("invite")) {
      if (ENDED.contains(id)) return;
      if (c != null) {
        if (!c.id.equals(id)) a.sync.signal(json("from", a.sync.id, "to", from, "call", id, "kind", "busy", "ts", System.currentTimeMillis()));
        return;
      }
      incoming(id, from, d != null && d.optBoolean("video"));
      return;
    }
    if (kind.equals("cancel") || kind.equals("end")) ENDED.add(id);
    if (c == null || !c.id.equals(id)) return;
    if (kind.equals("accept")) {
      if (!c.out || c.peer != null) return;
      c.peer = from;
      a.sync.ringing = null;
      connecting();
      makePc();
      c.pc.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO, both());
      c.pc.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO, both());
      c.pc.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO, both());
      c.pc.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO, both());
      tracks();
      c.pc.createOffer(sdp(o -> { c.pc.setLocalDescription(observer(null, null), o); signal("offer", json("type", "offer", "sdp", o.description), c.peer); }), new MediaConstraints());
      return;
    }
    if (kind.equals("decline") || kind.equals("busy")) {
      if (c.out && c.peer == null) {
        a.say(kind.equals("busy") ? "Meşgul" : "Reddedildi");
        close(kind.equals("busy") ? "busy" : "declined");
      }
      return;
    }
    if (kind.equals("cancel") || kind.equals("end")) { close(c.live ? "ended" : "missed"); return; }
    if (!from.equals(c.peer) || d == null) return;
    if (kind.equals("offer") && c.pc == null) {
      makePc();
      c.pc.setRemoteDescription(sdp(() -> {
        for (RtpTransceiver t : c.pc.getTransceivers()) t.setDirection(RtpTransceiver.RtpTransceiverDirection.SEND_RECV);
        tracks();
        remoteReady();
        c.pc.createAnswer(sdp(o -> { c.pc.setLocalDescription(observer(null, null), o); signal("answer", json("type", "answer", "sdp", o.description), c.peer); }), new MediaConstraints());
      }), new SessionDescription(SessionDescription.Type.OFFER, d.optString("sdp")));
    } else if (kind.equals("answer") && c.pc != null) {
      c.pc.setRemoteDescription(sdp(this::remoteReady), new SessionDescription(SessionDescription.Type.ANSWER, d.optString("sdp")));
    } else if (kind.equals("ice")) {
      IceCandidate i = new IceCandidate(d.optString("sdpMid"), d.optInt("sdpMLineIndex"), d.optString("candidate"));
      if (c.pc != null && c.remoteSet) c.pc.addIceCandidate(i); else c.early.add(i);
    } else if (kind.equals("state")) {
      boolean opened = d.optBoolean("cam") && !c.peerCam || d.optBoolean("scr") && !c.peerScreen;
      if (opened) loud(); // yalnız açıldığı anda: sonra elle kapatılabilir
      c.peerCam = d.optBoolean("cam");
      c.peerScreen = d.optBoolean("scr");
      c.peerMuted = d.optBoolean("muted");
      paint();
    }
  }

  private void incoming(String id, String from, boolean video) {
    Bildirim.stopRing(a);
    busy = true;
    c = new Call();
    Muzik.get(a).hush();
    c.id = id;
    c.peer = from;
    c.video = video;
    screen(video ? "Görüntülü arıyor…" : "Sesli arıyor…");
    AudioManager am = a.getSystemService(AudioManager.class);
    if (am.getRingerMode() == AudioManager.RINGER_MODE_NORMAL) {
      try {
        c.ring = new MediaPlayer();
        c.ring.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build());
        c.ring.setDataSource(a, android.net.Uri.parse("android.resource://" + a.getPackageName() + "/" + R.raw.ring));
        c.ring.setLooping(true);
        c.ring.prepare();
        c.ring.start();
      } catch (Exception e) { if (c.ring != null) c.ring.release(); c.ring = null; }
    }
    c.buttons.removeAllViews();
    button(Ui.I_END, "Reddet", 0xFFFF4D7A, Color.WHITE, () -> { signal("decline", null, c.peer); close("declined"); });
    View yes = button(Ui.I_CALL, "Cevapla", Color.WHITE, ui.accent, this::answer);
    android.animation.ObjectAnimator shake = android.animation.ObjectAnimator.ofFloat(yes, "rotation", 0, -14, 12, -9, 6, 0, 0, 0);
    shake.setDuration(1100);
    shake.setRepeatCount(-1);
    shake.start();
    timeout(48000, () -> close("missed"));
  }

  private void answer() {
    if (c == null || c.accepted || !permitted(c.video)) return;
    c.accepted = true;
    connecting();
    media();
    if (c.video) cameraSoon();
    buttons();
    signal("accept", null, c.peer);
  }

  private void connecting() {
    silence();
    c.status.setText("Bağlanıyor…");
    label();
    Call mine = c;
    timeout(25000, () -> { if (!mine.live) { a.say("Arama bağlanamadı"); hangup(); } });
  }

  private void live() {
    if (c == null || c.live) return;
    c.live = true;
    c.since = SystemClock.elapsedRealtime();
    silence();
    a.handler.removeCallbacks(c.timeout);
    if (c.pulse != null) c.pulse.cancel();
    c.avatar.setScaleX(1); c.avatar.setScaleY(1);
    AramaServis.baslat(a, false);
    buttons();
    Call mine = c;
    c.stage.calling = false;
    listen(mine);
    clock(mine);
    if (c.out) a.handler.postDelayed(() -> { if (c == mine) record("started", 0); }, 1000);
    state();
    paint();
  }

  /** Konuşanın sesini ölçer; sahnedeki dalgalar buna göre oynar. */
  private void listen(Call mine) {
    if (c != mine) return;
    a.handler.postDelayed(() -> listen(mine), 120);
    if (c.middle.getVisibility() != View.VISIBLE && c.card.getVisibility() != View.VISIBLE) return;
    if (c.pc == null) return;
    c.pc.getStats(report -> {
      double me = 0, them = 0;
      for (RTCStats s : report.getStatsMap().values()) {
        Object level = s.getMembers().get("audioLevel");
        if (!(level instanceof Number) || !"audio".equals(s.getMembers().get("kind"))) continue;
        double v = ((Number) level).doubleValue();
        if (s.getType().equals("inbound-rtp")) them = Math.max(them, v);
        else if (s.getType().equals("media-source")) me = Math.max(me, v);
      }
      double mineNow = me, theirs = them;
      a.handler.post(() -> { if (c == mine) c.stage.level(c.peerMuted ? 0 : theirs, c.muted ? 0 : mineNow); });
    });
  }

  private void clock(Call mine) {
    if (c != mine) return;
    long s = (SystemClock.elapsedRealtime() - c.since) / 1000;
    String t = String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    c.status.setText(t);
    c.topName.setText(a.peerName() + "\n" + t);
    label();
    a.handler.postDelayed(() -> clock(mine), 1000);
  }

  private void state() {
    if (c.peer != null) signal("state", json("n", ++c.seq, "muted", c.muted, "cam", c.camOn, "scr", c.sharing), c.peer);
  }

  void hangup() {
    if (c == null) return;
    if (c.out && c.peer == null) { signal("cancel", null, null); Sunucu.ara(a, true); }
    else signal(!c.out && !c.accepted ? "decline" : "end", null, c.peer);
    close(c.live ? "ended" : "missed");
  }

  /** Sohbetteki arama kaydını yalnızca arayan yazar. */
  private void record(String status, long seconds) {
    a.send(json("text", "", "call", json("video", c.video, "status", status, "dur", seconds)));
  }

  /* ---- WebRTC ---- */

  private synchronized void build() {
    if (factory != null) return;
    // bazı telefonların (özellikle Xiaomi) donanım yankı engelleyicisi çalışmıyor: WebRTC'ninki kullanılır
    org.webrtc.audio.AudioDeviceModule sound = org.webrtc.audio.JavaAudioDeviceModule.builder(a.getApplicationContext())
        .setUseHardwareAcousticEchoCanceler(false).setUseHardwareNoiseSuppressor(false).createAudioDeviceModule();
    factory = PeerConnectionFactory.builder()
        .setAudioDeviceModule(sound)
        .setVideoEncoderFactory(new DefaultVideoEncoderFactory(egl.getEglBaseContext(), true, true))
        .setVideoDecoderFactory(new DefaultVideoDecoderFactory(egl.getEglBaseContext()))
        .createPeerConnectionFactory();
    sound.release();
  }

  /** Ses hoparlörden mi, kulaklık / ahizeden mi çıksın. */
  private void route(boolean speaker) {
    AudioManager am = a.getSystemService(AudioManager.class);
    if (android.os.Build.VERSION.SDK_INT < 31) { am.setSpeakerphoneOn(speaker); return; }
    android.media.AudioDeviceInfo best = null;
    int score = 0;
    for (android.media.AudioDeviceInfo d : am.getAvailableCommunicationDevices()) {
      int t = d.getType(), now;
      if (speaker) now = t == android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER ? 1 : 0;
      else now = t == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO || t == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET ? 3
          : t == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET || t == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES
              || t == android.media.AudioDeviceInfo.TYPE_USB_HEADSET ? 2
          : t == android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE ? 1 : 0;
      if (now > score) { score = now; best = d; }
    }
    if (best != null) am.setCommunicationDevice(best); else am.clearCommunicationDevice();
  }

  /** Görüntü açılınca (kimden olursa) ses hoparlöre geçer; kulaklık takılıysa dokunulmaz. */
  private void loud() {
    if (c.speaker || !c.out && !c.accepted) return;
    for (android.media.AudioDeviceInfo d : a.getSystemService(AudioManager.class).getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
      int t = d.getType();
      if (t == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET || t == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES
          || t == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || t == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO
          || t == android.media.AudioDeviceInfo.TYPE_USB_HEADSET) return;
    }
    c.speaker = true;
    route(true);
    buttons();
  }

  private void media() {
    build();
    AudioManager am = a.getSystemService(AudioManager.class);
    am.setMode(AudioManager.MODE_IN_COMMUNICATION);
    c.speaker = c.video;
    route(c.speaker);
    MediaConstraints clean = new MediaConstraints();
    for (String k : new String[]{"googEchoCancellation", "googNoiseSuppression", "googAutoGainControl", "googHighpassFilter"})
      clean.mandatory.add(new MediaConstraints.KeyValuePair(k, "true"));
    c.micSource = factory.createAudioSource(clean);
    c.mic = factory.createAudioTrack("mic", c.micSource);
    c.mic.setEnabled(!c.muted);
  }

  /** Ekran açılış animasyonu bitsin, kamera sonra başlasın. */
  private void cameraSoon() {
    Call mine = c;
    a.handler.postDelayed(() -> {
      if (c != mine || c.camOn) return;
      camera(true);
      buttons();
      state();
    }, 320);
  }

  private void camera(boolean on) {
    if (!on) {
      if (c.capturer != null) try { c.capturer.stopCapture(); } catch (InterruptedException e) { }
      c.camOn = false;
    } else {
      if (!permitted(true)) return;
      if (c.capturer == null) {
        Camera2Enumerator e = new Camera2Enumerator(a);
        for (String name : e.getDeviceNames()) if (e.isFrontFacing(name)) { c.capturer = e.createCapturer(name, null); break; }
        if (c.capturer == null && e.getDeviceNames().length > 0) c.capturer = e.createCapturer(e.getDeviceNames()[0], null);
        if (c.capturer == null) { a.say("Kamera açılamadı"); return; }
        c.helper = SurfaceTextureHelper.create("kamera", egl.getEglBaseContext());
        c.camSource = factory.createVideoSource(false);
        c.capturer.initialize(c.helper, a, c.camSource.getCapturerObserver());
        c.cam = factory.createVideoTrack("cam", c.camSource);
        c.cam.addSink(c.local);
      }
      c.capturer.startCapture(1280, 720, 30);
      c.camOn = true;
      loud();
    }
    tracks();
    paint();
  }

  /* ---- ekran paylaşımı ---- */

  private void share() {
    if (c.sharing) { stopShare(); buttons(); return; }
    if (!c.live) { a.say("Ekran, arama bağlanınca paylaşılır"); return; }
    MediaProjectionManager m = a.getSystemService(MediaProjectionManager.class);
    a.startActivityForResult(m.createScreenCaptureIntent(), 9);
  }

  /** İzin penceresinden dönüş. */
  void shareResult(Intent data) {
    if (c == null || data == null) return;
    Call mine = c;
    AramaServis.hazir = () -> {
      if (c != mine) return;
      try {
        c.screenCapturer = new ScreenCapturerAndroid(data, new MediaProjection.Callback() {
          @Override public void onStop() { a.handler.post(() -> { if (c == mine && c.sharing) { stopShare(); buttons(); } }); }
        });
        c.screenHelper = SurfaceTextureHelper.create("ekran", egl.getEglBaseContext());
        c.screenSource = factory.createVideoSource(true);
        c.screenCapturer.initialize(c.screenHelper, a, c.screenSource.getCapturerObserver());
        android.util.DisplayMetrics dm = a.getResources().getDisplayMetrics();
        float k = Math.min(1, 1280f / Math.max(dm.widthPixels, dm.heightPixels));
        c.screenCapturer.startCapture(Math.round(dm.widthPixels * k) & ~1, Math.round(dm.heightPixels * k) & ~1, 15);
        c.screen = factory.createVideoTrack("ekran", c.screenSource);
        c.sharing = true;
        c.screen.addSink(c.mine);
        tracks();
        state();
        buttons();
        paint();
        mini(true);
      } catch (Exception e) { a.say("Ekran paylaşılamadı"); stopShare(); }
    };
    AramaServis.baslat(a, true);
  }

  private void stopShare() {
    if (c == null) return;
    boolean was = c.sharing;
    c.sharing = false;
    tracks();
    if (c.screenCapturer != null) {
      try { c.screenCapturer.stopCapture(); } catch (Exception e) { }
      c.screenCapturer.dispose();
      c.screenCapturer = null;
    }
    if (c.screen != null) { c.screen.removeSink(c.mine); c.screen.dispose(); c.screen = null; }
    if (c.screenSource != null) { c.screenSource.dispose(); c.screenSource = null; }
    if (c.screenHelper != null) { c.screenHelper.dispose(); c.screenHelper = null; }
    if (was) { AramaServis.baslat(a, false); state(); }
    paint();
  }

  private static RtpTransceiver.RtpTransceiverInit both() {
    return new RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_RECV);
  }

  private void tracks() {
    if (c.pc == null) return;
    List<RtpTransceiver> t = c.pc.getTransceivers();
    if (t.size() < 2) return;
    t.get(0).getSender().setTrack(c.mic, false);
    t.get(1).getSender().setTrack(c.camOn ? c.cam : null, false);
    if (t.size() > 2) t.get(2).getSender().setTrack(c.sharing ? c.screen : null, false);
  }

  private void makePc() {
    Call mine = c;
    PeerConnection.RTCConfiguration cfg = new PeerConnection.RTCConfiguration(ice);
    cfg.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;
    c.pc = factory.createPeerConnection(cfg, new PeerConnection.Observer() {
      public void onIceCandidate(IceCandidate i) {
        a.handler.post(() -> { if (c == mine) signal("ice", json("candidate", i.sdp, "sdpMid", i.sdpMid, "sdpMLineIndex", i.sdpMLineIndex), c.peer); });
      }
      public void onConnectionChange(PeerConnection.PeerConnectionState s) {
        a.handler.post(() -> {
          if (c != mine) return;
          if (s == PeerConnection.PeerConnectionState.CONNECTED) live();
          else if (s == PeerConnection.PeerConnectionState.FAILED) { a.say("Bağlantı koptu"); hangup(); }
        });
      }
      public void onSignalingChange(PeerConnection.SignalingState s) { }
      public void onIceConnectionChange(PeerConnection.IceConnectionState s) { }
      public void onIceConnectionReceivingChange(boolean b) { }
      public void onIceGatheringChange(PeerConnection.IceGatheringState s) { }
      public void onIceCandidatesRemoved(IceCandidate[] i) { }
      public void onAddStream(MediaStream s) { }
      public void onRemoveStream(MediaStream s) { }
      public void onDataChannel(DataChannel d) { }
      public void onRenegotiationNeeded() { }
      public void onAddTrack(RtpReceiver r, MediaStream[] s) { }
    });
  }

  private void remoteReady() {
    c.remoteSet = true;
    for (IceCandidate i : c.early) c.pc.addIceCandidate(i);
    c.early.clear();
    List<RtpTransceiver> t = c.pc.getTransceivers();
    if (t.size() > 1 && t.get(1).getReceiver().track() instanceof VideoTrack) c.remote = (VideoTrack) t.get(1).getReceiver().track();
    if (t.size() > 2 && t.get(2).getReceiver().track() instanceof VideoTrack) c.remoteScreen = (VideoTrack) t.get(2).getReceiver().track();
    paint();
  }

  private interface Made { void on(SessionDescription d); }

  private SdpObserver sdp(Made made) { return observer(made, null); }
  private SdpObserver sdp(Runnable set) { return observer(null, set); }

  /** Geri çağrılar ana iş parçacığına alınır; kapanmış aramanınkiler yok sayılır. */
  private SdpObserver observer(Made made, Runnable set) {
    Call mine = c;
    return new SdpObserver() {
      public void onCreateSuccess(SessionDescription d) { if (made != null) a.handler.post(() -> { if (c == mine) made.on(d); }); }
      public void onSetSuccess() { if (set != null) a.handler.post(() -> { if (c == mine) set.run(); }); }
      public void onCreateFailure(String s) { a.handler.post(() -> { if (c == mine) hangup(); }); }
      public void onSetFailure(String s) { a.handler.post(() -> { if (c == mine) hangup(); }); }
    };
  }

  /* ---- ekran ---- */

  private TextView pill(int fill, String text) {
    TextView t = ui.center(text, 13, Color.WHITE, ui.bold);
    t.setBackground(ui.pill(fill, 99, 0));
    t.setPadding(px(16), px(9), px(16), px(9));
    t.setVisibility(View.GONE);
    return t;
  }

  private boolean mirror() { return !c.back && a.getSharedPreferences("mesaj", 0).getBoolean("ayna", true); }

  private void screen(String text) {
    c.view = new FrameLayout(a) {
      private boolean swallow;
      @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
          swallow = hidden; // gizliyken ilk dokunuş yalnız düğmeleri geri getirir
          controls(true);
        }
        if (swallow) return true;
        boolean used = super.dispatchTouchEvent(e);
        if (e.getActionMasked() == MotionEvent.ACTION_UP) controls(true);
        return used;
      }
    };
    round(c.view);
    c.view.setClipToOutline(false);
    c.view.setBackground(background());
    c.view.setClickable(true);
    c.avatar = new Avatar();
    c.stage = new Sahne(a, a.peerRound(), ui.accent, a.u, c.avatar);
    c.stage.calling = true;
    c.view.addView(c.stage, -1, -1);
    c.far = renderer();
    c.farBox = box(c.far);
    c.local = renderer();
    c.local.mirror(mirror()); // kendi görüntün aynadaki gibi; karşı taraf seni olduğun gibi görür
    c.localBox = box(c.local);
    c.flipShot = new ImageView(a);
    c.flipShot.setScaleType(ImageView.ScaleType.CENTER_CROP);
    c.flipShot.setVisibility(View.GONE);
    c.localBox.addView(c.flipShot, -1, -1);
    c.mine = renderer(); // paylaştığın ekran
    c.mineBox = box(c.mine);
    c.other = renderer(); // karşı taraf hem ekran hem kamera gönderirse kamerası
    c.peerBox = box(c.other);
    c.meHolder = holder(a.round(), "Sen", true);
    c.themHolder = holder(a.peerRound(), a.peerName(), false);
    c.meBadge = micBadge(c.localBox);
    c.themBadge = micBadge(c.farBox);

    c.card = new LinearLayout(a); // küçük pencerede "kiminle, kaç dakikadır" kartı
    c.card.setGravity(Gravity.CENTER);
    c.cardPhoto = new ImageView(a);
    Bitmap face = a.peerRound();
    if (face != null) c.cardPhoto.setImageBitmap(face);
    else { c.cardPhoto.setImageDrawable(ui.icon(Ui.I_USER, Color.WHITE, 30)); c.cardPhoto.setScaleType(ImageView.ScaleType.CENTER); }
    c.cardPhoto.setBackground(ui.pill(0x55FFFFFF, 99, 0));
    c.halo = c.stage.new Halka(a, c.cardPhoto);
    c.card.setClipChildren(false);
    c.card.setClipToPadding(false);
    c.cardName = ui.label(a.peerName(), 14, Color.WHITE, ui.black);
    c.cardName.setSingleLine();
    c.cardName.setEllipsize(android.text.TextUtils.TruncateAt.END);
    c.cardName.setShadowLayer(8, 0, 2, 0x99000000);
    c.cardTime = ui.label("", 12.5f, Color.WHITE, ui.semi);
    c.cardTime.setShadowLayer(8, 0, 2, 0x99000000);
    c.card.setVisibility(View.GONE);
    c.view.addView(c.card, new FrameLayout.LayoutParams(-1, -1));
    Call sized = c;
    c.view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
      if (r - l != or - ol || b - t != ob - ot) v.post(() -> { if (c == sized) arrange(); });
    });

    c.middle = new LinearLayout(a);
    c.middle.setOrientation(LinearLayout.VERTICAL);
    c.middle.setGravity(Gravity.CENTER_HORIZONTAL);
    c.middle.addView(c.avatar, px(164), px(164));
    c.name = ui.center(a.peerName(), 28, Color.WHITE, ui.black);
    c.middle.addView(c.name, Ui.lp(-1, -2, 0, px(16), 0, 0));
    c.status = ui.center(text, 16, Color.WHITE, ui.semi);
    c.middle.addView(c.status, Ui.lp(-1, -2, 0, px(10), 0, 0));
    FrameLayout.LayoutParams m = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL);
    m.bottomMargin = px(96);
    c.view.addView(c.middle, m);

    c.topName = ui.label("", 20, Color.WHITE, ui.black);
    c.topName.setShadowLayer(8, 0, 2, 0x99000000);
    c.topName.setVisibility(View.GONE);
    c.view.addView(c.topName, Ui.at(px(68), px(20), -2, -2));
    ImageView mini = ui.iconView(Ui.I_DOWN, Color.WHITE, 26);
    mini.setBackground(ui.pill(0x40FFFFFF, 99, 0));
    mini.setContentDescription("Küçült");
    mini.setOnClickListener(v -> mini(true));
    c.minimize = mini;
    c.view.addView(mini, Ui.at(px(14), px(16), px(44), px(44)));

    LinearLayout pills = c.pills = new LinearLayout(a);
    pills.setOrientation(LinearLayout.VERTICAL);
    pills.setGravity(Gravity.CENTER_HORIZONTAL);
    c.mutedPill = pill(0xE6FF4D7A, "");
    c.mutedPill.setCompoundDrawablesWithIntrinsicBounds(ui.icon(Ui.I_MICOFF, Color.WHITE, 17), null, null, null);
    c.mutedPill.setCompoundDrawablePadding(px(7));
    FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
    mp.topMargin = px(156);
    c.view.addView(c.mutedPill, mp);
    c.sharePill = pill(0xFFE5383B, "Ekranını paylaşıyorsun  [Durdur]");
    c.sharePill.setOnClickListener(v -> { stopShare(); buttons(); });
    pills.addView(c.sharePill, -2, -2);
    FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    p.bottomMargin = px(148);
    c.view.addView(pills, p);

    c.buttons = new LinearLayout(a);
    c.buttons.setGravity(Gravity.CENTER);
    FrameLayout.LayoutParams b = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    b.bottomMargin = px(36);
    c.view.addView(c.buttons, b);
    a.root.addView(c.view, -1, -1);

    FrameLayout v = c.view;
    v.setAlpha(0);
    Ui.ready(v, () -> v.animate().alpha(1).setDuration(250).start());
    ui.enter(c.avatar, 0, 30, .6f, 500, 60);
    ui.enter(c.name, 0, 24, .9f, 450, 140);
    Call mine = c;
    c.pulse = ValueAnimator.ofFloat(1, 1.07f, 1);
    c.pulse.setDuration(1800);
    c.pulse.setRepeatCount(-1);
    c.pulse.setStartDelay(600);
    c.pulse.addUpdateListener(an -> {
      mine.avatar.setScaleX((float) an.getAnimatedValue());
      mine.avatar.setScaleY((float) an.getAnimatedValue());
    });
    c.pulse.start();
  }

  private Goz renderer() { return new Goz(a, egl.getEglBaseContext()); }

  private FrameLayout box(View child) {
    FrameLayout f = new FrameLayout(a);
    f.addView(child, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
    f.setVisibility(View.GONE);
    round(f);
    c.view.addView(f, new FrameLayout.LayoutParams(1, 1));
    return f;
  }

  private GradientDrawable background() {
    return ui.grad(0, Ui.mix(ui.accent, Color.WHITE, .35f), ui.accent, Ui.mix(ui.mine, Color.BLACK, .25f));
  }

  /** 132'lik yuvarlak fotoğraf, ince parlak çerçeve. */
  private final class Avatar extends FrameLayout {
    private final Paint p = new Paint(1);
    Avatar() {
      super(a);
      setWillNotDraw(false);
      ImageView v = new ImageView(a);
      Bitmap photo = a.peerRound();
      if (photo != null) v.setImageBitmap(photo);
      else {
        v.setImageDrawable(ui.icon(Ui.I_USER, Color.WHITE, 64));
        v.setScaleType(ImageView.ScaleType.CENTER);
      }
      v.setBackground(ui.pill(0x55FFFFFF, 99, 0));
      addView(v, new FrameLayout.LayoutParams(px(132), px(132), Gravity.CENTER));
    }
    @Override protected void onDraw(Canvas canvas) {
      float x = getWidth() / 2f, y = getHeight() / 2f;
      p.setStyle(Paint.Style.STROKE);
      p.setColor(0x40FFFFFF);
      p.setStrokeWidth(px(9));
      canvas.drawCircle(x, y, px(72), p);
      p.setColor(Color.WHITE);
      p.setStrokeWidth(px(2.5f));
      canvas.drawCircle(x, y, px(68), p);
    }
  }

  private View button(String icon, String label, int fill, int color, Runnable action) {
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER_HORIZONTAL);
    ImageView v = ui.iconView(icon, color, 26);
    GradientDrawable g = ui.pill(fill, 99, 0);
    g.setStroke(px(2), 0x99FFFFFF);
    v.setBackground(g);
    v.setContentDescription(label);
    Ui.press(v);
    v.setOnClickListener(x -> action.run());
    boolean incoming = !c.out && !c.accepted, tight = c.live && c.camOn; // altı düğme sığsın
    col.addView(v, px(tight ? 50 : 58), px(tight ? 50 : 58));
    TextView t = ui.center(label, tight ? 11 : 12.5f, Color.WHITE, ui.bold);
    t.setShadowLayer(6, 0, 1, 0x99000000);
    col.addView(t, Ui.lp(-2, -2, 0, px(8), 0, 0));
    c.buttons.addView(col, Ui.lp(px(incoming ? 110 : tight ? 60 : 72), -2, px(incoming ? 20 : 1), 0, px(incoming ? 20 : 1), 0));
    ui.enter(col, 0, 30, .6f, 420, c.buttons.getChildCount() * 45);
    return v;
  }

  private void buttons() {
    if (c == null) return;
    c.buttons.removeAllViews();
    int glass = 0x61FFFFFF;
    boolean early = c.video && !c.live; // görüntülü arama çalarken
    if (c.live || early) button(c.muted ? Ui.I_MICOFF : Ui.I_MIC, c.muted ? "Sesi aç" : "Sessiz", c.muted ? Color.WHITE : glass, c.muted ? ui.accent : Color.WHITE,
        () -> { c.muted = !c.muted; if (c.mic != null) c.mic.setEnabled(!c.muted); buttons(); state(); paint(); });
    button(Ui.I_SPEAKER, "Hoparlör", c.speaker ? Color.WHITE : glass, c.speaker ? ui.accent : Color.WHITE,
        () -> { c.speaker = !c.speaker; route(c.speaker); buttons(); });
    if (c.live || early && c.out) button(c.camOn ? Ui.I_CAM : Ui.I_CAMOFF, "Kamera", c.camOn ? Color.WHITE : glass, c.camOn ? ui.accent : Color.WHITE,
        () -> { camera(!c.camOn); buttons(); state(); paint(); });
    if (c.camOn) button(Ui.I_FLIP, "Çevir", glass, Color.WHITE, this::flip);
    if (c.live) button(Ui.I_SCREEN, c.sharing ? "Durdur" : "Ekran", c.sharing ? Color.WHITE : glass, c.sharing ? ui.accent : Color.WHITE, this::share);
    button(Ui.I_END, c.live ? "Bitir" : "İptal", 0xFFFF4D7A, Color.WHITE, this::hangup);
  }

  private boolean flipping;

  /** Kart gibi döner; yeni kameranın görüntüsü gelene kadar son kare bulanık kalır. */
  private void flip() {
    if (c == null || !c.camOn || flipping) return;
    flipping = true;
    Call mine = c;
    View card = mine.localBox;
    Bitmap shot = mine.local.getBitmap(36, 52);
    if (shot != null) mine.flipShot.setImageBitmap(shot);
    mine.flipShot.setAlpha(1f);
    mine.flipShot.setVisibility(View.VISIBLE);
    card.setCameraDistance(9000 * a.getResources().getDisplayMetrics().density);
    Runnable clear = () -> {
      flipping = false;
      mine.flipShot.animate().alpha(0).setDuration(220).withEndAction(() -> mine.flipShot.setVisibility(View.GONE)).start();
    };
    card.animate().rotationY(90).scaleX(.85f).scaleY(.85f).setDuration(170).withEndAction(() -> {
      if (c != mine) return;
      card.setRotationY(-90);
      card.animate().rotationY(0).scaleX(1).scaleY(1).setDuration(330).setInterpolator(Ui.spring()).start();
      mine.capturer.switchCamera(new CameraVideoCapturer.CameraSwitchHandler() {
        public void onCameraSwitchDone(boolean front) {
          a.handler.post(() -> {
            if (c != mine) return;
            mine.back = !front;
            mine.local.mirror(mirror());
            mine.local.after(3, clear);
            a.handler.postDelayed(() -> { if (c == mine && flipping) clear.run(); }, 1200);
          });
        }
        public void onCameraSwitchError(String error) { a.handler.post(() -> { if (c == mine) clear.run(); }); }
      });
    }).start();
  }

  private boolean peerScreenOn() { return c.live && c.peerScreen && c.remoteScreen != null; }
  private boolean peerCamOn() { return c.live && c.peerCam && c.remote != null; }
  private boolean anyScreen() { return peerScreenOn() || c.sharing; }
  private boolean anyCam() { return peerCamOn() || c.camOn; }

  private VideoTrack attach(VideoTrack old, VideoTrack want, Goz on) {
    if (old == want) return old;
    if (old != null) old.removeSink(on);
    if (want != null) want.addSink(on);
    return want;
  }

  /** Görüntü, yazı ve düğmeleri duruma göre yerleştirir. */
  private void paint() {
    if (c == null || c.view == null) return;
    boolean scr = peerScreenOn(), cam = peerCamOn();
    c.shown = attach(c.shown, scr ? c.remoteScreen : cam ? c.remote : null, c.far);
    c.shownPeer = attach(c.shownPeer, null, c.other);
    boolean small = c.mini || c.pip, split = split(), video = c.shown != null || split;
    c.view.setBackground(video && !small ? new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Color.BLACK, Color.BLACK})
        : c.mini ? split || c.video && c.live ? ui.grad(26, Ui.mix(ui.accent, Color.WHITE, .25f), ui.accent) : c.stage.back(px(26)) : background());
    c.stage.setVisibility(video || small ? View.INVISIBLE : View.VISIBLE);
    c.middle.setVisibility(video || small ? View.GONE : View.VISIBLE);
    c.topName.setVisibility(video && !small ? View.VISIBLE : View.GONE);
    c.buttons.setVisibility(small ? View.GONE : View.VISIBLE);
    c.minimize.setVisibility(!small ? View.VISIBLE : View.GONE);
    // kendi mikrofonun kapalıysa: önizlemen varsa onun üstünde rozet, yoksa üstte yazı
    boolean preview = (c.camOn || c.sharing) && c.live && !small;
    String muted = c.muted && !preview ? "Mikrofonun kapalı" : c.peerMuted ? a.peerName() + " sessize aldı" : null;
    boolean showPill = muted != null && c.live && !small;
    if (showPill && (c.mutedPill.getVisibility() != View.VISIBLE || !muted.contentEquals(c.mutedPill.getText()))) {
      c.mutedPill.setText(muted);
      ui.enter(c.mutedPill, 0, -22, .5f, 420, 0);
    }
    c.mutedPill.setVisibility(showPill ? View.VISIBLE : View.GONE);
    badge(c.meBadge, c.muted && c.live && (preview || split));
    badge(c.themBadge, c.peerMuted && c.live && split);
    c.sharePill.setVisibility(c.sharing && !small ? View.VISIBLE : View.GONE);
    if (c.mini) miniSize();
    arrange();
    if (c.pip) a.pipShape(pipRatio());
    boolean can = video && c.live && !small;
    if (can != hideable) { hideable = can; controls(true); }
  }

  /**
   * Solda sevgilin, sağda sen. Görüntülü aramanın küçük penceresinde hep; sesli aramada görüntü ya da
   * ekran açılınca büyük ekranda da. Herkesin karesinde, paylaşıyorsa ekranı, yoksa kamerası görünür.
   */
  private boolean split() {
    if (!c.live) return false;
    boolean any = anyCam() || anyScreen();
    return c.mini || c.pip ? c.video || any : !c.video && any;
  }

  private void badge(ImageView v, boolean on) {
    if (on == (v.getVisibility() == View.VISIBLE)) return;
    v.animate().cancel();
    if (!on) {
      v.setVisibility(View.GONE);
      return;
    }
    v.setVisibility(View.VISIBLE);
    v.bringToFront();
    v.setScaleX(0); v.setScaleY(0); v.setRotation(-40);
    v.animate().scaleX(1).scaleY(1).rotation(0).setDuration(520).setInterpolator(Ui.spring()).start();
  }

  private ImageView micBadge(FrameLayout box) {
    ImageView v = ui.iconView(Ui.I_MICOFF, Color.WHITE, 17);
    GradientDrawable g = ui.pill(0xF2FF4D7A, 99, 0);
    g.setStroke(px(2), Color.WHITE);
    v.setBackground(g);
    v.setVisibility(View.GONE);
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(px(30), px(30), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
    l.topMargin = px(6);
    box.addView(v, l);
    return v;
  }

  /** Kamerası kapalı olanın karesi: fotoğraf ve ad. */
  private FrameLayout holder(Bitmap photo, String name, boolean mine) {
    FrameLayout f = new FrameLayout(a);
    f.setBackground(ui.grad(0, Ui.mix(ui.accent, Color.WHITE, mine ? .15f : .35f), Ui.mix(ui.accent, Color.BLACK, mine ? .35f : .15f)));
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER);
    ImageView v = new ImageView(a);
    if (photo != null) v.setImageBitmap(photo);
    else { v.setImageDrawable(ui.icon(Ui.I_USER, Color.WHITE, 26)); v.setScaleType(ImageView.ScaleType.CENTER); }
    v.setBackground(ui.pill(0x55FFFFFF, 99, 0));
    col.addView(v, px(46), px(46));
    TextView t = ui.center(name, 11.5f, Color.WHITE, ui.bold);
    t.setSingleLine();
    col.addView(t, Ui.lp(-2, -2, px(4), px(5), px(4), 0));
    f.addView(col, -1, -1);
    f.setVisibility(View.GONE);
    round(f);
    c.view.addView(f, new FrameLayout.LayoutParams(1, 1));
    return f;
  }

  /** Köşe yarıçapı etikette (px). */
  private static void round(View v) {
    v.setTag(0);
    v.setOutlineProvider(new ViewOutlineProvider() {
      @Override public void getOutline(View x, Outline o) { o.setRoundRect(0, 0, x.getWidth(), x.getHeight(), (Integer) x.getTag()); }
    });
    v.setClipToOutline(true);
  }

  private boolean hideable, hidden;
  private final Runnable hide = () -> controls(false);

  /** Görüntülü aramada düğmeler 2 saniye sonra gizlenir; ekrana dokununca geri gelir. */
  private void controls(boolean show) {
    a.handler.removeCallbacks(hide);
    if (c == null || c.view == null) return;
    hidden = !show && hideable;
    fade(c.buttons, px(14));
    fade(c.topName, -px(10));
    fade(c.minimize, -px(10));
    fade(c.pills, 0);
    if (show && hideable) a.handler.postDelayed(hide, 2000);
  }

  private void fade(View v, int away) {
    v.animate().alpha(hidden ? 0 : 1).translationY(hidden ? away : 0).setDuration(hidden ? 300 : 160).start();
  }

  private void set(View box, int x, int y, int w, int h, int radius) {
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(Math.max(1, w), Math.max(1, h));
    l.leftMargin = x;
    l.topMargin = y;
    box.setLayoutParams(l);
    box.setTag(radius);
    box.invalidateOutline();
    box.setVisibility(View.VISIBLE);
  }

  private void place(FrameLayout box, Goz r, boolean screen, int x, int y, int w, int h) {
    set(box, x, y, w, h, w >= c.view.getWidth() && h >= c.view.getHeight() && !c.mini ? 0 : px(c.mini || c.pip ? 16 : 20));
    r.whole(screen); // ekran görüntüsü kırpılmadan sığar, kamera alanı doldurur
    r.setLayoutParams(new FrameLayout.LayoutParams(screen ? -2 : -1, screen ? -2 : -1, Gravity.CENTER));
  }

  /** Kareleri durum değiştikçe yeniden dizer. */
  private void arrange() {
    if (c == null || c.view == null) return;
    FrameLayout.LayoutParams own = (FrameLayout.LayoutParams) c.view.getLayoutParams();
    int W = c.mini ? own.width : c.view.getWidth(), H = c.mini ? own.height : c.view.getHeight();
    if (W <= 0 || H <= 0) return;
    boolean scr = peerScreenOn(), cam = peerCamOn(), small = c.mini || c.pip;
    for (FrameLayout f : new FrameLayout[]{c.farBox, c.peerBox, c.localBox, c.mineBox, c.meHolder, c.themHolder}) f.setVisibility(View.GONE);
    c.card.setVisibility(View.GONE);
    FrameLayout theirs = c.shown != null ? c.farBox : c.themHolder;
    FrameLayout my = c.sharing ? c.mineBox : c.camOn ? c.localBox : c.meHolder;
    move(c.themBadge, split() ? theirs : c.farBox);
    move(c.meBadge, my == c.meHolder && !split() ? c.localBox : my);
    if (split()) {
      int gap = px(small ? 4 : 6), half = (W - gap * 3) / 2, y = gap, tall = H - gap * 2;
      if (!small) { // kamera kırpılmasın: kareler telefon kamerasıyla aynı oranda (9:16)
        tall = Math.min(half * 16 / 9, H - px(240));
        y = Math.max(px(76), (H - tall) / 2 - px(30));
      }
      if (c.shown != null) place(c.farBox, c.far, scr, gap, y, half, tall);
      else set(c.themHolder, gap, y, half, tall, px(16));
      if (c.sharing) place(c.mineBox, c.mine, true, gap * 2 + half, y, half, tall);
      else if (c.camOn) place(c.localBox, c.local, false, gap * 2 + half, y, half, tall);
      else set(c.meHolder, gap * 2 + half, y, half, tall, px(16));
      return;
    }
    if (small) {
      card(false, 0, H);
      return;
    }
    if (c.shown != null) place(c.farBox, c.far, scr, 0, 0, W, H);
    if (c.sharing) place(c.mineBox, c.mine, true, W - px(110), px(14), px(96), px(170));
    else if (c.camOn) place(c.localBox, c.local, false, W - px(110), px(14), px(96), px(170));
  }

  private static void move(View badge, FrameLayout to) {
    if (badge.getParent() != to) {
      ((ViewGroup) badge.getParent()).removeView(badge);
      to.addView(badge);
    }
    badge.bringToFront();
  }

  /** strip: ekranın altındaki ince şerit; değilse tüm pencere. */
  private void card(boolean strip, int y, int h) {
    boolean row = strip; // küçük pencerede fotoğraf üstte, ad altta
    c.card.removeAllViews();
    c.halo.setVisibility(View.VISIBLE);
    c.card.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
    c.card.setGravity(row ? Gravity.CENTER_VERTICAL : Gravity.CENTER);
    c.card.setPadding(px(8), 0, px(8), 0);
    c.card.setBackgroundColor(strip ? 0x55000000 : Color.TRANSPARENT);
    int box = c.halo.face(px(strip ? 26 : c.mini ? 70 : 60));
    c.card.addView(c.halo, Ui.lp(box, box, 0, 0, row ? px(2) : 0, 0));
    LinearLayout text = new LinearLayout(a);
    text.setOrientation(LinearLayout.VERTICAL);
    text.setGravity(row ? Gravity.LEFT : Gravity.CENTER_HORIZONTAL);
    for (TextView t : new TextView[]{c.cardName, c.cardTime}) {
      if (t.getParent() != null) ((ViewGroup) t.getParent()).removeView(t);
      t.setGravity(row ? Gravity.LEFT : Gravity.CENTER);
      text.addView(t, -2, -2);
    }
    c.card.addView(text, -2, -2);
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-1, h);
    l.topMargin = y;
    c.card.setLayoutParams(l);
    c.card.setVisibility(View.VISIBLE);
    label();
  }

  private void label() {
    if (c == null || c.cardTime == null) return;
    String state = c.status.getText().toString();
    if (c.live) {
      long t = (SystemClock.elapsedRealtime() - c.since) / 1000;
      state = String.format(Locale.US, "%02d:%02d", t / 60, t % 60);
    }
    c.cardTime.setText(state);
  }

  /** Android küçük penceresinin en/boy oranı. */
  android.util.Rational pipRatio() {
    if (c == null) return new android.util.Rational(1, 1);
    if (c.live && (c.video || anyCam() || anyScreen())) return new android.util.Rational(9, 8); // yan yana iki 9:16 kare
    return new android.util.Rational(1, 1);
  }

  /** Görüntü varsa dikey pencere, yoksa fotoğraf + ad + süre + kapatma düğmeli şerit. */
  private void miniSize() {
    boolean video = split();
    FrameLayout.LayoutParams l = (FrameLayout.LayoutParams) c.view.getLayoutParams();
    l.width = px(video ? 232 : 172);
    l.height = px(video ? 204 : 200);
    c.view.setLayoutParams(l);
    FrameLayout.LayoutParams end = new FrameLayout.LayoutParams(px(video ? 32 : 28), px(video ? 32 : 28),
        Gravity.RIGHT | (video ? Gravity.BOTTOM : Gravity.TOP));
    end.rightMargin = end.bottomMargin = end.topMargin = px(video ? 6 : 8);
    c.miniEnd.setTextSize(0, (video ? 18 : 14) * a.u);
    c.miniEnd.setLayoutParams(end);
    c.miniEnd.bringToFront();
  }

  /** Uygulama içi küçük pencere: çalarken de küçültülür, sürüklenir, dokununca büyür. */
  void mini(boolean on) {
    if (c == null || c.mini == on) return;
    c.mini = on;
    FrameLayout v = c.view;
    if (on) {
      FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(px(236), px(68), Gravity.BOTTOM | Gravity.RIGHT);
      l.rightMargin = px(12);
      l.bottomMargin = px(86);
      v.setLayoutParams(l);
      v.setElevation(px(12));
      v.setTag(px(26));
      v.invalidateOutline();
      v.setClipToOutline(true);
      v.setForeground(ui.pill(0, 26, 0xCCFFFFFF));
      c.miniEnd = ui.center("✕", 18, Color.WHITE, ui.black);
      c.miniEnd.setBackground(ui.pill(0xFFFF4D7A, 99, 0));
      c.miniEnd.setContentDescription("Aramayı kapat");
      c.miniEnd.setOnClickListener(x -> { if (!c.out && !c.accepted) { signal("decline", null, c.peer); close("declined"); } else hangup(); });
      FrameLayout.LayoutParams end = new FrameLayout.LayoutParams(px(44), px(44), Gravity.RIGHT | Gravity.CENTER_VERTICAL);
      end.rightMargin = px(12);
      v.addView(c.miniEnd, end);
      float[] s = new float[4];
      boolean[] moved = {false};
      v.setOnTouchListener((x, e) -> {
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
          s[0] = e.getRawX(); s[1] = e.getRawY(); s[2] = x.getTranslationX(); s[3] = x.getTranslationY();
          moved[0] = false;
        } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
          if (Math.hypot(e.getRawX() - s[0], e.getRawY() - s[1]) > px(8)) moved[0] = true;
          View p = (View) x.getParent();
          x.setTranslationX(Math.max(-x.getLeft(), Math.min(p.getWidth() - x.getRight(), s[2] + e.getRawX() - s[0])));
          x.setTranslationY(Math.max(-x.getTop(), Math.min(p.getHeight() - x.getBottom(), s[3] + e.getRawY() - s[1])));
        } else if (e.getAction() == MotionEvent.ACTION_UP && !moved[0]) mini(false);
        return true;
      });
      ui.enter(v, 0, 40, .5f, 380, 0);
    } else {
      v.setOnTouchListener(null);
      v.removeView(c.miniEnd);
      c.miniEnd = null;
      v.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
      v.setTranslationX(0); v.setTranslationY(0); v.setElevation(0);
      v.setClipToOutline(false);
      v.setForeground(null);
      ui.enter(v, 0, 30, .92f, 300, 0);
    }
    paint();
  }

  void restore() { mini(false); }

  /** Yeni bir sayfa açılırsa küçük pencere üstte kalsın. */
  void front() { if (c != null) c.view.bringToFront(); }

  /** Android'in küçük penceresi (uygulamadan çıkınca). */
  void pip(boolean on) {
    if (c == null) return;
    if (on) mini(false);
    c.pip = on;
    paint();
  }

  boolean wantsPip() { return c != null && c.live; }

  boolean active() { return c != null; }

  boolean fullScreen() { return c != null && !c.mini; }

  private void timeout(long ms, Runnable r) {
    if (c.timeout != null) a.handler.removeCallbacks(c.timeout);
    Call mine = c;
    c.timeout = () -> { if (c == mine) r.run(); };
    a.handler.postDelayed(c.timeout, ms);
  }

  private void silence() {
    if (c.ring != null) { c.ring.release(); c.ring = null; }
    if (c.tone != null) { c.tone.release(); c.tone = null; }
  }

  private void close(String status) {
    Call x = c;
    if (x == null) return;
    a.sync.ringing = null;
    a.handler.removeCallbacks(hide);
    hideable = hidden = false;
    if (x.out) record(status, x.live ? (SystemClock.elapsedRealtime() - x.since) / 1000 : 0);
    if (x.sharing) { x.sharing = false; if (x.screenCapturer != null) { try { x.screenCapturer.stopCapture(); } catch (Exception e) { } x.screenCapturer.dispose(); } }
    ENDED.add(x.id);
    silence();
    c = null;
    busy = false;
    Bildirim.stopRing(a);
    AramaServis.durdur(a);
    if (x.pulse != null) x.pulse.cancel();
    if (x.timeout != null) a.handler.removeCallbacks(x.timeout);
    if (x.capturer != null) {
      try { x.capturer.stopCapture(); } catch (InterruptedException e) { }
      x.capturer.dispose();
    }
    if (x.shown != null) x.shown.removeSink(x.far);
    if (x.shownPeer != null) x.shownPeer.removeSink(x.other);
    if (x.pc != null) x.pc.dispose(); // gönderen hatlar parçalara sahip değil (setTrack false)
    if (x.cam != null) x.cam.dispose();
    if (x.camSource != null) x.camSource.dispose();
    if (x.helper != null) x.helper.dispose();
    if (x.screen != null) x.screen.dispose();
    if (x.screenSource != null) x.screenSource.dispose();
    if (x.screenHelper != null) x.screenHelper.dispose();
    if (x.mic != null) x.mic.dispose();
    if (x.micSource != null) x.micSource.dispose();
    x.local.release();
    x.mine.release();
    x.far.release();
    x.other.release();
    flipping = false;
    a.root.removeView(x.view);
    if (android.os.Build.VERSION.SDK_INT >= 31) a.getSystemService(AudioManager.class).clearCommunicationDevice();
    a.getSystemService(AudioManager.class).setMode(AudioManager.MODE_NORMAL);
    a.callEnded();
  }
}
