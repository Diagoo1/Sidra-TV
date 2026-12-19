package com.sidra.tv;

import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * «صلّحها»: what is checked and how each thing is put right. It looks only when asked, reads only what the system says, and
 * what it cannot read it does not call healthy. A finding is repaired when the same check, run again, no longer finds it.
 */
final class Health {
    private Health() { }

    static final class Finding {
        final String id, title, why, action;
        final Intent open;          // the system page that puts it right, or null
        final Runnable fix;         // or what Sidra does itself
        Finding(String id, String title, String why, String action, Intent open, Runnable fix) {
            this.id = id; this.title = title; this.why = why; this.action = action; this.open = open; this.fix = fix;
        }
    }

    private static final long LITTLE = 300L * 1024 * 1024, STALE = 60 * 60_000L;

    static List<Finding> check(Context c) {
        boolean ar = L.ar(c);
        List<Finding> found = new ArrayList<>();
        Uri me = Uri.parse("package:" + c.getPackageName());
        boolean notices = PrayerAlarm.enabled(c) || DhikrAlarm.enabled(c);

        boolean resolvedSidra = HomeActivator.resolveIsSidra(c);
        List<String> competing = HomeActivator.competingEnabledLaunchers(c);
        String verified = Prefs.get(c, HomeActivator.PREF_VERIFIED, "");
        String lastDetail = Prefs.get(c, HomeActivator.PREF_LAST_DETAIL, "");
        if (!resolvedSidra || "0".equals(verified) || (!competing.isEmpty() && !"1".equals(verified))) {
            String why;
            if (!resolvedSidra) {
                why = ar ? "سِدرة ليست الشاشة الرئيسية الافتراضية حاليًا" : "Sidra is not the default home screen";
            } else if ("0".equals(verified)) {
                why = ar
                    ? ("فشل آخر اختبار لزر الهوم" + (lastDetail.isEmpty() ? "" : ": " + lastDetail))
                    : ("Last Home key test failed" + (lastDetail.isEmpty() ? "" : ": " + lastDetail));
            } else {
                why = ar
                    ? ("إعدادات أندرويد تعرض سِدرة، لكن يوجد لانشر منافس ما زال مفعّلًا: " + android.text.TextUtils.join("، ", competing))
                    : ("Android shows Sidra as default, but competing launcher(s) remain enabled: " + android.text.TextUtils.join(", ", competing));
            }
            found.add(new Finding("home",
                ar ? "زر الهوم قد لا يفتح سِدرة" : "Home may not open Sidra",
                why,
                ar ? "صلّحها الآن" : "Repair now",
                null,
                () -> c.startActivity(new Intent(c, SetupActivity.class).putExtra(SetupActivity.EXTRA_REPAIR_HOME, true))));
        }

        if (notices && !Settings.canDrawOverlays(c))
            found.add(new Finding("overlay", ar ? "تنبيهات الصلاة والأذكار لن تظهر فوق التطبيقات" : "Prayer and dhikr notices cannot show over apps",
                    ar ? "صلاحية «الظهور فوق التطبيقات» غير ممنوحة" : "Display over apps is not allowed",
                    ar ? "امنح الصلاحية" : "Allow it", new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, me), null));

        if (notices && Build.VERSION.SDK_INT >= 31 && !((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).canScheduleExactAlarms())
            found.add(new Finding("alarms", ar ? "الأذان قد يتأخر عن وقته" : "The adhan may ring late",
                    ar ? "المنبهات الدقيقة غير مسموحة" : "Exact alarms are not allowed",
                    ar ? "افتح الإعداد" : "Open the setting", new Intent("android.settings.REQUEST_SCHEDULE_EXACT_ALARM", me), null));

        if (Build.VERSION.SDK_INT >= 26 && !c.getPackageManager().canRequestPackageInstalls())
            found.add(new Finding("install", ar ? "التحديث لن يتثبت من داخل سِدرة" : "Updates cannot install from inside Sidra",
                    ar ? "تثبيت التطبيقات غير مسموح لسِدرة" : "Sidra may not install apps",
                    ar ? "امنح الصلاحية" : "Allow it", new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, me), null));

        if (Prefs.get(c, "phone", "0").equals("1") && !PhoneService.running)
            found.add(new Finding("phone", ar ? "التحكم من الموبايل متوقف" : "The phone remote has stopped",
                    ar ? "مفعّل في الإعدادات لكن خدمته لا تعمل" : "It is on in the settings but its service is not running",
                    ar ? "شغّله" : "Start it", null, () -> PhoneService.start(c)));

        android.net.NetworkInfo net = ((android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE)).getActiveNetworkInfo();
        if (net == null || !net.isConnected())
            found.add(new Finding("network", ar ? "لا يوجد اتصال بالإنترنت" : "No internet connection",
                    ar ? "التلاوة والطقس والتحديثات تحتاج الشبكة" : "Recitation, weather and updates need the network",
                    ar ? "إعدادات الشبكة" : "Network settings", new Intent(Settings.ACTION_WIFI_SETTINGS), null));

