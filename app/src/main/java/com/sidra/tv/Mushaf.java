package com.sidra.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The Mushaf's pages: the Madinah print's 604 pages of fifteen lines, set as text in the Digital Khatt font (data from QUL).
 * Each page is a small file of its own, so only the pages on screen are ever read. A page is drawn once into a picture;
 * the places of its ayat are remembered so one can be lit. Colours come from MushafThemeEngine, ornament from OrnamentRenderer.
 *
 * The measures below were taken from the text itself, all 604 pages, on the television: a line needs about 1.7 times the
 * letter size from the next one, or the vowel marks of the two touch.
 */
final class Mushaf {
    static final int PAGES = 604;
    /** a page on the 1920 x 1080 grid: as large as the screen allows, so it can be read from across the room */
    static final int W = 812, H = 1064;
    /** from the page's side to the text, past the frame */
    static final int MARGIN = 48;
    static final int TEXT_WIDTH = W - 2 * MARGIN;
    /** the fifteen lines start here, each LINE below the one before */
    static final float TEXT_TOP = 60, LINE = 62.9f;
    /** where a line's letters stand, from the top of its place */
    static final float BASE = 43;
    /** one size for the whole Mushaf */
    static final float SIZE = TEXT_WIDTH / 19.45f;

    private static final String BASMALA = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ";
    private static final String[] JUZ_AR = {"الأول", "الثاني", "الثالث", "الرابع", "الخامس", "السادس", "السابع", "الثامن", "التاسع", "العاشر",
            "الحادي عشر", "الثاني عشر", "الثالث عشر", "الرابع عشر", "الخامس عشر", "السادس عشر", "السابع عشر", "الثامن عشر", "التاسع عشر", "العشرون",
            "الحادي والعشرون", "الثاني والعشرون", "الثالث والعشرون", "الرابع والعشرون", "الخامس والعشرون", "السادس والعشرون", "السابع والعشرون", "الثامن والعشرون", "التاسع والعشرون", "الثلاثون"};

    /** one ayah's words on one line */
    static final class Spot {
        final int key;   // surah * 1000 + ayah
        final RectF box;
        Spot(int key, RectF box) { this.key = key; this.box = box; }
    }

    static final class Page {
        Bitmap picture;
        final List<Spot> spots = new ArrayList<>();
        /** the ayat on the page, in reading order */
        final List<Integer> ayat = new ArrayList<>();
    }

    /** one of a page's lines as the data gives it: a surah's title, the basmala, or words */
    static final class Row {
        int surah;            // above 0: the title of this surah
        boolean basmala, centred;
        String[] words;
        int[] keys;           // each word's ayah
    }

    /** where a line's words go: their size, and each one's left edge and width */
    static final class Set {
        float size;
        float[] x, w;
    }

    final int[] surahPage = new int[115], surahAyat = new int[115];
    final int[] juzKey = new int[30], juzPage = new int[30];
    private final int[][] ayahPage = new int[115][];
    final String[] names;
    /** always Arabic, for the panel that opens a surah */
    private final String[] arabic;

    private final Context context;
    private final boolean ar;
    final Typeface khatt;

    Mushaf(Context c) throws IOException {
        context = c.getApplicationContext();
        ar = L.ar(c);
        try (BufferedReader r = open("mushaf/index.txt")) {
            String[] s = r.readLine().split(" ");
            for (int i = 0; i < 114; i++) {
                String[] p = s[i].split(":");
                surahPage[i + 1] = Integer.parseInt(p[0]);
                surahAyat[i + 1] = Integer.parseInt(p[1]);
            }
            String[] k = r.readLine().split(" "), jp = r.readLine().split(" ");
            for (int i = 0; i < 30; i++) {
                String[] p = k[i].split(":");
                juzKey[i] = Integer.parseInt(p[0]) * 1000 + Integer.parseInt(p[1]);
                juzPage[i] = Integer.parseInt(jp[i]);
            }
            for (int i = 1; i <= 114; i++) {
                String[] p = r.readLine().split(" ");
                ayahPage[i] = new int[p.length];
                for (int a = 0; a < p.length; a++) ayahPage[i][a] = Integer.parseInt(p[a]);
            }
        }
        names = list(ar ? "suwar_ar.json" : "suwar_en.json");
        arabic = ar ? names : list("suwar_ar.json");
        khatt = Typeface.createFromAsset(context.getAssets(), "mushaf/khatt.otf");
    }

