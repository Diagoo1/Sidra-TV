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
                "مشاهد العمق: الساعة الزجاجية خلف الجبل، تُحمَّل من مكتبة سِدرة عند اختيارها",
                "ضبط حجم الساعة وموضعها لكل من الرئيسية وشاشة التوقف على حدة",
                "صف كروت مدمج في الرئيسية: من صفر إلى ثلاثة كروت دون المساس بمنطقة الساعة",
                "خط SIDRA-MIX في كل التطبيق",
                "صوت تنبيه للرسائل والروابط القادمة من الموبايل",
                "صورة من صورك على بطاقة أي تطبيق"
        } : new String[] {
                "Depth scenes: a glass clock behind the mountain, downloaded from the SIDRA library when you pick one",
                "Clock size and position, set apart for Home and the Screensaver",
                "A compact row of cards on Home: from none to three, never over the clock",
                "The SIDRA-MIX font throughout the app",
                "A short sound for messages and links that arrive from a phone",
                "A picture of your own on any app's card"
        };
    }
}
