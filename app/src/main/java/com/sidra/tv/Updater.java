package com.sidra.tv;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Looks at the project's latest GitHub release. What happens when it is newer is up to Installer, which has two versions:
 * src/direct downloads and installs it, src/store (the app stores' build) only says it is out.
 */
final class Updater {
    static final String API = "https://api.github.com/repos/Diagoo1/Sidra-TV/releases/latest";

    interface Listener { void on(String state, String text); }   // state: checking, none, found, loading, installing, error

    /** how much of the download has arrived, 0..100; -1 before it starts */
    static volatile int percent = -1;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Updater() { }

    static boolean newer(String remote, String mine) {
        String[] a = remote.replaceAll("[^0-9.]", "").split("\\."), b = mine.replaceAll("[^0-9.]", "").split("\\.");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length && !a[i].isEmpty() ? Integer.parseInt(a[i]) : 0, y = i < b.length && !b[i].isEmpty() ? Integer.parseInt(b[i]) : 0;
            if (x != y) return x > y;
        }
        return false;
    }

    private static android.content.SharedPreferences meta(Context c) { return c.getSharedPreferences("sidra_meta", Context.MODE_PRIVATE); }

    /** the newer version seen at the last look ("v0.9.6"), or null; no network, safe to call anywhere */
    static String waiting(Context c) {
        String tag = meta(c).getString("update_tag", "");
        return !tag.isEmpty() && newer(tag, BuildConfig.VERSION_NAME) ? tag : null;
    }

    /** a quiet look, at most every six hours, only to put the little mark on the buttons; nothing is downloaded */
    static void peek(final Context ctx, final Runnable seen) {
        final Context c = ctx.getApplicationContext();
        long since = System.currentTimeMillis() - meta(c).getLong("update_at", 0);
        if (since >= 0 && since < 6 * 3_600_000L) return;
        new Thread(() -> {
            try {
                String tag = new JSONObject(new String(read(open(API)), "UTF-8")).optString("tag_name", "");
                meta(c).edit().putString("update_tag", tag).putLong("update_at", System.currentTimeMillis()).apply();
                MAIN.post(seen);
            } catch (Exception ignored) { }   // offline: try again next time
        }, "sidra-peek").start();
    }

    /** check and, if there is something newer, pass it to Installer. Runs off the main thread; the listener is called on the main one. */
    static void run(final Context ctx, final boolean ar, final Listener l) {
        final Context c = ctx.getApplicationContext();
        percent = -1;
        new Thread(() -> {
            try {
                post(l, "checking", ar ? "جارٍ الفحص…" : "Checking…");
                String body = new String(read(open(API)), "UTF-8");
                JSONObject rel = new JSONObject(body);
                String tag = rel.optString("tag_name", "");
                meta(c).edit().putString("update_tag", tag).putLong("update_at", System.currentTimeMillis()).apply();
                if (tag.isEmpty() || !newer(tag, BuildConfig.VERSION_NAME)) {
                    post(l, "none", ar ? "أنت على أحدث إصدار " + BuildConfig.VERSION_NAME : "You have the latest version " + BuildConfig.VERSION_NAME);
                    return;
                }
                Installer.start(c, ar, tag, rel, l);
            } catch (Exception e) {
                post(l, "error", ar ? "تعذّر التحديث، تأكد من الاتصال بالإنترنت" : "Update failed, check the internet");
            }
        }, "sidra-update").start();
    }

    static HttpURLConnection open(String u) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
        h.setConnectTimeout(12000);
        h.setReadTimeout(20000);
        h.setRequestProperty("User-Agent", "Sidra-TV");
        h.setRequestProperty("Accept", "application/vnd.github+json");
        h.setInstanceFollowRedirects(true);
        if (h.getResponseCode() >= 300) throw new java.io.IOException("http " + h.getResponseCode());
        return h;
    }

    private static byte[] read(HttpURLConnection h) throws Exception {
        try (InputStream in = h.getInputStream(); java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream()) {
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) o.write(b, 0, n);
            return o.toByteArray();
        }
    }

    static void post(Listener l, String st, String tx) { MAIN.post(() -> l.on(st, tx)); }
}
