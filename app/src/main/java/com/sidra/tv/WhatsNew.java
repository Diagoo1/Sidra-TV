package com.sidra.tv;

import android.content.Context;
import android.content.pm.PackageInfo;

/** What the person is told once, the first time the home opens after an update. Rewrite the lines with every release, in Modern Standard Arabic; the build fails until FOR names the new version. */
final class WhatsNew {
    private WhatsNew() { }

    /** the version these lines were written for; app/build.gradle compares it with VERSION */
    static final String FOR = "0.20.2";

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
                "إصلاح: على بعض التلفزيونات كانت شاشة التوقف لا تظهر داخل التطبيقات، لأن التلفزيون يغلق سِدرة عند فتح تطبيق.",
                "شاشة التوقف تظهر داخل التطبيقات أيضًا، مثل YouTube، بعد توقف الفيديو وترك الريموت المدة التي تختارها.",
                "ما دام الفيديو أو الصوت يعمل فلن تظهر، مهما طال.",
                "تجدها في إعدادات «شاشة التوقف»: «تبدأ بعد» و«وأنت داخل تطبيق»."
        } : new String[] {
                "Fixed: on some TVs the screen saver did not come inside apps, because the TV closes Sidra when an app opens.",
                "The screen saver now comes inside apps too, such as YouTube, once the video has stopped and the remote is left for the time you chose.",
                "While a video or sound is playing it never comes, however long it runs.",
                "It is in the Screen Saver settings: Starts after, and Inside other apps."
        };
    }
}
