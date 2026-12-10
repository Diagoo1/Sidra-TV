package com.sidra.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * The maker's WhatsApp code (wa.me/966533721123): deep blue ink on a pale frosted plate, soft corners. It stays dark on
 * light with a clear margin, which is what a phone camera needs to read it.
 */
final class QrView extends View {
    private static final String[] CODE = {
        "1111111000100001101111111",
        "1000001011100011101000001",
        "1011101010000011001011101",
        "1011101001001001101011101",
        "1011101011101101001011101",
        "1000001010101011001000001",
        "1111111010101010101111111",
        "0000000010110010000000000",
        "1101001100011100001110110",
        "1111010101011110011100001",
        "1100111010011010110010011",
        "0111110011111101001110000",
        "0001101000111111011001011",
        "1101000101010010111101101",
        "0100101001010110000110101",
        "1010100111100110000001010",
        "0001101001000011111111100",
        "0000000010110101100011101",
        "1111111011001111101010011",
        "1000001001000001100011111",
        "1011101001010100111110010",
        "1011101010000110100010100",
        "1011101000100111100011101",
        "1000001010100101110001000",
        "1111111010100110111100011"
    };
    private static final int INK = 0xFF1C2B4A;
    private final Paint paper = new Paint(Paint.ANTI_ALIAS_FLAG), ink = new Paint(Paint.ANTI_ALIAS_FLAG), eye = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    QrView(Context c) {
        super(c);
        ink.setColor(INK);
        eye.setColor(INK);
        paper.setColor(0xE6EEF3FC);
    }

    private void box(Canvas c, float x, float y, float size, float round, Paint p) {
        r.set(x, y, x + size, y + size);
        c.drawRoundRect(r, round, round, p);
    }

    @Override
    protected void onDraw(Canvas c) {
        int n = CODE.length;
        float side = Math.min(getWidth(), getHeight());
        float m = side / (n + 6);   // three cells of margin on every side
        box(c, 0, 0, side, m * 3, paper);
        float from = m * 3;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                boolean corner = (x < 7 && y < 7) || (x >= n - 7 && y < 7) || (x < 7 && y >= n - 7);
                if (!corner && CODE[y].charAt(x) == '1') box(c, from + x * m, from + y * m, m * 1.02f, m * 0.36f, ink);
            }
        }
        // the three big squares in the corners, rounded
        for (int[] at : new int[][] {{0, 0}, {n - 7, 0}, {0, n - 7}}) {
            float x = from + at[0] * m, y = from + at[1] * m;
            box(c, x, y, m * 7, m * 2.2f, ink);
            box(c, x + m, y + m, m * 5, m * 1.4f, paper);
            box(c, x + m * 2, y + m * 2, m * 3, m * 0.9f, eye);
        }
    }
}
