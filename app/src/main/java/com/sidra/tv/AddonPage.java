package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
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

    /** a picture with its sign, the name and one line under it: the same glass card as the add-ons' page */
    View card(String picture, int sign, String name, String about, Runnable does) {
        final GlassCard card = new GlassCard(this, px(30));
        card.setOrientation(LinearLayout.VERTICAL);
        card.setLayoutDirection(L.dir(this));
        card.setFocusable(true);
        card.setClickable(true);
        card.setPadding(px(12), px(12), px(12), px(18));
        card.photo = false;
        card.solid = true;
        card.tintColor = 0x21FFFFFF;

        FrameLayout box = new FrameLayout(this);
        box.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(20)); }
        });
        box.setClipToOutline(true);
        card.addView(box, new LinearLayout.LayoutParams(px(430), px(226)));
        ImageView photo = new ImageView(this);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        box.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        load(photo, picture + ".jpg");
        View shade = new View(this);
        shade.setBackgroundColor(0x33000000);
        box.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout round = new FrameLayout(this);
        round.setBackground(Glass.fill(0x59FFFFFF, px(48)));
        ImageView icon = new ImageView(this);
        if (sign != 0) icon.setImageResource(sign);
        icon.setColorFilter(0xFFFFFFFF);
        round.addView(icon, new FrameLayout.LayoutParams(px(48), px(48), Gravity.CENTER));
        if (sign != 0) box.addView(round, new FrameLayout.LayoutParams(px(96), px(96), Gravity.CENTER));

        final TextView head = text(name, 28, 0xFFFFFFFF, Fonts.bold(this));
        head.setGravity(Gravity.START);
        head.setSingleLine(true);
        head.setPadding(px(10), px(14), px(10), 0);
        card.addView(head, new LinearLayout.LayoutParams(px(430), -2));
        final TextView info = text(about, 20, 0x9EFFFFFF, Fonts.regular(this));
        info.setGravity(Gravity.START);
        info.setSingleLine(true);
        info.setPadding(px(10), px(8), px(10), 0);
        card.addView(info, new LinearLayout.LayoutParams(px(430), -2));

        card.setOnFocusChangeListener((v, f) -> {
            card.tintColor = f ? 0xFAEEF3FC : 0x21FFFFFF;
            card.invalidate();
            card.lift(f);
            head.setTextColor(f ? 0xFF14213D : 0xFFFFFFFF);
            info.setTextColor(f ? 0xFF3F4D6B : 0x9EFFFFFF);
            card.animate().scaleX(f ? 1.06f : 1f).scaleY(f ? 1.06f : 1f).setDuration(250).start();
        });
        card.setOnClickListener(v -> does.run());
        return card;
    }

    private static final java.util.Map<String, android.graphics.Bitmap> pictures = new java.util.concurrent.ConcurrentHashMap<>();

    /** one of the app's own pictures, decoded small and off the main thread */
    private void load(ImageView into, String path) {
        android.graphics.Bitmap kept = pictures.get(path);
        if (kept != null) { into.setImageBitmap(kept); return; }
        final android.content.res.AssetManager assets = getApplicationContext().getAssets();
        new Thread(() -> {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = android.graphics.Bitmap.Config.RGB_565;
            try {
                o.inJustDecodeBounds = true;
                try (InputStream in = assets.open(path)) { BitmapFactory.decodeStream(in, null, o); }
                o.inSampleSize = Math.max(1, o.outWidth / 640);
                o.inJustDecodeBounds = false;
                try (InputStream in = assets.open(path)) {
                    final android.graphics.Bitmap b = BitmapFactory.decodeStream(in, null, o);
                    if (b == null) return;
                    pictures.put(path, b);
                    into.post(() -> into.setImageBitmap(b));
                }
            } catch (IOException ignored) { }
        }).start();
    }

    /** cards three to a line */
    void grid(List<View> cards) {
        LinearLayout line = null;
        for (int i = 0; i < cards.size(); i++) {
            if (i % 3 == 0) {
                line = row();
                add(line, -1, -2, 34);
            }
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
            l.setMargins(px(18), 0, px(18), 0);
            line.addView(cards.get(i), l);
        }
    }
}
