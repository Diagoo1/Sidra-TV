package com.sidra.tv;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;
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

    private static PendingIntent intent(Context c, String kind, long at) {
        Intent i = new Intent(c, Routines.class).setAction("com.sidra.tv.ROUTINE").putExtra("kind", kind).putExtra("at", at);
        return PendingIntent.getBroadcast(c, 41, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(intent(c, "", 0));
        long now = System.currentTimeMillis(), best = Long.MAX_VALUE;
        String which = null;
        for (String kind : KINDS) {
            int q = at(c, kind);
            if (q < 0) continue;
            Calendar t = Calendar.getInstance();   // the time the television shows
            t.set(Calendar.HOUR_OF_DAY, q * STEP / 60);
            t.set(Calendar.MINUTE, q * STEP % 60);
            t.set(Calendar.SECOND, 0);
            t.set(Calendar.MILLISECOND, 0);
            if (t.getTimeInMillis() <= now + 1000) t.add(Calendar.DAY_OF_MONTH, 1);
            if (t.getTimeInMillis() < best) { best = t.getTimeInMillis(); which = kind; }
        }
        if (which == null) return;
        PendingIntent pi = intent(c, which, best);
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best, pi);
        else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best, pi);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String kind = i.getStringExtra("kind");
        boolean due = kind != null && Math.abs(System.currentTimeMillis() - i.getLongExtra("at", 0)) < 3 * 60_000L;
        if (due && ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isInteractive() && !Scenes.cinema(c) && !Scenes.guests(c)) run(c, kind);
        schedule(c);
    }

    private static void run(Context c, String kind) {
        try {
            if (kind.equals("quiet")) Scenes.setHush(c, 1);
            else if (!Settings.canDrawOverlays(c)) return;   // Android lets nothing open a screen from the background without it
            else if (kind.equals("quran")) Scenes.quran(c);
            else if (kind.equals("sleep")) Scenes.sleep(c);
            else c.startActivity(new Intent(c, AdhkarActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException ignored) { }
    }
}
