package com.sidra.tv;

import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;

/**
 * Ad blocking with nothing installed: Android's own "Private DNS" is pointed at a server that does not answer for advertisers.
 * Changing it needs WRITE_SECURE_SETTINGS, which only adb (or the setup screen, which speaks adb) can give.
 */
final class AdDns {
    private AdDns() { }

    /** "" is "none": the TV goes back to what it did before Sidra touched it */
    static final String[] HOSTS = {"", "dns.google", "dns.adguard-dns.com", "family.adguard-dns.com", "one.one.one.one", "security.cloudflare-dns.com", "dns.quad9.net"};

    static String name(int i, boolean ar) {
        String[] a = {"غير مفعّل", "\u200fGoogle", "\u200fAdGuard لمنع الإعلانات", "\u200fAdGuard للعائلة", "\u200fCloudflare", "\u200fCloudflare ضد المواقع الضارة", "\u200fQuad9 ضد المواقع الضارة"};
        String[] e = {"Off", "Google", "AdGuard, blocks ads", "AdGuard for families", "Cloudflare", "Cloudflare, blocks harmful sites", "Quad9, blocks harmful sites"};
        return (ar ? a : e)[i];
    }

    /** Private DNS exists from Android 9 */
    static boolean supported() { return Build.VERSION.SDK_INT >= 28; }

    static boolean allowed(Context c) { return c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED; }

    /** which of HOSTS the TV is using now; -1 for a server somebody typed by hand */
    static int current(Context c) {
        ContentResolver r = c.getContentResolver();
        if (!"hostname".equals(Settings.Global.getString(r, "private_dns_mode"))) return 0;
        int i = java.util.Arrays.asList(HOSTS).indexOf(String.valueOf(Settings.Global.getString(r, "private_dns_specifier")));
        return Math.max(-1, i);
    }

    /** the first time Sidra may: start on Google, unless the owner already chose a server of their own */
    static void first(Context c) {
        if (!supported() || !allowed(c) || !Prefs.get(c, "dns", "").isEmpty()) return;
        if (current(c) != 0 || "hostname".equals(Settings.Global.getString(c.getContentResolver(), "private_dns_mode"))) return;
        set(c, 1);
    }

    /** the hostname in force now, or null when Private DNS is not set to one */
    static String host(Context c) {
        ContentResolver r = c.getContentResolver();
        return "hostname".equals(Settings.Global.getString(r, "private_dns_mode")) ? Settings.Global.getString(r, "private_dns_specifier") : null;
    }

    /** Android itself says it has reached this server and is using it */
    static boolean working(Context c, String host) {
        LinkProperties p = network(c);
        return p != null && p.isPrivateDnsActive() && host.equalsIgnoreCase(p.getPrivateDnsServerName());
    }

    /**
     * A hostname somebody typed. The server is asked a real question first, on its DNS-over-TLS port; only if it
     * answers is the TV pointed at it, so a wrong name never takes the internet down. Android's own word is not enough:
     * right after a change it can still report the old server's success.
     */
    static void custom(Context c, String host, java.util.function.Consumer<Boolean> done) {
        final Context app = c.getApplicationContext();
        final ContentResolver r = app.getContentResolver();
        final Handler h = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            final boolean answers = answers(host);
            h.post(() -> {
                if (answers) {
                    String mode = Settings.Global.getString(r, "private_dns_mode");
                    if (!"hostname".equals(mode)) Prefs.put(app, "dns_before", mode == null ? "opportunistic" : mode);
                    Settings.Global.putString(r, "private_dns_specifier", host);
                    Settings.Global.putString(r, "private_dns_mode", "hostname");
                    Prefs.put(app, "dns", host);
                }
                done.accept(answers);
            });
        }, "sidra-dns").start();
    }

    /** true if a DNS-over-TLS server with a certificate for this name replies to a lookup */
    private static boolean answers(String host) {
        // "example.com", type A, with the two length bytes DNS uses over a stream
        byte[] q = {0, 29, 0x51, 0x44, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0, 7, 'e', 'x', 'a', 'm', 'p', 'l', 'e', 3, 'c', 'o', 'm', 0, 0, 1, 0, 1};
        try (java.net.Socket plain = new java.net.Socket()) {
            plain.connect(new java.net.InetSocketAddress(host, 853), 6000);
            plain.setSoTimeout(6000);
            try (javax.net.ssl.SSLSocket s = (javax.net.ssl.SSLSocket) ((javax.net.ssl.SSLSocketFactory) javax.net.ssl.SSLSocketFactory.getDefault()).createSocket(plain, host, 853, true)) {
                javax.net.ssl.SSLParameters p = s.getSSLParameters();
                p.setEndpointIdentificationAlgorithm("HTTPS");   // the certificate must be for this name
                s.setSSLParameters(p);
                s.getOutputStream().write(q);
                s.getOutputStream().flush();
                java.io.DataInputStream in = new java.io.DataInputStream(s.getInputStream());
                int n = in.readUnsignedShort();
                return n >= 12 && in.readUnsignedByte() == 0x51 && in.readUnsignedByte() == 0x44;
            }
        } catch (java.io.IOException | RuntimeException e) { return false; }
    }

    static void set(Context c, int i) {
        final Context app = c.getApplicationContext();
        final ContentResolver r = app.getContentResolver();
        final String mode = Settings.Global.getString(r, "private_dns_mode"), host = Settings.Global.getString(r, "private_dns_specifier");
        if (!"hostname".equals(mode)) Prefs.put(app, "dns_before", mode == null ? "opportunistic" : mode);
        Prefs.put(app, "dns", i == 0 ? "none" : HOSTS[i]);
        if (i == 0) { Settings.Global.putString(r, "private_dns_mode", Prefs.get(app, "dns_before", "opportunistic")); return; }
        final boolean online = network(app) != null;
        Settings.Global.putString(r, "private_dns_specifier", HOSTS[i]);
        Settings.Global.putString(r, "private_dns_mode", "hostname");
        if (!online) return;
        // a server this network cannot reach would take the whole internet with it: look again, and take it back if so
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (!HOSTS[i].equals(Settings.Global.getString(r, "private_dns_specifier")) || !"hostname".equals(Settings.Global.getString(r, "private_dns_mode"))) return;
            LinkProperties p = network(app);
            if (p == null || p.isPrivateDnsActive()) return;
            Settings.Global.putString(r, "private_dns_mode", mode == null ? "opportunistic" : mode);
            if (host != null) Settings.Global.putString(r, "private_dns_specifier", host);
            Prefs.put(app, "dns", "none");
            Toast.makeText(app, L.ar(app) ? "الشبكة دي مش واصلة للسيرفر، رجّعت الإعداد زي ما كان" : "This network cannot reach that server, so the old setting is back", Toast.LENGTH_LONG).show();
        }, 8000);
    }

    private static LinkProperties network(Context c) {
        ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network n = m == null ? null : m.getActiveNetwork();
        return n == null ? null : m.getLinkProperties(n);
    }
}
