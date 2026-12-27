package com.fisilti.app2;

import java.io.*;
import java.net.*;
import java.security.SecureRandom;
import javax.net.ssl.*;

/** Kütüphanesiz küçük WebSocket istemcisi. */
final class Soket implements Closeable {
  private final Socket s;
  private final DataInputStream in;
  private final OutputStream out;
  private final SecureRandom rnd = new SecureRandom();

  Soket(String url) throws IOException {
    URI u = URI.create(url);
    boolean tls = u.getScheme().equals("wss");
    int port = u.getPort() > 0 ? u.getPort() : tls ? 443 : 80;
    Socket raw = new Socket();
    raw.connect(new InetSocketAddress(u.getHost(), port), 8000);
    raw.setSoTimeout(30000);
    if (tls) {
      SSLSocket t = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(raw, u.getHost(), port, true);
      SSLParameters p = t.getSSLParameters();
      p.setEndpointIdentificationAlgorithm("HTTPS"); // sunucu adı doğrulansın
      t.setSSLParameters(p);
      s = t;
    } else s = raw;
    in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
    out = s.getOutputStream();
    byte[] key = new byte[16];
    rnd.nextBytes(key);
    out.write(("GET " + u.getRawPath() + "?" + u.getRawQuery() + " HTTP/1.1\r\nHost: " + u.getHost()
        + "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 13\r\nSec-WebSocket-Key: "
        + b64(key) + "\r\n\r\n").getBytes("US-ASCII"));
    String first = line();
    if (!first.contains(" 101")) { s.close(); throw new IOException(first); }
    while (!line().isEmpty()) { }
  }

  /** 16 baytlık anahtar için Base64 (java.util.Base64 Android 7'de yok). */
  private static String b64(byte[] k) {
    String t = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < 22; i++) {
      int bit = i * 6, v = 0;
      for (int j = 0; j < 6; j++, bit++) v = v << 1 | (bit < 128 ? k[bit / 8] >> (7 - bit % 8) & 1 : 0);
      b.append(t.charAt(v));
    }
    return b.append("==").toString();
  }

  private String line() throws IOException {
    StringBuilder b = new StringBuilder();
    for (int c; (c = in.read()) != '\n'; ) {
      if (c < 0 || b.length() > 4096) throw new EOFException();
      if (c != '\r') b.append((char) c);
    }
    return b.toString();
  }

  synchronized void send(int op, byte[] data) throws IOException {
    ByteArrayOutputStream f = new ByteArrayOutputStream();
    DataOutputStream d = new DataOutputStream(f);
    d.write(0x80 | op);
    if (data.length < 126) d.write(0x80 | data.length);
    else if (data.length < 65536) { d.write(0x80 | 126); d.writeShort(data.length); }
    else { d.write(0x80 | 127); d.writeLong(data.length); }
    byte[] mask = new byte[4];
    rnd.nextBytes(mask);
    d.write(mask);
    for (int i = 0; i < data.length; i++) d.write(data[i] ^ mask[i & 3]);
    out.write(f.toByteArray());
    out.flush();
  }

  void send(String text) throws IOException { send(1, text.getBytes("UTF-8")); }

  /** Sıradaki mesaj (String ya da byte[]); bağlantı kapanınca istisna atar. */
  Object read() throws IOException {
    ByteArrayOutputStream msg = new ByteArrayOutputStream();
    int kind = 0;
    while (true) {
      int a = in.readUnsignedByte(), b = in.readUnsignedByte(), op = a & 15;
      long n = b & 127;
      if (n == 126) n = in.readUnsignedShort(); else if (n == 127) n = in.readLong();
      if (n < 0 || n + msg.size() > 20_000_000) throw new IOException("çok büyük");
      byte[] data = new byte[(int) n];
      in.readFully(data);
      if (op == 8) throw new EOFException();
      if (op == 9) { send(10, data); continue; }
      if (op == 10) continue;
      if (op != 0) kind = op;
      msg.write(data);
      if ((a & 0x80) == 0) continue;
      return kind == 1 ? msg.toString("UTF-8") : msg.toByteArray();
    }
  }

  /** TLS soketi kapanırken ağa yazar; ana iş parçacığında yapılırsa Android uygulamayı düşürür. */
  @Override public void close() {
    new Thread(() -> { try { s.close(); } catch (IOException e) { } }).start();
  }
}
