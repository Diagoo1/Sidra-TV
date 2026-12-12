package com.sidra.tv;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.Choreographer;
import android.view.View;

/**
 * The one glass plate that says where the remote is. It lies behind the app tiles and slides from one to the next on a spring,
 * so only a plate moves: nothing is built again, the host just draws it at its new place.
 * (The idea of a single gliding highlight comes from Clean Your TV by Gathin, MIT.)
 */
final class Glider {
    interface Host { Glider glider(); }

    private static final float STIFF = 420f, DAMP = 0.78f;   // a soft arrival with the smallest overshoot

    private final View host;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Matrix stretch = new android.graphics.Matrix();
    private final Shader light = new LinearGradient(0, 0, 0, 1, new int[] {0x8CFFFFFF, 0x4DFFFFFF}, null, Shader.TileMode.CLAMP);
    private final RectF box = new RectF();
    private final float[] now = new float[4], speed = new float[4], to = new float[4];   // centre x, centre y, width, height
    private float alpha, alphaTo, radius;
    private long last;
    private boolean running;
    private View held;

    /** the person's choice in settings: the gliding capsule, or the plain old way where nothing moves on the way */
    static boolean on(android.content.Context c) { return !"0".equals(Prefs.get(c, "nav_motion", "1")); }

    Glider(View host) {
        this.host = host;
        fill.setShader(light);
        edge.setStyle(Paint.Style.STROKE);
    }

    private final Runnable leave = () -> { held = null; alphaTo = 0f; run(); };

    /** slide to this tile; dx and dy are where it is about to be moved to (the reorder mode) */
    void aim(View tile, float dx, float dy) {
        host.removeCallbacks(leave);
        held = tile;
        int w = tile.getWidth(), h = tile.getHeight();
        if (w == 0) { tile.post(() -> { if (held == tile) aim(tile, dx, dy); }); return; }
        float x = dx, y = dy;
        for (View v = tile; v != host; v = (View) v.getParent()) { x += v.getLeft(); y += v.getTop(); }
        float pad = Math.max(6, h / 17f);
        to[0] = x + w / 2f;
        to[1] = y + h / 2f;
        to[2] = w * 1.07f + 2 * pad;
        to[3] = h * 1.07f + 2 * pad;
        radius = h * 0.14f * 1.07f + pad;
        if (alpha <= 0.02f) { System.arraycopy(to, 0, now, 0, 4); java.util.Arrays.fill(speed, 0f); }   // arriving from elsewhere: appear in place
        alphaTo = 1f;
        run();
    }

    /** the tile lost the remote; if no other tile here takes it at once, the plate fades away */
    void release(View tile) {
        if (held != tile) return;
        host.removeCallbacks(leave);
        host.post(leave);
    }

    private void run() {
        if (running) return;
        running = true;
        last = 0;
        Choreographer.getInstance().postFrameCallback(step);
    }

    private final Choreographer.FrameCallback step = new Choreographer.FrameCallback() {
        @Override public void doFrame(long nanos) {
            float dt = last == 0 ? 1f / 60 : Math.min(0.05f, (nanos - last) / 1e9f);
            last = nanos;
            boolean still = true;
            float c = 2f * DAMP * (float) Math.sqrt(STIFF);
            for (float left = dt; left > 0; left -= 0.004f) {
                float s = Math.min(0.004f, left);
                for (int i = 0; i < 4; i++) {
                    speed[i] += (STIFF * (to[i] - now[i]) - c * speed[i]) * s;
                    now[i] += speed[i] * s;
                }
            }
            for (int i = 0; i < 4; i++) if (Math.abs(to[i] - now[i]) > 0.6f || Math.abs(speed[i]) > 8f) still = false;
            if (still) System.arraycopy(to, 0, now, 0, 4);
            alpha = alphaTo > alpha ? Math.min(alphaTo, alpha + dt * 8f) : Math.max(alphaTo, alpha - dt * 8f);
            if (alpha != alphaTo) still = false;
            host.invalidate();
            if (still) running = false;
            else Choreographer.getInstance().postFrameCallback(this);
        }
    };

    void draw(Canvas canvas) {
        if (alpha <= 0.01f) return;
        box.set(now[0] - now[2] / 2f, now[1] - now[3] / 2f, now[0] + now[2] / 2f, now[1] + now[3] / 2f);
        stretch.setScale(1f, box.height());
        stretch.postTranslate(0f, box.top);
        light.setLocalMatrix(stretch);
        fill.setAlpha(Math.round(255 * alpha));
        canvas.drawRoundRect(box, radius, radius, fill);
        float line = Math.max(2f, box.height() / 110f);
        edge.setStrokeWidth(line);
        edge.setColor(0xE6FFFFFF);
        edge.setAlpha(Math.round(0xC0 * alpha));
        box.inset(line / 2f, line / 2f);
        canvas.drawRoundRect(box, radius, radius, edge);
    }
}
