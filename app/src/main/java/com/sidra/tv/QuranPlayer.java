package com.sidra.tv;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/** Plays a surah from the chosen reciter, then the next. It exists only while it plays: it stops itself at the end or on request. */
public class QuranPlayer extends Service {
    static volatile int playing = 0;   // the surah now playing, 0 = none, -1 = a radio station
    static volatile String station = "";
    static volatile boolean paused;
    private String radioUrl;
    /** paused by the brain for the prayer, and only then brought back by it */
    static volatile boolean held;

    private final Streamer s = new Streamer();
    private static volatile QuranPlayer live;

    static void hold(Context c) {
        if (live == null || playing == 0 || paused) return;
        held = true;
        c.startService(new Intent(c, QuranPlayer.class).putExtra("toggle", true).putExtra("brain", true));
    }

    /** false when the person paused or stopped it meanwhile: their choice stands */
    static boolean back(Context c) {
        if (!held) return false;
        held = false;
        if (live == null || playing == 0) return false;
        c.startService(new Intent(c, QuranPlayer.class).putExtra("toggle", true).putExtra("brain", true));
        return true;
    }

    /** another app plays now: wait, paused, for the person to come back to it */
    static void yield() {
        held = false;
        QuranPlayer p = live;
        if (p == null || playing == 0 || paused) return;
        paused = true;
        p.s.pause();
        announce(p);
    }

    static void volume(float v) { QuranPlayer p = live; if (p != null) p.s.volume(v); }

    @Override public void onCreate() { super.onCreate(); live = this; }

    @Override public IBinder onBind(Intent i) { return null; }

    static void start(Context c, int surah) { IbtihalPlayer.stop(c); c.startForegroundService(new Intent(c, QuranPlayer.class).putExtra("surah", surah)); }
    /** what is playing now, for the chip on the home and the screensaver */
    static String label(Context c) {
        if (playing == -1) return station;
        String[] n = Reciters.surahNames(c);
        return Prefs.get(c, "reciter_name", "") + (playing > 0 && playing <= n.length ? " · " + n[playing - 1] : "");
    }

    static void announce(Context c) { c.sendBroadcast(new Intent("com.sidra.tv.NOW").setPackage(c.getPackageName())); }

    static void radio(Context c, String name, String url) { c.startForegroundService(new Intent(c, QuranPlayer.class).putExtra("url", url).putExtra("name", name)); }
    static int elapsed(boolean duration) {
        QuranPlayer p = live;
        return p == null || playing <= 0 ? 0 : p.s.elapsed(duration);
    }

    static boolean active() { return playing != 0; }
    static void toggle(Context c) { if (active()) c.startService(new Intent(c, QuranPlayer.class).putExtra("toggle", true)); }
    static void stop(Context c) { c.stopService(new Intent(c, QuranPlayer.class)); }

    @Override
    public int onStartCommand(Intent i, int f, int id) {
        if (i != null && i.hasExtra("toggle")) {
            if (playing == 0) { stopSelf(); return START_NOT_STICKY; }
            if (!i.hasExtra("brain")) held = false;   // pressed by the person
            paused = !paused;
            if (!paused) Brain.claimSound(this);
            if (paused) s.pause();
            else if (playing == -1) s.play(radioUrl, failed -> stopSelf());   // a live station: join it again at "now"
            else s.resume();
            announce(this);
            return START_NOT_STICKY;
        }
        paused = false;
        held = false;
        Brain.claimSound(this);
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("quran", "Quran", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "quran").setSmallIcon(R.drawable.ic_book).setContentTitle(i != null && i.hasExtra("name") ? i.getStringExtra("name") : Prefs.get(this, "reciter_name", "")).build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(8, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK); else startForeground(8, n);
        if (i != null && i.hasExtra("url")) {
            playing = -1; station = i.getStringExtra("name"); radioUrl = i.getStringExtra("url"); announce(this);
            s.play(radioUrl, failed -> stopSelf());
        } else play(i == null ? 1 : i.getIntExtra("surah", 1));
        return START_NOT_STICKY;
    }

    private void play(final int surah) {
        String server = Prefs.get(this, "reciter_server", "");
        if (server.isEmpty() || surah > 114) { stopSelf(); return; }
        playing = surah;
        announce(this);
        Prefs.put(this, "surah", String.valueOf(surah));
        s.play(OfflineQuran.source(this, server, surah), failed -> { if (failed) stopSelf(); else play(surah + 1); });
    }

    @Override
    public void onDestroy() { held = false; live = null; playing = 0; paused = false; station = ""; s.stop(); announce(this); super.onDestroy(); }
}
