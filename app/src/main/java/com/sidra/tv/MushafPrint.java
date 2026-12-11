package com.sidra.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * The Mushaf as the Madinah print draws it: the King Fahd Complex's page fonts, one to a page, where each character is a
 * whole word. They are too heavy to ship in the app, so they are downloaded once, in four parts, and kept.
 *
 * Every page's file already says where each line stands. The places were worked out beforehand from the ink of every line,
 * so that no letter or vowel mark of one line touches the next.
 */
final class MushafPrint {
    private static final String BASE = "https://github.com/Diagoo1/Sidra-TV/releases/download/mushaf-v1/";
    private static final String[] SUMS = {
            "c98e8038451292dd7af59853b0f7e87a10f3524b7d9ef84e4160c6e9449d1ecc",
            "3db7e280fd1e3eeb2a68c1cc170e8c477a7a62805763216f54017f9d9de03747",
            "ce6bafa7f674a524b8ef9b57fdda529a0c60a3143132ccfb7caa23899bee2316",
            "458f222cbff90b18e8457355fad7b4994612d991ccb8bae78eee8967c3b0ca0d"};
    private static final long[] BYTES = {35127345, 34208747, 34535863, 34013923};
    /** what the download takes, and what it needs free while it is unpacked */
    static final int MEGABYTES = 138, ON_DISK = 210;
    private static final long NEEDS = 320L * 1024 * 1024;
    private static final float FRAME_HEIGHT = 60;

    private static volatile boolean running;
    private static volatile int percent;
    /** whoever is looking at the download now: the screen that started it may be gone */
    private static volatile Progress watcher;

    private MushafPrint() { }

    private static File dir(Context c) { return new File(c.getFilesDir(), "mushaf-print"); }

    static boolean ready(Context c) { return new File(dir(c), "ready").exists(); }

    static boolean running() { return running; }

    static int percent() { return percent; }

    static void watch(Progress p) { watcher = p; }

    /** the reader chose this look, and it is all here */
    static boolean worn(Context c) { return "print".equals(Prefs.get(c, "mushaf_style", "")) && ready(c); }

    interface Progress {
        void at(int percent);
        /** error is null when everything arrived */
        void done(String error);
    }

    /** fetches what is missing, off the main thread. A part that has arrived is not fetched again */
    static void download(Context context, Progress progress) {
        watcher = progress;
        if (running) return;
        running = true;
        percent = 0;
        final Context c = context.getApplicationContext();
        new Thread(() -> {
            String error = null;
            try {
                File d = dir(c);
                if (!d.isDirectory() && !d.mkdirs()) throw new IOException("storage");
                if (c.getFilesDir().getUsableSpace() < NEEDS) throw new IOException("space");
                long total = 0, had = 0;
                for (long b : BYTES) total += b;
                int shown = -1;
                for (int i = 0; i < SUMS.length; i++) {
                    File got = new File(d, "part-" + (i + 1));
                    if (!got.exists()) {
                        File zip = new File(c.getCacheDir(), "mushaf-" + (i + 1) + ".zip");
                        try {
                            HttpURLConnection h = (HttpURLConnection) new URL(BASE + zip.getName()).openConnection();
                            h.setConnectTimeout(15000);
                            h.setReadTimeout(30000);
                            MessageDigest sum = MessageDigest.getInstance("SHA-256");
                            try {
                                if (h.getResponseCode() != 200) throw new IOException("http " + h.getResponseCode());
                                try (InputStream in = h.getInputStream(); OutputStream out = new FileOutputStream(zip)) {
                                    byte[] buffer = new byte[64 * 1024];
                                    long here = 0;
                                    for (int n; (n = in.read(buffer)) > 0; ) {
                                        out.write(buffer, 0, n);
                                        sum.update(buffer, 0, n);
                                        here += n;
                                        int now = (int) Math.min(99, (had + here) * 100 / total);
                                        if (now != shown) {
                                            shown = percent = now;
                                            Progress w = watcher;
                                            if (w != null) w.at(now);
                                        }
                                    }
                                }
                            } finally { h.disconnect(); }
                            StringBuilder hex = new StringBuilder();
                            for (byte b : sum.digest()) hex.append(String.format("%02x", b & 255));
                            if (!hex.toString().equals(SUMS[i])) throw new IOException("checksum");
                            unzip(zip, d);
                            if (!got.createNewFile()) throw new IOException("storage");
                        } finally { zip.delete(); }
                    }
                    had += BYTES[i];
                }
                if (!new File(d, "ready").createNewFile() && !ready(c)) throw new IOException("storage");
            } catch (IOException | NoSuchAlgorithmException e) {
                error = String.valueOf(e.getMessage());
            }
            running = false;
            Progress w = watcher;
            if (w != null) w.done(error);
        }, "mushaf-print").start();
    }

