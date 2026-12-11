package com.sidra.tv;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * A few seconds of banner at the top of the screen: "it is time for X, the iqama in Y", with a bar that runs down with the seconds left.
 * It sounds only when asked to and when nothing else is playing. It lives for those seconds and stops, so nothing stays resident.
 */
public class PrayerBanner extends Service {
    private final Handler h = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private View view;
    private Ringtone tone;
    private final Streamer streamer = new Streamer();
    private boolean adhanPlaying, bannerGone;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        startAsForeground();
        int prayer = i == null ? 0 : i.getIntExtra("prayer", 0);
        int kind = i == null ? PrayerAlarm.ADHAN : i.getIntExtra("kind", PrayerAlarm.ADHAN);
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY; }
        // the whole screen was asked for: it comes over whatever plays (allowed because we may draw over apps)
        if (kind == PrayerAlarm.ADHAN && prayer < 5 && PrayerAlarm.fullScreen(this)) {
            try {
                startActivity(new Intent(this, AdhanScreen.class).putExtra("prayer", prayer).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                stopSelf();
                return START_NOT_STICKY;
            } catch (RuntimeException ignored) { }   // a set that refuses: the banner
        }
        if (PrayerAlarm.hideOverMedia(this) && Streamer.otherAudioPlaying(this)) { stopSelf(); return START_NOT_STICKY; }
        show(prayer, kind);
        return START_NOT_STICKY;
    }

    private void startAsForeground() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("prayer", "Prayer reminder", NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, "prayer").setSmallIcon(R.drawable.ic_bell).setContentTitle("Sidra").build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE); else startForeground(7, n);
    }

    private void show(final int prayer, final int kind) {
        final Context c = L.wrap(this);
        final boolean ar = L.ar(c);
        final float u = getResources().getDisplayMetrics().widthPixels / 1920f;
        final int secs = PrayerAlarm.seconds(this);
        final boolean suhoor = prayer == 5, fri = Modes.friday(this), ram = Modes.ramadan(this);
        // what the banner counts down to: the iqama, or (before the adhan) the adhan itself
        final long iqamaAt = System.currentTimeMillis() + (suhoor ? PrayerAlarm.SUHOOR_MIN : kind == PrayerAlarm.BEFORE ? PrayerAlarm.preMinutes(this) : PrayerAlarm.iqamaMinutes(prayer)) * 60_000L;

        FrameLayout box = new FrameLayout(c);
        box.setLayoutDirection(L.dir(c));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF01A1C24);
        bg.setCornerRadius(40 * u);
        bg.setStroke(Math.max(1, Math.round(2 * u)), Glass.tone(0x66));
        box.setBackground(bg);
        box.setClipToOutline(true);
        box.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);

        LinearLayout row = new LinearLayout(c);
        row.setLayoutDirection(L.dir(c));
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Math.round(32 * u), Math.round(22 * u), Math.round(36 * u), Math.round(30 * u));
        ImageView ic = new ImageView(c);
        ic.setImageResource(R.drawable.ic_bell);
        ic.setColorFilter(Glass.GOLD);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(Math.round(56 * u), Math.round(56 * u));
        il.setMarginEnd(Math.round(24 * u));
        row.addView(ic, il);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView title = tv(c, 34 * u, Glass.TEXT, Fonts.bold(c));
        String head;
        if (suhoor) head = ar ? "وقت السحور. الفجر بعد قليل" : "Suhoor time. Fajr is near";
        else if (prayer == 1 && fri) head = ar ? "حان الآن وقت صلاة الجمعة" : "It is time for Jumu'ah prayer";
        else if (prayer == 3 && ram) head = ar ? "حان الآن المغرب. أفطر هنيئاً" : "Maghrib. Time to break the fast";
        else if (prayer == 0 && ram) head = ar ? "حان الآن الفجر. بدأ الإمساك" : "Fajr. The fast has begun";
        else head = ar ? "حان الآن وقت صلاة " + PrayerAlarm.AR[prayer] : "It is time for " + PrayerAlarm.EN[prayer] + " prayer";
        if (kind == PrayerAlarm.BEFORE) head = ar ? "اقترب وقت صلاة " + PrayerAlarm.AR[prayer] : PrayerAlarm.EN[prayer] + " prayer is near";
        else if (kind == PrayerAlarm.IQAMA) head = ar ? "حان وقت إقامة صلاة " + PrayerAlarm.AR[prayer] : "Iqama for " + PrayerAlarm.EN[prayer];
        title.setText(head);
        final TextView sub = tv(c, 26 * u, Glass.GOLD, Fonts.medium(c));
        col.addView(title);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-2, -2);
        sl.topMargin = Math.round(6 * u);
        col.addView(sub, sl);
        row.addView(col);
        box.addView(row);

        // the bar: full at the start, empty when the banner goes
        final View bar = new View(c);
        bar.setBackgroundColor(Glass.GOLD);
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1, Math.max(3, Math.round(7 * u)), Gravity.BOTTOM);
        box.addView(bar, bl);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = Math.round(36 * u);
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        view = box;
        try { wm.addView(box, lp); } catch (RuntimeException e) { stopSelf(); return; }

        box.setAlpha(0f);
        box.setTranslationY(-60 * u);
        box.animate().alpha(1f).translationY(0).setDuration(300).start();
        bar.post(() -> {
            bar.setPivotX(ar ? bar.getWidth() : 0);
            bar.animate().scaleX(0f).setDuration(secs * 1000L).setInterpolator(new android.view.animation.LinearInterpolator()).start();
        });

        // the remaining time to the iqama, once a second
        final Runnable tick = new Runnable() {
            @Override public void run() {
                long left = Math.max(0, (iqamaAt - System.currentTimeMillis()) / 1000);
                String t = L.digits(c, (left / 60) + (ar ? " د و " : " min ") + (left % 60) + (ar ? " ث" : " s"));
                sub.setText(kind == PrayerAlarm.IQAMA ? (ar ? "حي على الصلاة" : "Come to prayer")
                        : kind == PrayerAlarm.BEFORE ? (ar ? "المتبقي على الأذان " : "Adhan in ") + t
                        : suhoor ? (ar ? "المتبقي على الفجر " : "Fajr in ") + t : (ar ? "المتبقي على الإقامة " : "Iqama in ") + t);
                h.postDelayed(this, 1000);
            }
        };
        tick.run();

        int mode = PrayerAlarm.soundMode(this);
        boolean reminder = kind != PrayerAlarm.ADHAN;   // a reminder has its own recording, unless sounds are off
        if (!reminder && (mode == 1 || mode == 2 && prayer == 5)) playTone();
        else if (mode != 0 && (reminder || mode == 2) && !Streamer.otherAudioPlaying(this)) {
            adhanPlaying = true;
            streamer.playRaw(this, reminder ? PrayerAlarm.reminderRes(this) : PrayerAlarm.adhanRes(this, prayer), failed -> { adhanPlaying = false; if (bannerGone) stopSelf(); });
        }
        h.postDelayed(() -> {
            if (view != null) view.animate().alpha(0f).translationY(-60 * u).setDuration(300).withEndAction(() -> {
                bannerGone = true;
                if (view != null) { try { wm.removeView(view); } catch (RuntimeException ignored) { } view = null; }
                if (!adhanPlaying) stopSelf();   // the adhan, if it is playing, is let finish
            }).start();
        }, secs * 1000L);
    }

    /** a short tone, only if nothing else is playing: the banner then comes without a sound */
    private void playTone() {
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am.isMusicActive()) return;
        try {
            tone = RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
            if (tone == null) return;
            tone.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            tone.play();
        } catch (RuntimeException ignored) { }
    }

    private TextView tv(Context c, float px, int color, android.graphics.Typeface f) {
        TextView t = new TextView(c);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px);
        t.setTextColor(color);
        t.setTypeface(f);
        t.setIncludeFontPadding(false);
        return t;
    }

    @Override
    public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        streamer.stop();
        if (tone != null) try { tone.stop(); } catch (RuntimeException ignored) { }
        if (view != null) try { wm.removeView(view); } catch (RuntimeException ignored) { }
        super.onDestroy();
    }
}
