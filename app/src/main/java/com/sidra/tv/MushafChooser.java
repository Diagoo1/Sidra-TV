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
 * room. The printed look is downloaded once; its bar fills here, and the Mushaf opens by itself when it is full.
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
    private boolean loading, over;
    private Bar bar;
    private TextView percentText, amount;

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
        if (MushafPrint.running()) load();
        else cards();
    }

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
        loading = false;
        setKeepScreenOn(false);
        page.removeAllViews();
        page.addView(text(Fonts.bold(activity), 48, 0xFFFFFFFF, ar ? "اختر شكل المصحف" : "Choose how the Mushaf looks"), line(-2, 0));
        page.addView(text(Fonts.medium(activity), 24, 0xC8FFFFFF, ar ? "يمكنك تغييره في أي وقت من قائمة المصحف" : "You can change it any time from the Mushaf's menu"), line(-2, 4));
        LinearLayout row = new LinearLayout(activity);
        row.setLayoutDirection(L.dir(activity));
        row.setClipChildren(false);
        page.setClipChildren(false);
        boolean here = MushafPrint.ready(activity);
        final View best = card("mushaf_look_print.webp",
                ar ? "الاحترافي" : "Professional",
                ar ? "مُوصى به" : "Recommended",
                ar ? "خط مصحف المدينة كالمطبوع، وبراويز السور المزخرفة" : "The Madinah print's lettering and its decorated surah frames",
                here ? (ar ? "محمّل على التلفزيون" : "Already on this TV")
                        : ar ? "تنزيل " + MushafPrint.MEGABYTES + " ميجا مرة واحدة · يشغل " + MushafPrint.ON_DISK + " ميجا"
                        : MushafPrint.MEGABYTES + " MB download, once · " + MushafPrint.ON_DISK + " MB of room",
                () -> {
                    Prefs.put(activity, "mushaf_style", "print");
                    if (MushafPrint.ready(activity)) finish();
                    else load();
                });
        View plain = card("mushaf_look_plain.webp",
                ar ? "العادي" : "Simple",
                null,
                ar ? "خط واضح وخفيف، جاهز فوراً" : "A clear, light lettering, ready at once",
                ar ? "بدون تنزيل · لا يأخذ مساحة إضافية" : "Nothing to download · no extra room",
                () -> {
                    Prefs.put(activity, "mushaf_style", "plain");
                    finish();
                });
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(px(600), px(800)), b = new LinearLayout.LayoutParams(px(600), px(800));
        a.setMarginEnd(px(32));
        b.setMarginStart(px(32));
        row.addView(best, a);
        row.addView(plain, b);
        page.addView(row, line(-2, 36));
        View wanted = "plain".equals(Prefs.get(activity, "mushaf_style", "")) ? plain : best;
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

    // ---------- the download ----------

    /** a rounded bar that fills from the side reading starts at */
    private final class Bar extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int at;

        Bar() { super(activity); }

        void set(int percent) { at = percent; invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), full = Math.max(h, w * at / 100f);
            paint.setColor(0x33FFFFFF);
            c.drawRoundRect(0, 0, w, h, h / 2, h / 2, paint);
            paint.setColor(0xFFFFFFFF);
            if (ar) c.drawRoundRect(w - full, 0, w, h, h / 2, h / 2, paint);
            else c.drawRoundRect(0, 0, full, h, h / 2, h / 2, paint);
        }
    }

    private void load() {
        loading = true;
        setKeepScreenOn(true);
        page.removeAllViews();
        page.addView(text(Fonts.bold(activity), 44, 0xFFFFFFFF, ar ? "جارٍ تنزيل المصحف الاحترافي" : "Downloading the professional Mushaf"), line(-2, 0));
        percentText = text(Fonts.bold(activity), 96, 0xFFFFFFFF, "0٪");
        page.addView(percentText, line(-2, 30));
        bar = new Bar();
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(px(1000), px(22));
        b.topMargin = px(18);
        page.addView(bar, b);
        amount = text(Fonts.medium(activity), 26, 0xD9FFFFFF, "");
        page.addView(amount, line(-2, 22));
        page.addView(text(Fonts.medium(activity), 22, 0xA8FFFFFF,
                ar ? "سيفتح المصحف تلقائياً عند اكتمال التنزيل\nزر الرجوع: اقرأ الآن بالشكل العادي ويكمل التنزيل في الخلفية"
                        : "The Mushaf opens by itself when the download is complete\nBack: read now in the simple look while it carries on"), line(-2, 60));
        setFocusable(true);
        requestFocus();
        at(MushafPrint.running() ? MushafPrint.percent() : 0);
        MushafPrint.download(activity, new MushafPrint.Progress() {
            @Override public void at(int percent) { post(() -> { if (!over) MushafChooser.this.at(percent); }); }
            @Override public void done(String error) { post(() -> {
                if (over) return;
                if (error == null) {
                    MushafChooser.this.at(100);
                    postDelayed(() -> { if (!over) finish(); }, 700);
                } else failed(error);
            }); }
        });
    }

    private void at(int percent) {
        if (bar == null) return;
        bar.set(percent);
        percentText.setText(L.digits(activity, percent + "٪"));
        int got = Math.round(MushafPrint.MEGABYTES * percent / 100f);
        amount.setText(L.digits(activity, ar ? got + " من " + MushafPrint.MEGABYTES + " ميجا" : got + " of " + MushafPrint.MEGABYTES + " MB"));
    }

    private void failed(String error) {
        loading = false;
        setKeepScreenOn(false);
        setFocusable(false);
        page.removeAllViews();
        page.addView(text(Fonts.bold(activity), 40, 0xFFFFFFFF, error.equals("space")
                ? (ar ? "لا توجد مساحة كافية على التلفزيون" : "Not enough room on this TV")
                : ar ? "تعذّر التنزيل. تأكد من الإنترنت" : "The download failed. Check the connection"), line(-2, 0));
        LinearLayout row = new LinearLayout(activity);
        row.setLayoutDirection(L.dir(activity));
        TextView again = button(ar ? "أعد المحاولة" : "Try again", this::load);
        TextView plain = button(ar ? "استخدم العادي" : "Use the simple look", () -> {
            Prefs.put(activity, "mushaf_style", "plain");
            finish();
        });
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(px(360), px(80)), b = new LinearLayout.LayoutParams(px(360), px(80));
        a.setMarginEnd(px(24));
        row.addView(again, a);
        row.addView(plain, b);
        page.addView(row, line(-2, 40));
        again.post(again::requestFocus);
    }

    private TextView button(String label, Runnable does) {
        final TextView t = text(Fonts.bold(activity), 28, 0xFFFFFFFF, label);
        t.setFocusable(true);
        t.setClickable(true);
        t.setBackground(SettingsLook.pill(false, px(40)));
        t.setOnFocusChangeListener((v, focus) -> {
            v.setBackground(SettingsLook.pill(focus, px(40)));
            t.setTextColor(focus ? SettingsLook.INK : 0xFFFFFFFF);
        });
        t.setOnClickListener(v -> does.run());
        return t;
    }

    private void finish() {
        if (over) return;
        over = true;
        done.open();
    }

    void back() {
        if (loading) finish();   // the download carries on; the page is drawn in the simple look until it is all here
        else if (!over) {
            over = true;
            done.leave();
        }
    }
}
