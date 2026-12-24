package com.sidra.tv;

import android.accessibilityservice.AccessibilityService;
import android.view.KeyEvent;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * Three jobs, only while the person has switched it on. The phone remote can steer other apps: move the focus, press, Back and Home.
 * And the remote's app buttons open their apps (see Buttons).
 * And the screen saver learns that an open app was left (see AppSaver). It reads nothing on the screen by itself and keeps no record of key presses.
 */
public class RemoteAccess extends AccessibilityService {
    static volatile RemoteAccess live;

    private AppSaver saver;

    @Override protected void onServiceConnected() {
        live = this;
        chosen(this, true);
        if (saver == null) saver = new AppSaver(this);
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        // a mouse, or a remote app on a phone, sends no keys here: what it does to the page tells that someone is there
        CharSequence by = e.getPackageName();
        if (by == null || !by.toString().equals(getPackageName())) AppSaver.used();   // Sidra's own cards change by themselves
        if (saver != null && e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) saver.window(by);
    }
    @Override public void onInterrupt() { }
    @Override public boolean onUnbind(android.content.Intent i) {
        live = null;
        if (!named(this)) chosen(this, false);   // switched off by the person; a set that kills Sidra never gets this far
        if (saver != null) { saver.stop(); saver = null; }
        return super.onUnbind(i);
    }

    private static long healed;

    /**
     * Switched on by the person, yet not running. Some sets (TCL) forbid Android to start it while Sidra is closed, so it is lost at every
     * update and restart: the home starts it again. Others (Hikeen) force-stop Sidra when a video app opens, which also strikes it off
     * Android's list: Keeper, which the system brings back at once, puts it back. Switched off by the person, it is left alone.
     */
    static void heal(android.content.Context c) {
        long now = android.os.SystemClock.elapsedRealtime();
        if (live != null || !AdDns.allowed(c) || healed != 0 && now - healed < 60_000L) return;
        if (!named(c) && !note(c).getBoolean("access_on", false)) return;
        healed = now;
        switchOn(c);
        // Android may still hold the stop against it and only write the name down: taken out and put in once more, it starts
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> { if (live == null && named(c)) switchOn(c); }, 4000);
    }

    /** on Android's own list of services that are switched on */
    private static boolean named(android.content.Context c) {
        String on = android.provider.Settings.Secure.getString(c.getContentResolver(), android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return on != null && (":" + on + ":").contains(":" + c.getPackageName() + "/" + RemoteAccess.class.getName() + ":");
    }

    /** for the whole set, not for one profile */
    private static android.content.SharedPreferences note(android.content.Context c) { return c.getSharedPreferences("sidra_access", MODE_PRIVATE); }
    private static void chosen(android.content.Context c, boolean on) { note(c).edit().putBoolean("access_on", on).apply(); }

    /** switches the service on without leaving the page, where TV setup has given Sidra the right to; false if the person has to do it */
    static boolean switchOn(android.content.Context c) {
        if (!AdDns.allowed(c)) return false;
        try {
            android.content.ContentResolver r = c.getContentResolver();
            String mine = c.getPackageName() + "/" + RemoteAccess.class.getName(), key = android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES;
            String cur = android.provider.Settings.Secure.getString(r, key);
            String rest = "";   // the others, exactly as they were
            if (cur != null) for (String one : cur.split(":")) if (!one.isEmpty() && !one.equals(mine)) rest += (rest.isEmpty() ? "" : ":") + one;
            // named but not running (Android gives up on it after a force stop): only taking it out and putting it back starts it
            boolean stuck = cur != null && !cur.equals(rest);
            if (stuck) android.provider.Settings.Secure.putString(r, key, rest);
            final String all = rest.isEmpty() ? mine : rest + ":" + mine;
            // a moment apart, or Android sees only the end of it and finds nothing changed
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                android.provider.Settings.Secure.putString(r, key, all);
                android.provider.Settings.Secure.putInt(r, android.provider.Settings.Secure.ACCESSIBILITY_ENABLED, 1);
            }, stuck ? 900 : 0);
            return true;
        } catch (RuntimeException e) { return false; }
    }

    /** set while Settings waits for the person to press the button they want to teach */
    static volatile java.util.function.IntConsumer learner;
    private int swallow;   // the release of a button we took is ours too

    @Override protected boolean onKeyEvent(KeyEvent e) {
        AppSaver.used();
        int scan = e.getScanCode();
        if (scan == 0 || Buttons.ordinary(e.getKeyCode())) return false;
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (!down && scan == swallow) { swallow = 0; return true; }
        java.util.function.IntConsumer l = learner;
        if (l != null && down) {
            learner = null;
            swallow = scan;
            l.accept(scan);
            return true;
        }
        String app = Buttons.all(this).get(scan);
        if (app == null && Sources.isKey(e.getKeyCode())) app = Sources.CHOICE;   // the Source button needs no teaching
        if (!Buttons.canOpen(this, app)) return false;
        if (down && e.getRepeatCount() == 0) Buttons.open(this, app);
        swallow = scan;
        return true;
    }

    /** puts the TV to sleep, the same as its power button; false when the service is off */
    static boolean sleep() {
        RemoteAccess s = live;
        return s != null && android.os.Build.VERSION.SDK_INT >= 28 && s.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    }

    /** switches the screen off; if Sidra's service is not on yet, says so and opens the page where it is switched on */
    static void sleepOrAsk(android.content.Context c) {
        if (sleep()) return;
        boolean ar = L.ar(c);
        android.widget.Toast.makeText(c, ar ? "مرة واحدة فقط: فعّل «سِدرة» من تسهيلات الوصول" : "Once only: switch Sidra on under Accessibility", android.widget.Toast.LENGTH_LONG).show();
        openSettings(c);
    }

    /** the accessibility page. Some TVs (TCL) answer the usual request with an empty stub, so their own name for it comes first */
    static void openSettings(android.content.Context c) {
        for (String action : new String[] {"android.settings.ACCESSIBILITY_TV_OEM_LINK", android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS}) {
            try {
                c.startActivity(new android.content.Intent(action).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            } catch (RuntimeException ignored) { }
        }
    }

    /** true if it was handled */
    static boolean press(String k) {
        RemoteAccess s = live;
        if (s == null) return false;
        switch (k) {
            case "back": return s.performGlobalAction(GLOBAL_ACTION_BACK);
            case "home": return s.performGlobalAction(GLOBAL_ACTION_HOME);
            case "menu": return s.performGlobalAction(GLOBAL_ACTION_RECENTS);
        }
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null) return false;
        AccessibilityNodeInfo cur = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (cur == null) cur = root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY);
        if (k.equals("ok")) {
            for (AccessibilityNodeInfo n = cur; n != null; n = n.getParent()) if (n.isClickable()) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            return false;
        }
        int dir = k.equals("up") ? View.FOCUS_UP : k.equals("down") ? View.FOCUS_DOWN : k.equals("left") ? View.FOCUS_LEFT : k.equals("right") ? View.FOCUS_RIGHT : 0;
        if (dir == 0) return false;
        AccessibilityNodeInfo next = cur == null ? first(root) : cur.focusSearch(dir);
        if (next == null) return false;
        return next.performAction(AccessibilityNodeInfo.ACTION_FOCUS) || next.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS);
    }

    private static AccessibilityNodeInfo first(AccessibilityNodeInfo n) {
        if (n.isFocusable() && n.isVisibleToUser()) return n;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            if (c == null) continue;
            AccessibilityNodeInfo f = first(c);
            if (f != null) return f;
        }
        return null;
    }
}
