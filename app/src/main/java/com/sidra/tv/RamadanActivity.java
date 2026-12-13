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
    private TextView head, count;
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

        title(t("رمضان " + year, "Ramadan " + year), t("إمساكية " + Place.name(this), "Timetable for " + Place.name(this)));
        head = text("", 26, 0xD9FFFFFF, Fonts.medium(this));
        add(head, -2, -2, 18);
        count = text("", 50, 0xFFFFFFFF, Fonts.bold(this));
        add(count, -2, -2, 8);

        LinearLayout tables = row();
        tables.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        int half = (days + 1) / 2;
        for (int side = 0; side < 2; side++) {
            LinearLayout sheet = new LinearLayout(this);
            sheet.setOrientation(LinearLayout.VERTICAL);
            sheet.setBackground(Glass.fill(SettingsLook.GLASS, px(30)));
            sheet.setPadding(px(18), px(14), px(18), px(14));
            sheet.addView(line(new String[] {t("اليوم", "Day"), t("التاريخ", "Date"), t("الإمساك", "Fajr"), t("الإفطار", "Iftar")}, true, false));
            for (int i = side * half; i < Math.min(days, (side + 1) * half); i++) {
                LocalDate d = from.plusDays(i);
                double[] times = Place.times(this, d);
                sheet.addView(line(new String[] {
                        String.valueOf(i + 1),
                        d.getDayOfMonth() + "/" + d.getMonthValue(),
                        Dates.hm(this, times[PrayerTimes.FAJR]),
                        Dates.hm(this, times[PrayerTimes.MAGHRIB])}, false, d.equals(today)));
            }
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(720), -2);
            l.setMargins(px(16), 0, px(16), 0);
            tables.addView(sheet, l);
        }
        add(tables, -1, -2, 22);
        add(text(t("المواعيد محسوبة لمدينتك، وأول الشهر حسب تقويم أم القرى وقد يختلف بيوم حسب رؤية الهلال",
                "Times are worked out for your city; the month's first day follows Umm al-Qura and may differ by a day with the moon sighting"),
                19, 0x99FFFFFF, Fonts.medium(this)), -2, -2, 16);
    }

    private LinearLayout line(String[] cells, boolean heading, boolean today) {
        LinearLayout r = row();
        if (today) r.setBackground(Glass.fill(0xFFFFFFFF, px(18)));
        float[] widths = {0.7f, 1f, 1.4f, 1.4f};
        for (int i = 0; i < cells.length; i++) {
            TextView v = text(cells[i], heading ? 20 : 22, today ? SettingsLook.INK : heading ? 0xA8FFFFFF : 0xFFFFFFFF,
                    heading || today ? Fonts.bold(this) : Fonts.medium(this));
            r.addView(v, new LinearLayout.LayoutParams(0, -1, widths[i]));
        }
        r.setLayoutParams(new LinearLayout.LayoutParams(-1, px(37)));
        return r;
    }

    /** to the iftar while the fast is on, to the Fajr at night, and before the month to its first day */
    private void paintCount() {
        LocalDate today = Modes.today(this);
        if (!Modes.ramadan(this, today)) {
            HijrahDate h = HijrahDate.from(today.plusDays(Dates.hijriShift(this)));
            int year = h.get(ChronoField.YEAR) + (h.get(ChronoField.MONTH_OF_YEAR) > 9 ? 1 : 0);
            long left = ChronoUnit.DAYS.between(today.plusDays(Dates.hijriShift(this)), LocalDate.from(HijrahDate.of(year, 9, 1)));
            head.setText(t("باقي على الشهر الكريم", "Until the month begins"));
            count.setText(L.digits(this, ar ? (left == 1 ? "يوم واحد" : left == 2 ? "يومان" : left <= 10 ? left + " أيام" : left + " يوماً")
                    : left + (left == 1 ? " day" : " days")));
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
        head.setText(fasting ? t("باقي على الإفطار", "Until iftar") : t("باقي على الإمساك", "Until Fajr"));
        count.setText(L.digits(this, String.format(java.util.Locale.US, "%d:%02d", mins / 60, mins % 60)));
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
