package com.sidra.tv;

import android.accessibilityservice.AccessibilityService;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * Lets the phone remote steer other apps too: it moves the focus and presses what is focused, and does Back and Home. It reads nothing and
 * listens to nothing (no events are asked for): it only acts when the phone sends a key, and only while the person has switched it on.
 */
public class RemoteAccess extends AccessibilityService {
    static volatile RemoteAccess live;

    @Override protected void onServiceConnected() { live = this; }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }
    @Override public boolean onUnbind(android.content.Intent i) { live = null; return super.onUnbind(i); }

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
