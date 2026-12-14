package com.sidra.tv;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Sidra's own window for typing: a sheet of dark glass with the boxes on top and a keyboard made for the remote under them, so no
 * page ever falls back to the plain Android dialog or keyboard. A keyboard plugged into the TV types here too; Back cancels.
 */
final class TextSheet {
    interface Done { void done(String[] typed); }

    private static final String AR = "ابتثجحخدذرزسشصضطظعغفقكلمنهويةىأإآءئؤ";
    private static final String EN = "abcdefghijklmnopqrstuvwxyz";
    private static final String NUM = "1234567890.-";
    private static final String SIGNS = "1234567890!@#$%&*?-_.+=/:;,'\"()";

    private final Context c;
    private final boolean ar, numbers;
    private final float u;
    private final int max;
    private final StringBuilder[] typed;
    private final String[] labels;
    private final TextView[] boxes;
    private LinearLayout keys;
    private int active, mode;   // 0 Arabic, 1 English, 2 digits
    private boolean exact, capital;   // a password or a network's name: English, both cases and signs, kept as typed
    private boolean fresh = true;   // the first letter replaces a suggested name, like a selected field

    static void ask(Context c, String title, String[] labels, String[] values, boolean numbers, int max, Done done) {
        new TextSheet(c, labels, values, numbers, max).show(title, done);
    }

    /** for a password or a network's name */
    static void exact(Context c, String title, String value, int max, Done done) {
        TextSheet s = new TextSheet(c, new String[] {""}, new String[] {value}, false, max);
        s.exact = true;
        s.mode = 1;
        s.show(title, done);
    }

    private TextSheet(Context c, String[] labels, String[] values, boolean numbers, int max) {
        this.c = c;
        this.labels = labels;
        this.numbers = numbers;
        this.max = max;
        ar = L.ar(c);
        u = c.getResources().getDisplayMetrics().widthPixels / 1920f;
        mode = numbers ? 2 : ar ? 0 : 1;
        typed = new StringBuilder[values.length];
        boxes = new TextView[values.length];
        for (int i = 0; i < values.length; i++) typed[i] = new StringBuilder(values[i]);
    }

    private int px(float v) { return Math.round(v * u); }

