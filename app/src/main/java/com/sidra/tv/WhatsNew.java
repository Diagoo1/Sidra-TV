package com.sidra.tv;

import android.content.Context;
import android.content.pm.PackageInfo;

/** What the person is told once, the first time the home opens after an update. Rewrite the lines with every release, in Modern Standard Arabic; the build fails until FOR names the new version. */
final class WhatsNew {
    private WhatsNew() { }

    /** the version these lines were written for; app/build.gradle compares it with VERSION */
    static final String FOR = "0.21.2";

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
                "النسخة الاحتياطية تُحفظ الآن في مجلد «التنزيلات»، وتبقى بعد حذف سِدرة.",
                "أصبح فيها أيضًا: صورة الترحيب، والفيديو الخاص بك، وتطبيقات الضيوف، وسجل المسابقة.",
                "إعادة ضبط المصنع تمسحها، فاحتفظ بنسخة على الهاتف أيضًا."
        } : new String[] {
                "The backup is now kept in the Downloads folder, and stays there after Sidra is removed.",
                "It also holds the welcome picture, your own video, the guests' apps and the quiz's record.",
                "A factory reset erases it, so keep a copy on the phone too."
        };
    }
}
