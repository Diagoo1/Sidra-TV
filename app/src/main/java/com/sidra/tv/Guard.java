package com.sidra.tv;

import android.app.Dialog;
import android.content.Context;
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
 * before opening, and the settings, which ask for it too. The PIN is kept as a salted hash. It guards what is opened from this launcher only.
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

    static boolean isLocked(Context c, String pkg) { return hasPin(c) && locked(c).contains(pkg); }

    static void setLocked(Context c, String pkg, boolean on) {
        Set<String> s = locked(c);
        if (on) s.add(pkg); else s.remove(pkg);
        sp(c).edit().putString("apps", android.text.TextUtils.join(",", s)).apply();
    }

    /** runs ok at once when there is no PIN, else after the right one is typed */
    static void ask(final Context c, final Runnable ok) {
        if (!hasPin(c)) { ok.run(); return; }
        final boolean ar = L.ar(c);
        long until = sp(c).getLong("until", 0);
        if (System.currentTimeMillis() < until) {
            android.widget.Toast.makeText(c, ar ? "محاولات كثيرة. انتظر قليلاً" : "Too many tries. Wait a moment", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        pad(c, ar ? "أدخل الرمز" : "Enter the PIN", null, null, ok);
    }

    /** asks for a new PIN twice; calls back with it, or does nothing if it was cancelled */
    static void create(final Context c, final Result res) {
        final boolean ar = L.ar(c);
        pad(c, ar ? "اختر رمزاً من ٤ أرقام" : "Choose a 4-digit PIN", null, first -> pad(c, ar ? "أعد إدخال الرمز" : "Enter it again", first, res, null), null);
    }

    private static int fails = 0;

    /**
     * the keypad. With confirm = null and verify = ok it checks the PIN against the stored one; with a confirm string it asks for the same
     * PIN again; with neither it hands the typed digits to res.
     */
    private static void pad(final Context c, String title, final String confirm, final Result res, final Runnable verifyOk) {
        final boolean ar = L.ar(c);
        final float u = c.getResources().getDisplayMetrics().widthPixels / 1920f;
        final Dialog dlg = new Dialog(c, android.R.style.Theme_Translucent_NoTitleBar);
        Window w = dlg.getWindow();
        if (w != null) { w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0)); w.setDimAmount(0.6f); w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND); }
        final StringBuilder typed = new StringBuilder();

        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        box.setPadding(Math.round(60 * u), Math.round(44 * u), Math.round(60 * u), Math.round(44 * u));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF51A1C24);
        bg.setCornerRadius(48 * u);
        bg.setStroke(Math.max(1, Math.round(2 * u)), 0x66D9B25F);
        box.setBackground(bg);

        final TextView head = tv(c, 36 * u, Glass.TEXT, Fonts.bold(c));
        head.setText(title);
        box.addView(head);
        final TextView dots = tv(c, 64 * u, Glass.GOLD, Fonts.medium(c));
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
        dlg.setContentView(box);
        dlg.show();
        if (w != null) { w.setLayout(Math.round(580 * u), WindowManager.LayoutParams.WRAP_CONTENT); w.setGravity(Gravity.CENTER); }
    }

    private static GradientDrawable btn(float u, boolean focus) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(48 * u);
        g.setColor(focus ? 0xFFF5F5F7 : 0x24FFFFFF);
        return g;
    }

    private static TextView tv(Context c, float px, int color, android.graphics.Typeface f) {
        TextView t = new TextView(c);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px);
        t.setTextColor(color);
        t.setTypeface(f);
        t.setIncludeFontPadding(false);
        return t;
    }
}
