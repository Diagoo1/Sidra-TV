package com.sidra.tv;

import android.content.Context;
import android.content.Intent;

import java.time.LocalDate;
import java.util.Calendar;

/**
 * «اللحظات»: one line in the smart card when a time of worship is near, and OK starts it. It never plays by itself and never covers
 * anything. Off until the person turns it on. Several can be fitting at once: the one that matters most today comes first, and one
 * that was started is left alone for a while. Whether it may show now is the brain's to say (a film, the prayer, sleep, quiet hours).
 */
final class Moments {
    private Moments() { }

    static final class One {
        final String line;
        final Intent go;
        One(String line, Intent go) { this.line = line; this.go = go; }
    }

    /** a test build's hook asks for one now: "maghrib", "fajr", "kahf", "arafah" or "eid" */
    static volatile String forced;

    static boolean on(Context c) { return Prefs.get(c, "moments", "0").equals("1"); }

    /** what the person lets show: the adhkar of morning and evening, Surat Al-Kahf, the days of Arafah and Eid */
    static boolean allows(Context c, String group) { return Prefs.get(c, "moments_" + group, "1").equals("1"); }

    static void set(Context c, String group, boolean v) { Prefs.put(c, "moments_" + group, v ? "1" : "0"); }

    private static final String EXTRA = "moment_key";

    /** how long one that was started stays out of the way */
    private static long rest(String key) { return key.equals("kahf") ? 18L * 3_600_000L : key.equals("arafah") || key.equals("eid") ? 12L * 3_600_000L : 4L * 3_600_000L; }

    /** the person pressed OK on it */
    static void started(Context c, Intent go) {
        String key = go == null ? null : go.getStringExtra(EXTRA);
        if (key != null) Prefs.put(c, "moment_at_" + key, String.valueOf(System.currentTimeMillis()));
    }

    private static boolean resting(Context c, String key) {
        try {
            long at = Long.parseLong(Prefs.get(c, "moment_at_" + key, "0"));
            long gone = System.currentTimeMillis() - at;
            return gone >= 0 && gone < rest(key);   // a clock set back never keeps one away for ever
        } catch (NumberFormatException e) { return false; }
    }

    private static String group(String key) { return key.equals("maghrib") || key.equals("fajr") ? "adhkar" : key.equals("kahf") ? "kahf" : "occasions"; }

    static One now(Context c) {
        if (!on(c) || Brain.holds(c, Brain.MOMENT)) return null;
        String which = forced;
        int left = 8;
        if (which == null) {
            Calendar now = Place.calendar(c);
            double h = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0;
            double[] t = Place.times(c, LocalDate.of(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH)));
            int day = now.get(Calendar.DAY_OF_WEEK);
            // the most fitting first; each one only if it is allowed, and not just started
            String[] order = {"arafah", "eid", "maghrib", "fajr", "kahf"};
            for (String k : order) {
                if (!allows(c, group(k)) || resting(c, k)) continue;
                boolean fits;
                switch (k) {
                    case "arafah": fits = Modes.arafah(c) && h >= t[0] && h < t[4]; break;
                    case "eid": fits = Modes.eid(c) && h >= t[0] && h - t[0] <= 3; break;
                    case "maghrib": fits = h < t[4] && t[4] - h <= 20 / 60.0; if (fits) left = Math.max(1, (int) Math.round((t[4] - h) * 60)); break;
                    case "fajr": fits = h >= t[0] && h - t[0] <= 40 / 60.0; break;
                    default: fits = (day == Calendar.FRIDAY && h < t[2] && t[2] - h <= 2) || (day == Calendar.THURSDAY && h >= t[4] && h - t[4] <= 2);   // Friday begins at Maghrib
                }
                if (fits) { which = k; break; }
            }
            if (which == null) return null;
        }
        boolean ar = L.ar(c);
        Intent go;
        String line;
        switch (which) {
            case "kahf":
                line = ar ? "يوم الجمعة، تقرأ سورة الكهف؟" : "It is Friday. Read Surat Al-Kahf?";
                go = new Intent(c, MushafActivity.class).putExtra("surah", 18);
                break;
            case "arafah":
                line = ar ? "يوم عرفة، تقرأ الأذكار والدعاء؟" : "The day of Arafah. Read the adhkar and the supplication?";
                go = new Intent(c, AdhkarActivity.class).putExtra("tab", Dates.morning(Place.calendar(c)) ? 0 : 1);
                break;
            case "eid":
                line = ar ? "عيد مبارك، تقرأ أذكار الصباح؟" : "Eid Mubarak. Read the morning adhkar?";
                go = new Intent(c, AdhkarActivity.class).putExtra("tab", 0);
                break;
            case "fajr":
                line = ar ? "بعد الفجر، تقرأ أذكار الصباح؟" : "After Fajr. Read the morning adhkar?";
                go = new Intent(c, AdhkarActivity.class).putExtra("tab", 0);
                break;
            default:
                line = ar ? "فاضل " + left + " دقايق على المغرب، تقرأ أذكار المساء؟" : left + " minutes to Maghrib. Read the evening adhkar?";
                go = new Intent(c, AdhkarActivity.class).putExtra("tab", 1);
        }
        return new One(L.digits(c, line), go.putExtra(EXTRA, which));
    }
}
