package com.sidra.tv;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.Random;

/**
 * Every ornament of the Mushaf, drawn as paths: SIDRA's own geometry, no pictures. It never touches the Quran's text.
 * Shapes are worked out once and reused; a page is painted once into its own picture.
 */
final class OrnamentRenderer {
    private OrnamentRenderer() { }

    /** the frame's two rules, measured from the page's side: about two in a hundred of its width */
    static final float OUTER = 15, INNER = 22;

    private static Path corner;
    private static Bitmap grain;

    private static Paint line(int colour, float width) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setColor(colour);
        return p;
    }

    private static Paint fill(int colour) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(colour);
        return p;
    }

    private static int alpha(int colour, int a) { return (colour & 0xFFFFFF) | (a << 24); }

    /** a tooth in the paper so fine it is felt more than seen: one small tile, made once */
    private static synchronized Bitmap grain() {
        if (grain == null) {
            Random r = new Random(11);
            int[] px = new int[256 * 256];
            for (int i = 0; i < px.length; i++) px[i] = (r.nextInt(5) << 24) | (r.nextBoolean() ? 0xFFFFFF : 0);
            grain = Bitmap.createBitmap(px, 256, 256, Bitmap.Config.ARGB_8888);
        }
        return grain;
    }

    /** the bare leaf: clean paper, warmer only at its very edges, a soft fall into the spine and a hint of the leaves beneath */
    static void paper(Canvas c, MushafThemeEngine.Theme t, float w, float h, boolean right, float u) {
        c.drawColor(t.paper);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int clear = alpha(t.edge, 0);
        p.setShader(new LinearGradient(right ? w : 0, 0, right ? w - 34 : 34, 0, t.edge, clear, Shader.TileMode.CLAMP));
        c.drawRect(right ? w - 34 : 0, 0, right ? w : 34, h, p);
        p.setShader(new LinearGradient(0, 0, 0, 20, alpha(t.edge, 150), clear, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, 20, p);
        p.setShader(new LinearGradient(0, h, 0, h - 20, alpha(t.edge, 150), clear, Shader.TileMode.CLAMP));
        c.drawRect(0, h - 20, w, h, p);

        if (t.light) {
            // thick paper under a lamp: brightest where it swells, warming toward its edges
            p.setShader(new RadialGradient(w * (right ? 0.46f : 0.54f), h * 0.42f, h * 0.72f,
                    new int[] {0x30FFFFFF, 0x0CFFFFFF, 0x00A88A4C, 0x1CA88A4C}, new float[] {0f, 0.45f, 0.7f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            // and a thread of light just inside the free edge, where the sheet turns
            float free = right ? w : 0, back = right ? -1 : 1;
            p.setShader(new LinearGradient(free + back * 6, 0, free + back * 24, 0, new int[] {0x00FFFFFF, 0x55FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            c.drawRect(right ? w - 24 : 6, 0, right ? w - 6 : 24, h, p);
        }

        c.save();
        c.scale(1 / u, 1 / u);
        p.setShader(new BitmapShader(grain(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        c.drawRect(0, 0, w * u, h * u, p);
        c.restore();

        float spine = right ? 0 : w, in = right ? 1 : -1;
        int deep = t.light ? 0x3A3B2C12 : 0x70000000, mid = t.light ? 0x123B2C12 : 0x28000000;
        p.setShader(new LinearGradient(spine, 0, spine + in * 46, 0, new int[] {deep, mid, 0}, new float[] {0f, 0.35f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(right ? 0 : w - 46, 0, right ? 46 : w, h, p);

        // the paper turning away from the light as it dives into the binding: printed into the page, so it costs nothing later
        p.setShader(new LinearGradient(spine, 0, spine + in * 120, 0, new int[] {0x30000000, 0x12000000, 0x0F000000, 0},
                new float[] {0f, 0.25f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(right ? 0 : w - 120, 0, right ? 120 : w, h, p);

        Paint leaves = line(t.light ? 0x3A7A6436 : 0x80000000, 0.8f);
        for (int i = 0; i < 3; i++) {
            float x = right ? w - 1.5f - i * 2.8f : 1.5f + i * 2.8f;
            c.drawLine(x, 0, x, h, leaves);
        }
    }

    /** the closed book: the binding's colour, gold rules, and the name in a star at the middle */
    static void cover(Canvas c, MushafThemeEngine.Theme t, float w, float h, Typeface font) {
        c.drawColor(t.cover);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        // light falling across the leather, darker toward the binding on the right
        p.setShader(new LinearGradient(0, 0, w, h, new int[] {0x24FFFFFF, 0x00FFFFFF, 0x2E000000}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new LinearGradient(w - 46, 0, w, 0, new int[] {0x00000000, 0x59000000, 0x1A000000}, null, Shader.TileMode.CLAMP));
        c.drawRect(w - 46, 0, w, h, p);
        int gold = t.gold;
        c.drawRect(30, 30, w - 60, h - 30, line(gold, 3f));
        c.drawRect(44, 44, w - 74, h - 44, line(alpha(gold, 150), 1.4f));
        for (int i = 0; i < 4; i++) {
            c.save();
            c.translate(i % 2 == 0 ? 56 : w - 86, i < 2 ? 56 : h - 56);
            c.scale((i % 2 == 0 ? 1 : -1) * 2.2f, (i < 2 ? 1 : -1) * 2.2f);
            c.drawPath(corner(), line(gold, 1f));
            c.restore();
        }
        float cx = (w - 30) / 2, cy = h / 2;
        c.drawPath(star(cx, cy, 232), line(gold, 3f));
        c.drawPath(star(cx, cy, 214), line(alpha(gold, 140), 1.3f));
        c.drawCircle(cx, cy, 168, line(gold, 1.6f));
        Paint text = fill(gold);
        text.setTypeface(font);
        text.setTextSize(82);
        String[] word = {"القرآن", "الكريم"};
        for (int i = 0; i < 2; i++) c.drawText(word[i], cx - text.measureText(word[i]) / 2, cy - 14 + i * 96, text);
    }

    /** a fine gold rule, a finer one inside it, a geometric star in each corner and nothing else along the edges */
    static void frame(Canvas c, MushafThemeEngine.Theme t, float w, float h) {
        if (t.minimal) {
            c.drawRect(OUTER, OUTER, w - OUTER, h - OUTER, line(t.gold2, 1.2f));
            return;
        }
        c.drawRect(OUTER, OUTER, w - OUTER, h - OUTER, line(t.gold, 1.6f));
        c.drawRect(INNER, INNER, w - INNER, h - INNER, line(t.gold2, 0.9f));
        for (int i = 0; i < 4; i++) {
            c.save();
            c.translate(i % 2 == 0 ? OUTER : w - OUTER, i < 2 ? OUTER : h - OUTER);
            c.scale(i % 2 == 0 ? 1 : -1, i < 2 ? 1 : -1);
            c.drawRect(-1, -1, 21, 21, fill(t.paper));
            c.drawPath(corner(), line(t.gold, 1.2f));
            c.drawCircle(10, 10, 2.2f, fill(t.gold));
            c.restore();
        }
        // one small diamond half way down each side
        for (float x : new float[] {(OUTER + INNER) / 2, w - (OUTER + INNER) / 2}) {
            Path d = diamond(x, h / 2, 5, 11);
            c.drawPath(d, fill(t.paper));
            c.drawPath(d, line(t.gold, 1.1f));
        }
    }

    /** the corner piece, with its outer angle at (0,0): an eight-pointed star in a square, two short arms along the rules */
    private static synchronized Path corner() {
        if (corner == null) {
            Path p = new Path();
            p.addRect(0, 0, 20, 20, Path.Direction.CW);
            p.addPath(star(10, 10, 8.6f));
            p.moveTo(20, 3.5f);
            p.lineTo(40, 3.5f);
            p.addPath(diamond(44, 3.5f, 3.5f, 3f));
            p.moveTo(3.5f, 20);
            p.lineTo(3.5f, 40);
            p.addPath(diamond(3.5f, 44, 3f, 3.5f));
            corner = p;
        }
        return corner;
    }

    private static Path diamond(float x, float y, float rx, float ry) {
        Path p = new Path();
        p.moveTo(x, y - ry);
        p.lineTo(x + rx, y);
        p.lineTo(x, y + ry);
        p.lineTo(x - rx, y);
        p.close();
        return p;
    }

    /** two squares, one turned: sixteen points, long and short in turn */
    private static Path star(float x, float y, float r) {
        Path p = new Path();
        float inner = r * 0.765f;
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * i / 8;
            float d = i % 2 == 0 ? r : inner;
            float px = x + (float) Math.cos(a) * d, py = y + (float) Math.sin(a) * d;
            if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
        }
        p.close();
        return p;
    }

    /** the panel that opens a surah: a thin gold frame, a darker ivory inside, matching geometry either side of the name */
    static void surahHeader(Canvas c, MushafThemeEngine.Theme t, float left, float right, float top, float bottom, String name, Typeface font) {
        float cx = (left + right) / 2, mid = (top + bottom) / 2, h = bottom - top;
        RectF box = new RectF(left, top, right, bottom);
        c.drawRoundRect(box, 4, 4, fill(t.light ? alpha(t.edge, 150) : alpha(t.gold, 18)));
        c.drawRoundRect(box, 4, 4, line(t.gold, 1.4f));
        if (!t.minimal) c.drawRect(left + 4, top + 4, right - 4, bottom - 4, line(t.gold2, 0.8f));

        float half = (right - left) * 0.25f;
        Path shield = new Path();
        shield.moveTo(cx - half, top + 4);
        shield.lineTo(cx + half, top + 4);
        shield.quadTo(cx + half + 6, mid - 5, cx + half + 24, mid);
        shield.quadTo(cx + half + 6, mid + 5, cx + half, bottom - 4);
        shield.lineTo(cx - half, bottom - 4);
        shield.quadTo(cx - half - 6, mid + 5, cx - half - 24, mid);
        shield.quadTo(cx - half - 6, mid - 5, cx - half, top + 4);
        shield.close();
        c.drawPath(shield, fill(t.paper));
        c.drawPath(shield, line(t.gold, 1.1f));

        if (!t.minimal) {
            float room = (right - left) / 2 - half - 24, at = half + 24 + room / 2, r = h * 0.25f;
            for (float x : new float[] {cx - at, cx + at}) {
                c.drawPath(star(x, mid, r), line(t.gold, 1.2f));
                c.drawCircle(x, mid, r * 0.28f, fill(t.gold));
                for (int way = -1; way <= 1; way += 2) {
                    float from = x + way * (r + 5), to = x + way * (room / 2 - 9);
                    c.drawLine(from, mid, to, mid, line(t.gold2, 1f));
                    c.drawPath(diamond(to + way * 3, mid, 3f, 3f), fill(t.gold));
                }
            }
        }

        // the name, word by word: the font's own space is too narrow for a title
        Paint text = fill(t.title);
        text.setTypeface(font);
        text.setTextSize(h * 0.58f);
        String[] word = name.split(" ");
        float gap = text.getTextSize() * 0.32f, wide = gap * (word.length - 1);
        for (String w : word) wide += text.measureText(w);
        float x = cx + wide / 2;
        for (String w : word) {
            x -= text.measureText(w);
            c.drawText(w, x, mid + h * 0.16f, text);
            x -= gap;
        }
    }

    /** the page number: a plain double ring between two short rules */
    static void medallion(Canvas c, MushafThemeEngine.Theme t, float x, float y, String number, Typeface font) {
        c.drawCircle(x, y, 17, fill(t.paper));
        c.drawCircle(x, y, 17, line(t.gold, 1.3f));
        if (!t.minimal) {
            c.drawCircle(x, y, 13.8f, line(t.gold2, 0.8f));
            for (int way = -1; way <= 1; way += 2) {
                c.drawPath(diamond(x + way * 23, y, 4, 4), fill(t.gold));
                c.drawLine(x + way * 30, y, x + way * 58, y, line(t.gold2, 1f));
            }
        }
        Paint text = fill(t.title);
        text.setTypeface(font);
        text.setTextSize(number.length() > 2 ? 14.5f : 17);
        text.setTextAlign(Paint.Align.CENTER);
        c.drawText(number, x, y + text.getTextSize() * 0.35f, text);
    }

    /** the sign that closes an ayah: a small eight-pointed star round a ring, the number clear in the middle */
    static void ayahMark(Canvas c, MushafThemeEngine.Theme t, float x, float y, float r, String number, Typeface font) {
        Path s = star(x, y, r);
        c.drawPath(s, fill(alpha(t.gold, t.light ? 30 : 24)));
        c.drawPath(s, line(t.gold, 1f));
        c.drawCircle(x, y, r * 0.68f, line(t.gold2, 0.7f));
        Paint text = fill(t.title);
        text.setTypeface(font);
        text.setTextSize(r * (number.length() > 2 ? 0.78f : 0.98f));
        text.setTextAlign(Paint.Align.CENTER);
        c.drawText(number, x, y + text.getTextSize() * 0.35f, text);
    }
}
