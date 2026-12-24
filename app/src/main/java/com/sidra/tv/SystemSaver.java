package com.sidra.tv;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

/**
 * Sidra as the television's own screen saver. Android itself then watches the remote and what is playing, in every app, and starts it:
 * no accessibility service, nothing of Sidra's running behind the apps, and a playing video is never covered because the player holds
 * the screen. Many televisions have no page to choose a screen saver on, so it is written straight into the settings, which needs the
 * right TV setup gives (WRITE_SECURE_SETTINGS). What was there before is kept, and put back when it is switched off.
 */
final class SystemSaver {
    private static final String ON = "screensaver_enabled", WHO = "screensaver_components", IDLE = "screensaver_activate_on_sleep",
            SLEEP = "sleep_timeout";   // how long after the last press the TV goes to sleep, screen saver or not
    private static final String[] KEYS = {ON, WHO, IDLE, SLEEP};

    private SystemSaver() { }

    private static SharedPreferences note(Context c) { return c.getSharedPreferences("sidra_saver", Context.MODE_PRIVATE); }
    private static String me(Context c) { return c.getPackageName() + "/" + SidraDream.class.getName(); }

    /** chosen as the TV's screen saver, whatever its time-out */
    static boolean chosen(Context c) {
        try {
            ContentResolver r = c.getContentResolver();
            String who = Settings.Secure.getString(r, WHO);
            return who != null && java.util.Arrays.asList(who.split(",")).contains(me(c))
                    && !"0".equals(Settings.Secure.getString(r, ON)) && !"0".equals(Settings.Secure.getString(r, IDLE));
        } catch (SecurityException hidden) { return note(c).getBoolean("on", false); }
    }

    /** chosen, and starting after the time set in Sidra: then it does the whole job, and Sidra's own timers stay out of its way */
    static boolean full(Context c) {
        int after = SaverSettings.afterMins(c);
        return after > 0 && chosen(c) && Settings.System.getInt(c.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, 0) == after * 60_000;
    }

    /** true if it is now the TV's screen saver */
    static boolean turnOn(Context c) {
        int after = SaverSettings.afterMins(c);
        if (after == 0 || !AdDns.allowed(c)) return false;
        try {
            ContentResolver r = c.getContentResolver();
            if (!note(c).contains("off_time")) {
                SharedPreferences.Editor e = note(c).edit();
                for (String k : KEYS) {
                    String v = null;
                    try { v = Settings.Secure.getString(r, k); } catch (SecurityException ignored) { }
                    if (k.equals(WHO) && me(c).equals(v)) v = null;
                    e.putString(k, v);
                }
                e.putInt("off_time", Settings.System.getInt(r, Settings.System.SCREEN_OFF_TIMEOUT, 600_000)).apply();
            }
            Settings.Secure.putString(r, WHO, me(c));
            Settings.Secure.putString(r, ON, "1");
            Settings.Secure.putString(r, IDLE, "1");
            Settings.System.putInt(r, Settings.System.SCREEN_OFF_TIMEOUT, after * 60_000);
            Settings.Secure.putString(r, SLEEP, sleep(c));
            note(c).edit().putBoolean("on", true).apply();
            return full(c);
        } catch (RuntimeException e) { return false; }
    }

    /** the TV's settings as they were before Sidra */
    static void turnOff(Context c) {
        if (!AdDns.allowed(c)) return;
        try {
            ContentResolver r = c.getContentResolver();
            SharedPreferences n = note(c);
            String who = n.getString(WHO, null);
            if (who == null) try { who = Settings.Secure.getString(r, "screensaver_default_component"); } catch (SecurityException ignored) { }
            Settings.Secure.putString(r, WHO, who == null ? "" : who);
            Settings.Secure.putString(r, ON, n.getString(ON, "1"));
            Settings.Secure.putString(r, IDLE, n.getString(IDLE, "1"));
            Settings.Secure.putString(r, SLEEP, n.getString(SLEEP, "-1"));
            if (n.contains("off_time")) Settings.System.putInt(r, Settings.System.SCREEN_OFF_TIMEOUT, n.getInt("off_time", 600_000));
            n.edit().clear().apply();
        } catch (RuntimeException ignored) { }
    }

    /**
     * How long after the last press the TV goes to sleep: the wait, the screen saver, and a minute over. With the adhan on it is left as
     * the owner had it: a sleeping TV plays the adhan to a dark, silent panel, and some do not wake for it at all. The screen saver then
     * only goes dark.
     */
    private static String sleep(Context c) {
        int run = SaverSettings.runMins(c);
        return run == 0 || PrayerAlarm.enabled(c) ? note(c).getString(SLEEP, "-1") : "" + (SaverSettings.afterMins(c) + run + 1) * 60_000;
    }

    /**
     * The screen saver has gone dark. Android counts to sleep all over again from that moment, so the count is made short for now: as
     * short as the wait before the screen saver, the least it takes. settle() puts it back, when the dream stops or the home next opens.
     */
    static void hurry(Context c) {
        if (PrayerAlarm.enabled(c) || !full(c) || !AdDns.allowed(c)) return;
        try { Settings.Secure.putString(c.getContentResolver(), SLEEP, "" + SaverSettings.afterMins(c) * 60_000); } catch (RuntimeException ignored) { }
    }

    /** the sleep time as it should be: after the dark, and whenever the adhan is switched on or off */
    static void settle(Context c) {
        if (!note(c).getBoolean("on", false) || !AdDns.allowed(c)) return;
        try {
            ContentResolver r = c.getContentResolver();
            String now = null, right = sleep(c);
            try { now = Settings.Secure.getString(r, SLEEP); } catch (SecurityException ignored) { }
            if (!right.equals(now)) Settings.Secure.putString(r, SLEEP, right);
        } catch (RuntimeException ignored) { }
    }

    /** either time was changed in Sidra, on the TV or from the phone */
    static void timeChanged(Context c) {
        if (!note(c).getBoolean("on", false)) return;
        if (SaverSettings.afterMins(c) == 0) turnOff(c); else turnOn(c);
    }
}