    private TextView text(String s, float size, int color, android.graphics.Typeface face) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private void show(String title, Done done) {
        final Dialog d = new Dialog(c, android.R.style.Theme_Translucent_NoTitleBar);
        Window w = d.getWindow();
        if (w != null) { w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0)); w.setDimAmount(0.65f); w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND); }

        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(px(56), px(40), px(56), px(36));
        GradientDrawable bg = Glass.fill(0xF21A1C24, px(48));
        bg.setStroke(Math.max(1, px(2)), 0x40FFFFFF);
        box.setBackground(bg);
        box.addView(text(title, 36, 0xFFFFFFFF, Fonts.bold(c)));

        for (int i = 0; i < boxes.length; i++) {
            final int which = i;
            if (!labels[i].isEmpty()) {
                TextView label = text(labels[i], 24, 0xC7FFFFFF, Fonts.medium(c));
                LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-2, -2);
                ll.topMargin = px(20);
                box.addView(label, ll);
            }
            TextView b = text("", 36, 0xFFFFFFFF, Fonts.bold(c));
            b.setSingleLine(true);
            b.setEllipsize(android.text.TextUtils.TruncateAt.START);
            b.setPadding(px(30), 0, px(30), 0);
            b.setFocusable(boxes.length > 1);
            b.setClickable(boxes.length > 1);
            b.setOnFocusChangeListener((v, f) -> paint());
            b.setOnClickListener(v -> { active = which; fresh = true; paint(); });
            boxes[i] = b;
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(px(900), px(84));
            bl.topMargin = px(labels[i].isEmpty() ? 26 : 10);
            box.addView(b, bl);
        }

        keys = new LinearLayout(c);
        keys.setOrientation(LinearLayout.VERTICAL);
        keys.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams kl = new LinearLayout.LayoutParams(-2, -2);
        kl.topMargin = px(22);
        box.addView(keys, kl);

        LinearLayout bar = new LinearLayout(c);
        bar.setLayoutDirection(L.dir(c));
        key(bar, ar ? "حفظ" : "Save", 300, () -> {
            String[] out = new String[typed.length];
            for (int i = 0; i < typed.length; i++) out[i] = typed[i].toString().trim();
            d.dismiss();
            done.done(out);
        });
        key(bar, ar ? "إلغاء" : "Cancel", 300, d::dismiss);
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-2, -2);
        al.topMargin = px(22);
        box.addView(bar, al);

        d.setOnKeyListener((x, code, e) -> {
            if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (code == KeyEvent.KEYCODE_DEL) { erase(); return true; }
            int ch = e.getUnicodeChar();
            if (ch >= 32) { add((char) ch); return true; }
            return false;
        });
        d.setContentView(box);
        if (w != null) w.setLayout(-2, -2);
        keyboard();
        paint();
        d.show();
    }

    private void keyboard() {
        keys.removeAllViews();
        String letters = mode == 0 ? AR : mode == 1 ? (capital ? EN.toUpperCase(java.util.Locale.ROOT) : EN) : exact ? SIGNS : NUM;
        int across = mode == 2 && !exact ? 6 : 12;
        LinearLayout row = null;
        View first = null;
        for (int i = 0; i < letters.length(); i++) {
            if (i % across == 0) {
                row = new LinearLayout(c);
                row.setLayoutDirection(mode == 0 ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
                keys.addView(row);
            }
            final char ch = letters.charAt(i);
            View k = key(row, String.valueOf(ch), 80, () -> add(ch));
            if (first == null) first = k;
        }
        LinearLayout tools = new LinearLayout(c);
        tools.setLayoutDirection(L.dir(c));
        keys.addView(tools);
        if (exact) {
            key(tools, capital ? "abc" : "ABC", 140, () -> { capital = !capital; mode = 1; keyboard(); });
            key(tools, mode == 2 ? "abc…" : "123 #@", 180, () -> { mode = mode == 2 ? 1 : 2; keyboard(); });
            key(tools, ar ? "مسافة" : "Space", 240, () -> add(' '));
        } else if (!numbers) {
            key(tools, ar ? "مسافة" : "Space", 240, () -> add(' '));
            key(tools, "،", 80, () -> add(mode == 0 ? '،' : ','));
        }
        key(tools, "⌫", 120, this::erase);
        key(tools, ar ? "مسح" : "Clear", 140, () -> { typed[active].setLength(0); paint(); });
        if (!numbers && !exact) {
            key(tools, mode == 0 ? "EN" : "عربي", 140, () -> { mode = mode == 0 ? 1 : 0; keyboard(); });
            key(tools, "123", 120, () -> { mode = mode == 2 ? (ar ? 0 : 1) : 2; keyboard(); });
        }
        if (first != null) first.requestFocus();
    }

    private View key(LinearLayout row, String label, int width, Runnable press) {
        final TextView k = text(label, label.length() > 1 ? 24 : 32, 0xFFFFFFFF, Fonts.medium(c));
        k.setFocusable(true);
        k.setClickable(true);
        k.setBackground(Glass.fill(0x1FFFFFFF, px(18)));
        k.setOnFocusChangeListener((v, f) -> {
            k.setBackground(Glass.fill(f ? 0xFFFFFFFF : 0x1FFFFFFF, px(18)));
            k.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
            k.animate().scaleX(f ? 1.08f : 1f).scaleY(f ? 1.08f : 1f).setDuration(120).start();
        });
        k.setOnClickListener(v -> press.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(width) - px(8), px(68));
        lp.setMargins(px(4), px(4), px(4), px(4));
        row.addView(k, lp);
        return k;
    }

    private void add(char ch) {
        StringBuilder s = typed[active];
        if (fresh) { s.setLength(0); fresh = false; }
        if (s.length() < max) s.append(ch);
        paint();
    }

    private void erase() {
        fresh = false;
        StringBuilder s = typed[active];
        if (s.length() > 0) s.setLength(s.length() - 1);
        paint();
    }

    /** the box being typed into is the brighter one, with a white edge */
    private void paint() {
        for (int i = 0; i < boxes.length; i++) {
            if (boxes[i] == null) continue;
            boxes[i].setText(typed[i].toString());
            GradientDrawable g = Glass.fill(boxes[i].isFocused() ? 0x55FFFFFF : 0x24FFFFFF, px(30));
            if (i == active) g.setStroke(px(3), 0xB3FFFFFF);
            boxes[i].setBackground(g);
        }
    }
}
