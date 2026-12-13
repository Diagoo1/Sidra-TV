package com.sidra.tv;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Plays a queue of ibtihalat while the person browses or leaves the page. It exists only while there is something to
 * play, and gives way to other sound: it pauses for the adhan and goes on after it.
 */
public class IbtihalPlayer extends Service {
    /** after a track: the next one; the whole queue again; this one again; or stop */
    static final int IN_ORDER = 0, ALL_AGAIN = 1, ONE_AGAIN = 2, JUST_ONE = 3;

    private static final List<Ibtihal.Track> queue = new ArrayList<>();
    private static int at;
    static boolean shuffle;
    static int repeat = IN_ORDER;
    static volatile boolean paused, failed, ready;
    static volatile Runnable watcher;
    private static IbtihalPlayer live;

    private MediaPlayer player;
    private AudioFocusRequest focus;
    private boolean pausedByOther;

    static Ibtihal.Track current() { return at >= 0 && at < queue.size() ? queue.get(at) : null; }
    static boolean active() { return live != null && current() != null; }

    static Ibtihal.Track upcoming() {
        if (shuffle || queue.isEmpty() || repeat == JUST_ONE) return null;
        if (repeat == ONE_AGAIN) return current();
        return at + 1 < queue.size() ? queue.get(at + 1) : repeat == ALL_AGAIN ? queue.get(0) : null;
    }

    static int position() {
        try { return live != null && live.player != null && ready ? live.player.getCurrentPosition() : 0; } catch (IllegalStateException e) { return 0; }
    }

    static int length() {
        try { return live != null && live.player != null && ready ? live.player.getDuration() : 0; } catch (IllegalStateException e) { return 0; }
    }

    static void play(Context c, List<Ibtihal.Track> tracks, int index) {
        queue.clear();
        queue.addAll(tracks);
        at = index;
        paused = false;
        c.startForegroundService(new Intent(c, IbtihalPlayer.class));
    }

    static void toggle() {
        IbtihalPlayer p = live;
        if (p == null) return;
        if (failed) { p.start(); return; }
        paused = !paused;
        p.pausedByOther = false;
        if (p.player != null && ready) {
            if (paused) p.player.pause();
            else p.player.start();
        }
        tell();
    }

    private static boolean heldForPrayer;

    static void hold() {
        if (live == null || paused) return;
        heldForPrayer = true;
        toggle();
    }

    /** only what the prayer stopped comes back; a press of the person's in between stands */
    static void back() {
        if (!heldForPrayer) return;
        heldForPrayer = false;
        if (live != null && paused) toggle();
    }

    /** to a place in what is playing, in milliseconds */
    static void seek(int to) {
        IbtihalPlayer p = live;
        if (p == null || p.player == null || !ready) return;
        try { p.player.seekTo(to, MediaPlayer.SEEK_CLOSEST); } catch (IllegalStateException ignored) { }
    }

    /** what is to be played, in order */
    static List<Ibtihal.Track> queued() { return new ArrayList<>(queue); }
    static int index() { return at; }

    static void jump(int i) {
        if (live == null || i < 0 || i >= queue.size()) return;
        at = i;
        live.start();
    }

    static void append(Ibtihal.Track t) {
        queue.add(t);
        tell();
    }

    /** takes one out of what is to be played; the last one stays. Taking out the one playing moves to the one after it */
    static boolean remove(int i) {
        if (i < 0 || i >= queue.size() || queue.size() == 1) return false;
        queue.remove(i);
        if (i < at) at--;
        else if (i == at) {
            if (at >= queue.size()) at = 0;
            if (live != null) { live.start(); return true; }
        }
        tell();
        return true;
    }

    static void next() { if (live != null) live.move(1, true); }
    static void previous() { if (live != null) live.move(-1, true); }
    static void stop(Context c) { c.stopService(new Intent(c, IbtihalPlayer.class)); }

    private static void tell() {
        Runnable w = watcher;
        if (w != null) w.run();
        IbtihalPlayer p = live;
        if (p != null) QuranPlayer.announce(p);   // the capsule on the home
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        live = this;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("ibtihal", "Ibtihalat", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "ibtihal").setSmallIcon(R.drawable.ic_volume).setContentTitle(current() == null ? "Sidra" : current().title).build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(9, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK); else startForeground(9, n);
        if (current() == null) { stopSelf(); return START_NOT_STICKY; }
        QuranPlayer.stop(this);   // never two voices at once
        if (focus == null) {
            focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attributes())
                    .setOnAudioFocusChangeListener(change -> {
                        if (change == AudioManager.AUDIOFOCUS_GAIN) {
                            if (pausedByOther && paused) toggle();
                        } else if (!paused) {
                            toggle();
                            pausedByOther = change != AudioManager.AUDIOFOCUS_LOSS;
                        }
                    }).build();
            ((AudioManager) getSystemService(Context.AUDIO_SERVICE)).requestAudioFocus(focus);
        }
        start();
        return START_NOT_STICKY;
    }

    private static AudioAttributes attributes() {
        return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    }

    private void start() {
        release();
        final Ibtihal.Track t = current();
        if (t == null) { stopSelf(); return; }
        failed = false;
        paused = false;
        try {
            player = new MediaPlayer();
            player.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
            player.setAudioAttributes(attributes());
            player.setDataSource(Ibtihal.source(this, t));
            player.setOnPreparedListener(p -> { ready = true; if (!paused) p.start(); tell(); });
            player.setOnCompletionListener(p -> ended());
            player.setOnErrorListener((p, a, b) -> { broke(); return true; });
            player.prepareAsync();
        } catch (Exception e) {
            broke();
        }
        tell();
    }

    private void broke() {
        release();
        failed = true;
        paused = true;
        tell();
    }

    private void ended() {
        if (repeat == ONE_AGAIN) start();
        else if (repeat == JUST_ONE) stopSelf();
        else move(1, false);
    }

    /** to the next or the previous; 'asked' means the person pressed it, so it goes round at the ends */
    private void move(int by, boolean asked) {
        int n = queue.size();
        if (n == 0) { stopSelf(); return; }
        if (shuffle && n > 1) {
            int other = new Random().nextInt(n - 1);
            at = other >= at ? other + 1 : other;
        } else if (!asked && repeat != ALL_AGAIN && at + by >= n) {
            stopSelf();
            return;
        } else at = Math.floorMod(at + by, n);
        start();
    }

    private void release() {
        ready = false;
        if (player != null) {
            try { player.release(); } catch (RuntimeException ignored) { }
            player = null;
        }
    }

    @Override public void onDestroy() {
        release();
        if (focus != null) ((AudioManager) getSystemService(Context.AUDIO_SERVICE)).abandonAudioFocusRequest(focus);
        live = null;
        tell();
        QuranPlayer.announce(this);
        super.onDestroy();
    }
}
