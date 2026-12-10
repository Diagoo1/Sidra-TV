package com.sidra.tv;

import android.accessibilityservice.AccessibilityService;
import android.view.KeyEvent;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * Two jobs, only while the person has switched it on. The phone remote can steer other apps: move the focus, press, Back and Home.
 * And the remote's app buttons open their apps (see Buttons). It reads nothing on the screen by itself and keeps no record of key presses.
 */
public class RemoteAccess extends AccessibilityService {
    static volatile RemoteAccess live;

    @Override protected void onServiceConnected() { live = this; }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }
    @Override public boolean onUnbind(android.content.Intent i) { live = null; return super.onUnbind(i); }

    /** set while Settings waits for the person to press the button they want to teach */
    static volatile java.util.function.IntConsumer learner;
    private int swallow;   // the release of a button we took is ours too

    @Override protected boolean onKeyEvent(KeyEvent e) {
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
