package com.fisilti.app2;

import android.content.Context;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;

/** WebRTC ortak ayarları: başlatma ve STUN/TURN listesi. */
final class Rtc {
  private static boolean ready;

  static synchronized void init(Context c) {
    if (ready) return;
    PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(c.getApplicationContext()).createInitializationOptions());
    ready = true;
  }

  /** Ağ isteği yapar: arka plan iş parçacığından çağır. */
  static List<PeerConnection.IceServer> ice() {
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
    return list;
  }
}
