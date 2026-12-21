package com.sidra.tv;

import android.content.Context;
import android.content.pm.PackageInfo;

/** What the person is told once, the first time the home opens after an update. Rewrite the lines with every release, in Modern Standard Arabic; the build fails until FOR names the new version. */
final class WhatsNew {
    private WhatsNew() { }

    /** the version these lines were written for; app/build.gradle compares it with VERSION */
    static final String FOR = "0.17.8";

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
                "أصبح الانتقال بين الشاشة الرئيسية والتطبيقات أسرع وأكثر سلاسة.",
                "تعود إلى الموضع نفسه بعد الرجوع من أي تطبيق، وتبقى التنبيهات والمواعيد قائمة بعد تشغيل يوتيوب.",
                "كارت الصلاة العائم بتصميم جديد يعرض الوقت الحالي، والمتبقي، وموعدي الأذان والإقامة.",
                "محرر الكروت يبدأ من أماكنها الحالية، وعولج اهتزاز كارت المصحف واختفاء ساعة المشاهد.",
                "تنظيف التلفزيون أصبح أكثر أمانًا، ويحتفظ بسجل التراجع.",
                "يُعرض العدّ التنازلي للصلاة بالدقائق، تخفيفًا على التلفزيون."
        } : new String[] {
                "Moving between the home and the apps is faster and smoother.",
                "You return to the same place after any app, and reminders survive opening YouTube.",
                "A new floating prayer card: the time now, what is left, and the adhan and iqama times.",
                "The card editor starts from where the cards are; the Mushaf card no longer shakes and the scene clock stays.",
                "TV cleanup is safer and keeps its record for undo.",
                "The prayer countdown shows minutes, which is lighter on the TV."
        };
    }
}
