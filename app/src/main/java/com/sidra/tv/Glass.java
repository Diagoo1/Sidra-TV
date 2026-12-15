package com.sidra.tv;

import android.graphics.drawable.GradientDrawable;

/** The one look of the app: glass, with one colour of light that the person may change. */
final class Glass {
    private Glass() { }

    /** the accent (the name stays from when there was only gold), its paler shade, and the quiet one for a filled button */
    static int GOLD = 0xFFD9B25F, LIGHT = 0xFFF0D79A, SOFT = 0xFFD9CDA8;
    static final String[] THEMES = {"gold", "silver", "emerald", "rose"};
    private static final int[][] TONES = {
        {0xFFD9B25F, 0xFFF0D79A, 0xFFD9CDA8},
        {0xFFC3D1EA, 0xFFE8EFFB, 0xFFD3DBEA},
        {0xFF7DD3AE, 0xFFB8EAD4, 0xFFBCDDCE},
        {0xFFE9AF9F, 0xFFF6D3C9, 0xFFE8CEC6},
    };

    static int theme(android.content.Context c) {
        String t = Prefs.get(c, "theme", "gold");
        for (int i = 0; i < THEMES.length; i++) if (THEMES[i].equals(t)) return i;
        return 0;
    }

    /** takes the chosen colour into use; screens built after this wear it */
    static void paint(android.content.Context c) {
        int mood = Atmosphere.accent(c);
        int[] t = TONES[mood >= 0 ? mood : theme(c)];
        GOLD = t[0]; LIGHT = t[1]; SOFT = t[2];
    }

    /** the accent at another strength */
    static int tone(int alpha) { return (alpha << 24) | (GOLD & 0xFFFFFF); }
    static final int TEXT = 0xFFF5F1E8;
    static final int SUB = 0xB3F5F1E8;

