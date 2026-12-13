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
                "المجلس: ٣٤ قصة من القرآن برسوماتها، ودروس قصيرة، ومسابقة لأهل البيت",
                "ختمة البيت: الأجزاء موزعة على أهل البيت",
                "من الهاتف: أرسل رابطًا أو رسالة، أو أكمل المصحف عليه",
                "روتين يومي، ووضع الضيف، ومازج أصوات، ووضع العيد",
                "الإعدادات في أقسام أوضح، مع المساعدة والتشخيص"
        } : new String[] {
                "The family session: 34 Quran stories with drawings, short lessons and a quiz",
                "Household khatma: the juz shared among the family",
                "From your phone: send a link or a message, or continue the Mushaf there",
                "Daily routines, guest mode, a sound mixer and Eid modes",
                "Settings in clearer sections, with help and diagnostics"
        };
    }
}
