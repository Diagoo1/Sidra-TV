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
                "ساعة عقارب للشاشة الرئيسية، وحجمها على مزاجك",
                "شاشة التوقف: كبّر ساعة العقارب وتقف الآية بجانبها",
                "نافذة «ما الجديد» بعد كل تحديث",
                "حجم الخط بشريط تحركه بالريموت",
                "التطبيق الممسوح يختفي فوراً، والترحيب يظهر أولاً"
        } : new String[] {
                "An analog clock for the home screen, at the size you like",
                "Screen saver: enlarge the dial and the verse moves beside it",
                "This “What is new” window after each update",
                "Text size on a bar you move with the remote",
                "Removed apps disappear at once, and the welcome comes first"
        };
    }
}
