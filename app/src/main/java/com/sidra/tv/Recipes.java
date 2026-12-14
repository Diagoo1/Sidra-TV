package com.sidra.tv;

import android.content.Context;

/**
 * «قواعد جاهزة»: a few ready rules (when, then), each one switched on or off. They add no engine of their own: a rule is a set of
 * the app's ordinary settings, so what it does is exactly what those do, the brain and the prayer times still having their say.
 * Switching one off puts back what was there before it. Prayer reminders are never among them.
 */
final class Recipes {
    private Recipes() { }

    static final String[] IDS = {"night", "sleep", "friday", "adhkar"};

    static String name(Context c, String id) {
        boolean ar = L.ar(c);
        if (id.equals("night")) return ar ? "ليل أهدأ للعين" : "Easier on the eyes at night";
        if (id.equals("sleep")) return ar ? "نوم هادئ الساعة ١٠" : "Calm sleep at 10";
        if (id.equals("friday")) return ar ? "يوم الجمعة" : "Friday";
        return ar ? "أذكار الصباح والمساء" : "Morning and evening adhkar";
    }

    static String about(Context c, String id) {
        boolean ar = L.ar(c);
        if (id.equals("night")) return ar ? "متى: من ٩ مساءً لـ٦ صباحاً (أو الساعات اللي اخترتها). يحصل: الشاشة تعتم. محتاج إذن «الظهور فوق التطبيقات»"
                : "When: 9 pm to 6 am (or your own hours). Then: the screen dims. Needs Display over apps";
        if (id.equals("sleep")) return ar ? "متى: ١٠ مساءً والشاشة شغالة. يحصل: النوم الهادئ. الوقت يتغير من «الروتين اليومي»"
                : "When: 10 pm with the screen on. Then: calm sleep. Change the time under Daily routines";
        if (id.equals("friday")) return ar ? "متى: ليلة الجمعة ويومها. يحصل: اقتراح الكهف (بيظهر في «الكارت الذكي» بس)، وألوان الزجاج تاخد لون الجمعة (وباقي الأيام تتبع الوقت)"
                : "When: Thursday night and Friday. Then: Al-Kahf is suggested (seen on the smart card only) and the glass takes Friday's colour (other days it follows the hour)";
        return ar ? "متى: ٦ صباحاً و٥:٣٠ مساءً. يحصل: أذكار الصباح والمساء. الوقت يتغير من «الروتين اليومي»"
                : "When: 6 am and 5:30 pm. Then: the morning and evening adhkar. Change the times under Daily routines";
    }

    /** the settings a rule needs: key, the value it sets, the value of a television nobody touched */
    private static String[][] parts(String id) {
        if (id.equals("night")) return new String[][] {{"dim_night", "2", "0"}, {"dim_on", "1", "1"}};
        if (id.equals("sleep")) return new String[][] {{"routine_sleep", "88", "-1"}};
        if (id.equals("friday")) return new String[][] {{"moments", "1", "0"}, {"moments_kahf", "1", "1"}, {"atmo", "1", "0"}, {"atmo_glass", "1", "0"}};
        return new String[][] {{"routine_morning", "24", "-1"}, {"routine_evening", "70", "-1"}};
    }

    static boolean on(Context c, String id) {
        for (String[] p : parts(id)) {
            String now = Prefs.get(c, p[0], p[2]);
            if (p[0].startsWith("routine_") ? now.equals("-1") : !now.equals(p[1])) return false;   // a routine counts at whatever time it was moved to
        }
        return true;
    }

    static void set(Context c, String id, boolean want) {
        if (want) {
            StringBuilder before = new StringBuilder();
            for (String[] p : parts(id)) before.append(p[0]).append('=').append(Prefs.get(c, p[0], p[2])).append(';');
            Prefs.put(c, "recipe_" + id, before.toString());
            for (String[] p : parts(id)) if (!p[0].startsWith("routine_") || Prefs.get(c, p[0], p[2]).equals("-1")) Prefs.put(c, p[0], p[1]);
        } else {
            java.util.Map<String, String> before = new java.util.HashMap<>();
            for (String one : Prefs.get(c, "recipe_" + id, "").split(";")) {
                int at = one.indexOf('=');
                if (at > 0) before.put(one.substring(0, at), one.substring(at + 1));
            }
            for (String[] p : parts(id)) {
                String was = before.get(p[0]);
                Prefs.put(c, p[0], was == null || was.equals(p[1]) && !p[1].equals(p[2]) ? p[2] : was);
            }
            Prefs.put(c, "recipe_" + id, "");
        }
        Routines.schedule(c);
        Atmosphere.changed(c);   // also applies the dimming and tells the home to rebuild
    }
}
