package com.sidra.tv;

import android.content.Context;
import android.content.pm.PackageInfo;

/** What the person is told once, the first time the home opens after an update. Rewrite the lines with every release, in Modern Standard Arabic; the build fails until FOR names the new version. */
final class WhatsNew {
    private WhatsNew() { }

    /** the version these lines were written for; app/build.gradle compares it with VERSION */
    static final String FOR = "0.21.1";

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
                "ساعة المشاهد بترتيب جديد: تقف خلف الجبل بوضوح، بمسافات متساوية وحركة أهدأ عند تغيّر الدقيقة.",
                "أسماء التطبيقات: اختر من الإعدادات أن تكون داخل الكارت أو تحته.",
                "إصلاحات في ظهور الجبل وفي التنقل بين الصفحة الرئيسية والتطبيقات."
        } : new String[] {
                "The clock of the depth scenes is laid out anew: plainly behind the mountain, evenly spaced, and calmer when the minute turns.",
                "App names: choose in Settings whether they are inside the card or under it.",
                "Fixes to how the mountain appears and to moving between the home and the apps."
        };
    }
}
