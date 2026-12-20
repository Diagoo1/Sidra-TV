package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;

/**
 * Sleek glass 3-style Home & Screensaver preset picker.
 * Shown as the final step of Setup and always accessible from Settings -> Appearance -> Home Interface Style.
 */
public final class HomeStyleActivity extends Activity {
    static final String STYLE_DIGITAL = "digital";
    static final String STYLE_ANALOG  = "analog";
    static final String STYLE_DEPTH   = "depth";

    private Backdrop bd;
    private boolean ar;
    private float u;

    private int px(float v) { return Math.round(v * u); }

    static String currentStyle(Context c) {
        String s = Prefs.get(c, "home_style", "");
        if (STYLE_DIGITAL.equals(s) || STYLE_ANALOG.equals(s) || STYLE_DEPTH.equals(s)) return s;
        if (!Prefs.get(c, "depth_home", "").isEmpty()) return STYLE_DEPTH;
        if ("analog".equals(Prefs.get(c, "home_clock", "digital"))) return STYLE_ANALOG;
        return STYLE_DIGITAL;
    }

    static String label(Context c) {
        boolean ar = L.ar(c);
        String s = currentStyle(c);
        if (STYLE_DEPTH.equals(s)) return ar ? "مشاهد العمق" : "Depth Scenes";
        if (STYLE_ANALOG.equals(s)) return ar ? "ساعة العقارب" : "Classic Analog";
        return ar ? "كلاسيكي رقمي" : "Classic Digital";
    }

    static void applyStyle(final Context c, final String style) {
        java.util.Map<String, String> values = new java.util.HashMap<>();
        boolean fetchDepth = false;
        values.put("home_style", style);
        // Enable standard full card set (includes greeting, clock, date, weather, prayer, verse, adhkar, device, dock)
        for (Object[] p : Prefs.PARTS) {
            String k = (String) p[0];
            values.put("show_" + k, "1");
        }
        // Clear custom Studio override so the chosen preset layout applies cleanly
        values.put("studio_home", "");
        values.put("studio_depth", "");

        if (STYLE_DEPTH.equals(style)) {
            values.put("home_clock", "digital");
            values.put("saver_clock", "digital");
            values.put("depth_cards", "prayer,verse,adhkar");
            List<DepthScenes.Scene> list = DepthScenes.list(c);
            DepthScenes.Scene ready = null;
            for (DepthScenes.Scene s : list) {
                if (DepthScenes.ready(c, s)) { ready = s; break; }
            }
            if (ready != null) {
                values.put("depth_home", ready.id);
                values.put("depth_saver", ready.id);
            } else {
                // Download first available depth scene in background and activate for both Home & Screensaver
                values.put("depth_home", "mix");
                values.put("depth_saver", "mix");
                fetchDepth = true;
            }
        } else if (STYLE_ANALOG.equals(style)) {
            values.put("depth_home", "");
            values.put("depth_saver", "");
            values.put("bg", "mix");
            values.put("home_clock", "analog");
            values.put("home_clock_size", "140");
            values.put("saver_clock", "analog");
        } else {
            // Classic Digital + Device Status card below Weather + random rotating wallpapers
            values.put("depth_home", "");
            values.put("depth_saver", "");
            values.put("bg", "mix");
            values.put("home_clock", "digital");
            values.put("home_clock_size", "100");
            values.put("saver_clock", "digital");
        }
        Prefs.applyDesign(c, values);
        if (fetchDepth) {
            final Context app = c.getApplicationContext();
            new Thread(() -> {
                List<DepthScenes.Scene> items = DepthScenes.list(app);
                if (items.isEmpty()) { DepthScenes.refresh(app); items = DepthScenes.list(app); }
                if (!items.isEmpty()) {
                    DepthScenes.Scene first = items.get(0);
                    if (DepthScenes.ready(app, first) || DepthScenes.download(app, first, null)) {
                        if (STYLE_DEPTH.equals(Prefs.get(app, "home_style", ""))) {
                            Prefs.put(app, "depth_home", first.id);
                            Prefs.put(app, "depth_saver", first.id);
                            Prefs.bump(app);
                        }
                    }
                }
            }, "sidra-style-depth").start();
        }
    }

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Glass.paint(this);
        ar = L.ar(this);
        u = getResources().getDisplayMetrics().widthPixels / 1920f;

        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

