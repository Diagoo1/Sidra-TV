package com.sidra.tv;

import android.content.Context;
import android.graphics.Typeface;

/** Cairo, the one font of the app (Arabic and Latin), loaded once. */
final class Fonts {
    private Fonts() { }

    /** how big the person wants the words, as a factor; kept inside limits the layouts can hold */
    static final int SMALLEST = 85, LARGEST = 110, STEP = 5;
    static float k = 1f;

    static int size(Context c) {
        try { return Math.max(SMALLEST, Math.min(LARGEST, Integer.parseInt(Prefs.get(c, "font_size", "100")))); }
        catch (NumberFormatException e) { return 100; }
    }

    static void size(Context c, int percent) {
        int v = Math.max(SMALLEST, Math.min(LARGEST, percent));
        Prefs.put(c, "font_size", String.valueOf(v));
        k = v / 100f;
    }

    private static Typeface light, regular, medium, bold, quran;

    /** the King Fahd Complex's Uthmanic Hafs: the only font that draws the Quran's marks where they belong */
    static Typeface quran(Context c) {
        if (quran == null) {
            try { quran = Typeface.createFromAsset(c.getAssets(), "fonts/UthmanicHafs.ttf"); } catch (RuntimeException e) { quran = regular(c); }
        }
        return quran;
    }

    private static Typeface clockFace;
    private static String clockKey = "";

    /** the face of the scene clock: SIDRA-MIX from the library folder when it is there (weight chosen in "clock_weight"), else Cairo Medium */
    static Typeface clock(Context c) {
        String w = Prefs.get(c, "clock_weight", "Medium");
        java.io.File f = Library.file(c, "fonts/SIDRA-MIX-" + w + ".ttf");
        String key = f.getPath() + f.length();
        if (clockFace != null && key.equals(clockKey)) return clockFace;
        Typeface t = null;
        if (f.length() > 0) { try { t = Typeface.createFromFile(f); } catch (RuntimeException ignored) { } }
        clockKey = key;
        return clockFace = t != null ? t : medium(c);
    }

    static Typeface light(Context c) { return light != null ? light : (light = load(c, "Light")); }
    static Typeface regular(Context c) { return regular != null ? regular : (regular = load(c, "Regular")); }
    static Typeface medium(Context c) { return medium != null ? medium : (medium = load(c, "Medium")); }
    static Typeface bold(Context c) { return bold != null ? bold : (bold = load(c, "Bold")); }

    private static Typeface load(Context c, String w) {
        try { return Typeface.createFromAsset(c.getAssets(), "fonts/Cairo-" + w + ".ttf"); }
        catch (RuntimeException e) { return Typeface.DEFAULT; }
    }
}
