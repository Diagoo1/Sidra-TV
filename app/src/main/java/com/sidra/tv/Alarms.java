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
        new Thread(() -> {
            one("prayer", () -> PrayerAlarm.schedule(app));
            one("dhikr", () -> DhikrAlarm.restore(app));
            one("routines", () -> Routines.schedule(app));
            one("messages", () -> Messages.reschedule(app));
        }, "sidra-alarms").start();
    }

    /** one that fails must not take the others, or the home screen, down with it */
    private static void one(String name, Runnable set) {
        try { set.run(); Log.i("Sidra", "alarms restored: " + name); }
        catch (RuntimeException e) { Log.w("Sidra", "alarms not restored: " + name, e); }
    }
}
