package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Settings: the language, and a switch for every part of the home. Plain rows, one focus each. */
public class SettingsActivity extends Activity {
    private float u;
    private LinearLayout list;

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    private int px(float v) { return Math.round(v * u); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        u = getResources().getDisplayMetrics().widthPixels / 1280f;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0F0D09);
        root.setLayoutDirection(L.dir(this));
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(px(240), px(40), px(240), px(40));
        sv.addView(list);
        root.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        render(true);
    }

    private TextView row(String label, String value, final Runnable click) {
        TextView t = new TextView(this);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 17 * u);
        t.setTypeface(Fonts.medium(this));
        t.setTextColor(Glass.TEXT);
        t.setText(label + (value.isEmpty() ? "" : "   ·   " + value));
        t.setPadding(px(20), px(14), px(20), px(14));
        t.setBackground(Glass.fill(0x22FFFFFF, px(14)));
        t.setFocusable(true);
        t.setClickable(true);
        t.setOnFocusChangeListener((v, f) -> {
            GradientDrawable g = Glass.fill(f ? 0x33D9B25F : 0x22FFFFFF, px(14));
            if (f) g.setStroke(px(2), Glass.GOLD);
            v.setBackground(g);
        });
        t.setOnClickListener(v -> click.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = px(8);
        list.addView(t, lp);
        return t;
    }

    private void render(boolean focusFirst) {
        final boolean ar = L.ar(this);
        list.removeAllViews();
        TextView head = new TextView(this);
        head.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 28 * u);
        head.setTypeface(Fonts.bold(this));
        head.setTextColor(Glass.GOLD);
        head.setText(ar ? "إعدادات سِدرة" : "Sidra settings");
        head.setPadding(0, 0, 0, px(14));
        list.addView(head);

        TextView first = row(ar ? "اللغة" : "Language", ar ? "العربية" : "English", () -> {
            L.setLang(this, L.ar(this) ? "en" : "ar");
            Prefs.bump(this);
            recreate();
        });
        row(ar ? "معاينة شاشة التوقف" : "Preview the screensaver", "", () -> startActivity(new android.content.Intent(this, SaverPreview.class)));
        for (final Object[] p : Prefs.PARTS) {
            final String key = (String) p[0];
            boolean on = Prefs.on(this, key);
            row((String) p[ar ? 1 : 2], on ? (ar ? "ظاهر" : "Shown") : (ar ? "مخفي" : "Hidden"), () -> {
                Prefs.set(this, key, !Prefs.on(this, key));
                Prefs.bump(this);
                View f = getCurrentFocus();
                int at = f == null ? 0 : list.indexOfChild(f);
                render(false);
                if (at > 0 && at < list.getChildCount()) list.getChildAt(at).requestFocus();
            });
        }
        if (focusFirst) first.requestFocus();
    }
}
