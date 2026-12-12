package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.Calendar;
import java.util.Locale;

/** The weather on its own page: now, large; the sun's times; and the week ahead in a row of glass cards. Back returns. */
public class WeatherActivity extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean ar;
    private float u;
    private LinearLayout column;

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    private int px(float v) { return Math.round(v * u); }

    private TextView text(String s, float size, int color, android.graphics.Typeface face) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        v.setTextColor(color);
        v.setTypeface(face);
        v.setIncludeFontPadding(false);
        v.setGravity(Gravity.CENTER);
        return v;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ar = L.ar(this);
        u = getResources().getDisplayMetrics().widthPixels / 1920f;
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(L.dir(this));
        SettingsLook.background(this, root);
        column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        column.setClipChildren(false);
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        show(Weather.cached(this));
        final Context app = getApplicationContext();
        new Thread(() -> {
            final Weather.Now fresh = Weather.get(app);
            main.post(() -> { if (!isDestroyed()) show(fresh); });
        }).start();
    }

    private void line(android.view.View v, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = px(top);
        column.addView(v, lp);
    }

    private String clock(double hours) {
        int m = (int) Math.round(hours * 60) % (24 * 60);
        int h = m / 60;
        if (!Dates.h24(this)) h = h % 12 == 0 ? 12 : h % 12;
        return String.format(Locale.US, "%d:%02d", h, m % 60);
    }

    private void show(Weather.Now w) {
        column.removeAllViews();
        line(text(Place.name(this), 46, 0xFFFFFFFF, Fonts.bold(this)), 70);
        if (w == null) {
            line(text(ar ? "لا توجد بيانات للطقس. تأكد من الإنترنت" : "No weather yet. Check the internet", 30, Glass.SUB, Fonts.medium(this)), 200);
            return;
        }
        LinearLayout now = new LinearLayout(this);
        now.setLayoutDirection(L.dir(this));
        now.setGravity(Gravity.CENTER_VERTICAL);
        WeatherIcon big = new WeatherIcon(this);
        big.set(w.code, w.night, Weather.motion(this));
        now.addView(big, new LinearLayout.LayoutParams(px(230), px(230)));
        TextView temp = text(L.digits(this, w.temp + "°"), 170, 0xFFFFFFFF, Fonts.bold(this));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.setMarginStart(px(50));
        now.addView(temp, tl);
        line(now, 26);
        line(text(Weather.sky(this, w.code) + "   " + L.digits(this, "↑" + w.hi + "°  ↓" + w.lo + "°"), 32, Glass.TEXT, Fonts.medium(this)), 6);

        Calendar c = Place.calendar(this);
        double[] t = Place.times(this, LocalDate.of(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)));
        String sun = (ar ? "الشروق " : "Sunrise ") + clock(t[PrayerTimes.SUNRISE]) + "     " + (ar ? "الغروب " : "Sunset ") + clock(t[PrayerTimes.MAGHRIB]);
        line(text(L.digits(this, sun), 25, Glass.SUB, Fonts.regular(this)), 18);

        LinearLayout week = new LinearLayout(this);
        week.setLayoutDirection(L.dir(this));
        week.setClipChildren(false);
        String[] names = ar ? new String[] {"الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد"} : new String[] {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
        for (int i = 0; i < w.week.length && i < 7; i++) {
            Weather.Day d = w.week[i];
            String day;
            try { day = i == 0 ? (ar ? "اليوم" : "Today") : names[LocalDate.parse(d.date).getDayOfWeek().getValue() - 1]; }
            catch (RuntimeException e) { day = d.date; }
            final LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            card.setBackground(Glass.fill(i == 0 ? 0x40FFFFFF : SettingsLook.GLASS, px(34)));
            card.setPadding(0, px(22), 0, px(22));
            card.setFocusable(true);
            card.setOnFocusChangeListener((v, f) -> v.animate().scaleX(f ? 1.08f : 1f).scaleY(f ? 1.08f : 1f).setDuration(180).start());
            card.addView(text(day, 24, Glass.TEXT, Fonts.medium(this)));
            WeatherIcon icon = new WeatherIcon(this);
            icon.set(d.code, false, false);
            LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(px(86), px(86));
            il.topMargin = px(12);
            card.addView(icon, il);
            TextView hi = text(L.digits(this, d.hi + "°"), 34, 0xFFFFFFFF, Fonts.bold(this));
            hi.setPadding(0, px(10), 0, 0);
            card.addView(hi);
            TextView lo = text(L.digits(this, d.lo + "°"), 23, Glass.SUB, Fonts.regular(this));
            lo.setPadding(0, px(6), 0, 0);
            card.addView(lo);
            TextView rain = text(L.digits(this, (ar ? "مطر " : "Rain ") + d.rain + "%"), 18, d.rain >= 30 ? 0xFF8FC8FF : 0x73FFFFFF, Fonts.regular(this));
            rain.setPadding(0, px(10), 0, 0);
            card.addView(rain);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(210), -2);
            lp.setMargins(px(12), 0, px(12), 0);
            week.addView(card, lp);
            if (i == 0) card.post(card::requestFocus);
        }
        line(week, 46);
    }
}
