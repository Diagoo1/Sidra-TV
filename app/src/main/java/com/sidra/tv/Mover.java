package com.sidra.tv;

import android.graphics.Rect;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Carrying an app to a new place with the arrows: it lifts, the others slide out of its way as it goes, OK sets it down and Back
 * returns everything. The views never leave their parents while this happens (they only slide), so the focus stays on the app.
 */
final class Mover {
    private final List<AppTile> was, now;
    private final List<Rect> slot = new ArrayList<>();
    private final AppTile held;
    private final int columns;
    private final boolean rtl;
    private final Consumer<List<String>> end;
    private final Consumer<Rect> follow;
    private boolean armed;

    /** @param end the new order of packages, or null when it was given up
     *  @param follow told where the held app is going, so the page can scroll with it */
    Mover(ViewGroup page, List<AppTile> tiles, AppTile held, int columns, boolean rtl, Consumer<List<String>> end, Consumer<Rect> follow) {
        this.was = new ArrayList<>(tiles);
        this.now = new ArrayList<>(tiles);
        this.held = held;
        this.columns = columns;
        this.rtl = rtl;
        this.end = end;
        this.follow = follow;
        for (AppTile t : was) {
            Rect r = new Rect(0, 0, t.getWidth(), t.getHeight());
            page.offsetDescendantRectToMyCoords(t, r);
            slot.add(r);
            if (t != held) t.animate().alpha(0.65f).setDuration(200).start();
        }
        ((View) held.getParent()).setTranslationZ(30f);
        held.setTranslationZ(60f);
        held.animate().scaleX(1.18f).scaleY(1.18f).setDuration(200).start();
    }

    void key(KeyEvent e) {
        int k = e.getKeyCode();
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER;
        if (e.getAction() == KeyEvent.ACTION_UP) {
            if (ok && armed) finish(true);
            else if (k == KeyEvent.KEYCODE_BACK) finish(false);
            return;
        }
        if (ok) { if (e.getRepeatCount() == 0) armed = true; return; }
        int at = now.indexOf(held), to = at;
        if (k == KeyEvent.KEYCODE_DPAD_LEFT) to += rtl ? 1 : -1;
        else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) to += rtl ? -1 : 1;
        else if (k == KeyEvent.KEYCODE_DPAD_UP && columns > 0) to -= columns;
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN && columns > 0) to += columns;
        to = Math.max(0, Math.min(now.size() - 1, to));
        if (to == at) return;
        now.remove(at);
        now.add(to, held);
        for (int i = 0; i < now.size(); i++) slide(now.get(i), i);
        follow.accept(slot.get(to));
    }

    private void slide(AppTile t, int to) {
        Rect from = slot.get(was.indexOf(t)), dest = slot.get(to);
        if (t == held && t.glider() != null) t.glider().aim(t, dest.left - from.left, dest.top - from.top);
        t.animate().translationX(dest.left - from.left).translationY(dest.top - from.top).setDuration(240).setInterpolator(new DecelerateInterpolator(1.8f)).start();
    }

    void finish(boolean keep) {
        for (AppTile t : was) {
            t.animate().cancel();
            t.setAlpha(1f);
            if (!keep) { t.setTranslationX(0); t.setTranslationY(0); }
        }
        held.setScaleX(1.07f);
        held.setScaleY(1.07f);
        ((View) held.getParent()).setTranslationZ(0);
        List<String> order = null;
        if (keep) {
            order = new ArrayList<>();
            for (AppTile t : now) order.add(t.app.pkg);
        }
        end.accept(order);
    }
}
