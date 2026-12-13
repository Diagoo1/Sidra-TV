package com.sidra.tv;

import android.content.Context;

/**
 * «أجواء حية»: which atmosphere the house is in, and what follows it. A layer over the person's own settings: each part has its
 * own switch, all of them off until asked, and turning the whole thing off leaves everything as it was.
 */
final class Atmosphere {
    private Atmosphere() { }

    static final String[] IDS = {"dawn", "day", "sunset", "night", "friday", "ramadan", "eid", "hajj", "mine"};
    static final String[] AR = {"الفجر", "النهار", "الغروب", "الليل", "الجمعة", "رمضان", "العيد", "ذو الحجة", "جوّي"};
    static final String[] EN = {"Dawn", "Day", "Sunset", "Night", "Friday", "Ramadan", "Eid", "Dhul Hijjah", "Mine"};
    /** the ink laid into the home's glass, and how bright the screen is kept */
    private static final int[] INK = {0x3A2E5C, 0x1C3A5E, 0x4A2438, 0x0C1030, 0x10362E, 0x26215A, 0x0E3A46, 0x123A30, 0x2A2A55};
    private static final int[] LIGHT = {90, 100, 90, 72, 100, 90, 100, 100, 90};
    /** the light each atmosphere puts on the accent, of the app's own colours: 1 silver, 2 emerald, 3 rose */
    private static final int[] ACCENT = {3, 1, 3, 1, 2, 1, 2, 2, 1};
    /** the hours a person may give their own atmosphere, "" for only when picked */
    static final String[] HOURS = {"", "5-8", "12-15", "17-20", "20-23", "22-6"};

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
        if (Modes.arafah(c) || Modes.hajjDays(c)) return "hajj";
        if (Modes.ramadan(c)) return "ramadan";
        if (Modes.friday(c)) return "friday";
        if (inMine(c)) return "mine";
        return Backdrop.timeOfDay(c);
    }

    static boolean inMine(Context c) {
        String[] h = Prefs.get(c, "atmo_mine_time", "").split("-");
        if (h.length != 2) return false;
        int from = Integer.parseInt(h[0]), to = Integer.parseInt(h[1]), now = Place.calendar(c).get(java.util.Calendar.HOUR_OF_DAY);
        return from <= to ? now >= from && now < to : now >= from || now < to;
    }

    static boolean rain(Context c) {
        if (!on(c) || !Prefs.get(c, "atmo_weather", "0").equals("1")) return false;
        Weather.Now w = Weather.cached(c);
        // old news is no news: after three hours the hour decides again
        return w != null && w.code >= 51 && System.currentTimeMillis() - w.at < 3 * 3600_000L;
    }

    /** the accent the atmosphere asks for, or -1 to keep the person's theme */
    static int accent(Context c) { return on(c) && Prefs.get(c, "atmo_accent", "0").equals("1") ? ACCENT[index(now(c))] : -1; }

    static String name(Context c, String id) { return (L.ar(c) ? AR : EN)[index(id)]; }

    private static long inkAt;
    private static int ink = -1;

    /** asked on every drawn card, so it is worked out at most twice a minute; -1 leaves the glass as it is */
    static int ink(Context c) {
        long t = android.os.SystemClock.elapsedRealtime();
        if (inkAt == 0 || t - inkAt > 30_000) {
            inkAt = t;
            ink = !glass(c) ? -1 : rain(c) ? 0x2B3A4A : INK[index(now(c))];
        }
        return ink;
    }

    static int level(Context c) { return light(c) ? LIGHT[index(now(c))] : 100; }

    /** the person's own photo set for an atmosphere, or "" */
    static String photos(Context c, String id) { return Prefs.get(c, "atmo_set_" + id, ""); }

    /** the pictures made for an occasion, inside the app; none for the hours, which have their own among the backgrounds */
    static String[] pictures(String id) {
        return id.equals("friday") || id.equals("ramadan") || id.equals("eid") || id.equals("hajj") ? new String[] {"atmosphere/" + id + "-1.jpg", "atmosphere/" + id + "-2.jpg"} : new String[0];
    }

    /** something was switched or picked: take it into use at once */
    static void changed(Context c) {
        inkAt = 0;
        Dimmer.apply(c);
        Glass.paint(c);
        Prefs.bump(c);
    }
}
