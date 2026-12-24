package com.sidra.tv;

import android.content.Context;
import android.content.pm.PackageInfo;

/** What the person is told once, the first time the home opens after an update. Rewrite the lines with every release, in Modern Standard Arabic; the build fails until FOR names the new version. */
final class WhatsNew {
    private WhatsNew() { }

    /** the version these lines were written for; app/build.gradle compares it with VERSION */
    static final String FOR = "0.20.0";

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
                "شاشة التوقف تظهر وحدها عند ترك الشاشة الرئيسية بلا لمس، ولم تعد تظهر فوق تطبيق مفتوح.",
                "وقت ثابت للجمعة: إذا كان مسجدك يصليها في ساعة ثابتة، فعّله من «تعديل المواقيت».",
                "للجمعة وقت للشتاء ووقت للصيف، ويتبدّلان وحدهما مع التوقيت الصيفي لمدينتك."
        } : new String[] {
                "The screen saver still starts by itself when the home screen is left idle, and no longer appears over an open app.",
                "A fixed Jumu'ah time: if your mosque keeps one hour for it, turn it on under Adjust the times.",
                "It has a winter and a summer hour, and follows your city's clock change by itself."
        };
    }
}
