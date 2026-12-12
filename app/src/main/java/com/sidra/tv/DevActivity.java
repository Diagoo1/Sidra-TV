package com.sidra.tv;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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
    static final String SITE = "https://diagoo1.github.io/Sidra-TV/";
    static final String PAYPAL = "https://paypal.me/Diagoo1";
    static final String WHATSAPP = "966533721123", WHATSAPP_SHOWN = "+966 53 372 1123";

    private final int GOLD = Glass.GOLD, GOLD2 = Glass.LIGHT;

    private final Handler h = new Handler(Looper.getMainLooper());
    private ImageView heart;
    private Backdrop bd;
    private TextView status;
    private FrameLayout page;
    private View mainCard, waLayer, waOpener;
    private boolean ar, running;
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

        // the same photo background as the rest of the app, under a light scrim
        bd = new Backdrop(this, 10 * 60_000L);
        root.addView(bd, new FrameLayout.LayoutParams(-1, -1));
        View tint = new View(this);
        tint.setBackgroundColor(0x1F000000);
        root.addView(tint, new FrameLayout.LayoutParams(-1, -1));

        GlassCard card = new GlassCard(this, px(60));
        card.source = bd;
        card.tintColor = 0x261A1C24;   // one glass everywhere: the home cards'
        card.even = true;
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(px(70), px(34), px(70), px(40));
        card.setForeground(goldFrame(px(60), Math.max(2, px(3))));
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
        bgd.setColor(Glass.tone(0x22));
        bgd.setStroke(Math.max(1, px(2)), Glass.tone(0x99));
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
        name.setShadowLayer(px(14), 0, 0, Glass.tone(0x88));
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-2, -2);
        nl.topMargin = px(6);
        card.addView(name, nl);

        View rule = new View(this);
        rule.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] {Glass.tone(0x00), GOLD, Glass.tone(0x00)}));
        LinearLayout.LayoutParams rl2 = new LinearLayout.LayoutParams(px(420), Math.max(2, px(2)));
        rl2.topMargin = px(20);
        card.addView(rule, rl2);

        // the round links
        LinearLayout icons = new LinearLayout(this);
        icons.setGravity(Gravity.CENTER);
        icons.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        View mail = icon(icons, R.drawable.ic_mail, ar ? "راسلني" : "Email", () -> {
            Intent m = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + MAIL));
            m.putExtra(Intent.EXTRA_SUBJECT, "Sidra");
            open(m);
        });
        icon(icons, R.drawable.ic_globe, ar ? "موقع سِدرة" : "Website", () -> open(new Intent(Intent.ACTION_VIEW, Uri.parse(SITE))));
        icon(icons, R.drawable.ic_whatsapp, ar ? "واتساب" : "WhatsApp", this::whatsapp);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(-2, -2);
        il.topMargin = px(22);
        card.addView(icons, il);

        // support the maker
        final LinearLayout sup = new LinearLayout(this);
        sup.setGravity(Gravity.CENTER_VERTICAL);
        sup.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        sup.setPadding(px(30), 0, px(30), 0);
        sup.setFocusable(true);
        sup.setClickable(true);
        final GradientDrawable ug = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] {Glass.tone(0x30), Glass.tone(0x18)});
        ug.setCornerRadius(px(40));
        ug.setStroke(Math.max(1, px(2)), Glass.tone(0x66));
        sup.setBackground(ug);
        final ImageView ui = new ImageView(this);
        ui.setImageResource(R.drawable.ic_heart);
        sup.addView(ui, new LinearLayout.LayoutParams(px(36), px(36)));
        final TextView ut = tv(28, 0xFFFFFFFF, Fonts.medium(this));
        ut.setText(ar ? "ادعمني" : "Support me");
        LinearLayout.LayoutParams ul = new LinearLayout.LayoutParams(0, -2, 1f);
        ul.setMargins(px(16), 0, px(16), 0);
        sup.addView(ut, ul);
        status = tv(24, 0xB3FFFFFF, Fonts.regular(this));
        status.setTextDirection(View.TEXT_DIRECTION_LTR);
        status.setText("paypal.me/Diagoo1");
        sup.addView(status);
        sup.setOnFocusChangeListener((x, f) -> {
            ug.setColors(f ? new int[] {GOLD2, GOLD} : new int[] {Glass.tone(0x30), Glass.tone(0x18)});
            ut.setTextColor(f ? 0xFF1A1405 : 0xFFFFFFFF);
            status.setTextColor(f ? 0xFF4A3A14 : 0xB3FFFFFF);
            sup.animate().scaleX(f ? 1.04f : 1f).scaleY(f ? 1.04f : 1f).setDuration(200).start();
        });
        sup.setOnClickListener(x -> open(new Intent(Intent.ACTION_VIEW, Uri.parse(PAYPAL))));
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(px(700), px(72));
        ulp.topMargin = px(26);
        card.addView(sup, ulp);

        root.addView(card, new FrameLayout.LayoutParams(px(860), -2, Gravity.CENTER));
        page = root;
        mainCard = card;
        setContentView(root);
        mail.requestFocus();
    }

    /** a gold hairline that is brighter where the light hits; a stroke only, nothing is painted over the card */
    private static android.graphics.drawable.Drawable goldFrame(final float radius, final float width) {
        return new android.graphics.drawable.Drawable() {
            private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override public void draw(android.graphics.Canvas c) {
                android.graphics.Rect b = getBounds();
                p.setStyle(android.graphics.Paint.Style.STROKE);
                p.setStrokeWidth(width);
                p.setShader(new android.graphics.LinearGradient(0, 0, b.width(), b.height(), new int[] {(Glass.LIGHT & 0xE6FFFFFF), Glass.tone(0x40), Glass.tone(0xB3)}, null, android.graphics.Shader.TileMode.CLAMP));
                float h = width / 2f;
                c.drawRoundRect(b.left + h, b.top + h, b.right - h, b.bottom - h, radius - h, radius - h, p);
            }
            @Override public void setAlpha(int a) { p.setAlpha(a); }
            @Override public void setColorFilter(android.graphics.ColorFilter f) { p.setColorFilter(f); }
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        };
    }

    /** opens the chat where WhatsApp is installed; most TVs have none, so there the number is shown to message from the phone */
    private void whatsapp() {
        for (String pkg : new String[] {"com.whatsapp", "com.whatsapp.w4b"}) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + WHATSAPP)).setPackage(pkg));
                return;
            } catch (RuntimeException ignored) { }
        }
        showCode();
    }

    /** the code to scan, on its own glass card that rises over the developer's card; OK or Back puts it away */
    private void showCode() {
        waOpener = getCurrentFocus();
        FrameLayout layer = new FrameLayout(this);
        SettingsLook.background(this, layer);   // the same blurred photo every page of the app sits on

        // two shades of glass: the card, and a lighter plate inside it for the code
        GlassCard card = new GlassCard(this, px(60));
        SettingsLook.card(card, false);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(px(50), px(40), px(50), px(36));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER);
        head.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_whatsapp);
        head.addView(logo, new LinearLayout.LayoutParams(px(46), px(46)));
        TextView title = tv(38, 0xFFFFFFFF, Fonts.bold(this));
        title.setText(ar ? "راسلني على واتساب" : "Message me on WhatsApp");
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-2, -2);
        hl.setMarginStart(px(18));
        head.addView(title, hl);
        card.addView(head, new LinearLayout.LayoutParams(-2, -2));

        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(Glass.fill(0x3DFFFFFF, px(66)));
        frame.setPadding(px(16), px(16), px(16), px(16));
        frame.addView(new QrView(this), new FrameLayout.LayoutParams(px(440), px(440)));
        LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(-2, -2);
        fl.topMargin = px(32);
        card.addView(frame, fl);

        TextView how = tv(26, 0xB3FFFFFF, Fonts.regular(this));
        how.setText(ar ? "امسح الكود بكاميرا الموبايل" : "Scan the code with your phone's camera");
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(-2, -2);
        wl.topMargin = px(26);
        card.addView(how, wl);

        TextView number = tv(40, 0xFFFFFFFF, Fonts.bold(this));
        number.setText(WHATSAPP_SHOWN);
        number.setTextDirection(View.TEXT_DIRECTION_LTR);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-2, -2);
        nl.topMargin = px(12);
        card.addView(number, nl);

        card.setFocusable(true);
        card.setClickable(true);
        card.setOnClickListener(v -> hideCode());
        layer.addView(card, new FrameLayout.LayoutParams(px(640), -2, Gravity.CENTER));
        page.addView(layer, new FrameLayout.LayoutParams(-1, -1));
        waLayer = layer;
        ((android.view.ViewGroup) mainCard).setDescendantFocusability(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        card.requestFocus();

        layer.setAlpha(0f);
        layer.animate().alpha(1f).setDuration(220).start();
        card.setTranslationY(px(90));
        card.setScaleX(0.9f);
        card.setScaleY(0.9f);
        card.animate().translationY(0).scaleX(1f).scaleY(1f).setDuration(420).setInterpolator(new android.view.animation.OvershootInterpolator(1.1f)).start();
        mainCard.animate().alpha(0f).setDuration(220).start();
    }

    private void hideCode() {
        final View layer = waLayer;
        if (layer == null) return;
        waLayer = null;
        ((android.view.ViewGroup) mainCard).setDescendantFocusability(android.view.ViewGroup.FOCUS_AFTER_DESCENDANTS);
        if (waOpener != null) waOpener.requestFocus();
        mainCard.animate().alpha(1f).setDuration(220).start();
        layer.animate().alpha(0f).setDuration(180).withEndAction(() -> page.removeView(layer)).start();
    }

    @Override
    public void onBackPressed() {
        if (waLayer != null) hideCode();
        else super.onBackPressed();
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
        g.setStroke(Math.max(1, px(2)), Glass.tone(0x66));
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
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        return t;
    }

    @Override protected void onStart() { super.onStart(); running = true; h.postDelayed(beat, 600); bd.start(); }
    @Override protected void onStop() { running = false; h.removeCallbacksAndMessages(null); bd.stop(); super.onStop(); }
}
