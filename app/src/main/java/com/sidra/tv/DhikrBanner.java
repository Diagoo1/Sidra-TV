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
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Random;

/** A small notch that drops from the top, says a dhikr, and goes back up: like a notification that came and left. Lives only for those seconds. */
public class DhikrBanner extends Service {
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Streamer streamer = new Streamer();
    private WindowManager wm;
    private View view;
    private boolean soundPlaying, gone;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("dhikr", "Dhikr", NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, "dhikr").setSmallIcon(R.drawable.ic_bell).setContentTitle("Sidra").build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(8, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE); else startForeground(8, n);
        boolean media = Streamer.otherAudioPlaying(this);
        if (!Settings.canDrawOverlays(this) || (media && DhikrAlarm.hideOverMedia(this))) { stopSelf(); return START_NOT_STICKY; }
        show(media);
        return START_NOT_STICKY;
    }

    private void show(boolean media) {
        final Context c = L.wrap(this);
        final boolean ar = L.ar(c);
        final float u = getResources().getDisplayMetrics().widthPixels / 1920f;
        // what to say: the kinds the person kept on
        java.util.List<String[]> pool = new java.util.ArrayList<>();
        for (String[] l : DhikrAlarm.lines(ar)) if (l[0].equals("0") ? DhikrAlarm.salatOn(this) : DhikrAlarm.tasbeehOn(this)) pool.add(l);
        if (pool.isEmpty()) { stopSelf(); return; }
        String[] line = pool.get(new Random().nextInt(pool.size()));
        final boolean salat = line[0].equals("0");
        final int secs = DhikrAlarm.seconds(this);

        LinearLayout box = new LinearLayout(c);
        box.setLayoutDirection(L.dir(c));
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(Math.round(44 * u), Math.round(14 * u), Math.round(44 * u), Math.round(18 * u));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF5121318);
        bg.setCornerRadius(46 * u);
        bg.setStroke(Math.max(1, Math.round(1.5f * u)), Glass.tone(0x59));
        box.setBackground(bg);
        box.setElevation(10 * u);

        TextView tag = tv(c, 20 * u, Glass.GOLD, Fonts.medium(c));
        tag.setGravity(Gravity.CENTER);
        tag.setText(salat ? (ar ? "صلاة على النبي" : "Blessings on the Prophet") : (ar ? "ذكر" : "Dhikr"));
        TextView say = tv(c, 36 * u, Glass.TEXT, Fonts.bold(c));
        say.setText(line[1]);
        say.setGravity(Gravity.CENTER);
        box.addView(tag, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-2, -2);
        sl.topMargin = Math.round(4 * u);
        sl.width = -1;
        box.addView(say, sl);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = Math.round(28 * u);
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        view = box;
        try { wm.addView(box, lp); } catch (RuntimeException e) { stopSelf(); return; }

        final float away = -140 * u;
        box.setAlpha(0f);
        box.setTranslationY(away);
        box.setScaleX(0.9f);
        box.animate().alpha(1f).translationY(0).scaleX(1f).setDuration(420).setInterpolator(new OvershootInterpolator(0.9f)).start();

        // the sound: only when asked for, and never over something else that is playing
        if (DhikrAlarm.sound(this) && !media) {
            soundPlaying = true;
            streamer.playRaw(this, salat ? R.raw.dhikr_salat : R.raw.dhikr_tasbeeh, failed -> { soundPlaying = false; if (gone) stopSelf(); });
        }
        h.postDelayed(() -> {
            if (view == null) return;
            view.animate().alpha(0f).translationY(away).setDuration(300).setInterpolator(new DecelerateInterpolator()).withEndAction(() -> {
                gone = true;
                if (view != null) { try { wm.removeView(view); } catch (RuntimeException ignored) { } view = null; }
                if (!soundPlaying) stopSelf();
            }).start();
        }, secs * 1000L);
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
        if (view != null) try { wm.removeView(view); } catch (RuntimeException ignored) { }
        super.onDestroy();
    }
}
