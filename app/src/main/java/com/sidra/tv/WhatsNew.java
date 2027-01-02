package com.sidra.tv;

import android.content.Context;
import android.content.pm.PackageInfo;

/** What the person is told once, the first time the home opens after an update. Rewrite the lines with every release, in Modern Standard Arabic; the build fails until FOR names the new version. */
final class WhatsNew {
    private WhatsNew() { }

    /** the version these lines were written for; app/build.gradle compares it with VERSION */
    static final String FOR = "0.27.2";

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
                "الرقابة الأبوية: اجعل «إعدادات سِدرة» مفتوحة ليُطلب الرمز للتطبيقات المقفلة وحدها.",
                "إصلاح أرقام الآيات: كانت تظهر معكوسة أو في دائرتين على Android 11 وما قبله.",
                "إحصائيات القراءة: كم آية قرأت وكم استمعت، في اليوم والأسبوع والشهر."
        } : new String[] {
                "Parental Control: set “Sidra's settings” to Free and only the locked apps ask for the PIN.",
                "Ayah numbers fixed: on Android 11 and older they came out reversed or in two circles.",
                "Reading statistics: the ayat you read and heard in the day, the week and the month."
        };
    }
}
