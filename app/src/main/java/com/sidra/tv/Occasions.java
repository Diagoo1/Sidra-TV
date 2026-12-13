package com.sidra.tv;

import android.content.Context;

import java.time.LocalDate;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoUnit;

/** The next Islamic occasion, from the Hijri calendar (arithmetic only; call off the main thread). */
final class Occasions {
    private Occasions() { }

    private static final Object[][] LIST = {
        {1, 1, "رأس السنة الهجرية", "Hijri New Year"},
        {1, 10, "يوم عاشوراء", "Ashura"},
        {3, 12, "المولد النبوي", "Mawlid"},
        {7, 27, "الإسراء والمعراج", "Isra and Mi'raj"},
        {8, 15, "ليلة النصف من شعبان", "Mid-Sha'ban"},
        {9, 1, "رمضان", "Ramadan"},
        {9, 27, "ليلة القدر", "Laylat al-Qadr"},
        {10, 1, "عيد الفطر", "Eid al-Fitr"},
        {12, 9, "يوم عرفة", "Day of Arafah"},
        {12, 10, "عيد الأضحى", "Eid al-Adha"},
    };

    static final class Next { String name; int days; LocalDate date; }

    /** the nearest occasion; if skipRamadan, the nearest other than the month's first day */
    static Next next(Context c, LocalDate today, boolean skipRamadan) {
        int shift = Dates.hijriShift(c);
        today = today.plusDays(shift);   // counted on the corrected calendar, shown on the civil one
        HijrahDate h = HijrahDate.from(today);
        int y = h.get(java.time.temporal.ChronoField.YEAR);
        Next best = null;
        for (Object[] o : LIST) {
            if (skipRamadan && (Integer) o[0] == 9 && (Integer) o[1] == 1) continue;
            for (int add = 0; add <= 1; add++) {
                LocalDate d;
                try { d = LocalDate.from(HijrahDate.of(y + add, (Integer) o[0], (Integer) o[1])); } catch (RuntimeException e) { continue; }
                if (d.isBefore(today)) continue;
                int days = (int) ChronoUnit.DAYS.between(today, d);
                if (best == null || days < best.days) {
                    best = new Next();
                    best.days = days; best.date = d.minusDays(shift);
                    best.name = (String) o[L.ar(c) ? 2 : 3];
                }
                break;
            }
        }
        return best;
    }

    static Next ramadan(Context c, LocalDate today) {
        int shift = Dates.hijriShift(c);
        today = today.plusDays(shift);
        HijrahDate h = HijrahDate.from(today);
        int y = h.get(java.time.temporal.ChronoField.YEAR);
        for (int add = 0; add <= 1; add++) {
            LocalDate d = LocalDate.from(HijrahDate.of(y + add, 9, 1));
            if (!d.isBefore(today)) {
                Next n = new Next();
                n.days = (int) ChronoUnit.DAYS.between(today, d);
                n.date = d.minusDays(shift);
                n.name = L.ar(c) ? "رمضان " + L.digits(c, String.valueOf(y + add)) : "Ramadan " + (y + add);
                return n;
            }
        }
        return null;
    }
}
