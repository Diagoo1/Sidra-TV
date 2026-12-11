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

/**
 * A mosque against the sky of one prayer, drawn rather than kept as a picture: first light for Fajr, a high sun at
 * Dhuhr, a lower warmer one at Asr, the sunset for Maghrib, and the moon and stars for Isha. Windows are lit when it is
 * dark. Drawn on a 1920 x 1080 grid and scaled to the screen.
 */
final class MosqueView extends View {
    private final int prayer;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** sky from top to horizon, one row to a prayer */
    private static final int[][] SKY = {
        {0xFF0B1537, 0xFF2B3A6E, 0xFFB9788A},
        {0xFF1565B8, 0xFF4A9BDD, 0xFFBFE3F5},
        {0xFF245A99, 0xFF7FA6C4, 0xFFF0CB96},
        {0xFF24164A, 0xFF8A3D6B, 0xFFF59A55},
        {0xFF030818, 0xFF0C1736, 0xFF22355F},
    };
    private static final int[] FAR = {0xFF2A2C55, 0xFF5E8DB8, 0xFF8A7D84, 0xFF5A2D55, 0xFF15213F};
    private static final int[] NEAR = {0xFF11132C, 0xFF173A5C, 0xFF3A2E3C, 0xFF220F2C, 0xFF070C1C};

    MosqueView(Context c, int prayer) {
        super(c);
        this.prayer = Math.max(0, Math.min(4, prayer));
    }

    private boolean dark() { return prayer == 0 || prayer >= 3; }

