package com.sidra.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Rect;
import android.graphics.Typeface;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Mushaf's page: a border, surah bands and page medallion drawn here (from the same author's Kafr Saad app), and the
 * line breaks of the King Fahd Complex's 1441H print. The professional look writes them in the Complex's Hafs font; the
 * simple look in the lighter Digital Khatt. Sources in assets/mushaf-fine/LICENSES.txt.
 */
final class MushafFine {
    /** the sheet the page is laid out on, then fitted onto Mushaf.W x Mushaf.H */
    private static final float WIDTH = 768, HEIGHT = 1224, TEXT = WIDTH - 68, SIZE = TEXT / 16, LIGHT_SIZE = TEXT / 17.6f, PITCH = 72, HEAD = 86;
    private static final float SY = Mushaf.H / HEIGHT, SX = SY * 1.1f, LEFT = (Mushaf.W - WIDTH * SX) / 2;
    private static final String[] HAFS_BASMALA = {"بِسۡمِ", "ٱللَّهِ", "ٱلرَّحۡمَٰنِ", "ٱلرَّحِيمِ"};
    /** page, line, and how far the line moves so a deep letter clears the tall mark under it */
    private static final int[][] CLEAR = {{22, 7, 3}, {22, 10, 2}, {27, 5, 3}, {52, 5, 3}, {81, 9, 3}, {84, 4, 3}, {94, 14, 2},
            {120, 10, 6}, {136, 5, 3}, {147, 4, 2}, {169, 11, 3}, {206, 2, 2}, {225, 1, 3}, {240, 12, 2}, {253, 14, 2},
            {283, 11, 2}, {321, 13, 6}, {326, 4, 2}, {337, 4, 3}, {379, 8, 2}, {396, 6, 2}, {464, 3, 3}, {464, 12, 3},
            {523, 3, 3}, {538, 2, 4}, {538, 12, 6}, {583, 3, 2}};

    private static String[] pages;
    private static Typeface hafs, surahs, parts;

    private MushafFine() { }

    static boolean simple(Context c) { return "plain".equals(Prefs.get(c, "mushaf_style", "")); }

    /** how much smaller the simple look's letters are set beside the Hafs ones */
    static final float LIGHTER = LIGHT_SIZE / SIZE;

    static Typeface hafs() { return hafs; }

    static String[] basmala(boolean simple) { return simple ? Mushaf.BASMALA.split(" ") : HAFS_BASMALA; }

    /** a page's lines as its file gives them, in the words of the look asked for */
    static String[] lines(Context c, int number, boolean simple) throws IOException {
        load(c);
        String[] lines = pages[number - 1].split("\n");
        if (simple) lines = relined(lines, read(c, "mushaf/" + number + ".txt"));
        for (int i = 0; i < lines.length; i++) lines[i] = signs(lines[i], hafs);
        return lines;
    }

    private static final Pattern FIGURES = Pattern.compile("[\u0660-\u0669]{2,}");
    private static Boolean backwards;

    /**
     * Android 11 and older hand the font a number's figures last first, so 45 closed its ayah as 54 and 154 fell into two
     * signs. There the figures are turned beforehand; the device is asked by measuring, one sign or two.
     */
    static synchronized String signs(String text, Typeface hafs) {
        if (backwards == null) {
            Paint p = text(hafs, 100, 0);
            backwards = p.measureText("\u0661\u0665\u0664") > 1.5f * p.measureText("\u0661");
        }
        if (!backwards) return text;
        StringBuilder b = new StringBuilder(text);
        for (Matcher m = FIGURES.matcher(text); m.find(); ) b.replace(m.start(), m.end(), new StringBuilder(m.group()).reverse().toString());
        return b.toString();
    }

    static synchronized void load(Context c) throws IOException {
        if (pages != null) return;
        hafs = Typeface.createFromAsset(c.getAssets(), "mushaf-fine/MushafHafs.ttf");
        surahs = Typeface.createFromAsset(c.getAssets(), "mushaf-fine/SurahNames.ttf");
        parts = Typeface.createFromAsset(c.getAssets(), "mushaf-fine/DaleelJuz.otf");
        pages = read(c, "mushaf-fine/pages.txt").split("\f");
    }

