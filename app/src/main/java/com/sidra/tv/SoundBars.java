package com.sidra.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

/** Four bars that dance while sound plays and lie still when it is paused. It redraws only while it is on screen and moving. */
final class SoundBars extends View {
    private static final float[] SPEED = {0.0071f, 0.0103f, 0.0089f, 0.0063f};
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean moving = true;

    SoundBars(Context c) {
        super(c);
        p.setColor(0xFFFFFFFF);
    }

    void setMoving(boolean m) { moving = m; invalidate(); }

    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight(), bar = w / 7f;
        long t = SystemClock.uptimeMillis();
        for (int i = 0; i < 4; i++) {
            float k = moving ? 0.25f + 0.75f * (float) Math.abs(Math.sin(t * SPEED[i] * 0.6f + i * 1.7f)) : 0.22f;
            float x = i * bar * 2f;
            cv.drawRoundRect(x, h - h * k, x + bar, h, bar / 2f, bar / 2f, p);
        }
        if (moving && isShown()) postInvalidateDelayed(Motion.next(66));
    }

    @Override
    public void onVisibilityAggregated(boolean visible) { super.onVisibilityAggregated(visible); if (visible) invalidate(); }
}
