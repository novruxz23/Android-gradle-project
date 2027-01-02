package com.fisilti.app2;

import android.graphics.Color;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.nio.ByteBuffer;
import java.util.*;
import org.json.*;
import org.webrtc.*;

/**
 * 6 haneli kodla eşleşme: WebView'li uygulamayla aynı sinyal sunucuları ve aynı el sıkışma,
 * yani kod A3A ile Fisilti2 arasında da çalışır.
 */
final class Eslesme {
  private static final String[] SERVERS = {
      "wss://a3a-turn.eliyevnovruz001.workers.dev/peerjs?id=%s&token=%s",
      "wss://0.peerjs.com/peerjs?key=peerjs&version=1.5.4&id=%s&token=%s"};
  private final MesajActivity a;
  private final Ui ui;
  private final List<Link> hosts = new ArrayList<>();
  private Link joiner;
  private PeerConnectionFactory factory;
  private volatile List<PeerConnection.IceServer> ice = new ArrayList<>();
  private boolean finished, joining;
  private String code = "";
  private TextView hint, say, connect;
  private Giris.Haneler codeView;
  private EditText input;
  FrameLayout view;

  Eslesme(MesajActivity a) { this.a = a; ui = a.ui; }

  private int px(float v) { return ui.px(v); }

  private static String rnd() { return UUID.randomUUID().toString().replace("-", "").substring(0, 10); }

  void open() {
    Rtc.init(a);
    factory = PeerConnectionFactory.builder().createPeerConnectionFactory();
    view = new FrameLayout(a);
    view.setClickable(true);
    view.addView(new Giris.Gokyuzu(a, ui), -1, -1);
    ScrollView sc = new ScrollView(a);
    sc.setFillViewport(true);
    sc.setVerticalScrollBarEnabled(false);
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER);
    col.setPadding(px(20), px(18), px(20), px(18));
    Giris.Iki pair = new Giris.Iki(a, ui);
    col.addView(pair, -1, px(120));
    TextView title = ui.center("A<3A", 40, Color.WHITE, ui.black);
    title.setShadowLayer(16, 0, 4, 0x55500030);
    col.addView(title, -1, -2);
    TextView sub = ui.center("Sadece ikimiz için 💗", 14.5f, 0xF2FFFFFF, ui.semi);
    col.addView(sub, Ui.lp(-1, -2, 0, 0, 0, px(16)));

    LinearLayout card = new LinearLayout(a);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setGravity(Gravity.CENTER_HORIZONTAL);
    card.setBackground(ui.pill(Ui.alpha(Ui.mix(ui.surf, Color.WHITE, Color.luminance(ui.surf) < .2f ? 0 : .6f), .94f), 34, 0x99FFFFFF));
    card.setElevation(px(14));
    card.setPadding(px(16), px(18), px(16), px(16));
    card.addView(ui.center("SENİN KODUN", 11.5f, Ui.alpha(ui.fg, .55f), ui.black), -1, -2);
    codeView = new Giris.Haneler(a, ui);
    card.addView(codeView, Ui.lp(-1, px(58), 0, px(8), 0, 0));
    hint = ui.center("Kod hazırlanıyor…", 12.5f, Ui.alpha(ui.fg, .65f), ui.semi);
    card.addView(hint, Ui.lp(-1, -2, 0, px(6), 0, 0));
    codeView.setOnClickListener(v -> {
      if (code.isEmpty()) return;
      ((android.content.ClipboardManager) a.getSystemService(android.content.Context.CLIPBOARD_SERVICE))
          .setPrimaryClip(android.content.ClipData.newPlainText("kod", code));
      a.say("Kod kopyalandı");
    });

