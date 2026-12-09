package com.sidra.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Rect;
import android.widget.LinearLayout;

/**
 * A frosted-glass panel: the blurred photo that is behind it (cut from the same place on the screen), a light tint, a hairline edge.
 * The blur is made once per photo, so a card costs one bitmap draw and nothing else.
 */
class GlassCard extends LinearLayout {
    private final Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG), pic = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Path clip = new Path();
    private final RectF rect = new RectF();
    private final Rect src = new Rect(), dst = new Rect();
    private final int[] at = new int[2];
    private final float radius;
    Backdrop source;
    int tintColor = 0x4D000000;

    GlassCard(Context c, float radiusPx) {
        super(c);
        radius = radiusPx;
        setWillNotDraw(false);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(Math.max(1f, radiusPx / 14f));
        edge.setColor(0x40FFFFFF);
    }

    @Override
    protected void onAttachedToWindow() { super.onAttachedToWindow(); if (source != null) source.watch(this); }

    @Override
    protected void onDetachedFromWindow() { if (source != null) source.unwatch(this); super.onDetachedFromWindow(); }

    @Override
    protected void dispatchDraw(Canvas cv) {
        int w = getWidth(), h = getHeight();
        rect.set(0, 0, w, h);
        clip.reset();
        clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
        int save = cv.save();
        cv.clipPath(clip);
        if (source != null) {
            getLocationOnScreen(at);
            int sw = getResources().getDisplayMetrics().widthPixels, sh = getResources().getDisplayMetrics().heightPixels;
            paintBlur(cv, source.blurOld, 255, at[0], at[1], w, h, sw, sh);
            paintBlur(cv, source.blurNew, Math.round(255 * source.blurMix), at[0], at[1], w, h, sw, sh);
        }
        tint.setColor(tintColor);
        cv.drawRect(rect, tint);
        cv.restoreToCount(save);
        cv.drawRoundRect(rect, radius, radius, edge);
        super.dispatchDraw(cv);
    }

    private void paintBlur(Canvas cv, Bitmap b, int alpha, int x, int y, int w, int h, int sw, int sh) {
        if (b == null || alpha <= 0) return;
        float kx = b.getWidth() / (float) sw, ky = b.getHeight() / (float) sh;
        src.set(Math.max(0, Math.round(x * kx)), Math.max(0, Math.round(y * ky)), Math.min(b.getWidth(), Math.round((x + w) * kx) + 1), Math.min(b.getHeight(), Math.round((y + h) * ky) + 1));
        dst.set(0, 0, w, h);
        pic.setAlpha(alpha);
        cv.drawBitmap(b, src, dst, pic);
    }
}