        bd = new Backdrop(this, 10 * 60_000L);
        root.addView(bd, new FrameLayout.LayoutParams(-1, -1));
        View scrim = new View(this);
        scrim.setBackgroundColor(0x55060C12);
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(px(72), px(54), px(72), px(48));

        TextView head = tv(44, Glass.TEXT, Fonts.bold(this));
        head.setText(!getIntent().getBooleanExtra("initial",false) ? (ar ? "اختر نمط واجهة سِدرة" : "Choose Your Sidra Style") : (ar ? "٣ من ٣   ·   اختر واجهة سِدرة" : "3 of 3   ·   Choose your style"));
        head.setGravity(Gravity.CENTER);
        col.addView(head);

        TextView sub = tv(22, Glass.SUB, Fonts.regular(this));
        sub.setText(ar ? "يُطبّق النمط على الشاشة الرئيسية وشاشة التوقف معًا، ويمكنك تعديله أو تخصيصه في أي وقت"
            : "Applies to both Home and Screensaver — customize or switch anytime in Settings");
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
        slp.topMargin = px(10);
        slp.bottomMargin = px(38);
        col.addView(sub, slp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setPadding(0, px(20), 0, px(20));
        row.setClipChildren(false);
        row.setClipToPadding(false);

        String active = currentStyle(this);
        View c1 = styleCard(STYLE_DIGITAL,
            ar ? "الكلاسيكي الرقمي" : "Classic Digital",
            ar ? "ساعة رقمية، الطقس، كارت تنظيف الجهاز، وخلفيات عشوائية متجددة · شاشة توقف رقمية"
               : "Digital clock, weather, device cleaner & random wallpapers · Digital screensaver",
            STYLE_DIGITAL.equals(active));
        View c2 = styleCard(STYLE_ANALOG,
            ar ? "ساعة العقارب" : "Classic Analog",
            ar ? "ساعة عقارب أنيقة، الطقس، الكروت الكاملة، وخلفيات عشوائية · شاشة توقف بالعقارب"
               : "Analog dial clock, weather, full cards & random wallpapers · Analog screensaver",
            STYLE_ANALOG.equals(active));
        View c3 = styleCard(STYLE_DEPTH,
            ar ? "مشاهد العمق" : "Depth Scenes",
            ar ? "ساعة زجاجية خلف مشاهد العمق مع ٣ كروت سفلية مدمجة · شاشة توقف بالعمق"
               : "Frosted glass clock behind depth scenery with 3 bottom cards · Depth screensaver",
            STYLE_DEPTH.equals(active));

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(0, -1, 1f);
        cardLp.setMargins(px(16), 0, px(16), 0);
        row.addView(c1, cardLp);
        row.addView(c2, new LinearLayout.LayoutParams(cardLp));
        row.addView(c3, new LinearLayout.LayoutParams(cardLp));
        col.addView(row, new LinearLayout.LayoutParams(-1, px(660)));

        TextView foot = tv(19, 0xB3FFFFFF, Fonts.regular(this));
        foot.setText(ar ? "اختر بالأسهم ثم اضغط OK للتطبيق  ·  رجوع للإلغاء"
            : "Use arrows and press OK to apply  ·  Back to cancel");
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-2, -2);
        flp.topMargin = px(28);
        col.addView(foot, flp);

        root.addView(col, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        if (STYLE_ANALOG.equals(active)) c2.requestFocus();
        else if (STYLE_DEPTH.equals(active)) c3.requestFocus();
        else c1.requestFocus();
    }

    private View styleCard(final String styleId, final String title, String desc, boolean active) {
        final GlassCard card = new GlassCard(this, px(30));
        card.source = bd;
        card.tintColor = 0x3A161C24;
        card.even = true;
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(px(24), px(24), px(24), px(24));
        card.setFocusable(true);
        card.setClickable(true);

        // 16:9 miniature preview
        MiniStylePreview preview = new MiniStylePreview(this, styleId, ar, u);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, px(276));
        card.addView(preview, plp);

