package com.sidra.tv;

import android.content.Context;
import android.content.pm.PackageInfo;

/** What the person is told once, the first time the home opens after an update. Rewrite the lines with every release. */
final class WhatsNew {
    private WhatsNew() { }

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
                "وضع المزيج يبدّل مشاهد العمق على الرئيسية وشاشة التوقف",
                "اختار مدة تبديل المشاهد من دقيقة إلى ١٥ دقيقة",
                "حركة الساعة الرقمية بتتطبق على الأرقام أو علامة الفترة اللي اتغيّرت"
        } : new String[] {
                "Mix rotates depth scenes on Home and the Screensaver",
                "Choose a scene interval from 1 to 15 minutes",
                "The digital clock animates only the digits or period markers that change"
        };
    }
}
