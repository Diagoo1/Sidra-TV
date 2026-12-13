package com.sidra.tv;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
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
        column.setPadding(0, 0, 0, 0);
        LinearLayout page = row();
        page.setPadding(px(70), px(40), px(70), px(36));

        // the panel: the month, what is left, and the chosen day in large figures
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(px(34), px(36), px(34), px(30));
        panel.setBackground(sheet(0x2EFFFFFF, px(52), 0x40FFFFFF));
        panel.addView(text(t("رمضان " + year, "Ramadan " + year), 54, 0xFFFFFFFF, Fonts.bold(this)), wide(0));
        count = text("", 26, 0xD9FFFFFF, Fonts.medium(this));
        panel.addView(count, wide(14));
        View rule = new View(this);
        rule.setBackgroundColor(0x33FFFFFF);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, Math.max(1, px(2)));
        rl.topMargin = px(28);
        panel.addView(rule, rl);
        day = text("", 36, 0xFFFFFFFF, Fonts.bold(this));
        panel.addView(day, wide(22));
        date = text("", 23, 0xB3FFFFFF, Fonts.medium(this));
        panel.addView(date, wide(12));
        fajr = big(panel, t("الفجر · الإمساك", "Fajr · stop eating"), 24);
        maghrib = big(panel, t("المغرب · الإفطار", "Maghrib · iftar"), 8);
        fast = text("", 21, 0xB3FFFFFF, Fonts.medium(this));
        panel.addView(fast, wide(20));
        space(panel);
        TextView where = button(Place.name(this), false, () -> open("city"));
        Place.Method m = Place.METHODS[Place.methodIndex(this)];
        TextView how = button(t(m.ar, m.en), false, () -> open("method"));
        how.setSingleLine(true);
        how.setEllipsize(android.text.TextUtils.TruncateAt.END);
        how.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (21 * u) * Fonts.k);
        panel.addView(where, new LinearLayout.LayoutParams(-1, px(68)));
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, px(68));
        hl.topMargin = px(12);
        panel.addView(how, hl);
        page.addView(panel, new LinearLayout.LayoutParams(px(470), -1));

        // the month as a calendar: a week to a line, the whole of it on the screen
        LinearLayout month_ = new LinearLayout(this);
        month_.setOrientation(LinearLayout.VERTICAL);
        month_.setClipChildren(false);
        month_.setClipToPadding(false);
        java.time.DayOfWeek start = ar ? java.time.DayOfWeek.SATURDAY : java.time.DayOfWeek.SUNDAY;
        java.util.Locale in = ar ? new java.util.Locale("ar") : java.util.Locale.US;
        LinearLayout names = row();
        for (int i = 0; i < 7; i++) {
            java.time.DayOfWeek w = start.plus(i);
            TextView v = text(w.getDisplayName(java.time.format.TextStyle.FULL, in), 20, w == java.time.DayOfWeek.FRIDAY ? 0xFFFFFFFF : 0x99FFFFFF, Fonts.bold(this));
            names.addView(v, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        month_.addView(names, new LinearLayout.LayoutParams(-1, px(40)));
        int lead = (from.getDayOfWeek().getValue() - start.getValue() + 7) % 7;
        int weeks = (lead + days + 6) / 7;
        tight = weeks > 5;   // a month that spills into a sixth week has shorter cards
        LinearLayout week = null;
        View first_ = null;
        for (int i = 0; i < weeks * 7; i++) {
            if (i % 7 == 0) {
                week = row();
                month_.addView(week, new LinearLayout.LayoutParams(-1, 0, 1f));
            }
            int n = i - lead;
            View tile = n < 0 || n >= days ? new View(this) : tile(from.plusDays(n), n, from.plusDays(n).equals(today), in);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -1, 1f);
            l.setMargins(px(6), px(6), px(6), px(6));
            week.addView(tile, l);
            if (n >= 0 && n < days && (first_ == null || from.plusDays(n).equals(today))) first_ = tile;
        }
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setClipChildren(false);
        side.setClipToPadding(false);
        side.addView(month_, new LinearLayout.LayoutParams(-1, 0, 1f));
        side.addView(text(t("أول الشهر بتقويم أم القرى وقد يختلف بيوم حسب رؤية الهلال. راجع المواعيد مع مسجدك",
                "The first day follows Umm al-Qura and may differ with the moon sighting. Check the times with your mosque"),
                18, 0x8CFFFFFF, Fonts.medium(this)), wide(12));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, -1, 1f);
        sl.setMarginStart(px(36));
        page.addView(side, sl);
        column.addView(page, new LinearLayout.LayoutParams(-1, -1));
        first_.requestFocus();
    }

    private TextView day, date, fajr, maghrib, fast;
    private boolean tight;

    private LinearLayout.LayoutParams wide(int top) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
        l.topMargin = px(top);
        return l;
    }

    private void space(LinearLayout into) { into.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f)); }

    private android.graphics.drawable.GradientDrawable sheet(int fill, int radius, int edge) {
        android.graphics.drawable.GradientDrawable g = Glass.fill(fill, radius);
        g.setStroke(Math.max(1, px(2)), edge);
        return g;
    }

    private TextView big(LinearLayout into, String label, int top) {
        into.addView(text(label, 20, 0x99FFFFFF, Fonts.medium(this)), wide(top));
        TextView v = text("", 56, 0xFFFFFFFF, Fonts.bold(this));
        into.addView(v, wide(8));
        return v;
    }

    /** the time alone: in a tile the column already says whether it is morning or evening */
    private String bare(double hours) { return Dates.hm(this, hours).replaceAll("\\s*(ص|م|AM|PM)\\s*$", ""); }

    /** one day: its number in the month, the date, and the two times that matter */
    private View tile(final LocalDate d, final int n, final boolean today, java.util.Locale in) {
        final double[] times = Place.times(this, d);
        final boolean last = n >= 20;
        final LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setFocusable(true);
        tile.setClickable(true);
        final TextView number = text(String.valueOf(n + 1), 30, 0xFFFFFFFF, Fonts.bold(this));
        final TextView when = text(d.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", in)), 15, 0x99FFFFFF, Fonts.medium(this));
        LinearLayout top = row();
        top.addView(number);
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(-2, -2);
        wl.setMarginStart(px(10));
        top.addView(when, wl);
        tile.addView(top, wide(0));
        final TextView[] small = new TextView[2];
        final TextView a = timeLine(tile, t("فجر", "Fajr"), bare(times[PrayerTimes.FAJR]), small, 0, tight ? 2 : 10);
        final TextView b = timeLine(tile, t("مغرب", "Iftar"), bare(times[PrayerTimes.MAGHRIB]), small, 1, tight ? 0 : 4);
        final Runnable rest = () -> tile.setBackground(sheet(today ? 0x66FFFFFF : last ? 0x33FFFFFF : 0x1AFFFFFF, px(28),
                today ? 0xFFFFFFFF : last ? 0x66FFFFFF : 0x1FFFFFFF));
        rest.run();
        tile.setOnFocusChangeListener((v, f) -> {
            if (f) { tile.setBackground(sheet(0xFAFFFFFF, px(28), 0xFFFFFFFF)); choose(d, n, times); }
            else rest.run();
            number.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
            when.setTextColor(f ? SettingsLook.INK_SUB : 0x99FFFFFF);
            a.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
            b.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
            for (TextView v2 : small) v2.setTextColor(f ? SettingsLook.INK_SUB : 0x8CFFFFFF);
            tile.animate().scaleX(f ? 1.1f : 1f).scaleY(f ? 1.1f : 1f).setDuration(200).start();
        });
        return tile;
    }

    /** a small word and its time, centred under the day's number */
    private TextView timeLine(LinearLayout tile, String label, String time, TextView[] small, int at, int top) {
        LinearLayout line = row();
        small[at] = text(label, 15, 0x8CFFFFFF, Fonts.medium(this));
        TextView v = text(time, 22, 0xFFFFFFFF, Fonts.bold(this));
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
        l.setMarginStart(px(8));
        line.addView(small[at]);
        line.addView(v, l);
        tile.addView(line, wide(top));
        return v;
    }

    private void choose(LocalDate d, int n, double[] times) {
        java.util.Locale in = ar ? new java.util.Locale("ar") : java.util.Locale.US;
        day.setText(L.digits(this, t((n + 1) + " رمضان", (n + 1) + " Ramadan")));
        date.setText(L.digits(this, d.format(java.time.format.DateTimeFormatter.ofPattern(ar ? "EEEE d MMMM" : "EEEE, d MMMM", in))));
        fajr.setText(Dates.hm(this, times[PrayerTimes.FAJR]));
        maghrib.setText(Dates.hm(this, times[PrayerTimes.MAGHRIB]));
        int mins = (int) Math.round((times[PrayerTimes.MAGHRIB] - times[PrayerTimes.FAJR]) * 60);
        fast.setText(L.digits(this, t("مدة الصيام " + mins / 60 + " ساعة و" + mins % 60 + " دقيقة", "A fast of " + mins / 60 + "h " + mins % 60 + "m")));
    }

    private void open(String page) { startActivity(new android.content.Intent(this, SettingsActivity.class).putExtra("page", page)); }

    private String signature() { return Place.city(this).id + "/" + Place.methodIndex(this) + "/" + Dates.hijriShift(this); }

    @Override protected void onRestart() {
        super.onRestart();
        if (!signature().equals(shown)) recreate();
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
