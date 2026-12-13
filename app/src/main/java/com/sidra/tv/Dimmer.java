package com.sidra.tv;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.WindowManager;

import java.util.Calendar;

/**
 * The picture darker than the TV's own lowest setting, and warmer at night: one plain colour laid over every app. It takes no keys
 * and no touches. It lives as long as Sidra's process does, which for the home screen is as long as the TV is on.
 * (The idea comes from the Brightness add-on of Clean Your TV, MIT.)
 */
final class Dimmer {
    private Dimmer() { }

    static final int LOWEST = 20;   // never so dark that the way back cannot be seen
    private static View layer;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Context app;
    private static final Runnable TICK = () -> apply(app);

    static int num(Context c, String key, int fallback) {
        try { return Integer.parseInt(Prefs.get(c, key, String.valueOf(fallback))); }
        catch (NumberFormatException e) { return fallback; }
    }

    static int day(Context c) { return Math.max(LOWEST, Math.min(100, num(c, "dim_level", 100))); }
    static int nightLevel(Context c) { return Math.max(LOWEST, Math.min(100, num(c, "dim_night_level", 50))); }
    static int warmth(Context c) { return Math.max(0, Math.min(100, num(c, "dim_warm", 40))); }
    /** 0 off, 1 on now, 2 between two hours */
    static int mode(Context c) { return Math.max(0, Math.min(2, num(c, "dim_night", 0))); }
    /** the hours of night mode, in minutes after midnight */
    static int from(Context c) { return num(c, "dim_from_m", num(c, "dim_from", 21) * 60); }
    static int to(Context c) { return num(c, "dim_to_m", num(c, "dim_to", 6) * 60); }
    /** off puts the screen back to normal and keeps every other setting */
    static boolean on(Context c) { return !Prefs.get(c, "dim_on", "1").equals("0"); }

    static boolean isNight(Context c) {
        if (mode(c) != 2) return mode(c) == 1;
        Calendar now = Calendar.getInstance();
        int m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE), a = from(c), b = to(c);
        return a <= b ? m >= a && m < b : m >= a || m < b;
    }

    /** puts the layer the settings ask for on the screen, or takes it away */
    static void apply(Context c) {
        if (c == null) return;
        app = c.getApplicationContext();
        MAIN.removeCallbacks(TICK);
        if (mode(app) == 2 || Atmosphere.light(app)) MAIN.postDelayed(TICK, 60_000);
        boolean night = isNight(app);
        float dark = 1f - Math.min(night ? nightLevel(app) : day(app), Atmosphere.level(app)) / 100f;
        float amber = night ? warmth(app) / 100f * 0.22f : 0f;
        float alpha = on(app) || Atmosphere.light(app) ? dark + amber * (1f - dark) : 0f;
        WindowManager wm = (WindowManager) app.getSystemService(Context.WINDOW_SERVICE);
        if (alpha <= 0.001f || !Settings.canDrawOverlays(app)) {
            if (layer != null) { try { wm.removeView(layer); } catch (RuntimeException ignored) { } layer = null; }
            return;
        }
        // black and amber folded into one colour, so there is only one sheet to draw
        float share = amber / alpha;
        int colour = Color.argb(Math.round(alpha * 255), Math.round(255 * share), Math.round(120 * share), 0);
        if (layer == null) {
            View v = new View(app);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            try { wm.addView(v, lp); layer = v; } catch (RuntimeException e) { return; }
        }
        layer.setBackgroundColor(colour);
    }
}
