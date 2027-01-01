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

    static final String BASMALA = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ";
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

    /** the ayah counted through the whole Quran, as the recitations are numbered */
    int through(int key) {
        int n = key % 1000;
        for (int s = 1; s < key / 1000; s++) n += surahAyat[s];
        return n;
    }

    /** each surah but Al-Fatiha and At-Tawbah opens with the basmala, which is not part of its first ayah's sound */
    static boolean basmala(int key) { return key % 1000 == 1 && key / 1000 != 1 && key / 1000 != 9; }

    int pageOf(int key) {
        int s = key / 1000, a = key % 1000;
        if (s < 1 || s > 114 || a < 1 || a > surahAyat[s]) return 1;
        return ayahPage[s][a - 1];
    }

    /** how many ayat this page is counted for: one that runs over the edge belongs to one page only */
    int ayatOn(int page) {
        int n = 0;
        for (int s = 1; s <= 114; s++) for (int p : ayahPage[s]) if (p == page) n++;
        return n;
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

    /** draws a page. u is screen pixels per grid unit */
    Page draw(int number, int theme, float u) {
        Page page = new Page();
        MushafThemeEngine.Theme t = MushafThemeEngine.ALL[theme];
        page.picture = Bitmap.createBitmap(Math.round(W * u), Math.round(H * u), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(page.picture);
        c.scale(u, u);
        OrnamentRenderer.paper(c, t, W, H, number % 2 == 1, u);
        MushafFine.draw(context, c, this, number, page, t);
        return page;
    }

    private static String western(String arabic) {
        StringBuilder b = new StringBuilder();
        for (char d : arabic.toCharArray()) b.append(d >= '٠' && d <= '٩' ? (char) ('0' + d - '٠') : d);
        return b.toString();
    }
}
