package com.sidra.tv;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * The household's khatma: the thirty juz shared out among the names, each marked read only when someone says so. No ranking, and the
 * Mushaf's own place and bookmark are not touched. It is the home's, not a profile's.
 */
final class Khatma {
    private Khatma() { }

    static final int JUZ = 30;

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("sidra_khatma", Context.MODE_PRIVATE); }

    static boolean running(Context c) { return !sp(c).getString("names", "").isEmpty(); }

    static List<String> names(Context c) {
        List<String> out = new ArrayList<>();
        for (String s : sp(c).getString("names", "").split("\n")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    /** starts afresh; false when no name was given. Juz are dealt out in turn */
    static boolean start(Context c, String typed) {
        List<String> names = new ArrayList<>();
        for (String s : typed.split("[,،\n]")) {
            String n = s.trim();
            if (!n.isEmpty() && !names.contains(n) && names.size() < JUZ) names.add(n.length() > 24 ? n.substring(0, 24) : n);
        }
        if (names.isEmpty()) return false;
        SharedPreferences.Editor e = sp(c).edit().clear().putString("names", android.text.TextUtils.join("\n", names));
        for (int j = 1; j <= JUZ; j++) e.putString("who" + j, names.get((j - 1) % names.size()));
        e.apply();
        return true;
    }

    static String who(Context c, int juz) { return sp(c).getString("who" + juz, ""); }

    static void give(Context c, int juz, String name) { sp(c).edit().putString("who" + juz, name).apply(); }

    static boolean done(Context c, int juz) { return sp(c).getBoolean("done" + juz, false); }

    static void mark(Context c, int juz, boolean read) { sp(c).edit().putBoolean("done" + juz, read).apply(); }

    static int finished(Context c) {
        int n = 0;
        for (int j = 1; j <= JUZ; j++) if (done(c, j)) n++;
        return n;
    }

    static void end(Context c) { sp(c).edit().clear().apply(); }
}
