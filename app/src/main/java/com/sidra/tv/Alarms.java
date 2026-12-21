package com.sidra.tv;

import android.content.Context;
import android.util.Log;

/**
 * Some televisions force stop the home screen when another app opens, and that takes every alarm with it. They are all set again
 * whenever the process starts, whatever stopped it. One that fell due while it was gone is not rung late, except a phone message.
 */
final class Alarms {
    private Alarms() { }

    static void restore(Context c) {
        final Context app = c.getApplicationContext();
        // the phone remote and the floating cards stop with the process too, and are wanted while the other app is in front
        one("phone", () -> { if (Prefs.get(app, "phone", "0").equals("1") && !PhoneService.running) PhoneService.start(app); });
        one("floating cards", () -> FloatingCardsService.sync(app));
        new Thread(() -> {
            // Home is built again after such a stop: the fonts and the Hijri calendar are a tenth of a second it need not wait for
            one("fonts", () -> { Fonts.light(app); Fonts.regular(app); Fonts.medium(app); Fonts.bold(app); Fonts.quran(app); });
            one("calendar", () -> Dates.hijri(app, java.util.Calendar.getInstance()));
            one("prayer", () -> PrayerAlarm.schedule(app));
            one("dhikr", () -> DhikrAlarm.restore(app));
            one("routines", () -> Routines.schedule(app));
            one("messages", () -> Messages.reschedule(app));
        }, "sidra-alarms").start();
    }

    /** one that fails must not take the others, or the home screen, down with it */
    private static void one(String name, Runnable set) {
        try { set.run(); Log.i("Sidra", "restored: " + name); }
        catch (RuntimeException e) { Log.w("Sidra", "not restored: " + name, e); }
    }
}
