package com.sidra.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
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
            main.post(() -> {
                loading = false;
                if (bm == null || !isAttachedToWindow()) return;
                final ImageView in = front ? a : b, out = front ? b : a;
                in.setImageBitmap(bm);
                in.animate().alpha(1f).setDuration(1400).start();
                out.animate().alpha(0f).setDuration(1400).withEndAction(() -> out.setImageDrawable(null)).start();
                front = !front;
            });
        }, "backdrop").start();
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
