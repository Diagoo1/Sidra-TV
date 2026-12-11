package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The adhan on the whole screen. It takes the sound for as long as it is up, so whatever was playing pauses, and gives it
 * back on leaving. It leaves when the adhan ends, or at once with OK or Back.
 */
public class AdhanScreen extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Streamer streamer = new Streamer();
    private AudioManager audio;
    private AudioFocusRequest focus;

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
        show(getIntent().getIntExtra("prayer", 0));
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        show(i.getIntExtra("prayer", 0));
    }

    private void show(int wanted) {
        main.removeCallbacksAndMessages(null);
        final int prayer = Math.max(0, Math.min(4, wanted));
        final boolean ar = L.ar(this);
        final float u = getResources().getDisplayMetrics().widthPixels / 1920f;
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(L.dir(this));
        root.addView(new MosqueView(this, prayer), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        boolean friday = prayer == 1 && Modes.friday(this);
        String name = friday ? (ar ? "الجمعة" : "Jumu'ah") : (ar ? PrayerAlarm.AR : PrayerAlarm.EN)[prayer];
        column.addView(text(ar ? "حان الآن موعد أذان" : "It is time for the adhan of", 46 * u, 0xE6FFFFFF, Fonts.medium(this)));
        column.addView(text(name, 140 * u, 0xFFFFFFFF, Fonts.bold(this)));
        double[] times = Place.times(this, Modes.today(this));
        column.addView(text(L.digits(this, Place.name(this) + "  ·  " + Dates.hm(this, times[PrayerAlarm.SLOTS[prayer]])), 34 * u, 0xD9FFFFFF, Fonts.medium(this)));
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        cl.topMargin = Math.round(70 * u);
        root.addView(column, cl);

        final TextView close = text(ar ? "إغلاق" : "Close", 28 * u, SettingsLook.INK, Fonts.bold(this));
        close.setShadowLayer(0, 0, 0, 0);
        close.setBackground(SettingsLook.pill(true, Math.round(40 * u)));
        close.setFocusable(true);
        close.setClickable(true);
        close.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(Math.round(280 * u), Math.round(78 * u), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        bl.bottomMargin = Math.round(22 * u);
        root.addView(close, bl);
        setContentView(root);
        close.requestFocus();
        root.setAlpha(0f);
        root.animate().alpha(1f).setDuration(700).start();
        sound(prayer);
    }

    private void sound(int prayer) {
        streamer.stop();
        if (PrayerAlarm.soundMode(this) == 0) {   // the person wants no sound: the screen alone, for a minute
            main.postDelayed(this::finish, 60_000);
            return;
        }
        QuranPlayer.stop(this);
        audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (focus == null) {
            focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .build();
            audio.requestAudioFocus(focus);
        }
        streamer.playRaw(this, PrayerAlarm.adhanRes(this, prayer), failed -> main.postDelayed(this::finish, 6000));
    }

    private TextView text(String s, float size, int colour, android.graphics.Typeface face) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        t.setTextColor(colour);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER);
        t.setShadowLayer(size * 0.15f, 0, size * 0.04f, 0x80000000);
        t.setPadding(0, 0, 0, Math.round(size * 0.12f));
        return t;
    }

    /** anything that takes the screen away (Home, say) ends it, and the sound with it */
    @Override protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations()) finish();
    }

    @Override protected void onDestroy() {
        main.removeCallbacksAndMessages(null);
        streamer.stop();
        if (focus != null) audio.abandonAudioFocusRequest(focus);
        super.onDestroy();
    }
}
