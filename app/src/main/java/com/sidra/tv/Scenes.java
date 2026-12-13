package com.sidra.tv;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.Toast;

import java.util.List;

/**
 * One press that sets several things at once. Sleep and Quran start something; Cinema and Guests are states that stay on until they
 * are pressed again (Cinema also ends by itself, so reminders are never left off by mistake).
 */
final class Scenes {
    private Scenes() { }

    static final long CINEMA_LASTS = 3 * 60 * 60_000L;

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("sidra_scenes", Context.MODE_PRIVATE); }

    static boolean cinema(Context c) {
        long left = sp(c).getLong("cinema_until", 0) - System.currentTimeMillis();
        return left > 0 && left <= CINEMA_LASTS;   // a clock that was set back must not stretch it
    }

    /** do not disturb: 0 when off, otherwise the number of hours chosen (1 or 2). It silences the dhikr and prayer pop-ups */
    static int hush(Context c) {
        int hours = sp(c).getInt("hush_hours", 0);
        long left = sp(c).getLong("hush_until", 0) - System.currentTimeMillis();
        return left > 0 && left <= hours * 60 * 60_000L ? hours : 0;
    }

    static void setHush(Context c, int hours) {
        sp(c).edit().putInt("hush_hours", hours).putLong("hush_until", System.currentTimeMillis() + hours * 60 * 60_000L).apply();
    }

    static boolean guests(Context c) { return sp(c).getBoolean("guests", false); }

    /** the apps the manager leaves for guests; none by default */
    static java.util.Set<String> guestApps(Context c) {
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        for (String s : sp(c).getString("guest_apps", "").split(",")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    static void setGuestApp(Context c, String pkg, boolean on) {
        java.util.Set<String> all = guestApps(c);
        if (on) all.add(pkg); else all.remove(pkg);
        sp(c).edit().putString("guest_apps", android.text.TextUtils.join(",", all)).apply();
        Prefs.bump(c);
    }

    static void setCinema(Context c, boolean on) {
        sp(c).edit().putLong("cinema_until", on ? System.currentTimeMillis() + CINEMA_LASTS : 0).apply();
        if (on) QuranPlayer.stop(c);
    }

    static void setGuests(Context c, boolean on) {
        sp(c).edit().putBoolean("guests", on).commit();
        Prefs.bump(c);
    }

    /** straight into a calm sleep session, with the length and sound chosen there last time */
    static void sleep(Context c) {
        c.startActivity(new Intent(c, SleepActivity.class).putExtra("now", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    /** the chosen reciter from where he stopped (a Quran station if none was chosen), over the screensaver */
    static void quran(Context c) {
        if (!Prefs.get(c, "reciter_server", "").isEmpty()) {
            int surah = 1;
            try { surah = Math.max(1, Math.min(114, Integer.parseInt(Prefs.get(c, "surah", "1")))); } catch (NumberFormatException ignored) { }
            QuranPlayer.start(c, surah);
        } else {
            List<Reciters.Station> all = Reciters.stations(c);
            if (all.isEmpty()) {
                Toast.makeText(c, L.ar(c) ? "اختر قارئاً من الإعدادات أولاً" : "Choose a reciter in the settings first", Toast.LENGTH_LONG).show();
                return;
            }
            Reciters.Station pick = all.get(0);
            for (Reciters.Station s : all) if (s.name.equals(Prefs.get(c, "saver_station", ""))) pick = s;
            QuranPlayer.radio(c, pick.name, pick.url);
        }
        c.startActivity(new Intent(c, SaverPreview.class).putExtra("quiet", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
