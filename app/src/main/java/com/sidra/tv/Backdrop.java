package com.sidra.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.animation.ValueAnimator;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The full-screen photo behind the home. Two layers: the next photo is made off the main thread, then fades in over the one on show;
 * the old picture is let go. Nothing moves while it stays still, so nothing is redrawn.
 */
final class Backdrop extends FrameLayout {
    private final ImageView a, b;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<String> files = new ArrayList<>();
    private final Random rnd = new Random();
    private boolean front;   // true: b is on top
    private boolean running, loading;
    private int last = -1;
    private final long everyMs;

    /** the same photo, blurred by scaling it down hard: what the glass cards show behind their text (made once per photo, off the main thread) */
    Bitmap blurOld, blurNew;
    float blurMix = 1f;
    private final List<View> glass = new ArrayList<>();
    void watch(View v) { if (!glass.contains(v)) glass.add(v); }
    void unwatch(View v) { glass.remove(v); }
    private void repaintGlass() { for (View v : glass) v.invalidate(); }

    private final Runnable next = new Runnable() {
        @Override public void run() { show(); if (running) main.postDelayed(this, everyMs); }
    };

    Backdrop(Context c, long everyMs) {
        super(c);
        this.everyMs = everyMs;
        a = new ImageView(c); b = new ImageView(c);
        for (ImageView v : new ImageView[] {a, b}) { v.setScaleType(ImageView.ScaleType.CENTER_CROP); v.setAlpha(0f); addView(v, new LayoutParams(-1, -1)); }
        try {
            String[] all = c.getAssets().list("backgrounds");
            if (all != null) for (String f : all) if (f.endsWith(".jpg")) files.add(f);
        } catch (IOException ignored) { }
    }

    void start() {
        if (running) return;
        running = true;
        main.post(next);
    }

    void stop() {
        running = false;
        main.removeCallbacks(next);
    }

    private void show() {
        if (loading || files.isEmpty()) return;
        loading = true;
        int pick;
        do { pick = rnd.nextInt(files.size()); } while (files.size() > 1 && pick == last);
        last = pick;
        final String file = files.get(pick);
        final Context c = getContext().getApplicationContext();
        final int target = getResources().getDisplayMetrics().widthPixels;
        new Thread(() -> {
            final Bitmap bm = decode(c, file, target);
            final Bitmap soft = bm == null ? null : blur(bm);
            main.post(() -> {
                loading = false;
                if (bm == null || !isAttachedToWindow()) return;
                final ImageView in = front ? a : b, out = front ? b : a;
                in.setImageBitmap(bm);
                blurOld = blurNew != null ? blurNew : soft;
                blurNew = soft;
                blurMix = 0f;
                ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
                va.setDuration(1400);
                va.addUpdateListener(a -> { blurMix = (Float) a.getAnimatedValue(); repaintGlass(); });
                va.start();
                in.animate().alpha(1f).setDuration(1400).start();
                out.animate().alpha(0f).setDuration(1400).withEndAction(() -> out.setImageDrawable(null)).start();
                front = !front;
            });
        }, "backdrop").start();
    }

    private static Bitmap blur(Bitmap src) {
        int w = Math.max(16, src.getWidth() / 20), h = Math.max(9, src.getHeight() / 20);
        Bitmap b = Bitmap.createScaledBitmap(src, w, h, true).copy(Bitmap.Config.ARGB_8888, true);
        int[] px = new int[w * h], tmp = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        for (int pass = 0; pass < 3; pass++) { box(px, tmp, w, h, 2, true); box(tmp, px, w, h, 2, false); }
        b.setPixels(px, 0, w, 0, 0, w, h);
        return b;
    }

    /** a box blur of radius r along one axis, on a small picture (about 100 x 55 points): cheap, and smooth once the picture is scaled up */
    private static void box(int[] in, int[] out, int w, int h, int r, boolean horizontal) {
        int len = horizontal ? w : h, lines = horizontal ? h : w;
        for (int l = 0; l < lines; l++) {
            for (int i = 0; i < len; i++) {
                int a = 0, rr = 0, g = 0, bb = 0, n = 0;
                for (int k = -r; k <= r; k++) {
                    int j = Math.max(0, Math.min(len - 1, i + k));
                    int px = in[horizontal ? l * w + j : j * w + l];
                    a += px >>> 24; rr += (px >> 16) & 255; g += (px >> 8) & 255; bb += px & 255; n++;
                }
                out[horizontal ? l * w + i : i * w + l] = ((a / n) << 24) | ((rr / n) << 16) | ((g / n) << 8) | (bb / n);
            }
        }
    }

    private static Bitmap decode(Context c, String file, int target) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = c.getAssets().open("backgrounds/" + file)) { BitmapFactory.decodeStream(in, null, o); } catch (IOException e) { return null; }
        int s = 1;
        while (o.outWidth / (s * 2) >= target) s *= 2;
        o.inJustDecodeBounds = false;
        o.inSampleSize = s;
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        try (InputStream in = c.getAssets().open("backgrounds/" + file)) { return BitmapFactory.decodeStream(in, null, o); } catch (IOException e) { return null; }
    }
}
