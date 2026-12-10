package com.sidra.tv;

import android.content.Context;
import android.graphics.Bitmap;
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
    static BlurBg background(Context c, FrameLayout root) {
        final Backdrop bd = new Backdrop(c, 10 * 60_000L);
        bd.setAlpha(0f);
        root.addView(bd, new FrameLayout.LayoutParams(1, 1));
        BlurBg bg = new BlurBg(c, bd);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));
        return bg;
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
    static final class BlurBg extends View {
        private final Backdrop bd;
        private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG), wash = new Paint();
        private final Rect dst = new Rect();

        BlurBg(Context c, Backdrop bd) { super(c); this.bd = bd; setWillNotDraw(false); bd.watch(this); }

        /** the photo behind this page, for a panel of glass laid over it */
        Backdrop photo() { return bd; }

        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); bd.start(); }
        @Override protected void onDetachedFromWindow() { bd.stop(); bd.unwatch(this); super.onDetachedFromWindow(); }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            wash.setShader(new LinearGradient(0, 0, w * 0.45f, h, 0x9E2454A8, 0xD10A1A42, Shader.TileMode.CLAMP));
        }

        /** keep the finished background as one small picture: for a screen that redraws sixty times a second over it */
        boolean keep;
        private Bitmap kept, keptOld, keptNew;
        private float keptMix;
        private int from, to;   // columns hidden behind something solid, not worth painting
        private final Rect part = new Rect();

        void hidden(int left, int right) {
            if (left == from && right == to) return;
            from = left;
            to = right;
            invalidate();
        }

        @Override protected void onDraw(Canvas cv) {
            int w = getWidth(), h = getHeight();
            if (!keep || w == 0) {
                paint(cv, w, h);
                return;
            }
            if (kept == null || keptOld != bd.blurOld || keptNew != bd.blurNew || keptMix != bd.blurMix) {
                if (kept == null) kept = Bitmap.createBitmap(w / 4, h / 4, Bitmap.Config.ARGB_8888);
                Canvas k = new Canvas(kept);
                k.scale(kept.getWidth() / (float) w, kept.getHeight() / (float) h);
                paint(k, w, h);
                keptOld = bd.blurOld;
                keptNew = bd.blurNew;
                keptMix = bd.blurMix;
            }
            if (to <= from) {
                piece(cv, 0, w, w, h);
                return;
            }
            piece(cv, 0, from, w, h);
            piece(cv, to, w, w, h);
        }

        private void piece(Canvas cv, int left, int right, int w, int h) {
            float k = kept.getWidth() / (float) w;
            part.set((int) (left * k), 0, (int) Math.ceil(right * k), kept.getHeight());
            dst.set(Math.round(part.left / k), 0, Math.round(part.right / k), h);
            p.setAlpha(255);
            cv.drawBitmap(kept, part, dst, p);
        }

        private void paint(Canvas cv, int w, int h) {
            dst.set(0, 0, w, h);
            cv.drawColor(0xFF0A1A42);
            if (bd.blurOld != null) { p.setAlpha(255); cv.drawBitmap(bd.blurOld, null, dst, p); }
            if (bd.blurNew != null) { p.setAlpha(Math.round(255 * bd.blurMix)); cv.drawBitmap(bd.blurNew, null, dst, p); }
            cv.drawRect(0, 0, w, h, wash);
            level(cv);
        }

        private Bitmap seenOld, seenNew;
        private float lumaOld, lumaNew;

        /** whatever the photo, the page lands on the same middle tone, so dark glass and dark pictures still stand out on it */
        private void level(Canvas cv) {
            if (bd.blurOld != seenOld) { seenOld = bd.blurOld; lumaOld = luma(seenOld); }
            if (bd.blurNew != seenNew) { seenNew = bd.blurNew; lumaNew = luma(seenNew); }
            float l = seenNew == null ? lumaOld : lumaOld + (lumaNew - lumaOld) * bd.blurMix;
            if (l < 0.40f) cv.drawColor((Math.round(Math.min(1f, (0.40f - l) / 0.30f) * 0x38) << 24) | 0x7EA2E0);   // a dim photo: lift
            else if (l > 0.50f) cv.drawColor((Math.round(Math.min(1f, (l - 0.50f) / 0.30f) * 0x70) << 24) | 0x061230);   // a bright one: calm down
        }

        private static float luma(Bitmap b) {
            if (b == null) return 0.45f;
            float sum = 0;
            for (int i = 0; i < 8; i++) for (int j = 0; j < 5; j++) {
                int px = b.getPixel((2 * i + 1) * b.getWidth() / 16, (2 * j + 1) * b.getHeight() / 10);
                sum += (0.2126f * ((px >> 16) & 255) + 0.7152f * ((px >> 8) & 255) + 0.0722f * (px & 255)) / 255f;
            }
            return sum / 40f;
        }
    }
}
