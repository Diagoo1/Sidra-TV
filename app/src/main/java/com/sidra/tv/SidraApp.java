package com.sidra.tv;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.view.View;

import java.lang.ref.WeakReference;

/** Remembers which of Sidra's screens is in front, so the phone remote can steer it. Does nothing else. */
public final class SidraApp extends Application {
    private static WeakReference<Activity> top = new WeakReference<>(null);

    static Activity top() { return top.get(); }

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
        Glass.paint(this);
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override public void onActivityResumed(Activity a) { top = new WeakReference<>(a); }
            @Override public void onActivityPaused(Activity a) { if (top.get() == a) top = new WeakReference<>(null); }
            @Override public void onActivityCreated(Activity a, Bundle b) { Glass.paint(a); }
            @Override public void onActivityStarted(Activity a) { }
            @Override public void onActivityStopped(Activity a) { }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
            @Override public void onActivityDestroyed(Activity a) { }
        });
    }
}
