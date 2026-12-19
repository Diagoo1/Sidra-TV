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

    interface ErrorListener { void onError(String id); }

    private final Map<String, MediaPlayer> players = new HashMap<>();
    private final Map<String, Integer> levels = new HashMap<>();
    private float master = 1f;
    private boolean held;
    private ErrorListener onError;

    void setErrorListener(ErrorListener listener) { this.onError = listener; }

    @Override public void hold() {
        held = true;
        for (MediaPlayer p : players.values()) try { if (p.isPlaying()) p.pause(); } catch (RuntimeException ignored) { }
    }

    @Override public void back() {
        held = false;
        for (MediaPlayer p : players.values()) try { p.start(); } catch (RuntimeException ignored) { }
    }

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
            if (s != null && Library.has(c, s.optString("file"))) set(e.getKey(), Library.file(c, s.optString("file")), e.getValue());
        }
        return players.size();
    }

    /** level 0 stops that sound; false if there is no room for one more */
    boolean set(String id, File file, int level) {
        MediaPlayer p = players.get(id);
        if (level <= 0) {
            if (p != null) release(p);
            players.remove(id);
            levels.remove(id);
            return true;
        }
        if (p == null) {
            if (file == null || !file.isFile() || file.length() <= 0) {
                if (onError != null) onError.onError(id);
                return true;
            }
            if (players.size() >= MOST) return false;
            try {
                p = new MediaPlayer();
                final MediaPlayer created = p;
                p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
                p.setDataSource(file.getPath());
                p.setLooping(true);
                p.setOnErrorListener((mp, what, extra) -> {
                    if (players.get(id) == created) {
                        players.remove(id);
                        levels.remove(id);
                    }
                    release(created);
                    if (onError != null) onError.onError(id);
                    return true;
                });
                p.setOnPreparedListener(ready -> {
                    if (players.get(id) != created) { release(created); return; }
                    if (!held) {
                        try { ready.start(); } catch (RuntimeException e) {
                            players.remove(id);
                            levels.remove(id);
                            release(created);
                            if (onError != null) onError.onError(id);
                        }
                    }
                });
                p.prepareAsync();
            } catch (Exception e) {
                if (p != null) release(p);
                if (onError != null) onError.onError(id);
                return true;
            }
            players.put(id, p);
        }
        levels.put(id, level);
        loud(p, level);
        return true;
    }

    /** turns the whole mix down or up, 0..1, keeping the balance between the sounds */
    void volume(float v) {
        master = v;
        for (Map.Entry<String, MediaPlayer> e : players.entrySet()) { Integer l = levels.get(e.getKey()); if (l != null) loud(e.getValue(), l); }
    }

    private void loud(MediaPlayer p, int level) {
        float v = level / 100f * master;
        try { p.setVolume(v, v); } catch (RuntimeException ignored) { }
    }

    private static void release(MediaPlayer p) { try { p.release(); } catch (RuntimeException ignored) { } }

    void stop() {
        for (MediaPlayer p : players.values()) release(p);
        players.clear();
        levels.clear();
    }
}
