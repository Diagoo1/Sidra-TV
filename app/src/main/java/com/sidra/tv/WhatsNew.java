package com.sidra.tv;

import android.content.Context;
import android.content.pm.PackageInfo;

/** What the person is told once, the first time the home opens after an update. Rewrite the lines with every release, in Modern Standard Arabic; the build fails until FOR names the new version. */
final class WhatsNew {
    private WhatsNew() { }

    /** the version these lines were written for; app/build.gradle compares it with VERSION */
    static final String FOR = "0.21.0";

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
                "سِدرة الآن شاشة توقف التلفزيون نفسه: تظهر في كل التطبيقات إذا تُرك التلفزيون، ولا تحتاج إلى تسهيلات الوصول.",
                "ما دام الفيديو يعمل فلن تظهر، مهما طال.",
                "للتفعيل: إعدادات «شاشة التوقف»، ثم «شاشة توقف التلفزيون». تحتاج إلى «إعداد تلفزيوني» مرة واحدة."
        } : new String[] {
                "Sidra can now be the TV's own screen saver: it comes in every app once the TV is left, and needs no Accessibility.",
                "While a video is playing it never comes, however long it runs.",
                "To switch it on: Screen Saver settings, then The TV's screen saver. It needs TV setup once."
        };
    }
}
