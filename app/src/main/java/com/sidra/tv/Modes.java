package com.sidra.tv;

import android.content.Context;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;
import java.util.Calendar;

/** Friday and Ramadan: each is automatic by the date in the chosen city, or forced on or off in settings. */
final class Modes {
    private Modes() { }

    static final String AUTO = "auto", ON = "on", OFF = "off";

    static String state(Context c, String which) { return Prefs.get(c, "mode_" + which, AUTO); }

    static String next(String s) { return s.equals(AUTO) ? ON : s.equals(ON) ? OFF : AUTO; }

    static LocalDate today(Context c) {
        Calendar n = Place.calendar(c);
        return LocalDate.of(n.get(Calendar.YEAR), n.get(Calendar.MONTH) + 1, n.get(Calendar.DAY_OF_MONTH));
    }

    static boolean friday(Context c) { return friday(c, today(c)); }

    static boolean friday(Context c, LocalDate d) {
        String s = state(c, "friday");
        return s.equals(ON) || s.equals(AUTO) && d.getDayOfWeek() == DayOfWeek.FRIDAY;
    }

    static boolean ramadan(Context c) { return ramadan(c, today(c)); }

    static boolean ramadan(Context c, LocalDate d) {
        String s = state(c, "ramadan");
        if (s.equals(ON)) return true;
        if (s.equals(OFF)) return false;
        try { return HijrahDate.from(d.plusDays(Dates.hijriShift(c))).get(ChronoField.MONTH_OF_YEAR) == 9; } catch (RuntimeException e) { return false; }
    }

    /** {month, day} of the corrected Hijri calendar, {0, 0} where it cannot be told */
    private static int[] hijri(Context c, LocalDate d) {
        try {
            HijrahDate h = HijrahDate.from(d.plusDays(Dates.hijriShift(c)));
            return new int[] {h.get(ChronoField.MONTH_OF_YEAR), h.get(ChronoField.DAY_OF_MONTH)};
        } catch (RuntimeException e) { return new int[] {0, 0}; }
    }

    /** the three days of Eid al-Fitr, and Eid al-Adha with the days of tashreeq */
    static boolean eid(Context c) {
        String s = state(c, "eid");
        if (!s.equals(AUTO)) return s.equals(ON);
        int[] h = hijri(c, today(c));
        return h[0] == 10 && h[1] <= 3 || h[0] == 12 && h[1] >= 10 && h[1] <= 13;
    }

    /** the first nine days of Dhul Hijjah */
    static boolean hajjDays(Context c) {
        String s = state(c, "hajj");
        if (!s.equals(AUTO)) return s.equals(ON);
        int[] h = hijri(c, today(c));
        return h[0] == 12 && h[1] <= 9;
    }

    static boolean arafah(Context c) {
        if (state(c, "hajj").equals(OFF)) return false;
        int[] h = hijri(c, today(c));
        return h[0] == 12 && h[1] == 9;
    }

    /** the greeting of an Eid or of Dhul Hijjah, or null on other days */
    static String seasonGreeting(Context c) {
        boolean ar = L.ar(c);
        if (eid(c)) return ar ? "عيد مبارك" : "Eid Mubarak";
        if (arafah(c)) return ar ? "يوم عرفة" : "Day of Arafah";
        if (hajjDays(c)) return ar ? "عشر ذي الحجة" : "The first days of Dhul Hijjah";
        return null;
    }

    /** whether a dhikr of this time belongs on the home card now */
    static boolean dhikrNow(Context c, String when, boolean morning) {
        if (when.equals("friday")) return friday(c);
        if (when.equals("ramadan")) return ramadan(c);
        if (when.equals("takbeer")) return eid(c) || hajjDays(c);
        if (when.equals("arafah")) return arafah(c);
        return when.equals("both") || when.equals(morning ? "morning" : "evening") || !morning && when.equals("night");
    }

    /** the 30 minutes before Fajr in Ramadan: a reminder for suhoor, when the person asked for it */
    static boolean suhoorAlert(Context c) { return Prefs.get(c, "suhoor_alert", "1").equals("1"); }
}
