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
    /** null: the host paints the plate; else the plate is this view, which is only moved */
    private Plate plate;

    /**
     * The plate as a view of its own. It is painted once and then only moved, so the TV draws again just the patch the plate
     * leaves and the patch it reaches, instead of everything its host covers.
     */
    static final class Plate extends View {
        private Glider owner;
        Plate(android.content.Context c) { super(c); setVisibility(INVISIBLE); setLayerType(LAYER_TYPE_HARDWARE, null); }   // kept as one finished picture: moving it costs one draw
        @Override public boolean hasOverlappingRendering() { return false; }   // fades without an off-screen buffer
        @Override protected void onDraw(Canvas c) { if (owner != null) owner.paint(c, 0, 0, getWidth(), getHeight(), 1f); }
    }

    /** the plate is {@code view} (a child of something that lies exactly over the host), not a drawing of the host */
    Glider(View host, Plate view) {
        this(host);
        plate = view;
        view.owner = this;
    }

    /** the person's choice in settings: the gliding capsule, or the plain old way where nothing moves on the way */
    static boolean on(android.content.Context c) { return !"0".equals(Prefs.get(c, "nav_motion", "1")); }

    Glider(View host) {
        this.host = host;
        fill.setShader(light);
        edge.setStyle(Paint.Style.STROKE);
    }

    private final Runnable leave = () -> { held = null; alphaTo = 0f; if (Motion.arriving()) alpha = 0f; run(); };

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
        float round = h * 0.14f * 1.07f + pad;
        if (round != radius) { radius = round; if (plate != null) plate.invalidate(); }
        boolean atOnce = Motion.arriving();   // the home is coming back: the plate is simply there
        if (alpha <= 0.02f || atOnce) { System.arraycopy(to, 0, now, 0, 4); java.util.Arrays.fill(speed, 0f); }   // arriving from elsewhere: appear in place
        alphaTo = 1f;
        if (atOnce) alpha = 1f;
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
            if (plate != null) place(); else host.invalidate();
            if (still) running = false;
            else Choreographer.getInstance().postFrameCallback(this);
        }
    };

    /** the plate view takes its place, size and strength; nothing is painted again unless its size changed */
    private void place() {
        int w = Math.round(to[2]), h = Math.round(to[3]);
        android.view.ViewGroup.LayoutParams lp = plate.getLayoutParams();
        if (lp.width != w || lp.height != h) { lp.width = w; lp.height = h; plate.setLayoutParams(lp); }
        plate.setTranslationX(now[0] - w / 2f);
        plate.setTranslationY(now[1] - h / 2f);
        plate.setScaleX(to[2] <= 0 ? 1f : now[2] / to[2]);
        plate.setScaleY(to[3] <= 0 ? 1f : now[3] / to[3]);
        plate.setAlpha(alpha);
        int see = alpha <= 0.01f ? View.INVISIBLE : View.VISIBLE;
        if (plate.getVisibility() != see) plate.setVisibility(see);
    }

    /** called by a host that paints the plate itself */
    void draw(Canvas canvas) {
        if (plate != null || alpha <= 0.01f) return;
        paint(canvas, now[0] - now[2] / 2f, now[1] - now[3] / 2f, now[0] + now[2] / 2f, now[1] + now[3] / 2f, alpha);
    }

    private void paint(Canvas canvas, float l, float t, float r, float b, float strength) {
        box.set(l, t, r, b);
        stretch.setScale(1f, box.height());
        stretch.postTranslate(0f, box.top);
        light.setLocalMatrix(stretch);
        fill.setAlpha(Math.round(255 * strength));
        canvas.drawRoundRect(box, radius, radius, fill);
        float line = Math.max(2f, box.height() / 110f);
        edge.setStrokeWidth(line);
        edge.setColor(0xE6FFFFFF);
        edge.setAlpha(Math.round(0xC0 * strength));
        box.inset(line / 2f, line / 2f);
        canvas.drawRoundRect(box, radius, radius, edge);
    }
}
