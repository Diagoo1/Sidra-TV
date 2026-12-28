package com.sidra.tv;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.TextView;

/** On ordinary digital clocks, only characters that changed are drawn twice. */
final class ClockTransition {
    private ClockTransition() { }

    static void update(TextView clock, CharSequence next) {
        // a glyph drawn on its own counts as a neutral mark to Android's bidi, which moved a changed
        // Arabic digit to the other end of the time: digits are pinned left to right
        next = pinned(clock, next);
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
            animated.setSpan(new ChangingGlyph(clock, previous.substring(i, i + 1), progress), i, i + 1,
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
        final CharSequence still = next;
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                if (clock.getText().toString().contentEquals(still)) clock.setText(still);   // plain text again, nothing left drawn
            }
        });
        animator.start();
    }

    /** the digits and their colon read left to right whatever follows them; an am/pm letter keeps its own side */
    private static CharSequence pinned(TextView clock, CharSequence next) {
        String s = next.toString();
        int end = 0;
        while (end < s.length() && (Character.isDigit(s.charAt(end)) || s.charAt(end) == ':')) end++;
        if (end == 0) return next;   // the am/pm letter in a view of its own
        android.text.SpannableStringBuilder out = new android.text.SpannableStringBuilder(next);
        if (end < s.length()) {
            boolean rtl = s.chars().anyMatch(ch -> Character.getDirectionality(ch) == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC);
            clock.setTextDirection(rtl ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_LTR);   // the pinning marks must not decide this
            out.insert(end, "\u202C");
        }
        out.insert(0, "\u202D");
        return out;
    }

    private static final class ChangingGlyph extends ReplacementSpan {
        private final String old;
        private final float[] progress;
        private final TextView clock;

        ChangingGlyph(TextView clock, String old, float[] progress) {
            this.clock = clock;
            this.old = old;
            this.progress = progress;
        }

        @Override public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt metrics) {
            return (int) Math.ceil(paint.measureText(text, start, end));
        }

        /** a shadow does not fade with its glyph: fade it too, or a dark ghost of the digit stays behind */
        private boolean fade(Paint paint, int alpha, float part) {
            paint.setAlpha(Math.round(alpha * part));
            int shade = clock.getShadowColor();
            if (clock.getShadowRadius() > 0f)
                paint.setShadowLayer(clock.getShadowRadius(), clock.getShadowDx(), clock.getShadowDy(),
                        (shade & 0x00FFFFFF) | Math.round((shade >>> 24) * part) << 24);
            return part > 0f;
        }

        @Override public void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top,
                int y, int bottom, Paint paint) {
            float t = progress[0];
            int alpha = paint.getAlpha();
            float travel = paint.getTextSize() * 0.055f;
            float out = Math.max(0f, 1f - t / 0.72f), in = Math.max(0f, (t - 0.14f) / 0.86f);
            if (fade(paint, alpha, out)) canvas.drawText(old, x, y - travel * t, paint);
            if (fade(paint, alpha, in)) canvas.drawText(text, start, end, x, y + travel * (1f - t), paint);
            fade(paint, alpha, 1f);
        }
    }
}
