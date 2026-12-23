package com.sidra.tv;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** Several downloaded sounds playing together, each at its own level. At most five at once, so a modest TV keeps up. */
final class MixPlayer implements Brain.Voice {
    static final int MOST = 5;

    interface ErrorListener { void onError(String id, int what, int extra); }

    private final Map<String, MediaPlayer> players = new HashMap<>();
    private final Map<String, Integer> levels = new HashMap<>();
    private final java.util.Set<String> prepared = new java.util.HashSet<>();
    private float master = 1f;
    private boolean held, joining;

    // Batch playback starts together, even while the saver is loading its first frame.
    private void startBatchIfReady() {
        if (!joining || prepared.size() != players.size()) return;
        joining = false;
        for (String id : new java.util.ArrayList<>(prepared)) start(id, players.get(id));
    }
    private ErrorListener onError;

    void setErrorListener(ErrorListener listener) { this.onError = listener; }

    @Override public void hold() {
        held = true;
        for (String id : prepared) try { players.get(id).pause(); } catch (IllegalStateException ignored) { }
    }

    @Override public void quit() { stop(); }

    @Override public void back() {
        held = false;
        for (String id : new java.util.ArrayList<>(prepared)) start(id, players.get(id));
    }

    private void start(String id, MediaPlayer p) {
        if (joining || held || p == null || players.get(id) != p) return;
        try { p.start(); } catch (RuntimeException e) { failed(id, p, -2, 0); }
    }

    private void failed(String id, MediaPlayer p, int what, int extra) {
        if (players.get(id) != p) return;
        players.remove(id);
        levels.remove(id);
        prepared.remove(id);
        release(p);
        startBatchIfReady();
        if (onError != null) onError.onError(id, what, extra);
    }

    private static boolean complete(File file, long expected) {
        return file.isFile() && file.length() > 0 && (expected <= 0 || expected == file.length());
    }

    // A catalogue refresh must not silence mixes already downloaded on this TV.
    static File local(Context c, JSONObject sound) {
        String path = sound.optString("file");
        if (path.isEmpty() || path.contains("..")) return null;
        File file = Library.file(c, path);
        if (complete(file, sound.optLong("size", 0))) return file;
        long previousSize = sound.optLong("previousSize", 0);
        if (previousSize > 0 && path.startsWith("sounds/") && path.endsWith("-v3.mp3")) {
            File previous = Library.file(c, path.replace("-v3.mp3", "-v2.mp3"));
            if (complete(previous, previousSize)) return previous;
        }
        return null;
    }

    static boolean available(Context c, JSONObject sound) { return local(c, sound) != null; }

    // ---------- the saved mix: sound id -> level 1..100 ----------

    static Map<String, Integer> parse(String json) {
        Map<String, Integer> m = new LinkedHashMap<>();
        try {
            JSONObject o = new JSONObject(json);
            for (Iterator<String> i = o.keys(); i.hasNext(); ) { String k = i.next(); int v = o.optInt(k); if (v > 0) m.put(k, Math.min(100, v)); }
        } catch (JSONException ignored) { }
        return m;
    }

    static Map<String, Integer> saved(Context c) { return parse(Prefs.get(c, "mix", "{}")); }

    static void save(Context c, Map<String, Integer> m) { Prefs.put(c, "mix", new JSONObject(m).toString()); }

    // ---------- playing ----------

    /** starts every sound of the mix that is on the TV; returns how many are playing */
    int play(Context c, Map<String, Integer> mix) {
        stop();
        JSONObject cat = Library.cached(c);
        for (Map.Entry<String, Integer> e : mix.entrySet()) {
            JSONObject s = Library.byId(cat, "sounds", e.getKey());
            File source = s == null ? null : local(c, s);
            if (source != null) set(e.getKey(), source, e.getValue());
        }
        joining = players.size() > 1;
        if (!players.isEmpty()) Brain.claimSound(c);
        return players.size();
    }

    /** level 0 stops that sound; false if there is no room for one more */
    boolean set(String id, File file, int level) {
        MediaPlayer p = players.get(id);
        if (level <= 0) {
            prepared.remove(id);
            players.remove(id);
            if (p != null) release(p);
            levels.remove(id);
            startBatchIfReady();
            return true;
        }
        if (p == null) {
            if (file == null || !file.isFile() || file.length() <= 0) {
                if (onError != null) onError.onError(id, -1, 0);
                return true;
            }
            if (players.size() >= MOST) return false;
            try (java.io.FileInputStream fis = new java.io.FileInputStream(file)) {
                p = new MediaPlayer();
                final MediaPlayer created = p;
                p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
                p.setDataSource(fis.getFD());
                p.setLooping(true);
                p.setOnErrorListener((mp, what, extra) -> {
                    failed(id, created, what, extra);
                    return true;
                });
                p.setOnPreparedListener(ready -> {
                    if (players.get(id) != created) return;
                    prepared.add(id);
                    loud(ready, levels.get(id));
                    if (joining) startBatchIfReady(); else start(id, ready);
                });
                p.prepareAsync();
            } catch (Exception e) {
                if (p != null) release(p);
                if (onError != null) onError.onError(id, -3, 0);
                return true;
            }
            players.put(id, p);
        }
        levels.put(id, level);
        if (prepared.contains(id)) loud(p, level);
        return true;
    }

    /** turns the whole mix down or up, 0..1, keeping the balance between the sounds */
    void volume(float v) {
        master = v;
        for (Map.Entry<String, MediaPlayer> e : players.entrySet()) { Integer l = levels.get(e.getKey()); if (l != null && prepared.contains(e.getKey())) loud(e.getValue(), l); }
    }

    private void loud(MediaPlayer p, int level) {
        float v = level / 100f * master;
        try { p.setVolume(v, v); } catch (RuntimeException ignored) { }
    }

    private static void release(MediaPlayer p) { try { p.release(); } catch (RuntimeException ignored) { } }

    void stop() {
        joining = false;
        for (MediaPlayer p : players.values()) release(p);
        prepared.clear();
        players.clear();
        levels.clear();
    }
}
