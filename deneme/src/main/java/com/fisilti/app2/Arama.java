package com.fisilti.app2;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;
import org.webrtc.*;
import org.webrtc.AudioTrack;

/** WebView'li uygulamayla aynı sinyaller: invite, accept, offer, answer, ice, state, end. */
final class Arama {
  private final MesajActivity a;
  private final Set<String> handled = new HashSet<>();
  private final EglBase egl = EglBase.create();
  private PeerConnectionFactory factory;
  private List<PeerConnection.IceServer> ice = new ArrayList<>();
  private Call c;

  private static final class Call {
    String id, peer;
    boolean out, video, camOn, muted, front = true, remoteSet, live;
    PeerConnection pc;
    AudioTrack mic;
    AudioSource micSource;
    VideoTrack cam, remote;
    VideoSource camSource;
    CameraVideoCapturer capturer;
    SurfaceTextureHelper helper;
    final List<IceCandidate> early = new ArrayList<>();
    int seq;
    FrameLayout view;
    LinearLayout buttons;
    TextView status;
    SurfaceViewRenderer local, far;
    Ringtone ring;
    ToneGenerator tone;
    Runnable timeout;
  }

  Arama(MesajActivity a) {
    this.a = a;
    PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(a.getApplicationContext()).createInitializationOptions());
    new Thread(this::fetchIce).start();
  }

  private void fetchIce() {
    List<PeerConnection.IceServer> list = new ArrayList<>();
    list.add(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer());
    try {
      HttpURLConnection h = (HttpURLConnection) new URL("https://a3a-turn.eliyevnovruz001.workers.dev").openConnection();
      h.setConnectTimeout(8000);
      h.setReadTimeout(8000);
      StringBuilder b = new StringBuilder();
      try (BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"))) {
        for (String line; (line = r.readLine()) != null; ) b.append(line);
      }
      Object servers = new JSONObject(b.toString()).get("iceServers");
      JSONArray all = servers instanceof JSONArray ? (JSONArray) servers : new JSONArray().put(servers);
      for (int i = 0; i < all.length(); i++) {
        JSONObject s = all.getJSONObject(i);
        Object urls = s.get("urls");
        JSONArray u = urls instanceof JSONArray ? (JSONArray) urls : new JSONArray().put(urls);
        for (int k = 0; k < u.length(); k++)
          list.add(PeerConnection.IceServer.builder(u.getString(k)).setUsername(s.optString("username")).setPassword(s.optString("credential")).createIceServer());
      }
    } catch (Exception e) { } // TURN alınamazsa yalnızca STUN
    ice = list;
  }

  private boolean permitted(boolean video) {
    List<String> need = new ArrayList<>();
    if (a.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.RECORD_AUDIO);
    if (video && a.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.CAMERA);
    if (need.isEmpty()) return true;
    a.requestPermissions(need.toArray(new String[0]), 1);
    return false;
  }

  /* ---- başlatma ve sinyaller ---- */

  void start(boolean video) {
    if (c != null || !permitted(video)) return;
    if (!a.demo && !a.sync.peerUp()) { a.say("Karşı tarafın uygulaması açık değil"); return; }
    c = new Call();
    c.id = "c_" + Long.toString(System.currentTimeMillis(), 36) + UUID.randomUUID().toString().substring(0, 4);
    c.out = true;
    c.video = video;
    screen("Aranıyor…");
    media();
    if (video) camera(true);
    buttons(false);
    c.tone = new ToneGenerator(AudioManager.STREAM_VOICE_CALL, 70);
    c.tone.startTone(ToneGenerator.TONE_SUP_RINGTONE);
    Call mine = c;
    timeout(45000, () -> hangup());
    if (a.demo) a.handler.postDelayed(() -> { if (c == mine) live(); }, 2500);
    else signal("invite", json("video", video), null);
  }

  private static JSONObject json(Object... kv) {
    JSONObject o = new JSONObject();
    try { for (int i = 0; i < kv.length; i += 2) o.put((String) kv[i], kv[i + 1]); } catch (JSONException e) { }
    return o;
  }

  private void signal(String kind, Object data, String to) {
    if (c == null || a.demo) return;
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
      if (c != null) {
        if (!c.id.equals(id)) a.sync.signal(json("from", a.sync.id, "to", from, "call", id, "kind", "busy", "ts", System.currentTimeMillis()));
        return;
      }
      incoming(id, from, d != null && d.optBoolean("video"));
      return;
    }
    if (c == null || !c.id.equals(id)) return;
    if (kind.equals("accept")) {
      if (!c.out || c.peer != null) return;
      c.peer = from;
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
      if (c.out && c.peer == null) { a.say(kind.equals("busy") ? "Meşgul" : "Reddedildi"); close(); }
      return;
    }
    if (kind.equals("cancel") || kind.equals("end")) { close(); return; }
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
    } else if (kind.equals("state") && c.far != null) {
      c.far.setVisibility(d.optBoolean("cam") ? View.VISIBLE : View.INVISIBLE);
    }
  }

  private void incoming(String id, String from, boolean video) {
    c = new Call();
    c.id = id;
    c.peer = from;
    c.video = video;
    screen(video ? "Görüntülü arıyor…" : "Sesli arıyor…");
    c.ring = RingtoneManager.getRingtone(a, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE));
    if (c.ring != null) c.ring.play();
    button("Reddet", 0xFFE5484D, () -> { signal("decline", null, c.peer); close(); });
    button("Cevapla", 0xFF30A46C, () -> {
      if (!permitted(false)) return;
      silence();
      connecting();
      media();
      buttons(false);
      signal("accept", null, c.peer);
    });
    timeout(48000, this::close);
  }

  private void connecting() {
    silence();
    c.status.setText("Bağlanıyor…");
    Call mine = c;
    timeout(25000, () -> { if (!mine.live) { a.say("Arama bağlanamadı"); hangup(); } });
  }

  private void live() {
    if (c == null || c.live) return;
    c.live = true;
    silence();
    a.handler.removeCallbacks(c.timeout);
    c.status.setText(a.demo ? "Demo arama" : "Bağlandı");
    state();
  }

  private void state() {
    if (c.peer != null) signal("state", json("n", ++c.seq, "muted", c.muted, "cam", c.camOn, "scr", false), c.peer);
  }

  void hangup() {
    if (c == null) return;
    signal(c.live || !c.out ? "end" : c.peer == null ? "cancel" : "end", null, c.peer);
    close();
  }

  /* ---- WebRTC ---- */

  private void media() {
    if (factory == null) factory = PeerConnectionFactory.builder()
        .setVideoEncoderFactory(new DefaultVideoEncoderFactory(egl.getEglBaseContext(), true, true))
        .setVideoDecoderFactory(new DefaultVideoDecoderFactory(egl.getEglBaseContext()))
        .createPeerConnectionFactory();
    AudioManager am = a.getSystemService(AudioManager.class);
    am.setMode(AudioManager.MODE_IN_COMMUNICATION);
    am.setSpeakerphoneOn(c.video);
    c.micSource = factory.createAudioSource(new MediaConstraints());
    c.mic = factory.createAudioTrack("mic", c.micSource);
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
    }
    c.local.setVisibility(c.camOn ? View.VISIBLE : View.INVISIBLE);
    tracks();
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
    });
  }

  private void remoteReady() {
    c.remoteSet = true;
    for (IceCandidate i : c.early) c.pc.addIceCandidate(i);
    c.early.clear();
    List<RtpTransceiver> t = c.pc.getTransceivers();
    if (t.size() > 1 && t.get(1).getReceiver().track() instanceof VideoTrack) {
      c.remote = (VideoTrack) t.get(1).getReceiver().track();
      c.remote.addSink(c.far);
    }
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

  private void screen(String text) {
    c.view = new FrameLayout(a);
    c.view.setBackgroundColor(0xFF3A1430);
    c.view.setClickable(true);
    c.far = new SurfaceViewRenderer(a);
    c.far.init(egl.getEglBaseContext(), null);
    c.far.setVisibility(View.INVISIBLE);
    c.view.addView(c.far, -1, -1);
    c.local = new SurfaceViewRenderer(a);
    c.local.init(egl.getEglBaseContext(), null);
    c.local.setZOrderMediaOverlay(true);
    c.local.setMirror(false); // aynalanmaz: görünen = karşının gördüğü
    c.local.setVisibility(View.INVISIBLE);
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(a.px(96), a.px(136), Gravity.TOP | Gravity.END);
    l.topMargin = l.rightMargin = a.px(14);
    c.view.addView(c.local, l);
    LinearLayout head = new LinearLayout(a);
    head.setOrientation(LinearLayout.VERTICAL);
    head.setGravity(Gravity.CENTER_HORIZONTAL);
    head.addView(a.label("Sevgilim 🤍", 26, Color.WHITE, a.semi));
    c.status = a.label(text, 15, 0xFFFFD6E8, a.medium);
    head.addView(c.status);
    FrameLayout.LayoutParams h = new FrameLayout.LayoutParams(-1, -2);
    h.topMargin = a.px(170);
    c.view.addView(head, h);
    c.buttons = new LinearLayout(a);
    c.buttons.setGravity(Gravity.CENTER);
    FrameLayout.LayoutParams b = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    b.bottomMargin = a.px(48);
    c.view.addView(c.buttons, b);
    a.root.addView(c.view, -1, -1);
  }

  private TextView button(String text, int color, Runnable action) {
    TextView t = a.label(text, 12, Color.WHITE, a.semi);
    t.setGravity(Gravity.CENTER);
    t.setBackground(a.pill(color, 99, 0x55FFFFFF));
    t.setOnClickListener(v -> action.run());
    LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(a.px(78), a.px(78));
    l.leftMargin = l.rightMargin = a.px(7);
    c.buttons.addView(t, l);
    return t;
  }

  private void buttons(boolean unused) {
    c.buttons.removeAllViews();
    button(c.muted ? "Sesi aç" : "Sessiz", 0x66000000, () -> { c.muted = !c.muted; c.mic.setEnabled(!c.muted); buttons(false); state(); });
    button(c.camOn ? "Kamera kapat" : "Kamera aç", 0x66000000, () -> { camera(!c.camOn); buttons(false); state(); });
    button("Çevir", 0x66000000, () -> { if (c.camOn) c.capturer.switchCamera(null); });
    button("Bitir", 0xFFE5484D, this::hangup);
  }

  private void timeout(long ms, Runnable r) {
    if (c.timeout != null) a.handler.removeCallbacks(c.timeout);
    Call mine = c;
    c.timeout = () -> { if (c == mine) r.run(); };
    a.handler.postDelayed(c.timeout, ms);
  }

  private void silence() {
    if (c.ring != null) { c.ring.stop(); c.ring = null; }
    if (c.tone != null) { c.tone.release(); c.tone = null; }
  }

  boolean active() { return c != null; }

  private void close() {
    Call x = c;
    if (x == null) return;
    silence();
    c = null;
    if (x.timeout != null) a.handler.removeCallbacks(x.timeout);
    if (x.capturer != null) {
      try { x.capturer.stopCapture(); } catch (InterruptedException e) { }
      x.capturer.dispose();
    }
    if (x.remote != null) x.remote.removeSink(x.far);
    if (x.pc != null) x.pc.dispose(); // gönderen hatlar parçalara sahip değil (setTrack false)
    if (x.cam != null) x.cam.dispose();
    if (x.camSource != null) x.camSource.dispose();
    if (x.helper != null) x.helper.dispose();
    if (x.mic != null) x.mic.dispose();
    if (x.micSource != null) x.micSource.dispose();
    x.local.release();
    x.far.release();
    a.root.removeView(x.view);
    a.getSystemService(AudioManager.class).setMode(AudioManager.MODE_NORMAL);
  }
}
