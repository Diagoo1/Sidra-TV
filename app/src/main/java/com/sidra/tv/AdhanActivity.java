package com.sidra.tv;

import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The adhan voices kept in the app: OK on one chooses it and lets it be heard; OK again is quiet. */
public class AdhanActivity extends AddonPage {
    private static final int[] SOUNDS = {R.raw.adhan_madinah, R.raw.adhan_makkah, R.raw.adhan_egypt, R.raw.adhan_aqsa, R.raw.adhan_oman};
    private final TextView[] buttons = new TextView[SOUNDS.length];
    private MediaPlayer player;
    private int playing = -1, preview;
    private TextView style;

    private void styleLabel() {
        style.setText(t("وقت الأذان: ", "At the adhan: ") + (PrayerAlarm.fullScreen(this) ? t("شاشة كاملة", "full screen") : t("إشعار علوي", "banner")));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        title(t("أصوات الأذان", "Adhan voices"), t("اضغط OK لتختار الصوت وتسمعه، واضغط مرة أخرى لإيقافه", "OK chooses a voice and plays it; OK again stops it"));
        for (int i = 0; i < SOUNDS.length; i++) {
            final int at = i;
            buttons[i] = button("", PrayerAlarm.voice(this) == i, () -> press(at));
            buttons[i].setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (32 * u) * Fonts.k);
            add(buttons[i], px(900), px(80), i == 0 ? 40 : 14);
        }
        LinearLayout more = row();
        style = button("", false, () -> {
            Prefs.put(this, "alert_style", PrayerAlarm.fullScreen(this) ? "banner" : "full");
            styleLabel();
        });
        more.addView(style, new LinearLayout.LayoutParams(px(520), px(80)));
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(px(360), px(80));
        ml.setMarginStart(px(20));
        more.addView(button(t("جرّب الشاشة الكاملة", "Try the full screen"), false, () -> {
            quiet();
            labels();
            startActivity(new Intent(this, AdhanScreen.class).putExtra("prayer", 1 + preview++ % 4));   // not Fajr, which has its own voice: the chosen one is heard
        }), ml);
        add(more, -1, -2, 34);
        styleLabel();
        boolean heard = PrayerAlarm.enabled(this) && PrayerAlarm.soundMode(this) == 2;
        add(text(heard ? t("يُرفع الصوت المختار عند وقت كل صلاة", "The chosen voice is called at each prayer time")
                        : t("ليُرفع عند وقت الصلاة: الإعدادات ← الصلاة ← تنبيه الصلاة، واختر «الأذان»", "To hear it at prayer time: Settings, Prayer, Prayer reminder, and choose the adhan"),
                23, 0xC8FFFFFF, Fonts.medium(this)), -2, -2, 28);
        labels();
        TextView chosen = buttons[PrayerAlarm.voice(this)];
        chosen.post(chosen::requestFocus);
    }

    private void press(int i) {
        boolean stop = playing == i;
        quiet();
        Prefs.put(this, "adhan_voice", String.valueOf(i));
        if (!stop) {
            QuranPlayer.stop(this);   // never two voices at once
            player = MediaPlayer.create(this, SOUNDS[i], new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(), 0);
            if (player != null) {
                playing = i;
                player.setOnCompletionListener(p -> { quiet(); labels(); });
                player.start();
            }
        }
        labels();
    }

    private void labels() {
        int chosen = PrayerAlarm.voice(this);
        for (int i = 0; i < buttons.length; i++) {
            String name = (ar ? PrayerAlarm.VOICES_AR : PrayerAlarm.VOICES_EN)[i];
            if (i == playing) name += t("  ·  يُشغَّل الآن", "  ·  Playing");
            else if (i == chosen) name += t("  ·  المختار", "  ·  Chosen");
            buttons[i].setText(name);
            buttons[i].setTag(i == chosen);
            paint(buttons[i], buttons[i].hasFocus(), i == chosen);
        }
    }

    private void quiet() {
        playing = -1;
        if (player != null) {
            player.release();
            player = null;
        }
    }

    @Override protected void onStop() {
        quiet();
        labels();
        super.onStop();
    }
}