        // Title + active badge row
        LinearLayout headRow = new LinearLayout(this);
        headRow.setOrientation(LinearLayout.HORIZONTAL);
        headRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = tv(28, Glass.TEXT, Fonts.bold(this));
        t.setText(title);
        headRow.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        if (active) {
            ImageView check = new ImageView(this);
            check.setImageResource(R.drawable.ic_check);
            check.setColorFilter(0xFFFFFFFF);
            check.setBackground(Glass.fill(0x33FFFFFF, px(22)));
            check.setPadding(px(6), px(6), px(6), px(6));
            check.setContentDescription(ar ? "النمط الحالي" : "Current style");
            headRow.addView(check, new LinearLayout.LayoutParams(px(44), px(44)));
        }
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.topMargin = px(22);
        card.addView(headRow, hlp);

        TextView d = tv(19, Glass.SUB, Fonts.regular(this));
        d.setText(desc);
        d.setLineSpacing(px(6), 1f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, 0, 1f);
        dlp.topMargin = px(10);
        card.addView(d, dlp);

        // Action pill at bottom
        final TextView cta = tv(19, Glass.TEXT, Fonts.bold(this));
        cta.setText(ar ? "تطبيق هذا النمط" : "Apply this style");
        cta.setGravity(Gravity.CENTER);
        cta.setPadding(0, px(14), 0, px(14));
        final GradientDrawable idleBg = Glass.fill(0x22FFFFFF, px(16));
        idleBg.setStroke(Math.max(1, px(1.5f)), 0x44FFFFFF);
        final GradientDrawable focusBg = Glass.fill(0xFFFFFFFF, px(16));
        cta.setBackground(idleBg);
        card.addView(cta, new LinearLayout.LayoutParams(-1, -2));

        final Drawable rim = Glass.frame(px(30), Math.max(3, px(4)));
        card.setOnFocusChangeListener((v, f) -> {
            card.setForeground(f ? rim : null);
            cta.setBackground(f ? focusBg : idleBg);
            cta.setTextColor(f ? 0xFF161C24 : Glass.TEXT);
            card.animate().scaleX(f ? 1.025f : 1f).scaleY(f ? 1.025f : 1f).setDuration(180).start();
        });
        card.setOnClickListener(v -> {
            applyStyle(this, styleId);
            Toast.makeText(this, ar ? ("تم تطبيق نمط: " + title) : ("Applied: " + title), Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        });
        return card;
    }

