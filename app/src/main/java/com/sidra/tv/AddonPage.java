package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** What the add-ons' pages share: the settings' blurred photo behind, a title, and the same glass buttons. Back returns. */
public abstract class AddonPage extends Activity {
    boolean ar;
    float u;
    LinearLayout column;

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ar = L.ar(this);
        u = getResources().getDisplayMetrics().widthPixels / 1920f;
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(L.dir(this));
        SettingsLook.background(this, root);
        column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        column.setClipChildren(false);
        column.setClipToPadding(false);
        column.setPadding(0, 0, 0, px(56));
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
    }

    int px(float v) { return Math.round(v * u); }

    String t(String arabic, String english) { return ar ? arabic : english; }

    TextView text(String s, float size, int colour, Typeface face) {
        TextView v = new TextView(this);
        v.setText(L.digits(this, s));
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        v.setTextColor(colour);
        v.setTypeface(face);
        v.setIncludeFontPadding(false);
        v.setGravity(Gravity.CENTER);
        return v;
    }

    void add(View v, int width, int height, int top) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(width, height);
        l.topMargin = px(top);
        column.addView(v, l);
    }

    /** a share of the height left over, so a short page stands in the screen and not against its top */
    void space(float weight) { column.addView(new View(this), new LinearLayout.LayoutParams(1, 0, weight)); }

    void title(String name, String under) {
        add(text(name, 52, 0xFFFFFFFF, Fonts.bold(this)), -2, -2, 46);
        if (under != null) add(text(under, 24, 0xC8FFFFFF, Fonts.medium(this)), -2, -2, 12);
    }

    /** a scrolling part of the page, kept inside its own box: the column lets the focused card grow past its edges */
    View boxed(View scroll) {
        FrameLayout box = new FrameLayout(this);
        box.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        return box;
    }

    LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setLayoutDirection(L.dir(this));
        r.setGravity(Gravity.CENTER);
        r.setClipChildren(false);
        r.setClipToPadding(false);
        return r;
    }

    /** a pill: glass, white when it has the focus; 'chosen' keeps it a little lit */
    TextView button(String label, boolean chosen, Runnable does) {
        final TextView b = text(label, 26, 0xFFFFFFFF, Fonts.bold(this));
        b.setPadding(px(34), 0, px(34), px(4));
        b.setFocusable(true);
        b.setClickable(true);
        paint(b, false, chosen);
        b.setTag(chosen);
        b.setOnFocusChangeListener((v, f) -> paint(b, f, Boolean.TRUE.equals(b.getTag())));
        b.setOnClickListener(v -> does.run());
        return b;
    }

    void paint(TextView b, boolean focus, boolean chosen) {
        android.graphics.drawable.GradientDrawable g = SettingsLook.pill(focus, px(40));
        if (!focus && chosen) g.setColor(0x59FFFFFF);
        b.setBackground(g);
        b.setTextColor(focus ? SettingsLook.INK : 0xFFFFFFFF);
    }
}
