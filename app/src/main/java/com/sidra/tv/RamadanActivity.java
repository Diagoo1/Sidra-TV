package com.sidra.tv;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;
import java.time.temporal.ChronoUnit;
import java.util.Calendar;

/** Ramadan on one page: what is left until iftar or suhoor (or until the month), and the whole month's timetable. */
public class RamadanActivity extends AddonPage {
    private final Handler main = new Handler(Looper.getMainLooper());
    private TextView count;
    private String shown;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            paintCount();
            main.postDelayed(this, 20_000);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LocalDate today = Modes.today(this);
        HijrahDate h = HijrahDate.from(today.plusDays(Dates.hijriShift(this)));
        int year = h.get(ChronoField.YEAR), month = h.get(ChronoField.MONTH_OF_YEAR);
        if (month > 9) year++;
        HijrahDate first = HijrahDate.of(year, 9, 1);
        LocalDate from = LocalDate.from(first).minusDays(Dates.hijriShift(this));
        int days = first.lengthOfMonth();

        shown = signature();
        title(t("إمساكية رمضان " + year, "Ramadan " + year + " timetable"), null);

        // where and how the times are worked out, both one press from changing, and what is left
        LinearLayout bar = row();
        TextView where = button(t("المدينة: ", "City: ") + Place.name(this), false, () -> open("city"));
        Place.Method m = Place.METHODS[Place.methodIndex(this)];
        TextView how = button(t("طريقة الحساب: " + m.ar, "Method: " + m.en), false, () -> open("method"));
        count = text("", 30, 0xFFFFFFFF, Fonts.bold(this));
        count.setPadding(px(34), 0, px(34), px(4));
        android.graphics.drawable.GradientDrawable lit = Glass.fill(0x1AFFFFFF, px(40));
        lit.setStroke(Math.max(1, px(2)), 0x8CFFFFFF);
        count.setBackground(lit);
        for (TextView v : new TextView[] {where, how, count}) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, px(76));
            l.setMargins(px(10), 0, px(10), 0);
            bar.addView(v, l);
        }
        add(bar, -1, -2, 24);

        LinearLayout tables = row();
        tables.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        int half = (days + 1) / 2;
        for (int side = 0; side < 2; side++) {
            LinearLayout sheet = new LinearLayout(this);
            sheet.setOrientation(LinearLayout.VERTICAL);
            sheet.setBackground(Glass.fill(SettingsLook.GLASS, px(34)));
            sheet.setPadding(px(16), px(16), px(16), px(16));
            sheet.addView(line(new String[] {t("رمضان", "Day"), t("الموافق", "Date"), t("الفجر (الإمساك)", "Fajr"), t("المغرب (الإفطار)", "Iftar")}, true, false, 0));
            for (int i = side * half; i < Math.min(days, (side + 1) * half); i++) {
                LocalDate d = from.plusDays(i);
                double[] times = Place.times(this, d);
                java.util.Locale in = ar ? new java.util.Locale("ar") : java.util.Locale.US;
                sheet.addView(line(new String[] {
                        String.valueOf(i + 1),
                        d.format(java.time.format.DateTimeFormatter.ofPattern(ar ? "EEEE d MMMM" : "EEE d MMM", in)),
                        Dates.hm(this, times[PrayerTimes.FAJR]),
                        Dates.hm(this, times[PrayerTimes.MAGHRIB])}, false, d.equals(today), i));
            }
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(850), -2);
            l.setMargins(px(14), 0, px(14), 0);
            tables.addView(sheet, l);
        }
        add(tables, -1, -2, 26);
        add(text(t("حسب توقيت " + Place.name(this) + ". أول الشهر بتقويم أم القرى وقد يختلف بيوم حسب رؤية الهلال، وراجع المواعيد مع مسجدك",
                "For " + Place.name(this) + ". The first day follows Umm al-Qura and may differ with the moon sighting; check the times with your mosque"),
                19, 0x99FFFFFF, Fonts.medium(this)), -2, -2, 14);
        where.requestFocus();
    }

    private void open(String page) { startActivity(new android.content.Intent(this, SettingsActivity.class).putExtra("page", page)); }

    private String signature() { return Place.city(this).id + "/" + Place.methodIndex(this) + "/" + Dates.hijriShift(this); }

    @Override protected void onRestart() {
        super.onRestart();
        if (!signature().equals(shown)) recreate();
    }

    /** a row of the table: a heading band, then rows banded in turn, the last ten nights a little brighter, today in white */
    private LinearLayout line(String[] cells, boolean heading, boolean today, int index) {
        LinearLayout r = row();
        int band = heading ? 0x33FFFFFF : today ? 0xFFFFFFFF : index >= 20 ? (index % 2 == 0 ? 0x2BFFFFFF : 0x1FFFFFFF) : index % 2 == 0 ? 0x14FFFFFF : 0;
        r.setBackground(Glass.fill(band, px(16)));
        float[] widths = {0.75f, 1.7f, 1.35f, 1.35f};
        for (int i = 0; i < cells.length; i++) {
            boolean time = i > 1;
            TextView v = text(cells[i], heading ? 20 : time ? 25 : 22, today ? SettingsLook.INK : heading ? 0xE6FFFFFF : time ? 0xFFFFFFFF : 0xD9FFFFFF,
                    heading || today || time || i == 0 ? Fonts.bold(this) : Fonts.medium(this));
            v.setSingleLine(true);
            r.addView(v, new LinearLayout.LayoutParams(0, -1, widths[i]));
        }
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, px(heading ? 48 : 41));
        if (heading) l.bottomMargin = px(6);
        r.setLayoutParams(l);
        return r;
    }

    /** to the iftar while the fast is on, to the Fajr at night, and before the month to its first day */
    private void paintCount() {
        LocalDate today = Modes.today(this);
        if (!Modes.ramadan(this, today)) {
            HijrahDate h = HijrahDate.from(today.plusDays(Dates.hijriShift(this)));
            int year = h.get(ChronoField.YEAR) + (h.get(ChronoField.MONTH_OF_YEAR) > 9 ? 1 : 0);
            long left = ChronoUnit.DAYS.between(today.plusDays(Dates.hijriShift(this)), LocalDate.from(HijrahDate.of(year, 9, 1)));
            count.setText(L.digits(this, ar ? "باقي على الشهر " + (left == 1 ? "يوم واحد" : left == 2 ? "يومان" : left <= 10 ? left + " أيام" : left + " يوماً")
                    : left + (left == 1 ? " day" : " days") + " to go"));
            return;
        }
        Calendar now = Place.calendar(this);
        double at = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0;
        double[] times = Place.times(this, today);
        boolean fasting = at >= times[PrayerTimes.FAJR] && at < times[PrayerTimes.MAGHRIB];
        double until = fasting ? times[PrayerTimes.MAGHRIB]
                : at < times[PrayerTimes.FAJR] ? times[PrayerTimes.FAJR]
                : Place.times(this, today.plusDays(1))[PrayerTimes.FAJR] + 24;
        int mins = Math.max(0, (int) Math.round((until - at) * 60));
        count.setText(L.digits(this, (fasting ? t("باقي على الإفطار ", "Iftar in ") : t("باقي على الإمساك ", "Fajr in ")) + String.format(java.util.Locale.US, "%d:%02d", mins / 60, mins % 60)));
    }

    @Override protected void onResume() {
        super.onResume();
        tick.run();
    }

    @Override protected void onPause() {
        main.removeCallbacks(tick);
        super.onPause();
    }
}
