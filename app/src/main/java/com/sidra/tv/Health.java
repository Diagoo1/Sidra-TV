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

        ResolveInfo home = c.getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
        if (home == null || !c.getPackageName().equals(home.activityInfo.packageName))
            found.add(new Finding("home", ar ? "زر الهوم لا يفتح سِدرة" : "Home does not open Sidra",
                    ar ? "سِدرة ليست الشاشة الرئيسية الافتراضية" : "Sidra is not the default home",
                    ar ? "افتح الإعداد" : "Open the setting", new Intent(Settings.ACTION_HOME_SETTINGS), null));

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

        final List<File> half = new ArrayList<>();
        leftovers(c.getFilesDir(), half, 0);
        if (!half.isEmpty())
            found.add(new Finding("partial", ar ? "تنزيلات لم تكتمل" : "Unfinished downloads",
                    L.digits(c, (ar ? "ملفات ناقصة: " : "Incomplete files: ") + half.size()),
                    ar ? "امسح الناقص" : "Remove them", null, () -> { for (File f : half) f.delete(); }));
        return found;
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
