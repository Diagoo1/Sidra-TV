package com.sidra.tv;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.PathInterpolator;

/** An on/off mark: a circle that takes a drawn tick, with a gentle ease. */
final class ToggleView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float at;

    /** @param slide true when the person has just changed it: the tick draws (or goes) instead of just being there */
    ToggleView(Context c, boolean on, boolean slide) {
        super(c);
        at = on ? 1f : 0f;
        if (!slide) return;
        at = 1f - at;
        ValueAnimator a = ValueAnimator.ofFloat(at, on ? 1f : 0f);
        a.setDuration(360);
        a.setStartDelay(30);
        a.setInterpolator(new PathInterpolator(0.3f, 1.25f, 0.4f, 1f));
        a.addUpdateListener(v -> { at = (Float) v.getAnimatedValue(); invalidate(); });
        a.start();
    }

    /** an empty ring when off; on, it fills and a tick draws itself in */
    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), k = Math.max(0f, Math.min(1f, at));
        int ink = 0xFFFFFF;
        boolean ar = L.ar(getContext());
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        float r = h * 0.45f, cx = ar ? r + 2 : w - r - 2, cy = h / 2, line = h * 0.07f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(line);
        paint.setColor(((int) (0x73 * (1 - k)) << 24) | ink);
        c.drawCircle(cx, cy, r - line / 2, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(((int) (255 * k) << 24) | ink);
        c.drawCircle(cx, cy, r * (0.6f + 0.4f * k), paint);
        if (k <= 0.01f) return;
        android.graphics.Path tick = new android.graphics.Path();
        tick.moveTo(cx - r * 0.46f, cy + r * 0.02f);
        tick.lineTo(cx - r * 0.14f, cy + r * 0.34f);
        tick.lineTo(cx + r * 0.46f, cy - r * 0.32f);
        android.graphics.PathMeasure m = new android.graphics.PathMeasure(tick, false);
        android.graphics.Path part = new android.graphics.Path();
        m.getSegment(0, m.getLength() * k, part, true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(h * 0.095f);
        paint.setColor(0xFF1D2A4A);
        c.drawPath(part, paint);
    }
}
