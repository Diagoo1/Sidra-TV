package com.sidra.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.widget.FrameLayout;

import java.io.IOException;
import java.io.InputStream;

/** «الداعمون»: the people who stood behind Sidra. One supporter so far, shown as a story is: the ring, the face, a beating heart. */
public class SupportersActivity extends AddonPage {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = (FrameLayout) column.getParent();
        // its own night behind, over the settings' photo, so the ring's colours are the only loud thing
        root.addView(new Night(this), root.indexOfChild(column), new FrameLayout.LayoutParams(-1, -1));
        root.addView(new Hearts(this), root.indexOfChild(column), new FrameLayout.LayoutParams(-1, -1));
        column.setClipChildren(false);

        add(text(t("الداعمون", "Supporters"), 76, 0xFFFFFFFF, Fonts.bold(this)), -2, -2, 70);
        space(1f);
        Portrait portrait = new Portrait(this, "supporters/jefri.jpg");
        add(portrait, px(580), px(580), -20);
        add(text("Dr. Jefri", 70, 0xFFFFFFFF, Fonts.bold(this)), -2, -2, -22);
        add(text(t("جزاك الله خيرًا، وجعل عطاءك في ميزان حسناتك", "May God reward you, and count your giving among your good deeds"), 38, 0xE6FFE9C7, Fonts.medium(this)), -2, -2, 14);
        space(1.3f);
        portrait.setFocusable(true);
        portrait.requestFocus();
    }

    /** a heart of the given width, its middle at 0,0 */
    static Path heart(float w) {
        float s = w / 20f;
        Path p = new Path();
        p.moveTo(0, 9 * s);
        p.cubicTo(-7 * s, 3.5f * s, -10 * s, 0.3f * s, -10 * s, -3.5f * s);
        p.cubicTo(-10 * s, -6.5f * s, -7.7f * s, -8.5f * s, -5 * s, -8.5f * s);
        p.cubicTo(-3 * s, -8.5f * s, -1.2f * s, -7.4f * s, 0, -5.5f * s);
        p.cubicTo(1.2f * s, -7.4f * s, 3 * s, -8.5f * s, 5 * s, -8.5f * s);
        p.cubicTo(7.7f * s, -8.5f * s, 10 * s, -6.5f * s, 10 * s, -3.5f * s);
        p.cubicTo(10 * s, 0.3f * s, 7 * s, 3.5f * s, 0, 9 * s);
        p.close();
        return p;
    }

    /** near black, with a violet light on one side and a warm one on the other */
    private static final class Night extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private Shader violet, warm;

        Night(Context c) { super(c); }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            violet = new RadialGradient(w * 0.31f, h * 0.43f, w * 0.34f, 0x66962FBF, 0x00962FBF, Shader.TileMode.CLAMP);
            warm = new RadialGradient(w * 0.69f, h * 0.62f, w * 0.32f, 0x4DFA7E1E, 0x00FA7E1E, Shader.TileMode.CLAMP);
        }

        @Override protected void onDraw(Canvas c) {
            c.drawColor(0xFF0B0A10);
            paint.setShader(violet);
            c.drawPaint(paint);
            paint.setShader(warm);
            c.drawPaint(paint);
        }
    }

    /** small hearts drifting up both sides of the page, clear of the words in the middle */
    private static final class Hearts extends View {
        private static final int COUNT = 14;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path one = heart(100);

        Hearts(Context c) { super(c); }

        @Override protected void onDraw(Canvas c) {
            float u = getWidth() / 1920f, now = SystemClock.uptimeMillis() / 11000f;
            for (int i = 0; i < COUNT; i++) {
                float life = (now + i * 0.618f) % 1f;
                float side = 90 + (i * 137) % 420;
                float x = (i % 2 == 0 ? side : 1920 - side) * u + (float) Math.sin(life * 6.28f + i) * 26 * u;
                float y = getHeight() + 40 * u - life * (getHeight() * 0.92f);
                paint.setColor(i % 3 == 0 ? 0xFFD62976 : 0xFFFF3B6B);
                paint.setAlpha((int) (200 * Math.min(1f, life * 8) * (1 - life)));
                c.save();
                c.translate(x, y);
                float s = (20 + (i * 7) % 24) / 100f * u;
                c.scale(s, s);
                c.rotate((float) Math.sin(life * 4 + i) * 16);
                c.drawPath(one, paint);
                c.restore();
            }
            postInvalidateOnAnimation();
        }
    }

    /** the round picture in its story ring, and on the ring, down and to the left, a heart that beats */
    private static final class Portrait extends View {
        private static final int[] STORY = {0xFFFEDA75, 0xFFFA7E1E, 0xFFD62976, 0xFF962FBF, 0xFF4F5BD5, 0xFF962FBF, 0xFFD62976, 0xFFFA7E1E, 0xFFFEDA75};
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Matrix turn = new Matrix();
        private final android.graphics.PorterDuffXfermode clear = new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR);
        private Bitmap picture;
        private Shader face, ring, badge;

        Portrait(Context c, String path) {
            super(c);
            try (InputStream in = c.getAssets().open(path)) { picture = BitmapFactory.decodeStream(in); } catch (IOException ignored) { }
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            float m = w / 2f, u = w / 680f;
            ring = new SweepGradient(m, m, STORY, null);
            badge = new android.graphics.LinearGradient(-58 * u, 58 * u, 58 * u, -58 * u, new int[] {0xFFFA7E1E, 0xFFD62976, 0xFF962FBF}, null, Shader.TileMode.CLAMP);
            if (picture == null) return;
            BitmapShader s = new BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix fit = new Matrix();
            float k = 2 * 240 * u / picture.getWidth();
            fit.setScale(k, k);
            fit.postTranslate(m - 240 * u, m - 240 * u);
            s.setLocalMatrix(fit);
            face = s;
        }

        /** one soft thump: up and back over its own slice of the cycle */
        private static float thump(float t, float from, float to, float by) {
            return t < from || t > to ? 0 : (float) Math.sin((t - from) / (to - from) * Math.PI) * by;
        }

        @Override protected void onDraw(Canvas c) {
            float m = getWidth() / 2f, u = getWidth() / 680f;
            long now = SystemClock.uptimeMillis();

            // ring and picture go on their own sheet, so a clear bed can be cut in them for the heart
            float x = m - 180.3f * u, y = m + 180.3f * u;
            int sheet = c.saveLayer(0, 0, getWidth(), getHeight(), null);

            turn.setRotate(100 + now % 12000 / 12000f * 360, m, m);
            ring.setLocalMatrix(turn);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(10 * u);
            paint.setShader(ring);
            paint.setColor(0xFFFFFFFF);
            c.drawCircle(m, m, 255 * u, paint);

            paint.setStyle(Paint.Style.FILL);
            if (face != null) { paint.setShader(face); c.drawCircle(m, m, 240 * u, paint); }

            // lub-dub, then rest
            float t = now % 1500 / 1500f;
            float scale = 1 + thump(t, 0f, 0.16f, 0.16f) + thump(t, 0.18f, 0.36f, 0.10f);
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setXfermode(clear);
            c.drawCircle(x, y, 70 * u, paint);
            paint.setXfermode(null);
            c.restoreToCount(sheet);
            c.save();
            c.translate(x, y);
            c.scale(scale, scale);
            paint.setColor(0xFFFFFFFF);
            paint.setShader(badge);
            c.drawCircle(0, 0, 57 * u, paint);
            paint.setShader(null);
            c.translate(0, 3 * u);
            c.drawPath(heart(62 * u), paint);
            c.restore();
            postInvalidateOnAnimation();
        }
    }
}
