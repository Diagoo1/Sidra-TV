package com.sidra.tv;

import android.graphics.drawable.GradientDrawable;

/** The one look of the app: charcoal glass, gold light. No themes. */
final class Glass {
    private Glass() { }

    static final int GOLD = 0xFFD9B25F;
    static final int TEXT = 0xFFF5F1E8;
    static final int SUB = 0xB3F5F1E8;

    /** a dark translucent panel with a hairline edge */
    static GradientDrawable panel(float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x66100E0A);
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
}
