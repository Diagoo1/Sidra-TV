package com.sidra.tv;

import android.content.Context;
import android.content.pm.PackageInfo;

/** What the person is told once, the first time the home opens after an update. Rewrite the lines with every release, in Modern Standard Arabic; the build fails until FOR names the new version. */
final class WhatsNew {
    private WhatsNew() { }

    /** the version these lines were written for; app/build.gradle compares it with VERSION */
    static final String FOR = "0.19.0";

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
                "زوايا مخصصة: حدّد زاوية الفجر والعشاء بنفسك من إعدادات الصلاة، ثم «طريقة الحساب».",
                "كارت الصلاة العائم يعرض مواقيت الشاشة الرئيسية نفسها، بما فيها تعديلاتك.",
                "إطار العنصر المحدد منحني على كل الأجهزة، بلا مربع خلفه."
        } : new String[] {
                "Custom angles: set the Fajr and Isha angles yourself, in the prayer settings under Method.",
                "The floating prayer card shows the same times as the home screen, your adjustments included.",
                "The selected item keeps its rounded frame on every device, with no square behind it."
        };
    }
}
