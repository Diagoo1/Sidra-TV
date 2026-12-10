package com.sidra.tv;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.text.Layout;
import android.view.animation.LinearInterpolator;
import android.widget.TextView;

/**
 * Words that appear as if being written: line after line, from the side the language starts on.
 * The whole text is laid out at once and only uncovered, so Arabic letters stay joined, nothing moves and nothing is measured again.
 */
final class WritingText extends TextView {
    private final Path shown = new Path();
    private ValueAnimator pen;
    private float progress = 1f;

    WritingText(Context c) { super(c); }

    /** @param delayMs a short wait before the first letter */
    void write(long delayMs) {
        if (pen != null) pen.cancel();
        if (getWindowToken() == null) { progress = 1f; invalidate(); return; }
        progress = 0f;
        invalidate();
        pen = ValueAnimator.ofFloat(0f, 1f);
        pen.setStartDelay(delayMs);
        pen.setDuration(Math.max(600, Math.min(1500, getText().length() * 10L)));
        pen.setInterpolator(new LinearInterpolator());
        pen.addUpdateListener(a -> { progress = (float) a.getAnimatedValue(); invalidate(); });
        pen.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (pen != null) pen.cancel();
        progress = 1f;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        Layout l = getLayout();
        if (progress >= 1f || l == null) { super.onDraw(c); return; }
        float total = 0;
        for (int i = 0; i < l.getLineCount(); i++) total += l.getLineWidth(i);
        float left = total * progress;
        float x = getCompoundPaddingLeft(), y = getBaseline() - l.getLineBaseline(0);
        float spare = getTextSize() / 2;   // room for the marks and shadows that reach past a line's edges
        shown.rewind();
        for (int i = 0; i < l.getLineCount() && left > 0; i++) {
            float w = l.getLineWidth(i), from = l.getLineLeft(i), to = l.getLineRight(i);
            if (left < w) {
                if (l.getParagraphDirection(i) == Layout.DIR_RIGHT_TO_LEFT) from = to - left;
                else to = from + left;
            } else { from -= spare; to += spare; }
            shown.addRect(x + from, y + l.getLineTop(i), x + to, y + l.getLineBottom(i), Path.Direction.CW);
            left -= w;
        }
        int save = c.save();
        c.clipPath(shown);
        super.onDraw(c);
        c.restoreToCount(save);
    }
}
