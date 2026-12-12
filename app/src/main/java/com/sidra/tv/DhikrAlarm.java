package com.sidra.tv;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

/**
 * The light reminders through the day: a short dhikr or a prayer on the Prophet, in a small notch at the top of the screen. One inexact alarm
 * at a time, nothing running between them, and nothing at all while it is off.
 */
final class DhikrAlarm {
    private DhikrAlarm() { }

    static final int[] EVERY = {15, 30, 60, 120, 180};
    static final int[] SECS = {4, 6, 8, 10};

    static boolean enabled(Context c) { return Prefs.get(c, "dhikr_on", "0").equals("1"); }
    static int every(Context c) { try { return Integer.parseInt(Prefs.get(c, "dhikr_every", "60")); } catch (NumberFormatException e) { return 60; } }
    static int seconds(Context c) { try { return Integer.parseInt(Prefs.get(c, "dhikr_secs", "6")); } catch (NumberFormatException e) { return 6; } }
    static boolean sound(Context c) { return Prefs.get(c, "dhikr_sound", "1").equals("1"); }
    static boolean salatOn(Context c) { return Prefs.get(c, "dhikr_salat", "1").equals("1"); }
    static boolean tasbeehOn(Context c) { return Prefs.get(c, "dhikr_tasbeeh", "1").equals("1"); }
    /** while something else plays: show the notch without a sound (false), or do not show it at all (true) */
    static boolean hideOverMedia(Context c) { return Prefs.get(c, "dhikr_media", "silent").equals("hide"); }

    static int next(int[] list, int now) {
        for (int i = 0; i < list.length; i++) if (list[i] == now) return list[(i + 1) % list.length];
        return list[0];
    }

    private static PendingIntent intent(Context c) {
        return PendingIntent.getBroadcast(c, 78, new Intent(c, DhikrReceiver.class).setAction("com.sidra.tv.DHIKR"), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void schedule(Context c) {
        Context app = c.getApplicationContext();
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        am.cancel(intent(app));
        if (!enabled(app)) return;
        set(app, am, System.currentTimeMillis() + every(app) * 60_000L);
    }

    static void set(Context app, AlarmManager am, long at) {   // also the test hook
        Prefs.put(app, "dhikr_next", String.valueOf(at));
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(app));
    }

    /** after a force stop: keep the time that was already counting, so opening a video does not push the reminder back */
    static void restore(Context c) {
        Context app = c.getApplicationContext();
        long at = 0, now = System.currentTimeMillis();
        try { at = Long.parseLong(Prefs.get(app, "dhikr_next", "0")); } catch (NumberFormatException ignored) { }
        if (!enabled(app) || at <= now || at > now + every(app) * 60_000L) { schedule(app); return; }
        set(app, (AlarmManager) app.getSystemService(Context.ALARM_SERVICE), at);
    }

    /** the lines: {kind (0 prayer on the Prophet, 1 dhikr), text}. The prayer plays one recording, the dhikr the other. */
    static String[][] lines(boolean ar) {
        return ar ? new String[][] {
            {"0", "اللهم صلِّ وسلِّم على نبينا محمد ﷺ"}, {"0", "صلّى الله عليه وسلّم"}, {"0", "اللهم صلِّ على محمد وعلى آل محمد"},
            {"1", "سبحان الله"}, {"1", "الحمد لله"}, {"1", "لا إله إلا الله"}, {"1", "الله أكبر"}, {"1", "سبحان الله وبحمده"},
            {"1", "سبحان الله العظيم"}, {"1", "لا حول ولا قوة إلا بالله"}, {"1", "أستغفر الله"}, {"1", "اذكر الله"}, {"1", "وحِّد الله"}
        } : new String[][] {
            {"0", "O Allah, send blessings upon our Prophet Muhammad ﷺ"}, {"0", "Peace and blessings be upon him ﷺ"},
            {"1", "Subhan Allah"}, {"1", "Alhamdulillah"}, {"1", "La ilaha illa Allah"}, {"1", "Allahu Akbar"}, {"1", "Subhan Allah wa bihamdih"},
            {"1", "Astaghfirullah"}, {"1", "Remember Allah"}, {"1", "La hawla wa la quwwata illa billah"}
        };
    }
}
