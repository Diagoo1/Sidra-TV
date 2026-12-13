package com.sidra.tv;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * «عقل سِدرة»: the one place that says, when something is about to happen, whether it happens now, later or not at all, and that
 * keeps Sidra's own sounds out of the way of the prayer. It does nothing by itself: no service, no timer of its own, no watching.
 * The engines ask it. Each rule reads: when this event, if this is so, do that.
 */
final class Brain {
    private Brain() { }

    static final String PRAYER = "prayer", DHIKR = "dhikr", MESSAGE = "message", SCREEN = "routine", QUIET = "quiet";
    static final int RUN = 0, LATER = 1, DROP = 2;

    /** a sound of Sidra's own that can step aside and come back */
    interface Voice { void hold(); void back(); }

    private static final class Rule {
        final String when, name; final Predicate<Context> condition; final int then;
        Rule(String when, String name, Predicate<Context> condition, int then) { this.when = when; this.name = name; this.condition = condition; this.then = then; }
    }

    /** the first rule of an event whose condition holds decides; none holding means it runs */
    private static final Rule[] RULES = {
            new Rule(PRAYER, "quiet-hours", c -> Scenes.hush(c) != 0, DROP),
            new Rule(DHIKR, "cinema", Scenes::cinema, DROP),
            new Rule(DHIKR, "quiet-hours", c -> Scenes.hush(c) != 0, DROP),
            new Rule(DHIKR, "prayer-now", c -> praying(), DROP),
            new Rule(DHIKR, "sleeping", c -> Brain.asleep, DROP),
            new Rule(MESSAGE, "prayer-now", c -> praying(), LATER),
            new Rule(MESSAGE, "sleeping", c -> Brain.asleep, LATER),
            new Rule(SCREEN, "screen-off", c -> !((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isInteractive(), DROP),
            new Rule(SCREEN, "cinema", Scenes::cinema, DROP),
            new Rule(SCREEN, "guests", Scenes::guests, DROP),
            new Rule(SCREEN, "sleeping", c -> Brain.asleep, DROP),
            new Rule(SCREEN, "prayer-now", c -> praying(), LATER),
            new Rule(QUIET, "screen-off", c -> !((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isInteractive(), DROP),
            new Rule(QUIET, "cinema", Scenes::cinema, DROP),
            new Rule(QUIET, "guests", Scenes::guests, DROP),
    };

    static int decide(Context c, String event) {
        for (Rule r : RULES)
            if (r.when.equals(event) && r.condition.test(c)) {
                note(c, event, r.then == LATER ? "later" : "drop", r.name);
                return r.then;
            }
        note(c, event, "run", "-");
        return RUN;
    }

    // ---------- the sessions ----------

    /** a prayer notice that was never closed cannot hold the house for ever */
    private static final long PRAYER_MOST = 8 * 60_000L, WAITING_MOST = 6 * 60 * 60_000L;

    private static long prayerUntil;
    private static boolean soundHeld;
    static volatile boolean asleep;
    private static final List<Voice> voices = new ArrayList<>();
    private static final List<Object[]> waiting = new ArrayList<>();   // {asked at, Runnable}
    private static Handler main;
    private static Context app;
    private static final Runnable late = () -> prayerOver(app);

    private static Handler main() { if (main == null) main = new Handler(Looper.getMainLooper()); return main; }

    static boolean praying() { return android.os.SystemClock.elapsedRealtime() < prayerUntil; }

    /** the adhan or a prayer reminder is on the screen; with 'hold', Sidra's own sounds stop until it is over */
    static void prayer(Context c, boolean hold) {
        app = c.getApplicationContext();
        prayerUntil = android.os.SystemClock.elapsedRealtime() + PRAYER_MOST;
        main().removeCallbacks(late);
        main().postDelayed(late, PRAYER_MOST);
        if (!hold || soundHeld) return;
        soundHeld = true;
        for (Voice v : new ArrayList<>(voices)) v.hold();
        QuranPlayer.hold(app);
        note(app, PRAYER, "sound-held", "voices=" + voices.size() + (QuranPlayer.held ? "+quran" : ""));
    }

    /** safe to call more than once */
    static void prayerOver(Context c) {
        if (prayerUntil == 0) return;
        prayerUntil = 0;
        main().removeCallbacks(late);
        if (soundHeld) {
            soundHeld = false;
            for (Voice v : new ArrayList<>(voices)) v.back();
            note(c, PRAYER, "sound-back", QuranPlayer.back(c) ? "quran resumed" : "quran left as it is");
        }
        flush(c);
    }

    static void voice(Voice v) {
        if (!voices.contains(v)) voices.add(v);
        if (soundHeld) v.hold();
    }

    static void silent(Voice v) { voices.remove(v); }

    static void sleeping(Context c, boolean on) {
        if (asleep == on) return;
        asleep = on;
        note(c, "sleep", on ? "start" : "end", "-");
        if (!on) flush(c);
    }

    /** kept until the prayer or the sleep is over; in memory only, so words are never written down */
    static void later(Runnable r) {
        if (waiting.size() < 10) waiting.add(new Object[] {android.os.SystemClock.elapsedRealtime(), r});
    }

    private static void flush(Context c) {
        if (praying() || asleep || waiting.isEmpty()) return;
        List<Object[]> due = new ArrayList<>(waiting);
        waiting.clear();
        long gap = 0;
        for (Object[] w : due) {
            if (android.os.SystemClock.elapsedRealtime() - (Long) w[0] > WAITING_MOST) continue;
            main().postDelayed((Runnable) w[1], 1500 + gap);
            gap += (Messages.SECONDS + 2) * 1000L;   // one after the other, never on top of each other
        }
        note(c, MESSAGE, "delivered", "count=" + due.size());
    }

    /** another person took the remote: nothing of the previous one's carries over */
    static void profileChanged(Context c) {
        Routines.schedule(c);
        DhikrAlarm.schedule(c);
        PrayerAlarm.schedule(c);
        note(c, "profile", "changed", "alarms reset");
    }

    // ---------- the journal ----------

    private static final int KEPT = 60;

    private static SharedPreferences journalFile(Context c) { return c.getSharedPreferences("sidra_journal", Context.MODE_PRIVATE); }

    /** the latest sixty decisions: what, which way and why. Never a name, a message or anything a person wrote */
    static void note(Context c, String event, String decision, String why) {
        String line = new java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.US).format(new java.util.Date()) + " " + event + " " + decision + " " + why;
        String[] old = journalFile(c).getString("lines", "").split("\n");
        StringBuilder s = new StringBuilder(line);
        for (int i = 0; i < old.length && i < KEPT - 1; i++) if (!old[i].isEmpty()) s.append('\n').append(old[i]);
        journalFile(c).edit().putString("lines", s.toString()).apply();
    }

    static String journal(Context c) { return journalFile(c).getString("lines", ""); }
}
