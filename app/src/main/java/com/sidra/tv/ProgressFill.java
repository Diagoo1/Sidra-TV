package com.sidra.tv;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** A soft green that fills a pill row from its starting side as something downloads. It glides between the steps. */
class ProgressFill extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path pill = new Path();
    private final RectF rect = new RectF();
    private final float radius;
    private final boolean fromRight;
    private float shown;
    private ValueAnimator glide;

    ProgressFill(float radiusPx, boolean fromRight) {
        radius = radiusPx;
        this.fromRight = fromRight;
        paint.setColor(0x7334C759);
    }

    /** 0..1 */
    void to(float target) {
        if (glide != null) glide.cancel();
        glide = ValueAnimator.ofFloat(shown, Math.max(0f, Math.min(1f, target)));
        glide.setDuration(350);
        glide.addUpdateListener(a -> { shown = (float) a.getAnimatedValue(); invalidateSelf(); });
        glide.start();
    }

    @Override
    public void draw(Canvas cv) {
        if (shown <= 0f) return;
        rect.set(getBounds());
        pill.reset();
        pill.addRoundRect(rect, radius, radius, Path.Direction.CW);
        int save = cv.save();
        cv.clipPath(pill);
        float w = rect.width() * shown;
        if (fromRight) cv.drawRect(rect.right - w, rect.top, rect.right, rect.bottom, paint);
        else cv.drawRect(rect.left, rect.top, rect.left + w, rect.bottom, paint);
        cv.restoreToCount(save);
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
