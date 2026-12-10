package com.sidra.tv;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** The alarm, a reboot or an update: show the notch if it is the alarm, then set the next one. */
public class DhikrReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (!DhikrAlarm.enabled(c)) { DhikrAlarm.schedule(c); return; }
        if ("com.sidra.tv.DHIKR".equals(i.getAction()) && !Scenes.cinema(c) && Scenes.hush(c) == 0) {   // a film is on, or do not disturb: not now
            try { c.startForegroundService(new Intent(c, DhikrBanner.class)); } catch (RuntimeException ignored) { }
        }
        DhikrAlarm.schedule(c);
    }
}