    private static String read(Context c, String asset) throws IOException {
        try (InputStream in = c.getAssets().open(asset); ByteArrayOutputStream o = new ByteArrayOutputStream()) {
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
            return new String(o.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    /**
     * The simple look's words set on the official lines. Its own file leaves many an ayah's number at the start of the
     * line after the ayah, and splits three words that are written as one; the file itself is kept as released.
     */
    private static String[] relined(String[] official, String own) throws IOException {
        List<String> words = new ArrayList<>(), keys = new ArrayList<>();
        for (String line : own.replace("\r", "").split("\n")) {
            if (!line.startsWith("a\t")) continue;
            String[] part = line.split("\t");
            for (int i = 2; i < part.length; i++) {
                int eq = part[i].indexOf('=');
                String key = part[i].substring(0, eq);
                // a no-break space stands between the two words of 37:130; the font has no sign for it
                for (String w : part[i].substring(eq + 1).split("[ \u00a0]")) {
                    int last = words.size() - 1;
                    if (last >= 0 && joined(key, words.get(last), w)) words.set(last, words.get(last) + w);
                    else { words.add(w); keys.add(key); }
                }
            }
        }
        String[] out = official.clone();
        int n = 0;
        for (int l = 0; l < out.length; l++) {
            if (!out[l].startsWith("a\t")) continue;
            String[] part = out[l].split("\t");
            StringBuilder b = new StringBuilder(part[0]).append('\t').append(part[1]);
            for (int i = 2; i < part.length; i++) {
                int eq = part[i].indexOf('=');
                String key = part[i].substring(0, eq);
                b.append('\t').append(key).append('=');
                int count = part[i].substring(eq + 1).split(" ").length;
                for (int k = 0; k < count; k++, n++) {
                    if (n >= words.size() || !keys.get(n).equals(key)) throw new IOException("text differs");
                    b.append(k == 0 ? "" : " ").append(words.get(n));
                }
            }
            out[l] = b.toString();
        }
        if (n != words.size()) throw new IOException("text differs");
        return out;
    }

    private static String bare(String w) { return w.replaceAll("[^\\p{Lo}]|\u0640", ""); }

    private static boolean joined(String key, String a, String b) {
        if (key.equals("15:7")) return bare(a).equals("لو") && bare(b).equals("ما");
        if (key.equals("27:20")) return bare(a).equals("ما") && bare(b).equals("لي");
        return key.equals("36:22") && bare(a).equals("وما") && bare(b).equals("لي");
    }

    static Paint text(Typeface face, float size, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
        p.setTypeface(face);
        p.setTextSize(size);
        p.setColor(color);
        return p;
    }

    private static int alpha(int color, float a) { return (color & 0xFFFFFF) | (Math.round(a * 255) << 24); }

    /** false, having drawn nothing, when the page's data cannot be read */
    static boolean draw(Context c, Canvas canvas, Mushaf m, int number, Mushaf.Page page, MushafThemeEngine.Theme t) {
        boolean simple = simple(c);
        String[] lines;
        try {
            lines = lines(c, number, simple);
        } catch (IOException | RuntimeException missing) { return false; }
        Typeface face = simple ? m.khatt : hafs;
        float base0 = simple ? LIGHT_SIZE : SIZE;
        canvas.save();
        canvas.translate(LEFT, 0);
        canvas.scale(SX, SY);
        int accent = t.gold;
        frame(canvas, accent);
        heading(canvas, m, number, t);
        number(canvas, number, accent);
        for (int row = 0; row < lines.length; row++) {
            float top = HEAD + ((15 - lines.length) / 2f + row) * PITCH;
            String line = lines[row];
            if (line.startsWith("s\t")) {
                int surah = Integer.parseInt(line.substring(2).trim());
                RectF box = new RectF(WIDTH / 2 - TEXT / 2, top + 3, WIDTH / 2 + TEXT / 2, top + PITCH - 3);
                band(canvas, box, surah, accent, t.ink);
                page.spots.add(new Mushaf.Spot(surah * 1000, fit(box)));
                continue;
            }
            float base = top + PITCH / 2 + 13;
            for (int[] k : CLEAR) if (k[0] == number && k[1] == row) base += k[2];
            List<String> words = new ArrayList<>();
            List<Integer> keys = new ArrayList<>();
            boolean basmala = line.equals("b"), centred = basmala;
            if (basmala) for (String w : basmala(simple)) { words.add(w); keys.add(0); }
            else {
                String[] part = line.split("\t");
                centred = part[1].equals("1");
                for (int i = 2; i < part.length; i++) {
                    int eq = part[i].indexOf('=');
                    String[] k = part[i].substring(0, eq).split(":");
                    int key = Integer.parseInt(k[0]) * 1000 + Integer.parseInt(k[1]);
                    for (String w : part[i].substring(eq + 1).split(" ")) { words.add(w); keys.add(key); }
                }
            }
            line(canvas, page, words, keys, face, base0, basmala, centred, base, t.ink, accent);
        }
        canvas.restore();
        return true;
    }

    private static RectF fit(RectF r) { return new RectF(LEFT + r.left * SX, r.top * SY, LEFT + r.right * SX, r.bottom * SY); }

    /**
     * One line, right to left. As the calligrapher does, a full line is filled by writing its words a little wider or
     * closer and the room between them with them, so no holes open. Ayah signs stay round.
     */
    private static void line(Canvas c, Mushaf.Page page, List<String> words, List<Integer> keys, Typeface face, float standard,
                             boolean basmala, boolean centred, float base, int ink, int accent) {
        int n = words.size();
        String[] s = new String[n];
        boolean[] mark = new boolean[n];
        float[] w = new float[n];
        // the ayah numbers are the Hafs font's own ornament in both looks
        Paint p = text(face, standard, ink), sign = text(hafs, SIZE, accent);
        float size = standard, sum = 0, marks = 0;
        for (int i = 0; i < n; i++) {
            mark[i] = words.get(i).startsWith("\u06dd");
            s[i] = mark[i] ? words.get(i).substring(1) : words.get(i);
            w[i] = (mark[i] ? sign : p).measureText(s[i]);
            if (mark[i]) marks += w[i]; else sum += w[i];
        }
        float gap = basmala ? .30f : .24f, stretch = 1;
        if (!centred || sum + marks + gap * size * (n - 1) > TEXT) {
            float ws = sum / size, ms = marks / size, room = TEXT / standard, shrink = 1;
            int gaps = n - 1;
            // k runs from -1 (as close as it goes) to 1 (as open as it goes)
            float close = (1 - .09f) * ws + ms + (.20f - .07f) * gaps, open = (1 + .09f) * ws + ms + (.20f + .14f) * gaps;
            if (close >= room) { gap = .13f; stretch = .91f; shrink = room / close; }
            else if (open <= room) {
                float more = room - open, letters = Math.min(.08f, more * .6f / ws);
                gap = .34f + (gaps > 0 ? (more - letters * ws) / gaps : 0);
                stretch = 1.09f + letters;
            } else {
                float low = -1, high = 1;
                for (int i = 0; i < 24; i++) {
                    float k = (low + high) / 2;
                    float wide = (1 + .09f * k) * ws + ms + (.20f + (k > 0 ? .14f : .07f) * k) * gaps;
                    if (wide > room) high = k; else low = k;
                }
                gap = .20f + (low > 0 ? .14f : .07f) * low;
                stretch = 1 + .09f * low;
            }
            if (shrink < 1) {
                size *= shrink;
                p.setTextSize(size);
                sign.setTextSize(SIZE * shrink);
                for (int i = 0; i < n; i++) w[i] = (mark[i] ? sign : p).measureText(s[i]);
            }
        }
        gap *= size;
        float total = gap * (n - 1);
        for (int i = 0; i < n; i++) total += w[i] * (mark[i] ? 1 : stretch);
        float x = (WIDTH + total) / 2, right = 0;
        for (int i = 0; i < n; i++) {
            float wide = w[i] * (mark[i] ? 1 : stretch);
            if (i == 0 || !keys.get(i - 1).equals(keys.get(i))) right = x;
            x -= wide;
            c.save();
            c.translate(x, base);
            if (!mark[i]) c.scale(stretch, 1);
            c.drawText(s[i], 0, 0, mark[i] ? sign : p);
            c.restore();
            int key = keys.get(i);
            if (key > 0 && (i == n - 1 || keys.get(i + 1) != key)) {
                page.spots.add(new Mushaf.Spot(key, fit(new RectF(x - 5, base - size * 1.06f, right + 5, base + size * .56f))));
                if (!page.ayat.contains(key)) page.ayat.add(key);
            }
            x -= gap;
        }
    }

    // ---------- above and below the text ----------

    private static final Rect INK = new Rect();

    private static float width(Paint p, int glyph) {
        String s = String.valueOf((char) (0xe000 + glyph));
        p.getTextBounds(s, 0, 1, INK);
        return INK.width();
    }

    /** "سورة" and the name, right to left, their ink starting at 'left' and centred on 'middle' */
    private static void name(Canvas c, int surah, float left, float middle, float gap, Paint p) {
        String word = "\ue000", name = String.valueOf((char) (0xe000 + surah));
        Rect a = new Rect(), b = new Rect();
        p.getTextBounds(word, 0, 1, a);
        p.getTextBounds(name, 0, 1, b);
        float base = middle - (Math.min(a.top, b.top) + Math.max(a.bottom, b.bottom)) / 2f;
        c.drawText(name, left - b.left, base, p);
        c.drawText(word, left + b.width() + gap - a.left, base, p);
    }

    /** "the ayah", written with the signs this font has */
    private static final String AYAH = "\u0627\u0644\u0627\u0653\u064a\u064e\u0629";

    /** above a sheet of any width, in the book's own lettering: the part at the right, the ayah at the left */
    static void above(Canvas c, int juz, int ayah, float left, float right, float middle, float size, int ink) {
        Paint p = text(parts, size, ink), word = text(hafs, size * .62f, ink), digits = new Paint(word);
        digits.setTextSize(size * 1.05f);
        digits.setFontFeatureSettings("'rlig' off, 'liga' off, 'calt' off");   // plain figures, not the sign that closes an ayah
        StringBuilder n = new StringBuilder();
        for (char d : String.valueOf(ayah).toCharArray()) n.append((char) ('\u0660' + d - '0'));
        String part = String.valueOf((char) (0xe000 + juz)), number = n.toString();
        Rect r = new Rect();
        p.getTextBounds(part, 0, 1, r);
        c.drawText(part, right - r.right, middle - r.exactCenterY(), p);
        float base = middle + size * .16f;
        c.drawText(number, left, base, digits);
        c.drawText(AYAH, left + digits.measureText(number) + size * .16f, base, word);
    }

    /** the part on the right, the page's surahs on the left, as printed */
    private static void heading(Canvas c, Mushaf m, int number, MushafThemeEngine.Theme t) {
        Paint j = text(parts, 50, t.ink);
        String glyph = String.valueOf((char) (0xe000 + m.juzOfPage(number)));
        float jw = j.measureText(glyph);
        c.drawText(glyph, WIDTH - 8 - jw, 23 + 50 * .345f, j);
        List<Integer> here = new ArrayList<>();
        for (String line : pages[number - 1].split("\n")) {
            if (line.startsWith("s\t") || line.equals("b")) continue;
            String[] part = line.split("\t");
            for (int i = 2; i < part.length; i++) {
                int s = Integer.parseInt(part[i].substring(0, part[i].indexOf(':')));
                if (!here.contains(s)) here.add(s);
            }
        }
        float size = 40;
        Paint p = text(surahs, size, t.ink);
        float all = -16;
        for (int s : here) all += width(p, 0) + width(p, s) + size * .06f + 16;
        float room = WIDTH - 16 - jw - 24;
        if (all > room) { size *= room / all; p.setTextSize(size); }
        float x = 8;
        for (int i = here.size() - 1; i >= 0; i--) {
            int s = here.get(i);
            name(c, s, x, 23, size * .06f, p);
            x += width(p, 0) + width(p, s) + size * .06f + 16;
        }
    }

    private static void number(Canvas c, int number, int accent) {
        medallion(c, WIDTH / 2, HEIGHT - 27, 48, accent);
        digits(c, number, WIDTH / 2, HEIGHT - 27, 1, accent);
    }

    /** a page's number, to stand in the medallion */
    static void digits(Canvas c, int number, float x, float y, float k, int accent) {
        float size = (number < 100 ? 56 : 46) * k;
        Paint p = text(hafs, size, accent);
        p.setFontFeatureSettings("'rlig' off, 'liga' off, 'calt' off");
        p.setTextAlign(Paint.Align.CENTER);
        StringBuilder s = new StringBuilder();
        for (char d : String.valueOf(number).toCharArray()) s.append((char) ('\u0660' + d - '0'));
        c.drawText(s.toString(), x, y + size * .133f, p);
    }

    static void band(Canvas c, RectF box, int surah, int accent, int ink) {
        float half = box.width() / box.height() * 24;
        ornamentBand(c, box, half, accent);
        float size = box.height() * .62f;
        Paint p = text(surahs, size, ink);
        float gap = size * .06f, wide = width(p, 0) + width(p, surah) + gap;
        float room = half * box.height() / 50 - box.height() * .4f;
        if (wide > room) { p.setTextSize(size *= room / wide); gap = size * .06f; wide = width(p, 0) + width(p, surah) + gap; }
        name(c, surah, box.centerX() - wide / 2, box.centerY(), gap, p);
    }

    // ---------- the ornaments: hairlines in the colour of the ayah signs, the paper seen inside every shape ----------

    private static final float HAIR = 1.7f;

    private static Paint stroke(int color, float width) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
        return p;
    }

    private static void shape(Canvas c, Path path, float size, int ink) {
        Paint clear = new Paint(Paint.ANTI_ALIAS_FLAG);
        clear.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        c.drawPath(path, clear);
        c.drawPath(path, stroke(ink, HAIR / size));
    }

    private static void dot(Canvas c, float x, float y, float r, int ink) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(ink);
        c.drawCircle(x, y, r, p);
    }

    private static Path path(float[]... curves) {
        Path p = new Path();
        p.moveTo(0, 0);
        for (float[] a : curves) p.cubicTo(a[0], a[1], a[2], a[3], a[4], a[5]);
        p.close();
        return p;
    }

    private static float[] f(float... v) { return v; }

    private static final Path LEAF = path(f(5, -7, 13, -9, 19, -6), f(24, -4, 29, -8, 28, -15), f(34, -8, 32, 2, 23, 4), f(28, 5, 31, 9, 30, 13), f(21, 13, 8, 10, 0, 0));
    private static final Path BUD = path(f(3, -6, 9, -7, 15, 0), f(9, 7, 3, 6, 0, 0));

    private static void put(Canvas c, Path p, float x, float y, float turn, float size, boolean flip, int ink) {
        c.save();
        c.translate(x, y);
        c.rotate((float) Math.toDegrees(turn));
        c.scale(size, flip ? -size : size);
        shape(c, p, size, ink);
        c.restore();
    }

    private static void flower(Canvas c, float r, int ink) {
        for (int i = 0; i < 8; i++) {
            c.save();
            c.rotate(45 * i);
            Path p = new Path();
            p.moveTo(r * .24f, 0);
            p.cubicTo(r * .34f, -r * .42f, r * .78f, -r * .36f, r, 0);
            p.cubicTo(r * .78f, r * .36f, r * .34f, r * .42f, r * .24f, 0);
            p.close();
            shape(c, p, 1, ink);
            c.drawLine(r * .46f, 0, r * .72f, 0, stroke(ink, HAIR * .7f));
            c.restore();
        }
        Path heart = new Path();
        heart.addCircle(0, 0, r * .24f, Path.Direction.CW);
        shape(c, heart, 1, ink);
        dot(c, 0, 0, r * .08f, ink);
    }

    /** a tendril that winds around a point and closes on a small bloom */
    private static void scroll(Canvas c, float cx, float cy, float r, float from, float way, int ink) {
        Path p = new Path();
        for (int i = 0; i <= 48; i++) {
            float t = i / 48f, d = r * (1 - .74f * t);
            double a = from + way * t * 1.3 * 2 * Math.PI;
            float x = cx + (float) Math.cos(a) * d, y = cy + (float) Math.sin(a) * d;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        c.drawPath(p, stroke(ink, HAIR));
        for (float t : new float[] {.16f, .36f, .55f}) {
            float a = from + way * t * 1.3f * 2 * (float) Math.PI, d = r * (1 - .74f * t);
            put(c, BUD, cx + (float) Math.cos(a) * d, cy + (float) Math.sin(a) * d, a - way * .55f, .62f - t * .25f, false, ink);
        }
        dot(c, cx, cy, r * .13f, ink);
    }

    /** one end of a surah's band, 'length' wide, its outer edge at the origin */
    private static void end(Canvas c, float length, int ink) {
        float mid = length * .48f, pi = (float) Math.PI;
        c.save();
        c.translate(mid, 0);
        c.drawCircle(0, 0, 33, stroke(ink, HAIR));
        c.drawCircle(0, 0, 29, stroke(ink, HAIR * .7f));
        flower(c, 24, ink);
        c.restore();
        for (int up = 1; up >= -1; up -= 2) {
            c.save();
            c.scale(1, up);
            float ox = mid - 62, oy = -21, ix = mid + 62, iy = -20;
            scroll(c, ox, oy, 17, .55f, -1, ink);
            scroll(c, ix, iy, 17, pi - .55f, 1, ink);
            Path stem = new Path();
            stem.moveTo(ox + 14.5f, oy + 9);
            stem.cubicTo(mid - 38, -4, mid - 34, -38, mid, -38.5f);
            stem.cubicTo(mid + 34, -38, mid + 38, -4, ix - 14.5f, iy + 9);
            c.drawPath(stem, stroke(ink, HAIR));
            put(c, LEAF, ox + 16, -26, -.95f, .56f, false, ink);
            put(c, LEAF, ix - 16, -26, pi + .95f, .56f, true, ink);
            put(c, LEAF, ox - 15, -27, pi + 1.2f, .5f, true, ink);
            put(c, LEAF, ix + 17, -24, -.32f, .8f, false, ink);
            put(c, BUD, ix + 42, -34, -.12f, 1.1f, false, ink);
            c.restore();
        }
        put(c, BUD, mid - 38, 0, pi, 1.7f, false, ink);
        put(c, BUD, mid + 38, 0, 0, 1.7f, false, ink);
        dot(c, mid - 71, 0, 1.9f, ink);
        dot(c, mid + 71, 0, 1.9f, ink);
        put(c, BUD, mid + 80, 0, 0, 1.2f, false, ink);
        put(c, BUD, mid - 77, 0, pi, .7f, false, ink);
    }

    private static Path window(float half, float grow) {
        float w = half + grow, h = 37 + grow;
        Path out = new Path();
        for (int s = 1; s >= -1; s -= 2) {
            Path p = new Path();
            p.moveTo(0, -h);
            p.lineTo(s * (w - 44), -h);
            p.cubicTo(s * (w - 35), -h, s * (w - 33), -h + 7, s * (w - 33), -h + 12);
            p.cubicTo(s * (w - 22), -h + 9, s * (w - 14), -h + 18, s * (w - 15), -11);
            p.cubicTo(s * (w - 9), -10, s * (w - 3), -5, s * w, 0);
            p.cubicTo(s * (w - 3), 5, s * (w - 9), 10, s * (w - 15), 11);
            p.cubicTo(s * (w - 14), h - 18, s * (w - 22), h - 9, s * (w - 33), h - 12);
            p.cubicTo(s * (w - 33), h - 7, s * (w - 35), h, s * (w - 44), h);
            p.lineTo(0, h);
            p.close();
            if (s == 1) out.set(p); else out.op(p, Path.Op.UNION);
        }
        return out;
    }

    private static void ornamentBand(Canvas c, RectF box, float windowHalf, int ink) {
        float u = box.height() / 100, half = box.width() / u / 2;
        c.saveLayer(box.left - 2, box.top - 2, box.right + 2, box.bottom + 2, null);
        c.translate(box.centerX(), box.centerY());
        c.scale(u, u);
        c.drawRect(-half + 1, -49, half - 1, 49, stroke(ink, 2));
        c.drawRect(-half + 6, -44, half - 6, 44, stroke(ink, HAIR * .7f));
        float inner = half - 6.5f;
        c.save();
        c.clipRect(-half + 6.5f, -43.5f, half - 6.5f, 43.5f);
        for (int side = -1; side <= 1; side += 2) {
            c.save();
            c.scale(side, 1);
            c.translate(inner, 0);
            c.scale(-1, 1);
            end(c, inner - windowHalf, ink);
            c.restore();
        }
        c.restore();
        shape(c, window(windowHalf, 3), 1, ink);
        c.drawPath(window(windowHalf, -1.5f), stroke(ink, HAIR * .7f));
        c.restore();
    }

    private static void medallion(Canvas c, float x, float y, float height, int ink) {
        c.saveLayer(x - height * 1.2f, y - height * .65f, x + height * 1.2f, y + height * .65f, null);
        c.translate(x, y);
        c.scale(height / 100, height / 100);
        for (int side = -1; side <= 1; side += 2) {
            c.save();
            c.scale(side, 1);
            put(c, LEAF, 50, -3, -.62f, 1.05f, false, ink);
            put(c, LEAF, 50, 3, .62f, 1.05f, true, ink);
            put(c, BUD, 56, 0, 0, 2.1f, false, ink);
            c.restore();
        }
        Path rim = new Path();
        rim.addCircle(0, 0, 43, Path.Direction.CW);
        for (int i = 0; i < 12; i++) {
            double a = Math.PI / 6 * i;
            Path lobe = new Path();
            lobe.addCircle((float) Math.cos(a) * 40, (float) Math.sin(a) * 40, 11, Path.Direction.CW);
            rim.op(lobe, Path.Op.UNION);
        }
        shape(c, rim, 1, ink);
        for (int i = 0; i < 12; i++) {
            double a = Math.PI / 6 * i;
            dot(c, (float) Math.cos(a) * 43, (float) Math.sin(a) * 43, 2, ink);
        }
        c.drawCircle(0, 0, 36, stroke(ink, HAIR));
        c.drawCircle(0, 0, 32.5f, stroke(ink, HAIR * .7f));
        c.restore();
    }

    private static final Path PETAL = path0();
    private static Path path0() {
        Path p = new Path();
        p.moveTo(.8f, 0);
        p.cubicTo(1.6f, -2.1f, 3.4f, -2, 4.6f, 0);
        p.cubicTo(3.4f, 2, 1.6f, 2.1f, .8f, 0);
        p.close();
        return p;
    }

    private static Path edges, vine;

    /** the border: pointed lobes, a vine with small flowers and two lines, open below for the page's number */
    private static synchronized void frame(Canvas c, int ink) {
        if (edges == null) build(new RectF(3, 50, WIDTH - 3, HEIGHT - 13), 58);
        c.drawPath(vine, stroke(ink, .8f));
        c.drawPath(edges, stroke(ink, 1.15f));
    }

    /** the same border and medallion around a sheet of any size; the medallion's middle stands 14 above the lower edge */
    static synchronized void border(Canvas c, RectF box, int ink) {
        Path e = edges, v = vine;
        build(box, 58);
        c.drawPath(vine, stroke(ink, .8f));
        c.drawPath(edges, stroke(ink, 1.15f));
        edges = e;
        vine = v;
        medallion(c, box.centerX(), box.bottom - 14, 48, ink);
    }

    private static final float CORNER = 30;

    private static void side(float x, float y, float degrees, float length) {
        int n = Math.max(1, Math.round(length / 34));
        float l = length / n;
        Path e = new Path(), v = new Path();
        e.moveTo(0, 7);
        for (int i = 0; i < n; i++) {
            float a = i * l, m = a + l / 2;
            e.cubicTo(a + l * .06f, 2.6f, a + l * .36f, 3.2f, m, 0);
            e.cubicTo(m + l * .14f, 3.2f, m + l * .44f, 2.6f, a + l, 7);
            v.moveTo(a, 12);
            v.cubicTo(a + l * .12f, 7, a + l * .24f, 7.4f, m - 4.2f, 12.4f);
            v.moveTo(a + l, 12);
            v.cubicTo(a + l * .88f, 7, a + l * .76f, 7.4f, m + 4.2f, 12.4f);
            v.moveTo(a, 12);
            v.cubicTo(a + l * .12f, 17, a + l * .22f, 17.4f, a + l * .3f, 14.6f);
            v.moveTo(a + l, 12);
            v.cubicTo(a + l * .88f, 17, a + l * .78f, 17.4f, a + l * .7f, 14.6f);
            for (int k = 0; k < 4; k++) {
                Matrix r = new Matrix();
                r.setRotate(90 * k);
                r.postTranslate(m, 12.4f);
                v.addPath(PETAL, r);
            }
            v.addCircle(a, 12, 1.7f, Path.Direction.CW);
            v.addCircle(m, 4.6f, .7f, Path.Direction.CW);
        }
        v.addCircle(length, 12, 1.7f, Path.Direction.CW);
        e.moveTo(0, 21);
        e.lineTo(length, 21);
        v.moveTo(0, 25);
        v.lineTo(length, 25);
        place(x, y, degrees, e, v);
    }

    private static void corner(float x, float y, float degrees) {
        Path e = new Path(), v = new Path();
        e.moveTo(7, CORNER);
        e.cubicTo(2.6f, 26, 3, 14, 1.5f, 1.5f);
        e.cubicTo(14, 3, 26, 2.6f, CORNER, 7);
        e.moveTo(21, CORNER);
        e.lineTo(21, 21);
        e.lineTo(CORNER, 21);
        v.moveTo(25, CORNER);
        v.lineTo(25, 25);
        v.lineTo(CORNER, 25);
        v.addCircle(12.4f, 12.4f, 1.5f, Path.Direction.CW);
        for (int k = 0; k < 8; k++) {
            Matrix r = new Matrix();
            r.setScale(1.35f, 1.1f);
            r.postRotate(45 * k);
            r.postTranslate(12.4f, 12.4f);
            v.addPath(PETAL, r);
        }
        place(x, y, degrees, e, v);
    }

    private static void place(float x, float y, float degrees, Path e, Path v) {
        Matrix m = new Matrix();
        m.setRotate(degrees);
        m.postTranslate(x, y);
        edges.addPath(e, m);
        vine.addPath(v, m);
    }

    private static void build(RectF b, float gap) {
        edges = new Path();
        vine = new Path();
        float w = b.width() - 2 * CORNER, h = b.height() - 2 * CORNER, half = w / 2 - gap, mid = b.centerX();
        side(b.left + CORNER, b.top, 0, w);
        side(b.right, b.top + CORNER, 90, h);
        side(b.left, b.bottom - CORNER, -90, h);
        side(b.right - CORNER, b.bottom, 180, half);
        side(mid - gap, b.bottom, 180, half);
        corner(b.left, b.top, 0);
        corner(b.right, b.top, 90);
        corner(b.right, b.bottom, 180);
        corner(b.left, b.bottom, -90);
        for (int way = -1; way <= 1; way += 2) {
            float x = mid + way * gap, y = b.bottom;
            edges.moveTo(x, y - 7);
            edges.cubicTo(x - way * 2, y - 11, x - way * 5, y - 13, x - way * 10, y - 14);
            edges.cubicTo(x - way * 5, y - 15, x - way * 2, y - 17, x, y - 21);
            vine.moveTo(x, y - 25);
            vine.lineTo(x, y - 21);
        }
    }
}
