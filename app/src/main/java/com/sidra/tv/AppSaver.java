package com.sidra.tv;

import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * The screen saver over an app that was left open: nothing playing and no button pressed for as long as the person chose.
 * While anything plays, the count stays at zero. It lives in the accessibility service, the only place Android tells of the
 * remote being used inside other apps; it keeps the time of the last press and nothing about the press itself.
 */
final class AppSaver {
    private static final long LOOK = 15_000L;
    private static volatile long used = SystemClock.elapsedRealtime();

    /** the remote (or the phone acting as one) was just used */
    static void used() { used = SystemClock.elapsedRealtime(); }

    static boolean wanted(Context c) { return Prefs.get(c, "saver_apps", "1").equals("1"); }

    private final RemoteAccess s;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final PowerManager power;
    private final PowerManager.WakeLock lit;
    private boolean dreaming;
    private long handing;
    private String front = "";

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            dreaming = Intent.ACTION_DREAMING_STARTED.equals(i.getAction());
            used();
        }
    };

    @SuppressWarnings("deprecation")   // a service has no window of its own to keep the screen on with
    AppSaver(RemoteAccess s) {
        this.s = s;
        power = (PowerManager) s.getSystemService(Context.POWER_SERVICE);
        lit = power.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK, "sidra:saver");
        lit.setReferenceCounted(false);
        IntentFilter f = new IntentFilter(Intent.ACTION_DREAMING_STARTED);
        f.addAction(Intent.ACTION_DREAMING_STOPPED);
        f.addAction(Intent.ACTION_SCREEN_ON);
        s.registerReceiver(screen, f);
        used();
        h.postDelayed(look, LOOK);
    }

    void stop() {
        h.removeCallbacksAndMessages(null);
        if (lit.isHeld()) lit.release();
        try { s.unregisterReceiver(screen); } catch (RuntimeException ignored) { }
    }

    /** a window came to the front: remembered for the apps that show the service nothing else */
    void window(CharSequence pkg) { if (pkg != null) front = pkg.toString(); }

    private final Runnable look = new Runnable() {
        @Override public void run() {
            h.postDelayed(this, LOOK);
            int after = SaverSettings.afterMins(s);
            if (after == 0 || !wanted(s) || SystemSaver.full(s) || busy()) {
                used();
                if (SystemClock.elapsedRealtime() > handing) dark();
                return;
            }
            if (SystemClock.elapsedRealtime() - used < after * 60_000L) {
                lit.acquire(LOOK * 2);   // the TV's own time-out is often shorter than the time chosen here
                return;
            }
            used();
            // held until ours is on the screen and holds it itself: let go now, and the TV's own screen saver, long overdue, comes first
            handing = SystemClock.elapsedRealtime() + LOOK * 2;
            lit.acquire(LOOK * 2);
            try {   // the home first, so that is where the saver is left to
                s.startActivities(new Intent[] {
                        new Intent(s, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        new Intent(s, SaverPreview.class).putExtra("mins", SaverSettings.runMins(s))});
            } catch (RuntimeException ignored) { }
        }
    };

    private void dark() { if (lit.isHeld()) lit.release(); }

    /** true whenever the saver must stay away */
    private boolean busy() {
        if (!power.isInteractive() || dreaming || SleepActivity.slept) return true;
        if (((KeyguardManager) s.getSystemService(Context.KEYGUARD_SERVICE)).isKeyguardLocked()) return true;
        android.app.Activity own = SidraApp.top();
        if (own != null) return !(own instanceof SettingsActivity);   // the home counts for itself, and the Mushaf is read without pressing
        return playing(s) || !left(app());
    }

    /** sound or video from any app, by everything Android says about it: one sign is enough */
    static boolean playing(Context c) {
        AudioManager a = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        if (a.isMusicActive() || a.getMode() != AudioManager.MODE_NORMAL) return true;
        for (AudioPlaybackConfiguration p : a.getActivePlaybackConfigurations()) {
            int u = p.getAudioAttributes().getUsage();
            if (u == AudioAttributes.USAGE_MEDIA || u == AudioAttributes.USAGE_GAME || u == AudioAttributes.USAGE_UNKNOWN) return true;
        }
        if (!Keeper.allowed(c)) return false;
        try {
            MediaSessionManager m = (MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE);
            for (MediaController k : m.getActiveSessions(new ComponentName(c, Keeper.class))) {
                PlaybackState p = k.getPlaybackState();
                int now = p == null ? PlaybackState.STATE_NONE : p.getState();
                if (now == PlaybackState.STATE_PLAYING || now == PlaybackState.STATE_BUFFERING
                        || now == PlaybackState.STATE_FAST_FORWARDING || now == PlaybackState.STATE_REWINDING) return true;
            }
        } catch (RuntimeException ignored) { }
        return false;
    }

    private String app() {
        try {
            AccessibilityNodeInfo root = s.getRootInActiveWindow();
            if (root != null && root.getPackageName() != null) return root.getPackageName().toString();
        } catch (RuntimeException ignored) { }
        return front;
    }

    /**
     * Whether this app can be told to be left idle. HDMI, satellite and aerial pictures often pass no sound through Android, so
     * nothing would say they are being watched: the TV's own viewers, and system screens no one can open, are never covered.
     */
    private boolean left(String pkg) {
        if (pkg.isEmpty() || pkg.equals("android") || pkg.equals("com.android.systemui")) return false;
        PackageManager pm = s.getPackageManager();
        try {
            ApplicationInfo i = pm.getApplicationInfo(pkg, 0);
            boolean system = (i.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            if (system && pkg.toLowerCase(java.util.Locale.ROOT).matches(".*(livetv|tvplayer|tv\\.player|dtv|atv\\b|hdmi|tuner|tvinput|tvsource|\\.source).*")) return false;
            if (system && (i.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                    && pm.getLeanbackLaunchIntentForPackage(pkg) == null && pm.getLaunchIntentForPackage(pkg) == null) return false;
            for (android.net.Uri u : new android.net.Uri[] {TvContract.buildChannelUri(1), TvContract.buildChannelUriForPassthroughInput("x")})
                for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_VIEW, u), 0)) if (r.activityInfo.packageName.equals(pkg)) return false;
            TvInputManager m = (TvInputManager) s.getSystemService(Context.TV_INPUT_SERVICE);
            if (m != null) for (TvInputInfo t : m.getTvInputList()) if (t.getServiceInfo().packageName.equals(pkg)) return false;
            return true;
        } catch (PackageManager.NameNotFoundException | RuntimeException e) { return false; }
    }
}