    card.addView(ui.center("───  ♥  ───", 12, Ui.alpha(ui.accent, .6f), ui.bold), Ui.lp(-1, -2, 0, px(10), 0, px(8)));
    card.addView(ui.center("SEVGİLİNİN KODU", 11.5f, Ui.alpha(ui.fg, .55f), ui.black), -1, -2);
    FrameLayout typed = new FrameLayout(a);
    Giris.Haneler shown = new Giris.Haneler(a, ui);
    shown.typing = true;
    typed.addView(shown, -1, -1);
    input = new EditText(a); // görünmez: yazılan kutularda gösterilir
    input.setBackground(null);
    input.setTextColor(0);
    input.setCursorVisible(false);
    input.setLongClickable(false);
    input.setContentDescription("Sevgilinin kodu");
    input.setInputType(InputType.TYPE_CLASS_NUMBER);
    input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});
    input.setOnFocusChangeListener((v, on) -> shown.focus(on));
    typed.addView(input, -1, -1);
    card.addView(typed, Ui.lp(-1, px(58), 0, px(8), 0, 0));
    connect = ui.primary("Bağlan 💞");
    enable(false);
    card.addView(connect, Ui.lp(-1, px(56), 0, px(12), 0, 0));
    say = ui.center("bebisimmmmmmmmm koduuu soylee banaaa", 13, ui.accent, ui.bold);
    card.addView(say, Ui.lp(-1, -2, 0, px(10), 0, 0));

    TextView secretButton = ui.center("🔑 Gizli kelimeyle gir", 13.5f, ui.accent, ui.bold);
    secretButton.setPadding(0, px(12), 0, px(4));
    Ui.press(secretButton);
    card.addView(secretButton, -1, -2);
    EditText secret = ui.field("gizli kelime");
    secret.setGravity(Gravity.CENTER);
    secret.setVisibility(View.GONE);
    secret.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    card.addView(secret, Ui.lp(-1, px(52), 0, px(8), 0, 0));
    TextView enter = ui.primary("Gir");
    enter.setVisibility(View.GONE);
    card.addView(enter, Ui.lp(-1, px(52), 0, px(8), 0, 0));
    col.addView(card, -1, -2);

    sc.addView(col);
    view.addView(sc, -1, -1);
    a.root.addView(view, -1, -1);
    view.setAlpha(0);
    view.animate().alpha(1).setDuration(350).start();
    ui.enter(title, 0, 18, .7f, 500, 250);
    ui.enter(sub, 0, 14, .9f, 450, 340);
    ui.enter(card, 0, 90, .88f, 620, 380);

    secretButton.setOnClickListener(v -> {
      secret.setVisibility(View.VISIBLE);
      enter.setVisibility(View.VISIBLE);
      secret.requestFocus();
      ui.enter(secret, 0, 14, .95f, 300, 0);
      ui.enter(enter, 0, 14, .95f, 300, 60);
    });
    enter.setOnClickListener(v -> {
      giris(secret.getText().toString().trim().toLowerCase(java.util.Locale.ROOT));
    });
    input.addTextChangedListener(new TextWatcher() {
      public void beforeTextChanged(CharSequence s, int x, int y, int z) { }
      public void onTextChanged(CharSequence s, int x, int y, int z) { }
      public void afterTextChanged(Editable s) { shown.set(s.toString()); enable(s.length() == 6 && !joining); }
    });
    connect.setOnClickListener(v -> {
      String other = input.getText().toString();
      if (other.equals(code)) { say.setText("Bu senin kodun. Karşındakinin kodunu yaz."); return; }
      enable(false);
      joining = true;
      say.setText("Bağlanılıyor…");
      join(other, 0);
    });
    // 6 haneli kod kapalı: yalnızca kişisel kelimeyle girilir
    for (int i = 0; i < card.getChildCount(); i++) card.getChildAt(i).setVisibility(View.GONE);
    say.setText("Gizli kelimeni yaz 💗");
    say.setVisibility(View.VISIBLE);
    secret.setVisibility(View.VISIBLE);
    enter.setVisibility(View.VISIBLE);
  }

  /** Kelime sunucuya sorulur; kim olduğun (Novrx / Ada) kelimeden anlaşılır. */
  private void giris(String kelime) {
    if (kelime.isEmpty() || finished) return;
    say.setText("Kontrol ediliyor…");
    String cihaz = a.sync.cihaz;
    new Thread(() -> {
      int kod = 0;
      JSONObject o = null;
      try {
        java.net.HttpURLConnection h = (java.net.HttpURLConnection) new java.net.URL("https://a3a-turn.eliyevnovruz001.workers.dev/giris").openConnection();
        h.setConnectTimeout(8000);
        h.setReadTimeout(8000);
        h.setRequestMethod("POST");
        h.setDoOutput(true);
        try (java.io.OutputStream out = h.getOutputStream()) {
          out.write(new JSONObject().put("kelime", kelime).put("id", cihaz).toString().getBytes("UTF-8"));
        }
        kod = h.getResponseCode();
        if (kod == 200)
          try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(h.getInputStream(), "UTF-8"))) {
            o = new JSONObject(r.readLine());
          }
      } catch (Exception e) { }
      int sonuc = kod;
      JSONObject cevap = o;
      a.handler.post(() -> {
        if (finished) return;
        if (cevap == null) {
          say.setText(sonuc == 409 ? "Bu kişi için 2 cihaz zaten kayıtlı." : sonuc == 403 ? "Kelime yanlış, tekrar dene." : "Sunucuya ulaşılamadı.");
          return;
        }
        String kisi = cevap.optString("kisi");
        a.getSharedPreferences("mesaj", 0).edit().putString("kisi", kisi).putString("kelime", kelime).apply();
        a.sync.id = kisi;
        finish(cevap.optString("oda"));
      });
    }).start();
  }

  private void enable(boolean on) {
    connect.setEnabled(on);
    connect.setAlpha(on ? 1 : .5f);
  }

  private void host() {
    if (finished) return;
    for (Link l : hosts) l.close();
    hosts.clear();
    code = String.valueOf(100000 + new java.security.SecureRandom().nextInt(900000));
    codeView.set(code);
    hint.setText("Kod hazırlanıyor…");
    for (int n = 0; n < SERVERS.length; n++) {
      Link l = new Link("fsl" + code, n);
      l.host = true;
      hosts.add(l);
      l.start();
    }
  }

  private void join(String other, int server) {
    if (finished) return;
    if (server >= SERVERS.length) {
      joining = false;
      enable(true);
      say.setText("Bağlanamadı. Kodu kontrol et, onun uygulaması açık olsun ve tekrar dene.");
      return;
    }
    Link l = new Link("fslc" + rnd(), server);
    joiner = l;
    l.dial = "fsl" + other;
    l.fail = () -> {
      if (finished || joiner != l) return;
      joiner = null;
      l.close();
      join(other, server + 1);
    };
    l.start();
    a.handler.postDelayed(l.fail, 12000);
  }

  private void finish(String room) {
    if (finished) return;
    finished = true;
    a.handler.postDelayed(() -> { close(); a.paired(room); }, 700);
    say.setText("Eşleştiniz 💗");
  }

  boolean active() { return view != null && view.getParent() != null; }

  void close() {
    finished = true;
    for (Link l : hosts) l.close();
    hosts.clear();
    if (joiner != null) joiner.close();
    joiner = null;
    if (view != null) a.root.removeView(view);
  }

  /** Bir sinyal sunucusuna bağlantı ve onun üzerinden kurulan veri kanalı. */
  private final class Link {
    final String id;
    final int server;
    boolean host;
    String dial;
    Runnable fail;
    private volatile Soket ws;
    private volatile boolean dead;
    private PeerConnection pc;
    private DataChannel channel;
    private String other;
    private boolean remote;
    private final List<IceCandidate> early = new ArrayList<>();
    private final java.util.concurrent.ExecutorService writer = java.util.concurrent.Executors.newSingleThreadExecutor();

    Link(String id, int server) { this.id = id; this.server = server; }

    void start() {
      new Thread(() -> {
        while (!dead) {
          try (Soket s = new Soket(String.format(SERVERS[server], id, a.sync.id))) {
            if (dead) return;
            ws = s;
            while (!dead) {
              Object got = s.read();
              if (got instanceof String) a.handler.post(() -> receive((String) got));
            }
          } catch (Exception e) { }
          ws = null;
          try { Thread.sleep(2000); } catch (InterruptedException e) { return; }
        }
      }).start();
      beat();
    }

    private void beat() {
      if (dead) return;
      send(json("type", "HEARTBEAT"));
      a.handler.postDelayed(this::beat, 5000);
    }

    private void send(JSONObject o) {
      Soket s = ws;
      if (s == null || writer.isShutdown()) return;
      writer.execute(() -> { try { s.send(o.toString()); } catch (Exception e) { s.close(); } });
    }

    private void receive(String text) {
      if (dead || finished) return;
      try {
        JSONObject m = new JSONObject(text), d = m.optJSONObject("payload");
        String type = m.optString("type"), src = m.optString("src");
        if (type.equals("OPEN")) {
          if (host) hint.setText("Kod hazır ✓  kopyalamak için dokun");
          else if (pc == null) offer();
        } else if (type.equals("ID-TAKEN")) {
          if (host) host(); else if (fail != null) fail.run();
        } else if (type.equals("EXPIRE")) {
          if (fail != null) fail.run();
        } else if (type.equals("OFFER") && d != null) {
          make(src);
          JSONObject s = d.getJSONObject("s");
          pc.setRemoteDescription(observer(null, () -> {
            drain();
            pc.createAnswer(observer(o -> {
              pc.setLocalDescription(observer(null, null), o);
              send(json("type", "ANSWER", "dst", other, "payload", json("s", json("type", "answer", "sdp", o.description))));
            }, null), new MediaConstraints());
          }), new SessionDescription(SessionDescription.Type.OFFER, s.getString("sdp")));
        } else if (type.equals("ANSWER") && d != null && pc != null) {
          pc.setRemoteDescription(observer(null, this::drain), new SessionDescription(SessionDescription.Type.ANSWER, d.getJSONObject("s").getString("sdp")));
        } else if (type.equals("CANDIDATE") && d != null) {
          JSONObject x = d.getJSONObject("c");
          IceCandidate c = new IceCandidate(x.optString("sdpMid"), x.optInt("sdpMLineIndex"), x.optString("candidate"));
          if (pc != null && remote) pc.addIceCandidate(c); else early.add(c);
        }
      } catch (JSONException e) { }
    }

    private void drain() {
      remote = true;
      for (IceCandidate c : early) pc.addIceCandidate(c);
      early.clear();
    }

    private void offer() {
      make(dial);
      watch(pc.createDataChannel("f", new DataChannel.Init()));
      pc.createOffer(observer(o -> {
        pc.setLocalDescription(observer(null, null), o);
        send(json("type", "OFFER", "dst", other, "payload", json("s", json("type", "offer", "sdp", o.description))));
      }, null), new MediaConstraints());
    }

    private void make(String peer) {
      if (pc != null) pc.dispose();
      other = peer;
      remote = false;
      PeerConnection.RTCConfiguration cfg = new PeerConnection.RTCConfiguration(ice);
      cfg.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;
      pc = factory.createPeerConnection(cfg, new PeerConnection.Observer() {
        public void onIceCandidate(IceCandidate i) {
          a.handler.post(() -> {
            if (!dead) send(json("type", "CANDIDATE", "dst", other,
                "payload", json("c", json("candidate", i.sdp, "sdpMid", i.sdpMid, "sdpMLineIndex", i.sdpMLineIndex))));
          });
        }
        public void onDataChannel(DataChannel d) { a.handler.post(() -> { if (!dead) watch(d); }); }
        public void onSignalingChange(PeerConnection.SignalingState s) { }
        public void onIceConnectionChange(PeerConnection.IceConnectionState s) { }
        public void onIceConnectionReceivingChange(boolean b) { }
        public void onIceGatheringChange(PeerConnection.IceGatheringState s) { }
        public void onIceCandidatesRemoved(IceCandidate[] i) { }
        public void onAddStream(MediaStream s) { }
        public void onRemoveStream(MediaStream s) { }
        public void onRenegotiationNeeded() { }
        public void onAddTrack(RtpReceiver r, MediaStream[] s) { }
      });
    }

    private void watch(DataChannel d) {
      channel = d;
      d.registerObserver(new DataChannel.Observer() {
        public void onBufferedAmountChange(long x) { }
        public void onStateChange() {
          a.handler.post(() -> {
            if (!dead && !host && d.state() == DataChannel.State.OPEN) say(d, json("t", "hello", "id", a.sync.id));
          });
        }
        public void onMessage(DataChannel.Buffer buffer) {
          byte[] b = new byte[buffer.data.remaining()];
          buffer.data.get(b);
          a.handler.post(() -> message(d, new String(b, java.nio.charset.StandardCharsets.UTF_8)));
        }
      });
      if (!host && d.state() == DataChannel.State.OPEN) say(d, json("t", "hello", "id", a.sync.id));
    }

    private void say(DataChannel d, JSONObject o) {
      d.send(new DataChannel.Buffer(ByteBuffer.wrap(o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)), false));
    }

    private void message(DataChannel d, String text) {
      if (dead || finished) return;
      try {
        JSONObject m = new JSONObject(text);
        // iki taraf da aynı anda "Bağlan" derse küçük kimlikli olan ev sahibi sayılır
        if (host && m.optString("t").equals("hello") && (!joining || a.sync.id.compareTo(m.optString("id")) < 0)) {
          String room = rnd() + rnd();
          say(d, json("t", "pair", "pid", room, "id", a.sync.id));
          finish(room);
        } else if (!host && m.optString("t").equals("pair")) {
          String room = m.getString("pid");
          if (room.matches("[A-Za-z0-9_-]{4,64}")) finish(room);
        }
      } catch (JSONException e) { }
    }

    private SdpObserver observer(Made made, Runnable set) {
      return new SdpObserver() {
        public void onCreateSuccess(SessionDescription d) { if (made != null) a.handler.post(() -> { if (!dead) made.on(d); }); }
        public void onSetSuccess() { if (set != null) a.handler.post(() -> { if (!dead) set.run(); }); }
        public void onCreateFailure(String s) { }
        public void onSetFailure(String s) { }
      };
    }

    void close() {
      if (dead) return;
      dead = true;
      if (fail != null) a.handler.removeCallbacks(fail);
      Soket s = ws;
      if (s != null) s.close();
      writer.shutdown();
      if (channel != null) channel.unregisterObserver();
      if (pc != null) pc.dispose();
    }
  }

  private interface Made { void on(SessionDescription d); }

  private static JSONObject json(Object... kv) {
    JSONObject o = new JSONObject();
    try { for (int i = 0; i < kv.length; i += 2) o.put((String) kv[i], kv[i + 1]); } catch (JSONException e) { }
    return o;
  }
}
