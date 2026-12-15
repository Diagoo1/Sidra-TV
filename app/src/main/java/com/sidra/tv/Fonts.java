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

    /** the face of the scene clock: a SIDRA-MIX weight (pref "clock_weight", Regular by default), else the app's medium */
    static Typeface clock(Context c) {
        String w = Prefs.get(c, "clock_weight", "Regular");
        if (clockFace != null && w.equals(clockKey)) return clockFace;
        Typeface t = null;
        try { t = Typeface.createFromAsset(c.getAssets(), "fonts/SIDRA-MIX-" + w + ".ttf"); } catch (RuntimeException ignored) { }
        clockKey = w;
        return clockFace = t != null ? t : medium(c);
    }

    static Typeface light(Context c) { return light != null ? light : (light = load(c, "Light")); }
    static Typeface regular(Context c) { return regular != null ? regular : (regular = load(c, "Regular")); }
    static Typeface medium(Context c) { return medium != null ? medium : (medium = load(c, "Medium")); }
    static Typeface bold(Context c) { return bold != null ? bold : (bold = load(c, "Bold")); }

    private static Typeface load(Context c, String w) {
        // SIDRA-MIX is the app's face (Arabic and Latin letters, Arabic and Latin digits); Cairo stays as the fallback
        try { return Typeface.createFromAsset(c.getAssets(), "fonts/SIDRA-MIX-" + w + ".ttf"); }
        catch (RuntimeException e) {
            try { return Typeface.createFromAsset(c.getAssets(), "fonts/Cairo-" + w + ".ttf"); }
            catch (RuntimeException e2) { return Typeface.DEFAULT; }
        }
    }
}
