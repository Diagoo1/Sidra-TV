package com.sidra.tv;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;

/**
 * The build people take from GitHub: downloads the new APK and hands it to the system installer.
 * It is an update of the same app signed with the same key, so it replaces it in place and keeps everything the person set.
 */
final class Installer {
    static final boolean BUILT_IN = true;

    /** who is watching the install that is under way: the system answers later, through InstallResult */
    private static volatile Updater.Listener watching;
    private static volatile boolean watchingAr;

    private Installer() { }

    static String where(boolean ar) { return ar ? "يبحث عن إصدار جديد، وإن وجده ينزّله ويثبّته فوق الحالي دون مسح إعداداتك" : "Looks for a new version, downloads it and installs it over this one; your settings stay"; }

    static boolean allowed(Context c) { return Build.VERSION.SDK_INT < 26 || c.getPackageManager().canRequestPackageInstalls(); }

    /** runs on Updater's own thread; what it throws is shown there as a failed update */
    static void start(Context c, boolean ar, String tag, JSONObject rel, Updater.Listener l) throws Exception {
        PackageInstaller.Session open = null;
        try {
            String url = null, digest = "";
            JSONArray assets = rel.optJSONArray("assets");
            if (assets != null) for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.getJSONObject(i);
                if (a.optString("name").endsWith(".apk")) { url = a.optString("browser_download_url"); digest = a.optString("digest", ""); break; }
            }
            if (url == null) { Updater.post(l, "error", ar ? "لا يوجد ملف تثبيت في الإصدار" : "The release has no APK"); return; }
            if (!allowed(c)) {
                Updater.post(l, "error", ar ? "اسمح لسِدرة بتثبيت التحديثات ثم أعد المحاولة" : "Allow Sidra to install updates, then try again");
                c.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            }
            Updater.post(l, "loading", ar ? "تنزيل " + tag + "…" : "Downloading " + tag + "…");
            HttpURLConnection h = Updater.open(url);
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
                        if (pct != lastPct) { lastPct = pct; Updater.percent = pct; Updater.post(l, "loading", (ar ? "تنزيل " : "Downloading ") + tag + " " + pct + "%"); }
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
                    Updater.post(l, "error", ar ? "الملف الذي نزل غير سليم. أعد المحاولة" : "The download is damaged. Try again");
                    return;
                }
            }
            Updater.post(l, "installing", ar ? "جارٍ التثبيت…" : "Installing…");
            watching = l;
            watchingAr = ar;
            Intent cb = new Intent(c, InstallResult.class);
            PendingIntent pend = PendingIntent.getBroadcast(c, id, cb, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
            s.commit(pend.getIntentSender());
            s.close();
        } catch (Exception e) {
            if (open != null) try { open.abandon(); } catch (RuntimeException ignored) { }   // half a download is not kept
            throw e;
        }
    }

    // ---- an app sent from a paired phone: the system itself names it on the screen and asks before installing

    private static final java.util.concurrent.atomic.AtomicBoolean taking = new java.util.concurrent.atomic.AtomicBoolean();
    private static volatile int sentId = -1;
    /** "" once it is installed, "wait" while the question is on the screen, otherwise why it was not installed */
    private static volatile String sentState = "none";

    static String sentState() { return sentState; }

    /** null when an app of this size can be taken now, otherwise why not */
    static String refuse(Context c, long size) {
        if (size <= 0) return "notapk";
        if (c.getFilesDir().getUsableSpace() < size + (100L << 20)) return "space";
        if (allowed(c)) return null;
        try { c.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (RuntimeException noSuchPage) { return "refused"; }
        return "allow";
    }

    static String take(Context c, InputStream in, long size) {
        String no = refuse(c, size);
        if (no != null) return no;
        if (!taking.compareAndSet(false, true)) return "busy";
        PackageInstaller.Session s = null;
        try {
            PackageInstaller pi = c.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            sp.setSize(size);
            int id = pi.createSession(sp);
            s = pi.openSession(id);
            try (OutputStream out = s.openWrite("app.apk", 0, size)) {
                byte[] buf = new byte[64 * 1024];
                long left = size;
                for (int n; left > 0; left -= n) {
                    if ((n = in.read(buf, 0, (int) Math.min(buf.length, left))) <= 0) throw new java.io.IOException("cut");
                    out.write(buf, 0, n);
                }
                s.fsync(out);
            }
            sentId = id;
            sentState = "wait";
            s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, InstallResult.class).putExtra("sent", true), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE).getIntentSender());
            s.close();
            return null;
        } catch (java.io.IOException | RuntimeException e) {
            if (s != null) try { s.abandon(); } catch (RuntimeException ignored) { }   // half an app is not kept
            return "cut";
        } finally {
            taking.set(false);
        }
    }

    private static String why(int status, String said) {
        if (status == PackageInstaller.STATUS_SUCCESS) return "";
        if (said != null && said.contains("SPLIT")) return "split";
        if (said != null && said.contains("DOWNGRADE")) return "conflict";
        switch (status) {
            case PackageInstaller.STATUS_FAILURE_ABORTED: return "declined";
            case PackageInstaller.STATUS_FAILURE_STORAGE: return "space";
            case PackageInstaller.STATUS_FAILURE_INVALID: return "notapk";
            case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE: return "incompatible";
            case PackageInstaller.STATUS_FAILURE_CONFLICT: return "conflict";
            default: return "refused";
        }
    }

    /** the system asks for the person's OK on the install; this passes that request on to the screen */
    public static class InstallResult extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent go = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (go != null) c.startActivity(go.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            }
            if (i.getBooleanExtra("sent", false)) {
                if (i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) == sentId) sentState = why(status, i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
                return;
            }
            Updater.Listener l = watching;
            watching = null;
            if (l == null || status == PackageInstaller.STATUS_SUCCESS) return;
            Updater.percent = -1;
            boolean ar = watchingAr;
            Updater.post(l, "error", status == PackageInstaller.STATUS_FAILURE_ABORTED ? (ar ? "لم يُثبَّت التحديث" : "The update was not installed")
                    : status == PackageInstaller.STATUS_FAILURE_STORAGE ? (ar ? "لا توجد مساحة كافية للتحديث" : "Not enough space for the update")
                    : ar ? "رفض النظام تثبيت التحديث. جرّب تثبيته من صفحة الإصدارات" : "The system refused the update. Try installing it from the releases page");
        }
    }
}
