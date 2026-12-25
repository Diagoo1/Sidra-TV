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
    private final List<String> files = new ArrayList<>();   // "asset:<name>" for a picture inside the app, otherwise a path on the TV
    private String loaded;   // which source the list was made from
    private String forced;   // a source for this screen only (a relax scene), instead of the person's choice
    private LiveView live;
    /** the home's darkening, painted into the photo itself so the TV doesn't blend a whole screen for it on every frame */
    int[] shade;
    /** run once, when the first photo is on screen */
    Runnable firstPhoto;
    boolean playsVideo() { return live != null; }

    /** the one photo on show, when it is simply there (no video, not half-way into the next photo, not zoomed); else null */
    Bitmap still() {
        if (live != null) return null;
        ImageView on = front ? this.b : this.a, off = front ? this.a : this.b;
        if (off.getDrawable() != null || on.getAlpha() != 1f || on.getScaleX() != 1f) return null;
        if (deepFront != null && (deepFront.getAlpha() != 1f || deepClock.getAlpha() != 1f)) return null;   // the scene's layers are still coming in
        return on.getDrawable() instanceof android.graphics.drawable.BitmapDrawable ? ((android.graphics.drawable.BitmapDrawable) on.getDrawable()).getBitmap() : null;
    }
    /** what a depth scene lays over the photo (the clock, and what stands in front of it), for a page that carries the photo away */
    void drawDepth(android.graphics.Canvas c) {
        if (deepFront == null) return;
        for (android.view.View v : new android.view.View[]{deepClock, deepFront}) {
            if (v.getVisibility() != VISIBLE) continue;
            int save = c.save();
            c.translate(v.getLeft(), v.getTop());
            v.draw(c);
            c.restoreToCount(save);
        }
    }
    /** for pages that show the photo blurred behind them: pass over one that is nearly black or plain, the page would look shut */
    boolean clear;
    boolean isLive() { return live != null; }

    boolean allowLive;   // only the screens that really show the picture play the video
    boolean drift;   // the screen saver: the photo comes closer very slowly, then goes back
    private final Random rnd = new Random();
    private boolean front;   // true: b is on top
    private boolean running, loading;
    private int last = -1;
    private int transitionGen;
    private ValueAnimator blurAnim;
    private long lastGlassRepaint;
    private final long everyMs;
    private long changedAt;   // when the photo on show arrived

    /** the same photo, lightly blurred by scaling it down: what the glass cards show behind their text (made once per photo, off the main thread) */
    Bitmap blurOld, blurNew;
    float blurMix = 1f;
    /** the blurred photo already darkened, as the list of apps shows it: made once, so no tinting on every frame */
    Bitmap veiled;
    private final List<View> glass = new ArrayList<>();
    void watch(View v) { if (!glass.contains(v)) glass.add(v); }
    void unwatch(View v) { glass.remove(v); }
    private void repaintGlass() { for (View v : glass) v.invalidate(); }

    private final Runnable next = new Runnable() {
        @Override public void run() {
            if (!running) return;
            if (loading) { main.postDelayed(this, 250); return; }
            load();
            show();
            main.postDelayed(this, rotationDelay());
        }
    };

    Backdrop(Context c, long everyMs) {
        super(c);
        this.everyMs = everyMs;
        setBackgroundColor(0xFF0A1419);   // subtle dark fallback so a frame gap never flashes stark black
        a = new ImageView(c); b = new ImageView(c);
        for (ImageView v : new ImageView[] {a, b}) { v.setScaleType(ImageView.ScaleType.CENTER_CROP); v.setAlpha(0f); addView(v, new LayoutParams(-1, -1)); }
    }

    /** how many minutes each photo stays on the home and the screensaver, as the person chose; other screens keep their own pace */
    static String minutes(Context c) { return Prefs.get(c, "bg_every", "5"); }

    private long period() {
        if (!allowLive) return everyMs;
        try { return Math.max(1, Integer.parseInt(minutes(getContext()))) * 60_000L; } catch (NumberFormatException e) { return everyMs; }
    }

    private boolean mixesDepth() {
        return depthUse != null && forced == null && "mix".equals(Prefs.get(getContext(), "depth_" + depthUse, ""));
    }

    private long rotationDelay() {
        if (!mixesDepth()) return period();
        long interval = DepthScenes.mixPeriod(getContext());
        return interval - DepthScenes.mixTime() % interval;
    }

    // ---------- where the pictures come from ----------

    /** "builtin", "mix", "mine", "set:<id>", "cat:<section>" or "live:<id>" */
    static String chosen(Context c) { return Prefs.get(c, "bg_source", "builtin"); }

    void use(String source) { forced = source; if (running) { stop(); start(); } }

    private void load() {
        String want = forced != null ? forced : chosen(getContext());
        if(forced==null&&DepthScenes.SAVER.equals(depthUse)){
            String custom=Prefs.get(getContext(),"sv_source","");
            if(!custom.isEmpty())want=custom;
        }
        boolean isLive = want != null && (want.startsWith("live") || "live".equals(want));
        DepthScenes.Scene deep = (depthUse == null || forced != null || isLive) ? null : DepthScenes.active(getContext(), depthUse);
        if (deep != null) {   // one picture that holds still, with the clock between its two layers
            boolean hi = DepthScenes.hi(getContext(), deep);
            String stampDeep = "depth#" + deep.id + "#" + hi + "#" + java.util.Arrays.toString(DepthScenes.placed(getContext(), deep, depthUse));
            if (stampDeep.equals(loaded)) return;
            loaded = stampDeep;
            files.clear();
            last = -1;
            dropLive();
            files.add(DepthScenes.file(getContext(), hi ? deep.bg2 : deep.bg).getPath());
            scene = deep;
            return;
        }
        scene = null;
        final String time = forced == null && followsTime(getContext()) ? timeOfDay(getContext()) : "";
        // the atmosphere's own photos, when the person gave it some
        final String mood = time.isEmpty() ? "" : Atmosphere.on(getContext()) ? Atmosphere.now(getContext()) : time;
        final String own = mood.isEmpty() ? "" : Atmosphere.photos(getContext(), mood);
        String stamp = want + "#" + time + "#" + mood + own + "#" + Prefs.get(getContext(), "bg_stamp", "0");   // the stamp moves when photos are added or removed
        if (stamp.equals(loaded)) return;
        loaded = stamp;
        files.clear();
        last = -1;
        dropLive();
        Context c = getContext();
        if (!time.isEmpty()) {
            if (!own.isEmpty()) for (java.io.File f : PhotoSets.files(c, own)) files.add(f.getPath());
            String shown = Atmosphere.on(c) && (mood.equals("dawn") || mood.equals("day") || mood.equals("sunset") || mood.equals("night")) ? mood : time;
            if (files.isEmpty()) for (String f : Atmosphere.pictures(mood)) files.add("asset:" + f);
            if (files.isEmpty()) for (String f : byTime(shown)) files.add("asset:" + f);
            return;
        }
        if (want.startsWith("cat:")) {
            for (java.io.File f : Library.downloaded(c, want.substring(4))) files.add(f.getPath());
        } else if (want.equals("video")) {   // the person's own video, over a still taken from it
            if (MyVideo.there(c)) {
                if (MyVideo.still(c).length() > 0) files.add(MyVideo.still(c).getPath());
                if (allowLive) {
                    live = new LiveView(c, MyVideo.file(c), this::dropLive);
                    addView(live, new LayoutParams(-1, -1));
                }
            }
        } else if (want.startsWith("set:")) {   // photos the person picked one by one
            for (java.io.File f : PhotoSets.files(c, want.substring(4))) files.add(f.getPath());
        } else if (want.equals("mine")) {
            addMine(c);
        } else if (want.equals("mix")) {   // a bit of everything: the app's own, every download and the person's photos
            addBuiltin(c);
            for (java.io.File f : Library.downloaded(c, null)) files.add(f.getPath());
            addMine(c);
        } else if (want.startsWith("live:")) {
            org.json.JSONObject o = Library.byId(Library.cached(c), "live", want.substring(5));
            if (o != null && Library.has(c, o.optString("file"))) {
                if (Library.has(c, o.optString("thumb"))) files.add(Library.file(c, o.optString("thumb")).getPath());
                if (allowLive) {
                    live = new LiveView(c, Library.file(c, o.optString("file")), this::dropLive);
                    addView(live, new LayoutParams(-1, -1));
                }
            }
        }
        java.util.Collections.sort(files);
        if (files.isEmpty()) addBuiltin(c);   // nothing there (deleted, or never downloaded): never a black screen
    }

    // ---------- the background follows the time ----------

    static boolean followsTime(Context c) { return Prefs.get(c, "bg_time", "0").equals("1"); }

    /** a test build's hook: "dawn", "day", "sunset" or "night" */
    static volatile String forcedTime;

    static String timeOfDay(Context c) {
        if (forcedTime != null) return forcedTime;
        java.util.Calendar now = Place.calendar(c);
        double h = now.get(java.util.Calendar.HOUR_OF_DAY) + now.get(java.util.Calendar.MINUTE) / 60.0;
        double[] t = Place.times(c, java.time.LocalDate.of(now.get(java.util.Calendar.YEAR), now.get(java.util.Calendar.MONTH) + 1, now.get(java.util.Calendar.DAY_OF_MONTH)));
        if (h >= t[0] && h < t[1] + 1) return "dawn";
        if (h >= t[1] + 1 && h < t[3]) return "day";
        if (h >= t[3] && h < t[4] + 0.5) return "sunset";
        return "night";
    }

    /** from the photos inside the app, chosen by eye */
    static String[] byTime(String time) {
        switch (time) {
            case "dawn": return new String[] {"cyt-ridgelines-01-first-light.jpg", "f5ZB0LHwi0s.jpg", "XDtzu1D2P8c.jpg"};
            case "day": return new String[] {"7vOpzRF33Zo.jpg", "cyt-twilight-02-coastal-train.jpg", "AGZgrNeq7Kg.jpg", "LAj90eAXOZA.jpg", "4q87Z96NBYg.jpg", "39n8YVSn0d4.jpg", "0rCJ-y3wx6g.jpg"};
            case "sunset": return new String[] {"-RlktmDy3Ec.jpg", "9hWJs7iblh8.jpg", "cyt-ridgelines-03-golden-hour.jpg"};
            default: return new String[] {"cyt-twilight-01-fuji-twilight.jpg", "cyt-midnight-glass-03-night-orbit.jpg"};
        }
    }

    private void addBuiltin(Context c) {
        try {
            String[] all = c.getAssets().list("backgrounds");
            if (all != null) for (String f : all) if (f.endsWith(".jpg")) files.add("asset:" + f);
        } catch (IOException ignored) { }
    }

    private void addMine(Context c) {
        java.io.File[] all = Library.mine(c).listFiles();
        if (all != null) for (java.io.File f : all) if (f.getName().endsWith(".jpg")) files.add(f.getPath());
    }

    private void dropLive() {
        if (live != null) { live.play(false); removeView(live); live = null; }
    }

    void start() {
        if (running) return;
        running = true;
        String before = loaded;
        load();
        if (live != null) live.play(true);
        ImageView shown = front ? b : a;
        // coming back to a photo that is already there: the zoom goes on from where it was, after the arrival has been drawn
        if (shown.getDrawable() != null) { if (zoomed == shown) main.postDelayed(resume, ARRIVE_MS); else drift(shown); }
        // coming back to the home keeps the photo that was there: changing it on arrival reads as a flicker
        ImageView now = front ? b : a;
        boolean same = now.getDrawable() != null && java.util.Objects.equals(before, loaded);
        if (now.getDrawable() == null && atOnce()) same = true;
        if (same && !java.util.Objects.equals(before, loaded)) main.postDelayed(next, rotationDelay());
        else if (now.getDrawable() == null) main.post(next);
        else if (!java.util.Objects.equals(before, loaded)) main.post(next);
        else if (mixesDepth()) main.postDelayed(next, rotationDelay());
        else main.postDelayed(next, Math.max(20_000, period() - (android.os.SystemClock.elapsedRealtime() - changedAt)));
        if (same || scene == null) syncDepth();   // otherwise with its own picture, when that one is shown: a mountain came up alone on a dark screen
    }

    private Thread early;
    private String earlyKey;
    private volatile Bitmap[] earlyReady;

    /**
     * Reads the kept pictures on a thread of their own while the rest of the home is being built, so that {@link #atOnce} finds
     * them ready. Called once the shade and {@link #allowLive} are set, since the key depends on them.
     */
    void readAhead() {
        String was = getContext().getSharedPreferences("backdrop", 0).getString("on_show", "");
        if (was.isEmpty()) return;
        final String key = earlyKey = keptKey(was);
        final Context app = getContext().getApplicationContext();
        early = new Thread(() -> earlyReady = kept(app, key), "backdrop-read");
        early.start();
    }

    /** what was read ahead under this key, or null; asked once, and nothing is held on to afterwards */
    private Bitmap[] readAheadFor(String key) {
        if (early == null) return null;
        try { early.join(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        Bitmap[] ready = key.equals(earlyKey) ? earlyReady : null;
        early = null;
        earlyReady = null;
        return ready;
    }

    /** the home was closed by the TV to make room and is opening again: the photo it had is put up before anything is drawn */
    private boolean atOnce() {
        if (!allowLive || forced != null || live != null) return false;
        String was = getContext().getSharedPreferences("backdrop", 0).getString("on_show", "");
        int at = files.indexOf(was);
        if (at < 0) return false;
        final String key = keptKey(was);
        Bitmap[] ready = readAheadFor(key);
        if (ready == null) ready = kept(getContext(), key);
        if (ready == null) {   // not kept (the first time, or another photo): made here as before, and kept for the next time
            Bitmap bm = decode(getContext(), was, getResources().getDisplayMetrics().widthPixels, scene != null);
            if (bm == null) return false;
            final Bitmap[] made = {shaded(bm), blur(bm), null};
            made[2] = dimmed(made[1]);
            ready = made;
            final Context app = getContext().getApplicationContext();
            new Thread(() -> keep(app, key, made[0], made[1], made[2]), "backdrop-keep").start();
        }
        a.setImageBitmap(ready[0]);
        a.setAlpha(1f);
        blurOld = blurNew = ready[1];
        veiled = ready[2];
        front = false;   // `a` is the one on show
        last = at;
        changedAt = android.os.SystemClock.elapsedRealtime();
        if (firstPhoto != null) { a.post(firstPhoto); firstPhoto = null; }
        repaintGlass();
        return true;
    }

    void stop() {
        running = false;
        transitionGen++;
        main.removeCallbacks(next);
        if (blurAnim != null) { blurAnim.cancel(); blurAnim = null; }
        a.animate().cancel();
        b.animate().cancel();
        if (live != null) live.play(false);
        if (zoomed != null) zoomPhase = android.os.SystemClock.uptimeMillis() - zoomFrom;
        main.removeCallbacks(resume);
        main.removeCallbacks(zoom);
        main.removeCallbacks(deepTick);
    }

    /** a slow zoom on one photo (40 seconds in, 40 out). Only the picture's size on screen changes, nothing is decoded again */
    private void drift(ImageView v) {
        main.removeCallbacks(resume);
        main.removeCallbacks(zoom);
        v.setScaleX(1f);
        v.setScaleY(1f);
        if (scene != null) return;   // the front layer is cut to this picture: they must not move apart
        if (!drift || !running || Access.reduced(getContext()) || "off".equals(Prefs.get(getContext(), "saver_zoom", "on"))) return;
        zoomed = v;
        zoomFrom = android.os.SystemClock.uptimeMillis();
        main.post(zoom);
    }

    private ImageView zoomed;
    private boolean resting;
    /** hold the slow zoom for a moment (it carries on from where the clock says): the page is moving and needs the frames */
    void rest(boolean on) { resting = on; }
    private long zoomFrom, zoomPhase;
    private static final long ARRIVE_MS = 2500;
    private final Runnable resume = () -> {
        if (!running || "off".equals(Prefs.get(getContext(), "saver_zoom", "on"))) return;
        zoomFrom = android.os.SystemClock.uptimeMillis() - zoomPhase;
        main.post(this.zoom);
    };
    /** twenty small steps a second: at this speed the eye sees one smooth move, and the TV draws a third as often */
    private final Runnable zoom = new Runnable() {
        @Override public void run() {
            if (!running || zoomed == null) return;
            double turn = (android.os.SystemClock.uptimeMillis() - zoomFrom) / 40_000.0 * Math.PI;
            float s = 1f + 0.14f * (float) ((1 - Math.cos(turn)) / 2);
            if (!resting) {
                zoomed.setScaleX(s);
                zoomed.setScaleY(s);
            }
            main.postDelayed(this, 50);
        }
    };

    // ---------- depth: the clock between the scenery and the layer in front of it ----------

    /** "home" or "saver": which of the two scene choices this backdrop follows; null for none (every other screen) */
    String depthUse;
    private DepthScenes.Scene scene;
    private GlassClockView deepClock;
    private ImageView deepFront;
    private int[] deepShade;
    private String deepKey = "";
    private static final long DEPTH_FADE_MS = 680;
    private long depthRevealAt;
    private long nextClockMinute() {
        return Math.min(5_000L, 60_000L - System.currentTimeMillis() % 60_000L + 20L);   // looked at every few seconds: the TV may have slept or had its clock set, and the same time is not painted twice
    }

    private final Runnable deepTick = new Runnable() {
        @Override public void run() { paintDeep(); main.postDelayed(this, nextClockMinute()); }
    };

    /** the scene's two layers are there while a scene is the background, and gone when it is not */
    private void syncDepth() {
        main.removeCallbacks(deepTick);
        if (scene == null) {
            if (deepClock != null) { removeView(deepClock); removeView(deepFront); deepClock = null; deepFront = null; }
            deepKey = "";
            return;
        }
        final Context c = getContext();
        if (deepFront == null) {
            deepClock = new GlassClockView(c);
            if(DepthScenes.SAVER.equals(depthUse)?"0".equals(Prefs.get(c,"sv_clock","1")):!Prefs.on(c,"clock"))deepClock.setVisibility(INVISIBLE);
            deepFront = new ImageView(c);
            deepFront.setScaleType(ImageView.ScaleType.FIT_XY);
            deepClock.setAlpha(0f);   // both come in when their picture is there
            deepFront.setAlpha(0f);
            addView(deepClock, new LayoutParams(-1, -1));   // order: photo, glass clock, the layer in front
            addView(deepFront, new LayoutParams(1, 1));
            deepKey = "";
        }
        final boolean hi = DepthScenes.hi(c, scene);
        final String key = scene.id + "#" + hi + "#" + java.util.Arrays.toString(shade) + "#" + java.util.Arrays.toString(DepthScenes.placed(c, scene, depthUse));
        if (!key.equals(deepKey)) {   // the layers are prepared once for a scene and a darkening, off the main thread; they are kept while it stays
            deepKey = key;
            final DepthScenes.Scene sc = scene;
            final float[] placement = DepthScenes.placed(c, sc, depthUse);
            final int[] shadeNow = shade == null ? null : shade.clone();
            final int target = getResources().getDisplayMetrics().widthPixels;
            final android.graphics.RectF zone = depthZone(sc);
            new Thread(() -> {
                // only the part of the layers the clock can touch is kept: elsewhere the layer in front is the very picture behind it,
                // so painting it again would cost the frame and the memory for nothing
                Bitmap fg = regionOf(DepthScenes.file(c, hi ? sc.fg2 : sc.fg).getPath(), zone, Bitmap.Config.ARGB_8888, shadeNow, true);
                Bitmap gl = regionOf(DepthScenes.file(c, sc.glass).getPath(), zone, Bitmap.Config.ARGB_8888, shadeNow, false);
                final Bitmap f2 = fg, g2 = gl;
                main.post(() -> {
                    if (deepFront != null && scene != null && scene.id.equals(sc.id) && key.equals(deepKey)) {
                        deepFront.setImageBitmap(f2);
                        deepClock.scene(sc, placement);
                        deepClock.glass(g2, zone);
                        placeFront();
                        long delay = depthRevealAt - android.os.SystemClock.uptimeMillis();
                        Runnable reveal = () -> {
                            if (deepFront == null || !key.equals(deepKey)) return;
                            deepClock.animate().cancel();
                            deepFront.animate().cancel();
                            // the mountain is whole before the clock begins to show, so the clock is never seen through it
                            deepFront.setAlpha(1f);
                            if (Access.reduced(c)) deepClock.setAlpha(1f);
                            else deepClock.animate().alpha(1f).setStartDelay(0).setDuration(320).start();
                        };
                        if (delay > 0) main.postDelayed(reveal, delay);
                        else reveal.run();
                    }
                });
            }, "backdrop-depth").start();
        }
        paintDeep();
        main.postDelayed(deepTick, nextClockMinute());
    }

    /** where the clock can be, as parts of the screen: wide enough for the widest time and the am/pm letter */
    private android.graphics.RectF depthZone(DepthScenes.Scene sc) {
        float[] at = DepthScenes.placed(getContext(), sc, depthUse);
        float cx = at[0], top = at[1], dh = at[2];
        float half = Math.max(0.34f, dh * 1.5f);
        return new android.graphics.RectF(Math.max(0f, cx - half), Math.max(0f, top - 0.04f), Math.min(1f, cx + half), Math.min(1f, top + dh + 0.07f));
    }

    private static Bitmap regionOf(String path, android.graphics.RectF part, Bitmap.Config cfg, int[] shade, boolean alpha) {
        try {
            android.graphics.BitmapRegionDecoder rd = android.graphics.BitmapRegionDecoder.newInstance(path, false);
            int w = rd.getWidth(), h = rd.getHeight();
            android.graphics.Rect r = new android.graphics.Rect(Math.round(part.left * w), Math.round(part.top * h), Math.round(part.right * w), Math.round(part.bottom * h));
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = cfg;
            o.inMutable = true;
            Bitmap b = rd.decodeRegion(r, o);
            rd.recycle();
            if (b != null && !b.isMutable()) b = b.copy(cfg, true);   // the slice may come back sealed
            if (b != null && shade != null) {   // the same darkening the photo has, down the whole screen: this part is a slice of it
                android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.DITHER_FLAG);
                p.setShader(new android.graphics.LinearGradient(0, -r.top, 0, h - r.top, shade, null, android.graphics.Shader.TileMode.CLAMP));
                if (alpha) p.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_ATOP));
                new android.graphics.Canvas(b).drawRect(0, 0, b.getWidth(), b.getHeight(), p);
            }
            return b;
        } catch (IOException | OutOfMemoryError | RuntimeException e) { return null; }   // a layer that cannot be made is left out; the launcher goes on
    }

    /** the layer in front covers only the clock's zone, at the same place on the screen as the picture behind it */
    private void placeFront() {
        if (deepFront == null || scene == null || getWidth() == 0) return;
        android.graphics.RectF z = depthZone(scene);
        android.graphics.RectF photo = DepthScenes.cover(getWidth(), getHeight());   // on the picture as it is shown, not on the screen: on one that is not 16:9 there were two mountains
        int l = Math.round(photo.left + z.left * photo.width()), t = Math.round(photo.top + z.top * photo.height());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.round(photo.left + z.right * photo.width()) - l, Math.round(photo.top + z.bottom * photo.height()) - t);
        lp.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
        lp.leftMargin = l;
        lp.topMargin = t;
        deepFront.setLayoutParams(lp);
    }

    /** after this layout, not inside it: a size given to a child in the middle of one is lost, and the layer stayed a single dot with the clock in front of the mountain */
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); post(this::placeFront); }

    /** frees the scene's layers (the memory is short, or the screen is gone); they come back by themselves when it is shown again */
    void trimDepth() {
        if (deepFront == null) return;
        deepFront.setImageDrawable(null);
        deepClock.glass(null, null);
        deepKey = "";
    }

    private void paintDeep() {
        if (scene == null || deepClock == null) return;
        String[] t = Dates.clock(getContext(), java.util.Calendar.getInstance());
        deepClock.time(t[0], t[1]);
    }

    private void show() {
        if (loading || files.isEmpty() || files.size() == 1 && last == 0) return;   // one picture only: it is already there
        loading = true;
        int pick;
        if ("list".equals(Prefs.get(getContext(), "bg_order", "random"))) pick = (last + 1) % files.size();
        else do { pick = rnd.nextInt(files.size()); } while (files.size() > 1 && pick == last);
        last = pick;
        final String[] all = files.toArray(new String[0]);
        final int first = pick;
        final boolean depthPhoto = scene != null;
        final Context c = getContext().getApplicationContext();
        final int target = getResources().getDisplayMetrics().widthPixels;
        new Thread(() -> {
            Bitmap got = decode(c, all[first], target, depthPhoto);
            for (int k = 1; clear && got != null && k < all.length && dull(got); k++) got = decode(c, all[(first + k) % all.length], target, depthPhoto);
            final Bitmap bm = got;
            final Bitmap soft = bm == null ? null : blur(bm);
            final Bitmap seen = bm == null ? null : shaded(bm);
            final Bitmap dim = soft == null ? null : dimmed(soft);
            final String key = bm != null && allowLive && forced == null ? keptKey(all[first]) : null;
            main.post(() -> {
                loading = false;
                if (bm == null || !isAttachedToWindow() || !running) { last = -1; return; }
                final int gen = ++transitionGen;
                if (blurAnim != null) { blurAnim.cancel(); blurAnim = null; }
                boolean handoff = depthPhoto && deepClock != null
                        && (front ? b : a).getDrawable() != null && !Access.reduced(c);
                depthRevealAt = handoff ? android.os.SystemClock.uptimeMillis() + DEPTH_FADE_MS : 0;
                if (handoff) {
                    // Retire the previous scene's own clock and mask together.
                    deepClock.animate().cancel();
                    deepFront.animate().cancel();
                    deepClock.animate().alpha(0f).setStartDelay(0).setDuration(150).start();
                    final View mask = deepFront;
                    main.postDelayed(() -> mask.setAlpha(0f), 160);   // only once there is no clock left to cover
                    // Commit the incoming mask and clock only once the outgoing ones are hidden.
                    main.postDelayed(() -> { if (isAttachedToWindow() && running && gen == transitionGen) syncDepth(); }, 195);
                } else {
                    if (depthPhoto && !Access.reduced(c)) depthRevealAt = android.os.SystemClock.uptimeMillis() + DEPTH_FADE_MS;   // the first picture is still coming in
                    syncDepth();
                }
                final ImageView in = front ? a : b, out = front ? b : a;
                in.setImageBitmap(seen);
                if (firstPhoto != null) { in.postDelayed(firstPhoto, 1600); firstPhoto = null; }
                in.setScaleX(1f);
                in.setScaleY(1f);
                front = !front;
                drift(in);   // the photo going out stays where it was while it fades
                blurOld = blurNew != null ? blurNew : soft;
                blurNew = soft;
                veiled = dim;
                blurMix = 0f;
                lastGlassRepaint = 0L;
                final ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
                long fadeDuration = depthPhoto ? DEPTH_FADE_MS : 1400;
                va.setDuration(fadeDuration);
                va.addUpdateListener(anim -> {
                    if (gen != transitionGen) return;
                    float val = (Float) anim.getAnimatedValue();
                    blurMix = val;
                    long now = android.os.SystemClock.uptimeMillis();
                    if (val >= 0.999f || now - lastGlassRepaint >= 32L) {
                        lastGlassRepaint = now;
                        repaintGlass();
                    }
                });
                blurAnim = va;
                va.start();
                changedAt = android.os.SystemClock.elapsedRealtime();
                if (allowLive && forced == null) c.getSharedPreferences("backdrop", 0).edit().putString("on_show", all[first]).apply();
                // only the upper of the two ever changes its strength, over a whole one: fading both let the black behind show through
                out.animate().cancel();
                in.animate().cancel();
                if (Access.reduced(c)) {
                    in.setAlpha(1f);
                    out.setAlpha(0f);
                    out.setImageDrawable(null);
                    blurMix = 1f;
                    repaintGlass();
                } else if (indexOfChild(in) > indexOfChild(out) || out.getDrawable() == null) {
                    in.setAlpha(0f);
                    in.animate().alpha(1f).setDuration(fadeDuration).withEndAction(() -> {
                        if (gen == transitionGen && in.getDrawable() != null) {
                            out.setAlpha(0f);
                            out.setImageDrawable(null);
                        }
                    }).start();
                } else {
                    in.setAlpha(1f);
                    out.animate().alpha(0f).setDuration(fadeDuration).withEndAction(() -> {
                        if (gen == transitionGen && in.getDrawable() != null && in.getAlpha() >= 0.99f) {
                            out.setImageDrawable(null);
                        }
                    }).start();
                }
            });
            if (key != null) keep(c, key, seen, soft, dim);   // after it is handed over, so the photo is not held back by the writing
        }, "backdrop").start();
    }

    // ---------- the photo on show, kept ready ----------
    // When the TV closes the home to make room (it does, whenever its own media browser opens) the home starts from nothing on
    // the way back, and preparing the photo again (the shade over it, the soft copy, the dark copy) held the first picture back
    // by half a second. The three prepared pictures of the photo on show are kept in a file, and read back in a few thousandths.

    private String keptKey(String file) {
        long stamp = file.startsWith("asset:") ? BuildConfig.VERSION_CODE : new java.io.File(file).lastModified();
        return "2|" + file + "|" + stamp + "|" + getResources().getDisplayMetrics().widthPixels + "|" + java.util.Arrays.toString(shade) + "|" + (live != null);
    }

    private static java.io.File keptFile(Context c) { return new java.io.File(c.getCacheDir(), "backdrop.keep"); }

    private static synchronized void keep(Context c, String key, Bitmap... pics) {
        java.io.File tmp = new java.io.File(c.getCacheDir(), "backdrop.keep.tmp");
        try (java.io.FileOutputStream fo = new java.io.FileOutputStream(tmp); java.nio.channels.FileChannel ch = fo.getChannel()) {
            byte[] k = key.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            java.nio.ByteBuffer head = java.nio.ByteBuffer.allocate(8 + k.length + pics.length * 16);
            head.putInt(k.length).put(k).putInt(pics.length);
            for (Bitmap b : pics) head.putInt(b.getWidth()).putInt(b.getHeight()).putInt(b.getConfig() == Bitmap.Config.RGB_565 ? 565 : 8888).putInt(b.hasAlpha() ? 1 : 0);
            head.flip();
            ch.write(head);
            for (Bitmap b : pics) {
                if (b.getConfig() != Bitmap.Config.RGB_565 && b.getConfig() != Bitmap.Config.ARGB_8888) throw new IOException("config");
                java.nio.ByteBuffer px = java.nio.ByteBuffer.allocate(b.getByteCount());
                b.copyPixelsToBuffer(px);
                px.flip();
                while (px.hasRemaining()) ch.write(px);
            }
        } catch (IOException | RuntimeException | OutOfMemoryError e) { tmp.delete(); return; }
        if (!tmp.renameTo(keptFile(c))) tmp.delete();
    }

    /** the three pictures kept under this key, or null (nothing kept, another photo, another shade, a damaged file) */
    private static synchronized Bitmap[] kept(Context c, String key) {
        java.io.File f = keptFile(c);
        if (!f.exists()) return null;
        try (java.io.RandomAccessFile in = new java.io.RandomAccessFile(f, "r")) {
            java.nio.ByteBuffer m = in.getChannel().map(java.nio.channels.FileChannel.MapMode.READ_ONLY, 0, in.length());
            byte[] k = new byte[m.getInt()];
            m.get(k);
            if (!key.equals(new String(k, java.nio.charset.StandardCharsets.UTF_8))) return null;
            int n = m.getInt();
            int[][] of = new int[n][4];
            for (int i = 0; i < n; i++) for (int j = 0; j < 4; j++) of[i][j] = m.getInt();
            Bitmap[] out = new Bitmap[n];
            for (int i = 0; i < n; i++) {
                Bitmap b = Bitmap.createBitmap(of[i][0], of[i][1], of[i][2] == 565 ? Bitmap.Config.RGB_565 : Bitmap.Config.ARGB_8888);
                java.nio.ByteBuffer part = m.slice();
                part.limit(b.getByteCount());
                b.copyPixelsFromBuffer(part);
                m.position(m.position() + b.getByteCount());
                if (of[i][2] != 565) b.setHasAlpha(of[i][3] == 1);
                out[i] = b;
            }
            return out;
        } catch (IOException | RuntimeException | OutOfMemoryError e) { return null; }
    }

    /** almost no light or almost nothing to see in it */
    private static boolean dull(Bitmap b) {
        float sum = 0, squares = 0;
        for (int i = 0; i < 16; i++) for (int j = 0; j < 9; j++) {
            int p = b.getPixel((2 * i + 1) * b.getWidth() / 32, (2 * j + 1) * b.getHeight() / 18);
            float l = (0.2126f * ((p >> 16) & 255) + 0.7152f * ((p >> 8) & 255) + 0.0722f * (p & 255)) / 255f;
            sum += l;
            squares += l * l;
        }
        float mean = sum / 144f;
        return mean < 0.17f || squares / 144f - mean * mean < 0.008f;
    }

    private Bitmap shaded(Bitmap src) {
        if (shade == null || live != null) return src;
        Bitmap out = src.isMutable() ? src : src.copy(src.getConfig() == Bitmap.Config.ARGB_8888 ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565, true);
        if (out == null) return src;
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.DITHER_FLAG);
        p.setShader(new android.graphics.LinearGradient(0, 0, 0, out.getHeight(), shade, null, android.graphics.Shader.TileMode.CLAMP));
        new android.graphics.Canvas(out).drawRect(0, 0, out.getWidth(), out.getHeight(), p);
        return out;
    }

    private static Bitmap dimmed(Bitmap soft) {
        Bitmap b = soft.copy(Bitmap.Config.ARGB_8888, true);
        new android.graphics.Canvas(b).drawColor(0x8C0E1016, android.graphics.PorterDuff.Mode.SRC_ATOP);
        b.setHasAlpha(false);   // nothing shows through it: the TV can lay it down without mixing
        return b;
    }

    private static Bitmap blur(Bitmap src) {
        int w = Math.max(16, src.getWidth() / 6), h = Math.max(9, src.getHeight() / 6);
        Bitmap b = Bitmap.createScaledBitmap(src, w, h, true).copy(Bitmap.Config.ARGB_8888, true);
        int[] px = new int[w * h], tmp = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        for (int pass = 0; pass < 2; pass++) { box(px, tmp, w, h, 1, true); box(tmp, px, w, h, 1, false); }
        b.setPixels(px, 0, w, 0, 0, w, h);
        return b;
    }

    /** a box blur of radius r along one axis, on a small picture (about 320 x 180 points): cheap, and smooth once the picture is scaled up */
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

    private static InputStream open(Context c, String file) throws IOException {
        return file.startsWith("asset:") ? c.getAssets().open(file.indexOf('/') > 0 && (file.startsWith("asset:atmosphere/") || file.startsWith("asset:depth/")) ? file.substring(6) : "backgrounds/" + file.substring(6)) : new java.io.FileInputStream(file);
    }

    private static Bitmap decode(Context c, String file, int target, boolean depthPhoto) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = open(c, file)) { BitmapFactory.decodeStream(in, null, o); } catch (IOException e) { return null; }
        int s = 1;
        while (o.outWidth / (s * 2) >= target) s *= 2;
        o.inJustDecodeBounds = false;
        o.inSampleSize = s;
        o.inPreferredConfig = depthPhoto ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
        try (InputStream in = open(c, file)) { return BitmapFactory.decodeStream(in, null, o); } catch (IOException | OutOfMemoryError e) { return null; }
    }
}
