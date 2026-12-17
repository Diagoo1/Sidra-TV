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
        if (d.equals(digits) && p.equals(period)) return;
        oldDigits = digits;
        oldPeriod = period;
        changedAt = digits.isEmpty() || Access.reduced(getContext()) ? 0 : android.os.SystemClock.uptimeMillis();
        digits = d;
        period = p;
        invalidate();
    }

    private final android.graphics.RectF dot = new android.graphics.RectF();
    private float dotSize, topY, heightY;

    /** the time with the same paint everywhere; the colon is two square dots drawn by hand (fill or line follows the paint's style) */
    private void drawTime(Canvas cv, Paint p, float x0, float base) {
        int ci = digits.indexOf(':');
        if (ci < 0) { cv.drawText(digits, x0, base, p); return; }
        String a = digits.substring(0, ci), b = digits.substring(ci + 1);
        float wa = groupWidth(a,oldDigits.contains(":")?oldDigits.substring(0,oldDigits.indexOf(':')):""), wc = colonAdvance;
        int oldColon = oldDigits.indexOf(':');
        String oldHours = oldColon >= 0 ? oldDigits.substring(0, oldColon) : "";
        String oldMinutes = oldColon >= 0 ? oldDigits.substring(oldColon + 1) : "";
        drawDigits(cv, p, a, oldHours, x0, base);
        drawDigits(cv, p, b, oldMinutes, x0 + wa + wc, base);
        float mx = x0 + wa + wc / 2f, r = dotSize * 0.12f;
        for (float f : new float[] {0.33f, 0.67f}) {
            dot.set(mx - dotSize / 2, topY + heightY * f - dotSize / 2, mx + dotSize / 2, topY + heightY * f + dotSize / 2);
            cv.drawRoundRect(dot, r, r, p);
        }
    }

    private void drawDigits(Canvas canvas, Paint paint, String next, String old, float x, float y) {
        for (int i = 0; i < next.length(); i++) {
            String glyph = next.substring(i, i + 1);
            String previous = next.length() == old.length() ? old.substring(i, i + 1) : glyph;
            float advance=advance(glyph,previous);
            float center = x + advance / 2f;
            int alpha = paint.getAlpha();
            float travel = paint.getTextSize() * 0.055f;
            if (progress < 1f && !previous.equals(glyph)) {
                paint.setAlpha(Math.round(alpha * Math.max(0f, 1f - progress / 0.72f)));
                canvas.drawText(previous, center - inkCenter(previous), y - travel * progress, paint);
                paint.setAlpha(Math.round(alpha * Math.max(0f, (progress - 0.14f) / 0.86f)));
            }
            canvas.drawText(glyph, center - inkCenter(glyph),
                    previous.equals(glyph) ? y : y + travel * (1f - progress), paint);
            paint.setAlpha(alpha);
            x += advance;
        }
    }

    private void drawGlyph(Canvas canvas, Paint paint, String next, String old, float x, float y) {
        if (progress >= 1f || next.equals(old)) {
            canvas.drawText(next, x, y, paint);
            return;
        }
        int alpha = paint.getAlpha();
        float travel = paint.getTextSize() * 0.055f;
        paint.setAlpha(Math.round(alpha * Math.max(0f, 1f - progress / 0.72f)));
        canvas.drawText(old, x, y - travel * progress, paint);
        paint.setAlpha(Math.round(alpha * Math.max(0f, (progress - 0.14f) / 0.86f)));
        canvas.drawText(next, x, y + travel * (1f - progress), paint);
        paint.setAlpha(alpha);
    }

    private float colonAdvance, letterGap;
    private final Rect ink=new Rect();
    private float inkCenter(String glyph){
        fill.getTextBounds(glyph,0,glyph.length(),ink);
        return ink.exactCenterX();
    }
    private float inkWidth(String glyph){
        fill.getTextBounds(glyph,0,glyph.length(),ink);
        return ink.width();
    }
    private float advance(String glyph,String previous){
        float width=inkWidth(glyph);
        if(progress<1f&&!glyph.equals(previous))width=progress*width+(1-progress)*inkWidth(previous);
        return Math.max(heightY*.16f,width)+letterGap;
    }
    private float groupWidth(String group,String old){
        float sum=0;
        for(int i=0;i<group.length();i++){
            String glyph=group.substring(i,i+1);
            sum+=advance(glyph,group.length()==old.length()?old.substring(i,i+1):glyph);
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
        int w = getWidth(), h = getHeight();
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
        heightY=dh;
        letterGap=dh*.105f;
        colonAdvance=dh*.32f;
        float half=(groupWidth(digits.replace(":",""),oldDigits.replace(":",""))+
                (digits.contains(":")?colonAdvance:0f))/2f;
        float left = cx - half, right = cx + half, bottom = top + dh;
        dotSize = dh * 0.13f;
        topY = top;
        heightY = dh;
        float line = Math.max(1.5f, h / 700f);
        // am/pm: drawn exactly like the digits (same paints, same widening, same glass, same rim), only smaller, standing on the digits' baseline (its usual place), covered by the foreground like everything else;
        // in Arabic it reads after the number, so it stands on the left, in English on the right
        final boolean arabic = !period.isEmpty() && period.charAt(0) >= 0x0600;
        final float psize = size * (arabic ? 0.24f : 0.26f);
        float px = 0, lx = left, rx = right, pbase = top + dh * 0.55f;   // a little above the digits' baseline, so its tail clears the trees and the letter can be told
        if (!period.isEmpty()) {
            Paint m = fill;
            m.setTextSize(psize);
            float pw = m.measureText(period);
            m.setTextSize(size);
            px = arabic ? left - dh * 0.10f - pw : right + dh * 0.10f;
            lx = Math.min(left, px);
            rx = Math.max(right, px + pw);
        }

        final float low = bottom + (period.isEmpty() ? 0f : psize * 0.6f);   // the tail of the letter hangs under the digits' baseline: the glass fill must reach it too
        edge.setStrokeWidth(line * 5);
        edge.setColor(0x29000000);
        drawTime(cv, edge, left, base);
        drawPeriod(cv, edge, px, pbase, psize, size);

        // the digits filled with the scenery behind them
        int layer = cv.saveLayer(lx - line * 10, top - line * 10, rx + line * 10, low + line * 10, null);
        fill.setColor(0xFFFFFFFF);
        fill.setXfermode(null);
        drawTime(cv, fill, left, base);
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
        drawTime(cv, rim, left, base);
        drawPeriod(cv, rim, px, pbase, psize, size);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(line);
        rim.setColor((sc.rim & 0x00FFFFFF) | (Math.round(255 * sc.rimA) << 24));
        drawTime(cv, rim, left, base);
        drawPeriod(cv, rim, px, pbase, psize, size);
    }
}
