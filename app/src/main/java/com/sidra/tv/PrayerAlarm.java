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
    static boolean hideOverMedia(Context c) { return media(c).equals("hide"); }
    /** "pause", "silent" or "hide"; until chosen, the full screen pauses and the banner stays quiet */
    static String media(Context c) { return Prefs.get(c, "alert_media", fullScreen(c) ? "pause" : "silent"); }

    // the reminder before the adhan and the iqama's each have their own sound and banner time
    private static String own(int kind) { return kind == BEFORE ? "alert_pre" : "alert_iqama"; }
    /** "jazi", "short", "tone" or "off" */
    static String reminderSound(Context c, int kind) { return Prefs.get(c, own(kind) + "_sound", soundMode(c) == 0 ? "off" : jazi(c) ? "jazi" : "short"); }
    static int bannerSeconds(Context c, int kind) {
        if (kind == ADHAN) return seconds(c);
        try { return Integer.parseInt(Prefs.get(c, own(kind) + "_secs", String.valueOf(seconds(c)))); } catch (NumberFormatException e) { return 15; }
    }
    /** minutes from the adhan to the iqama's reminder: the owner's own number, or the usual one */
    static int iqamaAfter(Context c, int prayer) {
        try { int m = Integer.parseInt(Prefs.get(c, "alert_iqama_min", "0")); return m > 0 ? m : iqamaMinutes(prayer); }
        catch (NumberFormatException e) { return iqamaMinutes(prayer); }
    }
    static boolean enabled(Context c) { return Prefs.get(c, "alert_on", "0").equals("1"); }
    static int seconds(Context c) { try { return Integer.parseInt(Prefs.get(c, "alert_secs", "15")); } catch (NumberFormatException e) { return 15; } }
    /** 0 silent, 1 short tone, 2 the adhan */
    static int soundMode(Context c) { try { return Integer.parseInt(Prefs.get(c, "alert_sound", "1")); } catch (NumberFormatException e) { return 1; } }
    /** the voices kept in the app. Fajr has its own recording (with «الصلاة خير من النوم») for Makkah, Egypt and Madinah */
    static final String[] VOICES_AR = {"المدينة المنورة", "الحرم المكي", "مصر", "المسجد الأقصى", "عُمان"};
    static final String[] VOICES_EN = {"Madinah", "Makkah", "Egypt", "Al-Aqsa", "Oman"};
    static int voice(Context c) { try { return Math.max(0, Math.min(4, Integer.parseInt(Prefs.get(c, "adhan_voice", "0")))); } catch (NumberFormatException e) { return 0; } }
    /** at the adhan: the whole screen, instead of the banner at its top */
    static boolean fullScreen(Context c) { return Prefs.get(c, "alert_style", "banner").equals("full"); }
    /** a reminder this many minutes before the adhan; 0 = none */
    static int preMinutes(Context c) { try { return Integer.parseInt(Prefs.get(c, "alert_pre", "0")); } catch (NumberFormatException e) { return 0; } }
    /** a second reminder when the iqama is due */
    static boolean iqamaAlert(Context c) { return Prefs.get(c, "alert_iqama", "0").equals("1"); }
    /** what an alarm is for */
    static final int ADHAN = 0, BEFORE = 1, IQAMA = 2;
    /** the two reminder recordings: Muhammad Jazi's «حي على الصلاة», and the short call */
    static boolean jazi(Context c) { return Prefs.get(c, "reminder_voice", "jazi").equals("jazi"); }
    static int reminderRes(Context c) { return jazi(c) ? R.raw.reminder_jazi : R.raw.adhan_madinah_short; }
    /** the full adhan, or the short one: the reminder recording (about 20 seconds) */
    static boolean shortAdhan(Context c) { return Prefs.get(c, "adhan_len", "full").equals("short"); }
    static int adhanRes(Context c, int prayer) {
        if (shortAdhan(c)) return reminderRes(c);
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

    static PendingIntent intent(Context c, int prayer, long at, int kind) {   // also the test hook
        Intent i = new Intent(c, PrayerReceiver.class).setAction("com.sidra.tv.PRAYER").putExtra("prayer", prayer).putExtra("at", at).putExtra("kind", kind);
        return PendingIntent.getBroadcast(c, 77, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** sets the one alarm for the next wanted prayer, or cancels it when the reminder is off */
    /** rings the real alarm half a minute from now. Returns what would stop it from showing, or null. */
    static String test(Context c, boolean ar) {
        if (!enabled(c)) return ar ? "التنبيه متوقف. فعّله أولاً." : "The prayer reminder is off.";
        if (!android.provider.Settings.canDrawOverlays(c)) return ar ? "ينقص صلاحية «العرض فوق التطبيقات». من «إعداد تلفزيوني»." : "The display-over-apps permission is missing (TV setup).";
        if (Build.VERSION.SDK_INT >= 31 && !((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).canScheduleExactAlarms()) return ar ? "ينقص إذن المنبّه الدقيق." : "The exact-alarm permission is missing.";
        if (Scenes.hush(c) != 0) return ar ? "وضع عدم الإزعاج مفعّل الآن." : "Do not disturb is on.";
        Prefs.put(c, "alert_test", String.valueOf(System.currentTimeMillis() + 30_000L));
        schedule(c);
        return null;
    }

    static void schedule(Context c) {
        Context app = c.getApplicationContext();
        SystemSaver.settle(app);   // whether the TV may go to sleep depends on the adhan
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        am.cancel(intent(app, 0, 0, ADHAN));
        if (!enabled(app)) return;
        ZoneId zone = ZoneId.of(Place.city(app).zone);
        ZonedDateTime now = ZonedDateTime.now(zone);
        LocalDate day = now.toLocalDate();
        long best = Long.MAX_VALUE;
        int bestK = -1, bestKind = ADHAN;
        for (int add = 0; add < 3; add++) {
            LocalDate d = day.plusDays(add);
            double[] t = Place.times(app, d);
            long base = d.atStartOfDay(zone).toInstant().toEpochMilli();
            for (int k = 0; k < 6; k++) {
                double h;
                if (k == 5) { if (!Modes.ramadan(app, d) || !Modes.suhoorAlert(app) || !prayerOn(app, 0)) continue; h = t[SLOTS[0]] - SUHOOR_MIN / 60.0; }
                else { if (!prayerOn(app, k)) continue; h = t[SLOTS[k]]; }
                long adhan = base + Math.round(h * 3600_000.0);
                for (int kind = ADHAN; kind <= IQAMA; kind++) {
                    if (kind != ADHAN && k == 5) continue;
                    if (kind == BEFORE && preMinutes(app) == 0 || kind == IQAMA && !iqamaAlert(app)) continue;
                    long at = adhan + (kind == BEFORE ? -preMinutes(app) : kind == IQAMA ? iqamaAfter(app, k) : 0) * 60_000L;
                    if (at > System.currentTimeMillis() + 1000 && at < best) { best = at; bestK = k; bestKind = kind; }
                }
            }
            if (bestK >= 0) break;
        }
        // «جرّب الأذان»: kept as one more time to ring, so it survives the TV closing us in between
        long test = 0;
        try { test = Long.parseLong(Prefs.get(app, "alert_test", "0")); } catch (NumberFormatException ignored) { }
        if (test > System.currentTimeMillis() + 1000 && test < best) { best = test; bestKind = ADHAN; if (bestK < 0 || bestK == 5) bestK = 1; }
        if (bestK < 0) return;
        PendingIntent pi = intent(app, bestK, best, bestKind);
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best, pi);
            else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best, pi);
        } catch (SecurityException e) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best, pi); }
    }

}
