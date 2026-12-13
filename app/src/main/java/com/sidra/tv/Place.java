package com.sidra.tv;

import android.content.Context;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Calendar;
import java.util.TimeZone;

/** The city the times are worked out for, and the method used: both chosen in settings, kept per profile. */
final class Place {
    private Place() { }

    static final class City {
        final String id, ar, en, zone;
        final double lat, lng;
        final int method;   // the method that city's authorities use
        City(String id, String ar, String en, double lat, double lng, String zone, int method) { this.id = id; this.ar = ar; this.en = en; this.lat = lat; this.lng = lng; this.zone = zone; this.method = method; }
    }

    static final class Method {
        final String ar, en, note;
        final double fajr, isha, ishaMin;   // isha = 0: a fixed number of minutes after Maghrib
        Method(String ar, String en, double fajr, double isha, double ishaMin, String note) { this.ar = ar; this.en = en; this.fajr = fajr; this.isha = isha; this.ishaMin = ishaMin; this.note = note; }
    }

    static final int UMM = 0, MWL = 1, EGYPT = 2, KARACHI = 3, ISNA = 4;
    static final Method[] METHODS = {
        new Method("أم القرى", "Umm al-Qura", 18.5, 0, 90, "Fajr 18.5°, Isha 90 min after Maghrib"),
        new Method("رابطة العالم الإسلامي", "Muslim World League", 18, 17, 0, "Fajr 18°, Isha 17°"),
        new Method("الهيئة المصرية العامة للمساحة", "Egyptian General Authority", 19.5, 17.5, 0, "Fajr 19.5°, Isha 17.5°"),
        new Method("جامعة العلوم الإسلامية بكراتشي", "University of Islamic Sciences, Karachi", 18, 18, 0, "Fajr 18°, Isha 18°"),
        new Method("أمريكا الشمالية (ISNA)", "North America (ISNA)", 15, 15, 0, "Fajr 15°, Isha 15°"),
    };

    static final City[] CITIES = {
        new City("makkah", "مكة المكرمة", "Makkah", 21.4225, 39.8262, "Asia/Riyadh", UMM),
        new City("madinah", "المدينة المنورة", "Madinah", 24.4709, 39.6122, "Asia/Riyadh", UMM),
        new City("riyadh", "الرياض", "Riyadh", 24.7136, 46.6753, "Asia/Riyadh", UMM),
        new City("jeddah", "جدة", "Jeddah", 21.4858, 39.1925, "Asia/Riyadh", UMM),
        new City("dammam", "الدمام", "Dammam", 26.4207, 50.0888, "Asia/Riyadh", UMM),
        new City("cairo", "القاهرة", "Cairo", 30.0444, 31.2357, "Africa/Cairo", EGYPT),
        new City("alex", "الإسكندرية", "Alexandria", 31.2001, 29.9187, "Africa/Cairo", EGYPT),
        new City("aswan", "أسوان", "Aswan", 24.0889, 32.8998, "Africa/Cairo", EGYPT),
        new City("dubai", "دبي", "Dubai", 25.2048, 55.2708, "Asia/Dubai", UMM),
        new City("abudhabi", "أبوظبي", "Abu Dhabi", 24.4539, 54.3773, "Asia/Dubai", UMM),
        new City("doha", "الدوحة", "Doha", 25.2854, 51.5310, "Asia/Qatar", UMM),
        new City("kuwait", "الكويت", "Kuwait City", 29.3759, 47.9774, "Asia/Kuwait", UMM),
        new City("manama", "المنامة", "Manama", 26.2285, 50.5860, "Asia/Bahrain", UMM),
        new City("muscat", "مسقط", "Muscat", 23.5880, 58.3829, "Asia/Muscat", UMM),
        new City("amman", "عمّان", "Amman", 31.9454, 35.9284, "Asia/Amman", MWL),
        new City("jerusalem", "القدس", "Jerusalem", 31.7683, 35.2137, "Asia/Jerusalem", MWL),
        new City("beirut", "بيروت", "Beirut", 33.8938, 35.5018, "Asia/Beirut", MWL),
        new City("damascus", "دمشق", "Damascus", 33.5138, 36.2765, "Asia/Damascus", MWL),
        new City("baghdad", "بغداد", "Baghdad", 33.3152, 44.3661, "Asia/Baghdad", MWL),
        new City("sanaa", "صنعاء", "Sanaa", 15.3694, 44.1910, "Asia/Aden", UMM),
        new City("khartoum", "الخرطوم", "Khartoum", 15.5007, 32.5599, "Africa/Khartoum", EGYPT),
        new City("tripoli", "طرابلس", "Tripoli", 32.8872, 13.1913, "Africa/Tripoli", MWL),
        new City("tunis", "تونس", "Tunis", 36.8065, 10.1815, "Africa/Tunis", MWL),
        new City("algiers", "الجزائر", "Algiers", 36.7538, 3.0588, "Africa/Algiers", MWL),
        new City("rabat", "الرباط", "Rabat", 34.0209, -6.8416, "Africa/Casablanca", MWL),
        new City("casablanca", "الدار البيضاء", "Casablanca", 33.5731, -7.5898, "Africa/Casablanca", MWL),
        new City("istanbul", "إسطنبول", "Istanbul", 41.0082, 28.9784, "Europe/Istanbul", MWL),
        new City("london", "لندن", "London", 51.5072, -0.1276, "Europe/London", MWL),
        new City("paris", "باريس", "Paris", 48.8566, 2.3522, "Europe/Paris", MWL),
        new City("newyork", "نيويورك", "New York", 40.7128, -74.0060, "America/New_York", ISNA),
        new City("toronto", "تورنتو", "Toronto", 43.6532, -79.3832, "America/Toronto", ISNA),
        new City("karachi", "كراتشي", "Karachi", 24.8607, 67.0011, "Asia/Karachi", KARACHI),
        new City("kl", "كوالالمبور", "Kuala Lumpur", 3.1390, 101.6869, "Asia/Kuala_Lumpur", MWL),
        new City("jakarta", "جاكرتا", "Jakarta", -6.2088, 106.8456, "Asia/Jakarta", MWL),
    };

