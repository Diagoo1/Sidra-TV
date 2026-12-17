package com.sidra.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

/** The ibtihalat player's bars: they move while something plays and rest when it is paused. */
final class EqBars extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int bars;

    EqBars(Context c, int bars, int colour) {
        super(c);
        this.bars = bars;
        p.setColor(colour);
    }

    @Override protected void onDraw(Canvas c) {
        boolean moving = IbtihalPlayer.active() ? !IbtihalPlayer.paused && IbtihalPlayer.ready : QuranPlayer.active() && !QuranPlayer.paused;
        float step = getWidth() / (float) bars, w = step * 0.55f, h = getHeight();
        double now = SystemClock.uptimeMillis() / 1000.0;
        for (int i = 0; i < bars; i++) {
            double wave = Math.abs(Math.sin(now * (2.1 + (i * 7 % 5) * 0.6) + i * 1.7));
            float tall = moving ? (float) (h * (0.18 + 0.82 * wave)) : h * 0.14f;
            c.drawRoundRect(i * step, (h - tall) / 2, i * step + w, (h + tall) / 2, w / 2, w / 2, p);
        }
        if (isShown()) postInvalidateDelayed(moving ? 60 : 500);   // gently: this television is a small one
    }
}
