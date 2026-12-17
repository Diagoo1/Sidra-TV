package com.sidra.tv;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;

/** One stream from a URL, played only while it is needed; released as soon as it ends. */
final class Streamer {
    interface Done { void end(boolean failed); }

    private MediaPlayer mp;
    private boolean ready, held;   // held: paused by the person, also while the stream is still loading
    private float vol = 1f;   // kept from one stream to the next

    /** this player's own loudness, 0..1; the TV's volume is not touched */
    void volume(float v) {
        vol = v;
        if (mp != null) try { mp.setVolume(v, v); } catch (RuntimeException ignored) { }
    }

    int elapsed(boolean duration) {
        if (!ready || mp == null) return 0;
        try { return Math.max(0, duration ? mp.getDuration() : mp.getCurrentPosition()); }
        catch (IllegalStateException ignored) { return 0; }
    }

    void pause() {
        held = true;
        if (mp != null && ready) try { mp.pause(); } catch (RuntimeException ignored) { }
    }

    void resume() {
        held = false;
        if (mp != null && ready) try { mp.start(); } catch (RuntimeException ignored) { }
    }

    static boolean otherAudioPlaying(Context c) {
        return ((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).isMusicActive();
    }

    void play(String url, Done done) {
        stop();
        try {
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            mp.setDataSource(url);
            mp.setVolume(vol, vol);
            mp.setOnPreparedListener(p -> { ready = true; if (!held) p.start(); });
            mp.setOnCompletionListener(p -> { release(); done.end(false); });
            mp.setOnErrorListener((p, w, e) -> { release(); done.end(true); return true; });
            mp.prepareAsync();
        } catch (Exception e) { release(); done.end(true); }
    }

    /** a recording kept inside the app: no internet */
    void playRaw(Context c, int res, Done done) {
        stop();
        try {
            mp = MediaPlayer.create(c, res, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(), 0);
            if (mp == null) { done.end(true); return; }
            mp.setOnCompletionListener(p -> { release(); done.end(false); });
            mp.setOnErrorListener((p, w, e) -> { release(); done.end(true); return true; });
            mp.start();
            ready = true;   // made ready: it can be paused
        } catch (RuntimeException e) { release(); done.end(true); }
    }

    /** a short recording played again and again until stop() */
    void loopRaw(Context c, int res) {
        stop();
        try {
            mp = MediaPlayer.create(c, res, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(), 0);
            if (mp == null) return;
            mp.setLooping(true);
            mp.setVolume(vol, vol);
            mp.start();
            ready = true;
        } catch (RuntimeException e) { release(); }
    }

    boolean active() { return mp != null; }

    void stop() { release(); }

    private void release() {
        ready = false;
        held = false;
        if (mp != null) { try { mp.release(); } catch (RuntimeException ignored) { } mp = null; }
    }
}
