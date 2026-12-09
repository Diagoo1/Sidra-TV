package com.sidra.tv;

import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The control centre: one small glass pill with the settings icon; pressed, it opens into a strip of icons beside it
 * (Sidra settings, network, the system's settings). The icon with the focus shows its name. Back closes it.
 */
final class ControlStrip extends GlassCard {
    private final float u;
    private final LinearLayout[] items = new LinearLayout[3];
    private boolean open;

    ControlStrip(Context c, Backdrop backdrop, float unit) {
        super(c, Math.round(14 * unit));
        u = unit;
        source = backdrop;
        setOrientation(HORIZONTAL);
        setLayoutDirection(L.dir(c));
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(px(4), px(3), px(4), px(3));
        final boolean ar = L.ar(c);
        items[0] = item(R.drawable.ic_tune, ar ? "إعدادات سِدرة" : "Sidra settings", () -> startSettings());
        items[1] = item(R.drawable.ic_wifi, ar ? "الشبكة" : "Network", () -> launch(new Intent(Settings.ACTION_WIFI_SETTINGS)));
        items[2] = item(R.drawable.ic_gear, ar ? "إعدادات النظام" : "System settings", () -> launch(new Intent(Settings.ACTION_SETTINGS)));
        for (LinearLayout i : items) addView(i);
        showOpen(false);
    }

    private int px(float v) { return Math.round(v * u); }

    private void startSettings() { getContext().startActivity(new Intent(getContext(), SettingsActivity.class)); }

    private void launch(Intent i) {
        try { getContext().startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { }
    }

    private LinearLayout item(int iconRes, String name, final Runnable action) {
        final LinearLayout cell = new LinearLayout(getContext());
        cell.setLayoutDirection(L.dir(getContext()));
        cell.setGravity(Gravity.CENTER);
        cell.setPadding(px(9), px(5), px(9), px(5));
        cell.setFocusable(true);
        cell.setClickable(true);
        final ImageView ic = new ImageView(getContext());
        ic.setImageResource(iconRes);
        ic.setColorFilter(Glass.TEXT);
        cell.addView(ic, new LinearLayout.LayoutParams(px(20), px(20)));
        final TextView label = new TextView(getContext());
        label.setText(name);
        label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 14 * u);
        label.setTypeface(Fonts.medium(getContext()));
        label.setTextColor(0xFF1B1710);
        label.setIncludeFontPadding(false);
        label.setVisibility(View.GONE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMarginStart(px(7));
        cell.addView(label, lp);
        cell.setOnFocusChangeListener((v, f) -> {
            cell.setBackground(f ? Glass.fill(0xFFFFFFFF, px(11)) : null);
            ic.setColorFilter(f ? 0xFF1B1710 : Glass.TEXT);
            label.setVisibility(f && open ? View.VISIBLE : View.GONE);
        });
        cell.setOnClickListener(v -> { if (!open) { showOpen(true); cell.requestFocus(); } else action.run(); });
        return cell;
    }

    private void showOpen(boolean on) {
        open = on;
        for (int i = 1; i < items.length; i++) items[i].setVisibility(on ? View.VISIBLE : View.GONE);
        View label = ((LinearLayout) items[0]).getChildAt(1);
        label.setVisibility(on && items[0].isFocused() ? View.VISIBLE : View.GONE);
        requestLayout();
    }

    void collapse() {
        if (open) { showOpen(false); items[0].requestFocus(); }
    }
}
