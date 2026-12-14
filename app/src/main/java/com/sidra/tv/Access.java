package com.sidra.tv;

import android.content.Context;

/**
 * Two optional comforts, both off until asked for (or until the TV's own animation scale is zero): fewer movements, and a stronger glass.
 * Asked every frame by the glass, so the answer is kept until a setting changes. The Mushaf's page and its letters are never touched.
 */
final class Access {
    private Access() { }

    private static int seen = -1;
    private static boolean calm, strong;

    private static void look(Context c) {
        int rev = Prefs.rev(c);
        if (rev == seen) return;
        seen = rev;
        calm = Prefs.get(c, "reduce_motion", "0").equals("1")
                || android.provider.Settings.Global.getFloat(c.getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
        strong = Prefs.get(c, "high_contrast", "0").equals("1");
    }

    /** words change at once, the photo stays still, nothing glides on its own */
    static boolean reduced(Context c) { look(c); return calm; }

    /** the glass is darker behind the words, so they stand out more */
    static boolean contrast(Context c) { look(c); return strong; }
}
