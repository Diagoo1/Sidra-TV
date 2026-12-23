package com.sidra.tv;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Looks at the project's latest GitHub release and, when it is newer, downloads the APK and hands it to the system installer.
 * It is an update of the same app signed with the same key, so it replaces it in place and keeps everything the person set.
 */
final class Updater {
    static final String API = "https://api.github.com/repos/Diagoo1/Sidra-TV/releases/latest";

    interface Listener { void on(String state, String text); }   // state: checking, none, found, loading, installing, error

    /** how much of the download has arrived, 0..100; -1 before it starts */
    static volatile int percent = -1;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** who is watching the install that is under way: the system answers later, through InstallResult */
    private static volatile Listener watching;
    private static volatile boolean watchingAr;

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

    /** check and, if there is something newer, install it. Runs off the main thread; the listener is called on the main one. */
    static void run(final Context ctx, final boolean ar, final Listener l) {
        final Context c = ctx.getApplicationContext();
        percent = -1;
        new Thread(() -> {
            PackageInstaller.Session open = null;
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
                String url = null, digest = "";
                JSONArray assets = rel.optJSONArray("assets");
                if (assets != null) for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    if (a.optString("name").endsWith(".apk")) { url = a.optString("browser_download_url"); digest = a.optString("digest", ""); break; }
                }
                if (url == null) { post(l, "error", ar ? "لا يوجد ملف تثبيت في الإصدار" : "The release has no APK"); return; }
                if (Build.VERSION.SDK_INT >= 26 && !c.getPackageManager().canRequestPackageInstalls()) {
                    post(l, "error", ar ? "اسمح لسِدرة بتثبيت التحديثات ثم أعد المحاولة" : "Allow Sidra to install updates, then try again");
                    c.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return;
                }
                post(l, "loading", ar ? "تنزيل " + tag + "…" : "Downloading " + tag + "…");
                HttpURLConnection h = open(url);
                long total = h.getContentLengthLong();
                PackageInstaller pi = c.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                int id;
                sp.setAppPackageName(c.getPackageName());   // the system refuses any file that is not Sidra
                id = pi.createSession(sp);
                PackageInstaller.Session s = pi.openSession(id);
                open = s;
                java.security.MessageDigest sum = java.security.MessageDigest.getInstance("SHA-256");
                long done = 0;
                int lastPct = -1;
                try (InputStream in = h.getInputStream(); OutputStream out = s.openWrite("sidra.apk", 0, total > 0 ? total : -1)) {
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        sum.update(buf, 0, n);
                        done += n;
                        if (total > 0) {
                            int pct = (int) (done * 100 / total);
                            if (pct != lastPct) { lastPct = pct; percent = pct; post(l, "loading", (ar ? "تنزيل " : "Downloading ") + tag + " " + pct + "%"); }
                        }
                    }
                    s.fsync(out);
                }
                // GitHub publishes each file's fingerprint; a download that does not match it is thrown away
                if (digest.startsWith("sha256:")) {
                    StringBuilder hex = new StringBuilder();
                    for (byte x : sum.digest()) hex.append(String.format("%02x", x));
                    if (!digest.substring(7).equalsIgnoreCase(hex.toString())) {
                        s.abandon();
                        post(l, "error", ar ? "الملف الذي نزل غير سليم. أعد المحاولة" : "The download is damaged. Try again");
                        return;
                    }
                }
                post(l, "installing", ar ? "جارٍ التثبيت…" : "Installing…");
                watching = l;
                watchingAr = ar;
                Intent cb = new Intent(c, InstallResult.class);
                PendingIntent pend = PendingIntent.getBroadcast(c, id, cb, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
                s.commit(pend.getIntentSender());
                s.close();
            } catch (Exception e) {
                if (open != null) try { open.abandon(); } catch (RuntimeException ignored) { }   // half a download is not kept
                post(l, "error", ar ? "تعذّر التحديث، تأكد من الاتصال بالإنترنت" : "Update failed, check the internet");
            }
        }, "sidra-update").start();
    }

    private static HttpURLConnection open(String u) throws Exception {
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

    private static void post(Listener l, String st, String tx) { MAIN.post(() -> l.on(st, tx)); }

    /** the system asks for the person's OK on the install; this passes that request on to the screen */
    public static class InstallResult extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent go = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (go != null) c.startActivity(go.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            }
            Listener l = watching;
            watching = null;
            if (l == null || status == PackageInstaller.STATUS_SUCCESS) return;
            percent = -1;
            boolean ar = watchingAr;
            post(l, "error", status == PackageInstaller.STATUS_FAILURE_ABORTED ? (ar ? "لم يُثبَّت التحديث" : "The update was not installed")
                    : status == PackageInstaller.STATUS_FAILURE_STORAGE ? (ar ? "لا توجد مساحة كافية للتحديث" : "Not enough space for the update")
                    : ar ? "رفض النظام تثبيت التحديث. جرّب تثبيته من صفحة الإصدارات" : "The system refused the update. Try installing it from the releases page");
        }
    }
}
