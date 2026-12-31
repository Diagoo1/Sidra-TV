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
    private static volatile long layoutUntil;
    private static volatile int owner=-1;
    static void layoutAccess(android.content.Context c,boolean open){
        owner=open?Prefs.profile(c):-1;
        layoutUntil=open?android.os.SystemClock.elapsedRealtime()+600000L:0;
    }
    /** the phone changed who is using the TV: the window the person opened stays with it */
    static void layoutFollow(android.content.Context c){ owner=Prefs.profile(c); }
    static boolean layoutOpen(android.content.Context c){
        return android.os.SystemClock.elapsedRealtime()<layoutUntil&&owner==Prefs.profile(c)
            &&!Scenes.guests(c)&&Guard.mayEdit(c,owner);
    }
    private synchronized String design(String method,InputStream in,int length)throws Exception{
        if(!layoutOpen(this))return "{\"locked\":true}";
        org.json.JSONObject post=null;
        if("POST".equals(method)){
            if(length<=0||length>8192)return "{}";
            byte[] data=new byte[length];
            new DataInputStream(in).readFully(data);
            post=new org.json.JSONObject(new String(data,"UTF-8"));
        }else if(!"GET".equals(method))return "{}";
        return PhoneDesign.request(this,post).toString();
    }
    private synchronized String layout(String method,InputStream input,int length)throws Exception{
        final String locked="{\"locked\":true}";
        if(!layoutOpen(this))return locked;
        int profile=Prefs.profile(this);
        org.json.JSONObject changes=null;
        if("POST".equals(method)){
            if(length<1||length>32768)return "{}";
            byte[] bytes=new byte[length];
            new DataInputStream(input).readFully(bytes);
            changes=new org.json.JSONObject(new String(bytes,"UTF-8"));
        }else if(!"GET".equals(method))return "{}";
        Set<String> blocked=Guard.blocked(this);
        Set<String> hidden=new HashSet<>(Prefs.hidden(this));
        org.json.JSONArray items=new org.json.JSONArray();
        for(AppRepo.App app:AppRepo.load(this)){
            if(blocked.contains(app.pkg)||getPackageName().equals(app.pkg)||app.pkg.equals("com.android.settings"))continue;
            if(changes!=null&&changes.has(app.pkg)){
                if(changes.getBoolean(app.pkg))hidden.add(app.pkg);else hidden.remove(app.pkg);
                changes.remove(app.pkg);
            }
            items.put(new org.json.JSONObject().put("n",app.label).put("p",app.pkg).put("hidden",hidden.contains(app.pkg)));
        }
        if(!layoutOpen(this)||Prefs.profile(this)!=profile)return locked;
        if(changes!=null){
            if(changes.length()!=0)return "{}";
            Prefs.setHidden(this,hidden);
            Prefs.bump(this);
            new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{
                MainActivity a=MainActivity.front;
                if(a!=null&&!a.isFinishing()&&!a.isDestroyed())a.recreate();
            });
        }
        return new org.json.JSONObject().put("ok",true).put("items",items).toString();
    }
    /** when the phone last pressed a key, so that a phone cannot walk to that switch and press it itself */
    static volatile long phoneKeyAt;
    static final int ADMIN_MINUTES = 10;

    static int adminLeft() { return (int) Math.max(0, (adminUntil - android.os.SystemClock.elapsedRealtime() + 59_999) / 60_000); }
    static void admin(boolean open) { adminUntil = open ? android.os.SystemClock.elapsedRealtime() + ADMIN_MINUTES * 60_000L : 0; }

    private ServerSocket server;
    private final ExecutorService pool = Executors.newFixedThreadPool(8);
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
        try {
            if (android.os.Build.VERSION.SDK_INT >= 34) startForeground(41, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE); else startForeground(41, n);
        } catch (RuntimeException refused) {   // a restart Android will not allow from behind: the home starts it next time
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!running) {
            tokens.addAll(getSharedPreferences("sidra_phone", MODE_PRIVATE).getStringSet("tokens", new HashSet<>()));
            code = String.format(java.util.Locale.US, "%04d", rnd.nextInt(10000));
            running = true;
            pool.execute(this::serve);
        }
        // Android may stop it to free memory while another app is in front: it has to come back by itself
        return START_STICKY;
    }

    @Override public void onDestroy() {
        running = false;
        code = "";
        adminUntil = 0; layoutUntil = 0;
        try { if (server != null) server.close(); } catch (IOException ignored) { }
        pool.shutdownNow();
        super.onDestroy();
    }

    private void serve() {
        try {
            server = new ServerSocket();
            server.setReuseAddress(true);   // a restart must not fail on the connection just closed
            server.bind(new java.net.InetSocketAddress(PORT));
            while (running) {
                final Socket s = server.accept();
                pool.execute(() -> handle(s));
            }
        } catch (IOException e) {
            // not listening: say so, so that the home starts the service again
            if (running) { running = false; stopSelf(); }
        }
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
            if (path.equals("/font") || path.equals("/font-hafs")) {
                try (InputStream f = getAssets().open(path.equals("/font") ? "mushaf/khatt.otf" : "mushaf-fine/MushafHafs.ttf")) {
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
                case "/api/app": body = app(p[0].equals("POST"), in, length, a.get("size")); break;
                case "/api/key":
                    if(!key(a.get("k")))body="{\"ok\":false,\"unavailable\":true}";
                    break;
                case "/api/vol": body=vol(a.get("d")); break;
                case "/api/sound": body=vol("read");break;
                case "/api/launch": body = answer(launch(a.get("pkg"))); break;
                case "/api/radio": body = answer(radio(a.get("i"))); break;
                case "/api/stop": QuranPlayer.stop(this); IbtihalPlayer.stop(this); break;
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
                case "/api/design":
                    try { body=design(p[0],in,length); } catch(Exception invalid){ body="{}"; }
                    break;
                case "/api/layout": try { body=layout(p[0],in,length); } catch(Exception invalid){ body="{}"; } break;
                case "/api/apps": body = apps(); break;
                case "/api/appicon": appIcon(out, a.get("pkg")); return;
                case "/api/backdrop": backdropThumb(out); return;
                case "/api/scene_thumb": sceneThumb(out, a.get("id")); return;
                case "/api/home_live": body = homeLive(); break;
                case "/api/mushaf_preview": mushafPreview(out, a.get("style")); return;
                case "/api/photo_thumb": photoThumb(out, a.get("name")); return;
                case "/api/stations": body = stations(); break;
                case "/api/addons": body = addons(); break;
                case "/api/addon": body = addon(a.get("id"), "1".equals(a.get("open"))); break;
                case "/api/mushaf": body = mushaf(a.get("s"), a.get("p"), a.get("style")); break;
                case "/api/prayer": body = prayer(a.get("adhan"), a.get("alert"), a.get("method"), a.get("iqama")); break;
                case "/api/device": body = device(a.get("blur"), a.get("welcome"), a.get("bgtime"), a.get("lang"), a.get("open")); break;
                case "/api/control":
                    try {
                        org.json.JSONObject post = null;
                        // too big to read is refused out loud: unread, it would pass for a plain read and answer "ok"
                        if (p[0].equals("POST") && length > 262144) {
                            // read it away first: closing on unread bytes resets the connection and the reason is lost
                            byte[] skip = new byte[8192];
                            for (int left = Math.min(length, 4 * 1024 * 1024), r; left > 0 && (r = in.read(skip, 0, Math.min(skip.length, left))) > 0; ) left -= r;
                            body = answer("big");
                            break;
                        }
                        if (p[0].equals("POST") && length > 0) {
                            byte[] raw = new byte[length];
                            new DataInputStream(in).readFully(raw);
                            post = new org.json.JSONObject(new String(raw, StandardCharsets.UTF_8));
                        }
                        String does = post == null ? "" : post.optString("action", "");
                        // Android drops a screen started from behind another app without saying so: say it instead
                        if (post != null && (does.startsWith("open_") || does.equals("saver_preview") || post.has("addon_open") || post.has("reader") && !post.optString("reader").equals("stop")) && !canShow()) {
                            // the button that opens a permission page cannot ask for that permission first
                            body = answer(does.endsWith("_perm") ? "front" : "perm");
                        } else {
                            int before = Prefs.rev(this);
                            body = PhoneControl.handle(this, a.get("domain"), post).toString();
                            // the home on screen only rebuilds when it comes back, so rebuild it now
                            if (Prefs.rev(this) != before) redraw();
                        }
                    } catch (Exception invalid) {
                        body = "{\"ok\":false,\"error\":\"invalid_request\"}";
                    }
                    break;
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
        adminUntil = 0; layoutUntil = 0;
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

    private synchronized void backup(OutputStream out) throws IOException {
        File zip = new File(getCacheDir(), "Sidra-to-phone.zip");
        try {
            Backup.forPhone(this, zip);
            out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/zip\r\nContent-Disposition: attachment; filename=\"Sidra-backup.zip\"\r\nContent-Length: " + zip.length() + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes());
            try (InputStream in = new java.io.FileInputStream(zip)) {
                byte[] b = new byte[16384];
                for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            }
            out.flush();
        } finally {
            zip.delete();
        }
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
        if (Library.mine(this).getUsableSpace() < (32L << 20) + length) return false;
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

    /** an app from the phone. GET with a size asks whether it can come, POST brings it, a plain GET says what became of it */
    private String app(boolean brings, InputStream in, int length, String size) {
        if (Scenes.guests(this)) return "{\"ok\":false,\"reason\":\"guests\"}";
        if (brings || size != null) {
            if (!canShow()) return answer("perm");
            return answer(brings ? Installer.take(this, in, length) : Installer.refuse(this, Long.parseLong(size)));
        }
        String at = Installer.sentState();
        return at.equals("wait") ? "{\"ok\":true,\"wait\":true}" : answer(at.isEmpty() ? null : at);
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

    private boolean key(String k) {
        if(k==null||!k.matches("up|down|left|right|home|menu|ok|back"))return "none".equals(k);
        phoneKeyAt=android.os.SystemClock.elapsedRealtime();
        AppSaver.used();
        if(k.equals("home")){
            if(SidraApp.top()==null&&RemoteAccess.live!=null&&RemoteAccess.press(k))return true;
            try{startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return true;}
            catch(RuntimeException ignored){return false;}
        }
        if(SidraApp.top()==null)return RemoteAccess.press(k);
        SidraApp.press(k);
        return true;
    }

    private String vol(String d) {
        AudioManager am=(AudioManager)getSystemService(AUDIO_SERVICE);
        int stream=AudioManager.STREAM_MUSIC;
        if(!"read".equals(d)){
            if(!"mute".equals(d)&&!"up".equals(d)&&!"down".equals(d))return "{}";
            if(am.isVolumeFixed())return "{\"fixed\":true}";
            am.adjustStreamVolume(stream,"mute".equals(d)?AudioManager.ADJUST_TOGGLE_MUTE:
                "up".equals(d)?AudioManager.ADJUST_RAISE:AudioManager.ADJUST_LOWER,AudioManager.FLAG_SHOW_UI);
        }
        int level=Math.round(100f*am.getStreamVolume(stream)/Math.max(1,am.getStreamMaxVolume(stream)));
        return "{\"ok\":true,\"level\":"+level+",\"muted\":"+am.isStreamMute(stream)+"}";
    }

    private static String answer(String why) { return why == null ? "{\"ok\":true}" : "{\"ok\":false,\"why\":\"" + why + "\"}"; }

    /** false only where Android would drop the start: below 10 nothing is restricted, and a bound accessibility service is exempt */
    private boolean canShow() {
        return android.os.Build.VERSION.SDK_INT < 29 || SidraApp.top() != null || RemoteAccess.live != null
            || android.provider.Settings.canDrawOverlays(this);
    }

    private void redraw() {
        new android.os.Handler(getMainLooper()).post(() -> {
            MainActivity a = MainActivity.front;
            if (a != null && !a.isFinishing() && !a.isDestroyed()) a.recreate();
        });
    }

    /** null when the app was asked to open, otherwise why it was not */
    private String launch(String pkg) {
        for (AppRepo.App a : AppRepo.load(this, false)) if (a.pkg.equals(pkg)) {
            if (Guard.blocked(this).contains(pkg)) return "blocked";
            if (!canShow()) return "perm";
            new android.os.Handler(getMainLooper()).post(() -> Guard.open(this, a.pkg, a.launch()));
            return null;
        }
        return "missing";
    }

    private String radio(String i) {
        try {
            List<Reciters.Station> st = Reciters.stations(this);
            Reciters.Station x = st.get(Integer.parseInt(i));
            QuranPlayer.radio(this, x.name, x.url);
            return null;
        } catch (RuntimeException e) { return "missing"; }
    }

    private static String esc(String s) { return s.replace("\\", "\\\\").replace("\"", "\\\""); }

    private final Map<String, byte[]> iconCache = Collections.synchronizedMap(new HashMap<>());

    private void appIcon(OutputStream out, String pkg) throws IOException {
        if (pkg == null || !pkg.matches("[a-zA-Z0-9._]+")) {
            send(out, "application/json", "{\"ok\":false}".getBytes(StandardCharsets.UTF_8));
            return;
        }
        byte[] png = iconCache.get(pkg);
        if (png == null) {
            try {
                android.graphics.drawable.Drawable d = getPackageManager().getApplicationIcon(pkg);
                android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888);
                android.graphics.Canvas cv = new android.graphics.Canvas(bmp);
                d.setBounds(0, 0, 96, 96);
                d.draw(cv);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 95, bo);
                bmp.recycle();
                png = bo.toByteArray();
                if (iconCache.size() < 80) iconCache.put(pkg, png);
            } catch (Exception e) {
                send(out, "application/json", "{\"ok\":false}".getBytes(StandardCharsets.UTF_8));
                return;
            }
        }
        out.write(("HTTP/1.1 200 OK\r\nContent-Type: image/png\r\nContent-Length: " + png.length + "\r\nCache-Control: max-age=3600\r\nConnection: close\r\n\r\n").getBytes());
        out.write(png);
        out.flush();
    }

    private void backdropThumb(OutputStream out) throws IOException {
        byte[] jpg = null;
        try {
            android.graphics.Bitmap src = null;
            MainActivity act = MainActivity.front;
            if (act != null && !act.isDestroyed()) {
                android.view.View root = act.getWindow() != null ? act.getWindow().getDecorView() : null;
                Backdrop bd = findBackdrop(root);
                if (bd != null) src = bd.still();
            }
            if (src == null) {
                String[] list = getAssets().list("backgrounds");
                if (list != null && list.length > 0) {
                    try (InputStream is = getAssets().open("backgrounds/" + list[0])) {
                        src = BitmapFactory.decodeStream(is);
                    }
                }
            }
            if (src != null) {
                android.graphics.Bitmap scaled = android.graphics.Bitmap.createScaledBitmap(src, 480, 270, true);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, bo);
                if (scaled != src) scaled.recycle();
                jpg = bo.toByteArray();
            }
        } catch (Exception ignored) {}
        if (jpg == null) {
            send(out, "application/json", "{\"ok\":false}".getBytes(StandardCharsets.UTF_8));
            return;
        }
        out.write(("HTTP/1.1 200 OK\r\nContent-Type: image/jpeg\r\nContent-Length: " + jpg.length + "\r\nCache-Control: max-age=30\r\nConnection: close\r\n\r\n").getBytes());
        out.write(jpg);
        out.flush();
    }

    private void sceneThumb(OutputStream out, String id) throws IOException {
        if (id == null || id.isEmpty() || id.contains("..") || id.contains("/") || id.contains("\\")) {
            send(out, "application/json", "{\"ok\":false}".getBytes(StandardCharsets.UTF_8));
            return;
        }
        byte[] jpg = null;
        try {
            android.graphics.Bitmap src = null;
            for (DepthScenes.Scene s : DepthScenes.list(this)) {
                if (id.equals(s.id) && s.thumb != null) {
                    File f = DepthScenes.file(this, s.thumb);
                    if (f.isFile()) {
                        BitmapFactory.Options o = new BitmapFactory.Options();
                        o.inSampleSize = 2;
                        src = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
                    }
                    break;
                }
            }
            if (src == null) {
                try (InputStream is = getAssets().open("backgrounds/" + id)) {
                    BitmapFactory.Options o = new BitmapFactory.Options();
                    o.inSampleSize = 2;
                    src = BitmapFactory.decodeStream(is, null, o);
                } catch (Exception ignored) {}
            }
            if (src != null) {
                android.graphics.Bitmap scaled = android.graphics.Bitmap.createScaledBitmap(src, 320, 180, true);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 78, bo);
                if (scaled != src) scaled.recycle();
                src.recycle();
                jpg = bo.toByteArray();
            }
        } catch (Exception ignored) {}
        if (jpg == null) {
            send(out, "application/json", "{\"ok\":false}".getBytes(StandardCharsets.UTF_8));
            return;
        }
        out.write(("HTTP/1.1 200 OK\r\nContent-Type: image/jpeg\r\nContent-Length: " + jpg.length + "\r\nCache-Control: max-age=3600\r\nConnection: close\r\n\r\n").getBytes());
        out.write(jpg);
        out.flush();
    }

    private String homeLive() {
        try {
            org.json.JSONObject out = new org.json.JSONObject()
                .put("ok", true)
                .put("scene_snapshot_v", 2);
            java.util.Calendar now = Place.calendar(this);
            String[] clk = Dates.clock(this, now);
            Place.City cityObj = Place.city(this);
            int h24 = now.get(java.util.Calendar.HOUR_OF_DAY), min = now.get(java.util.Calendar.MINUTE);
            int h12 = h24 % 12; if (h12 == 0) h12 = 12;
            String clkEn = String.format(java.util.Locale.US, "%d:%02d", Dates.h24(this) ? h24 : h12, min);
            String[] dEn = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
            String[] mEn = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
            String[] hEn = {"Muharram", "Safar", "Rabi' I", "Rabi' II", "Jumada I", "Jumada II", "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"};
            String gregEn = dEn[now.get(java.util.Calendar.DAY_OF_WEEK) - 1] + ", " + now.get(java.util.Calendar.DAY_OF_MONTH) + " " + mEn[now.get(java.util.Calendar.MONTH)];
            java.time.LocalDate ldNow = java.time.LocalDate.of(now.get(java.util.Calendar.YEAR), now.get(java.util.Calendar.MONTH) + 1, now.get(java.util.Calendar.DAY_OF_MONTH));
            java.time.chrono.HijrahDate hdNow = java.time.chrono.HijrahDate.from(ldNow.plusDays(Dates.hijriShift(this)));
            String hijriEn = hdNow.get(java.time.temporal.ChronoField.DAY_OF_MONTH) + " " + hEn[hdNow.get(java.time.temporal.ChronoField.MONTH_OF_YEAR) - 1] + " " + hdNow.get(java.time.temporal.ChronoField.YEAR) + " AH";
            out.put("tv_name", Prefs.get(this, "tv_name", ""))
               .put("tv_ar", L.ar(this))
               .put("clock", clk[0])
               .put("clock_en", clkEn)
               .put("clock_ampm", clk.length > 1 ? clk[1] : "")
               .put("clock_ampm_en", now.get(java.util.Calendar.HOUR_OF_DAY) < 12 ? "AM" : "PM")
               .put("gregorian", Dates.gregorian(this, now))
               .put("gregorian_en", gregEn)
               .put("hijri", Dates.hijri(this, now))
               .put("hijri_en", hijriEn)
               .put("greeting", Dates.morning(now) ? "صباح الخير" : "مساء الخير")
               .put("greeting_en", Dates.morning(now) ? "Good Morning" : "Good Evening")
               .put("place", Place.name(this))
               .put("place_ar", cityObj.ar)
               .put("place_en", cityObj.en);

            // Real today's prayer times (exact 5 columns shown on TV home)
            java.time.LocalDate today = java.time.LocalDate.of(
                now.get(java.util.Calendar.YEAR), now.get(java.util.Calendar.MONTH) + 1, now.get(java.util.Calendar.DAY_OF_MONTH));
            double[] times = Place.times(this, today);
            double curH = now.get(java.util.Calendar.HOUR_OF_DAY) + now.get(java.util.Calendar.MINUTE) / 60.0;
            String[] pAr = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};
            String[] pEn = {"Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"};
            if (Modes.friday(this)) { pAr[2] = "الجمعة"; pEn[2] = "Jumu'ah"; }
            org.json.JSONArray pArr = new org.json.JSONArray();
            int nextIdx = 0;
            int nextSlot = 0;
            boolean foundNext = false;
            int[] slots = {0, 2, 3, 4, 5};
            for (int si = 0; si < slots.length; si++) {
                int i = slots[si];
                String hm = Dates.hm(this, times[i]);
                int ph = (int) Math.floor(times[i]) % 24;
                int pm = (int) Math.round((times[i] - Math.floor(times[i])) * 60) % 60;
                int ph12 = ph % 12; if (ph12 == 0) ph12 = 12;
                String hmEn = String.format(java.util.Locale.US, "%d:%02d %s", ph12, pm, ph < 12 ? "AM" : "PM");
                pArr.put(new org.json.JSONObject().put("id", i).put("ar", pAr[i]).put("en", pEn[i]).put("time", hm).put("time_en", hmEn));
                if (!foundNext && times[i] > curH) { nextIdx = i; nextSlot = si; foundNext = true; }
            }
            double remH = times[nextIdx] - curH;
            if (remH < 0) remH += 24.0;
            int remTotalMin = Math.max(1, (int) Math.round(remH * 60.0));
            int rHrs = remTotalMin / 60, rMins = remTotalMin % 60;
            String remAr = pAr[nextIdx] + " بعد " + (rHrs > 0 ? L.digits(this, rHrs + " س و " + rMins + " د") : L.digits(this, rMins + " د"));
            String remEn = pEn[nextIdx] + " in " + (rHrs > 0 ? (rHrs + "h " + rMins + "m") : (rMins + "m"));
            int nh = (int) Math.floor(times[nextIdx]) % 24;
            int nm = (int) Math.round((times[nextIdx] - Math.floor(times[nextIdx])) * 60) % 60;
            int nh12 = nh % 12; if (nh12 == 0) nh12 = 12;
            String nextEnTime = String.format(java.util.Locale.US, "%d:%02d %s", nh12, nm, nh < 12 ? "AM" : "PM");
            out.put("prayers", pArr)
               .put("next_prayer_slot", nextSlot)
               .put("next_prayer_ar", pAr[nextIdx])
               .put("next_prayer_en", pEn[nextIdx])
               .put("next_prayer_rem_ar", remAr)
               .put("next_prayer_rem_en", remEn)
               .put("next_prayer_time", Dates.hm(this, times[nextIdx]))
               .put("next_prayer_time_en", nextEnTime);

            // Real cached weather + exact Arabic-Indic / English formatted strings
            Weather.Now wx = Weather.cached(this);
            if (wx != null) {
                String tAr = L.digits(this, wx.temp + "°");
                String hlAr = L.digits(this, "العظمى " + wx.hi + "° · الصغرى " + wx.lo + "°");
                String hlEn = "H " + wx.hi + "° · L " + wx.lo + "°";
                out.put("weather", new org.json.JSONObject()
                    .put("temp", wx.temp).put("hi", wx.hi).put("lo", wx.lo).put("code", wx.code)
                    .put("desc", Weather.describe(this, wx.code))
                    .put("temp_str", tAr)
                    .put("hilo_str", hlAr)
                    .put("hilo_en", hlEn));
            }

            // Real verse, mushaf page & adhkar preview — pull LIVE displayed CardsRow first!
            out.put("mushaf_page", Prefs.number(this, "mushaf_page", 1, 1, 604));
            String liveVerseText = "", liveVerseRef = "", liveReadingLabel = "";
            String liveDhikrText = "", liveDhikrSource = "", liveDhikrTitle = "", liveDhikrWhen = "", liveDhikrCount = "";
            String livePrayerSummary = "";
            MainActivity fa = MainActivity.front != null ? MainActivity.front : MainActivity.lastInstance;
            if (fa != null && fa.cards != null) {
                try {
                    CardsRow cr = fa.cards;
                    CharSequence cs;
                    if ((cs = cr.verseBody()) != null) liveVerseText = cs.toString().trim();
                    if ((cs = cr.verseSummary()) != null) liveVerseRef = cs.toString().trim();
                    if ((cs = cr.readingLabel()) != null) liveReadingLabel = cs.toString().trim();
                    if ((cs = cr.dhikrSummary()) != null) liveDhikrText = cs.toString().trim();
                    if ((cs = cr.dhikrSource()) != null) liveDhikrSource = cs.toString().trim();
                    if ((cs = cr.dhikrLabel()) != null) liveDhikrTitle = cs.toString().trim();
                    if ((cs = cr.dhikrPeriod()) != null) liveDhikrWhen = cs.toString().trim();
                    if ((cs = cr.dhikrCountLabel()) != null) liveDhikrCount = cs.toString().trim();
                    if ((cs = cr.prayerSummary()) != null) livePrayerSummary = cs.toString().trim();
                    out.put("live_cards_captured", true);
                } catch (Throwable ignored) {}
            }
            if (!livePrayerSummary.isEmpty()) out.put("live_prayer_summary", livePrayerSummary);
            if (!liveReadingLabel.isEmpty()) out.put("reading_label", liveReadingLabel);
            if (!liveVerseText.isEmpty()) {
                out.put("verse_text", liveVerseText).put("verse_ref", liveVerseRef);
            } else {
                Content.Verse[] vs = Content.verses(this);
                if (vs != null && vs.length > 0) {
                    int idx = Math.abs((int) (today.toEpochDay() % vs.length));
                    out.put("verse_text", vs[idx].text).put("verse_ref", vs[idx].surah + " · " + vs[idx].ayah);
                }
            }
            Content.Dhikr[] dh = Content.adhkar(this);
            boolean morning = now.get(java.util.Calendar.HOUR_OF_DAY) < 15;
            out.put("adhkar_period_ar", !liveDhikrTitle.isEmpty() ? liveDhikrTitle : (morning ? "أذكار الصباح" : "أذكار المساء"))
               .put("adhkar_period_en", morning ? "Morning Adhkar" : "Evening Adhkar")
               .put("adhkar_when_ar", !liveDhikrWhen.isEmpty() ? liveDhikrWhen : (morning ? "حتى الضحى" : "حتى العشاء"))
               .put("adhkar_when_en", morning ? "Until Duha" : "Until Isha")
               .put("adhkar_count", liveDhikrCount);
            if (!liveDhikrText.isEmpty()) {
                out.put("adhkar_text", liveDhikrText).put("adhkar_source", liveDhikrSource);
            } else if (dh != null && dh.length > 0) {
                int idx = Math.abs((int) ((now.get(java.util.Calendar.HOUR_OF_DAY)) % dh.length));
                out.put("adhkar_text", dh[idx].text).put("adhkar_source", dh[idx].source);
            }

            // Real TV home dock apps & layout metadata for pixel-exact Studio preview
            int dCount = Prefs.number(this, "dock_count", 0, 0, 12);
            String tilesSz = Prefs.get(this, "tiles", "m");
            int defaultDock = "s".equals(tilesSz) ? 6 : "l".equals(tilesSz) ? 4 : 5;
            int effDock = dCount >= 4 ? dCount : defaultDock;
            java.util.List<AppRepo.App> allApps = AppRepo.load(this);
            java.util.List<AppRepo.App> favApps = AppRepo.favourites(this, allApps, effDock);
            org.json.JSONArray dockArr = new org.json.JSONArray();
            for (int i = 0; i < Math.min(effDock, favApps.size()); i++) {
                AppRepo.App ap = favApps.get(i);
                boolean isAddons = ap.pkg != null && (ap.pkg.startsWith("sidra:addons") || ap.pkg.equals("addons") || "الإضافات".equals(ap.label) || "Add-ons".equalsIgnoreCase(ap.label));
                dockArr.put(new org.json.JSONObject().put("pkg", ap.pkg).put("name", ap.label).put("is_addons", isAddons));
            }
            out.put("dock_apps", dockArr)
               .put("tiles", tilesSz)
               .put("dock_count", dCount)
               .put("theme", Prefs.get(this, "theme", "gold"))
               .put("cards_order", Prefs.get(this, "cards_order", "0"))
               .put("depth_cards", Prefs.get(this, "depth_cards", "prayer,verse"))
               .put("studio_home", Prefs.get(this, "studio_home", ""))
               .put("studio_depth", Prefs.get(this, "studio_depth", ""))
               .put("depth_home", Prefs.get(this, "depth_home", ""))
               .put("home_clock", Prefs.get(this, "home_clock", "digital"))
               .put("home_clock_size", Prefs.get(this, "home_clock_size", "100"))
               .put("glass_blur", Prefs.get(this, "glass_blur", "1"));

            // Real device snapshot + Arabic-Indic formatted RAM/Disk strings matching TV DeviceCard
            DeviceStatus.Snap snap = DeviceStatus.read(this);
            String ramAr = L.digits(this, String.format(java.util.Locale.US, "%.1f", snap.ramUsed).replace('.', '٫')
                + " جيجا من " + String.format(java.util.Locale.US, "%.1f", snap.ramTotal).replace('.', '٫') + " جيجا");
            String diskAr = L.digits(this, String.format(java.util.Locale.US, "%.1f", snap.diskUsed).replace('.', '٫')
                + " جيجا من " + String.format(java.util.Locale.US, "%.1f", snap.diskTotal).replace('.', '٫') + " جيجا");
            out.put("ram_used_mb", Math.round(snap.ramUsed * 1024))
               .put("ram_total_mb", Math.round(snap.ramTotal * 1024))
               .put("disk_used_mb", Math.round(snap.diskUsed * 1024))
               .put("disk_total_mb", Math.round(snap.diskTotal * 1024))
               .put("ram_label_ar", ramAr)
               .put("disk_label_ar", diskAr);

            // Real active audio playback state
            boolean qActive = QuranPlayer.playing != 0;
            boolean iActive = IbtihalPlayer.active();
            org.json.JSONObject play = new org.json.JSONObject()
                .put("active", qActive || iActive)
                .put("paused", qActive ? QuranPlayer.paused : (iActive && IbtihalPlayer.paused))
                .put("kind", qActive ? (QuranPlayer.playing == -1 ? "radio" : "quran") : (iActive ? "ibtihal" : "none"))
                .put("title", qActive ? QuranPlayer.label(this) : (iActive && IbtihalPlayer.current() != null ? IbtihalPlayer.current().title : ""));
            out.put("playing", play);

            // Real active services
            out.put("services", new org.json.JSONObject()
                .put("adhan", PrayerAlarm.enabled(this))
                .put("adhkar", Prefs.get(this, "dhikr_on", "0").equals("1"))
                .put("cinema", Scenes.cinema(this))
                .put("guest", Scenes.guests(this))
                .put("layout_open", layoutOpen(this))
                .put("admin_open", adminLeft() > 0));
            return out.toString();
        } catch (Exception e) {
            return "{\"ok\":false}";
        }
    }

    private void mushafPreview(OutputStream out, String style) throws IOException {
        String asset = "print".equals(style) ? "mushaf_look_print.webp" : "mushaf_look_plain.webp";
        try (InputStream is = getAssets().open(asset)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
            byte[] data = bo.toByteArray();
            out.write(("HTTP/1.1 200 OK\r\nContent-Type: image/webp\r\nContent-Length: " + data.length + "\r\nCache-Control: max-age=86400\r\nConnection: close\r\n\r\n").getBytes());
            out.write(data);
            out.flush();
        } catch (Exception e) {
            send(out, "application/json", "{\"ok\":false}".getBytes(StandardCharsets.UTF_8));
        }
    }

    private void photoThumb(OutputStream out, String name) throws IOException {
        if (name == null || name.isEmpty() || name.contains("/") || name.contains("\\") || name.contains("..")) {
            send(out, "application/json", "{\"ok\":false}".getBytes(StandardCharsets.UTF_8));
            return;
        }
        File f = new File(Library.mine(this), name);
        if (!f.isFile()) {
            send(out, "application/json", "{\"ok\":false}".getBytes(StandardCharsets.UTF_8));
            return;
        }
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 4;
            android.graphics.Bitmap src = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            if (src == null) throw new IOException();
            android.graphics.Bitmap scaled = android.graphics.Bitmap.createScaledBitmap(src, 320, 180, true);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 78, bo);
            if (scaled != src) scaled.recycle();
            src.recycle();
            byte[] jpg = bo.toByteArray();
            out.write(("HTTP/1.1 200 OK\r\nContent-Type: image/jpeg\r\nContent-Length: " + jpg.length + "\r\nCache-Control: max-age=600\r\nConnection: close\r\n\r\n").getBytes());
            out.write(jpg);
            out.flush();
        } catch (Exception e) {
            send(out, "application/json", "{\"ok\":false}".getBytes(StandardCharsets.UTF_8));
        }
    }

    private static Backdrop findBackdrop(android.view.View v) {
        if (v instanceof Backdrop) return (Backdrop) v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup vg = (android.view.ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                Backdrop b = findBackdrop(vg.getChildAt(i));
                if (b != null) return b;
            }
        }
        return null;
    }

    private String apps() {
        StringBuilder sb = new StringBuilder("{\"ok\":true,\"items\":[");
        boolean first = true;
        Set<String> seen = new HashSet<>();
        for (AppRepo.App a : AppRepo.load(this, false)) {
            if (a.pkg == null || !seen.add(a.pkg) || a.launch() == null) continue;
            if (!first) sb.append(',');
            first = false;
            sb.append("{\"n\":\"").append(esc(a.label)).append("\",\"p\":\"").append(a.pkg).append("\"}");
        }
        return sb.append("]}").toString();
    }

    private String stations() {
        StringBuilder sb = new StringBuilder("{\"ok\":true,\"items\":[");
        List<Reciters.Station> st = Reciters.stations(this);
        for (int i = 0; i < st.size(); i++) { if (i > 0) sb.append(','); sb.append("{\"n\":\"").append(esc(st.get(i).name)).append("\",\"i\":").append(i).append('}'); }
        return sb.append("]}").toString();
    }

    private String addons() {
        StringBuilder sb = new StringBuilder("{\"items\":[");
        for (int i = 0; i < Addons.ALL.length; i++) {
            Addons.Addon ad = Addons.ALL[i];
            if (i > 0) sb.append(',');
            sb.append("{\"id\":\"").append(esc(ad.id))
              .append("\",\"n\":\"").append(esc(ad.ar))
              .append("\",\"en\":\"").append(esc(ad.en))
              .append("\",\"on\":").append(Addons.on(this, ad)).append('}');
        }
        return sb.append("]}").toString();
    }

    private String addon(String id, boolean open) {
        if (id == null) return "{\"ok\":false}";
        for (Addons.Addon ad : Addons.ALL) {
            if (ad.id.equals(id)) {
                if (open) {
                    if (!Addons.on(this, ad)) return "{\"ok\":false,\"off\":true}";
                    Intent i = Addons.open(id);
                    if (i != null) { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); }
                    return "{\"ok\":true,\"opened\":true}";
                }
                boolean next = !Addons.on(this, ad);
                Prefs.put(this, "addon_" + ad.id, next ? "1" : "0");
                Prefs.bump(this);
                return "{\"ok\":true,\"on\":" + next + "}";
            }
        }
        return "{\"ok\":false}";
    }

    private String mushaf(String surah, String page, String style) {
        if ("0".equals(style) || "1".equals(style)) Prefs.put(this, "mushaf_style", style);
        if (surah == null && page == null) {
            String curP = Prefs.get(this, "mushaf_page", "1");
            String curS = Prefs.get(this, "mushaf_surah", "1");
            String curSt = Prefs.get(this, "mushaf_style", "0");
            return "{\"ok\":true,\"page\":" + curP + ",\"surah\":" + curS + ",\"style\":" + curSt + "}";
        }
        Intent i = new Intent(this, MushafActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { if (page != null) i.putExtra("page", Integer.parseInt(page)); } catch (NumberFormatException ignored) { }
        try { if (surah != null) i.putExtra("surah", Integer.parseInt(surah)); } catch (NumberFormatException ignored) { }
        startActivity(i);
        return "{\"ok\":true}";
    }

    private String prayer(String adhan, String alert, String method, String iqama) {
        if (adhan != null) {
            try {
                int v = Integer.parseInt(adhan);
                if (v >= 0 && v <= 4) Prefs.put(this, "adhan_voice", String.valueOf(v));
            } catch (NumberFormatException ignored) { }
        }
        if ("full".equals(alert) || "banner".equals(alert)) {
            Prefs.put(this, "alert_style", alert);
        }
        if (method != null) {
            try {
                int m = Integer.parseInt(method);
                if (m >= 0 && m <= 5) Prefs.put(this, "prayer_method", String.valueOf(m));
            } catch (NumberFormatException ignored) { }
        }
        if ("0".equals(iqama) || "1".equals(iqama)) Prefs.put(this, "iqama_on", iqama);
        return "{\"ok\":true,\"place\":\"" + esc(Place.name(this))
                + "\",\"adhan\":" + Prefs.get(this, "adhan_voice", "0")
                + ",\"alert\":\"" + esc(Prefs.get(this, "alert_style", "full"))
                + "\",\"method\":" + Prefs.get(this, "prayer_method", "0")
                + ",\"iqama\":" + Prefs.get(this, "iqama_on", "1").equals("1") + "}";
    }

    private String device(String blur, String welcome, String bgtime, String lang, String open) {
        if ("0".equals(blur) || "1".equals(blur)) { Prefs.put(this, "glass_blur", blur); Prefs.bump(this); }
        if ("0".equals(welcome) || "1".equals(welcome)) { Prefs.put(this, "welcome_on", welcome); }
        if ("0".equals(bgtime) || "1".equals(bgtime)) { Prefs.put(this, "bg_time", bgtime); Prefs.bump(this); }
        if ("ar".equals(lang) || "en".equals(lang)) { Prefs.put(this, "lang", lang); Prefs.bump(this); }
        if ("storage".equals(open)) {
            startActivity(new Intent(this, StorageActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        return "{\"ok\":true,\"blur\":" + GlassCard.blurOn(this)
                + ",\"welcome\":" + Prefs.get(this, "welcome_on", "1").equals("1")
                + ",\"bgtime\":" + Backdrop.followsTime(this)
                + ",\"guest\":" + Scenes.guests(this)
                + ",\"lang\":\"" + esc(Prefs.get(this, "lang", "ar")) + "\"}";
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
