package com.sidra.tv;

import android.content.Context;

import java.time.LocalDate;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;
import java.util.Calendar;
import java.util.Locale;

/** Time and date lines: the clock, the Gregorian date and the Hijri one (Umm al-Qura). */
final class Dates {
    private Dates() { }

    private static final String[] HIJRI_AR = {"محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"};
    private static final String[] HIJRI_EN = {"Muharram", "Safar", "Rabi' I", "Rabi' II", "Jumada I", "Jumada II", "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"};
    private static final String[] DAYS_AR = {"الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};
    private static final String[] DAYS_EN = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
    private static final String[] MONTHS_AR = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};
    private static final String[] MONTHS_EN = {"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"};

    /** "8:01" and the period ("ص"/"م", "AM"/"PM"), 12-hour */
    /** 19:02 */
    /** the 24-hour clock, when the person chose it in settings (pref clock24) */
    static boolean h24(Context c) { return Prefs.get(c, "clock24", "0").equals("1"); }

    /** a time of day given in hours (13.5 = 1:30 pm), written the way the person chose: 1:30 م or 13:30 */
    static String hm(Context c, double h) {
        int total = (int) Math.round(h * 60), hh = (total / 60) % 24, mm = total % 60;
        boolean ar = L.ar(c);
        if (h24(c)) return L.digits(c, String.format(java.util.Locale.US, "%02d:%02d", hh, mm));
        int h12 = hh % 12 == 0 ? 12 : hh % 12;
        return L.digits(c, h12 + ":" + (mm < 10 ? "0" : "") + mm + (ar ? (hh < 12 ? " ص" : " م") : (hh < 12 ? " AM" : " PM")));
    }

    /** 7:02 م, or 19:02 */
    static String clockShort(Context c) {
        Calendar n = Calendar.getInstance();
        return hm(c, n.get(Calendar.HOUR_OF_DAY) + n.get(Calendar.MINUTE) / 60.0);
    }

    /** the big clock: the digits, and the period (empty in 24-hour) */
    static String[] clock(Context c, Calendar now) {
        int h = now.get(Calendar.HOUR_OF_DAY), m = now.get(Calendar.MINUTE);
        boolean ar = L.ar(c);
        if (h24(c)) return new String[] {L.digits(c, String.format(java.util.Locale.US, "%02d:%02d", h, m)), ""};
        int h12 = h % 12 == 0 ? 12 : h % 12;
        String t = h12 + ":" + (m < 10 ? "0" + m : String.valueOf(m));
        return new String[] {L.digits(c, t), h < 12 ? (ar ? "ص" : "AM") : (ar ? "م" : "PM")};
    }

    static String gregorian(Context c, Calendar now) {
        boolean ar = L.ar(c);
        String day = (ar ? DAYS_AR : DAYS_EN)[now.get(Calendar.DAY_OF_WEEK) - 1];
        String month = (ar ? MONTHS_AR : MONTHS_EN)[now.get(Calendar.MONTH)];
        return day + (ar ? "، " : ", ") + L.digits(c, now.get(Calendar.DAY_OF_MONTH) + " ") + month;
    }

    /** days added to the calculated Hijri date, where the sighting of the moon differs */
    static int hijriShift(Context c) { return Prefs.number(c, "hijri_adj", 0, -2, 2); }

    static String hijri(Context c, Calendar now) {
        LocalDate d = LocalDate.of(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
        HijrahDate h = HijrahDate.from(d.plusDays(hijriShift(c)));
        boolean ar = L.ar(c);
        String month = (ar ? HIJRI_AR : HIJRI_EN)[h.get(ChronoField.MONTH_OF_YEAR) - 1];
        return L.digits(c, h.get(ChronoField.DAY_OF_MONTH) + " ") + month + L.digits(c, " " + h.get(ChronoField.YEAR)) + (ar ? " هـ" : " AH");
    }

    /** which calendar leads wherever the date shows: the Hijri one, unless the person chose the Gregorian */
    static boolean gregFirst(Context c) { return Prefs.get(c, "date_first", "hijri").equals("greg"); }

    /** true when the person wants the two dates written alike, not the chosen one above the other */
    static boolean alike(Context c) { return Prefs.get(c, "date_weight", "main").equals("both"); }

    /** both dates, the chosen one first: it is the bold one, unless the two are to look alike */
    static CharSequence both(Context c, Calendar now, String between) {
        boolean g = gregFirst(c), same = alike(c);
        android.text.SpannableStringBuilder s = new android.text.SpannableStringBuilder(g ? gregorian(c, now) : hijri(c, now));
        s.setSpan(new FontSpan(Fonts.bold(c)), 0, s.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int cut = s.length();
        s.append(between).append(g ? hijri(c, now) : gregorian(c, now));
        s.setSpan(new FontSpan(same ? Fonts.bold(c) : Fonts.regular(c)), cut, s.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (!same) s.setSpan(new android.text.style.RelativeSizeSpan(0.82f), cut, s.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    static boolean morning(Calendar now) { return now.get(Calendar.HOUR_OF_DAY) < 12; }

    static Locale locale(Context c) { return new Locale(L.lang(c)); }
}
