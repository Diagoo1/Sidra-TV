package com.sidra.tv;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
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
    private android.media.AudioFocusRequest held;
    private final Streamer streamer = new Streamer();
    private boolean adhanPlaying, bannerGone;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        startAsForeground();
        int prayer = i == null ? 0 : i.getIntExtra("prayer", 0);
        int kind = i == null ? PrayerAlarm.ADHAN : i.getIntExtra("kind", PrayerAlarm.ADHAN);
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY; }
        if (PrayerAlarm.hideOverMedia(this) && Streamer.otherAudioPlaying(this)) { stopSelf(); return START_NOT_STICKY; }
        // the whole screen was asked for: it comes over whatever plays (allowed because we may draw over apps)
        if (kind == PrayerAlarm.ADHAN && prayer < 5 && PrayerAlarm.fullScreen(this)) {
            // Over something that plays, the picture is laid on top of it. Opening our screen there hides the player,
            // which then does not go on by itself, and this set force-stops an app as soon as its screen closes
            if (Streamer.otherAudioPlaying(this)) { if (whole(prayer)) return START_NOT_STICKY; }
            else try {
                startActivity(new Intent(this, AdhanScreen.class).putExtra("prayer", prayer).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                stopSelf();
                return START_NOT_STICKY;
            } catch (RuntimeException ignored) { }   // a set that refuses: the banner
        }
        show(prayer, kind);
        return START_NOT_STICKY;
    }

    /** the adhan on the whole screen, over what is playing. OK or Back closes it; the player then goes on by itself */
    private boolean whole(int prayer) {
        final Context c = L.wrap(this);
        final android.view.View[] button = new android.view.View[1];
        final Runnable close = () -> {
            if (view != null) { try { wm.removeView(view); } catch (RuntimeException ignored) { } view = null; }
            streamer.stop();
            Media.release(this, held);
            held = null;
            stopSelf();
        };
        final FrameLayout picture = AdhanScreen.view(c, prayer, close, button);
        FrameLayout box = new FrameLayout(c) {
            @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
                if (e.getKeyCode() != android.view.KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(e);
                if (e.getAction() == android.view.KeyEvent.ACTION_UP) close.run();
                return true;
            }
        };
        box.addView(picture, new FrameLayout.LayoutParams(-1, -1));
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON, PixelFormat.OPAQUE);
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        try { wm.addView(box, lp); } catch (RuntimeException e) { return false; }
        view = box;
        button[0].requestFocus();
        box.setAlpha(0f);
        box.animate().alpha(1f).setDuration(700).start();
        boolean pausing = PrayerAlarm.media(this).equals("pause");
        if (pausing) held = Media.hold(this);
        if (pausing && PrayerAlarm.soundMode(this) != 0)
            h.postDelayed(() -> streamer.playRaw(this, PrayerAlarm.adhanRes(this, prayer), failed -> h.postDelayed(close, failed ? 6000 : 0)), 500);
        else h.postDelayed(close, 60_000);   // no sound wanted: the picture alone, for a minute
        return true;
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
        // what will sound, decided first: the banner and its bar last as long as the sound does
        final boolean media = Streamer.otherAudioPlaying(this), pausing = media && PrayerAlarm.media(this).equals("pause");
        int res = 0;
        boolean ring = false;
        if (kind == PrayerAlarm.ADHAN) {
            int mode = PrayerAlarm.soundMode(this);
            if (mode == 1 || mode == 2 && prayer == 5) ring = true;
            else if (mode == 2) res = PrayerAlarm.adhanRes(this, prayer);
        } else {
            String own = PrayerAlarm.reminderSound(this, kind);
            if (own.equals("tone")) ring = true;
            else if (!own.equals("off")) res = own.equals("jazi") ? R.raw.reminder_jazi : R.raw.adhan_madinah_short;
        }
        if (media && !pausing) { res = 0; ring = false; }
        final int sound = res;
        final boolean tonal = ring;
        final long stay = Math.max(PrayerAlarm.bannerSeconds(this, kind) * 1000L, sound == 0 ? 0 : Media.length(this, sound) + 900);
        final boolean suhoor = prayer == 5, fri = Modes.friday(this), ram = Modes.ramadan(this);
        // what the banner counts down to: the iqama, or (before the adhan) the adhan itself
        final long iqamaAt = System.currentTimeMillis() + (suhoor ? PrayerAlarm.SUHOOR_MIN : kind == PrayerAlarm.BEFORE ? PrayerAlarm.preMinutes(this) : PrayerAlarm.iqamaAfter(this, prayer)) * 60_000L;

        final FrameLayout holder = new FrameLayout(c);
        holder.setLayoutDirection(L.dir(c));
        LinearLayout box = Glass.notice(c, holder, 48 * u);
        box.setOrientation(LinearLayout.VERTICAL);

        LinearLayout row = new LinearLayout(c);
        row.setLayoutDirection(L.dir(c));
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Math.round(28 * u), Math.round(16 * u), Math.round(30 * u), Math.round(18 * u));
        ImageView ic = new ImageView(c);
        ic.setImageResource(R.drawable.ic_bell);
        ic.setColorFilter(0xFFFFFFFF);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(Math.round(40 * u), Math.round(40 * u));
        il.setMarginEnd(Math.round(24 * u));
        row.addView(ic, il);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView title = tv(c, 28 * u, 0xFFFFFFFF, Fonts.bold(c));
        String head;
        if (suhoor) head = ar ? "وقت السحور. الفجر بعد قليل" : "Suhoor time. Fajr is near";
        else if (prayer == 1 && fri) head = ar ? "حان الآن وقت صلاة الجمعة" : "It is time for Jumu'ah prayer";
        else if (prayer == 3 && ram) head = ar ? "حان الآن المغرب. أفطر هنيئاً" : "Maghrib. Time to break the fast";
        else if (prayer == 0 && ram) head = ar ? "حان الآن الفجر. بدأ الإمساك" : "Fajr. The fast has begun";
        else head = ar ? "حان الآن وقت صلاة " + PrayerAlarm.AR[prayer] : "It is time for " + PrayerAlarm.EN[prayer] + " prayer";
        if (kind == PrayerAlarm.BEFORE) head = ar ? "اقترب وقت صلاة " + PrayerAlarm.AR[prayer] : PrayerAlarm.EN[prayer] + " prayer is near";
        else if (kind == PrayerAlarm.IQAMA) head = ar ? "حان وقت إقامة صلاة " + PrayerAlarm.AR[prayer] : "Iqama for " + PrayerAlarm.EN[prayer];
        title.setText(head);
        final TextView sub = tv(c, 22 * u, 0xD9FFFFFF, Fonts.medium(c));
        Glass.readable(title);
        Glass.readable(sub);
        col.addView(title, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-2, -2);
        sl.topMargin = Math.round(6 * u);
        col.addView(sub, sl);
        row.addView(col);
        box.addView(row);

        // the bar: full at the start, empty when the banner goes
        final Glass.Timer bar = new Glass.Timer(c, 48 * u, ar);
        box.addView(bar, new LinearLayout.LayoutParams(-1, Math.round(12 * u)));

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = Math.round(36 * u);
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        view = holder;
        try { wm.addView(holder, lp); } catch (RuntimeException e) { stopSelf(); return; }

        holder.setAlpha(0f);
        holder.setTranslationY(-40 * u);
        holder.animate().alpha(1f).translationY(0).setDuration(520).setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).withLayer().start();
        bar.post(() -> {
            // by the clock, not by an animator: a TV that speeds up its animations would empty the bar before the banner goes
            final long from = android.os.SystemClock.uptimeMillis();
            bar.postOnAnimation(new Runnable() {
                @Override public void run() {
                    float gone = (android.os.SystemClock.uptimeMillis() - from) / (float) stay;
                    bar.left(Math.max(0f, 1f - gone));
                    if (gone < 1f && view != null) bar.postOnAnimation(this);
                }
            });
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

        if (pausing && (sound != 0 || tonal)) held = Media.hold(this);
        if (tonal) playTone(pausing);
        else if (sound != 0) {
            adhanPlaying = true;
            h.postDelayed(() -> streamer.playRaw(this, sound, failed -> {
                adhanPlaying = false;
                Media.release(this, held);
                held = null;
                if (bannerGone) stopSelf();
            }), pausing ? 500 : 0);
        }
        h.postDelayed(() -> {
            if (view != null) view.animate().alpha(0f).translationY(-40 * u).setDuration(420).setInterpolator(new android.view.animation.AccelerateInterpolator()).withLayer().withEndAction(() -> {
                bannerGone = true;
                if (view != null) { try { wm.removeView(view); } catch (RuntimeException ignored) { } view = null; }
                if (!adhanPlaying) stopSelf();   // the adhan, if it is playing, is let finish
            }).start();
        }, stay);
    }

    /** a short tone, only if nothing else is playing: the banner then comes without a sound */
    private void playTone(boolean pausing) {
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (!pausing && am.isMusicActive()) return;
        try {
            tone = RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
            if (tone == null) return;
            tone.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            tone.play();
        } catch (RuntimeException ignored) { }
    }

    private TextView tv(Context c, float px, int color, android.graphics.Typeface f) {
        TextView t = new TextView(c);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (px) * Fonts.k);
        t.setTextColor(color);
        t.setTypeface(f);
        t.setIncludeFontPadding(false);
        return t;
    }

    @Override
    public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        streamer.stop();
        Media.release(this, held);
        if (tone != null) try { tone.stop(); } catch (RuntimeException ignored) { }
        if (view != null) try { wm.removeView(view); } catch (RuntimeException ignored) { }
        super.onDestroy();
    }
}
