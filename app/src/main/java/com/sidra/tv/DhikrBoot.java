package com.sidra.tv;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** After a reboot or an update: set the next dhikr alarm, if it is on. */
public class DhikrBoot extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { DhikrAlarm.schedule(c); Messages.reschedule(c); }
}