    private BufferedReader open(String asset) throws IOException {
        return new BufferedReader(new InputStreamReader(context.getAssets().open(asset), StandardCharsets.UTF_8));
    }

    private String[] list(String asset) throws IOException {
        String[] out = new String[115];
        try (BufferedReader r = open(asset)) {
            StringBuilder b = new StringBuilder();
            for (String line; (line = r.readLine()) != null; ) b.append(line);
            org.json.JSONArray a = new org.json.JSONArray(b.toString());
            for (int i = 0; i < 114; i++) out[i + 1] = a.getString(i);
        } catch (org.json.JSONException e) { throw new IOException(e); }
        return out;
    }

    String[] arabicNames() { return arabic; }

    int pageOf(int key) {
        int s = key / 1000, a = key % 1000;
        if (s < 1 || s > 114 || a < 1 || a > surahAyat[s]) return 1;
        return ayahPage[s][a - 1];
    }

    /** 1..30 */
    int juzOfPage(int page) {
        int j = 0;
        while (j < 29 && juzPage[j + 1] <= page) j++;
        return j + 1;
    }

    String juzName(int juz) { return ar ? "الجزء " + JUZ_AR[juz - 1] : "Juz " + juz; }

    /** the surah that the page is in at its top */
    int surahOfPage(int page) {
        int s = 1;
        while (s < 114 && (surahPage[s + 1] < page || (surahPage[s + 1] == page && ayahPage[s + 1][0] == page && ayahPage[s][surahAyat[s] - 1] < page))) s++;
        return s;
    }

    List<Row> rows(int page) {
        List<Row> out = new ArrayList<>();
        try (BufferedReader r = open("mushaf/" + page + ".txt")) {
            for (String line; (line = r.readLine()) != null; ) {
                Row row = new Row();
                if (line.startsWith("s\t")) row.surah = Integer.parseInt(line.substring(2));
                else if (line.equals("b")) {
                    row.basmala = row.centred = true;
                    row.words = BASMALA.split(" ");
                    row.keys = new int[row.words.length];
                } else {
                    String[] part = line.split("\t");
                    row.centred = part[1].equals("1");
                    List<String> words = new ArrayList<>();
                    List<Integer> keys = new ArrayList<>();
                    for (int i = 2; i < part.length; i++) {
                        int eq = part[i].indexOf('=');
                        String[] k = part[i].substring(0, eq).split(":");
                        int key = Integer.parseInt(k[0]) * 1000 + Integer.parseInt(k[1]);
                        for (String w : part[i].substring(eq + 1).split(" ")) {
                            words.add(w);
                            keys.add(key);
                        }
                    }
                    row.words = words.toArray(new String[0]);
                    row.keys = new int[keys.size()];
                    for (int i = 0; i < row.keys.length; i++) row.keys[i] = keys.get(i);
                }
                out.add(row);
            }
        } catch (IOException ignored) { }
        return out;
    }

    /** one ayah's words as the pages hold them, without its number; an ayah may run over a page's edge */
    String ayahText(int key) {
        StringBuilder b = new StringBuilder();
        int p = pageOf(key);
        for (int page = Math.max(1, p - 1); page <= Math.min(PAGES, p + 1); page++)
            for (Row row : rows(page)) {
                if (row.words == null) continue;
                for (int i = 0; i < row.words.length; i++)
                    if (row.keys[i] == key && !isMark(row.words[i])) b.append(b.length() == 0 ? "" : " ").append(row.words[i]);
            }
        return b.toString();
    }

