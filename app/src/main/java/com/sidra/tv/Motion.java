package com.sidra.tv;

import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

/** How words change inside a card: the card stays still; the old words drift up and fade, the new ones rise into their place, one after another. */
final class Motion {
    private static final int OUT_MS = 320, IN_MS = 620, STEP_MS = 110;

    private Motion() { }

    /** @param swap puts the new words in, while nothing of the old ones can be seen
     *  @param parts the views whose words change, top one first */
    static void words(final Runnable swap, final View... parts) {
        final float rise = 10 * parts[0].getResources().getDisplayMetrics().density;
        for (View v : parts) v.animate().cancel();
        if (parts[0].getWindowToken() == null || parts[0].getAlpha() < 0.1f) {   // not on show yet: nothing to take away first
            swap.run();
            arrive(rise, parts);
            return;
        }
        for (int i = 1; i < parts.length; i++) parts[i].animate().alpha(0f).translationY(-rise).setStartDelay(0).setDuration(OUT_MS).setInterpolator(new AccelerateInterpolator()).start();
        parts[0].animate().alpha(0f).translationY(-rise).setStartDelay(0).setDuration(OUT_MS).setInterpolator(new AccelerateInterpolator())
            .withEndAction(() -> { swap.run(); arrive(rise, parts); }).start();
    }

    private static void arrive(float rise, View[] parts) {
        for (int i = 0; i < parts.length; i++) {
            View v = parts[i];
            v.animate().cancel();
            if (v.getWindowToken() == null) { v.setAlpha(1f); v.setTranslationY(0); continue; }
            v.setAlpha(0f);
            v.setTranslationY(rise);
            v.animate().alpha(1f).translationY(0).setStartDelay(i * STEP_MS).setDuration(IN_MS).setInterpolator(new DecelerateInterpolator(1.6f)).start();
        }
    }
}
