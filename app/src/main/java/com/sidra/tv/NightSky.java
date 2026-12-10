package com.sidra.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

import java.util.Random;

/** A still night: deep blue sky, a scatter of stars and a crescent. Drawn once, so it costs nothing while someone sleeps. */
final class NightSky extends View {
    private final Paint sky = new Paint(), star = new Paint(Paint.ANTI_ALIAS_FLAG), moon = new Paint(Paint.ANTI_ALIAS_FLAG), halo = new Paint(Paint.ANTI_ALIAS_FLAG);

    NightSky(Context c) {
        super(c);
        moon.setColor(0xFFEADFBE);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), u = w / 1920f;
        sky.setShader(new LinearGradient(0, 0, 0, h, new int[] {0xFF0B1226, 0xFF0A0F1C, 0xFF04060B}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, sky);
        Random r = new Random(7);   // the same sky every time
        for (int i = 0; i < 110; i++) {
            star.setColor(0xFFFFFFFF);
            star.setAlpha(40 + r.nextInt(150));
            c.drawCircle(r.nextFloat() * w, r.nextFloat() * h * 0.8f, (0.8f + r.nextFloat() * 1.6f) * u, star);
        }
        float x = w * 0.14f, y = h * 0.2f, m = 62 * u;
        halo.setShader(new RadialGradient(x, y, m * 3, 0x33EADFBE, 0x00EADFBE, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, m * 3, halo);
        Path disc = new Path(), bite = new Path();
        disc.addCircle(x, y, m, Path.Direction.CW);
        bite.addCircle(x + m * 0.55f, y - m * 0.35f, m * 0.85f, Path.Direction.CW);
        disc.op(bite, Path.Op.DIFFERENCE);
        c.drawPath(disc, moon);
    }
}
