package com.sidra.tv;

import android.content.Context;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * «قواعدي»: rules a person writes themselves, each one: at this time, on these days, do this. They add no engine: the daily
 * routines' own alarm carries them (see Routines), and what they do is what the routines already do, the brain still having its say.
 */
final class MyRules {
    private MyRules() { }

    static final int MAX = 6, ALL_DAYS = 127;
    /** what a rule can do: the routines' own kinds */
    static final String[] DOES = Routines.KINDS;

    static final class One {
        int quarter = 72;   // 6 pm
        String does = "quran";
        int days = ALL_DAYS;   // bit 0 Sunday .. bit 6 Saturday, as Calendar counts them less one
    }

    static List<One> all(Context c) {
        List<One> out = new ArrayList<>();
        for (String s : Prefs.get(c, "my_rules", "").split(";")) {
            String[] p = s.split(",");
            if (p.length != 3 || out.size() >= MAX) continue;
            try {
                One r = new One();
                r.quarter = Math.max(0, Math.min(95, Integer.parseInt(p[0])));
                r.days = Integer.parseInt(p[2]) & ALL_DAYS;
                if (r.days == 0 || !java.util.Arrays.asList(DOES).contains(p[1])) continue;
                r.does = p[1];
                out.add(r);
            } catch (NumberFormatException ignored) { }
        }
        return out;
    }

    static void save(Context c, List<One> rules) {
        StringBuilder s = new StringBuilder();
        for (One r : rules) s.append(r.quarter).append(',').append(r.does).append(',').append(r.days).append(';');
        Prefs.put(c, "my_rules", s.toString());
        Routines.schedule(c);
    }

    /** the name a rule's alarm goes by: my0, my1 ... */
    static boolean is(String kind) { return kind.startsWith("my") && kind.length() > 2; }

    static String does(Context c, String kind) {
        try { return all(c).get(Integer.parseInt(kind.substring(2))).does; } catch (RuntimeException e) { return null; }
    }

    /** the next time the rule comes round: its time, on a day it is wanted */
    static long next(One r, long now) {
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, r.quarter * Routines.STEP / 60);
        t.set(Calendar.MINUTE, r.quarter * Routines.STEP % 60);
        t.set(Calendar.SECOND, 0);
        t.set(Calendar.MILLISECOND, 0);
        for (int d = 0; d < 8; d++) {
            if (t.getTimeInMillis() > now + 1000 && (r.days >> (t.get(Calendar.DAY_OF_WEEK) - 1) & 1) == 1) return t.getTimeInMillis();
            t.add(Calendar.DAY_OF_MONTH, 1);
        }
        return Long.MAX_VALUE;
    }

    static String doesName(boolean ar, String does) {
        String[] ar5 = {"أذكار الصباح", "أذكار المساء", "تشغيل القرآن", "النوم الهادئ", "ساعة بدون إزعاج"};
        String[] en5 = {"Morning adhkar", "Evening adhkar", "Play the Quran", "Calm sleep", "An hour of quiet"};
        return (ar ? ar5 : en5)[java.util.Arrays.asList(DOES).indexOf(does)];
    }

    static final int[] DAY_SETS = {ALL_DAYS, 0b0111110, 0b1000001, 0b0100000, 0b0011111};
    static String daysName(boolean ar, int days) {
        if (days == ALL_DAYS) return ar ? "كل يوم" : "Every day";
        if (days == 0b0111110) return ar ? "الاثنين للجمعة" : "Monday to Friday";
        if (days == 0b1000001) return ar ? "السبت والأحد" : "Saturday and Sunday";
        if (days == 0b0100000) return ar ? "الجمعة" : "Friday";
        if (days == 0b0011111) return ar ? "الأحد للخميس" : "Sunday to Thursday";
        String[] n = ar ? new String[] {"الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"} : new String[] {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 7; i++) if ((days >> i & 1) == 1) s.append(s.length() == 0 ? "" : ar ? "، " : ", ").append(n[i]);
        return s.toString();
    }
}
