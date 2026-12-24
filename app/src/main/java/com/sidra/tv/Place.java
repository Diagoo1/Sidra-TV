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
        int maghribMin;   // some authorities call Maghrib a few minutes after sunset
        Method maghrib(int minutes) { maghribMin = minutes; return this; }
        Method(String ar, String en, double fajr, double isha, double ishaMin, String note) { this.ar = ar; this.en = en; this.fajr = fajr; this.isha = isha; this.ishaMin = ishaMin; this.note = note; }
    }

    static final int UMM = 0, MWL = 1, EGYPT = 2, KARACHI = 3, ISNA = 4,
            DUBAI = 5, KUWAIT = 6, QATAR = 7, JORDAN = 8, TUNISIA = 9, ALGERIA = 10, MOROCCO = 11, TURKEY = 12, MALAYSIA = 13, INDONESIA = 14;
    // the chosen method is stored by its place in this list: new ones go at the end
    static final Method[] METHODS = {
        new Method("أم القرى", "Umm al-Qura", 18.5, 0, 90, "Fajr 18.5°, Isha 90 min after Maghrib"),
        new Method("رابطة العالم الإسلامي", "Muslim World League", 18, 17, 0, "Fajr 18°, Isha 17°"),
        new Method("الهيئة المصرية العامة للمساحة", "Egyptian General Authority", 19.5, 17.5, 0, "Fajr 19.5°, Isha 17.5°"),
        new Method("جامعة العلوم الإسلامية بكراتشي", "University of Islamic Sciences, Karachi", 18, 18, 0, "Fajr 18°, Isha 18°"),
        new Method("أمريكا الشمالية (ISNA)", "North America (ISNA)", 15, 15, 0, "Fajr 15°, Isha 15°"),
        new Method("دبي", "Dubai", 18.2, 18.2, 0, "Fajr 18.2°, Isha 18.2°").maghrib(3),
        new Method("الكويت", "Kuwait", 18, 17.5, 0, "Fajr 18°, Isha 17.5°"),
        new Method("قطر", "Qatar", 18, 0, 90, "Fajr 18°, Isha 90 min after Maghrib"),
        new Method("وزارة الأوقاف الأردنية", "Jordan, Ministry of Awqaf", 18, 18, 0, "Fajr 18°, Isha 18°").maghrib(5),
        new Method("تونس", "Tunisia", 18, 18, 0, "Fajr 18°, Isha 18°"),
        new Method("الجزائر", "Algeria", 18, 17, 0, "Fajr 18°, Isha 17°"),
        new Method("المغرب", "Morocco", 19, 17, 0, "Fajr 19°, Isha 17°").maghrib(5),
        new Method("رئاسة الشؤون الدينية التركية", "Turkey, Diyanet", 18, 17, 0, "Fajr 18°, Isha 17°").maghrib(7),
        new Method("ماليزيا", "Malaysia, JAKIM", 20, 18, 0, "Fajr 20°, Isha 18°"),
        new Method("وزارة الشؤون الدينية الإندونيسية", "Indonesia, Kemenag", 20, 18, 0, "Fajr 20°, Isha 18°"),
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
        new City("dubai", "دبي", "Dubai", 25.2048, 55.2708, "Asia/Dubai", DUBAI),
        new City("abudhabi", "أبوظبي", "Abu Dhabi", 24.4539, 54.3773, "Asia/Dubai", DUBAI),
        new City("doha", "الدوحة", "Doha", 25.2854, 51.5310, "Asia/Qatar", QATAR),
        new City("kuwait", "الكويت", "Kuwait City", 29.3759, 47.9774, "Asia/Kuwait", KUWAIT),
        new City("manama", "المنامة", "Manama", 26.2285, 50.5860, "Asia/Bahrain", UMM),
        new City("muscat", "مسقط", "Muscat", 23.5880, 58.3829, "Asia/Muscat", UMM),
        new City("amman", "عمّان", "Amman", 31.9454, 35.9284, "Asia/Amman", JORDAN),
        new City("jerusalem", "القدس", "Jerusalem", 31.7683, 35.2137, "Asia/Jerusalem", MWL),
        new City("beirut", "بيروت", "Beirut", 33.8938, 35.5018, "Asia/Beirut", MWL),
        new City("damascus", "دمشق", "Damascus", 33.5138, 36.2765, "Asia/Damascus", MWL),
        new City("baghdad", "بغداد", "Baghdad", 33.3152, 44.3661, "Asia/Baghdad", MWL),
        new City("sanaa", "صنعاء", "Sanaa", 15.3694, 44.1910, "Asia/Aden", UMM),
        new City("khartoum", "الخرطوم", "Khartoum", 15.5007, 32.5599, "Africa/Khartoum", EGYPT),
        new City("tripoli", "طرابلس", "Tripoli", 32.8872, 13.1913, "Africa/Tripoli", MWL),
        new City("tunis", "تونس", "Tunis", 36.8065, 10.1815, "Africa/Tunis", TUNISIA),
        new City("algiers", "الجزائر", "Algiers", 36.7538, 3.0588, "Africa/Algiers", ALGERIA),
        new City("rabat", "الرباط", "Rabat", 34.0209, -6.8416, "Africa/Casablanca", MOROCCO),
        new City("casablanca", "الدار البيضاء", "Casablanca", 33.5731, -7.5898, "Africa/Casablanca", MOROCCO),
        new City("istanbul", "إسطنبول", "Istanbul", 41.0082, 28.9784, "Europe/Istanbul", TURKEY),
        new City("london", "لندن", "London", 51.5072, -0.1276, "Europe/London", MWL),
        new City("paris", "باريس", "Paris", 48.8566, 2.3522, "Europe/Paris", MWL),
        new City("newyork", "نيويورك", "New York", 40.7128, -74.0060, "America/New_York", ISNA),
        new City("toronto", "تورنتو", "Toronto", 43.6532, -79.3832, "America/Toronto", ISNA),
        new City("karachi", "كراتشي", "Karachi", 24.8607, 67.0011, "Asia/Karachi", KARACHI),
        new City("kl", "كوالالمبور", "Kuala Lumpur", 3.1390, 101.6869, "Asia/Kuala_Lumpur", MALAYSIA),
        new City("jakarta", "جاكرتا", "Jakarta", -6.2088, 106.8456, "Asia/Jakarta", INDONESIA),
    };

    static int cityIndex(Context c) {
        String id = Prefs.get(c, "city", "");
        // nothing chosen yet: the country the TV's own clock is set to, not Makkah for everyone
        String zone = TimeZone.getDefault().getID();
        for (int i = 0; i < CITIES.length; i++) if (id.isEmpty() ? CITIES[i].zone.equals(zone) : CITIES[i].id.equals(id)) return i;
        return 0;
    }

    /** a chosen city, or the person's own coordinates on the TV's own clock */
    static City city(Context c) {
        if (!custom(c)) return CITIES[cityIndex(c)];
        double lat = number(c, "lat"), lng = number(c, "lng");
        // a city found by search carries its name, country and time zone; typed coordinates have none
        String ar = Prefs.get(c, "city_ar", ""), en = Prefs.get(c, "city_en", ""), zone = Prefs.get(c, "city_zone", ""), cc = Prefs.get(c, "city_cc", "");
        return new City("custom:" + lat + "," + lng, ar.isEmpty() ? "موقعي" : ar, en.isEmpty() ? "My location" : en, lat, lng,
                zone.isEmpty() ? TimeZone.getDefault().getID() : Cities.zone(zone), cc.isEmpty() ? MWL : Cities.method(cc));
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

    /** the person's own angles, stored as the word "custom" and never as a place in the list */
    static final int CUSTOM = -1;
    /** angles are kept in tenths of a degree, so 18.5° is 185 */
    static final int ANGLE_MIN = 100, ANGLE_MAX = 220, ISHA_MIN = 30, ISHA_MAX = 150;

    static boolean customMethod(Context c) { return Prefs.get(c, "method", "auto").equals("custom"); }
    static int fajrAngle(Context c) { return Prefs.number(c, "angle_fajr", 180, ANGLE_MIN, ANGLE_MAX); }
    static int ishaAngle(Context c) { return Prefs.number(c, "angle_isha", 170, ANGLE_MIN, ANGLE_MAX); }
    static int ishaMinutes(Context c) { return Prefs.number(c, "isha_min", 90, ISHA_MIN, ISHA_MAX); }
    static boolean ishaByMinutes(Context c) { return Prefs.get(c, "isha_by", "angle").equals("min"); }

    /** turns the person's own angles on; the first time they start from the method in use, so Fajr and Isha do not jump */
    static void useCustom(Context c) {
        if (customMethod(c)) return;
        if (Prefs.get(c, "angle_fajr", "").isEmpty()) {
            Method m = method(c);
            Prefs.put(c, "angle_fajr", "" + Math.round(m.fajr * 10));
            Prefs.put(c, "isha_by", m.isha > 0 ? "angle" : "min");
            if (m.isha > 0) Prefs.put(c, "angle_isha", "" + Math.round(m.isha * 10));
            else Prefs.put(c, "isha_min", "" + Math.round(m.ishaMin));
        }
        Prefs.put(c, "method", "custom");
    }

    static String degrees(int tenths) { return tenths / 10 + (tenths % 10 == 0 ? "" : "." + tenths % 10) + "°"; }

    /** the method in use: one of the list, or the person's own angles */
    static Method method(Context c) {
        if (!customMethod(c)) return METHODS[methodIndex(c)];
        boolean min = ishaByMinutes(c);
        return new Method("زوايا مخصصة", "Custom angles", fajrAngle(c) / 10.0, min ? 0 : ishaAngle(c) / 10.0, min ? ishaMinutes(c) : 0,
                L.ar(c) ? L.digits(c, "الفجر " + degrees(fajrAngle(c)) + "، العشاء " + (min ? "بعد المغرب بـ " + ishaMinutes(c) + " دقيقة" : degrees(ishaAngle(c))))
                        : "Fajr " + degrees(fajrAngle(c)) + ", Isha " + (min ? ishaMinutes(c) + " min after Maghrib" : degrees(ishaAngle(c))));
    }

    static int methodIndex(Context c) {
        if (customMethod(c)) return CUSTOM;
        String m = Prefs.get(c, "method", "auto");
        if (!m.equals("auto")) try { return Math.max(0, Math.min(METHODS.length - 1, Integer.parseInt(m))); } catch (NumberFormatException ignored) { }
        return city(c).method;
    }

    static String name(Context c) { City k = city(c); return L.ar(c) ? k.ar : k.en; }

    static Calendar calendar(Context c) { return Calendar.getInstance(TimeZone.getTimeZone(city(c).zone)); }

    // Jumu'ah at an hour the mosque keeps, as in much of Europe: one hour for winter time and one for summer time
    static final int JUMUA_MIN = 11 * 60 + 30, JUMUA_MAX = 15 * 60 + 30;   // minutes of the day
    static boolean fixedJumua(Context c) { return Prefs.get(c, "jumua_on", "0").equals("1"); }
    static int jumua(Context c, boolean summer) { return Prefs.number(c, summer ? "jumua_summer" : "jumua_winter", summer ? 14 * 60 : 13 * 60, JUMUA_MIN, JUMUA_MAX); }

    private static boolean summerTime(ZoneId zone, LocalDate day) { return zone.getRules().isDaylightSavings(day.atTime(12, 0).atZone(zone).toInstant()); }

    /** whether the city's clock changes between winter and summer; where it does not, the winter hour serves all year */
    static boolean clockChanges(Context c) {
        ZoneId zone = ZoneId.of(city(c).zone);
        int year = LocalDate.now(zone).getYear();
        return summerTime(zone, LocalDate.of(year, 1, 1)) != summerTime(zone, LocalDate.of(year, 7, 1));
    }

    /** Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha for that day, as local clock hours of the city; on a Friday the noon slot is Jumu'ah */
    static double[] times(Context c, LocalDate day) {
        double[] t = worked(c, day);
        if (fixedJumua(c) && day.getDayOfWeek() == java.time.DayOfWeek.FRIDAY)
            // never past Asr: in a northern winter that comes early, and the day's prayers must stay in order
            t[PrayerTimes.DHUHR] = Math.min(jumua(c, clockChanges(c) && summerTime(ZoneId.of(city(c).zone), day)) / 60.0, t[PrayerTimes.ASR] - 0.25);
        return t;
    }

    /** the same, as worked out from the sun: Dhuhr even on a Friday */
    static double[] worked(Context c, LocalDate day) {
        City k = city(c);
        Method m = method(c);
        double tz = ZoneId.of(k.zone).getRules().getOffset(day.atTime(12, 0).atZone(ZoneId.of(k.zone)).toInstant()).getTotalSeconds() / 3600.0;
        double ishaMin = m.ishaMin;
        // Umm al-Qura puts Isha two hours after Maghrib through Ramadan
        if (methodIndex(c) == UMM && java.time.chrono.HijrahDate.from(day.plusDays(Dates.hijriShift(c))).get(java.time.temporal.ChronoField.MONTH_OF_YEAR) == 9) ishaMin = 120;
        double[] t = PrayerTimes.compute(day, k.lat, k.lng, tz, m.fajr, m.isha, ishaMin, hanafi(c) ? 2 : 1);
        t[PrayerTimes.MAGHRIB] += m.maghribMin / 60.0;
        for (int i = 0; i < t.length; i++) t[i] += shift(c, i) / 60.0;
        return t;
    }
}
