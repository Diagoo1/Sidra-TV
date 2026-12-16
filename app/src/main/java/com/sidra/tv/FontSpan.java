package com.sidra.tv;

import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.style.MetricAffectingSpan;

/** a piece of text in its own typeface: the ayah brackets, which the Quran font does not have, in the application typeface */
final class FontSpan extends MetricAffectingSpan {
    private final Typeface face;

    FontSpan(Typeface face) { this.face = face; }

    @Override public void updateDrawState(TextPaint p) { p.setTypeface(face); }
    @Override public void updateMeasureState(TextPaint p) { p.setTypeface(face); }
}
