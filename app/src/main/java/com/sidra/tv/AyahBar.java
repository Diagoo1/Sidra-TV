package com.sidra.tv;

import android.app.Activity;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * What can be done with the chosen ayah: hear it, repeat it, its tafsir, the meanings of its words, and the bookmark.
 * It stands upright beside the book, where the recitation's bar stands, so it never covers a line of the page. The
 * activity moves the focus along it, so it can never slip off an end.
 */
final class AyahBar {
    final GlassCard view;
    private final Activity activity;
    private final float u;
    private final TextView surah, ayah;
    private final LinearLayout column;
    private int at;

    AyahBar(Activity a, GlassCard glass, float u) {
        activity = a;
        view = glass;
        this.u = u;
        view.setOrientation(LinearLayout.VERTICAL);
        view.setLayoutDirection(L.dir(a));
        view.setGravity(Gravity.CENTER_HORIZONTAL);
        view.setPadding(px(9), px(20), px(9), px(14));
        surah = text(Fonts.bold(a), 21, 0xFFFFFFFF);
        ayah = text(Fonts.medium(a), 19, 0xD9FFFFFF);
        view.addView(surah, new LinearLayout.LayoutParams(-1, -2));
        view.addView(ayah, new LinearLayout.LayoutParams(-1, -2));
        View rule = new View(a);
        rule.setBackgroundColor(0x33FFFFFF);
        LinearLayout.LayoutParams r = new LinearLayout.LayoutParams(px(70), Math.max(1, px(1.5f)));
        r.setMargins(0, px(10), 0, px(10));
        view.addView(rule, r);
        column = new LinearLayout(a);
        column.setOrientation(LinearLayout.VERTICAL);
        view.addView(column, new LinearLayout.LayoutParams(-1, -2));
        view.setVisibility(View.GONE);
    }

    private int px(float v) { return Math.round(v * u); }

    private TextView text(android.graphics.Typeface face, float size, int colour) {
        TextView t = new TextView(activity);
        t.setTypeface(face);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        t.setTextColor(colour);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    void add(int picture, String label, Runnable does) {
        final LinearLayout b = new LinearLayout(activity);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setFocusable(true);
        b.setClickable(true);
        final ImageView icon = new ImageView(activity);
        icon.setImageResource(picture);
        icon.setColorFilter(0xFFFFFFFF);
        b.addView(icon, new LinearLayout.LayoutParams(px(36), px(36)));
        final TextView name = text(Fonts.bold(activity), 18, 0xFFFFFFFF);
        name.setText(label);
        name.setSingleLine(true);
        LinearLayout.LayoutParams n = new LinearLayout.LayoutParams(-1, -2);
        n.topMargin = px(3);
        b.addView(name, n);
        b.setOnFocusChangeListener((v, focus) -> {
            v.setBackground(focus ? SettingsLook.pill(true, px(38)) : null);
            icon.setColorFilter(focus ? SettingsLook.INK : 0xFFFFFFFF);
            name.setTextColor(focus ? SettingsLook.INK : 0xFFFFFFFF);
        });
        b.setOnClickListener(v -> does.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, px(94));
        p.topMargin = px(2);
        column.addView(b, p);
    }

    boolean shown() { return view.getVisibility() == View.VISIBLE; }

    /** comes up with the first choice, listening, under the thumb */
    void show(String name, String number) {
        surah.setText(name);
        ayah.setText(number);
        view.setVisibility(View.VISIBLE);
        view.setAlpha(0f);
        view.animate().alpha(1f).setDuration(180).start();
        at = 0;
        column.getChildAt(0).requestFocus();
    }

    void move(int by) {
        at = Math.max(0, Math.min(column.getChildCount() - 1, at + by));
        column.getChildAt(at).requestFocus();
    }

    void hide() {
        view.animate().cancel();
        view.setVisibility(View.GONE);
    }
}