    @Override protected void onDraw(Canvas c) {
        c.save();
        c.scale(getWidth() / 1920f, getHeight() / 1080f);
        p.setShader(new LinearGradient(0, 0, 0, 950, SKY[prayer], new float[] {0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 1920, 1080, p);
        p.setShader(null);
        if (prayer == 0 || prayer == 4) stars(c, prayer == 4 ? 170 : 60);
        if (prayer == 0) moon(c, 330, 250, 46);
        if (prayer == 4) moon(c, 1560, 230, 74);
        if (prayer == 1) sun(c, 1560, 190, 70, 0xFFFFF6D8);
        if (prayer == 2) sun(c, 330, 420, 76, 0xFFFFE3A8);
        if (prayer == 3) sun(c, 520, 790, 120, 0xFFFFC27A);

        // a far row of roofs and domes, paler with the distance
        p.setColor(FAR[prayer]);
        Random r = new Random(7);
        for (int x = -40; x < 1960; ) {
            int w = 90 + r.nextInt(130), h = 50 + r.nextInt(80);
            c.drawRect(x, 975 - h, x + w, 1080, p);
            if (r.nextInt(3) == 0) dome(c, x + w / 2f, 975 - h, w * 0.32f);
            x += w + 6;
        }

        p.setColor(NEAR[prayer]);
        // the two minarets, and two small ones further in
        minaret(c, 250, 520, 58);
        minaret(c, 1670, 520, 58);
        minaret(c, 520, 690, 36);
        minaret(c, 1400, 690, 36);
        // the hall: a wide base, the great dome on its drum, two lesser domes
        p.setColor(NEAR[prayer]);
        c.drawRect(560, 880, 1360, 1080, p);
        c.drawRect(790, 815, 1130, 885, p);
        dome(c, 960, 818, 175);
        c.drawRect(600, 850, 760, 885, p);
        c.drawRect(1160, 850, 1320, 885, p);
        dome(c, 680, 853, 82);
        dome(c, 1240, 853, 82);
        finial(c, 960, 818 - 175 * 1.22f, 1.3f);
        finial(c, 680, 853 - 82 * 1.22f, 0.8f);
        finial(c, 1240, 853 - 82 * 1.22f, 0.8f);
        c.drawRect(0, 1000, 1920, 1080, p);

        // arches along the hall, and the door
        p.setColor(dark() ? 0xFFFFD58A : 0x59FFFFFF);
        for (int i = 0; i < 8; i++) {
            float x = 600 + i * 103;
            if (i == 3 || i == 4) continue;
            arch(c, x, 915, 38, 70);
        }
        arch(c, 925, 905, 70, 105);
        for (int i = 0; i < 5; i++) arch(c, 852 + i * 50, 832, 18, 36);

        // darker toward the top and the bottom, so the words read over a bright sky
        p.setShader(new LinearGradient(0, 0, 0, 640, new int[] {0x73000000, 0x40000000, 0x00000000}, new float[] {0f, 0.65f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 1920, 640, p);
        p.setShader(null);
        c.restore();
    }

    private void stars(Canvas c, int count) {
        Random r = new Random(11);
        for (int i = 0; i < count; i++) {
            p.setColor((0x50 + r.nextInt(0xA0)) << 24 | 0xFFFFFF);
            c.drawCircle(r.nextInt(1920), r.nextInt(720), 0.8f + r.nextFloat() * 1.8f, p);
        }
    }

    private void glow(Canvas c, float x, float y, float radius, int colour) {
        p.setShader(new RadialGradient(x, y, radius, new int[] {colour, colour & 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, radius, p);
        p.setShader(null);
    }

    private void sun(Canvas c, float x, float y, float radius, int colour) {
        glow(c, x, y, radius * 4, (colour & 0x00FFFFFF) | 0x80000000);
        p.setColor(colour);
        c.drawCircle(x, y, radius, p);
    }

    private void moon(Canvas c, float x, float y, float radius) {
        glow(c, x, y, radius * 3, 0x45DCE6FF);
        Path whole = new Path(), bite = new Path();
        whole.addCircle(x, y, radius, Path.Direction.CW);
        bite.addCircle(x + radius * 0.48f, y - radius * 0.22f, radius * 0.88f, Path.Direction.CW);
        whole.op(bite, Path.Op.DIFFERENCE);
        p.setColor(0xFFF4F1E4);
        c.drawPath(whole, p);
    }

    /** a pointed dome standing on y */
    private void dome(Canvas c, float x, float y, float half) {
        Path d = new Path();
        d.moveTo(x - half * 0.92f, y + 1);
        d.cubicTo(x - half * 1.18f, y - half * 0.62f, x - half * 0.32f, y - half * 0.86f, x, y - half * 1.22f);
        d.cubicTo(x + half * 0.32f, y - half * 0.86f, x + half * 1.18f, y - half * 0.62f, x + half * 0.92f, y + 1);
        d.close();
        c.drawPath(d, p);
    }

    private void minaret(Canvas c, float x, float top, float width) {
        p.setColor(NEAR[prayer]);
        float h = width / 2f;
        c.drawRect(x - h, top, x + h, 1080, p);
        c.drawRoundRect(x - h * 1.65f, top - 10, x + h * 1.65f, top + 12, 6, 6, p);
        c.drawRoundRect(x - h * 1.45f, top + 150, x + h * 1.45f, top + 170, 6, 6, p);
        c.drawRect(x - h * 0.68f, top - width * 1.25f, x + h * 0.68f, top, p);
        dome(c, x, top - width * 1.25f, h * 1.05f);
        finial(c, x, top - width * 1.25f - h * 1.05f * 1.22f, width / 58f);
        if (dark()) {
            p.setColor(0xFFFFD58A);
            arch(c, x - width * 0.13f, top - width * 0.9f, width * 0.26f, width * 0.55f);
            p.setColor(NEAR[prayer]);
        }
    }

    /** the small crescent on top of a dome */
    private void finial(Canvas c, float x, float y, float size) {
        int was = p.getColor();
        p.setColor(NEAR[prayer]);
        c.drawRect(x - 2.5f * size, y - 30 * size, x + 2.5f * size, y + 4, p);
        Path whole = new Path(), bite = new Path();
        whole.addCircle(x, y - 44 * size, 15 * size, Path.Direction.CW);
        bite.addCircle(x + 7 * size, y - 48 * size, 13 * size, Path.Direction.CW);
        whole.op(bite, Path.Op.DIFFERENCE);
        c.drawPath(whole, p);
        p.setColor(was);
    }

    /** a window with a pointed head: left edge, top, width, height */
    private void arch(Canvas c, float x, float y, float w, float h) {
        Path a = new Path();
        a.moveTo(x, y + h);
        a.lineTo(x, y + w * 0.62f);
        a.quadTo(x, y + w * 0.2f, x + w / 2f, y);
        a.quadTo(x + w, y + w * 0.2f, x + w, y + w * 0.62f);
        a.lineTo(x + w, y + h);
        a.close();
        c.drawPath(a, p);
    }
}
