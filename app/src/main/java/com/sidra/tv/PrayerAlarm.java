package com.sidra.tv;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * The prayer reminder costs nothing while it is off or waiting: there is no running service, only one exact alarm for the next
 * prayer the user asked to be told about. The alarm wakes {@link PrayerReceiver}, which shows the banner and sets the next alarm.
 */
final class PrayerAlarm {
    private PrayerAlarm() { }

    /** Fajr, Dhuhr, Asr, Maghrib, Isha: indexes in the six-slot arrays of {@link PrayerTimes} */
    static final int[] SLOTS = {0, 2, 3, 4, 5};
    static final String[] KEYS = {"alert_fajr", "alert_dhuhr", "alert_asr", "alert_maghrib", "alert_isha"};
    static final String[] AR = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};
    static final String[] EN = {"Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"};

    static final int SUHOOR_MIN = 30;

    /** while something else plays: banner without sound (false), or no banner at all (true) */
    static boolean hideOverMedia(Context c) { return Prefs.get(c, "alert_media", "silent").equals("hide"); }
    static boolean enabled(Context c) { return Prefs.get(c, "alert_on", "0").equals("1"); }
    static int seconds(Context c) { try { return Integer.parseInt(Prefs.get(c, "alert_secs", "15")); } catch (NumberFormatException e) { return 15; } }
    /** 0 silent, 1 short tone, 2 the adhan */
    static int soundMode(Context c) { try { return Integer.parseInt(Prefs.get(c, "alert_sound", "1")); } catch (NumberFormatException e) { return 1; } }
    /** the voices kept in the app. Fajr has its own recording (with «الصلاة خير من النوم») for Makkah, Egypt and Madinah */
    static final String[] VOICES_AR = {"المدينة المنورة", "الحرم المكي", "مصر", "المسجد الأقصى", "عُمان"};
    static final String[] VOICES_EN = {"Madinah", "Makkah", "Egypt", "Al-Aqsa", "Oman"};
    static int voice(Context c) { try { return Math.max(0, Math.min(4, Integer.parseInt(Prefs.get(c, "adhan_voice", "0")))); } catch (NumberFormatException e) { return 0; } }
    /** the full adhan, or the short one: the reminder recording (about 20 seconds) */
    static boolean shortAdhan(Context c) { return Prefs.get(c, "adhan_len", "full").equals("short"); }
    static int adhanRes(Context c, int prayer) {
        if (shortAdhan(c)) return R.raw.adhan_madinah_short;
        boolean fajr = prayer == 0;
        switch (voice(c)) {
            case 2: return fajr ? R.raw.adhan_egypt_fajr : R.raw.adhan_egypt;
            case 3: return fajr ? R.raw.adhan_makkah_fajr : R.raw.adhan_aqsa;
            case 4: return fajr ? R.raw.adhan_makkah_fajr : R.raw.adhan_oman;
            case 1: return fajr ? R.raw.adhan_makkah_fajr : R.raw.adhan_makkah;
            default: return fajr ? R.raw.adhan_makkah_fajr : R.raw.adhan_madinah;
        }
    }
    static boolean prayerOn(Context c, int i) { return Prefs.get(c, KEYS[i], "1").equals("1"); }

    /** minutes from the adhan to the iqama, as the home's banner uses */
    static int iqamaMinutes(int i) { return i == 3 ? 10 : 20; }

    private static PendingIntent intent(Context c, int prayer, long at) {
        Intent i = new Intent(c, PrayerReceiver.class).setAction("com.sidra.tv.PRAYER").putExtra("prayer", prayer).putExtra("at", at);
        return PendingIntent.getBroadcast(c, 77, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** sets the one alarm for the next wanted prayer, or cancels it when the reminder is off */
    static void schedule(Context c) {
        Context app = c.getApplicationContext();
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        am.cancel(intent(app, 0, 0));
        if (!enabled(app)) return;
        ZoneId zone = ZoneId.of(Place.city(app).zone);
        ZonedDateTime now = ZonedDateTime.now(zone);
        LocalDate day = now.toLocalDate();
        long best = Long.MAX_VALUE;
        int bestK = -1;
        for (int add = 0; add < 3; add++) {
            LocalDate d = day.plusDays(add);
            double[] t = Place.times(app, d);
            long base = d.atStartOfDay(zone).toInstant().toEpochMilli();
            for (int k = 0; k < 6; k++) {
                double h;
                if (k == 5) { if (!Modes.ramadan(app, d) || !Modes.suhoorAlert(app) || !prayerOn(app, 0)) continue; h = t[SLOTS[0]] - SUHOOR_MIN / 60.0; }
                else { if (!prayerOn(app, k)) continue; h = t[SLOTS[k]]; }
                long at = base + Math.round(h * 3600_000.0);
                if (at > System.currentTimeMillis() + 1000 && at < best) { best = at; bestK = k; }
            }
            if (bestK >= 0) break;
        }
        if (bestK < 0) return;
        PendingIntent pi = intent(app, bestK, best);
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best, pi);
            else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best, pi);
        } catch (SecurityException e) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best, pi); }
    }

}
