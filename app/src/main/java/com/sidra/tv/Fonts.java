package com.sidra.tv;

import android.content.Context;
import android.graphics.Typeface;

/** Cached application and Quran typefaces. */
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

    private static Typeface brackets;

    /** the ornate ayah brackets: the Quran fonts have none, and the application font draws them as plain angles */
    static Typeface brackets(Context c) {
        if (brackets == null) brackets = Typeface.createFromAsset(c.getAssets(), "fonts/NotoNaskhArabic-Marks.ttf");
        return brackets;
    }

    /** the face of the scene clock: the app's medium */
    static Typeface clock(Context c) { return medium(c); }

    static Typeface light(Context c) { return light != null ? light : (light = load(c, "Light")); }
    static Typeface regular(Context c) { return regular != null ? regular : (regular = load(c, "Regular")); }
    static Typeface medium(Context c) { return medium != null ? medium : (medium = load(c, "Medium")); }
    static Typeface bold(Context c) { return bold != null ? bold : (bold = load(c, "Bold")); }

    /** Load Sidra Pro, falling back to Android's font when the asset is unavailable. */
    private static Typeface load(Context c, String w) {
        try { return Typeface.createFromAsset(c.getAssets(), "fonts/SidraPro-" + w + ".ttf"); }
        catch (RuntimeException ignored) { }
        if ("Bold".equals(w)) return Typeface.DEFAULT_BOLD;
        if ("Light".equals(w)) return Typeface.create("sans-serif-light", Typeface.NORMAL);
        if ("Medium".equals(w)) return Typeface.create("sans-serif-medium", Typeface.NORMAL);
        return Typeface.DEFAULT;
    }
}
