package com.sidra.tv;

import android.content.Context;
import android.content.pm.PackageInfo;

/** What the person is told once, the first time the home opens after an update. Rewrite the lines with every release, in Modern Standard Arabic; the build fails until FOR names the new version. */
final class WhatsNew {
    private WhatsNew() { }

    /** the version these lines were written for; app/build.gradle compares it with VERSION */
    static final String FOR = "0.17.11";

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
                "أصبح الهاتف يوضّح سبب تعذّر أي أمر: تطبيق غير مثبّت، أو إذن ناقص، أو قفل الضيوف.",
                "تعديل الكروت العائمة من الهاتف لم يعد يمحو ما غيّرته من التلفزيون.",
                "تُحدَّث الشاشة الرئيسية فور تغيير الإعدادات من الهاتف، ويعود اتصال الهاتف تلقائيًا إذا توقف.",
                "أُصلح تداخل مركز التحكم وقصّ الشريط السفلي على الشاشات الأعرض من 16:9.",
                "أُصلح اختلال ترتيب أرقام الساعة أحيانًا عند تغيّر الدقيقة."
        } : new String[] {
                "The phone now says why a command could not run: app not installed, missing permission, or guest lock.",
                "Changing floating cards from the phone no longer wipes what you changed on the TV.",
                "The home screen updates as soon as the phone changes a setting, and the phone link restarts by itself if it stops.",
                "Fixed the control centre overlapping and the bottom bar being cut on screens wider than 16:9.",
                "Fixed the clock digits sometimes swapping places when the minute changed."
        };
    }
}
