package com.sidra.tv;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** What the person chose. Small, read on demand. */
final class Prefs {
    private Prefs() { }

    /** every piece of the home that can be shown or hidden: key, Arabic, English, default */
    static final Object[][] PARTS = {
        {"quick", "أزرار الإعدادات (أعلى اليسار)", "Settings button", true},
        {"greeting", "التحية", "Greeting", true},
        {"weather", "الطقس", "Weather", true},
        {"clock", "الساعة الكبيرة", "Big clock", true},
        {"date", "التاريخ", "Date", true},
        {"prayer", "بطاقة الصلاة", "Prayer card", true},
        {"verse", "بطاقة الآية", "Verse card", true},
        {"adhkar", "بطاقة الأذكار", "Adhkar card", true},
        {"device", "حالة الجهاز والتنظيف", "Device status and clean", true},
        {"banner", "شريط الإقامة", "Iqama banner", true},
        {"dock", "الدوك (التطبيقات المفضلة)", "Dock (favourite apps)", true},
    };

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("sidra", Context.MODE_PRIVATE); }

    static boolean on(Context c, String key) {
        boolean def = true;
        for (Object[] p : PARTS) if (p[0].equals(key)) def = (Boolean) p[3];
        return sp(c).getBoolean("show_" + key, def);
    }

    static void set(Context c, String key, boolean v) { sp(c).edit().putBoolean("show_" + key, v).apply(); }

    static List<String> favourites(Context c) {
        List<String> out = new ArrayList<>();
        for (String s : sp(c).getString("fav", "").split(",")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    static void setFavourites(Context c, List<String> pkgs) {
        sp(c).edit().putString("fav", android.text.TextUtils.join(",", pkgs)).apply();
    }

    static java.util.Set<String> hidden(Context c) {
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        for (String s : sp(c).getString("hidden", "").split(",")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    static void setHidden(Context c, java.util.Set<String> pkgs) {
        sp(c).edit().putString("hidden", android.text.TextUtils.join(",", pkgs)).apply();
    }

    /** a counter the settings bumps when something changed, so the home knows to rebuild */
    static int rev(Context c) { return sp(c).getInt("rev", 0); }
    static void bump(Context c) { sp(c).edit().putInt("rev", rev(c) + 1).apply(); }

    static String get(Context c, String k, String def) { return sp(c).getString(k, def); }
    static void put(Context c, String k, String v) { sp(c).edit().putString(k, v).apply(); }
}
