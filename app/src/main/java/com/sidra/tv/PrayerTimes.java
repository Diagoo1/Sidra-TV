package com.sidra.tv;

import java.time.LocalDate;

/** Prayer times by astronomy (Umm al-Qura: Fajr 18.5°, Isha 90 min after Maghrib), pure arithmetic, no I/O. Hours are local clock hours of the place. */
final class PrayerTimes {
    private PrayerTimes() { }

    static final double MECCA_LAT = 21.4225, MECCA_LNG = 39.8262, MECCA_TZ = 3;
    /** Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha */
    static final int FAJR = 0, SUNRISE = 1, DHUHR = 2, ASR = 3, MAGHRIB = 4, ISHA = 5;

    static double[] compute(LocalDate day, double lat, double lng, double tz) { return compute(day, lat, lng, tz, 18.5, 0, 90); }

    /** isha: an angle below the horizon, or 0 to use ishaMin minutes after Maghrib */
    static double[] compute(LocalDate day, double lat, double lng, double tz, double fajrAngle, double ishaAngle, double ishaMin) { return compute(day, lat, lng, tz, fajrAngle, ishaAngle, ishaMin, 1); }

    /** asr: the shadow's length beyond noon, in the thing's own heights: 1 for most schools, 2 for the Hanafi */
    static double[] compute(LocalDate day, double lat, double lng, double tz, double fajrAngle, double ishaAngle, double ishaMin, int asr) {
        double d = day.toEpochDay() + 2440587.5 + 0.5 - 2451545.0;
        double g = rad(357.529 + 0.98560028 * d);
        double q = 280.459 + 0.98564736 * d;
        double L = rad(q + 1.915 * Math.sin(g) + 0.020 * Math.sin(2 * g));
        double e = rad(23.439 - 0.00000036 * d);
        double ra = Math.toDegrees(Math.atan2(Math.cos(e) * Math.sin(L), Math.cos(L))) / 15;
        double decl = Math.asin(Math.sin(e) * Math.sin(L));
        double eqt = fix(q, 360) / 15 - fix(ra, 24);
        if (eqt > 12) eqt -= 24; else if (eqt < -12) eqt += 24;
        double noon = 12 + tz - lng / 15 - eqt;
        double la = rad(lat);
        double asrAngle = Math.atan(1 / (asr + Math.tan(Math.abs(la - decl))));
        double maghrib = noon + t(0.833, la, decl);
        double[] r = new double[6];
        r[FAJR] = noon - t(fajrAngle, la, decl);
        r[SUNRISE] = noon - t(0.833, la, decl);
        r[DHUHR] = noon + 1.0 / 60;   // a minute after the sun's peak
        r[ASR] = noon + Math.toDegrees(Math.acos((Math.sin(asrAngle) - Math.sin(la) * Math.sin(decl)) / (Math.cos(la) * Math.cos(decl)))) / 15;
        r[MAGHRIB] = maghrib;
        r[ISHA] = ishaAngle > 0 ? noon + t(ishaAngle, la, decl) : maghrib + ishaMin / 60.0;
        return r;
    }

    private static double t(double angleDeg, double la, double decl) {
        double a = rad(angleDeg);
        double x = (-Math.sin(a) - Math.sin(la) * Math.sin(decl)) / (Math.cos(la) * Math.cos(decl));
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, x)))) / 15;
    }

    private static double rad(double deg) { return Math.toRadians(deg); }
    private static double fix(double v, double m) { v = v % m; return v < 0 ? v + m : v; }
}
