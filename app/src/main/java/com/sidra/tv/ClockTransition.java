package com.sidra.tv;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.TextView;

/** On ordinary digital clocks, only characters that changed are drawn twice. */
final class ClockTransition {
    private ClockTransition() { }

    static void update(TextView clock, CharSequence next) {
        // a glyph drawn on its own counts as a neutral mark to Android's bidi, which moved a changed
        // Arabic digit to the other end of the time: digits are pinned left to right
        if (next.toString().chars().noneMatch(Character::isLetter))
            next = new android.text.SpannableStringBuilder("\u202D").append(next);
        String previous = clock.getText().toString();
        if (previous.contentEquals(next)) return;
        if (previous.length() != next.length() || !clock.isShown() || !clock.isAttachedToWindow()
                || Access.reduced(clock.getContext())) {
            clock.setText(next);
            return;
        }
        SpannableString animated = new SpannableString(next);
        float[] progress = {0f};
        for (int i = 0; i < next.length(); i++) {
            if (previous.charAt(i) == next.charAt(i)) continue;
            animated.setSpan(new ChangingGlyph(previous.substring(i, i + 1), progress), i, i + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        clock.setText(animated);
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(600);
        animator.setInterpolator(new AccelerateDecelerateInterpolator());
        animator.addUpdateListener(animation -> {
            progress[0] = (float) animation.getAnimatedValue();
            clock.invalidate();
        });
        animator.start();
    }

    private static final class ChangingGlyph extends ReplacementSpan {
        private final String old;
        private final float[] progress;

        ChangingGlyph(String old, float[] progress) {
            this.old = old;
            this.progress = progress;
        }

        @Override public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt metrics) {
            return (int) Math.ceil(paint.measureText(text, start, end));
        }

        @Override public void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top,
                int y, int bottom, Paint paint) {
            float t = progress[0];
            int alpha = paint.getAlpha();
            float travel = paint.getTextSize() * 0.055f;
            paint.setAlpha(Math.round(alpha * Math.max(0f, 1f - t / 0.72f)));
            canvas.drawText(old, x, y - travel * t, paint);
            paint.setAlpha(Math.round(alpha * Math.max(0f, (t - 0.14f) / 0.86f)));
            canvas.drawText(text, start, end, x, y + travel * (1f - t), paint);
            paint.setAlpha(alpha);
        }
    }
}
