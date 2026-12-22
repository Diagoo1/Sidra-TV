package com.sidra.tv;

import android.content.Context;
import android.content.pm.PackageInfo;

/** What the person is told once, the first time the home opens after an update. Rewrite the lines with every release, in Modern Standard Arabic; the build fails until FOR names the new version. */
final class WhatsNew {
    private WhatsNew() { }

    /** the version these lines were written for; app/build.gradle compares it with VERSION */
    static final String FOR = "0.17.10";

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
                "عند إرسال عدة تعديلات من الهاتف يُطبَّق السليم منها، ويُخبرك بما تعذّر، بدل رفضها كلها.",
                "لم تعد قيمة لم تغيّرها تمنع حفظ بقية التعديلات.",
                "يمكن تغيير حجم أيقونات التطبيقات من الهاتف كما يُغيَّر بالريموت."
        } : new String[] {
                "When the phone sends several changes, the valid ones are applied and you are told what could not be, instead of all being refused.",
                "A setting you did not change no longer blocks saving the others.",
                "The app tile size can be changed from the phone just as with the remote."
        };
    }
}