    private static void unzip(File zip, File to) throws IOException {
        try (ZipInputStream in = new ZipInputStream(new FileInputStream(zip))) {
            byte[] buffer = new byte[64 * 1024];
            for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
                // the parts hold plain file names only
                if (!e.getName().matches("[a-z0-9]+\\.[a-z0-9]+")) throw new IOException("name");
                try (OutputStream out = new FileOutputStream(new File(to, e.getName()))) {
                    for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
                }
            }
        }
    }

    // ---------- drawing ----------

    private static Map<String, String> names;
    private static Typeface namesFace, basmalaFace;
    private static String basmala;
    private static Bitmap frame, medallion;

    private static List<String> read(File f) throws IOException {
        List<String> out = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) out.add(line);
        }
        return out;
    }

    private static synchronized void common(File d) throws IOException {
        if (names != null) return;
        Map<String, String> all = new HashMap<>();
        for (String line : read(new File(d, "names.txt"))) {
            String[] p = line.split("\t");
            all.put(p[0], p[1]);
        }
        namesFace = Typeface.createFromFile(new File(d, "names.ttf"));
        basmalaFace = Typeface.createFromFile(new File(d, "basmala.ttf"));
        basmala = read(new File(d, "basmala.txt")).get(0);
        frame = BitmapFactory.decodeFile(new File(d, "frame.webp").getPath());
        medallion = BitmapFactory.decodeFile(new File(d, "number.png").getPath());
        if (frame == null || medallion == null) throw new IOException("art");
        names = all;
    }

    private static Paint ink(Typeface face, int colour) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
        p.setTypeface(face);
        p.setColor(colour);
        return p;
    }

    /**
     * Draws page 'number' whole: its lines, the surah's frames, what stands above the text and the page's number.
     * false, having drawn nothing, when the page is not here.
     */
    static boolean draw(Context c, Canvas canvas, Mushaf m, int number, Mushaf.Page page, MushafThemeEngine.Theme t) {
        if (!worn(c)) return false;
        File d = dir(c);
        List<String> lines;
        Typeface face;
        try {
            common(d);
            lines = read(new File(d, number + ".txt"));
            face = Typeface.createFromFile(new File(d, number + ".ttf"));
        } catch (IOException | RuntimeException missing) { return false; }

        String[] head = lines.get(0).split("\t");
        float size = Float.parseFloat(head[1]), width = Float.parseFloat(head[2]);
        int hizb = Integer.parseInt(head[3]);
        Paint words = ink(face, t.ink);
        words.setTextSize(size);
        Paint lent = null;
        File lender = new File(d, LENDER + ".ttf");
        if (number == LENDER + 1 && lender.exists()) {
            lent = ink(Typeface.createFromFile(lender), t.ink);
            lent.setTextSize(size);
        }
        // the lines are widened to fill the page from side to side, so they read from across the room
        float wide = Math.max(1f, Math.min(WIDEST, (Mushaf.W - 2f * Mushaf.MARGIN - 6) / width));
        for (int i = 1; i < lines.size(); i++) {
            String[] p = lines.get(i).split("\t");
            float y = Float.parseFloat(p[2]);
            if (p[0].equals("s")) surah(canvas, page, Integer.parseInt(p[3]), y, t);
            else if (p[0].equals("b")) {
                Paint b = ink(basmalaFace, t.ink);
                b.setTextSize(Float.parseFloat(p[3]));
                canvas.save();
                canvas.scale(wide, 1, Mushaf.W / 2f, 0);
                run(canvas, basmala, (Mushaf.W + width(basmala, b)) / 2f, y, b);
                canvas.restore();
            } else {
                int before = page.spots.size();
                canvas.save();
                canvas.scale(wide, 1, Mushaf.W / 2f, 0);
                line(canvas, page, p, y, width, words, lent);
                canvas.restore();
                // the places of the ayat move out with their words
                for (int k = before; k < page.spots.size(); k++) {
                    RectF r = page.spots.get(k).box;
                    r.left = Mushaf.W / 2f + (r.left - Mushaf.W / 2f) * wide;
                    r.right = Mushaf.W / 2f + (r.right - Mushaf.W / 2f) * wide;
                }
            }
        }
        above(c, canvas, m, number, hizb, t);
        number(c, canvas, number, marker(lines), words, lent, wide, t);
        return true;
    }

    private static float width(String glyphs, Paint p) {
        float sum = 0;
        for (int i = 0; i < glyphs.length(); i++) sum += p.measureText(glyphs, i, i + 1);
        return sum;
    }

    /** glyphs one after another leftward from x; returns where they ended */
    private static float run(Canvas c, String glyphs, float x, float y, Paint p) {
        for (int i = 0; i < glyphs.length(); i++) {
            x -= p.measureText(glyphs, i, i + 1);
            c.drawText(glyphs, i, i + 1, x, y, p);
        }
        return x;
    }

    /**
     * The last page's font lacks its ayah numbers. The page before has the same ones, so the file writes them as
     * U+E000 + their place in that page's font.
     */
    private static final int LENDER = 603;

    private static boolean isLent(char g) { return g >= '\uE000' && g < '\uE100'; }

    private static String glyph(char g) { return String.valueOf(isLent(g) ? (char) (0xFC41 + g - 0xE000) : g); }

    /** "t, place, baseline, centred, ayah=glyphs...": one line of the Quran, and the places of its ayat */
    private static void line(Canvas c, Mushaf.Page page, String[] p, float base, float width, Paint paint, Paint lent) {
        boolean centred = p[3].equals("1");
        int n = 0;
        float sum = 0;
        for (int i = 4; i < p.length; i++)
            for (int j = p[i].indexOf('=') + 1; j < p[i].length(); j++) {
                char g = p[i].charAt(j);
                sum += (isLent(g) && lent != null ? lent : paint).measureText(glyph(g));
                n++;
            }
        float gap = centred || n < 2 ? 0 : (width - sum) / (n - 1);
        float x = (Mushaf.W + sum + gap * (n - 1)) / 2f, size = paint.getTextSize();
        for (int i = 4; i < p.length; i++) {
            int eq = p[i].indexOf('='), key = Integer.parseInt(p[i].substring(0, eq));
            float right = x, left = x;
            for (int j = eq + 1; j < p[i].length(); j++) {
                char g = p[i].charAt(j);
                Paint q = isLent(g) && lent != null ? lent : paint;
                String one = glyph(g);
                x -= q.measureText(one);
                c.drawText(one, x, base, q);
                left = x;
                x -= gap;
            }
            page.spots.add(new Mushaf.Spot(key, new RectF(left - 4, base - size * 1.02f, right + 4, base + size * 0.44f)));
            if (!page.ayat.contains(key)) page.ayat.add(key);
        }
    }

    /** the green frame, its two ends kept in shape and only its plain middle stretched, with the surah's name inside */
    private static void surah(Canvas c, Mushaf.Page page, int surah, float middle, MushafThemeEngine.Theme t) {
        float left = Mushaf.MARGIN, right = Mushaf.W - Mushaf.MARGIN;
        float top = middle - FRAME_HEIGHT / 2, bottom = middle + FRAME_HEIGHT / 2;
        int w = frame.getWidth(), h = frame.getHeight();
        int a = Math.round(w * 0.437f), b = Math.round(w * 0.563f);
        float k = FRAME_HEIGHT / h, endLeft = left + a * k, endRight = right - (w - b) * k;
        Paint smooth = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        c.drawBitmap(frame, new Rect(0, 0, a, h), new RectF(left, top, endLeft, bottom), smooth);
        c.drawBitmap(frame, new Rect(a, 0, b, h), new RectF(endLeft - 0.5f, top, endRight + 0.5f, bottom), smooth);
        c.drawBitmap(frame, new Rect(b, 0, w, h), new RectF(endRight, top, right, bottom), smooth);
        title(c, surah, Mushaf.W / 2f, middle, 38, t.ink);
        page.spots.add(new Mushaf.Spot(surah * 1000, new RectF(left, top, right, bottom)));
    }

    /** "سورة" and the surah's name in the print's own lettering, centred on a point */
    private static void title(Canvas c, int surah, float cx, float cy, float size, int colour) {
        String word = names.get("0"), name = names.get(String.valueOf(surah));
        if (word == null || name == null) return;
        Paint p = ink(namesFace, colour);
        p.setTextSize(size);
        Rect box = new Rect();
        p.getTextBounds(name, 0, name.length(), box);
        float space = size * 0.14f, all = p.measureText(word) + space + p.measureText(name);
        float y = cy - (box.top + box.bottom) / 2f, x = cx + all / 2;
        x -= p.measureText(word);
        c.drawText(word, x, y, p);
        c.drawText(name, x - space - p.measureText(name), y, p);
    }

    /** the baseline of what stands above the text: clear of the frame's two rules */
    private static final float HEAD = 56;

    /** above the text: the surah on the right, the juz and the hizb on the left */
    private static void above(Context c, Canvas canvas, Mushaf m, int number, int hizb, MushafThemeEngine.Theme t) {
        Paint p = ink(namesFace, t.title);
        p.setTextSize(28);
        String word = names.get("0"), name = names.get(String.valueOf(m.surahOfPage(number)));
        float x = Mushaf.W - Mushaf.MARGIN - 14, space = 8;
        for (String s : new String[] {word, name}) {
            if (s == null) continue;
            x -= p.measureText(s);
            canvas.drawText(s, x, HEAD, p);
            x -= space;
        }
        Paint plain = new Paint(Paint.ANTI_ALIAS_FLAG);
        plain.setTypeface(Fonts.medium(c));
        plain.setTextSize(18);
        plain.setColor(t.title);
        String part = L.digits(c, (L.ar(c) ? "الحزب " : "Hizb ") + hizb);
        float from = Mushaf.MARGIN + 14;
        canvas.drawText(part, from, HEAD - 1, plain);
        from += plain.measureText(part) + 26;
        for (String s : new String[] {names.get("j" + m.juzOfPage(number)), names.get("j0")}) {
            if (s == null) continue;
            canvas.drawText(s, from, HEAD, p);
            from += p.measureText(s) + space;
        }
    }

    /** one of this page's own ayah numbers: the last sign of an ayah that ends here */
    private static char marker(List<String> lines) {
        int ayah = -1;
        char last = 0;
        for (int i = 1; i < lines.size(); i++) {
            String[] p = lines.get(i).split("\t");
            if (!p[0].equals("t")) continue;
            for (int k = 4; k < p.length; k++) {
                int eq = p[k].indexOf('='), key = Integer.parseInt(p[k].substring(0, eq));
                if (ayah >= 0 && key != ayah) return last;
                ayah = key;
                if (p[k].length() > eq + 1) last = p[k].charAt(p[k].length() - 1);
            }
        }
        return last;
    }

    /**
     * The page's number inside the very ornament that holds an ayah's number, at the same size: the sign is taken from
     * the page's own lettering, the figures in its middle are covered with paper, and the page's number is written there.
     */
    private static void number(Context c, Canvas canvas, int number, char sign, Paint words, Paint lent, float wide, MushafThemeEngine.Theme t) {
        if (sign == 0) return;
        if (hafs == null) hafs = Typeface.createFromAsset(c.getAssets(), "fonts/UthmanicHafs.ttf");
        Paint q = isLent(sign) && lent != null ? lent : words;
        String one = glyph(sign);
        Rect box = new Rect();
        q.getTextBounds(one, 0, one.length(), box);
        float cx = Mushaf.W / 2f, cy = Mushaf.H - 40, w = box.width(), h = box.height();
        canvas.save();
        canvas.scale(wide, 1, cx, 0);
        canvas.drawText(one, cx - box.exactCenterX(), cy - box.exactCenterY(), q);
        Paint paper = new Paint(Paint.ANTI_ALIAS_FLAG);
        paper.setColor(t.paper);
        canvas.drawOval(new RectF(cx - w * 0.34f, cy - h * 0.2f, cx + w * 0.34f, cy + h * 0.2f), paper);
        StringBuilder figures = new StringBuilder();
        for (char d : String.valueOf(number).toCharArray()) figures.append((char) ('\u0660' + d - '0'));
        String s = figures.toString();
        Paint p = ink(hafs, t.ink);
        p.setTextSize(h * 0.62f);
        Rect f = new Rect();
        p.getTextBounds(s, 0, s.length(), f);
        float fit = Math.min(1f, Math.min(w * 0.64f / f.width(), h * 0.36f / f.height()));
        p.setTextSize(h * 0.62f * fit);
        p.getTextBounds(s, 0, s.length(), f);
        canvas.drawText(s, cx - f.exactCenterX(), cy - f.exactCenterY(), p);
        canvas.restore();
    }

    private static final float WIDEST = 1.18f;
    private static Typeface hafs;
}
