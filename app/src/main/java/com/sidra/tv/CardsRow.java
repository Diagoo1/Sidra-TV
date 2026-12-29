package com.sidra.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.Calendar;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Prayer times, a verse and the adhkar: glass cards of plain Views in this process, no page, no script.
 * Rules: nothing is redrawn unless its text changed; the work runs on one background thread and only the drawing is posted to the main one;
 * the only motion is the words changing (alpha and a small slide), which the GPU does without a new layout. The Quran is set in the KFGQPC Uthmanic Hafs font, the rest in the application typeface.
 */
final class CardsRow {
    private static final String[] PRAYER_AR = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};
    private static final String[] PRAYER_EN = {"Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"};
    private static final long CARD_TURN_MS = 60_000;

    private final Context ctx;
    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private final float d;

    final GlassCard prayerBox, verseBox, dhikrBox;
    private TextView verseGo;
    private final TextView prayerTitle, verseRef, dhikrTitle, dhikrWhen, dhikrRef, dhikrCount;
    private final WritingText verseText, dhikrText;
    private final ImageView dhikrIcon;
    private final DotsView dots;
    private final LinearLayout dhikrPane, weatherPane;
    private final TextView weatherTitle, weatherNote;
    private final TextView[] wDay = new TextView[7], wTemp = new TextView[7], wRain = new TextView[7];
    private final WeatherIcon[] wIcon = new WeatherIcon[7];
    private boolean weatherTurn, haveWeek;
    private final TextView[] pName = new TextView[5], pTime = new TextView[5];
    private final View[] pCell = new View[5];
    private final LinearLayout prayerListPane, prayerCountPane;
    private final TextView prayerCountTitle, prayerCountDigits, prayerCountFooter;
    private final PrayerBarView prayerBar;
    private final DotsView prayerDotsList, prayerDotsCount;
    private boolean prayerCountdownTurn, prayerInIqama;
    private double[] todayPrayerHours, tomorrowPrayerHours;
    private String prayerCountLabel = "", prayerCountClock = "", prayerCountSub = "";
    private float prayerProgress = 0f;

    private TextView verseHead;
    private android.graphics.Typeface khatt;   // the Mushaf's own font, for verses taken from its pages
    private boolean kahf;
    private Content.Verse[] verses;
    private Content.Dhikr[] adhkar;
    private int vi, di;
    private boolean running;
    Runnable onCardData;
    int upcoming;
    CharSequence prayerSummary() { return prayerTitle.getText(); }
    CharSequence prayerValue(int i, boolean time) { return (time ? pTime[i] : pName[i]).getText(); }
    boolean prayerCountdownActive() { return prayerCountdownTurn && !prayerCountClock.isEmpty(); }
    boolean prayerInIqama() { return prayerInIqama; }
    private String shortPrayer="", shortPrayerSub="";
    CharSequence shortPrayerLabel(){return shortPrayer;}
    CharSequence shortPrayerFooter(){return shortPrayerSub;}
    CharSequence prayerCountdownLabel() { return prayerCountLabel; }
    CharSequence prayerCountdownClock() { return prayerCountClock; }
    CharSequence prayerCountdownSub() { return prayerCountSub; }
    float prayerProgress() { return prayerProgress; }
    CharSequence verseBody() { return verseText.getText(); }
    android.graphics.Typeface verseFace() { return verseText.getTypeface(); }
    CharSequence dhikrPeriod() { return dhikrWhen.getText(); }
    CharSequence dhikrSource() { return dhikrRef.getText(); }
    CharSequence verseSummary() { return verseRef.getText(); }
    CharSequence dhikrCountLabel() { return dhikrCount.getText(); }
    CharSequence readingLabel() { return verseGo.getText(); }
    CharSequence dhikrLabel() { return dhikrTitle.getText(); }
    CharSequence dhikrSummary() { return dhikrText.getText(); }
    private void notifyCards() { if (onCardData != null) onCardData.run(); }

    private String lastPrayerKey = "";

    // One main-thread turn for all three faces. The countdown keeps its own second tick.
    private final Runnable rotateCards = new Runnable() {
        @Override public void run() {
            if (!running) return;
            main.postDelayed(this, CARD_TURN_MS);
            rotateVerse();
            turnThirdCard();
            turnPrayerCard();
        }
    };
    private final Runnable tickPrayer = new Runnable() {
        @Override public void run() {
            if (!running) return;
            updatePrayerCountdown();
            if (prayerCountdownTurn) main.postDelayed(this, prayerTickIn);
        }
    };

    private android.animation.ValueAnimator prayerFade;
    float countOpacity;
    Runnable onPrayerFrame;

    private void prayerFrame(float amount) {
        countOpacity = amount;
        prayerListPane.setAlpha(1f - amount);
        prayerCountPane.setAlpha(amount);
        if (onPrayerFrame != null) onPrayerFrame.run();
    }

    private void turnPrayerCard() {
        if (!running || todayPrayerHours == null) return;
        main.removeCallbacks(tickPrayer);
        prayerCountdownTurn = !prayerCountdownTurn;
        if (prayerCountdownTurn) {
            updatePrayerCountdown();
            main.postDelayed(tickPrayer, prayerTickIn);
        }
        if (Access.reduced(ctx)) { showPrayerPane(); return; }
        prayerFade = android.animation.ValueAnimator.ofFloat(countOpacity, prayerCountdownTurn ? 1f : 0f);
        prayerFade.setDuration(760);
        prayerFade.addUpdateListener(a -> prayerFrame((float)a.getAnimatedValue()));
        prayerFade.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                prayerFade = null;
                showPrayerPane();
            }
        });
        prayerFade.start();
    }

    private void showPrayerPane() {
        prayerFrame(prayerCountdownActive() ? 1f : 0f);
        prayerDotsList.setIndex(0);
        prayerDotsCount.setIndex(1);
    }

    // Reserve the widest digit in each numeric slot. Colons keep their natural width.
    static void drawTimer(Canvas canvas, Paint paint, String time, float cx, float cy, float width) {
        if (time.isEmpty() || width <= 0) return;
        if (time.indexOf(':') < 0) {   // minutes in words: one run of text, shrunk if the slot is narrow
            Paint.Align was = paint.getTextAlign();
            paint.setTextAlign(Paint.Align.CENTER);
            float squeeze = Math.min(1f, width / Math.max(1f, paint.measureText(time)));
            canvas.save();
            canvas.translate(cx, cy);
            canvas.scale(squeeze, squeeze);
            canvas.drawText(time, 0, -(paint.ascent() + paint.descent()) / 2, paint);
            canvas.restore();
            paint.setTextAlign(was);
            return;
        }
        String digits = time.charAt(0) >= '٠' ? "٠١٢٣٤٥٦٧٨٩" : "0123456789";
        float cell = 0;
        for (int i=0;i<10;i++) cell=Math.max(cell,paint.measureText(digits,i,i+1));
        float colon=paint.measureText(":");
        int separators=time.length()>5?2:1;
        float total=cell*(time.length()-separators)+colon*separators;
        canvas.save();
        canvas.translate(cx,cy);
        float fit=Math.min(1f,width/Math.max(1f,total));
        canvas.scale(fit,fit);
        float x=-total/2, y=-(paint.ascent()+paint.descent())/2;
        Paint.Align old=paint.getTextAlign();
        paint.setTextAlign(Paint.Align.CENTER);
        for(int i=0;i<time.length();i++){
            float advance=time.charAt(i)==':'?colon:cell;
            canvas.drawText(time,i,i+1,x+advance/2,y,paint);
            x+=advance;
        }
        paint.setTextAlign(old);
        canvas.restore();
    }

    // ---------- the third card: adhkar, the week's weather, or both in turns ----------

    private void turnThirdCard() {
        String mode = Weather.thirdCard(ctx);
        if (mode.equals("weather") && haveWeek) return;   // nothing to turn
        if (!mode.equals("both") || !haveWeek) { rotateDhikr(); return; }
        weatherTurn = !weatherTurn;
        if (weatherTurn) Motion.words(this::showWeatherTurn, dhikrPane);
        else { rotateDhikr(); Motion.words(this::showDhikrTurn, weatherPane); }
    }

    // one pane leaves, then the other rises into the same card
    private void showWeatherTurn() { showPane(); dhikrPane.setAlpha(1f); dhikrPane.setTranslationY(0); }

    private void showDhikrTurn() {
        showPane();
        weatherPane.setAlpha(1f);
        weatherPane.setTranslationY(0);
        Motion.words(() -> { }, dhikrPane);
    }

    private void showPane() {
        String mode = Weather.thirdCard(ctx);
        boolean weather = haveWeek && (mode.equals("weather") || (mode.equals("both") && weatherTurn));
        dhikrPane.setVisibility(weather ? View.GONE : View.VISIBLE);
        weatherPane.setVisibility(weather ? View.VISIBLE : View.GONE);
    }

    /** the forecast for the week, from the home's own weather fetch */
    void setWeather(Weather.Now w) {
        haveWeek = w != null && w.week.length > 0;
        if (haveWeek) {
            boolean ar = L.ar(ctx);
            weatherTitle.setText((ar ? "طقس الأسبوع · " : "This week · ") + Place.name(ctx));
            weatherNote.setText((ar ? "الآن " : "Now ") + L.digits(ctx, w.temp + "°") + (ar ? "، " : ", ") + Weather.describe(ctx, w.code));
            boolean move = Weather.motion(ctx);
            for (int i = 0; i < 7; i++) {
                boolean has = i < w.week.length;
                ((View) wDay[i].getParent()).setVisibility(has ? View.VISIBLE : View.INVISIBLE);
                if (!has) continue;
                Weather.Day d = w.week[i];
                String name = ar ? "اليوم" : "Today";
                if (i > 0) try {
                    name = LocalDate.parse(d.date).getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, ar ? new java.util.Locale("ar") : java.util.Locale.ENGLISH);
                } catch (java.time.DateTimeException e) { name = ""; }
                wDay[i].setText(name);
                wIcon[i].set(d.code, false, move);
                wTemp[i].setText(L.digits(ctx, d.hi + "°  " + d.lo + "°"));
                android.text.SpannableString s = new android.text.SpannableString(wTemp[i].getText());
                int at = s.toString().indexOf("  ");
                if (at > 0) s.setSpan(new android.text.style.ForegroundColorSpan(0x99F5F1E8), at, s.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                wTemp[i].setText(s);
                wRain[i].setText(d.rain >= 10 ? L.digits(ctx, d.rain + (ar ? "٪ مطر" : "% rain")) : " ");
            }
        }
        showPane();
    }

    CardsRow(Context c, Backdrop backdrop) {
        ctx = c;
        d = MainActivity.homeScale(c);
        final boolean ar = L.ar(c);

        // ---- prayer (dual-view: 5 prayers <-> live countdown / iqama with animated bar) ----
        prayerBox = card(backdrop);
        prayerListPane = new LinearLayout(c);
        prayerListPane.setOrientation(LinearLayout.VERTICAL);
        prayerTitle = label(13, Glass.TEXT, Fonts.medium(c));
        prayerDotsList = new DotsView(c, d);
        prayerDotsList.setCount(2);
        prayerDotsList.setIndex(0);
        prayerListPane.addView(header(prayerTitle, null, 0, prayerDotsList));
        LinearLayout cols = new LinearLayout(c);
        cols.setLayoutDirection(L.dir(c));
        cols.setGravity(Gravity.CENTER_VERTICAL);
        cols.setPadding(0, dp(4), 0, 0);
        for (int i = 0; i < 5; i++) {
            LinearLayout cell = new LinearLayout(c);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(dp(2), dp(6), dp(2), dp(6));
            pName[i] = label(14, Glass.TEXT, Fonts.medium(c));
            pTime[i] = label(12, Glass.SUB, Fonts.regular(c));
            pName[i].setMaxLines(1);
            pTime[i].setMaxLines(1);
            pName[i].setGravity(Gravity.CENTER);
            pTime[i].setGravity(Gravity.CENTER);
            cell.addView(pName[i]);
            cell.addView(pTime[i]);
            pCell[i] = cell;
            cols.addView(cell, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        prayerListPane.addView(cols, new LinearLayout.LayoutParams(-1, 0, 1f));
        android.widget.FrameLayout faces = new android.widget.FrameLayout(c);
        prayerBox.addView(faces, new LinearLayout.LayoutParams(-1,-1));
        faces.addView(prayerListPane, new android.widget.FrameLayout.LayoutParams(-1,-1));

        prayerCountPane = new LinearLayout(c);
        prayerCountPane.setOrientation(LinearLayout.VERTICAL);
        prayerCountPane.setAlpha(0f);
        prayerCountTitle = label(13, Glass.TEXT, Fonts.medium(c));
        prayerCountTitle.setMaxLines(1);
        prayerDotsCount = new DotsView(c, d);
        prayerDotsCount.setCount(2);
        prayerDotsCount.setIndex(1);
        prayerCountPane.addView(header(prayerCountTitle, null, 0, prayerDotsCount));
        prayerCountDigits = new TextView(c) {
            @Override protected void onDraw(Canvas canvas) {
                Paint p=getPaint();
                p.setColor(getCurrentTextColor());
                p.setTextSize(Math.min(dp(24),getHeight()*.68f));
                drawTimer(canvas,p,prayerCountClock,getWidth()/2f,getHeight()/2f,getWidth());
            }
        };
        style(prayerCountDigits,22,Glass.TEXT,Fonts.bold(c));
        prayerCountDigits.setMaxLines(1);
        prayerCountDigits.setIncludeFontPadding(false);
        prayerCountDigits.setGravity(Gravity.CENTER);
        prayerCountDigits.setTextDirection(View.TEXT_DIRECTION_LTR);

        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(-1, 0, 1f);
        dLp.topMargin = dp(2);
        dLp.bottomMargin = dp(2);
        prayerCountPane.addView(prayerCountDigits, dLp);
        prayerBar = new PrayerBarView(c, d, ar);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(-1, dp(8));
        bLp.topMargin = dp(1);
        bLp.bottomMargin = dp(3);
        prayerCountPane.addView(prayerBar, bLp);
        prayerCountFooter = label(11, Glass.SUB, Fonts.regular(c));
        prayerCountFooter.setMaxLines(1);
        prayerCountFooter.setIncludeFontPadding(false);
        prayerCountFooter.setGravity(Gravity.CENTER);
        prayerCountPane.addView(prayerCountFooter, new LinearLayout.LayoutParams(-1, -2));
        faces.addView(prayerCountPane, new android.widget.FrameLayout.LayoutParams(-1,-1));

        // ---- verse ----
        verseBox = card(backdrop);
        TextView vt = verseHead = label(13, Glass.TEXT, Fonts.medium(c));
        vt.setText(ar ? "المصحف الشريف" : "The Mushaf");
        // the card is the way into the Mushaf: it says so, and where the reading stopped
        verseGo = label(11, Glass.TEXT, Fonts.bold(c));
        verseGo.setPadding(dp(11), dp(2), dp(11), dp(4));
        mushafFocus(false);
        ImageView book = new ImageView(c);
        book.setColorFilter(Glass.TEXT);
        verseBox.addView(header(vt, book, R.drawable.ic_book, verseGo));
        mushafPlace();
        verseText = fitted(Fonts.quran(c), 15, 24);
        verseText.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        verseBox.addView(verseText, new LinearLayout.LayoutParams(-1, 0, 1f));
        verseRef = label(11, Glass.TEXT, Fonts.regular(c));
        verseBox.addView(verseRef);

        // ---- adhkar ----
        dhikrBox = card(backdrop);
        dhikrTitle = label(13, Glass.TEXT, Fonts.medium(c));
        dhikrWhen = label(11, Glass.SUB, Fonts.regular(c));
        dhikrIcon = new ImageView(c);
        dhikrIcon.setColorFilter(Glass.TEXT);
        dhikrPane = new LinearLayout(c);
        dhikrPane.setOrientation(LinearLayout.VERTICAL);
        dhikrBox.addView(dhikrPane, new LinearLayout.LayoutParams(-1, -1));
        dhikrPane.addView(header(dhikrTitle, dhikrIcon, R.drawable.ic_moon, dhikrWhen));
        dhikrText = fitted(Fonts.regular(c), 17, 19);
        dhikrText.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        dhikrPane.addView(dhikrText, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout foot = new LinearLayout(c);
        foot.setLayoutDirection(L.dir(c));
        foot.setGravity(Gravity.CENTER_VERTICAL);
        dhikrRef = label(11, Glass.TEXT, Fonts.regular(c));
        dhikrCount = label(11, Glass.SUB, Fonts.regular(c));
        dhikrCount.setGravity(Gravity.CENTER);
        dots = new DotsView(c, d);
        foot.addView(dhikrRef);
        foot.addView(dhikrCount, new LinearLayout.LayoutParams(0, -2, 1f));
        foot.addView(dots);
        dhikrPane.addView(foot);

        // ---- the week's weather, in the same card ----
        weatherPane = new LinearLayout(c);
        weatherPane.setOrientation(LinearLayout.VERTICAL);
        weatherPane.setVisibility(View.GONE);
        weatherTitle = label(13, Glass.TEXT, Fonts.medium(c));
        weatherNote = label(11, Glass.SUB, Fonts.regular(c));
        weatherPane.addView(header(weatherTitle, null, 0, weatherNote));
        LinearLayout week = new LinearLayout(c);
        week.setLayoutDirection(L.dir(c));
        week.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < 7; i++) {
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            col.setPadding(0, dp(5), 0, dp(5));
            if (i == 0) {
                GradientDrawable today = Glass.fill(0x1FFFFFFF, dp(10));
                today.setStroke(Math.max(1, dp(1)), 0x59FFFFFF);
                col.setBackground(today);
            }
            wDay[i] = label(12, Glass.TEXT, Fonts.medium(c));
            wIcon[i] = new WeatherIcon(c);
            wTemp[i] = label(13, Glass.TEXT, Fonts.bold(c));
            wRain[i] = label(10, 0xFF8FD0FF, Fonts.medium(c));
            wDay[i].setGravity(Gravity.CENTER_HORIZONTAL);
            wTemp[i].setGravity(Gravity.CENTER_HORIZONTAL);
            wRain[i].setGravity(Gravity.CENTER_HORIZONTAL);
            col.addView(wDay[i]);
            LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(dp(46), dp(46));
            il.topMargin = dp(2);
            col.addView(wIcon[i], il);
            col.addView(wTemp[i]);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2);
            rl.topMargin = dp(3);
            col.addView(wRain[i], rl);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1f);
            cp.setMarginStart(dp(3));
            cp.setMarginEnd(dp(3));
            week.addView(col, cp);
        }
        weatherPane.addView(week, new LinearLayout.LayoutParams(-1, 0, 1f));
        dhikrBox.addView(weatherPane, new LinearLayout.LayoutParams(-1, -1));
    }

    private int dp(float v) { return Math.round(v * d); }

    private GlassCard card(Backdrop b) {
        GlassCard g = new GlassCard(ctx, dp(18));
        g.source = b;
        g.tintColor = 0x261A1C24;
        g.even = true;
        g.setOrientation(LinearLayout.VERTICAL);
        g.setLayoutDirection(L.dir(ctx));
        g.setPadding(dp(14), dp(10), dp(14), dp(10));
        return g;
    }

    private TextView label(int sp, int color, android.graphics.Typeface face) {
        TextView t = new TextView(ctx);
        style(t, sp, color, face);
        return t;
    }

    private void style(TextView t, int sp, int color, android.graphics.Typeface face) {
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, (sp * d) * Fonts.k);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        t.setShadowLayer(dp(3), 0, dp(1), 0x80000000);
        t.setLayoutDirection(L.dir(ctx));
    }

    /** text that shrinks until all of it fits the room the card gives it */
    private WritingText fitted(android.graphics.Typeface face, int minSp, int maxSp) {
        WritingText t = new WritingText(ctx);
        style(t, maxSp, Glass.TEXT, face);
        t.setAutoSizeTextTypeUniformWithConfiguration(dp(minSp), dp(maxSp), Math.max(1, dp(1)), TypedValue.COMPLEX_UNIT_PX);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    static GradientDrawable headerLine(boolean ar) {
        return new GradientDrawable(ar ? GradientDrawable.Orientation.RIGHT_LEFT : GradientDrawable.Orientation.LEFT_RIGHT,
                new int[] {0x66FFFFFF, 0x00FFFFFF});
    }

    /** the title, a thin line that fades out, and what goes at the far end (an icon at the start, a note at the end) */
    private LinearLayout header(TextView title, ImageView icon, int iconRes, View note) {
        LinearLayout h = new LinearLayout(ctx);
        h.setLayoutDirection(L.dir(ctx));
        h.setGravity(Gravity.CENTER_VERTICAL);
        if (icon != null) {
            icon.setImageResource(iconRes);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(16), dp(16));
            ip.setMarginEnd(dp(6));
            h.addView(icon, ip);
        }
        h.addView(title);
        View line = new View(ctx);
        line.setBackground(headerLine(L.ar(ctx)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Math.max(1, dp(1)), 1f);
        lp.setMarginStart(dp(10));
        lp.setMarginEnd(dp(10));
        h.addView(line, lp);
        if (note != null) h.addView(note);
        return h;
    }

    // ---------- prayer ----------

    void refreshPrayer() {
        final boolean ar = L.ar(ctx);
        bg.execute(() -> {
            Calendar now = Place.calendar(ctx);
            double nowH = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0;
            LocalDate today = LocalDate.of(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
            double[] t = Place.times(ctx, today);
            int[] idx = {0, 2, 3, 4, 5};
            int next = -1;
            for (int i = 0; i < 5; i++) if (t[idx[i]] > nowH) { next = i; break; }
            double untilH;
            if (next == -1) {
                double[] tm = Place.times(ctx, today.plusDays(1));
                untilH = tm[0] + 24 - nowH;
            } else untilH = t[idx[next]] - nowH;
            int mins = (int) Math.round(untilH * 60);
            final String[] times = new String[5];
            for (int i = 0; i < 5; i++) times[i] = clock12(t[idx[i]]);
            final int nextIdx = next == -1 ? 0 : next;
            final boolean fri = Modes.friday(ctx), ram = Modes.ramadan(ctx);
            String ttl = (ar ? PRAYER_AR : PRAYER_EN)[idx[nextIdx]] + (ar ? " بعد " : " in ") + span(mins);
            if (fri && idx[nextIdx] == PrayerTimes.DHUHR) ttl = (ar ? "الجمعة بعد " : "Jumu'ah in ") + span(mins);
            if (ram) {
                // between Fajr and Maghrib: the fast is on, count down to the iftar; otherwise to the next Fajr (the imsak)
                if (nowH >= t[PrayerTimes.FAJR] && nowH < t[PrayerTimes.MAGHRIB]) ttl = (ar ? "الإفطار بعد " : "Iftar in ") + span((int) Math.round((t[PrayerTimes.MAGHRIB] - nowH) * 60));
                else {
                    double fajrH = nowH < t[PrayerTimes.FAJR] ? t[PrayerTimes.FAJR] : Place.times(ctx, today.plusDays(1))[PrayerTimes.FAJR] + 24;
                    ttl = (ar ? "الإمساك بعد " : "Imsak in ") + span((int) Math.round((fajrH - nowH) * 60));
                }
            }
            final double[] todayArr = t;
            final double[] tomorrowArr = Place.times(ctx, today.plusDays(1));
            final String title = ttl;
            final String key = title + times[0] + fri;
            main.post(() -> {
                todayPrayerHours = todayArr;
                tomorrowPrayerHours = tomorrowArr;
                paintPrayer(key, title, times, nextIdx);
                updatePrayerCountdown();
            });
        });
    }

    private void paintPrayer(String key, String title, String[] times, int next) {
        if (key.equals(lastPrayerKey)) return;
        lastPrayerKey = key;
        boolean ar = L.ar(ctx);
        upcoming = next;
        prayerTitle.setText(title);
        int[] idx = {0, 2, 3, 4, 5};
        for (int i = 0; i < 5; i++) {
            pName[i].setText(idx[i] == PrayerTimes.DHUHR && Modes.friday(ctx) ? (ar ? "الجمعة" : "Jumu'ah") : (ar ? PRAYER_AR : PRAYER_EN)[idx[i]]);
            pTime[i].setText(times[i]);
            boolean on = i == next;
            pName[i].setTextColor(on ? Glass.TEXT : 0x99F5F1E8);
            pTime[i].setTextColor(on ? Glass.TEXT : 0x80F5F1E8);
            if (on) {
                GradientDrawable g = Glass.fill(0x26FFFFFF, dp(10));
                g.setStroke(Math.max(1, dp(1)), 0x80FFFFFF);
                pCell[i].setBackground(g);
            } else pCell[i].setBackground(null);
        }
        notifyCards();
    }

    private String clock12(double h) { return Dates.hm(ctx, h); }

    /** when the countdown next reads differently, in milliseconds */
    private long prayerTickIn = 1000L;

    /**
     * Whole minutes, rounded up, and seconds only in the last one: a countdown of seconds redraws the card every second, which
     * a weak television cannot spare.
     */
    private String remaining(long rem, boolean ar) {
        long minutes = (rem + 59) / 60;
        long wait = rem > 60 ? rem - (minutes - 1) * 60 : 1;
        prayerTickIn = wait * 1000L - System.currentTimeMillis() % 1000L + 20L;
        if (rem <= 60) return L.digits(ctx, String.format(java.util.Locale.US, "%02d:%02d", rem / 60, rem % 60));
        long h = minutes / 60, m = minutes % 60;
        String hours = h == 0 ? "" : h + (ar ? " س" : " h");
        String mins = m == 0 ? "" : m + (ar ? " د" : " min");
        return L.digits(ctx, hours + (h > 0 && m > 0 ? (ar ? " و " : " ") : "") + mins);
    }

    private void updatePrayerCountdown() {
        if (todayPrayerHours == null || todayPrayerHours.length < 6) return;
        boolean ar = L.ar(ctx);
        boolean fri = Modes.friday(ctx);
        Calendar now = Place.calendar(ctx);
        double nowSec = now.get(Calendar.HOUR_OF_DAY) * 3600.0 + now.get(Calendar.MINUTE) * 60.0 + now.get(Calendar.SECOND);
        int[] idx = {0, 2, 3, 4, 5};

        // 1. Check if we are currently inside any prayer's Iqama window
        int iqamaPrayer = -1;
        double iqamaStart = 0, iqamaEnd = 0;
        for (int i = 0; i < 5; i++) {
            int pIdx = idx[i];
            int iqMin = PrayerAlarm.iqamaAfter(ctx, pIdx);
            if (iqMin <= 0) continue;
            double pSec = todayPrayerHours[pIdx] * 3600.0;
            double endSec = pSec + iqMin * 60.0;
            if (nowSec >= pSec && nowSec < endSec) {
                iqamaPrayer = pIdx;
                iqamaStart = pSec;
                iqamaEnd = endSec;
                break;
            }
        }

        if (iqamaPrayer >= 0) {
            prayerInIqama = true;
            String pLabel = (fri && iqamaPrayer == PrayerTimes.DHUHR) ? (ar ? "الجمعة" : "Jumu'ah") : (ar ? PRAYER_AR : PRAYER_EN)[iqamaPrayer];
            long rem = Math.max(0L, Math.round(iqamaEnd - nowSec));
            shortPrayer=(ar?"إقامة ":"Iqama · ")+pLabel;
            shortPrayerSub=ar?"استعد للصلاة":"Prepare for prayer";
            prayerCountLabel = ar ? ("المتبقي على إقامة " + pLabel) : ("Iqama for " + pLabel);
            prayerCountClock = remaining(rem, ar);
            prayerCountSub = ar ? "وقت الإقامة · استعد للصلاة" : "Iqama window · prepare for prayer";
            prayerProgress = (float) Math.max(0.0, Math.min(1.0, (nowSec - iqamaStart) / Math.max(1.0, iqamaEnd - iqamaStart)));
        } else {
            prayerInIqama = false;
            int nextSlot = -1;
            for (int i = 0; i < 5; i++) {
                if (todayPrayerHours[idx[i]] * 3600.0 > nowSec) { nextSlot = i; break; }
            }
            double nextSec, prevSec, nextHour;
            int nextPIdx;
            if (nextSlot == -1) {
                nextPIdx = PrayerTimes.FAJR;
                nextHour = tomorrowPrayerHours != null ? tomorrowPrayerHours[0] : todayPrayerHours[0];
                nextSec = (nextHour + 24.0) * 3600.0;
                prevSec = todayPrayerHours[PrayerTimes.ISHA] * 3600.0;
            } else {
                nextPIdx = idx[nextSlot];
                nextHour = todayPrayerHours[nextPIdx];
                nextSec = nextHour * 3600.0;
                prevSec = nextSlot > 0
                    ? todayPrayerHours[idx[nextSlot - 1]] * 3600.0
                    : (todayPrayerHours[PrayerTimes.ISHA] - 24.0) * 3600.0;
            }
            String pLabel = (fri && nextPIdx == PrayerTimes.DHUHR) ? (ar ? "الجمعة" : "Jumu'ah") : (ar ? PRAYER_AR : PRAYER_EN)[nextPIdx];
            long rem = Math.max(0L, Math.round(nextSec - nowSec));
            shortPrayer=(ar?"صلاة ":"Next · ")+pLabel;
            shortPrayerSub=clock12(nextHour);
            prayerCountLabel = ar ? ("المتبقي على صلاة " + pLabel) : ("Next prayer · " + pLabel);
            prayerCountClock = remaining(rem, ar);
            prayerCountSub = (ar ? "موعد الأذان · " : "Adhan at · ") + clock12(nextHour);
            double span = Math.max(60.0, nextSec - prevSec);
            prayerProgress = (float) Math.max(0.0, Math.min(1.0, (nowSec - prevSec) / span));
        }

        // the same words set again would lay the card out again, every second: only the digits change that often
        if (!android.text.TextUtils.equals(prayerCountTitle.getText(), prayerCountLabel)) prayerCountTitle.setText(prayerCountLabel);
        if (!android.text.TextUtils.equals(prayerCountDigits.getContentDescription(), prayerCountClock)) {
            prayerCountDigits.setContentDescription(prayerCountClock);
            prayerCountDigits.invalidate();
        }
        prayerCountDigits.setTextColor(prayerInIqama ? Glass.LIGHT : Glass.TEXT);
        if (!android.text.TextUtils.equals(prayerCountFooter.getText(), prayerCountSub)) prayerCountFooter.setText(prayerCountSub);
        prayerBar.setTarget(prayerProgress, prayerInIqama);
        if (prayerCountdownTurn && onPrayerFrame != null) onPrayerFrame.run();
    }

    private String span(int mins) {
        boolean ar = L.ar(ctx);
        int h = mins / 60, m = mins % 60;
        return L.digits(ctx, h > 0 ? (ar ? h + " س و " + m + " د" : h + "h " + m + "m") : (ar ? m + " د" : m + " min"));
    }

    // ---------- verse and adhkar ----------

    void mushafPlace() {
        boolean arr = L.ar(ctx);
        String page = Prefs.get(ctx, "mushaf_page", "");
        verseGo.setText(page.isEmpty() ? (arr ? "اقرأ" : "Read") : L.digits(ctx, (arr ? "تابع القراءة · صفحة " : "Continue · page ") + page));
    }

    /** as in the settings: a flat pill of glass, solid white while its card is chosen */
    void mushafFocus(boolean on) {
        verseGo.setBackground(SettingsLook.pill(on, dp(11)));
        verseGo.setTextColor(on ? SettingsLook.INK : Glass.TEXT);
        verseGo.setShadowLayer(on ? 0 : dp(3), 0, on ? 0 : dp(1), 0x80000000);
    }

    private void load() {
        final Context c = ctx.getApplicationContext();
        bg.execute(() -> {
            final boolean fri = Modes.friday(c);
            final Content.Verse[] v = Content.verses(c, fri ? "verses_friday.json" : "verses.json");
            final Content.Dhikr[] a = Content.adhkar(c);
            // Friday's list is written for another font: take the same ayat from the Mushaf's pages, with the font made for them
            android.graphics.Typeface face = null;
            if (fri) try {
                Mushaf m = new Mushaf(c);
                for (Content.Verse x : v) {
                    String[] k = x.key.split(":");
                    String text = m.ayahText(Integer.parseInt(k[0]) * 1000 + Integer.parseInt(k[1]));
                    if (!text.isEmpty()) { x.text = text; x.khatt = true; }
                }
                face = m.khatt;
            } catch (java.io.IOException | RuntimeException ignored) { }
            final android.graphics.Typeface pageFont = face;
            main.post(() -> {
                verses = v; adhkar = a; khatt = pageFont; kahf = fri;
                vi = v.length == 0 ? 0 : fri ? 0 : rnd.nextInt(v.length);
                verseHead.setText(L.ar(ctx) ? "المصحف الشريف" : "The Mushaf");
                di = 0; saying = null;
                // an Eid's takbeer or Arafah's dua comes first on its days
                for (int i = 0; i < a.length; i++) if ((a[i].when.equals("takbeer") || a[i].when.equals("arafah")) && Modes.dhikrNow(ctx, a[i].when, false)) di = i;
                dots.setCount(Math.min(12, Math.max(1, a.length)));
                if (running) { rotateVerse(); rotateDhikr(); scheduleRotations(); }
            });
        });
    }

    private void rotateVerse() {
        if (verses == null || verses.length == 0) return;
        // an ayah too long for the card is passed over: it is never cut, and never shrunk past reading
        Content.Verse next = verses[vi++ % verses.length];
        for (int tries = 1; tries < verses.length && !fits(next); tries++) next = verses[vi++ % verses.length];
        final Content.Verse v = next;
        Motion.words(() -> {
            verseText.setTypeface(verseFont(v));
            verseText.setText(dressed(v));
            verseText.write(200);
            main.post(this::notifyCards);
            verseRef.setText(v.surah + " · " + L.digits(ctx, String.valueOf(v.ayah)) + (kahf ? (L.ar(ctx) ? "  ·  اقرأ الكهف اليوم" : "  ·  read Al-Kahf today") : ""));
        }, verseText, verseRef);
    }

    private android.graphics.Typeface verseFont(Content.Verse v) { return v.khatt && khatt != null ? khatt : Fonts.quran(ctx); }

    private CharSequence dressed(Content.Verse v) {
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        sb.append("﴿").setSpan(new FontSpan(Fonts.brackets(ctx)), 0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append(v.text);
        sb.append("﴾").setSpan(new FontSpan(Fonts.brackets(ctx)), sb.length() - 1, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (v.khatt && khatt != null)
            for (int i = 0; i < sb.length(); i++) if (sb.charAt(i) == ' ') sb.setSpan(new android.text.style.ScaleXSpan(2.2f), i, i + 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }

    /** whether the whole ayah stands inside the card at the smallest size it is shown in */
    private boolean fits(Content.Verse v) {
        int w = verseText.getWidth(), h = verseText.getHeight() - verseText.getPaddingTop() - verseText.getPaddingBottom();
        if (w <= 0 || h <= 0) return v.text.length() <= 110;   // not laid out yet
        return smallest(verseText, dressed(v), verseFont(v), 15, w).getHeight() <= h;
    }

    /** the text as it would be laid out in this view at the smallest size it is shown in */
    private android.text.StaticLayout smallest(TextView in, CharSequence s, android.graphics.Typeface face, int size, int w) {
        android.text.TextPaint p = new android.text.TextPaint(in.getPaint());
        p.setTextSize(dp(size) * Fonts.k);
        p.setTypeface(face);
        android.text.StaticLayout.Builder b = android.text.StaticLayout.Builder.obtain(s, 0, s.length(), p, w).setLineSpacing(0, 1.15f).setIncludePad(false)
                .setBreakStrategy(in.getBreakStrategy()).setHyphenationFrequency(in.getHyphenationFrequency());
        if (android.os.Build.VERSION.SDK_INT >= 28) b.setUseLineSpacingFromFallbacks(true);
        return b.build();
    }

    /** a dhikr too long for the card, cut between its lines into parts that are shown one after another; the words are untouched */
    private java.util.List<String> parts(Content.Dhikr x) {
        java.util.List<String> out = new java.util.ArrayList<>();
        int w = dhikrText.getWidth(), h = dhikrText.getHeight() - dhikrText.getPaddingTop() - dhikrText.getPaddingBottom();
        if (w > 0 && h > 0) {
            android.text.StaticLayout l = smallest(dhikrText, Content.numbered(ctx, x.text, x.quran), x.quran ? Fonts.quran(ctx) : Fonts.regular(ctx), 17, w);
            for (int from = 0, n = l.getLineCount(); from < n; ) {
                int to = from;
                while (to < n && l.getLineBottom(to) - l.getLineTop(from) <= h) to++;
                if (to == from) to++;
                out.add(x.text.substring(l.getLineStart(from), l.getLineEnd(to - 1)).trim());
                from = to;
            }
        }
        if (out.isEmpty()) out.add(x.text);
        return out;
    }

    private Content.Dhikr saying;
    private java.util.List<String> sayingParts;
    private int sayingPart;
    private boolean waited;

    private void rotateDhikr() {
        if (adhkar == null || adhkar.length == 0) return;
        // right after the card is built it has no width to cut a long dhikr by: wait a moment, once
        if (dhikrText.getWidth() == 0 && !waited) { waited = true; main.postDelayed(this::rotateDhikr, 300); return; }
        final boolean morning = Dates.morning(Calendar.getInstance());
        // the rest of a long one comes before the next
        if (saying != null && sayingPart + 1 < sayingParts.size()) { sayingPart++; showDhikr(morning); return; }
        Content.Dhikr pick = null;
        int at = di;
        for (int tries = 0; tries < adhkar.length && pick == null; tries++) {
            Content.Dhikr x = adhkar[di++ % adhkar.length];
            if (Modes.dhikrNow(ctx, x.when, morning)) pick = x;
        }
        if (pick == null) return;
        saying = pick;
        sayingParts = parts(pick);
        sayingPart = 0;
        showDhikr(morning);
    }

    private void showDhikr(final boolean morning) {
        final Content.Dhikr p = saying;
        final String words = sayingParts.get(sayingPart);
        final String which = sayingParts.size() < 2 ? "" : "  ·  " + L.digits(ctx, (sayingPart + 1) + "/" + sayingParts.size());
        final int pos = (di - 1) % Math.max(1, dots.count);
        final boolean ar = L.ar(ctx);
        Motion.words(() -> {
            dhikrTitle.setText(ar ? (morning ? "أذكار الصباح" : "أذكار المساء") : (morning ? "Morning adhkar" : "Evening adhkar"));
            dhikrIcon.setImageResource(morning ? R.drawable.ic_sun : R.drawable.ic_moon);
            dhikrWhen.setText(morning ? (ar ? "حتى الضحى" : "until Duha") : (ar ? "حتى الفجر" : "until Fajr"));
            dhikrText.setTypeface(p.quran ? Fonts.quran(ctx) : Fonts.regular(ctx));
            dhikrText.setText(Content.numbered(ctx, words, p.quran));
            notifyCards();
            dhikrText.write(200);
            dhikrRef.setText(L.digits(dhikrRef.getContext(), p.source));
            dhikrCount.setText((p.count > 1 ? (ar ? L.digits(ctx, p.count + " مرات") : p.count + " times") : (ar ? "مرة واحدة" : "Once")) + which);
            dots.setIndex(pos);
        }, dhikrText, dhikrRef, dhikrCount);
    }

    private void scheduleRotations() {
        main.removeCallbacks(rotateCards);
        main.removeCallbacks(tickPrayer);
        main.postDelayed(rotateCards, CARD_TURN_MS);
        if (prayerCountdownTurn) main.postDelayed(tickPrayer, prayerTickIn);
    }

    private long stoppedAt;

    void start() {
        if (running) return;
        running = true;
        refreshPrayer();
        if (verses == null) load();
        else {
            // back after a moment: what was on the cards is still there, nothing is written again
            if (android.os.SystemClock.elapsedRealtime() - stoppedAt > 5 * 60_000L) { rotateVerse(); rotateDhikr(); }
            scheduleRotations();
        }
        showPane();
        showPrayerPane();
    }

    void stop() {
        running = false;
        if (prayerFade != null) prayerFade.cancel();
        stoppedAt = android.os.SystemClock.elapsedRealtime();
        main.removeCallbacks(rotateCards);
        main.removeCallbacks(tickPrayer);
    }

    /** Lightweight smooth-animated progress bar for the Prayer / Iqama countdown card. */
    static final class PrayerBarView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float u;
        private final boolean rtl;
        private float current, target;
        private boolean iqama;

        PrayerBarView(Context c, float unit, boolean arabic) {
            super(c);
            u = unit;
            rtl = arabic;
        }

        void setTarget(float f, boolean inIqama) {
            target = Math.max(0f, Math.min(1f, f));
            iqama = inIqama;
            if (Access.reduced(getContext()) || Math.abs(target - current) < 0.002f) {
                current = target;
                invalidate();
            } else {
                postInvalidateOnAnimation();
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            if (Math.abs(target - current) >= 0.001f) {
                current += (target - current) * 0.22f;
                postInvalidateOnAnimation();
            } else {
                current = target;
            }
            float barH = Math.max(3f, 4f * u);
            float cy = h / 2f;
            float r = barH / 2f;
            paint.setColor(0x33FFFFFF);
            c.drawRoundRect(0, cy - r, w, cy + r, r, r, paint);
            float fillW = Math.max(barH, w * current);
            paint.setColor(iqama ? Glass.LIGHT : Glass.GOLD);
            if (rtl) {
                c.drawRoundRect(w - fillW, cy - r, w, cy + r, r, r, paint);
                paint.setColor(0xFFFFFFFF);
                c.drawCircle(Math.max(r * 1.6f, w - fillW), cy, r * 1.45f, paint);
            } else {
                c.drawRoundRect(0, cy - r, fillW, cy + r, r, r, paint);
                paint.setColor(0xFFFFFFFF);
                c.drawCircle(Math.min(w - r * 1.6f, fillW), cy, r * 1.45f, paint);
            }
        }
    }

    /** a row of small dots, one lit: where this one stands among the adhkar */
    static final class DotsView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float u;
        int count = 12, index;

        DotsView(Context c, float unit) { super(c); u = unit; setMinimumHeight(Math.round(8 * u)); }

        void setCount(int n) { count = n; requestLayout(); invalidate(); }
        void setIndex(int i) { if (i != index) { index = i; invalidate(); } }

        @Override
        protected void onMeasure(int w, int h) { setMeasuredDimension(Math.round(count * 12 * u), Math.round(10 * u)); }

        @Override
        protected void onDraw(Canvas c) {
            for (int i = 0; i < count; i++) {
                p.setColor(i == index ? 0xFFFFFFFF : 0x59FFFFFF);
                c.drawCircle((i + 0.5f) * 12 * u, getHeight() / 2f, (i == index ? 3.2f : 2.6f) * u, p);
            }
        }
    }
}
