package com.sidra.tv;

import android.content.Context;
import android.content.pm.PackageInfo;

/** What the person is told once, the first time the home opens after an update. Rewrite the lines with every release, in Modern Standard Arabic; the build fails until FOR names the new version. */
final class WhatsNew {
    private WhatsNew() { }

    /** the version these lines were written for; app/build.gradle compares it with VERSION */
    static final String FOR = "0.23.3";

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
                "إظهار وإخفاء: أخفِ الساعة أو التاريخ أو الكروت من الرئيسية أو من شاشة التوقف.",
                "تحكّم في ما يظهر من الإعدادات، المظهر، إظهار وإخفاء.",
                "صفحة جديدة: الداعمون، في الإعدادات، عن سِدرة."
        } : new String[] {
                "Show or hide: take the clock, the date or the cards off the home or the screen saver.",
                "Choose what is shown in Settings, Appearance, Show or hide.",
                "A new page: Supporters, in Settings, About."
        };
    }
}
