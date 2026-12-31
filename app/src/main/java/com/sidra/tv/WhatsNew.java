package com.sidra.tv;

import android.content.Context;
import android.content.pm.PackageInfo;

/** What the person is told once, the first time the home opens after an update. Rewrite the lines with every release, in Modern Standard Arabic; the build fails until FOR names the new version. */
final class WhatsNew {
    private WhatsNew() { }

    /** the version these lines were written for; app/build.gradle compares it with VERSION */
    static final String FOR = "0.26.0";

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
                "المصحف مع القارئ: ينزل النص مع التلاوة، والآية التي تُتلى مظلّلة.",
                "تجد النزول التلقائي في فهرس المصحف، ثم اختر: استماع.",
                "ومن تطبيق الهاتف: التشغيل والسرعة وحجم الخط."
        } : new String[] {
                "The Mushaf follows the reciter: the text moves with the recitation and the ayah heard is lit.",
                "Automatic scrolling is now in the Mushaf's index. Then choose Listen.",
                "From the phone app: start, speed and letter size."
        };
    }
}
