package com.sidra.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

/** How sound and light fall during a sleep session: full for the first part, then a smooth slide down to nothing. */
final class SleepCurve extends View {
    private static final float HOLD = 0.3f;   // the share of the session before anything starts to fade

    /** 1 = as loud and bright as at the start, 0 = silent and dark; p is how far through the session, 0..1 */
    static float level(float p) {
        if (p <= HOLD) return 1f;
        if (p >= 1f) return 0f;
        return (float) (0.5 * (1 + Math.cos(Math.PI * (p - HOLD) / (1 - HOLD))));
    }

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), area = new Paint(Paint.ANTI_ALIAS_FLAG), base = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path stroke = new Path(), fill = new Path();
    private float at = -1;   // where the session is now; -1 before it starts

    SleepCurve(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setColor(0xFFD9C39A);
        base.setColor(0x4DFFFFFF);
        dot.setColor(0xFFD9C39A);
    }

    void progress(float p) { at = p; invalidate(); }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float r = h * 0.06f, left = r, right = w - r, top = r, bottom = h - r;
        stroke.reset();
        for (int i = 0; i <= 100; i++) {
            float p = i / 100f, x = left + (right - left) * p, y = bottom - (bottom - top) * level(p);
            if (i == 0) stroke.moveTo(x, y); else stroke.lineTo(x, y);
        }
        fill.set(stroke);
        fill.lineTo(right, bottom);
        fill.lineTo(left, bottom);
        fill.close();
        area.setShader(new LinearGradient(0, top, 0, bottom, 0x55D9C39A, 0x05D9C39A, Shader.TileMode.CLAMP));
        line.setStrokeWidth(Math.max(3f, h * 0.025f));
        base.setStrokeWidth(Math.max(1f, h * 0.008f));
    }

    @Override
    protected void onDraw(Canvas c) {
        float h = getHeight(), r = h * 0.06f, left = r, right = getWidth() - r, top = r, bottom = h - r;
        c.drawPath(fill, area);
        c.drawLine(left, bottom, right, bottom, base);
        c.drawPath(stroke, line);
        if (at < 0) {
            c.drawCircle(left, top, r, dot);
            c.drawCircle(right, bottom, r, dot);
        } else {
            float p = Math.min(1f, at);
            c.drawCircle(left + (right - left) * p, bottom - (bottom - top) * level(p), r, dot);
        }
    }
}
