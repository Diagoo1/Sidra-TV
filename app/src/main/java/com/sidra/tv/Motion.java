package com.sidra.tv;

import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

/** How words change inside a card: the card stays still; the old words drift up and fade, the new ones rise into their place, one after another. */
final class Motion {
    private static final int OUT_MS = 320, IN_MS = 620, STEP_MS = 110;

    private Motion() { }

    private static volatile long quietUntil;

    /**
     * The remote was just pressed. The small motions that never end (the sun's rays, the sound bars) wait this long, so the
     * move the person asked for has the screen to itself: the TV paints one box around everything that changed in a frame,
     * and a ray turning far from the dock would stretch that box over most of the screen.
     */
    static void hold(long ms) { quietUntil = Math.max(quietUntil, android.os.SystemClock.uptimeMillis() + ms); }

    private static volatile long arriveUntil;

    /**
     * The home is coming back onto the screen. For this long nothing on it glides: what would have moved is simply in its
     * place when the home appears, so the TV spends these frames on bringing the home in and not on a second motion under it.
     */
    static void arrive(long ms) { arriveUntil = android.os.SystemClock.uptimeMillis() + ms; hold(ms); }

    static boolean arriving() { return android.os.SystemClock.uptimeMillis() < arriveUntil; }

    private static final android.graphics.Rect SEEN = new android.graphics.Rect();

    /**
     * The next step of a motion that never ends, asked for at the end of each paint. Scrolled out of sight it paints nothing
     * and only looks again later: a step up there would still stretch the box the TV paints, from the app that moved on the
     * screen to the top edge.
     */
    static void tick(final View v, final long usual) {
        if (!v.isShown()) return;   // the view asks again itself when it is shown
        if (v.getGlobalVisibleRect(SEEN)) v.postInvalidateDelayed(next(usual));
        else v.postDelayed(() -> tick(v, usual), 500);
    }

    /** how long a motion that never ends waits before its next step: its usual pace, or until the remote has been at rest */
    private static long next(long usual) {
        long left = quietUntil - android.os.SystemClock.uptimeMillis();
        return left > 0 ? left + usual : usual;
    }

    /** @param swap puts the new words in, while nothing of the old ones can be seen
     *  @param parts the views whose words change, top one first */
    static void words(final Runnable swap, final View... parts) {
        final float rise = 10 * parts[0].getResources().getDisplayMetrics().density;
        for (View v : parts) v.animate().cancel();
        if (Access.reduced(parts[0].getContext())) {   // asked for: the new words simply replace the old
            swap.run();
            for (View v : parts) { v.setAlpha(1f); v.setTranslationY(0); }
            return;
        }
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
