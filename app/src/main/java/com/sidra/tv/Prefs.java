package com.sidra.tv;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** What the person chose. Small, read on demand. */
final class Prefs {
    /** a stored number, held inside its limits */
    static int number(android.content.Context c, String key, int def, int min, int max) {
        try { return Math.max(min, Math.min(max, Integer.parseInt(get(c, key, "" + def)))); }
        catch (NumberFormatException e) { return def; }
    }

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
        {"recent", "المستخدمة مؤخراً", "Recently used", false},
    };

    /** ready-made homes: which parts each one shows. Choosing one only switches parts, each can still be changed after */
    static final String[][] LAYOUTS = {
        {"quick", "greeting", "weather", "clock", "date", "prayer", "verse", "adhkar", "device", "banner", "dock"},
        {"quick", "greeting", "clock", "date", "prayer", "verse", "adhkar", "banner", "dock"},
        {"quick", "greeting", "weather", "clock", "date", "dock"},
    };

    /** the ready-made home that is on screen now, or -1 when the person has made their own mix */
    static int layout(Context c) {
        for (int i = 0; i < LAYOUTS.length; i++) {
            java.util.List<String> want = java.util.Arrays.asList(LAYOUTS[i]);
            boolean same = true;
            for (Object[] p : PARTS) same &= on(c, (String) p[0]) == want.contains((String) p[0]);
            if (same) return i;
        }
        return -1;
    }

    static void useLayout(Context c, int i) {
        java.util.List<String> want = java.util.Arrays.asList(LAYOUTS[i]);
        for (Object[] p : PARTS) set(c, (String) p[0], want.contains((String) p[0]));
        put(c, "cards_off", "0");
        bump(c);
    }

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

    static void renameProfile(Context c, int i, String name) {
        java.util.List<String> p = profiles(c);
        name = name.replace('\n', ' ').trim();
        if (name.isEmpty() || i < 0 || i >= p.size()) return;
        p.set(i, name.length() > 24 ? name.substring(0, 24) : name);
        meta(c).edit().putString("names", android.text.TextUtils.join("\n", p)).apply();
        rebuild(c);
    }

    /** removes a profile (never the first, the manager's); the ones after it move up with their own choices and limits */
    static void deleteProfile(Context c, int i) {
        java.util.List<String> p = profiles(c);
        if (i <= 0 || i >= p.size()) return;
        int cur = profile(c);
        for (int j = i; j < p.size() - 1; j++) copyAll(c.getSharedPreferences("sidra_p" + (j + 1), Context.MODE_PRIVATE), c.getSharedPreferences("sidra_p" + j, Context.MODE_PRIVATE));
        c.getSharedPreferences("sidra_p" + (p.size() - 1), Context.MODE_PRIVATE).edit().clear().commit();
        Guard.dropProfile(c, i, p.size());
        p.remove(i);
        meta(c).edit().putString("names", android.text.TextUtils.join("\n", p)).putInt("cur", cur == i ? 0 : cur > i ? cur - 1 : cur).commit();
        rebuild(c);
    }

    @SuppressWarnings("unchecked")
    private static void copyAll(SharedPreferences from, SharedPreferences to) {
        SharedPreferences.Editor e = to.edit().clear();
        for (java.util.Map.Entry<String, ?> x : from.getAll().entrySet()) {
            Object v = x.getValue();
            if (v instanceof Boolean) e.putBoolean(x.getKey(), (Boolean) v);
            else if (v instanceof Integer) e.putInt(x.getKey(), (Integer) v);
            else if (v instanceof Long) e.putLong(x.getKey(), (Long) v);
            else if (v instanceof Float) e.putFloat(x.getKey(), (Float) v);
            else if (v instanceof java.util.Set) e.putStringSet(x.getKey(), (java.util.Set<String>) v);
            else e.putString(x.getKey(), (String) v);
        }
        e.commit();
    }

    /** tells the home to rebuild even when the counter that came back from a copy happens to match */
    static void rebuild(Context c) { sp(c).edit().putInt("rev", (int) (System.currentTimeMillis() / 1000)).apply(); }

    /** the profiles' pictures: plain white symbols, the same family as the rest of the app's icons */
    static final int[] FACES = {R.drawable.ic_person, R.drawable.av_smile, R.drawable.av_face, R.drawable.ic_heart, R.drawable.av_star, R.drawable.ic_moon,
        R.drawable.ic_sun, R.drawable.ic_book, R.drawable.av_home, R.drawable.av_cup, R.drawable.av_paw, R.drawable.av_bolt};

    static boolean on(Context c, String key) {
        boolean def = true;
        for (Object[] p : PARTS) if (p[0].equals(key)) def = (Boolean) p[3];
        SharedPreferences prefs = sp(c);
        String name = "show_" + key;
        try {
            return prefs.getBoolean(name, def);
        } catch (ClassCastException wrongType) {
            // The first style picker stored visibility as strings. Repair this profile
            // on first use, including switches not displayed on the current Home.
            java.util.Map<String, ?> saved = prefs.getAll();
            SharedPreferences.Editor repair = prefs.edit();
            for (Object[] part : PARTS) {
                String k = "show_" + part[0];
                Object value = saved.get(k);
                if (value instanceof String) {
                    repair.putBoolean(k, "1".equals(value) || "true".equalsIgnoreCase((String) value));
                }
            }
            repair.apply();
            Object value = saved.get(name);
            if (value instanceof Boolean) return (Boolean) value;
            return value instanceof String ? "1".equals(value) || "true".equalsIgnoreCase((String) value) : def;
        }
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

    /** the apps this profile opened through Sidra, the latest first */
    static List<String> recent(Context c) {
        List<String> out = new ArrayList<>();
        for (String s : sp(c).getString("recent", "").split(",")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    static void used(Context c, String pkg) {
        List<String> r = recent(c);
        r.remove(pkg);
        r.add(0, pkg);
        sp(c).edit().putString("recent", android.text.TextUtils.join(",", r.subList(0, Math.min(8, r.size())))).apply();
    }

    /** "صباح الخير يا طارق" / "Good morning, Tarek": the name is kept once per language; if one is missing the other is used */
    static String greet(Context c, String hello) {
        boolean ar = L.ar(c);
        String name = get(c, ar ? "name_ar" : "name_en", "").trim();
        if (name.isEmpty()) name = get(c, ar ? "name_en" : "name_ar", "").trim();
        if (name.isEmpty()) name = "TV";
        return hello + (ar ? " يا " : ", ") + name;
    }

    /** a counter the settings bumps when something changed, so the home knows to rebuild */
    static int rev(Context c) { return sp(c).getInt("rev", 0); }
    static void applyDesign(Context c,java.util.Map<String,String> values){
        SharedPreferences.Editor edit=sp(c).edit();
        for(java.util.Map.Entry<String,String> item:values.entrySet()){
            if(item.getKey().startsWith("show_"))edit.putBoolean(item.getKey(),"1".equals(item.getValue()));
            else edit.putString(item.getKey(),item.getValue());
        }
        edit.putInt("rev",rev(c)+1).apply();
    }
    static void bump(Context c) { sp(c).edit().putInt("rev", rev(c) + 1).apply(); }

    /** one per television, whoever is on: the phone server and what rides on it, the DNS in use, the guests' Wi-Fi */
    private static final java.util.List<String> DEVICE = java.util.Arrays.asList("phone", "messages", "send", "dns", "dns_before", "guest_wifi_name", "guest_wifi_pass");

    /** these were kept per profile before: the first read brings the old value across (the profile on now, then the others) and leaves it where it was */
    private static SharedPreferences device(Context c, String k) {
        SharedPreferences d = c.getSharedPreferences("sidra_device", Context.MODE_PRIVATE);
        if (d.contains(k)) return d;
        String v = sp(c).getString(k, null);
        for (int i = 0; v == null && i < profiles(c).size(); i++) v = c.getSharedPreferences(i == 0 ? "sidra" : "sidra_p" + i, Context.MODE_PRIVATE).getString(k, null);
        if (v != null) d.edit().putString(k, v).apply();
        return d;
    }

    static String get(Context c, String k, String def) { return (DEVICE.contains(k) ? device(c, k) : sp(c)).getString(k, def); }
    static void remove(Context c, String k) { (DEVICE.contains(k) ? device(c, k) : sp(c)).edit().remove(k).apply(); }
    static void put(Context c, String k, String v) { (DEVICE.contains(k) ? device(c, k) : sp(c)).edit().putString(k, v).apply(); }
}