    static boolean isMark(String word) { return word.charAt(0) == '۝'; }

    /**
     * Places a line's words, right to left. Letters are never squeezed or stretched: a full line is filled by the room
     * between its words. The few lines too long for the page at the common size are set a little smaller, whole.
     */
    static Set set(Row row, Paint q) {
        int n = row.words.length;
        Set s = new Set();
        s.x = new float[n];
        s.w = new float[n];
        q.setTextSize(SIZE);
        float sum = 0;
        for (int i = 0; i < n; i++) {
            s.w[i] = isMark(row.words[i]) ? SIZE * 0.9f : q.measureText(row.words[i]);
            sum += s.w[i];
        }
        float gap = SIZE * (row.basmala ? 0.32f : row.centred ? 0.24f : 0.16f), k = 1;
        if (sum + gap * (n - 1) > TEXT_WIDTH) k = TEXT_WIDTH / (sum + gap * (n - 1));
        s.size = SIZE * k;
        if (k < 1) {
            // measured again at the size it will be drawn: a smaller size is not quite proportional
            q.setTextSize(s.size);
            sum = 0;
            for (int i = 0; i < n; i++) {
                s.w[i] = isMark(row.words[i]) ? s.size * 0.9f : q.measureText(row.words[i]);
                sum += s.w[i];
            }
            gap = n > 1 ? (TEXT_WIDTH - sum) / (n - 1) : 0;
        } else if (!row.centred && n > 1) gap = (TEXT_WIDTH - sum) / (n - 1);
        float total = sum + gap * (n - 1);
        float x = (W + total) / 2f;
        for (int i = 0; i < n; i++) {
            x -= s.w[i];
            s.x[i] = x;
            x -= gap;
        }
        return s;
    }

    /** the top of line i of a page that has this many; the two opening pages have fewer and sit in the middle */
    static float top(int i, int lines) { return TEXT_TOP + (15 - lines) * LINE / 2f + i * LINE; }

    /**
     * The places in the whole Mushaf where a deep letter still met a tall mark below it by a hair: page, line, and how
     * far that line moves (down when positive) to clear it. Found by comparing the ink of every pair of lines.
     */
    private static final int[][] CLEAR = {
            {18, 10, 4}, {34, 5, 3}, {45, 2, 2}, {45, 11, 1}, {64, 10, 2}, {77, 1, 1}, {84, 4, 2}, {89, 5, 1},
            {99, 1, 1}, {105, 3, 1}, {106, 7, 2}, {123, 1, 1}, {136, 5, 2}, {140, 13, -3}, {140, 14, 6}, {166, 7, 2},
            {178, 7, 1}, {190, 14, 1}, {197, 6, 1}, {210, 11, 2}, {214, 6, 4}, {245, 9, 1}, {253, 11, 2}, {259, 1, 4},
            {261, 14, 1}, {293, 2, 1}, {300, 2, 2}, {302, 14, 2}, {321, 13, 2}, {326, 3, 1}, {336, 4, 1}, {337, 4, 3},
            {380, 2, 1}, {410, 14, 5}, {417, 5, 2}, {430, 11, 1}, {434, 6, -3}, {437, 3, 2}, {443, 14, 1}, {447, 12, 1},
            {458, 2, -2}, {481, 2, 1}, {506, 13, -3}, {523, 3, 1}, {531, 3, -3}, {532, 1, 2}, {543, 13, 1}, {545, 8, 1},
            {551, 8, 1}, {564, 4, -2}, {590, 4, 1}, {600, 5, 1}};

    /** where line i's letters stand. The basmala sits a little low, to stand clear of the surah's panel */
    static float baseline(int page, Row row, int i, int lines) {
        float y = top(i, lines) + BASE + (row.basmala ? 3 : 0);
        for (int[] c : CLEAR) if (c[0] == page && c[1] == i) y += c[2];
        return y;
    }

