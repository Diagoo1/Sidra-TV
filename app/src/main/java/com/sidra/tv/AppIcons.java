package com.sidra.tv;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** An app's tile picture: its banner, else its icon on a gradient of its own colour. Made on one thread, once per app and size. */
final class AppIcons {
    private AppIcons() { }

    interface Done { void got(Bitmap b); }

    private static final ExecutorService POOL = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(12 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };

    /** @param label written small under an icon that stands in for a banner; "" where the name is already shown elsewhere */
    static void get(final Context app, final String pkg, final String label, final int w, final int h, final Done done) {
        final String key = pkg + "@" + w + "x" + h + (label.isEmpty() ? "|bare" : "|" + label + "|") + Prefs.get(app, "appcolor_" + pkg, "") + Prefs.get(app, "appicon_" + pkg, "") + Prefs.get(app, "appimg_" + pkg, "");
        Bitmap hit = CACHE.get(key);
        if (hit != null) { done.got(hit); return; }
        POOL.execute(() -> {
            Bitmap b = make(app, pkg, label, w, h);
            if (b != null) CACHE.put(key, b);
            final Bitmap out = b;
            MAIN.post(() -> done.got(out));
        });
    }

    /** the tile colours a person can give an app: none of them yellow */
    static final String[] COLOURS = {"", "2F6DB5", "2E8B6A", "7A4FB0", "B04A4A", "5A6470"};
    static final String[][] COLOUR_NAMES = {{"الأصلي", "Original"}, {"أزرق", "Blue"}, {"أخضر", "Green"}, {"بنفسجي", "Purple"}, {"أحمر", "Red"}, {"رمادي", "Grey"}};

    static void drop() { CACHE.evictAll(); }

    /** one app's pictures only: its icon, name or card changed, and the others are as good as they were */
    static void drop(String pkg) {
        for (String key : CACHE.snapshot().keySet()) if (key.startsWith(pkg + "@")) CACHE.remove(key);
    }

    private static Bitmap make(Context c, String pkg, String label, int w, int h) {
        PackageManager pm = c.getPackageManager();
        if (Addons.is(pkg)) {
            Addons.Addon a = Addons.of(pkg);
            return a == null ? null : Addons.tile(c, a, w, h);
        }
        String mineImg = Prefs.get(c, "appimg_" + pkg, "");
        if (!mineImg.isEmpty()) {   // a picture the person chose from their own photos fills the tile
            java.io.File f = new java.io.File(mineImg);
            if (f.isFile()) {
                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                android.graphics.BitmapFactory.decodeFile(mineImg, o);
                o.inSampleSize = Math.max(1, Math.min(o.outWidth / Math.max(1, w), o.outHeight / Math.max(1, h)));
                o.inJustDecodeBounds = false;
                Bitmap src = android.graphics.BitmapFactory.decodeFile(mineImg, o);
                if (src != null) {
                    Bitmap done = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    float k = Math.max(w / (float) src.getWidth(), h / (float) src.getHeight());
                    float dw = src.getWidth() * k, dh = src.getHeight() * k;
                    new Canvas(done).drawBitmap(src, null, new android.graphics.RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f), new Paint(Paint.FILTER_BITMAP_FLAG));
                    src.recycle();
                    return done;
                }
            }
        }
        try {
            Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(out);
            Drawable banner = pm.getApplicationBanner(pkg);
            int bw = banner == null ? 1 : Math.max(1, banner.getIntrinsicWidth()), bh = banner == null ? 1 : Math.max(1, banner.getIntrinsicHeight());
            // a real banner is wide; an almost square one is an icon in disguise and would fill the whole tile, so it is framed like any icon
            if (Prefs.get(c, "appicon_" + pkg, "").equals("1")) banner = null;   // the person asked for the icon in place of the banner
            if (banner != null && bw >= 1.5f * bh) {   // made for this shape: fill the tile with it, centred
                float s = Math.max(w / (float) bw, h / (float) bh);
                int dw = Math.round(bw * s), dh = Math.round(bh * s);
                banner.setBounds((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2);
                banner.draw(cv);
                return out;
            }
            Drawable icon = pm.getApplicationIcon(pkg);
            int base = dominant(icon);
            try { String own = Prefs.get(c, "appcolor_" + pkg, ""); if (!own.isEmpty()) base = Color.parseColor("#" + own); } catch (IllegalArgumentException ignored) { }
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(new LinearGradient(0, 0, w, h, shade(base, 1.0f), shade(base, 0.55f), Shader.TileMode.CLAMP));
            cv.drawRect(0, 0, w, h, p);
            int s = Math.round(h * (label.isEmpty() ? 0.62f : 0.58f)), top = label.isEmpty() ? (h - s) / 2 : Math.round(h * 0.09f);
            icon.setBounds((w - s) / 2, top, (w + s) / 2, top + s);
            cv.save();
            android.graphics.Path clip = new android.graphics.Path();   // square icons get softened corners, so none looks cut out of a block
            clip.addRoundRect((w - s) / 2f, top, (w + s) / 2f, top + s, s * 0.22f, s * 0.22f, android.graphics.Path.Direction.CW);
            cv.clipPath(clip);
            icon.draw(cv);
            cv.restore();
            if (label.isEmpty()) return out;
            android.text.TextPaint tp = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);   // the name, under the icon, as the banner-less tiles of the dock have it
            tp.setTypeface(Fonts.medium(c));
            tp.setColor(0xFFF5F1E8);
            tp.setTextSize(h * 0.13f);   // read from the sofa
            tp.setTextAlign(Paint.Align.CENTER);
            CharSequence t = android.text.TextUtils.ellipsize(label, tp, w * 0.9f, android.text.TextUtils.TruncateAt.END);
            cv.drawText(t, 0, t.length(), w / 2f, h * 0.88f, tp);
            return out;
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return null;
        }
    }

    /** the average colour of what the icon draws (a 16-pixel look at it) */
    private static int dominant(Drawable d) {
        Bitmap s = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(s);
        Rect was = d.copyBounds();
        d.setBounds(0, 0, 16, 16);
        d.draw(cv);
        d.setBounds(was);
        long r = 0, g = 0, b = 0, n = 0;
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            int px = s.getPixel(x, y);
            if (Color.alpha(px) < 128) continue;
            r += Color.red(px); g += Color.green(px); b += Color.blue(px); n++;
        }
        s.recycle();
        if (n == 0) return 0xFF3A3A40;
        return Color.rgb((int) (r / n), (int) (g / n), (int) (b / n));
    }

    private static int shade(int c, float f) {
        return Color.rgb(Math.min(255, Math.round(Color.red(c) * f * 0.85f)), Math.min(255, Math.round(Color.green(c) * f * 0.85f)), Math.min(255, Math.round(Color.blue(c) * f * 0.85f)));
    }
}
