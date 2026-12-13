package com.sidra.tv;

import android.content.Context;
import android.content.Intent;

import java.time.LocalDate;
import java.util.Calendar;

/**
 * «اللحظات»: one line in the smart card when a time of worship is near, and OK starts it. It never plays by itself and never covers
 * anything. Off until the person turns it on.
 */
final class Moments {
    private Moments() { }

    static final class One {
        final String line;
        final Intent go;
        One(String line, Intent go) { this.line = line; this.go = go; }
    }

    /** a test build's hook asks for one now: "maghrib", "fajr" or "kahf" */
    static volatile String forced;

    static boolean on(Context c) { return Prefs.get(c, "moments", "0").equals("1"); }

    static One now(Context c) {
        if (!on(c)) return null;
        String which = forced;
        int left = 8;
        if (which == null) {
            Calendar now = Place.calendar(c);
            double h = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0;
            double[] t = Place.times(c, LocalDate.of(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH)));
            if (h < t[4] && t[4] - h <= 20 / 60.0) { which = "maghrib"; left = Math.max(1, (int) Math.round((t[4] - h) * 60)); }
            else if (h >= t[0] && h - t[0] <= 40 / 60.0) which = "fajr";
            else if (now.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY && h < t[2] && t[2] - h <= 2) which = "kahf";
            else return null;
        }
        boolean ar = L.ar(c);
        if (which.equals("kahf")) return new One(ar ? "يوم الجمعة، تقرأ سورة الكهف؟" : "It is Friday. Read Surat Al-Kahf?",
                new Intent(c, MushafActivity.class).putExtra("surah", 18));
        boolean morning = which.equals("fajr");
        String line = morning ? (ar ? "بعد الفجر، تقرأ أذكار الصباح؟" : "After Fajr. Read the morning adhkar?")
                : (ar ? "فاضل " + left + " دقايق على المغرب، تقرأ أذكار المساء؟" : left + " minutes to Maghrib. Read the evening adhkar?");
        return new One(L.digits(c, line), new Intent(c, AdhkarActivity.class).putExtra("tab", morning ? 0 : 1));
    }
}
