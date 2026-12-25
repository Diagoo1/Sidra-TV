package com.sidra.tv;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * «مشاهد العمق»: a nature picture with the scenery behind and a transparent layer of it in front. The clock is not on the page
 * but between the two, a frosted-glass clock the scenery shows through. A scene is files that live in Sidra's online library
 * (never inside the app): the picture, the cut-out in front, the soft glass texture, and the 4K pair of the first two. They are
 * listed, with their SHA-256, in library/depth/scenes.json; a scene is downloaded once, on first choice, and then works offline.
 * The home and the screensaver choose their scene on their own (prefs depth_home / depth_saver, "" for none).
 * The idea and the proportions follow Seagey's couch-tv (MIT, commit 993f111); see NOTICE.md.
 */
final class DepthScenes {
    private DepthScenes() { }

    static final String HOME = "home", SAVER = "saver";

    static final class Part {
        String f, sha;
        long size;
    }

    static final class Scene {
        String id, ar, en;
        Part thumb, bg, bg2, fg, fg2, glass;
        // the clock, as parts of the screen: its centre, where its digits start and how tall they are
        float cx = 0.5f, top = 0.17f, h = 0.27f, bright = 1.15f, sat = 1.12f, fill = 0.88f, rimA = 0.55f, wide = 0.8f;
        int rim = 0xFFFFFFFF;
        float peak = -1f;   // the top of what stands in front of the middle of the clock (the mountain), or -1 when it is not known
        float sCx = 0.5f, sTop = 0.17f, sH = 0.27f;   // the same for the screensaver
        String name(boolean arabic) { return arabic ? ar : en; }
    }

    /**
     * The clock is stood by the mountain's peak, not by a fixed line: its colon is right over the peak, and the mountain rises in
     * front of the lower part of the digits on both sides (this much of their height at the peak itself, less down the slopes).
     * So the clock is plainly behind the mountain, and no digit loses what tells it from another.
     */
    private static final float TALL = 0.30f, FOOT = 0.37f;
    private static final float HEAD = 0.12f;   // the greeting and the date are above this line

    private static List<Scene> all;
    private static long stamp;

    private static Part part(JSONObject o, String k) {
        JSONObject p = o.optJSONObject(k);
        if (p == null) return null;
        Part r = new Part();
        r.f = p.optString("f");
        r.sha = p.optString("sha");
        r.size = p.optLong("size");
        return r;
    }

