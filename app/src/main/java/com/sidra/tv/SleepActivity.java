package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/**
 * Calm sleep. First the person picks how long and what happens; then a night sky with the chosen sound, while the sound gets quieter
 * and the screen darker along {@link SleepCurve}. At the end the screen stays black and the TV is left free to switch itself off.
 */
public class SleepActivity extends Activity {
    /** true from the end of a session until someone presses a key: the screensaver stays black and silent */
    static volatile boolean slept;

    private static final int[] MINUTES = {15, 30, 60, 120};
    private final Handler h = new Handler(Looper.getMainLooper());
    private final SaverSound sound = new SaverSound();
    private boolean ar, running;
    private float u;
    private int minutes;
    private long startedAt, litUntil;
    private FrameLayout root;
    private SleepCurve curve;
    private View shade;
    private TextView clock, left, endLabel;

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ar = L.ar(this);
        u = getResources().getDisplayMetrics().widthPixels / 1920f;
        minutes = number(Prefs.get(this, "sleep_min", "30"));
        root = new FrameLayout(this);
        root.setLayoutDirection(L.dir(this));
        setContentView(root);
        showSetup();
    }

    private static int number(String s) { try { return Integer.parseInt(s); } catch (NumberFormatException e) { return 30; } }

    private int px(float v) { return Math.round(v * u); }

    private TextView text(String s, float size, int color, android.graphics.Typeface face) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private String mins(int m) { return L.digits(this, m + (ar ? " دقيقة" : " min")); }

    private boolean option(String key) { return !"0".equals(Prefs.get(this, key, "1")); }

    private boolean shutDown() { return "1".equals(Prefs.get(this, "sleep_off", "0")); }

    private String soundMode() { return Prefs.get(this, "sleep_sound", SaverSound.NATURE); }

    // ---------- choosing ----------

    private void showSetup() {
        root.removeAllViews();
        SettingsLook.background(this, root);

        GlassCard card = new GlassCard(this, px(40));
        SettingsLook.card(card, false);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setLayoutDirection(L.dir(this));
        card.setPadding(px(60), px(26), px(60), px(30));
        card.setClipChildren(false);
        card.setClipToPadding(false);
        ImageView moon = new ImageView(this);
        moon.setImageResource(R.drawable.ic_moon);
        moon.setColorFilter(0xFFD9C39A);
        card.addView(moon, new LinearLayout.LayoutParams(px(54), px(54)));
        add(card, text(ar ? "النوم الهادئ" : "Calm sleep", 46, 0xFFFFFFFF, Fonts.bold(this)), 6);
        add(card, text(ar ? "اختر مدة الجلسة" : "How long should it last?", 26, Glass.SUB, Fonts.regular(this)), 2);

        LinearLayout chips = new LinearLayout(this);
        chips.setLayoutDirection(L.dir(this));
        final TextView[] chip = new TextView[MINUTES.length];
        for (int i = 0; i < MINUTES.length; i++) {
            final int m = MINUTES[i];
            chip[i] = text(mins(m), 26, 0xFFFFFFFF, Fonts.medium(this));
            chip[i].setPadding(px(30), px(10), px(30), px(12));
            focusable(chip[i], () -> {
                minutes = m;
                Prefs.put(this, "sleep_min", String.valueOf(m));
                endLabel.setText(mins(m));
                for (int j = 0; j < chip.length; j++) paintChip(chip[j], MINUTES[j] == minutes, chip[j].isFocused());
            });
            chip[i].setOnFocusChangeListener((v, f) -> paintChip((TextView) v, m == minutes, f));
            paintChip(chip[i], m == minutes, false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMarginStart(px(8));
            lp.setMarginEnd(px(8));
            chips.addView(chip[i], lp);
        }
        add(card, chips, 18);

        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, px(140));
        cl.topMargin = px(22);
        card.addView(new SleepCurve(this), cl);
        LinearLayout ends = new LinearLayout(this);
        ends.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);   // the graph runs left to right
        ends.addView(text(mins(0), 24, Glass.SUB, Fonts.regular(this)));
        ends.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        endLabel = text(mins(minutes), 24, Glass.SUB, Fonts.regular(this));
        ends.addView(endLabel);
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(-1, -2);
        el.topMargin = px(6);
        card.addView(ends, el);

        card.addView(check("sleep_fade", ar ? "خفض الصوت تدريجياً" : "Lower the sound gradually"), line(18));
        card.addView(check("sleep_dim", ar ? "تعتيم الشاشة تدريجياً" : "Darken the screen gradually"), line(4));
        card.addView(check("sleep_stop", ar ? "إيقاف الصوت عند انتهاء المؤقت" : "Stop the sound when time is up"), line(4));

        final TextView off = text("", 26, 0xFFFFFFFF, Fonts.medium(this));
        off.setPadding(px(20), px(9), px(20), px(11));
        final Runnable paintOff = () -> off.setText((shutDown() ? "●   " : "○   ") + (ar ? "إطفاء التلفزيون عند انتهاء المؤقت" : "Turn the TV off when time is up"));
        paintOff.run();
        focusable(off, () -> {
            if (!shutDown() && RemoteAccess.live == null) {   // switching the TV off needs the accessibility switch
                android.widget.Toast.makeText(this, ar ? "فعّل «سِدرة» من تسهيلات الوصول أولاً" : "First switch Sidra on under Accessibility", android.widget.Toast.LENGTH_LONG).show();
                try { startActivity(new android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)); } catch (RuntimeException ignored) { }
            }
            Prefs.put(this, "sleep_off", shutDown() ? "0" : "1");
            paintOff.run();
        });
        rowLook(off, false);
        off.setOnFocusChangeListener((v, f) -> rowLook(off, f));
        card.addView(off, line(0));

        final TextView snd = text("", 26, 0xFFFFFFFF, Fonts.medium(this));
        snd.setPadding(px(20), px(9), px(20), px(11));
        final Runnable paintSound = () -> snd.setText((ar ? "الصوت: " : "Sound: ") + SaverSound.modeName(this, soundMode()));
        paintSound.run();
        focusable(snd, () -> { Prefs.put(this, "sleep_sound", SaverSound.next(soundMode())); paintSound.run(); });
        rowLook(snd, false);
        snd.setOnFocusChangeListener((v, f) -> rowLook((TextView) v, f));
        card.addView(snd, line(4));

        final TextView go = text(ar ? "ابدأ الجلسة" : "Start", 30, 0xFF1C1C1E, Fonts.bold(this));
        go.setPadding(px(70), px(12), px(70), px(15));
        go.setBackground(Glass.fill(0xFFD9C39A, px(40)));
        focusable(go, this::begin);
        go.setOnFocusChangeListener((v, f) -> {
            v.setBackground(Glass.fill(f ? 0xFFFFFFFF : 0xFFD9C39A, px(40)));
            v.animate().scaleX(f ? 1.07f : 1f).scaleY(f ? 1.07f : 1f).setDuration(160).start();
        });
        add(card, go, 18);

        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(px(900), -2);
        at.gravity = Gravity.CENTER;
        root.addView(card, at);
        go.requestFocus();
    }

    private void add(LinearLayout to, View v, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = px(top);
        to.addView(v, lp);
    }

    private LinearLayout.LayoutParams line(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = px(top);
        return lp;
    }

    private void focusable(View v, Runnable click) {
        v.setFocusable(true);
        v.setClickable(true);
        v.setOnClickListener(x -> click.run());
    }

    private void paintChip(TextView t, boolean chosen, boolean focused) {
        t.setBackground(Glass.fill(focused ? 0xFFFFFFFF : chosen ? 0x40D9C39A : 0x14FFFFFF, px(32)));
        t.setTextColor(focused ? 0xFF1C1C1E : chosen ? 0xFFF3E3BF : 0xCCFFFFFF);
    }

    private void rowLook(TextView t, boolean focused) {
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        t.setBackground(Glass.fill(focused ? 0xFFFFFFFF : 0x00000000, px(36)));
        t.setTextColor(focused ? 0xFF1C1C1E : 0xFFFFFFFF);
    }

    /** a line with a round tick that the remote turns on and off */
    private View check(final String key, String label) {
        final TextView t = text("", 26, 0xFFFFFFFF, Fonts.medium(this));
        t.setPadding(px(20), px(9), px(20), px(11));
        final String name = label;
        final Runnable paint = () -> t.setText((option(key) ? "●   " : "○   ") + name);
        paint.run();
        focusable(t, () -> { Prefs.put(this, key, option(key) ? "0" : "1"); paint.run(); });
        rowLook(t, false);
        t.setOnFocusChangeListener((v, f) -> rowLook(t, f));
        return t;
    }

    // ---------- the session ----------

    private void begin() {
        running = true;
        startedAt = SystemClock.elapsedRealtime();
        litUntil = startedAt + 8000;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        String mode = soundMode();
        if (!mode.equals(SaverSound.OFF)) {
            QuranPlayer.stop(this);   // one sound at a time
            sound.play(getApplicationContext(), mode);
        }

        root.removeAllViews();
        root.addView(new NightSky(this), new FrameLayout.LayoutParams(-1, -1));
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setGravity(Gravity.CENTER_HORIZONTAL);
        clock = text("", 150, 0xE6FFFFFF, Fonts.bold(this));
        add(mid, clock, 0);
        left = text("", 32, 0xFFD9C39A, Fonts.medium(this));
        add(mid, left, 6);
        curve = new SleepCurve(this);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(px(640), px(120));
        cl.topMargin = px(40);
        mid.addView(curve, cl);
        add(mid, text(ar ? "اضغط رجوع لإنهاء الجلسة" : "Press Back to end the session", 22, 0x99FFFFFF, Fonts.regular(this)), 40);
        FrameLayout.LayoutParams ml = new FrameLayout.LayoutParams(-1, -2);
        ml.gravity = Gravity.CENTER;
        root.addView(mid, ml);
        shade = new View(this);
        shade.setBackgroundColor(0xFF000000);
        shade.setAlpha(0f);
        root.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        root.setFocusable(true);
        root.requestFocus();
        tick.run();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long now = SystemClock.elapsedRealtime(), total = minutes * 60_000L, gone = now - startedAt;
            if (gone >= total) { finishSession(); return; }
            float p = gone / (float) total, level = SleepCurve.level(p);
            if (option("sleep_fade")) { sound.volume(level); QuranPlayer.volume(level); }
            // a key press lifts the darkness for a few seconds, so the time can be read
            if (option("sleep_dim")) shade.animate().alpha(now < litUntil ? 0f : (1f - level) * 0.94f).setDuration(900).start();
            String[] t = Dates.clock(SleepActivity.this, Calendar.getInstance());
            clock.setText(t[0]);
            int rest = (int) Math.ceil((total - gone) / 60000.0);
            left.setText(L.digits(SleepActivity.this, ar ? "متبقي " + rest + " دقيقة" : rest + " min left"));
            curve.progress(p);
            h.postDelayed(this, 1000);
        }
    };

    private void finishSession() {
        running = false;
        slept = true;
        if (option("sleep_stop")) { sound.stop(); QuranPlayer.stop(this); }
        shade.animate().cancel();
        shade.setAlpha(1f);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (shutDown()) h.postDelayed(() -> { sound.stop(); QuranPlayer.stop(this); RemoteAccess.sleep(); }, 1500);
    }

    @Override
    public boolean onKeyDown(int k, KeyEvent e) {
        if (slept) { finish(); return true; }
        if (running) {
            if (k == KeyEvent.KEYCODE_BACK) { finish(); return true; }
            if (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_VOLUME_MUTE) return super.onKeyDown(k, e);
            litUntil = SystemClock.elapsedRealtime() + 6000;
            h.removeCallbacks(tick);
            tick.run();
            return true;
        }
        return super.onKeyDown(k, e);
    }

    /** leaving for another screen ends a session that is still going; a finished one stays black underneath */
    @Override
    protected void onStop() {
        super.onStop();
        if (running) finish();
    }

    @Override
    protected void onDestroy() {
        running = false;
        slept = false;
        h.removeCallbacksAndMessages(null);
        sound.stop();
        QuranPlayer.volume(1f);
        super.onDestroy();
    }
}
