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

    /** the 30 minutes before Fajr in Ramadan: a reminder for suhoor, when the person asked for it */
    static boolean suhoorAlert(Context c) { return Prefs.get(c, "suhoor_alert", "1").equals("1"); }
}
