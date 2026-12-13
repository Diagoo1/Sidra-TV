package com.sidra.tv;

import java.nio.charset.StandardCharsets;

/**
 * A small QR code maker for the addresses Sidra shows: bytes, error level L, versions 1 to 5 (one block each, up to 106 bytes),
 * mask 0. Enough for a local address, and no library.
 */
final class Qr {
    private Qr() { }

    private static final int[] DATA = {19, 34, 55, 80, 108}, ECC = {7, 10, 15, 20, 26};

    /** true is a dark module; null where the text is too long */
    static boolean[][] make(String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        int v = 0;
        while (v < 5 && bytes.length > DATA[v] - 2) v++;
        if (v == 5) return null;
        int[] data = new int[DATA[v]];
        int[] at = {0};
        put(data, at, 4, 4);                       // byte mode
        put(data, at, bytes.length, 8);
        for (byte b : bytes) put(data, at, b & 255, 8);
        put(data, at, 0, Math.min(4, data.length * 8 - at[0]));
        for (int i = (at[0] + 7) / 8, k = 0; i < data.length; i++, k++) data[i] = k % 2 == 0 ? 0xEC : 0x11;
        int[] ecc = remainder(data, ECC[v]);
        int[] all = new int[data.length + ecc.length];
        System.arraycopy(data, 0, all, 0, data.length);
        System.arraycopy(ecc, 0, all, data.length, ecc.length);

        int n = 21 + 4 * v;
        boolean[][] m = new boolean[n][n], fixed = new boolean[n][n];
        for (int i = 0; i < n; i++) { set(m, fixed, 6, i, i % 2 == 0); set(m, fixed, i, 6, i % 2 == 0); }
        finder(m, fixed, 3, 3);
        finder(m, fixed, n - 4, 3);
        finder(m, fixed, 3, n - 4);
        if (v > 0) for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) set(m, fixed, n - 7 + dx, n - 7 + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
        format(m, fixed, n);
        int bit = 0;
        for (int right = n - 1; right >= 1; right -= 2) {
            if (right == 6) right = 5;
            for (int step = 0; step < n; step++) {
                for (int j = 0; j < 2; j++) {
                    int x = right - j, y = ((right + 1) & 2) == 0 ? n - 1 - step : step;
                    if (fixed[y][x]) continue;
                    boolean dark = bit < all.length * 8 && ((all[bit / 8] >> (7 - bit % 8)) & 1) != 0;
                    bit++;
                    m[y][x] = dark ^ ((x + y) % 2 == 0);
                }
            }
        }
        return m;
    }

    private static void put(int[] to, int[] at, int value, int bits) {
        for (int i = bits - 1; i >= 0; i--, at[0]++) if (((value >> i) & 1) != 0) to[at[0] / 8] |= 1 << (7 - at[0] % 8);
    }

    private static void set(boolean[][] m, boolean[][] fixed, int x, int y, boolean dark) { m[y][x] = dark; fixed[y][x] = true; }

    private static void finder(boolean[][] m, boolean[][] fixed, int cx, int cy) {
        for (int dy = -4; dy <= 4; dy++) for (int dx = -4; dx <= 4; dx++) {
            int x = cx + dx, y = cy + dy, d = Math.max(Math.abs(dx), Math.abs(dy));
            if (x >= 0 && y >= 0 && x < m.length && y < m.length) set(m, fixed, x, y, d != 2 && d != 4);
        }
    }

    /** level L with mask 0, written twice beside the finders */
    private static void format(boolean[][] m, boolean[][] fixed, int n) {
        int bits = 0x77C4;
        for (int i = 0; i <= 5; i++) set(m, fixed, 8, i, bit(bits, i));
        set(m, fixed, 8, 7, bit(bits, 6));
        set(m, fixed, 8, 8, bit(bits, 7));
        set(m, fixed, 7, 8, bit(bits, 8));
        for (int i = 9; i < 15; i++) set(m, fixed, 14 - i, 8, bit(bits, i));
        for (int i = 0; i < 8; i++) set(m, fixed, n - 1 - i, 8, bit(bits, i));
        for (int i = 8; i < 15; i++) set(m, fixed, 8, n - 15 + i, bit(bits, i));
        set(m, fixed, 8, n - 8, true);
    }

    private static boolean bit(int v, int i) { return ((v >> i) & 1) != 0; }

    /** Reed-Solomon over GF(256) with 0x11D */
    private static int[] remainder(int[] data, int degree) {
        int[] div = new int[degree];
        div[degree - 1] = 1;
        int root = 1;
        for (int i = 0; i < degree; i++) {
            for (int j = 0; j < degree; j++) {
                div[j] = times(div[j], root);
                if (j + 1 < degree) div[j] ^= div[j + 1];
            }
            root = times(root, 2);
        }
        int[] r = new int[degree];
        for (int b : data) {
            int f = b ^ r[0];
            System.arraycopy(r, 1, r, 0, degree - 1);
            r[degree - 1] = 0;
            for (int j = 0; j < degree; j++) r[j] ^= times(div[j], f);
        }
        return r;
    }

    private static int times(int x, int y) {
        int z = 0;
        for (int i = 7; i >= 0; i--) { z = (z << 1) ^ ((z >>> 7) * 0x11D); z ^= ((y >>> i) & 1) * x; }
        return z & 255;
    }
}
