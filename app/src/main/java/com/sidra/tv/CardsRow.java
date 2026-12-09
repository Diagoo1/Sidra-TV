package com.sidra.tv;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.Calendar;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Prayer times, a verse and the adhkar: plain Views in this process, no page, no script.
 * Rules: nothing is redrawn unless its text changed; the work (times, reading the files) runs on one background thread and only the drawing is posted
 * to the main one; the only motion is a fade (alpha), which the GPU does without a new layout.
 */
final class CardsRow extends LinearLayout {
    private static final String[] PRAYER_AR = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};
    private static final String[] PRAYER_EN = {"Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"};
    private static final long VERSE_MS = 90_000, DHIKR_MS = 45_000;

    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private final float d;

    private final TextView prayerTitle;
    private final TextView[] pName = new TextView[5], pTime = new TextView[5];
    private final View[] pCell = new View[5];
    private final TextView verseText, verseRef, dhikrTitle, dhikrText, dhikrRef;
    final LinearLayout prayerBox;
    final LinearLayout verseBox, dhikrBox;

    private Content.Verse[] verses;
    private Content.Dhikr[] adhkar;
    private int vi, di;
    private boolean running;
    private String lastPrayerKey = "";

    private final Runnable nextVerse = new Runnable() {
        @Override public void run() { rotateVerse(); if (running) main.postDelayed(this, VERSE_MS); }
    };
    private final Runnable nextDhikr = new Runnable() {
        @Override public void run() { rotateDhikr(); if (running) main.postDelayed(this, DHIKR_MS); }
    };

    CardsRow(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().widthPixels / 1280f;
        setOrientation(HORIZONTAL);
        setClipChildren(false);

        // prayer card
        prayerBox = card(c);
        LinearLayout prayer = prayerBox;
        prayerTitle = label(c, 12, Glass.GOLD, Fonts.medium(c));
        prayer.addView(prayerTitle);
        LinearLayout cols = new LinearLayout(c);
        cols.setOrientation(HORIZONTAL);
        cols.setLayoutDirection(L.dir(c));
        cols.setPadding(0, dp(4), 0, 0);
        for (int i = 0; i < 5; i++) {
            LinearLayout cell = new LinearLayout(c);
            cell.setOrientation(VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(dp(2), dp(3), dp(2), dp(3));
            pName[i] = label(c, 13, Glass.TEXT, Fonts.medium(c));
            pTime[i] = label(c, 11, Glass.SUB, Fonts.regular(c));
            pName[i].setGravity(Gravity.CENTER);
            pTime[i].setGravity(Gravity.CENTER);
            cell.addView(pName[i]);
            cell.addView(pTime[i]);
            pCell[i] = cell;
            cols.addView(cell, new LayoutParams(0, -2, 1f));
        }
        prayer.addView(cols);

        // verse card
        verseBox = card(c);
        TextView vt = label(c, 12, Glass.GOLD, Fonts.medium(c));
        vt.setText(L.ar(c) ? "آية كريمة" : "Verse");
        verseText = label(c, 17, Glass.TEXT, Fonts.regular(c));
        verseText.setMaxLines(3);
        verseText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        verseText.setLineSpacing(0, 1.12f);
        verseText.setPadding(0, dp(4), 0, dp(3));
        verseRef = label(c, 11, Glass.SUB, Fonts.regular(c));
        verseBox.addView(vt);
        verseBox.addView(verseText);
        verseBox.addView(verseRef);

        // adhkar card
        dhikrBox = card(c);
        dhikrTitle = label(c, 12, Glass.GOLD, Fonts.medium(c));
        dhikrText = label(c, 14, Glass.TEXT, Fonts.regular(c));
        dhikrText.setMaxLines(3);
        dhikrText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        dhikrText.setLineSpacing(0, 1.12f);
        dhikrText.setPadding(0, dp(4), 0, dp(3));
        dhikrRef = label(c, 11, Glass.SUB, Fonts.regular(c));
        dhikrBox.addView(dhikrTitle);
        dhikrBox.addView(dhikrText);
        dhikrBox.addView(dhikrRef);
    }

    private int dp(float v) { return Math.round(v * d); }

    private LayoutParams lp(float weight, int marginStart) {
        LayoutParams p = new LayoutParams(0, dp(190), weight);
        p.setMarginStart(marginStart);
        return p;
    }

    private LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(VERTICAL);
        l.setLayoutDirection(L.dir(c));
        l.setPadding(dp(14), dp(8), dp(14), dp(8));
        l.setBackground(Glass.panel(dp(22)));
        return l;
    }

    private TextView label(Context c, int sp, int color, android.graphics.Typeface face) {
        TextView t = new TextView(c);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, sp * d);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** the times for today, worked out off the main thread, painted only if the next prayer or the minute count changed */
    void refreshPrayer() {
        final Context c = getContext();
        final boolean ar = L.ar(c);
        bg.execute(() -> {
            Calendar now = Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Riyadh"));
            double nowH = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0;
            LocalDate today = LocalDate.of(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
            double[] t = PrayerTimes.compute(today, PrayerTimes.MECCA_LAT, PrayerTimes.MECCA_LNG, PrayerTimes.MECCA_TZ);
            int[] idx = {0, 2, 3, 4, 5};
            int next = -1;
            for (int i = 0; i < 5; i++) if (t[idx[i]] > nowH) { next = i; break; }
            double untilH;
            if (next == -1) {   // after Isha: Fajr tomorrow
                double[] tm = PrayerTimes.compute(today.plusDays(1), PrayerTimes.MECCA_LAT, PrayerTimes.MECCA_LNG, PrayerTimes.MECCA_TZ);
                untilH = tm[0] + 24 - nowH;
            } else untilH = t[idx[next]] - nowH;
            int mins = (int) Math.round(untilH * 60);
            final String[] times = new String[5];
            for (int i = 0; i < 5; i++) times[i] = clock12(c, t[idx[i]]);
            final int nextIdx = next == -1 ? 0 : next;
            final String title = (ar ? "الصلاة القادمة · " : "Next · ") + (ar ? PRAYER_AR : PRAYER_EN)[idx[nextIdx]] + (ar ? " بعد " : " in ") + span(c, mins);
            final String key = title + times[0];
            main.post(() -> paintPrayer(key, title, times, nextIdx));
        });
    }

    private void paintPrayer(String key, String title, String[] times, int next) {
        if (key.equals(lastPrayerKey)) return;
        lastPrayerKey = key;
        boolean ar = L.ar(getContext());
        prayerTitle.setText(title);
        int[] idx = {0, 2, 3, 4, 5};
        for (int i = 0; i < 5; i++) {
            pName[i].setText((ar ? PRAYER_AR : PRAYER_EN)[idx[i]]);
            pTime[i].setText(times[i]);
            boolean on = i == next;
            pName[i].setTextColor(on ? Glass.GOLD : Glass.TEXT);
            pCell[i].setBackground(on ? Glass.fill(0x26D9B25F, dp(12)) : null);
        }
    }

    private static String clock12(Context c, double h) {
        int total = (int) Math.round(h * 60);
        int hh = (total / 60) % 24, mm = total % 60;
        int h12 = hh % 12 == 0 ? 12 : hh % 12;
        String s = h12 + ":" + (mm < 10 ? "0" : "") + mm + (L.ar(c) ? (hh < 12 ? " ص" : " م") : (hh < 12 ? " AM" : " PM"));
        return L.digits(c, s);
    }

    private static String span(Context c, int mins) {
        boolean ar = L.ar(c);
        int h = mins / 60, m = mins % 60;
        String s = h > 0 ? (ar ? h + " س " + m + " د" : h + "h " + m + "m") : (ar ? m + " د" : m + " min");
        return L.digits(c, s);
    }

    private void load() {
        final Context c = getContext().getApplicationContext();
        bg.execute(() -> {
            final Content.Verse[] v = Content.verses(c);
            final Content.Dhikr[] a = Content.adhkar(c);
            main.post(() -> {
                verses = v; adhkar = a;
                vi = v.length == 0 ? 0 : rnd.nextInt(v.length);
                di = 0;
                if (running) { rotateVerse(); rotateDhikr(); scheduleRotations(); }
            });
        });
    }

    private void rotateVerse() {
        if (verses == null || verses.length == 0) return;
        final Content.Verse v = verses[vi++ % verses.length];
        fade(verseBox, () -> {
            verseText.setText("﴿" + v.text + "﴾");
            verseRef.setText(v.surah + " · " + L.digits(getContext(), String.valueOf(v.ayah)));
        });
    }

    private void rotateDhikr() {
        if (adhkar == null || adhkar.length == 0) return;
        boolean morning = Dates.morning(Calendar.getInstance());
        Content.Dhikr pick = null;
        for (int tries = 0; tries < adhkar.length && pick == null; tries++) {
            Content.Dhikr x = adhkar[di++ % adhkar.length];
            if (x.when.equals("both") || x.when.equals(morning ? "morning" : "evening") || (!morning && x.when.equals("night"))) pick = x;
        }
        if (pick == null) return;
        final Content.Dhikr p = pick;
        final boolean ar = L.ar(getContext());
        fade(dhikrBox, () -> {
            dhikrTitle.setText(ar ? (morning ? "أذكار الصباح" : "أذكار المساء") : (morning ? "Morning adhkar" : "Evening adhkar"));
            dhikrText.setText(p.text);
            String r = p.source.isEmpty() ? "" : p.source;
            if (p.count > 1) r = (r.isEmpty() ? "" : r + " · ") + (ar ? "×" : "×") + L.digits(getContext(), String.valueOf(p.count));
            dhikrRef.setText(r);
        });
    }

    /** a fade out, the swap of the text, a fade in: alpha only */
    private void fade(final View box, final Runnable swap) {
        if (box.getAlpha() < 0.1f || box.getWindowToken() == null) { swap.run(); box.setAlpha(1f); return; }
        box.animate().alpha(0f).setDuration(350).withEndAction(() -> { swap.run(); box.animate().alpha(1f).setDuration(450).start(); }).start();
    }

    private void scheduleRotations() {
        main.removeCallbacks(nextVerse);
        main.removeCallbacks(nextDhikr);
        main.postDelayed(nextVerse, VERSE_MS);
        main.postDelayed(nextDhikr, DHIKR_MS);
    }

    void start() {
        if (running) return;
        running = true;
        refreshPrayer();
        if (verses == null) load();
        else { rotateVerse(); rotateDhikr(); scheduleRotations(); }
    }

    void stop() {
        running = false;
        main.removeCallbacks(nextVerse);
        main.removeCallbacks(nextDhikr);
    }
}