    static int cityIndex(Context c) {
        String id = Prefs.get(c, "city", "makkah");
        for (int i = 0; i < CITIES.length; i++) if (CITIES[i].id.equals(id)) return i;
        return 0;
    }

    /** a chosen city, or the person's own coordinates on the TV's own clock */
    static City city(Context c) {
        if (!custom(c)) return CITIES[cityIndex(c)];
        double lat = number(c, "lat"), lng = number(c, "lng");
        return new City("custom:" + lat + "," + lng, "موقعي", "My location", lat, lng, TimeZone.getDefault().getID(), MWL);
    }

    static boolean custom(Context c) { return Prefs.get(c, "city", "makkah").equals("custom"); }

    private static double number(Context c, String key) {
        try { return Double.parseDouble(Prefs.get(c, key, "0")); } catch (NumberFormatException e) { return 0; }
    }

    static boolean hanafi(Context c) { return Prefs.get(c, "asr", "1").equals("2"); }

    /** minutes the person adds to or takes from one of the six times */
    static int shift(Context c, int which) { return Prefs.number(c, "adj_" + which, 0, -30, 30); }

    /** "auto" means the method of the city's own authorities */
    static boolean autoMethod(Context c) { return Prefs.get(c, "method", "auto").equals("auto"); }

    static int methodIndex(Context c) {
        String m = Prefs.get(c, "method", "auto");
        if (!m.equals("auto")) try { return Math.max(0, Math.min(METHODS.length - 1, Integer.parseInt(m))); } catch (NumberFormatException ignored) { }
        return city(c).method;
    }

    static String name(Context c) { City k = city(c); return L.ar(c) ? k.ar : k.en; }

    static Calendar calendar(Context c) { return Calendar.getInstance(TimeZone.getTimeZone(city(c).zone)); }

    /** Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha for that day, as local clock hours of the city */
    static double[] times(Context c, LocalDate day) {
        City k = city(c);
        Method m = METHODS[methodIndex(c)];
        double tz = ZoneId.of(k.zone).getRules().getOffset(day.atTime(12, 0).atZone(ZoneId.of(k.zone)).toInstant()).getTotalSeconds() / 3600.0;
        double[] t = PrayerTimes.compute(day, k.lat, k.lng, tz, m.fajr, m.isha, m.ishaMin, hanafi(c) ? 2 : 1);
        for (int i = 0; i < t.length; i++) t[i] += shift(c, i) / 60.0;
        return t;
    }
}
