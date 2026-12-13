package com.sidra.tv;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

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
        banner(c, (L.ar(c) ? "رسالة من " : "A message from ") + name, text);
    }

    private static void banner(final Context context, final String title, final String text) {
        new Handler(Looper.getMainLooper()).post(() -> {
            final Context c = L.wrap(context.getApplicationContext());
            final float u = c.getResources().getDisplayMetrics().widthPixels / 1920f;
            final boolean over = Settings.canDrawOverlays(c);
            final Activity a = SidraApp.top();
            if (!over && a == null) return;
            final FrameLayout holder = new FrameLayout(c);
            LinearLayout box = Glass.notice(c, holder, 48 * u);
            box.setOrientation(LinearLayout.HORIZONTAL);
            box.setGravity(Gravity.CENTER_VERTICAL);
            box.setLayoutDirection(L.dir(c));
            box.setPadding(Math.round(50 * u), Math.round(30 * u), Math.round(50 * u), Math.round(30 * u));
            TextView from = line(c, title, 23 * u, 0xE6FFFFFF);
            TextView say = line(c, text, 40 * u, 0xFFFFFFFF);
            say.setMaxWidth(Math.round(1200 * u));
            android.widget.ImageView bell = new android.widget.ImageView(c);
            bell.setImageResource(R.drawable.ic_bell);
            bell.setColorFilter(0xFFFFFFFF);
            LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(Math.round(34 * u), Math.round(34 * u));
            il.setMarginEnd(Math.round(28 * u));
            box.addView(bell, il);
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(from, new LinearLayout.LayoutParams(-2, -2));
            col.addView(say, new LinearLayout.LayoutParams(-2, -2));
            box.addView(col, new LinearLayout.LayoutParams(-2, -2));
            final Runnable away;
            if (over) {
                final WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
                lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
                lp.y = Math.round(28 * u);
                try { wm.addView(holder, lp); } catch (RuntimeException e) { return; }
                away = () -> { try { wm.removeView(holder); } catch (RuntimeException ignored) { } };
            } else {
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
                lp.topMargin = Math.round(28 * u);
                a.addContentView(holder, lp);
                away = () -> { if (holder.getParent() instanceof ViewGroup) ((ViewGroup) holder.getParent()).removeView(holder); };
            }
            holder.setAlpha(0f);
            holder.setTranslationY(-40 * u);
            holder.animate().alpha(1f).translationY(0).setDuration(520).setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).start();
            holder.postDelayed(() -> holder.animate().alpha(0f).translationY(-40 * u).setDuration(420).withEndAction(away).start(), SECONDS * 1000L);
        });
    }

    private static TextView line(Context c, String s, float size, int colour) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * Fonts.k);
        t.setTextColor(colour);
        t.setTypeface(Fonts.medium(c));
        t.setIncludeFontPadding(false);
        Glass.readable(t);
        return t;
    }
}
