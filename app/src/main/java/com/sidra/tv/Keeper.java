package com.sidra.tv;

import android.service.notification.NotificationListenerService;

/**
 * Some sets force-stop Sidra when a video app comes to the front, which wipes its alarms. The system itself brings an
 * allowed notification listener back, so this is where the alarms are set again. It reads no notification.
 */
public class Keeper extends NotificationListenerService {
    /** whether the person (or TV setup) has allowed it */
    static boolean allowed(android.content.Context c) {
        String on = android.provider.Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return on != null && on.contains(c.getPackageName() + "/");
    }

    @Override public void onListenerConnected() {
        PrayerAlarm.schedule(this);
        DhikrAlarm.restore(this);
    }
}
