package com.sidra.tv;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.security.MessageDigest;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Parental control: one 4-digit PIN for the whole box (not per profile, so a child's profile cannot change it), a list of apps that ask for it
 * before opening, and the settings, which ask for it too unless the manager leaves them open. The first profile is the manager's; each other profile can be given its own limits.
 * Every way of opening an app (the home, search, the phone, the remote's buttons) goes through here. The PIN is kept as a salted hash.
 * It guards what is opened through Sidra only.
 */
final class Guard {
    private Guard() { }

    interface Result { void done(String pin); }

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("sidra_guard", Context.MODE_PRIVATE); }

    static boolean hasPin(Context c) { return !sp(c).getString("hash", "").isEmpty(); }

    private static String hash(String salt, String pin) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest((salt + ":" + pin).getBytes("UTF-8"));
            StringBuilder b = new StringBuilder();
            for (byte x : d) b.append(String.format("%02x", x));
            return b.toString();
        } catch (Exception e) { return ""; }
    }

    static void setPin(Context c, String pin) {
        String salt = Long.toHexString(System.nanoTime() ^ new java.security.SecureRandom().nextLong());
        sp(c).edit().putString("salt", salt).putString("hash", hash(salt, pin)).apply();
    }

    static boolean check(Context c, String pin) { return hash(sp(c).getString("salt", ""), pin).equals(sp(c).getString("hash", "x")); }

    /** turns the control off: no PIN and nothing locked */
    static void clear(Context c) { sp(c).edit().clear().apply(); }

    static Set<String> locked(Context c) {
        Set<String> out = new LinkedHashSet<>();
        for (String s : sp(c).getString("apps", "").split(",")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    static boolean isLocked(Context c, String pkg) { return hasPin(c) && (locked(c).contains(pkg) || appState(c, Prefs.profile(c), pkg) == ASK_PIN); }

    // ---------- what each profile may do ----------

    static final int FREE = 0, ASK_PIN = 1, GONE = 2;

    private static Set<String> csv(Context c, String key) {
        Set<String> out = new LinkedHashSet<>();
        for (String s : sp(c).getString(key, "").split(",")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    /** one app for one profile: free, behind the PIN, or not there at all */
    static int appState(Context c, int profile, String pkg) {
        if (profile == 0) return FREE;
        if (csv(c, "p" + profile + "_block").contains(pkg)) return GONE;
        return csv(c, "p" + profile + "_lock").contains(pkg) ? ASK_PIN : FREE;
    }

    static void setAppState(Context c, int profile, String pkg, int state) {
        Set<String> lock = csv(c, "p" + profile + "_lock"), block = csv(c, "p" + profile + "_block");
        lock.remove(pkg);
        block.remove(pkg);
        if (state == ASK_PIN) lock.add(pkg);
        if (state == GONE) block.add(pkg);
        sp(c).edit().putString("p" + profile + "_lock", android.text.TextUtils.join(",", lock)).putString("p" + profile + "_block", android.text.TextUtils.join(",", block)).apply();
    }

    static int limitedApps(Context c, int profile) { return csv(c, "p" + profile + "_lock").size() + csv(c, "p" + profile + "_block").size(); }

    /** the apps this profile does not see at all */
    static Set<String> blocked(Context c) { int p = Prefs.profile(c); return hasPin(c) && p > 0 ? csv(c, "p" + p + "_block") : new LinkedHashSet<>(); }

    static boolean settingsOpen(Context c, int profile) { return sp(c).getBoolean("p" + profile + "_settings", false); }
    static void setSettingsOpen(Context c, int profile, boolean v) { sp(c).edit().putBoolean("p" + profile + "_settings", v).apply(); }
    static boolean mayEdit(Context c, int profile) { return profile == 0 || sp(c).getBoolean("p" + profile + "_edit", true); }
    static void setMayEdit(Context c, int profile, boolean v) { sp(c).edit().putBoolean("p" + profile + "_edit", v).apply(); }
    static boolean entryLocked(Context c, int profile) { return profile == 0 || sp(c).getBoolean("p" + profile + "_enter", false); }
    static void setEntryLocked(Context c, int profile, boolean v) { sp(c).edit().putBoolean("p" + profile + "_enter", v).apply(); }

    static boolean settingsNeedPin(Context c) { return hasPin(c) && (Scenes.guests(c) || !settingsOpen(c, Prefs.profile(c))); }

    /** a profile with any limit on it: leaving it needs the PIN, or the limit would be one tap from gone */
    private static boolean limited(Context c, int profile) { return profile > 0 && (!mayEdit(c, profile) || limitedApps(c, profile) > 0); }

    /** switches profile, asking for the PIN first when the one being left or the one being entered calls for it */
    static void switchProfile(Context c, int to, Runnable done) {
        int now = Prefs.profile(c);
        Runnable go = () -> { Prefs.setProfile(c, to); Brain.profileChanged(c); done.run(); };
        if (to != now && (entryLocked(c, to) || limited(c, now))) ask(c, go); else go.run();
    }

    static void addProfile(Context c, Runnable done) {
        Runnable go = () -> { Prefs.addProfile(c); Brain.profileChanged(c); done.run(); };   // the new profile is the one in use: its alarms are set, not the old one's
        if (limited(c, Prefs.profile(c))) ask(c, go); else go.run();
    }

    /** a profile was removed: the limits of those after it move up one place with them */
    static void dropProfile(Context c, int gone, int count) {
        SharedPreferences.Editor e = sp(c).edit();
        for (int j = gone; j < count; j++) {
            for (String k : new String[] {"_lock", "_block"}) {
                String v = j + 1 < count ? sp(c).getString("p" + (j + 1) + k, null) : null;
                if (v == null) e.remove("p" + j + k); else e.putString("p" + j + k, v);
            }
            for (String k : new String[] {"_settings", "_edit", "_enter"}) {
                if (j + 1 < count && sp(c).contains("p" + (j + 1) + k)) e.putBoolean("p" + j + k, sp(c).getBoolean("p" + (j + 1) + k, false));
                else e.remove("p" + j + k);
            }
        }
        e.commit();
    }

    // ---------- opening ----------

    /** opens an app from anywhere (a screen, the phone, a button of the remote), asking for the PIN where it is due */
    static void open(Context c, String pkg, Intent app) {
        if (blocked(c).contains(pkg)) {
            android.widget.Toast.makeText(c, L.ar(c) ? "هذا التطبيق غير متاح لهذا الملف" : "This profile cannot open that app", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        app.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Runnable go = () -> { Prefs.used(c, pkg); try { c.startActivity(app); } catch (RuntimeException ignored) { } };
        // while guests are here, anything not left for them asks for the PIN, from whichever door it is opened
        boolean notForGuests = Scenes.guests(c) && hasPin(c) && !Scenes.guestApps(c).contains(pkg);
        if (!isLocked(c, pkg) && !notForGuests) go.run();
        else if (c instanceof Activity) ask(c, go);
        else try { c.startActivity(new Intent(c, GateActivity.class).putExtra("pkg", pkg).putExtra("app", app).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { }
    }

    static void setLocked(Context c, String pkg, boolean on) {
        Set<String> s = locked(c);
        if (on) s.add(pkg); else s.remove(pkg);
        sp(c).edit().putString("apps", android.text.TextUtils.join(",", s)).apply();
    }

    /** runs ok at once when there is no PIN, else after the right one is typed */
    static Dialog ask(final Context c, final Runnable ok) {
        if (!hasPin(c)) { ok.run(); return null; }
        final boolean ar = L.ar(c);
        long until = sp(c).getLong("until", 0);
        if (System.currentTimeMillis() < until) {
            android.widget.Toast.makeText(c, ar ? "محاولات كثيرة. انتظر قليلاً" : "Too many tries. Wait a moment", android.widget.Toast.LENGTH_SHORT).show();
            return null;
        }
        return pad(c, ar ? "أدخل الرمز" : "Enter the PIN", null, null, ok);
    }

    /** asks for a new PIN twice; calls back with it, or does nothing if it was cancelled */
    static void create(final Context c, final Result res) {
        final boolean ar = L.ar(c);
        pad(c, ar ? L.digits(c, "اختر رمزاً من ٤ أرقام") : "Choose a 4-digit PIN", null, first -> pad(c, ar ? "أعد إدخال الرمز" : "Enter it again", first, res, null), null);
    }

    private static int fails = 0;

    /**
     * the keypad. With confirm = null and verify = ok it checks the PIN against the stored one; with a confirm string it asks for the same
     * PIN again; with neither it hands the typed digits to res.
     */
    private static Dialog pad(final Context c, String title, final String confirm, final Result res, final Runnable verifyOk) {
        final boolean ar = L.ar(c);
        final float u = c.getResources().getDisplayMetrics().widthPixels / 1920f;
        final Dialog dlg = new Dialog(c, android.R.style.Theme_Translucent_NoTitleBar);
        Window w = dlg.getWindow();
        if (w != null) { w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0)); w.setDimAmount(0.6f); w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND); }
        final StringBuilder typed = new StringBuilder();

        // the same ground as the rest of Sidra: the person's picture, and the keypad on frosted glass over it
        final Backdrop picture = new Backdrop(c, 3_600_000L);
        picture.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { picture.start(); }
            @Override public void onViewDetachedFromWindow(View v) { picture.stop(); }
        });
        final GlassCard box = new GlassCard(c, 56 * u);
        box.source = picture;
        box.tintColor = 0x401A1C24;
        box.even = true;
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        box.setPadding(Math.round(60 * u), Math.round(44 * u), Math.round(60 * u), Math.round(44 * u));

        final TextView head = tv(c, 36 * u, Glass.TEXT, Fonts.bold(c));
        head.setText(title);
        box.addView(head);
        final TextView dots = tv(c, 64 * u, Glass.TEXT, Fonts.medium(c));
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-2, -2);
        dl.topMargin = Math.round(16 * u); dl.bottomMargin = Math.round(20 * u);
        box.addView(dots, dl);

        final Runnable paint = () -> {
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < 4; i++) s.append(i < typed.length() ? "●" : "○").append(i < 3 ? "  " : "");
            dots.setText(s);
        };
        paint.run();

        final Runnable submit = () -> {
            String pin = typed.toString();
            typed.setLength(0);
            if (verifyOk != null) {
                if (check(c, pin)) { fails = 0; dlg.dismiss(); verifyOk.run(); }
                else {
                    head.setText(ar ? "الرمز غير صحيح" : "Wrong PIN");
                    if (++fails >= 5) { fails = 0; sp(c).edit().putLong("until", System.currentTimeMillis() + 30_000).apply(); dlg.dismiss(); }
                    paint.run();
                }
            } else if (confirm != null) {
                if (confirm.equals(pin)) { dlg.dismiss(); res.done(pin); }
                else { head.setText(ar ? "غير متطابق. حاول مجدداً" : "Does not match. Try again"); paint.run(); }
            } else { dlg.dismiss(); res.done(pin); }
        };

        final java.util.function.IntConsumer digit = d -> { if (typed.length() < 4) { typed.append(d); paint.run(); if (typed.length() == 4) dots.post(submit); } };
        final Runnable back = () -> { if (typed.length() > 0) { typed.setLength(typed.length() - 1); paint.run(); } };

        String[] labels = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "✕"};
        for (int r = 0; r < 4; r++) {
            LinearLayout row = new LinearLayout(c);
            for (int k = 0; k < 3; k++) {
                final String lab = labels[r * 3 + k];
                final TextView b = tv(c, 44 * u, Glass.TEXT, Fonts.medium(c));
                b.setText(lab);
                b.setGravity(Gravity.CENTER);
                b.setFocusable(true);
                b.setClickable(true);
                b.setBackground(btn(u, false));
                b.setOnFocusChangeListener((v, f) -> { b.setBackground(btn(u, f)); b.setTextColor(f ? 0xFF1C1C1E : Glass.TEXT); });
                b.setOnClickListener(v -> {
                    if (lab.equals("⌫")) back.run();
                    else if (lab.equals("✕")) dlg.dismiss();
                    else digit.accept(lab.charAt(0) - '0');
                });
                LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(Math.round(130 * u), Math.round(96 * u));
                bl.setMargins(Math.round(8 * u), Math.round(8 * u), Math.round(8 * u), Math.round(8 * u));
                row.addView(b, bl);
                if (lab.equals("5")) dlg.setOnShowListener(d -> b.requestFocus());
            }
            box.addView(row);
        }

        dlg.setOnKeyListener((d, code, ev) -> {
            if (ev.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (code >= KeyEvent.KEYCODE_0 && code <= KeyEvent.KEYCODE_9) { digit.accept(code - KeyEvent.KEYCODE_0); return true; }
            if (code == KeyEvent.KEYCODE_DEL) { back.run(); return true; }
            return false;
        });
        android.widget.FrameLayout page = new android.widget.FrameLayout(c);
        page.addView(picture, new android.widget.FrameLayout.LayoutParams(-1, -1));
        View shade = new View(c);
        shade.setBackgroundColor(0x59000000);
        page.addView(shade, new android.widget.FrameLayout.LayoutParams(-1, -1));
        page.addView(box, new android.widget.FrameLayout.LayoutParams(Math.round(580 * u), -2, Gravity.CENTER));
        dlg.setContentView(page);
        dlg.show();
        if (w != null) w.setLayout(-1, -1);
        return dlg;
    }

    private static GradientDrawable btn(float u, boolean focus) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(48 * u);
        g.setColor(focus ? 0xFFF5F5F7 : 0x24FFFFFF);
        return g;
    }

    private static TextView tv(Context c, float px, int color, android.graphics.Typeface f) {
        TextView t = new TextView(c);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (px) * Fonts.k);
        t.setTextColor(color);
        t.setTypeface(f);
        t.setIncludeFontPadding(false);
        return t;
    }
}
