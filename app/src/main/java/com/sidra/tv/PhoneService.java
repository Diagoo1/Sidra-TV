package com.sidra.tv;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.BitmapFactory;
import android.media.AudioManager;
import android.os.IBinder;
import android.view.KeyEvent;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The phone as a remote. A tiny web server on the home network, running only while the person has turned it on: a page opens on the phone
 * (no app to install), pairs with the code shown on the TV, and sends keys to Sidra, changes the volume, opens apps and starts the radio.
 * Off means no service, no socket and no cost.
 */
public final class PhoneService extends Service {
    static final int PORT = 8765;
    static volatile boolean running;
    static volatile String code = "";
    /** copies of the settings leave or enter only while someone at the TV has opened this window */
    private static volatile long adminUntil;
    /** when the phone last pressed a key, so that a phone cannot walk to that switch and press it itself */
    static volatile long phoneKeyAt;
    static final int ADMIN_MINUTES = 10;

    static int adminLeft() { return (int) Math.max(0, (adminUntil - android.os.SystemClock.elapsedRealtime() + 59_999) / 60_000); }
    static void admin(boolean open) { adminUntil = open ? android.os.SystemClock.elapsedRealtime() + ADMIN_MINUTES * 60_000L : 0; }

    private ServerSocket server;
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private static final Set<String> tokens = Collections.synchronizedSet(new HashSet<>());   // paired phones, kept so a restart does not ask again
    private final SecureRandom rnd = new SecureRandom();
    private int wrong, locks;
    private long lockedUntil;

    static void start(Context c) { c.startForegroundService(new Intent(c, PhoneService.class)); }
    static void stop(Context c) { c.stopService(new Intent(c, PhoneService.class)); }

