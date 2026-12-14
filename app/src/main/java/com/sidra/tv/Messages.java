package com.sidra.tv;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * «رسائل البيت»: a short line of plain text from a phone, on a glass banner that takes no focus and goes by itself. Only the phones
 * the person at the TV has allowed; a new one is listed there and waits.
 */
final class Messages {
    private Messages() { }

    static final int LONGEST = 200, SECONDS = 20;

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("sidra_messages", Context.MODE_PRIVATE); }

    static boolean on(Context c) { return Prefs.get(c, "messages", "0").equals("1"); }

    /** the phones that have written, by their pairing token */
    static List<String> senders(Context c) {
        List<String> out = new ArrayList<>();
        for (String k : sp(c).getAll().keySet()) if (k.startsWith("name_")) out.add(k.substring(5));
        java.util.Collections.sort(out);
        return out;
    }

    static String name(Context c, String token) { return sp(c).getString("name_" + token, ""); }

    static boolean allowed(Context c, String token) { return sp(c).getBoolean("ok_" + token, false); }

    static void allow(Context c, String token, boolean yes) { sp(c).edit().putBoolean("ok_" + token, yes).apply(); }

    static void forget(Context c) { sp(c).edit().clear().apply(); }

    /** from the phone server: "ok", "off", "wait" (not allowed yet), "perm" or "bad" */
    static String send(Context c, String token, String name, String text, int minutes) {
        if (!on(c)) return "off";
        text = text.replaceAll("\\p{Cntrl}+", " ").trim();
        name = name == null ? "" : name.replaceAll("\\p{Cntrl}+", " ").trim();
        if (name.length() > 24) name = name.substring(0, 24);
        if (name.isEmpty()) name = "?";
        if (text.isEmpty() || text.length() > LONGEST || token == null) return "bad";
        sp(c).edit().putString("name_" + token, name).apply();
        if (!allowed(c, token)) return "wait";
        if (!Settings.canDrawOverlays(c) && SidraApp.top() == null) return "perm";
        minutes = Math.max(0, Math.min(24 * 60, minutes));
        if (minutes == 0) { show(c, name, text); return "ok"; }
        long at = System.currentTimeMillis() + minutes * 60_000L;
        Intent i = new Intent(c, MessageReceiver.class).putExtra("name", name).putExtra("text", text);
        PendingIntent later = PendingIntent.getBroadcast(c, (int) (at / 1000), i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, later);
        return "ok";
    }

    /** the same banner for the app's own quiet words */
    static void notice(Context c, String title, String text) { banner(c, title, text); }

    /** over whatever is on the screen when Android allows it, otherwise over Sidra's own screen */
    static void show(Context c, String name, String text) {
        final Context app = c.getApplicationContext();
        new Handler(Looper.getMainLooper()).post(() -> {   // one thread for the brain
            if (GatheringActivity.take(name, text)) return;   // said during the sitting's pause: it goes on that page
            if (Brain.decide(app, Brain.MESSAGE) == Brain.LATER) Brain.later(() -> show(app, name, text));
            else say(app, name, text);
        });
    }

    private static void say(Context c, String name, String text) {
        banner(c, (L.ar(c) ? "رسالة من " : "A message from ") + name, text);
    }

    private static void banner(final Context context, final String title, final String text) {
        new Handler(Looper.getMainLooper()).post(() -> {
            final Context c = L.wrap(context.getApplicationContext());
            final float u = c.getResources().getDisplayMetrics().widthPixels / 1920f;
            final boolean over = Settings.canDrawOverlays(c);
            final Activity a = SidraApp.top();
            if (!over && a == null) return;
            final Notice n = new Notice(c, title, text);
            final Runnable away;
            if (over) {
                final WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
                try { wm.addView(n.holder, n.window()); } catch (RuntimeException e) { return; }
                away = () -> { try { wm.removeView(n.holder); } catch (RuntimeException ignored) { } };
            } else {
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
                lp.topMargin = Math.round(Notice.TOP * u);
                a.addContentView(n.holder, lp);
                away = () -> { if (n.holder.getParent() instanceof ViewGroup) ((ViewGroup) n.holder.getParent()).removeView(n.holder); };
            }
            n.enter(SECONDS * 1000L);
            n.holder.postDelayed(() -> n.leave(away), SECONDS * 1000L);
        });
    }
}
