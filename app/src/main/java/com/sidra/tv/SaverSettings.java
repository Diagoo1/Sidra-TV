package com.sidra.tv;

import android.content.Context;

/** When the home starts the screen saver on its own, and for how long it runs before the TV is left to sleep. */
final class SaverSettings {
    static final int[] AFTER = {0, 5, 10, 15, 30};   // 0: never
    static final int[] RUN = {5, 15, 30, 60, 120, 0};   // 0: always, for as long as it is showing

    private SaverSettings() { }
    static int afterMins(Context c) { return val(c, "saver_after", 15, AFTER); }
    static int runMins(Context c) { return val(c, "saver_run", 30, RUN); }

    private static int val(Context c, String k, int def, int[] ok) {
        try { int v = Integer.parseInt(Prefs.get(c, k, "" + def)); for (int o : ok) if (o == v) return v; } catch (NumberFormatException ignored) { }
        return def;
    }

    static void next(Context c, String k, int[] ok, int cur) {
        int i = 0;
        for (int j = 0; j < ok.length; j++) if (ok[j] == cur) i = j;
        Prefs.put(c, k, "" + ok[(i + 1) % ok.length]);
    }

    static String runLabel(boolean ar, int m) { return m == 0 ? (ar ? "دائم" : "Always") : label(ar, m); }

    static String label(boolean ar, int m) {
        if (m == 0) return ar ? "أبداً" : "Never";
        if (m >= 60) return ar ? (m / 60) + (m == 60 ? " ساعة" : " ساعتان") : (m / 60) + (m == 60 ? " hour" : " hours");
        return ar ? m + " دقيقة" : m + " min";
    }
}