    /** the TV's address on the home network, for the phone to open */
    static String address() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback()) continue;
                Enumeration<InetAddress> as = n.getInetAddresses();
                while (as.hasMoreElements()) {
                    InetAddress a = as.nextElement();
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) return "http://" + a.getHostAddress() + ":" + PORT;
                }
            }
        } catch (IOException ignored) { }
        return "";
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int f, int id) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("phone", "Phone remote", NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, "phone").setSmallIcon(R.drawable.ic_phone).setContentTitle("Sidra").setContentText(L.ar(this) ? "التحكم من الهاتف يعمل" : "Phone remote is on").build();
        if (android.os.Build.VERSION.SDK_INT >= 34) startForeground(41, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE); else startForeground(41, n);
        if (!running) {
            tokens.addAll(getSharedPreferences("sidra_phone", MODE_PRIVATE).getStringSet("tokens", new HashSet<>()));
            code = String.format(java.util.Locale.US, "%04d", rnd.nextInt(10000));
            running = true;
            pool.execute(this::serve);
        }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        running = false;
        code = "";
        adminUntil = 0;
        try { if (server != null) server.close(); } catch (IOException ignored) { }
        pool.shutdownNow();
        super.onDestroy();
    }

    private void serve() {
        try {
            server = new ServerSocket(PORT);
            while (running) {
                final Socket s = server.accept();
                pool.execute(() -> handle(s));
            }
        } catch (IOException ignored) { }
    }

    private void handle(Socket s) {
        try (Socket sock = s) {
            sock.setSoTimeout(5000);
            InputStream in = new BufferedInputStream(sock.getInputStream());
            String line = headerLine(in);
            if (line == null) return;
            String h;
            int length = 0, headers = 0;
            while ((h = headerLine(in)) != null && !h.isEmpty()) {
                if (++headers > 60) return;
                if (h.regionMatches(true, 0, "Content-Length:", 0, 15)) length = Integer.parseInt(h.substring(15).trim());
            }
            String[] p = line.split(" ");
            if (p.length < 2) return;
            String path = p[1], query = "";
            int q = path.indexOf('?');
            if (q >= 0) { query = path.substring(q + 1); path = path.substring(0, q); }
            Map<String, String> a = new HashMap<>();
            for (String kv : query.split("&")) {
                int e = kv.indexOf('=');
                if (e > 0) a.put(kv.substring(0, e), URLDecoder.decode(kv.substring(e + 1), "UTF-8"));
            }
            OutputStream out = sock.getOutputStream();
            if (path.equals("/")) { send(out, "text/html; charset=utf-8", page().getBytes(StandardCharsets.UTF_8)); return; }
            // the reading carried to the phone: public text, nothing of the household's, so no pairing
            if (path.equals("/r")) { send(out, "text/html; charset=utf-8", Bridge.page(this, a.get("k"), a.get("p"), a.get("a")).getBytes(StandardCharsets.UTF_8)); return; }
            if (path.equals("/font")) {
                try (InputStream f = getAssets().open("mushaf/khatt.otf")) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    byte[] b = new byte[16384];
                    for (int n; (n = f.read(b)) > 0; ) bo.write(b, 0, n);
                    send(out, "font/otf", bo.toByteArray());
                }
                return;
            }
            if (path.equals("/api/pair")) { send(out, "application/json", pair(a.get("code")).getBytes()); return; }
            if (!tokens.contains(a.get("t"))) { send(out, "application/json", "{\"ok\":false,\"auth\":true}".getBytes()); return; }
            String body = "{\"ok\":true}";
            if ((path.equals("/api/backup") || path.equals("/api/restore") || path.equals("/api/admin")) && (adminLeft() == 0 || Scenes.guests(this))) {
                send(out, "application/json", "{\"ok\":false,\"admin\":true}".getBytes());
                return;
            }
            switch (path) {
                case "/api/admin": break;
                case "/api/backup": backup(out); return;
                case "/api/restore": if (!p[0].equals("POST") || !receive(in, length)) body = "{\"ok\":false}"; break;
                case "/api/photo": if (!p[0].equals("POST") || !photo(in, length)) body = "{\"ok\":false}"; break;
                case "/api/key": key(a.get("k")); break;
                case "/api/vol": vol(a.get("d")); break;
                case "/api/launch": launch(a.get("pkg")); break;
                case "/api/radio": radio(a.get("i")); break;
                case "/api/stop": QuranPlayer.stop(this); break;
                case "/api/send": body = p[0].equals("POST") ? sent(in, length) : "{\"ok\":false}"; break;
                case "/api/message": {
                    if (!p[0].equals("POST") || length <= 0 || length > 2048) { body = "{\"r\":\"bad\"}"; break; }
                    byte[] said = new byte[length];
                    new DataInputStream(in).readFully(said);
                    int later = 0;
                    try { later = Integer.parseInt(a.get("d")); } catch (NumberFormatException ignored) { }
                    body = "{\"r\":\"" + Messages.send(this, a.get("t"), a.get("n"), new String(said, StandardCharsets.UTF_8), later) + "\"}";
                    break;
                }
                case "/api/apps": body = apps(); break;
                case "/api/stations": body = stations(); break;
                default: body = "{\"ok\":false}";
            }
            send(out, "application/json; charset=utf-8", body.getBytes(StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException ignored) { }
    }

    /**
     * one guess at a time. Five wrong ones shut the door, and each time it stays shut twice as long (1, 2, 4 … up to 60 minutes),
     * so the four digits cannot be tried one after another.
     */
    private synchronized String pair(String typed) {
        if (System.currentTimeMillis() < lockedUntil) return "{\"ok\":false,\"wait\":true}";
        if (!code.isEmpty() && code.equals(typed)) {
            wrong = locks = 0;
            byte[] b = new byte[16]; rnd.nextBytes(b);
            StringBuilder sb = new StringBuilder();
            for (byte x : b) sb.append(String.format("%02x", x));
            tokens.add(sb.toString());
            getSharedPreferences("sidra_phone", MODE_PRIVATE).edit().putStringSet("tokens", new HashSet<>(tokens)).apply();
            return "{\"ok\":true,\"token\":\"" + sb + "\"}";
        }
        if (++wrong >= 5) { wrong = 0; lockedUntil = System.currentTimeMillis() + Math.min(60, 1 << Math.min(6, locks++)) * 60_000L; }
        return "{\"ok\":false}";
    }

    static boolean anyPaired(Context c) { return !c.getSharedPreferences("sidra_phone", MODE_PRIVATE).getStringSet("tokens", new HashSet<>()).isEmpty(); }

    /** every phone has to type the code again */
    static void forget(Context c) {
        tokens.clear();
        adminUntil = 0;
        Messages.forget(c);
        c.getSharedPreferences("sidra_phone", MODE_PRIVATE).edit().clear().apply();
    }

    private static String headerLine(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.read()) >= 0 && c != '\n') {
            if (sb.length() > 4096) throw new IOException("line too long");
            if (c != '\r') sb.append((char) c);
        }
        return c < 0 && sb.length() == 0 ? null : sb.toString();
    }

    private void backup(OutputStream out) throws IOException {
        ByteArrayOutputStream zip = new ByteArrayOutputStream();
        Backup.write(this, zip);
        out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/zip\r\nContent-Disposition: attachment; filename=\"Sidra-backup.zip\"\r\nContent-Length: " + zip.size() + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes());
        zip.writeTo(out);
        out.flush();
    }

    /** a copy sent from the phone is only kept; it is applied on the TV, by whoever may open the settings there */
    private synchronized boolean receive(InputStream in, int length) throws IOException {
        if (length <= 0 || length > 80 << 20) return false;
        File to = Backup.fromPhone(this), part = new File(to.getPath() + ".part");
        try {
            try (FileOutputStream f = new FileOutputStream(part)) {
                byte[] b = new byte[16384];
                int left = length, n;
                while (left > 0 && (n = in.read(b, 0, Math.min(b.length, left))) > 0) { f.write(b, 0, n); left -= n; }
                if (left > 0) return false;
            }
            Backup.check(part);
            return part.renameTo(to);
        } catch (IOException e) {
            return false;
        } finally {
            part.delete();
        }
    }

    /** a picture sent from the phone (already shrunk there) joins "my photos" */
    private synchronized boolean photo(InputStream in, int length) throws IOException {
        if (length <= 0 || length > 6 << 20) return false;
        File[] have = Library.mine(this).listFiles();
        if (have != null && have.length >= 100) return false;
        byte[] data = new byte[length];
        new DataInputStream(in).readFully(data);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (o.outWidth <= 0 || o.outWidth > 4096 || o.outHeight > 4096) return false;
        try (FileOutputStream f = new FileOutputStream(new File(Library.mine(this), "phone_" + System.currentTimeMillis() + ".jpg"))) { f.write(data); }
        Prefs.put(this, "bg_stamp", String.valueOf(System.currentTimeMillis()));
        Prefs.bump(this);
        return true;
    }

    private static void send(OutputStream out, String type, byte[] body) throws IOException {
        out.write(("HTTP/1.1 200 OK\r\nContent-Type: " + type + "\r\nContent-Length: " + body.length + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes());
        out.write(body);
        out.flush();
    }

    /** words or a link in the body of the request: shown on the TV, which asks before opening anything */
    private String sent(InputStream in, int length) throws IOException {
        if (!Send.on(this)) return "{\"ok\":false,\"off\":true}";
        if (length <= 0 || length > 4096) return "{\"ok\":false}";
        byte[] data = new byte[length];
        new DataInputStream(in).readFully(data);
        String typed = new String(data, StandardCharsets.UTF_8).trim();
        String address = Send.target(typed);
        if (address == null) return "{\"ok\":false}";
        return Send.ask(this, address, typed) ? "{\"ok\":true}" : "{\"ok\":false,\"perm\":true}";
    }

    private void key(String k) {
        if (k == null || k.equals("none")) return;
        phoneKeyAt = android.os.SystemClock.elapsedRealtime();
        if (k.equals("home") && SidraApp.top() == null && RemoteAccess.live != null) { RemoteAccess.press("home"); return; }
        if (k.equals("home")) { try { startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { } return; }
        // Sidra's own screens are steered directly; any other app through the accessibility service, if the person switched it on
        if (SidraApp.top() != null) { if (k.equals("home")) return; SidraApp.press(k); } else RemoteAccess.press(k);
    }

    private void vol(String d) {
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        if ("mute".equals(d)) am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI);
        else am.adjustStreamVolume(AudioManager.STREAM_MUSIC, "up".equals(d) ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
    }

    private void launch(String pkg) {
        if (pkg == null) return;
        for (AppRepo.App a : AppRepo.load(this, false)) if (a.pkg.equals(pkg)) { new android.os.Handler(getMainLooper()).post(() -> Guard.open(this, a.pkg, a.launch())); return; }
    }

    private void radio(String i) {
        try {
            List<Reciters.Station> st = Reciters.stations(this);
            Reciters.Station x = st.get(Integer.parseInt(i));
            QuranPlayer.radio(this, x.name, x.url);
        } catch (RuntimeException ignored) { }
    }

    private static String esc(String s) { return s.replace("\\", "\\\\").replace("\"", "\\\""); }

    private String apps() {
        StringBuilder sb = new StringBuilder("{\"ok\":true,\"items\":[");
        boolean first = true;
        for (AppRepo.App a : AppRepo.load(this, false)) { if (!first) sb.append(','); first = false; sb.append("{\"n\":\"").append(esc(a.label)).append("\",\"p\":\"").append(a.pkg).append("\"}"); }
        return sb.append("]}").toString();
    }

    private String stations() {
        StringBuilder sb = new StringBuilder("{\"ok\":true,\"items\":[");
        List<Reciters.Station> st = Reciters.stations(this);
        for (int i = 0; i < st.size(); i++) { if (i > 0) sb.append(','); sb.append("{\"n\":\"").append(esc(st.get(i).name)).append("\",\"i\":").append(i).append('}'); }
        return sb.append("]}").toString();
    }

    private String page() {
        try (InputStream in = getAssets().open("remote.html")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[4096]; int n;
            while ((n = in.read(b)) > 0) bo.write(b, 0, n);
            return bo.toString("UTF-8");
        } catch (IOException e) { return "remote page missing"; }
    }
}
