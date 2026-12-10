package com.sidra.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Rect;
import android.widget.LinearLayout;

/**
 * A frosted-glass panel: the blurred photo that is behind it (cut from the same place on the screen), a light tint, a hairline edge.
 * The blur is made once per photo, so a card costs one bitmap draw and nothing else.
 */
class GlassCard extends LinearLayout {
    private final Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG), pic = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Path clip = new Path();
    private final RectF rect = new RectF();
    private final Rect src = new Rect(), dst = new Rect();
    private final int[] at = new int[2];
    private final float radius;
    Backdrop source;
    /** shade the glass by how bright the whole photo is, not just this card's corner of it, so cards side by side match */
    boolean even;
    /** APL's glass: ink rgba(26,28,36) at 40% over the blurred photo; the control centre's tiles use 72% and no photo */
    int tintColor = 0x4D1A1C24;
    /** false: no photo under the tint (the control centre's tiles) */
    boolean photo = true;
    /** the person's choice in settings: frosted (the photo under the glass is blurred) or clear (it shows through as it is) */
    private boolean frosted = true;

    static boolean blurOn(Context c) { return !"0".equals(Prefs.get(c, "glass_blur", "1")); }
    /** the bright focused tile: flat, no sheen, no rim */
    boolean solid = false;
    private final Paint sheenA = new Paint(), sheenB = new Paint(), rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int lastW, lastH;

    GlassCard(Context c, float radiusPx) {
        super(c);
        radius = radiusPx;
        setWillNotDraw(false);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1f, radiusPx / 28f));
    }

    /** a soft shadow under the card while it is raised (focused); drawn by the system, no extra bitmap */
    void lift(boolean on) {
        if (on) {
            setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(android.view.View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius); o.setAlpha(1f); }
            });
            setElevation(radius * 0.5f);
            setTranslationZ(radius * 0.4f);
        } else { setElevation(0); setTranslationZ(0); }
    }

    private void shaders(int w, int h) {
        if (w == lastW && h == lastH) return;
        lastW = w; lastH = h;
        // light pooling in the top-left corner, and a faint vertical sheen
        sheenA.setShader(new RadialGradient(w * 0.12f, 0, Math.max(w, 1) * 0.9f, new int[]{0x1AFFFFFF, 0x06FFFFFF, 0x00FFFFFF}, new float[]{0f, 0.45f, 0.7f}, Shader.TileMode.CLAMP));
        sheenB.setShader(new LinearGradient(0, 0, 0, h, new int[]{0x12FFFFFF, 0x03FFFFFF, 0x08FFFFFF}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        // the hairline: bright where the light hits (top-left) and on the far edge
        rim.setShader(new LinearGradient(0, 0, w, h, new int[]{0x6BFFFFFF, 0x1AFFFFFF, 0x05FFFFFF, 0x0FFFFFFF, 0x3DFFFFFF}, new float[]{0f, 0.24f, 0.5f, 0.76f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onAttachedToWindow() { super.onAttachedToWindow(); frosted = blurOn(getContext()); if (source != null) source.watch(this); }

    @Override
    protected void onDetachedFromWindow() { if (source != null) source.unwatch(this); super.onDetachedFromWindow(); }

    @Override
    protected void dispatchDraw(Canvas cv) {
        int w = getWidth(), h = getHeight();
        rect.set(0, 0, w, h);
        clip.reset();
        clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
        int save = cv.save();
        cv.clipPath(clip);
        if (source != null && photo && !solid) getLocationOnScreen(at);
        if (source != null && photo && !solid && frosted) {
            int sw = getResources().getDisplayMetrics().widthPixels, sh = getResources().getDisplayMetrics().heightPixels;
            paintBlur(cv, source.blurOld, 255, at[0], at[1], w, h, sw, sh);
            paintBlur(cv, source.blurNew, Math.round(255 * source.blurMix), at[0], at[1], w, h, sw, sh);
        }
        int veil = tintColor;
        if (source != null && photo && !solid) {
            // a bright picture behind the glass would wash it out: add a darker veil in proportion to how bright the part under it is
            int sw = getResources().getDisplayMetrics().widthPixels, sh = getResources().getDisplayMetrics().heightPixels;
            float luma = even ? lumaUnder(0, 0, sw, sh * 2 / 3) : lumaUnder(at[0], at[1], w, h);
            float need = Math.max(0f, Math.min(1f, (luma - 0.18f) / 0.34f));
            int a = Math.min(0xDD, (tintColor >>> 24) + Math.round(need * 0x78));
            veil = (a << 24) | (tintColor & 0xFFFFFF);
        }
        tint.setColor(veil);
        cv.drawRect(rect, tint);
        if (!solid) { shaders(w, h); cv.drawRect(rect, sheenA); cv.drawRect(rect, sheenB); }
        cv.restoreToCount(save);
        if (!solid) { float r = rim.getStrokeWidth() / 2f; rect.inset(r, r); cv.drawRoundRect(rect, radius - r, radius - r, rim); }
        super.dispatchDraw(cv);
    }

    /** the average brightness (0..1) of the blurred photo under this card, from a few sample points */
    private float lumaUnder(int left, int top, int w, int h) {
        float total = 0, weight = 0;
        for (int k = 0; k < 2; k++) {
            Bitmap b = k == 0 ? source.blurOld : source.blurNew;
            float wt = k == 0 ? 1f - source.blurMix : source.blurMix;
            if (b == null || wt <= 0.001f) continue;
            if (k == 0 && source.blurNew == null) wt = 1f;
            int sw = getResources().getDisplayMetrics().widthPixels, sh = getResources().getDisplayMetrics().heightPixels;
            float sum = 0;
            int n = 0;
            for (int i = 0; i < 6; i++) for (int j = 0; j < 4; j++) {
                int x = Math.min(b.getWidth() - 1, Math.max(0, Math.round((left + w * (i + 0.5f) / 6f) * b.getWidth() / sw)));
                int y = Math.min(b.getHeight() - 1, Math.max(0, Math.round((top + h * (j + 0.5f) / 4f) * b.getHeight() / sh)));
                int p = b.getPixel(x, y);
                sum += (0.2126f * ((p >> 16) & 255) + 0.7152f * ((p >> 8) & 255) + 0.0722f * (p & 255)) / 255f;
                n++;
            }
            total += wt * sum / n;
            weight += wt;
        }
        return weight == 0 ? 0f : total / weight;
    }

    private void paintBlur(Canvas cv, Bitmap b, int alpha, int x, int y, int w, int h, int sw, int sh) {
        if (b == null || alpha <= 0) return;
        float kx = b.getWidth() / (float) sw, ky = b.getHeight() / (float) sh;
        src.set(Math.max(0, Math.round(x * kx)), Math.max(0, Math.round(y * ky)), Math.min(b.getWidth(), Math.round((x + w) * kx) + 1), Math.min(b.getHeight(), Math.round((y + h) * ky) + 1));
        dst.set(0, 0, w, h);
        pic.setAlpha(alpha);
        cv.drawBitmap(b, src, dst, pic);
    }
}
