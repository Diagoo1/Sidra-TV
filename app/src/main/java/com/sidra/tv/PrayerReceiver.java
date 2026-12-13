package com.sidra.tv;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** The alarm, a reboot, an update or a clock change: show the banner if it is due, then set the next alarm. */
public class PrayerReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (!PrayerAlarm.enabled(c)) { PrayerAlarm.schedule(c); return; }
        if ("com.sidra.tv.PRAYER".equals(i.getAction())) {
            long at = i.getLongExtra("at", 0);
            if (at != 0 && Math.abs(System.currentTimeMillis() - at) < 3 * 60_000L && Brain.decide(c, Brain.PRAYER) == Brain.RUN) {   // not a late echo, e.g. after the box was off
                try { c.startForegroundService(new Intent(c, PrayerBanner.class).putExtra("prayer", i.getIntExtra("prayer", 0)).putExtra("kind", i.getIntExtra("kind", 0))); } catch (RuntimeException ignored) { }
            }
        }
        PrayerAlarm.schedule(c);
    }
}
