package com.sidra.tv;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The maker's card: a blurred photo behind a glass card with a gold frame, the maker's photo, the line «made with ♥ by», his name, and links. */
public class DevActivity extends Activity {
    static final String MAIL = "tarek.sadek44@gmail.com";
    static final String SITE = "https://diagoo1.github.io/Sidra/";
    static final String RELEASES = "https://github.com/Diagoo1/Sidra/releases";

    private static final int GOLD = 0xFFD9B25F, GOLD2 = 0xFFF0D79A;

    private final Handler h = new Handler(Looper.getMainLooper());
    private ImageView heart;
    private TextView status;
    private boolean ar, running, busy;
    private float u;
    private final Runnable beat = new Runnable() {
        @Override public void run() {
            if (!running) return;
            AnimatorSet s = new AnimatorSet();   // lub-dub, a rest, again
            s.playSequentially(pulse(), pulse());
            s.start();
            h.postDelayed(this, 1500);
        }
    };

    private ObjectAnimator pulse() {
        android.animation.PropertyValuesHolder x = android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.3f, 1f);
        android.animation.PropertyValuesHolder y = android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.3f, 1f);
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(heart, x, y);
        a.setDuration(240);
        return a;
    }

    private int px(float v) { return Math.round(v * u); }

    @Override
    protected void attachBaseContext(android.content.Context base) { super.attachBaseContext(L.wrap(base)); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ar = L.ar(this);
        u = getResources().getDisplayMetrics().widthPixels / 1920f;
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

        // the photo, blurred by shrinking it hard and stretching it back, under a deep tint
        ImageView bg = new ImageView(this);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = 16;
        Bitmap small = BitmapFactory.decodeResource(getResources(), R.drawable.dev_photo, o);
        if (small != null) bg.setImageBitmap(small);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));
        View tint = new View(this);
        GradientDrawable tg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0xB3070B1C, 0xE6050612});
        tint.setBackground(tg);
        root.addView(tint, new FrameLayout.LayoutParams(-1, -1));

        // gold frame: a gold gradient outline with the dark glass inside it
        GradientDrawable outer = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {GOLD2, 0xFF8A6A2B, GOLD, 0xFF6B4F1D});
        outer.setCornerRadius(px(60));
        GradientDrawable inner = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0xF01C2236, 0xF70B0F1D});
        inner.setCornerRadius(px(57));
        LayerDrawable frame = new LayerDrawable(new android.graphics.drawable.Drawable[] {outer, inner});
        frame.setLayerInset(1, px(3), px(3), px(3), px(3));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(px(70), px(34), px(70), px(40));
        card.setBackground(frame);
        card.setElevation(px(24));
        card.setClipChildren(false);
        card.setClipToPadding(false);

        // the badge
        TextView badge = tv(24, GOLD2, Fonts.bold(this));
        badge.setText(ar ? "‹/›  مطوّر التطبيق" : "‹/›  APP DEVELOPER");
        badge.setLetterSpacing(ar ? 0f : 0.14f);
        badge.setPadding(px(26), px(8), px(26), px(8));
        GradientDrawable bgd = new GradientDrawable();
        bgd.setCornerRadius(px(40));
        bgd.setColor(0x22D9B25F);
        bgd.setStroke(Math.max(1, px(2)), 0x99D9B25F);
        badge.setBackground(bgd);
        card.addView(badge, new LinearLayout.LayoutParams(-2, -2));

        // the photo: a soft gold glow, a gold ring, the picture
        FrameLayout ringBox = new FrameLayout(this);
        GradientDrawable ring = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {GOLD2, GOLD, 0xFF7A5C22});
        ring.setShape(GradientDrawable.OVAL);
        ringBox.setBackground(ring);
        ringBox.setPadding(px(7), px(7), px(7), px(7));
        ringBox.setElevation(px(16));
        ImageView photo = new ImageView(this);
        photo.setImageResource(R.drawable.dev_photo);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setClipToOutline(true);
        photo.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline ol) { ol.setOval(0, 0, v.getWidth(), v.getHeight()); } });
        ringBox.addView(photo, new FrameLayout.LayoutParams(px(210), px(210)));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2);
        rl.topMargin = px(24);
        card.addView(ringBox, rl);

        // «Made with ♥ by»
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        TextView t1 = tv(32, 0xFFE8E1D2, Fonts.medium(this));
        t1.setText(ar ? "صُنع بكل" : "Made with");
        heart = new ImageView(this);
        heart.setImageResource(R.drawable.ic_heart);
        TextView t2 = tv(32, 0xFFE8E1D2, Fonts.medium(this));
        t2.setText(ar ? "حب بواسطة" : "love by");
        line.addView(t1);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(px(40), px(40));
        hl.setMargins(px(12), 0, px(12), 0);
        line.addView(heart, hl);
        line.addView(t2);
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-2, -2);
        ll.topMargin = px(26);
        card.addView(line, ll);

        // the name, once, in the language of the app
        TextView name = tv(64, 0xFFFFFFFF, Fonts.bold(this));
        name.setText(ar ? "طارق صادق" : "Tarek Sadek");
        name.setShadowLayer(px(14), 0, 0, 0x88D9B25F);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-2, -2);
        nl.topMargin = px(6);
        card.addView(name, nl);

        View rule = new View(this);
        rule.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] {0x00D9B25F, GOLD, 0x00D9B25F}));
        LinearLayout.LayoutParams rl2 = new LinearLayout.LayoutParams(px(420), Math.max(2, px(2)));
        rl2.topMargin = px(20);
        card.addView(rule, rl2);

        // the three round links
        LinearLayout icons = new LinearLayout(this);
        icons.setGravity(Gravity.CENTER);
        icons.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        View mail = icon(icons, R.drawable.ic_mail, ar ? "راسلني" : "Email", () -> {
            Intent m = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + MAIL));
            m.putExtra(Intent.EXTRA_SUBJECT, "Sidra");
            open(m);
        });
        icon(icons, R.drawable.ic_globe, ar ? "موقع سِدرة" : "Website", () -> open(new Intent(Intent.ACTION_VIEW, Uri.parse(SITE))));
        icon(icons, R.drawable.ic_download, ar ? "الإصدارات" : "Releases", () -> open(new Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES))));
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(-2, -2);
        il.topMargin = px(22);
        card.addView(icons, il);

        // update
        final LinearLayout upd = new LinearLayout(this);
        upd.setGravity(Gravity.CENTER_VERTICAL);
        upd.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        upd.setPadding(px(30), 0, px(30), 0);
        upd.setFocusable(true);
        upd.setClickable(true);
        final GradientDrawable ug = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] {0x30D9B25F, 0x18D9B25F});
        ug.setCornerRadius(px(40));
        ug.setStroke(Math.max(1, px(2)), 0x66D9B25F);
        upd.setBackground(ug);
        final ImageView ui = new ImageView(this);
        ui.setImageResource(R.drawable.ic_refresh);
        ui.setColorFilter(GOLD2);
        upd.addView(ui, new LinearLayout.LayoutParams(px(36), px(36)));
        final TextView ut = tv(28, 0xFFFFFFFF, Fonts.medium(this));
        ut.setText(ar ? "تحديث" : "Update");
        LinearLayout.LayoutParams ul = new LinearLayout.LayoutParams(0, -2, 1f);
        ul.setMargins(px(16), 0, px(16), 0);
        upd.addView(ut, ul);
        status = tv(24, 0xB3FFFFFF, Fonts.regular(this));
        status.setText((ar ? "الإصدار " : "Version ") + BuildConfig.VERSION_NAME);
        upd.addView(status);
        upd.setOnFocusChangeListener((x, f) -> {
            ug.setColor(f ? 0xFFD9B25F : 0x00000000);
            ug.setColors(f ? new int[] {GOLD2, GOLD} : new int[] {0x30D9B25F, 0x18D9B25F});
            ut.setTextColor(f ? 0xFF1A1405 : 0xFFFFFFFF);
            status.setTextColor(f ? 0xFF4A3A14 : 0xB3FFFFFF);
            ui.setColorFilter(f ? 0xFF1A1405 : GOLD2);
            upd.animate().scaleX(f ? 1.04f : 1f).scaleY(f ? 1.04f : 1f).setDuration(200).start();
        });
        upd.setOnClickListener(x -> {
            if (busy) return;
            busy = true;
            Updater.run(this, ar, (st, tx) -> {
                status.setText(tx);
                if (!st.equals("checking") && !st.equals("loading")) busy = false;
            });
        });
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(px(700), px(72));
        ulp.topMargin = px(26);
        card.addView(upd, ulp);

        root.addView(card, new FrameLayout.LayoutParams(px(860), -2, Gravity.CENTER));
        setContentView(root);
        mail.requestFocus();
    }

    private void open(Intent i) { try { startActivity(i); } catch (RuntimeException e) { if (status != null) status.setText(ar ? "لا يوجد تطبيق لفتحه" : "No app to open it"); } }

    /** a round, labelled button: dim glass with a gold icon; lit in gold when focused */
    private View icon(LinearLayout row, int res, String label, final Runnable click) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setFocusable(true);
        col.setClickable(true);
        final FrameLayout disc = new FrameLayout(this);
        final GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0x1FFFFFFF);
        g.setStroke(Math.max(1, px(2)), 0x66D9B25F);
        disc.setBackground(g);
        final ImageView iv = new ImageView(this);
        iv.setImageResource(res);
        iv.setColorFilter(GOLD2);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(px(44), px(44), Gravity.CENTER);
        disc.addView(iv, ip);
        col.addView(disc, new LinearLayout.LayoutParams(px(96), px(96)));
        final TextView t = tv(22, 0xB3FFFFFF, Fonts.medium(this));
        t.setText(label);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = px(8);
        col.addView(t, tl);
        col.setOnFocusChangeListener((x, f) -> {
            g.setColor(f ? GOLD : 0x1FFFFFFF);
            iv.setColorFilter(f ? 0xFF1A1405 : GOLD2);
            t.setTextColor(f ? 0xFFFFFFFF : 0xB3FFFFFF);
            col.animate().scaleX(f ? 1.1f : 1f).scaleY(f ? 1.1f : 1f).setDuration(200).start();
        });
        col.setOnClickListener(x -> click.run());
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(px(190), -2);
        row.addView(col, cp);
        return col;
    }

    private TextView tv(float size, int color, Typeface face) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        return t;
    }

    @Override protected void onStart() { super.onStart(); running = true; h.postDelayed(beat, 600); }
    @Override protected void onStop() { running = false; h.removeCallbacksAndMessages(null); super.onStop(); }
}
