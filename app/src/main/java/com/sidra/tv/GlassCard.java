package com.sidra.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Paint;
import android.graphics.RectF;
import android.widget.LinearLayout;

/**
 * A frosted-glass panel: the blurred photo that is behind it (cut from the same place on the screen), a light tint, a hairline edge.
 * The blur is made once per photo, so a card costs one bitmap draw and nothing else.
 */
class GlassCard extends LinearLayout implements Glider.Host {
    private Glider glider;
    @Override public Glider glider() { if (glider == null) glider = new Glider(this); return glider; }
    private final Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG), pic = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final android.graphics.Matrix fit = new android.graphics.Matrix();
    private BitmapShader shOld, shNew;
    private int filtered;   // the tint the picture paint carries, 0 for none
    private Bitmap ofOld, ofNew;
    private final RectF rect = new RectF();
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
    private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG);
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
        // one soft light along the top, the same depth on every card: a short card and a tall one then wear the same glass
        float glow = getResources().getDisplayMetrics().widthPixels / 1280f * 44;
        sheen.setShader(new LinearGradient(0, 0, 0, glow, new int[]{0x12FFFFFF, 0x04FFFFFF}, null, Shader.TileMode.CLAMP));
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
        // every coat is itself a rounded shape: cutting the card out with a path costs this TV far more on each redraw
        if (source != null && photo && !solid) place(w, h);
        // once the photo has settled, the blur and its tint go down in one pass: the same colour, the screen painted once less
        final boolean together = source != null && photo && !solid && frosted && source.blurMix >= 1f && source.blurNew != null;
        if (source != null && photo && !solid && frosted && !together) {
            if (filtered != 0) { pic.setColorFilter(null); filtered = 0; }
            int sw = getResources().getDisplayMetrics().widthPixels, sh = getResources().getDisplayMetrics().heightPixels;
            if (source.blurMix < 1f || source.blurNew == null) {
                if (ofOld != source.blurOld) shOld = shade(ofOld = source.blurOld);
                paintBlur(cv, shOld, ofOld, 255, at[0], at[1], sw, sh);
            }
            if (ofNew != source.blurNew) shNew = shade(ofNew = source.blurNew);
            paintBlur(cv, shNew, ofNew, Math.round(255 * source.blurMix), at[0], at[1], sw, sh);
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
        // «أجواء حية»: the home's charcoal takes the hour's colour, a little stronger so that it is seen
        if (Access.contrast(getContext())) veil = (Math.max(0xC8, veil >>> 24) << 24) | (veil & 0xFFFFFF);   // asked for: the glass is stronger behind the words
        int ink = photo && !solid && (veil & 0xFFFFFF) == 0x1A1C24 ? Atmosphere.ink(getContext()) : -1;
        if (ink >= 0) veil = (Math.min(0xDD, (veil >>> 24) + 0x2A) << 24) | ink;
        if (together) {
            if (ofNew != source.blurNew) shNew = shade(ofNew = source.blurNew);
            if (veil != filtered) pic.setColorFilter(new android.graphics.PorterDuffColorFilter(filtered = veil, android.graphics.PorterDuff.Mode.SRC_OVER));
            paintBlur(cv, shNew, ofNew, 255, at[0], at[1], getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().heightPixels);
        } else {
            if (filtered != 0) { pic.setColorFilter(null); filtered = 0; }
            tint.setColor(veil);
            cv.drawRoundRect(rect, radius, radius, tint);
        }
        if (!solid) { shaders(w, h); cv.drawRoundRect(rect, radius, radius, sheen); }
        if (!solid) { float r = rim.getStrokeWidth() / 2f; rect.inset(r, r); cv.drawRoundRect(rect, radius - r, radius - r, rim); }
        if (glider != null) glider.draw(cv);   // behind what stands on the card
        super.dispatchDraw(cv);
    }

    /**
     * Where on the photo this card belongs. A home card is kept as a finished picture and only moved while the page
     * scrolls, so one that redraws while scrolled away (a countdown, the clock) must still take the part behind its
     * resting place, not the edge of the photo, or it comes back as a flat colour.
     */
    private void place(int w, int h) {
        getLocationOnScreen(at);
        for (android.view.ViewParent p = getParent(); p != null; p = p.getParent())
            if (p instanceof GlideScroll) at[1] += ((android.view.View) p).getScrollY();
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        at[0] = Math.max(0, Math.min(at[0], m.widthPixels - w));
        at[1] = Math.max(0, Math.min(at[1], m.heightPixels - h));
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

    private static BitmapShader shade(Bitmap b) {
        return b == null ? null : new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
    }

    /** the piece of the blurred photo that lies behind the card (x, y on the screen), as a rounded shape */
    private void paintBlur(Canvas cv, BitmapShader sh, Bitmap b, int alpha, int x, int y, int screenW, int screenH) {
        if (sh == null || alpha <= 0) return;
        fit.setScale(screenW / (float) b.getWidth(), screenH / (float) b.getHeight());
        fit.postTranslate(-x, -y);
        sh.setLocalMatrix(fit);
        pic.setShader(sh);
        pic.setAlpha(alpha);
        cv.drawRoundRect(rect, radius, radius, pic);
    }
}
