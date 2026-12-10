package com.sidra.tv;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.view.View;

import java.util.Locale;

/** The app's language (Arabic or English, its own choice, not the TV's) and the digits and direction that go with it. */
final class L {
    private L() { }

    static String lang(Context c) {
        return c.getSharedPreferences("sidra", Context.MODE_PRIVATE).getString("lang", "ar");
    }

    static boolean ar(Context c) { return "ar".equals(lang(c)); }

    static void setLang(Context c, String lang) {
        c.getSharedPreferences("sidra", Context.MODE_PRIVATE).edit().putString("lang", lang).apply();
    }

    /** the context whose resources are in the chosen language */
    static Context wrap(Context base) {
        Locale loc = new Locale(lang(base));
        Locale.setDefault(loc);
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        cfg.setLocale(loc);
        cfg.setLayoutDirection(loc);
        return new ContextWrapper(base.createConfigurationContext(cfg));
    }

    static int dir(Context c) { return ar(c) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR; }

    /** the person may keep the Arabic interface and still read 123 */
    static boolean western(Context c) { return "en".equals(Prefs.get(c, "digits", "")); }

    /** 0-9 as ٠-٩ in Arabic; as 123 in English, or when the person chose those */
    static String digits(Context c, String s) {
        boolean arabic = ar(c) && !western(c);
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (arabic) b.append(ch >= '0' && ch <= '9' ? (char) ('٠' + (ch - '0')) : ch);
            else b.append(ch >= '٠' && ch <= '٩' ? (char) ('0' + (ch - '٠')) : ch == '٪' ? '%' : ch == '٫' ? '.' : ch);
        }
        return b.toString();
    }
}
