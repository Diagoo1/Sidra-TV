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
        int[] t = TONES[theme(c)];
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
