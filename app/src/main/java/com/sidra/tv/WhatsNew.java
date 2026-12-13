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
                "مازج الأصوات في عمودين: تشكيلات جاهزة وأصوات، والمختارة عليها علامة",
                "البحث في الإعدادات صار أيقونة أعلى الصفحة",
                "الكتابة في نافذة سِدرة ولوحة مفاتيحها، لا نافذة أندرويد"
        } : new String[] {
                "The sound mixer in two columns: ready mixes and sounds, with the playing one ticked",
                "Search in Settings is now a button at the top",
                "Typing happens in Sidra's own window and keyboard, not Android's"
        };
    }
}
