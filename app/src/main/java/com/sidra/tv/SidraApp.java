package com.sidra.tv;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.view.View;

import java.lang.ref.WeakReference;

/** Remembers which of Sidra's screens is in front, so the phone remote can steer it. Does nothing else. */
public final class SidraApp extends Application {
    private static final long WELCOME_AFTER = 60 * 60_000L;
    private static WeakReference<Activity> top = new WeakReference<>(null);

    static Activity top() { return top.get(); }

    /** the screen that lies under a question shown as its own screen (a link from a phone) */
    private static WeakReference<Activity> under = new WeakReference<>(null);

    static Activity under() { return under.get(); }

    /** moves the focus, or presses what is focused; runs on the main thread */
    static void press(final String k) {
        final Activity a = top.get();
        if (a == null) return;
        a.runOnUiThread(() -> {
            View f = a.getCurrentFocus();
            switch (k) {
                case "back": a.onBackPressed(); return;
                case "menu": if (f != null) f.performLongClick(); return;
                case "ok": if (f != null) f.performClick(); else a.getWindow().getDecorView().requestFocus(); return;
            }
            int dir = k.equals("up") ? View.FOCUS_UP : k.equals("down") ? View.FOCUS_DOWN : k.equals("left") ? View.FOCUS_LEFT : View.FOCUS_RIGHT;
            if (f == null) { a.getWindow().getDecorView().requestFocus(dir); return; }
            View next = f.focusSearch(dir);
            if (next != null) next.requestFocus(dir);
        });
    }

    @Override public void onCreate() {
        super.onCreate();
        Fonts.k = Fonts.size(this) / 100f;
        Glass.paint(this);
        Dimmer.apply(this);
        // TVs sleep rather than power off: an hour or more of dark screen counts as a new start for the welcome screen
        android.content.IntentFilter screen = new android.content.IntentFilter(android.content.Intent.ACTION_SCREEN_OFF);
        screen.addAction(android.content.Intent.ACTION_SCREEN_ON);
        registerReceiver(new android.content.BroadcastReceiver() {
            private long off;
            @Override public void onReceive(android.content.Context c, android.content.Intent i) {
                if (android.content.Intent.ACTION_SCREEN_OFF.equals(i.getAction())) { off = android.os.SystemClock.elapsedRealtime(); return; }
                long slept = off == 0 ? 0 : android.os.SystemClock.elapsedRealtime() - off;
                off = 0;
                if (slept < WELCOME_AFTER || !Prefs.get(c, "welcome_on", "1").equals("1")) return;
                try { startActivity(new android.content.Intent(c, WelcomeActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); }
                catch (RuntimeException ignored) { }
            }
        }, screen);
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override public void onActivityResumed(Activity a) { top = new WeakReference<>(a); if (!(a instanceof SendActivity)) under = new WeakReference<>(a); }
            @Override public void onActivityPaused(Activity a) { if (top.get() == a) top = new WeakReference<>(null); }
            @Override public void onActivityCreated(Activity a, Bundle b) { Glass.paint(a); }
            @Override public void onActivityStarted(Activity a) { }
            @Override public void onActivityStopped(Activity a) { }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
            @Override public void onActivityDestroyed(Activity a) { }
        });
    }
}