    private TextView tv(float size, int color, android.graphics.Typeface face) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        return t;
    }

    @Override protected void onStart() { super.onStart(); bd.start(); }
    @Override protected void onStop() { bd.stop(); super.onStop(); }

    /** Crisp 16:9 miniature schematic preview of each of the 3 Home styles. */
    private static final class MiniStylePreview extends View {
        private final String style;
        private final boolean ar;
        private final float u;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Path clip = new Path();

        MiniStylePreview(Context c, String style, boolean ar, float u) {
            super(c);
            this.style = style;
            this.ar = ar;
            this.u = u;
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float rad = 18 * u;
            r.set(0, 0, w, h);
            clip.reset();
            clip.addRoundRect(r, rad, rad, Path.Direction.CW);
            c.save();
            c.clipPath(clip);

            // Backdrop gradient
            if (STYLE_DEPTH.equals(style)) {
                p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFF194B63, 0xFF28585A, 0xFF142B2C}, null, Shader.TileMode.CLAMP));
            } else if (STYLE_ANALOG.equals(style)) {
                p.setShader(new LinearGradient(0, 0, w, h, new int[]{0xFF2B2218, 0xFF563D26, 0xFF1A1512}, null, Shader.TileMode.CLAMP));
            } else {
                p.setShader(new LinearGradient(0, 0, w, h, new int[]{0xFF0E2936, 0xFF1B4552, 0xFF0B1C24}, null, Shader.TileMode.CLAMP));
            }
            c.drawRect(r, p);
            p.setShader(null);

            if (STYLE_DEPTH.equals(style)) {
                // Big frosted glass clock behind mountain peaks
                p.setColor(0xDDF0F7F9);
                p.setTextSize(h * 0.34f);
                p.setTextAlign(Paint.Align.CENTER);
                p.setTypeface(Fonts.bold(getContext()));
                c.drawText("10:42", w * 0.5f, h * 0.42f, p);

                // Mountain silhouette overlapping bottom of clock
                Path mtn = new Path();
                mtn.moveTo(0, h);
                mtn.lineTo(0, h * 0.55f);
                mtn.lineTo(w * 0.28f, h * 0.34f);
                mtn.lineTo(w * 0.52f, h * 0.52f);
                mtn.lineTo(w * 0.78f, h * 0.30f);
                mtn.lineTo(w, h * 0.50f);
                mtn.lineTo(w, h);
                mtn.close();
                p.setColor(0xE0142D2E);
                c.drawPath(mtn, p);

                // 3 compact bottom cards
                float cw = (w - 40 * u) / 3f;
                for (int i = 0; i < 3; i++) {
                    drawMiniCard(c, 12 * u + i * (cw + 8 * u), h * 0.57f, cw, h * 0.20f);
                }
            } else {
                // Classic right column (greeting, clock, date, weather, + device cleaner in Digital)
                float colW = w * 0.24f;
                float colX = ar ? (w - colW - 14 * u) : 14 * u;
                float leftX = ar ? 14 * u : (colW + 26 * u);
                float leftW = w - colW - 40 * u;

                // Greeting pill
                p.setColor(0xFFFFFFFF);
                c.drawRoundRect(colX + colW * 0.2f, h * 0.06f, colX + colW * 0.8f, h * 0.095f, 4 * u, 4 * u, p);

                if (STYLE_ANALOG.equals(style)) {
                    // Analog dial
                    float cx = colX + colW * 0.5f, cy = h * 0.28f, radC = Math.min(colW * 0.42f, h * 0.16f);
                    p.setColor(0x66000000);
                    c.drawCircle(cx, cy, radC, p);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(2 * u);
                    p.setColor(0xCCFFFFFF);
                    c.drawCircle(cx, cy, radC, p);
                    c.drawLine(cx, cy, cx - radC * 0.35f, cy - radC * 0.52f, p);
                    p.setColor(0xFFFFFFFF);
                    c.drawLine(cx, cy, cx + radC * 0.55f, cy + radC * 0.22f, p);
                    p.setStyle(Paint.Style.FILL);
                    // Weather below dial
                    drawMiniCard(c, colX, h * 0.51f, colW, h * 0.15f);
                } else {
                    // Digital clock
                    p.setColor(0xFFFFFFFF);
                    p.setTextSize(h * 0.17f);
                    p.setTextAlign(Paint.Align.CENTER);
                    p.setTypeface(Fonts.bold(getContext()));
                    c.drawText("10:42", colX + colW * 0.5f, h * 0.25f, p);
                    // Weather card
                    drawMiniCard(c, colX, h * 0.33f, colW, h * 0.15f);
                    // Device Status / Clean card right below Weather!
                    drawMiniCard(c, colX, h * 0.51f, colW, h * 0.25f);
                    p.setColor(Glass.SOFT);
                    c.drawRoundRect(colX + 6 * u, h * 0.69f, colX + colW - 6 * u, h * 0.74f, 4 * u, 4 * u, p);
                }

                // Left area: 2 top cards (Prayer & Mushaf) + 1 wide Adhkar card
                float halfW = (leftW - 8 * u) / 2f;
                drawMiniCard(c, leftX, h * 0.16f, halfW, h * 0.25f);
                drawMiniCard(c, leftX + halfW + 8 * u, h * 0.16f, halfW, h * 0.25f);
                drawMiniCard(c, leftX, h * 0.44f, leftW, h * 0.27f);
            }

            // Dock at bottom
            drawMiniCard(c, w * 0.10f, h * 0.81f, w * 0.80f, h * 0.14f);
            c.restore();

            // Subtle glass rim
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, 1.5f * u));
            p.setColor(0x40FFFFFF);
            c.drawRoundRect(r, rad, rad, p);
            p.setStyle(Paint.Style.FILL);
        }

        private void drawMiniCard(Canvas c, float x, float y, float w, float h) {
            p.setColor(0x4A18222B);
            c.drawRoundRect(x, y, x + w, y + h, 8 * u, 8 * u, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, u));
            p.setColor(0x44FFFFFF);
            c.drawRoundRect(x, y, x + w, y + h, 8 * u, 8 * u, p);
            p.setStyle(Paint.Style.FILL);
        }
    }
}
