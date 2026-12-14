package com.sidra.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/**
 * A coloured weather picture drawn from the WMO code: sun or moon, clouds, rain, snow, lightning, fog. With motion on, the sun's rays
 * turn, the cloud drifts and the drops fall; it redraws about 15 times a second and only while it is on screen.
 */
final class WeatherIcon extends View {
    private static final int CLEAR = 0, PARTLY = 1, CLOUDY = 2, FOG = 3, DRIZZLE = 4, RAIN = 5, SNOW = 6, STORM = 7;

    private final Paint sun = new Paint(Paint.ANTI_ALIAS_FLAG), glow = new Paint(Paint.ANTI_ALIAS_FLAG), ray = new Paint(Paint.ANTI_ALIAS_FLAG),
        moon = new Paint(Paint.ANTI_ALIAS_FLAG), cloud = new Paint(Paint.ANTI_ALIAS_FLAG), back = new Paint(Paint.ANTI_ALIAS_FLAG),
        drop = new Paint(Paint.ANTI_ALIAS_FLAG), flake = new Paint(Paint.ANTI_ALIAS_FLAG), bolt = new Paint(Paint.ANTI_ALIAS_FLAG), mist = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape = new Path(), cut = new Path();
    private int kind = CLEAR;
    private boolean night, moving = true;