        if (c.getFilesDir().getUsableSpace() < LITTLE)
            found.add(new Finding("storage", ar ? "المساحة قربت تخلص" : "Storage is nearly full",
                    ar ? "الفاضي أقل من ٣٠٠ ميجا، والتنزيلات ممكن تفشل" : "Less than 300 MB free; downloads may fail",
                    ar ? "افتح التخزين" : "Open storage", new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS), null));

        android.media.AudioManager sound = (android.media.AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        if (notices && (sound.isStreamMute(android.media.AudioManager.STREAM_MUSIC) || sound.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) == 0))
            found.add(new Finding("muted", ar ? "صوت التلفزيون مكتوم" : "The TV is muted",
                    ar ? "الأذان والأذكار لن تُسمع" : "The adhan and dhikr will not be heard",
                    ar ? "ارفع الصوت" : "Turn it up", null, () -> sound.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_RAISE, android.media.AudioManager.FLAG_SHOW_UI)));

        final List<File> empty = new ArrayList<>();
        hollow(c.getFilesDir(), empty, 0);
        if (!empty.isEmpty())
            found.add(new Finding("empty", ar ? "ملفات منزّلة تالفة" : "Damaged downloads",
                    L.digits(c, (ar ? "ملفات فارغة، هتتنزل تاني وقت الحاجة: " : "Empty files, fetched again when needed: ") + empty.size()),
                    ar ? "امسحها" : "Remove them", null, () -> { for (File f : empty) f.delete(); }));

        if (Updater.waiting(c) != null)
            found.add(new Finding("update", ar ? "فيه إصدار أحدث من سِدرة" : "A newer Sidra is out", Updater.waiting(c).replace("v", ""),
                    ar ? "افتح التحديثات" : "Open updates", new Intent(c, SettingsActivity.class).putExtra("page", "updates"), null));

        final List<File> half = new ArrayList<>();
        leftovers(c.getFilesDir(), half, 0);
        if (!half.isEmpty())
            found.add(new Finding("partial", ar ? "تنزيلات لم تكتمل" : "Unfinished downloads",
                    L.digits(c, (ar ? "ملفات ناقصة: " : "Incomplete files: ") + half.size()),
                    ar ? "امسح الناقص" : "Remove them", null, () -> { for (File f : half) f.delete(); }));
        return found;
    }

    /** a sound or a picture with nothing in it: a download or a copy that broke */
    private static void hollow(File dir, List<File> into, int depth) {
        File[] all = dir.listFiles();
        if (all == null || depth > 4) return;
        for (File f : all) {
            if (f.isDirectory()) hollow(f, into, depth + 1);
            else if (f.length() == 0 && f.getName().matches("(?i).*\\.(mp3|m4a|ogg|jpg|jpeg|png|webp|mp4)")) into.add(f);
        }
    }

    /** the network says connected; do names resolve? asked off the main thread */
    static Finding names(Context c) {
        boolean ar = L.ar(c);
        try {
            java.net.InetAddress.getByName("github.com");
            return null;
        } catch (java.net.UnknownHostException e) {
            return new Finding("dns", ar ? "الشبكة متصلة لكن العناوين لا تُفتح" : "Connected, but addresses do not resolve",
                    ar ? "غالباً من إعداد DNS أو من الإنترنت نفسه" : "Probably the DNS setting or the line itself",
                    ar ? "إعدادات الشبكة" : "Network settings", new Intent(Settings.ACTION_WIFI_SETTINGS), null);
        }
    }

    private static boolean tidied;

    /** once a start, quietly: only Sidra's own unfinished downloads, which nothing can use */
    static void tidy(Context c) {
        if (tidied) return;
        tidied = true;
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            List<File> half = new ArrayList<>();
            leftovers(app.getFilesDir(), half, 0);
            int gone = 0;
            for (File f : half) if (f.delete()) gone++;
            if (gone > 0) Brain.note(app, "fix", "tidied", "partial=" + gone);
        }).start();
    }

    /** what a person would send when asking for help: the device, the findings, the latest decisions. Nothing personal */
    static File report(Context c) throws java.io.IOException {
        StringBuilder s = new StringBuilder("Sidra " + BuildConfig.VERSION_NAME + " · " + Build.MANUFACTURER + " " + Build.MODEL + " · Android " + Build.VERSION.RELEASE + "\n\n");
        List<Finding> found = check(c);
        for (Finding f : found) s.append("- ").append(f.id).append(": ").append(f.title).append('\n');
        if (found.isEmpty()) s.append("no findings\n");
        s.append('\n').append(Brain.journal(c)).append('\n');
        File dir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS);
        File to = new File(dir, "Sidra-report.txt");
        try (java.io.Writer w = new java.io.OutputStreamWriter(new java.io.FileOutputStream(to), "UTF-8")) {
            w.write(s.toString());
        } catch (java.io.IOException e) {   // no access to Downloads: keep it in Sidra's own folder
            to = new File(c.getExternalFilesDir(null), "Sidra-report.txt");
            try (java.io.Writer w = new java.io.OutputStreamWriter(new java.io.FileOutputStream(to), "UTF-8")) { w.write(s.toString()); }
        }
        return to;
    }

    /** half files left by a download that stopped: only ones nobody has written to for an hour */
    private static void leftovers(File dir, List<File> into, int depth) {
        File[] all = dir.listFiles();
        if (all == null || depth > 4) return;
        for (File f : all) {
            if (f.isDirectory()) leftovers(f, into, depth + 1);
            else if ((f.getName().endsWith(".part") || f.getName().matches(".*\\.part\\d+")) && System.currentTimeMillis() - f.lastModified() > STALE) into.add(f);
        }
    }
}
