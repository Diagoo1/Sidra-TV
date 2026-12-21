package com.sidra.tv;

import android.content.Context;
import android.content.pm.PackageInfo;

/** What the person is told once, the first time the home opens after an update. Rewrite the lines with every release, in Modern Standard Arabic; the build fails until FOR names the new version. */
final class WhatsNew {
    private WhatsNew() { }

    /** the version these lines were written for; app/build.gradle compares it with VERSION */
    static final String FOR = "0.17.9";

    /** true once per version, and never on a first install */
    static boolean due(Context c) {
        String seen = Prefs.get(c, "seen_version", "");
        if (seen.equals(BuildConfig.VERSION_NAME)) return false;
        if (!seen.isEmpty()) return true;
        try {
            PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            if (p.lastUpdateTime - p.firstInstallTime > 60_000) return true;   // updated from a version that did not keep count
        } catch (Exception ignored) { }
        seen(c);
        return false;
    }

    static void seen(Context c) { Prefs.put(c, "seen_version", BuildConfig.VERSION_NAME); }

    static String[] lines(boolean ar) {
        return ar ? new String[] {
                "أصبح بإمكانك ضبط معظم إعدادات التلفزيون من تطبيق سِدرة على الهاتف: التطبيقات، والوضع الليلي، والملفات الشخصية، والروتين، ومركز التحكم وغيرها.",
                "تظهر في الهاتف قائمة أصوات الخلطة كاملةً.",
                "عولج توقّف مفاجئ كان يقع أحيانًا عند إعادة بناء الشاشة الرئيسية.",
                "لم يعد الهاتف يُظهر نجاح حفظ النسخة الاحتياطية إذا كان إذن النسخ مغلقًا.",
                "شاشة الرمز السري بتصميم زجاجي جديد.",
                "يظهر اسم شبكة الواي فاي في مركز التحكم بعد السماح بإذن الموقع."
        } : new String[] {
                "Most TV settings can now be changed from the Sidra phone app: apps, night mode, profiles, routines, the control centre and more.",
                "The phone now lists every sound of the mix.",
                "Fixed a sudden stop that could happen while the home screen was being rebuilt.",
                "The phone no longer reports a saved backup when backup permission is closed.",
                "A new glass PIN screen.",
                "The control centre shows the Wi-Fi name once location access is allowed."
        };
    }
}
