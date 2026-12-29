package com.sidra.tv;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.Calendar;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The screensaver: photos, the clock, a verse, the next prayer, Ramadan and the next occasion. Views only; the clock ticks once a minute, the verse every minute. */
final class SaverView extends FrameLayout {
    private static final int W = 1280;
    private static final int CLOCK_SIZE = 210, VERSE_W = 760;
    private boolean analog;
    private FrameLayout clockBox;   // exactly as tall as the digits, so the space around them is what the eye sees
    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private float u;
    private boolean ar;
    private Backdrop backdrop;
    private WeatherIcon wIcon;
    private TextView hijri, greg, wTemp, wCity, time, vTitle, vText, vRef;
    private TextView pLabel, pTitle, pSub, rLabel, rBig, rSub, oLabel, oBig, oSub, tzLine;
    private Content.Verse[] verses;
    private int vi;
    private boolean running;
    private TextView soundLine;
    private android.widget.LinearLayout soundRow;
    private SoundBars soundBars;
    private String ownSound;
    private java.util.Map<String, Integer> sceneMix;
    private boolean sceneRadio;
    private final BroadcastReceiver nowTick = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { paintSound(); } };
    private final SaverSound sound = new SaverSound();

    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { paintClock(); loadInfo(); }
    };
    private final Runnable nextVerse = new Runnable() {
        @Override public void run() { showVerse(); if (running) main.postDelayed(this, 60_000); }
    };

    private int px(float v) { return Math.round(v * u); }

    SaverView(Context ctx) {
        super(ctx);
        u = getResources().getDisplayMetrics().widthPixels / (float) W;
        ar = L.ar(ctx);

        FrameLayout root = this;
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root.setBackgroundColor(0xFF000000);
        backdrop = new Backdrop(ctx, 3 * 60_000L);
        backdrop.allowLive = true;
        backdrop.depthUse = DepthScenes.SAVER;
        backdrop.drift = true;
        root.addView(backdrop, new FrameLayout.LayoutParams(-1, -1));
        View scrim = new View(getContext());
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0x55000000, 0x00000000, 0x33000000, 0xE6000000}));
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        soundLine = tv(13, Glass.GOLD, Fonts.medium(getContext()));
        soundLine.setSingleLine(true);
        soundLine.setEllipsize(android.text.TextUtils.TruncateAt.END);
        soundLine.setMaxWidth(px(520));
        // what is playing, with moving bars; to look at only, no buttons
        soundRow = new android.widget.LinearLayout(getContext());
        soundRow.setGravity(Gravity.CENTER);
        soundRow.setLayoutDirection(L.dir(getContext()));
        soundRow.setVisibility(View.GONE);
        soundBars = new SoundBars(getContext());
        android.widget.LinearLayout.LayoutParams bl = new android.widget.LinearLayout.LayoutParams(px(22), px(17));
        bl.setMarginEnd(px(10));
        soundRow.addView(soundBars, bl);
        soundRow.addView(soundLine);
        soundRow.setBackground(Glass.fill(0x99101218, px(18)));
        soundRow.setPadding(px(16), px(7), px(16), px(7));
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        sp.topMargin = px(30);
        root.addView(soundRow, sp);

        float right = 1230;   // the right edge of the content, in grid units
        hijri = tv(26, Glass.TEXT, Fonts.medium(getContext())); put(root, hijri, 700, 26, right - 700, true);
        boolean alike = Dates.alike(getContext());
        greg = alike ? tv(26, Glass.TEXT, Fonts.medium(getContext())) : tv(13, Glass.SUB, Fonts.regular(getContext()));
        put(root, greg, 700, 66, right - 700, true);
        // the weather in the top corner: the coloured picture, and beside it the temperature and the city
        float textX = 43;
        if (Weather.pictures(getContext())) {
            wIcon = new WeatherIcon(getContext());
            wIcon.setVisibility(View.INVISIBLE);
            placeRaw(root, wIcon, ar ? 36 : W - 36 - 72, 22, 72, 72);
            textX = 118;
        }
        wTemp = tv(24, Glass.TEXT, Fonts.medium(getContext())); put(root, wTemp, textX, 26, 400, false);
        wCity = tv(13, Glass.SUB, Fonts.regular(getContext())); put(root, wCity, textX, 66, 400, false);

        // the middle of the screen: the clock, the city's time and the verse, one under the other on the same centre line
        LinearLayout middle = new LinearLayout(getContext());
        middle.setOrientation(LinearLayout.VERTICAL);
        middle.setGravity(Gravity.CENTER);
        middle.setClipChildren(false);
        clockBox = new FrameLayout(getContext());
        clockBox.setClipChildren(false);
        time = tv(CLOCK_SIZE, Glass.TEXT, Fonts.bold(getContext()));
        time.setGravity(Gravity.CENTER_HORIZONTAL);
        time.setSingleLine(true);
        clockBox.addView(time, new FrameLayout.LayoutParams(-1, -2));
        middle.addView(clockBox, new LinearLayout.LayoutParams(-1, px(CLOCK_SIZE * 0.6f)));
        analog = Prefs.get(getContext(), "saver_clock", "digital").equals("analog");
        // a large dial has no room above the verse: the two stand side by side, on the sides the person chose
        String order = Prefs.get(getContext(), "saver_layout", "");
        int size = Prefs.number(getContext(), "saver_clock_size", 80, 50, 140);
        boolean side = analog && (order.equals("right") || order.equals("left") || (order.isEmpty() && size > 80));
        if (analog) {
            if (!side) size = Math.min(size, 100);
            clockBox.setVisibility(GONE);
            dial = new ClockFace(getContext(), true);
            middle.addView(dial, new LinearLayout.LayoutParams(px(3 * size), px(3 * size)));
        } else {
            LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(px(260), Math.max(3, px(4)));
            line.topMargin = px(18);
            dial = new ClockFace(getContext(), false);
            middle.addView(dial, line);
        }
        depthClock(DepthScenes.active(getContext(), DepthScenes.SAVER) != null);
        tzLine = tv(14, 0xE6FFFFFF, Fonts.medium(getContext()));
        tzLine.setText(ar ? "بتوقيت " + Place.name(getContext()) : Place.name(getContext()) + " time");
        tzLine.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = px(8);
        middle.addView(tzLine, tl);

        LinearLayout vc = new LinearLayout(getContext());
        vc.setOrientation(LinearLayout.VERTICAL);
        vc.setLayoutDirection(L.dir(getContext()));
        vc.setBackground(Glass.panel(px(14)));
        vc.setPadding(px(24), px(12), px(24), px(12));
        // the same head as the cards of the home: the picture, the title, the fading line
        vTitle = tv(13, Glass.TEXT, Fonts.medium(getContext()));
        vText = tv(20, Glass.TEXT, Fonts.quran(getContext()));
        vText.setPadding(0, px(6), 0, px(4));
        vText.setLineSpacing(0, 1.3f);
        vText.setGravity(Gravity.CENTER);
        // a long verse shrinks to fit the room it has instead of growing the card
        vText.setAutoSizeTextTypeUniformWithConfiguration(Math.round(12 * u), Math.round(20 * u * Fonts.k), 1, android.util.TypedValue.COMPLEX_UNIT_PX);
        vRef = tv(12, Glass.SUB, Fonts.regular(getContext()));
        vTitle.setText(ar ? "آية كريمة" : "Verse");
        LinearLayout head = new LinearLayout(getContext());
        head.setLayoutDirection(L.dir(getContext()));
        head.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.ImageView book = new android.widget.ImageView(getContext());
        book.setImageResource(R.drawable.ic_book);
        book.setColorFilter(Glass.TEXT);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(px(16), px(16));
        bp.setMarginEnd(px(6));
        head.addView(book, bp);
        head.addView(vTitle);
        View fade = new View(getContext());
        fade.setBackground(new android.graphics.drawable.GradientDrawable(ar ? android.graphics.drawable.GradientDrawable.Orientation.RIGHT_LEFT : android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, new int[] {0x66FFFFFF, 0x00FFFFFF}));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(0, Math.max(1, px(1)), 1f);
        fp.setMarginStart(px(10));
        head.addView(fade, fp);
        vc.addView(head, new LinearLayout.LayoutParams(-1, -2));
        vc.addView(vText, new LinearLayout.LayoutParams(-1, px(66)));
        vRef.setGravity(ar ? Gravity.RIGHT : Gravity.LEFT);
        vc.addView(vRef, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(px(side ? 620 : VERSE_W), -2);   // as tall as the verse needs
        if (!side) {
            vl.topMargin = px(14);
            middle.addView(vc, vl);
        } else {
            ((LinearLayout.LayoutParams) tzLine.getLayoutParams()).topMargin = px(14);
            LinearLayout both = new LinearLayout(getContext());
            both.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            both.setGravity(Gravity.CENTER);
            boolean clockRight = order.equals("right") || (order.isEmpty() && ar);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, -2);
            if (clockRight) {
                vl.rightMargin = px(64);
                both.addView(vc, vl);
                both.addView(middle, cl);
            } else {
                vl.leftMargin = px(64);
                both.addView(middle, cl);
                both.addView(vc, vl);
            }
            middle = both;
        }
        boolean held = DepthScenes.active(getContext(), DepthScenes.SAVER) != null;   // the clock of a scene owns the middle: the verse stands under it
        placeRaw(root, middle, 0, held ? 345 : 104, W, held ? 200 : 466);   // between the top corners and the line above the bottom row

        View line = new View(getContext());
        line.setBackgroundColor(0x33FFFFFF);
        placeRaw(root, line, 43, 574, 1187, 1);
        pLabel = tv(12, Glass.GOLD, Fonts.regular(getContext())); put(root, pLabel, 900, 592, 330, true);
        pTitle = tv(30, Glass.TEXT, Fonts.bold(getContext())); put(root, pTitle, 800, 612, 430, true);
        pSub = tv(14, Glass.SUB, Fonts.regular(getContext())); put(root, pSub, 800, 662, 430, true);
        rLabel = tv(12, Glass.GOLD, Fonts.regular(getContext())); center(root, rLabel, 592);
        rBig = tv(30, Glass.TEXT, Fonts.bold(getContext())); center(root, rBig, 612);
        rSub = tv(13, Glass.SUB, Fonts.regular(getContext())); center(root, rSub, 662);
        oLabel = tv(12, Glass.GOLD, Fonts.regular(getContext())); put(root, oLabel, 43, 592, 430, false);
        oBig = tv(30, Glass.TEXT, Fonts.bold(getContext())); put(root, oBig, 43, 612, 430, false);
        oSub = tv(14, Glass.SUB, Fonts.regular(getContext())); put(root, oSub, 43, 662, 430, false);
        part("date",hijri,greg);part("weather",wTemp,wCity,wIcon);
        part("verse",vc);part("zone",tzLine);part("clock",clockBox,dial);
        part("season",rLabel,rBig,rSub);part("occasion",oLabel,oBig,oSub);
        part("prayer",pLabel,pTitle,pSub);part("track",soundRow);
        // the city's time belongs to the clock, and the line belongs to the cards under it
        if("0".equals(Prefs.get(getContext(),"sv_clock","1")))tzLine.setAlpha(0f);
        if("0".equals(Prefs.get(getContext(),"sv_cards","1")))line.setAlpha(0f);
    }
    private void part(String key,View... views){
        boolean card="verse".equals(key)||"prayer".equals(key)||"season".equals(key)||"occasion".equals(key);
        if("0".equals(Prefs.get(getContext(),"sv_"+key,"1"))||card&&"0".equals(Prefs.get(getContext(),"sv_cards","1")))
            for(View child:views)if(child!=null)child.setAlpha(0f);
    }

    /** hug the screen's right (Arabic) or left (English) edge */
    private void put(FrameLayout root, TextView t, float x, float y, float w, boolean rightSide) {
        t.setGravity(ar == rightSide ? Gravity.RIGHT : Gravity.LEFT);
        placeRaw(root, t, ar ? x : W - x - w, y, w, -1);
        if (!ar) t.setGravity(rightSide ? Gravity.LEFT : Gravity.RIGHT);
    }

    private void center(FrameLayout root, TextView t, float y) {
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        placeRaw(root, t, 540, y, 200, -1);
    }

    private void placeRaw(FrameLayout root, View v, float x, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(w), h < 0 ? -2 : px(h));
        lp.leftMargin = px(x);
        lp.topMargin = px(y);
        root.addView(v, lp);
    }

    private TextView tv(float size, int color, android.graphics.Typeface face) {
        TextView t = new TextView(getContext());
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        t.setShadowLayer(Math.max(2, 4 * u), 0, Math.max(1, 1.5f * u), 0xB3000000);   // readable over any photo
        t.setLayoutDirection(L.dir(getContext()));
        return t;
    }

    private void paintSound() {
        String line = QuranPlayer.active() ? QuranPlayer.label(getContext()) : ownSound;
        soundRow.setVisibility(line == null ? View.GONE : View.VISIBLE);
        if (line != null) soundLine.setText(line);
        soundBars.setMoving(!(QuranPlayer.active() && QuranPlayer.paused));
    }

    /** shows a relax scene: its own photos and sound instead of the person's choices. Call before start() */
    /** someone else is already making the sound: the Quran scene */
    boolean quiet;

    private View dial;   // the dial, or the line under the digits: the clock's own pieces

    /** a depth scene carries a digital clock of its own between its layers: the saver's clock steps aside */
    private void depthClock(boolean deep) {
        if (!analog) clockBox.setVisibility(deep ? GONE : VISIBLE);
        if (dial != null) dial.setVisibility(deep ? GONE : VISIBLE);
        FrameLayout.LayoutParams sp = (FrameLayout.LayoutParams) soundRow.getLayoutParams();   // the clock owns the top edge: what is playing stands under it
        sp.topMargin = px(deep ? 70 : 30);
        soundRow.setLayoutParams(sp);
    }

    void scene(String source, String mix, boolean radio) {
        depthClock(false);
        backdrop.use(source);
        sceneMix = MixPlayer.parse(mix);
        sceneRadio = radio;
    }

    void start() {
        running = true;
        getContext().registerReceiver(nowTick, new IntentFilter("com.sidra.tv.NOW"), Context.RECEIVER_NOT_EXPORTED);
        getContext().registerReceiver(tick, new IntentFilter(Intent.ACTION_TIME_TICK));
        backdrop.start();
        Context app = getContext().getApplicationContext();
        String playing;
        if (quiet) playing = null;
        else if (sceneMix == null) playing = sound.start(app);
        else {
            QuranPlayer.stop(app);
            String own = Prefs.get(app, "scene_sound", "scene");   // "scene", or one of the app's sounds over these photos
            if (!own.equals("scene")) playing = sound.play(app, own);
            else playing = sceneRadio ? sound.play(app, SaverSound.RADIO) : sound.blend(app, sceneMix);
        }
        ownSound = QuranPlayer.active() ? null : playing;
        paintSound();
        paintClock();
        loadInfo();
        bg.execute(() -> {
            final Content.Verse[] v = Content.verses(getContext().getApplicationContext());
            main.post(() -> { verses = v; vi = v.length == 0 ? 0 : new Random().nextInt(v.length); if (running) { showVerse(); main.postDelayed(nextVerse, 60_000); } });
        });
    }

    void stop() {
        running = false;
        main.removeCallbacks(nextVerse);
        backdrop.stop();
        sound.stop();
        try { getContext().unregisterReceiver(nowTick); } catch (RuntimeException ignored) { }
        try { getContext().unregisterReceiver(tick); } catch (RuntimeException ignored) { }
        AppIcons.drop();
    }

    private void showVerse() {
        if (verses == null || verses.length == 0) return;
        Content.Verse v = verses[vi++ % verses.length];
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        sb.append("﴿").setSpan(new FontSpan(Fonts.brackets(getContext())), 0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append(v.text);
        sb.append("﴾").setSpan(new FontSpan(Fonts.brackets(getContext())), sb.length() - 1, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        Motion.words(() -> {
            vText.setText(sb);
            vRef.setText(v.surah + " · " + L.digits(getContext(), String.valueOf(v.ayah)));
        }, vText, vRef);
    }

    private void paintClock() {
        Calendar now = Calendar.getInstance();
        String[] t = Dates.clock(getContext(), now);
        android.text.SpannableString ts = clockText(t[0], t[1]);
        if (analog) time.setText(ts);
        else {
            ClockTransition.update(time, ts);
            trimClock();
        }
        String g = Dates.gregorian(getContext(), now);
        String lunar = g.substring(0, g.indexOf(ar ? '،' : ',')) + (ar ? "، " : ", ") + Dates.hijri(getContext(), now);
        String solar = g + L.digits(getContext(), " " + now.get(Calendar.YEAR));
        // the upper line is the large one: it takes the calendar the person put first
        boolean first = Dates.gregFirst(getContext());
        hijri.setText(first ? solar : lunar);
        greg.setText(first ? lunar : solar);
    }

    /** the digits large and the am/pm letter small, with the colon and the letter in gold */
    private static android.text.SpannableString clockText(String digits, String period) {
        android.text.SpannableString ts = new android.text.SpannableString((digits + " " + period).trim());
        int cut = digits.length();
        ts.setSpan(new android.text.style.RelativeSizeSpan(0.2f), cut, ts.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ts.setSpan(new android.text.style.ForegroundColorSpan(Glass.GOLD), cut, ts.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int colon = digits.indexOf(':');
        if (colon >= 0) ts.setSpan(new android.text.style.ForegroundColorSpan(Glass.GOLD), colon, colon + 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return ts;
    }

    /** the font leaves a lot of empty room above and below its digits: shift the text so the box holds the digits and nothing else */
    private void trimClock() {
        android.graphics.Rect digit = new android.graphics.Rect();
        String eight = L.digits(getContext(), "8");
        time.getPaint().getTextBounds(eight, 0, eight.length(), digit);
        android.graphics.Paint.FontMetricsInt fm = time.getPaint().getFontMetricsInt();
        FrameLayout.LayoutParams in = new FrameLayout.LayoutParams(-1, fm.descent - fm.ascent + px(8));
        in.topMargin = fm.ascent - digit.top;   // from the top of the text to the top of a digit, taken away
        time.setLayoutParams(in);
        ViewGroup.LayoutParams box = clockBox.getLayoutParams();
        box.height = digit.height();
        clockBox.setLayoutParams(box);
    }

    /** weather, prayer, Ramadan and the occasion: all worked out on the background thread */
    private void loadInfo() {
        bg.execute(() -> {
            final Weather.Now w = Weather.get(getContext().getApplicationContext());
            Calendar now = Place.calendar(getContext());
            LocalDate today = LocalDate.of(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
            double nowH = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0;
            double[] t = Place.times(getContext(), today);
            int[] idx = {0, 2, 3, 4, 5};
            int next = -1;
            for (int i : idx) if (t[i] > nowH) { next = i; break; }
            double untilH;
            if (next == -1) { next = 0; untilH = Place.times(getContext(), today.plusDays(1))[0] + 24 - nowH; }
            else untilH = t[next] - nowH;
            String[] nm = ar ? new String[] {"الفجر", "", "الظهر", "العصر", "المغرب", "العشاء"} : new String[] {"Fajr", "", "Dhuhr", "Asr", "Maghrib", "Isha"};
            final String pTime = Dates.hm(getContext(), t[next]);
            final String pT = nm[next] + " " + pTime;
            int mins = (int) Math.round(untilH * 60);
            final String pS = (ar ? "بعد " : "in ") + L.digits(getContext(), ar ? (mins / 60) + " ساعات و " + (mins % 60) + " دقيقة" : (mins / 60) + "h " + (mins % 60) + "m");
            final Occasions.Next ram = Occasions.ramadan(getContext(), today);
            final Occasions.Next occ = Occasions.next(getContext(), today, true);
            main.post(() -> {
                if (w != null) {
                    if (wIcon != null) {
                        wIcon.set(w.code, w.night, Weather.motion(getContext()));
                        wIcon.setVisibility(View.VISIBLE);
                    }
                    wTemp.setText(L.digits(getContext(), w.temp + "°  ") + Weather.describe(getContext(), w.code));
                    wCity.setText((Place.name(getContext()) + "  ·  ") + L.digits(getContext(), w.hi + "° / " + w.lo + "°"));
                }
                pLabel.setText(ar ? "الصلاة القادمة" : "Next prayer");
                pTitle.setText(pT);
                pSub.setText(pS);
                if (ram != null) {
                    rLabel.setText(ram.name);
                    rBig.setText(L.digits(getContext(), ram.days + (ar ? " يوم" : " days")));
                    rSub.setText(Dates.gregorian(getContext(), cal(ram.date)) + (ar ? " · متوقع" : " · expected"));
                }
                if (occ != null) {
                    oLabel.setText(ar ? "المناسبة القادمة" : "Next occasion");
                    oBig.setText(occ.name);
                    oSub.setText((occ.days == 0 ? (ar ? "اليوم" : "Today") : (ar ? "بعد " : "in ") + L.digits(getContext(), occ.days + (ar ? " يوم" : " days"))) + " · " + Dates.gregorian(getContext(), cal(occ.date)));
                }
            });
        });
    }

    private static Calendar cal(LocalDate d) {
        Calendar c = Calendar.getInstance();
        c.set(d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth());
        return c;
    }
}
