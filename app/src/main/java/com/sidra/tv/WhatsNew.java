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
                "إعدادات أوضح: قسم «المشاهد والخلفيات» وقسم «الأصوات» كل واحد لوحده",
                "زرار ترس لكل خانة خلفيات، وزرار سماعة لاختيار الصوت أو الإذاعة أو القارئ",
                "خط سِدرة برو ١٫١ بوصلات حروف أدق"
        } : new String[] {
                "Clearer settings: Scenes and backgrounds, and Sounds, each in its own section",
                "A gear on the background tabs, and a speaker to choose the sound, station or reciter",
                "Sidra Pro 1.1, with better letter joins"
        };
    }
}
