package com.sidra.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.FrameLayout;

/** The look every page of the settings shares: the blurred photo under a blue wash, glass pills, and white for what has the focus. */
final class SettingsLook {
    private SettingsLook() { }

    static final int INK = 0xFF1D1D1F, INK_SUB = 0xFF6E6E73, GLASS = 0x24FFFFFF;

    /** puts the page's background in; call it before adding anything else */
    static void background(Context c, FrameLayout root) {
        final Backdrop bd = new Backdrop(c, 10 * 60_000L);
        bd.setAlpha(0f);
        root.addView(bd, new FrameLayout.LayoutParams(1, 1));
        root.addView(new BlurBg(c, bd), new FrameLayout.LayoutParams(-1, -1));
    }

    static GradientDrawable pill(boolean focus, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(radius);
        g.setColor(focus ? 0xFFFFFFFF : GLASS);
        return g;
    }

    /** a glass card: clear with a lit edge, solid white when it has the focus */
    static void card(GlassCard g, boolean focus) {
        g.photo = false;
        g.solid = focus;
        g.tintColor = focus ? 0xFFFFFFFF : GLASS;
        g.lift(focus);
        g.invalidate();
    }

    /** the photo, blurred (APL's frosted look), under a blue wash */
    private static final class BlurBg extends View {
        private final Backdrop bd;
        private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG), wash = new Paint();
        private final Rect dst = new Rect();

        BlurBg(Context c, Backdrop bd) { super(c); this.bd = bd; setWillNotDraw(false); bd.watch(this); }

        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); bd.start(); }
        @Override protected void onDetachedFromWindow() { bd.stop(); bd.unwatch(this); super.onDetachedFromWindow(); }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            wash.setShader(new LinearGradient(0, 0, w * 0.45f, h, 0x9E2454A8, 0xD10A1A42, Shader.TileMode.CLAMP));
        }

        @Override protected void onDraw(Canvas cv) {
            int w = getWidth(), h = getHeight();
            dst.set(0, 0, w, h);
            cv.drawColor(0xFF0A1A42);
            if (bd.blurOld != null) { p.setAlpha(255); cv.drawBitmap(bd.blurOld, null, dst, p); }
            if (bd.blurNew != null) { p.setAlpha(Math.round(255 * bd.blurMix)); cv.drawBitmap(bd.blurNew, null, dst, p); }
            cv.drawRect(0, 0, w, h, wash);
        }
    }
}
