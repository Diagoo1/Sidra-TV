package com.sidra.tv;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Rect;
import android.view.animation.PathInterpolator;
import android.widget.ScrollView;

/** The home's scroll: every move, whether asked for or made by the remote's focus, glides on one soft curve. */
final class GlideScroll extends ScrollView {
    private ObjectAnimator run;
    private int target = -1;

    /** told when a glide starts and when it has come to rest */
    java.util.function.Consumer<Boolean> gliding;
    private boolean moving;
    /** true while a page is gliding: the tiles then take their focus at once, so the glide is the only thing that moves */
    static boolean busy;
    private final Runnable rest = () -> { moving = false; busy = false; if (gliding != null) gliding.accept(false); };

    GlideScroll(Context c) { super(c); }

    void glide(int y) {
        int max = getChildCount() == 0 ? 0 : Math.max(0, getChildAt(0).getHeight() - getHeight());
        y = Math.max(0, Math.min(max, y));
        if (run != null && run.isRunning()) {
            if (y == target) return;
            run.cancel();
        }
        target = y;
        if (y == getScrollY()) return;
        if (!Glider.on(getContext())) { scrollTo(0, y); return; }   // the plain way: the page is simply there
        // The TV's own "animation speed" setting stretches or shrinks every animation. At half speed this glide crossed a whole
        // screen in fourteen frames, the first three of them a fifth of the screen each: one frame the TV could not make in
        // time then showed as a jump. The glide keeps the time it was drawn for, whatever that setting says (off stays off).
        float speed = android.provider.Settings.Global.getFloat(getContext().getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        if (speed <= 0f) { scrollTo(0, y); return; }
        run = ObjectAnimator.ofInt(this, "scrollY", getScrollY(), y);
        run.setDuration(Math.round(320 / speed));
        run.setInterpolator(new PathInterpolator(0.3f, 0.12f, 0.2f, 1f));   // leaves at once but gently, never more than a small step in one frame, long to settle
        removeCallbacks(rest);
        busy = true;
        if (!moving) { moving = true; if (gliding != null) gliding.accept(true); }
        postDelayed(rest, 620);   // after the glide, and long enough that a held key doesn't switch back and forth
        run.start();
    }

    /** there at once, with no glide: the home is coming back onto the screen */
    void jump(int y) {
        if (run != null && run.isRunning()) run.cancel();
        target = y;
        scrollTo(0, y);
    }

    // the framework would jump (or use its own short scroll) to show the focused tile; glide there instead
    @Override
    protected int computeScrollDeltaToGetChildRectOnScreen(Rect rect) {
        int delta = super.computeScrollDeltaToGetChildRectOnScreen(rect);
        if (delta != 0) glide(getScrollY() + delta);
        return 0;
    }
}
