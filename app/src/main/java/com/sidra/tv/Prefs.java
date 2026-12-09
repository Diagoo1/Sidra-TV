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
        {"quick", "الملف الشخصي ومركز التحكم", "Profile and control centre", true},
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

    private static SharedPreferences meta(Context c) { return c.getSharedPreferences("sidra_meta", Context.MODE_PRIVATE); }

    /** each profile has its own file of choices (the first keeps the plain name, so nothing made before profiles is lost) */
    private static SharedPreferences sp(Context c) {
        int cur = meta(c).getInt("cur", 0);
        return c.getSharedPreferences(cur == 0 ? "sidra" : "sidra_p" + cur, Context.MODE_PRIVATE);
    }

    static java.util.List<String> profiles(Context c) {
        java.util.List<String> out = new ArrayList<>();
        String s = meta(c).getString("names", "");
        if (!s.isEmpty()) for (String n : s.split("\n")) out.add(n);
        if (out.isEmpty()) out.add(L.ar(c) ? "أنا" : "Me");
        return out;
    }

    static int profile(Context c) { return Math.min(meta(c).getInt("cur", 0), profiles(c).size() - 1); }
    static void setProfile(Context c, int i) { meta(c).edit().putInt("cur", i).apply(); }

    /** a new profile, made current */
    static void addProfile(Context c) {
        java.util.List<String> p = profiles(c);
        p.add((L.ar(c) ? "ملف " : "Profile ") + L.digits(c, String.valueOf(p.size() + 1)));
        meta(c).edit().putString("names", android.text.TextUtils.join("\n", p)).putInt("cur", p.size() - 1).apply();
    }

    /** profile colours (APL's own), shown pastel behind the 3D face */
    static final int[] AVATAR = {0xFF0A84FF, 0xFF30D158, 0xFFFF9F0A, 0xFFBF5AF2, 0xFFFF375F, 0xFF64D2FF, 0xFF5E5CE6, 0xFFFFD60A};
    static final String[] FACES = {"man-blonde-hair-medium-light", "woman-red-hair-light", "fox", "man-beard-medium-light", "woman-with-headscarf-medium", "bear", "panda", "lion", "cat-face", "robot", "unicorn", "koala"};

    static int pastel(int c) {
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        return 0xFF000000 | Math.round(r + (255 - r) * 0.55f) << 16 | Math.round(g + (255 - g) * 0.55f) << 8 | Math.round(b + (255 - b) * 0.55f);
    }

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
