package com.sidra.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

/**
 * The line of a recording that can be moved along. With the remote on it, left and right go back and forward: ten
 * seconds a press, faster the longer the key is held. The place is shown above the knob while it moves, and the sound
 * jumps there when the key is let go.
 */
final class SeekLine extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float u;
    private final boolean rtl;
    private int at, all;
    private boolean cardFocus;
    void cardFocus(boolean focused) {
        if (cardFocus == focused) return;
        cardFocus = focused;
        if (!focused) aim = -1;
        invalidate();
    }
    /** where the person is moving to, or -1 when they are not */
    private int aim = -1;
    private long hold;
    private final Runnable let = () -> { aim = -1; invalidate(); };

    SeekLine(Context c, float u) {
        super(c);
        this.u = u;
        rtl = L.dir(c) == LAYOUT_DIRECTION_RTL;
        paint.setTypeface(Fonts.bold(c));
        paint.setTextAlign(Paint.Align.CENTER);
        setFocusable(true);
    }

    /** where the sound is now; while the person is moving the knob, theirs is shown instead */
    void set(int position, int length) {
        all = length;
        if (System.currentTimeMillis() >= hold) at = position;
        invalidate();
    }

    /** the place to write beside the line */
    int shown() { return aim >= 0 ? aim : at; }

    @Override public boolean onKeyDown(int key, KeyEvent e) {
        if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (all <= 0) return true;
            removeCallbacks(let);
            int times = e.getRepeatCount();
            int step = times > 20 ? 60000 : times > 6 ? 30000 : 10000;
            boolean forward = (key == KeyEvent.KEYCODE_DPAD_LEFT) == rtl;
            aim = Math.max(0, Math.min(all - 1000, shown() + (forward ? step : -step)));
            invalidate();
            return true;
        }
        if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER) {
            IbtihalPlayer.toggle();
            return true;
        }
        return super.onKeyDown(key, e);
    }

    @Override public boolean onKeyUp(int key, KeyEvent e) {
        if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
            go();
            return true;
        }
        return super.onKeyUp(key, e);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (all <= 0) return true;
        float side = 40 * u, share = Math.max(0, Math.min(1, (e.getX() - side) / (getWidth() - 2 * side)));
        removeCallbacks(let);
        aim = Math.min(all - 1000, Math.round(all * (rtl ? 1 - share : share)));
        if (e.getActionMasked() == MotionEvent.ACTION_UP) go();
        invalidate();
        return true;
    }

    private void go() {
        if (aim < 0) return;
        IbtihalPlayer.seek(aim);
        at = aim;
        hold = System.currentTimeMillis() + 1200;   // the player takes a moment to get there
        postDelayed(let, 900);
    }

    @Override protected void onFocusChanged(boolean gained, int direction, android.graphics.Rect from) {
        super.onFocusChanged(gained, direction, from);
        if (!gained) go();
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        boolean f = hasFocus() || cardFocus;
        float side = 40 * u, w = getWidth() - 2 * side, y = getHeight() - 24 * u, half = (f ? 8 : 4.5f) * u;
        float share = all > 0 ? Math.max(0, Math.min(1, shown() / (float) all)) : 0;
        float x = rtl ? side + w * (1 - share) : side + w * share;
        paint.setColor(f ? 0x4DFFFFFF : 0x33FFFFFF);
        r.set(side, y - half, side + w, y + half);
        canvas.drawRoundRect(r, half, half, paint);
        paint.setColor(0xFFFFFFFF);
        r.set(rtl ? x : side, y - half, rtl ? side + w : x, y + half);
        canvas.drawRoundRect(r, half, half, paint);
        if (f) {
            paint.setColor(0x40FFFFFF);
            canvas.drawCircle(x, y, 23 * u, paint);
            paint.setColor(0xFFFFFFFF);
        }
        canvas.drawCircle(x, y, (f ? 16 : 9) * u, paint);
        if (!f || all <= 0) return;
        int s = shown() / 1000;
        String time = L.digits(getContext(), s >= 3600 ? String.format(java.util.Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                : String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60));
        paint.setTextSize(23 * u);
        float wide = Math.max(92 * u, paint.measureText(time) + 36 * u);
        float cx = Math.max(wide / 2, Math.min(getWidth() - wide / 2, x)), top = y - 70 * u;
        r.set(cx - wide / 2, top, cx + wide / 2, top + 40 * u);
        canvas.drawRoundRect(r, 20 * u, 20 * u, paint);
        paint.setColor(SettingsLook.INK);
        canvas.drawText(time, cx, top + 28 * u, paint);
    }
}
