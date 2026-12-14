package com.sidra.tv;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * Khatmas of the home: the thirty juz shared out among the names (or all given to one person, for a khatma of their own), each marked
 * read only when someone says so. Several can run, and a finished or set-aside one goes to the archive. No ranking, and the Mushaf's
 * own place and bookmark are not touched. It is the home's, not a profile's.
 * The first khatma ever made lives in the file it always did, so nothing that was saved before is moved or lost.
 */
final class Khatma {
    private Khatma() { }

    static final int JUZ = 30;
    private static final String MAIN = "main";

    private static SharedPreferences reg(Context c) { return c.getSharedPreferences("sidra_khatmas", Context.MODE_PRIVATE); }

    private static SharedPreferences file(Context c, String id) {
        return c.getSharedPreferences(id.equals(MAIN) ? "sidra_khatma" : "sidra_khatma_" + id, Context.MODE_PRIVATE);
    }

    /** the khatmas, in the order they were made; the one saved before there were several comes in as the first */
    static List<String> ids(Context c) {
        SharedPreferences r = reg(c);
        if (!r.contains("ids")) {
            boolean old = !file(c, MAIN).getString("names", "").isEmpty();
            r.edit().putString("ids", old ? MAIN : "").putString("cur", old ? MAIN : "").apply();
        }
        List<String> out = new ArrayList<>();
        for (String s : r.getString("ids", "").split(",")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    /** the names of the files that hold them, for the backup */
    static List<String> files(Context c) {
        List<String> out = new ArrayList<>();
        out.add("sidra_khatmas");
        for (String id : ids(c)) out.add(id.equals(MAIN) ? "sidra_khatma" : "sidra_khatma_" + id);
        return out;
    }

    /** the one on show; "" when there is none */
    static String cur(Context c) {
        List<String> all = ids(c);
        String id = reg(c).getString("cur", "");
        return all.contains(id) ? id : all.isEmpty() ? "" : all.get(0);
    }

    private static SharedPreferences sp(Context c) { return file(c, cur(c).isEmpty() ? "none" : cur(c)); }

    static boolean running(Context c) { return !cur(c).isEmpty() && !sp(c).getString("names", "").isEmpty(); }

    static void select(Context c, String id) { if (ids(c).contains(id)) reg(c).edit().putString("cur", id).apply(); }

    static String title(Context c, String id) {
        String t = file(c, id).getString("title", "");
        return t.isEmpty() ? (file(c, id).getString("kind", "house").equals("self") ? (L.ar(c) ? "ختمة" : "Khatma") : (L.ar(c) ? "ختمة البيت" : "Household khatma")) : t;
    }

    static boolean self(Context c, String id) { return file(c, id).getString("kind", "house").equals("self"); }
    static boolean archived(Context c, String id) { return file(c, id).getBoolean("archived", false); }
    static long made(Context c, String id) { return file(c, id).getLong("made", 0); }
    static long closed(Context c, String id) { return file(c, id).getLong("closed", 0); }

    static int finished(Context c, String id) {
        int n = 0;
        SharedPreferences f = file(c, id);
        for (int j = 1; j <= JUZ; j++) if (f.getBoolean("done" + j, false)) n++;
        return n;
    }

    static int running(Context c, boolean archivedOnes) {
        int n = 0;
        for (String id : ids(c)) if (archived(c, id) == archivedOnes) n++;
        return n;
    }

    static List<String> names(Context c) {
        List<String> out = new ArrayList<>();
        for (String s : sp(c).getString("names", "").split("\n")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    /**
     * a new khatma beside the others; false when no name was given. Juz are dealt out in turn, or all go to the one name for a khatma of
     * one's own. The new one becomes the one on show.
     */
    static boolean create(Context c, String title, String typed, boolean self) {
        List<String> names = new ArrayList<>();
        for (String s : typed.split("[,،\n]")) {
            String n = s.trim();
            if (!n.isEmpty() && !names.contains(n) && names.size() < (self ? 1 : JUZ)) names.add(n.length() > 24 ? n.substring(0, 24) : n);
        }
        if (names.isEmpty()) return false;
        List<String> all = ids(c);
        String id = all.isEmpty() ? MAIN : String.valueOf(System.currentTimeMillis());
        while (all.contains(id) || (id.equals(MAIN) && !all.isEmpty())) id = id + "x";
        SharedPreferences.Editor e = file(c, id).edit().clear().putString("names", android.text.TextUtils.join("\n", names))
                .putString("kind", self ? "self" : "house").putString("title", title.trim().length() > 30 ? title.trim().substring(0, 30) : title.trim()).putLong("made", System.currentTimeMillis());
        for (int j = 1; j <= JUZ; j++) e.putString("who" + j, names.get((j - 1) % names.size()));
        e.apply();
        all.add(id);
        reg(c).edit().putString("ids", android.text.TextUtils.join(",", all)).putString("cur", id).apply();
        return true;
    }

    static String who(Context c, int juz) { return sp(c).getString("who" + juz, ""); }

    static void give(Context c, int juz, String name) { sp(c).edit().putString("who" + juz, name).apply(); }

    static boolean done(Context c, int juz) { return sp(c).getBoolean("done" + juz, false); }

    /** the day the last juz was marked is kept as the day it was completed; taking one back clears it */
    static void mark(Context c, int juz, boolean read) {
        sp(c).edit().putBoolean("done" + juz, read).apply();
        sp(c).edit().putLong("closed", finished(c) == JUZ ? System.currentTimeMillis() : 0).apply();
    }

    static int finished(Context c) { return cur(c).isEmpty() ? 0 : finished(c, cur(c)); }

    /** set the khatma on show aside in the archive, or bring it back */
    static void archive(Context c, boolean on) {
        if (cur(c).isEmpty()) return;
        sp(c).edit().putBoolean("archived", on).apply();
        if (on) for (String id : ids(c)) if (!archived(c, id)) { select(c, id); break; }
    }

    /** drop the khatma on show for good */
    static void end(Context c) {
        String id = cur(c);
        if (id.isEmpty()) return;
        file(c, id).edit().clear().apply();
        List<String> all = ids(c);
        all.remove(id);
        reg(c).edit().putString("ids", android.text.TextUtils.join(",", all)).putString("cur", all.isEmpty() ? "" : all.get(0)).apply();
    }
}
