package com.sidra.tv;

import android.content.Context;

/**
 * «أجواء حية»: which atmosphere the house is in, and what follows it. A layer over the person's own settings: each part has its
 * own switch, all of them off until asked, and turning the whole thing off leaves everything as it was.
 */
final class Atmosphere {
    private Atmosphere() { }

    static final String[] IDS = {"dawn", "day", "sunset", "night", "friday", "ramadan", "eid"};
    static final String[] AR = {"الفجر", "النهار", "الغروب", "الليل", "الجمعة", "رمضان", "العيد"};
    static final String[] EN = {"Dawn", "Day", "Sunset", "Night", "Friday", "Ramadan", "Eid"};
    /** the ink laid into the home's glass, and how bright the screen is kept */
    private static final int[] INK = {0x3A2E5C, 0x1C3A5E, 0x4A2438, 0x0C1030, 0x10362E, 0x26215A, 0x0E3A46};
    private static final int[] LIGHT = {90, 100, 90, 72, 100, 90, 100};

    static boolean on(Context c) { return Prefs.get(c, "atmo", "0").equals("1"); }
    static boolean glass(Context c) { return on(c) && Prefs.get(c, "atmo_glass", "0").equals("1"); }
    static boolean light(Context c) { return on(c) && Prefs.get(c, "atmo_dim", "0").equals("1"); }

    static int index(String id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i;
        return 1;
    }

    /** the person's own pick first, then an occasion, then the hour */
    static String now(Context c) {
        String picked = Prefs.get(c, "atmo_now", "");
        if (!picked.isEmpty()) return picked;
        if (Modes.eid(c)) return "eid";
        if (Modes.ramadan(c)) return "ramadan";
        if (Modes.friday(c)) return "friday";
        return Backdrop.timeOfDay(c);
    }

    static String name(Context c, String id) { return (L.ar(c) ? AR : EN)[index(id)]; }

    private static long inkAt;
    private static int ink = -1;

    /** asked on every drawn card, so it is worked out at most twice a minute; -1 leaves the glass as it is */
    static int ink(Context c) {
        long t = android.os.SystemClock.elapsedRealtime();
        if (inkAt == 0 || t - inkAt > 30_000) {
            inkAt = t;
            ink = glass(c) ? INK[index(now(c))] : -1;
        }
        return ink;
    }

    static int level(Context c) { return light(c) ? LIGHT[index(now(c))] : 100; }

    /** the person's own photo set for an atmosphere, or "" */
    static String photos(Context c, String id) { return Prefs.get(c, "atmo_set_" + id, ""); }

    /** something was switched or picked: take it into use at once */
    static void changed(Context c) {
        inkAt = 0;
        Dimmer.apply(c);
        Prefs.bump(c);
    }
}
