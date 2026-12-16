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
        if (repeated(c, token, text)) return "ok";   // the same words from the same phone a moment ago: once is enough
        if (tooMany(c, token)) return "busy";
        if (minutes == 0 && Scenes.guests(c)) minutes = 1;   // guests are in the house: it waits and is shown when they are gone
        if (minutes == 0) { show(c, name, text); return "ok"; }
        long at = System.currentTimeMillis() + minutes * 60_000L;
        int id = sp(c).getInt("seq", 0) + 1;   // a number of its own, so two for the same minute never take each other's place
        try {
            sp(c).edit().putInt("seq", id).putString("q_" + id, new org.json.JSONObject().put("t", token).put("n", name).put("x", text).put("at", at).toString()).apply();
        } catch (org.json.JSONException e) { return "bad"; }
        arm(c, id, at);
        return "ok";
    }

    private static void arm(Context c, int id, long at) {
        PendingIntent later = PendingIntent.getBroadcast(c, id, new Intent(c, MessageReceiver.class).putExtra("id", id), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (android.os.Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, later);
        else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, later);
    }

    private static final long SAME = 2 * 60_000L, SPAN = 10 * 60_000L, WAITED_MOST = 6 * 3_600_000L;
    private static final int MOST_IN_SPAN = 6, HISTORY = 30;

    private static boolean repeated(Context c, String token, String text) {
        String was = sp(c).getString("last_" + token, "");
        long now = System.currentTimeMillis();
        boolean same = was.startsWith(text.hashCode() + "@") && now - Long.parseLong(was.substring(was.indexOf('@') + 1)) < SAME;
        if (!same) sp(c).edit().putString("last_" + token, text.hashCode() + "@" + now).apply();
        return same;
    }

    /** one phone cannot fill the screen: a few in ten minutes */
    private static boolean tooMany(Context c, String token) {
        long now = System.currentTimeMillis();
        StringBuilder keep = new StringBuilder();
        int n = 0;
        for (String s : sp(c).getString("rate_" + token, "").split(",")) {
            if (s.isEmpty()) continue;
            try { if (now - Long.parseLong(s) < SPAN) { keep.append(s).append(','); n++; } } catch (NumberFormatException ignored) { }
        }
        if (n >= MOST_IN_SPAN) return true;
        sp(c).edit().putString("rate_" + token, keep.append(now).toString()).apply();
        return false;
    }

    /** one that was set for later has come due: it is checked again, because the phone may have been stopped since */
    static void due(Context c, int id) {
        String q = sp(c).getString("q_" + id, null);
        if (q == null) return;   // it was cancelled
        sp(c).edit().remove("q_" + id).remove("at_" + id).apply();
        try {
            org.json.JSONObject o = new org.json.JSONObject(q);
            String name = o.getString("n"), text = o.getString("x");
            if (!on(c)) { note(c, name, text, "dropped"); return; }
            if (!allowed(c, o.getString("t"))) { note(c, name, text, "stopped"); return; }
            if (System.currentTimeMillis() - o.getLong("at") > WAITED_MOST) { note(c, name, text, "expired"); return; }   // the TV was off for hours
            if (Scenes.guests(c)) {   // a message for the house is not shown over guests: tried again in five minutes, until it expires
                sp(c).edit().putString("q_" + id, q).putLong("at_" + id, System.currentTimeMillis() + 5 * 60_000L).apply();
                arm(c, id, System.currentTimeMillis() + 5 * 60_000L);
                return;
            }
            show(c, name, text);
        } catch (org.json.JSONException ignored) { }
    }

    /** after a reboot the alarms are gone: set again the ones still waiting */
    static void reschedule(Context c) {
        long now = System.currentTimeMillis();
        for (int[] w : waiting(c)) arm(c, w[0], Math.max(now + 3000, sp(c).getLong("at_" + w[0], 0)));
    }

    /** the ones set for later: {id}, with the time through at(), soonest first */
    private static List<int[]> waiting(Context c) {
        List<int[]> out = new ArrayList<>();
        for (String k : sp(c).getAll().keySet()) if (k.startsWith("q_")) {
            try {
                int id = Integer.parseInt(k.substring(2));
                sp(c).edit().putLong("at_" + id, new org.json.JSONObject(sp(c).getString(k, "{}")).getLong("at")).apply();
                out.add(new int[] {id});
            } catch (NumberFormatException | org.json.JSONException ignored) { }
        }
        java.util.Collections.sort(out, (x, y) -> Long.compare(sp(c).getLong("at_" + x[0], 0), sp(c).getLong("at_" + y[0], 0)));
        return out;
    }

    static final class Line { int id; String name, text; long at; }

    static List<Line> scheduled(Context c) {
        List<Line> out = new ArrayList<>();
        for (int[] w : waiting(c)) {
            try {
                org.json.JSONObject o = new org.json.JSONObject(sp(c).getString("q_" + w[0], "{}"));
                Line l = new Line();
                l.id = w[0]; l.name = o.getString("n"); l.text = o.getString("x"); l.at = o.getLong("at");
                out.add(l);
            } catch (org.json.JSONException ignored) { }
        }
        return out;
    }

    static void cancel(Context c, int id) {
        String q = sp(c).getString("q_" + id, null);
        sp(c).edit().remove("q_" + id).remove("at_" + id).apply();
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(PendingIntent.getBroadcast(c, id, new Intent(c, MessageReceiver.class).putExtra("id", id), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        try { if (q != null) { org.json.JSONObject o = new org.json.JSONObject(q); note(c, o.getString("n"), o.getString("x"), "cancelled"); } } catch (org.json.JSONException ignored) { }
    }

    /** what came and what became of it, newest first; kept on the TV only, and cleared with the phones' list */
    private static void note(Context c, String name, String text, String what) {
        try {
            org.json.JSONArray all = new org.json.JSONArray(sp(c).getString("hist", "[]")), out = new org.json.JSONArray();
            out.put(new org.json.JSONObject().put("t", System.currentTimeMillis()).put("n", name).put("x", text).put("s", what));
            for (int i = 0; i < all.length() && out.length() < HISTORY; i++) out.put(all.get(i));
            sp(c).edit().putString("hist", out.toString()).apply();
        } catch (org.json.JSONException ignored) { }
    }

    static List<String[]> history(Context c) {
        List<String[]> out = new ArrayList<>();
        try {
            org.json.JSONArray all = new org.json.JSONArray(sp(c).getString("hist", "[]"));
            for (int i = 0; i < all.length(); i++) {
                org.json.JSONObject o = all.getJSONObject(i);
                out.add(new String[] {o.getString("n"), o.getString("x"), o.getString("s"), String.valueOf(o.getLong("t"))});
            }
        } catch (org.json.JSONException ignored) { }
        return out;
    }

    /** the same banner for the app's own quiet words */
    /** over Sidra's own screen: the page behind is copied small and goes under the glass, so its words blur instead of crossing the notice's */
    static void frostUnder(Notice n, Activity a) {
        try {
            android.view.View page = a.getWindow().getDecorView();
            int sw = page.getWidth(), sh = page.getHeight();
            if (sw <= 0 || sh <= 0) return;
            float u = a.getResources().getDisplayMetrics().widthPixels / 1920f;
            android.graphics.Bitmap soft = android.graphics.Bitmap.createBitmap(Math.max(1, sw / 14), Math.max(1, sh / 14), android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas cv = new android.graphics.Canvas(soft);
            cv.scale(soft.getWidth() / (float) sw, soft.getHeight() / (float) sh);
            page.draw(cv);
            Glass.frost(n.box, soft, (sw - Notice.WIDTH * u) / 2f, (Notice.TOP + 20) * u, sw, sh);
        } catch (RuntimeException ignored) { }
    }

    static void notice(Context c, String title, String text) { banner(c, title, text); }

    /** over whatever is on the screen when Android allows it, otherwise over Sidra's own screen */
    static void show(Context c, String name, String text) {
        final Context app = c.getApplicationContext();
        new Handler(Looper.getMainLooper()).post(() -> {   // one thread for the brain
            if (GatheringActivity.take(name, text)) { note(app, name, text, "shown"); return; }   // said during the sitting's pause: it goes on that page
            if (Brain.decide(app, Brain.MESSAGE) == Brain.LATER) { note(app, name, text, "held"); Brain.later(() -> show(app, name, text)); }
            else { note(app, name, text, "shown"); say(app, name, text); }
        });
    }

    private static void say(Context c, String name, String text) {
        banner(c, (L.ar(c) ? "رسالة من " : "A message from ") + name, text);
        Chime.play(c);   // it came from outside
    }

    private static void banner(final Context context, final String title, final String text) {
        new Handler(Looper.getMainLooper()).post(() -> {
            final Context c = L.wrap(context.getApplicationContext());
            final float u = c.getResources().getDisplayMetrics().widthPixels / 1920f;
            final boolean over = Settings.canDrawOverlays(c);
            final Activity a = SidraApp.top();
            if (!over && a == null) return;
            final Notice n = new Notice(c, title, text);
            if (a != null) frostUnder(n, a);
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
