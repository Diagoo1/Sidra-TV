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
        run = ObjectAnimator.ofInt(this, "scrollY", getScrollY(), y);
        run.setDuration(460);
        run.setInterpolator(new PathInterpolator(0.22f, 0.9f, 0.3f, 1f));   // quick to leave, long to settle
        run.start();
    }

    // the framework would jump (or use its own short scroll) to show the focused tile; glide there instead
    @Override
    protected int computeScrollDeltaToGetChildRectOnScreen(Rect rect) {
        int delta = super.computeScrollDeltaToGetChildRectOnScreen(rect);
        if (delta != 0) glide(getScrollY() + delta);
        return 0;
    }
}