    /** a dark translucent panel with a hairline edge */
    static GradientDrawable panel(float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x99100E0A);
        g.setCornerRadius(radiusPx);
        g.setStroke(2, 0x2EFFFFFF);
        return g;
    }

    /**
     * A notice that lies over another app. With the glass blur on (as installed) it is frosted: milky, so what is behind
     * only tints it; this is painted, not a live blur, and costs nothing. With it off: see-through glass, a light sheen, a thin
     * glint along the inside of its top edge and a soft shadow. No frame. {@code holder} goes into the window, the content
     * into the pane.
     */
    static android.widget.LinearLayout notice(android.content.Context c, android.widget.FrameLayout holder, final float radius) {
        final float u = c.getResources().getDisplayMetrics().widthPixels / 1920f;
        android.widget.LinearLayout card = new android.widget.LinearLayout(c);
        card.setBackground(new NoticeGlass(radius, u, noticeClarity(c), noticeLight(c)));
        // room in the window for the shadow to fall
        holder.setPadding(Math.round(44 * u), Math.round(20 * u), Math.round(44 * u), Math.round(60 * u));
        holder.setClipToPadding(false);
        holder.setClipChildren(false);
        holder.addView(card, new android.widget.FrameLayout.LayoutParams(-2, -2));
        return card;
    }

    /** over Sidra's own screen the page behind can be seen: a small soft copy of it goes under the glass, so its words do not run through the notice's */
    static void frost(android.view.View card, android.graphics.Bitmap soft, float left, float top, int w, int h) {
        if (card.getBackground() instanceof NoticeGlass) ((NoticeGlass) card.getBackground()).setSoft(soft, new android.graphics.RectF(-left, -top, w - left, h - top));
    }

    /** words on see-through glass: a soft dark shadow keeps them readable over a bright picture */
    static void readable(android.widget.TextView t) {
        float u = t.getResources().getDisplayMetrics().widthPixels / 1920f;
        t.setShadowLayer(10 * u, 0, 2 * u, 0x8C000000);
    }

    /** the time left of a notice: a thick line that rides the pane's own bottom edge, round corners and all */
    static final class Timer extends android.view.View {
        private final float radius;
        private final boolean fromRight;
        private float left = 1f;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path edge = new android.graphics.Path();

        Timer(android.content.Context c, float radius, boolean fromRight) { super(c); this.radius = radius; this.fromRight = fromRight; }

        void left(float v) { left = v; invalidate(); }

        @Override protected void onDraw(android.graphics.Canvas k) {
            int w = getWidth(), h = getHeight(), pane = ((android.view.View) getParent()).getHeight();
            edge.reset();
            edge.addRoundRect(0, h - pane, w, h, radius, radius, android.graphics.Path.Direction.CW);
            k.clipPath(edge);
            paint.setColor(0x40FFFFFF);
            k.drawRect(0, 0, w, h, paint);
            paint.setColor(0xF2FFFFFF);
            k.drawRect(fromRight ? w * (1 - left) : 0, 0, fromRight ? w : w * left, h, paint);
        }
    }

    /** every notice's own look, apart from the home's glass: 0 clear (as it comes), 1 in between, 2 dense */
    static int noticeClarity(android.content.Context c) {
        String v = Prefs.get(c, "notice_glass", "0");
        return v.equals("1") ? 1 : v.equals("2") ? 2 : 0;
    }

    static boolean noticeLight(android.content.Context c) { return !Prefs.get(c, "notice_light", "1").equals("0"); }

    private static final class NoticeGlass extends android.graphics.drawable.Drawable {
        private final float radius, u;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path pane = new android.graphics.Path(), lower = new android.graphics.Path();

        private final int clarity;
        private final boolean light;

        private android.graphics.Bitmap soft;
        private android.graphics.RectF softAt;
        private final android.graphics.Paint softPaint = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);

        void setSoft(android.graphics.Bitmap b, android.graphics.RectF at) { soft = b; softAt = at; invalidateSelf(); }

        NoticeGlass(float radius, float u, int clarity, boolean light) { this.radius = radius; this.u = u; this.clarity = clarity; this.light = light; }

        @Override public void draw(android.graphics.Canvas k) {
            android.graphics.RectF r = new android.graphics.RectF(getBounds());
            pane.reset();
            pane.addRoundRect(r, radius, radius, android.graphics.Path.Direction.CW);
            // the shadow only outside the pane, or it would darken the glass from underneath
            k.save();
            k.clipOutPath(pane);
            paint.setShader(null);
            paint.setColor(0xFF000000);
            paint.setShadowLayer(40 * u, 0, 17 * u, 0x38000000);
            k.drawPath(pane, paint);
            paint.clearShadowLayer();
            k.restore();
            if (soft != null) {   // the page behind, blurred by being small
                k.save();
                k.clipPath(pane);
                k.drawBitmap(soft, null, softAt, softPaint);
                k.restore();
            }
            // nothing behind an overlay can be blurred (but a copy of Sidra's own page can), so the rest is the tint
            paint.setColor(clarity == 2 ? 0xD0283750 : clarity == 1 ? 0x80283750 : 0x38283750);
            k.drawPath(pane, paint);
            // the sheen, falling at 160 degrees
            float dx = 0.342f, dy = 0.94f, half = (r.width() * dx + r.height() * dy) / 2f;
            if (!light) return;
            paint.setColor(0xFFFFFFFF);
            paint.setShader(new android.graphics.LinearGradient(r.centerX() - dx * half, r.centerY() - dy * half,
                    r.centerX() + dx * half, r.centerY() + dy * half,
                    new int[] {0x61FFFFFF, 0x1FFFFFFF, 0x2EFFFFFF}, new float[] {0f, 0.45f, 1f}, android.graphics.Shader.TileMode.CLAMP));
            k.drawPath(pane, paint);
            paint.setShader(null);
            lower.reset();
            pane.offset(0, Math.max(1f, 1.5f * u), lower);
            k.save();
            k.clipPath(pane);
            k.clipOutPath(lower);
            k.drawColor(0x8CFFFFFF);
            k.restore();
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    static GradientDrawable fill(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    /** the glass that holds a photo while the remote is on it: a soft frosted margin all around, no lines */
    static android.graphics.drawable.Drawable hug(float radius) { return fill(0x5CFFFFFF, radius); }

    /**
     * The focus frame of a whole card: a band of frosted glass with a fine edge that catches the light, like the ring around the
     * profile button. (Plain buttons turn white instead.)
     */
    static android.graphics.drawable.Drawable frame(final float radius, final float band) {
        return new android.graphics.drawable.Drawable() {
            private final android.graphics.Paint fill = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG),
                edge = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.RectF r = new android.graphics.RectF();

            @Override protected void onBoundsChange(android.graphics.Rect b) {
                fill.setStyle(android.graphics.Paint.Style.STROKE);
                fill.setStrokeWidth(band);
                fill.setShader(new android.graphics.LinearGradient(b.left, b.top, b.right, b.bottom,
                    new int[] {0x8CFFFFFF, 0x4DFFFFFF, 0x73FFFFFF}, null, android.graphics.Shader.TileMode.CLAMP));
                edge.setStyle(android.graphics.Paint.Style.STROKE);
                edge.setStrokeWidth(Math.max(1.5f, band * 0.2f));
                edge.setShader(new android.graphics.LinearGradient(b.left, b.top, b.right, b.bottom,
                    new int[] {0xF2FFFFFF, 0x66FFFFFF, 0xCCFFFFFF}, null, android.graphics.Shader.TileMode.CLAMP));
            }

            @Override public void draw(android.graphics.Canvas c) {
                float half = band / 2f, thin = edge.getStrokeWidth() / 2f;
                r.set(getBounds()); r.inset(half, half);
                c.drawRoundRect(r, radius - half, radius - half, fill);
                r.set(getBounds()); r.inset(thin, thin);
                c.drawRoundRect(r, radius - thin, radius - thin, edge);
            }

            @Override public void setAlpha(int a) { }
            @Override public void setColorFilter(android.graphics.ColorFilter f) { }
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        };
    }
}