    static synchronized List<Scene> list(Context c) {
        File f = Library.file(c, "depth/scenes.json");
        if (all != null && stamp == f.lastModified()) return all;
        List<Scene> out = new ArrayList<>();
        if (f.length() > 0) try (InputStream in = new FileInputStream(f)) {
            JSONArray a = new JSONObject(new String(Library.all(in), "UTF-8")).getJSONArray("scenes");
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Scene s = new Scene();
                s.id = o.getString("id"); s.ar = o.optString("ar", s.id); s.en = o.optString("en", s.id);
                s.thumb = part(o, "thumb"); s.bg = part(o, "bg"); s.bg2 = part(o, "bg2");
                s.fg = part(o, "fg"); s.fg2 = part(o, "fg2"); s.glass = part(o, "glass");
                JSONObject k = o.optJSONObject("clock");
                if (k != null) {
                    s.cx = (float) k.optDouble("cx", s.cx); s.top = (float) k.optDouble("top", s.top); s.h = (float) k.optDouble("h", s.h);
                    s.bright = (float) k.optDouble("bright", s.bright); s.sat = (float) k.optDouble("sat", s.sat);
                    s.fill = (float) k.optDouble("fill", s.fill); s.rimA = (float) k.optDouble("rimA", s.rimA); s.wide = (float) k.optDouble("wide", s.wide);
                    s.rim = 0xFF000000 | Integer.parseInt(k.optString("rim", "FFFFFF"), 16);
                    s.sCx = s.cx; s.sTop = s.top; s.sH = s.h;
                    JSONObject v = k.optJSONObject("saver");
                    if (v != null) { s.sCx = (float) v.optDouble("cx", s.cx); s.sTop = (float) v.optDouble("top", s.top); s.sH = (float) v.optDouble("h", s.h); }
                }
                s.peak = (float) o.optDouble("peak", s.id.equals("golden") ? 0.339 : s.id.equals("night") ? 0.32 : -1);
                if (s.peak > 0) { s.h = s.sH = TALL; s.top = s.sTop = s.peak + FOOT * TALL - TALL; s.cx = s.sCx = (float) o.optDouble("peakX", 0.496); }
                if (s.bg != null && s.fg != null && s.glass != null) out.add(s);
            }
        } catch (IOException | org.json.JSONException | NumberFormatException ignored) { }
        all = out;
        stamp = f.lastModified();
        return out;
    }

    static Scene byId(Context c, String id) {
        for (Scene s : list(c)) if (s.id.equals(id)) return s;
        return null;
    }

    /** the newest list from the library; the one on the TV stays when there is no internet. True when a new small picture came. Blocks: not for the main thread */
    static boolean refresh(Context c) {
        boolean news = false;
        try { Library.fetch(c, "depth/scenes.json"); } catch (IOException ignored) { }
        for (Scene s : list(c)) {   // the small pictures for the gallery, a few KB each, so the cards show the scene before it is chosen
            if (s.thumb == null || (have(c, s.thumb) && sha(file(c, s.thumb)).equals(s.thumb.sha))) continue;
            try {
                File f = Library.fetch(c, s.thumb.f);
                if (f.length() == s.thumb.size && sha(f).equals(s.thumb.sha)) news = true; else f.delete();
            } catch (IOException ignored) { }
        }
        return news;
    }

    private static boolean big(Context c) { return c.getResources().getDisplayMetrics().widthPixels >= 3000; }

    private static boolean have(Context c, Part p) { return p != null && p.size > 0 && Library.file(c, p.f).length() == p.size; }

    static File file(Context c, Part p) { return Library.file(c, p.f); }

    /** every file of the scene this screen needs is on the TV, whole */
    static boolean ready(Context c, Scene s) {
        return have(c, s.bg) && have(c, s.fg) && have(c, s.glass) && (!big(c) || s.bg2 == null || s.fg2 == null || have(c, s.bg2) && have(c, s.fg2));
    }

    /** the 4K pair is used only where the screen is that big and the pair is on the TV */
    static boolean hi(Context c, Scene s) { return big(c) && s.bg2 != null && s.fg2 != null && have(c, s.bg2) && have(c, s.fg2); }

    /** the scene chosen for this use ("home" or "saver"), only when it is whole on the TV; otherwise null and the usual background stays */
    static Scene active(Context c, String use) {
        String id = Prefs.get(c, "depth_" + use, "");
        if (id.isEmpty()) return null;
        if ("mix".equals(id)) {
            java.util.List<Scene> available = new java.util.ArrayList<>();
            for (Scene candidate : list(c)) if (ready(c, candidate)) available.add(candidate);
            if (available.isEmpty()) return null;
            long slot = mixTime() / mixPeriod(c);
            return available.get((int) (slot % available.size()));
        }
        Scene s = byId(c, id);
        return s != null && ready(c, s) ? s : null;
    }

    private static volatile boolean defaultHomeRunning;

    /** Ensures ONLY brand-new fresh installs get a default Depth scene on Home — NEVER touches existing users on update. */
    static void ensureDefaultHome(final Context c, final Runnable onReady) {
        if (defaultHomeRunning) return;
        if (Prefs.rev(c) > 0) return;
        if (!Prefs.get(c, "bg", "").isEmpty()) return;
        if (!Prefs.get(c, "home_clock", "").isEmpty()) return;
        if (!Prefs.get(c, "studio_home", "").isEmpty()) return;
        if (!"__unset__".equals(Prefs.get(c, "depth_home", "__unset__"))) return;
        defaultHomeRunning = true;
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                List<Scene> items = list(app);
                if (items.isEmpty()) {
                    refresh(app);
                    items = list(app);
                }
                if (items.isEmpty()) return;
                Scene chosen = items.get(0);
                if (!ready(app, chosen) && !download(app, chosen, null)) return;
                if ("__unset__".equals(Prefs.get(app, "depth_home", "__unset__"))) {
                    Prefs.put(app, "depth_home", chosen.id);
                    if (onReady != null) onReady.run();
                }
            } finally {
                defaultHomeRunning = false;
            }
        }, "sidra-default-depth").start();
    }

    private static volatile boolean bringing;

    /** after a restore: the choices came back, the scenes' pictures may not be on this TV. Remembered until they are, for the TV may be offline now */
    static void want(Context c) { c.getSharedPreferences("backup_note", Context.MODE_PRIVATE).edit().putBoolean("depth", true).apply(); }

    /** fetches the scenes a restored copy asks for. Never on its own: someone who cleared the library to make room did not ask for them */
    static void bringBack(final Context c, final Runnable onReady) {
        final Context app = c.getApplicationContext();
        final android.content.SharedPreferences note = app.getSharedPreferences("backup_note", Context.MODE_PRIVATE);
        if (bringing || !note.getBoolean("depth", false)) return;
        bringing = true;
        new Thread(() -> {
            try {
                java.util.Set<String> ids = new java.util.HashSet<>();
                for (int i = 0; i < Prefs.profiles(app).size(); i++)
                    for (String key : new String[] {"depth_home", "depth_saver"}) ids.add(app.getSharedPreferences(i == 0 ? "sidra" : "sidra_p" + i, Context.MODE_PRIVATE).getString(key, ""));
                ids.remove("");
                if (!ids.isEmpty() && list(app).isEmpty()) refresh(app);
                if (!ids.isEmpty() && list(app).isEmpty()) return;   // offline: the next start of the home tries again
                boolean all = true, news = false;
                for (Scene s : list(app)) {
                    if (!ids.contains(s.id) && !ids.contains("mix") || ready(app, s)) continue;
                    if (download(app, s, null)) news = true; else all = false;
                }
                if (all) note.edit().remove("depth").apply();
                if (news && onReady != null) onReady.run();
            } finally {
                bringing = false;
            }
        }, "sidra-depth-back").start();
    }

    static String mixMinutes(Context c) { return Prefs.get(c, "depth_mix_minutes", "5"); }

    // Let the minute glyph finish changing before a depth scene can rotate.
    static long mixTime() { return System.currentTimeMillis() - 8_000L; }

    static long mixPeriod(Context c) {
        try { return Math.max(1, Integer.parseInt(mixMinutes(c))) * 60_000L; }
        catch (NumberFormatException e) { return 300_000L; }
    }

    /** where the clock stands for this use ("home" / "saver"): the scene's own place, moved and sized by what the person chose. {centre x, top, digit height}, as parts of the screen */
    static float[] placed(Context c, Scene s, String use) {
        boolean saver = SAVER.equals(use);
        float cx = saver ? s.sCx : s.cx, top = saver ? s.sTop : s.top, h = saver ? s.sH : s.h;
        float size = number(c, "depth_" + use + "_size", 100) / 100f, dy = number(c, "depth_" + use + "_dy", 0) / 100f, dx = number(c, "depth_" + use + "_dx", 0) / 100f;
        size = Math.max(0.6f, Math.min(1.4f, size));
        float nh = h * size;
        float still = s.peak > 0 ? Math.max(HEAD, s.peak + FOOT * nh - nh) : top + (h - nh) / 2f;   // another size keeps the same foot behind the peak
        float ntop = Math.max(0.04f, Math.min(0.5f, still + Math.max(-0.2f, Math.min(0.2f, dy))));
        ntop = Math.min(ntop, 0.49f - nh);   // the digits never reach the row of cards below
        return new float[] {Math.max(0.3f, Math.min(0.7f, cx + Math.max(-0.2f, Math.min(0.2f, dx)))), ntop, nh};
    }

    /** where a 16:9 scene lies on a view of any shape: filling it, cut evenly, as the photo itself is shown */
    static android.graphics.RectF cover(int w, int h) {
        float s = Math.max(w / 16f, h / 9f), pw = 16f * s, ph = 9f * s;
        return new android.graphics.RectF((w - pw) / 2f, (h - ph) / 2f, (w + pw) / 2f, (h + ph) / 2f);
    }

    private static int number(Context c, String key, int def) {
        try { return Integer.parseInt(Prefs.get(c, key, String.valueOf(def))); } catch (NumberFormatException e) { return def; }
    }

    interface Progress { void at(int done, int total); }

    /** downloads what is missing, each file checked against its SHA-256 and tried three times; the scene is used only when all of it is here. Blocks */
    static boolean download(Context c, Scene s, Progress p) {
        List<Part> need = new ArrayList<>();
        need.add(s.thumb); need.add(s.bg); need.add(s.fg); need.add(s.glass);
        if (big(c)) { need.add(s.bg2); need.add(s.fg2); }
        int n = 0;
        for (Part part : need) {
            if (part == null) continue;
            if (!have(c, part) || !sha(file(c, part)).equals(part.sha)) {
                boolean ok = false;
                for (int tries = 0; tries < 3 && !ok; tries++) {
                    try {
                        file(c, part).delete();
                        File f = Library.fetch(c, part.f);
                        ok = f.length() == part.size && sha(f).equals(part.sha);
                        if (!ok) f.delete();
                    } catch (IOException e) {
                        try { Thread.sleep(1500L * (tries + 1)); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); return false; }
                    }
                }
                if (!ok) return false;
            }
            if (p != null) p.at(++n, need.size());
        }
        return true;
    }

    static String sha(File f) {
        try (InputStream in = new FileInputStream(f)) {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            byte[] b = new byte[32768];
            for (int n; (n = in.read(b)) > 0; ) d.update(b, 0, n);
            StringBuilder o = new StringBuilder();
            for (byte x : d.digest()) o.append(String.format("%02x", x));
            return o.toString();
        } catch (IOException | java.security.NoSuchAlgorithmException e) { return ""; }
    }
}
