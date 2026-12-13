package com.sidra.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import java.util.Calendar;

/** The screen saver's moving part: an analog dial with a sweeping seconds hand, or a thin line that fills once a minute under the digits. */
final class ClockFace extends View {
    private final boolean dial;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Calendar now = Calendar.getInstance();
    private final Runnable tick = this::invalidate;

    /** how often the hands move; the home asks for once a second, to stay light */
    long every = 50;
    /** what the dial is painted with, under the marks */
    int face = 0x26FFFFFF;

    ClockFace(Context c, boolean dial) {
        super(c);
        this.dial = dial;
        p.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    protected void onDraw(Canvas c) {
        now.setTimeInMillis(System.currentTimeMillis());
        float seconds = now.get(Calendar.SECOND) + now.get(Calendar.MILLISECOND) / 1000f;
        float w = getWidth(), h = getHeight();
        if (!dial) {
            p.setStrokeWidth(h);
            p.setColor(0x33FFFFFF);
            c.drawLine(h / 2, h / 2, w - h / 2, h / 2, p);
            p.setColor(Glass.GOLD);
            c.drawLine(h / 2, h / 2, h / 2 + (w - h) * seconds / 60f, h / 2, p);
        } else {
            float r = Math.min(w, h) / 2f, x = w / 2f, y = h / 2f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(face);
            c.drawCircle(x, y, r - 2, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(r * 0.012f);
            p.setColor(0x66FFFFFF);
            c.drawCircle(x, y, r - 2, p);
            for (int i = 0; i < 60; i++) {
                boolean hour = i % 5 == 0;
                p.setStrokeWidth(r * (hour ? 0.022f : 0.008f));
                p.setColor(hour ? 0xF0FFFFFF : 0x66FFFFFF);
                hand(c, x, y, i / 60f, r * (hour ? 0.80f : 0.86f), r * 0.90f);
            }
            float minutes = now.get(Calendar.MINUTE) + seconds / 60f;
            p.setColor(0xFFFFFFFF);
            p.setStrokeWidth(r * 0.05f);
            hand(c, x, y, (now.get(Calendar.HOUR) + minutes / 60f) / 12f, -r * 0.06f, r * 0.50f);
            p.setStrokeWidth(r * 0.032f);
            hand(c, x, y, minutes / 60f, -r * 0.08f, r * 0.74f);
            p.setColor(Glass.GOLD);
            p.setStrokeWidth(r * 0.012f);
            hand(c, x, y, seconds / 60f, -r * 0.16f, r * 0.84f);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(x, y, r * 0.04f, p);
        }
        removeCallbacks(tick);
        postDelayed(tick, dial ? every : 200);   // 20 a second is smooth for a hand, and light enough for a small TV
    }

    /** a stroke along the direction of a turn (0 is twelve o'clock), between two distances from the middle */
    private void hand(Canvas c, float x, float y, float turn, float from, float to) {
        double a = turn * 2 * Math.PI;
        float sin = (float) Math.sin(a), cos = (float) Math.cos(a);
        c.drawLine(x + sin * from, y - cos * from, x + sin * to, y - cos * to, p);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        super.onDetachedFromWindow();
    }
}
