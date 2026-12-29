package com.sidra.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.Shader;
import android.view.View;

/**
 * The frosted-glass clock of a depth scene: tall digits filled with the scenery behind them (the scene's soft glass texture,
 * laid on the screen's own coordinates so the picture seen through the digits is the picture behind them), a faint rim and a soft
 * sheen from the corner. It sits between the photo and the transparent layer in front. It repaints only when the minute changes.
 * The look is that of Seagey's couch-tv glass clock (MIT): a fill of the photo through the glyphs, a 55% white rim, a 160 degree sheen.
 */
final class GlassClockView extends View {
    private Bitmap glass;
    private DepthScenes.Scene sc;
    private String digits = "", period = "", oldDigits = "", oldPeriod = "";
    private long changedAt;
    private float progress = 1f;
    private static final long CHANGE_MS = 600;
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG), tex = new Paint(Paint.FILTER_BITMAP_FLAG),
        sheen = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG), small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect box = new Rect();
    private final PorterDuffXfermode in = new PorterDuffXfermode(PorterDuff.Mode.SRC_IN), atop = new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP);

    GlassClockView(Context c) {
        super(c);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        for (Paint p : new Paint[] {edge, fill, sheen, rim, small}) {
            p.setTypeface(Fonts.clock(c));
            p.setTextAlign(Paint.Align.LEFT);
        }
        edge.setStyle(Paint.Style.STROKE);
        rim.setStyle(Paint.Style.STROKE);
    }

    private float[] at = {0.5f, 0.17f, 0.27f};

    /** the scene and where its clock stands (see DepthScenes.placed) */
    void scene(DepthScenes.Scene s, float[] place) { sc = s; at = place; invalidate(); }

    private android.graphics.RectF part = new android.graphics.RectF(0, 0, 1, 1);

    /** the glass texture is only the part of the screen the clock can touch (given as parts of the screen) */
    void glass(Bitmap b, android.graphics.RectF zone) { glass = b; part = zone == null ? new android.graphics.RectF(0, 0, 1, 1) : zone; invalidate(); }

    /** the new time; nothing is repainted when it is the one already shown */
    void time(String d, String p) {
        // two places for the hour as for the minutes: the colon stands on the mountain, and "3:53" leaned to one side
        if (d.indexOf(':') == 1) d = (d.charAt(0) >= '\u0660' ? "\u0660" : "0") + d;
        if (d.equals(digits) && p.equals(period)) return;
        oldDigits = digits;
        oldPeriod = period;
        changedAt = digits.isEmpty() || Access.reduced(getContext()) ? 0 : android.os.SystemClock.uptimeMillis();
        digits = d;
        period = p;
        invalidate();
    }

    private final android.graphics.RectF dot = new android.graphics.RectF();
    private float topY, heightY;

    // Every measure is a part of the digits' height, so the time looks the same at any size.
    private static final float GAP = 0.12f, COLON = 0.50f, MIDDLE = 0.47f, ZERO = 0.115f, DOT = 0.052f, UPPER = 0.29f, LOWER = 0.59f;

    /** the time with the same paint everywhere, laid out from the colon outwards: the colon never moves, whatever the digits */
    private void drawTime(Canvas cv, Paint p, float colon, float base) {
        int ci = digits.indexOf(':'), oldColon = oldDigits.indexOf(':');
        String a = digits.substring(0, Math.max(0, ci)), b = digits.substring(ci + 1);
        String oldHours = oldColon >= 0 ? oldDigits.substring(0, oldColon) : "", oldMinutes = oldColon >= 0 ? oldDigits.substring(oldColon + 1) : "";
        drawDigits(cv, p, a, oldHours, colon - heightY * COLON / 2f - groupWidth(a, oldHours), base);
        drawDigits(cv, p, b, oldMinutes, colon + heightY * COLON / 2f, base);
        float r = heightY * DOT;
        for (float f : new float[] {UPPER, LOWER}) {
            dot.set(colon - r, topY + heightY * f - r, colon + r, topY + heightY * f + r);
            cv.drawRoundRect(dot, r * 0.3f, r * 0.3f, p);
        }
    }

    /** the glyph in a place counted from the right ("" when the number is shorter), so 9 turning to 10 keeps its last place and gains one before it */
    private static String at(String number, int fromRight) {
        int i = number.length() - 1 - fromRight;
        return i < 0 ? "" : number.substring(i, i + 1);
    }

    private void drawDigits(Canvas canvas, Paint paint, String next, String old, float x, float y) {
        int places = progress < 1f ? Math.max(next.length(), old.length()) : next.length();
        int alpha = paint.getAlpha();
        float travel = heightY * 0.09f;
        for (int k = places - 1; k >= 0; k--) {
            String glyph = at(next, k), previous = old.isEmpty() || progress >= 1f ? glyph : at(old, k);
            float width = width(glyph, previous), center = x + width / 2f;
            if (previous.equals(glyph)) drawDigit(canvas, paint, glyph, center, y, 0f);
            else {   // the old one is nearly gone before the new one is seen: two digits one over the other cannot be read
                float gone = Math.min(1f, progress / 0.55f), come = Math.max(0f, (progress - 0.40f) / 0.60f);
                if (!previous.isEmpty() && gone < 1f) {
                    paint.setAlpha(Math.round(alpha * (1f - gone)));
                    drawDigit(canvas, paint, previous, center, y, -travel * gone);
                }
                if (!glyph.isEmpty() && come > 0f) {
                    paint.setAlpha(Math.round(alpha * come));
                    drawDigit(canvas, paint, glyph, center, y, travel * (1f - come));
                }
                paint.setAlpha(alpha);
            }
            x += width + (k > 0 ? heightY * GAP * share(glyph, previous) : 0f);
        }
    }

    /** how much of a place is there: whole, or part of it while a digit is being added or taken away */
    private float share(String glyph, String previous) {
        return (glyph.isEmpty() ? 0f : progress) + (previous.isEmpty() ? 0f : 1f - progress);
    }

    /** the Arabic zero is a dot: the font sets it low, beside the lower dot of the colon, where "10:" read as "1.:"; here it stands at the middle of the line, and larger */
    private void drawDigit(Canvas canvas, Paint paint, String glyph, float center, float y, float shift) {
        if (glyph.equals("\u0660")) canvas.drawCircle(center, topY + heightY * MIDDLE + shift, heightY * ZERO, paint);
        else canvas.drawText(glyph, center - inkCenter(glyph), y + shift, paint);
    }

    /** am/pm. Each letter keeps the place its own width gives it: placed by the new letter's width, the leaving one jumped against the digits */
    private void drawGlyph(Canvas canvas, Paint paint, String next, String old, float x, float y) {
        if (progress >= 1f || next.equals(old)) {
            canvas.drawText(next, x, y, paint);
            return;
        }
        int alpha = paint.getAlpha();
        float travel = heightY * 0.05f, gone = Math.min(1f, progress / 0.55f), come = Math.max(0f, (progress - 0.40f) / 0.60f);
        boolean arabic = !next.isEmpty() && next.charAt(0) >= 0x0600;   // on the left of the number, so it is the right edge that stays
        if (!old.isEmpty() && gone < 1f) {
            paint.setAlpha(Math.round(alpha * (1f - gone)));
            canvas.drawText(old, arabic ? x + paint.measureText(next) - paint.measureText(old) : x, y - travel * gone, paint);
        }
        if (come > 0f) {
            paint.setAlpha(Math.round(alpha * come));
            canvas.drawText(next, x, y + travel * (1f - come), paint);
        }
        paint.setAlpha(alpha);
    }


    private final Rect ink = new Rect();

    private float inkCenter(String glyph) {
        fill.getTextBounds(glyph, 0, glyph.length(), ink);
        return ink.exactCenterX();
    }

    private float inkWidth(String glyph) {
        if (glyph.isEmpty()) return 0f;
        if (glyph.equals("\u0660")) return heightY * 0.25f;
        fill.getTextBounds(glyph, 0, glyph.length(), ink);
        return Math.max(heightY * 0.15f, ink.width());
    }

    /** what a digit takes; while it changes, half-way between the two, so its neighbours slide rather than jump */
    private float width(String glyph, String previous) {
        float w = inkWidth(glyph);
        return progress < 1f && !glyph.equals(previous) ? progress * w + (1 - progress) * inkWidth(previous) : w;
    }

    private float groupWidth(String next, String old) {
        int places = progress < 1f ? Math.max(next.length(), old.length()) : next.length();
        float sum = 0;
        for (int k = places - 1; k >= 0; k--) {
            String glyph = at(next, k), previous = old.isEmpty() || progress >= 1f ? glyph : at(old, k);
            sum += width(glyph, previous) + (k > 0 ? heightY * GAP * share(glyph, previous) : 0f);
        }
        return sum;
    }

    private void drawPeriod(Canvas cv, Paint p, float x, float base, float psize, float size) {
        if (period.isEmpty()) return;
        p.setTextSize(psize);
        drawGlyph(cv, p, period, oldPeriod, x, base);
        p.setTextSize(size);
    }

    @Override protected void onDraw(Canvas cv) {
        if (sc == null || glass == null || digits.isEmpty()) return;
        float elapsed = changedAt == 0 ? 1f : Math.min(1f,
                (android.os.SystemClock.uptimeMillis() - changedAt) / (float) CHANGE_MS);
        progress = elapsed * elapsed * (3f - 2f * elapsed);
        if (elapsed < 1f) postInvalidateOnAnimation();
        android.graphics.RectF photo = DepthScenes.cover(getWidth(), getHeight());   // everything is measured on the picture, so clock and mountain cannot part
        int w = Math.round(photo.width()), h = Math.round(photo.height());
        int whole = cv.save();
        cv.translate(photo.left, photo.top);
        float cx = at[0] * w, top = at[1] * h, dh = at[2] * h;
        // the size that gives the digits their height
        fill.setTextSize(100);
        fill.setTextScaleX(sc.wide);
        fill.setLetterSpacing(-0.02f);
        fill.getTextBounds("8", 0, 1, box);
        float k = dh / box.height(), size = 100 * k;
        for (Paint p : new Paint[] {edge, fill, sheen, rim}) {
            p.setTextSize(size);
            p.setTextScaleX(sc.wide);
            p.setLetterSpacing(-0.02f);
        }
        float base = top - box.top * k;   // the baseline that puts the top of the digits at `top`
        topY = top;
        heightY = dh;
        int ci = digits.indexOf(':'), oldCi = oldDigits.indexOf(':');
        float left = cx - dh * COLON / 2f - groupWidth(digits.substring(0, Math.max(0, ci)), oldCi >= 0 ? oldDigits.substring(0, oldCi) : "");
        float right = cx + dh * COLON / 2f + groupWidth(digits.substring(ci + 1), oldCi >= 0 ? oldDigits.substring(oldCi + 1) : "");
        float bottom = top + dh;
        float line = Math.max(1.5f, h / 700f);
        // am/pm: drawn exactly like the digits (same paints, same widening, same glass, same rim), only smaller, level with their middle, clear of the scenery;
        // in Arabic it reads after the number, so it stands on the left, in English on the right
        final boolean arabic = !period.isEmpty() && period.charAt(0) >= 0x0600;
        final float psize = size * (arabic ? 0.30f : 0.26f);
        float px = 0, lx = left, rx = right, pbase = base;
        if (!period.isEmpty()) {
            Paint m = fill;
            m.setTextSize(psize);
            float pw = m.measureText(period);
            m.getTextBounds(period, 0, period.length(), ink);
            pbase = top + dh * MIDDLE - ink.exactCenterY();   // level with the middle of the digits
            m.setTextSize(size);
            px = arabic ? left - dh * 0.14f - pw : right + dh * 0.14f;
            lx = Math.min(left, px);
            rx = Math.max(right, px + pw);
            if (progress < 1f) {   // the leaving letter may be the wider one: the glass must reach it too
                lx -= psize;
                rx += psize;
            }
        }

        final float low = bottom + (period.isEmpty() ? 0f : psize * 0.6f);   // the tail of the letter hangs under the digits' baseline: the glass fill must reach it too
        edge.setStrokeWidth(line * 5);
        edge.setColor(0x29000000);
        drawTime(cv, edge, cx, base);
        drawPeriod(cv, edge, px, pbase, psize, size);

        // the digits filled with the scenery behind them
        int layer = cv.saveLayer(lx - line * 10, top - line * 10, rx + line * 10, low + line * 10, null);
        fill.setColor(0xFFFFFFFF);
        fill.setXfermode(null);
        drawTime(cv, fill, cx, base);
        drawPeriod(cv, fill, px, pbase, psize, size);
        ColorMatrix m = new ColorMatrix();
        m.setSaturation(sc.sat);
        ColorMatrix b = new ColorMatrix();
        b.setScale(sc.bright, sc.bright, sc.bright, 1f);
        m.postConcat(b);
        tex.setColorFilter(new ColorMatrixColorFilter(m));
        tex.setAlpha(Math.round(255 * sc.fill));
        tex.setXfermode(in);
        cv.drawBitmap(glass, null, new Rect(Math.round(part.left * w), Math.round(part.top * h), Math.round(part.right * w), Math.round(part.bottom * h)), tex);
        sheen.setXfermode(atop);
        sheen.setShader(new LinearGradient(left, top, right, bottom, new int[] {0x8CFFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x38FFFFFF}, new float[] {0f, 0.38f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        sheen.setStyle(Paint.Style.FILL);
        cv.drawRect(lx - line * 10, top - line * 10, rx + line * 10, low + line * 10, sheen);
        cv.restoreToCount(layer);

        // the rim: a faint fill and a fine line round every digit
        rim.setStyle(Paint.Style.FILL);
        rim.setColor((sc.rim & 0x00FFFFFF) | 0x1A000000);
        drawTime(cv, rim, cx, base);
        drawPeriod(cv, rim, px, pbase, psize, size);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(line);
        rim.setColor((sc.rim & 0x00FFFFFF) | (Math.round(255 * sc.rimA) << 24));
        drawTime(cv, rim, cx, base);
        drawPeriod(cv, rim, px, pbase, psize, size);
        cv.restoreToCount(whole);
    }
}
