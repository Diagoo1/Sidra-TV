package com.sidra.tv;

import android.content.Context;
import android.graphics.Typeface;

/** Cairo, the one font of the app (Arabic and Latin), loaded once. */
final class Fonts {
    private Fonts() { }

    private static Typeface light, regular, medium, bold;

    static Typeface light(Context c) { return light != null ? light : (light = load(c, "Light")); }
    static Typeface regular(Context c) { return regular != null ? regular : (regular = load(c, "Regular")); }
    static Typeface medium(Context c) { return medium != null ? medium : (medium = load(c, "Medium")); }
    static Typeface bold(Context c) { return bold != null ? bold : (bold = load(c, "Bold")); }

    private static Typeface load(Context c, String w) {
        try { return Typeface.createFromAsset(c.getAssets(), "fonts/Cairo-" + w + ".ttf"); }
        catch (RuntimeException e) { return Typeface.DEFAULT; }
    }
}
