package com.sidra.tv;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;

import java.util.Calendar;

/**
 * Daily routines: at a chosen time Sidra opens the adhkar, starts the Quran or a calm sleep, or keeps quiet for an hour. All are off
 * until chosen. One alarm for the nearest one, nothing running in between, and nothing happens while the screen is off.
 */
public class Routines extends BroadcastReceiver {
    static final String[] KINDS = {"morning", "evening", "quran", "sleep", "quiet"};
    static final int STEP = 15;

    /** the quarter of the day it starts at, 0..95, or -1 while off */
    static int at(Context c, String kind) {
        try { return Integer.parseInt(Prefs.get(c, "routine_" + kind, "-1")); } catch (NumberFormatException e) { return -1; }
    }

    static void set(Context c, String kind, int quarter) {
        Prefs.put(c, "routine_" + kind, String.valueOf(quarter));
        schedule(c);
    }

    static PendingIntent intent(Context c, String kind, long at) {
        Intent i = new Intent(c, Routines.class).setAction("com.sidra.tv.ROUTINE").putExtra("kind", kind).putExtra("at", at);
        return PendingIntent.getBroadcast(c, 41, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** the ones that each take over the screen or the sound, first come first: only one of them can start at a time */
    private static final String[] SCREENS = {"morning", "evening", "quran", "sleep"};
    private static final int LATER = 15;

    /** the next time a routine's chosen quarter comes round */
    private static long next(int quarter, long now) {
        Calendar t = Calendar.getInstance();   // the time the television shows
        t.set(Calendar.HOUR_OF_DAY, quarter * STEP / 60);
        t.set(Calendar.MINUTE, quarter * STEP % 60);
        t.set(Calendar.SECOND, 0);
        t.set(Calendar.MILLISECOND, 0);
        if (t.getTimeInMillis() <= now + 1000) t.add(Calendar.DAY_OF_MONTH, 1);
        return t.getTimeInMillis();
    }

    /** those put off because another one had the screen: kind to the time it comes back */
    private static java.util.Map<String, Long> waiting(Context c, long now) {
        java.util.Map<String, Long> out = new java.util.LinkedHashMap<>();
        for (String one : Prefs.get(c, "routine_wait", "").split(";")) {
            String[] p = one.split("@");
            if (p.length != 2) continue;
            try { long at = Long.parseLong(p[1]); if (at > now + 1000 && (at(c, p[0]) >= 0 || mine(c, p[0]))) out.put(p[0], at); } catch (NumberFormatException ignored) { }
        }
        return out;
    }

    /** a routine put off may belong to a rule of the person's own, not to the routine of that name */
    private static boolean mine(Context c, String kind) {
        for (MyRules.One r : MyRules.all(c)) if (r.does.equals(kind)) return true;
        return false;
    }

    private static void keep(Context c, java.util.Map<String, Long> waits) {
        StringBuilder s = new StringBuilder();
        for (java.util.Map.Entry<String, Long> e : waits.entrySet()) s.append(e.getKey()).append('@').append(e.getValue()).append(';');
        Prefs.put(c, "routine_wait", s.toString());
    }

    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(intent(c, "", 0));
        long now = System.currentTimeMillis(), best = Long.MAX_VALUE;
        java.util.Map<String, Long> due = waiting(c, now);
        for (String kind : KINDS) {
            int q = at(c, kind);
            if (q < 0) continue;
            long t = next(q, now);
            if (!due.containsKey(kind) || t < due.get(kind)) due.put(kind, t);
        }
        java.util.List<MyRules.One> mine = MyRules.all(c);
        for (int i = 0; i < mine.size(); i++) {
            long t = MyRules.next(mine.get(i), now);
            if (t != Long.MAX_VALUE) due.put("my" + i, t);
        }
        for (long t : due.values()) best = Math.min(best, t);
        if (due.isEmpty()) return;
        // every routine of that minute rides the one alarm: two at the same time are both honoured
        StringBuilder kinds = new StringBuilder();
        for (java.util.Map.Entry<String, Long> e : due.entrySet()) if (e.getValue() - best < 60_000L) kinds.append(kinds.length() == 0 ? "" : ",").append(e.getKey());
        PendingIntent pi = intent(c, kinds.toString(), best);
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best, pi);
        else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best, pi);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String kind = i.getStringExtra("kind");
        boolean due = kind != null && Math.abs(System.currentTimeMillis() - i.getLongExtra("at", 0)) < 3 * 60_000L;
        if (due) run(c, expand(c, kind.split(",")));
        schedule(c);
        FloatingCardsService.sync(c);
    }

    /** a rule of the person's own does what its routine does */
    private static java.util.List<String> expand(Context c, String[] kinds) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String k : kinds) {
            String does = MyRules.is(k) ? MyRules.does(c, k) : k;
            if (does != null && !out.contains(does)) out.add(does);
        }
        return out;
    }

    /** quiet is only a setting; of the screens one starts now and the others come later; the brain says whether and when */
    private static void run(Context c, java.util.List<String> kinds) {
        try {
            if (kinds.contains("quiet") && Brain.decide(c, Brain.QUIET) == Brain.RUN) Scenes.setHush(c, 1);
            if (java.util.Collections.disjoint(kinds, java.util.Arrays.asList(SCREENS))) return;
            if (!Settings.canDrawOverlays(c)) { Brain.note(c, Brain.SCREEN, "failed", "no-overlay-permission"); return; }
            int decision = Brain.decide(c, Brain.SCREEN);
            if (decision == Brain.DROP) return;
            if (decision == Brain.LATER) {
                java.util.Map<String, Long> waits = waiting(c, System.currentTimeMillis());
                for (String k : SCREENS) if (kinds.contains(k)) waits.put(k, System.currentTimeMillis() + 5 * 60_000L);
                keep(c, waits);
                return;
            }
            String first = null;
            java.util.Map<String, Long> waits = waiting(c, System.currentTimeMillis());
            for (String k : SCREENS) {
                if (!kinds.contains(k)) continue;
                if (first == null) first = k;
                // morning and evening adhkar are the same page: once is enough
                else if (!(isAdhkar(first) && isAdhkar(k))) waits.put(k, System.currentTimeMillis() + LATER * 60_000L);
            }
            keep(c, waits);
            if (first == null) return;
            if (first.equals("quran") && (QuranPlayer.active() || IbtihalPlayer.active())) Brain.note(c, Brain.SCREEN, "drop", "quran: something is already playing");
            else if (first.equals("quran")) Scenes.quran(c);
            else if (first.equals("sleep")) Scenes.sleep(c);
            else c.startActivity(new Intent(c, AdhkarActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) { Brain.note(c, Brain.SCREEN, "failed", e.getClass().getSimpleName()); }
    }

    private static boolean isAdhkar(String kind) { return kind.equals("morning") || kind.equals("evening"); }
}
