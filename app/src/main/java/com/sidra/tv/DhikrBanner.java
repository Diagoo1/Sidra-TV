package com.sidra.tv;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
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
    private android.media.AudioFocusRequest held;
    private boolean soundPlaying, gone;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("dhikr", "Dhikr", NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, "dhikr").setSmallIcon(R.drawable.ic_bell).setContentTitle("Sidra").build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(8, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE); else startForeground(8, n);
        boolean media = Streamer.otherAudioPlaying(this);
        if (!Settings.canDrawOverlays(this) || (media && DhikrAlarm.hideOverMedia(this) && (i == null || !i.getBooleanExtra("preview", false)))) { stopSelf(); return START_NOT_STICKY; }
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
        final boolean pausing = media && DhikrAlarm.sound(this) && Prefs.get(this, "dhikr_media", "silent").equals("pause");
        final int sound = DhikrAlarm.sound(this) && (!media || pausing) ? (salat ? R.raw.dhikr_salat : R.raw.dhikr_tasbeeh) : 0;
        // it stays at least as long as it speaks
        final long stay = Math.max(DhikrAlarm.seconds(this) * 1000L, sound == 0 ? 0 : Media.length(this, sound) + 900);

        final Notice n = new Notice(c, salat ? (ar ? "صلاة على النبي" : "Blessings on the Prophet") : (ar ? "ذكر" : "Dhikr"), line[1]);
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        view = n.holder;
        try { wm.addView(n.holder, n.window()); } catch (RuntimeException e) { stopSelf(); return; }
        n.enter(stay);

        if (sound != 0) {
            if (pausing) held = Media.hold(this);
            soundPlaying = true;
            h.postDelayed(() -> streamer.playRaw(this, sound, failed -> {
                soundPlaying = false;
                Media.release(this, held);
                held = null;
                if (gone) stopSelf();
            }), pausing ? 500 : 0);
        }
        h.postDelayed(() -> {
            if (view == null) return;
            n.leave(() -> {
                gone = true;
                if (view != null) { try { wm.removeView(view); } catch (RuntimeException ignored) { } view = null; }
                if (!soundPlaying) stopSelf();
            });
        }, stay);
    }

    @Override
    public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        streamer.stop();
        Media.release(this, held);
        if (view != null) try { wm.removeView(view); } catch (RuntimeException ignored) { }
        super.onDestroy();
    }
}