    WeatherIcon(Context c) {
        super(c);
        // everything is drawn in a 100 x 100 square, so the shaders are made once
        sun.setShader(new LinearGradient(28, 22, 72, 78, 0xFFFFE066, 0xFFFFB01F, Shader.TileMode.CLAMP));
        glow.setShader(new RadialGradient(50, 50, 48, new int[] {0x66FFD54A, 0x22FFD54A, 0x00FFD54A}, new float[] {0.45f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        ray.setColor(0xFFFFC83D);
        ray.setStrokeWidth(6);
        ray.setStrokeCap(Paint.Cap.ROUND);
        moon.setShader(new LinearGradient(30, 20, 70, 80, 0xFFFFF6D8, 0xFFE3D5A6, Shader.TileMode.CLAMP));
        cloud.setShader(new LinearGradient(0, 30, 0, 78, 0xFFFFFFFF, 0xFFC9D6E8, Shader.TileMode.CLAMP));
        back.setColor(0xFF93A5BF);
        drop.setColor(0xFF5BB8FF);
        drop.setStrokeWidth(5.5f);
        drop.setStrokeCap(Paint.Cap.ROUND);
        flake.setColor(0xFFEAF6FF);
        bolt.setColor(0xFFFFD22E);
        mist.setColor(0xFFD5DEEA);
        mist.setStrokeWidth(6);
        mist.setStrokeCap(Paint.Cap.ROUND);
    }

    void set(int code, boolean isNight, boolean animate) {
        kind = code <= 1 ? CLEAR : code == 2 ? PARTLY : code == 3 ? CLOUDY : code == 45 || code == 48 ? FOG : code >= 51 && code <= 57 ? DRIZZLE
            : code >= 71 && code <= 77 || code == 85 || code == 86 ? SNOW : code >= 95 ? STORM : code >= 61 && code <= 82 ? RAIN : CLOUDY;
        night = isNight;
        moving = animate;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float side = Math.min(getWidth(), getHeight());
        if (side <= 0) return;
        float t = moving ? (SystemClock.uptimeMillis() % 1_000_000L) / 1000f : 0f;
        c.save();
        c.translate((getWidth() - side) / 2f, (getHeight() - side) / 2f);
        c.scale(side / 100f, side / 100f);
        float drift = (float) Math.sin(t * 0.9f) * 2.5f;
        switch (kind) {
            case CLEAR:
                if (night) { moon(c, 50, 50, 28); stars(c, t); }
                else sun(c, 50, 50, 22, t);
                break;
            case PARTLY:
                if (night) moon(c, 62, 36, 20); else sun(c, 63, 36, 17, t);
                cloud(c, cloud, drift - 6, 10, 0.86f);
                break;
            case CLOUDY:
                cloud(c, back, 14 - drift, -10, 0.7f);
                cloud(c, cloud, drift - 4, 6, 0.95f);
                break;
            case FOG:
                cloud(c, cloud, drift, -10, 0.85f);
                for (int i = 0; i < 3; i++) {
                    float dx = (float) Math.sin(t * 1.3f + i * 2f) * 5f, y = 68 + i * 11;
                    c.drawLine(22 + dx, y, 78 + dx, y, mist);
                }
                break;
            case DRIZZLE:
            case RAIN: {
                int n = kind == RAIN ? 4 : 3;
                for (int i = 0; i < n; i++) {
                    float p = (t * (kind == RAIN ? 1.1f : 0.65f) + i * 0.31f) % 1f;
                    float x = 30 + i * (44f / (n - 1)), y = 64 + p * 24;
                    drop.setAlpha(Math.round(255 * (1f - p * 0.7f)));
                    c.drawLine(x, y, x - 3, y + (kind == RAIN ? 9 : 3), drop);
                }
                cloud(c, cloud, drift, -9, 0.92f);
                break;
            }
            case SNOW:
                for (int i = 0; i < 4; i++) {
                    float p = (t * 0.45f + i * 0.27f) % 1f;
                    flake.setAlpha(Math.round(255 * (1f - p * 0.6f)));
                    c.drawCircle(28 + i * 15 + (float) Math.sin(t * 2f + i) * 3f, 66 + p * 28, 4.2f, flake);
                }
                cloud(c, cloud, drift, -9, 0.92f);
                break;
            default: {   // storm
                cloud(c, back, drift, -10, 0.92f);
                bolt.setAlpha(moving && (t % 2.2f) > 1.9f ? 110 : 255);
                shape.reset();
                shape.moveTo(53, 56); shape.lineTo(39, 78); shape.lineTo(49, 78); shape.lineTo(43, 96); shape.lineTo(64, 70); shape.lineTo(53, 70); shape.lineTo(61, 56);
                shape.close();
                c.drawPath(shape, bolt);
            }
        }
        c.restore();
        if (moving && isShown()) postInvalidateDelayed(Motion.next(66));
    }

    private void sun(Canvas c, float x, float y, float r, float t) {
        c.save();
        c.translate(x - 50, y - 50);
        c.drawCircle(50, 50, r * 2.1f, glow);
        c.rotate(t * 14f % 360f, 50, 50);
        for (int i = 0; i < 8; i++) {
            c.drawLine(50, 50 - r - 8, 50, 50 - r - 15, ray);
            c.rotate(45, 50, 50);
        }
        c.drawCircle(50, 50, r, sun);
        c.restore();
    }

    /** a crescent: a disc with a second disc bitten out of it */
    private void moon(Canvas c, float x, float y, float r) {
        shape.reset();
        shape.addCircle(x, y, r, Path.Direction.CW);
        cut.reset();
        cut.addCircle(x + r * 0.55f, y - r * 0.35f, r * 0.85f, Path.Direction.CW);
        shape.op(cut, Path.Op.DIFFERENCE);
        c.drawPath(shape, moon);
    }

    private void stars(Canvas c, float t) {
        float[][] at = {{78, 30, 3.2f}, {70, 60, 2.2f}, {85, 50, 1.8f}};
        for (int i = 0; i < at.length; i++) {
            flake.setAlpha(Math.round(150 + 105 * (float) Math.sin(t * 2f + i * 2.1f)));
            c.drawCircle(at[i][0], at[i][1], at[i][2], flake);
        }
    }

    private void cloud(Canvas c, Paint p, float dx, float dy, float scale) {
        c.save();
        c.translate(dx, dy);
        c.scale(scale, scale, 50, 58);
        shape.reset();
        shape.setFillType(Path.FillType.WINDING);   // cutting the moon leaves even-odd behind, which punches holes where the circles overlap
        shape.addCircle(34, 60, 16, Path.Direction.CW);
        shape.addCircle(52, 49, 21, Path.Direction.CW);
        shape.addCircle(70, 61, 15, Path.Direction.CW);
        shape.addRoundRect(18, 56, 85, 76, 10, 10, Path.Direction.CW);
        c.drawPath(shape, p);
        c.restore();
    }

    @Override
    public void onVisibilityAggregated(boolean visible) { super.onVisibilityAggregated(visible); if (visible) invalidate(); }
}