    /** the words of a line, and the signs closing its ayat, onto a canvas with the letters standing at 'base' */
    void words(Canvas c, Row row, Set s, float base, Paint q, MushafThemeEngine.Theme t) {
        q.setTextSize(s.size);
        for (int j = 0; j < row.words.length; j++) {
            String word = row.words[j];
            if (isMark(word)) {
                String num = word.substring(1);
                OrnamentRenderer.ayahMark(c, t, s.x[j] + s.w[j] / 2, base - s.size * 0.30f, s.size * 0.43f, L.western(context) ? western(num) : num, Fonts.bold(context));
            } else c.drawText(word, s.x[j], base, q);
        }
    }

    /** draws a page. u is screen pixels per grid unit */
    Page draw(int number, int theme, float u) {
        Page page = new Page();
        MushafThemeEngine.Theme t = MushafThemeEngine.ALL[theme];
        page.picture = Bitmap.createBitmap(Math.round(W * u), Math.round(H * u), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(page.picture);
        c.scale(u, u);
        OrnamentRenderer.paper(c, t, W, H, number % 2 == 1, u);
        OrnamentRenderer.frame(c, t, W, H);
        // the print's own pages, once they have been downloaded
        if (MushafPrint.draw(context, c, this, number, page, t)) return page;

        // above the text: the surah on one side, the juz on the other
        Paint head = new Paint(Paint.ANTI_ALIAS_FLAG);
        head.setTypeface(Fonts.medium(context));
        head.setTextSize(19);
        head.setColor(t.title);
        String sName = (ar ? "سورة " : "Surah ") + names[surahOfPage(number)], jName = juzName(juzOfPage(number));
        head.setTextAlign(Paint.Align.RIGHT);
        c.drawText(ar ? sName : jName, W - MARGIN - 4, 45, head);
        head.setTextAlign(Paint.Align.LEFT);
        c.drawText(ar ? jName : sName, MARGIN + 4, 45, head);
        OrnamentRenderer.medallion(c, t, W / 2f, H - 34, L.digits(context, String.valueOf(number)), Fonts.bold(context));

        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setTypeface(khatt);
        q.setColor(t.ink);
        Rect ink = new Rect();
        List<Row> rows = rows(number);
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            float top = top(i, rows.size());
            if (row.surah > 0) {
                OrnamentRenderer.surahHeader(c, t, MARGIN, W - MARGIN, top + 4, top + LINE - 11, "سورة " + arabic[row.surah], khatt);
                page.spots.add(new Spot(row.surah * 1000, new RectF(MARGIN, top + 4, W - MARGIN, top + LINE - 11)));
                continue;
            }
            Set s = set(row, q);
            float base = baseline(number, row, i, rows.size());
            words(c, row, s, base, q, t);
            if (row.basmala) continue;
            // the light behind an ayah follows its own words: their ink, not the whole line
            q.setTextSize(s.size);
            float from = 0, to = 0;
            for (int j = 0; j < row.words.length; j++) {
                float left = s.x[j], right = s.x[j] + s.w[j];
                if (!isMark(row.words[j])) {
                    q.getTextBounds(row.words[j], 0, row.words[j].length(), ink);
                    left = Math.min(left, s.x[j] + ink.left);
                    right = Math.max(right, s.x[j] + ink.right);
                }
                boolean first = j == 0 || row.keys[j - 1] != row.keys[j];
                from = first ? left : Math.min(from, left);
                to = first ? right : Math.max(to, right);
                if (j == row.words.length - 1 || row.keys[j + 1] != row.keys[j]) {
                    page.spots.add(new Spot(row.keys[j], new RectF(from - 4, base - s.size * 1.12f, to + 4, base + s.size * 0.46f)));
                    if (!page.ayat.contains(row.keys[j])) page.ayat.add(row.keys[j]);
                }
            }
        }
        return page;
    }

    private static String western(String arabic) {
        StringBuilder b = new StringBuilder();
        for (char d : arabic.toCharArray()) b.append(d >= '٠' && d <= '٩' ? (char) ('0' + d - '٠') : d);
        return b.toString();
    }
}
