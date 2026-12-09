package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Settings, in the look of the Riwaq settings: a title, then big cards (icon, name, what it is now); the one with the focus turns light.
 * A card opens its page (rows for the cards of the home, the language...) or does its job (preview, the system's settings). Back returns.
 */
public class SettingsActivity extends Activity {
    private static final String HOME = "home", CARDS = "cards", ABOUT = "about", PLACE = "place", HIDDEN = "hidden";

    private float u;
    private boolean ar;
    private String page = HOME;
    private FrameLayout root;
    private ScrollView scroll;
    private LinearLayout list;
    private TextView hint;

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    private int px(float v) { return Math.round(v * u); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        u = getResources().getDisplayMetrics().widthPixels / 1280f;
        ar = L.ar(this);
        root = new FrameLayout(this);
        root.setLayoutDirection(L.dir(this));
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {0xFF14161A, 0xFF08090B, 0xFF0F1114}));
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(px(100), px(46), px(100), px(60));
        scroll.addView(list);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        hint = new TextView(this);
        hint.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 12 * u);
        hint.setTypeface(Fonts.regular(this));
        hint.setTextColor(0x99F5F1E8);
        hint.setGravity(Gravity.CENTER);
        hint.setBackgroundColor(0xF00B0C0E);
        hint.setPadding(0, px(10), 0, px(10));
        hint.setText(ar ? "الأسهم بين الأقسام  ▪  اختيار لفتح القسم  ▪  رجوع للخروج" : "Arrows to move  ▪  Select to open  ▪  Back to leave");
        root.addView(hint, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        setContentView(root);
        render(null);
    }

    // ---------- pieces ----------

    private TextView t(float size, int color, android.graphics.Typeface face) {
        TextView v = new TextView(this);
        v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size * u);
        v.setTextColor(color);
        v.setTypeface(face);
        v.setIncludeFontPadding(false);
        v.setLayoutDirection(L.dir(this));
        return v;
    }

    private void title(String sub) {
        LinearLayout h = new LinearLayout(this);
        h.setLayoutDirection(L.dir(this));
        h.setGravity(Gravity.BOTTOM);
        TextView name = t(48, 0xFFFFFFFF, Fonts.bold(this));
        name.setText(ar ? "سِدرة" : "Sidra");
        TextView s = t(18, 0xB3F5F1E8, Fonts.regular(this));
        s.setText(sub);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-2, -2);
        sl.setMarginStart(px(16));
        sl.bottomMargin = px(8);
        h.addView(name);
        h.addView(s, sl);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
        hl.bottomMargin = px(22);
        list.addView(h, hl);
    }

    /** a big card: icon, name, what it is now; light when focused */
    private LinearLayout card(int iconRes, String name, String now, final Runnable click) {
        final LinearLayout c = new LinearLayout(this);
        c.setLayoutDirection(L.dir(this));
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(px(26), px(18), px(26), px(18));
        c.setFocusable(true);
        c.setClickable(true);
        c.setBackground(look(false));
        final ImageView ic = new ImageView(this);
        ic.setImageResource(iconRes);
        ic.setColorFilter(0xFFFFFFFF);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(px(34), px(34));
        il.setMarginEnd(px(20));
        c.addView(ic, il);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        final TextView n = t(24, 0xFFFFFFFF, Fonts.medium(this));
        n.setText(name);
        final TextView v = t(14, 0xB3F5F1E8, Fonts.regular(this));
        v.setText(now);
        v.setPadding(0, px(6), 0, 0);
        col.addView(n);
        if (!now.isEmpty()) col.addView(v);
        c.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        c.setOnFocusChangeListener((x, f) -> {
            c.setBackground(look(f));
            ic.setColorFilter(f ? 0xFF15171A : 0xFFFFFFFF);
            n.setTextColor(f ? 0xFF15171A : 0xFFFFFFFF);
            v.setTextColor(f ? 0xFF55585E : 0xB3F5F1E8);
            if (f) scroll.requestChildRectangleOnScreen(list, new android.graphics.Rect(0, c.getTop() - px(40), 1, c.getBottom() + px(60)), false);
        });
        c.setOnClickListener(x -> click.run());
        return c;
    }

    private GradientDrawable look(boolean focus) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(18));
        g.setColor(focus ? 0xFFF2F2F2 : 0x0FFFFFFF);
        g.setStroke(Math.max(1, px(1)), focus ? 0xFFFFFFFF : 0x33FFFFFF);
        return g;
    }

    private void add(View v, int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = px(bottom);
        list.addView(v, lp);
    }

    /** two cards side by side */
    private void pair(View a, View b) {
        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(L.dir(this));
        LinearLayout.LayoutParams la = new LinearLayout.LayoutParams(0, -2, 1f), lb = new LinearLayout.LayoutParams(0, -2, 1f);
        lb.setMarginStart(px(20));
        row.addView(a, la);
        row.addView(b, lb);
        add(row, 20);
    }

    // ---------- pages ----------

    private void render(String focusKey) {
        list.removeAllViews();
        View first = null;
        if (page.equals(HOME)) {
            title(ar ? "الإعدادات" : "Settings");
            first = card(R.drawable.ic_pin, ar ? "الموقع والصلاة" : "Location and prayer", ar ? "مكة المكرمة · أم القرى" : "Makkah · Umm al-Qura", () -> go(PLACE));
            add(first, 20);
            int shown = 0;
            for (Object[] p : Prefs.PARTS) if (Prefs.on(this, (String) p[0])) shown++;
            pair(card(R.drawable.ic_globe, ar ? "اللغة" : "Language", ar ? "العربية" : "English", () -> {
                L.setLang(this, L.ar(this) ? "en" : "ar");
                Prefs.bump(this);
                recreate();
            }), card(R.drawable.ic_shapes, ar ? "البطاقات" : "Cards", L.digits(this, shown + (ar ? " من " : " of ") + Prefs.PARTS.length + (ar ? " ظاهرة" : " shown")), () -> go(CARDS)));
            pair(card(R.drawable.ic_moon, ar ? "شاشة التوقف" : "Screensaver", ar ? "معاينة الآن" : "Preview now", () -> startActivity(new Intent(this, SaverPreview.class))),
                card(R.drawable.ic_gear, ar ? "النظام" : "System", ar ? "إعدادات التلفزيون" : "TV settings", () -> {
                    try { startActivity(new Intent(Settings.ACTION_SETTINGS)); } catch (RuntimeException ignored) { }
                }));
 add(card(R.drawable.ic_shapes, ar ? "التطبيقات المخفية" : "Hidden apps", L.digits(this, Prefs.hidden(this).size() + (ar ? " تطبيق" : " apps")), () -> go(HIDDEN)), 20);
            add(card(R.drawable.ic_info, ar ? "عن سِدرة" : "About Sidra", ar ? "الإصدار " + BuildConfig.VERSION_NAME : "Version " + BuildConfig.VERSION_NAME, () -> go(ABOUT)), 20);
        } else if (page.equals(CARDS)) {
            title(ar ? "البطاقات" : "Cards");
            for (final Object[] p : Prefs.PARTS) {
                final String key = (String) p[0];
                boolean on = Prefs.on(this, key);
                View c = card(on ? R.drawable.ic_clock : R.drawable.ic_info, (String) p[ar ? 1 : 2], on ? (ar ? "ظاهر" : "Shown") : (ar ? "مخفي" : "Hidden"), () -> {
                    Prefs.set(this, key, !Prefs.on(this, key));
                    Prefs.bump(this);
                    render(key);
                });
                c.setTag(key);
                add(c, 14);
                if (first == null || key.equals(focusKey)) first = key.equals(focusKey) || first == null ? c : first;
            }
        } else if (page.equals(HIDDEN)) {
            title(ar ? "التطبيقات المخفية" : "Hidden apps");
            java.util.Set<String> hid = Prefs.hidden(this);
            if (hid.isEmpty()) { first = card(R.drawable.ic_info, ar ? "لا يوجد تطبيقات مخفية" : "No hidden apps", ar ? "اضغط مطولاً على تطبيق في الهوم لإخفائه" : "Long-press an app on the home to hide it", () -> { }); add(first, 14); }
            for (final String pkg : new java.util.ArrayList<>(hid)) {
                String label = pkg;
                try { label = String.valueOf(getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0))); } catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
                View c = card(R.drawable.ic_shapes, label, ar ? "اضغط لإظهاره" : "Select to show", () -> {
                    java.util.Set<String> h = Prefs.hidden(this);
                    h.remove(pkg);
                    Prefs.setHidden(this, h);
                    Prefs.bump(this);
                    render(null);
                });
                add(c, 14);
                if (first == null) first = c;
            }
        } else if (page.equals(PLACE)) {
            title(ar ? "الموقع والصلاة" : "Location and prayer");
            first = card(R.drawable.ic_pin, ar ? "المدينة" : "City", ar ? "مكة المكرمة" : "Makkah", () -> { });
            add(first, 14);
            add(card(R.drawable.ic_bell, ar ? "طريقة الحساب" : "Method", ar ? "أم القرى" : "Umm al-Qura", () -> { }), 14);
        } else {
            title(ar ? "عن سِدرة" : "About Sidra");
            first = card(R.drawable.ic_info, "Sidra", (ar ? "الإصدار " : "Version ") + BuildConfig.VERSION_NAME, () -> { });
            add(first, 14);
            add(card(R.drawable.ic_book, ar ? "الخطوط والنصوص" : "Fonts and texts", "Cairo · KFGQPC Uthmanic Hafs", () -> { }), 14);
            add(card(R.drawable.ic_shapes, ar ? "الإلهام" : "Inspired by", "APL Launcher (MIT) · Knikt", () -> { }), 14);
        }
        if (first != null) first.requestFocus();
    }

    private void go(String p) { page = p; render(null); }

    @Override
    public void onBackPressed() {
        if (!page.equals(HOME)) { page = page.equals(PLACE) || page.equals(ABOUT) ? HOME : HOME; render(null); }
        else finish();
    }
}
