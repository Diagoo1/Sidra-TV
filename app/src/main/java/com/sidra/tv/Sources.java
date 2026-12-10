package com.sidra.tv;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.view.KeyEvent;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * "Which input am I on?" Every maker does it differently, so Sidra tries, in order: the standard input list (TCL and most Google TVs),
 * the Hikeen/HiSilicon boards' own side menu, and last a list of its own made from what Android says the TV has.
 */
final class Sources {
    private Sources() { }

    /** how a remote button asks for it, in Buttons */
    static final String CHOICE = "sidra:sources";

    /** the keys a remote's Source button sends */
    static boolean isKey(int key) {
        return key == KeyEvent.KEYCODE_TV || key == KeyEvent.KEYCODE_TV_INPUT || key == KeyEvent.KEYCODE_STB_INPUT || key == KeyEvent.KEYCODE_AVR_INPUT;
    }

    private static Intent standard() { return new Intent("com.android.tv.action.VIEW_INPUTS"); }

    private static Intent hikeen() {
        return new Intent().setComponent(new ComponentName("com.hikeen.tvsettings", "com.hikeen.tvsettings.menu.HotkeyService"))
                .putExtra("keyevent_keycode", 2001).putExtra("keyevent_keystate", 1);   // 2001 is their Source key, state 1 a press
    }

    static List<TvInputInfo> inputs(Context c) {
        List<TvInputInfo> out = new ArrayList<>();
        TvInputManager m = (TvInputManager) c.getSystemService(Context.TV_INPUT_SERVICE);
        if (m != null) for (TvInputInfo i : m.getTvInputList()) if (i.isPassthroughInput()) out.add(i);
        return out;
    }

    static boolean available(Context c) {
        return standard().resolveActivity(c.getPackageManager()) != null || c.getPackageManager().resolveService(hikeen(), 0) != null || !inputs(c).isEmpty();
    }

    static void open(Context c) {
        try {
            if (standard().resolveActivity(c.getPackageManager()) != null) {
                c.startActivity(standard().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            }
        } catch (RuntimeException ignored) { }
        try {
            if (c.getPackageManager().resolveService(hikeen(), 0) != null && c.startService(hikeen()) != null) return;
        } catch (RuntimeException ignored) { }
        if (!inputs(c).isEmpty()) {
            c.startActivity(new Intent(c, SettingsActivity.class).putExtra("page", "sources").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        Toast.makeText(c, L.ar(c) ? "هذا التلفزيون لا يعرض قائمة مصادر للتطبيقات" : "This TV does not offer its inputs to apps", Toast.LENGTH_LONG).show();
    }

    static void switchTo(Context c, TvInputInfo i) {
        try {
            c.startActivity(new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(i.getId())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            Toast.makeText(c, L.ar(c) ? "تعذّر فتح هذا المدخل" : "Could not open this input", Toast.LENGTH_LONG).show();
        }
    }
}
