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
                "أجواء حية: صور ولون وإضاءة تتغير مع الفجر والنهار والغروب والليل والجمعة ورمضان والعيد",
                "قواعد جاهزة: ليل أهدأ، ونوم هادئ، ويوم الجمعة، وأذكار الصباح والمساء",
                "رسائل البيت من الهاتف: فورية أو مجدولة، وتنتظر لو كان عندك ضيوف"
        } : new String[] {
                "Atmosphere: pictures, tint and lighting that follow dawn, day, sunset, night, Friday, Ramadan and Eid",
                "Ready rules: easier nights, calm sleep, Friday, morning and evening adhkar",
                "House messages from your phone: now or later, and they wait while you have guests"
        };
    }
}
