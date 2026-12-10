package com.sidra.tv;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.view.KeyEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The remote's app buttons (Netflix, YouTube…). On many TVs it is the maker's launcher that answers them, so they die when it is turned
 * off; Sidra answers them instead. Known remotes work by themselves; any other button can be taught in Settings.
 */
final class Buttons {
    private Buttons() { }

    /** remotes we have measured: maker, the button's scan code, the app */
    private static final String[][] KNOWN = {
        {"TCL", "242", "com.netflix.ninja"},
        {"TCL", "245", "com.google.android.youtube.tv"},
        {"TCL", "752", "com.amazon.amazonvideo.livingroom"},
        {"TCL", "651", "com.tcl.browser"},
    };

    /** a button can open the Mushaf too */
    static final String MUSHAF = "sidra:mushaf";

    private static android.content.SharedPreferences saved(Context c) { return c.getSharedPreferences("sidra_buttons", Context.MODE_PRIVATE); }

    /** scan code → app. An empty app means the person told Sidra to leave that button alone */
    static Map<Integer, String> all(Context c) {
        Map<Integer, String> m = new LinkedHashMap<>();
        for (String[] k : KNOWN) if (Build.MANUFACTURER.equalsIgnoreCase(k[0])) m.put(Integer.parseInt(k[1]), k[2]);
        for (Map.Entry<String, ?> e : saved(c).getAll().entrySet()) m.put(Integer.parseInt(e.getKey()), String.valueOf(e.getValue()));
        return m;
    }

    static void set(Context c, int scan, String pkg) { saved(c).edit().putString(String.valueOf(scan), pkg).apply(); }

    /** arrows, OK, Back, Home, volume and power always keep their own job */
    static boolean ordinary(int key) {
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_DPAD_DOWN: case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_HOME:
            case KeyEvent.KEYCODE_VOLUME_UP: case KeyEvent.KEYCODE_VOLUME_DOWN: case KeyEvent.KEYCODE_VOLUME_MUTE: case KeyEvent.KEYCODE_POWER:
                return true;
            default:
                return false;
        }
    }

    private static Intent start(Context c, String pkg) {
        PackageManager pm = c.getPackageManager();
        // these two want to know it was their button that was pressed
        String action = pkg.equals("com.netflix.ninja") ? "com.netflix.action.NETFLIX_KEY_START"
                : pkg.equals("com.amazon.amazonvideo.livingroom") ? "com.amazon.amazonvideo.livingroom.AMAZON_BUTTON" : null;
        if (action != null) {
            Intent i = new Intent(action).setPackage(pkg);
            if (i.resolveActivity(pm) != null) return i;
        }
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        return i != null ? i : pm.getLaunchIntentForPackage(pkg);
    }

    static boolean canOpen(Context c, String pkg) {
        if (Sources.CHOICE.equals(pkg)) return Sources.available(c);
        if (MUSHAF.equals(pkg)) return true;
        return pkg != null && !pkg.isEmpty() && start(c, pkg) != null;
    }

    static void open(Context c, String pkg) {
        if (Sources.CHOICE.equals(pkg)) { Sources.open(c); return; }
        if (MUSHAF.equals(pkg)) { c.startActivity(new Intent(c, MushafActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; }
        Intent i = start(c, pkg);
        if (i == null) return;
        Guard.open(c, pkg, i);
    }

    /** every app with an icon, for choosing what a button opens: package → name */
    static Map<String, String> apps(Context c) {
        PackageManager pm = c.getPackageManager();
        List<ResolveInfo> found = new ArrayList<>(pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0));
        found.addAll(pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0));
        Map<String, String> m = new LinkedHashMap<>();
        m.put(MUSHAF, L.ar(c) ? "المصحف الشريف" : "The Mushaf");
        m.put(Sources.CHOICE, L.ar(c) ? "قائمة المصادر (HDMI)" : "Sources list (HDMI)");
        for (ResolveInfo r : found) {
            String p = r.activityInfo.packageName;
            if (!p.startsWith("com.sidra.tv") && !m.containsKey(p)) m.put(p, String.valueOf(r.activityInfo.applicationInfo.loadLabel(pm)));
        }
        return m;
    }
}
