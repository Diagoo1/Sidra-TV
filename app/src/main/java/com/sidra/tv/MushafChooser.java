package com.sidra.tv;

import android.app.Activity;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStream;

/**
 * The first thing the Mushaf asks: which look. Two cards, each with a real picture of the same page and what it costs in
 * room.
 */
final class MushafChooser extends FrameLayout {
    interface Done {
        /** a look has been chosen: open the Mushaf */
        void open();
        /** Back on the cards, with nothing chosen */
        void leave();
    }

    private final Activity activity;
    private final Done done;
    private final float u;
    private final boolean ar;
    private final LinearLayout page;

    MushafChooser(Activity a, float u, Done done) {
        super(a);
        activity = a;
        this.u = u;
        this.done = done;
        ar = L.ar(a);
        setClickable(true);
        SettingsLook.background(a, this);
        page = new LinearLayout(a);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER);
        page.setLayoutDirection(L.dir(a));
        addView(page, new LayoutParams(-1, -1));
        cards();
    }

    /** finished or left: nothing more happens */
    private boolean over;

    private int px(float v) { return Math.round(v * u); }

    private TextView text(Typeface face, float size, int colour, String s) {
        TextView t = new TextView(activity);
        t.setTypeface(face);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        t.setTextColor(colour);
        t.setGravity(Gravity.CENTER);
        t.setText(L.digits(activity, s));
        return t;
    }

    private LinearLayout.LayoutParams line(int width, int top) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(width, -2);
        l.topMargin = px(top);
        return l;
    }

    // ---------- the two cards ----------

    private void cards() {
        setKeepScreenOn(false);
        page.removeAllViews();
        page.addView(text(Fonts.bold(activity), 48, 0xFFFFFFFF, ar ? "اختر شكل المصحف" : "Choose how the Mushaf looks"), line(-2, 0));
        page.addView(text(Fonts.medium(activity), 24, 0xC8FFFFFF, ar ? "يمكنك تغييره في أي وقت من قائمة المصحف" : "You can change it any time from the Mushaf's menu"), line(-2, 4));
        LinearLayout row = new LinearLayout(activity);
        row.setLayoutDirection(L.dir(activity));
        row.setClipChildren(false);
        page.setClipChildren(false);
        final View best = card("mushaf_look_print.webp",
                ar ? "الاحترافي" : "Professional",
                ar ? "مُوصى به" : "Recommended",
                ar ? "خط مجمع الملك فهد، وإطار وزخارف السور" : "The King Fahd Complex's lettering in a decorated border",
                ar ? "جاهز فوراً · بدون تنزيل" : "Ready at once · nothing to download",
                () -> {
                    Prefs.put(activity, "mushaf_style", "fine");
                    finish();
                });
        View plain = card("mushaf_look_plain.webp",
                ar ? "العادي" : "Simple",
                null,
                ar ? "خط أخف، بنفس الإطار والزخارف" : "A lighter lettering in the same border",
                ar ? "بدون تنزيل · لا يأخذ مساحة إضافية" : "Nothing to download · no extra room",
                () -> {
                    Prefs.put(activity, "mushaf_style", "plain");
                    finish();
                });
        for (View v : new View[] {best, plain}) {
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(px(600), px(800));
            at.setMarginStart(px(18));
            at.setMarginEnd(px(18));
            row.addView(v, at);
        }
        page.addView(row, line(-2, 36));
        String worn = Prefs.get(activity, "mushaf_style", "");
        View wanted = "plain".equals(worn) ? plain : best;
        wanted.post(wanted::requestFocus);
    }

    private View card(String picture, String name, String badge, String about, String room, Runnable pick) {
        final GlassCard card = new GlassCard(activity, px(40));
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setLayoutDirection(L.dir(activity));
        card.setPadding(px(36), px(28), px(36), px(24));
        card.setFocusable(true);
        card.setClickable(true);

        ImageView look = new ImageView(activity);
        look.setScaleType(ImageView.ScaleType.FIT_CENTER);
        try (InputStream in = activity.getAssets().open(picture)) {
            look.setImageBitmap(BitmapFactory.decodeStream(in));
        } catch (IOException ignored) { }
        card.addView(look, new LinearLayout.LayoutParams(-1, px(500)));

        LinearLayout title = new LinearLayout(activity);
        title.setGravity(Gravity.CENTER);
        title.setLayoutDirection(L.dir(activity));
        final TextView who = text(Fonts.bold(activity), 38, 0xFFFFFFFF, name);
        title.addView(who);
        final TextView tag = badge == null ? null : text(Fonts.bold(activity), 20, SettingsLook.INK, badge);
        if (tag != null) {
            tag.setPadding(px(18), px(2), px(18), px(4));
            LinearLayout.LayoutParams t = new LinearLayout.LayoutParams(-2, -2);
            t.setMarginStart(px(16));
            title.addView(tag, t);
        }
        card.addView(title, line(-1, 14));
        final TextView what = text(Fonts.medium(activity), 23, 0xD9FFFFFF, about);
        what.setMaxLines(2);
        card.addView(what, line(-1, 6));
        final TextView cost = text(Fonts.bold(activity), 22, 0xFFFFFFFF, room);
        cost.setMaxLines(2);
        card.addView(cost, line(-1, 10));

        View.OnFocusChangeListener paint = (v, focus) -> {
            SettingsLook.card(card, focus);
            who.setTextColor(focus ? SettingsLook.INK : 0xFFFFFFFF);
            what.setTextColor(focus ? SettingsLook.INK_SUB : 0xD9FFFFFF);
            cost.setTextColor(focus ? SettingsLook.INK : 0xFFFFFFFF);
            if (tag != null) {
                tag.setBackground(pill(focus ? SettingsLook.INK : 0xFFFFFFFF));
                tag.setTextColor(focus ? 0xFFFFFFFF : SettingsLook.INK);
            }
        };
        card.setOnFocusChangeListener(paint);
        paint.onFocusChange(card, false);
        card.setOnClickListener(v -> pick.run());
        return card;
    }

    private android.graphics.drawable.GradientDrawable pill(int colour) {
        android.graphics.drawable.GradientDrawable g = SettingsLook.pill(false, px(40));
        g.setColor(colour);
        return g;
    }

    private void finish() {
        if (over) return;
        over = true;
        done.open();
    }

    void back() {
        if (!over) {
            over = true;
            done.leave();
        }
    }
}
